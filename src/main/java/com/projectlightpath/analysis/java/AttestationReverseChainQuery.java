package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * The adapter-owned attestation join (issue #83, signed public-symbol attestation RFE): resolves one
 * attested public symbol (class + method + optional JVM descriptor)
 * against the emitted {@link SemanticCallFacts} and answers the reverse
 * chain to an entrypoint root with per-edge certainty. Pure query over
 * the public fact surface — no re-scan, no certainty upgrades, abstains
 * on no-match and ambiguous match.
 *
 * <p>This class owns the START-EDGE RESOLUTION ladder (family
 * dispositions, descriptor confirmation, ambiguity). The walk itself
 * lives in {@link AttestationReverseChainWalk}.
 */
public final class AttestationReverseChainQuery {

  /** Provider call edges plus the delegation grammar — walkable families. */
  static final Set<String> HOP_FAMILIES = Set.of(
      "invokes", "declared_invokes", "interface_dispatch", "service_loader",
      "callback", "delegated_implementation", "generated_implementation");

  /** Root families: entrypoints and Spring lifecycle callbacks. */
  static final Set<String> ROOT_FAMILIES = Set.of(
      "framework_entrypoint", "lifecycle_callback");

  /** Families the existing link grammar refuses to join by identity. */
  static final Set<String> EXCLUDED_FAMILIES = Set.of(
      "reflection", "proxy_dispatch", "dependency_injection");

  private AttestationReverseChainQuery() {}

  /** Joins one attested symbol against the fact sets. */
  public static AttestationReverseChain query(
      SemanticCallFacts facts,
      AttestationSymbol symbol) {
    Objects.requireNonNull(facts, "facts");
    Objects.requireNonNull(symbol, "symbol");
    List<SemanticCallFacts.Fact> all = new ArrayList<>(facts.providerFacts());
    all.addAll(facts.frameworkFacts());

    StartResolution start = resolveStart(all, symbol);
    if (start.mappingStatus() != AttestationReverseChain.MappingStatus.MATCHED) {
      return new AttestationReverseChain(
          symbol, start.mappingStatus(), start.detail(), List.of(), List.of());
    }

    AttestationReverseChainWalk walk =
        new AttestationReverseChainWalk(all, start.startEdges(), start.roots(), symbol);
    // Issue #102: the chain-level composition attaches additively after
    // the walk — the DI facts are queryable here but never walked.
    List<AttestationReverseChain.Chain> chains = walk.chains().stream()
        .map(chain -> new AttestationReverseChain.Chain(
            chain.edges(),
            chain.allEdgesDefinite(),
            chain.definite(),
            chain.root(),
            AttestationReverseChainComposition.composition(chain, all)))
        .toList();
    return new AttestationReverseChain(
        symbol,
        AttestationReverseChain.MappingStatus.MATCHED,
        start.detail(),
        chains,
        walk.unterminated());
  }

  // ------------------------------------------------------------------
  // Start-edge resolution
  // ------------------------------------------------------------------

  /** One resolved start: the admitted edges, roots, status, and detail. */
  private record StartResolution(
      List<SemanticCallFacts.Fact> startEdges,
      List<SemanticCallFacts.Fact> roots,
      AttestationReverseChain.MappingStatus mappingStatus,
      String detail) {}

  /** Partitions the attestation's name-matches into the join ladder. */
  private static StartResolution resolveStart(
      List<SemanticCallFacts.Fact> all,
      AttestationSymbol symbol) {
    List<SemanticCallFacts.Fact> nameMatches = all.stream()
        .filter(fact -> fact.callee().equals(symbol.displayName()))
        .toList();
    List<SemanticCallFacts.Fact> abstained = nameMatches.stream()
        .filter(fact -> fact.certainty() == SemanticCallFacts.Certainty.UNRESOLVED)
        .toList();
    List<SemanticCallFacts.Fact> active = nameMatches.stream()
        .filter(fact -> fact.certainty() != SemanticCallFacts.Certainty.UNRESOLVED)
        .toList();
    List<SemanticCallFacts.Fact> excluded = active.stream()
        .filter(fact -> EXCLUDED_FAMILIES.contains(fact.relationshipType()))
        .toList();
    List<SemanticCallFacts.Fact> admitted = active.stream()
        .filter(fact -> !EXCLUDED_FAMILIES.contains(fact.relationshipType()))
        .toList();
    List<SemanticCallFacts.Fact> roots = admitted.stream()
        .filter(fact -> ROOT_FAMILIES.contains(fact.relationshipType()))
        .toList();
    List<SemanticCallFacts.Fact> hopStarts = admitted.stream()
        .filter(fact -> HOP_FAMILIES.contains(fact.relationshipType()))
        .toList();

    Ladder ladder = resolveLadder(hopStarts, symbol);
    Set<String> identities = ladder.identities();
    // Root families are admitted (termination-only): their signature
    // evidence counts toward the descriptor-absent ambiguity gate too.
    for (SemanticCallFacts.Fact root : roots) {
      String evidence = AttestationReverseChainFacts.signatureEvidence(root);
      if (evidence != null) {
        identities.add(evidence);
      }
    }
    AttestationReverseChain.MappingStatus status = mappingStatus(
        symbol, ladder, roots);
    String detail = startDetail(symbol, status, ladder, abstained, excluded);
    return new StartResolution(ladder.startEdges(), roots, status, detail);
  }

  /** Applies the descriptor ladder to the hop-family name-matches. */
  private record Ladder(
      List<SemanticCallFacts.Fact> startEdges,
      Set<String> identities,
      Set<String> contradicted) {}

  private static Ladder resolveLadder(
      List<SemanticCallFacts.Fact> hopStarts,
      AttestationSymbol symbol) {
    List<SemanticCallFacts.Fact> startEdges = new ArrayList<>();
    Set<String> contradicted = new TreeSet<>();
    Set<String> identities = new TreeSet<>();
    for (SemanticCallFacts.Fact fact : hopStarts) {
      String signature = AttestationReverseChainFacts.signatureEvidence(fact);
      if (signature != null) {
        identities.add(signature);
      }
      if (!symbol.hasDescriptor() || signature == null) {
        startEdges.add(fact);
      } else if (signature.equals(symbol.descriptor())) {
        startEdges.add(fact);
      } else {
        contradicted.add(signature);
      }
    }
    return new Ladder(startEdges, identities, contradicted);
  }

  /** matched / no_match / ambiguous, with ambiguity dominating matched. */
  private static AttestationReverseChain.MappingStatus mappingStatus(
      AttestationSymbol symbol,
      Ladder ladder,
      List<SemanticCallFacts.Fact> roots) {
    if (!symbol.hasDescriptor() && ladder.identities().size() >= 2) {
      return AttestationReverseChain.MappingStatus.AMBIGUOUS;
    }
    return ladder.startEdges().isEmpty() && roots.isEmpty()
        ? AttestationReverseChain.MappingStatus.NO_MATCH
        : AttestationReverseChain.MappingStatus.MATCHED;
  }

  /** Builds the deterministic visibility detail for the join ladder. */
  private static String startDetail(
      AttestationSymbol symbol,
      AttestationReverseChain.MappingStatus status,
      Ladder ladder,
      List<SemanticCallFacts.Fact> abstained,
      List<SemanticCallFacts.Fact> excluded) {
    List<String> parts = new ArrayList<>();
    if (status == AttestationReverseChain.MappingStatus.AMBIGUOUS) {
      parts.add("ambiguous identities for " + symbol.displayName()
          + ": " + String.join(", ", ladder.identities()));
    }
    if (status == AttestationReverseChain.MappingStatus.NO_MATCH
        && ladder.contradicted().isEmpty()
        && abstained.isEmpty()
        && excluded.isEmpty()) {
      parts.add("no non-abstained admitted fact names " + symbol.displayName());
    }
    if (!ladder.contradicted().isEmpty()) {
      parts.add("descriptor-contradicted: " + String.join(", ", ladder.contradicted()));
    }
    if (!abstained.isEmpty()) {
      parts.add("abstained: " + AttestationReverseChainFacts.ids(abstained));
    }
    if (!excluded.isEmpty()) {
      parts.add("excluded by policy: " + AttestationReverseChainFacts.ids(excluded));
    }
    return String.join("; ", parts);
  }
}
