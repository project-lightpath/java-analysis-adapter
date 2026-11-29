package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Fact indexing and evidence access for the attestation join walk
 * (issue #83): shared, behavior-neutral helpers over the emitted fact
 * surface.
 */
final class AttestationReverseChainFacts {

  private AttestationReverseChainFacts() {}

  /** Indexes facts of the given families by callee, abstained split. */
  static Map<String, List<SemanticCallFacts.Fact>> indexByCallee(
      List<SemanticCallFacts.Fact> all,
      Set<String> families,
      boolean abstained) {
    Map<String, List<SemanticCallFacts.Fact>> result = new LinkedHashMap<>();
    for (SemanticCallFacts.Fact fact : all) {
      boolean matches = abstained
          ? fact.certainty() == SemanticCallFacts.Certainty.UNRESOLVED
          : fact.certainty() != SemanticCallFacts.Certainty.UNRESOLVED;
      if (matches && families.contains(fact.relationshipType())) {
        result.computeIfAbsent(fact.callee(), ignored -> new ArrayList<>()).add(fact);
      }
    }
    return result;
  }

  /** The callee signature evidence (calleeSignature, else targetDescriptor). */
  static String signatureEvidence(SemanticCallFacts.Fact fact) {
    String calleeSignature = evidenceAttribute(fact, "calleeSignature");
    return calleeSignature != null
        ? calleeSignature
        : evidenceAttribute(fact, "targetDescriptor");
  }

  /** Finds a nonblank attribute in the fact's evidence. */
  static String evidenceAttribute(
      SemanticCallFacts.Fact fact,
      String attribute) {
    for (SemanticCallFacts.Evidence evidence : fact.evidence()) {
      String value = evidence.attributes().get(attribute);
      if (value != null && !value.isBlank()) {
        return value;
      }
    }
    return null;
  }

  /** Sorts facts by id for deterministic traversal. */
  static List<SemanticCallFacts.Fact> sortedById(
      List<SemanticCallFacts.Fact> facts) {
    return facts.stream()
        .sorted(java.util.Comparator.comparing(SemanticCallFacts.Fact::id))
        .toList();
  }

  /** Renders fact ids for visibility details. */
  static String ids(List<SemanticCallFacts.Fact> facts) {
    return facts.stream()
        .map(fact -> fact.id() + " (" + fact.relationshipType() + ")")
        .sorted()
        .collect(Collectors.joining(", "));
  }
}
