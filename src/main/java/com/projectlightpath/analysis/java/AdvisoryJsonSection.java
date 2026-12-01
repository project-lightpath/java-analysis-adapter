package com.projectlightpath.analysis.java;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Issue #108: renders the {@code --advisory} answer section of the
 * manual-analysis output document.
 *
 * <p>RED-stage stub: the section shape is not implemented yet; the
 * cells in {@code ManualAnalysisAdvisoryTest} pin it.
 */
final class AdvisoryJsonSection {
  private AdvisoryJsonSection() {}

  /**
   * Renders the advisory answer section for the queried names: one
   * query entry per name (CLI order, duplicates preserved), plus the
   * advisory-local visibility lists.
   */
  static Map<String, Object> section(
      AdvisoryTypeLookup lookup, List<String> names, SemanticCallFacts facts) {
    return new LinkedHashMap<>();
  }
}
