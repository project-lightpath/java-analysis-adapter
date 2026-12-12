package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Invocation-fingerprint preimage cells of PLAN-244 (I1-I6). RED_244.
 */
class MavenInvocationFingerprintTest {

  private static final String GOLDEN =
      "1a03e7e931bc8dfc6e1756b7279839bc406f345364dbf6d0c687748f9fd9b1ea";

  // I1: the committed canonical fixture reproduces the Go-reference golden
  // (sha256 of the fixture bytes equals the digest of the emptied preimage).
  @Test
  void i1GoReferenceGolden() throws IOException {
    String fixture = MavenEvidenceRequests.committedCanonicalFixture();
    assertEquals(GOLDEN, MavenArtifactDigests.sha256Hex(
        fixture.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    Map<String, Object> parsed = MavenEvidenceRequests.parseMap(fixture);
    assertEquals(GOLDEN, MavenInvocationFingerprint.compute(parsed));
  }

  // I2: tampered fingerprint -> coded replay mismatch naming both values.
  @Test
  void i2ReplayMismatch() throws IOException {
    String valid = MavenEvidenceRequests.withFingerprints(MavenEvidenceRequests.valid());
    MavenEvidenceRequest request = MavenEvidenceRequest.parse(valid);
    MavenEvidenceFailure failure = assertThrows(MavenEvidenceFailure.class,
        () -> MavenInvocationFingerprint.verify(request));
    assertEquals("invocation_fingerprint_mismatch", failure.code());
    assertDoesNotThrow(() -> MavenInvocationFingerprint.verify(
        MavenEvidenceRequest.parse(valid)));
    String tampered = valid.replaceFirst(
        "\"mavenInvocationFingerprint\": \"[0-9a-f]+\"",
        "\"mavenInvocationFingerprint\": \"%s\"".formatted("0".repeat(64)));
    MavenEvidenceFailure tamperedFailure = assertThrows(MavenEvidenceFailure.class,
        () -> MavenInvocationFingerprint.verify(MavenEvidenceRequest.parse(tampered)));
    assertEquals("invocation_fingerprint_mismatch", tamperedFailure.code());
    assertTrue(tamperedFailure.getMessage().contains("0".repeat(4)),
        tamperedFailure.getMessage());
  }

  // I3: the fingerprint field never enters its own preimage - changing ONLY
  // it does not change the computed digest.
  @Test
  void i3PreimageExcludesFingerprintField() throws IOException {
    String fixture = MavenEvidenceRequests.committedCanonicalFixture();
    Map<String, Object> first = MavenEvidenceRequests.parseMap(fixture);
    Map<String, Object> second = MavenEvidenceRequests.parseMap(fixture);
    second.put("mavenInvocationFingerprint", "f".repeat(64));
    assertEquals(
        MavenInvocationFingerprint.compute(first),
        MavenInvocationFingerprint.compute(second));
  }

  // I4: activeProfiles must be sorted byte-wise and unique at decode.
  @Test
  void i4ProfilesSortedUnique() throws IOException {
    String request = MavenEvidenceRequests.valid();
    MavenEvidenceFailure unsorted = assertThrows(MavenEvidenceFailure.class,
        () -> MavenEvidenceRequest.parse(
            request.replace("\"activeProfiles\": [\"prod\"]",
                "\"activeProfiles\": [\"prod2\", \"prod1\"]")));
    assertTrue(unsorted.getMessage().contains("profiles"), unsorted.getMessage());
    MavenEvidenceFailure duplicate = assertThrows(MavenEvidenceFailure.class,
        () -> MavenEvidenceRequest.parse(
            request.replace("\"activeProfiles\": [\"prod\"]",
                "\"activeProfiles\": [\"prod\", \"prod\"]")));
    assertTrue(duplicate.getMessage().contains("profiles"), duplicate.getMessage());
  }

  // I6: D6 divergence cell - a request containing '<' produces a digest
  // DIFFERENT from the Go encoder's; the Go-comparison value is computed
  // inline by HTML-escaping the canonical form and hashing it.
  @Test
  void i6HtmlEscapeDivergencePinned() throws IOException {
    String fixture = MavenEvidenceRequests.committedCanonicalFixture();
    Map<String, Object> parsed = MavenEvidenceRequests.parseMap(fixture);
    parsed.put("settingsPath", "/workspace/a<b>&c");
    String javaCanonical = MavenEvidenceJson.stringify(parsed);
    String javaDigest = MavenInvocationFingerprint.compute(parsed);
    String goEmulation = javaCanonical
        .replace("<", "\\u003c").replace(">", "\\u003e").replace("&", "\\u0026");
    String goDigest = MavenArtifactDigests.sha256Hex(
        goEmulation.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    assertNotEquals(javaDigest, goDigest);
  }
}

