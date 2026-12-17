package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.List;

/**
 * The wildcard trust-and-mark machinery of the annotation-surface
 * registry (#262 pilot, #268 generalization): the trusted
 * argument/source collectors and the per-kind visibility marker.
 * EXTRACTED from {@code AnnotationSurfaceRegistry} at #268 — a
 * PMD-forced, behavior-identical move (the registry's WMC crossed the
 * GodClass threshold when the condition/profile lane's source collector
 * landed beside the route argument collector; placement documented per
 * AGENTS).
 *
 * <p>TWO channels after the #264 rebase fold:
 * <ul>
 * <li>the LADDER channel (the route value arms): a wildcard-bound
 *     simple spelling is adjudicated by {@link WildcardBindingResolution}
 *     over the FULL type universe. PROVEN_CANONICAL trusts (arguments)
 *     with NO marker; SHADOWED keeps the canonical-only fallback with
 *     NO marker; UNPROVABLE keeps the fallback and fires the per-kind
 *     marker (the genuinely ambiguous shapes).</li>
 * <li>the LEGACY channel (the #268 condition/profile lanes): the
 *     fragment-scoped probe of PR #263, preserved BYTE-IDENTICAL by the
 *     #264 rebase fold — those lanes' generated matrices pin the
 *     probe's behavior (marker on every trusted value), and their
 *     resolution is a FOLLOW-UP charter (the lanes postdate #264 and
 *     were never in its scope; the fold records the dependency in
 *     PLAN-264 §2's stays-strict table).</li>
 * </ul>
 */
final class AnnotationSurfaceWildcard {

  // ------------------------------------------------------------------
  // The LADDER channel (the route value arms, #264).
  // ------------------------------------------------------------------

  /**
   * The ladder-gated trusted argument list, or NULL when the ladder
   * does not PROVE the binding. {@code method} is the occurrence's
   * MethodInfo for method-block sites (the type-parameter clause parses
   * lazily through the shared JavacTypeParameterClause); NULL is the
   * class-header-site spelling.
   */
  static List<String> trustedArguments(
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row,
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file, String owner, String rawBlock,
      SourceMetadataScannerState.MethodInfo method) {
    return ladderOccurrences(row, scanner, file, owner, rawBlock, method, false);
  }

  /**
   * The ladder verdict for one row's wildcard-bound spelling — the
   * full-universe successor of the #263 file-scoped probe (whose
   * checks became the ladder's rungs 1-2).
   */
  private static WildcardBindingResolution.Verdict ladderVerdict(
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row,
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file, String owner, String rawBlock,
      SourceMetadataScannerState.MethodInfo method) {
    boolean header = row.scope() == AnnotationSurfaceRegistry.Scope.CLASS_HEADER;
    return WildcardBindingResolution.adjudicate(
        new WildcardBindingResolution.Site(
            scanner, file, owner, rawBlock, header, header, method),
        row.simpleName(), AnnotationSurfaceRegistry.canonicalSet(row));
  }

  /**
   * The ladder channel's shared collector: the gate, then the filter.
   * R10-1: the ladder channel adds the APPLIED-POSITION selection —
   * a value-nested simple-spelled occurrence is not an application and
   * is never trusted (canonical-qualified occurrences stay admitted —
   * they carry their own identity). The LEGACY channel's
   * {@code collectTrusted} stays byte-identical (the #268/#283 pins).
   */
  private static List<String> ladderOccurrences(
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row,
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file, String owner, String rawBlock,
      SourceMetadataScannerState.MethodInfo method, boolean sources) {
    if (ladderVerdict(row, scanner, file, owner, rawBlock, method)
        != WildcardBindingResolution.Verdict.PROVEN_CANONICAL) {
      return null;
    }
    List<String> result = new ArrayList<>();
    for (SourceMetadataScannerState.AnnotationOccurrence occurrence
        : SourceMetadataScanner.annotationOccurrences(rawBlock, row.simpleName())) {
      String type = SourceMetadataScanner.annotationType(occurrence.source());
      if (AnnotationSurfaceRegistry.canonicalSet(row).contains(type)) {
        result.add(sources ? occurrence.source() : occurrence.arguments());
      } else if (type.equals(row.simpleName())
          && SourceMetadataScannerTextLayer09.appliedToEnd(rawBlock, occurrence)) {
        result.add(sources ? occurrence.source() : occurrence.arguments());
      }
    }
    return result;
  }

  /**
   * The ladder-gated ambiguity evidence: the per-kind marker fires ONLY
   * on the ladder's UNPROVABLE verdict — PROVEN and SHADOWED are
   * definite, nothing is ambiguous (the #264 narrowing).
   */
  static JavacAbstentionEvidence ambiguityEvidence(
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row,
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String owner, String rawBlock, String memberIdentity,
      SourceMetadataScannerState.MethodInfo method) {
    WildcardBindingResolution.Verdict verdict =
        ladderVerdict(row, scanner, file, owner, rawBlock, method);
    if (verdict == WildcardBindingResolution.Verdict.UNPROVABLE) {
      return new JavacAbstentionEvidence(
          markerCode(row.kind()), memberIdentity,
          WildcardBindingUniverse.universeHealthReasons(scanner));
    }
    // R10-1: a PROVEN binding whose simple occurrences are ALL
    // value-nested (none applied) is the old fallback's marked decline —
    // the value is withheld AND the marker kept (a silent drop would be
    // an invisible skip).
    if (verdict == WildcardBindingResolution.Verdict.PROVEN_CANONICAL
        && memberHasOnlyValueNestedOccurrences(row, rawBlock)) {
      return new JavacAbstentionEvidence(
          markerCode(row.kind()), memberIdentity,
          WildcardBindingUniverse.universeHealthReasons(scanner));
    }
    if (verdict != WildcardBindingResolution.Verdict.UNPROVABLE) {
      return JavacAbstentionEvidence.NONE;
    }
    // CR-…954 (the fact-level propagation): the health-gate reasons ride
    // the marker evidence's diagnostics — visible per fact, never a
    // scan-global diagnostic (the GROUP D ruling). EMPTY when the
    // universe is healthy (the ambiguity came from a shape, not a gap).
    return new JavacAbstentionEvidence(
        markerCode(row.kind()), memberIdentity,
        WildcardBindingUniverse.universeHealthReasons(scanner));
  }

  /**
   * R10-1: TRUE when the raw block carries simple-spelled occurrences
   * of the row's name and NONE of them is applied (all value-nested) —
   * the widened admission is empty while the occurrence is present.
   */
  private static boolean memberHasOnlyValueNestedOccurrences(
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row, String rawBlock) {
    boolean simplePresent = false;
    boolean anyApplied = false;
    for (SourceMetadataScannerState.AnnotationOccurrence occurrence
        : SourceMetadataScanner.annotationOccurrences(rawBlock, row.simpleName())) {
      if (!SourceMetadataScanner.annotationType(occurrence.source())
          .equals(row.simpleName())) {
        continue;
      }
      simplePresent = true;
      if (SourceMetadataScannerTextLayer09.appliedToEnd(rawBlock, occurrence)) {
        anyApplied = true;
      }
    }
    return simplePresent && !anyApplied;
  }

  // ------------------------------------------------------------------
  // The LEGACY channel (the #268 condition/profile lanes) — the
  // fragment-scoped probe of PR #263, preserved byte-identical by the
  // #264 rebase fold (behavior pinned by the lanes' generated matrices;
  // the ladder migration is a follow-up charter).
  // ------------------------------------------------------------------

  /**
   * The legacy probe's trusted argument list (#263 semantics): the
   * fragment-scoped in-file shadowing checks pass ⇒ the simple
   * occurrences' arguments are trusted, the marker stays on every
   * trusted value.
   */
  static List<String> legacyTrustedArguments(
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row,
      SourceMetadataScannerState.SourceFile file, String owner, String rawBlock) {
    return legacyOccurrences(row, file, owner, rawBlock, false);
  }

  /**
   * The legacy probe's trusted SOURCE spellings (#268's condition-lane
   * channel, #263 semantics): same gate, collecting sources.
   */
  static List<String> legacyTrustedSources(
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row,
      SourceMetadataScannerState.SourceFile file, String owner, String rawBlock) {
    return legacyOccurrences(row, file, owner, rawBlock, true);
  }

  /** The legacy channel's shared collector: the probe, then the filter. */
  private static List<String> legacyOccurrences(
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row,
      SourceMetadataScannerState.SourceFile file, String owner, String rawBlock,
      boolean sources) {
    if (!legacyProbe(row, file, owner, rawBlock)) {
      return null;
    }
    return collectTrusted(row, file, rawBlock, sources);
  }

  /**
   * The legacy probe's ambiguity evidence (#263 semantics): the marker
   * fires whenever the probe passes (every trusted value carries it —
   * the pre-#264 contract the condition/profile matrices pin).
   */
  static JavacAbstentionEvidence legacyAmbiguityEvidence(
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row,
      SourceMetadataScannerState.SourceFile file,
      String owner, String rawBlock, String memberIdentity) {
    return legacyProbe(row, file, owner, rawBlock)
        ? new JavacAbstentionEvidence(
            markerCode(row.kind()), memberIdentity, List.of())
        : JavacAbstentionEvidence.NONE;
  }

  /** The per-occurrence filter shared by both channels. */
  private static List<String> collectTrusted(
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row,
      SourceMetadataScannerState.SourceFile file, String rawBlock,
      boolean sources) {
    List<String> result = new ArrayList<>();
    for (SourceMetadataScannerState.AnnotationOccurrence occurrence
        : SourceMetadataScanner.annotationOccurrences(rawBlock, row.simpleName())) {
      String type = SourceMetadataScanner.annotationType(occurrence.source());
      if (type.equals(row.simpleName())
          || AnnotationSurfaceRegistry.canonicalSet(row).contains(type)) {
        result.add(sources ? occurrence.source() : occurrence.arguments());
      }
    }
    return result;
  }

  /**
   * The wildcard-canonical ambiguity probe (CodeRabbit round 2,
   * PR #263): TRUE when a simple-spelling occurrence of the row's name
   * is present in the raw block, the canonical policy DECLINED it (no
   * simple-bound canonical occurrence), and the file carries an
   * on-demand import of one of the row's canonical packages — the
   * fragment-scoped in-file shadowing checks govern (the cross-file
   * residual the #264 ladder closes in the chartered lanes; the
   * condition/profile lanes keep it by the rebase-fold ruling).
   */
  static boolean legacyProbe(
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row,
      SourceMetadataScannerState.SourceFile file, String owner, String rawBlock) {
    boolean canonicalSimple = SourceMetadataScanner.canonicalAnnotationOccurrences(
            file, owner, rawBlock, row.simpleName(),
            AnnotationSurfaceRegistry.canonicalSet(row),
            row.scope() == AnnotationSurfaceRegistry.Scope.CLASS_HEADER)
        .stream()
        .anyMatch(occurrence -> SourceMetadataScanner.annotationType(occurrence.source())
            .equals(row.simpleName()));
    if (canonicalSimple) {
      return false;
    }
    if (!SourceMetadataScanner.importedTypes(row.simpleName(), file).isEmpty()) {
      return false;
    }
    if (sameFileTopLevelNamesake(file, row.simpleName())) {
      return false;
    }
    if (row.scope() == AnnotationSurfaceRegistry.Scope.CLASS_HEADER
        ? SourceMetadataScanner.memberTypeShadowsImportForHeader(
            file, row.simpleName(), owner)
        : SourceMetadataScanner.memberTypeShadowsImportFor(
            file, row.simpleName(), owner)) {
      return false;
    }
    boolean simplePresent = SourceMetadataScanner
        .annotationOccurrences(rawBlock, row.simpleName()).stream()
        .anyMatch(occurrence -> SourceMetadataScanner
            .annotationType(occurrence.source()).equals(row.simpleName()));
    if (!simplePresent) {
      return false;
    }
    return row.canonicalFqns().stream()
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

  /** The per-kind visibility-only wildcard marker code. */
  private static String markerCode(AnnotationSurfaceRegistry.Kind kind) {
    return switch (kind) {
      case PROFILE_CLASS, PROFILE_METHOD -> "profile_values_wildcard_ambiguous";
      case CONDITION_CLASS, CONDITION_METHOD -> "condition_values_wildcard_ambiguous";
      default -> "route_values_wildcard_ambiguous";
    };
  }

  private AnnotationSurfaceWildcard() {}
}