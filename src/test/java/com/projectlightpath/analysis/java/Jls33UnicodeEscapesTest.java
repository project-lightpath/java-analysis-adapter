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

  @Test
  void decodeFastPathReturnsTheInputReference() {
    String clean = "package demo; import java.util.List; class C {}";
    assertSame(clean, Jls33UnicodeEscapes.decode(clean),
        "a file with no eligible escape returns the SAME string — the "
            + "import-matching view switch is byte-identical by "
            + "construction for non-escape files");
  }
}
