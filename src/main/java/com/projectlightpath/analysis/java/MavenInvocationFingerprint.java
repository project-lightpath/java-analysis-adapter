package com.projectlightpath.analysis.java;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The Maven invocation replay fingerprint (#244): SHA-256 over the canonical
 * JSON of the request with {@code mavenInvocationFingerprint} emptied (the
 * preimage rule of the recovered protocol; the field's supplied value never
 * enters its own digest - cell I3).
 */
final class MavenInvocationFingerprint {

  private MavenInvocationFingerprint() {}

  /** Compute the fingerprint over the canonical preimage of the request. */
  static String compute(Map<String, Object> request) {
    Map<String, Object> preimage = new LinkedHashMap<>(request);
    preimage.put("mavenInvocationFingerprint", "");
    return MavenArtifactDigests.sha256Hex(
        MavenEvidenceJson.stringify(preimage).getBytes(StandardCharsets.UTF_8));
  }

  /**
   * Recompute and compare; a mismatch is the coded replay-mismatch failure
   * naming both values.
   */
  static void verify(MavenEvidenceRequest request) {
    String expected = compute(request.original());
    String supplied = request.invocationFingerprint();
    if (!expected.equals(supplied)) {
      throw new MavenEvidenceFailure("invocation_fingerprint_mismatch",
          "request invocation fingerprint " + supplied
              + " does not match the canonical request preimage " + expected);
    }
  }
}
