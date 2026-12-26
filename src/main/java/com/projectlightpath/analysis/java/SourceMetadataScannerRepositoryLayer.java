package com.projectlightpath.analysis.java;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Responsibility layer for Spring Data repository methods: the guaranteed
 * contract table application, declaration suppression, and query-override
 * evidence.
 */
abstract class SourceMetadataScannerRepositoryLayer
    extends SourceMetadataScannerFragmentLayer {

  SourceMetadataScannerRepositoryLayer(AnalysisContext context) {
    super(context);
  }

  /** Resolves the entity type from the first supported Spring Data contract declaration. */
  Optional<String> springRepositoryEntityType(SourceFile file) {
    return springRepositoryTypeArgument(file, 0);
  }

  /** Returns repository methods guaranteed by the contract or declared by the source interface. */
  List<RepositoryMethod> springRepositoryMethods(SourceFile file) {
    List<String> contracts = springRepositoryContracts(file);
    if (contracts.isEmpty()) {
      return List.of();
    }
    Map<String, RepositoryMethod> result = new LinkedHashMap<>();
    for (String contract : contracts) {
      for (String name : guaranteedContractMethods(contract)) {
        result.putIfAbsent(name, new RepositoryMethod(name, name, true));
      }
    }
    for (MethodInfo method : methods(file)) {
      if (typeContaining(file, declarationStart(file, method.start())).equals(file.typeName())
          && abstractInstanceRepositoryMethod(method)
          && !redeclaresGuaranteedContractMethod(file, method, result)) {
        RepositoryMethod repositoryMethod = new RepositoryMethod(
            method.name(), repositoryMethodSignature(file, method), false,
            new JavacRepositoryContractCorrelation((SourceMetadataScanner) this)
                .guaranteedContractCheckAbstention(file, method, result));
        result.putIfAbsent(repositoryMethod.identity(), repositoryMethod);
      }
    }
    return List.copyOf(result.values());
  }

  /** Detects an exact source redeclaration of a guaranteed contract method. */
  boolean redeclaresGuaranteedContractMethod(
      SourceFile file, MethodInfo method, Map<String, RepositoryMethod> guaranteed) {
    RepositoryMethod inherited = guaranteed.get(method.name());
    if (inherited == null || !inherited.guaranteed()) {
      return false;
    }
    if (queryAnnotated(file, method)) {
      // An @Query redeclaration reroutes execution; it stays a declared
      // method so the delegation ladder can treat it as a query override.
      return false;
    }
    List<Parameter> methodParameters = parameters(method.parameters());
    if (methodParameters.size() != 1 || !springRepositoryEntityType(file).isPresent()) {
      return false;
    }
    String parameterType = repositoryTypeToken(methodParameters.get(0).type(), file).orElse("");
    String entityType = springRepositoryEntityType(file).orElse("\u0000");
    String idType = springRepositoryIdType(file).orElse("\u0000");
    if (parameterType.equals(entityType) || parameterType.equals(idType)) {
      return true;
    }
    // Flag-on: the correlated member's canonical parameter-0 type matches
    // even when the textual token is corrupted or unqualified; the textual
    // token comparison above still runs, so no true answer is lost.
    return new JavacRepositoryContractCorrelation((SourceMetadataScanner) this)
        .firstParameterMatchesContract(file, method, entityType, idType);
  }

  /**
   * Returns the guaranteed method names whose contract slot is rerouted by a
   * same-name query-annotated declaration that redeclares the slot's
   * parameter shape. A same-name overload with a different shape does not
   * replace the slot, and a plain redeclaration does not reroute the proxy
   * backing at all.
   */
  Set<String> queryOverriddenGuaranteedNames(SourceFile file) {
    Set<String> guaranteedNames = springRepositoryMethods(file).stream()
        .filter(RepositoryMethod::guaranteed)
        .map(RepositoryMethod::name)
        .collect(Collectors.toCollection(LinkedHashSet::new));
    Set<String> result = new LinkedHashSet<>();
    for (MethodInfo method : methods(file)) {
      if (!typeContaining(file, declarationStart(file, method.start())).equals(file.typeName())
          || !abstractInstanceRepositoryMethod(method)
          || !guaranteedNames.contains(method.name())
          || !queryAnnotated(file, method)) {
        continue;
      }
      int parameterCount = parameters(method.parameters()).size();
      if (SourceMetadataScannerState
          .springDataContractMethodArities(method.name()).contains(parameterCount)) {
        result.add(method.name());
      }
    }
    return result;
  }

  /**
   * Returns the source signatures of declared repository methods carrying
   * the canonical Spring Data query annotation, keyed for identity lookup.
   */
  Set<String> queryAnnotatedMethodIdentities(SourceFile file) {
    Set<String> result = new LinkedHashSet<>();
    for (MethodInfo method : methods(file)) {
      if (!typeContaining(file, declarationStart(file, method.start())).equals(file.typeName())
          || !abstractInstanceRepositoryMethod(method)
          || !queryAnnotated(file, method)) {
        continue;
      }
      result.add(repositoryMethodSignature(file, method));
    }
    return result;
  }

  /** Matches only the canonical Spring Data query annotation, not lookalikes. */
  boolean queryAnnotated(SourceFile file, MethodInfo method) {
    if (!canonicalAnnotationOccurrences(
        // #301 (PLAN-301 D5): a METHOD ANNOTATION BLOCK — BODY scope.
        // The runtime instance is always the concrete scanner (the
        // layer chain has no other instantiation) — the cast is safe.
        (SourceMetadataScanner) this, InheritedShadowScope.BODY,
        file, typeContaining(file, declarationStart(file, method.start())),
        method.annotationBlock(), "Query",
        SourceMetadataScannerState.SPRING_DATA_QUERY_ANNOTATIONS, false).isEmpty()) {
      return true;
    }
    // A bare @Query spelling can also be canonically supplied by an
    // on-demand import of the annotation's package — the weakest
    // declaration form (JLS 6.4.1). Every stronger declaration of a Query
    // type shadows it and must reject: a single-type import, a same-package
    // type, a type declared in the same compilation unit, or an inherited
    // member type of an app-declared extended interface.
    if (!bareQuerySpelling(method.annotationBlock())) {
      return false;
    }
    if (!importedTypes("Query", file).isEmpty()) {
      return false;
    }
    // The sentinel-decline (the bot's option (a)): a FOLDED malformed
    // import is a sentinel invisible to the textual retain the union
    // restores — its shadowing name is unrecoverable, so the bare
    // @Query's binding is unprovable and the package fallback must
    // not classify a compile-error unit. Per-file, never scan-global.
    // The raw lane: a coverage-failed unit's sentinel is invisible to
    // the covered-facts gate, so the raw index is consulted when the
    // covered list is absent.
    if (SourceMetadataScannerFileExtracts.importSentinelPresent(file)
        || rawIndexSentinelPresent(file)) {
      return false;
    }
    String masked = SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
    if (declaresQueryType(masked)) {
      return false;
    }
    boolean samePackageQuery = files().stream()
        .filter(candidate -> candidate.packageName().equals(file.packageName()))
        .anyMatch(candidate -> candidate.simpleTypeName().equals("Query"));
    if (samePackageQuery) {
      return false;
    }
    if (inheritedQueryMemberType(file)) {
      return false;
    }
    for (String canonical : SourceMetadataScannerState.SPRING_DATA_QUERY_ANNOTATIONS) {
      String packageName = canonical.substring(0, canonical.lastIndexOf('.'));
      if (queryPackageImported(packageName, masked, file)) {
        return true;
      }
    }
    return false;
  }

  /** A sentinel in the RAW index imports (the incomplete-coverage
   *  lane's sentinel gate; false when the index is unused). */
  private static boolean rawIndexSentinelPresent(
      SourceMetadataScannerState.SourceFile file) {
    List<PermitsAstIndex.ImportFact> raw =
        SourceMetadataScannerFileExtracts.uncoveredIndexImports(file);
    return raw != null && raw.stream()
        .anyMatch(PermitsAstIndex.ImportFact::errorSentinel);
  }

  /**
   * Facts-first — the canonical
   * on-demand membership reads the Authority's ImportFacts (whitespace
   * spellings exact by construction); the masked-contains probe stays
   * the degradation lane, byte-identical.
   */
  private static boolean queryPackageImported(
      String packageName, String masked, SourceFile file) {
    List<PermitsAstIndex.ImportFact> facts =
        SourceMetadataScannerFileExtracts.importFacts(file);
    if (facts == null) {
      // The incomplete-coverage union: the raw index keeps the folded
      // on-demand admits the textual contains cannot see.
      List<PermitsAstIndex.ImportFact> raw =
          SourceMetadataScannerFileExtracts.uncoveredIndexImports(file);
      boolean rawArm = raw != null && raw.stream().anyMatch(fact ->
          fact.typeOnDemandPackageFact()
              && fact.qualifiedName().equals(packageName));
      return rawArm || masked.contains("import " + packageName + ".*;");
    }
    for (PermitsAstIndex.ImportFact fact : facts) {
      if (fact.typeOnDemandPackageFact()
          && fact.qualifiedName().equals(packageName)) {
        return true;
      }
    }
    return false;
  }

  /** Checks one masked compilation unit for any type declaration named Query. */
  private static boolean declaresQueryType(String maskedSource) {
    return java.util.regex.Pattern
        .compile("\\b(?:@?interface|class|enum|record)\\s+Query\\b")
        .matcher(maskedSource).find();
  }

  /**
   * Checks whether an app-declared extended interface supplies Query as an
   * inherited member type (single level, per the AGENTS site-filter rule).
   */
  private boolean inheritedQueryMemberType(SourceFile file) {
    for (String superType : extendedFragmentInterfaces(file)) {
      Optional<SourceFile> superFile = files().stream()
          .filter(candidate -> candidate.typeName().equals(superType))
          .findFirst();
      if (superFile.isPresent()
          && declaresQueryType(
              SourceMetadataScannerFileExtracts.of(superFile.get()).literalMaskedSource())) {
        return true;
      }
    }
    return false;
  }

  /** Checks for a bare @Query spelling (not a qualified or lookalike name). */
  // #300 RED visibility stub (behavior-neutral): package-private so the
  // bare-spelling cells can pin the arm directly; no behavior change.
  static boolean bareQuerySpelling(String block) {
    // #300: the gate rides the shared occurrence matcher — the spaced bare
    // spelling (`@ Query`) is token separation and admits exactly like the
    // compact one, while a QUALIFIED spelling (`@demo.Query`, spaced or
    // not) matches as a full name and never equals the bare key.
    return annotationOccurrences(block, "Query").stream()
        .anyMatch(occurrence -> annotationType(occurrence.source()).equals("Query"));
  }
}
