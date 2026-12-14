package com.projectlightpath.analysis.java;

import java.util.List;

/**
 * The machine-checkable entry-surface coverage declaration (#262, Track 2 —
 * the amendment's "the config doubles as the coverage declaration" rule).
 *
 * <p>Every entry-surface class the adapter models is either a REGISTRY ROW
 * (covered, ceiling declared — {@code AnnotationSurfaceRow}) or an explicit
 * entry here. The "incomplete scans must be visible" rule (AGENTS.md)
 * applied to SURFACE coverage, not just files: a surface absent from both
 * the rows and this ledger is a defect, and the consistency test
 * ({@code EntrySurfaceCoverageLedgerTest}) fails on a malformed or
 * duplicate entry — every one of the five fields must be present and
 * well-formed.
 *
 * <p>This is a STANDALONE declaration (the plan's LEDGER HOME ruling): the
 * registry references it; it is never absorbed. The Quarkus REST route
 * rows and the injection-marker rows carry their own coverage; the
 * surfaces below are the declared remainder.
 */
final class EntrySurfaceCoverageLedger {

  /** One declared entry-surface coverage fact: all five fields are load-bearing. */
  record OutOfCoverageEntry(
      String surface,
      String directionOfFailure,
      String residualStatus,
      String issueLink,
      String rationale) {

    OutOfCoverageEntry {
      // The consistency test enforces well-formedness; the compact
      // constructor keeps the invariant structurally close to the data.
      if (surface == null || surface.isBlank()
          || directionOfFailure == null || directionOfFailure.isBlank()
          || residualStatus == null || residualStatus.isBlank()
          || issueLink == null || issueLink.isBlank()
          || rationale == null || rationale.isBlank()) {
        throw new IllegalArgumentException(
            "every OutOfCoverageEntry field must be present: " + surface);
      }
    }
  }

  private EntrySurfaceCoverageLedger() {}

  /** The declared entries, one per entry-surface class the rows do not carry. */
  static List<OutOfCoverageEntry> entries() {
    return List.of(
        // 1. SPI super-type surfaces (registry-b schema deferred with this entry).
        new OutOfCoverageEntry(
            "spi-super-type-surfaces",
            "FALSE_SILENCE",
            "NOT_COVERED",
            "#262",
            "Annotation-less surfaces (extends HttpServlet, websockets, gRPC service"
                + " bases, MessageListener impls, RouterFunction beans, @ApplicationPath"
                + " route prefixes) are runtime entrypoints the adapter never declares."
                + " Registry-b (SPI super-type rows) is the chartered follow-up shape:"
                + " these become rows, never new scanners, if the pilot proves the"
                + " registry."),
        // 2. Registration call-site surfaces (registry-c schema deferred).
        new OutOfCoverageEntry(
            "registration-call-site-surfaces",
            "FALSE_SILENCE",
            "NOT_COVERED",
            "#262",
            "Registration call-sites (Quartz registrar, ServiceLoader, Router DSL) bind"
                + " members at runtime without annotations; not modeled. Registry-c"
                + " (registration call-site rows: receiver type + method pattern ->"
                + " bound member) is the chartered follow-up shape."),
        // 3. Route selection: inherited and nested handler methods (pinned).
        new OutOfCoverageEntry(
            "route-selection-inherited-and-nested-handlers",
            "FALSE_SILENCE",
            "NOT_COVERED_PINNED",
            "#262",
            "Route selection spans the top-level type's OWN methods only"
                + " (FrameworkRouteScanning:118-120): a base class's @GET/@RequestMapping"
                + " handlers ARE runtime routes of a mounted subclass, and nested-type"
                + " handlers are runtime routes in their own right — both missed today,"
                + " in both frameworks. Pinned by EntrySurfaceCoverageLedgerTest"
                + " (quarkusInheritedHandlerMissIsPinned, springInheritedHandlerMissIsPinned,"
                + " nestedResourceRouteMissIsPinned) so the miss fails loudly if ever"
                + " silently 'fixed'. Anonymous members are declined by design (FV11:"
                + " the binary owner Outer$1 is unnameable in the text seam)."),
        // 4. Spring route identity (covered by the legacy seam; rows are follow-up).
        new OutOfCoverageEntry(
            "spring-route-identity",
            "BOTH",
            "COVERED_LEGACY_SEAM",
            "#262",
            "Covered by canonicalSpringAnnotation (State:202-209 maps + the gates at"
                + " FrameworkRouteScanning:77/:152), not yet registry rows — the"
                + " amendment's migration discipline: families migrate opportunistically;"
                + " a follow-up migrates the Spring route arm to rows."),
        // 5. Annotation-mechanism entrypoints (FES registries; not yet rows).
        new OutOfCoverageEntry(
            "annotation-mechanism-entrypoints",
            "BOTH",
            "COVERED_LEGACY_SEAM",
            "#262",
            "Covered by the FES AnnotationMechanism registries (canonicalNames +"
                + " co-annotations), not yet rows in the new schema. Inheritance:"
                + " @Observes has the per-signature inherited witness channel"
                + " (InheritedObserverScanning, #238/K144); ConsumeEvent/Scheduled pass"
                + " EMPTY witness maps (FES:199-200/:217) — a base-declared method is"
                + " scanned in the base's own file under the base's own gate; a"
                + " non-bean base with a bean subclass is NOT covered (code-read"
                + " probe; the empirical cell is deferred to the mechanism-lane"
                + " follow-up). The schema unification is a follow-up boundary."),
        // 6. Main methods.
        new OutOfCoverageEntry(
            "main-method-entrypoints",
            "FALSE_SILENCE",
            "COVERED_LEGACY_SEAM",
            "#262",
            "Covered by FrameworkMainMethodScanning; no identity exposure (no framework"
                + " annotation). Listed so the enumeration is complete."),
        // 7. Quartz jobs (inheritance-based identity; SPI-super-type row candidate).
        new OutOfCoverageEntry(
            "quartz-job-entrypoints",
            "FALSE_SILENCE",
            "COVERED_LEGACY_SEAM",
            "#262",
            "Covered by QuartzJobRegistrationScanning with INHERITANCE-based identity"
                + " (implements org.quartz.Job / extends QuartzJobBean, :19-21/:35-37)"
                + " and its own registrar-site model, minting framework_entrypoint facts"
                + " via BoundedFrameworkModelEntrypointFacts.quartzFacts (:230-285)."
                + " An SPI-super-type ROW candidate in the follow-up (the registry-b"
                + " shape is its natural home), never an annotation row."),
        // 8. Spring lifecycle callbacks.
        new OutOfCoverageEntry(
            "spring-lifecycle-callbacks",
            "FALSE_SILENCE",
            "COVERED_LEGACY_SEAM",
            "#262",
            "Covered: @Bean methods and CommandLineRunner.run mint lifecycle_callback"
                + " facts (BoundedFrameworkModelSpringFacts:317-349); the reachability"
                + " consumer queries both fact kinds (AttestationReverseChainQuery:30)."
                + " The @Bean identity check is canonical"
                + " (SourceMetadataScannerFrameworkLayer00:192-195)."),
        // 9. Shared canonical-family residuals.
        new OutOfCoverageEntry(
            "canonical-family-residuals",
            "BOTH",
            "RESIDUAL_DECLINE",
            "#262",
            "On-demand imports (import jakarta.ws.rs.*; + simple spelling declines —"
                + " importedTypes reads explicit imports only, family-wide),"
                + " whitespace-qualified spellings/imports (PLAN-250 §10.3: no occurrence"
                + " at all / invisible imports), same-package-canonical files (pathological),"
                + " cross-file inherited member namesake (FLPATH-5124 — the #246-B guard"
                + " reads same-FILE declarations; ADMIT-direction), and the Quarkus value"
                + " arms' internal textual parity scans staying simple-name post-GREEN"
                + " (benign: lookalike mirrors are excluded on both arms, so the disarmed"
                + " fallback governs)."),
        // 10. VALUE-nested extraction residual + the FES schema boundary.
        new OutOfCoverageEntry(
            "value-nested-extraction-residual",
            "FABRICATION",
            "RESIDUAL_PINNED",
            "#262",
            "A VALUE-nested @Path/@Consumes/@Produces under a canonical import still"
                + " contributes its argument to route value extraction after the registry"
                + " pilot (the arms need RAW arguments and AnnotationOccurrence carries no"
                + " positions — the masked-block raw-slicing redesign is follow-up work;"
                + " pinned by the generated leak-pin axis so the residual fails loudly if"
                + " ever silently closed). The FES AnnotationMechanism schema stays"
                + " un-unified with the new registry schema in the pilot (migration"
                + " discipline boundary)."));
  }
}
