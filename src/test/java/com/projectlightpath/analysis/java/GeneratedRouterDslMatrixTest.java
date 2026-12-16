package com.projectlightpath.analysis.java;

import static com.projectlightpath.analysis.java.RegistrationCallSiteMatrixSupport.ArgumentShape;
import static com.projectlightpath.analysis.java.RegistrationCallSiteMatrixSupport.Mechanism;
import static com.projectlightpath.analysis.java.RegistrationCallSiteMatrixSupport.SiteGate;
import static com.projectlightpath.analysis.java.RegistrationCallSiteMatrixSupport.assertEntrypoint;
import static com.projectlightpath.analysis.java.RegistrationCallSiteMatrixSupport.assertNoEntrypoint;
import static com.projectlightpath.analysis.java.RegistrationCallSiteMatrixSupport.routerFacts;
import static com.projectlightpath.analysis.java.RegistrationCallSiteMatrixSupport.rows;
import static com.projectlightpath.analysis.java.RegistrationCallSiteMatrixSupport.springContextStubs;
import static com.projectlightpath.analysis.java.RegistrationCallSiteMatrixSupport.write;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.io.TempDir;

/**
 * #267 generated matrix — the two Router DSL rows (JAVAC_BOUND /
 * HANDLER_METHOD_REFERENCE / ROUTER_BEAN_RETURN). The javac-bound
 * member correlation is the #197-lineage precedent (spike receipt,
 * PLAN-267 §0: receiver FQN, 2-arg overload with the handler-interface
 * erasure, MemberReferenceTree element resolution, source-provenance
 * probe — both variants).
 *
 * <p>RED stage: the ADMIT cells fail (no facts mint today — the
 * FALSE_SILENCE surface this issue closes); the decline cells pass
 * vacuously at RED and become load-bearing at GREEN. The component
 * cells (1-canonical over @Configuration, 2-component over @Component)
 * are the plan's flagged risk (a): if the component-family mirror
 * check does not admit one of them, the GREEN gate adjusts the family
 * with the receipt — an empirical decision made at RED/GREEN, never
 * silently.
 */
final class GeneratedRouterDslMatrixTest {

  @TempDir
  Path temp;

  private static final String HANDLER_CALLEE = "demo.DemoHandler#handle";
  private static final List<String> ADMIT_EVIDENCE_KINDS =
      List.of("handler_method", "router_registration_call_site");

  @TestFactory
  Collection<DynamicTest> matrix() throws IOException {
    List<DynamicTest> tests = new ArrayList<>();
    for (var row : rows().stream()
        .filter(item -> item.mechanism() == Mechanism.JAVAC_BOUND
            && item.argument() == ArgumentShape.HANDLER_METHOD_REFERENCE
            && item.siteGate() == SiteGate.ROUTER_BEAN_RETURN)
        .toList()) {
      String variant = variantOf(row);
      String pkg = pkgOf(row);
      tests.add(cell(row, "1-configuration-admit", () -> {
        Path root = root(variant, pkg, "canonical");
        write(root, "demo/RouteConfig.java",
            configSource(pkg, "@Configuration", """
                return RouterFunctions.route(RequestPredicates.GET("/x"), handler::handle);"""));
        assertEntrypoint(routerFacts(temp, root, true), HANDLER_CALLEE,
            SemanticCallFacts.Certainty.POSSIBLE, ADMIT_EVIDENCE_KINDS);
      }));
      tests.add(cell(row, "2-component-admit", () -> {
        Path root = root(variant, pkg, "component");
        write(root, "demo/RouteConfig.java",
            configSource(pkg, "@Component", """
                return RouterFunctions.route(RequestPredicates.GET("/x"), handler::handle);"""));
        assertEntrypoint(routerFacts(temp, root, true), HANDLER_CALLEE,
            SemanticCallFacts.Certainty.POSSIBLE, ADMIT_EVIDENCE_KINDS);
      }));
      tests.add(cell(row, "3-no-metadata-unresolved", () -> {
        Path root = root(variant, pkg, "no-metadata");
        write(root, "demo/RouteConfig.java",
            configSource(pkg, "@Configuration", """
                return RouterFunctions.route(RequestPredicates.GET("/x"), handler::handle);"""));
        assertEntrypoint(routerFacts(temp, root, false), HANDLER_CALLEE,
            SemanticCallFacts.Certainty.UNRESOLVED, ADMIT_EVIDENCE_KINDS);
      }));
      tests.add(cell(row, "4-lookalike-receiver-decline", () -> {
        Path root = root(variant, pkg, "lookalike");
        // The lookalike carries the REAL route signature AND the cell
        // mirrors the ADMIT shape exactly (RouterFunction return under
        // @Bean/@Configuration, an uncast method-reference handler) —
        // so ONLY the receiver-FQN check can decline it (round-1 fold,
        // round-2 correction: a TypeCast handler or an Object return
        // would let the argument-shape and gate checks co-decline,
        // masking an owner-check regression; the K127b/K123
        // pins-nothing lesson).
        write(root, "demo/RouterFunctions.java", """
            package demo;
            public final class RouterFunctions {
              public static <T> %s.RouterFunction<T> route(
                  %s.RequestPredicates.RequestPredicate predicate,
                  %s.HandlerFunction<T> handler) {
                return null;
              }
            }
            """.formatted(pkg, pkg, pkg));
        write(root, "demo/RequestPredicates.java", """
            package demo;
            public final class RequestPredicates {
              public static %s.RequestPredicates.RequestPredicate GET(String pattern) {
                return null;
              }
            }
            """.formatted(pkg));
        write(root, "demo/RouteConfig.java", """
            package demo;
            import demo.RequestPredicates;
            import demo.RouterFunctions;
            import %s.RouterFunction;
            import org.springframework.context.annotation.Bean;
            import org.springframework.context.annotation.Configuration;
            @Configuration
            public class RouteConfig {
              private final DemoHandler handler = new DemoHandler();
              @Bean
              public RouterFunction<String> routes() {
                return RouterFunctions.route(RequestPredicates.GET("/x"), handler::handle);
              }
            }
            """.formatted(pkg));
        assertNoEntrypoint(routerFacts(temp, root, true), HANDLER_CALLEE);
      }));
      tests.add(cell(row, "5-lambda-handler-decline", () -> {
        // Pinned residual (PLAN-267 §7): an inline lambda binds no member
        // identity — the FALSE_SILENCE direction, pinned so it fails loudly
        // if ever silently "fixed" without the ledger moving.
        Path root = root(variant, pkg, "lambda");
        write(root, "demo/RouteConfig.java",
            configSource(pkg, "@Configuration", """
                return RouterFunctions.route(RequestPredicates.GET("/x"), request -> "x");"""));
        assertNoEntrypoint(routerFacts(temp, root, true), HANDLER_CALLEE);
      }));
      tests.add(cell(row, "6-builder-dsl-decline", () -> {
        // Pinned residual (PLAN-267 §7, the F6 correction): the BUILDER
        // forms only — a direct 2-arg route inside composition IS
        // discovered, so this cell must not use a composition wrapper.
        Path root = root(variant, pkg, "builder");
        write(root, "demo/RouteConfig.java",
            configSource(pkg, "@Configuration", """
                return RouterFunctions.route().GET("/x", handler::handle).build();"""));
        assertNoEntrypoint(routerFacts(temp, root, true), HANDLER_CALLEE);
      }));
      tests.add(cell(row, "7-helper-method-decline", () -> {
        Path root = root(variant, pkg, "helper");
        write(root, "demo/RouteConfig.java", """
            package demo;
            import %s.RequestPredicates;
            import %s.RouterFunction;
            import %s.RouterFunctions;
            import org.springframework.context.annotation.Configuration;
            @Configuration
            public class RouteConfig {
              private final DemoHandler handler = new DemoHandler();
              public RouterFunction<String> routes() {
                return RouterFunctions.route(RequestPredicates.GET("/x"), handler::handle);
              }
            }
            """.formatted(pkg, pkg, pkg));
        assertNoEntrypoint(routerFacts(temp, root, true), HANDLER_CALLEE);
      }));
      tests.add(cell(row, "7b-wrong-return-type-decline", () -> {
        // The gate's return-erasure axis (implementation review round 1):
        // @Bean present, RouterFunction return absent — a helper-shaped
        // return must decline, so the erasure check is load-bearing.
        Path root = root(variant, pkg, "wrong-return");
        write(root, "demo/RouteConfig.java", """
            package demo;
            import %s.RequestPredicates;
            import %s.RouterFunctions;
            import org.springframework.context.annotation.Bean;
            import org.springframework.context.annotation.Configuration;
            @Configuration
            public class RouteConfig {
              private final DemoHandler handler = new DemoHandler();
              @Bean
              public String routes() {
                RouterFunctions.route(RequestPredicates.GET("/x"), handler::handle);
                return "x";
              }
            }
            """.formatted(pkg, pkg));
        assertNoEntrypoint(routerFacts(temp, root, true), HANDLER_CALLEE);
      }));
      tests.add(cell(row, "8-error-typed-handler-decline", () -> {
        // CR-M4 (CodeRabbit round 1): the handler FILE declares the error
        // signature (static Missing handle) — javac resolves the method
        // element despite the error in the HANDLER's file, and the
        // pre-fix resolver minted the site (the config is clean). The
        // fix rejects error-typed handler signatures. Cell 1 is the
        // admit control (the same registration with a clean signature).
        Path root = root(variant, pkg, "error-handler");
        write(root, "demo/DemoHandler.java", """
            package demo;
            import %s.ServerRequest;
            public class DemoHandler {
              public Missing handle(ServerRequest request) { return null; }
            }
            """.formatted(pkg));
        write(root, "demo/RouteConfig.java",
            configSource(pkg, "@Configuration", """
                return RouterFunctions.route(RequestPredicates.GET("/x"), handler::handle);"""));
        SemanticCallFacts facts = routerFacts(temp, root, true);
        assertNoEntrypoint(facts, HANDLER_CALLEE);
        // CR-m5: assert the ABSENCE of the handler each fixture references —
        // an incorrect DemoHandler fact must fail this cell.
        assertTrue(facts.frameworkFacts().stream()
                .noneMatch(item -> item.relationshipType().equals("framework_entrypoint")
                    && item.modelRule().equals("spring-router-function")),
            "no router-handler fact at all may mint (facts: " + facts.frameworkFacts() + ")");
        // CR-M4/CR-M5 visibility dependency (the fold implementation
        // review's pin): the handler FILE's javac error that declined
        // the site must surface as a router_scan_source_error
        // diagnostic — never a silent miss.
        assertTrue(facts.diagnostics().stream()
                .anyMatch(item -> item.code().equals("router_scan_source_error")
                    && item.path().endsWith("DemoHandler.java")),
            "the handler file's error must be visible (diagnostics: "
                + facts.diagnostics() + ")");
      }));
      tests.add(cell(row, "9-classpath-origin-handler-decline", () -> {
        // CR-m3/m5 + CR2-1 (CodeRabbit round 2): the config references the
        // handler through a VALID bound reference; the cell PRECOMPILES
        // the RouteConfig against the stub tree and asserts the compile
        // is CLEAN before asserting the provenance decline — a config
        // compile error would otherwise make the absence assertion pass
        // on the error-drop, not the provenance rule.
        Path root = root(variant, pkg, "classpath-origin");
        write(root, "demo/RouteConfig.java",
            configSource(pkg, "@Configuration", """
                return RouterFunctions.route(RequestPredicates.GET("/x"), handler::handle);""")
                .replace("DemoHandler handler = new DemoHandler()",
                    "LibHandler handler = new LibHandler()"));
        Path libRoot = temp.resolve(variant + "-classpath-origin-lib")
            .resolve("src/main/java");
        write(libRoot, "demo/LibHandler.java", """
            package demo;
            import %s.ServerRequest;
            public class LibHandler {
              public String handle(ServerRequest request) { return "x"; }
            }
            """.formatted(pkg));
        // The lib compile needs the variant's ServerRequest stub on its
        // classpath: compile the stub alongside the handler.
        Path originClasses = temp.resolve(variant + "-classpath-origin-classes");
        RegistrationCallSiteMatrixSupport.compile(
            List.of(root.resolve(pkg.replace('.', '/')).resolve("ServerRequest.java"),
                libRoot.resolve("demo/LibHandler.java")),
            originClasses);
        // CR2-1: the config compile-clean precheck — the fixture's
        // RouteConfig compiles against the stub tree + the compiled
        // LibHandler on the classpath (a compile failure here fails the
        // CELL, not the absence assertion).
        RegistrationCallSiteMatrixSupport.compile(
            List.of(root.resolve(pkg.replace('.', '/')).resolve("RequestPredicates.java"),
                root.resolve(pkg.replace('.', '/')).resolve("HandlerFunction.java"),
                root.resolve(pkg.replace('.', '/')).resolve("RouterFunction.java"),
                root.resolve(pkg.replace('.', '/')).resolve("RouterFunctions.java"),
                root.resolve("org/springframework/context/annotation/Bean.java"),
                root.resolve("org/springframework/context/annotation/Configuration.java"),
                root.resolve("demo/RouteConfig.java")),
            temp.resolve(variant + "-classpath-origin-configcheck"),
            originClasses);
        SemanticCallFacts facts = routerFacts(temp, root, true, originClasses);
        // CR-m5 + the round-5 fold: the scan's javac classpath now CARRIES
        // the compiled LibHandler (applicationClasses = originClasses), so
        // the handler resolves to a CLASS-FILE element and the decline
        // fires at the PROVENANCE rule — not at unresolved-symbol (the
        // pre-round-5 shape) and not at the error-drop (the precheck
        // proves the config compiles clean against the same classes).
        // Assert the LIB handler's absence — an incorrect
        // demo.LibHandler#handle fact must fail this cell.
        assertTrue(RegistrationCallSiteMatrixSupport
                .entrypoints(facts, "demo.LibHandler#handle").isEmpty(),
            "the classpath-origin handler must not mint (facts: " + facts.frameworkFacts() + ")");
        assertNoEntrypoint(facts, HANDLER_CALLEE);
      }));
      tests.add(cell(row, "10-static-import-admit", () -> {
        // CR-M2 (CodeRabbit round 1): a static-imported route(...) is an
        // IDENTIFIER select — the pre-fix MemberSelectTree gate dropped
        // the handler. The bound-owner FQN and overload checks still
        // decline lookalikes.
        Path root = root(variant, pkg, "static-import");
        write(root, "demo/RouteConfig.java", """
            package demo;
            import static %s.RouterFunctions.route;
            import static %s.RequestPredicates.GET;
            import %s.RouterFunction;
            import org.springframework.context.annotation.Bean;
            import org.springframework.context.annotation.Configuration;
            @Configuration
            public class RouteConfig {
              private final DemoHandler handler = new DemoHandler();
              @Bean
              public RouterFunction<String> routes() {
                return route(GET("/x"), handler::handle);
              }
            }
            """.formatted(pkg, pkg, pkg));
        assertEntrypoint(routerFacts(temp, root, true), HANDLER_CALLEE,
            SemanticCallFacts.Certainty.POSSIBLE, ADMIT_EVIDENCE_KINDS);
      }));
      tests.add(cell(row, "11-same-overload-routes-share-one-fact", () -> {
        // CR-M3 (CodeRabbit round 1): the SHARED-fact half of the pin —
        // two routes binding the SAME (ServerRequest) overload mint ONE
        // fact; the sibling 11b cell pins the two-fact half (both
        // overloads registered once each).
        Path root = root(variant, pkg, "overloads");
        write(root, "demo/DemoHandler.java", """
            package demo;
            import %s.ServerRequest;
            public class DemoHandler {
              public String handle(ServerRequest request) { return "x"; }
              public String handle(String plain) { return "y"; }
            }
            """.formatted(pkg));
        write(root, "demo/RouteConfig.java", """
            package demo;
            import %s.RequestPredicates;
            import %s.RouterFunction;
            import %s.RouterFunctions;
            import org.springframework.context.annotation.Bean;
            import org.springframework.context.annotation.Configuration;
            @Configuration
            public class RouteConfig {
              private final DemoHandler handler = new DemoHandler();
              @Bean
              public RouterFunction<String> routes() {
                RouterFunctions.route(RequestPredicates.GET("/a"), handler::handle);
                return RouterFunctions.route(RequestPredicates.GET("/b"), handler::handle);
              }
            }
            """.formatted(pkg, pkg, pkg));
        // Both routes bind the SAME overload (ServerRequest) — ONE fact.
        // The two-fact pin is the sibling 11b cell.
        assertEntrypoint(routerFacts(temp, root, true), HANDLER_CALLEE,
            SemanticCallFacts.Certainty.POSSIBLE, ADMIT_EVIDENCE_KINDS);
      }));
      tests.add(cell(row, "11b-two-overloads-two-facts", () -> {
        // CR-M3: the OVERLOAD shape is the servlet/reactive ServerRequest
        // split (CodeRabbit's own example) — one class defines
        // handle(servlet ServerRequest) and handle(reactive
        // ServerRequest); a config registering BOTH variants' routes
        // binds two different methods that the pre-fix binaryName#name
        // grouping collapsed into one fact.
        Path root = root(variant, pkg, "overloads-two");
        String otherPkg = variant.equals("servlet")
            ? "org.springframework.web.reactive.function.server"
            : "org.springframework.web.servlet.function";
        RegistrationCallSiteMatrixSupport.routerStubs(root,
            variant.equals("servlet") ? "reactive" : "servlet");
        write(root, "demo/DemoHandler.java", """
            package demo;
            public class DemoHandler {
              public String handle(%s.ServerRequest request) { return "x"; }
              public String handle(%s.ServerRequest request) { return "y"; }
            }
            """.formatted(pkg, otherPkg));
        write(root, "demo/RouteConfig.java", """
            package demo;
            import %s.RequestPredicates;
            import %s.RouterFunction;
            import %s.RouterFunctions;
            import org.springframework.context.annotation.Bean;
            import org.springframework.context.annotation.Configuration;
            @Configuration
            public class RouteConfig {
              private final DemoHandler handler = new DemoHandler();
              @Bean
              public %s.RouterFunction<String> thisVariant() {
                return RouterFunctions.route(RequestPredicates.GET("/this"), handler::handle);
              }
              @Bean
              public %s.RouterFunction<String> otherVariant() {
                return %s.RouterFunctions.route(
                    %s.RequestPredicates.GET("/other"), handler::handle);
              }
            }
            """.formatted(pkg, pkg, pkg, pkg, otherPkg, otherPkg, otherPkg));
        SemanticCallFacts facts = routerFacts(temp, root, true);
        // Both registrations bind DIFFERENT overloads of the SAME member
        // name — TWO facts after the bound-signature fix; ONE today
        // (the RED receipt).
        org.junit.jupiter.api.Assertions.assertEquals(2,
            RegistrationCallSiteMatrixSupport.entrypoints(facts, HANDLER_CALLEE).size(),
            "two bound overloads must mint two distinct facts (facts: "
                + facts.frameworkFacts() + ")");
      }));
      // CR2-4 (CodeRabbit round 2): the nested unresolved signature —
      // Mono<Missing> is top-level DECLARED with an ERROR argument; the
      // pre-fix check (top-level ERROR only) minted the site.
      tests.add(cell(row, "8c-generic-wrapped-unresolved-signature-decline", () -> {
        Path root = root(variant, pkg, "mono-missing");
        write(root, "demo/Mono.java", """
            package demo;
            public final class Mono<T> { }
            """);
        write(root, "demo/DemoHandler.java", """
            package demo;
            import %s.ServerRequest;
            public class DemoHandler {
              public Mono<Missing> handle(ServerRequest request) { return null; }
            }
            """.formatted(pkg));
        write(root, "demo/RouteConfig.java",
            configSource(pkg, "@Configuration", """
                return RouterFunctions.route(RequestPredicates.GET("/x"), handler::handle);"""));
        SemanticCallFacts facts = routerFacts(temp, root, true);
        assertNoEntrypoint(facts, HANDLER_CALLEE);
        assertTrue(facts.frameworkFacts().stream()
                .noneMatch(item -> item.relationshipType().equals("framework_entrypoint")
                    && item.modelRule().equals("spring-router-function")),
            "no router-handler fact may mint (facts: " + facts.frameworkFacts() + ")");
        assertTrue(facts.diagnostics().stream()
                .anyMatch(item -> item.code().equals("router_scan_source_error")
                    && item.path().endsWith("DemoHandler.java")),
            "the handler file's error must be visible (diagnostics: "
                + facts.diagnostics() + ")");
      }));
      tests.add(cell(row, "8d-typevar-bound-unresolved-signature-decline", () -> {
        // §11.1 (the impl-review round-1 fold) + round-3 correction: the
        // TYPEVAR-bound shape — `<T extends Missing>` in the RETURN type,
        // a BARE method reference (a cast makes the argument a
        // TypeCastTree and the route() gate returns before the walk
        // runs — the pre-fix cell was cast-vacuous). The return type's
        // type variable carries an ERROR upper bound; the recursive
        // walk's TYPEVAR arm declines.
        Path root = root(variant, pkg, "typevar-bound");
        write(root, "demo/DemoHandler.java", """
            package demo;
            import %s.ServerRequest;
            public class DemoHandler {
              public <T extends Missing> Comparable<T> handle(ServerRequest request) {
                return null;
              }
            }
            """.formatted(pkg));
        write(root, "demo/RouteConfig.java", """
            package demo;
            import %s.RequestPredicates;
            import %s.RouterFunction;
            import %s.RouterFunctions;
            import org.springframework.context.annotation.Bean;
            import org.springframework.context.annotation.Configuration;
            @Configuration
            public class RouteConfig {
              private final DemoHandler handler = new DemoHandler();
              @Bean
              public RouterFunction<Comparable<String>> routes() {
                return RouterFunctions.route(RequestPredicates.GET("/x"), handler::handle);
              }
            }
            """.formatted(pkg, pkg, pkg));
        SemanticCallFacts facts = routerFacts(temp, root, true);
        assertNoEntrypoint(facts, HANDLER_CALLEE);
        assertTrue(facts.frameworkFacts().stream()
                .noneMatch(item -> item.relationshipType().equals("framework_entrypoint")
                    && item.modelRule().equals("spring-router-function")),
            "no router-handler fact may mint (facts: " + facts.frameworkFacts() + ")");
        // The TYPEVAR-arm pin (the impl-review round-4 fold): the
        // RouteConfig compiles CLEAN (RouterFunction<Comparable<String>>
        // binds the bare reference), so the ONLY path to no-fact is the
        // walk's TYPEVAR arm declining — and the handler-file diagnostic
        // (reachable ONLY through handlerErrorDeclines) proves the arm
        // ran. Deleting the arm lets the site mint and BOTH assertions
        // fail.
        assertTrue(facts.diagnostics().stream()
                .anyMatch(item -> item.code().equals("router_scan_source_error")
                    && item.path().endsWith("DemoHandler.java")),
            "the handler file's error must be visible (the TYPEVAR arm"
                + " declined it — diagnostics: " + facts.diagnostics() + ")");
      }));
      // CR5-1 (CodeRabbit round 5, PLAN §13): the ENCLOSING-TYPE gap —
      // a handler returning Outer<Missing>.Inner: Inner's mirror is
      // top-level DECLARED with no arguments of its own; Missing rides
      // getEnclosingType(), which the pre-fix walk never visited. javac
      // binds the method reference and reports the error only in the
      // HANDLER file, so the config-file filter cannot see it and the
      // pre-fix resolver minted a handler fact off an unresolved
      // signature. RED probe: asserts the DECLINE the GREEN fold
      // delivers.
      tests.add(cell(row, "8e-enclosing-type-unresolved-signature-decline", () -> {
        Path root = root(variant, pkg, "enclosing-missing");
        write(root, "demo/Outer.java", """
            package demo;
            public class Outer<T> { public class Inner { } }
            """);
        write(root, "demo/DemoHandler.java", """
            package demo;
            import %s.ServerRequest;
            public class DemoHandler {
              public Outer<Missing>.Inner handle(ServerRequest request) { return null; }
            }
            """.formatted(pkg));
        // The wildcard return (the 8f control's shape): the config
        // compiles CLEAN — the only path to no-fact is the walk's
        // enclosing-type arm declining the handler's signature.
        write(root, "demo/RouteConfig.java", """
            package demo;
            import %s.RequestPredicates;
            import %s.RouterFunction;
            import %s.RouterFunctions;
            import org.springframework.context.annotation.Bean;
            import org.springframework.context.annotation.Configuration;
            @Configuration
            public class RouteConfig {
              private final DemoHandler handler = new DemoHandler();
              @Bean
              public RouterFunction<?> routes() {
                return RouterFunctions.route(RequestPredicates.GET("/x"), handler::handle);
              }
            }
            """.formatted(pkg, pkg, pkg));
        SemanticCallFacts facts = routerFacts(temp, root, true);
        assertNoEntrypoint(facts, HANDLER_CALLEE);
        assertTrue(facts.frameworkFacts().stream()
                .noneMatch(item -> item.relationshipType().equals("framework_entrypoint")
                    && item.modelRule().equals("spring-router-function")),
            "no router-handler fact may mint (facts: " + facts.frameworkFacts() + ")");
        assertTrue(facts.diagnostics().stream()
                .anyMatch(item -> item.code().equals("router_scan_source_error")
                    && item.path().endsWith("DemoHandler.java")),
            "the handler file's error must be visible (the enclosing-type"
                + " arm declined it — diagnostics: " + facts.diagnostics() + ")");
      }));
      // CR5-1 positive control: the RESOLVED enclosing type
      // (Outer<String>.Inner) must still MINT — the walk must not
      // over-decline a bound inner type. Passes at RED.
      tests.add(cell(row, "8f-enclosing-type-resolved-signature-admits", () -> {
        Path root = root(variant, pkg, "enclosing-string");
        write(root, "demo/Outer.java", """
            package demo;
            public class Outer<T> { public class Inner { } }
            """);
        write(root, "demo/DemoHandler.java", """
            package demo;
            import %s.ServerRequest;
            public class DemoHandler {
              public Outer<String>.Inner handle(ServerRequest request) { return null; }
            }
            """.formatted(pkg));
        // The wildcard return lets route()'s T infer to Inner (the
        // RouterFunction<String> template cannot bind a handler
        // returning a nested type — the config would error and the
        // absence would pass on the error-drop, not the control).
        write(root, "demo/RouteConfig.java", """
            package demo;
            import %s.RequestPredicates;
            import %s.RouterFunction;
            import %s.RouterFunctions;
            import org.springframework.context.annotation.Bean;
            import org.springframework.context.annotation.Configuration;
            @Configuration
            public class RouteConfig {
              private final DemoHandler handler = new DemoHandler();
              @Bean
              public RouterFunction<?> routes() {
                return RouterFunctions.route(RequestPredicates.GET("/x"), handler::handle);
              }
            }
            """.formatted(pkg, pkg, pkg));
        assertEntrypoint(routerFacts(temp, root, true), HANDLER_CALLEE,
            SemanticCallFacts.Certainty.POSSIBLE, ADMIT_EVIDENCE_KINDS);
      }));
      // CR5-2 (CodeRabbit round 5, PLAN §13): the site spelling must
      // preserve whitespace INSIDE route string literals — the pre-fold
      // \s+ collapse rendered GET("/a  b") as GET("/a b"), so two
      // distinct declarations could share one evidence spelling. The
      // three probes (plain, escaped-quote, text-block) assert the
      // verbatim double space survives. RED probes.
      tests.add(cell(row, "13-route-literal-whitespace-preserved", () -> {
        Path root = root(variant, pkg, "literal-whitespace");
        write(root, "demo/RouteConfig.java",
            configSource(pkg, "@Configuration", """
                return RouterFunctions.route(RequestPredicates.GET("/a  b"), handler::handle);"""));
        SemanticCallFacts facts = routerFacts(temp, root, true);
        assertEntrypoint(facts, HANDLER_CALLEE,
            SemanticCallFacts.Certainty.POSSIBLE, ADMIT_EVIDENCE_KINDS);
        assertTrue(facts.frameworkFacts().stream()
                .flatMap(item -> item.evidence().stream())
                .filter(item -> item.kind().equals("router_registration_call_site"))
                .flatMap(item -> item.symbols().stream())
                .anyMatch(symbol -> symbol.contains("\"/a  b\"")),
            "the plain literal's double space must be preserved verbatim"
                + " (symbols: " + symbols(facts) + ")");
        Path escapeRoot = root(variant, pkg, "literal-whitespace-escape");
        write(escapeRoot, "demo/RouteConfig.java",
            configSource(pkg, "@Configuration", """
                return RouterFunctions.route(RequestPredicates.GET("/a\\"b  c"), handler::handle);"""));
        SemanticCallFacts escapeFacts = routerFacts(temp, escapeRoot, true);
        assertTrue(escapeFacts.frameworkFacts().stream()
                .flatMap(item -> item.evidence().stream())
                .filter(item -> item.kind().equals("router_registration_call_site"))
                .flatMap(item -> item.symbols().stream())
                .anyMatch(symbol -> symbol.contains("b  c") && !symbol.contains("b c")),
            "the escaped-quote literal's interior double space must be"
                + " preserved (symbols: " + symbols(escapeFacts) + ")");
        Path blockRoot = root(variant, pkg, "literal-whitespace-block");
        write(blockRoot, "demo/RouteConfig.java",
            configSource(pkg, "@Configuration", """
                return RouterFunctions.route(RequestPredicates.GET(\"\"\"
                    /a  b
                    \"\"\"), handler::handle);"""));
        SemanticCallFacts blockFacts = routerFacts(temp, blockRoot, true);
        assertTrue(blockFacts.frameworkFacts().stream()
                .flatMap(item -> item.evidence().stream())
                .filter(item -> item.kind().equals("router_registration_call_site"))
                .flatMap(item -> item.symbols().stream())
                .anyMatch(symbol -> symbol.contains("/a  b")),
            "the text-block literal's interior double space must be"
                + " preserved (symbols: " + symbols(blockFacts) + ")");
      }));
      tests.add(cell(row, "12b-route-fails-to-bind-emits-diagnostic", () -> {
        // CR3-1(a) (CodeRabbit round 3, PLAN §12.1): a config whose
        // route() call itself FAILS TO BIND — handler::nonexistent —
        // the javac error lands ON the route line; no site ever
        // collects (every collector path declines), so the MARKER arm
        // carries the diagnostic. Path-scoped to RouteConfig.java
        // (the recordHandlerErrorDecline mislabel — an error-typed
        // handler symbol against a clean owner — may add an extra
        // entry; the over-report direction, receipted at RED).
        Path root = root(variant, pkg, "bind-failure");
        write(root, "demo/RouteConfig.java",
            configSource(pkg, "@Configuration", """
                return RouterFunctions.route(RequestPredicates.GET("/x"), handler::nonexistent);"""));
        SemanticCallFacts facts = routerFacts(temp, root, true);
        assertNoEntrypoint(facts, HANDLER_CALLEE);
        assertTrue(facts.frameworkFacts().stream()
                .noneMatch(item -> item.relationshipType().equals("framework_entrypoint")
                    && item.modelRule().equals("spring-router-function")),
            "no router-handler fact may mint (facts: " + facts.frameworkFacts() + ")");
        assertTrue(facts.diagnostics().stream()
                .anyMatch(item -> item.code().equals("router_scan_source_error")
                    && item.path().endsWith("RouteConfig.java")),
            "the bind-failure config must surface the marker-arm diagnostic"
                + " (diagnostics: " + facts.diagnostics() + ")");
      }));
      tests.add(cell(row, "12-erroring-config-emits-diagnostic", () -> {
        // CR-M5 (CodeRabbit round 1): a javac error in the router CONFIG
        // drops its sites — the miss must be VISIBLE as a scan-global
        // diagnostic (the AGENTS incomplete-scan-visibility rule), never
        // a silent clean scan.
        Path root = root(variant, pkg, "erroring-config");
        write(root, "demo/RouteConfig.java",
            configSource(pkg, "@Configuration", """
                Missing undefined = null;
                return RouterFunctions.route(RequestPredicates.GET("/x"), handler::handle);"""));
        SemanticCallFacts facts = routerFacts(temp, root, true);
        assertNoEntrypoint(facts, HANDLER_CALLEE);
        assertTrue(facts.diagnostics().stream()
                .anyMatch(item -> item.code().startsWith("router_scan")),
            "the rejected router config must surface a scan diagnostic"
                + " (diagnostics: " + facts.diagnostics() + ")");
      }));
    }
    return tests;
  }

  private static String variantOf(
      com.projectlightpath.analysis.java.RegistrationCallSiteMatrixSupport.RowSpec row) {
    return row.receiverFqn().contains(".servlet.") ? "servlet" : "reactive";
  }

  private static String pkgOf(
      com.projectlightpath.analysis.java.RegistrationCallSiteMatrixSupport.RowSpec row) {
    return row.receiverFqn().substring(0, row.receiverFqn().lastIndexOf('.'));
  }

  /** The CR5-2 probes' rendered spelling list for assertion messages. */
  private static String symbols(SemanticCallFacts facts) {
    return facts.frameworkFacts().stream()
        .flatMap(item -> item.evidence().stream())
        .filter(item -> item.kind().equals("router_registration_call_site"))
        .flatMap(item -> item.symbols().stream())
        .toList().toString();
  }

  /** The canonical router config class around one routes() return, with the config annotation chosen. */
  private static String configSource(String pkg, String componentAnnotation, String returnBody) {
    String componentImport = componentAnnotation.equals("@Component")
        ? "import org.springframework.stereotype.Component;"
        : "import org.springframework.context.annotation.Configuration;";
    return """
        package demo;
        import %s.RequestPredicates;
        import %s.RouterFunction;
        import %s.RouterFunctions;
        import org.springframework.context.annotation.Bean;
        %s
        %s
        public class RouteConfig {
          private final DemoHandler handler = new DemoHandler();
          @Bean
          public RouterFunction<String> routes() {
            %s
          }
        }
        """.formatted(pkg, pkg, pkg, componentImport, componentAnnotation, returnBody);
  }

  private Path root(String variant, String pkg, String axis) throws IOException {
    Path root = temp.resolve(variant + "-" + axis).resolve("src/main/java");
    RegistrationCallSiteMatrixSupport.routerStubs(root, variant);
    springContextStubs(root);
    write(root, "demo/DemoHandler.java", """
        package demo;
        import %s.ServerRequest;
        public class DemoHandler {
          public String handle(ServerRequest request) { return "x"; }
        }
        """.formatted(pkg));
    return root;
  }

  private static DynamicTest cell(
      com.projectlightpath.analysis.java.RegistrationCallSiteMatrixSupport.RowSpec row,
      String axis, ThrowingCell body) {
    return DynamicTest.dynamicTest(
        row.receiverFqn() + "/" + row.method() + "/" + axis,
        () -> body.run());
  }

  @FunctionalInterface
  private interface ThrowingCell {
    void run() throws Exception;
  }
}
