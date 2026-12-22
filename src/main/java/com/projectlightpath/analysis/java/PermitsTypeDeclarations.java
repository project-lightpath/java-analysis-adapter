package com.projectlightpath.analysis.java;

import java.util.List;

/**
 * RED_368_2 stub (PLAN-368 §5 item 2): the kind/name authority for the
 * type-declaration memo slot — the parse-only index list when the
 * fail-closed authority rule holds, the text-layer list otherwise.
 * Every member throws until GREEN_368_2; the cells in
 * {@code PermitsTypeDeclarationsTest} pin the contract.
 */
final class PermitsTypeDeclarations {

  private PermitsTypeDeclarations() {}

  static List<SourceMetadataScannerState.TypeInfo> of(
      String rawSource, String maskedSource, boolean implicitClass) {
    throw new UnsupportedOperationException("RED_368_2");
  }

  static List<SourceMetadataScannerState.TypeInfo> indexOrText(
      PermitsAstIndex.UnitFacts facts, String maskedSource,
      boolean implicitClass) {
    throw new UnsupportedOperationException("RED_368_2");
  }
}
