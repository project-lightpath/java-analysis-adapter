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
            "#262",
            "On-demand imports (the #316–#319 interim of the #264"
                + " rebuild, T-5-narrowed at the entry gate):"
                + " the ADMISSION gates stay strict family-wide (a wildcard"
                + " never arms a gate — importedTypes reads explicit imports"
                + " only); the route VALUE arms route a wildcard-bound simple"
                + " spelling through the WildcardBindingResolution"
                + " adjudication seam, whose not-yet-landed rungs stub"
                + " ABSTAIN (since T-5, rung 6's STATIC-ON-DEMAND arm"
                + " collects its supplier reason at the guard; the"
                + " remaining rungs 6–8 still stub until T-6 — the"
                + " atomicity principle: the wildcard stays"
                + " UNTRUSTED, the route_values_wildcard_ambiguous marker"
                + " rides the affected fact, nothing definite is"
                + " fabricated) until the PROVEN baseline lands with the"
                + " qualified-name tier; the single-type-import entry-gate"
                + " arm is definite (canonical ⇒ trusted, non-canonical ⇒"
                + " declined, both unmarked), and an entry-gate UNKNOWN"
                + " (a malformed or kind-unresolved single-static import,"
                + " a malformed one-segment single-type import, a"
                + " duplicate single-type import) poisons every definite"
                + " exit with its reason on the fact-level"
                + " javacRouteAbstentionDiagnostics slot — whose T-1"
                + " vocabulary adds the same-CU top-level-namesake"
                + " conflict reason (that rung early-returns UNPROVABLE"
                + " itself, so it feeds the slot, never the poison)."
                + " T-2 (#317) lands rung 5 — the same-package BINARY"
                + " shadow: a FOUND classfile on the declared binary"
                + " inputs is a definite SHADOWED (unmarked decline;"
                + " the canonical's own classfile is never a shadow),"
                + " an UNREADABLE lookup abstains with the"
                + " unreadable_binary_lookup reason, and the universe"
                + " health reasons (missing_declared_root,"
                + " unparsed_declared_file, unreadable_binary_input)"
                + " ride the abstaining marker's evidence — fact-level,"
                + " never scan-global."
                + " T-3 (#318) lands rung 3 — the cross-file"
                + " same-package SOURCE namesake over the"
                + " declared-universe walk: a unique non-canonical"
                + " namesake is a definite unmarked SHADOWED (M-2: it"
                + " consults the health gate and degrades to"
                + " UNPROVABLE on an unhealthy walk — the gate's first"
                + " production consumer), duplicates abstain (R11-2:"
                + " uniqueness is a count, never a first-match), and"
                + " the canonical's own declaration is never a shadow"
                + " (P16)."
                + " The gate decline"
                + " remains false silence for class-level wildcard @Path."
                + " Also: whitespace-qualified spellings/imports (PLAN-250"
                + " §10.3: no occurrence at all / invisible imports),"
                + " same-package-canonical files (pathological), and"
                + " T-4 (#319) lands rungs 2b and 4 — the"
                + " type-parameter clause tri-state (an in-scope type"
                + " parameter named like the annotation abstains with"
                + " the marker; an unparseable clause degrades only"
                + " the PROVEN exits) and the enclosing-chain"
                + " inherited-member walk (a superclass-declared"
                + " member namesake is a definite unmarked SHADOWED"
                + " at body sites, skipped at the occurrence's own"
                + " class header per JDK-4901280; an unenumerable"
                + " inherited set — a superclass with its own"
                + " extends/implements clause, an implements clause"
                + " on the level, a binary-only superclass —"
                + " abstains). The cross-file inherited member"
                + " namesake (FLPATH-5124 — the verdict-level"
                + " over-broadness) is CLOSED at the seam by rung 4;"
                + " the loop-level drop stays as defense-in-depth."
                + " T-5 (#320) lands the kind gate and rung 6's"
                + " static-on-demand arm — the single-static import"
                + " TYPE/NON_TYPE/UNKNOWN tri-state (a TYPE merges as"
                + " an EFFECTIVE single-type import through the"
                + " conflict and namesake machinery, never a PROVEN;"
                + " a field, method, or names-nothing import never"
                + " displaces a type and collects nothing; an UNKNOWN"
                + " kind keeps the static_import_kind_unresolved"
                + " reason), the extends arm resolves the static-TYPE"
                + " member over the same-package decoy (R10-9"
                + " retired), and the guard collects"
                + " static_on_demand_supplier:<P> when the on-demand"
                + " base supplies — or may supply — the name."
                + " The pre-pilot"
                + " simple-name textual-parity read of the Quarkus value arms was CLOSED"
                + " by the registry pilot (the parity sets are the row-filtered canonical"
                + " occurrence arguments; a lookalike occurrence can no longer drive a"
                + " parity conflict)."),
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
