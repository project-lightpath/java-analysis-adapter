package com.projectlightpath.analysis.java;

/**
 * The mint arbiter's DIRECT-SUPERINTERFACE arm with its clause
 * parsing, extracted from {@link MintArbitrationHolders} as a
 * PMD-forced placement change (PR #370 round-7 gates: the GodClass
 * metric's WMC threshold; behavior identical, receipted in the commit
 * message per the AGENTS placement rule).
 *
 * <p>The family answers whether a DIRECT superinterface of a holder
 * (JLS 8.1.5) declares an accessible static member type the import
 * binds: the implements-clause parse (TYPE_USE annotation stripping,
 * the permits-aware clause end), the same-CU top-level resolution
 * (the secondary-interface shape), the fail-closed unknowns
 * (unresolvable or classpath-resolved-but-out-of-scan interfaces
 * veto), and the member check shared with the inherited arms. The
 * owner-chain wrapper (CodeRabbit reply 5018916905) consults every
 * positionally-enclosing level for the REQUESTING owner — the
 * holder-side single-static-import consults stay single-level (JLS
 * 7.5.4 imports members of the NAMED type only).
 */
final class MintArbitrationInterfaces {

  private MintArbitrationInterfaces() {}

  /**
   * CodeRabbit round 5 (thread 5005062225): whether a DIRECT
   * SUPERINTERFACE of the holder declares an ACCESSIBLE STATIC member
   * type of the simple name that a single-static import binds (JLS
   * 8.1.5 — member types are inherited from implemented interfaces;
   * interface members are implicitly public static, JLS §9). DIRECT
   * clauses only, one level — the AGENTS-documented house residual
   * (multi-level chains, the clause tail after the first name)
   * stands. An UNRESOLVABLE interface, and a RESOLVED but
   * OUT-OF-SCAN one (the classpath), both leave the inherited
   * members UNKNOWN: fail-closed VETO — the same treatment the
   * extends arm applies (OCR round 4, finding 1; the receipted
   * over-decline covers the implements-Serializable shape).
   */
  static boolean directSuperinterfaceMemberTypeBinds(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile requestingFile,
      SourceMetadataScannerState.SourceFile holderFile,
      String holder, String simpleName) {
    return directSuperinterfaceMemberTypeBinds(
        scanner, requestingFile, holderFile, holder, simpleName, true);
  }

  /**
   * CodeRabbit reply 5018916905 (thread 5010699464): the OWNER-side
   * consult walks the {@code $}-chain — the zeroth level (the owner
   * itself, today's exact call) plus every positionally-enclosing
   * level's implements clause, the SAME guard and loop shape
   * {@link InheritedMemberNames#inheritedMemberTypeNames} uses for the
   * extends arm. Member types a class inherits from its DIRECT
   * superinterfaces (JLS 8.1.5) are in scope throughout its body
   * INCLUDING nested class bodies (JLS 6.3), so a
   * {@code class Host implements foreign.Markers} puts
   * {@code foreign.Markers.Inject} in scope in {@code Host.Inner}.
   * Per level: DIRECT clauses only, one level (the AGENTS-documented
   * house residual stands); {@code failClosedOnUnknown = false} at
   * EVERY level (the round-8 owner-side policy extends to enclosing
   * levels — a classpath-implements ENCLOSING owner keeps its admits,
   * the Serializable-everywhere shape; only RESOLVED in-scan
   * interfaces contribute a veto). Any level's veto short-circuits;
   * the OR over levels is order-independent (no memo, no cross-level
   * state).
   */
  static boolean ownerChainSuperinterfaceMemberTypeBinds(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String owner, String simpleName) {
    if (directSuperinterfaceMemberTypeBinds(
        scanner, file, file, owner, simpleName, false)) {
      return true;
    }
    int cursor = owner.length();
    while (true) {
      int dollar = owner.lastIndexOf('$', cursor - 1);
      if (dollar < 0) {
        return false;
      }
      String enclosing = owner.substring(0, dollar);
      if (InheritedMemberNames.positionallyEncloses(
          scanner, file, owner, enclosing)
          && directSuperinterfaceMemberTypeBinds(
              scanner, file, file, enclosing, simpleName, false)) {
        return true;
      }
      cursor = dollar;
    }
  }

  /**
   * OCR round 8 (finding 2): the owner-side conjunct (c) consult
   * passes {@code failClosedOnUnknown = false} — a requesting owner
   * that implements a CLASSPATH interface (Serializable — everywhere
   * in real code) must not be blanket-declined from the wildcard
   * path; only RESOLVED in-scan interfaces contribute (their members
   * provably win per JLS 8.1.5). The HOLDER-side arms keep the
   * fail-closed veto (an unknown holder-side interface makes the
   * IMPORT's binding unprovable — a different question).
   */
  static boolean directSuperinterfaceMemberTypeBinds(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile requestingFile,
      SourceMetadataScannerState.SourceFile holderFile,
      String holder, String simpleName,
      boolean failClosedOnUnknown) {
    String header = SourceMetadataScanner.maskStringLiterals(
        SourceMetadataScanner.typeHeader(holderFile, holder));
    // OCR round 3 (finding 2): an INTERFACE holder declares its
    // superinterfaces via the EXTENDS clause — an implements-only
    // read misses interface Holder extends A, B entirely (a
    // fail-open hole). OCR round 11 (thread 5020529415): the
    // extends-clause fallback is restricted to INTERFACE holders —
    // a CLASS holder's extends clause names its SUPERCLASS, whose
    // member types are walked by the inherited arm with the
    // HOLDER's inheritance restrictions (a package-private member
    // type is NOT inherited cross-package, JLS 8.2); treating it as
    // a superinterface candidate here bypassed that restriction and
    // false-vetoed a field-only import (the bot's exact repro).
    // OCR round 6 (finding 2): the implements index is captured
    // once (the double lookup re-scanned the whole header).
    int implementsIndex =
        SourceMetadataScanner.topLevelKeywordIndex(header, "implements");
    int clauseIndex = implementsIndex;
    if (clauseIndex < 0
        && holderIsInterfaceKind(scanner, holderFile, holder)) {
      clauseIndex = SourceMetadataScanner.topLevelKeywordIndex(header, "extends");
    }
    if (clauseIndex < 0) {
      return false;
    }
    int from = clauseIndex
        + (implementsIndex >= 0 ? "implements".length() : "extends".length());
    int permitsIndex =
        SourceMetadataScanner.keywordIndexAfter(header, "permits", from);
    int end = permitsIndex >= 0 ? permitsIndex : header.length();
    // CodeRabbit round 9 (thread 5012615008): ONLY a veto (true) ends
    // the scan — a resolved interface that did not bind, and an
    // unknown under the non-fail-closed owner consult, both CONTINUE
    // to the later spellings (the former early-exit skipped them).
    for (String rawSpelling : SourceMetadataScanner.typeNames(
        header.substring(from, end))) {
      if (oneSuperinterfaceSpellingBinds(
          scanner, requestingFile, holderFile, holder, rawSpelling, simpleName,
          failClosedOnUnknown)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Whether the holder's own declaration renders interface kind (the
   * round-11 fallback gate — a CLASS's extends clause names its
   * superclass, not a superinterface).
   */
  private static boolean holderIsInterfaceKind(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile holderFile,
      String holder) {
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(holderFile)) {
      if (holder.equals(scanner.typeContaining(holderFile, type.start()))
          && "interface".equals(type.kind())) {
        return true;
      }
    }
    return false;
  }

  /**
   * One implements/extends-clause spelling's verdict: TRUE (the
   * interface — or its unknown-ness, under the fail-closed flag —
   * vetoes), FALSE (a RESOLVED in-scan interface whose member check
   * declined — full knowledge, no veto), or EMPTY (skip: a blank
   * spelling, or an unknown interface under the non-fail-closed
   * owner-side consult). The per-spelling receipts live inline.
   */
  private static boolean oneSuperinterfaceSpellingBinds(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile requestingFile,
      SourceMetadataScannerState.SourceFile holderFile,
      String holder, String rawSpelling, String simpleName,
      boolean failClosedOnUnknown) {
    // CodeRabbit round 6 (thread 5005511704): a TYPE_USE annotation
    // on the interface (implements @Tag Markers) stays in the clause
    // spelling and resolves to nothing — strip leading annotations
    // (qualified names, balanced argument parentheses) first.
    String spelling = MintArbitrationClauseParsing.stripLeadingTypeAnnotations(rawSpelling);
    if (spelling.isEmpty()) {
      return false;
    }
    // CodeRabbit round 7 (thread 5009133079): the holder's OWN
    // compilation unit resolves FIRST (JLS 6.4.1 precedence:
    // same-CU types beat same-package ones, so a namesake in both
    // scopes selects the same-CU declaration — the delegated
    // resolver's same-package arm, secondary-aware since the R6
    // widening, cannot encode that precedence by itself).
    // SINGLE-LEVEL scope: the
    // member check sees only types IMMEDIATELY owned by the
    // same-unit interface — its own superinterface-inherited
    // members are the receipted house residual (the multi-level
    // chain residual, PLAN-302).
    // CodeRabbit round 10 (thread 5019093853): the owner's ENCLOSING
    // member interface shadows the top-level namesake (JLS 6.3/6.4.1)
    // — resolve the enclosing scope FIRST: for holder demo.Outer$Host,
    // a member type Markers of demo.Outer wins over the top-level
    // demo.Markers. Only when no enclosing member matches does the
    // top-level lookup run (the same-compilation-unit precedence).
    java.util.Optional<String> enclosing =
        enclosingMemberTypeName(scanner, holderFile, holder, spelling);
    if (enclosing.isPresent()) {
      return MintArbitrationHolders.inheritedMemberDeclarationBinds(
          scanner, requestingFile, holderFile, enclosing.orElseThrow(), simpleName);
    }
    java.util.Optional<String> sameUnit =
        sameCompilationUnitTopLevelName(holderFile, spelling);
    if (sameUnit.isPresent()) {
      String unitTypeName = sameUnit.orElseThrow();
      return MintArbitrationHolders.inheritedMemberDeclarationBinds(
          scanner, requestingFile, holderFile, unitTypeName, simpleName);
    }
    // CodeRabbit round 14 (thread 5026446853): a DOTTED same-unit
    // spelling (implements Outer.Markers, uppercase-initial) resolves
    // to its nested declaration identity — the delegated resolver
    // raw-returns lowercase-initial dotted spellings only, so this
    // shape fell through every arm and the owner-side consult
    // skipped (a false DEFINITE). Same precedence point as the
    // top-level helper (JLS 6.4.1: same-CU beats imports).
    java.util.Optional<String> sameUnitNested =
        sameCompilationUnitNestedName(scanner, holderFile, holder, spelling);
    if (sameUnitNested.isPresent()) {
      String nestedRendering = sameUnitNested.orElseThrow();
      return MintArbitrationHolders.inheritedMemberDeclarationBinds(
          scanner, requestingFile, holderFile, nestedRendering, simpleName);
    }
    java.util.Optional<String> interfaceTypeName =
        scanner.resolveReferenceType(spelling, holderFile);
    if (interfaceTypeName.isEmpty()) {
      // CodeRabbit round 7 (thread 5009133079): an UNRESOLVABLE
      // direct superinterface leaves the holder's inherited member
      // types UNKNOWN — fail-closed: the wildcard admit declines
      // (the unresolved-holder veto precedent). Receipted
      // over-decline: the common implements-Serializable shape
      // declines too — decline-direction, same class. The
      // OWNER-side consult (round 8, finding 2) skips instead.
      return failClosedOnUnknown;
    }
    String typeName = interfaceTypeName.orElseThrow();
    // Round 7 follow-through: the delegated resolver can succeed
    // against the CLASSPATH (java.io.Serializable) while the
    // selectedTypeFile walk sees only scanned files — a resolved
    // but OUT-OF-SCAN interface still leaves the inherited members
    // unknown: fail-closed veto (the same receipted over-decline).
    // CodeRabbit round 11 (thread 5020529438): a NESTED interface's
    // resolved spelling is DOT-qualified (foreign.Outer.Markers)
    // while the declaring-file identity renders $-joined
    // (foreign.Outer$Markers) — selectedTypeFile (typeName equality)
    // missed it. CodeRabbit thread 5021480179: the SHARED
    // declaring-file rule (raw-or-join-normalized,
    // DeclaringFileResolution.declaringFilesOfType — the same
    // single "$ rule" the holder arm and selectedTypeFile consult),
    // so a $-named top-level interface matches VERBATIM too; the
    // FIRST match in files() order (the former break-outer order).
    java.util.List<DeclaringFileResolution.DeclaringFileMatch> matches =
        DeclaringFileResolution.declaringFilesOfType(scanner, typeName);
    if (matches.isEmpty()) {
      return failClosedOnUnknown;
    }
    // OCR loop continuation (k415, revision 4): a DUPLICATE declaring
    // file (two files rendering the same identity — illegal input, or
    // LEGAL literal-$ coexistence input via the raw-or-join rule)
    // vetoes fail-closed — the family standard (holderMemberTypeCanBind
    // and inheritedMemberTypeBindsFromHolder carry the same guard). A
    // first-match take could miss a namesake in the second file and
    // false-ADMIT. The owner-side failClosedOnUnknown=false policy
    // skips UNKNOWN interfaces; a duplicate is resolved-in-scan twice,
    // so the veto is consistent there.
    if (matches.size() > 1) {
      return true;
    }
    return MintArbitrationHolders.inheritedMemberDeclarationBinds(
        scanner, requestingFile, matches.get(0).file(),
        matches.get(0).rendering(), simpleName);
  }

  /**
   * The ENCLOSING member type of the given simple spelling (CodeRabbit
   * round 10, thread 5019093853; reply 5021480202): walks the holder's
   * {@code $}-chain from the INNERMOST enclosing level outward
   * (JLS 6.4.1 shadowing selects the innermost namesake; the former
   * outermost-first walk could select an outer interface over an inner
   * one that declares the namesake), checking each enclosing
   * level's DIRECTLY DECLARED member types for the spelling (JLS
   * 6.3/6.4.1 — an enclosing member interface shadows the top-level
   * namesake within the owner's scope). RESIDUAL, receipted (the
   * fresh-eyes round-13 pass, finding 4): a member type an enclosing
   * level INHERITS (rather than declares) stays in scope at the inner
   * level by JLS 6.3 and is NOT seen here — the consult then falls
   * through to the top-level lookup, the false-ADMIT direction; a
   * follow-up candidate (PLAN-302's multi-level inheritance chain
   * residual class). CodeRabbit round 14 (thread 5026446857): a
   * literal {@code $} in a TOP-LEVEL class name produces no phantom
   * enclosing level — every candidate level requires
   * {@link InheritedMemberNames#positionallyEncloses} (the K147
   * discipline, one guard for every walk). Returns the {@code $}-rendered qualified name
   * ({@code demo.Outer$Markers}) or empty when no enclosing level
   * declares it.
   */
  private static java.util.Optional<String> enclosingMemberTypeName(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile holderFile,
      String holder, String spelling) {
    int dollar = holder.lastIndexOf('$');
    while (dollar >= 0) {
      String level = holder.substring(0, dollar);
      // CodeRabbit round 14 (thread 5026446857): a literal $ in a
      // TOP-LEVEL class name (class Outer$Host) must not produce a
      // phantom enclosing level — require positional enclosure (the
      // same guard the inherited-names and owner-chain walks carry,
      // the K147 discipline, one guard for every walk) before the
      // level is consulted; non-enclosing levels continue the
      // innermost-first walk.
      if (!InheritedMemberNames.positionallyEncloses(
          scanner, holderFile, holder, level)) {
        dollar = holder.lastIndexOf('$', dollar - 1);
        continue;
      }
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(holderFile)) {
        if (spelling.equals(type.name())
            && (level + "$" + spelling)
                .equals(scanner.typeContaining(holderFile, type.start()))) {
          return java.util.Optional.of(level + "$" + spelling);
        }
      }
      dollar = holder.lastIndexOf('$', dollar - 1);
    }
    return java.util.Optional.empty();
  }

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
   * first qualifier, only {@code level$<spelling ($-joined)>} can
   * match (the top-level namesake never consults past it).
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
      String qualifierRendering = level + "$" + firstQualifier;
      String expected = level + "$" + spelling.replace('.', '$');
      boolean qualifierDeclared = false;
      boolean expectedDeclared = false;
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(holderFile)) {
        String rendering = scanner.typeContaining(holderFile, type.start());
        if (qualifierRendering.equals(rendering)) {
          qualifierDeclared = true;
        }
        if (expected.equals(rendering)) {
          expectedDeclared = true;
        }
      }
      if (expectedDeclared) {
        return java.util.Optional.of(expected);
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
