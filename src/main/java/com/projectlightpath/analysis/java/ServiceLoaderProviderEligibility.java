package com.projectlightpath.analysis.java;

import java.util.List;

/**
 * Issue #87 RED stub: the provider-eligibility model is not implemented yet.
 * Every entry point abstains (UNKNOWN / false) so the RED cells fail against
 * the real signatures.
 */
final class ServiceLoaderProviderEligibility {
  private ServiceLoaderProviderEligibility() {}

  record Eligibility(String status, String reason, String basis) {
    static final String ELIGIBLE = "eligible";
    static final String INELIGIBLE = "ineligible";
    static final String ABSENT = "absent";
    static final String UNKNOWN = "unknown";
  }

  record ConstructorShape(String access, List<String> reflectionParameters) {}

  record SourceShape(
      String declarationKind,
      boolean publicType,
      boolean abstractType,
      String nestingKind,
      boolean staticType,
      List<ConstructorShape> constructors) {}

  static Eligibility fromIndexMatches(List<JavacSourceSymbolIndex.TypeInfo> matches) {
    return new Eligibility(Eligibility.UNKNOWN, "stub", null);
  }

  static Eligibility fromSourceShape(SourceShape shape) {
    return new Eligibility(Eligibility.UNKNOWN, "stub", null);
  }

  static Eligibility eligibility(AnalysisContext context, String provider) {
    return new Eligibility(Eligibility.UNKNOWN, "stub", null);
  }
}
