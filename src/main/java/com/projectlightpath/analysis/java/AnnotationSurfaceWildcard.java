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
 *     fall-through was the stub abstention; since T-6 (#321) it is
 *     gated by rung 8's PROVEN baseline;
 *     T-2/T-3 land definite SHADOWED rungs (the same-package
 *     binary/source namesakes — declined, unmarked); T-4 (#319)
 *     lands rungs 2b (the type-parameter clause tri-state) and 4
 *     (the enclosing-chain inherited-member walk — the seam now
 *     answers the inherited shadow itself); rung 8's PROVEN baseline
 *     (T-6, #321)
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
   * baseline landed at T-6, #321). Since the round-5 fold
   * (thread 4995032534) a wildcard-bound occurrence NESTED inside
   * another annotation's value is EXCLUDED from the trust — the
   * wrapper's value is never the site's route metadata; the row
   * declines whole (NULL) and the marker rides the evidence seam.
   */
  static List<String> ladderTrustedArguments(
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row,
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file, String owner, String rawBlock,
      SourceMetadataScannerState.MethodInfo method) {
    // The fresh-eyes F1/6q-h fold: the comment-aware sentinel runs
    // FIRST, ABOVE THE VERDICT GATE — a comment escape makes the
    // whole block's TEXTUAL parse untrustworthy (javac translates
    // the escape before comment recognition; the canonical
    // occurrence scan ran on the stripped view and may collect the
    // comment-activated wrapper's argument as a bare annotation),
    // so the trusted extraction declines (EMPTY list) under EVERY
    // verdict and the null-contract canonical fallback is never
    // reached with the wrapper's argument in it. The NESTED-wrapper
    // check below keeps its post-verdict position (its canonical
    // fallback is value-equivalent — the wrapper value is masked
    // from the canonical scan, cell 6o's pin).
    // The round-21 B3 fold (thread 5028898969, the owner's OPTION-A
    // ruling): the decline is no longer the raw-text sentinel alone —
    // the consult (UnicodeEscapeStructureConsult) re-adjudicates it
    // against javac's own parse in BOTH views (raw-neutralized and
    // folded): only a STRUCTURAL-SYMMETRIC annotation disagreement
    // (or an errored parse, R3 fail-closed) declines; the
    // grammar-neutral escape class un-declines (cells 6q-g/6q-j/6q-n).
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
    // The CodeRabbit round-5 F-cr5-3 fold (thread 4995032534,
    // PLAN-321 §21.3): a wildcard-bound occurrence NESTED inside
    // ANOTHER annotation's value (@WrapPath(@Path("/leak"))) is
    // the WRAPPER's metadata, never the class's or method's —
    // proving the nested binding canonical does not make its
    // value route metadata. The WHOLE ROW declines (the pre-T-6
    // parity, per-row): the caller keeps the canonical fallback
    // and the marker rides the evidence seam below. A QUALIFIED
    // nested spelling is the #262 canonical-import residual
    // (unflagged); the direct wildcard-bound annotations keep the
    // PROVEN trust (the predicate stays silent with no wrapper).
    if (SourceMetadataScanner.simpleOccurrenceNestedInWrapperValue(
        rawBlock, row.simpleName(),
        AnnotationSurfaceRegistry.canonicalSet(row))) {
      return null;
    }
    // The CodeRabbit round-13 R13-1 / round-15 R15-1 folds: the
    // ANY-ESCAPE sentinel and the round-17 in-literal second view
    // moved ABOVE the verdict gate (the F1/6q-i folds at the
    // method head) — nothing remains here.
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
   * The R17-6/A4/A7 second-view consult: true when a row-typed
   * occurrence's argument value carries an in-literal Unicode
   * escape on a WILDCARD-BOUND row — the guard is the R10-1
   * single-type-import predicate AND the round-18 R18-1 onDemand
   * containment over the canonical FQNs' package prefixes (an
   * explicitly-imported OR not-wildcard-bound row never fires
   * the second view). The occurrence filter
   * mirrors the trust loop's type check; the shadowed-occurrence
   * skip is deliberately NOT replicated — a shadowed escaped
   * occurrence still declines, the fail-closed over-decline
   * receipted with the sentinel's whole-row discipline.
   */
  private static boolean inLiteralEscapeInRowValues(
      AnnotationSurfaceRegistry.AnnotationSurfaceRow row,
      SourceMetadataScannerState.SourceFile file,
      String rawBlock) {
    if (!WildcardBindingResolution.singleTypeImportFqns(
            file, row.simpleName()).isEmpty()) {
      return false;
    }
    // The round-18 R18-1 fold (thread 5021041763, PLAN-321
    // §34.7 Option A): the wildcard-bound check — the row is
    // in-scope only when an ON-DEMAND import covers one of the
    // canonical FQNs' packages. A row with NO imports at all is
    // not wildcard-bound (the fully-qualified no-import form
    // keeps its canonical fallback, cell 6q-k); a qualified
    // occurrence beside a wildcard import stays in-scope (cell
    // 6q-i unchanged — the containment is the spelling-blind
    // half, deliberately not entryDecline's simplePresent).
    // The OCR round-18 perf fold: the on-demand package set is
    // computed ONCE per row (the per-FQN recomputation was the
    // low-severity finding — N parses per canonical FQN).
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
   * (#316/#317): the per-kind marker fires on the seam's
   * UNPROVABLE verdict, and — since the round-17 A9/A10 hoists —
   * on the ESCAPED decline under EVERY verdict (the comment-aware
   * sentinel or the in-literal second view suppressed the value;
   * the abstention must be visible whether the binding proved or
   * abstained, never a silent value change). The NESTED-wrapper
   * decline keeps the round-5/round-10 shape: a PROVEN binding
   * that is WILDCARD-BOUND with a wildcard-bound occurrence
   * nested inside a wrapper's value declines WITH the marker
   * (thread 4995032534); an EXPLICIT single-type-import PROVEN
   * never carries it (thread 5004770223, cell 6o — the label is
   * wrong for a definite binding whose value-equivalent fallback
   * survived). The collected reasons ride the evidence's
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
    // The F1 fold's visibility twin (the fresh-eyes 6q-g finding):
    // when the comment-aware sentinel or the in-literal second
    // view declines the value (ladderTrustedArguments returns
    // empty under EVERY verdict — both checks hoisted above its
    // verdict gate), the evidence carries the unicode reason under
    // EVERY verdict too — the abstention must be visible whether
    // the binding itself proved or abstained; the adjudication's
    // own reasons ride alongside (deduplicated).
    boolean nested = SourceMetadataScanner
        .simpleOccurrenceNestedInWrapperValue(
            rawBlock, row.simpleName(),
            AnnotationSurfaceRegistry.canonicalSet(row));
    boolean blockEscaped = UnicodeEscapeStructureConsult
        .declinesAtSeam(file, rawBlock);
    // The round-18 R18-4 fold (thread 5020841224): the evidence's
    // escaped computation mirrors the TRUST's hoisted order — the
    // sentinel and the in-literal view fire BEFORE the nested
    // check there, so a nested wrapper beside an escaped value
    // declined via the ESCAPE carries the unicode reason here
    // (the decline's actual cause), never a divergent nested
    // reason; the nested-only branch (no escape) is unchanged.
    // The round-21 B3 fold: blockEscaped rides the CONSULT (the
    // same predicate ladderTrustedArguments gates on — the two
    // seams agree by construction); the grammar-neutral escape
    // class un-declines and carries NO unicode reason.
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
    // The round-5 F-cr5-3 exception (thread 4995032534) + the
    // round-10 R10-1 fold (thread 5004770223): the NESTED-only
    // branch keeps the EXPLICIT-IMPORT gate — an explicit-import
    // PROVEN's canonical fallback is value-equivalent (the wrapper
    // value is masked from the canonical scan) and the label never
    // fires over it (cell 6o). A not-wildcard-bound row (the 6q-k
    // no-import shape) is NOT gated here — the nested marker may
    // fire on it; the round-18 R18-1 containment scopes only the
    // in-literal second view.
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
          || AnnotationSurfaceRegistry.canonicalSet(row).contains(type)) {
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
   * drift rule). The row form delegates byte-identically. Since the
   * S2a slice (#353) the ARBITER's bare-pair consult is in-tree
   * (MintArbitration.wildcardSimpleNameAdmitted); the @VetoedProducer
   * veto's consult rides the S2b slice (#354).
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
