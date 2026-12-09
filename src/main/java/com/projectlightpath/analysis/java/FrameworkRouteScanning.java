package com.projectlightpath.analysis.java;

import java.io.IOException;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.BeanCandidate;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.InjectionPoint;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.MethodInfo;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.Parameter;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.Route;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.SourceFile;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.TypeInfo;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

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
        Set<String> seen,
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
        String annotationName,
        Set<String> seen,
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
        Set<String> seen,
        JavacAbstentionEvidence valuesAbstention) {}

    static List<Route> routes(
        SourceMetadataScanner scanner, AnalysisContext.Framework framework) {
      List<Route> result = new ArrayList<>();
      Set<String> seen = new LinkedHashSet<>();
      for (SourceFile file : scanner.files()) {
        result.addAll(routesForFile(scanner, framework, file, seen));
      }
      return List.copyOf(result);
    }

    private static List<Route> routesForFile(
        SourceMetadataScanner scanner,
        AnalysisContext.Framework framework,
        SourceFile file,
        Set<String> seen) {
      JavacFrameworkAnnotations javac = JavacFrameworkAnnotations.of(scanner);
      String classBlock = file.classAnnotationBlock();
      boolean quarkusClassPath = scanner.hasAnnotation(classBlock, "Path");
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
            seen,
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
      Set<String> seen = request.seen();
      JavacFrameworkAnnotations javac = JavacFrameworkAnnotations.of(scanner);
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
              scanner.ownerTypeFor(file, method), method.name(), "method",
              JavacFrameworkAnnotations.parameterArity(method.parameters()))
          .orElse(List.of());
      List<Route> result = new ArrayList<>();
      for (String annotationName : scanner.routeAnnotations(
          file, method.annotationBlock(), framework)) {
        result.addAll(routesForAnnotation(new RouteAnnotationRequest(
            scanner,
            framework,
            file,
            classBlock,
            quarkusClassPath,
            classPaths,
            classHttpMethods,
            method,
            annotationName,
            seen,
            classMirrors,
            methodMirrors,
            request.classValuesAbstention())));
      }
      return result;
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
      Set<String> seen = request.seen();
      List<JavacSourceSymbolIndex.AnnotationInfo> classMirrors = request.classMirrors();
      List<JavacSourceSymbolIndex.AnnotationInfo> methodMirrors = request.methodMirrors();
      // Issue #209 slice 3: the method-block identity is derived from
      // the SAME ownerTypeFor value the mirror lookup used (plan
      // review round 3, finding 2), and the evidence merge is
      // first-present in the code's call order (class block first).
      String methodIdentity = FrameworkRouteValues.methodIdentity(
          scanner, file, method);
      JavacAbstentionEvidence abstention = request.classValuesAbstention();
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
        abstention = FrameworkRouteValues.firstPresent(abstention,
            FrameworkRouteValues.routeAbstention(methodIdentity, outcome.mirrorUnattributed()));
      }
      List<String> httpMethods = scanner.intersectHttpMethods(methodHttpMethods, classHttpMethods);
      if (httpMethods.isEmpty()) {
        return List.of();
      }
      List<String> methodPaths;
      if (framework == AnalysisContext.Framework.QUARKUS) {
        JavacFrameworkAnnotationValues.PathValuesOutcome outcome =
            JavacFrameworkAnnotationValues.pathValuesOutcome(
                methodMirrors, method.annotationBlock(), "Path");
        methodPaths = outcome.value()
            .orElseGet(() -> scanner.pathValues(method.annotationBlock(), "Path"));
        abstention = FrameworkRouteValues.firstPresent(abstention,
            FrameworkRouteValues.routeAbstention(methodIdentity, outcome.mirrorUnattributed()));
      } else {
        JavacFrameworkAnnotationValues.ArgumentsOutcome outcome =
            JavacFrameworkAnnotationValues.argumentsOutcome(
                methodMirrors, file, method.annotationBlock(), annotationName, true);
        methodPaths = JavacFrameworkAnnotationValues.mappingPaths(
                methodMirrors, file, method.annotationBlock(), annotationName)
            .orElseGet(() -> scanner.mappingPaths(
                file, method.annotationBlock(), annotationName));
        abstention = FrameworkRouteValues.firstPresent(abstention,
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
      abstention = FrameworkRouteValues.firstPresent(abstention, consumes.abstention());
      abstention = FrameworkRouteValues.firstPresent(abstention, produces.abstention());
      FrameworkRouteValues.ValuesArm headers =
          FrameworkRouteValues.springClassMethodValues(question, "headers");
      FrameworkRouteValues.ValuesArm params =
          FrameworkRouteValues.springClassMethodValues(question, "params");
      abstention = FrameworkRouteValues.firstPresent(abstention, headers.abstention());
      abstention = FrameworkRouteValues.firstPresent(abstention, params.abstention());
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
          seen,
          abstention));
    }

    private static boolean methodPathsAllowed(
        RouteAnnotationRequest request, List<String> methodPaths) {
      SourceMetadataScanner scanner = request.scanner();
      AnalysisContext.Framework framework = request.framework();
      MethodInfo method = request.method();
      String annotationName = request.annotationName();
      boolean quarkusExplicitPath = framework == AnalysisContext.Framework.QUARKUS
          && scanner.hasAnnotation(method.annotationBlock(), "Path");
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
      Set<String> seen = request.seen();
      List<Route> result = new ArrayList<>();
      for (String httpMethod : httpMethods) {
        for (String classPath : classPaths) {
          for (String methodPath : methodPaths) {
            String path = SourceMetadataScanner.joinPath(classPath, methodPath);
            String key = SourceMetadataScanner.routeKey(
                file, method, httpMethod, path, consumes, produces, headers, parameters);
            if (seen.add(key)) {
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
                      file, classBlock, method.annotationBlock(), framework, annotationName),
                  request.valuesAbstention()));
            }
          }
        }
      }
      return result;
    }


}
