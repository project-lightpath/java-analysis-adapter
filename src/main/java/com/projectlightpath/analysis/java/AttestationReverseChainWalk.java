package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * The reverse-reachability walk of the attestation join (issue #83):
 * follows admitted in-edges from each start edge, terminates branches at
 * entrypoint and lifecycle roots, and reports rootless branches with
 * their reason. Implements the three-bucket hop rule from PLAN-83
 * (signature-carrying groups, signature-less unqualified branches, and
 * the uniqueness gate for descriptor-unknown nodes).
 */
final class AttestationReverseChainWalk {

  private final Map<String, List<SemanticCallFacts.Fact>> hopByCallee;
  private final Map<String, List<SemanticCallFacts.Fact>> rootByCallee;
  private final Map<String, List<SemanticCallFacts.Fact>> abstainedRootByCallee;
  private final AttestationSymbol symbol;
  private final List<AttestationReverseChain.Chain> chains = new ArrayList<>();
  private final List<AttestationReverseChain.Unterminated> unterminated = new ArrayList<>();

  AttestationReverseChainWalk(
      List<SemanticCallFacts.Fact> all,
      List<SemanticCallFacts.Fact> startEdges,
      List<SemanticCallFacts.Fact> roots,
      AttestationSymbol symbol) {
    this.hopByCallee = indexByCallee(all, AttestationReverseChainQuery.HOP_FAMILIES, false);
    this.rootByCallee = indexByCallee(all, AttestationReverseChainQuery.ROOT_FAMILIES, false);
    this.abstainedRootByCallee =
        indexByCallee(all, AttestationReverseChainQuery.ROOT_FAMILIES, true);
    this.symbol = symbol;
    for (SemanticCallFacts.Fact root : sortedById(roots)) {
      chains.add(zeroHopChain(root));
    }
    for (SemanticCallFacts.Fact edge : sortedById(startEdges)) {
      walk(edge);
    }
  }

  List<AttestationReverseChain.Chain> chains() {
    return chains.stream()
        .sorted(Comparator.comparing(
            (AttestationReverseChain.Chain chain) -> chain.root().factId())
            .thenComparing(chain -> chain.edges().stream()
                .map(AttestationReverseChain.Edge::factId)
                .reduce("", String::concat)))
        .toList();
  }

  List<AttestationReverseChain.Unterminated> unterminated() {
    return unterminated.stream()
        .sorted(Comparator.comparing(
            (AttestationReverseChain.Unterminated branch) -> branch.edges().isEmpty()
                ? "" : branch.edges().get(0).factId())
            .thenComparing(AttestationReverseChain.Unterminated::reason))
        .toList();
  }

  // ------------------------------------------------------------------
  // Walk
  // ------------------------------------------------------------------

  /** One walk node: a caller identity plus its descriptor when known. */
  private record Node(String name, String descriptor) {}

  /** Walks one start edge to every reachable outcome. */
  private void walk(SemanticCallFacts.Fact start) {
    Set<String> visited = new LinkedHashSet<>();
    visited.add(symbol.displayName() + "\u0000" + symbol.descriptor());
    visit(new Node(start.caller(), evidenceAttribute(start, "callerSignature")),
        new ArrayList<>(List.of(edge(start, startStatus(start)))),
        visited);
  }

  /** Visits one node: root chains first, then every admitted in-edge. */
  private void visit(
      Node node,
      List<AttestationReverseChain.Edge> path,
      Set<String> visited) {
    if (!visited.add(node.name() + "\u0000" + node.descriptor())) {
      unterminated.add(new AttestationReverseChain.Unterminated(path, "cycle", ""));
      return;
    }
    List<SemanticCallFacts.Fact> rootsHere =
        sortedById(rootByCallee.getOrDefault(node.name(), List.of()));
    for (SemanticCallFacts.Fact root : rootsHere) {
      chains.add(chain(path, root, node));
    }
    List<SemanticCallFacts.Fact> inEdges =
        sortedById(hopByCallee.getOrDefault(node.name(), List.of()));
    List<SemanticCallFacts.Fact> follow = follow(node, inEdges);
    if (follow == null) {
      unterminated.add(new AttestationReverseChain.Unterminated(
          path, "ambiguous_hop", followDetail(node)));
      return;
    }
    if (follow.isEmpty()) {
      if (rootsHere.isEmpty()) {
        unterminated.add(new AttestationReverseChain.Unterminated(
            path, "no_entrypoint_reached", abstainedRootDetail(node)));
      }
      return;
    }
    for (SemanticCallFacts.Fact fact : follow) {
      List<AttestationReverseChain.Edge> next = new ArrayList<>(path);
      next.add(edge(fact, hopStatus(node, fact)));
      visit(new Node(fact.caller(), evidenceAttribute(fact, "callerSignature")),
          next, new LinkedHashSet<>(visited));
    }
  }

  /** Applies the three-bucket hop rule; null means the hop abstains. */
  private List<SemanticCallFacts.Fact> follow(
      Node node,
      List<SemanticCallFacts.Fact> inEdges) {
    Map<String, List<SemanticCallFacts.Fact>> groups = new TreeMap<>();
    List<SemanticCallFacts.Fact> signatureLess = new ArrayList<>();
    for (SemanticCallFacts.Fact fact : inEdges) {
      String signature = signatureEvidence(fact);
      if (signature == null) {
        signatureLess.add(fact);
      } else {
        groups.computeIfAbsent(signature, ignored -> new ArrayList<>()).add(fact);
      }
    }
    if (node.descriptor() != null) {
      List<SemanticCallFacts.Fact> result =
          new ArrayList<>(groups.getOrDefault(node.descriptor(), List.of()));
      result.addAll(signatureLess);
      return result;
    }
    if (groups.size() > 1) {
      return null;
    }
    List<SemanticCallFacts.Fact> result = new ArrayList<>();
    groups.values().forEach(result::addAll);
    result.addAll(signatureLess);
    return result;
  }

  // ------------------------------------------------------------------
  // Result assembly
  // ------------------------------------------------------------------

  /** Builds a root-only chain for a zero-hop attestation. */
  private AttestationReverseChain.Chain zeroHopChain(SemanticCallFacts.Fact root) {
    return new AttestationReverseChain.Chain(
        List.of(),
        true,
        root.certainty() == SemanticCallFacts.Certainty.DEFINITE,
        root(root, symbol.descriptor()));
  }

  /** Builds a walked chain terminating at one root. */
  private AttestationReverseChain.Chain chain(
      List<AttestationReverseChain.Edge> path,
      SemanticCallFacts.Fact root,
      Node node) {
    boolean allDefinite = path.stream()
        .allMatch(edge -> edge.certainty() == SemanticCallFacts.Certainty.DEFINITE);
    return new AttestationReverseChain.Chain(
        List.copyOf(path),
        allDefinite,
        allDefinite && root.certainty() == SemanticCallFacts.Certainty.DEFINITE,
        root(root, inPlayDescriptor(node)));
  }

  /** The descriptor in play at a terminal node: attestation's, else arrived. */
  private String inPlayDescriptor(Node node) {
    return symbol.descriptor() != null ? symbol.descriptor() : node.descriptor();
  }

  /** Builds a root record with its descriptor-qualification status. */
  private static AttestationReverseChain.Root root(
      SemanticCallFacts.Fact root,
      String inPlayDescriptor) {
    return new AttestationReverseChain.Root(
        root.id(),
        root.caller(),
        root.certainty(),
        root.relationshipType(),
        rootDescriptorStatus(root, inPlayDescriptor));
  }

  /** Root status: confirmed only with no descriptor in play or a match. */
  private static AttestationReverseChain.DescriptorStatus rootDescriptorStatus(
      SemanticCallFacts.Fact root,
      String inPlayDescriptor) {
    if (inPlayDescriptor == null) {
      return AttestationReverseChain.DescriptorStatus.CONFIRMED;
    }
    String evidence = evidenceAttribute(root, "targetDescriptor");
    return evidence != null && evidence.equals(inPlayDescriptor)
        ? AttestationReverseChain.DescriptorStatus.CONFIRMED
        : AttestationReverseChain.DescriptorStatus.UNCONFIRMED;
  }

  /** Builds a walked edge record from one fact. */
  private static AttestationReverseChain.Edge edge(
      SemanticCallFacts.Fact fact,
      AttestationReverseChain.DescriptorStatus status) {
    return new AttestationReverseChain.Edge(
        fact.id(),
        fact.factSet().id(),
        fact.relationshipType(),
        fact.caller(),
        fact.callee(),
        fact.certainty(),
        signatureEvidence(fact),
        status);
  }

  /** Start-edge status: confirmed only when the attestation descriptor matched. */
  private AttestationReverseChain.DescriptorStatus startStatus(
      SemanticCallFacts.Fact fact) {
    if (!symbol.hasDescriptor()) {
      return AttestationReverseChain.DescriptorStatus.UNCONFIRMED;
    }
    return symbol.descriptor().equals(signatureEvidence(fact))
        ? AttestationReverseChain.DescriptorStatus.CONFIRMED
        : AttestationReverseChain.DescriptorStatus.UNCONFIRMED;
  }

  /** Mid-edge status: confirmed only when the node descriptor matched. */
  private static AttestationReverseChain.DescriptorStatus hopStatus(
      Node node,
      SemanticCallFacts.Fact fact) {
    return node.descriptor() != null
        && node.descriptor().equals(signatureEvidence(fact))
        ? AttestationReverseChain.DescriptorStatus.CONFIRMED
        : AttestationReverseChain.DescriptorStatus.UNCONFIRMED;
  }

  // ------------------------------------------------------------------
  // Visibility details
  // ------------------------------------------------------------------

  /** Lists the distinct signatures at an ambiguous hop. */
  private String followDetail(Node node) {
    Set<String> signatures = new TreeSet<>();
    for (SemanticCallFacts.Fact fact
        : hopByCallee.getOrDefault(node.name(), List.of())) {
      String signature = signatureEvidence(fact);
      if (signature != null) {
        signatures.add(signature);
      }
    }
    return "signatures: " + String.join(", ", signatures);
  }

  /** Notes abstained roots at a dead-end node (the W10 visibility). */
  private String abstainedRootDetail(Node node) {
    List<SemanticCallFacts.Fact> abstained =
        abstainedRootByCallee.getOrDefault(node.name(), List.of());
    return abstained.isEmpty()
        ? ""
        : "abstained root: " + ids(abstained);
  }

  // ------------------------------------------------------------------
  // Fact indexing and evidence
  // ------------------------------------------------------------------

  /** Indexes non-excluded facts of the given families by callee. */
  private static Map<String, List<SemanticCallFacts.Fact>> indexByCallee(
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
  private static List<SemanticCallFacts.Fact> sortedById(
      List<SemanticCallFacts.Fact> facts) {
    return facts.stream()
        .sorted(Comparator.comparing(SemanticCallFacts.Fact::id))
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
