package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Responsibility layer for the source-backed Java metadata scanner. */
abstract class SourceMetadataScannerTextLayer09 extends SourceMetadataScannerTextLayer08 {

  SourceMetadataScannerTextLayer09(AnalysisContext context) {
    super(context);
  }



  /** Finds annotation occurrences with balanced argument extraction. */
static List<AnnotationOccurrence> annotationOccurrences(String block, String name) {
    List<AnnotationOccurrence> result = new ArrayList<>();
    String source = stripComments(block == null ? "" : block);
    String searchSource = maskStringLiterals(source);
    // #300 (PLAN-300 §3): ONE possessive full-name occurrence pattern plus
    // POST-MATCH comparison — an in-regex target/prefix design either
    // inner-matches qualified continuations or hangs on tight-dot failure
    // input (round-2 plan-review probes). The match is the COMPLETE
    // annotation name by construction (identifier-part classes include
    // `$`; tight dots collapse into the tail class), so `@demo.Vetoed.Other`
    // and `@ jakarta . x . Vetoed . More` match as FULL names and fail the
    // comparison below — the boundary is structural, never a lookahead.
    Matcher matcher = ANNOTATION_OCCURRENCE.matcher(searchSource);
    while (matcher.find()) {
      String fullName = normalizedAnnotationCapture(
          matcher.group().substring(1), searchSource, matcher.end());
      if (fullName == null
          || !fullName.equals(name) && !fullName.endsWith("." + name)) {
        continue;
      }
      int end = matcher.end();
      while (end < source.length() && Character.isWhitespace(source.charAt(end))) {
        end++;
      }
      String arguments = "";
      if (end < source.length() && source.charAt(end) == '(') {
        int closing = matchingDelimiter(source, end, '(', ')');
        if (closing < 0) {
          continue;
        }
        arguments = source.substring(end + 1, closing);
        end = closing + 1;
      }
      // The occurrence spelling carries the DOT-NORMALIZED, whitespace-free
      // name (`@ Query` IS `@Query`, a spaced qualified name IS its compact
      // spelling — R1) while the argument tail keeps today's whitespace
      // collapse; compact inputs are byte-identical to the pre-#300
      // transform (the head never contained whitespace there).
      String occurrenceHead = SourceMetadataScannerState.normalizeAnnotationText(
          source.substring(matcher.start(), matcher.end()));
      String occurrenceTail = source.substring(matcher.end(), end);
      result.add(new AnnotationOccurrence(
          arguments,
          (occurrenceHead + occurrenceTail).replaceAll("\\s+", " ").trim()));
    }
    return List.copyOf(result);
  }

  /**
   * Whether the block carries a QUALIFIED occurrence whose spelling is
   * one of the canonical types: the escape-decline probe shared by the
   * abstention seams. The occurrence matcher masks string literals and
   * comments, so literal text never counts; a qualified canonical
   * occurrence on an escape-bearing file is certainly declined by the
   * canonical consult (the always-run QCR arm) - what the abstention
   * consumers need to detect, never the occurrence's value.
   */
static boolean carriesQualifiedCanonicalOccurrence(
      String block, String name, Set<String> canonical) {
    return annotationOccurrences(block, name).stream()
        .map(occurrence -> annotationType(occurrence.source()))
        .anyMatch(type -> type.contains(".") && canonical.contains(type));
  }

  /** Returns the outermost generic argument text from one declared type. */
static String genericArguments(String source) {
    int opening = source.indexOf('<');
    if (opening < 0) {
      return "";
    }
    int closing = matchingDelimiter(source, opening, '<', '>');
    return closing > opening ? source.substring(opening + 1, closing) : "";
  }

  /** Applies one on-demand import lookup to either source or JDK type candidates. */
static List<String> onDemandImportedTypeNames(
      String type, SourceFile sourceFile, Stream<String> candidates) {
    String simpleType = type;
    int nestedSeparator = type.indexOf('.');
    if (nestedSeparator >= 0) {
      simpleType = type.substring(0, nestedSeparator);
    }
    Set<String> packages = onDemandImportPackages(sourceFile);
    String suffix = type.substring(simpleType.length());
    String requestedSimpleType = simpleType;
    return candidates
        .filter(candidate -> packages.contains(packageName(candidate)))
        .filter(candidate -> qualifiedSimpleName(candidate).equals(requestedSimpleType))
        .map(candidate -> candidate + suffix)
        .distinct()
        .toList();
  }

  Optional<String> knownOwnerType(String normalized, SourceFile sourceFile) {
    if (normalized.equals("java.lang.Class") || normalized.equals("java.lang.reflect.Proxy")) {
      return Optional.of(normalized);
    }
    if (normalized.equals("java.lang.ClassLoader")
        || normalized.equals("java.lang.reflect.Method")
        || normalized.equals("java.lang.reflect.Constructor")
        || normalized.equals("java.lang.reflect.InvocationHandler")) {
      return Optional.of(normalized);
    }
    // The implicit java.lang.Class admit fail-closes on an
    // escape-bearing requesting file: an escape-spelled
    // `import <pkg>.Class;` shadows the implicit java.lang binding
    // (JLS 6.4.1/6.3) and is invisible to every raw-view scan —
    // the Proxy arm two branches down carries the same class.
    // (The escape conjunct is the blanket approximation: on
    // facts-bearing files an import-position escape is javac-grounded
    // and over-declines there — the threading-family residual.)
    if (normalized.equals("Class")
        && !MintArbitrationImportGuards.unicodeEscapePresent(
            (SourceMetadataScanner) this, sourceFile)) {
      return Optional.of("java.lang.Class");
    }
    if (normalized.equals("Proxy")
        // The wildcard-dependent Proxy admit fails closed on an
        // escape-bearing requesting file: an escaped single-type
        // import of another Proxy shadows the on-demand import (JLS
        // 6.4.1) and is invisible to hasOnDemandImport's raw scan.
        // This conjunct keeps the SITE independently safe.
        && !MintArbitrationImportGuards.unicodeEscapePresent(
            (SourceMetadataScanner) this, sourceFile)
        && hasOnDemandImport(sourceFile, "java.lang.reflect")) {
      return Optional.of("java.lang.reflect.Proxy");
    }
    // The implicit java.lang / java.lang.reflect admits fail closed
    // on an escape-bearing requesting file: an escape-spelled single-type
    // import of the same simple name shadows the implicit binding
    // (JLS 6.4.1/6.3) and is invisible to every raw-view scan —
    // the Class and Proxy arms above carry the same class.
    if (MintArbitrationImportGuards.unicodeEscapePresent(
            (SourceMetadataScanner) this, sourceFile)) {
      return Optional.empty();
    }
    return switch (normalized) {
      case "Method" -> Optional.of("java.lang.reflect.Method");
      case "Constructor" -> Optional.of("java.lang.reflect.Constructor");
      case "ClassLoader" -> Optional.of("java.lang.ClassLoader");
      case "InvocationHandler" -> Optional.of("java.lang.reflect.InvocationHandler");
      default -> Optional.empty();
    };
  }

static boolean isMethodTypeParameterPrefix(String prefix) {
    Set<String> modifiers = Set.of(
        "public", "protected", "private", "static", "final", "synchronized",
        "abstract", "native", "default", "strictfp");
    int index = 0;
    while (index < prefix.length()) {
      index = skipWhitespace(prefix, index);
      if (index >= prefix.length()) {
        return true;
      }
      if (prefix.charAt(index) == '@') {
        index = typeParameterAnnotationEnd(prefix, index);
        if (index < 0) {
          return false;
        }
        continue;
      }
      int tokenEnd = identifierEnd(prefix, index);
      if (tokenEnd == index || !modifiers.contains(prefix.substring(index, tokenEnd))) {
        return false;
      }
      index = tokenEnd;
    }
    return true;
  }

static String stripLeadingTypeParameterAnnotations(String parameter) {
    int index = 0;
    while (index < parameter.length()) {
      index = skipWhitespace(parameter, index);
      if (index >= parameter.length() || parameter.charAt(index) != '@') {
        break;
      }
      index = typeParameterAnnotationEnd(parameter, index);
      if (index < 0) {
        return parameter;
      }
    }
    return parameter.substring(index).trim();
  }

static void addInterfaceParents(
      List<String> result, String header, int extendsIndex, int permitsIndex) {
    if (extendsIndex >= 0) {
      int end = permitsIndex >= 0 ? permitsIndex : header.length();
      result.addAll(typeNames(header.substring(extendsIndex + "extends".length(), end)));
    }
  }
}
