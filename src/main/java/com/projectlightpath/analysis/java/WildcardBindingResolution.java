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
 *     javac-probed PROBE-M/P-tp): an in-scope TYPE PARAMETER named
 *     like the annotation — the occurrence's own method's clause
 *     (method-block occurrences only, JLS 6.3) or any owner-chain
 *     level's class clause (in scope at class headers too, the
 *     P-2b-scope receipt) — makes the site javac-error-typed ⇒
 *     UNPROVABLE with the marker, never the arm's PROVEN and never a
 *     member shadow. The clause parses through the shared
 *     {@link JavacTypeParameterClause} (declarator-anchored,
 *     balanced, fail-closed — the no-arg anchor for blank parameter
 *     text) LAZILY, only after the entry gate confirms the
 *     wildcard-bound shape; an unparseable clause at ANY scope
 *     COLLECTS an abstention (a local-class chain level likewise)
 *     that degrades ONLY the PROVEN exits (the M-1 sentinel
 *     mapping: no clause ⇒ empty; failed parse ⇒ abstain);</li>
 * <li>the in-file namesake rung (already implemented on main, hoisted
 *     above the single-type arm per JLS 6.4.1: same-CU types and
 *     member types rank above a single-type import): a same-CU
 *     top-level or scope-aware member namesake ⇒ SHADOWED (the
 *     binding is the namesake, provably not canonical);</li>
 * <li>rung 4 — the ENCLOSING-CHAIN inherited-member walk (T-4,
 *     #319): each containment level's single-level superclass is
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
    // import of a type ranks with a single-type import); NON_TYPE
    // collects nothing (a field/method/empty import never displaces
    // a type — the PLAN-316 receipt-3 interim cost removed). Runs
    // BEFORE the definite exits so the poison can reach them all;
    // the malformed static branches (name-independent, the R18-5
    // discipline) keep the static family's position ahead of the
    // single-type family.
    List<String> effectiveTypeImports = new ArrayList<>();
    for (String prefix
        : wellFormedSingleStaticPrefixes(file, simpleName)) {
      WildcardBindingSuppliers.StaticImportKind kind =
          WildcardBindingSuppliers.singleStaticImportKind(
              scanner, file, prefix, simpleName);
      if (kind == WildcardBindingSuppliers.StaticImportKind.UNKNOWN) {
        addDeduplicated(scanner.wildcardEntryGateAbstentionReasons,
            "static_import_kind_unresolved:" + prefix);
      } else if (kind == WildcardBindingSuppliers.StaticImportKind.TYPE) {
        addDeduplicated(effectiveTypeImports, prefix + "." + simpleName);
      }
    }
    scanner.wildcardEntryGateAbstentionReasons
        .addAll(malformedStaticImportReasons(file));
    scanner.wildcardEntryGateAbstentionReasons
        .addAll(malformedSingleTypeImportReasons(file));
    TypeImportView view =
        TypeImportView.of(file, simpleName, effectiveTypeImports);
    // The SAME-TYPE collapse (round-2 review, finding 1; probe
    // P-k18): a scanned single-type import and an effective import
    // that are the SAME string AND resolve through the dotted-form
    // consult to a UNIQUE declaration name the SAME member type
    // twice — legal Java, javac exit 0: the pair collapses into one
    // EFFECTIVE entry (the arm answers SHADOWED, never PROVEN). An
    // ambiguous or unresolvable same-string pair (P-k16) does NOT
    // collapse — the conflict fires fail-closed below.
    boolean sameTypeCollapse = view.importedTypes().size() == 1
        && view.effectiveImports().size() == 1
        && view.importedTypes().get(0).equals(
            view.effectiveImports().get(0))
        && WildcardBindingUniverse.resolveDotted(
            scanner, view.effectiveImports().get(0)) != null;
    // The conflict check is STRING-INDEPENDENT with the
    // resolution-based same-type exception (javac's own rule is
    // simple-name-based, P-k2a/P-k15/P-k16): both flavors present
    // without the collapse, a distinct duplicate in either flavor,
    // or two distinct effective entries ⇒ the illegal JLS 7.5.1-class
    // ambiguity. The reason is collected BEFORE the namesake rung
    // (a namesake site never hides the duplicate).
    boolean conflict = !sameTypeCollapse
        && ((!view.importedTypes().isEmpty()
                && !view.effectiveImports().isEmpty())
            || view.importedTypes().size() > 1
            || view.effectiveImports().size() > 1);
    if (conflict) {
      scanner.wildcardEntryGateAbstentionReasons
          .add("duplicate_single_type_import:" + simpleName);
    }
    if (view.topLevelNamesake()
        && (!view.importedTypes().isEmpty()
            || !view.effectiveImports().isEmpty())) {
      // JLS 7.5.1 (single-type) and the P-k3 receipt (static-type):
      // the import line is a compile error against the same-CU
      // top-level namesake — the site is error-typed.
      scanner.wildcardEntryGateAbstentionReasons
          .add("single_type_import_namesake_conflict:" + simpleName);
      return Verdict.UNPROVABLE;
    }
    Verdict definite;
    // Rung 2b — the type-parameter clause tri-state (T-4, #319): an
    // in-scope TYPE PARAMETER named like the annotation makes the
    // site javac-error-typed (a type variable is not an annotation
    // type — the P-tp probe receipt) ⇒ UNPROVABLE with the marker,
    // never the arm's PROVEN and never a member shadow. The
    // ABSTENTION collects into the flag below that degrades ONLY
    // the PROVEN exits (the M-1 sentinel mapping: no clause ⇒
    // empty; failed parse ⇒ abstain — never conflated). The 2b
    // NAMESAKE early-return and the arm-degrade exit are the only
    // new returns that bypass the poison wrapper (both UNPROVABLE —
    // nothing to degrade; the same class as the existing conflict
    // exit).
    TypeParameterState typeParameter =
        typeParameterState(scanner, file, site.owner(), simpleName,
            site.method());
    if (typeParameter == TypeParameterState.NAMESAKE) {
      return Verdict.UNPROVABLE;
    }
    // Rung 4 — the enclosing-chain inherited-member walk (T-4,
    // #319): a PROVEN member ⇒ the DEFINITE channel — `definite` is
    // set here, the arm/rung-3/rung-5 blocks below are skipped (the
    // inherited member outranks the import; definite beats
    // abstention, the 4-before-4b order), and the value flows to the
    // END of the ladder so the entry-gate poison wrapper still sees
    // it (cell 23's pin); a collected abstention joins the
    // PROVEN-degrade flag (an unenumerable competitor set can never
    // prove the wildcard).
    Verdict inherited = WildcardBindingUniverse.inheritedMemberAdjudication(
        scanner, file, site.owner(), simpleName,
        site.inheritedHeaderScoped());
    boolean clauseAbstained = typeParameter == TypeParameterState.ABSTAIN
        || inherited == Verdict.UNPROVABLE;
    if (inherited != Verdict.SHADOWED) {
      // Rungs 2 and the arm run only when rung 4 did not answer.
      definite = namesakeOrArmVerdict(site, view, simpleName,
          canonicalFqns, sameTypeCollapse);
      if (definite == Verdict.PROVEN_CANONICAL && clauseAbstained) {
        // The arm's PROVEN degraded by an unestablishable clause
        // scope (2b) or an unenumerable inherited set (rung 4): the
        // wildcard binding cannot be proven over the competitor
        // window — the safe direction per AGENTS.
        return Verdict.UNPROVABLE;
      }
    } else {
      definite = Verdict.SHADOWED;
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
   * The in-file namesake rung's and the single-type arm's tentative
   * verdict (NULL when neither fires — the wildcard-bound fall-through
   * to the abstention guard). The namesake rung runs first (JLS 6.4.1:
   * same-CU types and member types rank above a single-type import —
   * the arm must never mint PROVEN over a namesake site).
   */
  private static Verdict namesakeOrArmVerdict(
      Site site, TypeImportView view, String simpleName,
      Set<String> canonicalFqns, boolean sameTypeCollapse) {
    if (view.topLevelNamesake()
        || (site.headerScoped()
            ? SourceMetadataScanner.memberTypeShadowsImportForHeader(
                site.file(), simpleName, site.owner())
            : SourceMetadataScanner.memberTypeShadowsImportFor(
                site.file(), simpleName, site.owner()))) {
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
   * §2.2 review folds): the conflict machinery in
   * {@code adjudicateRaw} is string-independent with the
   * resolution-based same-type exception; the ignored-self-import
   * filter below runs ONLY over the scanned list — an effective
   * import never enters it, so the pathological same-STRING shape
   * keeps the effective entry in the view and the
   * namesake-conflict exit fires (javac errors that CU — the
   * fail-closed answer; a string-equal filter-drop would have
   * minted a false definite SHADOWED).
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
   * The WELL-FORMED single-static prefixes naming {@code simpleName}
   * (T-5, #320: the kind gate's consult surface), read from the
   * COMMENT-STRIPPED, LITERAL-MASKED source: every
   * {@code import static P.N;} with N == simpleName and a DOT
   * present, whitespace-tolerant around every dot (the identifier
   * classes keep {@code other.$Holder.Query} legal — P5), the
   * captured prefix whitespace-stripped. The one-segment shape
   * never reaches this scan (the malformed branch owns it); the
   * keyword-dot form never matches (a dot follows the keyword, the
   * name group cannot start); {@code import static P.*;} never
   * matches (the identifier classes cannot capture the on-demand
   * form — the supplier consult's own scan owns it); {@code
   * import staticx.y.Path;} never matches (the keyword boundary).
   */
  static List<String> wellFormedSingleStaticPrefixes(
      SourceMetadataScannerState.SourceFile file, String simpleName) {
    String masked =
        SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
    List<String> prefixes = new ArrayList<>();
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
      String imported = matcher.group(1).replaceAll("\\s+", "");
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
   * is excluded ({@code static} is a keyword, never a package — the
   * static scan classifies the shape); a ONE-SEGMENT name (an illegal
   * type import) is excluded and the site falls to the abstention
   * guard. The unicode-escape dot is invisible here (the registered
   * PLAN-250 §10.3 residual family).
   */
  static List<String> singleTypeImportFqns(
      SourceMetadataScannerState.SourceFile file, String simpleName) {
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
      String imported = matcher.group(1).replaceAll("\\s+", "");
      int dot = imported.lastIndexOf('.');
      if (dot <= 0 || imported.startsWith("static.")) {
        // dot == -1: a one-segment (illegal) type import; dot == 0
        // cannot occur (the name group starts with an identifier).
        // static.-prefixed: the keyword-dot static form.
        continue;
      }
      if (imported.substring(dot + 1).equals(simpleName)) {
        result.add(imported);
      }
    }
    return result.stream().distinct().toList();
  }

  // ------------------------------------------------------------------
  // Rung 2b — the type-parameter clause tri-state (T-4, #319).
  // ------------------------------------------------------------------

  /**
   * The rung-2b tri-state over the occurrence's scopes: a definite
   * NAMESAKE (a type parameter of the occurrence's own method —
   * method-block occurrences only, JLS 6.3: a method's type
   * parameters span its body — or of any owner-chain level; javac
   * error-types the annotation site, the P-tp probe), a COLLECTED
   * abstention (an unparseable clause at any scope, a local-class
   * chain level — the walk continues, an outer definite still
   * wins), or CLEAR.
   *
   * <p>The co-presence boundary (P-co-presence, registered on parent
   * #264): the class's own body-declared member type shadows its own
   * type parameter (javac binds the member), but the
   * 2b-before-rung-2 order answers the type parameter first — the
   * deliberate reference-faithful over-marker (both verdicts
   * decline; the per-level interleaving is the registered residual).
   * The class type parameter DOES outrank the inherited member
   * (P-tparam-vs-inherited), so 2b-before-rung-4 is javac-correct.
   */
  private enum TypeParameterState { NAMESAKE, ABSTAIN, CLEAR }

  /**
   * The tri-state for one occurrence site: the method arm (the
   * occurrence's own clause via the {@link JavacTypeParameterClause}
   * dispatch — blank parameter text ⇒ the dedicated no-arg anchor,
   * R7-7/R2-1) then the owner-chain arm (each containment level's
   * class clause; a class's type parameter IS in scope at its own
   * class header — the P-2b-scope receipt, deliberately unlike
   * rung 4's JDK-4901280 skip).
   */
  private static TypeParameterState typeParameterState(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String owner,
      String simpleName,
      SourceMetadataScannerState.MethodInfo method) {
    // R2-2: abstentions are COLLECTED across the method clause AND
    // every owner level (a definite NAMESAKE at any scope wins
    // immediately — javac error-typed; the collected abstention
    // degrades only when no scope proves the name).
    boolean abstained = false;
    if (method != null) {
      String masked =
          SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
      JavacTypeParameterClause clause =
          JavacTypeParameterClause.parseNoArgument(masked, method,
              method.name());
      if (clause.names().contains(simpleName)) {
        return TypeParameterState.NAMESAKE;
      }
      abstained = clause.abstain();
    }
    if (owner == null || owner.isBlank()) {
      return abstained ? TypeParameterState.ABSTAIN : TypeParameterState.CLEAR;
    }
    return ownerChainState(scanner, file, owner, simpleName, abstained);
  }

  /**
   * The owner-chain arm of rung 2b: each level's class clause is
   * parsed through the shared balanced parser; an unparseable level
   * COLLECTS the abstention and the walk continues (an outer level's
   * definite namesake still wins); a namesake at any level returns
   * NAMESAKE immediately. GROUP F: the levels come from DECLARATION
   * CONTAINMENT (a {@code $}-name split would borrow a same-CU
   * sibling's clauses for a top-level type literally named
   * {@code Usage$Nested}); a local-class level COLLECTS the
   * abstention likewise.
   */
  private static TypeParameterState ownerChainState(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String owner,
      String simpleName,
      boolean abstained) {
    List<SourceMetadataScannerState.TypeInfo> chain =
        WildcardBindingUniverse.declarationChain(scanner, file, owner);
    if (chain == null) {
      return TypeParameterState.ABSTAIN;
    }
    String masked =
        SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
    for (SourceMetadataScannerState.TypeInfo levelType : chain) {
      if (SourceMetadataScannerTextLayer13.isLocalType(file, levelType)) {
        abstained = true;
        continue;
      }
      Set<String> names = classTypeParameterNames(file, masked,
          scanner.typeContaining(file, levelType.start()));
      if (names == null) {
        abstained = true;
      } else if (names.contains(simpleName)) {
        return TypeParameterState.NAMESAKE;
      }
    }
    return abstained ? TypeParameterState.ABSTAIN : TypeParameterState.CLEAR;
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
