package com.projectlightpath.analysis.java;

/**
 * The mint arbiter's IMPLEMENTS/EXTENDS-CLAUSE PARSING family,
 * extracted from {@link MintArbitrationInterfaces} as a PMD-forced
 * placement change (PR #370 round-10 gates: the GodClass metric —
 * behavior identical, receipted in the commit message per the AGENTS
 * placement rule).
 *
 * <p>The family strips TYPE_USE annotations from one clause spelling:
 * LEADING annotations (the qualified name with optional
 * balanced-parenthesis arguments, repeatable), and — since CodeRabbit
 * round 10 (thread 5019093841) — EMBEDDED annotations after qualifier
 * dots ({@code foreign.@Tag Markers} — a legal TYPE_USE position).
 */
final class MintArbitrationClauseParsing {

  private MintArbitrationClauseParsing() {}

  /**
   * Strips LEADING TYPE_USE annotations from one clause spelling
   * (CodeRabbit round 6, thread 5005511704): the annotation grammar
   * is a qualified name with optional balanced-parenthesis arguments
   * ({@code @Tag}, {@code @a.b.Tag}, {@code @Tag(x = 1)}), possibly
   * repeated, followed by whitespace. Token-level arithmetic on the
   * already-masked clause text — the typeNames clause parse is
   * already textual, and the residual (an annotation argument
   * containing an unbalanced paren inside a masked literal) cannot
   * survive the mask.
   */
  static String stripLeadingTypeAnnotations(String spelling) {
    String text = spelling.strip();
    while (text.startsWith("@")) {
      text = text.substring(consumeOneTypeAnnotation(text)).strip();
    }
    // CodeRabbit round 10 (thread 5019093841): an annotation AFTER a
    // qualifier dot ({@code foreign.@Tag Markers} — and the round-10
    // follow-up: whitespace between the dot and the annotation,
    // {@code foreign. @Tag Markers}, is legal too, JLS 3) is a legal
    // TYPE_USE position — strip it, or the spelling resolves to
    // nothing and the owner-side consult misses the namesake. The
    // embedded strip removes every {@code @name(args)} sequence that
    // follows a dot, with any intervening whitespace.
    int dot = text.indexOf('.');
    while (dot >= 0) {
      int probe = dot + 1;
      while (probe < text.length()
          && (text.charAt(probe) == ' ' || text.charAt(probe) == '\t'
              || text.charAt(probe) == '\n' || text.charAt(probe) == '\r'
              || text.charAt(probe) == '\f')) {
        probe++;
      }
      if (probe < text.length() && text.charAt(probe) == '@') {
        int after = consumeOneTypeAnnotation(text.substring(probe));
        text = (text.substring(0, dot + 1)
            + text.substring(probe + after)).strip();
        dot = text.indexOf('.');
        continue;
      }
      dot = text.indexOf('.', dot + 1);
    }
    // OCR neutral-charter pass (ba73f9bb, R6-1 sibling, k419):
    // whitespace around a qualifier dot is legal Java (javac-probed)
    // and the resolution arms exact-compare — collapse ALL
    // dot-adjacent whitespace so the spelling is a plain qualified
    // name ({@code Outer. Markers} and {@code Outer . Markers} both
    // become {@code Outer.Markers}). Applied AFTER the embedded
    // strip (the strip's probes skip whitespace themselves).
    // (PMD-forced extraction: the collapse began its life inline and
    // pushed stripLeadingTypeAnnotations over the
    // Cognitive/Cyclomatic/NPath thresholds — behavior identical,
    // receipted in the commit message per the AGENTS placement rule.)
    return collapseDotAdjacentWhitespace(text);
  }

  /**
   * The dot-adjacent whitespace collapse (k419): removes whitespace
   * before AND after every dot, so a legally-spaced qualified name
   * becomes its plain form. Skipped entirely for dot-free spellings.
   */
  private static String collapseDotAdjacentWhitespace(String text) {
    if (text.indexOf('.') < 0) {
      return text;
    }
    StringBuilder collapsed = new StringBuilder(text.length());
    for (int i = 0; i < text.length(); i++) {
      char c = text.charAt(i);
      if (c == '.') {
        while (collapsed.length() > 0
            && Character.isWhitespace(collapsed.charAt(collapsed.length() - 1))) {
          collapsed.deleteCharAt(collapsed.length() - 1);
        }
        collapsed.append('.');
        do {
          i++;
        } while (i < text.length()
            && Character.isWhitespace(text.charAt(i)));
        i--;
        continue;
      }
      collapsed.append(c);
    }
    return collapsed.toString();
  }

  /**
   * Consumes ONE leading type annotation (the {@code @} plus its
   * qualified name, optional whitespace, and optional balanced-paren
   * argument list — OCR round 3, finding 5: whitespace between the
   * name and the arguments is legal, JLS 3), returning the index
   * after it. OCR neutral-charter pass (ba73f9bb, R6-1, k418):
   * whitespace between the {@code @} and the name is legal too
   * (JLS 3.11 — javac-probed) — consumed before the qualified name,
   * or the strip leaves the annotation NAME glued to the spelling
   * and every resolution arm fails (the owner-side consult then
   * SKIPS — the false-ADMIT direction).
   */
  static int consumeOneTypeAnnotation(String text) {
    int index = 1;
    index = consumeAsciiWhitespace(text, index);
    index = consumeQualifiedName(text, index);
    index = consumeAsciiWhitespace(text, index);
    if (index < text.length() && text.charAt(index) == '(') {
      index = consumeBalancedParentheses(text, index);
    }
    return index;
  }

  /**
   * Consumes a dotted qualified name of identifier segments (code
   * points). Rev-6 fresh-eyes pass (finding 1, k420): dot-adjacent
   * whitespace INSIDE the qualified name is legal Java (javac-probed:
   * {@code @ Tag420 . Sub Outer.Markers} compiles) — the dot branch
   * skips ASCII whitespace on BOTH sides of the dot (the
   * thread-4995031244 ASCII-only class), or a spaced-dotted name
   * stops the consume mid-name and the residue corrupts.
   */
  static int consumeQualifiedName(String text, int index) {
    while (index < text.length()) {
      if (Character.isJavaIdentifierPart(text.codePointAt(index))) {
        index += Character.charCount(text.codePointAt(index));
        continue;
      }
      if (text.charAt(index) == '.') {
        int probe = consumeAsciiWhitespace(text, index + 1);
        if (probe < text.length()
            && Character.isJavaIdentifierPart(text.codePointAt(probe))) {
          index = probe;
          continue;
        }
        return index;
      }
      // Whitespace AFTER a segment continues the name ONLY when a
      // dot follows it (a bare space ends the qualified name — the
      // next token is the TYPE, not part of the annotation).
      if (isAsciiWhitespace(text.charAt(index))) {
        int probe = consumeAsciiWhitespace(text, index);
        if (probe < text.length() && text.charAt(probe) == '.') {
          index = probe;
          continue;
        }
      }
      return index;
    }
    return index;
  }

  /** The thread-4995031244 ASCII-only whitespace class. */
  private static boolean isAsciiWhitespace(char c) {
    return c == ' ' || c == '\t' || c == '\n' || c == '\r' || c == '\f';
  }

  /** Consumes ASCII whitespace (space, tab, newline, CR, form feed). */
  static int consumeAsciiWhitespace(String text, int index) {
    while (index < text.length()
        && (text.charAt(index) == ' ' || text.charAt(index) == '\t'
            || text.charAt(index) == '\n' || text.charAt(index) == '\r'
            || text.charAt(index) == '\f')) {
      index++;
    }
    return index;
  }

  /**
   * Consumes one balanced-parenthesis argument list from the clause
   * text starting at the opening paren, returning the index AFTER the
   * matching close (or the text end — a malformed annotation on a
   * non-compiling file consumes the rest, fail-closed for the strip).
   */
  static int consumeBalancedParentheses(String text, int index) {
    int depth = 0;
    do {
      if (text.charAt(index) == '(') {
        depth++;
      } else if (text.charAt(index) == ')') {
        depth--;
      }
      index++;
    } while (index < text.length() && depth > 0);
    return index;
  }

}
