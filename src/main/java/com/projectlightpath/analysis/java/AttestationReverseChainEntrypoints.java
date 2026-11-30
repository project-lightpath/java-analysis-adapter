package com.projectlightpath.analysis.java;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The ADR-0057 presentation contract (issue #100): one representative
 * chain per unique start–end combination — the shortest path per
 * (symbol, entrypoint) pair, no duplicate graphs. The representative is
 * one of the enumerated chains verbatim: per-edge certainty is carried,
 * never synthesized or upgraded (the #83 certainty-passthrough
 * doctrine). Selection per root factId: shortest edge count (zero-hop
 * included), tie prefer {@code allEdgesDefinite}, tie first in the
 * deterministic {@code chains()} emission order.
 */
final class AttestationReverseChainEntrypoints {

  private AttestationReverseChainEntrypoints() {}

  /** Selects the representative chain per unique root factId, ordered by root factId. */
  static List<AttestationReverseChain.Chain> select(
      List<AttestationReverseChain.Chain> chains) {
    Map<String, AttestationReverseChain.Chain> representatives = new TreeMap<>();
    for (AttestationReverseChain.Chain chain : chains) {
      String key = chain.root().factId();
      AttestationReverseChain.Chain current = representatives.get(key);
      if (current == null || preferred(chain, current)) {
        representatives.put(key, chain);
      }
    }
    return List.copyOf(representatives.values());
  }

  /** True when {@code candidate} beats the current representative under the selection rule. */
  private static boolean preferred(
      AttestationReverseChain.Chain candidate,
      AttestationReverseChain.Chain current) {
    if (candidate.edges().size() != current.edges().size()) {
      return candidate.edges().size() < current.edges().size();
    }
    return candidate.allEdgesDefinite() && !current.allEdgesDefinite();
  }
}
