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
   * drift.
   */
  static Set<String> consumeEventAutoAddScopeTypes(SourceMetadataScanner scanner) {
    Set<String> result = new HashSet<>();
    for (SourceMetadataScannerState.SourceFile file : scanner.files()) {
      for (SourceMetadataScannerState.MethodInfo method
          : SourceMetadataScanner.methods(file)) {
        // #242 round 17 (DFTIf): an ANONYMOUS declaration promotes
        // NOTHING — its owner string is the `unknown` sentinel and
        // would credit a real same-file class with a promotion it
        // never earned (K145). Declared positions are never
        // anonymous, so real schedules/consumers are untouched.
        if (SourceMetadataScanner.anonymousTypeContaining(
                file,
                SourceMetadataScanner.declarationStart(file, method.start())) != null) {
          continue;
        }
        String declaringType = scanner.typeContaining(
            file, SourceMetadataScanner.declarationStart(file, method.start()));
        if (canonicalMethodAnnotation(file, declaringType, method,
                "ConsumeEvent", Set.of("io.quarkus.vertx.ConsumeEvent"))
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
   * (K93b). #238 item 2 (R3 closed): the set is BOTH a #172 witness
   * kind (InheritedObserverScanning) AND type-level observer
   * evidence in the @Observes scan (the class's OWN observer
   * registers, K107) — no longer witness-only.
   */
  static Set<String> schedulerAutoAddScopeTypes(SourceMetadataScanner scanner) {
    Set<String> result = new HashSet<>();
    for (SourceMetadataScannerState.SourceFile file : scanner.files()) {
      for (SourceMetadataScannerState.MethodInfo method
          : SourceMetadataScanner.methods(file)) {
        // #242 round 17 (DFTIf): see the ConsumeEvent twin — an
        // anonymous declaration promotes nothing (K145).
        if (SourceMetadataScanner.anonymousTypeContaining(
                file,
                SourceMetadataScanner.declarationStart(file, method.start())) != null) {
          continue;
        }
        String declaringType = scanner.typeContaining(
            file, SourceMetadataScanner.declarationStart(file, method.start()));
        if (canonicalMethodAnnotation(file, declaringType, method,
                "Scheduled",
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
   * occurrence of the given simple name, through the full C7vu5
   * mask discipline and the ENCLOSING-SCOPED member-namesake guard
   * (#242 rounds 14-18: a literal containing {@code "@c(} before a
   * real direct annotation desyncs a masker that has not seen
   * masked literals, and a member type with the annotation's name
   * shadows the import at the declaring scope — the shared
   * canonicalAnnotationOccurrences seam carries both guards). PMD
   * CPD placement note: extracted from the two promotion builders
   * in round 18 — behavior identical, the duplication the round-14
   * edits introduced tripped the CPD gate.
   */
  private static boolean canonicalMethodAnnotation(
      SourceMetadataScannerState.SourceFile file,
      String declaringType,
      SourceMetadataScannerState.MethodInfo method,
      String simpleName,
      java.util.Set<String> canonicalNames) {
    return !SourceMetadataScanner.canonicalAnnotationOccurrences(
            file, declaringType,
            SourceMetadataScanner.maskAnnotationArguments(
                SourceMetadataScanner.maskStringLiterals(
                    SourceMetadataScanner.stripComments(
                        method.annotationBlock()))),
            simpleName, canonicalNames)
        .isEmpty();
  }

  private AutoAddScopeTypesScanning() {}
}
