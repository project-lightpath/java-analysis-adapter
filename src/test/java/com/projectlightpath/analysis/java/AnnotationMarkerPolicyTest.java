package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Issue #250 E-add-1/E-add-2 (impl-review round 1, finding 1): DIRECT
 * cells for the two masked marker helpers' documented fail-open leak —
 * {@code maskAnnotationArguments} skips UNCLOSED annotation parens
 * (TextLayer07:147-149), so an unterminated {@code @Carrier(@Inject} /
 * {@code @Carrier(@ApplicationScoped} argument still fires the raw
 * occurrence. An e2e fixture cannot carry the unclosed paren through
 * javac, so the boundary is pinned here by direct static call. The
 * direction is fail-open (pre-fix behavior, a documented residual of
 * the masker, decline-safe direction), NOT a regression door: the
 * cells assert the shipped behavior so that if the masker ever learns
 * to tolerate unbalanced input, the change is a deliberate one.
 */
final class AnnotationMarkerPolicyTest {

  @Test
  void cdiBeanUnclosedArgumentStillAdmitsDocumentedLeak() {
    assertTrue(SourceMetadataScannerTextLayer13.cdiBean(
        "@Carrier(@ApplicationScoped"));
    assertTrue(SourceMetadataScannerTextLayer13.cdiBean(
        "@ApplicationScoped"));
  }

  @Test
  void hasInjectionAnnotationUnclosedArgumentStillAdmitsDocumentedLeak() {
    assertTrue(SourceMetadataScannerTextLayer13.hasInjectionAnnotation(
        "@Carrier(@Inject"));
    assertTrue(SourceMetadataScannerTextLayer13.hasInjectionAnnotation(
        "@Inject"));
  }

  /** The masked policy itself: VALUE occurrences decline, direct ones admit. */
  @Test
  void valueOccurrencesDeclineDirectOnesAdmit() {
    assertFalse(SourceMetadataScannerTextLayer13.cdiBean(
        "@Carrier(@ApplicationScoped)"));
    assertTrue(SourceMetadataScannerTextLayer13.cdiBean(
        "@ApplicationScoped(\"arg\")"));
    assertFalse(SourceMetadataScannerTextLayer13.hasInjectionAnnotation(
        "@Carrier(@Inject)"));
    assertTrue(SourceMetadataScannerTextLayer13.hasInjectionAnnotation(
        "@Inject @Named(\"x\")"));
  }

  // ------------------------------------------------------------------
  // CodeRabbit round 1 on PR #252 (discussion_r4901749612): the shared
  // masker's annotation-NAME pattern is ASCII-only and admits no `$`
  // (TextLayer07:152-153 post-GREEN), so a legal JLS 3.8 Unicode-named or $-named
  // CARRIER slips past the mask and the nested VALUE keeps firing the
  // marker checks — the E-add-1/2 blindness surviving the fix for
  // exotic-but-legal names. LITERAL Unicode characters are required in
  // every fixture: a raw six-character \\u03a9 escape TEXT would spell a
  // name starting with a backslash that NEITHER pattern matches and
  // pin nothing (PLAN-250 section 9.2's load-bearing encoding note).
  // ------------------------------------------------------------------

  /** RED: a Unicode-named carrier's scope VALUE must not count. */
  @Test
  void unicodeCarrierScopeValueDeclines() {
    assertFalse(SourceMetadataScannerTextLayer13.cdiBean(
        "@Ωx250m(@ApplicationScoped)"),
        "the mask must recognize the Unicode annotation NAME (JLS 3.8) "
            + "and blank its argument interior");
  }

  /** RED: a `$`-named carrier's Named VALUE must not count. */
  @Test
  void dollarCarrierNamedValueDeclines() {
    assertFalse(SourceMetadataScannerTextLayer13.cdiBean(
        "@W$x250m(@Named)"),
        "$ is a legal Java identifier start/continuation (JLS 3.8) "
            + "— the mask applies to it equally");
  }

  /** RED: a Unicode-named carrier's Inject VALUE must not mark injection. */
  @Test
  void unicodeCarrierInjectValueDeclines() {
    assertFalse(SourceMetadataScannerTextLayer13.hasInjectionAnnotation(
        "@Ωx250m(@Inject)"));
  }

  /**
   * Control: a DIRECT Unicode-named annotation is not itself a CDI
   * scope (the marker names are the fixed ASCII framework set), so
   * this stays FALSE on both sides of the fix.
   */
  @Test
  void directUnicodeNameIsNotAScope() {
    assertFalse(SourceMetadataScannerTextLayer13.cdiBean("@Ωx250m"));
  }

  /**
   * Plan section 9.2's WHITESPACE VARIANT (impl-review round 1, finding
   * 1 — the round-1 finding-5 cell as a CLOSED, discriminating pin):
   * a newline between the Unicode carrier NAME and its paren. The
   * masker's post-match whitespace skip (TextLayer07:157-159
   * post-GREEN) must run for the widened name class too — the OLD
   * pattern leaked this shape (the reviewer's differential: old leaks,
   * new masks), and the UNCLOSed leak pin below cannot discriminate it.
   */
  @Test
  void unicodeCarrierWhitespaceParenScopeValueDeclines() {
    assertFalse(SourceMetadataScannerTextLayer13.cdiBean(
        "@Ωx250m\n(@ApplicationScoped)"));
  }

  /**
   * The unclosed-argument leak pin EXTENDED to the widened name class:
   * the masker's malformed-annotation skip (closing < 0 → continue,
   * TextLayer07) is name-independent, so an UNCLOSED Unicode carrier
   * still admits post-fix — pre-fix behavior, documented residual,
   * decline-safe direction. The whitespace between name and paren is
   * INTENTIONAL (the masker's post-match whitespace skip,
   * TextLayer07:157-159 (pre-GREEN :141-143)).
   */
  @Test
  void unicodeCarrierUnclosedArgumentStillAdmitsDocumentedLeak() {
    assertTrue(SourceMetadataScannerTextLayer13.cdiBean(
        "@Ωx250m (@ApplicationScoped"));
  }
}
