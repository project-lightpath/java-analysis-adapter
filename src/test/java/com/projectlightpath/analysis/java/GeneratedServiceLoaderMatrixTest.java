package com.projectlightpath.analysis.java;

import static com.projectlightpath.analysis.java.RegistrationCallSiteMatrixSupport.Mechanism;
import static com.projectlightpath.analysis.java.RegistrationCallSiteMatrixSupport.rows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.io.TempDir;

/**
 * #267 generated matrix — the ServiceLoader row (JAVAC_BOUND /
 * FIRST_ARG_CLASS_LITERAL / SiteGate.NONE). javac is the binding
 * authority, so the annotation-JLS axes are MOOT; the mechanism axes
 * per PLAN-267 §5 are: owner-FQN lookalike decline, module-layer
 * overload skip, explicit class-loader overload, error-typed literal
 * decline, per-file error fail-closed. The existing provider-lane
 * suite is the green arbiter (ZERO edits); these generated cells pin
 * the SAME behavior identity through the resolver's public API —
 * the API the GREEN generalization preserves byte-identically (the
 * class is renamed only at REFACTOR, with this file's references
 * repointed alongside the two sanctioned files).
 *
 * <p>N=1 disclosure (PLAN-267 §4.2, R3-3): the overload flags below
 * are java.util.ServiceLoader.load's overload-set facts, not generic
 * FIRST_ARG_CLASS_LITERAL facts; a second row of that shape must
 * re-derive them, never inherit them silently.
 */
final class GeneratedServiceLoaderMatrixTest {

  @TempDir
  Path temp;

  @TestFactory
  List<DynamicTest> matrix() throws IOException {
    var row = rows().stream()
        .filter(item -> item.mechanism() == Mechanism.JAVAC_BOUND
            && item.receiverFqn().equals("java.util.ServiceLoader"))
        .findFirst()
        .orElseThrow();
    assertTrue(row.ceiling() == SemanticCallFacts.Certainty.DEFINITE,
        "the provider-lane row's DEFINITE ceiling is never downgraded");
    return List.of(
        DynamicTest.dynamicTest(row.receiverFqn() + "/" + row.method()
            + "/1-canonical-site-admit", () -> {
          SourceMetadataScanner scanner = scanner("canonical", """
              package demo;
              import java.util.*;
              class Bridge { void audit() { ServiceLoader.load(Object.class); } }
              """);
          Optional<Map<Path, List<ServiceLoaderCallSite>>> sites =
              JavacRegistrationCallSiteResolver.sites(scanner);
          assertTrue(sites.isPresent());
          assertFalse(sites.get()
              .getOrDefault(file("canonical"), List.of()).isEmpty());
        }),
        DynamicTest.dynamicTest(row.receiverFqn() + "/" + row.method()
            + "/2-owner-fqn-lookalike-decline", () -> {
          SourceMetadataScanner scanner = scanner("lookalike", """
              package demo;
              import java.util.*;
              import static a.Tools.ServiceLoader;
              class Bridge { void audit() { ServiceLoader.load(Object.class); } }
              """, Map.of("a/Tools.java", """
              package a;
              public class Tools {
                public static class ServiceLoader<T> {
                  public static <S> ServiceLoader<S> load(Class<S> type) { return null; }
                }
              }
              """));
          Optional<Map<Path, List<ServiceLoaderCallSite>>> sites =
              JavacRegistrationCallSiteResolver.sites(scanner);
          assertTrue(sites.isPresent());
          assertTrue(sites.get()
              .getOrDefault(file("lookalike"), List.of()).isEmpty());
        }),
        DynamicTest.dynamicTest(row.receiverFqn() + "/" + row.method()
            + "/3-module-layer-overload-skip", () -> {
          SourceMetadataScanner scanner = scanner("module-layer", """
              package demo;
              import java.lang.ModuleLayer;
              import java.util.*;
              class Bridge {
                void audit() { ServiceLoader.load(ModuleLayer.boot(), Object.class); }
              }
              """);
          Optional<Map<Path, List<ServiceLoaderCallSite>>> sites =
              JavacRegistrationCallSiteResolver.sites(scanner);
          assertTrue(sites.isPresent());
          assertTrue(sites.get()
              .getOrDefault(file("module-layer"), List.of()).isEmpty());
        }),
        DynamicTest.dynamicTest(row.receiverFqn() + "/" + row.method()
            + "/4-explicit-classloader-overload-classified", () -> {
          SourceMetadataScanner scanner = scanner("classloader", """
              package demo;
              import java.util.*;
              class Bridge {
                void audit() {
                  ServiceLoader.load(Object.class, Bridge.class.getClassLoader());
                }
              }
              """);
          Optional<Map<Path, List<ServiceLoaderCallSite>>> sites =
              JavacRegistrationCallSiteResolver.sites(scanner);
          assertTrue(sites.isPresent());
          List<ServiceLoaderCallSite> found =
              sites.get().getOrDefault(file("classloader"), List.of());
          assertEquals(1, found.size(), () -> found.toString());
          assertTrue(found.get(0).explicitClassLoader(), () -> found.toString());
        }),
        DynamicTest.dynamicTest(row.receiverFqn() + "/" + row.method()
            + "/5-error-typed-literal-decline", () -> {
          SourceMetadataScanner scanner = scanner("error-literal", """
              package demo;
              import java.util.*;
              class Bridge {
                void audit() {
                  ServiceLoader.load(Missing.class);
                }
              }
              """);
          Optional<Map<Path, List<ServiceLoaderCallSite>>> sites =
              JavacRegistrationCallSiteResolver.sites(scanner);
          assertTrue(sites.isPresent());
          assertTrue(sites.get()
              .getOrDefault(file("error-literal"), List.of()).isEmpty());
        }),
        DynamicTest.dynamicTest(row.receiverFqn() + "/" + row.method()
            + "/6-per-file-error-fail-closed", () -> {
          SourceMetadataScanner scanner = scanner("error-file", """
              package demo;
              import java.util.*;
              class Bridge { void audit() { ServiceLoader.load(Object.class); } }
              """, Map.of("demo/Broken.java", """
              package demo;
              import java.util.*;
              class Broken {
                void audit() {
                  Missing value;
                  ServiceLoader.load(Object.class);
                }
              }
              """));
          Optional<Map<Path, List<ServiceLoaderCallSite>>> sites =
              JavacRegistrationCallSiteResolver.sites(scanner);
          assertTrue(sites.isPresent());
          assertFalse(sites.get().getOrDefault(file("error-file"), List.of()).isEmpty());
          assertTrue(sites.get().getOrDefault(
              temp.resolve("error-file/src/main/java/demo/Broken.java")
                  .toAbsolutePath().normalize(), List.of()).isEmpty());
        }),
        DynamicTest.dynamicTest(row.receiverFqn() + "/" + row.method()
            + "/7-provider-lane-definite-when-bound", () -> {
          // CR-m3 (CodeRabbit round 1) + the fold implementation review:
          // the provider-lane RESULT exercised — a default-loader call
          // site with a UNIQUE classpath-backed provider resolves
          // DEFINITE through the isUnique ladder (the callSiteBound
          // conjunct, the e2e valid-wildcard analog at the fast lane).
          SourceMetadataScanner scanner = scanner("provider-bound", """
              package demo;
              import java.util.*;
              class Bridge {
                void audit() { ServiceLoader.load(demo.Api.class).findFirst().ifPresent(value -> value.record()); }
              }
              """, Map.of("demo/Api.java", """
              package demo;
              public interface Api { void record(); }
              """, "demo/ProviderImpl.java", """
              package demo;
              public class ProviderImpl implements Api {
                public void record() { }
              }
              """));
          // Compile the provider + its interface into applicationClasses
          // (the e2e valid-wildcard analog). The eligibility gate
          // actually resolves through the SOURCE arm (the javac index —
          // ProviderImpl is also a selected source); the classfile arm
          // is the fallback the compile keeps honest. The Scan is
          // hand-built (a classpath-backed descriptor) rather than
          // discovered — acceptable at resolution level.
          RegistrationCallSiteMatrixSupport.compile(
              List.of(temp.resolve("provider-bound/src/main/java/demo/Api.java"),
                  temp.resolve("provider-bound/src/main/java/demo/ProviderImpl.java")),
              temp.resolve("provider-bound/classes"));
          ServiceLoaderDescriptorScanner.Scan scan = new ServiceLoaderDescriptorScanner.Scan(
              List.of(new ServiceLoaderDescriptorScanner.Descriptor(
                  "demo.Api", List.of("demo.ProviderImpl"),
                  "META-INF/services/demo.Api", "fingerprint", "classpath",
                  List.of())));
          CallEdge edge = new CallEdge(
              new MethodSymbol("demo.Bridge", "audit", "()V"),
              new MethodSymbol("demo.ProviderImpl", "record", "()V"),
              4, "src/main/java/demo/Bridge.java",
              SemanticCallFacts.Certainty.DEFINITE, "service_loader");
          ServiceLoaderDescriptorScanner.Resolution resolution =
              ServiceLoaderDescriptorScanner.resolve(
                  scanner.context, edge, scan, scanner);
          assertEquals(SemanticCallFacts.Certainty.DEFINITE, resolution.certainty(),
              () -> resolution.limitation());
        }),
        DynamicTest.dynamicTest(row.receiverFqn() + "/" + row.method()
            + "/8-provider-lane-explicit-loader-stays-possible", () -> {
          // CR-m3: the matched pair's other half — the SAME provider
          // shape (the compiled provider + interface, the chained
          // .findFirst().ifPresent(value -> value.record()) statement,
          // the classpath descriptor) with the ONLY difference the
          // two-arg explicit-loader load. The edge points at LINE 5,
          // where value.record() sits (the lexical-binding authority
          // is line-gated — an edge at line 4 selects no site and the
          // cell passes vacuously, the fold reviews' finding): the
          // explicitClassLoader conjunct is the SOLE blocker —
          // deleting it flips this cell to DEFINITE and fails it.
          SourceMetadataScanner scanner = scanner("provider-explicit", """
              package demo;
              import java.util.*;
              class Bridge {
                void audit() { ServiceLoader.load(demo.Api.class, Bridge.class.getClassLoader())
                    .findFirst().ifPresent(value -> value.record()); }
              }
              """, Map.of("demo/Api.java", """
              package demo;
              public interface Api { void record(); }
              """, "demo/ProviderImpl.java", """
              package demo;
              public class ProviderImpl implements Api {
                public void record() { }
              }
              """));
          RegistrationCallSiteMatrixSupport.compile(
              List.of(temp.resolve("provider-explicit/src/main/java/demo/Api.java"),
                  temp.resolve("provider-explicit/src/main/java/demo/ProviderImpl.java")),
              temp.resolve("provider-explicit/classes"));
          ServiceLoaderDescriptorScanner.Scan scan = new ServiceLoaderDescriptorScanner.Scan(
              List.of(new ServiceLoaderDescriptorScanner.Descriptor(
                  "demo.Api", List.of("demo.ProviderImpl"),
                  "META-INF/services/demo.Api", "fingerprint", "classpath",
                  List.of())));
          CallEdge edge = new CallEdge(
              new MethodSymbol("demo.Bridge", "audit", "()V"),
              new MethodSymbol("demo.ProviderImpl", "record", "()V"),
              5, "src/main/java/demo/Bridge.java",
              SemanticCallFacts.Certainty.DEFINITE, "service_loader");
          ServiceLoaderDescriptorScanner.Resolution resolution =
              ServiceLoaderDescriptorScanner.resolve(
                  scanner.context, edge, scan, scanner);
          assertEquals(SemanticCallFacts.Certainty.POSSIBLE, resolution.certainty(),
              () -> resolution.limitation());
        }),
        DynamicTest.dynamicTest(row.receiverFqn() + "/" + row.method()
            + "/9-sl-edge-present-skips-router-duplicate", () -> {
          // CR-M5 §10.1(c) paired receipt (fold review rounds 2-4): the
          // fixture is a GENUINE dropped router candidate — a route()
          // registration inside an ERRORING RouteConfig. The with-SL arm
          // asserts the router channel is SKIPPED (the
          // withSourceDiagnostics lane owns the diagnostic — the
          // one-shared-rule dedup); the no-SL control asserts the
          // router_scan_source_error EMITS. Deleting the skip FAILS THE
          // WITH-SL ARM on the duplicate; the control keeps passing but
          // stops isolating the skip as the arms' sole difference.
          Path dedupRoot = temp.resolve("dedup-pair");
          Path dedupSource = dedupRoot.resolve("src/main/java");
          RegistrationCallSiteMatrixSupport.routerStubs(dedupSource, "servlet");
          RegistrationCallSiteMatrixSupport.springContextStubs(dedupSource);
          RegistrationCallSiteMatrixSupport.write(dedupSource, "demo/DemoHandler.java", """
              package demo;
              import org.springframework.web.servlet.function.ServerRequest;
              public class DemoHandler {
                public String handle(ServerRequest request) { return "x"; }
              }
              """);
          RegistrationCallSiteMatrixSupport.write(dedupSource, "demo/RouteConfig.java", """
              package demo;
              import org.springframework.web.servlet.function.RequestPredicates;
              import org.springframework.web.servlet.function.RouterFunction;
              import org.springframework.web.servlet.function.RouterFunctions;
              import org.springframework.context.annotation.Bean;
              import org.springframework.context.annotation.Configuration;
              @Configuration
              public class RouteConfig {
                private final DemoHandler handler = new DemoHandler();
                @Bean
                public RouterFunction<String> routes() {
                  Missing undefined = null;
                  return RouterFunctions.route(RequestPredicates.GET("/x"), handler::handle);
                }
              }
              """);
          AnalysisContext context = AnalysisContext.builder()
              .id("dedup-pair")
              .framework(AnalysisContext.Framework.SPRING_BOOT)
              .frameworkVersion("2.7.18")
              .fixtureId("k267-sl-matrix")
              .javaRelease(17)
              .repositoryRoot(dedupRoot)
              .applicationClasses(dedupRoot.resolve("classes"))
              .selectedProfile("test")
              .analysisScope(AnalysisContext.Scope.PRODUCTION)
              .sourceRoot("src/main/java", dedupSource,
                  AnalysisContext.Scope.PRODUCTION, true)
              .dependencyClasspathRequired(false)
              .provenance(AnalysisContext.Provenance.forTesting())
              .build();
          SourceMetadataScanner springScanner = new SourceMetadataScanner(context);
          CallEdge edge = new CallEdge(
              new MethodSymbol("demo.Bridge", "audit", "()V"),
              new MethodSymbol("demo.ProviderImpl", "record", "()V"),
              4, "src/main/java/demo/Bridge.java",
              SemanticCallFacts.Certainty.DEFINITE, "service_loader");
          AnalysisGraph withSlEdge = new AnalysisGraph(
              List.of(edge), List.of(), java.util.Set.of(), "SootUp", "3.0.1", 1, 1);
          assertTrue(AdapterScanDiagnostics.routerDiagnostics(
                  context, springScanner, withSlEdge).isEmpty(),
              "an SL-edge scan must not carry duplicate router"
                  + " diagnostics (the SL lane owns them)");
          AnalysisGraph withoutSlEdge = new AnalysisGraph(
              List.of(), List.of(), java.util.Set.of(), "SootUp", "3.0.1", 0, 0);
          assertTrue(AdapterScanDiagnostics.routerDiagnostics(
                  context, springScanner, withoutSlEdge).stream()
                  .anyMatch(item -> item.code().equals("router_scan_source_error")),
              "the no-SL-edge control must EMIT the router diagnostic"
                  + " (the skip rule is the only difference between the arms)");
        }));
  }

  private Path file(String id) {
    return temp.resolve(id).resolve("src/main/java/demo/Bridge.java")
        .toAbsolutePath().normalize();
  }

  private SourceMetadataScanner scanner(String id, String bridgeSource)
      throws IOException {
    return scanner(id, bridgeSource, Map.of());
  }

  private SourceMetadataScanner scanner(
      String id, String bridgeSource, Map<String, String> extraFiles)
      throws IOException {
    Path root = temp.resolve(id);
    Path sourceRoot = root.resolve("src/main/java");
    Path bridge = sourceRoot.resolve("demo/Bridge.java");
    Files.createDirectories(bridge.getParent());
    Files.writeString(bridge, bridgeSource);
    for (Map.Entry<String, String> entry : extraFiles.entrySet()) {
      Path extra = sourceRoot.resolve(entry.getKey());
      Files.createDirectories(extra.getParent());
      Files.writeString(extra, entry.getValue());
    }
    AnalysisContext context = AnalysisContext.builder()
        .id(id)
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("k267-sl-matrix")
        .javaRelease(17)
        .repositoryRoot(root)
        .applicationClasses(root.resolve("classes"))
        .selectedProfile("test")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
    return new SourceMetadataScanner(context);
  }
}
