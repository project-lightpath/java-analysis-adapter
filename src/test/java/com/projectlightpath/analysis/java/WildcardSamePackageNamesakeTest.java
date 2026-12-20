package com.projectlightpath.analysis.java;

import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.assertRoutePaths;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.routeAbstentionCode;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.routes;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.write;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Issue #318 — the T-3 acceptance cells of rung 3 (PLAN-318 §3): the
 * cross-file same-package SOURCE namesake shadow over the declared
 * universe (the {@link AdvisoryDeclaredRootWalk} superset of the
 * selected fragment). A same-package TOP-LEVEL type of the simple
 * name beats the on-demand import (SHADOWED, unmarked — the shadow
 * is definite); the CANONICAL same-package type is NOT a shadow
 * (identity by resolved FQN against the canonical set — the P16
 * receipt, pinned at the LADDER SEAM with the non-framework
 * canonical {@code custom.Path}: the route-observable canonical cell
 * is withdrawn with the harness limitation recorded on parent #264);
 * duplicate same-package top-level types ABSTAIN (the R11-2
 * walk-order ambiguity discipline — uniqueness is a COUNT, never a
 * first-match); a rung-3 SHADOWED consults T-2's health gate and
 * degrades to UNPROVABLE on an unhealthy walk (the M-2 interaction —
 * the first production consumer of {@code declaredUniverseHealthy}).
 *
 * <p>The fixtures follow the T-1/T-2 wildcard shape: the qualified
 * canonical class {@code @jakarta.ws.rs.Path("/api")} keeps the
 * route alive while only the wildcard-bound method value varies.
 * Every cell is deterministic (the M-2 trigger is a MISSING declared
 * root, never permission bits) — the class fires under any user.
 */
final class WildcardSamePackageNamesakeTest {

  @TempDir
  Path temp;

  private static final String CALLEE = "demo.Usage#h";

  /** The standard wildcard-route fixture: /api class, /items method. */
  private String usage() {
    return "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n";
  }

  /** The standard fixture with one extra import line prepended. */
  private String usage(String extraImport) {
    return "package demo;\n"
        + extraImport + "\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n";
  }

  /** The cell-2/4 custom-package fixture: BOTH on-demand imports. */
  private String customUsage() {
    return "package custom;\n"
        + "import custom.*;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n";
  }

  private static final String PATH_NAMESAKE =
      "package demo;\npublic @interface Path { String value() default \"\"; }\n";

  private Path root(String name) {
    return temp.resolve(name + "/src/main/java");
  }

  /**
   * The route facts for one fixture, with the declared binary inputs
   * (applicationClasses always declared; the absent spelling is
   * declared-absent — enumerable, healthy) and an optional extra
   * DECLARED TEST-scope root.
   */
  private SemanticCallFacts scan(String id, Path sourceRoot,
      Path applicationClasses, List<Path> dependencies,
      Path extraDeclaredRoot) {
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id(id)
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("wildcard-318")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(applicationClasses)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot,
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"));
    if (dependencies != null) {
      builder.dependencyClasspath(dependencies);
    }
    if (extraDeclaredRoot != null) {
      builder.sourceRoot("src/test/java", extraDeclaredRoot,
          AnalysisContext.Scope.TEST, true);
    }
    return new JavaAnalysisAdapter().analyze(builder.build(),
        AnalysisGraph.empty());
  }

  /** The standard healthy run: declared-absent binary inputs. */
  private SemanticCallFacts scan(String id, Path sourceRoot) {
    return scan(id, sourceRoot,
        temp.resolve(id + "/absent-classes"), null, null);
  }

  /**
   * The seam-level adjudication for the custom-package cells — the
   * direct {@code adjudicate} call with an explicit canonical set
   * (the non-framework canonical of the P16 seam pin).
   */
  private WildcardBindingResolution.Adjudication seamCustom(String id,
      Path sourceRoot, Set<String> canonicalFqns,
      List<Path> dependencies) {
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id(id + "-seam")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("wildcard-318-seam")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve(id + "/absent-classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot,
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"));
    if (dependencies != null) {
      builder.dependencyClasspath(dependencies);
    }
    SourceMetadataScanner scanner =
        new SourceMetadataScanner(builder.build());
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("custom.Usage").orElseThrow();
    return WildcardBindingResolution.adjudicate(
        new WildcardBindingResolution.Site(
            scanner, file, "custom.Usage", file.source(), false, false, null),
        "Path", canonicalFqns);
  }

  /** The registry canonical set for the route method-value Path row. */
  private static Set<String> registryCanonicals() {
    return AnnotationSurfaceRegistry.canonicalSet(
        AnnotationSurfaceRegistry.row(
            AnnotationSurfaceRegistry.Kind.ROUTE_METHOD_VALUE, "Path"));
  }

  /**
   * The javacRouteAbstentionDiagnostics payload on one callee's route
   * facts ("" when absent) — the T-1 reason channel helper.
   */
  private static String routeDiagnostics(SemanticCallFacts facts,
      String callee) {
    return routes(facts, callee).stream()
        .flatMap(item -> item.evidence().stream())
        .filter(evidence ->
            evidence.attributes().containsKey("javacRouteAbstentionDiagnostics"))
        .map(evidence ->
            evidence.attributes().get("javacRouteAbstentionDiagnostics"))
        .findFirst().orElse("");
  }

  // ------------------------------------------------------------------
  // Cells 1-2: the namesake shadow and the canonical identity.
  // ------------------------------------------------------------------

  /**
   * Cell 1: a same-package top-level SOURCE namesake SHADOWS the
   * wildcard — definite, unmarked (RED-by-run on main's marker).
   */
  @Test
  void samePackageSourceNamesakeShadows() throws IOException {
    Path root = root("namesake-shadow");
    write(root, "demo/Path.java", PATH_NAMESAKE);
    write(root, "demo/Usage.java", usage());
    SemanticCallFacts facts = scan("namesake-shadow", root);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    Assertions.assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the same-package source shadow is definite: no marker");
    Assertions.assertEquals("", routeDiagnostics(facts, CALLEE),
        "a definite shadow mints no evidence");
  }

  /**
   * Cell 2 (R10-3/P16, the seam pin that replaces the withdrawn
   * route-observable cell): the CANONICAL same-package namesake is
   * NOT a shadow — identity by resolved FQN against the canonical
   * set. The site carries BOTH on-demand imports so each half passes
   * the entry gate for its own canonical set.
   */
  @Test
  void canonicalSamePackageNamesakeIsNotAShadowAtTheSeam()
      throws IOException {
    Path root = root("canonical-identity");
    write(root, "custom/Path.java",
        "package custom;\npublic @interface Path { String value() default \"\"; }\n");
    write(root, "custom/Usage.java", customUsage());
    // PRIMARY half (the T-6 flip, #321 — PLAN-321 §3's sanctioned
    // inventory): the namesake's resolved FQN IS the canonical —
    // the ladder CONTINUES past rung 3 and rung 8's PROVEN baseline
    // trusts the wildcard (a wrong rung 3 mints SHADOWED here; the
    // T-3 interim pin flipped).
    WildcardBindingResolution.Adjudication canonical = seamCustom(
        "canonical-identity", root, Set.of("custom.Path"), null);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        canonical.verdict(),
        "the canonical same-package namesake is not a shadow (P16)"
            + " and not a supplier reason (the identity exclusion):"
            + " the rung-8 PROVEN baseline trusts the wildcard");
    // CONTROL half (the RED arm): the same namesake against the
    // REGISTRY canonical set is a plain non-canonical shadow.
    WildcardBindingResolution.Adjudication registry = seamCustom(
        "canonical-identity", root, registryCanonicals(), null);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        registry.verdict(),
        "a DIFFERENT-FQN namesake stays a shadow (custom.Path of"
            + " round-10; the identity compare is load-bearing both"
            + " ways)");
  }

  // ------------------------------------------------------------------
  // Cells 3-4: the R11-2 count discipline.
  // ------------------------------------------------------------------

  /**
   * Cell 3 (R11-2, GREEN regression pin): duplicate same-package
   * top-level types ABSTAIN — uniqueness is a COUNT, never a
   * first-match. The second namesake is a SECONDARY top-level
   * declaration in demo/Other.java, pinning the typeDeclarations
   * -based count (a walk-keyed lookup sees only the file's primary
   * type and would count ONE).
   */
  @Test
  void duplicateSamePackageNamesakesAbstain() throws IOException {
    Path root = root("duplicates");
    write(root, "demo/Path.java", PATH_NAMESAKE);
    write(root, "demo/Other.java",
        "package demo;\nclass Other {}\n"
            + "@interface Path { String value() default \"\"; }\n");
    write(root, "demo/Usage.java", usage());
    SemanticCallFacts facts = scan("duplicates", root);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    Assertions.assertEquals("route_values_wildcard_ambiguous",
        routeAbstentionCode(facts, CALLEE),
        "duplicate same-package namesakes are walk-order ambiguous:"
            + " the site abstains, never a first-match shadow");
    Assertions.assertEquals("", routeDiagnostics(facts, CALLEE),
        "a shape abstention under a HEALTHY universe is not a gap:"
            + " empty diagnostics");
  }

  /**
   * Cell 4 (R11-2 canonical arm, RED via the reason channel): TWO
   * declarations of the CANONICAL itself still abstain — the count
   * runs BEFORE the identity filter, and the abstention returns
   * BEFORE rung 5. The corrupt jar makes the discrimination
   * observable: main's rung 5 consults it and mints
   * unreadable_binary_lookup:custom/Path.class; the correct rung-3
   * abstention suppresses that reason (only the health-gate
   * unreadable_binary_input reason rides, via the wrapper merge).
   */
  @Test
  void canonicalDuplicateNamesakesAbstainBeforeTheIdentityFilter()
      throws IOException {
    Path root = root("canonical-duplicates");
    write(root, "custom/Path.java",
        "package custom;\npublic @interface Path { String value() default \"\"; }\n");
    write(root, "custom/Other.java",
        "package custom;\nclass Other {}\n"
            + "@interface Path { String value() default \"\"; }\n");
    write(root, "custom/Usage.java", customUsage());
    Path broken = temp.resolve("canonical-duplicates/broken.jar");
    Files.writeString(broken, "not a jar");
    WildcardBindingResolution.Adjudication adjudication = seamCustom(
        "canonical-duplicates", root, Set.of("custom.Path"),
        List.of(broken));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "duplicate canonicals are illegal Java: the count abstains"
            + " BEFORE the identity filter");
    Assertions.assertTrue(adjudication.reasons().stream()
            .anyMatch(reason -> reason.startsWith("unreadable_binary_input:")),
        "the health reason still rides the abstaining marker (the"
            + " wrapper merge); got " + adjudication.reasons());
    Assertions.assertTrue(adjudication.reasons().stream()
            .noneMatch(reason ->
                reason.equals("unreadable_binary_lookup:custom/Path.class")),
        "rung 5 never ran: the duplicate abstention returns before"
            + " the binary consult; got " + adjudication.reasons());
  }

  // ------------------------------------------------------------------
  // Cells 5-7: the health-gate interaction, the precedence pin, and
  // the poison flip.
  // ------------------------------------------------------------------

  /**
   * Cell 5 (M-2, the round-12 shape): a rung-3 SHADOWED consults the
   * universe health gate — on a walk that cannot prove uniqueness
   * (a MISSING declared root can hide a second namesake) the
   * definite shadow degrades to UNPROVABLE with the health reason
   * riding the marker. The healthy control is the RED arm (main
   * abstains with the marker; a missing degrade keeps it). The
   * clean-callee control carries neither marker nor reason.
   */
  @Test
  void rungThreeShadowedDegradesOnTheUnhealthyWalk() throws IOException {
    // The DEGRADE half: unique namesake + a missing declared TEST root.
    Path degradeRoot = root("degrade-unhealthy");
    write(degradeRoot, "demo/Path.java", PATH_NAMESAKE);
    write(degradeRoot, "demo/Usage.java", usage());
    write(degradeRoot, "demo/Clean.java",
        "package demo;\n"
            + "@jakarta.ws.rs.Path(\"/clean\") public class Clean {\n"
            + "  @jakarta.ws.rs.GET public String c(String r)"
            + " { return r; }\n"
            + "}\n");
    SemanticCallFacts degraded = scan("degrade-unhealthy",
        degradeRoot, temp.resolve("degrade-unhealthy/absent-classes"),
        null, temp.resolve("degrade-unhealthy/src/test/java"));
    assertRoutePaths(degraded, CALLEE, List.of("/api"));
    Assertions.assertEquals("route_values_wildcard_ambiguous",
        routeAbstentionCode(degraded, CALLEE),
        "an unhealthy walk cannot prove same-package uniqueness: the"
            + " rung-3 shadow degrades to UNPROVABLE");
    Assertions.assertTrue(
        routeDiagnostics(degraded, CALLEE).contains("missing_declared_root:"),
        "the health reason rides the abstaining marker's fact-level"
            + " diagnostics; got ["
            + routeDiagnostics(degraded, CALLEE) + "]");
    Assertions.assertEquals("", routeDiagnostics(degraded, "demo.Clean#c"),
        "the clean callee carries no diagnostics");
    Assertions.assertEquals("", routeAbstentionCode(degraded, "demo.Clean#c"),
        "the clean callee carries no marker");
    // The HEALTHY control (the RED arm): the same fixture with every
    // declared root present ⇒ the definite shadow, NO marker.
    Path healthyRoot = root("degrade-healthy");
    write(healthyRoot, "demo/Path.java", PATH_NAMESAKE);
    write(healthyRoot, "demo/Usage.java", usage());
    SemanticCallFacts healthy = scan("degrade-healthy", healthyRoot);
    assertRoutePaths(healthy, CALLEE, List.of("/api"));
    Assertions.assertEquals("", routeAbstentionCode(healthy, CALLEE),
        "a healthy walk proves the namesake unique: the rung-3 shadow"
            + " stays definite — no marker");
  }

  /**
   * Cell 6 (GREEN regression pin, JLS 6.4.1: single-type import >
   * same-package): the canonical single-type import binds the site
   * regardless of the same-package namesake — the arm outranks rung 3
   * and the value is TRUSTED.
   */
  @Test
  void singleTypeImportArmOutranksTheSamePackageNamesake()
      throws IOException {
    Path root = root("arm-precedence");
    write(root, "demo/Path.java", PATH_NAMESAKE);
    write(root, "demo/Usage.java",
        usage("import jakarta.ws.rs.Path;"));
    SemanticCallFacts facts = scan("arm-precedence", root);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    Assertions.assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the single-type import outranks the same-package namesake:"
            + " the arm's PROVEN exit binds the site");
    Assertions.assertEquals("", routeDiagnostics(facts, CALLEE));
  }

  /**
   * Cell 7 (the R18-7 Grand-shaped poison flip): a rung-3 SHADOWED
   * flipped to UNPROVABLE by an entry-gate UNKNOWN — pinned through
   * a DURABLY-UNKNOWN gate fixture so the cell survives T-5/T-6
   * ({@code import static other.Holder.Path;} where Holder extends
   * Parent extends Grand and GRAND declares the member: the kind
   * stays UNKNOWN even after T-5's kind gate lands — the
   * deeper-hierarchy abstention). The control without the static
   * import is the RED arm: the definite shadow, no marker.
   */
  @Test
  void rungThreeShadowedFlippedByEntryGateUnknown() throws IOException {
    // The FLIP half: the collected kind-UNKNOWN poisons the definite
    // shadow (GREEN on main: the guard abstains with the marker).
    Path flipRoot = root("poison-flip");
    write(flipRoot, "other/Holder.java",
        "package other;\npublic class Holder extends Parent {}\n");
    write(flipRoot, "other/Parent.java",
        "package other;\npublic class Parent extends Grand {}\n");
    write(flipRoot, "other/Grand.java",
        "package other;\npublic class Grand {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(flipRoot, "demo/Path.java", PATH_NAMESAKE);
    write(flipRoot, "demo/Usage.java",
        usage("import static other.Holder.Path;"));
    SemanticCallFacts flipped = scan("poison-flip", flipRoot);
    assertRoutePaths(flipped, CALLEE, List.of("/api"));
    Assertions.assertEquals("route_values_wildcard_ambiguous",
        routeAbstentionCode(flipped, CALLEE),
        "never a definite verdict over a possibly-error-typed site:"
            + " the entry-gate UNKNOWN flips the rung-3 shadow");
    Assertions.assertTrue(routeDiagnostics(flipped, CALLEE)
            .contains("static_import_kind_unresolved:other.Holder"),
        "the collected reason rides the marker; got ["
            + routeDiagnostics(flipped, CALLEE) + "]");
    // The CONTROL (the RED arm): the same fixture without the static
    // import ⇒ the definite shadow, no marker (main abstains WITH
    // the marker — the flip is observable only through it).
    Path controlRoot = root("poison-control");
    write(controlRoot, "other/Holder.java",
        "package other;\npublic class Holder extends Parent {}\n");
    write(controlRoot, "other/Parent.java",
        "package other;\npublic class Parent extends Grand {}\n");
    write(controlRoot, "other/Grand.java",
        "package other;\npublic class Grand {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(controlRoot, "demo/Path.java", PATH_NAMESAKE);
    write(controlRoot, "demo/Usage.java", usage());
    SemanticCallFacts control = scan("poison-control", controlRoot);
    assertRoutePaths(control, CALLEE, List.of("/api"));
    Assertions.assertEquals("", routeAbstentionCode(control, CALLEE),
        "without the entry-gate UNKNOWN the rung-3 shadow stays"
            + " definite — no marker");
  }

  // ------------------------------------------------------------------
  // Cells 8-9: the declared-universe semantic and the boundary
  // family.
  // ------------------------------------------------------------------

  /**
   * Cell 8: the namesake lives in a DECLARED but UNSELECTED root
   * (TEST scope; the selected profile is production) — the walk is
   * the model of javac's universe, and the namesake SHADOWS (a
   * files()-based implementation misses it and abstains with the
   * marker). RED-by-run on main's marker.
   */
  @Test
  void namesakeInDeclaredButUnselectedRootShadows() throws IOException {
    Path root = root("declared-root-namesake");
    write(root, "demo/Usage.java", usage());
    Path testRoot = temp.resolve("declared-root-namesake/src/test/java");
    write(testRoot, "demo/Path.java", PATH_NAMESAKE);
    SemanticCallFacts facts = scan("declared-root-namesake", root,
        temp.resolve("declared-root-namesake/absent-classes"), null,
        testRoot);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    Assertions.assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the declared-universe walk sees the unselected root's"
            + " namesake: SHADOWED, unmarked");
    Assertions.assertEquals("", routeDiagnostics(facts, CALLEE));
  }

  /**
   * Cell 9 (the boundary family, AGENTS: probe by run): a
   * BLANK-package site beside a blank-package namesake —
   * {@code typeContaining} renders the bare {@code Path} — the
   * shadow fires at the route. RED-by-run on main's marker.
   */
  @Test
  void blankPackageSamePackageNamesakeShadows() throws IOException {
    Path root = root("blank-package-namesake");
    write(root, "Path.java",
        "public @interface Path { String value() default \"\"; }\n");
    write(root, "Usage.java",
        "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
            + " { return r; }\n"
            + "}\n");
    SemanticCallFacts facts = scan("blank-package-namesake", root);
    assertRoutePaths(facts, "Usage#h", List.of("/api"));
    Assertions.assertEquals("", routeAbstentionCode(facts, "Usage#h"),
        "the blank-package namesake's bare FQN still shadows the"
            + " wildcard: probed by run");
  }

  /**
   * Cell 9b (CodeRabbit round 1 on PR #337, the r4980264433 finding):
   * a LITERAL-`$` package — a separate `jakarta$ws.rs.Path` must
   * shadow `import jakarta.ws.rs.*;` when there is no binary hit. The
   * verbatim identity compare never treats the namesake's
   * `jakarta$ws.rs.Path` rendering as the dotted canonical
   * `jakarta.ws.rs.Path` (the dropped `$`-to-dot tolerance converted
   * it and the ladder wrongly continued). RED on the pre-fix head
   * (the tolerance abstains WITH the marker).
   */
  @Test
  void dollarPackageNamesakeShadows() throws IOException {
    Path root = root("dollar-package-namesake");
    write(root, "jakarta$ws/rs/Path.java",
        "package jakarta$ws.rs;\n"
            + "public @interface Path { String value() default \"\"; }\n");
    write(root, "jakarta$ws/rs/Usage.java",
        "package jakarta$ws.rs;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
            + " { return r; }\n"
            + "}\n");
    SemanticCallFacts facts = scan("dollar-package-namesake", root);
    assertRoutePaths(facts, "jakarta$ws.rs.Usage#h", List.of("/api"));
    Assertions.assertEquals("",
        routeAbstentionCode(facts, "jakarta$ws.rs.Usage#h"),
        "a literal-$ package's namesake shadows the wildcard: the"
            + " verbatim FQN never equals the dotted canonical —"
            + " SHADOWED, unmarked");
    Assertions.assertEquals("",
        routeDiagnostics(facts, "jakarta$ws.rs.Usage#h"));
  }

  // ------------------------------------------------------------------
  // Cells 10-11: the nested-declaration boundary.
  // ------------------------------------------------------------------

  /**
   * Cell 10: a MEMBER namesake inside another file's type is not in
   * scope by simple name from this CU (JLS 6.5) — filtered
   * positionally, the count stays ONE and the top-level namesake
   * shadows. RED-by-run on main's marker (a span-blind count reads
   * two and abstains).
   */
  @Test
  void nestedNamesakeInAnotherFileIsNotARungThreeNamesake()
      throws IOException {
    Path root = root("nested-plus-top-level");
    write(root, "demo/Path.java", PATH_NAMESAKE);
    write(root, "demo/Other.java",
        "package demo;\npublic class Other {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java", usage());
    SemanticCallFacts facts = scan("nested-plus-top-level", root);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    Assertions.assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the nested declaration is filtered: the count is one and the"
            + " top-level namesake shadows");
  }

  /**
   * Cell 11 (the T-6 flip, #321 — PLAN-321 §3's audit): a MEMBER
   * namesake ALONE (no top-level namesake anywhere) never shadows
   * from another CU — rung 3 does not over-reach, every rung
   * clears, and rung 8's PROVEN baseline trusts the wildcard
   * binding (the interim-pin flip receipted in the GREEN commit).
   */
  @Test
  void nestedOnlyNamesakeDoesNotShadow() throws IOException {
    Path root = root("nested-only");
    write(root, "demo/Other.java",
        "package demo;\npublic class Other {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java", usage());
    SemanticCallFacts facts = scan("nested-only", root);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    Assertions.assertEquals("", routeAbstentionCode(facts, CALLEE),
        "a member type of another CU is not in scope by simple"
            + " name: rung 3 does not over-reach and the rung-8"
            + " PROVEN baseline trusts the wildcard");
    Assertions.assertEquals("", routeDiagnostics(facts, CALLEE),
        "the PROVEN baseline carries no reasons");
  }
}
