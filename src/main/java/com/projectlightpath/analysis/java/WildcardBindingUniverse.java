package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.zip.ZipFile;

/**
 * Issue #264 (PLAN-264 §1 rungs 3-6): the FULL-UNIVERSE consults of the
 * wildcard-binding ladder — the declared-root walk (a superset of the
 * selected fragment), the declared binary inputs, and the competing
 * on-demand suppliers. Split from {@link WildcardBindingResolution} at
 * the PMD GodClass threshold (the {@code InheritedSuperclassResolution}
 * split precedent; behavior identical, the placement documented in the
 * GREEN commit message). The CodeRabbit round (PLAN-264-coderabbit)
 * added: the ENCLOSING-CHAIN inherited-member walk with header/body
 * scope (GROUP A), the kind-aware static-import consult and the
 * type-on-demand/package supplier taxonomy (GROUP B), the
 * qualified-declaration uniqueness abstention (GROUP D), and the
 * implicitly-public interface member visibility.
 */
final class WildcardBindingUniverse {

  /**
   * The TOP-LEVEL types named {@code simpleName} in the same package
   * across the FULL universe (rung 3), at any declaration position,
   * excluding the occurrence's own compilation unit. Nested and
   * method-local declarations are never in scope by simple name from
   * another CU (JLS 6.5) and are filtered out.
   */
  static List<String> samePackageTopLevelNamesakes(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName) {
    List<String> matches = new ArrayList<>();
    for (SourceMetadataScannerState.SourceFile candidate
        : walkedSources(scanner)) {
      if (samePhysicalFile(candidate, file)
          || !candidate.packageName().equals(file.packageName())) {
        continue;
      }
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(candidate)) {
        if (simpleName.equals(type.name()) && !isNested(candidate, type)) {
          matches.add(scanner.typeContaining(candidate, type.start()));
        }
      }
    }
    return matches;
  }

  /**
   * Rung 4 (GROUP A): the ENCLOSING-CHAIN inherited-member walk. The
   * levels come from DECLARATION CONTAINMENT (the round-4 GROUP F
   * fix: a top-level type literally named {@code Usage$Nested} is
   * never a level of the sibling {@code Usage} — a `$`-name split
   * borrowed the sibling's hierarchy); zero or multiple matching
   * declarations ABSTAIN (fail closed, stronger than the ISR prefix
   * test — the divergence stated in the plan). A level whose
   * declaration {@code isLocalType} COLLECTS an abstention and the
   * walk continues — a definite shadow at an outer level still wins
   * (the definite-beats-abstention rule; the round-4 chain-flip
   * cell). Otherwise the walk is EXHAUSTIVE with the same discipline
   * as before: SHADOWED only on a proven member; a collected
   * abstention with no proven member ⇒ UNPROVABLE.
   */
  static WildcardBindingResolution.Verdict inheritedMemberAdjudication(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String owner,
      String simpleName,
      boolean occurrenceHeader) {
    if (unresolvableChain(owner)) {
      return WildcardBindingResolution.Verdict.UNPROVABLE;
    }
    List<SourceMetadataScannerState.TypeInfo> chain =
        declarationChain(scanner, file, owner);
    if (chain == null) {
      // Ambiguous declaration (multiple matches) — fail closed.
      return WildcardBindingResolution.Verdict.UNPROVABLE;
    }
    boolean abstained = false;
    for (int levelIndex = 0; levelIndex < chain.size(); levelIndex++) {
      SourceMetadataScannerState.TypeInfo levelType = chain.get(levelIndex);
      if (SourceMetadataScannerTextLayer13.isLocalType(file, levelType)) {
        // GROUP F: the declaration-based local-class defense replaces
        // the `$digit` name regex (a declared `Usage$1` proceeds; a
        // local-class level abstains — collected, an outer SHADOWED
        // still wins).
        abstained = true;
        continue;
      }
      boolean levelInScope = !(occurrenceHeader && levelIndex == 0);
      if (levelInScope) {
        WildcardBindingResolution.Verdict verdict =
            levelInheritedVerdict(scanner, file,
                scanner.typeContaining(file, levelType.start()), simpleName);
        if (verdict == WildcardBindingResolution.Verdict.SHADOWED) {
          return verdict;
        }
        if (verdict == WildcardBindingResolution.Verdict.UNPROVABLE) {
          abstained = true;
        }
      }
    }
    return abstained
        ? WildcardBindingResolution.Verdict.UNPROVABLE
        : WildcardBindingResolution.Verdict.PROVEN_CANONICAL;
  }

  /**
   * The DECLARATION-CONTAINMENT chain of one owner string, innermost
   * level first (GROUP F): the TypeInfo whose typeContaining equals
   * the owner, then each enclosing declaration by range containment.
   * NULL when the owner matches MULTIPLE declarations (ambiguous —
   * the callers abstain); an EMPTY list when no declaration matches
   * (the defense-in-depth missing-level branch, the row-24
   * precedent).
   */
  static List<SourceMetadataScannerState.TypeInfo> declarationChain(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String owner) {
    List<SourceMetadataScannerState.TypeInfo> matches = new ArrayList<>();
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (scanner.typeContaining(file, type.start()).equals(owner)) {
        matches.add(type);
      }
    }
    if (matches.size() > 1) {
      return null;
    }
    if (matches.isEmpty()) {
      return List.of();
    }
    List<SourceMetadataScannerState.TypeInfo> chain = new ArrayList<>();
    SourceMetadataScannerState.TypeInfo current = matches.get(0);
    chain.add(current);
    while (true) {
      SourceMetadataScannerState.TypeInfo enclosing = null;
      for (SourceMetadataScannerState.TypeInfo outer
          : SourceMetadataScanner.typeDeclarations(file)) {
        if (outer.start() < current.start() && current.start() < outer.end()
            && (enclosing == null || outer.start() > enclosing.start())) {
          // the DEEPEST encloser (greatest start) — distinct types
          // cannot share a start position, so no ambiguity resolution
          // beyond the max is needed
          enclosing = outer;
        }
      }
      if (enclosing == null) {
        return chain;
      }
      chain.add(enclosing);
      current = enclosing;
    }
  }

  /**
   * One level's inherited-member verdict: SHADOWED on a proven direct
   * member of the level's single-level superclass (checked FIRST —
   * definite beats abstention, the 4-before-4b order); UNPROVABLE when
   * the inherited set beyond the first extends name is unenumerable (a
   * multi-name clause, an implements clause, an unresolvable
   * superclass, or a resolvable extends/implements clause on the
   * resolved superclass — the P3/P3b/P4 probes); PROVEN_CANONICAL when
   * the enumerable set is shadow-free. A level with no extends clause
   * is enumerable (implicit Object declares no nested types) unless it
   * declares an implements clause (the superinterface set).
   */
  static WildcardBindingResolution.Verdict levelInheritedVerdict(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String level,
      String simpleName) {
    return levelInheritedVerdict(scanner, file, level, simpleName, null);
  }

  /**
   * The STATIC-IMPORT form (round-6 fold): {@code requireStaticEligible}
   * keeps non-static member classes out of the inherited-supplier consult
   * (JLS 7.5.4 imports static members only — the P2c-4 family); the
   * plain rung-4 walk keeps the unfiltered semantics. The flag threads
   * through firstNameVerdict to inheritedMemberHit — ONE resolution
   * pass, no re-derivation.
   */
  static WildcardBindingResolution.Verdict levelInheritedVerdict(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String level,
      String simpleName,
      String accessibilityPackage,
      boolean requireStaticEligible) {
    String header = SourceMetadataScanner.maskStringLiterals(
        SourceMetadataScanner.typeHeader(file, level));
    int extendsIndex =
        SourceMetadataScanner.topLevelKeywordIndex(header, "extends");
    boolean implementsClause =
        SourceMetadataScanner.keywordIndexAfter(header, "implements", 0) >= 0;
    if (extendsIndex < 0) {
      return implementsClause
          ? WildcardBindingResolution.Verdict.UNPROVABLE
          : WildcardBindingResolution.Verdict.PROVEN_CANONICAL;
    }
    int end = clauseEnd(header, extendsIndex);
    List<String> names = SourceMetadataScanner.typeNames(
        header.substring(extendsIndex + "extends".length(), end));
    if (names.isEmpty()) {
      // R10-8: an extends clause that slices to NO name (the positional
      // permits boundary, a malformed clause) is UNPARSEABLE — never a
      // fabricated "no hierarchy" definite.
      return WildcardBindingResolution.Verdict.UNPROVABLE;
    }
    return firstNameVerdict(scanner, file, level, names, implementsClause,
        simpleName, accessibilityPackage, requireStaticEligible);
  }

  /**
   * The R3-3 form: {@code accessibilityPackage} overrides the member
   * accessibility package (the importing compilation unit's package,
   * JLS 7.5.4 — a package-private member of {@code other.Parent} is not
   * importable by a {@code demo} importer through
   * {@code import static other.Holder.*} even though it is inherited
   * into the prefix); NULL keeps the level's own package.
   */
  static WildcardBindingResolution.Verdict levelInheritedVerdict(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String level,
      String simpleName,
      String accessibilityPackage) {
    return levelInheritedVerdict(
        scanner, file, level, simpleName, accessibilityPackage, false);
  }

  private static int clauseEnd(String header, int extendsIndex) {
    // R7-15/R9/R10-8: the slice ends at the first TOP-LEVEL
    // `implements` or a POSITIONAL `permits` (both depth-aware — an
    // annotation-argument keyword cannot end it, the round-9
    // `@Mark(permits = 1)` shape; and `permits.Base` is a PACKAGE
    // reference, never the clause keyword — the P17 receipt: a real
    // permits clause is preceded by an identifier boundary and
    // followed, after whitespace, by an identifier start, never `.`).
    int implementsIndex =
        SourceMetadataScanner.topLevelKeywordIndex(header, "implements");
    int permitsIndex = positionalPermitsIndex(header, extendsIndex);
    if (implementsIndex >= 0
        && (permitsIndex < 0 || implementsIndex < permitsIndex)) {
      return implementsIndex;
    }
    return permitsIndex >= 0 ? permitsIndex : header.length();
  }

  /**
   * The POSITIONAL `permits` index (the R10-8 fix): a real clause
   * keyword is preceded by an identifier BOUNDARY (whitespace or the
   * clause's opening) and followed — after whitespace — by an
   * identifier start, never a `.` (the package form `permits.Base`).
   * Depth-aware through the shared top-level lookup's candidate set.
   */
  static int positionalPermitsIndexForKindGate(String header, int from) {
    return positionalPermitsIndex(header, from);
  }

  /**
   * The round-12 depth state for the permits scan: the paren and
   * angle depths walked positionally through the header.
   */
  private static final class HeaderDepths {
    int paren;
    int angle;

    void update(String header, int index) {
      char current = header.charAt(index);
      if (current == '(') {
        paren++;
      } else if (current == ')') {
        paren--;
      } else if (paren > 0) {
        // R13: an angle bracket inside an annotation argument
        // (`@Mark(1 < 2)`) must not touch the generic depth — the
        // comparison never closes with a matching `>`.
        return;
      } else if (current == '<') {
        angle++;
      } else if (current == '>') {
        angle = Math.max(0, angle - 1);
      }
    }
  }

  private static int positionalPermitsIndex(String header, int from) {
    // R11-5/R12: EVERY top-level permits occurrence is tested
    // positionally AND depth-aware — the first may be the package name
    // (`permits.Base`), the second the real clause (`permits
    // Usage.Child`), and an annotation-argument `permits` (the round-9
    // `@Mark(permits = 1)` shape) is shielded by the tracked paren
    // depth, never by the incidental `=`.
    HeaderDepths depths = new HeaderDepths();
    for (int index = 0; index < header.length(); index++) {
      depths.update(header, index);
      if (depths.paren != 0 || depths.angle != 0
          || index < from
          || !header.startsWith("permits", index)
          || (index > 0
              && Character.isJavaIdentifierPart(header.charAt(index - 1)))) {
        continue;
      }
      if (permitsClauseFollows(header, index)) {
        return index;
      }
      index += "permits".length() - 1;
    }
    return -1;
  }

  /**
   * True when a real clause follows: the character IMMEDIATELY past
   * the keyword is NOT an identifier part (`permitsBase` is one
   * identifier, never the clause — R13), then whitespace, then an
   * identifier start, never a `.` (the package form).
   */
  private static boolean permitsClauseFollows(String header, int index) {
    int after = index + "permits".length();
    if (after < header.length()
        && Character.isJavaIdentifierPart(header.charAt(after))) {
      return false;
    }
    while (after < header.length()
        && Character.isWhitespace(header.charAt(after))) {
      after++;
    }
    return after < header.length()
        && Character.isJavaIdentifierStart(header.charAt(after));
  }

  private static WildcardBindingResolution.Verdict firstNameVerdict(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String level,
      List<String> names,
      boolean implementsClause,
      String simpleName,
      String accessibilityPackage,
      boolean requireStaticEligible) {
    TypeResolution superResolution =
        fullUniverseTypeFile(scanner, file, level, names.get(0));
    if (superResolution.abstain() || superResolution.resolved() == null) {
      return WildcardBindingResolution.Verdict.UNPROVABLE;
    }
    ResolvedType resolved = superResolution.resolved();
    // GROUP E fold-2: the RESOLVED declaration identity flows through —
    // the caller never re-resolves the raw spelling through the
    // top-level-only fallback (the P4 decoy shape: the lexical
    // Outer.Base wins, the empty same-package demo.Base must not be
    // consulted).
    if (inheritedMemberHit(scanner, resolved.file(), resolved.declaredName(),
            simpleName,
            accessibilityPackage != null ? accessibilityPackage
                : file.packageName(),
            requireStaticEligible)) {
      return WildcardBindingResolution.Verdict.SHADOWED;
    }
    if (names.size() > 1 || implementsClause) {
      return WildcardBindingResolution.Verdict.UNPROVABLE;
    }
    // R7-12 (the P12 receipt): a DECLARED direct member type of the
    // name on the superclass resolves the name (JLS 8.5 hiding is
    // access-independent) — the beyond-level-one abstention does not
    // apply to the name's resolution; without one, the superclass's own
    // clauses keep the deeper set unenumerable.
    boolean declaredMember = SourceMetadataScanner
        .typeDeclarations(resolved.file()).stream()
        .anyMatch(member -> simpleName.equals(member.name())
            && scanner.typeContaining(resolved.file(), member.start())
                .equals(resolved.declaredName() + "$" + simpleName));
    if (!declaredMember) {
      String superHeader = SourceMetadataScanner.maskStringLiterals(
          SourceMetadataScanner.typeHeader(resolved.file(), resolved.declaredName()));
      if (SourceMetadataScanner.topLevelKeywordIndex(superHeader, "extends") >= 0
          || SourceMetadataScanner.keywordIndexAfter(superHeader, "implements", 0) >= 0) {
        return WildcardBindingResolution.Verdict.UNPROVABLE;
      }
    }
    return WildcardBindingResolution.Verdict.PROVEN_CANONICAL;
  }

  /** One resolved full-universe type: the file and its `$`-form declared name. */
  record ResolvedType(
      SourceMetadataScannerState.SourceFile file, String declaredName) {}

  /** The tri-state superclass resolution: a hit, an abstention, or provably none. */
  record TypeResolution(ResolvedType resolved, boolean abstain) {

    static TypeResolution hitOf(ResolvedType resolved) {
      return new TypeResolution(resolved, false);
    }

    static TypeResolution noneOf() {
      return new TypeResolution(null, false);
    }

    static TypeResolution abstainOf() {
      return new TypeResolution(null, true);
    }
  }

  /**
   * Resolves one extends-clause spelling over the full universe, JLS
   * 6.4.1 precedence with the round-4 GROUP E LEXICAL rung above every
   * import consult: for a SIMPLE spelling the in-scope member types of
   * the declaring level's ENCLOSING CHAIN — their declared members and
   * their single-level inherited members (P4/P6/P8/P11b receipts)
   * resolve FIRST; an in-scope hit wins outright, an UNESTABLISHABLE
   * lexical scope ABSTAINS (never falls back to a package namesake or
   * an imported type). A qualified spelling resolves directly
   * (duplicates abstain); a single-type import resolves against the
   * walk; a simple spelling then consults the same package (any
   * position, unique match).
   */
  static TypeResolution fullUniverseTypeFile(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String level,
      String spelling) {
    return fullUniverseTypeFile(scanner, file, level, spelling, null);
  }

  /**
   * The full resolution with the R10-9 recursion guard: the
   * single-static TYPE import consult (below) re-enters the kind gate
   * → prefixHierarchyKind → this method — the ladder's first
   * cross-file recursive edge. The in-progress set keyed by
   * (file, spelling) turns a revisit into the ABSTENTION (a crash
   * never reaches a verdict).
   */
  static TypeResolution fullUniverseTypeFile(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String level,
      String spelling,
      java.util.Set<String> inProgress) {
    java.util.Set<String> guard = inProgress == null
        ? new java.util.HashSet<>() : inProgress;
    String key = file.path() + "::" + spelling;
    if (!guard.add(key)) {
      return TypeResolution.abstainOf();
    }
    try {
      return fullUniverseTypeFileInner(scanner, file, level, spelling, guard);
    } finally {
      guard.remove(key);
    }
  }

  private static TypeResolution fullUniverseTypeFileInner(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String level,
      String spelling,
      java.util.Set<String> inProgress) {
    if (spelling.indexOf('.') >= 0) {
      // R18-8/R19/R21-6: the head consult (JLS 6.5.2 — a type in
      // scope beats a package reading) — empty means NO type reading
      // exists and the package reading below runs.
      java.util.Optional<TypeResolution> headQualified =
          headQualifiedResolution(scanner, file, level, spelling, inProgress);
      if (headQualified.isPresent()) {
        return headQualified.get();
      }
      Optional<SourceMetadataScannerState.SourceFile> qualified =
          resolveQualified(scanner, spelling);
      // fold-3 (the R21-5 sibling): an AMBIGUOUS full spelling
      // (duplicate declared roots) is distinguished from a missing
      // one — ABSTAIN, never the noneOf that lets callers consult
      // binary media over a name javac could not bind.
      if (qualified.isEmpty()) {
        if (qualifiedDeclarationCount(scanner, spelling) > 1) {
          return TypeResolution.abstainOf();
        }
        return TypeResolution.noneOf();
      }
      String declared = declaredNameOf(scanner, qualified.get(), spelling);
      return declared == null
          ? TypeResolution.noneOf() : TypeResolution.hitOf(new ResolvedType(qualified.get(), declared));
    }
    TypeResolution lexical = lexicalScopeType(scanner, file, level, spelling, inProgress);
    if (lexical.abstain() || lexical.resolved() != null) {
      return lexical;
    }
    // R10-9: the SINGLE-STATIC TYPE import ranks with single-type
    // imports (JLS 6.4.1) — `import static other.Holder.Base;` puts
    // the accessible static member TYPE in scope ahead of the
    // same-package decoy. A FIELD never displaces a type (falls
    // through); an UNKNOWN kind (inaccessible, static-ineligible,
    // unenumerable) ABSTAINS (the P2c-4 discipline).
    TypeResolution staticImport =
        singleStaticTypeImportResolution(scanner, file, spelling, inProgress);
    if (staticImport.abstain()) {
      return TypeResolution.abstainOf();
    }
    if (staticImport.resolved() != null) {
      return staticImport;
    }
    List<String> importedNames =
        new ArrayList<>(SourceMetadataScanner.importedTypes(spelling, file));
    // R18-fold7: DISTINCT duplicate imports of the SAME type are legal
    // (JLS 7.5.1) and collapse; DISTINCT types are a non-compilable
    // ambiguity — ABSTAIN, never a first-match verdict.
    long distinct = importedNames.stream().distinct().count();
    if (distinct > 1) {
      return TypeResolution.abstainOf();
    }
    if (distinct == 1) {
      String imported = importedNames.get(0);
      Optional<SourceMetadataScannerState.SourceFile> importedFile =
          resolveQualified(scanner, imported);
      if (importedFile.isEmpty()) {
        return TypeResolution.abstainOf();
      }
      String declared = declaredNameOf(scanner, importedFile.get(), imported);
      return declared == null
          ? TypeResolution.abstainOf()
          : TypeResolution.hitOf(new ResolvedType(importedFile.get(), declared));
    }
    Optional<SourceMetadataScannerState.SourceFile> samePackage =
        resolveSamePackageUnique(scanner, file, spelling);
    if (samePackage.isEmpty()) {
      return TypeResolution.noneOf();
    }
    String declared = declaredNameOf(scanner, samePackage.get(), spelling);
    return declared == null
        ? TypeResolution.noneOf()
        : TypeResolution.hitOf(new ResolvedType(samePackage.get(), declared));
  }

  /**
   * R11-6: the single-static TYPE import's member resolved to its
   * ACTUAL declaring file and type — direct members in the prefix's
   * own file, inherited members through the prefix's single-level
   * superclass chain; a fabricated prefix-local name is never
   * returned, and an unresolvable declaring position abstains.
   */
  private static TypeResolution staticImportMemberResolution(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String prefix,
      String spelling,
      java.util.Set<String> inProgress) {
    Optional<SourceMetadataScannerState.SourceFile> prefixFile =
        resolveQualified(scanner, prefix);
    if (prefixFile.isEmpty()) {
      return TypeResolution.abstainOf();
    }
    String declared = declaredNameOf(scanner, prefixFile.get(), prefix);
    if (declared == null) {
      return TypeResolution.abstainOf();
    }
    // the direct member: declared in the prefix's own file
    for (SourceMetadataScannerState.TypeInfo member
        : SourceMetadataScanner.typeDeclarations(prefixFile.get())) {
      if (spelling.equals(member.name())
          && SourceMetadataScannerTextLayer16
              .typeContaining(prefixFile.get(), member.start())
              .equals(declared + "$" + spelling)) {
        return TypeResolution.hitOf(new ResolvedType(prefixFile.get(),
            declared + "$" + spelling));
      }
    }
    // the INHERITED member: the prefix's single-level superclass's
    // direct members (the declared position, never fabricated)
    String header = SourceMetadataScanner.maskStringLiterals(
        SourceMetadataScanner.typeHeader(prefixFile.get(), declared));
    int extendsIndex =
        SourceMetadataScanner.topLevelKeywordIndex(header, "extends");
    if (extendsIndex < 0) {
      return TypeResolution.noneOf();
    }
    int end = clauseEnd(header, extendsIndex);
    List<String> names = SourceMetadataScanner.typeNames(
        header.substring(extendsIndex + "extends".length(), end));
    if (names.size() != 1) {
      return TypeResolution.abstainOf();
    }
    TypeResolution superResolution =
        fullUniverseTypeFile(scanner, prefixFile.get(), declared, names.get(0), inProgress);
    if (superResolution.abstain() || superResolution.resolved() == null) {
      return TypeResolution.abstainOf();
    }
    ResolvedType resolved = superResolution.resolved();
    for (SourceMetadataScannerState.TypeInfo member
        : SourceMetadataScanner.typeDeclarations(resolved.file())) {
      if (spelling.equals(member.name())
          && SourceMetadataScannerTextLayer16
              .typeContaining(resolved.file(), member.start())
              .equals(resolved.declaredName() + "$" + spelling)) {
        return TypeResolution.hitOf(new ResolvedType(resolved.file(),
            resolved.declaredName() + "$" + spelling));
      }
    }
    return TypeResolution.noneOf();
  }

  /**
   * The R10-9 single-static TYPE import consult: resolves the import's
   * prefix through the kind gate; a TYPE answer yields the member's
   * ResolvedType (prefix file + `$`-joined name), FIELD_OR_ERROR falls
   * through (none), UNKNOWN abstains.
   */
  private static TypeResolution singleStaticTypeImportResolution(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String spelling,
      java.util.Set<String> inProgress) {
    for (String prefix : WildcardBindingResolution
        .singleStaticImportPrefixes(file, spelling)) {
      WildcardBindingSuppliers.StaticImportKind kind =
          WildcardBindingSuppliers.singleStaticImportKindResolving(
              scanner, file, prefix, spelling, inProgress);
      if (kind == WildcardBindingSuppliers.StaticImportKind.TYPE) {
        // R11-6: the member's ACTUAL declaring type — a direct member
        // resolves in the prefix's file; an INHERITED member resolves
        // through the prefix's superclass (never a fabricated
        // `Holder$Base` when Base lives on Parent). Unresolvable ⇒ the
        // abstention.
        return staticImportMemberResolution(scanner, file, prefix, spelling, inProgress);
      }
      if (kind == WildcardBindingSuppliers.StaticImportKind.UNKNOWN) {
        return TypeResolution.abstainOf();
      }
    }
    return TypeResolution.noneOf();
  }

  /**
   * The GROUP E lexical rung: the in-scope member types of the level's
   * enclosing chain — each enclosing level's DECLARED members and its
   * SINGLE-LEVEL inherited members (P6: the level's OWN body members
   * are not in scope at its extends clause; P8/P11b: the enclosing
   * level's inherited members ARE). Innermost level wins; an
   * unestablishable scope ABSTAINS.
   */
  private static TypeResolution lexicalScopeType(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String level,
      String spelling,
      java.util.Set<String> inProgress) {
    List<SourceMetadataScannerState.TypeInfo> chain =
        declarationChain(scanner, file, level);
    if (chain == null) {
      return TypeResolution.abstainOf();
    }
    for (int index = 1; index < chain.size(); index++) {
      SourceMetadataScannerState.TypeInfo enclosingType = chain.get(index);
      String enclosingDeclared =
          scanner.typeContaining(file, enclosingType.start());
      Optional<ResolvedType> direct =
          declaredMemberType(scanner, file, enclosingDeclared, spelling);
      if (direct.isPresent()) {
        return TypeResolution.hitOf(direct.get());
      }
      TypeResolution inherited =
          enclosingInheritedScopeType(scanner, file, enclosingDeclared, spelling,
              inProgress);
      if (inherited.abstain() || inherited.resolved() != null) {
        return inherited;
      }
    }
    return TypeResolution.noneOf();
  }

  private static Optional<ResolvedType> declaredMemberType(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String enclosingDeclared,
      String spelling) {
    List<SourceMetadataScannerState.TypeInfo> matches = new ArrayList<>();
    for (SourceMetadataScannerState.TypeInfo member
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (spelling.equals(member.name())
          && scanner.typeContaining(file, member.start())
              .equals(enclosingDeclared + "$" + spelling)) {
        matches.add(member);
      }
    }
    if (matches.size() != 1) {
      // zero or duplicates (illegal Java) — duplicates make the scope
      // unestablishable, handled by the caller's abstain discipline
      return Optional.empty();
    }
    return Optional.of(new ResolvedType(file, enclosingDeclared + "$" + spelling));
  }

  /**
   * One enclosing level's SINGLE-LEVEL inherited member named
   * {@code spelling} (P8/P11b): the enclosing's extends first name
   * resolves through the STANDARD precedence (recursing the lexical
   * rung at the enclosing's own site), and the resolved superclass's
   * member — inheritance-visible into the enclosing's package — is in
   * scope. Unenumerable shapes (implements, multi-name, unresolvable,
   * the superclass's own clauses) ABSTAIN: an unestablishable scope
   * never falls back to a package namesake (the round-4 fold-8
   * ruling).
   */
  private static TypeResolution enclosingInheritedScopeType(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String enclosingDeclared,
      String spelling,
      java.util.Set<String> inProgress) {
    String header = SourceMetadataScanner.maskStringLiterals(
        SourceMetadataScanner.typeHeader(file, enclosingDeclared));
    int extendsIndex =
        SourceMetadataScanner.topLevelKeywordIndex(header, "extends");
    boolean implementsClause =
        SourceMetadataScanner.keywordIndexAfter(header, "implements", 0) >= 0;
    if (extendsIndex < 0) {
      return implementsClause ? TypeResolution.abstainOf() : TypeResolution.noneOf();
    }
    int end = clauseEnd(header, extendsIndex);
    List<String> names = SourceMetadataScanner.typeNames(
        header.substring(extendsIndex + "extends".length(), end));
    if (names.isEmpty()) {
      return TypeResolution.noneOf();
    }
    if (names.size() > 1 || implementsClause) {
      return TypeResolution.abstainOf();
    }
    TypeResolution superResolution =
        fullUniverseTypeFile(scanner, file, enclosingDeclared, names.get(0), inProgress);
    if (superResolution.abstain() || superResolution.resolved() == null) {
      return TypeResolution.abstainOf();
    }
    ResolvedType resolved = superResolution.resolved();
    List<SourceMetadataScannerState.TypeInfo> members = new ArrayList<>();
    for (SourceMetadataScannerState.TypeInfo member
        : SourceMetadataScanner.typeDeclarations(resolved.file())) {
      if (spelling.equals(member.name())
          && scanner.typeContaining(resolved.file(), member.start())
              .equals(resolved.declaredName() + "$" + spelling)) {
        members.add(member);
      }
    }
    if (members.size() > 1) {
      return TypeResolution.abstainOf();
    }
    if (members.isEmpty()) {
      // the superclass's own clauses make the set beyond level one
      // unenumerable — the scope for the spelling stays unestablishable
      String superHeader = SourceMetadataScanner.maskStringLiterals(
          SourceMetadataScanner.typeHeader(resolved.file(), resolved.declaredName()));
      if (SourceMetadataScanner.topLevelKeywordIndex(superHeader, "extends") >= 0
          || SourceMetadataScanner.keywordIndexAfter(superHeader, "implements", 0) >= 0) {
        return TypeResolution.abstainOf();
      }
      return TypeResolution.noneOf();
    }
    if (!isInheritedIntoPackage(scanner, resolved.file(), members.get(0),
        file.packageName())) {
      return TypeResolution.noneOf();
    }
    return TypeResolution.hitOf(new ResolvedType(resolved.file(),
        resolved.declaredName() + "$" + spelling));
  }

  private static boolean inheritedMemberHit(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile superclass,
      String superTypeName,
      String simpleName,
      String subclassPackage,
      boolean requireStaticEligible) {
    for (SourceMetadataScannerState.TypeInfo member
        : SourceMetadataScanner.typeDeclarations(superclass)) {
      if (!simpleName.equals(member.name())) {
        continue;
      }
      if (!scanner.typeContaining(superclass, member.start())
          .equals(superTypeName + "$" + simpleName)) {
        continue;
      }
      if (requireStaticEligible
          && !WildcardBindingSuppliers.staticEligible(superclass, member)) {
        continue;
      }
      if (isInheritedIntoPackage(scanner, superclass, member, subclassPackage)) {
        return true;
      }
    }
    return false;
  }


  /**
   * R18-8/R19/R21-6: the head-qualified reading of a dotted spelling
   * (JLS 6.5.2 — the FIRST segment resolved as a type in scope beats
   * the package reading): the standard-precedence head consult, then
   * the same-package ambiguity abstention, then the
   * type-import-on-demand candidates (unique ⇒ the direct-member
   * walk; more than one ⇒ abstain). EMPTY means no type reading
   * exists — the caller's package reading runs.
   */
  private static java.util.Optional<TypeResolution> headQualifiedResolution(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String level,
      String spelling,
      java.util.Set<String> inProgress) {
    int firstDot = spelling.indexOf('.');
    String head = spelling.substring(0, firstDot);
    TypeResolution headResolution =
        fullUniverseTypeFileInner(scanner, file, level, head, inProgress);
    if (headResolution.abstain()) {
      return java.util.Optional.of(TypeResolution.abstainOf());
    }
    if (headResolution.resolved() != null) {
      return java.util.Optional.of(qualifiedMemberWalk(
          scanner, headResolution.resolved(), spelling.substring(firstDot + 1)));
    }
    // R19: an AMBIGUOUS head (duplicate same-package top-level types)
    // is distinguished from a missing head — the package reading
    // must not run over a name javac could not bind.
    if (samePackageTopLevelDeclarations(scanner, file, head).size() > 1) {
      return java.util.Optional.of(TypeResolution.abstainOf());
    }
    // R21-6: the TYPE-IMPORT-ON-DEMAND packages supply the head
    // BEFORE the package reading; the on-demand rung sits BELOW
    // single-type imports and same-package types, which the head
    // consult above already resolved.
    java.util.List<ResolvedType> onDemandHeads =
        onDemandHeadCandidates(scanner, file, head);
    if (onDemandHeads.size() > 1) {
      return java.util.Optional.of(TypeResolution.abstainOf());
    }
    if (onDemandHeads.size() == 1) {
      return java.util.Optional.of(qualifiedMemberWalk(
          scanner, onDemandHeads.get(0), spelling.substring(firstDot + 1)));
    }
    // R22: a DECLARED BINARY head under an on-demand package is
    // present-but-unenumerable — ABSTAIN, never the package reading
    // over a decoy (a source package-Base would mask the binary
    // type's inherited shadow).
    if (onDemandBinaryHeadPresent(scanner, file, head)) {
      return java.util.Optional.of(TypeResolution.abstainOf());
    }
    return java.util.Optional.empty();
  }

  /**
   * R21-6: the file's TYPE-IMPORT-ON-DEMAND packages (JLS 7.5.2) —
   * the WHOLE dotted package captured (the group includes the segment
   * repetition; a first-segment-only capture made the consult a
   * silent no-op for multi-segment packages, the round-21 review
   * fold-1). The importer's OWN package is skipped (same-package
   * types were the earlier rung; an on-demand of the importer's own
   * package imports nothing new, JLS 6.4.1).
   */
  private static java.util.Set<String> onDemandImportPackages(
      SourceMetadataScannerState.SourceFile file) {
    String masked =
        SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
    java.util.regex.Matcher onDemand = java.util.regex.Pattern
        .compile("(?m)\\bimport\\s+"
            + "([\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*)"
            + "((?:\\s*\\.\\s*[\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*)*)"
            + "\\s*\\.\\s*\\*\\s*;")
        .matcher(masked);
    java.util.Set<String> packages = new java.util.LinkedHashSet<>();
    while (onDemand.find()) {
      String imported =
          (onDemand.group(1) + onDemand.group(2)).replaceAll("\\s+", "");
      if (!imported.equals(file.packageName())) {
        packages.add(imported);
      }
    }
    return packages;
  }

  /**
   * R22: a DECLARED BINARY input supplies the head's classfile under
   * one of the on-demand packages (`other/Outer.class`) — the head
   * exists but its members are UNENUMERABLE to the source member
   * walk, so the head consult ABSTAINS (fail-closed: never fall to
   * the package reading over a decoy and miss an inherited shadow).
   * FOUND and UNREADABLE both count as present; only a confirmed
   * absence in EVERY entry lets the consult continue.
   */
  private static boolean onDemandBinaryHeadPresent(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String head) {
    AnalysisContext context = scanner.context;
    if (context.applicationClasses() == null
        && (context.dependencyClasspath() == null
            || context.dependencyClasspath().isEmpty())) {
      return false;
    }
    for (String importedPackage : onDemandImportPackages(file)) {
      String relative = importedPackage.replace('.', '/') + "/" + head + ".class";
      java.util.List<Path> media = new ArrayList<>();
      if (context.applicationClasses() != null) {
        media.add(context.applicationClasses());
      }
      if (context.dependencyClasspath() != null) {
        media.addAll(context.dependencyClasspath());
      }
      for (Path entry : media) {
        BinaryLookup state = binaryEntryState(entry, relative);
        if (state == BinaryLookup.FOUND || state == BinaryLookup.UNREADABLE) {
          return true;
        }
      }
    }
    return false;
  }

  /**
   * R21-6: the top-level types of the head's simple name supplied by
   * the file's TYPE-IMPORT-ON-DEMAND packages (JLS 7.5.2). The
   * importer's OWN package is skipped — same-package types were the
   * head consult's earlier rung (and an on-demand of the importer's
   * own package imports nothing new, JLS 6.4.1). The STATIC
   * on-demand form (member types) is a documented residual.
   */
  private static java.util.List<ResolvedType> onDemandHeadCandidates(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String head) {
    java.util.List<ResolvedType> candidates = new ArrayList<>();
    String masked =
        SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
    java.util.regex.Matcher onDemand = java.util.regex.Pattern
        .compile("(?m)\\bimport\\s+"
            + "([\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*)"
            + "((?:\\s*\\.\\s*[\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*)*)"
            + "\\s*\\.\\s*\\*\\s*;")
        .matcher(masked);
    java.util.Set<String> packages = onDemandImportPackages(file);
    for (String importedPackage : packages) {
      for (SourceMetadataScannerState.SourceFile walked : walkedSources(scanner)) {
        if (!walked.packageName().equals(importedPackage)) {
          continue;
        }
        for (SourceMetadataScannerState.TypeInfo type
            : SourceMetadataScanner.typeDeclarations(walked)) {
          // fold-2: only an ACCESSIBLE (public) top-level type is
          // imported from another package (JLS 6.6.1/7.5.2 — the
          // packageBranch R2-5 gate precedent); a package-private
          // namesake is never a candidate, never a fabricated head.
          if (head.equals(type.name()) && !isNested(walked, type)
              && WildcardBindingSuppliers.isPublic(walked, type)) {
            candidates.add(new ResolvedType(
                walked, scanner.typeContaining(walked, type.start())));
          }
        }
      }
    }
    return candidates;
  }

  /**
   * R18-8: the tail of a head-qualified spelling walks DIRECT member
   * types level by level (`Outer.Base` with Outer resolved ⇒ Base must
   * be declared inside Outer). A segment that is no direct member is
   * the failure of the type reading — noneOf (the package reading was
   * already excluded by the head resolving as a type; fabricating a
   * package hit there would be a false DEFINITE).
   */
  private static TypeResolution qualifiedMemberWalk(
      SourceMetadataScanner scanner, ResolvedType head, String remaining) {
    String declared = head.declaredName();
    SourceMetadataScannerState.SourceFile file = head.file();
    for (String segment : remaining.split("\\.")) {
      boolean found = false;
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(file)) {
        if (segment.equals(type.name())
            && scanner.typeContaining(file, type.start())
                .equals(declared + "$" + segment)) {
          declared = declared + "$" + segment;
          found = true;
          break;
        }
      }
      if (!found) {
        return TypeResolution.noneOf();
      }
    }
    return TypeResolution.hitOf(new ResolvedType(file, declared));
  }

  /**
   * R18-10: the STRUCTURAL dotted form of a declared ($-form) name —
   * the package is kept VERBATIM (a directory literally named `a$b`
   * is package `a$b`, never `a.b`), and only the NESTING separators
   * convert `$`→`.`. A blanket replace conflated a literal-`$`
   * package with a dotted one and fabricated resolutions.
   */
  private static String dottedFormOf(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo type) {
    // R19: the dotted form is built from the DECLARATION CONTAINMENT
    // CHAIN — each level's identifier VERBATIM (a literal `$` inside
    // one identifier is preserved: a top-level `Outer$Base` stays
    // `Outer$Base`), only the nesting JOINS become dots.
    List<String> chain = new ArrayList<>();
    chain.add(type.name());
    SourceMetadataScannerState.TypeInfo current = type;
    while (true) {
      SourceMetadataScannerState.TypeInfo innermost = null;
      for (SourceMetadataScannerState.TypeInfo candidate
          : SourceMetadataScanner.typeDeclarations(file)) {
        if (candidate.start() < current.start()
            && current.start() < candidate.end()
            && (innermost == null || candidate.start() > innermost.start())) {
          innermost = candidate;
        }
      }
      if (innermost == null) {
        break;
      }
      chain.add(innermost.name());
      current = innermost;
    }
    java.util.Collections.reverse(chain);
    String pkg = file.packageName();
    return (pkg.isBlank() ? "" : pkg + ".") + String.join(".", chain);
  }

  /**
   * R21: the count of walked declarations matching one qualified
   * spelling — above one is the AMBIGUOUS qualified name (duplicate
   * declared roots), which callers must distinguish from a missing
   * one and ABSTAIN (never a fall-through to a package/binary
   * reading that fabricates a verdict).
   */
  static int qualifiedDeclarationCount(
      SourceMetadataScanner scanner, String qualified) {
    int count = 0;
    for (SourceMetadataScannerState.SourceFile walked : walkedSources(scanner)) {
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(walked)) {
        if (dottedFormOf(walked, type).equals(qualified)) {
          count++;
          break;
        }
      }
    }
    return count;
  }

  /**
   * R19: the same-package TOP-LEVEL declarations of a simple name —
   * the shared collector behind {@link #resolveSamePackageUnique}: a
   * count above one is the AMBIGUOUS head (duplicate same-package
   * types), which the dotted-name head consult must distinguish from
   * a missing head and ABSTAIN (never fall through to the package
   * reading and fabricate a canonical verdict).
   */
  private static List<String> samePackageTopLevelDeclarations(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName) {
    List<String> matches = new ArrayList<>();
    for (SourceMetadataScannerState.SourceFile walked : walkedSources(scanner)) {
      if (!walked.packageName().equals(file.packageName())) {
        continue;
      }
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(walked)) {
        if (simpleName.equals(type.name()) && !isNested(walked, type)) {
          matches.add(scanner.typeContaining(walked, type.start()));
        }
      }
    }
    return matches;
  }

  /**
   * The EXACT qualified match — unique ⇒ present; ZERO or DUPLICATE ⇒
   * empty (the CR-…6963 uniqueness abstention: both a miss and a
   * walk-order ambiguity abstain, never a first-match verdict). Nested
   * declarations match on their exact dotted spelling (the CR-…209
   * widening); the simple-name form stays top-level-only.
   */
  static Optional<SourceMetadataScannerState.SourceFile>
      resolveQualified(SourceMetadataScanner scanner, String qualified) {
    List<SourceMetadataScannerState.SourceFile> matches = new ArrayList<>();
    for (SourceMetadataScannerState.SourceFile walked : walkedSources(scanner)) {
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(walked)) {
        // R20: the SOURCE-spelling match is the DOTTED FORM ONLY — a
        // spelling written `Outer$Base` in Java source is a LITERAL
        // identifier name, never the nested `Outer.Base` (the $-form
        // is the internal binary name; internal lookups never route
        // through this predicate).
        if (dottedFormOf(walked, type).equals(qualified)) {
          matches.add(walked);
          break;
        }
      }
    }
    return matches.size() == 1 ? Optional.of(matches.get(0)) : Optional.empty();
  }

  private static Optional<SourceMetadataScannerState.SourceFile>
      resolveSamePackageUnique(
          SourceMetadataScanner scanner,
          SourceMetadataScannerState.SourceFile file,
          String simpleName) {
    List<String> matches = samePackageTopLevelDeclarations(scanner, file, simpleName);
    if (matches.size() != 1) {
      return Optional.empty();
    }
    return resolveQualified(scanner, matches.get(0));
  }

  /**
   * The walked file's declared name ($-form) for the resolved
   * superclass spelling — matched with dot/dollar tolerance; nested
   * declarations match on exact dotted spellings (CR-…209), the
   * simple-name form stays top-level-only.
   */
  static String declaredNameOf(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile superclass,
      String spelling) {
    // R2-4: the simple-name fallback applies ONLY to unqualified
    // spellings — a qualified `other.Holder.Child` must match its exact
    // dotted declaration, never an earlier top-level `other.Child`.
    boolean unqualified = spelling.indexOf('.') < 0;
    String simple = unqualified ? spelling : null;
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(superclass)) {
      String declared = scanner.typeContaining(superclass, type.start());
      // R20: the source-spelling match is the DOTTED FORM ONLY (the
      // $-form is internal; a source `Outer$Base` never names the
      // nested `Outer.Base`).
      if (spelling.equals(dottedFormOf(superclass, type))
          || (simple != null && !isNested(superclass, type)
              && simple.equals(type.name()))) {
        return declared;
      }
    }
    return null;
  }

  /**
   * The JLS 8.2 inheritance visibility of one superclass member into
   * the subclass's package (the ISR receipt, carried verbatim) — with
   * the CR-…6988 fold: a member declared by an INTERFACE is implicitly
   * public (JLS 9.x), accessible without an explicit modifier;
   * package-private CLASS members stay excluded.
   */
  static boolean isInheritedIntoPackage(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile superFile,
      SourceMetadataScannerState.TypeInfo member,
      String subclassPackage) {
    String annotations = scanner.typeAnnotationBlock(superFile, member.start());
    if (SourceMetadataScanner.hasModifier(annotations, "private")) {
      return false;
    }
    if (SourceMetadataScanner.hasModifier(annotations, "public")
        || SourceMetadataScanner.hasModifier(annotations, "protected")) {
      return true;
    }
    if (declaringKind(superFile, member).equals("interface")) {
      return true;
    }
    return superFile.packageName().equals(subclassPackage);
  }

  /**
   * The kind of the type DIRECTLY enclosing one member declaration —
   * the deepest qualifying encloser (the greatest start), not the
   * outermost (the fresh-eyes MAJOR-2 fix: at nesting depth >= 2 the
   * first match in source order is an ancestor, and an
   * interface-enclosed member read through its class ancestor missed
   * the JLS 9.x implicit-public rule).
   */
  static String declaringKind(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo member) {
    SourceMetadataScannerState.TypeInfo deepest = null;
    for (SourceMetadataScannerState.TypeInfo outer
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (outer.start() < member.start() && member.start() < outer.end()
          && (deepest == null || outer.start() > deepest.start())) {
        deepest = outer;
      }
    }
    return deepest == null ? "" : deepest.kind();
  }

  // ------------------------------------------------------------------
  // The binary universe (rung 5 + the health gates).
  // ------------------------------------------------------------------

  /**
   * True when a same-package classfile for the simple name exists on
   * the DECLARED binary inputs (SPIKE-1: a same-package classfile
   * binds over an on-demand import). Undeclared inputs are
   * declared-absent (PLAN-264 §1a).
   */
  /**
   * The rung-5 TRI-STATE (the round-7 GROUP O fix): any entry FOUND ⇒
   * SHADOWED (definite beats abstention within the rung); no FOUND and
   * any UNREADABLE entry ⇒ UNPROVABLE (a PROVEN over an unreadable
   * shadow consult is the CR-…197 class — the deep-unreadability the
   * root-only health gate cannot see); all ABSENT ⇒ PROVEN_CANONICAL.
   */
  static WildcardBindingResolution.Verdict binaryUniverseVerdict(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName) {
    // R18-11: ONE pass reads every entry's state ONCE — any FOUND ⇒
    // SHADOWED (definite beats abstention; a classfile appearing
    // between two reads can no longer slip through), else any
    // UNREADABLE ⇒ UNPROVABLE (the failure rides the fact-level
    // slot), else PROVEN.
    String relative = (file.packageName().isBlank()
        ? "" : file.packageName().replace('.', '/') + "/") + simpleName + ".class";
    AnalysisContext context = scanner.context;
    java.util.List<Path> media = new ArrayList<>();
    if (context.applicationClasses() != null) {
      media.add(context.applicationClasses());
    }
    media.addAll(context.dependencyClasspath());
    boolean anyUnreadable = false;
    for (Path entry : media) {
      BinaryLookup state = binaryEntryState(entry, relative);
      if (state == BinaryLookup.FOUND) {
        return WildcardBindingResolution.Verdict.SHADOWED;
      }
      if (state == BinaryLookup.UNREADABLE) {
        anyUnreadable = true;
      }
    }
    if (anyUnreadable) {
      scanner.lastBinaryLookupFailure = relative;
      return WildcardBindingResolution.Verdict.UNPROVABLE;
    }
    return WildcardBindingResolution.Verdict.PROVEN_CANONICAL;
  }

  static boolean binaryUniverseDeclares(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName) {
    String relative = (file.packageName().isBlank()
        ? "" : file.packageName().replace('.', '/') + "/")
        + simpleName + ".class";
    AnalysisContext context = scanner.context;
    // CR-…197: an UNREADABLE lookup never reads as a confirmed shadow
    // (the boolean would call it absent and PROVE the binding) — the
    // caller degrades through the health gate instead.
    if (context.applicationClasses() != null
        && binaryEntryState(context.applicationClasses(), relative)
            == BinaryLookup.FOUND) {
      return true;
    }
    for (Path entry : context.dependencyClasspath()) {
      if (binaryEntryState(entry, relative) == BinaryLookup.FOUND) {
        return true;
      }
    }
    return false;
  }

  /** The tri-state outcome of one binary lookup (CR-…197). */
  enum BinaryLookup { FOUND, ABSENT, UNREADABLE }

  /**
   * The tri-state lookup of one relative classfile on one declared
   * binary entry (CR-…197): FOUND when present, ABSENT when the entry
   * is enumerable and the child is provably missing, UNREADABLE when
   * the lookup itself failed (an inaccessible child directory, an
   * unopenable jar) — the distinction the boolean
   * {@code dependencyContains} cannot express (it reads an unreadable
   * child as absent).
   */
    /**
   * The R2-9/R7-16 ancestor discrimination: an unreadable link in the
   * child's chain (or an unreadable child itself) means the lookup
   * FAILED — never a confirmed absence (Files.isRegularFile reads
   * inaccessible children as plain false). The walk decides BOTTOM-UP
   * and only at a level whose PARENT is traversable
   * (readable+executable) — only then is exists() authoritative (an
   * unsearchable parent makes exists() fail closed for EXISTING
   * entries, the unreachable-child shape): a truly missing level under
   * a traversable parent is ABSENT (the e2e's missing package dir); an
   * existing-but-unreachable level is UNREADABLE (the child-000 and
   * unreadable-package shapes). NULL when the chain is clear.
   */
  private static BinaryLookup binaryAncestorWalk(Path entry, Path child) {
    // R10-10: the ENTRY's own searchability gates every child lookup —
    // a readable-but-unsearchable root makes exists() fail closed for
    // EXISTING children (their probe: exists() and notExists() both
    // false), which is a lookup FAILURE, never an absence.
    if (!Files.isReadable(entry) || !Files.isExecutable(entry)) {
      if (!Files.exists(entry) && Files.notExists(entry)) {
        return BinaryLookup.ABSENT;
      }
      return BinaryLookup.UNREADABLE;
    }
    for (Path level = child; level != null && !level.equals(entry);
        level = level.getParent()) {
      if (Files.isReadable(level)) {
        continue;
      }
      Path parent = level.getParent();
      if (parent != null
          && !(Files.isReadable(parent) && Files.isExecutable(parent))) {
        // the level is unreachable THROUGH its parent — the parent decides
        continue;
      }
      // R18-12: confirmed absence requires notExists — exists() false
      // AND notExists() false means the probe was undeterminable: the
      // lookup FAILED, never confirmed absent.
      if (!Files.exists(level) && Files.notExists(level)) {
        return BinaryLookup.ABSENT;
      }
      return BinaryLookup.UNREADABLE;
    }
    return null;
  }

static BinaryLookup binaryEntryState(Path entry, String relative) {
    // R11-7/R12: the existence probe is PARENT-AWARE — an entry behind
    // an existing-but-unsearchable parent makes exists() fail without
    // proving absence (their probe: exists() and notExists() both
    // false). A traversable parent plus a missing entry is ABSENT; an
    // unsearchable parent is the lookup FAILURE.
    if (!Files.exists(entry)) {
      // R19: an undeterminable ENTRY (exists() and notExists() both
      // false — the declared entry itself is an inaccessible symlink
      // target) is the lookup FAILURE before the ancestor walk runs;
      // a searchable parent never turns it into a confirmed absence.
      if (!Files.notExists(entry)) {
        return BinaryLookup.UNREADABLE;
      }
      // R13: the NEAREST EXISTING ANCESTOR decides — an unsearchable
      // ancestor at ANY depth makes the missing entry unprovable (its
      // children cannot be stat'd); a fully traversable chain plus a
      // missing entry is the confirmed ABSENCE.
      Path ancestor = entry.getParent();
      while (ancestor != null) {
        if (Files.exists(ancestor)) {
          return Files.isReadable(ancestor) && Files.isExecutable(ancestor)
              ? BinaryLookup.ABSENT : BinaryLookup.UNREADABLE;
        }
        if (!Files.notExists(ancestor)) {
          return BinaryLookup.UNREADABLE;
        }
        ancestor = ancestor.getParent();
      }
      return BinaryLookup.ABSENT;
    }
    if (Files.isDirectory(entry)) {
      Path child = entry.resolve(relative);
      BinaryLookup walked = binaryAncestorWalk(entry, child);
      if (walked != null) {
        return walked;
      }
      try {
        if (Files.isRegularFile(child)) {
          return BinaryLookup.FOUND;
        }
        return Files.notExists(child) ? BinaryLookup.ABSENT : BinaryLookup.UNREADABLE;
      } catch (java.security.AccessControlException
          | UnsupportedOperationException error) {
        return BinaryLookup.UNREADABLE;
      }
    }
    // R10-11: the archive contract is FORMAT-based, never
    // extension-based — a readable .zip is consulted exactly like a
    // .jar (the health gate's jarReadable ignores the extension; a
    // non-archive file fails the ZipFile open ⇒ UNREADABLE).
    try (ZipFile archive = new ZipFile(entry.toFile())) {
      return archive.getEntry(relative) != null
          ? BinaryLookup.FOUND : BinaryLookup.ABSENT;
    } catch (IOException error) {
      return BinaryLookup.UNREADABLE;
    }
  }

  /**
   * The boolean projection for the FOUND question (rung 5): an
   * UNREADABLE lookup must NOT read as a confirmed shadow — the
   * rung-5 consult abstains on it (see {@link #binaryUniverseDeclares}).
   */
  static boolean binaryEntryDeclares(Path entry, String relative) {
    return binaryEntryState(entry, relative) == BinaryLookup.FOUND;
  }

  /**
   * True when one declared binary entry is READABLE and enumerable
   * (the CR-…197 fix): an existing directory must be readable; a jar
   * must open. An ABSENT entry is declared-absent (enumerable — §1a).
   * R7-16: an UNREADABLE lookup never reads as a confirmed shadow —
   * the caller degrades to UNPROVABLE and the failure rides the
   * per-adjudication fact-level slot (unreadable_binary_lookup), not
   * this root-level health enumeration.
   */
  static boolean binaryEntryEnumerable(Path entry) {
    if (!Files.exists(entry)) {
      return true;
    }
    if (Files.isDirectory(entry)) {
      // R10-10: the probe matches the walk — a root that is not both
      // READABLE and SEARCHABLE (executable) cannot enumerate its
      // children (the round-9 probe: exists() fails closed under an
      // unsearchable root); deeper unreadability rides the
      // per-adjudication fact-level slot.
      try {
        return Files.isReadable(entry) && Files.isExecutable(entry);
      } catch (java.security.AccessControlException
          | UnsupportedOperationException error) {
        return false;
      }
    }
    return jarReadable(entry);
  }

  static boolean jarReadable(Path entry) {
    try (ZipFile archive = new ZipFile(entry.toFile())) {
      return archive.size() >= 0;
    } catch (IOException error) {
      return false;
    }
  }

  /**
   * The health-gate REASONS for one adjudication's evidence channel
   * (CR-…954, the fact-level propagation): the missing declared roots,
   * the unparsed declared files, and the unreadable binary inputs —
   * EMPTY when the universe is healthy. Fact-level by the PLAN-264
   * GROUP D ruling: a scan-global diagnostic would block DEFINITE
   * promotion for the WHOLE scan (`isUnique` requires empty
   * diagnostics) and a missing out-of-scope root is common in
   * production-only checkouts — the wholesale downgrade is the
   * owner-flagged escalation, not the default.
   */
  static List<String> universeHealthReasons(SourceMetadataScanner scanner) {
    List<String> reasons = new ArrayList<>();
    // R7-16 (round-9 fold): the DEEP lookup failure the root-level
    // checks above cannot see rides the same fact-level channel — the
    // per-adjudication slot set by the rung-5 tri-state.
    if (scanner.lastBinaryLookupFailure != null) {
      reasons.add("unreadable_binary_lookup:" + scanner.lastBinaryLookupFailure);
    }
    AdvisoryDeclaredRootWalk walk = scanner.declaredRootWalk();
    for (String root : walk.missingDeclaredRoots()) {
      reasons.add("missing_declared_root:" + root);
    }
    for (String file : walk.unparsedDeclaredFiles()) {
      reasons.add("unparsed_declared_file:" + file);
    }
    // MINOR-4 fold: the binary reasons are collected INDEPENDENTLY of
    // applicationClasses (a null applicationClasses with an unreadable
    // dependency entry still reports).
    AnalysisContext context = scanner.context;
    if (context.applicationClasses() != null
        && Files.exists(context.applicationClasses())
        && !binaryEntryEnumerable(context.applicationClasses())) {
      reasons.add("unreadable_binary_input:" + context.applicationClasses());
    }
    for (Path entry : context.dependencyClasspath()) {
      if (Files.exists(entry) && !binaryEntryEnumerable(entry)) {
        reasons.add("unreadable_binary_input:" + entry);
      }
    }
    return List.copyOf(reasons);
  }

  /**
   * The rung-6 competing-supplier consult (delegated to
   * {@link WildcardBindingSuppliers} — the PMD split; behavior
   * identical).
   */
  static boolean competingSupplierPresent(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName,
      Set<String> canonical) {
    return WildcardBindingSuppliers.competingSupplierPresent(
        scanner, file, simpleName, canonical);
  }

  // ------------------------------------------------------------------
  // Shared walk/file helpers.
  // ------------------------------------------------------------------

  static List<SourceMetadataScannerState.SourceFile> walkedSources(
      SourceMetadataScanner scanner) {
    List<SourceMetadataScannerState.SourceFile> result = new ArrayList<>();
    for (List<AdvisoryDeclaredRootWalk.WalkedFile> files
        : scanner.declaredRootWalk().walked().values()) {
      for (AdvisoryDeclaredRootWalk.WalkedFile file : files) {
        result.add(file.source());
      }
    }
    return result;
  }

  static boolean isNested(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo type) {
    return SourceMetadataScanner.typeDeclarations(file).stream()
        .anyMatch(outer ->
            outer.start() < type.start() && type.start() < outer.end());
  }

  private static boolean unresolvableChain(String owner) {
    // GROUP F: the `$digit` name regex is GONE — a `$digit` segment in
    // an owner string can only be a DECLARED name (local classes carry
    // the ordinal in the TypeInfo chain and are caught by the
    // declaration-based isLocalType defense; anonymous positions carry
    // the ANONYMOUS_OWNER marker, kept below).
    return owner == null || owner.isBlank()
        || SourceMetadataScanner.isAnonymousOwner(owner)
        || owner.contains("$" + SourceMetadataScanner.ANONYMOUS_OWNER);
  }

  private static boolean samePhysicalFile(
      SourceMetadataScannerState.SourceFile first,
      SourceMetadataScannerState.SourceFile second) {
    return first == second
        || first.path().toAbsolutePath().normalize()
            .equals(second.path().toAbsolutePath().normalize());
  }

  private WildcardBindingUniverse() {}
}
