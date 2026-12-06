package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Responsibility layer for the source-backed Java metadata scanner. */
abstract class SourceMetadataScannerTextLayer07 extends SourceMetadataScannerTextLayer06 {

  SourceMetadataScannerTextLayer07(AnalysisContext context) {
    super(context);
  }



static Optional<DeclarationScope> resourceScope(String source, int declaration) {
    Matcher matcher = Pattern.compile("\\btry\\s*\\(").matcher(source);
    while (matcher.find()) {
      int opening = matcher.end() - 1;
      int closing = matchingDelimiter(source, opening, '(', ')');
      if (closing < 0 || declaration <= opening || declaration >= closing
          || !topLevelResourceDeclaration(source, opening, declaration)) {
        continue;
      }
      int bodyStart = skipWhitespace(source, closing + 1);
      if (bodyStart < source.length() && source.charAt(bodyStart) == '{') {
        int bodyEnd = matchingDelimiter(source, bodyStart, '{', '}');
        return Optional.ofNullable(bodyEnd < 0 ? null : new DeclarationScope(declaration, bodyEnd));
      }
    }
    return Optional.empty();
  }

static int labelEnd(String source, int start) {
    int position = start;
    if (position >= source.length() || !Character.isJavaIdentifierStart(source.charAt(position))) {
      return -1;
    }
    position++;
    while (position < source.length() && Character.isJavaIdentifierPart(source.charAt(position))) {
      position++;
    }
    position = skipWhitespace(source, position);
    return position < source.length() && source.charAt(position) == ':' ? position + 1 : -1;
  }

static boolean quotedArgumentIsFirst(String source, int start, int closing) {
    int remainder = skipWhitespace(source, start);
    return remainder >= closing || source.charAt(remainder) == ',';
  }

  /** Reads source text and derives its package and top-level type identity. */
  SourceFile read(Path path, AnalysisContext.SourceRoot root) {
    String source = readSource(path);
    String structuralSource = stripComments(source);
    String maskedStructuralSource = maskStringLiterals(structuralSource);
    Matcher packageMatcher = PACKAGE.matcher(maskedStructuralSource);
    boolean hasPackage = packageMatcher.find();
    String packageName = hasPackage
        ? packageMatcher.group(1).replaceAll("\\s+", "") : "";
    // Issue #165: a compact source file (JEP 512, final in JDK 25) has
    // UNENCLOSED member content — methods and fields at top level, members
    // of an implicitly declared class named after the file. Detection and
    // routing are specified in PLAN-165 §2.5 with probe receipts; the
    // implicit name is derived from the FILE, never from a nested member
    // type, which closes the wrong-owner attribution path.
    String implicitName = implicitlyDeclaredClassName(path);
    if (implicitName != null
        && context.javaRelease() >= 25
        && !hasPackage
        && hasUnenclosedMethodDeclaration(maskedStructuralSource)) {
      return new SourceFile(
          path,
          context.displayPath(path),
          source,
          structuralSource,
          packageName,
          implicitName,
          implicitName,
          0,
          root.generated());
    }
    Matcher typeMatcher = TYPE.matcher(maskedStructuralSource);
    if (!typeMatcher.find()) {
      throw new IllegalStateException("Java source has no top-level type: " + path);
    }
    String simpleName = typeMatcher.group(1);
    String typeName = packageName.isBlank() ? simpleName : packageName + "." + simpleName;
    return new SourceFile(
        path,
        context.displayPath(path),
        source,
        structuralSource,
        packageName,
        typeName,
        simpleName,
        typeMatcher.start(),
        root.generated());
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
  private static String implicitlyDeclaredClassName(Path path) {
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

  private static boolean isIdentifier(String name) {
    if (!Character.isJavaIdentifierStart(name.charAt(0))) {
      return false;
    }
    for (int index = 1; index < name.length(); index++) {
      if (!Character.isJavaIdentifierPart(name.charAt(index))) {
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
   * True when the masked source has a method declaration at top level,
   * enclosed by no explicit type body — the compact-source-file membership
   * test (PLAN-165 §2.5, probe-verified over 42 cells): a METHOD-pattern
   * match over the annotation-argument-masked source (the SAME input
   * {@code extractMethods} scans) that is body-terminated, not a
   * control-flow name, whose type token is not a declaration or allocation
   * keyword, and that sits at brace depth 0 measured at the captured NAME
   * position (the anchor class includes brace characters, so depth at the
   * match start would be off by one).
   */
  private static boolean hasUnenclosedMethodDeclaration(String maskedStructuralSource) {
    String declarationMasked = maskAnnotationArguments(maskedStructuralSource);
    Matcher matcher = METHOD.matcher(declarationMasked);
    while (matcher.find()) {
      if (declarationMasked.charAt(matcher.end() - 1) != '{') {
        continue;
      }
      if (isControlFlowKeyword(matcher.group(1))) {
        continue;
      }
      String typeToken = lastWord(
          declarationMasked.substring(matcher.start(), matcher.start(1)));
      if (DECLARATION_OR_ALLOCATION_KEYWORDS.contains(typeToken)) {
        continue;
      }
      if (braceDepthAt(declarationMasked, matcher.start(1)) == 0) {
        return true;
      }
    }
    return false;
  }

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

  /** Masks annotation arguments so method declaration scanning remains bounded. */
static String maskAnnotationArguments(String source) {
    char[] masked = source.toCharArray();
    Matcher matcher = Pattern.compile("@[A-Za-z_][\\w.]*").matcher(source);
    while (matcher.find()) {
      int opening = matcher.end();
      while (opening < source.length() && Character.isWhitespace(source.charAt(opening))) {
        opening++;
      }
      if (opening >= source.length() || source.charAt(opening) != '(') {
        continue;
      }
      int closing = matchingDelimiter(source, opening, '(', ')');
      if (closing < 0) {
        continue;
      }
      masked[opening] = ' ';
      masked[closing] = ' ';
      for (int index = opening + 1; index < closing; index++) {
        if (source.charAt(index) != '\n' && source.charAt(index) != '\r') {
          masked[index] = ' ';
        }
      }
    }
    return new String(masked);
  }

static int skipExplicitTypeArguments(String source, int position) {
    if (position >= source.length() || source.charAt(position) != '<') {
      return position;
    }
    int closing = matchingGenericDelimiter(source, position);
    return closing < 0 ? -1 : skipWhitespace(source, closing + 1);
  }

static int skipConstructorTypeArguments(String source, int position) {
    if (position >= source.length() || source.charAt(position) != '<') {
      return position;
    }
    int closing = matchingGenericDelimiter(source, position);
    return closing < 0 ? -1 : skipWhitespace(source, closing + 1);
  }
}
