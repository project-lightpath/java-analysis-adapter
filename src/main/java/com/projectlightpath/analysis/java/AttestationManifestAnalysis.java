package com.projectlightpath.analysis.java;

import java.util.List;

/**
 * Manifest-triggered analysis (issue #83 scope extension): ingests an
 * attestation manifest, runs the attestation join for every symbol over
 * the analyzed fact sets, and returns the reverse-chain answers in a
 * deterministic order.
 */
public final class AttestationManifestAnalysis {

  private AttestationManifestAnalysis() {}

  /** Answers every manifest symbol over the fact sets, deterministically ordered. */
  public static List<AttestationReverseChain> analyze(
      SemanticCallFacts facts,
      AttestationManifest manifest) {
    throw new UnsupportedOperationException("not implemented");
  }
}
