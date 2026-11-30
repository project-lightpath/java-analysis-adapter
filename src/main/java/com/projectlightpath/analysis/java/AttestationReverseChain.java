package com.projectlightpath.analysis.java;

import java.util.List;

/**
 * Result of the attestation-manifest to start-node join (issue #83): the
 * reverse-chain answer for one attested public symbol, with per-edge
 * certainty, root-bounded definiteness, and abstention on no-match or
 * ambiguous match. A definite-only chain, a chain containing possible
 * edges, and a definite-only chain to a possible root are three different
 * answers.
 */
public record AttestationReverseChain(
    AttestationSymbol attestation,
    MappingStatus mappingStatus,
    String detail,
    List<Chain> chains,
    List<Unterminated> unterminated) {

  /** The attestation RFE's consumer-derived mapping status vocabulary. */
  public enum MappingStatus {
    MATCHED("matched"),
    NO_MATCH("no_match"),
    AMBIGUOUS("ambiguous");

    private final String id;

    MappingStatus(String id) {
      this.id = id;
    }

    public String id() {
      return id;
    }
  }

  /** Whether an edge or root's target identity was descriptor-verified. */
  public enum DescriptorStatus {
    CONFIRMED("confirmed"),
    UNCONFIRMED("unconfirmed");

    private final String id;

    DescriptorStatus(String id) {
      this.id = id;
    }

    public String id() {
      return id;
    }
  }

  /** One walked fact as a chain edge, carrying the fact's own certainty. */
  public record Edge(
      String factId,
      String factSet,
      String relationshipType,
      String caller,
      String callee,
      SemanticCallFacts.Certainty certainty,
      String calleeSignature,
      DescriptorStatus descriptorStatus) {}

  /** The entrypoint root a chain terminates at. */
  public record Root(
      String factId,
      String caller,
      SemanticCallFacts.Certainty certainty,
      String relationshipType,
      DescriptorStatus descriptorStatus) {}

  /** One root-terminated path from the attested symbol to an entrypoint. */
  public record Chain(
      List<Edge> edges,
      boolean allEdgesDefinite,
      boolean definite,
      Root root,
      Composition composition) {

    /** Compatibility constructor: no composition claim (issue #102). */
    public Chain(
        List<Edge> edges,
        boolean allEdgesDefinite,
        boolean definite,
        Root root) {
      this(edges, allEdgesDefinite, definite, root, null);
    }
  }

  /**
   * The chain-level composition grade (issue #102): a chain whose
   * non-definite hops are all pinned by the unique-wiring +
   * guaranteed-delegation composition. Additive to — never an upgrade
   * of — the per-edge certainty, {@code allEdgesDefinite}, or
   * {@code definite}; the per-hop fact ids keep WHICH hops were proven
   * how visible (the #83 passthrough contract).
   */
  public record Composition(Grade grade, List<PinnedHop> hops) {

    /** The composition outcome, keyed on the wiring facts' certainty. */
    public enum Grade {
      PROVEN_BY_COMPOSITION("proven_by_composition"),
      UNIQUE_CANDIDATE_WIRING("unique_candidate_wiring");

      private final String id;

      Grade(String id) {
        this.id = id;
      }

      public String id() {
        return id;
      }
    }

    /** One pinned declared_invokes hop and the facts that pinned it. */
    public record PinnedHop(
        String edgeFactId,
        List<String> wiringFactIds,
        List<String> delegationFactIds) {}
  }

  /** A branch that ends without a root, with its reason. */
  public record Unterminated(
      List<Edge> edges,
      String reason,
      String detail) {}

  /**
   * ADR-0057 presentation contract (issue #100): the representative
   * chain per unique entrypoint — one chain per unique start–end
   * combination, shortest path, no duplicate graphs. Derived
   * deterministically from {@link #chains()}: shortest edge count, tie
   * prefer {@code allEdgesDefinite}, tie first in emission order,
   * keyed by root factId.
   */
  public List<Chain> entrypoints() {
    return AttestationReverseChainEntrypoints.select(chains);
  }
}
