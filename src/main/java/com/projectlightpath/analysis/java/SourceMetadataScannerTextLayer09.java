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
   * The round-13 R13-1 sentinel, widened by the round-15 R15-1
   * fold (thread 5009969255, PLAN-321 §31.1) and re-based by the
   * round-17 R17-1 fold (thread 5011238084, PLAN-321 §33.10 A1):
   * true when the view of the block contains ANY UNICODE ESCAPE —
   * a backslash followed by one or more {@code u} characters and
   * four hex digits (JLS 3.2/3.3 translate the escape BEFORE
   * tokenization; an escape outside literals can reshape ANY
   * token — a parenthesis, whitespace, a name character — so the
   * text layer cannot cheaply separate grammar-bearing escapes
   * from grammar-neutral ones; the whole row declines, the
   * fail-closed direction). Runs on the COMMENT-AWARE literal
   * mask ({@code maskLiteralsKeepComments}): an escape inside a
   * STRING, CHAR, or TEXT-BLOCK literal is masked away and never
   * declines a valid row, but an escape inside a COMMENT is
   * VISIBLE — javac translates it before comment recognition, so
   * a {@code \u000a} in a {@code //} comment is real syntax signal
   * (the comment ENDS at the translated newline and whatever
   * follows becomes active code). RECEIPTED over-declines, both
   * classes: (a) a GRAMMAR-NEUTRAL escape in a BLOCK comment, or
   * a non-newline escape in a line comment, declines although it
   * cannot reshape syntax (the R15-1 grammar-neutral receipt);
   * (b) the sentinel scans the WHOLE RAW BLOCK of every row — an
    * escape anywhere in the block declines the row — and since
    * the round-17 A10 fold the decline is VALUE-CHANGING on BOTH
    * provenances (explicit rows included: the R10-1
    * value-equivalence receipt is RETIRED for the escape class —
    * the canonical scan is untrustworthy whenever the
    * comment-aware view carries an escape), the value never
    * mints, and the evidence seam carries the unicode reason
    * under every verdict (cell 6q-g).
   * DELIBERATE over-decline (receipted): a grammar-neutral legal
   * escape (an escaped letter in an identifier) also declines —
   * the fail-closed direction per the adapter doctrine.
   */
  private static final Pattern UNICODE_ESCAPE =
      Pattern.compile("\\\\u++[0-9A-Fa-f]{4}");

  static boolean containsUnicodeEscapedAnnotationHead(String block) {
    String masked = maskLiteralsKeepComments(block == null ? "" : block);
    return UNICODE_ESCAPE.matcher(masked).find()
        // The fresh-eyes round-1 terminator fold (JLS 3.3.2): an
        // escape for a QUOTE, APOSTROPHE, or LINE TERMINATOR inside
        // a literal is a COMPILE-TIME ERROR (translation precedes
        // lexing; the literal breaks) — the masker hides it, so the
        // block-level view alone minted PROVEN over the rejected
        // source (the RED receipt: the not-wildcard-bound qualified
        // value minted; the in-literal second view is scoped to
        // wildcard-bound rows only). The mask is LENGTH-PRESERVING:
        // a raw escape whose backslash the masker blanked was
        // inside a literal; the terminator-value decode then
        // declines the row. RECEIPTED over-decline (the OCR round-3
        // correction, tightened at the synthesis F7): the masker
        // blanks TEXT-BLOCK interiors with the same filler, so a
        // folded QUOTE or a folded LINE TERMINATOR (the 000a
        // spelling — a text block terminates on """, not the
        // folded character)
        // inside a text block also declines — both legal, both the
        // fail-closed direction; a per-kind mask would change the
        // shared masker's contract, so the over-decline is
        // deliberate. Outside a literal the block-level view
        // already catches every escape.
        || containsLiteralTerminatorUnicodeEscape(block, masked);
  }

  /** True when a terminator escape (0022/0027/000a/000d) sits
   *  inside a literal in the RAW block (JLS 3.3.2's error class).
   *  Takes the caller's length-preserving mask — the OCR round-3
   *  fold: no second state-machine pass. */
  private static boolean containsLiteralTerminatorUnicodeEscape(
      String block, String masked) {
    if (block == null) {
      return false;
    }
    java.util.regex.Matcher raw = UNICODE_ESCAPE.matcher(block);
    while (raw.find()) {
      // The OCR pass-7 fold: the masker is LENGTH-PRESERVING with the
      // ' ' filler, so a position the masker blanked reads ' ' in the
      // masked view while the raw view holds the escape's own
      // backslash (the regex matched there — raw can never hold ' '
      // at the match start; the former `!= ' '` conjunct was dead).
      if (masked.charAt(raw.start()) == ' ') {
        // The OCR round-7 fold (JLS 3.3 backslash eligibility): a
        // raw match starting at a backslash that is ITSELF escaped
        // (an odd run of preceding backslashes — `"\\u0022"` is an
        // escaped backslash followed by the characters u0022, not
        // a unicode escape) is not an escape at all; skipping it
        // removes the false-decline class (the fail-closed
        // direction stays for genuine in-literal terminators).
        int backslashes = 0;
        for (int before = raw.start() - 1; before >= 0
            && block.charAt(before) == '\\'; before--) {
          backslashes++;
        }
        if ((backslashes & 1) == 1) {
          continue;
        }
        String escape = raw.group();
        String hex = escape.substring(escape.lastIndexOf('u') + 1);
        int value = Integer.parseInt(hex, 16);
        if (value == 0x22 || value == 0x27
            || value == 0x0a || value == 0x0d) {
          return true;
        }
      }
    }
    return false;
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
    return UNICODE_ESCAPE.matcher(arguments == null ? "" : arguments)
        .find();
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
