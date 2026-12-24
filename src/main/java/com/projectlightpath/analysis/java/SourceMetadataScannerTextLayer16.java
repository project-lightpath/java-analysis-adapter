package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Responsibility layer for the source-backed Java metadata scanner. */
abstract class SourceMetadataScannerTextLayer16 extends SourceMetadataScannerTextLayer15 {

  SourceMetadataScannerTextLayer16(AnalysisContext context) {
    super(context);
  }



  /** Extracts arguments only from canonically resolved Spring route annotations. */
static List<String> annotationArguments(SourceFile file, String block, String name) {
    return canonicalSpringAnnotationOccurrences(file, block, name).stream()
        .map(AnnotationOccurrence::arguments)
        .toList();
  }

static boolean declarationIsActive(
      String source, int declaration, int offset, int ownerStart) {
    DeclarationScope declarationScope = catchOrResourceScope(source, declaration);
    if (declarationScope != null) {
      return offset >= declarationScope.start() && offset <= declarationScope.end();
    }
    ForScope forScope = forInitializerScope(source, declaration);
    if (forScope != null) {
      if (offset > forScope.end()
          || forScope.enhanced() && offset < forScope.bodyStart()) {
        return false;
      }
    }
    int methodOpening = methodBodyOpening(source, ownerStart);
    if (methodOpening < 0 || offset < methodOpening) {
      return false;
    }
    int opening = enclosingBlockOpening(source, methodOpening, declaration);
    return opening >= 0 && matchingDelimiter(source, opening, '{', '}') >= offset;
  }

  /** Returns the deepest declared type that contains a source offset. */
 static String typeContaining(SourceFile file, int index) {
    return SourceMetadataScannerFileExtracts.of(file).typeContaining(file, index);
  }

  /**
   * The true nesting-join indexes of the containing type's rendering
   * (memoized with the rendering — CR-2, PLAN-342 §9): the positions
   * the construction APPENDS a {@code $}; EMPTY for the
   * implicit-class branch (P16).
   */
 static Set<Integer> typeContainingJoins(SourceFile file, int index) {
    return SourceMetadataScannerFileExtracts.of(file).typeContainingJoins(file, index);
  }

  /**
   * A containing-type rendering plus its TRUE nesting-join indexes —
   * the positions where the construction below APPENDS a {@code $}
   * (never the {@code $}s inside simple names or package
   * identifiers). The implicit-class branch records EMPTY joins: the
   * implicitly declared class's name is not source-referenceable
   * (probe P16, PLAN-342 §9 — a dotted spelling of its members is
   * javac-rejected even in-file), so its root {@code $} must never
   * convert.
   */
  record ContainingName(String name, Set<Integer> joinIndexes) {}

  /** Computes the containing type for one offset without the per-file memo. */
 static String computeTypeContaining(SourceFile file, int index) {
    return computeContainingName(file, index).name();
  }

  /** Computes the rendering and its join indexes for one offset, no memo. */
 static ContainingName computeContainingName(SourceFile file, int index) {
    if (anonymousTypeContaining(file, index) != null) {
      // #246 item A: the anonymous range reports the NON-COLLIDABLE
      // marker (U+E000 is not an identifier character — no real class
      // binary name can equal it), replacing the bare "unknown" that
      // collided with a real default-package class named unknown.
      // Consumers: comparisons fail naturally; bean-model mints
      // DECLINE the marker; open-world renders go through
      // displayOwner (the historical "unknown" display stays
      // byte-identical); isAnonymousOwner is the sharing test.
      return new ContainingName(SourceMetadataScanner.ANONYMOUS_OWNER, Set.of());
    }
    List<TypeInfo> containing = typeDeclarations(file).stream()
        .filter(type -> type.start() <= index && type.end() >= index)
        .sorted(Comparator.comparingInt(TypeInfo::start))
        .toList();
    if (containing.isEmpty()) {
      return new ContainingName(file.typeName(), Set.of());
    }
    StringBuilder result = new StringBuilder();
    if (!file.packageName().isBlank()) {
      result.append(file.packageName()).append('.');
    }
    // Issue #191 (ic3 residual): in a compact source file the textual
    // type declarations are MEMBERS of the implicitly declared class,
    // which has no declaration of its own — the implicit class is the
    // chain ROOT (exactly like a normal file's top-level type), so a
    // member type renders Nested$Helper, nested-in-nested
    // Nested$Helper$Inner, and a local class Nested$1L (the javac
    // binary discipline the index already pins, ic3). Without this,
    // the first textual type rendered FLAT (Helper), naming a type
    // that does not exist at that spelling — the wrong-owner
    // attribution risk of the primary bug class.
    // CR-2 (PLAN-342 §9): the joins stay EMPTY for this branch — the
    // implicit class's name is not source-referenceable (P16), so the
    // appended root `$` must never convert in candidate matching.
    if (file.implicitClass()) {
      result.append(file.simpleTypeName());
      for (TypeInfo type : containing) {
        result.append('$');
        if (isLocalType(file, type)) {
          result.append(localTypeOrdinal(file, type));
        }
        result.append(type.name());
      }
      return new ContainingName(result.toString(), Set.of());
    }
    result.append(containing.get(0).name());
    Set<Integer> joins = new HashSet<>();
    for (int position = 1; position < containing.size(); position++) {
      TypeInfo type = containing.get(position);
      joins.add(result.length());
      result.append('$');
      if (isLocalType(file, type)) {
        result.append(localTypeOrdinal(file, type));
      }
      result.append(type.name());
    }
    return new ContainingName(result.toString(), Set.copyOf(joins));
  }

static List<String> routeAnnotations(
      SourceMetadataScanner scanner,
      SourceFile file, String owner, String block, AnalysisContext.Framework framework) {
    List<String> candidates = framework == AnalysisContext.Framework.QUARKUS
        ? List.of("POST", "GET", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS")
        : List.of("PostMapping", "GetMapping", "PutMapping", "PatchMapping", "DeleteMapping", "RequestMapping");
    List<String> result = new ArrayList<>();
    for (String name : candidates) {
      if (framework == AnalysisContext.Framework.QUARKUS
          // #262 registry pilot: the verb gate consults the ROUTE_VERB
          // rows (the adapter masks internally — the RAW block flows in;
          // a lookalike @GET or a @Wrap(@GET) VALUE never admits).
          ? AnnotationSurfaceRegistry.surfaceDeclared(
              scanner,
              AnnotationSurfaceRegistry.row(
                  AnnotationSurfaceRegistry.Kind.ROUTE_VERB, name),
              file, owner, block)
          : canonicalSpringAnnotation(file, block, name)) {
        result.add(name);
      }
    }
    return List.copyOf(result);
  }

static List<String> requestMappingHttpMethods(SourceFile file, String block) {
    List<String> result = new ArrayList<>();
    List<String> argumentsList = annotationArguments(file, block, "RequestMapping");
    boolean wildcard = argumentsList.isEmpty();
    for (String arguments : argumentsList) {
      String selected = attributeValue(arguments, "method");
      if (selected == null) {
        wildcard = true;
        continue;
      }
      Matcher matcher = Pattern.compile(
          "RequestMethod\\.(GET|POST|PUT|PATCH|DELETE|HEAD|OPTIONS)").matcher(selected);
      while (matcher.find()) {
        result.add(matcher.group(1));
      }
    }
    if (wildcard) {
      result.addAll(SUPPORTED_HTTP_METHODS);
    }
    return List.copyOf(new LinkedHashSet<>(result));
  }

static boolean hasExplicitMappingPath(SourceFile file, String block, String annotation) {
    return annotationArguments(file, block, annotation).stream()
        .anyMatch(args -> attributeValue(args, "value") != null || attributeValue(args, "path") != null);
  }

static List<String> routeSymbols(
      SourceMetadataScanner scanner,
      SourceFile file,
      String classOwner,
      String methodOwner,
      String classBlock,
      String methodBlock,
      AnalysisContext.Framework framework,
      String annotationName) {
    List<String> symbols = new ArrayList<>();
    if (framework == AnalysisContext.Framework.QUARKUS) {
      // #262 registry pilot: the QUARKUS symbol arms take the canonical
      // occurrences' sources over the RAW blocks (rendering deliberately
      // NOT masked — the zero-edit symbol-contract boundary note; a
      // lookalike spelling never renders as route evidence).
      addSurfaceSymbols(scanner, symbols, file, classOwner, classBlock,
          AnnotationSurfaceRegistry.Scope.CLASS_HEADER, "Path", "Consumes", "Produces");
      addSurfaceSymbols(scanner, symbols, file, methodOwner, methodBlock,
          AnnotationSurfaceRegistry.Scope.METHOD_BLOCK, "Path", "Consumes", "Produces");
    } else {
      addCanonicalSymbols(symbols, file, classBlock, "RequestMapping", "RestController");
    }
    if (framework == AnalysisContext.Framework.QUARKUS) {
      addSurfaceSymbols(scanner, symbols, file, methodOwner, methodBlock,
          AnnotationSurfaceRegistry.Scope.METHOD_BLOCK, annotationName);
    } else {
      addCanonicalSymbols(symbols, file, methodBlock, annotationName);
    }
    return List.copyOf(symbols);
  }

  /** Adds one registry row's canonical occurrence sources (the QUARKUS symbol arm). */
  private static void addSurfaceSymbols(
      SourceMetadataScanner scanner,
      List<String> symbols,
      SourceFile file,
      String owner,
      String block,
      AnnotationSurfaceRegistry.Scope scope,
      String... names) {
    for (String name : names) {
      for (String source : AnnotationSurfaceRegistry.surfaceOccurrenceSources(
          scanner,
          AnnotationSurfaceRegistry.row(symbolKind(name, scope), name),
          file, owner, block)) {
        symbols.add(source);
      }
    }
  }

  /** The row kind serving one symbol name at one scope form. */
  private static AnnotationSurfaceRegistry.Kind symbolKind(
      String name, AnnotationSurfaceRegistry.Scope scope) {
    boolean classHeader = scope == AnnotationSurfaceRegistry.Scope.CLASS_HEADER;
    if ("Path".equals(name)) {
      return classHeader
          ? AnnotationSurfaceRegistry.Kind.ROUTE_CLASS_GATE
          : AnnotationSurfaceRegistry.Kind.ROUTE_METHOD_VALUE;
    }
    if ("Consumes".equals(name) || "Produces".equals(name)) {
      return classHeader
          ? AnnotationSurfaceRegistry.Kind.ROUTE_MEDIA_CLASS
          : AnnotationSurfaceRegistry.Kind.ROUTE_MEDIA_METHOD;
    }
    return AnnotationSurfaceRegistry.Kind.ROUTE_VERB;
  }

  /** Recognizes the bounded Spring component stereotype subset. */
static boolean springComponent(SourceFile file) {
    return springComponentAnnotations(file, file.classAnnotationBlock());
  }

  /** Extracts conditions only from canonical Spring registration annotations. */
static List<String> conditionAnnotations(SourceFile file, String block) {
    return canonicalAnnotationSources(file, block, List.of(
        "Conditional", "ConditionalOnBean", "ConditionalOnMissingBean", "ConditionalOnClass",
        "ConditionalOnMissingClass", "ConditionalOnProperty", "ConditionalOnExpression"));
  }

static List<String> annotationQualifiers(
      SourceFile file, String source, Matcher matcher) {
    ParsedAnnotation annotation = parseAnnotation(source, matcher);
    // #300 (PLAN-300 §4.1): the capture — normalized (whitespace is always
    // dot-adjacent) and validated — keys the QUALIFIED arms. Malformed
    // and past-bound captures never reach here (the capture sites decline
    // them first); this null guard is the seam's own fail-closed backstop.
    String capture = normalizedAnnotationCapture(
        matcher.group(1), source, matcher.end());
    if (capture == null) {
      return List.of();
    }
    boolean qualified = capture.contains(".");
    // Round-4 plan-review MAJOR-1: the guarded Spring-bean check runs on
    // the recovered SIMPLE key BEFORE tier dispatch — for EVERY capture,
    // exactly today's position (a simple-name lookalike import suppresses
    // the family; a canonical qualified spelling passes the guard through
    // arm 1 of canonicalSpringAnnotationOccurrences).
    if (file != null && SPRING_BEAN_ANNOTATION_TYPES.containsKey(annotation.name())
        && !canonicalSpringAnnotation(
            file, annotation.source(), annotation.name())) {
      return List.of();
    }
    if (qualified
        && !canonicalQualifiedAnnotationName(file, capture, annotation.name())) {
      // #300 (PLAN-300 §4.1) — a FOREIGN/unknown qualified capture takes
      // the identity-preserving abstention: tier 1, a NON_QUALIFIER simple
      // suffix mints nothing (scope/route/verb parity with today's
      // compact qualified behavior, where name() hits the set); otherwise
      // tier 3, mint ONLY the full normalized name — the simple-suffix
      // family fabrication (`@missing.Named("a")` → `Named:a`) is
      // forbidden by contract item 7, and the :value arms never fire for
      // unknown qualifiers. A canonical-known qualified spelling (tier 2)
      // falls through to the simple-key arms below, EXACTLY today's
      // compact behavior for canonical spellings.
      return NON_QUALIFIER_ANNOTATIONS.contains(annotation.name())
          ? List.of()
          : List.of(capture);
    }
    if (annotation.name().equals("Resource")) {
      return resourceQualifier(annotation.arguments());
    }
    if (isBeanNameAnnotation(annotation.name())) {
      return beanNameQualifier(annotation.arguments());
    }
    if (NON_QUALIFIER_ANNOTATIONS.contains(annotation.name())) {
      return List.of();
    }
    if (annotation.name().equals("Qualifier") || annotation.name().equals("Named")) {
      String value = quotedValue(
          annotation.arguments().replaceFirst("^value\\s*=\\s*", "").trim());
      return List.of(annotation.name() + ":" + value);
    }
    return List.of(annotation.name());
  }

  /**
   * #300 CodeRabbit PR-#325 fold (major): whether a block carries a
   * CANONICAL {@code @Resource} occurrence — a QUALIFIED spelling must be
   * {@code jakarta.annotation.Resource} or {@code javax.annotation.Resource};
   * a SIMPLE {@code Resource} (round-5/CR-18, the finding's own rule) counts
   * only when its single-type import binds it to one of those canonical
   * names — an unbound or lookalike-bound simple spelling is a lookalike
   * and declines. The default-name enrichment must never fire for a
   * foreign annotation ({@code @demo.Resource}): the tier rule removed its
   * {@code Resource:} family, and the old suffix-matching guard would
   * compensate by adding {@code ResourceDefault:} — a fabricated family
   * the base never minted. With no file in hand the binding is unprovable:
   * the simple spelling declines (fail-closed, the finding's direction).
   * #340 CR1 (thread 4980952563): a WILDCARD-bound simple spelling
   * ({@code import jakarta.annotation.*;}) still declines HERE — the
   * default-name enrichment's Resource conjunct is OR'd with the
   * per-marker wildcard binding decision
   * ({@code MintArbitration.wildcardResourceAdmitted}, in-tree as of
   * the S2a slice #353) at {@code
   * JavacFrameworkQualifierFamilies.injectionQualifiers}'s callers,
   * so the wildcard admit fabricates nothing through THIS predicate
   * — the former arm-2-parity residual is retired by that flag.
   */
  static boolean hasCanonicalResourceAnnotation(SourceFile file, String block) {
    return SourceMetadataScannerTextLayer09.annotationOccurrences(block, "Resource").stream()
        .anyMatch(occurrence -> canonicalResourceOccurrence(file, occurrence));
  }

  private static boolean canonicalResourceOccurrence(
      SourceFile file, SourceMetadataScannerState.AnnotationOccurrence occurrence) {
    String type = annotationType(occurrence.source());
    if (type.equals("jakarta.annotation.Resource")
        || type.equals("javax.annotation.Resource")) {
      return true;
    }
    if (!type.equals("Resource")) {
      return false;
    }
    return file != null
        && SourceMetadataScannerTextLayer06.importedTypes("Resource", file).stream()
            .anyMatch(imported -> imported.equals("jakarta.annotation.Resource")
                || imported.equals("javax.annotation.Resource"));
  }

  /**
   * #300 tier 2 (PLAN-300 §4.1): whether one normalized QUALIFIED capture
   * is a canonical-known spelling of its simple name — decided by TABLE
   * MEMBERSHIP over the FQN families the repo already carries:
   * {@code ArcVetoScanning}'s jakarta {@code @Vetoed} FQN,
   * {@code CDI_PRODUCER_ANNOTATIONS}, and the
   * {@code SPRING_BEAN_ANNOTATION_TYPES} values (REVIEW_300_01, finding 5:
   * the earlier "arm-1 canonical predicate reuse" phrasing described the
   * round-4 plan sketch, not this body — the arm-1 semantics coincide for
   * every table-listed name, and a qualified spelling of a simple name
   * OUTSIDE these tables falls to tier 3: the outcome-equivalence holds
   * because every such table-free name whose simple key would arm a
   * table-driven mint sits in {@code NON_QUALIFIER_ANNOTATIONS} (tier 1
   * preempts) — SPRING_PROXY/SPRING_ROUTE values included). Unknown
   * qualified annotations keep their qualifier family under tier 3's
   * full-name identity.
   */
  /**
   * FIX batch M9 (the consolidated round, family C — composed-package
   * D-1, MEDIUM): the FIFTH sibling of the qualified-canonical
   * ROOT-shadow guard. The four #340 CR2 siblings
   * (canonicalAnnotationOccurrences' canonical arm, the producer
   * contains arm, and both AnnotationSurfaceWildcard value
   * collectors) decline a qualified canonical spelling whose ROOT
   * names an in-scope type (JLS 6.5.2/6.5.5.1: the qualified name
   * binds THROUGH the type, never the package — javac does not bind
   * the annotation); this tier-2 site lacked the guard, so a
   * same-CU type named {@code jakarta} made
   * {@code @jakarta.enterprise.inject.Vetoed} take the SIMPLE-KEY
   * arms — minting the compact spelling's family for an annotation
   * javac never bound. SEAM DECISION (receipted): the NARROW
   * file-local arms of
   * {@link QualifiedCanonicalResolution#qualifiedCanonicalRootShadows}
   * — the single-type-imported root and the same-CU top-level root
   * — run with a NULL scanner and owner (threading the scanner
   * through {@code qualifierNames}'s static call chain would cascade
   * a signature change through every caller for the scanner-armed
   * arms the helper already documents as the null-wrapper residual:
   * static-import root, enclosing-chain member, inherited,
   * same-package cross-file stay inert HERE exactly as they do for
   * the helper's other null callers); a NULL file (the
   * {@code JavacFrameworkQualifierFamilies} unguarded arm's own
   * null-file contract) keeps the pre-fix answer. Every flip of
   * this guard is a tier-3 fall-through — the identity-preserving
   * full-name family or the NON_QUALIFIER abstention — never a
   * fabricated simple-key mint.
   */
  private static boolean canonicalQualifiedAnnotationName(
      SourceMetadataScannerState.SourceFile file, String capture, String simpleKey) {
    boolean tableListed = ArcVetoScanning.isCanonicalVetoedName(capture)
        || CDI_PRODUCER_ANNOTATIONS.contains(capture);
    List<String> canonical = SPRING_BEAN_ANNOTATION_TYPES.get(simpleKey);
    boolean springListed = canonical != null && canonical.contains(capture);
    if (!tableListed && !springListed) {
      return false;
    }
    return !(file != null
        && QualifiedCanonicalResolution.qualifiedCanonicalRootShadows(
            null, file, null, false, capture));
  }
}
