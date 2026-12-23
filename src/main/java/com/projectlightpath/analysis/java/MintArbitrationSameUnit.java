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
   * {@code enclosingType == null}; the qualified name is the package
   * plus the simple name.
   */
  static java.util.Optional<String> sameCompilationUnitTopLevelName(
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
            holderFile.packageName().isBlank()
                ? spelling
                : holderFile.packageName() + "." + spelling);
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
    for (String level : levels) {
      // k427 (thread 5033862046, rev-11 rev-2): the walk compares
      // the JOIN-NORMALIZED candidate rendering (only TRUE
      // nesting-join $ positions convert, via
      // typeContainingJoins) against the DOTTED expected — the
      // pre-fix raw `$`-string construction
      // (level + "$" + spelling.replace('.', '$')) WAS the
      // cross-wire: it raw-equalled a literal-$ member rendering
      // (Outer$Markers vs the dotted spelling Outer.Markers —
      // both render level$Outer$Markers). No prefix-strip here
      // (level already carries the package; the strip is the
      // top-level arm's own step); a match returns the RAW
      // rendering (the downstream member check compares
      // $-rendered owners, the topLevelRelativeMatch shape).
      String qualifierExpected = level + "." + firstQualifier;
      String expected = level + "." + spelling;
      boolean qualifierDeclared = false;
      String expectedRendering = null;
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(holderFile)) {
        String rendering = scanner.typeContaining(holderFile, type.start());
        String dotted = DeclaringFileResolution.joinNormalized(rendering,
            scanner.typeContainingJoins(holderFile, type.start()));
        if (qualifierExpected.equals(dotted)) {
          qualifierDeclared = true;
        }
        if (expected.equals(dotted)) {
          expectedRendering = rendering;
        }
      }
      if (expectedRendering != null) {
        return java.util.Optional.of(expectedRendering);
      }
      if (qualifierDeclared) {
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
