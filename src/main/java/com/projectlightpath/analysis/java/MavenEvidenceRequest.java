package com.projectlightpath.analysis.java;

import java.util.List;
import java.util.Map;

/**
 * The validated 16-field helper request (#244). Modeled as the decoded map
 * plus typed accessors - not a wide record (PLAN-244 F-3.8: the recovered
 * 15-component record trips PMD ExcessiveParameterList).
 */
final class MavenEvidenceRequest {

  /** One ordered classpath occurrence as supplied on the wire. */
  record Occurrence(String classpathEntry, int occurrenceIndex) {}

  private final Map<String, Object> original;

  private MavenEvidenceRequest(Map<String, Object> original) {
    this.original = original;
  }

  /** Parse and fully validate one request JSON document. */
  static MavenEvidenceRequest parse(String json) {
    return from(MavenEvidenceJson.parseObject(json));
  }

  /** Validate an already-decoded request object. */
  static MavenEvidenceRequest from(Map<String, Object> object) {
    throw new UnsupportedOperationException("RED_244 stub");
  }

  /** The decoded request map (the invocation-fingerprint preimage source). */
  Map<String, Object> original() {
    return original;
  }

  String projectPom() {
    return MavenEvidenceJson.string(original, "projectPom");
  }

  String effectivePomPath() {
    return MavenEvidenceJson.string(original, "effectivePomPath");
  }

  String effectivePomFingerprint() {
    return MavenEvidenceJson.string(original, "effectivePomFingerprint");
  }

  String invocationFingerprint() {
    return MavenEvidenceJson.string(original, "mavenInvocationFingerprint");
  }

  String settingsPath() {
    return MavenEvidenceJson.string(original, "settingsPath");
  }

  String seededRepositoryPath() {
    return MavenEvidenceJson.string(original, "seededRepositoryPath");
  }

  List<String> activeProfiles() {
    return MavenEvidenceJson.strings(original, "activeProfiles");
  }

  List<String> goals() {
    return MavenEvidenceJson.strings(original, "mavenGoals");
  }

  List<String> executionPlan() {
    return MavenEvidenceJson.strings(original, "executionPlan");
  }

  List<String> remoteRepositories() {
    return MavenEvidenceJson.strings(original, "remoteRepositories");
  }

  Map<String, String> properties() {
    return MavenEvidenceJson.scalarMap(original, "properties");
  }

  List<Occurrence> occurrences() {
    throw new UnsupportedOperationException("RED_244 stub");
  }
}
