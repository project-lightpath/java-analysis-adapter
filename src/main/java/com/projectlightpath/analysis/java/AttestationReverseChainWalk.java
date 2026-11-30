package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.Comparator;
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
 * (signature-carrying groups descriptor-filtered at known nodes,
 * signature-less edges followed unqualified with
 * {@code descriptorStatus: unconfirmed}, and the uniqueness gate for
 * descriptor-unknown nodes).
 */
final class AttestationReverseChainWalk {

  private final Map<String, List<SemanticCallFacts.Fact>> hopByCallee;
  private final Map<String, List<SemanticCallFacts.Fact>> rootByCallee;
  private final Map<String, List<SemanticCallFacts.Fact>> abstainedRootByCallee;
  private final AttestationSymbol symbol;
  private final AttestationReverseChainAssembly assembly;
  private final List<AttestationReverseChain.Chain> chains = new ArrayList<>();
  private final List<AttestationReverseChain.Unterminated> unterminated = new ArrayList<>();

  AttestationReverseChainWalk(
      List<SemanticCallFacts.Fact> all,
      List<SemanticCallFacts.Fact> startEdges,
      List<SemanticCallFacts.Fact> roots,
      AttestationSymbol symbol) {
    this.hopByCallee =
        AttestationReverseChainFacts.indexByCallee(
            all, AttestationReverseChainQuery.HOP_FAMILIES, false);
    this.rootByCallee =
        AttestationReverseChainFacts.indexByCallee(
            all, AttestationReverseChainQuery.ROOT_FAMILIES, false);
    this.abstainedRootByCallee =
        AttestationReverseChainFacts.indexByCallee(
            all, AttestationReverseChainQuery.ROOT_FAMILIES, true);
    this.symbol = symbol;
    this.assembly = new AttestationReverseChainAssembly(symbol);
    for (SemanticCallFacts.Fact root : AttestationReverseChainFacts.sortedById(roots)) {
      chains.add(assembly.zeroHopChain(root));
    }
    for (SemanticCallFacts.Fact edge : AttestationReverseChainFacts.sortedById(startEdges)) {
      walk(edge);
    }
  }

  List<AttestationReverseChain.Chain> chains() {
    return chains.stream()
        .sorted(Comparator.comparing(
            (AttestationReverseChain.Chain chain) -> chain.root().factId())
            .thenComparing(chain -> chain.edges().stream()
                .map(AttestationReverseChain.Edge::factId)
                // #103: the separator keeps id boundaries unambiguous —
                // bare concatenation compares across them (the "s1e1" vs
                // "s10e1" misread) and can alias (["a","bc"] vs ["ab","c"]).
                // NUL cannot appear in a factId; if it ever did, the order
                // would degrade to the old concatenation behavior, never
                // to non-determinism.
                .collect(Collectors.joining("\u0000"))))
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
    visit(new Node(start.caller(),
            AttestationReverseChainFacts.evidenceAttribute(start, "callerSignature")),
        new ArrayList<>(List.of(
            AttestationReverseChainAssembly.edge(start, assembly.startStatus(start)))),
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
    List<SemanticCallFacts.Fact> rootsHere = AttestationReverseChainFacts.sortedById(
        rootByCallee.getOrDefault(node.name(), List.of()));
    for (SemanticCallFacts.Fact root : rootsHere) {
      chains.add(assembly.chain(path, root, node.descriptor()));
    }
    // An abstained root at this node is recorded independently of
    // followability (CodeRabbit round 1): the UNRESOLVED root is the
    // branch's terminal outcome when nothing else terminates it, and is
    // never silently dropped when sibling branches continue.
    boolean abstainedRootRecorded = false;
    List<SemanticCallFacts.Fact> abstainedRoots =
        AttestationReverseChainFacts.sortedById(
            abstainedRootByCallee.getOrDefault(node.name(), List.of()));
    if (!abstainedRoots.isEmpty()) {
      unterminated.add(new AttestationReverseChain.Unterminated(
          path, "abstained_root", abstainedRootDetail(node)));
      abstainedRootRecorded = true;
    }
    List<SemanticCallFacts.Fact> inEdges = AttestationReverseChainFacts.sortedById(
        hopByCallee.getOrDefault(node.name(), List.of()));
    List<SemanticCallFacts.Fact> follow = follow(node, inEdges);
    if (follow == null) {
      unterminated.add(new AttestationReverseChain.Unterminated(
          path, "ambiguous_hop", followDetail(node)));
      return;
    }
    if (follow.isEmpty()) {
      if (rootsHere.isEmpty() && !abstainedRootRecorded) {
        unterminated.add(new AttestationReverseChain.Unterminated(
            path, "no_entrypoint_reached", ""));
      }
      return;
    }
    for (SemanticCallFacts.Fact fact : follow) {
      List<AttestationReverseChain.Edge> next = new ArrayList<>(path);
      next.add(AttestationReverseChainAssembly.edge(
          fact, AttestationReverseChainAssembly.hopStatus(node.descriptor(), fact)));
      visit(new Node(fact.caller(),
              AttestationReverseChainFacts.evidenceAttribute(fact, "callerSignature")),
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
      // Hops bucket by calleeSignature only: a targetDescriptor-only
      // in-edge is signature-less at hops (PLAN-83 round 3 finding 4).
      String signature =
          AttestationReverseChainFacts.evidenceAttribute(fact, "calleeSignature");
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
  // Visibility details
  // ------------------------------------------------------------------

  /** Lists the distinct signatures and signature-less candidates at an ambiguous hop. */
  private String followDetail(Node node) {
    Set<String> signatures = new TreeSet<>();
    List<String> signatureLess = new ArrayList<>();
    for (SemanticCallFacts.Fact fact
        : hopByCallee.getOrDefault(node.name(), List.of())) {
      // Hops list calleeSignature only (a targetDescriptor-only in-edge
      // is signature-less at hops and never causes the abstention).
      String signature =
          AttestationReverseChainFacts.evidenceAttribute(fact, "calleeSignature");
      if (signature == null) {
        signatureLess.add(fact.id());
      } else {
        signatures.add(signature);
      }
    }
    String result = "signatures: " + String.join(", ", signatures);
    if (!signatureLess.isEmpty()) {
      // The signature-less candidates at the ambiguous node are listed by
      // fact id so no input-fact inspection is required (CodeRabbit note).
      result += "; signature-less candidates: "
          + signatureLess.stream().sorted().collect(Collectors.joining(", "));
    }
    return result;
  }

  /** Notes abstained roots at a dead-end node (the W10 visibility). */
  private String abstainedRootDetail(Node node) {
    List<SemanticCallFacts.Fact> abstained =
        abstainedRootByCallee.getOrDefault(node.name(), List.of());
    return abstained.isEmpty()
        ? ""
        : "abstained root: " + AttestationReverseChainFacts.ids(abstained);
  }
}
