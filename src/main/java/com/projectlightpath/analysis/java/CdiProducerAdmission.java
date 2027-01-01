package com.projectlightpath.analysis.java;

/**
 * The CDI producer admit — the focused collaborator the lint
 * budget's TL12 split demanded (the admission decision the escape
 * consult arms; the layer keeps a thin delegate for the established
 * call seam). Behavior-identical to the layer method it replaces.
 */
final class CdiProducerAdmission {

  private CdiProducerAdmission() {}

  /**
   * Recognizes only the CDI producer annotation, not JAX-RS response
   * producers. The simple {@code @Produces} spelling admits only when
   * the name BINDS to the imported canonical annotation at the
   * method's scope (a MEMBER type named Produces shadows the
   * SINGLE-TYPE import inside its enclosing type's body —
   * SourceMetadataScannerTextLayer12.memberTypeShadowsImportFor,
   * JLS 6.4.1; a namesake in a SIBLING type is out of scope, the
   * z23c10 rule; K142). The ON-DEMAND import form is shadowed CU-WIDE
   * by any same-CU TOP-LEVEL type named Produces (JLS 6.4.1 — the
   * weakest declaration form; file-level scope is CORRECT for
   * top-level, K143) and by a same-package TOP-LEVEL namesake in
   * ANOTHER selected compilation unit on the WILDCARD-ONLY path (an
   * explicit canonical import stays authoritative over the cross-file
   * namesake, JLS 6.4.1). The QUALIFIED canonical spelling is not
   * shadow-proof: its ROOT must resolve to the package — a member
   * type named jakarta/javax in scope binds the qualified name
   * through itself instead (JLS 6.5.2/6.5.5.1 —
   * {@link QualifiedCanonicalResolution#qualifiedCanonicalRootShadows}).
   * The top-level arm uses anyMatch, NOT noneMatch: a file with NO
   * Produces declaration has an EMPTY stream and noneMatch returns
   * true vacuously, rejecting every valid
   * wildcard-import producer (the DDbGR inversion, K143's first half).
   */
  static boolean cdiProducerAnnotation(
      SourceMetadataScanner scanner, SourceMetadataScannerState.SourceFile file,
      String ownerTypeName, String memberName, String block) {
    // ONE import parser for both decisions —
    // importsCdiProducer tolerates whitespace before the ';' (its
    // own `\s*;` tail); the old substring check disarmed the guard on the spaced
    // spelling `import jakarta.enterprise.inject.* ;` and admitted a
    // non-CDI producer (k143b's receipt: the lookalike candidate formed).
    // The check also reads the literal-masked view — an in-literal import
    // string ("import ... ;" inside a method body) cannot arm the guard.
    // The wildcard import spelling
    // is ws-tolerant to match importsCdiProducer — a spaced
    // `import jakarta . enterprise . inject . *;` must arm the shadow
    // term exactly like the compact one, or a top-level Produces type
    // would fail to disarm a spaced wildcard importer.
    // The wildcard arm delegates to the ONE tolerant parser
    // (TextLayer05.wildcardCdiImporter), so the keyword-internal
    // ignorable shapes stay consistent with importsCdiProducer BY
    // CONSTRUCTION (never two tolerances for one decision).
    boolean wildcardCdiImporter =
        SourceMetadataScannerTextLayer05.wildcardCdiImporter(file);
    boolean topLevelProduces = QualifiedCanonicalResolution
        .cuTopLevelTypeNamed(file, "Produces");
    // An INHERITED member type named Produces shadows BOTH import
    // paths at once (JLS 6.4.1: inherited member types sit ABOVE a
    // single-type import; BODY-scoped IncludingSelf — the producer
    // METHOD's declaring type is the owner, so the owner's own
    // single-level inherited members are in scope, JLS 6.3). An
    // unresolvable level contributes NO names (the shadow cannot
    // fire, the admit keeps its prior answer — never fabrication).
    // Multi-level and implements-clause namesakes stay the
    // FLPATH-5124 residual.
    // The owner null-guard is the wrapper residual's direction: a
    // null owner keeps the pre-guard admit (the guard is SKIPPED,
    // the same skip memberTypeShadowsImportFor's callers always had
    // for ownerless blocks; the null path is unreachable through
    // ownerTypeFor today).
    boolean shadowed = (ownerTypeName != null
        && SourceMetadataScannerTextLayer12.memberTypeShadowsImportFor(
            file, "Produces", ownerTypeName))
        || (wildcardCdiImporter && topLevelProduces)
        // The CROSS-FILE same-package arm — wildcard-only (an explicit
        // canonical import stays authoritative over the namesake, the
        // helper's internal gate).
        || QualifiedCanonicalResolution
            .crossFileSamePackageNamesakeShadowsWildcard(
                wildcardCdiImporter, scanner, file)
        || (scanner != null && ownerTypeName != null
            && InheritedMemberNames.inheritedMemberTypeNames(
                scanner, file, ownerTypeName, true).contains("Produces"));
    // The wildcard arm's compiled-state consult:
    // a simple @Produces bound through the ON-DEMAND import is
    // wildcard-dependent evidence, so a COMPILED_ERRORS file declines
    // the WILDCARD arm wholesale (the same DD-001 decline the injection
    // mint applies); an EXPLICIT canonical import is provable textually
    // and stays UNGATED (the QUALIFIED contains arm above is ungated
    // for the same reason). COMPILED_CLEAN skips ONLY the
    // malformed-import guard conjunct (the arbiter's skip-set);
    // NOT_COMPILED (flag-off, mirror-unavailable, buildFailed,
    // releaseClamped — the usable gate via mirrorCompiledStateOf)
    // degrades to today's textual behavior. Per-FILE, never
    // scan-global. A null scanner (the degradation call shape) maps
    // to NOT_COMPILED and skips the consult entirely.
    JavacSourceSymbolIndex.CompiledState mirrorState =
        scanner == null
            ? JavacSourceSymbolIndex.CompiledState.NOT_COMPILED
            : MintArbitration.mirrorCompiledStateOf(scanner, file);
    boolean mirrorClean =
        mirrorState == JavacSourceSymbolIndex.CompiledState.COMPILED_CLEAN;
    // The occurrence search reads
    // the RAW block — a nested VALUE occurrence `@Carrier(@Produces)`
    // armed the admit (the K127h class). Mask the annotation arguments
    // before the search (a direct `@Produces` keeps its name token after
    // masking, so it still matches; the raw block stays unchanged for
    // every other consumer).
    String maskedBlock =
        SourceMetadataScanner.maskAnnotationArguments(block);
    java.util.List<String> occurrenceNames =
        SourceMetadataScannerTextLayer09
            .annotationOccurrences(maskedBlock, "Produces").stream()
            .map(SourceMetadataScannerState.AnnotationOccurrence::source)
            .map(SourceMetadataScanner::annotationType)
            .toList();
    // The qualified ghost guard's lane: escape-free files keep the
    // pre-guard behavior exactly (the guard is inert there); the
    // null-scanner lane keeps it too (mirror-unavailable by
    // construction).
    boolean qualifiedGhostLane = scanner != null
        && MintArbitrationImportGuards.unicodeEscapeOutsideImports(
            scanner, file);
    return occurrenceNames.stream()
        .anyMatch(annotation -> (SourceMetadataScannerState
                .CDI_PRODUCER_ANNOTATIONS.contains(annotation)
            // The QUALIFIED canonical spelling counts as producer
            // evidence only when its ROOT resolves to the package
            // (JLS 6.5.2/6.5.5.1 — a member type named
            // jakarta/javax in scope binds the qualified name
            // through itself; the method is NOT a CDI producer).
            // A simple-name Produces shadow does NOT reach this
            // arm: the qualified spelling stays canonical.
            && QualifiedCanonicalResolution
                .qualifiedCanonicalRootShadowVerdict(
                    scanner, file, ownerTypeName, false, annotation)
                == QualifiedCanonicalResolution.Verdict.NONE
            // The qualified GHOST guard: an escape-formed
            // comment inside a method's TYPE-PARAMETER list stays a
            // raw qualified occurrence (the argument masker blanks
            // parentheses, not type-param bounds) while javac sees a
            // comment — the parsed view must BACK the occurrence, the
            // FULL canonical name matched (a simple-name match is not
            // enough: a local same-named annotation is a different
            // annotation), count-compared (a ghost beside a real
            // qualified occurrence has no counterpart).
            && (!qualifiedGhostLane
                || EscapeMemberCorrespondence
                    .parsedQualifiedAnnotationBacksOccurrenceMemoized(
                        scanner, file, ownerTypeName, memberName,
                        "method", annotation,
                        (int) occurrenceNames.stream()
                            .filter(name -> name.equals(annotation))
                            .count())))
            || annotation.equals("Produces")
                && SourceMetadataScannerTextLayer05.importsCdiProducer(file)
                && !shadowed
                // A single-static import resolving to a member
                // annotation named Produces binds the simple name
                // ABOVE the on-demand import (JLS 6.4.1) — decline the
                // CDI admit (a resolved static FIELD named Produces
                // does not veto, JLS 6.5.2; the qualified spelling is
                // the contains arm above and never reaches here). A
                // single-type import of the same simple name beside
                // the static form is a JLS 7.5.1 compile-time error,
                // so the conjunct never sees a legal explicit-import
                // shape it could over-veto (k190's own receipt).
                && !(scanner != null
                    && MintArbitrationImportGuards.fileScoped(
                        scanner, file, "Produces", "staticProducesShadow",
                        () -> MintArbitration.staticImportShadowsSimpleName(
                            scanner, file, "Produces")))
                // A potentially relevant UNESCAPED import line the
                // bounded parsers DROPPED (a malformed body, or an
                // unterminated line at EOF) is never proof the simple
                // Produces is unshadowed — decline the admit.
                // DEGRADATION LAYER (the arbiter's
                // skip-set): skipped on a COMPILED_CLEAN
                // mirror verdict — javac parsed the file; consulted
                // only when that verdict is unavailable (flag-off,
                // mirror-unavailable, NOT_COMPILED).
                && (mirrorClean
                    || !MintArbitration.unparsedImportMentions(scanner, file, "Produces"))
                // DECLINE CORRECTION: the WILDCARD-DEPENDENT
                // admit declines on an escape-bearing requesting file —
                // the BLANKET view, mirroring the arbiter's own
                // always-run conjunct at wildcardSimpleNameAdmitted's
                // tail: an escape-folded
                // single-type import naming Produces is invisible to
                // every raw conjunct here (the relevance check, the
                // shadow arms, and the unparsed probe all read the
                // unfolded text), so the admit would mint a producer
                // whose binding an escaped import owns. The
                // wildcard-dependency is INLINED with the MEMOIZED
                // escape guard FIRST, for cost: the conjunct's OWN
                // added cost is zero on
                // escape-free files (the memoized guard short-circuits
                // before the explicit check; the arm's pre-existing
                // conjuncts — importsCdiProducer, unparsedImportMentions
                // — still run per occurrence exactly as before, and the
                // explicit check follows that same per-occurrence
                // shape, running only on escape-bearing files — the
                // rare lane); an explicit
                // canonical import is provable textually and stays
                // UNGATED (JLS 6.4.1) — the GHOST guard above carries
                // the occurrence-level check for both forms. The QUALIFIED
                // contains arm consults QCR, whose own escape decline
                // (the facts-gated view, the consult's first conjunct)
                // owns that arm's fail-close. NO scanner-null gate: the
                // guard reads the
                // FILE's raw source, so the degradation call shape
                // fail-closes too. The over-decline is BY DESIGN (a
                // missed admit, never a false DEFINITE).
                && !(wildcardCdiImporter
                    && !SourceMetadataScannerTextLayer05
                        .explicitCdiProducerImport(file)
                    // The decline fires when EITHER the consult finds
                    // a decoded shadow OR a foreign single-type import
                    // of a Produces-namesake OWNS the binding over the
                    // on-demand supply (JLS 6.4.1) — two INDEPENDENT
                    // decline reasons, never conjunctive (an AND would
                    // gate the consult's shadow on import presence and
                    // mint a false DEFINITE). The canonical import shape
                    // never reaches here (explicitCdiProducerImport
                    // ungates it above). Facts-first: escaped imports
                    // are seen. NULL-scanner: the degradation lane
                    // keeps the decline.
                    && (EscapeResolutionConsult.declineStands(
                            scanner, file, ownerTypeName, "Produces")
                        // the lift is
                        // EARNED — a raw @Produces occurrence with no
                        // javac-parsed backing (escape-formed comment
                        // text) declines beside the consult's shadow;
                        // a live occurrence is parse-backed and the
                        // admit stands. MEMBER-ANCHORED: a ghost in
                        // this member's block never borrows a sibling
                        // member's parsed annotation.
                        || (scanner != null
                              && MintArbitrationImportGuards
                                  .unicodeEscapeOutsideImports(scanner, file)
                              && !EscapeMemberCorrespondence
                                  .parsedAnnotationBacksOccurrenceMemoized(
                                      scanner, file, ownerTypeName, memberName,
                                      "method",
                                      SourceMetadataScannerState
                                          .CDI_PRODUCER_ANNOTATIONS,
                                      "Produces",
                                      simpleProducesCount(maskedBlock)))
                        || scanner == null
                        || !scanner.importedTypes("Produces", file)
                            .isEmpty()))
                // The wildcard-dependent admit declines wholesale on a
                // COMPILED_ERRORS file (the explicit-import admit is
                // provable and stays ungated — the same inline
                // dependency shape as the escape conjunct above).
                && !(mirrorState
                         == JavacSourceSymbolIndex.CompiledState.COMPILED_ERRORS
                     && wildcardCdiImporter
                     && !SourceMetadataScannerTextLayer05
                         .explicitCdiProducerImport(file)));
  }

  /**
   * The raw occurrences of the simple name in the masked block — the
   * ghost guard's coverage count (the count correspondence, r5092670701:
   * EVERY occurrence whose simple name matches counts, bare AND
   * qualified — a live foreign qualified Produces consumes its own
   * parsed annotation, so a comment ghost beside it cannot borrow it).
   */
  private static int simpleProducesCount(String maskedBlock) {
    return (int) SourceMetadataScannerTextLayer09
        .annotationOccurrences(maskedBlock, "Produces").stream()
        .filter(occurrence -> EscapeDecodedNamesakes.canonicalSimpleNameOf(
                SourceMetadataScanner.annotationType(occurrence.source()))
            .equals("Produces"))
        .count();
  }
}
