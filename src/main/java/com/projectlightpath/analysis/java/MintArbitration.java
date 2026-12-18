package com.projectlightpath.analysis.java;

import com.projectlightpath.analysis.java.SourceMetadataScannerState.InjectionPoint;

import java.util.List;
import java.util.Optional;

/**
 * The mint-arbitration seam of the #302 fresh build: the witness-point
 * defenses consulted by the member gate's producer-evidence arm (D3),
 * and — landing with D1 — the wildcard-path simple-admit arbitration
 * (the registry ∨ arbiter disjunction at the field/method mint sites).
 *
 * <p>FRESH-BUILD NOTE (#302, the owner ruling): the reference tree's
 * {@code InheritedInjectionKeys} hoist is superseded — this class is the
 * one seam home; nothing is transplanted from the closed PR #280 tree.
 */
final class MintArbitration {

  /**
   * The witness-point defenses of the producer-evidence arm (#302 D3,
   * K158): the ANONYMOUS-OWNER belt (the K134 class). The gateway's
   * position arm already declined anonymous POSITIONS (the
   * declaration-start-normalized probe); this supplier is the second,
   * independent belt for the NAME form — a gateway consumer that ever
   * loses the position input still declines the anonymous owner.
   *
   * <p>The member static/final defenses and the kind exclusions STAY at
   * their owning layers, consulted never transcribed (the drift rule):
   * the mint keeps InjectionMemberScanning's modifier checks verbatim,
   * and {@code isArcBeanClassShape} carries the shape/kind exclusions in
   * the same conjunction that admits the arm. This supplier VETOES, it
   * never admits.
   */
  static boolean witnessPointDefensesDecline(String ownerType) {
    return SourceMetadataScanner.isAnonymousOwner(ownerType);
  }

  // ------------------------------------------------------------------
  // #302 D1 — the wildcard-path simple-admit arbiter (the registry ∨
  // arbiter disjunction at the field/method mint sites).
  // ------------------------------------------------------------------

  /** The three injection-marker simple names, the registry's consult order. */
  private static final List<String> INJECTION_MARKERS =
      List.of("Inject", "Autowired", "Resource");

  /**
   * The SINGLE-STATIC import probe (#302 D1 conjunct (e),
   * REVIEW_302_2 finding 1 — CRITICAL): {@code extractImportedNames} is
   * INVISIBLE to every {@code import static ...} form (the capture CAN
   * begin at the literal {@code static} — it is a valid identifier —
   * but the inter-word space between {@code static} and the package
   * name matches neither a segment class nor the {@code \s*;} tail, so
   * the line never completes a capture — verified by run against the
   * exact widened pattern), so the type-form shadow needs its OWN
   * probe. The pattern adopts the family's inter-segment
   * {@code \s*\.\s*} alternation (REVIEW_302_3 finding 3: the spaced
   * {@code import static x . Outer . Inject ;} is legal Java and must
   * decline like the compact form) and the D5 ignorable-tolerant
   * POSSESSIVE segment classes (the SIXTH tail of the D5(i) sweep; the
   * {0,64} iteration bound and the rejected-shape timing probe both
   * re-verified there). The segment classes DELIBERATELY exclude
   * {@code *}: the static-on-demand form {@code import static
   * x.Inject.*;} fails the {@code \s*;} tail exactly like the on-demand
   * single-type form and ADMITS VACUOUSLY (JLS 6.4.1: an on-demand
   * static import never shadows); the member-static form
   * {@code import static x.Inject.REGION;} imports the NAME REGION and
   * is excluded by the final-segment check (k202/k202b pin the
   * vacuity). NEVER widen extractImportedNames itself — every
   * importedTypes consumer rides it.
   */
  private static final java.util.regex.Pattern SINGLE_STATIC_IMPORT =
      java.util.regex.Pattern.compile(
          "(?m)\\bimport\\s+static\\s+"
              + "([A-Za-z_][\\w\\p{javaIdentifierIgnorable}]*+"
              + "(?:(?:\\s*\\.\\s*+|(?<=\\.)\\s*+)"
              + "[\\w\\p{javaIdentifierIgnorable}]*+){0,64})"
              + "\\s*;");

  /**
   * The wildcard-path simple-admit arbitration (#302 D1): the marker row
   * that admits through the WILDCARD path, or empty. Called ONLY after
   * the registry consult declined — the disjunction is the mint site's
   * (registry ∨ arbiter); the CONSTRUCTOR mint stays registry-only (the
   * K119 ruling: its over-approximation is load-bearing in the e2e
   * late-loading/cdi-injection expectation).
   *
   * <p>MASKING DISCIPLINE (the K127h class): the arbiter consults the
   * SAME {@code maskAnnotationArguments(rawBlock)} view the registry
   * adapter uses — a {@code @Wrap(@Inject("x"))} VALUE occurrence never
   * arms the arbiter.
   *
   * <p>The wildcard path admits a simple marker occurrence ONLY when the
   * row's canonical on-demand import is present AND no conjunct of the
   * full six shadows it. The base probe consults
   * {@link AnnotationSurfaceWildcard#canonicalAmbiguity} DIRECTLY — its
   * arms already own the on-demand membership, the explicit-import
   * no-ambiguity (a foreign single-type import provably wins the
   * binding, JLS 6.4.1 — conjunct (f)), the same-CU top-level namesake
   * (conjunct (b)), and the enclosing-chain member shadow (conjunct
   * (a), BODY-scoped for the METHOD_BLOCK rows) — never a transcribed
   * copy (the drift rule). The arbiter adds the three conjuncts the
   * value-lane probe does not carry:
   * <ul>
   * <li>(c) the INHERITED member namesake (BODY/IncludingSelf — the
   *     #301 D5 machinery; the canonical engine's own occurrences
   *     exclude the shadowed simple spelling, so the probe's
   *     canonicalSimple arm cannot see it);
   * <li>(d) the same-package namesake in another SCANNED compilation
   *     unit (JLS 6.4.1/6.5.5: a same-package top-level type beats an
   *     on-demand import) — the walk sees only scanned CUs, the
   *     receipted scan-coverage residual (PLAN-302 Residuals); compact
   *     units are missed vacuously (the implicit class is not textually
   *     declared — the javac-probed mirror precedent, #266 CR2-4; the
   *     k225 probe pins it);
   * <li>(e) the single-static TYPE-form import (the dedicated probe
   *     above, with the in-scan member-kind resolution: a resolved
   *     holder declaring NO type member of the name is a FIELD-form
   *     import — it never binds the type context, JLS 6.5.2 — and does
   *     not veto; an UNRESOLVED holder is textually indistinguishable
   *     from the type form and vetoes — the receipted decline-direction
   *     residual).
   * </ul>
   *
   * <p>Per-marker disjunction (the K222 discipline):
   * qualifiedCanonical ∨ surfaceDeclared∧¬shadow ∨ arbiter∧¬shadow —
   * the qualified spelling is the registry's business (k230: the
   * arbiter's simple-occurrence probe short-circuits before any import
   * machinery when the block carries no simple occurrence).
   */
  static Optional<AnnotationSurfaceRegistry.AnnotationSurfaceRow>
      arbitratedSimpleInjectAdmit(
          SourceMetadataScanner scanner,
          SourceMetadataScannerState.SourceFile file,
          String owner, String rawBlock) {
    String masked = SourceMetadataScanner.maskAnnotationArguments(rawBlock);
    for (String marker : INJECTION_MARKERS) {
      // The occurrence short-circuit (k230): FIRST conjunct, before any
      // import machinery — no simple occurrence of THIS marker, no
      // admit for it.
      boolean simplePresent =
          SourceMetadataScanner.annotationOccurrences(masked, marker).stream()
              .anyMatch(occurrence -> SourceMetadataScanner.annotationType(
                      occurrence.source()).equals(marker));
      if (!simplePresent) {
        continue;
      }
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row =
          AnnotationSurfaceRegistry.row(
              AnnotationSurfaceRegistry.Kind.INJECTION_MARKER, marker);
      // The base probe's arms: on-demand membership, (f) explicit
      // import, (b) same-CU top-level, (a) enclosing-chain member
      // shadow — consulted directly, never transcribed.
      if (!AnnotationSurfaceWildcard.canonicalAmbiguity(
              scanner, row, file, owner, masked)) {
        continue;
      }
      // (c) the inherited member namesake, BODY/IncludingSelf.
      if (InheritedMemberNames.inheritedMemberTypeNames(
              scanner, file, owner, true).contains(marker)) {
        continue;
      }
      // (d) the same-package namesake in another SCANNED CU (the walk
      // includes the requesting CU's own top-level type — already
      // declined by (b); compact units are missed vacuously, k225).
      if (!scanner.samePackageTypeCandidates(marker, file).isEmpty()) {
        continue;
      }
      // (e) the single-static TYPE-form import.
      if (staticImportShadowsSimpleName(scanner, file, marker)) {
        continue;
      }
      return Optional.of(row);
    }
    return Optional.empty();
  }

  /**
   * The wildcard-admit mint's DEDICATED visibility-only marker evidence
   * (#302 D1 marker): code {@code injection_wildcard_ambiguous}, the
   * member identity, no diagnostics. NEVER the fail-closed
   * qualifierAbstention slot (BoundedFrameworkModel:446-457 caps any
   * evidence there to UNRESOLVED) — the marker follows the
   * BeanCandidate.profileWildcard dedicated-field precedent and rides
   * the InjectionPoint's own wildcardMint component under the
   * javacInjectionWildcard attribute family; a site with BOTH a
   * qualifier decline and the marker carries BOTH (coexistence by
   * construction).
   */
  static JavacAbstentionEvidence injectionWildcardEvidence(
      String owner, String member, int arity) {
    return new JavacAbstentionEvidence(
        "injection_wildcard_ambiguous",
        JavacAbstentionEvidence.memberIdentity(owner, member, arity),
        List.of());
  }

  /**
   * Conjunct (e): TRUE when a single-static TYPE-form import of a type
   * named {@code simpleName} shadows the on-demand binding. The
   * in-scan member-kind resolution (k210): a holder that resolves and
   * declares no type member of the name is a FIELD-form import — no
   * veto; an unresolved holder is textually indistinguishable from the
   * type form — veto (the receipted decline-direction residual). The
   * holder resolution is TOP-LEVEL, first-position-biased like
   * selectedTypeFile — a nested holder name does not resolve and
   * vetoes (the same receipted bias).
   */
  static boolean staticImportShadowsSimpleName(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file, String simpleName) {
    java.util.regex.Matcher matcher = SINGLE_STATIC_IMPORT.matcher(
        SourceMetadataScannerFileExtracts.of(file).literalMaskedSource());
    boolean unresolvedShadows = false;
    while (matcher.find()) {
      String imported = SourceMetadataScannerState.normalizeAnnotationText(
          matcher.group(1));
      if (!imported.endsWith("." + simpleName)) {
        // The member-static form imports a member NAME — vacuous.
        continue;
      }
      String holder =
          imported.substring(0, imported.length() - simpleName.length() - 1);
      if (holderMemberTypeCanBind(scanner, holder, simpleName)) {
        return true;
      }
      if (!typeResolvesInScan(scanner, holder)) {
        unresolvedShadows = true;
      }
      // A resolved holder with no type member of the name is the
      // FIELD form — no veto from this line.
    }
    return unresolvedShadows;
  }

  /** True when the holder's file declares a member TYPE of the simple name. */
  static boolean holderMemberTypeCanBind(
      SourceMetadataScanner scanner, String holder, String simpleName) {
    for (SourceMetadataScannerState.SourceFile candidate : scanner.files()) {
      if (!candidate.typeName().equals(holder)) {
        continue;
      }
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(candidate)) {
        if (simpleName.equals(type.name())
            && (holder + "$" + simpleName)
                .equals(scanner.typeContaining(candidate, type.start()))) {
          return true;
        }
      }
    }
    return false;
  }

  /** True when a scanned file's top-level type IS the holder. */
  private static boolean typeResolvesInScan(
      SourceMetadataScanner scanner, String holder) {
    return scanner.files().stream()
        .anyMatch(candidate -> candidate.typeName().equals(holder));
  }

  private MintArbitration() {}
}
