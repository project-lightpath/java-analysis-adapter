package com.projectlightpath.analysis.java;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The inactive-candidate-type set of the observer witness channel
 * (#301, PLAN-301 D6 — thread 4923679865's observer-side sibling, the
 * DEFAULT disposition). EXTRACTED from
 * {@code BoundedFrameworkModelEntrypointFacts} as a behavior-identical
 * placement change the PMD GodClass metric forced on the post-D6 tree
 * (measured under the digest-pinned Temurin 17; the
 * {@code JavacStrictMemberCorrelation} / {@code JavacOverloadBijection}
 * precedents — placement documented per AGENTS).
 *
 * <p>A type is INACTIVE iff it has at least one matching candidate row
 * and EVERY matching row is {@code active == FALSE} — the DROP choice,
 * never POSSIBLE-retention, mirroring the injection channel's
 * fail-open ruling 4925229439: absent rows, null-active rows, and any
 * active row keep the child witnessing (a type with no matching row
 * never enters the set). Matching: {@code candidateType} ONLY (never
 * contracts), resolved through {@code canonicalType} against the
 * type's own file, generics-gated; an unresolvable or ambiguous
 * spelling matches NOTHING (fail-open — a DROP path must over-match
 * nothing, the decline-direction rule).
 *
 * <p>Divergence receipts (PLAN-301 D6): the injection channel's
 * {@code inactiveOwner} ALSO treats profile mismatch as inactive; this
 * set is {@code active == FALSE} only (the routed thread's binding
 * contract) — profile-inactive children still witness here, bounded
 * follow-up scope. {@code candidateMetadataActive} is not reusable at
 * this granularity (it keys on a scanned {@code BeanCandidate}; the
 * witness walk holds type names) — the row-level all-rows-FALSE rule
 * mirrors its state combination exactly.
 */
final class InactiveWitnessTypes {
  private InactiveWitnessTypes() {}

  /**
   * The inactive witness types for one scan: empty on the non-Quarkus
   * arm (the observer channel is Quarkus-only) and when the context
   * carries no candidate rows.
   */
  static Set<String> inactiveWitnessTypes(
      AnalysisContext context,
      SourceMetadataScanner scanner,
      AnalysisContext.Framework framework) {
    if (framework != AnalysisContext.Framework.QUARKUS) {
      return Set.of();
    }
    List<AnalysisContext.BindingCandidateMetadata> rows =
        context.bindingCandidates();
    if (rows.isEmpty()) {
      return Set.of();
    }
    Set<String> result = new HashSet<>();
    for (SourceMetadataScannerState.SourceFile file : scanner.files()) {
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(file)) {
        String typeName = scanner.typeContaining(file, type.start());
        if (!result.contains(typeName)
            && typeInactive(rows, file, typeName, scanner)) {
          result.add(typeName);
        }
      }
    }
    return Set.copyOf(result);
  }

  /**
   * One type's inactivity: at least one matching row, every matching
   * row {@code active == FALSE}, matching on candidateType only
   * (canonicalType against the type's own file, generics-gated,
   * fail-open on unresolvable spellings).
   */
  private static boolean typeInactive(
      List<AnalysisContext.BindingCandidateMetadata> rows,
      SourceMetadataScannerState.SourceFile file,
      String typeName,
      SourceMetadataScanner scanner) {
    boolean anyRow = false;
    for (AnalysisContext.BindingCandidateMetadata row : rows) {
      if (BoundedFrameworkModelTypeParsing.hasGenericArguments(row.candidateType())) {
        continue;
      }
      Optional<String> canonical = BoundedFrameworkModelTypeParsing.canonicalType(
          row.candidateType(), file, scanner);
      if (canonical.isEmpty() || !canonical.get().equals(typeName)) {
        continue;
      }
      if (row.active() != Boolean.FALSE) {
        return false;
      }
      anyRow = true;
    }
    return anyRow;
  }
}
