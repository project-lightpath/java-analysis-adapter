package com.projectlightpath.analysis.java;

/**
 * #340 CR2 (thread 4981606934): the QUALIFIED-canonical ROOT-shadow
 * resolution — a PMD-forced placement (behavior-identical relocation
 * out of SourceMetadataScannerTextLayer12, whose GodClass WMC crossed
 * the metric's threshold when the helpers landed — receipted in the
 * commit message, the ArcVetoScanning/InjectionMemberScanning
 * placement precedent). Consumers: cdiProducerAnnotation's contains
 * arm, canonicalAnnotationOccurrences' canonical arm (the registry
 * lane), and the AnnotationSurfaceWildcard value collectors.
 */
final class QualifiedCanonicalResolution {

  /**
   * Whether the file declares a genuine TOP-LEVEL type of one simple
   * name (the former inline {@code topLevelProduces} filter in
   * SourceMetadataScannerTextLayer12, extracted #340 CR2 so the
   * qualified-canonical ROOT shadow reuses the exact shape: not local,
   * not anonymous-contained, no enclosing declaration — the K90
   * discipline and the #246 §CR3 S2 anonymous exclusion; genuine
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
   * #340 CR2 (thread 4981606934): whether a QUALIFIED canonical
   * annotation spelling's ROOT (the segment before the first `.`)
   * resolves to a TYPE in scope at the occurrence — JLS
   * 6.5.2/6.5.5.1: a qualified name whose root names an in-scope
   * type binds THROUGH the type, never the package, so the spelling
   * is not the canonical annotation. Arms, weakest to strongest:
   * (iv) a same-package TOP-LEVEL type in another scanned CU (the
   * GREEN_340_4 exact-package/declaration-nesting predicate,
   * scanner-gated); (ii) an ENCLOSING-chain member type (the
   * header/body variant per the caller's scope; a null
   * {@code ownerTypeName} keeps the arm inert, the recorded wrapper
   * residual); (iii) an INHERITED member type (BODY→IncludingSelf
   * per the existing precedent, scanner-gated); (i) a same-CU
   * TOP-LEVEL type (shadows CU-wide, header included). Unqualified
   * spellings ({@code indexOf('.') <= 0}) are the simple-name
   * guards' business — FALSE here. Residuals (the round-2 plan):
   * a single-type import of a type named like the root, an on-demand
   * root supply, and local-class roots (the K90 discipline).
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
   * #340 CR2 (thread 4981606956): the CROSS-FILE same-package arm of
   * the CDI wildcard shadow — a same-package TOP-LEVEL type named
   * {@code Produces} in another selected compilation unit shadows the
   * on-demand import (JLS 6.4.1/6.5: a same-package type beats the
   * wildcard) on the WILDCARD-ONLY path: an explicit canonical import
   * stays AUTHORITATIVE over the namesake (single-type import wins,
   * JLS 6.4.1), hence the caller-passed {@code !explicit} gate.
   * Scanner-gated (a null scanner keeps the pre-round answer, the
   * wrapper-residual precedent); the consult is the GREEN_340_4
   * exact-package / declaration-nesting predicate (the
   * MintArbitration conjunct-(d) symmetry — the injection wildcard
   * path already consulted it; compact units are missed vacuously,
   * the k225 receipt). A PMD-forced helper (behavior-identical
   * extraction out of cdiProducerAnnotation: the TextLayer12 GodClass
   * WMC crossed the metric's threshold — receipted in the commit
   * message).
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
