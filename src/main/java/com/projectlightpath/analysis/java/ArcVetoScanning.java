package com.projectlightpath.analysis.java;

import java.util.Set;

/**
 * The Arc {@code @Vetoed} gate (#159 Part 2, split from
 * {@link FrameworkEntrypointScanning} after the CodeRabbit-round
 * additions made that class a PMD God Class — the
 * {@link InheritedObserverScanning} precedent).
 *
 * <p>Recognition is canonical: the jakarta spelling only (ArC 3.40.1's
 * {@code DotNames.VETOED} = jakarta.enterprise.inject.Vetoed, javap),
 * resolved by qualified spelling or single-type import — with the JLS
 * 6.4.1 member-shadow guard: an in-scope member type namesake shadows
 * the import at the declaration annotation (javac-probed for both the
 * enclosing-member and the self-member shape), making the simple
 * spelling a lookalike, not a veto.
 */
final class ArcVetoScanning {

  /**
   * The canonical `@Vetoed` spellings ArC 3.40.1 recognizes: the
   * jakarta annotation only ({@code DotNames.VETOED}, javap-verified —
   * the javax spelling is not a veto in ArC 3.x). #159 Part 2.
   */
  private static final Set<String> VETOED_CANONICAL_NAMES =
      Set.of("jakarta.enterprise.inject.Vetoed");

  /** The canonical FQN of the method-level ArC producer veto. */
  private static final Set<String> VETOED_PRODUCER_CANONICAL_NAMES =
      Set.of("io.quarkus.arc.VetoedProducer");

  /**
   * True when the declaring type carries a canonical `@Vetoed`
   * (jakarta only) on its own annotation block. Deliberately does NOT
   * model the package-level veto (a {@code package-info} class
   * annotated {@code @Vetoed}, the second arm of ArC's
   * {@code isVetoed}) — package-declaration modeling is out of scope
   * for this bounded change and the shape keeps emitting (documented
   * over-approximation, PLAN-159 P2.6).
   *
   * <p>The QUALIFIED spelling is self-identifying and always applies.
   * A SIMPLE spelling resolves through the single-type import, which
   * an in-scope member type namesake SHADOWS (JLS 6.4.1; javac-probed:
   * the member shadows at the declaration annotation for both the
   * enclosing-member and the self-member shape — "incompatible types:
   * Vetoed cannot be converted to Annotation") — such occurrences are
   * lookalikes, not vetoes (CodeRabbit round on #226, CR-2). The
   * shadow guards are the same single-level arms the
   * extends-resolution uses: file-local member declarations
   * (inherited single level), with deeper inheritance the documented
   * house residual. Package-private consumers:
   * {@link FrameworkEntrypointScanning} (the Arc bean-class shape)
   * and {@link InheritedObserverScanning} (CR-3: concrete vetoed
   * bases).
   */
  static boolean isArcVetoed(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String declaringType) {
    // F1 (P2.15): the block is argument-masked so the occurrence scan
    // sees only DIRECT annotations — a nested annotation value
    // (@Marker(@jakarta.enterprise.inject.Vetoed)) is a value INSIDE
    // Marker's arguments and javac puts no veto on the class, so it
    // must not match. The mask runs the full internal chain
    // (comments + literals + argument interiors, TextLayer07 — #238
    // seed S0), so a direct @jakarta.enterprise.inject.Vetoed
    // survives literals too (K130).
    String block = SourceMetadataScanner.maskAnnotationArguments(
        FrameworkEntrypointScanning.declaringTypeAnnotationBlock(
            scanner, file, declaringType));
    boolean qualified = false;
    boolean simple = false;
    for (SourceMetadataScannerState.AnnotationOccurrence occurrence
        : SourceMetadataScanner.canonicalAnnotationOccurrences(
            scanner,
            // #301 (PLAN-301 D5): this CLASS-HEADER site keeps the HEADER
            // scope — the ENCLOSING-CHAIN-ONLY inherited arm, idempotent
            // with the :91 consult below — preserving the #246 §CR1 F1
            // boundary (the self-member over-decline is the #226-legacy
            // defect, boundary-ruled to #243 with the JDK-4901280
            // receipts; a BODY scope here would blank a veto javac
            // binds to the import and FABRICATE a bean — mutation
            // P11(j), cell C13).
            InheritedShadowScope.HEADER,
            file, declaringType, block, "Vetoed", VETOED_CANONICAL_NAMES,
            // #246 §CR1 F1: the same-file member-namesake guard keeps its
            // class-HEADER variant semantics (headerScoped=false below is
            // the frozen #226-legacy defect boundary — the SELF-member
            // over-decline — never fixed in-PR; the same-file guard
            // itself is the recorded wrapper shape).
            false)) {
      if (VETOED_CANONICAL_NAMES.contains(
          SourceMetadataScanner.annotationType(occurrence.source()))) {
        qualified = true;
      } else {
        simple = true;
      }
    }
    if (qualified) {
      return true;
    }
    // The qualified spelling is self-identifying and ALWAYS applies
    // (the class contract) — the root-shadow consult declines
    // qualified occurrences on escape-bearing files, so this RAW
    // fallback re-arms the veto there: a kept veto abstains evidence,
    // a lost one fabricates a bean (the fail-armed direction; the
    // over-veto on an escape file whose root is genuinely shadowed
    // is the accepted decline-direction residual, closure: #409).
    if (MintArbitrationImportGuards.unicodeEscapePresent(scanner, file)
        && annotationQualifiedPresent(block, "Vetoed", VETOED_CANONICAL_NAMES)) {
      return true;
    }
    return simple
        && !SourceMetadataScannerTextLayer12.memberTypeShadowsImportFor(
            file, "Vetoed", declaringType)
        && !InheritedSuperclassResolution.inheritedMemberTypeShadowsImport(
            scanner, file, "Vetoed", declaringType);
  }

  /**
   * Whether an argument-masked block textually carries a QUALIFIED
   * canonical occurrence of one annotation family — the escape-file
   * fallback's raw probe (the qualified spelling needs no import
   * resolution, so the raw view suffices for the fail-armed
   * direction). An escape INSIDE the annotation name itself
   * ({@code Vetoed}) matches neither this probe nor the occurrence
   * scan above — the same fail-open shape the textual occurrence scan
   * always had; closure: #409.
   */
  private static boolean annotationQualifiedPresent(
      String block, String simpleName, Set<String> canonical) {
    return SourceMetadataScanner.annotationOccurrences(block, simpleName)
        .stream()
        .map(occurrence -> SourceMetadataScanner.annotationType(
            occurrence.source()))
        .anyMatch(canonical::contains);
  }

  /**
   * #300 tier 2 (PLAN-300 §4.1): whether one normalized capture IS a
   * canonical {@code @Vetoed} spelling — the jakarta FQN this class
   * already carries (the javax spelling is not a veto in ArC 3.x).
   */
  static boolean isCanonicalVetoedName(String capture) {
    return VETOED_CANONICAL_NAMES.contains(capture);
  }

  /**
   * Whether one METHOD's annotation block declares a canonical
   * {@code io.quarkus.arc.VetoedProducer} — the METHOD-level producer
   * veto: ArC excludes a vetoed producer method before the findBeans
   * add, so such a method grants its declaring class NO bean
   * evidence. The canonical set is the single FQN — javax has no
   * VetoedProducer (the annotation is ArC-specific, introduced
   * jakarta-only; javax.enterprise.inject never carried it); a simple spelling binds through the canonical
   * single-type import (the first arm's canonical occurrences) or,
   * without one, through the shared wildcard-shadow consult
   * ({@code wildcardSimpleNameAdmitted}, the drift rule). The
   * consumer is #356's
   * {@code FrameworkBeanScanning.producerEvidenceOwners} — the method
   * is interim-dead until that wiring lands (the
   * {@code explicitCdiProducerImport} precedent).
   */
  static boolean isArcVetoedProducerMethod(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String owner, String rawBlock) {
    String block = SourceMetadataScanner.maskAnnotationArguments(rawBlock);
    boolean canonicalVeto = !SourceMetadataScanner.canonicalAnnotationOccurrences(
            scanner, InheritedShadowScope.BODY,
            file, owner, block, "VetoedProducer",
            VETOED_PRODUCER_CANONICAL_NAMES, false)
            .isEmpty();
    // The same fail-armed fallback as the class-level veto: a
    // QUALIFIED canonical VetoedProducer occurrence on an
    // escape-bearing file vetoes. RESIDUAL (the same fail-open
    // class the class-level helper receipts to #409): a SIMPLE
    // spelling whose canonical import is escape-spelled is invisible
    // to every arm here (the raw occurrence scan, the qualified-only
    // fallback, and the wildcard consult's escape guard), so the
    // veto is lost on that one shape; closure: #409.
    if (canonicalVeto
        || (MintArbitrationImportGuards.unicodeEscapePresent(scanner, file)
            && annotationQualifiedPresent(
                block, "VetoedProducer", VETOED_PRODUCER_CANONICAL_NAMES))) {
      return true;
    }
    return MintArbitration.wildcardSimpleNameAdmitted(
        scanner, file, owner, block,
        "VetoedProducer", VETOED_PRODUCER_CANONICAL_NAMES);
  }

  private ArcVetoScanning() {}
}
