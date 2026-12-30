package com.projectlightpath.analysis.java;

import com.projectlightpath.analysis.java.TargetScopeCollector.TargetScopeFacts;
import com.projectlightpath.analysis.java.TargetScopeCollector.TargetScopeFacts.TargetUse;
import java.util.List;

/**
 * The {@code @Target} meta-annotation binding-resolution pass (#462):
 * resolves one provability name — {@code Target}, the {@code ElementType}
 * qualifier's leading name, or the {@code TYPE_USE} member, each AS
 * SPELLED at the {@code @Target} use site — in one compilation unit's
 * context, through the two-lane JLS 6.4.1/6.5 ladder
 * (PLAN-428-REBUILD §3.2). The lane rungs live in
 * {@link TargetBindingLadder} (the unit-facts consults) and
 * {@link TargetBindingSources} (the scan-side consults); this class is
 * the model's entry and dispatch (the PMD-forced Form A split — the
 * lanes' WMC cannot mint a baseline entry).
 *
 * <p>The TYPE-POSITION lane ({@code Target}, and the qualifier's type
 * fallback) walks strongest claimant first: type parameters, the
 * annotation's enclosing-scope chain, single-level inherited member
 * types, single-type and single-static imports, same-package
 * top-level types, on-demand imports. Fields never capture a type
 * position (t24/t25). The EXPRESSION-POSITION lane (the qualifier's
 * leading name and the {@code TYPE_USE} member) resolves the variable
 * lane first: in-scope fields beat imports by construction (N12/m09),
 * then single-static, then static-on-demand; types never capture an
 * expression position (m10-m13), and only the QUALIFIER falls back to
 * the type lane (e14 — the type-parameter capture). A QUALIFIED
 * spelling bypasses both lanes.
 */
final class TargetBindingResolver {

  /** The binding outcome (§3.2's four values). */
  enum Outcome {
    RESOLVED, AMBIGUOUS, UNRESOLVED, UNPROVEN
  }

  /**
   * One name's binding: the outcome, the resolved identity (null
   * unless RESOLVED), whether that identity IS the real
   * {@code java.lang.annotation} binding for the name, and the
   * evidence chain (which lane and rung decided, against which fact).
   */
  record Binding(Outcome outcome, String identity, boolean real,
      String evidence) {}

  static final String REAL_TARGET = "java.lang.annotation.Target";
  static final String REAL_ELEMENT_TYPE =
      "java.lang.annotation.ElementType";
  static final String REAL_TYPE_USE =
      "java.lang.annotation.ElementType.TYPE_USE";

  /** Resolves {@code spelling} per §3.2's two lanes. */
  static Binding resolve(SourceMetadataScanner scanner,
      PermitsAstIndex.UnitFacts unit, String spelling) {
    TargetUse use = findUse(unit.scope().targetUses(), spelling);
    if (use == null) {
      return new Binding(Outcome.UNRESOLVED, null, false,
          "no @Target use in the unit spells " + spelling);
    }
    if (spelling.equals(use.targetSpelling())) {
      return TargetBindingLadder.typeLane(scanner, unit, use, spelling,
          REAL_TARGET);
    }
    boolean qualifier = spelling.equals(use.qualifierSpelling());
    if (spelling.contains(".")) {
      return new Binding(Outcome.RESOLVED, spelling,
          spelling.equals(qualifier ? REAL_ELEMENT_TYPE : REAL_TYPE_USE),
          "qualified spelling decides its own binding (the bypass)");
    }
    Binding expression = TargetBindingLadder.expressionLane(scanner,
        unit, use, spelling,
        qualifier ? REAL_ELEMENT_TYPE : REAL_TYPE_USE);
    if (expression != null) {
      return expression;
    }
    if (qualifier) {
      return TargetBindingLadder.typeLane(scanner, unit, use, spelling,
          REAL_ELEMENT_TYPE);
    }
    return new Binding(Outcome.UNRESOLVED, null, false,
        "no claimant in the expression lane and no type fallback"
            + " for the member name");
  }

  private static TargetUse findUse(
      List<TargetUse> uses, String spelling) {
    for (TargetUse use : uses) {
      if (spelling.equals(use.targetSpelling())
          || spelling.equals(use.qualifierSpelling())
          || spelling.equals(use.memberSpelling())) {
        return use;
      }
    }
    return null;
  }

  private TargetBindingResolver() {}
}
