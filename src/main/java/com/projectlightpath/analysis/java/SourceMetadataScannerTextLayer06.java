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
    Matcher matcher = Pattern.compile(// REVIEW_300_01 (impl-review finding 1): every quantifier POSSESSIVE — a
    // non-possessive copy HANGS on tight-dot failure input (`import a` +
    // `.a`×2000 with no `;`, probe-killed at 20s); the possessive failure
    // is linear, and on-demand `.*` lines fail the required `;` at `*`
    // exactly as the pre-#300 pattern did.
    // #302 D5 (REVIEW_302_4 finding 5): the widened segment classes carry
    // \p{javaIdentifierIgnorable} (every segment — the k198 shapes) but
    // DELIBERATELY NOT `*` — the on-demand-`.*`-fails-the-`;`-at-`*`
    // invariant is LOAD-BEARING prose (an on-demand line must never
    // become an explicit import name), and
    // AnnotationSurfaceWildcard:272 reads
    // importedTypes(...).isEmpty() as PROOF of "no explicit import".
    // normalizeAnnotationText strips the ignorables post-capture.
    // #340 CR1 (thread 4980952571): the identifier classes are the
    // JLS 3.8 shapes (\p{L}\p{N}_$\p{Sc}\p{M} — non-ASCII identifiers
    // such as `café` are VISIBLE to the veto arms). `.` rides ONLY in
    // the FIRST (possessive) class — a compact body parses whole —
    // and the repetition tails are DELIBERATELY dot-free (the
    // CDI_PRODUCER_IMPORT probe receipt, TextLayer05:
    // dot-in-tail beside the alternation is the super-linear
    // failing-match source); a >64-SPACED-dot import is dropped and
    // the arbiter's unparsedImportMentions guard declines a relevant
    // dropped line (fail-closed).
    "(?m)\\bimport\\s+([\\p{L}_$\\p{Sc}][\\p{L}\\p{N}_$\\p{Sc}\\p{M}.\\p{javaIdentifierIgnorable}]*+(?:(?:\\s*\\.\\s*+|(?<=\\.)\\s*+)[\\p{L}\\p{N}_$\\p{Sc}\\p{M}\\p{javaIdentifierIgnorable}]*+){0,64})\\s*;")
        .matcher(source);
    List<String> result = new ArrayList<>();
    while (matcher.find()) {
      result.add(SourceMetadataScannerState.normalizeAnnotationText(matcher.group(1)));
    }
    return List.copyOf(result);
  }

  /** Parses on-demand import packages once per file. */
static Set<String> extractOnDemandImportPackages(String source) {
    Matcher matcher = Pattern.compile(// REVIEW_300_01 (finding 1): possessive throughout (see above). The `*`
    // rides IN the tail class so the maximal match spans the whole
    // `package.*` body — the required `;` anchors the line, and the
    // `.*` suffix is validated post-match (an explicit import that does
    // not end in `.*` is skipped here, preserving the on-demand-only
    // semantics of the pre-#300 pattern).
    // #302 D5: the segment classes carry \p{javaIdentifierIgnorable}
    // (every segment; the `*` already rides in the tail class here —
    // the on-demand body REQUIRES it).
    // #340 CR1 (threads 4980952571 + 4980952633): the identifier
    // classes are the JLS 3.8 shapes (non-ASCII packages such as
    // `café.*` are VISIBLE; the `*` stays — the on-demand body
    // REQUIRES it). `.` rides ONLY in the FIRST (possessive) class —
    // a compact body parses whole (the REVIEW_300_01 2000-dot
    // receipt) — and the repetition tails are DELIBERATELY dot-free
    // (the CDI_PRODUCER_IMPORT probe receipt, TextLayer05:
    // dot-in-tail beside the alternation is the super-linear
    // failing-match source; a >64-SPACED-dot import is dropped and
    // the arbiter's unparsedImportMentions guard declines). The
    // continuation tail stays POSSESSIVE (thread 4980952633).
    "(?m)\\bimport\\s+([\\p{L}_$\\p{Sc}][\\p{L}\\p{N}_$\\p{Sc}\\p{M}.*\\p{javaIdentifierIgnorable}]*+(?:(?:\\s*\\.\\s*+|(?<=\\.)\\s*+)[\\p{L}\\p{N}_$\\p{Sc}\\p{M}*\\p{javaIdentifierIgnorable}]++){0,64})\\s*;")
        .matcher(source);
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
    return Pattern.compile("(?m)\\bimport\\s+" + Pattern.quote(packageName) + "\\.\\*\\s*;")
        .matcher(SourceMetadataScannerFileExtracts.of(sourceFile).literalMaskedSource())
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
