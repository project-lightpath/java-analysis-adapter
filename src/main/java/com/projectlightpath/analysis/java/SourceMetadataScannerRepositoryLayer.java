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
        file, typeContaining(file, declarationStart(file, method.start())),
        method.annotationBlock(), "Query",
        SourceMetadataScannerState.SPRING_DATA_QUERY_ANNOTATIONS, false).isEmpty()) {
      return true;
    }
    // A bare @Query spelling can also be canonically supplied by an
    // on-demand import of the annotation's package — the weakest
    // declaration form (JLS 6.4.1). #264: the hand-rolled four-check
    // window (a live false-DEFINITE on unselected same-package and
    // cross-file inherited shadows) is REPLACED by the ladder over the
    // full type universe, with the round-8 lane mapping: declining a
    // @Query MINTS the delegated_implementation fact at DEFINITE, so
    // the lane's abstention is the ADMISSION — SHADOWED declines (the
    // fact emits); PROVEN and UNPROVABLE admit: for a GUARANTEED
    // method the override suppresses the SimpleJpaRepository fact
    // (queryOverriddenGuaranteedNames), and for a DECLARED method the
    // delegation REROUTES to the string-query machinery
    // (AbstractStringBasedJpaQuery#execute) — the fact never
    // disappears on admission (the round-4 run-verified correction);
    // NOT_WILDCARD_BOUND keeps the strict decline.
    if (!bareQuerySpelling(method.annotationBlock())) {
      return false;
    }
    WildcardBindingResolution.Verdict verdict =
        WildcardBindingResolution.adjudicate(
            new WildcardBindingResolution.Site(
                (SourceMetadataScanner) this, file,
                typeContaining(file, declarationStart(file, method.start())),
                method.annotationBlock(), false, false, method),
            "Query", SourceMetadataScannerState.SPRING_DATA_QUERY_ANNOTATIONS);
    return verdict == WildcardBindingResolution.Verdict.PROVEN_CANONICAL
        || verdict == WildcardBindingResolution.Verdict.UNPROVABLE;
  }

  // #264: declaresQueryType/inheritedQueryMemberType were deleted with
  // the hand-rolled wildcard arm (the ladder's rungs 2/4 replace them;
  // UnusedPrivateMethod confirmed the orphaning at the lint gate).

  /**
   * Checks for a bare, APPLIED @Query spelling — not qualified, not a
   * lookalike name (`@Query$Other` never inner-matches: the R7-11
   * identifier boundary), and not a value nested inside another
   * annotation's arguments (the R7-8 applied-position check —
   * `@Carrier(@Query(...))` is not a query override).
   */
  private static boolean bareQuerySpelling(String block) {
    String cleaned = stripComments(maskStringLiterals(block == null ? "" : block));
    for (SourceMetadataScannerState.AnnotationOccurrence occurrence
        : SourceMetadataScanner.annotationOccurrences(cleaned, "Query")) {
      if (!SourceMetadataScanner.annotationType(occurrence.source()).equals("Query")) {
        continue;
      }
      if (SourceMetadataScannerTextLayer09.appliedToEnd(cleaned, occurrence)) {
        return true;
      }
    }
    return false;
  }
}
