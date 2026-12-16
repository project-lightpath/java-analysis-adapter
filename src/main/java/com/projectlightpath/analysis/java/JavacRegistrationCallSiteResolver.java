package com.projectlightpath.analysis.java;

import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.MemberReferenceTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.Tree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.SourcePositions;
import com.sun.source.util.TreePath;
import com.sun.source.util.TreePathScanner;
import com.sun.source.util.Trees;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystemNotFoundException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.stream.Collectors;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;

/**
 * javac-backed registration call-site discovery (#267 registry-c): the
 * javac-bound rows (ServiceLoader + the two Router DSL variants) in ONE
 * compile pass.
 *
 * <p>javac Trees is the only source-symbol authority; there is no textual
 * fallback. The ServiceLoader row keeps its exact pre-#267 behavior
 * (the provider-lane DEFINITE ladder downstream is untouched); the
 * Router rows add the javac-bound member correlation (#197 lineage).
 * The REFACTOR_267_01 rename from JavacServiceLoaderSiteResolver is
 * behavior-identical (PLAN-267 §4.2).
 */
final class JavacRegistrationCallSiteResolver {
  private static final String SERVICE_LOADER = "java.util.ServiceLoader";
  private static final String LOAD = "load";

  /**
   * The #267 registry-c javac-bound rows: the ServiceLoader row (the
   * retired hardcoded matching — behavior identical) plus the two
   * Router DSL rows (the new HANDLER_METHOD_REFERENCE arm). One
   * compile pass discovers every javac-bound row's sites.
   */
  private static final List<RegistrationCallSiteRegistry.RegistrationCallSiteRow>
      JAVAC_ROWS = RegistrationCallSiteRegistry.rows().stream()
          .filter(row -> row.mechanism()
              == RegistrationCallSiteRegistry.Mechanism.JAVAC_BOUND)
          .toList();

  static {
    // The machine-checked row/constants drift guard (implementation
    // review round 1): the ServiceLoader arm below is a fast path keyed
    // on the private constants; the registry row it retires must match
    // them exactly, or the "retired hardcoded matching" claim silently
    // drifts. Fail at class init, never at scan time.
    boolean slRowMatches = JAVAC_ROWS.stream()
        .anyMatch(row -> row.argument()
                == RegistrationCallSiteRegistry.ArgumentShape.FIRST_ARG_CLASS_LITERAL
            && SERVICE_LOADER.equals(row.receiverFqn())
            && LOAD.equals(row.method()));
    if (!slRowMatches) {
      throw new IllegalStateException(
          "the registry's ServiceLoader row no longer matches the resolver's"
              + " discovery constants (java.util.ServiceLoader/load)");
    }
  }

  /**
   * The Spring component-family annotation FQNs the ROUTER_BEAN_RETURN
   * gate admits on the declaring type's mirrors (the @Configuration
   * probe cell receipt: both @Component and @Configuration are the
   * canonical router-config idioms; @Configuration is meta-annotated
   * @Component in real Spring, but a mirror check sees only the direct
   * annotation, so both FQNs are listed). NARROWER-THAN-SPRING
   * DISCLOSURE (fold impl review round 3, the §4.2 N-disclosure
   * style): a @Bean router method inside a @Controller/@Service/
   * @Repository/@RestController class DECLINES — the mirror check sees
   * the direct annotation only, never the meta-annotation chain. An
   * over-decline in the safe direction; widening to the full derived
   * stereotype set is a follow-up decision, never silent.
   */
  private static final List<String> ROUTER_COMPONENT_FAMILY = List.of(
      "org.springframework.stereotype.Component",
      "org.springframework.context.annotation.Configuration");
  private static final String SPRING_BEAN_ANNOTATION =
      "org.springframework.context.annotation.Bean";

  private JavacRegistrationCallSiteResolver() {}

  /** A compile-wide failure that has no single source file. */
  record Failure(String code, String detail) {}

  /** Compiler-bound sites plus the files javac rejected, keyed by source path. */
  private record Analysis(
      Map<Path, List<ServiceLoaderCallSite>> sites,
      Map<Path, List<RouterRouteCallSite>> routerSites,
      java.util.Set<Path> routerDropped,
      Map<Path, String> errors,
      Failure failure) {}

  private static final Map<SourceMetadataScanner, Optional<Analysis>> CACHE =
      Collections.synchronizedMap(new WeakHashMap<>());

  /**
   * Returns compiler-bound sites per source file. A present empty map means
   * javac could not produce a safe result, so the caller fails closed rather
   * than falling back to textual guesses.
   */
  static Optional<Map<Path, List<ServiceLoaderCallSite>>> sites(SourceMetadataScanner scanner) {
    return analysis(scanner).map(Analysis::sites);
  }

  /** Returns compiler-bound Router DSL registration sites per source file (the #267 rows). */
  static Optional<Map<Path, List<RouterRouteCallSite>>> routerSites(
      SourceMetadataScanner scanner) {
    return analysis(scanner).map(Analysis::routerSites);
  }

  /**
   * CR-M5 (CodeRabbit round 1) + CR2-3(b) (CodeRabbit round 2,
   * PLAN-267 §11/§11.3): the Router visibility channel — every
   * rejected router config file and every compile-wide failure that
   * cost Router sites becomes an adapter-level diagnostic, so a
   * Spring scan can never drop Router facts as a silent clean scan
   * (the AGENTS incomplete-scan-visibility rule). The dropped set is
   * seeded from three arms: collected sites dropped by the error
   * filter, handler-signature declines, and the MARKER arm — an
   * erroring selected file whose MASKED source carries a route
   * textual marker (the fail-safe for a parse error that prevents
   * site collection; the regex catches the static route( and the
   * qualified RouterFunctions.route( — the '.' is not in the negated
   * class; comments AND string literals are blanked in the masked
   * view; a user helper named route in an already-erroring file
   * OVER-REPORTS — the accepted approximation). The MERGE dedup
   * (path-keyed, router-codes-only) lives in ProviderFactNormalizer
   * (§11.2/§11.3).
   */
  static List<SemanticCallFacts.Diagnostic> routerDiagnostics(
      SourceMetadataScanner scanner) {
    Optional<Analysis> result = analysis(scanner);
    if (result.isEmpty()) {
      return List.of();
    }
    Analysis analysis = result.get();
    List<SemanticCallFacts.Diagnostic> diagnostics = new ArrayList<>();
    java.util.Set<Path> reported = new java.util.HashSet<>();
    for (Path dropped : analysis.routerDropped()) {
      reported.add(dropped);
      diagnostics.add(new SemanticCallFacts.Diagnostic(
          "router_scan_source_error",
          ServiceLoaderDescriptorScanner.diagnosticPath(scanner, dropped),
          "javac reported an error in a router configuration file;"
              + " its Router DSL handler sites are unavailable"));
    }
    // CR2-3(b): the marker arm — an erroring file with a route()
    // textual marker that never reached site collection.
    for (Map.Entry<Path, String> error : analysis.errors().entrySet()) {
      Path absolute = error.getKey().toAbsolutePath().normalize();
      if (!reported.add(absolute)) {
        continue;
      }
      SourceMetadataScannerState.SourceFile file =
          scanner.files().stream()
              .filter(candidate -> candidate.path().toAbsolutePath().normalize()
                  .equals(absolute))
              .findFirst()
              .orElse(null);
      if (file == null) {
        continue;
      }
      String masked =
          SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
      if (ROUTE_MARKER.matcher(masked).find()) {
        diagnostics.add(new SemanticCallFacts.Diagnostic(
            "router_scan_source_error",
            ServiceLoaderDescriptorScanner.diagnosticPath(scanner, absolute),
            "javac reported an error in a file carrying a Router DSL"
                + " route( marker; its Router registration is unavailable"));
      }
    }
    if (analysis.failure() != null) {
      diagnostics.add(new SemanticCallFacts.Diagnostic(
          "router_scan_failure",
          "selected-sources",
          analysis.failure().code() + ": " + analysis.failure().detail()
              + "; Router DSL handler sites are unavailable"));
    }
    return List.copyOf(diagnostics);
  }

  /** CR2-3(b): the route() textual marker (the '.' dropped so the qualified form matches). */
  private static final java.util.regex.Pattern ROUTE_MARKER =
      java.util.regex.Pattern.compile(
          "(?<![\\p{javaJavaIdentifierPart}])route\\s*\\(");

  /** Returns the source files javac rejected and the reason recorded for each. */
  static Map<Path, String> errors(SourceMetadataScanner scanner) {
    return analysis(scanner).map(Analysis::errors).orElse(Map.of());
  }

  /** Returns a compile-wide failure that is not attributable to one source file. */
  static Optional<Failure> failure(SourceMetadataScanner scanner) {
    return analysis(scanner).map(Analysis::failure);
  }

  private static Optional<Analysis> analysis(SourceMetadataScanner scanner) {
    return CACHE.computeIfAbsent(scanner, JavacRegistrationCallSiteResolver::resolveSites);
  }

  private static Optional<Analysis> resolveSites(SourceMetadataScanner scanner) {
    try {
      return Optional.of(compile(scanner));
    } catch (IOException | IllegalArgumentException error) {
      return Optional.of(new Analysis(Map.of(), Map.of(), java.util.Set.of(), Map.of(),
          new Failure("javac_source_error", "javac could not analyze the selected sources")));
    } catch (IllegalStateException error) {
      // Fail-closed on javac-INTERNAL errors (the #267 receipt: a corrupt
      // .jar classpath entry makes JavacTaskImpl.analyze throw an
      // IllegalStateException wrapping an internal NPE — AnalysisContext
      // LoaderTest.loadsVpeContextAndPreservesBuildAndProvenanceHandoff).
      // DELIBERATE BREADTH (implementation review round 1, receipted): the
      // catch wraps the whole compile pass, including the SiteScanner/
      // RouterSiteCollector extraction — an IllegalStateException thrown
      // by THIS adapter's own scanning code would also land here and
      // present as the environmental fail-closed diagnostic rather than
      // a crash. That is the safe direction (fail-closed, the miss stays
      // visible), and the generated matrix cells keep scanning-code
      // regressions from hiding here; narrowing to the javac-internal
      // calls alone would re-open a crash path for javac throws raised
      // DURING extraction (trees.getPath/getElement), which are
      // javac-internal too. The resolver's contract is fail-closed,
      // never crash-the-scan: an empty sites map plus the failure
      // diagnostic keeps the miss visible (the SL lane downgrades to
      // POSSIBLE; routerFacts mints nothing) — the incomplete-scan-
      // visibility rule.
      return Optional.of(new Analysis(Map.of(), Map.of(), java.util.Set.of(), Map.of(),
          new Failure("javac_source_error", "javac failed internally; call sites are unavailable")));
    }
  }

  private static boolean causedByStackOverflow(Throwable error) {
    for (Throwable cause = error.getCause(); cause != null; cause = cause.getCause()) {
      if (cause instanceof StackOverflowError) {
        return true;
      }
    }
    return false;
  }

  private static Analysis compile(SourceMetadataScanner scanner) throws IOException {
    JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
    if (compiler == null) {
      return new Analysis(Map.of(), Map.of(), java.util.Set.of(), Map.of(), new Failure(
          "javac_unavailable", "javac is not available; ServiceLoader sites cannot be resolved"));
    }
    if (scanner.files().isEmpty()) {
      return new Analysis(Map.of(), Map.of(), java.util.Set.of(), Map.of(), null);
    }
    DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
    try (StandardJavaFileManager manager =
        compiler.getStandardFileManager(diagnostics, Locale.ROOT, StandardCharsets.UTF_8)) {
      List<JavaFileObject> units = new ArrayList<>();
      for (SourceMetadataScanner.SourceFile file : scanner.files()) {
        units.add(new TextSource(file.path().toUri(), file.source()));
      }
      JavacTask task = (JavacTask) compiler.getTask(
          null, manager, diagnostics, options(scanner), null, units);
      Iterable<? extends CompilationUnitTree> parsed = task.parse();
      analyze(task);
      List<Diagnostic<? extends JavaFileObject>> capturedDiagnostics =
          List.copyOf(diagnostics.getDiagnostics());
      boolean globalError = capturedDiagnostics.stream()
          .anyMatch(item -> item.getKind() == Diagnostic.Kind.ERROR && item.getSource() == null);
      boolean unaddressableError = hasUnaddressableError(capturedDiagnostics);
      if (globalError) {
        return new Analysis(Map.of(), Map.of(), java.util.Set.of(), Map.of(), new Failure(
            "javac_global_error", "javac reported a global error; ServiceLoader sites are unavailable"));
      }
      if (unaddressableError) {
        return new Analysis(Map.of(), Map.of(), java.util.Set.of(), Map.of(), new Failure(
            "javac_source_error",
            "javac reported an error in a classpath entry; ServiceLoader sites are unavailable"));
      }
      Map<Path, String> errors = capturedDiagnostics.stream()
          .filter(item -> item.getKind() == Diagnostic.Kind.ERROR)
          .map(item -> sourcePath(item.getSource()))
          .filter(Objects::nonNull)
          .distinct()
          .collect(Collectors.toMap(
              path -> path,
              path -> "javac reported an error; ServiceLoader sites in this file are unavailable",
              (first, next) -> first,
              LinkedHashMap::new));
      Trees trees = Trees.instance(task);
      Types types = task.getTypes();
      Elements elements = task.getElements();
      java.util.Set<Path> selectedPaths = scanner.files().stream()
          .map(file -> file.path().toAbsolutePath().normalize())
          .collect(Collectors.toSet());
      SiteScanner siteScanner = new SiteScanner(trees, types, elements, selectedPaths);
      for (CompilationUnitTree unit : parsed) {
        siteScanner.scan(unit, null);
      }
      Map<Path, List<ServiceLoaderCallSite>> safe = new LinkedHashMap<>();
      for (Map.Entry<Path, List<ServiceLoaderCallSite>> entry : siteScanner.sites().entrySet()) {
        if (!errors.containsKey(entry.getKey())) {
          safe.put(entry.getKey(), entry.getValue());
        }
      }
      Map<Path, List<RouterRouteCallSite>> safeRouter = new LinkedHashMap<>();
      java.util.Set<Path> routerDropped = new java.util.HashSet<>(
          siteScanner.routerHandlerErrorDeclines());
      for (Map.Entry<Path, List<RouterRouteCallSite>> entry
          : siteScanner.routerSites().entrySet()) {
        if (!errors.containsKey(entry.getKey())) {
          safeRouter.put(entry.getKey(), entry.getValue());
        } else {
          routerDropped.add(entry.getKey().toAbsolutePath().normalize());
        }
      }
      return new Analysis(Map.copyOf(safe),
          java.util.Collections.unmodifiableMap(new LinkedHashMap<>(safeRouter)),
          java.util.Collections.unmodifiableSet(routerDropped),
          Map.copyOf(errors), null);
    }
  }

  private static void analyze(JavacTask task) throws IOException {
    try {
      task.analyze();
    } catch (IllegalStateException error) {
      if (causedByStackOverflow(error)) {
        throw new IOException("javac exhausted its parser stack", error);
      }
      throw error;
    } catch (StackOverflowError error) {
      throw new IOException("javac exhausted its parser stack", error);
    }
  }

  static boolean hasUnaddressableError(
      List<Diagnostic<? extends JavaFileObject>> diagnostics) {
    return diagnostics.stream().anyMatch(item -> item.getKind() == Diagnostic.Kind.ERROR
        && item.getSource() != null && sourcePath(item.getSource()) == null);
  }

  static Path sourcePath(JavaFileObject source) {
    if (source == null) {
      return null;
    }
    try {
      return Path.of(source.toUri()).toAbsolutePath().normalize();
    } catch (IllegalArgumentException | FileSystemNotFoundException | SecurityException error) {
      // Classpath diagnostics point at jar entries (jar:file:...!/...); the
      // default filesystem cannot map them. Treat them as file-less so the
      // scan fails closed instead of aborting.
      return null;
    }
  }

  private static List<String> options(SourceMetadataScanner scanner) {
    List<String> options = new ArrayList<>();
    options.add("-proc:none");
    options.add("-encoding");
    options.add("UTF-8");
    // #280 R17 fresh-eyes finding 2 sibling sweep (ported to the
    // #267-renamed class at rebase): javac's Log caps reported errors
    // at 100 by default, so a sibling unit's error flood could leave a
    // degraded file's parse errors recorded NOWHERE — the per-file
    // `errors` exclusion map would miss the file and its partial-tree
    // sites would read safe with no diagnostic (false-DEFINITE
    // direction, the primary bug class; probed on the pinned JDK 17:
    // default caps at exactly 100 diagnostics, -Xmaxerrs 10000
    // records the degraded file's error). The receipted tradeoff:
    // diagnostic memory bounded by the -Xmaxerrs value on
    // pathologically-broken trees.
    options.add("-Xmaxerrs");
    options.add("10000");
    options.add("-Xmaxwarns");
    options.add("10000");
    if (scanner.context.javaRelease() > 0) {
      int release = Math.min(scanner.context.javaRelease(), Runtime.version().feature());
      options.add("--release");
      options.add(Integer.toString(release));
    }
    List<Path> classpath = new ArrayList<>(scanner.context.dependencyClasspath());
    classpath.add(scanner.context.applicationClasses());
    if (!classpath.isEmpty()) {
      options.add("-classpath");
      options.add(String.join(File.pathSeparator,
          classpath.stream().map(Path::toString).toList()));
    }
    return List.copyOf(options);
  }


  /**
   * The #267 Router DSL arm (the HANDLER_METHOD_REFERENCE rows): the
   * 2-arg route overload whose second parameter erases to the row's
   * handler functional interface, bound to a TYPE-QUALIFIED method
   * reference (an inline lambda binds no member identity — the pinned
   * residual, #275). The handler's enclosing type must originate from
   * a SELECTED source unit (the provenance rule — a class-file element
   * has no source anchor for the handler_method evidence, #276) and
   * the ROUTER_BEAN_RETURN gate must pass (the enclosing method's
   * return erasure, the @Bean mirror, the component-family mirror).
   * PMD-fallback placement (PLAN-267 §8): the router logic is its own
   * class, beside the SiteScanner, so neither trips the GodClass
   * ceiling.
   */
  private static final class RouterSiteCollector {
    private final Trees trees;
    private final Types types;
    private final Elements elements;
    private final java.util.Set<Path> selectedPaths;
    private final Map<Path, List<RouterRouteCallSite>> sites = new LinkedHashMap<>();
    /**
     * CR-M5 (CodeRabbit round 1): the files whose javac errors cost
     * router sites — the handler files whose error-typed signatures
     * declined a site (CR-M4). Surfaced by {@code routerDiagnostics}
     * so the miss is never a silent clean scan (the AGENTS
     * incomplete-scan-visibility rule).
     */
    private final java.util.Set<Path> handlerErrorDeclines = new java.util.HashSet<>();

    RouterSiteCollector(Trees trees, Types types, Elements elements,
        java.util.Set<Path> selectedPaths) {
      this.trees = trees;
      this.types = types;
      this.elements = elements;
      this.selectedPaths = selectedPaths;
    }

    java.util.Set<Path> handlerErrorDeclines() {
      return java.util.Set.copyOf(handlerErrorDeclines);
    }

    Map<Path, List<RouterRouteCallSite>> sites() {
      // DETERMINISTIC ORDER (implementation review round 3): the files are
      // sorted by path and the per-file lists by line, so the downstream
      // byHandler grouping, the anchor selection, and the fact-id digest
      // inputs are contractual, never Map.copyOf hash-iteration order.
      // CR-M3 (CodeRabbit round 1): the bound signature joins the
      // tie-break so two same-line overloads order deterministically.
      Map<Path, List<RouterRouteCallSite>> result = new LinkedHashMap<>();
      List<Path> files = new ArrayList<>(this.sites.keySet());
      files.sort(Path::compareTo);
      for (Path file : files) {
        List<RouterRouteCallSite> sorted = new ArrayList<>(this.sites.get(file));
        sorted.sort(Comparator.comparingInt(RouterRouteCallSite::line)
            .thenComparing(site -> site.handlerMember())
            .thenComparing(site -> site.handlerSignature())
            .thenComparing(site -> site.receiverFqn()));
        result.put(file, List.copyOf(sorted));
      }
      return java.util.Collections.unmodifiableMap(result);
    }

    /** True when the invoked element is the row's receiver method (owner FQN + method name). */
    static boolean isReceiverMethod(
        Element method, RegistrationCallSiteRegistry.RegistrationCallSiteRow row) {
      if (method == null
          || method.getKind() != ElementKind.METHOD
          || !method.getSimpleName().contentEquals(row.method())) {
        return false;
      }
      Element owner = method.getEnclosingElement();
      return owner instanceof TypeElement type
          && row.receiverFqn().contentEquals(type.getQualifiedName());
    }

    void route(MethodInvocationTree node, TreePath path, Element invoked,
        RegistrationCallSiteRegistry.RegistrationCallSiteRow row) {
      if (!(invoked instanceof ExecutableElement executable)
          || !overloadMatches(executable, row)) {
        return;
      }
      if (node.getArguments().size() != 2
          || !(node.getArguments().get(1)
              instanceof MemberReferenceTree reference)) {
        return;
      }
      ExecutableElement handler = handlerElement(path, reference);
      if (handler == null || !(handler.getEnclosingElement()
          instanceof TypeElement handlerOwner)) {
        return;
      }
      // CR-M4 (CodeRabbit round 1): reject handlers with UNRESOLVED
      // signatures — javac hands back an ExecutableElement even when
      // the handler's own file declares the error (a static Missing
      // return), and the config-file filter cannot see it. The
      // error-decline precedent is the SL class-literal arm's mirror
      // check. The handler's file is recorded for the CR-M5
      // diagnostics.
      TreePath handlerPath = handlerPath(handlerOwner);
      if (signatureUnresolved(handler)) {
        recordHandlerErrorDecline(handlerPath);
        return;
      }
      if (handlerPath == null) {
        return;
      }
      Path handlerSource = handlerSource(handlerPath);
      if (handlerSource == null || !selectedPaths.contains(handlerSource)) {
        return;
      }
      if (!routerBeanReturnGate(path, row)) {
        return;
      }
      addSite(node, path, row, handler, handlerOwner, handlerPath, handlerSource);
    }

    /** The 2-arg route overload whose second parameter erases to the row's handler interface. */
    private boolean overloadMatches(
        ExecutableElement executable,
        RegistrationCallSiteRegistry.RegistrationCallSiteRow row) {
      return executable.getParameters().size() == 2
          && row.handlerInterfaceFqn().equals(
              types.erasure(executable.getParameters().get(1).asType()).toString());
    }

    /** CR-M4/CR-M5: record the handler file whose error-typed signature declined a site. */
    private void recordHandlerErrorDecline(TreePath handlerPath) {
      if (handlerPath == null) {
        return;
      }
      try {
        handlerErrorDeclines.add(Path.of(handlerPath.getCompilationUnit()
            .getSourceFile().toUri()).toAbsolutePath().normalize());
      } catch (IllegalArgumentException error) {
        // Unmappable URI (jar: scheme): the diagnostic set simply omits
        // it — the site decline itself is unaffected (no action needed;
        // the AGENTS empty-catch discipline is this explicit no-op).
        java.util.Objects.requireNonNull(error); // documented no-op
      }
    }

    /** CR-M4/CR2-4: TRUE when the handler's signature is unresolved anywhere (recursively). */
    private boolean signatureUnresolved(ExecutableElement handler) {
      if (UnresolvedSignature.contains(types, handler.getReturnType())) {
        return true;
      }
      for (javax.lang.model.element.VariableElement parameter
          : handler.getParameters()) {
        if (UnresolvedSignature.contains(types, parameter.asType())) {
          return true;
        }
      }
      return false;
    }

    /**
     * CR2-4 (CodeRabbit round 2): the RECURSIVE error-type walk — a
     * generic wrapper around an unresolvable type (Mono&lt;Missing&gt;)
     * is top-level DECLARED with an ERROR type argument; the walk
     * covers DECLARED type arguments, ARRAY components, WILDCARD
     * bounds, TYPEVAR upper bounds, and INTERSECTION components (the
     * AGENTS derive-the-matrix closure, PLAN-267 §11.1). Extracted to
     * its own class (the pre-declared PMD-fallback placement,
     * PLAN-267 §8 — the collector's WMC crossed the GodClass ceiling
     * when the CR2 folds grew it).
     */
    private static final class UnresolvedSignature {
      static boolean contains(Types types, javax.lang.model.type.TypeMirror type) {
        // The types parameter is kept at the seam for future
        // type-binding checks; the current walk is kind-based only
        // (the UnusedPrivateField finding was receipted at extraction).
        // The VISITED set guards the F-bounded type-variable cycle
        // (impl review round 2: <T extends Comparable<T>> recursed
        // infinitely — an identity-based set breaks the cycle, the
        // safe direction).
        return check(type, new java.util.IdentityHashMap<>());
      }

      private static boolean check(
          javax.lang.model.type.TypeMirror type,
          java.util.IdentityHashMap<javax.lang.model.type.TypeMirror, Boolean> visited) {
        if (type == null) {
          return false;
        }
        if (type.getKind() == TypeKind.ERROR) {
          return true;
        }
        if (visited.put(type, Boolean.TRUE) != null) {
          return false;
        }
        if (type instanceof javax.lang.model.type.DeclaredType declared) {
          // CR5-1 (CodeRabbit round 5, PLAN-267 §13): a nested handler
          // return type (Outer&lt;Missing&gt;.Inner) carries the ERROR
          // argument in getEnclosingType(), NOT in its own arguments —
          // Inner's mirror is top-level DECLARED with zero type
          // arguments. A non-inner type's enclosing mirror is a
          // NONE-kind NoType the walk returns false on, and the visited
          // set breaks any cyclic enclosure.
          return check(declared.getEnclosingType(), visited)
              || declaredArguments(declared, visited);
        }
        if (type instanceof javax.lang.model.type.ArrayType array) {
          return check(array.getComponentType(), visited);
        }
        if (type instanceof javax.lang.model.type.WildcardType wildcard) {
          return check(wildcard.getExtendsBound(), visited)
              || check(wildcard.getSuperBound(), visited);
        }
        if (type instanceof javax.lang.model.type.TypeVariable variable) {
          return check(variable.getUpperBound(), visited);
        }
        if (type instanceof javax.lang.model.type.IntersectionType intersection) {
          return intersectionBounds(intersection, visited);
        }
        return false;
      }

      private static boolean declaredArguments(
          javax.lang.model.type.DeclaredType declared,
          java.util.IdentityHashMap<javax.lang.model.type.TypeMirror, Boolean> visited) {
        for (javax.lang.model.type.TypeMirror argument : declared.getTypeArguments()) {
          if (check(argument, visited)) {
            return true;
          }
        }
        return false;
      }

      private static boolean intersectionBounds(
          javax.lang.model.type.IntersectionType intersection,
          java.util.IdentityHashMap<javax.lang.model.type.TypeMirror, Boolean> visited) {
        for (javax.lang.model.type.TypeMirror bound : intersection.getBounds()) {
          if (check(bound, visited)) {
            return true;
          }
        }
        return false;
      }
    }

    private ExecutableElement handlerElement(TreePath path, MemberReferenceTree reference) {
      Element element = trees.getElement(new TreePath(path, reference));
      if (!(element instanceof ExecutableElement handler)
          || handler.getKind() != ElementKind.METHOD) {
        return null;
      }
      return handler;
    }

    /**
     * The provenance rule: only a SELECTED source unit anchors the
     * handler_method evidence; a class-file/jar-origin element has no
     * Trees path (javac's getPath is source-only — the defensive catch
     * follows the AdvisoryJavac* precedent for javac-internal throws).
     */
    @SuppressWarnings("PMD.AvoidCatchingGenericException")
    private TreePath handlerPath(TypeElement handlerOwner) {
      try {
        return trees.getPath(handlerOwner);
      } catch (RuntimeException error) {
        return null;
      }
    }

    private Path handlerSource(TreePath handlerPath) {
      try {
        return Path.of(handlerPath.getCompilationUnit()
            .getSourceFile().toUri()).toAbsolutePath().normalize();
      } catch (IllegalArgumentException error) {
        return null;
      }
    }

    private boolean routerBeanReturnGate(
        TreePath invocationPath,
        RegistrationCallSiteRegistry.RegistrationCallSiteRow row) {
      return RouterBeanReturnGate.passes(trees, types, invocationPath, row);
    }

    private void addSite(
        MethodInvocationTree node,
        TreePath path,
        RegistrationCallSiteRegistry.RegistrationCallSiteRow row,
        ExecutableElement handler,
        TypeElement handlerOwner,
        TreePath handlerPath,
        Path handlerSource) {
      new RouterSiteEmitter(trees, types, elements, sites)
          .emit(node, path, row, handler, handlerOwner, handlerPath, handlerSource);
    }
  }


  /**
   * The CR-M3 site emission (extracted beside the collector — the
   * pre-declared PMD-fallback placement, PLAN-267 §8): builds the
   * {@link RouterRouteCallSite} with the BOUND SIGNATURE (the erased
   * parameter types joined with ';' — two overloads sharing one
   * binaryName#name stay distinct; the fact grouping and the fact id
   * consume it, the DISPLAY callee keeps binaryName#name) and records
   * it against the config file.
   */
  private static final class RouterSiteEmitter {
    private final Trees trees;
    private final Types types;
    private final Elements elements;
    private final Map<Path, List<RouterRouteCallSite>> sites;

    RouterSiteEmitter(Trees trees, Types types, Elements elements,
        Map<Path, List<RouterRouteCallSite>> sites) {
      this.trees = trees;
      this.types = types;
      this.elements = elements;
      this.sites = sites;
    }

    void emit(
        MethodInvocationTree node,
        TreePath path,
        RegistrationCallSiteRegistry.RegistrationCallSiteRow row,
        ExecutableElement handler,
        TypeElement handlerOwner,
        TreePath handlerPath,
        Path handlerSource) {
      long position = trees.getSourcePositions()
          .getStartPosition(path.getCompilationUnit(), path.getLeaf());
      if (position < 0) {
        return;
      }
      String binaryName = elements.getBinaryName(handlerOwner).toString();
      if (binaryName.isEmpty()) {
        return;
      }
      CompilationUnitTree unit = path.getCompilationUnit();
      Path file = Path.of(unit.getSourceFile().toUri()).normalize();
      int line = (int) unit.getLineMap().getLineNumber(position);
      StringBuilder signature = new StringBuilder();
      for (javax.lang.model.element.VariableElement parameter
          : handler.getParameters()) {
        if (signature.length() > 0) {
          signature.append(';');
        }
        signature.append(types.erasure(parameter.asType()).toString());
      }
      com.sun.source.tree.MethodTree handlerTree = trees.getTree(handler);
      int handlerLine = handlerTree == null ? 0
          : (int) handlerPath.getCompilationUnit().getLineMap().getLineNumber(
              trees.getSourcePositions().getStartPosition(
                  handlerPath.getCompilationUnit(), handlerTree));
      sites.computeIfAbsent(file, ignored -> new ArrayList<>())
          .add(new RouterRouteCallSite(
              file, line, spelling(path, position, row),
              binaryName + "#" + handler.getSimpleName(),
              signature.toString(),
              handlerSource, handlerLine, row.receiverFqn()));
    }

    private String spelling(
        TreePath path, long position,
        RegistrationCallSiteRegistry.RegistrationCallSiteRow row) {
      long endPosition = trees.getSourcePositions()
          .getEndPosition(path.getCompilationUnit(), path.getLeaf());
      try {
        // CR5-2 (CodeRabbit round 5, PLAN-267 §13): the literal-aware
        // normalizer — whitespace collapses ONLY outside string/char/
        // text-block literals, so two route literals differing only in
        // interior whitespace keep distinct evidence spellings.
        return endPosition > position
            ? JavaSourceText.normalizeLiteralAware(
                path.getCompilationUnit().getSourceFile().getCharContent(true)
                    .subSequence((int) position, (int) endPosition).toString())
            : row.method();
      } catch (IOException error) {
        return row.method();
      }
    }
  }

  /**
   * The ROUTER_BEAN_RETURN gate (the quartz gate structure,
   * decline-safe direction), extracted to its own class (the
   * pre-declared PMD-fallback placement, PLAN-267 §8: the collector's
   * WMC crossed the GodClass threshold when the CR folds grew it):
   * the enclosing method's return-type erasure equals the row's
   * RouterFunction FQN, the method carries the canonical Spring @Bean
   * annotation (an FQN mirror match is canonical identity BY
   * CONSTRUCTION — the #197 javac-bound lineage), and the declaring
   * type carries a component-family annotation. Helper/test-file
   * route() calls mint nothing.
   */
  private static final class RouterBeanReturnGate {
    private final Trees trees;
    private final Types types;

    private RouterBeanReturnGate(Trees trees, Types types) {
      this.trees = trees;
      this.types = types;
    }

    static boolean passes(
        Trees trees, Types types, TreePath invocationPath,
        RegistrationCallSiteRegistry.RegistrationCallSiteRow row) {
      return new RouterBeanReturnGate(trees, types)
          .check(invocationPath, row);
    }

    private boolean check(
        TreePath invocationPath,
        RegistrationCallSiteRegistry.RegistrationCallSiteRow row) {
      TreePath current = enclosingMethod(invocationPath);
      if (current == null) {
        return false;
      }
      Element methodElement = trees.getElement(current);
      if (!(methodElement instanceof ExecutableElement method)) {
        return false;
      }
      if (!row.gateReturnFqn().equals(
          types.erasure(method.getReturnType()).toString())) {
        return false;
      }
      if (!hasAnnotation(method, SPRING_BEAN_ANNOTATION)) {
        return false;
      }
      return method.getEnclosingElement() instanceof TypeElement owner
          && owner.getAnnotationMirrors().stream()
              .anyMatch(mirror -> ROUTER_COMPONENT_FAMILY.contains(
                  mirror.getAnnotationType().toString()));
    }

    private static TreePath enclosingMethod(TreePath invocationPath) {
      TreePath current = invocationPath;
      while (current != null && !(current.getLeaf()
          instanceof com.sun.source.tree.MethodTree)) {
        current = current.getParentPath();
      }
      return current;
    }

    private static boolean hasAnnotation(
        ExecutableElement method, String annotationFqn) {
      return method.getAnnotationMirrors().stream()
          .anyMatch(mirror -> annotationFqn.equals(
              mirror.getAnnotationType().toString()));
    }
  }

  private static final class TextSource extends SimpleJavaFileObject {
    private final String source;

    TextSource(URI uri, String source) {
      super(uri, JavaFileObject.Kind.SOURCE);
      this.source = source;
    }

    @Override
    public CharSequence getCharContent(boolean ignoreEncodingErrors) {
      return source;
    }
  }

  private static final class SiteScanner extends TreePathScanner<Void, Void> {
    private final Trees trees;
    private final Types types;
    private final Elements elements;
    private final Map<Path, List<ServiceLoaderCallSite>> sites = new LinkedHashMap<>();
    private final RouterSiteCollector routerCollector;

    SiteScanner(Trees trees, Types types, Elements elements,
        java.util.Set<Path> selectedPaths) {
      this.trees = trees;
      this.types = types;
      this.elements = elements;
      this.routerCollector = new RouterSiteCollector(
          trees, types, elements, selectedPaths);
    }

    Map<Path, List<ServiceLoaderCallSite>> sites() {
      Map<Path, List<ServiceLoaderCallSite>> result = new LinkedHashMap<>();
      for (Map.Entry<Path, List<ServiceLoaderCallSite>> entry : sites.entrySet()) {
        List<ServiceLoaderCallSite> sorted = new ArrayList<>(entry.getValue());
        sorted.sort(Comparator.comparingInt(ServiceLoaderCallSite::offset));
        result.put(entry.getKey(), List.copyOf(sorted));
      }
      return Map.copyOf(result);
    }

    Map<Path, List<RouterRouteCallSite>> routerSites() {
      return routerCollector.sites();
    }

    /** CR-M5: the handler files whose error-typed signatures declined router sites. */
    java.util.Set<Path> routerHandlerErrorDeclines() {
      return routerCollector.handlerErrorDeclines();
    }

    @Override
    public Void visitMethodInvocation(MethodInvocationTree node, Void unused) {
      TreePath path = getCurrentPath();
      ExpressionTree select = node.getMethodSelect();
      // CR-M2 (CodeRabbit round 1): a static-imported route(...) is an
      // IDENTIFIER select — the Router rows accept it; the bound-owner
      // FQN and overload checks still decline lookalikes. The
      // ServiceLoader fast path keeps its exact pre-#267 syntax gate
      // (MemberSelectTree ONLY — a static-imported load stays a
      // missed-site residual, the §4.2 N=1 disclosure, behavior
      // identity).
      String identifier;
      if (select instanceof MemberSelectTree memberSelect) {
        identifier = memberSelect.getIdentifier().toString();
      } else if (select instanceof com.sun.source.tree.IdentifierTree idSelect) {
        identifier = idSelect.getName().toString();
      } else {
        return super.visitMethodInvocation(node, unused);
      }
      Element invoked = null;
      boolean serviceLoaderCall =
          select instanceof MemberSelectTree && identifier.equals(LOAD);
      if (serviceLoaderCall) {
        invoked = trees.getElement(new TreePath(path, select));
        serviceLoaderCall = isServiceLoaderLoad(invoked);
      }
      if (serviceLoaderCall) {
        visitServiceLoaderLoad(node, path);
        return super.visitMethodInvocation(node, unused);
      }
      for (RegistrationCallSiteRegistry.RegistrationCallSiteRow row
          : JAVAC_ROWS) {
        if (row.argument()
                != RegistrationCallSiteRegistry.ArgumentShape.HANDLER_METHOD_REFERENCE
            || !identifier.equals(row.method())) {
          continue;
        }
        if (invoked == null) {
          invoked = trees.getElement(new TreePath(path, select));
        }
        if (RouterSiteCollector.isReceiverMethod(invoked, row)) {
          routerCollector.route(node, path, invoked, row);
        }
      }
      return super.visitMethodInvocation(node, unused);
    }

    /** The pre-#267 ServiceLoader.load site logic, kept verbatim (behavior identity). */
    private void visitServiceLoaderLoad(MethodInvocationTree node, TreePath path) {
      String serviceType = null;
      int classLiteralIndex = -1;
      for (int index = 0; index < node.getArguments().size(); index++) {
        serviceType = classLiteralType(path, List.of(node.getArguments().get(index)));
        if (serviceType != null) {
          classLiteralIndex = index;
          break;
        }
      }
      if (classLiteralIndex != 0) {
        // The module-layer overload does not discover classpath providers.
        return;
      }
      long position = startPosition(path);
      if (position < 0) {
        return;
      }
      CompilationUnitTree unit = path.getCompilationUnit();
      Path file = Path.of(unit.getSourceFile().toUri()).normalize();
      int line = (int) unit.getLineMap().getLineNumber(position);
      boolean explicitClassLoader = node.getArguments().size() == 2
          && classLiteralType(path, List.of(node.getArguments().get(0))) != null;
      sites.computeIfAbsent(file, ignored -> new ArrayList<>()).add(new ServiceLoaderCallSite(
          serviceType, explicitClassLoader, (int) position, line));
    }

    private long startPosition(TreePath path) {
      SourcePositions positions = trees.getSourcePositions();
      return positions.getStartPosition(path.getCompilationUnit(), path.getLeaf());
    }

    private static boolean isServiceLoaderLoad(Element method) {
      if (method == null
          || method.getKind() != ElementKind.METHOD
          || !method.getSimpleName().contentEquals(LOAD)) {
        return false;
      }
      Element owner = method.getEnclosingElement();
      return owner instanceof TypeElement type
          && SERVICE_LOADER.contentEquals(type.getQualifiedName());
    }

    private String classLiteralType(TreePath invocationPath, List<? extends ExpressionTree> arguments) {
      if (arguments.isEmpty() || !(arguments.get(0) instanceof MemberSelectTree select)
          || !select.getIdentifier().contentEquals("class")) {
        return null;
      }
      TreePath argumentPath = new TreePath(invocationPath, arguments.get(0));
      TypeMirror mirror = trees.getTypeMirror(new TreePath(argumentPath, select.getExpression()));
      if (mirror == null || mirror.getKind() == TypeKind.ERROR) {
        return null;
      }
      TypeMirror erased = types.erasure(mirror);
      if (erased.getKind() != TypeKind.DECLARED) {
        return null;
      }
      Element element = ((DeclaredType) erased).asElement();
      if (!(element instanceof TypeElement type)
          || type.getNestingKind() == javax.lang.model.element.NestingKind.ANONYMOUS) {
        return null;
      }
      String binary = elements.getBinaryName(type).toString();
      return binary.isEmpty() ? null : binary;
    }
  }
}
