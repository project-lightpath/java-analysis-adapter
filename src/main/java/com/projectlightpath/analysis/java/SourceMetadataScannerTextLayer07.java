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
    // routing live in CompactSourceFileDetection (the PMD-forced
    // extraction; behavior identical, probe receipts in PLAN-165 §2.5);
    // the implicit name is derived from the FILE, never from a nested
    // member type, which closes the wrong-owner attribution path.
    String implicitName =
        CompactSourceFileDetection.implicitlyDeclaredClassName(path);
    if (implicitName != null
        && context.javaRelease() >= 25
        && !hasPackage
        && CompactSourceFileDetection.hasUnenclosedMethodDeclaration(
            maskedStructuralSource)) {
      return new SourceFile(
          path,
          context.displayPath(path),
          source,
          structuralSource,
          packageName,
          implicitName,
          implicitName,
          0,
          root.generated(),
          true);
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
        root.generated(),
        false);
  }


  /**
   * Masks annotation arguments so method declaration scanning remains bounded.
   *
   * <p>#242 round 18 (the class-sweep root fix): the argument mask is
   * applied to the LITERAL- AND COMMENT-SAFE form of the source —
   * argMask(maskStringLiterals(stripComments(source))) — so EVERY
   * call site inherits the C7vu5 discipline. Before this, a string
   * literal containing {@code "@c(} could desync the delimiter
   * quote-state (the pseudo-match pairs with a {@code ")"} in a
   * SECOND literal) and blank REAL tokens far into the surrounding
   * text — veto tokens, method and constructor declarations,
   * modifiers, and classic-main parameter shapes (the four-round
   * site-scoped history is recorded in AGENTS.md). The three steps
   * are each 1:1 length-preserving, idempotent on their own
   * output, and byte-identical for literal- and comment-free input
   * (pinned by the K132 probe cell) — so external
   * stripComments/maskStringLiterals chains at the callers are
   * REDUNDANT-BUT-HARMLESS and stay (deleting them churns
   * provenance-rich prose for no behavior change).
   */
static String maskAnnotationArguments(String source) {
    // #242 round 18 (the class-sweep root fix): the internal C7vu5
    // chain — comments and literal interiors are neutralized BEFORE
    // the regex/delimiter pass, so no pseudo-match can form inside a
    // literal or comment (see the method javadoc). All three steps
    // are 1:1 length-preserving, so position consumers are
    // unaffected.
    String prepared =
        maskStringLiterals(stripComments(source == null ? "" : source));
    char[] masked = prepared.toCharArray();
    Matcher matcher = Pattern.compile("@[A-Za-z_][\\w.]*").matcher(prepared);
    while (matcher.find()) {
      int opening = matcher.end();
      while (opening < prepared.length() && Character.isWhitespace(prepared.charAt(opening))) {
        opening++;
      }
      if (opening >= prepared.length() || prepared.charAt(opening) != '(') {
        continue;
      }
      int closing = matchingDelimiter(prepared, opening, '(', ')');
      if (closing < 0) {
        continue;
      }
      masked[opening] = ' ';
      masked[closing] = ' ';
      for (int index = opening + 1; index < closing; index++) {
        if (prepared.charAt(index) != '\n' && prepared.charAt(index) != '\r') {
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
