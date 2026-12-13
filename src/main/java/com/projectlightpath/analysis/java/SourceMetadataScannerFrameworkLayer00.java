package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Responsibility layer for the source-backed Java metadata scanner. */
abstract class SourceMetadataScannerFrameworkLayer00 extends SourceMetadataScannerReflectionSupport {
  /**
   * #246 §CR1 P10: the scan-scoped declined-declaration collector —
   * inputs the bounded model drops by contract (an anonymous-body
   * generated method, an anonymous-class main) are recorded here with
   * their source path and line, mirroring the diagnostics channel's
   * lifecycle (one list per scanner instance; the adapter passes it to
   * SemanticCallFacts' P10 list). Never routed to the scan-global
   * diagnostics (the ServiceLoader isUnique blast radius). Lives on the
   * LAYER both gated seams can see: generatedMethods here, and the FMS
   * main-candidates loop through the scanner reference.
   */
  private final java.util.List<SemanticCallFacts.Diagnostic> scannerDeclinedDeclarations =
      new java.util.ArrayList<>();

  void noteDeclinedDeclaration(String path, int line, String note) {
    scannerDeclinedDeclarations.add(new SemanticCallFacts.Diagnostic(
        "declared_declaration_declined", path, "line " + line + "; " + note));
  }

  /** #246 §CR1 P10: the raw collected records (unsorted — the facts sort). */
  java.util.List<SemanticCallFacts.Diagnostic> declinedDeclarations() {
    return java.util.List.copyOf(scannerDeclinedDeclarations);
  }


  SourceMetadataScannerFrameworkLayer00(AnalysisContext context) {
    super(context);
  }

  private static final java.util.Set<String> PRIMITIVE_TYPE_NAMES = java.util.Set.of(
      "boolean", "byte", "char", "short", "int", "long", "float", "double");



  /** Reads the Spring Boot major version carried by AnalysisContext.frameworkVersion. */
  Optional<Integer> springBootMajorVersion() {
    Matcher matcher = Pattern.compile("^\\D*(\\d+)").matcher(context.frameworkVersion());
    return matcher.find() ? Optional.of(Integer.parseInt(matcher.group(1))) : Optional.empty();
  }

  /** Resolves a repository type argument, retaining declared type variables for identity checks. */
  Optional<String> repositoryTypeToken(String type, SourceFile file) {
    String normalized = stripBalancedGenericArguments(type == null ? "" : type).trim();
    Optional<String> resolved = resolveReferenceType(normalized, file);
    if (resolved.isPresent()) {
      return resolved;
    }
    if (normalized.matches("[A-Za-z_$][\\w$]*")
        && typeVariableBounds(file, normalized, file.typeDeclarationStart()).isPresent()) {
      return Optional.of(normalized);
    }
    return Optional.empty();
  }

  /** Keeps only abstract instance methods that Spring Data can implement from an interface. */
static boolean abstractInstanceRepositoryMethod(MethodInfo method) {
    String declaration = maskAnnotationArguments(stripComments(method.annotationBlock()))
        .trim()
        .replaceFirst("^[;}\\s]+", "");
    return !Pattern.compile("(?<![\\w$])(?:default|static|private)(?![\\w$])")
            .matcher(declaration)
            .find()
        && !METHOD_BODY_STATEMENT.matcher(declaration).matches();
  }

  /** Creates a stable source-level signature without parameter names for overload identity. */
static String repositoryMethodSignature(MethodInfo method) {
    List<String> parameterTypes = parameters(method.parameters()).stream()
        .map(Parameter::type)
        .map(type -> type.replaceAll("\\s+", " ").trim())
        .toList();
    return method.name() + "(" + String.join(",", parameterTypes) + ")";
  }

  /**
   * The repository method signature with canonically resolved parameter
   * types behind the flag; the textual signature otherwise. The rule is
   * PER-PARAMETER and deliberately independent of member correlation: the
   * same method is declared in a repository interface and a fragment
   * interface (different files), and a member-wide rule (e.g. one blocked
   * by an unresolved cross-file return type) would give the two
   * declarations DIFFERENT identities and lose the fragment-backed
   * attribution. Per-parameter resolution is deterministic for both files;
   * an unresolvable parameter keeps its textual token so the identity
   * stays stable on both sides.
   */
  String repositoryMethodSignature(SourceMetadataScannerState.SourceFile file,
      MethodInfo method) {
    if (JavacSourceSymbolIndex.enabled()) {
      // A method type parameter must keep its TOKEN: resolving it through
      // java.lang would conflate <String extends Number> find(String key)
      // with find(java.lang.String key) — distinct overloads that would
      // otherwise share one identity and be deduplicated. An unparseable
      // clause falls back to the fully textual signature (deterministic).
      JavacTypeParameterClause clause =
          JavacTypeParameterClause.parse(file, method, method.name());
      if (clause.abstain()) {
        return repositoryMethodSignature(method);
      }
      // A CLASS type parameter must keep its token too: resolving it
      // through java.lang would conflate the class-scoped
      // find(String key) with find(java.lang.String key). An
      // unestablishable enclosing scope falls back to the fully textual
      // signature (deterministic).
      Set<String> enclosingTypeParameters =
          SourceMetadataScannerTextLayer14.enclosingTypeParameterNames(file, method);
      if (enclosingTypeParameters == null) {
        return repositoryMethodSignature(method);
      }
      List<String> parameterTypes = new ArrayList<>();
      for (Parameter parameter : parameters(method.parameters())) {
        String token = parameter.type().replaceAll("\\s+", " ").trim();
        String element = stripBalancedGenericArguments(token).trim();
        if (clause.names().contains(element)
            || enclosingTypeParameters.contains(element)) {
          parameterTypes.add(token);
          continue;
        }
        String canonical = resolveReferenceType(element, file).orElse(token);
        // Canonicalize ONLY file-INDEPENDENT resolutions: primitives,
        // already-qualified spellings (deterministic from the spelling
        // itself), and java.lang types (implicitly imported in every
        // compilation unit). Import-dependent names keep their textual
        // token — the same method is declared in a repository interface
        // and a fragment interface, and the two files can import the same
        // simple name differently (explicit vs on-demand), so an
        // import-dependent canonical form would give the declarations
        // different identities and lose the fragment-backed attribution.
        // A dotted spelling is file-independent only when its first
        // segment is a package name (lowercase first letter, the same
        // rule as resolveReferenceType): Map.Entry's first segment is a
        // TYPE name, so its resolution is import-dependent.
        boolean stable = PRIMITIVE_TYPE_NAMES.contains(element)
            || (element.contains(".") && Character.isLowerCase(element.charAt(0)))
            || canonical.startsWith("java.lang.");
        parameterTypes.add(stable ? canonical : token);
      }
      return method.name() + "(" + String.join(",", parameterTypes) + ")";
    }
    return repositoryMethodSignature(method);
  }

  /** Resolves only known framework types, abstaining on ambiguous or unknown imports. */
  Optional<String> resolveKnownFrameworkType(
      String type, SourceFile sourceFile, Set<String> canonicalTypes) {
    String normalized = stripBalancedGenericArguments(type == null ? "" : type).trim();
    if (canonicalTypes.contains(normalized)) {
      return Optional.of(normalized);
    }
    List<String> imported = importedTypes(normalized, sourceFile);
    if (imported.size() > 1) {
      return Optional.empty();
    }
    if (imported.size() == 1 && canonicalTypes.contains(imported.get(0))) {
      return Optional.of(imported.get(0));
    }
    return resolveContractType(normalized, sourceFile).filter(canonicalTypes::contains);
  }

  /** Accepts both String... and the equivalent String[] CommandLineRunner signature. */
static boolean commandLineRunnerParameters(String source) {
    List<Parameter> parameters = parameters(source);
    if (parameters.size() != 1) {
      return false;
    }
    String type = parameters.get(0).type().replaceAll("\\s+", "");
    return type.equals("String[]") || type.equals("java.lang.String[]");
  }

  /** Preserves the exact source annotations used to establish a lifecycle candidate. */
static List<String> lifecycleAnnotationSymbols(
      SourceFile file, MethodInfo method, String declaringType) {
    List<String> result = new ArrayList<>();
    result.addAll(canonicalAnnotationSources(file, typeAnnotationBlock(file, declaringType), List.of(
        "Component", "Service", "Repository", "Configuration", "Controller",
        "RestController", "Named")));
    result.addAll(canonicalAnnotationSources(file, method.annotationBlock(), List.of("Bean")));
    return List.copyOf(new LinkedHashSet<>(result));
  }

  /** Recognizes only the canonical Spring {@code @Bean} annotation. */
static boolean springBeanAnnotation(SourceFile file, String block) {
    return canonicalAnnotation(file, block, "Bean", "org.springframework.context.annotation.Bean");
  }

  /** Scans framework proxy targets and records CDI scope eligibility. */
  List<ProxyTarget> proxyTargets(AnalysisContext.Framework framework) {
    List<ProxyTarget> result = new ArrayList<>();
    for (SourceFile file : files()) {
      String classBlock = file.classAnnotationBlock();
      // #238 item 3: the Quarkus bean gate is the unified candidate
      // predicate (#159 Part 2's findBeans candidate-loop model) —
      // Arc rejects enum/abstract/interface/vetoed/local/non-static-
      // member kinds BEFORE bean-annotation discovery, so a client
      // proxy for those kinds never exists. The explicit downcast is
      // required: the layer's self-reference is not typed to the
      // final scanner (and the method's signature is test-visible —
      // JavacProxyTargetMigrationTest — so it does not change).
      // The Spring arm is untouched (K7b precedent).
      boolean bean = framework == AnalysisContext.Framework.QUARKUS
          ? FrameworkEntrypointScanning.isQuarkusBeanCandidateDeclared(
              (SourceMetadataScanner) this, file, file.typeName())
          : springComponent(file);
      if (!bean) {
        continue;
      }
      boolean normalScoped = CDI_NORMAL_SCOPES.stream().anyMatch(name -> hasAnnotation(classBlock, name));
      for (MethodInfo method : methods(file)) {
        // #159 item 3 (FV11): a method declared inside an anonymous
        // class (or an enum constant body — the anonymous range list
        // covers both) has an unnameable binary owner (Outer$1 / E$1);
        // attributing it to the file's top-level type fabricated an
        // owner (and, colliding with an outer same-signature method,
        // a duplicate-ID crash). Inclusive bounds are load-bearing:
        // the METHOD regex's leading token is `[;{}\n]`, so the first
        // method inside an anonymous body starts AT the range's
        // opening brace.
        if (anonymousTypeContaining(
                file, declarationStart(file, method.start())) != null) {
          continue;
        }
        boolean selected = framework == AnalysisContext.Framework.QUARKUS
            ? !method.name().equals(file.simpleTypeName())
            : SPRING_PROXY_ANNOTATIONS.stream()
                .anyMatch(name -> canonicalSpringAnnotation(file, method.annotationBlock(), name))
                || SPRING_PROXY_ANNOTATIONS.stream()
                    .anyMatch(name -> canonicalSpringAnnotation(file, classBlock, name));
        if (selected && springProxyMethod(file, method)) {
          result.add(new ProxyTarget(
              file,
              method,
              file.typeName(),
              framework.id(),
              framework != AnalysisContext.Framework.QUARKUS || normalScoped));
        }
      }
    }
    return List.copyOf(result);
  }

  /** Scans methods in generated source roots. */
  List<GeneratedMethod> generatedMethods() {
    List<GeneratedMethod> result = new ArrayList<>();
    for (SourceFile file : files()) {
      if (!file.generated()) {
        continue;
      }
      for (MethodInfo method : methods(file)) {
        // #238 item 4: a method declared inside an anonymous class
        // body in a GENERATED file has the same unnameable binary
        // owner (Top$1) as in hand-written sources — the generated
        // fact channel builds its owner from the file-level factOwner
        // and would fabricate the top-level class as the owner. The
        // EXACT anonymous-range gate the proxy/route/producer sites
        // carry (#159 item 3 / #238 item 4): skip abstains the member.
        if (anonymousTypeContaining(
                file, declarationStart(file, method.start())) != null) {
          // #246 §CR1 P10 (CR-3): the decline stays, but a silently
          // dropped declaration is a defect per AGENTS — the record
          // carries the path and line out to the facts' visibility
          // section (NOT scan.diagnostics(): the isUnique blast
          // radius). generatedMethods() runs twice per scan; the
          // facts-side sort+distinct collapses the duplicate records.
          noteDeclinedDeclaration(file.displayPath(), method.line(),
              "generated method in an anonymous body declined "
                  + "(unnameable binary owner; never a bean member)");
          continue;
        }
        result.add(new GeneratedMethod(file, method));
      }
    }
    return List.copyOf(result);
  }

  /** Returns all directly inherited supported Spring Data repository contracts. */
  List<String> springRepositoryContracts(SourceFile file) {
    String header = maskStringLiterals(typeHeader(file));
    if (!header.matches("(?s).*\\binterface\\s+\\w+\\b.*")) {
      return List.of();
    }
    int extendsIndex = topLevelKeywordIndex(header, "extends");
    if (extendsIndex < 0) {
      return List.of();
    }
    int permitsIndex = topLevelKeywordIndex(header, "permits");
    String extended = header.substring(
        extendsIndex + "extends".length(), permitsIndex >= 0 ? permitsIndex : header.length());
    return typeNames(extended).stream()
        .map(type -> resolveKnownFrameworkType(type, file, SPRING_DATA_REPOSITORY_CONTRACTS.keySet()))
        .flatMap(Optional::stream)
        .map(SPRING_DATA_REPOSITORY_CONTRACTS::get)
        .distinct()
        .toList();
  }

  /** Returns the contract-guaranteed method names for one Spring Data contract. */
  List<String> guaranteedContractMethods(String contract) {
    List<String> methods = SPRING_DATA_GUARANTEED_CONTRACT_METHODS.get(contract);
    if (methods == null) {
      return List.of();
    }
    boolean pagingContract = contract.equals("PagingAndSortingRepository")
        || contract.equals("ListPagingAndSortingRepository");
    if (pagingContract) {
      return springBootMajorVersion().map(major -> major < 3).orElse(false)
          ? methods
          : List.of();
    }
    if (contract.equals("JpaRepository")) {
      return guaranteedJpaMethods();
    }
    return methods;
  }

  /**
   * Version-pins the JPA-specific guarantees: getOne/getById were removed in
   * Spring Data 3; getById, saveAllAndFlush and deleteAllByIdInBatch exist
   * from 2.5; getReferenceById exists from 2.7. An unparsable version keeps
   * only the version-stable CRUD baseline (the safe abstention direction).
   */
  private List<String> guaranteedJpaMethods() {
    Optional<Integer> major = springBootMajorVersion();
    if (major.isEmpty()) {
      return SPRING_DATA_CRUD_METHODS;
    }
    return SPRING_DATA_JPA_METHODS.stream()
        .filter(name -> !(major.get() >= 3
            && SPRING_DATA_JPA_METHODS_REMOVED_IN_BOOT_3.contains(name)))
        .filter(name -> !(major.get() < 3
            && !springBootVersionAtLeast(2, 5)
            && SPRING_DATA_JPA_METHODS_ADDED_IN_2_5.contains(name)))
        .filter(name -> !(major.get() < 3
            && !springBootVersionAtLeast(2, 7)
            && SPRING_DATA_JPA_METHODS_ADDED_IN_2_7.contains(name)))
        .toList();
  }

  /** Reads whether the Spring Boot version is at least the given release. */
  boolean springBootVersionAtLeast(int requiredMajor, int requiredMinor) {
    Matcher matcher = Pattern.compile("^\\D*(\\d+)\\.(\\d+)")
        .matcher(context.frameworkVersion());
    if (!matcher.find()) {
      return false;
    }
    int major = Integer.parseInt(matcher.group(1));
    int minor = Integer.parseInt(matcher.group(2));
    return major > requiredMajor || (major == requiredMajor && minor >= requiredMinor);
  }
}
