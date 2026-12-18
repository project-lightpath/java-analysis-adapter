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
    return !SourceMetadataScanner.canonicalAnnotationOccurrences(
            scanner, InheritedShadowScope.BODY,
            file, owner, block, "VetoedProducer",
            VETOED_PRODUCER_CANONICAL, false)
            .isEmpty()
        || MintArbitration.wildcardSimpleNameAdmitted(
            scanner, file, owner, block,
            "VetoedProducer", VETOED_PRODUCER_CANONICAL);
  }

  /**
   * #340 CR1 (thread 4980952557 — the constructor half): the ArC
   * 3.40.1 constructor-eligibility gate for the producer-only
   * admission path (verified first-hand against
   * BeanDeployment.findBeans): a class with NO no-arg constructor is
   * skipped BEFORE producer discovery unless it has a constructor
   * annotated with {@code @Inject} or exactly one plain constructor
   * (non-strict mode). Eligible: implicit or explicit no-arg
   * constructor, ≥1 {@code @Inject} constructor, or a single
   * unannotated constructor. Constructors surface through
   * {@code methods(file)} with the declaring type's simple name (the
   * K119 method-mint exemption's identification rule) and are counted
   * as constructors ONLY when CONSTRUCTOR-SHAPED — a blank return
   * type after a leading type-parameter strip, so an ordinary method
   * that names the class ({@code void Factory(int)}) never perturbs
   * the flags (#340 CR3, thread 4981861800). The {@code @Inject}
   * consult is ARCT 3.40.1's IDENTITY (#340 CR4, thread 4983002778
   * both findings): the JAKARTA {@code jakarta.inject.Inject} alone —
   * qualified spelling, canonical single-type import, or the
   * {@code jakarta.inject.*} on-demand binding through the shared
   * wildcard arms; a {@code javax.inject.Inject} constructor leaves
   * the plain-constructor arithmetic in charge, and the registry's
   * INJECTION_MARKER row keeps its jakarta+javax identity for every
   * MINT consumer. ArC selects ONLY through {@code @Inject}; an
   * {@code @Autowired}/{@code @Resource}
   * constructor leaves the plain-constructor arithmetic in charge
   * (#340 CR3, thread 4981861808; the three-marker consult stays at
   * the field/method mint sites). PMD placed this gate HERE
   * (behavior-identical move out of FrameworkBeanScanning, whose
   * GodClass WMC crossed the metric's threshold when the round's
   * gates landed — the InjectionMember
   * -Scanning placement precedent, receipted in the commit message).
   */
  static boolean arcConstructorEligible(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file, String ownerType) {
    int cut = Math.max(ownerType.lastIndexOf('$'), ownerType.lastIndexOf('.'));
    String simple = ownerType.substring(cut + 1);
    boolean noArgConstructor = false;
    boolean injectConstructor = false;
    boolean anyConstructor = false;
    int plainConstructors = 0;
    for (SourceMetadataScannerState.MethodInfo method
        : SourceMetadataScanner.methods(file)) {
      if (!method.name().equals(simple)
          || !scanner.ownerTypeFor(file, method).equals(ownerType)) {
        continue;
      }
      // #340 CR3 (thread 4981861800): constructor SHAPE before ANY
      // flag — a namesake method that declares a return type is an
      // ordinary method, never a constructor.
      if (!memberIsConstructorShaped(method)) {
        continue;
      }
      anyConstructor = true;
      if (method.parameters() == null || method.parameters().isBlank()) {
        noArgConstructor = true;
      } else if (jakartaInjectConstructorDeclared(
          scanner, file, ownerType, method.annotationBlock())) {
        injectConstructor = true;
      } else {
        plainConstructors++;
      }
    }
    // No constructor-shaped member at all: the IMPLICIT no-arg
    // constructor — eligible (the ArC hasNoArgsConstructor() arm).
    return !anyConstructor
        || noArgConstructor || injectConstructor || plainConstructors == 1;
  }

  /**
   * The jakarta-only {@code @Inject} identity of the ArC 3.40.1
   * injection-constructor selection (thread 4983002778 first finding:
   * ArC checks jakarta alone — the javax spelling is a PLAIN
   * constructor for this gate). Deliberately NOT the registry's
   * INJECTION_MARKER row, whose jakarta+javax identity stays
   * untouched for every MINT consumer.
   */
  private static final java.util.Set<String> ARCT_INJECT_CANONICAL =
      java.util.Set.of("jakarta.inject.Inject");

  /**
   * #340 CR4 (thread 4983002778, both findings): whether one
   * constructor's annotation block declares an injection constructor
   * in ArC 3.40.1's identity — the QUALIFIED jakarta spelling or the
   * simple spelling bound to a canonical single-type import (the
   * {@code canonicalAnnotationOccurrences} guards: namesake shadow
   * scope-aware, inherited shadow, qualified-root shadow), OR the
   * simple spelling bound through {@code import jakarta.inject.*;}
   * (the SHARED wildcardSimpleNameAdmitted arms — the same shadow
   * rules as every wildcard consumer; the javax single-type import
   * leaves the explicit arm's canonical set empty, so it never
   * admits). ELIGIBILITY-ONLY: the constructor MINT keeps its
   * registry-only explicit-import consult (the K119 ruling).
   */
  private static boolean jakartaInjectConstructorDeclared(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file, String owner, String block) {
    String masked = SourceMetadataScanner.maskAnnotationArguments(block);
    if (!SourceMetadataScanner.canonicalAnnotationOccurrences(
            scanner, InheritedShadowScope.BODY,
            file, owner, masked, "Inject", ARCT_INJECT_CANONICAL, false)
        .isEmpty()) {
      return true;
    }
    return MintArbitration.wildcardSimpleNameAdmitted(
        scanner, file, owner, masked, "Inject", ARCT_INJECT_CANONICAL);
  }

  /**
   * #340 CR3 (thread 4981861800): whether one name-matching member is
   * CONSTRUCTOR-SHAPED — its declaration before the name carries NO
   * return type. A leading type-parameter list ({@code <T>},
   * {@code <T extends X>}) is removed first so GENERIC constructors
   * stay counted (JLS 8.8.4); a method that names the class but
   * declares a return type ({@code void Factory(int)}) keeps it and is
   * never counted. The strip chain mirrors the returnType derivation
   * (mask -> comments -> annotation names -> modifiers).
   */
  private static boolean memberIsConstructorShaped(
      SourceMetadataScannerState.MethodInfo method) {
    String cleaned = SourceMetadataScanner.maskAnnotationArguments(
            SourceMetadataScanner.stripComments(method.annotationBlock()))
        .replaceAll(SourceMetadataScannerState.STRIP_ANNOTATION_NAME, " ")
        .replaceAll(
            "\\b(public|protected|private|static|final|synchronized"
                + "|abstract|native|default|strictfp)\\b", " ")
        // The METHOD pattern CONSUMES its leading boundary token
        // (`;`, `{`, `}`, or newline) into the match start, so it rides
        // at the head of the annotation block — statement structure,
        // never return-type material.
        .replaceAll("[;{}]", " ")
        .trim();
    if (cleaned.startsWith("<")) {
      int depth = 0;
      for (int index = 0; index < cleaned.length(); index++) {
        char character = cleaned.charAt(index);
        if (character == '<') {
          depth++;
        } else if (character == '>') {
          depth--;
          if (depth == 0) {
            cleaned = cleaned.substring(index + 1).trim();
            break;
          }
        }
      }
    }
    return cleaned.isBlank();
  }

  private ArcVetoScanning() {}
}
