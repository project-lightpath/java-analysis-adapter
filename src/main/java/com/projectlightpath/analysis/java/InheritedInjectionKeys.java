package com.projectlightpath.analysis.java;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Issue #243 item 1 + CodeRabbit round 1 (CR-4/CR-5): the
 * inherited-injection key domain, its point defenses, and the
 * per-child claim decision — the machinery shared by
 * {@link InheritedInjectionScanning}'s witness channel, the
 * producer-evidence branch of the member gate, and the witness
 * lookup. The two PMD-forced extractions (complexity then GodClass)
 * moved everything but the witness map assembly, the base
 * eligibility walk, and the lookup itself here; every piece is
 * behavior-identical, placement documented per AGENTS.
 *
 * <p>PMD GodClass receipt (suppressed at class level, the
 * JavacSourceSymbolIndex suppression precedent): the metric reads
 * WMC=78 / TCC=0% — the TCC term is the STATELESS-UTILITY artifact
 * (every method is a pure static function; there is no shared field
 * state for method pairs to cohere around), and the WMC term counts
 * the branch inventory of a deliberately complete defense/key
 * domain (three point defenses, an identity key builder, the
 * visibility tokens, the claim decision — five rounds of
 * adversarial-review findings assembled here). Splitting the domain
 * across further files would fragment a single cohesive key-domain
 * contract that three consumers share; the K-series receipts pin
 * every behavior.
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
 * package-private is claimed only by same-package children with a PROVEN
 * canonical identity — the ArC package-scoping conjunct AND the proof
 * requirement together (K164)).
 */
@SuppressWarnings("PMD.GodClass")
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
      int sourceOffset,
      List<SourceMetadataScannerState.Parameter> textParameters,
      String visibilityToken) {
    StringBuilder key = new StringBuilder(member).append('\u0000');
    String canonicalDomain =
        correlatedParameterDomain(scanner, file, ownerType, member, sourceOffset,
            textParameters.size());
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
      int sourceOffset,
      int arity) {
    if (!JavacSourceSymbolIndex.enabled()) {
      return null;
    }
    SourceMetadataScannerState.MethodInfo located =
        ownerMethodOrNull(scanner, file, ownerType, member, sourceOffset, arity);
    if (located == null) {
      return null;
    }
    Optional<JavacSourceSymbolIndex.MemberInfo> correlated =
        JavacMemberCorrelation.of(scanner)
            .correlatedMethod(file, ownerType, located)
            .memberOptional();
    return correlated
        .map(JavacSourceSymbolIndex.MemberInfo::parameterTypes)
        .map(types -> types.stream()
            .map(type -> type.replaceAll("\\s+", ""))
            .collect(java.util.stream.Collectors.joining(",", "", ",")))
        .orElse(null);
  }

  /**
   * Locates the owner's MethodInfo by owner + name + the
   * OFFSET containment (the K162 fix: the point's own declaration
   * window disambiguates same-name overloads); a null return keeps
   * the TEXT domain.
   */
  private static SourceMetadataScannerState.MethodInfo ownerMethodOrNull(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String ownerType,
      String member,
      int sourceOffset,
      int arity) {
    for (SourceMetadataScannerState.MethodInfo candidate
        : SourceMetadataScanner.methods(file)) {
      if (candidate.name().equals(member)
          && sourceOffset >= candidate.start()
          && sourceOffset < candidate.end()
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

  /**
   * True when the key's identity section carries the
   * \u0001 CANONICAL domain tag — the correlation proved the
   * parameter identity (K125 discipline). POSITIONAL, not
   * containment (the CR-delta review's finding 3): the canonical
   * form is {@code name\u0000\u0001domain} — the tag is the char
   * immediately after the FIRST NUL delimiter. A mere containment
   * check (\u0001 anywhere) would let two identically
   * comment-corrupted TEXT identities (a comment legally
   * containing \u0001 in the raw parameter text — the K153c
   * certified corruption channel) pass as proved.
   */
  private static boolean identityProved(String identity) {
    int delimiter = identity.indexOf('\u0000');
    return delimiter >= 0 && identity.length() > delimiter + 1
        && identity.charAt(delimiter + 1) == '\u0001';
  }

  /** True when both owner names share a package prefix ("" for the default package). */
  static boolean samePackagePrefix(String ownerA, String ownerB) {
    return packagePrefixOf(ownerA).equals(packagePrefixOf(ownerB));
  }

  private static String packagePrefixOf(String ownerType) {
    int lastDot = ownerType.lastIndexOf('.');
    return lastDot < 0 ? "" : ownerType.substring(0, lastDot);
  }

  // ------------------------------------------------------------------
  // The member-key collection and the per-child claim (moved from the
  // channel class by the second PMD-forced extraction — the channel
  // keeps the witness map assembly, the base eligibility, and the
  // lookup).
  // ------------------------------------------------------------------

  /**
   * The member-key collection pass (step 1 of the witness builder) —
   * field and method points only, the shared
   * {@link #witnessPointDefensesDecline} defenses applied (the scope
   * gate, the literal-anchor probe, and the static/final window —
   * the five adversarial-review rounds' composition), keys computed
   * by kind.
   */
  static Map<String, Set<String>> memberKeysByOwner(
      SourceMetadataScanner scanner,
      List<SourceMetadataScannerState.InjectionPoint> injectionPoints) {
    Map<String, Set<String>> membersByOwner = new HashMap<>();
    for (SourceMetadataScannerState.InjectionPoint point : injectionPoints) {
      String kind = point.kind();
      if (!"field".equals(kind) && !"method".equals(kind)) {
        continue;
      }
      if (witnessPointDefensesDecline(point)) {
        continue;
      }
      String key = "field".equals(kind)
          ? point.member()
          : initializerMemberKey(
              scanner, point.file(), point.ownerType(), point.member(),
              point.sourceOffset(), point.parameters(),
              pointVisibilityToken(point));
      membersByOwner.computeIfAbsent(point.ownerType(), ignored -> new HashSet<>())
          .add(key);
    }
    return membersByOwner;
  }

  /**
   * The base method keys' name prefixes (before the NUL delimiter —
   * key equality implies name equality), the observer channel's
   * C-p1N pre-filter. A key with NO delimiter (impossible by
   * construction; kept for the mirror's fail-open discipline)
   * abandons the filter for that base entirely.
   */
  static Set<String> baseKeyNames(Set<String> keys) {
    Set<String> names = new HashSet<>();
    for (String key : keys) {
      int delimiter = key.indexOf('\u0000');
      if (delimiter < 0) {
        return null;
      }
      names.add(key.substring(0, delimiter));
    }
    return names;
  }

  /**
   * The base's method keys that one single-level extends-clause child
   * of the base does NOT itself claim in the initializer key
   * domain — the per-child contribution of the witness loop.
   * Returns NULL when the type is not a bean-evidence child of the
   * base (not extending it, same-named, or not bean evidence) —
   * contributes nothing; an EMPTY set means the child witnesses the
   * FIELDS but claims every base method key.
   */
  static Set<String> unclaimedMethodKeys(
      SourceMetadataScanner scanner,
      String baseTypeName,
      Set<String> promotedTypes,
      Set<String> baseMethodKeys,
      Set<String> baseNames,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo type,
      String typeName) {
    if (typeName.equals(baseTypeName)
        || !InheritedSuperclassResolution.extendedSuperclass(scanner, file, typeName)
            .map(baseTypeName::equals)
            .orElse(false)) {
      return null;
    }
    if (!(promotedTypes.contains(typeName)
        || FrameworkEntrypointScanning.isQuarkusBeanCandidateDeclared(
            scanner, file, typeName))) {
      return null;
    }
    Set<String> declared =
        declaredInitializerKeys(scanner, file, typeName, baseNames);
    Set<String> unclaimed = new HashSet<>();
    for (String baseKey : baseMethodKeys) {
      if (!claimedByChild(baseKey, declared, baseTypeName, typeName)) {
        unclaimed.add(baseKey);
      }
    }
    return unclaimed;
  }

  /**
   * The VISIBILITY-suppression decision for one base initializer
   * key (CodeRabbit CR-4 + the follow-up rounds; renderable as:
   * TEXT NEVER PROVES IDENTITY). A claim requires (1) token
   * compatibility mirroring ArC's MethodOverrideKey — a PRIVATE
   * base initializer is never overridden (its token matches no
   * claim rule), public/protected share the empty token,
   * package-private accepts empty- or package-token children —
   * AND (2) a PROVEN identity: BOTH keys carry the canonical
   * \u0001 domain tag. A shared owner package proves nothing for
   * TEXT identities (the follow-up: two files in one package can
   * import different types under one simple spelling — JLS 6.4.1
   * lets a single-type import obscure the same-package name), so
   * the text-text fallback NEVER claims: an un-proved identity
   * declines, the base initializer stays witnessed at POSSIBLE
   * (an extra fact — the decline-safe direction; the OPT-OUT
   * mode inherits this for the whole initializer channel — a
   * different channel from the K122b observer canary).
   *
   * <p>PACKAGE SCOPING (the CR-delta review's finding 2, K164): a
   * proven identity is necessary but not sufficient for the
   * PACKAGE-PRIVATE token — ArC's MethodOverrideKey scopes a
   * package-private base to SAME-PACKAGE claimants (the first-hand
   * receipt, PLAN-243 §1 item 1: "package-private package-scoped");
   * a cross-package public override never claims it even with a
   * canonical-identical signature. The empty-token (public or
   * protected) pair claims across packages — public/protected
   * methods are overridable from any package.
   */
  private static boolean claimedByChild(
      String baseKey, Set<String> declared, String baseTypeName, String childTypeName) {
    String baseToken = tokenOfKey(baseKey);
    String baseIdentity = identityOfKey(baseKey);
    if ("private".equals(baseToken) || !identityProved(baseIdentity)) {
      return false;
    }
    for (String childKey : declared) {
      String childIdentity = identityOfKey(childKey);
      if (!childIdentity.equals(baseIdentity) || !identityProved(childIdentity)) {
        continue;
      }
      String childToken = tokenOfKey(childKey);
      if (baseToken.isEmpty() && childToken.isEmpty()) {
        return true;
      }
      if ("package".equals(baseToken)
          && (childToken.isEmpty() || "package".equals(childToken))
          && samePackagePrefix(baseTypeName, childTypeName)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Every method key the type itself declares in the initializer
   * key domain — the IDENTITY domain (canonical correlation with
   * the \u0001 tag, text fallback) plus the VISIBILITY token — over
   * ALL declared methods (annotated or not, the ArC seenMethods
   * semantics), name-prefiltered by the base keys' names.
   */
  private static Set<String> declaredInitializerKeys(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String typeName,
      Set<String> baseNames) {
    return SourceMetadataScanner.methods(file).stream()
        .filter(method -> baseNames == null || baseNames.contains(method.name()))
        .filter(method -> scanner.typeContaining(
                file, SourceMetadataScanner.declarationStart(file, method.start()))
            .equals(typeName))
        .map(method -> initializerMemberKey(
            scanner, file, typeName, method.name(), method.start(),
            SourceMetadataScanner.parameters(file, method.parameters()),
            methodVisibilityToken(method.annotationBlock())))
        .collect(java.util.stream.Collectors.toSet());
  }

  private InheritedInjectionKeys() {}
}
