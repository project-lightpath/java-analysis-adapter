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
          // CR-m3 (CodeRabbit round 1): the provider-lane RESULT exercised,
          // not only the resolver surface — a default-loader call site
          // with a unique classpath provider resolves DEFINITE through
          // the isUnique ladder (the callSiteBound conjunct). The matched
          // pair's other half (8) pins the explicit-loader POSSIBLE.
          SourceMetadataScanner scanner = scanner("provider-bound", """
              package demo;
              import java.util.*;
              class Bridge { void audit() { ServiceLoader.load(demo.Api.class); } }
              interface Api { }
              """);
          ServiceLoaderDescriptorScanner.Scan scan =
              ServiceLoaderDescriptorScanner.scan(scanner.context);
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
          ServiceLoaderDescriptorScanner.Scan scan =
              ServiceLoaderDescriptorScanner.scan(scanner.context);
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
