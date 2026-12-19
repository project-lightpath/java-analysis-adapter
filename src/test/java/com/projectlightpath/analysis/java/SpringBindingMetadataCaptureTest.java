package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import javax.tools.JavaCompiler;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Harness-lane cells for the Spring binding metadata capture harness
 * (PLAN-258, H1–H22/H16b).
 *
 * <p>The harness is reflection-only and compiles against no Spring classes:
 * this lane compiles {@code tools/capture/SpringBindingMetadataCapture.java}
 * together with test-declared stub classes at canonical Spring FQNs and a
 * test-implemented mini bean factory (PLAN-258 R2-3) into a scratch
 * directory under {@code java.io.tmpdir} — OUTSIDE {@code target/}, so the
 * JaCoCo bundle denominator is unaffected — loads them in a private
 * {@link URLClassLoader}, and invokes {@code runCapture} reflectively.
 *
 * <p>Abstention is the expected answer for every shape the harness cannot
 * attribute to one injection point or one instantiated singleton: an absent
 * row keeps the adapter's source-only grade (fail-open forbidden).
 */
class SpringBindingMetadataCaptureTest {

  private static final ObjectMapper JSON = new ObjectMapper();

  @TempDir Path temp;

  // ---------------------------------------------------------------------
  // H1/H2 — happy path: boot, dump, repository + component candidate rows,
  // one selected+active constructor binding row.
  // ---------------------------------------------------------------------

  @Test
  void h1HappyPathEmitsRepositoryCandidateAndSelectedBinding() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("accountService", "demo.AccountService", new String[] {"accountRepository"})
        .bean("accountRepository", "demo.AccountRepository", new String[0])
        .sources(
            "package demo;\n"
                + "public interface AccountRepository extends\n"
                + "    org.springframework.data.repository.Repository {}\n",
            "package demo;\n"
                + "public class AccountService {\n"
                + "  public AccountService(AccountRepository repository) {}\n"
                + "}\n")
        .appPackages("demo"));

    assertEquals("0.1.0", envelope.path("schemaVersion").asText());
    JsonNode repositoryRow = candidateRow(envelope, "accountRepository");
    assertEquals("demo.AccountRepository", repositoryRow.path("candidateType").asText());
    assertEquals("repository", repositoryRow.path("kind").asText());
    assertTrue(repositoryRow.path("active").asBoolean());

    JsonNode serviceRow = candidateRow(envelope, "accountService");
    assertEquals("demo.AccountService", serviceRow.path("candidateType").asText());

    assertEquals(1, envelope.path("resolvedBindings").size());
    JsonNode binding = envelope.path("resolvedBindings").get(0);
    assertEquals("demo.AccountService", binding.path("injectionOwner").asText());
    assertEquals("<init>", binding.path("injectionMember").asText());
    assertEquals("demo.AccountRepository", binding.path("injectionType").asText());
    assertTrue(binding.path("parameterIndex").isIntegralNumber(),
        "the emitter must WRITE the constructor parameter index (Jackson"
            + " missing-node asInt() would return 0 and hide its absence)");
    assertEquals(java.math.BigInteger.ZERO,
        binding.path("parameterIndex").bigIntegerValue(),
        "the index is exactly integer zero (asInt() narrows 4294967296)");
    assertEquals("accountRepository", binding.path("candidateId").asText());
    assertTrue(binding.path("selected").asBoolean());
    assertTrue(binding.path("active").asBoolean());
    assertFalse(binding.path("selectionReason").asText().isBlank());
    assertFalse(binding.path("id").asText().isBlank());
  }

  /** H2: the component row's shape (folded into the H1 fixture's service bean). */
  @Test
  void h2ComponentCandidateRow() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("accountService", "demo.AccountService", new String[] {"accountRepository"})
        .bean("accountRepository", "demo.AccountRepository", new String[0])
        .sources(
            "package demo;\n"
                + "public interface AccountRepository extends\n"
                + "    org.springframework.data.repository.Repository {}\n",
            "package demo;\n"
                + "public class AccountService {\n"
                + "  public AccountService(AccountRepository repository) {}\n"
                + "}\n")
        .appPackages("demo"));
    JsonNode serviceRow = candidateRow(envelope, "accountService");
    assertEquals("component", serviceRow.path("kind").asText());
    assertEquals("accountService", serviceRow.path("id").asText());
    assertEquals("demo.AccountService", serviceRow.path("candidateType").asText());
  }

  // ---------------------------------------------------------------------
  // H3 — producer bean: kind, declaringType, producerMethod.
  // ---------------------------------------------------------------------

  @Test
  void h3ProducerBeanRow() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("config", "demo.Config", new String[0])
        .producer("widget", "demo.Widget", "config", "widget")
        .sources(
            "package demo;\n"
                + "public class Config {}\n",
            "package demo;\n"
                + "public class Widget {}\n")
        .appPackages("demo"));
    JsonNode row = candidateRow(envelope, "widget");
    assertEquals("producer", row.path("kind").asText());
    assertEquals("demo.Widget", row.path("candidateType").asText());
    assertEquals("demo.Config", row.path("declaringType").asText());
    assertEquals("widget", row.path("producerMethod").asText());
  }

  // ---------------------------------------------------------------------
  // H4/H5 — field and setter injection member spellings.
  // ---------------------------------------------------------------------

  @Test
  void h4FieldInjectionMemberIsFieldNameWithoutIndex() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("fieldService", "demo.FieldService", new String[] {"accountRepository"})
        .bean("accountRepository", "demo.AccountRepository", new String[0])
        .sources(
            "package demo;\n"
                + "public interface AccountRepository {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class FieldService {\n"
                + "  @Autowired AccountRepository repository;\n"
                + "}\n")
        .appPackages("demo"));
    JsonNode binding = onlyBinding(envelope);
    assertEquals("repository", binding.path("injectionMember").asText());
    assertTrue(binding.path("parameterIndex").isMissingNode()
        || binding.path("parameterIndex").isNull());
  }

  @Test
  void h5SetterInjectionMemberIsMethodName() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("setterService", "demo.SetterService", new String[] {"accountRepository"})
        .bean("accountRepository", "demo.AccountRepository", new String[0])
        .sources(
            "package demo;\n"
                + "public interface AccountRepository {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class SetterService {\n"
                + "  @Autowired void setRepository(AccountRepository repository) {}\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("setRepository", onlyBinding(envelope).path("injectionMember").asText());
  }

  // ---------------------------------------------------------------------
  // H6/H13 — ambiguous type-match set and unattributable @DependsOn edge:
  // both abstain (no binding row).
  // ---------------------------------------------------------------------

  @Test
  void h6AmbiguousTypeMatchAbstains() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("accountService", "demo.AccountService",
            new String[] {"accountRepository", "otherRepository"})
        .bean("accountRepository", "demo.AccountRepository", new String[0])
        .bean("otherRepository", "demo.OtherRepository", new String[0])
        .sources(
            "package demo;\n"
                + "public interface AccountRepository {}\n",
            "package demo;\n"
                + "public class OtherRepository implements AccountRepository {}\n",
            "package demo;\n"
                + "public class AccountService {\n"
                + "  public AccountService(AccountRepository repository) {}\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size());
  }

  /** H13: a @DependsOn edge to a same-interface bean is not injection evidence. */
  @Test
  void h13DependsOnEdgeIsNotSelectionEvidence() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("accountService", "demo.AccountService",
            new String[] {"accountRepository", "dependsOnRepository"})
        .bean("accountRepository", "demo.AccountRepository", new String[0])
        .bean("dependsOnRepository", "demo.DependsOnRepository", new String[0])
        .sources(
            "package demo;\n"
                + "public interface AccountRepository {}\n",
            "package demo;\n"
                + "public class DependsOnRepository implements AccountRepository {}\n",
            "package demo;\n"
                + "public class AccountService {\n"
                + "  public AccountService(AccountRepository repository) {}\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size());
  }

  // ---------------------------------------------------------------------
  // H7/H8/H9 — provider, collection, and generic-erasure parameter shapes.
  // ---------------------------------------------------------------------

  @Test
  void h7ProviderParameterAbstains() throws Exception {
    // R3-2 (round-24 rework): the provider exclusion matches the JSR-330
    // FQCN javax.inject.Provider, not a simple name — the fixture uses the
    // real interface, and a type-matching singleton plus the edge stand so
    // ONLY isBindableShape's provider rule prevents the binding row.
    JsonNode envelope = capture(new Fixture()
        .bean("providerService", "demo.ProviderService",
            new String[] {"providerImpl"})
        .bean("providerImpl", "demo.ProviderImpl", new String[0])
        .sources(
            "package demo;\n"
                + "public class ProviderImpl\n"
                + "    implements javax.inject.Provider {\n"
                + "  public Object get() { return null; }\n"
                + "}\n",
            "package demo;\n"
                + "public class ProviderService {\n"
                + "  public ProviderService(javax.inject.Provider provider) {}\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size());
  }

  @Test
  void h8CollectionParameterAbstains() throws Exception {
    // CodeRabbit round-10 strengthening: the member requests a RAW List
    // (not List<Object>), so Rule E never fires — only the collection
    // guard stands between the edge and a spurious binding.
    JsonNode envelope = capture(new Fixture()
        .bean("listService", "demo.ListService",
            new String[] {"itemList"})
        .bean("itemList", "java.util.ArrayList", new String[0])
        .sources(
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class ListService {\n"
                + "  public ListService(List items) {}\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size());
  }

  @Test
  void h9GenericParameterTypeIsErased() throws Exception {
    // PLAN-269 round-6 (CodeRabbit probes): Spring's isTypeMatch returns
    // false for a raw/unresolved instantiation against a parameterized
    // member, while the actual autowiring path may still inject it — the
    // two disagree. The capture cannot ESTABLISH generic compatibility,
    // so it abstains (a conservative capture rule, the safe direction).
    // The erased-spelling rule lives on in the matching cells
    // (H36b/H37b/H40b/H43b/H44b).
    JsonNode envelope = capture(new Fixture()
        .bean("genericService", "demo.GenericService", new String[] {"genericRepository"})
        .bean("genericRepository", "demo.GenericRepository", new String[0])
        .sources(
            "package demo;\n"
                + "public interface GenericRepository<T, ID> {}\n",
            "package demo;\n"
                + "public class GenericService {\n"
                + "  public GenericService(GenericRepository<String, Long> repository) {}\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "capture cannot establish generic compatibility for a raw/unresolved"
            + " instantiation — abstain");
  }

  // ---------------------------------------------------------------------
  // H10 — failed boot: non-zero exit, no output file.
  // ---------------------------------------------------------------------

  @Test
  void h10RefreshFailureReturnsNonZeroAndWritesNoFile() throws Exception {
    CaptureRun run = compileAndBoot(new Fixture()
        .sources("package demo;\npublic class Application {}\n")
        .appPackages("demo")
        .contextNull(true));
    assertEquals(1, run.exitCode());
    assertFalse(Files.exists(run.outputFile()), "a failed capture must write no file");  }

  /** H10b: headless boot must survive {@code spring.main} property
   *  binding (PR-315 review). Boot binds {@code spring.main.*} onto the
   *  application during {@code run}, AFTER the programmatic
   *  {@code setWebApplicationType(NONE)} call — the setter alone does NOT
   *  hold. The stub models the hostile case (an application property
   *  supplying servlet); headlessness must ride the higher-precedence
   *  run argument. The cell fails when the effective type is not NONE. */
  @Test
  void h10bHeadlessBootHoldsThroughEnvironmentBinding() throws Exception {
    CaptureRun run = compileAndBoot(new Fixture()
        .bean("repo", "demo.Repo", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Repo {}\n")
        .appPackages("demo"));
    assertEquals(0, run.exitCode());
    assertTrue(run.headlessEffective(),
        "the effective web application type must be NONE: spring.main "
            + "property binding during run() overrides the programmatic "
            + "setter, so headlessness must ride a run argument");
  }

  /** H10c: a startup failure AFTER the modern API resolved must never
   *  re-boot the legacy entry point (PR-315 review). A Boot 2.7.18
   *  starting listener propagating a bare ClassNotFoundException is
   *  wrapped as the cause of an InvocationTargetException — startup
   *  effects have already happened, so a legacy re-boot would run
   *  runners twice. The modern handles resolve BEFORE any invocation;
   *  only their LOOKUP failing takes the legacy path. */
  @Test
  void h10cStartupFailureNeverRebootsLegacy() throws Exception {
    CaptureRun run = compileAndBoot(new Fixture()
        .bean("repo", "demo.Repo", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Repo {}\n")
        .appPackages("demo")
        .instanceRunFailsWithClassNotFound());
    assertEquals(1, run.exitCode(),
        "a startup failure must fail the capture, not retry the boot");
    assertEquals(0, run.legacyBoots(),
        "the legacy entry point must never boot after startup effects");
    assertFalse(Files.exists(run.outputFile()), "a failed capture must write no file");
  }

  // ---------------------------------------------------------------------
  // H11 — boundary probes (fail-closed gate, single-char names, prefix
  // overlap, default-package classes).
  // ---------------------------------------------------------------------

  @Test
  void h11EmptyPackageListMatchesNothing() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("accountService", "demo.AccountService", new String[0])
        .sources(
            "package demo;\n"
                + "public class AccountService {}\n")
        .appPackages(""));
    assertEquals(0, envelope.path("candidates").size());
    assertEquals(0, envelope.path("resolvedBindings").size());
  }

  @Test
  void h11DefaultPackageClassIsOutsideTheGate() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("plainBean", "PlainBean", new String[0])
        .sources(
            "public class PlainBean {}\n")
        .appPackages(""));
    assertEquals(0, envelope.path("candidates").size());
  }

  @Test
  void h11SingleCharacterPackageAndClassNameEmitRows() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("b", "a.B", new String[0])
        .sources(
            "package a;\n"
                + "public class B {}\n")
        .appPackages("a"));
    assertEquals(1, envelope.path("candidates").size());
    assertEquals("a.B", envelope.path("candidates").get(0).path("candidateType").asText());
  }

  /** R1-3: the gate's own package-prefix boundary, probed empirically. */
  @Test
  void h11PackagePrefixOverlapExcludes() throws Exception {
    JsonNode shorter = capture(new Fixture()
        .bean("x", "demo.X", new String[0])
        .sources(
            "package demo;\n"
                + "public class X {}\n")
        .appPackages("dem"));
    assertEquals(0, shorter.path("candidates").size(),
        "'dem' must not match package 'demo' (startsWith('dem.') is false)");

    JsonNode longer = capture(new Fixture()
        .bean("y", "demox.Y", new String[0])
        .sources(
            "package demox;\n"
                + "public class Y {}\n")
        .appPackages("demo"));
    assertEquals(0, longer.path("candidates").size(),
        "'demo' must not match package 'demox' (prefix without the dot boundary)");
  }

  /** R1-4: an unknown -- option aborts with usage instead of passing silently. */
  @Test
  void h11UnknownOptionFailsClosed() throws Exception {
    CaptureRun run = compileAndBoot(new Fixture()
        .sources("package demo;\npublic class Application {}\n")
        .appPackages("demo")
        .extraArgs("--app-package=demo"));
    assertEquals(2, run.exitCode());
    assertFalse(Files.exists(run.outputFile()));
  }

  @Test
  void h11BeanNameThatIsAPackagePrefixOfAnotherBeanEmitsBothRows() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("demo.Widget", "demo.WidgetOne", new String[0])
        .bean("demoWidget", "demo.WidgetTwo", new String[0])
        .sources(
            "package demo;\n"
                + "public class WidgetOne {}\n",
            "package demo;\n"
                + "public class WidgetTwo {}\n")
        .appPackages("demo"));
    assertEquals(2, envelope.path("candidates").size());
    assertEquals("demo.Widget", envelope.path("candidates").get(0).path("id").asText());
    assertEquals("demoWidget", envelope.path("candidates").get(1).path("id").asText());
  }

  // ---------------------------------------------------------------------
  // H14/H15 — nested classes: $-names are normalized to source spelling.
  // ---------------------------------------------------------------------

  @Test
  void h14NestedOwnerIsDotSpelled() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.Outer$Service", new String[] {"accountRepository"})
        .bean("accountRepository", "demo.AccountRepository", new String[0])
        .sources(
            "package demo;\n"
                + "public interface AccountRepository {}\n",
            "package demo;\n"
                + "public class Outer {\n"
                + "  public static class Service {\n"
                + "    public Service(AccountRepository repository) {}\n"
                + "  }\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("demo.Outer.Service",
        onlyBinding(envelope).path("injectionOwner").asText());
  }

  @Test
  void h15NestedCandidateTypeIsDotSpelled() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("inner", "demo.Outer$Inner", new String[0])
        .sources(
            "package demo;\n"
                + "public class Outer {\n"
                + "  public static class Inner {}\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("demo.Outer.Inner",
        candidateRow(envelope, "inner").path("candidateType").asText());
  }

  // ---------------------------------------------------------------------
  // H16/H16b/H21 — repository identity resolution and the abstention arm.
  // ---------------------------------------------------------------------

  @Test
  void h16RepositoryGatePicksTheRepositoryInterface() throws Exception {
    // PLAN-269 CR8: a CONCRETE implementation exercises the selection
    // gate (candidateRow's else-branch), not the interface shortcut.
    JsonNode envelope = capture(new Fixture()
        .bean("accountRepository", "demo.JpaAccountRepository", new String[0])
        .sources(
            "package demo;\n"
                + "public interface CustomBase {}\n",
            "package demo;\n"
                + "public interface AccountRepository extends CustomBase,\n"
                + "    org.springframework.data.repository.Repository {}\n",
            "package demo;\n"
                + "public class JpaAccountRepository implements AccountRepository {}\n")
        .appPackages("demo"));
    JsonNode row = candidateRow(envelope, "accountRepository");
    assertEquals("demo.AccountRepository", row.path("candidateType").asText());
    assertEquals("repository", row.path("kind").asText());
  }

  /** H16b: the getType fallback leg when the Repository marker is not loadable. */
  @Test
  void h16bGetTypeFallbackWithoutTheRepositoryMarker() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("accountRepository", "demo.AccountRepository", new String[0])
        .sources(
            "package demo;\n"
                + "public interface AccountRepository {}\n")
        .appPackages("demo")
        .excludeStub("org/springframework/data/repository/Repository.java"));
    JsonNode row = candidateRow(envelope, "accountRepository");
    assertEquals("demo.AccountRepository", row.path("candidateType").asText());
  }

  /** H21: two app-package interfaces, gate unavailable — abstain. */
  @Test
  void h21AmbiguousInterfacesWithoutTheGateAbstain() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("multiBean", "demo.MultiBean", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Left {}\n",
            "package demo;\n"
                + "public interface Right {}\n",
            "package demo;\n"
                + "public class MultiBean implements Left, Right {}\n")
        .appPackages("demo")
        .excludeStub("org/springframework/data/repository/Repository.java"));
    assertEquals(0, envelope.path("candidates").size());
  }

  // ---------------------------------------------------------------------
  // H17/H20 — lazy and prototype beans: no fabricated active rows.
  // ---------------------------------------------------------------------

  @Test
  void h17LazyBeanIsInactiveAndUnreferenced() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("accountService", "demo.AccountService", new String[] {"lazyRepository"})
        .notInstantiated("lazyRepository", "demo.AccountRepository")
        .sources(
            "package demo;\n"
                + "public interface AccountRepository {}\n",
            "package demo;\n"
                + "public class AccountService {\n"
                + "  public AccountService(AccountRepository repository) {}\n"
                + "}\n")
        .appPackages("demo"));
    JsonNode row = candidateRow(envelope, "lazyRepository");
    assertFalse(row.path("active").asBoolean());
    assertEquals(0, envelope.path("resolvedBindings").size());
  }

  @Test
  void h20PrototypeScopedBeanEmitsNoRows() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("accountService", "demo.AccountService", new String[] {"prototypeRepository"})
        .prototype("prototypeRepository", "demo.AccountRepository")
        .sources(
            "package demo;\n"
                + "public interface AccountRepository {}\n",
            "package demo;\n"
                + "public class AccountService {\n"
                + "  public AccountService(AccountRepository repository) {}\n"
                + "}\n")
        .appPackages("demo"));
    assertTrue(candidateRows(envelope, "prototypeRepository").isEmpty());
    assertEquals(0, envelope.path("resolvedBindings").size());
  }

  // ---------------------------------------------------------------------
  // H18/H19 — declared abstentions: inherited and non-@Autowired members.
  // ---------------------------------------------------------------------

  @Test
  void h18InheritedSuperclassInjectionPointAbstains() throws Exception {
    // R3-2: a type-matching bean AND the edge exist, so ONLY the
    // declared-class reflection rule (the inherited field is invisible)
    // prevents the binding row.
    JsonNode envelope = capture(new Fixture()
        .bean("subService", "demo.SubService", new String[] {"repository"})
        .bean("repository", "demo.Repository", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Repository {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class SuperService {\n"
                + "  @Autowired Repository repository;\n"
                + "}\n",
            "package demo;\n"
                + "public class SubService extends SuperService {}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size());
  }

  @Test
  void h19ResourceAnnotatedMemberAbstains() throws Exception {
    // R3-2: same discrimination — a type-matching bean and an edge exist;
    // only the @Autowired-only rule prevents the row.
    JsonNode envelope = capture(new Fixture()
        .bean("resourceService", "demo.ResourceService",
            new String[] {"repository"})
        .bean("repository", "demo.Repository", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Repository {}\n",
            "package demo;\n"
                + "import jakarta.annotation.Resource;\n"
                + "public class ResourceService {\n"
                + "  @Resource Repository repository;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size());
  }

  // ---------------------------------------------------------------------
  // H22 — a binding to a framework bean outside the app packages is
  // emitted and inert by construction (no candidates row).
  // ---------------------------------------------------------------------

  @Test
  void h22FrameworkBeanBindingIsEmittedInert() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("consumer", "demo.FrameworkConsumer", new String[] {"widget"})
        .bean("widget", "org.other.Widget", new String[0])
        .sources(
            "package org.other;\n"
                + "public class Widget {}\n",
            "package demo;\n"
                + "public class FrameworkConsumer {\n"
                + "  public FrameworkConsumer(org.other.Widget widget) {}\n"
                + "}\n")
        .appPackages("demo"));
    JsonNode binding = onlyBinding(envelope);
    assertEquals("widget", binding.path("candidateId").asText());
    assertTrue(candidateRows(envelope, "widget").isEmpty(),
        "an out-of-app-package bean must have no candidates row");
  }

  // ---------------------------------------------------------------------
  // PLAN-269 (CodeRabbit round-1 remediation) cells H23-H35.
  // ---------------------------------------------------------------------

  /** H23: a factory-product constructor is user-invoked, never
   *  Spring-autowired — Rule A abstains it; the product's @Autowired
   *  FIELD (distinct type) still emits. */
  @Test
  void h23FactoryProductConstructorAbstainsFieldEmits() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("config", "demo.Config", new String[0])
        .producer("service", "demo.Service", "config", "service",
            new String[] {"repoA", "repoB"})
        .bean("repoA", "demo.RepoA", new String[0])
        .bean("repoB", "demo.RepoB", new String[0])
        .sources(
            "package demo;\n"
                + "public interface RepoA {}\n",
            "package demo;\n"
                + "public interface RepoB {}\n",
            "package demo;\n"
                + "public class Config {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class Service {\n"
                + "  public Service(RepoA repoA) {}\n"
                + "  @Autowired RepoB repoB;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(1, envelope.path("resolvedBindings").size());
    JsonNode binding = onlyBinding(envelope);
    assertEquals("demo.Service", binding.path("injectionOwner").asText());
    assertEquals("repoB", binding.path("injectionMember").asText());
  }

  /** H24: two members requesting the same type cannot be attributed —
   *  Rule B abstains both; a different-type member still emits. */
  @Test
  void h24TwoSameTypeMembersAbstain() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.Service",
            new String[] {"repoA", "repoB"})
        .bean("repoA", "demo.RepoA", new String[0])
        .bean("repoB", "demo.RepoB", new String[0])
        .sources(
            "package demo;\n"
                + "public interface RepoA {}\n",
            "package demo;\n"
                + "public interface RepoB {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class Service {\n"
                + "  @Autowired RepoA repoA;\n"
                + "  @Autowired void setRepoA(RepoA repoA) {}\n"
                + "  @Autowired RepoB repoB;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(1, envelope.path("resolvedBindings").size());
    assertEquals("repoB", onlyBinding(envelope).path("injectionMember").asText());
  }

  /** H25: a definition-less singleton binding target abstains instead of
   *  failing the capture (the mini's getBeanDefinition throws). */
  @Test
  void h25DefinitionLessSingletonTargetAbstains() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.Service",
            new String[] {"externalRepo", "repoB"})
        .definitionLess("externalRepo", "demo.Repo", new String[0])
        .bean("repoB", "demo.RepoB", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Repo {}\n",
            "package demo;\n"
                + "public interface RepoB {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class Service {\n"
                + "  public Service(Repo repo) {}\n"
                + "  @Autowired RepoB repoB;\n"
                + "}\n")
        .appPackages("demo"));
    // The service and repoB rows exist (externalRepo has no definition,
    // so no candidates row); the definition-less binding abstained, the
    // different-type binding survived.
    assertEquals(2, envelope.path("candidates").size());
    assertEquals(1, envelope.path("resolvedBindings").size());
    assertEquals("repoB", onlyBinding(envelope).path("injectionMember").asText());
  }

  /** H26: a JDK-proxied app service is gated on its SOURCE class (the
   *  definition class), not the proxy class. */
  @Test
  void h26JdkProxiedServiceRecoversSourceIdentity() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .proxied("service", "proxy.$Proxy12", "demo.Service", new String[0])
        .sources(
            "package proxy;\n"
                + "public class $Proxy12 {}\n",
            "package demo;\n"
                + "public class Service {}\n")
        .appPackages("demo"));
    JsonNode row = candidateRow(envelope, "service");
    assertEquals("demo.Service", row.path("candidateType").asText());
  }

  /** H27: a static @Bean product's identity is the PRODUCT, with the
   *  configuration class recovered as declaringType. */
  @Test
  void h27StaticProducerIdentityIsTheProduct() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("config", "demo.Config", new String[0])
        .staticProducer("widget", "demo.Widget", "widget", "demo.Config",
            new String[0])
        .sources(
            "package demo;\n"
                + "public class Config {\n"
                + "  public static Widget widget() { return new Widget(); }\n"
                + "}\n",
            "package demo;\n"
                + "public class Widget {}\n")
        .appPackages("demo"));
    JsonNode row = candidateRow(envelope, "widget");
    assertEquals("producer", row.path("kind").asText());
    assertEquals("demo.Widget", row.path("candidateType").asText());
    assertEquals("demo.Config", row.path("declaringType").asText());
    assertEquals("widget", row.path("producerMethod").asText());
  }

  /** H28: the declaringType walk recovers demo.Config from a class
   *  literally named Config$$EnhancerBySpringCGLIB$$abc. */
  @Test
  void h28EnhancedConfigClassWalksToTheSourceConfig() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("config", "demo.Config$$EnhancerBySpringCGLIB$$abc", new String[0])
        .producer("widget", "demo.Widget", "config", "widget", new String[0])
        .sources(
            "package demo;\n"
                + "public class Config {}\n",
            "package demo;\n"
                + "public class Config$$EnhancerBySpringCGLIB$$abc extends Config {}\n",
            "package demo;\n"
                + "public class Widget {}\n")
        .appPackages("demo"));
    JsonNode row = candidateRow(envelope, "widget");
    assertEquals("demo.Config", row.path("declaringType").asText());
  }

  /** H29a (characterization): an eager SmartFactoryBean's product is
   *  observable — row with the product identity, active. */
  @Test
  void h29aEagerSmartFactoryBeanProductIsActive() throws Exception {
    // CodeRabbit round-12: no inbound edge — the EAGER branch alone must
    // admit the row (H29b owns the edge leg, H59 the edge-less lazy case).
    JsonNode envelope = capture(new Fixture()
        .factoryBean("accountRepository", "repo.support.EagerFactory",
            "demo.AccountRepository", true)
        .sources(
            "package repo.support;\n"
                + "public class EagerFactory implements\n"
                + "    org.springframework.beans.factory.SmartFactoryBean {\n"
                + "  public Object getObject() { return null; }\n"
                + "  public Class<?> getObjectType() { return demo.AccountRepository.class; }\n"
                + "  public boolean isSingleton() { return true; }\n"
                + "  public boolean isEagerInit() { return true; }\n"
                + "}\n",
            "package demo;\n"
                + "public interface AccountRepository {}\n",
            "package demo;\n"
                + "public class AccountService {\n"
                + "  public AccountService(AccountRepository repository) {}\n"
                + "}\n")
        .appPackages("demo"));
    JsonNode row = candidateRow(envelope, "accountRepository");
    assertEquals("demo.AccountRepository", row.path("candidateType").asText());
    assertTrue(row.path("active").asBoolean());
  }

  /** H29b (characterization): the REAL Spring-Data shape — a plain
   *  FactoryBean in a framework package, repository-interface product,
   *  inbound edge from a service — stays observable (demo acceptance). */
  @Test
  void h29bSpringDataShapeWithEdgeStaysObservable() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .factoryBean("accountRepository", "repo.support.JpaFactory",
            "demo.AccountRepository", true)
        .bean("accountService", "demo.AccountService",
            new String[] {"accountRepository"})
        .sources(
            "package repo.support;\n"
                + "public class JpaFactory implements\n"
                + "    org.springframework.beans.factory.FactoryBean {\n"
                + "  public Object getObject() { return null; }\n"
                + "  public Class<?> getObjectType() { return demo.AccountRepository.class; }\n"
                + "  public boolean isSingleton() { return true; }\n"
                + "}\n",
            "package demo;\n"
                + "public interface AccountRepository {}\n",
            "package demo;\n"
                + "public class AccountService {\n"
                + "  public AccountService(AccountRepository repository) {}\n"
                + "}\n")
        .appPackages("demo"));
    JsonNode row = candidateRow(envelope, "accountRepository");
    assertEquals("demo.AccountRepository", row.path("candidateType").asText());
    assertTrue(row.path("active").asBoolean());
    assertEquals("accountRepository",
        onlyBinding(envelope).path("candidateId").asText());
  }

  /** H29c: an absent factory instance leaves the product's scope AND
   *  creation state unobservable (isSingleton() is a factory-instance
   *  method) — the row abstains entirely (CodeRabbit re-review
   *  follow-up: an active:false row would be a synthesized negative for
   *  a possibly-prototype product). */
  @Test
  void h29cAbsentFactoryInstanceAbstains() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .factoryBean("accountRepository", "repo.support.JpaFactory",
            "demo.AccountRepository", false)
        .sources(
            "package repo.support;\n"
                + "public class JpaFactory implements\n"
                + "    org.springframework.beans.factory.FactoryBean {\n"
                + "  public Object getObject() { return null; }\n"
                + "  public Class<?> getObjectType() { return demo.AccountRepository.class; }\n"
                + "  public boolean isSingleton() { return true; }\n"
                + "}\n",
            "package demo;\n"
                + "public interface AccountRepository {}\n")
        .appPackages("demo"));
    assertTrue(candidateRows(envelope, "accountRepository").isEmpty(),
        "an absent factory leaves the product's scope and state unobservable"
            + " — no candidates row");
  }

  /** H29d: a plain FactoryBean product with NO inbound edge is
   *  unobservable — no row. */
  @Test
  void h29dEdgelessFactoryProductAbstains() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .factoryBean("accountRepository", "repo.support.JpaFactory",
            "demo.AccountRepository", true)
        .sources(
            "package repo.support;\n"
                + "public class JpaFactory implements\n"
                + "    org.springframework.beans.factory.FactoryBean {\n"
                + "  public Object getObject() { return null; }\n"
                + "  public Class<?> getObjectType() { return demo.AccountRepository.class; }\n"
                + "  public boolean isSingleton() { return true; }\n"
                + "}\n",
            "package demo;\n"
                + "public interface AccountRepository {}\n")
        .appPackages("demo"));
    assertTrue(candidateRows(envelope, "accountRepository").isEmpty(),
        "an edge-less plain-FactoryBean product must emit no candidates row");
  }

  /** H29f: a FactoryBean whose product was created and came back NULL is
   *  never active or selected (PR-315 review). Spring 5.3.31 caches its
   *  package-private NullBean sentinel under the name while getType keeps
   *  returning the advertised type — the factory singleton, the inbound
   *  edge, and the type lookup all pass, so both passes must require
   *  non-creating evidence of a NON-NULL product before claiming
   *  active/selected. Under proven creation (the edge) the cached
   *  product is a cache read — no re-creation. */
  @Test
  void h29fNullFactoryBeanProductAbstainsBothPasses() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .factoryBeanNullProduct("repo", "repo.support.NullFactory",
            "demo.Repo", true)
        .bean("consumer", "demo.RepoConsumer", new String[] {"repo"})
        .sources(
            "package demo;\n"
                + "public interface Repo {}\n",
            "package repo.support;\n"
                + "public class NullFactory implements\n"
                + "    org.springframework.beans.factory.FactoryBean {\n"
                + "  public Object getObject() { return null; }\n"
                + "  public Class<?> getObjectType() { return demo.Repo.class; }\n"
                + "  public boolean isSingleton() { return true; }\n"
                + "}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class RepoConsumer {\n"
                + "  @Autowired(required = false) Repo repo;\n"
                + "}\n")
        .appPackages("demo"));
    assertTrue(candidateRows(envelope, "repo").isEmpty(),
        "a null FactoryBean product is not an active candidates row");
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "a null product must not receive a selected binding");
  }

  /** H29e: a factory declaring NON-singleton product semantics is the
   *  non-singleton abstention (the definition itself is singleton — the
   *  factory's scope — so only the product check catches it). */
  @Test
  void h29eNonSingletonFactoryProductAbstains() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .factoryBean("accountRepository", "repo.support.PrototypeFactory",
            "demo.AccountRepository", true)
        // CodeRabbit round-10 strengthening: the inbound edge means only
        // the candidate-side product-scope check omits the row.
        .bean("edgeHolder", "demo.EdgeHolder", new String[] {"accountRepository"})
        .sources(
            "package repo.support;\n"
                + "public class PrototypeFactory implements\n"
                + "    org.springframework.beans.factory.FactoryBean {\n"
                + "  public Object getObject() { return null; }\n"
                + "  public Class<?> getObjectType() { return demo.AccountRepository.class; }\n"
                + "  public boolean isSingleton() { return false; }\n"
                + "}\n",
            "package demo;\n"
                + "public interface AccountRepository {}\n",
            "package demo;\n"
                + "public class EdgeHolder {}\n")
        .appPackages("demo"));
    assertTrue(candidateRows(envelope, "accountRepository").isEmpty(),
        "a non-singleton factory product must emit no candidates row even"
            + " with an inbound edge");
  }

  /** H30: a binding to a factory-shaped target with non-singleton product
   *  semantics abstains; the singleton-product leg emits. */
  @Test
  void h30FactoryShapedBindingTargetChecksProductSemantics() throws Exception {
    JsonNode singletonLeg = capture(new Fixture()
        .factoryBean("accountRepository", "repo.support.JpaFactory",
            "demo.AccountRepository", true)
        .bean("accountService", "demo.AccountService",
            new String[] {"accountRepository"})
        .sources(
            "package repo.support;\n"
                + "public class JpaFactory implements\n"
                + "    org.springframework.beans.factory.FactoryBean {\n"
                + "  public Object getObject() { return null; }\n"
                + "  public Class<?> getObjectType() { return demo.AccountRepository.class; }\n"
                + "  public boolean isSingleton() { return true; }\n"
                + "}\n",
            "package demo;\n"
                + "public interface AccountRepository {}\n",
            "package demo;\n"
                + "public class AccountService {\n"
                + "  public AccountService(AccountRepository repository) {}\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("accountRepository",
        onlyBinding(singletonLeg).path("candidateId").asText());

    JsonNode nonSingletonLeg = capture(new Fixture()
        .factoryBean("accountRepository", "repo.support.PrototypeFactory",
            "demo.AccountRepository", true)
        .bean("accountService", "demo.AccountService",
            new String[] {"accountRepository", "repoB"})
        .bean("repoB", "demo.RepoB", new String[0])
        .sources(
            "package repo.support;\n"
                + "public class PrototypeFactory implements\n"
                + "    org.springframework.beans.factory.FactoryBean {\n"
                + "  public Object getObject() { return null; }\n"
                + "  public Class<?> getObjectType() { return demo.AccountRepository.class; }\n"
                + "  public boolean isSingleton() { return false; }\n"
                + "}\n",
            "package demo;\n"
                + "public interface AccountRepository {}\n",
            "package demo;\n"
                + "public interface RepoB {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class AccountService {\n"
                + "  public AccountService(AccountRepository repository) {}\n"
                + "  @Autowired RepoB repoB;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(1, nonSingletonLeg.path("resolvedBindings").size());
    assertEquals("repoB", onlyBinding(nonSingletonLeg).path("injectionMember").asText());
  }

  /** H31: static @Autowired members are skipped (Spring 5.3.31); instance
   *  members still emit. Each member requests a DISTINCT type so the cell
   *  discriminates CR5 itself (with the guards removed, the static field
   *  and static setter would emit — Rule B cannot mask them). */
  @Test
  void h31StaticMembersAbstain() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.StaticService",
            new String[] {"repoA", "repoB", "repoC"})
        .bean("repoA", "demo.RepoA", new String[0])
        .bean("repoB", "demo.RepoB", new String[0])
        .bean("repoC", "demo.RepoC", new String[0])
        .sources(
            "package demo;\n"
                + "public interface RepoA {}\n",
            "package demo;\n"
                + "public interface RepoB {}\n",
            "package demo;\n"
                + "public interface RepoC {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class StaticService {\n"
                + "  @Autowired static RepoA staticRepoA;\n"
                + "  @Autowired static void setStaticRepoB(RepoB repoB) {}\n"
                + "  @Autowired RepoC repoC;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(1, envelope.path("resolvedBindings").size());
    assertEquals("repoC", onlyBinding(envelope).path("injectionMember").asText());
  }

  /** H32: loop 2 reflects the PRODUCT class for factory-method beans —
   *  the config's members are scanned once (for the config bean itself),
   *  never duplicated under the product. */
  @Test
  void h32LoopTwoOwnerIsTheProductNotTheConfig() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("config", "demo.Config", new String[] {"repoB"})
        .producer("widget", "demo.Widget", "config", "widget",
            new String[] {"repoA"})
        .bean("repoA", "demo.RepoA", new String[0])
        .bean("repoB", "demo.RepoB", new String[0])
        .sources(
            "package demo;\n"
                + "public interface RepoA {}\n",
            "package demo;\n"
                + "public interface RepoB {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class Config {\n"
                + "  @Autowired RepoB repoB;\n"
                + "  public Widget widget() { return new Widget(); }\n"
                + "}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class Widget {\n"
                + "  @Autowired RepoA repoA;\n"
                + "}\n")
        .appPackages("demo"));
    List<String> owners = new ArrayList<>();
    java.util.Set<String> ids = new java.util.HashSet<>();
    for (JsonNode binding : envelope.path("resolvedBindings")) {
      owners.add(binding.path("injectionOwner").asText() + "#"
          + binding.path("injectionMember").asText());
      ids.add(binding.path("id").asText());
    }
    assertEquals(List.of("demo.Config#repoB", "demo.Widget#repoA"), owners);
    assertEquals(2, ids.size(), "no duplicate binding digests");
  }

  /** H33a (characterization): a user class legally named A$$B still emits
   *  its normalized identity (the generated-name rule must not abstain
   *  it — the CGLIB markers require the full token). */
  @Test
  void h33aUserNamedDoubleDollarClassEmits() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("weird", "demo.A$$B", new String[0])
        .sources(
            "package demo;\n"
                + "public class A$$B {}\n")
        .appPackages("demo"));
    JsonNode row = candidateRow(envelope, "weird");
    // F4 normalization replaces every '$' with '.', so the row's spelling
    // is demo.A..B — unjoinable to the source demo.A$$B (the pre-existing
    // F4 gap this cell documents); the pin is that the row EMITS at all.
    assertEquals("demo.A..B", row.path("candidateType").asText());
  }

  /** H33b: a nested Outer$Inner @Bean product emits its .-spelled
   *  identity, not the config class. */
  @Test
  void h33bNestedProductIdentityIsDotSpelled() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("config", "demo.Config", new String[0])
        .staticProducer("inner", "demo.Outer$Inner", "inner", "demo.Config",
            new String[0])
        .sources(
            "package demo;\n"
                + "public class Config {\n"
                + "  public static Outer.Inner inner() { return new Outer.Inner(); }\n"
                + "}\n",
            "package demo;\n"
                + "public class Outer {\n"
                + "  public static class Inner {}\n"
                + "}\n")
        .appPackages("demo"));
    JsonNode row = candidateRow(envelope, "inner");
    assertEquals("demo.Outer.Inner", row.path("candidateType").asText());
  }

  /** H33c: a declaring class whose walk reaches java.lang.Object omits
   *  declaringType rather than serializing a generated name. */
  @Test
  void h33cObjectWalkOmitsDeclaringType() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("enh", "demo.Widget$$EnhancerBySpringCGLIB$$xyz", new String[0])
        .producer("product", "demo.Product", "enh", "make", new String[0])
        .sources(
            "package demo;\n"
                + "public class Widget$$EnhancerBySpringCGLIB$$xyz {}\n",
            "package demo;\n"
                + "public class Product {}\n")
        .appPackages("demo"));
    JsonNode row = candidateRow(envelope, "product");
    assertTrue(row.path("declaringType").isMissingNode()
        || row.path("declaringType").isNull(),
        "no declaringType when the walk finds no non-generated ancestor");
  }

  /** H36: Spring 5.3 uses generic type arguments as autowiring qualifiers —
   *  a `Repo<User>` member does NOT match a bean implementing
   *  `Repo<Order>`, even when the erased raw types match and a
   *  (here @DependsOn-provided) edge exists. The harness must abstain
   *  rather than emit a selected binding Spring never made. */
  @Test
  void h36GenericArgumentsAreQualifiersMismatchAbstains() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.GenericMismatchService",
            new String[] {"orderRepo"})
        .bean("orderRepo", "demo.OrderRepo", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public class Order {}\n",
            "package demo;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "public class OrderRepo implements Repo<Order> {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class GenericMismatchService {\n"
                + "  @Autowired(required = false) Repo<User> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "a generic-argument mismatch must not emit a selected binding");
  }

  /** H36b: the positive control — matching generic arguments still emit
   *  (the erased injectionType spelling is unchanged, H9's rule). */
  @Test
  void h36bMatchingGenericArgumentsEmit() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.GenericMatchService",
            new String[] {"userRepo"})
        .bean("userRepo", "demo.UserRepo", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "public class UserRepo implements Repo<User> {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class GenericMatchService {\n"
                + "  @Autowired Repo<User> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    JsonNode binding = onlyBinding(envelope);
    assertEquals("demo.Repo", binding.path("injectionType").asText());
    assertEquals("userRepo", binding.path("candidateId").asText());
  }

  /** H37: bounded wildcard arguments are constraints, not holes — Spring
   *  checks `? extends User` bounds, so a `Repo<Order>` bean (Order
   *  unrelated to User) must not bind an optional `Repo<? extends User>`
   *  member even when an edge exists. */
  @Test
  void h37BoundedWildcardMismatchAbstains() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.WildcardService",
            new String[] {"orderRepo"})
        .bean("orderRepo", "demo.OrderRepo", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public class Order {}\n",
            "package demo;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "public class OrderRepo implements Repo<Order> {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class WildcardService {\n"
                + "  @Autowired(required = false) Repo<? extends User> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "a bounded-wildcard mismatch must not emit a selected binding");
  }

  /** H37b: the positive control — `Repo<User>` satisfies `Repo<? extends
   *  User>` and still emits. */
  @Test
  void h37bBoundedWildcardMatchEmits() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.WildcardService",
            new String[] {"userRepo"})
        .bean("userRepo", "demo.UserRepo", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "public class UserRepo implements Repo<User> {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class WildcardService {\n"
                + "  @Autowired(required = false) Repo<? extends User> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("userRepo", onlyBinding(envelope).path("candidateId").asText());
  }

  /** H38: Spring matches concrete generic arguments INVARIANTLY — a
   *  `Repo<Child>` bean does not satisfy a `Repo<Parent>` member even
   *  though Child extends Parent. */
  @Test
  void h38ConcreteArgumentsMatchInvariantly() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.InvarianceService",
            new String[] {"childRepo"})
        .bean("childRepo", "demo.ChildRepo", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public class Parent {}\n",
            "package demo;\n"
                + "public class Child extends Parent {}\n",
            "package demo;\n"
                + "public class ChildRepo implements Repo<Child> {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class InvarianceService {\n"
                + "  @Autowired(required = false) Repo<Parent> parentRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "a covariant (non-invariant) concrete argument mismatch must not emit");
  }

  /** H39: type variables are substituted through NESTED generic arguments —
   *  `OrderRepo extends Base<Order>` with `Base<T> implements Repo<List<T>>`
   *  resolves to `Repo<List<Order>>`, not an unresolved `T`. */
  @Test
  void h39NestedTypeVariablesAreSubstituted() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.NestedService",
            new String[] {"orderRepo"})
        .bean("orderRepo", "demo.OrderRepo", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class Order {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class Base<T> implements Repo<List<T>> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class OrderRepo extends Base<Order> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class NestedService {\n"
                + "  @Autowired(required = false) Repo<List<User>> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "an unsubstituted nested type variable must not admit a mismatch");
  }

  /** H40: Spring resolves a factory-method bean's generic identity from the
   *  DECLARED return type — `@Bean Repo<Order> orderRepo()` returning
   *  `GenericRepo<Order>` does not satisfy a `Repo<User>` member even
   *  though the runtime class alone leaves `T` unresolved. */
  @Test
  void h40FactoryMethodReturnTypeResolvesGenerics() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("config", "demo.Config", new String[0])
        .staticProducer("orderRepoBean", "demo.GenericRepo", "orderRepoBean",
            "demo.Config", new String[0])
        .bean("service", "demo.FactoryGenericService",
            new String[] {"orderRepoBean"})
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public class Order {}\n",
            "package demo;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "public class GenericRepo<T> implements Repo<T> {}\n",
            "package demo;\n"
                + "public class Config {\n"
                + "  public static Repo<Order> orderRepoBean() { return new GenericRepo<Order>(); }\n"
                + "}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class FactoryGenericService {\n"
                + "  @Autowired(required = false) Repo<User> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "the declared factory-method return type must resolve the generic"
            + " identity the runtime class cannot");
  }

  /** H40b: the positive control — a factory method declared as
   *  `Repo<User>` keeps a `Repo<User>` member eligible. */
  @Test
  void h40bFactoryMethodReturnTypeMatchEmits() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("config", "demo.Config", new String[0])
        .staticProducer("userRepoBean", "demo.GenericRepo", "userRepoBean",
            "demo.Config", new String[0])
        .bean("service", "demo.FactoryGenericService",
            new String[] {"userRepoBean"})
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "public class GenericRepo<T> implements Repo<T> {}\n",
            "package demo;\n"
                + "public class Config {\n"
                + "  public static Repo<User> userRepoBean() { return new GenericRepo<User>(); }\n"
                + "}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class FactoryGenericService {\n"
                + "  @Autowired Repo<User> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("userRepoBean", onlyBinding(envelope).path("candidateId").asText());
  }

  /** H41: the harness must use NON-INITIALIZING type lookups — the one-arg
   *  `getType` / one-arg `getBeanNamesForType` can initialize a lazy
   *  SmartFactoryBean, letting the capture observe a factory its own
   *  lookup created. The mini factory's one-arg forms set the
   *  TYPE_LOOKUP_INITIALIZED flag; a capture must leave it unset. */
  @Test
  void h41TypeLookupsNeverInitialize() throws Exception {
    CaptureRun run = compileAndBoot(new Fixture()
        .factoryBean("accountRepository", "repo.support.EagerFactory",
            "demo.AccountRepository", true)
        .bean("accountService", "demo.AccountService",
            new String[] {"accountRepository"})
        .sources(
            "package repo.support;\n"
                + "public class EagerFactory implements\n"
                + "    org.springframework.beans.factory.SmartFactoryBean {\n"
                + "  public Object getObject() { return null; }\n"
                + "  public Class<?> getObjectType() { return demo.AccountRepository.class; }\n"
                + "  public boolean isSingleton() { return true; }\n"
                + "  public boolean isEagerInit() { return true; }\n"
                + "}\n",
            "package demo;\n"
                + "public interface AccountRepository {}\n",
            "package demo;\n"
                + "public class AccountService {\n"
                + "  public AccountService(AccountRepository repository) {}\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, run.exitCode(), "capture must succeed");
    assertFalse(run.typeLookupInitialized(),
        "the harness must use non-initializing type lookups (the mini's"
            + " one-arg forms model Spring's initializing variants)");
    // The binding check confirms the capture reached the name lookups;
    // the flag check confirms neither lookup permitted initialization
    // (CodeRabbit round-5 strengthening).
    JsonNode envelope = JSON.readTree(Files.readString(run.outputFile()));
    assertEquals("accountRepository",
        onlyBinding(envelope).path("candidateId").asText());
  }

  /** H42: a non-static inner class whose constructor has a generic
   *  signature has MORE raw parameters than generic ones (the implicit
   *  outer instance is omitted from the generic array) — the mismatch
   *  must skip the constructor points, not abort the whole capture. */
  @Test
  void h42InnerClassGenericConstructorSkipsNotCrashes() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("outerInstance", "demo.Outer", new String[0])
        .bean("inner", "demo.Outer$Inner", new String[] {"outerInstance"})
        .bean("sibling", "demo.Sibling", new String[] {"accountRepository"})
        .bean("accountRepository", "demo.AccountRepository", new String[0])
        .sources(
            "package demo;\n"
                + "import java.util.List;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public class Outer implements Repo<String> {\n"
                + "  public class Inner {\n"
                + "    public Inner(Repo<String> repo) {}\n"
                + "  }\n"
                + "}\n",
            "package demo;\n"
                + "public interface AccountRepository {}\n",
            "package demo;\n"
                + "public class Sibling {\n"
                + "  public Sibling(AccountRepository repository) {}\n"
                + "}\n")
        .appPackages("demo"));
    // Outer implements Repo<String> and the inner bean has an edge to the
    // registered Outer singleton, so a positional mispairing of the shorter
    // generic array (Outer paired with Repo<String>) would PASS Rule E and
    // emit a spurious binding — the skip must hold, and the sibling's
    // binding must survive (CodeRabbit round-5/6 strengthening).
    assertEquals(1, envelope.path("resolvedBindings").size());
    assertEquals("demo.Sibling", onlyBinding(envelope).path("injectionOwner").asText());
  }

  /** H43: factory methods WITH parameters resolve their declared generic
   *  return type too — `Repo<Order> orderRepoBean(Dependency dep)` does
   *  not satisfy a `Repo<User>` member. */
  @Test
  void h43FactoryMethodWithParametersResolvesGenerics() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("config", "demo.Config", new String[0])
        .staticProducer("orderRepoBean", "demo.GenericRepo", "orderRepoBean",
            "demo.Config", new String[0])
        .bean("service", "demo.FactoryParamService",
            new String[] {"orderRepoBean"})
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public class Order {}\n",
            "package demo;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "public class Dependency {}\n",
            "package demo;\n"
                + "public class GenericRepo<T> implements Repo<T> {}\n",
            "package demo;\n"
                + "public class Config {\n"
                + "  public static Repo<Order> orderRepoBean(Dependency dep)\n"
                + "      { return new GenericRepo<Order>(); }\n"
                + "}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class FactoryParamService {\n"
                + "  @Autowired(required = false) Repo<User> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "a parameterized factory method's declared return type must still"
            + " resolve the generic identity");
  }

  /** H43b: the matching control for a parameterized factory method. */
  @Test
  void h43bFactoryMethodWithParametersMatchEmits() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("config", "demo.Config", new String[0])
        .staticProducer("userRepoBean", "demo.GenericRepo", "userRepoBean",
            "demo.Config", new String[0])
        .bean("service", "demo.FactoryParamService",
            new String[] {"userRepoBean"})
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "public class Dependency {}\n",
            "package demo;\n"
                + "public class GenericRepo<T> implements Repo<T> {}\n",
            "package demo;\n"
                + "public class Config {\n"
                + "  public static Repo<User> userRepoBean(Dependency dep)\n"
                + "      { return new GenericRepo<User>(); }\n"
                + "}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class FactoryParamService {\n"
                + "  @Autowired Repo<User> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("userRepoBean", onlyBinding(envelope).path("candidateId").asText());
  }

  /** H43c: overloaded factory methods with DISAGREEING return types are
   *  ambiguous — which method produced the bean is unobservable, so the
   *  binding abstains. The member requests `Repo<? extends Parent>` so
   *  EITHER overload alone would be compatible: the zero-binding
   *  assertion detects selection of either one (CodeRabbit round-5
   *  strengthening). */
  @Test
  void h43cOverloadedFactoryMethodsAbstain() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("config", "demo.Config", new String[0])
        .staticProducer("overloadedBean", "demo.GenericRepo", "overloadedBean",
            "demo.Config", new String[0])
        .bean("service", "demo.OverloadService",
            new String[] {"overloadedBean"})
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public class Parent {}\n",
            "package demo;\n"
                + "public class Child extends Parent {}\n",
            "package demo;\n"
                + "public class DependencyA {}\n",
            "package demo;\n"
                + "public class DependencyB {}\n",
            "package demo;\n"
                + "public class GenericRepo<T> implements Repo<T> {}\n",
            "package demo;\n"
                + "public class Config {\n"
                + "  public static Repo<Parent> overloadedBean(DependencyA a)\n"
                + "      { return new GenericRepo<Parent>(); }\n"
                + "  public static Repo<Child> overloadedBean(DependencyB b)\n"
                + "      { return new GenericRepo<Child>(); }\n"
                + "}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class OverloadService {\n"
                + "  @Autowired(required = false) Repo<? extends Parent> repo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "an ambiguous factory-method overload must abstain");
  }

  /** H44: nested generic raws match EXACTLY (probed against Spring
   *  5.3.31's ResolvableType: Repo<List<User>> does not accept
   *  Repo<ArrayList<User>>) — an assignable-but-unequal nested raw is a
   *  mismatch. */
  @Test
  void h44NestedRawTypesMatchExactly() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.NestedRawService",
            new String[] {"arrayListRepo"})
        .bean("arrayListRepo", "demo.ArrayListRepo", new String[0])
        .sources(
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.ArrayList;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.ArrayList;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.ArrayList;\n"
                + "public class ArrayListRepo implements Repo<ArrayList<User>> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.ArrayList;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class NestedRawService {\n"
                + "  @Autowired(required = false) Repo<List<User>> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "an assignable-but-unequal nested raw type must not emit");
  }

  /** H44b: the positive control — an equal nested type still emits. */
  @Test
  void h44bEqualNestedTypeEmits() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.NestedRawService",
            new String[] {"listRepo"})
        .bean("listRepo", "demo.ListRepo", new String[0])
        .sources(
            "package demo;\n"
                + "import java.util.List;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class ListRepo implements Repo<List<User>> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class NestedRawService {\n"
                + "  @Autowired Repo<List<User>> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("listRepo", onlyBinding(envelope).path("candidateId").asText());
  }

  /** H45: the declared factory return type resolves THROUGH its generic
   *  supertypes — `@Bean Narrow<Order>` (Narrow<T> extends Repo<T>) rejects
   *  a `Repo<User>` member (probed against Spring 5.3.31's isTypeMatch). */
  @Test
  void h45DeclaredReturnResolvesThroughSupertypes() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("config", "demo.Config", new String[0])
        .staticProducer("repoBean", "demo.GenericRepo", "repoBean",
            "demo.Config", new String[0])
        .bean("service", "demo.NarrowService",
            new String[] {"repoBean"})
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public class Order {}\n",
            "package demo;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "public class GenericRepo<T> implements Repo<T> {}\n",
            "package demo;\n"
                + "public class Narrow<T> extends RepoHolder<T> {}\n",
            "package demo;\n"
                + "public abstract class RepoHolder<T> implements Repo<T> {}\n",
            "package demo;\n"
                + "public class Config {\n"
                + "  public static Narrow<Order> repoBean() { return new Narrow<Order>(); }\n"
                + "}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class NarrowService {\n"
                + "  @Autowired(required = false) Repo<User> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "Narrow<Order> resolves to Repo<Order> and must not satisfy Repo<User>");
  }

  /** H45b: the matching control — Narrow<Order> satisfies Repo<Order>. */
  @Test
  void h45bDeclaredReturnMatchEmits() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("config", "demo.Config", new String[0])
        .staticProducer("repoBean", "demo.GenericRepo", "repoBean",
            "demo.Config", new String[0])
        .bean("service", "demo.NarrowService",
            new String[] {"repoBean"})
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public class Order {}\n",
            "package demo;\n"
                + "public class GenericRepo<T> implements Repo<T> {}\n",
            "package demo;\n"
                + "public class Narrow<T> extends RepoHolder<T> {}\n",
            "package demo;\n"
                + "public abstract class RepoHolder<T> implements Repo<T> {}\n",
            "package demo;\n"
                + "public class Config {\n"
                + "  public static Narrow<Order> repoBean() { return new Narrow<Order>(); }\n"
                + "}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class NarrowService {\n"
                + "  @Autowired Repo<Order> orderRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("repoBean", onlyBinding(envelope).path("candidateId").asText());
  }

  /** H46: mixed-form overloads (a parameterized return and a concrete-class
   *  return) are ambiguous — the concrete return cannot be excluded as the
   *  producing method, so the binding abstains. */
  @Test
  void h46MixedFormOverloadsAbstain() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("config", "demo.Config", new String[0])
        .staticProducer("repoBean", "demo.UserRepo", "repoBean",
            "demo.Config", new String[0])
        .bean("service", "demo.MixedOverloadService",
            new String[] {"repoBean"})
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "public class DependencyA {}\n",
            "package demo;\n"
                + "public class DependencyB {}\n",
            "package demo;\n"
                + "public class GenericRepo<T> implements Repo<T> {}\n",
            "package demo;\n"
                + "public class UserRepo implements Repo<User> {}\n",
            "package demo;\n"
                + "public class Config {\n"
                + "  public static Repo<User> repoBean(DependencyA a)\n"
                + "      { return new GenericRepo<User>(); }\n"
                + "  public static UserRepo repoBean(DependencyB b)\n"
                + "      { return new UserRepo(); }\n"
                + "}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class MixedOverloadService {\n"
                + "  @Autowired(required = false) Repo<User> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "a mixed-form factory-method overload must abstain");
  }

  /** H48: generic arrays compare structurally (probed: Spring rejects
   *  Repo<List<Order>[]> for a Repo<List<User>[]> member). */
  @Test
  void h48GenericArraysCompareComponentTypes() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.ArrayService",
            new String[] {"listOrderArrayRepo"})
        .bean("listOrderArrayRepo", "demo.ListOrderArrayRepo", new String[0])
        .sources(
            "package demo;\n"
                + "import java.util.List;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class Order {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class ListOrderArrayRepo implements Repo<List<Order>[]> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class ArrayService {\n"
                + "  @Autowired(required = false) Repo<List<User>[]> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "a generic-array component mismatch must not emit");
  }

  /** H48b: the equal generic-array control emits. */
  @Test
  void h48bEqualGenericArrayEmits() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.ArrayService",
            new String[] {"listUserArrayRepo"})
        .bean("listUserArrayRepo", "demo.ListUserArrayRepo", new String[0])
        .sources(
            "package demo;\n"
                + "import java.util.List;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class ListUserArrayRepo implements Repo<List<User>[]> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class ArrayService {\n"
                + "  @Autowired Repo<List<User>[]> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("listUserArrayRepo", onlyBinding(envelope).path("candidateId").asText());
  }

  /** H49: class-ARRAY arguments match covariantly (probed: Spring injects
   *  Repo<Integer[]> into a Repo<Number[]> member; String[] is rejected). */
  @Test
  void h49ClassArraysMatchCovariantly() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.NumberArrayService",
            new String[] {"integerArrayRepo"})
        .bean("integerArrayRepo", "demo.IntegerArrayRepo", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public class IntegerArrayRepo implements Repo<Integer[]> {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class NumberArrayService {\n"
                + "  @Autowired(required = false) Repo<Number[]> numberRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("integerArrayRepo", onlyBinding(envelope).path("candidateId").asText());
  }

  /** H49b: the mismatch control — Repo<String[]> does not satisfy
   *  Repo<Number[]>. */
  @Test
  void h49bClassArrayMismatchAbstains() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.NumberArrayService",
            new String[] {"stringArrayRepo"})
        .bean("stringArrayRepo", "demo.StringArrayRepo", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public class StringArrayRepo implements Repo<String[]> {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class NumberArrayService {\n"
                + "  @Autowired(required = false) Repo<Number[]> numberRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size());
  }

  /** H50: resolved-but-different argument FORMS are a mismatch (probed:
   *  Spring rejects a Repo<String> bean for a Repo<List<User>> member). */
  @Test
  void h50DifferentArgumentFormsMismatch() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.FormService",
            new String[] {"stringRepo"})
        .bean("stringRepo", "demo.StringRepo", new String[0])
        .sources(
            "package demo;\n"
                + "import java.util.List;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class StringRepo implements Repo<String> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class FormService {\n"
                + "  @Autowired(required = false) Repo<List<User>> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "a resolved-but-different argument form must not emit");
  }

  /** H51: a CANDIDATE-side wildcard does not prove a concrete binding —
   *  a `Repo<? extends User>` factory return must not bind a `Repo<User>`
   *  member (CodeRabbit round-6 probe: Spring left the field unset);
   *  the wildcard on the INJECTION point keeps its bounds-checked support
   *  (H37/H37b). */
  @Test
  void h51CandidateWildcardDoesNotProveConcreteBinding() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("config", "demo.Config", new String[0])
        .staticProducer("repoBean", "demo.GenericRepo", "repoBean",
            "demo.Config", new String[0])
        .bean("service", "demo.CandidateWildcardService",
            new String[] {"repoBean"})
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "public class GenericRepo<T> implements Repo<T> {}\n",
            "package demo;\n"
                + "public class Config {\n"
                + "  public static Repo<? extends User> repoBean()\n"
                + "      { return new GenericRepo<User>(); }\n"
                + "}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class CandidateWildcardService {\n"
                + "  @Autowired(required = false) Repo<User> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "a candidate wildcard must not prove a concrete binding");
  }

  /** H52: the producer row's identity is the DECLARED factory-method return
   *  type (`@Bean Gateway gateway()` returning a StripeGateway emits
   *  candidateType=demo.Gateway — the source producer's type), while the
   *  runtime product class stays the member-discovery target. */
  @Test
  void h52ProducerIdentityIsTheDeclaredReturnType() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("config", "demo.Config", new String[0])
        .producer("gateway", "demo.StripeGateway", "config", "gateway")
        .bean("service", "demo.GatewayService",
            new String[] {"gateway"})
        .sources(
            "package demo;\n"
                + "public interface Gateway {}\n",
            "package demo;\n"
                + "public class StripeGateway implements Gateway {}\n",
            "package demo;\n"
                + "public class Config {\n"
                + "  public static Gateway gateway() { return new StripeGateway(); }\n"
                + "}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class GatewayService {\n"
                + "  @Autowired(required = false) Gateway gateway;\n"
                + "}\n")
        .appPackages("demo"));
    JsonNode row = candidateRow(envelope, "gateway");
    assertEquals("producer", row.path("kind").asText());
    assertEquals("demo.Gateway", row.path("candidateType").asText());
    assertEquals("demo.Config", row.path("declaringType").asText());
    // The member is resolved against the declared type: the erased lookup
    // of the runtime class still admits the bean through the interface.
    assertEquals("gateway", onlyBinding(envelope).path("candidateId").asText());
  }

  /** H53: an enhanced @Configuration bean (its definition class replaced by
   *  the CGLIB subclass) recovers its SOURCE ancestor — the candidate row
   *  and the bindings owned by the configuration bean survive. */
  @Test
  void h53EnhancedConfigurationBeanRecoversSourceClass() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("config", "demo.Config$$EnhancerBySpringCGLIB$$abc",
            new String[] {"repoB"})
        .producer("widget", "demo.Widget", "config", "widget",
            new String[] {"repoA"})
        .bean("repoA", "demo.RepoA", new String[0])
        .bean("repoB", "demo.RepoB", new String[0])
        .sources(
            "package demo;\n"
                + "public interface RepoA {}\n",
            "package demo;\n"
                + "public interface RepoB {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class Config {\n"
                + "  @Autowired RepoB repoB;\n"
                + "}\n",
            "package demo;\n"
                + "public class Config$$EnhancerBySpringCGLIB$$abc extends Config {\n"
                + "  public Widget widget() { return new Widget(); }\n"
                + "}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class Widget {\n"
                + "  @Autowired RepoA repoA;\n"
                + "}\n")
        .appPackages("demo"));
    JsonNode configRow = candidateRow(envelope, "config");
    assertEquals("demo.Config", configRow.path("candidateType").asText(),
        "the enhanced configuration bean recovers its source identity");
    assertEquals(2, envelope.path("resolvedBindings").size(),
        "the config bean's own binding and the product's both emit");
  }

  /** H41b: the generic path's type lookups stay non-initializing too — a
   *  parameterized member with a concrete implementation (a path that
   *  reaches Rule E's lookups) must emit its binding with the flag unset
   *  (CodeRabbit round-6 strengthening). */
  @Test
  void h41bGenericPathTypeLookupsNeverInitialize() throws Exception {
    CaptureRun run = compileAndBoot(new Fixture()
        .bean("userRepo", "demo.UserRepo", new String[0])
        .bean("service", "demo.GenericLookupService", new String[] {"userRepo"})
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "public class UserRepo implements Repo<User> {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class GenericLookupService {\n"
                + "  @Autowired Repo<User> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, run.exitCode(), "capture must succeed");
    assertFalse(run.typeLookupInitialized(),
        "the generic path's type lookups must also be non-initializing");
    JsonNode envelope = JSON.readTree(Files.readString(run.outputFile()));
    assertEquals("userRepo", onlyBinding(envelope).path("candidateId").asText());
  }

  /** H54: a producer declared to return a CONCRETE repository
   *  implementation keeps the declared return type as candidateType — the
   *  repository-interface selection rewrites only component-scanned beans;
   *  rewriting a concrete producer return would break the source join
   *  (CodeRabbit round-7). */
  @Test
  void h54ConcreteRepositoryProducerKeepsDeclaredReturn() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("config", "demo.Config", new String[0])
        .staticProducer("accountRepository", "demo.JpaAccountRepository",
            "accountRepository", "demo.Config", new String[0])
        .bean("service", "demo.AccountService",
            new String[] {"accountRepository"})
        .sources(
            "package demo;\n"
                + "public interface AccountRepository extends\n"
                + "    org.springframework.data.repository.Repository {}\n",
            "package demo;\n"
                + "public class JpaAccountRepository implements AccountRepository {}\n",
            "package demo;\n"
                + "public class Config {\n"
                + "  public static JpaAccountRepository accountRepository()\n"
                + "      { return new JpaAccountRepository(); }\n"
                + "}\n",
            "package demo;\n"
                + "public class AccountService {\n"
                + "  public AccountService(AccountRepository repository) {}\n"
                + "}\n")
        .appPackages("demo"));
    JsonNode row = candidateRow(envelope, "accountRepository");
    assertEquals("producer", row.path("kind").asText());
    assertEquals("demo.JpaAccountRepository", row.path("candidateType").asText(),
        "the declared concrete return type is the producer identity — the"
            + " repository-interface selection must not rewrite it");
  }

  /** H55: a relative --output path (no parent directory in the input
   *  spelling) must not break the atomic write — the parent resolves from
   *  the absolute path (CodeRabbit round-7). */
  @Test
  void h55RelativeOutputPathWritesAtomically() throws Exception {
    // CodeRabbit round-10 strengthening: a UNIQUE per-run name — the cell
    // never deletes or clobbers a pre-existing working-directory file.
    Path relative = Path.of("bindings-relative-" + java.util.UUID.randomUUID()
        + "-capture-test.json");
    CaptureRun run = compileAndBoot(new Fixture()
        .bean("accountService", "demo.AccountService", new String[] {"accountRepository"})
        .bean("accountRepository", "demo.AccountRepository", new String[0])
        .sources(
            "package demo;\n"
                + "public interface AccountRepository {}\n",
            "package demo;\n"
                + "public class AccountService {\n"
                + "  public AccountService(AccountRepository repository) {}\n"
                + "}\n")
        .appPackages("demo")
        .outputOverride(relative.toString()));
    try {
      assertEquals(0, run.exitCode(), "a relative output path must capture");
      assertTrue(Files.exists(relative));
    } finally {
      Files.deleteIfExists(relative);
    }
  }

  /** H56: the package gate applies to the DECLARED producer identity — a
   *  producer declared as `vendor.Gateway gateway()` returning a
   *  `demo.StripeGateway` is OUTSIDE `--app-packages=demo` and emits no
   *  row (PLAN-258 D2: the gate uses the factory method return type). */
  @Test
  void h56PackageGateUsesTheDeclaredProducerIdentity() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("config", "demo.Config", new String[0])
        .producer("gateway", "demo.StripeGateway", "config", "gateway")
        .sources(
            "package vendor;\n"
                + "public interface Gateway {}\n",
            "package demo;\n"
                + "public class StripeGateway implements vendor.Gateway {}\n",
            "package demo;\n"
                + "public class Config {\n"
                + "  public static vendor.Gateway gateway() { return new StripeGateway(); }\n"
                + "}\n")
        .appPackages("demo"));
    assertTrue(candidateRows(envelope, "gateway").isEmpty(),
        "a declared identity outside the app packages must emit no row");
  }

  /** H56b: the reverse — a producer declared as `demo.Gateway` returning a
   *  vendor runtime class stays INSIDE the gate and emits its declared
   *  identity (the runtime-class gate would have dropped it). */
  @Test
  void h56bDeclaredInsideRuntimeOutsideEmits() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("config", "demo.Config", new String[0])
        .staticProducer("gateway", "vendor.StripeGateway", "gateway",
            "demo.Config", new String[0])
        .bean("service", "demo.GatewayService",
            new String[] {"gateway"})
        .sources(
            "package demo;\n"
                + "public interface Gateway {}\n",
            "package vendor;\n"
                + "public class StripeGateway implements demo.Gateway {}\n",
            "package demo;\n"
                + "public class Config {\n"
                + "  public static Gateway gateway() { return new vendor.StripeGateway(); }\n"
                + "}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class GatewayService {\n"
                + "  @Autowired(required = false) Gateway gateway;\n"
                + "}\n")
        .appPackages("demo"));
    JsonNode row = candidateRow(envelope, "gateway");
    assertEquals("producer", row.path("kind").asText());
    assertEquals("demo.Gateway", row.path("candidateType").asText());
    // Member discovery stays on the runtime class path; the erased lookup
    // of the declared interface admits the binding.
    assertEquals("gateway", onlyBinding(envelope).path("candidateId").asText());
  }

  /** H57: a CGLIB-ENHANCED runtime product abstains even when the declared
   *  return type is resolvable — the row is not emitted and the generated
   *  class is never reflected for bindings (the CR2 residual, restored
   *  after the round-9 gate refactor). */
  @Test
  void h57EnhancedRuntimeProductAbstains() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("config", "demo.Config", new String[0])
        .staticProducer("widget", "demo.Widget$$EnhancerBySpringCGLIB$$x",
            "widget", "demo.Config", new String[0])
        .bean("sibling", "demo.Sibling", new String[] {"accountRepository"})
        .bean("accountRepository", "demo.AccountRepository", new String[0])
        .sources(
            "package demo;\n"
                + "public class Widget {}\n",
            "package demo;\n"
                + "public class Widget$$EnhancerBySpringCGLIB$$x extends Widget {}\n",
            "package demo;\n"
                + "public class Config {\n"
                + "  public static Widget widget() { return new Widget$$EnhancerBySpringCGLIB$$x(); }\n"
                + "}\n",
            "package demo;\n"
                + "public interface AccountRepository {}\n",
            "package demo;\n"
                + "public class Sibling {\n"
                + "  public Sibling(AccountRepository repository) {}\n"
                + "}\n")
        .appPackages("demo"));
    assertTrue(candidateRows(envelope, "widget").isEmpty(),
        "a generated runtime product abstains even behind a resolvable"
            + " declared return type");
    assertEquals(1, envelope.path("resolvedBindings").size());
    assertEquals("demo.Sibling", onlyBinding(envelope).path("injectionOwner").asText());
  }

  /** H58: a @Bean method that RETURNS a FactoryBean instance makes the
   *  bean factory-produced — the declared return (the FactoryBean class)
   *  is never the candidate identity, and a non-singleton product abstains
   *  (CodeRabbit round-10 probe). */
  @Test
  void h58FactoryBeanReturningProducerAbstains() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("config", "demo.Config", new String[0])
        .factoryBeanProducer("widget", "demo.Widget", "widget",
            "demo.Config", "demo.DemoFactory",
            new String[] {"widget"}, true)
        .bean("sibling", "demo.Sibling", new String[] {"accountRepository"})
        .bean("accountRepository", "demo.AccountRepository", new String[0])
        .sources(
            "package demo;\n"
                + "public class Widget {}\n",
            "package demo;\n"
                + "public class DemoFactory implements\n"
                + "    org.springframework.beans.factory.FactoryBean {\n"
                + "  public Object getObject() { return null; }\n"
                + "  public Class<?> getObjectType() { return Widget.class; }\n"
                + "  public boolean isSingleton() { return false; }\n"
                + "}\n",
            "package demo;\n"
                + "public class Config {\n"
                + "  public static DemoFactory widget() { return new DemoFactory(); }\n"
                + "}\n",
            "package demo;\n"
                + "public interface AccountRepository {}\n",
            "package demo;\n"
                + "public class Sibling {\n"
                + "  public Sibling(AccountRepository repository) {}\n"
                + "}\n")
        .appPackages("demo"));
    assertTrue(candidateRows(envelope, "widget").isEmpty(),
        "a FactoryBean-returned producer with a non-singleton product must"
            + " abstain");
    assertEquals(1, envelope.path("resolvedBindings").size());
    assertEquals("demo.Sibling", onlyBinding(envelope).path("injectionOwner").asText());
  }

  /** H58b: the positive control — a singleton-product FactoryBean
   *  producer with an inbound edge emits the PRODUCT identity. */
  @Test
  void h58bFactoryBeanReturningProducerEmitsProductIdentity() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("config", "demo.Config", new String[0])
        .factoryBeanProducer("widget", "demo.Widget", "widget",
            "demo.Config", "demo.SingletonDemoFactory",
            new String[] {"widget"}, true)
        .sources(
            "package demo;\n"
                + "public class Widget {}\n",
            "package demo;\n"
                + "public class SingletonDemoFactory implements\n"
                + "    org.springframework.beans.factory.FactoryBean {\n"
                + "  public Object getObject() { return null; }\n"
                + "  public Class<?> getObjectType() { return Widget.class; }\n"
                + "  public boolean isSingleton() { return true; }\n"
                + "}\n",
            "package demo;\n"
                + "public class Config {\n"
                + "  public static SingletonDemoFactory widget()\n"
                + "      { return new SingletonDemoFactory(); }\n"
                + "}\n")
        .appPackages("demo"));
    JsonNode row = candidateRow(envelope, "widget");
    // CodeRabbit round-12: the row carries the DECLARED return type — the
    // identity the adapter's source producer candidate records — so the
    // join fires. The product type never joins a source candidate.
    assertEquals("demo.SingletonDemoFactory", row.path("candidateType").asText(),
        "the declared return type is the joinable producer identity");
    assertTrue(row.path("active").asBoolean(),
        "the CR3 product-activeness semantics still gate the row");
  }

  /** H59: a LAZY definition never earns the eager flag — a lazy
   *  SmartFactoryBean reporting isEagerInit()==true with a created factory
   *  but no product creation and no inbound edge abstains (CodeRabbit
   *  round-10 probe). */
  @Test
  void h59LazyEagerFactoryAbstains() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .lazyFactoryBean("accountRepository", "repo.support.LazyEagerFactory",
            "demo.AccountRepository")
        .sources(
            "package repo.support;\n"
                + "public class LazyEagerFactory implements\n"
                + "    org.springframework.beans.factory.SmartFactoryBean {\n"
                + "  public Object getObject() { return null; }\n"
                + "  public Class<?> getObjectType() { return demo.AccountRepository.class; }\n"
                + "  public boolean isSingleton() { return true; }\n"
                + "  public boolean isEagerInit() { return true; }\n"
                + "}\n",
            "package demo;\n"
                + "public interface AccountRepository {}\n")
        .appPackages("demo"));
    assertTrue(candidateRows(envelope, "accountRepository").isEmpty(),
        "a lazy definition never earns the eager flag — with no inbound"
            + " edge the product state is unobservable");
  }

  /** H60: when the class has a public no-arg constructor and the chosen
   *  constructor is the @Autowired (skippable) one, the constructor that
   *  ran is UNIDENTIFIABLE through the observable surface — owner-level
   *  edges are never member-attributed (Rule B exists for exactly that),
   *  so the @DependsOn edge cannot prove the autowired constructor ran.
   *  The whole constructor abstains (CodeRabbit round-12). */
  @Test
  void h60OptionalConstructorSkipAbstains() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.OptionalCtorService",
            new String[] {"repo"})
        .bean("repo", "demo.Repo", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Repo {}\n",
            "package demo;\n"
                + "public class Missing {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class OptionalCtorService {\n"
                + "  public OptionalCtorService() {}\n"
                + "  @Autowired(required = false)\n"
                + "  public OptionalCtorService(Repo repo, Missing missing) {}\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "Spring ran the no-arg constructor — the @DependsOn edge must not"
            + " fabricate a binding for the skipped one");
  }

  /** H60b (reworked, CodeRabbit round-12): even with every parameter
   *  satisfiable, the constructor that ran is UNIDENTIFIABLE through the
   *  observable surface (erased matches are not proof — a raw match can
   *  pass while the generic resolution fails), so the optional
   *  constructor abstains whenever the no-arg alternative exists. The
   *  conservative direction. */
  @Test
  void h60bOptionalConstructorUnidentifiableAbstains() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.OptionalCtorService",
            new String[] {"repo", "missing"})
        .bean("repo", "demo.Repo", new String[0])
        .bean("missing", "demo.Missing", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Repo {}\n",
            "package demo;\n"
                + "public class Missing {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class OptionalCtorService {\n"
                + "  public OptionalCtorService() {}\n"
                + "  @Autowired(required = false)\n"
                + "  public OptionalCtorService(Repo repo, Missing missing) {}\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "the constructor selection is unidentifiable — abstain");
  }

  /** H61a: a mixed array form — a raw List[] component under a declared
   *  List<User>[] carries no constraint (CodeRabbit round-10: the valid
   *  binding the previous strictness omitted). */
  @Test
  void h61aRawArrayComponentMatches() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.ArrayService",
            new String[] {"rawListArrayRepo"})
        .bean("rawListArrayRepo", "demo.RawListArrayRepo", new String[0])
        .sources(
            "package demo;\n"
                + "import java.util.List;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class RawListArrayRepo implements Repo<List[]> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class ArrayService {\n"
                + "  @Autowired(required = false) Repo<List<User>[]> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("rawListArrayRepo", onlyBinding(envelope).path("candidateId").asText());
  }

  /** H61b: the negative control — a parameterized mismatched array
   *  component still rejects. */
  @Test
  void h61bArrayComponentMismatchRejects() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.ArrayService",
            new String[] {"listOrderArrayRepo"})
        .bean("listOrderArrayRepo", "demo.ListOrderArrayRepo", new String[0])
        .sources(
            "package demo;\n"
                + "import java.util.List;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class Order {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class ListOrderArrayRepo implements Repo<List<Order>[]> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class ArrayService {\n"
                + "  @Autowired(required = false) Repo<List<User>[]> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size());
  }

  /** H62a: a parameterized wildcard UPPER bound accepts a compatible
   *  subtype instantiation (CodeRabbit round-10: ArrayList<User> under
   *  ? extends List<User>). */
  @Test
  void h62aParameterizedWildcardUpperBoundMatches() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.WildcardBoundService",
            new String[] {"arrayListUserRepo"})
        .bean("arrayListUserRepo", "demo.ArrayListUserRepo", new String[0])
        .sources(
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.ArrayList;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.ArrayList;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.ArrayList;\n"
                + "public class ArrayListUserRepo implements Repo<ArrayList<User>> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.ArrayList;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class WildcardBoundService {\n"
                + "  @Autowired(required = false) Repo<? extends List<User>> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("arrayListUserRepo", onlyBinding(envelope).path("candidateId").asText());
  }

  /** H62b: the parameterized wildcard upper-bound negative control. */
  @Test
  void h62bParameterizedWildcardUpperBoundMismatchRejects() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.WildcardBoundService",
            new String[] {"listOrderRepo"})
        .bean("listOrderRepo", "demo.ListOrderRepo", new String[0])
        .sources(
            "package demo;\n"
                + "import java.util.List;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class Order {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class ListOrderRepo implements Repo<List<Order>> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class WildcardBoundService {\n"
                + "  @Autowired(required = false) Repo<? extends List<User>> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size());
  }

  /** H62c: a parameterized wildcard LOWER bound accepts the exact
   *  instantiation. */
  @Test
  void h62cParameterizedWildcardLowerBoundMatches() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.WildcardLowerService",
            new String[] {"listUserRepo"})
        .bean("listUserRepo", "demo.ListUserRepo", new String[0])
        .sources(
            "package demo;\n"
                + "import java.util.List;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class ListUserRepo implements Repo<List<User>> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class WildcardLowerService {\n"
                + "  @Autowired(required = false) Repo<? super List<User>> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("listUserRepo", onlyBinding(envelope).path("candidateId").asText());
  }

  /** H62d: the parameterized wildcard lower-bound negative control. */
  @Test
  void h62dParameterizedWildcardLowerBoundMismatchRejects() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.WildcardLowerService",
            new String[] {"listOrderRepo"})
        .bean("listOrderRepo", "demo.ListOrderRepo", new String[0])
        .sources(
            "package demo;\n"
                + "import java.util.List;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class Order {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class ListOrderRepo implements Repo<List<Order>> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class WildcardLowerService {\n"
                + "  @Autowired(required = false) Repo<? super List<User>> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size());
  }

  /** H63: metadata class loads never run static initializers — a bean
   *  class whose static block writes a marker file must never trip it
   *  during capture (CodeRabbit round-10 probe of Class.forName). */
  @Test
  void h63MetadataLoadsNeverInitialize() throws Exception {
    Path marker = temp.resolve("h63-marker");
    Files.deleteIfExists(marker);
    System.setProperty("h63.marker", marker.toString());
    CaptureRun run = compileAndBoot(new Fixture()
        .bean("lazyStatic", "demo.LazyStatic", new String[0])
        .sources(
            "package demo;\n"
                + "public class LazyStatic {\n"
                + "  static {\n"
                + "    try {\n"
                + "      java.nio.file.Files.write(\n"
                + "          java.nio.file.Paths.get(System.getProperty(\"h63.marker\")),\n"
                + "          new byte[0]);\n"
                + "    } catch (Exception e) {}\n"
                + "  }\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, run.exitCode(), "capture must succeed");
    assertFalse(Files.exists(marker),
        "the harness's metadata loads must not run the static initializer");
  }

  /** H64a: a parameterized wildcard LOWER bound resolves through the
   *  candidate's supertype closure — a Repo<Collection<User>> bean
   *  satisfies Repo<? super List<User>> (CodeRabbit round-11: the original
   *  Spring probe reported this binding valid). */
  @Test
  void h64aParameterizedWildcardLowerBoundSupertypeMatches() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.WildcardLowerService",
            new String[] {"collectionUserRepo"})
        .bean("collectionUserRepo", "demo.CollectionUserRepo", new String[0])
        .sources(
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.Collection;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.Collection;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.Collection;\n"
                + "public class CollectionUserRepo implements Repo<Collection<User>> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.Collection;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class WildcardLowerService {\n"
                + "  @Autowired(required = false) Repo<? super List<User>> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("collectionUserRepo",
        onlyBinding(envelope).path("candidateId").asText());
  }

  /** H64b: the mismatch control — Collection<Order> does not satisfy
   *  ? super List<User>. */
  @Test
  void h64bParameterizedWildcardLowerBoundSupertypeMismatchRejects() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.WildcardLowerService",
            new String[] {"collectionOrderRepo"})
        .bean("collectionOrderRepo", "demo.CollectionOrderRepo", new String[0])
        .sources(
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.Collection;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.Collection;\n"
                + "public class Order {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.Collection;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.Collection;\n"
                + "public class CollectionOrderRepo implements Repo<Collection<Order>> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.Collection;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class WildcardLowerService {\n"
                + "  @Autowired(required = false) Repo<? super List<User>> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size());
  }

  /** H64c: a RAW supertype on the DECLARED side of the lower bound is a
   *  mismatch — MyList<T> implements raw Collection, so a
   *  Repo<Collection<User>> bean does not satisfy ? super MyList<User>
   *  (plan-review round-1 probe: Spring rejects; accepting would fabricate
   *  a binding). */
  @Test
  void h64cRawBoundSupertypeMismatchRejects() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.WildcardRawBoundService",
            new String[] {"collectionUserRepo"})
        .bean("collectionUserRepo", "demo.CollectionUserRepo", new String[0])
        .sources(
            "package demo;\n"
                + "import java.util.Collection;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "import java.util.Collection;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "import java.util.Collection;\n"
                + "public abstract class MyList<T> implements Collection {}\n",
            "package demo;\n"
                + "import java.util.Collection;\n"
                + "public class CollectionUserRepo implements Repo<Collection<User>> {}\n",
            "package demo;\n"
                + "import java.util.Collection;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class WildcardRawBoundService {\n"
                + "  @Autowired(required = false) Repo<? super MyList<User>> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size());
  }

  /** H64d: the flipped-direction negative (born-green control) — a
   *  Repo<ArrayList<User>> bean does not satisfy ? super List<User>
   *  (probed: Spring rejects; pins the branch against a future symmetric
   *  edit). */
  @Test
  void h64dLowerBoundSubtypeDirectionRejects() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.WildcardLowerService",
            new String[] {"arrayListUserRepo"})
        .bean("arrayListUserRepo", "demo.ArrayListUserRepo", new String[0])
        .sources(
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.ArrayList;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.ArrayList;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.ArrayList;\n"
                + "public class ArrayListUserRepo implements Repo<ArrayList<User>> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.ArrayList;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class WildcardLowerService {\n"
                + "  @Autowired(required = false) Repo<? super List<User>> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size());
  }

  /** H64e: the multi-hop positive (born-green control) — Iterable<User>
   *  satisfies ? super List<User> (probed: Spring injects). */
  @Test
  void h64eMultiHopLowerBoundMatches() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.WildcardLowerService",
            new String[] {"iterableUserRepo"})
        .bean("iterableUserRepo", "demo.IterableUserRepo", new String[0])
        .sources(
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.Iterator;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.Iterator;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.Iterator;\n"
                + "public class IterableUserRepo implements Repo<Iterable<User>> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.Iterator;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class WildcardLowerService {\n"
                + "  @Autowired(required = false) Repo<? super List<User>> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("iterableUserRepo",
        onlyBinding(envelope).path("candidateId").asText());
  }

  /** H65: a NESTED raw class argument must EQUAL the declared raw type —
   *  `Repo<OrderList>` (OrderList extends ArrayList<Order>) rejects under a
   *  declared `Repo<List<User>>`; Spring compares nested arguments
   *  invariantly (CodeRabbit round-12). */
  @Test
  void h65NestedRawClassMustEqualDeclaredRaw() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.NestedRawClassService",
            new String[] {"orderListRepo"})
        .bean("orderListRepo", "demo.OrderListRepo", new String[0])
        .sources(
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.ArrayList;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.ArrayList;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.ArrayList;\n"
                + "public class Order {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.ArrayList;\n"
                + "public class OrderList extends ArrayList<Order> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.ArrayList;\n"
                + "public class OrderListRepo implements Repo<OrderList> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.ArrayList;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class NestedRawClassService {\n"
                + "  @Autowired(required = false) Repo<List<User>> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "an assignable-but-unequal nested raw class is a mismatch");
  }

  /** H66: a CLASS argument under a parameterized lower bound is checked
   *  against the bound's raw — `Repo<String>` rejects `? super List<User>`
   *  (CodeRabbit round-12 probe: Spring leaves the field unset). */
  @Test
  void h66ClassArgumentUnderParameterizedLowerBoundRejects() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.WildcardLowerService",
            new String[] {"stringRepo"})
        .bean("stringRepo", "demo.StringRepo", new String[0])
        .sources(
            "package demo;\n"
                + "import java.util.List;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class StringRepo implements Repo<String> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class WildcardLowerService {\n"
                + "  @Autowired(required = false) Repo<? super List<User>> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "a Class argument that does not accept the lower bound rejects");
  }

  /** H66b: the positive control — Repo<Object> accepts ? super List<User>. */
  @Test
  void h66bObjectArgumentUnderParameterizedLowerBoundMatches() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.WildcardLowerService",
            new String[] {"objectRepo"})
        .bean("objectRepo", "demo.ObjectRepo", new String[0])
        .sources(
            "package demo;\n"
                + "import java.util.List;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class ObjectRepo implements Repo<Object> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class WildcardLowerService {\n"
                + "  @Autowired(required = false) Repo<? super List<User>> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("objectRepo", onlyBinding(envelope).path("candidateId").asText());
  }

  /** H67a (born-green matrix pin): the raw-EQUAL nested leg — a
   *  Repo<List> bean (raw List argument) satisfies a declared
   *  Repo<List<User>>; the container probe precedent (H61a) accepts
   *  raw-equal components where the erased ResolvableType probe does not. */
  @Test
  void h67aRawEqualNestedLegMatches() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.NestedRawService",
            new String[] {"rawListRepo"})
        .bean("rawListRepo", "demo.RawListRepo", new String[0])
        .sources(
            "package demo;\n"
                + "import java.util.List;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "@SuppressWarnings(\"rawtypes\")\n"
                + "public class RawListRepo implements Repo<List> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class NestedRawService {\n"
                + "  @Autowired(required = false) Repo<List<User>> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("rawListRepo", onlyBinding(envelope).path("candidateId").asText());
  }

  /** H67b (born-green matrix pin): the raw-equal Class leg under a
   *  parameterized lower bound — a Repo<List> bean satisfies
   *  ? super List<User> (List accepts List). */
  @Test
  void h67bRawEqualClassUnderLowerBoundMatches() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.WildcardLowerService",
            new String[] {"rawListRepo"})
        .bean("rawListRepo", "demo.RawListRepo", new String[0])
        .sources(
            "package demo;\n"
                + "import java.util.List;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "@SuppressWarnings(\"rawtypes\")\n"
                + "public class RawListRepo implements Repo<List> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class WildcardLowerService {\n"
                + "  @Autowired(required = false) Repo<? super List<User>> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("rawListRepo", onlyBinding(envelope).path("candidateId").asText());
  }

  /** H72: a FAILING getBeanFactory still closes the booted context —
   *  the lookup sits inside the cleanup-protected block (CodeRabbit
   *  round-14). */
  @Test
  void h72FailingFactoryLookupStillClosesContext() throws Exception {
    CaptureRun run = compileAndBoot(new Fixture()
        .bean("accountService", "demo.AccountService", new String[0])
        .sources(
            "package demo;\n"
                + "public class AccountService {}\n")
        .appPackages("demo")
        .factoryLookupFails(true));
    assertEquals(1, run.exitCode(), "the failed capture returns non-zero");
    assertTrue(run.contextClosed(),
        "the booted context must close even when the factory lookup fails");
    assertFalse(Files.exists(run.outputFile()));
  }

  /** Round-13 review item 4 (round-20 dual-token strengthening): paths
   *  containing DIFFERENT template tokens round-trip — the source root is
   *  named @CLS@ and the classes path @SRC@, so either order of a
   *  sequential .replace chain rewrites one of them; the single-pass
   *  substitution keeps both intact. */
  @Test
  void h12cTokenBearingPathRoundTrips() throws Exception {
    Path sourceRoot = Files.createDirectories(temp.resolve("@CLS@"));
    Path classes = Files.createDirectories(sourceRoot.resolve("@SRC@"));
    String document = minimalContextDocument(JSON.createObjectNode(),
        sourceRoot, classes, sourceRoot);
    JsonNode parsed = JSON.readTree(document);
    assertEquals(sourceRoot.toString(),
        parsed.path("sourceRoots").get(0).path("path").asText(),
        "the @CLS@-named source root must round-trip");
    assertEquals(classes.toString(),
        parsed.path("applicationClasses").asText(),
        "the @SRC@-named classes path must round-trip");
  }

  /** Round-12 review item 5: pin the JSON path escaping directly — a
   *  quote-bearing path must round-trip through the context document
   *  (Jackson-serialized: every JSON control character is escaped). */
  @Test
  void h12bContextDocumentEscapesPathsWithQuotes() throws Exception {
    Path weird = Files.createDirectories(temp.resolve("we\"ird"));
    String document = minimalContextDocument(JSON.createObjectNode(),
        weird, weird, weird);
    JsonNode parsed = JSON.readTree(document);
    assertEquals(weird.toString(),
        parsed.path("sourceRoots").get(0).path("path").asText(),
        "the quote-bearing path must round-trip through the document");
  }

  /** H68: a vendor-DECLARED FactoryBean producer abstains — the
   *  rowIdentity (the declared return) is gated against the app packages
   *  alongside the runtime product (CodeRabbit round-13). */
  @Test
  void h68VendorDeclaredFactoryProducerAbstains() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("config", "demo.Config", new String[0])
        .factoryBeanProducer("widget", "demo.Widget", "widget",
            "demo.Config", "vendor.WidgetFactory",
            new String[] {"widget"}, true)
        .sources(
            "package vendor;\n"
                + "public class WidgetFactory implements\n"
                + "    org.springframework.beans.factory.FactoryBean {\n"
                + "  public Object getObject() { return null; }\n"
                + "  public Class<?> getObjectType() { return demo.Widget.class; }\n"
                + "  public boolean isSingleton() { return true; }\n"
                + "}\n",
            "package demo;\n"
                + "public class Widget {}\n",
            "package demo;\n"
                + "public class Config {\n"
                + "  public static vendor.WidgetFactory widget()\n"
                + "      { return new vendor.WidgetFactory(); }\n"
                + "}\n")
        .appPackages("demo"));
    assertTrue(candidateRows(envelope, "widget").isEmpty(),
        "a vendor-declared FactoryBean producer identity is outside the"
            + " gate even when the runtime product is inside");
  }

  /** H69: Spring can fall back to a NON-PUBLIC no-arg constructor beside a
   *  public @Autowired(required=false) one (CodeRabbit round-13 probe) —
   *  the ambiguity check counts any no-arg constructor, not just public
   *  ones. */
  @Test
  void h69NonPublicNoArgFallbackAbstains() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.PrivateFallbackService",
            new String[] {"repo"})
        .bean("repo", "demo.Repo", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Repo {}\n",
            "package demo;\n"
                + "public class Missing {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class PrivateFallbackService {\n"
                + "  private PrivateFallbackService() {}\n"
                + "  @Autowired(required = false)\n"
                + "  public PrivateFallbackService(Repo repo, Missing missing) {}\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "Spring ran the private no-arg constructor — the public @Autowired"
            + " one never ran");
  }

  /** H70: the binding pass classifies @Bean-FactoryBean targets — a
   *  consumer injecting the PRODUCT type of a NON-SINGLETON product with
   *  an edge abstains (CodeRabbit round-13: the candidate pass recognizes
   *  the shape; the binding pass must apply the same product checks).
   *  PR-315 review: the consumer injects Widget (the product), not the
   *  factory class — Spring 5.3.31 returns {@code &widget} for a
   *  factory-class lookup, so a DemoFactory field pins nothing. */
  @Test
  void h70BindingPassChecksFactoryProductScope() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("config", "demo.Config", new String[0])
        .factoryBeanProducer("widget", "demo.Widget", "widget",
            "demo.Config", "demo.DemoFactory",
            new String[] {"widget"}, true)
        .bean("consumer", "demo.FactoryConsumer",
            new String[] {"widget"})
        .sources(
            "package demo;\n"
                + "public class Widget {}\n",
            "package demo;\n"
                + "public class DemoFactory implements\n"
                + "    org.springframework.beans.factory.FactoryBean {\n"
                + "  public Object getObject() { return null; }\n"
                + "  public Class<?> getObjectType() { return Widget.class; }\n"
                + "  public boolean isSingleton() { return false; }\n"
                + "}\n",
            "package demo;\n"
                + "public class Config {\n"
                + "  public static DemoFactory widget() { return new DemoFactory(); }\n"
                + "}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class FactoryConsumer {\n"
                + "  @Autowired(required = false) Widget widget;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "a non-singleton @Bean-FactoryBean product must not receive a"
            + " selected binding");
  }

  /** H71: two bean definitions of the SAME class emit ONE coalesced
   *  binding row — duplicate (site, target) observations are not
   *  contradictory selections (CodeRabbit round-13). */
  @Test
  void h71IdenticalObservationsCoalesce() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("serviceOne", "demo.DupService", new String[] {"repo"})
        .bean("serviceTwo", "demo.DupService", new String[] {"repo"})
        .bean("repo", "demo.Repo", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Repo {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class DupService {\n"
                + "  @Autowired Repo repo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(1, envelope.path("resolvedBindings").size(),
        "identical (site, target) observations coalesce into one row");
  }

  /** H73: a factory declared through a NON-FactoryBean interface is
   *  recognized by its REGISTERED INSTANCE — @Bean Maker widget() returning
   *  a DemoFactory implements Maker AND FactoryBean<Widget> routes to the
   *  CR3 product checks in BOTH passes; a non-singleton product abstains
   *  the candidate row AND any binding (CodeRabbit round-15). */
  @Test
  void h73InstanceRecognizedFactoryAbstainsBothPasses() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("config", "demo.Config", new String[0])
        .factoryBeanProducer("widget", "demo.Widget", "widget",
            "demo.Config", "demo.DualFactory",
            new String[] {"widget"}, true)
        .bean("consumer", "demo.WidgetConsumer",
            new String[] {"widget"})
        .sources(
            "package demo;\n"
                + "public interface Maker {}\n",
            "package demo;\n"
                + "public class Widget {}\n",
            "package demo;\n"
                + "public class DualFactory implements Maker,\n"
                + "    org.springframework.beans.factory.FactoryBean {\n"
                + "  public Object getObject() { return null; }\n"
                + "  public Class<?> getObjectType() { return Widget.class; }\n"
                + "  public boolean isSingleton() { return false; }\n"
                + "}\n",
            "package demo;\n"
                + "public class Config {\n"
                + "  public static Maker widget() { return new DualFactory(); }\n"
                + "}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class WidgetConsumer {\n"
                + "  @Autowired(required = false) Widget widget;\n"
                + "}\n")
        .appPackages("demo"));
    assertTrue(candidateRows(envelope, "widget").isEmpty(),
        "a non-singleton factory product abstains its candidate row even"
            + " behind a non-FactoryBean declared return");
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "and its binding abstains too");
  }

  /** H74: Spring treats EVERY @Autowired constructor as a candidate
   *  (whatever its visibility) and picks the most-satisfiable — with more
   *  than one, the selection is unidentifiable and the whole constructor
   *  path abstains (CodeRabbit round-15). */
  @Test
  void h74MultipleAutowiredConstructorsAbstain() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.MultiCtorService",
            new String[] {"repo", "other"})
        .bean("repo", "demo.Repo", new String[0])
        .bean("other", "demo.Other", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Repo {}\n",
            "package demo;\n"
                + "public class Other {}\n",
            "package demo;\n"
                + "public class Missing {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class MultiCtorService {\n"
                + "  @Autowired(required = false)\n"
                + "  public MultiCtorService(Repo repo, Missing missing) {}\n"
                + "  @Autowired(required = false)\n"
                + "  private MultiCtorService(Other other) {}\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "the constructor selection among multiple @Autowired candidates is"
            + " unidentifiable — abstain");
  }

  /** H76: a PACKAGE-PRIVATE factory implementation is invoked through its
   *  public FactoryBean interface — the singleton product stays observable
   *  (CodeRabbit round-16 probe: concrete-class invocation throws
   *  IllegalAccessException for package-private classes). */
  @Test
  void h76PackagePrivateFactoryInvokedThroughInterface() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .factoryBean("accountRepository", "demo.PkgFactory",
            "demo.AccountRepository", true)
        .bean("accountService", "demo.AccountService",
            new String[] {"accountRepository"})
        .sources(
            "package demo;\n"
                + "class PkgFactory implements\n"
                + "    org.springframework.beans.factory.FactoryBean {\n"
                + "  public Object getObject() { return null; }\n"
                + "  public Class<?> getObjectType() { return AccountRepository.class; }\n"
                + "  public boolean isSingleton() { return true; }\n"
                + "}\n",
            "package demo;\n"
                + "public interface AccountRepository {}\n",
            "package demo;\n"
                + "public class AccountService {\n"
                + "  public AccountService(AccountRepository repository) {}\n"
                + "}\n")
        .appPackages("demo"));
    JsonNode row = candidateRow(envelope, "accountRepository");
    assertTrue(row.path("active").asBoolean(),
        "a package-private factory's singleton product is observable through"
            + " the public interface");
  }

  /** H77: an INHERITED default @Bean method is found and gated on its
   *  declared return type — Config implements GatewayApi whose default
   *  gateway() returns vendor.Gateway; the vendor identity is outside
   *  --app-packages=demo and the row abstains (CodeRabbit round-16). */
  @Test
  void h77InheritedDefaultBeanMethodGatesOnDeclaredReturn() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("config", "demo.Config", new String[0])
        .producer("gateway", "demo.StripeGateway", "config", "gateway")
        .sources(
            "package vendor;\n"
                + "public interface Gateway {}\n",
            "package demo;\n"
                + "public class StripeGateway implements vendor.Gateway {}\n",
            "package demo;\n"
                + "import org.springframework.context.annotation.Bean;\n"
                + "public interface GatewayApi {\n"
                + "  @Bean\n"
                + "  default vendor.Gateway gateway() { return new demo.StripeGateway(); }\n"
                + "}\n",
            "package demo;\n"
                + "public class Config implements GatewayApi {\n"
                + "  public Config() {}\n"
                + "}\n")
        .appPackages("demo"));
    // The default method's vendor.Gateway return IS found by the
    // hierarchical lookup and gated: the vendor identity is outside
    // --app-packages=demo, so the row abstains exactly as the
    // directly-declared equivalent would (the finding's scenario).
    assertTrue(candidateRows(envelope, "gateway").isEmpty(),
        "an inherited default @Bean method gates on its declared vendor"
            + " return type — the row must not claim the runtime product"
            + " identity");
  }

  /** H78: the upper-bound check seeds the INCOMING substitution —
   *  UserRepo extends Base<User> with Base<T> implements Repo<ArrayList<T>>
   *  satisfies Repo<? extends List<User>> (CodeRabbit round-16). */
  @Test
  void h78OuterSubstitutionSeedsUpperBound() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.WildcardBoundService",
            new String[] {"userRepo"})
        .bean("userRepo", "demo.UserRepo", new String[0])
        .sources(
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.ArrayList;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.ArrayList;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.ArrayList;\n"
                + "public class Order {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.ArrayList;\n"
                + "public class Base<T> implements Repo<ArrayList<T>> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.ArrayList;\n"
                + "public class UserRepo extends Base<User> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.ArrayList;\n"
                + "public class OrderRepo extends Base<Order> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.ArrayList;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class WildcardBoundService {\n"
                + "  @Autowired(required = false) Repo<? extends List<User>> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("userRepo", onlyBinding(envelope).path("candidateId").asText(),
        "the outer T→User substitution must reach the upper-bound check");
  }

  /** H78b: the negative control — Base<Order> does not satisfy
   *  ? extends List<User>. */
  @Test
  void h78bOuterSubstitutionMismatchAbstains() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.WildcardBoundService",
            new String[] {"orderRepo"})
        .bean("orderRepo", "demo.OrderRepo", new String[0])
        .sources(
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.ArrayList;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.ArrayList;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.ArrayList;\n"
                + "public class Order {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.ArrayList;\n"
                + "public class Base<T> implements Repo<ArrayList<T>> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.ArrayList;\n"
                + "public class OrderRepo extends Base<Order> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import java.util.ArrayList;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class WildcardBoundService {\n"
                + "  @Autowired(required = false) Repo<? extends List<User>> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size());
  }

  /** H79: Optional injection points abstain — Spring UNWRAPS Optional<Repo>
   *  to Repo and injects Optional.empty() when unsatisfied; an Optional
   *  point is never bound to an Optional-typed bean (CodeRabbit round-16). */
  @Test
  void h79OptionalInjectionPointsAbstain() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.OptionalService",
            new String[] {"optionalRepoBean"})
        .staticProducer("optionalRepoBean", "java.util.Optional",
            "optionalRepoBean", "demo.OptionalBean", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Repo {}\n",
            "package demo;\n"
                + "import java.util.Optional;\n"
                + "public class OptionalBean {\n"
                + "  public static Optional<Repo> optionalRepoBean()\n"
                + "      { return Optional.empty(); }\n"
                + "}\n",
            "package demo;\n"
                + "import java.util.Optional;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class OptionalService {\n"
                + "  @Autowired(required = false) Optional<Repo> repo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "an Optional injection point is never bound to an Optional-typed"
            + " bean");
  }

  /** H80: a SUPPLIER-registered FactoryBean instance (definition names a
   *  non-FactoryBean class, no factory method) is classified by its
   *  REGISTERED INSTANCE in BOTH passes — a non-singleton product abstains
   *  the candidate row and any binding (CodeRabbit round-17). */
  @Test
  void h80SupplierRegisteredFactoryAbstainsBothPasses() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .supplierFactoryBean("widget", "demo.Widget",
            "demo.Maker", "demo.DualFactory")
        .bean("consumer", "demo.WidgetConsumer",
            new String[] {"widget"})
        .sources(
            "package demo;\n"
                + "public interface Maker {}\n",
            "package demo;\n"
                + "public class Widget {}\n",
            "package demo;\n"
                + "public class DualFactory implements Maker,\n"
                + "    org.springframework.beans.factory.FactoryBean {\n"
                + "  public Object getObject() { return null; }\n"
                + "  public Class<?> getObjectType() { return Widget.class; }\n"
                + "  public boolean isSingleton() { return false; }\n"
                + "}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class WidgetConsumer {\n"
                + "  @Autowired(required = false) Widget widget;\n"
                + "}\n")
        .appPackages("demo"));
    assertTrue(candidateRows(envelope, "widget").isEmpty(),
        "a supplier-registered non-singleton factory product abstains its"
            + " candidate row");
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "and its binding abstains too");
  }

  /** H81: a supplier-created bean's constructor was invoked by the SUPPLIER —
   *  its arguments are not Spring's; the recorded edges prove only startup
   *  dependencies (CodeRabbit round-17). Fields and methods keep scanning. */
  @Test
  void h81SupplierCreatedConstructorAbstains() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .supplierBean("service", "demo.SuppliedService",
            new String[] {"repo", "other"})
        .bean("repo", "demo.Repo", new String[0])
        .bean("other", "demo.Other", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Repo {}\n",
            "package demo;\n"
                + "public class Other {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class SuppliedService {\n"
                + "  public SuppliedService(Repo repo) {}\n"
                + "  @Autowired Other other;\n"
                + "}\n")
        .appPackages("demo"));
    // The constructor point abstains (the supplier chose its arguments);
    // the @Autowired FIELD is still Spring's and emits.
    assertEquals(1, envelope.path("resolvedBindings").size());
    assertEquals("other", onlyBinding(envelope).path("injectionMember").asText());
  }

  /** H82: @Value injection points are never bean bindings — Spring resolves
   *  the suggested value before searching candidates (CodeRabbit round-17).
   *  Applies to fields, methods, and parameters; ordinary unqualified
   *  injections stay eligible. */
  @Test
  void h82ValueAnnotatedPointsAbstain() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.ValueService",
            new String[] {"repo", "other"})
        .bean("repo", "demo.Repo", new String[0])
        .bean("other", "demo.Other", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Repo {}\n",
            "package demo;\n"
                + "public class Other {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "import org.springframework.beans.factory.annotation.Value;\n"
                + "public class ValueService {\n"
                + "  @Value(\"#{null}\") Repo valuedField;\n"
                + "  @Autowired\n"
                + "  void setValued(@Value(\"#{null}\") Repo repo) {}\n"
                + "  @Autowired(required = false)\n"
                + "  public ValueService(@Value(\"#{null}\") Repo repo, Other other) {}\n"
                + "  public ValueService() {}\n"
                + "  @Autowired Other other;\n"
                + "}\n")
        .appPackages("demo"));
    // Only the unqualified field survives; the valued field, the valued
    // setter param, and the valued constructor param (whose whole ctor also
    // abstains beside a no-arg) emit nothing.
    assertEquals(1, envelope.path("resolvedBindings").size());
    assertEquals("other", onlyBinding(envelope).path("injectionMember").asText());
  }

  /** H83: the Optional abstention matches java.util.Optional by CLASS
   *  identity — an application'"'"'s own demo.Optional type stays eligible
   *  (CodeRabbit round-17). */
  @Test
  void h83ApplicationOptionalTypeStaysEligible() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.OptionalHolder",
            new String[] {"optionalBean"})
        .bean("optionalBean", "demo.Optional", new String[0])
        .sources(
            "package demo;\n"
                + "public class Optional {\n"
                + "  private final Repo repo;\n"
                + "  public Optional(Repo repo) { this.repo = repo; }\n"
                + "}\n",
            "package demo;\n"
                + "public interface Repo {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class OptionalHolder {\n"
                + "  @Autowired(required = false) Optional optionalBean;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("optionalBean", onlyBinding(envelope).path("candidateId").asText(),
        "the application's own Optional type is not the wrapper");
  }

  /** H84: explicitly CONFIGURED constructor argument values are used by
   *  Spring BEFORE autowiring — the constructor's parameters are never
   *  Spring-selected; the whole constructor abstains (CodeRabbit
   *  round-18). */
  @Test
  void h84ConfiguredConstructorArgumentsAbstain() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .configuredCtorArgBean("service", "demo.ConfiguredCtorService",
            new String[] {"repo", "other"})
        .bean("repo", "demo.Repo", new String[0])
        .bean("other", "demo.Other", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Repo {}\n",
            "package demo;\n"
                + "public class Other {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class ConfiguredCtorService {\n"
                + "  public ConfiguredCtorService(Repo repo) {}\n"
                + "  @Autowired Other other;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(1, envelope.path("resolvedBindings").size());
    assertEquals("other", onlyBinding(envelope).path("injectionMember").asText(),
        "the configured-argument constructor abstains; the field keeps"
            + " scanning");
  }

  /** H85: an EXPLICIT property value overrides annotation-driven setter
   *  injection — Spring's property population supplies the configured
   *  object, so the setter point abstains (CodeRabbit round-18). */
  @Test
  void h85ExplicitPropertyValueOverridesSetter() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .explicitPropertyBean("service", "demo.PropertyOverrideService",
            new String[] {"repo", "other"}, "repository")
        .bean("repo", "demo.Repo", new String[0])
        .bean("other", "demo.Other", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Repo {}\n",
            "package demo;\n"
                + "public class Other {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class PropertyOverrideService {\n"
                + "  @Autowired void setRepository(Repo repository) {}\n"
                + "  @Autowired Other other;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(1, envelope.path("resolvedBindings").size());
    assertEquals("other", onlyBinding(envelope).path("injectionMember").asText(),
        "the explicitly-configured setter abstains; the unqualified field"
            + " keeps scanning");
  }

  /** H86: a COMPOSED @Value — a runtime-retained @NullRepo meta-annotated
   *  with @Value — abstains like a direct @Value (CodeRabbit round-18). */
  @Test
  void h86ComposedValueAnnotationAbstains() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.ComposedValueService",
            new String[] {"repo", "other"})
        .bean("repo", "demo.Repo", new String[0])
        .bean("other", "demo.Other", new String[0])
        .sources(
            "package demo;\n"
                + "import java.lang.annotation.*;\n"
                + "import org.springframework.beans.factory.annotation.Value;\n"
                + "@Retention(RetentionPolicy.RUNTIME)\n"
                + "@Target({ElementType.FIELD, ElementType.METHOD,"
                + " ElementType.PARAMETER})\n"
                + "@Value(\"#{null}\")\n"
                + "public @interface NullRepo {\n"
                + "}\n",
            "package demo;\n"
                + "public interface Repo {}\n",
            "package demo;\n"
                + "public class Other {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class ComposedValueService {\n"
                + "  @Autowired @NullRepo Repo nullRepo;\n"
                + "  @Autowired Other other;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(1, envelope.path("resolvedBindings").size());
    assertEquals("other", onlyBinding(envelope).path("injectionMember").asText(),
        "the composed @Value meta-annotation abstains the point");
  }

  /** H87: a PARENT definition's explicit property value survives the merge
   *  into the effective definition Spring uses — the overridden setter
   *  abstains even though the CHILD definition carries no value
   *  (CodeRabbit round-19). */
  @Test
  void h87ParentPropertyValueSurvivesMerge() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .parentPropertyBean("service", "demo.PropertyOverrideService",
            new String[] {"repo", "other"}, "parentDef", "repository")
        .bean("repo", "demo.Repo", new String[0])
        .bean("other", "demo.Other", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Repo {}\n",
            "package demo;\n"
                + "public class Other {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class PropertyOverrideService {\n"
                + "  @Autowired void setRepository(Repo repository) {}\n"
                + "  @Autowired Other other;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(1, envelope.path("resolvedBindings").size());
    assertEquals("other", onlyBinding(envelope).path("injectionMember").asText(),
        "the parent's explicit property value survives the merge — the"
            + " overridden setter abstains");
  }

  /** H88: JavaBeans decapitalization — setURL maps to the property URL,
   *  so an explicit `URL` value overrides the setter; setRepo maps to
   *  repo (CodeRabbit round-20). */
  @Test
  void h88JavaBeansDecapitalizationForExplicitProperty() throws Exception {
    JsonNode urlCase = capture(new Fixture()
        .explicitPropertyBean("service", "demo.UrlService",
            new String[] {"repo", "other"}, "URL")
        .bean("repo", "demo.Repo", new String[0])
        .bean("other", "demo.Other", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Repo {}\n",
            "package demo;\n"
                + "public class Other {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class UrlService {\n"
                + "  @Autowired public void setURL(Repo repo) {}\n"
                + "  @Autowired Other other;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(1, urlCase.path("resolvedBindings").size(),
        "the URL property value overrides setURL — only the field binds");

    JsonNode repoCase = capture(new Fixture()
        .explicitPropertyBean("service", "demo.RepoService",
            new String[] {"repo", "other"}, "repo")
        .bean("repo", "demo.Repo", new String[0])
        .bean("other", "demo.Other", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Repo {}\n",
            "package demo;\n"
                + "public class Other {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class RepoService {\n"
                + "  @Autowired public void setRepo(Repo repo) {}\n"
                + "  @Autowired Other other;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(1, repoCase.path("resolvedBindings").size(),
        "the repo property value overrides setRepo — only the field binds");
  }

  /** H89: a null-returning producer caches Spring'"'"'s NullBean sentinel —
   *  the bean was NOT injected, so neither the candidate row nor a binding
   *  to it is active (CodeRabbit round-20). */
  @Test
  void h89NullBeanSentinelAbstains() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .nullBean("repoBean", "demo.Repo", new String[] {})
        .bean("service", "demo.NullBeanService", new String[] {"repoBean"})
        .sources(
            "package demo;\n"
                + "public interface Repo {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class NullBeanService {\n"
                + "  @Autowired(required = false) Repo repo;\n"
                + "}\n")
        .appPackages("demo"));
    // With the REAL surface (round-22): getType returns null for the
    // sentinel, so the candidate row ABSTAINS entirely (more conservative
    // than the round-20 inactive row), and no binding is attributed.
    assertTrue(candidateRows(envelope, "repoBean").isEmpty(),
        "a NullBean sentinel emits no candidates row — its type lookup"
            + " reads null");
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "and no binding is attributed to it");
  }

  /** H90: a BARE type-variable member (T repo on Service<T extends Repo>)
   *  resolves against the instance class in Spring — the erased lookup
   *  cannot see the binding, so the point abstains (CodeRabbit
   *  round-20). */
  @Test
  void h90BareTypeVariableMemberAbstains() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("userService", "demo.UserService", new String[] {"orderRepo"})
        .bean("orderRepo", "demo.OrderRepo", new String[0])
        .sources(
            "package demo;\n"
                + "public class OrderRepo implements Repo {}\n",
            "package demo;\n"
                + "public interface Repo {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class UserService<T extends Repo> {\n"
                + "  @Autowired(required = false) T repo;\n"
                + "}\n",
            "package demo;\n"
                + "public class UserRepo implements Repo {}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "a bare type-variable member abstains — the erased lookup cannot"
            + " see the instance-class binding");
  }

  /** H91: Spring 5.3.31 treats a LOWERCASE setter name (`setrepo`) as the
   *  setter for `repo` — an explicit `repo` property value overrides it
   *  (CodeRabbit round-22 probe). */
  @Test
  void h91LowercaseSetterNameExplicitProperty() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .explicitPropertyBean("service", "demo.LowerSetterService",
            new String[] {"repo", "other"}, "repo")
        .bean("repo", "demo.Repo", new String[0])
        .bean("other", "demo.Other", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Repo {}\n",
            "package demo;\n"
                + "public class Other {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class LowerSetterService {\n"
                + "  @Autowired void setrepo(Repo repo) {}\n"
                + "  @Autowired Other other;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(1, envelope.path("resolvedBindings").size(),
        "the explicit `repo` value overrides the lowercase setter — only"
            + " the field binds");
  }

  /** H92: a @LAZY injection point abstains — Spring defers resolution to
   *  first use, and the pre-use dependency list carries only @DependsOn
   *  edges (CodeRabbit round-22 probe: the field holds a proxy). */
  @Test
  void h92LazyInjectionPointsAbstain() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.LazyService",
            new String[] {"repoA", "other"})
        .bean("repoA", "demo.RepoA", new String[0])
        .bean("other", "demo.Other", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Repo {}\n",
            "package demo;\n"
                + "public class RepoA implements Repo {}\n",
            "package demo;\n"
                + "public class Other {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "import org.springframework.context.annotation.Lazy;\n"
                + "public class LazyService {\n"
                + "  @Autowired @Lazy Repo lazyRepo;\n"
                + "  @Autowired Other other;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(1, envelope.path("resolvedBindings").size());
    assertEquals("other", onlyBinding(envelope).path("injectionMember").asText(),
        "the @Lazy field abstains (the pre-use edge is only @DependsOn);"
            + " the eager field still binds");
  }

  /** H93: repository interfaces inherited from a SUPERCLASS are collected —
   *  DemoRepo extends BaseRepo, BaseRepo implements AccountRepo, AccountRepo
   *  extends the Repository marker: the row is the repository interface
   *  (CodeRabbit round-22). */
  @Test
  void h93SuperclassInheritedRepositoryInterface() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("demoRepo", "demo.DemoRepo", new String[0])
        .sources(
            "package demo;\n"
                + "public interface AccountRepository extends\n"
                + "    org.springframework.data.repository.Repository {}\n",
            "package demo;\n"
                + "public class BaseRepo implements AccountRepository {}\n",
            "package demo;\n"
                + "public class DemoRepo extends BaseRepo {}\n")
        .appPackages("demo"));
    JsonNode row = candidateRow(envelope, "demoRepo");
    assertEquals("demo.AccountRepository", row.path("candidateType").asText(),
        "the superclass-inherited repository interface is the contract");
    assertEquals("repository", row.path("kind").asText());
  }

  /** H94: a PARTIAL observation of a source site abstains — two singleton
   *  definitions of one class, one active and one lazy: only the active one
   *  is scanned, so its rows must not publish a class-wide selection
   *  (CodeRabbit round-22). */
  @Test
  void h94PartialObservationAbstains() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("serviceOne", "demo.SharedService", new String[] {"repo"})
        .secondLazyDefinition("serviceTwo", "demo.SharedService")
        .bean("repo", "demo.Repo", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Repo {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class SharedService {\n"
                + "  @Autowired Repo repo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "a partial observation (the lazy sibling unscanned) abstains the"
            + " whole class");
  }

  /** H94c: the partial-observation guard counts by the SOURCE key
   *  (PR-315 review). A JDK-proxied active singleton and its lazy
   *  sibling share the definition's source class, but the runtime type
   *  is the proxy — a guard keyed on the runtime name misses both count
   *  maps and publishes a class-wide selection from one instance. The
   *  unproxied case is H94's control. */
  @Test
  void h94cPartialObservationCountsBySourceKey() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .proxied("serviceOne", "demo.SharedServiceProxy",
            "demo.SharedService", new String[] {"repo"})
        .secondLazyDefinition("serviceTwo", "demo.SharedService")
        .bean("repo", "demo.Repo", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Repo {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class SharedService {\n"
                + "  @Autowired Repo repo;\n"
                + "}\n",
            "package demo;\n"
                + "public class SharedServiceProxy extends SharedService {\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "the guard must look up the SOURCE class key: a proxied active"
            + " singleton with a lazy sibling is a partial observation");
  }

  /** H94d: template-ness is a property of the DEFINITION, not the
   *  predicted Java type (PR-315 review). An abstract definition whose
   *  bean class is CONCRETE and whose singleton exists abstains its
   *  candidates row AND member discovery — the type-modifier check
   *  cannot see this shape. */
  @Test
  void h94dAbstractDefinitionTemplateAbstains() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .abstractTemplate("template", "demo.ConcreteService", new String[] {"repo"})
        .bean("repo", "demo.Repo", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Repo {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class ConcreteService {\n"
                + "  @Autowired Repo repo;\n"
                + "}\n")
        .appPackages("demo"));
    assertTrue(candidateRows(envelope, "template").isEmpty(),
        "an abstract definition abstains its candidates row even when the"
            + " predicted type is concrete");
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "an abstract template's members are never discovered");
  }

  /** H94e: the control — a CONCRETE definition whose producer declares
   *  an ABSTRACT return type is a REAL bean (PR-315 review): the row
   *  keeps the abstract declared return as the producer identity. */
  @Test
  void h94eConcreteDefinitionAbstractReturnEmits() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("config", "demo.Config", new String[0])
        .staticProducer("gateway", "demo.Base", "gateway",
            "demo.Config", new String[0])
        .sources(
            "package demo;\n"
                + "public abstract class Base {}\n",
            "package demo;\n"
                + "public class ConcreteGateway extends Base {}\n",
            "package demo;\n"
                + "public class Config {\n"
                + "  public static Base gateway() { return new ConcreteGateway(); }\n"
                + "}\n")
        .appPackages("demo"));
    JsonNode row = candidateRow(envelope, "gateway");
    assertEquals("demo.Base", row.path("candidateType").asText(),
        "the abstract declared return type is the producer identity");
    assertEquals("producer", row.path("kind").asText());
    assertTrue(row.path("active").asBoolean(),
        "a concrete definition with an instantiated singleton is active");
  }

  /** H94b: the complete-observation control — both definitions active and
   *  identical: the rows coalesce (H71) and the binding emits. */
  @Test
  void h94bCompleteObservationCoalesces() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("serviceOne", "demo.SharedService", new String[] {"repo"})
        .bean("serviceTwo", "demo.SharedService", new String[] {"repo"})
        .bean("repo", "demo.Repo", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Repo {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class SharedService {\n"
                + "  @Autowired Repo repo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(1, envelope.path("resolvedBindings").size());
  }

  /** H95: the MERGED definition identifies factory-created owners — a
   *  CHILD definition inheriting a factory method from its parent must
   *  abstain the constructor (the factory invoked it, not Spring)
   *  (CodeRabbit round-23). PR-315 review: the no-arg overload is REMOVED
   *  so the merged guard is decisive — with two unannotated public
   *  constructors, chooseConstructor() would return null on the raw
   *  definition too and the cell would pass without pinning the merge. */
  @Test
  void h95MergedDefinitionFactoryOwnerAbstains() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .parentFactoryMethod("serviceBean", "demo.MergedCtorService", "make",
            new String[] {"repo"})
        .bean("repo", "demo.Repo", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Repo {}\n",
            "package demo;\n"
                + "public class MergedCtorService {\n"
                + "  public MergedCtorService(Repo repo) {}\n"
                + "}\n")
        .appPackages("demo"));
    // The mini's getMergedBeanDefinition reports the inherited factory
    // method; the constructor abstains because the factory invoked it.
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "a child inheriting a factory method abstains its constructor");
  }

  /** H95b: the MERGED definition identifies the producer in BOTH passes
   *  (PR-315 review). A child definition inheriting a factory method
   *  whose declared return is a FactoryBean is a factory-produced bean:
   *  the candidate pass abstains the row (the product's scope/state is
   *  unobservable through the plain singleton) and the binding pass
   *  applies the product checks — reading the RAW definition (no factory
   *  method) misclassifies it as an ordinary component and fabricates an
   *  active row and a selected binding. */
  @Test
  void h95bInheritedFactoryMethodGatesBothPasses() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .parentFactoryMethod("widget", "demo.Widget", "make", new String[0])
        .bean("consumer", "demo.Consumer", new String[] {"widget"})
        .sources(
            "package demo;\n"
                + "public class Widget {\n"
                + "  public static DemoFactory make() { return new DemoFactory(); }\n"
                + "}\n",
            "package demo;\n"
                + "public class DemoFactory implements\n"
                + "    org.springframework.beans.factory.FactoryBean {\n"
                + "  public Object getObject() { return null; }\n"
                + "  public Class<?> getObjectType() { return Widget.class; }\n"
                + "  public boolean isSingleton() { return false; }\n"
                + "}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class Consumer {\n"
                + "  @Autowired(required = false) Widget widget;\n"
                + "}\n")
        .appPackages("demo"));
    assertTrue(candidateRows(envelope, "widget").isEmpty(),
        "the merged definition's producer identity classifies the bean as"
            + " factory-produced — no ordinary component row");
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "the binding pass must apply the factory-product checks, not emit"
            + " a selected binding from the raw definition");
  }

  /** H96: generic BRIDGE methods are excluded from binding discovery —
   *  the compiler generates setRepo(Repo) beside the user's
   *  setRepo(UserRepo); only the user method is scanned (CodeRabbit
   *  round-23). PR-315 review: {@code T} is BOUNDED to Repo — unbounded
   *  T erases to Object, so the bridge would match NO dependency and the
 *  exclusion would pin nothing; with the bound the bridge matches only
   *  userRepo and the cell detects the phantom duplicate row. */
  @Test
  void h96BridgeMethodsExcluded() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.BridgeService",
            new String[] {"userRepo", "other"})
        .bean("userRepo", "demo.UserRepo", new String[0])
        .bean("other", "demo.Other", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Repo {}\n",
            "package demo;\n"
                + "public class UserRepo implements Repo {}\n",
            "package demo;\n"
                + "public class Other {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public interface Setter<T extends Repo> {\n"
                + "  void setRepo(T repo);\n"
                + "}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class BridgeService implements Setter<UserRepo> {\n"
                + "  @Autowired(required = false)\n"
                + "  @Override\n"
                + "  public void setRepo(UserRepo repo) {}\n"
                + "  @Autowired Other other;\n"
                + "}\n")
        .appPackages("demo"));
    // The user's setRepo(UserRepo) matches userRepo (a genuine injection
    // Spring makes) and emits; the BRIDGE setRepo(Repo) is skipped (it
    // would match the erased Repo lookup and emit a phantom duplicate);
    // the @Autowired field `other` also emits. Exactly TWO rows.
    assertEquals(2, envelope.path("resolvedBindings").size(),
        "the bridge method is excluded; only the user method and the field"
            + " emit");
  }

  /** H74b: a NON-PUBLIC @Autowired constructor abstains rather than
   *  substituting a public overload (PR-315 review).
   *  AutowiredAnnotationBeanPostProcessor treats every @Autowired
   *  constructor as a candidate whatever its visibility; when the marked
   *  candidate is non-public, Spring ran IT — attributing the sole public
   *  overload's parameters fabricates a constructor that did not run. */
  @Test
  void h74bAutowiredNonPublicConstructorAbstainsNotSubstitutes() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.Service", new String[] {"repo"})
        .bean("repo", "demo.Repo", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Repo {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class Service {\n"
                + "  @Autowired(required = false)\n"
                + "  private Service() {}\n"
                + "  public Service(Repo repo) {}\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "Spring ran the private @Autowired constructor — the public"
            + " overload's parameters must not be attributed");
  }

  /** H64f: retained type substitutions apply INSIDE concrete lower-bound
   *  arguments (PR-315 review). {@code Base<T> implements
   *  Repo<List<List<T>>>} with {@code StringRepo extends Base<String>}
   *  leaves the candidate argument as the unresolved reflection type
   *  {@code List<List<T>>}; the retained {@code T -> String} must be
   *  applied recursively before the invariant comparison, or a valid
   *  {@code Repo<? super List<List<String>>>} binding is rejected. */
  @Test
  void h64fNestedLowerBoundSubstitutionMatches() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("repoBean", "demo.StringRepo", new String[0])
        .bean("consumer", "demo.NestedService", new String[] {"repoBean"})
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class Base<T> implements Repo<List<List<T>>> {}\n",
            "package demo;\n"
                + "public class StringRepo extends Base<String> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class NestedService {\n"
                + "  @Autowired(required = false)\n"
                + "  Repo<? super List<List<String>>> nested;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(1, envelope.path("resolvedBindings").size(),
        "the retained T -> String substitution makes the nested concrete"
            + " lower-bound arguments structurally equal");
  }

  /** H64g: the control — concrete lower-bound arguments stay INVARIANT
   *  under substitution (PR-315 review): {@code Base<Integer>}'s
   *  {@code List<List<Integer>>} does not satisfy
   *  {@code Repo<? super List<List<String>>>}. */
  @Test
  void h64gNestedLowerBoundConcreteMismatchRejects() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("repoBean", "demo.IntegerRepo", new String[0])
        .bean("consumer", "demo.NestedService", new String[] {"repoBean"})
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class Base<T> implements Repo<List<List<T>>> {}\n",
            "package demo;\n"
                + "public class IntegerRepo extends Base<Integer> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class NestedService {\n"
                + "  @Autowired(required = false)\n"
                + "  Repo<? super List<List<String>>> nested;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "a substituted concrete argument that still differs rejects the"
            + " binding");
  }

  /** H97: Spring's ObjectFactory injection points abstain — Spring
   *  supplies its OWN deferred resolver; the injected object is never the
   *  bean the erased lookup matches (CodeRabbit round-23). PR-315 review:
   *  manualProvider is a TYPED ObjectFactory<Repo> implementation (a plain
   *  Repo bean would match nothing once the wrapper guard is removed — the
   *  cell would pin nothing); the typed implementation passes Rule E, so
   *  only the wrapper guard blocks the row. */
  @Test
  void h97ObjectFactoryPointsAbstain() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.ObjectFactoryService",
            new String[] {"manualProvider", "other"})
        .bean("manualProvider", "demo.ManualRepoFactory", new String[0])
        .bean("other", "demo.Other", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Repo {}\n",
            "package demo;\n"
                + "public class Other {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.ObjectFactory;\n"
                + "public class ManualRepoFactory\n"
                + "    implements ObjectFactory<Repo> {\n"
                + "  public Repo getObject() { return null; }\n"
                + "}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.ObjectFactory;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class ObjectFactoryService {\n"
                + "  @Autowired(required = false) ObjectFactory<Repo> repoFactory;\n"
                + "  @Autowired Other other;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(1, envelope.path("resolvedBindings").size());
    assertEquals("other", onlyBinding(envelope).path("injectionMember").asText(),
        "an ObjectFactory point is never bound to the matched bean");
  }

  /** H97b: Jakarta provider injection points abstain — Spring 6.1 supplies
   *  a deferred resolver for {@code jakarta.inject.Provider<Repo>} exactly
   *  like the javax form (PR-315 review: the provider guard must carry the
   *  Jakarta FQN; an application's own {@code demo.Provider} stays
   *  eligible). The matched bean is a TYPED Provider implementation, so
   *  Rule E cannot hide a missing guard. */
  @Test
  void h97bJakartaProviderPointsAbstain() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.JakartaProviderService",
            new String[] {"manualProvider", "other"})
        .bean("manualProvider", "demo.ManualJakartaRepoProvider", new String[0])
        .bean("other", "demo.Other", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Repo {}\n",
            "package demo;\n"
                + "public class Other {}\n",
            "package demo;\n"
                + "import jakarta.inject.Provider;\n"
                + "public class ManualJakartaRepoProvider\n"
                + "    implements Provider<Repo> {\n"
                + "  public Repo get() { return null; }\n"
                + "}\n",
            "package demo;\n"
                + "import jakarta.inject.Provider;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class JakartaProviderService {\n"
                + "  @Autowired(required = false) Provider<Repo> repoProvider;\n"
                + "  @Autowired Other other;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(1, envelope.path("resolvedBindings").size());
    assertEquals("other", onlyBinding(envelope).path("injectionMember").asText(),
        "a jakarta.inject.Provider point is never bound to the matched bean");
  }

  /** H34: an autowire-candidate=false type-match singleton is not
   *  selection evidence — Rule C abstains it. */
  @Test
  void h34NonAutowireCandidateAbstains() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.Service",
            new String[] {"repoA", "repoB"})
        .nonAutowireCandidate("repoA", "demo.RepoA", new String[0])
        .bean("repoB", "demo.RepoB", new String[0])
        .sources(
            "package demo;\n"
                + "public interface RepoA {}\n",
            "package demo;\n"
                + "public interface RepoB {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class Service {\n"
                + "  @Autowired RepoA repoA;\n"
                + "  @Autowired RepoB repoB;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(1, envelope.path("resolvedBindings").size());
    assertEquals("repoB", onlyBinding(envelope).path("injectionMember").asText());
  }

  /** H35: members/parameters carrying any qualifier annotation (Spring
   *  @Qualifier, javax @Named — Rule D's FQN set) abstain; unqualified
   *  members still emit. */
  @Test
  void h35QualifiedMembersAbstain() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("service", "demo.Service",
            new String[] {"repoA", "repoB", "repoC"})
        .bean("repoA", "demo.RepoA", new String[0])
        .bean("repoB", "demo.RepoB", new String[0])
        .bean("repoC", "demo.RepoC", new String[0])
        .sources(
            "package demo;\n"
                + "public interface RepoA {}\n",
            "package demo;\n"
                + "public interface RepoB {}\n",
            "package demo;\n"
                + "public interface RepoC {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "import org.springframework.beans.factory.annotation.Qualifier;\n"
                + "public class Service {\n"
                + "  @Autowired @Qualifier(\"jdbc\") RepoA qualifiedField;\n"
                + "  @Autowired void setQualified(@javax.inject.Named(\"jdbc\") RepoB repoB) {}\n"
                + "  @Autowired RepoC repoC;\n"
                + "}\n")
        .appPackages("demo"));
    // CodeRabbit round-10 strengthening: the two qualified members request
    // DIFFERENT types (Rule B cannot mask the qualifier guards), so only
    // the unqualified sibling emits.
    assertEquals(1, envelope.path("resolvedBindings").size());
    assertEquals("repoC", onlyBinding(envelope).path("injectionMember").asText());
  }

  // ---------------------------------------------------------------------
  // H12 — the emitted bare envelope loads through the context loader when
  // wrapped as a context document's frameworkBindingMetadata value.
  // ---------------------------------------------------------------------

  @Test
  void h12EnvelopeRoundTripsThroughTheContextLoader() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("accountService", "demo.AccountService", new String[] {"accountRepository"})
        .bean("accountRepository", "demo.AccountRepository", new String[0])
        .sources(
            "package demo;\n"
                + "public interface AccountRepository extends\n"
                + "    org.springframework.data.repository.Repository {}\n",
            "package demo;\n"
                + "public class AccountService {\n"
                + "  public AccountService(AccountRepository repository) {}\n"
                + "}\n")
        .appPackages("demo"));

    Path sourceRoot = temp.resolve("src/main/java");
    Files.createDirectories(sourceRoot);
    Files.writeString(sourceRoot.resolve("Application.java"),
        "package demo; class Application {}\n");
    Path classes = temp.resolve("classes");
    Files.createDirectories(classes);
    Path dependency = temp.resolve("dependency.jar");
    Files.writeString(dependency, "dependency");
    Path contextFile = temp.resolve("analysis-context.json");
    Files.writeString(contextFile,
        minimalContextDocument(envelope, sourceRoot, classes, dependency));

    AnalysisContext context = AnalysisContextLoader.load(contextFile);

    assertEquals(2, context.bindingCandidates().size());
    assertEquals(1, context.resolvedBindings().size());
    AnalysisContext.BindingCandidateMetadata repository = context.bindingCandidates().stream()
        .filter(row -> "accountRepository".equals(row.candidateId()))
        .findFirst().orElseThrow();
    assertEquals("demo.AccountRepository", repository.candidateType());
    assertEquals("repository", repository.kind());
    AnalysisContext.ResolvedBindingMetadata binding = context.resolvedBindings().get(0);
    assertEquals("accountRepository", binding.candidateId());
    assertEquals("demo.AccountService", binding.injectionOwner());
    assertEquals("runtime-observed container binding", binding.selectionReason());
  }

  /** Serializes a path as a complete JSON string via Jackson
   *  (CodeRabbit round-12 follow-up: quotes and backslashes alone are not
   *  enough — a newline or tab in a valid path must not break the
   *  document; Jackson escapes every JSON control character). */
  private static String jsonPath(Path path) {
    try {
      return JSON.writeValueAsString(path.toString());
    } catch (IOException serializationFailure) {
      throw new IllegalStateException(serializationFailure);
    }
  }

  /** A minimal but complete 0.2.0 context document embedding the envelope. */
  private String minimalContextDocument(JsonNode envelope, Path sourceRoot, Path classes,
      Path dependency) {
    String documentTemplate = """
        {
          "schemaVersion": "0.2.0",
          "contextDigest": "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
          "id": "capture-roundtrip",
          "fixtureId": "capture-roundtrip",
          "fixture": {"id": "capture-roundtrip", "javaRelease": 17, "repositoryPath": @T@},
          "profile": {"id": "capture-roundtrip", "version": "1.0.0", "digest": "profile-digest"},
          "application": {"id": "capture-roundtrip", "name": "Capture",
            "repository": "https://github.com/example/app"},
          "framework": "spring-boot",
          "frameworkVersion": "2.7.18",
          "javaRelease": 17,
          "repositoryRoot": @T@,
          "sourceRevision": "0123456789012345678901234567890123456789",
          "selectedProfile": "default",
          "analysisScope": "production",
          "sourceRoots": [{
            "declaredPath": "src/main/java",
            "path": @SRC@,
            "scope": "production",
            "generated": false,
            "included": true,
            "required": true,
            "fingerprint": "source-fingerprint"
          }],
          "frameworkMetadata": [{
            "id": "spring-bean-annotations",
            "kind": "source_annotations",
            "status": "observed",
            "path": "src/main/java"
          }],
          "frameworkBindingMetadata": @ENVELOPE@,
          "dependencyClasspath": [],
          "dependencyClasspathRequired": false,
          "applicationClasses": @CLS@,
          "provenance": {
            "sourceRepository": "https://github.com/example/app.git",
            "sourceReference": "0123456789012345678901234567890123456789",
            "sourceRevision": "0123456789012345678901234567890123456789",
            "sourceFingerprint": "source-fingerprint",
            "generatedSourceFingerprint": "generated-fingerprint",
            "dependencyFingerprint": "dependency-fingerprint",
            "buildFingerprint": "build-fingerprint",
            "toolchainFingerprint": "toolchain-fingerprint",
            "analyzerFingerprint": "analyzer-fingerprint",
            "gitRevision": "0123456789012345678901234567890123456789",
            "providerRuntime": "project-lightpath/java-analysis-adapter@0.1.0/java-17",
            "profileDigest": "profile-digest",
            "preparedAt": "2026-01-01T00:00:00Z",
            "freshness": {"maxAgeSeconds": 86400}
          },
          "limitations": ["manual run"]
        }
        """;
    // CodeRabbit round-13: ALL tokens substitute in a SINGLE pass —
    // Matcher.appendReplacement never rescans the replacement text, so a
    // serialized path that itself contains a token cannot corrupt the
    // document.
    java.util.Map<String, String> tokens = new java.util.HashMap<>();
    tokens.put("ENVELOPE", envelope.toString());
    tokens.put("T", jsonPath(temp));
    tokens.put("SRC", jsonPath(sourceRoot));
    tokens.put("CLS", jsonPath(classes));
    java.util.regex.Matcher matcher = java.util.regex.Pattern
        .compile("@(ENVELOPE|T|SRC|CLS)@").matcher(documentTemplate);
    StringBuilder document = new StringBuilder();
    while (matcher.find()) {
      matcher.appendReplacement(document,
          java.util.regex.Matcher.quoteReplacement(tokens.get(matcher.group(1))));
    }
    matcher.appendTail(document);
    return document.toString();
  }

  // ---------------------------------------------------------------------
  // Machinery: compile stubs + harness + fixture sources in a tmpdir
  // (outside target/, F9/R2-7), boot the mini container, run capture.
  // ---------------------------------------------------------------------

  /** One cell's fixture: stub set, app sources, bean registrations. */
  private static final class Fixture {
    private final List<String> sources = new ArrayList<>();
    private final List<String> excludedStubs = new ArrayList<>();
    private final List<Object[]> beans = new ArrayList<>();
    private String appPackages = "demo";
    private boolean contextNull;
    private boolean factoryLookupFails;
    private boolean instanceRunFailsWithClassNotFound;
    private String outputOverride;
    private final List<String> extraArgs = new ArrayList<>();

    /** PR-315 review (H10c): the stub instance run() throws a bare
     *  ClassNotFoundException after the modern handles resolved. */
    Fixture instanceRunFailsWithClassNotFound() {
      this.instanceRunFailsWithClassNotFound = true;
      return this;
    }

    Fixture sources(String... files) {
      sources.addAll(List.of(files));
      return this;
    }

    Fixture appPackages(String packages) {
      appPackages = packages;
      return this;
    }

    Fixture excludeStub(String relativePath) {
      excludedStubs.add(relativePath);
      return this;
    }

    Fixture contextNull(boolean value) {
      contextNull = value;
      return this;
    }

    /** CodeRabbit round-14: the context's getBeanFactory throws. */
    Fixture factoryLookupFails(boolean value) {
      factoryLookupFails = value;
      return this;
    }

    /** PLAN-269 round-7: run the capture against this --output spelling
     *  (H55 pins the relative-path atomic write). */
    Fixture outputOverride(String value) {
      outputOverride = value;
      return this;
    }

    Fixture extraArgs(String... args) {
      extraArgs.addAll(List.of(args));
      return this;
    }

    Fixture bean(String name, String type, String[] dependencies) {
      return addRegistration(name, type, dependencies, "singleton");
    }

    Fixture producer(String name, String type, String factoryBean, String factoryMethod) {
      return producer(name, type, factoryBean, factoryMethod, new String[0]);
    }

    /** PLAN-269: producer rows carry their factory-method edges. */
    Fixture producer(String name, String type, String factoryBean, String factoryMethod,
        String[] dependencies) {
      Object[] row = {name, type, dependencies, "producer", factoryBean, factoryMethod, null};
      beans.add(row);
      return this;
    }

    /** PLAN-269 CR2: a static @Bean product (config class, no factory bean). */
    Fixture staticProducer(String name, String type, String factoryMethod,
        String configClass, String[] dependencies) {
      Object[] row = {name, type, dependencies, "staticProducer", configClass, factoryMethod,
          null};
      beans.add(row);
      return this;
    }

    /** PLAN-269 CR1: getType returns the runtime (proxy) type, the
     *  definition carries the source class. */
    Fixture proxied(String name, String runtimeType, String definitionClass,
        String[] dependencies) {
      Object[] row = {name, runtimeType, dependencies, "proxied", definitionClass, null, null};
      beans.add(row);
      return this;
    }

    /** PLAN-269 CR7: a registered singleton with no bean definition. */
    Fixture definitionLess(String name, String type, String[] dependencies) {
      Object[] row = {name, type, dependencies, "definitionLess", null, null, null};
      beans.add(row);
      return this;
    }

    /** PLAN-269 CR3: a factory-shaped bean (definition class = the factory
     *  instance class, getType = the product type). */
    Fixture factoryBean(String name, String factoryInstanceClass, String productType,
        boolean instantiated) {
      Object[] row = {name, productType, new String[0], "factory", factoryInstanceClass,
          Boolean.valueOf(instantiated), null};
      beans.add(row);
      return this;
    }

    /** PR-315 review (H29f): a FactoryBean whose product was created and
     *  came back null (Spring's NullBean sentinel under the name). */
    Fixture factoryBeanNullProduct(String name, String factoryInstanceClass,
        String productType, boolean instantiated) {
      Object[] row = {name, productType, new String[0], "factoryNullProduct",
          factoryInstanceClass, Boolean.valueOf(instantiated), null};
      beans.add(row);
      return this;
    }

    /** CodeRabbit round-18: explicitly configured constructor arguments. */
    Fixture configuredCtorArgBean(String name, String type, String[] dependencies) {
      Object[] row = {name, type, dependencies, "configuredCtorArg", null, null, null};
      beans.add(row);
      return this;
    }

    /** CodeRabbit round-23: a child definition inheriting a factory method. */
    Fixture parentFactoryMethod(String name, String type, String factoryMethodName,
        String[] dependencies) {
      Object[] row = {name, type, dependencies, "parentFactoryMethod",
          factoryMethodName, null, null};
      beans.add(row);
      return this;
    }

    /** CodeRabbit round-22: a second lazy definition of the same class. */
    Fixture secondLazyDefinition(String name, String type) {
      Object[] row = {name, type, new String[0], "secondLazy", null, null, null};
      beans.add(row);
      return this;
    }

    /** PR-315 review: an ABSTRACT definition whose bean class is concrete
     *  and whose singleton exists — template-ness on the definition. */
    Fixture abstractTemplate(String name, String type, String[] dependencies) {
      Object[] row = {name, type, dependencies, "abstractTemplate", null, null, null};
      beans.add(row);
      return this;
    }

    /** CodeRabbit round-20: a null-returning producer (NullBean sentinel). */
    Fixture nullBean(String name, String type, String[] dependencies) {
      Object[] row = {name, type, dependencies, "nullBean", null, null, null};
      beans.add(row);
      return this;
    }

    /** CodeRabbit round-19: a child bean with a parent property value. */
    Fixture parentPropertyBean(String name, String type, String[] dependencies,
        String parentName, String propertyName) {
      Object[] row = {name, type, dependencies, "parentProperty", propertyName,
          null, null};
      beans.add(row);
      return this;
    }

    /** CodeRabbit round-18: an explicit property value overriding a setter. */
    Fixture explicitPropertyBean(String name, String type, String[] dependencies,
        String propertyName) {
      Object[] row = {name, type, dependencies, "explicitProperty", propertyName,
          null, null};
      beans.add(row);
      return this;
    }

    /** CodeRabbit round-17: a supplier-created bean. */
    Fixture supplierBean(String name, String type, String[] dependencies) {
      Object[] row = {name, type, dependencies, "supplierBean", null, null, null};
      beans.add(row);
      return this;
    }

    /** CodeRabbit round-17: a supplier-registered FactoryBean instance. */
    Fixture supplierFactoryBean(String name, String productType,
        String declaredClass, String instanceClass) {
      Object[] row = {name, productType, new String[0], "supplierFactory",
          instanceClass, declaredClass, null};
      beans.add(row);
      return this;
    }

    /** CodeRabbit round-10: a @Bean method returning a FactoryBean. */
    Fixture factoryBeanProducer(String name, String productType, String factoryMethod,
        String configClass, String factoryInstanceClass, String[] dependencies,
        boolean instantiated) {
      Object[] row = {name, productType, dependencies, "factoryProducer",
          factoryInstanceClass, Boolean.valueOf(instantiated), configClass,
          factoryMethod};
      beans.add(row);
      return this;
    }

    /** CodeRabbit round-10: a lazy definition with a created factory. */
    Fixture lazyFactoryBean(String name, String factoryInstanceClass,
        String productType) {
      Object[] row = {name, productType, new String[0], "lazyFactory",
          factoryInstanceClass, null, null};
      beans.add(row);
      return this;
    }

    /** PLAN-269 CR6 Rule C: an autowire-candidate=false singleton. */
    Fixture nonAutowireCandidate(String name, String type, String[] dependencies) {
      Object[] row = {name, type, dependencies, "nonCandidate", null, null, null};
      beans.add(row);
      return this;
    }

    Fixture prototype(String name, String type) {
      return addRegistration(name, type, new String[0], "prototype");
    }

    Fixture notInstantiated(String name, String type) {
      return addRegistration(name, type, new String[0], "lazy");
    }

    private Fixture addRegistration(String name, String type, String[] deps, String mode) {
      Object[] row = {name, type, deps, mode, null, null, null};
      beans.add(row);
      return this;
    }
  }

  private JsonNode capture(Fixture fixture) throws Exception {
    CaptureRun run = compileAndBoot(fixture);
    assertEquals(0, run.exitCode(), "capture must succeed");
    assertTrue(Files.exists(run.outputFile()), "a successful capture writes the envelope");
    return JSON.readTree(Files.readString(run.outputFile()));
  }

  private static JsonNode candidateRow(JsonNode envelope, String id) {
    List<JsonNode> rows = candidateRows(envelope, id);
    assertEquals(1, rows.size(), "exactly one candidates row for " + id);
    return rows.get(0);
  }

  private static List<JsonNode> candidateRows(JsonNode envelope, String id) {
    List<JsonNode> rows = new ArrayList<>();
    for (JsonNode row : envelope.path("candidates")) {
      if (id.equals(row.path("id").asText())) {
        rows.add(row);
      }
    }
    return rows;
  }

  private static JsonNode onlyBinding(JsonNode envelope) {
    assertEquals(1, envelope.path("resolvedBindings").size());
    return envelope.path("resolvedBindings").get(0);
  }

  /** One capture execution's observable outcome. */
  private record CaptureRun(int exitCode, Path outputFile, boolean typeLookupInitialized,
      boolean contextClosed, int legacyBoots, boolean headlessEffective) {}

  private CaptureRun compileAndBoot(Fixture fixture) throws Exception {
    Path scratch = Files.createTempDirectory(temp, "capture-");
    // Copy the stub tree (minus per-cell exclusions).
    Path stubRoot = Path.of("src/test/resources/capture/stubs");
    try (Stream<Path> files = Files.walk(stubRoot)) {
      for (Path file : files.filter(Files::isRegularFile).toList()) {
        String relative = stubRoot.relativize(file).toString();
        if (fixture.excludedStubs.contains(relative)) {
          continue;
        }
        Path target = scratch.resolve(relative);
        Files.createDirectories(target.getParent());
        Files.copy(file, target);
      }
    }
    // The harness boots the app main class reflectively: every fixture
    // carries a trivial demo.Application unless it defines one itself.
    boolean hasApplication = fixture.sources.stream()
        .anyMatch(source -> source.contains("class Application"));
    List<String> allSources = new ArrayList<>(fixture.sources);
    if (!hasApplication) {
      allSources.add("package demo;\npublic class Application {}\n");
    }
    // Write the fixture's app sources (path derived from the package decl).
    for (String source : allSources) {
      String packageName = packageNameOf(source);
      String typeName = typeNameOf(source);
      Path file = packageName.isEmpty()
          ? scratch.resolve(typeName + ".java")
          : scratch.resolve(packageName.replace('.', '/') + "/" + typeName + ".java");
      Files.createDirectories(file.getParent());
      Files.writeString(file, source);
    }
    // Compile in TWO passes (PLAN-269 CR9): the harness FIRST, alone, with
    // --release 8 and an EMPTY classpath AND sourcepath — a direct
    // reference from the harness to any Spring stub fails this compile
    // (D1's reflection-only rule enforced mechanically). Then the stubs
    // and fixture sources for execution. Everything lands in the scratch
    // directory outside target/ (F9/R2-7).
    Path harnessSource = Path.of("tools/capture/SpringBindingMetadataCapture.java");
    assertTrue(Files.exists(harnessSource), "harness source must exist: " + harnessSource);
    Path classes = scratch.resolve("classes");
    Files.createDirectories(classes);
    JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
    if (compiler == null) {
      throw new IllegalStateException("a JDK compiler is required for the capture test lane");
    }
    // CodeRabbit round-20: a FRESH EMPTY directory, not "" — OpenJDK 17
    // treats an empty -classpath as the working directory, so a stray
    // compiled stub in the checkout would satisfy a direct reference and
    // pass the standalone check. --release 8 pins the harness's Java-8
    // source floor mechanically (the plan's R8-8 language rule).
    Path emptyClasspath;
    try {
      emptyClasspath = Files.createTempDirectory(temp, "empty-cp-");
    } catch (IOException emptyDirFailure) {
      throw new IllegalStateException(emptyDirFailure);
    }
    try (StandardJavaFileManager fileManager = compiler.getStandardFileManager(null, null, null)) {
      boolean harnessCompiled = compiler.getTask(
          null,
          fileManager,
          null,
          List.of("--release", "8",
              "-classpath", emptyClasspath.toString(),
              "-sourcepath", emptyClasspath.toString(),
              "-d", classes.toString()),
          null,
          fileManager.getJavaFileObjectsFromFiles(List.of(harnessSource.toFile()))).call();
      assertTrue(harnessCompiled,
          "harness must compile standalone against no Spring classes");
    }
    List<Path> stubAndAppSources = new ArrayList<>();
    try (Stream<Path> files = Files.walk(scratch)) {
      files.filter(Files::isRegularFile)
          .filter(file -> !file.startsWith(classes))
          .forEach(stubAndAppSources::add);
    }
    try (StandardJavaFileManager fileManager = compiler.getStandardFileManager(null, null, null)) {
      var units = fileManager.getJavaFileObjectsFromFiles(
          stubAndAppSources.stream().map(Path::toFile).toList());
      boolean compiled = compiler.getTask(
          null,
          fileManager,
          null,
          List.of("--release", "8", "-d", classes.toString()),
          null,
          units).call();
      assertTrue(compiled, "capture lane compilation failed");
    }
    URLClassLoader loader = new URLClassLoader(
        new java.net.URL[] {classes.toUri().toURL()},
        getClass().getClassLoader());
    // Configure the mini container via the stub hook.
    Object factory =
        loader.loadClass("minicontainer.MiniFactory").getDeclaredConstructor().newInstance();
    Method addBean = factory.getClass().getMethod(
        "addBean", String.class, Class.class, boolean.class, boolean.class, String[].class);
    Method addBeanNonCandidate = factory.getClass().getMethod(
        "addBean", String.class, Class.class, boolean.class, boolean.class, String[].class,
        boolean.class);
    Method addProducer = factory.getClass().getMethod(
        "addProducerBean", String.class, Class.class, String.class, String.class,
        String[].class);
    Method addStaticProducer = factory.getClass().getMethod(
        "addStaticProducerBean", String.class, Class.class, String.class, Class.class,
        String[].class);
    Method addProxied = factory.getClass().getMethod(
        "addProxiedBean", String.class, Class.class, Class.class, String[].class);
    Method addDefinitionLess = factory.getClass().getMethod(
        "addDefinitionLessSingleton", String.class, Class.class, String[].class);
    Method addFactoryBean = factory.getClass().getMethod(
        "addFactoryBean", String.class, Class.class, Class.class, boolean.class);
    Method addFactoryBeanReturningNull = factory.getClass().getMethod(
        "addFactoryBeanReturningNull", String.class, Class.class, Class.class,
        boolean.class);
    Method addFactoryBeanProducer = factory.getClass().getMethod(
        "addFactoryBeanProducer", String.class, Class.class, String.class,
        Class.class, Class.class, String[].class, boolean.class);
    Method addLazyFactoryBean = factory.getClass().getMethod(
        "addLazyFactoryBean", String.class, Class.class, Class.class);
    Method addSupplierBean = factory.getClass().getMethod(
        "addSupplierBean", String.class, Class.class, String[].class);
    Method addConfiguredCtorArgBean = factory.getClass().getMethod(
        "addConfiguredCtorArgBean", String.class, Class.class, String[].class);
    Method addExplicitPropertyBean = factory.getClass().getMethod(
        "addExplicitPropertyBean", String.class, Class.class, String[].class,
        String.class);
    Method addParentPropertyBean = factory.getClass().getMethod(
        "addParentPropertyBean", String.class, Class.class, String[].class,
        String.class, String.class);
    Method addNullBean = factory.getClass().getMethod(
        "addNullBean", String.class, Class.class, String[].class);
    Method addSecondLazyDefinition = factory.getClass().getMethod(
        "addSecondLazyDefinition", String.class, Class.class);
    Method addAbstractTemplate = factory.getClass().getMethod(
        "addAbstractTemplate", String.class, Class.class, String[].class);
    Method addParentFactoryMethod = factory.getClass().getMethod(
        "addParentFactoryMethod", String.class, Class.class, String.class,
        String[].class);
    Method addSupplierFactoryBean = factory.getClass().getMethod(
        "addSupplierFactoryBean", String.class, Class.class, Class.class,
        Class.class);
    Method addNotInstantiated = factory.getClass().getMethod(
        "addNotInstantiated", String.class, Class.class);
    for (Object[] row : fixture.beans) {
      String name = (String) row[0];
      Class<?> type = loader.loadClass((String) row[1]);
      String[] deps = (String[]) row[2];
      String mode = (String) row[3];
      if ("producer".equals(mode)) {
        addProducer.invoke(factory, name, type, row[4], row[5], deps);
      } else if ("staticProducer".equals(mode)) {
        addStaticProducer.invoke(factory, name, type, row[5],
            loader.loadClass((String) row[4]), deps);
      } else if ("proxied".equals(mode)) {
        addProxied.invoke(factory, name, type, loader.loadClass((String) row[4]), deps);
      } else if ("definitionLess".equals(mode)) {
        addDefinitionLess.invoke(factory, name, type, deps);
      } else if ("factory".equals(mode)) {
        addFactoryBean.invoke(factory, name, loader.loadClass((String) row[4]), type,
            row[5]);
      } else if ("factoryNullProduct".equals(mode)) {
        addFactoryBeanReturningNull.invoke(factory, name,
            loader.loadClass((String) row[4]), type, row[5]);
      } else if ("factoryProducer".equals(mode)) {
        addFactoryBeanProducer.invoke(factory, name, type, row[7],
            loader.loadClass((String) row[6]), loader.loadClass((String) row[4]),
            deps, row[5]);
      } else if ("lazyFactory".equals(mode)) {
        addLazyFactoryBean.invoke(factory, name,
            loader.loadClass((String) row[4]), type);
      } else if ("supplierBean".equals(mode)) {
        addSupplierBean.invoke(factory, name, type, deps);
      } else if ("configuredCtorArg".equals(mode)) {
        addConfiguredCtorArgBean.invoke(factory, name, type, deps);
      } else if ("explicitProperty".equals(mode)) {
        addExplicitPropertyBean.invoke(factory, name, type, deps, row[4]);
      } else if ("parentProperty".equals(mode)) {
        addParentPropertyBean.invoke(factory, name, type, deps, "parentDef",
            row[4]);
      } else if ("nullBean".equals(mode)) {
        addNullBean.invoke(factory, name, type, deps);
      } else if ("secondLazy".equals(mode)) {
        addSecondLazyDefinition.invoke(factory, name, type);
      } else if ("abstractTemplate".equals(mode)) {
        addAbstractTemplate.invoke(factory, name, type, deps);
      } else if ("parentFactoryMethod".equals(mode)) {
        addParentFactoryMethod.invoke(factory, name, type, row[4], deps);
      } else if ("supplierFactory".equals(mode)) {
        addSupplierFactoryBean.invoke(factory, name, type,
            loader.loadClass((String) row[5]), loader.loadClass((String) row[4]));
      } else if ("nonCandidate".equals(mode)) {
        addBeanNonCandidate.invoke(factory, name, type, true, false, deps, false);
      } else if ("lazy".equals(mode)) {
        addNotInstantiated.invoke(factory, name, type);
      } else if ("prototype".equals(mode)) {
        addBean.invoke(factory, name, type, false, false, deps);
      } else {
        addBean.invoke(factory, name, type, true, false, deps);
      }
    }
    Object context = null;
    if (fixture.factoryLookupFails) {
      context = loader.loadClass("minicontainer.ClosableFailingContext")
          .getDeclaredConstructor().newInstance();
    } else if (!fixture.contextNull) {
      context = loader.loadClass("minicontainer.MiniContext")
          .getDeclaredConstructor(loader.loadClass("minicontainer.MiniFactory"))
          .newInstance(factory);
    }
    Field contextHook = loader.loadClass("org.springframework.boot.CaptureControl")
        .getField("CONTEXT");
    contextHook.set(null, context);
    Class<?> springAppStub = loader.loadClass("org.springframework.boot.SpringApplication");
    springAppStub.getField("STATIC_RUN_COUNT").setInt(null, 0);
    springAppStub.getField("LAST_SET_WEB_APPLICATION_TYPE").set(null, null);
    springAppStub.getField("EFFECTIVE_WEB_APPLICATION_TYPE").set(null, null);
    Class<?> captureControlStub = loader.loadClass("org.springframework.boot.CaptureControl");
    captureControlStub.getField("INSTANCE_RUN_FAILURE").set(null, null);
    if (fixture.instanceRunFailsWithClassNotFound) {
      // A starting listener propagating a bare ClassNotFoundException —
      // wrapped by the harness's reflection as InvocationTargetException.
      captureControlStub.getField("INSTANCE_RUN_FAILURE").set(null,
          new ClassNotFoundException("simulated starting-listener failure"));
    }

    Path outputFile = fixture.outputOverride != null
        ? java.nio.file.Paths.get(fixture.outputOverride) : temp.resolve("bindings.json");
    Files.deleteIfExists(outputFile);
    // The harness prints its failure message to System.err (visible in the
    // surefire log); the cell assertions pin the exit code and the absent
    // file — a process-global System.err swap would race the parallel
    // test methods, so stderr is not captured mechanically.
    Method runCapture = loader.loadClass("SpringBindingMetadataCapture")
        .getMethod("runCapture", String[].class);
    List<String> allArgs = new ArrayList<>();
    allArgs.add("demo.Application");
    allArgs.add("--output=" + outputFile);
    allArgs.add("--app-packages=" + fixture.appPackages);
    allArgs.addAll(fixture.extraArgs);
    int exit = (Integer) runCapture.invoke(null,
        (Object) allArgs.toArray(new String[0]));
    boolean typeLookupInitialized =
        (Boolean) loader.loadClass("minicontainer.MiniFactory")
            .getField("TYPE_LOOKUP_INITIALIZED").get(null);
    boolean contextClosed = false;
    if (fixture.factoryLookupFails) {
      contextClosed =
          (Boolean) loader.loadClass("minicontainer.ClosableFailingContext")
              .getField("CLOSED").get(null);
    }
    int legacyBoots =
        springAppStub.getField("STATIC_RUN_COUNT").getInt(null);
    Object effectiveType =
        springAppStub.getField("EFFECTIVE_WEB_APPLICATION_TYPE").get(null);
    boolean headlessEffective = effectiveType != null
        && "NONE".equals(((Enum<?>) effectiveType).name());
    return new CaptureRun(exit, outputFile, typeLookupInitialized, contextClosed,
        legacyBoots, headlessEffective);
  }

  private static String packageNameOf(String source) {
    java.util.regex.Matcher matcher =
        java.util.regex.Pattern.compile("package\\s+([\\w.]+)\\s*;").matcher(source);
    return matcher.find() ? matcher.group(1) : "";
  }

  private static String typeNameOf(String source) {
    // [$\w]+: legal Java identifiers may contain '$' (H26/H33a fixtures).
    java.util.regex.Matcher matcher = java.util.regex.Pattern
        .compile("(?:class|interface|record|enum)\\s+([$\\w]+)").matcher(source);
    assertTrue(matcher.find());
    return matcher.group(1);
  }
}
