package com.projectlightpath.analysis.java;

import java.util.Set;

/**
 * #266 CR-6 (matrix row 22): the method/enclosing-type type-parameter
 * binding check for the offset-aware reference resolution. A type
 * parameter shadows the imports (JLS 6.3/8.1.2) —
 * {@code <HttpServletRequest> void doPost(HttpServletRequest ...)}
 * makes the parameter denote the TYPE VARIABLE, never the imported
 * interface, so the whole resolution must decline BEFORE both arms of
 * the composite resolver (the lexical arm and the offset-blind
 * fallback, which admits a single-type import unconditionally).
 *
 * <p>Split from {@code SourceMetadataScannerTextLayer21} for PMD's
 * GodClass threshold (the {@code InheritedSuperclassResolution}
 * precedent); behavior is identical to the inlined form. Unparseable
 * clauses abstain as bound — fail closed, the decline direction (the
 * #262 wildcard-resolution precedent). CONSTRUCTOR HOLE (impl-review
 * finding 5, a documented residual): constructors are invisible to the
 * method extraction (State:22-23 requires a return-type token), so a
 * site inside a type-parameterized CONSTRUCTOR
 * ({@code public <Message> Demo()}) finds no enclosing method and the
 * check declines to admit — the same fabrication class, bounded by the
 * landed rows (no SPI member is a constructor; the 3-arg consumers at
 * constructor sites are the reflection lanes) and ledgered in
 * RESOLUTION-266.
 */
final class JavacTypeParameterBinding {

  /**
   * True when the simple spelling is bound by the innermost enclosing
   * method's type-parameter clause, or by any enclosing type's clause
   * (class-level type parameters shadow imports exactly like method
   * ones — the JavacOverloadBijection:114-116 doctrine).
   */
  static boolean binds(
      String reference,
      SourceMetadataScannerState.SourceFile file,
      int siteOffset) {
    if (reference.indexOf('.') >= 0) {
      // Qualified spellings: the matrix row-23 uncompilable-input
      // residual (a type variable cannot prefix the canonical package
      // form).
      return false;
    }
    SourceMetadataScannerState.MethodInfo enclosing =
        innermostEnclosingMethod(file, siteOffset);
    if (enclosing == null) {
      return false;
    }
    JavacTypeParameterClause clause =
        JavacTypeParameterClause.parse(file, enclosing, enclosing.name());
    if (clause.abstain() || clause.names().contains(reference)) {
      return true;
    }
    Set<String> enclosingTypeParameters =
        SourceMetadataScannerTextLayer14.enclosingTypeParameterNames(file, enclosing);
    return enclosingTypeParameters == null
        || enclosingTypeParameters.contains(reference);
  }

  /**
   * The innermost method whose body contains the offset (the
   * {@code methodContains} precedent, TextLayer06:48). Selection rule
   * (CR2-3, PLAN-266 §6): the candidate with the GREATEST normalized
   * declarationStart — two methods containing the same offset are
   * lexically nested, so the innermost has the greatest start
   * (declarationStart only skips `}`/whitespace forward, never moving
   * a candidate past the offset; `MethodInfo.end()` is the
   * opening-brace position, so a header-span heuristic would pick a
   * SHORT-header OUTER method over the probed inner one). TIES are a
   * same-declaration double-match — decline-equivalent (the same
   * type-parameter clause answers the same binding question). Covers
   * every caller: the member selector's method.start(), the
   * reflection receivers/arguments, and the registrar call-site
   * offsets.
   */
  private static SourceMetadataScannerState.MethodInfo innermostEnclosingMethod(
      SourceMetadataScannerState.SourceFile file, int siteOffset) {
    SourceMetadataScannerState.MethodInfo enclosing = null;
    int enclosingStart = -1;
    for (SourceMetadataScannerState.MethodInfo method
        : SourceMetadataScanner.methods(file)) {
      if (!SourceMetadataScannerTextLayer06.methodContains(file, method, siteOffset)) {
        continue;
      }
      int start = SourceMetadataScanner.declarationStart(file, method.start());
      if (enclosing == null || start >= enclosingStart) {
        enclosing = method;
        enclosingStart = start;
      }
    }
    return enclosing;
  }

  private JavacTypeParameterBinding() {}
}
