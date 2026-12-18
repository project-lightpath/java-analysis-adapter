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
   * unannotated constructor. #340 CR4 (threads 4983002745 + 4983002754
   * + 4983002762 + 4983002772): constructors surface through the
   * DEDICATED {@link SourceMetadataScannerTextLayer13
   * #ownerConstructorDeclarations} scan — the owner's DECLARED type
   * name is the key ({@code $}-containing names, column-zero
   * package-private, and generic forms all recognized; an invocation
   * statement or a namesake method never counts), a record's
   * canonical constructor counts exactly once (implicit or compact
   * when not explicitly declared), comments are stripped before the
   * blank-parameter check, and an unresolvable owner fails closed. The {@code @Inject}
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
    // #340 CR4 (thread 4983002745): the owner resolves to its TYPE
    // DECLARATION and the DECLARED name is the scan key ($-containing
    // names included). The unresolvable shapes — zero or multiple
    // declarations rendering the owner string (the K147
    // duplicate-render family) — fail CLOSED: an owner whose
    // constructors the scan cannot see is never admitted (the
    // decline-direction fail-closed the thread's prompt field names).
    // (java-lint's NPath threshold forced the flag arithmetic into
    // the {@link ConstructorGateFlags} holder — behavior-identical,
    // receipted in the commit message.)
    SourceMetadataScannerState.TypeInfo owner = ownerTypeInfo(file, ownerType);
    if (owner == null) {
      return false;
    }
    ConstructorGateFlags flags = new ConstructorGateFlags();
    boolean record = "record".equals(owner.kind());
    String components = record
        ? SourceMetadataScannerTextLayer13.recordHeaderComponents(file, owner) : "";
    for (SourceMetadataScannerState.MethodInfo constructor
        : SourceMetadataScannerTextLayer13.ownerConstructorDeclarations(file, owner)) {
      flags.count(constructor, components, record,
          jakartaInjectConstructorDeclared(
              scanner, file, ownerType, constructor.annotationBlock()));
    }
    if (record && !flags.canonicalDeclared) {
      // #340 CR4 (thread 4983002754): the canonical is ALWAYS present
      // for a record — the compact form when declared (its annotation
      // block carries the @Inject consult), the implicit canonical
      // otherwise; an explicit declaration whose normalized parameter
      // text equals the header's components was counted in the loop.
      String compactBlock =
          SourceMetadataScannerTextLayer13.recordCompactConstructorBlock(file, owner);
      flags.countCanonicalRecord(components, compactBlock != null
          && jakartaInjectConstructorDeclared(scanner, file, ownerType, compactBlock));
    }
    // No constructor-shaped member at all (a non-record declaring
    // none): the IMPLICIT no-arg constructor — eligible (the ArC
    // hasNoArgsConstructor() arm).
    return !flags.anyConstructor
        || flags.noArgConstructor || flags.injectConstructor
        || flags.plainConstructors == 1;
  }

  /**
   * The unique type declaration rendering {@code ownerType} in
   * {@code typeContaining} terms, or null for the unresolvable shapes
   * (zero or multiple — the K147 duplicate-render family).
   */
  private static SourceMetadataScannerState.TypeInfo ownerTypeInfo(
      SourceMetadataScannerState.SourceFile file, String ownerType) {
    java.util.List<SourceMetadataScannerState.TypeInfo> owners =
        SourceMetadataScanner.typeDeclarations(file).stream()
            .filter(type -> SourceMetadataScanner.typeContaining(file, type.start())
                .equals(ownerType))
            .toList();
    return owners.size() == 1 ? owners.get(0) : null;
  }

  /**
   * The ArC constructor-eligibility flag set (#340 CR4, threads
   * 4983002745/754/772 — the java-lint NPath-forced extraction of the
   * per-constructor decisions, behavior-identical).
   */
  private static final class ConstructorGateFlags {
    private boolean anyConstructor;
    private boolean noArgConstructor;
    private boolean injectConstructor;
    private boolean canonicalDeclared;
    private int plainConstructors;

    void count(
        SourceMetadataScannerState.MethodInfo constructor,
        String components, boolean record, boolean injectAnnotated) {
      anyConstructor = true;
      String parameters = constructor.parameters();
      if (record && parametersMatchComponents(components, parameters)) {
        canonicalDeclared = true;
      }
      // #340 CR4 (thread 4983002772): comments are stripped before
      // the blank check — a comment-only parameter list is ZERO
      // arguments.
      if (parameters == null
          || SourceMetadataScanner.stripComments(parameters).isBlank()) {
        noArgConstructor = true;
      } else if (injectAnnotated) {
        injectConstructor = true;
      } else {
        plainConstructors++;
      }
    }

    void countCanonicalRecord(String components, boolean compactInject) {
      anyConstructor = true;
      if (SourceMetadataScanner.stripComments(components).isBlank()) {
        noArgConstructor = true;
      } else if (compactInject) {
        injectConstructor = true;
      } else {
        plainConstructors++;
      }
    }
  }

  /**
   * #340 CR4 (thread 4983002754): whether one explicit constructor's
   * parameter list IS the record's canonical signature — both sides
   * normalized identically (comments and literal interiors blanked,
   * annotation tokens stripped, whitespace collapsed). An invalid
   * near-miss (a same-signature name mismatch javac rejects) counts
   * as NOT canonical, adding the implicit twin — the over-decline
   * (safe) direction, receipted in the plan (R28).
   */
  private static boolean parametersMatchComponents(String components, String parameters) {
    return normalizeConstructorParameters(components)
        .equals(normalizeConstructorParameters(parameters));
  }

  private static String normalizeConstructorParameters(String text) {
    String cleaned = SourceMetadataScanner.maskStringLiterals(
        SourceMetadataScanner.stripComments(text == null ? "" : text));
    cleaned = cleaned.replaceAll(
        "@\\s*[\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*"
            + "(?:\\s*\\.\\s*[\\p{javaJavaIdentifierPart}.]*)*"
            + "(?:\\([^)]*\\))?", " ");
    return cleaned.replaceAll("\\s+", " ").trim();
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
   * #340 CR3 (thread 4981861800) — superseded shape note: the
   * constructor-SHAPE requirement (a namesake member that declares a
   * return type is an ordinary method, never a constructor) is now
   * structural in the dedicated
   * {@link SourceMetadataScannerTextLayer13#ownerConstructorDeclarations}
   * pattern (#340 CR4, thread 4983002745): the declared name must
   * directly follow the boundary, annotations/modifiers, or the
   * optional type-parameter list — a return-type token ({@code void
   * Factory(int)}) breaks the match by construction.
   */

  private ArcVetoScanning() {}
}
