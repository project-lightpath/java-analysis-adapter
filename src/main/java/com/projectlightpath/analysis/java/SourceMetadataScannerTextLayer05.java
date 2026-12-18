package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Responsibility layer for the source-backed Java metadata scanner. */
abstract class SourceMetadataScannerTextLayer05 extends SourceMetadataScannerTextLayer04 {

  SourceMetadataScannerTextLayer05(AnalysisContext context) {
    super(context);
  }



  /** Checks whether a simple {@code @Produces} resolves to a CDI import. */
static boolean importsCdiProducer(SourceFile file) {
    // #300: ws-qualified imports are legal Java (JLS 6.5.2) and resolve
    // like the compact spelling; the capture is normalized (whitespace is
    // always dot-adjacent) before the table lookups. REVIEW_300_01
    // (finding 1): possessive throughout — the non-possessive copy HANGS
    // on tight-dot failure input; the `*` rides in the tail class so the
    // single pattern spans explicit and on-demand bodies (the pre-#300
    // optional `.*` group, same capture semantics).
    // #302 D5 (thread 4950954389, k197/k198): the segment classes carry
    // \\p{javaIdentifierIgnorable} — identifier-ignorables are ignored
    // WITHIN identifiers (JLS 3.3/3.8; \\u200C is both ignorable and
    // identifier-part), so EVERY segment including the FINAL one
    // tolerates them; normalizeAnnotationText strips them before the
    // table lookups (normalize-before-precedence). NEVER
    // \\p{javaJavaIdentifierPart}: a substantive suffix (U+0301) is a
    // DIFFERENT type and must keep declining (the k198 negative
    // control). The walk-local arms staying ASCII is the #246 receipt.
    CdiProducerImports imports = cdiProducerImports(file);
    if (imports.explicitOther()) {
      return false;
    }
    if (imports.explicitCdi()) {
      return true;
    }
    return imports.cdiWildcard();
  }

  /** The ONE tolerant CDI-producer import pattern (see the tolerance receipts above). */
  private static final Pattern CDI_PRODUCER_IMPORT = Pattern.compile(
      // #340 CR1 (threads 4980952633 + 4980952571): the segment classes
      // are the JLS 3.8 shapes (a conservative superset of
      // Character.isJavaIdentifierStart/Part: \p{L}\p{N}_$\p{Sc}\p{M})
      // so non-ASCII identifiers such as `café` are VISIBLE. `.` rides
      // ONLY in the FIRST (possessive) class — a compact body parses
      // whole (the REVIEW_300_01 2000-dot receipt) — and the
      // repetition tails are DELIBERATELY dot-free: PROBE RECEIPT
      // (REVIEW_340_CR1_2): with `.` in the tail classes beside the
      // inter-segment alternation, a FAILING match saturates the
      // {0,64} bound and backtracks super-linearly (~2^k beyond
      // saturation; `import a` + " . "×130 exceeded 150s; the
      // possessive tail alone does NOT cure it — the pre-existing
      // extractImportedNames `*+` shape hangs identically). With the
      // tails dot-free, every spaced dot is consumed by exactly ONE
      // alternation branch — the failing match is LINEAR (0-1ms at
      // " . "×2000, probe-receipted) — and a >64-SPACED-dot import is
      // dropped by the parser and fail-closed by the arbiter's
      // unparsedImportMentions guard (never proof of no shadow — the
      // thread's own second sentence). The continuation tail stays
      // POSSESSIVE throughout (thread 4980952633).
      "(?m)\\bimport\\s+([\\p{L}_$\\p{Sc}][\\p{L}\\p{N}_$\\p{Sc}\\p{M}.*\\p{javaIdentifierIgnorable}]*+"
          + "(?:(?:\\s*\\.\\s*+|(?<=\\.)\\s*+)[\\p{L}\\p{N}_$\\p{Sc}\\p{M}*\\p{javaIdentifierIgnorable}]++){0,64})\\s*;");

  /** One parsed CDI-producer import decision (the shared parser's flags). */
  private record CdiProducerImports(
      boolean explicitCdi, boolean explicitOther, boolean cdiWildcard) {}

  /**
   * The ONE tolerant parse of the file's import lines for both CDI
   * producer decisions (#302 D5 — the #246 §CR1 P4 "one import parser
   * for both decisions" discipline completed): explicit-canonical,
   * explicit-foreign, and the on-demand/wildcard arm, over the
   * ignorable-tolerant segment classes (see {@link #importsCdiProducer}
   * for the tolerance receipts).
   */
  private static CdiProducerImports cdiProducerImports(SourceFile file) {
    Matcher matcher = CDI_PRODUCER_IMPORT.matcher(
        SourceMetadataScannerFileExtracts.of(file).literalMaskedSource());
    boolean explicitCdi = false;
    boolean explicitOther = false;
    boolean cdiWildcard = false;
    while (matcher.find()) {
      String imported =
          SourceMetadataScannerState.normalizeAnnotationText(matcher.group(1));
      if (CDI_PRODUCER_ANNOTATIONS.contains(imported)) {
        explicitCdi = true;
      } else if (imported.endsWith(".Produces")) {
        explicitOther = true;
      }
      if (imported.equals("jakarta.enterprise.inject.*")
          || imported.equals("javax.enterprise.inject.*")) {
        cdiWildcard = true;
      }
    }
    return new CdiProducerImports(explicitCdi, explicitOther, cdiWildcard);
  }

  /**
   * Whether the file carries an on-demand CDI-producer import (the ONE
   * parser's {@code cdiWildcard} arm, #302 D5): the #246 §CR1 P4 "one
   * import parser for both decisions" discipline completed — the
   * producer walk's former LITERAL-KEYWORD regex
   * ({@code (?:jakarta|javax)...inject.*;}) is DELETED in favor of this
   * delegate. The keyword-internal/ignorable-inconsistency class
   * (REVIEW_302_3 finding 2: {@code jakart\u200Ca} would admit through
   * the widened capture while the literal matcher missed it,
   * under-firing the shadow and false-admitting a producer) dies BY
   * CONSTRUCTION — one parse, one tolerance, both consumers.
   */
  static boolean wildcardCdiImporter(SourceFile file) {
    return cdiProducerImports(file).cdiWildcard();
  }

  /**
   * #340 CR2 (thread 4981606956): whether the file carries an EXPLICIT
   * canonical single-type CDI-producer import (the ONE parser's
   * {@code explicitCdi} arm — never a second tolerance). The producer
   * wildcard shadow's cross-file arm gates on it: JLS 6.4.1 keeps a
   * single-type import AUTHORITATIVE over a same-package namesake, so
   * the shadow fires only on the wildcard-only path.
   */
  static boolean explicitCdiProducerImport(SourceFile file) {
    return cdiProducerImports(file).explicitCdi();
  }

  /** Extracts the annotation type name from its source spelling. */
static String annotationType(String source) {
    String normalized = source == null ? "" : source.trim();
    if (normalized.startsWith("@")) {
      normalized = normalized.substring(1);
    }
    int opening = normalized.indexOf('(');
    return opening < 0 ? normalized : normalized.substring(0, opening).trim();
  }

static String stripComments(String source) {
    return JavaSourceText.stripComments(source);
  }

static String maskStringLiterals(String source) {
    return JavaSourceText.maskStringLiterals(source);
  }

  /** Removes nested generic arguments from a declaration without leaving trailing brackets. */
static String stripBalancedGenericArguments(String source) {
    StringBuilder result = new StringBuilder(source.length());
    int depth = 0;
    for (int index = 0; index < source.length(); index++) {
      char character = source.charAt(index);
      if (character == '<') {
        depth++;
      } else if (character == '>' && depth > 0) {
        depth--;
      } else if (depth == 0) {
        result.append(character);
      }
    }
    return result.toString();
  }

static int matchingDelimiter(String source, int opening, char open, char close) {
    return JavaSourceText.matchingDelimiter(source, opening, open, close);
  }

  /** Normalizes common media type constants and literals. */
static String mediaType(String value) {
    String normalized = value.trim();
    String constant = normalized.substring(normalized.lastIndexOf('.') + 1);
    if (constant.endsWith("_VALUE")) {
      constant = constant.substring(0, constant.length() - "_VALUE".length());
    }
    normalized = switch (constant) {
      case "APPLICATION_JSON" -> "application/json";
      case "APPLICATION_XML" -> "application/xml";
      case "APPLICATION_FORM_URLENCODED" -> "application/x-www-form-urlencoded";
      case "MULTIPART_FORM_DATA" -> "multipart/form-data";
      case "TEXT_PLAIN" -> "text/plain";
      case "ALL" -> "*/*";
      default -> normalized;
    };
    if (normalized.endsWith("_VALUE")) {
      normalized = normalized.substring(0, normalized.length() - "_VALUE".length());
    }
    return normalized.toLowerCase(Locale.ROOT);
  }

  /** Merges annotation values without duplicates. */
static List<String> mergeValues(List<String> first, List<String> second) {
    LinkedHashSet<String> result = new LinkedHashSet<>(first);
    result.addAll(second);
    return List.copyOf(result);
  }

static List<String> overrideValues(List<String> inherited, List<String> declared) {
    return declared.isEmpty() ? inherited : declared;
  }

  /** Joins route path fragments and normalizes their slash boundaries. */
static String joinPath(String prefix, String suffix) {
    String left = prefix == null || prefix.isBlank() ? "" : prefix.trim();
    String right = suffix == null || suffix.isBlank() ? "" : suffix.trim();
    if (left.isEmpty() && right.isEmpty()) {
      return "/";
    }
    String joined = (left + "/" + right).replaceAll("/{2,}", "/");
    if (!joined.startsWith("/")) {
      joined = "/" + joined;
    }
    return joined.length() > 1 && joined.endsWith("/") ? joined.substring(0, joined.length() - 1) : joined;
  }
}
