package com.projectlightpath.analysis.java;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Issue #243 item 1 (C7vu-): the inherited-INJECTION witness channel
 * — the mirror of {@link InheritedObserverScanning}'s per-signature
 * witness (#238 item 1), applied to the injection member filter.
 * ArC 3.40.1 {@code Injection.forClassBean} recurses the superclass
 * chain ({@code getClassByName(beanArchiveIndex, superName)}, ONE
 * level of extends-clause resolution per
 * {@link InheritedSuperclassResolution}) and harvests the ancestor's
 * {@code @Inject} members into the SUBCLASS bean (first-hand receipt
 * in PLAN-243 §1 item 1): FIELDS per declaration with NO visibility
 * check (PRIVATE included) and NO cross-class dedup — static/final
 * fields are warned-and-ignored by ArC's own
 * {@code getAllInjectionPoints}; INITIALIZER METHODS deduped
 * bottom-up by a seenMethods set recorded over EVERY child method
 * (annotated or not — "injections are discovered bottom-up to easily
 * skip overriden methods"), performed top-down. A bean subclass
 * therefore witnesses its base's fields wholesale and its base's
 * initializers per-signature.
 *
 * <p>The base eligibility predicate mirrors the observer channel's
 * exactly ({@link #isEligibleInjectionBase}): a class that is VETOED
 * (its own bean evidence moot — the walk reads the index, the
 * child's forClassBean harvest does not consult the base's veto
 * either) or ABSTRACT ∧ bean-annotated. Concrete bean-annotated
 * bases never need the witness — the member gate admits their own
 * members through the candidate arm. The child bean-evidence kinds
 * mirror the observer witness's three (the auto-add-scope
 * promotions as ONE merged set here, plus the unified candidate
 * predicate); a non-candidate child (abstract, non-static member,
 * vetoed — K57/K50 discipline) witnesses nothing, and the map is
 * never consulted while being built (non-circularity, the K20 pin).
 */
final class InheritedInjectionScanning {

  /**
   * The WITNESSED inherited-injection member keys of eligible bases:
   * map base declaring type → the base's member keys witnessed by at
   * least one single-level bean-evidence subclass. Member key domains
   * are STRUCTURALLY DISJOINT: a FIELD's key is its bare NAME (field
   * names cannot contain NUL); an INITIALIZER's key is
   * {@code name('\u0000')joined normalized parameter type texts} —
   * ArC's MethodOverrideKey domain (name + parameter types) minus
   * the RETURN slot, because the point-side
   * {@code SourceMetadataScannerState.InjectionPoint} carries no
   * return type. Recorded residuals: (a) the over-match arm — a
   * same-name same-parameters different-RETURN child method
   * suppresses a base initializer ArC keeps (decline-direction,
   * never a fabrication); (b) the K116/K122-class text residual —
   * generic specialization keeps distinct keys under one erasure,
   * inherited from the text domain exactly as the observer channel
   * records it.
   *
   * <p>Static and final base members NEVER witness: the builder
   * probes each point's DECLARATION WINDOW over the F1-masked
   * whole-file source — from the previous ;{} boundary up to the
   * first terminator, reading BACK past the matcher's anchor so
   * modifiers BEFORE the annotations (JLS 8.3: static @Inject)
   * are read too — through the K135-disciplined shared hasModifier.
   * This is a WITNESS-LOCAL defense, NOT the #246 item C
   * INJECT_FIELD regex fix (the seam-wide static/final field
   * exclusion defect is #246 scope — the reply-with-issue-link
   * rule); it exists so the new witness arm cannot fabricate
   * through that pre-existing seam defect.
   */
  static Map<String, Set<String>> inheritedInjectionWitnesses(
      SourceMetadataScanner scanner,
      Set<String> promotedTypes,
      List<SourceMetadataScannerState.InjectionPoint> injectionPoints) {
    // 1. The injection member keys of EVERY owner (field and method
    // kinds only; constructor points never route the member filter).
    Map<String, Set<String>> membersByOwner =
        memberKeysByOwner(scanner, injectionPoints);
    // 2. Eligible bases only; witnessed keys per bean-evidence child.
    Map<String, Set<String>> result = new HashMap<>();
    for (SourceMetadataScannerState.SourceFile file : scanner.files()) {
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(file)) {
        String typeName = scanner.typeContaining(file, type.start());
        Set<String> members = membersByOwner.get(typeName);
        if (members == null || members.isEmpty()) {
          continue;
        }
        if (!isEligibleInjectionBase(scanner, file, type, typeName)) {
          continue;
        }
        Set<String> witnessed =
            witnessedByBeanChild(scanner, typeName, members, promotedTypes);
        if (!witnessed.isEmpty()) {
          // Same-named bases across files are UNION-MERGED (the
          // observer channel's rule — a put-overwrite would silently
          // narrow the pre-existing over-approximation).
          result.merge(typeName, witnessed, (a, b) -> {
            Set<String> union = new HashSet<>(a);
            union.addAll(b);
            return union;
          });
        }
      }
    }
    return Map.copyOf(result);
  }

  /**
   * The member-key collection pass (step 1 of the witness builder) —
   * field and method points only, static/final members excluded by
   * the declaration-window defense, keys computed by kind. PMD
   * CognitiveComplexity forced the extraction; behavior-identical.
   */
  private static Map<String, Set<String>> memberKeysByOwner(
      SourceMetadataScanner scanner,
      List<SourceMetadataScannerState.InjectionPoint> injectionPoints) {
    Map<String, Set<String>> membersByOwner = new HashMap<>();
    for (SourceMetadataScannerState.InjectionPoint point : injectionPoints) {
      String kind = point.kind();
      if (!"field".equals(kind) && !"method".equals(kind)) {
        continue;
      }
      // Review round-3 finding 1 + round-4 finding 1: the witness
      // admits TYPE MEMBERS only, for BOTH kinds. FIELDS: a legal
      // `@Inject Helper local;` local inside a base method body
      // matches INJECT_FIELD (real-code anchor, no modifiers) and
      // would ride the wholesale field witness. METHODS: the
      // round-3 "methods() cannot mint a local" exemption was
      // under-broad — methods() has NO scope filter, so
      // (a) an UNEXTRACTED sibling type's method (an unclosed
      // brace drops the TYPE but not the method) mints under the
      // containing-empty owner fallback as file.typeName() — the
      // eligible BASE's name; (b) an anonymous-body method mints
      // under the "unknown" sentinel. The gate index skips ONE
      // anchor char when the offset sits on a real boundary: the
      // METHOD match anchors AT the type body's '{' for
      // first-in-body methods, whose brace depth AT the anchor is
      // outer-of-body (a naive offset gate would false-decline
      // them — the round-4 fix-direction note).
      if (witnessPointDefensesDecline(point)) {
        continue;
      }
      if (memberStaticOrFinal(point)) {
        continue;
      }
      String key = "field".equals(kind)
          ? point.member()
          : initializerMemberKey(scanner, point.file(), point.ownerType(),
              point.member(), point.parameters(), pointVisibilityToken(point));
      membersByOwner.computeIfAbsent(point.ownerType(), ignored -> new HashSet<>())
          .add(key);
    }
    return membersByOwner;
  }

  /**
   * True when the injection point's member carries the witness
   * filter's static (any kind) or final (fields only — ArC keeps
   * final initializer methods) modifier. The probe reads a
   * DECLARATION WINDOW over the F1-MASKED whole-file source
   * (length-preserving, offset-aligned): from the PREVIOUS
   * {@code ;\{\}} boundary of the point's offset (modifiers may
   * PRECEDE the annotations, JLS 8.3 — {@code static @Inject} — and
   * both matchers anchor AT the {@code @} / at a leading
   * {@code [;\{\}\n]} token, so the window must read BACK past the
   * anchor; review round-1 findings 1-2) up to the first
   * {@code {} or ;} strictly after the offset (an array-initializer
   * truncation still contains the modifiers, which precede the
   * {@code =}). When the offset sits ON a real boundary char — a
   * METHOD match anchored at {@code ;} or a brace — the window
   * NEVER extends behind the anchor: the text behind it is the
   * PREVIOUS member's header, and reading it would fabricate a
   * decline from the neighbor's modifiers. The masking order is
   * canonical (comments FIRST,
   * then literals, then annotation arguments) so a two-literal or
   * commented shape cannot fake a modifier token or a boundary, and
   * matching goes through the shared hasModifier (word-boundary — a
   * field NAMED {@code staticField} is not {@code static}). A
   * malformed or EMPTY window (no terminator after the anchor)
   * declines the witness — fail-closed, decline-safe, NEVER
   * fail-open. NEVER consults the INJECT_FIELD regex's groups (the
   * #246 item C defect surface — reply-with-issue-link scope, not
   * fixed here).
   */
  private static boolean memberStaticOrFinal(
      SourceMetadataScannerState.InjectionPoint point) {
    String declaration = maskedDeclarationWindow(point);
    if (declaration == null || declaration.isEmpty()) {
      // NULL = the literal-anchor decline (the R2 finding-1 probe,
      // see maskedDeclarationWindow); EMPTY = a malformed window
      // (no terminator after the anchor) — both fail-closed,
      // decline-safe, NEVER fail-open (review round-1 finding 2).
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
   * anchor — fail-closed, review round-1 finding 2), else the
   * window text: from the previous {@code ;\{\}} boundary (modifiers
   * may PRECEDE the annotations, JLS 8.3 — the matchers anchor AT
   * the '@' / a leading {@code [;\{\}\n]} token; a boundary-anchored
   * offset gates one char past the anchor — the text BEHIND it is
   * the PREVIOUS member, never this one's header: the K152 rerun
   * caught finalInit reading staticBeforeAnnotations' 'static'), up
   * to the first '{' or ';' strictly after the offset (an
   * array-initializer truncation still contains the header's
   * modifiers, which precede the '='). The masking is canonical
   * (comments FIRST, then literals, then annotation arguments) so a
   * two-literal or commented shape can fake neither a modifier token
   * nor a boundary. NEVER consults the INJECT_FIELD regex's groups
   * (the #246 item C defect surface — reply-with-issue-link scope).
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
   * The base-eligibility predicate, byte-identical in shape to the
   * observer channel's {@code isAbstractObservesBeanBase}: (class ∧
   * vetoed) ∨ (class ∧ abstract ∧ cdi-bean-declared). A record
   * cannot be extended; interfaces and enums cannot be superclasses.
   */
  private static boolean isEligibleInjectionBase(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo type,
      String typeName) {
    if (!"class".equals(type.kind())) {
      return false;
    }
    if (ArcVetoScanning.isArcVetoed(scanner, file, typeName)) {
      return true;
    }
    return SourceMetadataScanner.hasModifier(
            scanner.typeAnnotationBlock(file, type.start()), "abstract")
        && FrameworkEntrypointScanning.cdiBeanDeclared(scanner, file, typeName);
  }

  /**
   * The base's member keys WITNESSED by a selected type whose
   * extends-clause first name resolves to the base (ONE level,
   * {@link InheritedSuperclassResolution}) and that is bean-evidence
   * (the merged auto-add-scope promotions — ConsumeEvent ∪
   * scheduler, the {@code promotionsFor} set — or the unified Arc
   * bean-candidate predicate). DOCUMENTED RESIDUAL (review round-1
   * finding 4, decline-direction): an @Path-annotated child — real
   * bean by the member gate's K121 arm — is NOT in this evidence
   * enumeration, mirroring the OBSERVER channel's own enumeration
   * exactly (the stated mirror invariant); such a child's base
   * members stay declined: a lost fact, never a fabrication.
   * Fields witness WHOLESALE when any
   * bean-evidence child exists (ArC dedups no field); a base
   * INITIALIZER key survives per bean child that does not declare
   * the same name+parameters key — the child's declared-key set is
   * computed over EVERY method the type declares (annotated or not:
   * ArC's seenMethods-equivalent bottom-up dedup records unannotated
   * overrides too, so an un-annotated child override suppresses the
   * base initializer with NOTHING replacing it — the K150 receipt
   * shape). The map being built is never consulted here
   * (non-circularity, K20).
   */
  private static Set<String> witnessedByBeanChild(
      SourceMetadataScanner scanner,
      String baseTypeName,
      Set<String> baseMembers,
      Set<String> promotedTypes) {
    Set<String> baseFieldKeys = new HashSet<>();
    Set<String> baseMethodKeys = new HashSet<>();
    for (String key : baseMembers) {
      if (key.indexOf('\u0000') >= 0) {
        baseMethodKeys.add(key);
      } else {
        baseFieldKeys.add(key);
      }
    }
    Set<String> baseNames = baseKeyNames(baseMethodKeys);
    Set<String> witnessedMethodKeys = new HashSet<>();
    boolean fieldWitness = false;
    for (SourceMetadataScannerState.SourceFile file : scanner.files()) {
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(file)) {
        String typeName = scanner.typeContaining(file, type.start());
        Set<String> unclaimed =
            unclaimedMethodKeys(scanner, baseTypeName, promotedTypes,
                baseMethodKeys, baseNames, file, type, typeName);
        if (unclaimed == null) {
          continue;
        }
        fieldWitness = true;
        witnessedMethodKeys.addAll(unclaimed);
      }
    }
    Set<String> witnessed = new HashSet<>(witnessedMethodKeys);
    if (fieldWitness) {
      witnessed.addAll(baseFieldKeys);
    }
    return Set.copyOf(witnessed);
  }

  /**
   * The base's method keys that one single-level extends-clause child
   * of the base does NOT itself declare in the initializer key
   * domain — the per-child contribution of the witness loop (PMD
   * CognitiveComplexity forced the extraction; behavior-identical).
   * Returns NULL when the type is not a bean-evidence child of the
   * base (not extending it, same-named, or not bean evidence) —
   * contributes nothing; an EMPTY set means the child witnesses the
   * FIELDS but claims every base method key.
   */
  private static Set<String> unclaimedMethodKeys(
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
   * key (CodeRabbit CR-4, the ArC MethodOverrideKey receipt;
   * PMD-forced extraction — behavior-identical): a PRIVATE base
   * initializer is NEVER overridden (its token matches no claim
   * rule — a private child namesake's "private" token claims
   * nothing and an accessible child does not claim it either); a
   * public/protected base key (the shared empty token) is claimed
   * only by an empty-token child with the SAME IDENTITY; a
   * package-private base key additionally requires the owners'
   * package prefixes to match.
   */
  private static boolean claimedByChild(
      String baseKey, Set<String> declared, String baseTypeName, String childTypeName) {
    String baseToken = tokenOfKey(baseKey);
    String baseIdentity = identityOfKey(baseKey);
    for (String childKey : declared) {
      if (!identityOfKey(childKey).equals(baseIdentity)) {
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
   * The base method keys' name prefixes (before the NUL delimiter —
   * key equality implies name equality), the observer channel's
   * C-p1N pre-filter. A key with NO delimiter (impossible by
   * construction; kept for the mirror's fail-open discipline)
   * abandons the filter for that base entirely.
   */
  private static Set<String> baseKeyNames(Set<String> keys) {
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
    Set<String> declared = new HashSet<>();
    for (SourceMetadataScannerState.MethodInfo method
        : SourceMetadataScanner.methods(file)) {
      if (baseNames != null && !baseNames.contains(method.name())) {
        continue;
      }
      if (!scanner.typeContaining(
              file, SourceMetadataScanner.declarationStart(file, method.start()))
          .equals(typeName)) {
        continue;
      }
      declared.add(initializerMemberKey(
          scanner, file, typeName, method.name(),
          SourceMetadataScanner.parameters(file, method.parameters()),
          methodVisibilityToken(method.annotationBlock())));
    }
    return declared;
  }

  /**
   * The initializer member key in the IDENTITY domain (CodeRabbit
   * round-1 CR-4/CR-5): {@code name \u0000 PARAM-DOMAIN \u0000
   * VISIBILITY-TOKEN}. PARAM-DOMAIN is the CANONICAL correlation
   * (the correlated member's parameter types, prefixed by the
   * \u0001 domain tag — a canonical key never equals a text key, the
   * K125 discipline: suppression requires BOTH sides correlated;
   * a one-side abstention keeps the fact, the documented narrowed
   * POSSIBLE residual) when the member correlates, else the TEXT
   * spellings. VISIBILITY-TOKEN mirrors ArC's MethodOverrideKey
   * (the getAllInjectionPoints receipt): private → "private"
   * (NEVER overridden — the suppression rule treats a private base
   * key as unclaimable), public ∨ protected → "" (they share ArC's
   * empty token and match each other), package-private → "package"
   * (claimable only by a same-package child — the owner-type
   * package prefixes compare).
   */
  static String initializerMemberKey(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String ownerType,
      String member,
      List<SourceMetadataScannerState.Parameter> textParameters,
      String visibilityToken) {
    StringBuilder key = new StringBuilder(member).append('\u0000');
    String canonicalDomain = null;
    SourceMetadataScannerState.MethodInfo located =
        ownerMethodOrNull(scanner, file, ownerType, member, textParameters.size());
    if (located != null && JavacSourceSymbolIndex.enabled()) {
      canonicalDomain = correlatedParameterDomain(scanner, file, ownerType, located);
    }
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
      SourceMetadataScannerState.MethodInfo method) {
    Optional<JavacSourceSymbolIndex.MemberInfo> member =
        JavacMemberCorrelation.of(scanner)
            .correlatedMethod(file, ownerType, method)
            .memberOptional();
    if (member.isEmpty()) {
      return null;
    }
    StringBuilder domain = new StringBuilder();
    for (String parameter : member.orElseThrow().parameterTypes()) {
      domain.append(parameter.replaceAll("\\s+", "")).append(',');
    }
    return domain.toString();
  }

  /**
   * Locates the owner's MethodInfo for a point-side (or name-keyed)
   * initializer — owner + name + parameter count. Overloads of the
   * same owner and name with the SAME arity cannot be distinguished
   * without the correlation (the correlated domain carries them);
   * a null return keeps the TEXT domain.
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
  private static String pointVisibilityToken(
      SourceMetadataScannerState.InjectionPoint point) {
    String window = maskedDeclarationWindow(point);
    if (window == null || window.isEmpty()) {
      return "package";
    }
    return visibilityTokenOf(window);
  }

  /** The child-side visibility token — from the method's own annotation block. */
  private static String methodVisibilityToken(String annotationBlock) {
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
  private static String tokenOfKey(String key) {
    int delimiter = key.lastIndexOf('\u0000');
    return delimiter < 0 ? "" : key.substring(delimiter + 1);
  }

  /** The identity part of a built key — everything before the visibility token. */
  private static String identityOfKey(String key) {
    int delimiter = key.lastIndexOf('\u0000');
    return delimiter < 0 ? key : key.substring(0, delimiter);
  }

  /** True when both owner names share a package prefix ("" for the default package). */
  private static boolean samePackagePrefix(String ownerA, String ownerB) {
    return packagePrefixOf(ownerA).equals(packagePrefixOf(ownerB));
  }

  private static String packagePrefixOf(String ownerType) {
    int lastDot = ownerType.lastIndexOf('.');
    return lastDot < 0 ? "" : ownerType.substring(0, lastDot);
  }

  /**
   * True when the injection point's (owner, member key) carries an
   * inherited-injection witness — the filter-side lookup of the map
   * built by {@link #inheritedInjectionWitnesses}. Fails closed on
   * an absent or EMPTY entry; constructor points never consult the
   * map. The key format is the SAME helper the witness builder uses
   * (field: the bare name; method: the initializer member key), so
   * both sides share one domain per arm.
   */
  static boolean witnessed(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.InjectionPoint point,
      Map<String, Set<String>> witnesses) {
    // CodeRabbit round-1 CR-6: the LOOKUP re-runs the three
    // defenses — a literal-twin observation sharing the real
    // member's NAME would otherwise mint through this lookup (the
    // builder declined the twin point, but the map holds the
    // name); the real point passes the defenses at both stages,
    // harmlessly.
    if (witnessPointDefensesDecline(point)) {
      return false;
    }
    Set<String> witnessed = witnesses.get(point.ownerType());
    if (witnessed == null || witnessed.isEmpty()) {
      return false;
    }
    if ("field".equals(point.kind())) {
      return witnessed.contains(point.member());
    }
    if ("method".equals(point.kind())) {
      return witnessed.contains(
          initializerMemberKey(scanner, point.file(), point.ownerType(),
              point.member(), point.parameters(), pointVisibilityToken(point)));
    }
    return false;
  }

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
   * field must not mint through the lookup — the builder declined
   * it, the lookup re-runs the same defenses).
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

  private InheritedInjectionScanning() {}
}
