package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.List;

/**
 * The wildcard trust-and-mark machinery of the annotation-surface
 * registry (a PMD-forced, behavior-identical extraction from
 * {@code AnnotationSurfaceRegistry}).
 *
 * <p>TWO channels:
 * <ul>
 * <li>LADDER (route value arms): a wildcard-bound simple spelling is
 *     adjudicated by {@link WildcardBindingResolution} —
 *     PROVEN_CANONICAL trusts with NO marker; SHADOWED and
 *     NOT_WILDCARD_BOUND keep the canonical-only fallback with NO
 *     marker; UNPROVABLE keeps the fallback, fires the per-kind
 *     marker, and carries the entry-gate abstention reasons on the
 *     fact-level {@code javacRouteAbstentionDiagnostics} slot.</li>
 * <li>LEGACY (condition/profile lanes): the fragment-scoped probe,
 *     pinned by its generated matrices; migrating it to the ladder
 *     is the #264 follow-up charter. The cross-file
 *     SUPERCLASS-INHERITED namesake guard covers DIRECT superclasses
 *     only (owner ruling, 2026-12-18) — a multi-level walk stays the
 *     documented house residual (InheritedMemberNames' javadoc).</li>
 * </ul>
 */
final class AnnotationSurfaceWildcard {

  // ------------------------------------------------------------------
  // The LADDER channel (route value arms). The LEGACY channel
  // below stays byte-identical for the condition/profile lanes.
  // ------------------------------------------------------------------

  /**
   * The ladder-gated trusted argument list, or NULL when the seam
   * does not PROVE the binding:
   * PROVEN_CANONICAL trusts the wildcard-bound simple occurrences,
   * EXCEPT those the INHERITED member-type shadow rejects
   * (per-occurrence; the row's scope picks the arm:
   * BODY for method rows, HEADER for class-header rows) and those
   * NESTED inside another annotation's value
   * (the wrapper's value is never the site's; the whole row declines
   * NULL and the marker rides the evidence seam). Every other verdict
   * keeps the caller's canonical fallback; the seam abstains for
   * shapes its not-yet-landed rungs own (the atomicity principle).
   * The seam consults the inherited shadow itself — the loop-level
   * drop is defense-in-depth (PLAN-319 §6). Rung 6 collects
   * static_on_demand suppliers; the PROVEN baseline governs.
   */
  static List<String> ladderTrustedArguments(
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row,
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file, String owner, String rawBlock,
      SourceMetadataScannerState.MethodInfo method) {
    // 1. The escape-decline composition runs FIRST, ABOVE THE VERDICT
    // GATE: the CONSULT's structural decline (grammar-neutral
    // escapes un-decline) OR the in-literal second view (a
    // non-PROVEN adjudication must not fall through to the null
    // contract with an escaped VALUE in the canonical arguments)
    // declines (EMPTY) under EVERY verdict, so the canonical
    // fallback is never reached with the wrapper's argument in it.
    // 2. The nested-wrapper check below keeps its post-verdict
    // position (value-equivalent fallback, cell 6o).
    if (rowEscapeDeclined(row, file, rawBlock)) {
      return List.of();
    }
    WildcardBindingResolution.Adjudication adjudication = ladderVerdict(
        row, scanner, file, owner, rawBlock, method);
    if (adjudication.verdict() != WildcardBindingResolution.Verdict.PROVEN_CANONICAL) {
      return null;
    }
    // A wildcard-bound occurrence NESTED inside another annotation's
    // value is the WRAPPER's metadata: the WHOLE ROW declines (NULL)
    // and the marker rides the evidence seam below. A QUALIFIED
    // nested spelling stays the canonical-import residual
    // (unflagged).
    if (SourceMetadataScanner.simpleOccurrenceNestedInWrapperValue(
        rawBlock, row.simpleName(),
        AnnotationSurfaceRegistry.canonicalSet(row))) {
      return null;
    }
    List<String> result = new ArrayList<>();
    for (SourceMetadataScannerState.AnnotationOccurrence occurrence
        : SourceMetadataScanner.annotationOccurrences(rawBlock, row.simpleName())) {
      String type = SourceMetadataScanner.annotationType(occurrence.source());
      if (type.equals(row.simpleName())) {
        // Drop the shadowed simple
        // occurrence — the row's scope picks the inherited-shadow arm
        // (BODY for method rows, HEADER for class-header rows).
        if (InheritedMemberNames.inheritedMemberTypeNames(scanner, file, owner,
                row.scope() != AnnotationSurfaceRegistry.Scope.CLASS_HEADER)
            .contains(row.simpleName())) {
          continue;
        }
      }
      if (type.equals(row.simpleName())
          || AnnotationSurfaceRegistry.canonicalSet(row).contains(type)) {
        result.add(occurrence.arguments());
      }
    }
    return result;
  }

  /**
   * The escape-decline composition: TRUE when EITHER direct escape seam declines the row — the
   * CONSULT's structural decline OR the in-literal second view.
   * Both lanes (trust gate, ambiguity evidence) fire the SAME
   * predicate so the R18-4 ordering cannot drift between them.
   */
  private static boolean rowEscapeDeclined(
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row,
      SourceMetadataScannerState.SourceFile file,
      String rawBlock) {
    return UnicodeEscapeStructureConsult.declinesAtSeam(file, rawBlock)
        || inLiteralEscapeInRowValues(row, file, rawBlock);
  }

  /**
   * True when a row-typed occurrence's argument value carries an
   * in-literal Unicode escape on a WILDCARD-BOUND row: the guard is
   * the single-type-import predicate AND the on-demand containment
   * over the canonical FQNs' package prefixes
   * (an explicitly-imported OR not-wildcard-bound row never fires
   * the second view). The shadowed-occurrence skip is deliberately
   * NOT replicated — a shadowed escaped occurrence still declines.
   */
  private static boolean inLiteralEscapeInRowValues(
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row,
      SourceMetadataScannerState.SourceFile file,
      String rawBlock) {
    if (!WildcardBindingResolution.singleTypeImportFqns(
            file, row.simpleName()).isEmpty()) {
      return false;
    }
    // Wildcard-bound = an ON-DEMAND import covers one of the
    // canonical FQNs' packages. A no-import row is not wildcard-bound
    // (cell 6q-k); a qualified occurrence beside a wildcard import
    // stays in-scope (cell 6q-i). The on-demand package set is
    // computed ONCE per row.
    java.util.Set<String> onDemandPackages = new java.util.HashSet<>(
        WildcardBindingResolution.onDemandImportedPackages(file));
    boolean wildcardBound = AnnotationSurfaceRegistry.canonicalSet(row)
        .stream()
        .map(fqn -> fqn.substring(0, fqn.lastIndexOf('.')))
        .anyMatch(onDemandPackages::contains);
    if (!wildcardBound) {
      return false;
    }
    for (SourceMetadataScannerState.AnnotationOccurrence occurrence
        : SourceMetadataScanner.annotationOccurrences(
            rawBlock, row.simpleName())) {
      String type = SourceMetadataScanner.annotationType(occurrence.source());
      if ((type.equals(row.simpleName())
              || AnnotationSurfaceRegistry.canonicalSet(row).contains(type))
          && SourceMetadataScannerTextLayer09
              .containsUnicodeEscapeInLiteral(occurrence.arguments())) {
        return true;
      }
    }
    return false;
  }

  /**
   * The ladder-gated ambiguity evidence for one value-arm site
   * (PLAN-321 §21.3):
   * 1. the per-kind marker fires on the seam's UNPROVABLE verdict
   *    and on the ESCAPED decline under EVERY verdict (never a
   *    silent value change);
   * 2. the NESTED-wrapper decline stays WILDCARD-BOUND-ONLY: a
   *    WILDCARD-BOUND PROVEN declines WITH the marker; an EXPLICIT
   *    single-type-import PROVEN never carries it (cell 6o).
   * Reasons ride the evidence's indexDiagnostics — fact-level
   * visibility, EMPTY for a shape under a healthy universe rather
   * than a gap. Mirror-first discipline is the caller's.
   */
  static JavacAbstentionEvidence ladderAmbiguityEvidence(
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row,
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String owner, String rawBlock, String memberIdentity,
      SourceMetadataScannerState.MethodInfo method) {
    WildcardBindingResolution.Adjudication adjudication = ladderVerdict(
        row, scanner, file, owner, rawBlock, method);
    // The F1 visibility twin (6q-g): when the sentinel or in-literal
    // view declines the value, the evidence carries the unicode reason
    // under EVERY verdict; the adjudication's own reasons ride
    // alongside (deduplicated).
    boolean nested = SourceMetadataScanner
        .simpleOccurrenceNestedInWrapperValue(
            rawBlock, row.simpleName(),
            AnnotationSurfaceRegistry.canonicalSet(row));
    boolean escaped = rowEscapeDeclined(row, file, rawBlock);
    // The escaped computation mirrors the TRUST's hoisted order — the composed predicate
    // fires before the nested check, so a nested wrapper beside an
    // escaped value carries the unicode reason (the decline's
    // actual cause).
    if (escaped) {
      List<String> reasons = new ArrayList<>(
          List.of("unicode_escaped_annotation_head:" + row.simpleName()));
      for (String reason : adjudication.reasons()) {
        if (!reasons.contains(reason)) {
          reasons.add(reason);
        }
      }
      return new JavacAbstentionEvidence(
          markerCode(row.kind()), memberIdentity, reasons);
    }
    if (adjudication.verdict()
        == WildcardBindingResolution.Verdict.UNPROVABLE) {
      return new JavacAbstentionEvidence(
          markerCode(row.kind()), memberIdentity, adjudication.reasons());
    }
    if (adjudication.verdict()
        != WildcardBindingResolution.Verdict.PROVEN_CANONICAL) {
      return JavacAbstentionEvidence.NONE;
    }
    // The NESTED-only branch keeps the EXPLICIT-IMPORT gate
    // (cell 6o): an explicit-import PROVEN's fallback is value-equivalent and the label never
    // fires; a not-wildcard-bound row (6q-k) is NOT gated here.
    if (nested
        && WildcardBindingResolution.singleTypeImportFqns(
            file, row.simpleName()).isEmpty()) {
      return new JavacAbstentionEvidence(
          markerCode(row.kind()), memberIdentity,
          List.of("nested_wrapper_value_occurrence:"
              + row.simpleName()));
    }
    return JavacAbstentionEvidence.NONE;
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
            // Rung 4's occurrence-site key: for these
            // arms the occurrence site coincides with the row scope
            // (the T-8 lane arms will pass divergent keys).
            row.scope() == AnnotationSurfaceRegistry.Scope.CLASS_HEADER,
            method),
        row.simpleName(), AnnotationSurfaceRegistry.canonicalSet(row));
  }

  /**
   * The trust-and-mark value fallback's argument list, or NULL when
   * the probe declines:
   * when the wildcard probe's in-file shadowing checks pass, the
   * simple occurrences bind the ONE canonical package and their
   * arguments are TRUSTED. The caller keeps the
   * {@code route_values_wildcard_ambiguous} marker: the cross-file
   * shadow (the fragment boundary, #264) can still flip the binding.
   */
  static List<String> trustedArguments(
      SourceMetadataScanner scanner,
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row,
      SourceMetadataScannerState.SourceFile file, String owner, String rawBlock) {
    return trustedOccurrences(scanner, row, file, owner, rawBlock, false);
  }

  /**
   * The SOURCES channel of the trust-and-mark fold: the same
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
          || AnnotationSurfaceRegistry.canonicalSet(row).contains(type)) {
        result.add(sources ? occurrence.source() : occurrence.arguments());
      }
    }
    return result;
  }

  /**
   * The wildcard-ambiguity abstention evidence for one value-arm site
   * (NONE when unambiguous). Visibility-only by the
   * javacRouteAbstention channel contract: marked facts keep their
   * textual values, certainty, status, limitation, and ID. The CODE
   * is per-kind — never the fail-closed abstention fields, so
   * the caps fire exactly as before.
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
   * The wildcard-canonical ambiguity probe:\n   * TRUE when a simple-spelling occurrence is present, the
   * canonical policy DECLINED it, and the file carries an on-demand
   * import of one of the row's canonical packages — the binding is
   * genuinely ambiguous to the textual seam (JLS 6.4.1: a
   * same-package namesake wins over an on-demand import). A
   * wildcard-bound value is NOT error-typed on the framework
   * classpath — a mirror-disarmed fallback that drops it mints the
   * route at the WRONG path; the marker makes that loud.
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
   * The SET-PARAMETERIZED
   * core of the probe above — the same arms for a bare (simpleName,
   * canonical FQNs) pair instead of a registry row, so row-less
   * consumers share ONE implementation with every row consumer (the
   * drift rule). The row form delegates byte-identically.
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
    // An EXPLICIT single-type import — canonical or not — provably
    // wins the binding over the on-demand import (JLS 6.4.1): no
    // ambiguity, no marker.
    if (!SourceMetadataScanner.importedTypes(simpleName, file).isEmpty()) {
      return false;
    }
    // The IN-FILE namesake shadows also provably win (JLS 6.4.1/6.3,
    // scope-aware): (a) a same-CU
    // TOP-LEVEL type named X; (b) a MEMBER type named X in the
    // owner's enclosing chain (the member-type guard; JDK-4901280: a
    // SELF-member namesake does not shadow at its own header).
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
    // Owner ruling, 2026-12-18: a CROSS-FILE
    // SUPERCLASS-INHERITED member namesake provably wins over the
    // on-demand import (JLS 6.4.1) — DIRECT superclasses only;
    // multi-level walks are the documented house residual
    // (InheritedMemberNames resolves ONE level). Row-scope discipline:
    // BODY for method rows, HEADER for class headers. The same-package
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
   * A same-compilation-unit TOP-LEVEL type named {@code simpleName}
   * — in scope for the whole CU, above an on-demand import (JLS
   * 6.4.1). Nested member namesakes belong to the member-type guard.\n   * Delegates to the SHARED helper (byte-equivalent).
   */
  private static boolean sameFileTopLevelNamesake(
      SourceMetadataScannerState.SourceFile file, String simpleName) {
    return RegistrationCallSiteTextualScanning.sameFileTopLevelNamesake(file, simpleName);
  }

  private AnnotationSurfaceWildcard() {}
}
