package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.tools.JavaCompiler;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * S1 (sootup lane): the #41 reverse chain joined end-to-end by a signed public-symbol attestation (RFE)
 * attestation for the dependency public symbol, with the complete pinned
 * branch inventory from PLAN-83.
 */
@Tag("sootup")
class AttestationReverseChainSootupTest {
  @TempDir Path temp;

  @Test
  void attestedDependencySymbolJoinsTheFullReverseChain() throws IOException {
    SemanticCallFacts facts = chainFacts();

    AttestationReverseChain result = AttestationReverseChainQuery.query(
        facts,
        new AttestationSymbol(
            "org.springframework.data.jpa.repository.support.SimpleJpaRepository",
            "save",
            "(Ljava/lang/Object;)Ljava/lang/Object;"));

    assertEquals(AttestationReverseChain.MappingStatus.MATCHED, result.mappingStatus(),
        result.toString());

    // Exactly one root chain: delegation (definite, unconfirmed start) ->
    // declared_invokes (possible) -> invokes (definite) -> route root (possible).
    assertEquals(1, result.chains().size(), result.toString());
    AttestationReverseChain.Chain chain = result.chains().get(0);
    assertEquals(3, chain.edges().size(), chain.toString());
    assertEquals("delegated_implementation", chain.edges().get(0).relationshipType());
    assertEquals(SemanticCallFacts.Certainty.DEFINITE, chain.edges().get(0).certainty());
    assertEquals(AttestationReverseChain.DescriptorStatus.UNCONFIRMED,
        chain.edges().get(0).descriptorStatus());
    assertEquals("demo.AccountRepository#save", chain.edges().get(0).caller());
    assertEquals("declared_invokes", chain.edges().get(1).relationshipType());
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, chain.edges().get(1).certainty());
    assertEquals("demo.AccountService#create", chain.edges().get(1).caller());
    assertEquals("invokes", chain.edges().get(2).relationshipType());
    assertEquals(SemanticCallFacts.Certainty.DEFINITE, chain.edges().get(2).certainty());
    assertEquals("demo.AccountController#create", chain.edges().get(2).caller());
    assertEquals("external HTTP GET /accounts", chain.root().caller());
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, chain.root().certainty());
    assertEquals("framework_entrypoint", chain.root().relationshipType());
    assertFalse(chain.allEdgesDefinite());
    assertFalse(chain.definite());
    assertEquals(AttestationReverseChain.DescriptorStatus.UNCONFIRMED,
        chain.root().descriptorStatus());

    // Exactly two unterminated branches: the OtherService fan-in and the
    // spring-data-proxy generated_implementation branch.
    assertEquals(2, result.unterminated().size(), result.toString());
    assertTrue(result.unterminated().stream().anyMatch(branch ->
            branch.reason().equals("no_entrypoint_reached")
                && branch.edges().size() == 2
                && branch.edges().get(1).caller().equals("demo.OtherService#touch")
                && branch.edges().get(1).relationshipType().equals("declared_invokes")),
        result.unterminated().toString());
    assertTrue(result.unterminated().stream().anyMatch(branch ->
            branch.reason().equals("no_entrypoint_reached")
                && branch.edges().size() == 2
                && branch.edges().get(1).caller().startsWith("spring-data-proxy:")
                && branch.edges().get(1).relationshipType().equals("generated_implementation")),
        result.unterminated().toString());

    // #100 (ADR-0057): one representative per unique entrypoint — here
    // the single chain, verbatim.
    assertEquals(1, result.entrypoints().size(), result.toString());
    assertEquals(result.chains().get(0), result.entrypoints().get(0));
  }

  /** S17: the checked-in example manifest is ingested and triggers the analysis. */
  @Test
  void exampleManifestIsIngestedAndTriggersTheAnalysis() throws IOException {
    AttestationManifest manifest = AttestationManifest.load(
        resource("attestation/example-attestation-manifest.json"));
    assertEquals(2, manifest.symbols().size());

    String actual = AttestationReverseChainJsonWriter.toJson(
        AttestationManifestAnalysis.analyze(chainFacts(), manifest));
    String expected = resourceText("attestation/expected-attestation-analysis.json");
    assertEquals(expected.strip(), actual.strip(),
        "the golden attestation analysis output changed");
  }

  private static Path resource(String name) throws IOException {
    Path target = Files.createTempFile("attestation-resource", ".json");
    Files.writeString(target, resourceText(name));
    return target;
  }

  private static String resourceText(String name) throws IOException {
    try (var input = AttestationReverseChainSootupTest.class
        .getClassLoader().getResourceAsStream(name)) {
      if (input == null) {
        throw new AssertionError("missing test resource: " + name);
      }
      return new String(input.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
    }
  }

  /** The #41 reverse chain fixture, shared by S1 and the manifest cell. */
  private SemanticCallFacts chainFacts() throws IOException {
    Path root = temp.resolve("chain");
    Path sourceRoot = root.resolve("src/main/java");
    Path stubs = root.resolve("stubs");
    Path classes = root.resolve("target/classes");
    writeStubs(stubs);
    write(sourceRoot, "demo/Account.java", "package demo; public class Account {}\n");
    write(sourceRoot, "demo/AccountRepository.java", """
        package demo;
        public interface AccountRepository
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          Account findByAccountNumber(String number);
        }
        """);
    write(sourceRoot, "demo/AccountService.java", """
        package demo;
        public class AccountService {
          private final AccountRepository accountRepository;
          public AccountService(AccountRepository accountRepository) {
            this.accountRepository = accountRepository;
          }
          public Account create(Account account) {
            accountRepository.save(account);
            return accountRepository.findByAccountNumber("x");
          }
        }
        """);
    write(sourceRoot, "demo/OtherService.java", """
        package demo;
        public class OtherService {
          private final AccountRepository accountRepository;
          public OtherService(AccountRepository accountRepository) {
            this.accountRepository = accountRepository;
          }
          public void touch(Account account) {
            accountRepository.save(account);
          }
        }
        """);
    write(sourceRoot, "demo/AccountController.java", """
        package demo;
        import org.springframework.web.bind.annotation.GetMapping;
        import org.springframework.web.bind.annotation.RestController;
        @RestController
        public class AccountController {
          private final AccountService accountService;
          public AccountController(AccountService accountService) {
            this.accountService = accountService;
          }
          @GetMapping("/accounts")
          public Account create(Account account) {
            return accountService.create(account);
          }
        }
        """);
    compile(sourceRoot, stubs, classes);
    return new JavaAnalysisAdapter().analyze(AnalysisContext.builder()
        .id("attestation-join-s1")
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("fsi-spring-boot")
        .javaRelease(17)
        .repositoryRoot(root)
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "spring-bean-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"))
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "spring-data-repository-contract", "source_interface_metadata",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"))
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "spring-web-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"))
        .provenance(AnalysisContext.Provenance.forTesting())
        .build());
  }

  private static void writeStubs(Path stubs) throws IOException {
    write(stubs, "org/springframework/data/repository/Repository.java", """
        package org.springframework.data.repository;
        public interface Repository<T, ID> {}
        """);
    write(stubs, "org/springframework/data/repository/CrudRepository.java", """
        package org.springframework.data.repository;
        public interface CrudRepository<T, ID> extends Repository<T, ID> {
          <S extends T> S save(S entity);
          long count();
        }
        """);
    write(stubs, "org/springframework/data/jpa/repository/JpaRepository.java", """
        package org.springframework.data.jpa.repository;
        public interface JpaRepository<T, ID>
            extends org.springframework.data.repository.CrudRepository<T, ID> {}
        """);
    write(stubs, "org/springframework/web/bind/annotation/RestController.java", """
        package org.springframework.web.bind.annotation;
        public @interface RestController {}
        """);
    write(stubs, "org/springframework/web/bind/annotation/GetMapping.java", """
        package org.springframework.web.bind.annotation;
        public @interface GetMapping {
          String[] value() default {};
          String[] path() default {};
        }
        """);
  }

  private static void write(Path root, String relative, String content) throws IOException {
    Path target = root.resolve(relative);
    Files.createDirectories(target.getParent());
    Files.writeString(target, content);
  }

  private static void compile(Path sourceRoot, Path stubs, Path classes) throws IOException {
    Path stubClasses = classes.resolveSibling("stub-classes");
    compile(Files.walk(stubs)
        .filter(path -> path.toString().endsWith(".java"))
        .sorted()
        .toList(), null, stubClasses);
    compile(Files.walk(sourceRoot)
        .filter(path -> path.toString().endsWith(".java"))
        .sorted()
        .toList(), stubClasses, classes);
  }

  private static void compile(List<Path> sources, Path classpath, Path classes)
      throws IOException {
    Files.createDirectories(classes);
    JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
    try (StandardJavaFileManager fileManager = compiler.getStandardFileManager(null, null, null)) {
      var units = fileManager.getJavaFileObjectsFromFiles(
          sources.stream().map(Path::toFile).toList());
      List<String> options = new java.util.ArrayList<>(
          List.of("--release", "17", "-d", classes.toString()));
      if (classpath != null) {
        options.add("-cp");
        options.add(classpath.toString());
      }
      if (!compiler.getTask(null, fileManager, null, options, null, units).call()) {
        throw new IllegalStateException("test compilation failed");
      }
    }
  }
}
