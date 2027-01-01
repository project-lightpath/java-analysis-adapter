package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Responsibility layer for the source-backed Java metadata scanner. */
abstract class SourceMetadataScannerTextLayer17 extends SourceMetadataScannerTextLayer16 {

  SourceMetadataScannerTextLayer17(AnalysisContext context) {
    super(context);
  }



  /** Classifies a source bean using the bounded framework stereotype subset. */
static String beanKind(
      SourceFile file, String block, AnalysisContext.Framework framework) {
    if (framework == AnalysisContext.Framework.QUARKUS) {
      for (String annotation : QUARKUS_KIND_ANNOTATIONS) {
        if (hasAnnotation(block, annotation)) {
          return annotation;
        }
      }
    }
    for (String annotation : SPRING_KIND_ANNOTATIONS) {
      if (canonicalSpringAnnotation(file, block, annotation)) {
        return annotation;
      }
    }
    return "repository_interface";
  }

  /**
   * The kind precedence loop's Spring name set, shared by the consult
   * and its decline probe (one list - the probe can never consult a
   * name the loop does not). The SOURCE-annotation lists in
   * {@code sourceAnnotations} keep their own inline copies - a
   * different question (registration spellings, not kind precedence),
   * unchanged by the kind channel.
   */
  static final List<String> SPRING_KIND_ANNOTATIONS = List.of(
      "Service", "Component", "Repository", "Configuration", "Controller", "RestController", "Named");

  /**
   * The kind consult's Quarkus early-return list, shared by the
   * consult and its decline probe (the probe stays silent whenever
   * the consult answered before the Spring loop ran).
   */
  static final List<String> QUARKUS_KIND_ANNOTATIONS = List.of(
      "ApplicationScoped", "RequestScoped", "SessionScoped", "ConversationScoped",
      "Dependent", "Singleton", "Named", "Stereotype");

  /**
   * The beanKind consult's escape decline: the class block carries a
   * QUALIFIED CANONICAL spelling of a kind name on an escape-bearing
   * file, so the consult's filtered precedence loop answered from a
   * view that silently dropped it - the surviving kind is the
   * fallback spelling's answer, not the precedence answer. The probe
   * mirrors the qualifier seam's escape conjunct: the BLANKET
   * unicodeEscapePresent detector (it also fires on import-position
   * escapes where the consult admits - the inherited over-decline),
   * with the textual occurrence as the admitting answer (a kind has
   * no value to consult). DELIBERATELY COARSER than a
   * would-the-answer-differ probe: the decline fires even when the
   * dropped spelling could not have changed the precedence answer
   * (its simple spelling also admitted, or it ranks below the
   * answering name) - the consult was blind, and the probe does not
   * re-derive precedence from the same blind view it is declining.
   * The candidate keeps its fallback kind and carries this evidence;
   * the matched fact caps at UNRESOLVED.
   */
  static JavacAbstentionEvidence kindAbstention(
      SourceFile file, String block, AnalysisContext.Framework framework) {
    if (framework == AnalysisContext.Framework.QUARKUS
        && QUARKUS_KIND_ANNOTATIONS.stream()
            .anyMatch(annotation -> hasAnnotation(block, annotation))) {
      return JavacAbstentionEvidence.NONE;
    }
    if (!MintArbitrationImportGuards.unicodeEscapePresent(null, file)) {
      return JavacAbstentionEvidence.NONE;
    }
    boolean declined = SPRING_KIND_ANNOTATIONS.stream().anyMatch(name ->
        carriesQualifiedCanonicalOccurrence(
            block, name, canonicalSpringAnnotationTypes(name)));
    return declined
        ? new JavacAbstentionEvidence(
            "kind_mirror_unattributed", file.typeName(), List.of())
        : JavacAbstentionEvidence.NONE;
  }

  /** Returns source annotation spellings that establish one candidate's registration. */
  List<String> sourceAnnotations(BeanCandidate candidate, AnalysisContext.Framework framework) {
    if (candidate.producer()) {
      String producerParameters = candidate.producerParameters() == null
          ? ""
          : candidate.producerParameters().replaceAll("\\s+", " ").trim();
      String block = methods(candidate.file()).stream()
          .filter(method -> method.name().equals(candidate.producerMethod())
              && method.parameters().replaceAll("\\s+", " ").trim().equals(producerParameters))
          .map(MethodInfo::annotationBlock)
          .findFirst()
          .orElse("");
      return framework == AnalysisContext.Framework.QUARKUS
          ? annotationSources(block, List.of("Produces"))
          : canonicalAnnotationSources(candidate.file(), block, List.of("Bean"));
    }
    List<String> names = framework == AnalysisContext.Framework.QUARKUS
        ? List.of("ApplicationScoped", "RequestScoped", "SessionScoped", "ConversationScoped",
            "Dependent", "Singleton", "Named", "Stereotype")
        : List.of("Service", "Component", "Repository", "Configuration", "Controller",
            "RestController", "Named");
    return framework == AnalysisContext.Framework.QUARKUS
        ? annotationSources(candidate.file().classAnnotationBlock(), names)
        : canonicalAnnotationSources(candidate.file(), candidate.file().classAnnotationBlock(), names);
  }

  /** Returns source advisor or scope annotations that establish one proxy target. */
  List<String> sourceAnnotations(ProxyTarget target, AnalysisContext.Framework framework) {
    List<String> names = framework == AnalysisContext.Framework.QUARKUS
        ? List.of("ApplicationScoped", "RequestScoped", "SessionScoped", "ConversationScoped",
            "Dependent", "Singleton", "Named", "Stereotype")
        : List.of("Transactional", "Async", "Cacheable", "CachePut", "CacheEvict",
            "PreAuthorize", "PostAuthorize", "Secured", "RolesAllowed", "Retryable",
            "CircuitBreaker", "Validated", "TransactionalEventListener");
    List<String> result = framework == AnalysisContext.Framework.QUARKUS
        ? new ArrayList<>(annotationSources(target.file().classAnnotationBlock(), names))
        : new ArrayList<>(canonicalAnnotationSources(
            target.file(), target.file().classAnnotationBlock(), names));
    if (framework == AnalysisContext.Framework.QUARKUS) {
      result.addAll(annotationSources(target.method().annotationBlock(), names));
    } else {
      result.addAll(canonicalAnnotationSources(
          target.file(), target.method().annotationBlock(), names));
    }
    return List.copyOf(new LinkedHashSet<>(result));
  }

static List<String> values(String block, String annotation, String attribute) {
    return values(annotationArguments(block, annotation), attribute);
  }

  /** Extracts values only from canonically resolved Spring route annotations. */
static List<String> values(
      SourceFile file, String block, String annotation, String attribute) {
    return values(annotationArguments(file, block, annotation), attribute);
  }



  /** Returns fully qualified source owners, including nested declarations. */
  Set<String> declaredTypeNames() {
    if (declaredTypeNames != null) {
      return declaredTypeNames;
    }
    Set<String> result = new LinkedHashSet<>();
    for (SourceFile file : files()) {
      for (TypeInfo type : typeDeclarations(file)) {
        result.add(typeContaining(file, type.start()));
      }
    }
    declaredTypeNames = Set.copyOf(result);
    return declaredTypeNames;
  }

  /** Returns whether a source class declares an interface implementation contract. */
  boolean implementsInterface(String typeName) {
    for (SourceFile file : files()) {
      for (TypeInfo type : typeDeclarations(file)) {
        if (!typeContaining(file, type.start()).equals(typeName) || !type.kind().equals("class")) {
          continue;
        }
        String source = SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
        int opening = typeBodyOpening(source, type.start());
        if (opening >= 0 && Pattern.compile("\\bimplements\\b")
            .matcher(source.substring(type.start(), opening)).find()) {
          return true;
        }
      }
    }
    return false;
  }

  Optional<TypeInfo> declaredType(String typeName) {
    return sourceFile(typeName).flatMap(file -> typeDeclarations(file).stream()
        .filter(type -> typeContaining(file, type.start()).equals(typeName))
        .findFirst());
  }

static boolean isInterfaceType(SourceFile file, String owner) {
    return typeDeclarations(file).stream()
        .filter(type -> typeContaining(file, type.start()).equals(owner))
        .anyMatch(type -> type.kind().equals("interface"));
  }

  TypeReference findTypeReference(String owner) {
    for (SourceFile candidate : files()) {
      for (TypeInfo type : typeDeclarations(candidate)) {
        if (typeContaining(candidate, type.start()).equals(owner)) {
          return new TypeReference(candidate, type);
        }
      }
    }
    return null;
  }

  List<String> allDeclaredTypeNames() {
    return files().stream()
        .flatMap(candidate -> typeDeclarations(candidate).stream()
            .map(type -> typeContaining(candidate, type.start())))
        .distinct()
        .toList();
  }

  /**
   * The declared universe keyed by rendering with each rendering's
   * TRUE nesting-join indexes (CR-2, PLAN-342 §9 — actual declaration
   * ownership): insertion-ordered by the same enumeration as
   * {@link #allDeclaredTypeNames()}, so a candidate list derived from
   * the key set preserves that method's distinct() first-occurrence
   * order. The implicit-class branch contributes EMPTY joins (P16 —
   * the implicit class's name is not source-referenceable). A
   * conflicting-joins collision (identical rendering from different
   * declarations) implies the P6 binary collision — javac-impossible
   * input — and degrades FAIL-CLOSED to empty joins: the conflicted
   * rendering then matches verbatim only, per the abstention
   * doctrine.
   */
  Map<String, Set<Integer>> declaredNestingJoins() {
    Map<String, Set<Integer>> result = new LinkedHashMap<>();
    for (SourceFile candidate : files()) {
      for (TypeInfo type : typeDeclarations(candidate)) {
        String rendering = typeContaining(candidate, type.start());
        Set<Integer> joins = typeContainingJoins(candidate, type.start());
        result.merge(rendering, joins, (existing, incoming) ->
            existing.equals(incoming) ? existing : Set.of());
      }
    }
    return result;
  }

  List<String> nestedDeclaredTypeCandidates(
      String normalized, SourceFile sourceFile, int siteOffset, List<String> declared) {
    String owner = typeContaining(sourceFile, siteOffset);
    List<String> enclosing = enclosingDeclaredTypes(owner, normalized, declared);
    if (!enclosing.isEmpty()) {
      return List.copyOf(new LinkedHashSet<>(enclosing));
    }
    return declared.stream()
        .filter(candidate -> candidate.startsWith(sourceFile.packageName() + ".")
            || sourceFile.packageName().isBlank() && !candidate.contains("."))
        .filter(candidate -> !candidate.contains("$"))
        .filter(candidate -> simpleName(candidate).equals(normalized))
        .toList();
  }

  List<String> lexicalOwnerNames(SourceFile sourceFile, int siteOffset) {
    List<TypeInfo> containing = typeDeclarations(sourceFile).stream()
        .filter(type -> type.start() <= siteOffset && type.end() >= siteOffset)
        .sorted(Comparator.comparingInt(TypeInfo::start))
        .toList();
    List<String> result = new ArrayList<>();
    for (int index = containing.size() - 1; index >= 0; index--) {
      String owner = typeContaining(sourceFile, containing.get(index).start());
      // #246 item A: the filter drops the ANONYMOUS marker (shared
      // test), not the historical "unknown" spelling — a REAL class
      // named unknown keeps its owner-local precedence in
      // lexicalTypeCandidates (the lexicalOwnerNames, k149 pin).
      if (!SourceMetadataScanner.isAnonymousOwner(owner) && !result.contains(owner)) {
        result.add(owner);
      }
    }
    return result;
  }

  List<String> directMemberTypeCandidates(String owner, String simpleName) {
    String candidate = owner + "$" + simpleName;
    return files().stream()
        .flatMap(file -> typeDeclarations(file).stream()
            .map(type -> typeContaining(file, type.start())))
        .anyMatch(candidate::equals)
        ? List.of(candidate)
        : List.of();
  }

  /**
   * The same-package top-level namesake candidates for one simple name
   * (#340 CR1, thread 4980952582). EXACT package equality: the
   * declaring file's package must EQUAL the requesting file's package
   * (a subpackage type — {@code p.tools.Inject} for a {@code p} bean —
   * is NOT in scope through an on-demand import, JLS 6.4.1). Nesting
   * derives from the DECLARATION, never from {@code $} in the qualified
   * name (Java allows {@code $} in package and type names — a top-level
   * type in {@code p$tools} is top-level): a declaration is top-level
   * when its containing qualified name IS its own package-qualified
   * name; a nested namesake ({@code p.Outer$Inject}) is not in scope
   * for the bean and is excluded. The requesting CU's own top-level
   * type stays in the walk (already declined by conjunct (b) upstream;
   * compact units are missed vacuously — pinned in-tree by the S2a
   * slice's k225 cell, #353).
   * SIBLING CONSUMER (REVIEW_340_CR1_1 finding 1):
   * {@code declaredOwnerCandidates} → {@code resolveOwnerType} rides
   * this predicate for simple spellings — the exact-package,
   * top-level-only semantics are strictly more correct there too (a
   * simple spelling resolves only to a same-package top-level type).
   */
  List<String> samePackageTypeCandidates(String requestedName, SourceFile sourceFile) {
    java.util.List<String> result = new java.util.ArrayList<>();
    for (SourceFile file : files()) {
      if (!file.packageName().equals(sourceFile.packageName())) {
        continue;
      }
      for (SourceMetadataScannerState.TypeInfo type : typeDeclarations(file)) {
        String owner = typeContaining(file, type.start());
        String expected = file.packageName().isBlank()
            ? type.name()
            : file.packageName() + "." + type.name();
        if (!owner.equals(expected)) {
          // Nested (or otherwise enclosed) — not in scope.
          continue;
        }
        if (type.name().equals(requestedName)) {
          result.add(owner);
        }
      }
    }
    return java.util.List.copyOf(result);
  }
}
