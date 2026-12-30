package com.projectlightpath.analysis.java;

/**
 * The {@code @Target} meta-annotation binding-resolution pass (#462):
 * resolves one provability name — {@code Target}, the {@code ElementType}
 * qualifier's leading name, or the {@code TYPE_USE} member, each AS
 * SPELLED at the {@code @Target} use site (a qualified spelling bypasses
 * the ladder) — in one compilation unit's context, through the two-lane
 * JLS 6.4.1/6.5 ladder (PLAN-428-REBUILD §3.2).
 *
 * <p>RED stub (§6 step 3): resolves EVERY name to the real
 * {@code java.lang.annotation} binding — the closed loop's own
 * false-DEFINITE mirror — so every truth-table cell asserting a
 * not-real, ambiguous, unproven, or absent outcome FAILS at RED.
 * GREEN replaces the body with the ladder; this signature is the
 * contract.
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

  /**
   * Resolves {@code spelling} in the declaring unit's context: the
   * unit's own scope facts first (the expression-position lane), the
   * type facts second (the type-position lane), the scan's walked
   * sources for the same-package and on-demand rungs.
   */
  static Binding resolve(SourceMetadataScanner scanner,
      PermitsAstIndex.UnitFacts unit, String spelling) {
    String identity = switch (spelling) {
      case "Target" -> "java.lang.annotation.Target";
      case "ElementType" -> "java.lang.annotation.ElementType";
      case "TYPE_USE" -> "java.lang.annotation.ElementType.TYPE_USE";
      default -> spelling;
    };
    return new Binding(Outcome.RESOLVED, identity, true,
        "RED stub: every name resolves to the real binding");
  }

  private TargetBindingResolver() {}
}
