package com.projectlightpath.analysis.java;

import com.projectlightpath.analysis.java.SourceMetadataScannerState.MethodInfo;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.Route;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.SourceFile;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.TypeInfo;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Responsibility layer for bounded framework source scanning. */
final class FrameworkRouteScanning {
  private FrameworkRouteScanning() {}


    private record RouteMethodRequest(
        SourceMetadataScanner scanner,
        AnalysisContext.Framework framework,
        SourceFile file,
        String classBlock,
        boolean quarkusClassPath,
        List<String> classPaths,
        List<String> classHttpMethods,
        MethodInfo method,
        JavacAbstentionEvidence classValuesAbstention) {}

    private record RouteAnnotationRequest(
        SourceMetadataScanner scanner,
        AnalysisContext.Framework framework,
        SourceFile file,
        String classBlock,
        boolean quarkusClassPath,
        List<String> classPaths,
        List<String> classHttpMethods,
        MethodInfo method,
        String methodOwner,
        String annotationName,
        List<JavacSourceSymbolIndex.AnnotationInfo> classMirrors,
        List<JavacSourceSymbolIndex.AnnotationInfo> methodMirrors,
        JavacAbstentionEvidence classValuesAbstention) {}

    private record RouteVariantsRequest(
        SourceMetadataScanner scanner,
        AnalysisContext.Framework framework,
        SourceFile file,
        String classBlock,
        MethodInfo method,
        String annotationName,
        List<String> httpMethods,
        List<String> classPaths,
        List<String> methodPaths,
        List<String> consumes,
        List<String> produces,
        List<String> headers,
        List<String> parameters,
        JavacAbstentionEvidence valuesAbstention) {}

    static List<Route> routes(
        SourceMetadataScanner scanner, AnalysisContext.Framework framework) {
      List<Route> result = new ArrayList<>();
      for (SourceFile file : scanner.files()) {
        result.addAll(routesForFile(scanner, framework, file));
      }
      return List.copyOf(result);
    }

    private static List<Route> routesForFile(
        SourceMetadataScanner scanner,
        AnalysisContext.Framework framework,
        SourceFile file) {
      JavacFrameworkAnnotations javac = JavacFrameworkAnnotations.of(scanner);
      String classBlock = file.classAnnotationBlock();
      // #262 registry pilot: the class gate consults the Path
      // ROUTE_CLASS_GATE row (header form, owner = the top-level type)
      // — a demo.Path lookalike never arms the lane, and the adapter's
      // always-mask invariant keeps @Wrap(@Path) VALUEs out of the gate.
      boolean quarkusClassPath = AnnotationSurfaceRegistry.surfaceDeclared(
          scanner,
          AnnotationSurfaceRegistry.row(
              AnnotationSurfaceRegistry.Kind.ROUTE_CLASS_GATE, "Path"),
          file, file.typeName(), classBlock);
      boolean springController = framework == AnalysisContext.Framework.SPRING_BOOT
          && scanner.canonicalSpringAnnotation(file, classBlock, "RestController");
      List<JavacSourceSymbolIndex.AnnotationInfo> classMirrors =
          javac.typeAnnotations(file).orElse(List.of());
      // Issue #209 slice 3: the class-level values questions are asked
      // ONCE here (value plus the unprovable-conflict flag) — the
      // classIsRouteable gate consumes the computed list instead of
      // re-asking, and an unprovable conflict marks every route fact
      // of the class with route_values_mirror_unattributed evidence
      // (the first-present merge: class block before method block).
      FrameworkRouteValues.ClassValues classValues =
          FrameworkRouteValues.classValues(
              scanner, framework, file, classBlock, classMirrors);
      if (!classIsRouteable(
          scanner, framework, file, classBlock, quarkusClassPath, springController,
          classValues.paths())) {
        return List.of();
      }
      List<String> classPaths = classValues.paths();
      if (classPaths.isEmpty()) {
        classPaths = List.of("");
      }
      List<String> classHttpMethods = classValues.httpMethods();
      List<Route> result = new ArrayList<>();
      TypeInfo topLevelType = scanner.innermostType(file, file.typeDeclarationStart());
      for (MethodInfo method : SourceMetadataScanner.methods(file)) {
        // #159 item 3 (FV11): a method declared inside an anonymous
        // class (or an enum constant body — the anonymous range list
        // covers both) renders its callee through the position-blind
        // factOwner; route selection is TypeInfo-based only
        // (innermostType), so such methods USED to pass and either
        // fabricate a top-level-owner route or crash on a same-id
        // collision. Abstain: the binary owner (Outer$1 / E$1) is
        // unnameable in the text seam. Inclusive bounds
        // (anonymousTypeContaining) catch the first-method-at-brace
        // boundary.
        if (SourceMetadataScannerTextLayer15.anonymousTypeContaining(
                file, SourceMetadataScanner.declarationStart(file, method.start())) != null) {
          continue;
        }
        TypeInfo methodType = scanner.innermostType(
            file, SourceMetadataScanner.declarationStart(file, method.start()));
        if (topLevelType == null || methodType == null
            || methodType.start() != topLevelType.start()) {
          continue;
        }
        result.addAll(routesForMethod(new RouteMethodRequest(
            scanner,
            framework,
            file,
            classBlock,
            quarkusClassPath,
            classPaths,
            classHttpMethods,
            method,
            classValues.abstention())));
      }
      return result;
    }

    private static boolean classIsRouteable(
        SourceMetadataScanner scanner,
        AnalysisContext.Framework framework,
        SourceFile file,
        String classBlock,
        boolean quarkusClassPath,
        boolean springController,
        List<String> classPaths) {
      if (framework == AnalysisContext.Framework.SPRING_BOOT && !springController) {
        return false;
      }
      if (framework == AnalysisContext.Framework.QUARKUS
          && quarkusClassPath && classPaths.isEmpty()) {
        return false;
      }
      // The wholesale escape decline at the Spring class lane: a
      // qualified canonical class-level mapping the canonical consult
      // dropped (certain on the degradation lane and for escapes
      // OUTSIDE import territory; an import-position escape is
      // javac-grounded and the consult admits — the LOCAL trigger is
      // the blanket approximation, over-declining there: the
      // threading-family residual) would emit the
      // method routes WITHOUT the class prefix — the class's routes
      // suppress instead (a missed route, never a wrong prefix). The
      // probe masks annotation arguments while the consult's parity
      // set counts value-nested occurrences (TextLayer09 masks only
      // comments and string literals) — a value-nested dropped shape
      // evades the probe: miss-direction, the standing mask-
      // divergence residual. The Quarkus lane
      // self-suppresses through the quarkusClassPath requirement in
      // methodPathsAllowed's tail.
      // The unresolved single-static root class carries NO term here
      // (unlike the method lane below): the Spring shapes never reach
      // this trigger (the wrapper-admitted tail guard below returns
      // not-routeable for the pathless shapes), and the Quarkus lane
      // self-suppresses identically — a term would be unreachable
      // dead code (the liveness receipt in the slice's plan).
      if (framework == AnalysisContext.Framework.SPRING_BOOT
          && classPaths.isEmpty()
          && MintArbitrationImportGuards.unicodeEscapePresent(scanner, file)
          && SourceMetadataScanner.carriesQualifiedCanonicalOccurrence(
              SourceMetadataScanner.maskAnnotationArguments(classBlock),
              "RequestMapping",
              SourceMetadataScanner.canonicalSpringAnnotationTypes("RequestMapping"))) {
        return false;
      }
      return framework != AnalysisContext.Framework.SPRING_BOOT
          || !scanner.canonicalSpringAnnotation(file, classBlock, "RequestMapping")
          || !classPaths.isEmpty();
    }

    private static List<Route> routesForMethod(RouteMethodRequest request) {
      SourceMetadataScanner scanner = request.scanner();
      AnalysisContext.Framework framework = request.framework();
      SourceFile file = request.file();
      String classBlock = request.classBlock();
      boolean quarkusClassPath = request.quarkusClassPath();
      List<String> classPaths = request.classPaths();
      List<String> classHttpMethods = request.classHttpMethods();
      MethodInfo method = request.method();
      JavacFrameworkAnnotations javac = JavacFrameworkAnnotations.of(scanner);
      // #262: the method owner (the $-form runtime name, the same value
      // the mirror lookup uses) is computed ONCE for the verb gate, the
      // value arms, and the :344 presence; routeVariants recomputes it
      // for the symbol adds (a pure function, the plan-sanctioned
      // recompute-at-the-call-site shape).
      String methodOwner = scanner.ownerTypeFor(file, method);
      List<JavacSourceSymbolIndex.AnnotationInfo> classMirrors =
          javac.typeAnnotations(file).orElse(List.of());
      List<JavacSourceSymbolIndex.AnnotationInfo> methodMirrors =
          javac.memberAnnotations(
              // #90: the mirror lookup's owner uses the same
              // declarationStart anchor normalization as the
              // routesForFile filter above (which resolves it through
              // innermostType instead of typeContaining), so the pair
              // cannot diverge for a member declared after a nested
              // type.
              methodOwner, method.name(), "method",
              JavacFrameworkAnnotations.parameterArity(method.parameters()))
          .orElse(List.of());
      List<Route> collected = new ArrayList<>();
      for (String annotationName : scanner.routeAnnotations(
          scanner, file, methodOwner, method.annotationBlock(), framework)) {
        collected.addAll(routesForAnnotation(new RouteAnnotationRequest(
            scanner,
            framework,
            file,
            classBlock,
            quarkusClassPath,
            classPaths,
            classHttpMethods,
            method,
            methodOwner,
            annotationName,
            classMirrors,
            methodMirrors,
            request.classValuesAbstention())));
      }
      // CodeRabbit CR-2 (PR #216): the route-candidate dedup merges
      // evidence into the retained candidate instead of discarding the
      // duplicate's marker. The route key is (file, type, method,
      // params, httpMethod, path, constraints), so collisions are
      // within one method's variants; the first candidate is retained
      // (ID, certainty, symbols) and gains the duplicate's marker when
      // it carries none.
      Map<String, Route> byKey = new LinkedHashMap<>();
      for (Route route : collected) {
        String key = SourceMetadataScanner.routeKey(
            route.file(), route.method(), route.httpMethod(), route.path(),
            route.consumes(), route.produces(), route.headers(),
            route.parameters());
        Route retained = byKey.get(key);
        if (retained == null) {
          byKey.put(key, route);
        } else if (!retained.valuesAbstention().present()
            && route.valuesAbstention().present()) {
          byKey.put(key, new Route(
              retained.file(),
              retained.method(),
              retained.httpMethod(),
              retained.path(),
              retained.consumes(),
              retained.produces(),
              retained.headers(),
              retained.parameters(),
              retained.symbols(),
              route.valuesAbstention()));
        }
      }
      return List.copyOf(byKey.values());
    }

    private static List<Route> routesForAnnotation(RouteAnnotationRequest request) {
      SourceMetadataScanner scanner = request.scanner();
      AnalysisContext.Framework framework = request.framework();
      SourceFile file = request.file();
      String classBlock = request.classBlock();
      List<String> classPaths = request.classPaths();
      List<String> classHttpMethods = request.classHttpMethods();
      MethodInfo method = request.method();
      String annotationName = request.annotationName();
      List<JavacSourceSymbolIndex.AnnotationInfo> classMirrors = request.classMirrors();
      List<JavacSourceSymbolIndex.AnnotationInfo> methodMirrors = request.methodMirrors();
      // Issue #209 slice 3: the method-block identity is derived from
      // the SAME ownerTypeFor value the mirror lookup used (plan
      // review round 3, finding 2), and the evidence merge is
      // first-present in the code's call order (class block first).
      String methodIdentity = FrameworkRouteValues.methodIdentity(
          scanner, file, method);
      // CodeRabbit CR-4 (PR #216): two evidence slots across the value
      // kinds — the first CLASS-block abstention and the first
      // METHOD-block abstention are kept separately (within a block,
      // the code's call order); the class slot wins when present (the
      // §3.2 class-before-method rule across kinds), and the
      // class-level paths/http-methods evidence seeds the class slot.
      JavacAbstentionEvidence classSlot = request.classValuesAbstention();
      JavacAbstentionEvidence methodSlot = JavacAbstentionEvidence.NONE;
      List<String> methodHttpMethods = scanner.httpMethods(
          file, method.annotationBlock(), annotationName);
      if ("RequestMapping".equals(annotationName)) {
        JavacFrameworkAnnotationValues.ArgumentsOutcome outcome =
            JavacFrameworkAnnotationValues.argumentsOutcome(
                methodMirrors, file, method.annotationBlock(), annotationName, true);
        methodHttpMethods = JavacFrameworkAnnotationValues
            .requestMappingHttpMethods(methodMirrors, file, method.annotationBlock())
            .orElseGet(() -> scanner.httpMethods(
                file, method.annotationBlock(), annotationName));
        methodSlot = FrameworkRouteValues.firstPresent(methodSlot,
            FrameworkRouteValues.routeAbstention(methodIdentity, outcome.mirrorUnattributed()));
      }
      List<String> httpMethods = scanner.intersectHttpMethods(methodHttpMethods, classHttpMethods);
      if (httpMethods.isEmpty()) {
        return List.of();
      }
      List<String> methodPaths;
      if (framework == AnalysisContext.Framework.QUARKUS) {
        // #262 registry pilot: the Path method-value row (body form,
        // owner = the method owner) supplies BOTH the canonical textual
        // parity set and the canonical mirror set.
        AnnotationSurfaceRegistry.AnnotationSurfaceRow methodPathRow =
            AnnotationSurfaceRegistry.row(
                AnnotationSurfaceRegistry.Kind.ROUTE_METHOD_VALUE, "Path");
        List<String> methodPathArguments = AnnotationSurfaceRegistry
            .surfaceOccurrenceArguments(
                scanner, methodPathRow, file, request.methodOwner(),
                method.annotationBlock());
        JavacFrameworkAnnotationValues.PathValuesOutcome outcome =
            JavacFrameworkAnnotationValues.pathValuesOutcome(
                methodMirrors, "Path", methodPathArguments,
                AnnotationSurfaceRegistry.canonicalSet(methodPathRow));
        // The ladder channel (#316, the T-1 tier of #264): the
        // wildcard-bound method @Path routes through the adjudication
        // seam — PROVEN trusts (the single-type-import arm at this
        // tier; the not-yet-landed rungs stub ABSTAIN until T-6's
        // PROVEN baseline), every other verdict keeps the canonical
        // fallback, and the marker below fires only on UNPROVABLE.
        // Since T-3 (#318) the landed rungs also answer definite
        // SHADOWED (the same-package source/binary namesakes); since
        // T-4 (#319) rungs 2b/4 land (the type-parameter tri-state,
        // the inherited-member walk) —
        // declined, unmarked, like every non-PROVEN verdict.
        List<String> trustedMethodPathArguments =
            AnnotationSurfaceWildcard.ladderTrustedArguments(
                methodPathRow, scanner, file, request.methodOwner(),
                method.annotationBlock(), method);
        List<String> effectiveMethodPathArguments =
            trustedMethodPathArguments != null
                ? trustedMethodPathArguments
                : methodPathArguments;
        methodPaths = outcome.value()
            .orElseGet(() -> AnnotationSurfaceRegistry
                .pathValuesFromArguments(effectiveMethodPathArguments));
        methodSlot = FrameworkRouteValues.firstPresent(methodSlot,
            FrameworkRouteValues.routeAbstention(methodIdentity, outcome.mirrorUnattributed()));
        // The marker fires only when the MIRROR supplied no value (round
        // 3): an authoritative mirror answer resolves the wildcard
        // binding correctly and needs no abstention.
        if (outcome.value().isEmpty()) {
          methodSlot = FrameworkRouteValues.firstPresent(methodSlot,
              AnnotationSurfaceWildcard.ladderAmbiguityEvidence(
                  methodPathRow, scanner, file, request.methodOwner(),
                  method.annotationBlock(), methodIdentity, method));
        }
      } else {
        JavacFrameworkAnnotationValues.ArgumentsOutcome outcome =
            JavacFrameworkAnnotationValues.argumentsOutcome(
                methodMirrors, file, method.annotationBlock(), annotationName, true);
        methodPaths = JavacFrameworkAnnotationValues.mappingPaths(
                methodMirrors, file, method.annotationBlock(), annotationName)
            .orElseGet(() -> scanner.mappingPaths(
                file, method.annotationBlock(), annotationName));
        methodSlot = FrameworkRouteValues.firstPresent(methodSlot,
            FrameworkRouteValues.routeAbstention(methodIdentity, outcome.mirrorUnattributed()));
      }
      if (!methodPathsAllowed(request, methodPaths)) {
        return List.of();
      }
      if (methodPaths.isEmpty()) {
        methodPaths = List.of("");
      }
      FrameworkRouteValues.ValuesQuestion question =
          new FrameworkRouteValues.ValuesQuestion(
              scanner, framework, file, classBlock, method, annotationName,
              classMirrors, methodMirrors);
      FrameworkRouteValues.MediaValues consumes =
          FrameworkRouteValues.mediaValues(question, "consumes");
      FrameworkRouteValues.MediaValues produces =
          FrameworkRouteValues.mediaValues(question, "produces");
      // The wholesale escape decline at the media seam (CR-R12,
      // 5064164911): an escape-dropped qualified canonical METHOD media
      // occurrence with NO mirror answer and an EMPTY textual supply
      // makes the method's true media unattributable — the route
      // suppresses (a missed route, never the inherited class media
      // the method never declared riding the selection criteria).
      // Single-sourced across both frameworks in
      // methodMediaEscapeDeclined (the mirror-answer keying and the
      // supply conjunct included — the out9 3/4 HIGH fix); the CLASS
      // arm stays mark-only (miss-direction). RESIDUALS: a VALUE-LESS
      // qualified spelling suppresses too — wider than the path
      // lane's residual (there the prefix-only route was wrong; here
      // the inherited media could be correct); and a MIXED-SUPPLY
      // shape (a simple occurrence supplies the media beside the
      // dropped qualified one) publishes partial real media with no
      // marker — miss-direction; both ride the owner-gated follow-up
      // family.
      if (consumes.methodEscapeDeclined() || produces.methodEscapeDeclined()) {
        return List.of();
      }
      // The class-media suppression on both frameworks (the
      // CR-R12 mixed-block hole, review-falsified transcoverage): a
      // class block carrying BOTH a simple and a qualified canonical
      // RequestMapping supplies the path from the simple occurrence
      // while the qualified occurrence's media drop empties the class
      // media — the route would publish with silently-unconstrained
      // media. The shape is invalid Java (duplicate non-repeatable
      // annotation, the k357u deliberate-syntax-error precedent) but
      // the textual seam scans it; the route suppresses — never a
      // wrong-media attribute — UNLESS the method supplies its own
      // media (the method-override keeps the route; the conjunct
      // rides the class flag). The flag is single-sourced in
      // mediaValues (the mirror-answered term included — the out10
      // 2/4 HIGH fix; a mirror that answers the class mapping never
      // suppresses); RESIDUAL: a genuinely-absent attribute beside a
      // qualified occurrence suppresses too (the owner-gated
      // value-less restriction family).
      if (consumes.classEscapeDeclined() || produces.classEscapeDeclined()) {
        return List.of();
      }
      classSlot = FrameworkRouteValues.firstPresentMerged(classSlot, consumes.classAbstention());
      methodSlot = FrameworkRouteValues.firstPresentMerged(methodSlot, consumes.methodAbstention());
      classSlot = FrameworkRouteValues.firstPresentMerged(classSlot, produces.classAbstention());
      methodSlot = FrameworkRouteValues.firstPresentMerged(methodSlot, produces.methodAbstention());
      FrameworkRouteValues.ValuesArm headers =
          FrameworkRouteValues.springClassMethodValues(question, "headers");
      FrameworkRouteValues.ValuesArm params =
          FrameworkRouteValues.springClassMethodValues(question, "params");
      classSlot = FrameworkRouteValues.firstPresentMerged(classSlot, headers.classAbstention());
      methodSlot = FrameworkRouteValues.firstPresentMerged(methodSlot, headers.methodAbstention());
      classSlot = FrameworkRouteValues.firstPresentMerged(classSlot, params.classAbstention());
      methodSlot = FrameworkRouteValues.firstPresentMerged(methodSlot, params.methodAbstention());
      // The class-first selection keeps the class identity but unions
      // the method slot's same-code reason snapshot (CodeRabbit round
      // 4 on PR #329 — the wildcard-aware merge).
      JavacAbstentionEvidence abstention =
          FrameworkRouteValues.firstPresentMerged(classSlot, methodSlot);
      return routeVariants(new RouteVariantsRequest(
          scanner,
          framework,
          file,
          classBlock,
          method,
          annotationName,
          httpMethods,
          classPaths,
          methodPaths,
          consumes.values(),
          produces.values(),
          headers.values(),
          params.values(),
          abstention));
    }

    private static boolean methodPathsAllowed(
        RouteAnnotationRequest request, List<String> methodPaths) {
      SourceMetadataScanner scanner = request.scanner();
      AnalysisContext.Framework framework = request.framework();
      MethodInfo method = request.method();
      String annotationName = request.annotationName();
      // #262 registry pilot: the :344 presence consults the Path
      // method-value row's adapter (always-mask; a @Wrap(@Path) VALUE
      // never marks an explicit method path).
      boolean quarkusExplicitPath = framework == AnalysisContext.Framework.QUARKUS
          && AnnotationSurfaceRegistry.surfaceDeclared(
              scanner,
              AnnotationSurfaceRegistry.row(
                  AnnotationSurfaceRegistry.Kind.ROUTE_METHOD_VALUE, "Path"),
              request.file(), request.methodOwner(), method.annotationBlock());
      if (framework == AnalysisContext.Framework.QUARKUS && quarkusExplicitPath
          && methodPaths.isEmpty()) {
        return false;
      }
      if (framework == AnalysisContext.Framework.SPRING_BOOT && methodPaths.isEmpty()
          && JavacFrameworkAnnotationValues.hasExplicitMappingPath(
              request.methodMirrors(), request.file(), method.annotationBlock(), annotationName)
              .orElseGet(() -> scanner.hasExplicitMappingPath(
                  request.file(), method.annotationBlock(), annotationName))) {
        return false;
      }
      if (escapeDeclinedMethodPath(request, methodPaths, annotationName)) {
        return false;
      }
      return framework != AnalysisContext.Framework.QUARKUS || request.quarkusClassPath();
    }

    /**
     * The wholesale escape decline at the route seam: the canonical
     * consult drops every qualified spelling on the degradation lane
     * and for escapes OUTSIDE import territory (an import-position
     * escape is javac-grounded and the consult admits — the LOCAL
     * trigger is the blanket approximation, over-declining there:
     * the threading-family residual), so a
     * qualified canonical occurrence with an empty
     * method-path supply is a DROPPED path, never an absent one —
     * the route suppresses (a missed route, never the degraded
     * class-prefix-only one). RESIDUAL: the probe tests
     * occurrence PRESENCE, so a VALUE-LESS marker spelling (a
     * qualified @GetMapping or @Path carrying no path argument)
     * legitimately supplies nothing, yet its class-path-supplied
     * route is suppressed too — the accepted over-decline direction
     * (restricting the probe to value-bearing occurrences is the
     * owner-gated follow-up). The Quarkus probe
     * always reads the PATH-SUPPLYING row (the verb annotations
     * iterate the gate with the same empty supply); the probe masks
     * annotation arguments while the consult's parity set counts
     * value-nested occurrences - a value-nested dropped shape evades
     * the probe: miss-direction, the standing mask-divergence
     * residual.
     */
    private static boolean escapeDeclinedMethodPath(
        RouteAnnotationRequest request, List<String> methodPaths, String annotationName) {
      if (!methodPaths.isEmpty()) {
        return false;
      }
      String probeName = request.framework() == AnalysisContext.Framework.QUARKUS
          ? "Path" : annotationName;
      // The canonical-set authorities differ by arm BY DESIGN: the
      // Quarkus arm always reads the path-supplying row through
      // probeName ("Path" — annotationName itself iterates the verb
      // names here, and the verb iterations share this gate with the
      // same empty supply); the Spring arm reads the same
      // route-annotation registry families
      // (SPRING_*_ANNOTATION_TYPES) that routeAnnotations itself
      // enumerates from, so an unknown name cannot reach this call
      // and the empty-set shape is unreachable.
      Set<String> canonical =
          request.framework() == AnalysisContext.Framework.QUARKUS
              ? AnnotationSurfaceRegistry.canonicalSet(AnnotationSurfaceRegistry.row(
                  AnnotationSurfaceRegistry.Kind.ROUTE_METHOD_VALUE, probeName))
              : SourceMetadataScanner.canonicalSpringAnnotationTypes(probeName);
      // The consult-blindness classes, this arm's own views: the
      // blanket escape trigger (the by-design over-decline) OR the
      // unresolved single-static root of the probe's canonical set
      // (the open-world class — a dependency-gap holder is textually
      // indistinguishable from the type form, so the scanner-backed
      // supply's drop leaves the method's true paths unprovable and
      // the route must not mint degraded). The Spring branch of the
      // unresolved term is inert (the wrapper-admitted supply keeps
      // methodPaths non-empty for literal shapes, the explicit-path
      // guard covers the non-literal ones, and the value-less marker
      // shape rides the TL13 wrapper residual) — kept for the shared
      // predicate's shape, per the liveness receipt in the slice's
      // plan of record.
      if (!MintArbitrationImportGuards.unicodeEscapePresent(
              request.scanner(), request.file())
          && !MintArbitration.canonicalSetRootUnresolved(
              request.scanner(), request.file(), canonical)) {
        return false;
      }
      return SourceMetadataScanner.carriesQualifiedCanonicalOccurrence(
          SourceMetadataScanner.maskAnnotationArguments(request.method().annotationBlock()),
          probeName, canonical);
    }

    private static List<Route> routeVariants(RouteVariantsRequest request) {
      SourceMetadataScanner scanner = request.scanner();
      AnalysisContext.Framework framework = request.framework();
      SourceFile file = request.file();
      String classBlock = request.classBlock();
      MethodInfo method = request.method();
      String annotationName = request.annotationName();
      List<String> httpMethods = request.httpMethods();
      List<String> classPaths = request.classPaths();
      List<String> methodPaths = request.methodPaths();
      List<String> consumes = request.consumes();
      List<String> produces = request.produces();
      List<String> headers = request.headers();
      List<String> parameters = request.parameters();
      List<Route> result = new ArrayList<>();
      String methodOwner = scanner.ownerTypeFor(file, method);
      for (String httpMethod : httpMethods) {
        for (String classPath : classPaths) {
          for (String methodPath : methodPaths) {
            String path = SourceMetadataScanner.joinPath(classPath, methodPath);
            result.add(new Route(
                file,
                method,
                httpMethod,
                path,
                consumes,
                produces,
                headers,
                parameters,
                scanner.routeSymbols(
                    scanner, file, file.typeName(), methodOwner,
                    classBlock, method.annotationBlock(), framework, annotationName),
                request.valuesAbstention()));
          }
        }
      }
      return result;
    }


}
