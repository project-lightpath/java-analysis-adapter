package com.projectlightpath.analysis.java;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonParseException;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Strict decode and canonical stringify of the Maven coordinate-evidence
 * wire JSON (#244). Decode is grammar-checked fail-closed: duplicate keys,
 * trailing tokens, non-object documents, and any number token outside the
 * plain-decimal-integer grammar {@code 0|[1-9][0-9]*} are coded rejections
 * (the number grammar is enforced lexically by {@link MavenEvidenceGrammar}
 * because Jackson loses the containing field name on tokenizer-level number
 * errors). Stringify produces the owned canonical form: byte-sorted object
 * keys, Java-reference escaping with NO HTML escapes (PLAN-244 D6). The
 * per-field accessors live in {@link MavenEvidenceFields} (REFACTOR_244).
 */
final class MavenEvidenceJson {

  private static final JsonFactory FACTORY = new JsonFactory();

  private static final Comparator<String> BYTE_ORDER = Comparator
      .comparing(string -> string.getBytes(StandardCharsets.UTF_8),
          MavenEvidenceJson::compareBytes);

  private MavenEvidenceJson() {}

  /** Parse one JSON object into a field-ordered map, enforcing the wire grammar. */
  static Map<String, Object> parseObject(String json) {
    MavenEvidenceGrammar.enforceNumberGrammar(json);
    JsonParser parser;
    try {
      parser = FACTORY.createParser(json);
    } catch (IOException error) {
      throw new MavenEvidenceFailure("invalid_json",
          "cannot open the JSON document", error);
    }
    try {
      return parseTree(parser);
    } catch (JsonParseException error) {
      throw new MavenEvidenceFailure("invalid_json", error.getMessage(), error);
    } catch (IOException error) {
      throw new MavenEvidenceFailure("invalid_json",
          "cannot read the JSON document", error);
    } finally {
      closeQuietly(parser);
    }
  }

  private static Map<String, Object> parseTree(JsonParser parser) throws IOException {
    Map<String, Object> result = parseValue(parser);
    if (parser.nextToken() != null) {
      throw new MavenEvidenceFailure("invalid_json", "trailing JSON after the document");
    }
    return result;
  }

  private static void closeQuietly(JsonParser parser) {
    try {
      parser.close();
    } catch (IOException closeError) {
      throw new IllegalStateException("cannot close the JSON parser", closeError);
    }
  }

  private static Map<String, Object> parseValue(JsonParser parser) throws IOException {
    JsonToken token = parser.nextToken();
    if (token != JsonToken.START_OBJECT) {
      throw new MavenEvidenceFailure("invalid_json", "request must be one JSON object");
    }
    return parseObjectTree(parser, "$");
  }

  private static Map<String, Object> parseObjectTree(JsonParser parser, String where)
      throws IOException {
    Map<String, Object> result = new LinkedHashMap<>();
    Set<String> seen = new HashSet<>();
    while (true) {
      JsonToken token = parser.nextToken();
      if (token == JsonToken.END_OBJECT) {
        return result;
      }
      if (token != JsonToken.FIELD_NAME) {
        throw new MavenEvidenceFailure("invalid_json", "expected a JSON object member");
      }
      String key = parser.currentName();
      if (MavenEvidenceGrammar.hasUnpairedSurrogate(key)) {
        throw new MavenEvidenceFailure("invalid_request_field",
            "JSON object member name contains an unpaired surrogate");
      }
      if (!seen.add(key)) {
        throw new MavenEvidenceFailure("duplicate_json_key",
            "duplicate JSON object key " + key);
      }
      result.put(key, parseMember(parser, key));
    }
  }

  private static Object parseMember(JsonParser parser, String key) throws IOException {
    JsonToken token;
    try {
      token = parser.nextToken();
    } catch (JsonParseException error) {
      // After the number-grammar guard, any tokenizer error here is a
      // STRUCTURAL defect in this member's value.
      throw new MavenEvidenceFailure("invalid_json",
          key + ": invalid JSON value - " + error.getMessage(), error);
    }
    return switch (token) {
      case VALUE_STRING -> stringToken(parser, key);
      case VALUE_NUMBER_INT -> integerToken(parser);
      case VALUE_TRUE -> Boolean.TRUE;
      case VALUE_FALSE -> Boolean.FALSE;
      case VALUE_NULL -> null;
      case START_OBJECT -> parseObjectTree(parser, key);
      case START_ARRAY -> parseArray(parser, key);
      case VALUE_NUMBER_FLOAT -> throw new MavenEvidenceFailure("invalid_request_field",
          key + ": number tokens must match 0|[1-9][0-9]*, was " + parser.getText());
      default -> throw new MavenEvidenceFailure("invalid_json",
          key + ": unexpected JSON token");
    };
  }

  /**
   * A decoded string token: a lone surrogate is a coded rejection, not a
   * silent '?' byte in the fingerprint preimage (F4: UTF-8 encoding turns
   * an unpaired surrogate into byte 3f, colliding with a literal '?').
   */
  private static String stringToken(JsonParser parser, String context)
      throws IOException {
    String text = parser.getText();
    if (MavenEvidenceGrammar.hasUnpairedSurrogate(text)) {
      throw new MavenEvidenceFailure("invalid_request_field",
          context + ": string contains an unpaired surrogate");
    }
    return text;
  }

  private static BigInteger integerToken(JsonParser parser) throws IOException {
    String text = parser.getText();
    if (text == null || !text.matches("0|[1-9][0-9]*")) {
      throw new MavenEvidenceFailure("invalid_json",
          "number tokens must match 0|[1-9][0-9]*, was " + text);
    }
    return new BigInteger(text);
  }

  private static List<Object> parseArray(JsonParser parser, String where) throws IOException {
    List<Object> result = new ArrayList<>();
    while (true) {
      JsonToken token = parser.nextToken();
      if (token == JsonToken.END_ARRAY) {
        return result;
      }
      if (token == JsonToken.START_OBJECT) {
        result.add(parseObjectTree(parser, where));
      } else if (token == JsonToken.START_ARRAY) {
        result.add(parseArray(parser, where));
      } else {
        result.add(parseScalar(parser, token, where));
      }
    }
  }

  private static Object parseScalar(JsonParser parser, JsonToken token, String where)
      throws IOException {
    switch (token) {
      case VALUE_STRING:
        return stringToken(parser, where);
      case VALUE_NUMBER_INT:
        return integerToken(parser);
      case VALUE_TRUE:
        return Boolean.TRUE;
      case VALUE_FALSE:
        return Boolean.FALSE;
      case VALUE_NULL:
        return null;
      default:
        throw new MavenEvidenceFailure("invalid_json",
            where + ": unexpected JSON token " + token);
    }
  }

  /** Render the value in the owned canonical JSON form. */
  static String stringify(Object value) {
    StringBuilder output = new StringBuilder();
    write(value, output);
    return output.toString();
  }

  /** UTF-8 bytes of the canonical form (the fingerprint preimage unit). */
  static byte[] canonicalBytes(Object value) {
    return stringify(value).getBytes(StandardCharsets.UTF_8);
  }

  private static void write(Object value, StringBuilder output) {
    if (value == null) {
      output.append("null");
    } else if (value instanceof String string) {
      output.append('"').append(escapeJson(string)).append('"');
    } else if (value instanceof Boolean bool) {
      output.append(bool);
    } else if (value instanceof BigInteger number) {
      output.append(number.toString());
    } else if (value instanceof Integer || value instanceof Long) {
      // Response wire ints are Java ints: plain decimal by construction
      // (F14 governs DECODE tokens; the canonical writer renders them
      // verbatim).
      output.append(value);
    } else if (value instanceof Number number) {
      throw new IllegalArgumentException(
          "only plain-decimal integers are canonical, was " + number);
    } else if (value instanceof Map<?, ?> map) {
      writeObject(map, output);
    } else if (value instanceof List<?> list) {
      writeArray(list, output);
    } else {
      throw new IllegalArgumentException("unsupported JSON value " + value.getClass());
    }
  }

  private static void writeObject(Map<?, ?> map, StringBuilder output) {
    List<String> keys = new ArrayList<>();
    for (Object key : map.keySet()) {
      keys.add((String) key);
    }
    keys.sort(BYTE_ORDER);
    output.append('{');
    for (int index = 0; index < keys.size(); index++) {
      if (index > 0) {
        output.append(',');
      }
      String key = keys.get(index);
      output.append('"').append(escapeJson(key)).append('"').append(':');
      write(map.get(key), output);
    }
    output.append('}');
  }

  private static void writeArray(List<?> list, StringBuilder output) {
    output.append('[');
    for (int index = 0; index < list.size(); index++) {
      if (index > 0) {
        output.append(',');
      }
      write(list.get(index), output);
    }
    output.append(']');
  }

  /**
   * D6 escaping: {@code "}, backslash, and control characters only. No HTML
   * escaping of {@code <}, {@code >}, {@code &}; U+2028/U+2029 pass through
   * raw (the deleted Go encoder escaped both - the documented divergence).
   */
  private static String escapeJson(String value) {
    if (MavenEvidenceGrammar.hasUnpairedSurrogate(value)) {
      // REVIEW_244_3 R-F7: the RESPONSE side of the F4 preimage collision
      // gets its own code so a seeded-source string can never masquerade
      // as a request defect in the diagnostic.
      throw new MavenEvidenceFailure("invalid_response_value",
          "the canonical JSON writer refuses an unpaired surrogate");
    }
    StringBuilder output = new StringBuilder(value.length());
    for (int index = 0; index < value.length(); index++) {
      char current = value.charAt(index);
      switch (current) {
        case '"' -> output.append("\\\"");
        case '\\' -> output.append("\\\\");
        case '\b' -> output.append("\\b");
        case '\f' -> output.append("\\f");
        case '\n' -> output.append("\\n");
        case '\r' -> output.append("\\r");
        case '\t' -> output.append("\\t");
        default -> {
          if (current < 0x20) {
            output.append(String.format("\\u%04x", (int) current));
          } else {
            output.append(current);
          }
        }
      }
    }
    return output.toString();
  }

  static int compareBytes(byte[] left, byte[] right) {
    int limit = Math.min(left.length, right.length);
    for (int index = 0; index < limit; index++) {
      int first = Byte.toUnsignedInt(left[index]);
      int second = Byte.toUnsignedInt(right[index]);
      if (first != second) {
        return Integer.compare(first, second);
      }
    }
    return Integer.compare(left.length, right.length);
  }

  static Comparator<String> byteOrder() {
    return BYTE_ORDER;
  }
}
