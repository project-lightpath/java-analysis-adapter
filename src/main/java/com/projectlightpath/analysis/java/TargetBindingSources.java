package com.projectlightpath.analysis.java;

import com.projectlightpath.analysis.java.TargetScopeCollector.TargetScopeFacts;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The {@code @Target} binding ladder's scan-side consults (#462): the
 * rungs that consult the scanner's walked sources — the same-package,
 * on-demand, static-on-demand, and single-level inherited consults —
 * plus the shared name helpers. The PMD-forced Form A split's
 * scan-side half; behavior-identical to GREEN_01a's single-class
 * form.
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
      } else if (packageWalked(index, importedPackage)) {
        claimants.addAll(packageTopLevelDeclarations(index,
            importedPackage, spelling));
      } else {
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

  /**
   * The static-on-demand supplier (m03/m14): the imported TYPE's
   * members supply the name — the real enum directly, a walked user
   * type against its parsed members; an unwalked supplier withholds.
   */
  static TargetBindingResolver.Binding staticOnDemandClaim(
      SourceMetadataScanner scanner, PermitsAstIndex.UnitFacts unit,
      String spelling, String realFqn) {
    for (PermitsAstIndex.ImportFact fact : unit.imports()) {
      if (!fact.staticImport() || !fact.onDemand()
          || fact.errorSentinel()) {
        continue;
      }
      String supplierType = fact.qualifiedName();
      String identity = supplierType + "." + spelling;
      if (supplierType.equals(
          TargetBindingResolver.REAL_ELEMENT_TYPE)) {
        return new TargetBindingResolver.Binding(
            TargetBindingResolver.Outcome.RESOLVED, identity,
            identity.equals(realFqn),
            "the real enum's wildcard static import supplies "
                + identity);
      }
      SourceMetadataScannerState.SourceFile supplier =
          TargetBindingScanIndex.indexOf(scanner).topLevelFiles
              .get(supplierType);
      if (supplier == null) {
        TargetBindingScanIndex index =
            TargetBindingScanIndex.indexOf(scanner);
        String cause = index.poisonedFqns.contains(supplierType)
            ? "the supplier's FQN is duplicated across walked files"
            : "the supplier " + supplierType + " is not walked";
        return new TargetBindingResolver.Binding(
            TargetBindingResolver.Outcome.UNPROVEN, null, false,
            cause + " — the supply is unestablishable");
      }
      for (TargetScopeFacts.TypeParamsAndFields type
          : TargetBindingScanIndex.indexOf(scanner)
              .unitFactsOf(supplier).scope().types()) {
        if (type.fieldNames().contains(spelling)) {
          return new TargetBindingResolver.Binding(
              TargetBindingResolver.Outcome.RESOLVED, identity, false,
              "the walked supplier " + supplierType + " declares the"
                  + " member " + spelling);
        }
      }
    }
    return null;
  }

  /**
   * The single-level inherited MEMBER-TYPE rung (t23/e08): each
   * enclosing type's extends-clause superclass, its direct member
   * types — the FLPATH-5124 bounds (single level only).
   */
  static TargetBindingResolver.Binding inheritedMemberTypeClaim(
      SourceMetadataScanner scanner, PermitsAstIndex.UnitFacts unit,
      List<String> chain, String spelling) {
    for (String owner : chain) {
      PermitsAstIndex.TypeFacts ownerType = typeDeclarationOf(
          unit.types(), owner);
      if (ownerType == null || ownerType.extendsClause() == null) {
        continue;
      }
      SuperclassFacts superclass =
          superclassFactsOf(
              TargetBindingScanIndex.indexOf(scanner), unit, ownerType);
      if (superclass == null) {
        continue;
      }
      String member = superclass.binaryPrefix() + "." + spelling;
      if (declaresType(superclass.facts().types(), member)) {
        return new TargetBindingResolver.Binding(
            TargetBindingResolver.Outcome.RESOLVED, member, false,
            "the single-level inherited member type " + member
                + " claims (JLS 6.5.5.1)");
      }
    }
    return null;
  }

  /**
   * The single-level inherited FIELD rung (m09/e12): each enclosing
   * type's superclass's fields.
   */
  static TargetBindingResolver.Binding inheritedFieldClaim(
      SourceMetadataScanner scanner, PermitsAstIndex.UnitFacts unit,
      List<String> chain, String spelling) {
    for (String owner : chain) {
      PermitsAstIndex.TypeFacts ownerType = typeDeclarationOf(
          unit.types(), owner);
      if (ownerType == null || ownerType.extendsClause() == null) {
        continue;
      }
      SuperclassFacts superclass =
          superclassFactsOf(
              TargetBindingScanIndex.indexOf(scanner), unit, ownerType);
      if (superclass == null) {
        continue;
      }
      for (TargetScopeFacts.TypeParamsAndFields type
          : superclass.facts().scope().types()) {
        if (type.binaryName().equals(superclass.binaryPrefix())
            && type.fieldNames().contains(spelling)) {
          return new TargetBindingResolver.Binding(
              TargetBindingResolver.Outcome.RESOLVED,
              "field " + superclass.binaryPrefix() + "." + spelling,
              false,
              "the single-level inherited field "
                  + superclass.binaryPrefix() + "." + spelling
                  + " captures the expression position");
        }
      }
    }
    return null;
  }

  /** The superclass's parsed facts plus its binary prefix. */
  private record SuperclassFacts(
      PermitsAstIndex.UnitFacts facts, String binaryPrefix) {}

  /**
   * The enclosing type's superclass: the extends-clause reference
   * resolved per the AGENTS site filter — package-qualified directly,
   * a simple name via the declaring unit's single-type imports or the
   * unit's own package.
   */
  private static SuperclassFacts superclassFactsOf(
      TargetBindingScanIndex index, PermitsAstIndex.UnitFacts unit,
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
    SourceMetadataScannerState.SourceFile file =
        index.topLevelFiles.get(fqn);
    if (file == null) {
      return null;
    }
    String binaryPrefix = file.packageName().isEmpty()
        ? file.simpleTypeName()
        : file.packageName() + "." + file.simpleTypeName();
    return new SuperclassFacts(index.unitFactsOf(file), binaryPrefix);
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
