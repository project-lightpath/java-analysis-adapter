package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Responsibility layer for the source-backed Java metadata scanner. */
abstract class SourceMetadataScannerTextLayer06 extends SourceMetadataScannerTextLayer05 {

  SourceMetadataScannerTextLayer06(AnalysisContext context) {
    super(context);
  }



static String qualify(String name, String packageName) {
    return name.contains(".") ? name : (packageName.isBlank() ? name : packageName + "." + name);
  }

static String simpleName(String value) {
    int dot = value.lastIndexOf('.');
    return dot < 0 ? value : value.substring(dot + 1);
  }

  /** Checks a token on the source line attributed to a provider call. */
  boolean sourceLineContains(MethodSymbol symbol, int line, String token) {
    if (line <= 0) {
      return false;
    }
    return sourceFile(symbol.owner())
        .map(file -> {
          String source = SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
          int start = lineStartOffset(source, line);
          if (start < 0) {
            return false;
          }
          int end = source.indexOf('\n', start);
          String sourceLine = source.substring(start, end < 0 ? source.length() : end);
          return sourceLine.contains(token);
        })
        .orElse(false);
  }

static boolean methodContains(SourceFile file, MethodInfo method, int offset) {
    String source = file.structuralSource();
    if (method.start() > offset || method.end() <= 0 || method.end() > source.length()
        || source.charAt(method.end() - 1) != '{') {
      return false;
    }
    int closing = matchingDelimiter(source, method.end() - 1, '{', '}');
    return closing >= offset;
  }

  /** Resolves explicit imports that can qualify a source type spelling. */
static List<String> importedTypes(String type, SourceFile sourceFile) {
    String simpleType = type;
    int nestedSeparator = type.indexOf('.');
    if (nestedSeparator >= 0) {
      simpleType = type.substring(0, nestedSeparator);
    }
    List<String> result = new ArrayList<>();
    for (String imported : SourceMetadataScannerFileExtracts.of(sourceFile).importedNames()) {
      if (imported.endsWith("." + simpleType)) {
        result.add(imported + type.substring(simpleType.length()));
      }
    }
    return result.stream().distinct().toList();
  }

static Set<String> onDemandImportPackages(SourceFile sourceFile) {
    return SourceMetadataScannerFileExtracts.of(sourceFile).onDemandImportPackages();
  }

  /** Parses explicit import names once per file. */
static List<String> extractImportedNames(String source) {
    Matcher matcher = Pattern.compile(// #340 CR3 (thread 4981861849, both
    // sub-findings): ONE FORWARD TOKEN SCAN — possessive identifier
    // segments, dot-free, joined by a possessive `\s*\.\s*`
    // alternation, UNBOUNDED (the former {0,64} repetition bound is
    // GONE: a qualified import is recognized regardless of dot count
    // or where the whitespace sits — only the first dot spaced,
    // compact, fully spaced; the former dot-in-first-class shape
    // dropped a first-dot-spaced 65-dot line). No backtracking: the
    // segment classes are disjoint from `\s` and `.`, so a failing
    // match is a single linear pass (the tightDot probes, incl. the
    // spaced 2000-segment twins, @Timeout-pinned).
    // The identifier classes ARE Java's own —
    // \p{javaJavaIdentifierStart}/\p{javaJavaIdentifierPart}
    // (Character.isJavaIdentifierStart/Part semantics: connector
    // punctuation U+203F and letter numbers U+2163 included; the
    // PACKAGE pattern precedent). Ignorables ride INSIDE the part
    // class (isJavaIdentifierPart admits them) and
    // normalizeAnnotationText strips them post-capture. NARROWING vs
    // the former \p{L}\p{N}_$\p{Sc}\p{M} superset: No (other numbers)
    // and Me (enclosing marks) drop out — never legal identifier
    // parts, so such a line is a compile error anyway — the drop now
    // fails closed IN-TREE for the producer path (the PR #366 CR1
    // presence arm) and for charset-passing bodies on the explicit
    // -name path (the entries append below); charset-rejected bodies
    // and the count-mint resolver surfaces stay receipted arbiter-
    // lane residuals (the in-tree unparsedImportMentions guard, #353,
    // owns the injection mint's fail-closure; the count-mint surfaces
    // stay main-parity, tracker #302). `*`
    // STAYS OUT of every segment class: the on-demand `.*` line fails
    // the `\s*;` tail exactly as before (an on-demand line must never
    // become an explicit import name), and
    // AnnotationSurfaceWildcard.canonicalAmbiguity reads
    // importedTypes(...).isEmpty() as PROOF of "no explicit import".
    "(?m)\\bimport\\s+([\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*+"
        + "(?:\\s*+\\.\\s*+"
        + "[\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*+)*+)\\s*;")
        .matcher(source);
    List<String> result = new ArrayList<>();
    while (matcher.find()) {
      result.add(SourceMetadataScannerState.normalizeAnnotationText(matcher.group(1)));
    }
    // PR #366 CR1 (thread 4994833894): the malformed-visibility arm —
    // raw entries for malformed explicit lines (see TL05 for the
    // receipts; dot-adjacent-only collapse, ignorables and
    // intra-segment whitespace retained, never an FQN). Restores
    // MAIN's visibility so every importedTypes consumer's
    // emptiness/size semantics hold again.
    result.addAll(SourceMetadataScannerMalformedImportScanning
        .malformedImportEntries(source, ON_DEMAND_IMPORT_LINE));
    return List.copyOf(result);
  }

  /**
   * The on-demand twin of the forward token scan (see
   * extractImportedNames for the class receipts) — the segment classes
   * carry `*` because the on-demand body REQUIRES it: the maximal
   * capture spans the whole `package.*` body, validated by the
   * required `;` and the endsWith(".*") check (an explicit import in
   * the same capture is skipped, the pre-#300 semantics). Possessive
   * segments + possessive inter-segment alternation, dot in NO
   * segment class, unbounded repetitions — compact, spaced, and
   * first-dot-spaced bodies of ANY dot count parse whole, and the
   * failing match is linear (the tightDot spaced probes). Textually
   * IDENTICAL to TL05's CDI_PRODUCER_IMPORT (the #302 D5 one-parser
   * discipline; the identity is the drift receipt for the malformed
   * arm's well-formedness test) and the well-formedness pattern the
   * malformed-visibility arm consults (PR #366 CR1).
   */
  private static final Pattern ON_DEMAND_IMPORT_LINE = Pattern.compile(
      "(?m)\\bimport\\s+([\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}*]*+"
          + "(?:\\s*+\\.\\s*+"
          + "[\\p{javaJavaIdentifierStart}*][\\p{javaJavaIdentifierPart}*]*+)*+)\\s*;");

  /** Parses on-demand import packages once per file. */
static Set<String> extractOnDemandImportPackages(String source) {
    Matcher matcher = ON_DEMAND_IMPORT_LINE.matcher(source);
    Set<String> packages = new LinkedHashSet<>();
    while (matcher.find()) {
      // REVIEW_300_01: the maximal capture includes the `.*` suffix;
      // only on-demand spellings become packages (an explicit import in
      // the same capture is skipped, the pre-#300 semantics).
      String imported = SourceMetadataScannerState.normalizeAnnotationText(matcher.group(1));
      if (imported.endsWith(".*")) {
        packages.add(imported.substring(0, imported.length() - 2));
      }
    }
    return Collections.unmodifiableSet(packages);
  }

  /** Splits one call's arguments without crossing nested expressions. */
static List<String> splitTopLevelArguments(String arguments) {
    return splitBalanced(arguments, ',', false);
  }

  Optional<String> uniqueOnDemandOwner(
      List<String> candidates, String normalized, SourceFile sourceFile) {
    List<String> distinct = candidates.stream().distinct().toList();
    if (distinct.size() == 1) {
      return Optional.of(normalizeDeclaredTypeName(distinct.get(0), sourceFile));
    }
    return Optional.empty();
  }

static int typeParameterAnnotationEnd(String source, int start) {
    int index = start + 1;
    while (index < source.length()
        && (Character.isJavaIdentifierPart(source.charAt(index)) || source.charAt(index) == '.')) {
      index++;
    }
    index = skipWhitespace(source, index);
    if (index >= source.length() || source.charAt(index) != '(') {
      return index;
    }
    int closing = matchingDelimiter(source, index, '(', ')');
    return closing < 0 ? -1 : closing + 1;
  }

static List<String> splitTypeIntersectionBounds(String expression) {
    return splitBalanced(expression, '&', false);
  }

  private static final Pattern CACHEABLE_PACKAGE = Pattern.compile("[A-Za-z_][\\w.]*");

static boolean hasOnDemandImport(SourceFile sourceFile, String packageName) {
    if (CACHEABLE_PACKAGE.matcher(packageName).matches()) {
      return onDemandImportPackages(sourceFile).contains(packageName);
    }
    // A package name with '$' or non-ASCII identifiers is valid Java but
    // outside the capture pattern of the cached set, so keep the exact scan.
    // FIX batch M9 (family B): the exact scan rides the DECODED import
    // view like the cached set it backs up.
    return Pattern.compile("(?m)\\bimport\\s+" + Pattern.quote(packageName) + "\\.\\*\\s*;")
        .matcher(SourceMetadataScannerFileExtracts.of(sourceFile).importMatchingSource())
        .find();
  }

static Optional<DeclarationScope> catchScope(String source, int declaration) {
    Matcher matcher = Pattern.compile("\\bcatch\\s*\\(").matcher(source);
    while (matcher.find()) {
      int opening = matcher.end() - 1;
      int closing = matchingDelimiter(source, opening, '(', ')');
      if (closing < 0 || declaration <= opening || declaration >= closing) {
        continue;
      }
      int bodyStart = skipWhitespace(source, closing + 1);
      if (bodyStart < source.length() && source.charAt(bodyStart) == '{') {
        int bodyEnd = matchingDelimiter(source, bodyStart, '{', '}');
        return Optional.ofNullable(bodyEnd < 0 ? null : new DeclarationScope(bodyStart, bodyEnd));
      }
    }
    return Optional.empty();
  }
}
