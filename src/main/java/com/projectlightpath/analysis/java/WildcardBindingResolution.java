package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Issue #316 — the JLS 6.4.1 adjudication seam for a wildcard-bound
 * simple annotation spelling (T-1 of the #264 decomposition). The
 * rung ladder, probe receipts, and the reason-slot contract live in
 * PLAN-316/PLAN-321. Binding principles: over-decline is the safe
 * direction; a definite exit outranks an abstention; an entry-gate
 * poison degrades every definite exit; the reason slot resets at
 * every {@link #adjudicate} entry and is snapshotted into the
 * returned {@link Adjudication} — callers never read the field.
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
   * legacy scope key (#246-B); {@code inheritedHeaderScoped} is rung
   * 4's occurrence-site key (JDK-4901280); {@code method} is NULL at
   * every CLASS-HEADER site — the rung-2b method arm's sentinel
   * (a method's type parameters span its body only, JLS 6.3).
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
      // The health-gate REASON merge (T-2, GROUP D / CR-…954): health
      // reasons ride the ABSTAINING marker's evidence — fact-level,
      // never a scan-global diagnostic (#62 blast-radius rule). Runs
      // BEFORE the snapshot; rung reasons stay first, deduplicated.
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
    // collects the kind reason; TYPE yields an EFFECTIVE single-type
    // import carrying its resolved DECLARATION identity; NON_TYPE
    // collects nothing. Runs BEFORE the definite exits so the poison
    // reaches them all; malformed static branches keep their position
    // ahead of the single-type family.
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
    TypeImportView view =
        TypeImportView.of(file, simpleName, effectiveTypeImports);
    // The IDENTITY collapse (PLAN-320 §9c; probes P-k18/P-k27/P-k28):
    // imports identifying the SAME declaration are legal duplicates —
    // compare RESOLVED DECLARATION identities, never spellings or
    // counts (an identity-SET rule); a NULL resolution on either side
    // never collapses (fail-closed); DISTINCT identities conflict
    // below.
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
    // Rung 2b, the METHOD arm (T-4, #319): the occurrence method's
    // type parameters outrank every class scope (JLS 6.3). A NAMESAKE
    // ⇒ UNPROVABLE with the marker; an unparseable clause COLLECTS the
    // abstention (M-1: no clause ⇒ empty; failed parse ⇒ abstain).
    // The early UNPROVABLE returns here and at the chain NAMESAKE
    // bypass the poison wrapper — all UNPROVABLE, nothing to degrade.
    TypeParameterState methodClause =
        methodClauseState(file, simpleName, site.method());
    if (methodClause == TypeParameterState.NAMESAKE) {
      return Verdict.UNPROVABLE;
    }
    // The INTERLEAVED owner-chain walk (#347, PLAN-347 §2.1): each
    // containment level, innermost first, is consulted member(i) >
    // tp(i) > inherited(i) (JLS 6.4.1). A definite hit ⇒ SHADOWED
    // through the DEFINITE channel — the value flows to the END of the
    // ladder so the poison wrapper still sees it; collected
    // abstentions degrade ONLY the PROVEN exits.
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
      // Rung 2 and the single-type arm run only when the walk did not
      // answer — the whole-chain member consult here is the post-loop
      // FALLBACK (the only member sensor for unresolved-owner paths).
      // The AMBIGUOUS bit (#351 item 20 / B9) suppresses ONLY the
      // render-keyed member lookup inside the call, so the arm's
      // PROVEN degrades before the same-package rungs (4996330679).
      definite = namesakeOrArmVerdict(site, view, simpleName,
          canonicalFqns, sameTypeCollapse, chain.ambiguous());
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
      // #318): duplicates ABSTAIN first (R11-2 — uniqueness is a
      // COUNT); the CANONICAL declaration is not a shadow (P16); a
      // unique NON-canonical namesake is a definite SHADOWED gated on
      // universe health (M-2 — unhealthy ⇒ UNPROVABLE).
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
      // T-6 (#321): rung 6's REMAINING supplier consults — the
      // type-on-demand (`import p.Outer.*;`, JLS 7.5.2) and the
      // package-on-demand (`import other.*;`) arms with the
      // IDENTITY-BASED canonical exclusion (PLAN-321 §2.3). Same
      // guard position, same definite-outranks-supplier rule.
      scanner.wildcardEntryGateAbstentionReasons.addAll(
          WildcardBindingSuppliers.typeOnDemandSupplierReasons(
              scanner, file, simpleName));
      scanner.wildcardEntryGateAbstentionReasons.addAll(
          WildcardBindingSuppliers.packageOnDemandSupplierReasons(
              scanner, file, simpleName, canonicalFqns));
      // RUNG 8 — the PROVEN baseline (T-6, #321, PLAN-321 §2.4):
      // PROVEN only when the gate clears on EVERY degradation source —
      // the reason slot, clause/chain abstentions, the unresolved-owner
      // window, the block-local namesake sensor, and a HEALTHY
      // declared universe. GROUP D is untouched: import-based
      // definites and positive rung-5 hits exited above.
      boolean gateClear =
          scanner.wildcardEntryGateAbstentionReasons.isEmpty()
              && !clauseAbstained
              && chain.chainEstablished()
              && !WildcardBindingUniverse.blockLocalNamesakeShadows(
                  file, site.method(), simpleName)
              && WildcardBindingUniverse.declaredUniverseHealthy(
                  scanner);
      if (gateClear) {
        return Verdict.PROVEN_CANONICAL;
      }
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
   * The round-2 identity rules (PLAN-320 §9c): the IDENTITY-SET
   * collapse — every scanned resolution and every effective
   * declaration compared by RESOLVED identity; ONE distinct non-null
   * identity ⇒ collapse, any null ⇒ not (fail-closed). The conflict
   * check is declaration-based (P-k2a/P-k15/P-k16): both flavors
   * without the collapse, a distinct scanned duplicate, or two
   * DISTINCT effective identities ⇒ the illegal JLS 7.5.1-class
   * ambiguity.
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
   * The in-file namesake rung's and the single-type arm's tentative
   * verdict (NULL when neither fires). Since #347 this is the
   * post-walk FALLBACK; the namesake rung still runs before the arm —
   * JLS 6.4.1, same-CU types rank above a single-type import; the arm
   * must never mint PROVEN over a namesake site.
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
   * The ladder's single-type-import view, same-CU top-level namesake
   * flag, and TYPE-kind single-static EFFECTIVE imports (T-5, #320).
   * Scanned view: the ladder's OWN whitespace-tolerant scan (round 2
   * on PR #329 — the legacy extractor cannot span spaces around
   * dots); SPACED static / KEYWORD-DOT / ONE-SEGMENT shapes never
   * match (their own scanners own them). Effective imports are
   * carried SEPARATELY, identity-compared, never string-merged
   * (PLAN-320 §2.2/§9c — a string-equal drop would mint a false
   * definite).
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
   * (T-5, #320), from the COMMENT-STRIPPED, LITERAL-MASKED source:
   * every {@code import static P.N;} with N == simpleName and a DOT
   * present, whitespace-tolerant around every dot (identifier classes
   * keep {@code other.$Holder.Query} legal, P5). The one-segment,
   * keyword-dot, on-demand, and {@code staticx} shapes never match.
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
   * The MALFORMED single-static-import reasons (name-independent, the
   * R18-5 discipline — the grammar error types the WHOLE compilation
   * unit; deduplicated): a ONE-SEGMENT {@code import static Path;} and
   * the KEYWORD-DOT form {@code import static.other.X;}. The
   * non-ASCII-whitespace and unicode-escape-dot invisibility shapes
   * stay REGISTERED on the parent #264 (PLAN-250 §10.3 family).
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
    // The CodeRabbit round-9 R9-1 fold (thread 5003807124): the
    // ON-DEMAND tail `import static.other.*;` — the keywordDot body
    // plus a `\.\*` tail, capture whitespace-stripped and deduplicated
    // (the detail carries the `.*` suffix). The LEGAL
    // `import static other.Outer.*;` does NOT match.
    Matcher keywordWildcard = Pattern
        .compile("(?m)(?<![\\p{javaJavaIdentifierPart}])import(?![\\p{javaJavaIdentifierPart}])\\s+"
            + "(?<![\\p{javaJavaIdentifierPart}])static(?![\\p{javaJavaIdentifierPart}])\\s*+\\.\\s*+"
            + "([\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*+(?:\\s*+\\.\\s*+[\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*+)*+)"
            + "\\s*+\\.\\s*+\\*\\s*+;")
        .matcher(masked);
    while (keywordWildcard.find()) {
      addDeduplicated(reasons,
          "malformed_static_import:"
              + keywordWildcard.group(1).replaceAll("\\s+", "") + ".*");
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
   * The malformed single-TYPE-import reasons (round 4 on PR #329): a
   * ONE-SEGMENT {@code import X;} cannot name an accessible type — the
   * whole CU is error-typed, collected NAME-INDEPENDENTLY and
   * DEDUPLICATED like the static twin. The degenerate
   * {@code import static;} lands HERE; the keyword-dot static form
   * never does (the static scan classifies it).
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
   * The ladder's single-type-import view of one simple name, from the
   * COMMENT-STRIPPED, LITERAL-MASKED source: every
   * {@code import P.N;} with N == simpleName, whitespace-tolerant
   * around every dot (round 2 on PR #329); IDENTICAL re-imports
   * collapse (JLS 7.5.1). The SPACED static, KEYWORD-DOT, and
   * ONE-SEGMENT shapes never match (their own scanners own them).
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

  /**
   * The ladder's TYPE-IMPORT-ON-DEMAND package view (T-6, #321), from
   * the COMMENT-STRIPPED, LITERAL-MASKED source: every
   * {@code import P.*;} with the WHOLE dotted package captured
   * verbatim (a literal {@code $} inside a segment is preserved),
   * whitespace-tolerant, every quantifier POSSESSIVE (REVIEW_320).
   * The KEYWORD-DOT form matches and each consumer filters the
   * pseudo-FQN; a ONE-SEGMENT package IS legal and captured. The
   * LEGACY extractor keeps its own view for its own lanes (the
   * receipted divergence, PLAN-321 §2.1); the ladder consumes ONLY
   * this view. Deduplicated.
   */
  static List<String> onDemandImportedPackages(
      SourceMetadataScannerState.SourceFile file) {
    String masked =
        SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
    List<String> packages = new ArrayList<>();
    Matcher matcher = Pattern
        .compile("(?m)(?<![\\p{javaJavaIdentifierPart}])import(?![\\p{javaJavaIdentifierPart}])\\s+"
            + "([\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*+(?:\\s*+\\.\\s*+[\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*+)*+)\\s*+\\.\\s*+\\*\\s*+;")
        .matcher(masked);
    while (matcher.find()) {
      addDeduplicated(packages,
          matcher.group(1).replaceAll("\\s+", ""));
    }
    return packages;
  }

  // ------------------------------------------------------------------
  // Rung 2b — the type-parameter clause tri-state (T-4, #319), since
  // #347 interleaved per level with rung 2's member consult and
  // rung 4's inherited consult (PLAN-347 §2.1).
  // ------------------------------------------------------------------

  /**
   * The rung-2b tri-state for one scope: a definite NAMESAKE (javac
   * error-types the site), a COLLECTED abstention (an unparseable
   * clause), or CLEAR. Since #347 it answers PER LEVEL inside
   * {@link #interleavedOwnerChain}: member(i) outranks tp(i)
   * (P-co-presence), the class parameter outranks the inherited member
   * (P-tparam-vs-inherited), and the method clause outranks them all
   * (JLS 6.3, the Pm probe).
   */
  private enum TypeParameterState { NAMESAKE, ABSTAIN, CLEAR }

  /**
   * The interleaved walk's outcome: a tp NAMESAKE (the ladder answers
   * UNPROVABLE with the marker), a COLLECTED abstention (degrades only
   * the PROVEN exits), and/or a definite member/inherited SHADOWED
   * (the DEFINITE channel — flows to the poison wrapper).
   * {@code chainEstablished} false blocks rung 8's PROVEN (the scopes
   * were never walked; N5/R3-2). AMBIGUOUS marks the null-chain
   * literal-$ collision (#351 item 20 / B9): only the render-keyed
   * member consult is skipped inside the arm.
   */
  private record InterleavedState(
      boolean namesake, boolean abstained, boolean shadowed,
      boolean chainEstablished, boolean ambiguous) {

    static final InterleavedState CONTINUE =
        new InterleavedState(false, false, false, true, false);

    static final InterleavedState NO_CHAIN =
        new InterleavedState(false, false, false, false, false);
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
   * containment level (innermost first, GROUP F —
   * {@link WildcardBindingUniverse#declarationChain}) is consulted in
   * the JLS 6.4.1 order member(i) &gt; tp(i) &gt; inherited(i); a
   * definite hit STOPS the walk (weaker scopes are outranked). A
   * LOCAL-class level collects the abstention and skips all three
   * consults. A blank owner walks nothing; an AMBIGUOUS chain (null)
   * collects; an EMPTY chain collects nothing EXCEPT the
   * ANONYMOUS-OWNER marker (#351 item 17 / B6), collected
   * unconditionally at the entry (both wrong-chain directions fail
   * closed).
   */
  private static InterleavedState interleavedOwnerChain(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String owner,
      String simpleName,
      boolean headerScoped,
      boolean inheritedHeaderScoped) {
    if (owner == null || owner.isBlank()) {
      // The blank-owner window (the R3-2 arm): the walk established
      // NO chain — rung 8's gate consults the flag (all other rungs
      // keep the CONTINUE behavior; only the PROVEN baseline is
      // blocked).
      return InterleavedState.NO_CHAIN;
    }
    // The ANONYMOUS-OWNER window (#351 item 17 / B6): containment
    // through an anonymous-class body must not mint a fabricated
    // PROVEN or a wrong-chain SHADOWED — short-circuit: collect the
    // abstention, skip the walk (the degrade channel). RECEIPTED
    // over-abstention, registered on #264; pinned by cell 49 arm 3.
    if (SourceMetadataScanner.isAnonymousOwner(owner)) {
      // The 5-arg merge (T-6 × #369): chainEstablished=TRUE preserves
      // main's semantics — the abstained bit is the degrade channel
      // for this shape; the rung-8 gate's flag stays out of it.
      return new InterleavedState(false, true, false, true, false);
    }
    List<SourceMetadataScannerState.TypeInfo> chain =
        WildcardBindingUniverse.declarationChain(scanner, file, owner);
    if (chain == null) {
      // Ambiguous declaration (multiple matches — a literal-$ render
      // collision) — fail closed: the abstention collects AND the
      // AMBIGUOUS bit suppresses the post-loop fallback member
      // consult, whose render key would read the WRONG declaration's
      // members (the #351 item-20 / B9 polarity; the wrong-declaration
      // SHADOWED over the collision is a false DEFINITE); the
      // chainEstablished bit rides TRUE (T-6, #321 — the merge of
      // main's #369 with the rung-8 gate).
      return new InterleavedState(false, true, false, true, true);
    }
    if (chain.isEmpty()) {
      // The unresolved-owner window (the registered #264 residual):
      // the fallback consult in namesakeOrArmVerdict stays the only
      // member sensor, exactly as on main — but the rung-8 PROVEN
      // baseline is blocked (the scopes were never walked; the
      // N5/R3-2 fold).
      return InterleavedState.NO_CHAIN;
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
        return new InterleavedState(true, false, false, true, false);
      }
      if (level.shadowed()) {
        // Definite beats abstention: the member/inherited SHADOWED
        // stands over any flag collected so far (only PROVEN
        // degrades), and every weaker scope is outranked — stop.
        return new InterleavedState(false, abstained, true, true, false);
      }
      abstained |= level.abstained();
    }
    return new InterleavedState(false, abstained, false, true, false);
  }

  /**
   * ONE level's interleaved consult (the JLS 6.4.1 order — the
   * PMD-forced extraction, behavior identical): member(i) first
   * (header-keyed), then tp(i) (scope-blind at headers — the
   * P-2b-scope receipt), then inherited(i) (header-keyed by rung 4's
   * own key). A hit returns the definite SHADOWED bit; the tp
   * namesake returns the NAMESAKE bit; everything else collects.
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
            .levelDeclaresMemberType(file, level,
                levelType.start(), simpleName)) {
      return new InterleavedState(false, false, true, true, false);
    }
    Set<String> names = classTypeParameterNames(file, masked, level);
    if (names == null) {
      return new InterleavedState(false, true, false, true, false);
    }
    if (names.contains(simpleName)) {
      return new InterleavedState(true, false, false, true, false);
    }
    if (inheritedHeaderScoped && levelIndex == 0) {
      return InterleavedState.CONTINUE;
    }
    Verdict inherited = WildcardBindingUniverse.levelInheritedVerdict(
        scanner, file, level, simpleName);
    if (inherited == Verdict.SHADOWED) {
      return new InterleavedState(false, false, true, true, false);
    }
    return new InterleavedState(
        false, inherited == Verdict.UNPROVABLE, false, true, false);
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
