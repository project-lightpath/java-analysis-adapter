package com.projectlightpath.analysis.java;

import com.sun.source.tree.Tree;
import java.util.List;
import java.util.Set;
import javax.lang.model.element.Modifier;

/**
 * RED_368_1 compile stub — the #368 item-1 index does not exist yet;
 * every member throws so the RED cells fail on execution, not on
 * accidental zero-values. The parse-only implementation lands in the
 * GREEN commit (PLAN-368 §5 item 1).
 */
final class PermitsAstIndex {

  enum Nesting { TOP_LEVEL, MEMBER, LOCAL }

  record Span(long start, long end) {}

  record PermitsEntry(
      boolean simple, String spelling, String dottedForm, long start,
      long end, boolean malformed) {}

  record TypeFacts(
      Tree.Kind kind, String simpleName, String binaryName,
      Nesting nesting, Set<Modifier> flags,
      boolean sealed, boolean nonSealed,
      String extendsClause, List<String> implementsClause,
      List<PermitsEntry> permits, Span headerWindow,
      int parseErrorsInHeader) {}

  record UnitFacts(List<TypeFacts> types, boolean parseFailed) {}

  private PermitsAstIndex() {}

  static UnitFacts parse(String source) {
    throw new UnsupportedOperationException("RED_368_1 stub");
  }
}
