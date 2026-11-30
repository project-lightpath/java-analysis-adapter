package com.projectlightpath.analysis.java;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Manifest-triggered analysis (issue #83 scope extension): ingests an
 * attestation manifest, runs the attestation join for every symbol over
 * the analyzed fact sets, and returns the reverse-chain answers in a
 * deterministic order. One malformed symbol aborts the load (the
 * manifest loader validates); every well-formed symbol gets an answer,
 * including the abstaining ones (no_match / ambiguous).
 */
public final class AttestationManifestAnalysis {

  private AttestationManifestAnalysis() {}

  /** Answers every manifest symbol over the fact sets, deterministically ordered. */
  public static List<AttestationReverseChain> analyze(
      SemanticCallFacts facts,
      AttestationManifest manifest) {
    Objects.requireNonNull(facts, "facts");
    Objects.requireNonNull(manifest, "manifest");
    return manifest.symbols().stream()
        .map(AttestationManifest.Symbol::toAttestationSymbol)
        .map(symbol -> AttestationReverseChainQuery.query(facts, symbol))
        .sorted(Comparator.comparing(
            (AttestationReverseChain chain) -> chain.attestation().displayName())
            .thenComparing(chain -> chain.attestation().descriptor() == null
                ? "" : chain.attestation().descriptor()))
        .toList();
  }
}
