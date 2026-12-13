package com.projectlightpath.analysis.java;

import java.util.List;
import java.util.Optional;

/**
 * Issue #243 item 1 + CodeRabbit round 1 (CR-4/CR-5): the
 * inherited-injection key domain and its point defenses — the
 * identity machinery shared by {@link InheritedInjectionScanning}'s
 * witness channel, the producer-evidence branch of the member gate,
 * and the witness lookup. PMD GodClass forced the extraction from
 * InheritedInjectionScanning (the channel class keeps the witness
 * walk and the suppression decision); every piece is
 * behavior-identical, placement documented per AGENTS.
 *
 * <p>THREE POINT DEFENSES (the adversarial-loop composition):
 * the type-member scope gate (a brace-depth comparison against the
 * innermost owning type's body — local-variable declarations,
 * unextracted-sibling members, and anonymous-body members decline),
 * the masked-vs-raw anchor probe (a literal or text-block interior
 * anchor is blanked by the F1 chain — string-spelled phantoms
 * decline), and the static/final boundary window (modifiers may
 * precede the annotations, JLS 8.3; the window never reads behind
 * a boundary-anchored offset). Single-sourced in
 * {@link #witnessPointDefensesDecline}.
 *
 * <p>THE IDENTITY KEY DOMAIN ({@link #initializerMemberKey}):
 * {@code name \u0000 PARAM-DOMAIN \u0000 VISIBILITY-TOKEN} — the
 * canonical correlation (prefixed by the \u0001 domain tag: a
 * canonical key never equals a text key — suppression requires
 * BOTH sides correlated; a one-side abstention keeps the fact, the
 * documented narrowed POSSIBLE residual) or the text spellings;
 * the visibility token mirrors ArC's MethodOverrideKey (private →
 * never overridden; public/protected share the empty token;
 * package-private is same-package-claimable).
 */
final class InheritedInjectionKeys {

  /**
   * True when the point fails ANY of the three witness-local
   * defenses — the type-member scope gate (the anchor-skip index:
   * a METHOD match anchored AT a boundary char gates at +1), the
   * masked-vs-raw literal-anchor probe, or the static/final
   * boundary window. SINGLE-SOURCED for three consumers (the
   * reviewer rounds' composition): the witness builder's member
   * collection, the producer-evidence branch of the member gate
   * (CodeRabbit round-1 CR-3: the branch must not admit a static
   * or phantom member the candidate arms would fabricate through
   * the #246 seam), and the witness LOOKUP (CR-6: a literal-twin
   * observation with the same member NAME as a real witnessed
   * field must not mint through the lookup).
   */
  static boolean witnessPointDefensesDecline(
      SourceMetadataScannerState.InjectionPoint point) {
    return !isTypeMemberPosition(point) || memberStaticOrFinal(point);
  }

  /**
   * The type-member scope gate at the anchor-skip index: a point
   * whose offset sits ON a real boundary char (a METHOD match
   * anchored at the previous member's ';' or the type body's '{')
   * gates one char past the anchor — the depth at the anchor is
   * outer-of-body for first-in-body methods. The gate reads the
   * LITERAL-MASKED source (the precedent callers' form, review
   * round-5 finding 1: a header comment containing '{' would stop
   * the RAW typeBodyOpening walk at the commented brace and wipe
   * the whole type's inherited facts — uniformly decline-direction,
   * but the masked pass removes the vector and matches the
   * precedent).
   */
  private static boolean isTypeMemberPosition(
      SourceMetadataScannerState.InjectionPoint point) {
    String source = point.file().source();
    int gateIndex = point.sourceOffset();
    if (gateIndex < source.length()
        && "{};".indexOf(source.charAt(gateIndex)) >= 0) {
      gateIndex++;
    }
    return SourceMetadataScannerTextLayer13.isTypeMemberScope(
        point.file(),
        SourceMetadataScannerFileExtracts.of(point.file()).literalMaskedSource(),
        gateIndex);
  }

  /**
   * True when the injection point's member carries the witness
   * filter's static (any kind) or final (fields only — ArC keeps
   * final initializer methods) modifier. The probe reads the
   * masked declaration window ({@link #maskedDeclarationWindow})
   * through the shared hasModifier (word-boundary — a field NAMED
   * {@code staticField} is not {@code static}). NEVER consults the
   * INJECT_FIELD regex's groups (the #246 item C defect surface —
   * reply-with-issue-link scope, not fixed here).
   */
  private static boolean memberStaticOrFinal(
      SourceMetadataScannerState.InjectionPoint point) {
    String declaration = maskedDeclarationWindow(point);
    if (declaration == null || declaration.isEmpty()) {
      // NULL = the literal-anchor decline; EMPTY = a malformed
      // window — both fail-closed, decline-safe, NEVER fail-open
      // (review round-1 finding 2).
      return true;
    }
    if (SourceMetadataScanner.hasModifier(declaration, "static")) {
      return true;
    }
    return "field".equals(point.kind())
        && SourceMetadataScanner.hasModifier(declaration, "final");
  }

  /**
   * The point's DECLARATION WINDOW over the F1-MASKED whole-file
   * source, shared by the static/final defense and the visibility
   * token (the CodeRabbit CR-4 key domain). Returns NULL when the
   * masked-vs-raw ANCHOR probe declines (a point minted inside a
   * literal or comment — its anchor char is blanked by the chain; a
   * REAL declaration's anchor is structural code, identical across
   * the mask — review round-2 finding 1; on malformed source an
   * unterminated literal swallowing a later real declaration
   * declines a real member, the documented fail-closed direction),
   * an EMPTY string for a malformed window (no terminator after the
   * anchor), else the window text: from the previous
   * {@code ;\{\}} boundary (modifiers may PRECEDE the annotations,
   * JLS 8.3 — the matchers anchor AT the '@' / a leading
   * {@code [;\{\}\n]} token; a boundary-anchored offset gates one
   * char past the anchor — the text BEHIND it is the PREVIOUS
   * member, never this one's header), up to the first '{' or ';'
   * strictly after the offset (an array-initializer truncation
   * still contains the header's modifiers). The masking is
   * canonical (comments FIRST, then literals, then annotation
   * arguments) so a two-literal or commented shape can fake neither
   * a modifier token nor a boundary.
   */
  private static String maskedDeclarationWindow(
      SourceMetadataScannerState.InjectionPoint point) {
    String raw = point.file().source();
    String masked = SourceMetadataScanner.maskAnnotationArguments(
        SourceMetadataScanner.maskStringLiterals(
            SourceMetadataScanner.stripComments(raw)));
    if (masked.charAt(point.sourceOffset()) != raw.charAt(point.sourceOffset())) {
      return null;
    }
    int start = point.sourceOffset();
    if (start < masked.length() && "{};".indexOf(masked.charAt(start)) >= 0) {
      start++;
    } else {
      while (start > 0 && "{};".indexOf(masked.charAt(start - 1)) < 0) {
        start--;
      }
    }
    int end = -1;
    for (int i = point.sourceOffset() + 1; i < masked.length(); i++) {
      char character = masked.charAt(i);
      if (character == '{' || character == ';') {
        end = i;
        break;
      }
    }
    if (end < start || end <= point.sourceOffset()) {
      return "";
    }
    return masked.substring(start, end);
  }

  /**
   * The initializer member key in the IDENTITY domain (CodeRabbit
   * round-1 CR-4/CR-5): {@code name \u0000 PARAM-DOMAIN \u0000
   * VISIBILITY-TOKEN}. PARAM-DOMAIN is the CANONICAL correlation
   * (the correlated member's parameter types, prefixed by the
   * \u0001 domain tag — a canonical key never equals a text key, the
   * K125 discipline: suppression requires BOTH sides correlated; a
   * one-side abstention keeps the fact, the documented narrowed
   * POSSIBLE residual) when the member correlates, else the TEXT
   * spellings. VISIBILITY-TOKEN mirrors ArC's MethodOverrideKey
   * (the getAllInjectionPoints receipt).
   */
  static String initializerMemberKey(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String ownerType,
      String member,
      List<SourceMetadataScannerState.Parameter> textParameters,
      String visibilityToken) {
    StringBuilder key = new StringBuilder(member).append('\u0000');
    String canonicalDomain =
        correlatedParameterDomain(scanner, file, ownerType, member, textParameters.size());
    if (canonicalDomain != null) {
      key.append('\u0001').append(canonicalDomain);
    } else {
      for (SourceMetadataScannerState.Parameter parameter : textParameters) {
        key.append(parameter.type().replaceAll("\\s+", "")).append(',');
      }
    }
    return key.append('\u0000').append(visibilityToken).toString();
  }

  /**
   * The canonical parameter domain of the correlated member — the
   * index's resolved parameter types (identity, not spelling:
   * {@code java.lang.String} and {@code String} render one domain;
   * same-simple-name types from different packages render two), or
   * null when the member does not correlate (the text fallback).
   */
  private static String correlatedParameterDomain(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String ownerType,
      String member,
      int arity) {
    if (!JavacSourceSymbolIndex.enabled()) {
      return null;
    }
    SourceMetadataScannerState.MethodInfo located =
        ownerMethodOrNull(scanner, file, ownerType, member, arity);
    if (located == null) {
      return null;
    }
    Optional<JavacSourceSymbolIndex.MemberInfo> correlated =
        JavacMemberCorrelation.of(scanner)
            .correlatedMethod(file, ownerType, located)
            .memberOptional();
    if (correlated.isEmpty()) {
      return null;
    }
    StringBuilder domain = new StringBuilder();
    for (String parameter : correlated.orElseThrow().parameterTypes()) {
      domain.append(parameter.replaceAll("\\s+", "")).append(',');
    }
    return domain.toString();
  }

  /**
   * Locates the owner's MethodInfo — owner + name + parameter
   * count. Overloads of the same owner and name with the SAME
   * arity cannot be distinguished without the correlation; a null
   * return keeps the TEXT domain.
   */
  private static SourceMetadataScannerState.MethodInfo ownerMethodOrNull(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String ownerType,
      String member,
      int arity) {
    for (SourceMetadataScannerState.MethodInfo candidate
        : SourceMetadataScanner.methods(file)) {
      if (candidate.name().equals(member)
          && SourceMetadataScanner.parameters(file, candidate.parameters()).size() == arity
          && scanner.typeContaining(
                  file, SourceMetadataScanner.declarationStart(file, candidate.start()))
              .equals(ownerType)) {
        return candidate;
      }
    }
    return null;
  }

  /**
   * The point-side visibility token — read from the SAME masked
   * declaration window the static/final defense uses (one window
   * computation, both consumers). Unreachable for declined points
   * (the defenses run first); a null/empty window defensively
   * renders "package" (the strictest claimable token).
   */
  static String pointVisibilityToken(
      SourceMetadataScannerState.InjectionPoint point) {
    String window = maskedDeclarationWindow(point);
    if (window == null || window.isEmpty()) {
      return "package";
    }
    return visibilityTokenOf(window);
  }

  /** The child-side visibility token — from the method's own annotation block. */
  static String methodVisibilityToken(String annotationBlock) {
    return visibilityTokenOf(annotationBlock);
  }

  private static String visibilityTokenOf(String declaration) {
    if (SourceMetadataScanner.hasModifier(declaration, "private")) {
      return "private";
    }
    if (SourceMetadataScanner.hasModifier(declaration, "public")
        || SourceMetadataScanner.hasModifier(declaration, "protected")) {
      return "";
    }
    return "package";
  }

  /** The visibility token of a built key — the suffix after the last NUL. */
  static String tokenOfKey(String key) {
    int delimiter = key.lastIndexOf('\u0000');
    return delimiter < 0 ? "" : key.substring(delimiter + 1);
  }

  /** The identity part of a built key — everything before the visibility token. */
  static String identityOfKey(String key) {
    int delimiter = key.lastIndexOf('\u0000');
    return delimiter < 0 ? key : key.substring(0, delimiter);
  }

  /** True when both owner names share a package prefix ("" for the default package). */
  static boolean samePackagePrefix(String ownerA, String ownerB) {
    return packagePrefixOf(ownerA).equals(packagePrefixOf(ownerB));
  }

  private static String packagePrefixOf(String ownerType) {
    int lastDot = ownerType.lastIndexOf('.');
    return lastDot < 0 ? "" : ownerType.substring(0, lastDot);
  }

  private InheritedInjectionKeys() {}
}
