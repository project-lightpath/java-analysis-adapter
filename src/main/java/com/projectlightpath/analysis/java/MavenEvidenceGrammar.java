package com.projectlightpath.analysis.java;

/**
 * The lexical number-grammar guard of the Maven coordinate-evidence wire
 * decode (#244, PLAN-244 F14/F-3.3): Jackson reports tokenizer-level number
 * errors on whatever token read happens to prefetch them, losing the
 * containing field name, so number tokens are grammar-checked lexically
 * BEFORE parsing. The guard scans number tokens outside strings with a
 * field-name context stack: every violation of {@code 0|[1-9][0-9]*} is a
 * per-field by-name rejection, so the accepted set is exactly the tokens
 * whose canonical rendering equals their text.
 */
final class MavenEvidenceGrammar {

  private MavenEvidenceGrammar() {}

  /** Reject any number token outside the plain-decimal grammar, by field name. */
  static void enforceNumberGrammar(String json) {
    Scan scan = new Scan(json);
    scan.run();
  }

  /**
   * Go's strings.TrimSpace whitespace set (SWEEP_244 F3): the LIVE VPE
   * consumer blank-checks manifest rows and replay strings with TrimSpace,
   * so wire-string blankness on this side must use the same set, not
   * Character.isWhitespace/isBlank. Two divergences pinned by cells:
   * NBSP-only (Java non-blank) is BLANK here; U+001C-U+001F (Java blank)
   * are NOT blank here.
   */
  static boolean isGoWhitespace(char value) {
    if (value == '\t' || value == '\n' || value == 0x0B || value == 0x0C
        || value == '\r' || value == ' ') {
      return true;
    }
    return value == 0x00A0
        || value == 0x1680
        || (value >= 0x2000 && value <= 0x200A)
        || value == 0x2028
        || value == 0x2029
        || value == 0x202F
        || value == 0x205F
        || value == 0x3000
        || value == 0x0085;
  }

  /** The string contains a surrogate that has no pairing partner (F4). */
  static boolean hasUnpairedSurrogate(String value) {
    if (value == null) {
      return false;
    }
    boolean pendingHigh = false;
    for (int index = 0; index < value.length(); index++) {
      char current = value.charAt(index);
      if (Character.isHighSurrogate(current)) {
        if (pendingHigh) {
          return true;
        }
        pendingHigh = true;
      } else if (Character.isLowSurrogate(current)) {
        if (!pendingHigh) {
          return true;
        }
        pendingHigh = false;
      } else {
        if (pendingHigh) {
          return true;
        }
        pendingHigh = false;
      }
    }
    return pendingHigh;
  }

  /** True when the string is empty or every character is Go-blank. */
  static boolean isGoBlank(String value) {
    if (value == null || value.isEmpty()) {
      return true;
    }
    for (int index = 0; index < value.length(); index++) {
      if (!isGoWhitespace(value.charAt(index))) {
        return false;
      }
    }
    return true;
  }

  private static final class Scan {
    private final String json;
    private final java.util.ArrayDeque<String> fieldNameStack = new java.util.ArrayDeque<>();
    private String currentField = "<document>";
    private int position;

    Scan(String json) {
      this.json = json;
      fieldNameStack.push(currentField);
    }

    void run() {
      while (position < json.length()) {
        char current = json.charAt(position);
        if (current == '{') {
          fieldNameStack.push(currentField);
          currentField = "<document>";
          position++;
        } else if (current == '}') {
          closeObject();
        } else if (current == '"') {
          scanString();
        } else if (isNumberStart(current)) {
          scanNumber();
        } else {
          position++;
        }
      }
    }

    private void closeObject() {
      if (fieldNameStack.size() > 1) {
        currentField = fieldNameStack.pop();
      }
      position++;
    }

    private void scanString() {
      int end = stringEnd(json, position);
      if (end <= position) {
        throw new MavenEvidenceFailure("invalid_json",
            "an unterminated JSON string literal at offset " + position);
      }
      String text = json.substring(position + 1, end);
      int after = skipWhitespace(json, end + 1);
      if (after < json.length() && json.charAt(after) == ':') {
        currentField = text;
      }
      position = after <= end ? end + 1 : after;
    }

    private void scanNumber() {
      int end = position;
      while (end < json.length() && "+-.eE0123456789".indexOf(json.charAt(end)) >= 0) {
        end++;
      }
      String token = json.substring(position, end);
      if (!token.matches("0|[1-9][0-9]*")) {
        throw new MavenEvidenceFailure("invalid_request_field",
            currentField + ": number tokens must match 0|[1-9][0-9]*, was " + token);
      }
      position = end;
    }

    private static boolean isNumberStart(char current) {
      return current == '-' || current == '+' || current == '.'
          || (current >= '0' && current <= '9');
    }

    private static int stringEnd(String json, int start) {
      int index = start + 1;
      while (index < json.length()) {
        char current = json.charAt(index);
        if (current == '\\') {
          index += 2;
        } else if (current == '"') {
          return index;
        } else {
          index++;
        }
      }
      return json.length() - 1;
    }

    private static int skipWhitespace(String json, int start) {
      int index = start;
      while (index < json.length() && Character.isWhitespace(json.charAt(index))) {
        index++;
      }
      return index;
    }
  }
}
