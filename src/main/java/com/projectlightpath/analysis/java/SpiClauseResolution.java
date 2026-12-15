package com.projectlightpath.analysis.java;

import java.util.ArrayList;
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
   * canonical set (matrix row 17: the reader enumerates all elements;
   * CR-3/row 19: EVERY canonical match returns — a both-namespace
   * implementor's overloads are all runtime callbacks, each evaluated
   * under its own namespace's family binding, never combined).
   */
  static List<String> implementedInterfaces(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String typeName,
      SpiSuperTypeRegistry.SpiSuperTypeRow row) {
    String header = SourceMetadataScanner.maskStringLiterals(
        SourceMetadataScanner.typeHeader(file, typeName));
    // Depth-aware (PLAN-266 §1.2 step 2): a type-parameter bound admits
    // only `extends`, so `implements` cannot appear at non-clause depth —
    // the depth-aware form is behavior-identical for this keyword and
    // keeps the NEW reader off the plain keywordIndex the LEGACY arm-A
    // consult preserves.
    int implementsIndex =
        SourceMetadataScanner.topLevelKeywordIndex(header, "implements");
    if (implementsIndex < 0) {
      return List.of();
    }
    int from = implementsIndex + "implements".length();
    int permitsIndex =
        SourceMetadataScanner.keywordIndexAfter(header, "permits", from);
    int end = permitsIndex >= 0 ? permitsIndex : header.length();
    List<String> matches = new ArrayList<>();
    for (String spelling
        : SourceMetadataScanner.typeNames(header.substring(from, end))) {
      resolveHeaderSpelling(
          scanner, file, typeName, spelling, canonicalSet(row))
          .ifPresent(matches::add);
    }
    return List.copyOf(matches);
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
      if (!canonicalSet.contains(spelling)) {
        return Optional.empty();
      }
      // CR-4 / matrix row 20: the first segment must be PACKAGE-bound
      // (JLS 6.5.2) — any in-scope TYPE binding (an enclosing-chain or
      // inherited member, a same-CU top-level namesake, a same-package
      // namesake, or a single-type import) makes the whole spelling a
      // member-qualified name that can never reach the canonical
      // interface: decline. The JDK-4901280 header semantics apply —
      // a SELF-member namesake does not shadow at the type's own
      // header, so the ordinary qualified spelling stays admitted.
      String firstSegment = spelling.substring(0, spelling.indexOf('.'));
      if (firstSegmentBound(scanner, file, typeName, firstSegment)) {
        return Optional.empty();
      }
      return Optional.of(spelling);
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

  // ------------------------------------------------------------------
  // The LEGACY-mode consults (the quartz migration, PLAN-266 §1.6):
  // reproduce the pre-#266 gate's resolution forms EXACTLY —
  // behavior-identity under the zero-edit constraint. Arm precedence
  // stays in QuartzJobRegistrationScanning's flow (arm-B first, arm-A
  // only on arm-B decline); the registrar-site DISCOVERY, the registrar
  // matching, and the quartzFacts evidence shape are untouched (#267's
  // seam).
  // ------------------------------------------------------------------

  /**
   * Arm-B, LEGACY mode: the body-scoped shadow guard (fires on
   * SELF-members — the preserved FALSE-SILENCE over-decline pinned by
   * {@code QuartzSpiMigrationPinTest}; javac binds the import per
   * JDK-4901280) + the inherited-namesake walk +
   * {@code resolveKnownFrameworkType} against the row's one-FQN set.
   */
  static boolean legacyExtends(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String typeName,
      SpiSuperTypeRegistry.SpiSuperTypeRow row) {
    String spelling =
        InheritedSuperclassResolution.firstSuperclassSpelling(file, typeName);
    if (spelling == null) {
      return false;
    }
    // Behavior-identity note (impl-review round 1, finding 5): the
    // pre-#266 form passed the LITERAL "QuartzJobBean" to both shadow
    // guards; this form passes the ACTUAL spelling — outcome-identical
    // on every input (the only simple spelling that can admit is
    // QuartzJobBean itself; any other spelling declines at the
    // resolveKnownFrameworkType filter either way).
    if (spelling.indexOf('.') < 0
        && (SourceMetadataScannerTextLayer12.memberTypeShadowsImportFor(
                file, spelling, typeName)
            || InheritedSuperclassResolution.inheritedMemberTypeShadowsImport(
                scanner, file, spelling, typeName))) {
      return false;
    }
    String fqn = row.canonicalFqns().get(0);
    return scanner
        .resolveKnownFrameworkType(spelling, file, Set.of(fqn))
        .filter(fqn::equals)
        .isPresent();
  }

  /**
   * Arm-A, LEGACY mode: {@code implementsNamedInterface} VERBATIM over
   * the row's FQN — NO shadow guards (the preserved ADMIT-direction
   * gap pinned by {@code QuartzSpiMigrationPinTest}: a member/inherited
   * namesake binds the clause under javac while the gate admits
   * org.quartz.Job — fact-level fabrication bounded by the registrar
   * seam). Closing either gap is a follow-up behavior change, the
   * owner's call.
   */
  static boolean legacyImplements(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String typeName,
      SpiSuperTypeRegistry.SpiSuperTypeRow row) {
    return scanner.implementsNamedInterface(file, typeName, row.canonicalFqns().get(0));
  }

  private static Set<String> canonicalSet(SpiSuperTypeRegistry.SpiSuperTypeRow row) {
    return Set.copyOf(row.canonicalFqns());
  }

  /**
   * True when any in-scope TYPE binds the qualified spelling's first
   * segment (CR-4, matrix row 20): the enclosing-chain member guard
   * (HEADER form — the self-member never fires, JDK-4901280), the
   * inherited-member walk, a same-CU TOP-LEVEL namesake (the header
   * guard structurally skips top-level declarations), a same-package
   * namesake in any selected file, or a single-type import of the
   * name. The wildcard arm is excluded mechanically — a wildcard can
   * never arm this check.
   */
  private static boolean firstSegmentBound(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String typeName,
      String firstSegment) {
    if (SourceMetadataScannerTextLayer12.memberTypeShadowsImportForHeader(
            file, firstSegment, typeName)
        || InheritedSuperclassResolution.inheritedMemberTypeShadowsImport(
            scanner, file, firstSegment, typeName)) {
      return true;
    }
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (firstSegment.equals(type.name())
          && !InheritedSuperclassResolution.isNestedDeclaration(file, type)) {
        return true;
      }
    }
    for (SourceMetadataScannerState.SourceFile candidate : scanner.files()) {
      if (!candidate.packageName().equals(file.packageName())) {
        continue;
      }
      // CR2-4 (PLAN-266 §6): a compact sibling unit's members belong
      // to its implicit class — never unnamed-package top-level types
      // — and cannot shadow this CU's qualified spelling (the
      // javac-probed compact mirror precedent).
      if (CompactSourceFileDetection.isCompactUnit(scanner.context, candidate)) {
        continue;
      }
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(candidate)) {
        if (firstSegment.equals(type.name())
            && !InheritedSuperclassResolution.isNestedDeclaration(candidate, type)) {
          return true;
        }
      }
    }
    return !SourceMetadataScanner.importedTypes(firstSegment, file).isEmpty();
  }

  private SpiClauseResolution() {}
}
