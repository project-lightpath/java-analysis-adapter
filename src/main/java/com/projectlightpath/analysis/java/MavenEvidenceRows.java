package com.projectlightpath.analysis.java;

import java.nio.file.Path;
import java.util.List;

/**
 * Classpath occurrence and coordinate-row construction (#244): position-stable
 * occurrences with first-ownership, one row per DISTINCT self-canonically
 * spelled classpath entry, artifact digests over resolved coordinates,
 * verbaim response spellings.
 */
final class MavenEvidenceRows {

  /** One response occurrence; classpathEntry echoes the request spelling. */
  record Occurrence(String classpathEntry, int occurrenceIndex, int ownerIndex) {}

  /** One response row; classpathEntry echoes the request spelling. */
  record Row(
      String classpathEntry,
      int firstOccurrenceIndex,
      String groupId,
      String artifactId,
      String version,
      String classifier,
      String fingerprint) {}

  /** Occurrences in classpath order plus rows byte-sorted by path. */
  record Result(List<Occurrence> occurrences, List<Row> rows) {}

  private MavenEvidenceRows() {}

  /** Build occurrences and rows for the request over the resolved coordinates. */
  static Result build(
      MavenEvidenceRequest request,
      List<SeededRuntimeResolver.Coordinate> coordinates,
      Path repository) {
    throw new UnsupportedOperationException("RED_244 stub");
  }
}
