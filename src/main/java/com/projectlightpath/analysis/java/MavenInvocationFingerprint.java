package com.projectlightpath.analysis.java;

import java.util.Map;

/**
 * The Maven invocation replay fingerprint (#244): SHA-256 over the canonical
 * JSON of the request with {@code mavenInvocationFingerprint} emptied (the
 * preimage rule of the recovered protocol; the field's supplied value never
 * enters its own digest).
 */
final class MavenInvocationFingerprint {

  private MavenInvocationFingerprint() {}

  /** Compute the fingerprint over the canonical preimage of the request. */
  static String compute(Map<String, Object> request) {
    throw new UnsupportedOperationException("RED_244 stub");
  }

  /**
   * Recompute and compare; a mismatch is the coded replay-mismatch failure
   * naming both values.
   */
  static void verify(MavenEvidenceRequest request) {
    throw new UnsupportedOperationException("RED_244 stub");
  }
}
