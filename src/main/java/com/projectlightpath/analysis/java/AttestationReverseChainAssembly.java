package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.List;

/**
 * Result assembly for the attestation join walk (issue #83): builds the
 * edge, root, and chain records with the descriptor-qualification
 * statuses from PLAN-83 (start-edge confirmation, mid-edge confirmation,
 * and the every-in-play-descriptor root rule).
 */
final class AttestationReverseChainAssembly {

  private final AttestationSymbol symbol;

  AttestationReverseChainAssembly(AttestationSymbol symbol) {
    this.symbol = symbol;
  }

  /** Builds a root-only chain for a zero-hop attestation. */
  AttestationReverseChain.Chain zeroHopChain(SemanticCallFacts.Fact root) {
    return new AttestationReverseChain.Chain(
        List.of(),
        true,
        root.certainty() == SemanticCallFacts.Certainty.DEFINITE,
        root(root, symbol.hasDescriptor()
            ? List.of(symbol.descriptor())
            : List.of()));
  }

  /** Builds a walked chain terminating at one root. */
  AttestationReverseChain.Chain chain(
      List<AttestationReverseChain.Edge> path,
      SemanticCallFacts.Fact root,
      String terminalDescriptor) {
    boolean allDefinite = path.stream()
        .allMatch(edge -> edge.certainty() == SemanticCallFacts.Certainty.DEFINITE);
    return new AttestationReverseChain.Chain(
        List.copyOf(path),
        allDefinite,
        allDefinite && root.certainty() == SemanticCallFacts.Certainty.DEFINITE,
        root(root, inPlayDescriptors(terminalDescriptor)));
  }

  /** Builds a walked edge record from one fact. */
  static AttestationReverseChain.Edge edge(
      SemanticCallFacts.Fact fact,
      AttestationReverseChain.DescriptorStatus status) {
    return new AttestationReverseChain.Edge(
        fact.id(),
        fact.factSet().id(),
        fact.relationshipType(),
        fact.caller(),
        fact.callee(),
        fact.certainty(),
        // The output field is the fact's calleeSignature evidence only —
        // a targetDescriptor-only fact carries none (the W11 doctrine).
        AttestationReverseChainFacts.evidenceAttribute(fact, "calleeSignature"),
        status);
  }

  /** Start-edge status: confirmed only when the attestation descriptor matched. */
  AttestationReverseChain.DescriptorStatus startStatus(SemanticCallFacts.Fact fact) {
    if (!symbol.hasDescriptor()) {
      return AttestationReverseChain.DescriptorStatus.UNCONFIRMED;
    }
    return symbol.descriptor().equals(
        AttestationReverseChainFacts.signatureEvidence(fact))
        ? AttestationReverseChain.DescriptorStatus.CONFIRMED
        : AttestationReverseChain.DescriptorStatus.UNCONFIRMED;
  }

  /** Mid-edge status: confirmed only when the node descriptor matched. */
  static AttestationReverseChain.DescriptorStatus hopStatus(
      String nodeDescriptor,
      SemanticCallFacts.Fact fact) {
    return nodeDescriptor != null
        && nodeDescriptor.equals(
            AttestationReverseChainFacts.evidenceAttribute(fact, "calleeSignature"))
        ? AttestationReverseChain.DescriptorStatus.CONFIRMED
        : AttestationReverseChain.DescriptorStatus.UNCONFIRMED;
  }

  /**
   * The descriptors in play at a terminal node: the attestation's when
   * present AND the arrived descriptor — confirmation requires the root
   * evidence to match every one of them (PLAN-83 round 7 finding 1).
   */
  private List<String> inPlayDescriptors(String terminalDescriptor) {
    List<String> result = new ArrayList<>();
    if (symbol.descriptor() != null) {
      result.add(symbol.descriptor());
    }
    if (terminalDescriptor != null && !result.contains(terminalDescriptor)) {
      result.add(terminalDescriptor);
    }
    return result;
  }

  /** Builds a root record with its descriptor-qualification status. */
  private static AttestationReverseChain.Root root(
      SemanticCallFacts.Fact root,
      List<String> inPlayDescriptors) {
    return new AttestationReverseChain.Root(
        root.id(),
        root.caller(),
        root.certainty(),
        root.relationshipType(),
        rootDescriptorStatus(root, inPlayDescriptors));
  }

  /**
   * Root status: confirmed with no descriptor in play, or when the root's
   * signature evidence matches EVERY in-play descriptor (the attestation's
   * and the arrived terminal-node descriptor).
   */
  private static AttestationReverseChain.DescriptorStatus rootDescriptorStatus(
      SemanticCallFacts.Fact root,
      List<String> inPlayDescriptors) {
    if (inPlayDescriptors.isEmpty()) {
      return AttestationReverseChain.DescriptorStatus.CONFIRMED;
    }
    String evidence = AttestationReverseChainFacts.evidenceAttribute(
        root, "targetDescriptor");
    return evidence != null && inPlayDescriptors.stream().allMatch(evidence::equals)
        ? AttestationReverseChain.DescriptorStatus.CONFIRMED
        : AttestationReverseChain.DescriptorStatus.UNCONFIRMED;
  }
}
