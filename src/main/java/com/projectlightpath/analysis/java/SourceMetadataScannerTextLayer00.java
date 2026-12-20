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
   * Whether the declared candidate matches the target spelling —
   * CANONICAL-OR-VERBATIM (CR-2, PLAN-342 §9, actual declaration
   * ownership): the verbatim binary rendering, or the full canonical
   * dotted form produced by converting EVERY true nesting join (the
   * positions the rendering's own construction appends a {@code $}).
   * Partial conversions are javac-rejected (probes P17b/P17c) and so
   * are declined: at a true join index the target must carry the dot,
   * at every other index the characters must agree — so ALL true
   * joins convert or none does. Literal {@code $}s (in package or
   * type identifiers) are never joins, so a literal-{@code $} FQN
   * never conflates with a purely-dotted spelling (issue #342). An
   * unknown or conflicted rendering carries empty joins and matches
   * verbatim only (fail-closed per the abstention doctrine); the
   * implicit-class branch records empty joins because the implicit
   * class's name is not source-referenceable (P16).
   *
   * <p>The ANONYMOUS_OWNER marker never carries joins and never
   * matches a source spelling: {@code computeContainingName} returns
   * the bare marker (U+E000 — not an identifier character) before
   * any {@code $}-joining, and a type declared inside an anonymous
   * body renders AS the marker with EMPTY joins, so it matches
   * verbatim only — and no valid source spelling can equal the
   * marker.
   */
  static boolean matchesNestingDotted(
      String candidate, String target, Map<String, Set<Integer>> nestingJoins) {
    if (candidate.equals(target)) {
      return true;
    }
    Set<Integer> joins = nestingJoins.get(candidate);
    if (joins == null || joins.isEmpty()) {
      return false;
    }
    if (candidate.length() != target.length()) {
      return false;
    }
    for (int index = 0; index < candidate.length(); index++) {
      char current = candidate.charAt(index);
      char expected = target.charAt(index);
      if (joins.contains(index)) {
        if (current == '$' && expected == '.') {
          continue;
        }
        return false;
      }
      if (current != expected) {
        return false;
      }
    }
    return true;
  }

 static List<String> qualifiedDeclaredTypeCandidates(
      String normalized, SourceFile sourceFile, List<String> declared,
      Map<String, Set<Integer>> nestingJoins) {
    // A `$` written in a source spelling is a literal identifier
    // character (javac never resolves a dotted spelling of a
    // literal-$ name), so the CANDIDATE side converts only its true
    // nesting joins — never the spelling, never the package name
    // (issue #342). matchesNestingDotted is canonical-or-verbatim and
    // subsumes verbatim equality. Arm 1's narrowing lets a case that
    // used to early-return here reach arm 2 below; that is safe
    // because arm 2 matches only the same predicate against the
    // unconverted resolvedQualified.
    List<String> direct = declared.stream()
        .filter(candidate ->
            matchesNestingDotted(candidate, normalized, nestingJoins))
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
        .filter(candidate ->
            matchesNestingDotted(candidate, resolvedQualified, nestingJoins))
        .toList();
  }
}
