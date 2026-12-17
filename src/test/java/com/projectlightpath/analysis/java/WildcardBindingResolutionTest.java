package com.projectlightpath.analysis.java;

import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.assertRouteConsumes;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.assertRoutePaths;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.routeAbstentionCode;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.write;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import javax.tools.ToolProvider;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Issue #264 (PLAN-264 §5): the cross-file wildcard-binding resolution
 * matrix. Every cell probes the OBSERVABLE behavior of the wildcard-bound
 * simple spelling through the public analysis API — the
 * {@code route_values_wildcard_ambiguous} marker and the trusted values
 * on the Quarkus route-value arms, the FES mechanism/veto admissions, and
 * the Spring Data delegation lane — never the internal seam.
 *
 * <p>RED discipline (PLAN-264 §6): the red cells assert the POST-#264
 * expectations and fail on the unchanged tree (zero production edits in
 * this commit); the guard cells pin today's behavior where the ladder
 * preserves it and stay green. The per-cell classifications are stated in
 * each cell's comment, mirroring §6's lists.
 *
 * <p>The full-universe fixtures use a SECOND DECLARED ROOT at TEST scope
 * ({@code src/test/java}): {@code includesSourceFile} excludes its files
 * from the default scan (the SELECTED set stays a fragment) while
 * {@code declaredRootsBySpecificity()} still walks them — exactly the
 * unselected-file shape the fragment model cannot see today.
 */
final class WildcardBindingResolutionTest {

  @TempDir
  Path temp;

  private static final String CALLEE = "demo.Usage#h";

  // ------------------------------------------------------------------
  // Cell 1 (route-value half): the no-shadow wildcard shape is PROVEN —
  // the value is trusted and the marker is ABSENT. RED on the marker
  // (today the trust-and-mark fold marks every trusted value).
  // ------------------------------------------------------------------

  @Test
  void provenWildcardCarriesNoMarker() throws IOException {
    Path root = root("proven");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "a proven wildcard binding is not ambiguous: no marker");
  }

  // ------------------------------------------------------------------
  // Cell 2 (route-value half): an UNSELECTED same-package top-level
  // namesake wins the binding — no trust, no marker. RED on both.
  // ------------------------------------------------------------------

  @Test
  void unselectedSamePackageNamesakeShadows() throws IOException {
    Path root = root("unselected-top-level");
    Path testRoot = testRoot("unselected-top-level");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    write(testRoot, "demo/Path.java",
        "package demo;\npublic @interface Path { String value() default \"\"; }\n");
    SemanticCallFacts facts = quarkusRoutes(root, testRoot, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the same-package namesake provably wins: not ambiguous");
  }

  // ------------------------------------------------------------------
  // Cell 3: the namesake at a NON-FIRST declaration position in an
  // unselected file (the walk's key map is first-top-level-biased; the
  // ladder must iterate typeDeclarations). RED on both.
  // ------------------------------------------------------------------

  @Test
  void unselectedSecondaryPositionNamesakeShadows() throws IOException {
    Path root = root("unselected-secondary");
    Path testRoot = testRoot("unselected-secondary");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    write(testRoot, "demo/Holder.java",
        "package demo;\npublic class Holder {}\n"
        + "@interface Path { String value() default \"\"; }\n");
    SemanticCallFacts facts = quarkusRoutes(root, testRoot, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("", routeAbstentionCode(facts, CALLEE));
  }

  // ------------------------------------------------------------------
  // Cell 4 (route-value half): a same-package CLASSFILE on the declared
  // applicationClasses classpath (SPIKE-1: binds over the on-demand
  // import). RED on both.
  // ------------------------------------------------------------------

  @Test
  void binaryClassfileShadowShadows() throws IOException {
    Path root = root("binary-shadow");
    Path classes = temp.resolve("binary-shadow/classes");
    compileClasses(classes, "demo",
        "package demo;\npublic @interface Path { String value() default \"\"; }\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, classes, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("", routeAbstentionCode(facts, CALLEE));
  }

  // ------------------------------------------------------------------
  // Cell 5 (route-value half): an inherited member namesake from a
  // CROSS-FILE superclass (selected). RED on both.
  // ------------------------------------------------------------------

  @Test
  void crossFileSuperclassMemberNamesakeShadows() throws IOException {
    Path root = root("inherited-member");
    write(root, "demo/Base.java",
        "package demo;\npublic class Base {\n"
        + "  public @interface Path { String value(); }\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends Base {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("", routeAbstentionCode(facts, CALLEE));
  }

  // ------------------------------------------------------------------
  // Cell 6 (route-value half): the superclass in an UNSELECTED file.
  // RED on both.
  // ------------------------------------------------------------------

  @Test
  void unselectedSuperclassMemberNamesakeShadows() throws IOException {
    Path root = root("unselected-superclass");
    Path testRoot = testRoot("unselected-superclass");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends Base {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    write(testRoot, "demo/Base.java",
        "package demo;\npublic class Base {\n"
        + "  public @interface Path { String value(); }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, testRoot, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("", routeAbstentionCode(facts, CALLEE));
  }

  // ------------------------------------------------------------------
  // Cell 7 (route-value half): a MULTI-LEVEL chain — the inherited
  // member set is unenumerable: UNPROVABLE (marker kept, trust dropped).
  // RED on the paths (today the probe trusts the value).
  // ------------------------------------------------------------------

  @Test
  void multiLevelChainAbstains() throws IOException {
    Path root = root("multi-level");
    write(root, "demo/Grand.java",
        "package demo;\npublic class Grand {\n"
        + "  public @interface Path { String value(); }\n"
        + "}\n");
    write(root, "demo/Mid.java", "package demo;\npublic class Mid extends Grand {}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends Mid {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the multi-level chain is unenumerable: the marker stays");
  }

  // ------------------------------------------------------------------
  // Cell 8: duplicate same-package namesakes (illegal Java) — abstain
  // with the marker. RED on the paths.
  // ------------------------------------------------------------------

  @Test
  void duplicateSamePackageNamesakesAbstain() throws IOException {
    Path root = root("duplicates");
    Path testRoot = testRoot("duplicates");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    write(testRoot, "demo/Path.java",
        "package demo;\npublic @interface Path { String value() default \"\"; }\n");
    write(testRoot, "demo/PathAgain.java",
        "package demo;\n"
        + "@interface Path { String value() default \"\"; }\n"
        + "public class PathAgain { }\n");
    SemanticCallFacts facts = quarkusRoutes(root, testRoot, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
  }

  // ------------------------------------------------------------------
  // Cell 9: BOTH canonical packages on-demand-imported — javac
  // ambiguity (SPIKE-3): abstain with the marker. RED on the paths.
  // ------------------------------------------------------------------

  @Test
  void bothCanonicalPackagesAbstain() throws IOException {
    Path root = root("both-canonical");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "import javax.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
  }

  // ------------------------------------------------------------------
  // Cell 10: a competing on-demand import supplying the name from the
  // SOURCE universe — javac ambiguity: abstain with the marker. RED on
  // the paths.
  // ------------------------------------------------------------------

  @Test
  void competingOnDemandSupplierAbstains() throws IOException {
    Path root = root("competing-supplier");
    write(root, "other/Path.java",
        "package other;\npublic @interface Path { String value() default \"\"; }\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "import other.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
  }

  // ------------------------------------------------------------------
  // Cell 11: a competing on-demand import of an UNENUMERABLE package
  // (declared by an import statement, nothing anywhere) — abstain with
  // the marker. RED on the paths (the marker stays on both sides; only
  // the trust drops).
  // ------------------------------------------------------------------

  @Test
  void unenumerableCompetingImportAbstains() throws IOException {
    Path root = root("unenumerable-import");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "import com.thirdparty.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
  }

  // ------------------------------------------------------------------
  // Cell 12: a MISSING DECLARED ROOT — the walk cannot prove absence:
  // abstain with the marker. RED on the paths.
  // ------------------------------------------------------------------

  @Test
  void missingDeclaredRootAbstains() throws IOException {
    Path root = root("missing-root");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null,
        temp.resolve("missing-root/src/test/java"));
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
  }

  // ------------------------------------------------------------------
  // Cell 15: a SINGLE-STATIC-IMPORT of the name — NOT wildcard-bound
  // (rung 1): no trust and NO marker. DOUBLY RED today (importedTypes
  // misses static imports, so the shape is trusted AND marked).
  // ------------------------------------------------------------------

  @Test
  void singleStaticImportIsNotWildcardBound() throws IOException {
    Path root = root("single-static");
    write(root, "com/x/Outer.java",
        "package com.x;\npublic class Outer {\n"
        + "  public @interface Path { String value() default \"\"; }\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import static com.x.Outer.Path;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the static-imported type provably binds: not wildcard-bound, no marker");
  }

  // ------------------------------------------------------------------
  // Cell 15b: a STATIC-IMPORT-ON-DEMAND whose named type declares the
  // namesake — a competing supplier: abstain with the marker. RED on
  // the paths.
  // ------------------------------------------------------------------

  @Test
  void staticOnDemandSupplierAbstains() throws IOException {
    Path root = root("static-on-demand");
    write(root, "com/x/Outer.java",
        "package com.x;\npublic class Outer {\n"
        + "  public @interface Path { String value() default \"\"; }\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import static com.x.Outer.*;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
  }

  // ------------------------------------------------------------------
  // Cell 16 (method-block form): a TYPE PARAMETER named like the
  // annotation — error-typed: abstain with the marker. RED on the
  // paths.
  // ------------------------------------------------------------------

  @Test
  void typeParameterAbstains() throws IOException {
    Path root = root("type-parameter");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage<Path> {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
  }

  // ------------------------------------------------------------------
  // Cell 25, BODY form: TYPE PARAMETER × MEMBER-NAMESAKE co-presence —
  // rung 2b before rung 2: UNPROVABLE with the marker. RED on the
  // MARKER only (today the member-namesake arm vetoes with NO marker).
  // ------------------------------------------------------------------

  @Test
  void typeParameterMemberCoPresenceBodyAbstains() throws IOException {
    Path root = root("co-presence-body");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage<Path> {\n"
        + "  public @interface Path { String value() default \"\"; }\n"
        + "  @Path(\"/not-a-route\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the co-presence is error-typed: rung 2b abstains (marker), never a member shadow");
  }

  // ------------------------------------------------------------------
  // Cell 25, HEADER form: the class-level simple @Path with the owner's
  // OWN type parameter and a self-member namesake — the type parameter
  // is in scope at the header (probe P1): UNPROVABLE, trust dropped.
  // RED on TRUST only (the marker is present on both sides — the
  // cell-24 pattern).
  // ------------------------------------------------------------------

  @Test
  void typeParameterMemberCoPresenceHeaderAbstains() throws IOException {
    Path root = root("co-presence-header");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/base\") @Path(\"/other\") public class Usage<Path> {\n"
        + "  public @interface Path { String value() default \"\"; }\n"
        + "  @jakarta.ws.rs.Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    // The qualified class @Path keeps the gate and the class path; the
    // SIMPLE wildcard-bound class @Path is untrusted post-#264 (the type
    // parameter is in scope at the header, probe P1) — today BOTH extract.
    assertRoutePaths(facts, CALLEE, List.of("/base/items"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
  }

  // ------------------------------------------------------------------
  // Cell 24 (round-8-verification fold): local/anonymous-class methods
  // never mint route facts at all (the FV11 binary-owner-unnameable
  // discipline — the lane skips them before any binding question), so
  // rung 6b has NO reachable observable in the route lane. The cell
  // pins the SKIP (green today and post — a lane guard, not a ladder
  // probe); the rung stays as defense-in-depth production logic, and
  // the fixture-impossibility is ledgered in the plan (§5 cell 24).
  // ------------------------------------------------------------------

  @Test
  void localClassMethodMintsNoRoute() throws IOException {
    Path root = root("local-owner");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  void outer() {\n"
        + "    class Local {\n"
        + "      @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "    }\n"
        + "  }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertTrue(facts.frameworkFacts().stream()
            .filter(item -> item.relationshipType().equals("framework_entrypoint"))
            .toList().isEmpty(),
        "a local-class method never mints a route (FV11): no observable for rung 6b "
            + "in the route lane; facts: " + facts.frameworkFacts());
  }

  // ------------------------------------------------------------------
  // Cells 17/18 (FES/veto guards) + the pin flips live in
  // FrameworkEntrypointFactsTest (the §3 sanctioned edits) and the
  // repository cells in SpringDataDelegationLadderTest-shaped cells
  // below.
  // ------------------------------------------------------------------

  // ------------------------------------------------------------------
  // Cell 17 (FES guard): a wildcard-bound @KafkaListener with a
  // same-package lookalike in an UNSELECTED file — the lookalike
  // provably wins: the FES gate declines (green today, pins the GREEN
  // admit's boundary).
  // ------------------------------------------------------------------

  @Test
  void unselectedKafkaListenerLookalikeDeclines() throws IOException {
    Path root = springRoot("fes-lookalike/src/main/java");
    Path testRoot = springRoot("fes-lookalike/src/test/java");
    write(root, "demo/Wildcard.java",
        "package demo;\n"
        + "import org.springframework.stereotype.Component;\n"
        + "import org.springframework.kafka.annotation.*;\n"
        + "@Component\n"
        + "public class Wildcard {\n"
        + "  @KafkaListener(topics = \"orders\")\n"
        + "  public void onKafka(String message) { }\n"
        + "}\n");
    write(testRoot, "demo/KafkaListener.java",
        "package demo;\npublic @interface KafkaListener { String[] topics() default {}; }\n");
    SemanticCallFacts facts = analyzeSpring(root, testRoot, null, null,
        List.of("spring-bean-annotations", "spring-listener-annotations"));
    // R11-10: the guard filters on CALLEE — an incorrect admission
    // produces caller `external Kafka listener` with callee
    // `demo.Wildcard#onKafka`, which a caller-filtered helper misses.
    assertTrue(facts.frameworkFacts().stream()
            .filter(item -> item.relationshipType().equals("framework_entrypoint"))
            .noneMatch(item -> "demo.Wildcard#onKafka".equals(item.callee())),
        "the unselected lookalike provably wins the binding: no entrypoint; facts: "
            + facts.frameworkFacts());
  }

  // ------------------------------------------------------------------
  // Cell 18 (veto guard): a wildcard-bound @Vetoed with an UNSELECTED
  // same-package lookalike — the lookalike provably wins: the veto does
  // NOT fire, the ConsumeEvent fact emits (green today).
  // ------------------------------------------------------------------

  @Test
  void unselectedVetoedLookalikeDoesNotVeto() throws IOException {
    Path root = quarkusRoot("veto-lookalike/src/main/java");
    Path testRoot = quarkusRoot("veto-lookalike/src/test/java");
    write(root, "demo/WildcardVetoedConsumer.java",
        "package demo;\n"
        + "import jakarta.enterprise.inject.*;\n"
        + "import io.quarkus.vertx.ConsumeEvent;\n"
        + "@Vetoed\n"
        + "public class WildcardVetoedConsumer {\n"
        + "  @ConsumeEvent(\"orders\")\n"
        + "  public void onEvent(String message) { }\n"
        + "}\n");
    write(testRoot, "demo/Vetoed.java",
        "package demo;\npublic @interface Vetoed { }\n");
    SemanticCallFacts facts = analyzeQuarkus(root, testRoot, null, null,
        List.of("quarkus-consume-event-annotations"));
    // Quarkus event-consumer facts invert the Spring shape: caller is the
    // container, callee is the method.
    assertEquals(1, facts.frameworkFacts().stream()
            .filter(item -> item.relationshipType().equals("framework_entrypoint"))
            .filter(item -> item.callee().equals("demo.WildcardVetoedConsumer#onEvent"))
            .count(),
        "the unselected lookalike provably wins the binding: the veto does not fire; facts: "
            + facts.frameworkFacts());
  }

  // ------------------------------------------------------------------
  // Repository cells (Spring Data delegation). The context mirrors
  // SpringDataDelegationLadderTest (the spring-data-repository-contract
  // metadata) with the two-root extension.
  // ------------------------------------------------------------------

  /** Cell 2's repository half: the delegation fact is MINTED by the proven shadow. RED. */
  @Test
  void unselectedSamePackageQueryShadowsDelegation() throws IOException {
    Path root = springRoot("delegation-unselected/src/main/java");
    Path testRoot = springRoot("delegation-unselected/src/test/java");
    write(root, "demo/Account.java", "package demo; public class Account {}\n");
    write(root, "demo/AccountRepository.java",
        "package demo;\n"
        + "import org.springframework.data.jpa.repository.*;\n"
        + "public interface AccountRepository\n"
        + "    extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {\n"
        + "  @Query(\"select a from Account a\")\n"
        + "  java.util.List<Account> findAll();\n"
        + "}\n");
    write(testRoot, "demo/Query.java",
        "package demo;\npublic @interface Query { String value(); }\n");
    SemanticCallFacts facts = analyzeSpring(root, testRoot, null, null,
        List.of("spring-bean-annotations", "spring-data-repository-contract"));
    assertEquals("org.springframework.data.jpa.repository.support.SimpleJpaRepository#findAll",
        delegationCallee(facts, "demo.AccountRepository#findAll"),
        "the unselected same-package Query provably shadows the wildcard (JLS 6.4.1)");
  }

  /** Cell 3's repository half: a secondary-position namesake in an unselected file. RED. */
  @Test
  void unselectedSecondaryQueryShadowsDelegation() throws IOException {
    Path root = springRoot("delegation-secondary/src/main/java");
    Path testRoot = springRoot("delegation-secondary/src/test/java");
    write(root, "demo/Account.java", "package demo; public class Account {}\n");
    write(root, "demo/AccountRepository.java",
        "package demo;\n"
        + "import org.springframework.data.jpa.repository.*;\n"
        + "public interface AccountRepository\n"
        + "    extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {\n"
        + "  @Query(\"select a from Account a\")\n"
        + "  java.util.List<Account> findAll();\n"
        + "}\n");
    write(testRoot, "demo/Holder.java",
        "package demo;\npublic class Holder {}\n"
        + "@interface Query { String value(); }\n");
    SemanticCallFacts facts = analyzeSpring(root, testRoot, null, null,
        List.of("spring-bean-annotations", "spring-data-repository-contract"));
    assertEquals("org.springframework.data.jpa.repository.support.SimpleJpaRepository#findAll",
        delegationCallee(facts, "demo.AccountRepository#findAll"));
  }

  /** Cell 4's repository half (round-8 verification GUARD): the classfile shadow is unobservable in the delegation lane — rung 4b abstains before rung 5 fires (every repository owner extends the unresolvable library superinterface), so the admission — and the suppressed delegation fact — are today's behavior on both sides of the change. */
  @Test
  void binaryQueryShadowPreservesDelegationAdmission() throws IOException {
    Path root = springRoot("delegation-binary/src/main/java");
    Path classes = temp.resolve("delegation-binary/classes");
    compileClasses(classes, "demo",
        "package demo;\npublic @interface Query { String value(); }\n");
    write(root, "demo/Account.java", "package demo; public class Account {}\n");
    write(root, "demo/AccountRepository.java",
        "package demo;\n"
        + "import org.springframework.data.jpa.repository.*;\n"
        + "public interface AccountRepository\n"
        + "    extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {\n"
        + "  @Query(\"select a from Account a\")\n"
        + "  java.util.List<Account> findAll();\n"
        + "}\n");
    SemanticCallFacts facts = analyzeSpring(root, null, classes, null,
        List.of("spring-bean-annotations", "spring-data-repository-contract"));
    assertEquals("org.springframework.data.jpa.repository.query.AbstractStringBasedJpaQuery#execute",
        delegationCallee(facts, "demo.AccountRepository#findAll"),
        "the 4b abstention preserves the admission: the query-annotated delegation "
            + "(string-query machinery) is today's behavior on both sides of the change");
  }

  /** Cell 6's repository half: the inherited namesake's superclass in an unselected file. RED. */
  @Test
  void unselectedInheritedQueryShadowsDelegation() throws IOException {
    Path root = springRoot("delegation-inherited/src/main/java");
    Path testRoot = springRoot("delegation-inherited/src/test/java");
    write(root, "demo/Account.java", "package demo; public class Account {}\n");
    write(root, "demo/AccountRepository.java",
        "package demo;\n"
        + "import org.springframework.data.jpa.repository.*;\n"
        + "public interface AccountRepository extends demo.BaseRepository,\n"
        + "    org.springframework.data.jpa.repository.JpaRepository<Account, Long> {\n"
        + "  @Query(\"select a from Account a\")\n"
        + "  java.util.List<Account> findAll();\n"
        + "}\n");
    write(testRoot, "demo/BaseRepository.java",
        "package demo;\npublic interface BaseRepository {\n"
        + "  @interface Query { String value(); }\n"
        + "}\n");
    SemanticCallFacts facts = analyzeSpring(root, testRoot, null, null,
        List.of("spring-bean-annotations", "spring-data-repository-contract"));
    assertEquals("org.springframework.data.jpa.repository.support.SimpleJpaRepository#findAll",
        delegationCallee(facts, "demo.AccountRepository#findAll"),
        "the unselected inherited member Query provably shadows the wildcard (JLS 6.4.1)");
  }

  /** Cell 20: a SIBLING-nested Query in the SAME compilation unit — javac binds the wildcard; the delegation fact targets the string-query machinery, not the crud backing. RED (the whole-file regex declines today). */
  @Test
  void siblingNestedQueryDoesNotShadowDelegation() throws IOException {
    SemanticCallFacts facts = delegationFacts("delegation-sibling", List.of(
        "package demo;\n"
        + "import org.springframework.data.jpa.repository.*;\n"
        + "public interface AccountRepository\n"
        + "    extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {\n"
        + "  @Query(\"select a from Account a\")\n"
        + "  java.util.List<Account> findAll();\n"
        + "}\n"
        + "class Sibling { @interface Query { String value(); } }\n"));
    assertEquals("org.springframework.data.jpa.repository.query.AbstractStringBasedJpaQuery#execute",
        delegationCallee(facts, "demo.AccountRepository#findAll"),
        "a sibling-nested Query is never in scope by simple name (JLS 6.3/z23c10): "
            + "the method stays query-annotated (no crud backing); today the whole-file "
            + "regex over-declines — the RED");
  }

  /** Cell 21: a LOCAL Query in a DIFFERENT method of the SAME compilation unit — same suppression. RED. */
  @Test
  void localQueryInOtherMethodDoesNotShadowDelegation() throws IOException {
    SemanticCallFacts facts = delegationFacts("delegation-local", List.of(
        "package demo;\n"
        + "import org.springframework.data.jpa.repository.*;\n"
        + "public interface AccountRepository\n"
        + "    extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {\n"
        + "  @Query(\"select a from Account a\")\n"
        + "  java.util.List<Account> findAll();\n"
        + "}\n"
        + "class Helper {\n"
        + "  void other() { class Query { } }\n"
        + "}\n"));
    assertEquals("org.springframework.data.jpa.repository.query.AbstractStringBasedJpaQuery#execute",
        delegationCallee(facts, "demo.AccountRepository#findAll"),
        "a method-local Query is out of scope at the occurrence (JLS 6.3/K90): "
            + "the method stays query-annotated; today the whole-file regex "
            + "over-declines — the RED");
  }

  /** Cell 22: the superclass's Query is a LOCAL class — never an inherited member (JLS 8.5). RED. */
  @Test
  void superclassLocalQueryDoesNotShadowDelegation() throws IOException {
    Path root = springRoot("delegation-super-local/src/main/java");
    write(root, "demo/Account.java", "package demo; public class Account {}\n");
    write(root, "demo/BaseRepository.java",
        "package demo;\npublic interface BaseRepository {\n"
        + "  default void other() { class Query { } }\n"
        + "}\n");
    write(root, "demo/AccountRepository.java",
        "package demo;\n"
        + "import org.springframework.data.jpa.repository.*;\n"
        + "public interface AccountRepository extends demo.BaseRepository,\n"
        + "    org.springframework.data.jpa.repository.JpaRepository<Account, Long> {\n"
        + "  @Query(\"select a from Account a\")\n"
        + "  java.util.List<Account> findAll();\n"
        + "}\n");
    SemanticCallFacts facts = analyzeSpring(root, null, null, null,
        List.of("spring-bean-annotations", "spring-data-repository-contract"));
    assertEquals("org.springframework.data.jpa.repository.query.AbstractStringBasedJpaQuery#execute",
        delegationCallee(facts, "demo.AccountRepository#findAll"),
        "a local class is never an inherited member (JLS 8.5): the method stays "
            + "query-annotated (no crud backing)");
  }

  // ------------------------------------------------------------------
  // REVIEW_264 round 1 (MAJOR-1): the method-arm and annotated
  // type-parameter cells — the extraction missed these shapes and fell
  // through toward PROVEN (the fabrication direction). RED on the
  // pre-fix tree.
  // ------------------------------------------------------------------

  /** Cell 16's METHOD arm (PROBE-M): the method's own type parameter at a method-block occurrence ⇒ error-typed ⇒ UNPROVABLE. */
  @Test
  void methodTypeParameterAbstains() throws IOException {
    Path root = root("method-type-parameter");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @jakarta.ws.rs.GET @Path(\"/items\") <Path> void h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
  }

  /** Cell 16's method arm, GENERIC RETURN form: `<Path> List<String> h` — the extraction must span the generic return or abstain, never fall through to PROVEN. */
  @Test
  void methodTypeParameterGenericReturnAbstains() throws IOException {
    Path root = root("method-type-parameter-generic");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @jakarta.ws.rs.GET @Path(\"/items\") <Path> java.util.List<String> h(String r)"
        + " { return null; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
  }

  /** Cell 16's method arm, ANNOTATED type parameter: `<@Mark Path>` — the annotation must be stripped off the name, never adopted as the name (R22: the valid TYPE_PARAMETER annotation). */
  @Test
  void methodAnnotatedTypeParameterAbstains() throws IOException {
    Path root = root("method-type-parameter-annotated");
    write(root, "demo/Mark.java",
        "package demo;\n"
        + "import java.lang.annotation.*;\n"
        + "@Target(ElementType.TYPE_PARAMETER)\n"
        + "public @interface Mark { }\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @jakarta.ws.rs.GET @Path(\"/items\") <@Mark Path> String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
  }

  /** Cell 16's OWNER arm, ANNOTATED type parameter: `class Usage<@Mark Path>` — same stripping on the owner header (R22: the valid TYPE_PARAMETER annotation). */
  @Test
  void ownerAnnotatedTypeParameterAbstains() throws IOException {
    Path root = root("owner-type-parameter-annotated");
    write(root, "demo/Mark.java",
        "package demo;\n"
        + "import java.lang.annotation.*;\n"
        + "@Target(ElementType.TYPE_PARAMETER)\n"
        + "public @interface Mark { }\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage<@Mark Path> {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
  }

  /**
   * R21-3: a field named `R$static` is NOT a static field — the kind
   * gate's keyword match uses Java-identifier boundaries, so the
   * instance field never reads as an accessible static field.
   * RED before: `\\bstatic\\b` matched inside the identifier, the
   * FIELD verdict freed the canonical, and the ladder fabricated a
   * PROVEN.
   */
  @Test
  void dollarInsideIdentifierIsNotStatic() throws IOException {
    Path root = root("dollar-not-static");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
        + "  private @interface Path { String value() default \"\"; }\n"
        + "  public R$static Path;\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import static other.Holder.Path;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the instance field `R$static Path` is not static: the kind gate"
            + " abstains (UNKNOWN) — the marker, never a fabricated FIELD");
  }

  /**
   * R21-4: a field's TYPE named `publicType` is not the `public`
   * modifier — the package-private field is not importable
   * cross-package. RED before: `contains(\"public\")` matched the
   * type identifier and the FIELD verdict fabricated a PROVEN.
   */
  @Test
  void typeIdentifierIsNotAPublicModifier() throws IOException {
    Path root = root("type-not-public");
    write(root, "other/publicType.java",
        "package other;\npublic class publicType { }\n");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
        + "  private @interface Path { String value() default \"\"; }\n"
        + "  static publicType Path;\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import static other.Holder.Path;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the package-private field (its type spelled publicType) is not"
            + " accessible cross-package: the kind gate abstains — the"
            + " marker, never a fabricated FIELD");
  }

  /**
   * R21-5: DUPLICATE declared roots for the on-demand prefix — the
   * ambiguity SUPPLIES (the abstention direction), never falls to the
   * binary fallback's fabricated PROVEN.
   */
  @Test
  void duplicateOnDemandPrefixAbstains() throws IOException {
    Path root = root("duplicate-on-demand-prefix");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
        + "  private @interface Path { String value() default \"\"; }\n"
        + "}\n");
    write(root, "other/HolderAgain.java",
        "package other;\npublic class Holder {\n"
        + "  private @interface Path { String value() default \"\"; }\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import other.Holder.*;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the AMBIGUOUS on-demand prefix supplies: UNPROVABLE with the"
            + " marker, never a fabricated PROVEN over the unprovable"
            + " competitor");
  }

  /**
   * R21-6: the head from an ON-DEMAND import beats a same-named
   * package — `import other.*;` + `extends Outer.Base` binds
   * other.Outer.Base (the nested member's Path shadows), never the
   * package Outer's Base. RED before: the package reading resolved
   * the wrong Base and the wildcard was PROVEN.
   */
  @Test
  void onDemandHeadBeatsSameNamedPackage() throws IOException {
    Path root = root("on-demand-head");
    write(root, "other/Outer.java",
        "package other;\npublic class Outer {\n"
        + "  public static class Base {\n"
        + "    public @interface Path { String value() default \"\"; }\n"
        + "  }\n"
        + "}\n");
    write(root, "Outer/Base.java",
        "package Outer;\npublic class Base { }\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import other.*;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage"
        + " extends Outer.Base {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the on-demand-imported other.Outer wins over the same-named"
            + " package: its nested Base's member shadows — SHADOWED,"
            + " no marker");
  }

  /**
   * Round-21 fold-1: a MULTI-SEGMENT on-demand package
   * (`import com.example.pkg.*;`) — the whole dotted package is
   * captured (a first-segment-only capture made the consult a silent
   * no-op). The head resolves through it and the member shadows.
   */
  @Test
  void multiSegmentOnDemandPackageSuppliesHead() throws IOException {
    Path root = root("multi-segment-on-demand");
    write(root, "com/example/pkg/Outer.java",
        "package com.example.pkg;\npublic class Outer {\n"
        + "  public static class Base {\n"
        + "    public @interface Path { String value() default \"\"; }\n"
        + "  }\n"
        + "}\n");
    write(root, "Outer/Base.java",
        "package Outer;\npublic class Base { }\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import com.example.pkg.*;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage"
        + " extends Outer.Base {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the multi-segment on-demand package supplies the head: its"
            + " nested Base's member shadows — SHADOWED, no marker");
  }

  /**
   * R22: a DECLARED BINARY input supplies the on-demand head's
   * classfile (`other/Outer.class`) while a source decoy package
   * `Outer` holds a Base — the head exists but is unenumerable, so
   * the consult ABSTAINS (the marker), never the package reading over
   * the decoy that would fabricate a PROVEN.
   */
  @Test
  void binaryOnDemandHeadAbstains() throws IOException {
    Path root = root("binary-on-demand-head");
    Path classes = temp.resolve("binary-on-demand-head/classes");
    java.nio.file.Files.createDirectories(classes.resolve("other"));
    java.nio.file.Files.writeString(
        classes.resolve("other").resolve("Outer.class"), "stub");
    write(root, "Outer/Base.java",
        "package Outer;\npublic class Base { }\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import other.*;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage"
        + " extends Outer.Base {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id("binary-on-demand-head")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("wildcard-264")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", root, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"));
    SemanticCallFacts facts =
        new JavaAnalysisAdapter().analyze(builder.build(), AnalysisGraph.empty());
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the binary head is present-but-unenumerable: ABSTAIN with the"
            + " marker, never the decoy package reading");
  }

  /**
   * Round-21 fold-2: a PACKAGE-PRIVATE namesake in the on-demand
   * package is NOT imported (JLS 6.6.1/7.5.2) — it is never a head
   * candidate, so the package reading stays the only reading and the
   * resolution abstains (the wrong Base supplies nothing).
   */
  @Test
  void packagePrivateOnDemandHeadIsNotImported() throws IOException {
    Path root = root("package-private-on-demand-head");
    write(root, "other/Outer.java",
        "package other;\nclass Outer { }\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import other.*;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage"
        + " extends Outer.Base {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the package-private namesake is not imported: no head, no"
            + " package-Outer Base exists — the resolution abstains"
            + " with the marker");
  }

  /**
   * R21-6 (ambiguity): TWO on-demand packages both supplying the head
   * — the ambiguity abstains (the marker), never a first-match pick.
   */
  @Test
  void ambiguousOnDemandHeadAbstains() throws IOException {
    Path root = root("ambiguous-on-demand-head");
    write(root, "one/Outer.java",
        "package one;\npublic class Outer { }\n");
    write(root, "two/Outer.java",
        "package two;\npublic class Outer { }\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import one.*;\n"
        + "import two.*;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage"
        + " extends Outer.Base {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "two on-demand packages supply the head: the ambiguity"
            + " abstains with the marker");
  }

  /**
   * R21-9 (the method-scope CONTROL): a VALID TYPE_PARAMETER
   * annotation on a benign `<T>` — the clause parses (annotation
   * stripped, T read) and the wildcard @Path is PROVEN. A parser that
   * abstains on every annotated clause fails this control (the
   * abstention marker would appear).
   */
  @Test
  void methodAnnotatedTypeParameterControlIsProven() throws IOException {
    Path root = root("method-type-parameter-control");
    write(root, "demo/Mark.java",
        "package demo;\n"
        + "import java.lang.annotation.*;\n"
        + "@Target(ElementType.TYPE_PARAMETER)\n"
        + "public @interface Mark { }\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @jakarta.ws.rs.GET @Path(\"/items\") <@Mark T> void h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the annotated clause PARSED (the control): T is not Path, the"
            + " canonical is free — PROVEN, no marker");
  }

  /**
   * R21-9 (the owner-scope CONTROL): the same valid annotation on the
   * owner's `<T>` — the header clause parses and the wildcard @Path
   * is PROVEN.
   */
  @Test
  void ownerAnnotatedTypeParameterControlIsProven() throws IOException {
    Path root = root("owner-type-parameter-control");
    write(root, "demo/Mark.java",
        "package demo;\n"
        + "import java.lang.annotation.*;\n"
        + "@Target(ElementType.TYPE_PARAMETER)\n"
        + "public @interface Mark { }\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage<@Mark T> {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the annotated OWNER clause parsed (the control): PROVEN, no"
            + " marker");
  }

  // ------------------------------------------------------------------
  // RED_264_03 (the CodeRabbit round, PLAN-264-coderabbit): one cell
  // per probe shape. GROUP A: the enclosing-chain walk with
  // header/body scope. GROUP B: the import extractors. GROUP C: the
  // clause-parser adapters. GROUP D: uniqueness + health.
  // ------------------------------------------------------------------

  /** GROUP A / CR-…108: an inherited namesake visible through a NESTED owner must shadow — the veto lane's pin (the chain walk finds Base.Vetoed through Outer at Inner's header). RED. */
  @Test
  void inheritedNamesakeThroughNestedOwnerDeclines() throws IOException {
    Path root = quarkusRoot("nested-owner/src/main/java");
    write(root, "demo/Base.java",
        "package demo;\npublic class Base {\n"
        + "  public @interface Vetoed { }\n"
        + "}\n");
    write(root, "demo/Outer.java",
        "package demo;\n"
        + "import jakarta.enterprise.inject.*;\n"
        + "import io.quarkus.vertx.ConsumeEvent;\n"
        + "public class Outer extends Base {\n"
        + "  @Vetoed\n"
        + "  public static class Inner {\n"
        + "    @ConsumeEvent(\"orders\")\n"
        + "    public void onEvent(String message) { }\n"
        + "  }\n"
        + "}\n");
    SemanticCallFacts facts = analyzeQuarkus(root, null, null, null,
        List.of("quarkus-consume-event-annotations"));
    assertTrue(facts.frameworkFacts().stream()
            .filter(item -> item.relationshipType().equals("framework_entrypoint"))
            .filter(item -> item.callee().equals("demo.Outer$Inner#onEvent"))
            .count() == 1,
        "Base.Vetoed is in scope at Inner's header through Outer (JLS 6.3): the"
            + " inherited namesake shadows the wildcard, the veto does NOT fire;"
            + " facts: " + facts.frameworkFacts());
  }

  /** GROUP A / CR-…137: a CLASS-HEADER occurrence skips the owner's own inherited members (the route keeps the value, NO marker). RED. */
  @Test
  void headerOccurrenceSkipsOwnInheritedMember() throws IOException {
    Path root = root("header-inherited");
    write(root, "demo/Base.java",
        "package demo;\npublic class Base {\n"
        + "  public @interface Consumes { String[] value() default {}; }\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") @Consumes(\"text/csv\") public class Usage extends Base {\n"
        + "  @jakarta.ws.rs.GET public String h(String r) { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRouteConsumes(facts, CALLEE, List.of("text/csv"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "at Usage's own header the inherited member is out of scope (JDK-4901280):"
            + " the wildcard binds, no marker");
  }

  /** GROUP A guard: the BODY form still binds the inherited member (green before and after). */
  @Test
  void bodyOccurrenceBindsInheritedMember() throws IOException {
    Path root = root("body-inherited");
    write(root, "demo/Base.java",
        "package demo;\npublic class Base {\n"
        + "  public @interface Consumes { String[] value() default {}; }\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends Base {\n"
        + "  @Consumes(\"text/csv\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertRouteConsumes(facts, CALLEE, List.of());
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "in the body the inherited member binds the Consumes (provably not"
            + " canonical) — the class-level route survives");
  }

  /** GROUP A / CR-…108 (veto variant): a header @Vetoed with Base.Vetoed must FIRE the veto. RED. */
  @Test
  void vetoHeaderSkipsOwnInheritedMember() throws IOException {
    Path root = quarkusRoot("veto-header-inherited/src/main/java");
    write(root, "demo/Base.java",
        "package demo;\npublic class Base {\n"
        + "  public @interface Vetoed { }\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.enterprise.inject.*;\n"
        + "import io.quarkus.vertx.ConsumeEvent;\n"
        + "@Vetoed\n"
        + "public class Usage extends Base {\n"
        + "  @ConsumeEvent(\"orders\")\n"
        + "  public void onEvent(String message) { }\n"
        + "}\n");
    SemanticCallFacts facts = analyzeQuarkus(root, null, null, null,
        List.of("quarkus-consume-event-annotations"));
    assertTrue(facts.frameworkFacts().stream()
            .filter(item -> item.relationshipType().equals("framework_entrypoint"))
            .filter(item -> item.callee().equals("demo.Usage#onEvent"))
            .count() == 0,
        "at Usage's own header the inherited Vetoed is out of scope: the wildcard"
            + " binds, the veto fires; facts: " + facts.frameworkFacts());
  }

  /** GROUP B / CR-…163 (regression guard — green on the old tree; the RESOLVABLE-prefix shape above is the red masking cell): a comment-poisoned static import must not shadow (the query stays admitted). */
  @Test
  void commentPoisonedStaticImportIgnored() throws IOException {
    Path root = springRoot("comment-import/src/main/java");
    write(root, "demo/Account.java", "package demo; public class Account {}\n");
    write(root, "demo/AccountRepository.java",
        "package demo;\n"
        + "// import static fake.Hidden.Query;\n"
        + "import org.springframework.data.jpa.repository.*;\n"
        + "public interface AccountRepository\n"
        + "    extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {\n"
        + "  @Query(\"select a from Account a\")\n"
        + "  java.util.List<Account> findAll();\n"
        + "}\n");
    SemanticCallFacts facts = analyzeSpring(root, null, null, null,
        List.of("spring-bean-annotations", "spring-data-repository-contract"));
    assertEquals("org.springframework.data.jpa.repository.query.AbstractStringBasedJpaQuery#execute",
        delegationCallee(facts, "demo.AccountRepository#findAll"),
        "a commented-out import is not an import: the wildcard stays admitted");
  }

  /** GROUP B / CR-…148 (regression guard; the binary-only kind-unknown shape above is the red cell): a single-static-FIELD import never shadows the type (the query stays admitted). */
  @Test
  void staticFieldImportDoesNotShadowType() throws IOException {
    Path root = springRoot("field-import/src/main/java");
    write(root, "com/x/Constants.java",
        "package com.x;\npublic class Constants { public static final String Query = \"q\"; }\n");
    write(root, "demo/Account.java", "package demo; public class Account {}\n");
    write(root, "demo/AccountRepository.java",
        "package demo;\n"
        + "import static com.x.Constants.Query;\n"
        + "import org.springframework.data.jpa.repository.*;\n"
        + "public interface AccountRepository\n"
        + "    extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {\n"
        + "  @Query(\"select a from Account a\")\n"
        + "  java.util.List<Account> findAll();\n"
        + "}\n");
    SemanticCallFacts facts = analyzeSpring(root, null, null, null,
        List.of("spring-bean-annotations", "spring-data-repository-contract"));
    assertEquals("org.springframework.data.jpa.repository.query.AbstractStringBasedJpaQuery#execute",
        delegationCallee(facts, "demo.AccountRepository#findAll"),
        "a static FIELD import never shadows a type (JLS 6.4.1): the wildcard stays"
            + " admitted (the kind-unknown shape abstains, never declines)");
  }

  /** GROUP B / CR-…6988: an interface member is implicitly public (the inherited namesake shadows through the FIRST extends name — an interface extending an interface). RED. */
  @Test
  void implicitPublicInterfaceMemberInherited() throws IOException {
    Path root = springRoot("implicit-public/src/main/java");
    write(root, "demo/Account.java", "package demo; public class Account {}\n");
    write(root, "demo/BaseRepository.java",
        "package demo;\npublic interface BaseRepository {\n"
        + "  @interface Query { String value(); }\n"
        + "}\n");
    write(root, "demo/AccountRepository.java",
        "package demo;\n"
        + "import org.springframework.data.jpa.repository.*;\n"
        + "public interface AccountRepository extends demo.BaseRepository,\n"
        + "    org.springframework.data.jpa.repository.JpaRepository<Account, Long> {\n"
        + "  @Query(\"select a from Account a\")\n"
        + "  java.util.List<Account> findAll();\n"
        + "}\n");
    SemanticCallFacts facts = analyzeSpring(root, null, null, null,
        List.of("spring-bean-annotations", "spring-data-repository-contract"));
    assertEquals("org.springframework.data.jpa.repository.support.SimpleJpaRepository#findAll",
        delegationCallee(facts, "demo.AccountRepository#findAll"),
        "an interface member annotation is implicitly public (JLS 9.x): the"
            + " inherited namesake shadows the wildcard (CR-…6988)");
  }

  /** GROUP B / CR-…209: a NESTED static-on-demand base type with a member namesake abstains. RED. */
  @Test
  void nestedStaticOnDemandBaseAbstains() throws IOException {
    Path root = root("nested-static-base");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
        + "  public static class Child {\n"
        + "    public @interface Path { String value() default \"\"; }\n"
        + "  }\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import static other.Holder.Child.*;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
  }

  /** GROUP B / CR-…225: a TYPE-on-demand import supplies member types (the competing supplier abstains). RED. */
  @Test
  void typeOnDemandMemberSupplierAbstains() throws IOException {
    Path root = root("type-on-demand");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
        + "  public @interface Path { String value() default \"\"; }\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import other.Holder.*;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "import other.Holder.* imports Holder's accessible member types: a"
            + " competing Path supplier exists");
  }

  /** GROUP B / CR-…246: a package import supplies TOP-LEVEL types only (a nested namesake is no supplier). RED. */
  @Test
  void packageNestedTypeNotSupplier() throws IOException {
    Path root = root("package-nested");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
        + "  public @interface Path { String value() default \"\"; }\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import other.*;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "import other.* does not import Holder.Path: no competing supplier, PROVEN");
  }

  /** GROUP B / CR-…259: a static-on-demand supplier's INHERITED member abstains. RED. */
  @Test
  void staticOnDemandInheritedMemberAbstains() throws IOException {
    Path root = root("static-inherited");
    write(root, "other/Parent.java",
        "package other;\npublic class Parent {\n"
        + "  public @interface Path { String value() default \"\"; }\n"
        + "}\n");
    write(root, "other/Child.java",
        "package other;\npublic class Child extends Parent {}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import static other.Child.*;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
  }

  /** GROUP C / CR-…125: a generic RETURN on a non-generic method is not a type-parameter clause (no marker). RED. */
  @Test
  void genericReturnNonGenericMethodNoMarker() throws IOException {
    Path root = root("generic-return");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public java.util.List<?> h(String r)"
        + " { return null; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "a generic return type on a non-generic method is not a clause: PROVEN, no"
            + " marker (CR-…125's exact List<?> variant)");
  }

  /** GROUP C / CR-…125: a later overload's `<Path>` must not apply to an earlier same-name method. RED. */
  @Test
  void overloadClauseNoCrossApplication() throws IOException {
    Path root = root("overload-clause");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "  @jakarta.ws.rs.GET public <Path> String h(Integer r) { return null; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    // R2-8: same-name overloads share the callee identity — both routes
    // appear: the annotated overload's /api/items and the bare overload's
    // class-path /api. The first overload must NOT borrow the second's
    // clause (no marker, value kept).
    assertRoutePaths(facts, CALLEE, List.of("/api", "/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the annotated overload declares no clause: PROVEN, no marker on"
            + " either route");
  }

  /** GROUP C / CR-…125: a bounded clause yields the parameter NAME, not the bound. RED. */
  @Test
  void boundedMethodTypeParameterAbstains() throws IOException {
    Path root = root("bounded-clause");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET"
        + " public <Path extends Comparable<String>> String h(String r)"
        + " { return null; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
  }

  /** GROUP C / CR-…179: a nested-bound CLASS clause parses completely (every parameter checked). RED. */
  @Test
  void nestedBoundClassTypeParameterAbstains() throws IOException {
    Path root = root("nested-bound-class");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class"
        + " Usage<T extends Comparable<T>, Path> {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "Path is the second parameter of the complete clause: error-typed, abstain");
  }

  /** GROUP C guard: the simple `Usage<T, Path>` case stays abstaining (green before and after). */
  @Test
  void simpleClassTypeParameterStillAbstains() throws IOException {
    Path root = root("simple-class-clause");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage<T, Path> {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
  }

  /** GROUP C: a no-argument method with a type-parameter clause abstains (the parser's empty-parameters anchor guard). RED. */
  @Test
  void noArgMethodWithTypeParameterAbstains() throws IOException {
    Path root = root("noarg-clause");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public <Path> String h()"
        + " { return null; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the clause anchor needs the parameter list: unestablishable => abstain");
  }

  /** GROUP D / CR-…6963: duplicate qualified declarations across declared roots abstain (walk-order-free). RED (route lane — the repository's two-name clause pre-empts with its own abstention). */
  @Test
  void duplicateQualifiedSuperclassAbstains() throws IOException {
    Path root = root("dup-qualified");
    Path testRoot = testRoot("dup-qualified");
    write(root, "demo/Base.java",
        "package demo;\npublic class Base { }\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends demo.Base {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    write(testRoot, "demo/Base.java",
        "package demo;\npublic class Base {\n"
        + "  public @interface Path { String value() default \"\"; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, testRoot, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "two declared demo.Base candidates are walk-order ambiguous: abstain,"
            + " never a walk-order first-match verdict");
  }

  /** GROUP D / M-2: a MISSING declared root degrades rung 3's unique-match verdict (no DEFINITE delegate through uniqueness). RED. */
  @Test
  void missingRootUniquenessDegrades() throws IOException {
    Path root = springRoot("missing-root-unique/src/main/java");
    write(root, "demo/Account.java", "package demo; public class Account {}\n");
    write(root, "demo/AccountRepository.java",
        "package demo;\n"
        + "import org.springframework.data.jpa.repository.*;\n"
        + "public interface AccountRepository\n"
        + "    extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {\n"
        + "  @Query(\"select a from Account a\")\n"
        + "  java.util.List<Account> findAll();\n"
        + "}\n");
    write(root, "demo/Query.java",
        "package demo;\npublic @interface Query { String value(); }\n");
    SemanticCallFacts facts = analyzeSpring(root, null, null,
        temp.resolve("missing-root-unique/src/test/java"),
        List.of("spring-bean-annotations", "spring-data-repository-contract"));
    assertEquals("org.springframework.data.jpa.repository.query.AbstractStringBasedJpaQuery#execute",
        delegationCallee(facts, "demo.AccountRepository#findAll"),
        "a unique same-package namesake on an unhealthy walk is not provably unique:"
            + " UNPROVABLE (admit), never a uniqueness SHADOWED decline");
  }


  /** GROUP B / CR-…148 (kind-unknown): a single-static import of a BINARY-ONLY prefix abstains. RED-264_03 round-2 fold. */
  @Test
  void binaryOnlyStaticImportKindAbstains() throws IOException {
    Path root = springRoot("binary-kind/src/main/java");
    Path classes = temp.resolve("binary-kind/classes");
    compileClasses(classes, "com/x",
        "package com.x;\npublic class Constants { public static final String Query = \"q\"; }\n");
    write(root, "demo/Account.java", "package demo; public class Account {}\n");
    write(root, "demo/AccountRepository.java",
        "package demo;\n"
        + "import static com.x.Constants.Query;\n"
        + "import org.springframework.data.jpa.repository.*;\n"
        + "public interface AccountRepository\n"
        + "    extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {\n"
        + "  @Query(\"select a from Account a\")\n"
        + "  java.util.List<Account> findAll();\n"
        + "}\n");
    SemanticCallFacts facts = analyzeSpring(root, null, classes, null,
        List.of("spring-bean-annotations", "spring-data-repository-contract"));
    assertEquals("org.springframework.data.jpa.repository.query.AbstractStringBasedJpaQuery#execute",
        delegationCallee(facts, "demo.AccountRepository#findAll"),
        "a binary-only prefix's member kind is unenumerable: UNPROVABLE (admit)"
            + " — never a kind-blind NOT_WILDCARD_BOUND decline");
  }

  /** GROUP B / round-1 minor-4: a prefix naming BOTH a source type and a source package (neither supplying) abstains. */
  @Test
  void bothNamespacePrefixAbstains() throws IOException {
    Path root = root("both-namespace");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder { }\n");
    write(root, "other/Holder/Deep.java",
        "package other.Holder;\npublic class Deep { }\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import other.Holder.*;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the prefix other.Holder names a TYPE (other/Holder.java, no Path member)"
            + " AND a PACKAGE (other/Holder/ — both namespaces resolve, neither"
            + " supplies): ambiguous at the supplier level, abstain");
  }

    /**
   * GROUP C / round-2 minor-2, re-labeled at round 4: under the
   * containment walks every level of a DECLARED owner resolves by
   * construction, so the missing-declaration branch is defense-in-depth
   * with no reachable observable (the row-24 precedent, dispositioned in
   * RESOLUTION-264). The cell stays as the CLEAR guard for the declared
   * one-level owner: no abstention, no namesake, PROVEN.
   */
  @Test
  void ownerChainLevelNotFoundIsClear() throws IOException {
    Path root = root("level-not-found");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the declared one-level owner is CLEAR: no abstention, no namesake;"
            + " the containment walks see every level by construction");
  }

  /** GROUP C / round-4 R4-15 rework: a REAL clause abstention (an argument-carrying annotation on a type
   * parameter survives the strip — `<@SuppressWarnings("x") Query>` is unparsable, fail-closed) with the
   * definite same-package shadow still winning. GUARD cell (both arms pin current behavior; the abstention
   * arm pins that the collected flag alone never mints the repository decline). */
  @Test
  void definiteShadowBeatsTypeParameterAbstention() throws IOException {
    // Arm 1 — the abstention ALONE (no same-package Query): rung 2b collects the flag,
    // nothing definite fires, the final PROVEN is degraded to UNPROVABLE, and the
    // repository lane's abstention is the ADMISSION — no delegation fact.
    Path abstainRoot = springRoot("real-abstain-alone/src/main/java");
    write(abstainRoot, "demo/Account.java", "package demo; public class Account {}\n");
    write(abstainRoot, "demo/AccountRepository.java",
        "package demo;\n"
        + "import org.springframework.data.jpa.repository.*;\n"
        + "public interface AccountRepository\n"
        + "    extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {\n"
        + "  @Query(\"select a from Account a\")\n"
        + "  <@SuppressWarnings(\"x\") Query> java.util.List<Account> findAll();\n"
        + "}\n");
    SemanticCallFacts abstainFacts = analyzeSpring(abstainRoot, null, null, null,
        List.of("spring-data-repository-contract"));
    assertEquals("org.springframework.data.jpa.repository.query.AbstractStringBasedJpaQuery#execute",
        delegationCallee(abstainFacts, "demo.AccountRepository#findAll"),
        "the unparseable clause abstains, no definite shadow exists, and the"
            + " repository lane's UNPROVABLE is the ADMISSION — the occurrence is"
            + " query-annotated and the delegation REROUTES to the string-query"
            + " machinery (a declared method's fact redirects, never disappears)");
    // Arm 2 — the abstention PLUS the unique same-package Query: the definite rung-3
    // SHADOWED wins over the collected flag and the decline MINTS the fact.
    Path shadowRoot = springRoot("real-abstain-shadow/src/main/java");
    write(shadowRoot, "demo/Account.java", "package demo; public class Account {}\n");
    write(shadowRoot, "demo/Query.java",
        "package demo;\npublic @interface Query { String value(); }\n");
    write(shadowRoot, "demo/AccountRepository.java",
        "package demo;\n"
        + "import org.springframework.data.jpa.repository.*;\n"
        + "public interface AccountRepository\n"
        + "    extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {\n"
        + "  @Query(\"select a from Account a\")\n"
        + "  <@SuppressWarnings(\"x\") Query> java.util.List<Account> findAll();\n"
        + "}\n");
    SemanticCallFacts shadowFacts = analyzeSpring(shadowRoot, null, null, null,
        List.of("spring-data-repository-contract"));
    assertEquals("org.springframework.data.jpa.repository.support.SimpleJpaRepository#findAll",
        delegationCallee(shadowFacts, "demo.AccountRepository#findAll"),
        "the same-package Query shadow is DEFINITE and beats the collected 2b"
            + " abstention — the decline mints the delegation fact");
  }

  /** GROUP D / CR-…954 (route lane): the marker evidence carries the health reasons (the fact-level propagation). */
  @Test
  void markerEvidenceCarriesHealthReasons() throws IOException {
    Path root = root("health-reasons");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null,
        temp.resolve("health-reasons/src/test/java"));
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    String reasons = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("framework_entrypoint"))
        .filter(item -> item.callee().equals(CALLEE))
        .flatMap(item -> item.evidence().stream())
        .filter(evidence -> evidence.attributes().containsKey("javacRouteAbstentionDiagnostics"))
        .map(evidence -> evidence.attributes().get("javacRouteAbstentionDiagnostics"))
        .findFirst().orElse("");
    if (!reasons.contains("missing_declared_root:")) {
      throw new AssertionError("the marker evidence must carry the health"
          + " reasons on an unhealthy walk; got [" + reasons + "]; facts: "
          + facts.frameworkFacts());
    }
  }

  // ------------------------------------------------------------------
  // ROUND 4 (CodeRabbit round-4, PLAN-264_17..26, GROUP C): the binary
  // consults. C1 — the nested prefix's classfile is all-$
  // (`other/Holder$Child.class`), never slash-nested; C2 — a MISSING
  // dependency entry is not a searched supplier (only AVAILABLE inputs
  // count; an all-missing list behaves as the empty classpath, §1a).
  // ------------------------------------------------------------------

  /**
   * R4-6: `import other.Holder.Child.*;` with the prefix's classfile
   * compiled as `other/Holder$Child.class` on applicationClasses — the
   * type branch must probe the `$`-joined spellings and find the
   * binary prefix: SUPPLIES, UNPROVABLE with the marker. RED (today
   * both lookups use the slash spelling, miss, and a DECLARED
   * (present, empty) dependency entry makes the consult enumerable
   * ⇒ PROVEN with no marker).
   */
  @Test
  void nestedBinaryPrefixIsSupplier() throws IOException {
    Path root = root("nested-binary-prefix");
    Path classes = temp.resolve("nested-binary-prefix/classes");
    compileClasses(classes, "other",
        "package other;\npublic class Holder {\n"
        + "  public static class Child { }\n"
        + "}\n");
    Path declaredEmptyDep = temp.resolve("nested-binary-prefix/declared-empty-dep");
    Files.createDirectories(declaredEmptyDep);
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import other.Holder.Child.*;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id("nested-binary-prefix")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("wildcard-264")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", root, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspath(List.of(declaredEmptyDep))
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"));
    SemanticCallFacts facts =
        new JavaAnalysisAdapter().analyze(builder.build(), AnalysisGraph.empty());
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the nested prefix's binary classfile is other/Holder$Child.class:"
            + " the $-joined spelling makes the type branch SUPPLY — UNPROVABLE"
            + " with the marker");
  }

  /**
   * R4-7: a MISSING optional dependency JAR is not a searched supplier
   * — `import com.thirdparty.*;` with only a missing entry on the
   * classpath keeps the §1a carve-out (supplier present, UNPROVABLE
   * with the marker). RED (today the missing entry counts as
   * binaryDeclared, the consult reports absent, and the ladder PROVES
   * with no marker).
   */
  @Test
  void missingJarIsNotASearchedSupplier() throws IOException {
    Path root = root("missing-jar-unsearched");
    // NO available binary input at all: the applicationClasses path is
    // absent (declared-absent, §1a) and the one dependency entry is a
    // nonexistent JAR — an all-missing list behaves as the empty classpath.
    Path classes = temp.resolve("missing-jar-unsearched/nonexistent-classes");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import com.thirdparty.*;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id("missing-jar-unsearched")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("wildcard-264")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", root, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspath(List.of(classes.resolve("missing-optional.jar")))
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"));
    SemanticCallFacts facts =
        new JavaAnalysisAdapter().analyze(builder.build(), AnalysisGraph.empty());
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "a missing optional JAR is declared-absent (§1a), not a searched"
            + " supplier: the thirdparty prefix stays unenumerable — UNPROVABLE"
            + " with the marker (an all-missing classpath behaves as the empty"
            + " classpath)");
  }

  /**
   * R4-10 / P1 (supplier side): a cross-package PROTECTED member type
   * is NOT a supplier through a type-on-demand import —
   * `import other.Holder.*;` with a protected `@interface Path` on
   * Holder leaves the canonical free (P1 reflection receipt: javac
   * binds jakarta.ws.rs.Path; the PUBLIC control errors ambiguous).
   * PROVEN: trusted, no marker. RED on both (today
   * `accessibleMemberSupplies` admits protected unconditionally ⇒
   * supplier present ⇒ UNPROVABLE with the marker).
   */
  @Test
  void crossPackageProtectedMemberIsNotASupplier() throws IOException {
    Path root = root("protected-not-supplier");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
        + "  protected @interface Path { String value() default \"\"; }\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import other.Holder.*;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "JLS 6.6.2: a protected member type is not importable at an"
            + " import site by a non-subclass importer (P1): no supplier,"
            + " the canonical is PROVEN");
  }

  /**
   * R4-10 / P7 (kind gate): a PROTECTED member type INHERITED into the
   * prefix, with an accessible static FIELD of the same name — the
   * import binds the FIELD (P7: javac errors `cannot find symbol: class
   * Query` on the import line for the type; the field imports cleanly),
   * so the kind gate answers FIELD and the canonical is free: PROVEN,
   * no marker. RED on the paths (today the inherited consult admits
   * the protected member ⇒ TYPE ⇒ NOT_WILDCARD_BOUND ⇒ untrusted).
   */
  @Test
  void protectedInheritedMemberKindGateAnswersField() throws IOException {
    Path root = root("protected-kind-field");
    write(root, "other/Parent.java",
        "package other;\npublic class Parent {\n"
        + "  protected @interface Path { String value() default \"\"; }\n"
        + "}\n");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder extends Parent {\n"
        + "  public static String Path = \"field\";\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import static other.Holder.Path;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the accessible FIELD binds (the protected inherited type is not"
            + " importable): the kind gate answers FIELD, the ladder"
            + " continues — PROVEN");
  }

  /**
   * Round-6 boundary fix: an UNINITIALIZED field —
   * {@code public static String Path;} — is still a declarator (the
   * name ends exactly at the statement's semicolon); the kind gate
   * answers FIELD and the ladder continues. RED before the terminator
   * scan ran to the semicolon.
   */
  @Test
  void uninitializedFieldStaticImportContinues() throws IOException {
    Path root = root("uninitialized-field-static");
    write(root, "other/Parent.java",
        "package other;\npublic class Parent {\n"
        + "  protected @interface Path { String value() default \"\"; }\n"
        + "}\n");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder extends Parent {\n"
        + "  public static String Path;\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import static other.Holder.Path;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the uninitialized static field imports cleanly: FIELD, the"
            + " canonical is free — PROVEN");
  }

  /**
   * Round-6 staticness fold: a NON-STATIC member class inherited into
   * the static-on-demand base is NOT a supplier (JLS 7.5.4 imports
   * static members only) — the canonical is PROVEN. RED before the
   * filter threaded through the inherited consult.
   */
  @Test
  void staticOnDemandInheritedNonStaticMemberIsNoSupplier() throws IOException {
    Path root = root("static-od-inherited-nonstatic");
    write(root, "other/Parent.java",
        "package other;\npublic class Parent {\n"
        + "  public class Path { }\n"
        + "}\n");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder extends Parent { }\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import static other.Holder.*;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "a non-static member class is not imported through the"
            + " static-on-demand form: no supplier, PROVEN");
  }

  // ------------------------------------------------------------------
  // ROUND 7 (CodeRabbit round-7, PLAN_264_27..31, GROUP J/N/O/T): the
  // whitespace-import normalization, the kind-gate hiding/field
  // discipline, the rung-5 tri-state, and the two hardenings.
  // ------------------------------------------------------------------

  /**
   * R7-10: `import other . *;` (whitespace around the dots) is legal
   * Java — the normalized cache must see the competitor package. The
   * cross-package public Path is a supplier: UNPROVABLE with the
   * marker. RED (today the extractor misses the import, no supplier,
   * PROVEN with no marker).
   */
  @Test
  void whitespaceImportSeesCompetingSupplier() throws IOException {
    Path root = root("whitespace-import-supplier");
    write(root, "other/Path.java",
        "package other;\npublic @interface Path { String value() default \"\"; }\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import other . * ;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the whitespace import is normalized into the cache: the"
            + " competitor supplier is present — UNPROVABLE with the marker");
  }

  /**
   * R7-1: `import static com . x . Outer . Path;` (whitespace) is a
   * single-static TYPE import — NOT wildcard-bound. RED on the paths
   * (today the extractor misses it, the ladder runs, and PROVEN
   * trusts the method value).
   */
  @Test
  void whitespaceStaticImportIsNotWildcardBound() throws IOException {
    Path root = root("whitespace-static-import");
    write(root, "com/x/Outer.java",
        "package com.x;\npublic class Outer {\n"
        + "  public @interface Path { String value() default \"\"; }\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import static com . x . Outer . Path ;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the whitespace static import is normalized and resolved: the"
            + " type provably binds — NOT wildcard-bound, no marker");
  }

  /**
   * R7-12 (the P12 hiding shape): a PRIVATE direct member type plus an
   * accessible static field HIDES the inherited public member for the
   * import — the field imports cleanly, the canonical binds (P12
   * reflection receipt): PROVEN, no marker. RED on the paths (today
   * the inherited consult returns TYPE first and declines).
   */
  @Test
  void privateDirectMemberHidesInheritedForImport() throws IOException {
    Path root = root("hiding-private-direct");
    write(root, "other/Parent.java",
        "package other;\npublic class Parent {\n"
        + "  public @interface Path { String value() default \"\"; }\n"
        + "}\n");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder extends Parent {\n"
        + "  private @interface Path { String value() default \"\"; }\n"
        + "  public static String Path = \"field\";\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import static other.Holder.Path;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the private direct member HIDES Parent's for the import (JLS"
            + " 8.5, access-independent): the field imports, the canonical"
            + " is free — PROVEN");
  }

  /**
   * R7-12 GUARD: the hiding-public shape still SHADOWS — the direct
   * member is inherited-into-package-visible and resolves the import
   * to the type. Green today and post-fix.
   */
  @Test
  void publicDirectMemberHidesInheritedAsType() throws IOException {
    Path root = root("hiding-public-direct");
    write(root, "other/Parent.java",
        "package other;\npublic class Parent {\n"
        + "  public @interface Path { String value() default \"\"; }\n"
        + "}\n");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder extends Parent {\n"
        + "  public @interface Path { String value() default \"\"; }\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import static other.Holder.Path;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the public direct member resolves the import to the type:"
            + " NOT wildcard-bound");
  }

  /**
   * R7-14: `static public String Path = "field";` (modifier order) —
   * the full declarator modifier list is read; the field imports and
   * the canonical is free: PROVEN. RED on the paths.
   */
  @Test
  void staticPublicFieldOrderIsAccessible() throws IOException {
    Path root = root("static-public-order");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
        + "  private @interface Path { String value() default \"\"; }\n"
        + "  static public String Path = \"field\";\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import static other.Holder.Path;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the modifier list is read around the declarator regardless of"
            + " order: the field imports — PROVEN");
  }

  /**
   * R7-13: a method-local variable (`int Scheduled = 0;` inside
   * `public static void init()`) and a static-initializer local are
   * NOT fields — the member-level brace-depth rule rejects them; the
   * declared member type is the import's only candidate: the
   * ABSTENTION. RED on the marker (today the local reads as a field
   * and the ladder continues to PROVEN).
   */
  @Test
  void methodLocalVariableIsNotAField() throws IOException {
    Path root = root("local-var-not-field");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
        + "  private @interface Path { String value() default \"\"; }\n"
        + "  public static void init() {\n"
        + "    int Path = 0;\n"
        + "  }\n"
        + "  static {\n"
        + "    int Path = 0;\n"
        + "  }\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import static other.Holder.Path;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "locals (method-body and static-initializer) are not fields:"
            + " the private member type is the import's only candidate —"
            + " the ABSTENTION");
  }

  /**
   * R7-15: `class Usage extends Base implements Flag` — the extends
   * slice ends at top-level implements; Base resolves and its member
   * shadows: SHADOWED, no marker. RED on the paths (today the slice
   * reads `Base implements Flag` as one name and abstains).
   */
  @Test
  void extendsSliceEndsAtImplements() throws IOException {
    Path root = root("extends-implements-slice");
    write(root, "demo/Base.java",
        "package demo;\npublic class Base {\n"
        + "  public @interface Path { String value() default \"\"; }\n"
        + "}\n");
    write(root, "demo/Flag.java",
        "package demo;\npublic interface Flag { }\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends Base implements Flag {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the extends slice ends at top-level implements: Base's member"
            + " Path shadows — SHADOWED, no marker");
  }

  /**
   * Round-9 (the depth-aware permits boundary): `permits` inside an
   * annotation argument of the extends-clause's generic bound must NOT
   * end the slice — `extends Base<@Mark(permits = 1) String>
   * implements Flag` slices to `Base`, whose member shadows. RED
   * before the top-level lookup (keywordIndexAfter ended the slice
   * inside the annotation argument and the resolution abstained).
   */
  @Test
  void permitsInAnnotationArgumentDoesNotEndSlice() throws IOException {
    Path root = root("permits-argument-slice");
    write(root, "demo/Mark.java",
        "package demo;\npublic @interface Mark { int permits(); }\n");
    write(root, "demo/Base.java",
        "package demo;\npublic class Base<T> {\n"
        + "  public @interface Path { String value() default \"\"; }\n"
        + "}\n");
    write(root, "demo/Flag.java",
        "package demo;\npublic interface Flag { }\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage"
        + " extends Base<@Mark(permits = 1) String> implements Flag {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the top-level permits lookup does not end inside the annotation"
            + " argument: Base resolves and its member shadows — SHADOWED,"
            + " no marker");
  }

  /**
   * R7-16: an UNREADABLE package directory inside a readable  /**
   * R7-16: an UNREADABLE package directory inside a readable
   * applicationClasses root must NOT read as absent — rung 5 degrades
   * to UNPROVABLE (a PROVEN over an unreadable shadow consult is the
   * CR-…197 class). RED on the marker (today UNREADABLE falls
   * through and the ladder PROVES).
   */
  @Test
  void unreadableDeepBinaryLookupDegrades() throws IOException {
    Path root = root("unreadable-deep-binary");
    Path classes = temp.resolve("unreadable-deep-binary/classes");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    Path demoDir = classes.resolve("demo");
    Files.createDirectories(demoDir);
    Files.writeString(demoDir.resolve("Path.class"), "stub");
    // the PACKAGE directory itself becomes unreadable — the deep
    // lookup the root-only health gate cannot see
    demoDir.toFile().setReadable(false, false);
    demoDir.toFile().setExecutable(false, false);
    // the root-skip discipline (the R2-9 precedent): a privileged user
    // bypasses the permission bits — the cell runs only where the
    // unreadability is EFFECTIVE
    org.junit.jupiter.api.Assumptions.assumeTrue(
        !java.nio.file.Files.isReadable(demoDir),
        "permission bits are ineffective (privileged user) — the root-skip"
            + " discipline");
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id("unreadable-deep-binary")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("wildcard-264")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", root, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"));
    SemanticCallFacts facts =
        new JavaAnalysisAdapter().analyze(builder.build(), AnalysisGraph.empty());
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "an unreadable package-level lookup never reads as absent: rung 5"
            + " degrades to UNPROVABLE (never a PROVEN over an unreadable"
            + " shadow consult)");
    String reasons = facts.frameworkFacts().stream()
        .flatMap(item -> item.evidence().stream())
        .filter(evidence -> evidence.attributes().containsKey("javacRouteAbstentionDiagnostics"))
        .map(evidence -> evidence.attributes().get("javacRouteAbstentionDiagnostics"))
        .findFirst().orElse("");
    assertTrue(reasons.contains("unreadable_binary_lookup:demo/Path.class"),
        "the deep lookup failure rides the marker evidence's fact-level"
            + " diagnostics; got [" + reasons + "]");
  }

  /**
   * R7-17: the inherited-Consumes shadow cell asserts the surviving
   * route FIRST — a dropped route must fail the cell, not pass the
   * consumes check vacuously (the fixture mirrors the body-form cell
   * above; the Path value must still be trusted).
   */
  @Test
  void inheritedMediaShadowRouteSurvives() throws IOException {
    Path root = root("media-shadow-survives");
    write(root, "demo/Base.java",
        "package demo;\npublic class Base {\n"
        + "  public @interface Consumes { String[] value() default {}; }\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends Base {\n"
        + "  @Path(\"/items\") @Consumes(\"text/csv\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertRouteConsumes(facts, CALLEE, List.of());
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the inherited member binds the Consumes (provably not canonical),"
            + " the route value survives");
  }

  /**
   * R7-18: the no-arg body-call anchor keeps a same-name call in the
   * body — `return h();` — so a parser selecting the LAST token fails
   * the cell.
   */
  @Test
  void noArgAnchorKeepsBodyCallPinned() throws IOException {
    Path root = root("anchor-body-call");
    write(root, "demo/Query.java",
        "package demo;\npublic @interface Query { String value(); }\n");
    write(root, "demo/Repo.java", """
        package demo;
        import org.springframework.data.jpa.repository.*;
        public interface Repo
            extends org.springframework.data.jpa.repository.JpaRepository<Object, Long> {
          @Query("select 1")
          <Query> java.util.List<Object> findAll ();
          default java.util.List<Object> callIt() { return findAll(); }
        }
        """);
    SemanticCallFacts facts = analyzeSpring(springRoot("anchor-body-call/src/main/java"),
        null, null, null, List.of("spring-data-repository-contract"));
    assertEquals("org.springframework.data.jpa.repository.query.AbstractStringBasedJpaQuery#execute",
        delegationCallee(facts, "demo.Repo#findAll"),
        "the anchor binds the DECLARATOR (the first token — the body's"
            + " return findAll(); must never win): the <Query> namesake"
            + " abstains the site, the occurrence is query-annotated (the"
            + " ADMISSION), and the delegation REROUTES to the string-query"
            + " machinery; facts: " + facts.frameworkFacts());
  }

  /**
   * Round-8 (the static-on-demand hiding fold): an INACCESSIBLE direct
   * member type on the base HIDES the inherited member for the
   * import — the inherited consult never runs, no supplier: PROVEN.
   * RED (today the direct check fails and the hidden inherited member
   * supplies — a false marker).
   */
  @Test
  void staticOnDemandInaccessibleDirectMemberHidesInherited() throws IOException {
    Path root = root("sod-hiding");
    write(root, "other/Parent.java",
        "package other;\npublic class Parent {\n"
        + "  public @interface Path { String value() default \"\"; }\n"
        + "}\n");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder extends Parent {\n"
        + "  private @interface Path { String value() default \"\"; }\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import static other.Holder.*;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the inaccessible direct member HIDES Parent's for the import"
            + " (JLS 8.5): no supplier — PROVEN");
  }

  /**
   * Round-8 (the assignment-expression guard): `public static int
   * dummy = (Path = 0);` is an assignment inside another field's
   * initializer — NOT a field of the name. The private member type is
   * the import's only candidate: the ABSTENTION. RED (today the scan
   * reads `Path =` as a declarator and the ladder continues to
   * PROVEN).
   */
  @Test
  void assignmentInInitializerIsNotAField() throws IOException {
    Path root = root("assignment-not-field");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
        + "  private @interface Path { String value() default \"\"; }\n"
        + "  public static int dummy;\n"
        + "  public static int other = (dummy = 0) + (Path = 1);\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import static other.Holder.Path;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the assignment expression is not a field declaration: the"
            + " private member type is the import's only candidate — the"
            + " ABSTENTION");
  }

  // ------------------------------------------------------------------
  // ROUND 10 (the verification pass of 2026-12-17 04:03Z, the
  // pre-publication fix list): the grammar, identity, and binary
  // tri-state cells. One RED cell per finding plus the pairwise
  // guards from the plan-review fold 9.
  // ------------------------------------------------------------------

  /** R10-1: a VALUE-nested `@Wrap(@Path("/leak"))` is not applied — the route keeps the class path and the marker. RED. */
  @Test
  void valueNestedWrapIsNotTrusted() throws IOException {
    Path root = root("value-nested-wrap");
    write(root, "demo/Wrap.java",
        "package demo;\nimport jakarta.ws.rs.Path;\n"
        + "public @interface Wrap { Path[] value(); }\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Wrap(@Path(\"/leak\")) @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "a value-nested @Path is not applied to the method: untrusted,"
            + " the marker kept");
  }

  
  
  /**
   * R18-4 (the route-lane pin): a SUBSEQUENT annotation with
   * whitespace-dotted qualified name (`@demo . Label(1)`) between the
   * wildcard @Path and the method — the applied walk consumes the
   * spaced name segment by segment. RED before: the dot-scan without
   * whitespace tolerance derailed the walk and the method route
   * abstained.
   */
  @Test
  void whitespaceDottedAnnotationDoesNotDerailAppliedScan() throws IOException {
    Path root = root("whitespace-dotted-route");
    write(root, "demo/Label.java",
        "package demo;\npublic @interface Label { int value(); }\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET @demo . Label(1)"
        + " public String h(String r) { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the whitespace-dotted annotation ends where it should: the"
            + " wildcard @Path is applied to the method — PROVEN, no"
            + " marker");
  }

  /**
   * R20: a source spelling written `other.Outer$Base` is a LITERAL
   * identifier name — it never names the NESTED `Outer.Base` (the
   * $-form is the internal binary name). With only the nested Base
   * declared, the spelling abstains (marker), never resolves to the
   * nested type and suppresses the marker.
   */
  @Test
  void nestedTypeDoesNotMatchDollarSpelling() throws IOException {
    Path root = root("dollar-spelling-decline");
    write(root, "other/Outer.java",
        "package other;\npublic class Outer {\n"
        + "  public static class Base {\n"
        + "    public @interface Path { String value() default \"\"; }\n"
        + "  }\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage"
        + " extends other.Outer$Base {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the $-spelling never names the nested type: the resolution"
            + " abstains with the marker, never a fabricated shadow");
  }

  /**
   * R20 (guard): the DOTTED spelling of the nested type still
   * resolves — the containment-chain form carries it (SHADOWED).
   */
  @Test
  void nestedTypeDottedSpellingStillResolves() throws IOException {
    Path root = root("dollar-spelling-guard");
    write(root, "other/Outer.java",
        "package other;\npublic class Outer {\n"
        + "  public static class Base {\n"
        + "    public @interface Path { String value() default \"\"; }\n"
        + "  }\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage"
        + " extends other.Outer.Base {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the dotted spelling resolves the nested Base: its member"
            + " shadows — SHADOWED, no marker");
  }

  /**
   * R19: the AMBIGUOUS head — two same-package top-level `Outer`
   * declarations and a competing package-qualified `Outer.Base`
   * type: the head consult abstains, never falls through to the
   * package reading and fabricates the canonical verdict.
   */
  @Test
  void ambiguousHeadAbstains() throws IOException {
    Path root = root("ambiguous-head");
    write(root, "demo/Outer.java",
        "package demo;\npublic class Outer { }\n");
    write(root, "demo/OuterAgain.java",
        "package demo;\npublic class Outer { }\n");
    write(root, "Outer/Base.java",
        "package Outer;\npublic class Base {\n"
        + "  public @interface Path { String value() default \"\"; }\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends Outer.Base {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the duplicate same-package Outer heads are the ambiguity: the"
            + " package reading never runs — abstain with the marker");
  }

  /**
   * R19: a top-level type LITERALLY named `Outer$Base` — the dotted
   * spelling `demo.Outer.Base` must NOT match it (only the nesting
   * joins convert, a literal `$` inside one identifier is preserved).
   */
  @Test
  void literalDollarTypeNameIsNotDotted() throws IOException {
    Path root = root("literal-dollar-type");
    write(root, "demo/Outer$Base.java",
        "package demo;\npublic class Outer$Base {\n"
        + "  public @interface Path { String value() default \"\"; }\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage"
        + " extends demo.Outer.Base {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the containment chain keeps `Outer$Base` verbatim: the dotted"
            + " spelling never matches — abstain with the marker");
  }

  /**
   * R19 (guard): the literal `$` type name spelled LITERALLY in the
   * extends — the exact declared match still resolves (SHADOWED).
   */
  @Test
  void literalDollarTypeNameSpelledLiterallyResolves() throws IOException {
    Path root = root("literal-dollar-type-literal");
    write(root, "demo/Outer$Base.java",
        "package demo;\npublic class Outer$Base {\n"
        + "  public @interface Path { String value() default \"\"; }\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage"
        + " extends demo.Outer$Base {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the exact $-spelling resolves: the member shadows — SHADOWED,"
            + " no marker");
  }

  /**
   * R19: the DECLARED binary entry itself is an inaccessible-symlink
   * target — the entry probe is undeterminable (exists and notExists
   * both false): the lookup FAILS (UNPROVABLE with the marker), never
   * a searchable-parent-confirmed absence.
   */
  @Test
  void declaredEntrySymlinkIsLookupFailure() throws IOException {
    Path root = root("declared-entry-symlink");
    Path classes = temp.resolve("declared-entry-symlink/classes");
    Path hidden = temp.resolve("declared-entry-symlink/hidden");
    // R20: the entry points INSIDE the unsearchable directory — the
    // symlink resolution itself fails (exists AND notExists both
    // false), which is the case the entry-level discrimination gates.
    Path inner = hidden.resolve("inner");
    java.nio.file.Files.createDirectories(inner.resolve("demo"));
    java.nio.file.Files.writeString(
        inner.resolve("demo").resolve("Path.class"), "stub");
    hidden.toFile().setReadable(false, false);
    hidden.toFile().setExecutable(false, false);
    java.nio.file.Files.createSymbolicLink(classes, inner);
    org.junit.jupiter.api.Assumptions.assumeTrue(
        !java.nio.file.Files.isReadable(hidden),
        "permission bits are ineffective (privileged user) — the"
            + " declared-entry symlink discipline");
    org.junit.jupiter.api.Assertions.assertFalse(java.nio.file.Files.exists(classes),
        "the entry probe is undeterminable: exists() is false");
    org.junit.jupiter.api.Assertions.assertFalse(java.nio.file.Files.notExists(classes),
        "the entry probe is undeterminable: notExists() is false too");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id("declared-entry-symlink")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("wildcard-264")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", root, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"));
    SemanticCallFacts facts =
        new JavaAnalysisAdapter().analyze(builder.build(), AnalysisGraph.empty());
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the undeterminable declared entry is the lookup FAILURE:"
            + " UNPROVABLE with the marker, never a confirmed absence");
    String reasons = facts.frameworkFacts().stream()
        .filter(item -> item.callee() != null && item.callee().equals(CALLEE))
        .filter(item -> item.relationshipType().equals("framework_entrypoint"))
        .flatMap(item -> item.evidence().stream())
        .filter(evidence -> evidence.attributes().containsKey("javacRouteAbstentionDiagnostics"))
        .map(evidence -> evidence.attributes().get("javacRouteAbstentionDiagnostics"))
        .findFirst().orElse("");
    assertTrue(reasons.contains("unreadable_binary_lookup:demo/Path.class"),
        "the entry failure rides the AFFECTED route marker's evidence"
            + " with the exact relative path; got [" + reasons + "]");
  }

  /**
   * R18-8: the head-qualified extends — `import other.Outer;` makes
   * `Outer.Base` a TYPE qualification (JLS 6.5.2): the member walk
   * resolves Base inside Outer, its member Path shadows — SHADOWED.
   * RED before: the package reading found no `Outer.Base` and the
   * ladder abstained.
   */
  @Test
  void importedQualifierResolvesMemberType() throws IOException {
    Path root = root("imported-qualifier");
    write(root, "other/Outer.java",
        "package other;\npublic class Outer {\n"
        + "  public static class Base {\n"
        + "    public @interface Path { String value() default \"\"; }\n"
        + "  }\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import other.Outer;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends Outer.Base {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the imported qualifier resolves Outer.Base through the member"
            + " walk: its member shadows — SHADOWED, no marker");
  }

  /**
   * R18-8 (decline): the same spelling WITHOUT the import — the head
   * `Outer` names no type in scope, and no `Outer` package exists: the
   * resolution fails and the ladder abstains (marker), never a
   * fabricated package hit.
   */
  @Test
  void unimportedQualifierAbstains() throws IOException {
    Path root = root("unimported-qualifier");
    write(root, "other/Outer.java",
        "package other;\npublic class Outer {\n"
        + "  public static class Base {\n"
        + "    public @interface Path { String value() default \"\"; }\n"
        + "  }\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends Outer.Base {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the type-less head leaves the package reading, which finds"
            + " nothing: abstain with the marker");
  }

  /**
   * R18-10 (decline): a package directory LITERALLY named `a$b` with
   * top-level Base — the importer's `extends a.b.Base` (a REAL dotted
   * package that exists without Base) must NOT resolve a$b.Base. RED
   * before: the blanket `$`→`.` conflation matched and fabricated the
   * shadow.
   */
  @Test
  void literalDollarPackageIsNotDotted() throws IOException {
    Path root = root("literal-dollar-package");
    write(root, "a$b/Base.java",
        "package a$b;\npublic class Base {\n"
        + "  public @interface Path { String value() default \"\"; }\n"
        + "}\n");
    write(root, "a/b/Other.java",
        "package a.b;\npublic class Other { }\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends a.b.Base {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the structural dotted form keeps the package verbatim:"
            + " a$b.Base never matches the dotted a.b.Base — abstain");
  }

  /**
   * R18-10 (guard): the `a$b` package spelled LITERALLY in the extends
   * — the exact declared match still resolves (SHADOWED), the
   * structural derivation changed nothing for the direct spelling.
   */
  @Test
  void literalDollarPackageSpelledLiterallyResolves() throws IOException {
    Path root = root("literal-dollar-literal");
    write(root, "a$b/Base.java",
        "package a$b;\npublic class Base {\n"
        + "  public @interface Path { String value() default \"\"; }\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends a$b.Base {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the exact $-spelling resolves: Base's member shadows —"
            + " SHADOWED, no marker");
  }

  /**
   * R18-7: the member type lives on GRAND (two levels up) — the
   * single-static import still binds it in Java, so the kind gate
   * ABSTAINS (the superclass Parent has its own extends clause).
   * RED before: FIELD_OR_ERROR treated the live type import as a
   * field and the ladder fabricated a PROVEN.
   */
  @Test
  void grandparentMemberTypeAbstainsKindGate() throws IOException {
    Path root = root("grandparent-member-kind");
    write(root, "other/Grand.java",
        "package other;\npublic class Grand {\n"
        + "  public static @interface Path { String value() default \"\"; }\n"
        + "}\n");
    write(root, "other/Parent.java",
        "package other;\npublic class Parent extends Grand { }\n");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder extends Parent { }\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import static other.Holder.Path;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the level-two-and-beyond inherited set is UNENUMERABLE: the"
            + " kind gate abstains — never a FIELD verdict over a live"
            + " type import");
  }

  /**
   * R18-5: a MALFORMED one-segment static import is non-compilable
   * input — the prefix consult ABSTAINS (marker), never a
   * substring(0,-1) throw and never a silent skip that proves the
   * wildcard.
   */
  @Test
  void malformedStaticImportAbstains() throws IOException {
    Path root = root("malformed-static-import");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import static Path;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the unresolvable empty prefix makes the kind consult abstain"
            + " — the marker, never a throw");
  }

  /**
   * R18-12: a symlinked binary package whose target sits behind an
   * inaccessible directory — the probe is undeterminable (exists AND
   * notExists both false): the lookup FAILS (UNPROVABLE with the
   * marker), never a confirmed absence. RED before: exists()==false
   * read as ABSENT and the ladder PROVED over it.
   */
  @Test
  void inaccessibleSymlinkTargetIsLookupFailure() throws IOException {
    Path root = root("symlink-target");
    Path classes = temp.resolve("symlink-target/classes");
    Path hidden = temp.resolve("symlink-target/hidden");
    java.nio.file.Files.createDirectories(classes);
    java.nio.file.Files.createDirectories(hidden.resolve("demo"));
    java.nio.file.Files.writeString(
        hidden.resolve("demo").resolve("Path.class"), "stub");
    hidden.toFile().setReadable(false, false);
    hidden.toFile().setExecutable(false, false);
    java.nio.file.Files.createSymbolicLink(
        classes.resolve("demo"), hidden.resolve("demo"));
    org.junit.jupiter.api.Assumptions.assumeTrue(
        !java.nio.file.Files.isReadable(hidden.resolve("demo")),
        "permission bits are ineffective (privileged user) — the"
            + " symlink-target discipline");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id("symlink-target")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("wildcard-264")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", root, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"));
    SemanticCallFacts facts =
        new JavaAnalysisAdapter().analyze(builder.build(), AnalysisGraph.empty());
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "an undeterminable symlink-target probe is the lookup FAILURE:"
            + " UNPROVABLE with the marker, never a confirmed absence");
  }

  /** R18-13: the array-typed field — its OWN fixture. */
  @Test
  void arrayTypedFieldIsAField() throws IOException {
    Path root = root("field-array-typed");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
        + "  private @interface Path { String value() default \"\"; }\n"
        + "  public static String Path[];\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import static other.Holder.Path;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "an array-typed field is still a declarator: the field imports,"
            + " the canonical is free — PROVEN");
  }

  /** R18-13: the multi-declarator form — its OWN fixture. */
  @Test
  void laterDeclaratorIsAField() throws IOException {
    Path root = root("field-multi-declarator");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
        + "  private @interface Path { String value() default \"\"; }\n"
        + "  public static String a = \"\", Path = \"f\";\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import static other.Holder.Path;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "a later declarator after an initializer is still a declarator:"
            + " the segment-prefix discipline holds — PROVEN");
  }

  /** R18-13: the annotated declarator (with arguments) named Path — its OWN fixture. */
  @Test
  void annotatedDeclaratorNamedPathIsAField() throws IOException {
    Path root = root("field-annotated-declarator");
    write(root, "demo/Tag.java",
        "package demo;\npublic @interface Tag { int value(); }\n");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
        + "  private @interface Path { String value() default \"\"; }\n"
        + "  public static @Tag(1) String Path;\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import static other.Holder.Path;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "an argument-carrying annotation on the declarator never makes"
            + " the segment prefix dirty: the field imports — PROVEN");
  }
  /**
   * R10-6/R20 (re-derived under the P18 javac receipt): the prefix
   * `other.Holder$Inner` names a type LITERALLY named `Holder$Inner`
   * — javac 17 rejects the $-form as a reference to the NESTED type
   * (`cannot find symbol: class Holder$Inner`), so the prefix
   * resolves its OWN top-level TypeInfo for the member-depth check
   * (the round-10 machinery unchanged, the fixture corrected).
   */
  @Test
  void dollarNamedPrefixResolvesOwnType() throws IOException {
    Path root = root("dollar-prefix-own-type");
    write(root, "other/Holder$Inner.java",
        "package other;\npublic class Holder$Inner {\n"
        + "  private @interface Path { String value() default \"\"; }\n"
        + "  public static String Path = \"f\";\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import static other.Holder$Inner.Path;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the resolved TypeInfo (other.Holder$Inner) locates the body"
            + " opening: the field imports — PROVEN");
  }

  /** R10-7: an UNREADABLE directory under a readable root makes the supplier consult abstain. RED. */
  @Test
  void unreadableSupplierDirectoryAbstains() throws IOException {
    Path root = root("unreadable-supplier-dir");
    Path classes = temp.resolve("unreadable-supplier-dir/classes");
    Path otherDir = classes.resolve("other");
    java.nio.file.Files.createDirectories(otherDir);
    java.nio.file.Files.writeString(otherDir.resolve("Path.class"), "stub");
    otherDir.toFile().setReadable(false, false);
    otherDir.toFile().setExecutable(false, false);
    org.junit.jupiter.api.Assumptions.assumeTrue(
        !java.nio.file.Files.isReadable(otherDir),
        "permission bits are ineffective (privileged user) — the root-skip"
            + " discipline");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import other.*;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id("unreadable-supplier-dir")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("wildcard-264")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", root, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"));
    SemanticCallFacts facts =
        new JavaAnalysisAdapter().analyze(builder.build(), AnalysisGraph.empty());
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "an unreadable supplier directory is an unenumerable competitor:"
            + " UNPROVABLE with the marker");
  }

  /** R10-8 (P17): `extends permits.Base` — `permits` as a package name must not end the slice. RED. */
  @Test
  void permitsPackageNameDoesNotEndSlice() throws IOException {
    Path root = root("permits-package");
    write(root, "permits/Base.java",
        "package permits;\npublic class Base {\n"
        + "  public @interface Path { String value() default \"\"; }\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends permits.Base {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the positional permits boundary does not fire on the package"
            + " name: Base resolves, its member shadows — SHADOWED");
  }

  /** R10-9: a single-static TYPE import resolves the extends name before the same-package decoy. RED. */
  @Test
  void singleStaticTypeImportResolvesExtendsName() throws IOException {
    Path root = root("static-type-import-extends");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
        + "  public static class Base {\n"
        + "    public @interface Path { String value() default \"\"; }\n"
        + "  }\n"
        + "}\n");
    write(root, "demo/Base.java",
        "package demo;\npublic class Base { }\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import static other.Holder.Base;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends Base {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the single-static TYPE import resolves Base to Holder.Base (JLS"
            + " 6.4.1): its member shadows — SHADOWED, no marker");
  }

  /** R10-10: a readable-but-unsearchable ROOT is a lookup failure, never an absence. RED (root-skip discipline). */
  @Test
  void unsearchableRootIsLookupFailure() throws IOException {
    Path root = root("unsearchable-root");
    Path classes = temp.resolve("unsearchable-root/classes");
    java.nio.file.Files.createDirectories(classes.resolve("demo"));
    java.nio.file.Files.writeString(classes.resolve("demo/Path.class"), "stub");
    classes.toFile().setExecutable(false, false);
    org.junit.jupiter.api.Assumptions.assumeTrue(
        java.nio.file.Files.isReadable(classes)
            && !classes.toFile().canExecute(),
        "permission bits are ineffective (privileged user) — the root-skip"
            + " discipline");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id("unsearchable-root")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("wildcard-264")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", root, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"));
    SemanticCallFacts facts =
        new JavaAnalysisAdapter().analyze(builder.build(), AnalysisGraph.empty());
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "an unsearchable root cannot confirm absence: UNPROVABLE with the"
            + " marker and the fact-level unreadable_binary_lookup reason");
    String reasons = facts.frameworkFacts().stream()
        .flatMap(item -> item.evidence().stream())
        .filter(evidence -> evidence.attributes().containsKey("javacRouteAbstentionDiagnostics"))
        .map(evidence -> evidence.attributes().get("javacRouteAbstentionDiagnostics"))
        .findFirst().orElse("");
    assertTrue(reasons.contains("unreadable_binary_lookup:"),
        "the root-level failure rides the marker evidence; got [" + reasons + "]");
  }

  /** R10-11: a readable `.zip` dependency containing the classfile SHADOWS like a `.jar`. RED. */
  @Test
  void zipDependencyShadowsLikeJar() throws IOException {
    Path root = root("zip-dependency");
    Path classes = temp.resolve("zip-dependency/classes");
    java.nio.file.Files.createDirectories(classes);
    Path zip = classes.resolve("deps.zip");
    java.net.URI uri = java.net.URI.create("jar:" + zip.toUri());
    try (java.nio.file.FileSystem zipfs = java.nio.file.FileSystems.newFileSystem(
            uri, java.util.Map.of("create", "true"))) {
      java.nio.file.Files.createDirectories(zipfs.getPath("demo"));
      java.nio.file.Files.writeString(zipfs.getPath("demo/Path.class"), "stub");
    }
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id("zip-dependency")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("wildcard-264")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("zip-dependency/absent-classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", root, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspath(List.of(zip))
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"));
    SemanticCallFacts facts =
        new JavaAnalysisAdapter().analyze(builder.build(), AnalysisGraph.empty());
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "a readable .zip dependency is consulted exactly like a .jar:"
            + " the same-package classfile shadows — SHADOWED");
  }

  /**
   * R10-2: `<T extends java.io.Serializable & Runnable>` — the
   * intersection bound after a directly applied `@Query` keeps the
   * string-query target. RED (today the walk rejects `&` and the
   * query annotation is lost).
   */
  @Test
  void r10IntersectionBoundAfterAppliedQueryKeepsTarget() throws IOException {
    Path root = springRoot("r10-intersection-bound/src/main/java");
    write(root, "demo/Account.java", "package demo; public class Account {}\n");
    write(root, "demo/Repo.java", """
        package demo;
        import org.springframework.data.jpa.repository.*;
        public interface Repo
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          @Query("select a from Account a")
          <T extends java.io.Serializable & Runnable> java.util.List<Account> lookup();
        }
        """);
    SemanticCallFacts facts = analyzeSpring(root, null, null, null,
        List.of("spring-data-repository-contract"));
    assertEquals("org.springframework.data.jpa.repository.query.AbstractStringBasedJpaQuery#execute",
        delegationCallee(facts, "demo.Repo#lookup"),
        "the applied @Query with an intersection-bounded type parameter"
            + " keeps the string-query reroute; facts: " + facts.frameworkFacts());
  }


  /** R10-12 (guard hardening): the local-class fixture emits NO route facts at all. */
  @Test
  void localClassFixtureEmitsNoRouteFacts() throws IOException {
    Path root = root("local-no-route");
    write(root, "demo/Usage.java", """
        package demo;
        import jakarta.ws.rs.*;
        @jakarta.ws.rs.Path("/api") public class Usage {
          void m() {
            class Local {
              @jakarta.ws.rs.Path("/inner") @jakarta.ws.rs.GET
              public String h(String r) { return r; }
            }
          }
        }
        """);
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertTrue(facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("framework_entrypoint"))
        .toList().isEmpty(),
        "a method inside a local class mints no route fact of any shape;"
            + " facts: " + facts.frameworkFacts());
  }

  /** R10-13 (guard hardening): the Kafka lookalike guard filters callee(), not caller(). */
  @Test
  void kafkaLookalikeGuardFiltersCallee() throws IOException {
    Path root = springRoot("kafka-lookalike-callee/src/main/java");
    write(root, "demo/KafkaListener.java", """
        package demo;
        public @interface KafkaListener { String[] topics(); }
        """);
    write(root, "demo/Wildcard.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.kafka.annotation.*;
        @Component
        public class Wildcard {
          @KafkaListener(topics = "orders")
          public void onKafka(String message) { }
        }
        """);
    SemanticCallFacts facts = analyzeSpring(root, null, null, null,
        List.of("spring-listener-annotations"));
    assertTrue(facts.frameworkFacts().stream()
        .noneMatch(item -> item.relationshipType().equals("framework_entrypoint")
            && "demo.Wildcard#onKafka".equals(item.callee())),
        "the lookalike never emits: the guard filters on the callee so an"
            + " incorrect admission fails; facts: " + facts.frameworkFacts());
  }

  /** R12: `Holder` INHERITS `Base` from `Parent`; the single-static TYPE import resolves Parent.Base — its member shadows. RED before the declaring-type fix. */
  @Test
  void inheritedStaticTypeImportResolvesDeclaringType() throws IOException {
    Path root = root("inherited-static-type-import");
    write(root, "other/Parent.java",
        "package other;\npublic class Parent {\n"
        + "  public static class Base {\n"
        + "    public @interface Path { String value() default \"\"; }\n"
        + "  }\n"
        + "}\n");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder extends Parent { }\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import static other.Holder.Base;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends Base {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the single-static TYPE import resolves Base to Parent.Base (the"
            + " ACTUAL declaring type): its member shadows — SHADOWED");
  }

  /** R12: an entry behind an EXISTING-but-UNSEARCHABLE parent is the lookup FAILURE (their both-false probe), never an absence. RED (root-skip discipline). */
  @Test
  void unsearchableParentIsLookupFailure() throws IOException {
    Path root = root("unsearchable-parent");
    Path classes = temp.resolve("unsearchable-parent/classes");
    Path parentDir = classes.resolve("parent");
    java.nio.file.Files.createDirectories(parentDir);
    java.nio.file.Files.writeString(parentDir.resolve("demo"), "stub-dir");
    classes.toFile().setExecutable(false, false);
    parentDir.toFile().setExecutable(false, false);
    org.junit.jupiter.api.Assumptions.assumeTrue(
        java.nio.file.Files.isReadable(classes)
            && !classes.toFile().canExecute(),
        "permission bits are ineffective (privileged user) — the root-skip"
            + " discipline");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id("unsearchable-parent")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("wildcard-264")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(parentDir)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", root, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"));
    SemanticCallFacts facts =
        new JavaAnalysisAdapter().analyze(builder.build(), AnalysisGraph.empty());
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "an unsearchable parent cannot confirm absence: the entry lookup"
            + " FAILS — UNPROVABLE with the marker");
  }

  /**
   * R14/R16: the `permits.Base` package name AND the real clause in
   * ONE header — the INHERITED shadow from permits.Base is the
   * observable: Base declares the member, there is no same-package
   * namesake, so the rung-4 SHADOWED outcome PROVES the positional
   * iteration resolved permits.Base through both spellings.
   */
  @Test
  void permitsPackageAndClauseInOneHeader() throws IOException {
    Path root = root("permits-package-and-clause");
    write(root, "permits/Base.java",
        "package permits;\npublic class Base {\n"
        + "  public @interface Path { String value() default \"\"; }\n"
        + "}\n");
    write(root, "demo/Usage.java", """
        package demo;
        import jakarta.ws.rs.*;
        @jakarta.ws.rs.Path("/api")
        public sealed class Usage extends permits.Base permits Usage.Child {
          @Path("/items") @jakarta.ws.rs.GET public String h(String r) { return r; }
          public static final class Child extends Usage { }
        }
        """);
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the first permits is the package name, the second the real"
            + " clause: the positional iteration ends the slice at the"
            + " clause, permits.Base RESOLVES (its inherited member is"
            + " the rung-4 shadow — no same-package namesake exists, so"
            + " ONLY the boundary's resolution can produce this"
            + " SHADOWED)");
  }

  /**
   * R16: the DIRECT boundary differential — the comparison shape with
   * NO member in Base and NO namesake: the boundary working means the
   * slice ends cleanly at the clause and the ladder PROVES (no
   * marker); the boundary missing means the clause pollutes the
   * superclass spelling and the resolution ABSTAINS (marker). The
   * absence of the marker IS the direct boundary assertion.
   */
  @Test
  void comparisonBoundaryProvenDirectly() throws IOException {
    Path root = root("comparison-boundary-direct");
    write(root, "demo/Mark.java", """
        package demo;
        import java.lang.annotation.*;
        @Target(ElementType.TYPE_USE)
        public @interface Mark { boolean value(); }
        """);
    write(root, "demo/Base.java",
        "package demo;\npublic class Base<T> { }\n");
    write(root, "demo/Usage.java", """
        package demo;
        import jakarta.ws.rs.*;
        @jakarta.ws.rs.Path("/api")
        public sealed class Usage extends Base<@Mark(1 < 2) String>
            permits Usage.Child {
          @Path("/items") @jakarta.ws.rs.GET public String h(String r) { return r; }
          public static final class Child extends Usage { }
        }
        """);
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the boundary ends the slice at the real permits clause:"
            + " Base<@Mark(1 < 2) String> resolves through the"
            + " paren-shielded depth, the ladder PROVES the binding");
    // R17: the DIRECT boundary assertion — the returned index is the
    // clause's position in the raw header, immune to the generic-args
    // strip (a missed boundary returns -1; the package-name shape
    // returns the CLAUSE's index, never the package's).
    String header = "sealed class Usage extends Base<@Mark(1 < 2) String>"
        + " permits Usage.Child {";
    int boundary = WildcardBindingUniverse.positionalPermitsIndexForKindGate(header, 0);
    int expected = header.indexOf("permits Usage.Child");
    assertTrue(boundary == expected,
        "the boundary is the CLAUSE's index [" + expected + "], got ["
            + boundary + "]");
    assertTrue(
        WildcardBindingUniverse.positionalPermitsIndexForKindGate(
            "class Usage extends Base<@Mark(permits = 1) String> {", 0) < 0,
        "the annotation-argument permits is shielded by the paren depth");
  }

  /**
   * R16: the SUPPLIER path exercises the shared boundary —
   * `prefixHierarchyKindResolving` slices a prefix's extends clause
   * carrying a `permits` clause: the member kind resolves (TYPE)
   * through the clean slice, and the canonical stays wildcard-bound
   * (NOT wildcard-bound decline).
   */
  @Test
  void supplierPathWithPermitsClauseResolvesKind() throws IOException {
    Path root = root("supplier-permits-clause");
    write(root, "other/Parent.java", """
        package other;
        public class Parent {
          public static @interface Path { String value() default ""; }
        }
        """);
    write(root, "other/Holder.java", """
        package other;
        public sealed class Holder extends Parent permits Holder.Child {
          public static final class Child extends Holder { }
        }
        """);
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import static other.Holder.Path;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the supplier path's kind gate slices the extends clause at"
            + " the shared permits boundary and walks the HIERARCHY:"
            + " Path lives on Parent (no direct member on Holder), the"
            + " inherited consult resolves (TYPE) — NOT wildcard-bound,"
            + " no marker");
  }

  /** R14: the comparison fixture is VALID (boolean value, TYPE_USE target) and asserts the boundary directly. */
  @Test
  void comparisonInAnnotationArgumentDoesNotPoisonDepth() throws IOException {
    Path root = root("comparison-annotation-depth");
    write(root, "demo/Mark.java", """
        package demo;
        import java.lang.annotation.*;
        @Target(ElementType.TYPE_USE)
        public @interface Mark { boolean value(); }
        """);
    write(root, "demo/Base.java",
        "package demo;\npublic class Base<T> {\n"
        + "  public @interface Path { String value() default \"\"; }\n"
        + "}\n");
    write(root, "demo/Usage.java", """
        package demo;
        import jakarta.ws.rs.*;
        @jakarta.ws.rs.Path("/api")
        public sealed class Usage extends Base<@Mark(1 < 2) String>
            permits Usage.Child {
          @Path("/items") @jakarta.ws.rs.GET public String h(String r) { return r; }
          public static final class Child extends Usage { }
        }
        """);
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the `1 < 2` inside the annotation argument never increments the"
            + " generic depth: the real permits clause ends the slice,"
            + " Base resolves, its member shadows — SHADOWED, no marker");
  }

  /** R13: `extends permitsBase` — a plain identifier named permitsBase is never the clause keyword. */  /** R13: `extends permitsBase` — a plain identifier named permitsBase is never the clause keyword. */
  @Test
  void permitsNamedIdentifierIsNotTheClause() throws IOException {
    Path root = root("permits-named-identifier");
    write(root, "demo/permitsBase.java",
        "package demo;\npublic class permitsBase {\n"
        + "  public @interface Path { String value() default \"\"; }\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends permitsBase {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "permitsBase is one identifier, never the clause keyword:"
            + " permitsBase resolves, its member shadows — SHADOWED");
  }


  /** R13: an unsearchable ancestor ABOVE the immediate parent — the lookup fails, never reads absent (root-skip discipline). */
  @Test
  void unsearchableHigherAncestorIsLookupFailure() throws IOException {
    Path root = root("unsearchable-higher-ancestor");
    Path classes = temp.resolve("unsearchable-higher-ancestor/classes");
    Path top = classes.resolve("top");
    // R14: an intermediate level between the unsearchable ancestor and
    // the declared entry — the grandparent's searchability decides.
    Path middle = top.resolve("middle");
    Path leaf = middle.resolve("leaf");
    java.nio.file.Files.createDirectories(leaf);
    java.nio.file.Files.writeString(leaf.resolve("demo"), "stub");
    top.toFile().setExecutable(false, false);
    org.junit.jupiter.api.Assumptions.assumeTrue(
        java.nio.file.Files.isReadable(classes)
            && !top.toFile().canExecute(),
        "permission bits are ineffective (privileged user) — the root-skip"
            + " discipline");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id("unsearchable-higher-ancestor")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("wildcard-264")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(leaf)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", root, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"));
    SemanticCallFacts facts =
        new JavaAnalysisAdapter().analyze(builder.build(), AnalysisGraph.empty());
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "an unsearchable ancestor at any depth makes the missing entry"
            + " unprovable: UNPROVABLE with the marker and the fact-level"
            + " unreadable_binary_lookup reason");
    String reasons = facts.frameworkFacts().stream()
        .filter(item -> item.callee() != null && item.callee().equals(CALLEE))
        .filter(item -> item.relationshipType().equals("framework_entrypoint"))
        .flatMap(item -> item.evidence().stream())
        .filter(evidence -> evidence.attributes().containsKey("javacRouteAbstentionDiagnostics"))
        .map(evidence -> evidence.attributes().get("javacRouteAbstentionDiagnostics"))
        .findFirst().orElse("");
    assertTrue(reasons.contains("unreadable_binary_lookup:demo/Path.class"),
        "the ancestor failure rides the AFFECTED route marker's evidence"
            + " with the exact relative path; got [" + reasons + "]");
  }

  /** GROUP D / CR-…197: an unreadable (corrupt-jar) declared binary input fails the health gate. */  /** GROUP D / CR-…197: an unreadable (corrupt-jar) declared binary input fails the health gate. */  /** GROUP D / CR-…197: an unreadable (corrupt-jar) declared binary input fails the health gate. */  /** GROUP D / CR-…197: an unreadable (corrupt-jar) declared binary input fails the health gate. */  /** GROUP D / CR-…197: an unreadable (corrupt-jar) declared binary input fails the health gate. */
  @Test
  void unreadableBinaryInputFailsHealth() throws IOException {
    Path root = root("unreadable-binary");
    Path classes = temp.resolve("unreadable-binary/classes");
    Files.createDirectories(classes);
    Files.writeString(classes.resolve("broken.jar"), "not a jar");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id("unreadable-binary")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("wildcard-264")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", root, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspath(List.of(classes.resolve("broken.jar")))
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"));
    SemanticCallFacts facts =
        new JavaAnalysisAdapter().analyze(builder.build(), AnalysisGraph.empty());
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "a declared-but-unreadable binary input fails the health gate: the"
            + " proven verdict degrades to UNPROVABLE (never a PROVEN over an"
            + " unenumerable shadow consult)");
  }


  /** GROUP C / fresh-eyes MAJOR-1: a no-arg method WITHOUT a clause is PROVEN (the route carries the value, no marker). RED (the '(' anchor abstained every no-arg site). */
  @Test
  void noArgMethodWithoutClauseIsProven() throws IOException {
    Path root = root("noarg-proven");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h()"
        + " { return null; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "a no-argument method with no clause: the \"()\" anchor establishes"
            + " the declarator, PROVEN, no marker");
  }

  /** GROUP B / fresh-eyes MAJOR-2: an interface-enclosed member at nesting DEPTH 2 is implicitly public (the deepest encloser governs). */
  @Test
  void depthTwoInterfaceEncloserImplicitPublic() throws IOException {
    Path root = springRoot("depth2-interface/src/main/java");
    write(root, "demo/Account.java", "package demo; public class Account {}\n");
    write(root, "other/Super.java",
        "package other;\npublic class Super {\n"
        + "  public interface Holder {\n"
        + "    @interface Query { String value(); }\n"
        + "  }\n"
        + "}\n");
    write(root, "demo/AccountRepository.java",
        "package demo;\n"
        + "import org.springframework.data.jpa.repository.*;\n"
        + "public interface AccountRepository extends other.Super.Holder,\n"
        + "    org.springframework.data.jpa.repository.JpaRepository<Account, Long> {\n"
        + "  @Query(\"select a from Account a\")\n"
        + "  java.util.List<Account> findAll();\n"
        + "}\n");
    SemanticCallFacts facts = analyzeSpring(root, null, null, null,
        List.of("spring-bean-annotations", "spring-data-repository-contract"));
    assertEquals("org.springframework.data.jpa.repository.support.SimpleJpaRepository#findAll",
        delegationCallee(facts, "demo.AccountRepository#findAll"),
        "Holder (the DIRECT encloser, an interface) makes the member implicitly"
            + " public: the inherited namesake shadows (the fresh-eyes MAJOR-2"
            + " fix — the outermost-encloser read saw Super, a class)");
  }

  /** GROUP B / fresh-eyes MINOR-5: a RESOLVABLE commented-out import must not poison the set (the true RED masking shape). */
  @Test
  void resolvableCommentedImportIgnored() throws IOException {
    Path root = root("resolvable-comment");
    write(root, "other/Hidden.java",
        "package other;\npublic class Hidden {\n"
        + "  public @interface Path { String value() default \"\"; }\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "// import static other.Hidden.Path;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "a commented-out import (whose prefix RESOLVES and declares the member"
            + " type) is not an import: PROVEN, no marker");
  }


  /** R2-1: the `h ()` whitespace spelling anchors correctly (PROVEN, no marker). */
  @Test
  void whitespaceNoArgMethodIsProven() throws IOException {
    Path root = root("whitespace-noarg");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h ()"
        + " { return null; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE));
  }

  /** R2-1: a body `h()` call never steals the declarator anchor from `<Path> String h ()`. */
  @Test
  void bodyCallNeverStealsNoArgAnchor() throws IOException {
    Path root = root("body-call-anchor");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public <Path> String h ()"
        + " { return h(); }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the declarator's own clause anchors first: NAMESAKE, never the"
            + " same-name body call");
  }

  /** R2-3: a single-static import of an INHERITED static member type shadows (TYPE, not FIELD_OR_ERROR). */
  @Test
  void inheritedStaticImportKindIsType() throws IOException {
    Path root = quarkusRoot("inherited-static-kind/src/main/java");
    write(root, "other/Parent.java",
        "package other;\npublic class Parent {\n"
        + "  public @interface Vetoed { }\n"
        + "}\n");
    write(root, "other/Child.java",
        "package other;\npublic class Child extends Parent {}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import static other.Child.Vetoed;\n"
        + "import jakarta.enterprise.inject.*;\n"
        + "import io.quarkus.vertx.ConsumeEvent;\n"
        + "@Vetoed\n"
        + "public class Usage {\n"
        + "  @ConsumeEvent(\"orders\")\n"
        + "  public void onEvent(String message) { }\n"
        + "}\n");
    SemanticCallFacts facts = analyzeQuarkus(root, null, null, null,
        List.of("quarkus-consume-event-annotations"));
    assertTrue(facts.frameworkFacts().stream()
            .filter(item -> item.relationshipType().equals("framework_entrypoint"))
            .filter(item -> item.callee().equals("demo.Usage#onEvent"))
            .count() == 1,
        "the inherited static member type shadows the wildcard (JLS 7.5.1"
            + " through 8.2): NOT wildcard-bound, the veto does not fire;"
            + " facts: " + facts.frameworkFacts());
  }

  /** R2-4: a qualified spelling never falls back to an earlier same-simple-name top-level type. */
  @Test
  void qualifiedSpellingSkipsSimpleFallback() throws IOException {
    Path root = root("qualified-fallback");
    write(root, "other/Holder.java",
        "package other;\n"
        + "class Child {}\n"
        + "public class Holder {\n"
        + "  public static class Child {\n"
        + "    public @interface Path { String value() default \"\"; }\n"
        + "  }\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends other.Holder.Child {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the extends clause resolves the NESTED other.Holder.Child (whose"
            + " member Path shadows), never the earlier top-level other.Child");
  }

  /** R2-5: a package-private top-level type in another package does not supply. */
  @Test
  void crossPackagePackagePrivateNotSupplier() throws IOException {
    Path root = root("pkg-private-supplier");
    write(root, "other/Path.java",
        "package other;\n@interface Path { String value() default \"\"; }\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import other.*;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "package-private other.Path is not importable from demo: no"
            + " competing supplier, PROVEN");
  }

  /** R3-1 (correcting the R2-6 cell): a NON-STATIC type-on-demand import does NOT bring inherited members (javac 17) — PROVEN, value kept, no marker. */
  @Test
  void typeBranchInheritedMemberSupplies() throws IOException {
    Path root = root("type-branch-inherited");
    write(root, "other/Parent.java",
        "package other;\npublic class Parent {\n"
        + "  public @interface Path { String value() default \"\"; }\n"
        + "}\n");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder extends Parent {}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import other.Holder.*;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "a type-import-on-demand (JLS 7.5.2) imports only DECLARED member"
            + " types — javac 17 does not bind Holder's inherited Path"
            + " through it; PROVEN, no marker");
  }

  /** R3-1 companion: the STATIC on-demand form DOES import inherited members — abstain. */
  @Test
  void staticOnDemandInheritedStillSupplies() throws IOException {
    Path root = root("static-branch-inherited");
    write(root, "other/Parent.java",
        "package other;\npublic class Parent {\n"
        + "  public @interface Path { String value() default \"\"; }\n"
        + "}\n");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder extends Parent {}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import static other.Holder.*;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the STATIC on-demand form imports Holder's INHERITED public Path"
            + " (JLS 7.5.4 through 8.2): a competing supplier, abstain");
  }

  /** R3-2: a PRIVATE member never supplies, even in the same package. */
  @Test
  void privateMemberNeverSupplies() throws IOException {
    Path root = root("private-member");
    write(root, "demo/Holder.java",
        "package demo;\npublic class Holder {\n"
        + "  private @interface Path { String value() default \"\"; }\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import demo.Holder.*;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "a private member is accessible to no importer — even a same-package"
            + " one; PROVEN, no marker");
  }

  /** R3-3: a package-private inherited static member is not importable cross-package. */
  @Test
  void crossPackageInheritedStaticMemberNotSupplier() throws IOException {
    Path root = root("crosspkg-inherited-static");
    write(root, "other/Parent.java",
        "package other;\npublic class Parent {\n"
        + "  @interface Path { String value() default \"\"; }\n"
        + "}\n");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder extends Parent {}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import static other.Holder.*;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "other.Parent's package-private Path is not accessible to a demo"
            + " importer through the static on-demand form (JLS 7.5.4):"
            + " no competing supplier, PROVEN");
  }


  /** R3-3 follow-up: the INVERSE arrangement — a package-private member NOT inherited into the prefix is no supplier even to a same-package importer. */
  @Test
  void nonInheritedMemberNoSupplierForSamePackageImporter() throws IOException {
    Path root = root("inverse-inherited-static");
    write(root, "base/Parent.java",
        "package base;\npublic class Parent {\n"
        + "  @interface Path { String value() default \"\"; }\n"
        + "}\n");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder extends base.Parent {}\n");
    write(root, "base/Usage.java",
        "package base;\n"
        + "import static other.Holder.*;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    // The fixture's Usage lives in package base — its own callee identity.
    String callee = "base.Usage#h";
    assertRoutePaths(facts, callee, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, callee),
        "base.Parent's package-private Path is NOT inherited into other.Holder"
            + " (cross-package) — the import cannot supply it even to a base"
            + " importer; PROVEN, no marker");
  }

  // ------------------------------------------------------------------
  // ROUND 4 (CodeRabbit round-4, PLAN-264_17..25): RED cells, batch 2 —
  // GROUP G (identifier widening), GROUP D (the modifier window), and
  // the GROUP T precedence-cell rework. The GROUP E/F cells moved to
  // the FES scheduler lane (FrameworkEntrypointFactsTest) — nested and
  // $-named declaring types mint entrypoints there but are skipped by
  // the route lane. The local-class abstention arms are unobservable in
  // the lanes (the row-24 precedent — localClassMethodMintsNoRoute pins
  // the skip) and are dispositioned in RESOLUTION-264 rather than celled.
  // ------------------------------------------------------------------

  
  
  
  
  /**
   * R4-11 / fold-6: `import static other.$Holder.*;` is legal Java
   * and its member type IS a competing supplier (the P5 ambiguity
   * receipt) — the extractors must accept `$` in qualified segments
   * (the \p{javaJavaIdentifier} classes, the #250 precedent).
   * UNPROVABLE: marker kept. RED on the marker (today the ASCII
   * pattern skips the import and the ladder PROVES).
   */
  @Test
  void staticOnDemandDollarHolderImportIsSupplier() throws IOException {
    Path root = root("dollar-holder-import");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
        + "  public static class $Holder {\n"
        + "    public @interface Path { String value() default \"\"; }\n"
        + "  }\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import static other.Holder.$Holder.*;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "other.$Holder.Path is a competing supplier through the"
            + " static-on-demand import: UNPROVABLE with the marker");
  }

  /**
   * R4-8: the modifier window reads the COMPLETE declaration prefix —
   * `public` followed by 250 spaces still counts (the 200-char window
   * truncates it today). The cross-package public member is a
   * competing supplier: UNPROVABLE with the marker. RED on the marker.
   */
  @Test
  void longWhitespacePublicModifierStillDetected() throws IOException {
    Path root = root("long-whitespace-public");
    write(root, "other/Path.java",
        "package other;\npublic" + " ".repeat(250)
        + "@interface Path { String value() default \"\"; }\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import other.*;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the public modifier survives the whitespace gap: a competing"
            + " supplier is present — UNPROVABLE with the marker");
  }

  /**
   * R4-9: the declaration-boundary scan skips balanced annotation
   * arguments — `public @SuppressWarnings({"x"}) @interface Path`
   * keeps its `public` (today the annotation's `}` becomes the
   * boundary and the modifier is lost). The public member is a
   * competing supplier: UNPROVABLE with the marker. RED on the marker.
   */
  @Test
  void annotatedPublicDeclarationStillDetected() throws IOException {
    Path root = root("annotated-public");
    write(root, "other/Path.java",
        "package other;\n"
        + "public @SuppressWarnings({\"x\"})"
        + " @interface Path { String value() default \"\"; }\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import other.*;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the annotation argument does not end the declaration prefix:"
            + " public is detected, the supplier is present — UNPROVABLE");
  }

  // ------------------------------------------------------------------
  // ROUND 4: RED cells, batch 1 — the GROUP B kind gate and the B′

  /**
   * R4-2: a PRIVATE member type behind a single-static import — the
   * ONLY member of that name is inaccessible, the import line errors
   * (P10's family), the binding is unverifiable, and the kind gate
   * ABSTAINS (UNKNOWN ⇒ entryGate abstains ⇒ UNPROVABLE, marker
   * kept). RED on the marker (today hasDirectMember answers TYPE with
   * no accessibility consult ⇒ NOT_WILDCARD_BOUND ⇒ no marker).
   */
  @Test
  void privateMemberStaticImportAbstains() throws IOException {
    Path root = root("private-member-static");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
        + "  private @interface Path { String value() default \"\"; }\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import static other.Holder.Path;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the private member type is the import's only name candidate and is"
            + " inaccessible: the kind gate abstains (UNKNOWN), never a TYPE"
            + " decline");
  }

  /**
   * R4-3: the single-static INHERITED consult must check only the
   * PREFIX's own hierarchy — `Holder.Child.Path` imports the FIELD
   * when Child declares a static field and the annotation lives on
   * Holder's superclass (the lexical enclosing walk must not consult
   * Holder). The field binds (P2), the canonical is free: PROVEN, no
   * marker. RED on the paths (today the enclosing walk finds
   * Parent.Path ⇒ TYPE ⇒ NOT_WILDCARD_BOUND ⇒ untrusted /api).
   */
  @Test
  void singleStaticInheritedConsultStaysOnPrefixHierarchy() throws IOException {
    Path root = root("prefix-hierarchy-only");
    write(root, "other/Parent.java",
        "package other;\npublic class Parent {\n"
        + "  public @interface Path { String value() default \"\"; }\n"
        + "}\n");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder extends Parent {\n"
        + "  public static class Child {\n"
        + "    public static String Path = \"field\";\n"
        + "  }\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import static other.Holder.Child.Path;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the import binds the FIELD (Child's own hierarchy has no member"
            + " type): the canonical wildcard is free — PROVEN");
  }

  /**
   * R4-4 (no-field variant): a NON-STATIC member class behind a
   * single-static import is not imported at all (P2c-4: the import
   * line errors `cannot find symbol`) — declared-static-ineligible ⇒
   * the ABSTAIN arm (round-6 fold): UNKNOWN ⇒ UNPROVABLE, marker
   * kept. RED on the marker (today the direct member check answers
   * TYPE with no staticness filter).
   */
  @Test
  void nonStaticMemberClassStaticImportAbstains() throws IOException {
    Path root = root("nonstatic-member-static");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
        + "  public class Path { }\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import static other.Holder.Path;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "a declared-static-ineligible member is import-line-error territory:"
            + " the kind gate abstains, never a TYPE decline");
  }

  /**
   * B(ii) × B(iii) interaction: a NON-STATIC member class INHERITED
   * into the prefix behind a single-static import — the same
   * declared-static-ineligible abstention through the inherited arm.
   * RED on the marker (today the inherited consult answers TYPE).
   */
  @Test
  void nonStaticInheritedMemberStaticImportAbstains() throws IOException {
    Path root = root("nonstatic-inherited-static");
    write(root, "other/Parent.java",
        "package other;\npublic class Parent {\n"
        + "  public class Path { }\n"
        + "}\n");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder extends Parent {}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import static other.Holder.Path;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(root, null, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the static-ineligible INHERITED member abstains through the"
            + " inherited arm too — never a TYPE decline");
  }

  /**
   * R4-16 (B′): the no-arg anchor must not bind INSIDE a leading
   * annotation — `@Query @meta.findAll() <Query> List<String>
   * findAll();` has the type-parameter namesake `Query` (error-typed:
   * rung 2b NAMESAKE ⇒ UNPROVABLE), and the repository lane's
   * abstention is ADMISSION. RED on the delegation callee (today the
   * anchor binds the annotation's `findAll()`, the clause parses
   * unparsed, and the same-package Query shadow declines the fact).
   */
  @Test
  void noArgAnchorSkipsLeadingAnnotations() throws IOException {
    Path sourceRoot = springRoot("anchor-skip/src/main/java");
    write(sourceRoot, "demo/Account.java", "package demo; public class Account {}\n");
    write(sourceRoot, "demo/Query.java",
        "package demo;\npublic @interface Query { String value(); }\n");
    write(sourceRoot, "demo/AccountRepository.java",
        "package demo;\n"
        + "import org.springframework.data.jpa.repository.*;\n"
        + "public interface AccountRepository\n"
        + "    extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {\n"
        + "  @Query(\"select a from Account a\")\n"
        + "  @meta.findAll()\n"
        + "  <Query> java.util.List<Account> findAll();\n"
        + "}\n");
    write(sourceRoot, "meta/findAll.java",
        "package meta;\npublic @interface findAll { }\n");
    SemanticCallFacts facts = analyzeSpring(sourceRoot, null, null, null,
        List.of("spring-data-repository-contract"));
    assertEquals("org.springframework.data.jpa.repository.query.AbstractStringBasedJpaQuery#execute",
        delegationCallee(facts, "demo.AccountRepository#findAll"),
        "the anchor must skip @meta.findAll(): the <Query> type-parameter"
            + " namesake is error-typed, rung 2b returns UNPROVABLE, and the"
            + " repository lane's abstention is the ADMISSION — the occurrence"
            + " is query-annotated and the delegation REROUTES to the"
            + " string-query machinery (today the anchor misbinds, the clause"
            + " parses none, and the same-package Query shadow declines the"
            + " occurrence, minting the SimpleJpaRepository fact)");
  }

  // ------------------------------------------------------------------
  // Harness.
  // ------------------------------------------------------------------

  private Path root(String label) {
    return temp.resolve(label + "/src/main/java");
  }

  private Path testRoot(String label) {
    return temp.resolve(label + "/src/test/java");
  }

  private Path springRoot(String relative) {
    return temp.resolve(relative);
  }

  private Path quarkusRoot(String relative) {
    return temp.resolve(relative);
  }

  private SemanticCallFacts quarkusRoutes(Path sourceRoot, Path testRoot,
      Path applicationClasses, Path missingTestRoot) {
    return analyze(sourceRoot, testRoot, applicationClasses, missingTestRoot,
        AnalysisContext.Framework.QUARKUS, "3.40.1", 21,
        List.of("quarkus-rest-annotations"));
  }

  private SemanticCallFacts analyzeSpring(Path sourceRoot, Path testRoot,
      Path applicationClasses, Path missingTestRoot, List<String> metadataIds) {
    return analyze(sourceRoot, testRoot, applicationClasses, missingTestRoot,
        AnalysisContext.Framework.SPRING_BOOT, "2.7.18", 17, metadataIds);
  }

  private SemanticCallFacts analyzeQuarkus(Path sourceRoot, Path testRoot,
      Path applicationClasses, Path missingTestRoot, List<String> metadataIds) {
    return analyze(sourceRoot, testRoot, applicationClasses, missingTestRoot,
        AnalysisContext.Framework.QUARKUS, "3.40.1", 21, metadataIds);
  }

  private SemanticCallFacts analyze(Path sourceRoot, Path testRoot,
      Path applicationClasses, Path missingTestRoot,
      AnalysisContext.Framework framework, String frameworkVersion, int release,
      List<String> metadataIds) {
    List<AnalysisContext.FrameworkMetadata> metadata = metadataIds.stream()
        .map(id -> new AnalysisContext.FrameworkMetadata(
            id, "source_annotations", AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"))
        .toList();
    String label = sourceRoot.getParent().getFileName().toString();
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id("wildcard-264-" + label)
        .framework(framework)
        .frameworkVersion(frameworkVersion)
        .fixtureId("wildcard-264")
        .javaRelease(release)
        .repositoryRoot(temp)
        .applicationClasses(applicationClasses != null
            ? applicationClasses : temp.resolve(label + "/classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting());
    if (testRoot != null) {
      builder.sourceRoot("src/test/java", testRoot, AnalysisContext.Scope.TEST, false);
    }
    if (missingTestRoot != null) {
      builder.sourceRoot("src/test/java", missingTestRoot, AnalysisContext.Scope.TEST, false);
    }
    metadata.forEach(builder::frameworkMetadata);
    return new JavaAnalysisAdapter().analyze(builder.build(), AnalysisGraph.empty());
  }

  /** The delegation-lane shortcut: one selected root, sources written as Source0/1/2. */
  private SemanticCallFacts delegationFacts(String label, List<String> sources)
      throws IOException {
    Path sourceRoot = springRoot(label + "/src/main/java");
    write(sourceRoot, "demo/Account.java", "package demo; public class Account {}\n");
    for (int index = 0; index < sources.size(); index++) {
      write(sourceRoot, "demo/Source" + index + ".java", sources.get(index));
    }
    return analyzeSpring(sourceRoot, null, null, null,
        List.of("spring-bean-annotations", "spring-data-repository-contract"));
  }

  private static void compileClasses(Path classes, String packageName, String source)
      throws IOException {
    String declaredName = source.replaceAll("(?s).*?(?:@?interface|class|enum|record)\\s+(\\w+).*", "$1");
    Path sourceFile = classes.resolveSibling("compile-src")
        .resolve(packageName + "/" + declaredName + ".java");
    Files.createDirectories(sourceFile.getParent());
    Files.writeString(sourceFile, source);
    Files.createDirectories(classes);
    int code = ToolProvider.getSystemJavaCompiler().run(null, null, null,
        "-d", classes.toString(), sourceFile.toString());
    if (code != 0) {
      throw new IllegalStateException("fixture classfile compile failed: " + sourceFile);
    }
  }

  private static List<SemanticCallFacts.Fact> entrypoints(
      SemanticCallFacts facts, String caller) {
    return facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("framework_entrypoint"))
        .filter(item -> item.caller().equals(caller))
        .toList();
  }

  private static List<SemanticCallFacts.Fact> delegationFactsFor(
      SemanticCallFacts facts, String caller) {
    return facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("delegated_implementation"))
        .filter(item -> item.caller().equals(caller))
        .toList();
  }

  private static String delegationCallee(SemanticCallFacts facts, String caller) {
    return delegationFactsFor(facts, caller).stream()
        .findFirst()
        .map(SemanticCallFacts.Fact::callee)
        .orElseThrow(() -> new AssertionError(
            "no delegated_implementation fact for " + caller + "; facts: "
                + facts.frameworkFacts()));
  }
}
