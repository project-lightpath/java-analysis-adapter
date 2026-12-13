package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Strict per-field accessors for the decoded Maven coordinate-evidence
 * request object (#244): pulled behind a per-field facade so the JSON
 * codec class stays under the lint complexity ceilings (REFACTOR_244;
 * behavior identical to the previous MavenEvidenceJson helpers).
 */
final class MavenEvidenceFields {

  private MavenEvidenceFields() {}

  /** Nonblank string field of a decoded object (fail-closed, by name).
   * Blankness is the GO TrimSpace set (SWEEP_244 F3): the live VPE
   * consumer blank-checks rows and replay strings with Go semantics. */
  static String string(Map<String, Object> object, String key) {
    Object value = object.get(key);
    if (!(value instanceof String text) || MavenEvidenceGrammar.isGoBlank(text)) {
      throw new MavenEvidenceFailure("invalid_request_field",
          key + " must be a nonblank string");
    }
    return text;
  }

  /** List of nonblank strings field (fail-closed, by name; Go-blankness). */
  static List<String> strings(Map<String, Object> object, String key) {
    List<String> result = new ArrayList<>();
    for (Object value : array(object, key)) {
      if (!(value instanceof String text) || MavenEvidenceGrammar.isGoBlank(text)) {
        throw new MavenEvidenceFailure("invalid_request_field",
            key + " must contain nonblank strings");
      }
      result.add(text);
    }
    return List.copyOf(result);
  }

  /** Scalar-string-map field with nonblank keys (fail-closed, by name). */
  static Map<String, String> scalarMap(Map<String, Object> object, String key) {
    Object candidate = object.get(key);
    if (!(candidate instanceof Map<?, ?> input)) {
      throw new MavenEvidenceFailure("invalid_request_field",
          key + " must be an object of scalar strings");
    }
    Map<String, String> result = new LinkedHashMap<>();
    for (Map.Entry<?, ?> entry : input.entrySet()) {
      String entryKey = (String) entry.getKey();
      if (entryKey == null || MavenEvidenceGrammar.isGoBlank(entryKey)) {
        throw new MavenEvidenceFailure("invalid_request_field",
            key + " must not contain a blank map key");
      }
      if (!(entry.getValue() instanceof String text)) {
        throw new MavenEvidenceFailure("invalid_request_field",
            key + " must contain scalar strings");
      }
      result.put(entryKey, text);
    }
    return result;
  }

  /** Array field as an immutable list (fail-closed, by name; a null
   * ELEMENT is a coded rejection, never List.copyOf's uncoded NPE - CR3). */
  static List<Object> array(Map<String, Object> object, String key) {
    Object candidate = object.get(key);
    if (!(candidate instanceof List<?> list)) {
      throw new MavenEvidenceFailure("invalid_request_field",
          key + " must be an array");
    }
    for (Object element : list) {
      if (element == null) {
        throw new MavenEvidenceFailure("invalid_request_field",
            key + " must not contain a null element");
      }
    }
    return List.copyOf(list);
  }

  /** Object member value coerced to a string-keyed map (fail-closed). */
  static Map<String, Object> mapOf(Object value, String label) {
    if (!(value instanceof Map<?, ?> map)) {
      throw new MavenEvidenceFailure("invalid_request_field", label + " must be an object");
    }
    Map<String, Object> result = new LinkedHashMap<>();
    for (Map.Entry<?, ?> entry : map.entrySet()) {
      result.put((String) entry.getKey(), entry.getValue());
    }
    return result;
  }

  /** Exact plain-decimal integer member (fail-closed; grammar pre-checked). */
  static int integer(Object value, String label) {
    if (!(value instanceof java.math.BigInteger number)) {
      throw new MavenEvidenceFailure("invalid_request_field", label + " must be an integer");
    }
    try {
      return number.intValueExact();
    } catch (ArithmeticException error) {
      throw new MavenEvidenceFailure("invalid_request_field",
          label + " is outside the integer range", error);
    }
  }
}
