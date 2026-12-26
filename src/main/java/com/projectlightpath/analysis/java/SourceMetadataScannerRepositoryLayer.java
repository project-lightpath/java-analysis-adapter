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
   * The repository methods whose bare {@code @Query} admission was
   * ESCAPE-declined: one of queryAnnotated's escape arms fired (the
   * same-package sibling, the extended interface's file, or the
   * repository itself is escape-bearing), so the admission (imports,
   * shadows) is unprovable. Such a method must not receive a
   * DEFINITE default or a query-backed/derived backing — the
   * delegation abstains instead (the escape-consequence channel;
   * closure: #403). A method whose decline is a VISIBLE javac-truth
   * namesake is NOT in this set (its default backing is correct).
   */
  Set<String> queryAdmissionEscapeDeclinedIdentities(SourceFile file) {
    // The escape arms queryAnnotated itself consults: the same-package
    // sibling arm (a file is its own candidate, so this covers the
    // requesting file too), the super-file arm, and the wildcard-arm
    // requesting-file guard. The identity keys come from the ACTUAL
    // springRepositoryMethods rows (never re-derived here — the
    // redeclaration interaction with an escape-declined @Query flips
    // the row set, so any local mirror diverges).
    boolean siblingEscape = files().stream()
        .filter(candidate -> candidate.packageName().equals(file.packageName()))
        .anyMatch(candidate -> MintArbitrationImportGuards.unicodeEscapePresent(
            (SourceMetadataScanner) this, candidate));
    boolean superFileEscape = superFileEscapePresent(file);
    boolean requestingEscape = MintArbitrationImportGuards.unicodeEscapePresent(
        (SourceMetadataScanner) this, file);
    if (!siblingEscape && !superFileEscape && !requestingEscape) {
      return Set.of();
    }
    Set<String> result = new LinkedHashSet<>();
    Map<String, MethodInfo> methodsByName = new LinkedHashMap<>();
    Map<String, MethodInfo> methodsBySignature = new LinkedHashMap<>();
    for (MethodInfo method : methods(file)) {
      if (!typeContaining(file, declarationStart(file, method.start())).equals(file.typeName())
          || !abstractInstanceRepositoryMethod(method)) {
        continue;
      }
      methodsByName.putIfAbsent(method.name(), method);
      methodsBySignature.putIfAbsent(repositoryMethodSignature(file, method), method);
    }
    String masked = SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
    boolean onDemandQueryImportPresent = false;
    for (String canonical : SourceMetadataScannerState.SPRING_DATA_QUERY_ANNOTATIONS) {
      String packageName = canonical.substring(0, canonical.lastIndexOf('.'));
      if (masked.contains("import " + packageName + ".*;")) {
        onDemandQueryImportPresent = true;
        break;
      }
    }
    // On an escape-bearing REQUESTING file the raw import check is
    // itself undecidable (an escape-spelled on-demand import is
    // invisible), so the gate below would wrongly exclude the method;
    // the escape-declined abstention stands for the whole file
    // instead. Closure: #403.
    if (requestingEscape) {
      onDemandQueryImportPresent = true;
    }
    for (SourceMetadataScannerState.RepositoryMethod row : springRepositoryMethods(file)) {
      if (escapeDeclinedAdmitsRow(file, methodsByName, methodsBySignature,
              row, onDemandQueryImportPresent, requestingEscape)) {
        result.add(row.identity());
      }
    }
    return result;
  }

  /**
   * The per-method membership filter of
   * {@link #queryAdmissionEscapeDeclinedIdentities} (the extracted
   * row-scan predicate; behavior-identical, the PMD placement).
   */
  private boolean escapeDeclinedAdmitsRow(
      SourceFile file, Map<String, MethodInfo> methodsByName,
      Map<String, MethodInfo> methodsBySignature,
      SourceMetadataScannerState.RepositoryMethod row,
      boolean onDemandQueryImportPresent, boolean requestingEscape) {
    MethodInfo method = row.guaranteed()
        ? methodsByName.get(row.name())
        : methodsBySignature.get(row.identity());
    if (method == null) {
      return false;
    }
    // A QUALIFIED canonical @Query spelling on an escape-bearing file
    // declines through the canonical arm's root-shadow consult (the
    // QCR escape arm fires for any escape file) — the same
    // escape-decline class as the bare-spelling arms. Closure: #403.
    boolean qualifiedCanonicalDeclined =
        requestingEscape
            && SourceMetadataScannerState.SPRING_DATA_QUERY_ANNOTATIONS.stream()
                .anyMatch(canonical -> method.annotationBlock()
                    .contains("@" + canonical + "("));
    return (bareQuerySpelling(method.annotationBlock()) || qualifiedCanonicalDeclined)
        && !queryAnnotated(file, method)
        && (qualifiedCanonicalDeclined || onDemandQueryImportPresent)
        && !visibleNamesakeDeclinesAdmission(file, method, requestingEscape);
  }

  /**
   * Whether a VISIBLE namesake decline (not escape-triggered) rejected
   * the bare {@code @Query} admission: a single-type import of
   * another Query, a same-CU Query declaration, a visible same-package
   * top-level Query, or a visible super-file Query declaration. Such
   * declines are javac-truth — the default CRUD backing is the
   * correct answer for them.
   */
  private boolean visibleNamesakeDeclinesAdmission(
      SourceFile file, MethodInfo method, boolean requestingEscape) {
    // A same-CU Query declaration is decidable even on an escape
    // file (the declaration is IN the file, raw-visible). The other
    // three exclusions rest on import/same-package/super-file
    // PRECEDENCE that an inherited member type can overturn (JLS
    // 6.4.1/6.5.5.1) — undecidable on an escape-bearing REQUESTING
    // file (an escape-spelled extends clause is invisible to the raw
    // header scan), so they only exclude when the requesting file is
    // clean. Closure: #403.
    String masked = SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
    if (declaresQueryType(masked)) {
      return true;
    }
    if (requestingEscape) {
      return false;
    }
    if (!importedTypes("Query", file).isEmpty()) {
      return true;
    }
    boolean visibleSamePackageQuery = files().stream()
        .filter(candidate -> candidate.packageName().equals(file.packageName()))
        .anyMatch(candidate -> candidate.simpleTypeName().equals("Query"));
    if (visibleSamePackageQuery) {
      return true;
    }
    return visibleSuperFileDeclaresQuery(file);
  }

  /**
   * Whether an extended interface's file, when it is NOT
   * escape-bearing, declares a Query member type (the visible
   * javac-truth form of the super-file arm).
   */
  private boolean visibleSuperFileDeclaresQuery(SourceFile file) {
    for (String superType : extendedFragmentInterfaces(file)) {
      Optional<SourceFile> superFile = superFileOf(file, superType);
      if (superFile.isPresent()
          && !MintArbitrationImportGuards.unicodeEscapePresent(
              (SourceMetadataScanner) this, superFile.get())
          && declaresQueryType(
              SourceMetadataScannerFileExtracts.of(superFile.get()).literalMaskedSource())) {
        return true;
      }
    }
    return false;
  }

  /** The selected super-file of one extended interface (shared by both super-file arms). */
  private Optional<SourceFile> superFileOf(SourceFile file, String superType) {
    return files().stream()
        .filter(candidate -> candidate.typeName().equals(superType))
        .findFirst();
  }

  /**
   * Whether any extended interface's file is escape-bearing (the
   * super-file escape arm of the admission decline).
   */
  private boolean superFileEscapePresent(SourceFile file) {
    for (String superType : extendedFragmentInterfaces(file)) {
      Optional<SourceFile> superFile = superFileOf(file, superType);
      if (superFile.isPresent()
          && MintArbitrationImportGuards.unicodeEscapePresent(
              (SourceMetadataScanner) this, superFile.get())) {
        return true;
      }
    }
    return false;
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
    String masked = SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
    if (declaresQueryType(masked)) {
      return false;
    }
    // An escape-bearing same-package sibling can hide a Query
    // declaration the raw simpleTypeName comparison never sees (JLS
    // 3.3 decodes before tokens) — fail closed like the super-file arm
    // below. The REQUESTING file is escape-free in this shape, so the
    // requesting-file guard below cannot cover it. The arm's scope is
    // PACKAGE-WIDE by design: one escape-bearing sibling declines
    // bare-@Query admission for the whole package (the over-decline
    // direction; per-sibling narrowing rides #409).
    // A LITERAL identifier-ignorable in a sibling's package or type
    // name bypasses this arm (unicodeEscapePresent detects
    // backslash-u escapes only) — the ignorable-blind raw-lookup family, the
    // missed-shadow direction; closure: #409.
    // Closure: the filed follow-up #403.
    // Discriminating escape cells ride #419.
    boolean samePackageQuery = files().stream()
        .filter(candidate -> candidate.packageName().equals(file.packageName()))
        .anyMatch(candidate -> candidate.simpleTypeName().equals("Query")
            || MintArbitrationImportGuards.unicodeEscapePresent(
                (SourceMetadataScanner) this, candidate));
    if (samePackageQuery) {
      return false;
    }
    if (inheritedQueryMemberType(file)) {
      return false;
    }
    // An escape-bearing requesting file declines the wildcard
    // admission below: its escape-spelled imports and declarations are
    // invisible to the shadow checks above, so admitting could mint a
    // shadowed bare @Query as the canonical Spring Data annotation (a
    // false DEFINITE). The same-package arm above already declines
    // this file (a file is its own same-package candidate); this
    // second fail-close keeps the wildcard arm independently safe — it
    // never depends on the same-package arm's self-match (a
    // deliberate independent guard: today the same-package arm
    // already declines this file as its own candidate, so this arm
    // is redundant AT runtime — the independence is the point, the
    // same-package arm's reach can change without disarming this
    // fail-close). The runtime
    // instance is always the concrete scanner, so the cast is safe.
    // Closure: #403; discriminating escape cells ride #419.
    if (MintArbitrationImportGuards.unicodeEscapePresent(
        (SourceMetadataScanner) this, file)) {
      return false;
    }
    for (String canonical : SourceMetadataScannerState.SPRING_DATA_QUERY_ANNOTATIONS) {
      String packageName = canonical.substring(0, canonical.lastIndexOf('.'));
      if (masked.contains("import " + packageName + ".*;")) {
        return true;
      }
    }
    return false;
  }

  /**
   * Checks one masked compilation unit for any type declaration named
   * exactly Query. The trailing boundary is a Java-identifier
   * lookahead, not {@code \\b}: {@code $} is an identifier part (JLS
   * 3.8) but not a word character, so {@code \\b} wrongly matched
   * {@code Query$Other}; the lookahead rejects any name that merely
   * starts with Query, after consuming any trailing ignorable-or-
   * format run (javac probed folding a TRAILING {@code \u0001},
   * {@code \u200C}, and {@code \u00AD} — the declared name IS
   * Query in all three, javac's "should be declared in a file named
   * Query.java"; the JLS 3.8 identifier-part reading predicts the
   * opposite, the k198 divergence class; a FORMAT ignorable
   * MID-name stays distinct, k353u's premise). An identifier-ignorable control INSIDE the
   * declared name ({@code Que\u0001ry}, legal Java to javac) is
   * invisible to this raw scan — the pre-existing declaration-side
   * gap, a missed shadow; closure: #409. Two more pre-existing gaps
   * of the same raw scan, both decline-direction (fixture-probed at
   * base and at HEAD): a supplementary-plane identifier adjacent to
   * the name (the char-based lookahead fires where JLS 3.8's
   * codepoint semantics would not) and a Query declaration inside an
   * enum-constant body (scope-blind, JLS 6.3/8.9.1 — out of scope at
   * the interface's methods); closure: #409/#417.
   */
  private static boolean declaresQueryType(String maskedSource) {
    return java.util.regex.Pattern
        .compile("\\b(?:@?interface|class|enum|record)\\s+Query"
            + "[\\p{javaIdentifierIgnorable}\\u00AD]*(?![\\p{javaJavaIdentifierPart}])")
        .matcher(maskedSource).find();
  }

  /**
   * Checks whether an app-declared extended interface supplies Query as an
   * inherited member type (single level, per the AGENTS site-filter rule).
   */
  private boolean inheritedQueryMemberType(SourceFile file) {
    for (String superType : extendedFragmentInterfaces(file)) {
      Optional<SourceFile> superFile = superFileOf(file, superType);
      // An escape-spelled declaration in the EXTENDED interface is
      // invisible to the raw-view declaresQueryType scan below — fail
      // closed for an escape-bearing super file.
      // Closure: #403; discriminating escape cells ride #419.
      if (superFile.isPresent()
          && (MintArbitrationImportGuards.unicodeEscapePresent(
                  (SourceMetadataScanner) this, superFile.get())
              || declaresQueryType(
                  SourceMetadataScannerFileExtracts.of(superFile.get())
                      .literalMaskedSource()))) {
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
