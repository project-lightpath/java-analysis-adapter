package com.projectlightpath.analysis.java;

import java.nio.file.Path;
import java.util.List;
import org.w3c.dom.Document;

/** Secure POM reading, dependency extraction, and repository policy (#244). */
final class MavenProjectPoms {

  /** One direct dependency declaration of a project or active profile. */
  record MavenDependency(
      String groupId, String artifactId, String version, String classifier, String scope) {}

  private MavenProjectPoms() {}

  /** Read a POM with the hardened parser; a missing/broken POM is coded. */
  static Document readPom(Path pom) {
    throw new UnsupportedOperationException("RED_244 stub");
  }

  /** Direct + active-profile dependency declarations (scope defaults compile). */
  static List<MavenDependency> directDependencies(Document document, List<String> activeProfiles) {
    throw new UnsupportedOperationException("RED_244 stub");
  }

  /**
   * POM-declared repositories must be file: URLs under the seeded repository;
   * a network or escaping repository is rejected before resolver construction.
   */
  static void validateProjectRepositories(Document document, Path seededRepository) {
    throw new UnsupportedOperationException("RED_244 stub");
  }
}
