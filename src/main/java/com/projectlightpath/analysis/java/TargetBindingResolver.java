package com.projectlightpath.analysis.java;

import com.projectlightpath.analysis.java.TargetScopeCollector.TargetScopeFacts;
import com.projectlightpath.analysis.java.TargetScopeCollector.TargetScopeFacts.TargetUse;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The {@code @Target} meta-annotation binding-resolution pass (#462):
 * resolves one provability name — {@code Target}, the {@code ElementType}
 * qualifier's leading name, or the {@code TYPE_USE} member, each AS
 * SPELLED at the {@code @Target} use site — in one compilation unit's
 * context, through the two-lane JLS 6.4.1/6.5 ladder
 * (PLAN-428-REBUILD §3.2).
 *
 * <p>The TYPE-POSITION lane ({@code Target}, and the qualifier's type
 * fallback) walks strongest claimant first: type parameters, the
 * annotation's enclosing-scope chain (own member types outward to the
 * CU top-level), single-level inherited member types, single-type and
 * single-static imports (identical collapse; distinct claimants
 * AMBIGUOUS), same-package top-level types, on-demand imports
 * ({@code java.lang.annotation} direct; walked scan-owned packages
 * against their declarations, ≥2 claimants AMBIGUOUS; unwalked
 * UNPROVEN). Fields never capture a type position (t24/t25).
 *
 * <p>The EXPRESSION-POSITION lane (the qualifier's leading name and the
 * {@code TYPE_USE} member) resolves the variable lane first: in-scope
 * fields (own, then single-level inherited) beat imports by
 * construction (N12/m09), then single-static imports (identical
 * collapse, distinct AMBIGUOUS, aliases resolve not-real), then
 * static-on-demand imports; types never capture an expression position
 * (m10-m13), and only the QUALIFIER falls back to the type lane (e14
 * — the type-parameter capture). A QUALIFIED spelling bypasses both
 * lanes (decides its own binding).
 */
final class TargetBindingResolver {

  /** The binding outcome (§3.2's four values). */
  enum Outcome {
    RESOLVED, AMBIGUOUS, UNRESOLVED, UNPROVEN
  }

  /**
   * One name's binding: the outcome, the resolved identity (null
   * unless RESOLVED), whether that identity IS the real
   * {@code java.lang.annotation} binding for the name, and the
   * evidence chain (which lane and rung decided, against which fact).
   */
  record Binding(Outcome outcome, String identity, boolean real,
      String evidence) {}

  private static final String REAL_TARGET =
      "java.lang.annotation.Target";
  private static final String REAL_ELEMENT_TYPE =
      "java.lang.annotation.ElementType";
  private static final String REAL_TYPE_USE =
      "java.lang.annotation.ElementType.TYPE_USE";

  /** Resolves {@code spelling} per §3.2's two lanes. */
  static Binding resolve(SourceMetadataScanner scanner,
      PermitsAstIndex.UnitFacts unit, String spelling) {
    TargetUse use = findUse(unit.scope().targetUses(), spelling);
    if (use == null) {
      return new Binding(Outcome.UNRESOLVED, null, false,
          "no @Target use in the unit spells " + spelling);
    }
    if (spelling.equals(use.targetSpelling())) {
      return typeLane(scanner, unit, use, spelling, REAL_TARGET);
    }
    boolean qualifier = spelling.equals(use.qualifierSpelling());
    if (spelling.contains(".")) {
      return new Binding(Outcome.RESOLVED, spelling,
          spelling.equals(qualifier ? REAL_ELEMENT_TYPE : REAL_TYPE_USE),
          "qualified spelling decides its own binding (the bypass)");
    }
    Binding expression = expressionLane(scanner, unit, use, spelling,
        qualifier ? REAL_ELEMENT_TYPE : REAL_TYPE_USE);
    if (expression != null) {
      return expression;
    }
    if (qualifier) {
      return typeLane(scanner, unit, use, spelling, REAL_ELEMENT_TYPE);
    }
    return new Binding(Outcome.UNRESOLVED, null, false,
        "no claimant in the expression lane and no type fallback"
            + " for the member name");
  }

  private static TargetUse findUse(
      List<TargetUse> uses, String spelling) {
    for (TargetUse use : uses) {
      if (spelling.equals(use.targetSpelling())
          || spelling.equals(use.qualifierSpelling())
          || spelling.equals(use.memberSpelling())) {
        return use;
      }
    }
    return null;
  }

  // ------------------------------------------------------------------
  // The expression-position lane (the qualifier's leading name, the
  // TYPE_USE member). Fields > single-static > static-on-demand; no
  // type fallback for the member (m10-m13).
  // ------------------------------------------------------------------

  private static Binding expressionLane(SourceMetadataScanner scanner,
      PermitsAstIndex.UnitFacts unit, TargetUse use, String spelling,
      String realFqn) {
    for (String owner : enclosingChain(use.declaringInterface())) {
      TargetScopeFacts.TypeParamsAndFields own = typeFactsOf(
          unit.scope(), owner);
      if (own != null && own.fieldNames().contains(spelling)) {
        return new Binding(Outcome.RESOLVED,
            "field " + owner + "." + spelling, false,
            "the in-scope field " + owner + "." + spelling
                + " captures the expression position");
      }
      PermitsAstIndex.TypeFacts ownerType = typeDeclarationOf(
          unit.types(), owner);
      if (ownerType != null) {
        Binding inherited = inheritedFieldClaim(scanner, unit,
            ownerType, spelling);
        if (inherited != null) {
          return inherited;
        }
      }
    }
    Set<String> claimants = new LinkedHashSet<>();
    for (PermitsAstIndex.ImportFact fact : unit.imports()) {
      if (!fact.staticImport() || fact.onDemand()
          || fact.errorSentinel()) {
        continue;
      }
      if (trailingSegment(fact.qualifiedName()).equals(spelling)) {
        claimants.add(fact.qualifiedName());
      }
    }
    if (claimants.size() == 1) {
      String identity = claimants.iterator().next();
      return new Binding(Outcome.RESOLVED, identity,
          identity.equals(realFqn),
          "the single-static import supplies " + identity);
    }
    if (claimants.size() > 1) {
      return new Binding(Outcome.AMBIGUOUS, null, false,
          "distinct single-static claimants: " + claimants);
    }
    for (PermitsAstIndex.ImportFact fact : unit.imports()) {
      if (!fact.staticImport() || !fact.onDemand()
          || fact.errorSentinel()) {
        continue;
      }
      Binding supplied = staticOnDemandClaim(scanner, fact, spelling,
          realFqn);
      if (supplied != null) {
        return supplied;
      }
    }
    return null;
  }

  /**
   * The static-on-demand supplier: the imported TYPE's members supply
   * the name — the real enum directly (m03), a walked user type
   * against its parsed members (m14), an unwalked supplier withholds.
   */
  private static Binding staticOnDemandClaim(
      SourceMetadataScanner scanner, PermitsAstIndex.ImportFact fact,
      String spelling, String realFqn) {
    String supplierType = fact.qualifiedName();
    String identity = supplierType + "." + spelling;
    if (supplierType.equals(REAL_ELEMENT_TYPE)) {
      return new Binding(Outcome.RESOLVED, identity,
          identity.equals(realFqn),
          "the real enum's wildcard static import supplies " + identity);
    }
    SourceMetadataScannerState.SourceFile supplier =
        topLevelFileOf(scanner, supplierType);
    if (supplier == null) {
      return new Binding(Outcome.UNPROVEN, null, false,
          "the static-on-demand supplier " + supplierType
              + " is not walked — the supply is unestablishable");
    }
    PermitsAstIndex.UnitFacts supplierFacts =
        PermitsAstIndex.parse(supplier.source());
    for (TargetScopeFacts.TypeParamsAndFields type
        : supplierFacts.scope().types()) {
      if (type.fieldNames().contains(spelling)) {
        return new Binding(Outcome.RESOLVED, identity, false,
            "the walked supplier " + supplierType + " declares the"
                + " member " + spelling);
      }
    }
    return null;
  }

  // ------------------------------------------------------------------
  // The type-position lane (Target; the qualifier's fallback).
  // Strongest claimant first.
  // ------------------------------------------------------------------

  private static Binding typeLane(SourceMetadataScanner scanner,
      PermitsAstIndex.UnitFacts unit, TargetUse use, String spelling,
      String realFqn) {
    if (spelling.contains(".")) {
      return new Binding(Outcome.RESOLVED, spelling,
          spelling.equals(realFqn),
          "qualified spelling decides its own binding (the bypass)");
    }
    List<String> chain = enclosingChain(use.declaringInterface());
    for (String owner : chain) {
      TargetScopeFacts.TypeParamsAndFields facts =
          typeFactsOf(unit.scope(), owner);
      if (facts != null && facts.typeParameters().contains(spelling)) {
        return new Binding(Outcome.RESOLVED,
            "type-parameter " + spelling + " of " + owner, false,
            "the type parameter of " + owner
                + " shadows the name (JLS 6.4.1)");
      }
    }
    for (String owner : chain) {
      String member = owner + "." + spelling;
      if (declaresType(unit.types(), member)) {
        return new Binding(Outcome.RESOLVED, member, false,
            "the same-CU member type " + member
                + " claims (the scope chain)");
      }
    }
    String cuTopLevel = unit.scope().packageName().isEmpty()
        ? spelling : unit.scope().packageName() + "." + spelling;
    if (declaresType(unit.types(), cuTopLevel)) {
      return new Binding(Outcome.RESOLVED, cuTopLevel, false,
          "the same-CU top-level type " + cuTopLevel + " claims");
    }
    for (String owner : chain) {
      PermitsAstIndex.TypeFacts ownerType =
          typeDeclarationOf(unit.types(), owner);
      if (ownerType == null || ownerType.extendsClause() == null) {
        continue;
      }
      Binding inherited = inheritedMemberTypeClaim(scanner, unit,
          ownerType, spelling);
      if (inherited != null) {
        return inherited;
      }
    }
    Set<String> claimants = new LinkedHashSet<>();
    for (PermitsAstIndex.ImportFact fact : unit.imports()) {
      if (fact.onDemand() || fact.errorSentinel()) {
        continue;
      }
      if (trailingSegment(fact.qualifiedName()).equals(spelling)) {
        claimants.add(fact.qualifiedName());
      }
    }
    if (claimants.size() == 1) {
      String identity = claimants.iterator().next();
      return new Binding(Outcome.RESOLVED, identity,
          identity.equals(realFqn),
          "the single-type/single-static import supplies " + identity);
    }
    if (claimants.size() > 1) {
      return new Binding(Outcome.AMBIGUOUS, null, false,
          "distinct import claimants: " + claimants);
    }
    Binding samePackage = samePackageClaim(scanner, unit, spelling);
    if (samePackage != null) {
      return samePackage;
    }
    return onDemandClaim(scanner, unit, spelling, realFqn);
  }

  /** The same-package top-level rung (another CU's declaration). */
  private static Binding samePackageClaim(SourceMetadataScanner scanner,
      PermitsAstIndex.UnitFacts unit, String spelling) {
    Set<String> claimants = new LinkedHashSet<>();
    for (SourceMetadataScannerState.SourceFile candidate
        : WildcardBindingUniverse.walkedSources(scanner)) {
      if (!candidate.packageName()
          .equals(unit.scope().packageName())) {
        continue;
      }
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(candidate)) {
        if (spelling.equals(type.name())
            && !WildcardBindingUniverse.isNested(candidate, type)) {
          claimants.add(SourceMetadataScanner.typeContaining(
              candidate, type.start()));
        }
      }
    }
    if (claimants.size() == 1) {
      return new Binding(Outcome.RESOLVED,
          claimants.iterator().next(), false,
          "the same-package top-level declaration claims");
    }
    if (claimants.size() > 1) {
      return new Binding(Outcome.AMBIGUOUS, null, false,
          "distinct same-package claimants: " + claimants);
    }
    return null;
  }

  /**
   * The on-demand rung: {@code java.lang.annotation} supplies the real
   * binding directly; a walked scan-owned package supplies its own
   * declarations; an unwalked package's supply is UNPROVEN (t09 — the
   * sole scan-vs-javac divergence cell).
   */
  private static Binding onDemandClaim(SourceMetadataScanner scanner,
      PermitsAstIndex.UnitFacts unit, String spelling, String realFqn) {
    boolean anyOnDemand = false;
    Set<String> claimants = new LinkedHashSet<>();
    boolean unwalked = false;
    for (PermitsAstIndex.ImportFact fact : unit.imports()) {
      if (fact.staticImport() || !fact.onDemand()
          || fact.errorSentinel()) {
        continue;
      }
      anyOnDemand = true;
      String importedPackage = fact.qualifiedName();
      if ("java.lang.annotation".equals(importedPackage)) {
        claimants.add(realFqn);
      } else if ("java.lang".equals(importedPackage)) {
        continue;
      } else if (packageWalked(scanner, importedPackage)) {
        claimants.addAll(packageTopLevelDeclarations(scanner,
            importedPackage, spelling));
      } else {
        unwalked = true;
      }
    }
    if (claimants.size() == 1) {
      String identity = claimants.iterator().next();
      return new Binding(Outcome.RESOLVED, identity,
          identity.equals(realFqn),
          "the on-demand import supplies " + identity);
    }
    if (claimants.size() > 1) {
      return new Binding(Outcome.AMBIGUOUS, null, false,
          "distinct on-demand claimants: " + claimants);
    }
    if (anyOnDemand && unwalked) {
      return new Binding(Outcome.UNPROVEN, null, false,
          "an on-demand package's supply is unestablishable (unwalked)");
    }
    return new Binding(Outcome.UNRESOLVED, null, false,
        "no claimant in any rung");
  }

  // ------------------------------------------------------------------
  // The inherited rungs (cross-file, single level — the FLPATH-5124
  // bounds): the enclosing type's extends-clause superclass, its
  // member types and fields.
  // ------------------------------------------------------------------

  private static Binding inheritedMemberTypeClaim(
      SourceMetadataScanner scanner, PermitsAstIndex.UnitFacts unit,
      PermitsAstIndex.TypeFacts ownerType, String spelling) {
    SourceMetadataScannerState.SourceFile superclass =
        superclassFileOf(scanner, unit, ownerType);
    if (superclass == null) {
      return null;
    }
    String superBinary = superclass.packageName().isEmpty()
        ? superclass.simpleTypeName()
        : superclass.packageName() + "." + superclass.simpleTypeName();
    String member = superBinary + "." + spelling;
    if (declaresType(PermitsAstIndex.parse(superclass.source()).types(),
        member)) {
      return new Binding(Outcome.RESOLVED, member, false,
          "the single-level inherited member type " + member
              + " claims (JLS 6.5.5.1)");
    }
    return null;
  }

  private static Binding inheritedFieldClaim(
      SourceMetadataScanner scanner, PermitsAstIndex.UnitFacts unit,
      PermitsAstIndex.TypeFacts ownerType, String spelling) {
    SourceMetadataScannerState.SourceFile superclass =
        superclassFileOf(scanner, unit, ownerType);
    if (superclass == null) {
      return null;
    }
    String superBinary = superclass.packageName().isEmpty()
        ? superclass.simpleTypeName()
        : superclass.packageName() + "." + superclass.simpleTypeName();
    for (TargetScopeFacts.TypeParamsAndFields type
        : PermitsAstIndex.parse(superclass.source()).scope().types()) {
      if (type.binaryName().equals(superBinary)
          && type.fieldNames().contains(spelling)) {
        return new Binding(Outcome.RESOLVED,
            "field " + superBinary + "." + spelling, false,
            "the single-level inherited field " + superBinary + "."
                + spelling + " captures the expression position");
      }
    }
    return null;
  }

  /**
   * The enclosing type's superclass file: the extends-clause reference
   * resolved per the AGENTS site filter — package-qualified directly,
   * a simple name via the declaring unit's single-type imports or the
   * unit's own package.
   */
  private static SourceMetadataScannerState.SourceFile superclassFileOf(
      SourceMetadataScanner scanner, PermitsAstIndex.UnitFacts unit,
      PermitsAstIndex.TypeFacts ownerType) {
    String extendsName = ownerType.extendsClause();
    if (extendsName == null || extendsName.isEmpty()) {
      return null;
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
    return topLevelFileOf(scanner, fqn);
  }

  // ------------------------------------------------------------------
  // The shared helpers.
  // ------------------------------------------------------------------

  private static boolean packageWalked(SourceMetadataScanner scanner,
      String packageName) {
    for (SourceMetadataScannerState.SourceFile file
        : WildcardBindingUniverse.walkedSources(scanner)) {
      if (file.packageName().equals(packageName)) {
        return true;
      }
    }
    return false;
  }

  private static Set<String> packageTopLevelDeclarations(
      SourceMetadataScanner scanner, String packageName,
      String spelling) {
    Set<String> declarations = new LinkedHashSet<>();
    for (SourceMetadataScannerState.SourceFile file
        : WildcardBindingUniverse.walkedSources(scanner)) {
      if (!file.packageName().equals(packageName)) {
        continue;
      }
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(file)) {
        if (spelling.equals(type.name())
            && !WildcardBindingUniverse.isNested(file, type)) {
          declarations.add(SourceMetadataScanner.typeContaining(
              file, type.start()));
        }
      }
    }
    return declarations;
  }

  private static SourceMetadataScannerState.SourceFile
      topLevelFileOf(SourceMetadataScanner scanner, String fqn) {
    String simpleName = trailingSegment(fqn);
    String packageName = fqn.equals(simpleName)
        ? "" : fqn.substring(0, fqn.length() - simpleName.length() - 1);
    for (SourceMetadataScannerState.SourceFile file
        : WildcardBindingUniverse.walkedSources(scanner)) {
      if (file.packageName().equals(packageName)
          && file.simpleTypeName().equals(simpleName)) {
        return file;
      }
    }
    return null;
  }

  private static List<String> enclosingChain(String binaryName) {
    List<String> chain = new ArrayList<>();
    String current = binaryName;
    while (current != null && !current.isEmpty()) {
      chain.add(current);
      int dot = current.lastIndexOf('.');
      current = dot < 0 ? null : current.substring(0, dot);
    }
    return chain;
  }

  private static String trailingSegment(String qualifiedName) {
    int dot = qualifiedName.lastIndexOf('.');
    return dot < 0 ? qualifiedName : qualifiedName.substring(dot + 1);
  }

  private static TargetScopeFacts.TypeParamsAndFields typeFactsOf(
      TargetScopeFacts scope, String binaryName) {
    for (TargetScopeFacts.TypeParamsAndFields type : scope.types()) {
      if (type.binaryName().equals(binaryName)) {
        return type;
      }
    }
    return null;
  }

  private static PermitsAstIndex.TypeFacts typeDeclarationOf(
      List<PermitsAstIndex.TypeFacts> types, String dottedName) {
    for (PermitsAstIndex.TypeFacts type : types) {
      if (type.dottedName() != null
          && type.dottedName().equals(dottedName)) {
        return type;
      }
    }
    return null;
  }

  private static boolean declaresType(
      List<PermitsAstIndex.TypeFacts> types, String dottedName) {
    return typeDeclarationOf(types, dottedName) != null;
  }

  private TargetBindingResolver() {}
}
