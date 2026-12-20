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
 * ({@code \s*\.\s*} → {@code .}): intra-segment whitespace SURVIVES as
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
 * accidentally closed it), never canonical, and stays the S2b
 * unparsedImportMentions arbiter's territory — receipted, not fixed
 * here (out of the thread's producer-path ask). Punctuation garbage
 * fails the charset filter and stays invisible (main-parity);
 * {@code import ;} is skipped (noise, main-parity). The one superset
 * entry ({@code a.A import b.B} → the space retained, never an FQN)
 * is decline-direction only.
 */
final class SourceMetadataScannerMalformedImportScanning {

  /**
   * The loose import-line shape. Line-bounded body ({@code [^;\n]} — a
   * missing-semicolon import followed by code is INVISIBLE here, a
   * receipted S2b-arbiter residual), {@code \s++} after the keyword may
   * cross newlines (legal {@code import\na.b;}), and STATIC lines are
   * excluded at EVERY spacing (the possessive cannot backtrack past the
   * {@code (?!static\b)} gate — a multi-space
   * {@code import   static x..y;} spelling is excluded exactly like the
   * compact one; the T-5/#350 kind gate owns static shapes, and a
   * MALFORMED static line stays invisible HERE by design: main was
   * equally blind to it, receipted S2b/T-5 territory). Linear by
   * construction (a single greedy class plus a literal tail).
   */
  private static final Pattern LOOSE_IMPORT_LINE = Pattern.compile(
      "(?m)\\bimport\\s++(?!static\\b)([^;\\n]*);");

  /** The malformed-body charset filter (main-parity, see the class doc). */
  private static final Pattern MALFORMED_BODY_CHARS = Pattern.compile(
      "[\\p{javaJavaIdentifierPart}.\\s]+");

  private SourceMetadataScannerMalformedImportScanning() {}

  private static List<String> rawMalformedBodies(String source, Pattern wellFormed) {
    List<String> bodies = new ArrayList<>();
    Matcher loose = LOOSE_IMPORT_LINE.matcher(source);
    while (loose.find()) {
      String body = loose.group(1);
      if (body.isBlank()) {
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
      String trimmed = body.strip();
      if (!MALFORMED_BODY_CHARS.matcher(trimmed).matches()) {
        continue;
      }
      result.add(trimmed.replaceAll("\\s*\\.\\s*", "."));
    }
    return result;
  }
}
