package com.projectlightpath.analysis.java;

import com.projectlightpath.analysis.java.TargetScopeCollector.TargetScopeFacts;
import com.projectlightpath.analysis.java.TargetScopeCollector.TargetScopeFacts.TargetUse;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The {@code @Target} binding ladder's unit-facts rungs: the
 * type-position lane and the expression-position lane's consults over
 * the DECLARING unit's own facts — the scan-side consults live in
 * {@link TargetBindingSources} and, for the inherited rungs,
 * {@link TargetBindingInheritedRungs}.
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
    TargetBindingResolver.Binding claim = null;
    // The per-owner interleave: each enclosing scope completes (its
    // declared members, then its inherited members, then its type
    // parameter) before moving outward — javac binds the inner
    // owner's MEMBER TYPE over the outer owner's TYPE PARAMETER, and
    // within one scope a member type, declared (cr29) or inherited
    // (cr42), beats the type parameter — both compile and bind the
    // member (javap on the annotated type). A type-parameter win is
    // always a compile error: a type variable is never an annotation
    // type. chain[0] is the declaring @interface: its own members are
    // never in scope at the header (t33/e17/m21), and an @interface
    // cannot declare type parameters.
    for (String owner : chain.subList(1, chain.size())) {
      claim = scopeChainClaimForOwner(unit, owner, spelling);
      if (claim == null) {
        claim = TargetBindingInheritedRungs.claimForOwner(scanner, unit, owner,
            spelling, TargetBindingInheritedRungs.Rung.MEMBER_TYPE);
      }
      if (claim == null) {
        claim = typeParameterClaimForOwner(unit, owner, spelling);
      }
      if (claim != null) {
        return claim;
      }
    }
    String cuTopLevel = unit.scope().packageName().isEmpty()
        ? spelling : unit.scope().packageName() + "." + spelling;
    if (TargetBindingSources.declaresType(unit.types(),
        cuTopLevel)) {
      claim = new TargetBindingResolver.Binding(
          TargetBindingResolver.Outcome.RESOLVED, cuTopLevel,
          false, "the same-CU top-level type " + cuTopLevel
              + " claims");
    }
    if (claim == null) {
      claim = importClaimants(scanner, unit, spelling, realFqn,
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
    // The per-owner interleave: each enclosing scope completes
    // (declared fields, then that owner's inherited fields) before
    // moving outward — javac binds the inner owner's INHERITED field
    // over the outer owner's DECLARED one (cr10). chain[0] is the
    // declaring @interface: its own members are never in scope at
    // the header (t33/e17/m21), and an @interface has no extends
    // clause — no inherited rung exists for it.
    for (int i = 1; i < chain.size(); i++) {
      String owner = chain.get(i);
      TargetBindingResolver.Binding claim =
          fieldClaimForOwner(unit, owner, spelling);
      if (claim != null) {
        return claim;
      }
      claim = TargetBindingInheritedRungs.claimForOwner(
          scanner, unit, owner, spelling,
          TargetBindingInheritedRungs.Rung.FIELD);
      if (claim != null) {
        return claim;
      }
    }
    TargetBindingResolver.Binding claim =
        singleStaticClaim(scanner, unit, spelling, realFqn);
    if (claim == null) {
      claim = TargetBindingSources.staticOnDemandClaim(scanner, unit,
          spelling, realFqn);
    }
    return claim;
  }

  /** One owner's type-parameter rung — the weakest claimant within
   * its scope: the per-owner interleave walks the owner's declared
   * and inherited member types first. */
  private static TargetBindingResolver.Binding typeParameterClaimForOwner(
      PermitsAstIndex.UnitFacts unit, String owner, String spelling) {
    TargetScopeFacts.TypeParamsAndFields facts =
        TargetBindingSources.typeFactsOf(unit.scope(), owner);
    if (facts != null && facts.typeParameters().contains(spelling)) {
      PermitsAstIndex.TypeFacts ownerType =
          TargetBindingSources.typeDeclarationOf(unit.types(), owner);
      if (ownerType != null
          && TargetBindingSources.namesSupertype(ownerType)) {
        // The inherited rung found no supply, but the scan cannot
        // rule out a member type inherited through a supertype it
        // does not hold (an unscanned same-package type of a clause
        // name); javac binds that member before the type parameter.
        return new TargetBindingResolver.Binding(
            TargetBindingResolver.Outcome.UNPROVEN, null, false,
            "the type parameter of " + owner + " is unestablishable"
                + " — a member type inherited through an unscanned"
                + " supertype could shadow it");
      }
      return new TargetBindingResolver.Binding(
          TargetBindingResolver.Outcome.RESOLVED,
          "type-parameter " + spelling + " of " + owner, false,
          "the type parameter of " + owner
              + " shadows the name (JLS 6.4.1)");
    }
    return null;
  }

  /**
   * The per-owner scope-chain claim: the owner's DECLARED member
   * types (JLS 6.3 body-vs-header; the declaring @interface itself
   * is never an owner — chain[0] is skipped by the caller); it
   * shadows the owner's own type parameter (cr29).
   */
  private static TargetBindingResolver.Binding scopeChainClaimForOwner(
      PermitsAstIndex.UnitFacts unit, String owner, String spelling) {
    String member = owner + "." + spelling;
    if (TargetBindingSources.declaresType(unit.types(), member)) {
      return new TargetBindingResolver.Binding(
          TargetBindingResolver.Outcome.RESOLVED, member, false,
          "the same-CU member type " + member
              + " claims (the scope chain)");
    }
    return null;
  }

  /** The field rung — the strongest expression-position claimant,
   * one owner's DECLARED fields. The declaring {@code @interface}
   * itself is never a field owner (JLS 6.3 body-vs-header — m21's
   * own constant never claims; the caller skips chain[0]). */
  private static TargetBindingResolver.Binding fieldClaimForOwner(
      PermitsAstIndex.UnitFacts unit, String owner, String spelling) {
    TargetScopeFacts.TypeParamsAndFields facts =
        TargetBindingSources.typeFactsOf(unit.scope(), owner);
    if (facts != null && facts.fieldNames().contains(spelling)) {
      return new TargetBindingResolver.Binding(
          TargetBindingResolver.Outcome.RESOLVED,
          "field " + owner + "." + spelling, false,
          "the in-scope field " + owner + "." + spelling
              + " captures the expression position");
    }
    return null;
  }

  /**
   * The single-static import rung: identical claimants collapse
   * (JLS 7.5.3), distinct claimants are AMBIGUOUS (m06), and an alias
   * resolves not-real (m02).
   */
  private static TargetBindingResolver.Binding singleStaticClaim(
      SourceMetadataScanner scanner, PermitsAstIndex.UnitFacts unit,
      String spelling, String realFqn) {
    Set<String> claimants = new LinkedHashSet<>();
    boolean unestablishable = false;
    TargetBindingScanIndex index =
        TargetBindingScanIndex.indexOf(scanner);
    for (PermitsAstIndex.ImportFact fact : unit.imports()) {
      if (!fact.staticImport() || fact.onDemand()
          || fact.errorSentinel()
          || !TargetBindingSources.trailingSegment(
              fact.qualifiedName()).equals(spelling)) {
        continue;
      }
      // The supplier consult (JLS 7.5.4/7.5.3): the import supplies
      // the member only when its holder declares it as an
      // accessible static member; an unwalked holder's supply is
      // unestablishable — UNPROVEN, never a decided claim.
      String holderType = TargetBindingSources.trailingParent(
          fact.qualifiedName());
      switch (TargetBindingSources.staticFieldSupply(
          index, holderType, spelling, unit.scope().packageName())) {
        case DECLARES -> claimants.add(fact.qualifiedName());
        case UNWALKED -> unestablishable = true;
        case NO_CLAIM -> {
        }
      }
    }
    if (claimants.size() > 1) {
      return new TargetBindingResolver.Binding(
          TargetBindingResolver.Outcome.AMBIGUOUS, null, false,
          "distinct single-static claimants: " + claimants);
    }
    // The unwalked-competitor rule (t30): an unestablishable supply
    // poisons the resolution even when a walked claimant exists —
    // AMBIGUOUS stays above this check, RESOLVED below it.
    if (unestablishable) {
      return new TargetBindingResolver.Binding(
          TargetBindingResolver.Outcome.UNPROVEN, null, false,
          "a single-static import's holder is unestablishable"
              + " (unwalked, poisoned, or degraded)");
    }
    if (claimants.size() == 1) {
      String identity = claimants.iterator().next();
      return new TargetBindingResolver.Binding(
          TargetBindingResolver.Outcome.RESOLVED, identity,
          identity.equals(realFqn),
          "the single-static import supplies " + identity);
    }
    return null;
  }

  /**
   * The single-type/single-static import rung of the type lane: the
   * 7.5.1/7.5.3 collapse (t27/e13's crossed arms), identical collapse,
   * distinct AMBIGUOUS (t15). KIND-FILTERED: a single-static import
   * of a FIELD never supplies a type-position claim (JLS namespaces
   * don't compete) — only single-TYPE imports and single-static
   * imports of nested TYPE declarations claim here. A single-static
   * import whose holder is UNWALKED or degraded withholds the whole
   * rung — UNPROVEN, never a silent fall-through to the weaker
   * on-demand supply (the single-static import SHADOWS on-demand per
   * JLS 6.4.1, and the walked scan cannot establish its kind).
   */
  private static TargetBindingResolver.Binding importClaimants(
      SourceMetadataScanner scanner, PermitsAstIndex.UnitFacts unit,
      String spelling, String realFqn, String evidencePrefix) {
    Set<String> claimants = new LinkedHashSet<>();
    boolean unestablishable = false;
    for (PermitsAstIndex.ImportFact fact : unit.imports()) {
      if (fact.onDemand() || fact.errorSentinel()) {
        continue;
      }
      if (!TargetBindingSources.trailingSegment(fact.qualifiedName())
          .equals(spelling)) {
        continue;
      }
      if (fact.staticImport()) {
        switch (singleStaticTypeSupply(scanner, fact,
            unit.scope().packageName())) {
          case DECLARES -> claimants.add(fact.qualifiedName());
          case UNWALKED -> unestablishable = true;
          case NO_CLAIM -> {
          }
        }
        continue;
      }
      claimants.add(fact.qualifiedName());
    }
    if (claimants.size() > 1) {
      return new TargetBindingResolver.Binding(
          TargetBindingResolver.Outcome.AMBIGUOUS, null, false,
          "distinct import claimants: " + claimants);
    }
    if (unestablishable) {
      return new TargetBindingResolver.Binding(
          TargetBindingResolver.Outcome.UNPROVEN, null, false,
          "a single-static import's holder is unestablishable"
              + " (unwalked, poisoned, or degraded)");
    }
    if (claimants.size() == 1) {
      String identity = claimants.iterator().next();
      return new TargetBindingResolver.Binding(
          TargetBindingResolver.Outcome.RESOLVED, identity,
          identity.equals(realFqn), evidencePrefix + identity);
    }
    return null;
  }

  /**
   * The kind filter for a single-static import at the TYPE lane: a
   * single-static import of a FIELD never supplies a type-position
   * claim (JLS 6.4.1 namespaces). The import might name a nested
   * TYPE (7.5.3) or a static FIELD — consult the walked facts to
   * distinguish. The REAL enum is known a priori: it is an enum and
   * declares no nested types (NO_CLAIM). A walked holder decides
   * (the named member claims only when it IS an accessible static
   * member type — see accessibleStaticMemberType; any declared one
    * hides the inherited, JLS 8.5); an unwalked or
   * degraded holder's supply is unestablishable.
   */
  private static TargetBindingSources.MemberSupply
      singleStaticTypeSupply(
          SourceMetadataScanner scanner,
          PermitsAstIndex.ImportFact fact, String importerPackage) {
    String holderType = TargetBindingSources.trailingParent(
        fact.qualifiedName());
    if (TargetBindingResolver.REAL_ELEMENT_TYPE.equals(holderType)) {
      return TargetBindingSources.MemberSupply.NO_CLAIM;
    }
    TargetBindingScanIndex index =
        TargetBindingScanIndex.indexOf(scanner);
    PermitsAstIndex.UnitFacts holderFacts = index.holderFacts(holderType);
    if (holderFacts == null) {
      return TargetBindingSources.MemberSupply.UNWALKED;
    }
    boolean samePackage =
        importerPackage.equals(holderFacts.scope().packageName());
    for (PermitsAstIndex.TypeFacts type : holderFacts.types()) {
      if (fact.qualifiedName().equals(type.dottedName())
          && TargetBindingSources.accessibleStaticMemberType(
              holderFacts.types(), type, samePackage)) {
        return TargetBindingSources.MemberSupply.DECLARES;
      }
    }
    return !TargetBindingSources.declaresType(holderFacts.types(),
            fact.qualifiedName())
        && TargetBindingSources.inheritsUnfollowed(holderFacts, holderType)
        ? TargetBindingSources.MemberSupply.UNWALKED
        : TargetBindingSources.MemberSupply.NO_CLAIM;
  }

  private TargetBindingLadder() {}
}
