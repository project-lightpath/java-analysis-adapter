package com.projectlightpath.analysis.java;

/**
 * FIX batch M9 (the consolidated round, family B — bot 5045013096 +
 * validation 2): the JLS 3.3 unicode-escape translation for the
 * IMPORT-MATCHING arms. Java translates backslash-u-hex escapes
 * BEFORE tokenization (JLS 3.3 — javac's own order), so an
 * escape-spelled import line ({@code import other.\u0049nject;}, or a
 * keyword spelled {@code \u0069mport}) decodes to a legal import that
 * every raw-text matcher is blind to. On a file the javac mirror
 * reports COMPILED_CLEAN, that blindness admitted a foreign wildcard
 * binding as canonical — a false DEFINITE, the primary bug class
 * (Phase B's clean-skip retired the S2a escape fail-close for clean
 * files, and the skip was right that the file is PARSED — but parsed
 * ≠ raw-matchable).
 *
 * <p>THE DESIGN (receipted): the arms do NOT get a tree-wide decoder —
 * the scan pipeline's declared-type extraction, member slicing, and
 * every position-coupled view keep the raw text (the S2a owner
 * follow-up register stands). Only the IMPORT-line matchers — whose
 * results are NAME SETS, never offsets — read a DECODED view:
 * {@link SourceMetadataScannerFileExtracts#importMatchingSource()}
 * builds it as {@code maskStringLiterals(stripComments(decode(raw)))}
 * — decode FIRST, javac's own order, so an escape-formed comment
 * ({@code \u002f\u002a}) is stripped as the comment it decodes to
 * (the k370 ordering receipt). A file whose raw source carries NO
 * eligible escape returns the EXISTING masked view byte-identically —
 * every current result for non-escaped names is preserved by
 * construction, and the only behavior changes are on escape-bearing
 * files, where the pre-fix behavior was the fail-closed decline or
 * the blindness this class closes.
 *
 * <p>The detector is the SAME eligibility the S2a
 * {@link MintArbitrationImportGuards#unicodeEscapePresent} guard
 * applied (moved here, single implementation — the drift rule): a
 * backslash run of ODD length whose last {@code \} is followed by
 * one-or-more {@code u} and ZERO-OR-MORE hex digits (an empty digit
 * run COUNTS — a bare backslash-u with no digits is a non-compiling file
 * whose bindings are unprovable; the guard declines it, and
 * {@link #decode} passes it through untouched so the matchers see
 * the junk and decline too). The DECODER additionally requires FOUR
 * hex digits (JLS 3.3 consumes exactly four; a longer hex run leaves
 * the tail as ordinary text), and a translated character is never
 * re-examined ({@code \u005cu0041} decodes to a backslash followed by
 * the ordinary text {@code u0041} — no second translation, the spec's
 * own example).
 */
final class Jls33UnicodeEscapes {

  private Jls33UnicodeEscapes() {}

  /**
   * TRUE when the source contains an eligible JLS 3.3 escape — a
   * backslash run of ODD length whose last backslash is followed by
   * one-or-more {@code u} and zero-or-more hex digits. A single
   * left-to-right pass; each character is visited once (the
   * probed-boundary receipt the S2a detector carries: position 0,
   * lone backslash at EOF, odd/even backslash runs, multi-u,
   * truncated and empty digit runs).
   */
  static boolean eligibleEscapePresent(String source) {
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
          return true;
        }
        // An odd run NOT followed by u is a plain escape (\n, \\,
        // ...) — the char after a plain escape can never complete an
        // eligible escape itself.
        if (index < source.length()) {
          index++;
        }
      }
      // An even run is all escaped-backslash pairs; the char at
      // index is fresh.
    }
    return false;
  }

  /**
   * The JLS 3.3 translated stream: every eligible escape group
   * (backslash + u-run + exactly four hex digits) is replaced by its
   * code unit; everything else — plain escapes, even-backslash runs,
   * malformed u-runs (fewer than four hex digits — a non-compiling
   * spelling whose bindings the mirror declines anyway) — passes
   * through unchanged. A source with NO eligible escape returns the
   * input reference itself (the fast path anchoring the view switch:
   * non-escape files never build a second view).
   *
   * <p>FIX_16 (bot 5048660472): a backslash PRODUCED by a translation
   * counts in the run parity of the raw backslashes that immediately
   * follow it — JLS 3.3 counts the contiguous backslash run INCLUDING
   * translated backslashes when deciding whether the last one begins
   * an escape — but a translated character is never re-examined as an
   * escape START (the {@code \u005cu0041} spec example: the translated
   * backslash is followed by the ordinary text {@code u0041}). The
   * pre-fix parity counted only the RAW run, so
   * {@code \u005c\\u000a} left {@code u000a} as text inside a comment
   * and a legal escape-formed newline (ending that comment, exposing
   * the import the matchers must see) stayed invisible — the RED
   * receipt in Jls33UnicodeEscapesTest.
   */
  static String decode(String source) {
    if (!eligibleEscapePresent(source)) {
      return source;
    }
    StringBuilder decoded = new StringBuilder(source.length());
    int index = 0;
    // TRUE when the character just appended was a backslash produced
    // by a translation — it extends the parity of a raw run that
    // FOLLOWS it, and it is cleared by every other append (a
    // non-backslash char breaks the contiguous run; raw backslashes
    // are consumed by their own run).
    boolean translatedBackslash = false;
    while (index < source.length()) {
      int run = backslashRun(source, index);
      if (run == 0) {
        decoded.append(source.charAt(index));
        index++;
        translatedBackslash = false;
        continue;
      }
      index += run;
      int effectiveRun = run + (translatedBackslash ? 1 : 0);
      int translated = effectiveRun % 2 == 1
          ? translatedEscapeLength(source, index) : 0;
      if (translated > 0) {
        // The run's first effectiveRun-1 backslashes are ordinary
        // text (the escaped-backslash pairs); the LAST RAW one begins
        // the escape. One of those ordinary backslashes — the
        // translated one — is already in the output.
        decoded.append("\\".repeat(run - 1));
        int hexStart = uRun(source, index);
        char translatedChar =
            (char) Integer.parseInt(source.substring(hexStart, hexStart + 4), 16);
        decoded.append(translatedChar);
        translatedBackslash = translatedChar == '\\';
        index += translated;
        continue;
      }
      // A malformed u-run (or a plain escape like \n): the run's
      // backslashes are ordinary text; the char at index is fresh.
      // (For an odd EFFECTIVE run the malformed pass-through may emit
      // one backslash more than javac would — the input is a
      // non-compiling spelling either way, and passing it through is
      // the decline direction the matchers rely on.)
      decoded.append("\\".repeat(run));
      translatedBackslash = false;
    }
    return decoded.toString();
  }

  /**
   * FIX_23 (bot 5048797255, the r5045013102 escaped-brace residual):
   * whether the eligible escape group at {@code index} in a
   * LENGTH-PRESERVED RAW/MASKED view (comment/literal masking, escape
   * groups left spelled) decodes to the character whose four hex
   * digits spell {@code hex} (compared CASE-INSENSITIVELY — javac's
   * own hex parse). The grammar is this class's own: backslash,
   * u-run, then exactly four hex digits — the same simplified
   * adjacency the MirrorMemberExtraction skip family receipts
   * (over-joins only the even-backslash spelling, the decline-safe
   * direction). This is the OFFSET-COUPLED companion of
   * {@link #decode}: the decoded view is NOT length-preserving, so
   * position-coupled scanners must test the group IN PLACE rather
   * than decode the file.
   */
  static boolean escapeGroupDecodesTo(String source, int index, int end, String hex) {
    if (index >= end - 1 || source.charAt(index) != '\\'
        || source.charAt(index + 1) != 'u') {
      return false;
    }
    int digits = index + 1;
    while (digits < end && source.charAt(digits) == 'u') {
      digits++;
    }
    return digits + 3 < end
        && source.regionMatches(true, digits, hex, 0, 4);
  }

  /** The maximal backslash run starting at {@code index}. */
  private static int backslashRun(String source, int index) {
    int run = 0;
    while (index + run < source.length() && source.charAt(index + run) == '\\') {
      run++;
    }
    return run;
  }

  /**
   * The length of the eligible escape group starting at the u-run at
   * {@code index} (u-run + exactly four hex digits), or 0 when the
   * group is not a full JLS 3.3 escape (no u-run, or fewer than four
   * hex digits — the non-compiling spelling passed through).
   */
  private static int translatedEscapeLength(String source, int index) {
    int after = uRun(source, index);
    if (after == index || after + 3 >= source.length()
        || !isHex(source.charAt(after)) || !isHex(source.charAt(after + 1))
        || !isHex(source.charAt(after + 2)) || !isHex(source.charAt(after + 3))) {
      return 0;
    }
    return after - index + 4;
  }

  /** The end of the u-run starting at {@code index}. */
  private static int uRun(String source, int index) {
    int after = index;
    while (after < source.length() && source.charAt(after) == 'u') {
      after++;
    }
    return after;
  }

  private static boolean isHex(char value) {
    return (value >= '0' && value <= '9')
        || (value >= 'a' && value <= 'f')
        || (value >= 'A' && value <= 'F');
  }
}
