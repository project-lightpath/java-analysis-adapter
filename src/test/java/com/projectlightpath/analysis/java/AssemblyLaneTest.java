package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The S6 assembly lane (issue #376, under #308): the integration seams
 * every lower slice approximated separately — the end-to-end happy path
 * (one boot, one repository candidates row, one selected binding), the
 * envelope/loader round-trip through the adapter-side {@code
 * AnalysisContextLoader} (the envelope must satisfy the loader WITHOUT
 * adapter changes), the context-document serialization integration
 * (quote/control escaping, single-pass token substitution), and the
 * whole-envelope non-initialization guarantee over a full capture.
 *
 * <p>S6 owns ONLY this lane and the #308 close-out documents. No
 * production hunks are expected (issue #376's ownership contract): any
 * integration defect surfaced here routes back to the owning slice
 * (S2 writer, S3 binding pass, S5 guard, adapter loader) as a follow-up
 * with a receipt. The envelope JSON schema is frozen by S2's writer.
 *
 * <p>The harness sources are the SIX files of the landed rebuild
 * (S5 addendum: the partial-observation guard lives in
 * {@code BindingScanner.scan} via {@code FactoryProductRules}, and
 * {@code ContainerSurface.isNullBean} keys on the singleton-cache
 * sentinel — the h89 correction). Read from the SOURCE tree, never the
 * copied target/test-classes tree (AGENTS #231).
 */
class AssemblyLaneTest {

  @TempDir Path temp;

  private static final ObjectMapper JSON = new ObjectMapper();

  /** The six harness files (the landed S5 surface, d8668ee2). */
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

  /** The happy-path application: one repository bean, one service with
   *  an {@code @Autowired} member — the shape every lower slice's cells
   *  approximated separately. */
  private static CaptureLaneSupport.Fixture happyPathFixture() {
    return harnessFixture()
        .bean("accountRepository", "demo.AccountRepository", new String[0])
        .bean("accountService", "demo.AccountService",
            new String[] {"accountRepository"})
        .sources(
            "package demo;\npublic interface AccountRepository {}\n",
            "package demo;\n"
                + "import org.springframework.beans.factory.annotation.Autowired;\n"
                + "public class AccountService {\n"
                + "  @Autowired AccountRepository accountRepository;\n"
                + "}\n")
        .appPackages("demo");
  }

  /** Runs the harness and parses the written envelope; asserts success. */
  private JsonNode capture(CaptureLaneSupport.Fixture fixture) throws Exception {
    try (CaptureLaneSupport.BootSession session =
        CaptureLaneSupport.compileAndBoot(fixture, temp)) {
      assertEquals(0, session.run.exitCode(), "capture must succeed");
      return JSON.readTree(Files.readString(session.run.outputFile()));
    }
  }

  private static JsonNode candidateRow(JsonNode envelope, String id) {
    JsonNode found = null;
    int matches = 0;
    for (JsonNode row : envelope.path("candidates")) {
      if (id.equals(row.path("id").asText())) {
        found = row;
        matches++;
      }
    }
    assertEquals(1, matches, "exactly one candidates row for '" + id + "'");
    return found;
  }

  // ---------------------------------------------------------------------
  // H1 — the end-to-end happy path.
  // ---------------------------------------------------------------------

  /** H1: one boot, one repository candidates row, one selected binding —
   *  the integration smoke over the landed S2 candidate pass, S3 binding
   *  pass, S4 matcher, and S5 guard surfaces. */
  @Test
  void h1HappyPathEmitsRepositoryCandidateAndSelectedBinding() throws Exception {
    JsonNode envelope = capture(happyPathFixture());
    JsonNode repositoryRow = candidateRow(envelope, "accountRepository");
    assertEquals("demo.AccountRepository",
        repositoryRow.path("candidateType").asText(),
        "the repository bean's candidates row carries the interface identity");
    assertEquals("component", repositoryRow.path("kind").asText());
    assertTrue(repositoryRow.path("active").asBoolean(),
        "an instantiated singleton repository is an active candidate");
    assertTrue(repositoryRow.path("primary").isBoolean(),
        "the primary flag is always serialized");
    // The service bean's own row exists too — the happy path's candidate
    // surface is both app beans; the REPOSITORY row is the join target.
    candidateRow(envelope, "accountService");
    assertEquals(2, envelope.path("candidates").size(),
        "both app beans emit their candidates rows");
    JsonNode binding = onlyBinding(envelope);
    assertEquals("demo.AccountService",
        binding.path("injectionOwner").asText());
    assertEquals("accountRepository", binding.path("injectionMember").asText());
    assertEquals("demo.AccountRepository",
        binding.path("injectionType").asText());
    assertEquals("accountRepository", binding.path("candidateId").asText(),
        "the selected binding joins the repository candidates row by id");
    assertTrue(binding.path("selected").asBoolean());
    assertTrue(binding.path("active").asBoolean());
    assertEquals("runtime-observed container binding",
        binding.path("selectionReason").asText());
    assertFalse(binding.path("id").asText().isBlank(),
        "the binding id digest is present");
  }

  // ---------------------------------------------------------------------
  // H12 — the envelope/loader seam.
  // ---------------------------------------------------------------------

  /** H12: the capture envelope round-trips through the adapter-side
   *  {@code AnalysisContextLoader} — embedded VERBATIM (the file bytes
   *  the harness wrote) into a full 0.2.0 context document, loaded
   *  WITHOUT adapter changes, and materialized as
   *  {@code AnalysisContext.FrameworkBindingMetadata}. */
  @Test
  void h12EnvelopeRoundTripsThroughTheContextLoader() throws Exception {
    JsonNode envelope = capture(happyPathFixture());
    Path repositoryRoot = Files.createDirectories(temp.resolve("h12-root"));
    AnalysisContext context = loadContext(envelope,
        repositoryRoot, repositoryRoot.resolve("classes"),
        repositoryRoot.resolve("src"));
    AnalysisContext.FrameworkBindingMetadata metadata =
        context.frameworkBindingMetadata();
    assertEquals("0.1.0", metadata.schemaVersion(),
        "the bare envelope's schemaVersion is the loader's accepted value");
    assertEquals(2, metadata.candidates().size());
    AnalysisContext.BindingCandidateMetadata repository =
        metadata.candidates().stream()
            .filter(candidate -> "accountRepository".equals(candidate.candidateId()))
            .findFirst().orElseThrow();
    assertEquals("demo.AccountRepository", repository.candidateType());
    assertEquals("component", repository.kind());
    assertEquals(Boolean.TRUE, repository.active());
    assertEquals(List.of(), repository.contracts(),
        "envelope-omitted optional arrays load as empty, never null");
    assertEquals(List.of(), repository.qualifiers());
    AnalysisContext.BindingCandidateMetadata service =
        metadata.candidates().stream()
            .filter(candidate -> "accountService".equals(candidate.candidateId()))
            .findFirst().orElseThrow();
    assertEquals("demo.AccountService", service.candidateType());
    assertEquals(1, metadata.resolvedBindings().size());
    AnalysisContext.ResolvedBindingMetadata binding =
        metadata.resolvedBindings().get(0);
    assertEquals("demo.AccountService", binding.injectionOwner());
    assertEquals("accountRepository", binding.injectionMember());
    assertEquals("demo.AccountRepository", binding.injectionType());
    assertEquals("accountRepository", binding.candidateId());
    assertEquals(Boolean.TRUE, binding.selected());
    assertEquals(Boolean.TRUE, binding.active());
    assertEquals("runtime-observed container binding",
        binding.selectionReason());
    assertEquals(envelope.path("resolvedBindings").get(0).path("id").asText(),
        binding.bindingId(),
        "the binding id digest round-trips VERBATIM — the writer/loader"
            + " contract, not a Jackson-to-Jackson tautology");
    assertEquals(List.of(), binding.qualifiers());
    assertTrue(metadata.proxyTargets().isEmpty(),
        "the S2-frozen envelope carries no proxyTargets rows");
  }

  // ---------------------------------------------------------------------
  // H12b / H12c — the context-document serialization integration.
  // ---------------------------------------------------------------------

  /** H12b: quote and control characters in serialized paths round-trip
   *  through the context document into the loader (receipt: #315
   *  round-12; the writer-side pin is S2's h55b — this cell re-pins the
   *  escaping from the document/loader side, the bot's Windows-path
   *  citation shape). */
  @Test
  void h12bContextDocumentEscapesPathsWithQuotes() throws Exception {
    Path quoteRoot = Files.createDirectories(temp.resolve("we\"ird"));
    Path controlClasses =
        Files.createDirectories(quoteRoot.resolve("con\ntrol"));
    Path quoteSource = Files.createDirectories(quoteRoot.resolve("src"));
    String weirdName = "we\"ird\\line\nTab\tName";
    JsonNode envelope = capture(happyPathFixture()
        .bean(weirdName, "demo.Bean", new String[0])
        .sources("package demo;\npublic class Bean {}\n"));
    AnalysisContext context = loadContext(envelope,
        quoteRoot, controlClasses, quoteSource);
    assertEquals(quoteRoot, context.repositoryRoot(),
        "the quote-bearing repositoryRoot must round-trip");
    assertEquals(controlClasses, context.applicationClasses(),
        "the control-character-bearing applicationClasses must round-trip");
    assertEquals(quoteSource, context.sourceRoots().get(0).path(),
        "the quote-bearing source root path must round-trip");
    assertEquals(weirdName,
        context.frameworkBindingMetadata().candidates().stream()
            .filter(candidate -> weirdName.equals(candidate.candidateId()))
            .findFirst().orElseThrow().candidateId(),
        "a quote/control-bearing bean name round-trips through the"
            + " envelope into the loader");
  }

  /** H12c: token-bearing paths substitute in a SINGLE pass and
   *  round-trip through the loader (receipts: #315 rounds 13 and 20) —
   *  {@code Matcher.appendReplacement} never rescans the replacement, so
   *  a serialized path that ITSELF contains a token literal cannot
   *  corrupt the document. S2's h55c pinned the writer side; this cell
   *  re-pins it from the loader/document side. */
  @Test
  void h12cTokenBearingPathRoundTrips() throws Exception {
    Path tokenRoot = Files.createDirectories(temp.resolve("@CLS@"));
    Path tokenClasses = Files.createDirectories(tokenRoot.resolve("@SRC@"));
    JsonNode envelope = capture(happyPathFixture());
    Path contextFile = writeContextDocument(envelope, Map.of(
        "ROOT", jsonPath(temp),
        "CLASSES", jsonPath(tokenRoot),
        "SRC", jsonPath(tokenClasses)));
    AnalysisContext context = AnalysisContextLoader.load(contextFile);
    assertEquals(tokenRoot, context.applicationClasses(),
        "the @CLS@-named path must round-trip UN-rewritten");
    assertEquals(tokenClasses, context.sourceRoots().get(0).path(),
        "the nested @SRC@ path must round-trip — a sequential .replace"
            + " chain would have rewritten one of them");
    assertEquals("accountRepository",
        context.frameworkBindingMetadata().candidates().stream()
            .filter(candidate -> "accountRepository".equals(candidate.candidateId()))
            .findFirst().orElseThrow().candidateId(),
        "the embedded capture envelope round-trips alongside the"
            + " token-bearing paths");
  }

  // ---------------------------------------------------------------------
  // H41 — the whole-envelope non-initialization guarantee.
  // ---------------------------------------------------------------------

  /** H41: over a FULL capture (both passes — the candidates loop AND the
   *  binding pass with the S5 partial-observation guard consult), every
   *  type lookup stays non-initializing, no getBean is ever issued, and
   *  a lazy bean's static initializer never runs — while the envelope
   *  still carries both the lazy (inactive) candidate row and the
   *  selected binding. */
  @Test
  void h41TypeLookupsNeverInitialize() throws Exception {
    Path marker = temp.resolve("h41-marker");
    Files.deleteIfExists(marker);
    System.setProperty("h41.marker", marker.toString());
    try {
      JsonNode envelope;
      try (CaptureLaneSupport.BootSession session =
          CaptureLaneSupport.compileAndBoot(happyPathFixture()
              .notInstantiated("lazyRepository", "demo.LazyStatic")
              .sources(
                  "package demo;\n"
                      + "public class LazyStatic {\n"
                      + "  static {\n"
                      + "    try {\n"
                      + "      java.nio.file.Files.write(\n"
                      + "          java.nio.file.Paths.get("
                      + "System.getProperty(\"h41.marker\")),\n"
                      + "          new byte[0]);\n"
                      + "    } catch (Exception e) {}\n"
                      + "  }\n"
                      + "}\n"), temp)) {
        assertEquals(0, session.run.exitCode(), "capture must succeed");
        assertFalse(session.run.typeLookupInitialized(),
            "NO pass may use the initializing one-arg type lookup");
        assertEquals(0, session.run.getBeanCalls(),
            "NO pass may call getBean — the whole-envelope guarantee");
        envelope = JSON.readTree(Files.readString(session.run.outputFile()));
      }
      assertFalse(Files.exists(marker),
          "the lazy bean's static initializer must never run during a"
              + " full capture");
      JsonNode lazyRow = candidateRow(envelope, "lazyRepository");
      assertEquals("demo.LazyStatic", lazyRow.path("candidateType").asText());
      assertFalse(lazyRow.path("active").asBoolean(),
          "a defined-but-never-requested lazy bean is an inactive"
              + " candidate — still OBSERVED without initialization");
      JsonNode binding = onlyBinding(envelope);
      assertEquals("accountRepository", binding.path("candidateId").asText(),
          "the selected binding is emitted over the same non-initializing"
              + " capture");
    } finally {
      System.clearProperty("h41.marker");
      Files.deleteIfExists(marker);
    }
  }

  // ---------------------------------------------------------------------
  // Lane helpers.
  // ---------------------------------------------------------------------

  private static JsonNode onlyBinding(JsonNode envelope) {
    assertEquals(1, envelope.path("resolvedBindings").size(),
        "exactly one binding row expected");
    return envelope.path("resolvedBindings").get(0);
  }

  /** Embeds the VERBATIM capture envelope into a full 0.2.0 context
   *  document built through the REAL single-pass substitution helper
   *  ({@code MavenEvidenceRequests.fillTokens} — the #315 round-13
   *  receipt's production-side contract, pinned by S2's h55c) and loads
   *  it through the adapter-side loader. */
  private AnalysisContext loadContext(JsonNode envelope, Path repositoryRoot,
      Path applicationClasses, Path sourceRoot) throws Exception {
    Files.createDirectories(repositoryRoot);
    Files.createDirectories(applicationClasses);
    Files.createDirectories(sourceRoot);
    Path contextFile = writeContextDocument(envelope, Map.of(
        "ROOT", jsonPath(repositoryRoot),
        "CLASSES", jsonPath(applicationClasses),
        "SRC", jsonPath(sourceRoot)));
    return AnalysisContextLoader.load(contextFile);
  }

  /** The minimal loadable 0.2.0 context document (the legacy
   *  no-coordinates shape; every required root field mirrors
   *  {@code SerializedDependencyCoordinateHandoffTest.writeContext}) with
   *  the capture envelope as {@code frameworkBindingMetadata}. All
   *  variable values — including the ENVELOPE and every path — flow
   *  through the single-pass token substitution, never string
   *  concatenation, so the document cells exercise the serialization
   *  contract they pin. */
  private Path writeContextDocument(JsonNode envelope,
      Map<String, String> pathTokens) throws Exception {
    Map<String, String> tokens = new java.util.HashMap<>(pathTokens);
    tokens.put("ENVELOPE", JSON.writeValueAsString(envelope));
    String document = MavenEvidenceRequests.fillTokens("""
        {
          "schemaVersion": "0.2.0",
          "contextDigest": "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
          "id": "assembly-lane-fixture",
          "fixtureId": "assembly-lane-fixture",
          "framework": "spring-boot",
          "frameworkVersion": "2.7.0",
          "javaRelease": 17,
          "repositoryRoot": @ROOT@,
          "sourceRevision": "test-revision",
          "selectedProfile": "production",
          "analysisScope": "production",
          "applicationClasses": @CLASSES@,
          "dependencyClasspathRequired": false,
          "dependencyClasspath": [],
          "sourceRoots": [{
            "declaredPath": "src/main/java",
            "path": @SRC@,
            "scope": "production",
            "generated": false,
            "included": true,
            "required": true
          }],
          "frameworkBindingMetadata": @ENVELOPE@,
          "build": {
            "tool": "maven",
            "command": ["mvn", "package"],
            "artifact": "target/application.jar",
            "fingerprint": "build-fingerprint"
          },
          "provenance": {
            "sourceRepository": "https://example.test/application.git",
            "sourceReference": "test-revision",
            "sourceRevision": "test-revision",
            "sourceFingerprint": "source-fingerprint",
            "generatedSourceFingerprint": "generated-fingerprint",
            "dependencyFingerprint": "dependency-fingerprint",
            "buildFingerprint": "build-fingerprint",
            "toolchainFingerprint": "toolchain-fingerprint",
            "analyzerFingerprint": "analyzer-fingerprint",
            "gitRevision": "test-revision",
            "providerRuntime": "test-runtime",
            "profileDigest": "profile-digest",
            "preparedAt": "2026-01-01T00:00:00Z",
            "freshness": {"maxAgeSeconds": 86400}
          },
          "limitations": []
        }
        """, tokens);
    Path contextFile = temp.resolve("analysis-context-"
        + java.util.UUID.randomUUID() + ".json");
    Files.writeString(contextFile, document);
    return contextFile;
  }

  /** Serializes a path as a complete JSON string via Jackson. */
  private static String jsonPath(Path path) {
    try {
      return JSON.writeValueAsString(path.toString());
    } catch (java.io.IOException serializationFailure) {
      throw new IllegalStateException(serializationFailure);
    }
  }
}
