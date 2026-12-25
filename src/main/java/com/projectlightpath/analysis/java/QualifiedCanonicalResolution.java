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
   * firing.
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
   * Whether an in-scope TYPE binds the qualified spelling's ROOT,
   * weakest to strongest: an escape-bearing requesting file (the
   * always-run decline — the import arms below read the raw masked
   * view and are blind to an escape-spelled import naming the root;
   * every consumer treats the spelling as shadowed, an
   * identity-preserving abstention); a SINGLE-TYPE import of a type
   * named like the root (JLS 6.5.2/7.5.1 — binds the root to the type
   * in this compilation unit, never the package; file-local, no
   * scanner); a single-STATIC import resolving to a member type named
   * like the root (the field form never binds the type context, JLS
   * 6.5.2; an UNRESOLVED holder is textually indistinguishable from
   * the type form and vetoes — the decline-direction residual, #412);
   * a same-CU TOP-LEVEL type (shadows CU-wide, header included); an
   * ENCLOSING-chain member type (the header/body variant per
   * {@code headerScoped}, JDK-4901280 at class headers); an INHERITED
   * member type (BODY→IncludingSelf); a cross-FILE same-package
   * top-level type. Unqualified spellings are the simple-name guards'
   * business — FALSE here. Residuals: an on-demand root supply and
   * local-class roots; closure: #409.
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
    if (!SourceMetadataScanner.importedTypes(root, file).isEmpty()) {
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
   * same-package TOP-LEVEL type named {@code Produces} in another
   * selected compilation unit shadows the on-demand import (JLS
   * 6.4.1/6.5) on the WILDCARD-ONLY path — an explicit canonical
   * import stays AUTHORITATIVE over the namesake (single-type import
   * wins, JLS 6.4.1), computed HERE. A null scanner keeps the prior
   * answer (the wrapper-residual precedent); the consult is the
   * exact-package / declaration-nesting predicate (compact units are
   * missed vacuously, the k225 residual).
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
