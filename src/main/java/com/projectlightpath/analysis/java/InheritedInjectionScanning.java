package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Optional;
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
   * least one single-level bean-evidence subclass, each key carrying
   * its PER-KEY CLAIM-STATE classification (CR2 §2, {@link
   * InheritedInjectionKeys.WitnessedMember}). Member key domains
   * are STRUCTURALLY DISJOINT: a FIELD's key is its bare NAME; an
   * INITIALIZER's key is the identity-domain key built by
   * {@link InheritedInjectionKeys#initializerMemberKey}.
   */
  static Map<String, Set<InheritedInjectionKeys.WitnessedMember>> inheritedInjectionWitnesses(
      SourceMetadataScanner scanner,
      Set<String> promotedTypes,
      Set<String> producerEvidenceOwners,
      List<SourceMetadataScannerState.InjectionPoint> injectionPoints) {
    // #278 item 1 (4920894523): the no-rows form — fail-open (every
    // child admitted); the pre-existing 4-arg call sites (the witness
    // lookup tests) keep the unchanged contract.
    return inheritedInjectionWitnesses(
        scanner, promotedTypes, producerEvidenceOwners, injectionPoints, Set.of());
  }

  /**
   * #278 item 1 (4920894523 — MAJOR, Data Integrity): the 5-arg form
   * carries the candidate-ROW activity set — the witnessing CHILD's
   * inactive binding rows (candidateMetadataActive == FALSE, keyed by
   * candidate type), threaded from the model context. FAIL-OPEN ON
   * ABSENCE (the provider filter's own convention,
   * BoundedFrameworkModel:317): a child with no row, a null-active
   * row, or an active row stays admitted. COVERAGE BOUNDARY
   * (receipted): beanCandidates keys one type row per file at
   * file.typeName(), so the check is observable only for TOP-LEVEL
   * CDI-declared witnessing children; nested and producer-declarer
   * children have no keyed row and fail open (do not "fix" via
   * ownerType — factOwner names the file top-level, not the nested
   * child). The receipt lives in PLAN-243-CR3-R13 item A of THIS
   * tree. The OBSERVER channel's sibling boundary is receipted at
   * witnessedObserverSignatureKeys (impl-review round-1 finding 3).
   */
  static Map<String, Set<InheritedInjectionKeys.WitnessedMember>> inheritedInjectionWitnesses(
      SourceMetadataScanner scanner,
      Set<String> promotedTypes,
      Set<String> producerEvidenceOwners,
      List<SourceMetadataScannerState.InjectionPoint> injectionPoints,
      Set<String> inactiveChildTypes) {
    Map<String, Set<InheritedInjectionKeys.DeclaredMemberKey>> membersByOwner =
        InheritedInjectionKeys.memberKeysByOwner(scanner, injectionPoints);
    // PLAN-243-CR3-R13 item G (thread 4923679871, perf REFACTOR under
    // green tests): the SCAN-LOCAL index of direct children keyed by
    // resolved superclass — ONE resolution pass over
    // files×typeDeclarations. The resolution cache is keyed by the
    // (file path, typeName) PAIR (resolution is FILE-DEPENDENT,
    // samePackageTypeName filters by file.packageName(), so a
    // type-name-only key would cross-poison); within this single
    // build pass every pair is visited once, so the cache is
    // DEFENSIVE (it guards any future re-entrant resolution against
    // re-scans — the plan-review round-1 finding 2 pin retained).
    // The per-base witness walk then iterates ONLY the indexed
    // children — the N-bases × M-children × files walk becomes
    // N + M + Σindexed. BEHAVIOR-IDENTICAL: the index enumerates
    // exactly the children the old per-base loop found.
    Map<String, List<ChildType>> childrenBySuperclass = new HashMap<>();
    Map<String, Optional<String>> resolutionCache = new HashMap<>();
    for (SourceMetadataScannerState.SourceFile file : scanner.files()) {
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(file)) {
        String typeName = scanner.typeContaining(file, type.start());
        String cacheKey = file.path() + "\u0000" + typeName;
        Optional<String> superclass = resolutionCache.get(cacheKey);
        if (superclass == null) {
          superclass = InheritedSuperclassResolution.extendedSuperclass(
              scanner, file, typeName);
          resolutionCache.put(cacheKey, superclass);
        }
        superclass.ifPresent(resolved ->
            childrenBySuperclass.computeIfAbsent(resolved, key -> new ArrayList<>())
                .add(new ChildType(file, type, typeName)));
      }
    }
    Map<String, Set<InheritedInjectionKeys.WitnessedMember>> result = new HashMap<>();
    for (SourceMetadataScannerState.SourceFile file : scanner.files()) {
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(file)) {
        String typeName = scanner.typeContaining(file, type.start());
        Set<InheritedInjectionKeys.DeclaredMemberKey> members = membersByOwner.get(typeName);
        if (members == null || members.isEmpty()) {
          continue;
        }
        if (!isEligibleInjectionBase(scanner, file, type, typeName)) {
          continue;
        }
        Set<InheritedInjectionKeys.WitnessedMember> witnessed =
            witnessedByBeanChild(scanner, typeName, members, promotedTypes,
                producerEvidenceOwners, inactiveChildTypes,
                childrenBySuperclass.getOrDefault(typeName, List.of()));
        if (!witnessed.isEmpty()) {
          // Same-named bases across files are UNION-MERGED with
          // CERTAIN-DOMINANCE on equal keys (the observer channel's
          // union rule + CR2 §2's multi-witness rule — a
          // put-overwrite would silently narrow the pre-existing
          // over-approximation AND drop per-key state).
          result.merge(typeName, witnessed,
              InheritedInjectionKeys::unionWitnessed);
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
   * per-child claim semantics and {@link
   * InheritedInjectionKeys#classifyRetention} for the per-key
   * claim-state classification. FIELD keys classify CERTAIN
   * unconditionally (wholesale field witnessing never flows the
   * claim machinery — the cap cannot fire on the C7vu- shape
   * itself); METHOD keys carry the classification, with
   * CERTAIN-DOMINANCE across children (a key rides the ladder
   * CERTAIN iff at least one child's retention was CERTAIN).
   * DOCUMENTED RESIDUAL (review round-1 finding 4,
   * decline-direction): an @Path-annotated child is NOT in this
   * evidence enumeration, mirroring the OBSERVER channel's own
   * enumeration exactly; such a child's base members stay declined
   * — a lost fact, never a fabrication. The map being built is
   * never consulted here (non-circularity, K20).
   */
  /** One indexed child: its file, declaration, and rendered type name. */
  private record ChildType(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo type,
      String typeName) {}

  private static Set<InheritedInjectionKeys.WitnessedMember> witnessedByBeanChild(
      SourceMetadataScanner scanner,
      String baseTypeName,
      Set<InheritedInjectionKeys.DeclaredMemberKey> baseMembers,
      Set<String> promotedTypes,
      Set<String> producerEvidenceOwners,
      Set<String> inactiveChildTypes,
      List<ChildType> indexedChildren) {
    Set<InheritedInjectionKeys.DeclaredMemberKey> baseFieldKeys = new HashSet<>();
    List<InheritedInjectionKeys.DeclaredMemberKey> baseMethodKeys =
        new java.util.ArrayList<>();
    for (InheritedInjectionKeys.DeclaredMemberKey key : baseMembers) {
      if (key.key().indexOf('\u0000') >= 0) {
        baseMethodKeys.add(key);
      } else {
        baseFieldKeys.add(key);
      }
    }
    Set<String> baseMethodKeyTexts = new HashSet<>();
    for (InheritedInjectionKeys.DeclaredMemberKey key : baseMethodKeys) {
      baseMethodKeyTexts.add(key.key());
    }
    Set<String> baseNames = InheritedInjectionKeys.baseKeyNames(baseMethodKeyTexts);
    InheritedInjectionKeys.BaseClaimSurvey survey =
        InheritedInjectionKeys.BaseClaimSurvey.of(
            scanner, baseTypeName, promotedTypes, producerEvidenceOwners,
            baseMethodKeys, baseNames, inactiveChildTypes);
    Map<String, Boolean> witnessedByCertainty = new HashMap<>();
    boolean fieldWitness = false;
    // item G: iterate ONLY the indexed children of THIS base (the
    // per-child claim checks run unchanged).
    for (ChildType child : indexedChildren) {
      Map<String, Boolean> unclaimed =
          InheritedInjectionKeys.unclaimedMethodKeys(
              survey, child.file(), child.type(), child.typeName());
      if (unclaimed == null) {
        continue;
      }
      fieldWitness = true;
      for (Map.Entry<String, Boolean> entry : unclaimed.entrySet()) {
        // CR2 §2's multi-witness rule: CERTAIN dominates across
        // children (and later across same-named-base merges via
        // unionWitnessed).
        witnessedByCertainty.merge(entry.getKey(), entry.getValue(),
            Boolean::logicalOr);
      }
    }
    Set<InheritedInjectionKeys.WitnessedMember> witnessed = new HashSet<>();
    if (fieldWitness) {
      for (InheritedInjectionKeys.DeclaredMemberKey field : baseFieldKeys) {
        witnessed.add(
            new InheritedInjectionKeys.WitnessedMember(field.key(), true));
      }
    }
    for (Map.Entry<String, Boolean> entry : witnessedByCertainty.entrySet()) {
      witnessed.add(
          new InheritedInjectionKeys.WitnessedMember(entry.getKey(), entry.getValue()));
    }
    return Set.copyOf(witnessed);
  }

  /**
   * The classified witness lookup (CR2 §2's threading head, bot
   * 4904313834): the filter-side admission state of the point's
   * (owner, member key) against the map built by
   * {@link #inheritedInjectionWitnesses}. Fails closed on an absent
   * or EMPTY entry; constructor points never consult the map. The
   * key format is the SAME builder the witness uses; the LOOKUP
   * re-runs the shared point defenses (CodeRabbit CR-6: a
   * literal-twin observation sharing a real member's NAME must not
   * mint through this lookup). The CERTAINTY STATE is read OFF THE
   * PER-KEY CLASSIFICATION — the map value — NEVER off the point's
   * own key (the round-2 reviewer's shortcut-catcher, K172: a
   * text-identity child of a canonical base can never claim, the
   * key retains, and reading "proved" off the point's key would
   * ride the retention un-capped to DEFINITE).
   */
  enum WitnessedAdmission {
    NOT_WITNESSED,
    WITNESSED_CERTAIN,
    WITNESSED_BY_ABSTENTION
  }

  static WitnessedAdmission witnessedAdmission(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.InjectionPoint point,
      Map<String, Set<InheritedInjectionKeys.WitnessedMember>> witnesses) {
    if (InheritedInjectionKeys.witnessPointDefensesDecline(scanner, point)) {
      return WitnessedAdmission.NOT_WITNESSED;
    }
    Set<InheritedInjectionKeys.WitnessedMember> witnessed = witnesses.get(point.ownerType());
    if (witnessed == null || witnessed.isEmpty()) {
      return WitnessedAdmission.NOT_WITNESSED;
    }
    String lookupKey = null;
    if ("field".equals(point.kind())) {
      lookupKey = point.member();
    } else if ("method".equals(point.kind())) {
      lookupKey = InheritedInjectionKeys.initializerMemberKey(
          scanner, point.file(), point.ownerType(), point.member(),
          point.sourceOffset(), point.parameters(),
          InheritedInjectionKeys.pointVisibilityToken(point));
    }
    if (lookupKey == null) {
      return WitnessedAdmission.NOT_WITNESSED;
    }
    for (InheritedInjectionKeys.WitnessedMember member : witnessed) {
      if (member.key().equals(lookupKey)) {
        return member.certain()
            ? WitnessedAdmission.WITNESSED_CERTAIN
            : WitnessedAdmission.WITNESSED_BY_ABSTENTION;
      }
    }
    return WitnessedAdmission.NOT_WITNESSED;
  }

  private InheritedInjectionScanning() {}
}
