package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
 * The S5 lane (issue #375, under #308): the factory-product observability
 * rule (PLAN-269 CR3, rebuilt with the cache-read product evidence), the
 * merged-definition classification at every producer-fact site, and the
 * partial-observation guard keyed by S3's {@code bindingOwnerType}.
 *
 * <p>Receipt corpus: closed PR #315's tree — semantics and thread
 * citations only. Three cells are DERIVED from the issue's lettered
 * receipts with no corpus precedent (h29g, h94f, h94g — PLAN-375 finding
 * 4); h94f/h94g carry the S2-moved h94d/h94e guard legs.
 *
 * <p>Never-getBean discipline: every factory-product ABSTENTION cell and
 * every emitting control asserts
 * {@code GET_BEAN_CALLS == 0} — the product evidence is the non-creating
 * cache read ({@code getCachedObjectForFactoryBean}), and the mini's
 * counter makes any creating probe a lane-visible failure (receipt: PR
 * #315 threads 4969623925/4969623937). h94g additionally pins the
 * non-initializing type-lookup discipline on the guard's defined pass.
 */
class FactoryProductLaneTest {

  @TempDir Path temp;

  private static final ObjectMapper JSON = new ObjectMapper();

  /** The six harness files (S5 widens the S3/S4 five, issue #375). */
  private static final List<Path> HARNESS = List.of(
      Path.of("tools/capture/CaptureMain.java"),
      Path.of("tools/capture/ContainerSurface.java"),
      Path.of("tools/capture/CandidateScanner.java"),
      Path.of("tools/capture/BindingScanner.java"),
      Path.of("tools/capture/GenericQualifierMatcher.java"),
      Path.of("tools/capture/FactoryProductRules.java"));

  private static CaptureLaneSupport.Fixture harnessFixture() {
    return new CaptureLaneSupport.Fixture()
        .harnessSource(HARNESS.toArray(Path[]::new));
  }

  /** One capture execution's parseable outcome: envelope + harness run. */
  private record CaptureOutcome(JsonNode envelope,
      CaptureLaneSupport.CaptureRun run) {}

  /**
   * Runs the harness and parses the written envelope, keeping the run
   * observables (GET_BEAN_CALLS) alongside — the never-getBean
   * discipline is asserted by the cell, not the helper.
   */
  private CaptureOutcome capture(CaptureLaneSupport.Fixture fixture)
      throws Exception {
    try (CaptureLaneSupport.BootSession session =
        CaptureLaneSupport.compileAndBoot(fixture, temp)) {
      assertEquals(0, session.run.exitCode(), "capture must succeed");
      assertTrue(Files.exists(session.run.outputFile()),
          "a successful capture writes the envelope");
      return new CaptureOutcome(
          JSON.readTree(Files.readString(session.run.outputFile())),
          session.run);
    }
  }

  private static JsonNode onlyBinding(JsonNode envelope) {
    assertEquals(1, envelope.path("resolvedBindings").size(),
        "exactly one binding row expected");
    return envelope.path("resolvedBindings").get(0);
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

  /** The eager-SmartFactoryBean singleton-product stub every eager cell
   *  shares (implements Spring 5.3.31's stub SmartFactoryBean). */
  private static final String EAGER_FACTORY = "package repo.support;\n"
      + "public class EagerFactory implements\n"
      + "    org.springframework.beans.factory.SmartFactoryBean {\n"
      + "  public Object getObject() { return null; }\n"
      + "  public Class<?> getObjectType() { return demo.AccountRepository.class; }\n"
      + "  public boolean isSingleton() { return true; }\n"
      + "  public boolean isEagerInit() { return true; }\n"
      + "}\n";

  /** The plain singleton-product FactoryBean stub (the Spring-Data shape). */
  private static final String JPA_FACTORY = "package repo.support;\n"
      + "public class JpaFactory implements\n"
      + "    org.springframework.beans.factory.FactoryBean {\n"
      + "  public Object getObject() { return null; }\n"
      + "  public Class<?> getObjectType() { return demo.AccountRepository.class; }\n"
      + "  public boolean isSingleton() { return true; }\n"
      + "}\n";

  private static final String ACCOUNT_REPOSITORY = "package demo;\n"
      + "public interface AccountRepository {}\n";

  private static final String ACCOUNT_SERVICE = "package demo;\n"
      + "public class AccountService {\n"
      + "  public AccountService(AccountRepository repository) {}\n"
      + "}\n";

  // ---------------------------------------------------------------------
  // CR3 observability — the candidates-row rule (h29 family).
  // ---------------------------------------------------------------------

  /** H29a: an eager SmartFactoryBean's product is observable — row with
   *  the product identity, active. No inbound edge: the EAGER branch
   *  alone must admit the row (H29b owns the edge leg, H59 the edge-less
   *  lazy case; receipt: #315 CodeRabbit round 12). The mini caches the
   *  eager product at registration, so the cache-read gate admits it
   *  without getBean (GET_BEAN_CALLS == 0 asserted). */
  @Test
  void h29aEagerSmartFactoryBeanProductIsActive() throws Exception {
    CaptureOutcome outcome = capture(harnessFixture()
        .factoryBean("accountRepository", "repo.support.EagerFactory",
            "demo.AccountRepository", true)
        .sources(EAGER_FACTORY, ACCOUNT_REPOSITORY, ACCOUNT_SERVICE)
        .appPackages("demo"));
    JsonNode row = candidateRow(outcome.envelope(), "accountRepository");
    assertEquals("demo.AccountRepository", row.path("candidateType").asText());
    assertTrue(row.path("active").asBoolean());
    assertEquals(0, outcome.run().getBeanCalls(),
        "the eager row is admitted through the non-creating cache read");
  }

  /** H29b: the REAL Spring-Data shape — a plain FactoryBean in a
   *  framework package, repository-interface product, inbound edge from
   *  a service — stays observable (the demo-acceptance carrier). */
  @Test
  void h29bSpringDataShapeWithEdgeStaysObservable() throws Exception {
    CaptureOutcome outcome = capture(harnessFixture()
        .factoryBean("accountRepository", "repo.support.JpaFactory",
            "demo.AccountRepository", true)
        .bean("accountService", "demo.AccountService",
            new String[] {"accountRepository"})
        .sources(JPA_FACTORY, ACCOUNT_REPOSITORY, ACCOUNT_SERVICE)
        .appPackages("demo"));
    JsonNode row = candidateRow(outcome.envelope(), "accountRepository");
    assertEquals("demo.AccountRepository", row.path("candidateType").asText());
    assertTrue(row.path("active").asBoolean());
    assertEquals("accountRepository",
        onlyBinding(outcome.envelope()).path("candidateId").asText());
    assertEquals(0, outcome.run().getBeanCalls(),
        "the edge-proven row is admitted through the non-creating cache"
            + " read — never getBean");
  }

  /** H29c: an absent factory instance leaves the product's scope AND
   *  creation state unobservable (isSingleton() is a factory-instance
   *  method) — the row abstains entirely; an active:false row would be a
   *  synthesized negative for a possibly-prototype product (receipt:
   *  #315 CodeRabbit re-review follow-up). Composition cell: the
   *  absent-instance leg co-abstains through the unreadable
   *  product-semantics leg downstream (the pre-push area-3 review). */
  @Test
  void h29cAbsentFactoryInstanceAbstains() throws Exception {
    CaptureOutcome outcome = capture(harnessFixture()
        .factoryBean("accountRepository", "repo.support.JpaFactory",
            "demo.AccountRepository", false)
        .sources(JPA_FACTORY, ACCOUNT_REPOSITORY)
        .appPackages("demo"));
    assertTrue(candidateRows(outcome.envelope(), "accountRepository").isEmpty(),
        "an absent factory leaves the product's scope and state"
            + " unobservable — no candidates row");
    assertEquals(0, outcome.run().getBeanCalls());
  }

  /** H29d: a plain FactoryBean product with NO inbound edge is
   *  unobservable — no row, and the abstention path never probes
   *  getBean (the lettered receipt). */
  @Test
  void h29dEdgelessFactoryProductAbstains() throws Exception {
    CaptureOutcome outcome = capture(harnessFixture()
        .factoryBean("accountRepository", "repo.support.JpaFactory",
            "demo.AccountRepository", true)
        .sources(JPA_FACTORY, ACCOUNT_REPOSITORY)
        .appPackages("demo"));
    assertTrue(candidateRows(outcome.envelope(), "accountRepository").isEmpty(),
        "an edge-less plain-FactoryBean product must emit no candidates"
            + " row");
    assertEquals(0, outcome.run().getBeanCalls(),
        "the abstention is a non-probing abstention");
  }

  /** H29e: a factory declaring NON-singleton product semantics is the
   *  non-singleton abstention (the definition itself is singleton — the
   *  factory's scope — so only the product check catches it; the inbound
   *  edge isolates the candidate-side product-scope check, receipt: #315
   *  CodeRabbit round 10). The scope leg is co-enforced by the cache
   *  read — Spring never retains a non-singleton product in the cache,
   *  and the mini's cacheProduct models exactly that. */
  @Test
  void h29eNonSingletonFactoryProductAbstains() throws Exception {
    CaptureOutcome outcome = capture(harnessFixture()
        .factoryBean("accountRepository", "repo.support.PrototypeFactory",
            "demo.AccountRepository", true)
        .bean("edgeHolder", "demo.EdgeHolder",
            new String[] {"accountRepository"})
        .sources(
            "package repo.support;\n"
                + "public class PrototypeFactory implements\n"
                + "    org.springframework.beans.factory.FactoryBean {\n"
                + "  public Object getObject() { return null; }\n"
                + "  public Class<?> getObjectType() { return demo.AccountRepository.class; }\n"
                + "  public boolean isSingleton() { return false; }\n"
                + "}\n",
            ACCOUNT_REPOSITORY,
            "package demo;\npublic class EdgeHolder {}\n")
        .appPackages("demo"));
    assertTrue(candidateRows(outcome.envelope(), "accountRepository").isEmpty(),
        "a non-singleton factory product must emit no candidates row even"
            + " with an inbound edge");
    assertEquals(0, outcome.run().getBeanCalls());
  }

  /** H29f: a FactoryBean whose product was created and came back NULL is
   *  never active or selected (the PR #377-corrected shape). Spring
   *  5.3.31 caches its package-private NullBean sentinel under the name
   *  while getType KEEPS returning the advertised type — the factory
   *  singleton, the inbound edge, and the type lookup all pass, so BOTH
   *  passes must require non-creating evidence of a NON-NULL product
   *  (the cache read) before claiming active/selected. The mini
   *  registers the sentinel at the REAL FQN
   *  org.springframework.beans.factory.support.NullBean. */
  @Test
  void h29fNullFactoryBeanProductAbstainsBothPasses() throws Exception {
    CaptureOutcome outcome = capture(harnessFixture()
        .factoryBeanNullProduct("repo", "repo.support.NullFactory",
            "demo.Repo", true)
        .bean("consumer", "demo.RepoConsumer", new String[] {"repo"})
        .sources(
            "package demo;\npublic interface Repo {}\n",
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
    assertTrue(candidateRows(outcome.envelope(), "repo").isEmpty(),
        "a null FactoryBean product is not an active candidates row — the"
            + " type lookup still advertises demo.Repo, only the cache"
            + " value distinguishes");
    assertEquals(0, outcome.envelope().path("resolvedBindings").size(),
        "a null product must not receive a selected binding");
    assertEquals(0, outcome.run().getBeanCalls(),
        "the sentinel is detected by the non-creating cache read");
  }

  /** H29g (DERIVED, PLAN-375 finding 4 — the {@code getBean("&name")}
   *  residual): an inbound edge alone is NOT proven creation — the
   *  recorded edge can be a factory dereference that never obtained the
   *  product. The consumer's dependency edge puts the name in the edge
   *  set while the mode FORCES the product cache empty, and capture must
   *  abstain WITHOUT probing (the cache read resolves the #315
   *  {@code &name} residual; tracker links in FactoryProductRules).
   *  Discriminating: with the cache-read gate removed the row emits
   *  (probe-receipted) — this is the strongest new pin. */
  @Test
  void h29gEdgeWithoutProductCreationAbstains() throws Exception {
    CaptureOutcome outcome = capture(harnessFixture()
        .factoryBeanProductNotCached("repo", "repo.support.JpaFactory",
            "demo.Repo", true)
        .bean("edgeHolder", "demo.EdgeHolder", new String[] {"repo"})
        .sources(
            "package demo;\npublic interface Repo {}\n",
            "package repo.support;\n"
                + "public class JpaFactory implements\n"
                + "    org.springframework.beans.factory.FactoryBean {\n"
                + "  public Object getObject() { return null; }\n"
                + "  public Class<?> getObjectType() { return demo.Repo.class; }\n"
                + "  public boolean isSingleton() { return true; }\n"
                + "}\n",
            "package demo;\npublic class EdgeHolder {}\n")
        .appPackages("demo"));
    assertTrue(candidateRows(outcome.envelope(), "repo").isEmpty(),
        "an edge without a cached product is a factory dereference — the"
            + " product's creation state is unobservable");
    assertEquals(0, outcome.run().getBeanCalls(),
        "the unproven path must abstain without probing getBean");
  }

  /** H29h (#433): an ABSTRACT template's registered dependency is NOT
   *  proven-creation evidence — a template never instantiates (Spring
   *  5.3.31 {@code BeanDefinition#isAbstract}), so it records no
   *  dereference edge; the mini's {@code productCreated} knob models
   *  the phantom reference, so the product cache holds a value and ONLY
   *  the edge leg separates this shape from h29b. The false-DEFINITE
   *  class: the template "proves" a creation the runtime never
   *  performed, and an active:true row fabricates the bean. */
  @Test
  void h29hAbstractTemplateDependencyIsNotCreationEvidence() throws Exception {
    CaptureOutcome outcome = capture(harnessFixture()
        .factoryBean("accountRepository", "repo.support.JpaFactory",
            "demo.AccountRepository", true)
        .abstractTemplate("template", "demo.TemplateHolder",
            new String[] {"accountRepository"})
        .sources(JPA_FACTORY, ACCOUNT_REPOSITORY,
            "package demo;\npublic class TemplateHolder {}\n")
        .appPackages("demo"));
    assertTrue(candidateRows(outcome.envelope(), "accountRepository").isEmpty(),
        "a template's registered dependency is not dereference evidence"
            + " — the row abstains without a real inbound edge");
    assertTrue(candidateRows(outcome.envelope(), "template").isEmpty(),
        "the template's own row abstains (h94d's leg)");
    assertEquals(0, outcome.run().getBeanCalls(),
        "the abstention never probes getBean");
  }

  // ---------------------------------------------------------------------
  // CR3 observability — the binding-pass arm (h30/h70).
  // ---------------------------------------------------------------------

  /** H30: a binding to a factory-shaped target checks the product
   *  semantics — the singleton-product leg emits (the binding edge is
   *  the inbound edge); the NON-singleton-product leg abstains while
   *  siblings survive (the discriminating manifestation: the binding
   *  edge always supplies the inbound edge, so the edge-less shape is
   *  unconstructible as a binding target; receipt: PLAN-269 CR3). */
  @Test
  void h30FactoryShapedBindingTargetChecksProductSemantics() throws Exception {
    CaptureOutcome singletonLeg = capture(harnessFixture()
        .factoryBean("accountRepository", "repo.support.JpaFactory",
            "demo.AccountRepository", true)
        .bean("accountService", "demo.AccountService",
            new String[] {"accountRepository"})
        .sources(JPA_FACTORY, ACCOUNT_REPOSITORY, ACCOUNT_SERVICE)
        .appPackages("demo"));
    assertEquals("accountRepository",
        onlyBinding(singletonLeg.envelope()).path("candidateId").asText());
    assertEquals(0, singletonLeg.run().getBeanCalls());

    CaptureOutcome nonSingletonLeg = capture(harnessFixture()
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
            ACCOUNT_REPOSITORY,
            "package demo;\npublic interface RepoB {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class AccountService {\n"
                + "  public AccountService(AccountRepository repository) {}\n"
                + "  @Autowired RepoB repoB;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(1, nonSingletonLeg.envelope().path("resolvedBindings").size(),
        "the non-singleton factory product abstains its binding while the"
            + " sibling survives");
    assertEquals("repoB",
        onlyBinding(nonSingletonLeg.envelope()).path("injectionMember").asText());
    assertEquals(0, nonSingletonLeg.run().getBeanCalls(),
        "the abstaining boot never probes getBean either");
  }

  /** H70: the binding pass classifies @Bean-FactoryBean targets — a
   *  consumer injecting the PRODUCT type of a NON-SINGLETON product with
   *  an edge abstains (receipt: #315 CodeRabbit round 13; the consumer
   *  injects Widget, not the factory class — Spring 5.3.31 returns
   *  {@code &widget} for a factory-class lookup, so a DemoFactory field
   *  pins nothing). */
  @Test
  void h70BindingPassChecksFactoryProductScope() throws Exception {
    CaptureOutcome outcome = capture(harnessFixture()
        .bean("config", "demo.Config", new String[0])
        .factoryBeanProducer("widget", "demo.Widget", "widget",
            "demo.Config", "demo.DemoFactory",
            new String[] {"widget"}, true)
        .bean("consumer", "demo.FactoryConsumer",
            new String[] {"widget"})
        .sources(
            "package demo;\npublic class Widget {}\n",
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
    assertEquals(0, outcome.envelope().path("resolvedBindings").size(),
        "a non-singleton @Bean-FactoryBean product must not receive a"
            + " selected binding");
    assertEquals(0, outcome.run().getBeanCalls());
  }

  // ---------------------------------------------------------------------
  // @Bean methods returning a FactoryBean (h58 family) + vendor/instance
  // shapes (h68/h73) + supplier (h80) + lazy (h59) + package-private (h76).
  // ---------------------------------------------------------------------

  /** H58: a @Bean method that RETURNS a FactoryBean instance makes the
   *  bean factory-produced — the declared return (the FactoryBean class)
   *  is never the candidate identity, and a non-singleton product
   *  abstains while sibling bindings survive (receipt: #315 CodeRabbit
   *  round 10). */
  @Test
  void h58FactoryBeanReturningProducerAbstains() throws Exception {
    CaptureOutcome outcome = capture(harnessFixture()
        .bean("config", "demo.Config", new String[0])
        .factoryBeanProducer("widget", "demo.Widget", "widget",
            "demo.Config", "demo.DemoFactory",
            new String[] {"widget"}, true)
        .bean("sibling", "demo.Sibling", new String[] {"accountRepository"})
        .bean("accountRepository", "demo.AccountRepository", new String[0])
        .sources(
            "package demo;\npublic class Widget {}\n",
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
            "package demo;\npublic interface AccountRepository {}\n",
            "package demo;\n"
                + "public class Sibling {\n"
                + "  public Sibling(AccountRepository repository) {}\n"
                + "}\n")
        .appPackages("demo"));
    assertTrue(candidateRows(outcome.envelope(), "widget").isEmpty(),
        "a FactoryBean-returned producer with a non-singleton product must"
            + " abstain");
    assertEquals(1, outcome.envelope().path("resolvedBindings").size());
    assertEquals("demo.Sibling",
        onlyBinding(outcome.envelope()).path("injectionOwner").asText());
    assertEquals(0, outcome.run().getBeanCalls(),
        "the abstention path never probes getBean");
  }

  /** H58b: the positive control — a singleton-product FactoryBean
   *  producer with an inbound edge emits the DECLARED return type as the
   *  joinable producer identity (the type the adapter's source producer
   *  candidate records — the join fires; the product type never joins a
   *  source candidate; receipt: #315 CodeRabbit round 12). */
  @Test
  void h58bFactoryBeanReturningProducerEmitsProductIdentity() throws Exception {
    CaptureOutcome outcome = capture(harnessFixture()
        .bean("config", "demo.Config", new String[0])
        .factoryBeanProducer("widget", "demo.Widget", "widget",
            "demo.Config", "demo.SingletonDemoFactory",
            new String[] {"widget"}, true)
        .sources(
            "package demo;\npublic class Widget {}\n",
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
    JsonNode row = candidateRow(outcome.envelope(), "widget");
    assertEquals("demo.SingletonDemoFactory", row.path("candidateType").asText(),
        "the declared return type is the joinable producer identity");
    assertTrue(row.path("active").asBoolean(),
        "the CR3 product-activeness semantics still gate the row");
    assertEquals(0, outcome.run().getBeanCalls(),
        "the row is admitted through the non-creating cache read");
  }

  /** H59: a LAZY definition never earns the eager flag — a lazy
   *  SmartFactoryBean reporting isEagerInit()==true with a created
   *  factory but no product creation and no inbound edge abstains
   *  (receipt: #315 CodeRabbit round 10 probe: the product was created
   *  zero times after refresh). The lazy check inside isEagerFactory is
   *  defense-in-depth whose abstention is co-enforced by the cache read
   *  — in Spring 5.3.31 as in the mini, a lazy definition's product is
   *  never cached at refresh, so the two legs encode ONE Spring fact
   *  (area-3 review finding 1; the mini's addLazyFactoryBean
   *  deliberately omits the eager-refresh arm). */
  @Test
  void h59LazyEagerFactoryAbstains() throws Exception {
    CaptureOutcome outcome = capture(harnessFixture()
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
            ACCOUNT_REPOSITORY)
        .appPackages("demo"));
    assertTrue(candidateRows(outcome.envelope(), "accountRepository").isEmpty(),
        "a lazy definition never earns the eager flag — with no inbound"
            + " edge the product state is unobservable");
    assertEquals(0, outcome.run().getBeanCalls(),
        "the unproven lazy path must abstain without probing getBean");
  }

  /** H68: a vendor-DECLARED FactoryBean producer abstains — the
   *  rowIdentity (the declared return) is gated against the app packages
   *  alongside the runtime product (receipt: #315 CodeRabbit round 13;
   *  round-12's finding 7 narrowed the join claim). */
  @Test
  void h68VendorDeclaredFactoryProducerAbstains() throws Exception {
    CaptureOutcome outcome = capture(harnessFixture()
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
            "package demo;\npublic class Widget {}\n",
            "package demo;\n"
                + "public class Config {\n"
                + "  public static vendor.WidgetFactory widget()\n"
                + "      { return new vendor.WidgetFactory(); }\n"
                + "}\n")
        .appPackages("demo"));
    assertTrue(candidateRows(outcome.envelope(), "widget").isEmpty(),
        "a vendor-declared FactoryBean producer identity is outside the"
            + " gate even when the runtime product is inside");
    assertEquals(0, outcome.run().getBeanCalls(),
        "the identity abstention never probes getBean");
  }

  /** H73: a factory declared through a NON-FactoryBean interface is
   *  recognized by its REGISTERED INSTANCE — @Bean Maker widget()
   *  returning a DualFactory implements Maker AND FactoryBean routes to
   *  the CR3 product checks in BOTH passes; a non-singleton product
   *  abstains the candidate row AND any binding (receipt: #315 CodeRabbit
   *  round 15). */
  @Test
  void h73InstanceRecognizedFactoryAbstainsBothPasses() throws Exception {
    CaptureOutcome outcome = capture(harnessFixture()
        .bean("config", "demo.Config", new String[0])
        .factoryBeanProducer("widget", "demo.Widget", "widget",
            "demo.Config", "demo.DualFactory",
            new String[] {"widget"}, true)
        .bean("consumer", "demo.WidgetConsumer",
            new String[] {"widget"})
        .sources(
            "package demo;\npublic interface Maker {}\n",
            "package demo;\npublic class Widget {}\n",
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
    assertTrue(candidateRows(outcome.envelope(), "widget").isEmpty(),
        "a non-singleton factory product abstains its candidate row even"
            + " behind a non-FactoryBean declared return");
    assertEquals(0, outcome.envelope().path("resolvedBindings").size(),
        "and its binding abstains too");
    assertEquals(0, outcome.run().getBeanCalls(),
        "the instance-recognized abstention never probes getBean");
  }

  /** H76: a PACKAGE-PRIVATE factory implementation is invoked through
   *  its public FactoryBean interface — the singleton product stays
   *  observable (receipt: #315 CodeRabbit round 16 probe: concrete-class
   *  invocation throws IllegalAccessException for package-private
   *  classes). */
  @Test
  void h76PackagePrivateFactoryInvokedThroughInterface() throws Exception {
    CaptureOutcome outcome = capture(harnessFixture()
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
            ACCOUNT_REPOSITORY,
            ACCOUNT_SERVICE)
        .appPackages("demo"));
    JsonNode row = candidateRow(outcome.envelope(), "accountRepository");
    assertTrue(row.path("active").asBoolean(),
        "a package-private factory's singleton product is observable"
            + " through the public interface");
    assertEquals(0, outcome.run().getBeanCalls());
  }

  /** H80: a SUPPLIER-registered FactoryBean instance (definition names a
   *  non-FactoryBean class, no factory method) is classified by its
   *  REGISTERED INSTANCE in BOTH passes — a non-singleton product
   *  abstains the candidate row and any binding (receipt: #315 CodeRabbit
   *  round 17). */
  @Test
  void h80SupplierRegisteredFactoryAbstainsBothPasses() throws Exception {
    CaptureOutcome outcome = capture(harnessFixture()
        .supplierFactoryBean("widget", "demo.Widget",
            "demo.Maker", "demo.DualFactory")
        .bean("consumer", "demo.WidgetConsumer",
            new String[] {"widget"})
        .sources(
            "package demo;\npublic interface Maker {}\n",
            "package demo;\npublic class Widget {}\n",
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
    assertTrue(candidateRows(outcome.envelope(), "widget").isEmpty(),
        "a supplier-registered non-singleton factory product abstains its"
            + " candidate row");
    assertEquals(0, outcome.envelope().path("resolvedBindings").size(),
        "and its binding abstains too");
    assertEquals(0, outcome.run().getBeanCalls(),
        "the supplier abstention never probes getBean");
  }

  /** H89: a null-returning producer caches Spring's NullBean sentinel
   *  under the name in the SINGLETON cache while getType KEEPS the
   *  declared type (the PR #377 correction) — the binding abstains keyed
   *  on the SINGLETON-CACHE sentinel, never on a type-null signature.
   *  The candidates row is the honest negative (active:false, the h17
   *  precedent — PLAN-375 finding 2; the corpus's candidates-empty
   *  assertion does not port to the corrected mini). */
  @Test
  void h89NullBeanSentinelAbstains() throws Exception {
    CaptureOutcome outcome = capture(harnessFixture()
        .nullBean("repoBean", "demo.Repo", new String[] {})
        .bean("service", "demo.NullBeanService", new String[] {"repoBean"})
        .sources(
            "package demo;\npublic interface Repo {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class NullBeanService {\n"
                + "  @Autowired(required = false) Repo repo;\n"
                + "}\n")
        .appPackages("demo"));
    JsonNode row = candidateRow(outcome.envelope(), "repoBean");
    assertTrue(!row.path("active").asBoolean(),
        "the sentinel is not an active candidates row — the honest negative");
    assertEquals("demo.Repo", row.path("candidateType").asText(),
        "the declared type survives the sentinel (the correction: getType"
            + " predicts from the definition)");
    assertEquals(0, outcome.envelope().path("resolvedBindings").size(),
        "no binding is attributed to a NullBean sentinel");
    assertEquals(0, outcome.run().getBeanCalls(),
        "the sentinel detection is the non-creating singleton read");
  }

  // ---------------------------------------------------------------------
  // Merged-definition classification (h77/h95/h95b).
  // ---------------------------------------------------------------------

  /** H77: an INHERITED default @Bean method is found and gated on its
   *  declared return type — Config implements GatewayApi whose default
   *  gateway() returns vendor.Gateway; the vendor identity is outside
   *  --app-packages=demo and the row abstains (receipt: #315 CodeRabbit
   *  round 16; the round-18 instance-producer path). */
  @Test
  void h77InheritedDefaultBeanMethodGatesOnDeclaredReturn() throws Exception {
    CaptureOutcome outcome = capture(harnessFixture()
        .bean("config", "demo.Config", new String[0])
        .producer("gateway", "demo.StripeGateway", "config", "gateway",
            new String[0])
        .sources(
            "package vendor;\npublic interface Gateway {}\n",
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
    assertTrue(candidateRows(outcome.envelope(), "gateway").isEmpty(),
        "an inherited default @Bean method gates on its declared vendor"
            + " return type — the row must not claim the runtime product"
            + " identity");
  }

  /** H95: the MERGED definition identifies factory-created owners — a
   *  CHILD definition inheriting a factory method from its parent
   *  abstains the constructor (the factory invoked it, not Spring)
   *  (receipt: #315 CodeRabbit round 23; the no-arg overload is absent so
   *  the merged guard is decisive). */
  @Test
  void h95MergedDefinitionFactoryOwnerAbstains() throws Exception {
    CaptureOutcome outcome = capture(harnessFixture()
        .parentFactoryMethod("serviceBean", "demo.MergedCtorService", "make",
            new String[] {"repo"})
        .bean("repo", "demo.Repo", new String[0])
        .sources(
            "package demo;\npublic interface Repo {}\n",
            "package demo;\n"
                + "public class MergedCtorService {\n"
                + "  public MergedCtorService(Repo repo) {}\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, outcome.envelope().path("resolvedBindings").size(),
        "a child inheriting a factory method abstains its constructor");
  }

  /** H95b: the MERGED definition identifies the producer in BOTH passes
   *  — a child definition inheriting a factory method whose declared
   *  return is a FactoryBean is a factory-produced bean: the candidate
   *  pass abstains the row and the binding pass applies the product
   *  checks (reading the RAW definition — no factory method — would
   *  misclassify it as an ordinary component and fabricate an active row
   *  and a selected binding; receipt: #315 PR review). */
  @Test
  void h95bInheritedFactoryMethodGatesBothPasses() throws Exception {
    CaptureOutcome outcome = capture(harnessFixture()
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
    assertTrue(candidateRows(outcome.envelope(), "widget").isEmpty(),
        "the merged definition's producer identity classifies the bean as"
            + " factory-produced — no ordinary component row");
    assertEquals(0, outcome.envelope().path("resolvedBindings").size(),
        "the binding pass must apply the factory-product checks, not emit"
            + " a selected binding from the raw definition");
    assertEquals(0, outcome.run().getBeanCalls(),
        "the merged-classification abstention never probes getBean");
  }

  // ---------------------------------------------------------------------
  // The partial-observation guard / owner key (h71, h94 family).
  // ---------------------------------------------------------------------

  /** H71: two bean definitions of the SAME class emit ONE coalesced
   *  binding row — duplicate (site, target) observations are not
   *  contradictory selections (receipt: #315 CodeRabbit round 13). */
  @Test
  void h71IdenticalObservationsCoalesce() throws Exception {
    CaptureOutcome outcome = capture(harnessFixture()
        .bean("serviceOne", "demo.DupService", new String[] {"repo"})
        .bean("serviceTwo", "demo.DupService", new String[] {"repo"})
        .bean("repo", "demo.Repo", new String[0])
        .sources(
            "package demo;\npublic interface Repo {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class DupService {\n"
                + "  @Autowired Repo repo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(1, outcome.envelope().path("resolvedBindings").size(),
        "identical (site, target) observations coalesce into one row");
  }

  /** H94: a PARTIAL observation of a source site abstains — two singleton
   *  definitions of one class, one active and one lazy: only the active
   *  one is scanned, so its rows must not publish a class-wide selection
   *  (receipt: #315 CodeRabbit round 22). The lazy sibling is a CONCRETE
   *  lazy singleton: definedTypeCounts counts it. */
  @Test
  void h94PartialObservationAbstains() throws Exception {
    CaptureOutcome outcome = capture(harnessFixture()
        .bean("serviceOne", "demo.SharedService", new String[] {"repo"})
        .secondLazyDefinition("serviceTwo", "demo.SharedService")
        .bean("repo", "demo.Repo", new String[0])
        .sources(
            "package demo;\npublic interface Repo {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class SharedService {\n"
                + "  @Autowired Repo repo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, outcome.envelope().path("resolvedBindings").size(),
        "a partial observation (the lazy sibling unscanned) abstains the"
            + " whole class");
  }

  /** H94b: the complete-observation control — both definitions active and
   *  identical: the rows coalesce (H71) and the binding emits. */
  @Test
  void h94bCompleteObservationCoalesces() throws Exception {
    CaptureOutcome outcome = capture(harnessFixture()
        .bean("serviceOne", "demo.SharedService", new String[] {"repo"})
        .bean("serviceTwo", "demo.SharedService", new String[] {"repo"})
        .bean("repo", "demo.Repo", new String[0])
        .sources(
            "package demo;\npublic interface Repo {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class SharedService {\n"
                + "  @Autowired Repo repo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(1, outcome.envelope().path("resolvedBindings").size());
  }

  /** H94c: the partial-observation guard counts by the binding-owner key
   *  — a JDK-proxied active singleton and its lazy sibling share the
   *  definition's source class, but the runtime type is the proxy: a
   *  guard keyed on the runtime class misses both count maps and
   *  publishes a class-wide selection from one instance (receipt: #315
   *  round-2 thread 4969623960 — ONE key for counting, the guard, and
   *  member discovery). The unproxied case is H94's control. */
  @Test
  void h94cPartialObservationCountsBySourceKey() throws Exception {
    CaptureOutcome outcome = capture(harnessFixture()
        .proxied("serviceOne", "demo.SharedServiceProxy",
            "demo.SharedService", new String[] {"repo"})
        .secondLazyDefinition("serviceTwo", "demo.SharedService")
        .bean("repo", "demo.Repo", new String[0])
        .sources(
            "package demo;\npublic interface Repo {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class SharedService {\n"
                + "  @Autowired Repo repo;\n"
                + "}\n",
            "package demo;\n"
                + "public class SharedServiceProxy extends SharedService {\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, outcome.envelope().path("resolvedBindings").size(),
        "the guard must look up the SOURCE class key: a proxied active"
            + " singleton with a lazy sibling is a partial observation");
  }

  /** H94f (DERIVED, carrying h94d's guard leg — PLAN-375 finding 4): an
   *  ABSTRACT template definition is NOT counted among
   *  definedTypeCounts — a template never instantiates, so it can never
   *  be an unobserved active definition; the active same-class bean's
   *  binding EMITS (the receipted third deviation from the corpus, whose
   *  defined pass had no abstract exclusion). */
  @Test
  void h94fAbstractTemplateNotCounted() throws Exception {
    CaptureOutcome outcome = capture(harnessFixture()
        .abstractTemplate("template", "demo.SharedService",
            new String[] {"repo"})
        .bean("serviceOne", "demo.SharedService", new String[] {"repo"})
        .bean("repo", "demo.Repo", new String[0])
        .sources(
            "package demo;\npublic interface Repo {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class SharedService {\n"
                + "  @Autowired Repo repo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(1, outcome.envelope().path("resolvedBindings").size(),
        "the abstract template is not an eligible defined definition —"
            + " the active bean's complete observation emits");
    assertTrue(candidateRows(outcome.envelope(), "template").isEmpty(),
        "the template's own candidates row still abstains (h94d's leg)");
  }

  /** H94g (DERIVED, carrying h94e's guard leg — PLAN-375 finding 4; the
   *  bot's static-Config.make() scenario): the guard counts a PRODUCER's
   *  definition under the PRODUCT class key (bindingOwnerType returns
   *  the runtime product type for factory-method beans) — a producer, an
   *  ordinary bean, and a lazy definition of the same class make a
   *  partial observation that abstains the whole class. A config-class
   *  keying would count the producer under demo.Config and emit. */
  @Test
  void h94gProducerKeysByProductClass() throws Exception {
    CaptureOutcome outcome = capture(harnessFixture()
        .bean("config", "demo.Config", new String[0])
        .staticProducer("widgetA", "demo.Widget", "make", "demo.Config",
            new String[] {"repo"})
        .bean("widgetB", "demo.Widget", new String[] {"repo"})
        .notInstantiated("widgetC", "demo.Widget")
        .bean("repo", "demo.Repo", new String[0])
        .sources(
            "package demo;\npublic interface Repo {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class Widget {\n"
                + "  @Autowired Repo repo;\n"
                + "}\n",
            "package demo;\n"
                + "public class Config {\n"
                + "  public static Widget make() { return new Widget(); }\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, outcome.envelope().path("resolvedBindings").size(),
        "a producer, an ordinary bean, and a lazy definition of one class"
            + " is a partial observation — the whole class abstains");
    assertEquals(0, outcome.run().getBeanCalls(),
        "the guard's abstention never probes getBean");
    assertTrue(!outcome.run().typeLookupInitialized(),
        "the guard's defined-pass type lookup is non-initializing");
  }

  /** H94h (DERIVED, the pre-push area-2 review's fail-open shape — the
   *  FOURTH deviation's boundary pin): the guard keys a PRODUCER under
   *  its PRODUCT class (the issue's binding contract: one
   *  bindingOwnerType key for both count passes, the guard, and member
   *  discovery — Spring injects the product's members, so a producer's
   *  observation is a Widget-owner observation, never a Config-owner
   *  one). A LAZY sibling definition of the CONFIGURATION class
   *  therefore abstains the Config class's own bindings but NOT the
   *  producer's: the unobserved Config definition cannot produce a
   *  Widget-member observation. The corpus's round-24 source keying
   *  (config-class) would abstain the producer here — this cell pins
   *  the issue-directed key and its fail-open boundary
   *  (PLAN-375 finding: the fourth deviation receipt). */
  @Test
  void h94hProducerKeyingIgnoresConfigClassSiblings() throws Exception {
    CaptureOutcome outcome = capture(harnessFixture()
        .bean("config", "demo.Config", new String[] {"repo"})
        .notInstantiated("configTwo", "demo.Config")
        .staticProducer("widgetA", "demo.Widget", "make", "demo.Config",
            new String[] {"repo"})
        .bean("repo", "demo.Repo", new String[0])
        .sources(
            "package demo;\npublic interface Repo {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class Widget {\n"
                + "  @Autowired Repo repo;\n"
                + "}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class Config {\n"
                + "  @Autowired Repo configRepo;\n"
                + "  public static Widget make() { return new Widget(); }\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(1, outcome.envelope().path("resolvedBindings").size(),
        "BOTH legs pin: the producer's product-class key is complete"
            + " (1/1) so its binding emits (corpus keying would abstain it"
            + " — 0 rows), AND the Config class is a partial observation"
            + " (2 defined > 1 active) so its own configRepo binding"
            + " abstains (a missing guard would emit it — 2 rows)");
    assertEquals("demo.Widget",
        onlyBinding(outcome.envelope()).path("injectionOwner").asText());
    assertEquals(0, outcome.run().getBeanCalls());
  }

  /** H33e (DERIVED, CodeRabbit PR #384 thread 5021365244): a lambda
   *  class can be a factory product's IDENTITY — Spring 5.3.31's
   *  FactoryBeanRegistrySupport#getTypeForFactoryBean returns
   *  getObjectType() UNCHECKED, so a definition-class FactoryBean's
   *  getType can read a HotSpot lambda class; on the factory route the
   *  ordinary path's $$Lambda check (the S2 h33d receipt) is never
   *  reached, and the row would carry an unstable lambda identity. The
   *  eager arm admits every other gate (the product is cached without
   *  an edge), so ONLY the lambda-identity check abstains the row —
   *  and a declared identity whose runtime product is a lambda KEEPS
   *  its row (the h33d semantics, pinned by the S2 lane). */
  @Test
  void h33eLambdaFactoryProductIdentityAbstains() throws Exception {
    CaptureOutcome outcome = capture(harnessFixture()
        .factoryBean("lambdaProduct", "demo.EagerLambdaFactory",
            "demo.Repo$$Lambda$1", true)
        .sources(
            "package demo;\n"
                + "class EagerLambdaFactory implements\n"
                + "    org.springframework.beans.factory.SmartFactoryBean {\n"
                + "  public Object getObject() { return null; }\n"
                + "  public Class<?> getObjectType() { return Repo$$Lambda$1.class; }\n"
                + "  public boolean isSingleton() { return true; }\n"
                + "  public boolean isEagerInit() { return true; }\n"
                + "}\n",
            "package demo;\n"
                + "class Repo$$Lambda$1 {}\n")
        .appPackages("demo"));
    assertTrue(candidateRows(outcome.envelope(), "lambdaProduct").isEmpty(),
        "a lambda class returned by getObjectType is never a candidate"
            + " identity — HotSpot lambda names embed a runtime address and"
            + " have no stable source spelling");
    assertEquals(0, outcome.run().getBeanCalls(),
        "the abstention never probes getBean");
  }

  /** H58c (DERIVED, CodeRabbit PR #384 thread 5021519815): routing
   *  precedence — Spring 5.3.31's ConfigurationClassBeanDefinitionReader
   *  records the HOLDER class as a static producer definition's bean
   *  class, so a holder that ITSELF implements FactoryBean reaches the
   *  definition-class factory route and would emit the PRODUCT identity
   *  (demo.Widget) — the producer contract (h58b) requires the DECLARED
   *  return (demo.SingletonDemoFactory) so the source producer join
   *  fires. The merged factory-method name routes the definition
   *  through producerIdentityType even when the holder implements
   *  FactoryBean; only factory-method-less definitions keep the direct
   *  product identity (the h29 family). */
  @Test
  void h58cFactoryHolderProducerKeepsDeclaredIdentity() throws Exception {
    CaptureOutcome outcome = capture(harnessFixture()
        .factoryBeanProducer("widget", "demo.Widget", "widget",
            "demo.FactoryConfig", "demo.SingletonDemoFactory",
            new String[] {"widget"}, true)
        .sources(
            "package demo;\n"
                + "public class FactoryConfig implements\n"
                + "    org.springframework.beans.factory.FactoryBean {\n"
                + "  public Object getObject() { return null; }\n"
                + "  public Class<?> getObjectType() { return Widget.class; }\n"
                + "  public boolean isSingleton() { return true; }\n"
                + "  public static SingletonDemoFactory widget()\n"
                + "      { return new SingletonDemoFactory(); }\n"
                + "}\n",
            "package demo;\n"
                + "public class SingletonDemoFactory implements\n"
                + "    org.springframework.beans.factory.FactoryBean {\n"
                + "  public Object getObject() { return null; }\n"
                + "  public Class<?> getObjectType() { return Widget.class; }\n"
                + "  public boolean isSingleton() { return true; }\n"
                + "}\n",
            "package demo;\npublic class Widget {}\n")
        .appPackages("demo"));
    JsonNode row = candidateRow(outcome.envelope(), "widget");
    assertEquals("demo.SingletonDemoFactory", row.path("candidateType").asText(),
        "the DECLARED return is the joinable producer identity — never the"
            + " runtime product, even when the holder implements"
            + " FactoryBean");
    assertEquals("demo.FactoryConfig", row.path("declaringType").asText());
    assertEquals("widget", row.path("producerMethod").asText());
    assertTrue(row.path("active").asBoolean(),
        "the CR3 product-activeness semantics still gate the row");
    assertEquals(0, outcome.run().getBeanCalls(),
        "the row is admitted through the non-creating cache read");
  }

  /** H58d (DERIVED, CodeRabbit PR #384 thread 5022218437 — the BINDING
   *  mirror of h58c/5021519815): a static producer whose HOLDER
   *  implements FactoryBean but whose product is an ORDINARY object was
   *  misclassified in the binding pass — classifyFactoryProduced tested
   *  isFactoryShaped (the bean class) BEFORE the merged factory-method
   *  name, took the factory arm, and factoryTargetObservable read
   *  isSingleton null off the non-factory singleton → the binding
   *  abstained while the candidate pass emitted the row. Both passes
   *  now agree: the factory-method name routes first; isFactoryShaped
   *  applies only to factory-method-less definitions. The candidate-row
   *  leg is h58c's control (pinned at 1aa77a19); this cell pins the
   *  binding leg. */
  @Test
  void h58dFactoryHolderOrdinaryProducerBindingEmits() throws Exception {
    CaptureOutcome outcome = capture(harnessFixture()
        .staticProducer("widget", "demo.Widget", "widget", "demo.HolderConfig",
            new String[] {"widget"})
        .bean("consumer", "demo.WidgetConsumer", new String[] {"widget"})
        .sources(
            "package demo;\n"
                + "public class HolderConfig implements\n"
                + "    org.springframework.beans.factory.FactoryBean {\n"
                + "  public Object getObject() { return null; }\n"
                + "  public Class<?> getObjectType() { return Widget.class; }\n"
                + "  public boolean isSingleton() { return true; }\n"
                + "  public static Widget widget() { return new Widget(); }\n"
                + "}\n",
            "package demo;\npublic class Widget {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class WidgetConsumer {\n"
                + "  @Autowired(required = false) Widget widget;\n"
                + "}\n")
        .appPackages("demo"));
    JsonNode row = candidateRow(outcome.envelope(), "widget");
    assertTrue(row.path("active").asBoolean(),
        "the candidate pass classifies widget() as an ordinary producer"
            + " (the 1aa77a19 fix) — the control leg");
    assertEquals("widget",
        onlyBinding(outcome.envelope()).path("candidateId").asText(),
        "the binding pass agrees: an ordinary producer's target emits —"
            + " never the factory arm for a FactoryBean-implementing holder");
    assertEquals(0, outcome.run().getBeanCalls());
  }

  /** H94i (DERIVED, CodeRabbit PR #384 thread 5021624635 — MAJOR): a
   *  lazy producer is counted under its PREDICTED type (getType on an
   *  uninstantiated factory-method bean reads the declared return),
   *  which can be a SUPERTYPE of the runtime class it would produce —
   *  the runtime owner class then looks fully observed and its member
   *  bindings publish from one bean. The guard abstains every active
   *  owner key K for which an unobserved eligible producer's predicted
   *  type P satisfies P != K && P.isAssignableFrom(K) — the necessary
   *  condition (a produced K is assignable to the declared return).
   *  Member discovery keeps the runtime key; the lazy producer is never
   *  instantiated. The ControlService leg pins the abstention's
   *  scope: only the Owner class abstains. */
  @Test
  void h94iSupertypePredictedLazyProducerAbstainsOwner() throws Exception {
    CaptureOutcome outcome = capture(harnessFixture()
        .staticProducer("ownerOne", "demo.Owner", "ownerOne", "demo.ApiConfig",
            new String[] {"repo"})
        .lazyStaticProducer("ownerTwo", "demo.Api", "ownerTwo",
            "demo.ApiConfig")
        .bean("controlService", "demo.ControlService", new String[] {"other"})
        .bean("repo", "demo.Repo", new String[0])
        .bean("other", "demo.Other", new String[0])
        .sources(
            "package demo;\npublic interface Repo {}\n",
            "package demo;\npublic class Other {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class ControlService {\n"
                + "  @Autowired Other other;\n"
                + "}\n",
            "package demo;\npublic interface Api {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class Owner implements Api {\n"
                + "  @Autowired Repo repo;\n"
                + "}\n",
            "package demo;\n"
                + "public class ApiConfig {\n"
                + "  public static Api ownerOne() { return new Owner(); }\n"
                + "  public static Api ownerTwo() { return new Owner(); }\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(1, outcome.envelope().path("resolvedBindings").size(),
        "the unobserved ownerTwo producer declares Api — a supertype of the"
            + " runtime Owner — so the Owner class abstains; the"
            + " ControlService binding survives (the abstention is scoped)");
    assertEquals("demo.ControlService",
        onlyBinding(outcome.envelope()).path("injectionOwner").asText());
    assertEquals(0, outcome.run().getBeanCalls(),
        "the lazy producer is classified from its declared return — never"
            + " instantiated");
  }

  /** H94j (DERIVED, CodeRabbit PR #384 thread 5021624651): an eligible
   *  definition whose getType reads NULL — Spring 5.3.31's
   *  getTypeForFactoryMethod returns null for overloaded factory methods
   *  with unrelated returns — was silently skipped by the guard's
   *  defined pass (the corpus had the same fail-open). A definition
   *  whose product class is unobservable abstains ALL active owner
   *  keys: the owner-direction scope choice receipted in PLAN-375 (a
   *  false DEFINITE is the primary bug class; the enumerated-overload
   *  alternative would need a second factory-return resolver, which the
   *  ownership contract forbids). */
  @Test
  void h94jUnresolvedTypeDefinitionAbstainsAll() throws Exception {
    CaptureOutcome outcome = capture(harnessFixture()
        .bean("ownerBean", "demo.Owner", new String[] {"repo"})
        .bean("controlService", "demo.ControlService", new String[] {"other"})
        .lazyStaticProducer("ambiguous", null, "create", "demo.AmbiguousConfig")
        .bean("repo", "demo.Repo", new String[0])
        .bean("other", "demo.Other", new String[0])
        .sources(
            "package demo;\npublic interface Repo {}\n",
            "package demo;\npublic class Other {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class ControlService {\n"
                + "  @Autowired Other other;\n"
                + "}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class Owner {\n"
                + "  @Autowired Repo repo;\n"
                + "}\n",
            "package demo;\n"
                + "public class AmbiguousConfig {\n"
                + "  public static Owner create() { return new Owner(); }\n"
                + "  public static String create(int i) { return \"x\"; }\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, outcome.envelope().path("resolvedBindings").size(),
        "an unobserved eligible definition whose product type is"
            + " unobservable abstains every active owner class — it could"
            + " produce any of them (the receipted owner-direction scope)");
    assertEquals(0, outcome.run().getBeanCalls());
  }
}
