package com.projectlightpath.analysis.java;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Generated-step validation of the Maven coordinate-evidence request
 * (#244): the recovered shape rules, extracted from the request class in
 * REFACTOR_244 (behavior identical). Kind allowlist maven/non_maven; tool
 * allowlist javac/jar/copy; a maven step carries goal but never argv/tool;
 * a non_maven step carries argv and tool but never goal; id/required are
 * admitted untyped (round 4 choice); optional containers (properties or
 * argv) must be NON-EMPTY when present (F-3.4 preimage fork vs the
 * omitempty struct reference).
 */
final class MavenEvidenceSteps {

  private static final Pattern GOAL = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9_.:-]*$");
  private static final Set<String> STEP_KEYS = Set.of(
      "id", "kind", "tool", "goal", "properties", "argv", "outputRoots", "required");
  private static final Set<String> NON_MAVEN_TOOLS = Set.of("javac", "jar", "copy");

  private MavenEvidenceSteps() {}

  static Pattern goalPattern() {
    return GOAL;
  }

  /** Validate every generated step; every violation is a coded rejection. */
  static void validate(List<Object> steps) {
    for (Object item : steps) {
      Map<String, Object> step = MavenEvidenceFields.mapOf(item, "generated step");
      validateKeys(step);
      String kind = stringMember(step, "kind");
      if ("maven".equals(kind)) {
        validateMavenStep(step);
      } else if ("non_maven".equals(kind)) {
        validateNonMavenStep(step);
      } else {
        throw new MavenEvidenceFailure("invalid_generated_step",
            "generated step kind is not allowlisted: " + kind);
      }
      validatePropertiesContainer(step);
      validateOutputRoots(step);
    }
  }

  private static void validateKeys(Map<String, Object> step) {
    for (String key : step.keySet()) {
      if (!STEP_KEYS.contains(key)) {
        throw new MavenEvidenceFailure("invalid_generated_step",
            "generated step contains unknown field " + key);
      }
    }
  }

  private static void validateMavenStep(Map<String, Object> step) {
    if (step.containsKey("argv") || step.containsKey("tool")) {
      throw new MavenEvidenceFailure("invalid_generated_step",
          "a maven generated step must not carry argv or tool");
    }
    String goal = stringMember(step, "goal");
    if (!GOAL.matcher(goal).matches()) {
      throw new MavenEvidenceFailure("invalid_generated_step",
          "maven generated step goal does not match the goal token pattern: " + goal);
    }
  }

  /**
   * The F-3.4 empty-container check covers BOTH kinds (CR6): a present-but-
   * empty properties object is a fingerprint preimage fork vs the omitted
   * member on either kind; a step with no properties stays valid.
   */
  private static void validatePropertiesContainer(Map<String, Object> step) {
    if (!step.containsKey("properties")) {
      return;
    }
    Object candidate = step.get("properties");
    if (!(candidate instanceof Map<?, ?> input) || input.isEmpty()) {
      throw new MavenEvidenceFailure("invalid_generated_step",
          "generated step properties must not be an empty container");
    }
    scalarMapMember(step, "properties");
  }

  private static void validateNonMavenStep(Map<String, Object> step) {
    String tool = stringMember(step, "tool");
    if (!NON_MAVEN_TOOLS.contains(tool)) {
      throw new MavenEvidenceFailure("invalid_generated_step",
          "non-maven generated step tool is not allowlisted: " + tool);
    }
    if (!step.containsKey("argv")) {
      throw new MavenEvidenceFailure("invalid_generated_step",
          "a non_maven generated step requires argv");
    }
    List<Object> argv = MavenEvidenceFields.array(step, "argv");
    if (argv.isEmpty()) {
      throw new MavenEvidenceFailure("invalid_generated_step",
          "non_maven generated step argv must be a non-empty array");
    }
    for (Object argument : argv) {
      if (!(argument instanceof String text) || MavenEvidenceGrammar.isGoBlank(text)) {
        throw new MavenEvidenceFailure("invalid_generated_step",
            "non_maven generated step argv must contain nonblank strings");
      }
    }
    if (step.containsKey("goal")) {
      throw new MavenEvidenceFailure("invalid_generated_step",
          "a non_maven generated step must not carry goal");
    }
  }

  private static void validateOutputRoots(Map<String, Object> step) {
    List<Object> roots = MavenEvidenceFields.array(step, "outputRoots");
    if (roots.isEmpty()) {
      throw new MavenEvidenceFailure("invalid_generated_step",
          "generated step outputRoots must be a non-empty array");
    }
    for (Object root : roots) {
      if (!(root instanceof String text) || MavenEvidenceGrammar.isGoBlank(text)) {
        throw new MavenEvidenceFailure("invalid_generated_step",
            "generated step outputRoots must contain nonblank strings");
      }
    }
  }

  private static String stringMember(Map<String, Object> map, String key) {
    Object value = map.get(key);
    if (!(value instanceof String text) || MavenEvidenceGrammar.isGoBlank(text)) {
      throw new MavenEvidenceFailure("invalid_generated_step",
          key + " must be a nonblank string in a generated step");
    }
    return text;
  }

  private static void scalarMapMember(Map<String, Object> map, String key) {
    Object candidate = map.get(key);
    if (!(candidate instanceof Map<?, ?> input)) {
      throw new MavenEvidenceFailure("invalid_generated_step",
          key + " must be an object of scalar strings in a generated step");
    }
    for (Map.Entry<?, ?> entry : input.entrySet()) {
      String entryKey = (String) entry.getKey();
      if (entryKey == null || MavenEvidenceGrammar.isGoBlank(entryKey)) {
        throw new MavenEvidenceFailure("invalid_generated_step",
            key + " must not contain a blank map key in a generated step");
      }
      if (!(entry.getValue() instanceof String)) {
        throw new MavenEvidenceFailure("invalid_generated_step",
            key + " must contain scalar strings in a generated step");
      }
    }
  }
}
