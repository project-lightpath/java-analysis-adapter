package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * Request-document builders for the #244 tests. Placeholders
 * EFFECTIVE_FP/INVOCATION_FP are filled by the withFingerprints helpers
 * using the production canonicalizer/fingerprint (their correctness is
 * pinned non-circularly by the E- and I-cells). All builders are
 * parameterized by environment because the service cells run ISOLATED
 * fixtures in the parallel JUnit lane.
 */
final class MavenEvidenceRequests {

  private MavenEvidenceRequests() {}

  /** The committed canonical wire fixture (its SHA-256 is the I1 golden). */
  static String committedCanonicalFixture() throws IOException {
    return Files.readString(
        Path.of("src/test/resources/mavenevidence/invocation-request.json"),
        StandardCharsets.UTF_8);
  }

  /** Request over the shared environment (non-service test classes). */
  static String valid() throws IOException {
    return valid(List.of());
  }

  /** Request over the shared environment with the given occurrences. */
  static String valid(List<String> entries) throws IOException {
    return validFor(MavenEvidenceTestEnvironment.instance(), entries);
  }

  /** Placeholders filled over the SHARED environment (non-service classes). */
  static String withFingerprints(String requestJson) throws IOException {
    return withFingerprintsFor(requestJson, MavenEvidenceTestEnvironment.instance());
  }

  /**
   * A structurally valid request over the given environment (standard
   * fixture POM): one direct-jar occurrence when {@code entries} is empty.
   */
  static String validFor(MavenEvidenceTestEnvironment env, List<String> entries)
      throws IOException {
    String workspace = MavenEvidenceTestEnvironment.canonical(env.workspace());
    String seeded = MavenEvidenceTestEnvironment.canonical(env.seededRepository());
    List<String> occurrences = entries.isEmpty()
        ? List.of(MavenEvidenceTestEnvironment.canonical(env.directJar()))
        : entries;
    StringBuilder array = new StringBuilder("[\n");
    for (int index = 0; index < occurrences.size(); index++) {
      array.append("            {\"classpathEntry\": \"").append(occurrences.get(index))
          .append("\", \"occurrenceIndex\": ").append(index).append("}");
      array.append(index + 1 < occurrences.size() ? ",\n" : "\n          ");
    }
    array.append("]");
    return """
        {
          "schemaVersion": "0.1.0",
          "helperVersion": "0.1.0",
          "projectPom": "%s/pom.xml",
          "effectivePomPath": "%s/effective-pom.xml",
          "effectivePomFingerprint": "EFFECTIVE_FP_PLACEHOLDER",
          "orderedClasspathOccurrences": %s,
          "activeProfiles": ["prod"],
          "properties": {"profile": "prod"},
          "mavenGoals": ["dependency:build-classpath"],
          "generatedSteps": [],
          "executionPlan": ["validate"],
          "settingsPath": "%s/settings.xml",
          "seededRepositoryPath": "%s",
          "remoteRepositories": [],
          "mountMap": [{"id": "ext-0", "containerPath": "/external/0"}],
          "mavenInvocationFingerprint": "INVOCATION_FP_PLACEHOLDER"
        }
        """.formatted(workspace, workspace, array.toString(), workspace, seeded);
  }

  /** The fixture effective POM for the given environment. */
  static void writeFixtureEffectivePom(MavenEvidenceTestEnvironment env) throws IOException {
    String workspace = MavenEvidenceTestEnvironment.canonical(env.workspace());
    String seeded = MavenEvidenceTestEnvironment.canonical(env.seededRepository());
    env.writeEffectivePom("""
        <?xml version="1.0" encoding="utf-8"?>
        <project xmlns="http://maven.apache.org/POM/4.0.0">
          <modelVersion>4.0.0</modelVersion>
          <groupId>com.example</groupId>
          <artifactId>fixture</artifactId>
          <version>1.0.0</version>
          <build>
            <directory>%s/target</directory>
          </build>
          <repositories>
            <repository>
              <id>seeded</id>
              <url>file:%s</url>
            </repository>
          </repositories>
        </project>
        """.formatted(workspace, seeded));
  }

  /**
   * Fill the placeholder fingerprints with the production computed values
   * over the given environment. Order matters: the effective-POM placeholder
   * is replaced FIRST and the request RE-PARSED, so the invocation-fingerprint
   * preimage is computed over the final field values (the invocation
   * placeholder never enters its own preimage by design).
   */
  static String withFingerprintsFor(String requestJson, MavenEvidenceTestEnvironment env)
      throws IOException {
    String effectiveFp = EffectivePomCanonicalizer.fingerprint(
        env.effectivePom(),
        MavenEvidenceTestEnvironment.canonical(env.projectPom()),
        MavenEvidenceTestEnvironment.canonical(env.seededRepository()));
    String effectiveFilled = requestJson.replace("EFFECTIVE_FP_PLACEHOLDER", effectiveFp);
    String invocationFp = MavenInvocationFingerprint.compute(
        MavenEvidenceRequest.parse(effectiveFilled).original());
    return effectiveFilled.replace("INVOCATION_FP_PLACEHOLDER", invocationFp);
  }

  /**
   * The same logical request as {@link #validFor} with the top-level
   * members in a DIFFERENT order (X6: decode is order-insensitive; the
   * fingerprint is computed over the canonical form, which re-sorts).
   */
  static String validReorderedFor(MavenEvidenceTestEnvironment env, List<String> entries)
      throws IOException {
    String workspace = MavenEvidenceTestEnvironment.canonical(env.workspace());
    String seeded = MavenEvidenceTestEnvironment.canonical(env.seededRepository());
    List<String> occurrences = entries.isEmpty()
        ? List.of(MavenEvidenceTestEnvironment.canonical(env.directJar()))
        : entries;
    StringBuilder array = new StringBuilder("[\n");
    for (int index = 0; index < occurrences.size(); index++) {
      array.append("    {\"classpathEntry\": \"").append(occurrences.get(index))
          .append("\", \"occurrenceIndex\": ").append(index).append("}");
      array.append(index + 1 < occurrences.size() ? ",\n" : "\n  ");
    }
    array.append("]");
    return """
        {
          "mavenInvocationFingerprint": "INVOCATION_FP_PLACEHOLDER",
          "seededRepositoryPath": "%s",
          "remoteRepositories": [],
          "orderedClasspathOccurrences": %s,
          "executionPlan": ["validate"],
          "generatedSteps": [],
          "properties": {"profile": "prod"},
          "activeProfiles": ["prod"],
          "mountMap": [{"id": "ext-0", "containerPath": "/external/0"}],
          "settingsPath": "%s/settings.xml",
          "effectivePomFingerprint": "EFFECTIVE_FP_PLACEHOLDER",
          "helperVersion": "0.1.0",
          "mavenGoals": ["dependency:build-classpath"],
          "schemaVersion": "0.1.0",
          "effectivePomPath": "%s/effective-pom.xml",
          "projectPom": "%s/pom.xml"
        }
        """.formatted(seeded, array.toString(), workspace, workspace, workspace);
  }

  /** Decode helper for tests that operate on parsed maps. */
  static Map<String, Object> parseMap(String json) {
    return MavenEvidenceJson.parseObject(json);
  }
}
