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
  // The recall-run dedup: the shared list (the five
  // private copies could drift when a seventh harness
  // file lands — AGENTS: every HARNESS-listing lane
  // carries ALL SIX; one constant, one edit).
  private static final List<Path> HARNESS =
      CaptureLaneSupport.HARNESS_SOURCES;
  private record Captured(String raw, JsonNode envelope) {}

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

  /** Runs the harness, asserts success, and returns the RAW envelope
   *  file bytes plus their parsed form. */
  private Captured capture(CaptureLaneSupport.Fixture fixture) throws Exception {
    try (CaptureLaneSupport.BootSession session =
        CaptureLaneSupport.compileAndBoot(fixture, temp)) {
      assertEquals(0, session.run.exitCode(), "capture must succeed");
      String raw = Files.readString(session.run.outputFile());
      return new Captured(raw, JSON.readTree(raw));
    }
  }

  // ---------------------------------------------------------------------
  // H1 — the end-to-end happy path.
  // ---------------------------------------------------------------------

  /** H1: one boot, one repository candidates row, one selected binding —
   *  the integration smoke over the landed S2 candidate pass, S3 binding
   *  pass, S4 matcher, and S5 guard surfaces. */
  @Test
  void h1HappyPathEmitsRepositoryCandidateAndSelectedBinding() throws Exception {
    JsonNode envelope = capture(happyPathFixture()).envelope();
    JsonNode repositoryRow = CaptureLaneSupport.candidateRow(envelope, "accountRepository");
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
    CaptureLaneSupport.candidateRow(envelope, "accountService");
    assertEquals(2, envelope.path("candidates").size(),
        "both app beans emit their candidates rows");
    JsonNode binding = CaptureLaneSupport.onlyBinding(envelope);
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
   *  {@code AnalysisContextLoader} — the RAW envelope file bytes (what
   *  the harness wrote) are embedded into a full 0.2.0 context
   *  document, loaded WITHOUT adapter changes, and materialized as
   *  {@code AnalysisContext.FrameworkBindingMetadata}. Embedding the
   *  raw bytes (never a test-side re-serialization) makes the strict
   *  loader MAPPER face the writer's actual escaping and formatting —
   *  a writer regression cannot be laundered by a Jackson round-trip. */
  @Test
  void h12EnvelopeRoundTripsThroughTheContextLoader() throws Exception {
    Captured captured = capture(happyPathFixture());
    Path repositoryRoot = Files.createDirectories(temp.resolve("h12-root"));
    AnalysisContext context = loadContext(captured,
        repositoryRoot, repositoryRoot.resolve("classes"),
        repositoryRoot.resolve("src"));
    AnalysisContext.FrameworkBindingMetadata metadata =
        context.frameworkBindingMetadata();
    assertTrue(captured.raw().contains("\"schemaVersion\": \"0.1.0\""),
        "the WRITER emits the envelope schemaVersion — the loader would"
            + " silently default a missing one, so the writer side is"
            + " pinned on the raw bytes");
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
    assertEquals(captured.envelope().path("resolvedBindings").get(0)
            .path("id").asText(),
        binding.bindingId(),
        "the binding id digest round-trips through the writer's raw bytes"
            + " — the strict loader MAPPER parsed the harness's own"
            + " serialization, not a test-side re-serialization");
    assertEquals(List.of(), binding.qualifiers());
    assertTrue(metadata.proxyTargets().isEmpty(),
        "the S2-frozen envelope carries no proxyTargets rows");
  }

  // ---------------------------------------------------------------------
  // H12b / H12c — the context-document serialization integration.
  // ---------------------------------------------------------------------

  /** H12b: quote and control characters in serialized paths round-trip
   *  through the context document into the loader (receipt: #315
   *  round-12). The PATH assertions pin the single-pass substitution's
   *  {@code quoteReplacement} over backslash-bearing values and the
   *  loader's normalization/containment over the weird names; the
   *  WRITER-side escaping pin is the quote/control-bearing bean name,
   *  which flows through {@code CaptureMain.jsonString}'s named escapes
   *  AND its four-hex-digit unicode arm (the \u0007 BEL beyond
   *  h55b's \n/\t shape) before the strict loader re-parses the raw
   *  bytes. The quote/control directory spellings are legal on the
   *  macOS dev host and the ubuntu-latest CI lane; a Windows port
   *  would reject the file names, not the escaping. */
  @Test
  void h12bContextDocumentEscapesPathsWithQuotes() throws Exception {
    // The recall pass's platform guard: the quote/control directory
    // spellings are illegal on Windows — an unguarded createDirectories
    // would ERROR (not skip), making the environment limitation
    // indistinguishable from an escaping regression.
    org.junit.jupiter.api.Assumptions.assumeFalse(
        System.getProperty("os.name").toLowerCase().contains("win"),
        "quote/control directory spellings are illegal on Windows");
    Path quoteRoot = Files.createDirectories(temp.resolve("we\"ird"));
    Path controlClasses =
        Files.createDirectories(quoteRoot.resolve("con\ntrol"));
    Path quoteSource = Files.createDirectories(quoteRoot.resolve("src"));
    String weirdName = "we\"ird\\line\nTab\tName\u0007end";
    Captured captured = capture(happyPathFixture()
        .bean(weirdName, "demo.Bean", new String[0])
        .sources("package demo;\npublic class Bean {}\n"));
    AnalysisContext context = loadContext(captured,
        quoteRoot, controlClasses, quoteSource);
    assertEquals(quoteRoot, context.repositoryRoot(),
        "the quote-bearing repositoryRoot must round-trip");
    assertEquals(controlClasses, context.applicationClasses(),
        "the control-character-bearing applicationClasses must round-trip");
    assertEquals(quoteSource, context.sourceRoots().get(0).path(),
        "the quote-bearing source root path must round-trip");
    // The recall-4 fix: the former assertEquals(weirdName, ...candidateId())
    // re-checked the filter predicate after orElseThrow — tautological.
    // The round-trip's actual content is the ROW'S PRESENCE plus its
    // shape; assert a different property of the found row.
    org.junit.jupiter.api.Assertions.assertEquals(
        "demo.Bean",
        context.frameworkBindingMetadata().candidates().stream()
            .filter(candidate -> weirdName.equals(candidate.candidateId()))
            .findFirst().orElseThrow().candidateType(),
        "the quote/control-bearing bean name round-trips through the"
            + " envelope's raw bytes into the loader — the writer's"
            + " named escapes and the \\u0007 unicode arm both re-parse"
            + " (the row's TYPE carried alongside the id)");
  }

  /** H12c: token-bearing paths substitute in a SINGLE pass and
   *  round-trip through the loader (receipts: #315 rounds 13 and 20) —
   *  {@code Matcher.appendReplacement} never rescans the replacement, so
   *  a serialized path that ITSELF contains a token literal cannot
   *  corrupt the document. The fixture names its directories after the
   *  OTHER token's literal (@CLS@ nested inside @SRC@), so ANY
   *  sequential-replace order rewrites one of the two paths — the S2
   *  h55c discrimination, now proven at the loader seam. */
  @Test
  void h12cTokenBearingPathRoundTrips() throws Exception {
    Path tokenRoot = Files.createDirectories(temp.resolve("@CLS@"));
    Path tokenClasses = Files.createDirectories(tokenRoot.resolve("@SRC@"));
    Captured captured = capture(happyPathFixture());
    Path contextFile = writeContextDocument(captured.raw(), Map.of(
        "ROOT", jsonPath(temp),
        "CLS", jsonPath(tokenClasses),
        "SRC", jsonPath(tokenRoot)));
    AnalysisContext context = AnalysisContextLoader.load(contextFile);
    assertEquals(tokenClasses, context.applicationClasses(),
        "the @SRC@-nested path must round-trip UN-rewritten — its value"
            + " contains the @SRC@ token literal, which a sequential"
            + " CLS-then-SRC chain would have rewritten");
    assertEquals(tokenRoot, context.sourceRoots().get(0).path(),
        "the @CLS@-named path must round-trip — its value contains the"
            + " @CLS@ token literal, which a sequential SRC-then-CLS"
            + " chain would have rewritten");
    // The recall-5 fix (the h12b pattern's sibling): the former
    // assertEquals re-checked the filter predicate after orElseThrow —
    // tautological; assert the row's TYPE instead.
    assertEquals("demo.AccountRepository",
        context.frameworkBindingMetadata().candidates().stream()
            .filter(candidate -> "accountRepository".equals(candidate.candidateId()))
            .findFirst().orElseThrow().candidateType(),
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
      String rawEnvelope;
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
        rawEnvelope = Files.readString(session.run.outputFile());
      }
      JsonNode envelope = JSON.readTree(rawEnvelope);
      assertFalse(Files.exists(marker),
          "the lazy bean's static initializer must never run during a"
              + " full capture");
      JsonNode lazyRow = CaptureLaneSupport.candidateRow(envelope, "lazyRepository");
      assertEquals("demo.LazyStatic", lazyRow.path("candidateType").asText());
      assertFalse(lazyRow.path("active").asBoolean(),
          "a defined-but-never-requested lazy bean is an inactive"
              + " candidate — still OBSERVED without initialization");
      JsonNode binding = CaptureLaneSupport.onlyBinding(envelope);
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

  /** Embeds the RAW capture envelope bytes into a full 0.2.0 context
   *  document built through the shared single-pass substitution helper
   *  ({@code MavenEvidenceRequests.fillTokens} — the #315 round-13/20
   *  conversion; test-support surface, pinned writer-side by S2's h55c
   *  and loader-side by h12c here) and loads it through the
   *  adapter-side loader. The raw bytes — never a re-serialized tree —
   *  are what the strict loader MAPPER parses. */
  private AnalysisContext loadContext(Captured captured, Path repositoryRoot,
      Path applicationClasses, Path sourceRoot) throws Exception {
    Files.createDirectories(repositoryRoot);
    Files.createDirectories(applicationClasses);
    Files.createDirectories(sourceRoot);
    Path contextFile = writeContextDocument(captured.raw(), Map.of(
        "ROOT", jsonPath(repositoryRoot),
        "CLS", jsonPath(applicationClasses),
        "SRC", jsonPath(sourceRoot)));
    return AnalysisContextLoader.load(contextFile);
  }

  /** The minimal loadable 0.2.0 context document (the legacy
   *  no-coordinates shape; every required root field mirrors
   *  {@code SerializedDependencyCoordinateHandoffTest.writeContext}) with
   *  the capture envelope as {@code frameworkBindingMetadata}. All
   *  variable values — including the RAW envelope and every path — flow
   *  through the single-pass token substitution, never string
   *  concatenation, so the document cells exercise the serialization
   *  contract they pin. */
  private Path writeContextDocument(String rawEnvelope,
      Map<String, String> pathTokens) throws Exception {
    Map<String, String> tokens = new java.util.HashMap<>(pathTokens);
    tokens.put("ENVELOPE", rawEnvelope);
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
          "applicationClasses": @CLS@,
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
