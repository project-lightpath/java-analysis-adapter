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
   * probes each point's declaration prefix DIRECTLY (the text from
   * the previous {@code {};} boundary to the point's offset through
   * the K135-disciplined shared {@code hasModifier}, full F1 chain
   * internal to the helper). This is a WITNESS-LOCAL defense, NOT
   * the #246 item C INJECT_FIELD regex fix (the seam-wide
   * static/final field exclusion defect is #246 scope — the
   * reply-with-issue-link rule); it exists so the new witness arm
   * cannot fabricate through that pre-existing seam defect.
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
      if (memberStaticOrFinal(point)) {
        continue;
      }
      String key = "field".equals(kind)
          ? point.member()
          : initializerMemberKey(point.member(), point.parameters());
      membersByOwner.computeIfAbsent(point.ownerType(), ignored -> new HashSet<>())
          .add(key);
    }
    return membersByOwner;
  }

  /**
   * True when the injection point's member carries the witness
   * filter's static (any kind) or final (fields only — ArC keeps
   * final initializer methods) modifier. The probe reads the
   * DECLARATION WINDOW — the F1-masked source from the point's
   * declaration start (the raw matcher offset for fields, whose
   * INJECT_FIELD match begins at the {@code @}; the
   * {@code declarationStart} normalization for methods, whose
   * METHOD match begins at a LEADING {@code ;\{\}\\n} token that
   * would otherwise make the window empty) up to the first
   * {@code {} or ;} (the header's end — an array-initializer
   * {@code = \{...\}} truncation still contains the modifiers,
   * which precede the {@code =}). The window is masked with the
   * canonical chain (comments FIRST, then literals, then annotation
   * arguments) so a two-literal or commented shape cannot fake a
   * modifier token, and matched through the shared hasModifier
   * (word-boundary — a field NAMED {@code staticField} is not
   * {@code static}). A malformed window (no terminator) declines
   * the witness — fail-closed, decline-safe. NEVER consults the
   * INJECT_FIELD regex's groups (the #246 item C defect surface —
   * reply-with-issue-link scope, not fixed here).
   */
  private static boolean memberStaticOrFinal(
      SourceMetadataScannerState.InjectionPoint point) {
    int start = "method".equals(point.kind())
        ? SourceMetadataScanner.declarationStart(point.file(), point.sourceOffset())
        : point.sourceOffset();
    String suffix = point.file().source().substring(start);
    String masked = SourceMetadataScanner.maskAnnotationArguments(
        SourceMetadataScanner.maskStringLiterals(
            SourceMetadataScanner.stripComments(suffix)));
    int end = -1;
    for (int i = 0; i < masked.length(); i++) {
      char character = masked.charAt(i);
      if (character == '{' || character == ';') {
        end = i;
        break;
      }
    }
    if (end < 0) {
      return true;
    }
    String declaration = masked.substring(0, end);
    if (SourceMetadataScanner.hasModifier(declaration, "static")) {
      return true;
    }
    return "field".equals(point.kind())
        && SourceMetadataScanner.hasModifier(declaration, "final");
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
   * bean-candidate predicate). Fields witness WHOLESALE when any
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
    Set<String> unclaimed = new HashSet<>(baseMethodKeys);
    unclaimed.removeAll(declared);
    return unclaimed;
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
   * key domain — name + NUL + normalized parameter type texts, over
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
      StringBuilder key = new StringBuilder(method.name()).append('\u0000');
      for (SourceMetadataScannerState.Parameter parameter
          : SourceMetadataScanner.parameters(file, method.parameters())) {
        key.append(parameter.type().replaceAll("\\s+", "")).append(',');
      }
      declared.add(key.toString());
    }
    return declared;
  }

  /**
   * The initializer member key of the point — name + NUL + joined
   * normalized parameter type texts (the point carries no return
   * type; the return slot is absent from the domain BY DESIGN, the
   * over-match residual is recorded on
   * {@link #inheritedInjectionWitnesses}).
   */
  private static String initializerMemberKey(
      String member, List<SourceMetadataScannerState.Parameter> parameters) {
    StringBuilder key = new StringBuilder(member).append('\u0000');
    for (SourceMetadataScannerState.Parameter parameter : parameters) {
      key.append(parameter.type().replaceAll("\\s+", "")).append(',');
    }
    return key.toString();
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
      SourceMetadataScannerState.InjectionPoint point,
      Map<String, Set<String>> witnesses) {
    Set<String> witnessed = witnesses.get(point.ownerType());
    if (witnessed == null || witnessed.isEmpty()) {
      return false;
    }
    if ("field".equals(point.kind())) {
      return witnessed.contains(point.member());
    }
    if ("method".equals(point.kind())) {
      return witnessed.contains(
          initializerMemberKey(point.member(), point.parameters()));
    }
    return false;
  }

  private InheritedInjectionScanning() {}
}
