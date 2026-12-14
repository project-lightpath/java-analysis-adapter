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
        Path root = root(variant, pkg, "error-handler");
        write(root, "demo/RouteConfig.java",
            configSource(pkg, "@Configuration", """
                return RouterFunctions.route(RequestPredicates.GET("/x"), Missing::handle);"""));
        assertNoEntrypoint(routerFacts(temp, root, true), HANDLER_CALLEE);
      }));
      tests.add(cell(row, "9-classpath-origin-handler-decline", () -> {
        // Pinned residual (PLAN-267 §4.2/§7, F3): the handler resolves
        // against a class-file element (applicationClasses), not a
        // selected source unit — no source anchor exists, the site
        // declines.
        Path root = root(variant, pkg, "classpath-origin");
        write(root, "demo/RouteConfig.java",
            configSource(pkg, "@Configuration", """
                return RouterFunctions.route(RequestPredicates.GET("/x"), LibHandler::handle);""")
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
        RegistrationCallSiteMatrixSupport.compile(
            List.of(root.resolve(pkg.replace('.', '/')).resolve("ServerRequest.java"),
                libRoot.resolve("demo/LibHandler.java")),
            temp.resolve("classes"));
        assertNoEntrypoint(routerFacts(temp, root, true), HANDLER_CALLEE);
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
