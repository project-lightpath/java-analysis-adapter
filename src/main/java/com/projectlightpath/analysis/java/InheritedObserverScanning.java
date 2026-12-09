package com.projectlightpath.analysis.java;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Issue #172: declares the abstract bean-annotated bases whose
 * {@code @Observes} methods ArC registers through a concrete subclass
 * bean — {@code BeanDeployment.findBeans} walks the superclass chain
 * and adds the inherited observer to the observer map BEFORE the
 * declaring-class abstract check (which only gates the
 * {@code @Dependent} promotion); javap receipts in RESOLUTION-159 and
 * RESOLUTION-172, arc-processor 3.40.1.
 *
 * <p>Bounded to ONE level of extends-clause resolution (the AGENTS
 * site-filter precedent) and to bases that themselves carry a
 * bean-defining annotation — the accidental coverage the #159 kind gate
 * lost. The un-annotated-base shape belongs to the #84/#94
 * inheritance-following family and stays declined. The returned set
 * rides the {@code @Observes} scan's bean-evidence channel ONLY: the
 * {@code @Scheduled} scan keeps declining the same shape (a non-static
 * {@code @Scheduled} on an abstract class is a guaranteed Quarkus build
 * failure, {@code SchedulerProcessor.collectScheduledMethods}).
 *
 * <p>The subclass's bean evidence is evaluated against the UN-WIDENED
 * auto-add-scope set only — a base entering this set must never become
 * bean evidence for ITS OWN superclass (the non-circularity pin, K20:
 * a chain leaf → middle → top restores the middle, not the top).
 */
final class InheritedObserverScanning {

  /**
   * Declaring-type names of abstract bean-annotated bases that declare a
   * canonical {@code @Observes} method and have a single-level concrete
   * subclass bean in the selected files.
   */
  static Set<String> inheritedObserverBases(
      SourceMetadataScanner scanner, Set<String> autoAddScopeTypes) {
    Set<String> result = new HashSet<>();
    for (SourceMetadataScannerState.SourceFile file : scanner.files()) {
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(file)) {
        String typeName = scanner.typeContaining(file, type.start());
        if (isAbstractObservesBeanBase(scanner, file, type, typeName)
            && concreteSubclassBeanExists(
                scanner, typeName, autoAddScopeTypes)) {
          result.add(typeName);
        }
      }
    }
    return Set.copyOf(result);
  }

  /**
   * True when the type meets base conditions 1–3 (PLAN-172 §4): a class
   * (a record cannot be extended; interfaces and enums cannot be
   * superclasses), abstract, carrying a CDI bean-defining annotation,
   * and declaring at least one canonical {@code @Observes} method of its
   * own. Staticness is deliberately not consulted — the direct arm
   * (Gate.BEAN) ignores it too, and the inherited arm inherits that
   * behavior through the same gate (K33, the adapter-consistency
   * contract).
   */
  private static boolean isAbstractObservesBeanBase(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo type,
      String typeName) {
    return "class".equals(type.kind())
        && SourceMetadataScanner.hasModifier(
            scanner.typeAnnotationBlock(file, type.start()), "abstract")
        && FrameworkEntrypointScanning.cdiBeanDeclared(scanner, file, typeName)
        && declaresCanonicalObservesMethod(scanner, file, typeName);
  }

  /**
   * True when one of the type's own methods carries a canonical
   * {@code @Observes} parameter annotation (jakarta or javax — the
   * CDI_OBSERVES_ANNOTATIONS canonical set).
   */
  private static boolean declaresCanonicalObservesMethod(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String typeName) {
    for (SourceMetadataScannerState.MethodInfo method
        : SourceMetadataScanner.methods(file)) {
      if (!scanner.typeContaining(
              file, SourceMetadataScanner.declarationStart(file, method.start()))
          .equals(typeName)) {
        continue;
      }
      if (!SourceMetadataScanner.canonicalAnnotationOccurrences(
              file, method.parameters(), "Observes", observesCanonicalNames())
          .isEmpty()) {
        return true;
      }
    }
    return false;
  }

  /**
   * True when a selected type's extends-clause first name resolves to the
   * base (condition 4a) and that type is bean-declared by the UN-WIDENED
   * evidence of condition 4b: the auto-add-scope promotion, or the Arc
   * bean-candidate kind plus a CDI bean-defining annotation. The bases
   * set being built is never consulted here (non-circularity, K20).
   */
  private static boolean concreteSubclassBeanExists(
      SourceMetadataScanner scanner,
      String baseTypeName,
      Set<String> autoAddScopeTypes) {
    for (SourceMetadataScannerState.SourceFile file : scanner.files()) {
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(file)) {
        String typeName = scanner.typeContaining(file, type.start());
        if (typeName.equals(baseTypeName)
            || !extendedSuperclass(scanner, file, typeName)
                .map(baseTypeName::equals)
                .orElse(false)) {
          continue;
        }
        if (autoAddScopeTypes.contains(typeName)
            || (FrameworkEntrypointScanning.isArcBeanKindDeclaredType(
                    scanner, file, typeName)
                && FrameworkEntrypointScanning.cdiBeanDeclared(
                    scanner, file, typeName))) {
          return true;
        }
      }
    }
    return false;
  }

  /**
   * Resolves the extends-clause FIRST superclass name of one declared
   * type through the two-arg {@code resolveReferenceType} (the JLS 6.4.1
   * precedence: single-type import, then the qualified spelling, then
   * same package, then on-demand import; ambiguous at any step ⇒
   * empty). The extends index is depth-aware — a type-parameter bound's
   * {@code extends} precedes the superclass clause — and the clause ends
   * at {@code implements} or {@code permits} (the Quartz arm-B
   * precedent, QuartzJobRegistrationScanning). A SIMPLE spelling binds
   * to an enclosing member type before the import (JLS 6.4.1), so the
   * memberTypeShadowsImport guard declines those (K25); generics are
   * stripped by {@code typeNames} (K21) but type annotations are not
   * (K34, a documented false-decline residual).
   */
  private static Optional<String> extendedSuperclass(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String typeName) {
    String header = SourceMetadataScanner.maskStringLiterals(
        SourceMetadataScanner.typeHeader(file, typeName));
    int extendsIndex =
        SourceMetadataScanner.topLevelKeywordIndex(header, "extends");
    if (extendsIndex < 0) {
      return Optional.empty();
    }
    int from = extendsIndex + "extends".length();
    int implementsIndex =
        SourceMetadataScanner.keywordIndexAfter(header, "implements", from);
    int permitsIndex =
        SourceMetadataScanner.keywordIndexAfter(header, "permits", from);
    int end = implementsIndex >= 0
        ? implementsIndex
        : permitsIndex >= 0 ? permitsIndex : header.length();
    List<String> superclass =
        SourceMetadataScanner.typeNames(header.substring(from, end));
    if (superclass.isEmpty()) {
      return Optional.empty();
    }
    String spelling = superclass.get(0);
    if (spelling.indexOf('.') < 0
        && QuartzRegistrarSiteScanning.memberTypeShadowsImport(
            scanner, file, spelling, typeName)) {
      return Optional.empty();
    }
    return scanner.resolveReferenceType(spelling, file);
  }

  /** The canonical @Observes spellings, shared with the scan's mechanism map. */
  private static Set<String> observesCanonicalNames() {
    return Set.copyOf(FrameworkEntrypointScanning
        .CDI_OBSERVES_ANNOTATIONS.get("Observes").canonicalNames());
  }

  private InheritedObserverScanning() {}
}
