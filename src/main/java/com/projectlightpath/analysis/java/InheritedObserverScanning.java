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
 *
 * <p>PMD GodClass receipt (suppressed at class level, the
 * InheritedInjectionKeys precedent): CR2 round-4's K183 guard added
 * the shared text-key helper and the twin-map builder to this class
 * (WMC=51, TCC=0%) — the TCC term is the STATELESS-UTILITY artifact
 * (every method is a pure static function; there is no shared field
 * state for method pairs to cohere around), and the WMC term counts
 * the branch inventory of a deliberately complete observer-witness
 * domain (map assembly, base eligibility, the per-child signature
 * walk, the canonical/text key builder with its strict-retry arm,
 * and now the same-file twin guard — a single cohesive key-domain
 * contract shared by the map, the subclass collision check, and the
 * gate-side lookup). Splitting the domain across further files would
 * fragment a contract the K-series receipts pin as one; the K183
 * placement-mandate review (PLAN-243-CR2 §6(C)) explicitly located
 * the twin comparison INSIDE witnessedObserverSignatureKeys where
 * its same-CU scope is structural.
 */
@SuppressWarnings("PMD.GodClass")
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
    // PLAN-243-CR3-R13 impl-review round-1 finding 2 (thread
    // 4923679871's class-closure at the OBSERVER channel): the
    // scan-local index of direct children keyed by resolved
    // superclass — ONE resolution pass over files×typeDeclarations
    // (the injection channel's e6cbd3e3 shape, transposed). The
    // per-base child walk below iterates ONLY the indexed children,
    // never re-resolving per base (the N-bases × M-children × files
    // walk becomes N + M + Σindexed). BEHAVIOR-IDENTICAL: the index
    // enumerates exactly the children the old loop found.
    Map<String, List<ObserverChild>> childrenBySuperclass = new HashMap<>();
    for (SourceMetadataScannerState.SourceFile file : scanner.files()) {
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(file)) {
        String typeName = scanner.typeContaining(file, type.start());
        InheritedSuperclassResolution.extendedSuperclass(scanner, file, typeName)
            .ifPresent(resolved ->
                childrenBySuperclass.computeIfAbsent(resolved, key -> new ArrayList<>())
                    .add(new ObserverChild(file, typeName)));
      }
    }
    Map<String, Set<String>> result = new HashMap<>();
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
        Set<String> observesMethodSignatureKeys =
            observesMethodSignatureKeys(scanner, file, typeName);
        if (!observesMethodSignatureKeys.isEmpty()) {
          Set<String> witnessed = witnessedObserverSignatureKeys(
              scanner, typeName, observesMethodSignatureKeys,
              file, observesMethodTextTwinKey(scanner, file, typeName),
              consumeEventAutoAddScopeTypes, schedulerAutoAddScopeTypes,
              childrenBySuperclass.getOrDefault(typeName, List.of()));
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
   * CDI_OBSERVES_ANNOTATIONS canonical set); empty when the type
   * declares none.
   */
  private static Set<String> observesMethodSignatureKeys(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String typeName) {
    Set<String> result = new HashSet<>();
    for (SourceMetadataScannerState.MethodInfo method
        : unshadowedCanonicalObservesMethods(scanner, file, typeName)) {
      result.add(observerSignatureKey(scanner, file, method));
    }
    return result;
  }

  /**
   * CR3 R6 (CPD receipt, the REFACTOR_243_R6_cpd commit): the
   * base-key pass and the twin-map pass ran the IDENTICAL admit
   * pipeline over the type's own methods — the owner pre-filter,
   * the K190b shadow gate, then the canonical-@Observes occurrence
   * test. ONE shared walk now feeds both passes
   * (behavior-identical: same filters, same order, same admitted
   * set). #246 item B: typeName is the occurrence's owner (the
   * loop pre-filters on it — in-scope by construction).
   * #238 seed S2 (thread C6BFi): strip comments BEFORE masking —
   * the same order as the mint-side fix (the mask must never see
   * comment content; matchingDelimiter pairs commented parens and
   * can suppress an inherited-observer witness). #238 seed S2:
   * maskStringLiterals interposed (the full C7vu5 discipline — a
   * two-literal shape around the real @Observes no longer
   * suppresses the witness mint, K127g).
   * CR3 §5.3 (round-7 4907176356, K196): the K190b shadow gate is
   * PER-OCCURRENCE, not per-method — the round-6 method-level gate
   * declined a method carrying BOTH spellings under an inherited
   * namesake wholesale, losing the QUALIFIED canonical fact. Under
   * a namesake the walk blanks the SIMPLE spellings from the
   * masked parameter window (the per-occurrence simple-spelling
   * discrimination's mirror) and the
   * canonical admit runs over the surviving QUALIFIED spellings; a
   * simple-only window blanks to nothing and declines (the K190b
   * pin), a qualified canonical occurrence still admits (K196),
   * and a namesake-free window is byte-identical to the round-6
   * pipeline.
   */
  private static List<SourceMetadataScannerState.MethodInfo>
      unshadowedCanonicalObservesMethods(
          SourceMetadataScanner scanner,
          SourceMetadataScannerState.SourceFile file,
          String typeName) {
    boolean inheritedObservesNamesake =
        InheritedSuperclassResolution.inheritedMemberTypeShadowsImportIncludingSelf(
            scanner, file, "Observes", typeName);
    List<SourceMetadataScannerState.MethodInfo> admitted
        = new ArrayList<>();
    for (SourceMetadataScannerState.MethodInfo method
        : SourceMetadataScanner.methods(file)) {
      if (!scanner.typeContaining(
              file, SourceMetadataScanner.declarationStart(file, method.start()))
          .equals(typeName)) {
        continue;
      }
      String masked = SourceMetadataScanner.maskAnnotationArguments(
          SourceMetadataScanner.maskStringLiterals(
              SourceMetadataScanner.stripComments(method.parameters())));
      String arbitrated =
          inheritedObservesNamesake ? simpleObservesBlanked(masked) : masked;
      if (!SourceMetadataScanner.canonicalAnnotationOccurrences(
              file,
              typeName,
              arbitrated,
              "Observes", observesCanonicalNames(), false)
          .isEmpty()) {
        admitted.add(method);
      }
    }
    return admitted;
  }

  /**
   * CR3 §5.3 (round-7 4907176356): blanks the SIMPLE
   * {@code @Observes} spellings from the masked parameter window —
   * an equal-length space fill, so the canonical admit that follows
   * runs over the surviving QUALIFIED spellings only. The mint
   * anchors at the '@', and a qualified spelling carries its dots
   * before the simple name, so the literal "{@code @Observes}"
   * never appears inside a qualified occurrence; annotation ARGS
   * are already blanked by the caller's mask, so a nested
   * {@code @Wrap(@Observes)} value cannot survive here.
   */
  private static String simpleObservesBlanked(String masked) {
    // CR3 §11.1 REV 2 (round-9, the plan-review class-sweep fold): the
    // SAME complete-identifier tail as the TextLayer09 seam — the old
    // `@Observes\b` fired at the `$'/Unicode junction and blanked a
    // LOOKALIKE annotation's prefix. Class-consistency only, NOT
    // behavior-observable: a `$'-tailed lookalike is a DIFFERENT
    // annotation and declines either way (pre-fix it was blanked from
    // the window; post-fix the tail-blocked occurrence streams see
    // nothing), and the genuine `@Observes(args)` is blanked by both
    // tails ('(' is not an identifier part) — the receipt-why-no-pin
    // record, PLAN-243-CR3 §11.1(a), the §5.11 discipline.
    // #280 R15 T6 (4935586439, K227): the tail is the TextLayer09
    // seam's OWN ignorable-tolerant constant, CONSULTED directly
    // (never hand-copied — the transposed-copy drift rule): U+200C is
    // an identifier part, so the OLD not-part boundary MISSED the
    // suffixed spelling while the occurrence seam ADMITTED it — the
    // shadow-blind blanking left it intact and the inherited-namesake
    // rejection never saw the occurrence (the false observer
    // entrypoint, the bot's step-by-step).
    return java.util.regex.Pattern
        .compile("@Observes"
            + SourceMetadataScannerTextLayer09.IGNORABLE_TOLERANT_TAIL)
        .matcher(masked)
        .replaceAll(match -> " ".repeat(match.group().length()));
  }

  /**
   * The CANONICAL base keys' TEXT twins (#243 round-4 4905615063,
   * cell K183): one entry per observed method whose
   * {@link #observerSignatureKey} took the canonical branch — the
   * key mapped to the SAME method's plain TEXT rendering (built by
   * the ONE shared {@link #textSignatureKey} helper, exactly what
   * an uncorrelated declaration renders, comment contents blanked
   * by the parameter extraction). A same-COMPILATION-UNIT child
   * declaring the text twin suppresses the canonical base key (the
   * pre-#243 text-text suppression, restored in-CU only); a
   * hand-rolled twin (raw substring, comments left in, missing
   * return type) would silently never match — hence the shared
   * helper. Base methods that kept the TEXT key are NOT mapped:
   * the text key itself is already their comparable form.
   */
  private static Map<String, String> observesMethodTextTwinKey(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String typeName) {
    if (!JavacSourceSymbolIndex.enabled()) {
      return Map.of();
    }
    Map<String, String> twins = new HashMap<>();
    for (SourceMetadataScannerState.MethodInfo method
        : unshadowedCanonicalObservesMethods(scanner, file, typeName)) {
      String key = observerSignatureKey(scanner, file, method);
      String twin = textSignatureKey(file, method);
      if (!key.equals(twin)) {
        twins.put(key, twin);
      }
    }
    return twins;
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
   * CR3 1.6 (4906532066, K192): the child's combined signature
   * view — the declared key set PLUS, for every child method whose
   * key took the canonical branch, the SAME shared textSignatureKey
   * twin (canonical key to text twin). The child-side mirror
   * suppresses a base when a declared CANONICAL key's text twin
   * equals the base's TEXT key (same file only — the same-CU
   * constraint both mirror directions carry).
   */
  private record ChildSignatureView(
      Set<String> declared,
      Map<String, String> canonicalTwinByCanonicalKey) {}

  private static ChildSignatureView declaredSignatureView(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String typeName,
      Set<String> baseNames) {
    Set<String> declared = new HashSet<>();
    Map<String, String> twins = new HashMap<>();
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
      String twin = textSignatureKey(file, method);
      if (!key.equals(twin)) {
        twins.put(key, twin);
      }
    }
    return new ChildSignatureView(declared, twins);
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
  /** One indexed observer child: its file and rendered type name. */
  private record ObserverChild(
      SourceMetadataScannerState.SourceFile file,
      String typeName) {}

  /**
   * RECEIPTED BOUNDARY (impl-review round-1 finding 3, thread
   * 4920894523's class at the OBSERVER channel): this witness admits
   * children purely on SOURCE evidence — a child with an INACTIVE
   * binding row still witnesses its base's observer keys and the
   * inherited entrypoint emits. The channel is scanner-level
   * (messageListenerMethods has no model context — threading the
   * candidate rows would cascade the whole entrypoint scan's
   * signatures); the fix is a follow-up with its own plan, flagged to
   * the owner. The injection channel's K213 fix does not reach here.
   */
  private static Set<String> witnessedObserverSignatureKeys(
      SourceMetadataScanner scanner,
      String baseTypeName,
      Set<String> baseObserverSignatureKeys,
      SourceMetadataScannerState.SourceFile baseDeclarationFile,
      Map<String, String> textTwinKeyByCanonicalKey,
      Set<String> consumeEventAutoAddScopeTypes,
      Set<String> schedulerAutoAddScopeTypes,
      List<ObserverChild> indexedChildren) {
    // #238 seed S2 (C-p1N): one name-prefix set per BASE, shared by
    // every child walk (verdict-preserving — see baseKeyNames).
    Set<String> baseNames = baseKeyNames(baseObserverSignatureKeys);
    Set<String> witnessed = new HashSet<>();
    // finding 2: iterate ONLY the indexed children of THIS base.
    for (ObserverChild child : indexedChildren) {
      SourceMetadataScannerState.SourceFile file = child.file();
      String typeName = child.typeName();
      if (typeName.equals(baseTypeName)) {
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
      // #238 seed S2 (C-p1N): the child walk is pre-filtered by
      // NAME — both key domains start method.name() + '\u0000', so
      // key equality implies name equality; a child method whose
      // name is not among the base keys' name prefixes can never
      // contribute a colliding key and is skipped BEFORE the
      // correlation walk (bounds the per-method walk C7vvP left).
      ChildSignatureView view =
      declaredSignatureView(scanner, file, typeName, baseNames);
      Set<String> declared = view.declared();
      for (String key : baseObserverSignatureKeys) {
        // #243 CodeRabbit round-4 4905615063 (K183): the SAME-FILE
        // text-twin suppression. The strict retry canonicalizes the
        // BASE's key while a comment-corrupted child override stays
        // TEXT — the pre-#243 text-text suppression would have cost
        // the base its key, and the cross-domain comparison cannot.
        // Identical parameter text in ONE compilation unit binds
        // identically (JLS 6.4.1 — one CU, one import context), so
        // the child's declared TEXT twin suppresses the base key.
        // NEVER cross-file: a same-spelled parameter can resolve to
        // a DIFFERENT type in another CU (the K163 hazard) — hence
        // the base-declaration file threaded here and the twin map
        // built per (file, type) beside the base keys, never at the
        // union-merge or the lookup (where a same-named base from
        // another file could match a cross-file twin). The guard
        // fires only for CANONICAL base keys (the textual fall-back
        // arm is the text key itself and needs no twin).
        // DOCUMENTED RESIDUAL (decline-direction, unpinned): an
        // intra-CU member/local namesake (the K125 mechanism) can
        // rebind an identical spelling in the child scope while its
        // correlation abstains comment-corrupted — the twin still
        // matches and the base's genuine observer is over-suppressed
        // (a lost fact, contrived; every pinned obscuring cell —
        // K125 — is cross-file). Any widening is follow-up scope.
        // PMD CognitiveComplexity forced the comparison into ONE helper
        // (textTwinSuppresses) — behavior identical, placement
        // documented per AGENTS.
        if (!declared.contains(key)
        && !textTwinSuppresses(
        file, baseDeclarationFile, textTwinKeyByCanonicalKey, key, declared)
        && !childSideTwinSuppresses(
        file, baseDeclarationFile,
        view.canonicalTwinByCanonicalKey(), key, declared)) {
          witnessed.add(key);
        }
      }
    }
    return Set.copyOf(witnessed);
  }

  /**
   * The K183 same-file text-twin test (one helper — the PMD
   * CognitiveComplexity extraction): TRUE only when the child walk's
   * file IS the base's declaring compilation unit AND the child's
   * declared set contains the canonical base key's TEXT twin (an
   * absent twin entry is a NON-suppression via the empty-string
   * getOrDefault — a text twin is never the empty string because
   * every key segment is non-empty by construction).
   */
  private static boolean textTwinSuppresses(
      SourceMetadataScannerState.SourceFile childFile,
      SourceMetadataScannerState.SourceFile baseDeclarationFile,
      Map<String, String> textTwinKeyByCanonicalKey,
      String key,
      Set<String> declared) {
    return childFile.path().equals(baseDeclarationFile.path())
        && declared.contains(textTwinKeyByCanonicalKey.getOrDefault(key, ""));
  }

  /**
   * CR3 1.6 (4906532066, K192): the CHILD-side mirror of the
   * same-file text-twin guard — TRUE only when the child walk's
   * file IS the base's declaring compilation unit AND the child
   * declares a CANONICAL key whose TEXT twin equals the base's
   * (text) key: the pre-retry text-text comparison suppressed the
   * base there, and the retry's one-side canonicalization (the
   * base's correlation abstaining while the child correlates)
   * must not lose it. Same file only (the K153c cross-file
   * boundary — the same-CU constraint both mirror directions
   * carry); the base-side direction (4905615063) remains bounded
   * by the documented residual's terms.
   *
   * <p>CR3 §8.10 (round-8, 4906532066's follow-up 4907579304 —
   * the SYMMETRIC accepted residual, disposition (a)): this guard
   * compares FILE PATH and TEXT KEYS, never parameter TYPES — an
   * intra-CU namesake (the base's {@code Event} top-level, the
   * child's {@code Child.Event} nested) can rebind the same
   * spelling when the base correlation abstains and the child
   * correlates, so the guard can suppress a genuine base observer.
   * The residual is DECLINE-direction (over-suppression LOSES a
   * fact, never fabricates a DEFINITE — the AGENTS primary-bug-
   * class principle) and is the MIRROR of the bot's own accepted
   * base-side case (4905615063: "I accept the intra-compilation-
   * unit namesake case as a documented residual for this PR",
   * 21:07) — the twin exists BECAUSE correlation abstains in
   * exactly these shapes; the text twin IS the fallback when
   * identity cannot be proven, and a metadata-based identity check
   * would abstain on the same shapes (no metadata channel is live
   * where the twin fires: in the bot's own example the CHILD
   * correlates but the BASE does not, and without the namesake the
   * twin is correct anyway). Boundary receipt: every pinned
   * obscuring cell is cross-file (the K125 family — the obscuring
   * nested types live in the CHILD file, relative to the base).
   * Any identity-safeguard widening is #246/follow-up scope,
   * cited, never in-PR.
   */
  private static boolean childSideTwinSuppresses(
      SourceMetadataScannerState.SourceFile childFile,
      SourceMetadataScannerState.SourceFile baseDeclarationFile,
      Map<String, String> childCanonicalTwinByCanonicalKey,
      String baseKey,
      Set<String> declared) {
    if (!childFile.path().equals(baseDeclarationFile.path())) {
      return false;
    }
    for (Map.Entry<String, String> entry
        : childCanonicalTwinByCanonicalKey.entrySet()) {
      if (entry.getValue().equals(baseKey) && declared.contains(entry.getKey())) {
        return true;
      }
    }
    return false;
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
   * SUPERSEDED. The mixed-domain truth (per the #238 record:
   * round 14, C-p1U; CORRECTED by #243 item 3 for the multi_type_file
    * arm): when only ONE side correlates, a GENUINE override
    * compares across domains and falls OPEN — the base keeps an
    * EXTRA fact, emitted at POSSIBLE, never a false DEFINITE (the
    * same one-side-correlated over-approximation K122 pins for the
    * un-correlated set). Since #243 item 3 (C7vvL) the
    * multi_type_file ABSTENTION no longer strands a side in the
    * TEXT domain: the STRICT retry correlates it (K153), so the
    * residual now covers only the OTHER abstention causes
    * (comment-corrupted, error-typed, absent, window-mismatched —
    * plus a strict retry that also abstains). The tag still
    * protects K125's obscured overload — under the retry K125's
    * child CORRELATES to the NESTED demo.Child125.java.lang.String
    * and the keys stay genuinely different; the tag remains the
    * fallback when the retry also abstains.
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
      JavacMemberCorrelation correlation = JavacMemberCorrelation.of(scanner);
      JavacCorrelation correlated =
          correlation.correlatedMethod(file, scanner.ownerTypeFor(file, method), method);
      // #243 item 3 (C7vvL): the STRICT observer-key retry — fired
      // ONLY when the standard path abstained with multi_type_file
      // (a non-build-failed index by construction: withSilencedEvidence
      // converts build-failed abstentions to EMPTY, so the abstention
      // code is absent there and the retry cannot fire). The retry
      // keeps every other abstention guard and the windowed offset
      // identity (JavacMemberCorrelation.correlatedMethodStrict); a
      // retry that also abstains hands the member to the TEXT arm —
      // the K125 fallback defense (the \u0001 tag then holds the
      // cross-domain line exactly as it did before #243).
      if (correlated.memberOptional().isEmpty()
          && correlated.abstentionOptional()
              .map(evidence -> evidence.code().equals("multi_type_file"))
              .orElse(false)) {
        correlated = correlation.correlatedMethodStrict(
            file, scanner.ownerTypeFor(file, method), method);
      }
      Optional<JavacSourceSymbolIndex.MemberInfo> member =
          correlated.memberOptional();
      if (member.isPresent()) {
        JavacSourceSymbolIndex.MemberInfo info = member.orElseThrow();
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
        for (String parameter : info.parameterTypes()) {
          key.append('\u0001').append(parameter.replaceAll("\\s+", "")).append(',');
        }
        return key.append('\u0000')
            .append(info.returnType().replaceAll("\\s+", ""))
            .toString();
      }
    }
    return textSignatureKey(file, method);
  }

  /**
   * The method's plain TEXT signature key — the fall-back arm of
   * {@link #observerSignatureKey} and the twin builder of
   * {@link #observesMethodTextTwinKey} (ONE shared rendering, so an
   * uncorrelated declaration and a canonical key's twin compare
   * byte-for-byte: parameters extracted over the declaration-masked
   * source — comment interiors blanked — the {@code \\s+} strip,
   * {@code \\u0000}, and the return type. Single-sourced by design;
   * a hand-rolled variant silently never matches the twin).
   */
  private static String textSignatureKey(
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
