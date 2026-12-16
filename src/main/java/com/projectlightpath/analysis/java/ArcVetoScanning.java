package com.projectlightpath.analysis.java;

import java.util.List;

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
   * lookalikes, not vetoes (CodeRabbit round on #226, CR-2). Since
   * #264 the wildcard-bound @Vetoed rides the ladder: the rung-4
   * ENCLOSING-CHAIN walk (single-level per lexical level, every
   * level — GROUP A) with the occurrence-site scope key (the owner's
   * own inherited members are out of scope at its own header,
   * JDK-4901280); the rung-2 self-member guard keeps the #243 body
   * scope. Package-private consumers:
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
            file, declaringType, block, "Vetoed", VETOED_CANONICAL_NAMES,
            // #246 §CR1 F1: this CLASS-HEADER site keeps the BODY scope
            // (the self-member over-decline is the #226-legacy defect,
            // boundary-ruled to #243 with the JDK-4901280 receipts —
            // PLAN-246 §CR1 P1's manifest; never fixed in-PR).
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
    if (simple) {
      return !SourceMetadataScannerTextLayer12.memberTypeShadowsImportFor(
                 file, "Vetoed", declaringType)
          && !InheritedSuperclassResolution.inheritedMemberTypeShadowsImport(
                 scanner, file, "Vetoed", declaringType);
    }
    // #264: the wildcard-bound @Vetoed is PROVEN by the full type
    // universe — the ladder's widened arm (the k53 flip). SHADOWED and
    // UNPROVABLE keep the strict decline (no veto from a lookalike or
    // an ambiguous binding).
    // Rung 2 keeps the body scope (the #243 boundary ruling for the
    // self-member shape); rung 4 keys off the OCCURRENCE SITE — a
    // class-header veto skips the owner's own inherited members
    // (JDK-4901280; the CR-…108 fix: the Base.Vetoed variant fires).
    return WildcardBindingResolution.adjudicate(
               new WildcardBindingResolution.Site(
                   scanner, file, declaringType, block, false, true, null),
               "Vetoed", VETOED_CANONICAL_NAMES)
           == WildcardBindingResolution.Verdict.PROVEN_CANONICAL;
  }

  private ArcVetoScanning() {}
}
