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

  /**
   * Returns the identities of repository methods whose {@code @Query}
   * admission was escape-declined: the wildcard admit's shadow checks
   * read the raw masked view and are blind on the degradation lane and
   * for escapes OUTSIDE import territory (the requesting file, a same-package sibling, or
   * an extended interface — the same reach the admission's escape arms
   * consult), so the method's execution route — the annotated query or
   * the derived/default one — is unprovable. Declared rows key by
   * signature when a visible Query spelling was declined; a guaranteed
   * slot keys by name when a contract-arity redeclaration exists. On
   * an escape-bearing REQUESTING file the row's own annotation surface
   * is unprovable (an escape-spelled {@code @Query} is invisible to
   * every raw probe, probed: an escape-spelled
   * {@code @Quer\u0079} redeclaration left a DEFINITE default backing
   * before this arm), so every declared row and every redeclared slot
   * abstains without any visible spelling — the REQUESTING file's
   * term is FACTS-GATED (an import-position escape is javac-grounded
   * on facts-bearing files and never opens the arm; see the
   * escape-blindness guard's javadoc); on an escape-free file
   * (only the sibling/super reach escapes) the surface is provable and
   * only a DECLINED visible spelling abstains — an admitted @Query
   * overrides its slot through queryOverriddenGuaranteedNames and
   * never enters this set. Consumers abstain; never a default backing.
   */
  Set<String> queryAdmissionEscapeDeclinedIdentities(SourceFile file) {
    boolean requestingEscape = RepositoryEscapeResolution
        .requestingEscapeBlind((SourceMetadataScanner) this, file);
    if (!queryAdmissionEscapeReach(file)) {
      return unprovablyDeclinedQueryIdentities(file, requestingEscape);
    }
    Set<String> guaranteedNames = springRepositoryMethods(file).stream()
        .filter(RepositoryMethod::guaranteed)
        .map(RepositoryMethod::name)
        .collect(Collectors.toCollection(LinkedHashSet::new));
    Set<String> result = new LinkedHashSet<>();
    for (MethodInfo method : methods(file)) {
      if (!typeContaining(file, declarationStart(file, method.start())).equals(file.typeName())
          || !abstractInstanceRepositoryMethod(method)) {
        continue;
      }
      int parameterCount = parameters(method.parameters()).size();
      boolean declinedSpelling = !queryAnnotated(file, method)
          && carriesQuerySpelling(method.annotationBlock());
      if (requestingEscape || declinedSpelling) {
        result.add(repositoryMethodSignature(file, method));
      }
      if (guaranteedNames.contains(method.name())
          && SourceMetadataScannerState
              .springDataContractMethodArities(method.name()).contains(parameterCount)
          && (requestingEscape || declinedSpelling)) {
        result.add(method.name());
      }
    }
    return result;
  }

  /**
   * The arm-parity abstention: a LIFTED, correspondence-
   * matched file whose reach is CLOSED still keeps the abstention for
   * a bare {@code @Query} spelling the admission declined through the
   * veto's UNPROVABLE class — the file-scoped parent-spelling term
   * fires on UNRELATED escaped headers, and a DEFINITE plain-CRUD
   * default over the declined binding fabricates. The discrimination:
   * a DECODED PROVEN namesake decline is NOT here (its plain-CRUD
   * DEFINITE is the javac-truth downstream — the visible-namesake
   * parents' observable); a GHOST-guard decline is NOT here either
   * (the ghost is javac comment text — no real annotation — the
   * plain-CRUD backing is correct). Only the unprovable veto class
   * arms the abstention.
   */
  private Set<String> unprovablyDeclinedQueryIdentities(
      SourceFile file, boolean requestingEscape) {
    if (requestingEscape) {
      // Unreachable (the reach would be open) — the guard for the
      // invariant, never a behavior lane.
      return Set.of();
    }
    Set<String> guaranteedNames = springRepositoryMethods(file).stream()
        .filter(RepositoryMethod::guaranteed)
        .map(RepositoryMethod::name)
        .collect(Collectors.toCollection(LinkedHashSet::new));
    Set<String> result = new LinkedHashSet<>();
    for (MethodInfo method : methods(file)) {
      if (!typeContaining(file, declarationStart(file, method.start())).equals(file.typeName())
          || !abstractInstanceRepositoryMethod(method)) {
        continue;
      }
      String owner = typeContaining(file, declarationStart(file, method.start()));
      // The escape-lane gate mirrors the real veto's own (the admission
      // consults the veto only when the lane is open) — without it the
      // recomputation would abstain escape-free visible-namesake
      // declines whose plain-CRUD DEFINITE is javac-truth. The
      // RETAINED-SET gate mirrors it too: the veto fires only inside
      // the retained first arm — a sentinel-declined or unsupplied
      // bare spelling never reaches it (the plain path owns those
      // declines; their plain-CRUD DEFINITE is the pinned behavior).
      boolean escapeLaneOpen = queryEscapePresentSomewhere(file);
      boolean retainedNonEmpty = !canonicalAnnotationOccurrences(
          (SourceMetadataScanner) this, InheritedShadowScope.BODY, file,
          owner, method.annotationBlock(), "Query",
          SourceMetadataScannerState.SPRING_DATA_QUERY_ANNOTATIONS, false)
          .isEmpty();
      boolean ghostDeclined = !escapeLaneOpen
          || RepositoryEscapeResolution
              .queryOccurrenceUnbacked((SourceMetadataScanner) this, file, method, owner);
      boolean unprovablyDeclined = escapeLaneOpen
          && retainedNonEmpty
          && !ghostDeclined
          && RepositoryEscapeResolution.bareQuerySpelling(method.annotationBlock())
          && !queryAnnotated(file, method)
          && RepositoryEscapeResolution.decodedQueryNamesakeShadow(
              (SourceMetadataScanner) this, file, owner, "Query",
              RepositoryEscapeResolution.canonicalQueryImportBound(
                  (SourceMetadataScanner) this, file))
          && !RepositoryEscapeResolution.decodedProvenQueryNamesakeShadow(
              (SourceMetadataScanner) this, file, owner,
              RepositoryEscapeResolution.canonicalQueryImportBound(
                  (SourceMetadataScanner) this, file));
      if (!unprovablyDeclined) {
        continue;
      }
      int parameterCount = parameters(method.parameters()).size();
      result.add(repositoryMethodSignature(file, method));
      if (guaranteedNames.contains(method.name())
          && SourceMetadataScannerState
              .springDataContractMethodArities(method.name()).contains(parameterCount)) {
        result.add(method.name());
      }
    }
    return result;
  }

  /**
   * The reach of the {@code @Query} admission decline: a requesting
   * file whose escapes sit OUTSIDE its import statements (the
   * facts-gated blindness — import-position escapes are javac-grounded
   * there and never open the reach; the requesting file is handled by
   * this term and excluded from the sibling scan below), a
   * same-package sibling, an extended interface's file, OR a
   * single-static import of a member named Query whose holder does
   * not resolve in scan (the binding unprovable with NO escape
   * anywhere). The NAMESAKE arms' own scope is unchanged: a visible
   * namesake decline with no reach term open keeps its definite
   * default backing (the javac-truth namesake declines are not this
   * reach's business).
   */
  private boolean queryAdmissionEscapeReach(SourceFile file) {
    // The consult's CLOSURE RULE: a LIFTED deciding file CLOSES
    // its reach term — the terms consult the GATE ONLY, never decoded
    // views; the abstention never fires over a lifted, probe-matched
    // file, and the decoded answers live ONLY in the admission's arms
    // (queryAnnotated). The requesting term closes on lift ONLY when
    // the member correspondence holds (every raw method matches
    // exactly one mirror member and the counts agree — the annotation
    // surfaces are provable); on ANY ambiguity the term keeps its
    // raw decline open (ambiguity = unprovable surface = the
    // abstention, never a DEFINITE default backing).
    if (RepositoryEscapeResolution.requestingEscapeBlind(
            (SourceMetadataScanner) this, file)) {
      return true;
    }
    // A single-static import of a member named Query whose holder does
    // not resolve in scan leaves the bare @Query's binding unprovable
    // (the member could be a type shadowing the wildcard or a field
    // beside it) - the reach opens with NO escape anywhere, so the
    // declined spelling abstains instead of minting a definite
    // default. The PROVEN type form keeps the reach closed (the
    // default backing is javac-truth); the field form admits.
    if (MintArbitration.staticImportRootUnresolved(
        (SourceMetadataScanner) this, file, "Query")) {
      return true;
    }
    // The consult, per-deciding-file: a LIFTED sibling's term
    // CLOSES (its decoded view feeds the admission's same-package
    // arm instead — the closure rule); an unlifted sibling keeps
    // the raw decline.
    if (RepositoryEscapeResolution.unliftedEscapeSiblingPresent(
            (SourceMetadataScanner) this, file)) {
      return true;
    }
    for (String superType : extendedFragmentInterfaces(file)) {
      Optional<SourceFile> superFile = files().stream()
          .filter(candidate -> candidate.typeName().equals(superType))
          .findFirst();
      // The same per-deciding-file closure for the SUPER file.
      if (superFile.isPresent()
          && RepositoryEscapeResolution.unliftedEscapePresent(
              (SourceMetadataScanner) this, superFile.get())) {
        return true;
      }
    }
    return false;
  }

  /**
   * TRUE when the decoded-veto's escape lane is open: the requesting
   * file, or some same-package sibling or extended interface's file,
   * carries a raw eligible escape — on an ESCAPE-FREE package the raw
   * arms see every declaration and the decoded veto must stay inert
   * (the ensemble finding: the ungated veto over-declined
   * escape-free mirror-clean files whose decoded views see
   * raw-unreachable namesakes, e.g. member types of local classes —
   * an over-veto class the escape gate forecloses).
   */
  boolean queryEscapePresentSomewhere(SourceFile file) {
    if (MintArbitrationImportGuards.unicodeEscapePresent(
            (SourceMetadataScanner) this, file)) {
      return true;
    }
    if (RepositoryEscapeResolution.escapeSiblingPresent(
            (SourceMetadataScanner) this, file)) {
      return true;
    }
    for (String superType : extendedFragmentInterfaces(file)) {
      java.util.Optional<SourceFile> superFile = files().stream()
          .filter(candidate -> candidate.typeName().equals(superType))
          .findFirst();
      if (superFile.isPresent()
          && MintArbitrationImportGuards.unicodeEscapePresent(
              (SourceMetadataScanner) this, superFile.get())) {
        return true;
      }
    }
    return false;
  }

  /**
   * Whether the block carries a Spring Data {@code @Query} spelling —
   * bare or qualified canonical — the abstention set's occurrence
   * probe. The shared occurrence matcher masks string literals, so
   * literal text never counts.
   */
  private static boolean carriesQuerySpelling(String block) {
    if (RepositoryEscapeResolution.bareQuerySpelling(block)) {
      return true;
    }
    return carriesQualifiedCanonicalOccurrence(
        block, "Query", SourceMetadataScannerState.SPRING_DATA_QUERY_ANNOTATIONS);
  }

  /** Matches only the canonical Spring Data query annotation, not lookalikes. */
  boolean queryAnnotated(SourceFile file, MethodInfo method) {
    // The admission decision lives in the repository helper (the lint
    // budget's move); this delegate preserves the established call
    // seam. The runtime instance is always the concrete scanner, so
    // the cast is safe.
    return RepositoryEscapeResolution.queryAnnotated(
        (SourceMetadataScanner) this, file, method);
  }

  /**
   * Checks whether an app-declared extended interface supplies Query as an
   * inherited member type (single level, per the AGENTS site-filter rule).
   */
  boolean inheritedQueryMemberType(SourceFile file) {
    for (String superType : extendedFragmentInterfaces(file)) {
      Optional<SourceFile> superFile = files().stream()
          .filter(candidate -> candidate.typeName().equals(superType))
          .findFirst();
      // The per-super decision (the consult's per-deciding-file fold)
      // lives in RepositoryEscapeResolution; the raw scan is a pure
      // predicate, so its eager argument is behavior-identical.
      if (superFile.isPresent()
          && RepositoryEscapeResolution.superFileQueryShadow(
              (SourceMetadataScanner) this, superFile.get(), superType,
              RepositoryEscapeResolution.declaresQueryType(
                  SourceMetadataScannerFileExtracts.of(superFile.get())
                      .literalMaskedSource()))) {
        return true;
      }
    }
    return false;
  }

  /** Checks for a bare @Query spelling (not a qualified or lookalike name). */
  // The RED visibility stub stays as the test seam (the bare-spelling
  // cells pin the arm through it); the decision lives in the
  // repository helper.
  static boolean bareQuerySpelling(String block) {
    return RepositoryEscapeResolution.bareQuerySpelling(block);
  }
}
