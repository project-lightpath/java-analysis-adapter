package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The S2 capture-harness lane (issue #372, under #308): boots the capture
 * harness — {@code tools/capture/CaptureMain}, {@code ContainerSurface},
 * {@code CandidateScanner} — through S1's {@code Fixture.harnessSource}
 * integration point and pins the headless boot block, the fail-closed CLI
 * and writer, and the candidate pass at the S2/S3 stacking boundary.
 *
 * <p>Stacking boundary (issue #372): the binding pass does not exist at
 * this boundary, so the S2 versions of {@code h17}, {@code h20},
 * {@code h22}, {@code h52}, {@code h53}, {@code h56b} assert ONLY their
 * candidates-row legs; their binding legs are S3's named legs of these
 * S2-owned cells. {@code h94d}/{@code h94e} discriminate through the
 * candidates row only. Factory-shaped beans (FactoryBean definitions,
 * FactoryBean-returning producers, supplier-registered factory
 * instances) route to the S5 factory-product observability rule
 * (issue #375) — this lane's fixtures carry none, so its verdicts are
 * unchanged (the S5 GREEN receipt).
 *
 * <p>The harness sources are read from the SOURCE tree (surefire's
 * working directory is the module basedir), never the copied
 * target/test-classes tree (AGENTS #231 stale-fixture lesson).
 */
class BootAndCandidateLaneTest {

  @TempDir Path temp;

  private static final ObjectMapper JSON = new ObjectMapper();

  /** The six harness files (S3 widened the S2 trio, issue #373, and S5
   *  added FactoryProductRules, issue #375 — the PLAN-373 sanctioned-edit
   *  precedent): CandidateScanner references BindingScanner and
   *  FactoryProductRules, and the lane's empty-classpath compile fails
   *  any harness file not in this list — the additions are
   *  behavior-neutral for this lane's fixtures (no S2 fixture is
   *  factory-shaped; verified zero-verdict-change by the PLAN-375
   *  blast-radius pass). */
  private static final List<Path> HARNESS = List.of(
      Path.of("tools/capture/CaptureMain.java"),
      Path.of("tools/capture/ContainerSurface.java"),
      Path.of("tools/capture/CandidateScanner.java"),
      Path.of("tools/capture/BindingScanner.java"),
      Path.of("tools/capture/GenericQualifierMatcher.java"),
      Path.of("tools/capture/FactoryProductRules.java"));

  /** The legacy-only Boot surface (an old Boot without the instance
   *  API): only the static run exists, so the harness's modern LOOKUP
   *  fails and the legacy entry point boots — the positive leg of the
   *  fallback-ordering contract (h10d). Lane-owned on purpose: S1's stub
   *  tree keeps its modern surface. */
  private static final String LEGACY_BOOT_SURFACE = """
      package org.springframework.boot;

      public final class SpringApplication {

        public static WebApplicationType EFFECTIVE_WEB_APPLICATION_TYPE;

        public static int STATIC_RUN_COUNT;

        public static Object run(Class<?> primarySource, String[] args) {
          STATIC_RUN_COUNT = STATIC_RUN_COUNT + 1;
          EFFECTIVE_WEB_APPLICATION_TYPE = WebApplicationType.SERVLET;
          if (args != null) {
            for (String arg : args) {
              if ("--spring.main.web-application-type=none".equals(arg)) {
                EFFECTIVE_WEB_APPLICATION_TYPE = WebApplicationType.NONE;
              }
            }
          }
          return CaptureControl.CONTEXT;
        }
      }
      """;

  private static CaptureLaneSupport.Fixture harnessFixture() {
    return new CaptureLaneSupport.Fixture()
        .harnessSource(HARNESS.toArray(Path[]::new));
  }

  /** Runs the harness and parses the written envelope; asserts success. */
  private JsonNode capture(CaptureLaneSupport.Fixture fixture) throws Exception {
    try (CaptureLaneSupport.BootSession session =
        CaptureLaneSupport.compileAndBoot(fixture, temp)) {
      assertEquals(0, session.run.exitCode(), "capture must succeed");
      return JSON.readTree(Files.readString(session.run.outputFile()));
    }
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

  private static JsonNode candidateRow(JsonNode envelope, String id) {
    List<JsonNode> rows = candidateRows(envelope, id);
    assertEquals(1, rows.size(), "exactly one candidates row for '" + id + "'");
    return rows.get(0);
  }

  // ---------------------------------------------------------------------
  // Boundary/boot cells (receipts: #315 threads 4962696365/4962696371).
  // ---------------------------------------------------------------------

  @Test
  void h10RefreshFailureReturnsNonZeroAndWritesNoFile() throws Exception {
    try (CaptureLaneSupport.BootSession session = CaptureLaneSupport.compileAndBoot(
        harnessFixture()
            .sources("package demo;\npublic class Application {}\n")
            .appPackages("demo")
            .contextNull(true), temp)) {
      assertEquals(1, session.run.exitCode(),
          "a failed refresh returns non-zero");
      assertFalse(Files.exists(session.run.outputFile()),
          "a failed capture must write no file");
    }
  }

  /** H10b: the stub models the hostile case — an application property
   *  supplying servlet during run() — so headlessness must ride the run
   *  argument, never the programmatic setter (the setter does not outrank
   *  property sources). */
  @Test
  void h10bHeadlessBootHoldsThroughEnvironmentBinding() throws Exception {
    try (CaptureLaneSupport.BootSession session = CaptureLaneSupport.compileAndBoot(
        harnessFixture()
            .bean("repo", "demo.Repo", new String[0])
            .sources("package demo;\npublic interface Repo {}\n")
            .appPackages("demo"), temp)) {
      assertEquals(0, session.run.exitCode(), "capture must succeed");
      assertTrue(session.run.headlessEffective(),
          "the effective web application type must be NONE: spring.main "
              + "property binding during run() overrides the programmatic "
              + "setter, so headlessness must ride a run argument");
    }
  }

  /** H10c: a startup failure AFTER the modern API resolved must never
   *  re-boot the legacy entry point — a starting listener's bare
   *  ClassNotFoundException arrives as the cause of an
   *  InvocationTargetException, and startup effects already happened. */
  @Test
  void h10cStartupFailureNeverRebootsLegacy() throws Exception {
    try (CaptureLaneSupport.BootSession session = CaptureLaneSupport.compileAndBoot(
        harnessFixture()
            .bean("repo", "demo.Repo", new String[0])
            .sources("package demo;\npublic interface Repo {}\n")
            .appPackages("demo")
            .instanceRunFailsWithClassNotFound(), temp)) {
      assertEquals(1, session.run.exitCode(),
          "a startup failure must fail the capture, not retry the boot");
      assertEquals(0, session.run.legacyBoots(),
          "the legacy entry point must never boot after startup effects");
      assertFalse(Files.exists(session.run.outputFile()),
          "a failed capture must write no file");
    }
  }

  /** H10d (spec-derived addition): only a LOOKUP failure takes the
   *  legacy entry point. With the legacy-only Boot surface the modern
   *  constructor lookup fails before any startup code runs, the legacy
   *  static run boots exactly once, and the capture still succeeds —
   *  headlessness riding the run argument there too. */
  @Test
  void h10dLegacyFallbackWhenModernLookupMissing() throws Exception {
    try (CaptureLaneSupport.BootSession session = CaptureLaneSupport.compileAndBoot(
        harnessFixture()
            .replaceStub("org/springframework/boot/SpringApplication.java",
                LEGACY_BOOT_SURFACE)
            .bean("repo", "demo.Repo", new String[0])
            .sources("package demo;\npublic interface Repo {}\n")
            .appPackages("demo"), temp)) {
      assertEquals(0, session.run.exitCode(), "the legacy boot captures");
      assertEquals(1, session.run.legacyBoots(),
          "the legacy entry point boots exactly once after the lookup failure");
      assertTrue(session.run.headlessEffective(),
          "the legacy path's run argument makes the EFFECTIVE type NONE");
      JsonNode envelope = JSON.readTree(Files.readString(session.run.outputFile()));
      assertEquals(1, envelope.path("candidates").size());
    }
  }

  // ---------------------------------------------------------------------
  // H11 — the fail-closed gate and its boundary probes (empirically
  // derived, never inspection-verified arithmetic).
  // ---------------------------------------------------------------------

  @Test
  void h11EmptyPackageListMatchesNothing() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("accountService", "demo.AccountService", new String[0])
        .sources("package demo;\npublic class AccountService {}\n")
        .appPackages(""));
    assertEquals(0, envelope.path("candidates").size(),
        "an empty package list matches nothing (fail closed)");
  }

  @Test
  void h11DefaultPackageClassIsOutsideTheGate() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("plainBean", "PlainBean", new String[0])
        .sources("public class PlainBean {}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("candidates").size(),
        "a dot-less (default-package) class name is outside the gate"
            + " even against a non-empty package list");
  }

  @Test
  void h11SingleCharacterPackageAndClassNameEmitRows() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("b", "a.B", new String[0])
        .sources("package a;\npublic class B {}\n")
        .appPackages("a"));
    assertEquals(1, envelope.path("candidates").size());
    assertEquals("a.B",
        envelope.path("candidates").get(0).path("candidateType").asText());
  }

  /** The gate's own package-prefix boundary, probed in BOTH directions. */
  @Test
  void h11PackagePrefixOverlapExcludes() throws Exception {
    JsonNode shorter = capture(harnessFixture()
        .bean("x", "demo.X", new String[0])
        .sources("package demo;\npublic class X {}\n")
        .appPackages("dem"));
    assertEquals(0, shorter.path("candidates").size(),
        "'dem' must not match package 'demo' (startsWith('dem.') is false)");

    JsonNode longer = capture(harnessFixture()
        .bean("y", "demox.Y", new String[0])
        .sources("package demox;\npublic class Y {}\n")
        .appPackages("demo"));
    assertEquals(0, longer.path("candidates").size(),
        "'demo' must not match package 'demox' (prefix without the dot boundary)");
  }

  /** An unknown -- option aborts with usage instead of passing silently. */
  @Test
  void h11UnknownOptionFailsClosed() throws Exception {
    try (CaptureLaneSupport.BootSession session = CaptureLaneSupport.compileAndBoot(
        harnessFixture()
            .sources("package demo;\npublic class Application {}\n")
            .appPackages("demo")
            .extraArgs("--app-package=demo"), temp)) {
      assertEquals(2, session.run.exitCode(),
          "a typo'd option must fail closed with the usage exit code");
      assertFalse(Files.exists(session.run.outputFile()));
      assertEquals(0, session.run.legacyBoots(),
          "argument parsing fails before any boot runs");
    }
  }

  @Test
  void h11BeanNameThatIsAPackagePrefixOfAnotherBeanEmitsBothRows() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("demo.Widget", "demo.WidgetOne", new String[0])
        .bean("demoWidget", "demo.WidgetTwo", new String[0])
        .sources(
            "package demo;\npublic class WidgetOne {}\n",
            "package demo;\npublic class WidgetTwo {}\n")
        .appPackages("demo"));
    assertEquals(2, envelope.path("candidates").size());
    assertEquals("demo.Widget",
        envelope.path("candidates").get(0).path("id").asText());
    assertEquals("demoWidget",
        envelope.path("candidates").get(1).path("id").asText());
  }

  // ---------------------------------------------------------------------
  // Candidate rows / identity (receipts: #315 threads 4962696385,
  // 4962696398, 4969623950 for the merged-definition reads).
  // ---------------------------------------------------------------------

  @Test
  void h2ComponentCandidateRow() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("accountService", "demo.AccountService", new String[0])
        .sources("package demo;\npublic class AccountService {}\n")
        .appPackages("demo"));
    JsonNode row = candidateRow(envelope, "accountService");
    assertEquals("component", row.path("kind").asText());
    assertEquals("accountService", row.path("id").asText());
    assertEquals("demo.AccountService", row.path("candidateType").asText());
    assertTrue(row.path("active").asBoolean());
    assertFalse(row.path("primary").asBoolean());
  }

  @Test
  void h3ProducerBeanRow() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("config", "demo.Config", new String[0])
        .producer("widget", "demo.Widget", "config", "widget", new String[0])
        .sources(
            "package demo;\npublic class Config {}\n",
            "package demo;\npublic class Widget {}\n")
        .appPackages("demo"));
    JsonNode row = candidateRow(envelope, "widget");
    assertEquals("producer", row.path("kind").asText());
    assertEquals("demo.Widget", row.path("candidateType").asText());
    assertEquals("demo.Config", row.path("declaringType").asText());
    assertEquals("widget", row.path("producerMethod").asText());
  }

  /** The CANDIDATES row's $-nested spelling; the owner-side spelling
   *  cell (h14) is S3's. */
  @Test
  void h15NestedCandidateTypeIsDotSpelled() throws Exception {
    JsonNode envelope = capture(harnessFixture()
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

  @Test
  void h16RepositoryGatePicksTheRepositoryInterface() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("accountRepository", "demo.JpaAccountRepository", new String[0])
        .sources(
            "package demo;\npublic interface CustomBase {}\n",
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

  /** The getType fallback leg when the Repository marker is not loadable. */
  @Test
  void h16bGetTypeFallbackWithoutTheRepositoryMarker() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("accountRepository", "demo.AccountRepository", new String[0])
        .sources("package demo;\npublic interface AccountRepository {}\n")
        .appPackages("demo")
        .excludeStub("org/springframework/data/repository/Repository.java"));
    JsonNode row = candidateRow(envelope, "accountRepository");
    assertEquals("demo.AccountRepository", row.path("candidateType").asText());
    assertEquals("component", row.path("kind").asText());
  }

  /** Two app-package interfaces with the gate unavailable — abstain
   *  rather than guess which one is the repository contract. */
  @Test
  void h21AmbiguousInterfacesWithoutTheGateAbstain() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("multiBean", "demo.MultiBean", new String[0])
        .sources(
            "package demo;\npublic interface Left {}\n",
            "package demo;\npublic interface Right {}\n",
            "package demo;\npublic class MultiBean implements Left, Right {}\n")
        .appPackages("demo")
        .excludeStub("org/springframework/data/repository/Repository.java"));
    assertEquals(0, envelope.path("candidates").size());
  }

  /** S2 stacking boundary: candidates-row leg only. The binding legs
   *  (binding rows emitted and inert against a framework bean) are S3's
   *  named legs of this cell. */
  @Test
  void h22FrameworkBeanBindingIsEmittedInert() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("consumer", "demo.FrameworkConsumer", new String[0])
        .bean("widget", "org.other.Widget", new String[0])
        .sources(
            "package org.other;\npublic class Widget {}\n",
            "package demo;\n"
                + "public class FrameworkConsumer {\n"
                + "  public FrameworkConsumer(org.other.Widget widget) {}\n"
                + "}\n")
        .appPackages("demo"));
    assertTrue(candidateRows(envelope, "widget").isEmpty(),
        "an out-of-app-package bean must have no candidates row (inert"
            + " by construction)");
    assertEquals(1, candidateRows(envelope, "consumer").size(),
        "the app-package consumer keeps its candidates row");
  }

  /** A JDK-proxied app service is gated on its SOURCE class (the
   *  definition class), not the proxy class. */
  @Test
  void h26JdkProxiedServiceRecoversSourceIdentity() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .proxied("service", "proxy.$Proxy12", "demo.Service", new String[0])
        .sources(
            "package proxy;\npublic class $Proxy12 {}\n",
            "package demo;\npublic class Service {}\n")
        .appPackages("demo"));
    assertEquals("demo.Service",
        candidateRow(envelope, "service").path("candidateType").asText());
  }

  /** A static @Bean product's identity is the PRODUCT (the declared
   *  return), with the configuration class recovered as declaringType. */
  @Test
  void h27StaticProducerIdentityIsTheProduct() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("config", "demo.Config", new String[0])
        .staticProducer("widget", "demo.Widget", "widget", "demo.Config",
            new String[0])
        .sources(
            "package demo;\n"
                + "public class Config {\n"
                + "  public static Widget widget() { return new Widget(); }\n"
                + "}\n",
            "package demo;\npublic class Widget {}\n")
        .appPackages("demo"));
    JsonNode row = candidateRow(envelope, "widget");
    assertEquals("producer", row.path("kind").asText());
    assertEquals("demo.Widget", row.path("candidateType").asText());
    assertEquals("demo.Config", row.path("declaringType").asText());
    assertEquals("widget", row.path("producerMethod").asText());
  }

  /** The declaringType walk recovers demo.Config from a class literally
   *  named Config$$EnhancerBySpringCGLIB$$abc. */
  @Test
  void h28EnhancedConfigClassWalksToTheSourceConfig() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("config", "demo.Config$$EnhancerBySpringCGLIB$$abc", new String[0])
        .producer("widget", "demo.Widget", "config", "widget", new String[0])
        .sources(
            "package demo;\npublic class Config {}\n",
            "package demo;\n"
                + "public class Config$$EnhancerBySpringCGLIB$$abc extends Config {}\n",
            "package demo;\npublic class Widget {}\n")
        .appPackages("demo"));
    assertEquals("demo.Config",
        candidateRow(envelope, "widget").path("declaringType").asText());
  }

  /** A user class legally named A$$B still emits its normalized identity
   *  (the CGLIB markers require the full token). */
  @Test
  void h33aUserNamedDoubleDollarClassEmits() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("weird", "demo.A$$B", new String[0])
        .sources("package demo;\npublic class A$$B {}\n")
        .appPackages("demo"));
    JsonNode row = candidateRow(envelope, "weird");
    // F4 normalization replaces every '$' with '.', so the row's spelling
    // is demo.A..B — the pre-existing F4 gap this cell documents; the pin
    // is that the row EMITS at all.
    assertEquals("demo.A..B", row.path("candidateType").asText());
  }

  /** A nested Outer$Inner @Bean product emits its .-spelled identity. */
  @Test
  void h33bNestedProductIdentityIsDotSpelled() throws Exception {
    JsonNode envelope = capture(harnessFixture()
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
    assertEquals("demo.Outer.Inner",
        candidateRow(envelope, "inner").path("candidateType").asText());
  }

  /** A declaring class whose walk reaches java.lang.Object omits
   *  declaringType rather than serializing a generated name (declared
   *  residual: the #315 tracker link lives in the harness javadoc). */
  @Test
  void h33cObjectWalkOmitsDeclaringType() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("enh", "demo.Widget$$EnhancerBySpringCGLIB$$xyz", new String[0])
        .producer("product", "demo.Product", "enh", "make", new String[0])
        .sources(
            "package demo;\npublic class Widget$$EnhancerBySpringCGLIB$$xyz {}\n",
            "package demo;\npublic class Product {}\n")
        .appPackages("demo"));
    JsonNode row = candidateRow(envelope, "product");
    assertTrue(row.path("declaringType").isMissingNode()
            || row.path("declaringType").isNull(),
        "no declaringType when the walk finds no non-generated ancestor");
    assertEquals("make", row.path("producerMethod").asText());
  }

  /** S2 stacking boundary: candidates-row leg only. The binding legs are
   *  S3's named legs of this cell. */
  @Test
  void h52ProducerIdentityIsTheDeclaredReturnType() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("config", "demo.Config", new String[0])
        .producer("gateway", "demo.StripeGateway", "config", "gateway",
            new String[0])
        .sources(
            "package demo;\npublic interface Gateway {}\n",
            "package demo;\npublic class StripeGateway implements Gateway {}\n",
            "package demo;\n"
                + "public class Config {\n"
                + "  public Gateway gateway() { return new StripeGateway(); }\n"
                + "}\n")
        .appPackages("demo"));
    JsonNode row = candidateRow(envelope, "gateway");
    assertEquals("producer", row.path("kind").asText());
    assertEquals("demo.Gateway", row.path("candidateType").asText(),
        "the DECLARED return type is the producer identity");
    assertEquals("demo.Config", row.path("declaringType").asText());
  }

  /** S2 stacking boundary: candidates-row legs only (the enhanced config
   *  bean's own candidates row and the producer row). The binding legs
   *  are S3's named legs of this cell. */
  @Test
  void h53EnhancedConfigurationBeanRecoversSourceClass() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("config", "demo.Config$$EnhancerBySpringCGLIB$$abc", new String[0])
        .producer("widget", "demo.Widget", "config", "widget", new String[0])
        .sources(
            "package demo;\npublic class Config {}\n",
            "package demo;\n"
                + "public class Config$$EnhancerBySpringCGLIB$$abc extends Config {\n"
                + "  public Widget widget() { return new Widget(); }\n"
                + "}\n",
            "package demo;\npublic class Widget {}\n")
        .appPackages("demo"));
    assertEquals("demo.Config",
        candidateRow(envelope, "config").path("candidateType").asText(),
        "the enhanced configuration bean recovers its source identity");
    JsonNode widgetRow = candidateRow(envelope, "widget");
    assertEquals("demo.Widget", widgetRow.path("candidateType").asText());
    assertEquals("demo.Config", widgetRow.path("declaringType").asText());
  }

  /** A producer declared to return a CONCRETE repository implementation
   *  keeps the declared return type as candidateType — the
   *  repository-interface selection rewrites only component-scanned
   *  beans. */
  @Test
  void h54ConcreteRepositoryProducerKeepsDeclaredReturn() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("config", "demo.Config", new String[0])
        .staticProducer("accountRepository", "demo.JpaAccountRepository",
            "accountRepository", "demo.Config", new String[0])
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
                + "}\n")
        .appPackages("demo"));
    JsonNode row = candidateRow(envelope, "accountRepository");
    assertEquals("demo.JpaAccountRepository", row.path("candidateType").asText());
    assertEquals("producer", row.path("kind").asText());
  }

  /** The package gate applies to the DECLARED producer identity: a
   *  producer declared as vendor.Gateway returning a demo.StripeGateway
   *  is OUTSIDE --app-packages=demo. */
  @Test
  void h56PackageGateUsesTheDeclaredProducerIdentity() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("config", "demo.Config", new String[0])
        .producer("gateway", "demo.StripeGateway", "config", "gateway",
            new String[0])
        .sources(
            "package vendor;\npublic interface Gateway {}\n",
            "package demo;\npublic class StripeGateway implements vendor.Gateway {}\n",
            "package demo;\n"
                + "public class Config {\n"
                + "  public vendor.Gateway gateway() { return new StripeGateway(); }\n"
                + "}\n")
        .appPackages("demo"));
    assertTrue(candidateRows(envelope, "gateway").isEmpty(),
        "a declared identity outside the app packages must emit no row");
  }

  /** CodeRabbit thread 5009467010 (MAJOR, the false-DEFINITE class):
   *  Spring 5.3.31 discovers @Bean methods on configuration SUPERCLASSES
   *  (ConfigurationClassParser), but Java's getMethods() returns only
   *  public methods — a protected inherited producer must not fall back
   *  to the runtime product class (that fallback fabricated a
   *  demo.StripeGateway row behind a vendor.Gateway declaration, inside
   *  the gate). The declared identity resolves through the hierarchy:
   *  outside the gate it abstains, inside it emits. */
  @Test
  void h52cInheritedProducerDeclarationResolvesThroughHierarchy() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("config", "demo.Config", new String[0])
        .staticProducer("gateway", "demo.StripeGateway", "gateway",
            "demo.Config", new String[0])
        .staticProducer("widget", "demo.Widget", "widget", "demo.Config",
            new String[0])
        .sources(
            "package vendor;\npublic interface Gateway {}\n",
            "package demo;\npublic class StripeGateway {}\n",
            "package demo;\npublic class Widget {}\n",
            "package demo;\n"
                + "public class BaseConfig {\n"
                + "  protected static vendor.Gateway gateway() { return null; }\n"
                + "  protected static Widget widget() { return new Widget(); }\n"
                + "}\n",
            "package demo;\npublic class Config extends BaseConfig {}\n")
        .appPackages("demo"));
    assertTrue(candidateRows(envelope, "gateway").isEmpty(),
        "an inherited producer declared OUTSIDE the app packages abstains:"
            + " the runtime product class must never become the identity");
    JsonNode widgetRow = candidateRow(envelope, "widget");
    assertEquals("demo.Widget", widgetRow.path("candidateType").asText(),
        "an inherited producer declared INSIDE the app packages emits its"
            + " declared return type found through the hierarchy");
    assertEquals("producer", widgetRow.path("kind").asText());
  }

  /** CodeRabbit thread 5009467002 (Minor): a generic-interface producer
   *  implementation carries a compiler BRIDGE method with the erased
   *  return type — reflection exposes both, and the disagreement check
   *  marked the single producer ambiguous. Bridge/synthetic methods are
   *  excluded (Spring 5.3.31's factory-method candidate filter excludes
   *  them too); genuine overloads keep the ambiguity abstention. */
  @Test
  void h52dGenericInterfaceProducerBridgeIsNotAmbiguity() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("config", "demo.Config", new String[0])
        .producer("made", "demo.Widget", "config", "make", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Maker<T> {\n"
                + "  T make();\n"
                + "}\n",
            "package demo;\npublic class Widget {}\n",
            "package demo;\n"
                + "public class Config implements Maker<Widget> {\n"
                + "  public Widget make() { return new Widget(); }\n"
                + "}\n")
        .appPackages("demo"));
    JsonNode row = candidateRow(envelope, "made");
    assertEquals("demo.Widget", row.path("candidateType").asText(),
        "the bridge method's erased Object return must not make the single"
            + " producer ambiguous");
    assertEquals("producer", row.path("kind").asText());
  }

  /** CodeRabbit thread 5009793604 (Minor, the false-DEFINITE class): a
   *  JDK-proxied CONFIG bean — getType returns a real
   *  java.lang.reflect.Proxy class whose sourceClass walk lands on
   *  java.lang.reflect.Proxy — must recover its source interface from the
   *  definition, both for declaringType and for the producer-declaration
   *  lookup; the runtime product class must never become the identity. */
  @Test
  void h28bJdkProxiedConfigBeanWalksToSource() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .jdkProxied("config", "demo.ConfigApi",
            "demo.Config$$EnhancerBySpringCGLIB$$abc", new String[0])
        .producer("widget", "demo.Widget", "config", "widget", new String[0])
        .producer("gateway", "demo.StripeGateway", "config", "gateway",
            new String[0])
        .sources(
            "package vendor;\npublic interface Gateway {}\n",
            "package demo;\npublic class StripeGateway {}\n",
            "package demo;\npublic class Widget {}\n",
            "package demo;\n"
                + "public interface ConfigApi {\n"
                + "}\n",
            "package demo;\n"
                + "public class Config implements ConfigApi {\n"
                + "  public Widget widget() { return null; }\n"
                + "  public vendor.Gateway gateway() { return null; }\n"
                + "}\n",
            "package demo;\n"
                + "public class Config$$EnhancerBySpringCGLIB$$abc extends Config {}\n")
        .appPackages("demo"));
    JsonNode widgetRow = candidateRow(envelope, "widget");
    assertEquals("demo.Config", widgetRow.path("declaringType").asText(),
        "the JDK-proxied config bean recovers its source class — the"
            + " definition's enhanced name walks to demo.Config — never"
            + " java.lang.reflect.Proxy");
    assertEquals("demo.Widget", widgetRow.path("candidateType").asText());
    assertTrue(candidateRows(envelope, "gateway").isEmpty(),
        "the declared vendor.Gateway return (found through the source"
            + " class) gates the row out — the runtime product class"
            + " must not become the identity");
  }

  /** CodeRabbit thread 5010020190 case (a) — the empty-class-name
   *  INSTANCE-product definition: the proxy recovery finds no class name
   *  in the definition, so the declaration is UNREADABLE, not absent. The
   *  producer row must abstain; the runtime product class must not become
   *  the identity behind a vendor-declared factory method. */
  @Test
  void h28cUnresolvableProxiedFactoryBeanAbstains() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("outerConfig", "demo.OuterConfig", new String[0])
        .jdkProxiedInstanceProduct("config", "demo.ConfigApi", "outerConfig",
            "configBean", new String[0])
        .producer("gateway", "demo.StripeGateway", "config", "gateway",
            new String[0])
        .sources(
            "package vendor;\npublic interface Gateway {}\n",
            "package demo;\npublic class StripeGateway {}\n",
            "package demo;\n"
                + "public interface ConfigApi {\n"
                + "  vendor.Gateway gateway();\n"
                + "}\n",
            "package demo;\npublic class OuterConfig {}\n")
        .appPackages("demo"));
    assertTrue(candidateRows(envelope, "gateway").isEmpty(),
        "a proxy-typed factory bean with an empty-class-name definition"
            + " abstains the producer row — the declaration is unreadable,"
            + " not absent; the runtime product class must not become the"
            + " identity");
  }

  /** CodeRabbit thread 5010020190 case (b) — the definition names the
   *  outer HOLDER class while the producer method is declared on the
   *  product type: the recovered holder declares no producer method, so
   *  the declaration is UNRESOLVED for a proxy-typed factory bean — the
   *  row abstains and no declaringType is written from the holder. */
  @Test
  void h28dProxiedHolderClassDeclarationAbstains() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("outerHolder", "demo.OuterHolder", new String[0])
        .jdkProxied("config", "demo.ConfigApi", "demo.OuterHolder",
            new String[0])
        .producer("gateway", "demo.StripeGateway", "config", "gateway",
            new String[0])
        .sources(
            "package vendor;\npublic interface Gateway {}\n",
            "package demo;\npublic class StripeGateway {}\n",
            "package demo;\n"
                + "public interface ConfigApi {\n"
                + "  vendor.Gateway gateway();\n"
                + "}\n",
            "package demo;\npublic class OuterHolder {}\n")
        .appPackages("demo"));
    assertTrue(candidateRows(envelope, "gateway").isEmpty(),
        "a proxy-typed factory bean whose recovered HOLDER declares no"
            + " producer method abstains the row — never fabricate the"
            + " runtime product class as the identity and never write the"
            + " holder as declaringType");
  }

  /** CodeRabbit thread 5009793584 (Minor, the false-DEFINITE class): a
   *  lambda class identity (HotSpot's $$Lambda spelling) has no stable
   *  source spelling — the row abstains at the final identity check ONLY
   *  (a producer's DECLARED interface return keeps its row even when the
   *  runtime product is a lambda; isGeneratedName is not widened). */
  @Test
  void h33dLambdaClassIdentityAbstains() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("runner", "demo.App$$Lambda$12", new String[0])
        .bean("config", "demo.Config", new String[0])
        .producer("maker", "demo.Maker$$Lambda$3", "config", "maker",
            new String[0])
        .sources(
            "package demo;\npublic class App$$Lambda$12 {}\n",
            "package demo;\npublic interface Maker {}\n",
            "package demo;\npublic class Maker$$Lambda$3 {}\n",
            "package demo;\n"
                + "public class Config {\n"
                + "  public Maker maker() { return null; }\n"
                + "}\n")
        .appPackages("demo"));
    assertTrue(candidateRows(envelope, "runner").isEmpty(),
        "a lambda class identity abstains — never emit a runtime-address"
            + " spelling as a candidate identity");
    JsonNode makerRow = candidateRow(envelope, "maker");
    assertEquals("demo.Maker", makerRow.path("candidateType").asText(),
        "a producer's declared interface return keeps its row even when"
            + " the runtime product is a lambda class");
  }

  /** CodeRabbit thread 5009793594 (Minor, the false-DEFINITE class): a
   *  type-variable factory return declares no class — abstain rather than
   *  let the runtime product class become the producer identity (a
   *  <T extends vendor.Gateway> producer behind a demo.StripeGateway
   *  product must not fabricate a row inside the gate). The runtime-class
   *  fallback survives only for a null declaration (no declaration found
   *  anywhere). */
  @Test
  void h52eTypeVariableProducerReturnAbstains() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("config", "demo.Config", new String[0])
        .producer("gateway", "demo.StripeGateway", "config", "gateway",
            new String[0])
        .sources(
            "package vendor;\npublic interface Gateway {}\n",
            "package demo;\npublic class StripeGateway {}\n",
            "package demo;\n"
                + "public class Config {\n"
                + "  public <T extends vendor.Gateway> T gateway() { return null; }\n"
                + "}\n")
        .appPackages("demo"));
    assertTrue(candidateRows(envelope, "gateway").isEmpty(),
        "a type-variable factory return resolves to no declared class —"
            + " abstain rather than let the runtime product class become"
            + " the identity");
  }

  /** CodeRabbit thread 5010180246 (Minor): Spring 5.3.31 filters
   *  factory-method candidates by static/instance mode
   *  (ConstructorResolver: Modifier.isStatic == isStatic, derived here
   *  from factoryBeanName == null). A static producer's row must not
   *  disappear behind an unrelated INSTANCE overload with the same
   *  name. */
  @Test
  void h52fProducerModeFilterSelectsByFactoryMode() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("config", "demo.Config", new String[0])
        .staticProducer("widget", "demo.Widget", "widget", "demo.Config",
            new String[0])
        .sources(
            "package vendor;\npublic interface Gateway {}\n",
            "package demo;\npublic class Widget {}\n",
            "package demo;\n"
                + "public class Config {\n"
                + "  public static Widget widget() { return new Widget(); }\n"
                + "  public vendor.Gateway widget(int overload) { return null; }\n"
                + "}\n")
        .appPackages("demo"));
    JsonNode row = candidateRow(envelope, "widget");
    assertEquals("demo.Widget", row.path("candidateType").asText(),
        "the instance overload must not make the STATIC producer"
            + " ambiguous — the mode filter selects the eligible"
            + " declaration");
    assertEquals("producer", row.path("kind").asText());
  }

  /** CodeRabbit thread 5010180251 (Minor, the false-DEFINITE class): a
   *  class overload must not hide a DISAGREEING interface default — the
   *  default joins the comparison, so the producer abstains instead of
   *  naming the wrong type. */
  @Test
  void h52gInterfaceDefaultJoinsTheOverloadComparison() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("config", "demo.Config", new String[0])
        .producer("gateway", "demo.Widget", "config", "gateway",
            new String[0])
        .sources(
            "package vendor;\npublic interface Gateway {}\n",
            "package demo;\npublic class Widget {}\n",
            "package demo;\n"
                + "public interface GatewayDefaults {\n"
                + "  default vendor.Gateway gateway() { return null; }\n"
                + "}\n",
            "package demo;\n"
                + "public class Config implements GatewayDefaults {\n"
                + "  public Widget gateway(int overload) { return null; }\n"
                + "}\n")
        .appPackages("demo"));
    assertTrue(candidateRows(envelope, "gateway").isEmpty(),
        "a class overload and a disagreeing interface DEFAULT both feed"
            + " the disagreement check — the producer abstains rather than"
            + " name the wrong type");
  }

  /** CodeRabbit thread 5010180260 (Minor, the false-DEFINITE class): a
   *  factory-produced proxy's definition carries factory METADATA — its
   *  class name is the outer HOLDER, never the produced object's source.
   *  A matching-name method on that holder must not become the producer
   *  declaration: the row abstains. */
  @Test
  void h28eFactoryProducedProxyHolderMethodAbstains() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .jdkProxiedStaticProduct("config", "demo.ConfigApi", "demo.OuterHolder",
            "configBean")
        .producer("gateway", "demo.StripeGateway", "config", "gateway",
            new String[0])
        .sources(
            "package vendor;\npublic interface Gateway {}\n",
            "package demo;\npublic class StripeGateway {}\n",
            "package demo;\npublic class Widget {}\n",
            "package demo;\n"
                + "public interface ConfigApi {\n"
                + "  vendor.Gateway gateway();\n"
                + "}\n",
            "package demo;\n"
                + "public class OuterHolder {\n"
                + "  public static demo.ConfigApi configBean() { return null; }\n"
                + "  public static Widget gateway() { return null; }\n"
                + "}\n")
        .appPackages("demo"));
    assertTrue(candidateRows(envelope, "gateway").isEmpty(),
        "a factory-produced proxy never accepts its HOLDER's"
            + " matching-name method as the producer declaration — the row"
            + " abstains instead of fabricating the holder's return type");
  }

  /** S2 stacking boundary: candidates-row leg only. The binding legs are
   *  S3's named legs of this cell. */
  @Test
  void h56bDeclaredInsideRuntimeOutsideEmits() throws Exception {    JsonNode envelope = capture(harnessFixture()
        .bean("config", "demo.Config", new String[0])
        .staticProducer("gateway", "vendor.StripeGateway", "gateway",
            "demo.Config", new String[0])
        .sources(
            "package demo;\npublic interface Gateway {}\n",
            "package vendor;\npublic class StripeGateway implements demo.Gateway {}\n",
            "package demo;\n"
                + "public class Config {\n"
                + "  public static Gateway gateway() { return new vendor.StripeGateway(); }\n"
                + "}\n")
        .appPackages("demo"));
    JsonNode row = candidateRow(envelope, "gateway");
    assertEquals("demo.Gateway", row.path("candidateType").asText(),
        "an app-declared producer returning a vendor product stays inside"
            + " the gate, emitted under its declared identity");
    assertEquals("producer", row.path("kind").asText());
  }

  /** A CGLIB-ENHANCED runtime product abstains even when the declared
   *  return type is resolvable (the CR2 residual). */
  @Test
  void h57EnhancedRuntimeProductAbstains() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("config", "demo.Config", new String[0])
        .staticProducer("widget", "demo.Widget$$EnhancerBySpringCGLIB$$x",
            "widget", "demo.Config", new String[0])
        .bean("sibling", "demo.Sibling", new String[0])
        .sources(
            "package demo;\npublic class Widget {}\n",
            "package demo;\n"
                + "public class Widget$$EnhancerBySpringCGLIB$$x extends Widget {}\n",
            "package demo;\n"
                + "public class Config {\n"
                + "  public static Widget widget()\n"
                + "      { return new Widget$$EnhancerBySpringCGLIB$$x(); }\n"
                + "}\n",
            "package demo;\npublic class Sibling {}\n")
        .appPackages("demo"));
    assertTrue(candidateRows(envelope, "widget").isEmpty(),
        "a generated runtime product abstains even behind a resolvable"
            + " declared return type");
    assertEquals(1, candidateRows(envelope, "sibling").size());
  }

  @Test
  void h93SuperclassInheritedRepositoryInterface() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("demoRepo", "demo.DemoRepo", new String[0])
        .sources(
            "package demo;\n"
                + "public interface AccountRepository extends\n"
                + "    org.springframework.data.repository.Repository {}\n",
            "package demo;\npublic class BaseRepo implements AccountRepository {}\n",
            "package demo;\npublic class DemoRepo extends BaseRepo {}\n")
        .appPackages("demo"));
    JsonNode row = candidateRow(envelope, "demoRepo");
    assertEquals("demo.AccountRepository", row.path("candidateType").asText(),
        "the superclass-inherited repository interface is the contract");
    assertEquals("repository", row.path("kind").asText());
  }

  /** Template-ness is isAbstract() on the MERGED definition, never the
   *  predicted Java type's modifiers: an abstract definition abstains
   *  even when prediction yields a concrete class. */
  @Test
  void h94dAbstractDefinitionTemplateAbstains() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .abstractTemplate("template", "demo.ConcreteService", new String[0])
        .sources("package demo;\npublic class ConcreteService {}\n")
        .appPackages("demo"));
    assertTrue(candidateRows(envelope, "template").isEmpty(),
        "an abstract definition abstains its candidates row even when the"
            + " predicted type is concrete");
  }

  /** The control: a CONCRETE definition whose producer declares an
   *  ABSTRACT return type is a REAL bean whose row keeps the abstract
   *  declared return as the producer identity. */
  @Test
  void h94eConcreteDefinitionAbstractReturnEmits() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("config", "demo.Config", new String[0])
        .staticProducer("gateway", "demo.Base", "gateway", "demo.Config",
            new String[0])
        .sources(
            "package demo;\npublic abstract class Base {}\n",
            "package demo;\npublic class ConcreteGateway extends Base {}\n",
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

  // ---------------------------------------------------------------------
  // Lazy/prototype candidates-row legs (S2 stacking boundary; the
  // binding legs are S3's named legs).
  // ---------------------------------------------------------------------

  @Test
  void h17LazyBeanIsInactiveAndUnreferenced() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("accountService", "demo.AccountService", new String[0])
        .notInstantiated("lazyRepository", "demo.AccountRepository")
        .sources(
            "package demo;\npublic interface AccountRepository {}\n",
            "package demo;\npublic class AccountService {}\n")
        .appPackages("demo"));
    JsonNode row = candidateRow(envelope, "lazyRepository");
    assertFalse(row.path("active").asBoolean(),
        "a defined-but-never-requested lazy bean is an inactive candidate");
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "boundary documentation leg: no binding pass exists at S2 (S3"
            + " re-asserts the binding leg)");
  }

  @Test
  void h20PrototypeScopedBeanEmitsNoRows() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("accountService", "demo.AccountService", new String[0])
        .prototype("prototypeRepository", "demo.AccountRepository")
        .sources(
            "package demo;\npublic interface AccountRepository {}\n",
            "package demo;\npublic class AccountService {}\n")
        .appPackages("demo"));
    assertTrue(candidateRows(envelope, "prototypeRepository").isEmpty(),
        "a non-singleton-scoped bean emits no candidates row (declared"
            + " abstention — the instantiation probes are singleton-only)");
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "boundary documentation leg: no binding pass exists at S2");
  }

  // ---------------------------------------------------------------------
  // Writer serialization contracts (#315 receipts; S6's round-trip cells
  // also pin these from the loader side).
  // ---------------------------------------------------------------------

  /** A relative --output path resolves against the working directory and
   *  writes atomically — a unique per-run name never clobbers a
   *  pre-existing file, and no temp sibling survives. */
  @Test
  void h55RelativeOutputPathWritesAtomically() throws Exception {
    Path relative = Path.of("bindings-relative-" + java.util.UUID.randomUUID()
        + "-capture-test.json");
    try (CaptureLaneSupport.BootSession session = CaptureLaneSupport.compileAndBoot(
        harnessFixture()
            .bean("accountService", "demo.AccountService", new String[0])
            .sources("package demo;\npublic class AccountService {}\n")
            .appPackages("demo")
            .outputOverride(relative.toString()), temp)) {
      assertEquals(0, session.run.exitCode(), "a relative output path must capture");
      assertTrue(Files.exists(relative));
      Path parent = relative.toAbsolutePath().getParent();
      try (var leftovers = Files.list(parent)) {
        assertTrue(leftovers.noneMatch(path -> path.getFileName().toString()
                .startsWith(".cr-")),
            "no temp sibling survives the atomic move");
      }
    } finally {
      Files.deleteIfExists(relative);
    }
  }

  /** jsonString escaping: a bean name carrying a quote, backslash, and
   *  control characters round-trips through the writer and the parser. */
  @Test
  void h55bWriterEscapesQuoteAndControlCharacters() throws Exception {
    String weirdName = "we\"ird\\line\nTab\tName";
    JsonNode envelope = capture(harnessFixture()
        .bean(weirdName, "demo.Bean", new String[0])
        .sources("package demo;\npublic class Bean {}\n")
        .appPackages("demo"));
    assertEquals(weirdName,
        candidateRow(envelope, weirdName).path("id").asText(),
        "the writer's escaping must round-trip a quote, a backslash, a"
            + " newline and a tab through the JSON parser");
  }

  /** The context-document integration substitutes ALL tokens in a SINGLE
   *  pass — Matcher.appendReplacement never rescans the replacement, so
   *  a serialized path that itself contains a token cannot corrupt the
   *  document (#315 round-13 receipt; the loader round-trip is S6's). */
  @Test
  void h55cContextDocumentSubstitutionIsSinglePass() throws Exception {
    Path tokenRoot = Files.createDirectories(temp.resolve("@CLS@"));
    Path tokenClasses = Files.createDirectories(tokenRoot.resolve("@SRC@"));
    Path quoteRoot = Files.createDirectories(temp.resolve("we\"ird"));
    String document = fillTokens("""
        {
          "schemaVersion": "0.2.0",
          "sourceRoots": [{"path": @SRC@}],
          "applicationClasses": @CLS@,
          "repositoryRoot": @T@,
          "frameworkBindingMetadata": @ENVELOPE@
        }
        """, java.util.Map.of(
        "ENVELOPE", "{\"candidates\": [], \"resolvedBindings\": []}",
        "T", jsonPath(quoteRoot),
        "SRC", jsonPath(tokenRoot),
        "CLS", jsonPath(tokenClasses)));
    JsonNode parsed = JSON.readTree(document);
    assertEquals(tokenRoot.toString(),
        parsed.path("sourceRoots").get(0).path("path").asText(),
        "the @CLS@-named path must round-trip");
    assertEquals(tokenClasses.toString(),
        parsed.path("applicationClasses").asText(),
        "the nested @SRC@ path must round-trip — a sequential replace"
            + " chain would have rewritten one of them");
    assertEquals(quoteRoot.toString(), parsed.path("repositoryRoot").asText(),
        "the quote-bearing path must round-trip");
  }

  /** Single-pass token substitution pinned through the REAL helper:
   *  MavenEvidenceRequests.fillTokens — the #315 round-13 receipt's
   *  converted production-side substitution (made package-private for
   *  this cell; plan-sanctioned visibility-only edit). */
  private static String fillTokens(String template,
      java.util.Map<String, String> tokens) {
    return MavenEvidenceRequests.fillTokens(template, tokens);
  }

  /** Serializes a path as a complete JSON string via Jackson: every JSON
   *  control character is escaped. */
  private static String jsonPath(Path path) {
    try {
      return JSON.writeValueAsString(path.toString());
    } catch (java.io.IOException serializationFailure) {
      throw new IllegalStateException(serializationFailure);
    }
  }

  // ---------------------------------------------------------------------
  // Boot/observation integrity.
  // ---------------------------------------------------------------------

  /** Metadata loads never initialize: the harness's metadata pass must
   *  never run a lazy bean's static initializer, never use the
   *  one-arg type lookup, and never call getBean. */
  @Test
  void h63MetadataLoadsNeverInitialize() throws Exception {
    Path marker = temp.resolve("h63-marker");
    Files.deleteIfExists(marker);
    System.setProperty("h63.marker", marker.toString());
    try (CaptureLaneSupport.BootSession session = CaptureLaneSupport.compileAndBoot(
        harnessFixture()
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
            .appPackages("demo"), temp)) {
      assertEquals(0, session.run.exitCode(), "capture must succeed");
      assertFalse(Files.exists(marker),
          "the harness's metadata loads must not run the static initializer");
      assertFalse(session.run.typeLookupInitialized(),
          "the metadata pass must use only the non-initializing type lookup");
      assertEquals(0, session.run.getBeanCalls(),
          "the metadata pass must never call getBean");
    } finally {
      System.clearProperty("h63.marker");
      Files.deleteIfExists(marker);
    }
  }

  /** A FAILING getBeanFactory still closes the booted context — the
   *  lookup sits inside the cleanup-protected block. */
  @Test
  void h72FailingFactoryLookupStillClosesContext() throws Exception {
    try (CaptureLaneSupport.BootSession session = CaptureLaneSupport.compileAndBoot(
        harnessFixture()
            .bean("accountService", "demo.AccountService", new String[0])
            .sources("package demo;\npublic class AccountService {}\n")
            .appPackages("demo")
            .factoryLookupFails(true), temp)) {
      assertEquals(1, session.run.exitCode(), "the failed capture returns non-zero");
      assertTrue(session.run.contextClosed(),
          "the booted context must close even when the factory lookup fails");
      assertFalse(Files.exists(session.run.outputFile()));
    }
  }
}
