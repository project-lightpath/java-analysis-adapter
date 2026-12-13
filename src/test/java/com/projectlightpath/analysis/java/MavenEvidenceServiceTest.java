package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * End-to-end orchestration cells demanded by issue #244 and PLAN-244
 * (X1-X6): SUCCESS, MISSING ARTIFACT, FINGERPRINT MISMATCH, REPLAY
 * MISMATCH, plus request-remote rejection and the POM-repository position
 * in the F9 chain. Every cell builds an ISOLATED fixture environment (the
 * JUnit lane runs test methods in parallel; X3 mutates its own effective
 * POM). RED_244.
 */
class MavenEvidenceServiceTest {

  // X1: SUCCESS - the full 10-field response over the seeded fixture:
  // rows + digests + occurrences + replay fields, verbatim occurrence
  // spellings, activation sources all "explicit", helper fingerprint
  // computed, rows byte-sorted.
  @Test
  void x1Success() throws IOException {
    MavenEvidenceTestEnvironment env = MavenEvidenceTestEnvironment.freshWithPom(null);
    MavenEvidenceRequests.writeFixtureEffectivePom(env);
    String requestJson = MavenEvidenceRequests.withFingerprintsFor(
        threeEntryRequest(env), env);
    Map<String, Object> response = MavenEvidenceService.resolve(requestJson);
    assertEquals(MavenEvidenceWire.SCHEMA_VERSION, response.get("schemaVersion"));
    assertEquals(MavenEvidenceWire.HELPER_VERSION, response.get("helperVersion"));
    assertEquals(MavenEvidenceWire.RESOLVER_VERSION, response.get("resolverVersion"));
    assertEquals(10, response.size(), String.valueOf(response.keySet()));
    assertTrue(((String) response.get("helperJarFingerprint")).matches("[0-9a-f]{64}"),
        String.valueOf(response.get("helperJarFingerprint")));
    List<String> profileNames = stringList(response.get("activeMavenProfiles"));
    assertEquals(List.of("prod"), profileNames);
    @SuppressWarnings("unchecked")
    Map<String, String> activation =
        (Map<String, String>) response.get("mavenProfileActivationSources");
    assertEquals("explicit", activation.get("prod"));
    assertEquals("explicit", MavenEvidenceWire.ACTIVATION_EXPLICIT);
    List<Map<String, Object>> rows = objectList(response.get("rows"));
    assertEquals(3, rows.size());
    List<Map<String, Object>> occurrences = objectList(response.get("classpathOccurrences"));
    assertEquals(3, occurrences.size());
    String direct = MavenEvidenceTestEnvironment.canonical(env.directJar());
    assertEquals(direct, occurrences.get(0).get("classpathEntry"));
    assertEquals(0, occurrences.get(0).get("ownerIndex"));
    assertEquals(0, occurrences.get(0).get("occurrenceIndex"));
    List<String> rowPaths = rows.stream().map(row -> (String) row.get("classpathEntry"))
        .toList();
    assertEquals(rowPaths.stream().sorted().toList(), rowPaths);
    assertTrue(rowPaths.contains(direct));
    // Rows carry firstOccurrenceIndex and 64-hex fingerprints.
    for (Map<String, Object> row : rows) {
      assertTrue(row.containsKey("firstOccurrenceIndex"), row.toString());
      assertTrue(((String) row.get("fingerprint")).matches("[0-9a-f]{64}"), row.toString());
    }
    // Effective-POM and invocation fingerprints are echoed.
    assertTrue(((String) response.get("effectivePomFingerprint")).matches("[0-9a-f]{64}"));
    assertTrue(((String) response.get("mavenInvocationFingerprint")).matches("[0-9a-f]{64}"));
    // SWEEP_244 F6: pin the ENV fixture's canonical effective-POM content so
    // the <repositories><url>file:SEEDED</url></repositories> and build-dir
    // elements are load-bearing (without this, both were deletable with
    // every cell green - a pins-nothing fixture).
    String canonicalEffective = new String(
        EffectivePomCanonicalizer.canonicalBytes(env.effectivePom(),
            MavenEvidenceTestEnvironment.canonical(env.projectPom()),
            MavenEvidenceTestEnvironment.canonical(env.seededRepository())),
        java.nio.charset.StandardCharsets.UTF_8);
    assertTrue(canonicalEffective.contains("file:${seeded-repository}"),
        canonicalEffective);
    assertTrue(canonicalEffective.contains("${workspace}/target"),
        canonicalEffective);
  }

  // X2: MISSING ARTIFACT -> missing_seeded_artifact (isolated environment
  // whose POM depends on an absent artifact). REVIEW_244_3 fixture notes:
  // the POM gained the mandatory <modelVersion>4.0.0</modelVersion> and
  // the direct GAV coordinates - it was malformed all along (the raw DOM
  // extractor tolerated it; the effective-model builder correctly requires
  // what every real POM carries directly or through a parent).
  @Test
  void x2MissingArtifact() throws IOException {
    MavenEvidenceTestEnvironment broken = MavenEvidenceTestEnvironment.freshWithPom("""
        <?xml version="1.0" encoding="UTF-8"?>
        <project xmlns="http://maven.apache.org/POM/4.0.0">
          <modelVersion>4.0.0</modelVersion>
          <groupId>com.example</groupId>
          <artifactId>fixture</artifactId>
          <version>1.0.0</version>
          <dependencies>
            <dependency><groupId>com.example</groupId><artifactId>absent</artifactId><version>1.0.0</version><scope>runtime</scope></dependency>
          </dependencies>
        </project>
        """);
    MavenEvidenceRequests.writeFixtureEffectivePom(broken);
    String requestJson = MavenEvidenceRequests.withFingerprintsFor(
        MavenEvidenceRequests.validFor(broken, List.of()), broken);
    MavenEvidenceFailure failure = assertThrows(MavenEvidenceFailure.class,
        () -> MavenEvidenceService.resolve(requestJson));
    assertEquals("missing_seeded_artifact", failure.code());
  }

  // X3: FINGERPRINT MISMATCH - the effective POM bytes change after the
  // request fingerprint was computed -> effective_pom_fingerprint_mismatch.
  @Test
  void x3FingerprintMismatch() throws IOException {
    MavenEvidenceTestEnvironment env = MavenEvidenceTestEnvironment.freshWithPom(null);
    MavenEvidenceRequests.writeFixtureEffectivePom(env);
    String requestJson = MavenEvidenceRequests.withFingerprintsFor(
        MavenEvidenceRequests.validFor(env, List.of()), env);
    env.writeEffectivePom("""
        <?xml version="1.0" encoding="utf-8"?>
        <project xmlns="http://maven.apache.org/POM/4.0.0">
          <modelVersion>4.0.0</modelVersion>
          <groupId>com.example</groupId>
          <artifactId>fixture</artifactId>
          <version>1.0.1</version>
        </project>
        """);
    MavenEvidenceFailure failure = assertThrows(MavenEvidenceFailure.class,
        () -> MavenEvidenceService.resolve(requestJson));
    assertEquals("effective_pom_fingerprint_mismatch", failure.code());
  }

  // X4: REPLAY MISMATCH - a tampered invocation fingerprint.
  @Test
  void x4ReplayMismatch() throws IOException {
    MavenEvidenceTestEnvironment env = MavenEvidenceTestEnvironment.freshWithPom(null);
    MavenEvidenceRequests.writeFixtureEffectivePom(env);
    String requestJson = MavenEvidenceRequests.withFingerprintsFor(
        MavenEvidenceRequests.validFor(env, List.of()), env)
        .replaceFirst("\"mavenInvocationFingerprint\": \"[0-9a-f]{64}\"",
            "\"mavenInvocationFingerprint\": \"%s\"".formatted("0".repeat(64)));
    MavenEvidenceFailure failure = assertThrows(MavenEvidenceFailure.class,
        () -> MavenEvidenceService.resolve(requestJson));
    assertEquals("invocation_fingerprint_mismatch", failure.code());
  }

  // X5: unsupported schema/helper version rejected.
  @Test
  void x5UnsupportedVersion() throws IOException {
    MavenEvidenceTestEnvironment env = MavenEvidenceTestEnvironment.freshWithPom(null);
    MavenEvidenceRequests.writeFixtureEffectivePom(env);
    assertEquals("unsupported_request_version",
        assertThrows(MavenEvidenceFailure.class, () -> MavenEvidenceService.resolve(
            MavenEvidenceRequests.validFor(env, List.of())
                .replace("\"schemaVersion\": \"0.1.0\"", "\"schemaVersion\": \"9.9.9\"")))
            .code());
    assertEquals("unsupported_request_version",
        assertThrows(MavenEvidenceFailure.class, () -> MavenEvidenceService.resolve(
            MavenEvidenceRequests.validFor(env, List.of())
                .replace("\"helperVersion\": \"0.1.0\"", "\"helperVersion\": \"9.9.9\"")))
            .code());
  }

  // X6: a request with shuffled key order is accepted - decode is
  // order-insensitive and the fingerprint is computed over the canonical
  // form (the reordered template contains exactly the same members).
  @Test
  void x6ShuffledKeysAccepted() throws IOException {
    MavenEvidenceTestEnvironment env = MavenEvidenceTestEnvironment.freshWithPom(null);
    MavenEvidenceRequests.writeFixtureEffectivePom(env);
    String requestJson = MavenEvidenceRequests.withFingerprintsFor(
        MavenEvidenceRequests.validReorderedFor(env, List.of()), env);
    assertDoesNotThrow(() -> MavenEvidenceService.resolve(requestJson));
  }

  // S5/F9 ordering cells: request-remote rejection runs BEFORE the
  // invocation-fingerprint check; the fingerprint runs before the
  // POM-declared-repository check.
  @Test
  void x7ValidationOrderPinned() throws IOException {
    MavenEvidenceTestEnvironment env = MavenEvidenceTestEnvironment.freshWithPom(null);
    MavenEvidenceRequests.writeFixtureEffectivePom(env);
    String base = MavenEvidenceRequests.validFor(env, List.of());
    // Remote + tampered fingerprint: the remote is reported first.
    String bothBad = MavenEvidenceRequests.withFingerprintsFor(base, env)
        .replace("\"remoteRepositories\": []",
            "\"remoteRepositories\": [\"https://evil.example.com/repo\"]")
        .replaceFirst("\"mavenInvocationFingerprint\": \"[0-9a-f]{64}\"",
            "\"mavenInvocationFingerprint\": \"%s\"".formatted("0".repeat(64)));
    assertEquals("remote_repository_forbidden",
        assertThrows(MavenEvidenceFailure.class,
            () -> MavenEvidenceService.resolve(bothBad)).code());
    // Tampered fingerprint + network-repository POM: the fingerprint is
    // reported (F-3.5 ordering cell).
    MavenEvidenceTestEnvironment remotePomEnv = MavenEvidenceTestEnvironment.freshWithPom("""
        <?xml version="1.0" encoding="UTF-8"?>
        <project xmlns="http://maven.apache.org/POM/4.0.0">
          <repositories>
            <repository><id>remote</id><url>https://198.51.100.7:9/repository</url></repository>
          </repositories>
        </project>
        """);
    MavenEvidenceRequests.writeFixtureEffectivePom(remotePomEnv);
    String tamperedFingerprintOnRemotePom = MavenEvidenceRequests.withFingerprintsFor(
            MavenEvidenceRequests.validFor(remotePomEnv, List.of()), remotePomEnv)
        .replaceFirst("\"mavenInvocationFingerprint\": \"[0-9a-f]{64}\"",
            "\"mavenInvocationFingerprint\": \"%s\"".formatted("0".repeat(64)));
    assertEquals("invocation_fingerprint_mismatch",
        assertThrows(MavenEvidenceFailure.class,
            () -> MavenEvidenceService.resolve(tamperedFingerprintOnRemotePom)).code());
    // Untampered request with a network-repository POM: the POM defect is
    // reported after the effective-POM verify passed.
    String remotePomRequest = MavenEvidenceRequests.withFingerprintsFor(
        MavenEvidenceRequests.validFor(remotePomEnv, List.of()), remotePomEnv);
    assertEquals("remote_repository_forbidden",
        assertThrows(MavenEvidenceFailure.class,
            () -> MavenEvidenceService.resolve(remotePomRequest)).code());
  }

  // X8 (SWEEP_244 F2): a request path field with an undecodable spelling
  // (embedded NUL) is the coded invalid_path failure - never an uncoded
  // InvalidPathException at the service API boundary.
  @Test
  void x8UndecodableRequestPathIsCoded() throws IOException {
    MavenEvidenceTestEnvironment env = MavenEvidenceTestEnvironment.freshWithPom(null);
    MavenEvidenceRequests.writeFixtureEffectivePom(env);
    String requestJson = MavenEvidenceRequests.withFingerprintsFor(
        MavenEvidenceRequests.validFor(env, List.of()), env)
        .replace("\"seededRepositoryPath\": \"",
            "\"seededRepositoryPath\": \"/repo\\u0000x");
    MavenEvidenceFailure failure = assertThrows(MavenEvidenceFailure.class,
        () -> MavenEvidenceService.resolve(requestJson));
    assertEquals("invalid_path", failure.code());
    assertTrue(failure.getMessage().contains("seededRepositoryPath"), failure.getMessage());
  }

  private static String threeEntryRequest(MavenEvidenceTestEnvironment env)
      throws IOException {
    return MavenEvidenceRequests.validFor(env, List.of(
        MavenEvidenceTestEnvironment.canonical(env.directJar()),
        MavenEvidenceTestEnvironment.canonical(env.transitiveJar()),
        MavenEvidenceTestEnvironment.canonical(env.classifierJar())));
  }

  @SuppressWarnings("unchecked")
  private static List<String> stringList(Object value) {
    return (List<String>) value;
  }

  @SuppressWarnings("unchecked")
  private static List<Map<String, Object>> objectList(Object value) {
    return (List<Map<String, Object>>) value;
  }
}
