package com.projectlightpath.analysis.java;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Shared bounded source model for the two first-class framework inputs.
 *
 * <p>It models only evidence that is explicit in source or in the selected
 * context. Container selection, proxy generation, and startup ordering remain
 * possible or unresolved when the corresponding runtime/build metadata is not
 * captured.
 */
abstract class BoundedFrameworkModel extends BoundedFrameworkModelEntrypointFacts {

  BoundedFrameworkModel(AnalysisContext.Framework framework) {
    super(framework);
  }





  private static final class InjectionScanning {
    private InjectionScanning() {}

    private record InjectionParameterRequest(
        BoundedFrameworkModel model,
        AnalysisContext context,
        SourceMetadataScanner scanner,
        List<SourceMetadataScannerState.BeanCandidate> candidates,
        String sourceMetadata,
        String registryMetadata,
        SourceMetadataScannerState.InjectionPoint injection,
        SourceMetadataScannerState.Parameter parameter,
        int parameterIndex,
        boolean uniqueInjectionSite,
        boolean witnessRetentionAbstention) {}

    private record BindingSelectionRequest(
        BoundedFrameworkModel model,
        AnalysisContext context,
        SourceMetadataScanner scanner,
        SourceMetadataScannerState.InjectionPoint injection,
        SourceMetadataScannerState.Parameter parameter,
        List<SourceMetadataScannerState.BeanCandidate> matches,
        List<SourceMetadataScannerState.BeanCandidate> candidates,
        List<AnalysisContext.ResolvedBindingMetadata> selectedRows,
        List<AnalysisContext.ResolvedBindingMetadata> bindingRows,
        Optional<String> requestedShape) {}

    private record CertaintyRequest(
        BoundedFrameworkModel model,
        AnalysisContext context,
        SourceMetadataScanner scanner,
        String sourceMetadata,
        SourceMetadataScannerState.InjectionPoint injection,
        SourceMetadataScannerState.Parameter parameter,
        List<SourceMetadataScannerState.BeanCandidate> matches,
        List<SourceMetadataScannerState.BeanCandidate> qualifiedTypeMatches,
        List<AnalysisContext.BindingCandidateMetadata> metadataOnlyMatches,
        long eligibleCandidateCount,
        List<AnalysisContext.ResolvedBindingMetadata> selectedRows,
        Optional<String> requestedShape,
        TypeShapeAuthority typeShape,
        boolean activeTypeMatchDeclined,
        boolean witnessRetentionAbstention) {}

    /**
     * The shape-authority visibility carrier (issue #210, PLAN-210
     * §3.4/§3.4a): the requested identity's divergence from the textual
     * ladder (javac DISPROVED a non-null textual raw), the javac-proven
     * shape itself, and the newly-dropped binding-row ambiguity. Plain
     * fact attributes and limitation arms — never
     * {@code JavacAbstentionEvidence} (the shape is an ANSWER, not an
     * abstention) and never {@code scan.diagnostics()} (scan-global
     * blast radius).
     */
    private record SelectedFactsRequest(
        BoundedFrameworkModel model,
        AnalysisContext context,
        SourceMetadataScanner scanner,
        String registryMetadata,
        SourceMetadataScannerState.InjectionPoint injection,
        SourceMetadataScannerState.Parameter parameter,
        int parameterIndex,
        List<SourceMetadataScannerState.BeanCandidate> matches,
        int typeMatchCount,
        List<AnalysisContext.ResolvedBindingMetadata> bindingRows,
        SemanticCallFacts.Certainty certainty,
        boolean legacyIdAllowed,
        TypeShapeAuthority typeShape,
        boolean competitorQualifierDeclined,
        boolean witnessRetentionAbstention,
        CertaintyRequest certaintyRequest) {}

    private static List<SemanticCallFacts.Fact> injectionFacts(
        BoundedFrameworkModel model,
        AnalysisContext context,
        SourceMetadataScanner scanner) {
      List<SourceMetadataScannerState.BeanCandidate> candidates = scanner.beanCandidates(model.framework);
      List<SemanticCallFacts.Fact> facts = new ArrayList<>();
      String sourceMetadata = model.framework == AnalysisContext.Framework.QUARKUS
          ? "quarkus-cdi-annotations"
          : "spring-bean-annotations";
      String registryMetadata = model.framework == AnalysisContext.Framework.QUARKUS
          ? "quarkus-arc-bean-index"
          : "spring-bean-definition-registry";
      List<SourceMetadataScannerState.InjectionPoint> injectionPoints =
          scanner.injectionPoints(model.framework);
      // #238 seed S5 (the member's bean gate at the FACT level; the
      // scanner's injection-point observations stay COMPLETE by
      // design — they feed the javac-parity lanes and the #62
      // evidence channels): a field/method injection member whose
      // declaring type is a named NESTED non-candidate (abstract
      // member class, enum, local class, vetoed — never an Arc bean,
      // never instantiated) must not materialize a
      // dependency_injection fact through its encloser's candidacy
      // (K115); a TOP-LEVEL member's eligibility is the exact
      // componentOrPath decision enforced at the member arm (K118's
      // outer-decline half); a PROMOTED type is a real bean at both
      // positions (K128); an ANONYMOUS position declines (K134's
      // declaration-start-normalized probe, computed here once per
      // point). The promotions are computed ONCE here (never per
      // point — the static builders are full files×methods passes).
      java.util.Set<String> promotedTypes =
          model.framework == AnalysisContext.Framework.QUARKUS
              ? promotionsFor(scanner)
              : java.util.Set.of();
      // #243 item 2 (C7vvC): the producer-evidence owner set, ONE
      // pass per model build (the promotionsFor precedent); the
      // member gate's new nested arm consults it.
      java.util.Set<String> producerEvidenceOwners =
          FrameworkBeanScanning.producerEvidenceOwners(
              scanner, model.framework);
      // #243 item 1 (C7vu-): the inherited-injection witness map,
      // built from the PRE-FILTER injection-point list (the complete
      // observations — the scanner's point set stays complete by
      // design and feeds this channel) — the mirror of the
      // observer channel's per-signature witness. THIRD admission
      // arm after the member gate: a witnessed base member admits
      // even though the abstract/vetoed base itself is not a
      // candidate kind (ArC Injection.forClassBean harvests the
      // ancestor's members into the subclass bean; PLAN-243 §1
      // item 1).
      // #278 item 1 (4920894523): the witnessing child's candidate-ROW
      // activity set — computed ONCE per model build (the promotedTypes
      // precedent): the candidates whose binding rows are INACTIVE
      // (candidateMetadataActive == FALSE), keyed by candidate type —
      // CLASS rows only (K223, 4935586322): a producer row's
      // candidateType is its RETURN type, so an inactive producer
      // Factory#make() returning Child would poison the set and drop
      // the ACTIVE class Child's witness.
      // FAIL-OPEN ON ABSENCE — the provider filter's own convention
      // (:317): a child with no row stays admitted, so every existing
      // no-row cell is unchanged. COVERAGE BOUNDARY (receipted in
      // PLAN-243-CR3-R13 item A): one type row per file at file.typeName() — only
      // TOP-LEVEL CDI-declared witnessing children are observable;
      // nested and producer-declarer children fail open.
      java.util.Set<String> inactiveChildTypes =
          model.framework == AnalysisContext.Framework.QUARKUS
              ? candidates.stream()
                  .filter(candidate -> !candidate.producer())
                  .filter(candidate -> model.candidateMetadataActive(
                      context, scanner, candidate) == Boolean.FALSE)
                  .map(SourceMetadataScannerState.BeanCandidate::candidateType)
                  .collect(java.util.stream.Collectors.toUnmodifiableSet())
              : java.util.Set.of();
      java.util.Map<String, java.util.Set<InheritedInjectionKeys.WitnessedMember>>
          inheritedInjectionWitnesses =
          model.framework == AnalysisContext.Framework.QUARKUS
              ? InheritedInjectionScanning.inheritedInjectionWitnesses(
                  scanner, promotedTypes, producerEvidenceOwners,
                  injectionPoints, inactiveChildTypes)
              : java.util.Map.of();
      // CR2 §2 (bot 4904313834): the local certainty envelope —
      // the filter evaluates BOTH arms ONCE per point and records
      // the witness arm's per-key classification (the gate-admitted
      // points carry NO cap and pass their GATE grade; the cap's
      // arm-scope is the witness arm alone). The point's key never
      // re-enters — downstream the boolean threads the request
      // records (the InjectionPoint record itself is untouched,
      // complete-by-design); re-evaluating the admission downstream
      // would double the defense/correlation work.
      Map<SourceMetadataScannerState.InjectionPoint, Boolean>
          witnessRetentionAbstention = new HashMap<>();
      injectionPoints = injectionPoints.stream()
          .filter(injection -> {
            if (injection.kind().equals("constructor")) {
              return true;
            }
            if (FrameworkInjectionScanning.memberGatewayAllows(
                scanner, model.framework, injection.file(),
                injection.ownerType(), promotedTypes,
                producerEvidenceOwners,
                // 4905615057: LAZY — pure predicate, invoked only at
                // the producer conjunct when the owner is in the
                // evidence set (never for Spring, constructors, or
                // gate-early-arm shapes).
                () -> InheritedInjectionKeys.witnessPointDefensesDecline(scanner, injection),
                SourceMetadataScanner.anonymousTypeContaining(
                    injection.file(),
                    SourceMetadataScanner.declarationStart(
                        injection.file(), injection.sourceOffset())) != null)) {
              return true;
            }
            InheritedInjectionScanning.WitnessedAdmission admission =
                InheritedInjectionScanning.witnessedAdmission(
                    scanner, injection, inheritedInjectionWitnesses);
            if (admission
                == InheritedInjectionScanning.WitnessedAdmission.NOT_WITNESSED) {
              return false;
            }
            witnessRetentionAbstention.put(
                injection,
                admission
                    == InheritedInjectionScanning.WitnessedAdmission
                        .WITNESSED_BY_ABSTENTION);
            return true;
          })
          .toList();
      Map<String, Integer> injectionParameterCounts = new HashMap<>();
      for (SourceMetadataScannerState.InjectionPoint injection : injectionPoints) {
        // PLAN-243-CR3-R13 item B (thread 4923679837): the
        // RECEIVER-FREE count (the first-position `this` predicate —
        // the key side's own closure).
        injectionParameterCounts.merge(
            injection.ownerType(), receiverFreeParameters(injection).size(), Integer::sum);
      }
      for (SourceMetadataScannerState.InjectionPoint injection : injectionPoints) {
        facts.addAll(injectionFactsForPoint(new PointFactsRequest(
            model, context, scanner, candidates, sourceMetadata, registryMetadata,
            injectionParameterCounts, injection,
            witnessRetentionAbstention.getOrDefault(injection, false))));
      }
      return facts;
    }

    /**
     * The auto-add-scope promotion sets for the member gate, computed
     * ONCE per model build (#238 seed S5, K128): a scheduler- or
     * ConsumeEvent-auto-promoted type is a real Arc bean whose @Inject
     * members are real injections, top-level or nested alike.
     */
    private static java.util.Set<String> promotionsFor(SourceMetadataScanner scanner) {
      java.util.Set<String> promotedTypes = new java.util.HashSet<>(
          AutoAddScopeTypesScanning.consumeEventAutoAddScopeTypes(scanner));
      promotedTypes.addAll(
          AutoAddScopeTypesScanning.schedulerAutoAddScopeTypes(scanner));
      return java.util.Set.copyOf(promotedTypes);
    }

    /**
     * The per-POINT fact-build context (the PMD ExcessiveParameterList
     * extraction over injectionFactsForPoint's nine parameters —
     * behavior identical, placement documented per AGENTS).
     */
    private record PointFactsRequest(
        BoundedFrameworkModel model,
        AnalysisContext context,
        SourceMetadataScanner scanner,
        List<SourceMetadataScannerState.BeanCandidate> candidates,
        String sourceMetadata,
        String registryMetadata,
        Map<String, Integer> injectionParameterCounts,
        SourceMetadataScannerState.InjectionPoint injection,
        boolean witnessRetentionAbstention) {}

    /**
     * PLAN-243-CR3-R13 item B (thread 4923679837), amended R15 T2
     * (4935586388): the receiver-free parameter list — a FIRST-POSITION
     * parameter named {@code this} OR ending in {@code .this} (the
     * QUALIFIED constructor receiver `Outer.this`, JLS 8.8.1 — the
     * SAME receiver-name predicate as the javac shape guard,
     * JavacInjectionTypeShapes.hasReceiverParameter) is excluded. IMPL-REVIEW R13
     * round-1 finding 7: this is the NAME-ONLY form, NOT the key
     * side's full closure predicate (receiverDropped additionally
     * requires the type-match conjunct); they coincide on every
     * legal explicit-receiver spelling (receipted by K216's and
     * K224's controls). The qualified-receiver residual is CLOSED
     * here (K224: the receiver emits no binding-resolution fact and
     * the helper ships at receiver-free index 0); the key side's
     * residual (ii) — the non-`this` NAME spelling
     * (`Inner(Outer ClassName)`) — REMAINS (InheritedInjectionKeys
     * receiverDropped's javadoc). The two disjuncts are DISJOINT by
     * the pinned boundary probe (`"this".endsWith(".this")` is
     * false — K224). Illegal non-leading {@code this}-named shapes
     * cannot over-drop; receiver-free lists pass through unchanged.
     */
    private static List<SourceMetadataScannerState.Parameter> receiverFreeParameters(
        SourceMetadataScannerState.InjectionPoint injection) {
      List<SourceMetadataScannerState.Parameter> parameters = injection.parameters();
      if (!parameters.isEmpty()
          && ("this".equals(parameters.get(0).name())
              || parameters.get(0).name().endsWith(".this"))) {
        return parameters.subList(1, parameters.size());
      }
      return parameters;
    }

    private static List<SemanticCallFacts.Fact> injectionFactsForPoint(
        PointFactsRequest request) {
      BoundedFrameworkModel model = request.model();
      AnalysisContext context = request.context();
      SourceMetadataScanner scanner = request.scanner();
      Map<String, Integer> injectionParameterCounts = request.injectionParameterCounts();
      SourceMetadataScannerState.InjectionPoint injection = request.injection();
      boolean uniqueInjectionSite = injectionParameterCounts.getOrDefault(
          injection.ownerType(), 0) == 1;
      List<SemanticCallFacts.Fact> facts = new ArrayList<>();
      // item B: the RECEIVER-FREE loop — the receiver produces no
      // binding-resolution fact and the remaining parameters use
      // receiver-free indices.
      List<SourceMetadataScannerState.Parameter> effectiveParameters =
          receiverFreeParameters(injection);
      for (int parameterIndex = 0;
          parameterIndex < effectiveParameters.size();
          parameterIndex++) {
        SourceMetadataScannerState.Parameter parameter = effectiveParameters.get(parameterIndex);
        facts.addAll(injectionFactsForParameter(new InjectionParameterRequest(
            model,
            context,
            scanner,
            request.candidates(),
            request.sourceMetadata(),
            request.registryMetadata(),
            injection,
            parameter,
            parameterIndex,
            uniqueInjectionSite,
            request.witnessRetentionAbstention())));
      }
      return facts;
    }

    private static List<SemanticCallFacts.Fact> injectionFactsForParameter(
        InjectionParameterRequest request) {
      BoundedFrameworkModel model = request.model();
      AnalysisContext context = request.context();
      SourceMetadataScanner scanner = request.scanner();
      List<SourceMetadataScannerState.BeanCandidate> candidates = request.candidates();
      String sourceMetadata = request.sourceMetadata();
      String registryMetadata = request.registryMetadata();
      SourceMetadataScannerState.InjectionPoint injection = request.injection();
      SourceMetadataScannerState.Parameter parameter = request.parameter();
      int parameterIndex = request.parameterIndex();
      boolean uniqueInjectionSite = request.uniqueInjectionSite();
      // CR2 §2 (bot 4904313834): the witness arm's per-key claim
      // state, threaded through the request records from the
      // filter's one-time envelope evaluation (never re-derived
      // downstream; the InjectionPoint record is untouched).
      boolean witnessRetentionAbstention = request.witnessRetentionAbstention();
      // Issue #61: the requested side's index shape, computed ONCE per
      // parameter through the seam (empty on every decline, including
      // flag-off — the textual ladder then answers exactly as before).
      Optional<String> requestedShape = JavacInjectionTypeShapes.of(scanner)
          .requestedShape(injection, parameterIndex);
      // Issue #210 (PLAN-210 §3.4): the divergence visibility carrier —
      // javac DISPROVED a non-null textual raw (a vacuum is NOT a
      // divergence; the repair channel constructs no evidence).
      TypeShapeAuthority typeShape =
          BoundedFrameworkModelTypeSupport.identityDivergent(
                  parameter.type(), injection.file(), scanner, requestedShape)
              ? TypeShapeAuthority.divergence(requestedShape.orElseThrow())
              : TypeShapeAuthority.NONE;
      List<SourceMetadataScannerState.BeanCandidate> typeMatches = candidates.stream()
          .filter(candidate -> model.matches(
              context, scanner, injection.file(), parameter.type(), candidate,
              requestedShape))
          .filter(candidate -> model.profileMatches(candidate.profiles()) != Boolean.FALSE)
          .toList();
      List<SourceMetadataScannerState.BeanCandidate> matches = typeMatches.stream()
          .filter(candidate -> model.candidateMetadataActive(context, scanner, candidate) != Boolean.FALSE)
          .toList();
      // CodeRabbit CR-1 (PR #200): a declined candidate removed by the
      // qualifier filter below is invisible to the round-2 cap (which
      // reads the post-filter matches). Its unknown qualifier set might
      // have matched the request, so it must still prevent an unopposed
      // DEFINITE — capture the decline on the PRE-filter active list.
      boolean activeTypeMatchDeclined = matches.stream()
          .anyMatch(candidate -> candidate.qualifierAbstention().present());
      matches = model.qualifierMatches(context, scanner, parameter, injection, matches);
      List<SourceMetadataScannerState.BeanCandidate> qualifiedTypeMatches = model.qualifierMatches(
          context, scanner, parameter, injection, typeMatches);
      List<AnalysisContext.BindingCandidateMetadata> metadataOnlyMatches = model.metadataOnlyCandidates(
          context,
          scanner,
          injection.file(),
          parameter.type(),
          model.mergeQualifiers(injection.qualifiers(), parameter.qualifiers()),
          candidates,
          requestedShape);
      long activeMetadataOnlyCount = metadataOnlyMatches.stream()
          .filter(row -> row.active() != Boolean.FALSE)
          .map(AnalysisContext.BindingCandidateMetadata::candidateId)
          .distinct()
          .count();
      long eligibleCandidateCount = qualifiedTypeMatches.size() + activeMetadataOnlyCount;
      List<AnalysisContext.ResolvedBindingMetadata> bindingRows = model.matchingBindings(
          context, scanner, injection, parameter, parameterIndex, candidates,
          requestedShape);
      // Issue #210 (PLAN-210 §3.4a): binding rows NEWLY DROPPED by the
      // shape-first type filter — passing every other filter AND the
      // pre-#210 textual type filter, failing the shape-first one, at a
      // sole-authority site. Their selection state is unknown, so the
      // certainty abstains (the flip never silently erases an observed
      // deselection).
      boolean bindingRowTypeAmbiguous =
          BoundedFrameworkModelTypeSupport.shapeSoleAuthority(
                  parameter.type(), injection.file(), scanner, requestedShape)
              && newlyDroppedBindingRow(
                  model, context, scanner, candidates, injection, parameter,
                  parameterIndex, requestedShape);
      if (bindingRowTypeAmbiguous) {
        typeShape = new TypeShapeAuthority(
            typeShape.divergent(), typeShape.shape(), true);
      }
      List<AnalysisContext.ResolvedBindingMetadata> selectedRows = bindingRows.stream()
          .filter(row -> row.active() == Boolean.TRUE)
          .filter(row -> row.selected() == Boolean.TRUE)
          .toList();
      matches = applyBindingSelection(new BindingSelectionRequest(
          model,
          context,
          scanner,
          injection,
          parameter,
          matches,
          candidates,
          selectedRows,
          bindingRows,
          requestedShape));
      boolean legacyIdAllowed = uniqueInjectionSite && matches.size() == 1;
      if (matches.isEmpty()) {
        // CodeRabbit follow-up round 2: a declined same-type candidate
        // that was filtered out must remain visible here too — the
        // no-match fact reports the unknown qualifier set instead of
        // silently masking a potential competitor. Certainty stays
        // UNRESOLVED; no filtering change, no diagnostics.
        return List.of(model.injectionFact(new InjectionFactRequest(
            context,
            injection,
            parameter,
            null,
            SemanticCallFacts.Certainty.UNRESOLVED,
            registryMetadata,
            typeMatches.size(),
            null,
            null,
            List.of(),
            null,
            scanner,
            legacyIdAllowed,
            activeTypeMatchDeclined
                ? "No active bounded bean candidate matches the injection "
                    + "type, qualifiers, profile, or binding metadata; a "
                    + "same-type candidate's qualifier set is unknown (javac "
                    + "qualifier decline)."
                : typeShape.divergent()
                    ? "No active bounded bean candidate matches the injection "
                        + "type, qualifiers, profile, or binding metadata; "
                        + "the injection type resolves to "
                        + typeShape.shape() + " per the javac index."
                    : "No active bounded bean candidate matches the injection "
                        + "type, qualifiers, profile, or binding metadata.",
            typeShape,
            activeTypeMatchDeclined)));
      }
      CertaintyRequest certaintyRequest = new CertaintyRequest(
          model,
          context,
          scanner,
          sourceMetadata,
          injection,
          parameter,
          matches,
          qualifiedTypeMatches,
          metadataOnlyMatches,
          eligibleCandidateCount,
          selectedRows,
          requestedShape,
          typeShape,
          activeTypeMatchDeclined,
          witnessRetentionAbstention);
      SemanticCallFacts.Certainty certainty = certainty(certaintyRequest);
      return selectedFacts(new SelectedFactsRequest(
          model,
          context,
          scanner,
          registryMetadata,
          injection,
          parameter,
          parameterIndex,
          matches,
          typeMatches.size(),
          bindingRows,
          certainty,
          legacyIdAllowed,
          typeShape,
          activeTypeMatchDeclined,
          witnessRetentionAbstention,
          certaintyRequest));
    }

    private static List<SourceMetadataScannerState.BeanCandidate> applyBindingSelection(
        BindingSelectionRequest request) {
      BoundedFrameworkModel model = request.model();
      AnalysisContext context = request.context();
      SourceMetadataScanner scanner = request.scanner();
      SourceMetadataScannerState.InjectionPoint injection = request.injection();
      SourceMetadataScannerState.Parameter parameter = request.parameter();
      List<SourceMetadataScannerState.BeanCandidate> matches = request.matches();
      List<SourceMetadataScannerState.BeanCandidate> candidates = request.candidates();
      List<AnalysisContext.ResolvedBindingMetadata> selectedRows = request.selectedRows();
      List<AnalysisContext.ResolvedBindingMetadata> bindingRows = request.bindingRows();
      Optional<String> requestedShape = request.requestedShape();
      if (!selectedRows.isEmpty()) {
        List<SourceMetadataScannerState.BeanCandidate> activeCandidates = candidates.stream()
            .filter(candidate -> model.matches(
                context, scanner, injection.file(), parameter.type(), candidate,
                requestedShape))
            .filter(candidate -> model.profileMatches(candidate.profiles()) != Boolean.FALSE)
            .filter(candidate -> model.candidateMetadataActive(context, scanner, candidate) != Boolean.FALSE)
            .toList();
        return activeCandidates.stream()
            .filter(candidate -> selectedRows.stream().anyMatch(row ->
                row.candidateId().equals(candidate.candidateId())
                    || model.matchingCandidateMetadata(context, scanner, candidate).stream()
                        .anyMatch(metadata -> row.candidateId().equals(metadata.candidateId()))))
            .filter(candidate -> model.qualifierMatches(
                context, scanner, parameter, injection, activeCandidates).contains(candidate))
            .toList();
      }
      if (!bindingRows.isEmpty() && bindingRows.stream().allMatch(row ->
          row.selected() == Boolean.FALSE || row.active() == Boolean.FALSE)) {
        return List.of();
      }
      return model.bindingPreference(context, scanner, matches);
    }

    /**
     * Issue #210 (PLAN-210 §3.4a): whether any resolved binding row was
     * NEWLY DROPPED by the shape-first type filter — it passes the
     * owner/member/index/qualifier/candidate-link filters and the
     * PRE-#210 textual type filter, but fails the shape-first one. Only
     * the type filter is flip-sensitive (the derivation in PLAN-210
     * §3.4a); a row that failed the textual filter too changed nothing
     * and must not fire this.
     */
    private static boolean newlyDroppedBindingRow(
        BoundedFrameworkModel model,
        AnalysisContext context,
        SourceMetadataScanner scanner,
        List<SourceMetadataScannerState.BeanCandidate> candidates,
        SourceMetadataScannerState.InjectionPoint injection,
        SourceMetadataScannerState.Parameter parameter,
        int parameterIndex,
        Optional<String> requestedShape) {
      return context.resolvedBindings().stream()
          .filter(row -> model.injectionOwnerMatches(
              scanner, row.injectionOwner(), injection.ownerType()))
          .filter(row -> model.memberMatches(
              row.injectionMember(), injection.member()))
          .filter(row -> row.parameterIndex() == null
              || row.parameterIndex() == parameterIndex)
          .filter(row -> BoundedFrameworkModelMetadataMatching
              .resolvedQualifiersCompatible(row.qualifiers(),
                  model.mergeQualifiers(
                      injection.qualifiers(), parameter.qualifiers())))
          .filter(row -> candidates.stream().anyMatch(candidate ->
              row.candidateId().equals(candidate.candidateId())
                  || model.matchingCandidateMetadata(context, scanner, candidate)
                      .stream().anyMatch(metadata ->
                          row.candidateId().equals(metadata.candidateId()))))
          .filter(row -> BoundedFrameworkModelTypeSupport
              .textualInjectionTypesMatch(
                  scanner, injection.file(), row.injectionType(),
                  parameter.type(), requestedShape))
          .anyMatch(row -> !model.injectionTypesMatch(
              scanner, injection.file(), row.injectionType(),
              parameter.type(), requestedShape));
    }

    private static SemanticCallFacts.Certainty certainty(CertaintyRequest request) {
      // Issue #197 slice 1: a declined qualifier site is authoritative —
      // the empty requested set must not relax Spring matching into a
      // wrong DEFINITE (the A5 no-bypass precedent).
      if (request.injection().qualifierAbstention().present()) {
        return SemanticCallFacts.Certainty.UNRESOLVED;
      }
      // Review round 2, finding 1: the SYMMETRIC candidate-side cap. A
      // declined candidate's emptied qualifier list newly admits it to
      // an unqualified QUARKUS injection point (the empty-request arm
      // filters by noneMatch(explicitQualifier)); a bean whose true
      // qualifier set is unknown-but-nonempty is not provably eligible,
      // so a matched declined candidate abstains on certainty too —
      // visible, never DEFINITE.
      if (request.matches().stream()
          .anyMatch(candidate -> candidate.qualifierAbstention().present())) {
        return SemanticCallFacts.Certainty.UNRESOLVED;
      }
      // Issue #202 slice 2: the values-seam decline is authoritative —
      // the emptied profile/condition lists would otherwise DISPEL the
      // profileSelectionUnknown/hasConditions uncertainty and could
      // grant a DEFINITE through exactCandidateSelection. Derived
      // blast radius (PLAN-202 §3.4): profileMatches never returns
      // FALSE, so values never remove a match or admit anyone new —
      // the ONLY fabrication direction is certainty, and this cap
      // closes it.
      if (request.matches().stream().anyMatch(candidate ->
          candidate.profileAbstention().present()
              || candidate.conditionAbstention().present())) {
        return SemanticCallFacts.Certainty.UNRESOLVED;
      }
      // Issue #210 (PLAN-210 §3.4): a generic-retaining request at a
      // divergent site keeps its WRONG textual canonical identity (the
      // erased shape cannot answer the type arguments) — the generic
      // comparison is unproven, so certainty abstains. Non-generic
      // divergent requests need NO cap: the ladder itself is truthful
      // (the shape answers the identity).
      if (request.typeShape().genericIdentityUnproven(
          request.parameter().type())) {
        return SemanticCallFacts.Certainty.UNRESOLVED;
      }
      // Issue #210 (PLAN-210 §3.4a): a binding row newly dropped by the
      // flip leaves its selection state unknown — the observed
      // deselection must not be silently erased into a DEFINITE.
      if (request.typeShape().bindingRowTypeAmbiguous()) {
        return SemanticCallFacts.Certainty.UNRESOLVED;
      }
      if (uncertainMetadata(request)) {
        return SemanticCallFacts.Certainty.UNRESOLVED;
      }
      // Issue #211 D14-2 (PLAN-211 §14, the BLOCKING R1 finding, the
      // #202 cap pattern): an exact rule whose producer-signature row
      // match rested on a descriptor the correlation DECLINED is not
      // provable — the textual rendering javac disproves cannot ground
      // a DEFINITE. Caps BOTH exact arms (exactBindingSelection and
      // exactCandidateSelection ride the same unproven row match).
      // Flag-off constructs no abstentions; the goldens keep their
      // DEFINITE.
      // ORDERING (CR3 §1.3, 4906532040): the #211 UNRESOLVED cap sits
      // above EVERY POSSIBLE-grade cap — a point where the qualifier
      // filter dropped a declined competitor (the #200
      // activeTypeMatchDeclined) AND the producer row rests on a
      // disprovable descriptor keeps the STRONGER UNRESOLVED (K189);
      // the pre-fix order short-circuited POSSIBLE and skipped it.
      // The move is GLOBAL in certainty() — it also covers the pure
      // PR-#200×#211 interaction on NON-witnessed points (the former
      // R5 #246-routing superseded by 4906532040's explicit finding);
      // every existing green verified blast-radius-clean by the plan
      // review (the qualifier-decline cells carry no D14-2 trigger,
      // the D14-2 cells no qualifier decline, the goldens run
      // flag-off with both caps inert).
      if (producerSignatureMatchUnproven(request)) {
        return SemanticCallFacts.Certainty.UNRESOLVED;
      }
      // CodeRabbit CR-1 (PR #200): a competitor rejected after its
      // qualifiers became unknown must still prevent a DEFINITE result.
      // If the declined candidate survived the filter it is in
      // request.matches() and the cap above already fired (UNRESOLVED);
      // reaching here means it was filtered out — the matched
      // candidate's own answer is clean, only competitor uniqueness is
      // unproven, which POSSIBLE expresses exactly.
      if (request.activeTypeMatchDeclined()) {
        return SemanticCallFacts.Certainty.POSSIBLE;
      }
      // CR2 §2 (bot 4904313834, the Major): the WITNESS-ARM
      // CERTAINTY CAP. A witnessed retained base point whose
      // retention rests on an UN-PROVEN claim abstention (either
      // side text, or a same-arity text sibling that can never be
      // provably unequal — the per-key classification threaded from
      // the filter's envelope) describes an injection whose
      // override identity could not be established: the fact stays
      // (the decline-safe extra-fact direction — an UNCLAIMED
      // override means NOT overridden per ArC and the injection
      // HAPPENS), but it can never ride the ladder's DEFINITE arm.
      // CERTAIN-classified retentions (absence with a base-canonical
      // identity, proven rules-declines, proven-unequal overloads,
      // private base tokens) ride the ladder untouched. Arm-scope:
      // the cap applies ONLY to points the WITNESS arm admitted —
      // gate-admitted points carry false here and pass their gate
      // grade; the producer arm carries no identity decision at all
      // (proof-by-construction admissions).
      // ORDERING (CodeRabbit round-5 on the thread, cell K186): the
      // POSSIBLE-grade witness cap sits AFTER every UNRESOLVED-grade
      // cap — a point where BOTH the witness abstention and an
      // UNRESOLVED trigger apply (K186: the producer-signature row
      // resting on a javac-disprovable textual descriptor at a
      // witnessed-by-abstention point) keeps the STRONGER
      // UNRESOLVED; the pre-fix order short-circuited POSSIBLE and
      // silently skipped the UNRESOLVED caps. NOTE: the sibling
      // interaction with the PRE-EXISTING activeTypeMatchDeclined
      // POSSIBLE cap above (PR #200) was routed to #246 by the R5
      // disposition — SUPERSEDED by the R6 reorder (4906532040's
      // explicit finding, five lines up): the wholesale
      // UNRESOLVED-before-POSSIBLE move covers the pure
      // PR-#200×#211 interaction on NON-witnessed points too (the
      // supersession receipt in RESOLUTION-243-CR2's round-6
      // section; never re-opened in-PR).
      if (request.witnessRetentionAbstention()) {
        return SemanticCallFacts.Certainty.POSSIBLE;
      }
      return definiteArmsHold(request)
          ? SemanticCallFacts.Certainty.DEFINITE
          : SemanticCallFacts.Certainty.POSSIBLE;
    }

    /**
     * PLAN-243-CR3-R13 item C (thread 4923679844): the would-be-DEFINITE
     * arms, extracted behavior-identically from certainty()'s tail so the
     * limitation builder can recompute what the grade WOULD be absent
     * the witness cap (:686-688) — the exact-binding/candidate/active-set
     * ladder with the PLAN-258 D3 guard (binding rows carrying more than
     * one selected candidate are an inconsistent observation; the
     * metadata does not select one candidate, so the metadata-only arms
     * do not fire; the selectedRows.isEmpty() case is untouched so
     * existing metadata-only cells are unchanged).
     */
    private static boolean definiteArmsHold(CertaintyRequest request) {
      boolean metadataSelectsOneCandidate = request.selectedRows().size() <= 1;
      return exactBindingSelection(request)
          || metadataSelectsOneCandidate
              && (exactCandidateSelection(request) || exactActiveSet(request));
    }

    /** D14-2: any match's producer-signature row selection is textual-on-decline. */
    private static boolean producerSignatureMatchUnproven(
        CertaintyRequest request) {
      if (!JavacSourceSymbolIndex.enabled()) {
        return false;
      }
      return request.matches().stream().anyMatch(candidate ->
          BoundedFrameworkModelCandidateMetadata
              .signatureRowMatchedOnTextualDescriptor(
                  request.scanner(), candidate,
                  request.model().matchingCandidateMetadata(
                      request.context(), request.scanner(), candidate)));
    }

    private static boolean uncertainMetadata(CertaintyRequest request) {      BoundedFrameworkModel model = request.model();
      List<SourceMetadataScannerState.BeanCandidate> matches = request.matches();
      boolean conditionUnknown = matches.stream().anyMatch(candidate ->
          model.hasConditions(request.context(), request.scanner(), candidate))
          && matches.stream().anyMatch(candidate ->
              model.candidateMetadataActive(request.context(), request.scanner(), candidate) == null);
      boolean profileUnknown = matches.stream().anyMatch(candidate ->
          model.profileSelectionUnknown(request.context(), request.scanner(), candidate));
      return conditionUnknown
          || profileUnknown
          || !request.context().metadataObserved(request.sourceMetadata());
    }

    private static boolean exactBindingSelection(CertaintyRequest request) {
      return request.selectedRows().size() == 1 && request.matches().size() == 1;
    }

    private static boolean exactCandidateSelection(CertaintyRequest request) {
      if (request.matches().size() != 1 || request.eligibleCandidateCount() != 1) {
        return false;
      }
      SourceMetadataScannerState.BeanCandidate selected = request.matches().get(0);
      List<AnalysisContext.BindingCandidateMetadata> metadata =
          request.model().matchingCandidateMetadata(request.context(), request.scanner(), selected);
      return request.model().candidateMetadataActive(request.context(), request.scanner(), selected)
              == Boolean.TRUE
          && metadata.size() == 1
          && metadata.get(0).active() == Boolean.TRUE
          && request.model().typeMatchCertain(
              request.context(), request.scanner(), request.injection().file(),
              request.parameter().type(), selected, request.requestedShape());
    }

    private static boolean exactActiveSet(CertaintyRequest request) {
      if (request.matches().size() != 1 || request.eligibleCandidateCount() <= 1) {
        return false;
      }
      return metadataCoversTypeMatches(request)
          && metadataSelectsOnlyMatch(request)
          && metadataOnlyCandidatesInactive(request)
          && request.model().typeMatchCertain(
              request.context(), request.scanner(), request.injection().file(),
              request.parameter().type(), request.matches().get(0),
              request.requestedShape());
    }

    private static boolean metadataCoversTypeMatches(CertaintyRequest request) {
      return request.qualifiedTypeMatches().stream().allMatch(candidate ->
          request.model().matchingCandidateMetadata(
              request.context(), request.scanner(), candidate).size() == 1);
    }

    private static boolean metadataSelectsOnlyMatch(CertaintyRequest request) {
      List<SourceMetadataScannerState.BeanCandidate> selectedMatches =
          List.copyOf(request.matches());
      return request.qualifiedTypeMatches().stream().allMatch(candidate -> {
        Boolean active = request.model().candidateMetadataActive(
            request.context(), request.scanner(), candidate);
        return selectedMatches.contains(candidate) ? active == Boolean.TRUE : active == Boolean.FALSE;
      });
    }

    private static boolean metadataOnlyCandidatesInactive(CertaintyRequest request) {
      return request.metadataOnlyMatches().stream()
          .allMatch(row -> row.active() == Boolean.FALSE);
    }

    private static List<SemanticCallFacts.Fact> selectedFacts(SelectedFactsRequest request) {
      BoundedFrameworkModel model = request.model();
      AnalysisContext context = request.context();
      SourceMetadataScanner scanner = request.scanner();
      String registryMetadata = request.registryMetadata();
      SourceMetadataScannerState.InjectionPoint injection = request.injection();
      SourceMetadataScannerState.Parameter parameter = request.parameter();
      int parameterIndex = request.parameterIndex();
      List<SourceMetadataScannerState.BeanCandidate> matches = request.matches();
      int typeMatchCount = request.typeMatchCount();
      List<AnalysisContext.ResolvedBindingMetadata> bindingRows = request.bindingRows();
      SemanticCallFacts.Certainty certainty = request.certainty();
      boolean legacyIdAllowed = request.legacyIdAllowed();
      boolean conditionUnknown = matches.stream().anyMatch(candidate ->
          model.hasConditions(context, scanner, candidate))
          && matches.stream().anyMatch(candidate ->
              model.candidateMetadataActive(context, scanner, candidate) == null);
      boolean profileUnknown = matches.stream().anyMatch(candidate ->
          model.profileSelectionUnknown(context, scanner, candidate));
      // Issue #202 slice 2 (implementation review round 1, finding 1):
      // the emptied lists above go false on a values-declined match,
      // so the limitation must carry the decline's own reason.
      boolean valuesDeclined = matches.stream().anyMatch(candidate ->
          candidate.profileAbstention().present()
              || candidate.conditionAbstention().present());
      List<SemanticCallFacts.Fact> facts = new ArrayList<>();
      for (SourceMetadataScannerState.BeanCandidate candidate : matches) {
        AnalysisContext.BindingCandidateMetadata candidateMetadata =
            model.matchingCandidateMetadata(context, scanner, candidate).stream().findFirst().orElse(null);
        AnalysisContext.ResolvedBindingMetadata binding = bindingForCandidate(
            candidate, candidateMetadata, bindingRows);
        String limitation = limitation(new LimitationRequest(
            certainty, conditionUnknown, profileUnknown, matches.size(),
            request.typeShape(), parameter.type(),
            request.competitorQualifierDeclined(), valuesDeclined,
            request.witnessRetentionAbstention()
                && certainty == SemanticCallFacts.Certainty.POSSIBLE
                && definiteArmsHold(request.certaintyRequest())));
        facts.add(model.injectionFact(new InjectionFactRequest(
            context,
            injection,
            parameter,
            candidate,
            certainty,
            registryMetadata,
            typeMatchCount,
            candidateMetadata,
            binding,
            bindingRows,
            parameterIndex,
            scanner,
            legacyIdAllowed,
            limitation,
            request.typeShape(),
            request.competitorQualifierDeclined())));
      }
      return facts;
    }

    private static AnalysisContext.ResolvedBindingMetadata bindingForCandidate(
        SourceMetadataScannerState.BeanCandidate candidate,
        AnalysisContext.BindingCandidateMetadata candidateMetadata,
        List<AnalysisContext.ResolvedBindingMetadata> rows) {
      return rows.stream()
          .filter(row -> row.candidateId().equals(candidate.candidateId()))
          .findFirst()
          .orElseGet(() -> candidateMetadata == null
              ? null
              : rows.stream()
                  .filter(row -> row.candidateId().equals(candidateMetadata.candidateId()))
                  .findFirst()
                  .orElse(null));
    }

    /**
     * The limitation builder's inputs (the PMD ExcessiveParameterList
     * extraction over the nine-parameter form — behavior identical,
     * placement documented per AGENTS; PLAN-243-CR3-R13 item C adds
     * witnessCapAloneLowered).
     */
    private record LimitationRequest(
        SemanticCallFacts.Certainty certainty,
        boolean conditionUnknown,
        boolean profileUnknown,
        int matchCount,
        TypeShapeAuthority typeShape,
        String requestedType,
        boolean competitorQualifierDeclined,
        boolean valuesDeclined,
        boolean witnessCapAloneLowered) {}

    private static String limitation(LimitationRequest request) {
      SemanticCallFacts.Certainty certainty = request.certainty();
      boolean conditionUnknown = request.conditionUnknown();
      boolean profileUnknown = request.profileUnknown();
      boolean valuesDeclined = request.valuesDeclined();
      TypeShapeAuthority typeShape = request.typeShape();
      String requestedType = request.requestedType();
      boolean competitorQualifierDeclined = request.competitorQualifierDeclined();
      boolean witnessCapAloneLowered = request.witnessCapAloneLowered();
      int matchCount = request.matchCount();
      if (certainty == SemanticCallFacts.Certainty.DEFINITE) {
        return null;
      }
      if (conditionUnknown || profileUnknown) {
        return "A profile or conditional bean registration is not resolved in the selected context.";
      }
      if (valuesDeclined) {
        // Issue #202 slice 2 (implementation review round 1, finding
        // 1): the certainty drop is explainable, not silent — the
        // candidate's profile or condition values are unknown to javac
        // (the values seam declined), so the registration gate cannot
        // be evaluated. Never a generic incomplete-metadata string
        // when the decline is the actual reason.
        return "A candidate's profile or condition values are unknown "
            + "(javac values decline); the registration gate cannot be "
            + "evaluated.";
      }
      if (typeShape.bindingRowTypeAmbiguous()) {
        // Issue #210 (PLAN-210 §3.4a): the certainty drop is
        // explainable — a binding row for this injection was dropped
        // with its type spelling unresolved against the javac-proven
        // identity, so its selection state is unknown.
        return "A binding row for this injection has an unresolved type "
            + "spelling; its selection state is unknown.";
      }
      if (typeShape.genericIdentityUnproven(requestedType)) {
        // Issue #210 (PLAN-210 §3.4): the certainty drop is
        // explainable — javac disproved the raw identity the generic
        // comparison is built on, and the erased shape cannot answer
        // the type arguments.
        return "The injection type's raw identity is javac-disproven; "
            + "the generic identity is unverified.";
      }
      if (certainty == SemanticCallFacts.Certainty.UNRESOLVED) {
        return "The selected framework source or binding metadata is incomplete.";
      }
      if (competitorQualifierDeclined) {
        // CodeRabbit CR-1: the certainty drop is explainable, not
        // silent — a same-type competitor's qualifier set is unknown.
        return "A same-type candidate's qualifier set is unknown (javac "
            + "qualifier decline); competitor uniqueness is unproven.";
      }
      // PLAN-243-CR3-R13 item C (thread 4923679844): the witness cap's
      // OWN reason — exact metadata selects one candidate and ONLY the
      // witness abstention prevented DEFINITE. The arm sits AFTER
      // competitorQualifierDeclined and the matchCount>1 ternary, so
      // stronger UNRESOLVED/competitor/multi-candidate explanations are
      // preserved; the certainty behavior itself is unchanged.
      if (witnessCapAloneLowered) {
        return "Exact framework selection metadata selects one candidate, "
            + "but the inherited member override identity is unproven, so "
            + "the witness cap limits certainty.";
      }
      return matchCount > 1
          ? "Multiple active bounded bean candidates remain after source-level filtering."
          : "The source-visible candidate is bounded, but exact framework selection metadata is incomplete.";
    }

    private static SemanticCallFacts.Fact injectionFact(
        BoundedFrameworkModel model, InjectionFactRequest request) {
      AnalysisContext context = request.context();
      SourceMetadataScannerState.InjectionPoint injection = request.injection();
      SourceMetadataScannerState.Parameter parameter = request.parameter();
      SourceMetadataScannerState.BeanCandidate candidate = request.candidate();
      SemanticCallFacts.Certainty certainty = request.certainty();
      String registryMetadata = request.registryMetadata();
      int candidateCount = request.candidateCount();
      AnalysisContext.BindingCandidateMetadata candidateMetadata = request.candidateMetadata();
      AnalysisContext.ResolvedBindingMetadata binding = request.binding();
      List<AnalysisContext.ResolvedBindingMetadata> bindingRows = request.bindingRows();
      Integer parameterIndex = request.parameterIndex();
      SourceMetadataScanner scanner = request.scanner();
      boolean legacyIdAllowed = request.legacyIdAllowed();
      String limitation = request.limitation();
      String owner = injection.ownerType();
      String target = candidate == null ? parameter.type() + "#<unresolved-bean>" : candidate.target();
      String callerPrefix = model.framework == AnalysisContext.Framework.QUARKUS ? "quarkus" : "spring";
      String id = model.injectionFactId(scanner, injection, parameter, candidate, legacyIdAllowed);
      String displayedQualifiers = String.join(",", model.displayQualifiers(
          model.mergeQualifiers(injection.qualifiers(), parameter.qualifiers())));
      List<SemanticCallFacts.Evidence> evidence = new ArrayList<>();
      evidence.add(new SemanticCallFacts.Evidence(
          model.framework == AnalysisContext.Framework.QUARKUS ? "injection_point" : "constructor_injection",
          injection.file().displayPath(),
          List.of(owner + "#" + injection.member() + "(" + parameter.type() + ")"),
          injection.line(),
          // PMD-forced extraction (NPathComplexity on injectionFact):
          // behavior-identical site-attribute construction.
          injectionSiteAttributes(
              injection, parameter, parameterIndex, displayedQualifiers,
              request.typeShape(), request.competitorQualifierDeclined())));
      if (candidate != null) {
        evidence.add(candidateEvidence(model, scanner, candidate, candidateCount, registryMetadata,
            candidateMetadata, binding));
      }
      String providerFactId = candidate == null
          ? null
          : model.unambiguousInjectionProviderFactId(context, scanner, candidate, bindingRows);
      SemanticCallFacts.Fact fact = SemanticCallFacts.Fact.framework(
          id,
          context,
          new SemanticCallFacts.Fact.FrameworkInput(
              callerPrefix + ":injection:" + owner + "#" + injection.member()
                  + "(" + parameter.type() + ")",
              target,
              "dependency_injection",
              certainty,
              model.framework == AnalysisContext.Framework.QUARKUS
                  ? "quarkus-unique-cdi-bean"
                  : "spring-unique-component-bean",
              evidence,
              limitation));
      return fact.withFrameworkDetails(
          "resolved_bean_binding",
          certainty == SemanticCallFacts.Certainty.DEFINITE
              ? "container_selected_candidate"
              : "potential_container_match",
          "not_evidence_of_absence",
          null,
          providerFactId);
    }

    /**
     * The injection-point evidence attributes: the four site facts, the
     * qualifier decline's fail-closed evidence under its own keys
     * (issue #197 slice 1), the hidden-competitor cap's visibility
     * (CodeRabbit CR-1 — the certainty drop is explainable, not
     * silent), and the shape-authority visibility (issue #210): the
     * requested identity's divergence from the textual ladder and the
     * newly-dropped binding-row ambiguity ride plain fact attributes —
     * never JavacAbstentionEvidence (the shape is an ANSWER) and never
     * scan.diagnostics() (scan-global blast radius). Extracted from
     * {@code injectionFact} for NPathComplexity; behavior-identical.
     */
    private static Map<String, String> injectionSiteAttributes(
        SourceMetadataScannerState.InjectionPoint injection,
        SourceMetadataScannerState.Parameter parameter,
        Integer parameterIndex,
        String displayedQualifiers,
        TypeShapeAuthority typeShape,
        boolean competitorQualifierDeclined) {
      Map<String, String> siteAttributes = new java.util.LinkedHashMap<>();
      siteAttributes.put("parameter", parameter.type());
      siteAttributes.put("parameterIndex", parameterIndex == null ? "" : parameterIndex.toString());
      siteAttributes.put("injectionKind", injection.kind());
      siteAttributes.put("qualifiers", displayedQualifiers);
      siteAttributes.putAll(injection.qualifierAbstention().qualifierAttributes());
      if (competitorQualifierDeclined) {
        siteAttributes.put("javacCompetitorQualifierDeclined", "true");
      }
      if (typeShape.divergent()) {
        siteAttributes.put("javacTypeShapeDivergence", "true");
        siteAttributes.put("javacTypeShape", typeShape.shape());
      }
      if (typeShape.bindingRowTypeAmbiguous()) {
        siteAttributes.put("javacBindingRowTypeAmbiguous", "true");
      }
      return siteAttributes;
    }

    private static SemanticCallFacts.Evidence candidateEvidence(
        BoundedFrameworkModel model,
        SourceMetadataScanner scanner,
        SourceMetadataScannerState.BeanCandidate candidate,
        int candidateCount,
        String registryMetadata,
        AnalysisContext.BindingCandidateMetadata candidateMetadata,
        AnalysisContext.ResolvedBindingMetadata binding) {
      Map<String, String> attributes = new HashMap<>();
      attributes.put("candidateCount", Integer.toString(candidateCount));
      attributes.put("registryMetadata", registryMetadata);
      attributes.put("candidateId", candidate.candidateId());
      attributes.put("candidateType", candidate.candidateType());
      attributes.put("producer", Boolean.toString(candidate.producer()));
      attributes.put("qualifiers", String.join(",", candidate.qualifiers()));
      attributes.put("profiles", String.join(",", candidate.profiles()));
      attributes.put("conditions", String.join(",", candidate.conditions()));
      // Issue #197 slice 1: the candidate-side qualifier decline is
      // fail-closed (empty qualifiers) and visible under its own keys —
      // class-level candidates are not producers, so this sits outside
      // the producer gate.
      attributes.putAll(candidate.qualifierAbstention().qualifierAttributes());
      // Issue #202 slice 2: the values declines are fail-closed (empty
      // values) and visible under their own per-kind keys.
      attributes.putAll(candidate.profileAbstention().profileAttributes());
      attributes.putAll(candidate.conditionAbstention().conditionAttributes());
      // #268: the trust-and-mark markers — VISIBILITY-ONLY, never the
      // fail-closed fields, so the #202 caps at certainty:469-473 are
      // untouched (the migration changes IDENTITY, not the ladder).
      attributes.putAll(candidate.profileWildcard().profileWildcardAttributes());
      attributes.putAll(candidate.conditionWildcard().conditionWildcardAttributes());
      if (candidate.producer()) {
        JavacDescriptorOutcome descriptor = model.producerDescriptor(scanner, candidate);
        descriptor.descriptor()
            .ifPresent(value -> attributes.put("targetDescriptor", value));
        // Issue #62: the producer method's correlation abstention (seam A)
        // and the mirror decline (seam C) ride the bean_candidate
        // evidence under their own keys — both lookups can decline for
        // the same candidate, and neither ever enters scan.diagnostics().
        descriptor.mergeAbstentionsInto(attributes);
        attributes.putAll(candidate.producerTypeAbstention().producerTypeAttributes());
        if (candidate.mirrorAbstention().present()) {
          attributes.put("javacMirrorAbstention", candidate.mirrorAbstention().code());
          attributes.put("javacMirrorAbstentionMember",
              candidate.mirrorAbstention().member());
        }
      }
      addCandidateMetadata(attributes, candidateMetadata);
      addBindingMetadata(attributes, binding);
      List<String> symbols = new ArrayList<>(
          scanner.sourceAnnotations(candidate, model.framework));
      symbols.add("candidate=" + candidate.candidateType());
      return new SemanticCallFacts.Evidence(
          "bean_candidate",
          candidate.file().displayPath(),
          symbols,
          null,
          attributes);
    }

    private static void addCandidateMetadata(
        Map<String, String> attributes, AnalysisContext.BindingCandidateMetadata metadata) {
      if (metadata == null) {
        return;
      }
      attributes.put("candidateMetadataId", metadata.candidateId());
      attributes.put("candidateMetadataActive", String.valueOf(metadata.active()));
      attributes.put("candidateMetadataAlternative", Boolean.toString(metadata.alternative()));
      attributes.put("candidateMetadataPrimary", Boolean.toString(metadata.primary()));
    }

    private static void addBindingMetadata(
        Map<String, String> attributes, AnalysisContext.ResolvedBindingMetadata binding) {
      if (binding == null) {
        return;
      }
      attributes.put("bindingMetadataId", binding.bindingId());
      attributes.put("bindingSelected", String.valueOf(binding.selected()));
      attributes.put("bindingActive", String.valueOf(binding.active()));
      if (binding.selectionReason() != null) {
        attributes.put("selectionReason", binding.selectionReason());
      }
    }
  }

  private static final class ProxyScanning {
    private ProxyScanning() {}

    private static List<SemanticCallFacts.Fact> proxyFacts(
        BoundedFrameworkModel model,
        AnalysisContext context,
        SourceMetadataScanner scanner) {
      List<SemanticCallFacts.Fact> facts = new ArrayList<>();
      String metadataId = model.framework == AnalysisContext.Framework.QUARKUS
          ? "quarkus-cdi-annotations"
          : "spring-aop-advisor-metadata";
      List<SourceMetadataScannerState.BeanCandidate> owners = scanner.beanCandidates(model.framework);
      for (SourceMetadataScannerState.ProxyTarget target : scanner.proxyTargets(model.framework)) {
        SemanticCallFacts.Fact fact = proxyFact(model, context, scanner, metadataId, owners, target);
        if (fact != null) {
          facts.add(fact);
        }
      }
      return facts;
    }

    private static SemanticCallFacts.Fact proxyFact(
        BoundedFrameworkModel model,
        AnalysisContext context,
        SourceMetadataScanner scanner,
        String metadataId,
        List<SourceMetadataScannerState.BeanCandidate> owners,
        SourceMetadataScannerState.ProxyTarget target) {
      String sourceMetadata = model.framework == AnalysisContext.Framework.QUARKUS
          ? "quarkus-cdi-annotations"
          : "spring-bean-annotations";
      SourceMetadataScannerState.BeanCandidate beanOwner = owners.stream()
          .filter(candidate -> !candidate.producer())
          .filter(candidate -> candidate.file().typeName().equals(target.file().typeName()))
          .findFirst()
          .orElse(null);
      if (inactiveOwner(model, context, scanner, beanOwner)) {
        return null;
      }
      List<AnalysisContext.ProxyTargetMetadata> metadataRows =
          model.matchingProxyMetadata(context, scanner, target);
      boolean exactMetadataTarget = metadataRows.stream().anyMatch(row ->
          row.active() == Boolean.TRUE && row.selected() == Boolean.TRUE
              && !model.descriptorlessProxyRowAmbiguous(scanner, target, row));
      if (skipNonNormalQuarkusTarget(model, target, exactMetadataTarget)
          || allMetadataRowsInactive(metadataRows)) {
        return null;
      }
      List<AnalysisContext.ProxyTargetMetadata> activeRows = metadataRows.stream()
          .filter(row -> row.active() != Boolean.FALSE)
          .filter(row -> row.selected() != Boolean.FALSE)
          .toList();
      boolean exact = exactTarget(model, scanner, target, activeRows);
      boolean profileUnknown = proxyProfileUnknown(model, context, scanner, beanOwner);
      SemanticCallFacts.Certainty certainty = profileUnknown || !context.metadataObserved(sourceMetadata)
          ? SemanticCallFacts.Certainty.UNRESOLVED
          : exact ? SemanticCallFacts.Certainty.DEFINITE : SemanticCallFacts.Certainty.POSSIBLE;
      AnalysisContext.ProxyTargetMetadata metadata = activeRows.stream().findFirst().orElse(null);
      String owner = target.file().typeName();
      String prefix = model.framework == AnalysisContext.Framework.QUARKUS
          ? "quarkus:arc-client-proxy:" : "spring:aop-proxy:";
      String rule = proxyRule(model, exact);
      JavacDescriptorOutcome descriptor = model.methodDescriptor(scanner, target);
      Map<String, String> attributes = new HashMap<>(model.proxyAttributes(
          metadataId, target, metadata, descriptor.descriptor().orElse(null)));
      // Issue #62: the descriptor member's javac abstention rides the
      // proxy fact's evidence (never scan.diagnostics()).
      descriptor.mergeAbstentionsInto(attributes);
      // Issue #202 slice 2: the bean owner's values decline rides the
      // proxy fact's evidence under its own keys (the #62 channel
      // shape — explainable, never a scan-global diagnostic).
      attributes.putAll(ownerProfileAbstention(beanOwner).profileAttributes());
      SemanticCallFacts.Evidence evidence = new SemanticCallFacts.Evidence(
          model.framework == AnalysisContext.Framework.QUARKUS ? "bean_scope" : "advisor_annotation",
          target.file().displayPath(),
          proxySymbols(model, scanner, target),
          target.method().line(),
          attributes);
      SemanticCallFacts.Fact fact = SemanticCallFacts.Fact.framework(
          model.proxyFactId(scanner, target),
          context,
          new SemanticCallFacts.Fact.FrameworkInput(
              prefix + owner,
              owner + "#" + target.method().name(),
              "proxy_dispatch",
              certainty,
              rule,
              List.of(evidence),
              proxyLimitation(model, exact)));
      return fact.withFrameworkDetails(
          "proxy_target_dispatch",
          exact ? "framework_proxy_selected_target" : "potential_framework_proxy_target",
          "not_evidence_of_absence",
          null,
          model.unambiguousProxyProviderFactId(activeRows, scanner, target));
    }

    /**
     * The proxy lane's profile uncertainty (issue #202 slice 2, plan
     * review round 1 finding 1): the lane computes certainty from
     * profileSelectionUnknown INDEPENDENTLY of the injection ladder —
     * the emptied profile list of a values-declined bean owner would
     * dispel that uncertainty and could grant a fabricated DEFINITE
     * proxy_dispatch, so the profile decline caps here too (conditions
     * drive no proxy-lane uncertainty).
     */
    private static boolean proxyProfileUnknown(
        BoundedFrameworkModel model,
        AnalysisContext context,
        SourceMetadataScanner scanner,
        SourceMetadataScannerState.BeanCandidate owner) {
      if (owner == null) {
        return false;
      }
      return model.profileSelectionUnknown(context, scanner, owner)
          || owner.profileAbstention().present();
    }

    /** The bean owner's profile abstention, NONE without an owner. */
    private static JavacAbstentionEvidence ownerProfileAbstention(
        SourceMetadataScannerState.BeanCandidate owner) {
      return owner == null ? JavacAbstentionEvidence.NONE : owner.profileAbstention();
    }

    private static boolean inactiveOwner(
        BoundedFrameworkModel model,
        AnalysisContext context,
        SourceMetadataScanner scanner,
        SourceMetadataScannerState.BeanCandidate owner) {
      return owner != null
          && (model.profileMatches(owner.profiles()) == Boolean.FALSE
              || model.candidateMetadataActive(context, scanner, owner) == Boolean.FALSE);
    }

    private static boolean skipNonNormalQuarkusTarget(
        BoundedFrameworkModel model,
        SourceMetadataScannerState.ProxyTarget target,
        boolean exactMetadataTarget) {
      return model.framework == AnalysisContext.Framework.QUARKUS
          && !target.normalScoped() && !exactMetadataTarget;
    }

    private static boolean allMetadataRowsInactive(
        List<AnalysisContext.ProxyTargetMetadata> rows) {
      return !rows.isEmpty() && rows.stream().allMatch(row ->
          row.active() == Boolean.FALSE || row.selected() == Boolean.FALSE);
    }

    private static boolean exactTarget(
        BoundedFrameworkModel model,
        SourceMetadataScanner scanner,
        SourceMetadataScannerState.ProxyTarget target,
        List<AnalysisContext.ProxyTargetMetadata> rows) {
      return rows.size() == 1
          && rows.get(0).selected() == Boolean.TRUE
          && rows.get(0).active() == Boolean.TRUE
          && !model.descriptorlessProxyRowAmbiguous(scanner, target, rows.get(0));
    }

    private static List<String> proxySymbols(
        BoundedFrameworkModel model,
        SourceMetadataScanner scanner,
        SourceMetadataScannerState.ProxyTarget target) {
      List<String> symbols = new ArrayList<>(scanner.sourceAnnotations(target, model.framework));
      symbols.add(target.method().name());
      return symbols;
    }

    private static String proxyRule(BoundedFrameworkModel model, boolean exact) {
      if (model.framework == AnalysisContext.Framework.QUARKUS) {
        return exact ? "quarkus-metadata-proxy-target" : "quarkus-generated-client-proxy";
      }
      return exact ? "spring-metadata-proxy-target" : "spring-aop-proxy-target";
    }

    private static String proxyLimitation(BoundedFrameworkModel model, boolean exact) {
      if (exact) {
        return null;
      }
      return model.framework == AnalysisContext.Framework.QUARKUS
          ? "Arc-generated proxy and interceptor order are not captured by the adapter."
          : "The selected proxy strategy and interceptor ordering are not captured by the adapter.";
    }
  }

  /**
   * The shape-authority visibility carrier (issue #210, PLAN-210
   * §3.4/§3.4a): the requested identity's divergence from the textual
   * ladder (javac DISPROVED a non-null textual raw), the javac-proven
   * shape itself, and the newly-dropped binding-row ambiguity. Plain
   * fact attributes and limitation arms — never
   * {@code JavacAbstentionEvidence} (the shape is an ANSWER, not an
   * abstention) and never {@code scan.diagnostics()} (scan-global
   * blast radius).
   */
  private record TypeShapeAuthority(
      boolean divergent,
      String shape,
      boolean bindingRowTypeAmbiguous) {

    static final TypeShapeAuthority NONE =
        new TypeShapeAuthority(false, null, false);

    static TypeShapeAuthority divergence(String shape) {
      return new TypeShapeAuthority(true, shape, false);
    }

    /** Reports whether the generic-identity cap applies (§3.4). */
    boolean genericIdentityUnproven(String requestedType) {
      return divergent && hasGenericArguments(requestedType);
    }
  }

  /** Named inputs for one emitted injection fact, avoiding positional arguments. */
  private record InjectionFactRequest(
      AnalysisContext context,
      SourceMetadataScannerState.InjectionPoint injection,
      SourceMetadataScannerState.Parameter parameter,
      SourceMetadataScannerState.BeanCandidate candidate,
      SemanticCallFacts.Certainty certainty,
      String registryMetadata,
      int candidateCount,
      AnalysisContext.BindingCandidateMetadata candidateMetadata,
      AnalysisContext.ResolvedBindingMetadata binding,
      List<AnalysisContext.ResolvedBindingMetadata> bindingRows,
      Integer parameterIndex,
      SourceMetadataScanner scanner,
      boolean legacyIdAllowed,
      String limitation,
      TypeShapeAuthority typeShape,
      boolean competitorQualifierDeclined) {}

  /** Enriches the provider graph with framework-owned facts without replacing it. */
  @Override
  public final List<SemanticCallFacts.Fact> enrich(AnalysisContext context, AnalysisGraph graph) {
    return enrich(context, graph, null);
  }

  /**
   * Issue #237 item C: the shared-walk seam. A non-null scanner is the
   * enrich run's ONE walk (the adapter threads the same instance it
   * derived the diagnostics from, so framework facts and diagnostics
   * read the same root-state snapshot). A null scanner keeps the
   * pre-#237 construct-fresh behavior — the public-interface entry
   * point and the non-BoundedFrameworkModel implementors' path. The
   * framework guard applies identically on both entries.
   */
  List<SemanticCallFacts.Fact> enrich(
      AnalysisContext context, AnalysisGraph graph, SourceMetadataScanner sharedScanner) {
    if (context.framework() != framework) {
      throw new IllegalArgumentException(
          "framework model " + framework.id() + " cannot analyze " + context.framework().id());
    }
    SourceMetadataScanner scanner = sharedScanner != null
        ? sharedScanner : new SourceMetadataScanner(context);
    List<SemanticCallFacts.Fact> facts = new ArrayList<>();
    facts.addAll(routeFacts(context, scanner));
    facts.addAll(injectionFacts(context, scanner));
    facts.addAll(proxyFacts(context, scanner));
    facts.addAll(generatedFacts(context, scanner));
    facts.addAll(dynamicProxyFacts(context, scanner));
    facts.addAll(entrypointFacts(context, scanner));
    if (framework == AnalysisContext.Framework.SPRING_BOOT) {
      facts.addAll(springRepositoryFacts(context, scanner));
      facts.addAll(springLifecycleFacts(context, scanner));
    }
    return List.copyOf(facts);
  }
  private List<SemanticCallFacts.Fact> injectionFacts(
      AnalysisContext context, SourceMetadataScanner scanner) {
    return InjectionScanning.injectionFacts(this, context, scanner);
  }

  private SemanticCallFacts.Fact injectionFact(InjectionFactRequest request) {
    return InjectionScanning.injectionFact(this, request);
  }
  private List<SemanticCallFacts.Fact> proxyFacts(
      AnalysisContext context, SourceMetadataScanner scanner) {
    return ProxyScanning.proxyFacts(this, context, scanner);
  }
}
