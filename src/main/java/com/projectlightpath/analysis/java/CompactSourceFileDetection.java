package com.projectlightpath.analysis.java;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Issue #165: compact source file (JEP 512) detection for
 * {@code SourceMetadataScannerTextLayer07.read}. Extracted verbatim from
 * that layer per the PMD GodClass placement rule — behavior identical
 * (every cell and probe receipt of PLAN-165 §2.5 applies unchanged).
 *
 * <p>A compact source file has UNENCLOSED member content — methods and
 * fields at top level, members of an implicitly declared class named
 * after the file. Detection: a METHOD-pattern match over the
 * annotation-argument-masked source that is body-terminated, not a
 * control-flow name, whose type token is not a declaration or allocation
 * keyword, and that sits at brace depth 0 measured at the captured NAME
 * position (the anchor class includes brace characters, so depth at the
 * match start would be off by one). The implicit class name is the file
 * base name when it is a non-empty identifier that is not a reserved
 * word, literal, or the reserved underscore — contextual keywords
 * ({@code var}, {@code record}, …) are valid type names (probe-verified
 * under the pinned Temurin 25).
 */
final class CompactSourceFileDetection {
  private CompactSourceFileDetection() {}

  /**
   * True when the file is a COMPACT UNIT under the active analysis:
   * an implicitly declared class (JEP 512) at release 25+, in the
   * unnamed package, with unenclosed member content. HOISTED from
   * FrameworkMainMethodScanning (the #266 CR2-4 fold, PLAN-266 §6):
   * a compact unit's members are never package-level types — they
   * belong to the implicit class and cannot shadow or supply names
   * for a sibling compilation unit (the javac-probed mirror
   * precedent: a compact String.java's implicit class does not
   * shadow java.lang.String for a sibling CU) — so every
   * same-package top-level scan skips them. Behavior-identical to
   * the inline form at every pre-existing call site.
   */
  static boolean isCompactUnit(
      AnalysisContext context, SourceMetadataScannerState.SourceFile file) {
    return implicitlyDeclaredClassName(file.path()) != null
        && context.javaRelease() >= 25
        && file.packageName().isEmpty()
        && hasUnenclosedMethodDeclaration(
            JavaSourceText.maskStringLiterals(file.structuralSource()));
  }

  /**
   * The implicitly declared class name for a compact source file: the file
   * base name, when it is a non-empty Java identifier that is not a
   * reserved word or literal (JEP 512 naming; javac rejects those file
   * names too — probe-verified under the pinned Temurin 25). Contextual
   * keywords ({@code var}, {@code record}, {@code sealed}, {@code
   * permits}, {@code yield}) are VALID type names and are accepted —
   * probe-verified: {@code var.java} with {@code void main(){}} compiles
   * and launches under 25.
   */
  static String implicitlyDeclaredClassName(java.nio.file.Path path) {
    String fileName = path.getFileName().toString();
    if (!fileName.endsWith(".java")) {
      return null;
    }
    String base = fileName.substring(0, fileName.length() - ".java".length());
    if (base.isEmpty() || !isIdentifier(base) || NOT_TYPE_NAMES.contains(base)) {
      return null;
    }
    return base;
  }

  /**
   * True when the masked source has a method declaration at top level,
   * enclosed by no explicit type body — the compact-source-file membership
   * test (PLAN-165 §2.5, probe-verified over 42 cells).
   */
  static boolean hasUnenclosedMethodDeclaration(String maskedStructuralSource) {
    String declarationMasked =
        SourceMetadataScannerTextLayer07.maskAnnotationArguments(maskedStructuralSource);
    Matcher matcher = SourceMetadataScannerState.METHOD.matcher(declarationMasked);
    // A single advancing depth cursor (CodeRabbit r1: re-scanning the
    // prefix per match is quadratic): matches arrive in order, so the
    // cursor advances monotonically to each captured NAME position. The
    // Math.max clamp mirrors braceDepthAt's floor-at-zero semantics.
    int depth = 0;
    int cursor = 0;
    while (matcher.find()) {
      for (; cursor < matcher.start(1); cursor++) {
        char current = declarationMasked.charAt(cursor);
        if (current == '{') {
          depth++;
        } else if (current == '}') {
          depth = Math.max(0, depth - 1);
        }
      }
      if (declarationMasked.charAt(matcher.end() - 1) != '{') {
        continue;
      }
      if (SourceMetadataScanner.isControlFlowKeyword(matcher.group(1))) {
        continue;
      }
      String typeToken = lastWord(
          declarationMasked.substring(matcher.start(), matcher.start(1)));
      if (DECLARATION_OR_ALLOCATION_KEYWORDS.contains(typeToken)) {
        continue;
      }
      if (depth == 0) {
        return true;
      }
    }
    return false;
  }

  private static boolean isIdentifier(String name) {
    // Code-point validation (CodeRabbit r1): a supplementary-plane name is
    // a valid Java identifier by code point, but its UTF-16 surrogate
    // halves fail the char-level test.
    int[] codePoints = name.codePoints().toArray();
    if (!Character.isJavaIdentifierStart(codePoints[0])) {
      return false;
    }
    for (int index = 1; index < codePoints.length; index++) {
      if (!Character.isJavaIdentifierPart(codePoints[index])) {
        return false;
      }
    }
    return true;
  }

  /**
   * Identifiers that are not valid type names (JLS 3.8 reserved words and
   * literals, plus the underscore that JLS 3.8 reserves): javac rejects a
   * compact file named after any of these, so they keep the loud failure.
   */
  private static final java.util.Set<String> NOT_TYPE_NAMES = java.util.Set.of(
      "abstract", "assert", "boolean", "break", "byte", "case", "catch",
      "char", "class", "const", "continue", "default", "do", "double",
      "else", "enum", "extends", "final", "finally", "float", "for",
      "goto", "if", "implements", "import", "instanceof", "int",
      "interface", "long", "native", "new", "package", "private",
      "protected", "public", "return", "short", "static", "strictfp",
      "super", "switch", "synchronized", "this", "throw", "throws",
      "transient", "try", "void", "volatile", "while",
      "true", "false", "null", "_");

  /**
   * Type-token keywords whose METHOD-pattern matches are declaration
   * headers or anonymous allocations, not method declarations:
   * {@code record R(int x) {}}, {@code new Foo() {}}, and their kin
   * (review r3 finding 2 probes).
   */
  private static final java.util.Set<String> DECLARATION_OR_ALLOCATION_KEYWORDS =
      java.util.Set.of("new", "class", "interface", "record", "enum",
          "return", "throw");

  /** The last whitespace-delimited word of one segment, if any. */
  private static String lastWord(String segment) {
    String trimmed = segment.trim();
    if (trimmed.isEmpty()) {
      return "";
    }
    String[] parts = trimmed.split("\\s+");
    Matcher word = LAST_WORD.matcher(parts[parts.length - 1]);
    return word.find() ? word.group(1) : "";
  }

  private static final Pattern LAST_WORD = Pattern.compile("(\\w+)$");
}
