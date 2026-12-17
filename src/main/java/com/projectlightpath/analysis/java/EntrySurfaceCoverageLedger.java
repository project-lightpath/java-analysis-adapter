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
 * rows, the injection-marker rows, and the #268 condition/profile rows
 * carry their own coverage; the surfaces below are the declared
 * remainder.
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
        // 1. SPI super-type hybrid surfaces (registry-b landed the rows;
        // the ill-fitting remainders stay declared — #266 GREEN flip).
        new OutOfCoverageEntry(
            "spi-super-type-hybrid-surfaces",
            "FALSE_SILENCE",
            "NOT_COVERED",
            "#266",
            "The registry-b rows cover servlets (extends HttpServlet),"
                + " websocket Endpoint/WebSocketHandler, and JMS"
                + " MessageListener (#266). The ill-fitting remainders stay"
                + " declared here: gRPC service bases — application-specific"
                + " generated FQNs (no fixed-FQN identity possible) and the"
                + " base's only stable member bindService() is final, so an"
                + " own-method selector can never mint; the honest evidence"
                + " shape is the bindService() CALL SITE (#267's registry-c"
                + " seam). RouterFunction beans — DSL-referenced handlers,"
                + " call-site evidence, #267. @ApplicationPath — the"
                + " annotation half is identity-bearing (a future"
                + " AnnotationSurfaceRow candidate:"
                + " jakarta.ws.rs.ApplicationPath +"
                + " javax.ws.rs.ApplicationPath; the subclass requirement —"
                + " extends jakarta.ws.rs.core.Application — is its own"
                + " separate clause of the same follow-up) and the prefix"
                + " VALUE needs an"
                + " annotation-value channel the row schema has no field"
                + " for. @ServerEndpoint — annotation identity, a future"
                + " AnnotationSurfaceRow. Spring-Kafka/AWSSQS"
                + " MessageListener, GenericServlet/Filter, and service()"
                + " overrides (the container's own dispatch) are bounded"
                + " out; the member-selector residuals (abstract bases,"
                + " inherited members, one-level clause reading) are the"
                + " FLPATH-5124-family documented misses."),
        // 2. Registration call-site surfaces (registry-c rows; #267).
        new OutOfCoverageEntry(
            "registration-call-site-surfaces",
            "BOTH",
            "COVERED_ROWS",
            "#267",
            "COVERED BY THE REGISTRY-C ROWS (#267): the Quartz registrar"
                + " (org.quartz.JobBuilder.newJob — RegistrationCallSite"
                + "TextualScanning, the retired QuartzRegistrarSiteScanning"
                + " seam's identity), the ServiceLoader discovery"
                + " (java.util.ServiceLoader.load — the row-driven javac"
                + " resolver; the provider-lane DEFINITE ladder preserved,"
                + " never downgraded), and the Router DSL handlers (the"
                + " servlet + reactive RouterFunctions.route rows,"
                + " javac-bound member correlation). The REMAINING"
                + " residuals are false-silence, each with its pinned cell"
                + " and follow-up: lambda/Builder-DSL handler bindings"
                + " (#275), classpath-origin handler members (#276), the"
                + " textual receiver's over-decline guards (#277), the"
                + " on-demand-import receiver decline (#264 boundary), and"
                + " arbitrary receiver x method bindings beyond the four"
                + " rows (Kafka Streams builder, RequestMappingHandlerMapping"
                + " registration, etc. — the rows are the coverage, this"
                + " entry is the enumeration). RouterFunction BEAN"
                + " implementations stay registry-b's SPI super-type rows"
                + " (#266 — the hybrid-fit call: DSL-referenced handlers"
                + " are #267's, bean implementations are #266's)."),
        // 3. Route selection: inherited and nested handler methods (pinned).
        new OutOfCoverageEntry(
            "route-selection-inherited-and-nested-handlers",
            "FALSE_SILENCE",
            "NOT_COVERED_PINNED",
            "#262",
            "Route selection spans the top-level type's OWN methods only"
                + " (FrameworkRouteScanning:127): a base class's @GET/@RequestMapping"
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
                + " FrameworkRouteScanning:84-85/:160), not yet registry rows — the"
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
        // 7. Quartz jobs (inheritance-based identity; registry-b rows, LEGACY consult).
        new OutOfCoverageEntry(
            "quartz-job-entrypoints",
            "FALSE_SILENCE",
            "COVERED_LEGACY_SEAM",
            "#266",
            "Covered by QuartzJobRegistrationScanning with INHERITANCE-based"
                + " identity now carried as the two SPI registry rows"
                + " (quartz-job: implements org.quartz.Job; quartz-job-bean:"
                + " extends QuartzJobBean) consulted in LEGACY guard mode"
                + " (SpiClauseResolution, #266 REFACTOR): arm-B keeps the"
                + " body-scoped shadow guard (the self-member over-decline,"
                + " pinned), arm-A keeps implementsNamedInterface verbatim"
                + " (the NO-guard ADMIT-direction gap, pinned) — both"
                + " behavior-identical to the pre-#266 forms, closing either"
                + " is a follow-up behavior change, owner's call. The"
                + " registrar-site model mints framework_entrypoint facts"
                + " via BoundedFrameworkModelEntrypointFacts.quartzFacts; the"
                + " registrar DISCOVERY seam (QuartzRegistrarSiteScanning)"
                + " is #267's, untouched."),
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
            "#264",
            "On-demand imports (RESOLVED by #264 for the opted-in lanes — the"
                + " FES mechanism gate + co-annotation, the Arc veto, the Spring"
                + " Data delegation wildcard arm, and the Quarkus route VALUE"
                + " arms): a wildcard-bound simple spelling is adjudicated by"
                + " WildcardBindingResolution over the FULL type universe (the"
                + " declared-root walk + the declared binary inputs + the JDK"
                + " known list). PROVEN admits/trusts (the route carries the"
                + " correct value, NO marker); SHADOWED declines (no marker);"
                + " the route_values_wildcard_ambiguous marker narrows to the"
                + " genuinely UNPROVABLE shapes: walk/binary health failures,"
                + " duplicate same-package namesakes (illegal Java), competing"
                + " on-demand suppliers (incl. static-import-on-demand and the"
                + " jakarta+javax both-canonical pair — javac ambiguity), an"
                + " imported-but-unenumerable package, type-parameter"
                + " namesakes (error-typed; the unparseable-list shapes"
                + " ABSTAIN — REVIEW_264), multi-level or superinterface-"
                + " clause inheritance, and unenumerable binary/unresolvable"
                + " superclasses. Two REVIEW_264 minor folds, both"
                + " safe-direction over-approximations: the both-canonical"
                + " arm fires without checking both packages declare the"
                + " name (over-marker), and a single-static import of an"
                + " unresolvable member kind abstains (the kind-unknown"
                + " UNPROVABLE — a field import never shadows a type, JLS"
                + " 6.4.1/6.5.5; a binary-only prefix is unenumerable)."
                + " The veto lane keeps rung-2 BODY scope at its class-header"
                + " site (the #243 owner ruling) while rung 4 keys off the"
                + " occurrence site (JDK-4901280) — a documented cross-lane"
                + " scope-key asymmetry, over-decline direction; a method-body"
                + " local class named like the annotation is out of scope at"
                + " the method's annotation block (JLS 6.3 — the annotation"
                + " precedes the body), a vacuous shape for annotation sites."
                + " The ADMISSION GATES stay strict outside the"
                + " opted-in lanes (route class gate, verbs, injection"
                + " markers, EnableJpaRepositories, auto-add-scope,"
                + " canonicalPathDeclared, the Spring proxy/bean"
                + " arms — each a false-silence residual; and, per the #283"
                + " rebase fold's ruling, the #268 condition/profile lanes"
                + " keep the LEGACY fragment-scoped probe byte-identical —"
                + " their matrices pin the #263 semantics, the lanes"
                + " postdate #264, and their ladder migration is a"
                + " follow-up charter candidate). R18: the @Observes"
                + " direct scan is now WIDENED (parameter-applied through"
                + " the shared walk, FES:363-370 — the r7/r10 observer"
                + " cells); only the per-signature inherited witness"
                + " channel stays strict. Also:"
                + " whitespace-qualified spellings/imports (PLAN-250 §10.3: no"
                + " occurrence at all / invisible imports), same-package-"
                + " canonical files (pathological), java.lang's implicit"
                + " on-demand import (near-vacuous for the canonical names,"
                + " unenumerable beyond the 8-type JDK list), same-package"
                + " namesakes in UNDECLARED binary inputs or packages with no"
                + " declared root (the §1a declared-universe ruling, ADMIT-"
                + " direction, silent-by-design), and the pre-existing"
                + " single-level inherited-member-over-SINGLE-TYPE-import"
                + " window in every canonicalAnnotationOccurrences consumer"
                + " (FLPATH-5124 family, ADMIT-direction). The pre-pilot"
                + " simple-name textual-parity read of the Quarkus value arms"
                + " was CLOSED by the registry pilot (ledger entry 9's former"
                + " text, receipted in RESOLUTION-262)."),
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
                + " discipline boundary)."),
        // 11. REMOVED at #268: the Quarkus condition/profile lane became
        // SIXTEEN REGISTRY ROWS (PROFILE_CLASS/PROFILE_METHOD +
        // CONDITION_CLASS/CONDITION_METHOD — the #259/#262 row-migration
        // pattern; the Spring side stays on its merged-set delegation,
        // byte-identical). The lane's own residuals live with the rows:
        // the wildcard trust-and-mark markers (the #264 cross-file-shadow
        // boundary, entry 9's family) and the VALUE-nested leak (entry
        // 10's family — the lane's leak-pin axis pins it per row).
        // 12. Qualifier enrichment on admitted injection points (CodeRabbit, PR #263).
        new OutOfCoverageEntry(
            "injection-qualifier-enrichment-residual",
            "FABRICATION",
            "NOT_COVERED",
            "#262",
            "On an ALREADY-ADMITTED injection point, a lookalike @Resource/@Named"
                + " still fabricates default-name QUALIFIER evidence from the raw block"
                + " (TextLayer19:143-165 + JavacFrameworkQualifierFamilies:123/:132 —"
                + " the javac-correlated qualifier seam, #197 lineage): the point's"
                + " markers pass the canonical gate, but the qualifier families read"
                + " simple names. Pre-existing, outside the pilot's marker-identity"
                + " charter; the family-audit receipt lives in PLAN-262 §3; a follow-up"
                + " registry-row candidate."));
  }
}
