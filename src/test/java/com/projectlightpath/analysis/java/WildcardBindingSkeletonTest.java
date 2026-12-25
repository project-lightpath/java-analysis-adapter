package com.projectlightpath.analysis.java;

import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.assertRouteConsumes;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.assertRoutePaths;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.assertRouteProduces;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.quarkusRoutes;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.routeAbstentionCode;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.routes;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.write;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Issue #316 — the T-1 acceptance cells of the wildcard adjudication
 * skeleton (PLAN-316 §5): the abstention guard pinned through the
 * DURABLY-UNKNOWN malformed-import fixture (R18-5 — the cell survives
 * the later tiers because no rung can ever resolve a malformed
 * import); the single-type-import pair (canonical ⇒ trusted /
 * non-canonical ⇒ shadowed, no marker); the entry-gate UNKNOWN poison
 * wiring (an entry-gate abstention degrades every definite exit and
 * its reason rides the fact-level {@code
 * javacRouteAbstentionDiagnostics} slot); the leak-under-wildcard
 * family declines across all four route arms (the round-5
 * re-decline — a wrapper's nested value is never the member's
 * metadata); the marker riding the AFFECTED
 * fact's evidence (callee-scoped, never a global findFirst).
 *
 * <p>The fixtures follow the #288 R18-5 specification shape: the
 * qualified canonical class {@code @jakarta.ws.rs.Path("/api")} keeps
 * the route alive while only the wildcard-bound method value varies.
 * Three non-compilable SHAPES appear across seven fixtures (the
 * malformed static import, the distinct duplicate pair, the
 * top-level-namesake×import conflict) — the harness must scan
 * textually past each compile error (the main-tree axis-9 class-cell
 * precedent).
 */
final class WildcardBindingSkeletonTest {

  @TempDir
  Path temp;

  private static final String CALLEE = "demo.Usage#h";

  /** The standard wildcard-route fixture: /api class, /items method. */
  private String usage(String imports) {
    return "package demo;\n"
        + imports
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n";
  }

  /** A member annotation namesake declared inside Usage. */
  private String usageWithMemberNamesake(String imports) {
    return "package demo;\n"
        + imports
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  public @interface Path { String value() default \"\"; }\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n";
  }

  /** A top-level annotation namesake in the same compilation unit. */
  private String usageWithTopLevelNamesake(String imports) {
    return "package demo;\n"
        + imports
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n"
        + "@interface Path { String value() default \"\"; }\n";
  }

  private Path root(String name) {
    return temp.resolve(name + "/src/main/java");
  }

  /**
   * The seam-level verdict for one fixture root (CodeRabbit round on
   * PR #329): the direct {@code adjudicate} call beside the route
   * observables — pins the trichotomy itself, not only its route
   * behavior. The raw block is the whole file source (the entry
   * gate's occurrence scan is textual); the site is method-shaped
   * (headerScoped=false, the occurrence owner).
   */
  private WildcardBindingResolution.Verdict seamVerdict(Path fixtureRoot)
      throws IOException {
    Path repository = fixtureRoot.getParent().getParent();
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id("k316-seam")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("wildcard-316-seam")
        .javaRelease(21)
        .repositoryRoot(repository)
        .applicationClasses(repository.resolve("classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", fixtureRoot, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"));
    SourceMetadataScanner scanner = new SourceMetadataScanner(builder.build());
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Usage").orElseThrow();
    AnnotationSurfaceRegistry.AnnotationSurfaceRow row = AnnotationSurfaceRegistry.row(
        AnnotationSurfaceRegistry.Kind.ROUTE_METHOD_VALUE, "Path");
    return WildcardBindingResolution.adjudicate(
        new WildcardBindingResolution.Site(
            scanner, file, "demo.Usage", file.source(), false, false, null),
        "Path", AnnotationSurfaceRegistry.canonicalSet(row)).verdict();
  }

  /**
   * The R17-7 discriminating checks, pinned at the SEAM (thread
   * 5011238109's nitpick): the trust result is NULL (the sentinel
   * declines the row) and the ladder's ambiguity evidence carries
   * the unicode-escape reason. Pinned here because a declined
   * CLASS-HEADER row emits NO framework fact at all — the class
   * gate suppresses the route — so the facts channel cannot
   * observe the decline and the isEmpty assertion alone is
   * satisfiable without the sentinel ever firing (the round-17
   * observability fold; the plan's A8 amendment).
   */
  private void escapedTrustDeclinesAtSeam(Path fixtureRoot)
      throws IOException {
    escapedTrustDeclinesAtSeam(fixtureRoot, false);
  }

  /**
   * The R17-7 discriminating checks at the seam, parameterized by
   * site: the METHOD row over the whole file (the body-site
   * consult) or the CLASS row over the raw class block (the
   * header-site consult — ladderVerdict keys the site off
   * row.scope(), so the class row reproduces the production
   * header consult).
   */
  private void escapedTrustDeclinesAtSeam(Path fixtureRoot, boolean classRow)
      throws IOException {
    Path repository = fixtureRoot.getParent().getParent();
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id("k316-seam")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("wildcard-316-seam")
        .javaRelease(21)
        .repositoryRoot(repository)
        .applicationClasses(repository.resolve("classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", fixtureRoot, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"));
    SourceMetadataScanner scanner = new SourceMetadataScanner(builder.build());
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Usage").orElseThrow();
    AnnotationSurfaceRegistry.AnnotationSurfaceRow row = AnnotationSurfaceRegistry.row(
        classRow
            ? AnnotationSurfaceRegistry.Kind.ROUTE_CLASS_VALUE
            : AnnotationSurfaceRegistry.Kind.ROUTE_METHOD_VALUE,
        "Path");
    String rawBlock = classRow
        ? file.source().substring(0,
            Math.min(file.typeDeclarationStart(), file.source().length()))
        : file.source();
    List<String> trusted = AnnotationSurfaceWildcard.ladderTrustedArguments(
        row, scanner, file, "demo.Usage", rawBlock, null);
    // The round-20 strengthening (thread 5023740794): only the EMPTY
    // LIST suppresses the canonical fallback in trustedOrDefault —
    // a NULL enables it, so the null-tolerant form let an incorrect
    // null pass while the evidence check still held. The production
    // return is the empty list; the strict assertion pins it.
    assertEquals(List.of(), trusted,
        "the trust result is the EMPTY LIST (never null — null"
            + " enables the canonical fallback in"
            + " trustedOrDefault); the sentinel suppresses the"
            + " row");
    assertTrue(
        AnnotationSurfaceWildcard.ladderAmbiguityEvidence(
            row, scanner, file, "demo.Usage", rawBlock,
            "demo.Usage", null)
            .indexDiagnostics()
            .contains("unicode_escaped_annotation_head:Path"),
        "the ladder's ambiguity evidence carries the unicode-escape"
            + " reason");
  }

  /**
   * The B3 un-decline discriminator at the seam (round-21, thread
   * 5028898969): the trust is NOT the empty list (the consult
   * un-declined the row — a NULL is the nested-wrapper canonical
   * fallback, also un-declined) and the evidence carries NO unicode
   * reason. The grammar-neutral escape class (cells 6q-g/6q-j/6q-n)
   * must satisfy BOTH — never the R15-1 decline.
   */
  private void escapedTrustUnDeclinesAtSeam(Path fixtureRoot, boolean classRow)
      throws IOException {
    Path repository = fixtureRoot.getParent().getParent();
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id("k316-seam")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("wildcard-316-seam")
        .javaRelease(21)
        .repositoryRoot(repository)
        .applicationClasses(repository.resolve("classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", fixtureRoot, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"));
    SourceMetadataScanner scanner = new SourceMetadataScanner(builder.build());
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Usage").orElseThrow();
    AnnotationSurfaceRegistry.AnnotationSurfaceRow row = AnnotationSurfaceRegistry.row(
        classRow
            ? AnnotationSurfaceRegistry.Kind.ROUTE_CLASS_VALUE
            : AnnotationSurfaceRegistry.Kind.ROUTE_METHOD_VALUE,
        "Path");
    String rawBlock = classRow
        ? file.source().substring(0,
            Math.min(file.typeDeclarationStart(), file.source().length()))
        : file.source();
    List<String> trusted = AnnotationSurfaceWildcard.ladderTrustedArguments(
        row, scanner, file, "demo.Usage", rawBlock, null);
    assertNotEquals(List.of(), trusted,
        "the trust is not the empty list — the grammar-neutral"
            + " escape un-declines (a null is the nested-wrapper"
            + " canonical fallback, also un-declined)");
    assertFalse(
        AnnotationSurfaceWildcard.ladderAmbiguityEvidence(
            row, scanner, file, "demo.Usage", rawBlock,
            "demo.Usage", null)
            .indexDiagnostics()
            .contains("unicode_escaped_annotation_head:Path"),
        "the ladder's ambiguity evidence carries NO unicode reason —"
            + " the R15-1 receipt is retired for the grammar-neutral"
            + " escape class");
  }

  /**
   * The javacRouteAbstentionDiagnostics payload on one callee's route
   * facts ("" when absent) — the T-1 reason channel.
   */
  private static String routeDiagnostics(SemanticCallFacts facts, String callee) {
    return AnnotationSurfaceMatrixSupport.routes(facts, callee).stream()
        .flatMap(item -> item.evidence().stream())
        .filter(evidence -> evidence.attributes().containsKey("javacRouteAbstentionDiagnostics"))
        .map(evidence -> evidence.attributes().get("javacRouteAbstentionDiagnostics"))
        .findFirst().orElse("");
  }

  /**
   * The round-20 row+marker discipline (thread 5023740787): a
   * sentinel-declined method row EXISTS with its abstention — the
   * empty-path placeholder carries the marker, never the silent
   * List.of() drop the early return once made (the
   * incomplete-scan-visibility defect class). The decline itself is
   * unchanged: no trusted value mints; the marker records WHY.
   */
  private static void declinedRowKeepsMarker(SemanticCallFacts facts) {
    assertFalse(AnnotationSurfaceMatrixSupport.routes(facts, CALLEE)
            .isEmpty(),
        "the declined row EXISTS — the placeholder path carries the"
            + " abstention, never a silent drop");
    assertNotEquals("", routeAbstentionCode(facts, CALLEE),
        "the declined row carries its abstention marker");
  }

  /**
   * The javacRouteAbstentionMember identity on one callee's route facts
   * ("" when absent) — the class-first identity pin (CodeRabbit round
   * 4 on PR #329: a method-first flip would keep the code and the
   * reasons but move the member).
   */
  private static String routeAbstentionMember(SemanticCallFacts facts, String callee) {
    return AnnotationSurfaceMatrixSupport.routes(facts, callee).stream()
        .flatMap(item -> item.evidence().stream())
        .filter(evidence -> evidence.attributes().containsKey("javacRouteAbstentionMember"))
        .map(evidence -> evidence.attributes().get("javacRouteAbstentionMember"))
        .findFirst().orElse("");
  }

  // ------------------------------------------------------------------
  // Cell 1 — the abstention guard, pinned through the DURABLY-UNKNOWN
  // fixture (the R18-5 malformed single-static import): the site is
  // error-typed forever (no rung resolves a malformed import), so the
  // wildcard-bound value NEVER mints a trusted route and the exact
  // reason rides the fact-level diagnostics slot. Never a throw.
  // ------------------------------------------------------------------

  @Test
  void malformedStaticImportAbstainsWithReason() throws IOException {
    Path root = root("malformed-static-import");
    write(root, "demo/Usage.java",
        usage("import static Path;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the abstention guard never trusts the wildcard-bound value");
    assertTrue(routeDiagnostics(facts, CALLEE).contains("malformed_static_import:Path"),
        "the exact reason reaches the fact-level slot; facts: "
            + AnnotationSurfaceMatrixSupport.routes(facts, CALLEE));
  }

  // ------------------------------------------------------------------
  // Cell 2 — the single-type-import entry-gate arm (JLS 6.4.1's
  // strongest import rung), each fixture carrying the wildcard import
  // BESIDE the single-type import so the arm is discriminating. These
  // are GREEN regression pins on main (PLAN-316 §5): they pin the arm
  // against a wrong ladder, not against main.
  // ------------------------------------------------------------------

  @Test
  void canonicalSingleTypeImportProvesTrusted() throws IOException {
    Path root = root("canonical-single-type");
    write(root, "demo/Usage.java",
        usage("import jakarta.ws.rs.Path;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the canonical import binds the site — PROVEN, no marker");
    assertEquals("", routeDiagnostics(facts, CALLEE));
    // The seam-level pin (CodeRabbit round on PR #329): the trichotomy
    // itself, beside the route observable.
    assertEquals(WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seamVerdict(root),
        "the seam returns PROVEN_CANONICAL for the canonical single-type import");
  }

  @Test
  void nonCanonicalSingleTypeImportShadowsUnmarked() throws IOException {
    Path root = root("noncanonical-single-type");
    write(root, "other/Path.java",
        "package other;\npublic @interface Path { String value() default \"\"; }\n");
    write(root, "demo/Usage.java",
        usage("import other.Path;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the non-canonical import binds the site — SHADOWED, no marker");
    assertEquals("", routeDiagnostics(facts, CALLEE));
    assertEquals(WildcardBindingResolution.Verdict.SHADOWED,
        seamVerdict(root),
        "the seam returns SHADOWED for the non-canonical single-type import");
  }

  // ------------------------------------------------------------------
  // Cell 3 — the poison wiring: an entry-gate UNKNOWN reaches the
  // fact-level slot with the exact reason, degrading the definite
  // SHADOWED exit (the cell-2b control carries no marker).
  // ------------------------------------------------------------------

  @Test
  void entryGateUnknownPoisonsTheShadowedExit() throws IOException {
    Path root = root("poison-shadowed");
    write(root, "other/Path.java",
        "package other;\npublic @interface Path { String value() default \"\"; }\n");
    write(root, "demo/Usage.java",
        usage("import other.Path;\nimport static Path;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the definite SHADOWED is degraded over the error-typed site");
    assertTrue(routeDiagnostics(facts, CALLEE).contains("malformed_static_import:Path"),
        "the poison reason rides the fact-level slot");
  }

  // ------------------------------------------------------------------
  // Cell 3b — the PROVEN-poisoned exit (the P-k2a conflict: a
  // name-matching single-static-TYPE import beside a single-type
  // import is a compile error — the abstention is DURABLE; the T-5
  // kind gate RESOLVES the import TYPE and the merged view's conflict
  // machinery carries the abstention). The VALUE keeps the canonical
  // policy's canonicalSimple admission (upstream of the fold — the
  // visibility-only contract: the marked fact keeps its textual
  // value); the poison discriminates on the MARKER + reason (a
  // ladder without the poison wrapper mints no marker).
  // ------------------------------------------------------------------

  @Test
  void entryGateUnknownPoisonsTheProvenExit() throws IOException {
    Path root = root("poison-proven");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  public @interface Path { String value() default \"\"; }\n}\n");
    write(root, "demo/Usage.java",
        usage("import jakarta.ws.rs.Path;\n"
            + "import static other.Holder.Path;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the definite PROVEN is degraded over the error-typed site — the"
            + " UNKNOWN is loud, the value keeps its textual admission");
    assertTrue(routeDiagnostics(facts, CALLEE)
            .contains("duplicate_single_type_import:Path"),
        "the static-type × single-type conflict reason rides the"
            + " fact-level slot (the T-5 kind resolution retired the"
            + " kind-unresolved vocabulary for this shape)");
  }

  // ------------------------------------------------------------------
  // Cell 3c — the mirror-first precedence over the wildcard marker:
  // an authoritative mirror answer (the canonical stub) resolves the
  // binding — no marker, no wildcard reason (a GREEN regression pin:
  // the wiring's mirror-first discipline is unchanged). The
  // mirror-UNATTRIBUTABLE combination (a unique covering mirror that
  // cannot answer, beside an entry-gate UNKNOWN) keeps the mirror
  // evidence winning firstPresent, so the wildcard reason is dropped
  // — a residual REGISTERED on parent #264 (single evidence slot per
  // fact-arm, mirror-first; the vocabularies stay disjoint per the
  // JavacAbstentionEvidence javadoc pins), not pinned here: the
  // unrenderable-mirror trigger is the JVM-sensitive quoted-value
  // machinery outside this tier's harness.
  // ------------------------------------------------------------------

  @Test
  void mirrorAnswerBypassesTheFoldUnderEntryGateUnknown() throws IOException {
    Path root = root("mirror-answered");
    write(root, "jakarta/ws/rs/Path.java",
        "package jakarta.ws.rs;\npublic @interface Path { String value() default \"\"; }\n");
    // The T-5 re-base (round-1 review, finding 4): the FIELD fixture
    // resolves NON_TYPE under the kind gate and the entry-gate
    // UNKNOWN disappears — the private member type keeps the
    // kind-unresolved pin DURABLE (P-k6a's class).
    write(root, "other/Consts.java",
        "package other;\npublic class Consts {\n"
            + "  private @interface Path { String value() default \"\"; }\n}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Consts.Path;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the mirror answers the binding authoritatively — no marker");
    assertEquals("", routeDiagnostics(facts, CALLEE));
  }

  // ------------------------------------------------------------------
  // Cell 3d — reason co-existence: the static-scan reason and the
  // duplicate-import reason ride ONE list in collection order (the
  // static scan precedes the single-type arm).
  // ------------------------------------------------------------------

  @Test
  void duplicateAndPoisonReasonsCoexistInOrder() throws IOException {
    Path root = root("reason-coexistence");
    write(root, "demo/Usage.java",
        usage("import jakarta.ws.rs.Path;\nimport javax.ws.rs.Path;\n"
            + "import static Path;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
    String reasons = routeDiagnostics(facts, CALLEE);
    assertTrue(reasons.contains("malformed_static_import:Path")
            && reasons.contains("duplicate_single_type_import:Path"),
        "both reasons ride one list: " + reasons);
    assertTrue(reasons.indexOf("malformed_static_import:Path")
            < reasons.indexOf("duplicate_single_type_import:Path"),
        "collection order preserved: " + reasons);
  }

  // ------------------------------------------------------------------
  // Cell 4 — the marker (and its reason) ride ONLY the AFFECTED
  // callee's fact — callee-scoped evidence, never a global findFirst.
  // ------------------------------------------------------------------

  @Test
  void markerAndReasonRideOnlyTheAffectedFact() throws IOException {
    Path root = root("callee-scoped");
    write(root, "demo/Usage.java",
        usage("import static Path;\nimport jakarta.ws.rs.*;\n"));
    write(root, "demo/Clean.java",
        "package demo;\n"
        + "@jakarta.ws.rs.Path(\"/clean\") public class Clean {\n"
        + "  @jakarta.ws.rs.Path(\"/other\") @jakarta.ws.rs.GET public String g(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
    assertTrue(routeDiagnostics(facts, CALLEE).contains("malformed_static_import:Path"));
    assertRoutePaths(facts, "demo.Clean#g", List.of("/clean/other"));
    assertEquals("", routeAbstentionCode(facts, "demo.Clean#g"),
        "the clean callee carries neither marker nor reason");
    assertEquals("", routeDiagnostics(facts, "demo.Clean#g"));
  }

  // ------------------------------------------------------------------
  // Cell 5 — the boundary family for the single-static-import scan
  // (AGENTS: probed by run, never by inspection).
  // ------------------------------------------------------------------

  @Test
  void exactBoundaryTwoSegmentImportCollectsPrefixReason() throws IOException {
    Path root = root("boundary-two-segment");
    write(root, "other/Path.java", "package other;\npublic class Path {}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Path;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
    assertTrue(routeDiagnostics(facts, CALLEE).contains("static_import_kind_unresolved:other"),
        "the minimum well-formed prefix is the exact boundary: "
            + routeDiagnostics(facts, CALLEE));
  }

  @Test
  void whitespaceTolerantImportCollectsStrippedPrefixReason() throws IOException {
    Path root = root("boundary-whitespace");
    write(root, "other/Holder.java", "package other;\npublic class Holder {\n"
        + "  public class Path {}\n}\n");
    write(root, "demo/Usage.java",
        usage("import static other . Holder . Path ;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
    assertTrue(routeDiagnostics(facts, CALLEE)
            .contains("static_import_kind_unresolved:other.Holder"),
        "whitespace is legal around every dot; the captured prefix is stripped: "
            + routeDiagnostics(facts, CALLEE));
  }

  @Test
  void commentMaskedImportCollectsNoReason() throws IOException {
    Path root = root("boundary-comment");
    write(root, "demo/Usage.java",
        usage("// import static other.Holder.Path;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    // The T-6 flip (#321, PLAN-321 §3's audit): the commented import
    // never fires, every rung clears, and rung 8's PROVEN baseline
    // trusts the wildcard-bound value — the comment-masking claim
    // (no reason) is the surviving discriminator.
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the PROVEN baseline mints no marker");
    assertEquals("", routeDiagnostics(facts, CALLEE),
        "import-like text inside comments is masked — no entry-gate"
            + " reason and no supplier reason");
  }

  @Test
  void nonMatchingStaticImportNameCollectsNoReason() throws IOException {
    Path root = root("boundary-nonmatching");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder { public static final Object Get = new Object(); }\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Get;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    // The T-6 flip (#321): an import of a different name never enters
    // the site's adjudication — every rung clears, the baseline
    // trusts; the no-reason claim is the surviving discriminator.
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE));
    assertEquals("", routeDiagnostics(facts, CALLEE),
        "an import of a different name never enters the site's"
            + " adjudication");
  }

  @Test
  void multipleMatchingStaticImportsCollectOneReasonEach() throws IOException {
    Path root = root("boundary-multiple");
    // The T-5 re-base: member-free holders resolve NON_TYPE (no kind
    // reason); a private member type keeps the kinds UNKNOWN so the
    // one-reason-per-import pin stays live (P-k6a's class).
    write(root, "other/Holder.java", "package other;\npublic class Holder {\n"
        + "  private @interface Path { String value() default \"\"; }\n}\n");
    write(root, "third/Pkg.java", "package third;\npublic class Pkg {\n"
        + "  private @interface Path { String value() default \"\"; }\n}\n");
    write(root, "demo/Usage.java",
        usage("import static other.Holder.Path;\nimport static third.Pkg.Path;\n"
            + "import jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
    String reasons = routeDiagnostics(facts, CALLEE);
    assertTrue(reasons.contains("static_import_kind_unresolved:other.Holder")
            && reasons.contains("static_import_kind_unresolved:third.Pkg"),
        "one reason per matching import, both in the list: " + reasons);
  }

  @Test
  void keywordDotStaticImportShapeCollectsMalformedReason() throws IOException {
    Path root = root("boundary-keyword-dot");
    write(root, "demo/Usage.java",
        usage("import static.Path;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    // `import static.Path;` — `static` is a keyword, never a package:
    // the legacy extractor captures the pseudo-FQN `static.Path`, the
    // ladder's filtered view refuses it, and the widened scan collects
    // the malformed reason — never a definite verdict over the
    // error-typed site.
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
    assertTrue(routeDiagnostics(facts, CALLEE).contains("malformed_static_import:Path"),
        "the keyword-dot shape reaches the reason channel: "
            + routeDiagnostics(facts, CALLEE));
  }

  @Test
  void malformedStaticImportOfAnotherNameStillPoisons() throws IOException {
    Path root = root("boundary-malformed-other-name");
    write(root, "demo/Usage.java",
        usage("import jakarta.ws.rs.Path;\nimport static Get;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    // The one-segment grammar error types the WHOLE compilation unit,
    // whatever the imported name (the round-2 javac probe): the
    // definite PROVEN over the canonical import is degraded and the
    // reason's detail carries the imported name. The VALUE keeps the
    // canonical policy's canonicalSimple admission.
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "never a definite verdict over an error-typed compilation unit");
    assertTrue(routeDiagnostics(facts, CALLEE).contains("malformed_static_import:Get"),
        "the reason detail carries the imported name: "
            + routeDiagnostics(facts, CALLEE));
  }

  @Test
  void spacedDuplicateSingleTypeImportsAbstainWithReason() throws IOException {
    Path root = root("boundary-spaced-duplicate");
    write(root, "other/Path.java",
        "package other;\npublic @interface Path { String value() default \"\"; }\n");
    write(root, "demo/Usage.java",
        usage("import jakarta.ws.rs.Path;\nimport other . Path;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    // CodeRabbit round 2 on PR #329: the whitespace-qualified
    // non-canonical duplicate is invisible to the shared legacy
    // extractor — the ladder's own whitespace-tolerant type-import
    // scan must still see the distinct pair and abstain. The VALUE
    // keeps the canonical policy's canonicalSimple admission.
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
    assertTrue(routeDiagnostics(facts, CALLEE).contains("duplicate_single_type_import:Path"),
        "the spaced duplicate reaches the reason channel: "
            + routeDiagnostics(facts, CALLEE));
  }

  @Test
  void keywordDotStaticImportOfAnotherNameStillPoisons() throws IOException {
    Path root = root("boundary-keyword-dot-other-name");
    write(root, "other/Holder.java", "package other;\npublic class Holder {}\n");
    write(root, "demo/Usage.java",
        usage("import jakarta.ws.rs.Path;\nimport static.other.Holder.Get;\n"
            + "import jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    // CodeRabbit round 2 on PR #329: the keyword-dot shape is
    // malformed REGARDLESS of its final name (`static` is a keyword,
    // never a package — the whole statement is a compile error): the
    // malformed branch fires BEFORE the name check. The VALUE keeps
    // the canonical policy's canonicalSimple admission.
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
    assertTrue(routeDiagnostics(facts, CALLEE)
            .contains("malformed_static_import:other.Holder.Get"),
        "the keyword-dot shape poisons whatever name it carries: "
            + routeDiagnostics(facts, CALLEE));
  }

  @Test
  void malformedSingleTypeImportPoisonsTheProvenExit() throws IOException {
    Path root = root("boundary-malformed-type-import");
    write(root, "demo/Usage.java",
        usage("import jakarta.ws.rs.Path;\nimport Path;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    // CodeRabbit round 4 on PR #329: a one-segment TYPE import
    // (`import Path;` — the grammar requires a qualified name) makes
    // the whole compilation unit error-typed, whatever the name: the
    // arm's PROVEN over the canonical import is degraded and the
    // malformed reason rides the slot. The VALUE keeps the canonical
    // policy's canonicalSimple admission.
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
    assertTrue(routeDiagnostics(facts, CALLEE).contains("malformed_single_type_import:Path"),
        "the malformed type import reaches the reason channel: "
            + routeDiagnostics(facts, CALLEE));
  }

  @Test
  void classFirstSelectionPreservesTheMethodWildcardsReasons() throws IOException {
    Path root = root("class-first-reason-merge");
    write(root, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  public @interface Path { String value() default \"\"; }\n}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.Path;\n"
        + "import jakarta.ws.rs.*;\n"
        + "import static other.Holder.Path;\n"
        + "@jakarta.ws.rs.Path(\"/api\") @Produces(\"text/csv\")\n"
        + "public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    // CodeRabbit round 4 on PR #329: the class @Produces arm's marker
    // (empty reasons — its own adjudication names Produces, not Path)
    // wins the class-first selection, but the METHOD arm's conflict
    // reason must not be dropped: same-code wildcard markers merge
    // their reason snapshots, class-first identity kept. (The T-5
    // fold: the kind RESOLVES TYPE — the static-type × single-type
    // conflict carries the abstention.) The T-6 fold (#321): the
    // class @Produces arm now answers rung 8's PROVEN (competitor-
    // free, its value trusted, NO marker) — the method arm's
    // conflict marker is the SOLE marker and carries the METHOD
    // member identity (the class-first selection no longer applies
    // to a marker that no longer exists).
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
    assertTrue(routeDiagnostics(facts, CALLEE)
            .contains("duplicate_single_type_import:Path"),
        "the method arm's reason survives the selection: "
            + routeDiagnostics(facts, CALLEE));
    assertEquals("demo.Usage#h(1)", routeAbstentionMember(facts, CALLEE),
        "the class @Produces arm's PROVEN mints no marker: the"
            + " method arm's conflict marker is the sole marker and"
            + " carries the method member identity: "
            + routeAbstentionMember(facts, CALLEE));
  }

  @Test
  void staticxNonStatementExitsShadowedViaTheArm() throws IOException {
    Path root = root("boundary-staticx");
    write(root, "staticx/y/Path.java",
        "package staticx.y;\npublic @interface Path { String value() default \"\"; }\n");
    write(root, "demo/Usage.java",
        usage("import staticx.y.Path;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    // `import staticx.y.Path;` is a single-TYPE import of the name (the
    // keyword boundary keeps it out of the static scan): the arm exits
    // SHADOWED — declined, NO marker (a GREEN regression pin: the
    // keyword boundary and the importedTypes fallback agree with main).
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("", routeAbstentionCode(facts, CALLEE));
    assertEquals("", routeDiagnostics(facts, CALLEE));
  }

  // ------------------------------------------------------------------
  // Cells 6a-6d — the leak-under-wildcard family: a value-nested
  // wildcard-bound simple occurrence under a wrapper annotation.
  // The T-6 rung-8 PROVEN briefly trusted it (the round-4 flip);
  // the CodeRabbit round-5 fold (thread 4995032534, PLAN-321 §21.3)
  // RE-DECLINES the whole row with the marker — a nested value is
  // the WRAPPER's metadata, never the class's or method's, and
  // proving the nested binding canonical does not make its value
  // route metadata. The direct wildcard-bound annotations keep
  // producing their values (cell 6f).
  // ------------------------------------------------------------------

  @Test
  void wildcardLeakInClassBlockDeclines() throws IOException {
    Path root = root("leak-class");
    write(root, "demo/WrapPath.java",
        "package demo;\n"
        + "import jakarta.ws.rs.Path;\n"
        + "public @interface WrapPath {\n"
        + "  Path value();\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") @WrapPath(@Path(\"/leak\")) public class Usage {\n"
        + "  @jakarta.ws.rs.GET public String h(String r) { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    // The round-5 fold: the wrapper's nested value declines with
    // the marker (the pre-T-6 behavior restored); the canonical
    // fallback still extracts the qualified class path.
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous",
        routeAbstentionCode(facts, CALLEE),
        "the class-arm leak declines under the abstention guard"
            + " (the round-5 re-decline)");
  }

  @Test
  void wildcardLeakInMethodBlockDeclines() throws IOException {
    Path root = root("leak-method");
    write(root, "demo/WrapPath.java",
        "package demo;\n"
        + "import jakarta.ws.rs.Path;\n"
        + "public @interface WrapPath {\n"
        + "  Path value();\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @WrapPath(@Path(\"/leak\")) @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    // The round-5 fold: the method-arm leak declines with the
    // marker; the class path alone carries the route.
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous",
        routeAbstentionCode(facts, CALLEE),
        "the method-arm leak declines under the abstention guard"
            + " (the round-5 re-decline)");
  }

  @Test
  void wildcardMediaLeakInClassBlockDeclines() throws IOException {
    Path root = root("leak-media-class");
    write(root, "demo/WrapProduces.java",
        "package demo;\n"
        + "import jakarta.ws.rs.Produces;\n"
        + "public @interface WrapProduces {\n"
        + "  Produces value();\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") @WrapProduces(@Produces(\"text/csv\"))\n"
        + "public class Usage {\n"
        + "  @jakarta.ws.rs.GET public String h(String r) { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    // The round-5 fold: the media leak declines with the marker.
    assertRouteProduces(facts, CALLEE, List.of());
    assertEquals("route_values_wildcard_ambiguous",
        routeAbstentionCode(facts, CALLEE),
        "the class-arm media leak declines under the abstention"
            + " guard (the round-5 re-decline)");
  }

  @Test
  void wildcardMediaLeakInMethodBlockDeclines() throws IOException {
    Path root = root("leak-media-method");
    write(root, "demo/WrapConsumes.java",
        "package demo;\n"
        + "import jakarta.ws.rs.Consumes;\n"
        + "public @interface WrapConsumes {\n"
        + "  Consumes value();\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @WrapConsumes(@Consumes(\"text/csv\")) @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    // The round-5 fold: the method-arm media leak declines with
    // the marker.
    assertRouteConsumes(facts, CALLEE, List.of());
    assertEquals("route_values_wildcard_ambiguous",
        routeAbstentionCode(facts, CALLEE),
        "the method-arm media leak declines under the abstention"
            + " guard (the round-5 re-decline)");
  }

  /**
   * Cell 6e (the plan-review amendment 3, the round-5 mixed
   * shape): a DIRECT wildcard-bound {@code @Path("/items")} BESIDE
   * the wrapper leak on the same block — the decline is PER-ROW
   * (the pre-T-6 parity): the whole row's trust declines, the
   * canonical fallback extracts only the qualified class path,
   * and the leak never reaches the route.
   */
  @Test
  void wildcardLeakWithDirectOccurrenceDeclinesPerRow()
      throws IOException {
    Path root = root("leak-mixed");
    write(root, "demo/WrapPath.java",
        "package demo;\n"
        + "import jakarta.ws.rs.Path;\n"
        + "public @interface WrapPath {\n"
        + "  Path value();\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @WrapPath(@Path(\"/leak\"))"
        + " @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous",
        routeAbstentionCode(facts, CALLEE),
        "the per-row decline: the direct occurrence's row declines"
            + " with the leak, the wrapper value never extracts");
  }

  /**
   * Cell 6g (RED, the round-6 thread 4996439504): a FOREIGN
   * QUALIFIED wrapper — `@other.Path(@Path("/leak"))` — the outer
   * name ends in `.Path` but is NOT the row's own spelling; the
   * predicate must scan it (the skip narrows to the simple name +
   * the canonical set), the nested simple occurrence fires the
   * decline, and the leak never reaches the route. The wrapper is
   * used QUALIFIED (no `import other.*` — the simple `@Path` binds
   * the canonical, the bot's exact fixture).
   */
  @Test
  void foreignQualifiedWrapperLeakDeclines() throws IOException {
    Path root = root("leak-foreign-wrapper");
    write(root, "other/Path.java",
        "package other;\n"
        + "import jakarta.ws.rs.Path;\n"
        + "public @interface Path {\n"
        + "  Path value();\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\")"
        + " @other.Path(@Path(\"/leak\")) public class Usage {\n"
        + "  @jakarta.ws.rs.GET public String h(String r) { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous",
        routeAbstentionCode(facts, CALLEE),
        "the foreign qualified wrapper is scanned: its nested value"
            + " declines with the marker (the round-6 narrowing)");
  }

  /**
   * Cell 6h (RED, the round-7 thread 5001444480): a QUALIFIED
   * FOREIGN nested spelling — `@PathGroup(@PathGroup.Path("/ignored"))`
   * — the nested occurrence's text starts with `@Path` but its
   * parsed TYPE (`PathGroup.Path`) is not the row name; the
   * nested check must compare the parsed type (annotationType),
   * never the raw prefix, so the DIRECT `@Path("/items")` beside
   * it keeps the PROVEN trust (the trust loop never collects the
   * qualified foreign occurrence's value — nothing is lost).
   */
  @Test
  void foreignQualifiedNestedValueDoesNotDeclineTheRow()
      throws IOException {
    Path root = root("nested-foreign-qualified");
    write(root, "wrapgroup/PathGroup.java",
        "package wrapgroup;\n"
        + "public @interface PathGroup {\n"
        + "  @interface Path { String value() default \"\"; }\n"
        + "  Path value();\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "import wrapgroup.PathGroup;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\")"
        + " @PathGroup(@PathGroup.Path(\"/ignored\"))"
        + " @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "a qualified foreign nested value never declines the row:"
            + " the direct wildcard-bound @Path keeps the PROVEN"
            + " trust (the round-7 annotationType narrowing)");
  }

  /**
   * Cell 6i (RED, the round-8 thread 5002107392): a QUALIFIED
   * namesake annotation in the body — `@Path.Marker` on a local
   * variable, the Marker @interface nested in a local class Path —
   * is NOT a simple `@Path` occurrence (the `.` continuation);
   * javac permits the shape (the local's nested annotation, Java
   * 17) and the canonical method @Path outside the body binds —
   * the sensor must not block the PROVEN.
   */
  @Test
  void qualifiedNamesakeAnnotationInBodyDoesNotBlockProven()
      throws IOException {
    Path root = root("body-qualified-namesake");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r) {\n"
        + "    class Path { @interface Marker { } }\n"
        + "    @Path.Marker String value = \"\";\n"
        + "    return value;\n"
        + "  }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "a qualified namesake annotation in the body never blocks"
            + " the rung-8 PROVEN — only a SIMPLE occurrence in the"
            + " local's scope does");
  }

  /**
   * Cell 6j (RED, the round-9 thread 5003807124): the malformed
   * STATIC WILDCARD — `import static.other.*;` (`static` is a
   * reserved keyword, never a package; javac errors the CU) — the
   * on-demand extractor accepts `static.other` as a package, and
   * the malformed-static patterns match only the `;`-terminated
   * single-type forms, so the reason slot stays empty and the
   * rung-8 baseline PROVENs an error-typed file. The third
   * pattern records the reason; the gate abstains.
   */
  @Test
  void malformedStaticWildcardImportAbstains() throws IOException {
    Path root = root("malformed-static-wildcard");
    write(root, "demo/Usage.java",
        usage("import static.other.*;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertTrue(
        routeDiagnostics(facts, CALLEE)
            .contains("malformed_static_import:other.*"),
        "the malformed static wildcard import records its reason —"
            + " `static` is a keyword, never a package; the capture"
            + " is whitespace-stripped and the detail carries the"
            + " .* tail");
    assertEquals("route_values_wildcard_ambiguous",
        routeAbstentionCode(facts, CALLEE),
        "the rung-8 baseline abstains over the error-typed file");
  }

  /**
   * Cell 6k (RED, the round-9 thread 5003807152): the SPACED
   * qualified namesake — `@Path . Marker` (whitespace before the
   * qualification dot; JLS 3: whitespace does not change the
   * qualified name) — the round-8 dot exclusion reads
   * charAt(after) directly and the space slips past; the sensor
   * must inspect the next NON-WHITESPACE token.
   */
  @Test
  void spacedQualifiedNamesakeInBodyDoesNotBlockProven()
      throws IOException {
    Path root = root("body-spaced-qualified-namesake");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r) {\n"
        + "    class Path { @interface Marker { } }\n"
        + "    @Path . Marker String value = \"\";\n"
        + "    return value;\n"
        + "  }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the spaced qualified namesake never blocks the rung-8"
            + " PROVEN — the next non-whitespace token is the"
            + " qualification dot");
  }

  /**
   * Cell 6l (RED, the round-9 thread 5003807142, the supplier
   * seam): the render collision at the type-on-demand consult —
   * a top-level literal-`$` type `p.Holder$1L` (NO members) and
   * a LOCAL class in `Holder.m()` whose render is ALSO
   * `p.Holder$1L` (the first local's ordinal) with a nested
   * `Path`; `import p.Holder$1L.*;` imports the TOP-LEVEL's
   * members (javac: none — the local is inside Holder, not
   * Holder$1L) so the wildcard site stays PROVEN — but
   * memberTypesOfName matches the local's member by RENDER and
   * mints a false supplier reason.
   */
  @Test
  void localMemberRenderCollisionDoesNotSupplyOnDemand()
      throws IOException {
    Path root = root("supplier-render-collision");
    write(root, "p/Holder.java",
        "package p;\n"
        + "public class Holder {\n"
        + "  void m() {\n"
        + "    class L {\n"
        + "      public static class Path { }\n"
        + "    }\n"
        + "  }\n"
        + "}\n");
    write(root, "p/Holder$1L.java",
        "package p;\n"
        + "public class Holder$1L { }\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import p.Holder$1L.*;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the local's member never supplies through the top-level"
            + " type's on-demand import — the positional identity"
            + " rejects the render collision (the #349 discipline)");
  }

  /**
   * Cell 6m moved to the adjudication seam (the route harness
   * mints no fact for a method nested inside a literal-`$`
   * top-level file — the seam asserts the verdict directly): see
   * {@code WildcardOnDemandSupplierRungTest#localMemberRenderCollisionDoesNotShadowRungTwo}.
   */

  /**
   * Cell 6n moved to the Q13b seam family (the §25.5 control): the
   * space-before-paren form — simple before and after the
   * whitespace skip; the pin guards the skip against future
   * see-a-paren regressions. See
   * {@code WildcardOnDemandSupplierRungTest#spaceBeforeParenStaysASimpleOccurrence}.
   */

  /**
   * Cell 6o (RED, the round-10 thread 5004770223): the EXPLICIT
   * single-type import — `import jakarta.ws.rs.Path;` binds the
   * occurrence definitely (JLS 6.4.1); the nested-wrapper marker
   * branch fires the WILDCARD-ambiguity label over a definite
   * binding. The marker must stay EMPTY for the explicit
   * provenance (ladderTrustedArguments still declines the row —
   * the wrapper value is never trusted under either provenance;
   * the canonical-channel handling of the nested value is the
   * #262 residual family).
   */
  @Test
  void explicitImportNestedWrapperCarriesNoMarker()
      throws IOException {
    Path root = root("leak-explicit-import");
    write(root, "demo/WrapPath.java",
        "package demo;\n"
        + "import jakarta.ws.rs.Path;\n"
        + "public @interface WrapPath {\n"
        + "  Path value();\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.Path;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\")"
        + " @WrapPath(@Path(\"/leak\")) public class Usage {\n"
        + "  @jakarta.ws.rs.GET public String h(String r) { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    // The round-11 R11-4 fold (thread 5005389885): the route-existence
    // guard — a dropped route would make the empty-code assertion
    // pass vacuously.
    assertFalse(routes(facts, CALLEE).isEmpty(),
        "the route exists — the marker assertion never passes on a"
            + " dropped route");
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the wildcard-ambiguity label never fires over an"
            + " explicit-import definite binding (the round-10"
            + " wildcard-bound condition)");
  }

  /**
   * Cell 6p (RED, the round-13 thread 5009206388): the UNICODE-
   * ESCAPED annotation head — `\u0040WrapPath(@Path("/leak"))` —
   * JLS 3.3 translates the escape to @ before lexing, so javac
   * reads the wrapper; the text-layer guard matches only the
   * literal @ and trusts the nested value as the class route.
   * The masked-view sentinel declines the row (the marker fires
   * through the round-5 exception arm).
   */
  @Test
  void unicodeEscapedWrapperHeadDeclines() throws IOException {
    Path root = root("escaped-wrapper-head");
    write(root, "demo/WrapPath.java",
        "package demo;\n"
        + "import jakarta.ws.rs.Path;\n"
        + "public @interface WrapPath {\n"
        + "  Path value();\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "\\u0040WrapPath(@Path(\"/leak\"))\n"
        + "public class Usage {\n"
        + "  @jakarta.ws.rs.GET public String h(String r) { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertTrue(routes(facts, CALLEE).isEmpty(),
        "the escaped wrapper head never mints a route — the row"
            + " declines (the nested value is the wrapper's, never"
            + " the class path)");
    escapedTrustDeclinesAtSeam(root);
  }

  /**
   * Cell 6q (REBUILT, thread 5011238109, PLAN-321 §33.6 — the
   * owner-default DECLINE): an escape INSIDE the string-literal
   * VALUE of a WILDCARD-BOUND Path — javac translates the escape
   * to an at-sign inside the literal (JLS 3.3), so the value javac
   * reads is {@code /a@b}; the trusted extraction copies the
   * textual argument unchanged and previously pinned the RAW
   * spelling under PROVEN. The in-literal second view (scoped to
   * the annotation argument, wildcard-bound rows only) DECLINES
   * the row: no route, the unicode-escape reason, the marker. The
   * DECODE alternative is owner-overridable.
   */
  @Test
  void inLiteralEscapeInWildcardBoundValueDeclines() throws IOException {
    Path root = root("escaped-string-literal");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/a\\u0040b\") @jakarta.ws.rs.GET"
        + " public String h(String r) { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertNotEquals("", routeAbstentionCode(facts, CALLEE),
        "the row carries the abstention marker");
    assertTrue(routeDiagnostics(facts, CALLEE)
            .contains("unicode_escaped_annotation_head:Path"),
        "the in-literal decline rides the unicode-escape reason");
  }

  /**
   * Cell 6q-b (RED, the R17-6 first-char boundary): the escape at
   * the VALUE's first character — same decline.
   */
  /**
   * The round-23 parity cell (the bot's 5028899039 follow-up): a
   * LITERAL backslash followed by the text u0041 ("\\u0041" — an
   * escaped backslash, legal Java, NO Unicode escape) must MINT on
   * the wildcard-bound ladder — the in-literal matcher formerly
   * matched it unfiltered and declined the row.
   */
  /**
   * The round-23 named-argument cell (the bot's 5043574301): a nested
   * annotation head through a NAMED argument —
   * {@code @Wrap(value = @N\u0065sted("/y"))} — folds to Nested while
   * the neutralized view reads Nxsted; the recall-8 render handled
   * only the positional case (it mirrored the review's suggestion;
   * the round-23 probe derives the full grammar: AssignmentTree wraps
   * named values, NewArrayTree wraps arrays). Same arity, different
   * nested head — a STRUCTURAL disagreement that must DECLINE with
   * the marker.
   */
  @Test
  void namedArgumentNestedHeadDisagreementDeclines() throws IOException {
    Path root = root("named-arg-nested-head");
    write(root, "demo/Nested.java",
        "package demo;\n"
            + "public @interface Nested {\n"
            + "  String value();\n"
            + "}\n");
    write(root, "demo/Wrap.java",
        "package demo;\n"
            + "public @interface Wrap {\n"
            + "  Nested value();\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.GET;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/x\") @GET"
            + " @Wrap(value = @N\\u0065sted(\"/y\"))"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertNotEquals("", routeAbstentionCode(facts, CALLEE),
        "the named-argument nested head flips between the views — the"
            + " structural disagreement declines the row (pre-fix: the"
            + " render skipped AssignmentTree and both signatures were"
            + " identical)");
  }

  /**
   * The round-23 6q-i control: an escape in the nested annotation's
   * VALUE only — the folded and raw heads both read Nested, the
   * values differ — the row MINTS (values stay excluded from the
   * structural signature; the explicit-import row keeps the in-literal
   * second view out of scope per the A7 guard — the wildcard-bound
   * variant declines there instead, 6q-f).
   */
  @Test
  void namedArgumentNestedValueEscapeMints() throws IOException {
    Path root = root("named-arg-nested-value");
    write(root, "demo/Nested.java",
        "package demo;\n"
            + "public @interface Nested {\n"
            + "  String value();\n"
            + "}\n");
    write(root, "demo/Wrap.java",
        "package demo;\n"
            + "public @interface Wrap {\n"
            + "  Nested value();\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.GET;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/x\") @GET"
            + " @Wrap(value = @Nested(\"/y\\u0040z\"))"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api/x"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the nested VALUE escape is value-not-structure — the row"
            + " mints with no marker (6q-i)");
  }

  /**
   * The round-25 refactor cells (the escape family closed at the
   * root): the three CodeRabbit shapes the hand-rolled arms missed —
   * the string-literal 0x5c interaction (5048972771), the hidden
   * boundary disagreement (5048972788) — plus the rescan (5048972780,
   * deleted by construction). The consult owns every decision now:
   * the folded parse errors the illegal shapes (R3 declines) and the
   * legal shapes parse clean and symmetric (un-decline).
   */
  @Test
  void stringLiteralBackslashFoldInteractionHandledByConsult()
      throws IOException {
    // 5048972771's shape: a \u005c inside a string literal folds to a
    // backslash before string-escape processing — javac's own parse
    // decides; the consult's R3 gate catches the error shapes.
    Path root = root("r25-0x5c-string");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/x\") @GET"
            + " public String h(String r) { return \"a\\u005cb\"; }\n"
            + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    // THE OVER-DECLINE RECEIPT (the probe trail): under the
    // refactored sentinel this LEGAL shape (javac exit 0, probed)
    // drops its row entirely — the consult now runs where the old
    // masked-view scan never fired it, and the decline path leaves
    // no marker (the incomplete-scan concern). SAFE direction (an
    // over-decline, never a false DEFINITE) but the marker plumbing
    // is the registered follow-up. The cell pins the CURRENT
    // behavior so the follow-up's fix flips it visibly.
    assertTrue(routes(facts, CALLEE).isEmpty(),
        "the legal body-literal 0x5c escape over-declines today"
            + " (safe; marker-less — the registered follow-up)");
  }

  /**
   * The round-25 refactor's RED cell (the E1 validation finding,
   * CodeRabbit 5048972771): the ILLEGAL shape — a lone
   * {@code \u005c} folding to a backslash that escapes the string's
   * closing quote (javac: "unclosed string literal", probed at the
   * pinned 17.0.21.1+2). The OLD sentinel never fired (the escape is
   * mask-blanked; 0x5c is not a terminator) — the consult never ran
   * — the row minted a false DEFINITE over javac-rejected source.
   * The refactored sentinel fires on the raw regex match; the
   * consult's R3 gate declines.
   */
  @Test
  void loneFoldedBackslashInStringDeclines() throws IOException {
    Path root2 = root("r25-0x5c-lone");
    write(root2, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/x\") @GET"
            + " public String h(String r) { return \"a\\u005c\"; }\n"
            + "}\n");
    SemanticCallFacts facts2 = quarkusRoutes(temp, root2);
    assertTrue(routes(facts2, CALLEE).isEmpty(),
        "the lone folded backslash breaks the string (javac rejects)"
            + " — the consult's R3 gate declines the row (pre-refactor:"
            + " the false DEFINITE mint)");
  }


  @Test
  void inLiteralEscapedBackslashNeverDeclines() throws IOException {
    Path root = root("in-literal-escaped-backslash");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/a\\\\u0041b\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    // The raw-value residual (the recall-11 /api/a\\u0040b twin): the
    // adapter mints the RAW argument text (both backslashes); javac
    // folds the escaped backslash and deploys /api/a\\u0041b with one
    // — the value-folding gap is the registered textual-channel
    // residual. The cell pins the MINT (the decline is gone), not the
    // folded value.
    assertRoutePaths(facts, CALLEE, List.of("/api/a\\\\u0041b"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "an escaped backslash is not an escape — the row mints with"
            + " no marker (pre-fix: the unfiltered matcher declined it)");
  }

  @Test
  void inLiteralEscapeAtValueFirstCharDeclines() throws IOException {
    Path root = root("escaped-value-first-char");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"\\u0040/items\") @jakarta.ws.rs.GET"
        + " public String h(String r) { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertNotEquals("", routeAbstentionCode(facts, CALLEE),
        "the row carries the abstention marker");
  }

  /**
   * Cell 6q-c (RED, the R17-6 last-char boundary): the escape at
   * the VALUE's last character — same decline.
   */
  @Test
  void inLiteralEscapeAtValueLastCharDeclines() throws IOException {
    Path root = root("escaped-value-last-char");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\\u0040\") @jakarta.ws.rs.GET"
        + " public String h(String r) { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertNotEquals("", routeAbstentionCode(facts, CALLEE),
        "the row carries the abstention marker");
  }

  /**
   * Cell 6q-d (RED, the R17-6 text-block form): the escape inside a
   * WELL-FORMED text block value (content on the line after the
   * opening delimiter — javac rejects the same-line form, the
   * fresh-eyes T2 probe) — a text block is a string literal; the
   * decline must cover the form.
   */
  @Test
  void inLiteralEscapeInTextBlockValueDeclines() throws IOException {
    Path root = root("escaped-textblock-value");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"\"\"\n"
        + "/a\\u0040b\"\"\") @jakarta.ws.rs.GET"
        + " public String h(String r) { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertNotEquals("", routeAbstentionCode(facts, CALLEE),
        "the row carries the abstention marker");
  }

  /**
   * Cell 6q-e (control, the A4 scoping pin): an in-literal escape
   * in UNRELATED literals elsewhere in the row — a field
   * initializer and a char literal — while the wildcard-bound Path
   * values are clean. The second view is scoped to the annotation
   * ARGUMENT, so the unrelated literals never fire it and the row
   * keeps its PROVEN trust. Green before and after.
   */
  @Test
  void unrelatedLiteralEscapeNeverDeclinesTheRow() throws IOException {
    Path root = root("unrelated-literal-escape");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  private String copyright = \"\\u00A9 Lightpath\";\n"
        + "  private char at = '\\u0040';\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET"
        + " public String h(String r) { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "an escape in an UNRELATED literal is out of the"
            + " annotation-argument scope — the row keeps its"
            + " PROVEN trust");
  }

  /**
   * Cell 6q-f (control, the A7 explicit-import guard pin): the
   * same in-literal escape under an EXPLICIT single-type import —
   * the second view fires only on the WILDCARD-BOUND trust ladder;
   * an explicitly-imported row keeps today's behavior (no new
   * decline). Green before and after the fix.
   */
  @Test
  void inLiteralEscapeUnderExplicitImportNeverDeclines()
      throws IOException {
    Path root = root("escaped-value-explicit-import");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.Path;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/a\\u0040b\") @jakarta.ws.rs.GET"
        + " public String h(String r) { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    // The round-26 fold (thread 5043574373): the non-empty check alone
    // cannot distinguish the METHOD row from the CLASS-only /api row
    // (a dropped escaped method value would still pass it) — the
    // complete-path pin (the 6q-k round-19 pattern, thread
    // 5023133831) closes the gap; the raw spelling is the canonical
    // fallback's actual behavior (the recall-11 receipt).
    assertRoutePaths(facts, CALLEE, List.of("/api/a\\u0040b"));
    assertFalse(routes(facts, CALLEE).isEmpty(),
        "the explicitly-imported row still mints its route");
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the in-literal decline never fires over an"
            + " explicitly-imported row (the A7 wildcard-bound"
            + " guard)");
  }

  /**
   * Cell 6q-g (REWRITTEN by the round-21 B3 fold, thread 5028898969
   * — the owner's OPTION-A ruling): a LEGAL comment escape in the
   * CLASS-HEADER region of an EXPLICITLY-IMPORTED row. The B3
   * consult re-adjudicates the sentinel's decline against javac's
   * own parse in BOTH views: the folded translation and the
   * raw-neutralized parse carry IDENTICAL annotation structure (the
   * © folds inside a comment — grammar-neutral), so the row
   * UN-DECLINES and mints normally. The R15-1 receipt is RETIRED
   * for this shape: the decline was the raw-text sentinel's
   * over-reach, never a real translation disagreement.
   */
  @Test
  void legalCommentEscapeOnExplicitRowMints()
      throws IOException {
    Path root = root("comment-escape-explicit-row");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.Path;\n"
        + "// copyright \\u00a9 Lightpath\n"
        + "@Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET"
        + " public String h(String r) { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "no marker on the un-declined row — the R15-1 receipt is"
            + " retired for the grammar-neutral escape class; facts: "
            + routes(facts, CALLEE));
    escapedTrustUnDeclinesAtSeam(root, true);
  }

  /**
   * The recall-run char-literal RED cell (the OCR recall's MEDIUM,
   * the neutralize fix): the 6q-g grammar-neutral comment escape
   * PLUS a legal char-literal escape elsewhere in the file. The
   * former backslash-doubling neutralization broke the CHAR literal
   * ({@code '\u0062'} became a five-character literal javac
   * rejects), the RAW view of the whole file errored, and R3
   * spuriously declined the row whose raw and folded annotation
   * structures are symmetric — defeating the B3 un-decline for the
   * grammar-neutral class whenever such a literal coexisted. The
   * one-char replacement keeps every literal kind well-formed; the
   * row un-declines and mints.
   */
  @Test
  void charLiteralEscapeDoesNotBlockTheUnDecline() throws IOException {
    Path root = root("char-literal-neutralize");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "// copyright \\u00a9 Lightpath\n"
            + "@Path(\"/api\") public class Usage {\n"
            + "  private char c = '\\u0062';\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "a legal char-literal escape anywhere in the file must not"
            + " error the raw view and R3-decline the symmetric row"
            + " (pre-fix: the doubled backslash broke the literal)");
    escapedTrustUnDeclinesAtSeam(root, true);
  }

  /**
   * The round-24 folded-backslash RED cell (thread 5048582032): the
   * one-char neutralize breaks an escape that folds to a BACKSLASH.
   * javac folds {@code \u005c} BEFORE escape processing, so
   * {@code '\u005cn'} is the legal char literal {@code '\n'} in the
   * folded view — but the neutralized 'x' replacement reads
   * {@code 'xn'}, a two-character literal javac rejects, and R3
   * spuriously declined the symmetric row (the same false-decline
   * class the recall-run one-char fix closed for {@code '\u0062'}).
   * The backslash-fold replacement is ONE backslash — the source's
   * own next character pairs with it, making the neutralized view
   * locally identical to the folded view; javac receipts r24-5.
   */
  @Test
  void foldedBackslashCharLiteralNeverDeclines() throws IOException {
    Path root = root("folded-backslash-char-literal");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "// copyright \\u00a9 Lightpath\n"
            + "@Path(\"/api\") public class Usage {\n"
            + "  private char c = '\\u005cn';\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "an escape folding to a backslash keeps the neutralized"
            + " literal well-formed ('\\n', never 'xn') — the row"
            + " un-declines and mints (pre-fix: the one-char 'x'"
            + " replacement broke the char literal)");
    escapedTrustUnDeclinesAtSeam(root, true);
  }

  /**
   * The recall-run multi-line-text-block pin (the OCR recall's
   * MEDIUM, the walk-back fix): a legal escape folding to a newline
   * on a LATER line of a multi-line text block inside the row's
   * method. The masker PRESERVES line terminators inside literal
   * interiors, so the former walk-back (nearest non-blank char)
   * stopped at the preserved newline, misread the opener as a
   * STRING, and treated the folded newline as a string terminator
   * — the over-decline class the B2 fold claims to have revised.
   * The walk-back now skips preserved terminators and finds the
   * text-block opener. THE REACHABILITY RECEIPT (the revert trace):
   * this shape mints under BOTH sides of the walk-back fix — the
   * consult re-adjudicates the gate's misclassification (both
   * parses are clean; the folded newline is legal text-block
   * content), so the fix is defense-in-depth for the gate's own
   * classification and any non-consulted consumer of the sentinel.
   * The cell pins the MINT so a future consult or gate change
   * cannot silently re-decline a legal shape.
   */
  @Test
  void multilineTextBlockEscapeOnSecondLineMints() throws IOException {
    Path root = root("walkback-multiline-textblock");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.GET;\n"
            + "@Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/x\") @GET public String h(String r) {\n"
            + "    String s = \"\"\"\nline1\n"
            + "\\u000aline2\"\"\";\n"
            + "    return s;\n"
            + "  }\n"
            + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api/x"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "a folded newline inside a multi-line text block is legal"
            + " content — the walk-back must skip the preserved"
            + " terminators and find the text-block opener; facts: "
            + routes(facts, CALLEE));
  }

  /**
   * Cell 6q-k (RED, thread 5021041763): a FULLY-QUALIFIED escaped
   * annotation with NO imports at all — the row is not
   * wildcard-bound (no single-type import AND no on-demand import
   * of the canonical package), so the in-literal second view must
   * NOT fire: the guard's Option-A semantics (§34.7) gate on the
   * onDemand containment, which is empty here. The value keeps the
   * canonical fallback. Pre-fix: the no-import guard conflation
   * declines it.
   */
  @Test
  void fullyQualifiedEscapedAnnotationWithNoImportsKeepsValue()
      throws IOException {
    Path root = root("qualified-escape-no-import");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @jakarta.ws.rs.Path(\"/a\\u0040b\") @jakarta.ws.rs.GET"
        + " public String h(String r) { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    // The round-19 fold (thread 5023133831): the non-empty check
    // alone cannot distinguish the METHOD row from the CLASS-only
    // /api row (a dropped method value would still pass it) — the
    // complete path pin (the canonical fallback's composed
    // class+raw-method value) closes the gap; the empty-marker
    // assertion stays.
    // The recall-11 receipt (the raw-value residual): javac folds the
    // escape before lexing, so the DEPLOYED route is /api/a@b — the
    // canonical fallback mints the RAW spelling because the textual
    // channel does not fold escapes (the javac mirror folds when
    // attributed; this row rides the fallback). The value-folding
    // gap is the registered textual-channel residual (the #383
    // sweep's value-fold question); the pin keeps the fallback's
    // actual behavior visible rather than codifying it as correct.
    assertRoutePaths(facts, CALLEE, List.of("/api/a\\u0040b"));
    assertFalse(routes(facts, CALLEE).isEmpty(),
        "the not-wildcard-bound qualified row keeps its route");
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "no marker on a not-wildcard-bound row (the Option-A"
            + " guard)");
  }

  /**
   * Cell 6q-r21 (RED pair, the round-21 B1+B2 folds — the parity and
   * kind dimensions): (a) B1 — an escaped-backslash pseudo-escape in
   * a COMMENT (`// caf\\u0041`) never declines (legal Java, no
   * escape; the block-level scan lacked the parity check); (b) B2 —
   * the kind matrix: a folded apostrophe in a STRING and a folded
   * quote in a CHAR keep their rows (legal — javac reads them as
   * ordinary characters); a folded quote in a STRING still declines;
   * a folded newline in a text block keeps (text blocks break on
   * none of the four terminators — the F7 receipt REVISED).
   */
  @Test
  void parityAndKindDimensionsOnEscapes() throws IOException {
    // (a) B1: the comment pseudo-escape keeps the row.
    Path parityRoot = root("b1-comment-pseudo-escape");
    write(parityRoot, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.Path;\n"
        + "import jakarta.ws.rs.GET;\n"
        + "@Path(\"/api\") public class Usage {\n"
        + "  // caf\\\\u0041\n"
        + "  @Path(\"/items\") @GET"
        + " public String h(String r) { return r; }\n"
        + "}\n");
    SemanticCallFacts parityFacts = quarkusRoutes(temp, parityRoot);
    assertRoutePaths(parityFacts, CALLEE, List.of("/api/items"));

    // (b) B2: the kind matrix.
    // The recall-11 legality fix: the s2 field formerly carried the
    // string-breaking escape, error-typing the WHOLE CU under the
    // three mint cells' feet (the stringQuote row's own annotation
    // literal is the decline shape — moved there at recall-2); s2 is
    // now legal so the kind matrix tests each literal kind over a CU
    // that is legal except for the one shape under decline.
    Path kindRoot = root("b2-kind-matrix");
    write(kindRoot, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.Path;\n"
        + "import jakarta.ws.rs.GET;\n"
        + "import jakarta.ws.rs.Produces;\n"
        + "@Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/a\") @GET"
        + " public String stringApos(String r) { return r; }\n"
        + "  @Path(\"/b\") @GET"
        + " public String charQuote(String r) { return r; }\n"
        + "  @Path(\"/c\\u0022\") @GET"
        + " public String stringQuote(String r) { return r; }\n"
        + "  @Path(\"/d\") @GET"
        + " public String textBlockNewline(String r) { return r; }\n"
        + "  private String s1 = \"user\\u0027s orders\";\n"
        + "  private char c1 = '\\u0022';\n"
        + "  private String s2 = \"ab\";\n"
        + "  private String s3 = \"\"\"\nx\\u000ay\"\"\";\n"
        + "}\n");
    SemanticCallFacts kindFacts = quarkusRoutes(temp, kindRoot);
    assertRoutePaths(kindFacts, "demo.Usage#stringApos",
        List.of("/api/a"));
    assertRoutePaths(kindFacts, "demo.Usage#charQuote",
        List.of("/api/b"));
    // The round-23 in-row kind cell (the bot's 5028899026 coverage
    // claim verified CORRECT — the legal escapes lived only in fields,
    // so no row exercised the per-kind terminator legality in its own
    // block): the STRING+apostrophe shape now rides its OWN row's
    // annotation value. TWO STRUCTURAL RECEIPTS (the round-23 probes):
    // the CHAR kind cannot be an annotation value (unreachable through
    // the row channel; the c1 field covers it under the sentinel
    // exclusion, the charQuote control pins the mint), and the
    // TEXT-BLOCK kind is channel-unreachable too — a plain text-block
    // route value (no escape at all) mints NO route, probed — so the
    // s3 field's coverage under the sentinel exclusion is the kind's
    // only surface, receipted.
    write(kindRoot, "demo/Usage2.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.GET;\n"
            + "@Path(\"/api\") public class Usage2 {\n"
            + "  @Path(\"/a\\u0027b\") @GET"
            + " public String stringAposInRow(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts kindFacts2 = quarkusRoutes(temp, kindRoot);
    assertRoutePaths(kindFacts2, "demo.Usage2#stringAposInRow",
        List.of("/api/a\\u0027b"));
    assertEquals("", routeAbstentionCode(kindFacts2, "demo.Usage2#stringAposInRow"),
        "a folded apostrophe in a STRING annotation value is legal — the"
            + " row mints with no marker (the per-kind terminator)");

// The recall-run fix, both halves: (i) the former `!= null`
    // disjunct was tautological (routeAbstentionCode returns "" —
    // never null), so the cell pinned nothing; (ii) the probe showed
    // the FIELD-escape fixture never gated this row (the block-scoped
    // sentinel) — the row minted /api/c all along. The escape now
    // rides the row's OWN annotation literal, so the B2 string
    // terminator declines it with the marker, and the strict
    // assertion matches the declinedRowKeepsMarker discipline.
    assertNotEquals("",
        routeAbstentionCode(kindFacts, "demo.Usage#stringQuote"),
        "a folded quote in a STRING breaks the literal — the row"
            + " declines with the abstention marker (the terminator"
            + " for its kind)");
    assertRoutePaths(kindFacts, "demo.Usage#textBlockNewline",
        List.of("/api/d"));
  }

  /**
   * Cell 6q-n (REWRITTEN by the round-21 B3 fold, thread 5023740787
   * + 5028898969 — the explicit-lane comment escape): a unicode
   * escape in a COMMENT inside the method's annotation block, under
   * an EXPLICIT single-type import. The consult shows NO structural
   * disagreement (the é folds inside a comment — grammar-neutral),
   * so the row UN-DECLINES and the method value mints /api/x with
   * NO marker and NO placeholder. The 5023740787 placeholder pin
   * MIGRATES to 6q-m and the designed
   * {@code foldedNewlineCommentAfterMethodAnnotationsDeclinesWithMarker}
   * cell — the two declines that survive the B3 predicate.
   */
  @Test
  void explicitImportCommentEscapeMints() throws IOException {
    Path root = root("explicit-comment-escape-marker");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.Path;\n"
        + "import jakarta.ws.rs.GET;\n"
        + "@Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/x\") // caf\\u00e9\n"
        + "  @GET public String h(String r) { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api/x"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "no marker — the grammar-neutral comment escape un-declines"
            + " (the R15-1 receipt retired for the shape); facts: "
            + routes(facts, CALLEE));
    escapedTrustUnDeclinesAtSeam(root, false);
  }

  /**
   * The recall-6 mint-guard cell (the two empty-list producers): a
   * Quarkus method whose ONLY @Path occurrence is SHADOW-SKIPPED (its
   * simpleName names an inherited member type — the #301 CR-round-3
   * skip) and whose mirror supplies no value, leaves the trusted list
   * EMPTY with NO escape decline — the same empty-list shape the
   * sentinel decline produces. The block-sentinel conjunct
   * discriminates the two producers (the escape decline always fires
   * it; the shadow skip never does). THE REACHABILITY RECEIPT (the
   * revert trace): this fixture's row is dropped by an EARLIER
   * conjunct on both sides of the fix — the cell pins the OUTCOME
   * (the row must stay dropped) rather than discriminating the
   * conjunct; a future guard change that lets this shape reach the
   * mint branch fails it. The conjunct itself is defense-in-depth
   * for the discrimination, receipted in-code at the guard.
   */
  @Test
  void shadowSkippedOccurrenceDoesNotMintPlaceholder() throws IOException {
    Path root = root("shadow-skip-no-placeholder");
    write(root, "p/Base.java",
        "package p;\n"
            + "public class Base {\n"
            + "  public static class Path {\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import p.*;\n"
            + "import jakarta.ws.rs.GET;\n"
            + "public class Usage extends Base {\n"
            + "  @Path(\"/x\") @GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertTrue(routes(facts, "demo.Usage#h").isEmpty(),
        "the shadow-skipped occurrence's row stays dropped — never the"
            + " empty-path placeholder (the two empty-list producers"
            + " discriminated by the block sentinel)");
  }

  /**
   * Cell 6q-m (RED, the fresh-eyes round-1 terminator fold — JLS
   * 3.3.2): a LITERAL-TERMINATING escape ({@code \u0022}) inside a
   * NOT-WILDCARD-BOUND qualified annotation value — javac
   * translates the escape before lexing, the literal breaks
   * ("unclosed string literal"), the CU is error-typed; the
   * block-level sentinel masks literal interiors so the escape was
   * invisible, the in-literal second view is scoped to
   * wildcard-bound rows only, and the canonical fallback minted a
   * PROVEN over the rejected source (the fail-OPEN direction,
   * unreceipted — the R15-1/R17-1 receipts cover only
   * over-declines). The terminator fold declines the row.
   */
  @Test
  void literalTerminatingEscapeInUnrelatedLiteralDeclines()
      throws IOException {
    Path root = root("terminator-escape-unrelated-literal");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @jakarta.ws.rs.Path(\"/a\\u0022b\") @jakarta.ws.rs.GET"
        + " public String h(String r) { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    declinedRowKeepsMarker(facts);
    // The round-26 fold (thread 5043574364): the marker alone cannot
    // prove the declined METHOD VALUE stayed out — a placeholder
    // retaining the rejected /a\u0022b value beside the class /api
    // would pass the helper — the exact path pin closes it.
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    // The round-21 B3 fold: the 5023740787 placeholder pin MIGRATES
    // here (6q-n un-declines) — the terminator-arm decline must ride
    // the unicode reason explicitly, and the consult's R3 gate
    // CONFIRMS it (the folded parse is the javac-error shape: the
    // literal breaks at the folded quote).
    assertTrue(routeDiagnostics(facts, CALLEE)
            .contains("unicode_escaped_annotation_head:Path"),
        "the terminator-arm decline rides the unicode reason to the"
            + " row — the 5023740787 pin's surviving anchor");
    escapedTrustDeclinesAtSeam(root, false);
  }

  /**
   * Cell 6q-s (RED, the round-21 B3 DESIGNED PIN — the preflight's
   * verified placeholder-path shape, thread 5028898969): the escape
   * line AFTER the method's annotations — {@code @GET @Path("/x")}
   * then a line comment whose {@code \u000a} folds to a newline.
   * Javac ends the comment at the translated newline, so the folded
   * parse goes LIVE on {@code @WrapPath(} and swallows the method
   * header — a STRUCTURAL disagreement the raw view cannot see (the
   * comment stays a comment, the method parses normally). The
   * consult declines; the row keeps the empty-path placeholder with
   * the unicode marker (the 5023740787 discipline's new anchor
   * beside 6q-m).
   */
  @Test
  void foldedNewlineCommentAfterMethodAnnotationsDeclinesWithMarker()
      throws IOException {
    Path root = root("comment-newline-after-annotations");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.Path;\n"
        + "import jakarta.ws.rs.GET;\n"
        + "@Path(\"/api\") public class Usage {\n"
        + "  @GET\n"
        + "  @Path(\"/x\")\n"
        + "  // \\u000a @WrapPath(\n"
        + "  public String h(String r) { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertFalse(routes(facts, CALLEE).isEmpty(),
        "the declined method row EXISTS — the empty-path placeholder"
            + " carries the abstention, never a silent disappearance");
    assertTrue(routeDiagnostics(facts, CALLEE)
            .contains("unicode_escaped_annotation_head:Path"),
        "the structural disagreement rides the unicode reason to the"
            + " row — the designed pin's placeholder path");
    escapedTrustDeclinesAtSeam(root);
  }

  /**
   * Cell 6q-j (REWRITTEN by the round-21 B3 fold, thread 5028898969):
   * a VISIBLE wrapper (nested) BESIDE a comment escape, under an
   * EXPLICIT import. The consult's raw-vs-folded comparison shows
   * NO annotation disagreement (the wrapper is raw-visible, the ©
   * folds inside a comment — grammar-neutral), so the class row
   * UN-DECLINES and the evidence carries NO unicode reason — the
   * R15-1 receipt is retired for the shape. The un-declined row now
   * behaves EXACTLY like its non-escaped twin (cell 6o's fixture):
   * the class value channel carries BOTH the canonical /api and the
   * wrapper's nested /leak — the canonical-channel VALUE-nested
   * leak, the RESIDUAL_PINNED boundary (AnnotationSurfaceRegistry's
   * adapter 2, ledger entry 10: occurrences carry no positions; the
   * exclusion is the raw-slicing redesign's charter, NOT the escape
   * predicate's). B3's goal is translation-state-independence: the
   * escape no longer changes the verdict; the leak predates it.
   */
  @Test
  void explicitRowWithWrapperAndCommentEscapeMintsClassPath()
      throws IOException {
    Path root = root("explicit-wrapper-comment-escape");
    write(root, "demo/WrapPath.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "public @interface WrapPath {\n"
            + "  Path value();\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "@WrapPath(@Path(\"/leak\"))\n"
            + "// \\u00a9 Lightpath\n"
            + "@Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    // The non-escaped twin's observable (cell 6o's shape): the
    // canonical class value carries /api AND the residual /leak.
    assertRoutePaths(facts, CALLEE, List.of("/api/items", "/leak/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "no unicode marker — the grammar-neutral comment escape"
            + " un-declines, matching the non-escaped twin; facts: "
            + routes(facts, CALLEE));
    escapedTrustUnDeclinesAtSeam(root, false);
  }

  /**
   * Cell 6q-h (probe, the fresh-eyes F3 wrapper shape on the
   * explicit lane): a COMMENT-ACTIVATED wrapper on an
   * explicitly-imported row — the R17-1 defect class is
   * import-mode-independent (javac ends the comment at the
   * translated newline regardless of how Path is imported), so
   * the /leak wrapper argument must never mint here either.
   */
  @Test
  void commentActivatedWrapperOnExplicitRowNeverMints()
      throws IOException {
    Path root = root("comment-wrapper-explicit-row");
    write(root, "demo/WrapPath.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "public @interface WrapPath {\n"
            + "  Path value();\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "// \\u000a @WrapPath(\n"
            + "@Path(\"/leak\"))\n"
            + "@Path(\"/api\") public class Usage {\n"
            + "  @jakarta.ws.rs.GET public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    System.out.println("PROBE-EXPLICIT routes=" + routes(facts, CALLEE));
    assertTrue(routes(facts, CALLEE).isEmpty()
            || routes(facts, CALLEE).stream()
                .noneMatch(route -> route.selectionCriteria()
                    .pathTemplate().contains("leak")),
        "the comment-activated wrapper argument never mints a"
            + " route on the explicit lane — javac reads the"
            + " wrapper, the /leak value is its argument");
  }

  /**
   * Cell 6q-i (pin, the fresh-eyes class-row cell): the in-literal
   * escape in the CLASS-HEADER value of a wildcard-bound row — the
   * ROUTE_CLASS_VALUE consult receives the same second view; the
   * class value declines and the Quarkus class gate suppresses
   * the whole callee, never a route at the raw spelling.
   */
  @Test
  void inLiteralEscapeInClassValueSuppressesRoute() throws IOException {
    Path root = root("escaped-class-value");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\\u0040\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET"
        + " public String h(String r) { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertTrue(routes(facts, CALLEE).isEmpty(),
        "the class value's in-literal escape declines the class"
            + " path — the Quarkus class gate suppresses the whole"
            + " callee (the class path is REQUIRED for the lane),"
            + " never a route at the raw spelling");
    escapedTrustDeclinesAtSeam(root, true);
  }

  /**
   * Cell 6r (RED, the round-15 thread 5009969255): the ESCAPED
   * PARENTHESIS — `\u0028` before the nested annotation; JLS 3.2
   * translates the escape before tokenization, javac reads the
   * wrapper's argument list, but the text layer sees no `(`. The
   * round-13 sentinel matched only \u0040; the round-15 widening
   * declines the row on ANY Unicode escape in the masked view.
   */
  @Test
  void escapedParenthesisWrapperDeclines() throws IOException {
    Path root = root("escaped-paren-wrapper");
    write(root, "demo/WrapPath.java",
        "package demo;\n"
        + "import jakarta.ws.rs.Path;\n"
        + "public @interface WrapPath {\n"
        + "  Path value();\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@WrapPath\\u0028@Path(\"/leak\"))\n"
        + "public class Usage {\n"
        + "  @jakarta.ws.rs.GET public String h(String r) { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertTrue(routes(facts, CALLEE).isEmpty(),
        "the escaped parenthesis never mints a route — any Unicode"
            + " escape in the masked view declines the row");
    escapedTrustDeclinesAtSeam(root);
  }

  /**
   * Cell 6s (RED, the round-15 \u0020 spelling): the escaped
   * WHITESPACE before the parenthesis — same class, same decline.
   */
  @Test
  void escapedSpaceWrapperDeclines() throws IOException {
    Path root = root("escaped-space-wrapper");
    write(root, "demo/WrapPath.java",
        "package demo;\n"
        + "import jakarta.ws.rs.Path;\n"
        + "public @interface WrapPath {\n"
        + "  Path value();\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@WrapPath\\u0020(@Path(\"/leak\"))\n"
        + "public class Usage {\n"
        + "  @jakarta.ws.rs.GET public String h(String r) { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertTrue(routes(facts, CALLEE).isEmpty(),
        "the escaped space never mints a route — the widened"
            + " sentinel declines the row");
    escapedTrustDeclinesAtSeam(root);
  }

  /**
   * Cell 6t (RED, the round-15 \u0057 spelling): the escaped NAME
   * CHARACTER in the wrapper head — same class, same decline.
   */
  @Test
  void escapedNameCharWrapperDeclines() throws IOException {
    Path root = root("escaped-name-wrapper");
    write(root, "demo/WrapPath.java",
        "package demo;\n"
        + "import jakarta.ws.rs.Path;\n"
        + "public @interface WrapPath {\n"
        + "  Path value();\n"
        + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@\\u0057rapPath(@Path(\"/leak\"))\n"
        + "public class Usage {\n"
        + "  @jakarta.ws.rs.GET public String h(String r) { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertTrue(routes(facts, CALLEE).isEmpty(),
        "the escaped name character never mints a route — the"
            + " widened sentinel declines the row");
    escapedTrustDeclinesAtSeam(root);
  }

  /**
   * Cell 6u (RED, thread 5011238084): a Unicode escape INSIDE a
   * line comment that javac translates to a NEWLINE — JLS 3.3
   * translates {@code \\u000a} before comment recognition, so the
   * comment ENDS at the escape and the following {@code @WrapPath(}
   * becomes active syntax with {@code @Path("/leak")} as its
   * argument. Both guards search the comment-STRIPPED view, so
   * today neither fires and {@code /leak} is trusted as a
   * class-level Path value. The comment-aware sentinel view
   * (PLAN-321 §33.10 A1) sees the escape in the comment interior
   * and declines the row.
   */
  @Test
  void unicodeEscapeInCommentActivatingWrapperDeclines()
      throws IOException {
    Path root = root("escaped-comment-newline");
    write(root, "demo/WrapPath.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "public @interface WrapPath {\n"
            + "  Path value();\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "// \\u000a @WrapPath(\n"
            + "@Path(\"/leak\"))\n"
            + "public class Usage {\n"
            + "  @jakarta.ws.rs.GET public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertTrue(routes(facts, CALLEE).isEmpty(),
        "an escape that javac translates to a newline ENDS the"
            + " comment — the wrapper it activates is real syntax,"
            + " the row declines, never a /leak class route");
    escapedTrustDeclinesAtSeam(root);
  }

  /**
   * Cell 6u-b (probe, the bot's EXACT F1 fixture on the wildcard
   * lane — the clean class @Path("/api") beside the
   * comment-activated wrapper): the /leak wrapper argument must
   * never mint; the clean /api class value carries the row.
   */
  @Test
  void commentActivatedWrapperBesideCleanClassPathNeverMintsLeak()
      throws IOException {
    Path root = root("comment-wrapper-clean-class-path");
    write(root, "demo/WrapPath.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "public @interface WrapPath {\n"
            + "  Path value();\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")\n"
            + "// \\u000a @WrapPath(\n"
            + "@Path(\"/leak\"))\n"
            + "public class Usage {\n"
            + "  @jakarta.ws.rs.GET public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertTrue(routes(facts, CALLEE).isEmpty()
            || routes(facts, CALLEE).stream()
                .noneMatch(route -> route.selectionCriteria()
                    .pathTemplate().contains("leak")),
        "the comment-activated wrapper's /leak argument never"
            + " mints a route — javac reads the wrapper, /leak is"
            + " its argument, never the class path");
  }

  /**
   * Cell 6v (pin, the A1 comment-quote probe): a QUOTE inside a
   * line comment before a REAL out-of-literal escaped wrapper head.
   * The current strip-then-mask pipeline handles this; the
   * comment-aware masker must keep handling it — a comment-blind
   * literal mask would enter string mode at the comment's quote and
   * blank the real escape (the false-exempt fabrication direction
   * the round-1 plan review proved against the withdrawn pre-strip
   * design). Green before and after the masker change.
   */
  @Test
  void commentQuoteBeforeEscapedWrapperStillDeclines()
      throws IOException {
    Path root = root("comment-quote-escape");
    write(root, "demo/WrapPath.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "public @interface WrapPath {\n"
            + "  Path value();\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "// broken quote \"\n"
            + "\\u0040WrapPath(@Path(\"/leak\"))\n"
            + "public class Usage {\n"
            + "  @jakarta.ws.rs.GET public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertTrue(routes(facts, CALLEE).isEmpty(),
        "a quote inside a comment never masks the real"
            + " out-of-literal escape — the row still declines");
    escapedTrustDeclinesAtSeam(root);
  }

  /**
   * Cell 6w (pin, the A1 comment-apostrophe probe): an APOSTROPHE
   * inside a line comment (`// don't`) before a real escaped
   * wrapper head — the char-literal corruption shape. Green before
   * and after the masker change.
   */
  @Test
  void commentApostropheBeforeEscapedWrapperStillDeclines()
      throws IOException {
    Path root = root("comment-apostrophe-escape");
    write(root, "demo/WrapPath.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "public @interface WrapPath {\n"
            + "  Path value();\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "// don't do this\n"
            + "\\u0040WrapPath(@Path(\"/leak\"))\n"
            + "public class Usage {\n"
            + "  @jakarta.ws.rs.GET public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertTrue(routes(facts, CALLEE).isEmpty(),
        "an apostrophe inside a comment never masks the real"
            + " out-of-literal escape — the row still declines");
    escapedTrustDeclinesAtSeam(root);
  }

  /**
   * Cell 6x (pin, the A1 text-block-precedence probe): a {@code
   * "engine"} inside a line comment before a REAL string literal in
   * the wrapper argument — the {@code """}-before-{@code "} and
   * in-literal escape-flag precedences (the round-2 minor folds)
   * must survive the masker change. Green before and after.
   */
  @Test
  void textBlockSequenceInCommentBeforeRealLiteralStillDeclines()
      throws IOException {
    Path root = root("comment-textblock-escape");
    write(root, "demo/WrapPath.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "public @interface WrapPath {\n"
            + "  Path value();\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "// triple quote \"\"\" here\n"
            + "\\u0040WrapPath(@Path(\"/leak\"))\n"
            + "public class Usage {\n"
            + "  @jakarta.ws.rs.GET public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertTrue(routes(facts, CALLEE).isEmpty(),
        "a triple-quote sequence inside a comment never corrupts"
            + " the real literal masking — the row still declines");
    escapedTrustDeclinesAtSeam(root);
  }

  /**
   * Cell 6y (pin, the A1 multi-u form): {@code \\uu0040} — JLS 3.3
   * allows the multiple-u form; the R15-1 {@code \\u++} pattern
   * already matches it. Green before and after.
   */
  @Test
  void multiUEscapeFormStillDeclines() throws IOException {
    Path root = root("multi-u-escape");
    write(root, "demo/WrapPath.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "public @interface WrapPath {\n"
            + "  Path value();\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "\\uu0040WrapPath(@Path(\"/leak\"))\n"
            + "public class Usage {\n"
            + "  @jakarta.ws.rs.GET public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertTrue(routes(facts, CALLEE).isEmpty(),
        "the multiple-u escape form still declines the row (JLS"
            + " 3.3 — the u++ pattern)");
    escapedTrustDeclinesAtSeam(root);
  }

  /**
   * Cell 6z (pin, the R15-1 grammar-neutral over-decline receipt,
   * prose corrected per the fresh-eyes T1 javac probe): a
   * DOUBLE-backslash {@code \\\\u0040} outside a literal is
   * javac-ILLEGAL ("illegal character: '\\'") — the CU is
   * error-typed, and the decline is fail-closed over it. The
   * receipt's class is the backslash-u lookalike over-decline
   * (the R15-1 family): the sentinel cannot cheaply separate a
   * translated escape from lookalike text, so the whole row
   * declines; this cell pins the decline, never a wrapper trusted
   * over the shape. Green before and after.
   */
  @Test
  void doubleBackslashNonEscapeOverDeclinesReceipted()
      throws IOException {
    Path root = root("double-backslash-non-escape");
    write(root, "demo/WrapPath.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "public @interface WrapPath {\n"
            + "  Path value();\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "\\\\u0040WrapPath(@Path(\"/leak\"))\n"
            + "public class Usage {\n"
            + "  @jakarta.ws.rs.GET public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertTrue(routes(facts, CALLEE).isEmpty(),
        "the double-backslash non-escape over-declines by receipt"
            + " (R15-1's grammar-neutral class) — never trusted as"
            + " a wrapper");
    escapedTrustDeclinesAtSeam(root);
  }

  /**
   * Cell 6f (the round-5 control, the bot's keep clause): the
   * DIRECT wildcard-bound {@code @Path} with NO wrapper present —
   * the rung-8 PROVEN trust stands, the value extracts, no marker
   * (the predicate must stay silent when nothing wraps).
   */
  @Test
  void directWildcardPathExtractsUnderProven() throws IOException {
    Path root = root("direct-wildcard");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the direct wildcard-bound value keeps the PROVEN trust");
  }

  // ------------------------------------------------------------------
  // Cell 7 — the duplicate-import abstention: an illegal JLS 7.5.1
  // distinct duplicate (the all-canonical jakarta+javax parity pair)
  // never mints a definite verdict. The VALUE keeps the canonical
  // policy's canonicalSimple admission (canonicalImport is anyMatch —
  // upstream of the fold); the abstention discriminates on the MARKER
  // + reason.
  // ------------------------------------------------------------------

  @Test
  void duplicateSingleTypeImportsAbstainWithReason() throws IOException {
    Path root = root("duplicate-single-type");
    write(root, "demo/Usage.java",
        usage("import jakarta.ws.rs.Path;\nimport javax.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
    assertTrue(routeDiagnostics(facts, CALLEE).contains("duplicate_single_type_import:Path"),
        "the duplicate reason rides the fact-level slot");
  }

  // ------------------------------------------------------------------
  // Cell 8 — the import × namesake pairwise cell (AGENTS interaction
  // law). The MEMBER half is a GREEN regression pin (main already
  // declines it): the member shadows the single-type import (JLS
  // 6.4.1) and the arm must never mint PROVEN over a namesake site.
  // The TOP-LEVEL half is RED: the same-CU top-level namesake beside a
  // single-type import of the name is a compile error (JLS 7.5.1) —
  // the conflict reason rides the slot.
  // ------------------------------------------------------------------

  @Test
  void memberNamesakeShadowsTheSingleTypeImport() throws IOException {
    Path root = root("namesake-member");
    write(root, "demo/Usage.java",
        usageWithMemberNamesake("import jakarta.ws.rs.Path;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the member namesake shadows the import — SHADOWED, no marker, no fabrication");
    assertEquals("", routeDiagnostics(facts, CALLEE));
  }

  @Test
  void memberNamesakeWithMalformedStaticImportAbstains() throws IOException {
    Path root = root("namesake-member-poison");
    write(root, "demo/Usage.java",
        usageWithMemberNamesake("import static Path;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    // The poison wrapper reaches the namesake rung's SHADOWED exit:
    // never a definite verdict over an error-typed site.
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the namesake SHADOWED is degraded over the error-typed site");
    assertTrue(routeDiagnostics(facts, CALLEE).contains("malformed_static_import:Path"),
        "the malformed-static reason rides the fact-level slot");
  }

  @Test
  void topLevelNamesakeWithMalformedStaticImportAbstains() throws IOException {
    Path root = root("namesake-top-level-poison");
    write(root, "demo/Usage.java",
        usageWithTopLevelNamesake("import static Path;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the namesake SHADOWED is degraded over the error-typed site");
    assertTrue(routeDiagnostics(facts, CALLEE).contains("malformed_static_import:Path"));
  }

  @Test
  void memberNamesakeWithDuplicateImportsAbstainsWithReason() throws IOException {
    Path root = root("namesake-member-duplicate");
    write(root, "demo/Usage.java",
        usageWithMemberNamesake("import jakarta.ws.rs.Path;\nimport javax.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    // The member namesake vetoes the simple occurrence at the CANONICAL
    // policy too (the axis-5 mechanism) — the value declines; the
    // duplicate reason is collected BEFORE the namesake rung, so the
    // namesake site never hides it.
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE),
        "the duplicate reason is collected BEFORE the namesake rung — a"
            + " namesake site never hides the duplicate");
    assertTrue(routeDiagnostics(facts, CALLEE)
            .contains("duplicate_single_type_import:Path"),
        "the duplicate reason rides the fact-level slot");
  }

  @Test
  void topLevelNamesakeBesideSingleTypeImportAbstainsWithReason() throws IOException {
    Path root = root("namesake-top-level");
    write(root, "demo/Usage.java",
        usageWithTopLevelNamesake("import jakarta.ws.rs.Path;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    // The VALUE keeps the canonical policy's canonicalSimple admission
    // (upstream of the fold); the compile-error conflict discriminates
    // on the MARKER + reason.
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
    assertTrue(routeDiagnostics(facts, CALLEE)
            .contains("single_type_import_namesake_conflict:Path"),
        "the import-line conflict reason rides the fact-level slot");
  }

  @Test
  void ignoredSelfImportBesideTopLevelNamesakeShadowsUnmarked() throws IOException {
    Path root = root("namesake-self-import");
    write(root, "demo/Usage.java",
        usageWithTopLevelNamesake("import demo.Path;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    // JLS 7.5.1 (CodeRabbit round 3 on PR #329): the single-type
    // import naming the compilation unit's OWN top-level type is
    // IGNORED (redundant, not erroneous) — the namesake governs:
    // SHADOWED, no marker (main's observable, pinned).
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("", routeAbstentionCode(facts, CALLEE));
    assertEquals("", routeDiagnostics(facts, CALLEE));
    assertEquals(WildcardBindingResolution.Verdict.SHADOWED,
        seamVerdict(root),
        "the seam returns SHADOWED: the ignored import leaves the view");
  }

  @Test
  void selfImportBesideOtherImportKeepsOnlyTheConflictReason() throws IOException {
    Path root = root("namesake-self-import-plus-other");
    write(root, "other/Path.java",
        "package other;\npublic @interface Path { String value() default \"\"; }\n");
    write(root, "demo/Usage.java",
        usageWithTopLevelNamesake(
            "import demo.Path;\nimport other.Path;\nimport jakarta.ws.rs.*;\n"));
    SemanticCallFacts facts = quarkusRoutes(temp, root);
    // The fresh-eyes probe receipt: the self-import filter runs
    // upstream of the duplicate collection, so the ignored import never
    // enters the duplicate count — the genuinely-different import
    // keeps the conflict reason and the marker, and the duplicate
    // reason stays absent (both outcomes are UNPROVABLE; this pins
    // WHICH reasons ride the slot).
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertEquals("route_values_wildcard_ambiguous", routeAbstentionCode(facts, CALLEE));
    String reasons = routeDiagnostics(facts, CALLEE);
    assertTrue(reasons.contains("single_type_import_namesake_conflict:Path"),
        "the different-type import keeps the conflict: " + reasons);
    assertTrue(!reasons.contains("duplicate_single_type_import:Path"),
        "the ignored self-import never enters the duplicate count: " + reasons);
  }
}
