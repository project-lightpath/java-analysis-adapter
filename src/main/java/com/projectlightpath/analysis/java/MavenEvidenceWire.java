package com.projectlightpath.analysis.java;

import java.util.Set;

/**
 * Pinned identity constants and field sets of the Maven coordinate-evidence
 * helper protocol (#244, PLAN-244 D5: this repository owns the protocol the
 * deleted Go counterpart once shared).
 */
final class MavenEvidenceWire {

  /** Versioned request/response wire schema of the helper protocol. */
  static final String SCHEMA_VERSION = "0.1.0";

  /** Identity of this helper implementation, echoed in the response. */
  static final String HELPER_VERSION = "0.1.0";

  /** The offline Maven Resolver release the helper resolves with. */
  static final String RESOLVER_VERSION = "1.9.25";

  /** The owned XML canonicalizer used for effective-POM replay bytes. */
  static final String CANONICALIZER_VERSION = "project-lightpath/c14n11-v1";

  /** The only admitted Maven profile activation source (VPE contract). */
  static final String ACTIVATION_EXPLICIT = "explicit";

  /**
   * The exact 16-field request set (recovered protocol,
   * verified against the deleted references' REQUEST_KEYS).
   */
  static final Set<String> REQUEST_FIELDS = Set.of(
      "schemaVersion", "helperVersion", "projectPom", "effectivePomPath",
      "effectivePomFingerprint", "orderedClasspathOccurrences", "activeProfiles",
      "properties", "mavenGoals", "generatedSteps", "executionPlan",
      "settingsPath", "seededRepositoryPath", "remoteRepositories", "mountMap",
      "mavenInvocationFingerprint");

  /**
   * Fallback identity digested when the helper runs from classes rather than
   * a JAR (tests); names THIS repository's artifact, not the deleted VRE one.
   */
  static final String HELPER_FALLBACK_IDENTITY = "java-analysis-adapter-maven-evidence-0.1.0";

  private MavenEvidenceWire() {}
}
