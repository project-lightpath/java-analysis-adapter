package com.projectlightpath.analysis.java;

import java.nio.file.Path;

/**
 * Effective-POM canonicalization and fingerprint (#244): normalized-spelling
 * replacement of the seeded-repository, workspace, and project-POM spellings,
 * c14n11-v1 canonicalization, unstable-absolute-path rejection, then SHA-256.
 */
final class EffectivePomCanonicalizer {

  private EffectivePomCanonicalizer() {}

  /** The canonical bytes the fingerprint is taken over (auditable preimage). */
  static byte[] canonicalBytes(Path effectivePom, String projectPom, String seededRepository) {
    throw new UnsupportedOperationException("RED_244 stub");
  }

  /** SHA-256 of the canonical effective POM; every rejection is coded. */
  static String fingerprint(Path effectivePom, String projectPom, String seededRepository) {
    byte[] canonical = canonicalBytes(effectivePom, projectPom, seededRepository);
    return MavenArtifactDigests.sha256Hex(canonical);
  }
}
