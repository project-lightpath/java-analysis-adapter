package com.projectlightpath.analysis.java;

/**
 * The QUALIFIED-canonical ROOT-shadow resolution — a PMD-forced
 * placement (behavior-identical relocation out of
 * SourceMetadataScannerTextLayer12, the ArcVetoScanning/
 * InjectionMemberScanning placement precedent). Consumers:
 * cdiProducerAnnotation's contains arm,
 * canonicalAnnotationOccurrences' canonical arm (the registry
 * lane), and the AnnotationSurfaceWildcard value collectors. A
 * FIFTH consumer — TextLayer16.canonicalQualifiedAnnotationName
 * (the tier-2 qualifier-capture site) — consults the FILE-LOCAL
 * arms only (null scanner/owner, the recorded wrapper residual; a
 * null file keeps the textual answer there).
 * Receipts: PLAN-340, PLAN-354.
 */
final class QualifiedCanonicalResolution {

  /**
   * Whether the file declares a genuine TOP-LEVEL type of one simple
   * name (the exact shape of the former inline
   * {@code topLevelProduces} filter in
   * SourceMetadataScannerTextLayer12: not local,
   * not anonymous-contained, no enclosing declaration — the K90
   * discipline and the anonymous exclusion; genuine
   * top-level and zero-depth member namesakes keep firing
   * (k142/k143/k154).
   */
  static boolean cuTopLevelTypeNamed(
      SourceMetadataScannerState.SourceFile file, String simpleName) {
    return SourceMetadataScanner.typeDeclarations(file).stream()
        .filter(type -> type.name().equals(simpleName))
        .filter(type -> !SourceMetadataScanner.isLocalType(file, type))
        .filter(type -> SourceMetadataScannerFileExtracts.of(file)
            .anonymousTypes().stream().noneMatch(range ->
                range.start() <= type.start() && type.start() <= range.end()))
        .anyMatch(type -> SourceMetadataScanner.typeDeclarations(file).stream()
            .noneMatch(outer -> outer.start() < type.start()
                && type.start() < outer.end()));
  }

  /**
   * Whether a QUALIFIED canonical
   * annotation spelling's ROOT (the segment before the first `.`)
   * resolves to a TYPE in scope at the occurrence — JLS
   * 6.5.2/6.5.5.1: a qualified name whose root names an in-scope
   * type binds THROUGH the type, never the package, so the spelling
   * is not the canonical annotation. Arms, weakest to strongest:
   * (iv) a same-package TOP-LEVEL type in another scanned CU (the
   * exact-package/declaration-nesting predicate,
   * scanner-gated); (ii) an ENCLOSING-chain member type (the
   * header/body variant per the caller's scope; a null
   * {@code ownerTypeName} keeps the arm inert, the recorded wrapper
   * residual); (iii) an INHERITED member type (BODY→IncludingSelf
   * per the existing precedent, scanner-gated); (i) a same-CU
   * TOP-LEVEL type (shadows CU-wide, header included). Unqualified
   * spellings ({@code indexOf('.') <= 0}) are the simple-name
   * guards' business — FALSE here. Residuals: an on-demand root
   * supply and local-class roots (the K90 discipline). The
   * single-type-imported root arm
   * closed the former first residual; the shared-helper consumers
   * (the registry lane, the producer contains arm, and both
   * AnnotationSurfaceWildcard value collectors) inherit it.
   * Receipts: PLAN-340, PLAN-354.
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
    // An escape-bearing requesting file declines the whole root-shadow
    // consult: the single-type and static-import arms below are blind
    // to an escape-spelled import naming the root (a clean mirror
    // verdict proves the DECODED semantics, not this textual layer's
    // imports), so a MISSED shadow could admit a non-canonical
    // spelling as canonical — a false DEFINITE. Every consumer (the
    // registry canonical arm, the producer contains arm, both ASW
    // value collectors, the TextLayer16 tier-2 capture) treats the
    // spelling as shadowed: identity-preserving abstention, never a
    // simple-key mint. The guard runs UNGUARDED on the scanner
    // parameter BY DESIGN — the memo accepts a null key and still
    // fail-closes; the CR3 arms below keep their own scanner gates.
    if (MintArbitrationImportGuards.unicodeEscapePresent(scanner, file)) {
      return true;
    }
    // The IMPORTED-root arms — JLS
    // 6.5.2/7.5.1: a single-type import of a type named like the root
    // binds the root to the TYPE in this compilation unit (never the
    // package), so the qualified spelling is not the canonical
    // annotation; a single-STATIC import binds it when the import
    // resolves to a MEMBER TYPE (the field form never binds the type
    // context, JLS 6.5.2; an UNRESOLVED holder is textually
    // indistinguishable from the type form and vetoes — the
    // decline-direction residual, the
    // staticImportShadowsSimpleName semantics). The single-type arm is
    // file-local (no scanner consult); the static arm is
    // scanner-gated (a null scanner keeps the pre-round answer, the
    // wrapper residual). An explicit CANONICAL import never ends
    // `.root`, so the arm cannot self-shadow the canonical spelling's
    // own import (k357d control).
    if (!SourceMetadataScanner.importedTypes(root, file).isEmpty()) {
      return true;
    }
    if (scanner != null
        && MintArbitration.staticImportShadowsSimpleName(
            scanner, file, root)) {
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
   * The CROSS-FILE same-package arm of
   * the CDI wildcard shadow — a same-package TOP-LEVEL type named
   * {@code Produces} in another selected compilation unit shadows the
   * on-demand import (JLS 6.4.1/6.5: a same-package type beats the
   * wildcard) on the WILDCARD-ONLY path: an explicit canonical import
   * stays AUTHORITATIVE over the namesake (single-type import wins,
   * JLS 6.4.1), hence the internal {@code !explicitCdiProducerImport}
   * gate (computed HERE — the caller passes
   * only the wildcard flag, never the explicit gate).
   * Scanner-gated (a null scanner keeps the prior answer, the
   * wrapper-residual precedent); the consult is the
   * exact-package / declaration-nesting predicate (the
   * MintArbitration conjunct-(d) symmetry — the injection wildcard
   * path already consulted it; compact units are missed vacuously,
   * the k225 residual). A PMD-forced helper (behavior-identical
   * extraction out of cdiProducerAnnotation).
   * Receipts: PLAN-340, PLAN-354.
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
