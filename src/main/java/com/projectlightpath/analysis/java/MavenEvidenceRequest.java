package com.projectlightpath.analysis.java;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The validated 16-field helper request (#244). Modeled as the decoded map
 * plus typed accessors - not a wide record (PLAN-244 F-3.8: the recovered
 * 15-component record trips PMD ExcessiveParameterList). Validation is
 * fail-closed at decode: every field is checked by name, classpath
 * occurrences must be position-stable and SELF-CANONICAL (F-3.1),
 * profiles sorted-unique byte-wise, mounts sorted-by-ID with
 * {@code /external/<index>} paths, and generated steps follow the recovered
 * shape rules (delegated to {@link MavenEvidenceSteps} in REFACTOR_244).
 */
final class MavenEvidenceRequest {

  /** One ordered classpath occurrence as supplied on the wire (verbatim). */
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
    if (!object.keySet().equals(MavenEvidenceWire.REQUEST_FIELDS)) {
      Set<String> unknown = new HashSet<>(object.keySet());
      unknown.removeAll(MavenEvidenceWire.REQUEST_FIELDS);
      Set<String> missing = new HashSet<>(MavenEvidenceWire.REQUEST_FIELDS);
      missing.removeAll(object.keySet());
      throw new MavenEvidenceFailure("invalid_request_fields",
          "unknown=" + unknown + " missing=" + missing);
    }
    validateIdentity(object);
    validateOccurrences(object);
    validateProfiles(object);
    MavenEvidenceFields.scalarMap(object, "properties");
    validateGoals(object);
    MavenEvidenceSteps.validate(MavenEvidenceFields.array(object, "generatedSteps"));
    MavenEvidenceFields.strings(object, "executionPlan");
    MavenEvidenceFields.string(object, "settingsPath");
    MavenEvidenceFields.string(object, "seededRepositoryPath");
    MavenEvidenceFields.strings(object, "remoteRepositories");
    validateMountMap(object);
    MavenEvidenceFields.string(object, "mavenInvocationFingerprint");
    MavenEvidenceFields.string(object, "projectPom");
    MavenEvidenceFields.string(object, "effectivePomPath");
    MavenEvidenceFields.string(object, "effectivePomFingerprint");
    return new MavenEvidenceRequest(new LinkedHashMap<>(object));
  }

  private static void validateIdentity(Map<String, Object> object) {
    if (!MavenEvidenceWire.SCHEMA_VERSION.equals(
            MavenEvidenceFields.string(object, "schemaVersion"))
        || !MavenEvidenceWire.HELPER_VERSION.equals(
            MavenEvidenceFields.string(object, "helperVersion"))) {
      throw new MavenEvidenceFailure("unsupported_request_version",
          "request schema/helper version is unsupported");
    }
  }

  private static void validateOccurrences(Map<String, Object> object) {
    int index = 0;
    for (Object item : MavenEvidenceFields.array(object, "orderedClasspathOccurrences")) {
      Map<String, Object> value = MavenEvidenceFields.mapOf(
          item, "orderedClasspathOccurrences entry");
      if (!value.keySet().equals(Set.of("classpathEntry", "occurrenceIndex"))) {
        throw new MavenEvidenceFailure("invalid_request_field",
            "orderedClasspathOccurrences entry has unknown or missing fields: "
                + value.keySet());
      }
      String entry = MavenEvidenceFields.string(value, "classpathEntry");
      int occurrenceIndex = MavenEvidenceFields.integer(
          value.get("occurrenceIndex"), "occurrenceIndex");
      if (occurrenceIndex != index) {
        throw new MavenEvidenceFailure("invalid_request_field",
            "occurrenceIndex " + occurrenceIndex + " is not position-stable at " + index);
      }
      admitClasspathEntry(entry);
      index++;
    }
  }

  private static void admitClasspathEntry(String entry) {
    if (entry.contains("*")) {
      throw new MavenEvidenceFailure("invalid_request_field",
          "orderedClasspathOccurrences classpathEntry must not contain a wildcard: " + entry);
    }
    if (entry.contains("\\")) {
      throw new MavenEvidenceFailure("invalid_request_field",
          "orderedClasspathOccurrences classpathEntry must be a self-canonical "
              + "POSIX spelling without backslashes: " + entry);
    }
    Path path;
    try {
      path = Path.of(entry);
    } catch (java.nio.file.InvalidPathException error) {
      throw new MavenEvidenceFailure("invalid_request_field",
          "orderedClasspathOccurrences classpathEntry is not a valid path: " + entry, error);
    }
    if (!path.isAbsolute()) {
      throw new MavenEvidenceFailure("invalid_request_field",
          "orderedClasspathOccurrences classpathEntry must not be relative: " + entry);
    }
    if (!path.normalize().toString().equals(entry)) {
      throw new MavenEvidenceFailure("invalid_request_field",
          "orderedClasspathOccurrences classpathEntry must be self-canonical: " + entry);
    }
  }

  private static void validateProfiles(Map<String, Object> object) {
    List<String> profiles = MavenEvidenceFields.strings(object, "activeProfiles");
    List<String> sorted = new ArrayList<>(profiles);
    sorted.sort(MavenEvidenceJson.byteOrder());
    if (!sorted.equals(profiles) || new HashSet<>(profiles).size() != profiles.size()) {
      throw new MavenEvidenceFailure("invalid_profiles",
          "activeProfiles must be byte-sorted and unique");
    }
  }

  private static void validateGoals(Map<String, Object> object) {
    List<String> goals = MavenEvidenceFields.strings(object, "mavenGoals");
    if (goals.isEmpty() || goals.stream().anyMatch(
            goal -> !MavenEvidenceSteps.goalPattern().matcher(goal).matches())) {
      throw new MavenEvidenceFailure("invalid_goals",
          "mavenGoals must contain non-empty goal tokens matching "
              + MavenEvidenceSteps.goalPattern().pattern());
    }
  }

  private static void validateMountMap(Map<String, Object> object) {
    int index = 0;
    String previousId = null;
    for (Object item : MavenEvidenceFields.array(object, "mountMap")) {
      Map<String, Object> mount = MavenEvidenceFields.mapOf(item, "mountMap element");
      if (!mount.keySet().equals(Set.of("id", "containerPath"))) {
        throw new MavenEvidenceFailure("invalid_mount_map",
            "mountMap element has unknown or missing fields: " + mount.keySet());
      }
      String id = MavenEvidenceFields.string(mount, "id");
      String containerPath = MavenEvidenceFields.string(mount, "containerPath");
      if (previousId != null
          && MavenEvidenceJson.byteOrder().compare(previousId, id) >= 0) {
        throw new MavenEvidenceFailure("invalid_mount_map",
            "mountMap must be byte-sorted by id");
      }
      if (!containerPath.equals("/external/" + index)) {
        throw new MavenEvidenceFailure("invalid_mount_map",
            "mountMap containerPath must be exactly /external/" + index + ": " + containerPath);
      }
      previousId = id;
      index++;
    }
  }

  /** The decoded request map (the invocation-fingerprint preimage source). */
  Map<String, Object> original() {
    return original;
  }

  String projectPom() {
    return MavenEvidenceFields.string(original, "projectPom");
  }

  String effectivePomPath() {
    return MavenEvidenceFields.string(original, "effectivePomPath");
  }

  String effectivePomFingerprint() {
    return MavenEvidenceFields.string(original, "effectivePomFingerprint");
  }

  String invocationFingerprint() {
    return MavenEvidenceFields.string(original, "mavenInvocationFingerprint");
  }

  String settingsPath() {
    return MavenEvidenceFields.string(original, "settingsPath");
  }

  String seededRepositoryPath() {
    return MavenEvidenceFields.string(original, "seededRepositoryPath");
  }

  List<String> activeProfiles() {
    return MavenEvidenceFields.strings(original, "activeProfiles");
  }

  List<String> goals() {
    return MavenEvidenceFields.strings(original, "mavenGoals");
  }

  List<String> executionPlan() {
    return MavenEvidenceFields.strings(original, "executionPlan");
  }

  List<String> remoteRepositories() {
    return MavenEvidenceFields.strings(original, "remoteRepositories");
  }

  Map<String, String> properties() {
    return MavenEvidenceFields.scalarMap(original, "properties");
  }

  List<Occurrence> occurrences() {
    List<Occurrence> result = new ArrayList<>();
    for (Object item : MavenEvidenceFields.array(original, "orderedClasspathOccurrences")) {
      Map<String, Object> value = MavenEvidenceFields.mapOf(
          item, "orderedClasspathOccurrences entry");
      result.add(new Occurrence(
          MavenEvidenceFields.string(value, "classpathEntry"),
          MavenEvidenceFields.integer(value.get("occurrenceIndex"), "occurrenceIndex")));
    }
    return List.copyOf(result);
  }
}
