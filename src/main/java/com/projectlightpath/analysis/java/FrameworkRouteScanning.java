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
      // The null sentinel's contract (the recall-9 doc): null means
      // the non-Quarkus arm never computed the trusted list — the
      // mint-guard's first conjunct encodes "non-Quarkus drops"; a
      // future framework joining this ladder must scope the variable
      // to its branch or the guard's meaning silently changes.
      List<String> trustedMethodPathArguments = null;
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
        // tier; rung 8's PROVEN baseline landed at T-6 (#321) with its
        // PROVEN baseline), every other verdict keeps the canonical
        // fallback, and the marker below fires on UNPROVABLE — and,
        // since the round-5 fold, on the PROVEN-with-nested-leak
        // decline for WILDCARD-BOUND bindings (an explicit
        // single-type-import PROVEN carries no marker since the
        // round-10 fold; the wrapper's value is never the site's).
        // Since T-3 (#318) the landed rungs also answer definite
        // SHADOWED (the same-package source/binary namesakes); since
        // T-4 (#319) rungs 2b/4 land (the type-parameter tri-state,
        // the inherited-member walk) —
        // declined, unmarked, like every non-PROVEN verdict.
        trustedMethodPathArguments =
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
      boolean quarkusExplicitPath =
          framework == AnalysisContext.Framework.QUARKUS
              && AnnotationSurfaceRegistry.surfaceDeclared(
                  scanner,
                  AnnotationSurfaceRegistry.row(
                      AnnotationSurfaceRegistry.Kind.ROUTE_METHOD_VALUE,
                      "Path"),
                  request.file(), request.methodOwner(),
                  method.annotationBlock());
      // The OCR pass-3 LOW fold: the explicit-path consult runs ONCE
      // — methodPathsAllowed and the declined branch below both
      // consume the same boolean (the former re-derived it inside a
      // helper, a duplicate registry lookup per decline).
      if (!methodPathsAllowed(request, methodPaths,
          quarkusExplicitPath)) {
        // The round-20 fold (thread 5023740787): the declined branch
        // KEEPS the row when the METHOD-LANE SENTINEL declined the
        // trusted arguments (the empty-list signal — the finding's
        // exact trigger): the empty-path placeholder (the line-355
        // pattern) carries the merged marker so the decline's reason
        // reaches the output; the early List.of() return silently
        // dropped it (the incomplete-scan-visibility defect class).
        // The OCR post-refactor MEDIUM fold: the DECLINE'S SOURCE is
        // threaded — only the Quarkus explicit-empty SENTINEL ARM
        // mints the placeholder; the class-gate arm (a Quarkus file
        // without a class-level @Path) with an incidentally-empty
        // trusted list is NOT a sentinel decline and keeps the
        // drop (a placeholder row there is a FALSE route fact).
        // Every OTHER shape keeps the receipted drop: the flag-off
        // folded constants, the mirror-unattributed plumbing, and
        // the no-occurrence shapes mint nothing.
        // The OCR pass-5 fold: the guard is the SENTINEL ARM'S EXACT
        // condition — methodPaths must be EMPTY. The class-gate arm
        // can decline with NON-empty methodPaths (the mirror
        // supplied real values while the sentinel declined the
        // trusted list); minting the placeholder there drops the
        // mirror's real paths and emits the FALSE route fact the
        // comment forbids. The round-21 C2 fold (5028898990): the
        // CLASS GATE joins too — a Quarkus class with no class-level
        // @Path is dropped by methodPathsAllowed's final arm, and the
        // placeholder must not mint a row the final gate would drop
        // (the output-validity lens: the minted row, not the guard's
        // arm-equality, is what gets verified). The guard now equals
        // arm-1 AND the final gate.
        // The recall-6 discrimination (the two empty-list producers):
        // the empty trusted list also arises from the SHADOWED-
        // OCCURRENCE SKIP (AnnotationSurfaceWildcard:170-174 continues
        // past every occurrence whose simpleName is an inherited
        // member name — an empty result with NO decline). Minting the
        // placeholder there fabricates a route over a value the scan
        // deliberately skipped. The block-level sentinel is the
        // discriminator: the escape decline ALWAYS fires it (the
        // consult's own gate); the shadow skip never does.
        if (trustedMethodPathArguments == null
            || !trustedMethodPathArguments.isEmpty()
            || !quarkusExplicitPath
            || !methodPaths.isEmpty()
            || !request.quarkusClassPath()
            // The recall-8 correction (the recall-6 conjunct's flaw):
            // the discriminator must be the CONSULT, not the raw
            // block sentinel — a grammar-neutral escape fires the
            // sentinel while the consult UN-DECLINES (6q-g/j/n), and
            // the empty trusted list in that state comes from the
            // shadow skip, the very producer this conjunct excludes.
            // Only the consult's decline guarantees the decline-shaped
            // empty list.
            || !UnicodeEscapeStructureConsult.declinesAtSeam(
                request.file(), method.annotationBlock())) {
          return List.of();
        }
        // The recall-9 no-op guard (the OCR's MEDIUM): routeVariants
        // builds classPaths x methodPaths — an empty classPaths (the
        // class-level @Path VALUE declined while the occurrence is
        // present, the quarkusClassPath conjunct's exact shape) mints
        // ZERO routes and the decline's marker never reaches the
        // output, silently reverting to the incomplete-scan drop the
        // 5023740787 fold closed. Pin the class slot the same way the
        // method slot is pinned.
        if (classPaths.isEmpty()) {
          classPaths = List.of("");
        }
        return routeVariants(new RouteVariantsRequest(
            request.scanner(),
            request.framework(),
            request.file(),
            classBlock,
            method,
            annotationName,
            httpMethods,
            classPaths,
            List.of(""),
            List.of(),
            List.of(),
            List.of(),
            List.of(),
            FrameworkRouteValues.firstPresentMerged(
                classSlot, methodSlot)));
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
        RouteAnnotationRequest request, List<String> methodPaths,
        boolean quarkusExplicitPath) {
      SourceMetadataScanner scanner = request.scanner();
      AnalysisContext.Framework framework = request.framework();
      MethodInfo method = request.method();
      String annotationName = request.annotationName();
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
      return framework != AnalysisContext.Framework.QUARKUS || request.quarkusClassPath();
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
