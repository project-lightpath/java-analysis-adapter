package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.ResourceLock;

/**
 * Equivalence-class tests for the Spring Data delegation promotion ladder
 * (issue #41 Edge 2, FLPATH-5075 rule) and the scan-global diagnostics
 * surface on SemanticCallFacts.
 *
 * <p>The methods share a resource lock: each runs a full adapter analysis
 * with an in-JVM javac index, and the default surefire lane's heap budget
 * (1 GB per parallel slot, four slots) was measured before this class
 * existed — serializing the class's javac load keeps the lane's peak
 * concurrent-javac footprint at its measured level.
 */
@ResourceLock("javac-adapter-analysis")
class SpringDataDelegationLadderTest {
  @TempDir Path temp;

  @Test
  void crudDelegationIsDefiniteWithoutOverrideMechanisms() throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        public interface AccountRepository
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          Account findByAccountNumber(String number);
        }
        """));
    SemanticCallFacts.Fact save = delegationFact(facts, "demo.AccountRepository#save");
    assertEquals(SemanticCallFacts.Certainty.DEFINITE, save.certainty());
    assertEquals(
        "org.springframework.data.jpa.repository.support.SimpleJpaRepository#save",
        save.callee());
    SemanticCallFacts.Fact derived = delegationFact(
        facts, "demo.AccountRepository#findByAccountNumber");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, derived.certainty());
    // Issue #66 default-on delta (#23 canonical repository signatures):
    // the evidence attribute carries the javac-indexed parameter type.
    assertTrue(derived.evidence().stream().anyMatch(evidence ->
        "findByAccountNumber(java.lang.String)".equals(
            evidence.attributes().get("repositoryMethod"))),
        "the source signature stays on the evidence for overload-aware joins: "
            + derived.evidence());
  }

  @Test
  void redeclaredCrudMethodStaysPossible() throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        import org.springframework.data.jpa.repository.Query;
        public interface AccountRepository
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          @Query("select a from Account a")
          java.util.List<Account> findAll();
        }
        """));
    SemanticCallFacts.Fact findAll = delegationFact(facts, "demo.AccountRepository#findAll");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, findAll.certainty(),
        "a source redeclaration of a contract method is override evidence");
  }

  @Test
  void queryRedeclaredSingleParamMethodStaysPossible() throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        import org.springframework.data.jpa.repository.Query;
        public interface AccountRepository
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          @Query("select a from Account a where a.id = :id")
          Account findById(Long id);
        }
        """));
    SemanticCallFacts.Fact findById = delegationFact(facts, "demo.AccountRepository#findById");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, findById.certainty(),
        "an @Query redeclaration with the exact contract shape is override evidence");
  }

  /**
   * The folded-malformed sentinel decline:
   * {@code import foreign..Q\u0075ery;} folds to a spelling javac rejects
   * (a sentinel, name emptied) whose shadowing name is unrecoverable —
   * the bare {@code @Query}'s binding is unprovable and the
   * classification must equal the UNANNOTATED control.
   */
  @Test
  void foldedMalformedQuerySentinelDeclinesTheQueryClassification()
      throws IOException {
    SemanticCallFacts sentinel = analyze(List.of("""
        package demo;
        import foreign..Q\\u0075ery;
        import org.springframework.data.jpa.repository.*;
        public interface AccountRepository
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          @Query("select a from Account a")
          java.util.List<Account> findAll();
        }
        """));
    SemanticCallFacts plain = analyze(List.of("""
        package demo;
        import org.springframework.data.jpa.repository.*;
        public interface AccountRepository
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          java.util.List<Account> findAll();
        }
        """));
    SemanticCallFacts.Fact sentinelFindAll =
        delegationFact(sentinel, "demo.AccountRepository#findAll");
    SemanticCallFacts.Fact plainFindAll =
        delegationFact(plain, "demo.AccountRepository#findAll");
    assertEquals(plainFindAll.certainty(), sentinelFindAll.certainty(),
        "the folded malformed sentinel declines the bare @Query —"
            + " the method classifies exactly like the unannotated"
            + " control");
    assertEquals(plainFindAll.evidence(), sentinelFindAll.evidence(),
        "the evidence matches the unannotated control too");
  }

  /**
   * Arm parity (the exit-ensemble HIGH): an escape INSIDE a
   * well-formed import folds to legal Java the facts lane resolves,
   * so the admission's requesting-file arms ride the same
   * facts-gated blindness as the abstention reach — the bare
   * {@code @Query} admits exactly like the escape-free twin. A
   * divergent blanket view would decline the spelling while the
   * abstention reach stayed closed, minting a DEFINITE default over
   * an unprovable binding.
   */
  @Test
  void importPositionEscapeAdmitsTheWildcardQueryLikeTheEscapeFreeTwin()
      throws IOException {
    SemanticCallFacts escaped = analyze(List.of("""
        package demo;
        import a.B\\u0043;
        import org.springframework.data.jpa.repository.*;
        public interface AccountRepository
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          @Query("select a from Account a")
          java.util.List<Account> findAll();
        }
        """));
    SemanticCallFacts plain = analyze(List.of("""
        package demo;
        import a.BC;
        import org.springframework.data.jpa.repository.*;
        public interface AccountRepository
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          @Query("select a from Account a")
          java.util.List<Account> findAll();
        }
        """));
    SemanticCallFacts.Fact escapedFindAll =
        delegationFact(escaped, "demo.AccountRepository#findAll");
    SemanticCallFacts.Fact plainFindAll =
        delegationFact(plain, "demo.AccountRepository#findAll");
    assertEquals(plainFindAll.certainty(), escapedFindAll.certainty(),
        "the import-position escape admits like the escape-free twin — "
            + "the admission and its abstention share one blindness view");
    assertEquals(
        "org.springframework.data.jpa.repository.query.AbstractStringBasedJpaQuery#execute",
        escapedFindAll.callee(),
        "the escaped file's bare @Query classifies as the query backing");
  }

  /**
   * The terminated-span boundary at the abstention seam: the file's
   * ONLY escape sits in a trailing comment BEYOND a terminated
   * import's span, on its same physical line (the comment also
   * carries the semicolon the pre-fix forward extension reached
   * for). The territory arithmetic must classify the escape blind (a
   * terminated span never extends), opening the requesting-file
   * abstention over the plain CRUD redeclaration — never a DEFINITE
   * default on a file whose blindness was swallowed.
   */
  @Test
  void sameLineTerminatedImportEscapeAbstainsTheCrudRedeclaration()
      throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        import org.springframework.data.jpa.repository.*; /* \\u0079 ; */
        public interface AccountRepository
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          java.util.List<Account> findAll();
        }
        """));
    SemanticCallFacts.Fact findAll =
        delegationFact(facts, "demo.AccountRepository#findAll");
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, findAll.certainty(),
        "the same-line escape beyond the terminated import is blind — "
            + "the requesting-file abstention fires, never a definite "
            + "default on the swallowed-escape file");
    assertEquals(
        "spring-data-proxy:demo.AccountRepository#findAll",
        findAll.callee(),
        "the abstention's proxy identity");
    assertTrue(findAll.evidence().stream()
            .anyMatch(evidence -> "spring_data_query_admission_declined"
                .equals(evidence.attributes().get("diagnosticCode"))),
        "the decline's machine-readable marker rides the fact: "
            + findAll.evidence());
  }

  /**
   * The recovery boundary at the abstention seam: a MISSING-semicolon
   * import followed by a same-line class declaration leaves the
   * import boundary unestablishable — the territory stops at the
   * declaration keyword, the body escape is BLIND, and the
   * requesting-file abstention opens over the {@code @Query}
   * redeclaration — never a classified backing on a file whose
   * blindness the extended territory swallowed.
   */
  @Test
  void missingSemicolonDeclarationBoundaryAbstainsTheQueryRedeclaration()
      throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        import org.springframework.data.jpa.repository.Query;
        import a.B public interface AccountRepository extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> { int \\u0078 = 1; @Query("select a from Account a") java.util.List<Account> findAll(); }
        """));
    SemanticCallFacts.Fact findAll =
        delegationFact(facts, "demo.AccountRepository#findAll");
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, findAll.certainty(),
        "the body escape beyond the unestablishable import boundary is "
            + "blind — the requesting-file abstention fires, never a "
            + "classified backing on the swallowed-escape file");
    assertEquals(
        "spring-data-proxy:demo.AccountRepository#findAll",
        findAll.callee(),
        "the abstention's proxy identity");
    assertTrue(findAll.evidence().stream()
            .anyMatch(evidence -> "spring_data_query_admission_declined"
                .equals(evidence.attributes().get("diagnosticCode"))),
        "the decline's machine-readable marker rides the fact: "
            + findAll.evidence());
  }

  /**
   * The qualified-path arm parity: an import-position escape (the
   * folded {@code java.util.\u004cist}) no longer declines a qualified
   * {@code @Query} — the qualified-canonical consult rides the same
   * facts-gated blindness view as the abstention reach, so the slot
   * classifies exactly like the escape-free twin, never a definite
   * default over a rejected spelling.
   */
  @Test
  void importPositionEscapeAdmitsTheQualifiedQueryLikeTheEscapeFreeTwin()
      throws IOException {
    SemanticCallFacts escaped = analyze(List.of("""
        package demo;
        import java.util.\\u004cist;
        import org.springframework.data.jpa.repository.*;
        public interface AccountRepository
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          @org.springframework.data.jpa.repository.Query("select count(a) from Account a")
          long count();
        }
        """));
    SemanticCallFacts plain = analyze(List.of("""
        package demo;
        import java.util.List;
        import org.springframework.data.jpa.repository.*;
        public interface AccountRepository
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          @org.springframework.data.jpa.repository.Query("select count(a) from Account a")
          long count();
        }
        """));
    SemanticCallFacts.Fact escapedCount =
        delegationFact(escaped, "demo.AccountRepository#count");
    SemanticCallFacts.Fact plainCount =
        delegationFact(plain, "demo.AccountRepository#count");
    assertEquals(plainCount.certainty(), escapedCount.certainty(),
        "the import-position escape admits like the escape-free twin — "
            + "one blindness view across the admission and its abstention");
    assertEquals(
        "org.springframework.data.jpa.repository.query.AbstractStringBasedJpaQuery#execute",
        escapedCount.callee(),
        "the qualified @Query classifies as the query backing, never a "
            + "definite default");
  }

  @Test
  void unrelatedOverloadDoesNotDowngradeCrud() throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        public interface AccountRepository
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          int save(Account account, int count);
        }
        """));
    SemanticCallFacts.Fact save = delegationFact(facts, "demo.AccountRepository#save");
    assertEquals(SemanticCallFacts.Certainty.DEFINITE, save.certainty(),
        "an overload with a different shape is not override evidence");
  }

  @Test
  void unresolvedBaseClassReferenceUsesItsOwnDiagnostic() throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
        @EnableJpaRepositories(repositoryBaseClass = NotImportedAnywhere.class)
        public class AppConfig { }
        """, """
        package demo;
        public interface AccountRepository
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> { }
        """));
    SemanticCallFacts.Fact save = delegationFact(facts, "demo.AccountRepository#save");
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, save.certainty());
    assertTrue(facts.diagnostics().stream().anyMatch(item ->
        item.code().equals("spring_data_repository_base_class_unresolved")),
        facts.diagnostics().toString());
    assertTrue(facts.diagnostics().stream()
        .noneMatch(item -> item.code().equals("spring_data_backing_selection_out_of_scope")),
        facts.diagnostics().toString());
  }

  @Test
  void unresolvedFragmentExtensionIsVisibleAsDiagnostic() throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        public interface AccountRepository extends
            org.springframework.data.repository.CrudRepository<Account, Long>,
            NowhereFragment { }
        """));
    assertTrue(facts.diagnostics().stream().anyMatch(item ->
        item.code().equals("spring_data_repository_fragment_unresolved")
            && item.detail().contains("NowhereFragment")),
        facts.diagnostics().toString());
  }

  /**
   * ConfigurationLayer's inline on-demand regex is
   * facts-first: the whitespace spelling resolves only on the facts
   * lane (the inline degradation regex is compact-only); the compact
   * spelling resolves on both — each must resolve NowhereFragment
   * from the dependency classpath with NO unresolved diagnostic.
   */
  @Test
  void whitespaceSpelledOnDemandImportResolvesOnDependencyClasspath()
      throws IOException {
    Path dependency = temp.resolve("cl-dep/classes");
    write(dependency.resolve("dep/pkg/NowhereFragment.class"), "placeholder");
    Path sourceRoot = temp.resolve("cl-ws/src/main/java");
    write(sourceRoot.resolve("demo/Account.java"),
        "package demo; public class Account {}\n");
    for (String spelling : List.of("import dep . pkg . * ;", "import dep.pkg.*;")) {
      write(sourceRoot.resolve("demo/Repository.java"), """
          package demo;
          %s
          public interface Repository extends
              org.springframework.data.repository.CrudRepository<Account, Long>,
              NowhereFragment { }
          """.formatted(spelling));
      SemanticCallFacts facts = new JavaAnalysisAdapter().analyze(
          context(sourceRoot, temp.resolve("cl-ws/classes"), List.of(dependency)),
          AnalysisGraph.empty());
      assertTrue(facts.diagnostics().stream()
          .noneMatch(item ->
              item.code().equals("spring_data_repository_fragment_unresolved")),
          "the " + spelling + " spelling resolves NowhereFragment: "
              + facts.diagnostics());
      // The positive control: the fragment's CrudRepository super-
      // interface binds — the analysis RAN and resolved, so the
      // negative above is a resolution, not a vacuous absence.
      assertTrue(facts.frameworkFacts().stream()
              .anyMatch(item -> item.caller().contains("Repository")),
          "the Repository interface binds: "
              + facts.frameworkFacts().size() + " framework facts for "
              + spelling);
    }
  }

  @Test
  void duplicateBaseClassConfigurationsDedupeDiagnostics() throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
        @EnableJpaRepositories(repositoryBaseClass = com.example.MissingBase.class)
        public class FirstConfig { }
        @EnableJpaRepositories(repositoryBaseClass = com.example.MissingBase.class)
        class SecondConfig { }
        """, """
        package demo;
        public interface AccountRepository
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> { }
        """));
    assertEquals(1, facts.diagnostics().size(), facts.diagnostics().toString());
  }

  @Test
  void multipleDistinctBaseClassesAbstainAsAmbiguous() throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        public class FirstBase<T> { }
        """, """
        package demo;
        public class SecondBase<T> { }
        """, """
        package demo;
        import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
        @EnableJpaRepositories(repositoryBaseClass = FirstBase.class)
        public class FirstConfig { }
        """, """
        package demo;
        import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
        @EnableJpaRepositories(repositoryBaseClass = SecondBase.class)
        public class SecondConfig { }
        """, """
        package demo;
        public interface AccountRepository
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> { }
        """));
    SemanticCallFacts.Fact save = delegationFact(facts, "demo.AccountRepository#save");
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, save.certainty());
    assertTrue(facts.diagnostics().stream()
        .anyMatch(item -> item.code().equals("spring_data_backing_selection_ambiguous")),
        facts.diagnostics().toString());
  }

  @Test
  void inScopeRepositoryBaseClassBacksCrudAsPossible() throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        public class AuditedRepositoryImpl<T> { }
        """, """
        package demo;
        import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
        @EnableJpaRepositories(repositoryBaseClass = AuditedRepositoryImpl.class)
        public class AppConfig { }
        """, """
        package demo;
        public interface AccountRepository
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> { }
        """));
    SemanticCallFacts.Fact save = delegationFact(facts, "demo.AccountRepository#save");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, save.certainty());
    assertEquals("demo.AuditedRepositoryImpl#save", save.callee());
  }

  @Test
  void outOfScopeRepositoryBaseClassAbstainsWithDiagnostic() throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
        @EnableJpaRepositories(repositoryBaseClass = com.example.MissingBase.class)
        public class AppConfig { }
        """, """
        package demo;
        public interface AccountRepository
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> { }
        """));
    SemanticCallFacts.Fact save = delegationFact(facts, "demo.AccountRepository#save");
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, save.certainty());
    assertEquals("com.example.MissingBase#save", save.callee());
    assertTrue(save.evidence().stream().anyMatch(evidence ->
        "spring_data_backing_selection_out_of_scope"
            .equals(evidence.attributes().get("diagnosticCode"))),
        save.evidence().toString());
    assertEquals(1, facts.diagnostics().size(), facts.diagnostics().toString());
    assertEquals("spring_data_backing_selection_out_of_scope",
        facts.diagnostics().get(0).code());
    assertEquals("src/main/java/demo/Source0.java", facts.diagnostics().get(0).path());
  }

  @Tag("sootup")
  @Test
  void diagnosticsBlockServiceLoaderDefinitePromotion() throws IOException {
    Path source = Files.createDirectories(temp.resolve("src/main/java"));
    Path classes = Files.createDirectories(temp.resolve("classes"));
    Path dependencies = Files.createDirectories(temp.resolve("deps"));
    Path provider = source.resolve("demo/Handler.java");
    Path implementation = source.resolve("demo/HandlerImpl.java");
    Path app = source.resolve("demo/App.java");
    write(provider, "package demo; public interface Handler { void record(); }\n");
    write(implementation,
        "package demo; public class HandlerImpl implements Handler { public void record() {} }\n");
    write(app, "package demo;\nimport java.util.ServiceLoader;\nclass App {\n"
        + "void call() { ServiceLoader.load(Handler.class).findFirst().ifPresent(h -> h.record()); }\n}\n");
    assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, null, null, "--release", "17",
        "-g", "-d", classes.toString(), provider.toString(), implementation.toString(),
        app.toString()));
    Path unique = dependencies.resolve("unique.jar");
    jar(unique, "demo.HandlerImpl");

    SemanticCallFacts clean = new JavaAnalysisAdapter().analyze(
        context(source, classes, List.of(unique)));
    assertTrue(clean.providerFacts().stream()
        .filter(item -> item.relationshipType().equals("service_loader"))
        .allMatch(item -> item.certainty() == SemanticCallFacts.Certainty.DEFINITE),
        clean.providerFacts().toString());

    write(source.resolve("demo/AppConfig.java"), """
        package demo;
        import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
        @EnableJpaRepositories(repositoryBaseClass = com.example.MissingBase.class)
        public class AppConfig { }
        """);
    SemanticCallFacts blocked = new JavaAnalysisAdapter().analyze(
        context(source, classes, List.of(unique)));
    assertTrue(blocked.providerFacts().stream()
        .filter(item -> item.relationshipType().equals("service_loader"))
        .allMatch(item -> item.certainty() == SemanticCallFacts.Certainty.POSSIBLE),
        blocked.providerFacts().toString());
    assertFalse(blocked.diagnostics().isEmpty(), blocked.diagnostics().toString());
  }

  @Test
  void fullyQualifiedQueryAnnotationIsOverrideEvidence() throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        public interface AccountRepository
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          @org.springframework.data.jpa.repository.Query("select a from Account a")
          java.util.List<Account> findAll();
        }
        """));
    SemanticCallFacts.Fact findAll = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("delegated_implementation"))
        .filter(item -> item.caller().equals("demo.AccountRepository#findAll"))
        .findFirst()
        .orElseThrow(() -> new AssertionError(facts.frameworkFacts().toString()));
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, findAll.certainty());
    assertEquals(
        "org.springframework.data.jpa.repository.query.AbstractStringBasedJpaQuery#execute",
        findAll.callee());
    assertTrue(facts.frameworkFacts().stream()
            .noneMatch(item -> item.relationshipType().equals("delegated_implementation")
                && item.callee().endsWith("SimpleJpaRepository#findAll")),
        "the query-overridden contract slot must not also claim the default backing");
  }

  @Test
  void lookalikeQueryAnnotationIsNotOverrideEvidence() throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        public interface AccountRepository
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          @NamedQuery(name = "findAll", query = "select a from Account a")
          java.util.List<Account> findAll();
        }
        """));
    SemanticCallFacts.Fact findAll = delegationFact(facts, "demo.AccountRepository#findAll");
    assertEquals(SemanticCallFacts.Certainty.DEFINITE, findAll.certainty(),
        "a lookalike annotation does not reroute the contract default");
  }

  @Test
  void wildcardImportedDependencyFragmentDoesNotRaiseUnresolved() throws IOException {
    Path sourceRoot = temp.resolve("wildcard-fragment/src/main/java");
    write(sourceRoot.resolve("demo/Account.java"), "package demo; public class Account {}\n");
    write(sourceRoot.resolve("demo/AccountRepository.java"), """
        package demo;
        import org.springframework.data.querydsl.*;
        public interface AccountRepository extends
            org.springframework.data.repository.CrudRepository<Account, Long>,
            QueryDslPredicateExecutor<Account> { }
        """);
    Path dependency = temp.resolve("wildcard-fragment/deps/querydsl.jar");
    writeArchive(dependency,
        "org/springframework/data/querydsl/QueryDslPredicateExecutor.class",
        "presence is what the scope probe reads");
    AnalysisContext context = AnalysisContext.builder()
        .id("spring-boot-production")
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("fsi-spring-boot")
        .javaRelease(17)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspath(List.of(dependency))
        .dependencyClasspathRequired(false)
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "spring-bean-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"))
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "spring-data-repository-contract", "source_interface_metadata",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"))
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
    SemanticCallFacts facts = new JavaAnalysisAdapter().analyze(context, AnalysisGraph.empty());
    assertTrue(facts.diagnostics().stream()
            .noneMatch(item -> item.code().equals("spring_data_repository_fragment_unresolved")),
        facts.diagnostics().toString());
  }

  @Test
  void unconfirmedFragmentImplIsVisibleAsDiagnostic() throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        public interface CustomFragment {
          void refresh(demo.Account account);
        }
        """, """
        package demo;
        public class CustomFragmentImpl { }
        """, """
        package demo;
        public interface AccountRepository extends
            org.springframework.data.repository.CrudRepository<Account, Long>,
            CustomFragment { }
        """));
    assertTrue(facts.diagnostics().stream().anyMatch(item ->
        item.code().equals("spring_data_repository_fragment_impl_unconfirmed")),
        facts.diagnostics().toString());
  }

  @Test
  void queryOverloadWithDifferentShapeKeepsTheSlotFact() throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        import org.springframework.data.jpa.repository.Query;
        public interface AccountRepository
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          @Query("select a from Account a")
          java.util.List<Account> findAll(demo.Account probe);
        }
        """));
    List<SemanticCallFacts.Fact> delegations = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("delegated_implementation"))
        .filter(item -> item.caller().equals("demo.AccountRepository#findAll"))
        .toList();
    assertEquals(2, delegations.size(), facts.frameworkFacts().toString());
    assertTrue(delegations.stream().anyMatch(item ->
        item.callee().equals(
            "org.springframework.data.jpa.repository.support.SimpleJpaRepository#findAll")
            && item.certainty() == SemanticCallFacts.Certainty.DEFINITE),
        "the contract slot keeps its default backing for a different-shape overload");
    assertTrue(delegations.stream().anyMatch(item ->
        item.callee().equals(
            "org.springframework.data.jpa.repository.query.AbstractStringBasedJpaQuery#execute")),
        "the overload gets its own query fact");
  }

  @Test
  void nonCanonicalQueryAnnotationIsNotOverrideEvidence() throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        public interface AccountRepository
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          @Query("select a from Account a")
          java.util.List<Account> findAll();
        }
        """));
    SemanticCallFacts.Fact findAll = delegationFact(facts, "demo.AccountRepository#findAll");
    assertEquals(SemanticCallFacts.Certainty.DEFINITE, findAll.certainty(),
        "a non-imported simple Query spelling is not the Spring Data annotation");
  }

  @Test
  void wildcardImportedQueryAnnotationIsOverrideEvidence() throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        import org.springframework.data.jpa.repository.*;
        public interface AccountRepository
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          @Query("select a from Account a")
          java.util.List<Account> findAll();
        }
        """));
    List<SemanticCallFacts.Fact> delegations = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("delegated_implementation"))
        .filter(item -> item.caller().equals("demo.AccountRepository#findAll"))
        .toList();
    assertEquals(1, delegations.size(), facts.frameworkFacts().toString());
    assertEquals(
        "org.springframework.data.jpa.repository.query.AbstractStringBasedJpaQuery#execute",
        delegations.get(0).callee());
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, delegations.get(0).certainty());
  }

  /**
   * The masked-contains on-demand probe is
   * facts-first — the WHITESPACE-spelled
   * {@code import org...repository.* ;} is legal Java the substring
   * probe cannot see, so the canonical Query evidence stays minted.
   */
  @Test
  void whitespaceSpelledQueryWildcardImportKeepsOverrideEvidence()
      throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        import org.springframework.data.jpa.repository.* ;
        public interface AccountRepository
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          @Query("select a from Account a")
          java.util.List<Account> findAll();
        }
        """));
    List<SemanticCallFacts.Fact> delegations = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("delegated_implementation"))
        .filter(item -> item.caller().equals("demo.AccountRepository#findAll"))
        .toList();
    assertEquals(1, delegations.size(), facts.frameworkFacts().toString());
    assertEquals(
        "org.springframework.data.jpa.repository.query.AbstractStringBasedJpaQuery#execute",
        delegations.get(0).callee());
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, delegations.get(0).certainty());
  }

  @Test
  void samePackageQueryAnnotationShadowsTheWildcardImport() throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        public @interface Query {
          String value();
        }
        """, """
        package demo;
        import org.springframework.data.jpa.repository.*;
        public interface AccountRepository
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          @Query("select a from Account a")
          java.util.List<Account> findAll();
        }
        """));
    SemanticCallFacts.Fact findAll = delegationFact(facts, "demo.AccountRepository#findAll");
    assertEquals(
        "org.springframework.data.jpa.repository.support.SimpleJpaRepository#findAll",
        findAll.callee());
    assertEquals(SemanticCallFacts.Certainty.DEFINITE, findAll.certainty(),
        "a same-package Query type shadows the on-demand import (JLS 6.4.1)");
  }

  @Test
  void singleTypeImportShadowsTheWildcardImport() throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        import com.example.Query;
        import org.springframework.data.jpa.repository.*;
        public interface AccountRepository
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          @Query("select a from Account a")
          java.util.List<Account> findAll();
        }
        """));
    SemanticCallFacts.Fact findAll = delegationFact(facts, "demo.AccountRepository#findAll");
    assertEquals(
        "org.springframework.data.jpa.repository.support.SimpleJpaRepository#findAll",
        findAll.callee());
    assertEquals(SemanticCallFacts.Certainty.DEFINITE, findAll.certainty(),
        "a single-type import of another Query shadows the on-demand import (JLS 6.4.1)");
  }

  @Test
  void sameCompilationUnitQueryTypeShadowsTheWildcardImport() throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        import org.springframework.data.jpa.repository.*;
        public interface AccountRepository
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          @interface Query { String value(); }
          @Query("select a from Account a")
          java.util.List<Account> findAll();
        }
        """));
    SemanticCallFacts.Fact findAll = delegationFact(facts, "demo.AccountRepository#findAll");
    assertEquals(SemanticCallFacts.Certainty.DEFINITE, findAll.certainty(),
        "a same-compilation-unit Query type shadows the on-demand import (JLS 6.4.1)");
  }

  /**
   * The post-consult resolution of the former abstention cell: the
   * benign-escape SIBLING compiles CLEAN (its escape decodes, no
   * Query declaration), so the consult closes its reach term and the
   * wildcard admission resumes — the query delegation fact mints,
   * never the proxy-identity abstention. The degradation lanes
   * (mirror-unavailable, COMPILED_ERRORS siblings) keep the
   * abstention; the flag-off lane's pins are the follow-up
   * slice's planned cells (not yet on this tree).
   */
  @Test
  void benignEscapeSiblingAdmitsTheQueryDelegation()
      throws IOException {
    Assumptions.assumeTrue(JavacSourceSymbolIndex.enabled());
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        class Sibling { int \\u0061ux = 1; }
        """, """
        package demo;
        import org.springframework.data.jpa.repository.*;
        public interface AccountRepository
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          @Query("select a from Account a")
          java.util.List<Account> findAll();
        }
        """));
    SemanticCallFacts.Fact findAll = delegationFact(facts, "demo.AccountRepository#findAll");
    assertEquals(
        "org.springframework.data.jpa.repository.query.AbstractStringBasedJpaQuery#execute",
        findAll.callee(),
        "post-#409: the benign-escape sibling no longer declines the "
            + "admission — the query delegation fact mints");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, findAll.certainty(),
        "the wildcard-admitted query delegation's certainty");
    assertEquals("", findAll.evidence().stream()
            .filter(item -> item.attributes().containsKey("diagnosticCode"))
            .map(item -> item.attributes().get("diagnosticCode"))
            .findFirst().orElse(""),
        "the escape abstention's machine-readable marker is absent — the "
            + "decline channel never fired on the lifted sibling");
  }

  /**
   * a bare local Query namesake
   * must not veto an independently retained QUALIFIED canonical
   * occurrence on the same method — the method legally carries both
   * {@code @Query("local")} (bound to the member annotation, probed
   * javac-legal) and
   * {@code @org.springframework.data.jpa.repository.Query("canonical")}
   * (the Spring annotation). The decoded namesake veto applies to the
   * BARE occurrence only; the qualified occurrence keeps the query
   * override.
   */
  @Test
  void qualifiedCanonicalQueryBesideABareNamesakeStaysAdmitted()
      throws IOException {
    Assumptions.assumeTrue(JavacSourceSymbolIndex.enabled());
    CleanAnalysis clean = analyzeClean("local-query-both-spellings",
        "demo/LocalQueryRepo.java", """
        package demo;
        import org.springframework.data.jpa.repository.*;
        public interface LocalQueryRepo
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          int \\u0061ux = 1;
          @interface Query { String value(); }
          @Query("local")
          @org.springframework.data.jpa.repository.Query("canonical")
          java.util.List<Account> findAll();
        }
        """);
    SemanticCallFacts.Fact findAll =
        delegationFact(clean.facts(), "demo.LocalQueryRepo#findAll");
    assertEquals(
        "org.springframework.data.jpa.repository.query.AbstractStringBasedJpaQuery#execute",
        findAll.callee(),
        "the qualified canonical occurrence survives the bare-namesake "
            + "veto — the query override stands (never the plain-CRUD "
            + "backing the whole-window veto minted)");
  }

  /**
   * javac stops forwarding errors
   * to the diagnostic collector at its default reporting limit — a
   * unit whose own error falls past the limit reads
   * errorCodesFor-empty and the consult treats it as compiled clean.
   * The raised {@code -Xmaxerrs} records every error, so the
   * post-limit unit keeps its decline. The error MASS file must
   * precede the target in the discovery walk (the todo queue follows
   * it; the mass exceeds the default 100-error limit on its own), and
   * the premise assertion self-guards the ordering — under an adverse
   * order the cell still pins the fixed behavior.
   */
  @Test
  void errorsPastTheReportingLimitKeepTheEscapeDecline() throws IOException {
    Assumptions.assumeTrue(JavacSourceSymbolIndex.enabled());
    StringBuilder mass = new StringBuilder("""
        package demo;
        public class AaaaErrors {
        """);
    for (int index = 0; index < 150; index++) {
      mass.append("  int f").append(index)
          .append(" = undefinedThing").append(index).append(";\n");
    }
    mass.append("}\n");
    CleanAnalysis clean = analyzeClean("maxerrs-truncation",
        "demo/AaaaErrors.java", mass.toString(), "demo/ZTargetRepo.java", """
        package demo;
        import org.springframework.data.jpa.repository.*;
        public interface ZTargetRepo
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          int \\u0061ux = 1;
          @Query("select a from Account a")
          java.util.List<Account> findAll();
          default Object broken() { return undefinedTarget; }
        }
        """);
    JavacSourceSymbolIndex mirror =
        JavacSourceSymbolIndex.of(clean.context()).orElseThrow();
    java.nio.file.Path target = clean.sourceRoot()
        .resolve("demo/ZTargetRepo.java").toAbsolutePath().normalize();
    assertFalse(mirror.errorCodesFor(target).isEmpty(),
        "premise: the target unit's own error is RECORDED — the "
            + "raised reporting limit collects every error, never the "
            + "default truncation that read this unit as clean");
    SemanticCallFacts.Fact findAll =
        delegationFact(clean.facts(), "demo.ZTargetRepo#findAll");
    assertFalse(findAll.evidence().stream()
            .filter(item -> item.attributes().containsKey("diagnosticCode"))
            .map(item -> item.attributes().get("diagnosticCode"))
            .findFirst().orElse("").isEmpty(),
        "the compile-dirty unit keeps its escape decline — the "
            + "abstention marker rides the fact, never the clean-lane "
            + "query-override mint");
  }

  /**
   * javac skips flow
   * analysis for every unit once any unit has an attribution error —
   * a unit whose ONLY error is a flow error (definite assignment)
   * records NOTHING and reads as compiled clean, so the consult lifts
   * its decline. {@code -XDshould-stop.ifError=FLOW} forces flow for
   * every unit, so the flow-error unit's own error is recorded and
   * the decline stands (order-independent: flow never runs at all at
   * HEAD, wherever the attribution error sits).
   */
  @Test
  void flowErrorsBesideAttributionErrorsKeepTheEscapeDecline()
      throws IOException {
    Assumptions.assumeTrue(JavacSourceSymbolIndex.enabled());
    CleanAnalysis clean = analyzeClean("flow-skip",
        "demo/AaaaBroken.java", """
        package demo;
        public class AaaaBroken { int x = undefinedThing; }
        """, "demo/ZFlowRepo.java", """
        package demo;
        import org.springframework.data.jpa.repository.*;
        public interface ZFlowRepo
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          int \\u0061ux = 1;
          @Query("select a from Account a")
          java.util.List<Account> findAll();
          default int flowBroken() { int i; return i; }
        }
        """);
    JavacSourceSymbolIndex mirror =
        JavacSourceSymbolIndex.of(clean.context()).orElseThrow();
    java.nio.file.Path target = clean.sourceRoot()
        .resolve("demo/ZFlowRepo.java").toAbsolutePath().normalize();
    assertFalse(mirror.errorCodesFor(target).isEmpty(),
        "premise: the flow-error unit's error is RECORDED — flow runs "
            + "for every unit, never skipped by the attribution error "
            + "beside it");
    SemanticCallFacts.Fact findAll =
        delegationFact(clean.facts(), "demo.ZFlowRepo#findAll");
    assertFalse(findAll.evidence().stream()
            .filter(item -> item.attributes().containsKey("diagnosticCode"))
            .map(item -> item.attributes().get("diagnosticCode"))
            .findFirst().orElse("").isEmpty(),
        "the flow-error unit keeps its escape decline — the "
            + "abstention marker rides the fact");
  }

  /**
   * The escaped-canonical-beside-foreign-bare pin: a bare
   * {@code @Query} bound through a FOREIGN single-type import must not
   * block the mirror's view of the escape-spelled CANONICAL
   * {@code @org.springframework...Quer\u0079} on the same method — the
   * decoded occurrence arm runs when an explicit import binds the bare
   * spelling, and the mirror's parsed annotations admit the escaped
   * canonical.
   */
  @Test
  void escapedCanonicalBesideForeignBareQueryAdmits() throws IOException {
    Assumptions.assumeTrue(JavacSourceSymbolIndex.enabled());
    CleanAnalysis clean = analyzeClean("escaped-canonical-bare",
        "demo/Query.java", """
            package demo;
            public @interface Query { String value(); }
            """,
        "demo/ForeignBareRepo.java", """
            package demo;
            import demo.Query;
            import org.springframework.data.jpa.repository.*;
            public interface ForeignBareRepo
                extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
              int \\u0061ux = 1;
              // ORDER IS LOAD-BEARING: the escaped canonical line must
              // sit ABOVE the bare — the escaped line adjacent to the
              // method trips the raw extraction barrier (the block
              // capture breaks at the backslash), and the bare adjacent
              // keeps it in the block (probed both orders).
              @org.springframework.data.jpa.repository.Quer\\u0079("canonical")
              @Query("bare")
              java.util.List<Account> findAll();
            }
            """);
    SemanticCallFacts.Fact findAll =
        delegationFact(clean.facts(), "demo.ForeignBareRepo#findAll");
    assertEquals(
        "org.springframework.data.jpa.repository.query.AbstractStringBasedJpaQuery#execute",
        findAll.callee(),
        "the escaped canonical annotation is mirror-visible beside the "
            + "foreign-imported bare spelling — the decoded occurrence "
            + "arm admits it");
  }

  /**
   * The explicit-import-vs-same-package pin: a canonical single-type
   * import binds the bare {@code @Query} (JLS 6.4.1 — the import
   * outranks a same-package type in another compilation unit), so the
   * decoded veto's same-package family terms must not fire: the admit
   * stands even when the package holds a top-level {@code Query} type
   * and an escape-bearing file.
   */
  @Test
  void explicitQueryImportOutranksTheSamePackageNamesake() throws IOException {
    Assumptions.assumeTrue(JavacSourceSymbolIndex.enabled());
    CleanAnalysis clean = analyzeClean("explicit-import-same-package",
        "demo/Query.java", """
            package demo;
            public @interface Query { String value(); }
            """,
        "demo/EscapeBearer.java", """
            package demo;
            class EscapeBearer { int \\u0061ux = 1; }
            """,
        "demo/ExplicitImportRepo.java", """
            package demo;
            import org.springframework.data.jpa.repository.Query;
            import org.springframework.data.jpa.repository.*;
            public interface ExplicitImportRepo
                extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
              int \\u0061ux = 1;
              @Query("select a from Account a")
              java.util.List<Account> findAll();
            }
            """);
    SemanticCallFacts.Fact findAll =
        delegationFact(clean.facts(), "demo.ExplicitImportRepo#findAll");
    assertEquals(
        "org.springframework.data.jpa.repository.query.AbstractStringBasedJpaQuery#execute",
        findAll.callee(),
        "the single-type import owns the binding (JLS 6.4.1) — the "
            + "same-package namesake never shadows it, decoded veto "
            + "included");
  }

  /**
   * The qualified-only pin: a mirror-CLEAN escape-bearing repository
   * method whose ONLY {@code @Query} is the QUALIFIED canonical
   * spelling. The ghost guard's occurrence count must include
   * qualified canonical spellings — a bare-only count reads ZERO,
   * treats the live parsed annotation as unbacked, and declines the
   * admission on the escape lane (the over-decline). The qualified
   * occurrence is parse-backed; the delegation mints.
   */
  @Test
  void qualifiedOnlyQueryAdmitsOnTheEscapeBearingFile()
      throws IOException {
    Assumptions.assumeTrue(JavacSourceSymbolIndex.enabled());
    CleanAnalysis clean = analyzeClean("qualified-only-query",
        "demo/QualifiedOnlyRepo.java", """
            package demo;
            import org.springframework.data.jpa.repository.*;
            public interface QualifiedOnlyRepo
                extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
              int \\u0061ux = 1;
              @org.springframework.data.jpa.repository.Query("select a from Account a")
              java.util.List<Account> findAll();
            }
            """);
    SemanticCallFacts.Fact findAll =
        delegationFact(clean.facts(), "demo.QualifiedOnlyRepo#findAll");
    assertEquals(
        "org.springframework.data.jpa.repository.query.AbstractStringBasedJpaQuery#execute",
        findAll.callee(),
        "the qualified-only occurrence is parse-backed — the ghost "
            + "guard's count includes qualified canonical spellings and "
            + "the admission stands on the escape-bearing file");
    assertEquals("", findAll.evidence().stream()
            .filter(item -> item.attributes().containsKey("diagnosticCode"))
            .map(item -> item.attributes().get("diagnosticCode"))
            .findFirst().orElse(""),
        "no abstention marker — the over-decline never fires");
  }

  /**
   * The arm-parity abstention pin (the FALSE-DEFINITE class): a
   * mirror-CLEAN file whose UNRELATED secondary type carries an
   * escaped header fires the file-scoped parent-spelling term — the
   * veto declines the parse-backed, canonically-imported bare
   * {@code @Query} on a guaranteed slot. The reach is CLOSED (lift +
   * correspondence hold), so today the declined spelling falls to the
   * plain-CRUD default with DEFINITE certainty while javac binds the
   * canonical @Query. The UNPROVABLE decline class must keep the
   * ABSTENTION — never a DEFINITE default over an unproven binding.
   */
  @Test
  void unprovablyDeclinedQueryKeepsTheAbstention() throws IOException {
    Assumptions.assumeTrue(JavacSourceSymbolIndex.enabled());
    CleanAnalysis clean = analyzeClean("unprovable-decline-abstention",
        "demo/HeaderEscapeRepo.java", """
            package demo;
            import org.springframework.data.jpa.repository.Query;
            import org.springframework.data.jpa.repository.*;
            public interface HeaderEscapeRepo
                extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
              @Query("select a from Account a")
              java.util.List<Account> findAll();
            }
            class Helper ext\\u0065nds Object { }
            """);
    JavacSourceSymbolIndex mirror =
        JavacSourceSymbolIndex.of(clean.context()).orElseThrow();
    assertTrue(mirror.compiledUnit(
            clean.sourceRoot().resolve("demo/HeaderEscapeRepo.java"))
            && mirror.errorCodesFor(
                clean.sourceRoot().resolve("demo/HeaderEscapeRepo.java")
                    .toAbsolutePath().normalize()).isEmpty(),
        "compile-health premise: the escaped Helper header DECODES — "
            + "the unit is CLEAN and the lift holds");
    SemanticCallFacts.Fact findAll =
        delegationFact(clean.facts(), "demo.HeaderEscapeRepo#findAll");
    assertEquals(
        "spring-data-proxy:demo.HeaderEscapeRepo#findAll",
        findAll.callee(),
        "the unprovably-declined bare spelling keeps the ABSTENTION — "
            + "the proxy identity, never the SimpleJpaRepository "
            + "DEFINITE default; fact: " + findAll);
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, findAll.certainty(),
        "the abstention's certainty");
    assertEquals("spring_data_query_admission_declined",
        findAll.evidence().stream()
            .filter(item -> item.attributes().containsKey("diagnosticCode"))
            .map(item -> item.attributes().get("diagnosticCode"))
            .findFirst().orElse(""),
        "the decline's machine-readable marker rides the fact");
  }

  /**
   * The MIXED-shape arm-parity pin: a method carrying a REAL bare
   * {@code @Query} beside a GHOST qualified occurrence in its
   * type-parameter list. The ghost guard's widened count reads 2 raw
   * vs 1 parsed and declines the whole method — but javac binds the
   * REAL annotation, so a plain-CRUD DEFINITE default would
   * fabricate. The ghost-gated decline with a parse-backed
   * occurrence present keeps the ABSTENTION (recorded at the ghost
   * gate), never the DEFINITE default.
   */
  @Test
  void ghostBesideRealQueryKeepsTheAbstention() throws IOException {
    Assumptions.assumeTrue(JavacSourceSymbolIndex.enabled());
    CleanAnalysis clean = analyzeClean("ghost-beside-real-query",
        "demo/MixedRepo.java", """
            package demo;
            import org.springframework.data.jpa.repository.*;
            public interface MixedRepo
                extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
              int \\u0061ux = 1;
              @Query("select a from Account a")
              <T extends \\u002f\\u002a @org.springframework.data.jpa.repository.Query("ghost") \\u002a\\u002f Object> java.util.List<Account> findAll();
            }
            """);
    JavacSourceSymbolIndex mirror =
        JavacSourceSymbolIndex.of(clean.context()).orElseThrow();
    assertTrue(mirror.compiledUnit(
            clean.sourceRoot().resolve("demo/MixedRepo.java"))
            && mirror.errorCodesFor(
                clean.sourceRoot().resolve("demo/MixedRepo.java")
                    .toAbsolutePath().normalize()).isEmpty(),
        "compile-health premise: the ghost is javac COMMENT text and "
            + "the real @Query is live — the abstention the cell pins "
            + "is the mixed-shape recording's, not the degradation "
            + "lane's");
    SemanticCallFacts.Fact findAll =
        delegationFact(clean.facts(), "demo.MixedRepo#findAll");
    assertEquals(
        "spring-data-proxy:demo.MixedRepo#findAll",
        findAll.callee(),
        "the ghost-gated decline coexists with a parse-backed "
            + "occurrence — the real annotation binds in javac, so the "
            + "ABSTENTION stands, never the plain-CRUD DEFINITE; fact: "
            + findAll);
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, findAll.certainty(),
        "the abstention's certainty");
    assertEquals("spring_data_query_admission_declined",
        findAll.evidence().stream()
            .filter(item -> item.attributes().containsKey("diagnosticCode"))
            .map(item -> item.attributes().get("diagnosticCode"))
            .findFirst().orElse(""),
        "the mixed-shape decline's marker rides the fact");
  }

  /**
   * Round 21, C-QueryGhost (r5092670712): a LIVE foreign
   * `@other.Query` never backs a comment ghost's qualified CANONICAL
   * `@org.springframework.data.jpa.repository.Query`. javac sees only
   * the foreign annotation (the type-parameter ghost is escape-formed
   * comment text); at HEAD the member-less walker form retains the
   * ghost qualified occurrence and the simple-name backing lets the
   * foreign parsed annotation satisfy its count — the method was
   * ADMITTED as a Spring Data query (the false DEFINITE delegation).
   * Post-fix the member-anchored walker guard blanks the ghost, the
   * widened count correspondence reads 2 raw (ghost canonical + live
   * foreign) vs 1 parsed, and the mixed-rule record keeps the
   * ABSTENTION — never a plain-CRUD DEFINITE over a raw ghost beside
   * a live parsed annotation. The over-decline control is
   * {@code qualifiedOnlyQueryAdmitsOnTheEscapeBearingFile} (a real
   * qualified canonical with no ghost still admits).
   */
  @Test
  void foreignQueryAnnotationNeverBacksAGhostCanonicalSpelling()
      throws IOException {
    Assumptions.assumeTrue(JavacSourceSymbolIndex.enabled());
    CleanAnalysis clean = analyzeClean("foreign-query-ghost",
        "other/Query.java", """
            package other;
            public @interface Query { String value(); }
            """,
        "demo/ForeignGhostRepo.java", """
            package demo;
            import org.springframework.data.jpa.repository.*;
            public interface ForeignGhostRepo
                extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
              int \\u0061ux = 1;
              @other.Query("live")
              <T extends \\u002f\\u002a @org.springframework.data.jpa.repository.Query("ghost") \\u002a\\u002f Object> java.util.List<Account> findAll();
            }
            """);
    JavacSourceSymbolIndex mirror =
        JavacSourceSymbolIndex.of(clean.context()).orElseThrow();
    java.nio.file.Path target = clean.sourceRoot()
        .resolve("demo/ForeignGhostRepo.java").toAbsolutePath().normalize();
    assertTrue(mirror.compiledUnit(target)
            && mirror.errorCodesFor(target).isEmpty(),
        "compile-health premise: the ghost is javac comment text and "
            + "the live annotation binds other.Query — the unit is "
            + "CLEAN, the abstention the cell pins is the count "
            + "correspondence's, not the degradation lane's");
    SourceMetadataScanner premiseScanner = new SourceMetadataScanner(
        clean.context());
    SourceMetadataScannerState.SourceFile ghostRepo = premiseScanner
        .sourceFile("demo.ForeignGhostRepo").orElseThrow();
    assertTrue(MintArbitrationImportGuards.unicodeEscapePresent(
            premiseScanner, ghostRepo),
        "escape-armed premise: the fixture's benign escape fires the "
            + "guard family's detector");
    SemanticCallFacts.Fact findAll =
        delegationFact(clean.facts(), "demo.ForeignGhostRepo#findAll");
    assertEquals(
        "spring-data-proxy:demo.ForeignGhostRepo#findAll",
        findAll.callee(),
        "the ghost qualified canonical occurrence is never backed by "
            + "the live foreign annotation — the ABSTENTION stands, "
            + "never the false Spring-query admission and never a "
            + "plain-CRUD DEFINITE over the ghost; fact: " + findAll);
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, findAll.certainty(),
        "the abstention's certainty");
    assertEquals("spring_data_query_admission_declined",
        findAll.evidence().stream()
            .filter(item -> item.attributes().containsKey("diagnosticCode"))
            .map(item -> item.attributes().get("diagnosticCode"))
            .findFirst().orElse(""),
        "the mixed-shape decline's marker rides the fact");
  }

  /**
   * Round 22, F-B (r5093519871): a live ESCAPE-SPELLED foreign
   * annotation (`@other.Quer\\u0079` — the raw-invisible spelling)
   * never backs a bare `@Query` ghost. javac sees only the foreign
   * annotation (the type-parameter ghost is comment text); the bare
   * ghost's counterpart is scoped by the binding family — no proven
   * namesake owns the bare binding, so the counterpart is the
   * accepted canonical set, and the foreign `other.Query` entry is
   * not in it: the count reads 0 < 1, the ghost is unbacked, and the
   * mixed-rule record keeps the ABSTENTION. RED at 2e891fc1: the
   * simple-name-only count lets the foreign entry satisfy the ghost
   * and the method is admitted as a Spring Data query.
   */
  @Test
  void escapedForeignQueryNeverBacksABareGhost() throws IOException {
    Assumptions.assumeTrue(JavacSourceSymbolIndex.enabled());
    CleanAnalysis clean = analyzeClean("foreign-escaped-bare-ghost",
        "other/Query.java", """
            package other;
            public @interface Query { String value(); }
            """,
        "demo/ForeignEscapedRepo.java", """
            package demo;
            import org.springframework.data.jpa.repository.*;
            public interface ForeignEscapedRepo
                extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
              int \\u0061ux = 1;
              @other.Quer\\u0079("live")
              @Deprecated
              <T extends \\u002f\\u002a @Query("ghost") \\u002a\\u002f Object> java.util.List<Account> findAll();
            }
            """);
    JavacSourceSymbolIndex mirror =
        JavacSourceSymbolIndex.of(clean.context()).orElseThrow();
    java.nio.file.Path target = clean.sourceRoot()
        .resolve("demo/ForeignEscapedRepo.java").toAbsolutePath()
        .normalize();
    assertTrue(mirror.compiledUnit(target)
            && mirror.errorCodesFor(target).isEmpty(),
        "compile-health premise: the escaped foreign spelling DECODES "
            + "and the ghost is javac comment text — the unit is CLEAN");
    SourceMetadataScanner premiseScanner = new SourceMetadataScanner(
        clean.context());
    SourceMetadataScannerState.SourceFile repo = premiseScanner
        .sourceFile("demo.ForeignEscapedRepo").orElseThrow();
    assertTrue(MintArbitrationImportGuards.unicodeEscapePresent(
            premiseScanner, repo),
        "escape-armed premise: the fixture's escapes fire the guard "
            + "family's detector");
    SemanticCallFacts.Fact findAll =
        delegationFact(clean.facts(), "demo.ForeignEscapedRepo#findAll");
    assertEquals(
        "spring-data-proxy:demo.ForeignEscapedRepo#findAll",
        findAll.callee(),
        "the foreign escape-spelled annotation never backs the bare "
            + "ghost — the ABSTENTION stands, never the false "
            + "Spring-query admission; fact: " + findAll);
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, findAll.certainty(),
        "the abstention's certainty");
    assertEquals("spring_data_query_admission_declined",
        findAll.evidence().stream()
            .filter(item -> item.attributes().containsKey("diagnosticCode"))
            .map(item -> item.attributes().get("diagnosticCode"))
            .findFirst().orElse(""),
        "the mixed-shape decline's marker rides the fact");
  }

  /**
   * Round 21, the fresh-eyes edge pin (the zero-count tighten at the
   * decoded arm's call site): a method whose ONLY annotation is
   * RAW-INVISIBLE (the escape-spelled local {@code \u0051uery} both
   * declared and used with escapes — javac decodes and binds the
   * LOCAL member annotation, the raw scan sees no {@code @} at all)
   * has NO ghost to guard — the zero raw count no-ops the ghost
   * guard and the mirror-provable local binding flows to the plain
   * path: plain-CRUD DEFINITE, no abstention marker (base-identical
   * behavior; the count-0 artifact would have read "unbacked" and
   * recorded a spurious abstention).
   */
  @Test
  void escapeSpelledLocalQueryWithNoRawSpellingKeepsPlainCrud()
      throws IOException {
    Assumptions.assumeTrue(JavacSourceSymbolIndex.enabled());
    CleanAnalysis clean = analyzeClean("escaped-local-query-only",
        "demo/LocalEscapedQueryRepo.java", """
            package demo;
            import org.springframework.data.jpa.repository.*;
            public interface LocalEscapedQueryRepo
                extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
              int \\u0061ux = 1;
              @interface \\u0051uery { String value(); }
              \\u0040Query("local")
              java.util.List<Account> findAll();
            }
            """);
    JavacSourceSymbolIndex mirror =
        JavacSourceSymbolIndex.of(clean.context()).orElseThrow();
    java.nio.file.Path target = clean.sourceRoot()
        .resolve("demo/LocalEscapedQueryRepo.java").toAbsolutePath()
        .normalize();
    assertTrue(mirror.compiledUnit(target)
            && mirror.errorCodesFor(target).isEmpty(),
        "compile-health premise: both escape spellings DECODE (JLS "
            + "3.3) — the local member annotation binds and the unit "
            + "is CLEAN");
    SourceMetadataScanner premiseScanner = new SourceMetadataScanner(
        clean.context());
    SourceMetadataScannerState.SourceFile repo = premiseScanner
        .sourceFile("demo.LocalEscapedQueryRepo").orElseThrow();
    assertTrue(MintArbitrationImportGuards.unicodeEscapePresent(
            premiseScanner, repo),
        "escape-armed premise: the fixture's escapes fire the guard "
            + "family's detector");
    SemanticCallFacts.Fact findAll =
        delegationFact(clean.facts(), "demo.LocalEscapedQueryRepo#findAll");
    assertEquals(
        "org.springframework.data.jpa.repository.support.SimpleJpaRepository#findAll",
        findAll.callee(),
        "the escape-spelled LOCAL annotation is not Spring's — the "
            + "plain-CRUD backing is javac-truth, and the zero raw "
            + "count no-ops the ghost guard (never a spurious "
            + "abstention); fact: " + findAll);
    assertEquals(SemanticCallFacts.Certainty.DEFINITE, findAll.certainty(),
        "the plain-CRUD backing's certainty");
    assertEquals("", findAll.evidence().stream()
            .filter(item -> item.attributes().containsKey("diagnosticCode"))
            .map(item -> item.attributes().get("diagnosticCode"))
            .findFirst().orElse(""),
        "no abstention marker — the count-0 artifact never records");
  }

  /**
   * A declaration named Query followed by a literal identifier-ignorable
   * control still declares Query to javac (the ISO-CONTROL class folds
   * anywhere in a token, the compile battery): the wildcard @Query must
   * decline — the old word boundary matched this shape; the identifier
   * lookahead alone regressed it.
   */
  @Test
  void trailingIgnorableQueryDeclarationStillShadowsTheWildcardAdmit()
      throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        import org.springframework.data.jpa.repository.*;
        public interface AccountRepository
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          @Query("select a from Account a")
          java.util.List<Account> findAll();
        }
        @interface Query\u0001 { String value(); }
        """));
    SemanticCallFacts.Fact findAll = delegationFact(facts, "demo.AccountRepository#findAll");
    assertEquals(
        "org.springframework.data.jpa.repository.support.SimpleJpaRepository#findAll",
        findAll.callee(),
        "Query followed by an ignorable control is the SAME name to "
            + "javac (the compile battery's ISO-CONTROL fold) — the "
            + "shadow declines the wildcard admit");
    assertEquals(SemanticCallFacts.Certainty.DEFINITE, findAll.certainty(),
        "the namesake-declined default backing stays DEFINITE — the "
            + "file's own decline-cell convention");
    assertEquals("",
        findAll.evidence().stream()
            .filter(item -> item.attributes().containsKey("diagnosticCode"))
            .map(item -> item.attributes().get("diagnosticCode"))
            .findFirst().orElse(""),
        "a javac-truth namesake decline carries no decline diagnostic — "
            + "the escape abstention's marker is the discriminator: "
            + findAll.evidence());
  }

  /**
   * A same-unit type named {@code Query$Other} is NOT a Query
   * declaration: {@code $} is a Java identifier part (JLS 3.8), so the
   * names are distinct and the canonical wildcard {@code @Query} binds
   * — the delegation takes the query-backed route. A regex word
   * boundary {@code \b} fires between {@code y} and {@code $} because
   * {@code $} is not a word character — the boundary must be an
   * identifier-part lookahead instead. Controls: a real
   * {@code Query} declaration still declines; {@code Query_Other}
   * never matched either way.
   */
  @Test
  void dollarSuffixedSameUnitQueryNamesakeKeepsTheWildcardAdmit()
      throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        import org.springframework.data.jpa.repository.*;
        public interface AccountRepository
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          @Query("select a from Account a")
          java.util.List<Account> findAll();
        }
        @interface Query$Other { String value(); }
        """));
    SemanticCallFacts.Fact findAll = delegationFact(facts, "demo.AccountRepository#findAll");
    assertEquals(
        "org.springframework.data.jpa.repository.query.AbstractStringBasedJpaQuery#execute",
        findAll.callee(),
        "Query$Other is a DISTINCT type name (JLS 3.8: $ is an "
            + "identifier part), so no same-unit Query shadow exists and "
            + "the canonical @Query admit stands");

    SemanticCallFacts factsShadow = analyze(List.of("""
        package demo;
        import org.springframework.data.jpa.repository.*;
        public interface AccountRepository
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          @Query("select a from Account a")
          java.util.List<Account> findAll();
        }
        @interface Query { String value(); }
        """));
    SemanticCallFacts.Fact shadowFindAll =
        delegationFact(factsShadow, "demo.AccountRepository#findAll");
    assertEquals(
        "org.springframework.data.jpa.repository.support.SimpleJpaRepository#findAll",
        shadowFindAll.callee(),
        "a genuine same-unit Query declaration still shadows the "
            + "wildcard admit — the identifier boundary never weakens "
            + "the exact-name decline");

    SemanticCallFacts factsUnderscore = analyze(List.of("""
        package demo;
        import org.springframework.data.jpa.repository.*;
        public interface AccountRepository
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          @Query("select a from Account a")
          java.util.List<Account> findAll();
        }
        @interface Query_Other { String value(); }
        """));
    SemanticCallFacts.Fact underscoreFindAll =
        delegationFact(factsUnderscore, "demo.AccountRepository#findAll");
    assertEquals(
        "org.springframework.data.jpa.repository.query.AbstractStringBasedJpaQuery#execute",
        underscoreFindAll.callee(),
        "Query_Other is a distinct name under BOTH boundaries — the "
            + "control never flips");
  }

  /**
   * The inherited arm of the {@code Query$Other} shape: an extended
   * interface declaring a member type named {@code Query$Other} is not
   * a Query supplier, so the inherited check must not decline the
   * wildcard admit (both arms route through the same
   * {@code declaresQueryType} predicate).
   */
  @Test
  void dollarSuffixedInheritedQueryNamesakeKeepsTheWildcardAdmit()
      throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package repo;
        public interface BaseRepository {
          @interface Query$Other { String value(); }
        }
        """, """
        package demo;
        import repo.BaseRepository;
        import org.springframework.data.jpa.repository.*;
        public interface AccountRepository extends BaseRepository,
            org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          @Query("select a from Account a")
          java.util.List<Account> findAll();
        }
        """));
    SemanticCallFacts.Fact findAll = delegationFact(facts, "demo.AccountRepository#findAll");
    assertEquals(
        "org.springframework.data.jpa.repository.query.AbstractStringBasedJpaQuery#execute",
        findAll.callee(),
        "the extended interface's Query$Other member type is NOT a "
            + "Query supplier (JLS 3.8), so the inherited check keeps "
            + "the canonical @Query admit");
  }

  @Test
  void inheritedQueryMemberTypeShadowsTheWildcardImport() throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        public interface BaseRepository {
          @interface Query { String value(); }
        }
        """, """
        package demo;
        import org.springframework.data.jpa.repository.*;
        public interface AccountRepository extends BaseRepository,
            org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          @Query("select a from Account a")
          java.util.List<Account> findAll();
        }
        """));
    SemanticCallFacts.Fact findAll = delegationFact(facts, "demo.AccountRepository#findAll");
    assertEquals(SemanticCallFacts.Certainty.DEFINITE, findAll.certainty(),
        "an inherited member type Query shadows the on-demand import (JLS 6.4.1)");
  }

  /**
   * The ESCAPE twin of {@code sameCompilationUnitQueryTypeShadowsTheWildcardImport}: the escaped same-CU Query namesake declaration is
   * invisible to the raw probes, so the wildcard admission would mint
   * the AbstractStringBasedJpaQuery delegation over it — the
   * escape-guard fail-close declines the admission, and the merged
   * wholesale-decline design ABSTAINS the backing to the proxy
   * identity (the method's execution route is unprovable — a missed
   * canonical admit, never a false DEFINITE).
   */
  @Test
  void escapedSameCompilationUnitQueryTypeDeclinesTheWildcardImport()
      throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        import org.springframework.data.jpa.repository.*;
        public interface AccountRepository
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          @interface \\u0051uery { String value(); }
          @Query("select a from Account a")
          java.util.List<Account> findAll();
        }
        """));
    SemanticCallFacts.Fact findAll = delegationFact(facts, "demo.AccountRepository#findAll");
    assertEquals(
        "spring-data-proxy:demo.AccountRepository#findAll",
        findAll.callee(),
        "the escape-declined admission abstains to the proxy identity — "
            + "never the AbstractStringBasedJpaQuery mint over the "
            + "invisible escaped declaration (pre-decline, the reference "
            + "tree's fabricated fact)");
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, findAll.certainty(),
        "the decline SURVIVES the #425 consult — the requesting file "
            + "stays in the degradation lane (the errors-lane harness: "
            + "filename mismatch AND unresolvable Spring imports); the "
            + "clean-lane twin carries the resolution");
    assertEquals("spring_data_query_admission_declined",
        findAll.evidence().stream()
            .filter(item -> item.attributes().containsKey("diagnosticCode"))
            .map(item -> item.attributes().get("diagnosticCode"))
            .findFirst().orElse(""),
        "the decline's machine-readable marker rides the fact — the prose "
            + "limitation can drift, the diagnostic cannot");
  }

  /**
   * The ESCAPE twin of {@code inheritedQueryMemberTypeShadowsTheWildcardImport}: the escape-bearing SUPER-FILE (the extended
   * interface's escaped Query member type, cross-package so the
   * same-package arm cannot reach it) declines the wildcard admission
   * — the requesting file is escape-free, so the super-file check owns
   * the fail-close SOLELY, and the merged wholesale-decline design
   * ABSTAINS the backing to the proxy identity (the over-decline is
   * BY DESIGN).
   */
  @Test
  void escapedInheritedQueryMemberTypeDeclinesTheWildcardImport()
      throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package repo;
        public interface BaseRepository {
          @interface \\u0051uery { String value(); }
        }
        """, """
        package demo;
        import repo.BaseRepository;
        import org.springframework.data.jpa.repository.*;
        public interface AccountRepository extends BaseRepository,
            org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          @Query("select a from Account a")
          java.util.List<Account> findAll();
        }
        """));
    SemanticCallFacts.Fact findAll = delegationFact(facts, "demo.AccountRepository#findAll");
    assertEquals(
        "spring-data-proxy:demo.AccountRepository#findAll",
        findAll.callee(),
        "the escape-declined admission abstains to the proxy identity — "
            + "the super-file's escaped Query member type is invisible to "
            + "the raw probes, never the AbstractStringBasedJpaQuery mint "
            + "over it");
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, findAll.certainty(),
        "the decline SURVIVES the #425 consult — the SUPER-FILE stays "
            + "in the degradation lane (the errors-lane harness: "
            + "filename mismatch AND unresolvable Spring imports); the "
            + "clean-lane twin carries the resolution");
    assertEquals("spring_data_query_admission_declined",
        findAll.evidence().stream()
            .filter(item -> item.attributes().containsKey("diagnosticCode"))
            .map(item -> item.attributes().get("diagnosticCode"))
            .findFirst().orElse(""),
        "the decline's machine-readable marker rides the fact — the prose "
            + "limitation can drift, the diagnostic cannot");
  }

  /**
   * The post-consult resolution cell on the errors-lane harness: the
   * deciding SIBLING (`class SiblingHolder` + the escaped
   * `@interface Query`, both package-private) lifts — its lift is
   * PROVEN by this cell's own observable (the DEFINITE proven-shadow
   * decline arises only through the lifted sibling's decoded view;
   * the errors-lane REQUESTING file is inert to the sibling's
   * lane), so its reach term closes and the admission's decoded
   * same-package view PROVES the namesake shadow — the
   * visible-namesake parent's observable (SimpleJpaRepository,
   * DEFINITE, no escape marker).
   */
  @Test
  void escapedSamePackageQueryTypeResolvesOnTheLiftedSibling()
      throws IOException {
    Assumptions.assumeTrue(JavacSourceSymbolIndex.enabled());
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        class SiblingHolder { }
        @interface \\u0051uery { String value(); }
        """, """
        package demo;
        import org.springframework.data.jpa.repository.*;
        public interface AccountRepository
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          @Query("select a from Account a")
          java.util.List<Account> findAll();
        }
        """));
    SemanticCallFacts.Fact findAll = delegationFact(facts, "demo.AccountRepository#findAll");
    assertEquals(
        "org.springframework.data.jpa.repository.support.SimpleJpaRepository#findAll",
        findAll.callee(),
        "post-#409: the decoded same-package namesake proves the shadow — "
            + "the visible-namesake parent's observable, never the "
            + "AbstractStringBasedJpaQuery mint over it");
    assertEquals(SemanticCallFacts.Certainty.DEFINITE, findAll.certainty(),
        "the shadow is PROVEN on the lifted sibling — the abstention "
            + "survives only the degradation lanes");
    assertEquals("", findAll.evidence().stream()
            .filter(item -> item.attributes().containsKey("diagnosticCode"))
            .map(item -> item.attributes().get("diagnosticCode"))
            .findFirst().orElse(""),
        "the escape abstention channel never fires on the lifted file — "
            + "the decline's machine-readable marker is absent");
  }

  /**
   * The RESOLUTION twin of {@code escapedSameCompilationUnitQueryTypeDeclinesTheWildcardImport} : the same
   * escaped same-CU Query declaration on a CORRECTLY-NAMED,
   * stub-resolvable fixture (the §4.0 delta — the parent's harness
   * fixture is errors-lane and pins the degradation lane) compiles
   * CLEAN, so the consult lifts the decline and the decoded same-CU
   * namesake proves the shadow — the visible-namesake parent's
   * observable (DEFINITE), never the escape abstention.
   */
  @Test
  void escapedSameCompilationUnitQueryTypeResolvesLikeTheVisibleNamesake()
      throws IOException {
    Assumptions.assumeTrue(JavacSourceSymbolIndex.enabled());
    CleanAnalysis analysis = analyzeClean("twin-same-cu",
        "demo/AccountRepository.java", """
            package demo;
            import org.springframework.data.jpa.repository.*;
            public interface AccountRepository
                extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
              @interface \\u0051uery { String value(); }
              @Query("select a from Account a")
              java.util.List<Account> findAll();
            }
            """);
    JavacSourceSymbolIndex mirror =
        JavacSourceSymbolIndex.of(analysis.context()).orElseThrow();
    assertTrue(mirror.compiledUnit(
            analysis.sourceRoot().resolve("demo/AccountRepository.java"))
            && mirror.errorCodesFor(
                analysis.sourceRoot().resolve("demo/AccountRepository.java")
                    .toAbsolutePath().normalize()).isEmpty(),
        "compile-health premise: the mirror COMPILED the unit and it "
            + "is CLEAN — the escaped declaration DECODES (JLS 3.3) "
            + "and the stub package resolves");
    SemanticCallFacts.Fact findAll =
        delegationFact(analysis.facts(), "demo.AccountRepository#findAll");
    assertEquals(
        "org.springframework.data.jpa.repository.support.SimpleJpaRepository#findAll",
        findAll.callee(),
        "post-#409: the decoded same-CU namesake proves the shadow — the "
            + "visible-namesake parent's plain-CRUD callee (the callee pin "
            + "the ensemble round-1 finding demanded: a wrong implementation "
            + "minting the query delegation fails here, not just on "
            + "certainty)");
    assertEquals(SemanticCallFacts.Certainty.DEFINITE, findAll.certainty(),
        "post-#409: the decoded same-CU namesake proves the shadow "
            + "(JLS 6.4.1) — the visible-namesake parent's observable");
    assertEquals("", findAll.evidence().stream()
            .filter(item -> item.attributes().containsKey("diagnosticCode"))
            .map(item -> item.attributes().get("diagnosticCode"))
            .findFirst().orElse(""),
        "the escape abstention channel never fires on the lifted file");
  }

  /**
   * The RESOLUTION twin of {@code escapedInheritedQueryMemberTypeDeclinesTheWildcardImport} : the
   * escape-bearing SUPER-FILE compiles CLEAN (the §4.0 delta —
   * correctly named, stub-resolvable), so the consult lifts the
   * super-file decline and the decoded inherited member type proves
   * the shadow — the visible inherited-namesake parent's observable
   * (DEFINITE), never the escape abstention.
   */
  @Test
  void escapedInheritedQueryMemberTypeResolvesLikeTheVisibleNamesake()
      throws IOException {
    Assumptions.assumeTrue(JavacSourceSymbolIndex.enabled());
    CleanAnalysis analysis = analyzeClean("twin-inherited",
        "repo/BaseRepository.java", """
            package repo;
            public interface BaseRepository {
              @interface \\u0051uery { String value(); }
            }
            """,
        "demo/AccountRepository.java", """
            package demo;
            import repo.BaseRepository;
            import org.springframework.data.jpa.repository.*;
            public interface AccountRepository extends BaseRepository,
                org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
              @Query("select a from Account a")
              java.util.List<Account> findAll();
            }
            """);
    JavacSourceSymbolIndex mirror =
        JavacSourceSymbolIndex.of(analysis.context()).orElseThrow();
    assertTrue(mirror.compiledUnit(
            analysis.sourceRoot().resolve("repo/BaseRepository.java"))
            && mirror.errorCodesFor(
                analysis.sourceRoot().resolve("repo/BaseRepository.java")
                    .toAbsolutePath().normalize()).isEmpty(),
        "compile-health premise: the mirror COMPILED the super-file "
            + "and it is CLEAN");
    SemanticCallFacts.Fact findAll =
        delegationFact(analysis.facts(), "demo.AccountRepository#findAll");
    assertEquals(
        "org.springframework.data.jpa.repository.support.SimpleJpaRepository#findAll",
        findAll.callee(),
        "post-#409: the decoded inherited member type proves the shadow — "
            + "the visible inherited-namesake parent's plain-CRUD callee "
            + "(the callee pin the ensemble round-1 finding demanded)");
    assertEquals(SemanticCallFacts.Certainty.DEFINITE, findAll.certainty(),
        "post-#409: the decoded inherited member type proves the shadow "
            + "(JLS 6.4.1) — the visible inherited-namesake parent's "
            + "observable");
    assertEquals("", findAll.evidence().stream()
            .filter(item -> item.attributes().containsKey("diagnosticCode"))
            .map(item -> item.attributes().get("diagnosticCode"))
            .findFirst().orElse(""),
        "the escape abstention channel never fires on the lifted file");
  }

  /**
   * The RESOLUTION twin of {@code escapedSamePackageQueryTypeResolvesOnTheLiftedSibling} : the escape-bearing
   * same-package SIBLING compiles CLEAN (the §4.0 delta), so the
   * consult lifts the sibling decline and the decoded same-package
   * namesake proves the shadow — the visible same-package parent's
   * FULL observable (SimpleJpaRepository DEFINITE), never the
   * escape abstention.
   */
  @Test
  void escapedSamePackageQueryTypeResolvesLikeTheVisibleNamesake()
      throws IOException {
    Assumptions.assumeTrue(JavacSourceSymbolIndex.enabled());
    CleanAnalysis analysis = analyzeClean("twin-same-package",
        "demo/QueryNamesake.java", """
            package demo;
            class QueryNamesake { }
            @interface \\u0051uery { String value(); }
            """,
        "demo/AccountRepository.java", """
            package demo;
            import org.springframework.data.jpa.repository.*;
            public interface AccountRepository
                extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
              @Query("select a from Account a")
              java.util.List<Account> findAll();
            }
            """);
    JavacSourceSymbolIndex mirror =
        JavacSourceSymbolIndex.of(analysis.context()).orElseThrow();
    assertTrue(mirror.compiledUnit(
            analysis.sourceRoot().resolve("demo/QueryNamesake.java"))
            && mirror.errorCodesFor(
                analysis.sourceRoot().resolve("demo/QueryNamesake.java")
                    .toAbsolutePath().normalize()).isEmpty(),
        "compile-health premise: the mirror COMPILED the package-"
            + "private sibling and it is CLEAN (JLS 7.6 constrains "
            + "only public types)");
    SemanticCallFacts.Fact findAll =
        delegationFact(analysis.facts(), "demo.AccountRepository#findAll");
    assertEquals(
        "org.springframework.data.jpa.repository.support.SimpleJpaRepository#findAll",
        findAll.callee(),
        "post-#409: the decoded same-package namesake proves the shadow — "
            + "the visible same-package parent's full observable");
    assertEquals(SemanticCallFacts.Certainty.DEFINITE, findAll.certainty(),
        "the shadow is PROVEN, never abstained");
    assertEquals("", findAll.evidence().stream()
            .filter(item -> item.attributes().containsKey("diagnosticCode"))
            .map(item -> item.attributes().get("diagnosticCode"))
            .findFirst().orElse(""),
        "the escape abstention channel never fires on the lifted file");
  }

  private SemanticCallFacts.Fact delegationFact(SemanticCallFacts facts, String caller) {
    return facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("delegated_implementation"))
        .filter(item -> item.caller().equals(caller))
        .findFirst()
        .orElseThrow(() -> new AssertionError(facts.frameworkFacts().toString()));
  }

  private SemanticCallFacts analyze(List<String> sources) throws IOException {
    Path sourceRoot = temp.resolve("ladder/src/main/java");
    write(sourceRoot.resolve("demo/Account.java"), "package demo; public class Account {}\n");
    for (int index = 0; index < sources.size(); index++) {
      write(sourceRoot.resolve("demo/Source" + index + ".java"), sources.get(index));
    }
    return new JavaAnalysisAdapter().analyze(
        context(sourceRoot, temp.resolve("ladder/classes"), List.of()),
        AnalysisGraph.empty());
  }

  /**
   * The CLEAN-lane harness for the resolution twins (the plan's
   * fixture-harness delta): correctly-named fixture files plus in-scan stub sources
   * carrying the Spring Data types the fixture references (a Query
   * annotation INSIDE the wildcard's package, so the on-demand
   * supply is javac-real; a bare JpaRepository supertype) — the
   * fixture compiles CLEAN, the mirror decodes the escaped
   * declarations, and the consult's premise lines are assertable.
   */
  private record CleanAnalysis(
      SemanticCallFacts facts, AnalysisContext context, Path sourceRoot) {}

  private CleanAnalysis analyzeClean(String id, String... files)
      throws IOException {
    Path sourceRoot = temp.resolve(id + "/src/main/java");
    write(sourceRoot.resolve("demo/Account.java"),
        "package demo; public class Account {}\n");
    write(sourceRoot.resolve(
            "org/springframework/data/jpa/repository/Query.java"),
        "package org.springframework.data.jpa.repository;\n"
            + "public @interface Query { String value(); }\n");
    write(sourceRoot.resolve(
            "org/springframework/data/jpa/repository/JpaRepository.java"),
        "package org.springframework.data.jpa.repository;\n"
            + "public interface JpaRepository<T, ID> { }\n");
    for (int index = 0; index < files.length; index += 2) {
      write(sourceRoot.resolve(files[index]), files[index + 1]);
    }
    AnalysisContext context =
        context(sourceRoot, temp.resolve(id + "/classes"), List.of());
    return new CleanAnalysis(
        new JavaAnalysisAdapter().analyze(context, AnalysisGraph.empty()),
        context, sourceRoot);
  }

  /**
   * F2 (CR 5067858396), the PROVEN form: a single-static import of a
   * member annotation named Query binds the bare spelling ABOVE the
   * on-demand import (JLS 6.4.1) — the method is NOT a Spring query
   * method; the contract default backing stands, DEFINITE
   * (javac-truth).
   */
  @Test
  void singleStaticMemberTypeQueryShadowsTheWildcardAdmit()
      throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package other;
        public class Holder {
          public @interface Query { String value() default ""; }
        }
        """, """
        package demo;
        import static other.Holder.Query;
        import org.springframework.data.jpa.repository.*;
        public interface AccountRepository
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          @Query("select a from Account a")
          java.util.List<Account> findAll();
        }
        """));
    SemanticCallFacts.Fact findAll = delegationFact(facts, "demo.AccountRepository#findAll");
    assertEquals(
        "org.springframework.data.jpa.repository.support.SimpleJpaRepository#findAll",
        findAll.callee(),
        "the single-static member annotation binds the bare @Query - the "
            + "default CRUD backing");
    assertEquals(SemanticCallFacts.Certainty.DEFINITE, findAll.certainty(),
        "javac-truth: the certainty is pinned");
  }

  /**
   * F2, the FIELD-form control: a single-static import of a FIELD
   * named exactly Query never binds the type context (JLS 6.5.2) —
   * the admit stands, the query backing with it.
   */
  @Test
  void fieldOnlyStaticQueryImportKeepsTheAdmit() throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package other;
        public class Holder {
          public static String Query = "";
        }
        """, """
        package demo;
        import static other.Holder.Query;
        import org.springframework.data.jpa.repository.*;
        public interface AccountRepository
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          @Query("select a from Account a")
          java.util.List<Account> findAll();
        }
        """));
    SemanticCallFacts.Fact findAll = delegationFact(facts, "demo.AccountRepository#findAll");
    assertEquals(
        "org.springframework.data.jpa.repository.query.AbstractStringBasedJpaQuery#execute",
        findAll.callee(),
        "the field-only static import never shadows the type context - "
            + "the query backing stands");
  }

  /**
   * F2, the UNRESOLVED holder: a dependency-only holder cannot be
   * proven to supply a type member (the open-world veto) - the bare
   * @Query's binding is unprovable, so the abstention fires: never a
   * DEFINITE default backing over the unprovable spelling.
   */
  @Test
  void unresolvedStaticQueryHolderAbstainsNeverDefiniteDefault()
      throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        import static other.Holder.Query;
        import org.springframework.data.jpa.repository.*;
        public interface AccountRepository
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          @Query("select a from Account a")
          java.util.List<Account> findAll();
        }
        """));
    SemanticCallFacts.Fact findAll = delegationFact(facts, "demo.AccountRepository#findAll");
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, findAll.certainty(),
        "the unresolved holder makes the binding unprovable - the "
            + "abstention fires, never a definite default");
    assertEquals(
        "spring-data-proxy:demo.AccountRepository#findAll",
        findAll.callee(),
        "the abstention's proxy identity");
    assertTrue(findAll.evidence().stream()
            .anyMatch(evidence -> "spring_data_query_admission_declined"
                .equals(evidence.attributes().get("diagnosticCode"))),
        "the decline's marker rides the fact: " + findAll.evidence());
  }

  private AnalysisContext context(Path source, Path classes, List<Path> dependencies) {
    return AnalysisContext.builder()
        .id("spring-boot-production")
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("fsi-spring-boot")
        .javaRelease(17)
        .repositoryRoot(temp)
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", source, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspath(dependencies)
        .dependencyClasspathRequired(false)
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "spring-bean-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"))
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "spring-data-repository-contract", "source_interface_metadata",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"))
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
  }

  private static void jar(Path file, String provider) throws IOException {
    try (ZipOutputStream output = new ZipOutputStream(Files.newOutputStream(file))) {
      output.putNextEntry(new ZipEntry("META-INF/services/demo.Handler"));
      output.write((provider + "\n").getBytes(StandardCharsets.UTF_8));
      output.closeEntry();
    }
  }

  private static void write(Path file, String contents) throws IOException {
    Files.createDirectories(file.getParent());
    Files.writeString(file, contents);
  }

  /** Writes one placeholder zip entry for classpath-presence probes. */
  private static void writeArchive(Path archive, String entryName, String value)
      throws IOException {
    Files.createDirectories(archive.getParent());
    try (java.util.zip.ZipOutputStream output =
        new java.util.zip.ZipOutputStream(Files.newOutputStream(archive))) {
      output.putNextEntry(new java.util.zip.ZipEntry(entryName));
      output.write(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
      output.closeEntry();
    }
  }
}
