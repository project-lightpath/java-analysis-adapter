package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * CLI cells of PLAN-244: --name=value parsing per the house fail-loud
 * pattern (#97/#108) and the atomic response write. RED_244.
 */
class MavenEvidenceMainTest {

  // Argument parsing: --name=value form; required flags; unknown and
  // duplicate flags rejected loudly.
  @Test
  void argumentFormRejected() {
    IllegalArgumentException failure = assertThrows(IllegalArgumentException.class,
        () -> MavenEvidenceMain.run(new String[] {"--request", "a", "--response", "b"}));
    assertTrue(failure.getMessage().contains("--name=value"), failure.getMessage());
  }

  @Test
  void unknownArgumentRejected() {
    IllegalArgumentException failure = assertThrows(IllegalArgumentException.class,
        () -> MavenEvidenceMain.run(new String[] {"--request=a", "--response=b", "--extra=c"}));
    assertTrue(failure.getMessage().contains("unknown"), failure.getMessage());
  }

  @Test
  void duplicateArgumentRejected() {
    IllegalArgumentException failure = assertThrows(IllegalArgumentException.class,
        () -> MavenEvidenceMain.run(
            new String[] {"--request=a", "--request=b", "--response=c"}));
    assertTrue(failure.getMessage().contains("duplicate"), failure.getMessage());
  }

  @Test
  void missingRequiredArgumentRejected() {
    IllegalArgumentException failure = assertThrows(IllegalArgumentException.class,
        () -> MavenEvidenceMain.run(new String[] {"--request=a"}));
    assertTrue(failure.getMessage().contains("--response"), failure.getMessage());
  }

  @Test
  void runWritesCanonicalResponseAtomically() throws IOException {
    MavenEvidenceTestEnvironment env = MavenEvidenceTestEnvironment.freshWithPom(null);
    MavenEvidenceRequests.writeFixtureEffectivePom(env);
    Path requestPath = Files.createTempFile("request", ".json");
    Path responsePath = Files.createTempFile("response", ".json");
    String requestJson = MavenEvidenceRequests.withFingerprintsFor(
        MavenEvidenceRequests.validFor(env, List.of()), env);
    Files.writeString(requestPath, requestJson, StandardCharsets.UTF_8);
    assertDoesNotThrow(() -> MavenEvidenceMain.run(
        new String[] {"--request=" + requestPath, "--response=" + responsePath}));
    String response = Files.readString(responsePath, StandardCharsets.UTF_8);
    assertTrue(response.contains("\"schemaVersion\":\"0.1.0\""), response);
    assertTrue(response.contains("\"rows\":["), response);
  }

  @Test
  void runFailsClosedWithoutResponderLeftovers() throws IOException {
    MavenEvidenceTestEnvironment env = MavenEvidenceTestEnvironment.freshWithPom(null);
    MavenEvidenceRequests.writeFixtureEffectivePom(env);
    Path requestPath = Files.createTempFile("request", ".json");
    Path responsePath = Files.createTempFile("response", ".json");
    String requestJson = MavenEvidenceRequests.withFingerprintsFor(
        MavenEvidenceRequests.validFor(env, List.of()), env)
        .replaceFirst("\"mavenInvocationFingerprint\": \"[0-9a-f]{64}\"",
            "\"mavenInvocationFingerprint\": \"%s\"".formatted("0".repeat(64)));
    Files.writeString(requestPath, requestJson, StandardCharsets.UTF_8);
    MavenEvidenceFailure failure = assertThrows(MavenEvidenceFailure.class,
        () -> MavenEvidenceMain.run(
            new String[] {"--request=" + requestPath, "--response=" + responsePath}));
    assertEquals("invocation_fingerprint_mismatch", failure.code());
    assertEquals("", Files.readString(responsePath, StandardCharsets.UTF_8));
  }
}
