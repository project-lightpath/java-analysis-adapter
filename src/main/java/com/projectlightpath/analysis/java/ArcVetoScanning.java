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
    return simple
        && !SourceMetadataScannerTextLayer12.memberTypeShadowsImportFor(
            file, "Vetoed", declaringType)
        && !InheritedSuperclassResolution.inheritedMemberTypeShadowsImport(
            scanner, file, "Vetoed", declaringType);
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
   * {@code @io.quarkus.arc.VetoedProducer} — the METHOD-level
   * producer veto. ArC excludes a vetoed producer method before the
   * findBeans add, so such a method grants its declaring class NO
   * bean evidence. The canonical set is the single FQN (no javax
   * spelling exists); simple spellings bind only through a canonical
   * single-type import not shadowed in the declaring scope (BODY-
   * scoped at the method block — the owner is the method's
   * declaring type).
   *
   * <p>Dead code until #356 wires the consumer
   * (FrameworkBeanScanning.producerEvidenceOwners).
   * Receipts: PLAN-354.
   */
  private static final java.util.Set<String> VETOED_PRODUCER_CANONICAL =
      java.util.Set.of("io.quarkus.arc.VetoedProducer");

  static boolean isArcVetoedProducerMethod(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String owner, String rawBlock) {
    String block = SourceMetadataScanner.maskAnnotationArguments(rawBlock);
    // The ON-DEMAND arm: a simple @VetoedProducer bound through
    // `import io.quarkus.arc.*;` vetoes with the SAME shadow rules
    // as the explicit import (the shared wildcardSimpleNameAdmitted
    // arms). Dual-wildcard is DECLINE-DIRECTION: an on-demand name
    // another wildcard package could also supply is ambiguous
    // (JLS 6.4.1 — the simple use would not compile), and honoring
    // the veto fabricates no bean evidence.
    boolean canonicalVeto = !SourceMetadataScanner.canonicalAnnotationOccurrences(
            scanner, InheritedShadowScope.BODY,
            file, owner, block, "VetoedProducer",
            VETOED_PRODUCER_CANONICAL, false)
            .isEmpty();
    if (canonicalVeto) {
      return true;
    }
    // The veto site consults the compiled state ITSELF, BEFORE the
    // shared predicate: the shared boolean DECLINES on a
    // COMPILED_ERRORS file, and consuming that decline here would
    // DISARM the veto and keep a wildcard-dependent producer fact on
    // an un-compilable file (the false-DEFINITE class). At the veto
    // site COMPILED_ERRORS means the producer fact's wildcard
    // dependence is UNPROVABLE — the veto stays ARMED; the
    // underlying producer fact degrades, never keeps the DEFINITE.
    // NOT_COMPILED / an unusable mirror falls through to the shared
    // predicate (degradation: today's behavior).
    //
    // A NULL scanner is the degradation call shape TOO: null maps to
    // NOT_COMPILED and falls through to the textual path (mirroring
    // the cdiProducerAnnotation sibling's null guard). The other
    // mirrorCompiledStateOf callers (the injection mint,
    // MirrorMemberExtraction, JavacScopeConsult) keep NON-null
    // contracts and fail fast at the consult, never mid-arms.
    // Residual: the WILDCARD-occurrence shape with a null scanner
    // falls through to the shared predicate, whose own consult
    // carries a NON-null contract — the shape stays out of contract,
    // never a silent wrong answer; #356's consumer wiring owns any
    // wrapper shape it needs.
    // Receipts: PLAN-354; closure: #356 for the e2e arm.
    JavacSourceSymbolIndex.CompiledState mirrorState =
        scanner == null
            ? JavacSourceSymbolIndex.CompiledState.NOT_COMPILED
            : MintArbitration.mirrorCompiledStateOf(scanner, file);
    if (mirrorState == JavacSourceSymbolIndex.CompiledState.COMPILED_ERRORS) {
      // This arm sits BEFORE any occurrence check, so a
      // COMPILED_ERRORS file with NO @VetoedProducer occurrence ALSO
      // vetoes (over-veto — the safe direction: an armed veto
      // abstains evidence, never fabricates a DEFINITE). #356's
      // consumer (producerEvidenceOwners) must keep any
      // no-occurrence short-circuit AHEAD of this consult, or every
      // producer on an error file loses its bean evidence wholesale.
      // Receipts: PLAN-354; closure: #356.
      return true;
    }
    return MintArbitration.wildcardSimpleNameAdmitted(
        scanner, file, owner, block,
        "VetoedProducer", VETOED_PRODUCER_CANONICAL);
  }

  private ArcVetoScanning() {}
}
