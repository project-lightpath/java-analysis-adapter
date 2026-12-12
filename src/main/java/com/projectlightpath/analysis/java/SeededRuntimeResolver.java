package com.projectlightpath.analysis.java;

import java.nio.file.Path;
import java.util.List;
import org.w3c.dom.Document;

/**
 * Offline Maven Resolver runtime-classpath resolution over the seeded
 * repository (#244): offline session, empty remote list, file transport
 * only, checksums FAIL - a missing artifact is a coded failure, never a
 * partial row set.
 */
final class SeededRuntimeResolver {

  /** A resolved runtime coordinate with defensive GAV guarantees. */
  record Coordinate(String groupId, String artifactId, String version, String classifier) {}

  private SeededRuntimeResolver() {}

  /** Resolve the runtime classpath coordinates for the project POM. */
  static List<Coordinate> resolveRuntimeCoordinates(
      Document projectPom, Path repository, List<String> activeProfiles) {
    throw new UnsupportedOperationException("RED_244 stub");
  }

  /** The seeded-repository layout path of a coordinate's artifact. */
  static Path artifactPath(Path repository, Coordinate coordinate) {
    throw new UnsupportedOperationException("RED_244 stub");
  }
}
