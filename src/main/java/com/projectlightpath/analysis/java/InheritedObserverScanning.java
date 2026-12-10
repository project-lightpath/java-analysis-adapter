package com.projectlightpath.analysis.java;

import java.util.HashSet;
import java.util.Set;

/**
 * Issue #172: declares the abstract bean-annotated bases whose
 * {@code @Observes} methods ArC registers through a concrete subclass
 * bean — {@code BeanDeployment.findBeans} walks the superclass chain
 * and adds the inherited observer to the observer map BEFORE the
 * declaring-class abstract check (which only gates the
 * {@code @Dependent} promotion); javap receipts in RESOLUTION-159 and
 * RESOLUTION-172, arc-processor 3.40.1. The walk reads the Jandex
 * INDEX ({@code IndexClassLookupUtils.getClassByName}), not bean
 * candidates — so the base's own veto (K55) or non-candidate shape
 * is irrelevant to registration.
 *
 * <p>Bounded to ONE level of extends-clause resolution ({@link
 * InheritedSuperclassResolution}, the AGENTS site-filter precedent) and
 * to bases that themselves carry a bean-defining annotation — the
 * accidental coverage the #159 kind gate lost. The un-annotated-base
 * shape belongs to the #84/#94 inheritance-following family and stays
 * declined. The returned set rides the {@code @Observes} scan's
 * bean-evidence channel ONLY: the {@code @Scheduled} scan keeps
 * declining the same shape (a non-static {@code @Scheduled} on an
 * abstract class is a guaranteed Quarkus build failure,
 * {@code SchedulerProcessor.collectScheduledMethods}).
 *
 * <p>The subclass's bean evidence is evaluated against the UN-WIDENED
 * auto-add-scope set only — a base entering this set must never become
 * bean evidence for ITS OWN superclass (the non-circularity pin, K20:
 * a chain leaf → middle → top restores the middle, not the top). The
 * witness uses the unified #159 Part 2 bean-candidate predicate
 * ({@code isQuarkusBeanCandidateDeclared}): a non-static-member
 * subclass (K57) or a vetoed subclass (K50) is not a bean candidate
 * and witnesses nothing.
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
        Set<String> observesMethodSignatureKeys =
            observesMethodSignatureKeys(scanner, file, typeName);
        if (isAbstractObservesBeanBase(scanner, file, type, typeName)
            && !observesMethodSignatureKeys.isEmpty()
            && concreteSubclassBeanExists(
                scanner, typeName, observesMethodSignatureKeys, autoAddScopeTypes)) {
          result.add(typeName);
        }
      }
    }
    return Set.copyOf(result);
  }

  /**
   * True when the type meets base conditions 1–3 (PLAN-172 §4,
   * extended by the CodeRabbit round on #226, CR-3): a class (a record
   * cannot be extended; interfaces and enums cannot be superclasses),
   * carrying a CDI bean-defining annotation, and NOT a standalone bean
   * under its own shape — ABSTRACT (the original #172 condition:
   * Arc's candidate loop rejects abstract classes) OR CONCRETE BUT
   * VETOED (the Part-2 condition: the candidate loop skips
   * `SkippedReason.VETOED`, so the base's `@Observes` method is never
   * registered standalone). In both shapes ArC still registers the
   * inherited observer through a concrete subclass BEAN — the
   * superclass walk reads the Jandex index, not candidates, for
   * abstract and concrete bases alike (javap
   * `IndexClassLookupUtils.getClassByName`, offsets 1185–1212), and
   * the base's veto/abstractness only removes the base from
   * candidacy. The canonical-@Observes condition is the non-empty
   * method-name set. Staticness is deliberately not consulted — the
   * direct arm (Gate.BEAN) ignores it too, and the inherited arm
   * inherits that behavior through the same gate (K33, the
   * adapter-consistency contract).
   */
  private static boolean isAbstractObservesBeanBase(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo type,
      String typeName) {
    return "class".equals(type.kind())
        && FrameworkEntrypointScanning.cdiBeanDeclared(scanner, file, typeName)
        && (SourceMetadataScanner.hasModifier(
                scanner.typeAnnotationBlock(file, type.start()), "abstract")
            || ArcVetoScanning.isArcVetoed(scanner, file, typeName));
  }

  /**
   * The SIGNATURE KEYS of the type's own methods carrying a canonical
   * {@code @Observes} parameter annotation (jakarta or javax — the
   * CDI_OBSERVES_ANNOTATIONS canonical set); empty when the type
   * declares none. The key mirrors ArC's MethodSignatureKey as far as
   * the text seam allows: method name, parameter TYPE texts
   * (annotations and names ignored — the parameters() parser), and the
   * return type, whitespace-normalized.
   */
  private static Set<String> observesMethodSignatureKeys(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String typeName) {
    Set<String> result = new HashSet<>();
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
        result.add(observerSignatureKey(scanner, file, method));
      }
    }
    return result;
  }

  /**
   * True when the type declares a method whose signature key collides
   * with one of the given base keys — ArC's
   * {@code Methods.isOverridden}-equivalent dedupe (name + parameter
   * types + return type; visibility and staticness ignored, JLS
   * override semantics do NOT apply — a private same-signature
   * namesake still costs the witness because ArC's key ignores
   * visibility; a same-name OVERLOAD with a different signature does
   * not). See {@link #concreteSubclassBeanExists}.
   */
  private static boolean declaresCollidingMethod(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String typeName,
      Set<String> baseObserverSignatureKeys) {
    for (SourceMetadataScannerState.MethodInfo method
        : SourceMetadataScanner.methods(file)) {
      if (!baseObserverSignatureKeys.contains(
              observerSignatureKey(scanner, file, method))) {
        continue;
      }
      if (scanner.typeContaining(
              file, SourceMetadataScanner.declarationStart(file, method.start()))
          .equals(typeName)) {
        return true;
      }
    }
    return false;
  }

  /** The signature key of one method (see {@link #observesMethodSignatureKeys}). */
  private static String observerSignatureKey(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.MethodInfo method) {
    StringBuilder key = new StringBuilder(method.name()).append('\u0000');
    for (SourceMetadataScannerState.Parameter parameter
        : SourceMetadataScanner.parameters(file, method.parameters())) {
      key.append(parameter.type().replaceAll("\\s+", "")).append(',');
    }
    return key.append('\u0000')
        .append(method.returnType().replaceAll("\\s+", ""))
        .toString();
  }

  /**
   * True when a selected type's extends-clause first name resolves to the
   * base (condition 4a) and that type is bean-declared by the UN-WIDENED
   * evidence of condition 4b: the auto-add-scope promotion, or the Arc
   * bean-candidate kind plus a CDI bean-defining annotation. The bases
   * set being built is never consulted here (non-circularity, K20).
   *
   * <p>A subclass that declares a method with the SAME SIGNATURE KEY as
   * one of the base's @Observes methods is not a promotion witness
   * (CodeRabbit round on #214): ArC's inherited-method walk dedupes by
   * {@code MethodSignatureKey} — name, parameter types, and return
   * type, with visibility and staticness IGNORED (Jandex: "everything
   * else is ignored, including visibility") — and skips the inherited
   * observer when the subclass declares a colliding key; a re-declared
   * @Observes override is registered as the SUBCLASS's observer (which
   * the direct arm emits on its own). The key is compared on
   * parameter/return TYPE TEXT, approximating Jandex's erased types:
   * the under-match residual is generic specialization (different
   * text, same erasure keeps the witness — recorded in
   * PLAN-172-coderabbit-rounds); a PARTIAL override (the subclass
   * overrides one of several @Observes methods) loses the
   * non-overridden methods' registration at type granularity — both
   * bounded residuals of the type-level channel.
   */
  private static boolean concreteSubclassBeanExists(
      SourceMetadataScanner scanner,
      String baseTypeName,
      Set<String> baseObservesMethodNames,
      Set<String> autoAddScopeTypes) {
    for (SourceMetadataScannerState.SourceFile file : scanner.files()) {
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(file)) {
        String typeName = scanner.typeContaining(file, type.start());
        if (typeName.equals(baseTypeName)
            || !InheritedSuperclassResolution.extendedSuperclass(scanner, file, typeName)
                .map(baseTypeName::equals)
                .orElse(false)) {
          continue;
        }
        if (declaresCollidingMethod(scanner, file, typeName, baseObservesMethodNames)) {
          continue;
        }
        if (autoAddScopeTypes.contains(typeName)
            || FrameworkEntrypointScanning.isQuarkusBeanCandidateDeclared(
                scanner, file, typeName)) {
          return true;
        }
      }
    }
    return false;
  }

  /** The canonical @Observes spellings, shared with the scan's mechanism map. */
  private static Set<String> observesCanonicalNames() {
    return Set.copyOf(FrameworkEntrypointScanning
        .CDI_OBSERVES_ANNOTATIONS.get("Observes").canonicalNames());
  }

  private InheritedObserverScanning() {}
}
