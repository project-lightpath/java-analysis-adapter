package com.projectlightpath.analysis.java;

/**
 * The QUALIFIED-canonical ROOT-shadow resolution: whether a qualified
 * annotation spelling's ROOT (the segment before the first {@code .})
 * resolves to a TYPE in scope at the occurrence — JLS 6.5.2/6.5.5.1: a
 * qualified name whose root names an in-scope type binds THROUGH the
 * type, never the package, so the spelling is not the canonical
 * annotation. Consumers: {@code canonicalAnnotationOccurrences}'
 * canonical arm, {@code cdiProducerAnnotation}'s contains arm, both
 * {@code AnnotationSurfaceWildcard} value collectors, and
 * {@code TextLayer16.canonicalQualifiedAnnotationName} (the tier-2
 * capture, FILE-LOCAL arms only — null scanner/owner, the recorded
 * wrapper residual; a null file keeps the textual answer there).
 */
final class QualifiedCanonicalResolution {

  /**
   * The root-shadow verdict. PROVEN_SHADOW: an arm proved the qualified
   * spelling's root binds an in-scope type (the spelling is not the
   * canonical annotation — javac truth). UNRESOLVED: a blindness class
   * — the escape decline or a single-static UNRESOLVED holder — proof
   * is impossible either way (the safe direction is the producer
   * sites' decline; the veto sites' fail-armed fallbacks keep the
   * veto). NONE: no arm fired — the qualified spelling is canonical.
   */
  enum Verdict { PROVEN_SHADOW, UNRESOLVED, NONE }

  /**
   * Whether the file declares a genuine TOP-LEVEL type of one simple
   * name: not local, not anonymous-contained, and enclosed by no other
   * declaration. Genuine top-level and zero-depth member namesakes keep
   * firing. Receipts: the anonymous check's INCLUSIVE end bound vs the
   * enclosure check's STRICT bound is the spec-inherited boundary mix
   * (a type starting exactly AT an anonymous range's end is treated as
   * contained — the over-exclude direction); the
   * nested noneMatch runs per SAME-NAMED candidate (typically 0-2),
   * so the cost is linear-per-candidate over the memoized list, not
   * quadratic-per-declaration.
   */
  static boolean cuTopLevelTypeNamed(
      SourceMetadataScannerState.SourceFile file, String simpleName) {
    // The declarations and anonymous ranges are hoisted: this runs
    // per qualified occurrence per consumer, and the nested-stream
    // form re-iterated the (memoized) lists per candidate. The
    // remaining per-occurrence cost is stream iteration over memoized
    // data (typeDeclarations and the extracts are per-file memoized;
    // the consult's file-scoped predicates are the fileScoped memo)
    // — no parsing or scanning re-runs per occurrence.
    java.util.List<SourceMetadataScannerState.TypeInfo> declarations =
        SourceMetadataScanner.typeDeclarations(file);
    java.util.List<SourceMetadataScannerState.AnonymousType> anonymous =
        SourceMetadataScannerFileExtracts.of(file).anonymousTypes();
    return declarations.stream()
        .filter(type -> type.name().equals(simpleName))
        .filter(type -> !SourceMetadataScanner.isLocalType(file, type))
        .filter(type -> anonymous.stream().noneMatch(range ->
            range.start() <= type.start() && type.start() <= range.end()))
        .anyMatch(type -> declarations.stream()
            .noneMatch(outer -> outer.start() < type.start()
                && type.start() < outer.end()));
  }

  /**
   * The root-shadow verdict: whether an in-scope TYPE binds the
   * qualified spelling's ROOT, weakest to strongest — an escape-blind
   * requesting file (the always-run decline on the degradation lane
   * and for escapes OUTSIDE import territory — the facts-gated
   * blindness; on facts-bearing files an import-position escape is
   * javac-grounded and the import arms below are facts-first, so the
   * decline fires only where an escape can actually hide a
   * root-naming spelling — the one-blindness-view rule the @Query
   * admission and its abstention share) maps {@link
   * Verdict#UNRESOLVED}, never PROVEN_SHADOW;
   * a SINGLE-TYPE import of a type
   * named like the root (JLS 6.5.2/7.5.1 — binds the root to the type
   * in this compilation unit, never the package; file-local, no
   * scanner) maps {@link Verdict#PROVEN_SHADOW}; a single-STATIC
   * import resolving to a member type named like the root (the field
   * form never binds the type context, JLS 6.5.2) maps the
   * value-lane tri-state: the PROVEN type form PROVEN_SHADOW, an
   * UNRESOLVED holder {@link Verdict#UNRESOLVED} — textually
   * indistinguishable from the type form, proof impossible either way
   * (the open-world family); a MALFORMED single-static
   * import never produces a shadow verdict — the consult reads
   * MintArbitration.staticImportTriState, whose sentinel exclusion
   * carries the value-lane contract, and the binding seam's
   * whole-unit abstention carries the malformed shapes;
   * this arm is SCANNER-GATED — a null-scanner site (the TextLayer16
   * capture, the TextLayer13 wrappers) keeps the pre-round answer for
   * a single-static root;
   * a same-CU TOP-LEVEL type (shadows CU-wide, header included); an
   * ENCLOSING-chain member type (the header/body variant per
   * {@code headerScoped}, JDK-4901280 at class headers); an INHERITED
   * member type (BODY→IncludingSelf); a cross-FILE same-package
   * top-level type — each PROVEN_SHADOW. No arm fires maps {@link
   * Verdict#NONE}: the qualified spelling is canonical. Unqualified
   * spellings are the simple-name guards' business — NONE here.
   *
   * <p>RESIDUALS, each decline-direction: an on-demand root
   * supply and local-class roots; a parser-DROPPED
   * relevant import line naming the root (the arbiter's
   * unparsedImportMentions class) and a superinterface-inherited
   * member root (the owner-chain arm the arbiter carries) are the
   * same residual family — missed shadows on the qualified admit
   * (FLPATH-5124 policy work). The UNRESOLVED verdict is
   * abstention for evidence consumers (a missed fact, never a
   * fabricated one). For the VETO consumers (ArcVetoScanning
   * .isArcVetoed and isArcVetoedProducerMethod) it would drop a
   * genuine qualified veto and mint a bean — the one false-DEFINITE
   * direction in this consult — so those sites carry a fail-armed
   * RAW fallback re-asserting the qualified veto on BOTH blindness
   * sources this consult folds into UNRESOLVED: the escape-blind file
   * and the single-static UNRESOLVED holder (the open-world veto; the
   * out-of-scan FIELD-form re-arm is javac-correct, JLS 6.5.5.2,
   * while the out-of-scan TYPE member re-arm is the fail-armed
   * residual - a missed bean, decline direction). A PROVEN in-scan
   * type member keeps this consult's javac-truth decline, never
   * re-armed. The
   * shadow-side name lookups (samePackageTypeCandidates,
   * typeDeclarations) compare RAW names — importedTypes normalizes
   * post-capture — so
   * an ignorable control inside a shadowing name (\u0001-class, legal
   * Java to javac, the k198 no-collapse family) is invisible to them —
   * a pre-existing main asymmetry this consult inherits.
   */
  static QualifiedCanonicalResolution.Verdict qualifiedCanonicalRootShadowVerdict(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file, String ownerTypeName,
      boolean headerScoped, String qualifiedName) {
    int dot = qualifiedName.indexOf('.');
    if (dot <= 0) {
      return Verdict.NONE;
    }
    String root = qualifiedName.substring(0, dot);
    // The facts-gated decline, closed by the consult: a file the
    // mirror provably compiled clean resolves through the decoded
    // views (a decoded same-CU/enclosing member, inherited-member, or
    // same-package namesake PROVES the shadow — UNRESOLVED); none —
    // the qualified canonical resolves and the arms below run
    // facts-first. The blanket escape view (the pre-#425 boolean's
    // own gate) is the fold's first conjunct, so import-position
    // escapes stay javac-grounded and never map UNRESOLVED here. The
    // NULL-scanner lane keeps the decline (mirror-unavailable by
    // construction — the TL16 capture's null-wrapper residual).
    if (EscapeResolutionConsult.factsGatedDeclineStands(
            scanner, file, ownerTypeName, root)) {
      return Verdict.UNRESOLVED;
    }
    if (!SourceMetadataScanner.importedTypes(root, file).isEmpty()) {
      return Verdict.PROVEN_SHADOW;
    }
    if (scanner != null) {
      // The value-lane single-static verdict (sentinels excluded, the
      // value-lane entry's contract): TRUE is a PROVEN member-type
      // shadow (javac truth), FALSE is the UNRESOLVED holder (the
      // open-world blindness), null is the field form/vacuous - the
      // fall-through keeps the pre-round answer.
      Boolean staticVerdict =
          MintArbitration.staticImportTriState(scanner, file, root);
      if (staticVerdict != null) {
        return staticVerdict ? Verdict.PROVEN_SHADOW : Verdict.UNRESOLVED;
      }
    }
    if (cuTopLevelTypeNamed(file, root)) {
      return Verdict.PROVEN_SHADOW;
    }
    if (ownerTypeName != null
        && (headerScoped
            ? SourceMetadataScannerTextLayer12
                .memberTypeShadowsImportForHeader(file, root, ownerTypeName)
            : SourceMetadataScannerTextLayer12
                .memberTypeShadowsImportFor(file, root, ownerTypeName))) {
      return Verdict.PROVEN_SHADOW;
    }
    if (scanner != null) {
      return scannerArmedRootShadow(
          scanner, file, ownerTypeName, headerScoped, root);
    }
    return Verdict.NONE;
  }

  /**
   * The SCANNER-ARMED proven arms (the PMD-forced extraction,
   * behavior-identical): the INHERITED member type (BODY→IncludingSelf
   * per the consult's scope) and the CROSS-FILE same-package top-level
   * namesake — both scanner-gated; the fall-through returns NONE (the
   * null-scanner wrapper sites never reach here).
   */
  private static Verdict scannerArmedRootShadow(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file, String ownerTypeName,
      boolean headerScoped, String root) {
    if (ownerTypeName != null
        && InheritedMemberNames.inheritedMemberTypeNames(
            scanner, file, ownerTypeName, !headerScoped).contains(root)) {
      return Verdict.PROVEN_SHADOW;
    }
    // 5068837802: the file-level walk rides the fileScoped memo -
    // the qualified consult re-runs it per occurrence.
    if (MintArbitrationImportGuards.fileScoped(
        scanner, file, root, "samePackage",
        () -> !scanner.samePackageTypeCandidates(root, file).isEmpty())) {
      return Verdict.PROVEN_SHADOW;
    }
    return Verdict.NONE;
  }

  /**
   * The CROSS-FILE same-package arm of the CDI wildcard shadow: a
   * same-package TOP-LEVEL type named {@code Produces} in a selected
   * same-package compilation unit (the walk deliberately includes
   * the requesting CU's own top-level type) shadows the on-demand
   * import (JLS 6.4.1/6.5) on the WILDCARD-ONLY path — an explicit
   * canonical
   * import stays AUTHORITATIVE over the namesake (single-type import
   * wins, JLS 6.4.1), computed HERE. A null scanner keeps the prior
   * answer (the wrapper-residual precedent); the consult is the
   * exact-package / declaration-nesting predicate (compact units are
   * missed vacuously, the k225 residual). RESIDUAL: an escape-bearing
   * SIBLING's Produces declaration is invisible to the raw
   * simple-name comparison (the ignorable-blind family) — a missed
   * shadow on the wildcard path; the requesting-file side of this
   * class is subsumed by the wholesale escape decline, and the
   * sibling side is the pre-existing family gap.
   */
  static boolean crossFileSamePackageNamesakeShadowsWildcard(
      boolean wildcardCdiImporter,
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file) {
    return wildcardCdiImporter
        && !SourceMetadataScannerTextLayer05.explicitCdiProducerImport(file)
        && scanner != null
        // 5068837802: the file-level walk rides the fileScoped memo -
        // cdiProducerAnnotation re-consults it for every method.
        && MintArbitrationImportGuards.fileScoped(
            scanner, file, "Produces", "samePackage",
            () -> !scanner.samePackageTypeCandidates("Produces", file).isEmpty());
  }

  private QualifiedCanonicalResolution() {}
}
