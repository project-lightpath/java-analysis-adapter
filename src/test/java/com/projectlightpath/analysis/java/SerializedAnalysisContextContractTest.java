package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
 * handoff (#245, extended for the strict 0.2.0 migration in #254): the
 * 0.2.0 schema pins, the REQUIRED {@code contextDigest} (validated,
 * exposed on the model, NEVER re-emitted), the order-fingerprint
 * coupling, and the 0.2.0 manifest row identities. The canonical
 * full-contract fixture and round trip live alongside these cells
 * (see PLAN-245.md, extension sections E1–E5).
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

  @TempDir Path temp;

  /**
   * Objective mapping: FedRAMP/NIST 800-53 AU-3 and CM-8, SOC 2 CC8.1,
   * and OWASP ASVS V11 (evidence integrity and traceability). Business
   * objective: the canonical 0.2.0 fixture — every current contract
   * field, both manifest row identities (in-root without row
   * fingerprint, external with), and the required contextDigest — binds
   * every loader-read field to the expected domain value; the empty
   * classifier is normalized to absence (0.2.0 wire tolerance).
   */
  @Test
  void canonicalContractFixtureLoadsAndBindsEveryField() throws IOException {
    AnalysisContext context = AnalysisContextLoader.load(canonicalContext(ignored -> {}));

    assertEquals("canonical-contract-fixture", context.id());
    assertEquals(DIGEST, context.contextDigest());
    assertEquals("0.2.0", context.handoff().schemaVersion());
    assertEquals(MANIFEST_FINGERPRINT,
        context.provenance().dependencyCoordinateFingerprint());
    assertEquals(ORDER_FINGERPRINT,
        context.provenance().dependencyClasspathOrderFingerprint());
    assertEquals(2, context.dependencyClasspath().size());
    assertEquals(2, context.dependencyCoordinateManifest().entries().size());
    assertEquals("dependency-api",
        context.dependencyCoordinateManifest().entries().get(0).artifactId());
    assertEquals(null,
        context.dependencyCoordinateManifest().entries().get(0).classifier());
    assertEquals(ENTRY_FINGERPRINT,
        context.dependencyCoordinateManifest().entries().get(1).fingerprint());
    assertEquals(List.of("production"), context.handoff().activeMavenProfiles());
    assertEquals(INVOCATION_FINGERPRINT, context.handoff().mavenInvocationFingerprint());
    assertEquals(POM_FINGERPRINT, context.handoff().effectivePomFingerprint());
    assertEquals("application-properties", context.frameworkMetadata().get(0).id());
    assertEquals(1, context.generatedSourceRoots().size());
    assertEquals(List.of("canonical full-contract fixture"), context.handoff().limitations());
  }

  /**
   * Objective mapping: FedRAMP/NIST 800-53 SI-10 and AU-10, SOC 2
   * CC7.2, and OWASP ASVS V5 (input validation and designated-producer
   * authority). Business objective: strict schema reconciliation — only
   * the authoritative 0.2.0 context and manifest versions load; the
   * superseded 0.1.0 and unknown versions fail closed explicitly, and
   * the schema error takes precedence over digest checks.
   */
  @Test
  void legacyAndUnknownSchemaVersionsFailClosedStrictly() throws IOException {
    Path legacyContext = writeContext(
        root -> root.put("schemaVersion", "0.1.0"));
    IllegalArgumentException schemaError = assertThrows(
        IllegalArgumentException.class, () -> AnalysisContextLoader.load(legacyContext));
    assertTrue(schemaError.getMessage().contains("unsupported AnalysisContext schemaVersion"));
    assertFalse(schemaError.getMessage().contains("contextDigest"));

    Path legacyManifest = writeContext(root ->
        ((ObjectNode) root.path("dependencyCoordinateManifest"))
            .put("schemaVersion", "0.1.0"));
    IllegalArgumentException manifestError = assertThrows(
        IllegalArgumentException.class, () -> AnalysisContextLoader.load(legacyManifest));
    assertTrue(
        manifestError.getMessage().contains("dependency coordinate manifest schemaVersion"));

    Path unknownManifest = writeContext(root ->
        ((ObjectNode) root.path("dependencyCoordinateManifest"))
            .put("schemaVersion", "9.9.9"));
    assertThrows(IllegalArgumentException.class,
        () -> AnalysisContextLoader.load(unknownManifest));
  }

  /**
   * Objective mapping: FedRAMP/NIST 800-53 SI-10, SOC 2 CC7.2, and
   * OWASP ASVS V5. Business objective: contextDigest is REQUIRED on the
   * serialized VPE handoff (mirroring the producer's
   * `context_digest_missing`) — absence is rejected explicitly, never
   * read as a legacy state.
   */
  @Test
  void absentContextDigestIsRejected() throws IOException {
    Path context = writeContext(root -> root.remove("contextDigest"));

    IllegalArgumentException error = assertThrows(
        IllegalArgumentException.class, () -> AnalysisContextLoader.load(context));
    assertEquals("contextDigest is required", error.getMessage());
  }

  /**
   * Objective mapping: FedRAMP/NIST 800-53 SI-7 and SI-10, SOC 2
   * CC7.2, and OWASP ASVS V5. Business objective: an explicit null,
   * blank, or malformed contextDigest is an ambiguous or unverifiable
   * context identity and fails closed with the fingerprint error.
   */
  @Test
  void malformedContextDigestsFailClosed() throws IOException {
    List<String> malformed = List.of(DIGEST.substring(1), DIGEST + "f",
        DIGEST.toUpperCase(java.util.Locale.ROOT), "not-a-sha256", "   ");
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

    Path nullDigest = writeContext(root -> root.putNull("contextDigest"));
    IllegalArgumentException nullError = assertThrows(
        IllegalArgumentException.class, () -> AnalysisContextLoader.load(nullDigest));
    assertTrue(nullError.getMessage().contains("contextDigest"));
    assertFalse(nullError.getMessage().contains("required"));
  }

  /**
   * Objective mapping: FedRAMP/NIST 800-53 AU-3 and SI-10, SOC 2
   * CC8.1, and OWASP ASVS V11. Business objective: the validated
   * VPE-computed digest is exposed on the domain but NEVER re-emitted
   * — the facts output keeps its pre-digest contract (no
   * runMetadata.contextDigest key; contextId first) and mirrors only
   * the reviewed passthrough surfaces. VPE keys GraphEvidenceReport by
   * the digest it computed; the adapter output keeps keying by
   * context.id().
   */
  @Test
  void roundTripNeverReEmitsTheContextDigest() throws IOException {
    AnalysisContext context = AnalysisContextLoader.load(canonicalContext(ignored -> {}));
    assertEquals(DIGEST, context.contextDigest());

    JsonNode runMetadata = analyzeAndWrite(context).path("runMetadata");
    assertFalse(runMetadata.has("contextDigest"));
    List<String> keys = new ArrayList<>();
    runMetadata.fieldNames().forEachRemaining(keys::add);
    assertEquals("contextId", keys.get(0));
    assertEquals("0.2.0", runMetadata.path("handoff").path("schemaVersion").asText());
    assertEquals("0.2.0",
        runMetadata.path("dependencyCoordinateManifest").path("schemaVersion").asText());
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
  }

  /**
   * Objective mapping: FedRAMP/NIST 800-53 SI-7 and CM-8, SOC 2 CC8.1,
   * and OWASP ASVS V5. Business objective: the classpath-order
   * fingerprint coupling mirrors the producer — required when the
   * classpath is non-empty under a manifest, forbidden when the
   * classpath is empty, absent for loaded legacy-free contexts.
   */
  @Test
  void orderFingerprintCouplingMirrorsTheProducer() throws IOException {
    Path missingOrder = writeContext(root ->
        ((ObjectNode) root.get("provenance")).remove("dependencyClasspathOrderFingerprint"));
    IllegalArgumentException missingError = assertThrows(
        IllegalArgumentException.class, () -> AnalysisContextLoader.load(missingOrder));
    assertTrue(missingError.getMessage().contains("dependencyClasspathOrderFingerprint"));

    Path orphanOrder = minimizeContext(root -> {});
    IllegalArgumentException orphanError = assertThrows(
        IllegalArgumentException.class, () -> AnalysisContextLoader.load(orphanOrder));
    assertTrue(orphanError.getMessage().contains("dependencyClasspathOrderFingerprint"));

    Path presentOrderEmptyManifest = writeContext(root -> {
      ObjectNode manifest = (ObjectNode) root.get("dependencyCoordinateManifest");
      ((ArrayNode) manifest.get("entries")).removeAll();
      manifest.remove("fingerprint");
      ((ObjectNode) root.get("provenance")).remove("dependencyCoordinateFingerprint");
      root.put("dependencyClasspathRequired", false);
      root.putArray("dependencyClasspath").removeAll();
    });
    IllegalArgumentException emptyError = assertThrows(
        IllegalArgumentException.class,
        () -> AnalysisContextLoader.load(presentOrderEmptyManifest));
    assertTrue(emptyError.getMessage().contains("dependencyClasspathOrderFingerprint"));

    Path legacyFree = minimizeContext(root ->
        ((ObjectNode) root.get("provenance")).remove("dependencyClasspathOrderFingerprint"));
    assertNotNull(AnalysisContextLoader.load(legacyFree).contextDigest());
  }

  /**
   * Objective mapping: FedRAMP/NIST 800-53 SI-10 and CM-8, SOC 2
   * CC7.2, and OWASP ASVS V5. Business objective: manifest rows carry
   * the producer's identity rules — classpathEntry must be absolute in
   * the JSON (no silent repositoryRoot resolution), and a row outside
   * the repository root requires its own artifact row fingerprint.
   */
  @Test
  void manifestRowIdentityRulesAreStrict() throws IOException {
    // AGENTS boundary probes: single-character relative, degenerate
    // shapes, and the exact absolute/relative boundary (the same path
    // minus its leading slash — a prefix-overlap variant of absolute).
    List<String> relativeForms = List.of(
        "relative.jar",
        "j",
        "",
        ".",
        "./dependency.jar",
        repositoryRoot().resolve("dependency-api-1.0.0.jar").toString().substring(1));
    for (String value : relativeForms) {
      Path relativeRow = writeContext(root ->
          ((ObjectNode) root.path("dependencyCoordinateManifest").path("entries").get(0))
              .put("classpathEntry", value));
      IllegalArgumentException relativeError = assertThrows(
          IllegalArgumentException.class, () -> AnalysisContextLoader.load(relativeRow),
          "relative row must be rejected: " + value);
      // The empty form fails one rule earlier (nonblank required-text);
      // every other relative form reaches the absolute-requirement rule.
      String expected = value.isEmpty() ? "must be a nonblank string" : "absolute";
      assertTrue(relativeError.getMessage().contains(expected),
          "unexpected message: " + relativeError.getMessage());
    }

    Path externalJar = temp.resolve("canonical-external-1.0.0.jar");
    Files.createFile(externalJar);
    Path externalNoFingerprint = writeContext(root -> {
      ObjectNode entry = (ObjectNode) root.path("dependencyCoordinateManifest")
          .path("entries").get(0);
      entry.put("classpathEntry", externalJar.toString());
      entry.remove("fingerprint");
      ((ArrayNode) root.get("dependencyClasspath")).set(0,
          JSON.getNodeFactory().textNode(externalJar.toString()));
    });
    IllegalArgumentException externalError = assertThrows(
        IllegalArgumentException.class, () -> AnalysisContextLoader.load(externalNoFingerprint));
    assertTrue(externalError.getMessage().contains("row fingerprint"));

    // Prefix-overlap probe: an entry under a directory whose name merely
    // EXTENDS the repository root's last component must stay EXTERNAL —
    // component-based containment, never a raw string prefix match.
    Path overlapRoot = temp.resolve("application-extension");
    Files.createDirectories(overlapRoot);
    Path overlapJar = overlapRoot.resolve("dependency-api-1.0.0.jar");
    Files.createFile(overlapJar);
    Path overlapEntry = writeContext(root -> {
      ObjectNode entry = (ObjectNode) root.path("dependencyCoordinateManifest")
          .path("entries").get(0);
      entry.put("classpathEntry", overlapJar.toString());
      entry.remove("fingerprint");
      ((ArrayNode) root.get("dependencyClasspath")).set(0,
          JSON.getNodeFactory().textNode(overlapJar.toString()));
    });
    IllegalArgumentException overlapError = assertThrows(
        IllegalArgumentException.class, () -> AnalysisContextLoader.load(overlapEntry));
    assertTrue(overlapError.getMessage().contains("row fingerprint"));
  }

  private Path repositoryRoot() {
    return temp.resolve("application");
  }

  /**
   * Objective mapping: FedRAMP/NIST 800-53 SI-10 and SI-7, SOC 2
   * CC7.2, and OWASP ASVS V5. Business objective: every tampering
   * variant of the serialized contract still fails closed on its
   * ORIGINAL rule — digest null, untrusted manifest owner, missing
   * manifest fingerprint, incomplete or unsorted replay metadata,
   * short fingerprints, and coordinate-manifest fingerprint mismatch.
   */
  @Test
  void serialContractTamperingFailsClosedOnItsOriginalRules() throws IOException {
    assertRejected("contextDigest must not be null",
        root -> root.putNull("contextDigest"));
    assertRejected("unsupported dependency coordinate manifest owner",
        root -> ((ObjectNode) root.path("dependencyCoordinateManifest"))
            .put("owner", "untrusted"));
    assertRejected("manifest fingerprint must be",
        root -> ((ObjectNode) root.path("dependencyCoordinateManifest"))
            .remove("fingerprint"));
    assertRejected("must cover activeMavenProfiles exactly",
        root -> ((ObjectNode) root.path("build").path("mavenProfileActivationSources"))
            .remove("production"));
    assertRejected("must be sorted and unique",
        root -> ((ArrayNode) root.path("build").path("activeMavenProfiles")).add("alpha"));
    assertRejected("SHA-256",
        root -> ((ObjectNode) root.get("provenance"))
            .put("dependencyClasspathOrderFingerprint", "short"));
    assertRejected("does not match",
        root -> ((ObjectNode) root.get("provenance"))
            .put("dependencyCoordinateFingerprint",
                "ffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffff"));
  }

  /**
   * Objective mapping: FedRAMP/NIST 800-53 SI-10 and CM-8, SOC 2 CC7.2,
   * and OWASP ASVS V5/V14. Business objective: the path-only classpath
   * tolerance is closed — a serialized context with a non-empty
   * dependency classpath must carry a coordinate manifest that covers
   * it, so dependency facts can never exist without coordinate
   * evidence. Mirrors VPE validateAbsentManifest; the error names the
   * producer fix.
   */
  @Test
  void pathOnlyClasspathIsRejectedWithAReprepareMessage() throws IOException {
    Path context = pathOnlyContext(ignored -> {});
    IllegalArgumentException error = assertThrows(
        IllegalArgumentException.class, () -> AnalysisContextLoader.load(context));
    assertTrue(error.getMessage().contains(
        "non-empty dependencyClasspath requires dependencyCoordinateManifest"));
    assertTrue(error.getMessage().contains("re-prepare"));
  }

  /**
   * Objective mapping: FedRAMP/NIST 800-53 SI-10, SOC 2 CC7.2, and
   * OWASP ASVS V5/V10. Business objective: wildcard classpath entries
   * are rejected on the serialized wire with and without a manifest
   * (VPE 0.2.0 rejects wildcard entries outright) — the rejection
   * names the wildcard, never a misleading "unavailable".
   */
  @Test
  void wildcardClasspathEntriesAreRejectedOnTheSerializedWire() throws IOException {
    Path wildcardDirectory = temp.resolve("application/dependency");
    Files.createDirectories(wildcardDirectory);
    Files.createFile(wildcardDirectory.resolve("dummy.jar"));
    // The bare-asterisk filename is the ONE wildcard shape the loader
    // accepts today (validWildcard: filename "*", not "*.jar") — this is
    // the shape W2 must newly reject.
    String wildcard = wildcardDirectory.toString() + "/*";

    Path withoutManifest = pathOnlyContext(root ->
        ((ArrayNode) root.get("dependencyClasspath")).set(0,
            JSON.getNodeFactory().textNode(wildcard)));
    IllegalArgumentException wildcardError = assertThrows(
        IllegalArgumentException.class, () -> AnalysisContextLoader.load(withoutManifest));
    assertTrue(wildcardError.getMessage().contains("invalid wildcard"));

    Path withManifest = writeContext(root ->
        ((ArrayNode) root.get("dependencyClasspath")).set(0,
            JSON.getNodeFactory().textNode(wildcard)));
    IllegalArgumentException manifestError = assertThrows(
        IllegalArgumentException.class, () -> AnalysisContextLoader.load(withManifest));
    assertTrue(manifestError.getMessage().contains("invalid wildcard"));
  }

  /**
   * Objective mapping: FedRAMP/NIST 800-53 CM-3 and SI-10, SOC 2 CC8.1,
   * and OWASP ASVS V14. Business objective: a coordinate manifest is
   * Maven replay evidence — it requires a Maven build tool even when
   * the replay metadata is incomplete (the tool rule fires first), and
   * non-Maven build evidence cannot carry replay metadata at all. These
   * cells are Java-side over-strictness vs upstream, sanctioned by
   * issue #256 and recorded in RESOLUTION-256.
   */
  @Test
  void manifestRequiresAMavenBuildToolBeforeReplayCompleteness() throws IOException {
    Path gradleWithReplay = writeContext(root ->
        ((ObjectNode) root.get("build")).put("tool", "gradle"));
    IllegalArgumentException replayError = assertThrows(
        IllegalArgumentException.class, () -> AnalysisContextLoader.load(gradleWithReplay));
    assertTrue(replayError.getMessage().contains(
        "non-Maven build evidence cannot carry Maven replay metadata"));

    Path gradleWithoutReplay = writeContext(root -> {
      ObjectNode build = (ObjectNode) root.get("build");
      build.put("tool", "gradle");
      build.remove("activeMavenProfiles");
      build.remove("mavenProfileActivationSources");
      build.remove("mavenInvocationFingerprint");
      build.remove("effectivePomFingerprint");
    });
    IllegalArgumentException toolError = assertThrows(
        IllegalArgumentException.class, () -> AnalysisContextLoader.load(gradleWithoutReplay));
    assertTrue(toolError.getMessage().contains(
        "dependency coordinate manifest requires a Maven build tool"));

    Path emptyManifestGradle = writeContext(root -> {
      ObjectNode manifest = (ObjectNode) root.get("dependencyCoordinateManifest");
      ((ArrayNode) manifest.get("entries")).removeAll();
      manifest.remove("fingerprint");
      ((ObjectNode) root.get("provenance")).remove("dependencyCoordinateFingerprint");
      root.put("dependencyClasspathRequired", false);
      root.putArray("dependencyClasspath").removeAll();
      ObjectNode emptyBuild = (ObjectNode) root.get("build");
      emptyBuild.put("tool", "gradle");
      emptyBuild.remove("activeMavenProfiles");
      emptyBuild.remove("mavenProfileActivationSources");
      emptyBuild.remove("mavenInvocationFingerprint");
      emptyBuild.remove("effectivePomFingerprint");
    });
    IllegalArgumentException presentEmptyError = assertThrows(
        IllegalArgumentException.class, () -> AnalysisContextLoader.load(emptyManifestGradle));
    assertTrue(presentEmptyError.getMessage().contains(
        "dependency coordinate manifest requires a Maven build tool"));
  }

  /**
   * Objective mapping: FedRAMP/NIST 800-53 AU-3 and SI-10, SOC 2 CC7.2,
   * and OWASP ASVS V5. Business objective: the top-level sourceRevision
   * is a producer cross-check (mirrors VPE validateContextIdentity):
   * required non-blank, and it must match provenance.sourceRevision. A
   * validation mirror only — never bound into the model, never emitted.
   */
  @Test
  void topLevelSourceRevisionIsCrossCheckedAgainstProvenance() throws IOException {
    for (var variant : java.util.Map.<String, Consumer<ObjectNode>>of(
        "absent", (Consumer<ObjectNode>) (root -> root.remove("sourceRevision")),
        "blank", (Consumer<ObjectNode>) (root -> root.put("sourceRevision", "")),
        "whitespace", (Consumer<ObjectNode>) (root -> root.put("sourceRevision", "   ")),
        "explicit-null", (Consumer<ObjectNode>) (root -> root.putNull("sourceRevision")),
        "mismatch", (Consumer<ObjectNode>) (root ->
            root.put("sourceRevision", "mismatch-revision"))).entrySet()) {
      Path context = writeContext(variant.getValue());
      IllegalArgumentException error = assertThrows(
          IllegalArgumentException.class, () -> AnalysisContextLoader.load(context),
          "sourceRevision variant must be rejected: " + variant.getKey());
      assertTrue(error.getMessage().contains("analysis context sourceRevision"),
          "unexpected message: " + error.getMessage());
      if ("mismatch".equals(variant.getKey())) {
        assertTrue(error.getMessage().contains("must match provenance.sourceRevision"),
            "unexpected message: " + error.getMessage());
      } else {
        assertTrue(error.getMessage().contains("is required"),
            "unexpected message: " + error.getMessage());
      }
    }

    Path consistent = writeContext(ignored -> {});
    assertEquals("test-revision",
        AnalysisContextLoader.load(consistent).provenance().sourceRevision());
  }

  /**
   * Objective mapping: FedRAMP/NIST 800-53 SI-10, SOC 2 CC7.2, and
   * OWASP ASVS V5. Business objective: replay metadata without a
   * coordinate manifest stays rejected on an empty-optional-classpath
   * fixture — re-homed here because W1 preempts the original
   * non-empty-classpath cell.
   */
  @Test
  void replayMetadataWithoutAManifestIsRejectedOnAnEmptyClasspath() throws IOException {
    Path context = minimizeContext(root -> {
      ObjectNode build = (ObjectNode) root.get("build");
      build.putArray("activeMavenProfiles").add("production");
      build.putObject("mavenProfileActivationSources").put("production", "explicit");
      build.put("mavenInvocationFingerprint", INVOCATION_FINGERPRINT);
      build.put("effectivePomFingerprint", POM_FINGERPRINT);
    });
    IllegalArgumentException error = assertThrows(
        IllegalArgumentException.class, () -> AnalysisContextLoader.load(context));
    assertTrue(error.getMessage().contains(
        "replay metadata requires a dependency coordinate manifest"));
  }

  /** A path-only serialized fixture: manifest, replay, and fingerprints removed. */
  private Path pathOnlyContext(Consumer<ObjectNode> mutation) throws IOException {
    return writeContext(root -> {
      root.remove("dependencyCoordinateManifest");
      ObjectNode build = (ObjectNode) root.get("build");
      build.remove("activeMavenProfiles");
      build.remove("mavenProfileActivationSources");
      build.remove("mavenInvocationFingerprint");
      build.remove("effectivePomFingerprint");
      ObjectNode provenance = (ObjectNode) root.get("provenance");
      provenance.remove("dependencyCoordinateFingerprint");
      provenance.remove("dependencyClasspathOrderFingerprint");
      mutation.accept(root);
    });
  }

  private void assertRejected(String message, Consumer<ObjectNode> mutation)
      throws IOException {
    Path context = writeContext(mutation);
    IllegalArgumentException error = assertThrows(
        IllegalArgumentException.class, () -> AnalysisContextLoader.load(context),
        "tampering must be rejected: " + mutation);
    assertTrue(error.getMessage().contains(message),
        "unexpected rejection message: " + error.getMessage());
  }

  /**
   * Objective mapping: FedRAMP/NIST 800-53 SI-10, SOC 2 CC7.2, and
   * OWASP ASVS V5. Business objective: placeholder substitution must
   * survive JSON-hostile paths (quote, backslash) and stay a single
   * pass — a token-shaped literal inside a substituted value is never
   * re-replaced. No loader call: the probe targets JSON validity, not
   * path policy.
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


  private JsonNode analyzeAndWrite(AnalysisContext context) throws IOException {
    Path outputFile = temp.resolve("serialized-contract-output.json");
    SemanticCallFactsJsonWriter.write(
        new JavaAnalysisAdapter().analyze(context, AnalysisGraph.empty()), outputFile);
    return JSON.readTree(Files.readString(outputFile));
  }

  /**
   * A minimized 0.2.0 context: no manifest, empty optional classpath,
   * required digest. Used by the order-fingerprint coupling cells.
   */
  private Path minimizeContext(Consumer<ObjectNode> mutation) throws IOException {
    return writeContext(root -> {
      root.remove("dependencyCoordinateManifest");
      root.put("dependencyClasspathRequired", false);
      root.putArray("dependencyClasspath").removeAll();
      ObjectNode build = (ObjectNode) root.get("build");
      build.remove("activeMavenProfiles");
      build.remove("mavenProfileActivationSources");
      build.remove("mavenInvocationFingerprint");
      build.remove("effectivePomFingerprint");
      ObjectNode provenance = (ObjectNode) root.get("provenance");
      provenance.remove("dependencyCoordinateFingerprint");
      mutation.accept(root);
    });
  }

  private Path canonicalContext(Consumer<ObjectNode> mutation) throws IOException {
    Path repositoryRoot = temp.resolve("canonical-application");
    Path sourceRoot = repositoryRoot.resolve("src/main/java");
    Path generatedSourceRoot = repositoryRoot.resolve("target/generated-sources");
    Path applicationClasses = repositoryRoot.resolve("target/classes");
    Path dependencyJar = repositoryRoot.resolve("dependency-api-1.0.0.tests.jar");
    Path externalJar = temp.resolve("canonical-external-1.0.0.jar");
    Files.createDirectories(sourceRoot);
    Files.createDirectories(generatedSourceRoot);
    Files.createDirectories(applicationClasses);
    if (Files.notExists(dependencyJar)) {
      Files.createFile(dependencyJar);
    }
    if (Files.notExists(externalJar)) {
      Files.createFile(externalJar);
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
          "@dependencyJar@", dependencyJar.toString(),
          "@externalJar@", externalJar.toString()));
      mutation.accept(root);
      Path contextFile = temp.resolve(
          "canonical-context-" + CANONICAL_SEQUENCE.incrementAndGet() + ".json");
      Files.writeString(contextFile, JSON.writeValueAsString(root));
      return contextFile;
    }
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
    root.put("schemaVersion", "0.2.0");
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
    manifest.put("schemaVersion", "0.2.0");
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

  private static final java.util.concurrent.atomic.AtomicInteger CANONICAL_SEQUENCE =
      new java.util.concurrent.atomic.AtomicInteger();

  private static final java.util.concurrent.atomic.AtomicInteger CONTEXT_SEQUENCE =
      new java.util.concurrent.atomic.AtomicInteger();
}
