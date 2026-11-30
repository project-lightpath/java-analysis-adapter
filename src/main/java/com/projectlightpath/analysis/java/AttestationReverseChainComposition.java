package com.projectlightpath.analysis.java;

import java.util.List;

/**
 * The chain-level certainty composition (issue #102): pins a chain's
 * possible {@code declared_invokes} hops when the unique DI wiring and
 * the FLPATH-5075 guaranteed-delegation ladder jointly prove the
 * dispatch. Pure query over the public fact surface — no re-scan, no
 * edge-certainty upgrade, no diagnostics.
 */
final class AttestationReverseChainComposition {

  private AttestationReverseChainComposition() {}

  /**
   * Computes the composition grade for one chain, or null when the
   * chain is already all-definite or any non-definite hop is not
   * pinned. RED stub: always null.
   */
  static AttestationReverseChain.Composition composition(
      AttestationReverseChain.Chain chain,
      List<SemanticCallFacts.Fact> allFacts) {
    return null;
  }
}
