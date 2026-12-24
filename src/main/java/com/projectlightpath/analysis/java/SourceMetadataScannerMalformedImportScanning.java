package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * PR #366 CR1 (thread 4994833894): the MALFORMED-import visibility arm,
 * extracted from TextLayer05 (the PMD GodClass metric forced the helper
 * placement — behavior identical, documented in the commit message).
 *
 * <p>MAIN's dot-in-class capture saw a malformed explicit line such as
 * {@code import foreign..Produces;} whole and armed the
 * explicit-foreign refusal; the #340 forward token scan (dot in NO
 * segment class) drops the line entirely, so a CDI wildcard could
 * false-admit a producer on a non-compiling file (RED receipt:
 * {@code demo.Host#make()} formed pre-fix; main declined). PLAN-302
 * :513-521 rules the direction: malformed import lines yield DECLINE,
 * never admit.
 *
 * <p>The arm re-derives the malformed set from the SAME view both
 * parses read (the literal-masked structural source): a loose line is
 * MALFORMED when the well-formed pattern (passed by the caller — TL05
 * passes its CDI pattern, textually identical to TL06's on-demand
 * pattern; the identity is the drift receipt) does not match at the
 * loose match's start ({@code lookingAt} — an embedded second import
 * cannot legitimize a missing semicolon).
 *
 * <p>Entries are recorded dot-adjacent-whitespace-collapsed ONLY
 * (a linear walk since round-3, thread 4995333739 — formerly the
 * {@code \s*\.\s*} regex): intra-segment whitespace SURVIVES as
 * the defect marker, so an entry structurally can never equal a
 * well-formed FQN (its defect — an empty segment, an illegal segment
 * start, or intra-segment whitespace/ignorables — survives the
 * collapse; ignorables are retained, never stripped). Admit-side
 * consumers comparing by raw EQUALITY (TL16 Resource, FMM
 * String/Quarkus, JavacFrameworkQualifierTable, FrameworkLayer00) are
 * therefore unreachable from malformed data. Two consumers mint by
 * COUNT, not equality — TL14's and TL21's {@code size()==1} resolvers
 * can return a malformed entry (e.g. {@code my..Widget}) as a resolved
 * type FQN. That mint is MAIN-PARITY pre-existing (main's dot-in-class
 * capture fed them the same garbage; the S1 forward scan had
 * accidentally closed it), never canonical, and stays the
 * unparsedImportMentions arbiter's territory (the guard is in-tree
 * as of the S2a slice, #353 — MintArbitration; the count-mint
 * residual itself stays open, tracker #302) — receipted, not fixed
 * here (out of the thread's producer-path ask). Punctuation garbage
 * fails the charset filter and stays invisible (main-parity);
 * {@code import ;} is skipped (noise, main-parity). The one superset
 * entry ({@code a.A import b.B} → the space retained, never an FQN)
 * is decline-direction only.
 */
final class SourceMetadataScannerMalformedImportScanning {

  /**
   * The loose import-line shape. Line-bounded body ({@code [^;\n]} — a
   * missing-semicolon import followed by code is INVISIBLE here — the
   * #353 arbiter's guard carries a DEDICATED line-bounded
   * unterminated pass (CodeRabbit round 1, thread 5001512352) that
   * declines the RELEVANT unterminated shape for the injection
   * mint; THIS producer-path presence arm stays line-bounded-blind
   * to the unterminated line by main-parity design (receipted,
   * tracker #302), {@code \s++} after the keyword may
   * cross newlines (legal {@code import\na.b;}), and STATIC lines are
   * excluded at EVERY spacing (the possessive cannot backtrack past the
   * {@code (?!static\b)} gate — a multi-space
   * {@code import   static x..y;} spelling is excluded exactly like the
   * compact one; the T-5/#350 kind gate owns static shapes, and a
   * MALFORMED static line stays invisible HERE by design: main was
   * equally blind to it (receipted
   * T-5/#350 territory — the #353 arbiter's guard does see static
   * lines via its optional static group; THIS producer-path presence
   * arm stays blind by main-parity design). Linear by
   * construction (a single greedy class plus a literal tail). The
   * LEFT boundary is an identifier-part lookbehind, NOT `\b` —
   * `\b` treats `$` as a non-word char, so a legal field
   * {@code int $import = 1;} matched at the suffix and the presence
   * arm falsely refused a compiling file (round-2 thread
   * 4995031241). Residual, receipted: a garbage statement whose
   * `import` token is identifier-preceded
   * ({@code $import a..b;}) no longer fires the presence arm
   * either; the #353 arbiter's guard carries the SAME identifier-part
   * lookbehind (thread 4995031241 class — see its javadoc), so the
   * two lanes share the left boundary and this shape fires neither;
   * a DOT-preceded shape fires both, fail-closed. A DOT-preceded
   * shape ({@code foo.import a..b;}) still matches the loose pattern
   * (a dot is not an identifier part) — no legal Java line contains
   * `.import` (keyword after a member-select is a compile error), and
   * the outcome is fail-closed decline-direction, receipted here.
   */
  private static final Pattern LOOSE_IMPORT_LINE = Pattern.compile(
      "(?m)(?<![\\p{javaJavaIdentifierPart}])import\\s++(?!static\\b)([^;\\n]*);");

  /** The malformed-body charset filter (main-parity, see the class doc). */
  private static final Pattern MALFORMED_BODY_CHARS = Pattern.compile(
      "[\\p{javaJavaIdentifierPart}.\\s]+");

  /** ASCII-whitespace-only (the blank skip must not eat Unicode space). */
  private static final Pattern ASCII_ONLY_BLANK = Pattern.compile("\\s*");

  private SourceMetadataScannerMalformedImportScanning() {}

  private static List<String> rawMalformedBodies(String source, Pattern wellFormed) {
    List<String> bodies = new ArrayList<>();
    Matcher loose = LOOSE_IMPORT_LINE.matcher(source);
    while (loose.find()) {
      String body = loose.group(1);
      // Round-2 sibling of thread 4995031244: the blank skip is
      // ASCII-only — String.isBlank() honors Character.isWhitespace
      // (U+2003 et al.), which would silence the presence arm for a
      // Unicode-whitespace-only body on a line that cannot compile.
      if (ASCII_ONLY_BLANK.matcher(body).matches()) {
        continue;
      }
      if (wellFormed.matcher(loose.group()).lookingAt()) {
        continue;
      }
      bodies.add(body);
    }
    return bodies;
  }

  /**
   * Whether ANY malformed (non-blank-body) import line exists in the
   * view. NOT subject to the charset filter — the producer path refuses
   * on ANY malformed line (a broader over-decline surface than the
   * entry set, receipted fail-closed per PLAN-302 :513-521 — a
   * non-compiling file declines ALL its {@code @Produces} producers,
   * including legally-imported ones).
   */
  static boolean malformedImportPresent(String source, Pattern wellFormed) {
    return !rawMalformedBodies(source, wellFormed).isEmpty();
  }

  /** ASCII whitespace per the regex {@code \s} (space, \t, \n, \u000B, \f, \r). */
  private static boolean isAsciiWhitespace(char character) {
    return character == ' ' || character == '\t' || character == '\n'
        || character == '\u000B' || character == '\f' || character == '\r';
  }

  /**
   * Round-3 thread 4995333739: trailing-ASCII-\s trim as a backward
   * scan — the {@code \s+$} regex starts a match at every position of
   * a long \s run and backs off through the rest (quadratic; a
   * 100,000-space run costs ~5e9 steps). The scan is linear and keeps
   * the round-2 semantics, with ONE receipted corner: the regex's
   * match-before-final-terminator quirk ({@code $} also matches
   * before a trailing \u0085, which is not ASCII \s) is intentionally
   * GONE — for {@code a.b \u0085} the space now RETAINS as the
   * intra-segment defect marker (both outputs are non-canonical
   * charset-passing garbage; main-parity decline-direction either
   * way). U+2028/U+2029 variants are charset-rejected regardless.
   */
  private static String stripTrailingAsciiWhitespace(String body) {
    int end = body.length();
    while (end > 0 && isAsciiWhitespace(body.charAt(end - 1))) {
      end--;
    }
    return end == body.length() ? body : body.substring(0, end);
  }

  /**
   * Round-3 sibling sweep (same quadratic class as thread
   * 4995333739): the dot-adjacent collapse as a single forward walk.
   * The {@code \s*\.\s*} regex backtracks through a \s run whenever
   * no dot follows it — and a charset-PASSING body can carry exactly
   * that shape ({@code a<100k spaces>z}), so the guard order did not
   * save it. The walk is linear and equivalent to the regex: a \s run
   * collapses only when it ends at a dot (the dot branch then emits
   * the dot), intra-segment whitespace RETAINS, and consecutive dots
   * survive ({@code x . .y} → {@code x..y}).
   */
  private static String collapseDotAdjacentWhitespace(String body) {
    if (!body.contains(".")) {
      return body;
    }
    StringBuilder result = new StringBuilder(body.length());
    int index = 0;
    while (index < body.length()) {
      char character = body.charAt(index);
      if (isAsciiWhitespace(character)) {
        int scan = index;
        while (scan < body.length() && isAsciiWhitespace(body.charAt(scan))) {
          scan++;
        }
        if (scan < body.length() && body.charAt(scan) == '.') {
          index = scan;
          continue;
        }
        result.append(body, index, scan);
        index = scan;
        continue;
      }
      if (character == '.') {
        result.append('.');
        index++;
        while (index < body.length() && isAsciiWhitespace(body.charAt(index))) {
          index++;
        }
        continue;
      }
      result.append(character);
      index++;
    }
    return result.toString();
  }

  /**
   * The raw malformed entries (dot-adjacent collapse, intra-segment
   * whitespace/ignorables retained, charset-filtered) for the
   * explicit-import name set — restoring MAIN's visibility so the
   * emptiness/size semantics of every {@code importedTypes} consumer
   * (ASW's isEmpty-as-PROOF, FrameworkLayer00/TL21 size gates,
   * InheritedSuperclassResolution's same-package gate) hold again.
   */
  static List<String> malformedImportEntries(String source, Pattern wellFormed) {
    List<String> result = new ArrayList<>();
    for (String body : rawMalformedBodies(source, wellFormed)) {
      // Round-2 thread 4995031244 (a linear walk since round-3,
      // thread 4995333739): trailing-ASCII-only trim —
      // String.strip() removes Unicode whitespace (U+2003, U+001C)
      // that the regex \s does not, letting a malformed body collapse
      // into a canonical FQN. Leading ASCII \s was already consumed
      // by the loose \s++; leading Unicode whitespace RETAINS as the
      // defect marker.
      String trimmed = stripTrailingAsciiWhitespace(body);
      if (!MALFORMED_BODY_CHARS.matcher(trimmed).matches()) {
        continue;
      }
      result.add(collapseDotAdjacentWhitespace(trimmed));
    }
    return result;
  }
}
