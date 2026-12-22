package com.projectlightpath.analysis.java;

import java.util.HashSet;
import java.util.Set;

/**
 * The Quarkus auto-add-scope promotion sets (#159 P2.15 F5, split from
 * {@link FrameworkEntrypointScanning} after F5 tripped PMD's GodClass
 * on that class — the {@link ArcVetoScanning} precedent): the declaring
 * types the VertxProcessor and SchedulerProcessor auto-add-scope build
 * steps promote to beans. Both mirror the ArC candidate filter through
 * {@link FrameworkEntrypointScanning#isArcBeanClassShape} (the
 * transformers have no shape filter of their own, but ArC rejects the
 * promoted abstract/enum/local/inner/vetoed classes anyway — raw
 * sources 3.40.1; the findBeans candidate-loop receipts live in
 * RESOLUTION-159).
 */
final class AutoAddScopeTypesScanning {

  /**
   * Declaring types promoted to beans by VertxProcessor auto-add-scope:
   * a canonical {@code @ConsumeEvent} method on an Arc bean-class shape.
   * Rides the observer evidence channel and the #172 witness
   * (#94's model, K47/E18).
   *
   * <p>P2.15 F5 note: this builder and the scheduler mirror below are
   * the ONLY promotion builders; the ConsumeEvent canonical literal is
   * the builder's own (a pre-existing pattern, unchanged), while the
   * scheduler mirror reuses its mechanism map so no second literal can
   * drift. The method-annotation block is run through the full mask
   * discipline before the canonical occurrence check (#238 seed S1:
   * a nested annotation VALUE or a two-literal shape must not promote
   * the class; K127b), and an ANONYMOUS declaration promotes NOTHING —
   * its owner string is the `unknown` sentinel and would credit a real
   * same-file class with a promotion it never earned (K145).
   */
  static Set<String> consumeEventAutoAddScopeTypes(SourceMetadataScanner scanner) {
    Set<String> result = new HashSet<>();
    for (SourceMetadataScannerState.SourceFile file : scanner.files()) {
      for (SourceMetadataScannerState.MethodInfo method
          : SourceMetadataScanner.methods(file)) {
        // #238 seed S1 (K145): an ANONYMOUS declaration promotes
        // nothing — declared positions are never anonymous, so real
        // consumers are untouched.
        String declaringType = promotableDeclaringType(scanner, file, method);
        if (declaringType == null) {
          continue;
        }
        if (canonicalMethodAnnotation(scanner, file, method, declaringType, "ConsumeEvent",
                Set.of("io.quarkus.vertx.ConsumeEvent"))
            && FrameworkEntrypointScanning.isArcBeanClassShape(
                scanner, file, declaringType)) {
          result.add(declaringType);
        }
      }
    }
    return Set.copyOf(result);
  }

  /**
   * Declaring types promoted to beans by SchedulerProcessor's
   * auto-add-scope: a canonical INSTANCE {@code @Scheduled} method on
   * an Arc bean-class shape — the exact mirror of
   * {@link #consumeEventAutoAddScopeTypes}, reusing the mechanism
   * map's canonical names (no literal re-spelling). The instance
   * filter is load-bearing: the raw-index STATIC branch (FV5)
   * schedules methods on non-bean classes and is NOT bean evidence
   * (K93b). #238 item 2 (R3 closed): this set is BOTH a #172 witness
   * kind (InheritedObserverScanning) AND type-level observer
   * evidence in the @Observes scan (the class's OWN observer
   * registers, K107) — no longer witness-only. The same K145
   * anonymous-position skip and the same mask discipline as the
   * ConsumeEvent twin apply (K127b).
   */
  static Set<String> schedulerAutoAddScopeTypes(SourceMetadataScanner scanner) {
    Set<String> result = new HashSet<>();
    for (SourceMetadataScannerState.SourceFile file : scanner.files()) {
      for (SourceMetadataScannerState.MethodInfo method
          : SourceMetadataScanner.methods(file)) {
        // #238 seed S1 (K145): see the ConsumeEvent twin — an
        // anonymous declaration promotes nothing.
        String declaringType = promotableDeclaringType(scanner, file, method);
        if (declaringType == null) {
          continue;
        }
        if (canonicalMethodAnnotation(scanner, file, method, declaringType, "Scheduled",
                Set.copyOf(FrameworkEntrypointScanning.QUARKUS_SCHEDULED_ANNOTATIONS
                    .get("Scheduled").canonicalNames()))
            && !SourceMetadataScanner.hasModifier(
                method.annotationBlock(), "static")
            && FrameworkEntrypointScanning.isArcBeanClassShape(
                scanner, file, declaringType)) {
          result.add(declaringType);
        }
      }
    }
    return Set.copyOf(result);
  }

  /**
   * True when the method's annotation block carries a canonical
   * occurrence of the given simple name, through the full mask
   * discipline (#238 seed S1: a literal containing {@code "@c(}
   * before a real direct annotation, a nested annotation value, or
   * commented delimiter content must not desync the masker —
   * stripComments, then maskStringLiterals, then the argument mask).
   */
  private static boolean canonicalMethodAnnotation(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.MethodInfo method,
      // #246 item B: the method's DECLARING type — the
      // member-type-shadows-import guard's scope anchor (JLS
      // 6.4.1/6.3; the method-block occurrence's owner).
      String declaringType,
      String simpleName,
      Set<String> canonicalNames) {
    return !SourceMetadataScanner.canonicalAnnotationOccurrences(
            scanner,
            // #301 (PLAN-301 D5): a METHOD ANNOTATION BLOCK is a BODY
            // site (the declaring type's own inherited members are in
            // scope, JLS 6.3) — classified by block kind, not channel.
            InheritedShadowScope.BODY,
            file,
            declaringType,
            SourceMetadataScanner.maskAnnotationArguments(
                SourceMetadataScanner.maskStringLiterals(
                    SourceMetadataScanner.stripComments(
                        method.annotationBlock()))),
            simpleName, canonicalNames, false)
        .isEmpty();
  }

  /**
   * The method's declaring type when the declaration position is
   * PROMOTABLE — never anonymous (K145: an anonymous declaration's
   * owner string is the `unknown` sentinel and would credit a real
   * same-file class with a promotion it never earned); null when the
   * position is anonymous. Extracted shared plumbing of the two
   * promotion builders (PMD CPD placement — behavior identical).
   */
  private static String promotableDeclaringType(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.MethodInfo method) {
    if (SourceMetadataScanner.anonymousTypeContaining(
            file,
            SourceMetadataScanner.declarationStart(file, method.start())) != null) {
      return null;
    }
    return scanner.typeContaining(
        file, SourceMetadataScanner.declarationStart(file, method.start()));
  }

  private AutoAddScopeTypesScanning() {}
}
