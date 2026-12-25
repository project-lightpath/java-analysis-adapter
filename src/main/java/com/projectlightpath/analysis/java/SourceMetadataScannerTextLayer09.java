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
   * True when a SIMPLE-spelled occurrence of {@code name} sits
   * NESTED inside the VALUE of ANOTHER annotation in the block (a
   * wrapper's argument list) — the CodeRabbit round-5 leak fold
   * (#321, thread 4995032534, PLAN-321 §21.3): such an occurrence
   * applies to the WRAPPER's own member, never to the class or
   * method, and its value is never the site's route metadata. The
   * row's OWN spellings are never wrappers — the round-6
   * narrowing (thread 4996439504, PLAN-321 §22.1): the skip is
   * the SIMPLE name plus the row's CANONICAL QUALIFIED names
   * (the canonicalFqns argument — the jakarta/javax parity pair
   * included), NEVER a bare endsWith suffix match (a FOREIGN
   * qualified wrapper `@other.Path(@Path("/leak"))` ends in
   * `.Path` but is a WRAPPER — its argument list IS scanned);
   * a QUALIFIED nested spelling inside a wrapper
   * ({@code @Wrap(@jakarta...Path)}) is the #262 canonical-import
   * residual and is NOT flagged (the owner's carve-out). Reuses
   * the #300-hardened occurrence machinery — no new regex.
   */
  static boolean simpleOccurrenceNestedInWrapperValue(
      String block, String name, java.util.Set<String> canonicalFqns) {
    String source = stripComments(block == null ? "" : block);
    String searchSource = maskStringLiterals(source);
    Matcher matcher = ANNOTATION_OCCURRENCE.matcher(searchSource);
    while (matcher.find()) {
      String fullName = normalizedAnnotationCapture(
          matcher.group().substring(1), searchSource, matcher.end());
      if (fullName == null
          || fullName.equals(name)
          || canonicalFqns.contains(fullName)) {
        // The row's own spellings — the simple name and the
        // canonical qualified names — are never wrappers (the
        // round-6 narrowing: a FOREIGN qualified wrapper does NOT
        // match and IS scanned).
        continue;
      }
      int end = matcher.end();
      while (end < source.length()
          && Character.isWhitespace(source.charAt(end))) {
        end++;
      }
      if (end >= source.length() || source.charAt(end) != '(') {
        continue;
      }
      int closing = matchingDelimiter(source, end, '(', ')');
      if (closing < 0) {
        continue;
      }
      String argumentText = source.substring(end + 1, closing);
      for (SourceMetadataScannerState.AnnotationOccurrence nested
          : annotationOccurrences(argumentText, name)) {
        // The round-7 R7-1 fold (thread 5001444480): the parsed
        // TYPE, never the raw text prefix — a QUALIFIED foreign
        // nested spelling (`@PathGroup.Path(...)`) starts with
        // `@Path` but is not the row name; a qualified CANONICAL
        // nested spelling (the #262 residual) parses to its
        // dotted FQN and is likewise unflagged.
        if (SourceMetadataScanner.annotationType(nested.source())
            .equals(name)) {
          return true;
        }
      }
    }
    return false;
  }

  /**
   * The unicode-escape gate: true when the RAW block contains any
   * unicode-escape spelling (JLS 3.3 translates escapes before
   * lexing, so a text layer cannot cheaply classify escape shapes —
   * presence is the fail-closed gate). The consult
   * (UnicodeEscapeStructureConsult, parse-only javac, both views)
   * owns every decline decision. Receipts: PLAN-321 \u00a733.10,
   * rounds 13-25.
   */
  private static final Pattern UNICODE_ESCAPE =
      Pattern.compile("\\\\u++[0-9A-Fa-f]{4}");

  static boolean containsUnicodeEscapedAnnotationHead(String block) {
    // 1. Presence-only: any escape-shaped match fires the gate.
    // 2. Block-scoped: escapes outside the row's block never fire.
    // 3. The consult un-declines grammar-neutral shapes, declines the rest.
    return UNICODE_ESCAPE.matcher(block == null ? "" : block).find();
  }

  /**
   * True when the regex match at {@code matchStart} begins at a
   * backslash that is ITSELF escaped — an ODD run of preceding
   * backslashes (JLS 3.3 eligibility; the round-21 B1 extraction of
   * the round-7 parity check, shared by the block-level scan and the
   * terminator helper so the discipline cannot drift between them).
   */
  private static boolean isEscapedBackslashRun(
      String rawSource, int matchStart) {
    if (rawSource == null) {
      return false;
    }
    int backslashes = 0;
    for (int before = matchStart - 1; before >= 0
        && rawSource.charAt(before) == '\\'; before--) {
      backslashes++;
    }
    return (backslashes & 1) == 1;
  }



  /**
   * The round-17 R17-6 second view (thread 5011238109, PLAN-321
   * §33.6/A4): true when the ANNOTATION ARGUMENT text contains a
   * Unicode escape INSIDE its value — javac translates the escape
   * within the literal (JLS 3.3), so the value javac reads differs
   * from the raw textual argument (an {@code @Path("/a\\u0040b")}
   * value is {@code /a@b} to javac). Scoped to the occurrence's
   * argument text ONLY — an escape in an unrelated literal
   * elsewhere in the row never fires — and consulted ONLY on the
   * WILDCARD-BOUND trust ladder (the A7 guard at the call site).
   * The over-decline receipt: an in-literal escape is always
   * grammar-neutral, so the decline is the fail-closed direction
   * over legal shapes, owner-overridable to DECODE.
   */
  static boolean containsUnicodeEscapeInLiteral(String arguments) {
    // The round-23 parity fix: the bare find() matched PARITY-
    // DISQUALIFIED spellings too — a literal backslash followed by
    // the text u0041 ("\\u0041") is legal Java with NO escape, yet
    // matched and declined the row. The same isEscapedBackslashRun
    // eligibility check the block-level (:220) and terminator (:310)
    // matchers apply.
    String text = arguments == null ? "" : arguments;
    java.util.regex.Matcher inLiteral = UNICODE_ESCAPE.matcher(text);
    while (inLiteral.find()) {
      if (!isEscapedBackslashRun(text, inLiteral.start())) {
        return true;
      }
    }
    return false;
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
