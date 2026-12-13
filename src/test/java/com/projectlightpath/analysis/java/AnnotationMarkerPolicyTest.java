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

  // ------------------------------------------------------------------
  // CodeRabbit round 2 on PR #252 (whitespace in qualified annotation
  // names): `@ demo . Carrier(@Scope)` COMPILES (own probe under the
  // pinned Temurin 17.0.21.1; JLS 3.5 token separation + JLS 6.5
  // qualified-name joins) but the masker's pattern matches only up to
  // the first whitespace — the paren scan then sees `.`/`Carrier`, not
  // `(`, the mask loop continues, and the argument interior survives:
  // the E-add-1/2 value-blindness for ws-qualified carriers. The fix
  // widens the ONE shared pattern with `@\s*` and a BOUNDED
  // dot-join group ({0,64} — the plan-review round-1 probe: the
  // unbounded group StackOverflowErrors java.util.regex at ~8k joins
  // on reachable hostile input; ~6 Loop.match frames per iteration).
  // ------------------------------------------------------------------

  /** RED: whitespace after the @ and around the dots must not defeat the mask. */
  @Test
  void wsQualifiedCarrierScopeValueDeclines() {
    assertFalse(SourceMetadataScannerTextLayer13.cdiBean(
        "@ demo . Carrier250x(@ApplicationScoped)"));
  }

  /** RED: the whitespace-on-the-token-side-of-the-dot variant. */
  @Test
  void wsQualifiedCarrierNamedValueDeclines() {
    assertFalse(SourceMetadataScannerTextLayer13.cdiBean(
        "@demo . Carrier250x(@Named)"));
  }

  /** RED: the injection-marker twin of the same shape. */
  @Test
  void wsQualifiedCarrierInjectValueDeclines() {
    assertFalse(SourceMetadataScannerTextLayer13.hasInjectionAnnotation(
        "@ demo . Carrier250x(@Inject)"));
  }

  /**
   * The unclosed-argument leak pin, ws-qualified variant: the
   * malformed-annotation skip is untouched by the widening and STAYS
   * OPEN (pre-fix behavior, decline-safe direction, both worlds).
   */
  @Test
  void wsQualifiedCarrierUnclosedArgumentStillAdmitsDocumentedLeak() {
    assertTrue(SourceMetadataScannerTextLayer13.cdiBean(
        "@ demo . Carrier250x(@ApplicationScoped"));
  }

  /** Builds `@ seg0 . b . b ... . last` with the given ws-join count. */
  private static String wsJoinedName(int joins) {
    StringBuilder name = new StringBuilder("@ a");
    for (int index = 0; index < joins; index++) {
      name.append(" . ");
      name.append(index == joins - 1 ? "last" : "b");
    }
    return name.toString();
  }

  /**
   * BOUND-REGRESSION, the upper edge (plan section 10.2, round-2
   * finding 2): 64 ws-joins (65 segments) fully consume the name and
   * the interior MASKS — cdiBean declines. RED today (the current
   * pattern has no ws-join support at all, so nothing masks).
   */
  @Test
  void bound64WsJoinsMaskTheScopeValue() {
    assertFalse(SourceMetadataScannerTextLayer13.cdiBean(
        wsJoinedName(64) + "(@ApplicationScoped)"));
  }

  /**
   * BOUND-REGRESSION, the decline edge: 65 ws-joins stop mid-name (the
   * {0,64} group is exhausted), the paren scan sees the 65th join's
   * dot, NOTHING masks, and the VALUE stays visible — the
   * decline-direction boundary, GREEN both worlds (the current pattern
   * has no ws-join support either).
   */
  @Test
  void bound65WsJoinsDeclineNoMask() {
    assertTrue(SourceMetadataScannerTextLayer13.cdiBean(
        wsJoinedName(65) + "(@ApplicationScoped)"));
  }

  /**
   * SOE-REGRESSION pin: a hostile ~9,000-ws-join shape (~16 KB)
   * COMPLETES under the shipped helper with no exception (and admits —
   * the unmasked value stays visible, fail-open decline). GREEN both
   * worlds: the current single-star pattern is SOE-immune at every
   * size, and the {0,64} bound keeps the widened group so; if a future
   * change removes the bound, java.util.regex StackOverflowErrors and
   * this cell ERRORS (plan-review rounds 1-2 probes).
   */
  @Test
  void hostile9kWsJoinsCompleteWithoutStackOverflow() {
    assertTrue(SourceMetadataScannerTextLayer13.cdiBean(
        wsJoinedName(9_000) + "(@ApplicationScoped)"));
  }
}
