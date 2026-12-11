package com.projectlightpath.analysis.java;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Issue #172: declares the abstract bean-annotated bases whose
 * {@code @Observes} methods ArC registers through a concrete subclass
 * bean — {@code BeanDeployment.findBeans} walks the superclass chain
 * and adds the inherited observer to the observer map BEFORE the
 * declaring-class abstract check (which only gates the
 * {@code @Dependent} promotion); javap receipts in RESOLUTION-159 and
 * RESOLUTION-172, arc-processor 3.40.1. The walk reads the Jandex
 * INDEX ({@code IndexClassLookupUtils.getClassByName}), not bean
 * candidates — so the base's own veto (K55) or non-candidate shape
 * is irrelevant to registration.
 *
 * <p>Bounded to ONE level of extends-clause resolution ({@link
 * InheritedSuperclassResolution}, the AGENTS site-filter precedent) and
 * to bases that themselves carry a bean-defining annotation — the
 * accidental coverage the #159 kind gate lost. The un-annotated-base
 * shape belongs to the #84/#94 inheritance-following family and stays
 * declined.
 *
 * <p>#238 item 1 (R2): the witness is PER-SIGNATURE. The returned map
 * rides the {@code @Observes} scan's bean-evidence channel ONLY — and
 * at SIGNATURE granularity: a base key registers only when at least
 * one single-level bean-evidence subclass does not itself declare a
 * colliding key (ArC's inherited-method walk dedupes per
 * {@code MethodSignatureKey}, so a partial override costs only the
 * overridden key; cells K105/K106/K106b, PLAN-238 §2.1). The
 * {@code @Scheduled} scan keeps declining the same shapes (a
 * non-static {@code @Scheduled} on an abstract class is a guaranteed
 * Quarkus build failure,
 * {@code SchedulerProcessor.collectScheduledMethods}).
 *
 * <p>The subclass's bean evidence is evaluated against the UN-WIDENED
 * auto-add-scope set only — a base entering this map must never become
 * bean evidence for ITS OWN superclass (the non-circularity pin, K20:
 * a chain leaf → middle → top restores the middle, not the top). The
 * witness uses the unified #159 Part 2 bean-candidate predicate
 * ({@code isQuarkusBeanCandidateDeclared}): a non-static-member
 * subclass (K57) or a vetoed subclass (K50) is not a bean candidate
 * and witnesses nothing.
 */
final class InheritedObserverScanning {

  /**
   * The WITNESSED {@code @Observes} SIGNATURE KEYS (ONE level of
   * extends-clause resolution) of abstract or vetoed bases: map base
   * declaring type → the base's signature keys that at least one
   * single-level bean-evidence subclass does not itself declare
   * (per-key — #238 item 1, R2). A base whose every key is overridden
   * on every bean-evidence subclass gets NO entry (never an
   * empty-set value); a base with zero canonical {@code @Observes}
   * methods is never entered. #159 P2.15 F5: the witness consults
   * THREE local-evidence kinds — the ConsumeEvent auto-add-scope
   * promotions, the unified bean-candidate predicate, and the
   * SCHEDULER auto-add-scope promotions (#238 item 2: the scheduler
   * set is now admitted into the observer evidence channel as TYPE-
   * level evidence too, closing R3 — no longer witness-only). Same-named bases across files are
   * UNION-MERGED (plan-review round 2, NIT 4 — a put-overwrite would
   * silently narrow the pre-existing type-channel
   * over-approximation).
   */
  static Map<String, Set<String>> inheritedObserverSignatures(
      SourceMetadataScanner scanner,
      Set<String> consumeEventAutoAddScopeTypes,
      Set<String> schedulerAutoAddScopeTypes) {
    Map<String, Set<String>> result = new HashMap<>();
    for (SourceMetadataScannerState.SourceFile file : scanner.files()) {
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(file)) {
        String typeName = scanner.typeContaining(file, type.start());
        Set<String> observesMethodSignatureKeys =
            observesMethodSignatureKeys(scanner, file, typeName);
        if (isAbstractObservesBeanBase(scanner, file, type, typeName)
            && !observesMethodSignatureKeys.isEmpty()) {
          Set<String> witnessed = witnessedObserverSignatureKeys(
              scanner, typeName, observesMethodSignatureKeys,
              consumeEventAutoAddScopeTypes, schedulerAutoAddScopeTypes);
          if (!witnessed.isEmpty()) {
            result.merge(typeName, witnessed, (a, b) -> {
              Set<String> union = new HashSet<>(a);
              union.addAll(b);
              return union;
            });
          }
        }
      }
    }
    return Map.copyOf(result);
  }

  /**
   * True when the method's (declaring type, signature key) carries an
   * inherited-observer witness — the gate-side lookup of the map
   * built by {@link #inheritedObserverSignatures}. Fails closed on an
   * absent entry ({@code getOrDefault}; plan-review round 2, NIT 4 —
   * {@code Map.get}'s null return is never consulted). Key format is
   * the SAME helper the witness uses ({@link #observerSignatureKey}).
   * Package-private for {@link FrameworkEntrypointScanning}.
   */
  static boolean witnessedFor(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String declaringType,
      SourceMetadataScannerState.MethodInfo method,
      Map<String, Set<String>> witnesses) {
    // #242 CodeRabbit round 13, C7vvH: pre-filter — when the
    // declaring type has NO witness entry (the common case for every
    // non-base method in the scan), skip the expensive signature-key
    // computation entirely.
    Set<String> witnessed = witnesses.get(declaringType);
    if (witnessed == null || witnessed.isEmpty()) {
      return false;
    }
    return witnessed.contains(observerSignatureKey(scanner, file, method));
  }

  /**
   * True when the type meets base conditions 1–3 (PLAN-172 §4,
   * extended by the CodeRabbit rounds on #226 — CR-3 and P2.15 F4):
   * (class ∧ abstract ∧ bean-annotated) ∨ (class ∧ vetoed). A record
   * cannot be extended; interfaces and enums cannot be superclasses.
   * The ABSTRACT arm is byte-identical to #172's (an accident
   * restoration bounded there — the un-annotated-abstract shape stays
   * declined with the #84/#94 family, pinned by K95). For the VETOED
   * arm F4 drops the annotation conjunct: under the veto the base's
   * own bean evidence is MOOT — ArC registers the inherited observer
   * through the CHILD bean by the index walk (javap
   * {@code IndexClassLookupUtils.getClassByName}, offsets 1185–1212)
   * for concrete and abstract bases alike, and the base is never a
   * candidate regardless of its annotations (the kind and veto checks
   * remain). The canonical-@Observes condition is the non-empty
   * method-name set. Staticness is deliberately not consulted — ArC
   * 3.40.1's own observer collection has no staticness filter on
   * either the direct sweep or the inherited superclass walk
   * (RESOLUTION-213, findBeans offsets 1015–1048/813–1221), so
   * gating staticness here would fabricate a decline (K33/K96 pins).
   */
  private static boolean isAbstractObservesBeanBase(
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
   * The SIGNATURE KEYS of the type's own methods carrying a canonical
   * {@code @Observes} parameter annotation (jakarta or javax — the
   * CDI_OBSERVES_ANNOTATIONS canonical set); empty when the type
   * declares none.
   */
  private static Set<String> observesMethodSignatureKeys(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String typeName) {
    Set<String> result = new HashSet<>();
    for (SourceMetadataScannerState.MethodInfo method
        : SourceMetadataScanner.methods(file)) {
      if (!scanner.typeContaining(
              file, SourceMetadataScanner.declarationStart(file, method.start()))
          .equals(typeName)) {
        continue;
      }
      if (!SourceMetadataScanner.canonicalAnnotationOccurrences(
              file,
              // #242 CodeRabbit round 12 (thread C6BFi, the witness-side
              // follow-up): strip comments BEFORE masking — the same
              // order as the mint-side fix (the mask must never see
              // comment content; matchingDelimiter pairs commented
              // parens and can suppress an inherited-observer witness).
              SourceMetadataScanner.maskAnnotationArguments(
                  SourceMetadataScanner.stripComments(
                      method.parameters())),
              "Observes", observesCanonicalNames())
          .isEmpty()) {
        result.add(observerSignatureKey(scanner, file, method));
      }
    }
    return result;
  }

  /**
   * The child's DECLARED signature-key set, precomputed once per
   * child type per witnessed base (the map builder runs one pass per
   * base; #242 round 13, C7vvP): the keys of every method the type itself
   * declares — ArC's {@code Methods.isOverridden}-equivalent dedupe
   * domain: name, parameter types, and return type, with visibility
   * and staticness IGNORED (JLS override semantics do NOT apply — a
   * private same-signature namesake still costs the key, a same-name
   * OVERLOAD with a different signature does not). One pass per
   * subclass replaces the former O(base_keys x child_methods) per-key
   * {@code declaresSignature} probe: the set membership test has the
   * same verdict as the per-key scan because a key is declared by
   * the type exactly when some method contained in the type carries
   * it.
   */
  private static Set<String> declaredSignatureKeys(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String typeName) {
    Set<String> declared = new HashSet<>();
    for (SourceMetadataScannerState.MethodInfo method
        : SourceMetadataScanner.methods(file)) {
      if (!scanner.typeContaining(
              file, SourceMetadataScanner.declarationStart(file, method.start()))
          .equals(typeName)) {
        continue;
      }
      declared.add(observerSignatureKey(scanner, file, method));
    }
    return declared;
  }

  /**
   * The base's signature keys WITNESSED by a selected type whose
   * extends-clause first name resolves to the base (condition 4a —
   * ONE level, {@link InheritedSuperclassResolution}) and that is
   * bean-declared by the UN-WIDENED evidence of condition 4b: the
   * auto-add-scope promotions, or the Arc bean-candidate kind plus a
   * CDI bean-defining annotation. The map being built is never
   * consulted here (non-circularity, K20).
   *
   * <p>#238 item 1 (R2): the witness is PER-KEY. ArC's
   * inherited-method walk dedupes by {@code MethodSignatureKey} —
   * name, parameter types, and return type, with visibility and
   * staticness IGNORED (Jandex: "everything else is ignored,
   * including visibility") — and skips the inherited observer when
   * the subclass declares a colliding key; a re-declared
   * @Observes override is registered as the SUBCLASS's observer
   * (which the direct arm emits on its own). So a subclass's
   * colliding declaration costs only ITS key — every base key the
   * bean subclass does not declare stays witnessed through that bean
   * (and a key overridden by one child is witnessed through any
   * other bean child that does not declare it; K106b). The key is
   * compared on parameter/return TYPE TEXT, approximating Jandex's
   * erased types: the under-match residual is generic specialization
   * (different text, same erasure keeps the witness — recorded in
   * PLAN-172-coderabbit-rounds), carried unchanged by this
   * per-signature channel, which closes R2 on both the abstract- and
   * the vetoed-base arms (cells K105/K106/K106b).
   */
  private static Set<String> witnessedObserverSignatureKeys(
      SourceMetadataScanner scanner,
      String baseTypeName,
      Set<String> baseObserverSignatureKeys,
      Set<String> consumeEventAutoAddScopeTypes,
      Set<String> schedulerAutoAddScopeTypes) {
    Set<String> witnessed = new HashSet<>();
    for (SourceMetadataScannerState.SourceFile file : scanner.files()) {
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(file)) {
        String typeName = scanner.typeContaining(file, type.start());
        if (typeName.equals(baseTypeName)
            || !InheritedSuperclassResolution.extendedSuperclass(scanner, file, typeName)
                .map(baseTypeName::equals)
                .orElse(false)) {
          continue;
        }
        // P2.15 F5: the SCHEDULER auto-add-scope promotions are a
        // third witness evidence kind here (#238 item 2: they are
        // ALSO the scanner's type-level observer evidence — no longer
        // witness-only, R3 closed); the raw-index static branch
        // promotes no bean (FV5, K93b's instance-only filter).
        if (!(consumeEventAutoAddScopeTypes.contains(typeName)
            || schedulerAutoAddScopeTypes.contains(typeName)
            || FrameworkEntrypointScanning.isQuarkusBeanCandidateDeclared(
                scanner, file, typeName))) {
          continue;
        }
        // #238 item 1 (R2): a subclass's colliding declaration costs
        // only ITS key — ArC dedupes per MethodSignatureKey, so every
        // base key this subclass does not declare stays witnessed
        // through THIS bean (and per-key through any other bean
        // subclass that does not declare it). C7vvP: the child's
        // declared-key set is precomputed per type (one
        // observerSignatureKey pass), not re-probed per base key.
        Set<String> declared = declaredSignatureKeys(scanner, file, typeName);
        for (String key : baseObserverSignatureKeys) {
          if (!declared.contains(key)) {
            witnessed.add(key);
          }
        }
      }
    }
    return Set.copyOf(witnessed);
  }

  /**
   * The signature key of one method, mirroring ArC's
   * MethodSignatureKey as far as the seam allows. FLAG-AWARE since
   * #242 round 9 (the owner's direction, PLAN-238 §6b round 9): when
   * the javac index is armed (default since #66) and the method
   * CORRELATES, the key renders the index's CANONICAL parameter types
   * and return type (the #77/#90 ownerTypeFor normalization the
   * producer/member seams use) — so a same-erasure RESPPELLING
   * (`String` vs `java.lang.String`) collides exactly as ArC's
   * erased keys do (K116: the base declines, the child emits), while
   * a genuine OVERLOAD stays distinct (K117). An UN-CORRELATED member
   * keeps the text key: the domains mix by falling OPEN (a text key
   * can equal a canonical key only when the raw spelling already IS
   * the erased qualified name — same erasure by construction, so any
   * cross-domain collision is ArC-correct; un-correlated members
   * keep the witness, the root-loss direction, never fabrication).
   * The #62 abstention channel never enters `scan.diagnostics()`
   * (JavacMemberCorrelation), so there is no DEFINITE-promotion blast
   * radius. OPT-OUT (`flpath.java.symbolindex=false`) keeps the
   * documented text residual for the whole set (K122). Single-sourced
   * by design: the witness map, the subclass collision check, and
   * the gate-side lookup all flow through THIS helper, so every site
   * shares one key domain per arm.
   */
  static String observerSignatureKey(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.MethodInfo method) {
    if (JavacSourceSymbolIndex.enabled()) {
      Optional<JavacSourceSymbolIndex.MemberInfo> correlated =
          JavacMemberCorrelation.of(scanner)
              .correlatedMethod(file, scanner.ownerTypeFor(file, method), method)
              .memberOptional();
      if (correlated.isPresent()) {
        JavacSourceSymbolIndex.MemberInfo member = correlated.orElseThrow();
        // #242 round 10 (CR-D): the canonical key carries a \u0001
        // domain tag the text key cannot produce in a compiling
        // archive (U+0001 is not an identifier character and the
        // 6-char \u0001 escape sequence is raw text, outside the
        // compiling-archive contract) — so a TEXT key can NEVER equal
        // a CANONICAL key even when their parameter texts are
        // byte-identical (the package-name-obscuring child whose
        // multi_type_file abstention forces it to text while the base
        // canonicalizes — K125). Same-domain comparisons are
        // tag-invariant (both-or-neither tagged), so the K116 flip
        // (canonical-to-canonical collision) and the K122 opt-out
        // (text-to-text) are unaffected. INVARIANT: every witnessed
        // key derives from an @Observes method (>= 1 parameter — the
        // tagged section is never empty, so the untagged return
        // slot cannot complete a cross-domain string match).
        StringBuilder key = new StringBuilder(method.name()).append('\u0000');
        for (String parameter : member.parameterTypes()) {
          key.append('\u0001').append(parameter.replaceAll("\\s+", "")).append(',');
        }
        return key.append('\u0000')
            .append(member.returnType().replaceAll("\\s+", ""))
            .toString();
      }
    }
    StringBuilder key = new StringBuilder(method.name()).append('\u0000');
    for (SourceMetadataScannerState.Parameter parameter
        : SourceMetadataScanner.parameters(file, method.parameters())) {
      key.append(parameter.type().replaceAll("\\s+", "")).append(',');
    }
    return key.append('\u0000')
        .append(method.returnType().replaceAll("\\s+", ""))
        .toString();
  }

  /** The canonical @Observes spellings, shared with the scan's mechanism map. */
  private static Set<String> observesCanonicalNames() {
    return Set.copyOf(FrameworkEntrypointScanning
        .CDI_OBSERVES_ANNOTATIONS.get("Observes").canonicalNames());
  }

  private InheritedObserverScanning() {}
}
