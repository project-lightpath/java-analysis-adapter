package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Serialized contract cells for the current VPE {@code AnalysisContext}
 * handoff, focused on {@code contextDigest} adoption (#245): an absent
 * digest is tolerated, a present digest is validated and passed through,
 * and malformed digests fail closed. The canonical full-contract fixture
 * and round trip live alongside these cells
 * (see PLAN-245.md, CHARACTERIZATION_245_2).
 */
class SerializedAnalysisContextContractTest {
  private static final ObjectMapper JSON = new ObjectMapper();
  private static final String OWNER =
      "vulnerability-prioritization-engine/analysiscontext.Coordinator.Prepare";
  private static final String DIGEST =
      "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
  private static final String ENTRY_FINGERPRINT =
      "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";
  private static final String MANIFEST_FINGERPRINT =
      "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb";
  private static final String INVOCATION_FINGERPRINT =
      "cccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccc";
  private static final String POM_FINGERPRINT =
      "dddddddddddddddddddddddddddddddddddddddddddddddddddddddddddddddd";
  private static final String ORDER_FINGERPRINT =
      "eeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeee";

  private static final java.util.concurrent.atomic.AtomicInteger CANONICAL_SEQUENCE =
      new java.util.concurrent.atomic.AtomicInteger();

  private static final java.util.concurrent.atomic.AtomicInteger CONTEXT_SEQUENCE =
      new java.util.concurrent.atomic.AtomicInteger();

  @TempDir Path temp;

  /**
   * Objective mapping: FedRAMP/NIST 800-53 AU-3 and SI-10, SOC 2 CC7.2,
   * and OWASP ASVS V5. Business objective: an absent context digest stays
   * a tolerated legacy state with a byte-stable output contract — the
   * key set of runMetadata is unchanged (contextId first, no new key).
   */
  @Test
  void absentContextDigestLoadsAndKeepsTheRunMetadataKeySetUnchanged()
      throws IOException {
    AnalysisContext context = AnalysisContextLoader.load(
        writeContext(root -> root.remove("contextDigest")));
    assertEquals(null, context.contextDigest());

    JsonNode runMetadata = analyzeAndWrite(context).path("runMetadata");
    assertFalse(runMetadata.has("contextDigest"));
    List<String> keys = new ArrayList<>();
    runMetadata.fieldNames().forEachRemaining(keys::add);
    assertEquals("contextId", keys.get(0));
    assertEquals("framework", keys.get(1));
  }

  /**
   * Objective mapping: FedRAMP/NIST 800-53 AU-3, SOC 2 CC8.1, and OWASP
   * ASVS V11. Business objective: a validated VPE context digest is
   * exposed on the domain and passed through to runMetadata directly
   * after contextId, without the adapter deriving or rewriting it.
   */
  @Test
  void validContextDigestIsExposedAndEmittedAfterContextId() throws IOException {
    AnalysisContext context = AnalysisContextLoader.load(
        writeContext(root -> root.put("contextDigest", DIGEST)));

    assertEquals(DIGEST, context.contextDigest());
    JsonNode runMetadata = analyzeAndWrite(context).path("runMetadata");
    assertEquals(DIGEST, runMetadata.path("contextDigest").asText());
    List<String> keys = new ArrayList<>();
    runMetadata.fieldNames().forEachRemaining(keys::add);
    assertEquals(1, keys.indexOf("contextDigest") - keys.indexOf("contextId"));
  }

  /**
   * Objective mapping: FedRAMP/NIST 800-53 SI-10, SOC 2 CC7.2, and OWASP
   * ASVS V5. Business objective: an explicit JSON null digest is an
   * ambiguous context identity and is rejected, never read as absence.
   */
  @Test
  void nullContextDigestFailsClosed() throws IOException {
    Path context = writeContext(root -> root.putNull("contextDigest"));

    IllegalArgumentException error = assertThrows(
        IllegalArgumentException.class, () -> AnalysisContextLoader.load(context));
    assertTrue(error.getMessage().contains("contextDigest"));
  }

  /**
   * Objective mapping: FedRAMP/NIST 800-53 SI-10, SOC 2 CC7.2, and OWASP
   * ASVS V5. Business objective: a blank digest is not a context
   * identity and fails closed instead of normalizing to absence.
   */
  @Test
  void blankContextDigestFailsClosed() throws IOException {
    Path context = writeContext(root -> root.put("contextDigest", ""));

    IllegalArgumentException error = assertThrows(
        IllegalArgumentException.class, () -> AnalysisContextLoader.load(context));
    assertTrue(error.getMessage().contains("contextDigest"));
  }

  /**
   * Objective mapping: FedRAMP/NIST 800-53 SI-7 and SI-10, SOC 2 CC8.1,
   * and OWASP ASVS V5. Business objective: only a lowercase 64-hex
   * SHA-256 is a verifiable context digest; near misses in length, case,
   * and alphabet are rejected with the explicit fingerprint error.
   */
  @Test
  void malformedContextDigestsFailClosed() throws IOException {
    List<String> malformed = List.of(
        DIGEST.substring(1),
        DIGEST + "f",
        DIGEST.toUpperCase(java.util.Locale.ROOT),
        "not-a-sha256",
        "   ");
    for (String value : malformed) {
      Path context = writeContext(root -> root.put("contextDigest", value));
      IllegalArgumentException error = assertThrows(
          IllegalArgumentException.class,
          () -> AnalysisContextLoader.load(context),
          "digest must be rejected: " + value);
      assertTrue(error.getMessage().contains("contextDigest"));
      if (!value.isBlank()) {
        assertTrue(error.getMessage().contains("SHA-256"));
      }
    }
  }

  /**
   * Objective mapping: FedRAMP/NIST 800-53 CM-3, SOC 2 CC8.1, and OWASP
   * ASVS V14. Business objective: a minimal legacy context that predates
   * every new contract field still loads and its output omits
   * contextDigest — the existing output contract remains compatible.
   */
  @Test
  void legacyMinimalContextLoadsAndOmitsContextDigest() throws IOException {
    AnalysisContext context = AnalysisContextLoader.load(
        writeContext(root -> {
          root.remove("dependencyCoordinateManifest");
          root.remove("contextDigest");
          root.put("dependencyClasspathRequired", false);
          root.putArray("dependencyClasspath").removeAll();
          ObjectNode build = (ObjectNode) root.get("build");
          build.remove("activeMavenProfiles");
          build.remove("mavenProfileActivationSources");
          build.remove("mavenInvocationFingerprint");
          build.remove("effectivePomFingerprint");
          ObjectNode provenance = (ObjectNode) root.get("provenance");
          provenance.remove("dependencyCoordinateFingerprint");
          provenance.remove("dependencyClasspathOrderFingerprint");
        }));

    assertEquals(null, context.contextDigest());
    JsonNode runMetadata = analyzeAndWrite(context).path("runMetadata");
    assertFalse(runMetadata.has("contextDigest"));
    assertFalse(runMetadata.has("dependencyCoordinateManifest"));
  }

  /**
   * Objective mapping: FedRAMP/NIST 800-53 AU-3 and CM-8, SOC 2 CC8.1,
   * and OWASP ASVS V11. Business objective: the committed canonical
   * fixture — every current contract field, including the tolerated-
   * dropped application/fixture.repositoryPath/sourceRevision — loads
   * and binds every loader-read field to the expected domain value.
   * Root fingerprints are lowercase 64-hex as the producer emits them;
   * they are unvalidated passthrough at the wire (Layer05 stores the
   * raw value; no fingerprint regex applies). The contextDigest cell is
   * contract-doc-forward-looking: VPE main cannot yet emit or re-ingest
   * the field (pending VPE PR #18).
   */
  @Test
  void canonicalContractFixtureLoadsAndBindsEveryField() throws IOException {
    AnalysisContext context = AnalysisContextLoader.load(canonicalContext(ignored -> {}));

    assertEquals("canonical-contract-fixture", context.id());
    assertEquals(DIGEST, context.contextDigest());
    assertEquals(MANIFEST_FINGERPRINT,
        context.provenance().dependencyCoordinateFingerprint());
    assertEquals(ORDER_FINGERPRINT,
        context.provenance().dependencyClasspathOrderFingerprint());
    assertEquals(1, context.dependencyCoordinateManifest().entries().size());
    assertEquals(List.of("production"), context.handoff().activeMavenProfiles());
    assertEquals(INVOCATION_FINGERPRINT, context.handoff().mavenInvocationFingerprint());
    assertEquals(POM_FINGERPRINT, context.handoff().effectivePomFingerprint());
    assertEquals("dependency-api",
        context.dependencyCoordinateManifest().entries().get(0).artifactId());
    assertEquals("application-properties", context.frameworkMetadata().get(0).id());
    assertEquals(1, context.dependencyClasspath().size());
    assertEquals(1, context.generatedSourceRoots().size());
    assertEquals(List.of("canonical full-contract fixture"), context.handoff().limitations());
  }

  /**
   * Objective mapping: FedRAMP/NIST 800-53 AU-3, SOC 2 CC8.1, and OWASP
   * ASVS V11. Business objective: the full-contract round trip preserves
   * every loader-read field the writer emits, with the digest directly
   * after contextId.
   */
  @Test
  void canonicalContractFixtureRoundTripsThroughRunMetadata() throws IOException {
    AnalysisContext context = AnalysisContextLoader.load(canonicalContext(ignored -> {}));
    JsonNode runMetadata = analyzeAndWrite(context).path("runMetadata");

    assertEquals("canonical-contract-fixture", runMetadata.path("contextId").asText());
    assertEquals(DIGEST, runMetadata.path("contextDigest").asText());
    assertEquals(MANIFEST_FINGERPRINT,
        runMetadata.path("provenance").path("dependencyCoordinateFingerprint").asText());
    assertEquals(ORDER_FINGERPRINT,
        runMetadata.path("provenance").path("dependencyClasspathOrderFingerprint").asText());
    assertEquals(MANIFEST_FINGERPRINT,
        runMetadata.path("dependencyCoordinateManifest").path("fingerprint").asText());
    assertEquals("production",
        runMetadata.path("handoff").path("activeMavenProfiles").get(0).asText());
    assertEquals("explicit",
        runMetadata.path("handoff").path("mavenProfileActivationSources")
            .path("production").asText());
    assertEquals(INVOCATION_FINGERPRINT,
        runMetadata.path("handoff").path("mavenInvocationFingerprint").asText());
    assertEquals(POM_FINGERPRINT,
        runMetadata.path("handoff").path("effectivePomFingerprint").asText());
    List<String> keys = new ArrayList<>();
    runMetadata.fieldNames().forEachRemaining(keys::add);
    assertEquals(1, keys.indexOf("contextDigest") - keys.indexOf("contextId"));
  }

  /**
   * Objective mapping: FedRAMP/NIST 800-53 SI-10 and SI-7, SOC 2 CC7.2,
   * and OWASP ASVS V5. Business objective: mutating each contract field
   * group in the canonical fixture to an invalid shape fails closed —
   * the full rejection matrix for fingerprints and manifests. Only the
   * digest cells cover new behavior; the rest re-assert existing
   * validation as a fixture-context defense in depth.
   */
  @Test
  void canonicalContractFixtureRejectionsCoverEveryFieldGroup() throws IOException {
    List<Consumer<ObjectNode>> tampering = List.of(
        root -> root.putNull("contextDigest"),
        root -> root.put("contextDigest", "not-a-sha256"),
        root -> ((ObjectNode) root.path("dependencyCoordinateManifest"))
            .put("owner", "untrusted"),
        root -> ((ObjectNode) root.path("dependencyCoordinateManifest"))
            .remove("fingerprint"),
        root -> ((ObjectNode) root.path("build").path("mavenProfileActivationSources"))
            .remove("production"),
        root -> ((ArrayNode) root.path("build").path("activeMavenProfiles")).add("alpha"),
        root -> ((ObjectNode) root.get("provenance"))
            .put("dependencyClasspathOrderFingerprint", "short"));
    for (Consumer<ObjectNode> mutation : tampering) {
      Path context = canonicalContext(mutation);
      assertThrows(IllegalArgumentException.class,
          () -> AnalysisContextLoader.load(context),
          "tampering must be rejected: " + mutation);
    }
  }

  /**
   * Objective mapping: FedRAMP/NIST 800-53 SI-10, SOC 2 CC7.2, and OWASP
   * ASVS V5. Business objective: placeholder substitution must survive
   * JSON-hostile paths (quote, backslash) and stay a single pass — a
   * token-shaped literal inside a substituted value is never re-replaced.
   */
  @Test
  void placeholderSubstitutionKeepsJsonHostilePathsValid() throws IOException {
    try (var stream = getClass().getResourceAsStream(
        "/serialized/analysis-context-canonical.json")) {
      if (stream == null) {
        throw new IllegalStateException("canonical contract fixture is missing");
      }
      ObjectNode root = (ObjectNode) JSON.readTree(stream.readAllBytes());
      String hostile = "adapter\"review\\src@sourceRoot@tail";
      substitutePlaceholders(root, Map.of(
          "@repositoryRoot@", hostile,
          "@sourceRoot@", hostile));

      String document = JSON.writeValueAsString(root);
      JsonNode reparsed = JSON.readTree(document);
      assertEquals(hostile, reparsed.path("repositoryRoot").asText());
      assertEquals(hostile, reparsed.path("fixture").path("repositoryPath").asText());
      assertEquals(hostile, reparsed.path("sourceRoots").get(0).path("path").asText());
      assertTrue(reparsed.path("repositoryRoot").asText().contains("@sourceRoot@"));
    }
  }

  private Path canonicalContext(Consumer<ObjectNode> mutation) throws IOException {
    Path repositoryRoot = temp.resolve("canonical-application");
    Path sourceRoot = repositoryRoot.resolve("src/main/java");
    Path generatedSourceRoot = repositoryRoot.resolve("target/generated-sources");
    Path applicationClasses = repositoryRoot.resolve("target/classes");
    Path dependencyJar = repositoryRoot.resolve("dependency-api-1.0.0-tests.jar");
    Files.createDirectories(sourceRoot);
    Files.createDirectories(generatedSourceRoot);
    Files.createDirectories(applicationClasses);
    if (Files.notExists(dependencyJar)) {
      Files.createFile(dependencyJar);
    }

    try (var stream = getClass().getResourceAsStream(
        "/serialized/analysis-context-canonical.json")) {
      if (stream == null) {
        throw new IllegalStateException("canonical contract fixture is missing");
      }
      ObjectNode root = (ObjectNode) JSON.readTree(stream.readAllBytes());
      substitutePlaceholders(root, Map.of(
          "@repositoryRoot@", repositoryRoot.toString(),
          "@applicationClasses@", applicationClasses.toString(),
          "@sourceRoot@", sourceRoot.toString(),
          "@generatedSourceRoot@", generatedSourceRoot.toString(),
          "@dependencyJar@", dependencyJar.toString()));
      mutation.accept(root);
      Path contextFile = temp.resolve(
          "canonical-context-" + CANONICAL_SEQUENCE.incrementAndGet() + ".json");
      Files.writeString(contextFile, JSON.writeValueAsString(root));
      return contextFile;
    }
  }

  /**
   * CodeRabbit PR-249 disposition: substitute through Jackson node APIs so
   * paths containing JSON-hostile characters are escaped by Jackson itself,
   * never spliced raw into the document text.
   */
  private static void substitutePlaceholders(JsonNode node, Map<String, String> values) {
    if (node.isObject()) {
      ObjectNode object = (ObjectNode) node;
      List<String> names = new ArrayList<>();
      object.fieldNames().forEachRemaining(names::add);
      for (String name : names) {
        JsonNode value = object.get(name);
        if (value.isTextual()) {
          object.put(name, substituteTokens(value.textValue(), values));
        } else {
          substitutePlaceholders(value, values);
        }
      }
    } else if (node.isArray()) {
      ArrayNode array = (ArrayNode) node;
      for (int index = 0; index < array.size(); index++) {
        JsonNode value = array.get(index);
        if (value.isTextual()) {
          array.set(index, JSON.getNodeFactory().textNode(
              substituteTokens(value.textValue(), values)));
        } else {
          substitutePlaceholders(value, values);
        }
      }
    }
  }

  /**
   * Single regex pass, tokens alternated longest-first: the matcher never
   * rescans inserted text, so a token-shaped literal inside a substituted
   * value cannot be re-replaced and a token that prefixes another cannot
   * corrupt the longer one.
   */
  private static String substituteTokens(String value, Map<String, String> values) {
    if (values.isEmpty()) {
      return value;
    }
    List<String> tokens = new ArrayList<>(values.keySet());
    tokens.sort((left, right) -> Integer.compare(right.length(), left.length()));
    Pattern pattern = Pattern.compile(
        tokens.stream().map(Pattern::quote).collect(java.util.stream.Collectors.joining("|")));
    Matcher matcher = pattern.matcher(value);
    StringBuilder result = new StringBuilder();
    while (matcher.find()) {
      matcher.appendReplacement(result,
          Matcher.quoteReplacement(values.get(matcher.group())));
    }
    matcher.appendTail(result);
    return result.toString();
  }

  private JsonNode analyzeAndWrite(AnalysisContext context) throws IOException {
    Path outputFile = temp.resolve("serialized-contract-output.json");
    SemanticCallFactsJsonWriter.write(
        new JavaAnalysisAdapter().analyze(context, AnalysisGraph.empty()), outputFile);
    return JSON.readTree(Files.readString(outputFile));
  }

  private Path writeContext(Consumer<ObjectNode> mutation) throws IOException {
    Path repositoryRoot = temp.resolve("application");
    Path sourceRoot = repositoryRoot.resolve("src/main/java");
    Path applicationClasses = repositoryRoot.resolve("target/classes");
    Path dependencyJar = repositoryRoot.resolve("dependency-api-1.0.0.jar");
    Files.createDirectories(sourceRoot);
    Files.createDirectories(applicationClasses);
    if (Files.notExists(dependencyJar)) {
      Files.createFile(dependencyJar);
    }

    ObjectNode root = JSON.createObjectNode();
    root.put("schemaVersion", "0.1.0");
    root.put("id", "serialized-contract-fixture");
    root.put("fixtureId", "serialized-contract-fixture");
    root.put("framework", "quarkus");
    root.put("frameworkVersion", "3.40.1");
    root.put("javaRelease", 17);
    root.put("repositoryRoot", repositoryRoot.toString());
    root.put("sourceRevision", "test-revision");
    root.put("selectedProfile", "production");
    root.put("analysisScope", "production");
    root.put("applicationClasses", applicationClasses.toString());
    root.put("dependencyClasspathRequired", true);
    root.putArray("dependencyClasspath").add(dependencyJar.toString());
    root.put("contextDigest", DIGEST);

    ObjectNode sourceRootNode = root.putArray("sourceRoots").addObject();
    sourceRootNode.put("declaredPath", "src/main/java");
    sourceRootNode.put("path", sourceRoot.toString());
    sourceRootNode.put("scope", "production");
    sourceRootNode.put("generated", false);
    sourceRootNode.put("included", true);
    sourceRootNode.put("required", true);
    root.putArray("generatedSourceRoots");
    root.putArray("frameworkMetadata");
    root.putArray("limitations");

    ObjectNode build = root.putObject("build");
    build.put("tool", "maven");
    build.putArray("command").add("mvn").add("package");
    build.put("artifact", "target/application.jar");
    build.put("fingerprint", "build-fingerprint");
    build.putArray("activeMavenProfiles").add("production");
    build.putObject("mavenProfileActivationSources").put("production", "explicit");
    build.put("mavenInvocationFingerprint", INVOCATION_FINGERPRINT);
    build.put("effectivePomFingerprint", POM_FINGERPRINT);

    ObjectNode provenance = root.putObject("provenance");
    provenance.put("sourceRepository", "https://example.test/application.git");
    provenance.put("sourceReference", "test-revision");
    provenance.put("sourceRevision", "test-revision");
    provenance.put("sourceFingerprint", "source-fingerprint");
    provenance.put("generatedSourceFingerprint", "generated-fingerprint");
    provenance.put("dependencyFingerprint", "dependency-fingerprint");
    provenance.put("dependencyClasspathOrderFingerprint", ORDER_FINGERPRINT);
    provenance.put("dependencyCoordinateFingerprint", MANIFEST_FINGERPRINT);
    provenance.put("buildFingerprint", "build-fingerprint");
    provenance.put("toolchainFingerprint", "toolchain-fingerprint");
    provenance.put("analyzerFingerprint", "analyzer-fingerprint");
    provenance.put("gitRevision", "test-revision");
    provenance.put("providerRuntime", "test-runtime");
    provenance.put("profileDigest", "profile-digest");
    provenance.put("preparedAt", "2026-01-01T00:00:00Z");
    provenance.putObject("freshness").put("maxAgeSeconds", 86400);

    ObjectNode manifest = root.putObject("dependencyCoordinateManifest");
    manifest.put("schemaVersion", "0.1.0");
    manifest.put("owner", OWNER);
    manifest.put("fingerprint", MANIFEST_FINGERPRINT);
    ObjectNode entry = manifest.putArray("entries").addObject();
    entry.put("classpathEntry", dependencyJar.toString());
    entry.put("groupId", "com.example");
    entry.put("artifactId", "dependency-api");
    entry.put("version", "1.0.0");
    entry.put("fingerprint", ENTRY_FINGERPRINT);

    mutation.accept(root);
    Path contextFile = temp.resolve(
        "analysis-context-" + CONTEXT_SEQUENCE.incrementAndGet() + ".json");
    Files.writeString(contextFile, JSON.writeValueAsString(root));
    return contextFile;
  }
}
