package com.projectlightpath.analysis.java;

import java.util.Map;

/**
 * The mint arbiter's IMPORT-LINE FAIL-CLOSED guards, extracted from
 * {@link MintArbitration} as a PMD-forced placement change (PR #370
 * CodeRabbit round 6 gates: MintArbitration's class-level cyclomatic
 * total crossed the classReportLevel 120; the guards are a cohesive
 * unit and move VERBATIM — behavior identical, receipted in the
 * commit message per the AGENTS placement rule).
 *
 * <p>The guards are all DECLINE-direction vetoes consulted by
 * {@code MintArbitration.wildcardSimpleNameAdmitted}: a dropped,
 * unterminated, or escape-bearing relevant import line is never proof
 * the marker is unshadowed (#353's fail-closed requirement; the file
 * does not compile, bindings unprovable, PLAN-302 :513-521).
 */
final class MintArbitrationImportGuards {

  private MintArbitrationImportGuards() {}

  /**
   * The per-scanner FILE-SCOPED conjunct memo (OCR round 2, finding
   * 1): most of the arbiter's arms depend only on
   * (file, simpleName) — the whole-file passes re-ran per annotation
   * block — so their verdicts are memoized under that key (the
   * scanner-keyed WeakHashMap precedent; no re-entry — the guarded
   * computations never consult the memo). The block/owner-keyed
   * admit memo in MintArbitration stays for the masked-view arms.
   */
  private static final Map<SourceMetadataScanner,
      Map<FileConjunctKey, Boolean>> FILE_SCOPED_MEMO =
          java.util.Collections.synchronizedMap(
              new java.util.WeakHashMap<>());

  /** The file-scoped memo key: file identity, simple name, conjunct. */
  private record FileConjunctKey(
      java.nio.file.Path file, String name, String conjunct) {}

  /**
   * Consults one file-scoped conjunct through the memo — the verdict
   * supplier runs at most once per (scanner, file, name, conjunct).
   */
  static boolean fileScoped(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName, String conjunct,
      java.util.function.BooleanSupplier verdict) {
    Map<FileConjunctKey, Boolean> byScanner = FILE_SCOPED_MEMO.computeIfAbsent(
        scanner, ignored -> new java.util.concurrent.ConcurrentHashMap<>());
    return byScanner.computeIfAbsent(
        new FileConjunctKey(
            file.path().toAbsolutePath().normalize(), simpleName, conjunct),
        ignored -> verdict.getAsBoolean());
  }

  /**
   * The unicode-escape fail-closed detector (#357 rounds 5-7; PLAN-302
   * (e)): TRUE when the RAW source contains an eligible JLS 3.3
   * unicode escape — a backslash run of ODD length whose last
   * {@code \} is followed by one-or-more {@code u} and ZERO-OR-MORE
   * hex digits (an empty digit run COUNTS: a {@code \}+{@code u} with
   * no digits is a non-compiling file whose bindings are unprovable).
   * A single left-to-right pass — no regex, no backtracking; each
   * character is visited once (a 100k-backslash run scans in ~2ms,
   * probed). Probed boundaries
   * (PLAN-353 §5): position 0, lone-{@code \} EOF, odd/even backslash
   * runs, multi-{@code u}, truncated and empty digit runs.
   * DECLINE CORRECTION (owner ruling 2026-12-24, the revert-and-decline
   * rework of the FIX_10 decoded-view layer): the guard is ALWAYS-RUN
   * at the mint ({@code wildcardSimpleNameAdmitted}) — no longer a
   * COMPILED_CLEAN-skip member (a clean mirror verdict proves the
   * DECODED semantics, never the textual layer's ability to see the
   * imports), and newly consulted at the OTHER escape-sensitive import
   * sites (QualifiedCanonicalResolution's root-shadow consult, the
   * producer admit's wildcard arm, the repository layer's wildcard
   * @Query admission, and the MirrorMemberExtraction slicer's mirror
   * table). The over-decline stays receipted (the S2a residual (a)): a
   * benign escape anywhere in the file declines its wildcard-dependent
   * admits; never a false DEFINITE.
   */
  static boolean unicodeEscapePresent(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file) {
    return fileScoped(scanner, file, "", "escape",
        () -> unicodeEscapePresentUncached(file));
  }

  private static boolean unicodeEscapePresentUncached(
      SourceMetadataScannerState.SourceFile file) {
    String source = file.source();
    // CodeRabbit round 1 (thread 5001512362): the forward scan TRACKS
    // the current backslash-run parity — no backward re-walk (the
    // runStart loop of the #357-era detector was quadratic on long
    // backslash runs). FIX_39 provenance correction (the ensemble
    // round-2's L4): the code the revert-and-decline rework replaced
    // — the delegation to the deleted Jls33UnicodeEscapes
    // .eligibleEscapePresent — was ALREADY this single-pass scan
    // (moved verbatim by FIX batch M9's drift rule); the loop here is
    // that twin restored verbatim, never a re-derivation. A
    // run of even length is all escaped-backslash pairs; a run of odd
    // length leaves one plain escape whose char sits at the run's end.
    int index = 0;
    while (index < source.length()) {
      int run = 0;
      while (index < source.length() && source.charAt(index) == '\\') {
        run++;
        index++;
      }
      if (run == 0) {
        index++;
        continue;
      }
      if (run % 2 == 1) {
        int us = index;
        while (us < source.length() && source.charAt(us) == 'u') {
          us++;
        }
        if (us > index) {
          // One-or-more u consumed; ANY trailing hex run (including
          // empty) keeps the escape eligible.
          return true;
        }
        // An odd run NOT followed by u is a plain escape (\n, \\,
        // ...) — step past the escaped char (the char after a plain
        // escape can never complete an eligible escape itself).
        if (index < source.length()) {
          index++;
        }
      }
      // An even run is all pairs; the char at index is fresh.
    }
    return false;
  }

  /**
   * The line-bounded UNTERMINATED import matcher (OCR round 2,
   * finding 3: hoisted to a precompiled constant like its siblings).
   * CodeRabbit round 5 (thread 5005062208): CR is a Java line
   * terminator (JLS 3.4) and the masked source keeps it — a CR-only
   * file's body must stop at CR exactly like LF, or the next line's
   * semicolon masquerades as the terminator. CodeRabbit round 16
   * (thread 5033862028, k425): the body is LAZY with a possessive
   * lookahead — it ends at the first terminator boundary
   * ({@code ;}, CR, LF, EOF past optional spaces/tabs) OR before a
   * following {@code import} keyword (whitespace-run then the full
   * word then whitespace; a keyword is never a segment of a
   * qualified name). The pre-fix GREEDY body swallowed a second
   * import on the same line ({@code import static x.Outer.Inject
   * import java.util.List;}), and the trailing {@code ;} made the
   * join read "terminated" — the relevant dropped import never
   * vetoed. Round 17 (thread 5039303637): the KEYWORD separators
   * are possessive too ({@code \s++}) — a keyword-to-terminator
   * space run with no body chars made the greedy {@code \s+}
   * backtrack one char at a time, retrying the lazy body scan per
   * position (quadratic: 100k spaces cost ~29s pre-fix, probed);
   * possessive consumption is behavior-identical on every
   * successful match (the body never starts with whitespace —
   * {@code importInject;} cannot match) and linear on rejected
   * shapes. The lookahead alternatives cannot backtrack across
   * body positions (rejected-shape timing probed linear,
   * rev-11 rev-2).
   *
   * <p>DEGRADATION LAYER (S2b Phase B, #354 — the compiled-state consult
   * LANDED; FIX batch M2 corrects the scope; the DECLINE CORRECTION
   * narrows it again): the PARSER-LIMIT guards (the terminated/
   * unterminated family behind {@code unparsedImportMentions}) are
   * consulted ONLY where a compiled-state verdict is consulted — BOTH
   * mint paths: the injection arbiter ({@code
   * wildcardSimpleNameAdmitted} consults the mirror's per-file
   * verdict BEFORE this family) AND the producer admit's
   * unparsed-import conjunct ({@code cdiProducerAnnotation} — the
   * same R1 skip-set). A file the javac mirror reports
   * COMPILED_ERRORS declines its wildcard admits wholesale (the
   * import set is unreliable), and a COMPILED_CLEAN file SKIPS the
   * parser-limit guards (javac parsed the file, so those fail-closes
   * are moot). Where the verdict is unavailable (flag-off,
   * mirror-unavailable, buildFailed, releaseClamped, NOT_COMPILED)
   * the parser-limit guards are the DEGRADATION layer preserving
   * today's behavior for flag-off deployments (the DD-001 accepted
   * consequence). The UNICODE-ESCAPE guard above is NOT part of this
   * skip-set anymore: it is ALWAYS-RUN (the DECLINE CORRECTION). Do
   * not extend the family further here.
   */
  private static final java.util.regex.Pattern UNTERMINATED_IMPORT_LINE =
      java.util.regex.Pattern.compile(
          "(?m)(?<![\\p{javaJavaIdentifierPart}])import\\s++(?:static\\s++)?"
              + "([^\\r\\n;]*?[^\\s;])"
              + "(?=[\\t\\f ]*+(?:[;\\r\\n]|\\z)|\\s++import\\s)");

  /**
   * CodeRabbit round 1 (thread 5001512352): the UNTERMINATED-relevant
   * pass — a {@code ;}-less import line is invisible to every bounded
   * parser, and the loose terminated matcher swallows it into the NEXT
   * import's body (its cross-newline {@code [^;]*} ends at the next
   * line's semicolon), so a relevant dropped line could hide. This
   * LINE-BOUNDED pass finds every import-start whose line-captured
   * body ends without its own terminator: the LEGAL cross-line
   * terminator ({@code import a.B} newline {@code ;} — whitespace
   * between tokens) is honored by skipping ASCII whitespace
   * (newlines included — ASCII only, the thread-4995031244 class)
   * after the body and accepting a following {@code ;}; anything
   * else (EOF included) is UNTERMINATED, and a body whose last name
   * segment is the simple name vetoes — a dropped relevant line is
   * never proof the marker is unshadowed (#353's fail-closed
   * requirement; the file does not compile, bindings unprovable,
   * PLAN-302 :513-521). Irrelevant unterminated bodies do not veto
   * (same relevance predicate as the terminated pass — suffix
   * overlaps like {@code XInject} stay out). DANGLING-DOT
   * continuations ({@code import x.} newline {@code Inject}, no
   * terminator) are JOINED before the relevance check — the body
   * spans lines with no semicolon and both bounded passes are blind
   * to it (the fresh-eyes fold; the join stops at a fresh identifier
   * start after a COMPLETE segment — a new statement, e.g. the
   * {@code import} keyword). CodeRabbit round 16 (thread
   * 5033862040, k426): a dangling-dot body followed by the
   * {@code import} KEYWORD stops the join as well (FULL-TOKEN,
   * exact comparison — the keyword is never a segment of a
   * qualified name; {@code importable} is, and continues the
   * join), so the caller's trailing-dot strip yields the relevant
   * prefix and the veto fires.
   */
  static boolean unterminatedRelevantImportPresent(
      String source, String simpleName) {
    java.util.regex.Matcher lines = UNTERMINATED_IMPORT_LINE.matcher(source);
    while (lines.find()) {
      String body = unterminatedBodyOf(source, lines);
      if (body == null) {
        continue;
      }
      // CodeRabbit (thread 5026561209, k421): a BARE marker import
      // (import Inject — no qualifier, no terminator) is a dropped
      // relevant line the endsWith suffix check misses (the body has
      // no dot); the exact-equals arm catches it. XInject stays
      // irrelevant (exact equality); the legal cross-line terminator
      // returned null above and never reaches this check.
      String normalized = MintArbitration.stripTrailingDots(
          SourceMetadataScannerState.normalizeAnnotationText(body));
      if (normalized.endsWith("." + simpleName)
          || normalized.equals(simpleName)) {
        return true;
      }
    }
    return false;
  }

  /**
   * The joined UNTERMINATED body of one import-start match — the
   * line-captured body with the COMPLETE continued qualified name
   * (dangling-dot and post-segment-dot continuations alike:
   * {@code import x.} newline {@code Inject.REGION;} is a legal
   * TERMINATED static import — the join must reach its semicolon, or
   * a mid-name body would falsely veto) — or NULL when the import
   * turns out to be terminated (any semicolon the continuation
   * reaches; the legal cross-line form {@code import a.B} newline
   * {@code ;} included). A fresh IDENTIFIER start after a COMPLETE
   * segment (no dot) is a NEW statement (the {@code import} keyword
   * or code) and stops the join; so does the {@code import} keyword
   * after a DOTTED segment (k426 — full-token exact comparison,
   * {@code importable} continues).
   */
  private static String unterminatedBodyOf(
      String source, java.util.regex.Matcher lines) {
    StringBuilder body = new StringBuilder(lines.group(1));
    int after = lines.end();
    while (true) {
      after = skipAsciiWhitespace(source, after);
      if (after < source.length() && source.charAt(after) == ';') {
        return null;
      }

      if (after < source.length() && source.charAt(after) == '*') {
        return onDemandStarContinuation(source, body, after);
      }

      if (after < source.length() && source.charAt(after) == '.') {
        // A DOT always continues the qualified name (a dot never
        // starts a statement) - including the post-segment form
        // (import x.Inject newline .REGION;).
        body.append('.');
        after++;
        continue;
      }
      if (after < source.length()
          && body.charAt(body.length() - 1) == '.'
          && Character.isJavaIdentifierStart(source.codePointAt(after))) {
        // CodeRabbit round 16 (thread 5033862040, k426): the
        // `import` KEYWORD is never a segment of a qualified name —
        // a FULL-TOKEN comparison (exact: `importable` is a legal
        // segment and continues the join) stops the join before it;
        // the body is returned WITH its dangling dot so the
        // caller's trailing-dot strip yields the relevant prefix
        // and the relevance check vetoes.
        StringBuilder token = new StringBuilder();
        int tokenEnd = appendIdentifierCodePoints(source, token, after);
        if (token.toString().equals("import")) {
          return body.toString();
        }
        body.append(token);
        after = tokenEnd;
        continue;
      }
      return body.toString();
    }
  }

  /**
   * The ON-DEMAND star continuation (CodeRabbit round 7, thread
   * 5009133107 + round 9, thread 5010699476): the legal dot-split
   * spelling {@code import static x.Inject.} newline {@code *;} — the
   * star consumed with its terminating semicolon, TERMINATED (null).
   * The grammar REQUIRES the dot before the star — a body not ending
   * in a dot ({@code import static x.Holder.Inject} newline
   * {@code *;}) is the MALFORMED shape: the body returns for the
   * relevance check instead of being consumed as terminated. A star
   * with no semicolon is malformed the same way.
   */
  private static String onDemandStarContinuation(
      String source, StringBuilder body, int after) {
    if (body.charAt(body.length() - 1) != '.') {
      return body.toString();
    }
    after++;
    after = skipAsciiWhitespace(source, after);
    if (after < source.length() && source.charAt(after) == ';') {
      return null;
    }
    return body.toString();
  }

  /**
   * Appends the identifier chunk starting at the given index to the
   * body, CODE-POINT wise (CodeRabbit round 6, thread 5005645123):
   * supplementary-plane identifiers are surrogate PAIRS — the
   * char-level checks return false for the high surrogate and would
   * stop the join mid-identifier. Returns the index after the chunk.
   */
  private static int appendIdentifierCodePoints(
      String source, StringBuilder body, int index) {
    while (index < source.length()
        && Character.isJavaIdentifierPart(source.codePointAt(index))) {
      int codePoint = source.codePointAt(index);
      body.appendCodePoint(codePoint);
      index += Character.charCount(codePoint);
    }
    return index;
  }

  /**
   * Skips ASCII whitespace only (space, tab, newline, CR, form feed) —
   * the thread-4995031244 class: the broader
   * {@code Character.isWhitespace} would silently accept U+2028/U+0085
   * and the terminator probe would mis-classify an illegal file.
   */
  private static int skipAsciiWhitespace(String source, int index) {
    while (index < source.length()
        && (source.charAt(index) == ' '
            || source.charAt(index) == '\t'
            || source.charAt(index) == '\n'
            || source.charAt(index) == '\r'
            || source.charAt(index) == '\f')) {
      index++;
    }
    return index;
  }
}
