package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * #262 Track 2 (COVER stage): the machine-checkable coverage
 * declaration and its pin-the-miss cells.
 *
 * <p>The ledger consistency test is the COVER-SAFE subset: every
 * {@link EntrySurfaceCoverageLedger.OutOfCoverageEntry} is
 * well-formed across ALL FIVE fields (a blank rationale fails), the
 * entry names are unique, and the pin-the-miss cells' boundary
 * comments cite their ledger entries. The full rows-vs-ledger
 * completeness check and the ceiling machine-check land at GREEN,
 * when the production registry exists.
 *
 * <p>The three pin-the-miss cells assert TODAY's declared misses
 * (ledger entry 3: route selection spans the top-level type's OWN
 * methods only, FrameworkRouteScanning:127) so the residual
 * fails loudly if ever silently "fixed" — the boundary comment + the
 * ledger citation move together with the behavior. These cells are
 * green BEFORE and AFTER the registry pilot by design.
 */
final class EntrySurfaceCoverageLedgerTest {

  @TempDir
  Path temp;

  // ------------------------------------------------------------------
  // The ledger consistency test (COVER-SAFE subset).
  // ------------------------------------------------------------------

  @Test
  void ledgerEntriesAreWellFormedAcrossAllFiveFields() {
    List<EntrySurfaceCoverageLedger.OutOfCoverageEntry> entries =
        EntrySurfaceCoverageLedger.entries();
    assertFalse(entries.isEmpty(), "the coverage ledger must enumerate the declared surfaces");
    Set<String> surfaces = entries.stream()
        .map(EntrySurfaceCoverageLedger.OutOfCoverageEntry::surface)
        .collect(Collectors.toSet());
    assertEquals(entries.size(), surfaces.size(), "ledger entry names must be unique");
    for (EntrySurfaceCoverageLedger.OutOfCoverageEntry entry : entries) {
      // All five fields (the compact constructor already rejects blanks;
      // the test restates the contract so a constructor regression
      // cannot silently weaken the declaration).
      assertFalse(entry.surface().isBlank());
      assertFalse(entry.directionOfFailure().isBlank());
      assertFalse(entry.residualStatus().isBlank());
      assertFalse(entry.issueLink().isBlank());
      assertFalse(entry.rationale().isBlank());
      // The residual statuses the declaration defines (COVERED_ROWS:
      // the #267 registry-c flip — surfaces carried by registration
      // call-site ROWS, with the remaining residuals enumerated in the
      // entry rationale).
      assertTrue(
          List.of("NOT_COVERED", "NOT_COVERED_PINNED", "COVERED_LEGACY_SEAM",
              "COVERED_ROWS", "RESIDUAL_DECLINE", "RESIDUAL_PINNED")
              .contains(entry.residualStatus()),
          "unknown residual status on " + entry.surface() + ": " + entry.residualStatus());
      // The failure directions the declaration defines.
      assertTrue(
          List.of("FABRICATION", "FALSE_SILENCE", "BOTH").contains(entry.directionOfFailure()),
          "unknown direction on " + entry.surface() + ": " + entry.directionOfFailure());
    }
    // The pinned miss (ledger entry 3) must name its pin cells — the
    // cross-check that the boundary comments, the ledger, and the
    // cells move together.
    assertTrue(entries.stream()
        .anyMatch(entry -> entry.surface().equals("route-selection-inherited-and-nested-handlers")
            && entry.residualStatus().equals("NOT_COVERED_PINNED")
            && entry.rationale().contains("EntrySurfaceCoverageLedgerTest")),
        "the pinned route-selection miss must cite its pin cells");
  }

  /**
   * CodeRabbit round 2 (PR #263): the registry rows also get their
   * INDEPENDENT inventory — count and uniqueness cannot pin WHICH rows
   * exist; a renamed or replaced row would pass silently. This list is
   * the reviewed row-identity inventory (#268 folded the sixteen
   * condition/profile rows in); the registry must match it exactly.
   */
  @Test
  void registryRowsMatchTheIndependentRowInventory() {
    Set<String> expected = Set.of(
        "ROUTE_CLASS_GATE/Path",
        "ROUTE_CLASS_VALUE/Path",
        "ROUTE_METHOD_VALUE/Path",
        "ROUTE_VERB/GET",
        "ROUTE_VERB/POST",
        "ROUTE_VERB/PUT",
        "ROUTE_VERB/PATCH",
        "ROUTE_VERB/DELETE",
        "ROUTE_VERB/HEAD",
        "ROUTE_VERB/OPTIONS",
        "ROUTE_MEDIA_CLASS/Consumes",
        "ROUTE_MEDIA_METHOD/Consumes",
        "ROUTE_MEDIA_CLASS/Produces",
        "ROUTE_MEDIA_METHOD/Produces",
        "INJECTION_MARKER/Inject",
        "INJECTION_MARKER/Autowired",
        "INJECTION_MARKER/Resource",
        "PROFILE_CLASS/Profile",
        "PROFILE_METHOD/Profile",
        "CONDITION_CLASS/Conditional",
        "CONDITION_METHOD/Conditional",
        "CONDITION_CLASS/ConditionalOnBean",
        "CONDITION_METHOD/ConditionalOnBean",
        "CONDITION_CLASS/ConditionalOnMissingBean",
        "CONDITION_METHOD/ConditionalOnMissingBean",
        "CONDITION_CLASS/ConditionalOnClass",
        "CONDITION_METHOD/ConditionalOnClass",
        "CONDITION_CLASS/ConditionalOnMissingClass",
        "CONDITION_METHOD/ConditionalOnMissingClass",
        "CONDITION_CLASS/ConditionalOnProperty",
        "CONDITION_METHOD/ConditionalOnProperty",
        "CONDITION_CLASS/ConditionalOnExpression",
        "CONDITION_METHOD/ConditionalOnExpression");
    Set<String> actual = AnnotationSurfaceRegistry.rows().stream()
        .map(row -> row.kind() + "/" + row.simpleName())
        .collect(Collectors.toSet());
    assertEquals(expected, actual,
        "the registry must match the independent row-identity inventory exactly"
            + " (missing: " + expected.stream().filter(name -> !actual.contains(name)).toList()
            + "; extra: " + actual.stream().filter(name -> !expected.contains(name)).toList()
            + ")");
  }

  // ------------------------------------------------------------------
  // The GREEN-stage registry checks (the full rows-vs-ledger form):
  // row well-formedness and the ceiling machine-check.
  // ------------------------------------------------------------------

  @Test
  void registryRowsAreWellFormedAndUnique() {
    List<AnnotationSurfaceRegistry.AnnotationSurfaceRow> rows =
        AnnotationSurfaceRegistry.rows();
    assertEquals(33, rows.size(),
        "the #262 pilot's seventeen rows + the #268 lane's sixteen"
            + " (one per consumed site form)");
    Set<String> identities = rows.stream()
        .map(row -> row.kind() + "/" + row.simpleName())
        .collect(Collectors.toSet());
    assertEquals(rows.size(), identities.size(), "row identity (kind, simpleName) must be unique");
    for (AnnotationSurfaceRegistry.AnnotationSurfaceRow row : rows) {
      assertFalse(row.canonicalFqns().isEmpty(), "canonical set required: " + row);
      assertFalse(row.rationale().isBlank(), "per-row rationale required: " + row);
      // CodeRabbit finding (PR #263): the ceilings are PER-KIND — route
      // facts cap at POSSIBLE (BFMRF:53-55); injection facts legitimately
      // reach DEFINITE through exact binding/candidate selection
      // (BoundedFrameworkModel certainty:516-518). #268: the
      // condition/profile rows ride bean_candidate evidence of
      // injection facts — DEFINITE, the injection-kind precedent.
      assertEquals(
          row.kind() == AnnotationSurfaceRegistry.Kind.INJECTION_MARKER
              || row.kind() == AnnotationSurfaceRegistry.Kind.PROFILE_CLASS
              || row.kind() == AnnotationSurfaceRegistry.Kind.PROFILE_METHOD
              || row.kind() == AnnotationSurfaceRegistry.Kind.CONDITION_CLASS
              || row.kind() == AnnotationSurfaceRegistry.Kind.CONDITION_METHOD
              ? SemanticCallFacts.Certainty.DEFINITE
              : SemanticCallFacts.Certainty.POSSIBLE,
          row.ceiling(), "the per-kind ceiling: " + row);
      assertTrue(row.coAnnotations().isEmpty(),
          "coAnnotations are MIGRATION-SCHEMA-ONLY in the pilot (documented inert marker): "
              + row);
      // #268-CR §1.5 (CodeRabbit F1's machine check): every
      // condition/profile row's canonical set must equal the SPRING
      // map's entry — the independent oracle. The uniform-Boot-package
      // defect (Conditional) slipped through the row-derived fixtures
      // precisely because the oracle wasn't independent.
      if (row.kind() == AnnotationSurfaceRegistry.Kind.PROFILE_CLASS
          || row.kind() == AnnotationSurfaceRegistry.Kind.PROFILE_METHOD
          || row.kind() == AnnotationSurfaceRegistry.Kind.CONDITION_CLASS
          || row.kind() == AnnotationSurfaceRegistry.Kind.CONDITION_METHOD) {
        assertEquals(
            Set.copyOf(SourceMetadataScanner.canonicalSpringAnnotationTypes(row.simpleName())),
            Set.copyOf(row.canonicalFqns()),
            "the condition/profile rows must carry the Spring map's FQNs: " + row);
      }
    }
  }

  /**
   * CodeRabbit finding (PR #263): the INDEPENDENT required-surface
   * inventory — a missing ledger entry must fail even when the
   * remaining entries are unique and well formed. This list is the
   * reviewed inventory of the adapter's entry-surface families; the
   * ledger must cover it exactly (a new surface moves BOTH lists in
   * one change, or this cell fails).
   */
  @Test
  void ledgerCoversTheIndependentRequiredSurfaceInventory() {
    Set<String> required = Set.of(
        "spi-super-type-hybrid-surfaces",
        "registration-call-site-surfaces",
        "route-selection-inherited-and-nested-handlers",
        "spring-route-identity",
        "annotation-mechanism-entrypoints",
        "main-method-entrypoints",
        "quartz-job-entrypoints",
        "spring-lifecycle-callbacks",
        "canonical-family-residuals",
        "value-nested-extraction-residual",
        "injection-qualifier-enrichment-residual");
    Set<String> declared = EntrySurfaceCoverageLedger.entries().stream()
        .map(EntrySurfaceCoverageLedger.OutOfCoverageEntry::surface)
        .collect(Collectors.toSet());
    assertEquals(required, declared,
        "the ledger must cover the independent required-surface inventory exactly"
            + " (missing: " + required.stream().filter(name -> !declared.contains(name)).toList()
            + "; extra: " + declared.stream().filter(name -> !required.contains(name)).toList()
            + ")");
  }

  /**
   * The ceiling machine-check: every route/injection fact emitted from
   * a canonical fixture stays at or below its rows' ceiling — a
   * drifted ceiling makes the coverage declaration wrong while tests
   * stay green; this cell makes it fail loudly instead.
   */
  @Test
  void emittedFactsNeverExceedTheirRowsCeiling() throws IOException {
    Path sourceRoot = temp.resolve("ceiling-check/quarkus/src/main/java");
    write(sourceRoot, "demo/Usage.java", """
        package demo;
        import jakarta.inject.Inject;
        import jakarta.ws.rs.GET;
        import jakarta.ws.rs.Path;
        @Path("/x") public class Usage {
          @Inject public Usage(Helper helper) { }
          @GET public String h(String r) { return r; }
        }
        """);
    write(sourceRoot, "demo/Helper.java", "package demo;\npublic class Helper { }\n");
    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, sourceRoot);
    assertFalse(facts.frameworkFacts().isEmpty(), "the canonical fixture must emit facts");
    for (SemanticCallFacts.Fact fact : facts.frameworkFacts()) {
      assertTrue(
          fact.certainty() == SemanticCallFacts.Certainty.POSSIBLE
              || fact.certainty() == SemanticCallFacts.Certainty.UNRESOLVED,
          "fact exceeds its rows' ceilings on the no-binding-metadata fixture: " + fact);
    }
  }

  /**
   * The #267 registry-c flip (PLAN-267 §6): ledger entry 2
   * (registration-call-site-surfaces) flips from COVERED_LEGACY_SEAM
   * to COVERED_ROWS when the four rows land. RED stage: this cell is
   * RED on the unchanged tree (the entry still carries the legacy
   * status) and goes green at the GREEN flip — the status assertion
   * moves with the behavior (the COVERED_ROWS vocabulary extension
   * itself lands at GREEN, as an edit to the well-formedness cell
   * above, per the RED/GREEN partition).
   */
  @Test
  void registrationCallSiteSurfacesFlipToCoveredRows() {
    assertTrue(EntrySurfaceCoverageLedger.entries().stream()
        .anyMatch(entry -> entry.surface().equals("registration-call-site-surfaces")
            && entry.residualStatus().equals("COVERED_ROWS")),
        "ledger entry 2 must carry the COVERED_ROWS status (the #267 registry-c flip)");
  }

  /**
   * The #267 registry-c INDEPENDENT row inventory (the pilot's
   * registryRowsMatchTheIndependentRowInventory shape): count and
   * uniqueness cannot pin WHICH four rows exist; this reviewed
   * inventory can. The registry must match it exactly.
   */
  @Test
  void registrationCallSiteRowsMatchTheIndependentRowInventory() {
    Set<String> expected = Set.of(
        "TEXTUAL_RECEIVER/org.quartz.JobBuilder/newJob",
        "JAVAC_BOUND/java.util.ServiceLoader/load",
        "JAVAC_BOUND/org.springframework.web.servlet.function.RouterFunctions/route",
        "JAVAC_BOUND/org.springframework.web.reactive.function.server.RouterFunctions/route");
    Set<String> actual = RegistrationCallSiteRegistry.rows().stream()
        .map(row -> row.mechanism() + "/" + row.receiverFqn() + "/" + row.method())
        .collect(Collectors.toSet());
    assertEquals(expected, actual,
        "the registry-c rows must match the independent row-identity inventory exactly"
            + " (missing: " + expected.stream().filter(name -> !actual.contains(name)).toList()
            + "; extra: " + actual.stream().filter(name -> !expected.contains(name)).toList()
            + ")");
  }

  /**
   * The #267 per-channel ceiling machine-check (PLAN-267 §6): every
   * FRAMEWORK_ENTRYPOINT-channel row declares the metadata-gated
   * POSSIBLE ceiling (the #160 entrypoint ladder — quartzFacts:238-240
   * precedent); the PROVIDER_LANE row keeps the DEFINITE ceiling the
   * javac-bound uniqueness gate legitimately reaches
   * (ServiceLoaderDescriptorScanner:157) — NEVER downgraded (attestation
   * chains require DEFINITE roots).
   */
  @Test
  void registrationCallSiteRowsDeclareTheirPerChannelCeilings() {
    for (RegistrationCallSiteRegistry.RegistrationCallSiteRow row
        : RegistrationCallSiteRegistry.rows()) {
      assertEquals(
          row.channel() == RegistrationCallSiteRegistry.Channel.PROVIDER_LANE
              ? SemanticCallFacts.Certainty.DEFINITE
              : SemanticCallFacts.Certainty.POSSIBLE,
          row.ceiling(),
          "the per-channel ceiling: " + row);
    }
  }

  // ------------------------------------------------------------------
  // K262m1 — Quarkus inherited-handler miss (pinned, issue #262).
  // ------------------------------------------------------------------

  /**
   * #262 ledger entry 3 (NOT_COVERED_PINNED): a base class's own
   * routes ARE emitted, but a {@code @Path("/sub")} subclass mounts
   * NO routes for handlers it inherits from {@code Base} — at runtime
   * (Quarkus REST), the subclass's resource registration serves the
   * inherited handler at the subclass's path. The adapter's route
   * selection spans the top-level type's OWN methods only
   * (FrameworkRouteScanning:127), so that surface is MISSED
   * today. This cell pins the miss: it fails if the miss is ever
   * silently "fixed" (then the ledger entry and the coverage doc
   * move with it).
   */
  @Test
  void quarkusInheritedHandlerMissIsPinned() throws IOException {
    Path sourceRoot = temp.resolve("k262m1/quarkus/src/main/java");
    write(sourceRoot, "demo/Base.java", """
        package demo;
        import jakarta.ws.rs.GET;
        import jakarta.ws.rs.Path;
        @Path("/base") public class Base {
          @GET public String baseHandler(String request) { return request; }
        }
        """);
    write(sourceRoot, "demo/Sub.java", """
        package demo;
        import jakarta.ws.rs.Path;
        @Path("/sub") public class Sub extends Base { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, sourceRoot);
    // Positive half — the pin is a real split, not vacuous: Base's own
    // route exists.
    assertTrue(routesWithCallee(facts, "demo.Base#baseHandler").size() == 1,
        "Base's own route must be emitted");
    // Negative half — the declared miss: no route for the handler as
    // mounted through Sub.
    assertTrue(routesWithCallee(facts, "demo.Sub#baseHandler").isEmpty(),
        "the inherited-handler mount is a DECLARED MISS (ledger entry 3):"
            + " route selection spans the top-level type's own methods only");
  }

  // ------------------------------------------------------------------
  // K262m2 — Spring inherited-handler miss (pinned, issue #262).
  // ------------------------------------------------------------------

  /**
   * #262 ledger entry 3 (NOT_COVERED_PINNED), Spring side: {@code Base}
   * is itself a {@code @RestController} with its own handler (so the
   * split is not vacuous), and the {@code @RestController
   * @RequestMapping("/sub")} subclass mounts NO routes for the
   * inherited handler — a real Spring MVC surface missed today.
   */
  @Test
  void springInheritedHandlerMissIsPinned() throws IOException {
    Path sourceRoot = temp.resolve("k262m2/spring/src/main/java");
    write(sourceRoot, "demo/Base.java", """
        package demo;
        import org.springframework.web.bind.annotation.GetMapping;
        import org.springframework.web.bind.annotation.RestController;
        @RestController public class Base {
          @GetMapping("/base") public String baseHandler(String request) { return request; }
        }
        """);
    write(sourceRoot, "demo/Sub.java", """
        package demo;
        import org.springframework.web.bind.annotation.RequestMapping;
        import org.springframework.web.bind.annotation.RestController;
        @RestController @RequestMapping("/sub") public class Sub extends Base { }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.SPRING_BOOT, sourceRoot);
    assertTrue(routesWithCallee(facts, "demo.Base#baseHandler").size() == 1,
        "Base's own route must be emitted (the pin's positive half)");
    assertTrue(routesWithCallee(facts, "demo.Sub#baseHandler").isEmpty(),
        "the inherited-handler mount is a DECLARED MISS (ledger entry 3)");
  }

  // ------------------------------------------------------------------
  // K262m3 — nested-resource route miss (pinned, issue #262).
  // ------------------------------------------------------------------

  /**
   * #262 ledger entry 3 (NOT_COVERED_PINNED), nested half: a
   * {@code static} nested resource class with its own
   * {@code @Path}/{@code @GET} produces NO routes — the same
   * own-methods filter (FrameworkRouteScanning:127) excludes
   * nested types. Cross-references the existing inline pin at
   * JavaAnalysisAdapterTest:2828 (same absence, without the boundary
   * comment); this cell adds the declared-coverage citation.
   */
  @Test
  void nestedResourceRouteMissIsPinned() throws IOException {
    Path sourceRoot = temp.resolve("k262m3/quarkus/src/main/java");
    write(sourceRoot, "demo/Outer.java", """
        package demo;
        import jakarta.ws.rs.GET;
        import jakarta.ws.rs.Path;
        public class Outer {
          @Path("/nested") public static class NestedResource {
            @GET public String nestedHandler(String request) { return request; }
          }
        }
        """);

    SemanticCallFacts facts = analyze(AnalysisContext.Framework.QUARKUS, sourceRoot);
    assertTrue(routesWithCallee(facts, "demo.Outer$NestedResource#nestedHandler").isEmpty(),
        "the nested-resource route is a DECLARED MISS (ledger entry 3; also pinned"
            + " inline at JavaAnalysisAdapterTest:2828)");
  }

  // ------------------------------------------------------------------
  // Private fixture builders (the plan's zero-edit ruling: the
  // existing machinery is private to its test classes).
  // ------------------------------------------------------------------

  private static List<SemanticCallFacts.Fact> routesWithCallee(
      SemanticCallFacts facts, String callee) {
    return facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("framework_entrypoint"))
        .filter(item -> item.callee().equals(callee))
        .toList();
  }

  private SemanticCallFacts analyze(AnalysisContext.Framework framework, Path sourceRoot) {
    AnalysisContext context = AnalysisContext.builder()
        .id(framework == AnalysisContext.Framework.QUARKUS ? "k262-quarkus" : "k262-spring")
        .framework(framework)
        .frameworkVersion(framework == AnalysisContext.Framework.QUARKUS ? "3.40.1" : "2.7.18")
        .fixtureId("k262-coverage-pin")
        .javaRelease(framework == AnalysisContext.Framework.QUARKUS ? 21 : 17)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            framework == AnalysisContext.Framework.QUARKUS
                ? "quarkus-rest-annotations" : "spring-web-annotations",
            "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED,
            "src/main/java"))
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
    return new JavaAnalysisAdapter().analyze(context, AnalysisGraph.empty());
  }

  /** Writes one temporary Java fixture source file. */
  private static void write(Path root, String relative, String source) throws IOException {
    Path path = root.resolve(relative);
    Files.createDirectories(path.getParent());
    Files.writeString(path, source);
  }
}
