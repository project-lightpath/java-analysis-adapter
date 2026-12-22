package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The S4 capture-harness lane (issue #374, under #308): pins the Rule E
 * generic-qualifier matcher behind the S3 seam
 * {@code GenericQualifierMatcher.compatible(...)} — Spring 5.3 resolves
 * injection points against the FULL parameterized type, so generic
 * arguments act as autowiring qualifiers and compatibility must be
 * ESTABLISHED before a binding row is attributed; any shape whose
 * compatibility cannot be established (raw instantiations, unresolved
 * type variables, mixed forms) abstains — the F3 restriction's
 * conservative rule.
 *
 * <p>PR1 (this lane's 38 cells: the issue's 34 plus the derived h9b,
 * h62e, h64k, h64l — review-closed cells, receipted in PLAN-374) pins
 * the matcher CORE: invariant concrete arguments, wildcard bounds on
 * the injection point in both directions (the candidate-side wildcard
 * never proves a binding), substitution through nested arguments
 * (path-tracked cycles, chained replacements, parameterized OWNER
 * types, Class-array component rebuilds), and the array component
 * rules. PR2 adds the producer generic-identity cells (declared-return
 * resolution, overloads, arrays) on top.
 *
 * <p>Each cell carries its corpus receipt (PR #315's lane): the fixture
 * shapes are the probed Spring 5.3.31 behaviors — every mismatch leg
 * is the inversion of one guarded comparison in the matcher, and the
 * positive legs are the same fixtures with the matching argument.
 * The harness sources are read from the SOURCE tree (AGENTS #231
 * stale-fixture lesson).
 */
class GenericMatcherLaneTest {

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
   *  fails without it. Behavior-neutral for this lane's fixtures (no S4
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
  // Qualifier semantics.
  // ---------------------------------------------------------------------

  /** H36: Spring 5.3 uses generic type arguments as autowiring qualifiers —
   *  a `Repo<User>` member does NOT match a bean implementing
   *  `Repo<Order>`, even when the erased raw types match and a
   *  (here @DependsOn-provided) edge exists. The harness must abstain
   *  rather than emit a selected binding Spring never made. */
  @Test
  void h36GenericArgumentsAreQualifiersMismatchAbstains() throws Exception {
    JsonNode envelope = capture(harnessFixture()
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
    JsonNode envelope = capture(harnessFixture()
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

  /** H90: a BARE type-variable member (T repo on Service<T extends Repo>)
   *  resolves against the instance class in Spring — the erased lookup
   *  cannot see the binding, so the point abstains. The abstention is
   *  owned by the member-shape rule in BindingScanner.emitBinding (the
   *  seam passes bare type variables through, corpus gating): removing
   *  that rule emits the row and fails this cell (area-2 review finding
   *  1 probe). */
  @Test
  void h90BareTypeVariableMemberAbstains() throws Exception {
    JsonNode envelope = capture(harnessFixture()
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
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "a bare type-variable member abstains — the erased lookup cannot"
            + " see the instance-class binding");
  }

  // ---------------------------------------------------------------------
  // Wildcard bounds.
  // ---------------------------------------------------------------------

  /** H37: bounded wildcard arguments are constraints, not holes — Spring
   *  checks `? extends User` bounds, so a `Repo<Order>` bean (Order
   *  unrelated to User) must not bind an optional `Repo<? extends User>`
   *  member even when an edge exists. */
  @Test
  void h37BoundedWildcardMismatchAbstains() throws Exception {
    JsonNode envelope = capture(harnessFixture()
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
    JsonNode envelope = capture(harnessFixture()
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

  /** H62a: a parameterized wildcard UPPER bound accepts a compatible
   *  subtype instantiation (CodeRabbit round-10: ArrayList<User> under
   *  ? extends List<User>). */
  @Test
  void h62aParameterizedWildcardUpperBoundMatches() throws Exception {
    JsonNode envelope = capture(harnessFixture()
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
    JsonNode envelope = capture(harnessFixture()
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
    JsonNode envelope = capture(harnessFixture()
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
    JsonNode envelope = capture(harnessFixture()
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

  /** H64a: a parameterized wildcard LOWER bound resolves through the
   *  candidate's supertype closure — a Repo<Collection<User>> bean
   *  satisfies Repo<? super List<User>> (CodeRabbit round-11: the original
   *  Spring probe reported this binding valid). */
  @Test
  void h64aParameterizedWildcardLowerBoundSupertypeMatches() throws Exception {
    JsonNode envelope = capture(harnessFixture()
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
    JsonNode envelope = capture(harnessFixture()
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
    JsonNode envelope = capture(harnessFixture()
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
   *  (probed: Spring rejects). Area-2 review re-receipt: this cell pins
   *  the null-resolution reject (redundantly with h64c) — the
   *  isAssignableFrom DIRECTION guard is masked here (the flipped
   *  direction also rejects through the unreachable reverse walk) and is
   *  pinned by the positive h64a instead. */
  @Test
  void h64dLowerBoundSubtypeDirectionRejects() throws Exception {
    JsonNode envelope = capture(harnessFixture()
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
    JsonNode envelope = capture(harnessFixture()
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
    JsonNode envelope = capture(harnessFixture()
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
    JsonNode envelope = capture(harnessFixture()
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
    JsonNode envelope = capture(harnessFixture()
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
    JsonNode envelope = capture(harnessFixture()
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
    JsonNode envelope = capture(harnessFixture()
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

  // ---------------------------------------------------------------------
  // Nested substitution.
  // ---------------------------------------------------------------------

  /** H39: type variables are substituted through NESTED generic arguments —
   *  `OrderRepo extends Base<Order>` with `Base<T> implements Repo<List<T>>`
   *  resolves to `Repo<List<Order>>`, not an unresolved `T`. */
  @Test
  void h39NestedTypeVariablesAreSubstituted() throws Exception {
    JsonNode envelope = capture(harnessFixture()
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

  /** H64f: retained type substitutions apply INSIDE concrete lower-bound
   *  arguments (PR-315 review). {@code Base<T> implements
   *  Repo<List<List<T>>>} with {@code StringRepo extends Base<String>}
   *  leaves the candidate argument as the unresolved reflection type
   *  {@code List<List<T>>}; the retained {@code T -> String} must be
   *  applied recursively before the invariant comparison, or a valid
   *  {@code Repo<? super List<List<String>>>} binding is rejected. */
  @Test
  void h64fNestedLowerBoundSubstitutionMatches() throws Exception {
    JsonNode envelope = capture(harnessFixture()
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
    assertEquals("repoBean",
        onlyBinding(envelope).path("candidateId").asText(),
        "the retained T -> String substitution makes the nested concrete"
            + " lower-bound arguments structurally equal");
  }

  /** H64g: the control — concrete lower-bound arguments stay INVARIANT
   *  under substitution (PR-315 review): {@code Base<Integer>}'s
   *  {@code List<List<Integer>>} does not satisfy
   *  {@code Repo<? super List<List<String>>>}. */
  @Test
  void h64gNestedLowerBoundConcreteMismatchRejects() throws Exception {
    JsonNode envelope = capture(harnessFixture()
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

  /** H64h: substitution CONTINUES inside a resolved variable's
   *  replacement (PR-315 round-2 review). {@code Mid<U> extends
   *  Base<List<U>>} with {@code StringRepo extends Mid<String>} records
   *  {@code T -> List<U>} and {@code U -> String}; stopping at the
   *  replacement leaves {@code List<U>} unsubstituted and rejects a bean
   *  that realizes the bound exactly. A cyclic replacement stops on the
   *  traversal path and rejects (the safe direction). */
  @Test
  void h64hChainedLowerBoundSubstitutionMatches() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("repoBean", "demo.StringRepo", new String[0])
        .bean("consumer", "demo.ChainedService", new String[] {"repoBean"})
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class Base<T> implements Repo<List<List<T>>> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class Mid<U> extends Base<List<U>> {}\n",
            "package demo;\n"
                + "public class StringRepo extends Mid<String> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class ChainedService {\n"
                + "  @Autowired(required = false)\n"
                + "  Repo<? super List<List<List<String>>>> chained;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("repoBean",
        onlyBinding(envelope).path("candidateId").asText(),
        "the chained T -> List<U>, U -> String substitution resolves the"
            + " nested argument exactly");
  }

  /** H64i: parameterized OWNER types substitute too (PR-315 round-2
   *  review; a green CONTROL — the old tree resolved the owner upstream,
   *  the rebuild keeps the owner substitution correct). {@code
   *  Outer<T>.Inner} carries the variable in the owner; rebuilding only
   *  the arguments leaves {@code Outer<T>.Inner} with the unsubstituted
   *  owner, and reflection equality compares owners — so
   *  {@code Outer<String>.Inner} rejected. Different resolved owners stay
   *  unequal. */
  @Test
  void h64iOwnerTypeSubstitutes() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("repoBean", "demo.StringRepo", new String[0])
        .bean("consumer", "demo.OwnerService", new String[] {"repoBean"})
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public class Outer<T> {\n"
                + "  public class Inner {}\n"
                + "}\n",
            "package demo;\n"
                + "public class Base<T> implements Repo<Outer<T>.Inner> {}\n",
            "package demo;\n"
                + "public class StringRepo extends Base<String> {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class OwnerService {\n"
                + "  @Autowired(required = false)\n"
                + "  Repo<? super Outer<String>.Inner> owned;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("repoBean",
        onlyBinding(envelope).path("candidateId").asText(),
        "the owner's type variable substitutes: Outer<String>.Inner"
            + " satisfies the lower bound");
  }

  /** H64j: a generic array whose component resolves to a Class rebuilds
   *  as the runtime array CLASS (PR-315 round-2 review). {@code T[]}
   *  with {@code T -> String} must become {@code String[].class} — the
   *  bound side carries exactly that — not a GenericArrayType wrapper
   *  the exact comparison can never equal. (The parameterized-component
   *  half of the corpus claim — List&lt;String&gt;[] components keep the
   *  GenericArrayType representation — is corpus behavior left
   *  unpinned here; only the Class-rebuild half is discriminated.) */
  @Test
  void h64jArrayComponentResolvesToClass() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("repoBean", "demo.StringRepo", new String[0])
        .bean("consumer", "demo.ArrayService", new String[] {"repoBean"})
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class Base<T> implements Repo<List<List<T[]>>> {}\n",
            "package demo;\n"
                + "public class StringRepo extends Base<String> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class ArrayService {\n"
                + "  @Autowired(required = false)\n"
                + "  Repo<? super List<List<String[]>>> arrayed;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("repoBean",
        onlyBinding(envelope).path("candidateId").asText(),
        "the resolved String component rebuilds T[] as String[].class —"
            + " exactly what the bound side carries");
  }

  /** H78: the upper-bound check seeds the INCOMING substitution —
   *  UserRepo extends Base<User> with Base<T> implements Repo<ArrayList<T>>
   *  satisfies Repo<? extends List<User>> (CodeRabbit round-16). */
  @Test
  void h78OuterSubstitutionSeedsUpperBound() throws Exception {
    JsonNode envelope = capture(harnessFixture()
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
    JsonNode envelope = capture(harnessFixture()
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

  // ---------------------------------------------------------------------
  // Concrete invariance.
  // ---------------------------------------------------------------------

  /** H38: Spring matches concrete generic arguments INVARIANTLY — a
   *  `Repo<Child>` bean does not satisfy a `Repo<Parent>` member even
   *  though Child extends Parent. */
  @Test
  void h38ConcreteArgumentsMatchInvariantly() throws Exception {
    JsonNode envelope = capture(harnessFixture()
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

  /** H44: nested generic raws match EXACTLY (probed against Spring
   *  5.3.31's ResolvableType: Repo<List<User>> does not accept
   *  Repo<ArrayList<User>>) — an assignable-but-unequal nested raw is a
   *  mismatch. */
  @Test
  void h44NestedRawTypesMatchExactly() throws Exception {
    JsonNode envelope = capture(harnessFixture()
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
    JsonNode envelope = capture(harnessFixture()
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

  /** H50: resolved-but-different argument FORMS are a mismatch (probed:
   *  Spring rejects a Repo<String> bean for a Repo<List<User>> member). */
  @Test
  void h50DifferentArgumentFormsMismatch() throws Exception {
    JsonNode envelope = capture(harnessFixture()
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
   *  (H37/H37b). PIN-NOTHING-AT-PR1 receipt (the S3 h97 precedent): a
   *  candidate wildcard can ONLY arise from a producer's declared return
   *  type — a component bean cannot implement a wildcard instantiation
   *  (javac rejects `implements Repo<? extends User>`) — so at PR1 the
   *  member abstained through the producer guard before the
   *  candidate-wildcard branch was reachable. PR2's declared-return
   *  branch IS this cell's discriminating environment: the probe that
   *  makes the `resolvedBean instanceof WildcardType` branch accept
   *  fails this cell and h51b (verified on the PR2 head). */
  @Test
  void h51CandidateWildcardDoesNotProveConcreteBinding() throws Exception {
    JsonNode envelope = capture(harnessFixture()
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

  /** H9b (derived, PLAN-374): the raw-REALIZATION reject — a bean whose
   *  class implements the declared raw type RAW (`class RawRepo
   *  implements Repo`) cannot be ESTABLISHED as a compatible
   *  instantiation of a parameterized member `Repo<User>`; capture
   *  abstains (probed against Spring 5.3.31's isTypeMatch: the
   *  autowiring path may still inject it — the two disagree). Derived
   *  because S3's h9 abstains at the not-found path (its bean class IS
   *  the declared raw type, no closure to walk), so the corpus's
   *  raw-instantiation rule needed its own cell; h67a/h67b pin the
   *  DIFFERENT raw-equal rule (a raw argument UNDER a parameterized
   *  instantiation). */
  @Test
  void h9bRawInstantiationRejectsParameterizedMember() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("service", "demo.RawInstantiationService",
            new String[] {"rawRepo"})
        .bean("rawRepo", "demo.RawRepo", new String[0])
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "@SuppressWarnings(\"rawtypes\")\n"
                + "public class RawRepo implements Repo {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class RawInstantiationService {\n"
                + "  @Autowired(required = false) Repo<User> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "a raw realization of the declared raw type cannot be"
            + " established as a compatible instantiation — abstain");
  }

  /** H64k (derived, area-2 review finding 2): the PLAIN
   *  parameterized-vs-parameterized path compares OWNER types — a bean
   *  realizing {@code Repo<Outer<Order>.Inner>} must NOT satisfy a
   *  declared {@code Repo<Outer<String>.Inner>} member. Reflection's
   *  {@code ParameterizedType} carries an EMPTY argument array for
   *  owner-qualified inner types (the variable sits in the owner), so an
   *  arguments-only comparison accepts any owner — the false-DEFINITE
   *  direction. The corpus pinned owners only on the wildcard
   *  lower-bound path (h64i); this cell closes the plain path. */
  @Test
  void h64kPlainPathOwnerMismatchRejects() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("repoBean", "demo.OrderRepo", new String[0])
        .bean("consumer", "demo.OwnerService", new String[] {"repoBean"})
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public class Outer<T> {\n"
                + "  public class Inner {}\n"
                + "}\n",
            "package demo;\n"
                + "public class Base<T> implements Repo<Outer<T>.Inner> {}\n",
            "package demo;\n"
                + "public class Order {}\n",
            "package demo;\n"
                + "public class OrderRepo extends Base<Order> {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class OwnerService {\n"
                + "  @Autowired(required = false)\n"
                + "  Repo<Outer<String>.Inner> owned;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "an owner mismatch on the plain parameterized path must not emit");
  }

  /** H64l (derived, area-2 review finding 2): the positive control —
   *  an exactly-matching owner (the bean's unresolved {@code Outer<T>}
   *  owner substituted to {@code Outer<String>}) still emits through
   *  the plain path. */
  @Test
  void h64lPlainPathOwnerMatchEmits() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("repoBean", "demo.StringRepo", new String[0])
        .bean("consumer", "demo.OwnerService", new String[] {"repoBean"})
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public class Outer<T> {\n"
                + "  public class Inner {}\n"
                + "}\n",
            "package demo;\n"
                + "public class Base<T> implements Repo<Outer<T>.Inner> {}\n",
            "package demo;\n"
                + "public class StringRepo extends Base<String> {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class OwnerService {\n"
                + "  @Autowired(required = false)\n"
                + "  Repo<Outer<String>.Inner> owned;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("repoBean", onlyBinding(envelope).path("candidateId").asText(),
        "an exactly-matching substituted owner emits");
  }

  /** H64m (derived, synthesis finding 2): the MIXED owner form — a
   *  declared owner-qualified argument {@code Repo<Outer<String>.Inner>}
   *  against a bean RAW inner-Class argument {@code Repo<Outer.Inner>}
   *  (legal Java) — cannot be ESTABLISHED as compatible: the raw class
   *  carries no owner, and the corpus's raw-equal accept (h67a) was
   *  probed for top-level raws, never for owner-qualified shapes. The
   *  safe direction is abstention (a real Spring probe is the residual;
   *  the reverse direction already rejects through the mixed-form
   *  rule). */
  @Test
  void h64mMixedOwnerFormAbstains() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("repoBean", "demo.RawOwnerRepo", new String[0])
        .bean("consumer", "demo.OwnerService", new String[] {"repoBean"})
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public class Outer<T> {\n"
                + "  public class Inner {}\n"
                + "}\n",
            "package demo;\n"
                + "@SuppressWarnings(\"rawtypes\")\n"
                + "public class RawOwnerRepo implements Repo<Outer.Inner> {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class OwnerService {\n"
                + "  @Autowired(required = false)\n"
                + "  Repo<Outer<String>.Inner> owned;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "the mixed owner-qualified/raw form cannot be established —"
            + " abstain");
  }

  /** H51b (derived, CodeRabbit thread 5011872505): a producer with a
   *  CONCRETE product and a wildcard declared return —
   *  {@code static Repo<? extends User> repoBean() { return new UserRepo(); }}
   *  with {@code UserRepo implements Repo<User>} — must NOT emit for a
   *  {@code Repo<User>} member: the PR1 runtime-class path resolves the
   *  product's instantiation and accepts, but Spring's candidate check
   *  uses the DECLARED return, whose candidate wildcard rejects the
   *  invariant User argument (and Spring's definition-level type-match
   *  cache ordering is unobservable). At PR2 the declared-return branch
   *  resolves the identity: the candidate wildcard REJECTS through the
   *  core branch — this cell and h51 now discriminate it (probe-verified
   *  on the PR2 head). */
  @Test
  void h51bProducerConcreteProductAbstains() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("config", "demo.Config", new String[0])
        .staticProducer("repoBean", "demo.UserRepo", "repoBean",
            "demo.Config", new String[0])
        .bean("service", "demo.CandidateWildcardService",
            new String[] {"repoBean"})
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "public class UserRepo implements Repo<User> {}\n",
            "package demo;\n"
                + "public class Config {\n"
                + "  public static Repo<? extends User> repoBean()\n"
                + "      { return new UserRepo(); }\n"
                + "}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class CandidateWildcardService {\n"
                + "  @Autowired(required = false) Repo<User> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "the declared-return branch resolves the producer identity —"
            + " the candidate wildcard rejects the concrete binding");
  }

  /** H62e (derived, area-3 review finding 2): the upper-bound RAW
   *  resolution carries NO constraint — a bean whose argument realizes
   *  the bound's raw type RAW ({@code G<T> implements List}, raw)
   *  still satisfies {@code Repo<? extends List<User>}. Probed corpus
   *  semantics (PR #215's parameterizedWithinBound null → true; the
   *  mirror on the LOWER bound rejects, h64c — the two sides differ
   *  because the probes differ). Pins the accept against a future
   *  symmetric edit. */
  @Test
  void h62eUpperBoundRawRealizationCarriesNoConstraint() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("service", "demo.WildcardBoundService",
            new String[] {"gRepo"})
        .bean("gRepo", "demo.GRepo", new String[0])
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
                + "public abstract class G<T> implements List {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class GRepo implements Repo<G<String>> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class WildcardBoundService {\n"
                + "  @Autowired(required = false)\n"
                + "  Repo<? extends List<User>> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("gRepo", onlyBinding(envelope).path("candidateId").asText(),
        "a raw realization of the upper bound's raw type carries no"
            + " constraint — the corpus-probed accept");
  }

  /** H61c (derived, CodeRabbit thread 5011972551): a generic-array
   *  candidate whose components the retained substitution resolves —
   *  {@code Base<T> implements Repo<T[]>} with
   *  {@code StringRepo extends Base<String>} realizes
   *  {@code Repo<String[]>} — satisfies a wildcard CLASS-array bound
   *  {@code Repo<? extends Object[]>}: the substituted candidate
   *  classifies as the covariant Class-array compare, not the
   *  unresolved reject. A component with no replacement still
   *  abstains. */
  @Test
  void h61cSubstitutedArrayUnderClassArrayBoundMatches() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("stringRepo", "demo.StringRepo", new String[0])
        .bean("service", "demo.ArrayService",
            new String[] {"stringRepo"})
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public class Base<T> implements Repo<T[]> {}\n",
            "package demo;\n"
                + "public class StringRepo extends Base<String> {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class ArrayService {\n"
                + "  @Autowired(required = false)\n"
                + "  Repo<? extends Object[]> arrayed;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("stringRepo",
        onlyBinding(envelope).path("candidateId").asText(),
        "the substituted String[] candidate satisfies the class-array"
            + " upper bound covariantly");
  }

  /** H64n (derived, CodeRabbit thread 5011972563): an OWNER-QUALIFIED
   *  wildcard bound against a raw inner-Class candidate —
   *  {@code Repo<? extends Outer<String>.Inner>} member vs a bean
   *  implementing raw {@code Repo<Outer.Inner>} — is the h64m mixed
   *  owner form through the upper-bound FALLBACK path and must
   *  abstain (the null hierarchy resolution must not read as
   *  no-constraint). */
  @Test
  void h64nUpperWildcardMixedOwnerAbstains() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("repoBean", "demo.RawOwnerRepo", new String[0])
        .bean("consumer", "demo.OwnerService", new String[] {"repoBean"})
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public class Outer<T> {\n"
                + "  public class Inner {}\n"
                + "}\n",
            "package demo;\n"
                + "@SuppressWarnings(\"rawtypes\")\n"
                + "public class RawOwnerRepo implements Repo<Outer.Inner> {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class OwnerService {\n"
                + "  @Autowired(required = false)\n"
                + "  Repo<? extends Outer<String>.Inner> owned;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "the mixed owner form abstains on the upper-bound fallback");
  }

  /** H64o (derived, CodeRabbit thread 5011972563): the LOWER-bound
   *  mirror of h64n — {@code Repo<? super Outer<String>.Inner>} vs a
   *  raw {@code Repo<Outer.Inner>} bean abstains (the raw-class
   *  assignability fallback must not bypass the owner check). */
  @Test
  void h64oLowerWildcardMixedOwnerAbstains() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("repoBean", "demo.RawOwnerRepo", new String[0])
        .bean("consumer", "demo.OwnerService", new String[] {"repoBean"})
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public class Outer<T> {\n"
                + "  public class Inner {}\n"
                + "}\n",
            "package demo;\n"
                + "@SuppressWarnings(\"rawtypes\")\n"
                + "public class RawOwnerRepo implements Repo<Outer.Inner> {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class OwnerService {\n"
                + "  @Autowired(required = false)\n"
                + "  Repo<? super Outer<String>.Inner> owned;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "the mixed owner form abstains on the lower-bound fallback");
  }

  /** H64p (derived, CodeRabbit thread 5011972568): the CANDIDATE in the
   *  reversed lower-bound comparison can carry unresolved variables the
   *  retained substitution establishes — {@code Base<T> implements
   *  Repo<Collection<T>>} with {@code StringRepo extends Base<String>}
   *  under a {@code Repo<? super List<String>>} member — substitute
   *  before comparing (the mirror of the same-raw path's h64f rule). */
  @Test
  void h64pSubstitutedCandidateUnderLowerBoundMatches() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("stringRepo", "demo.StringRepo", new String[0])
        .bean("service", "demo.WildcardLowerService",
            new String[] {"stringRepo"})
        .sources(
            "package demo;\n"
                + "import java.util.Collection;\n"
                + "import java.util.List;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "import java.util.Collection;\n"
                + "public class Base<T> implements Repo<Collection<T>> {}\n",
            "package demo;\n"
                + "public class StringRepo extends Base<String> {}\n",
            "package demo;\n"
                + "import java.util.Collection;\n"
                + "import java.util.List;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class WildcardLowerService {\n"
                + "  @Autowired(required = false)\n"
                + "  Repo<? super List<String>> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("stringRepo",
        onlyBinding(envelope).path("candidateId").asText(),
        "the substituted Collection<String> candidate satisfies the"
            + " lower bound");
  }

  /** H64q (derived, control for CodeRabbit thread 5011972568): a
   *  substituted candidate that still differs —
   *  {@code Base<Integer>}'s Collection&lt;Integer&gt; — keeps
   *  rejecting under {@code Repo<? super List<String>>}. */
  @Test
  void h64qSubstitutedCandidateLowerBoundMismatchRejects() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("integerRepo", "demo.IntegerRepo", new String[0])
        .bean("service", "demo.WildcardLowerService",
            new String[] {"integerRepo"})
        .sources(
            "package demo;\n"
                + "import java.util.Collection;\n"
                + "import java.util.List;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "import java.util.Collection;\n"
                + "public class Base<T> implements Repo<Collection<T>> {}\n",
            "package demo;\n"
                + "public class IntegerRepo extends Base<Integer> {}\n",
            "package demo;\n"
                + "import java.util.Collection;\n"
                + "import java.util.List;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class WildcardLowerService {\n"
                + "  @Autowired(required = false)\n"
                + "  Repo<? super List<String>> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "a substituted candidate that still differs rejects");
  }

  /** H64r (derived, CodeRabbit thread 5011972573): reseeding the
   *  candidate's own variable must not clobber an established
   *  substitution — {@code Base<T> implements Repo<Base<T>>, Tag<T>}
   *  with {@code StringRepo extends Base<String>} under a
   *  {@code Repo<? extends Tag<String>>} member: the outer traversal
   *  established {@code T -> String} and the reseed would replace it
   *  with the self-reference {@code T -> Base<T>} (rejecting a valid
   *  binding). */
  @Test
  void h64rReseededSelfReferenceResolves() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("stringRepo", "demo.StringRepo", new String[0])
        .bean("service", "demo.TagService",
            new String[] {"stringRepo"})
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public interface Tag<T> {}\n",
            "package demo;\n"
                + "public class Base<T> implements Repo<Base<T>>, Tag<T> {}\n",
            "package demo;\n"
                + "public class StringRepo extends Base<String> {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class TagService {\n"
                + "  @Autowired(required = false)\n"
                + "  Repo<? extends Tag<String>> tagged;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("stringRepo",
        onlyBinding(envelope).path("candidateId").asText(),
        "the established T -> String binding survives the reseed");
  }

  /** H64s (derived, control for CodeRabbit thread 5011972573):
   *  {@code Base<Integer>} stays incompatible with
   *  {@code Tag<String>} — retaining established bindings must not
   *  loosen the invariant comparison. */
  @Test
  void h64sReseededSelfReferenceMismatchRejects() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("integerRepo", "demo.IntegerRepo", new String[0])
        .bean("service", "demo.TagService",
            new String[] {"integerRepo"})
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public interface Tag<T> {}\n",
            "package demo;\n"
                + "public class Base<T> implements Repo<Base<T>>, Tag<T> {}\n",
            "package demo;\n"
                + "public class IntegerRepo extends Base<Integer> {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class TagService {\n"
                + "  @Autowired(required = false)\n"
                + "  Repo<? extends Tag<String>> tagged;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "a reseeded candidate with a differing established binding"
            + " still rejects");
  }

  /** H64t (derived, CodeRabbit thread 5012117207): an EXPLICIT
   *  candidate argument overrides the outer instantiation —
   *  {@code Base<T> implements Repo<Base<Integer>>, Tag<T>} with
   *  {@code StringRepo extends Base<String>} realizes
   *  {@code Repo<Base<Integer>>} (the candidate argument is the
   *  explicit {@code Base<Integer>}, whose Tag realization is
   *  {@code Tag<Integer>}) — so a {@code Repo<? extends Tag<String>}
   *  member must REJECT even though the outer traversal recorded
   *  {@code T -> String}. */
  @Test
  void h64tExplicitCandidateArgumentOverridesOuterBindingRejects() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("stringRepo", "demo.StringRepo", new String[0])
        .bean("service", "demo.TagService",
            new String[] {"stringRepo"})
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public interface Tag<T> {}\n",
            "package demo;\n"
                + "public class Base<T> implements Repo<Base<Integer>>, Tag<T> {}\n",
            "package demo;\n"
                + "public class StringRepo extends Base<String> {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class TagService {\n"
                + "  @Autowired(required = false)\n"
                + "  Repo<? extends Tag<String>> tagged;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "the explicit Base<Integer> candidate realizes Tag<Integer> —"
            + " a Tag<String> member rejects");
  }

  /** H64u (derived, control for CodeRabbit thread 5012117207): the
   *  complementary bound — a {@code Repo<? extends Tag<Integer>}
   *  member — ACCEPTS the explicit {@code Base<Integer>} candidate. */
  @Test
  void h64uExplicitCandidateArgumentComplementaryBoundMatches() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("stringRepo", "demo.StringRepo", new String[0])
        .bean("service", "demo.TagService",
            new String[] {"stringRepo"})
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public interface Tag<T> {}\n",
            "package demo;\n"
                + "public class Base<T> implements Repo<Base<Integer>>, Tag<T> {}\n",
            "package demo;\n"
                + "public class StringRepo extends Base<String> {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class TagService {\n"
                + "  @Autowired(required = false)\n"
                + "  Repo<? extends Tag<Integer>> tagged;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("stringRepo",
        onlyBinding(envelope).path("candidateId").asText(),
        "the explicit Base<Integer> candidate realizes Tag<Integer>");
  }

  /** H64v (derived, CodeRabbit thread 5012415207): a NESTED
   *  self-reference resolves before the install guard —
   *  {@code Base<T> implements Repo<Base<List<T>>>, Tag<T>} with
   *  {@code StringRepo extends Base<String>} realizes
   *  {@code Tag<List<String>>}, so a {@code Repo<? extends Tag<String>}
   *  member must REJECT (the substituted candidate argument
   *  {@code List<String>} is installed, overriding the outer
   *  {@code T -> String}). */
  @Test
  void h64vNestedSelfReferenceSubstitutesBeforeGuardRejects() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("stringRepo", "demo.StringRepo", new String[0])
        .bean("service", "demo.TagService",
            new String[] {"stringRepo"})
        .sources(
            "package demo;\n"
                + "import java.util.List;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public interface Tag<T> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class Base<T> implements Repo<Base<List<T>>>, Tag<T> {}\n",
            "package demo;\n"
                + "public class StringRepo extends Base<String> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class TagService {\n"
                + "  @Autowired(required = false)\n"
                + "  Repo<? extends Tag<String>> tagged;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "the substituted List<String> candidate realizes"
            + " Tag<List<String>> — a Tag<String> member rejects");
  }

  /** H64w (derived, control for CodeRabbit thread 5012415207): the
   *  complementary bound — a {@code Repo<? extends Tag<List<String>>}
   *  member — ACCEPTS the substituted {@code List<String>} candidate. */
  @Test
  void h64wNestedSelfReferenceComplementaryBoundMatches() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("stringRepo", "demo.StringRepo", new String[0])
        .bean("service", "demo.TagService",
            new String[] {"stringRepo"})
        .sources(
            "package demo;\n"
                + "import java.util.List;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public interface Tag<T> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class Base<T> implements Repo<Base<List<T>>>, Tag<T> {}\n",
            "package demo;\n"
                + "public class StringRepo extends Base<String> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class TagService {\n"
                + "  @Autowired(required = false)\n"
                + "  Repo<? extends Tag<List<String>>> tagged;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("stringRepo",
        onlyBinding(envelope).path("candidateId").asText(),
        "the substituted List<String> candidate satisfies"
            + " Tag<List<String>>");
  }

  /** H64x (derived, CodeRabbit thread 5012540575): a lower-bound
   *  GENERIC-ARRAY candidate argument substitutes before the
   *  unresolved gate — {@code Base<T> implements Repo<List<T[]>>} with
   *  {@code StringRepo extends Base<String>} realizes
   *  {@code List<String[]>}, satisfying {@code Repo<? super
   *  List<String[]>>}; the arg-level pairwise comparison previously
   *  rejected the unresolved {@code T[]} before applying
   *  {@code T -> String} (h64j's deeper wrapping did not exercise this
   *  gate). */
  @Test
  void h64xLowerBoundArraySubstitutionMatches() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("stringRepo", "demo.StringRepo", new String[0])
        .bean("service", "demo.ArrayService",
            new String[] {"stringRepo"})
        .sources(
            "package demo;\n"
                + "import java.util.List;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class Base<T> implements Repo<List<T[]>> {}\n",
            "package demo;\n"
                + "public class StringRepo extends Base<String> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class ArrayService {\n"
                + "  @Autowired(required = false)\n"
                + "  Repo<? super List<String[]>> arrayed;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("stringRepo",
        onlyBinding(envelope).path("candidateId").asText(),
        "the substituted String[] candidate satisfies the lower bound");
  }

  /** H64y (derived, control for CodeRabbit thread 5012540575): a
   *  substituted array candidate that still differs —
   *  {@code Base<Integer>}'s {@code List<Integer[]>} — keeps rejecting
   *  under {@code Repo<? super List<String[]>>}. */
  @Test
  void h64yLowerBoundArraySubstitutionMismatchRejects() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("integerRepo", "demo.IntegerRepo", new String[0])
        .bean("service", "demo.ArrayService",
            new String[] {"integerRepo"})
        .sources(
            "package demo;\n"
                + "import java.util.List;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class Base<T> implements Repo<List<T[]>> {}\n",
            "package demo;\n"
                + "public class IntegerRepo extends Base<Integer> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class ArrayService {\n"
                + "  @Autowired(required = false)\n"
                + "  Repo<? super List<String[]>> arrayed;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "a substituted array candidate that still differs rejects");
  }

  /** H64z (derived, CodeRabbit thread 5012540584): the UPPER same-raw
   *  wildcard branch compares OWNER types — a bean realizing
   *  {@code Repo<Outer<Integer>.Inner>} must NOT satisfy a declared
   *  {@code Repo<? extends Outer<String>.Inner>} (the empty argument
   *  arrays made the branch owner-blind; the plain path already
   *  rejects through ownerCompatible, h64k). */
  @Test
  void h64zUpperWildcardOwnerMismatchRejects() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("repoBean", "demo.IntegerOwnerRepo", new String[0])
        .bean("consumer", "demo.OwnerService", new String[] {"repoBean"})
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public class Outer<T> {\n"
                + "  public class Inner {}\n"
                + "}\n",
            "package demo;\n"
                + "public class Base<T> implements Repo<Outer<T>.Inner> {}\n",
            "package demo;\n"
                + "public class IntegerOwnerRepo extends Base<Integer> {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class OwnerService {\n"
                + "  @Autowired(required = false)\n"
                + "  Repo<? extends Outer<String>.Inner> owned;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "an owner mismatch under an upper wildcard bound rejects");
  }

  /** H65a (derived, CodeRabbit thread 5012540584): the LOWER same-raw
   *  wildcard mirror of h64z — {@code Repo<? super Outer<String>.Inner>}
   *  vs the {@code Outer<Integer>.Inner} bean rejects. */
  @Test
  void h65aLowerWildcardOwnerMismatchRejects() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("repoBean", "demo.IntegerOwnerRepo", new String[0])
        .bean("consumer", "demo.OwnerService", new String[] {"repoBean"})
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public class Outer<T> {\n"
                + "  public class Inner {}\n"
                + "}\n",
            "package demo;\n"
                + "public class Base<T> implements Repo<Outer<T>.Inner> {}\n",
            "package demo;\n"
                + "public class IntegerOwnerRepo extends Base<Integer> {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class OwnerService {\n"
                + "  @Autowired(required = false)\n"
                + "  Repo<? super Outer<String>.Inner> owned;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "an owner mismatch under a lower wildcard bound rejects");
  }

  /** H65b (derived, control for CodeRabbit thread 5012540584): the
   *  matching OWNER still satisfies an upper wildcard bound — the
   *  owner check must not over-reject. */
  @Test
  void h65bUpperWildcardOwnerMatchEmits() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("repoBean", "demo.StringRepo", new String[0])
        .bean("consumer", "demo.OwnerService", new String[] {"repoBean"})
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public class Outer<T> {\n"
                + "  public class Inner {}\n"
                + "}\n",
            "package demo;\n"
                + "public class Base<T> implements Repo<Outer<T>.Inner> {}\n",
            "package demo;\n"
                + "public class StringRepo extends Base<String> {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class OwnerService {\n"
                + "  @Autowired(required = false)\n"
                + "  Repo<? extends Outer<String>.Inner> owned;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("repoBean",
        onlyBinding(envelope).path("candidateId").asText(),
        "an exactly-matching substituted owner satisfies the upper"
            + " wildcard bound");
  }

  /** H65c (derived, CodeRabbit thread 5012540596): UNRESOLVED
   *  candidate variables must not create cross-variable mappings —
   *  a raw bean of {@code Base<A,B> implements Repo<Base<B,String>>,
   *  Tag<A>} leaves both variables open, so a
   *  {@code Repo<? extends Tag<String>>} member cannot be
   *  established: the seed previously installed {@code A -> B} and
   *  {@code B -> String} from the candidate's own declaration and
   *  matched through the chain. */
  @Test
  void h65cUnresolvedCandidateVariablesAbstain() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("baseBean", "demo.Base", new String[0])
        .bean("service", "demo.TagService",
            new String[] {"baseBean"})
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public interface Tag<T> {}\n",
            "package demo;\n"
                + "public class Base<A, B> implements Repo<Base<B, String>>, Tag<A> {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class TagService {\n"
                + "  @Autowired(required = false)\n"
                + "  Repo<? extends Tag<String>> tagged;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "an unresolved candidate variable cannot establish a chain —"
            + " abstain");
  }

  /** H65d (derived, CodeRabbit thread 5012686327): the candidate's
   *  OWNER instantiation governs an inner type's supertypes —
   *  {@code Outer<O> implements Repo<Outer<Integer>.Inner>} with
   *  {@code Inner implements Tag<O>}: a candidate
   *  {@code Outer<Integer>.Inner} realizes {@code Tag<Integer>}, NOT
   *  the outer traversal's {@code Tag<String>} (from
   *  {@code Bean extends Outer<String>}). A
   *  {@code Repo<? extends Tag<String>} member must REJECT. */
  @Test
  void h65dOwnerInstantiationGovernsInnerSupertypesRejects() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("bean", "demo.Bean", new String[0])
        .bean("service", "demo.TagService", new String[] {"bean"})
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public interface Tag<T> {}\n",
            "package demo;\n"
                + "public class Outer<O> implements Repo<Outer<Integer>.Inner> {\n"
                + "  public class Inner implements Tag<O> {}\n"
                + "}\n",
            "package demo;\n"
                + "public class Bean extends Outer<String> {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class TagService {\n"
                + "  @Autowired(required = false)\n"
                + "  Repo<? extends Tag<String>> tagged;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "the candidate Outer<Integer>.Inner realizes Tag<Integer> —"
            + " a Tag<String> member rejects");
  }

  /** H65e (derived, control for CodeRabbit thread 5012686327): the
   *  complementary bound — a {@code Repo<? extends Tag<Integer>}
   *  member — ACCEPTS the {@code Outer<Integer>.Inner} candidate
   *  (Java member substitution through the owner). */
  @Test
  void h65eOwnerInstantiationComplementaryBoundMatches() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("bean", "demo.Bean", new String[0])
        .bean("service", "demo.TagService", new String[] {"bean"})
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public interface Tag<T> {}\n",
            "package demo;\n"
                + "public class Outer<O> implements Repo<Outer<Integer>.Inner> {\n"
                + "  public class Inner implements Tag<O> {}\n"
                + "}\n",
            "package demo;\n"
                + "public class Bean extends Outer<String> {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class TagService {\n"
                + "  @Autowired(required = false)\n"
                + "  Repo<? extends Tag<Integer>> tagged;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("bean", onlyBinding(envelope).path("candidateId").asText(),
        "the candidate Outer<Integer>.Inner realizes Tag<Integer>");
  }

  /** H65f (derived, CodeRabbit thread 5012540575, second requirement):
   *  a FULLY RESOLVED generic array written in the member's declared
   *  type — {@code Repo<? super List<List<String>[]>} — compares
   *  STRUCTURALLY through the normal argument rules instead of
   *  rejecting solely for being a GenericArrayType (the declared side
   *  carries no variables, so its generic arrays are always fully
   *  resolved). */
  @Test
  void h65fResolvedGenericArrayBoundMatches() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("arrayRepo", "demo.ArrayRepo", new String[0])
        .bean("service", "demo.ArrayService",
            new String[] {"arrayRepo"})
        .sources(
            "package demo;\n"
                + "import java.util.List;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class ArrayRepo implements Repo<List<List<String>[]>> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class ArrayService {\n"
                + "  @Autowired(required = false)\n"
                + "  Repo<? super List<List<String>[]>> arrayed;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("arrayRepo",
        onlyBinding(envelope).path("candidateId").asText(),
        "a fully resolved generic-array bound argument compares"
            + " structurally — the equal candidate emits");
  }

  /** H65g (derived, control for CodeRabbit thread 5012540575): a
   *  generic-array bound argument that differs component-wise —
   *  {@code List<List<Integer>[]>} under
   *  {@code Repo<? super List<List<String>[]>>} — still rejects. */
  @Test
  void h65gResolvedGenericArrayBoundMismatchRejects() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("arrayRepo", "demo.ArrayRepo", new String[0])
        .bean("service", "demo.ArrayService",
            new String[] {"arrayRepo"})
        .sources(
            "package demo;\n"
                + "import java.util.List;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class ArrayRepo implements Repo<List<List<Integer>[]>> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class ArrayService {\n"
                + "  @Autowired(required = false)\n"
                + "  Repo<? super List<List<String>[]>> arrayed;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "a generic-array bound argument that differs component-wise"
            + " rejects");
  }

  // ---------------------------------------------------------------------
  // Producer generic identity (PR2).
  // ---------------------------------------------------------------------

  /** H40: Spring resolves a factory-method bean's generic identity from the
   *  DECLARED return type — {@code @Bean Repo<Order> orderRepoBean()}
   *  returning {@code GenericRepo<Order>} does not satisfy a
   *  {@code Repo<User>} member even though the runtime class alone leaves
   *  {@code T} unresolved. */
  @Test
  void h40FactoryMethodReturnTypeResolvesGenerics() throws Exception {
    JsonNode envelope = capture(harnessFixture()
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
   *  {@code Repo<User>} keeps a {@code Repo<User>} member eligible. */
  @Test
  void h40bFactoryMethodReturnTypeMatchEmits() throws Exception {
    JsonNode envelope = capture(harnessFixture()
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

  /** H41b: the generic path's type lookups stay non-initializing too — a
   *  parameterized member with a concrete implementation (a path that
   *  reaches Rule E's lookups) must emit its binding with the flag unset
   *  (CodeRabbit round-6 strengthening). */
  @Test
  void h41bGenericPathTypeLookupsNeverInitialize() throws Exception {
    // try-with-resources (CodeRabbit thread 5019697327): the session
    // owns a URLClassLoader that must release on every path, including
    // assertion failures — exactly what the capture helper does.
    try (CaptureLaneSupport.BootSession session =
        CaptureLaneSupport.compileAndBoot(harnessFixture()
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
            .appPackages("demo"), temp)) {
      assertEquals(0, session.run.exitCode(), "capture must succeed");
      assertFalse(session.run.typeLookupInitialized(),
          "the generic path's type lookups must also be non-initializing");
      JsonNode envelope = JSON.readTree(Files.readString(session.run.outputFile()));
      assertEquals("userRepo", onlyBinding(envelope).path("candidateId").asText());
    }
  }

  /** H42: a non-static inner class whose constructor has a generic
   *  signature has MORE raw parameters than generic ones (the implicit
   *  outer instance is omitted from the generic array) — the mismatch
   *  must skip the constructor points, not abort the whole capture. */
  @Test
  void h42InnerClassGenericConstructorSkipsNotCrashes() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("outerInstance", "demo.Outer", new String[0])
        .bean("inner", "demo.Outer$Inner", new String[] {"outerInstance"})
        .bean("sibling", "demo.Sibling", new String[] {"accountRepository"})
        .bean("accountRepository", "demo.AccountRepository", new String[0])
        .sources(
            "package demo;\n"
                + "import java.util.List;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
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
    // A positional mispairing of the shorter generic array would PASS
    // Rule E and emit a spurious binding — the skip must hold, and the
    // sibling's binding must survive.
    assertEquals(1, envelope.path("resolvedBindings").size());
    assertEquals("demo.Sibling", onlyBinding(envelope).path("injectionOwner").asText());
  }

  /** H43: factory methods WITH parameters resolve their declared generic
   *  return type too — {@code Repo<Order> orderRepoBean(Dependency dep)}
   *  does not satisfy a {@code Repo<User>} member. */
  @Test
  void h43FactoryMethodWithParametersResolvesGenerics() throws Exception {
    JsonNode envelope = capture(harnessFixture()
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
    JsonNode envelope = capture(harnessFixture()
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
   *  binding abstains. The member requests {@code Repo<? extends Parent>}
   *  so EITHER overload alone would be compatible: the zero-binding
   *  assertion detects selection of either one. Discrimination note
   *  (adversarial review): this cell alone is WEAK — its runtime class
   *  leaves T unresolved, so dropping the AMBIGUOUS check abstains here
   *  either way; h46 carries the AMBIGUOUS arm's pin (its concrete
   *  runtime class would emit). */
  @Test
  void h43cOverloadedFactoryMethodsAbstain() throws Exception {
    JsonNode envelope = capture(harnessFixture()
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

  /** H45: the declared factory return type resolves THROUGH its generic
   *  supertypes — {@code @Bean Narrow<Order>} (Narrow&lt;T&gt; extends
   *  RepoHolder&lt;T&gt; implements Repo&lt;T&gt;) rejects a
   *  {@code Repo<User>} member. */
  @Test
  void h45DeclaredReturnResolvesThroughSupertypes() throws Exception {
    JsonNode envelope = capture(harnessFixture()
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
    JsonNode envelope = capture(harnessFixture()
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

  /** H46: mixed-form overloads (a parameterized return and a
   *  concrete-class return) are ambiguous — the concrete return cannot
   *  be excluded as the producing method, so the binding abstains. */
  @Test
  void h46MixedFormOverloadsAbstain() throws Exception {
    JsonNode envelope = capture(harnessFixture()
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

  /** H48: generic arrays compare structurally — Spring rejects
   *  {@code Repo<List<Order>[]>} for a {@code Repo<List<User>[]>}
   *  member. */
  @Test
  void h48GenericArraysCompareComponentTypes() throws Exception {
    JsonNode envelope = capture(harnessFixture()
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
    JsonNode envelope = capture(harnessFixture()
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

  /** H49: class-ARRAY arguments match covariantly — Spring injects
   *  {@code Repo<Integer[]>} into a {@code Repo<Number[]>} member;
   *  {@code String[]} is rejected (h49b). This closes the PR1-unpinned
   *  arrayComponentsCompatible receipt (the issue's cell-to-PR mapping). */
  @Test
  void h49ClassArraysMatchCovariantly() throws Exception {
    JsonNode envelope = capture(harnessFixture()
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

  /** H49b: the mismatch control — {@code Repo<String[]>} does not
   *  satisfy {@code Repo<Number[]>}. */
  @Test
  void h49bClassArrayMismatchAbstains() throws Exception {
    JsonNode envelope = capture(harnessFixture()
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

  /** H40c (derived, PR2 adversarial review finding 1): a RAW-CLASS
   *  declared return carries no generic identity — the branch falls
   *  through to the runtime-class path (the corpus's fall-through arm)
   *  and a {@code @Bean UserRepo repoBean()} producer bound to a
   *  {@code Repo<User>} member EMITS through the product class. Under
   *  PR1's guard this shape abstained; the pin guards the lift. */
  @Test
  void h40cRawClassDeclaredReturnFallsThroughEmits() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("config", "demo.Config", new String[0])
        .staticProducer("repoBean", "demo.UserRepo", "repoBean",
            "demo.Config", new String[0])
        .bean("service", "demo.FactoryGenericService",
            new String[] {"repoBean"})
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "public class UserRepo implements Repo<User> {}\n",
            "package demo;\n"
                + "public class Config {\n"
                + "  public static UserRepo repoBean() { return new UserRepo(); }\n"
                + "}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class FactoryGenericService {\n"
                + "  @Autowired(required = false) Repo<User> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("repoBean", onlyBinding(envelope).path("candidateId").asText(),
        "a raw-Class declared return carries no generic identity — the"
            + " runtime-class path applies");
  }

  /** H40d (derived, PR2 adversarial review finding 1): an ABSENT
   *  declaration (the synthetic-registration shape — the Config class
   *  does not declare the producer) reads null and falls through to the
   *  runtime class (the corpus receipted this shape for the test
   *  lane's synthetic producers); the product class
   *  resolves the member. */
  @Test
  void h40dAbsentDeclarationFallsThroughEmits() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("config", "demo.Config", new String[0])
        .staticProducer("repoBean", "demo.UserRepo", "repoBean",
            "demo.Config", new String[0])
        .bean("service", "demo.FactoryGenericService",
            new String[] {"repoBean"})
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "public class UserRepo implements Repo<User> {}\n",
            "package demo;\n"
                + "public class Config {\n"
                + "  public static UserRepo otherBean() { return new UserRepo(); }\n"
                + "}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class FactoryGenericService {\n"
                + "  @Autowired(required = false) Repo<User> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("repoBean", onlyBinding(envelope).path("candidateId").asText(),
        "an absent declaration reads null — the runtime-class fallback"
            + " resolves the member");
  }

  /** H40e (derived, OCR PR2 round): an UNRELATED parameterized declared
   *  return abstains — the declared identity is READABLE and provably
   *  incompatible with the member, and the runtime product class is
   *  never proof for a producer (the 5011872505 receipt). The corpus
   *  fell through here (never probed); the conservative rule abstains. */
  @Test
  void h40eUnrelatedDeclaredReturnAbstains() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("config", "demo.Config", new String[0])
        .staticProducer("repoBean", "demo.UserRepo", "repoBean",
            "demo.Config", new String[0])
        .bean("service", "demo.FactoryGenericService",
            new String[] {"repoBean"})
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public interface Other<T> {}\n",
            "package demo;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "public class UserRepo implements Repo<User> {}\n",
            "package demo;\n"
                + "public class Config {\n"
                + "  public static Other<User> repoBean() { return null; }\n"
                + "}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class FactoryGenericService {\n"
                + "  @Autowired(required = false) Repo<User> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "an unrelated declared return is provably incompatible — the"
            + " runtime class is never proof for a producer");
  }

  /** H40f (derived, OCR PR2 round): a TYPE-VARIABLE declared return
   *  abstains — the sibling resolver CandidateScanner
   *  .producerIdentityType receipts that a type variable declares no
   *  class and the runtime product class must never replace the
   *  declared identity behind {@code <T extends ...>}; the two
   *  consumers of the shared seam agree. */
  @Test
  void h40fTypeVariableDeclaredReturnAbstains() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("config", "demo.Config", new String[0])
        .staticProducer("repoBean", "demo.UserRepo", "repoBean",
            "demo.Config", new String[0])
        .bean("service", "demo.FactoryGenericService",
            new String[] {"repoBean"})
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public class User {}\n",
            "package demo;\n"
                + "public class UserRepo implements Repo<User> {}\n",
            "package demo;\n"
                + "public class Config {\n"
                + "  public static <T extends Repo<User>> T repoBean() { return null; }\n"
                + "}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class FactoryGenericService {\n"
                + "  @Autowired(required = false) Repo<User> userRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "a type-variable declared return declares no class — abstain,"
            + " the sibling resolver's rule");
  }

  /** H40g (derived, OCR PR2 round, owner probe): the same-raw direct
   *  compare reaches the OWNER comparison through argumentCompatible
   *  (the h64k rule) — a producer declared
   *  {@code Repo<Outer<Order>.Inner>} must not satisfy a member
   *  {@code Repo<Outer<String>.Inner>}. */
  @Test
  void h40gProducerOwnerMismatchRejects() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("config", "demo.Config", new String[0])
        .staticProducer("repoBean", "demo.OrderRepo", "repoBean",
            "demo.Config", new String[0])
        .bean("service", "demo.OwnerService",
            new String[] {"repoBean"})
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public class Outer<T> {\n"
                + "  public class Inner {}\n"
                + "}\n",
            "package demo;\n"
                + "public class Base<T> implements Repo<Outer<T>.Inner> {}\n",
            "package demo;\n"
                + "public class Order {}\n",
            "package demo;\n"
                + "public class OrderRepo extends Base<Order> {}\n",
            "package demo;\n"
                + "public class Config {\n"
                + "  public static Repo<Outer<Order>.Inner> repoBean() { return new OrderRepo(); }\n"
                + "}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class OwnerService {\n"
                + "  @Autowired(required = false)\n"
                + "  Repo<Outer<String>.Inner> owned;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "the same-raw direct compare reaches the owner comparison —"
            + " a producer owner mismatch rejects");
  }

  /** H40h (derived, CodeRabbit thread 5019427479): the TOP-LEVEL owner
   *  of the same-raw direct compare — a producer declared
   *  {@code Outer<Order>.Inner} must not satisfy a member
   *  {@code Outer<String>.Inner}: both argument arrays are EMPTY (the
   *  owner carries the variable), so an arguments-only compare accepts
   *  any owner. h40g checks an owner NESTED inside Repo; this cell
   *  covers the top level. */
  @Test
  void h40hProducerTopLevelOwnerMismatchRejects() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("config", "demo.Config", new String[0])
        .staticProducer("repoBean", "demo.Outer$Inner", "repoBean",
            "demo.Config", new String[0])
        .bean("service", "demo.OwnerService",
            new String[] {"repoBean"})
        .sources(
            "package demo;\n"
                + "public class Outer<T> {\n"
                + "  public class Inner {}\n"
                + "}\n",
            "package demo;\n"
                + "public class Order {}\n",
            "package demo;\n"
                + "public class Config {\n"
                + "  public static Outer<Order>.Inner repoBean() { return null; }\n"
                + "}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class OwnerService {\n"
                + "  @Autowired(required = false)\n"
                + "  Outer<String>.Inner owned;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "the same-raw direct compare must compare TOP-LEVEL owners");
  }

  /** H40i (derived, control for CodeRabbit thread 5019427479): the
   *  matching top-level owner still emits. */
  @Test
  void h40iProducerTopLevelOwnerMatchEmits() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("config", "demo.Config", new String[0])
        .staticProducer("repoBean", "demo.Outer$Inner", "repoBean",
            "demo.Config", new String[0])
        .bean("service", "demo.OwnerService",
            new String[] {"repoBean"})
        .sources(
            "package demo;\n"
                + "public class Outer<T> {\n"
                + "  public class Inner {}\n"
                + "}\n",
            "package demo;\n"
                + "public class Order {}\n",
            "package demo;\n"
                + "public class Config {\n"
                + "  public static Outer<Order>.Inner repoBean() { return null; }\n"
                + "}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class OwnerService {\n"
                + "  @Autowired(required = false)\n"
                + "  Outer<Order>.Inner owned;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals("repoBean", onlyBinding(envelope).path("candidateId").asText(),
        "a matching top-level owner emits");
  }

  /** H40j (derived, CodeRabbit thread 5019427502): owner identity is
   *  not carried through the assignable-raw hierarchy walk — a
   *  producer declared {@code Outer<Order>.Narrow} (extends
   *  {@code Outer<T>.Base}) must not match a member
   *  {@code Outer<String>.Base}: Base has no own arguments, so the
   *  comparison cannot see the resolved owner. The walk cannot
   *  establish owner identity, so the owner-qualified assignable-raw
   *  shape ABSTAINS (the conservative direction; carrying owners
   *  through the walk is the receipted heavy-lift alternative). */
  @Test
  void h40jOwnerNotCarriedThroughHierarchyAbstains() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("config", "demo.Config", new String[0])
        .staticProducer("repoBean", "demo.Outer$Narrow", "repoBean",
            "demo.Config", new String[0])
        .bean("service", "demo.OwnerService",
            new String[] {"repoBean"})
        .sources(
            "package demo;\n"
                + "public class Outer<T> {\n"
                + "  public class Base {}\n"
                + "  public class Narrow<X> extends Base {}\n"
                + "}\n",
            "package demo;\n"
                + "public class Order {}\n",
            "package demo;\n"
                + "public class Config {\n"
                + "  public static Outer<Order>.Narrow<Integer> repoBean() { return null; }\n"
                + "}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class OwnerService {\n"
                + "  @Autowired(required = false)\n"
                + "  Outer<String>.Base owned;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "the assignable-raw walk cannot establish owner identity —"
            + " the owner-qualified shape abstains");
  }

  /** H40k (derived, CodeRabbit thread 5019427494): a declared return
   *  carrying the DECLARING CLASS'"'"'s unresolved type variables must not
   *  seed cross-variable chains — an instance factory method
   *  {@code Factory<A,B> implements Repo<A> { Factory<B,String> make(); }}
   *  with a config bean {@code Holder extends Factory<Order,Integer>}:
   *  the seed previously chained {@code A -> B -> String} and matched a
   *  {@code Repo<String>} member, though the factory bean'"'"'s real
   *  {@code A} is {@code Order}. Declared-return type variables
   *  declare no resolvable identity here — abstain (the producer-side
   *  h40f rule, extended to variables nested inside the return). */
  @Test
  void h40kDeclaredReturnTypeVariablesAbstain() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("config", "demo.Holder", new String[0])
        .producer("repoBean", "demo.Factory", "config", "make", new String[0])
        .bean("service", "demo.FactoryService",
            new String[] {"repoBean"})
        .sources(
            "package demo;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "public class Order {}\n",
            "package demo;\n"
                + "public class Factory<A, B> implements Repo<A> {\n"
                + "  public Factory<B, String> make() { return null; }\n"
                + "}\n",
            "package demo;\n"
                + "public class Holder extends Factory<Order, Integer> {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class FactoryService {\n"
                + "  @Autowired(required = false) Repo<String> stringRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "a declared return carrying declaring-class type variables"
            + " cannot establish an identity — abstain");
  }

  /** H40l (derived, CodeRabbit thread 5019427494 follow-up): a NESTED
   *  type-variable carrier in the declared return —
   *  {@code Factory<A,B> implements Repo<A>} with a return
   *  {@code Factory<List<B>,String>} — must not match a
   *  {@code Repo<List<String>>} member: the seed installs
   *  {@code A -> List<B>} and {@code B -> String}, and the
   *  comparison-time substitution resolves the NESTED {@code B}
   *  through the seed — though the enclosing factory bean'"'"'s
   *  {@code B} is unobservable (it could be Integer). Declaring-context
   *  variables anywhere in the return'"'"'s arguments make the identity
   *  unestablishable — abstain (the whole-branch extension of the h40k
   *  rule; the bare-variable skip was insufficient). */
  @Test
  void h40lNestedCarrierReturnTypeVariablesAbstain() throws Exception {
    JsonNode envelope = capture(harnessFixture()
        .bean("config", "demo.Holder", new String[0])
        .producer("repoBean", "demo.Factory", "config", "make", new String[0])
        .bean("service", "demo.FactoryService",
            new String[] {"repoBean"})
        .sources(
            "package demo;\n"
                + "import java.util.List;\n"
                + "public interface Repo<T> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class Factory<A, B> implements Repo<A> {\n"
                + "  public Factory<List<B>, String> make() { return null; }\n"
                + "}\n",
            "package demo;\n"
                + "public class Holder extends Factory<Order, Integer> {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "public class Order {}\n",
            "package demo;\n"
                + "import java.util.List;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class FactoryService {\n"
                + "  @Autowired(required = false) Repo<List<String>> listRepo;\n"
                + "}\n")
        .appPackages("demo"));
    assertEquals(0, envelope.path("resolvedBindings").size(),
        "a nested type-variable carrier in the declared return cannot"
            + " establish an identity — abstain");
  }

  // ---------------------------------------------------------------------
  // Array components (core).
  // ---------------------------------------------------------------------

  /** H61a: a RAW array component under a parameterized declared
   *  component carries no constraint (the container probe accepts
   *  raw-equal components: a Repo<List> bean satisfies
   *  Repo<List<User>[]>). */
  @Test
  void h61aRawArrayComponentMatches() throws Exception {
    JsonNode envelope = capture(harnessFixture()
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
    JsonNode envelope = capture(harnessFixture()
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
}
