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
abstract class BoundedFrameworkModelCandidateMetadata extends BoundedFrameworkModelQualifierSupport implements FrameworkModel {

  BoundedFrameworkModelCandidateMetadata(AnalysisContext.Framework framework) {
    super(framework);
  }

  /** Finds metadata rows belonging to one source candidate. */
  List<AnalysisContext.BindingCandidateMetadata> matchingCandidateMetadata(
      AnalysisContext context,
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.BeanCandidate candidate) {
    return context.bindingCandidates().stream()
        .filter(row -> candidateMetadataMatches(scanner, row, candidate))
        .toList();
  }

  /** Matches candidate identity, canonical type, declaring type, and producer method. */
  static boolean candidateMetadataMatches(
      SourceMetadataScanner scanner,
      AnalysisContext.BindingCandidateMetadata row,
      SourceMetadataScannerState.BeanCandidate candidate) {
    if (row.candidateId().equals(candidate.candidateId())) {
      return true;
    }
    if (candidate.producer() != producerMetadataRow(row)) {
      return false;
    }
    if (!metadataTypeMatches(scanner, row.candidateType(), candidate.candidateType())) {
      return false;
    }
    if (row.declaringType() != null && !row.declaringType().isBlank()
        && !metadataTypeMatches(scanner, row.declaringType(), candidate.file().typeName())) {
      return false;
    }
    if (row.producerMethod() != null && !row.producerMethod().isBlank()) {
      if (!candidate.producer() || !row.producerMethod().equals(candidate.producerMethod())) {
        return false;
      }
      return producerSignatureMatches(scanner, row, candidate);
    }
    if (row.producerSignature() != null && !row.producerSignature().isBlank()) {
      return candidate.producer() && producerSignatureMatches(scanner, row, candidate);
    }
    return !candidate.producer() || producerOverloadCount(candidate) == 1;
  }

  /** Distinguishes producer metadata from ordinary component/class registration rows. */
  static boolean producerMetadataRow(AnalysisContext.BindingCandidateMetadata row) {    return row.producerMethod() != null && !row.producerMethod().isBlank()
        || row.producerSignature() != null && !row.producerSignature().isBlank()
        || row.kind() != null && row.kind().toLowerCase(Locale.ROOT).contains("producer");
  }

  /**
   * Issue #211 D14-2 (PLAN-211 §14, the BLOCKING R1 finding, the #202
   * cap pattern): the candidate's producer-signature row match rested
   * on a descriptor the correlation DECLINED — the row match used the
   * textual ladder's rendering, which javac disproves at the shape it
   * resolved (a wrong textual rendering of one method can equal the
   * TRUE descriptor of a same-name sibling), and rows are
   * user-supplied JSON, not javac truth. An exact-selection rule
   * grounded on that match caps at UNRESOLVED. Flag-off constructs no
   * abstentions; the opt-out golden keeps its DEFINITE.
   */
  static boolean signatureRowMatchedOnTextualDescriptor(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.BeanCandidate candidate,
      List<AnalysisContext.BindingCandidateMetadata> matchedRows) {
    boolean signatureRow = matchedRows.stream().anyMatch(row ->
        row.producerSignature() != null && !row.producerSignature().isBlank());
    // Issue #211 §16 T6 (R2-F2, CodeRabbit B-69j): the
    // CONSTRUCTION-SITE truth, not the (silenceable) abstention
    // evidence — a buildFailed index silences the abstention but never
    // the fact it recorded; member-absent, no-index, and
    // render-abstain states are all instances of the one signal.
    return signatureRow
        && producerDescriptor(scanner, candidate).textuallyRendered();
  }

  /** Matches a producer metadata descriptor without conflating overloaded methods. */
  static boolean producerSignatureMatches(
      SourceMetadataScanner scanner,
      AnalysisContext.BindingCandidateMetadata row,
      SourceMetadataScannerState.BeanCandidate candidate) {
    if (row.producerSignature() == null || row.producerSignature().isBlank()) {
      return producerOverloadCount(candidate) == 1;
    }
    return producerDescriptor(scanner, candidate).descriptor()
        .map(row.producerSignature()::equals)
        .orElse(false);
  }

  /** Counts declarations sharing a producer method name for conservative fallback matching. */
  static long producerOverloadCount(SourceMetadataScannerState.BeanCandidate candidate) {
    return SourceMetadataScanner.methods(candidate.file()).stream()
        .filter(method -> method.name().equals(candidate.producerMethod()))
        .count();
  }

  /**
   * Builds a JVM descriptor only when every reference type can be
   * resolved. Issue #62: the outcome carries the correlation abstention
   * of the member the descriptor came from (visibility-only; the
   * descriptor value is unchanged — a correlated member whose binary
   * render abstains keeps the textual ladder, exactly the pre-#62
   * flatMap semantics).
   */
  static JavacDescriptorOutcome methodDescriptor(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.ProxyTarget target) {
    if (JavacSourceSymbolIndex.enabled()) {
      // Flag-on: the correlated member's index shapes render the descriptor
      // directly; a non-correlating target — or a correlated member whose
      // binary render abstains — keeps the textual ladder below.
      JavacCorrelation correlation = JavacMemberCorrelation.of(scanner)
          .correlation(target.file(),
              scanner.typeContaining(target.file(),
                  SourceMetadataScanner.declarationStart(target.file(),
                      target.method().start())),
              target.method());
      Optional<String> rendered = correlation.memberOptional()
          .flatMap(JavacShapeDescriptors::jvmDescriptorFromMember);
      if (rendered.isPresent()) {
        return new JavacDescriptorOutcome(rendered, null, null, false);
      }
      return new JavacDescriptorOutcome(
          methodDescriptor(scanner, target.file(), target.method().parameters(),
              target.method().returnType()),
          correlation.abstentionOptional().orElse(JavacAbstentionEvidence.NONE),
          null, true);
    }
    return new JavacDescriptorOutcome(
        methodDescriptor(scanner, target.file(), target.method().parameters(),
            target.method().returnType()), null, null, true);
  }

  /** Builds a JVM descriptor from one source method signature. */
  static Optional<String> methodDescriptor(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile sourceFile,
      String parameters,
      String returnType) {
    StringBuilder descriptor = new StringBuilder("(");
    for (SourceMetadataScannerState.Parameter parameter : SourceMetadataScanner.parameters(parameters)) {
      Optional<String> parameterDescriptor = jvmDescriptor(parameter.type(), sourceFile, scanner);
      if (parameterDescriptor.isEmpty()) {
        return Optional.empty();
      }
      descriptor.append(parameterDescriptor.get());
    }
    descriptor.append(')');
    Optional<String> returnDescriptor = jvmDescriptor(returnType, sourceFile, scanner);
    return returnDescriptor.map(value -> descriptor.append(value).toString());
  }

  /**
   * Builds a JVM descriptor for a source producer candidate. Issue #62:
   * the outcome carries the producer method's correlation abstention
   * (a correlated member whose binary render abstains keeps the textual
   * ladder — the pre-#62 flatMap semantics).
   */
  static JavacDescriptorOutcome producerDescriptor(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.BeanCandidate candidate) {
    if (JavacSourceSymbolIndex.enabled()) {
      // Flag-on: the correlated producer method's index shapes render the
      // descriptor directly; a non-correlating candidate — or a correlated
      // member whose binary render abstains — keeps textual.
      JavacCorrelation correlation = JavacMemberCorrelation.of(scanner)
          .producerCorrelation(candidate);
      Optional<String> rendered = correlation.memberOptional()
          .flatMap(JavacShapeDescriptors::jvmDescriptorFromMember);
      if (rendered.isPresent()) {
        return new JavacDescriptorOutcome(rendered, null, null, false);
      }
      return new JavacDescriptorOutcome(
          methodDescriptor(
              scanner,
              candidate.file(),
              candidate.producerParameters(),
              candidate.producerSignature()),
          correlation.abstentionOptional().orElse(JavacAbstentionEvidence.NONE),
          null, true);
    }
    return new JavacDescriptorOutcome(
        methodDescriptor(
            scanner,
            candidate.file(),
            candidate.producerParameters(),
            candidate.producerSignature()),
        null, null, true);
  }



  /** Resolves one Java type to a JVM descriptor without guessing unknown references. */
  static Optional<String> jvmDescriptor(
      String type,
      SourceMetadataScannerState.SourceFile sourceFile,
      SourceMetadataScanner scanner) {
    String normalized = eraseGenericArguments(type == null ? "" : type).trim();
    if (normalized.endsWith("...")) {
      normalized = normalized.substring(0, normalized.length() - 3) + "[]";
    }
    if (normalized.endsWith("[]")) {
      return jvmDescriptor(normalized.substring(0, normalized.length() - 2), sourceFile, scanner)
          .map(value -> "[" + value);
    }
    return switch (normalized) {
      case "void" -> Optional.of("V");
      case "boolean" -> Optional.of("Z");
      case "byte" -> Optional.of("B");
      case "char" -> Optional.of("C");
      case "short" -> Optional.of("S");
      case "int" -> Optional.of("I");
      case "long" -> Optional.of("J");
      case "float" -> Optional.of("F");
      case "double" -> Optional.of("D");
      case "" -> Optional.empty();
      default -> {
        String spelling = normalized;
        Optional<String> binary = scanner.resolveReferenceType(spelling, sourceFile)
            .flatMap(canonical ->
                JvmBinaryNames.binaryName(scanner, canonical, spelling, sourceFile));
        yield binary.map(value -> "L" + value.replace('.', '/') + ";");
      }
    };
  }
}
