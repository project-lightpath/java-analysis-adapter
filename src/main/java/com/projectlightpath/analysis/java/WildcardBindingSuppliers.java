package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Issue #320 — the T-5 tier of the #264 from-scratch decomposition
 * (PLAN-320): the single-static-import KIND GATE and rung 6's
 * static-on-demand supplier consult — split from
 * {@link WildcardBindingUniverse} at the PMD thresholds (the
 * reference's ISR split precedent; behavior identical, placement
 * documented per AGENTS).
 *
 * <p>The kind tri-state for {@code import static P.N;} (the P-k1..P-k21
 * javac receipts, pinned Temurin 17.0.21.1+2):
 * <ul>
 * <li>{@link StaticImportKind#TYPE} when P's enumerable hierarchy
 *     supplies an importer-accessible, static-eligible member TYPE
 *     named N — direct, or single-level inherited into P's own
 *     package (never the lexical enclosing walk, R4-3; JLS 8.5
 *     hiding is access-independent, P-k11: a declared member that
 *     fails either discipline cuts the inherited supply);</li>
 * <li>{@link StaticImportKind#NON_TYPE} when the import provably
 *     displaces no type: an accessible static FIELD of the name (a
 *     field or METHOD import never shadows a type, P-k1b/P-k1c),
 *     or NO member of the name at all in the verifiably flat
 *     hierarchy (P-k8: javac errors at the import LINE only — the
 *     site's binding stays verifiable — the P-k20/P-k21 extension
 *     to the rejected-candidate-only shapes);</li>
 * <li>{@link StaticImportKind#UNKNOWN} — the ABSTENTION, never a
 *     NON_TYPE fall-through past a live uncertainty — when the
 *     prefix is unresolvable or ambiguous over the declared
 *     universe, a declared member type fails the
 *     accessibility/eligibility discipline with no field escape,
 *     or the hierarchy is unenumerable (implements, multi-name
 *     extends, an unresolvable superclass, a resolved superclass
 *     with its own clauses — the R18-7 deeper-hierarchy rule).</li>
 * </ul>
 *
 * <p>Fail-closed divergences from the reference (receipted in
 * PLAN-320 §6): duplicate member-type declarations (illegal Java,
 * scanned textually) abstain here where the reference's anyMatch
 * answers TYPE.
 */
final class WildcardBindingSuppliers {

  /**
   * The kind of one single-static import's member (the tri-state):
   * TYPE (an importer-accessible, static-eligible member type —
   * direct or single-level inherited), NON_TYPE (an accessible
   * static field, a method, or a names-nothing import — none
   * displaces a type), UNKNOWN (the abstention — unresolvable or
   * ambiguous prefix, failing declared member, unenumerable
   * hierarchy). The TYPE answer travels with its member
   * declaration in the {@link KindDecision} sibling.
   */
  enum StaticImportKind { TYPE, NON_TYPE, UNKNOWN }

  // ------------------------------------------------------------------
  // The single-static-import kind consult.
  // ------------------------------------------------------------------

  /**
   * One kind consult's answer plus the TYPE case's member
   * declaration: the guard-less entries' recursion is bounded by
   * the first {@code fullUniverseTypeFile} guard entry (a revisit
   * arrives as UNKNOWN, never a crash).
   */
  record KindDecision(StaticImportKind kind,
      WildcardBindingUniverse.ResolvedType declaration) {

    static KindDecision of(StaticImportKind kind) {
      return new KindDecision(kind, null);
    }
  }

  /** The guard-less entry-gate consult (bounded by the first guard entry). */
  static KindDecision singleStaticImportKindDecision(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String prefix,
      String simpleName) {
    return singleStaticImportKindDecisionResolving(scanner, file, prefix,
        simpleName, null);
  }

  /**
   * The resolving decision (the CodeRabbit round-2 fold on #350,
   * PLAN-320 §9c): the inherited consult threads the resolution
   * guard through {@code prefixHierarchyKind} into
   * {@code fullUniverseTypeFile} (the recursion edge becomes the
   * abstention, R10-9's resolving form), and the TYPE case CARRIES
   * the member's ACTUAL declaring ResolvedType (the R11-6 semantics
   * moved in from the deleted staticImportMemberResolution — the
   * extends arm consumes it without a second superclass lookup, and
   * the entry gate compares DECLARATION IDENTITIES, never import
   * spellings).
   */
  static KindDecision singleStaticImportKindDecisionResolving(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String prefix,
      String simpleName,
      Set<String> inProgress) {
    WildcardBindingUniverse.ResolvedType prefixType =
        WildcardBindingUniverse.resolveDotted(scanner, prefix);
    if (prefixType == null) {
      return KindDecision.of(StaticImportKind.UNKNOWN);
    }
    String importerPackage = file.packageName();
    // The CodeRabbit round on #350 (P-k22): JLS 7.5.3/7.5.4 require
    // the NAMED TYPE itself to be accessible — a package-private
    // holder cross-package errors the import line ("Holder is not
    // public in p") and the kind gate must abstain, never classify
    // its members. Every ENCLOSING level is checked (the
    // importableToImporter discipline reused per level; the
    // same-CU private-nesting shape abstains fail-closed with the
    // member-TYPE arm's own discipline).
    if (!prefixAccessibleToImporter(
            prefixType.file(), prefixType.declarationStart(),
            importerPackage)) {
      return KindDecision.of(StaticImportKind.UNKNOWN);
    }
    List<SourceMetadataScannerState.TypeInfo> memberTypes =
        memberTypesOfName(prefixType.file(), prefixType.declaredName(),
            prefixType.declarationStart(), simpleName);
    if (memberTypes.size() > 1) {
      // Illegal Java (scanned textually past the duplicate): the
      // fail-closed divergence from the reference's anyMatch.
      return KindDecision.of(StaticImportKind.UNKNOWN);
    }
    if (memberTypes.size() == 1) {
      // The CodeRabbit round-17 R17-2/3/4 sibling-sweep fold
      // (PLAN-321 §33.2, the T-5 kind gate's DIRECT-MEMBER arm —
      // the round-1 review's :127-157 mirror): the immediate-edge
      // validation runs BEFORE the TYPE mint — an error-typed
      // hierarchy edge (final, cyclic, kind-incompatible,
      // unpermitted-sealed, non-sealed-over-ordinary) answers
      // UNKNOWN, never a DEFINITE TYPE minted over the illegal
      // hierarchy. The A6 binary-superclass exemption and the
      // A3(ii) no-extends modifier check ride the same helper the
      // supplier lanes use.
      if (!directMemberEdgeValid(scanner, prefixType, inProgress)) {
        return KindDecision.of(StaticImportKind.UNKNOWN);
      }
      SourceMetadataScannerState.TypeInfo member = memberTypes.get(0);
      if (importableToImporter(prefixType.file(), member, importerPackage)
          && staticEligible(prefixType.file(), member)) {
        // The merge of #349: the kind gate's walk-side gates consume
        // the declaration POSITIONALLY (typeKind matches
        // type.start() == declarationStart) — the member's own
        // start rides, never the render-only -1 form.
        return new KindDecision(StaticImportKind.TYPE,
            new WildcardBindingUniverse.ResolvedType(
                prefixType.file(),
                prefixType.declaredName() + "$" + simpleName,
                member.start()));
      }
      // The import line errors (P-k6a/k6b) unless an accessible
      // static FIELD of the name imports cleanly beside the failing
      // member type (the P7 shape: the field never displaces the
      // type binding).
      return KindDecision.of(
          accessibleStaticFieldOnPrefix(scanner, prefixType.file(),
              prefixType.declaredName(), simpleName, importerPackage)
                  ? StaticImportKind.NON_TYPE : StaticImportKind.UNKNOWN);
    }
    // No DIRECT member type: the prefix's own HIERARCHY first
    // (R4-3 — never the lexical enclosing walk). The CodeRabbit
    // round on #350 (P-k23): a field does NOT hide an inherited
    // member TYPE (separate namespaces) — `Parent { public
    // @interface Path }` + `Holder extends Parent { public static
    // int Path }` imports BOTH, and the TYPE binds in type
    // contexts (javap: Lp/Parent$Path). The early field return
    // here minted NON_TYPE over a live inherited type; the field
    // consult remains only the branch-3 escape (where the declared
    // member type's JLS 8.5 hiding DETERMINATELY cuts the chain).
    KindDecision inherited = prefixHierarchyKindResolving(scanner,
        prefixType, simpleName, importerPackage, inProgress);
    if (inherited.kind() == StaticImportKind.TYPE
        && inherited.declaration() == null) {
      // Defense-in-depth: the inherited TYPE must carry its
      // declaration; without it the identity rules cannot run.
      return KindDecision.of(StaticImportKind.UNKNOWN);
    }
    return inherited;
  }

  /**
   * The prefix's single-level inherited consult: TYPE on an
   * inherited-into-the-prefix-package AND importer-accessible AND
   * static-eligible member type; UNKNOWN on the unenumerable shapes
   * (implements, multi-name extends, an unresolvable superclass, a
   * resolved superclass with its own clauses — the R18-7
   * deeper-hierarchy rule, never a NON_TYPE fall-through past a
   * live second level); NON_TYPE on the verifiably flat,
   * member-free hierarchy.
   */
  private static KindDecision prefixHierarchyKindResolving(
      SourceMetadataScanner scanner,
      WildcardBindingUniverse.ResolvedType prefixType,
      String simpleName,
      String importerPackage,
      Set<String> inProgress) {
    // The #351 item-20 / B9 identity read: the resolved prefix's
    // declarationStart is in hand — never re-resolve the header by
    // name render (a literal-$ collision picks the wrong
    // declaration).
    // The round-23 T3 fold (thread 5043574304): the clause read is
    // FACTS-FIRST (clauseOfFactsOrTextual) — a legal escaped
    // {@code \u0065xtends} spelling (JLS 3.3 folds before lexing,
    // parseErrorsInHeader == 0) is real to javac but invisible to
    // the textual keyword scan, and the clause-less textual read
    // fell through to the NON_TYPE clear (a fail-open over a legal
    // shape; the RED cell r23t3-escaped-inherited). The textual
    // read stays as the facts == null fallback.
    ExtendsClauseParse clause = clauseOfFactsOrTextual(prefixType);
    if (!clause.hasExtends()) {
      // The review-B A.4 fold: the blank-package retention rides
      // the KIND lane too — a single-static import of an
      // unnamed-package type (import static Outer.Inner.CONST)
      // is javac-invalid (JLS 7.5.1/7.5.3); the kind consult
      // answers UNKNOWN, never a TYPE mint over the invalid
      // import line.
      if (prefixType.file().packageName().isBlank()) {
        return KindDecision.of(StaticImportKind.UNKNOWN);
      }
      // The round-17 A3(ii)/R17-4 fold: non-sealed with no extends
      // clause fails closed (UNKNOWN), never a NON_TYPE clear; the
      // plain and implements-only shapes are unchanged.
      if (WildcardBindingUniverse.declaresNonSealed(
              prefixType.file(), prefixType.declarationStart())) {
        return KindDecision.of(StaticImportKind.UNKNOWN);
      }
      return clause.implementsClause()
          ? KindDecision.of(StaticImportKind.UNKNOWN)
          : KindDecision.of(StaticImportKind.NON_TYPE);
    }
    // The T-4 uniform empty-slice rule: an empty or unparseable
    // slice is never a fabricated "no hierarchy" clear.
    if (!clause.parseable() || !clause.singleName()
        || clause.implementsClause()) {
      return KindDecision.of(StaticImportKind.UNKNOWN);
    }
    WildcardBindingUniverse.TypeResolution superResolution =
        WildcardBindingUniverse.fullUniverseTypeFile(scanner,
            prefixType.file(), prefixType.declaredName(),
            clause.names().get(0), inProgress);
    if (superResolution.abstain() || superResolution.resolved() == null) {
      return KindDecision.of(StaticImportKind.UNKNOWN);
    }
    WildcardBindingUniverse.ResolvedType resolved =
        superResolution.resolved();
    // The CodeRabbit round-15 sibling-sweep fold (PLAN-321 §31.3/
    // §31.4, the plan-review amendment 2): the SAME accessibility
    // and kind gates as onDemandSupplierPresent — the T-5 kind
    // gate's copy of the superclass resolution must never mint a
    // TYPE or a NON_TYPE clear over an error-typed hierarchy (an
    // inaccessible cross-package superclass errors the PREFIX's
    // CU at the extends site — the prefix-package argument, the
    // amendment-1 discipline).
    if (!prefixAccessibleToImporter(
            resolved.file(), resolved.declarationStart(),
            prefixType.file().packageName())) {
      return KindDecision.of(StaticImportKind.UNKNOWN);
    }
    // The CodeRabbit round-14 R14-1 fold (PLAN-321 §30.1): the
    // FINAL-superclass gate BEFORE the inherited-member lookup —
    // a final superclass makes the hierarchy error-typed; the kind
    // is UNKNOWN (never a TYPE minted over the illegal hierarchy,
    // never a NON_TYPE clear). The comment-stripped prefix — the
    // gate's own masking discipline.
    if (WildcardBindingUniverse.superclassIsFinal(
            resolved.file(), resolved.declarationStart())) {
      return KindDecision.of(StaticImportKind.UNKNOWN);
    }
    // The round-15 R15-4 fold: the SYMMETRIC kind pairing — an
    // incompatible extends target (either direction) errors the
    // CU; the kind is UNKNOWN.
    if (!WildcardBindingUniverse.compatibleSuperclassKind(
            WildcardBindingUniverse.typeKind(prefixType),
            WildcardBindingUniverse.typeKind(resolved))) {
      return KindDecision.of(StaticImportKind.UNKNOWN);
    }
    // The CodeRabbit round-17 R17-3 fold (thread 5011238093, "Apply
    // the same validation in prefixHierarchyKindResolving"): the
    // cyclic-pair + sealed-permits consults — the same
    // supplierEdgeValid predicate the supplier lanes run; an
    // invalid edge is UNKNOWN, never a TYPE minted nor a NON_TYPE
    // clear over the error-typed hierarchy.
    if (!WildcardBindingUniverse.supplierEdgeValid(scanner, prefixType,
            resolved, inProgress)) {
      return KindDecision.of(StaticImportKind.UNKNOWN);
    }
    List<SourceMetadataScannerState.TypeInfo> inheritedTypes =
        memberTypesOfName(resolved.file(), resolved.declaredName(),
            resolved.declarationStart(), simpleName);
    if (inheritedTypes.size() > 1) {
      return KindDecision.of(StaticImportKind.UNKNOWN);
    }
    if (inheritedTypes.size() == 1) {
      SourceMetadataScannerState.TypeInfo member = inheritedTypes.get(0);
      if (InheritedSuperclassResolution.isInheritedIntoPackage(scanner,
              resolved.file(), member, prefixType.file().packageName())
          && importableToImporter(resolved.file(), member, importerPackage)
          && staticEligible(resolved.file(), member)) {
        // The #349-merge discipline, same as the direct member arm:
        // the inherited member's POSITIONAL start rides.
        return new KindDecision(StaticImportKind.TYPE,
            new WildcardBindingUniverse.ResolvedType(resolved.file(),
                resolved.declaredName() + "$" + simpleName,
                member.start()));
      }
      // A declared member that fails the discipline cuts the
      // inherited supply (JLS 8.5, P-k11) — the field escape is the
      // prefix's OWN accessible static field only.
      return KindDecision.of(
          accessibleStaticFieldOnPrefix(scanner, prefixType.file(),
              prefixType.declaredName(), simpleName, importerPackage)
                  ? StaticImportKind.NON_TYPE : StaticImportKind.UNKNOWN);
    }
    // The #351 item-20 / B9 identity read (the resolved superclass's
    // own header, at its declarationStart).
    // The round-23 T3 fold (thread 5043574304), the bot's named
    // site: the ancestor's clause PRESENCE consult is FACTS-FIRST —
    // any extends OR implements entry retains (an interface
    // ancestor's extends ride implementsEntries, the kind-paired
    // representation fact), and a header PARSE error retains too (a
    // facts arm clearing NON_TYPE over parseErrorsInHeader > 0
    // would be a NEW fail-open). The textual keyword scan —
    // escaped-keyword-blind — stays as the facts == null fallback.
    PermitsAstIndex.TypeFacts superFacts =
        WildcardBindingUniverse.parsedFactsAt(
            resolved.file(), resolved.declarationStart());
    if (superFacts != null) {
      return superFacts.parseErrorsInHeader() > 0
          || superFacts.extendsClause() != null
          || !superFacts.implementsEntries().isEmpty()
          ? KindDecision.of(StaticImportKind.UNKNOWN)
          : KindDecision.of(StaticImportKind.NON_TYPE);
    }
    String superHeader = SourceMetadataScanner.maskStringLiterals(
        WildcardBindingUniverse.headerAtDeclaration(
            resolved.file(), resolved.declarationStart()));
    if (WildcardBindingUniverse.topLevelKeywordIndex(superHeader,
            "extends", 0) >= 0
        || WildcardBindingUniverse.topLevelKeywordIndex(superHeader,
            "implements", 0) >= 0) {
      return KindDecision.of(StaticImportKind.UNKNOWN);
    }
    return KindDecision.of(StaticImportKind.NON_TYPE);
  }

  /**
   * The member TYPES of the name declared DIRECTLY on one declared
   * level ({@code typeContaining == declared + "$" + name}), in
   * declaration order — the callers' count discipline (duplicates
   * are illegal Java, scanned textually). The CodeRabbit round-9
   * R9-2 fold (thread 5003807142): the render equality PLUS the
   * resolved-declaration positional identity — a local class's
   * {@code $}-ordinal render can string-equal a literal-{@code $}
   * top-level name and its members are NOT the resolved type's
   * members (the #349 discipline, mirroring
   * {@link WildcardBindingUniverse#directMembersOf}).
   */
  static List<SourceMetadataScannerState.TypeInfo> memberTypesOfName(
      SourceMetadataScannerState.SourceFile file,
      String declared,
      int ownerDeclarationStart,
      String simpleName) {
    List<SourceMetadataScannerState.TypeInfo> matches = new ArrayList<>();
    for (SourceMetadataScannerState.TypeInfo member
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (simpleName.equals(member.name())
          && SourceMetadataScanner.typeContaining(file, member.start())
              .equals(declared + "$" + simpleName)
          && WildcardBindingUniverse.isDirectMemberOf(
              file, member, declared, ownerDeclarationStart)) {
        matches.add(member);
      }
    }
    return matches;
  }

  /**
   * The import-site accessibility discipline (the GROUP H predicate,
   * P1/P7/P9): private never; public always; interface-declared
   * members always (JLS 9.x implicit-public); protected and
   * package-private only within their own package (a cross-package
   * protected member type is not importable by ANY importer,
   * subclass or not).
   */
  private static boolean importableToImporter(
      SourceMetadataScannerState.SourceFile typeFile,
      SourceMetadataScannerState.TypeInfo member,
      String importerPackage) {
    String annotations =
        SourceMetadataScanner.typeAnnotationBlock(typeFile, member.start());
    if (SourceMetadataScanner.hasModifier(annotations, "private")) {
      return false;
    }
    if (SourceMetadataScanner.hasModifier(annotations, "public")) {
      return true;
    }
    if (declaringKind(typeFile, member).equals("interface")) {
      return true;
    }
    return typeFile.packageName().equals(importerPackage);
  }

  /**
   * True when the PREFIX type's whole containment chain is
   * accessible to the importer (each level through the
   * importableToImporter discipline — the P-k22 receipt).
   */
  // T-6 (#321): widened private → package-private — a
  // visibility-only change so WildcardBindingUniverse's qualified
  // head consult REUSES this lane-tested discipline (the P-k22
  // gate; behavior identical; the placement documented per AGENTS).
  static boolean prefixAccessibleToImporter(
      SourceMetadataScannerState.SourceFile file,
      int declarationStart,
      String importerPackage) {
    // The round-11 R11-2 fold (thread 5005389859): IDENTITY
    // selection — the resolved declarationStart, never the first
    // render match (a local's `$`-ordinal render string-equals a
    // literal-`$` type's render; the accessibility verdict must
    // read the declaration the resolution actually chose — the
    // #349 discipline).
    SourceMetadataScannerState.TypeInfo level = null;
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (type.start() == declarationStart) {
        level = type;
        break;
      }
    }
    if (level == null) {
      return false;
    }
    SourceMetadataScannerState.TypeInfo current = level;
    while (current != null) {
      if (!importableToImporter(file, current, importerPackage)) {
        return false;
      }
      current = innermostEnclosing(file, current);
    }
    return true;
  }

  /**
   * The INNERMOST declaration directly enclosing one type (the
   * declaringKind walk), or NULL at the top level.
   */
  private static SourceMetadataScannerState.TypeInfo innermostEnclosing(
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
    return deepest;
  }

  /**
   * Static-import eligibility (P2c): an explicitly static member, an
   * interface/enum/record member, or a member enclosed by an
   * interface — all implicitly static (JLS 8.10/9.5). An
   * enum/record-ENCLOSED plain member class is NOT eligible (the
   * P-k14 javac receipt: {@code cannot find symbol}).
   */
  static boolean staticEligible(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo member) {
    String annotations =
        SourceMetadataScanner.typeAnnotationBlock(file, member.start());
    if (SourceMetadataScanner.hasModifier(annotations, "static")) {
      return true;
    }
    String kind = member.kind();
    if ("interface".equals(kind) || "enum".equals(kind)
        || "record".equals(kind)) {
      return true;
    }
    return declaringKind(file, member).equals("interface");
  }

  /**
   * The kind of the type DIRECTLY enclosing one member declaration
   * (the innermost declaration containing it, never a same-CU
   * namesake).
   */
  static String declaringKind(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo member) {
    SourceMetadataScannerState.TypeInfo deepest =
        innermostEnclosing(file, member);
    return deepest == null ? "" : deepest.kind();
  }

  /**
   * True when the prefix declares a DIRECT static FIELD of the name
   * that is importable by the importer (public or same-package; the
   * P2/P7 receipts: the field imports cleanly and never shadows a
   * type). The scan is position-checked through the scanner's own
   * enclosing-type consult — a nested class's field never leaks —
   * and confined to {@code static} statements ending at a
   * semicolon.
   */
  private static boolean accessibleStaticFieldOnPrefix(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile typeFile,
      String declared,
      String simpleName,
      String importerPackage) {
    String masked =
        SourceMetadataScannerFileExtracts.of(typeFile).literalMaskedSource();
    // R21-3: the keyword with JAVA-IDENTIFIER boundaries — `\b`
    // treats `$` as a non-word char, so `R$static` matched; the
    // javaJavaIdentifierPart lookarounds keep `$` inside the
    // identifier and the instance field never reads as static.
    Matcher statements = Pattern
        .compile("(?<![\\p{javaJavaIdentifierPart}])static"
            + "(?![\\p{javaJavaIdentifierPart}])")
        .matcher(masked);
    while (statements.find()) {
      int staticAt = statements.start();
      int statementEnd = masked.indexOf(';', staticAt);
      if (statementEnd < 0) {
        continue;
      }
      // fold-4: the field name with JAVA-IDENTIFIER boundaries (the
      // same lookarounds as the keyword — `x$Path` is one identifier).
      Matcher fieldName = Pattern
          .compile("(?<![\\p{javaJavaIdentifierPart}])"
              + Pattern.quote(simpleName)
              + "(?![\\p{javaJavaIdentifierPart}])")
          .matcher(masked.substring(staticAt, statementEnd));
      // The fresh-eyes round: EVERY occurrence of the name in the
      // statement is a declarator candidate — the first may be a
      // TYPE position (`static Path Path;`), and a later declarator
      // (`static Path x = 1, Path;`) must not be lost to it.
      boolean declaratorFound = false;
      while (fieldName.find() && !declaratorFound) {
        int nameAt = staticAt + fieldName.start();
        if (!isDeclaratorName(masked, nameAt, simpleName.length())) {
          continue;
        }
        declaratorFound = declaratorCandidateQualifies(masked, scanner,
            typeFile, declared, simpleName, importerPackage, staticAt,
            nameAt);
      }
      if (!declaratorFound) {
        continue;
      }
      // A qualifying declarator ends the consult affirmatively
      // (the fresh-eyes extraction's missing return — restored).
      return true;
    }
    return false;
  }

  /**
   * The per-occurrence declarator check (the fresh-eyes extraction
   * — behavior identical to the former inline tail): the candidate
   * must carry a clean segment prefix, sit on the declared level at
   * member depth, and read an accessibility modifier TOKEN list
   * that admits the importer.
   */
  private static boolean declaratorCandidateQualifies(
      String masked,
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile typeFile,
      String declared,
      String simpleName,
      String importerPackage,
      int staticAt,
      int nameAt) {
    // R10-5: the declaration splits at paren-depth-zero,
    // brace-tracked commas — a declarator name's SEGMENT prefix
    // must carry no `=`/`(` outside annotation groups (an
    // assignment inside another declarator's initializer is never
    // a declarator).
    // The analysis-chain follow-up on the R-k26 thread (4987756561,
    // PLAN-320 §9e): every boundary/window below reads
    // ANNOTATION-MASKED text — the mask is LENGTH-PRESERVING
    // (each annotation group becomes spaces), so the indices
    // (staticAt, nameAt) still align. On raw text the boundary
    // scan (last `;`/`{`/`}` before `static`) stopped INSIDE a
    // BEFORE-`static` annotation (`public @SuppressWarnings(
    // {"unused"}) static int Path = 1;` — the argument list's `}`
    // truncated the modifier window and dropped the `public`,
    // degrading a javac-clean import to UNPROVABLE — the cell 17c
    // RED). The `){` walk and the segment checks read the same
    // mask; only the annotation-containment loop below keeps the
    // RAW text (it needs the real `@` positions, and its
    // statementStart comes from the mask — the indices align).
    String annotationMasked = maskAnnotationGroups(masked);
    int statementStart = Math.max(annotationMasked.lastIndexOf(';', staticAt) + 1,
        Math.max(annotationMasked.lastIndexOf('{', staticAt) + 1,
            annotationMasked.lastIndexOf('}', staticAt) + 1));
    // The CodeRabbit round-3 fold (#350, PLAN-320 §9d; probe P-k31):
    // a candidate INSIDE an annotation group's argument list
    // (`@Flag(value = Path, other = 2) int x;` — the P-k25 comma
    // terminator passes the name check and the truncated-prefix
    // strip erases the rejecting `(`) is an imported-constant
    // REFERENCE, never a declarator — javac errors the import
    // (cannot find symbol: static Path). The group's extent is
    // computed on the FULL masked source (the group may extend
    // PAST nameAt — exactly the reject case; string literals are
    // space-masked so their parens/@ cannot miscount); a group
    // ENDING before nameAt leaves the candidate eligible (the
    // cells 17/17b completed-annotation shapes).
    for (int at = masked.indexOf('@', statementStart);
        at >= 0 && at < nameAt;
        at = masked.indexOf('@', at + 1)) {
      if (annotationGroupEnd(masked, at) > nameAt) {
        return false;
      }
    }
    int segmentStart =
        depthTrackedSegmentStart(annotationMasked, statementStart, nameAt);
    String segmentPrefix = annotationMasked.substring(segmentStart, nameAt);
    // REVIEW_320 (the adversarial round, refined at round 3): the
    // checks read the CANDIDATE'S OWN SEGMENT with its annotation
    // groups stripped — the whole-statement form rejected legal
    // shapes (`@SuppressWarnings({"unused"}) String Path;` —
    // braces inside the annotation's argument list; `static int[]
    // x = {1}, Path;` — braces inside an EARLIER sibling's array
    // initializer), while the segment form still rejects the
    // adversarial shapes: `static class Foo {}` and a `static {}`
    // initializer carry their braces INSIDE the candidate's own
    // segment (the depth-tracked comma split never crosses them).
    String stripped = stripAnnotationGroups(segmentPrefix);
    if (stripped.contains("=") || stripped.contains("(")) {
      return false;
    }
    if (stripped.indexOf('{') >= 0 || stripped.indexOf('}') >= 0) {
      return false;
    }
    // The verifier round on the #350 folds: angle brackets are
    // UNTRACKED by the depth walk (a `<` never opens a tracked
    // scope), so the P-k25 `,`-terminator let a TYPE-ARGUMENT
    // occurrence (`static Map<Path, String> m;`) pass as a
    // declarator — a run-verified false DEFINITE. A field
    // declarator's own segment prefix never needs `<` or `>`:
    // generics-typed fields (`static Map<String, int[]> Path;`)
    // reject fail-closed (lost precision, receipted in PLAN-320
    // §9b) — the safe direction over the untracked-scope class.
    if (stripped.indexOf('<') >= 0 || stripped.indexOf('>') >= 0) {
      return false;
    }
    // The CodeRabbit round on #350 (P-k24) + the verifier round:
    // the `static` token and the candidate must share ONE field
    // declaration — `static class Foo {} public int unused,
    // Path;` rides Foo's braceless body onto the INSTANCE field's
    // comma declarator (the candidate's own segment starts after
    // the comma and is clean). A declaration BODY's `{` (a class
    // body, an initializer block) never follows `=`, `{`, `,`,
    // `]`, or `)` — an initializer's braces always do (`= {1}`,
    // `{{1}}`, `{ {1}, {2} }`, `new int[]{1}`, and the
    // verifier's anonymous-class shape `= new Object(){...}`;
    // the `){`-preceded METHOD body is guarded by the segment
    // clean check's `(` rejection — a method's parameter list
    // always carries one). The window runs through the
    // annotation mask (the round-3 strip discipline, now
    // positional — annotations between `static` and the candidate
    // are spaces in the mask).
    String window = annotationMasked.substring(staticAt, nameAt);
    // The analysis-chain follow-ups (PLAN-320 §9e, P-k32 + the
    // positional fold, P-k35): a `){`-preceded brace admits ONLY
    // in the INITIALIZER context — a depth-zero `=` EARLIER IN THE
    // WINDOW than that brace (`= new Object(){}`, cell 16e). The
    // walk is POSITIONAL: the method shape (`static void init() {}
    // public int unused, Path;`) has no `=` before its body brace
    // and rejects; the initialized-instance variant
    // (`... init() {} public int unused = 0, Path;`) cannot rescue
    // the method brace with the field's LATER `=` — the check runs
    // AT the brace, never after the whole window (javac errors both
    // imports — cannot find symbol: static Path).
    boolean sawInitializerEquals = false;
    int parenDepth = 0;
    int braceDepth = 0;
    for (int index = 0; index < window.length(); index++) {
      char current = window.charAt(index);
      if (current == '(') {
        parenDepth++;
      } else if (current == ')') {
        parenDepth--;
      } else if (current == '{') {
        int before = index - 1;
        while (before >= 0
            && Character.isWhitespace(window.charAt(before))) {
          before--;
        }
        char predecessor = before < 0 ? ' ' : window.charAt(before);
        if (predecessor != '='
            && predecessor != '{'
            && predecessor != ','
            && predecessor != ']'
            && (predecessor != ')' || !sawInitializerEquals)) {
          return false;
        }
        braceDepth++;
      } else if (current == '}') {
        braceDepth--;
      } else if (current == '=' && parenDepth == 0 && braceDepth == 0) {
        sawInitializerEquals = true;
      }
    }
    if (!SourceMetadataScanner.typeContaining(typeFile, nameAt)
        .equals(declared)) {
      return false;
    }
    // R7-13: the declaration must sit at the TYPE's member level —
    // a method-body local or a static-initializer local never
    // qualifies (the brace depth at the declarator equals the
    // depth just inside the type's body opening).
    if (!isAtMemberLevel(typeFile, declared, masked, nameAt)) {
      return false;
    }
    // R7-14: the COMPLETE declarator modifier list
    // (annotation-aware through the previous-delimiter window) —
    // `static public String Path` reads the same as
    // `public static String Path`.
    // The CodeRabbit round on #350 (P-k26) + the analysis-chain
    // follow-up (4987756561): the modifier window starts at the
    // DECLARATION boundary found on the annotation mask and runs
    // to the candidate — `public @SuppressWarnings({"unused"})
    // static int Path = 1;` on raw text started its window after
    // the annotation argument's `}` and lost the `public`
    // (javac imports the field cleanly — lost precision, the cell
    // 17c RED); on the mask the window is `public  static int `.
    // The analysis chain on the 97e5f3a5 pass (4991316015): the
    // window crosses EARLIER declarators' initializer bodies —
    // an anonymous-class method's `public`/`private` inside
    // `= new Object() { ... }` is NOT the field's modifier (cell
    // 18e, probes P-k38/P-k38b: the package-private list errors
    // the import, the genuinely public one compiles). The window
    // drops every BRACE BODY (depth-0 text only — the declaration's
    // own modifiers sit at depth 0).
    String modifiers =
        outsideBraceBodies(annotationMasked, statementStart, nameAt);
    // R21-4: the accessibility modifiers read as TOKENS — a field
    // TYPE named `publicType` is not the `public` modifier, and
    // the inverse holds for identifiers containing `private`.
    if (hasModifierToken(modifiers, "private")) {
      return false;
    }
    return hasModifierToken(modifiers, "public")
        || typeFile.packageName().equals(importerPackage);
  }

  /**
   * R21-4: one modifier keyword read as a TOKEN — the
   * java-identifier lookarounds keep a longer identifier
   * (`publicType`, `privateThing`) from matching the keyword inside
   * it.
   */
  private static boolean hasModifierToken(String segment, String modifier) {
    return Pattern
        .compile("(?<![\\p{javaJavaIdentifierPart}])" + modifier
            + "(?![\\p{javaJavaIdentifierPart}])")
        .matcher(segment)
        .find();
  }

  /**
   * True when the position sits at the declared type's own member
   * level — the RESOLVED owner is the TypeInfo whose
   * {@code typeContaining} equals the declared name (never a
   * simple-name search), and the declarator's brace depth equals
   * the depth just inside the owner's body opening (R7-13; the
   * TextLayer13 containment precedent).
   */
  private static boolean isAtMemberLevel(
      SourceMetadataScannerState.SourceFile file,
      String declared,
      String masked,
      int position) {
    SourceMetadataScannerState.TypeInfo owner = null;
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (SourceMetadataScanner.typeContaining(file, type.start())
          .equals(declared)) {
        owner = type;
        break;
      }
    }
    if (owner == null) {
      return false;
    }
    int opening =
        SourceMetadataScannerTextLayer03.typeBodyOpening(masked,
            owner.start());
    return opening >= 0
        && SourceMetadataScannerTextLayer02.braceDepthAt(masked, position)
            == SourceMetadataScannerTextLayer02.braceDepthAt(
                masked, opening + 1);
  }

  /**
   * The depth-tracked SEGMENT start for the declarator name at
   * {@code nameAt}: the statement's paren-depth-zero, brace-tracked
   * comma splits (R10-5) — a later declarator after an initializer
   * ({@code a = "", Path = ""}) starts at its own comma, while a
   * name inside an initializer's parentheses or braces never splits
   * ({@code dummy = (Path = 0)} keeps the statement start).
   */
  private static int depthTrackedSegmentStart(
      String masked, int statementStart, int nameAt) {
    int parenDepth = 0;
    int braceDepth = 0;
    int angleDepth = 0;
    // The R-k27 fold (4991132760, PLAN-320 §9g): a depth-zero `=`
    // starts EXPRESSION context for the rest of the statement —
    // every later declarator of the list sits after an earlier
    // sibling's initializer, where `<` is a COMPARISON operator
    // (`earlier = 1 < 2, Path;`) unless it opens a genuine type
    // argument scope (the 9h completion, 4991316023, PLAN-320
    // §9h): a constructor's — possibly qualified — type name after
    // `new`, the explicit constructor type arguments
    // (`new <T, U> Box()`), a method invocation's `.`-preceded
    // list (`this.<String>map()`), and the method-reference forms
    // (`Triple<String, Path, String>::new`,
    // `Triple::<String, Path, String>make`) — the 9g
    // "method references reject fail-closed" receipt was FALSE for
    // the mid-list argument (cell 16l's RED) and is retired.
    boolean sawDepthZeroEquals = false;
    int segmentStart = statementStart;
    for (int index = statementStart; index < nameAt; index++) {
      char current = masked.charAt(index);
      if (current == '(') {
        parenDepth++;
      } else if (current == ')') {
        parenDepth--;
      } else if (current == '{') {
        braceDepth++;
      } else if (current == '}') {
        braceDepth--;
      } else if (parenDepth == 0 && braceDepth == 0
          && current == '=' && angleDepth == 0) {
        sawDepthZeroEquals = true;
      } else if (parenDepth == 0 && braceDepth == 0
          && current == '<'
          && (angleDepth > 0 || !sawDepthZeroEquals
              || opensTypeArgumentScopeInExpression(masked, index))) {
        // The analysis-chain follow-up (PLAN-320 §9e, P-k34): at
        // declarator depth a `<` opens a TYPE-ARGUMENT scope — the
        // comma inside (`Triple<String, Path, String>`) never
        // splits, so the `<` lands in the candidate's own segment
        // prefix and the angle guard rejects it fail-closed. The
        // R-k27 refinement (PLAN-320 §9g): before the statement's
        // first depth-zero `=` that is the whole story (the type
        // position); AFTER it (an earlier sibling's initializer)
        // only a `new`-preceded or `.`-preceded `<` opens the
        // scope — every other expression `<` is a comparison
        // (`1 < 2`, `other < 3`), and the following comma starts
        // the next declarator's segment. The clamp keeps a stray
        // `>` from driving the depth negative.
        angleDepth++;
      } else if (parenDepth == 0 && braceDepth == 0
          && current == '>' && angleDepth > 0) {
        angleDepth--;
      } else if (current == ','
          && parenDepth == 0 && braceDepth == 0 && angleDepth == 0) {
        segmentStart = index + 1;
      }
    }
    return segmentStart;
  }

  /**
   * True when the `&lt;` at {@code at} — inside an initializer
   * expression — opens a genuine TYPE-ARGUMENT scope. The opener
   * forms (the 9h completion, 4991316023, PLAN-320 §9h): the token
   * immediately before it is `.` (an explicit-type-argument method
   * invocation, `Collections.&lt;String&gt;emptyList()`); it directly
   * follows the `new` keyword (the explicit constructor type
   * arguments, `new &lt;String, Path, String&gt; Box()`, JLS 15.9) or
   * follows a — possibly qualified — type name that follows `new`
   * (a generic class instance creation,
   * `new java.util.HashMap&lt;String, Integer&gt;()`); it directly
   * follows a method reference's `::`
   * (`Triple::&lt;String, Path, String&gt;make`); or its matching
   * paren-shielded, angle-depth-tracked `&gt;` is followed by `::`
   * (the parameterized constructor reference,
   * `Triple&lt;String, Path, String&gt;::new`, JLS 15.13). Every other
   * expression-context `&lt;` is a comparison operator.
   */
  private static boolean opensTypeArgumentScopeInExpression(
      String masked, int at) {
    int before = skipWhitespaceBack(masked, at - 1);
    if (before < 0) {
      return false;
    }
    char previous = masked.charAt(before);
    if (previous == '.') {
      return true;
    }
    // The analysis chain on the 97e5f3a5 pass (4991316023): the
    // two `::`-forms — a method reference's EXPLICIT type
    // arguments (`Triple::<String, Path, String>make`) — the `<`
    // directly follows the reference's `::`.
    if (previous == ':'
        && before >= 1 && masked.charAt(before - 1) == ':') {
      return true;
    }
    if (!Character.isJavaIdentifierPart(previous)) {
      return false;
    }
    // The second `::`-form: a PARAMETERIZED constructor reference
    // (`Triple<String, Path, String>::new`) — the `<` follows an
    // ordinary identifier (comparison-shaped), but the matching
    // `>` is followed by `::` (the forward lookahead; a comparison
    // never pairs with `::`, and the scan stops at the statement's
    // `;`/`{` before any `>` closes).
    if (methodReferenceTypeArgumentsFollow(masked, at)) {
      return true;
    }
    // The explicit constructor type arguments (`new <String, Path,
    // String> Box()`, JLS 15.9) — the `<` directly follows the
    // `new` keyword.
    if (isNewKeywordEndingAt(masked, before)) {
      return true;
    }
    before = walkBackQualifiedTypeName(masked, before);
    // require the `new` keyword with its own identifier boundary
    // directly before the (possibly qualified) type name
    int keywordStart = before - 2;
    return keywordStart >= 0
        && masked.startsWith("new", keywordStart)
        && (keywordStart == 0
            || !Character.isJavaIdentifierPart(
                masked.charAt(keywordStart - 1)));
  }

  /**
   * True when the token ending at {@code before} is the {@code new}
   * keyword with its own identifier boundary — the explicit
   * constructor type arguments ({@code new <T, U> Box()}) and the
   * ordinary {@code new Name<...>} forms alike.
   */
  private static boolean isNewKeywordEndingAt(String masked, int before) {
    return before >= 2
        && masked.startsWith("new", before - 2)
        && (before - 2 == 0
            || !Character.isJavaIdentifierPart(
                masked.charAt(before - 3)));
  }

  /**
   * True when this {@code <} opens a METHOD-REFERENCE's type
   * argument list — the matching {@code >} (angle-depth tracked,
   * paren-shielded) is followed by {@code ::}. The scan stops at
   * the statement's {@code ;} or a body-opening {@code {} (a
   * comparison's unclosed {@code <} never reaches a spurious
   * close before them; a comparison never pairs with
   * {@code ::}).
   */
  private static boolean methodReferenceTypeArgumentsFollow(
      String masked, int at) {
    int angleDepth = 0;
    int parenDepth = 0;
    for (int index = at; index < masked.length(); index++) {
      char current = masked.charAt(index);
      if (current == '(') {
        parenDepth++;
      } else if (current == ')') {
        if (parenDepth == 0) {
          return false;
        }
        parenDepth--;
      } else if (parenDepth == 0) {
        if (current == ';') {
          return false;
        }
        if (current == '{') {
          return false;
        }
        if (current == '<') {
          angleDepth++;
        } else if (current == '>') {
          angleDepth--;
          if (angleDepth == 0) {
            int after = skipWhitespaceForward(masked, index + 1);
            return masked.startsWith("::", after);
          }
        }
      }
    }
    return false;
  }

  /** Skips whitespace forwards; stops at the string's end. */
  private static int skipWhitespaceForward(String masked, int from) {
    while (from < masked.length()
        && Character.isWhitespace(masked.charAt(from))) {
      from++;
    }
    return from;
  }

  /** Skips whitespace backwards; stops at {@code -1}. */
  private static int skipWhitespaceBack(String masked, int from) {
    while (from >= 0 && Character.isWhitespace(masked.charAt(from))) {
      from--;
    }
    return from;
  }

  /**
   * The depth-0 text of one window — every BRACE BODY (an
   * initializer's array braces, an anonymous-class body) is
   * dropped, keeping the declaration's own modifiers and the
   * declarator structure (the 4991316015 fold: an inner method's
   * modifiers never read as the field's).
   */
  private static String outsideBraceBodies(String masked, int from, int to) {
    StringBuilder outside = new StringBuilder();
    int braceDepth = 0;
    for (int index = from; index < to; index++) {
      char current = masked.charAt(index);
      if (current == '{') {
        braceDepth++;
      } else if (current == '}') {
        if (braceDepth > 0) {
          braceDepth--;
        }
      } else if (braceDepth == 0) {
        outside.append(current);
      }
    }
    return outside.toString();
  }

  /**
   * Walks back over a QUALIFIED type name — each whitespace-and-
   * dot-separated identifier segment (the fresh-eyes P24 fix:
   * {@code new other.Triple<...>} walks {@code Triple} ->
   * {@code other} and lands on the {@code new} keyword; the legal
   * spaced form {@code new a . b<} included) — returning the
   * index of the token's last character BEFORE the name.
   */
  private static int walkBackQualifiedTypeName(String masked, int before) {
    while (true) {
      while (before >= 0
          && Character.isJavaIdentifierPart(masked.charAt(before))) {
        before--;
      }
      before = skipWhitespaceBack(masked, before);
      if (before < 0 || masked.charAt(before) != '.') {
        return before;
      }
      before = skipWhitespaceBack(masked, before - 1);
      if (before < 0
          || !Character.isJavaIdentifierPart(masked.charAt(before))) {
        return before;
      }
    }
  }

  /**
   * The source with every annotation GROUP (its name and balanced
   * argument list) replaced by EQUAL-LENGTH runs of spaces — unlike
   * {@link #stripAnnotationGroups}, every index into the source
   * addresses the same character position in the result, so boundary
   * scans (`lastIndexOf` for the previous member's `;`/`{`/`}`)
   * cannot stop inside an annotation's argument list
   * (`@SuppressWarnings({"unused"})` contributes no `{`/`}`).
   */
  private static String maskAnnotationGroups(String source) {
    StringBuilder maskedOut = new StringBuilder(source.length());
    for (int index = 0; index < source.length(); index++) {
      if (source.charAt(index) != '@') {
        maskedOut.append(source.charAt(index));
        continue;
      }
      int end = annotationGroupEnd(source, index);
      for (int space = index; space < end; space++) {
        maskedOut.append(' ');
      }
      index = end - 1;
    }
    return maskedOut.toString();
  }

  /**
   * The segment prefix with every annotation GROUP (its name and
   * balanced argument list) removed — {@code @Tag(1) String }
   * reduces to {@code  String }.
   */
  private static String stripAnnotationGroups(String prefix) {
    StringBuilder cleaned = new StringBuilder();
    for (int index = 0; index < prefix.length(); index++) {
      if (prefix.charAt(index) != '@') {
        cleaned.append(prefix.charAt(index));
        continue;
      }
      index = annotationGroupEnd(prefix, index) - 1;
    }
    return cleaned.toString();
  }

  /**
   * The index just past one annotation group at {@code from} — its
   * qualified name and, when present, its balanced argument list.
   */
  private static int annotationGroupEnd(String prefix, int from) {
    int after = from + 1;
    while (after < prefix.length()
        && (Character.isJavaIdentifierPart(prefix.charAt(after))
            || prefix.charAt(after) == '.')) {
      after++;
    }
    while (after < prefix.length()
        && Character.isWhitespace(prefix.charAt(after))) {
      after++;
    }
    if (after >= prefix.length() || prefix.charAt(after) != '(') {
      return after;
    }
    int close = after;
    int annotationDepth = 0;
    while (close < prefix.length()) {
      if (prefix.charAt(close) == '(') {
        annotationDepth++;
      } else if (prefix.charAt(close) == ')') {
        annotationDepth--;
        if (annotationDepth == 0) {
          break;
        }
      }
      close++;
    }
    // The fresh-eyes round on the 9f fold: an UNTERMINATED group
    // (`@Foo(` to EOF — reachable from an unterminated paren in a
    // comment, which the literal mask does not erase) must not
    // report past the source: clamped, the group blanks to EOF and
    // every position stays aligned (fail-closed — the candidate
    // degrades to UNPROVABLE, the same direction as the strip).
    return Math.min(close + 1, prefix.length());
  }

  /**
   * The DECLARATOR discipline: the matched identifier must be the
   * field's own name — immediately followed by {@code =} or
   * {@code ;} (after whitespace and trailing {@code []} dimensions,
   * never {@code [} alone, a type argument, or another identifier)
   * and never preceded by {@code .} (a qualified type usage).
   * {@code static Path lookup;} is a TYPE position of the name, not
   * a field OF the name.
   */
  private static boolean isDeclaratorName(
      String masked, int nameAt, int nameLength) {
    int after = nameAt + nameLength;
    while (after < masked.length()
        && Character.isWhitespace(masked.charAt(after))) {
      after++;
    }
    // The CodeRabbit round on #350 (P-k25) + the verifier round:
    // trailing dimensions tolerate whitespace INSIDE the pair
    // (`Path [ ]`), and a COMMA ends a declarator (`static int
    // Path, other;` — the earlier declarator is still a field).
    // The segment checks guard the qualifiers: an initializer's
    // argument carries `=`/`(` in its segment, a TYPE-ARGUMENT
    // occurrence carries `<`/`>`, and an annotation-argument
    // occurrence is rejected by the containment check before the
    // strip — none reaches the modifier read.
    // The dimension walk (the analysis-chain follow-up, PLAN-320
    // §9e, P-k33): JLS 8.3 permits ANNOTATED dimensions
    // (`Path @Dim []`, `Path @A @B [ ]`) — the shared helper skips
    // whitespace and annotation GROUPS before each `[` pair (the
    // AGENTS PMD-placement extraction, behavior identical).
    after = endOfDimensionRun(masked, after);
    if (after >= masked.length()
        || (masked.charAt(after) != '='
            && masked.charAt(after) != ';'
            && masked.charAt(after) != ',')) {
      return false;
    }
    int before = nameAt - 1;
    while (before >= 0 && Character.isWhitespace(masked.charAt(before))) {
      before--;
    }
    return before < 0 || masked.charAt(before) != '.';
  }

  /**
   * The index just past one declarator name's trailing DIMENSION
   * run (P-k25/P-k33): zero or more `[]` pairs, each optionally
   * preceded by whitespace and TYPE-USE annotation groups
   * (`@Name` + optional balanced parens — JLS 8.3's annotated
   * dimensions). The walk is purely positional on the masked
   * source and never runs past a non-dimension token.
   */
  private static int endOfDimensionRun(String masked, int after) {
    after = skipAnnotationsAndWhitespace(masked, after);
    while (after < masked.length() && masked.charAt(after) == '[') {
      int close = after + 1;
      while (close < masked.length()
          && Character.isWhitespace(masked.charAt(close))) {
        close++;
      }
      if (close >= masked.length() || masked.charAt(close) != ']') {
        break;
      }
      after = skipAnnotationsAndWhitespace(masked, close + 1);
    }
    return after;
  }

  /**
   * The index past any run of whitespace and annotation groups at
   * {@code from} (each `@Name` + optional balanced argument list,
   * through the shared {@code annotationGroupEnd}).
   */
  private static int skipAnnotationsAndWhitespace(String masked,
      int from) {
    int after = from;
    while (after < masked.length()
        && (Character.isWhitespace(masked.charAt(after))
            || masked.charAt(after) == '@')) {
      if (masked.charAt(after) == '@') {
        int groupEnd = annotationGroupEnd(masked, after);
        if (groupEnd <= after) {
          break;
        }
        after = groupEnd;
      } else {
        after++;
      }
    }
    return after;
  }

  // ------------------------------------------------------------------
  // Rung 6 — the on-demand supplier consults (T-5's static arm,
  // #320; the type-on-demand and package-on-demand arms and the
  // binary tri-state, T-6 #321 — all landed).
  // ------------------------------------------------------------------

  /**
   * The {@code import static P.*;} supplier reasons for one simple
   * name — one {@code static_on_demand_supplier:<P>} per prefix
   * whose base type supplies (or may supply) the name as a TYPE:
   * a direct member type that is importable and static-eligible,
   * or a single-level inherited member type inherited into the
   * prefix's package AND importable by the importer (both
   * directions, R3-3); a declared member type that FAILS either
   * discipline supplies NOTHING and the inherited consult never
   * runs (JLS 8.5 hiding is access-independent and determinate —
   * the on-demand form errors nowhere, the inaccessible member
   * supplies nothing); an unresolvable prefix (binary-only,
   * missing) or an unenumerable hierarchy is a supplier-UNKNOWN ⇒
   * the reason (fail-closed; the binary
   * tri-state consults landed at T-6, #321); FIELDS and METHOD
   * members never supply type names
   * (P-k1b/P-k1c). The consult runs ONLY at the ladder's
   * abstention guard — a definite exit outranks an on-demand
   * supplier by JLS 6.4.1 (P-k13) and can never see these reasons.
   */
  static List<String> staticOnDemandSupplierReasons(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName) {
    String masked =
        SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
    List<String> reasons = new ArrayList<>();
    Matcher matcher = Pattern
        // REVIEW_320 (the adversarial round): every quantifier
        // POSSESSIVE — the non-possessive dotted chain overflows
        // the regex stack on deep-dotted rejected shapes
        // (probe-verified: N=1000 unterminated / N=2000 terminated
        // segments at a 1 MB stack; the TextLayer06 REVIEW_300_01
        // precedent); the possessive failure is linear and the
        // whitespace-tolerant boundary shapes (cell 31d) still
        // match.
        .compile("(?m)(?<![\\p{javaJavaIdentifierPart}])import(?![\\p{javaJavaIdentifierPart}])\\s+"
            + "(?<![\\p{javaJavaIdentifierPart}])static(?![\\p{javaJavaIdentifierPart}])\\s+"
            + "([\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*+(?:\\s*+\\.\\s*+[\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*+)*+)\\s*+\\.\\s*+\\*\\s*+;")
        .matcher(masked);
    while (matcher.find()) {
      String prefix = matcher.group(1).replaceAll("\\s+", "");
      if (onDemandSupplierPresent(scanner, file, prefix, simpleName,
          true, null)) {
        addDeduplicated(reasons, "static_on_demand_supplier:" + prefix);
      }
    }
    return reasons;
  }

  /**
   * The {@code import P.N.*;} TYPE-ON-DEMAND supplier reasons (T-6,
   * #321 — JLS 7.5.2, PLAN-321 §2.3): one
   * {@code on_demand_type_supplier:<P.N>} per prefix whose base type
   * supplies (or may supply) the name as a type — the SAME
   * machinery as the static arm ({@code onDemandSupplierPresent}
   * with the {@code staticRequired} flag FALSE: 7.5.2 imports member
   * types regardless of staticness; {@code staticEligible} is
   * 7.5.3/7.5.4's static-only requirement), keeping the
   * accessibility gate and the determinate declared-member cut
   * (JLS 8.5). The prefix list is the SHARED
   * {@link WildcardBindingResolution#onDemandImportedPackages}
   * view (the fresh-eyes MINOR-1 fold: one grammar, one
   * consumer-side filter — the duplicated regex removed). The
   * ONE-SEGMENT form is the package consult's own ONLY when it
   * resolves nowhere; since the round-13 R13-2 fold a
   * one-segment prefix resolving as a (blank-package) type
   * retains the on_demand_type_supplier reason (the import line
   * is javac-invalid — the same-package one-segment shape is the
   * registered #264 residual). Dotted prefixes have at least one
   * dot before the {@code .*} tail. A prefix that resolves to no declared type
   * AND no binary classfile is a package (or missing) — the
   * package consult owns it and NO type-supplier reason collects
   * (javac's own on-demand semantics; the M7 receipt, PLAN-321
   * §6); a BINARY-ONLY prefix is the unenumerable
   * supplier-UNKNOWN (the reason rides — R10-7). Consulted ONLY
   * at the abstention guard.
   */
  static List<String> typeOnDemandSupplierReasons(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName) {
    List<String> reasons = new ArrayList<>();
    for (String prefix
        : WildcardBindingResolution.onDemandImportedPackages(file)) {
      // The CodeRabbit round-13 R13-2 fold (thread 5009206408,
      // PLAN-321 §29.2/§29.5): a ONE-SEGMENT prefix is the
      // package consult's ONLY when it resolves NOWHERE — a
      // one-segment spelling that RESOLVES as a type can only be
      // a BLANK-PACKAGE declaration (a packaged type renders
      // p.a, never a; a literal-$ name does not match either),
      // and `import a.*;` naming it is INVALID (javac: "package a
      // does not exist" — the on-demand oracle, §29.5): the CU is
      // error-typed and the UNCONDITIONAL reason rides (every row
      // abstains, member or not). The SAME-PACKAGE one-segment
      // import (import a.*; in package p where p.a is a
      // same-package type — legal Java) is the REGISTERED #264
      // residual (both consults miss the dotted form a).
      if (prefix.indexOf('.') < 0) {
        WildcardBindingUniverse.TypeResolution oneSegment =
            WildcardBindingUniverse.resolveDottedResolution(scanner, prefix);
        if (oneSegment.abstain() || oneSegment.resolved() != null) {
          addDeduplicated(reasons, "on_demand_type_supplier:" + prefix);
        }
        continue;
      }
      // A DOTTED prefix is grammatically ambiguous between a
      // package reading (`import a.b.*;`) and a type prefix
      // (`import a.b.Outer.*;`) — javac resolves the prefix itself.
      // A DECLARED type prefix consults the member machinery. A
      // prefix that resolves NOWHERE in the declared universe and
      // has no binary classfile is a package (or missing) — the
      // PACKAGE consult owns it, no type-supplier reason here. A
      // DECLARED DUPLICATE prefix (two files declaring the same
      // dotted type) is the ambiguity's own supplier — the
      // count-exposing consult abstains BEFORE the binary probe
      // (the CodeRabbit round-1 R1-1 fold: the conflating null of
      // the two-valued wrapper let a canonical wildcard site lose
      // the ambiguity signal). A BINARY-ONLY prefix is the
      // unenumerable supplier-UNKNOWN — probed at EVERY $-join
      // split (the R1-2 fold: a nested binary prefix
      // `p/Outer$Holder.class` is invisible to the dotted-path
      // probe `p/Outer/Holder.class`; splits s=0..n-1, the
      // whole-prefix-as-type reading included; bounded at n
      // probes).
      WildcardBindingUniverse.TypeResolution prefixResolution =
          WildcardBindingUniverse.resolveDottedResolution(scanner, prefix);
      if (prefixResolution.abstain()) {
        addDeduplicated(reasons,
            "on_demand_type_supplier:" + prefix);
        continue;
      }
      if (prefixResolution.resolved() == null) {
        BinaryProbes probes =
            probeClassfiles(scanner, typePrefixClassfiles(prefix));
        if (!probes.found() && !probes.unreadable()) {
          continue;
        }
        addDeduplicated(reasons,
            "on_demand_type_supplier:" + prefix);
        continue;
      }
      if (onDemandSupplierPresent(scanner, file, prefix, simpleName,
          false, null)) {
        addDeduplicated(reasons,
            "on_demand_type_supplier:" + prefix);
      }
    }
    return reasons;
  }

  /**
   * The classfile spellings of the TYPE readings of one dotted
   * prefix (the CodeRabbit round-1 R1-2 fold): split s means
   * segments[0..s-1] are the package and segments[s..n-1] the
   * top-level type with its nested members (`$`-joined — binary
   * names join nesting with `$`); s=0 is the
   * whole-prefix-as-type reading (`a$b$c.class` for prefix
   * `a.b.c`). No split-inside-a-segment readings exist for DOTTED
   * spellings (a `$`-literal package renders `a$b`, never `a.b`).
   * Bounded at n probes; literal `$` characters inside segments
   * are preserved verbatim (the P18 discipline).
   */
  static List<String> typePrefixClassfiles(String prefix) {
    String[] segments = prefix.split("\\.", -1);
    List<String> spellings = new ArrayList<>();
    for (int split = 0; split < segments.length; split++) {
      StringBuilder spelling = new StringBuilder();
      for (int index = 0; index < split; index++) {
        spelling.append(segments[index]).append('/');
      }
      for (int index = split; index < segments.length; index++) {
        if (index > split) {
          spelling.append('$');
        }
        spelling.append(segments[index]);
      }
      spelling.append(".class");
      spellings.add(spelling.toString());
    }
    return spellings;
  }

  /**
   * The classfile spellings of the MEMBER readings of one name
   * under a dotted prefix (the R1-2 sibling sweep): the
   * package reading {@code prefix/name.class} PLUS every
   * type-prefix reading where the name is a member of a binary
   * type spelled by a suffix of the prefix (splits s=0..n-1:
   * {@code pkg/type$...$name.class}). Bounded at n+1 probes.
   * Package-private: the qualified head ladder's (b) arms (the
   * WildcardBindingUniverse consults) consume it — the placement
   * documented per AGENTS.
   */
  static List<String> memberClassfiles(String prefix,
      String name) {
    String[] segments = prefix.split("\\.", -1);
    List<String> spellings = new ArrayList<>();
    for (int split = 0; split <= segments.length; split++) {
      StringBuilder spelling = new StringBuilder();
      for (int index = 0; index < split; index++) {
        spelling.append(segments[index]).append('/');
      }
      for (int index = split; index < segments.length; index++) {
        if (index > split) {
          spelling.append('$');
        }
        spelling.append(segments[index]);
      }
      if (split == segments.length) {
        // The package reading: prefix/name.class — the package
        // loop above already appended the trailing '/'.
        spelling.append(name);
      } else {
        spelling.append('$').append(name);
      }
      spelling.append(".class");
      spellings.add(spelling.toString());
    }
    return spellings;
  }

  /**
   * The {@code import p.*;} PACKAGE-ON-DEMAND supplier reasons (T-6,
   * #321 — JLS 7.5.2's on-demand package form, PLAN-321 §2.3): one
   * {@code on_demand_package_supplier:<p>} per package supplying (or
   * possibly supplying) the simple name — a DECLARED top-level type
   * (the count-exposing {@link WildcardBindingUniverse
   * .resolveDottedResolution}; duplicates in the package are the
   * ambiguity's own supplier; since the round-6 R6-3 fold
   * (PLAN-321 §22.3) the shared consult also abstains on
   * duplicate TYPE-BEARING PROPER PREFIXES — the supplier
   * semantics widen fail-closed through the helper: more
   * abstention, never more trust), a BINARY classfile
   * (present-but-unenumerable is still a supplier — javac would bind
   * it ambiguously against the canonical wildcard), or an UNREADABLE
   * probe (R10-7 — abstain, never prove; an unreadable entry can
   * never prove the canonical identity). The IDENTITY-BASED canonical
   * exclusion (the M3/N2 folds): a supplier collects NO reason only
   * when what it supplies IS the one binding the wildcard would make
   * AND no OTHER supplier exists — a declared hit whose probed
   * dotted spelling is a canonical FQN (the declaration's own dotted
   * form), a binary hit at the canonical's OWN classfile spelling
   * (the rung-5 P16 mirror; the spelling derived through the
   * `$`-form discipline — a no-op for the registry's top-level
   * canonicals — read PER SPELLING since the round-5 fold, thread
   * 4995195870: a supplier found only at a NESTED {@code $}-join
   * spelling, the canonical classfile itself absent, is a
   * competitor, never the canonical identity), and the SOLE
   * supplier: the jakarta+javax parity
   * pair both supplying is javac ambiguity and BOTH reason, while a
   * jar-supplied canonical never reasons against itself (the
   * flagship production shape keeps rung 8 reachable). The probe
   * path is supplier-relative ({@code p/Path.class}, a literal
   * {@code $} preserved verbatim — {@code a$b/Path.class}; a blank
   * package yields the bare {@code Name.class}) — NEVER the
   * occurrence-relative rung-5 derivation. Consulted ONLY at the
   * abstention guard.
   */
  static List<String> packageOnDemandSupplierReasons(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName,
      Set<String> canonicalFqns) {
    List<String> packages =
        WildcardBindingResolution.onDemandImportedPackages(file);
    // Pass 1: the supplier set, each with its canonical-identity
    // flag (a supplier is "canonical" when what it supplies IS the
    // binding the wildcard would make).
    List<String> supplierPackages = new ArrayList<>();
    List<Boolean> supplierCanonical = new ArrayList<>();
    for (String importedPackage : packages) {
      // A name that RESOLVES AS A DECLARED TYPE is a
      // type-import-on-demand prefix (javac's own reading — a
      // package and a type cannot both own the import): the TYPE
      // consult owns it; its members are never package content.
      if (WildcardBindingUniverse.resolveDotted(scanner, importedPackage)
          != null) {
        continue;
      }
      String spelling = importedPackage.isBlank()
          ? simpleName : importedPackage + "." + simpleName;
      WildcardBindingUniverse.TypeResolution declared =
          WildcardBindingUniverse.resolveDottedResolution(
              scanner, spelling);
      if (declared.abstain()) {
        // Duplicates in the package: the ambiguity's own supplier,
        // never provably canonical.
        supplierPackages.add(importedPackage);
        supplierCanonical.add(false);
        continue;
      }
      if (declared.resolved() != null) {
        // Only a TOP-LEVEL declaration of the package is supplied
        // by the on-demand import (a member of a same-named class
        // renders the same dotted form but is not package content —
        // the `$`-form render discriminates). The ACCESSIBILITY
        // gate (the CodeRabbit round-1 R1-3 fold): javac imports
        // only ACCESSIBLE types through the on-demand form (probe
        // P-r1c: a package-private other.Path beside `import
        // other.*` never enters the site — the wildcard binds the
        // canonical); an inaccessible declaration supplies
        // NOTHING.
        boolean topLevel =
            declared.resolved().declaredName().equals(spelling);
        boolean accessible = topLevel && prefixAccessibleToImporter(
            declared.resolved().file(),
            declared.resolved().declarationStart(), file.packageName());
        if (!accessible) {
          continue;
        }
        boolean canonical = canonicalFqns.contains(spelling);
        supplierPackages.add(importedPackage);
        supplierCanonical.add(canonical);
        continue;
      }
      // No declared supplier: the binary tri-state, supplier-
      // relative — probed at EVERY reading (the R1-2 sibling sweep:
      // the package reading `p/Path.class` PLUS the type-prefix
      // readings `p/Outer$Path.class` — a binary type spelled by a
      // suffix of the dotted prefix may supply the name as a
      // member; bounded at n+1 probes).
      BinaryProbes probes = probeClassfiles(scanner,
          memberClassfiles(importedPackage, simpleName));
      // The round-15 OCR fold (#4): the probed-spelling list is
      // loop-invariant over the canonical FQNs — hoisted (the
      // per-FQN regeneration was pure waste).
      java.util.Set<String> probedSpellings =
          new java.util.HashSet<>(
              memberClassfiles(importedPackage, simpleName));
      if (probes.found() || probes.unreadable()) {
        // R10-7 (the R1-4 fold): an unreadable entry can NEVER
        // prove the canonical identity — the found-flag and the
        // unreadable-flag are carried SEPARATELY, and the identity
        // exclusion applies only when found AND readable (the
        // erased-unreadable contract the bot flagged: a FOUND on
        // one entry must not make an UNREADABLE on another
        // vanish). The round-5 F-cr5-4 fold (thread 4995195870):
        // the identity reads the CANONICAL SPELLING'S OWN state —
        // per-spelling, never the aggregate (a supplier found
        // only at a NESTED $-join spelling, the canonical
        // classfile itself absent, is a competitor, never the
        // canonical); the aggregate UNREADABLE block is RETAINED
        // (an unreadable probe on any entry — a possibly-present
        // competing nested reading — can never prove the identity).
        boolean canonical = canonicalFqns.stream().anyMatch(fqn -> {
          String canonicalSpelling = classfileSpellingOf(fqn);
          return probedSpellings.contains(canonicalSpelling)
              && probes.spellingFound(canonicalSpelling)
              && !probes.spellingUnreadable(canonicalSpelling)
              && !probes.unreadable();
        });
        supplierPackages.add(importedPackage);
        supplierCanonical.add(canonical);
      }
    }
    // Pass 2: the exclusion rule — a supplier reasons iff it is NOT
    // the canonical binding OR another supplier exists (the M3/N2
    // second-supplier rule).
    List<String> reasons = new ArrayList<>();
    for (int index = 0; index < supplierPackages.size(); index++) {
      boolean otherSupplier = supplierPackages.size() > 1;
      if (!supplierCanonical.get(index) || otherSupplier) {
        addDeduplicated(reasons,
            "on_demand_package_supplier:" + supplierPackages.get(index));
      }
    }
    return reasons;
  }

  /**
   * The merged binary probe outcome for a set of relative
   * classfile spellings over every declared binary input: the
   * FOUND flag (any spelling found anywhere — the supplier
   * existence question) carried SEPARATELY from the UNREADABLE
   * flag (any entry unreadable — R10-7: an unreadable entry can
   * never prove the canonical identity; the CodeRabbit round-1
   * R1-4 fold: a FOUND must not erase an UNREADABLE probed on
   * another entry). The round-5 F-cr5-4 fold (thread 4995195870,
   * PLAN-321 §21.4): the state is ALSO tracked PER SPELLING —
   * {@code spellingFound(relative)} is any-medium FOUND for that
   * one spelling, {@code spellingUnreadable(relative)} any-medium
   * UNREADABLE for it — so the canonical-supplier exclusion can
   * read the CANONICAL SPELLING'S OWN state, never the aggregate
   * (a supplier found only at a nested {@code $}-join spelling is
   * a competitor, never the canonical identity).
   */
  record BinaryProbes(boolean found, boolean unreadable,
      java.util.Map<String, Boolean> spellingFound,
      java.util.Map<String, Boolean> spellingUnreadable) {

    /** Whether THIS spelling read FOUND in any medium. */
    boolean spellingFound(String relative) {
      return spellingFound.getOrDefault(relative, false);
    }

    /** Whether THIS spelling read UNREADABLE in any medium. */
    boolean spellingUnreadable(String relative) {
      return spellingUnreadable.getOrDefault(relative, false);
    }
  }

  /** Probes every spelling across every declared binary input. */
  private static BinaryProbes probeClassfiles(SourceMetadataScanner scanner,
      List<String> relatives) {
    AnalysisContext context = scanner.context;
    List<java.nio.file.Path> media = new ArrayList<>();
    media.add(context.applicationClasses());
    media.addAll(context.dependencyClasspath());
    boolean found = false;
    boolean unreadable = false;
    java.util.Map<String, Boolean> spellingFound =
        new java.util.HashMap<>();
    java.util.Map<String, Boolean> spellingUnreadable =
        new java.util.HashMap<>();
    for (String relative : relatives) {
      boolean relativeFound = false;
      boolean relativeUnreadable = false;
      for (java.nio.file.Path entry : media) {
        WildcardBinaryLookup.BinaryLookup state =
            WildcardBinaryLookup.binaryEntryState(entry, relative);
        if (state == WildcardBinaryLookup.BinaryLookup.FOUND) {
          found = true;
          relativeFound = true;
        } else if (state == WildcardBinaryLookup.BinaryLookup.UNREADABLE) {
          unreadable = true;
          relativeUnreadable = true;
        }
      }
      spellingFound.put(relative, relativeFound);
      spellingUnreadable.put(relative, relativeUnreadable);
    }
    return new BinaryProbes(found, unreadable,
        java.util.Collections.unmodifiableMap(spellingFound),
        java.util.Collections.unmodifiableMap(spellingUnreadable));
  }

  /**
   * The canonical FQN's own classfile spelling (the R3-5 fold): the
   * dotted FQN's segments join with slashes — the TOP-LEVEL reading,
   * exact for the top-level canonicals the registry actually
   * carries. A NESTED canonical's classfile (`p/Outer$Path.class`)
   * is NOT derivable from its dotted FQN without resolution — that
   * shape over-abstains (the reason rides instead of the
   * exclusion), the safe direction; the residual is RECEIPTED in
   * PLAN-321 §6 (the nested-canonical classfile-spelling
   * residual, added at the implementation-review fold).
   */
  private static String classfileSpellingOf(String canonicalFqn) {
    return canonicalFqn.replace('.', '/') + ".class";
  }

  /**
   * The {@code import static P.*;} prefixes of one file (T-6, #321 —
   * the fresh-eyes MAJOR-3 fold's consult surface): the
   * whitespace-stripped base-type prefixes of every well-formed
   * static-on-demand import, deduplicated. Consumed by the
   * qualified head ladder's (b') stage — a base that supplies (or
   * may supply) the simple head as a type abstains the qualified
   * resolution ahead of every package reading (JLS 6.5.5.1).
   */
  static List<String> staticOnDemandPrefixes(
      SourceMetadataScannerState.SourceFile file) {
    String masked =
        SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
    List<String> prefixes = new ArrayList<>();
    Matcher matcher = Pattern
        .compile("(?m)(?<![\\p{javaJavaIdentifierPart}])import(?![\\p{javaJavaIdentifierPart}])\\s+"
            + "(?<![\\p{javaJavaIdentifierPart}])static(?![\\p{javaJavaIdentifierPart}])\\s+"
            + "([\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*+(?:\\s*+\\.\\s*+[\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*+)*+)\\s*+\\.\\s*+\\*\\s*+;")
        .matcher(masked);
    while (matcher.find()) {
      addDeduplicated(prefixes,
          matcher.group(1).replaceAll("\\s+", ""));
    }
    return prefixes;
  }

  /**
   * True when the on-demand base type supplies (or may supply) the
   * name; {@code staticRequired} selects the 7.5.3/7.5.4 static
   * gate (the static arm) or the 7.5.2 static-free twin (the
   * type-on-demand arm — behavior identical to the static arm
   * except {@code staticEligible} is not applied). Package-private
   * (T-6, #321): the qualified head ladder's (b') stage consults
   * it for the STATIC-ON-DEMAND head suppliers — a
   * visibility-only widening, the placement documented per AGENTS.
   *
   * <p>The recursion guard ({@code inProgress}, the CodeRabbit
   * round-1 R1-6 fold): the inherited consult's
   * {@code fullUniverseTypeFile} call must receive the CALLER'S
   * guard set VERBATIM — the entry-gate callers pass {@code null}
   * (one persistent set per entry via the null-normalization) and
   * the qualified ladder passes its live set; minting a fresh set
   * here would make the cyclic shape
   * ({@code p.Holder} importing {@code static p.Holder.*} and
   * extending {@code other.Base}) recurse to StackOverflowError —
   * the (b') stage is what made that cycle reachable (the
   * pre-T-6 interim abstained at the dot-check). The round-17 fold adds a SECOND consumer of the same set: the directMemberEdgeValid superclass resolution on the direct-member path — the null-normalized set threads BOTH consults, keeping the single-set guard contract.
   */
  static boolean onDemandSupplierPresent(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String prefix,
      String simpleName,
      boolean staticRequired,
      Set<String> inProgress) {
    WildcardBindingUniverse.ResolvedType prefixType =
        WildcardBindingUniverse.resolveDotted(scanner, prefix);
    if (prefixType == null) {
      return true;
    }
    String importerPackage = file.packageName();
    // The round-18 R18-6 fold (thread 5020312307): a resolved prefix
    // whose file lives in the UNNAMED package — a DOTTED import
    // prefix (import Outer.Inner.*) or any on-demand import of an
    // unnamed-package type is javac-INVALID (JLS 7.5.1/7.5.3: the
    // outermost declaring type must belong to a named package);
    // the supplier consult retains (supplier-UNKNOWN), never a
    // PROVEN over the invalid import line. Checked BEFORE either
    // member branch (both the type-on-demand and static-on-demand
    // callers); a member-free prefix in a NAMED package keeps its
    // clear eligibility.
    if (prefixType.file().packageName().isBlank()) {
      return true;
    }
    // The CodeRabbit round on #350 (P-k22): JLS 7.5.3/7.5.4 require
    // the NAMED TYPE itself to be accessible — a package-private
    // holder cross-package errors the import line. The on-demand
    // consult treats the inaccessible prefix as a supplier-UNKNOWN
    // (the reason rides — the fail-closed observable is identical
    // to the confirmed-supplier one at this tier).
    if (!prefixAccessibleToImporter(
            prefixType.file(), prefixType.declarationStart(),
            importerPackage)) {
      return true;
    }
    List<SourceMetadataScannerState.TypeInfo> memberTypes =
        memberTypesOfName(prefixType.file(), prefixType.declaredName(),
            prefixType.declarationStart(), simpleName);
    if (!memberTypes.isEmpty()) {
      // The CodeRabbit round-17 R17-2/3/4 fold (threads 5011238089/
      // 5011238093/5011238098, PLAN-321 §33.2-33.4): the
      // immediate-edge validation runs BEFORE the direct-member
      // clear — an error-typed hierarchy edge (final, cyclic,
      // kind-incompatible, unpermitted-sealed, non-sealed-over-
      // ordinary) RETAINS the supplier (the reason rides), never a
      // PROVEN over the illegal hierarchy; the A6 exemption keeps
      // the binary-superclass clear. Private-member hiding over a
      // VALID edge is unchanged (the control cell).
      if (!directMemberEdgeValid(scanner, prefixType, inProgress)) {
        return true;
      }
      // Determinate: the declared member cuts the inherited chain
      // (JLS 8.5); the inherited consult never runs.
      if (memberTypes.size() > 1) {
        return true;
      }
      SourceMetadataScannerState.TypeInfo member = memberTypes.get(0);
      return importableToImporter(prefixType.file(), member, importerPackage)
          && (!staticRequired
              || staticEligible(prefixType.file(), member));
    }
    // No direct member type: the single-level inherited consult,
    // both directions; fields never supply type names.
    // The #351 item-20 / B9 identity read: the resolved prefix's
    // declarationStart is in hand — never re-resolve the header by
    // name render (a literal-$ collision picks the wrong
    // declaration).
    // The round-23 T3 fold (thread 5043574304), the supplier arm's
    // copy of prefixHierarchyKindResolving's facts-first clause
    // read — a legal escaped {@code \u0065xtends} spelling reads
    // clause-lessly to the textual scan and fell to the
    // member-free flat clear; the textual read stays as the
    // facts == null fallback.
    ExtendsClauseParse clause = clauseOfFactsOrTextual(prefixType);
    if (!clause.hasExtends()) {
      // The round-17 A3(ii)/R17-4 fold (thread 5011238098), as
      // amended by the round-18 R18-2 reviews: a non-sealed
      // declaration with NO extends clause fails closed; the
      // implements-only shape is CONSULTABLE on the direct arm
      // now (the sealed-superinterface admission), and the
      // INHERITED arm's implements retention stays fail-closed —
      // the receipted asymmetry (PLAN-321 §34.9).
      return clause.implementsClause()
          || WildcardBindingUniverse.declaresNonSealed(
              prefixType.file(), prefixType.declarationStart());
    }
    if (!clause.parseable() || !clause.singleName()
        || clause.implementsClause()) {
      return true;
    }
    WildcardBindingUniverse.TypeResolution superResolution =
        WildcardBindingUniverse.fullUniverseTypeFile(scanner,
            prefixType.file(), prefixType.declaredName(),
            clause.names().get(0), inProgress);
    if (superResolution.abstain() || superResolution.resolved() == null) {
      return true;
    }
    WildcardBindingUniverse.ResolvedType resolved =
        superResolution.resolved();
    // The CodeRabbit round-17 R17-2/3/4 fold (PLAN-321 §33.2-33.4):
    // the inherited arm runs the SAME shared immediate-edge gates
    // as the direct-member path — the R15-3 accessibility (wired
    // against the PREFIX's package, never the importer's — the
    // amendment-1 discipline), the R14-1 final gate, the R15-4
    // SYMMETRIC kind pairing, and the round-17 cyclic-pair +
    // sealed-permits consults — all consolidated in
    // inheritedEdgeGatesValid; a failed gate RETAINS the supplier,
    // never a PROVEN over the error-typed hierarchy.
    if (!inheritedEdgeGatesValid(scanner, prefixType, resolved,
        inProgress)) {
      return true;
    }
    List<SourceMetadataScannerState.TypeInfo> inheritedTypes =
        memberTypesOfName(resolved.file(), resolved.declaredName(),
            resolved.declarationStart(), simpleName);
    if (inheritedTypes.isEmpty()) {
      // The #351 item-20 / B9 identity read (the resolved
      // superclass's own header, at its declarationStart).
      // The round-23 T3 fold (thread 5043574304): the sibling
      // ancestor-header presence check the plan review caught —
      // FACTS-FIRST presence semantics (any extends OR implements
      // entry, either kind's representation, retains; a header
      // parse error retains), the textual keyword scan stays as
      // the facts == null fallback (the escaped-keyword blindness
      // receipted at the kind-lane site above).
      PermitsAstIndex.TypeFacts superFacts =
          WildcardBindingUniverse.parsedFactsAt(
              resolved.file(), resolved.declarationStart());
      if (superFacts != null) {
        return superFacts.parseErrorsInHeader() > 0
            || superFacts.extendsClause() != null
            || !superFacts.implementsEntries().isEmpty();
      }
      String superHeader = SourceMetadataScanner.maskStringLiterals(
          WildcardBindingUniverse.headerAtDeclaration(
              resolved.file(), resolved.declarationStart()));
      return WildcardBindingUniverse.topLevelKeywordIndex(superHeader,
              "extends", 0) >= 0
          || WildcardBindingUniverse.topLevelKeywordIndex(superHeader,
              "implements", 0) >= 0;
    }
    if (inheritedTypes.size() > 1) {
      return true;
    }
    SourceMetadataScannerState.TypeInfo member = inheritedTypes.get(0);
    // The round-3 bot's outside-diff finding: the inherited branch
    // gated on staticEligible unconditionally, while the
    // direct-member branch already conditions it on
    // staticRequired — an inherited NON-STATIC member type
    // through a type-import-on-demand (staticRequired=false) was
    // never recorded as a supplier. Mirror the direct branch's
    // conditional (the static-required caller keeps its gate).
    return InheritedSuperclassResolution.isInheritedIntoPackage(scanner,
            resolved.file(), member, prefixType.file().packageName())
        && importableToImporter(resolved.file(), member, importerPackage)
        && (!staticRequired
            || staticEligible(resolved.file(), member));
  }

  /** Adds one reason unless an identical one is already collected. */
  private static void addDeduplicated(List<String> reasons, String reason) {
    if (!reasons.contains(reason)) {
      reasons.add(reason);
    }
  }

  /**
   * The REFACTOR_cr17_01 extraction: the parsed extends clause of one
   * resolved prefix's masked header — the identical
   * header-parse preamble (the #351 item-20 / B9 identity read: the
   * resolved prefix's declarationStart is in hand, never a
   * name-render re-resolution) that {@code directMemberEdgeValid},
   * {@code onDemandSupplierPresent}, and
   * {@code prefixHierarchyKindResolving} each carried inline.
   * BEHAVIOR-IDENTICAL restructuring under the green suite; the
   * verdict mapping stays at each caller.
   *
   * <p>Shapes: {@code hasExtends} false — no extends keyword in the
   * header (the implements clause still reported);
   * {@code parseable} false — an unparseable (empty or bad) clause
   * slice, never a fabricated "no hierarchy" clear (the T-4 uniform
   * empty-slice rule); {@code names} — the clause's type names
   * (empty when unparseable).
   */
  private record ExtendsClauseParse(
      boolean hasExtends,
      boolean implementsClause,
      boolean parseable,
      List<String> names) {

    boolean singleName() {
      return parseable && names.size() == 1;
    }
  }

  static ExtendsClauseParse parseExtendsClause(
      WildcardBindingUniverse.ResolvedType prefixType) {
    return parseExtendsClause(prefixType, preparedHeader(prefixType));
  }

  /**
   * The round-23 T3 fold (thread 5043574304): the FACTS-FIRST clause
   * read the inherited-member consults consume —
   * {@code parsedFactsAt} + the header-error retention + the
   * kind-paired entries ({@link #factsExtendsClause}, the
   * singleExtendsName / hierarchyEdgesValid discipline). A legal
   * escaped {@code \u0065xtends} spelling (JLS 3.3 folds before
   * lexing, {@code parseErrorsInHeader == 0}) reaches the clause
   * here where the textual keyword scan read it clause-less.
   * {@code parseErrorsInHeader > 0} maps to the UNPARSEABLE clause
   * ({@code hasExtends} + {@code !parseable}): both callers
   * ({@code prefixHierarchyKindResolving},
   * {@code onDemandSupplierPresent}'s inherited arm) route it to
   * UNKNOWN/retain BEFORE any implements read — never a NON_TYPE
   * clear or a member-free flat clear over the error-typed header
   * (the r23t3-header-error-retains cell; a facts arm clearing over
   * a parse-error header would be a NEW fail-open, the thread's own
   * warning). The textual read stays as the facts == null fallback
   * (the R3 discipline — unparseable units already retain through
   * their own gates).
   */
  static ExtendsClauseParse clauseOfFactsOrTextual(
      WildcardBindingUniverse.ResolvedType prefixType) {
    PermitsAstIndex.TypeFacts prefixFacts =
        WildcardBindingUniverse.parsedFactsAt(
            prefixType.file(), prefixType.declarationStart());
    if (prefixFacts == null) {
      return parseExtendsClause(prefixType);
    }
    if (prefixFacts.parseErrorsInHeader() > 0) {
      return new ExtendsClauseParse(true, false, false, List.of());
    }
    return factsExtendsClause(prefixFacts);
  }

  /**
   * The E2 fold's single-extends-name read (thread 4995385584): the
   * prefix's single extends-clause name, or NULL for no parseable
   * single-name clause (the multi-name interface form and the
   * unparseable shapes) — the ExtendsClauseParse record stays
   * private (only the name rides).
   */
  static String singleExtendsName(
      WildcardBindingUniverse.ResolvedType prefixType) {
    // The recall pass's facts-first arm (the SIXTH textual reader the
    // E2 fold introduced — the exact hazard class hierarchyEdgesValid
    // documents: an escaped \u0065xtends spelling folds before
    // lexing with parseErrorsInHeader == 0 and reads as a
    // clause-less prefix textually, sending the inherited-head
    // resolution to the package-reading consult, which can mint the
    // unrelated-package false HIT the Q17bz cell was filed against).
    // The kind-paired facts read (an interface's extends ride
    // implementsEntries), matching factsExtendsClause's discipline.
    PermitsAstIndex.TypeFacts facts =
        WildcardBindingUniverse.parsedFactsAt(
            prefixType.file(), prefixType.declarationStart());
    if (facts != null) {
      if (facts.parseErrorsInHeader() > 0) {
        return null;
      }
      List<PermitsAstIndex.SupertypeEntry> entries =
          facts.kind() == com.sun.source.tree.Tree.Kind.INTERFACE
              ? facts.implementsEntries()
              : facts.extendsEntries();
      List<String> names = new ArrayList<>();
      for (PermitsAstIndex.SupertypeEntry entry : entries) {
        if (entry.extractable()) {
          names.add(entry.spelling());
        }
      }
      return names.size() == 1 ? names.get(0) : null;
    }
    ExtendsClauseParse clause = parseExtendsClause(prefixType);
    if (!clause.hasExtends() || !clause.parseable()
        || !clause.singleName()) {
      return null;
    }
    return clause.names().get(0);
  }

  /** The comment-stripped, literal-masked header — the shared read
   *  every TEXTUAL clause consult uses (the OCR round-5 perf fold:
   *  built ONCE and threaded; the pass-3 laziness fold scopes it
   *  to the FALLBACK path — the facts path consumes the parse
   *  index's entries instead). */
  private static String preparedHeader(
      WildcardBindingUniverse.ResolvedType prefixType) {
    // The F2 fold (the area-review round 1): the comment-strip
    // discipline every sibling clause read carries (the B.3/D3-T8
    // receipt — implementsNames, the permits/sealed reads): a
    // commented name must never feed typeNames and flip a verdict
    // in either direction (`extends /* Base */ Base` reads the
    // garbage token and abstains into the A6 exemption otherwise).
    return SourceMetadataScanner.maskStringLiterals(
        SourceMetadataScanner.stripComments(
            WildcardBindingUniverse.headerAtDeclaration(
                prefixType.file(), prefixType.declarationStart())));
  }

  private static ExtendsClauseParse parseExtendsClause(
      WildcardBindingUniverse.ResolvedType prefixType,
      String preparedHeader) {
    String header = preparedHeader;
    int extendsIndex =
        WildcardBindingUniverse.topLevelKeywordIndex(header, "extends", 0);
    boolean implementsClause =
        WildcardBindingUniverse.topLevelKeywordIndex(header, "implements", 0)
            >= 0;
    if (extendsIndex < 0) {
      return new ExtendsClauseParse(false, implementsClause, false,
          List.of());
    }
    int end = WildcardBindingUniverse.clauseEnd(header, extendsIndex);
    if (end < 0 || end <= extendsIndex + "extends".length()) {
      return new ExtendsClauseParse(true, implementsClause, false,
          List.of());
    }
    List<String> names = SourceMetadataScanner.typeNames(
        header.substring(extendsIndex + "extends".length(), end));
    return new ExtendsClauseParse(true, implementsClause, true, names);
  }

  /**
   * The DIRECT-MEMBER path's hierarchy validation (the historical
   * round-17/18 folds it accumulated are superseded): since the
   * round-19 §35 rewrite this is a one-line delegation to the ONE
   * admission predicate {@link #hierarchyEdgesValid} — the extends
   * half and the implements half compose there for CLASS prefixes
    * (the matrix's COMPOSITION rule, the @interface/record/enum
    * rejects, the A6 exemption, the per-name interface validation,
    * and the R17-4 fallback precondition); for INTERFACE prefixes
    * the extends half owns the whole admission and the implements
    * half is vacuous (the OCR pass-3 fold). Both callers (the supplier
   * lanes and the T-5 kind gate) inherit. The round-17/18
   * decision-order prose this javadoc once carried lives in the
   * predicate's own javadoc (the F3 fold — stale claims removed).
   */
  private static boolean directMemberEdgeValid(
      SourceMetadataScanner scanner,
      WildcardBindingUniverse.ResolvedType prefixType,
      Set<String> inProgress) {
    return hierarchyEdgesValid(scanner, prefixType, inProgress);
  }

  /**
   * The round-19 matrix-driven rewrite (PLAN-321 §35, the
   * owner's option-2 ruling): the ONE admission predicate. A
   * prefix P's hierarchy is valid iff EVERY edge admits per the
   * JLS matrix (§35.1):
   *
   * <p>EXTENDS: a CLASS takes one class-kind, non-final,
   * accessible, permits-admitting-if-sealed target; an INTERFACE
   * takes N interface-kind targets (each gated — the
   * interface-extends form finding 5023133708); an @INTERFACE
   * takes NO extends clause (javac: "'extends' not allowed"); a
   * RECORD/ENUM takes none. The A6 anySource exemption covers
   * the extends target ONLY, and scans the WALKED universe.
   *
   * <p>IMPLEMENTS: every resolved target is interface-kind (a
   * resolved class target rejects — 5023133820); every resolved
   * SEALED one admits P; unresolved entries are UNDECIDABLE —
   * retain. The slice ends at the first top-level '{' OR a
   * permits clause (5023133790). An @interface prefix with an
   * implements clause rejects (JLS 9.6.1). The kind derivation
   * (record/enum/@interface) comes from the TYPE-DECLARATION
   * match — any whitespace (5023133803); the @interface check is
   * FACTS-FIRST (Tree.Kind) with the textual reads as the R3
   * fallback (the pass-2 fold).
   *
   * <p>MODIFIER (evaluated across the COMPLETE supertype list):
   * P with ANY resolved sealed direct supertype carries
   * final/sealed/non-sealed — or is record/enum (implicitly
   * final). No sealed supertype at all: plain clears, non-sealed
   * rejects.
   *
   * <p>COMPOSITION (CLASS prefixes): the superclass admission AND
   * the superinterface admission must BOTH pass (5023297648) —
   * never either-or. INTERFACE prefixes: the extends half owns the
   * whole superinterface admission (the pass-3 vacuous fold) — the
   * implements half never re-adjudicates.
   */
  static boolean hierarchyEdgesValid(
      SourceMetadataScanner scanner,
      WildcardBindingUniverse.ResolvedType prefixType,
      Set<String> inProgress) {
    // The OCR round-3 MEDIUM fold (the escaped-keyword hazard): the
    // parse-only index's HEADER-ERROR fact is consulted FIRST — a
    // declaration whose header javac recovered with errors (the
    // illegal interface-implements shape, an escaped
    // {@code \u0069mplements} spelling invisible to every textual
    // read in this predicate) RETAINS, never a clear over the
    // error-typed hierarchy. NULL facts keep the textual path (the
    // R3 fallback discipline — unparseable units already retain
    // through their own gates).
    PermitsAstIndex.TypeFacts prefixFacts =
        WildcardBindingUniverse.parsedFactsAt(
            prefixType.file(), prefixType.declarationStart());
    if (prefixFacts != null
        && prefixFacts.parseErrorsInHeader() > 0) {
      return false;
    }
    // The kind derivation precedes everything (the @interface
    // "interface" hazard: TypeInfo.kind() reads "interface" for
    // annotation types — isAnnotationType is the separate check).
    boolean annotationPrefix = WildcardBindingUniverse.isAnnotationType(
        prefixType.file(), prefixType.declarationStart());
    boolean recordOrEnumPrefix = !annotationPrefix
        && WildcardBindingUniverse.declaresRecordOrEnum(
            prefixType.file(), prefixType.declarationStart());
    // The OCR pass-3 LOW folds: the textual header reads run ONLY on
    // the FALLBACK path (facts == null) — the facts path was paying
    // three full-header passes it discarded; and the presence check
    // consumes the ALREADY-COMPUTED implements list (the round-5
    // fold's own once-and-thread rule).
    String preparedHeader = prefixFacts == null
        ? preparedHeader(prefixType)
        : null;
    ExtendsClauseParse clause = prefixFacts != null
        ? factsExtendsClause(prefixFacts)
        : parseExtendsClause(prefixType, preparedHeader);
    List<String> implementsList = prefixFacts != null
        ? factsImplementsNames(prefixFacts)
        : WildcardBindingUniverse.implementsNames(prefixType,
            preparedHeader);
    // The OCR post-refactor HIGH fold (the LEGAL escaped keyword):
    // when the parse-only index owns the file, the CLAUSE READS are
    // facts-first — extendsEntries()/implementsEntries() carry the
    // clean tree-descended names, so a legal {@code \u0065xtends}
    // spelling (JLS 3.3 folds before lexing, NO header parse error)
    // reaches the extends gates instead of silently reading as a
    // clause-less prefix. The textual reads stay as the R3 fallback
    // (facts == null). The illegal shapes (empty-but-present
    // implements, interface-implements, @interface/record clauses)
    // all produce header PARSE ERRORS on the facts path — the gate
    // above already retained them — so the two presence checks and
    // the kind-clause rejects below are the FALLBACK path's own.
    if (prefixFacts == null
        && presentButEmptyImplements(preparedHeader,
            implementsList)) {
      return false;
    }
    if (annotationPrefix) {
      // An @interface takes NEITHER clause (javac: "'extends' not
      // allowed", JLS 9.6.1 has no implements).
      return implementsList.isEmpty()
          && !clause.hasExtends();
    }
    if (recordOrEnumPrefix && clause.hasExtends()) {
      // A record/enum takes NO extends clause.
      return false;
    }
    if (prefixFacts == null
        && plainInterfaceWithImplements(prefixType,
            preparedHeader)) {
      return false;
    }
    if (!clause.hasExtends()) {
      // No extends clause: the R17-4 fallback applies (no sealed
      // direct supertype can exist — the flag is false).
      return WildcardBindingUniverse.sealedSuperinterfaceAdmits(
          scanner, prefixType, implementsList, inProgress, false);
    }
    if (!clause.parseable()) {
      // The unparseable clause retains (fail-closed), before any
      // implements work — the OCR round-2 lazy fold.
      return false;
    }
    if (!clause.singleName()) {
      // Multi-name extends: legal ONLY for an interface prefix, and
      // NEVER over an empty slice — the OCR round-2 HIGH fold
      // restores the R10-8 uniform empty-slice retention (a
      // parseable-but-nameless slice is javac-rejected; the loop
      // over zero names must not fall through to the implements
      // half's plain-prefix clear). These early rejects run BEFORE
      // the implements walk (the OCR round-3 lazy correction: the
      // resolution consult never executes on a discarded path).
      if (clause.names().isEmpty()
          || !"interface".equals(
              WildcardBindingUniverse.typeKind(prefixType))) {
        return false;
      }
      // Sibling residual (round-24, thread 5048582039): a duplicate
      // extends name resolving to one declaration is javac-rejected
      // too — receipted in RESOLUTION-367-round23; the follow-up
      // owns the flag (this loop's resolutions hide inside
      // directMemberEdgeNameValid).
      for (String name : clause.names()) {
        if (!directMemberEdgeNameValid(scanner, prefixType, name,
            inProgress)) {
          return false;
        }
      }
      // The OCR pass-3 fold (the kind-pairing consequence): for an
      // INTERFACE prefix the extends half OWNS the whole
      // superinterface admission — the per-name loop just ran the
      // full gates (accessibility, kind pairing, cyclic, the
      // sealed-permits consult with its modifier requirement inside
      // supplierEdgeValid), and javac gives interfaces NO implements
      // clause. The implements half is VACUOUS here: re-feeding the
      // extends names to sealedSuperinterfaceAdmits would
      // re-adjudicate admitted targets (the A6-exempt binary-only
      // name retains via sawUndecidable where the extends half
      // cleared it — the Q17bv receipt), and the R17-4 fallback
      // must not reject a legal non-sealed interface over its
      // admitted sealed superinterface (the Q17ba receipt).
      return true;
    }
    // The single-name tail. The OCR pass-3 fold: for an INTERFACE
    // prefix the extends half owns the admission (the multi-name
    // tail's rule, verbatim) — the implements half is vacuous; a
    // CLASS prefix keeps the composition with the
    // sealedSuperclassPresent flag. The round-21 G7 fold (the recall
    // run's double-consult family): the single resolution consult is
    // hoisted ONCE and threaded — directMemberEdgeNameValid consumes
    // it through the resolution-taking overload, and the flag reads
    // the SAME result (the former sealedSuperclassPresent re-ran the
    // identical consult directMemberEdgeNameValid had just
    // performed; hierarchyEdgesValid sits on the resolveDotted hot
    // path, per direct-head hit).
    boolean interfacePrefix = "interface".equals(
        WildcardBindingUniverse.typeKind(prefixType));
    WildcardBindingUniverse.TypeResolution superResolution =
        WildcardBindingUniverse.fullUniverseTypeFile(scanner,
            prefixType.file(), prefixType.declaredName(),
            clause.names().get(0), inProgress);
    return directMemberEdgeNameValid(scanner, prefixType,
               clause.names().get(0), superResolution, inProgress)
        && (interfacePrefix
              || WildcardBindingUniverse.sealedSuperinterfaceAdmits(
                    scanner, prefixType, implementsList,
                    inProgress,
                    sealedSuperclassPresent(superResolution)));
  }

  /**
   * The OCR post-refactor HIGH fold's facts arm: the extends clause
   * from the parse-only index — the clean tree-descended names,
   * never the textual keyword scan. The OCR pass-3 MEDIUM fold: the
   * KIND-PAIRED mapping every sibling facts reader carries
   * (extendsClauseOfFacts, backEdgeNames) — javac's InterfaceTree
   * carries the extends list in getImplementsClause, so an
   * INTERFACE prefix's supertypes ride implementsEntries; reading
   * extendsEntries there (EMPTY) silently skipped the entire
   * extends half for interfaces. An empty-but-present clause or an
   * illegal kind clause cannot appear here (both produce header
   * parse errors, retained by the gate above), so parseable is
   * unconditionally true and the presence semantics ride the entry
   * list.
   */
  private static ExtendsClauseParse factsExtendsClause(
      PermitsAstIndex.TypeFacts facts) {
    List<PermitsAstIndex.SupertypeEntry> entries =
        facts.kind() == com.sun.source.tree.Tree.Kind.INTERFACE
            ? facts.implementsEntries()
            : facts.extendsEntries();
    List<String> names = new ArrayList<>();
    for (PermitsAstIndex.SupertypeEntry entry : entries) {
      if (entry.extractable()) {
        // The recall-run uniformity fold: spelling(), the same
        // accessor every Universe-side facts reader consumes
        // (identical to dottedForm for SupertypeEntry by
        // construction — both rebuilt from the tree parts — but ONE
        // accessor across the lanes keeps the claimed R3-fallback
        // parity checkable).
        names.add(entry.spelling());
      }
    }
    return new ExtendsClauseParse(!entries.isEmpty(),
        !facts.implementsEntries().isEmpty()
            && facts.kind() != com.sun.source.tree.Tree.Kind.INTERFACE,
        true, names);
  }

  /**
   * The implements list from the parse-only index — the clean
   * tree-descended names (implementsEntries). The kind-paired
   * mapping: an INTERFACE's implementsEntries ARE its extends list
   * (consumed by the extends half above), and an interface takes NO
   * implements clause — the list is empty for interface prefixes.
   * An @interface or interface with implements entries is a header
   * parse error (retained above); a class's entries feed the sealed
   * admission loop directly, so an escaped {@code \u0069mplements}
   * ENTRY reaches the gates the textual slice could not see.
   */
  private static List<String> factsImplementsNames(
      PermitsAstIndex.TypeFacts facts) {
    if (facts.kind() == com.sun.source.tree.Tree.Kind.INTERFACE) {
      return List.of();
    }
    List<String> names = new ArrayList<>();
    for (PermitsAstIndex.SupertypeEntry entry
        : facts.implementsEntries()) {
      if (entry.extractable()) {
        // The recall-run uniformity fold (the factsExtendsClause
        // sibling): spelling(), never dottedForm().
        names.add(entry.spelling());
      }
    }
    return names;
  }

  /**
   * The round-20 fold (thread 5025386883), extracted at the REFACTOR
   * pass: a PRESENT-but-EMPTY implements clause is javac-rejected —
   * implementsNames drops clause presence, so the textual fallback
   * path read {@code implements { }} as an absent clause and
   * cleared. The parse-error gate closes the facts path; this
   * presence check closes the FALLBACK path. The OCR pass-3 fold:
   * consumes the already-computed implements list — never a second
   * header slice. RECEIPTED fallback-path blindness (the synthesis
   * L4): the textual keyword scan is escaped-keyword-blind — a
   * legal {@code \u0069mplements \{\}} spelling reads absent here
   * and clears, the same fail-open residual class as
   * isAnnotationType's unterminated-comment receipt; the facts
   * path's parse-error gate owns every parse-covered file.
   */
  private static boolean presentButEmptyImplements(
      String preparedHeader, List<String> implementsList) {
    return WildcardBindingUniverse.topLevelKeywordIndex(
               preparedHeader, "implements", 0) >= 0
        && implementsList.isEmpty();
  }

  /**
   * The OCR round-2 MEDIUM fold (JLS 9.1.4), extracted at the
   * REFACTOR pass: a plain INTERFACE takes NO implements clause —
   * implementsNames reads the EXTENDS clause for interface prefixes,
   * so the illegal entries would be silently dropped and the edge
   * could clear over the error-typed hierarchy.
   */
  private static boolean plainInterfaceWithImplements(
      WildcardBindingUniverse.ResolvedType prefixType,
      String preparedHeader) {
    return "interface".equals(WildcardBindingUniverse.typeKind(prefixType))
        && WildcardBindingUniverse.topLevelKeywordIndex(
               preparedHeader, "implements", 0) >= 0;
  }

  /**
   * The F1 flag, extracted at the REFACTOR pass: a resolved sealed
   * direct SUPERCLASS (the single-name class extends target; a
   * multi-name clause is interface-only and never carries a
   * superclass — the flag stays false there). The scope discipline
   * matches directMemberEdgeNameValid's own resolution (the same
   * consult, one extra read).
   */
  private static boolean sealedSuperclassPresent(
      WildcardBindingUniverse.TypeResolution superResolution) {
    // The G7 fold: the resolution-taking form — the caller hoists
    // ONE consult and threads it (the former 4-arg form re-ran the
    // identical consult directMemberEdgeNameValid had just
    // performed on the resolveDotted hot path).
    if (superResolution == null || superResolution.abstain()
        || superResolution.resolved() == null) {
      return false;
    }
    return WildcardBindingUniverse.superclassIsSealed(
        superResolution.resolved().file(),
        superResolution.resolved().declarationStart());
  }

  /**
   * The per-name immediate-edge consult (the round-18 R18-5
   * extraction): one extends-clause name resolved and gated — the
   * A6 anySource exemption on abstention (thread 5021041788), the
   * shared inherited-edge gates on a hit. Shared by the single-name
   * and the interface multi-name paths.
   */
  private static boolean directMemberEdgeNameValid(
      SourceMetadataScanner scanner,
      WildcardBindingUniverse.ResolvedType prefixType,
      String name,
      Set<String> inProgress) {
    return directMemberEdgeNameValid(scanner, prefixType, name,
        WildcardBindingUniverse.fullUniverseTypeFile(scanner,
            prefixType.file(), prefixType.declaredName(), name,
            inProgress), inProgress);
  }

  /**
   * The G7 resolution-taking form: the caller may hoist ONE consult
   * (the single-name tail threads it to both the name gate and the
   * sealedSuperclassPresent flag — never a second identical
   * resolution on the hot path).
   */
  private static boolean directMemberEdgeNameValid(
      SourceMetadataScanner scanner,
      WildcardBindingUniverse.ResolvedType prefixType,
      String name,
      WildcardBindingUniverse.TypeResolution superResolution,
      Set<String> inProgress) {
    if (superResolution.abstain() || superResolution.resolved() == null) {
      // The round-24 gate (thread 5048582052): a TYPE-VARIABLE
      // supertype is javac-rejected ("unexpected type", probe
      // r24-3) — never the binary-only miss the A6 exemption below
      // exists for; T4's scopedAbstentionTracesTypeParameter
      // predicate preserves the tp abstention (fail-closed).
      if (WildcardBindingUniverse
          .scopedAbstentionTracesTypeParameter(
              prefixType.file(), prefixType.declaredName(), name)) {
        return false;
      }
      // The round-18 R18-3 fold (thread 5021041788): distinguish a
      // REJECTED source edge from a genuine miss before the A6
      // exemption — the exemption fires ONLY when NO source
      // declaration of the name exists anywhere (the binary-only
      // shape, extends Thread, cell Q17c); ANY source declaration
      // means the abstention is ambiguity/error-typed (a same-CU
      // rung reject like the final/kind gates, namesake
      // duplicates, import clashes, health-gated source
      // resolutions) and the supplier RETAINS (fail-closed) —
      // the abstention-cause map receipted in PLAN-321 §34.7.
      int lastDot = name.lastIndexOf('.');
      String simple = lastDot < 0 ? name
          : name.substring(lastDot + 1);
      return !anySourceDeclaration(scanner, simple);
    }
    return inheritedEdgeGatesValid(scanner, prefixType,
        superResolution.resolved(), inProgress);
  }

  /**
   * The round-18 R18-3 fold's A6 criterion (thread 5021041788,
   * PLAN-321 §34.7): true when ANY scanned source file declares a
   * type with this simple name. The direct-member A6 exemption
   * ("source-UNRESOLVABLE superclass") is exactly this test's
   * negative: a name with NO source declaration anywhere is the
   * binary-only shape (extends Thread); a name WITH one is a
   * source-visible edge whose resolution abstained for an
   * error-typed or ambiguous reason (same-CU rung rejects,
   * namesake duplicates, import clashes) — those RETAIN. The scan
   * includes NESTED declarations (the qualified-spelling arm's
   * simple segment is covered). O(files x types) per consult,
   * bounded by the scanned universe.
   */
  static boolean anySourceDeclaration(
      SourceMetadataScanner scanner, String simpleName) {
    // The round-19 §35 fold (5023133723): the scan covers the
    // WALKED universe — every declared root, admitted or not —
    // matching the resolution's own duplicate-abstention scope;
    // scanner.files() alone misses unselected-root declarations
    // whose duplicates drive the very abstention being exempted.
    for (SourceMetadataScannerState.SourceFile file
        : WildcardBindingUniverse.walkedSources(scanner)) {
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(file)) {
        if (simpleName.equals(type.name())) {
          return true;
        }
      }
    }
    return false;
  }

  /**
   * The shared immediate-edge gates (R15-3 accessibility, R14-1
   * final, R15-4 kind — the round-14/15 folds — plus the round-17
   * R17-2/3/4 cyclic-pair and sealed-permits consults via
   * {@link WildcardBindingUniverse#supplierEdgeValid}): the
   * inherited arm and the direct-member path run the SAME
   * predicate, wired against the PREFIX's package for
   * accessibility (the amendment-1 discipline — never the
   * importer's), the comment-stripped declaration prefix for the
   * modifiers, and the SYMMETRIC kind pairing.
   */
  private static boolean inheritedEdgeGatesValid(
      SourceMetadataScanner scanner,
      WildcardBindingUniverse.ResolvedType prefixType,
      WildcardBindingUniverse.ResolvedType resolved,
      Set<String> inProgress) {
    // The R15-3 fold (thread 5010190278): the imported superclass's
    // ACCESSIBILITY, wired against the PREFIX's package — javac's
    // error is superclass-vs-PREFIX-package at the extends site.
    if (!prefixAccessibleToImporter(
            resolved.file(), resolved.declarationStart(),
            prefixType.file().packageName())) {
      return false;
    }
    // The R14-1 fold (PLAN-321 §30.1): the FINAL-superclass gate —
    // a final superclass makes every hierarchy over it error-typed.
    if (WildcardBindingUniverse.superclassIsFinal(
            resolved.file(), resolved.declarationStart())) {
      return false;
    }
    // The R15-4 fold (thread 5010190287): the SYMMETRIC
    // compatibleSuperclassKind pairing — never a one-sided
    // interface test.
    if (!WildcardBindingUniverse.compatibleSuperclassKind(
            WildcardBindingUniverse.typeKind(prefixType),
            WildcardBindingUniverse.typeKind(resolved))) {
      return false;
    }
    // The round-17 R17-2/3/4 consult: the direct cyclic pair and
    // the sealed-permits admission (the cross-file directional
    // extension included).
    return WildcardBindingUniverse.supplierEdgeValid(scanner, prefixType,
        resolved, inProgress);
  }

  private WildcardBindingSuppliers() {}
}
