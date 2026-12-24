package com.projectlightpath.analysis.java;

  /**
 * The mint arbiter's SAME-COMPILATION-UNIT resolution family,
 * extracted from {@link MintArbitrationInterfaces} as a PMD-forced
 * placement change (PR #370 round-15 gates: the GodClass metric's
 * WMC threshold; behavior identical, receipted in the commit message
 * per the AGENTS placement rule — the MintArbitrationClauseParsing/
 * Holders/ImportGuards/Interfaces/Suppliers precedents).
 *
 * <p>The family resolves a clause spelling against the holder's OWN
 * compilation unit: the TOP-LEVEL type of a simple spelling (round 7,
 * thread 5009133079), and the NESTED type of a dotted spelling with
 * the holder's LEXICAL SCOPE consulted first (round 14 thread
 * 5026446853, round 15 thread 5027411556, k412/k422).
 */
final class MintArbitrationSameUnit {

  private MintArbitrationSameUnit() {}

  /**
   * The holder's OWN compilation unit's TOP-LEVEL type of the given
   * simple spelling (CodeRabbit round 7, thread 5009133079): any
   * position in the file — the SECONDARY top-level interface the
   * delegated resolver's primary-name arms cannot see. Top-level is
   * {@code enclosingType == null}; the returned identity is the
   * {@code typeContaining} RENDERING, not the spelling arithmetic
   * (round 17, thread 5039303692): in a COMPACT unit the implicit
   * class owns every member, so a member interface passes the
   * top-level test (the implicit class has no TypeInfo — the k410
   * mechanism) while rendering {@code <File>$<Member>} — the former
   * {@code packageName + "." + spelling} fabricated an identity the
   * member check could never match, so the foreign member annotation
   * never vetoed (a false ADMIT on javaRelease=25 input). The
   * rendering is byte-identical to the arithmetic for ordinary units.
   * REACHABILITY receipt (k433, probed): the e2e mint does not
   * process compact-unit member-class fields today (the #165 gap),
   * so the fabricated identity's consumer is the CONSULT seam
   * (k433 pins it directly, the k410 precedent) — the fix is
   * correct for any future mint-level consumer regardless.
   * CLOSED (GREEN_04, S2b Phase D): the DOTTED lookup
   * ({@code implements Outer.Markers} where {@code Outer} is an
   * implicit-class member) is legal Java that fell through every
   * arm of {@link #sameCompilationUnitNestedName} — the implicit
   * branch records EMPTY joins (P16: the implicit name is not
   * source-referenceable), so the root {@code $} never converts and
   * the walk's holder level has no declaration entry. The
   * mirror-primary scope consult ({@link JavacScopeConsult}, wired
   * ahead of the walk) now resolves it natively —
   * {@code Compact$Outer$Markers} at the holder position, pinned d1;
   * the walk's empty-joins arm remains as the DEGRADATION layer
   * (flag-off and mirror-unavailable deployments), receipted here,
   * not extended.
   */
  static java.util.Optional<String> sameCompilationUnitTopLevelName(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile holderFile, String spelling) {
    if (spelling.indexOf('.') >= 0) {
      // A qualified spelling targets another compilation unit.
      return java.util.Optional.empty();
    }
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(holderFile)) {
      if (spelling.equals(type.name())
          && SourceMetadataScanner.enclosingType(holderFile, type) == null) {
        return java.util.Optional.of(
            scanner.typeContaining(holderFile, type.start()));
      }
    }
    return java.util.Optional.empty();
  }

  /**
   * CodeRabbit round 14 (thread 5026446853): the holder's OWN
   * compilation unit's NESTED type named by a DOTTED spelling
   * ({@code Outer.Markers}) — the gap: the top-level helper above
   * rejects dotted spellings, and the delegated resolver raw-returns
   * lowercase-initial dotted spellings only, so an uppercase-initial
   * same-unit dotted spelling fell through every arm and the
   * owner-side consult SKIPPED, admitting a binding Java cannot
   * make. Resolution: each declaration's {@code typeContaining}
   * rendering, minus the file's package prefix (only when
   * non-blank), JOIN-NORMALIZED ({@code typeContainingJoins} — only
   * the true nesting-join {@code $} positions convert, so a
   * literal-{@code $} simple name never cross-wires), is compared
   * against the spelling; a match returns the RAW rendering, which
   * feeds the same member check the top-level path uses (single-level
   * IMMEDIATE ownership — deeper member chains are the house
   * residual). Consulted at the same precedence point as the
   * top-level helper (JLS 6.4.1: same-CU types beat imports).
   * DEGRADATION LAYER (S2b Phase B, #354 — the compiled-state consult
   * LANDED): the arbiter consults the mirror's per-file compiled-state
   * verdict before its import conjuncts; the SAME-CU ARMS at the
   * consult site ({@code sameCompilationUnitTopLevelName} above, the
   * enclosing-scope lookup) are ALWAYS-RUN shadowing conjuncts
   * (never skipped on a clean file). THIS WALK IS NOT: Phase D LANDED
   * (GREEN_04, #354), the MIRROR-PRIMARY scope consult
   * ({@link JavacScopeConsult} — JavacTask.analyze() over the
   * requesting unit) answers "what does Outer.Markers resolve to at
   * this holder" ahead of this walk (third at the consult site, after
   * the two exact-by-receipt textual arms javac agrees with), handling
   * the JLS 6.4.1/6.3 precedence cases by construction (the
   * compact-unit P16 residual included; FIX batch M9, family G: the
   * INTERIOR-WHITESPACE spellings are normalized at the consult entry
   * — the former degradation of `implements Outer . Markers` shapes is
   * closed there, NOT here); this walk remains as the
   * DEGRADATION layer — the consult site falls through to it whenever
   * the consult's answer is empty (flag-off, mirror-unavailable,
   * COMPILED_ERRORS, unmatched position, out-of-unit binding),
   * degradation-only, today's behavior byte-identical. Do not extend
   * the walk's conjuncts further here.
   * CodeRabbit (thread 5027411556, k422): a dotted spelling's FIRST
   * QUALIFIER resolves in the holder's LEXICAL SCOPE (JLS 6.3/6.4.1
   * — javac-probed: the holder's OWN member types span the
   * implements clause; an enclosing level's member type shadows the
   * top-level namesake): the holder's own level, then every
   * positionally-enclosing {@code $}-level innermost-out, is
   * consulted FIRST — when a level declares a member type of the
   * first qualifier, only that level's dotted-expected match can
   * hit (the join-normalized candidate renderings — k427, thread
   * 5033862046: the pre-fix raw {@code $}-string construction
   * cross-wired literal-{@code $} member names; the walk now
   * follows the join-normalized-vs-dotted shape of the top-level
   * arm below) and the top-level namesake never consults past it.
   * RESIDUAL, receipted (javac-probed): when the in-scope qualifier
   * exists but the full rendering does not (a compile error), the
   * top-level fallback does NOT run — the downstream
   * unknown-interface policy governs (owner-side skip, holder-side
   * fail-closed veto, PLAN-302 :513-521). A CROSS-FILE
   * uppercase-initial dotted spelling stays unresolved (the same
   * policy). LOWERCASE same-CU dotted spellings
   * ({@code implements outer.Markers}) also resolve — pre-fix they
   * fell to the raw-return arm and the holder side fail-closed; the
   * direction is the correct JLS 6.5.2 binding (k386/k385). A
   * literal-{@code $} top-level type beside a nested namesake
   * renders the SAME string (illegal Java); the join-aware match
   * disambiguates the resolution but the downstream member check
   * cannot — over-decline on such input, the
   * selectedTypeFile duplicate-policy receipt class.
   */
  static java.util.Optional<String> sameCompilationUnitNestedName(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile holderFile,
      String holder, String spelling) {
    if (spelling.indexOf('.') < 0) {
      return java.util.Optional.empty();
    }
    // k422: the lexical-scope walk — the holder's own level (member
    // types span the implements clause, javac-probed), then every
    // positionally-enclosing $-level innermost-out (the K147
    // discipline; a literal-$ top-level holder yields no phantom
    // levels).
    String firstQualifier = spelling.substring(0, spelling.indexOf('.'));
    java.util.List<String> levels = new java.util.ArrayList<>();
    levels.add(holder);
    int dollar = holder.lastIndexOf('$');
    while (dollar >= 0) {
      String level = holder.substring(0, dollar);
      if (InheritedMemberNames.positionallyEncloses(
          scanner, holderFile, holder, level)) {
        levels.add(level);
      }
      dollar = holder.lastIndexOf('$', dollar - 1);
    }
    // k427 (thread 5033862046, rev-11 rev-2) + k428 (fresh-eyes
    // finding 1): BOTH sides of the comparison are fully dotted.
    // The candidate rendering is JOIN-NORMALIZED (only TRUE
    // nesting-join $ positions convert, via typeContainingJoins);
    // the LEVEL is normalized the same way — the k427 GREEN built
    // a MIXED expected (raw $-rendered level + dotted spelling),
    // which never matched at any $-bearing level (over-decline,
    // the top-level fallback ran instead) and could cross-wire a
    // literal-$ level name. The pre-k427 raw `$`-string
    // construction (level + "$" + spelling.replace('.', '$'))
    // cross-wired literal-$ member names the other way. No
    // prefix-strip here (the level carries the package; the strip
    // is the top-level arm's own step); a match returns the RAW
    // rendering (the downstream member check compares $-rendered
    // owners, the topLevelRelativeMatch shape).
    java.util.List<String[]> declarations = new java.util.ArrayList<>();
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(holderFile)) {
      String rendering = scanner.typeContaining(holderFile, type.start());
      declarations.add(new String[] {rendering,
          DeclaringFileResolution.joinNormalized(rendering,
              scanner.typeContainingJoins(holderFile, type.start()))});
    }
    java.util.Map<String, String> dottedByLevel = new java.util.HashMap<>();
    for (String[] declaration : declarations) {
      dottedByLevel.put(declaration[0], declaration[1]);
    }
    for (String level : levels) {
      String dottedLevel = dottedByLevel.get(level);
      if (dottedLevel == null) {
        // Fail-closed: for the positionally-enclosing levels
        // (levels[1..]) the declaration is exact — positionallyEncloses
        // requires a non-empty typeDeclaration at the level, and
        // typeDeclaration filters typeDeclarations by the exact
        // typeContaining rendering, so a passing level is always a
        // map key. The HOLDER level (levels[0]) rests on the
        // caller's rendering provenance instead (the holder is
        // consumed as a typeContaining rendering throughout the
        // family); an unresolved level skips to the next (the
        // top-level fallback governs) rather than matching raw.
        continue;
      }
      String expectedRendering = renderingNormalizingTo(
          declarations, dottedLevel + "." + spelling);
      if (expectedRendering != null) {
        return java.util.Optional.of(expectedRendering);
      }
      if (declaresNormalized(
          declarations, dottedLevel + "." + firstQualifier)) {
        // The k422 P3 receipt: the in-scope qualifier shadows the
        // top-level name but the full spelling is unresolvable (a
        // compile error) — the top-level fallback does NOT run; the
        // unknown-interface policy governs.
        return java.util.Optional.empty();
      }
    }
    return topLevelRelativeMatch(scanner, holderFile, spelling);
  }

  /**
   * The raw rendering of the first declaration whose JOIN-NORMALIZED
   * form equals the given dotted name (k427/k428 — the walk's
   * candidate side), or null when none does. (PMD-forced extraction:
   * the k428 declarations pass pushed the walk over the
   * CognitiveComplexity threshold — behavior identical to the
   * inlined single pass, receipted in the commit message per the
   * AGENTS placement rule.)
   */
  private static String renderingNormalizingTo(
      java.util.List<String[]> declarations, String dotted) {
    for (String[] declaration : declarations) {
      if (dotted.equals(declaration[1])) {
        return declaration[0];
      }
    }
    return null;
  }

  /**
   * Whether ANY declaration's JOIN-NORMALIZED form equals the given
   * dotted name (the walk's qualifier check, k427/k428). The
   * renderingNormalizingTo sibling (PMD-forced extraction, same
   * receipt).
   */
  private static boolean declaresNormalized(
      java.util.List<String[]> declarations, String dotted) {
    for (String[] declaration : declarations) {
      if (dotted.equals(declaration[1])) {
        return true;
      }
    }
    return false;
  }

  /**
   * The top-level-suffix match (the pre-k422 form, the k412 path):
   * each declaration's rendering join-normalized and
   * package-stripped against the spelling. (PMD-forced extraction:
   * the lexical-scope walk pushed the parent method over the
   * CognitiveComplexity threshold — behavior identical, receipted in
   * the commit message per the AGENTS placement rule.)
   */
  private static java.util.Optional<String> topLevelRelativeMatch(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile holderFile, String spelling) {
    String prefix = holderFile.packageName().isBlank()
        ? "" : holderFile.packageName() + ".";
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(holderFile)) {
      String rendering = scanner.typeContaining(holderFile, type.start());
      // Normalize FIRST (the join indexes are positions in the FULL
      // rendering), then strip the package prefix.
      String dotted = DeclaringFileResolution.joinNormalized(rendering,
          scanner.typeContainingJoins(holderFile, type.start()));
      String relative = dotted.startsWith(prefix)
          ? dotted.substring(prefix.length()) : dotted;
      if (spelling.equals(relative)) {
        return java.util.Optional.of(rendering);
      }
    }
    return java.util.Optional.empty();
  }
}
