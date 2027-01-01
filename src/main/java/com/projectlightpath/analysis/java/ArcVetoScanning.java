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
    // qualified occurrences on the degradation lane and for escapes
    // OUTSIDE import territory (the LOCAL trigger is the blanket
    // approximation, over-declining on import-position-escape files:
    // the threading-family residual), so this textual
    // fallback re-arms the veto there through the consult's own
    // masked block: a kept veto abstains evidence,
    // a lost one fabricates a bean (the fail-armed direction; the
    // over-veto on an escape file whose root is genuinely shadowed
    // is the accepted decline-direction residual). An
    // escape INSIDE the annotation name itself matches neither the
    // consult nor the fallback probe — the same fail-open shape the
    // textual occurrence scan always had.
    if (vetoDeclinedByUnresolvedRoot(
        scanner, file, block, "Vetoed", VETOED_CANONICAL_NAMES)) {
      return true;
    }
    if (MintArbitrationImportGuards.unicodeEscapePresent(scanner, file)
        && SourceMetadataScanner.carriesQualifiedCanonicalOccurrence(
            block, "Vetoed", VETOED_CANONICAL_NAMES)) {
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
   * {@code io.quarkus.arc.VetoedProducer} — the METHOD-level producer
   * veto: ArC excludes a vetoed producer method before the findBeans
   * add, so such a method grants its declaring class NO bean
   * evidence. The canonical set is the single FQN — javax has no
   * VetoedProducer (the annotation is ArC-specific, introduced
   * jakarta-only; javax.enterprise.inject never carried it); a simple spelling binds through the canonical
   * single-type import (the first arm's canonical occurrences) or,
   * without one, through the shared wildcard-shadow consult
   * ({@code wildcardSimpleNameAdmitted}, the drift rule). The
   * PLANNED consumer is the member-gate's
   * {@code FrameworkBeanScanning.producerEvidenceOwners} (not yet in
   * this tree) — the method is interim-dead until that wiring lands
   * (the {@code explicitCdiProducerImport} precedent's wording).
   */
  static boolean isArcVetoedProducerMethod(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String owner, String memberName, String rawBlock) {
    String block = SourceMetadataScanner.maskAnnotationArguments(rawBlock);
    boolean canonicalVeto = !SourceMetadataScanner.canonicalAnnotationOccurrences(
            scanner, InheritedShadowScope.BODY,
            file, owner, block, "VetoedProducer",
            VETOED_PRODUCER_CANONICAL_NAMES, false)
            .isEmpty();
    // The same fail-armed fallback as the class-level veto: on an
    // escape-bearing file a QUALIFIED canonical occurrence vetoes,
    // and a SIMPLE occurrence vetoes too — the wildcard consult
    // declines its whole path for such files, and a lost veto MINTS
    // the producer's bean evidence (the false-DEFINITE direction at
    // this consumer), so the veto is kept instead. RESIDUAL (the
    // fail-open shape every textual arm here shares): an
    // escape-formed SPELLING of the annotation name itself is
    // invisible to the occurrence scans (the tree-wide decoder
    // family).
    boolean escapeBearing =
        MintArbitrationImportGuards.unicodeEscapePresent(scanner, file);
    if (canonicalVeto
        || vetoDeclinedByUnresolvedRoot(
            scanner, file, block, "VetoedProducer", VETOED_PRODUCER_CANONICAL_NAMES)
        || (escapeBearing
            && (SourceMetadataScanner.carriesQualifiedCanonicalOccurrence(
                    block, "VetoedProducer", VETOED_PRODUCER_CANONICAL_NAMES)
                || SourceMetadataScanner.annotationOccurrences(
                        block, "VetoedProducer").stream()
                    .anyMatch(occurrence -> SourceMetadataScanner.annotationType(
                        occurrence.source()).equals("VetoedProducer"))))) {
      return true;
    }
    // The veto site consults the compiled state ITSELF, BEFORE the
    // shared predicate: the shared boolean DECLINES on a
    // COMPILED_ERRORS file, and consuming that decline here would
    // DISARM the veto and keep a wildcard-dependent producer fact on
    // an un-compilable file (the false-DEFINITE class). At the veto
    // site COMPILED_ERRORS means the producer fact's wildcard
    // dependence is UNPROVABLE — the veto stays ARMED; the underlying
    // producer fact degrades, never keeps the DEFINITE. NOT_COMPILED
    // / an unusable mirror falls through to the shared predicate
    // (degradation: today's behavior). A NULL scanner is the
    // degradation call shape TOO: null maps to NOT_COMPILED at the
    // seam, the canonical/qualified occurrence arms above still run
    // first (b8b's shapes), and the WILDCARD-occurrence residual is
    // CLOSED fail-closed below — the ARMED veto, never the shared
    // predicate's null decline. This arm sits BEFORE the
    // shared predicate's own WILDCARD occurrence short-circuit (the
    // canonical/qualified occurrence arms above it still run first),
    // so a COMPILED_ERRORS file with NO wildcard @VetoedProducer
    // occurrence ALSO vetoes (over-veto — the safe direction: an armed
    // veto abstains evidence, never fabricates a DEFINITE); a caller
    // with a no-occurrence short-circuit must keep it AHEAD of this
    // consult.
    JavacSourceSymbolIndex.CompiledState mirrorState =
        MintArbitration.mirrorCompiledStateOf(scanner, file);
    if (mirrorState == JavacSourceSymbolIndex.CompiledState.COMPILED_ERRORS) {
      return true;
    }
    // A NULL scanner arms the veto ONLY on the wildcard-occurrence
    // shape (fail-closed: a lost genuine veto fabricates a bean —
    // the vetoDeclinedByUnresolvedRoot direction), EXCEPT where an
    // explicit single-type import PROVES the binding foreign (JLS
    // 6.4.1: single-type beats on-demand): a different type with the
    // same simple name must not veto the producer, and only an
    // unprovable wildcard binding stays armed. The shared predicate
    // declines on null (the m2e twin's contract), which would
    // DISARM a veto whose evidence is merely unprovable; the
    // no-occurrence and canonical/qualified shapes answered above
    // (b8b's pins) — these are the b8c pins.
    if (scanner == null) {
      if (provenForeignVetoedImportPresent(file)) {
        return false;
      }
      if (SourceMetadataScanner.annotationOccurrences(block, "VetoedProducer")
              .stream()
              .anyMatch(occurrence -> SourceMetadataScanner.annotationType(
                  occurrence.source()).equals("VetoedProducer"))) {
        return true;
      }
    }
    return MintArbitration.wildcardSimpleNameAdmitted(
        scanner, file, owner, memberName, "method", block,
        "VetoedProducer", VETOED_PRODUCER_CANONICAL_NAMES);
  }

  /**
   * TRUE when an explicit single-type import resolves the veto's
   * simple name to a FOREIGN type — a binding provable from the
   * file's own text, no scanner needed (JLS 6.4.1: a single-type
   * import beats the on-demand import for the simple name), so the
   * occurrence is provably NOT the ArC veto and the armed
   * null-fallback must not fire: a different type with the same
   * simple name must not veto the producer. The canonical
   * single-type import does not count — it IS the ArC binding.
   */
  private static boolean provenForeignVetoedImportPresent(
      SourceMetadataScannerState.SourceFile file) {
    String source = SourceMetadataScannerFileExtracts.of(file)
        .literalMaskedSource();
    java.util.regex.Matcher imports = java.util.regex.Pattern
        .compile("import\\s+(?!static\\b)"
            + "([A-Za-z_$][A-Za-z0-9_$]*(?:\\.[A-Za-z_$][A-Za-z0-9_$]*)*)"
            + "\\.VetoedProducer\\s*;")
        .matcher(source);
    while (imports.find()) {
      if (!imports.group(1).equals("io.quarkus.arc")) {
        return true;
      }
    }
    return false;
  }

  /**
   * Whether a qualified canonical veto occurrence in the block was
   * dropped because its ROOT's single-static import has an UNRESOLVED
   * holder (dependency-only - the consult's open-world veto): the
   * veto is KEPT (a lost genuine veto fabricates a bean). The
   * out-of-scan FIELD-form re-arm is javac-correct (JLS 6.5.5.2: a
   * field import never shadows the package root); the fail-armed
   * residual is the out-of-scan TYPE member (the re-arm keeps the
   * veto where javac would shadow - a missed bean, decline
   * direction). A PROVEN in-scan type member keeps the consult's
   * javac-truth decline - never re-armed here.
   */
  private static boolean vetoDeclinedByUnresolvedRoot(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file, String maskedBlock,
      String annotationName, Set<String> canonicalNames) {
    // Family-scoped by the CALL SITE: the class gate consults only
    // the Vetoed family, the producer gate only VetoedProducer - an
    // unrelated unresolved static import of the other family's root
    // can never re-arm a veto that was never declined. The block
    // arrives argument-masked from both callers.
    if (!SourceMetadataScanner.carriesQualifiedCanonicalOccurrence(
        maskedBlock, annotationName, canonicalNames)) {
      return false;
    }
    return MintArbitration.canonicalSetRootUnresolved(
        scanner, file, canonicalNames);
  }

  private ArcVetoScanning() {}
}
