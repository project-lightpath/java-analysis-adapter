package com.projectlightpath.analysis.java;

import java.util.List;
import java.util.Map;

/**
 * Strict decode and canonical stringify of the Maven coordinate-evidence
 * wire JSON (#244). Decode is grammar-checked fail-closed (duplicate keys,
 * trailing tokens, unknown/missing fields, nulls, non-plain integer tokens
 * and blank strings are all coded rejections); stringify produces the owned
 * canonical form (byte-sorted object keys, Java-reference escaping without
 * HTML escapes - PLAN-244 D6).
 */
final class MavenEvidenceJson {

  private MavenEvidenceJson() {}

  /** Parse one JSON object into a field-ordered map, enforcing the wire grammar. */
  static Map<String, Object> parseObject(String json) {
    throw new UnsupportedOperationException("RED_244 stub");
  }

  /** Render the value in the owned canonical JSON form. */
  static String stringify(Object value) {
    throw new UnsupportedOperationException("RED_244 stub");
  }

  /** UTF-8 bytes of the canonical form (the fingerprint preimage unit). */
  static byte[] canonicalBytes(Object value) {
    throw new UnsupportedOperationException("RED_244 stub");
  }

  /** Nonblank string field of a decoded object (fail-closed). */
  static String string(Map<String, Object> object, String key) {
    throw new UnsupportedOperationException("RED_244 stub");
  }

  /** List of nonblank strings field (fail-closed). */
  static List<String> strings(Map<String, Object> object, String key) {
    throw new UnsupportedOperationException("RED_244 stub");
  }

  /** Scalar-string-map field with nonblank keys (fail-closed). */
  static Map<String, String> scalarMap(Map<String, Object> object, String key) {
    throw new UnsupportedOperationException("RED_244 stub");
  }
}
