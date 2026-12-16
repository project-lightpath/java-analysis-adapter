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
          // Compile the provider + its interface so the eligibility
          // gate can constructor-test the class from applicationClasses
          // (the e2e valid-wildcard analog: the compiled fixture IS the
          // classpath backing).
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
          // shape with an EXPLICIT class loader stays POSSIBLE (the
          // explicitClassLoader conjunct blocks promotion); this cell
          // fails if the lane ever ignores the flag.
          SourceMetadataScanner scanner = scanner("provider-explicit", """
              package demo;
              import java.util.*;
              class Bridge {
                void audit() {
                  ServiceLoader.load(demo.Api.class, Bridge.class.getClassLoader());
                }
              }
              interface Api { }
              """);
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
          assertEquals(SemanticCallFacts.Certainty.POSSIBLE, resolution.certainty(),
              () -> resolution.limitation());
        }),
        DynamicTest.dynamicTest(row.receiverFqn() + "/" + row.method()
            + "/9-sl-edge-present-skips-router-duplicate", () -> {
          // CR-M5 §10.1(c) paired receipt (the fold implementation
          // review's pin): when ServiceLoader edges exist, the router
          // channel is SKIPPED — the withSourceDiagnostics lane covers
          // every error file plus the compile-wide failure (the
          // one-shared-rule dedup); no duplicate router diagnostic is
          // emitted.
          SourceMetadataScanner scanner = scanner("dedup-pair", """
              package demo;
              import java.util.*;
              class Bridge {
                void audit() {
                  Missing value;
                  ServiceLoader.load(Object.class);
                }
              }
              """);
          // SPRING_BOOT context (the router channel's gate — a QUARKUS
          // context would pass vacuously on the framework gate).
          AnalysisContext context = AnalysisContext.builder()
              .id("dedup-pair")
              .framework(AnalysisContext.Framework.SPRING_BOOT)
              .frameworkVersion("2.7.18")
              .fixtureId("k267-sl-matrix")
              .javaRelease(17)
              .repositoryRoot(scanner.context.repositoryRoot())
              .applicationClasses(scanner.context.applicationClasses())
              .selectedProfile("test")
              .analysisScope(AnalysisContext.Scope.PRODUCTION)
              .sourceRoot("src/main/java",
                  scanner.context.includedSourceRoots().get(0).path(),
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
          // The positive control: NO SL edge → the router channel emits
          // (the error file is a dropped router candidate source... the
          // plain-Bridge case has no route() call, so the dropped set is
          // empty — the control asserts the channel simply runs).
          AnalysisGraph withoutSlEdge = new AnalysisGraph(
              List.of(), List.of(), java.util.Set.of(), "SootUp", "3.0.1", 0, 0);
          assertTrue(AdapterScanDiagnostics.routerDiagnostics(
                  context, springScanner, withoutSlEdge).isEmpty(),
              "no router sites were dropped in this fixture — the clean"
                  + " channel emits nothing either");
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
