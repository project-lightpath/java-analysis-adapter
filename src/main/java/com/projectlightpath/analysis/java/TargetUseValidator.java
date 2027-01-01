package com.projectlightpath.analysis.java;

/**
 * The {@code @Target} whole-argument-list validator (binding-002):
 * adjudicates one {@code @interface}'s {@code @Target} fact into the
 * five-class verdict vocabulary. RED-stage compile stub — the
 * decision procedure lands in GREEN_463_1.
 */
final class TargetUseValidator {

  /** The five verdict classes (binding-002's decision table). */
  enum VerdictClass {
    PROVEN, REJECTED_BINDING, UNPROVEN_BINDING, REJECTED_SHAPE,
    REJECTED_VALUE_SET
  }

  /** One verdict: the class, and the reason riding the evidence chain. */
  record Verdict(VerdictClass clazz, String reason) {}

  /**
   * Adjudicates the {@code @Target} fact of {@code declaringInterface}
   * in the unit's context. RED stub: returns null (behavior-neutral,
   * documented in the RED commit message).
   */
  static Verdict verdict(SourceMetadataScanner scanner,
      PermitsAstIndex.UnitFacts unit, String declaringInterface) {
    return null;
  }

  private TargetUseValidator() {}
}
