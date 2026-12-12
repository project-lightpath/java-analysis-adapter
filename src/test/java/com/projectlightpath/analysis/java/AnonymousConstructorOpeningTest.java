package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Issue #250 A-add: boundary cells for {@code anonymousConstructorOpening}
 * (SourceMetadataScannerTextLayer13) and the anonymous-range extraction it
 * feeds (SourceMetadataScannerTextLayer15.extractAnonymousTypes).
 *
 * <p>The probed seam (PLAN-248-review §1 T6, now issue #250): a QUALIFIED
 * anonymous allocation with type arguments on BOTH segments — {@code new
 * Outer<String>.Inner<Integer>(){...}} — is not recorded: {@code
 * qualifiedIdentifierEnd} returns AT the {@code <} after {@code Outer}, one
 * group of constructor type arguments is consumed, and the final
 * {@code (}-check fails at the {@code .}. The fix iterates segments — skip
 * type arguments after each, continue across dot-separated segments until
 * the constructor opening parenthesis (PLAN-250 §4). The AGENTS boundary
 * rule governs: every cell here is an empirical probe of empty components,
 * single characters, prefix/suffix OVERLAP, exact-boundary lengths, and the
 * whitespace shapes round-1 review confirmed must not regress.
 *
 * <p>Fail direction: an undetected range preserves today's emission
 * (decline-safe); the {@code -1} pins assert no CRASH and no over-detection.
 */
final class AnonymousConstructorOpeningTest {

  private static int opening(String source) {
    return SourceMetadataScannerTextLayer13.anonymousConstructorOpening(source, 0);
  }

  // ------------------------------------------------------------------
  // Controls — work today (probed receipt, PLAN-248-review §1 T6) and
  // must keep working after the rewrite.
  // ------------------------------------------------------------------

  /** Plain shape: the opening parenthesis follows the identifier. */
  @Test
  void plainAllocationControl() {
    assertEquals(5, opening("Outer() { }"));
  }

  /** One generic group on the sole segment (the old single skip). */
  @Test
  void genericAllocationControl() {
    assertEquals(13, opening("Outer<String>() { }"));
  }

  /** Plain dot-qualified segments (the qualifiedIdentifierEnd dot-loop). */
  @Test
  void plainQualifiedAllocationControl() {
    assertEquals(11, opening("Outer.Inner() { }"));
  }

  /** Type arguments on the LAST segment only — worked pre-fix too. */
  @Test
  void tailGenericQualifiedAllocationControl() {
    String source = "Outer.Inner<Integer>() { }";
    assertEquals(source.indexOf('('), opening(source));
  }

  /** Diamond — javac-legal for anonymous classes since 9. */
  @Test
  void diamondAllocationControl() {
    String source = "Outer<>() { }";
    assertEquals(source.indexOf('('), opening(source));
  }

  /** Explicit type arguments before the type name (leading skip). */
  @Test
  void explicitTypeArgumentsControl() {
    String source = "<String> Outer() { }";
    assertEquals(source.indexOf('('), opening(source));
  }

  /**
   * K129's shape: a type-use annotation after the dot — the inline skipper
   * path the rewrite must not lose.
   */
  @Test
  void typeUseAnnotatedSegmentControl() {
    String source = "java.lang.@Mark Object() { }";
    assertEquals(source.indexOf('('), opening(source));
  }

  /** Legal whitespace before the parenthesis (JLS 15.9) — worked pre-fix. */
  @Test
  void whitespaceBeforeOpeningControl() {
    String source = "Outer () { }";
    assertEquals(source.indexOf('('), opening(source));
  }

  /** Legal whitespace before the generic group — worked pre-fix. */
  @Test
  void whitespaceBeforeGenericControl() {
    String source = "Outer <String>() { }";
    assertEquals(source.indexOf('('), opening(source));
  }

  // ------------------------------------------------------------------
  // RED — the missed qualified-generics family (0 ranges today).
  // ------------------------------------------------------------------

  /** THE probed shape: type arguments on BOTH segments. */
  @Test
  void qualifiedGenericBothSegmentsRecords() {
    String source = "Outer<String>.Inner<Integer>() { }";
    assertEquals(source.indexOf('('), opening(source));
  }

  /** Type arguments on the FIRST segment only. */
  @Test
  void qualifiedGenericFirstSegmentRecords() {
    String source = "Outer<String>.Inner() { }";
    assertEquals(source.indexOf('('), opening(source));
  }

  /** The first-segment-only shape with whitespace before the opening. */
  @Test
  void qualifiedGenericWhitespaceBeforeOpeningRecords() {
    String source = "Outer<String>.Inner () { }";
    assertEquals(source.indexOf('('), opening(source));
  }

  /** Legal whitespace around the dot and before the group. */
  @Test
  void qualifiedGenericWhitespaceAroundDotRecords() {
    String source = "Outer<String> . Inner<Integer>() { }";
    assertEquals(source.indexOf('('), opening(source));
  }

  /** Single-character segments at the exact boundary (AGENTS rule). */
  @Test
  void singleCharacterQualifiedSegmentsRecord() {
    String source = "A<B>.C<D>() { }";
    assertEquals(source.indexOf('('), opening(source));
  }

  /**
   * Three qualified segments, each with its own type-argument group
   * (impl-review round 1, finding 3: the two-segment cells would pass
   * a rewrite that unrolls exactly two segments; a miss here is
   * false-DEFINITE — the K250k producer-attribution class persists
   * — not decline-safe). Verified green against the shipped loop by
   * the review's own compiled scratch probe; pinned so a future
   * rewrite cannot lose it.
   */
  @Test
  void threeQualifiedGenericSegmentsRecord() {
    String source = "A<B>.C<D>.E<F>() { }";
    assertEquals(source.indexOf('('), opening(source));
    assertEquals(1, SourceMetadataScannerTextLayer15.extractAnonymousTypes(
            "class H { Object a = new A<B>.C<D>.E<F>() { }; }").size());
  }

  /**
   * Extraction level: the missed shape yields ONE anonymous range (0
   * today — the T6 probe receipt), and the plain control stays at one.
   */
  @Test
  void qualifiedGenericAnonymousRangeCount() {
    String source = "class H { Object a = new Outer<String>.Inner<Integer>() { }; }";
    assertEquals(1,
        SourceMetadataScannerTextLayer15.extractAnonymousTypes(source).size());
  }

  @Test
  void plainAnonymousRangeCountControl() {
    String source = "class H { Object a = new Outer() { }; }";
    assertEquals(1,
        SourceMetadataScannerTextLayer15.extractAnonymousTypes(source).size());
  }

  // ------------------------------------------------------------------
  // Fail-safe pins — -1 today, -1 after the fix (no over-detection).
  // ------------------------------------------------------------------

  /** Trailing dot at EOF: no segment follows. */
  @Test
  void trailingDotAtEofDeclines() {
    assertEquals(-1, opening("Outer<String>."));
  }

  /** Partial trailing segment at EOF. */
  @Test
  void partialSegmentAtEofDeclines() {
    assertEquals(-1, opening("Outer<String>.In"));
  }

  /** Unclosed generic group: the delimiter walk fails safe. */
  @Test
  void unclosedGenericDeclines() {
    assertEquals(-1, opening("Outer<String.() { }"));
  }

  /** Unterminated tail without an opening parenthesis. */
  @Test
  void noOpeningParenthesisDeclines() {
    assertEquals(-1, opening("Outer<String>.Inner"));
  }

  /** Empty source (AGENTS empty-component rule). */
  @Test
  void emptySourceDeclines() {
    assertEquals(-1, opening(""));
  }

  /** Single character (AGENTS single-character rule). */
  @Test
  void singleCharacterDeclines() {
    assertEquals(-1, opening("O"));
  }

  /**
   * Prefix/suffix OVERLAP (AGENTS rule): the generic closer and the
   * dot share a boundary — {@code Outer<String>.} — with the dot as the
   * last character of a one-segment-plus-dot chain at an exact length.
   */
  @Test
  void overlapBoundaryDeclines() {
    assertEquals(-1, opening("A<B>."));
  }
}
