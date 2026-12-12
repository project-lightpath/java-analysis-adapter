package com.projectlightpath.analysis.java;

import java.util.Map;

/**
 * The helper orchestration (#244): decode -> request-remote validation ->
 * invocation-fingerprint verify -> effective-POM verify -> POM repository
 * validation -> offline runtime resolution -> rows and digests -> the
 * 10-field response. Every failure is coded fail-closed; nothing is skipped
 * silently.
 */
final class MavenEvidenceService {

  private MavenEvidenceService() {}

  /** Resolve one validated request into the 10-field response map. */
  static Map<String, Object> resolve(MavenEvidenceRequest request) {
    throw new UnsupportedOperationException("RED_244 stub");
  }

  /** Parse and resolve a request JSON document. */
  static Map<String, Object> resolve(String requestJson) {
    return resolve(MavenEvidenceRequest.parse(requestJson));
  }

  /** The computed helper JAR fingerprint, with the classes-dir fallback. */
  static String helperJarFingerprint() {
    throw new UnsupportedOperationException("RED_244 stub");
  }
}
