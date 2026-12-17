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
    Matcher matcher = Pattern.compile(
        // R7-11: the name ends at a JAVA IDENTIFIER boundary, never the
        // regex word boundary — `$` is an identifier part (`@Vetoed$Other`
        // is a different annotation) and a trailing `.` is a qualified
        // continuation (`@demo.Vetoed.Other` never inner-matches).
        "@(?:[\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}.]*\\.)?"
            + Pattern.quote(name) + "(?![\\p{javaJavaIdentifierPart}.])").matcher(searchSource);
    while (matcher.find()) {
      int occurrenceStart = matcher.start();
      int end = matcher.end();
      while (end < source.length() && Character.isWhitespace(source.charAt(end))) {
        end++;
      }
      String arguments = "";
      int argumentsStart = -1;
      if (end < source.length() && source.charAt(end) == '(') {
        int closing = matchingDelimiter(source, end, '(', ')');
        if (closing < 0) {
          continue;
        }
        arguments = source.substring(end + 1, closing);
        argumentsStart = end;
        end = closing + 1;
      }
      result.add(new AnnotationOccurrence(
          arguments,
          source.substring(occurrenceStart, end).replaceAll("\\s+", " ").trim(),
          occurrenceStart,
          end,
          argumentsStart));
    }
    return List.copyOf(result);
  }

  /**
   * The APPLIED-POSITION check (the round-4 GROUP A selection): one
   * occurrence is APPLIED to the declaration when the text from its
   * end reaches the BLOCK END over the declaration vocabulary —
   * whitespace, balanced annotations, modifiers, and the declarator
   * tail with angle-bracket depth (a comma or {@code ?} inside angle
   * brackets is not a terminator; {@code =} {@code )} {@code ;} or a
   * depth-zero comma mean the occurrence sits in an argument interior
   * and is NOT applied — fail closed on any other character, the
   * invisible-skip discipline). Offsets are relative to
   * {@code stripComments(block)} — the same string the scan built.
   */
  static boolean appliedToEnd(String block, AnnotationOccurrence occurrence) {
    String source = stripComments(block == null ? "" : block);
    int[] state = {occurrence.end(), 0};
    while (state[0] < source.length()) {
      if (!appliedScanStep(source, state)) {
        return false;
      }
    }
    return true;
  }

  /**
   * One walk step (the position-based terminal — reaching the block
   * end — is checked by the caller's loop before any classification):
   * whitespace, a balanced annotation, an identifier run, the tail
   * punctuation, angle-depth-tracked commas and {@code ?}, or a
   * modifier keyword advance the cursor; anything else fails closed.
   */
  private static boolean appliedScanStep(String source, int[] state) {
    int cursor = state[0];
    char current = source.charAt(cursor);
    if (Character.isWhitespace(current)) {
      state[0] = cursor + 1;
      return true;
    }
    if (current == '@') {
      int annotationEnd = appliedScanAnnotationEnd(source, cursor);
      if (annotationEnd < 0) {
        return false;
      }
      state[0] = annotationEnd;
      return true;
    }
    // R18-3: `non-sealed` is a legal class modifier — recognized as a
    // complete token BEFORE the identifier run consumes `non` and
    // rejects the hyphen.
    if (current == 'n' && source.startsWith("non-sealed", cursor)
        && (cursor == 0
            || !Character.isJavaIdentifierPart(source.charAt(cursor - 1)))) {
      int after = cursor + "non-sealed".length();
      if (after >= source.length()
          || !Character.isJavaIdentifierPart(source.charAt(after))) {
        state[0] = after;
        return true;
      }
    }
    if (Character.isJavaIdentifierStart(current)) {
      state[0] = appliedIdentifierEnd(source, cursor);
      return true;
    }
    if (current == '.' || current == '[' || current == ']') {
      state[0] = cursor + 1;
      return true;
    }
    if (current == '<') {
      state[1] = state[1] + 1;
      state[0] = cursor + 1;
      return true;
    }
    if (current == '>') {
      if (state[1] > 0) {
        state[1] = state[1] - 1;
      }
      state[0] = cursor + 1;
      return true;
    }
    // R10-2: the angle-interior tokens (`&`, commas, `?`) and the
    // modifier keywords live in the tail step helper.
    int tailStep = appliedTailStep(source, cursor, state[1]);
    if (tailStep >= 0) {
      state[0] = tailStep;
      return true;
    }
    return false;
  }

  /**
   * The tail step (R10-2): the angle-interior tokens — accepted ONLY at
   * depth > 0 (a depth-0 `&` is not legal applied-tail grammar and
   * stays fail-closed) — and the modifier keywords. -1 = fail closed.
   */
  private static int appliedTailStep(String source, int cursor, int angleDepth) {
    if (angleDepth > 0
        && (source.charAt(cursor) == ','
            || source.charAt(cursor) == '?'
            || source.charAt(cursor) == '&')) {
      return cursor + 1;
    }
    if (startsModifierKeyword(source, cursor)) {
      return cursor + modifierKeywordLength(source, cursor);
    }
    return -1;
  }

  private static int appliedIdentifierEnd(String source, int from) {
    int cursor = from;
    while (cursor < source.length()
        && Character.isJavaIdentifierPart(source.charAt(cursor))) {
      cursor++;
    }
    return cursor;
  }

  /**
   * The PARAMETER-APPLIED check (the round-7 GROUP K rule): an
   * occurrence on a parameter is applied iff BOTH the paren depth AND
   * the angle-bracket depth at its start — computed over the block
   * from its beginning, over the same stripped/masked string the scan
   * builds — are ZERO (a value-nested occurrence sits inside its
   * annotation's argument parens; a type-argument annotation sits
   * inside angle brackets), AND the forward walk (the shared
   * vocabulary, the angle state seeded) reaches the parameter's own
   * boundary: a depth-zero comma or the list end.
   */
  static boolean appliedToParameter(String block, AnnotationOccurrence occurrence) {
    String source = stripComments(block == null ? "" : block);
    int[] depths = blockDepthsAt(source, occurrence.start());
    if (depths[0] != 0 || depths[1] != 0) {
      return false;
    }
    int[] state = {occurrence.end(), depths[1]};
    while (state[0] < source.length()) {
      char current = source.charAt(state[0]);
      if (current == ',' && state[1] == 0) {
        return true;
      }
      if (!appliedScanStep(source, state)) {
        return false;
      }
    }
    return true;
  }

  /**
   * The paren and angle depths at one position, from the string's
   * start. R21-1: measured on the LITERAL-MASKED source (a literal
   * `")"` never closes a paren) and the angle brackets are counted
   * ONLY outside parens (an annotation argument `@Flag(1 < 2)` never
   * opens a generic depth); the paren depth is clamped so a stray
   * closer cannot poison it negative.
   */
  private static int[] blockDepthsAt(String source, int position) {
    String masked = SourceMetadataScanner.maskStringLiterals(source);
    int parenDepth = 0;
    int angleDepth = 0;
    for (int index = 0; index < position && index < masked.length(); index++) {
      char current = masked.charAt(index);
      if (current == '(') {
        parenDepth++;
      } else if (current == ')') {
        parenDepth = Math.max(0, parenDepth - 1);
      } else if (parenDepth == 0 && current == '<') {
        angleDepth++;
      } else if (parenDepth == 0 && current == '>') {
        angleDepth = Math.max(0, angleDepth - 1);
      }
    }
    return new int[] {parenDepth, angleDepth};
  }

  private static final List<String> APPLIED_SCAN_MODIFIERS = List.of(
      "public", "protected", "private", "static", "final", "synchronized",
      "abstract", "native", "default", "strictfp", "sealed", "transient",
      "volatile");

  private static boolean startsModifierKeyword(String source, int cursor) {
    return APPLIED_SCAN_MODIFIERS.stream().anyMatch(keyword ->
        source.startsWith(keyword, cursor)
            && !isIdentifierPartBefore(source, cursor)
            && !isIdentifierPartAfter(source, cursor + keyword.length()));
  }

  private static int modifierKeywordLength(String source, int cursor) {
    return APPLIED_SCAN_MODIFIERS.stream()
        .filter(keyword -> source.startsWith(keyword, cursor))
        .filter(keyword -> !isIdentifierPartBefore(source, cursor)
            && !isIdentifierPartAfter(source, cursor + keyword.length()))
        .mapToInt(String::length)
        .max().orElse(0);
  }

  private static boolean isIdentifierPartBefore(String source, int cursor) {
    return cursor > 0 && Character.isJavaIdentifierPart(source.charAt(cursor - 1));
  }

  private static boolean isIdentifierPartAfter(String source, int cursor) {
    return cursor < source.length()
        && Character.isJavaIdentifierPart(source.charAt(cursor));
  }

  /**
   * The index just past one annotation at {@code from} — its qualified
   * name and, when present, its BALANCED argument list; -1 when the
   * annotation cannot be parsed (the JavacTypeParameterClause
   * {@code annotationEnd} semantics, local to this scan's string).
   */
  private static int appliedScanAnnotationEnd(String source, int from) {
    // R18-4: the qualified name is consumed SEGMENT BY SEGMENT with
    // whitespace tolerated around every dot (`@demo . Label(1)` is
    // legal Java); the balanced argument list follows as one span.
    int nameEnd = from + 1;
    while (true) {
      while (nameEnd < source.length()
          && Character.isJavaIdentifierPart(source.charAt(nameEnd))) {
        nameEnd++;
      }
      int dot = nameEnd;
      while (dot < source.length()
          && Character.isWhitespace(source.charAt(dot))) {
        dot++;
      }
      if (dot >= source.length() || source.charAt(dot) != '.') {
        break;
      }
      int next = dot + 1;
      while (next < source.length()
          && Character.isWhitespace(source.charAt(next))) {
        next++;
      }
      if (next >= source.length()
          || !Character.isJavaIdentifierStart(source.charAt(next))) {
        break;
      }
      nameEnd = next;
    }
    while (nameEnd < source.length()
        && Character.isWhitespace(source.charAt(nameEnd))) {
      nameEnd++;
    }
    if (nameEnd >= source.length() || source.charAt(nameEnd) != '(') {
      return nameEnd;
    }
    int closing = matchingDelimiter(source, nameEnd, '(', ')');
    return closing < 0 ? -1 : closing + 1;
  }

  /**
   * True when one occurrence lies INSIDE a repeatable container's
   * argument span (the round-4 container carve-out): the container
   * annotation's occurrence encloses this one. Used only by the
   * widened FES selection.
   */
  static boolean containedByContainer(
      String block, AnnotationOccurrence occurrence, Set<String> containerNames) {
    if (containerNames.isEmpty() || occurrence.start() < 0) {
      return false;
    }
    // The IMMEDIATELY enclosing container (the greatest start) must itself
    // be APPLIED (round-5 refinement): a container that is only a VALUE of
    // another annotation (@Carrier(@KafkaListeners({...}))) does not carry
    // the contained application to the declaration.
    AnnotationOccurrence innermost = null;
    for (String containerName : containerNames) {
      for (AnnotationOccurrence container : annotationOccurrences(block, containerName)) {
        if (container.start() < occurrence.start()
            && occurrence.end() <= container.end()
            && (innermost == null || container.start() > innermost.start())) {
          innermost = container;
        }
      }
    }
    return innermost != null && appliedToEnd(block, innermost);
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
    if (normalized.equals("Class")) {
      return Optional.of("java.lang.Class");
    }
    if (normalized.equals("Proxy") && hasOnDemandImport(sourceFile, "java.lang.reflect")) {
      return Optional.of("java.lang.reflect.Proxy");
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
