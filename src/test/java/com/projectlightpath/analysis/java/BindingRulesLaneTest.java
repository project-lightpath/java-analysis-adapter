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
 * The S3 capture-harness lane (issue #373, under #308): boots the capture
 * harness — {@code tools/capture/CaptureMain}, {@code ContainerSurface},
 * {@code CandidateScanner}, {@code BindingScanner},
 * {@code GenericQualifierMatcher} — through S1's
 * {@code Fixture.harnessSource} integration point and pins the binding
 * pass: injection-point discovery, Rules A–D, the F3
 * ambiguous-candidate-set abstention, constructor selection, the shape
 * guards, and the interim Rule E seam.
 *
 * <p>Interim Rule E seam (issue #373): {@code BindingScanner.emitBinding}
 * calls {@code GenericQualifierMatcher.compatible(...)}, whose body at
 * THIS boundary accepts raw/erased matches and abstains parameterized
 * members. S3's emitting cells bind raw-type members; the
 * provider-guard cells h97/h97b/h97c PIN NOTHING at this boundary beyond
 * the seam (their abstained members are parameterized) — the issue
 * receipts this, and S4-PR1's acceptance MUST re-run this lane and must
 * fail if any provider FQCN guard is removed (that re-run is these
 * cells' discriminating environment; the {@code other} legs of h97/h97b
 * DO discriminate here).
 *
 * <p>Stacking boundaries: factory-shaped BOUND targets pass only through
 * the S5 CR3 binding arm (issue #375); the partial-observation guard is
 * S5's (both landed — this lane re-runs as their blast-radius check);
 * the real Rule E matching is S4's (landed). The binding legs of
 * h17/h20/h22/h52/h53/h56b are re-asserted here as named legs of those
 * S2-owned cells (their candidates legs live in
 * {@code BootAndCandidateLaneTest}).
 *
 * <p>The harness sources are read from the SOURCE tree (surefire's
 * working directory is the module basedir), never the copied
 * target/test-classes tree (AGENTS #231 stale-fixture lesson).
 */
class BindingRulesLaneTest {

  @TempDir Path temp;

  private static final ObjectMapper JSON = new ObjectMapper();

  private static final List<Path> HARNESS = List.of(
      Path.of("tools/capture/CaptureMain.java"),
      Path.of("tools/capture/ContainerSurface.java"),
      Path.of("tools/capture/CandidateScanner.java"),
      Path.of("tools/capture/BindingScanner.java"),
      Path.of("tools/capture/GenericQualifierMatcher.java"),
      Path.of("tools/capture/FactoryProductRules.java"));

  /** S5 (issue #375): the SIXth harness file — CandidateScanner
   *  references FactoryProductRules, and the empty-classpath compile
   *  fails without it. Behavior-neutral for this lane's fixtures (no S3
   *  fixture is factory-shaped; PLAN-375 blast-radius pass). */

  private static CaptureLaneSupport.Fixture harnessFixture() {
    return new CaptureLaneSupport.Fixture()
        .harnessSource(HARNESS.toArray(Path[]::new));
  }

  /** Runs the harness and parses the written envelope; asserts success. */
  private JsonNode capture(CaptureLaneSupport.Fixture fixture) throws Exception {
    try (CaptureLaneSupport.BootSession session =
        CaptureLaneSupport.compileAndBoot(fixture, temp)) {
      assertEquals(0, session.run.exitCode(), "capture must succeed");
      assertTrue(Files.exists(session.run.outputFile()),
          "a successful capture writes the envelope");
      return JSON.readTree(Files.readString(session.run.outputFile()));
    }
  }

  private static JsonNode onlyBinding(JsonNode envelope) {
    assertEquals(1, envelope.path("resolvedBindings").size(),
        "exactly one binding row expected");
    return envelope.path("resolvedBindings").get(0);
  }

  // ---------------------------------------------------------------------
  // Member naming/shape cells.
  // ---------------------------------------------------------------------

  /** H4: field injection — member is the field name, no parameterIndex. */
  @Test
  void h4FieldInjectionMemberIsFieldNameWithoutIndex() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("fieldService", "demo.FieldService", new String[] {"accountRepository"})
        .bean("accountRepository", "demo.AccountRepository", new String[0])
        .sources(
            "package demo;\npublic interface AccountRepository {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class FieldService {\n"
                + "  @Autowired AccountRepository repository;\n"
                + "}\n")
        .appPackages("demo"));
    JsonNode binding = onlyBinding(envelope);
    assertEquals("repository", binding.path("injectionMember").asText());
    assertTrue(binding.path("parameterIndex").isMissingNode()
        || binding.path("parameterIndex").isNull(),
        "a field point carries no parameterIndex");
    assertEquals("demo.FieldService", binding.path("injectionOwner").asText());
    assertEquals("demo.AccountRepository", binding.path("injectionType").asText());
    assertEquals("accountRepository", binding.path("candidateId").asText());
    assertTrue(binding.path("selected").asBoolean());
    assertTrue(binding.path("active").asBoolean());
    assertFalse(binding.path("selectionReason").asText().isBlank());
    assertFalse(binding.path("id").asText().isBlank());
  }

  /** H5: setter injection — member is the method name. */
  @Test
  void h5SetterInjectionMemberIsMethodName() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("setterService", "demo.SetterService", new String[] {"accountRepository"})
        .bean("accountRepository", "demo.AccountRepository", new String[0])
        .sources(
            "package demo;\npublic interface AccountRepository {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class SetterService {\n"
                + "  @Autowired void setRepository(AccountRepository repository) {}\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("setRepository",
        onlyBinding(envelope).path("injectionMember").asText());
  }

  /** H6: the ambiguous-candidate-set abstention (the F3 restriction) — a
   *  type-match set intersected with the dependency edges must be a
   *  singleton; here ONE constructor parameter's type-match set holds two
   *  beans, both carrying edges (this is F3's cell, not Rule B's: Rule B
   *  cannot mask a single-member fixture). */
  @Test
  void h6AmbiguousTypeMatchAbstains() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("accountService", "demo.AccountService",
            new String[] {"accountRepository", "otherRepository"})
        .bean("accountRepository", "demo.AccountRepository", new String[0])
        .bean("otherRepository", "demo.OtherRepository", new String[0])
        .sources(
            "package demo;\npublic interface AccountRepository {}\n",
            "package demo;\npublic class OtherRepository implements AccountRepository {}\n",
            "package demo;\npublic class AccountService {\n"
                + "  public AccountService(AccountRepository repository) {}\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size());
  }

  /** H7: a raw javax.inject.Provider parameter abstains through the FQCN
   *  shape guard — the member is RAW, so the interim Rule E seam would
   *  accept it; only the guard stands between the edge and the row. */
  @Test
  void h7ProviderParameterAbstains() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("providerService", "demo.ProviderService",
            new String[] {"providerImpl"})
        .bean("providerImpl", "demo.ProviderImpl", new String[0])
        .sources(
            "package demo;\n"
                + "public class ProviderImpl implements javax.inject.Provider {\n"
                + "  public Object get() { return null; }\n"
                + "}\n",
            "package demo;\npublic class ProviderService {\n"
                + "  public ProviderService(javax.inject.Provider provider) {}\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size());
  }

  /** H8: a RAW List parameter (Rule E never fires) — only the collection
   *  guard prevents the binding row. */
  @Test
  void h8CollectionParameterAbstains() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("listService", "demo.ListService", new String[] {"itemList"})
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

  /** H9: a parameterized member abstains at THIS boundary through the
   *  interim Rule E seam (a raw bean cannot establish generic
   *  compatibility; the corpus abstained through Rule E's
   *  raw-instantiation rule — same verdict). S4 restores the matching
   *  semantics; the erased injectionType spelling of a COMPATIBLE
   *  binding is then pinned by S4's cells. */
  @Test
  void h9GenericParameterTypeIsErased() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("genericService", "demo.GenericService",
            new String[] {"genericRepository"})
        .bean("genericRepository", "demo.GenericRepository", new String[0])
        .sources(
            "package demo;\npublic interface GenericRepository<T, ID> {}\n",
            "package demo;\npublic class GenericService {\n"
                + "  public GenericService(GenericRepository<String, Long> repository) {}\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "the interim seam abstains parameterized members — compatibility"
            + " cannot be established without the S4 matcher");
  }

  /** H14: a $-nested owner is emitted .-spelled. */
  @Test
  void h14NestedOwnerIsDotSpelled() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("service", "demo.Outer$Service", new String[] {"accountRepository"})
        .bean("accountRepository", "demo.AccountRepository", new String[0])
        .sources(
            "package demo;\npublic interface AccountRepository {}\n",
            "package demo;\npublic class Outer {\n"
                + "  public static class Service {\n"
                + "    public Service(AccountRepository repository) {}\n"
                + "  }\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("demo.Outer.Service",
        onlyBinding(envelope).path("injectionOwner").asText());
  }

  /** H31: static @Autowired members abstain (Spring 5.3.31 skips them);
   *  each member requests a DISTINCT type so the cell discriminates the
   *  static skip itself (Rule B cannot mask it). */
  @Test
  void h31StaticMembersAbstain() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("service", "demo.StaticService",
            new String[] {"repoA", "repoB", "repoC"})
        .bean("repoA", "demo.RepoA", new String[0])
        .bean("repoB", "demo.RepoB", new String[0])
        .bean("repoC", "demo.RepoC", new String[0])
        .sources(
            "package demo;\npublic interface RepoA {}\n",
            "package demo;\npublic interface RepoB {}\n",
            "package demo;\npublic interface RepoC {}\n",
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

  /** H96: generic BRIDGE methods are excluded — the compiler generates
   *  setRepo(Repo) beside the user's setRepo(UserRepo); T is BOUNDED to
   *  Repo (unbounded T erases to Object and pins nothing), so the bridge
   *  also matches userRepo and the member-level assertions tell the
   *  source method from the bridge. */
  @Test
  void h96BridgeMethodsExcluded() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("service", "demo.BridgeService",
            new String[] {"userRepo", "other"})
        .bean("userRepo", "demo.UserRepo", new String[0])
        .bean("other", "demo.Other", new String[0])
        .sources(
            "package demo;\npublic interface Repo {}\n",
            "package demo;\npublic class UserRepo implements Repo {}\n",
            "package demo;\npublic class Other {}\n",
            "package demo;\npublic interface Setter<T extends Repo> {\n"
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
    assertEquals(2, envelope.path("resolvedBindings").size(),
        "the bridge method is excluded; only the user method and the field emit");
    for (JsonNode row : envelope.path("resolvedBindings")) {
      if ("setRepo".equals(row.path("injectionMember").asText())) {
        assertEquals("demo.UserRepo", row.path("injectionType").asText(),
            "the emitted setter row is the SOURCE method (UserRepo), not the"
                + " bridge (Repo)");
      } else {
        assertEquals("other", row.path("injectionMember").asText(),
            "the second row belongs to the other field");
      }
    }
  }

  /** H97: ObjectFactory injection points abstain — Spring supplies its
   *  OWN deferred resolver. PIN-NOTHING-AT-S3 receipt (issue #373): the
   *  abstained member is PARAMETERIZED, so the interim Rule E seam
   *  abstains it regardless of the wrapper FQCN guard; the typed
   *  ObjectFactory<Repo> implementation bean and the {@code other} leg
   *  keep the fixture discriminating-ready, and S4's re-run of this lane
   *  is the cell's discriminating environment. */
  @Test
  void h97ObjectFactoryPointsAbstain() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("service", "demo.ObjectFactoryService",
            new String[] {"manualProvider", "other"})
        .bean("manualProvider", "demo.ManualRepoFactory", new String[0])
        .bean("other", "demo.Other", new String[0])
        .sources(
            "package demo;\npublic interface Repo {}\n",
            "package demo;\npublic class Other {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.ObjectFactory;\n"
                + "public class ManualRepoFactory implements ObjectFactory<Repo> {\n"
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
    assertEquals("other", onlyBinding(envelope).path("injectionMember").asText());
  }

  /** H97b: jakarta.inject.Provider points abstain (Spring 6.1 supplies a
   *  deferred resolver for the Jakarta FQN exactly like the javax form).
   *  PIN-NOTHING-AT-S3 receipt as h97: the member is parameterized, the
   *  interim seam abstains it; the typed Provider<Repo> bean keeps the
   *  fixture discriminating-ready for S4's re-run. */
  @Test
  void h97bJakartaProviderPointsAbstain() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("service", "demo.JakartaProviderService",
            new String[] {"manualProvider", "other"})
        .bean("manualProvider", "demo.ManualJakartaRepoProvider", new String[0])
        .bean("other", "demo.Other", new String[0])
        .sources(
            "package demo;\npublic interface Repo {}\n",
            "package demo;\npublic class Other {}\n",
            "package demo;\n"
                + "import jakarta.inject.Provider;\n"
                + "public class ManualJakartaRepoProvider implements Provider<Repo> {\n"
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
    assertEquals("other", onlyBinding(envelope).path("injectionMember").asText());
  }

  /** H97c (NEW in the rebuild, issue #373): the
   *  org.springframework.beans.factory.ObjectProvider FQCN guard existed
   *  unpinned in the old tree (its round-24 comment); the rebuild pins
   *  it with a typed-provider bean mirroring h97b's discrimination.
   *  PIN-NOTHING-AT-S3 receipt as h97/h97b: the member is parameterized,
   *  the interim seam abstains it; S4's re-run must fail if the
   *  ObjectProvider FQCN guard is removed. */
  @Test
  void h97cObjectProviderPointsAbstain() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("service", "demo.ObjectProviderService",
            new String[] {"manualProvider", "other"})
        .bean("manualProvider", "demo.ManualRepoProvider", new String[0])
        .bean("other", "demo.Other", new String[0])
        .sources(
            "package demo;\npublic interface Repo {}\n",
            "package demo;\npublic class Other {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.ObjectProvider;\n"
                + "public class ManualRepoProvider implements ObjectProvider<Repo> {\n"
                + "  public Repo getObject() { return null; }\n"
                + "}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.ObjectProvider;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class ObjectProviderService {\n"
                + "  @Autowired(required = false) ObjectProvider<Repo> repoProvider;\n"
                + "  @Autowired Other other;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(1, envelope.path("resolvedBindings").size());
    assertEquals("other", onlyBinding(envelope).path("injectionMember").asText());
  }

  /** H79: Optional injection points abstain — the RAW capture isolates
   *  the java.util.Optional class-identity guard at THIS boundary (a raw
   *  member alone passes the interim Rule E seam and carries a live
   *  type-match plus edge, so only the guard blocks its row); the
   *  PARAMETERIZED capture pins the seam itself (pin-nothing-at-S3
   *  beyond the seam, like h97 — S4's re-run is its discriminating
   *  environment). */
  @Test
  void h79OptionalInjectionPointsAbstain() throws Exception {
    JsonNode parameterized = capture(harnessFixture()
        .bean("service", "demo.OptionalService",
            new String[] {"optionalRepoBean"})
        .staticProducer("optionalRepoBean", "java.util.Optional",
            "optionalRepoBean", "demo.OptionalBean", new String[0])
        .sources(
            "package demo;\npublic interface Repo {}\n",
            "package demo;\n"
                + "import java.util.Optional;\n"
                + "public class OptionalBean {\n"
                + "  public static Optional<Repo> optionalRepoBean() {\n"
                + "    return Optional.empty();\n"
                + "  }\n"
                + "}\n",
            "package demo;\n"
                + "import java.util.Optional;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class OptionalService {\n"
                + "  @Autowired(required = false) Optional<Repo> repo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, parameterized.path("resolvedBindings").size(),
        "the parameterized Optional point pins the interim seam (it"
            + " abstains regardless of the guard at this boundary)");

    JsonNode raw = capture(harnessFixture()
        .bean("service", "demo.OptionalService",
            new String[] {"optionalRepoBean"})
        .staticProducer("optionalRepoBean", "java.util.Optional",
            "optionalRepoBean", "demo.OptionalBean", new String[0])
        .sources(
            "package demo;\npublic interface Repo {}\n",
            "package demo;\n"
                + "import java.util.Optional;\n"
                + "public class OptionalBean {\n"
                + "  public static Optional<Repo> optionalRepoBean() {\n"
                + "    return Optional.empty();\n"
                + "  }\n"
                + "}\n",
            "package demo;\n"
                + "import java.util.Optional;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class OptionalService {\n"
                + "  @Autowired(required = false) Optional rawRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, raw.path("resolvedBindings").size(),
        "a RAW Optional point is blocked only by the class-identity guard"
            + " — removing it would bind the Optional-typed bean");
  }

  /** H83: the Optional abstention matches java.util.Optional by CLASS
   *  identity — an application's own demo.Optional type stays eligible. */
  @Test
  void h83ApplicationOptionalTypeStaysEligible() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("service", "demo.OptionalHolder", new String[] {"optionalBean"})
        .bean("optionalBean", "demo.Optional", new String[0])
        .sources(
            "package demo;\npublic class Optional {\n"
                + "  private final Repo repo;\n"
                + "  public Optional(Repo repo) { this.repo = repo; }\n"
                + "}\n",
            "package demo;\npublic interface Repo {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class OptionalHolder {\n"
                + "  @Autowired(required = false) Optional optionalBean;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("optionalBean",
        onlyBinding(envelope).path("candidateId").asText(),
        "the application's own Optional type is not the wrapper");
  }

  /** H92: a @Lazy injection point abstains — Spring defers resolution to
   *  first use; the pre-use dependency list carries only @DependsOn
   *  edges, and attributing a selection from the early list fabricates
   *  one Spring has not made. Direct or composed (meta-annotation walk
   *  with cycle protection). */
  @Test
  void h92LazyInjectionPointsAbstain() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("service", "demo.LazyService", new String[] {"repoA", "other"})
        .bean("repoA", "demo.RepoA", new String[0])
        .bean("other", "demo.Other", new String[0])
        .sources(
            "package demo;\npublic interface Repo {}\n",
            "package demo;\npublic class RepoA implements Repo {}\n",
            "package demo;\npublic class Other {}\n",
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
        "the @Lazy field abstains; the eager field still binds");
  }

  // ---------------------------------------------------------------------
  // Rules C/D filter cells.
  // ---------------------------------------------------------------------

  /** H13: a @DependsOn edge to a same-interface bean is not selection
   *  evidence — getDependenciesForBean alone never selects; the F3
   *  intersection (two type-matches here) abstains. */
  @Test
  void h13DependsOnEdgeIsNotSelectionEvidence() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("accountService", "demo.AccountService",
            new String[] {"accountRepository", "dependsOnRepository"})
        .bean("accountRepository", "demo.AccountRepository", new String[0])
        .bean("dependsOnRepository", "demo.DependsOnRepository", new String[0])
        .sources(
            "package demo;\npublic interface AccountRepository {}\n",
            "package demo;\npublic class DependsOnRepository implements AccountRepository {}\n",
            "package demo;\npublic class AccountService {\n"
                + "  public AccountService(AccountRepository repository) {}\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size());
  }

  /** H18: an inherited-superclass injection point abstains — declared
   *  members only; the type-matching bean AND the edge exist, so ONLY
   *  the declared-class reflection rule prevents the row. */
  @Test
  void h18InheritedSuperclassInjectionPointAbstains() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("subService", "demo.SubService", new String[] {"repository"})
        .bean("repository", "demo.Repository", new String[0])
        .sources(
            "package demo;\npublic interface Repository {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class SuperService {\n"
                + "  @Autowired Repository repository;\n"
                + "}\n",
            "package demo;\npublic class SubService extends SuperService {}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size());
  }

  /** H19: a @Resource member abstains — only @Autowired members are
   *  scanned; the type-matching bean and the edge exist, so only the
   *  @Autowired-only rule prevents the row. */
  @Test
  void h19ResourceAnnotatedMemberAbstains() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("resourceService", "demo.ResourceService",
            new String[] {"repository"})
        .bean("repository", "demo.Repository", new String[0])
        .sources(
            "package demo;\npublic interface Repository {}\n",
            "package demo;\n"
                + "import jakarta.annotation.Resource;\n"
                + "public class ResourceService {\n"
                + "  @Resource Repository repository;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size());
  }

  /** H24 (Rule B): two members requesting the same type cannot be
   *  attributed — both abstain; a different-type member still emits. */
  @Test
  void h24TwoSameTypeMembersAbstain() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("service", "demo.Service", new String[] {"repoA", "repoB"})
        .bean("repoA", "demo.RepoA", new String[0])
        .bean("repoB", "demo.RepoB", new String[0])
        .sources(
            "package demo;\npublic interface RepoA {}\n",
            "package demo;\npublic interface RepoB {}\n",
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
   *  failing the capture (the mini's getBeanDefinition THROWS; the
   *  containsBeanDefinition guard runs first). */
  @Test
  void h25DefinitionLessSingletonTargetAbstains() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("service", "demo.Service",
            new String[] {"externalRepo", "repoB"})
        .definitionLess("externalRepo", "demo.Repo", new String[0])
        .bean("repoB", "demo.RepoB", new String[0])
        .sources(
            "package demo;\npublic interface Repo {}\n",
            "package demo;\npublic interface RepoB {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class Service {\n"
                + "  public Service(Repo repo) {}\n"
                + "  @Autowired RepoB repoB;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(2, envelope.path("candidates").size(),
        "the service and repoB rows exist; externalRepo has no definition");
    assertEquals(1, envelope.path("resolvedBindings").size());
    assertEquals("repoB", onlyBinding(envelope).path("injectionMember").asText());
  }

  /** H32: loop 2 reflects the PRODUCT class for factory-method beans —
   *  the config's members are scanned once (for the config bean itself),
   *  never duplicated under the product. */
  @Test
  void h32LoopTwoOwnerIsTheProductNotTheConfig() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("config", "demo.Config", new String[] {"repoB"})
        .producer("widget", "demo.Widget", "config", "widget",
            new String[] {"repoA"})
        .bean("repoA", "demo.RepoA", new String[0])
        .bean("repoB", "demo.RepoB", new String[0])
        .sources(
            "package demo;\npublic interface RepoA {}\n",
            "package demo;\npublic interface RepoB {}\n",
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

  /** H34 (Rule C): a type-match that is not an autowire candidate was
   *  never Spring's selection — abstain rather than fabricate it. */
  @Test
  void h34NonAutowireCandidateAbstains() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("service", "demo.Service", new String[] {"repoA", "repoB"})
        .nonAutowireCandidate("repoA", "demo.RepoA", new String[0])
        .bean("repoB", "demo.RepoB", new String[0])
        .sources(
            "package demo;\npublic interface RepoA {}\n",
            "package demo;\npublic interface RepoB {}\n",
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

  /** H35 (Rule D): members/parameters carrying any qualifier annotation
   *  (Spring @Qualifier direct, javax @Named on the parameter; direct or
   *  one meta-annotation level deep) abstain; the unqualified member
   *  still emits. The two qualified members request DIFFERENT types so
   *  Rule B cannot mask the qualifier guards. */
  @Test
  void h35QualifiedMembersAbstain() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("service", "demo.Service",
            new String[] {"repoA", "repoB", "repoC"})
        .bean("repoA", "demo.RepoA", new String[0])
        .bean("repoB", "demo.RepoB", new String[0])
        .bean("repoC", "demo.RepoC", new String[0])
        .sources(
            "package demo;\npublic interface RepoA {}\n",
            "package demo;\npublic interface RepoB {}\n",
            "package demo;\npublic interface RepoC {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "import org.springframework.beans.factory.annotation.Qualifier;\n"
                + "public class Service {\n"
                + "  @Autowired @Qualifier(\"jdbc\") RepoA qualifiedField;\n"
                + "  @Autowired void setQualified(@javax.inject.Named(\"jdbc\") RepoB repoB) {}\n"
                + "  @Autowired RepoC repoC;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(1, envelope.path("resolvedBindings").size());
    assertEquals("repoC", onlyBinding(envelope).path("injectionMember").asText());
  }

  /** H82: @Value injection points are never bean bindings — Spring
   *  resolves the suggested value BEFORE searching candidates. Each
   *  valued member requests a DISTINCT type (Rule B cannot mask them)
   *  and carries a live type-match plus edge, so ONLY the @Value rule
   *  blocks its row; the unqualified member still emits. The corpus's
   *  constructor leg (masked there by the no-arg-sibling ambiguity) is
   *  dropped: it pinned nothing. */
  @Test
  void h82ValueAnnotatedPointsAbstain() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("service", "demo.ValueService",
            new String[] {"repo", "otherB", "other"})
        .bean("repo", "demo.Repo", new String[0])
        .bean("otherB", "demo.OtherB", new String[0])
        .bean("other", "demo.Other", new String[0])
        .sources(
            "package demo;\npublic interface Repo {}\n",
            "package demo;\npublic interface OtherB {}\n",
            "package demo;\npublic class Other {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "import org.springframework.beans.factory.annotation.Value;\n"
                + "public class ValueService {\n"
                + "  @Autowired @Value(\"#{null}\") Repo valuedField;\n"
                + "  @Autowired\n"
                + "  void setValued(@Value(\"#{null}\") OtherB otherB) {}\n"
                + "  @Autowired Other other;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(1, envelope.path("resolvedBindings").size(),
        "the valued field and the valued setter param abstain — only the"
            + " unqualified member emits");
    assertEquals("other", onlyBinding(envelope).path("injectionMember").asText());
  }

  // ---------------------------------------------------------------------
  // Constructor selection / Rule A cells.
  // ---------------------------------------------------------------------

  /** H23 (Rule A): a factory-product constructor was invoked by the
   *  factory method, never Spring-autowired — abstain the whole
   *  constructor; the product's @Autowired FIELD (distinct type) still
   *  emits. */
  @Test
  void h23FactoryProductConstructorAbstainsFieldEmits() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("config", "demo.Config", new String[0])
        .producer("service", "demo.Service", "config", "service",
            new String[] {"repoA", "repoB"})
        .bean("repoA", "demo.RepoA", new String[0])
        .bean("repoB", "demo.RepoB", new String[0])
        .sources(
            "package demo;\npublic interface RepoA {}\n",
            "package demo;\npublic interface RepoB {}\n",
            "package demo;\npublic class Config {}\n",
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

  /** H60: when the class has a public no-arg constructor and the chosen
   *  constructor is the @Autowired (skippable) one, the constructor that
   *  ran is UNIDENTIFIABLE through the observable surface — the whole
   *  constructor abstains (Rule F v2; the required=false no-arg sibling
   *  residual is receipted in #315's round-12/13 threads, kept as-is). */
  @Test
  void h60OptionalConstructorSkipAbstains() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("service", "demo.OptionalCtorService", new String[] {"repo"})
        .bean("repo", "demo.Repo", new String[0])
        .sources(
            "package demo;\npublic interface Repo {}\n",
            "package demo;\npublic class Missing {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class OptionalCtorService {\n"
                + "  public OptionalCtorService() {}\n"
                + "  @Autowired(required = false)\n"
                + "  public OptionalCtorService(Repo repo, Missing missing) {}\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "Spring ran the no-arg constructor — the edge must not fabricate a"
            + " binding for the skipped one");
  }

  /** H60b: even with every parameter satisfiable, the constructor that
   *  ran is UNIDENTIFIABLE (erased matches are not proof) — the optional
   *  constructor abstains whenever the no-arg alternative exists. */
  @Test
  void h60bOptionalConstructorUnidentifiableAbstains() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("service", "demo.OptionalCtorService",
            new String[] {"repo", "missing"})
        .bean("repo", "demo.Repo", new String[0])
        .bean("missing", "demo.Missing", new String[0])
        .sources(
            "package demo;\npublic interface Repo {}\n",
            "package demo;\npublic class Missing {}\n",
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

  /** H69: Spring can fall back to a NON-PUBLIC no-arg constructor beside
   *  a public @Autowired(required=false) one — the ambiguity check counts
   *  ANY no-arg constructor, not just public ones. */
  @Test
  void h69NonPublicNoArgFallbackAbstains() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("service", "demo.PrivateFallbackService", new String[] {"repo"})
        .bean("repo", "demo.Repo", new String[0])
        .sources(
            "package demo;\npublic interface Repo {}\n",
            "package demo;\npublic class Missing {}\n",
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

  /** H74: Spring treats EVERY @Autowired constructor as a candidate
   *  (whatever its visibility) and picks the most-satisfiable — with more
   *  than one, the selection is unidentifiable and the whole constructor
   *  path abstains. */
  @Test
  void h74MultipleAutowiredConstructorsAbstain() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("service", "demo.MultiCtorService",
            new String[] {"repo", "other"})
        .bean("repo", "demo.Repo", new String[0])
        .bean("other", "demo.Other", new String[0])
        .sources(
            "package demo;\npublic interface Repo {}\n",
            "package demo;\npublic class Other {}\n",
            "package demo;\npublic class Missing {}\n",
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

  /** H74b: a NON-PUBLIC @Autowired constructor abstains rather than
   *  substituting a public overload — AutowiredAnnotationBeanPostProcessor
   *  treats every @Autowired constructor as a candidate whatever its
   *  visibility; when the marked candidate is non-public, Spring ran IT. */
  @Test
  void h74bAutowiredNonPublicConstructorAbstainsNotSubstitutes() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("service", "demo.Service", new String[] {"repo"})
        .bean("repo", "demo.Repo", new String[0])
        .sources(
            "package demo;\npublic interface Repo {}\n",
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

  /** H74c: the UNANNOTATED branch must not infer selection from the
   *  number of PUBLIC overloads — with an unannotated private no-arg
   *  constructor and an unannotated public Service(Repo), Spring 5.3.31
   *  runs the no-arg constructor for ordinary component registration.
   *  Abstain unless the public constructor is the class's ONLY declared
   *  constructor. (This IS the bot's cited
   *  AutowiredAnnotationBeanPostProcessor scenario — rebuilt from the
   *  citation, not assumed.) */
  @Test
  void h74cUnannotatedMixedVisibilityAbstains() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("service", "demo.Service", new String[] {"repo"})
        .bean("repo", "demo.Repo", new String[0])
        .sources(
            "package demo;\npublic interface Repo {}\n",
            "package demo;\npublic class Service {\n"
                + "  private Service() {}\n"
                + "  public Service(Repo repo) {}\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "Spring ran the no-arg constructor — the sole public overload must"
            + " not be selected");
  }

  /** H81 (Rule A): a supplier-created bean's constructor was invoked by
   *  the SUPPLIER — its arguments are not Spring's; fields and methods
   *  keep scanning. */
  @Test
  void h81SupplierCreatedConstructorAbstains() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .supplierBean("service", "demo.SuppliedService",
            new String[] {"repo", "other"})
        .bean("repo", "demo.Repo", new String[0])
        .bean("other", "demo.Other", new String[0])
        .sources(
            "package demo;\npublic interface Repo {}\n",
            "package demo;\npublic class Other {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class SuppliedService {\n"
                + "  public SuppliedService(Repo repo) {}\n"
                + "  @Autowired Other other;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(1, envelope.path("resolvedBindings").size(),
        "the constructor point abstains (the supplier chose its arguments)");
    assertEquals("other", onlyBinding(envelope).path("injectionMember").asText());
  }

  // ---------------------------------------------------------------------
  // Configured values (merged-definition reads).
  // ---------------------------------------------------------------------

  /** H84: explicitly CONFIGURED constructor argument values are used by
   *  Spring BEFORE autowiring — the whole constructor abstains; the
   *  field keeps scanning. */
  @Test
  void h84ConfiguredConstructorArgumentsAbstain() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .configuredCtorArgBean("service", "demo.ConfiguredCtorService",
            new String[] {"repo", "other"})
        .bean("repo", "demo.Repo", new String[0])
        .bean("other", "demo.Other", new String[0])
        .sources(
            "package demo;\npublic interface Repo {}\n",
            "package demo;\npublic class Other {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class ConfiguredCtorService {\n"
                + "  public ConfiguredCtorService(Repo repo) {}\n"
                + "  @Autowired Other other;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(1, envelope.path("resolvedBindings").size());
    assertEquals("other", onlyBinding(envelope).path("injectionMember").asText());
  }

  /** H85: an EXPLICIT property value overrides annotation-driven setter
   *  injection — the setter point abstains; the unqualified field keeps
   *  scanning. */
  @Test
  void h85ExplicitPropertyValueOverridesSetter() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .explicitPropertyBean("service", "demo.PropertyOverrideService",
            new String[] {"repo", "other"}, "repository")
        .bean("repo", "demo.Repo", new String[0])
        .bean("other", "demo.Other", new String[0])
        .sources(
            "package demo;\npublic interface Repo {}\n",
            "package demo;\npublic class Other {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class PropertyOverrideService {\n"
                + "  @Autowired void setRepository(Repo repository) {}\n"
                + "  @Autowired Other other;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(1, envelope.path("resolvedBindings").size());
    assertEquals("other", onlyBinding(envelope).path("injectionMember").asText());
  }

  /** H86: a COMPOSED @Value — a runtime-retained @NullRepo
   *  meta-annotated with @Value — abstains like a direct @Value. */
  @Test
  void h86ComposedValueAnnotationAbstains() throws Exception {
    JsonNode envelope = capture(harnessFixture()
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
            "package demo;\npublic interface Repo {}\n",
            "package demo;\npublic class Other {}\n",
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

  /** H87: a PARENT definition's explicit property value survives the
   *  merge into the effective definition Spring uses — the overridden
   *  setter abstains even though the CHILD definition carries no value. */
  @Test
  void h87ParentPropertyValueSurvivesMerge() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .parentPropertyBean("service", "demo.PropertyOverrideService",
            new String[] {"repo", "other"}, "parentDef", "repository")
        .bean("repo", "demo.Repo", new String[0])
        .bean("other", "demo.Other", new String[0])
        .sources(
            "package demo;\npublic interface Repo {}\n",
            "package demo;\npublic class Other {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class PropertyOverrideService {\n"
                + "  @Autowired void setRepository(Repo repository) {}\n"
                + "  @Autowired Other other;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(1, envelope.path("resolvedBindings").size());
    assertEquals("other", onlyBinding(envelope).path("injectionMember").asText(),
        "the parent's explicit property value survives the merge");
  }

  /** H88: JavaBeans decapitalization — setURL maps to the property URL
   *  (two leading capitals stay); setRepo maps to repo (one capital
   *  lowercases). Probed, not assumed. */
  @Test
  void h88JavaBeansDecapitalizationForExplicitProperty() throws Exception {
    JsonNode urlCase = capture(harnessFixture()
        .explicitPropertyBean("service", "demo.UrlService",
            new String[] {"repo", "other"}, "URL")
        .bean("repo", "demo.Repo", new String[0])
        .bean("other", "demo.Other", new String[0])
        .sources(
            "package demo;\npublic interface Repo {}\n",
            "package demo;\npublic class Other {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class UrlService {\n"
                + "  @Autowired public void setURL(Repo repo) {}\n"
                + "  @Autowired Other other;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(1, urlCase.path("resolvedBindings").size(),
        "the URL property value overrides setURL — only the field binds");

    JsonNode repoCase = capture(harnessFixture()
        .explicitPropertyBean("service", "demo.RepoService",
            new String[] {"repo", "other"}, "repo")
        .bean("repo", "demo.Repo", new String[0])
        .bean("other", "demo.Other", new String[0])
        .sources(
            "package demo;\npublic interface Repo {}\n",
            "package demo;\npublic class Other {}\n",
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

  /** H91: Spring 5.3.31 treats a LOWERCASE setter name (`setrepo`) as the
   *  setter for `repo` — an explicit `repo` property value overrides it. */
  @Test
  void h91LowercaseSetterNameExplicitProperty() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .explicitPropertyBean("service", "demo.LowerSetterService",
            new String[] {"repo", "other"}, "repo")
        .bean("repo", "demo.Repo", new String[0])
        .bean("other", "demo.Other", new String[0])
        .sources(
            "package demo;\npublic interface Repo {}\n",
            "package demo;\npublic class Other {}\n",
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

  // ---------------------------------------------------------------------
  // Binding legs of S2-owned cells (named legs; the candidates legs live
  // in BootAndCandidateLaneTest).
  // ---------------------------------------------------------------------

  /** H17 binding leg: a defined-but-uninstantiated @Lazy target emits an
   *  inactive candidates row (S2's leg) and NO binding — no fabricated
   *  active row, no fabricated selection. */
  @Test
  void h17bLazyTargetBindingAbstains() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("accountService", "demo.AccountService",
            new String[] {"lazyRepository"})
        .notInstantiated("lazyRepository", "demo.AccountRepository")
        .sources(
            "package demo;\npublic interface AccountRepository {}\n",
            "package demo;\npublic class AccountService {\n"
                + "  public AccountService(AccountRepository repository) {}\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "a lazy uninstantiated target receives no binding");
  }

  /** H20 binding leg: a prototype-scoped target emits no candidates row
   *  (S2's leg) and no binding rows referencing it (declared
   *  abstention — the instantiation probes are singleton-only). */
  @Test
  void h20bPrototypeTargetBindingAbstains() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("accountService", "demo.AccountService",
            new String[] {"prototypeRepository"})
        .prototype("prototypeRepository", "demo.AccountRepository")
        .sources(
            "package demo;\npublic interface AccountRepository {}\n",
            "package demo;\npublic class AccountService {\n"
                + "  public AccountService(AccountRepository repository) {}\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "a non-singleton-scoped target receives no binding");
  }

  /** H22 binding leg: a binding to a framework bean OUTSIDE the app
   *  packages is emitted and inert by construction — no candidates row
   *  joins its identity, so the injection point keeps its source-only
   *  grade. */
  @Test
  void h22bFrameworkBeanBindingIsEmittedInert() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("consumer", "demo.FrameworkConsumer", new String[] {"widget"})
        .bean("widget", "org.other.Widget", new String[0])
        .sources(
            "package org.other;\npublic class Widget {}\n",
            "package demo;\npublic class FrameworkConsumer {\n"
                + "  public FrameworkConsumer(org.other.Widget widget) {}\n"
                + "}\n")
        .appPackages("demo"));
    JsonNode binding = onlyBinding(envelope);
    assertEquals("widget", binding.path("candidateId").asText());
    List<JsonNode> widgetRows = new ArrayList<>();
    for (JsonNode row : envelope.path("candidates")) {
      if ("widget".equals(row.path("id").asText())) {
        widgetRows.add(row);
      }
    }
    assertTrue(widgetRows.isEmpty(),
        "an out-of-app-package bean has no candidates row — the binding is"
            + " inert by construction");
  }

  /** H52 binding leg: a producer bean's binding is resolved against the
   *  DECLARED type — the erased lookup of the runtime class admits the
   *  bean through the interface. */
  @Test
  void h52bProducerIdentityBindingEmits() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("config", "demo.Config", new String[0])
        .producer("gateway", "demo.StripeGateway", "config", "gateway",
            new String[0])
        .bean("service", "demo.GatewayService", new String[] {"gateway"})
        .sources(
            "package demo;\npublic interface Gateway {}\n",
            "package demo;\npublic class StripeGateway implements Gateway {}\n",
            "package demo;\npublic class Config {\n"
                + "  public static Gateway gateway() { return new StripeGateway(); }\n"
                + "}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class GatewayService {\n"
                + "  @Autowired(required = false) Gateway gateway;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("gateway",
        onlyBinding(envelope).path("candidateId").asText());
  }

  /** H53 binding leg: an enhanced @Configuration bean (definition class
   *  replaced by the CGLIB subclass) recovers its SOURCE ancestor — the
   *  bindings owned by the configuration bean survive, alongside the
   *  product's. */
  @Test
  void h53bEnhancedConfigBeanBindingsSurvive() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("config", "demo.Config$$EnhancerBySpringCGLIB$$abc",
            new String[] {"repoB"})
        .producer("widget", "demo.Widget", "config", "widget",
            new String[] {"repoA"})
        .bean("repoA", "demo.RepoA", new String[0])
        .bean("repoB", "demo.RepoB", new String[0])
        .sources(
            "package demo;\npublic interface RepoA {}\n",
            "package demo;\npublic interface RepoB {}\n",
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
    assertEquals(2, envelope.path("resolvedBindings").size(),
        "the config bean's own binding and the product's both emit");
  }

  /** H56b binding leg: a producer declared as demo.Gateway returning a
   *  vendor runtime class stays INSIDE the gate — the binding emits with
   *  member discovery on the RUNTIME product class (the corpus h56b
   *  comment: member discovery stays on the runtime class path). */
  @Test
  void h56bRuntimeOutsideBindingEmits() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("config", "demo.Config", new String[0])
        .staticProducer("gateway", "vendor.StripeGateway", "gateway",
            "demo.Config", new String[0])
        .bean("service", "demo.GatewayService", new String[] {"gateway"})
        .sources(
            "package demo;\npublic interface Gateway {}\n",
            "package vendor;\n"
                + "public class StripeGateway implements demo.Gateway {}\n",
            "package demo;\npublic class Config {\n"
                + "  public static Gateway gateway() { return new vendor.StripeGateway(); }\n"
                + "}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class GatewayService {\n"
                + "  @Autowired(required = false) Gateway gateway;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("gateway",
        onlyBinding(envelope).path("candidateId").asText(),
        "the erased lookup of the declared interface admits the binding");
  }
}
