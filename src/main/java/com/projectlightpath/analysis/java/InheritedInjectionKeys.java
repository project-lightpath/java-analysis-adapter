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
@SuppressWarnings({"PMD.GodClass", "PMD.CyclomaticComplexity"})
final class InheritedInjectionKeys {

  /** The canonical spellings for the direct-@Inject gate (CR2 fix 1). */
  private static final java.util.Set<String> CANONICAL_INJECT_ANNOTATIONS =
      java.util.Set.of("jakarta.inject.Inject");

  /**
   * #280 R16 (K234, impl-review round-1 finding 1): the javac error
   * codes that NEVER drop members from the index — the ATTRIBUTE-
   * phase symbol-RESOLUTION failures (the stub-less fixture
   * harness's ever-present class: unresolved jakarta imports record
   * doesnt.exist / cannot.find.symbol, and an unresolvable
   * SUPERCLASS records cant.resolve on the child — javac's ENTER
   * phase has already entered every declared member by then, so the
   * inventory is complete; probed by run). Every other recorded
   * code — PARSE-phase errors (illegal.start.of.type, expected, ...)
   * — may have dropped members and must not attest a zero index
   * count; the allowlist direction is fail-safe (an unknown benign
   * code over-abstains, the safe direction).
   *
   * <p>ORDER-NONDETERMINISM receipt (probed by run): the codes a
   * fixture file records VARY with javac's unit-iteration order (a
   * child attributed before its superclass records cant.resolve;
   * after, it does not) — the same run-to-run variance class as the
   * source-root directory iteration. The allowlist must therefore
   * cover the RESOLUTION FAMILY, never only the codes one
   * observation happened to record.
   */
  private static final java.util.Set<String> MEMBER_PRESERVING_ERROR_CODES =
      java.util.Set.of(
          "compiler.err.doesnt.exist",
          "compiler.err.cannot.find.symbol",
          "compiler.err.cannot.access",
          "compiler.err.cant.resolve",
          "compiler.err.cant.resolve.location",
          "compiler.err.cant.apply.symbol");

  /**
   * True when the point fails ANY of the four witness-local
   * defenses — the type-member scope gate (the anchor-skip index:
   * a METHOD match anchored AT a boundary char gates at +1), the
   * masked-vs-raw literal-anchor probe, the static/final boundary
   * window, or the canonical direct-@Inject gate (CR2 fix 1 +
   * §5.4). SINGLE-SOURCED for three consumers (the reviewer
   * rounds' composition): the witness builder's member
   * collection, the producer-evidence branch of the member gate
   * (CodeRabbit round-1 CR-3: the branch must not admit a static
   * or phantom member the candidate arms would fabricate through
   * the #246 seam), and the witness LOOKUP (CR-6: a literal-twin
   * observation with the same member NAME as a real witnessed
   * field must not mint through the lookup).
   *
   * <p>BRAND DISJUNCTION (recorded, CR2 §1 fixes-spec): the upstream
   * MINT accepts Inject|Autowired|Resource; this defense requires a
   * canonical {@code jakarta.inject.Inject} occurrence. No green cell
   * pins a non-@Inject point through the NEW arms (this is the
   * defense's arm-scope argument); the defense gates ONLY the
   * producer conjunct of the member gate, the witness map building,
   * and the witness lookup — the member gate's other arms keep
   * their pre-existing behavior.
   */
  static boolean witnessPointDefensesDecline(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.InjectionPoint point) {
    return !isTypeMemberPosition(point)
        || memberStaticOrFinal(point)
        || directCanonicalInjectAbsent(scanner, point);
  }

  /**
   * The CANONICAL direct-@Inject gate (CR2 fix 1 + §5.4, bots
   * 4904313845 + 4904627074): the args-masked declaration window
   * must carry an @-anchored, qualified-prefix-tolerant
   * {@code @Inject} occurrence whose IDENTITY is canonical — the
   * WRAPP-brand-blind mint regex admits a same-simple-named
   * QUALIFIED spelling ({@code @demo.Inject}), and such a point is
   * not a jakarta {@code @Inject} declaration; it must never admit
   * through the NEW arms. The gate rides the #246 item B
   * owner-scoped helper: a bare type NAME Inject (TextLayer09's
   * regex anchors at the '@', so a plain word never matches) is
   * filtered by the canonical set, and a MEMBER type named Inject
   * shadowing the single-type import inside the owner's enclosing
   * body is rejected by the helper's shadow discipline
   * (memberTypeShadowsImportFor, JLS 6.4.1) — the §5.4 seam shared
   * with fix 3's class. Annotation ARGS are already blanked in the
   * window, so a nested {@code @Wrap(@Inject)} VALUE never counts
   * as a direct occurrence (the #250 mint-level closure pins the
   * mint half; this gate pins both NEW arms).
   *
   * <p>RESIDUAL HISTORY (CR3 §5.17, replacing the R5 note): the
   * former paragraph claimed a genuine jakarta {@code @Inject}
   * spelled plainly under an ON-DEMAND import
   * ({@code import jakarta.inject.*;}) declines here — superseded
   * by the wildcard leg below, which admits the arbitrated shape.
   * The @Observes half of the R5 residual REMAINS (decline-direction,
   * the same seam family the @Observes base-eligibility gate
   * already manifests — that half's resolution is #246/follow-up
   * scope): the observer gates' simple-spelling admits under
   * wildcard imports ride the same shared
   * {@code canonicalAnnotationOccurrences} seam, whose
   * simple-spelling arm admits via explicit single-type imports
   * only ({@code importedTypes} has no wildcard arm), and widening
   * the shared helper is #246 scope, never in-PR.
   */
  private static boolean directCanonicalInjectAbsent(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.InjectionPoint point) {
    String window = maskedDeclarationWindow(point);
    if (window == null || window.isEmpty()) {
      // Consistent with the static/final defense: a NULL window is
      // the literal-anchor decline and an EMPTY one a malformed
      // window — both fail-closed, never a silent pass.
      return true;
    }
    // CR3 §5.2 (round-7 4907176330): the PRE-NAMESAKE
    // qualified-canonical test. A QUALIFIED CANONICAL occurrence —
    // the source carries a '.' AND the annotationType is in
    // CANONICAL_INJECT_ANNOTATIONS — is immune to every simple-name
    // shadow (JLS 6.4.1 binds SIMPLE names only), so it admits
    // BEFORE the inherited-namesake gate that would otherwise lose
    // the qualified canonical fact (K195). A FOREIGN qualified
    // spelling (@other.Inject) fails the canonical-identity
    // conjunct and falls through to the gates below (K195's
    // combined control pins the discrimination). The single-type
    // arm stays BELOW the namesake gate UNCHANGED: its
    // simple-spelling admit is same-file-guarded only (invisible
    // to a cross-file inherited namesake), and hoisting its
    // UNGUARDED qualified admit above the gate would re-admit
    // K191i's inherited-namesake window through it and fabricate
    // the inherited fact — the primary bug class.
    boolean qualifiedCanonicalInjectOccurrence =
        SourceMetadataScanner.annotationOccurrences(window, "Inject").stream()
            .anyMatch(occurrence -> occurrence.source().contains(".")
                && CANONICAL_INJECT_ANNOTATIONS.contains(
                    SourceMetadataScanner.annotationType(occurrence.source())));
    if (qualifiedCanonicalInjectOccurrence) {
      return false;
    }
    // The SIMPLE-spelling shadow predicates shared by BOTH import
    // arms (CR3 1.4(b)/1.5, the plan-review's shared form): an
    // INHERITED member type named Inject binds the simple spelling
    // per JLS 6.4.1 — shadowing BOTH the single-type import and the
    // on-demand import (the K36 receipt) — so the check lives at
    // the gate's shared admit decision, never inside the shared
    // canonicalAnnotationOccurrences helper.
    boolean inheritedInjectNamesake =
        InheritedSuperclassResolution.inheritedMemberTypeShadowsImportIncludingSelf(
            scanner, point.file(), "Inject", point.ownerType());
    if (inheritedInjectNamesake) {
      return true;
    }
    // The SINGLE-TYPE-import arm (the R5 gate): the qualified
    // spellings and the canonical-import simple spelling admit.
    if (!SourceMetadataScannerTextLayer12.canonicalAnnotationOccurrences(
            point.file(), point.ownerType(), window, "Inject",
            CANONICAL_INJECT_ANNOTATIONS, false)
        .isEmpty()) {
      return false;
    }
    if (arbitratedSimpleInjectAdmit(
            scanner, point.file(), point.ownerType(), window)) {
      return false;
    }
    return true;
  }


  /**
   * PLAN-243-CR3-R13 item F (thread 4920879856 — the mint-site
   * inherited-namesake gate, the per-marker form): a cross-file
   * superclass's PUBLIC member type named an injection marker
   * shadows the subclass's SIMPLE spelling per JLS 6.4.1 (the K36
   * receipt: inherited member types sit above BOTH the single-type
   * import and the on-demand import) — but the three mint sites
   * (InjectionMemberScanning fields/initializers,
   * FrameworkInjectionScanning constructors) consult only the
   * window-level registry/arbiter arms, which see same-file
   * namesakes, never the inherited one. The gate is evaluated PER
   * ADMITTING MARKER (Inject/Autowired/Resource with their own
   * canonical sets): a marker with a SIMPLE occurrence in the
   * window whose inherited namesake shadows it declines the mint —
   * UNLESS the window also carries a QUALIFIED CANONICAL occurrence
   * of that marker (the pre-gate; qualified spellings resolve
   * directly per JLS 6.5 and never see the namesake check's
   * simple-name input — the witness lane's own :157-164 order,
   * transposed). Fail-closed for the mint: an over-veto drops a
   * genuine admit (decline-direction), an under-veto fabricates a
   * fact (the primary bug class).
   */
  static boolean inheritedNamesakeBlocksMint(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String owner,
      String maskedBlock) {
    // R14 Fix A (the bot's 4925269556): the block is PER BINDING
    // MARKER — a sibling marker's shadowed simple occurrence must not
    // veto a window where ANOTHER marker independently binds
    // canonical (the bot's shape: the qualified @jakarta.inject.Inject
    // died beside a shadowed @Autowired). The naive "unshadowed
    // simple admits" clause FABRICATES (an unshadowed simple
    // occurrence binds nothing without its import — the k222b
    // counterexample), so each marker admits only under the BINDING
    // disjunction, the arms CONSULTED DIRECTLY (never transposed — a
    // 3-conjunct copy of the arbiter's 7-conjunct leg is a drift
    // hazard and left the spaced single-type arm open):
    //   qualifiedCanonical(marker)
    //   ∨ surfaceDeclared(marker) ∧ ¬inheritedNamesake(marker)
    //   ∨ (Inject ∧ arbitratedSimpleInjectAdmit ∧ ¬inheritedNamesake)
    // gate-admits ⊆ mint-admits, so no-block always leaves the mint a
    // genuine ground; block fires whenever no marker would bind
    // canonically (a superset of the inherited-blind-admit case — a
    // foreign-qualified-only window blocks too, and the mint's own
    // consults decline it anyway; decline-safe both directions).
    boolean anyAdmittingMarker = false;
    boolean anyOccurrence = false;
    for (String marker : List.of("Inject", "Autowired", "Resource")) {
      List<SourceMetadataScannerState.AnnotationOccurrence> occurrences =
          SourceMetadataScanner.annotationOccurrences(maskedBlock, marker);
      if (occurrences.isEmpty()) {
        continue;
      }
      anyOccurrence = true;
      boolean qualifiedCanonical = occurrences.stream()
          .anyMatch(occurrence -> occurrence.source().contains(".")
              && AnnotationSurfaceRegistry.canonicalSet(
                      AnnotationSurfaceRegistry.row(
                          AnnotationSurfaceRegistry.Kind.INJECTION_MARKER, marker))
                  .contains(SourceMetadataScanner.annotationType(occurrence.source())));
      if (qualifiedCanonical) {
        anyAdmittingMarker = true;
        continue;
      }
      boolean shadowed =
          InheritedSuperclassResolution.inheritedMemberTypeShadowsImportIncludingSelf(
              scanner, file, marker, owner);
      if (shadowed) {
        continue;
      }
      if (AnnotationSurfaceRegistry.surfaceDeclared(
              AnnotationSurfaceRegistry.row(
                  AnnotationSurfaceRegistry.Kind.INJECTION_MARKER, marker),
              file, owner, maskedBlock)) {
        anyAdmittingMarker = true;
        continue;
      }
      if ("Inject".equals(marker)
          && arbitratedSimpleInjectAdmit(scanner, file, owner, maskedBlock)) {
        anyAdmittingMarker = true;
      }
    }
    return anyOccurrence && !anyAdmittingMarker;
  }
  /**
   * MERGE_FIX (#253, PR #263 reconciliation, 2026-12-14): the
   * #243 wildcard and spaced-single-type admit legs, hoisted out of
   * {@link #directCanonicalInjectAbsent} into a SHARED consult so the
   * injection-marker MINT sites (InjectionMemberScanning's
   * field/method arms, FrameworkInjectionScanning's constructor
   * consults) can admit the same arbitrated shapes the witness-lane
   * arbiter adjudicates. The sibling registry pilot (#263) replaced
   * the loose {@code hasInjectionAnnotation} mint consult with the
   * canonical-strict {@code AnnotationSurfaceRegistry
   * .injectionAnnotationDeclared} — correct for its lookalike and
   * namesake axes, but single-type-import-only
   * ({@code importedTypes} has no wildcard arm), so every
   * plain-@Inject-under-{@code jakarta.inject.*} candidate point
   * stopped being MINTED and the eight round-7..10 wildcard-leg
   * cells (k191/k194/k197/k203/k204/k205b/k206/k207) lost their
   * genuine inherited facts (expected 1, was 0). This method is the
   * EXACT leg set the arbiter has adjudicated since round 7 — same
   * clauses, same order, same conjuncts — so the mint admits
   * precisely the shapes the arbiter would admit and nothing more:
   * no lookalike shape (no wildcard import), no namesake shadow
   * (clauses (c)/(d)/(e) and the static-import conjunct hold), and
   * no nested-VALUE occurrence (the window is argument-masked by
   * every caller). The registry's canonical consult stays the FIRST
   * arm at every call site; this is the arbitrated FALLBACK for the
   * wildcard-bound simple spelling only (the #264 trust-with-probe
   * model, inject lane). Boolean convention: TRUE = the arbitrated
   * admit HOLDS (the plain spelling binds canonical); FALSE =
   * decline. (The legs' original home,
   * {@link #directCanonicalInjectAbsent}, carries the INVERSE
   * convention — true = absent/decline — the two adapters compose
   * the inversion explicitly at their call sites.)
   */
  static boolean arbitratedSimpleInjectAdmit(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String ownerType,
      String window) {
    // CR3 1.5 (4906532047, K191): the WILDCARD leg — a plain
    // @Inject under 'import jakarta.inject.*;' is the
    // ArC-truthful binding when the file is arbitration-clean.
    // The five clauses (the plan's closed arbitration):
    if (sourceWideWildcardInjectImport(file)
        // CR3 §5.1 (round-7 4907176332 + implrev-1): the
        // WINDOW-LEVEL occurrence conjunct. The five clauses are
        // all FILE-level, so a FOREIGN-QUALIFIED @other.Inject
        // point — or a token surviving only inside masked
        // annotation ARGS (@Wrap(@Inject)) — in a
        // wildcard-importing file passed every one of them and
        // ADMITTED (K194, the false-DEFINITE class; the leg's
        // former rationalizing comment — "a simple occurrence
        // exists because the mint minted it" — was FALSE: the
        // brand-blind mint also mints qualified spellings). The
        // window must carry a SIMPLE-spelling @Inject occurrence
        // (a source with no '.', the per-occurrence simple-spelling
        // discrimination's Inject mirror).
        && SourceMetadataScanner.annotationOccurrences(window, "Inject").stream()
            .anyMatch(occurrence -> !occurrence.source().contains("."))
        && !singleTypeInjectImportPresent(file)
        && !samePackageTopLevelInject(scanner, file, ownerType)
        && !sameCompilationUnitTopLevelInject(file)
        && !SourceMetadataScannerTextLayer12.memberTypeShadowsImportFor(
            file, "Inject", ownerType)
        // CR3 §8.4 (round-8, 4907557144): the STATIC-IMPORT
        // conjunct — a single-static-import of a foreign Inject
        // (`import static other.Holder.Inject;` + the wildcard,
        // compact or spaced) binds the simple spelling per JLS
        // 6.4.1 and must decline the plain @Inject (pre-fix the
        // static keyword escaped every clause of the leg — clause
        // (c) matches only the `import <segments>.Inject;` form).
        // The anchored form never declines the ON-DEMAND static
        // import (`import static other.Inject.*;` — never shadows,
        // JLS 6.4.1). ROUND-9 §11.9 (4914638912 — the bot's own
        // correction): the former note claimed the bot's suggested
        // optional-`static` broadening of clause (c) "would lose
        // that genuine admit" by declining the on-demand form —
        // FALSE: that regex requires only whitespace and `;` after
        // `Inject`, so it does NOT match the on-demand form either;
        // the conjunct form was chosen for its JLS-6.4.1-precise
        // walk-local placement and member-import anchoring, not for
        // excluding the on-demand form. ROUND-9 §11.3
        // (4914576232): the conjunct resolves the imported
        // member's NAMESPACE first — a static import of a FIELD
        // named Inject (a different namespace, JLS 6.4.2) never
        // shadows (K206). A jakarta-qualified occurrence is immune
        // anyway (the pre-gate above, K203's qualified control).
        && !staticImportShadowsSimpleName(
            scanner, file, "Inject", CANONICAL_INJECT_ANNOTATIONS)) {
      // The wildcard canonical import exists, the window's direct
      // token is the SIMPLE spelling, and every JLS 6.4.1
      // precedence shadow that could rebind the simple spelling is
      // absent: the jakarta binding is proven.
      return true;
    }
    // CR3 §11.2-round-9 (4914576207 — the INJECT transpose, the
    // AGENTS class-closure rule): a CANONICAL single-type Inject
    // import of ANY spelling admits the simple spelling. The
    // compact single-type arm above handles the COMPACT spelling;
    // the SPACED spelling (`import jakarta . inject . Inject ;`)
    // was missed by the compact extractImportedNames seam (§5.5(e)
    // #246 receipt) AND declined the wildcard leg through clause
    // (c), so the plain @Inject was LOST either way (K205b/K205c).
    // Placement: BELOW the inherited-namesake gate (the shared
    // shadow already declined above) and beside the wildcard leg
    // (disjoint import shapes — clause (c) requires NO single-type
    // import, this leg requires the canonical one). The conjunct
    // set mirrors the compact single-type arm's own
    // (memberTypeShadowsImportFor); the same-CU-top-level gap is
    // the compact arm's own pre-existing seam (#246 receipt,
    // illegal-input-only per the round-9 closure record — a
    // same-CU namesake beside a single-type import is a COMPILE
    // CONFLICT). A FOREIGN single-type import binds the simple
    // spelling to IT and declines (K203v/K201x re-green). The leg
    // does NOT require the wildcard (the single-type import alone
    // binds — the §5.5(e) decline residual on the THIS-PR arm
    // closes).
    if (canonicalSingleTypeInjectImportPresent(file)
        && !foreignSingleTypeInjectImportPresent(file)
        && SourceMetadataScanner.annotationOccurrences(window, "Inject").stream()
            .anyMatch(occurrence -> !occurrence.source().contains("."))
        && !SourceMetadataScannerTextLayer12.memberTypeShadowsImportFor(
            file, "Inject", ownerType)) {
      return true;
    }
    return false;
  }

  /**
   * CR3 1.5 clause (a): a literal-masked-source match for the
   * CANONICAL package's on-demand import (the k143b discipline —
   * the wildcardCdiImporter precedent's form; jakarta only, the
   * ArC 3.40.1 jakarta-native line). CR3 §5.5(a) (round-7
   * 4907176335): WHITESPACE-TOLERANT — 'import jakarta . inject .
   * * ;' is equivalent Java (JLS 7.5.2) and the compact regex
   * missed it, silently declining a clean arbitrated admit (K197).
   * The shared wildcardCdiImporter / extractImportedNames seams
   * keep their compact spellings (§5.5(d)/(e) — the #246 receipts:
   * pre-existing shared seams; the walk-local fixes cover this
   * PR's reachable arms only).
   */
  private static boolean sourceWideWildcardInjectImport(
      SourceMetadataScannerState.SourceFile file) {
    return java.util.regex.Pattern
        .compile("(?m)\\bimport\\s+jakarta\\s*\\.\\s*inject\\s*\\.\\s*\\*\\s*;")
        .matcher(SourceMetadataScannerFileExtracts.of(file).literalMaskedSource())
        .find();
  }

  /**
   * CR3 1.5 clause (c): ANY single-type Inject import beats the
   * wildcard (JLS 6.4.1) — when one exists the simple spelling
   * binds to IT (the canonical spelling admits via the single-type
   * arm above when it is the jakarta one; a foreign one declines
   * correctly — and the wildcard leg never re-admits). CR3 §5.5(b)
   * (round-7 4907176335): WHITESPACE-TOLERANT — the
   * qualified-prefix family takes the same tolerance as §5.5(a)
   * ('import other . Inject ;' is equivalent Java, JLS 7.5.1);
   * audited by run against every existing consumer.
   */
  private static boolean singleTypeInjectImportPresent(
      SourceMetadataScannerState.SourceFile file) {
    return java.util.regex.Pattern
        .compile(
            "(?m)\\bimport\\s+(?:\\p{javaJavaIdentifierStart}[\\p{javaJavaIdentifierPart}]*\\s*\\.\\s*)*Inject\\s*;")
        .matcher(SourceMetadataScannerFileExtracts.of(file).literalMaskedSource())
        .find();
  }

  /**
   * CR3 §11.2-round-9 (4914576207): the composed, whitespace-stripped
   * names of every SINGLE-TYPE Inject import of ANY spelling
   * (whitespace- and Unicode-tolerant, the §5.5(b) family — the
   * compact extractImportedNames seam misses the spaced spelling,
   * the receipted #246 residual). The static-keyword form never
   * matches (a segment must end in a dot, and `static` never
   * precedes one).
   */
  private static java.util.Set<String> singleTypeInjectImports(
      SourceMetadataScannerState.SourceFile file) {
    java.util.Set<String> imported = new java.util.HashSet<>();
    java.util.regex.Matcher singleType = java.util.regex.Pattern
        .compile(
            "(?m)\\bimport\\s+((?:\\p{javaJavaIdentifierStart}[\\p{javaJavaIdentifierPart}]*\\s*\\.\\s*)*Inject)\\s*;")
        .matcher(SourceMetadataScannerFileExtracts.of(file).literalMaskedSource());
    while (singleType.find()) {
      imported.add(singleType.group(1).replaceAll("\\s+", ""));
    }
    return imported;
  }

  /** CR3 §11.2-round-9: a CANONICAL single-type Inject import of any spelling. */
  private static boolean canonicalSingleTypeInjectImportPresent(
      SourceMetadataScannerState.SourceFile file) {
    return singleTypeInjectImports(file).stream()
        .anyMatch(CANONICAL_INJECT_ANNOTATIONS::contains);
  }

  /** CR3 §11.2-round-9: a FOREIGN single-type Inject import of any spelling. */
  private static boolean foreignSingleTypeInjectImportPresent(
      SourceMetadataScannerState.SourceFile file) {
    return singleTypeInjectImports(file).stream()
        .anyMatch(name -> !CANONICAL_INJECT_ANNOTATIONS.contains(name));
  }

  /**
   * CR3 §8.3/§8.4 (round-8, 4907557134 + 4907557144): whether a
   * SINGLE-STATIC-IMPORT binds the simple name AWAY from the
   * canonical import — JLS 6.4.1/7.5.3: a single-static-import
   * beats the on-demand import for the simple spelling, so a file
   * carrying BOTH the canonical wildcard AND a static import of a
   * foreign same-named annotation must not admit the simple
   * spelling. The regex requires a DOT before the COMPLETE final
   * identifier (round-9 §11.5, 4914576275 — the capture
   * {@code ((?:[\p{javaJavaIdentifierPart}\s]*\.\s*)+)} ends every
   * repetition in a literal {@code .}): an on-demand static import
   * ({@code ...NAME.*;}), a member import ({@code ...NAME.MEMBER;}),
   * and a {@code $}-prefixed member ({@code import static
   * other.Holder.$NAME;} — the member is literally named
   * {@code $NAME}, probed) all never match — none binds the simple
   * spelling — while {@code other.My$Holder.NAME} (a genuine
   * type-member bind through a {@code $}-bearing holder) still does.
   * WHITESPACE- and Unicode-tolerant holder segments
   * ({@code other . Holder . NAME;}, {@code café.Holder.NAME;}).
   * A static import resolving to a CANONICAL name admits (the
   * capture group EXCLUDES the final identifier by construction, so
   * the canonical test composes it back — implrev finding 2).
   * ROUND 9 (§11.3, 4914576232 — the NAMESPACE resolution, the
   * plan-review BLOCKER redesign): a matched NON-canonical import
   * is vetoed only when it can bind a TYPE — the imported member's
   * namespace is resolved against the selected files first: the
   * veto is lifted ONLY when the HOLDER type resolves
   * (selectedTypeFile, any declaration position), its header
   * carries NO extends AND NO implements clause (the DEPTH-AWARE
   * topLevelKeywordIndex — a raw keyword match false-trips
   * {@code class H<T extends Number>}; implicit supertypes are
   * safe: Object/Enum/Record declare no Inject/Produces member
   * types, and with no extends/implements clause there are NO
   * inherited members beyond them — the inherited-member-type
   * false-LIFT the first draft would have shipped is closed by
   * construction, probe-verified compilable shape pinned at K206's
   * BLOCKER control), and it declares NO own member TYPE named the
   * simple name that is ACCESSIBLE from the importing compilation
   * unit (ROUND 10 §14.1, 4917185116 — a PRIVATE member type
   * beside a public field of the same name is never importable
   * cross-package, JLS 6.6; the holderMemberTypeCanBind
   * accessibility table and the same-file DEFENSE-IN-DEPTH order —
   * the in-body admit is already declined by the member-shadow
   * conjunct; the sibling-class false-decline residual is receipted
   * there). Then the
   * imported member is a field/method — JLS 6.4.2, a DIFFERENT
   * namespace — and the import never shadows the annotation type
   * (K206). ANY miss keeps the veto (fail-closed: an empty header,
   * an unresolved holder). RECEIPTED RESIDUALS (decline-direction
   * except (iv), follow-up scope): (i) holders WITH an
   * extends/implements clause keep the veto even for a plain field
   * holder (the ancestor chain is not walked); (ii) dotted
   * nested-holder spellings never match the $-qualified
   * selectedTypeFile lookup; (iii) dependency-jar holders; (iv)
   * the {@code $}-name collision (a top-level {@code Outer$Local}
   * beside a nested {@code Outer.Local}, both rendering
   * {@code other.Outer$Local} — findFirst is position-dependent
   * and may run the checks on the wrong type, contrived, PLAN-243
   * §12). The three former receipted overmatches are CLOSED by
   * this round: the field-namespace import (§11.3's resolution),
   * the {@code $}-tail member (the dot-anchored capture), and the
   * Unicode-tail shape ({@code import static p.A.XéNAME;} — the
   * new capture requires a dot before the final identifier).
   * A single-TYPE canonical import beside a single-static import
   * of the same simple name is a COMPILE CONFLICT (javac: "a type
   * with the same simple name is already defined by the
   * single-type-import", probe-verified — round-9 §11.2's citation
   * correction), never 6.4.1 shadowing, so the conjunct's callers
   * keep gating on the binding import path. Extraction trust: the
   * member-type lookup rides the same typeDeclarations machinery
   * the sibling arms trust; a member type the extractor missed
   * would flip a veto to an admit — the same trust the same-CU
   * and same-package arms already carry.
   */
  static boolean staticImportShadowsSimpleName(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName,
      java.util.Set<String> canonicalNames) {
    java.util.regex.Matcher staticImport = java.util.regex.Pattern
        .compile("(?m)\\bimport\\s+static\\s+"
            + "((?:[\\p{javaJavaIdentifierPart}\\s]*\\.\\s*)+)"
            + simpleName + "\\s*;")
        .matcher(SourceMetadataScannerFileExtracts.of(file).literalMaskedSource());
    while (staticImport.find()) {
      // Round-8 implrev finding 2: the capture group EXCLUDES the
      // final identifier by construction, so the canonical test
      // composes it back — "jakarta.enterprise.inject." + "Produces"
      // == the canonical name; the former code compared a
      // permanently-non-canonical prefix and the branch was dead
      // (probe-verified), silently declining a canonical resolution.
      String imported =
          staticImport.group(1).replaceAll("\\s+", "") + simpleName;
      if (canonicalNames.contains(imported)) {
        continue;
      }
      // CR3 §11.3 (round-9, 4914576232): resolve the imported
      // member's NAMESPACE before rejecting — the holder is the
      // composed name minus the final `.`-segment. The IMPORTING
      // FILE rides along for the round-10 accessibility conjunct.
      String holder =
          imported.substring(0, imported.length() - simpleName.length() - 1);
      if (holderMemberTypeCanBind(scanner, file, holder, simpleName)) {
        return true;
      }
    }
    return false;
  }

  /**
   * CR3 §11.3 (round-9): whether the HOLDER of a matched
   * single-static import can bind a TYPE named the simple name —
   * TRUE keeps the veto (the shadow stands or the holder cannot be
   * proven clean), FALSE lifts it (the imported member is a
   * field/method, JLS 6.4.2 — a different namespace, never a type
   * shadow). FAIL-CLOSED: an unresolvable holder, an unreadable
   * header, an extends/implements clause (inherited member types
   * are not walked — the plan-review BLOCKER hole), or an OWN
   * member type named the simple name all keep the veto — EXCEPT
   * the member type itself is NOT ACCESSIBLE from the importing
   * compilation unit (round-10 §14.1, 4917185116 — the
   * isInheritedIntoPackage K39/K40 precedent's modifier form):
   * a holder declaring a public FIELD and a PRIVATE member type
   * both named the simple name imports the FIELD only (JLS 6.6),
   * and the genuine jakarta/canonical admit must survive.
    * COMPOSITION ORDER (#273 item 1, 4918885335 — the same-file
    * veto fires inside the MATCHING MEMBER-TYPE branch, FIRST):
    * the K39/K40 precedent's unconditional private-never-inherits
    * is a DIFFERENT-file context; a same-CU shape (the holder
    * declared in the importing file, its private member type in
    * scope at a nested use site) must never reach the private
    * branch, or a member javac actually binds would lift the veto —
    * the false-ADMIT direction; a same-file holder with ONLY a
    * FIELD named the simple name (no member type) falls through to
    * the LIFT — javac binds the field, JLS 6.4.2, and the genuine
    * jakarta/canonical admit must survive (probe B). Then: private
    * from another file → LIFT (never accessible cross-CU, JLS 6.6.1);
    * public/protected → veto (protected is the uncertain-safe
    * direction — a subclass CU could access); an INTERFACE holder →
    * veto (#273 item 2, 4918885353: the member type is implicitly
    * public, JLS 17 §9.5, regardless of the source text's
    * modifiers); package-private → veto iff the importing file's
    * package equals the holder's.
   */
  private static boolean holderMemberTypeCanBind(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile importingFile,
      String holder,
      String simpleName) {
    java.util.Optional<SourceMetadataScannerState.SourceFile> resolved =
        InheritedSuperclassResolution.selectedTypeFile(scanner, holder);
    if (resolved.isEmpty()) {
      return true;
    }
    SourceMetadataScannerState.SourceFile file = resolved.get();
    boolean sameFile = file.path().equals(importingFile.path());
    String header = SourceMetadataScanner.maskStringLiterals(
        SourceMetadataScanner.typeHeader(file, holder));
    if (header.isBlank()
        || SourceMetadataScanner.topLevelKeywordIndex(header, "extends") >= 0
        || SourceMetadataScanner.topLevelKeywordIndex(header, "implements") >= 0) {
      return true;
    }
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(file)) {
      // A nested type renders its OWN $-qualified name through
      // typeContaining (the K147/K30 rendering: a member of
      // other.Holder202 is other.Holder202$Produces), so the
      // member-type bind check compares the MEMBER's qualified
      // name — never the holder's.
      if (simpleName.equals(type.name())
          && scanner.typeContaining(file, type.start())
              .equals(holder + "$" + simpleName)) {
        // #273 item 1 (4918885335): the SAME-FILE veto fires here,
        // FIRST in the branch — only when a member type named the
        // simple name actually exists. A same-file holder with only
        // a FIELD never matches the loop and falls through to the
        // LIFT (javac binds the field, the genuine admit survives —
        // probe B); a same-file holder WITH the member type keeps
        // the fail-closed DEFENSE-IN-DEPTH veto (the in-body
        // use-site bind is already declined independently on BOTH
        // paths by the member-shadow conjunct — this veto only
        // keeps the private branch from ever seeing a same-CU
        // shape; the mis-ordering is pinned by the K207f-shape
        // direct unit cell, the e2e cannot witness it). RECEIPTED
        // RESIDUAL (decline-direction, contrived — narrowed by this
        // move): a SIBLING top-level holder in the same file WITH a
        // member type named the simple name, use site outside the
        // holder's body — javac binds the simple spelling to the
        // canonical import there (an INACCESSIBLE member type, e.g.
        // private, is out of scope; a public one is itself imported
        // file-wide by the single-static import, JLS 7.5.4, and the
        // veto agrees with javac), yet this branch declines the
        // genuine admit; a sibling
        // holder with only a FIELD now LIFTS (the move's intended
        // effect — the import binds the field).
        if (sameFile) {
          return true;
        }
        // ROUND 10 (§14.1, 4917185116): the member type must be
        // ACCESSIBLE from the importing compilation unit to shadow
        // — the isInheritedIntoPackage K39/K40 precedent's form.
        String annotations =
            scanner.typeAnnotationBlock(file, type.start());
        if (SourceMetadataScanner.hasModifier(annotations, "private")) {
          // Never accessible from another compilation unit.
          return false;
        }
        // #273 item 2 (4918885353 — DATA INTEGRITY): a member type
        // declared in an INTERFACE is implicitly PUBLIC (JLS 17 §9.5;
        // protected prohibited, private an illegal combination — the
        // Java-9 private addition, §9.4, covered METHODS only,
        // probe-verified: javac rejects `private @interface P { }`
        // inside an interface at --release 17 AND 21). The annotation
        // block is SOURCE TEXT ONLY, so an unmodified member read as
        // inaccessible and the veto LIFTED for a type javac CAN bind
        // — the false-admit edge (probe A: `Lother/Holder$Inject;`).
        // kind "interface" covers @interface holders too (the JLS
        // 9.6 identity; the declaration regex matches @interface
        // through its interface alternative) — K209u pins that arm.
        boolean accessible = SourceMetadataScanner.hasModifier(annotations, "public")
            || SourceMetadataScanner.hasModifier(annotations, "protected")
            || SourceMetadataScanner.isInterfaceType(file, holder);
        return accessible || file.packageName().equals(importingFile.packageName());
      }
    }
    return false;
  }

  /**
   * CR3 1.5 clause (d): a SAME-PACKAGE top-level type named Inject
   * in ANOTHER compilation unit beats the on-demand import (JLS
   * 6.5.5). The K38 walk's shape: every file's top-level
   * declarations, same-package comparison on the owner's package
   * prefix. CR3 §5.8 (round-7 implrev-3) parameterizes the walk
   * over the namesake simple name so the producer-EVIDENCE walk's
   * own admit can share the boolean decline form (an any-match →
   * true walk over the package's other CUs) — NEVER the private
   * Optional-returning InheritedSuperclassResolution.samePackageTypeName,
   * whose ambiguity-abstention semantics are the wrong contract
   * for a boolean decline.
   */
  private static boolean samePackageTopLevelInject(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String ownerType) {
    return samePackageTopLevelTypeNamesake(scanner, file, ownerType, "Inject");
  }

  /**
   * CR3 §5.8 (round-7 implrev-3): the §1.5 clause-(d) precedent's
   * boolean decline form, parameterized over the namesake simple
   * name — package-private for the producer-evidence walk's own
   * admit in FrameworkBeanScanning (the K198 transposition).
   *
   * <p>#280 R15 T4 (4935586411): compact candidate units are SKIPPED
   * (the InheritedSuperclassResolution samePackageTypeName skip
   * precedent): a compact unit's members belong to its implicit class
   * (JEP 512), never the package's top level, and cannot bind a
   * simple spelling for a sibling CU — textually they read top-level
   * (the implicit class is no textual declaration), so the walk must
   * consult CompactSourceFileDetection.isCompactUnit (release-25-gated,
   * so no pre-25 cell moves; K225 pins all three call arms — the
   * samePackageTopLevelInject walk and the Produces arms inside
   * isProducerOnMaskedAnnotationBlock and
   * spacedWildcardProducerAdmits — with the ordinary-sibling control
   * keeping the veto; cites are by METHOD, never line number — the
   * impl-review round-1 finding 2).
   */
  static boolean samePackageTopLevelTypeNamesake(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String ownerType,
      String simpleName) {
    String ownerPackage = packagePrefixOf(ownerType);
    for (SourceMetadataScannerState.SourceFile candidate : scanner.files()) {
      if (candidate.path().equals(file.path())) {
        continue;
      }
      if (!packagePrefixOf(candidate.typeName()).equals(ownerPackage)) {
        continue;
      }
      // #280 R15 T4 (4935586411): a compact sibling's members belong
      // to its implicit class — never package-level types — and
      // cannot bind a simple spelling for a sibling CU (the
      // javac-probed compact mirror precedent;
      // CompactSourceFileDetection.isCompactUnit, release-25-gated).
      if (CompactSourceFileDetection.isCompactUnit(scanner.context, candidate)) {
        continue;
      }
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(candidate)) {
        if (simpleName.equals(type.name())
            && !scanner.isLocalType(candidate, type)
            && isTopLevelDeclaration(candidate, type)) {
          return true;
        }
      }
    }
    return false;
  }

  /** True when the type declaration has NO enclosing declaration (top-level). */
  private static boolean isTopLevelDeclaration(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo type) {
    return SourceMetadataScanner.typeDeclarations(file).stream()
        .noneMatch(outer -> outer.start() < type.start() && type.start() < outer.end());
  }

  /**
   * CR3 1.5 clause (e)(top-level half): a SAME-CU TOP-LEVEL type
   * named Inject beats the on-demand import CU-WIDE (JLS 6.4.1) —
   * memberTypeShadowsImportFor deliberately SKIPS top-level
   * namesakes (the cdiProducerAnnotation topLevelProduces arm's
   * reason), so the dedicated check is load-bearing (the plan
   * review's REV-3 finding 1).
   */
  private static boolean sameCompilationUnitTopLevelInject(
      SourceMetadataScannerState.SourceFile file) {
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(file)) {
      if ("Inject".equals(type.name())
          && isTopLevelDeclaration(file, type)) {
        return true;
      }
    }
    return false;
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
   * still contains the header's modifiers), and for FIELD points
   * up to the FIRST UNMASKED '=' after the offset (the
   * initializer tail — never header text; the #243 CR2 fix 2
   * receipt). The masking is canonical (comments FIRST, then literals, then annotation
   * arguments) so a two-literal or commented shape can fake neither
   * a modifier token nor a boundary.
   */
  private static String maskedDeclarationWindow(
      SourceMetadataScannerState.InjectionPoint point) {
    String raw = point.file().source();
    // CR2 §6 (bot 4905615057, the byte-equivalence receipts): the
    // per-file CACHED lazy chain — structuralSource (stripComments
    // at read time, offset-preserving) -> literals -> annotation
    // args, single-sourced with the window's former inline chain —
    // so a 1,000-field component masks the file ONCE, not once per
    // point. The cache revalidates raw equality per hit
    // (SourceMetadataScannerFileExtracts.of), so the anchor probe
    // below reads the same byte-for-byte masked text the inline
    // chain produced (K132's chain invariants hold; the anchor
    // probe is unchanged by construction).
    String masked =
        SourceMetadataScannerFileExtracts.of(point.file()).declarationMaskedSource();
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
      // #243 CR2 fix 2 (bots 4904313851 + 4905615058): a FIELD's
      // window caps at the first unmasked '=' — the initializer is
      // never part of the declaration header, and reading through
      // it feeds the modifier probe tokens the header does not
      // carry (the lambda-parameter 'final' of 4905615058 — a LOST
      // fact, the decline-unsafe direction; and the pre-#247
      // 'Defaults.$static' of 4904313851, now also defended by the
      // javaIdentifierPart boundary). Annotation ARGS are already
      // blanked by the chain, so an in-args '=' never trips the
      // cap; METHOD windows keep the '{'/';' terminators (an
      // initializer-equals cannot occur in a method header).
      if ("field".equals(point.kind()) && character == '=') {
        end = i;
        break;
      }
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
      // CR3 1.2 site (i): the TEXT arm drops the receiver before render.
      for (SourceMetadataScannerState.Parameter parameter
          : receiverDropped(textParameters, simpleNameOf(ownerType))) {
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
          && receiverTolerantArity(file, candidate, arity)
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
   * One base member key with its METADATA arity (the point's own
   * {@code parameters().size()} for methods; -1 for fields — fields
   * never flow the claim machinery). CR2 §2's ARITY PRE-COMMIT:
   * arity is METADATA ONLY, NEVER key-text comma counting (the
   * generic text section renders one parameter with two commas — a
   * comma-counting arity would fabricate an arity-mismatch, skip the
   * abstention cap, and ship the DEFINITE ArC suppresses; cell K174).
   */
  record DeclaredMemberKey(String key, int arity) {}

  /**
   * One WITNESSED member key with its per-key claim-state
   * classification (CR2 §2, bot 4904313834): CERTAIN (witnessed-
   * certain — the retention rests on a PROVEN classification: an
   * ABSENCE with a base-canonical identity, a proven rules-decline,
   * a proven-unequal overload, or a private base token that never
   * overrides) vs BY-ABSTENTION (the retention rests on an
   * UN-PROVEN claim abstention — either side text, or a same-arity
   * text sibling that can never be provably unequal; the
   * sibling-aggregation rule). The classification is computed WHERE
   * BOTH SIDES ARE VISIBLE (unclaimedMethodKeys/claimedByChild) and
   * read downstream off THIS value — never re-derived from the
   * point's own key (the round-2 reviewer's shortcut-catcher, K172).
   */
  record WitnessedMember(String key, boolean certain) {}

  /**
   * The member-key collection pass (step 1 of the witness builder) —
   * field and method points only, the shared
   * {@link #witnessPointDefensesDecline} defenses applied (the scope
   * gate, the literal-anchor probe, the static/final window, and the
   * canonical direct-@Inject gate — the adversarial-review rounds'
   * composition), keys computed by kind with the METADATA arity.
   */
  static Map<String, Set<DeclaredMemberKey>> memberKeysByOwner(
      SourceMetadataScanner scanner,
      List<SourceMetadataScannerState.InjectionPoint> injectionPoints) {
    Map<String, Set<DeclaredMemberKey>> membersByOwner = new HashMap<>();
    for (SourceMetadataScannerState.InjectionPoint point : injectionPoints) {
      String kind = point.kind();
      if (!"field".equals(kind) && !"method".equals(kind)) {
        continue;
      }
      if (witnessPointDefensesDecline(scanner, point)) {
        continue;
      }
      // CR3 1.2 site (iv): the point-side METADATA arity drops the
      // receiver (the mirror side — a receiver on the BASE's own
      // initializer would inflate the base arity and skip the
      // sibling cap).
      java.util.List<SourceMetadataScannerState.Parameter> effective =
          receiverDropped(point.parameters(), simpleNameOf(point.ownerType()));
      DeclaredMemberKey memberKey = "field".equals(kind)
          ? new DeclaredMemberKey(point.member(), -1)
          : new DeclaredMemberKey(
              initializerMemberKey(
                  scanner, point.file(), point.ownerType(), point.member(),
                  point.sourceOffset(), effective,
                  pointVisibilityToken(point)),
              effective.size());
      membersByOwner.computeIfAbsent(point.ownerType(), ignored -> new HashSet<>())
          .add(memberKey);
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
   * The per-BASE invariants of the witness loop's child walk (the PMD
   * ExcessiveParameterList extraction — behavior identical, placement
   * documented per AGENTS): the scanner and base identity, the two
   * child-evidence kinds (promotions + the CR2 fix-4 producer-
   * evidence owners), and the base's own member keys with their
   * name-prefix filter. Built ONCE per base visit by the channel
   * class and shared by every child walk (a per-walk reuse the
   * channel's precompute precedent favors anyway).
   */
  record BaseClaimSurvey(
      SourceMetadataScanner scanner,
      String baseTypeName,
      Set<String> promotedTypes,
      Set<String> producerEvidenceOwners,
      List<DeclaredMemberKey> baseMethodKeys,
      Set<String> baseNames,
      // #278 item 1 (4920894523): the candidate-ROW activity set —
      // the witnessing child's inactive binding rows keyed by
      // candidate type; empty set = fail-open (every child admitted).
      Set<String> inactiveChildTypes) {

    static BaseClaimSurvey of(
        SourceMetadataScanner scanner,
        String baseTypeName,
        Set<String> promotedTypes,
        Set<String> producerEvidenceOwners,
        List<DeclaredMemberKey> baseMethodKeys,
        Set<String> baseNames,
        Set<String> inactiveChildTypes) {
      return new BaseClaimSurvey(scanner, baseTypeName, promotedTypes,
          producerEvidenceOwners, baseMethodKeys, baseNames, inactiveChildTypes);
    }
  }

  /**
   * The base method keys that one single-level extends-clause child
   * of the base does NOT itself claim in the initializer key
   * domain — the per-child contribution of the witness loop.
   * Returns NULL when the type is not a bean-evidence child of the
   * base (not extending it, same-named, or not bean evidence) —
   * contributes nothing. The VALUE of each unclaimed key is its
   * PER-KEY CLAIM-STATE classification (CR2 §2, bot 4904313834):
   * TRUE = witnessed-CERTAIN (the retention is proven: private base
   * token, or base-canonical identity with an absence/rules-decline/
   * proven-unequal sibling set), FALSE = witnessed-BY-ABSTENTION
   * (the retention rests on an un-proven claim abstention: either
   * side text, or a same-METADATA-arity text sibling that can never
   * be provably unequal — the sibling-aggregation rule, abstention
   * dominating rules-declines within one child). A CLAIMED key is
   * absent from the result entirely (suppressed — no fact, nothing
   * to cap).
   */
  static Map<String, Boolean> unclaimedMethodKeys(
      BaseClaimSurvey survey,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo type,
      String typeName) {
    SourceMetadataScanner scanner = survey.scanner();
    // R14 Fix C (the bot's 4925276778): children reach this check ONLY
    // through the scan-local index keyed by the RESOLVED superclass
    // (childrenBySuperclass.getOrDefault(baseTypeName, ...) — the
    // index build resolved extendedSuperclass ONCE per child), so the
    // second resolution here recomputed a value already known to be
    // survey.baseTypeName() — tautologically redundant, and for simple
    // superclass names it re-scanned the selected files per child (the
    // N×M cost the index removed). DELETED; the same-name check stays
    // as the self-witness guard. Behavior-identical for the sole
    // caller (no test callers; the full green suite is the pin).
    if (typeName.equals(survey.baseTypeName())) {
      return null;
    }
    // #278 item 1 (4920894523 — MAJOR, Data Integrity): the witnessing
    // child's candidate-ROW activity — an INACTIVE binding row means
    // ArC never instantiates the child, so the injection site it would
    // supply has no runtime site and the child witnesses NOTHING
    // (field keys and method keys alike). K223 (4935586322): the set
    // carries CLASS rows only — a producer row's candidateType is its
    // RETURN type, never a witnessing child, so only the child's own
    // CLASS row can remove it. FAIL-OPEN ON ABSENCE (the
    // provider filter's convention, BoundedFrameworkModel:317): no
    // row, a null-active row, or an active row stays admitted. The
    // @Vetoed discipline is ALREADY in every source arm below (the
    // K213v pin); this conjunct is the candidate-ROW signal only.
    if (survey.inactiveChildTypes().contains(typeName)) {
      return null;
    }
    if (!(survey.promotedTypes().contains(typeName)
        || FrameworkEntrypointScanning.isQuarkusBeanCandidateDeclared(
            scanner, file, typeName)
        // CR2 fix 4 (bot 4904313855): an unscoped producer-declaring
        // child is an ArC @Dependent bean (the findBeans "no bean
        // defining annotation - using @Dependent" receipt,
        // PLAN-243 §1 item 2) — its forClassBean walk harvests the
        // base's @Inject members exactly like a candidate child's
        // (the witness is still PER-KEY: only base members the
        // child does not claim). The set is keyed on the DECLARING
        // owner — the same ownerTypeFor keying whose parity the
        // K168 cell pins.
        || (survey.producerEvidenceOwners().contains(typeName)
            // CR3 §1.1 (bot 4906532053, K187): the producer-backed
            // kind passes the BEAN-SHAPE CHECK — the member gate's
            // producer-arm pattern (isArcBeanClassShape && the set
            // containment; the veto decline inside the shape check).
            // ArC registers neither the bean nor the producer under
            // a veto, so a vetoed producer declarer never witnesses
            // (pre-fix the bare set membership fabricated the
            // inherited injection fact).
            && FrameworkEntrypointScanning.isArcBeanClassShape(
                scanner, file, typeName)))) {
      return null;
    }
    Map<String, Integer> declared =
        declaredInitializerKeys(scanner, file, typeName, survey.baseNames());
    // #280 R16 (K234): ONE oracle consult per child — the index-attested
    // extraction-completeness verdict threading into classifyRetention.
    boolean extractionAttested =
        extractionAttestedByIndex(survey, file, typeName);
    Map<String, Boolean> unclaimed = new HashMap<>();
    for (DeclaredMemberKey baseMember : survey.baseMethodKeys()) {
      Boolean certain =
          classifyRetention(
              baseMember, declared, survey.baseTypeName(), typeName,
              extractionAttested);
      if (certain != null) {
        unclaimed.put(baseMember.key(), certain);
      }
    }
    return unclaimed;
  }

  /**
   * #280 R16 (4940410800 on 4935586428, K234): whether the javac index
   * ATTESTS that the extractor found every method the child type
   * declares — the extraction-completeness oracle for
   * {@link #classifyRetention}'s CERTAIN legs. The index instance is
   * {@code JavacSourceSymbolIndex.of(scanner.context)} (the established
   * in-package pattern; {@code of()} is empty ONLY when the flag is
   * off — a FAILED build returns a PRESENT index with empty maps, so
   * build failure abstains through the absent entry / {@code
   * buildFailed()}, never through of()'s emptiness).
   *
   * <p>ENTRY SELECTION is BY FILE (the {@code typesIn(file.path())}
   * join — the JavacProxyTargetTypeShapes:63 precedent): {@code
   * type(typeName)}'s canonical+binary union is filtered to entries
   * whose file is the child's; ZERO matches (unindexed, build-failed,
   * or a name-form miss — LOCAL-class children render
   * {@code demo.Outer$1Local}-proof mismatches, and the java25 lane's
   * implicit classes fail the same way) or AMBIGUOUS matches abstain.
   * A ZERO index count for a base name is trustworthy only under
   * the ERROR-COMPLETENESS check below (an unindexed base name on a
   * member-degraded file would otherwise read as absence-attested);
   * a POSITIVE count is equally bound: the member match verifies
   * every indexed member was extracted, line by line.
   * The attestation therefore means "every method the index
   * RECORDED for the child was extracted, at the line javac
   * recorded it" — never "javac saw a complete file".
   *
   * <p>ERROR COMPLETENESS is UNCONDITIONAL (R17 Fix A,
   * 4948234522): the child file recording ANY error code outside
   * {@link #MEMBER_PRESERVING_ERROR_CODES} abstains the WHOLE
   * attestation, regardless of counts — a parse-errored file may
   * serve a PARTIAL inventory (probed: the unclosed-block-comment
   * shape DROPS the member; the K234e {@code int broken = ( ;}
   * shape keeps it — the family boundary, attribution = preserving,
   * parse = possibly-dropping, is the receipted line), so a missing
   * index member must never read as absence-attested at ANY count
   * (the positive-count arm's pin, post-R18: the arity conjunct
   * backstops K235b — the R18 plan's M59 kill-less receipt; the
   * unconditional placement itself is defensive, with a
   * decline-direction-only difference). The attribution-phase
   * resolution family preserves the inventory (javac's Enter phase
   * has entered every member when any of them fires), so the
   * stub-less fixtures' ever-present class attests WITH errors
   * recorded (K234c/K184/K185).
   *
   * <p>THE MEMBER MATCH is scoped to {@code survey.baseNames()} (the
   * claim and sibling-cap arms both key on name, so a missed method
   * named outside the base's names affects no base member's
   * classification — an all-names comparison would over-cap every
   * child with an unrelated method, K234d's discriminator): for
   * each base name, every index METHOD member so named must find
   * one UNCONSUMED extracted declaration at the SAME SOURCE LINE,
   * OWNED by the child type, with a receiver-TYPED tolerant ARITY
   * match (R18: per-index-member greedy, exact edge first; the
   * same-name one-line overloads stay distinguishable by arity).
   * The extractor anchor is
   * {@code MethodInfo.line()} DIRECTLY (1-based, anchored at the
   * annotation {@code @} when present, else the name token; probed
   * equal to javac's {@code MemberPosition.startLine} on every
   * annotation and single-line-header shape — {@code start()} is the
   * MATCH-BOUNDARY char, the previous member's closing brace, and
   * would false-abstain everything); matching is EXACT-line, never
   * ±1. Two probed divergences, both ABSTENTION-direction (±1
   * would widen the phantom match window): a modifier-above-name
   * header WITHOUT annotations (javac = modifier line, extractor =
   * name line), and a COMMENT {@code @} — a {@code @} inside a
   * javadoc/line comment preceding the member (the METHOD match can
   * span the masked comment; the comment {@code @} becomes the
   * anchor line) while javac anchors past it (fresh-eyes probed on
   * javadoc'd headers). A base-named METHOD member with a null or
   * non-positive position FAILS CLOSED (synthetic members — enum
   * {@code values}/{@code valueOf}, record accessors — and the
   * defensive {@code JavacMemberDiagnostics} unknown-position paths
   * cannot be line-matched).
   * Extractor extras are harmless (a declaration no index member
   * consumed never fails the match); error-typed members ARE
   * in the inventory with a recorded flag and count (a missed
   * error-typed-named method is still a miss).
   *
   * <p>RECEIPTED RESIDUALS: (i) ABSTENTION-direction (lost DEFINITEs)
   * — flag-off, build-failed, ambiguous or unmatched name-forms, and
   * the two anchor divergences above (javadoc'd/comment-@-preceded
   * members abstain rather than attest)
   * degrade the CERTAIN legs to BY-ABSTENTION (the safe direction
   * per AGENTS; no green cell pins a flag-off CERTAIN grade — the
   * plain analyze harness tops out at POSSIBLE with no binding
   * rows); (ii) ADMIT-direction — CLOSED for the R16 residuals (a
   * call-statement phantom lands on the CALL line, never the
   * indexed member's line — K235a; a parse-errored file abstains
   * unconditionally, positive counts included — K235b) AND for
   * the R18 same-line body-phantom family: the TYPED ARITY
   * conjunct rejects a phantom whose call arguments mint a
   * different raw arity ({@code <T> @Ann String init(H h) \{
   * return init(h); \}} — single-token arguments drop to arity 0,
   * K236) or a this-named first fragment ({@code init(a = this,
   * c = h)} — the split type of an assignment-expression
   * fragment never renders the child's simple name, K236d; the
   * round-2 reachability derivation: every legal error-free
   * expression form yields surviving punctuation in the split
   * type); equal-arity
   * phantoms are leg-3-capped upstream (probed P1/P3: the
   * garbage-param un-proved text sibling caps before the
   * attestation is consulted); the zero-formal shape mints no
   * fact at all (probed P2: a zero-arg @Inject initializer has no
   * parameter to bind); and the phantom can never borrow the real
   * member's canonical domain (the windowed declaration-identity
   * check declines — the index member's startOffset precedes the
   * call site). NO admit-direction residual remains from this
   * family; the standing residuals are all ABSTENTION-direction
   * (the two anchor divergences above + the extractor miss
   * families).
   */
  private static boolean extractionAttestedByIndex(
      BaseClaimSurvey survey,
      SourceMetadataScannerState.SourceFile file,
      String typeName) {
    if (!JavacSourceSymbolIndex.enabled()) {
      return false;
    }
    java.util.Optional<JavacSourceSymbolIndex> index =
        JavacSourceSymbolIndex.of(survey.scanner().context);
    if (index.isEmpty() || index.orElseThrow().buildFailed()) {
      return false;
    }
    // per-file entry selection: the typesIn join, ambiguity abstains
    java.util.List<JavacSourceSymbolIndex.TypeInfo> byFile =
        index.orElseThrow().typesIn(file.path());
    java.util.List<JavacSourceSymbolIndex.TypeInfo> matching =
        byFile.stream()
            .filter(entry -> typeName.equals(entry.canonicalName())
                || typeName.equals(entry.binaryName()))
            .toList();
    if (matching.size() != 1) {
      return false;
    }
    JavacSourceSymbolIndex.TypeInfo entry = matching.get(0);
    // R17 Fix A (4948234522): UNCONDITIONAL error completeness — the
    // child file recording ANY code outside the member-preserving
    // family abstains the WHOLE attestation, regardless of counts.
    // Probed: the attribution-phase resolution family (the stub-less
    // fixtures' ever-present class) preserves the inventory; the
    // parse family is possibly-dropping (the unclosed-block-comment
    // shape DROPS the member; the K234e `int broken = ( ;` shape
    // keeps it) — the family boundary is the receipted line, and
    // the allowlist direction is fail-safe (an unknown benign code
    // over-abstains, the safe direction). ORDER-NONDETERMINISM: the
    // codes a file records vary with javac's unit-iteration order —
    // the family, never one observation's codes, is covered. The
    // 100-error Log CAP is removed at the compiler options
    // (JavacSourceSymbolIndex.options: -Xmaxerrs/-Xmaxwarns 10000)
    // so a sibling unit's error flood cannot leave a member-degraded
    // file's codes recorded NOWHERE (fresh-eyes finding 2, probed).
    if (index.orElseThrow().errorCodesFor(entry.file()).stream()
        .anyMatch(code -> !MEMBER_PRESERVING_ERROR_CODES.contains(code))) {
      return false;
    }
    Set<String> baseNames = survey.baseNames();
    if (baseNames == null) {
      // the fail-open malformed-key escape (baseKeyNames's own rule):
      // no name filter exists, so no member match is possible
      return false;
    }
    // R17 Fix B, amended R18 (4950954454): the LINE-ANCHORED member
    // match, now PER-INDEX-MEMBER greedy with the TYPED ARITY
    // conjunct (memberMatchAttested/findUnconsumedArityMatch
    // below). A call-statement phantom on a DIFFERENT line never
    // matches (K235a); a same-line body phantom matches the line
    // but never the ARITY (K236a); one whose call arguments mint
    // a this-named first parameter is rejected by the TYPED
    // tolerant edge (K236d); equal-arity phantoms are leg-3-capped
    // upstream (probed P1/P3) and the zero-formal shape mints no
    // fact (P2). A null or non-positive position fails closed
    // (synthetic members — enum values/valueOf, record accessors
    // — cannot be line-matched).
    // PMD placement note (CognitiveComplexity): the two line-count
    // builders live in their own helpers below — behavior-identical.
    for (String name : baseNames) {
      java.util.List<JavacSourceSymbolIndex.MemberInfo> members =
          indexMethodMembers(entry, name);
      if (members == null) {
        return false;
      }
      if (members.isEmpty()) {
        continue;
      }
      java.util.List<SourceMetadataScannerState.MethodInfo> declarations =
          extractorDeclarations(survey, file, typeName, name);
      if (!memberMatchAttested(survey, file, members, declarations, typeName)) {
        return false;
      }
    }
    return true;
  }

  /**
   * R18 helper: the index side of the per-member match — the entry's
   * METHOD members so named, in index order. Returns NULL to fail
   * closed (a member with a null or non-positive position cannot be
   * line-matched — synthetic members: enum {@code values}/
   * {@code valueOf}, record accessors, and the defensive
   * {@code JavacMemberDiagnostics} unknown-position paths).
   */
  private static java.util.List<JavacSourceSymbolIndex.MemberInfo> indexMethodMembers(
      JavacSourceSymbolIndex.TypeInfo entry, String name) {
    java.util.List<JavacSourceSymbolIndex.MemberInfo> members = new java.util.ArrayList<>();
    for (JavacSourceSymbolIndex.MemberInfo member : entry.members()) {
      if (!member.kind().equals("method") || !member.name().equals(name)) {
        continue;
      }
      if (member.position() == null || member.position().startLine() < 1) {
        return null;
      }
      members.add(member);
    }
    return members;
  }

  /**
   * R18 helper: the extractor side of the per-member match — the
   * file's methods so named and OWNED by the child type (the
   * ownership conjunct: {@code typeContaining(declarationStart(...))}
   * — two method headers can legally share one line, so a
   * nested/same-file type's same-name method must not satisfy the
   * child's match).
   */
  private static java.util.List<SourceMetadataScannerState.MethodInfo>
      extractorDeclarations(
          BaseClaimSurvey survey,
          SourceMetadataScannerState.SourceFile file,
          String typeName,
          String name) {
    java.util.List<SourceMetadataScannerState.MethodInfo> declarations =
        new java.util.ArrayList<>();
    for (SourceMetadataScannerState.MethodInfo method
        : SourceMetadataScanner.methods(file)) {
      if (!method.name().equals(name)) {
        continue;
      }
      if (!survey.scanner().typeContaining(
              file, SourceMetadataScanner.declarationStart(file, method.start()))
          .equals(typeName)) {
        continue;
      }
      declarations.add(method);
    }
    return declarations;
  }

  /**
   * R18 (4950954454) — the ARITY conjunct: PER-INDEX-MEMBER greedy
   * matching. Every index METHOD member must find one UNCONSUMED
   * extracted declaration with the SAME LINE and a receiver-TYPED
   * tolerant ARITY match ({@link #receiverTypedTolerantArity}: raw
   * count == the index member's javac parameter count, or one more
   * with a leading {@code this} receiver whose TYPE renders the
   * child's simple name — javac excludes receivers, the extractor
   * counts them; the typed conjunct is the impl-review round-1
   * finding-4 fix, K236d). CANDIDATE ORDER: the exact {@code raw == A} edge is
   * preferred before the tolerant A+1 edge (determinism; any order is
   * fail-safe — a greedy miss over-abstains, the safe direction).
   * The call-site DISCRIMINATION (probed, R18): a phantom's captured
   * "parameters" are the CALL ARGUMENTS — single-token arguments are
   * dropped by the parameters() separator rule (raw arity 0), never
   * matching a one-formal index member — while a REAL declaration
   * carries the declaration formals (raw == A or A+1-with-this).
   * Together with the leg-3 sibling cap (equal-arity phantoms are
   * capped upstream — probed P1/P3) and the zero-formal channel's
   * absence (P2: a zero-arg @Inject initializer mints no fact), the
   * same-line-phantom family is FULLY closed; the standing residuals
   * are all abstention-direction (the two anchor divergences + the
   * extractor miss families).
   */
  private static boolean memberMatchAttested(
      BaseClaimSurvey survey,
      SourceMetadataScannerState.SourceFile file,
      java.util.List<JavacSourceSymbolIndex.MemberInfo> members,
      java.util.List<SourceMetadataScannerState.MethodInfo> declarations,
      String typeName) {
    boolean[] consumed = new boolean[declarations.size()];
    for (JavacSourceSymbolIndex.MemberInfo member : members) {
      int match = findUnconsumedArityMatch(
          file, declarations, consumed,
          member.position().startLine(), member.parameterTypes().size(), typeName);
      if (match < 0) {
        return false;
      }
      consumed[match] = true;
    }
    return true;
  }

  /**
   * PMD placement note (CognitiveComplexity): the two-pass candidate
   * search extracted behavior-identically from memberMatchAttested.
   */
  private static int findUnconsumedArityMatch(
      SourceMetadataScannerState.SourceFile file,
      java.util.List<SourceMetadataScannerState.MethodInfo> declarations,
      boolean[] consumed,
      long line,
      int arity,
      String typeName) {
    // exact edge first (raw == A), then the TYPED tolerant A+1 arm
    for (int pass = 0; pass < 2; pass++) {
      for (int i = 0; i < declarations.size(); i++) {
        if (consumed[i] || declarations.get(i).line() != line) {
          continue;
        }
        if (pass == 0) {
          if (SourceMetadataScanner.parameters(file, declarations.get(i).parameters())
                  .size() == arity) {
            return i;
          }
        } else if (receiverTypedTolerantArity(
            file, declarations.get(i), arity, typeName)) {
          return i;
        }
      }
    }
    return -1;
  }

  /**
   * R18 impl-review round-1 finding 4 (probed P4d: the untyped arm
   * FALSE-ATTESTED a compiling, error-free shape — a phantom whose
   * call arguments mint raw arity A+1 with a {@code this}-named first
   * parameter, {@code init(a = this, c = h)}). The member match's
   * tolerant edge is therefore TYPED, the receiverDropped form: the
   * first parameter must be named {@code this} AND its type's last
   * segment (after '.' or '$', generic arguments erased, whitespace
   * stripped) must equal the child type's simple name — javac
   * type-checks every legal receiver against the declaring type
   * (the receiverDropped residual-(iii) receipt: no false-drop
   * class exists for a LEGAL receiver), while a call-argument
   * fragment's split "type" is arbitrary expression text that
   * never matches. RECEIPTED RESIDUAL (contrived, the
   * receiverDropped key-side class): a phantom whose first
   * argument fragment's split type text HAPPENS to end in the
   * child's simple name — closing it needs declaration-formal
   * SHAPE discrimination, follow-up scope. The locator's own
   * {@link #receiverTolerantArity} stays UNTYPED (its
   * defensive-site receipt stands).
   */
  private static boolean receiverTypedTolerantArity(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.MethodInfo candidate,
      int effectiveArity,
      String typeName) {
    java.util.List<SourceMetadataScannerState.Parameter> raw =
        SourceMetadataScanner.parameters(file, candidate.parameters());
    if (raw.size() == effectiveArity) {
      return true;
    }
    if (raw.size() == effectiveArity + 1 && !raw.isEmpty()) {
      SourceMetadataScannerState.Parameter first = raw.get(0);
      if (!"this".equals(first.name())) {
        return false;
      }
      String receiverType = first.type().replaceAll("\\s+", "");
      String previous;
      do {
        previous = receiverType;
        receiverType = previous.replaceAll("<[^<>]*>", "");
      } while (!receiverType.equals(previous));
      return simpleNameOf(receiverType).equals(simpleNameOf(typeName));
    }
    return false;
  }

  /**
   * The PER-KEY CLAIM-STATE classification (CR2 §2's four-leg
   * partition + the sibling-aggregation rule), computed where BOTH
   * sides are visible. Returns NULL for a CLAIMED key (suppressed);
   * TRUE for retention-CERTAIN; FALSE for retention-by-ABSTENTION.
   * Order (verdict-identical to any claim-first ordering — a text
   * or private base can never claim):
   * <ol>
   * <li>PRIVATE base token → CERTAIN (ArC's isOverriden returns
   * false for private regardless of identity — the round-3
   * finding-4 winner RIDE; identity is irrelevant when private
   * never overrides).</li>
   * <li>Un-proved base identity (either side text) → ABSTENTION —
   * the leg-1 cap, INCLUDING a base-TEXT key retained by absence
   * (the plan's base-canonical-only caveat on the absence
   * leg).</li>
   * <li>Proven identity + a token-compatible canonical sibling →
   * CLAIMED (suppressed — leg 2).</li>
   * <li>Any SAME-NAME sibling with an un-proved (text) identity and
   * the same METADATA arity → ABSTENTION — abstention DOMINATES
   * rules-declines and unequals within one child (the
   * sibling-aggregation rule, scoped to ONE name per §2: a
   * different name's text sibling never demotes this member — K184
   * pins the scope; an arity-differing sibling can never be an
   * override and does not cap; a proven-unequal canonical sibling
   * is a genuine overload and does not cap).</li>
   * <li>Otherwise → CERTAIN: absence with a base-canonical identity
   * (leg 4, ArC's most certain case), the proven rules-declines
   * (leg 3), or all-proven-unequal overloads.</li>
   * </ol>
   *
   * <p>RESIDUAL (re-worded #280 R16/4940410800): the fabrication-
   * direction residual the R15 disposition left open is CLOSED — the
   * CERTAIN legs (3 AND 4, the final return) now require
   * {@link #extractionAttestedByIndex}'s index attestation, so an
   * extractor-missed override (probed: `<T> @Ann String m()`) reads
   * BY-ABSTENTION, never CERTAIN (K234). The `throws\s+` fix (K226)
   * closed the whitespace family at the extractor; the guard makes
   * EVERY remaining miss family safe by abstention. R17 closed the
   * two precision residuals the bot escalated: the member match is
   * LINE-ANCHORED (a phantom call-statement match lands on the call
   * line, never the indexed member's line — K235a) and the
   * error-completeness check is UNCONDITIONAL (a parse-errored file
   * abstains at positive counts too — K235b). The standing
   * residuals are the receipted ones in extractionAttestedByIndex's
   * javadoc: abstention-direction degradations (flag off, build
   * failed, errored files, name-form misses). R18 closed the
   * last precision residual (the same-line body phantom — the
   * ARITY conjunct plus the upstream leg-3 cap close the whole
   * family, K236). An unmatched declaration must not count as a
   * certain absence — and now cannot, wherever an oracle can
   * vouch.
   */
  private static Boolean classifyRetention(
      DeclaredMemberKey baseMember,
      Map<String, Integer> declared,
      String baseTypeName,
      String childTypeName,
      boolean extractionAttested) {
    String baseKey = baseMember.key();
    if ("private".equals(tokenOfKey(baseKey))) {
      return true;
    }
    String baseIdentity = identityOfKey(baseKey);
    if (!identityProved(baseIdentity)) {
      return false;
    }
    if (claimedByChild(baseKey, declared.keySet(), baseTypeName, childTypeName)) {
      return null;
    }
    for (Map.Entry<String, Integer> sibling : declared.entrySet()) {
      // Implementation-review round-1 finding 1: the sibling-
      // aggregation rule scopes the cap to ONE NAME (PLAN-243-CR2
      // §2: "within ONE child, over the same-name child key set") —
      // the declared map is prefiltered by ALL the base's names, so
      // an unrelated name's text sibling must never demote this
      // member's retention (the pre-fix leak flipped leg-4 absences
      // and leg-3 rules-declines to ABSTENTION; K184 pins it).
      if (!identityProved(identityOfKey(sibling.getKey()))
          && sibling.getValue() == baseMember.arity()
          && sibling.getKey().startsWith(namePrefixOfKey(baseKey) + '\u0000')) {
        return false;
      }
    }
    // #280 R16 (4940410800 on 4935586428 — the extraction-completeness
    // guard, K234): the CERTAIN rides (legs 3 AND 4 — the proven
    // rules-declines and the ABSENCE) may claim CERTAIN only when the
    // javac index ATTESTS the child's extraction completeness. An
    // extractor-MISSED override (probed: `<T> @Ann String m()` — a
    // TYPE_USE annotation after the type-parameter clause never
    // matches the METHOD pattern) otherwise reads as certain absence
    // and fabricates CERTAIN retention (K234a: the exact Helper
    // binding rode uncapped to DEFINITE — the bot's scenario). No
    // oracle — flag off, build failed, name-form miss, ambiguity —
    // abstains (BY-ABSTENTION): without an oracle, absence is not
    // provable. Leg 1 (private) returns above — it is independent of
    // the child's declarations.
    return extractionAttested;
  }

  /**
   * CR3 1.2 (4906532061, K188): drops a LEADING receiver parameter
   * from the TEXTUAL parameter list — a parameter NAMED `this`
   * whose type matches the declaring type (JLS 8.4.1, and 8.8.1
   * for constructors: the receiver parameter's name IS `this`; a
   * formal parameter can never be named `this`, a reserved
   * literal — so a this-named leading parameter is ALWAYS a
   * genuine receiver, and the type conjunct can never FALSE-drop
   * a formal parameter; the key-identity half is decline-safe by
   * construction, probe-verified). javac/jandex exclude the
   * receiver from method parameters, so the textual key machinery
   * (which counts it) diverges from ArC's true override decision.
   * THREE sites consult this (round-8 implrev finding 4, the
   * stale round-7 carry-over corrected): the point-side TEXT arm
   * (initializerMemberKey), the child-side
   * declaredInitializerKeys, and the point-side metadata arity in
   * memberKeysByOwner — the locator-arity comparison
   * (ownerMethodOrNull) deliberately reads receiverTolerantArity
   * instead (its own javadoc: never receiverDropped, a defensive
   * site — the §5.11 by-run receipt). CR3 §5.9 (round-7 4907176338 + implrev-7):
   * the simple name is the last segment after '.' OR '$' (a
   * static-nested owner demo.Host$Kid renders Kid — the legal
   * 'Kid this' receiver drops, K199). CR3 §8.1 (round-8,
   * 4907557151 + 4906532061's follow-up 4907570775 — the PRIORITY
   * round-8 finding): the type conjunct compares the receiver
   * type's LAST SEGMENT after '.' or '$' (whitespace stripped,
   * the §5.9 split composed on BOTH sides) against the declaring
   * type's simple name — a QUALIFIED receiver spelling
   * (`init(com.demo.Child this, ...)` or `init(demo.Child this,
   * ...)`) is legal Java and MUST drop (K200; pre-fix the bare-
   * name comparison missed it, the 2-vs-1 arity collision skipped
   * the sibling cap, and the FALSE DEFINITE shipped). The
   * last-segment form CLOSES both §5.9 $-miss residuals (K200b /
   * K200c, probed by run): a top-level class literally named
   * Foo$Bar drops its legal `Foo$Bar this` receiver (both sides
   * render Bar), and a nested class whose simple name itself
   * contains '$' (Outer.Kid$Extra) drops its legal `Kid$Extra
   * this` receiver (both sides render Extra). RESIDUALS
   * (documented, decline-direction or contrived, follow-up scope,
   * never in-PR): (i) the non-`this` NAME spelling — an
   * inner-class receiver spelled by its bare type name
   * (`ClassName`) never matches the reserved-name conjunct; (ii)
   * the inner-class CONSTRUCTOR receiver `Inner(Outer
   * Outer.this)` (JLS 8.8.1) has NAME `Outer.this`, never matches
   * the `this` conjunct, and javac excludes it — any constructor
   * parameter reaching these sites leaves such a receiver
   * un-dropped (the #246 constructor-kind seam's reach is the
   * boundary receipt); (iii) a receiver whose type spelling's
   * last segment coincides with the declaring simple name while
   * denoting a DIFFERENT type is impossible for a legal receiver
   * (javac type-checks the receiver against the declaring type),
   * so no false-drop class exists. The OBSERVER channel's
   * textSignatureKey reads the same textual list —
   * decline-direction only there (a lost suppression = an extra
   * observer fact, the documented one-side over-approximation; no
   * ladder interaction). The RECEIVER PARAMETER'S OWN minted
   * point is CLOSED at the fact loop (PLAN-243-CR3-R13 item B,
   * amended R15 T2/4935586388: receiverFreeParameters excludes a
   * first-position receiver named `this` OR ending in `.this` —
   * the SAME predicate as the javac shape guard,
   * JavacInjectionTypeShapes.hasReceiverParameter — from the count and the loop;
   * K188b pins the bare form, K224 pins the QUALIFIED constructor
   * receiver `Outer.this`: no receiver fact, the helper at
   * receiver-free index 0). NO fact-side receiver residual
   * remains; the key side's residual (ii) above (the non-`this`
   * NAME spelling) is the standing follow-up. CLASS
   * PRECEDENT (AGENTS): receiverParameterAbstains
   * (JavacInjectionContractMigrationTest, CodeRabbit 4724039702) is
   * the prior fixed instance of the receiver-arity class — the
   * SHAPES seam abstains and stays green; untouched here.
   */
  private static java.util.List<SourceMetadataScannerState.Parameter> receiverDropped(
      java.util.List<SourceMetadataScannerState.Parameter> parameters,
      String declaringTypeSimpleName) {
    if (parameters.isEmpty()) {
      return parameters;
    }
    SourceMetadataScannerState.Parameter first = parameters.get(0);
    // CR3 §11.4 (round-9, 4914576261 — the false-DEFINITE edge): a
    // legal receiver in a GENERIC child may carry its type arguments
    // (`demo.Child200g<T> this`), so they are STRIPPED before the
    // last-segment compare — a fixpoint innermost-first erase of
    // `<[^<>]*>` over the whitespace-stripped spelling (probed by
    // run: nested `Map<String,List<String>>` and spaced `< T >`
    // arguments erase to the bare name; the empty `<>` receiver SHAPE
    // is illegal Java, probed exit 1, so no fixture carries it). The
    // strip composes BEFORE the simpleNameOf last-segment compare on
    // the receiver side (the declaring side is already a simple name).
    String receiverType = first.type().replaceAll("\\s+", "");
    String previous;
    do {
      previous = receiverType;
      receiverType = previous.replaceAll("<[^<>]*>", "");
    } while (!receiverType.equals(previous));
    if ("this".equals(first.name())
        && simpleNameOf(receiverType)
            .equals(simpleNameOf(declaringTypeSimpleName))) {
      return parameters.subList(1, parameters.size());
    }
    return parameters;
  }

  /**
   * CR3 1.2 site (iii): the locator's arity comparison is
   * RECEIVER-TOLERANT — the caller passes the POST-DROP arity (the
   * point's effective parameter count), while the candidate's RAW
   * textual parameters may still carry the receiver (one more than
   * the effective count). This helper consults its OWN tolerant
   * form (raw-count == effective, or effective+1 with a
   * this-named first parameter) — never receiverDropped, whose
   * simple-name type conjunct would additionally require the
   * declaring type's spelling. ONE consumer since the R18
   * impl-review round-1 fold (the member match moved to the TYPED
   * form, {@link #receiverTypedTolerantArity}): the locator here —
   * a DEFENSIVE site, the windowed declaration-identity check
   * abstains receiver-bearing correlations deterministically; the
   * by-run probe receipt lives in RESOLUTION-243-CR2's round-7
   * section, §5.11, implrev-9. Its M62 pin migrated with the
   * consumer: the A+1 branch of the TYPED helper is what K236r
   * discriminates now.
   */
  private static boolean receiverTolerantArity(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.MethodInfo candidate,
      int effectiveArity) {
    java.util.List<SourceMetadataScannerState.Parameter> raw =
        SourceMetadataScanner.parameters(file, candidate.parameters());
    if (raw.size() == effectiveArity) {
      return true;
    }
    if (raw.size() == effectiveArity + 1 && !raw.isEmpty()) {
      SourceMetadataScannerState.Parameter first = raw.get(0);
      return "this".equals(first.name());
    }
    return false;
  }

  private static String simpleNameOf(String typeName) {
    // CR3 §5.9 + §8.1 (round-8 4907557151): the last segment after
    // '.' OR '$' — a static-nested owner demo.Host$Kid renders Kid
    // (the legal receiver spelling). The round-8 receiver-drop fix
    // composes this split on BOTH sides of the type conjunct, so
    // the two former $-miss residuals (a top-level Foo$Bar and a
    // nested Kid$Extra simple name) now MATCH and drop (K200b /
    // K200c, probed by run) — the former miss-class receipts are
    // superseded; the non-`this` NAME-spelling residual remains
    // (receiverDropped's javadoc, decline-direction).
    int cut = Math.max(typeName.lastIndexOf('.'), typeName.lastIndexOf('$'));
    return cut < 0 ? typeName : typeName.substring(cut + 1);
  }

  /** The name section of a built key — the prefix before the first NUL. */
  private static String namePrefixOfKey(String key) {
    int delimiter = key.indexOf('\u0000');
    return delimiter < 0 ? key : key.substring(0, delimiter);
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
   * The union of two witnessed-member sets with CERTAIN-DOMINANCE on
   * equal keys (CR2 §2's multi-witness rule, active in BOTH
   * union-merge sites — across children within one base visit and
   * across the same-named base occurrences' map merges): a key
   * rides the ladder CERTAIN iff AT LEAST ONE contributing child's
   * retention was CERTAIN; abstention-only contributions read
   * BY-ABSTENTION.
   */
  static Set<WitnessedMember> unionWitnessed(
      Set<WitnessedMember> first, Set<WitnessedMember> second) {
    Map<String, Boolean> byKey = new HashMap<>();
    for (WitnessedMember member : first) {
      byKey.merge(member.key(), member.certain(), Boolean::logicalOr);
    }
    for (WitnessedMember member : second) {
      byKey.merge(member.key(), member.certain(), Boolean::logicalOr);
    }
    Set<WitnessedMember> union = new HashSet<>();
    for (Map.Entry<String, Boolean> entry : byKey.entrySet()) {
      union.add(new WitnessedMember(entry.getKey(), entry.getValue()));
    }
    return union;
  }

  /**
   * Every method key the type itself declares in the initializer
   * key domain — the IDENTITY domain (canonical correlation with
   * the \u0001 tag, text fallback) plus the VISIBILITY token — over
   * ALL declared methods (annotated or not, the ArC seenMethods
   * semantics), name-prefiltered by the base keys' names — each
   * keyed with its METADATA arity (the parameter count, never
   * key-text comma counting).
   */
  private static Map<String, Integer> declaredInitializerKeys(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String typeName,
      Set<String> baseNames) {
    Map<String, Integer> declared = new HashMap<>();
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
      java.util.List<SourceMetadataScannerState.Parameter> parameters =
          SourceMetadataScanner.parameters(file, method.parameters());
      // CR3 1.2 site (ii): the child-side key + METADATA arity drop the
      // receiver (the same rule the point side carries — never comma
      // counting; the drop is part of the textual extraction).
      java.util.List<SourceMetadataScannerState.Parameter> effective =
          receiverDropped(parameters, simpleNameOf(typeName));
      declared.put(
          initializerMemberKey(
              scanner, file, typeName, method.name(), method.start(),
              effective, methodVisibilityToken(method.annotationBlock())),
          effective.size());
    }
    return declared;
  }

  private InheritedInjectionKeys() {}
}
