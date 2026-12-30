package com.projectlightpath.analysis.java;

import com.projectlightpath.analysis.java.TargetScopeCollector.TargetScopeFacts;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The {@code @Target} binding ladder's scan-side consults: the
 * rungs that consult the scanner's walked sources — the same-package,
 * on-demand, static-on-demand, and single-level inherited consults —
 * plus the shared name helpers.
 */
final class TargetBindingSources {

  /** The same-package top-level rung (another CU's declaration). */
  static TargetBindingResolver.Binding samePackageClaim(
      SourceMetadataScanner scanner, PermitsAstIndex.UnitFacts unit,
      String spelling) {
    TargetBindingScanIndex index =
        TargetBindingScanIndex.indexOf(scanner);
    Set<String> claimants = packageTopLevelDeclarations(index,
        unit.scope().packageName(), spelling);
    if (claimants.size() == 1) {
      return new TargetBindingResolver.Binding(
          TargetBindingResolver.Outcome.RESOLVED,
          claimants.iterator().next(), false,
          "the same-package top-level declaration claims");
    }
    if (claimants.size() > 1) {
      return new TargetBindingResolver.Binding(
          TargetBindingResolver.Outcome.AMBIGUOUS, null, false,
          "distinct same-package claimants: " + claimants);
    }
    return null;
  }

  /**
   * The on-demand rung: {@code java.lang.annotation} supplies the real
   * binding directly (t07/t16); a walked scan-owned package supplies
   * its own declarations (t08a/e09), ≥2 claimants AMBIGUOUS
   * (t08b/e09b); an unwalked package's supply is UNPROVEN (t09 — the
   * sole scan-vs-javac divergence cell).
   */
  static TargetBindingResolver.Binding onDemandClaim(
      SourceMetadataScanner scanner, PermitsAstIndex.UnitFacts unit,
      String spelling, String realFqn) {
    TargetBindingScanIndex index =
        TargetBindingScanIndex.indexOf(scanner);
    boolean anyOnDemand = false;
    Set<String> claimants = new LinkedHashSet<>();
    boolean unwalked = false;
    for (PermitsAstIndex.ImportFact fact : unit.imports()) {
      if (fact.errorSentinel()) {
        continue;
      }
      if (fact.staticImport() && fact.onDemand()) {
        // A static-on-demand import supplies member TYPES (JLS
        // 7.5.4): `import static p2.Outer.*;` makes Outer's public
        // static nested types visible as on-demand claimants.
        anyOnDemand = true;
        if (staticOnDemandTypeSupply(index, fact, spelling, claimants)
            == Supply.UNWALKED) {
          unwalked = true;
        }
        continue;
      }
      if (fact.staticImport() || !fact.onDemand()) {
        continue;
      }
      anyOnDemand = true;
      if (plainOnDemandSupply(index, fact, spelling, realFqn,
          claimants)) {
        unwalked = true;
      }
    }
    if (claimants.size() > 1) {
      return new TargetBindingResolver.Binding(
          TargetBindingResolver.Outcome.AMBIGUOUS, null, false,
          "distinct on-demand claimants: " + claimants);
    }
    // The unwalked-competitor rule (t30): an unestablishable supply
    // poisons the resolution even when a walked claimant exists —
    // javac may bind the invisible competitor. AMBIGUOUS stays above
    // this check (scan-decidable, javac-accurate either way).
    if (anyOnDemand && unwalked) {
      return new TargetBindingResolver.Binding(
          TargetBindingResolver.Outcome.UNPROVEN, null, false,
          "an on-demand package's supply is unestablishable (unwalked)");
    }
    if (claimants.size() == 1) {
      String identity = claimants.iterator().next();
      return new TargetBindingResolver.Binding(
          TargetBindingResolver.Outcome.RESOLVED, identity,
          identity.equals(realFqn),
          "the on-demand import supplies " + identity);
    }
    return new TargetBindingResolver.Binding(
        TargetBindingResolver.Outcome.UNRESOLVED, null, false,
        "no claimant in any rung");
  }

  /** A holder's public-static member supply state. */
  enum MemberSupply { DECLARES, NO_CLAIM, UNWALKED }

  /**
   * The static-import supply consult (JLS 7.5.3/7.5.4, shared by the
   * single-static and static-on-demand rungs): the REAL enum
   * supplies exactly its declared constants; a walked user holder
   * supplies only its NAMED type's own PUBLIC STATIC fields (an
   * unwalked, poisoned, or degraded holder's supply is
   * unestablishable — the t09 abstain discipline).
   */
  static MemberSupply publicStaticFieldSupply(
      TargetBindingScanIndex index, String holderType,
      String spelling) {
    if (TargetBindingResolver.REAL_ELEMENT_TYPE.equals(holderType)) {
      return TargetBindingResolver.realElementTypeConstants()
          .contains(spelling)
              ? MemberSupply.DECLARES : MemberSupply.NO_CLAIM;
    }
    SourceMetadataScannerState.SourceFile holder =
        index.topLevelFiles.get(holderType);
    if (holder == null) {
      return MemberSupply.UNWALKED;
    }
    PermitsAstIndex.UnitFacts holderFacts =
        index.unitFactsOf(holder);
    if (holderFacts.parseFailed()
        || holderFacts.scope().degraded()) {
      return MemberSupply.UNWALKED;
    }
    for (TargetScopeFacts.TypeParamsAndFields type
        : holderFacts.scope().types()) {
      if (type.binaryName().equals(holderType)
          && type.publicStaticFieldNames().contains(spelling)) {
        return MemberSupply.DECLARES;
      }
    }
    return MemberSupply.NO_CLAIM;
  }

  /** A supplier's supply state: walked (establishable) or not. */
  private enum Supply { WALKED, UNWALKED }

  /**
   * True when the walked type is an ACCESSIBLE STATIC member type —
   * the static-import supply requirement (JLS 7.5.4/7.5.3): the type
   * must be public, and either explicitly static or of an
   * implicitly-static kind (member interfaces, annotation types,
   * enums, and records are implicitly static — javac's ModifiersTree
   * does not report implicit flags).
   */
  static boolean accessibleStaticMemberType(
      PermitsAstIndex.TypeFacts type) {
    if (!type.flags()
        .contains(javax.lang.model.element.Modifier.PUBLIC)) {
      return false;
    }
    if (type.flags()
        .contains(javax.lang.model.element.Modifier.STATIC)) {
      return true;
    }
    return type.kind() == com.sun.source.tree.Tree.Kind.INTERFACE
        || type.kind() == com.sun.source.tree.Tree.Kind.ANNOTATION_TYPE
        || type.kind() == com.sun.source.tree.Tree.Kind.ENUM
        || type.kind() == com.sun.source.tree.Tree.Kind.RECORD;
  }

  /**
   * The static-on-demand TYPE supply arm of the on-demand rung: the
   * walked supplier's own nested type matching the spelling claims
   * (only when ACCESSIBLE and STATIC — an inner or non-public nested
   * type is never supplied by a static import); the REAL enum is
   * known a priori — an enum that declares no nested types, its
   * member-type supply is decisively EMPTY, never unestablishable;
   * an unwalked or parse-failed supplier's supply is unestablishable.
   */
  private static Supply staticOnDemandTypeSupply(
      TargetBindingScanIndex index, PermitsAstIndex.ImportFact fact,
      String spelling, Set<String> claimants) {
    String supplierType = fact.qualifiedName();
    if (TargetBindingResolver.REAL_ELEMENT_TYPE.equals(supplierType)) {
      return Supply.WALKED;
    }
    SourceMetadataScannerState.SourceFile supplier =
        index.topLevelFiles.get(supplierType);
    if (supplier == null) {
      return Supply.UNWALKED;
    }
    PermitsAstIndex.UnitFacts supplierFacts =
        index.unitFactsOf(supplier);
    if (supplierFacts.parseFailed()) {
      return Supply.UNWALKED;
    }
    for (PermitsAstIndex.TypeFacts type : supplierFacts.types()) {
      if (type.dottedName() != null
          && type.dottedName().equals(
              supplierType + "." + spelling)
          && accessibleStaticMemberType(type)) {
        claimants.add(type.dottedName());
      }
    }
    return Supply.WALKED;
  }

  /**
   * The static-on-demand rung: the imported TYPE's members supply the
   * name — the real enum directly (only for constants it declares), a
   * walked user type against its parsed members (only the NAMED type's
   * own public-static fields); claimants are ACCUMULATED across
   * all static-on-demand imports (≥2 distinct → AMBIGUOUS); a
   * parseFailed or unwalked supplier makes the supply UNPROVEN.
   */
  static TargetBindingResolver.Binding staticOnDemandClaim(
      SourceMetadataScanner scanner, PermitsAstIndex.UnitFacts unit,
      String spelling, String realFqn) {
    Set<String> claimants = new LinkedHashSet<>();
    boolean unestablishable = false;
    TargetBindingScanIndex index =
        TargetBindingScanIndex.indexOf(scanner);
    for (PermitsAstIndex.ImportFact fact : unit.imports()) {
      if (!fact.staticImport() || !fact.onDemand()
          || fact.errorSentinel()) {
        continue;
      }
      String identity = fact.qualifiedName() + "." + spelling;
      switch (publicStaticFieldSupply(index,
          fact.qualifiedName(), spelling)) {
        case DECLARES -> claimants.add(identity);
        case UNWALKED -> unestablishable = true;
        case NO_CLAIM -> {
        }
      }
    }
    if (claimants.size() > 1) {
      return new TargetBindingResolver.Binding(
          TargetBindingResolver.Outcome.AMBIGUOUS, null, false,
          "distinct static-on-demand claimants: " + claimants);
    }
    if (unestablishable) {
      return new TargetBindingResolver.Binding(
          TargetBindingResolver.Outcome.UNPROVEN, null, false,
          "a static-on-demand supplier's supply is unestablishable"
              + " (unwalked, poisoned, or degraded)");
    }
    if (claimants.size() == 1) {
      String identity = claimants.iterator().next();
      return new TargetBindingResolver.Binding(
          TargetBindingResolver.Outcome.RESOLVED, identity,
          identity.equals(realFqn),
          "the static-on-demand import supplies " + identity);
    }
    return null;
  }

  /**
   * The plain on-demand PACKAGE supply arm of the on-demand rung.
   * Returns true when the package's supply is unestablishable
   * (unwalked) — the caller converts that to UNPROVEN.
   */
  private static boolean plainOnDemandSupply(
      TargetBindingScanIndex index, PermitsAstIndex.ImportFact fact,
      String spelling, String realFqn, Set<String> claimants) {
    String importedPackage = fact.qualifiedName();
    if ("java.lang.annotation".equals(importedPackage)) {
      // The package supplies the name only if it declares it —
      // Target and ElementType are the two names it declares that
      // this model resolves at the type lane (not TYPE_USE, which
      // is a member of ElementType, not a top-level type).
      if (spelling.equals("Target")
          || spelling.equals("ElementType")) {
        claimants.add(realFqn);
      }
      return false;
    }
    if ("java.lang".equals(importedPackage)) {
      return false;
    }
    if (packageWalked(index, importedPackage)) {
      claimants.addAll(packageTopLevelDeclarations(index,
          importedPackage, spelling));
      return false;
    }
    return true;
  }

  /**
   * The per-owner single-level inherited MEMBER-TYPE claim: the
   * owner's extends-clause superclass's direct member types — the
   * FLPATH-5124 bounds (single level only).
   */
  static TargetBindingResolver.Binding inheritedMemberTypeClaimForOwner(
      SourceMetadataScanner scanner, PermitsAstIndex.UnitFacts unit,
      String owner, String spelling) {
    PermitsAstIndex.TypeFacts ownerType = typeDeclarationOf(
        unit.types(), owner);
    if (ownerType == null || ownerType.extendsClause() == null) {
      return null;
    }
    SuperclassFacts superclass =
        superclassFactsOf(
            TargetBindingScanIndex.indexOf(scanner), unit, ownerType);
    if (superclass == null) {
      return null;
    }
    String member = superclass.binaryPrefix() + "." + spelling;
    if (declaresType(superclass.facts().types(), member)) {
      return new TargetBindingResolver.Binding(
          TargetBindingResolver.Outcome.RESOLVED, member, false,
          "the single-level inherited member type " + member
              + " claims (JLS 6.5.5.1)");
    }
    return null;
  }

  /**
   * The per-owner single-level inherited FIELD claim (m09/e12): the
   * owner's extends-clause superclass's accessible fields (private
   * members are never inherited — cr5). The declaring @interface
   * never reaches here (an @interface has no extends clause).
   */
  static TargetBindingResolver.Binding inheritedFieldClaimForOwner(
      SourceMetadataScanner scanner, PermitsAstIndex.UnitFacts unit,
      String owner, String spelling) {
    PermitsAstIndex.TypeFacts ownerType = typeDeclarationOf(
        unit.types(), owner);
    if (ownerType == null || ownerType.extendsClause() == null) {
      return null;
    }
    SuperclassFacts superclass =
        superclassFactsOf(
            TargetBindingScanIndex.indexOf(scanner), unit, ownerType);
    if (superclass == null) {
      return null;
    }
    for (TargetScopeFacts.TypeParamsAndFields type
        : superclass.facts().scope().types()) {
      if (type.binaryName().equals(superclass.binaryPrefix())
          && type.accessibleFieldNames().contains(spelling)) {
        return new TargetBindingResolver.Binding(
            TargetBindingResolver.Outcome.RESOLVED,
            "field " + superclass.binaryPrefix() + "." + spelling,
            false,
            "the single-level inherited field "
                + superclass.binaryPrefix() + "." + spelling
                + " captures the expression position");
      }
    }
    return null;
  }

  /** The superclass's parsed facts plus its binary prefix. */
  private record SuperclassFacts(
      PermitsAstIndex.UnitFacts facts, String binaryPrefix) {}

  /**
   * The enclosing type's superclass: the extends-clause reference
   * resolved per the AGENTS site filter — the CLEAN name from
   * extendsEntries (tree-descended, generics/annotations stripped),
   * then package-qualified directly, or a simple name via the
   * declaring unit's single-type imports or the unit's own package.
   * The binaryPrefix is derived from the RESOLVED type name (the
   * file's primary name is wrong for a secondary top-level type).
   */
  private static SuperclassFacts superclassFactsOf(
      TargetBindingScanIndex index, PermitsAstIndex.UnitFacts unit,
      PermitsAstIndex.TypeFacts ownerType) {
    String extendsName = ownerType.extendsClause();
    if (extendsName == null || extendsName.isEmpty()) {
      return null;
    }
    // Prefer the clean extendsEntries spelling (tree-descended,
    // generics/annotations stripped) over the raw source render —
    // routed through the never-admitted entry accessors: the
    // name-admissible view only (a never-admitted extends entry —
    // wildcard-carrying — is INVISIBLE to naming, so an empty
    // admissible list leaves no resolvable superclass name and the
    // claim withholds). When no entry exists the RAW clause stays
    // as-is: a generics-carrying raw render fails the lookup and
    // withholds (the abstain direction) — the raw render is never
    // regex-parsed (the never-hand-roll-ruling; javac is the only
    // parser here).
    if (!ownerType.extendsEntries().isEmpty()) {
      List<PermitsAstIndex.SupertypeEntry> admissible =
          PermitsAstIndex.admissibleEntries(
              ownerType.extendsEntries());
      if (admissible.isEmpty()) {
        return null;
      }
      extendsName = admissible.get(0).spelling();
    }
    String fqn;
    if (extendsName.contains(".")) {
      fqn = extendsName;
    } else {
      fqn = null;
      for (PermitsAstIndex.ImportFact fact : unit.imports()) {
        if (!fact.staticImport() && !fact.onDemand()
            && !fact.errorSentinel()
            && trailingSegment(fact.qualifiedName())
                .equals(extendsName)) {
          fqn = fact.qualifiedName();
          break;
        }
      }
      if (fqn == null) {
        String packageName = unit.scope().packageName();
        fqn = packageName.isEmpty()
            ? extendsName : packageName + "." + extendsName;
      }
    }
    SourceMetadataScannerState.SourceFile file =
        index.topLevelFiles.get(fqn);
    if (file == null) {
      return null;
    }
    // The binaryPrefix is the RESOLVED FQN (the file's primary
    // simpleTypeName is wrong for a secondary top-level superclass).
    return new SuperclassFacts(index.unitFactsOf(file), fqn);
  }

  private static boolean packageWalked(TargetBindingScanIndex index,
      String packageName) {
    for (SourceMetadataScannerState.SourceFile file
        : index.walkedFiles) {
      if (file.packageName().equals(packageName)) {
        return true;
      }
    }
    return false;
  }

  private static Set<String> packageTopLevelDeclarations(
      TargetBindingScanIndex index, String packageName,
      String spelling) {
    Set<String> declarations = new LinkedHashSet<>();
    for (SourceMetadataScannerState.SourceFile file
        : index.walkedFiles) {
      if (!file.packageName().equals(packageName)) {
        continue;
      }
      for (SourceMetadataScannerState.TypeInfo type
          : index.typeDeclarations.get(file)) {
        if (spelling.equals(type.name())
            && !WildcardBindingUniverse.isNested(file, type)) {
          declarations.add(SourceMetadataScanner.typeContaining(
              file, type.start()));
        }
      }
    }
    return declarations;
  }

  static List<String> enclosingChain(String binaryName) {
    List<String> chain = new ArrayList<>();
    String current = binaryName;
    while (current != null && !current.isEmpty()) {
      chain.add(current);
      int dot = current.lastIndexOf('.');
      current = dot < 0 ? null : current.substring(0, dot);
    }
    return chain;
  }

  static String trailingSegment(String qualifiedName) {
    int dot = qualifiedName.lastIndexOf('.');
    return dot < 0 ? qualifiedName : qualifiedName.substring(dot + 1);
  }

  /** The qualified name minus its final segment (the parent path). */
  static String trailingParent(String qualifiedName) {
    int dot = qualifiedName.lastIndexOf('.');
    return dot < 0 ? "" : qualifiedName.substring(0, dot);
  }

  static TargetScopeFacts.TypeParamsAndFields typeFactsOf(
      TargetScopeFacts scope, String binaryName) {
    for (TargetScopeFacts.TypeParamsAndFields type : scope.types()) {
      if (type.binaryName().equals(binaryName)) {
        return type;
      }
    }
    return null;
  }

  static PermitsAstIndex.TypeFacts typeDeclarationOf(
      List<PermitsAstIndex.TypeFacts> types, String dottedName) {
    for (PermitsAstIndex.TypeFacts type : types) {
      // The locallyEnclosed filter: a LOCAL or anonymous-nested
      // declaration's dotted name matches the enclosing chain's
      // spelling, but its scope ends at its block (JLS 6.3) — it is
      // never a member-scope claimant (t34/t35).
      if (type.dottedName() != null
          && type.dottedName().equals(dottedName)
          && !type.locallyEnclosed()) {
        return type;
      }
    }
    return null;
  }

  static boolean declaresType(
      List<PermitsAstIndex.TypeFacts> types, String dottedName) {
    return typeDeclarationOf(types, dottedName) != null;
  }

  private TargetBindingSources() {}
}
