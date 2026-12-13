package com.projectlightpath.analysis.java;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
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
 * mirror the observer witness's (the merged auto-add-scope
 * promotions, plus the unified candidate predicate); a non-candidate
 * child (abstract, non-static member, vetoed — K57/K50 discipline)
 * witnesses nothing, and the map is never consulted while being
 * built (non-circularity, the K20 pin).
 *
 * <p>The POINT DEFENSES and the IDENTITY KEY DOMAIN live in
 * {@link InheritedInjectionKeys} (the PMD GodClass extraction — the
 * channel keeps the witness walk and the suppression decision;
 * behavior-identical, placement documented per AGENTS): the
 * type-member scope gate, the literal-anchor probe, the static/final
 * boundary window, and the canonical-correlated initializer key with
 * the ArC-MethodOverrideKey visibility token.
 */
final class InheritedInjectionScanning {

  /**
   * The WITNESSED inherited-injection member keys of eligible bases:
   * map base declaring type → the base's member keys witnessed by at
   * least one single-level bean-evidence subclass. Member key domains
   * are STRUCTURALLY DISJOINT: a FIELD's key is its bare NAME (field
   * names cannot contain NUL); an INITIALIZER's key is
   * {@code name('\u0000')param-domain('\u0000')visibility-token} —
   * built in the IDENTITY domain (canonical correlation with the
   * \u0001 tag — suppression requires BOTH sides correlated, the
   * documented narrowed residual for a one-side abstention) with the
   * visibility token mirroring ArC's MethodOverrideKey (the private
   * token matches no claim rule — a private base initializer is
   * never suppressed).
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
   * field and method points only, the shared
   * {@link InheritedInjectionKeys#witnessPointDefensesDecline}
   * defenses applied (the scope gate, the literal-anchor probe, and
   * the static/final window — the five adversarial-review rounds'
   * composition), keys computed by kind.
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
      if (InheritedInjectionKeys.witnessPointDefensesDecline(point)) {
        continue;
      }
      String key = "field".equals(kind)
          ? point.member()
          : InheritedInjectionKeys.initializerMemberKey(
              scanner, point.file(), point.ownerType(), point.member(),
              point.parameters(), InheritedInjectionKeys.pointVisibilityToken(point));
      membersByOwner.computeIfAbsent(point.ownerType(), ignored -> new HashSet<>())
          .add(key);
    }
    return membersByOwner;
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
   * Fields witness WHOLESALE when any bean-evidence child exists
   * (ArC dedups no field); a base INITIALIZER key survives per bean
   * child that does not claim it (the child's claimed-key set is
   * computed over EVERY method the type declares, annotated or not:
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
   * The base's method keys that one single-level extends-clause child
   * of the base does NOT itself claim in the initializer key
   * domain — the per-child contribution of the witness loop.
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
   * key (CodeRabbit CR-4, the ArC MethodOverrideKey receipt; the
   * PMD-forced extraction into InheritedInjectionKeys' token
   * utilities): a PRIVATE base initializer is NEVER overridden (its
   * token matches no claim rule — a private child namesake's
   * "private" token claims nothing and an accessible child does not
   * claim it either); a public/protected base key (the shared empty
   * token) is claimed only by an empty-token child with the SAME
   * IDENTITY; a package-private base key additionally requires the
   * owners' package prefixes to match.
   */
  private static boolean claimedByChild(
      String baseKey, Set<String> declared, String baseTypeName, String childTypeName) {
    String baseToken = InheritedInjectionKeys.tokenOfKey(baseKey);
    String baseIdentity = InheritedInjectionKeys.identityOfKey(baseKey);
    for (String childKey : declared) {
      if (!InheritedInjectionKeys.identityOfKey(childKey).equals(baseIdentity)) {
        continue;
      }
      String childToken = InheritedInjectionKeys.tokenOfKey(childKey);
      if (baseToken.isEmpty() && childToken.isEmpty()) {
        return true;
      }
      if ("package".equals(baseToken)
          && (childToken.isEmpty() || "package".equals(childToken))
          && InheritedInjectionKeys.samePackagePrefix(baseTypeName, childTypeName)) {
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
      declared.add(InheritedInjectionKeys.initializerMemberKey(
          scanner, file, typeName, method.name(),
          SourceMetadataScanner.parameters(file, method.parameters()),
          InheritedInjectionKeys.methodVisibilityToken(method.annotationBlock())));
    }
    return declared;
  }

  /**
   * True when the injection point's (owner, member key) carries an
   * inherited-injection witness — the filter-side lookup of the map
   * built by {@link #inheritedInjectionWitnesses}. Fails closed on
   * an absent or EMPTY entry; constructor points never consult the
   * map. The key format is the SAME builder the witness uses (field:
   * the bare name; method: the identity-domain key), so both sides
   * share one domain per arm. The LOOKUP re-runs the shared point
   * defenses (CodeRabbit CR-6: a literal-twin observation sharing a
   * real member's NAME must not mint through this lookup; the real
   * point passes the defenses at both stages, harmlessly).
   */
  static boolean witnessed(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.InjectionPoint point,
      Map<String, Set<String>> witnesses) {
    if (InheritedInjectionKeys.witnessPointDefensesDecline(point)) {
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
      return witnessed.contains(InheritedInjectionKeys.initializerMemberKey(
          scanner, point.file(), point.ownerType(), point.member(),
          point.parameters(), InheritedInjectionKeys.pointVisibilityToken(point)));
    }
    return false;
  }

  private InheritedInjectionScanning() {}
}
