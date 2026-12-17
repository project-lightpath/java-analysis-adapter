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
            + "/9-merge-dedup-single-evidence", () -> {
          // CR2-3(a) (CodeRabbit round 2, PLAN-267 §11.2/§11.3 — the
          // sanctioned existing-cell rewrite): the fixture is a GENUINE
          // dropped router candidate (a route() registration inside an
          // ERRORING RouteConfig). The sub-producer skip is REMOVED —
          // the channel emits in BOTH arms; the dedup is the
          // PATH-KEYED, ROUTER-CODES-ONLY skip at the
          // ProviderFactNormalizer merge. The two arms assert:
          // (1) the sub-producer EMITS the router code (the skip is
          //     gone — the graph param with it);
          // (2) the MERGE skips the router code in the SL-edge arm
          //     (the SL lane wins on path — the fact evidence carries
          //     the error ONCE, under the SL lane's code);
          // (3) the MERGE keeps the router code in the no-SL-edge arm.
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
          // (1) the sub-producer emits (the skip is gone).
          assertTrue(AdapterScanDiagnostics.routerDiagnostics(
                  context, springScanner).stream()
                  .anyMatch(item -> item.code().equals("router_scan_source_error")),
              "the sub-producer must emit the router diagnostic in both arms");
          // The SL-edge premise: Bridge.java (the caller source) joins
          // the fixture so the edge binds at resolution.
          RegistrationCallSiteMatrixSupport.write(dedupSource, "demo/Bridge.java", """
              package demo;
              import java.util.*;
              class Bridge { void audit() { ServiceLoader.load(Object.class); } }
              """);
          CallEdge edge = new CallEdge(
              new MethodSymbol("demo.Bridge", "audit", "()V"),
              new MethodSymbol("demo.ProviderImpl", "record", "()V"),
              4, "src/main/java/demo/Bridge.java",
              SemanticCallFacts.Certainty.DEFINITE, "service_loader");
          AnalysisGraph withSlEdge = new AnalysisGraph(
              List.of(edge), List.of(), java.util.Set.of(), "SootUp", "3.0.1", 1, 1);
          assertTrue(withSlEdge.calls().stream()
                  .anyMatch(item -> item.relationshipType().equals("service_loader")),
              "the SL-edge arm's premise");
          // (2)+(3) the enrich end-to-end: the OUTPUT carries the router
          // code in BOTH arms (the CR2-3(a) gap closed — the old skip
          // suppressed it in the SL-edge arm); the PATH-KEYED merge skip
          // keeps the SL-edge arm's Scan evidence single-carried (the SL
          // lane's code wins on path). The merge-skip assertion (the
          // impl-review round-1 fold): the with-SL arm's PROVIDER FACT
          // EVIDENCE carries the error file under the SL lane's
          // javac_source_error and NOT the router code — deleting the
          // filter fails this on the duplicate.
          SemanticCallFacts factsWithSl = new JavaAnalysisAdapter()
              .analyze(context, withSlEdge);
          assertTrue(factsWithSl.diagnostics().stream()
                  .anyMatch(item -> item.code().equals("router_scan_source_error")),
              "the SL-edge arm's OUTPUT must carry the router code"
                  + " (the old sub-producer skip suppressed it — the"
                  + " CR2-3(a) gap this fold closes)");
          // The MERGE-SKIP pin: the provider-fact evidence for the SL
          // edge carries the error file ONCE under the SL lane's code —
          // the router code NEVER enters the Scan (deleting the filter
          // adds it and fails this).
          List<String> evidenceCodes = factsWithSl.providerFacts().stream()
              .flatMap(fact -> fact.evidence().stream())
              .map(item -> item.kind())
              .toList();
          assertTrue(evidenceCodes.stream()
                  .anyMatch(item -> item.equals("service_loader_scan_diagnostic")),
              "the SL lane's diagnostic evidence exists (codes: " + evidenceCodes + ")");
          long errorEvidence = factsWithSl.providerFacts().stream()
              .flatMap(fact -> fact.evidence().stream())
              .filter(item -> item.kind().equals("service_loader_scan_diagnostic"))
              .filter(item -> item.path().endsWith("RouteConfig.java"))
              .count();
          assertEquals(1, errorEvidence,
              "the error file appears exactly ONCE in the Scan evidence"
                  + " (the path-keyed merge skip — the SL lane wins)");
          assertTrue(factsWithSl.providerFacts().stream()
                  .flatMap(fact -> fact.evidence().stream())
                  .filter(item -> item.kind().equals("service_loader_scan_diagnostic"))
                  .filter(item -> item.path().endsWith("RouteConfig.java"))
                  .noneMatch(item -> "router_scan_source_error"
                      .equals(item.attributes().get("diagnosticCode"))),
              "the router code must NOT enter the Scan (the merge skip)");
          SemanticCallFacts factsWithoutSl = new JavaAnalysisAdapter()
              .analyze(context, new AnalysisGraph(
                  List.of(), List.of(), java.util.Set.of(), "SootUp", "3.0.1", 0, 0));
          assertTrue(factsWithoutSl.diagnostics().stream()
                  .anyMatch(item -> item.code().equals("router_scan_source_error")),
              "the no-SL-edge arm carries the router code in the OUTPUT"
                  + " diagnostics (the channel's purpose)");
        }),
        DynamicTest.dynamicTest(row.receiverFqn() + "/" + row.method()
            + "/10-router-diagnostic-prevents-definite", () -> {
          // CR3-1(b) (CodeRabbit round 3, PLAN §12.1): the
          // DEFINITE-prevention control — cell 7's clean unique-provider
          // shape run in a scan that ALSO carries a router-error config:
          // the isUnique empty-diagnostics conjunct keeps the certainty
          // at POSSIBLE. The assertion split (§12.1): (i) certainty
          // POSSIBLE, (ii) the fact evidence carries the SL lane's
          // javac_source_error ONCE and NEVER the router code (the
          // §11.3 merge-skip), (iii) the router code appears ONLY in
          // the output diagnostics().
          Path controlRoot = temp.resolve("definite-prevention");
          Path controlSource = controlRoot.resolve("src/main/java");
          RegistrationCallSiteMatrixSupport.routerStubs(controlSource, "servlet");
          RegistrationCallSiteMatrixSupport.springContextStubs(controlSource);
          RegistrationCallSiteMatrixSupport.write(controlSource, "demo/DemoHandler.java", """
              package demo;
              import org.springframework.web.servlet.function.ServerRequest;
              public class DemoHandler {
                public String handle(ServerRequest request) { return "x"; }
              }
              """);
          RegistrationCallSiteMatrixSupport.write(controlSource, "demo/RouteConfig.java", """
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
          RegistrationCallSiteMatrixSupport.write(controlSource, "demo/Bridge.java", """
              package demo;
              import java.util.*;
              class Bridge {
                void audit() { ServiceLoader.load(demo.Api.class).findFirst().ifPresent(value -> value.record()); }
              }
              """);
          RegistrationCallSiteMatrixSupport.write(controlSource, "demo/Api.java", """
              package demo;
              public interface Api { void record(); }
              """);
          RegistrationCallSiteMatrixSupport.write(controlSource, "demo/ProviderImpl.java", """
              package demo;
              public class ProviderImpl implements Api {
                public void record() { }
              }
              """);
          RegistrationCallSiteMatrixSupport.compile(
              List.of(controlSource.resolve("demo/Api.java"),
                  controlSource.resolve("demo/ProviderImpl.java")),
              controlRoot.resolve("classes"));
          // The DESCRIPTOR (the impl-review round-1 fold): the scan
          // discovers META-INF/services under applicationClasses —
          // without it the provider is never unique and the
          // empty-diagnostics conjunct is unobservable at this cell.
          RegistrationCallSiteMatrixSupport.write(
              controlRoot.resolve("classes"),
              "META-INF/services/demo.Api", "demo.ProviderImpl\n");
          AnalysisContext context = AnalysisContext.builder()
              .id("definite-prevention")
              .framework(AnalysisContext.Framework.SPRING_BOOT)
              .frameworkVersion("2.7.18")
              .fixtureId("k267-definite-prevention")
              .javaRelease(17)
              .repositoryRoot(controlRoot)
              .applicationClasses(controlRoot.resolve("classes"))
              .selectedProfile("test")
              .analysisScope(AnalysisContext.Scope.PRODUCTION)
              .sourceRoot("src/main/java", controlSource,
                  AnalysisContext.Scope.PRODUCTION, true)
              .dependencyClasspathRequired(false)
              .provenance(AnalysisContext.Provenance.forTesting())
              .build();
          CallEdge edge = new CallEdge(
              new MethodSymbol("demo.Bridge", "audit", "()V"),
              new MethodSymbol("demo.ProviderImpl", "record", "()V"),
              4, "src/main/java/demo/Bridge.java",
              SemanticCallFacts.Certainty.DEFINITE, "service_loader");
          AnalysisGraph withSlEdge = new AnalysisGraph(
              List.of(edge), List.of(), java.util.Set.of(), "SootUp", "3.0.1", 1, 1);
          SemanticCallFacts facts = new JavaAnalysisAdapter()
              .analyze(context, withSlEdge);
          // (iii) the router code ONLY in the output.
          assertTrue(facts.diagnostics().stream()
                  .anyMatch(item -> item.code().equals("router_scan_source_error")),
              "the output carries the router code (diagnostics: "
                  + facts.diagnostics() + ")");
          // (i)+(ii) the provider fact: POSSIBLE, the SL lane's code in
          // the evidence ONCE, the router code NEVER in the evidence.
          List<SemanticCallFacts.Fact> slFacts = facts.providerFacts().stream()
              .filter(item -> item.relationshipType().equals("service_loader"))
              .toList();
          assertFalse(slFacts.isEmpty(), "the SL edge resolves (facts: "
              + facts.providerFacts() + ")");
          for (SemanticCallFacts.Fact fact : slFacts) {
            assertTrue(fact.certainty() != SemanticCallFacts.Certainty.DEFINITE,
                "the router diagnostic must prevent DEFINITE (certainty: "
                    + fact.certainty() + ")");
            assertTrue(fact.evidence().stream()
                    .filter(item -> item.kind().equals("service_loader_scan_diagnostic"))
                    .filter(item -> item.path().endsWith("RouteConfig.java"))
                    .count() == 1,
                "the error file appears ONCE in the evidence (the merge skip)");
            assertTrue(fact.evidence().stream()
                    .noneMatch(item -> "router_scan_source_error"
                        .equals(item.attributes().get("diagnosticCode"))),
                "the router code must NEVER enter the Scan evidence");
            // (ii) the positive half: the surviving entry IS the SL
            // lane's javac_source_error (the impl-review round-1 fold).
            assertTrue(fact.evidence().stream()
                    .filter(item -> item.kind().equals("service_loader_scan_diagnostic"))
                    .filter(item -> item.path().endsWith("RouteConfig.java"))
                    .anyMatch(item -> "javac_source_error"
                        .equals(item.attributes().get("diagnosticCode"))),
                "the surviving entry is the SL lane's javac_source_error");
          }
          // The DEFINITE CONTROL TWIN (the impl-review round-1 fold): the
          // same scan MINUS the router config — the provider is unique
          // and the scan is clean, so the certainty MUST be DEFINITE;
          // the downgrade is attributable to the router diagnostic ALONE.
          Path cleanRoot = temp.resolve("definite-control");
          Path cleanSource = cleanRoot.resolve("src/main/java");
          RegistrationCallSiteMatrixSupport.write(cleanSource, "demo/Bridge.java", """
              package demo;
              import java.util.*;
              class Bridge {
                void audit() { ServiceLoader.load(demo.Api.class).findFirst().ifPresent(value -> value.record()); }
              }
              """);
          RegistrationCallSiteMatrixSupport.write(cleanSource, "demo/Api.java", """
              package demo;
              public interface Api { void record(); }
              """);
          RegistrationCallSiteMatrixSupport.write(cleanSource, "demo/ProviderImpl.java", """
              package demo;
              public class ProviderImpl implements Api {
                public void record() { }
              }
              """);
          RegistrationCallSiteMatrixSupport.compile(
              List.of(cleanSource.resolve("demo/Api.java"),
                  cleanSource.resolve("demo/ProviderImpl.java")),
              cleanRoot.resolve("classes"));
          RegistrationCallSiteMatrixSupport.write(
              cleanRoot.resolve("classes"),
              "META-INF/services/demo.Api", "demo.ProviderImpl\n");
          AnalysisContext cleanContext = AnalysisContext.builder()
              .id("definite-control")
              .framework(AnalysisContext.Framework.SPRING_BOOT)
              .frameworkVersion("2.7.18")
              .fixtureId("k267-definite-control")
              .javaRelease(17)
              .repositoryRoot(cleanRoot)
              .applicationClasses(cleanRoot.resolve("classes"))
              .selectedProfile("test")
              .analysisScope(AnalysisContext.Scope.PRODUCTION)
              .sourceRoot("src/main/java", cleanSource,
                  AnalysisContext.Scope.PRODUCTION, true)
              .dependencyClasspathRequired(false)
              .provenance(AnalysisContext.Provenance.forTesting())
              .build();
          SemanticCallFacts cleanFacts = new JavaAnalysisAdapter()
              .analyze(cleanContext, new AnalysisGraph(
                  List.of(new CallEdge(
                      new MethodSymbol("demo.Bridge", "audit", "()V"),
                      new MethodSymbol("demo.ProviderImpl", "record", "()V"),
                      4, "src/main/java/demo/Bridge.java",
                      SemanticCallFacts.Certainty.DEFINITE, "service_loader")),
                  List.of(), java.util.Set.of(), "SootUp", "3.0.1", 1, 1));
          assertTrue(cleanFacts.providerFacts().stream()
                  .filter(item -> item.relationshipType().equals("service_loader"))
                  .anyMatch(item -> item.certainty() == SemanticCallFacts.Certainty.DEFINITE),
              "the CLEAN twin must resolve DEFINITE (the downgrade in the"
                  + " router arm is attributable to the router diagnostic"
                  + " alone; facts: " + cleanFacts.providerFacts() + ")");
        }),
        // CR4 (CodeRabbit round 4, PLAN-267 §12.2 — the adapter-level
        // twins): cells 1–8 pin the resolution contract; these seven
        // twins pin the SAME distinctions end-to-end through
        // JavaAnalysisAdapter.analyze — the service_loader_resolution
        // evidence attributes (callSiteBound, classLoaderSelection,
        // descriptorStatus, providerCount, providerCandidates,
        // selection) and the scan-diagnostic evidence channel. Every
        // edge carries certaintyHint=DEFINITE (the ladder short-circuits
        // UNRESOLVED before the unique check, so only DEFINITE pins the
        // ladder itself), and every chained statement sits WHOLLY on
        // one line with the edge line matching it (the one-line
        // sameStatement fast path — cell 8's two-line shape can pass
        // vacuously).
        DynamicTest.dynamicTest(row.receiverFqn() + "/" + row.method()
            + "/11-canonical-site-admit-adapter-level", () -> {
          SemanticCallFacts.Fact fact = slFact("adapter-canonical", Map.of(
              "demo/Bridge.java", """
              package demo;
              import java.util.*;
              class Bridge {
                void audit() { ServiceLoader.load(demo.Api.class).findFirst().ifPresent(value -> value.record()); }
              }
              """,
              "demo/Api.java", API_SOURCE,
              "demo/ProviderImpl.java", PROVIDER_SOURCE), slEdge(4));
          assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty(),
              () -> fact.limitation());
          Map<String, String> attributes = resolutionAttributes(fact);
          assertEquals("true", attributes.get("callSiteBound"), () -> attributes.toString());
          assertEquals("default_context", attributes.get("classLoaderSelection"));
          assertEquals("not_observed", attributes.get("descriptorStatus"));
        }),
        DynamicTest.dynamicTest(row.receiverFqn() + "/" + row.method()
            + "/12-owner-fqn-lookalike-decline-adapter-level", () -> {
          // CR5-7 (CodeRabbit round 5): the negative fixture is
          // CORRELATABLE — the lookalike carries the chain methods
          // (findFirst) and loads demo.Api, so a WRONG admission would
          // bind record() on the edge line and flip callSiteBound true,
          // failing the cell (the pre-fold fixture stopped at load()
          // and passed vacuously).
          SemanticCallFacts.Fact fact = slFact("adapter-lookalike", Map.of(
              "demo/Bridge.java", """
              package demo;
              import java.util.*;
              import static a.Tools.ServiceLoader;
              class Bridge {
                void audit() { ServiceLoader.load(demo.Api.class).findFirst().ifPresent(value -> value.record()); }
              }
              """,
              "a/Tools.java", """
              package a;
              public class Tools {
                public static class ServiceLoader<T> {
                  public static <S> ServiceLoader<S> load(Class<S> type) { return null; }
                  public java.util.Optional<S> findFirst() { return java.util.Optional.empty(); }
                }
              }
              """,
              "demo/Api.java", API_SOURCE), slEdge(5));
          assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty(),
              () -> fact.limitation());
          Map<String, String> attributes = resolutionAttributes(fact);
          assertEquals("false", attributes.get("callSiteBound"), () -> attributes.toString());
          assertEquals("not_observed", attributes.get("descriptorStatus"));
          assertEquals("0", attributes.get("providerCount"));
          assertEquals("default_context", attributes.get("classLoaderSelection"));
        }),
        DynamicTest.dynamicTest(row.receiverFqn() + "/" + row.method()
            + "/13-module-layer-overload-skip-adapter-level", () -> {
          // CR5-7: the correlatable chain — the module-layer overload
          // loads demo.Api, so a WRONG overload-skip regression (the
          // index-0 literal check broken) would bind record() on the
          // edge line and fail the cell.
          SemanticCallFacts.Fact fact = slFact("adapter-module-layer", Map.of(
              "demo/Bridge.java", """
              package demo;
              import java.lang.ModuleLayer;
              import java.util.*;
              class Bridge {
                void audit() { ServiceLoader.load(ModuleLayer.boot(), demo.Api.class).findFirst().ifPresent(value -> value.record()); }
              }
              """,
              "demo/Api.java", API_SOURCE), slEdge(5));
          assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty(),
              () -> fact.limitation());
          Map<String, String> attributes = resolutionAttributes(fact);
          assertEquals("false", attributes.get("callSiteBound"), () -> attributes.toString());
          assertEquals("not_observed", attributes.get("descriptorStatus"));
          assertEquals("0", attributes.get("providerCount"));
          assertEquals("default_context", attributes.get("classLoaderSelection"));
        }),
        DynamicTest.dynamicTest(row.receiverFqn() + "/" + row.method()
            + "/14-explicit-classloader-overload-adapter-level", () -> {
          // No sole-blocker claim here (the plan's round-1 fold):
          // without a descriptor, providers.size()==1 fails isUnique
          // independently — the explicit-conjunct differential is
          // cell 17's alone.
          SemanticCallFacts.Fact fact = slFact("adapter-classloader", Map.of(
              "demo/Bridge.java", """
              package demo;
              import java.util.*;
              class Bridge {
                void audit() { ServiceLoader.load(demo.Api.class, Bridge.class.getClassLoader()).findFirst().ifPresent(value -> value.record()); }
              }
              """,
              "demo/Api.java", API_SOURCE,
              "demo/ProviderImpl.java", PROVIDER_SOURCE), slEdge(4));
          assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty(),
              () -> fact.limitation());
          Map<String, String> attributes = resolutionAttributes(fact);
          assertEquals("true", attributes.get("callSiteBound"), () -> attributes.toString());
          assertEquals("explicit", attributes.get("classLoaderSelection"));
        }),
        DynamicTest.dynamicTest(row.receiverFqn() + "/" + row.method()
            + "/15-error-typed-literal-decline-adapter-level", () -> {
          SemanticCallFacts.Fact fact = slFact("adapter-error-literal", Map.of(
              "demo/Bridge.java", """
              package demo;
              import java.util.*;
              class Bridge {
                void audit() {
                  ServiceLoader.load(Missing.class);
                }
              }
              """), slEdge(5));
          assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty(),
              () -> fact.limitation());
          Map<String, String> attributes = resolutionAttributes(fact);
          assertEquals("false", attributes.get("callSiteBound"), () -> attributes.toString());
          assertTrue(fact.evidence().stream()
                  .filter(item -> item.kind().equals("service_loader_scan_diagnostic"))
                  .anyMatch(item -> "javac_source_error"
                      .equals(item.attributes().get("diagnosticCode"))
                      && item.path().endsWith("Bridge.java")),
              "the fact evidence carries the Bridge javac_source_error"
                  + " (evidence: " + fact.evidence() + ")");
        }),
        DynamicTest.dynamicTest(row.receiverFqn() + "/" + row.method()
            + "/16-per-file-error-fail-closed-adapter-level", () -> {
          // The cell-10 clean-twin apparatus PLUS an erroring
          // Broken.java in the same source root: the descriptor makes
          // the provider unique, and the scan-global javac_source_error
          // is the SOLE isUnique blocker. The quadruple (observed / 1 /
          // demo.ProviderImpl / ambiguous) pins that every
          // NON-diagnostic conjunct passed — if Broken's error had
          // killed descriptor discovery, providerCount would be 0 and
          // this cell would fail (the pins-nothing guard).
          Path root = temp.resolve("adapter-per-file-error");
          Path sourceRoot = root.resolve("src/main/java");
          RegistrationCallSiteMatrixSupport.write(sourceRoot, "demo/Bridge.java", """
              package demo;
              import java.util.*;
              class Bridge {
                void audit() { ServiceLoader.load(demo.Api.class).findFirst().ifPresent(value -> value.record()); }
              }
              """);
          RegistrationCallSiteMatrixSupport.write(sourceRoot, "demo/Api.java", API_SOURCE);
          RegistrationCallSiteMatrixSupport.write(
              sourceRoot, "demo/ProviderImpl.java", PROVIDER_SOURCE);
          RegistrationCallSiteMatrixSupport.write(sourceRoot, "demo/Broken.java", """
              package demo;
              import java.util.*;
              class Broken {
                void audit() {
                  Missing value;
                  ServiceLoader.load(Object.class);
                }
              }
              """);
          RegistrationCallSiteMatrixSupport.compile(
              List.of(sourceRoot.resolve("demo/Api.java"),
                  sourceRoot.resolve("demo/ProviderImpl.java")),
              root.resolve("classes"));
          RegistrationCallSiteMatrixSupport.write(
              root.resolve("classes"), "META-INF/services/demo.Api", "demo.ProviderImpl\n");
          SemanticCallFacts.Fact fact =
              analyzeTwin("adapter-per-file-error", root, sourceRoot, slEdge(4));
          assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty(),
              "the scan-global error must block DEFINITE"
                  + " (limitation: " + fact.limitation() + ")");
          Map<String, String> attributes = resolutionAttributes(fact);
          assertEquals("true", attributes.get("callSiteBound"), () -> attributes.toString());
          assertEquals("observed", attributes.get("descriptorStatus"));
          assertEquals("1", attributes.get("providerCount"));
          assertEquals("demo.ProviderImpl", attributes.get("providerCandidates"));
          assertEquals("ambiguous", attributes.get("selection"));
          long brokenEvidence = fact.evidence().stream()
              .filter(item -> item.kind().equals("service_loader_scan_diagnostic"))
              .filter(item -> item.path().endsWith("Broken.java"))
              .count();
          assertEquals(1, brokenEvidence,
              "Broken.java rides the fact evidence exactly ONCE"
                  + " (evidence: " + fact.evidence() + ")");
        }),
        DynamicTest.dynamicTest(row.receiverFqn() + "/" + row.method()
            + "/17-provider-pair-adapter-level", () -> {
          // The matched loader pair at the pipeline (CodeRabbit's
          // explicit ask): cell 10's clean-twin apparatus in BOTH
          // arms — the default-loader arm resolves DEFINITE, the
          // explicit-loader arm stays POSSIBLE, and BOTH arms assert
          // callSiteBound. The two-arm differential isolates the
          // explicitClassLoader conjunct at the analyze level (every
          // other isUnique conjunct passes in both arms).
          Path defaultRoot = temp.resolve("adapter-pair-default");
          Path defaultSource = defaultRoot.resolve("src/main/java");
          Path explicitRoot = temp.resolve("adapter-pair-explicit");
          Path explicitSource = explicitRoot.resolve("src/main/java");
          for (Path root : List.of(defaultRoot, explicitRoot)) {
            Path sourceRoot = root.resolve("src/main/java");
            RegistrationCallSiteMatrixSupport.write(sourceRoot, "demo/Api.java", API_SOURCE);
            RegistrationCallSiteMatrixSupport.write(
                sourceRoot, "demo/ProviderImpl.java", PROVIDER_SOURCE);
            RegistrationCallSiteMatrixSupport.compile(
                List.of(sourceRoot.resolve("demo/Api.java"),
                    sourceRoot.resolve("demo/ProviderImpl.java")),
                root.resolve("classes"));
            RegistrationCallSiteMatrixSupport.write(
                root.resolve("classes"), "META-INF/services/demo.Api", "demo.ProviderImpl\n");
          }
          RegistrationCallSiteMatrixSupport.write(defaultSource, "demo/Bridge.java", """
              package demo;
              import java.util.*;
              class Bridge {
                void audit() { ServiceLoader.load(demo.Api.class).findFirst().ifPresent(value -> value.record()); }
              }
              """);
          RegistrationCallSiteMatrixSupport.write(explicitSource, "demo/Bridge.java", """
              package demo;
              import java.util.*;
              class Bridge {
                void audit() { ServiceLoader.load(demo.Api.class, Bridge.class.getClassLoader()).findFirst().ifPresent(value -> value.record()); }
              }
              """);
          SemanticCallFacts.Fact defaultFact =
              analyzeTwin("adapter-pair-default", defaultRoot, defaultSource, slEdge(4));
          assertEquals(SemanticCallFacts.Certainty.DEFINITE, defaultFact.certainty(),
              "the default-loader arm resolves DEFINITE"
                  + " (limitation: " + defaultFact.limitation() + ")");
          Map<String, String> defaultAttributes = resolutionAttributes(defaultFact);
          assertEquals("true", defaultAttributes.get("callSiteBound"),
              () -> defaultAttributes.toString());
          assertEquals("default_context", defaultAttributes.get("classLoaderSelection"));
          SemanticCallFacts.Fact explicitFact =
              analyzeTwin("adapter-pair-explicit", explicitRoot, explicitSource, slEdge(4));
          assertEquals(SemanticCallFacts.Certainty.POSSIBLE, explicitFact.certainty(),
              "the explicit-loader arm stays POSSIBLE — the"
                  + " explicitClassLoader conjunct is the sole blocker"
                  + " (limitation: " + explicitFact.limitation() + ")");
          Map<String, String> explicitAttributes = resolutionAttributes(explicitFact);
          assertEquals("true", explicitAttributes.get("callSiteBound"),
              () -> explicitAttributes.toString());
          assertEquals("explicit", explicitAttributes.get("classLoaderSelection"));
        }),
        DynamicTest.dynamicTest(row.receiverFqn() + "/" + row.method()
            + "/18-lineless-edge-keeps-provider-ambiguous", () -> {
          // The impl-review round-1 fold (the isUnique callSiteBound
          // conjunct's DEFINITE-blocker pin — deleting the conjunct
          // flipped NO test in the suite): the clean-twin apparatus
          // with a LINELESS edge — the sole load site keeps the
          // service-type hints (providerCount=1, descriptors
          // observed) while callSiteBound=false is the SOLE isUnique
          // blocker keeping the certainty POSSIBLE (the lineless
          // fallback cannot verify the caller or receiver —
          // ServiceLoaderCallSiteReader's bound rule). Every other
          // conjunct passes: deleting the callSiteBound conjunct
          // flips this cell to DEFINITE and fails it.
          Path root = temp.resolve("adapter-lineless");
          Path sourceRoot = root.resolve("src/main/java");
          RegistrationCallSiteMatrixSupport.write(sourceRoot, "demo/Bridge.java", """
              package demo;
              import java.util.*;
              class Bridge {
                void audit() { ServiceLoader.load(demo.Api.class).findFirst().ifPresent(value -> value.record()); }
              }
              """);
          RegistrationCallSiteMatrixSupport.write(sourceRoot, "demo/Api.java", API_SOURCE);
          RegistrationCallSiteMatrixSupport.write(
              sourceRoot, "demo/ProviderImpl.java", PROVIDER_SOURCE);
          RegistrationCallSiteMatrixSupport.compile(
              List.of(sourceRoot.resolve("demo/Api.java"),
                  sourceRoot.resolve("demo/ProviderImpl.java")),
              root.resolve("classes"));
          RegistrationCallSiteMatrixSupport.write(
              root.resolve("classes"), "META-INF/services/demo.Api", "demo.ProviderImpl\n");
          SemanticCallFacts.Fact fact =
              analyzeTwin("adapter-lineless", root, sourceRoot, slEdge(0));
          assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty(),
              "the lineless edge must keep the provider ambiguous"
                  + " (limitation: " + fact.limitation() + ")");
          Map<String, String> attributes = resolutionAttributes(fact);
          assertEquals("false", attributes.get("callSiteBound"), () -> attributes.toString());
          assertEquals("observed", attributes.get("descriptorStatus"));
          assertEquals("1", attributes.get("providerCount"));
          assertEquals("demo.ProviderImpl", attributes.get("providerCandidates"));
          assertEquals("ambiguous", attributes.get("selection"));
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

  /** The CR4 twins' shared provider interface source (PLAN-267 §12.2). */
  private static final String API_SOURCE = """
      package demo;
      public interface Api { void record(); }
      """;

  /** The CR4 twins' shared provider implementation source. */
  private static final String PROVIDER_SOURCE = """
      package demo;
      public class ProviderImpl implements Api {
        public void record() { }
      }
      """;

  /**
   * The CR4 twins' service_loader edge — caller {@code demo.Bridge#audit}
   * into callee {@code demo.ProviderImpl#record}, certaintyHint DEFINITE
   * (the plan's certainty-hint discipline: the ladder short-circuits
   * UNRESOLVED hints before the unique check, so only DEFINITE pins the
   * ladder itself).
   */
  private static CallEdge slEdge(int line) {
    return new CallEdge(
        new MethodSymbol("demo.Bridge", "audit", "()V"),
        new MethodSymbol("demo.ProviderImpl", "record", "()V"),
        line, "src/main/java/demo/Bridge.java",
        SemanticCallFacts.Certainty.DEFINITE, "service_loader");
  }

  /** Writes the twin's sources and returns its single service_loader fact. */
  private SemanticCallFacts.Fact slFact(
      String id, Map<String, String> sources, CallEdge edge) throws IOException {
    Path root = temp.resolve(id);
    Path sourceRoot = root.resolve("src/main/java");
    for (Map.Entry<String, String> entry : sources.entrySet()) {
      RegistrationCallSiteMatrixSupport.write(sourceRoot, entry.getKey(), entry.getValue());
    }
    return analyzeTwin(id, root, sourceRoot, edge);
  }

  /** Runs the adapter pipeline over one service_loader edge (cell 10's builder shape). */
  private SemanticCallFacts.Fact analyzeTwin(
      String id, Path root, Path sourceRoot, CallEdge edge) {
    AnalysisContext context = AnalysisContext.builder()
        .id(id)
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("k267-sl-matrix")
        .javaRelease(17)
        .repositoryRoot(root)
        .applicationClasses(root.resolve("classes"))
        .selectedProfile("test")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot,
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
    SemanticCallFacts facts = new JavaAnalysisAdapter()
        .analyze(context, new AnalysisGraph(
            List.of(edge), List.of(), java.util.Set.of(), "SootUp", "3.0.1", 1, 1));
    return facts.providerFacts().stream()
        .filter(item -> item.relationshipType().equals("service_loader"))
        .findFirst()
        .orElseThrow(() -> new AssertionError(
            "no service_loader fact minted (facts: " + facts.providerFacts() + ")"));
  }

  /** The single service_loader_resolution evidence's attribute map. */
  private static Map<String, String> resolutionAttributes(SemanticCallFacts.Fact fact) {
    return fact.evidence().stream()
        .filter(item -> item.kind().equals("service_loader_resolution"))
        .map(SemanticCallFacts.Evidence::attributes)
        .findFirst()
        .orElseThrow(() -> new AssertionError(
            "no service_loader_resolution evidence (evidence: " + fact.evidence() + ")"));
  }
}
