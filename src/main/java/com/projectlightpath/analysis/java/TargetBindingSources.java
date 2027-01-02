package com.projectlightpath.analysis.java;

import com.projectlightpath.analysis.java.TargetScopeCollector.TargetScopeFacts;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The {@code @Target} binding ladder's scan-side consults: the
 * rungs that consult the scanner's walked sources — the same-package,
 * on-demand, and static-on-demand consults — plus the shared name
 * helpers (the inherited rungs live in TargetBindingInheritedRungs).
 */
final class TargetBindingSources {

  /** The same-package top-level rung (another CU's declaration). */
  static TargetBindingResolver.Binding samePackageClaim(
      SourceMetadataScanner scanner, PermitsAstIndex.UnitFacts unit,
      String spelling) {
    PackageSupply supply = packageSupply(
        TargetBindingScanIndex.indexOf(scanner),
        unit.scope().packageName(), spelling, false);
    if (supply.unestablishable() != null) {
      return new TargetBindingResolver.Binding(
          TargetBindingResolver.Outcome.UNPROVEN, null, false,
          "the same-package supply is unestablishable: "
              + supply.unestablishable());
    }
    if (!supply.claimants().isEmpty()) {
      return new TargetBindingResolver.Binding(
          TargetBindingResolver.Outcome.RESOLVED,
          supply.claimants().iterator().next(), false,
          "the same-package top-level declaration claims");
    }
    return null;
  }

  /**
   * The on-demand rung: {@code java.lang.annotation} supplies the real
   * binding directly (t07/t16); a walked scan-owned package supplies
   * its own PUBLIC top-level declarations (t08a/e09), a
   * static-on-demand import its holder's accessible static member
   * types and a type-on-demand import (JLS 7.5.2) its holder's
   * accessible member types, ≥2 claimants AMBIGUOUS (t08b/e09b); an
   * unwalked package's or type's supply is UNPROVEN (t09 — the sole
   * scan-vs-javac divergence cell).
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
        // 7.5.4): `import static p2.Outer.*;` makes Outer's accessible
        // static nested types visible as on-demand claimants.
        anyOnDemand = true;
        if (typeOnDemandSupply(index, fact, spelling,
            unit.scope().packageName(), claimants, true)
            == Supply.UNWALKED) {
          unwalked = true;
        }
        continue;
      }
      if (fact.staticImport() || !fact.onDemand()) {
        continue;
      }
      anyOnDemand = true;
      if (plainOnDemandSupply(index, fact, spelling,
          unit.scope().packageName(), claimants)) {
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

  /** A holder's accessible-static member supply state. */
  enum MemberSupply { DECLARES, NO_CLAIM, UNWALKED }

  /**
   * The static-import supply consult (JLS 7.5.3/7.5.4, shared by the
   * single-static and static-on-demand rungs): the REAL enum
   * supplies exactly its declared constants; a walked user holder
   * supplies only its NAMED type's own ACCESSIBLE STATIC fields —
   * public, or non-private when the importing unit shares the
   * holder's package (JLS 6.6.1) — and a field of the name it declares
   * but that is not importable still HIDES the inherited ones (JLS
   * 8.3): NO_CLAIM (an unwalked, poisoned, or degraded holder's supply
   * is unestablishable — the t09 abstain discipline).
   */
  static MemberSupply staticFieldSupply(
      TargetBindingScanIndex index, String holderType,
      String spelling, String importerPackage) {
    if (TargetBindingResolver.REAL_ELEMENT_TYPE.equals(holderType)) {
      return TargetBindingResolver.realElementTypeConstants()
          .contains(spelling)
              ? MemberSupply.DECLARES : MemberSupply.NO_CLAIM;
    }
    PermitsAstIndex.UnitFacts holderFacts = index.holderFacts(holderType);
    if (holderFacts == null) {
      return MemberSupply.UNWALKED;
    }
    boolean samePackage =
        importerPackage.equals(holderFacts.scope().packageName());
    TargetScopeFacts.TypeParamsAndFields type =
        typeFactsOf(holderFacts.scope(), holderType);
    if (type != null) {
      if (type.staticImportableFieldNames(samePackage).contains(spelling)) {
        return MemberSupply.DECLARES;
      }
      if (type.fieldNames().contains(spelling)) {
        return MemberSupply.NO_CLAIM;
      }
    }
    return inheritsUnfollowed(holderFacts, holderType)
        ? MemberSupply.UNWALKED : MemberSupply.NO_CLAIM;
  }

  /**
   * True when the walked holder names a supertype: a static import
   * through it also imports the members it INHERITS (JLS 7.5.3/7.5.4),
   * which the supply does not follow — a holder that declares no member
   * of the name (any access, any staticness: a declaration hides the
   * inherited ones, JLS 8.3/8.5) cannot be decided (the E5 default:
   * unfollowed clauses withhold).
   */
  static boolean inheritsUnfollowed(
      PermitsAstIndex.UnitFacts holderFacts, String holderType) {
    PermitsAstIndex.TypeFacts type =
        typeDeclarationOf(holderFacts.types(), holderType);
    return type != null && namesSupertype(type);
  }

  /**
   * True when the declaration spells any extends/implements clause. A
   * PRESENCE read of the rendered clauses — the entry lists are built
   * from the same clause expressions, so a raw entry-list read adds
   * nothing here.
   */
  static boolean namesSupertype(PermitsAstIndex.TypeFacts type) {
    return (type.extendsClause() != null
        && !type.extendsClause().isEmpty())
        || !type.implementsClause().isEmpty();
  }

  /** A supplier's supply state: walked (establishable) or not. */
  enum Supply { WALKED, UNWALKED }

  /**
   * True when the walked type is an ACCESSIBLE STATIC member type —
   * the static-import supply requirement (JLS 7.5.4/7.5.3): the type
   * must be public (or non-private when the importing unit shares the
   * holder's package, JLS 6.6.1), and either explicitly static or of
   * an implicitly-static kind (member interfaces, annotation types,
   * enums, and records are implicitly static — javac's ModifiersTree
   * does not report implicit flags). A member of an INTERFACE or
   * annotation type is implicitly public static (JLS 9.5), also
   * unreported — the enclosing declaration is looked up in
   * {@code types}. A LOCAL or anonymous-enclosed class is no member
   * at all. Members inherited through the holder are NOT followed — a
   * holder that names a supertype and declares no member of the name
   * (any access) withholds (see inheritsUnfollowed).
   */
  static boolean accessibleStaticMemberType(
      List<PermitsAstIndex.TypeFacts> types,
      PermitsAstIndex.TypeFacts type, boolean samePackage) {
    return accessibleMemberType(types, type, samePackage, true);
  }

  /**
   * The accessible member type, static or not ({@code requireStatic}
   * false: the type-import-on-demand view, JLS 7.5.2 — it imports
   * every accessible member type of the named type, non-static member
   * classes included).
   */
  private static boolean accessibleMemberType(
      List<PermitsAstIndex.TypeFacts> types,
      PermitsAstIndex.TypeFacts type, boolean samePackage,
      boolean requireStatic) {
    if (type.locallyEnclosed()) {
      return false;
    }
    PermitsAstIndex.TypeFacts enclosing = typeDeclarationOf(types,
        trailingParent(type.dottedName()));
    if (enclosing != null
        && (enclosing.kind() == com.sun.source.tree.Tree.Kind.INTERFACE
            || enclosing.kind()
                == com.sun.source.tree.Tree.Kind.ANNOTATION_TYPE)) {
      return true;
    }
    boolean accessible = type.flags()
        .contains(javax.lang.model.element.Modifier.PUBLIC)
        || (samePackage && !type.flags().contains(
            javax.lang.model.element.Modifier.PRIVATE));
    if (!accessible) {
      return false;
    }
    if (!requireStatic) {
      return true;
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
   * The member-TYPE supply arm of the on-demand rung, for a
   * static-on-demand import ({@code requireStatic}: only an ACCESSIBLE
   * STATIC member type — see accessibleStaticMemberType) and for a
   * non-static on-demand import that names a TYPE rather than a
   * package (JLS 7.5.2: every accessible member type): the walked
   * supplier's own nested type matching the spelling claims, and a
   * supplier that names a supertype and declares no member type of the
   * name at all (any access: a declaration hides the inherited ones,
   * JLS 8.5) withholds (the inherited member types are not followed). The REAL
   * enum is known a priori — an enum that declares no nested types, its
   * member-type supply is decisively EMPTY, never unestablishable; an
   * unwalked, parse-failed, or degraded supplier's supply is
   * unestablishable.
   */
  static Supply typeOnDemandSupply(
      TargetBindingScanIndex index, PermitsAstIndex.ImportFact fact,
      String spelling, String importerPackage, Set<String> claimants,
      boolean requireStatic) {
    String supplierType = fact.qualifiedName();
    if (TargetBindingResolver.REAL_ELEMENT_TYPE.equals(supplierType)) {
      return Supply.WALKED;
    }
    PermitsAstIndex.UnitFacts supplierFacts =
        index.holderFacts(supplierType);
    if (supplierFacts == null) {
      return Supply.UNWALKED;
    }
    boolean samePackage =
        importerPackage.equals(supplierFacts.scope().packageName());
    boolean declares = false;
    for (PermitsAstIndex.TypeFacts type : supplierFacts.types()) {
      if (type.dottedName() != null
          && type.dottedName().equals(
              supplierType + "." + spelling)
          && accessibleMemberType(supplierFacts.types(), type,
              samePackage, requireStatic)) {
        claimants.add(type.dottedName());
        declares = true;
      }
    }
    return !declares
        && !declaresType(supplierFacts.types(),
            supplierType + "." + spelling)
        && inheritsUnfollowed(supplierFacts, supplierType)
        ? Supply.UNWALKED : Supply.WALKED;
  }

  /**
   * The static-on-demand rung: the imported TYPE's members supply the
   * name — the real enum directly (only for constants it declares), a
   * walked user type against its parsed members (only the NAMED type's
   * own accessible static fields); claimants are ACCUMULATED across
   * all static-on-demand imports (≥2 distinct → AMBIGUOUS); an
   * unwalked, parse-failed, or degraded supplier makes the supply
   * UNPROVEN.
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
      switch (staticFieldSupply(index, fact.qualifiedName(), spelling,
          unit.scope().packageName())) {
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
   * The plain (non-static) on-demand supply arm of the on-demand
   * rung: the import names a PACKAGE, or — JLS 7.5.2 — a TYPE whose
   * accessible member types it imports. Returns true when the supply
   * is unestablishable (an unwalked package, or an unwalked type) —
   * the caller converts that to UNPROVEN.
   */
  private static boolean plainOnDemandSupply(
      TargetBindingScanIndex index, PermitsAstIndex.ImportFact fact,
      String spelling, String importerPackage, Set<String> claimants) {
    String importedPackage = fact.qualifiedName();
    if ("java.lang.annotation".equals(importedPackage)) {
      // The package supplies the name only if it declares it —
      // Target and ElementType are the two names it declares that
      // this model resolves at the type lane (not TYPE_USE, which
      // is a member of ElementType, not a top-level type). The
      // identity comes from the SPELLING, never the lane's realFqn
      // (the qualifier lane's realFqn is ElementType).
      if (spelling.equals("Target")) {
        claimants.add(TargetBindingResolver.REAL_TARGET);
      } else if (spelling.equals("ElementType")) {
        claimants.add(TargetBindingResolver.REAL_ELEMENT_TYPE);
      }
      return false;
    }
    if ("java.lang".equals(importedPackage)) {
      return false;
    }
    if (packageWalked(index, importedPackage)) {
      PackageSupply supply = packageSupply(index, importedPackage,
          spelling, true);
      claimants.addAll(supply.claimants());
      return supply.unestablishable() != null;
    }
    return typeOnDemandSupply(index, fact, spelling, importerPackage,
        claimants, false) == Supply.UNWALKED;
  }

  /**
   * One package's top-level declarations of a name and whether they
   * are establishable: the claimant FQNs plus the reason the supply
   * cannot be decided (null when it can).
   */
  record PackageSupply(
      Set<String> claimants,
      Map<String, SourceMetadataScannerState.SourceFile> files,
      String unestablishable) {}

  /**
   * The package's top-level declarations of {@code spelling}, read
   * from the javac FACTS of its walked files (javac folds a JLS 3.3
   * unicode escape before lexing, and reports the real modifiers) —
   * never the scanner's textual names. {@code publicOnly} is the
   * on-demand view: a type-import-on-demand of ANOTHER package
   * imports only accessible types, and a top-level type is accessible
   * outside its package only when declared {@code public} (JLS 7.5.2,
   * 6.6.1); the same-package view sees package-private types too. A
   * name declared in more than one top-level position is POISONED (a
   * duplicate class), and a sibling whose unit does not parse cleanly
   * is unreadable when its source mentions the name or carries a
   * unicode escape (a conservative substring test, never a parse of
   * Java syntax) — both are unestablishable, never a single claimant.
   * The package's files are placed by {@code filesInPackage} (javac
   * facts for a package clause the scanner's text capture misses) and
   * each is read once per scanner (the unit facts are memoized); an
   * unparseable file that javac may place in the package but the
   * scanner cannot ({@code unplaceableSiblings}) is read by the same
   * unreadable test.
   */
  static PackageSupply packageSupply(
      TargetBindingScanIndex index, String packageName,
      String spelling, boolean publicOnly) {
    String fqn = packageName.isEmpty()
        ? spelling : packageName + "." + spelling;
    int declarations = 0;
    boolean unreadable = false;
    String unestablishable = null;
    Map<String, SourceMetadataScannerState.SourceFile> files =
        new LinkedHashMap<>();
    for (SourceMetadataScannerState.SourceFile file
        : index.filesInPackage(packageName)) {
      PermitsAstIndex.UnitFacts facts = index.unitFactsOf(file);
      if (untrusted(facts)) {
        unreadable |= mayDeclare(file, spelling);
        continue;
      }
      for (PermitsAstIndex.TypeFacts type : facts.types()) {
        if (type.nesting() == PermitsAstIndex.Nesting.TOP_LEVEL
            && fqn.equals(type.dottedName())
            && (!publicOnly || type.flags().contains(
                javax.lang.model.element.Modifier.PUBLIC))) {
          declarations++;
          files.put(fqn, file);
        }
      }
    }
    unreadable |= index.unplaceableSiblings(packageName).stream()
        .anyMatch(file -> mayDeclare(file, spelling));
    if (unreadable) {
      unestablishable = "a sibling unit that may declare " + fqn
          + " does not parse cleanly";
    }
    if (declarations > 1) {
      unestablishable = fqn + " is declared in more than one file"
          + " (poisoned)";
    }
    return declarations == 1
        ? new PackageSupply(Set.of(fqn), files, unestablishable)
        : new PackageSupply(Set.of(), Map.of(), unestablishable);
  }

  /** The conservative substring test for an unreadable unit: it may declare the name when its source spells the name or carries a unicode escape (never a parse of Java syntax). */
  private static boolean mayDeclare(
      SourceMetadataScannerState.SourceFile file, String spelling) {
    return file.source().contains(spelling)
        || file.source().contains("\\u");
  }

  /**
   * Whether a unit's scope facts cannot be trusted: its parse failed
   * (no tree at all) or its scope collection degraded (a failed walk or
   * any javac syntax error). The single predicate the unit gate, the
   * package placement and supply, the static-import holder and
   * supplier arms, and the walked-superclass arms withhold on; the
   * qualifier walk ({@code typeWalked}) reads
   * {@code types()} without it, which can only yield a not-real claim
   * for a qualifier shape javac rejects (plan §7).
   */
  static boolean untrusted(PermitsAstIndex.UnitFacts facts) {
    return facts.parseFailed() || facts.scope().degraded();
  }

  static boolean packageWalked(TargetBindingScanIndex index,
      String packageName) {
    return !index.filesInPackage(packageName).isEmpty();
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
