package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * FIX batch M9 (the consolidated round, family B): the JLS 3.3 decoder
 * boundary matrix — every probe the AGENTS boundary rule requires,
 * RUN (never dispositioned by inspection): empty input, lone
 * backslash at EOF, the eligible shapes (single/multi-u, position 0,
 * escape at EOF), the NON-eligible shapes (even-backslash runs, plain
 * escapes, malformed u-runs), and the translation semantics (exactly
 * four hex digits consumed, a translated char never re-examined).
 */
final class Jls33UnicodeEscapesTest {

  @Test
  void eligibleDetectorBoundaries() {
    assertFalse(Jls33UnicodeEscapes.eligibleEscapePresent(""));
    assertFalse(Jls33UnicodeEscapes.eligibleEscapePresent("plain text"));
    assertFalse(Jls33UnicodeEscapes.eligibleEscapePresent("\\"));
    assertFalse(Jls33UnicodeEscapes.eligibleEscapePresent("\\n"));
    assertFalse(Jls33UnicodeEscapes.eligibleEscapePresent("\\\\u0041"));
    assertTrue(Jls33UnicodeEscapes.eligibleEscapePresent("\\u0041"));
    assertTrue(Jls33UnicodeEscapes.eligibleEscapePresent("\\uuuuu0041"));
    assertTrue(Jls33UnicodeEscapes.eligibleEscapePresent("x\\u"));
    assertTrue(Jls33UnicodeEscapes.eligibleEscapePresent("\\u"),
        "a bare backslash-u at EOF is eligible (the non-compiling "
            + "boundary — the detector's own receipt)");
    assertTrue(Jls33UnicodeEscapes.eligibleEscapePresent("\\\\" + "\\u0041"),
        "the last backslash of an odd run is eligible");
    assertTrue(Jls33UnicodeEscapes.eligibleEscapePresent("a\\u0062c\\u"));
  }

  @Test
  void decodeTranslatesEligibleEscapes() {
    assertEquals("get", Jls33UnicodeEscapes.decode("g\\u0065t"));
    assertEquals("demo", Jls33UnicodeEscapes.decode("dem\\u006f"));
    assertEquals("import other.Inject;",
        Jls33UnicodeEscapes.decode("\\u0069mport other.\\u0049nject;"));
    assertEquals("A", Jls33UnicodeEscapes.decode("\\uuuuu0041"),
        "multi-u runs decode");
    assertEquals("\\\\A", Jls33UnicodeEscapes.decode("\\\\" + "\\u0041"),
        "an odd run's first backslashes are ordinary text");
    assertEquals("g" + ((char) 0x65) + "tX",
        Jls33UnicodeEscapes.decode("g\\u0065tX"),
        "the decoded char joins adjacent identifier chars (JLS 3.3 "
            + "pre-token translation)");
    assertEquals("e5", Jls33UnicodeEscapes.decode("\\u00655"),
        "exactly four hex digits are consumed; the tail is ordinary");
  }

  @Test
  void decodePassesNonEligibleShapesThrough() {
    assertEquals("a\\nb", Jls33UnicodeEscapes.decode("a\\nb"));
    assertEquals("a\\\\u0041", Jls33UnicodeEscapes.decode("a\\\\u0041"),
        "an even backslash run is an escaped backslash, never an escape");
    assertEquals("a\\u004", Jls33UnicodeEscapes.decode("a\\u004"),
        "a truncated hex run is passed through (non-compiling input)");
    assertEquals("a\\u", Jls33UnicodeEscapes.decode("a\\u"));
    assertEquals("\\", Jls33UnicodeEscapes.decode("\\"));
    assertEquals("", Jls33UnicodeEscapes.decode(""));
  }

  @Test
  void decodedCharactersAreNeverReexamined() {
    assertEquals("\\u0041", Jls33UnicodeEscapes.decode("\\u005cu0041"),
        "a decoded backslash does not form a second escape (the JLS 3.3 "
            + "example: \\u005cu0041 is backslash + the ordinary text "
            + "u0041)");
  }

  /**
   * FIX_16 (bot 5048660472): a backslash PRODUCED by a translation
   * counts in the run parity of the raw backslashes that follow it
   * (JLS 3.3 — the run is the contiguous backslash sequence including
   * translated ones), but can never itself begin an escape. In
   * {@code \u005c\\u000a} the translated backslash plus the two raw
   * ones make an ODD run, so the LAST raw backslash begins an eligible
   * escape and the group translates to a newline — pre-fix the raw
   * count alone saw an even run and left {@code u000a} as ordinary
   * text, so the decoded view kept {@code import other.Inject;} inside
   * a comment and the import matchers never saw a legal explicit
   * import (the bot's fixture; the false-blindness the FIX_10 view
   * exists to close). Boundary cells: the no-raw-backslash and
   * odd-raw-run spellings keep their pre-FIX_16 outputs.
   */
  @Test
  void translatedBackslashJoinsTheRawRunParity() {
    assertTrue(Jls33UnicodeEscapes.eligibleEscapePresent("\\u005c\\\\u000a"),
        "the detector's first eligible escape (\\u005c) fast-paths the "
            + "decode — the translated-parity translation sites always "
            + "run on a detected file, never the fast path");
    assertEquals("\\\\\n", Jls33UnicodeEscapes.decode("\\u005c\\\\u000a"),
        "the translated backslash counts: the last raw backslash of the "
            + "three-backslash run begins the escape, which decodes to a "
            + "newline (pre-fix RED receipt: \\\\\\u000a — the raw even "
            + "run left u000a as text)");
    assertEquals("\\\\u0041", Jls33UnicodeEscapes.decode("\\u005c\\u0041"),
        "an EVEN translated run keeps the escape text: the translated "
            + "backslash pairs with the one raw backslash, so \\u0041 "
            + "stays text");
    assertEquals("\\u0041", Jls33UnicodeEscapes.decode("\\u005cu0041"),
        "keep-behavior: the no-raw-backslash spelling is unchanged");
    assertEquals("\\\\\\u000", Jls33UnicodeEscapes.decode("\\u005c\\\\u000"),
        "a malformed tail (three hex digits) passes through unchanged "
            + "(the non-compiling decline direction)");
    assertEquals("a\\nb", Jls33UnicodeEscapes.decode("a\\nb"),
        "keep-behavior: plain escapes without a translated backslash "
            + "are untouched");
  }

  @Test
  void decodeFastPathReturnsTheInputReference() {
    String clean = "package demo; import java.util.List; class C {}";
    assertSame(clean, Jls33UnicodeEscapes.decode(clean),
        "a file with no eligible escape returns the SAME string — the "
            + "import-matching view switch is byte-identical by "
            + "construction for non-escape files");
  }
}
