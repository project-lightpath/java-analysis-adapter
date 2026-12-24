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
   * DELIBERATE over-decline (receipted, REVISED at the round-21
   * B1/B2 folds): a grammar-neutral legal escape does NOT decline
   * when backslash eligibility disqualifies it (the shared parity
   * helper — an escaped backslash plus the characters u0041 is
   * never an escape), and the terminator decline is LITERAL-KIND-
   * AWARE: a folded apostrophe in a STRING and a folded quote in a
   * CHAR are LEGAL (the kinds own terminators alone break the
   * literal); TEXT BLOCKS break on none of the four terminator
   * values.
   * <p>THE ROUND-21 B3 FOLD (thread 5028898969, the owner's
   * OPTION-A ruling): the remaining CODE/COMMENT-position decline
   * is no longer RAW-TEXT — this sentinel is now the GATE of the
   * {@link UnicodeEscapeStructureConsult} (parse-only javac, both
   * views): the row declines only on a STRUCTURAL-SYMMETRIC
   * raw-vs-folded annotation disagreement (either direction) or an
   * ERRORED parse (the R3 fail-closed rule — a parse with ERROR
   * diagnostics keeps this text-layer verdict; recovered names are
   * never promoted). The grammar-neutral escape class (a comment
   * escape beside live annotations) UN-DECLINES — the R15-1 receipt
   * is RETIRED for those shapes (cells 6q-g/6q-j/6q-n); the wrapper
   * family keeps its declines through the disagreement (6r-6y) and
   * the lookalike/terminator classes through the R3 gate (6z, 6q-m
   * — their folded parses are javac-error shapes by construction).
   */
  private static final Pattern UNICODE_ESCAPE =
      Pattern.compile("\\\\u++[0-9A-Fa-f]{4}");

  static boolean containsUnicodeEscapedAnnotationHead(String block) {
    String masked = maskLiteralsKeepComments(block == null ? "" : block);
    // The round-21 B1 fold (5028899039): the block-level scan gains the
    // backslash-eligibility parity check the terminator helper already
    // carries — an ODD run of preceding backslashes means the match's
    // own backslash is escaped (`\\u0041` in a comment is an escaped
    // backslash plus the characters u0041, legal Java, NO escape) —
    // the block-level and terminator sites share the helper so the
    // check cannot drift; the in-literal matcher (:417) gained the
    // same parity check at round-23 — the former "two sites" claim
    // silently excluded it and the drift the claim forbade was live.
    // The mask is LENGTH-PRESERVING and comments stay VISIBLE in both
    // views, so the parity check reads the raw block at the masked
    // match's position directly.
    java.util.regex.Matcher blockLevel =
        UNICODE_ESCAPE.matcher(masked);
    // The recall-6 laziness fix: the comment-stripped view is O(n)
    // (the fold scan + the comment-masker state machine) and the
    // overwhelmingly common call has NO parity-disqualified match at
    // all — compute it lazily, on the first disqualified match only
    // (the recall-run hoist moved it out of the loop; this moves it
    // out of the common path entirely).
    // The escape-awareness fix it carries: javac translates the
    // line-terminator escapes BEFORE comment recognition, so a
    // parity-disqualified match AFTER a folded in-comment newline is
    // CODE to javac but comment to the raw-view stripper — the same
    // length-preserving fold the PermitsAstIndex chain uses aligns
    // the classification.
    String commentStripped = null;
    while (blockLevel.find()) {
      if (isEscapedBackslashRun(block, blockLevel.start())) {
        if (commentStripped == null) {
          commentStripped = SourceMetadataScanner.stripComments(
              PermitsAstIndex.foldLineTerminatorEscapes(
                  block == null ? "" : block));
        }
        // The round-21 lookalike arm (the B3 preflight's probe-b
        // receipt): a PARITY-DISQUALIFIED match means an escaped
        // backslash — legal only inside a LITERAL or a COMMENT. The
        // B1 loop only sees comment/code positions (literal interiors
        // are mask-blanked), so the comment-stripped view (length-
        // preserving) decides: blanked at the position = comment =
        // LEGAL, skip; still visible = CODE position, where a bare
        // backslash is javac-ILLEGAL ("illegal character '\\'")
        // — DECLINE, the fail-closed lookalike class (the 6z
        // receipt: the R15-1 over-decline re-receipted for the
        // ILLEGAL lookalike only).
        if (commentStripped.length() > blockLevel.start()
            && commentStripped.charAt(blockLevel.start()) != ' ') {
          return true;
        }
        continue;
      }
      return true;
    }
    // The fresh-eyes round-1 terminator fold (JLS 3.3.2): an
    // escape for a QUOTE, APOSTROPHE, or LINE TERMINATOR inside
    // a literal is a COMPILE-TIME ERROR per the LITERAL KIND (the
    // round-21 B2 fold: a folded apostrophe in a STRING and a
    // folded quote in a CHAR are LEGAL — only the kinds' own
    // terminators break them) — the masker hides it, so the
    // block-level view alone minted PROVEN over the rejected
    // source (the RED receipt: the not-wildcard-bound qualified
    // value minted; the in-literal second view is scoped to
    // wildcard-bound rows only). The mask is LENGTH-PRESERVING:
    // a raw escape whose backslash the masker blanked was
    // inside a literal; the kind-aware terminator decode then
    // declines the row.
    return containsLiteralTerminatorUnicodeEscape(block, masked);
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

  /** True when a terminator escape (0022/0027/000a/000d) sits
   *  inside a literal in the RAW block (JLS 3.3.2's error class).
   *  Takes the caller's length-preserving mask — the OCR round-3
   *  fold: no second state-machine pass. The round-21 B2 fold
   *  (5028899026): the check is LITERAL-KIND-AWARE — a folded
   *  apostrophe in a STRING and a folded quote in a CHAR are LEGAL
   *  (javac reads them as ordinary characters); only the kind's own
   *  terminators break the literal. The kind is read by walking the
   *  MASK back from the escape to the literal's opening delimiter:
   *  interiors are blanked, so the nearest non-blank char before
   *  the escape is the opener (a '"' — and the two-char check
   *  masked[open-1]=='"' && masked[open-2]=='"' distinguishes a
   *  TEXT BLOCK, whose terminators are NONE of the four values —
   *  true per-kind semantics; the former F7 receipt's deliberate
   *  text-block over-decline is REVISED by this fold). */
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
        // The round-21 B1 fold: the shared parity helper.
        if (isEscapedBackslashRun(block, raw.start())) {
          continue;
        }
        String escape = raw.group();
        String hex = escape.substring(escape.lastIndexOf('u') + 1);
        int value = Integer.parseInt(hex, 16);
        if (terminatorBreaksLiteralKind(masked, raw.start(), value)) {
          return true;
        }
      }
    }
    return false;
  }

  /**
   * True when the folded {@code value} terminates the enclosing
   * literal KIND (the B2 walk-back): STRING literals break on the
   * double quote (0x22) and line terminators; CHAR literals on the
   * apostrophe (0x27) and line terminators; TEXT BLOCKS on none of
   * the four (they terminate on the """ sequence — a real newline
   * inside one is ordinary content). The walk-back finds the opener
   * in the MASK (interiors blanked, length-preserving): the nearest
   * non-blank char before the escape.
   */
  private static boolean terminatorBreaksLiteralKind(
      String masked, int escapeStart, int value) {
    int open = -1;
    for (int before = escapeStart - 1; before >= 0; before--) {
      char c = masked.charAt(before);
      // The recall-run fix: the masker PRESERVES line terminators
      // inside literal interiors (multi-line text blocks) \u2014 they
      // are content, not the opener. Skipping them cannot cross a
      // literal boundary: the interiors are otherwise fully blanked
      // and the opener quote is non-blank.
      if (c != ' ' && c != '\n' && c != '\r') {
        open = before;
        break;
      }
    }
    if (open < 0) {
      // No opener found (an escape before any literal — the caller
      // only reaches here for masker-blanked positions, so this is
      // defensive; fail-closed).
      return value == 0x22 || value == 0x27
          || value == 0x0a || value == 0x0d;
    }
    // The recall pass's opener/closer fix: the former three-quote
    // check misread a text-block CLOSER followed by a string opener
    // (the closing quotes stay unmasked) as a text-block opener, so
    // a terminator escape inside that STRING broke nothing and the
    // row minted over javac-rejected source — with the gate blocking
    // the B3 consult, R3 could not catch it. The JLS 3.10.6 rule
    // discriminates structurally: an OPENING quote run is followed
    // by only whitespace to the line terminator; a closer run is
    // followed by code (the next literal or statement).
    boolean textBlock = false;
    if (masked.charAt(open) == '"') {
      int runStart = open;
      while (runStart - 1 >= 0 && masked.charAt(runStart - 1) == '"') {
        runStart--;
      }
      int runEnd = open;
      while (runEnd + 1 < masked.length()
          && masked.charAt(runEnd + 1) == '"') {
        runEnd++;
      }
      if (runEnd - runStart + 1 >= 3) {
        boolean openerFollows = true;
        for (int after = runEnd + 1; after < masked.length(); after++) {
          char c = masked.charAt(after);
          if (c == '\n' || c == '\r') {
            break;
          }
          if (c != ' ' && c != '\t') {
            openerFollows = false;
            break;
          }
        }
        textBlock = openerFollows;
      }
    }
    if (textBlock) {
      return false;
    }
    if (masked.charAt(open) == '\'') {
      // CHAR literal: the apostrophe and line terminators break it.
      return value == 0x27 || value == 0x0a || value == 0x0d;
    }
    // STRING literal (the default opener '"'): the double quote and
    // line terminators break it.
    return value == 0x22 || value == 0x0a || value == 0x0d;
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
