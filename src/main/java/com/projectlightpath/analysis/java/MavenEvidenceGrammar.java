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
