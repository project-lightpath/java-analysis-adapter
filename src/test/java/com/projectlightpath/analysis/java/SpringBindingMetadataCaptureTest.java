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
    assertEquals(0, binding.path("parameterIndex").asInt());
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
    // R3-2: the fixture registers a type-matching instantiated singleton
    // AND the dependency edge, so ONLY isBindableShape's provider rule
    // prevents the binding row.
    JsonNode envelope = capture(new Fixture()
        .bean("providerService", "demo.ProviderService",
            new String[] {"providerImpl"})
        .bean("providerImpl", "demo.ProviderImpl", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Provider {}\n",
            "package demo;\n"
                + "public class ProviderImpl implements Provider {}\n",
            "package demo;\n"
                + "public class ProviderService {\n"
                + "  public ProviderService(Provider provider) {}\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size());
  }

  @Test
  void h8CollectionParameterAbstains() throws Exception {
    JsonNode envelope = capture(new Fixture()
        .bean("listService", "demo.ListService",
            new String[] {"itemList"})
        .bean("itemList", "java.util.ArrayList", new String[0])
        .sources(
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class ListService {\n"
                + "  public ListService(List<Object> items) {}\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size());
  }

  @Test
  void h9GenericParameterTypeIsErased() throws Exception {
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
    assertEquals("demo.GenericRepository",
        onlyBinding(envelope).path("injectionType").asText());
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
    JsonNode envelope = capture(new Fixture()
        .bean("accountRepository", "demo.AccountRepository", new String[0])
        .sources(
            "package demo;\n"
                + "public interface BaseRepository extends\n"
                + "    org.springframework.data.repository.Repository {}\n",
            "package demo;\n"
                + "public interface AccountRepository extends BaseRepository {}\n")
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

  /** A minimal but complete 0.2.0 context document embedding the envelope. */
  private String minimalContextDocument(JsonNode envelope, Path sourceRoot, Path classes,
      Path dependency) {
    return """
        {
          "schemaVersion": "0.2.0",
          "contextDigest": "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
          "id": "capture-roundtrip",
          "fixtureId": "capture-roundtrip",
          "fixture": {"id": "capture-roundtrip", "javaRelease": 17, "repositoryPath": "%s"},
          "profile": {"id": "capture-roundtrip", "version": "1.0.0", "digest": "profile-digest"},
          "application": {"id": "capture-roundtrip", "name": "Capture",
            "repository": "https://github.com/example/app"},
          "framework": "spring-boot",
          "frameworkVersion": "2.7.18",
          "javaRelease": 17,
          "repositoryRoot": "%s",
          "sourceRevision": "0123456789012345678901234567890123456789",
          "selectedProfile": "default",
          "analysisScope": "production",
          "sourceRoots": [{
            "declaredPath": "src/main/java",
            "path": "%s",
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
          "applicationClasses": "%s",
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
        """.formatted(temp, temp, sourceRoot, classes)
            .replace("@ENVELOPE@", envelope.toString());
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
    private final List<String> extraArgs = new ArrayList<>();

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

    Fixture extraArgs(String... args) {
      extraArgs.addAll(List.of(args));
      return this;
    }

    Fixture bean(String name, String type, String[] dependencies) {
      return addRegistration(name, type, dependencies, "singleton", false, false);
    }

    Fixture producer(String name, String type, String factoryBean, String factoryMethod) {
      Object[] row = {name, type, null, "producer", false, false, factoryBean, factoryMethod};
      beans.add(row);
      return this;
    }

    Fixture prototype(String name, String type) {
      return addRegistration(name, type, new String[0], "prototype", false, false);
    }

    Fixture notInstantiated(String name, String type) {
      return addRegistration(name, type, new String[0], "lazy", false, false);
    }

    private Fixture addRegistration(String name, String type, String[] deps,
        String mode, boolean primary, boolean instantiated) {
      Object[] row = {name, type, deps, mode, primary, instantiated, null, null};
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
  private record CaptureRun(int exitCode, Path outputFile) {}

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
    // Compile stubs + app sources + the harness together. The harness
    // compiles against NO Spring classes beyond the stubs in this source
    // set (D1's reflection-only rule); everything lands in the scratch
    // directory outside target/ (F9/R2-7).
    List<Path> sources = new ArrayList<>();
    try (Stream<Path> files = Files.walk(scratch)) {
      sources.addAll(files.filter(Files::isRegularFile).toList());
    }
    Path harnessSource = Path.of("tools/capture/SpringBindingMetadataCapture.java");
    assertTrue(Files.exists(harnessSource), "harness source must exist: " + harnessSource);
    sources.add(harnessSource);
    Path classes = scratch.resolve("classes");
    Files.createDirectories(classes);
    JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
    if (compiler == null) {
      throw new IllegalStateException("a JDK compiler is required for the capture test lane");
    }
    try (StandardJavaFileManager fileManager = compiler.getStandardFileManager(null, null, null)) {
      var units = fileManager.getJavaFileObjectsFromFiles(
          sources.stream().map(Path::toFile).toList());
      // --release 8 pins the harness's Java-8 source floor mechanically
      // (the plan's R8-8 language rule): a record, text block, or switch
      // expression sneaking into the harness fails THIS compile.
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
    Method addProducer = factory.getClass().getMethod(
        "addProducerBean", String.class, Class.class, String.class, String.class);
    Method addNotInstantiated = factory.getClass().getMethod(
        "addNotInstantiated", String.class, Class.class);
    for (Object[] row : fixture.beans) {
      String name = (String) row[0];
      Class<?> type = loader.loadClass((String) row[1]);
      String[] deps = (String[]) row[2];
      String mode = (String) row[3];
      if ("producer".equals(mode)) {
        addProducer.invoke(factory, name, type, row[6], row[7]);
      } else if ("lazy".equals(mode)) {
        addNotInstantiated.invoke(factory, name, type);
      } else if ("prototype".equals(mode)) {
        addBean.invoke(factory, name, type, false, false, deps);
      } else {
        addBean.invoke(factory, name, type, true, false, deps);
      }
    }
    Object context = null;
    if (!fixture.contextNull) {
      context = loader.loadClass("minicontainer.MiniContext")
          .getDeclaredConstructor(loader.loadClass("minicontainer.MiniFactory"))
          .newInstance(factory);
    }
    Field contextHook = loader.loadClass("org.springframework.boot.CaptureControl")
        .getField("CONTEXT");
    contextHook.set(null, context);

    Path outputFile = temp.resolve("bindings.json");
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
    return new CaptureRun(exit, outputFile);
  }

  private static String packageNameOf(String source) {
    java.util.regex.Matcher matcher =
        java.util.regex.Pattern.compile("package\\s+([\\w.]+)\\s*;").matcher(source);
    return matcher.find() ? matcher.group(1) : "";
  }

  private static String typeNameOf(String source) {
    java.util.regex.Matcher matcher = java.util.regex.Pattern
        .compile("(?:class|interface|record|enum)\\s+(\\w+)").matcher(source);
    assertTrue(matcher.find());
    return matcher.group(1);
  }
}
