package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Responsibility layer for the source-backed Java metadata scanner. */
abstract class SourceMetadataScannerTextLayer00 extends SourceMetadataScannerTextHeaderSupport {

  SourceMetadataScannerTextLayer00(AnalysisContext context) {
    super(context);
  }



  Optional<SourceFile> sourceFile(String owner) {
    String topLevel = owner.contains("$") ? owner.substring(0, owner.indexOf('$')) : owner;
    return files().stream().filter(file -> file.typeName().equals(topLevel)).findFirst();
  }

static int lineStartOffset(String source, int line) {
    if (line <= 0) {
      return -1;
    }
    int currentLine = 1;
    for (int index = 0; index < source.length(); index++) {
      if (currentLine == line) {
        return index;
      }
      if (source.charAt(index) == '\n') {
        currentLine++;
      }
    }
    return currentLine == line ? source.length() : -1;
  }

static String packageName(String qualifiedName) {
    int separator = qualifiedName.lastIndexOf('.');
    return separator < 0 ? "" : qualifiedName.substring(0, separator);
  }

static String qualifiedSimpleName(String qualifiedName) {
    return qualifiedName.substring(qualifiedName.lastIndexOf('.') + 1);
  }

static List<String> splitBalanced(
      String source, char separator, boolean inferGenericStarts) {
    return JavaSourceText.splitBalanced(source, separator, inferGenericStarts);
  }

static String jdkSimpleName(String expectedType) {
    return switch (expectedType) {
      case "java.lang.Class" -> "Class";
      case "java.lang.ClassLoader" -> "ClassLoader";
      case "java.lang.reflect.Method" -> "Method";
      case "java.lang.reflect.Constructor" -> "Constructor";
      case "java.lang.reflect.InvocationHandler" -> "InvocationHandler";
      case "java.lang.reflect.Proxy" -> "Proxy";
      default -> null;
    };
  }

static int identifierEnd(String source, int start) {
    int index = start;
    while (index < source.length() && Character.isJavaIdentifierPart(source.charAt(index))) {
      index++;
    }
    return index;
  }

static String resolveJdkTypeName(String simpleName) {
    return switch (simpleName) {
      case "Class" -> "java.lang.Class";
      case "ClassLoader" -> "java.lang.ClassLoader";
      case "Method" -> "java.lang.reflect.Method";
      case "Constructor" -> "java.lang.reflect.Constructor";
      case "InvocationHandler" -> "java.lang.reflect.InvocationHandler";
      case "Proxy" -> "java.lang.reflect.Proxy";
      default -> simpleName;
    };
  }

/**
   * The dotted (canonical) form of a declared candidate, converting
   * ONLY the nesting {@code $}-joins — a {@code $} whose prefix is
   * itself a declared type rendering (every nesting level of a
   * {@code typeContaining} rendering is itself declared). Literal
   * {@code $}s in package or type identifiers are preserved, so a
   * literal-{@code $} FQN never conflates with the dotted spelling
   * (issue #342; the same canonical-name conversion javac performs: a
   * nested type inside a literal-{@code $} outer keeps the outer's
   * literal {@code $} — {@code demo.a$b$c$d} canonicalizes to
   * {@code demo.a$b.c$d}).
   *
   * <p>The ANONYMOUS_OWNER marker never reaches the prefix test:
   * {@code computeTypeContaining} returns the bare marker before any
   * {@code $}-joining, so no declared candidate can be
   * {@code marker$X} and a marker candidate carries no {@code $}.
   */
  static String nestingDottedName(String candidate, Set<String> declaredTypeNames) {
    if (candidate.indexOf('$') < 0) {
      return candidate;
    }
    StringBuilder result = new StringBuilder(candidate.length());
    for (int index = 0; index < candidate.length(); index++) {
      char current = candidate.charAt(index);
      if (current == '$'
          && declaredTypeNames.contains(candidate.substring(0, index))) {
        result.append('.');
      } else {
        result.append(current);
      }
    }
    return result.toString();
  }

  static List<String> qualifiedDeclaredTypeCandidates(
      String normalized, SourceFile sourceFile, List<String> declared) {
    // A `$` written in a source spelling is a literal identifier
    // character (javac never resolves a dotted spelling of a
    // literal-$ name), so only the CANDIDATE side converts, and only
    // its nesting joins — never the spelling, never the package name
    // (issue #342). Arm 1's narrowing lets a case that used to
    // early-return here reach arm 2 below; that is safe because arm
    // 2's only matches are nesting-dotted candidate forms against
    // the unconverted resolvedQualified.
    Set<String> declaredTypeNames = new HashSet<>(declared);
    List<String> direct = declared.stream()
        .filter(candidate -> candidate.equals(normalized)
            || nestingDottedName(candidate, declaredTypeNames).equals(normalized))
        .toList();
    if (!direct.isEmpty()) {
      return direct;
    }
    String qualified = normalized;
    if (!qualified.startsWith(sourceFile.packageName() + ".")
        && !sourceFile.packageName().isBlank()) {
      qualified = sourceFile.packageName() + "." + qualified;
    }
    String resolvedQualified = qualified;
    return declared.stream()
        .filter(candidate -> candidate.equals(resolvedQualified)
            || nestingDottedName(candidate, declaredTypeNames).equals(resolvedQualified))
        .toList();
  }
}
