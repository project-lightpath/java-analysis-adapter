package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.List;

/** Offset-preserving lexical operations used by the source-backed metadata scanner. */
final class JavaSourceText {
  private JavaSourceText() {}

  /**
   * The caller's replacement for one ELIGIBLE escape (the four hex
   * digits start at {@code hexStart}), or NULL to leave the escape
   * unchanged — shared by the B3 consult's neutralize (the one-char
   * value substitute) and PermitsAstIndex's line-terminator fold
   * (the terminator + length-preserving padding).
   */
  @FunctionalInterface
  interface EligibleEscapeTransform {
    CharSequence replacement(String source, int hexStart);
  }

  /**
   * The parse unit name of one raw file name (the recall pass's
   * shared sanitization — PermitsAstIndex's extracts and the B3
   * consult carried divergent rules for the SAME file, so the two
   * javac parse units synthesized differently-named phantom classes
   * on error recovery): strip the extension, then require a non-empty
   * (max 64), valid ASCII identifier — non-ASCII identifiers would
   * break {@code URI.create} in the in-memory file object (the
   * fresh-eyes Minor 7 receipt). The FALLBACK is per-channel (the
   * compact-unit lane pins "PermitsAstIndex"; the consult pins
   * "SyntheticUnit") — the rule is shared, the pinned spellings are
   * not, so no cell moves; the "one name serves both parses"
   * discipline is per-consult and unaffected.
   */
  static String parseUnitName(String rawName, String fallback) {
    String candidate = rawName == null ? "" : rawName;
    int dot = candidate.lastIndexOf('.');
    if (dot > 0) {
      candidate = candidate.substring(0, dot);
    }
    if (candidate.isEmpty() || candidate.length() > 64
        || !isAsciiIdentifier(candidate)) {
      return fallback;
    }
    return candidate;
  }

  private static boolean isAsciiIdentifier(String value) {
    char first = value.charAt(0);
    if (!(Character.isLetter(first) && first < 128) && first != '$'
        && first != '_') {
      return false;
    }
    for (int i = 1; i < value.length(); i++) {
      char c = value.charAt(i);
      if (!(Character.isLetterOrDigit(c) && c < 128) && c != '$'
          && c != '_') {
        return false;
      }
    }
    return true;
  }

  /**
   * The manual ODD-RUN eligible-escape scan (the CPD dedup: the B3
   * consult's neutralize and PermitsAstIndex's line-terminator fold
   * carried identical private copies). JLS 3.3 eligibility: an
   * ODD-length backslash run, then one or more {@code u}s, then four
   * hex digits. The MANUAL scan, never a regex — a naive pattern
   * matches even-length runs too and silently inverts the lookalike
   * class (the 6z receipt). The transform's replacement, when
   * non-null, REPLACES the whole escape (the 1 backslash + uCount
   * u's + 4 hex source characters); the caller owns length
   * preservation if it needs offsets to stay valid. A null
   * replacement leaves the run verbatim.
   */
  static String transformEligibleUnicodeEscapes(
      String source, EligibleEscapeTransform transform) {
    if (source == null) {
      return "";
    }
    StringBuilder sb = new StringBuilder(source.length() + 16);
    int i = 0;
    int n = source.length();
    while (i < n) {
      if (source.charAt(i) == '\\') {
        int runStart = i;
        while (i < n && source.charAt(i) == '\\') {
          i++;
        }
        int hexStart = (i - runStart) % 2 == 1
            ? eligibleEscapeHexStart(source, i) : -1;
        if (hexStart >= 0) {
          CharSequence replacement = transform.replacement(source, hexStart);
          if (replacement != null) {
            sb.append(source, runStart, i - 1).append(replacement);
            i = hexStart + 4;
            continue;
          }
        }
        sb.append(source, runStart, i);
      } else {
        sb.append(source.charAt(i));
        i++;
      }
    }
    return sb.toString();
  }

  /**
   * The hex-digit start of the eligible escape whose backslash run
   * ends at {@code runEnd}, or -1: one or more {@code u}s then four
   * hex digits (the parity of the run is the CALLER's conjunct —
   * the odd-run rule).
   */
  private static int eligibleEscapeHexStart(String source, int runEnd) {
    int u = runEnd;
    while (u < source.length() && source.charAt(u) == 'u') {
      u++;
    }
    if (u - runEnd < 1 || u + 4 > source.length()
        || !isHexDigit(source.charAt(u))
        || !isHexDigit(source.charAt(u + 1))
        || !isHexDigit(source.charAt(u + 2))
        || !isHexDigit(source.charAt(u + 3))) {
      return -1;
    }
    return u;
  }

  private static boolean isHexDigit(char c) {
    return (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f')
        || (c >= 'A' && c <= 'F');
  }

  static List<String> splitBalanced(String source, char separator, boolean inferGenericStarts) {
    List<String> result = new ArrayList<>();
    SplitState state = new SplitState();
    int start = 0;
    for (int index = 0; index < source.length(); index++) {
      char character = source.charAt(index);
      if (state.consumeQuoted(character)) {
        continue;
      }
      state.clearEscape();
      state.consumeStructural(source, index, inferGenericStarts);
      if (state.isSeparator(character, separator)) {
        result.add(source.substring(start, index).trim());
        start = index + 1;
      }
    }
    result.add(source.substring(start).trim());
    return result;
  }

  static String stripComments(String source) {
    return new CommentMasker(source).strip();
  }

  static String maskStringLiterals(String source) {
    return new LiteralMasker(source).mask();
  }

  /**
   * The round-17 R17-1 sentinel view (PLAN-321 §33.10 A1): masks
   * literal INTERIORS while keeping comment interiors VISIBLE. A
   * Unicode escape inside a {@code //} comment is real syntax
   * signal — JLS 3.3 translates {@code \u000a} to a newline BEFORE
   * comment recognition, ENDING the comment and activating whatever
   * follows — so the sentinel must see it; the stripComments-first
   * pipeline removed it with the comment. Literal interiors stay
   * masked (the R15-1 exemption: an escape inside a string, char,
   * or text-block literal is the VALUE channel's concern, never
   * the sentinel's). The machine is COMMENT-AWARE so a quote or
   * apostrophe INSIDE a comment never toggles literal state — the
   * corruption class that made the withdrawn pre-strip
   * {@code maskStringLiterals} input provably unsafe (a
   * {@code // broken quote "} comment would blank the following
   * real code and mask away a real out-of-literal escape, the
   * false-exempt fabrication direction). Mirrors the existing
   * maskers' in-literal escape flag and text-block-before-literal
   * precedence ({@code """} checked before {@code "}), per the
   * round-2 minor folds.
   */
  static String maskLiteralsKeepComments(String source) {
    return new SentinelViewMasker(source).mask();
  }

  /** The single-pass state machine behind {@link #maskLiteralsKeepComments}. */
  private static final class SentinelViewMasker {
    private final String source;
    private final char[] masked;
    private Mode mode = Mode.CODE;
    private boolean escaped;

    SentinelViewMasker(String source) {
      this.source = source == null ? "" : source;
      masked = this.source.toCharArray();
    }

    String mask() {
      for (int index = 0; index < source.length(); index++) {
        index += consume(index);
      }
      return new String(masked);
    }

    private int consume(int index) {
      return switch (mode) {
        case CODE -> consumeCode(index);
        case LINE_COMMENT -> consumeLineComment(index);
        case BLOCK_COMMENT -> consumeBlockComment(index);
        case STRING, CHAR -> consumeLiteral(index);
        case TEXT_BLOCK -> consumeTextBlock(index);
      };
    }

    private int consumeCode(int index) {
      char current = source.charAt(index);
      if (current == '/' && next(index) == '/') {
        mode = Mode.LINE_COMMENT;
        return 1;
      }
      if (current == '/' && next(index) == '*') {
        mode = Mode.BLOCK_COMMENT;
        return 1;
      }
      if (source.startsWith("\"\"\"", index)) {
        mode = Mode.TEXT_BLOCK;
        escaped = false;
        return 2;
      }
      if (current == '"') {
        mode = Mode.STRING;
        escaped = false;
      } else if (current == '\'') {
        mode = Mode.CHAR;
        escaped = false;
      }
      return 0;
    }

    private int consumeLineComment(int index) {
      char current = source.charAt(index);
      if (current == '\n' || current == '\r') {
        mode = Mode.CODE;
      }
      return 0;
    }

    private int consumeBlockComment(int index) {
      char current = source.charAt(index);
      if (current == '*' && next(index) == '/') {
        mode = Mode.CODE;
        return 1;
      }
      return 0;
    }

    private int consumeLiteral(int index) {
      char current = source.charAt(index);
      char closing = mode == Mode.STRING ? '"' : '\'';
      if (!escaped && current == closing) {
        mode = Mode.CODE;
        escaped = false;
        return 0;
      }
      if (current == '\\' && !escaped) {
        escaped = true;
        masked[index] = ' ';
        return 0;
      }
      if (current != '\n' && current != '\r') {
        masked[index] = ' ';
      }
      escaped = false;
      return 0;
    }

    private int consumeTextBlock(int index) {
      if (source.startsWith("\"\"\"", index) && !escaped) {
        mode = Mode.CODE;
        return 2;
      }
      char current = source.charAt(index);
      if (current != '\n' && current != '\r') {
        masked[index] = ' ';
      }
      updateEscape(current);
      return 0;
    }

    private void updateEscape(char current) {
      escaped = current == '\\' && !escaped;
    }

    private char next(int index) {
      return index + 1 < source.length() ? source.charAt(index + 1) : '\0';
    }

    private enum Mode {
      CODE,
      LINE_COMMENT,
      BLOCK_COMMENT,
      STRING,
      CHAR,
      TEXT_BLOCK
    }
  }

  /**
   * CR5-2 (CodeRabbit round 5, PLAN-267 §13): collapses whitespace
   * runs to a single space ONLY OUTSIDE string, char, and text-block
   * literals — the literal interior is preserved verbatim. The state
   * machine mirrors {@link LiteralMasker}'s modes (string, char,
   * escaped quotes, text block), so the call-site evidence spelling
   * cannot merge two distinct route literals
   * ({@code GET("/a  b")} vs {@code GET("/a b")}).
   */
  static String normalizeLiteralAware(String source) {
    StringBuilder out = new StringBuilder(source.length());
    new WhitespaceNormalizer(source, out).run();
    return out.toString();
  }

  /**
   * The CR5-2 normalizer's scan state (the LiteralMasker mode set):
   * string, char, escaped quotes, and text blocks, plus the
   * outside-literal whitespace collapse.
   */
  private static final class WhitespaceNormalizer {
    private final String source;
    private final StringBuilder out;
    private boolean stringLiteral;
    private boolean textBlock;
    private boolean characterLiteral;
    private boolean escaped;
    private boolean pendingSpace;

    WhitespaceNormalizer(String source, StringBuilder out) {
      this.source = source;
      this.out = out;
    }

    void run() {
      for (int index = 0; index < source.length(); index++) {
        char current = source.charAt(index);
        if (textBlock) {
          index += consumeTextBlock(index);
        } else if (startsTextBlock(index)) {
          index += startTextBlock();
        } else if (inLiteral()) {
          consumeLiteral(current);
        } else {
          consumeOutsideLiteral(current);
        }
      }
    }

    private int consumeTextBlock(int index) {
      flushSpace();
      char current = source.charAt(index);
      if (source.startsWith("\"\"\"", index) && !escaped) {
        out.append("\"\"\"");
        textBlock = false;
        return 2;
      }
      out.append(current);
      escaped = current == '\\' && !escaped;
      return 0;
    }

    private int startTextBlock() {
      flushSpace();
      out.append("\"\"\"");
      textBlock = true;
      escaped = false;
      return 2;
    }

    private boolean startsTextBlock(int index) {
      return !stringLiteral && !characterLiteral && source.startsWith("\"\"\"", index);
    }

    private boolean inLiteral() {
      return stringLiteral || characterLiteral;
    }

    private void consumeLiteral(char current) {
      flushSpace();
      out.append(current);
      if (literalEnds(current)) {
        stringLiteral = false;
        characterLiteral = false;
      } else {
        escaped = current == '\\' && !escaped;
      }
    }

    private boolean literalEnds(char current) {
      return !escaped
          && (stringLiteral && current == '"'
              || characterLiteral && current == '\'');
    }

    private void consumeOutsideLiteral(char current) {
      if (Character.isWhitespace(current)) {
        pendingSpace = true;
        return;
      }
      flushSpace();
      out.append(current);
      if (current == '"') {
        stringLiteral = true;
        escaped = false;
      } else if (current == '\'') {
        characterLiteral = true;
        escaped = false;
      }
    }

    private void flushSpace() {
      if (pendingSpace) {
        out.append(' ');
        pendingSpace = false;
      }
    }
  }

  /** Finds the matching delimiter while ignoring quoted strings. */
  static int matchingDelimiter(String source, int opening, char open, char close) {
    DelimiterState state = new DelimiterState();
    for (int index = opening; index < source.length(); index++) {
      char character = source.charAt(index);
      if (state.inTextBlock()) {
        if (source.startsWith("\"\"\"", index) && !state.escaped()) {
          index += 2;
          state.closeTextBlock();
        } else {
          state.updateEscape(character);
        }
        continue;
      }
      if (state.startsTextBlock(source, index)) {
        index += 2;
        state.openTextBlock();
        continue;
      }
      if (state.inQuotedLiteral()) {
        state.consumeLiteral(character, open, close);
        continue;
      }
      if (state.startsLiteral(character)) {
        continue;
      }
      if (character == open) {
        state.openDelimiter();
      } else if (character == close && state.closeDelimiter()) {
        return index;
      }
    }
    return -1;
  }

  static int matchingGenericDelimiter(String source, int opening) {
    return JavaSourceDelimiters.matchingGenericDelimiter(source, opening);
  }

  static int typeBodyOpening(String source, int start) {
    return JavaSourceDelimiters.typeBodyOpening(source, start);
  }

  private static boolean looksLikeGenericStart(String source, int opening, int currentDepth) {
    if (currentDepth > 0) {
      return true;
    }
    int previous = previousNonWhitespace(source, opening - 1);
    if (previous < 0 || source.charAt(previous) == '.') {
      return previous >= 0;
    }
    int wordStart = identifierStart(source, previous);
    if (wordStart < 0) {
      return false;
    }
    String word = source.substring(wordStart, previous + 1);
    return word.equals("new") || word.equals("instanceof")
        || precededByQualifiedTypeKeyword(source, wordStart, "new")
        || precededByQualifiedTypeKeyword(source, wordStart, "instanceof")
        || castTypeArgument(source, opening, wordStart);
  }

  private static boolean precededByQualifiedTypeKeyword(
      String source, int typeStart, String keyword) {
    int position = previousNonWhitespace(source, typeStart - 1);
    while (position >= 0 && source.charAt(position) == '.') {
      position = previousNonWhitespace(source, position - 1);
      int qualifierStart = identifierStart(source, position);
      if (qualifierStart < 0) {
        return false;
      }
      position = previousNonWhitespace(source, qualifierStart - 1);
    }
    int keywordStart = identifierStart(source, position);
    return keywordStart >= 0 && keyword.equals(source.substring(keywordStart, position + 1));
  }

  private static boolean castTypeArgument(String source, int opening, int typeStart) {
    int beforeType = previousNonWhitespace(source, typeStart - 1);
    if (beforeType < 0 || source.charAt(beforeType) != '(') {
      return false;
    }
    int closing = matchingGenericDelimiter(source, opening);
    if (closing < 0) {
      return false;
    }
    int after = closing + 1;
    while (after < source.length() && Character.isWhitespace(source.charAt(after))) {
      after++;
    }
    return after < source.length() && source.charAt(after) == ')';
  }

  private static int previousNonWhitespace(String source, int start) {
    int position = start;
    while (position >= 0 && Character.isWhitespace(source.charAt(position))) {
      position--;
    }
    return position;
  }

  private static int identifierStart(String source, int end) {
    if (end < 0 || !Character.isJavaIdentifierPart(source.charAt(end))) {
      return -1;
    }
    int position = end;
    while (position >= 0 && Character.isJavaIdentifierPart(source.charAt(position))) {
      position--;
    }
    return position + 1;
  }

  private static void blank(char[] value, int start, int length) {
    for (int index = start; index < Math.min(value.length, start + length); index++) {
      value[index] = ' ';
    }
  }

  private static final class CommentMasker {
    private final String source;
    private final StringBuilder result;
    private Mode mode = Mode.CODE;
    private boolean stringLiteral;
    private boolean characterLiteral;
    private boolean escaped;

    CommentMasker(String source) {
      this.source = source;
      result = new StringBuilder(source.length());
    }

    String strip() {
      for (int index = 0; index < source.length(); index++) {
        index += consume(index);
      }
      return result.toString();
    }

    private int consume(int index) {
      return switch (mode) {
        case LINE -> consumeLine(index);
        case BLOCK -> consumeBlock(index);
        case TEXT_BLOCK -> consumeTextBlock(index);
        case CODE -> consumeCode(index);
      };
    }

    private int consumeLine(int index) {
      char current = source.charAt(index);
      if (current == '\n' || current == '\r') {
        mode = Mode.CODE;
        result.append(current);
      } else {
        result.append(' ');
      }
      return 0;
    }

    private int consumeBlock(int index) {
      char current = source.charAt(index);
      char next = next(index);
      if (current == '*' && next == '/') {
        result.append("  ");
        mode = Mode.CODE;
        return 1;
      }
      result.append(current == '\n' || current == '\r' ? current : ' ');
      return 0;
    }

    private int consumeTextBlock(int index) {
      if (source.startsWith("\"\"\"", index) && !escaped) {
        result.append("\"\"\"");
        mode = Mode.CODE;
        return 2;
      }
      char current = source.charAt(index);
      result.append(current);
      updateEscape(current);
      return 0;
    }

    private int consumeCode(int index) {
      char current = source.charAt(index);
      char next = next(index);
      if (!stringLiteral && !characterLiteral && current == '/' && next == '/') {
        result.append("  ");
        mode = Mode.LINE;
        return 1;
      }
      if (!stringLiteral && !characterLiteral && current == '/' && next == '*') {
        result.append("  ");
        mode = Mode.BLOCK;
        return 1;
      }
      if (!stringLiteral && !characterLiteral && source.startsWith("\"\"\"", index)) {
        result.append("\"\"\"");
        mode = Mode.TEXT_BLOCK;
        escaped = false;
        return 2;
      }
      result.append(current);
      updateLiteral(current);
      return 0;
    }

    private char next(int index) {
      return index + 1 < source.length() ? source.charAt(index + 1) : '\0';
    }

    private void updateLiteral(char current) {
      if (current == '\\' && (stringLiteral || characterLiteral) && !escaped) {
        escaped = true;
        return;
      }
      if (current == '"' && !characterLiteral && !escaped) {
        stringLiteral = !stringLiteral;
      } else if (current == '\'' && !stringLiteral && !escaped) {
        characterLiteral = !characterLiteral;
      }
      escaped = false;
    }

    private void updateEscape(char current) {
      escaped = current == '\\' && !escaped;
      if (current != '\\') {
        escaped = false;
      }
    }

    private enum Mode {
      CODE,
      LINE,
      BLOCK,
      TEXT_BLOCK
    }
  }

  private static final class LiteralMasker {
    private final String source;
    private final char[] masked;
    private boolean stringLiteral;
    private boolean textBlock;
    private boolean characterLiteral;
    private boolean escaped;

    LiteralMasker(String source) {
      this.source = source;
      masked = source.toCharArray();
    }

    String mask() {
      for (int index = 0; index < source.length(); index++) {
        if (textBlock) {
          index += consumeTextBlock(index);
        } else if (startsTextBlock(index)) {
          blank(masked, index, 3);
          index += 2;
          textBlock = true;
          escaped = false;
        } else if (inLiteral()) {
          index += consumeLiteral(index);
        } else {
          startLiteral(source.charAt(index));
        }
      }
      return new String(masked);
    }

    private int consumeTextBlock(int index) {
      char current = source.charAt(index);
      if (source.startsWith("\"\"\"", index) && !escaped) {
        blank(masked, index, 3);
        textBlock = false;
        return 2;
      }
      if (current != '\n' && current != '\r') {
        masked[index] = ' ';
      }
      updateEscape(current);
      return 0;
    }

    private boolean startsTextBlock(int index) {
      return !stringLiteral && !characterLiteral && source.startsWith("\"\"\"", index);
    }

    private boolean inLiteral() {
      return stringLiteral || characterLiteral;
    }

    private int consumeLiteral(int index) {
      char current = source.charAt(index);
      if (literalEnds(current)) {
        stringLiteral = false;
        characterLiteral = false;
        return 0;
      }
      if (current == '\\' && !escaped) {
        escaped = true;
        masked[index] = ' ';
        return 0;
      }
      if (current != '\n' && current != '\r') {
        masked[index] = ' ';
      }
      escaped = false;
      return 0;
    }

    private boolean literalEnds(char current) {
      return !escaped && (stringLiteral && current == '"'
          || characterLiteral && current == '\'');
    }

    private void startLiteral(char current) {
      stringLiteral = current == '"';
      characterLiteral = current == '\'';
    }

    private void updateEscape(char current) {
      escaped = current == '\\' && !escaped;
      if (current != '\\') {
        escaped = false;
      }
    }
  }

  private static final class SplitState {
    private int parentheses;
    private int brackets;
    private int braces;
    private int angleBrackets;
    private boolean quoted;
    private boolean characterLiteral;
    private boolean escaped;

    boolean consumeQuoted(char character) {
      if (character == '"' && !escaped && !characterLiteral) {
        quoted = !quoted;
      }
      if (character == '\'' && !escaped && !quoted) {
        characterLiteral = !characterLiteral;
      }
      if (!quoted && !characterLiteral) {
        return false;
      }
      escaped = character == '\\' ? !escaped : false;
      return true;
    }

    void clearEscape() {
      escaped = false;
    }

    void consumeStructural(String source, int index, boolean inferGenericStarts) {
      char character = source.charAt(index);
      switch (character) {
        case '(' -> parentheses++;
        case ')' -> parentheses--;
        case '[' -> brackets++;
        case ']' -> brackets--;
        case '{' -> braces++;
        case '}' -> braces--;
        case '<' -> consumeOpeningAngle(source, index, inferGenericStarts);
        case '>' -> consumeClosingAngle(inferGenericStarts);
        default -> { }
      }
    }

    private void consumeOpeningAngle(String source, int index, boolean inferGenericStarts) {
      boolean topLevel = parentheses == 0 && brackets == 0 && braces == 0;
      if (!inferGenericStarts ? topLevel : looksLikeGenericStart(source, index, angleBrackets)) {
        angleBrackets++;
      }
    }

    private void consumeClosingAngle(boolean inferGenericStarts) {
      if (inferGenericStarts || parentheses == 0 && brackets == 0 && braces == 0) {
        angleBrackets = Math.max(0, angleBrackets - 1);
      }
    }

    boolean isSeparator(char character, char separator) {
      return character == separator && parentheses == 0 && brackets == 0
          && braces == 0 && angleBrackets == 0;
    }
  }

  private static final class DelimiterState {
    private int depth;
    private boolean quoted;
    private boolean textBlock;
    private boolean characterLiteral;
    private boolean escaped;

    boolean inTextBlock() {
      return textBlock;
    }

    boolean escaped() {
      return escaped;
    }

    void closeTextBlock() {
      textBlock = false;
    }

    void openTextBlock() {
      textBlock = true;
      escaped = false;
    }

    void updateEscape(char character) {
      escaped = character == '\\' && !escaped;
      if (character != '\\') {
        escaped = false;
      }
    }

    boolean startsTextBlock(String source, int index) {
      return !quoted && !characterLiteral && source.startsWith("\"\"\"", index);
    }

    boolean inQuotedLiteral() {
      return quoted || characterLiteral;
    }

    void consumeLiteral(char character, char open, char close) {
      if (character == '"' && !escaped && !characterLiteral) {
        quoted = !quoted;
      } else if (character == '\'' && !escaped && !quoted) {
        characterLiteral = !characterLiteral;
      }
      updateEscape(character);
    }

    boolean startsLiteral(char character) {
      if (character == '"') {
        quoted = true;
        return true;
      }
      if (character == '\'') {
        characterLiteral = true;
        return true;
      }
      return false;
    }

    void openDelimiter() {
      depth++;
    }

    boolean closeDelimiter() {
      return --depth == 0;
    }
  }
}
