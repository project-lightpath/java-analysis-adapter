package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The T-5/T-6 single-static-import kind gate and on-demand supplier
 * consults, split from {@link WildcardBindingUniverse} (PLAN-320;
 * behavior identical). Tri-state for {@code import static P.N;}:
 * TYPE on an importer-accessible, static-eligible member type
 * (direct or single-level inherited); NON_TYPE when no type is
 * displaced; UNKNOWN — the abstention — on unresolvable or
 * unenumerable shapes. Receipts: P-k1..P-k21, PLAN-320 §6.
 */
final class WildcardBindingSuppliers {

  /**
   * The tri-state: TYPE, NON_TYPE (nothing displaced), UNKNOWN
   * (the abstention). The TYPE answer travels with its member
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
   * The resolving decision (#350 round-2 fold, PLAN-320 §9c): the
   * inherited consult threads the resolution guard, and the TYPE
   * case carries the member's ACTUAL declaring ResolvedType
   * (R11-6; declaration identities are compared, never import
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
    // P-k22: JLS 7.5.3/7.5.4 — the NAMED TYPE itself must be
    // accessible (every enclosing level checked); an inaccessible
    // prefix abstains, never member classification.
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
      // R17-2/3/4 (PLAN-321 §33.2): validate the immediate edge
      // BEFORE the TYPE mint — an error-typed edge answers UNKNOWN,
      // never a DEFINITE over the illegal hierarchy.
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
    // (R4-3 — never the lexical enclosing walk). P-k23: a field
    // does NOT hide an inherited member TYPE — the field consult
    // runs only where JLS 8.5 hiding determinately cuts the chain.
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
   * inherited, importer-accessible, static-eligible member type;
   * UNKNOWN on the unenumerable shapes (R18-7, never a NON_TYPE
   * fall-through past a live second level); NON_TYPE on the
   * verifiably flat, member-free hierarchy.
   */
  private static KindDecision prefixHierarchyKindResolving(
      SourceMetadataScanner scanner,
      WildcardBindingUniverse.ResolvedType prefixType,
      String simpleName,
      String importerPackage,
      Set<String> inProgress) {
    // B9 identity read: never re-resolve the header by name render.
    // Round-23 T3 (thread 5043574304): the clause read is
    // FACTS-FIRST — an escaped \u0065xtends spelling reads
    // clause-less to the textual scan; the textual read stays as
    // the facts == null fallback.
    ExtendsClauseParse clause = clauseOfFactsOrTextual(prefixType);
    if (!clause.hasExtends()) {
      // The review-B A.4 fold: an unnamed-package prefix makes the
      // import javac-invalid (JLS 7.5.1/7.5.3) — the kind consult
      // answers UNKNOWN, never a TYPE mint.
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
    // Round-15 sibling-sweep fold (PLAN-321 §31.3/§31.4): the SAME
    // accessibility and kind gates as onDemandSupplierPresent —
    // never a TYPE mint or NON_TYPE clear over an error-typed
    // hierarchy.
    if (!prefixAccessibleToImporter(
            resolved.file(), resolved.declarationStart(),
            prefixType.file().packageName())) {
      return KindDecision.of(StaticImportKind.UNKNOWN);
    }
    // R14-1 (PLAN-321 §30.1): a FINAL superclass makes the
    // hierarchy error-typed — UNKNOWN, never a TYPE mint nor a
    // NON_TYPE clear.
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
    // R17-3 (thread 5011238093): the cyclic-pair + sealed-permits
    // consults via supplierEdgeValid — an invalid edge is UNKNOWN,
    // never a mint nor a clear over the error-typed hierarchy.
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
    // B9 identity read (the superclass's own header, at its
    // declarationStart). Round-23 T3 (thread 5043574304):
    // FACTS-FIRST presence — any extends OR implements entry or a
    // header parse error retains; the textual scan is the facts ==
    // null fallback.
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
   * The member TYPES of the name declared DIRECTLY on one level
   * ({@code typeContaining == declared + "$" + name}), in
   * declaration order; duplicates are illegal Java, scanned
   * textually. R9-2 (thread 5003807142): render equality PLUS the
   * resolved-declaration positional identity (the #349 discipline).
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
    // R11-2 (thread 5005389859): IDENTITY selection — read the
    // resolved declarationStart, never the first render match
    // (the #349 discipline).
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
    // must carry no `=`/`(` outside annotation groups.
    // R-k26 (thread 4987756561, PLAN-320 §9e): every boundary and
    // window below reads ANNOTATION-MASKED text — the mask is
    // LENGTH-PRESERVING, so the indices still align; raw-text
    // scans stop inside annotations and lose the modifier (the
    // cell 17c RED).
    String annotationMasked = maskAnnotationGroups(masked);
    int statementStart = Math.max(annotationMasked.lastIndexOf(';', staticAt) + 1,
        Math.max(annotationMasked.lastIndexOf('{', staticAt) + 1,
            annotationMasked.lastIndexOf('}', staticAt) + 1));
    // P-k31 (#350 round-3 fold, PLAN-320 §9d): a candidate inside
    // an annotation group's argument list is a REFERENCE, never a
    // declarator — a group extending past nameAt rejects; one
    // ending before it leaves the candidate eligible.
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
    // REVIEW_320: the checks read the CANDIDATE'S OWN SEGMENT with
    // its annotation groups stripped — legal annotated shapes
    // pass, adversarial brace-carrying shapes reject.
    String stripped = stripAnnotationGroups(segmentPrefix);
    if (stripped.contains("=") || stripped.contains("(")) {
      return false;
    }
    if (stripped.indexOf('{') >= 0 || stripped.indexOf('}') >= 0) {
      return false;
    }
    // The verifier round on #350: angle brackets are untracked, so
    // a TYPE-ARGUMENT occurrence could pass as a declarator — a
    // field declarator's segment prefix never needs `<` or `>`;
    // generics-typed fields reject fail-closed (PLAN-320 §9b).
    if (stripped.indexOf('<') >= 0 || stripped.indexOf('>') >= 0) {
      return false;
    }
    // P-k24 + the verifier round: the `static` token and the
    // candidate must share ONE field declaration — a declaration
    // BODY's `{` never follows `=`, `{`, `,`, `]`, or `)`, so any
    // brace from a class body or initializer block rejects here (a
    // method body is guarded by the segment clean check's `(`
    // rejection). The window reads through the annotation mask.
    String window = annotationMasked.substring(staticAt, nameAt);
    // P-k32/P-k35 (PLAN-320 §9e): a `){`-preceded brace admits
    // ONLY in the INITIALIZER context — a depth-zero `=` EARLIER
    // in the window; the check runs AT the brace, positionally.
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
    // a method-body or static-initializer local never qualifies.
    if (!isAtMemberLevel(typeFile, declared, masked, nameAt)) {
      return false;
    }
    // R7-14: the COMPLETE declarator modifier list — `static
    // public String Path` reads the same as the reversed order.
    // P-k26 + threads 4987756561/4991316015: the window starts at
    // the annotation-mask declaration boundary and drops every
    // BRACE BODY — an anonymous-class method's modifiers inside an
    // earlier initializer are NOT the field's (cells 17c/18e).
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
    // R-k27 (thread 4991132760, PLAN-320 §9g): a depth-zero `=`
    // starts EXPRESSION context — every later declarator of the
    // list sits after an earlier sibling's initializer, where `<`
    // is a COMPARISON unless it opens a genuine type-argument
    // scope (the §9h completion, thread 4991316023: `new`-preceded,
    // `.`-preceded, and `::` forms).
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
        // P-k34/R-k27 (PLAN-320 §9e/§9g): at declarator depth a
        // `<` opens a TYPE-ARGUMENT scope (its comma never splits,
        // so the angle guard rejects fail-closed); after the
        // statement's first depth-zero `=` only a `new`- or
        // `.`-preceded `<` opens the scope — every other
        // expression `<` is a comparison. The clamp keeps a stray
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
   * expression — opens a genuine TYPE-ARGUMENT scope (the §9h
   * completion, thread 4991316023): preceded by `.` or a method
   * reference's `::`; following `new` (JLS 15.9, possibly
   * qualified); or its matching `&gt;` is followed by `::` (JLS
   * 15.13). Every other expression-context `&lt;` is a comparison
   * operator.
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
    // Fresh-eyes round on the 9f fold: an UNTERMINATED group (`@Foo(`
    // to EOF) is clamped — the group blanks to EOF and every
    // position stays aligned (fail-closed, the candidate degrades
    // to UNPROVABLE).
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
    // P-k25 + the verifier round: trailing dimensions tolerate
    // whitespace inside the pair; a COMMA ends a declarator. The
    // segment checks guard the qualifiers. P-k33 (PLAN-320 §9e):
    // JLS 8.3 permits ANNOTATED dimensions — the shared helper
    // skips whitespace and annotation GROUPS before each `[` pair.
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
   * The {@code import static P.*;} supplier reasons: one
   * {@code static_on_demand_supplier:<P>} per prefix supplying (or
   * possibly supplying) the name as a TYPE — direct or
   * single-level inherited, both disciplines required; a failing
   * declared member cuts the chain (JLS 8.5); fields and methods
   * never supply; unresolvable or unenumerable prefixes are
   * supplier-UNKNOWN (fail-closed). Consulted ONLY at the
   * abstention guard — a definite exit outranks an on-demand
   * supplier (JLS 6.4.1, P-k13).
   */
  static List<String> staticOnDemandSupplierReasons(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName) {
    String masked =
        SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
    List<String> reasons = new ArrayList<>();
    Matcher matcher = Pattern
        // REVIEW_320: every quantifier POSSESSIVE — the
        // non-possessive dotted chain overflows the regex stack on
        // deep-dotted rejected shapes; the possessive failure is
        // linear and the whitespace-tolerant boundaries still match.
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
   * The {@code import P.N.*;} type-on-demand supplier reasons (JLS
   * 7.5.2, PLAN-321 §2.3): the static arm's machinery
   * ({@code onDemandSupplierPresent}, {@code staticRequired} FALSE)
   * over the SHARED {@link WildcardBindingResolution#onDemandImportedPackages}
   * view. One-segment prefixes are the package consult's only when
   * they resolve nowhere (R13-2); a declared-duplicate prefix is
   * its own supplier; a binary-only prefix is supplier-UNKNOWN
   * (R10-7). Consulted ONLY at the abstention guard.
   */
  static List<String> typeOnDemandSupplierReasons(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName) {
    List<String> reasons = new ArrayList<>();
    for (String prefix
        : WildcardBindingResolution.onDemandImportedPackages(file)) {
      // R13-2 (thread 5009206408, PLAN-321 §29.2/§29.5): a
      // one-segment prefix resolving as a type is a blank-package
      // declaration — the import is javac-invalid, so the reason
      // rides unconditionally; the same-package shape is the
      // registered #264 residual.
      if (prefix.indexOf('.') < 0) {
        WildcardBindingUniverse.TypeResolution oneSegment =
            WildcardBindingUniverse.resolveDottedResolution(scanner, prefix);
        if (oneSegment.abstain() || oneSegment.resolved() != null) {
          addDeduplicated(reasons, "on_demand_type_supplier:" + prefix);
        }
        continue;
      }
      // A DOTTED prefix is grammatically ambiguous between a
      // package and a type-prefix reading; javac resolves the
      // prefix itself. A DECLARED type prefix consults the member
      // machinery; a prefix resolving NOWHERE with no binary
      // classfile is the package consult's (no reason here); a
      // DECLARED DUPLICATE prefix is the ambiguity's own supplier
      // (the count-exposing consult abstains BEFORE the binary
      // probe, R1-1); a BINARY-ONLY prefix is supplier-UNKNOWN,
      // probed at EVERY $-join split s=0..n-1 (R1-2, bounded at n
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
   * prefix (R1-2): split s means segments[0..s-1] are the package,
   * segments[s..n-1] the top-level type with its nested members
   * (`$`-joined); s=0 is the whole-prefix-as-type reading. Bounded
   * at n probes; literal `$` characters are preserved (P18).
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
   * The {@code import p.*;} package-on-demand supplier reasons (JLS
   * 7.5.2, PLAN-321 §2.3): one {@code on_demand_package_supplier:<p>}
   * per package supplying (or possibly supplying) the name — a
   * declared accessible top-level type (duplicates are the
   * ambiguity's own supplier), a binary classfile, or an
   * UNREADABLE probe (R10-7, abstain). The M3/N2 identity
   * exclusion (per-spelling, thread 4995195870): no reason only
   * when the supplier IS the canonical binding AND no other
   * supplier exists. Probes are supplier-relative, never the
   * rung-5 derivation. Consulted ONLY at the abstention guard.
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
        // (a member of a same-named class renders the same dotted
        // form but is not package content). R1-3: javac imports
        // only ACCESSIBLE types through the on-demand form — an
        // inaccessible declaration supplies NOTHING (probe P-r1c).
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
      // relative — probed at EVERY reading (R1-2, bounded at n+1
      // probes).
      BinaryProbes probes = probeClassfiles(scanner,
          memberClassfiles(importedPackage, simpleName));
      // The round-15 OCR fold (#4): the probed-spelling list is
      // loop-invariant over the canonical FQNs — hoisted (the
      // per-FQN regeneration was pure waste).
      java.util.Set<String> probedSpellings =
          new java.util.HashSet<>(
              memberClassfiles(importedPackage, simpleName));
      if (probes.found() || probes.unreadable()) {
        // R10-7 (the R1-4 fold): found and unreadable flags carry
        // SEPARATELY — an unreadable entry can never prove the
        // canonical identity. F-cr5-4 (thread 4995195870): the
        // identity reads the CANONICAL SPELLING'S OWN state, never
        // the aggregate; the aggregate UNREADABLE block is retained.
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
   * The merged binary probe outcome for a set of classfile
   * spellings: FOUND (any spelling found anywhere) carried
   * SEPARATELY from UNREADABLE (any entry unreadable — R10-7/R1-4:
   * a FOUND must not erase an UNREADABLE probed on another entry),
   * plus the PER-SPELLING state (F-cr5-4, thread 4995195870) so
   * the canonical exclusion reads the CANONICAL SPELLING'S OWN
   * state, never the aggregate.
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
   * The canonical FQN's own classfile spelling (R3-5): dotted
   * segments join with slashes — the TOP-LEVEL reading, exact for
   * the registry's top-level canonicals. A NESTED canonical's
   * classfile is not derivable without resolution, so that shape
   * over-abstains (the safe direction; residual receipted in
   * PLAN-321 §6).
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
   * gate (static arm) or the 7.5.2 static-free twin (type-on-demand
   * arm). Package-private (T-6, #321): the qualified head ladder's
   * (b') stage consults it.
   *
   * <p>Recursion guard (R1-6): the inherited consult's
   * {@code fullUniverseTypeFile} call must receive the CALLER'S
   * guard set VERBATIM (entry gates pass {@code null} — one
   * persistent set per entry; the ladder passes its live set);
   * minting a fresh set here would recurse to StackOverflowError
   * on the cyclic shape. The round-17 fold threads the SAME set
   * through directMemberEdgeValid too.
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
    // R18-6 (thread 5020312307): a resolved prefix in the UNNAMED
    // package makes the import javac-INVALID (JLS 7.5.1/7.5.3) —
    // the consult retains (supplier-UNKNOWN), never a PROVEN over
    // the invalid import line.
    if (prefixType.file().packageName().isBlank()) {
      return true;
    }
    // P-k22: an inaccessible named prefix is a supplier-UNKNOWN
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
      // R17-2/3/4 (PLAN-321 §33.2-33.4): immediate-edge validation
      // runs BEFORE the direct-member clear — an error-typed edge
      // RETAINS the supplier, never a PROVEN over the illegal
      // hierarchy; the A6 exemption keeps the binary-superclass
      // clear.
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
    // B9 identity read: never re-resolve the header by name render.
    // Round-23 T3 (thread 5043574304): the clause read is
    // FACTS-FIRST — an escaped \u0065xtends spelling reads
    // clause-less to the textual scan; the textual read stays as
    // the facts == null fallback.
    ExtendsClauseParse clause = clauseOfFactsOrTextual(prefixType);
    if (!clause.hasExtends()) {
      // R17-4 as amended by R18-2 (thread 5011238098): non-sealed
      // with no extends fails closed; the direct-vs-inherited
      // implements asymmetry is receipted (PLAN-321 §34.9).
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
    // R17-2/3/4 (PLAN-321 §33.2-33.4): the inherited arm runs the
    // SAME shared immediate-edge gates (R15-3 accessibility against
    // the PREFIX's package, R14-1 final, R15-4 kind pairing, the
    // cyclic/sealed consults) — a failed gate RETAINS the supplier.
    if (!inheritedEdgeGatesValid(scanner, prefixType, resolved,
        inProgress)) {
      return true;
    }
    List<SourceMetadataScannerState.TypeInfo> inheritedTypes =
        memberTypesOfName(resolved.file(), resolved.declaredName(),
            resolved.declarationStart(), simpleName);
    if (inheritedTypes.isEmpty()) {
      // B9 identity read (the superclass's own header). Round-23
      // T3 (thread 5043574304): FACTS-FIRST presence — any extends
      // OR implements entry or a header parse error retains; the
      // textual scan is the facts == null fallback.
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
   * The parsed extends clause of one resolved prefix's masked
   * header (the REFACTOR_cr17_01 extraction; the #351 item-20 / B9
   * identity read — the declarationStart is in hand, never a
   * name-render re-resolution). Shapes: {@code hasExtends} false —
   * no extends keyword in the header; {@code parseable} false — an
   * unparseable (empty or bad) slice, never a fabricated "no
   * hierarchy" clear (the T-4 empty-slice rule); {@code names} —
   * the clause's type names (empty when unparseable).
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
   * The FACTS-FIRST clause read the inherited-member consults
   * consume (round-23 T3, thread 5043574304): {@code parsedFactsAt}
   * + the header-error retention + the kind-paired entries. A
   * legal escaped {@code \u0065xtends} spelling (JLS 3.3 folds
   * before lexing, {@code parseErrorsInHeader == 0}) reaches the
   * clause here where the textual keyword scan read it clause-less;
   * {@code parseErrorsInHeader > 0} maps to the UNPARSEABLE clause
   * so both callers retain BEFORE any implements read — never a
   * clear over the error-typed header. The textual read stays as
   * the facts == null fallback (the R3 discipline).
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
    // The facts-first arm (the escaped \u0065xtends hazard class —
    // an escaped spelling folds before lexing and reads
    // clause-less textually): the kind-paired facts read (an
    // interface's extends ride implementsEntries), matching
    // factsExtendsClause's discipline.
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
   * The DIRECT-MEMBER path's hierarchy validation: since the
   * round-19 §35 rewrite, a one-line delegation to the ONE
   * admission predicate {@link #hierarchyEdgesValid} — the extends
   * and implements halves compose there for CLASS prefixes; for
   * INTERFACE prefixes the extends half owns the whole admission
   * and the implements half is vacuous. Both callers (the supplier
   * lanes and the T-5 kind gate) inherit.
   */
  private static boolean directMemberEdgeValid(
      SourceMetadataScanner scanner,
      WildcardBindingUniverse.ResolvedType prefixType,
      Set<String> inProgress) {
    return hierarchyEdgesValid(scanner, prefixType, inProgress);
  }

  /**
   * The round-19 matrix-driven rewrite (PLAN-321 §35, the owner's
   * option-2 ruling): the ONE admission predicate — a prefix P's
   * hierarchy is valid iff EVERY extends and implements edge
   * admits per the JLS matrix (§35.1: kind pairing, final,
   * accessibility, sealed-permits; the A6 anySource exemption
   * covers the extends target only, over the WALKED universe).
   * MODIFIER (across the complete supertype list): with a resolved
   * sealed direct supertype P carries final/sealed/non-sealed or
   * is record/enum; with none, plain clears and non-sealed
   * rejects. COMPOSITION: CLASS prefixes require BOTH halves;
   * INTERFACE prefixes' extends half owns the whole admission.
   * Thread receipts: 5023133708/5023133820/5023133790/
   * 5023133803/5023297648.
   */
  static boolean hierarchyEdgesValid(
      SourceMetadataScanner scanner,
      WildcardBindingUniverse.ResolvedType prefixType,
      Set<String> inProgress) {
    // OCR round-3 MEDIUM fold: the parse index's HEADER-ERROR fact
    // is consulted FIRST — a header javac recovered with errors
    // RETAINS, never a clear over the error-typed hierarchy (NULL
    // facts keep the textual path, the R3 fallback).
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
    // OCR post-refactor HIGH fold: on the facts path the CLAUSE
    // READS are facts-first — a legal escaped {@code \u0065xtends}
    // spelling reaches the extends gates instead of reading as a
    // clause-less prefix. The illegal shapes produce header parse
    // errors retained by the gate above, so the presence checks and
    // kind-clause rejects below are the FALLBACK path's own.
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
      // Multi-name extends: legal ONLY for an interface prefix,
      // NEVER over an empty slice (the R10-8 empty-slice
      // retention); the early rejects run BEFORE the implements
      // walk (never resolve on a discarded path).
      if (clause.names().isEmpty()
          || !"interface".equals(
              WildcardBindingUniverse.typeKind(prefixType))) {
        return false;
      }
      // Round-24 receipt (5048582039): duplicate extends names resolving to one declaration are javac-rejected too ('repeated interface') — follow-up owns the flag (RESOLUTION-367-round23).
      for (String name : clause.names()) {
        if (!directMemberEdgeNameValid(scanner, prefixType, name,
            inProgress)) {
          return false;
        }
      }
      // OCR pass-3 fold: for an INTERFACE prefix the extends half
      // OWNS the whole superinterface admission — the implements
      // half is VACUOUS here (re-adjudication would retain the
      // A6-exempt binary-only name via sawUndecidable, the Q17bv
      // receipt, and reject a legal non-sealed interface over an
      // admitted sealed superinterface, the Q17ba receipt).
      return true;
    }
    // The single-name tail: for an INTERFACE prefix the extends
    // half owns the admission; a CLASS prefix keeps the composition
    // with the sealedSuperclassPresent flag. Round-21 G7: the
    // single resolution consult is hoisted ONCE and threaded (this
    // predicate sits on the resolveDotted hot path).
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
   * The facts arm's extends clause — the clean tree-descended
   * names, with the KIND-PAIRED mapping (an INTERFACE prefix's
   * supertypes ride implementsEntries; reading extendsEntries there
   * silently skipped the extends half for interfaces). Illegal
   * kinds cannot appear here (header parse errors retain above), so
   * parseable is unconditionally true and the presence semantics
   * ride the entry list.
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
   * Round-20 fold (thread 5025386883): a PRESENT-but-EMPTY
   * implements clause is javac-rejected — the textual fallback read
   * it as absent and cleared (the facts path is closed by the
   * parse-error gate; this check closes the FALLBACK path,
   * consuming the already-computed implements list). RECEIPTED
   * fallback blindness (the synthesis L4): the textual scan is
   * escaped-keyword-blind — a legal {@code \u0069mplements}
   * spelling reads absent here and clears; the facts path's
   * parse-error gate owns every parse-covered file.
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
      // R18-3 (thread 5021041788): the A6 exemption fires ONLY
      // when NO source declaration of the name exists anywhere
      // (the binary-only shape); ANY source declaration means the
      // abstention is ambiguity/error-typed and the supplier
      // RETAINS (the abstention-cause map, PLAN-321 §34.7).
      int lastDot = name.lastIndexOf('.');
      String simple = lastDot < 0 ? name
          : name.substring(lastDot + 1);
      return !anySourceDeclaration(scanner, simple);
    }
    return inheritedEdgeGatesValid(scanner, prefixType,
        superResolution.resolved(), inProgress);
  }

  /**
   * The R18-3 A6 criterion (thread 5021041788, PLAN-321 §34.7):
   * true when ANY scanned source file declares a type with this
   * simple name (NESTED declarations included; the round-19 §35
   * fold scans the WALKED universe, matching the resolution's own
   * duplicate-abstention scope). The direct-member A6 exemption
   * ("source-UNRESOLVABLE superclass") is exactly this test's
   * negative. O(files x types) per consult.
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
