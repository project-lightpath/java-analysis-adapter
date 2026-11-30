package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * The chain-level certainty composition (issue #102): pins a chain's
 * possible {@code declared_invokes} hops when the unique DI wiring and
 * the FLPATH-5075 guaranteed-delegation ladder jointly prove the
 * dispatch. Pure query over the public fact surface — no re-scan, no
 * edge-certainty upgrade, no diagnostics. Per PLAN-102 D2:
 *
 * <ul>
 *   <li>guaranteed delegation — every {@code delegated_implementation}
 *       fact for the hop's callee is DEFINITE and they agree on their
 *       target (delegation facts carry no signature evidence, so
 *       per-overload discrimination is impossible; agreement is the
 *       conservative substitute);</li>
 *   <li>unique wiring — the {@code spring:injection:} facts for the
 *       hop caller's owner and the callee's interface type are
 *       non-abstained, each with a single candidate whose type IS the
 *       interface (an app implementation or a blank producer type does
 *       not pin);</li>
 *   <li>no visible alternative dispatch target — no application-origin
 *       {@code interface_dispatch} fact from the same caller to a
 *       different owner with the same method name (a dependency cannot
 *       implement an app-declared interface, and {@code invokes} edges
 *       come from different bytecode sites).</li>
 * </ul>
 *
 * <p>The grade is keyed on the wiring facts' own certainty
 * (PLAN-102 D3): all DEFINITE (the injection ladder's exact binding,
 * candidate, or active-set selection) is {@code proven_by_composition};
 * unique-but-possible wiring is {@code unique_candidate_wiring} — real
 * and surfaced, but never presented as definite. The composition claim
 * is scoped to the pinned hops' edges only, never the root's
 * certainty, and every per-hop fact id stays visible (the #83
 * passthrough contract).
 */
final class AttestationReverseChainComposition {

  private static final String INJECTION_PREFIX = "spring:injection:";

  private AttestationReverseChainComposition() {}

  /**
   * Computes the composition grade for one chain, or null when the
   * chain is already all-definite or any non-definite hop is not
   * pinned.
   */
  static AttestationReverseChain.Composition composition(
      AttestationReverseChain.Chain chain,
      List<SemanticCallFacts.Fact> allFacts) {
    List<AttestationReverseChain.Composition.PinnedHop> hops = new ArrayList<>();
    boolean anyPossibleWiring = false;
    Set<String> surfaceCandidateTypes = surfaceCandidateTypes(allFacts);
    for (AttestationReverseChain.Edge edge : chain.edges()) {
      if (edge.certainty() == SemanticCallFacts.Certainty.DEFINITE) {
        continue;
      }
      if (edge.certainty() == SemanticCallFacts.Certainty.UNRESOLVED
          || !"declared_invokes".equals(edge.relationshipType())) {
        return null;
      }
      PinnedHop pinned = pin(edge, allFacts, surfaceCandidateTypes);
      if (pinned == null) {
        return null;
      }
      hops.add(new AttestationReverseChain.Composition.PinnedHop(
          edge.factId(),
          List.copyOf(pinned.wiringFactIds()),
          List.copyOf(pinned.delegationFactIds())));
      anyPossibleWiring |= pinned.possibleWiring();
    }
    if (hops.isEmpty()) {
      return null;
    }
    return new AttestationReverseChain.Composition(
        anyPossibleWiring
            ? AttestationReverseChain.Composition.Grade.UNIQUE_CANDIDATE_WIRING
            : AttestationReverseChain.Composition.Grade.PROVEN_BY_COMPOSITION,
        List.copyOf(hops));
  }

  /** One pinned hop's evidence and whether any wiring fact was possible-grade. */
  private record PinnedHop(
      Set<String> wiringFactIds,
      Set<String> delegationFactIds,
      boolean possibleWiring) {}

  /** Applies the three preconditions to one declared_invokes hop. */
  private static PinnedHop pin(
      AttestationReverseChain.Edge edge,
      List<SemanticCallFacts.Fact> allFacts,
      Set<String> surfaceCandidateTypes) {
    String owner = owner(edge.caller());
    String type = owner(edge.callee());
    String method = method(edge.callee());
    if (owner == null || type == null || method == null) {
      return null;
    }
    Map<String, String> delegations = delegations(edge, allFacts);
    if (delegations == null || delegations.isEmpty()
        || new TreeSet<>(delegations.values()).size() > 1) {
      return null;
    }
    WiringEvidence wiring = wiring(edge, owner, type, allFacts, surfaceCandidateTypes);
    if (wiring == null) {
      return null;
    }
    if (alternativeDispatchTarget(edge, method, allFacts)) {
      return null;
    }
    return new PinnedHop(
        wiring.wiringFactIds(), new TreeSet<>(delegations.keySet()), wiring.possibleWiring());
  }

  /**
   * The DEFINITE delegation facts for the hop's callee as fact id →
   * backing target — or null when any is non-definite. Target
   * disagreement is checked by the caller (delegation facts carry no
   * signature evidence, so agreement is the conservative substitute
   * for per-overload discrimination).
   */
  private static Map<String, String> delegations(
      AttestationReverseChain.Edge edge,
      List<SemanticCallFacts.Fact> allFacts) {
    Map<String, String> delegations = new TreeMap<>();
    for (SemanticCallFacts.Fact fact : allFacts) {
      if ("delegated_implementation".equals(fact.relationshipType())
          && fact.callee() != null
          && fact.caller() != null
          && fact.caller().equals(edge.callee())) {
        if (fact.certainty() != SemanticCallFacts.Certainty.DEFINITE) {
          return null;
        }
        delegations.put(fact.id(), fact.callee());
      }
    }
    return delegations;
  }

  /** The wiring facts that pin the hop, or null when the wiring is not unique. */
  private static WiringEvidence wiring(
      AttestationReverseChain.Edge edge,
      String owner,
      String type,
      List<SemanticCallFacts.Fact> allFacts,
      Set<String> surfaceCandidateTypes) {
    Set<String> wiringFactIds = new TreeSet<>();
    boolean possibleWiring = false;
    for (SemanticCallFacts.Fact fact : allFacts) {
      if (!"dependency_injection".equals(fact.relationshipType())
          || fact.caller() == null
          || !fact.caller().startsWith(INJECTION_PREFIX)) {
        continue;
      }
      String injectionOwner = injectionOwner(fact.caller());
      String parameter = AttestationReverseChainFacts.evidenceAttribute(fact, "parameter");
      if (injectionOwner == null
          || !normalize(injectionOwner).equals(normalize(owner))
          || parameter == null
          || !parameterMatches(parameter, type, surfaceCandidateTypes)) {
        continue;
      }
      // A joining fact must itself be sound: abstained or non-unique
      // wiring for the same owner+type contradicts the pin.
      if (fact.certainty() == SemanticCallFacts.Certainty.UNRESOLVED) {
        return null;
      }
      String candidateCount =
          AttestationReverseChainFacts.evidenceAttribute(fact, "candidateCount");
      String candidateType =
          AttestationReverseChainFacts.evidenceAttribute(fact, "candidateType");
      if (!"1".equals(candidateCount)
          || candidateType == null
          || !normalize(candidateType).equals(normalize(type))) {
        return null;
      }
      wiringFactIds.add(fact.id());
      possibleWiring |= fact.certainty() == SemanticCallFacts.Certainty.POSSIBLE;
    }
    if (wiringFactIds.isEmpty()) {
      return null;
    }
    return new WiringEvidence(wiringFactIds, possibleWiring);
  }

  /** One pinned hop's wiring evidence and whether any fact was possible-grade. */
  private record WiringEvidence(
      Set<String> wiringFactIds,
      boolean possibleWiring) {}

  /** The owner (type) part of an {@code owner#member} identity, or null. */
  private static String owner(String identity) {
    int hash = identity.indexOf('#');
    return hash < 0 ? null : identity.substring(0, hash);
  }

  /** The method part of an {@code owner#member} identity, or null. */
  private static String method(String identity) {
    int hash = identity.indexOf('#');
    return hash < 0 || hash == identity.length() - 1
        ? null
        : identity.substring(hash + 1);
  }

  /** The injection owner of a {@code spring:injection:owner#member(param)} caller. */
  private static String injectionOwner(String caller) {
    String rest = caller.substring(INJECTION_PREFIX.length());
    int hash = rest.indexOf('#');
    return hash < 0 ? null : rest.substring(0, hash);
  }

  /** Normalizes Soot {@code $} spellings to source {@code .} spellings. */
  private static String normalize(String typeName) {
    return typeName.replace('$', '.');
  }

  /**
   * Whether the DI parameter text names the hop's interface type: FQCN
   * equality, or — only for UNQUALIFIED parameter text — simple-name
   * equality when exactly one distinct candidate type in the surface
   * has that simple name (qualified text naming a different FQCN never
   * matches). Generic arguments are erased first; arrays and annotated
   * shapes do not match.
   */
  private static boolean parameterMatches(
      String parameter,
      String type,
      Set<String> surfaceCandidateTypes) {
    int generic = parameter.indexOf('<');
    String erased = generic < 0 ? parameter : parameter.substring(0, generic);
    if (erased.equals(type) || normalize(erased).equals(normalize(type))) {
      return true;
    }
    // The simple-name fallback applies ONLY to unqualified parameter
    // text: qualified text naming a different FQCN never matches, even
    // when the simple name is unique in the surface (CodeRabbit PR #105
    // round 1 — Spring may inject a subtype, so a foreign qualified
    // parameter with this hop's interface as candidate must not join).
    String normalizedErased = normalize(erased);
    if (normalizedErased.indexOf('.') >= 0) {
      return false;
    }
    String simple = simpleName(normalize(type));
    if (!normalizedErased.equals(simple)) {
      return false;
    }
    int withSimpleName = 0;
    for (String candidateType : surfaceCandidateTypes) {
      if (simpleName(candidateType).equals(simple)) {
        withSimpleName++;
      }
    }
    return withSimpleName == 1;
  }

  /** The distinct normalized candidate types named anywhere in the fact surface. */
  private static Set<String> surfaceCandidateTypes(
      List<SemanticCallFacts.Fact> allFacts) {
    Set<String> candidateTypes = new TreeSet<>();
    for (SemanticCallFacts.Fact fact : allFacts) {
      String candidateType =
          AttestationReverseChainFacts.evidenceAttribute(fact, "candidateType");
      if (candidateType != null && !candidateType.isBlank()) {
        candidateTypes.add(normalize(candidateType));
      }
    }
    return candidateTypes;
  }

  /** The last segment of a normalized dotted type name. */
  private static String simpleName(String normalizedType) {
    int dot = normalizedType.lastIndexOf('.');
    return dot < 0 ? normalizedType : normalizedType.substring(dot + 1);
  }

  /**
   * Whether an application-origin interface_dispatch fact from the same
   * caller names a different owner with the same method (and the same
   * signature when both carry one) — a visible alternative dispatch
   * target for the receiver. Dependency-origin alternatives carry
   * {@code targetOrigin=dependency} and are excluded: a dependency
   * cannot implement an app-declared interface.
   */
  private static boolean alternativeDispatchTarget(
      AttestationReverseChain.Edge edge,
      String method,
      List<SemanticCallFacts.Fact> allFacts) {
    String type = normalize(owner(edge.callee()));
    for (SemanticCallFacts.Fact fact : allFacts) {
      if (!"interface_dispatch".equals(fact.relationshipType())
          || fact.caller() == null
          || !fact.caller().equals(edge.caller())
          || fact.callee() == null) {
        continue;
      }
      if ("dependency".equals(
          AttestationReverseChainFacts.evidenceAttribute(fact, "targetOrigin"))) {
        continue;
      }
      String calleeOwner = owner(fact.callee());
      String calleeMethod = method(fact.callee());
      if (calleeOwner == null
          || calleeMethod == null
          || !calleeMethod.equals(method)
          || normalize(calleeOwner).equals(type)) {
        continue;
      }
      String signature =
          AttestationReverseChainFacts.evidenceAttribute(fact, "calleeSignature");
      if (signature != null
          && edge.calleeSignature() != null
          && !signature.equals(edge.calleeSignature())) {
        continue;
      }
      return true;
    }
    return false;
  }
}
