package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.List;

/**
 * The wildcard trust-and-mark machinery of the annotation-surface
 * registry (#262 pilot, #268 generalization): the wildcard-canonical
 * ambiguity probe, the trusted argument/source collectors, and the
 * per-kind visibility marker. EXTRACTED from
 * {@code AnnotationSurfaceRegistry} at #268 — a PMD-forced,
 * behavior-identical move (the registry's WMC crossed the GodClass
 * threshold when the condition/profile lane's source collector landed
 * beside the route argument collector; placement documented per
 * AGENTS).
 *
 * <p>TWO channels after #316 (the T-1 tier of the #264 rebuild):
 * <ul>
 * <li>the LADDER channel (the route value arms): a wildcard-bound
 *     simple spelling is adjudicated by
 *     {@link WildcardBindingResolution} — PROVEN_CANONICAL trusts
 *     with NO marker; SHADOWED and NOT_WILDCARD_BOUND keep the
 *     canonical-only fallback with NO marker; UNPROVABLE keeps the
 *     fallback, fires the per-kind marker, and carries the
 *     entry-gate abstention reasons on the fact-level
 *     {@code javacRouteAbstentionDiagnostics} slot. At T-1 the
 *     not-yet-landed rungs stub ABSTAIN (the atomicity principle);
 *     T-2/T-3 land definite SHADOWED rungs (the same-package
 *     binary/source namesakes — declined, unmarked); T-4 (#319)
 *     lands rungs 2b (the type-parameter clause tri-state) and 4
 *     (the enclosing-chain inherited-member walk — the seam now
 *     answers the inherited shadow itself); T-6's PROVEN baseline
 *     restores the wildcard trust.</li>
 * <li>the LEGACY channel (the #268 condition/profile lanes): the
 *     fragment-scoped probe of PR #263, preserved byte-identical by
 *     the #283 rebase-fold ruling — those lanes' generated matrices
 *     pin the probe's behavior, and their ladder migration is a
 *     follow-up charter. The cross-file SUPERCLASS-INHERITED
 *     namesake miss is CLOSED FOR DIRECT SUPERCLASSES (the #283
 *     freeze lifted by the owner, 2026-12-18):
 *     canonicalAmbiguity's provably-wins ladder gained the inherited
 *     member-type shadow arm, matching the canonical lookup and the
 *     ladder trust loop. A namesake declared on a MORE DISTANT
 *     superclass (a grandparent and beyond) remains OUTSIDE the
 *     guard — InheritedMemberNames resolves ONE level (the AGENTS
 *     site-filter precedent; the multi-level walk stays the
 *     documented house residual, InheritedMemberNames' own javadoc).
 *     The #264 charter still owns the lanes' ladder MIGRATION; the
 *     generated matrices are untouched (no cell covered the
 *     inherited shape).</li>
 * </ul>
 */
final class AnnotationSurfaceWildcard {

  // ------------------------------------------------------------------
  // The LADDER channel (the route value arms, #316 — the T-1 tier of
  // the #264 rebuild). The LEGACY channel below stays byte-identical
  // for the condition/profile lanes (the #283 rebase-fold ruling:
  // their generated matrices pin the legacy probe; ladder migration
  // is a follow-up charter).
  // ------------------------------------------------------------------

  /**
   * The ladder-gated trusted argument list, or NULL when the
   * adjudication seam does not PROVE the binding (#316/#317, the
   * T-1/T-2 tiers of #264, PLAN-316 §4): PROVEN_CANONICAL trusts the
   * wildcard-bound simple occurrences
   * (arguments) — EXCEPT the occurrences the INHERITED member-type
   * shadow rejects (#301 CR round 3, thread 4973039330): a
   * superclass-declared namesake makes the simple spelling bind the
   * member type, and TRUSTING its value would surface a foreign value
   * as a definite route fact (the canonical lookup already rejects it;
   * the trust loop must agree). The drop is per-occurrence with the
   * row's scope (BODY for method rows — the owner's own inherited
   * members; HEADER for class-header rows — the enclosing chain
   * only); every other occurrence is kept unchanged, and a literal
   * with no inherited shadow is still returned. Every other verdict
   * keeps the caller's canonical fallback. The seam abstains for
   * every shape its not-yet-landed rungs own (the atomicity
   * principle) — the single-type import arm is the only PROVEN path
   * in the #316–#319 interim (rungs 3, 4, and 5 answer definite
   * SHADOWED — declined, never trusted), and a shape the canonical
   * policy already admitted yields the same values either way. Since
   * T-4 (#319) the SEAM consults the inherited member-type shadow
   * itself (rung 4) — a shadowed site answers SHADOWED and this
   * loop-level drop is DEFENSE-IN-DEPTH (behaviorally equivalent;
   * the ISR walk's fail-open prefix divergence is the registered
   * disposition, PLAN-319 §6). Since T-5 (#320) rung 6's
   * STATIC-ON-DEMAND arm collects
   * {@code static_on_demand_supplier:<P>} at the guard when the
   * on-demand base supplies — or may supply — the name (the
   * type-on-demand/package-on-demand flavors and the PROVEN
   * baseline stay T-6's).
   */
  static List<String> ladderTrustedArguments(
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row,
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file, String owner, String rawBlock,
      SourceMetadataScannerState.MethodInfo method) {
    WildcardBindingResolution.Adjudication adjudication = ladderVerdict(
        row, scanner, file, owner, rawBlock, method);
    if (adjudication.verdict() != WildcardBindingResolution.Verdict.PROVEN_CANONICAL) {
      return null;
    }
    List<String> result = new ArrayList<>();
    for (SourceMetadataScannerState.AnnotationOccurrence occurrence
        : SourceMetadataScanner.annotationOccurrences(rawBlock, row.simpleName())) {
      String type = SourceMetadataScanner.annotationType(occurrence.source());
      if (type.equals(row.simpleName())) {
        // #301 CR round 3 (thread 4973039330): drop the shadowed simple
        // occurrence — the row's scope picks the inherited-shadow arm
        // (BODY for method rows, HEADER for class-header rows).
        if (InheritedMemberNames.inheritedMemberTypeNames(scanner, file, owner,
                row.scope() != AnnotationSurfaceRegistry.Scope.CLASS_HEADER)
            .contains(row.simpleName())) {
          continue;
        }
      }
      if (type.equals(row.simpleName())
          || (AnnotationSurfaceRegistry.canonicalSet(row).contains(type)
              // A root-shadowed qualified spelling never contributes
              // values (JLS 6.5.2/6.5.5.1 — the root binds through an
              // in-scope type); the header scope follows the row's own.
              && QualifiedCanonicalResolution
                  .qualifiedCanonicalRootShadowVerdict(
                      scanner, file, owner,
                      row.scope() == AnnotationSurfaceRegistry.Scope.CLASS_HEADER,
                      type)
                  == QualifiedCanonicalResolution.Verdict.NONE
              // The type-parameter GHOST guard: the parsed
              // view must BACK the raw qualified occurrence — the FULL
              // canonical name matched, count-compared; the ghost's
              // arguments never mint as trusted values.
              && qualifiedOccurrenceBacked(
                  scanner, row, file, owner, method, rawBlock, type))) {
        result.add(occurrence.arguments());
      }
    }
    return result;
  }

  /**
   * The qualified GHOST guard's per-name verdict (the round-20 guard,
   * the round-21 anchor threading; the lint budget's extraction out of
   * {@code ladderTrustedArguments}): TRUE when the raw qualified
   * occurrence is BACKED by the mirror's parsed view — the FULL
   * canonical name matched, count-compared, MEMBER-ANCHORED for method
   * rows, OWNER-ANCHORED for class-header rows (method null — the
   * type's own annotations are the header occurrence's backing
   * surface). Escape-free files, null-scanner callers, and off-lane
   * shapes keep the pre-guard behavior exactly (TRUE — the guard
   * never declines off-lane).
   */
  private static boolean qualifiedOccurrenceBacked(
      SourceMetadataScanner scanner,
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row,
      SourceMetadataScannerState.SourceFile file, String owner,
      SourceMetadataScannerState.MethodInfo method, String rawBlock,
      String qualifiedName) {
    if (scanner == null
        || !MintArbitrationImportGuards.unicodeEscapeOutsideImports(
            scanner, file)
        || (method == null
            && !(row.scope() == AnnotationSurfaceRegistry.Scope.CLASS_HEADER
                && owner != null))) {
      return true;
    }
    int qualifiedCount = (int) SourceMetadataScanner
        .annotationOccurrences(rawBlock, row.simpleName()).stream()
        .filter(occurrence -> SourceMetadataScanner
            .annotationType(occurrence.source()).equals(qualifiedName))
        .count();
    return EscapeMemberCorrespondence
        .parsedQualifiedAnnotationBacksOccurrenceMemoized(
            scanner, file, owner,
            method == null ? null : method.name(),
            method == null ? null : "method", qualifiedName,
            qualifiedCount);
  }

  /**
   * The ladder-gated ambiguity evidence for one value-arm site
   * (#316/#317): the per-kind marker fires ONLY on the seam's
   * UNPROVABLE verdict — PROVEN_CANONICAL and SHADOWED are definite,
   * NOT_WILDCARD_BOUND is a plain decline, nothing is ambiguous. The
   * collected reasons ride the evidence's
   * indexDiagnostics — fact-level visibility through the
   * {@code javacRouteAbstentionDiagnostics} attribute, EMPTY when the
   * abstention is a shape under a healthy universe rather than a
   * gap. The mirror-first
   * discipline is the caller's: an authoritative mirror answer
   * bypasses this fold entirely.
   */
  static JavacAbstentionEvidence ladderAmbiguityEvidence(
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row,
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String owner, String rawBlock, String memberIdentity,
      SourceMetadataScannerState.MethodInfo method) {
    WildcardBindingResolution.Adjudication adjudication = ladderVerdict(
        row, scanner, file, owner, rawBlock, method);
    if (adjudication.verdict() != WildcardBindingResolution.Verdict.UNPROVABLE) {
      return JavacAbstentionEvidence.NONE;
    }
    return new JavacAbstentionEvidence(
        markerCode(row.kind()), memberIdentity, adjudication.reasons());
  }

  /**
   * One ladder adjudication for a row's simple spelling. Deterministic
   * in the site inputs (the scanner slot resets per entry), so
   * separate trust/marker consults are safe; only the returned
   * snapshot is consumed — never the live field.
   */
  private static WildcardBindingResolution.Adjudication ladderVerdict(
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row,
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file, String owner,
      String rawBlock, SourceMetadataScannerState.MethodInfo method) {
    return WildcardBindingResolution.adjudicate(
        new WildcardBindingResolution.Site(
            scanner, file, owner, rawBlock,
            row.scope() == AnnotationSurfaceRegistry.Scope.CLASS_HEADER,
            // Rung 4's occurrence-site key (T-4, #319): for these
            // arms the occurrence site coincides with the row scope
            // (the T-8 lane arms will pass divergent keys).
            row.scope() == AnnotationSurfaceRegistry.Scope.CLASS_HEADER,
            method),
        row.simpleName(), AnnotationSurfaceRegistry.canonicalSet(row));
  }

  /**
   * The trust-and-mark value fallback's argument list (the owner
   * direction, PR #263; the follow-up charter is #264), or NULL when the
   * probe declines: when the wildcard probe's in-file shadowing checks
   * pass, the simple occurrences bind the ONE canonical package — their
   * arguments (plus the qualified-canonical ones') are TRUSTED for
   * value extraction instead of dropped. The caller keeps the
   * {@code route_values_wildcard_ambiguous} marker: the cross-file
   * same-package/inherited shadow (the fragment boundary, #264) can
   * still flip the binding.
   */
  static List<String> trustedArguments(
      SourceMetadataScanner scanner,
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row,
      SourceMetadataScannerState.SourceFile file, String owner, String rawBlock) {
    return trustedOccurrences(scanner, row, file, owner, rawBlock, false);
  }

  /**
   * The SOURCES channel of the trust-and-mark fold (#268): the same
   * probe, collecting the occurrence SOURCE spellings (the condition
   * lane's evidence shape) instead of the argument texts. NULL when the
   * probe declines — the caller falls back to the canonical occurrence
   * sources.
   */
  static List<String> trustedSources(
      SourceMetadataScanner scanner,
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row,
      SourceMetadataScannerState.SourceFile file, String owner, String rawBlock) {
    return trustedOccurrences(scanner, row, file, owner, rawBlock, true);
  }

  /** The shared collector: the probe, then the per-occurrence filter. */
  private static List<String> trustedOccurrences(
      SourceMetadataScanner scanner,
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row,
      SourceMetadataScannerState.SourceFile file, String owner, String rawBlock,
      boolean sources) {
    if (!canonicalAmbiguity(scanner, row, file, owner, rawBlock)) {
      return null;
    }
    List<String> result = new ArrayList<>();
    for (SourceMetadataScannerState.AnnotationOccurrence occurrence
        : SourceMetadataScanner.annotationOccurrences(rawBlock, row.simpleName())) {
      String type = SourceMetadataScanner.annotationType(occurrence.source());
      if (type.equals(row.simpleName())
          || (AnnotationSurfaceRegistry.canonicalSet(row).contains(type)
              // Trusted-sources sibling of the value-arm root-shadow
              // filter above (JLS 6.5.2/6.5.5.1); the collectors keep
              // their own identical filter call by the reviewed
              // reference shape (extraction would couple the two
              // collectors' loops for no behavior change).
              && QualifiedCanonicalResolution
                  .qualifiedCanonicalRootShadowVerdict(
                      scanner, file, owner,
                      row.scope() == AnnotationSurfaceRegistry.Scope.CLASS_HEADER,
                      type)
                  == QualifiedCanonicalResolution.Verdict.NONE)) {
        result.add(sources ? occurrence.source() : occurrence.arguments());
      }
    }
    return result;
  }

  /**
   * The wildcard-ambiguity abstention evidence for one value-arm site
   * (NONE when unambiguous). Visibility-only by the #209
   * javacRouteAbstention channel contract: the marked facts keep their
   * textual values, certainty, status, limitation, and ID. The CODE is
   * per-kind (#268): the route rows keep
   * {@code route_values_wildcard_ambiguous}; the condition/profile rows
   * carry {@code profile_values_wildcard_ambiguous} /
   * {@code condition_values_wildcard_ambiguous} under their own
   * attribute families — never the fail-closed abstention fields, so
   * the #202 caps fire exactly as before.
   */
  static JavacAbstentionEvidence ambiguityEvidence(
      SourceMetadataScanner scanner,
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row,
      SourceMetadataScannerState.SourceFile file,
      String owner, String rawBlock, String memberIdentity) {
    return canonicalAmbiguity(scanner, row, file, owner, rawBlock)
        ? new JavacAbstentionEvidence(
            markerCode(row.kind()), memberIdentity, List.of())
        : JavacAbstentionEvidence.NONE;
  }

  /** The per-kind visibility-only wildcard marker code. */
  private static String markerCode(AnnotationSurfaceRegistry.Kind kind) {
    return switch (kind) {
      case PROFILE_CLASS, PROFILE_METHOD -> "profile_values_wildcard_ambiguous";
      case CONDITION_CLASS, CONDITION_METHOD -> "condition_values_wildcard_ambiguous";
      default -> "route_values_wildcard_ambiguous";
    };
  }

  /**
   * The wildcard-canonical ambiguity probe (CodeRabbit round 2,
   * PR #263): TRUE when a simple-spelling occurrence of the row's name
   * is present in the raw block, the canonical policy DECLINED it (no
   * simple-bound canonical occurrence), and the file carries an
   * on-demand import of one of the row's canonical packages — the
   * simple name MAY bind canonically at runtime (JLS 6.4.1: a
   * same-package namesake wins over an on-demand import, so the
   * binding is genuinely ambiguous to the textual seam). A
   * wildcard-bound value is NOT error-typed when the framework is on
   * the compilation classpath: the runtime value is real, and a
   * mirror-disarmed fallback that drops it mints the route at the
   * WRONG path — the marker below makes that manifestation loud.
   */
  static boolean canonicalAmbiguity(
      SourceMetadataScanner scanner,
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row,
      SourceMetadataScannerState.SourceFile file, String owner, String rawBlock) {
    return canonicalAmbiguity(scanner, row.simpleName(),
        AnnotationSurfaceRegistry.canonicalSet(row),
        row.scope() == AnnotationSurfaceRegistry.Scope.CLASS_HEADER,
        file, owner, rawBlock);
  }

  /**
   * #340 CR4 (threads 4983002729 + 4983002778): the SET-PARAMETERIZED
   * core of the probe above — the same arms for a bare (simpleName,
   * canonical FQNs) pair instead of a registry row, so the
   * {@code @VetoedProducer} veto (no row exists) and the gate's
   * jakarta-only {@code @Inject} eligibility consult (the row carries
   * javax too) share ONE implementation with every row consumer (the
   * drift rule). The row form delegates byte-identically.
   * {@code @VetoedProducer} veto's consult
   * (ArcVetoScanning.isArcVetoedProducerMethod) is live in this tree
   * — its consumer is not yet wired.
   */
  static boolean canonicalAmbiguity(
      SourceMetadataScanner scanner, String simpleName,
      java.util.Set<String> canonicalFqns, boolean headerScoped,
      SourceMetadataScannerState.SourceFile file, String owner, String rawBlock) {
    boolean canonicalSimple = SourceMetadataScanner.canonicalAnnotationOccurrences(
            scanner,
            headerScoped ? InheritedShadowScope.HEADER : InheritedShadowScope.BODY,
            file, owner, rawBlock, simpleName,
            canonicalFqns,
            headerScoped)
        .stream()
        .anyMatch(occurrence -> SourceMetadataScanner.annotationType(occurrence.source())
            .equals(simpleName));
    if (canonicalSimple) {
      return false;
    }
    // CodeRabbit round 3 (PR #263): an EXPLICIT single-type import of the
    // simple name — canonical or not — provably wins the binding over
    // the on-demand import (JLS 6.4.1: single-type beats on-demand), so
    // the wildcard is not the binding force and there is no ambiguity.
    // (A canonical import already returned false above; a noncanonical
    // one makes the binding provably NOT canonical — no marker.)
    if (!SourceMetadataScanner.importedTypes(simpleName, file).isEmpty()) {
      return false;
    }
    // CodeRabbit round 5 (the trust-path shadow fix, a Major): the
    // IN-FILE namesake shadows also provably win over the on-demand
    // import, and TRUSTING a shadowed occurrence fabricates its value.
    // Two forms, scope-aware (JLS 6.4.1/6.3):
    // (a) a same-compilation-unit TOP-LEVEL type named X — in scope for
    //     the whole CU, above the on-demand form;
    // (b) a MEMBER type named X in the occurrence owner's enclosing
    //     chain — the #246-B guard, body-scoped for method blocks,
    //     header-scoped for class headers (JDK-4901280: a SELF-member
    //     namesake does not shadow at its own header).
    if (sameFileTopLevelNamesake(file, simpleName)) {
      return false;
    }
    if (headerScoped
        ? SourceMetadataScanner.memberTypeShadowsImportForHeader(
            file, simpleName, owner)
        : SourceMetadataScanner.memberTypeShadowsImportFor(
            file, simpleName, owner)) {
      return false;
    }
    // #283-freeze LIFT (owner ruling, 2026-12-18 — the PR-#335 round-3
    // residual closed for DIRECT superclasses): a CROSS-FILE
    // SUPERCLASS-INHERITED member namesake also provably wins the
    // binding over the on-demand
    // import (JLS 6.4.1: inherited members sit above on-demand
    // imports), so the wildcard is not the binding force — the same
    // arm the canonical lookup and the ladder trust loop already
    // apply. Row-scope discipline: BODY for method rows (the owner's
    // own inherited members), HEADER for class-header rows (the
    // enclosing chain only). No generated matrix cell covers this
    // shape (the check ran before the lift); the same-package
    // cross-file namesake keeps its deliberate admit-with-marker
    // re-baseline (axis 10b).
    if (InheritedMemberNames.inheritedMemberTypeNames(scanner, file, owner,
            !headerScoped)
        .contains(simpleName)) {
      return false;
    }
    boolean simplePresent = SourceMetadataScanner.annotationOccurrences(rawBlock, simpleName)
        .stream()
        .anyMatch(occurrence -> SourceMetadataScanner.annotationType(occurrence.source())
            .equals(simpleName));
    if (!simplePresent) {
      return false;
    }
    return canonicalFqns.stream()
        .map(fqn -> fqn.substring(0, fqn.lastIndexOf('.')))
        .anyMatch(SourceMetadataScanner.onDemandImportPackages(file)::contains);
  }

  /**
   * A same-compilation-unit TOP-LEVEL type named {@code simpleName} (a
   * declaration not nested inside any other declared type) — in scope
   * for the whole compilation unit, ranking above an on-demand import
   * (JLS 6.4.1). Nested member namesakes are NOT top-level; their
   * scope-aware handling is the #246-B guard. Delegates to the SHARED
   * helper (#267 implementation-review round 2: the byte-equivalent
   * private twins deduped — behavior-identical).
   */
  private static boolean sameFileTopLevelNamesake(
      SourceMetadataScannerState.SourceFile file, String simpleName) {
    return RegistrationCallSiteTextualScanning.sameFileTopLevelNamesake(file, simpleName);
  }

  private AnnotationSurfaceWildcard() {}
}
