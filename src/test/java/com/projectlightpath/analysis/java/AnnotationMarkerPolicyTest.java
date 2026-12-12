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
}
