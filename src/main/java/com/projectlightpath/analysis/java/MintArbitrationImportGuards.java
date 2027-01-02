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
   * scanner-keyed WeakHashMap precedent). A guarded verdict MAY
   * consult another file-scoped guard mid-compute; the re-entrant
   * call computes directly (the fileScoped sentinel). The
   * block/owner-keyed admit memo in MintArbitration stays for the
   * masked-view arms.
   */
  private static final Map<SourceMetadataScanner,
      Map<FileConjunctKey, Boolean>> FILE_SCOPED_MEMO =
          java.util.Collections.synchronizedMap(
              new java.util.WeakHashMap<>());

  /** The file-scoped memo key: file identity, simple name, conjunct. */
  private record FileConjunctKey(
      java.nio.file.Path file, String name, String conjunct) {}

  /**
   * Re-entrancy sentinel for {@link #fileScoped}: a guarded verdict may
   * consult another file-scoped guard WHILE the memo's compute is
   * running on the same thread (an escape fail-close inside a consult
   * that runs inside the arbiter's memo lambda). A nested
   * {@code computeIfAbsent} on the same map can try to update a bin
   * the outer compute already holds — ConcurrentHashMap then fails
   * with its "Recursive update" IllegalStateException —
   * so a thread already inside a verdict computes nested verdicts
   * DIRECTLY, never touching the map (the outer call still memoizes;
   * verdicts are deterministic, so this only skips caching). The
   * sentinel is deliberately BLANKET (any nested consult, any
   * scanner): the Recursive-update hazard is same-MAP, but the
   * nested consult's map is only known mid-compute, and nested
   * consults are rare (the escape guards inside arbiter lambdas)
   * — the skipped caching is the accepted cost of a one-line
   * invariant. A nested consult takes the EARLY RETURN before any
   * flag write, so a verdict consulting guard A then guard B keeps
   * the flag armed through BOTH (cleared exactly once, by the
   * outermost compute's finally) — a multi-guard verdict cannot
   * re-arm the bin hazard mid-compute.
   */
  private static final ThreadLocal<Boolean> IN_PROGRESS =
      ThreadLocal.withInitial(() -> false);

  /**
   * Consults one file-scoped conjunct through the memo — the verdict
   * supplier runs at most once per (scanner, file, name, conjunct) on
   * non-re-entrant paths; a re-entrant call computes directly. A
   * NULL scanner is a LIVE input (QualifiedCanonicalResolution's
   * tier-2 consumer, TextLayer16.canonicalQualifiedAnnotationName,
   * passes one) and computes directly TOO: a null-key entry in the
   * backing WeakHashMap has NO weak referent, so it is never
   * expunged — memoizing under it retains every file the null path
   * ever touched, for the map's lifetime. The null path's volume is
   * one tier-2 capture per qualified occurrence (bounded, small) PLUS
   * the JFQF escape predicate's whole-file scan per qualified canonical
   * occurrence on EVERY per-parameter qualifier consult, aligned or
   * misaligned alike — both linear, no regex; the uncached
   * recomputation is the accepted trade against the
   * retention.
   */
  static boolean fileScoped(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName, String conjunct,
      java.util.function.BooleanSupplier verdict) {
    if (scanner == null || IN_PROGRESS.get()) {
      return verdict.getAsBoolean();
    }
    FileConjunctKey key = new FileConjunctKey(
        file.path().toAbsolutePath().normalize(), simpleName, conjunct);
    Map<FileConjunctKey, Boolean> byScanner = FILE_SCOPED_MEMO.computeIfAbsent(
        scanner, ignored -> new java.util.concurrent.ConcurrentHashMap<>());
    IN_PROGRESS.set(true);
    try {
      return byScanner.computeIfAbsent(key, ignored -> verdict.getAsBoolean());
    } finally {
      IN_PROGRESS.remove();
    }
  }

  /**
   * TRUE when the file's RAW source contains an eligible JLS 3.3
   * unicode escape: a backslash run of ODD length whose last
   * {@code \} is followed by one-or-more {@code u} and zero-or-more
   * hex digits (an empty digit run counts — a non-compiling file
   * whose bindings are unprovable). An escape-bearing file's import
   * lines and declared-type scans are unmatchable-raw, so every
   * wildcard-dependent admit consulting this guard FAILS CLOSED: a
   * missed admit, never a false DEFINITE (the accepted over-decline).
   *
   * <p>Mechanism: a single left-to-right pass, no regex, no
   * backtracking; each character is visited once (a 100k-backslash
   * run scans in ~2ms, probed). Memoized per (scanner, file) under
   * the file-scoped key — O(1) per occurrence through the per-arm
   * consults; a NULL scanner is accepted and computes directly (the
   * {@link #fileScoped} null routing — the retention trade); a
   * re-entrant consult computes directly (the {@link #fileScoped}
   * sentinel).
   * Probed boundaries: position 0, lone-{@code \} EOF, odd/even
   * backslash runs, multi-{@code u}, truncated and empty digit
   * runs.
   */
  static boolean unicodeEscapePresent(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file) {
    return fileScoped(scanner, file, "", "escape",
        () -> unicodeEscapePresentUncached(file));
  }

  private static boolean unicodeEscapePresentUncached(
      SourceMetadataScannerState.SourceFile file) {
    return escapePositionMatches(file.source(), position -> true);
  }

  /**
   * TRUE when some eligible raw JLS 3.3 escape position satisfies the
   * membership predicate — the SHARED parity scan (the blanket
   * detector's any-position form and the import-territory form are
   * the same walk; a copy would drift).
   */
  private static boolean escapePositionMatches(
      String source, java.util.function.IntPredicate member) {
    // The forward scan TRACKS the current backslash-run parity — no
    // backward re-walk, no regex, no backtracking; each character is
    // visited once (linear on long backslash runs). A run of even
    // length is all escaped-backslash pairs; a run of odd length
    // leaves one plain escape whose char sits at the run's end.
    // FLATTENED (the gate's nesting budget): each run shape continues
    // at its own depth — the parity cases never nest.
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
      if (run % 2 == 0) {
        // An even run is all pairs; the char at index is fresh.
        continue;
      }
      int us = index;
      while (us < source.length() && source.charAt(us) == 'u') {
        us++;
      }
      if (us == index) {
        // An odd run NOT followed by u is a plain escape (\n, \\,
        // ...) — step past the escaped char (the char after a plain
        // escape can never complete an eligible escape itself).
        if (index < source.length()) {
          index++;
        }
        continue;
      }
      // One-or-more u consumed; ANY trailing hex run (including
      // empty) keeps the escape eligible.
      if (member.test(index - 1)) {
        return true;
      }
      index = us;
    }
    return false;
  }

  /**
   * The FACTS-GATED escape blindness of the REQUESTING file: TRUE
   * when a raw JLS 3.3 escape sits at a position the ImportTree
   * facts do not cover. The blanket {@link #unicodeEscapePresent}
   * blindness held whole files because the raw shadow scans cannot
   * see escape-folded spellings; the facts arm parses the import
   * statements javac-grounded (the folded spellings resolved like
   * javac's), so an escape INSIDE an import statement no longer
   * blinds THE CONSULTS RIDING THIS PREDICATE (the @Query
   * admission's requesting-file arms, the qualified-canonical root
   * consult, and the abstention reach — the arm-parity drift rule: the admission and its abstention must
   * share one blindness view, or a declined spelling loses its
   * abstention and a DEFINITE default is minted over it); every
   * OTHER blanket escape consumer keeps its own receipt. An escape
   * at any other position keeps the blanket blindness (an
   * escape-spelled annotation or declaration is invisible to every
   * raw probe — the fabrication class this predicate still guards),
   * and a null-facts file (the degradation lane) keeps it whole.
   *
   * <p>TERRITORY: one ImportFact's span, extended forward to the
   * statement's terminating {@code ;} on the same line ONLY when the
   * span does not already reach its own terminator — a TERMINATED
   * span takes no extension (javac's end position sits past the
   * {@code ;}; a forward scan from there would run to the NEXT
   * same-line semicolon and cover same-line code as import
   * territory). The extension serves the incomplete recovery spans
   * (javac's recovery stops at the parse error), stops at the first
   * line terminator (the territory never crosses lines), and a
   * missing terminator at EOF keeps the span as-is (the tail stays
   * blind). RESIDUALS: a MISSING semicolon with same-line code
   * beyond (the recovery span stops mid-statement and the extension
   * reaches the next same-line semicolon) mis-covers — FAIL-OPEN,
   * NEW relative to the blanket detector this predicate replaces
   * (the blanket view blinded the whole file; probed: the swallow
   * persists identically pre- and post-fix) — the ledger's tracking
   * row; a {@code ;} inside a trailing comment shortens the
   * territory — decline-direction; escapes in the raw text of string
   * literals count exactly like the blanket detector's semantics.
   * A FOLDED semicolon terminator ({@code \u003B}) is NOT residual:
   * the statement parses cleanly (a non-sentinel fact), and the
   * clean-fact rule ends the territory at the span.
   */
  static boolean unicodeEscapeOutsideImports(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file) {
    return fileScoped(scanner, file, "", "escapeOutsideImports",
        () -> unicodeEscapeOutsideImportsUncached(file));
  }

  private static boolean unicodeEscapeOutsideImportsUncached(
      SourceMetadataScannerState.SourceFile file) {
    if (!unicodeEscapePresentUncached(file)) {
      return false;
    }
    java.util.List<PermitsAstIndex.ImportFact> facts =
        SourceMetadataScannerFileExtracts.importFacts(file);
    if (facts == null) {
      return true;
    }
    String source = file.source();
    return escapePositionMatches(
        source, position -> !insideImportTerritory(facts, source, position));
  }

  /** One ImportFact's same-line statement territory (see the guard above). */
  private static boolean insideImportTerritory(
      java.util.List<PermitsAstIndex.ImportFact> facts, String source, int escapeAt) {
    for (PermitsAstIndex.ImportFact fact : facts) {
      long start = fact.start();
      long end = fact.end();
      // The spans index the same source the escape scan walks, so the
      // long-to-int narrowing below is bounded by construction; the
      // guard keeps the scan honest against any index drift.
      if (start < 0 || end < start || end > source.length()) {
        continue;
      }
      if (start <= escapeAt
          && escapeAt < territoryEnd(fact.errorSentinel(), source, start, end)) {
        return true;
      }
    }
    return false;
  }

  private static final String[] DECLARATION_TYPE_KEYWORDS = {
      "class", "interface", "enum", "record"};

  /**
   * The statement territory's end: the span itself when the statement
   * was TERMINATED — either the raw tail already reaches its own
   * {@code ';'} (javac's end position for a terminated import sits
   * past the semicolon — a forward scan from there would run to the
   * NEXT same-line semicolon and cover same-line code as import
   * territory) or the fact parsed CLEANLY (a non-sentinel ImportTree
   * means javac completed the statement — every legal import ends
   * with its semicolon, folded spellings included, so a folded
   * {@code \u003B} terminator needs no raw decoding); else the first
   * same-line semicolon for the incomplete recovery spans — but the
   * extension never crosses a declaration boundary: a type keyword
   * token (class, interface, enum, record — a keyword segment inside
   * a longer identifier is one token and never a boundary) or
   * {@code '{'} ends the extension with the span as-is (a following
   * declaration's semicolon is never the import's terminator — the
   * boundary is unestablished and blindness is retained); a missing
   * terminator keeps the span as-is.
   */
  private static long territoryEnd(
      boolean errorSentinel, String source, long start, long end) {
    if (!errorSentinel || PermitsAstIndex.sliceEndsWithSemicolon(source, start, end)) {
      return end;
    }
    int scan = (int) end;
    while (scan < source.length()) {
      char c = source.charAt(scan);
      if (c == ';') {
        return scan + 1;
      }
      if (c == '{' || declarationKeywordStartsAt(source, scan)) {
        return end;
      }
      if (c == '\n' || c == '\r') {
        break;
      }
      scan++;
    }
    return end;
  }

  /**
   * A type-declaration keyword token starting at {@code scan} — the
   * keyword delimited on BOTH sides: an identifier carrying it as a
   * prefix or suffix ({@code classx}, {@code xclass}) is ONE token
   * and never stops the recovery scan.
   */
  private static boolean declarationKeywordStartsAt(String source, int scan) {
    for (String keyword : DECLARATION_TYPE_KEYWORDS) {
      if (!source.startsWith(keyword, scan)) {
        continue;
      }
      int after = scan + keyword.length();
      if (after < source.length()
          && Character.isJavaIdentifierPart(source.charAt(after))) {
        return false;
      }
      if (scan > 0
          && Character.isJavaIdentifierPart(source.charAt(scan - 1))) {
        return false;
      }
      return true;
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
   * <p>DEGRADATION LAYER (the Phase-B consult
   * landed): the arbiter consults the mirror's per-file compiled-state
   * verdict before its import conjuncts, and a COMPILED_CLEAN verdict
   * skips this whole malformed-import guard family (javac parsed the
   * file, so the parser-limit fail-closes are moot); the family is
   * consulted only when that verdict is unavailable (flag-off,
   * mirror-unavailable, NOT_COMPILED). The guards' CODE is unchanged —
   * flag-off deployments keep today's behavior (the DD-001 accepted
   * consequence). Do not extend the family further here.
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
