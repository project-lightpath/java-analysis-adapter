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
   * Whether the file declares a genuine TOP-LEVEL type of one simple
   * name: not local, not anonymous-contained, and enclosed by no other
   * declaration. Genuine top-level and zero-depth member namesakes keep
   * firing. Receipts: the anonymous check's INCLUSIVE end bound vs the
   * enclosure check's STRICT bound is the spec-inherited boundary mix
   * (a type starting exactly AT an anonymous range's end is treated as
   * contained — the over-exclude direction; closure: #409); the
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
   * Whether an in-scope TYPE binds the qualified spelling's ROOT,
   * weakest to strongest: an escape-bearing requesting file (the
   * always-run decline — the import arms below read the raw masked
   * view and are blind to an escape-spelled import naming the root);
   * a SINGLE-TYPE import of a type
   * named like the root (JLS 6.5.2/7.5.1 — binds the root to the type
   * in this compilation unit, never the package; file-local, no
   * scanner); a single-STATIC import resolving to a member type named
   * like the root (the field form never binds the type context, JLS
   * 6.5.2; an UNRESOLVED holder is textually indistinguishable from
   * the type form and vetoes — the decline-direction residual, #412);
   * this arm is SCANNER-GATED — a null-scanner site (the TextLayer16
   * capture, the TextLayer13 wrappers) keeps the pre-round answer for
   * a single-static root;
   * a same-CU TOP-LEVEL type (shadows CU-wide, header included); an
   * ENCLOSING-chain member type (the header/body variant per
   * {@code headerScoped}, JDK-4901280 at class headers); an INHERITED
   * member type (BODY→IncludingSelf); a cross-FILE same-package
   * top-level type. Unqualified spellings are the simple-name guards'
   * business — FALSE here.
   *
   * <p>RESIDUALS, each decline-direction or receipted: an on-demand root
   * supply and local-class roots (closure: #409); a parser-DROPPED
   * relevant import line naming the root (the arbiter's
   * unparsedImportMentions class) and a superinterface-inherited
   * member root (the owner-chain arm the arbiter carries) are the
   * same residual family — missed shadows on the qualified admit;
   * closure: #403/#409, FLPATH-5124. The escape decline is
   * abstention for evidence consumers (a missed fact, never a
   * fabricated one). For the VETO consumers (ArcVetoScanning
   * .isArcVetoed and isArcVetoedProducerMethod) it would drop a
   * genuine qualified veto and mint a bean — the one false-DEFINITE
   * direction in this consult — so those sites carry a fail-armed
   * RAW fallback re-asserting the qualified veto (the qualified
   * spelling always applies, their own contract); the residual is the
   * over-veto on an escape file whose root is genuinely shadowed (a
   * decline direction). Receipt: PLAN-418 §6; closure: #409. The
   * shadow-side name lookups (samePackageTypeCandidates,
   * typeDeclarations) compare RAW names — importedTypes normalizes
   * post-capture — so
   * an ignorable control inside a shadowing name (\u0001-class, legal
   * Java to javac, the k198 no-collapse family) is invisible to them —
   * a pre-existing main asymmetry this consult inherits; closure:
   * #409/#417.
   */
  static boolean qualifiedCanonicalRootShadows(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file, String ownerTypeName,
      boolean headerScoped, String qualifiedName) {
    int dot = qualifiedName.indexOf('.');
    if (dot <= 0) {
      return false;
    }
    String root = qualifiedName.substring(0, dot);
    if (MintArbitrationImportGuards.unicodeEscapePresent(scanner, file)) {
      return true;
    }
    // Discriminating escape cells ride #419.
    // The single-TYPE-imported-root arm: a single-static import is
    // captured by the extraction with a `static.` prefix (the field
    // form never binds the type context, JLS 6.5.2), so the arm
    // filters it out — only a genuine single-type import of a type
    // named like the root binds the root to the TYPE here.
    if (SourceMetadataScanner.importedTypes(root, file).stream()
        .anyMatch(imported -> !imported.startsWith("static."))) {
      return true;
    }
    if (scanner != null
        && MintArbitration.staticImportShadowsSimpleName(scanner, file, root)) {
      return true;
    }
    if (cuTopLevelTypeNamed(file, root)) {
      return true;
    }
    if (ownerTypeName != null
        && (headerScoped
            ? SourceMetadataScannerTextLayer12
                .memberTypeShadowsImportForHeader(file, root, ownerTypeName)
            : SourceMetadataScannerTextLayer12
                .memberTypeShadowsImportFor(file, root, ownerTypeName))) {
      return true;
    }
    if (scanner != null) {
      if (ownerTypeName != null
          && InheritedMemberNames.inheritedMemberTypeNames(
              scanner, file, ownerTypeName, !headerScoped).contains(root)) {
        return true;
      }
      if (!scanner.samePackageTypeCandidates(root, file).isEmpty()) {
        return true;
      }
    }
    return false;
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
   * class is subsumed by the wholesale escape decline that rides
   * #419, and the sibling side is the pre-existing family gap;
   * closure: #409.
   */
  static boolean crossFileSamePackageNamesakeShadowsWildcard(
      boolean wildcardCdiImporter,
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file) {
    return wildcardCdiImporter
        && !SourceMetadataScannerTextLayer05.explicitCdiProducerImport(file)
        && scanner != null
        && !scanner.samePackageTypeCandidates("Produces", file).isEmpty();
  }

  private QualifiedCanonicalResolution() {}
}
