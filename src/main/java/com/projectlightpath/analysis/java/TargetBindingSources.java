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
 * on-demand, static-on-demand, and single-level inherited consults —
 * plus the shared name helpers.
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
  private enum Supply { WALKED, UNWALKED }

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
  private static Supply typeOnDemandSupply(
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
  private record PackageSupply(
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
  private static PackageSupply packageSupply(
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
   * The per-owner single-level inherited MEMBER-TYPE claim: the
   * direct member types of the owner's supertype (its extends-clause
   * superclass, or an interface's first superinterface) that are
   * INHERITED — never private, package-private only within the
   * package (JLS 8.2) — the FLPATH-5124 bounds (single level only).
   * An unestablishable supertype supply WITHHOLDS (UNPROVEN) — the
   * innermost scope's inherited member beats the imports, so an
   * undecidable inheritance poisons the resolution.
   */
  static TargetBindingResolver.Binding inheritedMemberTypeClaimForOwner(
      SourceMetadataScanner scanner, PermitsAstIndex.UnitFacts unit,
      String owner, String spelling) {
    PermitsAstIndex.TypeFacts ownerType = typeDeclarationOf(
        unit.types(), owner);
    if (ownerType == null || supertypeNameOf(ownerType) == null) {
      return null;
    }
    SuperclassResolution superclass =
        superclassFactsOf(
            TargetBindingScanIndex.indexOf(scanner), unit, ownerType);
    if (superclass.unestablishable()) {
      return new TargetBindingResolver.Binding(
          TargetBindingResolver.Outcome.UNPROVEN, null, false,
          "the owner " + owner + " has an unestablishable"
              + " superclass supply — the inherited member types"
              + " are undecidable");
    }
    if (superclass.facts() == null) {
      return null;
    }
    String member = superclass.facts().binaryPrefix() + "." + spelling;
    PermitsAstIndex.TypeFacts memberType = typeDeclarationOf(
        superclass.facts().facts().types(), member);
    if (memberType != null
        && inheritableMemberType(superclass.facts().facts().types(),
            memberType, samePackage(unit, superclass))) {
      return new TargetBindingResolver.Binding(
          TargetBindingResolver.Outcome.RESOLVED, member, false,
          "the single-level inherited member type " + member
              + " claims (JLS 6.5.5.1)");
    }
    return null;
  }

  /**
   * The per-owner single-level inherited FIELD claim (m09/e12): the
   * INHERITED fields of the owner's supertype — never private
   * (cr5), package-private only within the package (JLS 8.2). The
   * declaring @interface never reaches here (an @interface has no
   * extends clause). An unestablishable supertype supply WITHHOLDS
   * (UNPROVEN).
   */
  static TargetBindingResolver.Binding inheritedFieldClaimForOwner(
      SourceMetadataScanner scanner, PermitsAstIndex.UnitFacts unit,
      String owner, String spelling) {
    PermitsAstIndex.TypeFacts ownerType = typeDeclarationOf(
        unit.types(), owner);
    if (ownerType == null || supertypeNameOf(ownerType) == null) {
      return null;
    }
    SuperclassResolution superclass =
        superclassFactsOf(
            TargetBindingScanIndex.indexOf(scanner), unit, ownerType);
    if (superclass.unestablishable()) {
      return new TargetBindingResolver.Binding(
          TargetBindingResolver.Outcome.UNPROVEN, null, false,
          "the owner " + owner + " has an unestablishable"
              + " superclass supply — the inherited fields are"
              + " undecidable");
    }
    if (superclass.facts() == null) {
      return null;
    }
    boolean samePackage = samePackage(unit, superclass);
    for (TargetScopeFacts.TypeParamsAndFields type
        : superclass.facts().facts().scope().types()) {
      if (type.binaryName()
          .equals(superclass.facts().binaryPrefix())
          && type.inheritableFieldNames(samePackage)
              .contains(spelling)) {
        return new TargetBindingResolver.Binding(
            TargetBindingResolver.Outcome.RESOLVED,
            "field " + superclass.facts().binaryPrefix() + "."
                + spelling,
            false,
            "the single-level inherited field "
                + superclass.facts().binaryPrefix() + "." + spelling
                + " captures the expression position");
      }
    }
    return null;
  }

  /** The superclass's parsed facts plus its binary prefix. */
  private record SuperclassFacts(
      PermitsAstIndex.UnitFacts facts, String binaryPrefix) {}

  /**
   * The superclass resolution's states: RESOLVED (walked facts), NONE
   * (no supertype, or a simple name no scope supplies), or
   * UNESTABLISHABLE — the supertype is named but the scan cannot
   * decide it (an unwalked explicit or on-demand supplier, a poisoned
   * or conflicting name, a static-import supplier, a walked on-demand
   * supplier that competes with a JDK type of the same name; in a
   * qualified name, a JDK or unfollowed leading type, an undeclared
   * segment, or a nested superclass that names a supertype). The
   * inherited rungs WITHHOLD on unestablishable (UNPROVEN), never fall
   * through to a weaker rung: the innermost scope's inherited member
   * beats the imports, so an undecidable inheritance poisons the
   * resolution (the t30 discipline). JDK is the internal marker of an
   * explicit JDK name; it never leaves superclassFactsOf.
   */
  private record SuperclassResolution(
      SuperclassFacts facts, boolean unestablishable) {
    static final SuperclassResolution NONE =
        new SuperclassResolution(null, false);
    static final SuperclassResolution UNESTABLISHABLE =
        new SuperclassResolution(null, true);
    /** An explicit JDK name: no supply, and the weaker suppliers it shadows are skipped (compared by identity, like NONE). */
    static final SuperclassResolution JDK =
        new SuperclassResolution(null, false);

    static SuperclassResolution resolved(SuperclassFacts facts) {
      return new SuperclassResolution(facts, false);
    }
  }

  /**
   * The enclosing type's supertype: a qualified name resolves by its
   * leading identifier (qualifiedSuperclass); a simple name resolves
   * per JLS 6.4.1 precedence — a
   * member type of an enclosing class (or a same-CU top-level type),
   * a single-type/single-static import, the unit's own package, then
   * the on-demand imports. The binaryPrefix is the RESOLVED type
   * name (the file's primary name is wrong for a secondary top-level
   * type).
   */
  private static SuperclassResolution superclassFactsOf(
      TargetBindingScanIndex index, PermitsAstIndex.UnitFacts unit,
      PermitsAstIndex.TypeFacts ownerType) {
    String name = supertypeNameOf(ownerType);
    if (name == null) {
      return SuperclassResolution.NONE;
    }
    if (name.contains(".")) {
      return qualifiedSuperclass(index, unit, ownerType, name);
    }
    return noneForJdk(simpleSuperclass(index, unit, ownerType, name));
  }

  /**
   * A qualified supertype name (JLS 6.5.2): its leading identifier is a
   * TYPE when a type of that simple name is in scope (the simple-name
   * chain; a JDK type in scope obscures a same-named package and is
   * undecidable here), else a package name, so the whole name is a
   * package-qualified FQN. Every further segment is a DECLARED member
   * type of the one before; a miss withholds.
   */
  private static SuperclassResolution qualifiedSuperclass(
      TargetBindingScanIndex index, PermitsAstIndex.UnitFacts unit,
      PermitsAstIndex.TypeFacts ownerType, String name) {
    int dot = name.indexOf('.');
    String lead = name.substring(0, dot);
    SuperclassResolution scope =
        simpleSuperclass(index, unit, ownerType, lead);
    if (scope == SuperclassResolution.NONE) {
      return jdkSuppliesOnDemand(unit, lead)
          ? SuperclassResolution.UNESTABLISHABLE
          : noneForJdk(resolvedByFqn(index, name));
    }
    if (scope.facts() == null) {
      return SuperclassResolution.UNESTABLISHABLE;
    }
    PermitsAstIndex.UnitFacts facts = scope.facts().facts();
    String path = scope.facts().binaryPrefix();
    for (String segment : name.substring(dot + 1).split("\\.", -1)) {
      path = path + "." + segment;
      if (!declaresType(facts.types(), path)) {
        return SuperclassResolution.UNESTABLISHABLE;
      }
    }
    return resolvedMember(facts, path);
  }

  /**
   * A walked type as a superclass: a NESTED type that itself names a
   * supertype inherits member types the supply does not follow, so it
   * withholds rather than fall through to a weaker rung.
   */
  private static SuperclassResolution resolvedMember(
      PermitsAstIndex.UnitFacts facts, String fqn) {
    PermitsAstIndex.TypeFacts type = typeDeclarationOf(facts.types(), fqn);
    if (type == null || (type.nesting() != PermitsAstIndex.Nesting.TOP_LEVEL
        && namesSupertype(type))) {
      return SuperclassResolution.UNESTABLISHABLE;
    }
    return SuperclassResolution.resolved(new SuperclassFacts(facts, fqn));
  }

  /**
   * The JLS 6.4.1 chain for a simple name; the JDK marker is kept (an
   * import names a JDK type: it shadows the package's and the
   * on-demand imports' types of that name and supplies no member the
   * spellings name).
   */
  private static SuperclassResolution simpleSuperclass(
      TargetBindingScanIndex index, PermitsAstIndex.UnitFacts unit,
      PermitsAstIndex.TypeFacts ownerType, String name) {
    SuperclassResolution resolution =
        lexicalSuperclass(unit, ownerType, name);
    if (resolution == SuperclassResolution.NONE) {
      resolution = importedSuperclass(index, unit, name);
    }
    if (resolution == SuperclassResolution.JDK) {
      return resolution;
    }
    if (resolution == SuperclassResolution.NONE) {
      resolution = samePackageSuperclass(index,
          unit.scope().packageName(), name);
    }
    return resolution == SuperclassResolution.NONE
        ? onDemandSuperclass(index, unit, name) : resolution;
  }

  private static SuperclassResolution noneForJdk(
      SuperclassResolution resolution) {
    return resolution == SuperclassResolution.JDK
        ? SuperclassResolution.NONE : resolution;
  }

  /**
   * The unit's own package's top-level type of the simple name, read
   * from the javac facts of the package's files (never the scanner's
   * textual type keys — a unicode-escaped name or package clause folds):
   * a poisoned or unreadable supply is unestablishable, no declaration
   * is NONE.
   */
  private static SuperclassResolution samePackageSuperclass(
      TargetBindingScanIndex index, String packageName, String name) {
    PackageSupply supply = packageSupply(index, packageName, name, false);
    if (supply.unestablishable() != null) {
      return SuperclassResolution.UNESTABLISHABLE;
    }
    if (supply.files().isEmpty()) {
      return SuperclassResolution.NONE;
    }
    Map.Entry<String, SourceMetadataScannerState.SourceFile> only =
        supply.files().entrySet().iterator().next();
    return walkedSuperclass(index, only.getValue(), only.getKey());
  }

  /**
   * The type's one FOLLOWED supertype name: a class's extends clause,
   * an interface's FIRST direct superinterface (javac stores an
   * interface's extends list in the implements clause); null when
   * there is none or the entry is inadmissible. Later superinterfaces
   * and class implements clauses stay outside the model (§2.2's
   * residual row).
   *
   * <p>The entry is routed through the never-admitted accessors: a
   * WILDCARD-carrying entry still ESTABLISHES the binding (the
   * erasure — member and field inheritance survive; only the type
   * ARGUMENTS are unknown), so its clean spelling resolves the name; a
   * non-wildcard inadmissible entry (error shapes) resolves nothing
   * (null). When no entry exists the RAW clause stays as-is: a
   * generics-carrying raw render fails the lookup and withholds (the
   * abstain direction) — the raw render is never regex-parsed (javac
   * is the only parser here).
   */
  private static String supertypeNameOf(
      PermitsAstIndex.TypeFacts ownerType) {
    String raw;
    List<PermitsAstIndex.SupertypeEntry> entries;
    if (ownerType.kind() == com.sun.source.tree.Tree.Kind.INTERFACE) {
      if (ownerType.implementsEntries().isEmpty()) {
        return null;
      }
      raw = ownerType.implementsClause().get(0);
      entries = ownerType.implementsEntries().subList(0, 1);
    } else {
      raw = ownerType.extendsClause();
      if (raw == null || raw.isEmpty()) {
        return null;
      }
      entries = ownerType.extendsEntries();
    }
    if (entries.isEmpty()) {
      return raw;
    }
    if (PermitsAstIndex.anyNeverAdmitted(entries)) {
      return entries.get(0).spelling();
    }
    List<PermitsAstIndex.SupertypeEntry> admissible =
        PermitsAstIndex.admissibleEntries(entries);
    return admissible.isEmpty() ? null : admissible.get(0).spelling();
  }

  /**
   * The supertype name a member type of an ENCLOSING class (or a
   * same-CU top-level type) supplies: the strongest scope for a
   * simple name (JLS 6.4.1 — it shadows every import and the
   * package). Only DECLARED members are followed: an enclosing class
   * that names a supertype and does not declare the name may inherit
   * it, and withholds. The owner's own members never scope its header.
   */
  private static SuperclassResolution lexicalSuperclass(
      PermitsAstIndex.UnitFacts unit,
      PermitsAstIndex.TypeFacts ownerType, String name) {
    List<String> chain = enclosingChain(ownerType.dottedName());
    String packageName = unit.scope().packageName();
    for (String enclosing : chain.subList(1, chain.size())) {
      PermitsAstIndex.TypeFacts enclosingType =
          typeDeclarationOf(unit.types(), enclosing);
      String member = enclosing + "." + name;
      if ((enclosing.equals(packageName) || enclosingType != null)
          && declaresType(unit.types(), member)) {
        return SuperclassResolution.resolved(
            new SuperclassFacts(unit, member));
      }
      if (enclosingType != null && namesSupertype(enclosingType)) {
        // An enclosing class that names a supertype INHERITS its
        // member types (JLS 8.5): one of them may supply the name, and
        // the supply is not followed — withhold.
        return SuperclassResolution.UNESTABLISHABLE;
      }
    }
    return packageName.isEmpty() && declaresType(unit.types(), name)
        ? SuperclassResolution.resolved(new SuperclassFacts(unit, name))
        : SuperclassResolution.NONE;
  }

  /**
   * The single-type / single-static import supplying the simple name
   * (JLS 7.5.1/7.5.3): distinct imported FQNs conflict (javac rejects
   * the pair) and a single-static import names a member type the model
   * does not follow — both withhold; repeated imports of one FQN are
   * one supplier.
   */
  private static SuperclassResolution importedSuperclass(
      TargetBindingScanIndex index, PermitsAstIndex.UnitFacts unit,
      String name) {
    Set<String> fqns = new LinkedHashSet<>();
    for (PermitsAstIndex.ImportFact fact : unit.imports()) {
      if (fact.errorSentinel() || fact.onDemand()
          || !trailingSegment(fact.qualifiedName()).equals(name)) {
        continue;
      }
      if (fact.staticImport()) {
        return SuperclassResolution.UNESTABLISHABLE;
      }
      fqns.add(fact.qualifiedName());
    }
    if (fqns.size() > 1) {
      return SuperclassResolution.UNESTABLISHABLE;
    }
    return fqns.isEmpty() ? SuperclassResolution.NONE
        : resolvedByFqn(index, fqns.iterator().next());
  }

  /**
   * The on-demand supertype supply: a walked package's PUBLIC
   * top-level declarations resolve (repeated imports of one package
   * are one supplier; two distinct suppliers are javac-ambiguous); an
   * unwalked user package, a static-on-demand supplier that
   * declares the name or cannot be read, and a walked supplier beside
   * a JDK supplier of the same simple name (javac-ambiguous), withhold.
   */
  private static SuperclassResolution onDemandSuperclass(
      TargetBindingScanIndex index, PermitsAstIndex.UnitFacts unit,
      String extendsName) {
    Map<String, SourceMetadataScannerState.SourceFile> claimants =
        new LinkedHashMap<>();
    for (PermitsAstIndex.ImportFact fact : unit.imports()) {
      if (!fact.errorSentinel() && fact.onDemand()
          && onDemandSupplierWithholds(index, unit, fact, extendsName,
              claimants)) {
        return SuperclassResolution.UNESTABLISHABLE;
      }
    }
    if (claimants.size() > 1) {
      // Two distinct walked on-demand suppliers: javac-ambiguous —
      // the superclass binding is undecidable.
      return SuperclassResolution.UNESTABLISHABLE;
    }
    if (claimants.isEmpty()) {
      return SuperclassResolution.NONE;
    }
    if (jdkSuppliesOnDemand(unit, extendsName)) {
      // The walked supplier competes with the JDK's: javac rejects the
      // simple name as ambiguous, so no superclass is established.
      return SuperclassResolution.UNESTABLISHABLE;
    }
    Map.Entry<String, SourceMetadataScannerState.SourceFile> only =
        claimants.entrySet().iterator().next();
    return walkedSuperclass(index, only.getValue(), only.getKey());
  }

  /**
   * One on-demand import's consult for a supertype name: true when
   * its supply cannot be decided (withhold), else any walked claimant
   * joins {@code claimants}.
   */
  private static boolean onDemandSupplierWithholds(
      TargetBindingScanIndex index, PermitsAstIndex.UnitFacts unit,
      PermitsAstIndex.ImportFact fact, String extendsName,
      Map<String, SourceMetadataScannerState.SourceFile> claimants) {
    if (fact.staticImport()) {
      // A static-on-demand import can supply a member TYPE (JLS
      // 7.5.4): the supply is not followed, so a supplier that
      // declares the name — or cannot be read — withholds.
      Set<String> supplied = new LinkedHashSet<>();
      return typeOnDemandSupply(index, fact, extendsName,
          unit.scope().packageName(), supplied, true) == Supply.UNWALKED
          || !supplied.isEmpty();
    }
    String importedPackage = fact.qualifiedName();
    boolean walked = packageWalked(index, importedPackage);
    if (!walked && ("java.lang".equals(importedPackage)
        || "java.lang.annotation".equals(importedPackage))) {
      // A priori: no type of the JDK's java.lang or java.lang.annotation
      // declares a member type or field the three provability
      // spellings name (ElementType's TYPE_USE constant is not
      // inherited: an enum cannot be extended) — no supply for the
      // inherited rungs. The JDK type still COMPETES with a walked
      // supplier of the same simple name (jdkSuppliesOnDemand,
      // consulted by onDemandSuperclass). A WALKED user file in those
      // packages rides the walked arm below (the split-package
      // policy stays a documented residual); other JDK/third-party
      // packages withhold conservatively.
      return false;
    }
    if (!walked) {
      return true;
    }
    PackageSupply supply = packageSupply(index, importedPackage,
        extendsName, true);
    claimants.putAll(supply.files());
    return supply.unestablishable() != null;
  }

  /**
   * Whether the JDK also supplies {@code simpleName} on demand: every
   * unit imports java.lang implicitly (JLS 7.3); java.lang.annotation
   * competes only through an explicit non-static on-demand import. The
   * supply is the PUBLIC types of that package in the running JDK's
   * java.base (the JDK javac runs in), never a fixed name list — an
   * identifier that only spells a nested JDK type (a {@code $} name) is
   * over-withheld, the safe direction.
   */
  private static boolean jdkSuppliesOnDemand(
      PermitsAstIndex.UnitFacts unit, String simpleName) {
    if (publicJdkType("java.lang", simpleName)) {
      return true;
    }
    for (PermitsAstIndex.ImportFact fact : unit.imports()) {
      if (!fact.errorSentinel() && fact.onDemand() && !fact.staticImport()
          && "java.lang.annotation".equals(fact.qualifiedName())
          && publicJdkType("java.lang.annotation", simpleName)) {
        return true;
      }
    }
    return false;
  }

  private static boolean publicJdkType(
      String packageName, String simpleName) {
    Class<?> type = Class.forName(Object.class.getModule(),
        packageName + "." + simpleName);
    return type != null
        && java.lang.reflect.Modifier.isPublic(type.getModifiers());
  }

  /**
   * The supertype named by an EXPLICIT FQN (top-level or nested;
   * package-qualified, or supplied by a single-type import): a
   * poisoned name (declared in
   * two roots) is unestablishable, a walked file resolves, and a name no
   * walked file declares is an unfollowed clause — the external type
   * could declare the member, and javac binds an inherited member over
   * the import: withhold. The JDK's java.lang and java.lang.annotation
   * top-level types are known a priori to declare no such member
   * (JDK: no supply, and no fall-through to a weaker supplier).
   */
  private static SuperclassResolution resolvedByFqn(
      TargetBindingScanIndex index, String fqn) {
    if (index.poisonedFqns.contains(fqn)) {
      return SuperclassResolution.UNESTABLISHABLE;
    }
    SourceMetadataScannerState.SourceFile file = index.fileDeclaring(fqn);
    if (file != null) {
      return walkedSuperclass(index, file, fqn);
    }
    return "java.lang".equals(trailingParent(fqn))
        || "java.lang.annotation".equals(trailingParent(fqn))
        ? SuperclassResolution.JDK
        : SuperclassResolution.UNESTABLISHABLE;
  }

  /** Whether the owner's unit and its superclass's unit share a package. */
  private static boolean samePackage(
      PermitsAstIndex.UnitFacts unit, SuperclassResolution superclass) {
    return unit.scope().packageName().equals(
        superclass.facts().facts().scope().packageName());
  }

  /**
   * JLS 8.2: a member type is inherited unless private, and a
   * package-private one only within its own package; the members of an
   * interface or annotation type are implicitly public.
   */
  private static boolean inheritableMemberType(
      List<PermitsAstIndex.TypeFacts> types,
      PermitsAstIndex.TypeFacts type, boolean samePackage) {
    if (type.flags().contains(javax.lang.model.element.Modifier.PRIVATE)) {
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
    return samePackage
        || type.flags().contains(javax.lang.model.element.Modifier.PUBLIC)
        || type.flags()
            .contains(javax.lang.model.element.Modifier.PROTECTED);
  }

  /**
   * A walked superclass file: its parsed facts when the unit parsed
   * and its scope facts are intact; a failed parse or a degraded scope
   * (a failed walk, or any javac syntax error in the unit) makes its
   * inherited members unestablishable — the inherited rungs WITHHOLD,
   * never read the emptied facts. The binaryPrefix is the RESOLVED
   * FQN (the file's primary simpleTypeName is wrong for a secondary
   * top-level superclass). It resolves through resolvedMember: a
   * NESTED superclass that itself names a supertype withholds.
   */
  private static SuperclassResolution walkedSuperclass(
      TargetBindingScanIndex index,
      SourceMetadataScannerState.SourceFile file, String fqn) {
    PermitsAstIndex.UnitFacts facts = index.unitFactsOf(file);
    if (untrusted(facts)) {
      return SuperclassResolution.UNESTABLISHABLE;
    }
    return resolvedMember(facts, fqn);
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

  private static boolean packageWalked(TargetBindingScanIndex index,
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
