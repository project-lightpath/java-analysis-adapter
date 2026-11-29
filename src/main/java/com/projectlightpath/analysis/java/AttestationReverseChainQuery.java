package com.projectlightpath.analysis.java;

/**
 * The adapter-owned attestation join (issue #83, ADR-0057): resolves one
 * attested public symbol (class + method + optional JVM descriptor)
 * against the emitted {@link SemanticCallFacts} and answers the reverse
 * chain to an entrypoint root with per-edge certainty. Pure query over
 * the public fact surface — no re-scan, no certainty upgrades, abstains
 * on no-match and ambiguous match.
 */
public final class AttestationReverseChainQuery {

  private AttestationReverseChainQuery() {}

  /** Joins one attested symbol against the fact sets. */
  public static AttestationReverseChain query(
      SemanticCallFacts facts,
      AttestationSymbol symbol) {
    throw new UnsupportedOperationException("not implemented");
  }
}
