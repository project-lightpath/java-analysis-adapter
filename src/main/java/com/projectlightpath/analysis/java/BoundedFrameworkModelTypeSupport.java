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
abstract class BoundedFrameworkModelTypeSupport extends BoundedFrameworkModelTypeParsing implements FrameworkModel {

  BoundedFrameworkModelTypeSupport(AnalysisContext.Framework framework) {
    super(framework);
  }


  /** Matches full metadata names, falling back to simple names only when unqualified. */
  static boolean metadataTypeMatches(
      SourceMetadataScanner scanner,
      String metadataType,
      String sourceType) {
    if (metadataType == null || sourceType == null) {
      return false;
    }
    String normalizedMetadata = eraseGenericArguments(metadataType).trim();
    String normalizedSource = eraseGenericArguments(sourceType).trim();
    return normalizedMetadata.equals(normalizedSource)
        || (!normalizedMetadata.contains(".")
            && normalizedMetadata.equals(simpleName(normalizedSource))
            && scanner.declaredTypeNames().stream()
                .filter(type -> simpleName(type).equalsIgnoreCase(normalizedMetadata))
                .count() <= 1);
  }

  /** Matches constructor aliases and optional member metadata. */
  static boolean memberMatches(String rowMember, String member) {
    return rowMember == null || rowMember.isBlank() || rowMember.equals(member)
        || (rowMember.equals("constructor") && member.equals("<init>"));
  }

  /**
   * The erased raw resolution with the javac-shape-primary ladder (issue
   * #210, PLAN-210 §3.1): the index shape answers when javac proved one;
   * the textual resolution fills the VACUUM only. Package-private: the
   * C4/C5 disjuncts in TypeMatching and MetadataState share this ONE
   * ladder policy (review round 1, finding 5).
   */
  static Optional<String> erasedRaw(
      String spelling,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScanner scanner,
      java.util.function.Supplier<Optional<String>> shape) {
    Optional<String> index = shape.get();
    if (index.isPresent()) {
      return index;
    }
    return textualErasedRaw(spelling, file, scanner);
  }

  /**
   * The TEXTUAL erased raw resolution — the pre-#210 ladder's own arm,
   * package-private for the divergence predicates and the §3.4a
   * newly-dropped row detection (both compare against what the textual
   * ladder would have answered).
   */
  static Optional<String> textualErasedRaw(
      String spelling,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScanner scanner) {
    return canonicalType(eraseGenericArguments(spelling), file, scanner);
  }

  /**
   * The requested identity under the shape-primary ladder (PLAN-210
   * §3.2): a non-generic request answers by the javac-proven shape; a
   * generic-retaining request keeps the textual canonical (the shapes
   * are erased and must not answer a generic-retaining question — the
   * PLAN-61 §3.4 generics gate, preserved).
   */
  static Optional<String> requestedIdentity(
      String requestedType,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScanner scanner,
      Optional<String> requestedShape) {
    if (!hasGenericArguments(requestedType) && requestedShape.isPresent()) {
      return requestedShape;
    }
    return canonicalType(requestedType, file, scanner);
  }

  /**
   * The sole-authority condition (PLAN-210 §3.3): the shape is the ONLY
   * authority for the requested identity — the textual erased raw is
   * EMPTY (a vacuum the shape filled; the pre-#210 vacuum path already
   * ran the associated-row arm there) or DIVERGENT (the shape overrode
   * a wrong textual raw). Generics-gated like the vacuum-path arm it
   * extends. Where the textual raw AGREES with the shape, the
   * non-vacuum path is byte-identical to the pre-#210 ladder.
   */
  static boolean shapeSoleAuthority(
      String requestedType,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScanner scanner,
      Optional<String> requestedShape) {
    if (requestedShape.isEmpty() || hasGenericArguments(requestedType)) {
      return false;
    }
    return textualErasedRaw(requestedType, file, scanner)
        .map(raw -> !raw.equals(requestedShape.get()))
        .orElse(true);
  }

  /**
   * The identity-divergence predicate (PLAN-210 §3.4): javac DISPROVED a
   * non-null textual erased raw — the textual raw is PRESENT and unequal
   * to the shape. A vacuum is NOT a divergence (the shape filled it;
   * javac disproved nothing), so the empty case is excluded explicitly.
   * Not generics-gated: the §3.4 generic-identity cap fires exactly when
   * a generic-retaining request sits on a divergent raw.
   */
  static boolean identityDivergent(
      String requestedType,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScanner scanner,
      Optional<String> requestedShape) {
    if (requestedShape.isEmpty()) {
      return false;
    }
    return textualErasedRaw(requestedType, file, scanner)
        .map(raw -> !raw.equals(requestedShape.get()))
        .orElse(false);
  }

  /**
   * The PRE-#210 textual {@code injectionTypesMatch} (PLAN-210 §3.4a):
   * the row-type comparison the binding filter ran before the flip —
   * the source side is the textual raw with the shape filling VACUUMS
   * ({@code textual.or(shape)}), exactly the pre-#210
   * {@code erasedRaw}. Package-private for the newly-dropped row
   * detection — a row that passed THIS filter and fails the shape-first
   * one was in HEAD's {@code bindingRows}, and dropping it changes its
   * selection state. A replica without the shape arm would classify
   * vacuum-site rows through the loose simple-name fallback and
   * fabricate ambiguity where the flip changed nothing (implementation
   * review round 1, finding 1; cell 11).
   */
  static boolean textualInjectionTypesMatch(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile sourceFile,
      String metadataType,
      String sourceType,
      Optional<String> requestedShape) {
    return rowTypeComparison(
        scanner, sourceFile, metadataType, sourceType,
        textualErasedRaw(sourceType, sourceFile, scanner)
            .or(() -> requestedShape));
  }

  /**
   * One row-type comparison over an explicit source-side raw (CPD: the
   * shape-first filter and its pre-#210 replica share this body; only
   * the source raw's ladder differs).
   */
  private static boolean rowTypeComparison(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile sourceFile,
      String metadataType,
      String sourceType,
      Optional<String> sourceRaw) {
    boolean bothGeneric = hasGenericArguments(metadataType) && hasGenericArguments(sourceType);
    if (bothGeneric) {
      Optional<String> metadata = canonicalType(metadataType, sourceFile, scanner);
      Optional<String> source = canonicalType(sourceType, sourceFile, scanner);
      return metadata.isPresent() && source.isPresent() && metadata.get().equals(source.get());
    }
    Optional<String> metadataRaw = canonicalType(
        eraseGenericArguments(metadataType), sourceFile, scanner);
    if (metadataRaw.isPresent() && sourceRaw.isPresent()) {
      return metadataRaw.get().equals(sourceRaw.get());
    }
    return metadataTypeMatches(scanner, metadataType, sourceType);
  }

  /** Compares erased raw types before checking known generic arguments. */
  static Boolean directTypeCompatibility(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile injectionFile,
      String requestedType,
      SourceMetadataScannerState.BeanCandidate candidate,
      Optional<String> requestedShape) {
    if (candidate.producer() && candidate.candidateType().isBlank()) {
      return null;
    }
    String candidateType = candidate.producer()
        ? candidate.producerSignature()
        : candidate.candidateType();
    if (candidateType == null || candidateType.isBlank()) {
      return null;
    }
    Optional<String> requestedRaw = erasedRaw(
        requestedType, injectionFile, scanner, () -> requestedShape);
    Optional<String> candidateShape = JavacInjectionTypeShapes.of(scanner)
        .candidateShape(candidate);
    Optional<String> candidateRaw = erasedRaw(
        candidateType, candidate.file(), scanner, () -> candidateShape);
    if (requestedRaw.isEmpty() || candidateRaw.isEmpty()) {
      return null;
    }
    if (!requestedRaw.get().equals(candidateRaw.get())) {
      return Boolean.FALSE;
    }
    if (!hasGenericArguments(requestedType)) {
      return Boolean.TRUE;
    }
    if (!candidate.producer() || !hasGenericArguments(candidate.producerSignature())) {
      return null;
    }
    // PMD-forced extraction (CyclomaticComplexity after the CodeRabbit
    // CR-1 guard): behavior-identical generic tail.
    return genericArgumentsCompatible(
        scanner, injectionFile, requestedType, candidate,
        candidateType, candidateShape);
  }

  /**
   * The producer generic tail of {@code directTypeCompatibility}: the
   * full canonical comparison, guarded by the CR-1 disproven-raw check.
   */
  private static Boolean genericArgumentsCompatible(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile injectionFile,
      String requestedType,
      SourceMetadataScannerState.BeanCandidate candidate,
      String candidateType,
      Optional<String> candidateShape) {
    // CodeRabbit CR-1 (PR #215): when the candidate's textual raw is
    // DISPROVEN by its javac shape, the textual full identities the
    // generic tail compares are unproven — the generic comparison is
    // UNKNOWN (null), never a definite FALSE. Returning FALSE here
    // would reject the candidate without the contract arm (the raws
    // compare EQUAL through the shapes, so
    // directTypesHaveDifferentRawTypes stays false) and hide a real
    // competitor behind an unopposed DEFINITE for a clean producer.
    if (candidateRawDisproven(
            candidateType, candidate.file(), scanner, candidateShape)) {
      return null;
    }
    Optional<String> requestedCanonical = canonicalType(requestedType, injectionFile, scanner);
    Optional<String> candidateCanonical = canonicalType(
        candidate.producerSignature(), candidate.file(), scanner);
    if (requestedCanonical.isEmpty() || candidateCanonical.isEmpty()) {
      return null;
    }
    return requestedCanonical.get().equals(candidateCanonical.get());
  }

  /**
   * Whether the candidate's own javac shape DISPROVES its textual erased
   * raw (CodeRabbit CR-1): the shape is present, the textual raw is
   * present, and they differ — every textual comparison built on that
   * raw (the generic full identities) is unproven. A vacuum (textual
   * raw empty) is NOT a disproven raw. Delegates to the ONE divergence
   * predicate (the §3.3/§3.4 shared computation; CR follow-up review
   * round: two copies of the predicate are a drift surface).
   */
  private static boolean candidateRawDisproven(
      String candidateType,
      SourceMetadataScannerState.SourceFile candidateFile,
      SourceMetadataScanner scanner,
      Optional<String> candidateShape) {
    return identityDivergent(candidateType, candidateFile, scanner, candidateShape);
  }

  /** Checks whether candidate and requested types have different resolved raw types. */
  static boolean directTypesHaveDifferentRawTypes(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile injectionFile,
      String requestedType,
      SourceMetadataScannerState.BeanCandidate candidate,
      Optional<String> requestedShape) {
    if (candidate.producer() && candidate.candidateType().isBlank()) {
      return false;
    }
    String candidateType = candidate.producer()
        ? candidate.producerSignature()
        : candidate.candidateType();
    if (candidateType == null || candidateType.isBlank()) {
      return false;
    }
    Optional<String> requestedRaw = erasedRaw(
        requestedType, injectionFile, scanner, () -> requestedShape);
    Optional<String> candidateRaw = erasedRaw(
        candidateType, candidate.file(), scanner,
        () -> JavacInjectionTypeShapes.of(scanner).candidateShape(candidate));
    return requestedRaw.isPresent() && candidateRaw.isPresent()
        && !requestedRaw.get().equals(candidateRaw.get());
  }

  /** Matches resolved-binding injection types while tolerating unqualified metadata values. */
  static boolean injectionTypesMatch(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile sourceFile,
      String metadataType,
      String sourceType,
      Optional<String> requestedShape) {
    // Issue #210 (PLAN-210 §3.1): the source side is shape-first.
    return rowTypeComparison(
        scanner, sourceFile, metadataType, sourceType,
        erasedRaw(sourceType, sourceFile, scanner, () -> requestedShape));
  }
}
