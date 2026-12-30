package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Issue #316 — the T-1 tier of the #264 from-scratch decomposition
 * (PLAN-316), since T-2/T-3 hosting the landed rungs 3 and 5: the JLS 6.4.1
 * adjudication seam for a wildcard-bound simple annotation spelling. ONE seam,
 * one definite entry-gate arm,
 * and the abstention marker discipline; every not-yet-landed rung
 * ABSTAINS (the atomicity principle: over-decline is the safe
 * direction — the wildcard stays untrusted, the
 * {@code route_values_wildcard_ambiguous} marker rides the fact,
 * nothing definite is fabricated).
 *
 * <p>The ladder (the T-1 shape; later tiers fill the stubbed rungs in
 * merge order — each one only NARROWS the abstention):
 * <ol>
 * <li>the entry gate: the site's import state. A single-type import
 *     of the name binds it at the site (JLS 6.4.1's strongest import
 *     rung) — canonical FQN ⇒ PROVEN_CANONICAL, non-canonical ⇒
 *     SHADOWED, a distinct duplicate (illegal JLS 7.5.1, including the
 *     all-canonical jakarta+javax parity pair) ⇒ UNPROVABLE with the
 *     {@code duplicate_single_type_import} reason. A single-static
 *     import naming the simpleName is KIND-CONSULTED (T-5, #320 — the
 *     {@link WildcardBindingSuppliers.StaticImportKind} tri-state):
 *     TYPE yields an EFFECTIVE single-type import that joins the
 *     conflict and namesake machinery (never a PROVEN over an
 *     effective import); NON_TYPE collects nothing (a field, a
 *     method, or a names-nothing import never displaces a type —
 *     the PLAN-316 receipt-3 interim cost removed); UNKNOWN collects
 *     {@code static_import_kind_unresolved:<prefix>} (the CR-…148
 *     no-false-DEFINITE rule — never a definite verdict over the
 *     possibly-error-typed site). A one-segment {@code import static Path;} (the
 *     R18-5 malformed shape, durably unknown — no rung can ever
 *     resolve it) collects {@code malformed_static_import}. A
 *     same-CU TOP-LEVEL namesake beside a single-type import of the
 *     name is a compile error (JLS 7.5.1) ⇒ UNPROVABLE with the
 *     {@code single_type_import_namesake_conflict} reason — UNLESS the
 *     import names the SAME type as the namesake declaration, in
 *     which case JLS 7.5.1 IGNORES the import (redundant, not
 *     erroneous) and the namesake rung answers SHADOWED;</li>
 * <li>rung 2b — the TYPE-PARAMETER clause tri-state (T-4, #319,
 *     javac-probed PROBE-M/P-tp; since #347 INTERLEAVED per level
 *     with rung 2's member consult and rung 4's inherited consult —
 *     PLAN-347 §2.1, the JLS 6.4.1 order member(i) &gt; tp(i) &gt;
 *     inherited(i), innermost first): the METHOD clause outranks
 *     every class scope (JLS 6.3); an in-scope TYPE PARAMETER named
 *     like the annotation makes the site javac-error-typed ⇒
 *     UNPROVABLE with the marker, never the arm's PROVEN and never a
 *     member shadow — but the class's own MEMBER type shadows its
 *     own type parameter (P-co-presence), so member(i) answers
 *     UNMARKED SHADOWED first, and the class parameter still
 *     outranks the inherited member (P-tparam-vs-inherited). The
 *     clause parses through the shared
 *     {@link JavacTypeParameterClause} (declarator-anchored,
 *     balanced, fail-closed — the no-arg anchor for blank parameter
 *     text; leading annotations strip through the balanced
 *     argument-accepting scan, #347) LAZILY, only after the entry
 *     gate confirms the wildcard-bound shape; an unparseable clause
 *     at ANY scope COLLECTS an abstention (a local-class chain
 *     level likewise) that degrades ONLY the PROVEN exits (the M-1
 *     sentinel mapping: no clause ⇒ empty; failed parse ⇒
 *     abstain);</li>
 * <li>the in-file namesake rung (already implemented on main, hoisted
 *     above the single-type arm per JLS 6.4.1: same-CU types and
 *     member types rank above a single-type import — since #347 the
 *     chain-level member consult runs INSIDE the interleaved walk
 *     ahead of the tp clause, and this rung's whole-chain consult is
 *     the post-walk FALLBACK): a same-CU top-level or scope-aware
 *     member namesake ⇒ SHADOWED (the binding is the namesake,
 *     provably not canonical);</li>
 * <li>rung 4 — the ENCLOSING-CHAIN inherited-member walk (T-4,
 *     #319; since #347 the per-level consult inside the interleaved
 *     walk): each containment level's single-level superclass is
 *     resolved over the declared universe (the LEXICAL rung above
 *     every import consult — P4/P6/P8/P11b; a QUALIFIED extends
 *     spelling abstains until T-6's head qualification; the extends
 *     name's single-static imports are KIND-CONSULTED (T-5, #320): a
 *     TYPE import resolves the member over the same-package decoy
 *     (P-k5 — R10-9 retired), a NON-type import never blocks the
 *     resolution (P-k12), an UNKNOWN kind or a malformed static
 *     import abstains) and its DIRECT members
 *     checked (the ISR accessibility discipline, reused) ⇒ SHADOWED
 *     on a proven member, definite beats abstention. The walk is
 *     EXHAUSTIVE: abstentions (a local-class level, an
 *     unenumerable inherited set — a superclass with its own
 *     extends/implements clause keeps level-two-plus UNENUMERABLE,
 *     the AGENTS multi-level residual; an implements clause on the
 *     level; a binary-only superclass) COLLECT and the walk
 *     continues; a collected abstention with no proven member
 *     degrades the PROVEN exits only. Scope (JDK-4901280): at a
 *     CLASS-HEADER occurrence the owner's own inherited members are
 *     NOT in scope (the {@code inheritedHeaderScoped} site key);
 *     every enclosing level is in scope at both site forms;</li>
 * <li>RUNG 3 (T-3, #318) is LANDED between
 *     the arm and rung 5: the cross-file same-package SOURCE
 *     namesake over the declared-universe walk — duplicates abstain
 *     (R11-2: uniqueness is a COUNT, never a first-match, collected
 *     before the identity filter and before any binary consult); the
 *     canonical same-package declaration is not a shadow (P16: the
 *     ladder continues, only the shadow answer suppressed); a unique
 *     non-canonical namesake ⇒ SHADOWED (definite, unmarked) that
 *     consults the universe health gate first (M-2: an unhealthy
 *     walk cannot prove uniqueness — the verdict degrades to
 *     UNPROVABLE, the health reasons riding the abstaining marker).
 *     RUNG 5 (T-2, #317) is LANDED between rung 3 and the guard:
 *     the same-package BINARY shadow — the single-pass merged
 *     tri-state consult over the declared binary
 *     inputs ({@link WildcardBindingUniverse}); any FOUND entry
 *     ⇒ SHADOWED (definite beats abstention; a FOUND entry that IS
 *     the canonical's own classfile is not a shadow — the ladder
 *     continues, the P16 binary arm); no FOUND + any UNREADABLE ⇒
 *     UNPROVABLE with the {@code unreadable_binary_lookup:<relative>}
 *     reason; all ABSENT ⇒ continue to the guard;</li>
 * <li>RUNG 6's STATIC-ON-DEMAND arm (T-5, #320 — the tier's charter
 *     arm of the competing-supplier consult): an {@code import
 *     static P.*;} whose base type supplies — or may supply — the
 *     name as a type collects
 *     {@code static_on_demand_supplier:<P>} at the ABSTENTION GUARD
 *     (a definite exit outranks an on-demand supplier by JLS 6.4.1
 *     and can never see these reasons); the remaining supplier
 *     consults (the type-on-demand and package-on-demand flavors,
 *     the binary tri-state) and the PROVEN baseline are T-6's;</li>
 * </ol>
 *
 * <p>The abstention guard: a wildcard-bound site that reaches the
 * fall-through abstains — UNPROVABLE. The {@link Verdict}→behavior
 * mapping is the caller's: PROVEN_CANONICAL trusts the wildcard-bound
 * occurrences with NO marker; SHADOWED and NOT_WILDCARD_BOUND keep the
 * canonical-only fallback with NO marker; UNPROVABLE keeps the fallback
 * and fires the per-kind visibility marker, the collected reasons
 * riding the fact-level {@code javacRouteAbstentionDiagnostics} slot
 * (never a scan-global diagnostic — the #62 blast-radius rule).
 *
 * <p>The reason channel: {@link SourceMetadataScanner#wildcardEntryGateAbstentionReasons}
 * is the COLLECTION slot — reset at every {@link #adjudicate} entry,
 * appended to by the entry gate's UNKNOWN consults and the landed
 * rungs (T-2's rung 5 appends {@code unreadable_binary_lookup}), and
 * SNAPSHOTTED into the returned {@link Adjudication} at return —
 * AFTER the health-gate merge (the root-level health vocabulary
 * {@code missing_declared_root} / {@code unparsed_declared_file} /
 * {@code unreadable_binary_input} appends on every UNPROVABLE
 * verdict, deduplicated, rung reasons first; EMPTY reasons ⇒ the
 * {@code javacRouteAbstentionDiagnostics} attribute stays absent —
 * a shape abstention under a HEALTHY universe is not a gap).
 * Callers consume the snapshot and never read the field: the media
 * lane interleaves its class/method arms' evidence construction
 * after both adjudications, and a live-field read would be clobbered
 * (adjudicate is deterministic in the site inputs — the slot resets
 * per entry and the health reasons are a pure function of the
 * scanner state — so the snapshot is exact).
 */
final class WildcardBindingResolution {

  /**
   * The adjudication of one wildcard-bound simple spelling. The
   * trichotomy (PROVEN_CANONICAL / SHADOWED / UNPROVABLE) is the
   * answer set for a wildcard-bound site; NOT_WILDCARD_BOUND is the
   * entry gate's fourth state — the site is provably not bound by the
   * wildcard (no simple occurrence, or no canonical on-demand import)
   * and the ladder declines without a marker.
   */
  enum Verdict { PROVEN_CANONICAL, SHADOWED, UNPROVABLE, NOT_WILDCARD_BOUND }

  /**
   * One occurrence site's inputs. {@code headerScoped} is rung 2's
   * legacy scope key (the #246-B guard); {@code inheritedHeaderScoped}
   * is rung 4's OCCURRENCE-SITE key (the JDK-4901280 rule: at a
   * class-header occurrence the owner's own inherited members are
   * NOT in scope — the T-8 lane arms pass divergent keys);
   * {@code method} is the occurrence's MethodInfo — NULL at every
   * CLASS-HEADER site (a method's type parameters span the method
   * body only, JLS 6.3): the rung-2b method arm's sentinel.
   */
  record Site(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String owner,
      String rawBlock,
      boolean headerScoped,
      boolean inheritedHeaderScoped,
      SourceMetadataScannerState.MethodInfo method) {}

  /**
   * The per-adjudication answer plus its REASON SNAPSHOT — the
   * entry-gate abstention reasons in collection order (empty for the
   * shape abstentions: a shape is not a gap).
   */
  record Adjudication(Verdict verdict, List<String> reasons) {
    Adjudication {
      reasons = List.copyOf(reasons == null ? List.of() : reasons);
    }
  }

  /** Adjudicates the wildcard binding of {@code simpleName} at one site. */
  static Adjudication adjudicate(
      Site site, String simpleName, Set<String> canonicalFqns) {
    // The slot contract: reset at entry, snapshot at return (the
    // class javadoc) — callers never read the field.
    site.scanner().wildcardEntryGateAbstentionReasons = new ArrayList<>();
    Verdict verdict = adjudicateRaw(site, simpleName, canonicalFqns);
    if (verdict == Verdict.UNPROVABLE) {
      // The health-gate REASON merge (T-2, GROUP D / CR-…954): the
      // root-level health reasons ride the ABSTAINING marker's
      // evidence — fact-level visibility, never a scan-global
      // diagnostic (the #62 blast-radius rule; a missing TEST-scope
      // root is common in production-only checkouts). A DELIBERATE
      // WIDENING of the reference's evidence-level merge (PLAN-317
      // §8): definite verdicts and NOT_WILDCARD_BOUND stay
      // reason-free (they mint no evidence object). The merge runs
      // BEFORE the snapshot below — a merge after it would be a
      // silent no-op. Rung reasons (collection order) stay first;
      // the health reasons append, deduplicated.
      for (String reason
          : WildcardBindingUniverse.universeHealthReasons(site.scanner())) {
        addDeduplicated(site.scanner().wildcardEntryGateAbstentionReasons,
            reason);
      }
    }
    return new Adjudication(
        verdict, site.scanner().wildcardEntryGateAbstentionReasons);
  }

  private static Verdict adjudicateRaw(
      Site site, String simpleName, Set<String> canonicalFqns) {
    SourceMetadataScanner scanner = site.scanner();
    SourceMetadataScannerState.SourceFile file = site.file();
    String rawBlock = site.rawBlock();
    // The gate's two decline checks run FIRST — by construction no
    // collected UNKNOWN can coexist with a NOT_WILDCARD_BOUND exit.
    Verdict decline = entryDecline(rawBlock, file, simpleName, canonicalFqns);
    if (decline != null) {
      return decline;
    }
    // The kind-aware single-static consult (T-5, #320): UNKNOWN
    // collects the kind reason (the vocabulary stays truthful — the
    // kind is still unresolved to the scanner); TYPE yields an
    // EFFECTIVE single-type import (JLS 6.4.1: a single-static
    // import of a type ranks with a single-type import) CARRYING
    // its resolved DECLARATION identity; NON_TYPE collects nothing
    // (a field/method/empty import never displaces a type — the
    // PLAN-316 receipt-3 interim cost removed). Runs BEFORE the
    // definite exits so the poison can reach them all; the
    // malformed static branches (name-independent, the R18-5
    // discipline) keep the static family's position ahead of the
    // single-type family.
    List<String> effectiveTypeImports = new ArrayList<>();
    List<WildcardBindingUniverse.ResolvedType> effectiveDeclarations =
        new ArrayList<>();
    for (String prefix
        : wellFormedSingleStaticPrefixes(file, simpleName)) {
      WildcardBindingSuppliers.KindDecision decision =
          WildcardBindingSuppliers.singleStaticImportKindDecision(
              scanner, file, prefix, simpleName);
      if (decision.kind() == WildcardBindingSuppliers.StaticImportKind.UNKNOWN) {
        addDeduplicated(scanner.wildcardEntryGateAbstentionReasons,
            "static_import_kind_unresolved:" + prefix);
      } else if (decision.kind()
          == WildcardBindingSuppliers.StaticImportKind.TYPE) {
        addDeduplicated(effectiveTypeImports, prefix + "." + simpleName);
        effectiveDeclarations.add(decision.declaration());
      }
    }
    scanner.wildcardEntryGateAbstentionReasons
        .addAll(malformedStaticImportReasons(file));
    scanner.wildcardEntryGateAbstentionReasons
        .addAll(malformedSingleTypeImportReasons(file));
    // A single-type-shaped sentinel's name is unrecoverable — a
    // compile-error unit must not resolve as proven (boolean, no
    // reason; the frozen malformed vocabulary is untouched).
    if (singleTypeShapedSentinelPresent(file)) {
      return Verdict.UNPROVABLE;
    }
    TypeImportView view =
        TypeImportView.of(file, simpleName, effectiveTypeImports);
    // The IDENTITY collapse (the CodeRabbit round-2 fold on #350,
    // PLAN-320 §9c; probes P-k18/P-k27/P-k28): imports that
    // identify the SAME declaration are legal duplicates — a mixed
    // single-type/static pair (`import p.Parent.Path;` +
    // `import static p.Child.Path;`, Child extends Parent) and two
    // statics through Parent and Child all name the one member
    // (javac exit 0, binds Lp/Parent$Path). The spellings differ,
    // so the comparison runs on the RESOLVED DECLARATION identities:
    // the effective side carries its KindDecision declaration; the
    // scanned side resolves through the dotted-form consult. Equal
    // identities collapse into ONE effective entry (the arm answers
    // SHADOWED, never PROVEN — the P-k1a invariant); a NULL
    // resolution on either side does NOT collapse (P-k16's
    // same-string different-types shape abstains fail-closed);
    // DISTINCT identities conflict below.
    // The round-2 verification fold: an IDENTITY-SET rule, never a
    // count equality — one scanned import beside TWO same-identity
    // effective imports (import other.Parent.Path; + static
    // other.Parent.Path; + static other.Child.Path;) is legal Java
    // (javac exit 0, binds Lother/Parent$Path) and must collapse;
    // the count guard wrongly conflicted it. The set spans every
    // scanned resolution and every effective declaration; ONE
    // distinct non-null identity ⇒ collapse; any null ⇒ not.
    ImportConflictState conflictState = importConflictState(
        scanner, view, effectiveDeclarations);
    boolean sameTypeCollapse = conflictState.collapse();
    boolean conflict = conflictState.conflict();
    if (conflict) {
      scanner.wildcardEntryGateAbstentionReasons
          .add("duplicate_single_type_import:" + simpleName);
    }
    // The identity-DEDUPED effective spelling list replaces the raw
    // one in the view (two effective entries of ONE identity are
    // legal duplicates — P-k28 — and must not trip the arm's
    // size==1 check; the sameTypeCollapse flag handed to the arm
    // empties the scanned side for the merged entry).
    List<String> dedupedEffective = new ArrayList<>();
    List<WildcardBindingUniverse.ResolvedType> seen = new ArrayList<>();
    for (int index = 0; index < effectiveTypeImports.size(); index++) {
      WildcardBindingUniverse.ResolvedType declaration =
          effectiveDeclarations.get(index);
      if (declaration == null || !seen.contains(declaration)) {
        if (declaration != null) {
          seen.add(declaration);
        }
        dedupedEffective.add(effectiveTypeImports.get(index));
      }
    }
    view = TypeImportView.of(file, simpleName, dedupedEffective);
    if (view.topLevelNamesake()
        && (!view.importedTypes().isEmpty()
            || !view.effectiveImports().isEmpty())) {
      // JLS 7.5.1 (single-type) and the P-k3 receipt (static-type):
      // the import line is a compile error against the same-CU
      // top-level namesake — the site is error-typed. The identity
      // collapse does NOT bypass this exit (the plan-review fold:
      // the effective entry survives the collapse and 7.5.3/7.5.4
      // still error the CU).
      scanner.wildcardEntryGateAbstentionReasons
          .add("single_type_import_namesake_conflict:" + simpleName);
      return Verdict.UNPROVABLE;
    }
    Verdict definite;
    // Rung 2b, the METHOD arm (T-4, #319): the occurrence's own
    // method's type parameters outrank every class scope (JLS 6.3 —
    // a method's type parameters span its body only; the Pm probe:
    // the method clause beats the owner's member too), so this arm
    // runs FIRST. A NAMESAKE makes the site javac-error-typed (a
    // type variable is not an annotation type — the P-tp receipt) ⇒
    // UNPROVABLE with the marker, never the arm's PROVEN and never a
    // member shadow; an unparseable clause COLLECTS the abstention
    // (the M-1 sentinel mapping: no clause ⇒ empty; failed parse ⇒
    // abstain — never conflated). The TWO UNPROVABLE early returns
    // (the method-clause NAMESAKE here and the chain NAMESAKE below),
    // the import-arm escape decline, and the arm-degrade exit
    // are the only exits that bypass
    // the poison wrapper — joining the pre-existing UNPROVABLE exits
    // (the conflict return, rungs 3/5, the guard); all UNPROVABLE,
    // nothing to degrade.
    TypeParameterState methodClause =
        methodClauseState(file, simpleName, site.method());
    if (methodClause == TypeParameterState.NAMESAKE) {
      return Verdict.UNPROVABLE;
    }
    // The INTERLEAVED owner-chain walk (#347, PLAN-347 §2.1 — the
    // JLS 6.4.1 per-level order, replacing T-4's 2b-owner-chain +
    // rung-4 pair): each containment level, innermost first, is
    // consulted member(i) > tp(i) > inherited(i) — the probes
    // P-co-presence/P1 (the class's own member shadows its own type
    // parameter), P-tparam-vs-inherited (the class type parameter
    // beats the inherited member), P3/P4/P5 (the inner level's
    // inherited/member beats every enclosing scope). A definite
    // member or inherited hit ⇒ SHADOWED through the DEFINITE
    // channel — `definite` is set and the arm/rung-3/rung-5 blocks
    // below are skipped, but the value flows to the END of the
    // ladder so the entry-gate poison wrapper still sees it (WIMRT
    // cell 23's pin); collected abstentions (a local-class level —
    // all three consults skipped, its chain unprovable; an
    // unparseable level clause; an unenumerable inherited set)
    // degrade ONLY the PROVEN exits below.
    InterleavedState chain = interleavedOwnerChain(
        scanner, file, site.owner(), simpleName,
        site.headerScoped(), site.inheritedHeaderScoped());
    if (chain.namesake()) {
      return Verdict.UNPROVABLE;
    }
    boolean clauseAbstained =
        methodClause == TypeParameterState.ABSTAIN || chain.abstained();
    if (chain.shadowed()) {
      definite = Verdict.SHADOWED;
    } else {
      // Rung 2 and the single-type arm run only when the walk did
      // not answer: the whole-chain member consult here is the
      // post-loop FALLBACK (defense-in-depth — it subsumes the
      // per-level consults on resolved chains and remains the only
      // member sensor for the unresolved-owner paths). The T-5 fold
      // (#350): the arm carries the sameTypeCollapse flag. The
      // AMBIGUOUS bit (#351 item 20 / B9, CodeRabbit round 1 on
      // #369) suppresses ONLY the RENDER-KEYED member lookup inside
      // the call — the namesake rung (file-level) and the
      // explicit-import arm still run, so the arm's PROVEN degrades
      // through clauseAbstained BEFORE the same-package rungs can
      // mint a definite SHADOWED over an explicit canonical import
      // (JLS 6.4.1 precedence; the whole-call suppression minted one
      // over a cross-file namesake — the 4996330679 finding).
      definite = namesakeOrArmVerdict(site, view, simpleName,
          canonicalFqns, sameTypeCollapse, chain.ambiguous());
      // An escape-bearing requesting file answers UNPROVABLE on the
      // import arm's PROVEN_CANONICAL — the one exit minted from the
      // escape-blind raw scans: the escaped import lines are
      // unmatchable-raw, so the unguarded mint would answer PROVEN
      // over a file whose bindings javac alone can prove. The
      // STRUCTURAL answers above stay untouched (every SHADOWED
      // verdict is decline-direction anyway). The reason is collected
      // BEFORE the clauseAbstained degrade below, so the COMBINED case
      // still surfaces unicode_escape_present.
      // THE MERGE AMENDMENT (the ImportTree facts arm): the gate rides
      // the FACTS-GATED blindness - an import-position escape is
      // javac-grounded (the single-type import view IS the parse) and
      // the gate must not fire for it, while an escape OUTSIDE import
      // territory keeps the whole decline even with facts present
      // (the namesake-precedence consults minting this PROVEN read the
      // raw view and stay blind there), and the degradation lane
      // (facts == null) keeps the blanket decline via the predicate's
      // own null path.
      // THE CONSULT: a file the mirror provably compiled clean
      // resolves through the decoded namesake views — a decoded
      // same-CU/enclosing member, inherited-member, or same-package
      // namesake still degrades the PROVEN exit (the shadow is
      // real); none, and the PROVEN_CANONICAL stands (the facts-
      // gated decline fold, one predicate shared with the QCR lane;
      // the unlifted-sibling fail-close degrades too — the
      // degradation lanes keep the whole decline).
      // the lift is EARNED — the
      // decline also stands when the raw occurrence has no
      // javac-parsed backing (escape-formed comment text stays a raw
      // occurrence; the masker does not decode its delimiters). A
      // live occurrence is parse-backed and the PROVEN stands
      // unchanged; a ghost never receives it.
      if (definite == Verdict.PROVEN_CANONICAL
          && EscapeResolutionConsult.factsGatedDeclineStands(
              scanner, file, site.owner(), simpleName)) {
        addDeduplicated(scanner.wildcardEntryGateAbstentionReasons,
            "unicode_escape_present");
        return Verdict.UNPROVABLE;
      }
      if (definite == Verdict.PROVEN_CANONICAL
          && MintArbitrationImportGuards.unicodeEscapeOutsideImports(
              scanner, file)
          && !EscapeMemberCorrespondence.parsedAnnotationBacksOccurrenceMemoized(
              scanner, file, site.owner(),
              site.method() == null ? null : site.method().name(),
              site.method() == null ? null : "method",
              canonicalFqns,
              simpleName,
              simpleOccurrenceCount(rawBlock, simpleName))) {
        addDeduplicated(scanner.wildcardEntryGateAbstentionReasons,
            "unicode_escape_present");
        return Verdict.UNPROVABLE;
      }
      if (definite == Verdict.PROVEN_CANONICAL && clauseAbstained) {
        // The arm's PROVEN degraded by an unestablishable clause scope
        // (2b), an unenumerable inherited set (rung 4), or the
        // #351-PR3 anonymous-owner abstention (B6 — the walk's marker
        // short-circuit): the wildcard binding cannot be proven over
        // the competitor window — the safe direction per AGENTS.
        return Verdict.UNPROVABLE;
      }
    }
    if (definite == null) {
      // Rung 3 — the cross-file same-package SOURCE namesake (T-3,
      // #318): the declared-universe walk consult. Duplicates ABSTAIN
      // before anything else (R11-2 — uniqueness is a COUNT, never a
      // first-match, and the abstention returns before rung 5: no
      // binary consult runs on the error-typed site); the CANONICAL
      // same-package declaration is not a shadow (P16 — the ladder
      // continues, keeping rung 5's positive-hit arm reachable); a
      // unique NON-canonical namesake is a definite SHADOWED that
      // consults the universe health gate first (M-2 — on an
      // unhealthy walk the count is not provably unique and the
      // verdict degrades to UNPROVABLE, the health reasons riding
      // the abstaining marker through the wrapper merge).
      Verdict samePackage = WildcardBindingUniverse.samePackageAdjudication(
          scanner, file, simpleName, canonicalFqns);
      if (samePackage == Verdict.UNPROVABLE) {
        return Verdict.UNPROVABLE;
      }
      if (samePackage == Verdict.SHADOWED) {
        definite = Verdict.SHADOWED;
      }
    }
    if (definite == null) {
      // Rung 5 — the same-package BINARY shadow (T-2, #317): the
      // single-pass merged tri-state consult over the declared
      // binary inputs. Any non-canonical FOUND ⇒ SHADOWED (definite
      // beats abstention; the canonical's own classfile is not a
      // shadow — the consult keeps probing past it, the P16 binary
      // arm); no FOUND + any UNREADABLE ⇒ UNPROVABLE with the
      // unreadable_binary_lookup:<relative> reason riding the slot
      // (GROUP O — never a PROVEN over an unreadable shadow
      // consult); all ABSENT ⇒ continue.
      Verdict binary = WildcardBindingUniverse.binaryShadowVerdict(
          scanner, file, simpleName, canonicalFqns,
          scanner.wildcardEntryGateAbstentionReasons);
      if (binary == Verdict.UNPROVABLE) {
        return Verdict.UNPROVABLE;
      }
      if (binary == Verdict.SHADOWED) {
        definite = Verdict.SHADOWED;
      }
    }
    if (definite == null) {
      // Rung 6's static-on-demand supplier consult (T-5's charter
      // arm, #320): an `import static P.*;` whose base type supplies
      // — or may supply — the name as a type collects its reason;
      // the guard abstains with the reason riding the marker
      // (visibility, the #62 blast-radius rule). Consulted ONLY
      // here: a definite exit outranks an on-demand supplier by
      // JLS 6.4.1 (P-k13) and can never see these reasons.
      scanner.wildcardEntryGateAbstentionReasons.addAll(
          WildcardBindingSuppliers.staticOnDemandSupplierReasons(
              scanner, file, simpleName));
      // Rungs 6–8 stub ABSTAIN (T-6 owns them) — the abstention
      // guard. The PROVEN no-competitor baseline is T-6's rung 8;
      // until then every wildcard-bound shape that the 2b tri-state,
      // the in-file namesake rung, rung 4, the single-type arm, rung
      // 3, and rung 5 cannot answer abstains.
      return Verdict.UNPROVABLE;
    }
    // The poison wrapper: an entry-gate UNKNOWN degrades EVERY
    // definite exit — the arm's PROVEN/SHADOWED, the namesake rung's
    // SHADOWED, and rung 3's SHADOWED alike; never a definite verdict
    // over a possibly-error-typed site (the collected reasons ride
    // along).
    if (!scanner.wildcardEntryGateAbstentionReasons.isEmpty()) {
      return Verdict.UNPROVABLE;
    }
    return definite;
  }

  /**
   * The round-2 identity rules (PLAN-320 §9c), extracted at the PMD
   * threshold (behavior identical, the placement documented per
   * AGENTS): the IDENTITY-SET collapse — one scanned import beside
   * TWO same-identity effective imports (import other.Parent.Path;
   * + static other.Parent.Path; + static other.Child.Path;) is
   * legal Java (javac exit 0, binds Lother/Parent$Path) and must
   * collapse; a count guard wrongly conflicted it. The set spans
   * every scanned resolution (via resolveDotted) and every
   * effective declaration (via the KindDecision); ONE distinct
   * non-null identity ⇒ collapse; any null ⇒ not (P-k16's
   * same-string different-types shape abstains fail-closed). The
   * conflict check (javac's own rule is declaration-based,
   * P-k2a/P-k15/P-k16): both flavors present without the collapse,
   * a distinct duplicate in the SCANNED flavor (a single-type
   * import's spelling IS its dotted form — distinct spellings are
   * distinct declarations), or two DISTINCT effective identities ⇒
   * the illegal JLS 7.5.1-class ambiguity.
   */
  private record ImportConflictState(boolean collapse, boolean conflict) {}

  private static ImportConflictState importConflictState(
      SourceMetadataScanner scanner, TypeImportView view,
      List<WildcardBindingUniverse.ResolvedType> effectiveDeclarations) {
    boolean collapse = false;
    if (!view.importedTypes().isEmpty()
        && !effectiveDeclarations.isEmpty()) {
      java.util.Set<WildcardBindingUniverse.ResolvedType> identities =
          new java.util.HashSet<>();
      boolean allResolve = true;
      for (String fqn : view.importedTypes()) {
        WildcardBindingUniverse.ResolvedType resolved =
            WildcardBindingUniverse.resolveDotted(scanner, fqn);
        if (resolved == null) {
          allResolve = false;
          break;
        }
        identities.add(resolved);
      }
      if (allResolve) {
        for (WildcardBindingUniverse.ResolvedType declaration
            : effectiveDeclarations) {
          if (declaration == null) {
            allResolve = false;
            break;
          }
          identities.add(declaration);
        }
      }
      collapse = allResolve && identities.size() == 1;
    }
    long distinctEffectiveIdentities = effectiveDeclarations.stream()
        .filter(java.util.Objects::nonNull).distinct().count();
    // Defense-in-depth only: a TYPE decision always carries its
    // declaration (the consult converts a null-carrying TYPE to
    // UNKNOWN), so the null arm is unreachable — kept fail-closed.
    boolean anyNullDeclaration = effectiveDeclarations.stream()
        .anyMatch(java.util.Objects::isNull);
    boolean conflict = !collapse
        && ((!view.importedTypes().isEmpty()
                && !effectiveDeclarations.isEmpty())
            || view.importedTypes().size() > 1
            || distinctEffectiveIdentities > 1
            || anyNullDeclaration);
    return new ImportConflictState(collapse, conflict);
  }

  /**
   * The entry gate's two decline checks: NOT_WILDCARD_BOUND when the
   * site is provably not bound by the wildcard (no simple occurrence,
   * or no canonical on-demand import), NULL to continue the ladder.
   */
  private static Verdict entryDecline(
      String rawBlock, SourceMetadataScannerState.SourceFile file,
      String simpleName, Set<String> canonicalFqns) {
    boolean simplePresent = SourceMetadataScanner
        .annotationOccurrences(rawBlock, simpleName).stream()
        .anyMatch(occurrence -> SourceMetadataScanner
            .annotationType(occurrence.source()).equals(simpleName));
    if (!simplePresent) {
      return Verdict.NOT_WILDCARD_BOUND;
    }
    boolean canonicalOnDemand = canonicalFqns.stream()
        // Every registry FQN is dotted (the AnnotationSurfaceRegistry
        // invariant) — the substring idiom cannot throw.
        .map(fqn -> fqn.substring(0, fqn.lastIndexOf('.')))
        .anyMatch(SourceMetadataScanner.onDemandImportPackages(file)::contains);
    if (!canonicalOnDemand) {
      return Verdict.NOT_WILDCARD_BOUND;
    }
    return null;
  }

  /**
   * the raw occurrences of the simple name in the
   * block — the ghost guard's coverage count (the count
   * correspondence, r5092670701: EVERY occurrence whose simple name matches
   * counts, bare AND qualified, any qualifier — a live foreign
   * qualified occurrence consumes its own parsed annotation, so a
   * comment ghost beside it has no counterpart left).
   */
  private static int simpleOccurrenceCount(String block, String simpleName) {
    return (int) SourceMetadataScanner
        .annotationOccurrences(block, simpleName).stream()
        .filter(occurrence -> EscapeDecodedNamesakes.canonicalSimpleNameOf(
                SourceMetadataScanner.annotationType(occurrence.source()))
            .equals(simpleName))
        .count();
  }

  /**
   * The in-file namesake rung's and the single-type arm's tentative
   * verdict (NULL when neither fires — the wildcard-bound fall-through
   * to the abstention guard). Since #347 this is the post-walk
   * FALLBACK position of the ladder: the interleaved walk's per-level
   * member consult answers the chain-level member namesakes ahead of
   * the tp clauses, and the whole-chain member consult here
   * subsumes it on resolved chains (defense-in-depth) and remains
   * the only member sensor for the unresolved-owner paths (the
   * namesake rung still runs before the arm — JLS 6.4.1: same-CU
   * types and member types rank above a single-type import — the
   * arm must never mint PROVEN over a namesake site).
   */
  private static Verdict namesakeOrArmVerdict(
      Site site, TypeImportView view, String simpleName,
      Set<String> canonicalFqns, boolean sameTypeCollapse,
      boolean ambiguousOwner) {
    // The #351 item-20 / B9 surgical suppression (CodeRabbit round 1
    // on #369, comment 4996330679): over an AMBIGUOUS owner render (a
    // literal-$ collision) the MEMBER consult is render-keyed and
    // would read the WRONG declaration's members — skip ONLY it. The
    // in-file namesake rung (file-level) and the explicit-import arm
    // still run; the arm's PROVEN degrades through the caller's
    // clauseAbstained before the same-package rungs.
    if (view.topLevelNamesake()
        || (!ambiguousOwner
            && (site.headerScoped()
                ? SourceMetadataScanner.memberTypeShadowsImportForHeader(
                    site.file(), simpleName, site.owner())
                : SourceMetadataScanner.memberTypeShadowsImportFor(
                    site.file(), simpleName, site.owner())))) {
      return Verdict.SHADOWED;
    }
    // The arm (T-5, #320): PROVEN stays reachable ONLY through a
    // SCANNED single-type import — every PROVEN path on main is
    // byte-identical. A single EFFECTIVE entry (a TYPE-kind
    // single-static import, alone or through the same-type
    // collapse) answers SHADOWED unconditionally: javac binds the
    // MEMBER type (P-k1a), which a registry canonical never is —
    // even the pathological `package jakarta.ws; class rs` shape
    // (whose effective import string-equals the canonical FQN)
    // never mints a fabricated PROVEN.
    List<String> scanned = sameTypeCollapse
        ? List.<String>of() : view.importedTypes();
    List<String> effective = view.effectiveImports();
    if (scanned.size() == 1 && effective.isEmpty()) {
      // The single-type-import arm (a namesake-free site).
      return canonicalFqns.contains(scanned.get(0))
          ? Verdict.PROVEN_CANONICAL
          : Verdict.SHADOWED;
    }
    if (effective.size() == 1 && scanned.isEmpty()) {
      // The effective-import arm: never PROVEN over an effective
      // import.
      return Verdict.SHADOWED;
    }
    return null;
  }

  /**
   * The ladder's single-type-import view, the same-CU top-level
   * namesake flag, and the TYPE-kind single-static EFFECTIVE
   * imports (T-5, #320) — the PMD-forced extraction from
   * {@code adjudicateRaw} (behavior identical, the placement documented
   * per AGENTS). The scanned view is the ladder's OWN
   * whitespace-tolerant scan of the masked source (CodeRabbit round
   * 2 on PR #329: the shared legacy extractor's regex cannot span
   * spaces around dots, so {@code import other . Path;} is
   * invisible to it and a distinct duplicate beside a canonical
   * import escaped the duplicate abstention). The scan is anchored
   * on the single-type-import grammar: the SPACED static form
   * ({@code import static other.Path;}) never matches (the name
   * group cannot cross the space after the keyword — the static
   * scan is that form's only sensor); the KEYWORD-DOT form
   * ({@code import static.other.X;}) captures a {@code static.}-
   * prefixed pseudo-FQN and is excluded ({@code static} is a
   * keyword, never a package — the static scan classifies the
   * shape as malformed); a ONE-SEGMENT name ({@code import Path;},
   * an illegal type import) is excluded and falls to the
   * abstention guard. The legacy condition/profile probe keeps its
   * own view byte-identical.
   *
   * <p>The effective imports (a TYPE-kind single-static import's
   * {@code prefix + "." + simpleName}) are carried SEPARATELY from
   * the scanned list and NEVER merge string-wise (the PLAN-320
   * §2.2/§9c review folds): the list handed to this view is
   * identity-DEDUPED in {@code adjudicateRaw} (two spellings of
   * the ONE declaration are legal duplicates), the conflict
   * machinery there compares RESOLVED DECLARATION identities (the
   * identity-set collapse), and the ignored-self-import filter
   * below runs ONLY over the scanned list — an effective import
   * never enters it, so the pathological same-STRING shape keeps
   * the effective entry in the view and the namesake-conflict exit
   * fires (javac errors that CU — the fail-closed answer; a
   * string-equal filter-drop would have minted a false definite
   * SHADOWED).
   */
  private record TypeImportView(
      List<String> importedTypes, boolean topLevelNamesake,
      List<String> effectiveImports) {

    static TypeImportView of(
        SourceMetadataScannerState.SourceFile file, String simpleName,
        List<String> effectiveTypeImports) {
      List<String> importedTypes = singleTypeImportFqns(file, simpleName);
      boolean topLevelNamesake =
          RegistrationCallSiteTextualScanning.sameFileTopLevelNamesake(file, simpleName);
      if (topLevelNamesake) {
        // JLS 7.5.1 (CodeRabbit round 3 on PR #329): a single-type
        // import naming the SAME type as a top-level declaration of
        // the same simple name in this compilation unit is IGNORED
        // (redundant, not erroneous) — it leaves the SCANNED view,
        // and the namesake rung answers SHADOWED. An import of a
        // DIFFERENT type with the same simple name stays in the view
        // and the conflict check fires. The filter never touches the
        // effective list (the javadoc's string-identity receipt).
        String selfFqn = file.packageName().isBlank()
            ? simpleName : file.packageName() + "." + simpleName;
        List<String> withoutSelf = importedTypes.stream()
            .filter(fqn -> !fqn.equals(selfFqn)).toList();
        if (withoutSelf.size() != importedTypes.size()) {
          importedTypes = withoutSelf;
        }
      }
      return new TypeImportView(importedTypes, topLevelNamesake,
          effectiveTypeImports.stream().distinct().toList());
    }
  }

  /**
   * A single-type-shaped sentinel (non-static, non-star, MULTI-SEGMENT
   * slice): unresolvable on a compile-error unit. The one-segment shape
   * (`import Base;`) stays the registered blindness residual (cell 11).
   */
  static boolean singleTypeShapedSentinelPresent(
      SourceMetadataScannerState.SourceFile file) {
    List<PermitsAstIndex.ImportFact> facts =
        SourceMetadataScannerFileExtracts.importFacts(file);
    if (facts == null) {
      return false;
    }
    String source = file.source();
    return facts.stream().anyMatch(fact ->
        fact.errorSentinel() && !fact.staticImport()
            && !fact.onDemandShapedSentinel(source)
            && (sliceContainsDot(source, fact)
                || fact.foldedSentinel(source)));
  }

  /** True when the fact's source slice contains a segment dot. */
  private static boolean sliceContainsDot(
      String source, PermitsAstIndex.ImportFact fact) {
    if (fact.start() < 0 || fact.end() <= fact.start()
        || fact.end() > source.length()) {
      return false;
    }
    return source.substring((int) fact.start(), (int) fact.end())
        .indexOf('.') >= 0;
  }

  /** The facts arm of the prefix view: the folded spellings the
   *  regex cannot see, plus the folded-sentinel marker (the inline
   *  contract lives at the call site). */
  private static void addFactsArmStaticPrefixes(
      List<String> prefixes, List<PermitsAstIndex.ImportFact> facts,
      String source, String simpleName) {
    for (PermitsAstIndex.ImportFact fact : facts) {
      if (!fact.staticImport() || fact.onDemand()) {
        continue;
      }
      if (fact.errorSentinel()) {
        // The FOLDED sentinel retain: the escape folds to a keyword, the
        // name is emptied, BOTH arms are blind — the fixed marker
        // registers the unresolved-kind abstention (never a spelling).
        if (!fact.onDemandShapedSentinel(source)
            && (sliceContainsDot(source, fact)
                || fact.foldedSentinel(source))) {
          addDeduplicated(prefixes, SENTINEL_PREFIX_MARKER);
        }
        continue;
      }
      int dot = fact.qualifiedName().lastIndexOf('.');
      if (dot > 0
          && fact.qualifiedName().substring(dot + 1).equals(simpleName)) {
        addDeduplicated(prefixes, fact.qualifiedName().substring(0, dot));
      }
    }
  }

  /** The kind consult's sentinel marker: a single-static-shaped
   *  multi-segment sentinel names something unresolvable — the kind
   *  consult returns UNKNOWN ('<' is not an identifier). */
  private static final String SENTINEL_PREFIX_MARKER = "<sentinel>";

  /**
   * The WELL-FORMED single-static prefixes naming {@code simpleName}
   * (the kind gate's consult surface), as the facts ∪ textual union —
   * the inline contract below carries the two arms' division.
   */
  static List<String> wellFormedSingleStaticPrefixes(
      SourceMetadataScannerState.SourceFile file, String simpleName) {
    // Union view (facts ∪ textual, unconditional): the facts carry the
    // folded spellings; the textual arm is the MALFORMED-RETAIN arm —
    // a sentinel must stay in the view (the kind consult's UNKNOWN →
    // UNPROVABLE chain); dot < 0 both arms (the facts arm requires a
    // dot).
    List<String> prefixes = new ArrayList<>();
    List<PermitsAstIndex.ImportFact> facts =
        SourceMetadataScannerFileExtracts.importFacts(file);
    if (facts != null) {
      addFactsArmStaticPrefixes(prefixes, facts, file.source(), simpleName);
    }
    String masked =
        SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
    Matcher matcher = Pattern
        // REVIEW_320: every quantifier POSSESSIVE (the deep-dotted
        // stack-overflow probe; the TextLayer06 REVIEW_300_01
        // precedent) — the possessive failure is linear and the
        // whitespace-tolerant shapes still match.
        .compile("(?m)(?<![\\p{javaJavaIdentifierPart}])import(?![\\p{javaJavaIdentifierPart}])\\s+"
            + "(?<![\\p{javaJavaIdentifierPart}])static(?![\\p{javaJavaIdentifierPart}])\\s+"
            + "([\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*+(?:\\s*+\\.\\s*+[\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*+)*+)\\s*+;")
        .matcher(masked);
    while (matcher.find()) {
      // The IGNORABLE-CHARACTER normalization, matching javac's
      // OBSERVED behavior (the boundary-probe correction, probed
      // against a GUARANTEED-PRESENT package — `import
      // ja\u200Cva.util.List` and every other isIdentifierIgnorable
      // char resolve, exit 0; declarations drop identically: `class
      // ja\u200CaB` declares the name "jaaB", probed): javac DROPS the
      // whole ignorable class mid-token UNIFORMLY, so
      // normalizeAnnotationText's strip of \\s AND
      // \\p{javaIdentifierIgnorable} is javac-faithful for every
      // ignorable shape — no divergence class exists. HISTORY: the
      // original four-case battery claimed a mid-segment FORMAT
      // divergence (`jakart\u200Ca`, package-does-not-exist); that
      // probe was CONFOUNDED (jakarta absent from the probe
      // classpath — the error came from the missing package, not a
      // kept char; the k198 collide probe's other rows stood). A
      // SEGMENT-LEADING ignorable still never enters the capture
      // (the segment class requires identifier-Start) — that line
      // falls to the loose/unparsed guards and fails closed. The
      // capture sites OUTSIDE this normalization (the malformed
      // body scans, the loose matchers, JavacFrameworkQualifier
      // Families/TextLayer07's package capture) keep their raw
      // shapes — each decline-direction.
      String imported =
          SourceMetadataScannerState.normalizeAnnotationText(matcher.group(1));
      int dot = imported.lastIndexOf('.');
      if (dot < 0) {
        // The R18-5 one-segment malformed shape is the malformed
        // branch's, never a prefix.
        continue;
      }
      if (imported.substring(dot + 1).equals(simpleName)) {
        addDeduplicated(prefixes, imported.substring(0, dot));
      }
    }
    return prefixes;
  }

  /**
   * The MALFORMED single-static-import reasons (name-independent,
   * the R18-5 discipline: the grammar error types the WHOLE
   * compilation unit, whatever the imported name; deduplicated —
   * identical lines repeat no information): a ONE-SEGMENT
   * {@code import static Path;} and the KEYWORD-DOT form
   * {@code import static.other.X;} (static is a keyword, never a
   * package — ALWAYS malformed, before the final name is
   * considered, the reason detail carrying the captured dot-joined
   * remainder). The two invisibility shapes stay REGISTERED on the
   * parent #264 residual register (the PLAN-250 §10.3 whitespace
   * family): non-ASCII whitespace and the UNICODE-ESCAPE dot.
   */
  static List<String> malformedStaticImportReasons(
      SourceMetadataScannerState.SourceFile file) {
    String masked =
        SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
    List<String> reasons = new ArrayList<>();
    Matcher oneSegment = Pattern
        .compile("(?m)(?<![\\p{javaJavaIdentifierPart}])import(?![\\p{javaJavaIdentifierPart}])\\s+"
            + "(?<![\\p{javaJavaIdentifierPart}])static(?![\\p{javaJavaIdentifierPart}])\\s+"
            + "([\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*)\\s*;")
        .matcher(masked);
    while (oneSegment.find()) {
      addDeduplicated(reasons,
          "malformed_static_import:" + oneSegment.group(1));
    }
    Matcher keywordDot = Pattern
        .compile("(?m)(?<![\\p{javaJavaIdentifierPart}])import(?![\\p{javaJavaIdentifierPart}])\\s+"
            + "(?<![\\p{javaJavaIdentifierPart}])static(?![\\p{javaJavaIdentifierPart}])\\s*+\\.\\s*+"
            + "([\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*+(?:\\s*+\\.\\s*+[\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*+)*+)\\s*+;")
        .matcher(masked);
    while (keywordDot.find()) {
      addDeduplicated(reasons,
          "malformed_static_import:" + keywordDot.group(1).replaceAll("\\s+", ""));
    }
    return reasons;
  }

  /** Adds one reason unless an identical one is already collected. */
  private static void addDeduplicated(List<String> reasons, String reason) {
    if (!reasons.contains(reason)) {
      reasons.add(reason);
    }
  }

  /**
   * The malformed single-TYPE-import reasons (CodeRabbit round 4 on
   * PR #329): a ONE-SEGMENT {@code import X;} cannot name an
   * accessible type (the grammar requires a qualified name) — the
   * whole compilation unit is error-typed, whatever the name, so the
   * reasons are collected NAME-INDEPENDENTLY like the one-segment
   * static twin and DEDUPLICATED (identical lines repeat no
   * information). The degenerate {@code import static;} lands HERE
   * (the detail carries the keyword token) — neither static branch
   * can see a bare keyword, and the shape poisons either way. The
   * multi-segment captures are the ladder's type-import view's
   * business ({@link #singleTypeImportFqns}); the keyword-dot static
   * form carries a dot and never lands here (the static scan
   * classifies it).
   */
  static List<String> malformedSingleTypeImportReasons(
      SourceMetadataScannerState.SourceFile file) {
    String masked =
        SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
    List<String> reasons = new ArrayList<>();
    Matcher matcher = Pattern
        .compile("(?m)(?<![\\p{javaJavaIdentifierPart}])import(?![\\p{javaJavaIdentifierPart}])\\s+"
            + "([\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*)\\s*;")
        .matcher(masked);
    while (matcher.find()) {
      String reason = "malformed_single_type_import:" + matcher.group(1);
      // Deduplicated: identical malformed lines repeat no information
      // (the fresh-eyes round-4 receipt — the reason set is kind:detail).
      if (!reasons.contains(reason)) {
        reasons.add(reason);
      }
    }
    return reasons;
  }

  /**
   * The ladder's single-type-import view of one simple name, read from
   * the COMMENT-STRIPPED, LITERAL-MASKED source: every
   * {@code import P.N;} with N == simpleName, whitespace-tolerant
   * around every dot (the shared legacy extractor cannot span those
   * spaces — a distinct duplicate escaped the abstention through the
   * gap, CodeRabbit round 2 on PR #329). IDENTICAL re-imports collapse
   * (legal Java, JLS 7.5.1). The SPACED static form never matches (the
   * name group cannot cross the keyword's trailing space); the
   * KEYWORD-DOT form yields a {@code static.}-prefixed pseudo-FQN that
   * is excluded when the CAPTURED spelling carries the keyword raw
   * ({@code static} is a keyword, never a package — the static scan
   * classifies the shape; a FOLDED spelling, ignorable characters
   * inside the keyword, guards clean and stays a COMPETING entry
   * whose duplicate fires the abstention); a ONE-SEGMENT name (an
   * illegal type import) is excluded and the site falls to the
   * abstention guard. The unicode-escape dot is invisible here (the
   * registered unicode-escape-dot residual family).
   */
  static List<String> singleTypeImportFqns(
      SourceMetadataScannerState.SourceFile file, String simpleName) {
    // Facts-first: the facts carry the folded spellings (the §10.3
    // unicode-escape residual closes); static, on-demand, and
    // sentinels stay out. The regex stays the degradation lane,
    // byte-identical, but is KEYWORD-BLIND — a sentinel shape retains
    // as a competing FQN there; the sentinel abstentions carry that
    // class, never this list.
    List<PermitsAstIndex.ImportFact> facts =
        SourceMetadataScannerFileExtracts.importFacts(file);
    if (facts != null) {
      List<String> result = new ArrayList<>();
      for (PermitsAstIndex.ImportFact fact : facts) {
        if (!fact.staticImport() && !fact.onDemand() && !fact.errorSentinel()
            && fact.qualifiedName().endsWith("." + simpleName)) {
          result.add(fact.qualifiedName());
        }
      }
      return result.stream().distinct().toList();
    }
    String masked =
        SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
    List<String> result = new ArrayList<>();
    Matcher matcher = Pattern
        // REVIEW_320: every quantifier POSSESSIVE (the deep-dotted
        // stack-overflow probe; the TextLayer06 REVIEW_300_01
        // precedent).
        .compile("(?m)(?<![\\p{javaJavaIdentifierPart}])import(?![\\p{javaJavaIdentifierPart}])\\s+"
            + "([\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*+(?:\\s*+\\.\\s*+[\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*+)*+)\\s*+;")
        .matcher(masked);
    while (matcher.find()) {
      // 5068837812: the keyword guard reads the WHITESPACE-STRIPPED
      // RAW capture - the ignorable-character normalization runs
      // AFTER it, so a folded keyword spelling (stat+U+200C+ic)
      // stays a competing entry and keeps the duplicate-import
      // abstention armed.
      String spelled = matcher.group(1).replaceAll("\\s+", "");
      if (spelled.startsWith("static.")) {
        // static.-prefixed: the keyword-dot static form.
        continue;
      }
      // The IGNORABLE-CHARACTER normalization — the four-case
      // compile-battery receipt at the sibling capture above (no
      // mechanism claimed): stripping \\s AND
      // \\p{javaIdentifierIgnorable} matches javac's observable
      // bindings UNIFORMLY (the boundary-probe correction: every
      // ignorable char resolves mid-token against a present package,
      // exit 0 — the old mid-segment-FORMAT divergence line was a
      // confounded probe).
      String imported =
          SourceMetadataScannerState.normalizeAnnotationText(matcher.group(1));
      int dot = imported.lastIndexOf('.');
      if (dot <= 0) {
        // dot == -1: a one-segment (illegal) type import; dot == 0
        // cannot occur (the name group starts with an identifier).
        continue;
      }
      if (imported.substring(dot + 1).equals(simpleName)) {
        result.add(imported);
      }
    }
    return result.stream().distinct().toList();
  }

  // ------------------------------------------------------------------
  // Rung 2b — the type-parameter clause tri-state (T-4, #319), since
  // #347 interleaved per level with rung 2's member consult and
  // rung 4's inherited consult (PLAN-347 §2.1).
  // ------------------------------------------------------------------

  /**
   * The rung-2b tri-state for one scope: a definite NAMESAKE (a type
   * parameter named like the annotation — javac error-types the
   * site, the P-tp probe), a COLLECTED abstention (an unparseable
   * clause), or CLEAR. Since #347 the tri-state answers PER LEVEL
   * inside {@link #interleavedOwnerChain} — the whole-owner-chain-
   * before-rung-2 order of T-4 (the deliberate over-marker on the
   * legal co-presence shape) is closed: the class's own member type
   * shadows its own type parameter (P-co-presence: javac binds the
   * member), so member(i) outranks tp(i) at every level, while the
   * class type parameter still outranks the inherited member
   * (P-tparam-vs-inherited) and the method clause outranks them all
   * (JLS 6.3, the Pm probe).
   */
  private enum TypeParameterState { NAMESAKE, ABSTAIN, CLEAR }

  /**
   * The interleaved walk's outcome: a tp NAMESAKE at some level (the
   * ladder answers UNPROVABLE with the marker), a COLLECTED
   * abstention (degrades only the PROVEN exits), and/or a definite
   * member/inherited SHADOWED (the DEFINITE channel — flows to the
   * poison wrapper). AMBIGUOUS marks the null-chain edge (#351 item
   * 20 / B9): the owner render identifies MULTIPLE declarations —
   * the post-loop fallback member consult (render-keyed) must not
   * mint a wrong-declaration definite over the collision; every
   * other consult (the same-package rungs, the arm's import
   * machinery) is render-independent and still runs; inside the
   * arm call, ONLY the render-keyed member lookup is skipped
   * (CodeRabbit round 1 on #369: the explicit-import arm must stay
   * reachable so its PROVEN degrades before the same-package rungs).
   */
  private record InterleavedState(
      boolean namesake, boolean abstained, boolean shadowed,
      boolean ambiguous) {

    static final InterleavedState CONTINUE =
        new InterleavedState(false, false, false, false);
  }

  /**
   * The METHOD arm of rung 2b — the occurrence's own clause via the
   * {@link JavacTypeParameterClause} dispatch (blank parameter text
   * ⇒ the dedicated no-arg anchor, R7-7/R2-1). A null MethodInfo is
   * the EMPTY method arm (no clause consult, no abstention) — the
   * sentinel rule: a CLASS-HEADER site passes {@code method == null}
   * even though a MethodInfo is reachable (JLS 6.3 — a method's type
   * parameters span its body only, never a class header).
   */
  private static TypeParameterState methodClauseState(
      SourceMetadataScannerState.SourceFile file,
      String simpleName,
      SourceMetadataScannerState.MethodInfo method) {
    if (method == null) {
      return TypeParameterState.CLEAR;
    }
    String masked =
        SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
    JavacTypeParameterClause clause =
        JavacTypeParameterClause.parseNoArgument(masked, method,
            method.name());
    if (clause.names().contains(simpleName)) {
      return TypeParameterState.NAMESAKE;
    }
    return clause.abstain()
        ? TypeParameterState.ABSTAIN : TypeParameterState.CLEAR;
  }

  /**
   * The INTERLEAVED owner-chain walk (#347, PLAN-347 §2.1): each
   * containment level of the owner (GROUP F —
   * {@link WildcardBindingUniverse#declarationChain}, innermost
   * first) is consulted in the JLS 6.4.1 order
   * <ol>
   * <li>member(i) — {@code levelDeclaresMemberType}, the strictly
   *     level-scoped consult (header-keyed: the owner's own members
   *     are NOT in scope at its own header, JDK-4901280 — rung 2's
   *     legacy {@code headerScoped} key, passed independently of
   *     rung 4's per the PLAN-319 GROUP A ruling); a hit ⇒ definite
   *     SHADOWED, the walk STOPS (every weaker scope is outranked —
   *     P1/P4/P5);</li>
   * <li>tp(i) — the level's class type-parameter clause
   *     ({@link #classTypeParameterNames}; scope-blind at headers —
   *     the P-2b-scope receipt, deliberately unlike rung 2's header
   *     key): null ⇒ collect; a namesake ⇒ the walk's NAMESAKE
   *     (nothing weaker is consulted — P2/P3);</li>
   * <li>inherited(i) — {@link WildcardBindingUniverse
   *     .levelInheritedVerdict} (header-keyed by rung 4's own
   *     {@code inheritedHeaderScoped} key, level 0 skipped at a
   *     class-header occurrence): SHADOWED ⇒ definite, the walk
   *     STOPS; UNPROVABLE ⇒ collect.</li>
   * </ol>
   * A LOCAL-class level collects the abstention and skips ALL THREE
   * consults (its chain cannot be proven — the T-4 collect-and-
   * continue; the member consult is vacuous there under the K90
   * filter). Edges, identical to the T-4 composition: a blank owner
   * walks nothing; an AMBIGUOUS chain (null) collects; an EMPTY
   * chain (the unresolved-owner window) collects nothing — EXCEPT
   * the ANONYMOUS-OWNER marker (#351 item 17 / B6), which collects
   * the abstention unconditionally at the entry (the marker-keyed
   * chain either matches nothing — a fabricated arm PROVEN — or
   * matches UNRELATED anonymous bodies' levels — a fabricated
   * SHADOWED; both directions fail closed through the collect).
   */
  private static InterleavedState interleavedOwnerChain(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String owner,
      String simpleName,
      boolean headerScoped,
      boolean inheritedHeaderScoped) {
    if (owner == null || owner.isBlank()) {
      return InterleavedState.CONTINUE;
    }
    // The ANONYMOUS-OWNER window (#351 item 17 / B6): containment
    // through an anonymous-class body renders the
    // ANONYMOUS_OWNER marker — the marker-keyed chain either matches
    // nothing (a declaring-free body: the walk collected NO
    // abstention and the arm PROVEN'd a fabricated canonical binding
    // where javac binds the INHERITED member — the R351-17 receipt)
    // or matches types from UNRELATED anonymous bodies (a fabricated
    // SHADOWED over wrong-chain levels). Short-circuit: collect the
    // abstention, skip the walk — the bit flows through
    // chain.abstained() into clauseAbstained and degrades the arm's
    // PROVEN (the established safe-direction channel). RECEIPTED
    // over-abstention (registered on #264): a holder declaring no
    // member of the name binds the import in javac — the blanket
    // abstain over-declines that legal PROVEN; pinned by cell 49
    // arm 3.
    if (SourceMetadataScanner.isAnonymousOwner(owner)) {
      return new InterleavedState(false, true, false, false);
    }
    List<SourceMetadataScannerState.TypeInfo> chain =
        WildcardBindingUniverse.declarationChain(scanner, file, owner);
    if (chain == null) {
      // Ambiguous declaration (multiple matches — a literal-$ render
      // collision) — fail closed: the abstention collects AND the
      // AMBIGUOUS bit suppresses the post-loop fallback member
      // consult, whose render key would read the WRONG declaration's
      // members (the #351 item-20 / B9 polarity; the wrong-declaration
      // SHADOWED over the collision is a false DEFINITE).
      return new InterleavedState(false, true, false, true);
    }
    if (chain.isEmpty()) {
      // The unresolved-owner window (the registered #264 residual):
      // the fallback consult in namesakeOrArmVerdict stays the only
      // member sensor, exactly as on main.
      return InterleavedState.CONTINUE;
    }
    String masked =
        SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
    boolean abstained = false;
    for (int levelIndex = 0; levelIndex < chain.size(); levelIndex++) {
      SourceMetadataScannerState.TypeInfo levelType = chain.get(levelIndex);
      if (SourceMetadataScannerTextLayer13.isLocalType(file, levelType)) {
        // The local-class guard covers ALL THREE consults (the walk
        // it replaced carried it for rung 4; levelInheritedVerdict
        // itself has none — the loop must carry it).
        abstained = true;
        continue;
      }
      InterleavedState level = levelScopeState(
          scanner, file, masked, levelType, levelIndex, simpleName,
          headerScoped, inheritedHeaderScoped);
      if (level.namesake()) {
        return new InterleavedState(true, false, false, false);
      }
      if (level.shadowed()) {
        // Definite beats abstention: the member/inherited SHADOWED
        // stands over any flag collected so far (only PROVEN
        // degrades), and every weaker scope is outranked — stop.
        return new InterleavedState(false, abstained, true, false);
      }
      abstained |= level.abstained();
    }
    return new InterleavedState(false, abstained, false, false);
  }

  /**
   * ONE level's interleaved consult (the JLS 6.4.1 order — the
   * PMD-forced extraction from {@link #interleavedOwnerChain},
   * behavior identical, the placement documented per AGENTS):
   * member(i) first (the strictly level-scoped consult,
   * header-keyed — the owner's own members are NOT in scope at its
   * own header, JDK-4901280), then tp(i) (the class clause,
   * scope-blind at headers — the P-2b-scope receipt), then
   * inherited(i) (the level's single-level inherited-member
   * verdict, header-keyed by rung 4's own key). A hit returns the
   * definite SHADOWED bit; the tp namesake returns the NAMESAKE bit;
   * everything else collects into the abstained bit.
   */
  private static InterleavedState levelScopeState(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String masked,
      SourceMetadataScannerState.TypeInfo levelType,
      int levelIndex,
      String simpleName,
      boolean headerScoped,
      boolean inheritedHeaderScoped) {
    String level = SourceMetadataScanner.typeContaining(
        file, levelType.start());
    if (!(headerScoped && levelIndex == 0)
        && SourceMetadataScannerTextLayer12
            .levelDeclaresMemberType(file, level, simpleName)) {
      return new InterleavedState(false, false, true, false);
    }
    Set<String> names = classTypeParameterNames(file, masked, level);
    if (names == null) {
      return new InterleavedState(false, true, false, false);
    }
    if (names.contains(simpleName)) {
      return new InterleavedState(true, false, false, false);
    }
    if (inheritedHeaderScoped && levelIndex == 0) {
      return InterleavedState.CONTINUE;
    }
    Verdict inherited = WildcardBindingUniverse.levelInheritedVerdict(
        scanner, file, level, simpleName);
    if (inherited == Verdict.SHADOWED) {
      return new InterleavedState(false, false, true, false);
    }
    return new InterleavedState(
        false, inherited == Verdict.UNPROVABLE, false, false);
  }

  /**
   * The level's class-clause names via the shared balanced parser
   * ({@link JavacTypeParameterClause#typeClauseNames}), or NULL when
   * the clause cannot be parsed (the abstention). A level whose
   * declaration is not found in the file yields the EMPTY set — the
   * defense-in-depth behaviorally-empty third state, DISTINCT from
   * null and from a parsed empty clause, unreachable for declared
   * owners under containment (PLAN-319 §0/§2.2).
   */
  private static Set<String> classTypeParameterNames(
      SourceMetadataScannerState.SourceFile file,
      String masked,
      String level) {
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (SourceMetadataScanner.typeContaining(file, type.start())
          .equals(level)) {
        return JavacTypeParameterClause.typeClauseNames(masked, type);
      }
    }
    return Set.of();
  }

  private WildcardBindingResolution() {}
}
