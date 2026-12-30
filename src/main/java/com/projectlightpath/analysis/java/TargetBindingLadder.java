package com.projectlightpath.analysis.java;

import com.projectlightpath.analysis.java.TargetScopeCollector.TargetScopeFacts;
import com.projectlightpath.analysis.java.TargetScopeCollector.TargetScopeFacts.TargetUse;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The {@code @Target} binding ladder's unit-facts rungs (#462): the
 * type-position lane and the expression-position lane's consults over
 * the DECLARING unit's own facts — the PMD-forced Form A split's
 * unit-side half (the scan-side consults live in
 * {@link TargetBindingSources}). Behavior-identical to the pre-split
 * TargetBindingResolver (GREEN_01a's single-class form).
 */
final class TargetBindingLadder {

  /** The type-position lane: strongest claimant first (§3.2). */
  static TargetBindingResolver.Binding typeLane(
      SourceMetadataScanner scanner, PermitsAstIndex.UnitFacts unit,
      TargetUse use, String spelling, String realFqn) {
    if (spelling.contains(".")) {
      return new TargetBindingResolver.Binding(
          TargetBindingResolver.Outcome.RESOLVED, spelling,
          spelling.equals(realFqn),
          "qualified spelling decides its own binding (the bypass)");
    }
    List<String> chain =
        TargetBindingSources.enclosingChain(use.declaringInterface());
    TargetBindingResolver.Binding claim = typeParameterClaim(
        unit.scope(), chain, spelling);
    if (claim == null) {
      claim = scopeChainClaim(unit, chain, spelling);
    }
    if (claim == null) {
      claim = TargetBindingSources.inheritedMemberTypeClaim(
          scanner, unit, chain, spelling);
    }
    if (claim == null) {
      claim = importClaimants(unit, spelling, realFqn,
          "the single-type/single-static import supplies ");
    }
    if (claim == null) {
      claim = TargetBindingSources.samePackageClaim(scanner, unit,
          spelling);
    }
    return claim != null ? claim
        : TargetBindingSources.onDemandClaim(scanner, unit, spelling,
            realFqn);
  }

  /**
   * The expression-position lane: fields (own, then single-level
   * inherited) beat imports by construction; null when no rung claims
   * (the caller decides the fallback).
   */
  static TargetBindingResolver.Binding expressionLane(
      SourceMetadataScanner scanner, PermitsAstIndex.UnitFacts unit,
      TargetUse use, String spelling, String realFqn) {
    List<String> chain =
        TargetBindingSources.enclosingChain(use.declaringInterface());
    TargetBindingResolver.Binding claim = fieldClaim(unit, chain,
        spelling);
    if (claim == null) {
      claim = TargetBindingSources.inheritedFieldClaim(scanner, unit,
          chain, spelling);
    }
    if (claim == null) {
      claim = singleStaticClaim(unit, spelling, realFqn);
    }
    if (claim == null) {
      claim = TargetBindingSources.staticOnDemandClaim(scanner, unit,
          spelling, realFqn);
    }
    return claim;
  }

  /** The type-parameter rung — the strongest type-position claimant. */
  private static TargetBindingResolver.Binding typeParameterClaim(
      TargetScopeFacts scope, List<String> chain, String spelling) {
    for (String owner : chain) {
      TargetScopeFacts.TypeParamsAndFields facts =
          TargetBindingSources.typeFactsOf(scope, owner);
      if (facts != null && facts.typeParameters().contains(spelling)) {
        return new TargetBindingResolver.Binding(
            TargetBindingResolver.Outcome.RESOLVED,
            "type-parameter " + spelling + " of " + owner, false,
            "the type parameter of " + owner
                + " shadows the name (JLS 6.4.1)");
      }
    }
    return null;
  }

  /**
   * The enclosing-scope-chain rung: own member types outward (the
   * declared-over-inherited order), then the CU top-level types. The
   * declaring {@code @interface} ITSELF is never an owner here — JLS
   * 6.3: a member's scope is the type's BODY, and the {@code @Target}
   * use sits in the HEADER (t33/e17/m21: the own members never claim).
   */
  private static TargetBindingResolver.Binding scopeChainClaim(
      PermitsAstIndex.UnitFacts unit, List<String> chain,
      String spelling) {
    for (String owner : chain.subList(1, chain.size())) {
      String member = owner + "." + spelling;
      if (TargetBindingSources.declaresType(unit.types(), member)) {
        return new TargetBindingResolver.Binding(
            TargetBindingResolver.Outcome.RESOLVED, member, false,
            "the same-CU member type " + member
                + " claims (the scope chain)");
      }
    }
    String cuTopLevel = unit.scope().packageName().isEmpty()
        ? spelling : unit.scope().packageName() + "." + spelling;
    if (TargetBindingSources.declaresType(unit.types(), cuTopLevel)) {
      return new TargetBindingResolver.Binding(
          TargetBindingResolver.Outcome.RESOLVED, cuTopLevel, false,
          "the same-CU top-level type " + cuTopLevel + " claims");
    }
    return null;
  }

  /** The field rung — the strongest expression-position claimant.
   * The declaring {@code @interface} itself is never a field owner
   * (JLS 6.3 body-vs-header — m21's own constant never claims). */
  private static TargetBindingResolver.Binding fieldClaim(
      PermitsAstIndex.UnitFacts unit, List<String> chain,
      String spelling) {
    for (String owner : chain.subList(1, chain.size())) {
      TargetScopeFacts.TypeParamsAndFields facts =
          TargetBindingSources.typeFactsOf(unit.scope(), owner);
      if (facts != null && facts.fieldNames().contains(spelling)) {
        return new TargetBindingResolver.Binding(
            TargetBindingResolver.Outcome.RESOLVED,
            "field " + owner + "." + spelling, false,
            "the in-scope field " + owner + "." + spelling
                + " captures the expression position");
      }
    }
    return null;
  }

  /**
   * The single-static import rung: identical claimants collapse
   * (JLS 7.5.3), distinct claimants are AMBIGUOUS (m06), and an alias
   * resolves not-real (m02).
   */
  private static TargetBindingResolver.Binding singleStaticClaim(
      PermitsAstIndex.UnitFacts unit, String spelling, String realFqn) {
    Set<String> claimants = new LinkedHashSet<>();
    for (PermitsAstIndex.ImportFact fact : unit.imports()) {
      if (fact.staticImport() && !fact.onDemand()
          && !fact.errorSentinel()
          && TargetBindingSources.trailingSegment(fact.qualifiedName())
              .equals(spelling)) {
        claimants.add(fact.qualifiedName());
      }
    }
    if (claimants.size() == 1) {
      String identity = claimants.iterator().next();
      return new TargetBindingResolver.Binding(
          TargetBindingResolver.Outcome.RESOLVED, identity,
          identity.equals(realFqn),
          "the single-static import supplies " + identity);
    }
    if (claimants.size() > 1) {
      return new TargetBindingResolver.Binding(
          TargetBindingResolver.Outcome.AMBIGUOUS, null, false,
          "distinct single-static claimants: " + claimants);
    }
    return null;
  }

  /**
   * The single-type/single-static import rung of the type lane: the
   * 7.5.1/7.5.3 collapse (t27/e13's crossed arms), identical collapse,
   * distinct AMBIGUOUS (t15).
   */
  private static TargetBindingResolver.Binding importClaimants(
      PermitsAstIndex.UnitFacts unit, String spelling, String realFqn,
      String evidencePrefix) {
    Set<String> claimants = new LinkedHashSet<>();
    for (PermitsAstIndex.ImportFact fact : unit.imports()) {
      if (fact.onDemand() || fact.errorSentinel()) {
        continue;
      }
      if (TargetBindingSources.trailingSegment(fact.qualifiedName())
          .equals(spelling)) {
        claimants.add(fact.qualifiedName());
      }
    }
    if (claimants.size() == 1) {
      String identity = claimants.iterator().next();
      return new TargetBindingResolver.Binding(
          TargetBindingResolver.Outcome.RESOLVED, identity,
          identity.equals(realFqn), evidencePrefix + identity);
    }
    if (claimants.size() > 1) {
      return new TargetBindingResolver.Binding(
          TargetBindingResolver.Outcome.AMBIGUOUS, null, false,
          "distinct import claimants: " + claimants);
    }
    return null;
  }

  private TargetBindingLadder() {}
}
