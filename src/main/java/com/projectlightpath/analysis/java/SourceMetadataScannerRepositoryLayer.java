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
    if (!queryAdmissionEscapeReach(file)) {
      return Set.of();
    }
    boolean requestingEscape = RepositoryEscapeResolution
        .requestingEscapeBlind((SourceMetadataScanner) this, file);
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
  private boolean queryEscapePresentSomewhere(SourceFile file) {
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
    if (bareQuerySpelling(block)) {
      return true;
    }
    return carriesQualifiedCanonicalOccurrence(
        block, "Query", SourceMetadataScannerState.SPRING_DATA_QUERY_ANNOTATIONS);
  }

  /** Matches only the canonical Spring Data query annotation, not lookalikes. */
  boolean queryAnnotated(SourceFile file, MethodInfo method) {
    String owner = typeContaining(
        file, declarationStart(file, method.start()));
    List<AnnotationOccurrence> retainedQueryOccurrences =
        canonicalAnnotationOccurrences(
            // A METHOD ANNOTATION BLOCK — BODY scope. The runtime
            // instance is always the concrete scanner (the layer
            // chain has no other instantiation) — the cast is safe.
            (SourceMetadataScanner) this, InheritedShadowScope.BODY,
            file, owner,
            method.annotationBlock(), "Query",
            SourceMetadataScannerState.SPRING_DATA_QUERY_ANNOTATIONS, false);
    if (!retainedQueryOccurrences.isEmpty()) {
      // the lift is EARNED — a raw
      // @Query occurrence with no javac-parsed backing (escape-formed
      // comment text) never admits; a live occurrence is
      // parse-backed and stands.
      if (queryOccurrenceUnbacked(file, method, owner)) {
        return false;
      }
      // The consult's decoded-shadow veto: an escape-spelled
      // same-CU/enclosing member, same-package top-level, or
      // inherited-member Query namesake the raw occurrence walk
      // cannot see OWNS the visible spelling — the admission declines
      // as a PROVEN namesake shadow (the visible-namesake path's own
      // downstream: the plain CRUD backing, no escape marker).
      // the veto blanks ONLY the
      // BARE occurrence — a retained QUALIFIED canonical occurrence
      // stands on its own (the K196/K222 per-occurrence discipline:
      // never a whole-window veto).
      // FAIL-CLOSED on unlifted files (the shared fold's blind-
      // sibling terms), never inert — an unprovable namesake set
      // declines, and the reach's own terms carry the abstention.
      if (queryEscapePresentSomewhere(file)
          && bareQuerySpelling(method.annotationBlock())
          && RepositoryEscapeResolution.decodedQueryNamesakeShadow(
              (SourceMetadataScanner) this, file, owner, "Query")) {
        return retainedQueryOccurrences.stream()
            .anyMatch(occurrence -> !annotationType(occurrence.source())
                .equals("Query"));
      }
      return true;
    }
    // (The fold's arms are ordered cheap-first: the raw stream
    // terms scan per method, the package-wide decoded probe is
    // memoized per (scanner, file, name) under the fileScoped key
    // and computes only when the raw terms all miss.)
    // A bare @Query spelling can also be canonically supplied by an
    // on-demand import of the annotation's package — the weakest
    // declaration form (JLS 6.4.1). Every stronger declaration of a Query
    // type shadows it and must reject: a single-type import, a same-package
    // type, a type declared in the same compilation unit, or an inherited
    // member type of an app-declared extended interface.
    if (!bareQuerySpelling(method.annotationBlock())) {
      // The consult's decoded occurrence arm: an escape-spelled
      // @Query the raw probes cannot see resolves through the
      // mirror's rendered annotation names (the :139-146 fabrication
      // shape) — the matched member's canonical Spring Query
      // annotation admits; a decoded LOCAL Query or none keeps the
      // plain path. The SAME escape gate as the sibling veto arm: on
      // an escape-free package the raw probes answer and the decoded
      // admit stays inert. An overloaded member's ambiguous
      // annotation assignment FAILS the reach's correspondence —
      // the abstention carries (the plain path never mints over an
      // unassignable annotation).
      return queryEscapePresentSomewhere(file)
          && RepositoryEscapeResolution.decodedOccurrenceAnnotated(
              (SourceMetadataScanner) this, file,
              method.name(),
              SourceMetadataScannerState.SPRING_DATA_QUERY_ANNOTATIONS);
    }
    if (!importedTypes("Query", file).isEmpty()) {
      return false;
    }
    // The sentinel-decline: a FOLDED malformed import's shadowing name
    // is unrecoverable, so the bare @Query's binding is unprovable —
    // per-file, never scan-global. The raw lane: a coverage-failed
    // unit's sentinel is invisible to the covered-facts gate, so the
    // raw index is consulted when the covered list is absent.
    if (SourceMetadataScannerFileExtracts.importSentinelPresent(file)
        || rawIndexSentinelPresent(file)) {
      return false;
    }
    String masked = SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
    if (declaresQueryType(masked)) {
      return false;
    }
    // An escape-blind same-package sibling can hide a Query
    // declaration the raw simpleTypeName comparison never sees (JLS
    // 3.3 decodes before tokens) — fail closed like the super-file arm
    // below. The REQUESTING file rides the FACTS-GATED blindness (the
    // arm-parity drift rule: the abstention reach and this admission
    // consult the same view — an import-position escape is
    // javac-grounded and blinds neither), excluded from the sibling
    // scan below; its own Query declaration is already declined by
    // the declaresQueryType arm above. The arm's scope is
    // PACKAGE-WIDE by design: one escape-bearing sibling declines
    // bare-@Query admission for the whole package (the over-decline
    // direction; per-sibling narrowing is future work).
    boolean samePackageQuery = RepositoryEscapeResolution
        .requestingEscapeBlind((SourceMetadataScanner) this, file)
        || RepositoryEscapeResolution.samePackageQueryShadow(
            (SourceMetadataScanner) this, file, "Query");
    if (samePackageQuery) {
      return false;
    }
    if (inheritedQueryMemberType(file)) {
      return false;
    }
    // An escape-blind requesting file declines the wildcard
    // admission below: its escape-spelled imports and declarations are
    // invisible to the shadow checks above, so admitting could mint a
    // shadowed bare @Query as the canonical Spring Data annotation (a
    // false DEFINITE). The blindness is FACTS-GATED (the same
    // predicate the abstention reach rides — the arm-parity drift
    // rule: an import-position escape is javac-grounded and the
    // admission's own view must not diverge from the abstention's, or
    // a declined spelling would lose its abstention and mint a
    // DEFINITE default); annotation-position escapes keep the
    // blanket blindness. Runtime-redundant with the same-package arm
    // above when the requesting file's own escape opened the gate —
    // NOT redundant when only a sibling's escape did (the arm's
    // per-deciding-file terms then skip the requesting file, and
    // this own-requesting fail-close is the only guard on it): kept
    // as a DELIBERATE independent guard. The runtime instance is
    // always the concrete scanner, so the cast is safe.
    if (RepositoryEscapeResolution.ownRequestingDecline(
        (SourceMetadataScanner) this, file, "Query")) {
      return false;
    }
    // A single-static import of a member annotation named Query binds
    // the bare spelling ABOVE the on-demand import (JLS 6.4.1) -
    // importedTypes cannot see static imports, so without this
    // consult the wildcard admit would treat the foreign member
    // annotation as Spring's (a false query classification). The
    // consult is the BINDING-lane form (a member FIELD named Query
    // never binds the type context, JLS 6.5.2 - the field-only
    // control); the fileScoped memo wraps the per-method call.
    if (MintArbitrationImportGuards.fileScoped(
        (SourceMetadataScanner) this, file, "Query", "staticQueryShadow",
        () -> MintArbitration.staticImportShadowsSimpleName(
            (SourceMetadataScanner) this, file, "Query"))) {
      return false;
    }
    for (String canonical : SourceMetadataScannerState.SPRING_DATA_QUERY_ANNOTATIONS) {
      String packageName = canonical.substring(0, canonical.lastIndexOf('.'));
      if (queryPackageImported(packageName, masked, file)) {
        // the wildcard TAIL admit is
        // EARNED too — a ghost bare @Query occurrence (escape-formed
        // comment text with only the wildcard supply) never admits;
        // the live occurrence is parse-backed and stands.
        return !queryOccurrenceUnbacked(file, method, owner);
      }
    }
    return false;
  }

  /**
   * TRUE when the requesting
   * file's facts-gated escape lane is open and the method's raw
   * @Query occurrence has no javac-parsed backing (escape-formed
   * comment text) — the ghost guard, member-anchored (the
   * exactly-one mirror member's parsed annotations must cover the
   * raw simple-occurrence count; ambiguity or absence declines).
   * Fires only on the escape lane; escape-free files (no ghosts
   * possible) never consult it.
   */
  private boolean queryOccurrenceUnbacked(
      SourceFile file, MethodInfo method, String owner) {
    if (!MintArbitrationImportGuards.unicodeEscapeOutsideImports(
            (SourceMetadataScanner) this, file)) {
      return false;
    }
    int rawCount = (int) annotationOccurrences(
            method.annotationBlock(), "Query").stream()
        .filter(occurrence -> annotationType(occurrence.source())
            .equals("Query"))
        .count();
    return !EscapeResolutionConsult
        .parsedAnnotationBacksOccurrenceMemoized(
            (SourceMetadataScanner) this, file, owner,
            method.name(), "Query", rawCount);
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
   * Facts-first: the canonical on-demand membership reads the
   * ImportFacts (whitespace spellings exact); the masked-contains
   * probe stays the degradation lane, byte-identical.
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

  /**
   * Checks one masked compilation unit for any type declaration named
   * exactly Query. The trailing boundary is a Java-identifier
   * lookahead, not {@code \\b}: {@code $} is an identifier part (JLS
   * 3.8) but not a word character, so {@code \\b} wrongly matched
   * {@code Query$Other}; the lookahead rejects any name that merely
   * starts with Query. Trailing identifier-ignorable characters fold
   * into the declared name before the boundary check (javac-probed
   * folding a TRAILING {@code \u0001}, {@code \u200C}, and
   * {@code \u00AD} — the declared name IS Query in all three;
   * re-probed decisively twice: {@code javac} on {@code public class
   * Query<SOH>} in Other.java reports "class Query is public,
   * should be declared in a file named Query.java" with no SOH byte
   * in the reported name, AND a reference {@code Use { Query q; }}
   * resolves cleanly against the {@code Query<SOH>} declaration —
   * under the distinct-name reading both probes fail; a LEADING raw
   * ignorable is rejected outright, probed
   * "illegal character: '\u0001'"; a FORMAT ignorable MID-name is
   * DROPPED from the declared name like every ignorable (the
   * boundary-probe correction: `class ja\u200CaB` declares the name
   * "jaaB", probed). An
   * identifier-ignorable control INSIDE the
   * declared name ({@code Que\u0001ry}, legal Java to javac) is
   * invisible to this raw scan — the pre-existing declaration-side
   * gap, a missed shadow. Two more pre-existing gaps
   * of the same raw scan, both decline-direction (fixture-probed at
   * base and at HEAD): a supplementary-plane identifier adjacent to
   * the name (the char-based lookahead fires where JLS 3.8's
   * codepoint semantics would not) and a Query declaration inside an
   * enum-constant body (scope-blind, JLS 6.3/8.9.1 — out of scope at
   * the interface's methods).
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
      Optional<SourceFile> superFile = files().stream()
          .filter(candidate -> candidate.typeName().equals(superType))
          .findFirst();
      // The per-super decision (the consult's per-deciding-file fold)
      // lives in RepositoryEscapeResolution; the raw scan is a pure
      // predicate, so its eager argument is behavior-identical.
      if (superFile.isPresent()
          && RepositoryEscapeResolution.superFileQueryShadow(
              (SourceMetadataScanner) this, superFile.get(), superType,
              declaresQueryType(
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
