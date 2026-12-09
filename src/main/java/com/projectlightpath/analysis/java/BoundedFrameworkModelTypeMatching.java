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
abstract class BoundedFrameworkModelTypeMatching extends BoundedFrameworkModelMetadataMatching implements FrameworkModel {

  BoundedFrameworkModelTypeMatching(AnalysisContext.Framework framework) {
    super(framework);
  }


  /** Tests qualified injection types, producer generic arguments, and contracts. */
  boolean matches(
      AnalysisContext context,
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile injectionFile,
      String requestedType,
      SourceMetadataScannerState.BeanCandidate candidate,
      Optional<String> requestedShape) {
    Boolean directCompatibility = directTypeCompatibility(
        scanner, injectionFile, requestedType, candidate, requestedShape);
    if (directCompatibility == Boolean.TRUE) {
      return true;
    }
    if (directCompatibility == null) {
      return contractMatches(
          context, scanner, injectionFile, requestedType, candidate, requestedShape,
          false);
    }
    return directTypesHaveDifferentRawTypes(
            scanner, injectionFile, requestedType, candidate, requestedShape)
        && contractMatches(
            context, scanner, injectionFile, requestedType, candidate, requestedShape,
            false);
  }

  /** Returns whether source and metadata establish a type match strongly enough for definiteness. */
  boolean typeMatchCertain(
      AnalysisContext context,
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile injectionFile,
      String requestedType,
      SourceMetadataScannerState.BeanCandidate candidate,
      Optional<String> requestedShape) {
    Boolean directCompatibility = directTypeCompatibility(
        scanner, injectionFile, requestedType, candidate, requestedShape);
    if (directCompatibility == Boolean.TRUE) {
      return true;
    }
    if (candidate.producer() && candidate.candidateType().isBlank()) {
      return false;
    }
    return directCompatibility == Boolean.FALSE
        && directTypesHaveDifferentRawTypes(
            scanner, injectionFile, requestedType, candidate, requestedShape)
        && contractMatches(
            context, scanner, injectionFile, requestedType, candidate, requestedShape,
            true);
  }

  /** Matches source and metadata contracts without using an ambiguous package suffix. */
  boolean contractMatches(
      AnalysisContext context,
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile injectionFile,
      String requestedType,
      SourceMetadataScannerState.BeanCandidate candidate,
      Optional<String> requestedShape,
      boolean forCertainty) {
    // Issue #210 (PLAN-210 §3.2): the requested identity answers by the
    // javac-proven shape (generics-gated); the textual canonical fills
    // the vacuum and serves generic-retaining questions.
    Optional<String> requested = requestedIdentity(
        requestedType, injectionFile, scanner, requestedShape);
    if (requested.isEmpty()) {
      // The textual-vacuum path (the requested shape is absent or the
      // request is generic with an unresolvable canonical — under
      // PLAN-210 §3.2 a present non-generic shape always fills the
      // request, so the shape-based sourceContract arm below is
      // unreachable from here). CodeRabbit 4724438561: the vacuum path
      // still runs the ASSOCIATED-ROW contract arm the textual path
      // runs (a scanned producer whose binding row declares the
      // requested contract stays in the match set, so a competitor is
      // never hidden and an unopposed DEFINITE is never emitted).
      // CodeRabbit 4724642492: forCertainty separates the two roles —
      // the eligibility role keeps the simple-name fallback (a potential
      // competitor is retained), while the CERTAINTY role requires the
      // row contract to RESOLVE to the shape (an unresolved contract
      // must never prove a match).
      return associatedContractMatches(
          context, scanner, requestedType, requestedShape, candidate,
          forCertainty);
    }
    // CodeRabbit CR-2 (PR #215): when BOTH sides are javac-proven (the
    // candidate's supertype shapes and the requested shape) and the
    // request is non-generic, the SHAPES decide the source-contract
    // identity — the textual contract spellings resolve without static
    // imports (TextLayer06) and can mis-bind a simple name to the
    // same-package type, accepting an incompatible candidate under a
    // shape-proven request. An ABSENT requested shape keeps the
    // CodeRabbit 4724438566 decline: the unverified textual identity
    // must not match the candidate's supertype shapes, and the textual
    // contract ladder answers (producers, declines, error-shaped
    // chains). An EMPTY supertype list is a DECLINE too, not a proof
    // of nothing: error-tolerant indexing publishes the empty list for
    // an unresolvable supertype chain (the omission-is-conservative
    // design, JavacSourceSymbolIndex.supertypes) and a healthy
    // no-interface candidate publishes it legitimately — neither can
    // override the textual contract ladder. The metadata-contract arm
    // below is independent (row spellings resolve on their own ladder)
    // and unchanged.
    // An implicitly-omitted supertype (Object, Annotation) also skips
    // the shape comparison: the omission is unconditional, so a
    // candidate mixing an omitted and a published supertype publishes
    // an INCOMPLETE list, and a veto there would selectively hide the
    // candidates whose true supertype is the omitted one (CR-2
    // follow-up round, finding 2; cell 14).
    boolean sourceContract;
    Optional<List<String>> contractShapes =
        hasGenericArguments(requestedType) || requestedShape.isEmpty()
            || JavacSourceSymbolIndex.isImplicitSupertype(
                requestedShape.orElseThrow())
            ? Optional.empty()
            : JavacInjectionTypeShapes.of(scanner).contractShapes(candidate)
                .filter(shapes -> !shapes.isEmpty());
    if (contractShapes.isPresent()) {
      sourceContract = requested.isPresent()
          && contractShapes.orElseThrow().contains(requested.orElseThrow());
    } else {
      sourceContract = candidate.contracts().stream()
          .anyMatch(contract -> contractMatchesType(
              requestedType, requested, contract, candidate.file(), scanner));
    }
    boolean metadataContract = matchingCandidateMetadata(context, scanner, candidate).stream()
        .flatMap(row -> row.contracts().stream())
        .anyMatch(contract -> contractMatchesType(
            requestedType, requested, contract, candidate.file(), scanner));
    // The source-contract identity arm runs first (shape-based when
    // both sides are proven, textual otherwise), then the independent
    // metadata-contract arm; the associated-row arm runs when the shape
    // is the SOLE authority for the requested identity (§3.3) — a
    // competitor is never hidden behind the flip; the forCertainty
    // split above governs it identically.
    boolean soleAuthority = shapeSoleAuthority(
        requestedType, injectionFile, scanner, requestedShape);
    return sourceContract || metadataContract
        || (soleAuthority && associatedContractMatches(
            context, scanner, requestedType, requestedShape, candidate,
            forCertainty));
  }

  /**
   * The associated-row contract arm for the vacuum path (CodeRabbit
   * 4724438561): the candidate's binding rows' contract spellings
   * compared against the requested shape through the SAME row-spelling
   * policy as the metadata-only arm — the textual path counts these
   * rows, so the vacuum repair must too.
   */
  private boolean associatedContractMatches(
      AnalysisContext context,
      SourceMetadataScanner scanner,
      String requestedType,
      Optional<String> requestedShape,
      SourceMetadataScannerState.BeanCandidate candidate,
      boolean forCertainty) {
    if (hasGenericArguments(requestedType) || requestedShape.isEmpty()) {
      return false;
    }
    return matchingCandidateMetadata(context, scanner, candidate).stream()
        .flatMap(row -> row.contracts().stream())
        .anyMatch(contract -> BoundedFrameworkModelMetadataState
            .erasedRawContractEquals(scanner, candidate.file(), contract,
                requestedShape.get(), !forCertainty));
  }

  // Issue #61's indexContract disjunct is REMOVED (CodeRabbit CR-2,
  // PR #215): under the §3.2 shape-primary requested identity its
  // comparison — the candidate's direct supertype shapes contain the
  // requested raw — is exactly the shape-based sourceContract arm
  // above whenever it fires (both shapes present, non-generic), and
  // false whenever it does not (a declined or generic requested shape,
  // a declined lookup or producer candidate publishing no contract
  // shapes). The 4724438566 absent-shape decline is preserved by the
  // arm's own gate.
  /** Compares generic contract arguments whenever either side provides them. */
  private static boolean contractMatchesType(
      String requestedType,
      Optional<String> requested,
      String contract,
      SourceMetadataScannerState.SourceFile contractFile,
      SourceMetadataScanner scanner) {
    if (!hasGenericArguments(requestedType)) {
      Optional<String> candidateRaw = canonicalType(
          eraseGenericArguments(contract), contractFile, scanner);
      return candidateRaw.isPresent() && candidateRaw.get().equals(requested.get());
    }
    Optional<String> candidate = canonicalType(contract, contractFile, scanner);
    if (candidate.isEmpty()) {
      return false;
    }
    return hasGenericArguments(contract) && candidate.get().equals(requested.get());
  }
}
