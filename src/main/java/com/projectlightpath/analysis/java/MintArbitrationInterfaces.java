package com.projectlightpath.analysis.java;

  /**
 * The mint arbiter's DIRECT-SUPERINTERFACE arm with its clause
 * parsing, extracted from {@link MintArbitrationHolders} as a
 * PMD-forced placement change (PR #370 round-7 gates: the GodClass
 * metric's WMC threshold; behavior identical, receipted in the commit
 * message per the AGENTS placement rule).
 *
 * <p>The family answers whether a DIRECT superinterface of the holder
 * (JLS 8.1.5) declares an accessible static member type the import
 * binds: the implements-clause parse (TYPE_USE annotation stripping,
 * the permits-aware clause end), the same-CU top-level resolution
 * (the secondary-interface shape), the fail-closed unknowns
 * (unresolvable or classpath-resolved-but-out-of-scan interfaces
 * veto), and the member check shared with the inherited arms.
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
    // fail-open hole). When the holder carries no implements clause,
    // the extends clause IS the superinterface list (for a CLASS
    // holder the first extends name is the superclass — already
    // walked by the inherited arm — so the class-holder fallback
    // re-checks the superclass's member types, decline-idempotent).
    // OCR round 6 (finding 2): the implements index is captured
    // once (the double lookup re-scanned the whole header).
    int implementsIndex =
        SourceMetadataScanner.topLevelKeywordIndex(header, "implements");
    int clauseIndex = implementsIndex;
    if (clauseIndex < 0) {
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
    for (String rawSpelling : SourceMetadataScanner.typeNames(
        header.substring(from, end))) {
      java.util.Optional<Boolean> verdict = oneSuperinterfaceSpellingBinds(
          scanner, requestingFile, holderFile, rawSpelling, simpleName,
          failClosedOnUnknown);
      if (verdict.isPresent()) {
        return verdict.orElseThrow();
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
  private static java.util.Optional<Boolean> oneSuperinterfaceSpellingBinds(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile requestingFile,
      SourceMetadataScannerState.SourceFile holderFile,
      String rawSpelling, String simpleName,
      boolean failClosedOnUnknown) {
    // CodeRabbit round 6 (thread 5005511704): a TYPE_USE annotation
    // on the interface (implements @Tag Markers) stays in the clause
    // spelling and resolves to nothing — strip leading annotations
    // (qualified names, balanced argument parentheses) first.
    String spelling = stripLeadingTypeAnnotations(rawSpelling);
    if (spelling.isEmpty()) {
      return java.util.Optional.empty();
    }
    // CodeRabbit round 7 (thread 5009133079): the holder's OWN
    // compilation unit resolves FIRST (JLS 6.4.1 precedence) — the
    // delegated resolver's same-package arm sees only primary type
    // names, so a SECONDARY top-level interface in the holder's
    // file would otherwise never resolve. SINGLE-LEVEL scope: the
    // member check sees only types IMMEDIATELY owned by the
    // same-unit interface — its own superinterface-inherited
    // members are the receipted house residual (the multi-level
    // chain residual, PLAN-302).
    java.util.Optional<String> sameUnit =
        sameCompilationUnitTopLevelName(holderFile, spelling);
    if (sameUnit.isPresent()) {
      String unitTypeName = sameUnit.orElseThrow();
      return java.util.Optional.of(
          MintArbitrationHolders.inheritedMemberDeclarationBinds(
              scanner, requestingFile, holderFile, unitTypeName, simpleName));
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
      return failClosedOnUnknown
          ? java.util.Optional.of(Boolean.TRUE)
          : java.util.Optional.empty();
    }
    String typeName = interfaceTypeName.orElseThrow();
    // Round 7 follow-through: the delegated resolver can succeed
    // against the CLASSPATH (java.io.Serializable) while the
    // selectedTypeFile walk sees only scanned files — a resolved
    // but OUT-OF-SCAN interface still leaves the inherited members
    // unknown: fail-closed veto (the same receipted over-decline).
    java.util.Optional<SourceMetadataScannerState.SourceFile> interfaceFile =
        InheritedSuperclassResolution.selectedTypeFile(scanner, typeName);
    if (interfaceFile.isEmpty()) {
      return failClosedOnUnknown
          ? java.util.Optional.of(Boolean.TRUE)
          : java.util.Optional.empty();
    }
    return java.util.Optional.of(
        MintArbitrationHolders.inheritedMemberDeclarationBinds(
            scanner, requestingFile, interfaceFile.orElseThrow(),
            typeName, simpleName));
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
   * Strips LEADING TYPE_USE annotations from one clause spelling
   * (CodeRabbit round 6, thread 5005511704): the annotation grammar
   * is a qualified name with optional balanced-parenthesis arguments
   * ({@code @Tag}, {@code @a.b.Tag}, {@code @Tag(x = 1)}), possibly
   * repeated, followed by whitespace. Token-level arithmetic on the
   * already-masked clause text — the typeNames clause parse is
   * already textual, and the residual (an annotation argument
   * containing an unbalanced paren inside a masked literal) cannot
   * survive the mask.
   */
  private static String stripLeadingTypeAnnotations(String spelling) {
    String text = spelling.strip();
    while (text.startsWith("@")) {
      text = text.substring(consumeOneTypeAnnotation(text)).strip();
    }
    return text;
  }

  /**
   * Consumes ONE leading type annotation (the {@code @} plus its
   * qualified name, optional whitespace, and optional balanced-paren
   * argument list — OCR round 3, finding 5: whitespace between the
   * name and the arguments is legal, JLS 3), returning the index
   * after it.
   */
  private static int consumeOneTypeAnnotation(String text) {
    int index = 1;
    index = consumeQualifiedName(text, index);
    index = consumeAsciiWhitespace(text, index);
    if (index < text.length() && text.charAt(index) == '(') {
      index = consumeBalancedParentheses(text, index);
    }
    return index;
  }

  /** Consumes a dotted qualified name of identifier segments (code points). */
  private static int consumeQualifiedName(String text, int index) {
    while (index < text.length()) {
      if (Character.isJavaIdentifierPart(text.codePointAt(index))) {
        index += Character.charCount(text.codePointAt(index));
      } else if (text.charAt(index) == '.'
          && index + 1 < text.length()
          && Character.isJavaIdentifierPart(text.codePointAt(index + 1))) {
        index++;
      } else {
        return index;
      }
    }
    return index;
  }

  /** Consumes ASCII whitespace (space, tab, newline, CR, form feed). */
  private static int consumeAsciiWhitespace(String text, int index) {
    while (index < text.length()
        && (text.charAt(index) == ' ' || text.charAt(index) == '\t'
            || text.charAt(index) == '\n' || text.charAt(index) == '\r'
            || text.charAt(index) == '\f')) {
      index++;
    }
    return index;
  }

  /**
   * Consumes one balanced-parenthesis argument list from the clause
   * text starting at the opening paren, returning the index AFTER the
   * matching close (or the text end — a malformed annotation on a
   * non-compiling file consumes the rest, fail-closed for the strip).
   */
  private static int consumeBalancedParentheses(String text, int index) {
    int depth = 0;
    do {
      if (text.charAt(index) == '(') {
        depth++;
      } else if (text.charAt(index) == ')') {
        depth--;
      }
      index++;
    } while (index < text.length() && depth > 0);
    return index;
  }

}
