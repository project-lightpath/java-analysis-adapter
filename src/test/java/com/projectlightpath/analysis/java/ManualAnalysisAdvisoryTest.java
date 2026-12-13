package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Issue #108: the #71 advisory lookup exposed through the
 * ManualAnalysisMain contract. Cells C1-C9 of PLAN-108: the
 * {@code --advisory} CLI surface, the advisory answer section in the
 * output document next to the fact set, and the E1(iv) byte-identity
 * constraint extended to the CLI path — the advisory question must
 * never alter the default fact set or diagnostics.
 */
class ManualAnalysisAdvisoryTest {
  private static final ObjectMapper JSON = new ObjectMapper();

  @TempDir Path temp;

  // ------------------------------------------------------------------
  // C1: the --advisory flag and name parsing
  // ------------------------------------------------------------------

  /** C1a: options() accepts --advisory alongside the #97 contract. */
  @Test
  void advisoryOptionIsAccepted() {
    Map<String, String> options = ManualAnalysisMain.options(new String[] {
        "--context=c.json", "--output=o.json", "--advisory=demo.VulnerableClient"});
    assertEquals("demo.VulnerableClient", options.get("advisory"));
  }

  /** C1b: comma-joined names split, with surrounding whitespace trimmed. */
  @Test
  void advisoryNamesSplitOnCommasAndTrim() {
    assertEquals(List.of("demo.A", "demo.B", "demo.Outer$Inner"),
        ManualAnalysisMain.advisoryNames("demo.A,demo.B,demo.Outer$Inner"));
    assertEquals(List.of("demo.A", "demo.B", "demo.Outer$Inner"),
        ManualAnalysisMain.advisoryNames(" demo.A , demo.B ,demo.Outer$Inner "));
  }

  /** C1c: a blank entry is rejected loudly, naming the raw value. */
  @Test
  void blankAdvisoryEntryIsRejectedNamingTheRawValue() {
    IllegalArgumentException error = assertThrows(
        IllegalArgumentException.class,
        () -> ManualAnalysisMain.advisoryNames("demo.A,,demo.B"));
    assertTrue(error.getMessage().contains("demo.A,,demo.B"),
        "the message names the raw value: " + error.getMessage());
    assertThrows(IllegalArgumentException.class,
        () -> ManualAnalysisMain.advisoryNames("demo.A,"));
    assertThrows(IllegalArgumentException.class,
        () -> ManualAnalysisMain.advisoryNames("demo.A, "));
  }

  /** Boundary: options() splits at the FIRST '=', so '=' survives. */
  @Test
  void advisoryValueContainingEqualsSurvives() {
    Map<String, String> options = ManualAnalysisMain.options(
        new String[] {"--advisory=demo.A=B"});
    assertEquals("demo.A=B", options.get("advisory"));
  }

  /**
   * REVIEW_108_2 F3: a repeated flag silently overwriting the earlier
   * value is the #97 "dropped input" defect class — the duplicate
   * spelling a user will naturally try must fail loudly, for the
   * advisory flag and for every other name.
   */
  @Test
  void repeatedOptionIsRejectedNamingTheDuplicatedFlag() {
    IllegalArgumentException advisory = assertThrows(
        IllegalArgumentException.class,
        () -> ManualAnalysisMain.options(new String[] {
            "--advisory=demo.A", "--advisory=demo.B"}));
    assertTrue(advisory.getMessage().contains("--advisory"),
        advisory.getMessage());
    IllegalArgumentException context = assertThrows(
        IllegalArgumentException.class,
        () -> ManualAnalysisMain.options(new String[] {
            "--context=a.json", "--context=b.json"}));
    assertTrue(context.getMessage().contains("--context"),
        context.getMessage());
  }

  /**
   * REVIEW_108_2 F2 (D8): the stderr summary reports the resolved
   * count — the seam is pinned here, run() wires it into the
   * "advisory analysis passed" line.
   */
  @Test
  void resolvedCountCountsResolvedQueries() throws IOException {
    AnalysisContext cve = cveContext("rc1");
    Map<String, Object> one = AdvisoryJsonSection.section(
        AdvisoryTypeLookup.of(cve),
        List.of("demo.VulnerableClient"),
        new SemanticCallFacts(cve, List.of(), List.of(), List.of()));
    assertEquals(1, AdvisoryJsonSection.resolvedCount(one));

    AnalysisContext context = nestedContext("rc2");
    Map<String, Object> none = AdvisoryJsonSection.section(
        AdvisoryTypeLookup.of(context), List.of("demo.Nowhere", "demo. App"),
        new SemanticCallFacts(context, List.of(), List.of(), List.of()));
    assertEquals(0, AdvisoryJsonSection.resolvedCount(none));
  }

  /** REVIEW_108_2 F7: null arguments fail fast with a named cause. */
  @Test
  void sectionRejectsNullArguments() throws IOException {
    AnalysisContext context = nestedContext("rc3");
    AdvisoryTypeLookup lookup = AdvisoryTypeLookup.of(context);
    SemanticCallFacts facts =
        new SemanticCallFacts(context, List.of(), List.of(), List.of());
    assertThrows(NullPointerException.class,
        () -> AdvisoryJsonSection.section(null, List.of("demo.A"), facts));
    assertThrows(NullPointerException.class,
        () -> AdvisoryJsonSection.section(lookup, null, facts));
    assertThrows(NullPointerException.class,
        () -> AdvisoryJsonSection.section(lookup, List.of("demo.A"), null));
  }

  // ------------------------------------------------------------------
  // C2/C3: the acceptance cell and byte identity (E1(iv) at the CLI path)
  // ------------------------------------------------------------------

  /** C2: the CVE shape through the CLI surface. */
  @Test
  void advisorySectionAnswersTheCveQuestion() throws IOException {
    AnalysisContext context = cveContext("c2");
    SemanticCallFacts facts = scan(context);
    Map<String, Object> section = AdvisoryJsonSection.section(
        AdvisoryTypeLookup.of(context), List.of("demo.VulnerableClient"), facts);
    Path output = temp.resolve("c2-output.json");
    SemanticCallFactsJsonWriter.write(facts, section, output);

    JsonNode query = JSON.readTree(Files.readString(output))
        .path("advisory").path("queries").get(0);
    assertTrue(query.path("resolved").asBoolean(), query.toString());
    assertEquals("demo.VulnerableClient", query.path("requestedName").asText());
    assertEquals("demo.VulnerableClient", query.path("typeName").asText());
    JsonNode site = query.path("sites").get(0);
    assertEquals("test/included", site.path("scopeLabel").asText(), site.toString());
    assertFalse(site.path("admittedToDefaultFacts").asBoolean(), site.toString());
    assertTrue(site.path("displayPath").asText().endsWith("VulnerableClient.java"),
        site.path("displayPath").asText());
    assertEquals("src/test/java", site.path("sourceRootDeclaredPath").asText());
    assertFalse(site.path("sourceRootGenerated").asBoolean());
    assertFalse(query.path("namedByFacts").asBoolean(), query.toString());
    assertTrue(query.path("basis").isEmpty(), query.path("basis").toString());
  }

  /**
   * C3: byte identity — without the flag the document carries no
   * advisory key and equals the plain-writer output; with it, the
   * fact-set and diagnostics subtrees are identical and the advisory
   * key is appended after limitations.
   */
  @Test
  void advisorySectionLeavesTheFactSetByteIdentical() throws IOException {
    AnalysisContext context = cveContext("c3");
    SemanticCallFacts facts = scan(context);
    Map<String, Object> section = AdvisoryJsonSection.section(
        AdvisoryTypeLookup.of(context), List.of("demo.VulnerableClient"), facts);

    Path plain = temp.resolve("c3-plain.json");
    SemanticCallFactsJsonWriter.write(facts, plain);
    Path withAdvisory = temp.resolve("c3-advisory.json");
    SemanticCallFactsJsonWriter.write(facts, section, withAdvisory);

    JsonNode plainDocument = JSON.readTree(Files.readString(plain));
    JsonNode advisoryDocument = JSON.readTree(Files.readString(withAdvisory));
    assertFalse(plainDocument.has("advisory"), "no flag, no advisory key");
    assertEquals(Files.readString(plain),
        semanticCallFactsDocument(facts, temp.resolve("c3-plain-again.json")),
        "the plain path is unchanged by the overload");
    for (String key : List.of(
        "providerFacts", "frameworkFacts", "links", "mergePolicy",
        "diagnostics", "coverage")) {
      assertEquals(plainDocument.get(key), advisoryDocument.get(key),
          "the " + key + " subtree is identical with and without --advisory");
    }
    List<String> fieldNames = new java.util.ArrayList<>();
    advisoryDocument.fieldNames().forEachRemaining(fieldNames::add);
    assertEquals("limitations", fieldNames.get(fieldNames.size() - 2),
        fieldNames.toString());
    assertEquals("advisory", fieldNames.get(fieldNames.size() - 1),
        fieldNames.toString());
  }

  // ------------------------------------------------------------------
  // C4-C8: section shape
  // ------------------------------------------------------------------

  /** C4: the fact-mention join, with basis fact ids. */
  @Test
  void namedTypeReportsTheJoinWithBasisFactIds() throws IOException {
    AnalysisContext context = joinContext("c4b");
    SemanticCallFacts facts = new SemanticCallFacts(context,
        List.of(SemanticCallFacts.Fact.provider(
            "p1", context, "demo.Caller#m", "demo.Provider#record", "invokes",
            SemanticCallFacts.Certainty.DEFINITE,
            List.of(new SemanticCallFacts.Evidence(
                "sootup_call", "src/main/java/demo/Probe.java",
                List.of(), 1, Map.of())),
            null)),
        List.of(), List.of());
    Map<String, Object> section = AdvisoryJsonSection.section(
        AdvisoryTypeLookup.of(context), List.of("demo.Provider"), facts);
    @SuppressWarnings("unchecked")
    Map<String, Object> query =
        (Map<String, Object>) ((List<Object>) section.get("queries")).get(0);
    assertEquals(Boolean.TRUE, query.get("namedByFacts"));
    assertEquals(List.of("p1"), query.get("basis"));
  }

  /** C5: a nested query renders the nested segment and its abstention. */
  @Test
  void nestedQueryRendersNestedTypeNameAndUnverifiedFlag() throws IOException {
    AnalysisContext context = nestedContext("c5");
    Map<String, Object> section = AdvisoryJsonSection.section(
        AdvisoryTypeLookup.of(context), List.of("demo.Outer.Missing"),
        new SemanticCallFacts(context, List.of(), List.of(), List.of()));
    @SuppressWarnings("unchecked")
    Map<String, Object> query =
        (Map<String, Object>) ((List<Object>) section.get("queries")).get(0);
    assertEquals("demo.Outer", query.get("typeName"));
    assertEquals("Missing", query.get("nestedTypeName"));
    assertEquals(Boolean.TRUE, query.get("nestedTypeUnverified"));
  }

  /**
   * C6: an unresolved name renders exactly requestedName, resolved
   * false and empty sites — no typeName, no join fields. An
   * inner-space spelling is rendered, never dropped.
   */
  @Test
  void unresolvedNameRendersResolvedFalseWithNoJoinClaim() throws IOException {
    AnalysisContext context = nestedContext("c6");
    Map<String, Object> section = AdvisoryJsonSection.section(
        AdvisoryTypeLookup.of(context), List.of("demo.Nowhere", "demo. App"),
        new SemanticCallFacts(context, List.of(), List.of(), List.of()));
    @SuppressWarnings("unchecked")
    List<Object> queries = (List<Object>) section.get("queries");
    assertEquals(2, queries.size());
    @SuppressWarnings("unchecked")
    Map<String, Object> nowhere = (Map<String, Object>) queries.get(0);
    assertEquals("demo.Nowhere", nowhere.get("requestedName"));
    assertEquals(Boolean.FALSE, nowhere.get("resolved"));
    assertEquals(List.of(), nowhere.get("sites"));
    assertFalse(nowhere.containsKey("typeName"));
    assertFalse(nowhere.containsKey("namedByFacts"));
    assertFalse(nowhere.containsKey("basis"));
    @SuppressWarnings("unchecked")
    Map<String, Object> innerSpace = (Map<String, Object>) queries.get(1);
    assertEquals("demo. App", innerSpace.get("requestedName"));
    assertEquals(Boolean.FALSE, innerSpace.get("resolved"));
    assertEquals(List.of(), innerSpace.get("sites"));
    assertFalse(innerSpace.containsKey("typeName"));
    assertFalse(innerSpace.containsKey("namedByFacts"));
    assertFalse(innerSpace.containsKey("basis"));
  }

  /** C7: query order and duplicates mirror the CLI input. */
  @Test
  void queryOrderAndDuplicatesMirrorTheInput() throws IOException {
    AnalysisContext context = nestedContext("c7");
    Map<String, Object> section = AdvisoryJsonSection.section(
        AdvisoryTypeLookup.of(context), List.of("demo.A", "demo.B", "demo.A"),
        new SemanticCallFacts(context, List.of(), List.of(), List.of()));
    @SuppressWarnings("unchecked")
    List<Object> queries = (List<Object>) section.get("queries");
    assertEquals(3, queries.size());
    @SuppressWarnings("unchecked")
    List<String> names = queries.stream()
        .map(query -> ((Map<String, Object>) query).get("requestedName").toString())
        .toList();
    assertEquals(List.of("demo.A", "demo.B", "demo.A"), names);
  }

  /** C8: unparsed files and missing roots are surfaced, never dropped. */
  @Test
  void unparsedFilesAndMissingRootsAreSurfaced() throws IOException {
    Path root = temp.resolve("c8");
    Path sourceRoot = root.resolve("src/main/java");
    Path testRoot = root.resolve("src/test/java");
    write(sourceRoot, "demo/App.java", "package demo; public class App {}");
    write(testRoot, "demo/Broken.java", "package demo;\n// no top-level type\n");
    AnalysisContext context = baseBuilder("c8", root, sourceRoot)
        .sourceRoot("src/test/java", testRoot, AnalysisContext.Scope.TEST, true)
        .sourceRoot("missing/java", root.resolve("missing/java"),
            AnalysisContext.Scope.TEST, true)
        .build();
    Map<String, Object> section = AdvisoryJsonSection.section(
        AdvisoryTypeLookup.of(context), List.of("demo.App"),
        new SemanticCallFacts(context, List.of(), List.of(), List.of()));
    assertEquals(List.of("src/test/java/demo/Broken.java"),
        section.get("unparsedDeclaredFiles"));
    assertEquals(List.of("missing/java"), section.get("missingDeclaredRoots"));
  }

  // ------------------------------------------------------------------
  // C9: the real CLI path (main, happy path only — System.exit safety)
  // ------------------------------------------------------------------

  /** C9: main() end to end with a serialized context and --advisory. */
  @Tag("sootup")
  @Test
  void mainEndToEndEmitsTheAdvisorySection() throws IOException {
    Path root = temp.resolve("c9");
    Path sourceRoot = root.resolve("src/main/java");
    Path testRoot = root.resolve("src/test/java");
    Path classes = root.resolve("classes");
    write(sourceRoot, "demo/App.java", """
        package demo;
        public class App {
          public static void main(String[] args) {}
        }
        """);
    write(testRoot, "demo/VulnerableClient.java",
        "package demo; public class VulnerableClient {}");
    compile(sourceRoot, classes);
    Path contextFile = serializedContext(root, sourceRoot, testRoot, classes);
    Path output = temp.resolve("c9-output.json");

    ManualAnalysisMain.run(new String[] {
        "--context=" + contextFile, "--output=" + output,
        "--advisory=demo.VulnerableClient"});

    JsonNode query = JSON.readTree(Files.readString(output))
        .path("advisory").path("queries").get(0);
    assertTrue(query.path("resolved").asBoolean(), query.toString());
    assertEquals("test/included",
        query.path("sites").get(0).path("scopeLabel").asText());
    assertFalse(query.path("sites").get(0).path("admittedToDefaultFacts")
        .asBoolean());
    assertFalse(query.path("namedByFacts").asBoolean());
  }

  /**
   * Audit F1 (SA-11): the no-flag arm of run() — the same serialized
   * fixture without --advisory writes the unchanged document (no
   * advisory key, fact set intact), pinning the CLI's default path.
   */
  @Tag("sootup")
  @Test
  void runWithoutAdvisoryWritesTheUnchangedDocument() throws IOException {
    Path root = temp.resolve("c9b");
    Path sourceRoot = root.resolve("src/main/java");
    Path testRoot = root.resolve("src/test/java");
    Path classes = root.resolve("classes");
    write(sourceRoot, "demo/App.java", """
        package demo;
        public class App {
          public static void main(String[] args) {}
        }
        """);
    write(testRoot, "demo/VulnerableClient.java",
        "package demo; public class VulnerableClient {}");
    compile(sourceRoot, classes);
    Path contextFile = serializedContext(root, sourceRoot, testRoot, classes);
    Path output = temp.resolve("c9b-output.json");

    ManualAnalysisMain.run(new String[] {
        "--context=" + contextFile, "--output=" + output});

    JsonNode document = JSON.readTree(Files.readString(output));
    assertFalse(document.has("advisory"), document.fieldNames().toString());
    assertTrue(document.has("providerFacts"), document.fieldNames().toString());
    assertTrue(document.has("frameworkFacts"), document.fieldNames().toString());
    assertTrue(document.has("diagnostics"), document.fieldNames().toString());
  }

  /**
   * C10 (issue #205 RED cell): the serializedContext helper calls
   * node.putArray("sourceRoots") twice and Jackson's putArray REPLACES,
   * so the src/main/java root built on the first array is discarded —
   * the loaded context declares only the TEST root under a production
   * analysis scope and includedSourceRoots() is empty. This cell pins
   * the serialized contract directly, independent of the CLI path:
   * BOTH roots declared, and the PRODUCTION root included under the
   * production scope. The loader needs the fixture's directories to
   * exist (requiredDirectory on repositoryRoot/applicationClasses),
   * hence the same write+compile setup as C9.
   */
  @Test
  void serializedContextDeclaresBothSourceRoots() throws IOException {
    Path root = temp.resolve("c10");
    Path sourceRoot = root.resolve("src/main/java");
    Path testRoot = root.resolve("src/test/java");
    Path classes = root.resolve("classes");
    write(sourceRoot, "demo/App.java",
        "package demo; public class App {}");
    write(testRoot, "demo/VulnerableClient.java",
        "package demo; public class VulnerableClient {}");
    compile(sourceRoot, classes);
    Path contextFile = serializedContext(root, sourceRoot, testRoot, classes);

    AnalysisContext context = AnalysisContextLoader.load(contextFile);

    List<String> declared = context.sourceRoots().stream()
        .map(AnalysisContext.SourceRoot::declaredPath)
        .toList();
    assertEquals(List.of("src/main/java", "src/test/java"), declared,
        "both roots are declared in document order: " + declared);
    assertTrue(context.includedSourceRoots().stream()
            .anyMatch(included -> included.declaredPath().equals("src/main/java")),
        "the PRODUCTION root is included under the production analysisScope: "
            + context.includedSourceRoots());
  }

  // ------------------------------------------------------------------
  // helpers
  // ------------------------------------------------------------------

  private AnalysisContext.Builder baseBuilder(
      String id, Path root, Path sourceRoot) {
    return AnalysisContext.builder()
        .id("manual-advisory-" + id)
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("manual-advisory-test")
        .javaRelease(17)
        .repositoryRoot(root)
        .applicationClasses(root.resolve("classes"))
        .selectedProfile("test")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot,
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting());
  }

  /** The E1-shaped CVE context: a production app and a test-only client. */
  private AnalysisContext cveContext(String id) throws IOException {
    Path root = temp.resolve(id);
    Path sourceRoot = root.resolve("src/main/java");
    Path testRoot = root.resolve("src/test/java");
    write(sourceRoot, "demo/App.java", """
        package demo;
        public class App {
          public static void main(String[] args) {
            Helper helper = new Helper();
            helper.run();
          }
        }
        """);
    write(sourceRoot, "demo/Helper.java",
        "package demo; public class Helper { public void run() {} }");
    write(testRoot, "demo/VulnerableClient.java", """
        package demo;
        public class VulnerableClient {
          public void useVulnerableLibrary() {}
        }
        """);
    return AnalysisContext.builder()
        .id("manual-advisory-" + id)
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("manual-advisory-test")
        .javaRelease(17)
        .repositoryRoot(root)
        .applicationClasses(root.resolve("classes"))
        .selectedProfile("test")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot,
            AnalysisContext.Scope.PRODUCTION, true)
        .sourceRoot("src/test/java", testRoot, AnalysisContext.Scope.TEST, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
  }

  private SemanticCallFacts scan(AnalysisContext context) {
    return new JavaAnalysisAdapter().analyze(context, AnalysisGraph.empty());
  }

  /** A context with demo.Provider declared under a test root (join cells). */
  private AnalysisContext joinContext(String id) throws IOException {
    Path root = temp.resolve(id);
    Path sourceRoot = root.resolve("src/main/java");
    Path testRoot = root.resolve("src/test/java");
    write(sourceRoot, "demo/App.java", "package demo; public class App {}");
    write(testRoot, "demo/Provider.java",
        "package demo; public class Provider {}");
    return AnalysisContext.builder()
        .id("manual-advisory-" + id)
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("manual-advisory-test")
        .javaRelease(17)
        .repositoryRoot(root)
        .applicationClasses(root.resolve("classes"))
        .selectedProfile("test")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot,
            AnalysisContext.Scope.PRODUCTION, true)
        .sourceRoot("src/test/java", testRoot, AnalysisContext.Scope.TEST, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
  }

  /** A context with a nested declaration tree (nested/unresolved cells). */
  private AnalysisContext nestedContext(String id) throws IOException {
    Path root = temp.resolve(id);
    Path sourceRoot = root.resolve("src/main/java");
    write(sourceRoot, "demo/App.java", "package demo; public class App {}");
    write(sourceRoot, "demo/Outer.java", """
        package demo;
        public class Outer {
          public class Inner {}
        }
        """);
    return AnalysisContext.builder()
        .id("manual-advisory-" + id)
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("manual-advisory-test")
        .javaRelease(17)
        .repositoryRoot(root)
        .applicationClasses(root.resolve("classes"))
        .selectedProfile("test")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot,
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
  }

  private String semanticCallFactsDocument(
      SemanticCallFacts facts, Path output) throws IOException {
    SemanticCallFactsJsonWriter.write(facts, output);
    return Files.readString(output);
  }

  private Path serializedContext(
      Path root, Path sourceRoot, Path testRoot, Path classes) throws IOException {
    com.fasterxml.jackson.databind.node.ObjectNode node = JSON.createObjectNode();
    node.put("schemaVersion", "0.2.0");
    node.put("contextDigest", "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef");
    node.put("id", "manual-advisory-c9");
    node.put("fixtureId", "manual-advisory-c9");
    node.put("framework", "quarkus");
    node.put("frameworkVersion", "3.40.1");
    node.put("javaRelease", 17);
    node.put("sourceRevision", "test-revision");
    node.put("repositoryRoot", root.toString());
    node.put("selectedProfile", "test");
    node.put("analysisScope", "production");
    node.put("applicationClasses", classes.toString());
    node.put("dependencyClasspathRequired", false);
    node.putArray("dependencyClasspath");
    com.fasterxml.jackson.databind.node.ArrayNode sourceRoots =
        node.putArray("sourceRoots");
    com.fasterxml.jackson.databind.node.ObjectNode main =
        sourceRoots.addObject();
    main.put("declaredPath", "src/main/java");
    main.put("path", sourceRoot.toString());
    main.put("scope", "production");
    main.put("generated", false);
    main.put("included", true);
    main.put("required", true);
    com.fasterxml.jackson.databind.node.ObjectNode test =
        sourceRoots.addObject();
    test.put("declaredPath", "src/test/java");
    test.put("path", testRoot.toString());
    test.put("scope", "test");
    test.put("generated", false);
    test.put("included", true);
    test.put("required", true);
    com.fasterxml.jackson.databind.node.ObjectNode build = node.putObject("build");
    build.put("tool", "maven");
    build.putArray("command").add("mvn").add("package");
    build.put("artifact", "target/application.jar");
    build.put("fingerprint", "build-fingerprint");
    com.fasterxml.jackson.databind.node.ObjectNode provenance =
        node.putObject("provenance");
    provenance.put("sourceRepository", "https://example.test/application.git");
    provenance.put("sourceReference", "test-revision");
    provenance.put("sourceRevision", "test-revision");
    provenance.put("sourceFingerprint", "source-fingerprint");
    provenance.put("generatedSourceFingerprint", "generated-fingerprint");
    provenance.put("dependencyFingerprint", "dependency-fingerprint");
    provenance.put("buildFingerprint", "build-fingerprint");
    provenance.put("toolchainFingerprint", "toolchain-fingerprint");
    provenance.put("analyzerFingerprint", "analyzer-fingerprint");
    provenance.put("gitRevision", "test-revision");
    provenance.put("providerRuntime", "test-runtime");
    provenance.put("profileDigest", "profile-digest");
    provenance.put("preparedAt", "2026-01-01T00:00:00Z");
    provenance.putObject("freshness").put("maxAgeSeconds", 86400);
    node.putArray("limitations");
    Path contextFile = temp.resolve("c9-analysis-context.json");
    Files.writeString(contextFile,
        JSON.writerWithDefaultPrettyPrinter().writeValueAsString(node));
    return contextFile;
  }

  private static void compile(Path sourceRoot, Path classes) throws IOException {
    Files.createDirectories(classes);
    javax.tools.JavaCompiler compiler = javax.tools.ToolProvider.getSystemJavaCompiler();
    if (compiler == null) {
      throw new IllegalStateException("a JDK compiler is required");
    }
    try (var fileManager = compiler.getStandardFileManager(null, null, null);
        var sourceFiles = Files.walk(sourceRoot)) {
      List<Path> sources = sourceFiles
          .filter(path -> path.toString().endsWith(".java"))
          .sorted()
          .toList();
      var units = fileManager.getJavaFileObjectsFromFiles(
          sources.stream().map(Path::toFile).toList());
      assertTrue(compiler.getTask(null, fileManager, null,
          List.of("--release", "17", "-g", "-d", classes.toString()),
          null, units).call(), "C9 fixture compilation failed");
    }
  }

  private static void write(Path root, String relative, String content)
      throws IOException {
    Path file = root.resolve(relative);
    Files.createDirectories(file.getParent());
    Files.writeString(file, content);
  }
}
