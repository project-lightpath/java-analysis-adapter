package com.projectlightpath.analysis.java;

import java.nio.file.Path;
import java.util.List;

/**
 * Pure port of the VPE manifest fingerprint over coordinate rows (#244,
 * PLAN-244 F1 rescoping): FingerprintValues over the base plus, per row,
 * its identity label and coordinate tuple. Called with the context's
 * provenance base and repository root - inputs VPE owns and supplies.
 */
final class DependencyCoordinateFingerprints {

  /** One manifest row in wire shape. */
  record ManifestRow(
      String classpathEntry,
      String groupId,
      String artifactId,
      String version,
      String classifier,
      String fingerprint) {}

  private DependencyCoordinateFingerprints() {}

  /**
   * The manifest fingerprint: rows labeled repo:/external: and stable-sorted
   * by (label, tuple) byte-wise, then hashed with the base first.
   */
  static String fingerprint(String base, List<ManifestRow> rows, Path root) {
    throw new UnsupportedOperationException("RED_244 stub");
  }
}
