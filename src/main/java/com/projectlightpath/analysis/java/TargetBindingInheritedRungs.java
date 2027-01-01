package com.projectlightpath.analysis.java;

import com.projectlightpath.analysis.java.TargetScopeCollector.TargetScopeFacts;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The {@code @Target} binding ladder's inherited rungs: the per-owner
 * single-level inherited member-type and field claims, and the
 * superclass resolution they consult (JLS 6.4.1 precedence over the
 * walked sources).
 */
final class TargetBindingInheritedRungs {

  /** The namespace an inherited consult claims in; hiding is per namespace (JLS 8.3, 8.5). */
  enum Rung {
    MEMBER_TYPE("member types"),
    FIELD("fields");

    private final String noun;

    Rung(String noun) {
      this.noun = noun;
    }
  }

  /**
   * The per-owner inherited claim in one namespace. The first-level
   * supertype (an extends-clause superclass, or an interface's first
   * superinterface) is followed: its INHERITED members claim — never
   * private, package-private only within the package (JLS 8.2). Every
   * clause beyond it is NOT followed — a sibling clause (an implements
   * entry, a later superinterface) and a first-level supertype that
   * names its own supertype — so such a clause WITHHOLDS (UNPROVEN)
   * unless it provably supplies nothing: the innermost scope's
   * inherited member beats the imports, so an undecidable inheritance
   * poisons the resolution. An unestablishable supertype supply
   * withholds the same way.
   */
  static TargetBindingResolver.Binding claimForOwner(
      SourceMetadataScanner scanner, PermitsAstIndex.UnitFacts unit,
      String owner, String spelling, Rung rung) {
    PermitsAstIndex.TypeFacts ownerType =
        TargetBindingSources.typeDeclarationOf(unit.types(), owner);
    if (ownerType == null) {
      return null;
    }
    TargetBindingScanIndex index = TargetBindingScanIndex.indexOf(scanner);
    String first = supertypeNameOf(ownerType);
    if (first != null) {
      SuperclassResolution superclass =
          superclassFactsOf(index, unit, ownerType, first);
      if (superclass.unestablishable()) {
        return withheld(owner, rung, "an unestablishable superclass supply");
      }
      TargetBindingResolver.Binding claim = rung == Rung.FIELD
          ? fieldClaim(unit, superclass, spelling)
          : memberTypeClaim(unit, superclass, spelling);
      if (claim != null) {
        return claim;
      }
      if (chainUnfollowed(rung, superclass, spelling)) {
        return withheld(owner, rung, "an unfollowed supertype clause");
      }
    }
    return siblingClauseUnfollowed(index, unit, ownerType, rung, spelling)
        ? withheld(owner, rung, "an unfollowed supertype clause") : null;
  }

  private static TargetBindingResolver.Binding withheld(String owner,
      Rung rung, String reason) {
    return new TargetBindingResolver.Binding(
        TargetBindingResolver.Outcome.UNPROVEN, null, false,
        "the owner " + owner + " has " + reason + " — the inherited "
            + rung.noun + " are undecidable");
  }

  /** The member types of the first-level supertype that the owner inherits (JLS 6.5.5.1). */
  private static TargetBindingResolver.Binding memberTypeClaim(
      PermitsAstIndex.UnitFacts unit, SuperclassResolution superclass,
      String spelling) {
    if (superclass.facts() == null) {
      return null;
    }
    String member = superclass.facts().binaryPrefix() + "." + spelling;
    PermitsAstIndex.TypeFacts memberType =
        TargetBindingSources.typeDeclarationOf(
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

  /** The fields of the first-level supertype that the owner inherits (m09/e12). */
  private static TargetBindingResolver.Binding fieldClaim(
      PermitsAstIndex.UnitFacts unit, SuperclassResolution superclass,
      String spelling) {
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

  /** Whether the walked type declares the spelling in the rung's namespace, any access: a declaration hides the inherited members of that name. */
  private static boolean declares(Rung rung, SuperclassFacts type,
      String spelling) {
    if (rung == Rung.MEMBER_TYPE) {
      return TargetBindingSources.declaresType(type.facts().types(),
          type.binaryPrefix() + "." + spelling);
    }
    TargetScopeFacts.TypeParamsAndFields fields =
        TargetBindingSources.typeFactsOf(type.facts().scope(),
            type.binaryPrefix());
    return fields != null && fields.fieldNames().contains(spelling);
  }

  /** Whether the walked type's declaration spells any extends/implements clause. */
  private static boolean namesSupertype(SuperclassFacts type) {
    PermitsAstIndex.TypeFacts declaration =
        TargetBindingSources.typeDeclarationOf(type.facts().types(),
            type.binaryPrefix());
    return declaration != null
        && TargetBindingSources.namesSupertype(declaration);
  }

  /**
   * Whether a clause beyond the first-level supertype can supply the
   * spelling undecidably: a never-admitted entry (the whole list
   * withholds), an entry that names no type, an unestablishable one,
   * or a walked one that declares the spelling or names a supertype.
   * A QUALIFIED java.lang/java.lang.annotation spelling (and an
   * explicit single-type-import JDK name; a lead-obscuring
   * same-package type stays the qualified-lead residual), and a
   * walked type that declares nothing and names no supertype,
   * supply nothing; a
   * SIMPLE JDK-supplied name never reaches a no-supply — it abstains
   * in superclassFactsOf's simple-name arm.
   */
  private static boolean siblingClauseUnfollowed(
      TargetBindingScanIndex index, PermitsAstIndex.UnitFacts unit,
      PermitsAstIndex.TypeFacts ownerType, Rung rung, String spelling) {
    List<PermitsAstIndex.SupertypeEntry> entries =
        ownerType.implementsEntries();
    if (ownerType.kind() == com.sun.source.tree.Tree.Kind.INTERFACE
        && !entries.isEmpty()) {
      entries = entries.subList(1, entries.size());
    }
    if (PermitsAstIndex.anyNeverAdmitted(entries)) {
      return true;
    }
    for (PermitsAstIndex.SupertypeEntry entry : entries) {
      if (!entry.extractable()
          || clauseUnfollowed(rung, superclassFactsOf(index, unit,
              ownerType, entry.spelling()), spelling)) {
        return true;
      }
    }
    return false;
  }

  /** A first-level supertype that names its own supertype and does not declare the spelling leaves the deeper inherited members unfollowed. */
  private static boolean chainUnfollowed(Rung rung,
      SuperclassResolution superclass, String spelling) {
    return superclass.facts() != null
        && namesSupertype(superclass.facts())
        && !declares(rung, superclass.facts(), spelling);
  }

  /** A sibling clause is unfollowed when it is unestablishable, or walked and declaring the spelling or naming a supertype. */
  private static boolean clauseUnfollowed(Rung rung,
      SuperclassResolution clause, String spelling) {
    return clause.unestablishable()
        || (clause.facts() != null
            && (declares(rung, clause.facts(), spelling)
                || namesSupertype(clause.facts())));
  }

  /** The superclass's parsed facts plus its binary prefix. */
  private record SuperclassFacts(
      PermitsAstIndex.UnitFacts facts, String binaryPrefix) {}

  /**
   * The superclass resolution's states: RESOLVED (walked facts), NONE
   * (no supertype, an explicit single-type-import JDK name, or a
   * qualified java.lang/java.lang.annotation FQN — spellings whose
   * reading a same-package shadow cannot change; a lead-obscuring
   * same-package type stays the qualified-lead residual), or
   * UNESTABLISHABLE — the supertype is named but the scan cannot
   * decide it (an unwalked explicit or on-demand
   * supplier, any simple name that no walked scope supplies —
   * JDK-supplied names included: a same-package type binds first,
   * JLS 6.4.1 — a poisoned or
   * conflicting name, a static-import supplier, a walked on-demand
   * supplier that competes with a TOP-LEVEL JDK type of the same
   * name (a name that only spells a nested JDK binary type is no
   * JDK supply: a walked supplier of it resolves, reachable only on
   * javac-ambiguous input); in a qualified name, a JDK or unfollowed
   * leading type, an undeclared segment, or a lead that only spells
   * a nested JDK binary name (read as a package lead — javac-invalid
   * input). The inherited rungs WITHHOLD on unestablishable
   * (UNPROVEN), never fall through to a weaker rung: the innermost
   * scope's inherited member beats the imports, so an undecidable
   * inheritance poisons the resolution (the t30 discipline). JDK is
   * the internal marker of an explicit JDK name; it never leaves
   * superclassFactsOf.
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
   * the on-demand imports. A simple name that none of those supplies
   * is unestablishable: the unit's own package could still declare it
   * (a same-package type beats every on-demand supplier, the JDK's
   * implicit java.lang included), and the scan cannot prove the
   * package's membership — never a JDK-supplied decided absence. The
   * binaryPrefix is the RESOLVED type name (the
   * file's primary name is wrong for a secondary top-level type).
   */
  private static SuperclassResolution superclassFactsOf(
      TargetBindingScanIndex index, PermitsAstIndex.UnitFacts unit,
      PermitsAstIndex.TypeFacts ownerType, String name) {
    if (name.contains(".")) {
      return qualifiedSuperclass(index, unit, ownerType, name);
    }
    SuperclassResolution resolution =
        simpleSuperclass(index, unit, ownerType, name);
    if (resolution == SuperclassResolution.NONE) {
      return SuperclassResolution.UNESTABLISHABLE;
    }
    return noneForJdk(resolution);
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
      if (!TargetBindingSources.declaresType(facts.types(), path)) {
        return SuperclassResolution.UNESTABLISHABLE;
      }
    }
    return resolvedMember(facts, path);
  }

  /**
   * A walked type as a superclass. A type that names a supertype
   * inherits member types the supply does not follow: claimForOwner
   * withholds on it through chainUnfollowed and clauseUnfollowed unless
   * the type declares the spelling itself.
   */
  private static SuperclassResolution resolvedMember(
      PermitsAstIndex.UnitFacts facts, String fqn) {
    PermitsAstIndex.TypeFacts type = TargetBindingSources.typeDeclarationOf(facts.types(), fqn);
    if (type == null) {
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
    TargetBindingSources.PackageSupply supply = TargetBindingSources.packageSupply(index, packageName, name, false);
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
   * there is none. Later superinterfaces
   * and class implements clauses stay outside the model (§2.2's
   * residual row); siblingClauseUnfollowed withholds on them.
   *
   * <p>The entry is routed through the never-admitted accessors: a
   * WILDCARD-carrying or ARRAY-bearing entry still ESTABLISHES the
   * binding (the erasure — member and field inheritance survive;
   * only the type ARGUMENTS are unknown; javac attribution-rejects
   * both kinds in every supertype position, so both are error-only
   * shapes), so its clean spelling resolves the name; an entry that
   * is neither, but not name-admissible, resolves nothing (null).
   * When no entry exists the RAW clause stays as-is — the raw
   * render is never regex-parsed (javac is the only parser here).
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
    List<String> chain = TargetBindingSources.enclosingChain(ownerType.dottedName());
    String packageName = unit.scope().packageName();
    for (String enclosing : chain.subList(1, chain.size())) {
      PermitsAstIndex.TypeFacts enclosingType =
          TargetBindingSources.typeDeclarationOf(unit.types(), enclosing);
      String member = enclosing + "." + name;
      if ((enclosing.equals(packageName) || enclosingType != null)
          && TargetBindingSources.declaresType(unit.types(), member)) {
        return SuperclassResolution.resolved(
            new SuperclassFacts(unit, member));
      }
      if (enclosingType != null && TargetBindingSources.namesSupertype(enclosingType)) {
        // An enclosing class that names a supertype INHERITS its
        // member types (JLS 8.5): one of them may supply the name, and
        // the supply is not followed — withhold.
        return SuperclassResolution.UNESTABLISHABLE;
      }
    }
    return packageName.isEmpty() && TargetBindingSources.declaresType(unit.types(), name)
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
          || !TargetBindingSources.trailingSegment(fact.qualifiedName()).equals(name)) {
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
   * unwalked package (the JDK's java.lang and java.lang.annotation
   * supply nothing a priori — onDemandSupplierWithholds), a
   * static-on-demand supplier that declares the name or cannot be
   * read, and a walked supplier beside a TOP-LEVEL JDK supplier of
   * the same simple name (javac-ambiguous), withhold. A simple name
   * still reaching NONE abstains at superclassFactsOf — the JDK
   * supply never converts it to a decided absence.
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
      // The walked supplier competes with a TOP-LEVEL JDK type's
      // name: javac rejects the simple name as ambiguous, so no
      // superclass is established. A nested JDK binary name is no
      // JDK supply here; a walked supplier of it resolves, and that
      // input is javac-ambiguous — outside the valid-input premise.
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
      return TargetBindingSources.typeOnDemandSupply(index, fact, extendsName,
          unit.scope().packageName(), supplied, true) == TargetBindingSources.Supply.UNWALKED
          || !supplied.isEmpty();
    }
    String importedPackage = fact.qualifiedName();
    boolean walked = TargetBindingSources.packageWalked(index, importedPackage);
    if (!walked && ("java.lang".equals(importedPackage)
        || "java.lang.annotation".equals(importedPackage))) {
      // A priori: no type of the JDK's java.lang or java.lang.annotation
      // declares a member type or field the three provability
      // spellings name (ElementType's TYPE_USE constant is not
      // inherited: an enum cannot be extended) — no supply for the
      // inherited rungs. A TOP-LEVEL JDK type still COMPETES with a
      // walked supplier of the same simple name (jdkSuppliesOnDemand,
      // consulted by onDemandSuperclass); a nested JDK binary name
      // does not. A WALKED user file in those
      // packages rides the walked arm below (the split-package
      // policy stays a documented residual).
      return false;
    }
    if (!walked) {
      // The unwalked package could supply the name — withhold either
      // way: a JDK-supplied name withholds on both routes that reach
      // here (the qualified lead at qualifiedSuperclass, the simple
      // name's NONE abstain at superclassFactsOf), and a walked
      // supplier beside the JDK competitor is javac-ambiguous
      // (onDemandSuperclass).
      return true;
    }
    TargetBindingSources.PackageSupply supply = TargetBindingSources.packageSupply(index, importedPackage,
        extendsName, true);
    claimants.putAll(supply.files());
    return supply.unestablishable() != null;
  }

  /**
   * Whether the JDK also supplies {@code simpleName} on demand: every
   * unit imports java.lang implicitly (JLS 7.3); java.lang.annotation
   * competes only through an explicit non-static on-demand import. The
   * supply is the PUBLIC TOP-LEVEL types of that package in the
   * running JDK's java.base (the JDK javac runs in), never a fixed
   * name list. Read only as a WITHHOLD at its two call sites: a
   * qualified lead the simple-name chain does not supply
   * (qualifiedSuperclass), and a walked on-demand claimant competing
   * with a top-level JDK type of the same name (javac-ambiguous,
   * onDemandSuperclass) — never as a decided absence: a same-package
   * type of the name binds first (JLS 6.4.1), and the scan cannot
   * prove the package's membership. A {@code $} identifier that
   * spells a public NESTED JDK type is no supply: a same-package
   * type spelled that way is the only JLS-visible supplier — javac's
   * binary-name fallback for the nested type loses to it — so the
   * clause withholds instead, an over-withhold when javac really
   * binds the nested JDK type.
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
        && java.lang.reflect.Modifier.isPublic(type.getModifiers())
        && type.getEnclosingClass() == null;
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
    return "java.lang".equals(TargetBindingSources.trailingParent(fqn))
        || "java.lang.annotation".equals(TargetBindingSources.trailingParent(fqn))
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
    PermitsAstIndex.TypeFacts enclosing = TargetBindingSources.typeDeclarationOf(types,
        TargetBindingSources.trailingParent(type.dottedName()));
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
   * top-level superclass). It resolves through resolvedMember.
   */
  private static SuperclassResolution walkedSuperclass(
      TargetBindingScanIndex index,
      SourceMetadataScannerState.SourceFile file, String fqn) {
    PermitsAstIndex.UnitFacts facts = index.unitFactsOf(file);
    if (TargetBindingSources.untrusted(facts)) {
      return SuperclassResolution.UNESTABLISHABLE;
    }
    return resolvedMember(facts, fqn);
  }

  private TargetBindingInheritedRungs() {}
}
