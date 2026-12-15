package com.projectlightpath.analysis.java;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * #266: the HEADER-mode clause resolution for the SPI super-type rows —
 * one extends-clause superclass spelling and every implements-clause
 * element, resolved against a row's canonical FQN set through the JLS
 * 6.4.1/6.5 precedence at the clause site (PLAN-266 §2).
 *
 * <p>WILDCARD EXCLUSION (the matrix row-7 mechanism, round-6 finding 1):
 * a SIMPLE spelling is admitted ONLY through the single-type-import
 * arm — {@code importedTypes} reads explicit imports only (a wildcard
 * import is structurally invisible to it), and the on-demand arms of
 * {@code resolveReferenceType}/{@code resolveContractType} are NEVER
 * consulted here. Without this exclusion every in-tree resolution
 * primitive would ARM a wildcard-bound clause once the canonical stub
 * tree is among the selected files — the #264 strict-gate family
 * policy transplanted to type references.
 *
 * <p>Guard composition (round-2 finding 1): the HEADER-scoped
 * {@code memberTypeShadowsImportForHeader} ALONE covers both scope
 * shapes — a SELF-member namesake does not shadow at its own clause
 * (JDK-4901280, ADMIT), while enclosing-chain member namesakes do
 * (DECLINE). The body-scoped {@code memberTypeShadowsImportFor} is
 * NEVER layered in (left-edge-inclusive; it would reintroduce the
 * self-member over-decline). Inherited member namesakes shadow via
 * {@code InheritedSuperclassResolution.inheritedMemberTypeShadowsImport}
 * (the lived arm-B fabrication bug class). A QUALIFIED spelling admits
 * only by canonical equality.
 *
 * <p>Split from {@code SpiSuperTypeScanning} for PMD's GodClass
 * threshold (the {@code InheritedSuperclassResolution} precedent,
 * PLAN-266 §4).
 */
final class SpiClauseResolution {

  /**
   * Resolves the extends-clause FIRST superclass spelling of one
   * declared type against the row's canonical set (the depth-aware
   * {@code topLevelKeywordIndex} — a type-parameter bound's
   * {@code extends} precedes the superclass clause; the clause ends at
   * {@code implements}/{@code permits}, the Quartz arm-B precedent).
   */
  static Optional<String> extendedSuperclass(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String typeName,
      SpiSuperTypeRegistry.SpiSuperTypeRow row) {
    String spelling =
        InheritedSuperclassResolution.firstSuperclassSpelling(file, typeName);
    if (spelling == null) {
      return Optional.empty();
    }
    return resolveHeaderSpelling(
        scanner, file, typeName, spelling, canonicalSet(row));
  }

  /**
   * Resolves EVERY implements-clause element against the row's
   * canonical set (matrix row 17: the reader enumerates all elements,
   * unlike the extends single-element read) — the first canonical
   * match wins; non-matching siblings do not veto (each element binds
   * independently).
   */
  static Optional<String> implementedInterface(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String typeName,
      SpiSuperTypeRegistry.SpiSuperTypeRow row) {
    String header = SourceMetadataScanner.maskStringLiterals(
        SourceMetadataScanner.typeHeader(file, typeName));
    int implementsIndex = SourceMetadataScanner.keywordIndex(header, "implements");
    if (implementsIndex < 0) {
      return Optional.empty();
    }
    int from = implementsIndex + "implements".length();
    int permitsIndex =
        SourceMetadataScanner.keywordIndexAfter(header, "permits", from);
    int end = permitsIndex >= 0 ? permitsIndex : header.length();
    for (String spelling
        : SourceMetadataScanner.typeNames(header.substring(from, end))) {
      Optional<String> resolved = resolveHeaderSpelling(
          scanner, file, typeName, spelling, canonicalSet(row));
      if (resolved.isPresent()) {
        return resolved;
      }
    }
    return Optional.empty();
  }

  /**
   * The HEADER-mode spelling resolution (PLAN-266 §1.2 step 2):
   * <ul>
   *   <li>QUALIFIED spelling — canonical equality only (matrix rows 1/
   *       10: a qualified lookalike package or a type-first segment
   *       never matches);</li>
   *   <li>SIMPLE spelling — the single-type-import arm only: zero or
   *       ambiguous imports decline (the wildcard exclusion + row 8),
   *       a noncanonical import declines (row 3: the import wins the
   *       binding), a canonical import admits AFTER the namesake
   *       guards decline (rows 4a/4b/6: self-member ADMITs per
   *       JDK-4901280; enclosing-chain and inherited member namesakes
   *       shadow).</li>
   * </ul>
   */
  private static Optional<String> resolveHeaderSpelling(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String typeName,
      String spelling,
      Set<String> canonicalSet) {
    if (spelling.indexOf('.') >= 0) {
      return canonicalSet.contains(spelling)
          ? Optional.of(spelling) : Optional.empty();
    }
    List<String> imported = SourceMetadataScanner.importedTypes(spelling, file);
    if (imported.size() != 1) {
      // The wildcard exclusion: no import, a wildcard-bound spelling
      // (structurally invisible to importedTypes), or an ambiguous
      // multi-import (illegal Java) — all decline.
      return Optional.empty();
    }
    String fqn = imported.get(0);
    if (!canonicalSet.contains(fqn)) {
      return Optional.empty();
    }
    if (SourceMetadataScannerTextLayer12.memberTypeShadowsImportForHeader(
            file, spelling, typeName)
        || InheritedSuperclassResolution.inheritedMemberTypeShadowsImport(
            scanner, file, spelling, typeName)) {
      return Optional.empty();
    }
    return Optional.of(fqn);
  }

  private static Set<String> canonicalSet(SpiSuperTypeRegistry.SpiSuperTypeRow row) {
    return Set.copyOf(row.canonicalFqns());
  }

  private SpiClauseResolution() {}
}
