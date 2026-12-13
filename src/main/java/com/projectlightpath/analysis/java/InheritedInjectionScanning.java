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
 * bottom-up by a seenMethods set over EVERY child method (annotated
 * or not — the un-annotated override suppresses with nothing
 * replacing it), performed top-down. A bean subclass therefore
 * witnesses its base's fields wholesale and its base's initializers
 * per-signature.
 *
 * <p>The base eligibility predicate mirrors the observer channel's
 * exactly ({@link #isEligibleInjectionBase}): a class that is VETOED
 * or ABSTRACT ∧ bean-annotated. The child bean-evidence kinds mirror
 * the observer witness's (the merged auto-add-scope promotions plus
 * the unified candidate predicate); a non-candidate child (abstract,
 * non-static member, vetoed — K57/K50 discipline) witnesses nothing,
 * and the map is never consulted while being built (non-circularity,
 * the K20 pin).
 *
 * <p>ALL the key/identity/defense machinery lives in
 * {@link InheritedInjectionKeys} (the two PMD-forced extractions —
 * GodClass complexity, behavior-identical, placement documented per
 * AGENTS): the point defenses, the identity key domain, the
 * visibility tokens, and the per-child CLAIM decision.
 */
final class InheritedInjectionScanning {

  /**
   * The WITNESSED inherited-injection member keys of eligible bases:
   * map base declaring type → the base's member keys witnessed by at
   * least one single-level bean-evidence subclass. Member key domains
   * are STRUCTURALLY DISJOINT: a FIELD's key is its bare NAME; an
   * INITIALIZER's key is the identity-domain key built by
   * {@link InheritedInjectionKeys#initializerMemberKey}.
   */
  static Map<String, Set<String>> inheritedInjectionWitnesses(
      SourceMetadataScanner scanner,
      Set<String> promotedTypes,
      List<SourceMetadataScannerState.InjectionPoint> injectionPoints) {
    Map<String, Set<String>> membersByOwner =
        InheritedInjectionKeys.memberKeysByOwner(scanner, injectionPoints);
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
   * The base's member keys WITNESSED by a bean-evidence child — see
   * {@link InheritedInjectionKeys#unclaimedMethodKeys} for the
   * per-child claim semantics. DOCUMENTED RESIDUAL (review
   * round-1 finding 4, decline-direction): an @Path-annotated child
   * is NOT in this evidence enumeration, mirroring the OBSERVER
   * channel's own enumeration exactly; such a child's base members
   * stay declined — a lost fact, never a fabrication. The map being
   * built is never consulted here (non-circularity, K20).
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
    Set<String> baseNames = InheritedInjectionKeys.baseKeyNames(baseMethodKeys);
    Set<String> witnessedMethodKeys = new HashSet<>();
    boolean fieldWitness = false;
    for (SourceMetadataScannerState.SourceFile file : scanner.files()) {
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(file)) {
        String typeName = scanner.typeContaining(file, type.start());
        Set<String> unclaimed = InheritedInjectionKeys.unclaimedMethodKeys(
            scanner, baseTypeName, promotedTypes, baseMethodKeys,
            baseNames, file, type, typeName);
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
   * True when the injection point's (owner, member key) carries an
   * inherited-injection witness — the filter-side lookup of the map
   * built by {@link #inheritedInjectionWitnesses}. Fails closed on
   * an absent or EMPTY entry; constructor points never consult the
   * map. The key format is the SAME builder the witness uses; the
   * LOOKUP re-runs the shared point defenses (CodeRabbit CR-6: a
   * literal-twin observation sharing a real member's NAME must not
   * mint through this lookup).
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
          point.sourceOffset(), point.parameters(),
          InheritedInjectionKeys.pointVisibilityToken(point)));
    }
    return false;
  }

  private InheritedInjectionScanning() {}
}
