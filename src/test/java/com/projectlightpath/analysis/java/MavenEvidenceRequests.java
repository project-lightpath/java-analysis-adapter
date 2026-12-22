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
   * JSON text escaping for fixture interpolation (CR12/F6): a tmpdir (or a
   * caller-named fixture directory) may contain {@code "} or {@code \}, and
   * an unescaped value would corrupt the fixture JSON before any production
   * code runs.
   */
  static String jsonEscape(String value) {
    return value.replace("\\", "\\\\").replace("\"", "\\\"");
  }

  /**
   * A structurally valid request over the given environment (standard
   * fixture POM): one direct-jar occurrence when {@code entries} is empty.
   * Path slots interpolate through SENTINEL replacement (never
   * {@code String.format}: a tmpdir containing {@code %} would break the
   * builder before escaping matters - REVIEW_244_3 F6) and every
   * interpolated value is JSON-escaped.
   */
  static String validFor(MavenEvidenceTestEnvironment env, List<String> entries)
      throws IOException {
    String workspace = MavenEvidenceTestEnvironment.canonical(env.workspace());
    String seeded = MavenEvidenceTestEnvironment.canonical(env.seededRepository());
    List<String> occurrences = entries.isEmpty()
        ? List.of(MavenEvidenceTestEnvironment.canonical(env.directJar()))
        : entries;
    return requestJson(workspace, seeded, occurrencesJson(occurrences));
  }

  /** A valid request whose occurrence list is EXACTLY empty (the
   * e1-negative cell needs a zero-row success, and the default of
   * validFor is the single direct jar). */
  static String validForNoOccurrences(MavenEvidenceTestEnvironment env)
      throws IOException {
    return requestJson(
        MavenEvidenceTestEnvironment.canonical(env.workspace()),
        MavenEvidenceTestEnvironment.canonical(env.seededRepository()),
        "[]");
  }

  /**
   * Replace the COMPLETE settingsPath JSON value with a PRE-ESCAPED raw
   * JSON string fragment (no escaping applied - W13's positive arm must
   * inject the raw {@code \u001F} escape sequence so the DECODED value is
   * the control character itself, not a 6-char literal; a jsonEscape'd
   * backslash would test nothing). REVIEW_244_3 R2-F1.
   */
  static String withRawSettingsValue(String request, String rawJsonValue) {
    return request.replaceFirst("\"settingsPath\": \"[^\"]*\"",
        java.util.regex.Matcher.quoteReplacement(
            "\"settingsPath\": \"" + rawJsonValue + "\""));
  }

  /**
   * Replace the COMPLETE settingsPath JSON value with an arbitrary string
   * (escaped here) - the W13' rewrite replaces the whole value, never a
   * prefix (the round-3 probe showed prefix insertion dies in the lexical
   * number-grammar guard with a misleading message). The replacement is
   * quote-escaped: jsonEscape covers backslash and quote but a value
   * containing '$' would otherwise become a regex backreference
   * (REVIEW_244_3 R-F9).
   */
  static String withSettingsValue(String request, String value) {
    return withRawSettingsValue(request, jsonEscape(value));
  }

  private static String occurrencesJson(List<String> occurrences) {
    StringBuilder array = new StringBuilder("[\n");
    for (int index = 0; index < occurrences.size(); index++) {
      array.append("            {\"classpathEntry\": \"")
          .append(jsonEscape(occurrences.get(index)))
          .append("\", \"occurrenceIndex\": ").append(index).append("}");
      array.append(index + 1 < occurrences.size() ? ",\n" : "\n          ");
    }
    array.append("]");
    return array.toString();
  }

  /** PLAN-269 round-13 full sweep: ALL tokens substitute in a SINGLE
   *  pass — a workspace path containing a token literal cannot corrupt the
   *  document (the sequential .replace chain re-scanned replacements).
   *  Package-private since S2 (issue #372): BootAndCandidateLaneTest's
   *  context-document integration cell drives THIS implementation — the
   *  real production-side single-pass contract — instead of a lane-local
   *  copy that would pin nothing. */
  static String fillTokens(String template, java.util.Map<String, String> tokens) {
    java.util.regex.Matcher matcher = java.util.regex.Pattern
        .compile("@([A-Z]+)@").matcher(template);
    StringBuilder out = new StringBuilder();
    while (matcher.find()) {
      String replacement = tokens.get(matcher.group(1));
      matcher.appendReplacement(out, java.util.regex.Matcher.quoteReplacement(
          replacement == null ? matcher.group(0) : replacement));
    }
    matcher.appendTail(out);
    return out.toString();
  }

  private static String requestJson(String workspace, String seeded, String occurrences) {
    String requestTemplate = """
        {
          "schemaVersion": "0.1.0",
          "helperVersion": "0.1.0",
          "projectPom": "@WORKSPACE@/pom.xml",
          "effectivePomPath": "@WORKSPACE@/effective-pom.xml",
          "effectivePomFingerprint": "EFFECTIVE_FP_PLACEHOLDER",
          "orderedClasspathOccurrences": @OCCURRENCES@,
          "activeProfiles": ["prod"],
          "properties": {"profile": "prod"},
          "mavenGoals": ["dependency:build-classpath"],
          "generatedSteps": [],
          "executionPlan": ["validate"],
          "settingsPath": "@WORKSPACE@/settings.xml",
          "seededRepositoryPath": "@SEEDED@",
          "remoteRepositories": [],
          "mountMap": [{"id": "ext-0", "containerPath": "/external/0"}],
          "mavenInvocationFingerprint": "INVOCATION_FP_PLACEHOLDER"
        }
        """;
    java.util.Map<String, String> tokens = new java.util.HashMap<>();
    tokens.put("WORKSPACE", jsonEscape(workspace));
    tokens.put("SEEDED", jsonEscape(seeded));
    tokens.put("OCCURRENCES", occurrences);
    return fillTokens(requestTemplate, tokens);
  }

  /** The fixture effective POM for the given environment. */
  static void writeFixtureEffectivePom(MavenEvidenceTestEnvironment env) throws IOException {
    String workspace = MavenEvidenceTestEnvironment.canonical(env.workspace());
    String seeded = MavenEvidenceTestEnvironment.canonical(env.seededRepository());
    String effectivePomTemplate = """
        <?xml version="1.0" encoding="utf-8"?>
        <project xmlns="http://maven.apache.org/POM/4.0.0">
          <modelVersion>4.0.0</modelVersion>
          <groupId>com.example</groupId>
          <artifactId>fixture</artifactId>
          <version>1.0.0</version>
          <build>
            <directory>@WORKSPACE@/target</directory>
          </build>
          <repositories>
            <repository>
              <id>seeded</id>
              <url>file:@SEEDED@</url>
            </repository>
          </repositories>
        </project>
        """;
    java.util.Map<String, String> tokens = new java.util.HashMap<>();
    tokens.put("WORKSPACE", workspace);
    tokens.put("SEEDED", seeded);
    env.writeEffectivePom(fillTokens(effectivePomTemplate, tokens));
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
      array.append("    {\"classpathEntry\": \"")
          .append(jsonEscape(occurrences.get(index)))
          .append("\", \"occurrenceIndex\": ").append(index).append("}");
      array.append(index + 1 < occurrences.size() ? ",\n" : "\n  ");
    }
    array.append("]");
    String reorderedTemplate = """
        {
          "mavenInvocationFingerprint": "INVOCATION_FP_PLACEHOLDER",
          "seededRepositoryPath": "@SEEDED@",
          "remoteRepositories": [],
          "orderedClasspathOccurrences": @OCCURRENCES@,
          "executionPlan": ["validate"],
          "generatedSteps": [],
          "properties": {"profile": "prod"},
          "activeProfiles": ["prod"],
          "mountMap": [{"id": "ext-0", "containerPath": "/external/0"}],
          "settingsPath": "@WORKSPACE@/settings.xml",
          "effectivePomFingerprint": "EFFECTIVE_FP_PLACEHOLDER",
          "helperVersion": "0.1.0",
          "mavenGoals": ["dependency:build-classpath"],
          "schemaVersion": "0.1.0",
          "effectivePomPath": "@WORKSPACE@/effective-pom.xml",
          "projectPom": "@WORKSPACE@/pom.xml"
        }
        """;
    java.util.Map<String, String> tokens = new java.util.HashMap<>();
    tokens.put("WORKSPACE", jsonEscape(workspace));
    tokens.put("SEEDED", jsonEscape(seeded));
    tokens.put("OCCURRENCES", array.toString());
    return fillTokens(reorderedTemplate, tokens);
  }

  /** Decode helper for tests that operate on parsed maps. */
  static Map<String, Object> parseMap(String json) {
    return MavenEvidenceJson.parseObject(json);
  }
}
