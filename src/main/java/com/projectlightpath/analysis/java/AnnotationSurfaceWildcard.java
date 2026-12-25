package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.List;

/**
 * The wildcard trust-and-mark machinery of the annotation-surface
 * registry (#262 pilot, #268 generalization — a PMD-forced,
 * behavior-identical extraction from
 * {@code AnnotationSurfaceRegistry}).
 *
 * <p>TWO channels after #316 (the T-1 tier of the #264 rebuild):
 * <ul>
 * <li>LADDER (route value arms): a wildcard-bound simple spelling is
 *     adjudicated by {@link WildcardBindingResolution} —
 *     PROVEN_CANONICAL trusts with NO marker; SHADOWED and
 *     NOT_WILDCARD_BOUND keep the canonical-only fallback with NO
 *     marker; UNPROVABLE keeps the fallback, fires the per-kind
 *     marker, and carries the entry-gate abstention reasons on the
 *     fact-level {@code javacRouteAbstentionDiagnostics} slot.</li>
 * <li>LEGACY (#268 condition/profile lanes): the fragment-scoped probe
 *     of PR #263, preserved byte-identical (the #283 rebase-fold
 *     ruling); the generated matrices pin the probe and their ladder
 *     migration is the #264 follow-up charter. The cross-file
 *     SUPERCLASS-INHERITED namesake guard covers DIRECT superclasses
 *     only (owner ruling, 2026-12-18) — a multi-level walk stays the
 *     documented house residual (InheritedMemberNames' javadoc).</li>
 * </ul>
 */
final class AnnotationSurfaceWildcard {

  // ------------------------------------------------------------------
  // The LADDER channel (route value arms, #316). The LEGACY channel
  // below stays byte-identical for the condition/profile lanes
  // (#283 rebase-fold ruling).
  // ------------------------------------------------------------------

  /**
   * The ladder-gated trusted argument list, or NULL when the seam
   * does not PROVE the binding (#316/#317, PLAN-316 §4):
   * PROVEN_CANONICAL trusts the wildcard-bound simple occurrences,
   * EXCEPT those the INHERITED member-type shadow rejects (thread
   * 4973039330 — per-occurrence; the row's scope picks the arm:
   * BODY for method rows, HEADER for class-header rows) and those
   * NESTED inside another annotation's value (thread 4995032534 —
   * the wrapper's value is never the site's; the whole row declines
   * NULL and the marker rides the evidence seam). Every other verdict
   * keeps the caller's canonical fallback; the seam abstains for
   * shapes its not-yet-landed rungs own (the atomicity principle).
   * Since T-4 (#319) the seam consults the inherited shadow itself —
   * the loop-level drop is defense-in-depth (PLAN-319 §6). Since T-5
   * (#320) rung 6 collects static_on_demand suppliers; T-6 (#321)
   * restored the PROVEN baseline.
   */
  static List<String> ladderTrustedArguments(
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row,
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file, String owner, String rawBlock,
      SourceMetadataScannerState.MethodInfo method) {
    // The comment-aware sentinel runs FIRST, ABOVE THE VERDICT GATE —
    // a comment escape makes the block's textual parse untrustworthy,
    // so the trusted extraction declines (EMPTY) under EVERY verdict
    // and the canonical fallback is never reached with the wrapper's
    // argument in it. Since the round-21 B3 fold (thread 5028898969)
    // the decline is the CONSULT's structural re-adjudication, not
    // the raw sentinel — grammar-neutral escapes un-decline
    // (cells 6q-g/j/n). The nested-wrapper check below keeps its
    // post-verdict position (value-equivalent fallback, cell 6o).
    if (UnicodeEscapeStructureConsult.declinesAtSeam(file, rawBlock)) {
      return List.of();
    }
    // The fresh-eyes 6q-i fold: the in-literal second view is ALSO
    // hoisted above the verdict gate — a non-PROVEN adjudication
    // must not fall through to the null contract with an escaped
    // VALUE in the canonical arguments (the raw spelling would
    // re-mint); the A7 wildcard-bound guard keeps the explicit
    // lane's rows flowing (cell 6q-f).
    if (inLiteralEscapeInRowValues(row, file, rawBlock)) {
      return List.of();
    }
    WildcardBindingResolution.Adjudication adjudication = ladderVerdict(
        row, scanner, file, owner, rawBlock, method);
    if (adjudication.verdict() != WildcardBindingResolution.Verdict.PROVEN_CANONICAL) {
      return null;
    }
    // A wildcard-bound occurrence NESTED inside another annotation's
    // value is the WRAPPER's metadata (thread 4995032534, PLAN-321
    // §21.3): the WHOLE ROW declines (NULL) and the marker rides the
    // evidence seam below. A QUALIFIED nested spelling is the #262
    // canonical-import residual (unflagged).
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
          || AnnotationSurfaceRegistry.canonicalSet(row).contains(type)) {
        result.add(occurrence.arguments());
      }
    }
    return result;
  }

  /**
   * True when a row-typed occurrence's argument value carries an
   * in-literal Unicode escape on a WILDCARD-BOUND row: the guard is
   * the R10-1 single-type-import predicate AND the round-18 R18-1
   * on-demand containment over the canonical FQNs' package prefixes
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
    // Round-18 R18-1 (thread 5021041763, PLAN-321 §34.7 Option A):
    // wildcard-bound = an ON-DEMAND import covers one of the
    // canonical FQNs' packages. A no-import row is not wildcard-bound
    // (cell 6q-k); a qualified occurrence beside a wildcard import
    // stays in-scope (cell 6q-i). The on-demand package set is
    // computed ONCE per row (the OCR round-18 perf fold).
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
   * (#316/#317): the per-kind marker fires on the seam's UNPROVABLE
   * verdict and — since the round-17 A9/A10 hoists — on the ESCAPED
   * decline under EVERY verdict (never a silent value change). The
   * NESTED-wrapper decline keeps the round-5/round-10 shape: a
   * WILDCARD-BOUND PROVEN declines WITH the marker (thread
   * 4995032534); an EXPLICIT single-type-import PROVEN never carries
   * it (thread 5004770223, cell 6o). Reasons ride the evidence's
   * indexDiagnostics — fact-level visibility, EMPTY for a shape under
   * a healthy universe rather than a gap. Mirror-first discipline is
   * the caller's.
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
    boolean blockEscaped = UnicodeEscapeStructureConsult
        .declinesAtSeam(file, rawBlock);
    // Round-18 R18-4 (thread 5020841224): the escaped computation
    // mirrors the TRUST's hoisted order — sentinel and in-literal
    // view fire before the nested check, so a nested wrapper beside
    // an escaped value carries the unicode reason (the decline's
    // actual cause). Round-21 B3: blockEscaped rides the CONSULT —
    // the same predicate the trust gates on.
    boolean escaped = blockEscaped
        || inLiteralEscapeInRowValues(row, file, rawBlock);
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
    // (round-5 + round-10 R10-1, cell 6o): an explicit-import
    // PROVEN's fallback is value-equivalent and the label never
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
            // Rung 4's occurrence-site key (T-4, #319): for these
            // arms the occurrence site coincides with the row scope
            // (the T-8 lane arms will pass divergent keys).
            row.scope() == AnnotationSurfaceRegistry.Scope.CLASS_HEADER,
            method),
        row.simpleName(), AnnotationSurfaceRegistry.canonicalSet(row));
  }

  /**
   * The trust-and-mark value fallback's argument list (PR #263; the
   * follow-up charter is #264), or NULL when the probe declines:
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
          || AnnotationSurfaceRegistry.canonicalSet(row).contains(type)) {
        result.add(sources ? occurrence.source() : occurrence.arguments());
      }
    }
    return result;
  }

  /**
   * The wildcard-ambiguity abstention evidence for one value-arm site
   * (NONE when unambiguous). Visibility-only by the #209
   * javacRouteAbstention channel contract: marked facts keep their
   * textual values, certainty, status, limitation, and ID. The CODE
   * is per-kind (#268) — never the fail-closed abstention fields, so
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
   * The wildcard-canonical ambiguity probe (CodeRabbit round 2, PR
   * #263): TRUE when a simple-spelling occurrence is present, the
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
   * #340 CR4 (threads 4983002729 + 4983002778): the SET-PARAMETERIZED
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
    // scope-aware — round-5 trust-path shadow fix): (a) a same-CU
    // TOP-LEVEL type named X; (b) a MEMBER type named X in the
    // owner's enclosing chain (#246-B guard; JDK-4901280: a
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
    // #283-freeze LIFT (owner ruling, 2026-12-18): a CROSS-FILE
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
   * 6.4.1). Nested member namesakes are the #246-B guard's.
   * Delegates to the SHARED helper (#267 round 2, byte-equivalent).
   */
  private static boolean sameFileTopLevelNamesake(
      SourceMetadataScannerState.SourceFile file, String simpleName) {
    return RegistrationCallSiteTextualScanning.sameFileTopLevelNamesake(file, simpleName);
  }

  private AnnotationSurfaceWildcard() {}
}
