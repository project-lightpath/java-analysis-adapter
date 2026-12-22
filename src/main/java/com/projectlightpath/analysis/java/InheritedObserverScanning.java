package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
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
      Set<String> schedulerAutoAddScopeTypes,
      Set<String> inactiveWitnessTypes) {
    Map<String, Set<String>> result = new HashMap<>();
    // #301 (PLAN-301 D7): the SCAN-LOCAL child index — ONE resolution
    // pass over all files/types (each type's single-level superclass
    // resolved ONCE), replacing the per-base full walk. Verdict-
    // identical: resolution is deterministic and the per-base loop's
    // name-keyed lookup sees exactly the children the per-base
    // extendedSuperclass scan saw (same-named bases across files share
    // one child list — the union-merge semantics are unchanged; the
    // per-base typeName-equals skip is preserved at the lookup). NO
    // unresolved-result cache: only RESOLVED names are keyed, so the
    // (file, typeName) pair-poisoning hazard (a later-resolvable name
    // cached as absent) does not arise — the receipt the issue body
    // requires. The map dies with the scan (a local, never a static).
    Map<String, List<ChildSite>> childIndex = childIndex(scanner);
    // #301 D7 (PMD ExcessiveParameterList grouping — behavior-identical,
    // the QuarkusGateEvidence precedent): the per-scan walk constants
    // ride one record; only the per-base inputs vary.
    WitnessWalkInputs walkInputs = new WitnessWalkInputs(
        consumeEventAutoAddScopeTypes, schedulerAutoAddScopeTypes,
        inactiveWitnessTypes, childIndex);
    for (SourceMetadataScannerState.SourceFile file : scanner.files()) {
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(file)) {
        String typeName = scanner.typeContaining(file, type.start());
        // #238 seed S2 (DAgVI): base eligibility BEFORE the key
        // collection — the per-method canonical correlation walk is
        // wasted on every concrete bean's observers (verdict-
        // identical: the keys are consumed only inside the branch).
        if (!isAbstractObservesBeanBase(scanner, file, type, typeName)) {
          continue;
        }
        Map<String, String> observesMethodSignatureKeys =
            observesMethodSignatureKeys(scanner, file, typeName);
        if (!observesMethodSignatureKeys.isEmpty()) {
          Set<String> witnessed = witnessedObserverSignatureKeys(
              scanner, walkInputs, file, typeName,
              observesMethodSignatureKeys.keySet(),
              observesMethodSignatureKeys);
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
   * One child site of the scan-local index (#301 D7): the declaring
   * file plus the type name — everything the per-base walk needs
   * beyond the already-resolved base name.
   */
  private record ChildSite(
      SourceMetadataScannerState.SourceFile file, String typeName) {}

  /**
   * The per-scan witness-walk constants (#301 D7 — PMD
   * ExcessiveParameterList grouping, behavior-identical): the two
   * auto-add-scope promotion sets, the inactive-candidate set, and the
   * scan-local child index.
   */
  private record WitnessWalkInputs(
      Set<String> consumeEventAutoAddScopeTypes,
      Set<String> schedulerAutoAddScopeTypes,
      Set<String> inactiveWitnessTypes,
      Map<String, List<ChildSite>> childIndex) {}

  /**
   * The scan-local child index (#301 D7): base type name → the child
   * sites whose single-level extends clause resolves to it. ONE
   * resolution pass per scan (each type's superclass resolved once —
   * the former per-base walk re-resolved per (child, base) pair).
   */
  private static Map<String, List<ChildSite>> childIndex(
      SourceMetadataScanner scanner) {
    Map<String, List<ChildSite>> result = new HashMap<>();
    for (SourceMetadataScannerState.SourceFile file : scanner.files()) {
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(file)) {
        String typeName = scanner.typeContaining(file, type.start());
        String superTypeName = InheritedSuperclassResolution
            .extendedSuperclass(scanner, file, typeName).orElse(null);
        if (superTypeName == null) {
          continue;
        }
        result.computeIfAbsent(superTypeName, key -> new ArrayList<>())
            .add(new ChildSite(file, typeName));
      }
    }
    return result;
  }

  /**
   * True when the method's (declaring type, signature key) carries an
   * inherited-observer witness — the gate-side lookup of the map
   * built by {@link #inheritedObserverSignatures}. Fails closed on an
   * absent or EMPTY entry: {@code Map.get} plus an explicit
   * null/empty check (the pre-C7vvH form was
   * {@code getOrDefault(...).contains(key)} — same verdicts; C7vvH
   * skips the key computation on the absent/empty path —
   * C-p0f: the null return IS consulted here). Key format is
   * the SAME helper the witness uses ({@link #observerSignatureKey}).
   * Package-private for {@link FrameworkEntrypointScanning}.
   */
  static boolean witnessedFor(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String declaringType,
      SourceMetadataScannerState.MethodInfo method,
      Map<String, Set<String>> witnesses) {
    // #238 seed S2 (C7vvH): pre-filter — when the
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
   * CDI_OBSERVES_ANNOTATIONS canonical set), each mapped to its TEXT
   * TWIN — the {@link #textSignatureKey} render of the same method
   * (#301 D3: the base-side twin guard's comparison input; the twin
   * EQUALS the key itself for a text-domain key, so the guard's
   * canonical-only condition is a twin-inequality check). Empty when
   * the type declares none. Two methods of one type never share a key
   * (a duplicate signature does not compile), so the map is injective.
   */
  private static Map<String, String> observesMethodSignatureKeys(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String typeName) {
    Map<String, String> result = new HashMap<>();
    for (SourceMetadataScannerState.MethodInfo method
        : SourceMetadataScanner.methods(file)) {
      if (!scanner.typeContaining(
              file, SourceMetadataScanner.declarationStart(file, method.start()))
          .equals(typeName)) {
        continue;
      }
      if (!SourceMetadataScanner.canonicalAnnotationOccurrences(
              scanner,
              // #301 (PLAN-301 D5): a METHOD PARAMETER LIST — BODY scope
              // (the base's own inherited member namesakes shadow the
              // import here, JLS 6.3/6.4.1; cell C10).
              InheritedShadowScope.BODY,
              file,
              // #246 item B: typeName is the occurrence's owner (the
              // loop pre-filters on it — in-scope by construction).
              // #238 seed S2 (thread C6BFi): strip comments BEFORE
              // masking — the same order as the mint-side fix (the
              // mask must never see comment content; matchingDelimiter
              // pairs commented parens and can suppress an
              // inherited-observer witness). #238 seed S2:
              // maskStringLiterals interposed (the full C7vu5
              // discipline — a two-literal shape around the real
              // @Observes no longer suppresses the witness mint,
              // K127g).
              typeName,
              SourceMetadataScanner.maskAnnotationArguments(
                  SourceMetadataScanner.maskStringLiterals(
                      SourceMetadataScanner.stripComments(
                          method.parameters()))),
              "Observes", observesCanonicalNames(), false)
          .isEmpty()) {
        String key = observerSignatureKey(scanner, file, method);
        result.put(key, textSignatureKey(file, method));
      }
    }
    return Map.copyOf(result);
  }

  /**
   * #238 seed S2 (C-p1N): the base keys' name prefixes — one set
   * per BASE, derived once and shared by every child walk in
   * {@link #witnessedObserverSignatureKeys}. Both key domains start
   * {@code method.name() + '\u0000'} (name equality is implied by
   * key equality), so the filter is verdict-preserving. Boundary: a
   * malformed key (no delimiter) abandons the filter for that base
   * ENTIRELY (the null return — fail-open, never
   * {@code substring(0, -1)}, never a sentinel that silently drops
   * every child method).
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
   * The child's DECLARED signature-key set, precomputed once per
   * child type per witnessed base (the map builder runs one pass per
   * base; the #238 seed S2 precompute): the keys of every method the type itself
   * declares — ArC's {@code Methods.isOverridden}-equivalent dedupe
   * domain: name, parameter types, and return type, with visibility
   * and staticness IGNORED (JLS override semantics do NOT apply — a
   * private same-signature namesake still costs the key, a same-name
   * OVERLOAD with a different signature does not). One pass per
   * subclass replaces the former O(base_keys x child_methods) per-key
   * {@code declaresSignature} probe: the set membership test has the
   * same verdict as the per-key scan because a key is declared by
   * the type exactly when some method contained in the type carries
   * it. #238 seed S2 (C-p1N): the pass is pre-filtered by NAME —
   * both key domains start {@code method.name() + '\u0000'}, so key
   * equality implies name equality, and a child method whose name
   * is not among the base keys' name prefixes (built once per base,
   * fail-open on a malformed key) is skipped BEFORE the correlation
   * walk.
   *
   * <p>#301 D3: when {@code sameCompilationUnit} is armed, the pass
   * ALSO renders the TEXT TWIN of every CORRELATED key (the \u0001
   * domain tag is the canonical marker) — the child-side mirror's
   * comparison input.
   */
  private static ChildDeclaredKeys declaredSignatureKeys(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String typeName,
      Set<String> baseNames,
      boolean sameCompilationUnit) {
    Set<String> declared = new HashSet<>();
    Set<String> canonicalTextTwins = new HashSet<>();
    for (SourceMetadataScannerState.MethodInfo method
        : SourceMetadataScanner.methods(file)) {
      // C-p1N: the cheap containment test runs FIRST; a method
      // whose name is not among the base keys' name prefixes can
      // never contribute a colliding key (both key domains start
      // name + '\u0000'), so the correlation walk is skipped.
      if (baseNames != null && !baseNames.contains(method.name())) {
        continue;
      }
      if (!scanner.typeContaining(
              file, SourceMetadataScanner.declarationStart(file, method.start()))
          .equals(typeName)) {
        continue;
      }
      String key = observerSignatureKey(scanner, file, method);
      declared.add(key);
      if (sameCompilationUnit && key.indexOf('\u0001') >= 0) {
        canonicalTextTwins.add(textSignatureKey(file, method));
      }
    }
    return new ChildDeclaredKeys(Set.copyOf(declared),
        Set.copyOf(canonicalTextTwins));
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
   *
   * <p>#301 (PLAN-301 D3): the SAME-CU mixed-domain TEXT-TWIN guards.
   * When one side's key is canonical and the other side's correlation
   * declined for a cause neither the strict retry (D1) nor the identity
   * recovery (D2) fixes (a type-parameter overload bijection abstention,
   * cells C5/C6), the plain \u0001-tagged containment cannot see the
   * collision — the guards bridge the domains through the ONE shared
   * {@link #textSignatureKey} render, SAME COMPILATION UNIT ONLY: a
   * cross-file text twin NEVER suppresses (a same-spelled parameter can
   * bind a different type in another compilation unit — the K163
   * hazard; cell C7 pins the boundary). BASE-SIDE: a CANONICAL base key
   * is suppressed when the child's declared keys contain the base's own
   * TEXT twin. CHILD-SIDE mirror: a TEXT base key is suppressed when it
   * equals the text twin of one of the child's CORRELATED keys. The
   * existing plain same-domain containment (canonical==canonical and
   * text==text, ANY file) is UNTOUCHED — the K122 opt-out world and
   * K125 keep their documented semantics. Accepted residual (both
   * directions, decline-safe): an intra-CU same-spelled parameter that
   * binds a different type still suppresses — over-suppression loses a
   * fact, never fabricates a DEFINITE; the mirrors of the resolved
   * 4905615063/4906532066 dispositions, unpinned.
   */
  private static Set<String> witnessedObserverSignatureKeys(
      SourceMetadataScanner scanner,
      WitnessWalkInputs walkInputs,
      SourceMetadataScannerState.SourceFile baseFile,
      String baseTypeName,
      Set<String> baseObserverSignatureKeys,
      Map<String, String> baseTextTwins) {
    // #238 seed S2 (C-p1N): one name-prefix set per BASE, shared by
    // every child walk (verdict-preserving — see baseKeyNames).
    Set<String> baseNames = baseKeyNames(baseObserverSignatureKeys);
    // #301 D3: the base's declaring compilation unit, absolute-normalized
    // (the sameFileOwnerMembers path-identity precedent) — the twin
    // guards' same-CU gate.
    java.nio.file.Path baseFileIdentity =
        baseFile.path().toAbsolutePath().normalize();
    Set<String> witnessed = new HashSet<>();
    // #301 (PLAN-301 D7): the per-base walk is a lookup in the
    // scan-local child index — the extends resolution already ran once
    // per type; the name-keyed list is exactly the children the former
    // full-file scan found for this base (the per-base
    // typeName-equals skip preserved for parity).
    for (ChildSite site
        : walkInputs.childIndex().getOrDefault(baseTypeName, List.of())) {
      SourceMetadataScannerState.SourceFile file = site.file();
      String typeName = site.typeName();
      if (typeName.equals(baseTypeName)
          || !childWitnessEvidence(scanner, file, typeName, walkInputs)) {
        continue;
      }
      // #301 D3: the twin guards fire ONLY when the child is declared
      // in the base's own compilation unit (path identity); computed
      // lazily — the cross-file majority never pays the twin renders.
      boolean sameCompilationUnit = file.path().toAbsolutePath().normalize()
          .equals(baseFileIdentity);
      // #238 item 1 (R2): a subclass's colliding declaration costs
      // only ITS key — ArC dedupes per MethodSignatureKey, so every
      // base key this subclass does not declare stays witnessed
      // through THIS bean (and per-key through any other bean
      // subclass that does not declare it). C7vvP: the child's
      // declared-key set is precomputed per type (one
      // observerSignatureKey pass), not re-probed per base key.
      // #238 seed S2 (C-p1N): the child walk is pre-filtered by
      // NAME — both key domains start method.name() + '\u0000', so
      // key equality implies name equality; a child method whose
      // name is not among the base keys' name prefixes can never
      // contribute a colliding key and is skipped BEFORE the
      // correlation walk (bounds the per-method walk C7vvP left).
      ChildDeclaredKeys declared =
          declaredSignatureKeys(scanner, file, typeName, baseNames,
              sameCompilationUnit);
      for (String key : baseObserverSignatureKeys) {
        if (!childDeclaresKey(key, declared, baseTextTwins,
            sameCompilationUnit)) {
          witnessed.add(key);
        }
      }
    }
    return Set.copyOf(witnessed);
  }

  /**
   * One child's witness EVIDENCE eligibility (#301 D6/D7 fold,
   * extracted for the complexity gates — behavior-identical): the
   * child is NOT an inactive candidate type (the DROP choice;
   * fail-open by construction — a type with no row never enters the
   * set) and carries bean evidence (the auto-add-scope promotions or
   * the unified bean-candidate predicate). The extends resolution is
   * the child index's job (#301 D7) — the former full walk's
   * extendedSuperclass per (child, base) pair.
   */
  private static boolean childWitnessEvidence(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String typeName,
      WitnessWalkInputs walkInputs) {
    // #301 (PLAN-301 D6, thread 4923679865's observer-side sibling):
    // an INACTIVE child contributes NO witness — the candidate-row
    // activity set is threaded from the model layer (DROP, never
    // POSSIBLE-retention).
    if (walkInputs.inactiveWitnessTypes().contains(typeName)) {
      return false;
    }
    // P2.15 F5: the SCHEDULER auto-add-scope promotions are a
    // third witness evidence kind here (#238 item 2: they are
    // ALSO the scanner's type-level observer evidence — no longer
    // witness-only, R3 closed); the raw-index static branch
    // promotes no bean (FV5, K93b's instance-only filter).
    return walkInputs.consumeEventAutoAddScopeTypes().contains(typeName)
        || walkInputs.schedulerAutoAddScopeTypes().contains(typeName)
        || FrameworkEntrypointScanning.isQuarkusBeanCandidateDeclared(
            scanner, file, typeName);
  }

  /**
   * One base key's suppression decision through one child (#301 D3,
   * extracted for the complexity gates — behavior-identical): the
   * plain same-domain containment first (any file), then the two
   * SAME-CU mixed-domain twin guards.
   */
  private static boolean childDeclaresKey(
      String key,
      ChildDeclaredKeys declared,
      Map<String, String> baseTextTwins,
      boolean sameCompilationUnit) {
    if (declared.declared().contains(key)) {
      return true;
    }
    if (!sameCompilationUnit) {
      return false;
    }
    // BASE-SIDE twin guard (#301 D3): a CANONICAL base key whose
    // own TEXT twin (the single-sourced render) the child
    // declares — the twin differs from the key exactly when the
    // key is canonical (the domain tag), so a text base key
    // never reaches here (its plain containment already ran).
    String baseTwin = baseTextTwins.get(key);
    if (baseTwin != null && !baseTwin.equals(key)
        && declared.declared().contains(baseTwin)) {
      return true;
    }
    // CHILD-SIDE twin guard (#301 D3, the mirror): a TEXT base
    // key equal to the text twin of one of the child's
    // CORRELATED keys.
    return declared.canonicalTextTwins().contains(key);
  }

  /**
   * One child's declared-key answer (#301 D3): the declared keys plus
   * — only when the twin guards are armed (same CU) — the TEXT TWIN
   * renders of the child's CORRELATED keys (the child-side mirror's
   * comparison input; a text-domain key's twin equals itself and is
   * already covered by plain containment).
   */
  private record ChildDeclaredKeys(
      Set<String> declared, Set<String> canonicalTextTwins) {

    static final ChildDeclaredKeys EMPTY =
        new ChildDeclaredKeys(Set.of(), Set.of());
  }

  /**
   * The signature key of one method, mirroring ArC's
   * MethodSignatureKey as far as the seam allows. FLAG-AWARE since
   * #238 item 1 (the owner-directed index-canonical key): when
   * the javac index is armed (default since #66) and the method
   * CORRELATES, the key renders the index's CANONICAL parameter types
   * and return type (the #77/#90 ownerTypeFor normalization the
   * producer/member seams use) — so a same-erasure RESPPELLING
   * (`String` vs `java.lang.String`) collides exactly as ArC's
   * erased keys do (K116: the base declines, the child emits), while
   * a genuine OVERLOAD stays distinct (K117). An UN-CORRELATED member
   * keeps the text key. The U+0001 domain tag makes a TEXT
   * key never equal a CANONICAL key under the COMPILING-ARCHIVE
   * contract (a NON-compiling file's raw \u0001
   * could theoretically survive parameter-type text and collide — the
   * false-DECLINE direction, never a false DEFINITE), so there are no
   * cross-domain collisions in any archive the scanner accepts; the
   * earlier un-tagged claim in this javadoc predates the tag and is
   * SUPERSEDED. #301 (PLAN-301 D1): this helper correlates through
   * {@code correlatedMethodStrict} — the multi_type_file abstention
   * retries with owner-scoped bijection siblings and the window guard,
   * so a multi-type child CANONICALIZES (K125: the index renders the
   * obscured parameter as the nested qualified name, so the genuine
   * overload stays distinct and both facts survive). The remaining
   * one-side-correlated shapes are the abstentions the retry does not
   * fix — comment-corrupted parameters (the #301 D2 recovery's) and
   * bijection abstentions (the #301 D3 same-CU twin guards'; the
   * cross-file mixed-domain arm keeps the documented EXTRA fact,
   * emitted at POSSIBLE, never a false DEFINITE — the K122
   * one-side-correlated over-approximation pin).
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
          JavacStrictMemberCorrelation.of(scanner)
              // #301 (PLAN-301 D1): the STRICT variant — the observer
              // key machinery is the only consumer; the retry tolerates
              // ONLY the multi_type_file abstention from a non-build-
              // failed index, with owner-scoped bijection siblings and
              // the declaration-window guard preserved. Cells C1-C3.
              .correlatedMethodStrict(file, scanner.ownerTypeFor(file, method), method)
              .memberOptional();
      if (correlated.isPresent()) {
        JavacSourceSymbolIndex.MemberInfo member = correlated.orElseThrow();
        // #238 item 1 (CR-D): the canonical key carries a \u0001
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
    return textSignatureKey(file, method);
  }

  /**
   * The TEXT-domain signature key of one textual declaration (#301 D4,
   * single-sourced): byte-identical to the former inline fallback arm
   * of {@link #observerSignatureKey} — the fallback arm, both D3 twin
   * guards, and NOTHING else flow through this helper. A hand-rolled
   * variant anywhere is the "silently never matches" defect (the
   * twin comparisons silently stop firing); a divergent render must
   * redden exactly the twin cells (mutation P11(i)).
   */
  static String textSignatureKey(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.MethodInfo method) {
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
