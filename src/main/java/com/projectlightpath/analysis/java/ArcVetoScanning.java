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
   * CodeRabbit round 1 on #340 (thread 4980952557): whether one
   * METHOD's annotation block declares a canonical
   * {@code @io.quarkus.arc.VetoedProducer} — the METHOD-level
   * producer veto. ArC excludes a vetoed producer method before the
   * findBeans add, so such a method grants its declaring class NO
   * bean evidence (#302's producerEvidenceOwners consult). The
   * canonical set is the single FQN (no javax spelling exists);
   * simple spellings bind only through a canonical single-type
   * import not shadowed in the declaring scope (the
   * canonicalAnnotationOccurrences guards, BODY-scoped at the method
   * block — the owner is the method's declaring type).
   *
   * <p>S2B INTERIM-DEADNESS RECEIPT (#354): its caller — the
   * producer-evidence arm of the member gate
   * (FrameworkBeanScanning.producerEvidenceOwners) — rides the S3a
   * slice (#356); in THIS tree the method is dead code by
   * construction, carried for compile-dependency closure with the
   * veto consult's landing (the S2a witnessPointDefensesDecline
   * precedent, MintArbitration; PLAN-353 §2.1's javadoc re-audits).
   */
  private static final java.util.Set<String> VETOED_PRODUCER_CANONICAL =
      java.util.Set.of("io.quarkus.arc.VetoedProducer");

  static boolean isArcVetoedProducerMethod(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String owner, String rawBlock) {
    String block = SourceMetadataScanner.maskAnnotationArguments(rawBlock);
    // #340 CR4 (thread 4983002729): the ON-DEMAND arm — a simple
    // @VetoedProducer bound through `import io.quarkus.arc.*;` vetoes
    // with the SAME shadow rules as the explicit import (the shared
    // wildcardSimpleNameAdmitted arms: explicit-import precedence,
    // same-CU top-level namesake, member namesake scope-aware,
    // inherited namesake, same-package cross-file candidates,
    // single-static shadow, unparsed-import fail-closed). The
    // dual-wildcard design decision (the thread's author question)
    // is DECLINE-DIRECTION: an on-demand name another wildcard
    // package could also supply is ambiguous (JLS 6.4.1 — the simple
    // use would not compile), and HONORING the veto fabricates no
    // bean evidence; the k358 dual-wildcard arm pins it.
    boolean canonicalVeto = !SourceMetadataScanner.canonicalAnnotationOccurrences(
            scanner, InheritedShadowScope.BODY,
            file, owner, block, "VetoedProducer",
            VETOED_PRODUCER_CANONICAL, false)
            .isEmpty();
    if (canonicalVeto) {
      return true;
    }
    // R2 (PLAN-354 §5.1, S2b Phase B — round-2 finding 5's chosen
    // design): the veto site consults the compiled state ITSELF,
    // BEFORE the shared predicate — the shared boolean DECLINES on a
    // COMPILED_ERRORS file (the mint direction), and consuming that
    // decline here would DISARM the veto and keep a wildcard-dependent
    // producer fact on an un-compilable file (the false-DEFINITE
    // class). COMPILED_ERRORS at the veto site means the producer
    // fact's wildcard dependence is UNPROVABLE — the veto stays
    // ARMED; the underlying producer fact degrades, never keeps the
    // DEFINITE. NOT_COMPILED / an unusable mirror falls through to
    // the shared predicate (degradation: today's behavior). Cell b8
    // pins the predicate-level arm; the e2e arm rides S3a (#356).
    //
    // FIX_05 (OCR round 3, S1 — the null-scanner contract): a NULL
    // scanner is the degradation call shape TOO — the first consult
    // above is documented null-tolerant and the producer-path
    // sibling (cdiProducerAnnotation) guards its mirror consult with
    // null -> NOT_COMPILED, but this pre-check dereferenced the
    // scanner unconditionally and THREW for the shapes main
    // completed without touching the scanner (RED receipt: the
    // no-occurrence short-circuit, cell b8b). The call-site guard
    // mirrors the sibling's verbatim (null -> NOT_COMPILED -> the
    // textual fall-through). The SEAM stays strict: the other
    // mirrorCompiledStateOf callers (the injection mint,
    // MirrorMemberExtraction, JavacScopeConsult) carry NON-null
    // contracts and keep failing fast at the consult, never
    // mid-arms. Residual (probed pre-fix at this consult; the
    // predicate's own mirror consult is the same strict seam): the
    // WILDCARD-occurrence shape with a null scanner falls through to
    // the shared predicate, whose own consult and scanner-armed
    // conjuncts carry a NON-null contract — the shape stays out of
    // contract (as on main, which NPE'd in the same call), never a
    // silent wrong answer; #356's consumer wiring owns any wrapper
    // shape it needs.
    JavacSourceSymbolIndex.CompiledState mirrorState =
        scanner == null
            ? JavacSourceSymbolIndex.CompiledState.NOT_COMPILED
            : MintArbitration.mirrorCompiledStateOf(scanner, file);
    if (mirrorState == JavacSourceSymbolIndex.CompiledState.COMPILED_ERRORS) {
      // FIX batch M8 (the no-occurrence note, for #356's plan to
      // inherit): this arm sits BEFORE any occurrence check, so a
      // COMPILED_ERRORS file with NO @VetoedProducer occurrence AT
      // ALSO vetoes (over-veto — the safe direction: an armed veto
      // abstains evidence, never fabricates a DEFINITE). #356 wires
      // this predicate's consumer (producerEvidenceOwners); if that
      // consumer short-circuits on no-occurrence FIRST, the veto must
      // keep the short-circuit AHEAD of this consult or every
      // producer on an error file loses its bean evidence wholesale.
      return true;
    }
    return MintArbitration.wildcardSimpleNameAdmitted(
        scanner, file, owner, block,
        "VetoedProducer", VETOED_PRODUCER_CANONICAL);
  }

  private ArcVetoScanning() {}
}
