package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Issue — the T-5 tier of the from-scratch decomposition
 * (the plan): the single-static-import KIND GATE and rung 6's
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
 * <p>Fail-closed divergences from the reference (
 * the plan §6): duplicate member-type declarations (illegal Java,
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
   * The resolving decision (the earlier fold:
   * the plan §9c): the inherited consult threads the resolution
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
    // CROSS-SLICE RECEIPT (S2b-3): this kind-gate lane still consumes
    // the NAME-RENDER 3-arg overloads (prefixAccessibleToImporter by
    // declared render, memberTypesOfName without the positional
    // identity) — those migration hunks ride S2b-3 by owner
    // ruling; NOT migrated in S2a.
    // The review finding (P-k22): JLS 7.5.3/7.5.4 require
    // the NAMED TYPE itself to be accessible — a package-private
    // holder cross-package errors the import line ("Holder is not
    // public in p") and the kind gate must abstain, never classify
    // its members. Every ENCLOSING level is checked (the
    // importableToImporter discipline reused per level; the
    // same-CU private-nesting shape abstains fail-closed with the
    // member-TYPE arm's own discipline).
    if (!prefixAccessibleToImporter(
            prefixType.file(), prefixType.declaredName(),
            importerPackage)) {
      return KindDecision.of(StaticImportKind.UNKNOWN);
    }
    List<SourceMetadataScannerState.TypeInfo> memberTypes =
        memberTypesOfName(prefixType.file(), prefixType.declaredName(),
            simpleName);
    if (memberTypes.size() > 1) {
      // Illegal Java (scanned textually past the duplicate): the
      // fail-closed divergence from the reference's anyMatch.
      return KindDecision.of(StaticImportKind.UNKNOWN);
    }
    if (memberTypes.size() == 1) {
      SourceMetadataScannerState.TypeInfo member = memberTypes.get(0);
      if (importableToImporter(prefixType.file(), member, importerPackage)
          && staticEligible(prefixType.file(), member)) {
        // The merge of: the kind gate's walk-side gates consume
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
    // (R4-3 — never the lexical enclosing walk). The the earlier review
    // round on (P-k23): a field does NOT hide an inherited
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
    // The item-20 / B9 identity read: the resolved prefix's
    // declarationStart is in hand — never re-resolve the header by
    // name render (a literal-$ collision picks the wrong
    // declaration).
    // CROSS-SLICE RECEIPT (S2b-3): this kind-gate lane's 3-arg
    // name-render reads (memberTypesOfName below) stay un-migrated —
    // those migration hunks ride S2b-3 by owner ruling; NOT migrated
    // in S2a (the consumed-fact sweep's registered residual). The
    // lane's TEXTUAL header reads below are un-migrated in the SAME
    // class: the header read directly below is literal-masked but
    // NOT comment-stripped (a /* extends Foo */ comment reads as a
    // live extends), and the extends slice feeding typeNames below
    // carries no wildcard scan (a G<?> extends slice reduces
    // to "G"); the twin reads further down share both gaps. All
    // three ride S2b-3 with the kind gate.
    String header = SourceMetadataScanner.maskStringLiterals(
        WildcardBindingUniverse.headerAtDeclaration(
            prefixType.file(), prefixType.declarationStart()));
    int extendsIndex =
        WildcardBindingUniverse.topLevelKeywordIndex(header, "extends", 0);
    boolean implementsClause =
        WildcardBindingUniverse.topLevelKeywordIndex(header, "implements", 0)
            >= 0;
    if (extendsIndex < 0) {
      return implementsClause
          ? KindDecision.of(StaticImportKind.UNKNOWN)
          : KindDecision.of(StaticImportKind.NON_TYPE);
    }
    // The T-4 uniform empty-slice rule: an empty or unparseable
    // slice is never a fabricated "no hierarchy" clear.
    int end = WildcardBindingUniverse.clauseEnd(header, extendsIndex);
    if (end < 0 || end <= extendsIndex + "extends".length()) {
      return KindDecision.of(StaticImportKind.UNKNOWN);
    }
    List<String> names = SourceMetadataScanner.typeNames(
        header.substring(extendsIndex + "extends".length(), end));
    if (names.isEmpty() || names.size() > 1 || implementsClause) {
      return KindDecision.of(StaticImportKind.UNKNOWN);
    }
    WildcardBindingUniverse.TypeResolution superResolution =
        WildcardBindingUniverse.fullUniverseTypeFile(scanner,
            prefixType.file(), prefixType.declaredName(), names.get(0),
            inProgress);
    if (superResolution.abstain() || superResolution.resolved() == null) {
      return KindDecision.of(StaticImportKind.UNKNOWN);
    }
    WildcardBindingUniverse.ResolvedType resolved =
        superResolution.resolved();
    List<SourceMetadataScannerState.TypeInfo> inheritedTypes =
        memberTypesOfName(resolved.file(), resolved.declaredName(),
            simpleName);
    if (inheritedTypes.size() > 1) {
      return KindDecision.of(StaticImportKind.UNKNOWN);
    }
    if (inheritedTypes.size() == 1) {
      SourceMetadataScannerState.TypeInfo member = inheritedTypes.get(0);
      if (InheritedSuperclassResolution.isInheritedIntoPackage(scanner,
              resolved.file(), member, prefixType.file().packageName())
          && importableToImporter(resolved.file(), member, importerPackage)
          && staticEligible(resolved.file(), member)) {
        // The-merge discipline, same as the direct member arm:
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
    // The item-20 / B9 identity read (the resolved superclass's
    // own header, at its declarationStart).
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
   * are illegal Java, scanned textually).
   */
  private static List<SourceMetadataScannerState.TypeInfo> memberTypesOfName(
      SourceMetadataScannerState.SourceFile file,
      String declared,
      String simpleName) {
    List<SourceMetadataScannerState.TypeInfo> matches = new ArrayList<>();
    for (SourceMetadataScannerState.TypeInfo member
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (simpleName.equals(member.name())
          && SourceMetadataScanner.typeContaining(file, member.start())
              .equals(declared + "$" + simpleName)) {
        matches.add(member);
      }
    }
    return matches;
  }

  /**
   * The member TYPES of the name declared DIRECTLY on one level
   * ({@code typeContaining == declared + "$" + name}), in
   * declaration order; duplicates are illegal Java, scanned
   * textually. R9-2: render equality PLUS the
   * resolved-declaration positional identity (S2a's 4-arg form —
   * the on-demand consult's B9 identity reads pass the resolved
   * {@code declarationStart}, never a name-render re-resolution).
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
  private static boolean prefixAccessibleToImporter(
      SourceMetadataScannerState.SourceFile file,
      String declared,
      String importerPackage) {
    SourceMetadataScannerState.TypeInfo level = null;
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (SourceMetadataScanner.typeContaining(file, type.start())
          .equals(declared)) {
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
   * The POSITIONAL-IDENTITY form (S2a's Proposal A wiring — the
   * frozen 3-arg-int overload): the level is located by its
   * declarationStart, never a name-render re-resolution (a literal-$
   * render collision picks the wrong declaration). The
   * {@code (SourceFile, String, String)} form stays for the S2b-3
   * region's callers, byte-identical.
   */
  static boolean prefixAccessibleToImporter(
      SourceMetadataScannerState.SourceFile file,
      int declarationStart,
      String importerPackage) {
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
  // Package-private (the CR5 qualifier-guard consult — visibility
  // only, the declarationPrefixForModifiers precedent): the
  // single-static arm reads the prefix's field members to classify
  // the imported member's kind.
  static boolean accessibleStaticFieldOnPrefix(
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
    // the plan §9e): every boundary/window below reads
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
    // The fold ( the plan §9d; probe P-k31):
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
    // REVIEW_320 (the adversarial round, refined at the): the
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
    // The verifier round on the folds: angle brackets are
    // UNTRACKED by the depth walk (a `<` never opens a tracked
    // scope), so the P-k25 `,`-terminator let a TYPE-ARGUMENT
    // occurrence (`static Map<Path, String> m;`) pass as a
    // declarator — a run-verified false DEFINITE. A field
    // declarator's own segment prefix never needs `<` or `>`:
    // generics-typed fields (`static Map<String, int[]> Path;`)
    // reject fail-closed (lost precision,
    // §9b) — the safe direction over the untracked-scope class.
    if (stripped.indexOf('<') >= 0 || stripped.indexOf('>') >= 0) {
      return false;
    }
    // The review finding (P-k24) + the verifier round:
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
    // annotation mask (the the, now
    // positional — annotations between `static` and the candidate
    // are spaces in the mask).
    String window = annotationMasked.substring(staticAt, nameAt);
    // The analysis-chain follow-ups (the plan §9e, P-k32 + the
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
    // The review finding (P-k26) + the analysis-chain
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
    // The R-k27 fold (4991132760, the plan §9g): a depth-zero `=`
    // starts EXPRESSION context for the rest of the statement —
    // every later declarator of the list sits after an earlier
    // sibling's initializer, where `<` is a COMPARISON operator
    // (`earlier = 1 < 2, Path;`) unless it opens a genuine type
    // argument scope (the 9h completion, 4991316023, the plan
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
        // The analysis-chain follow-up (the plan §9e, P-k34): at
        // declarator depth a `<` opens a TYPE-ARGUMENT scope — the
        // comma inside (`Triple<String, Path, String>`) never
        // splits, so the `<` lands in the candidate's own segment
        // prefix and the angle guard rejects it fail-closed. The
        // R-k27 refinement (the plan §9g): before the statement's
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
   * forms (the 9h completion, 4991316023, the plan §9h): the token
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
    // The review finding (P-k25) + the verifier round:
    // trailing dimensions tolerate whitespace INSIDE the pair
    // (`Path [ ]`), and a COMMA ends a declarator (`static int
    // Path, other;` — the earlier declarator is still a field).
    // The segment checks guard the qualifiers: an initializer's
    // argument carries `=`/`(` in its segment, a TYPE-ARGUMENT
    // occurrence carries `<`/`>`, and an annotation-argument
    // occurrence is rejected by the containment check before the
    // strip — none reaches the modifier read.
    // The dimension walk (the analysis-chain follow-up, the plan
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
  // Rung 6 — the static-on-demand supplier consult (T-5's charter
  // arm; the type-on-demand/package-on-demand/binary consults are
  // T-6's).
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
   * the reason (fail-closed; T-6 owns the binary tri-state
   * consults); FIELDS and METHOD members never supply type names
   * (P-k1b/P-k1c). The consult runs ONLY at the ladder's
   * abstention guard — a definite exit outranks an on-demand
   * supplier by JLS 6.4.1 (P-k13) and can never see these reasons.
   */
  static List<String> staticOnDemandSupplierReasons(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName) {
    List<String> reasons = new ArrayList<>();
    // Facts-first: the facts carry the folded holder spelling; the
    // star shape and static flag are structural, a sentinel is never
    // a prefix. The regex below stays the degradation lane,
    // byte-identical.
    List<PermitsAstIndex.ImportFact> facts =
        SourceMetadataScannerFileExtracts.importFacts(file);
    if (facts != null) {
      for (PermitsAstIndex.ImportFact fact : facts) {
        if (fact.staticImport() && fact.onDemand() && !fact.errorSentinel()) {
          String prefix = fact.qualifiedName();
          // Proposal A (S2a): the 6-arg form threads the
          // hierarchy edge gates (directMemberEdgeValid /
          // inheritedEdgeGatesValid) — the static lane passes
          // staticRequired=true, the caller's guard set stays NULL
          // (the entry-gate discipline the 4-arg form kept).
          if (onDemandSupplierPresent(scanner, file, prefix, simpleName,
              true, null)) {
            addDeduplicated(reasons, "static_on_demand_supplier:" + prefix);
          }
        }
      }
      // Union arm (a sentinel unit keeps the textual retain); the FOLDED
      // on-demand sentinel registers the sentinel marker — the same
      // folded-hole closure as the prefix view's marker.
      for (PermitsAstIndex.ImportFact fact : facts) {
        if (fact.sentinelSupplies(file.source())) {
          addDeduplicated(reasons, "static_on_demand_supplier:<sentinel>");
        }
      }
      if (SourceMetadataScannerFileExtracts.importSentinelPresent(file)) {
        addTextualSupplierReasons(scanner, file, simpleName, reasons);
      }
      return reasons;
    }
    addTextualSupplierReasons(scanner, file, simpleName, reasons);
    return reasons;
  }

  /** The textual arm of {@link #staticOnDemandSupplierReasons}: the
   *  malformed-retain matcher for both lanes. */
  private static void addTextualSupplierReasons(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName, List<String> reasons) {
    String masked =
        SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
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
      // The sibling capture — the same ignorable-character
      // normalization, javac-faithful UNIFORMLY (the boundary-probe
      // correction: javac drops the whole ignorable class mid-token)
      // — these reasons run only at the ladder's abstention guard
      // and never mint; the mint-side risk is the single-type import
      // captures' own (the sibling capture's family).
      String prefix =
          SourceMetadataScannerState.normalizeAnnotationText(matcher.group(1));
      // Proposal A (S2a): the textual arm's call migrates to the
      // 6-arg form with the same static-lane observable
      // (staticRequired=true, guard set NULL).
      if (onDemandSupplierPresent(scanner, file, prefix, simpleName,
          true, null)) {
        addDeduplicated(reasons, "static_on_demand_supplier:" + prefix);
      }
    }
  }

  /**
   * True when the on-demand base type supplies (or may supply) the
   * name — the Proposal A delta (S2a, owner-ruled static-lane
   * live): the R17-2/3/4 hierarchy edge gates run BEFORE every clear
   * (the direct-member path through {@code directMemberEdgeValid},
   * the inherited path through {@code inheritedEdgeGatesValid} — an
   * error-typed edge RETAINS the supplier, never a PROVEN over the
   * illegal hierarchy; the A6 exemption keeps the binary-superclass
   * clear); the clause read is FACTS-FIRST
   * ({@code clauseOfFactsOrTextual} — an escaped {@code \u0065xtends}
   * spelling reaches the gates ONLY on the facts arm (the textual
   * fallback stays escape-blind, its registered residual); R18-6's unnamed-package retain and
   * R17-4's non-sealed retain ride the no-extends arm).
   *
   * <p>Recursion guard (R1-6): the inherited consult's
   * {@code fullUniverseTypeFile} call must thread whatever guard set
   * is LIVE at the call site — DROPPING a live set (minting fresh
   * while the caller's set is in use) would recurse to
   * StackOverflowError on the cyclic shape. Both production callers
   * (the facts lane and the textual degradation lane of this
   * consult) carry NO live set at their call sites — they pass
   * {@code null}, and a NULL call-site set mints a FRESH
   * {@code HashSet} PER fullUniverseTypeFile CONSULT (Universe's
   * null-guard), not one persistent set per entry: the entry's
   * sibling consults (the superclass resolution, the hierarchy
   * edges' per-name resolutions) each carry their own bounded
   * guard; recursion is bounded per-consult, and the ladder threads
   * its live set when it has one. The declaration-IDENTITY set
   * is a SEPARATE per-admission set that {@code hierarchyEdgesValid}
   * mints fresh — it is not the recursion guard and does not thread
   * here (the supplier-lane cross-clause dup is the follow-up's
   * registered residual).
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
    // R18-6: a resolved prefix in the UNNAMED
    // package makes the import javac-INVALID (JLS 7.5.1/7.5.3) —
    // the consult retains (supplier-UNKNOWN), never a PROVEN over
    // the invalid import line. The retain is UNCONDITIONAL by
    // probe: even the
    // same-unnamed-package single-static shape is javac-rejected
    // ("cannot find symbol")'s proposed legal
    // shape does not exist; importerPackage is not a gate input.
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
      // Determinate FIRST: a MULTI-member prefix
      // retains either way (both arms return true), so the expensive
      // hierarchy validation is skipped for it — behavior identical,
      // the O(resolutions) walk saved.
      if (memberTypes.size() > 1) {
        return true;
      }
      // R17-2/3/4: immediate-edge validation
      // runs BEFORE the direct-member clear — an error-typed edge
      // RETAINS the supplier, never a PROVEN over the illegal
      // hierarchy; the A6 exemption keeps the binary-superclass
      // clear.
      if (!directMemberEdgeValid(scanner, prefixType, inProgress)) {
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
    // The clause read is FACTS-FIRST — an escaped \u0065xtends spelling reads
    // clause-less to the textual scan; the textual read stays as
    // the facts == null fallback.
    ExtendsClauseParse clause = clauseOfFactsOrTextual(prefixType);
    if (!clause.hasExtends()) {
      // R17-4 as amended by R18-2: non-sealed with no extends fails
      // closed; the direct-vs-inherited implements asymmetry is a
      // documented divergence.
      return clause.implementsClause()
          || WildcardBindingUniverse.declaresNonSealed(
              prefixType.file(), prefixType.declarationStart());
    }
    if (!clause.parseable() || !clause.singleName()
        || clause.implementsClause()) {
      return true;
    }
    return inheritedChainSupplies(scanner, prefixType,
        clause.names().get(0), simpleName, staticRequired,
        importerPackage, inProgress);
  }

  /**
   * The inherited-chain tail of the on-demand consult: the single
   * extends name resolved, the shared inherited-edge gates applied
   * (a failed gate RETAINS), the superclass's member types read,
   * and the final inherited-into-package/importable/static-eligible
   * conjunction. The superclass's own header hierarchy read retains
   * on an empty member set (the B9 identity read, facts-first).
   */
  private static boolean inheritedChainSupplies(
      SourceMetadataScanner scanner,
      WildcardBindingUniverse.ResolvedType prefixType,
      String superName,
      String simpleName,
      boolean staticRequired,
      String importerPackage,
      Set<String> inProgress) {
    WildcardBindingUniverse.TypeResolution superResolution =
        WildcardBindingUniverse.fullUniverseTypeFile(scanner,
            prefixType.file(), prefixType.declaredName(),
            superName, inProgress);
    if (superResolution.abstain() || superResolution.resolved() == null) {
      return true;
    }
    WildcardBindingUniverse.ResolvedType resolved =
        superResolution.resolved();
    // R17-2/3/4: the inherited arm runs the
    // SAME shared immediate-edge gates (R15-3 accessibility against
    // the PREFIX's package, R14-1 final, R15-4 kind pairing, the
    // cyclic/sealed consults) — a failed gate RETAINS the supplier.
    if (!inheritedEdgeGatesValid(scanner, prefixType, resolved,
        inProgress)) {
      return true;
    }
    // The inherited-arm R17-4/F1 composition, AFTER the cheap
    // immediate-edge gates (perf order): the REAL
    // sealedSuperclassPresent flag threads here (the F1 fold: the
    // modifier rule rides the superclass admission; the implements
    // fallback must not re-apply the reject); the empty-implements
    // consult admits (sealed superclass) or retains (the R17-4
    // tail over non-sealed/ordinary). This arm is entered only
    // with a parseable SINGLE extends name and no implements
    // clause (the kind-masked flag; an interface with an illegal
    // implements clause is a PARSE error, retained upstream at the
    // clause read) — the consult is the modifier-rule composition,
    // never an implements walk.
    String prefixHeader =
        WildcardBindingUniverse.preparedHeaderOf(prefixType);
    if (!WildcardBindingUniverse.sealedSuperinterfaceAdmits(scanner,
        prefixType,
        WildcardBindingUniverse.implementsNames(prefixType,
            prefixHeader),
        inProgress,
        sealedSuperclassPresent(superResolution),
        new HashSet<>(), prefixHeader)) {
      return true;
    }
    List<SourceMetadataScannerState.TypeInfo> inheritedTypes =
        memberTypesOfName(resolved.file(), resolved.declaredName(),
            resolved.declarationStart(), simpleName);
    if (inheritedTypes.isEmpty()) {
      // B9 identity read (the superclass's own header). FACTS-FIRST
      // presence — any extends OR implements entry or a header
      // parse error retains; the
      // textual scan is the facts == null fallback.
      PermitsAstIndex.TypeFacts superFacts =
          WildcardBindingUniverse.parsedFactsAt(
              resolved.file(), resolved.declarationStart());
      if (superFacts != null) {
        // the union (the R17-4 twin): a NON-SEALED declaration
        // with no extends/implements is a javac SEMANTIC error
        // (parseErrorsInHeader == 0), so the clause presence checks
        // alone would clear over the rejected hierarchy — the
        // declaresNonSealed retain mirrors the prefix-side no-extends
        // arm.
        //
        // RAW presence reads (#448 PRESENCE polarity): the entry lists
        // are read for PRESENCE, never for names — `class C implements
        // int` parses clean with the entry carrying NO wildcard and NO
        // array flag (probe receipt, pinned 17.0.21.1+2), so an
        // admissibility view would read absent here and mint a
        // definite verdict over the rejected hierarchy. Allowlisted
        // in NeverAdmittedEntryRoutingTest.
        return superFacts.parseErrorsInHeader() > 0
            || superFacts.extendsClause() != null
            || !superFacts.implementsEntries().isEmpty()
            || WildcardBindingUniverse.declaresNonSealed(
                resolved.file(), resolved.declarationStart());
      }
      String superHeader = SourceMetadataScanner.maskStringLiterals(
          SourceMetadataScanner.stripComments(
              WildcardBindingUniverse.headerAtDeclaration(
                  resolved.file(), resolved.declarationStart())));
      // The stripComments discipline the prefix-side preparedHeader
      // carries (S2a the): a `/* extends Foo */`
      // comment inside the superclass header must never read as a
      // live extends. The declaresNonSealed twin of the facts arm
      // rides the textual fallback too.
      return WildcardBindingUniverse.topLevelKeywordIndex(superHeader,
              "extends", 0) >= 0
          || WildcardBindingUniverse.topLevelKeywordIndex(superHeader,
              "implements", 0) >= 0
          || WildcardBindingUniverse.declaresNonSealed(
              resolved.file(), resolved.declarationStart());
    }
    if (inheritedTypes.size() > 1) {
      return true;
    }
    SourceMetadataScannerState.TypeInfo member = inheritedTypes.get(0);
    // The resolved superclass's OWN edges validated before the member
    // clear (javac-probed: `Mid extends FinalBase` draws "cannot
    // inherit from final" — Mid is error-typed, so its member cannot
    // supply; a skipped validation would reach the member
    // conjunction and mint the confirm over rejected source). The
    // shared hierarchyEdgesValid walk; the consult is bounded by a
    // DEFENSIVE COPY of the threaded set seeded with the resolved
    // identity — the mutual-recursion arc (this consult ->
    // hierarchyEdgesValid -> the resolution consults -> the supplier
    // lane -> this consult) terminates at the re-entrant edge
    // (fail-closed abstain, the deeper-hierarchy rule).
    Set<String> guarded = new HashSet<>(
        inProgress == null ? java.util.Set.of() : inProgress);
    guarded.add(resolved.file().path() + "#"
        + resolved.declarationStart());
    if (!hierarchyEdgesValid(scanner, resolved, guarded)) {
      return true;
    }
    // The staticEligible gate mirrors the direct-member branch:
    // conditional on staticRequired. REGISTERED RESIDUAL: every
    // in-tree caller passes staticRequired=true (the two static
    // on-demand consult lanes); the false arm — an inherited
    // NON-STATIC member type recorded as a supplier through a
    // type-import-on-demand — has no in-tree caller today and rides
    // the S2b type-on-demand lane that will call it.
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
   * header (the B9 identity read — the declarationStart is in
   * hand, never a
   * name-render re-resolution). Shapes: {@code hasExtends} false —
   * no extends keyword in the header; {@code parseable} false — an
   * unparseable slice (bad content, or the exact-boundary
   * `extends{` form), never a fabricated "no hierarchy" clear (the
   * T-4 empty-slice rule); {@code names} — the clause's type names
   * (empty when unparseable). A whitespace-empty slice
   * (`extends {`) parses present with ZERO names — zero names
   * never clear either (the readers retain on the empty list).
   */
  record ExtendsClauseParse(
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
   * consume: {@code parsedFactsAt}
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

  /** The comment-stripped, literal-masked header — the shared read
   *  every TEXTUAL clause consult uses; built ONCE per call. Both
   *  sealed-superinterface seekers consume it (the implements
   *  fallback consult reads the implements slice even on the
   *  facts-owned path); the FACTS path's clause ENTRY reads come
   *  from the parse index instead. */
  private static String preparedHeader(
      WildcardBindingUniverse.ResolvedType prefixType) {
    // The comment-strip discipline every sibling clause read carries
    // (implementsNames, the permits/sealed reads): a
    // commented name must never feed typeNames and flip a verdict
    // in either direction (`extends /* Base */ Base` reads the
    // garbage token and abstains into the A6 exemption otherwise).
    return SourceMetadataScanner.maskStringLiterals(
        SourceMetadataScanner.stripComments(
            WildcardBindingUniverse.headerAtDeclaration(
                prefixType.file(), prefixType.declarationStart())));
  }

  // Package-private: the empty-slice cell pins the TEXTUAL
  // reader directly — the facts-arm fixture is parse-error-shadowed.
  static ExtendsClauseParse parseExtendsClause(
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
    // (the TEXTUAL lane): a WILDCARD in the extends slice
    // makes the clause present-but-NON-PARSEABLE (the facts lane's
    // wildcardPresent observable, mirrored) — typeNames would strip
    // the wildcard to a clean name and the consumers would admit over
    // the shape javac rejects; both callers retain on parseable=false
    // (hierarchyEdgesValid's unparseable arm, the on-demand
    // consult's retain). The slice scan reuses the Universe-side
    // paren-shielded helper (the same END discipline as clauseEnd).
    if (WildcardBindingUniverse.sliceContainsWildcard(
            header, extendsIndex, "extends".length(), true)) {
      return new ExtendsClauseParse(true, implementsClause, false,
          List.of());
    }
    List<String> names = SourceMetadataScanner.typeNames(
        header.substring(extendsIndex + "extends".length(), end));
    return new ExtendsClauseParse(true, implementsClause, true, names);
  }

  /**
   * The DIRECT-MEMBER path's hierarchy validation: a one-line
   * delegation to the ONE admission predicate
   * {@link #hierarchyEdgesValid} — the extends
   * and implements halves compose there for CLASS prefixes; for
   * INTERFACE prefixes the extends half owns the whole admission
   * and the implements half is vacuous. The SUPPLIER LANES inherit
   * (the on-demand consult's direct-member clear runs the edge
   * gates first); the T-5 kind gate does NOT — its own hierarchy
   * consult rides the S2b-3 hunks (the name-render kind-gate lane).
   */
  private static boolean directMemberEdgeValid(
      SourceMetadataScanner scanner,
      WildcardBindingUniverse.ResolvedType prefixType,
      Set<String> inProgress) {
    return hierarchyEdgesValid(scanner, prefixType, inProgress);
  }

  /**
   * The ONE admission predicate: a prefix P's
   * hierarchy is valid iff EVERY extends and implements edge
   * admits per the JLS matrix (kind pairing, final,
   * accessibility, sealed-permits; the A6 anySource exemption
   * covers the extends target only, over the WALKED universe).
   * MODIFIER (across the complete supertype list): with a resolved
   * sealed direct supertype P carries final/sealed/non-sealed or
   * is record/enum; with none, plain clears and non-sealed
   * rejects. COMPOSITION: CLASS prefixes require BOTH halves;
   * INTERFACE prefixes' extends half owns the whole admission.
   *: ONE shared declaration-identity set threads through the
   * extends AND implements halves — a repeated resolution across
   * the clauses ("repeated interface"/duplicate hierarchy) rejects.
   */
  static boolean hierarchyEdgesValid(
      SourceMetadataScanner scanner,
      WildcardBindingUniverse.ResolvedType prefixType,
      Set<String> inProgress) {
    // The parse index's HEADER-ERROR fact is consulted FIRST — a
    // header javac recovered with errors
    // RETAINS, never a clear over the error-typed hierarchy (NULL
    // facts keep the textual path, the R3 fallback).
    PermitsAstIndex.TypeFacts prefixFacts =
        WildcardBindingUniverse.parsedFactsAt(
            prefixType.file(), prefixType.declarationStart());
    if (prefixFacts != null
        && prefixFacts.parseErrorsInHeader() > 0) {
      return false;
    }
    // The textual header reads run ONLY on the FALLBACK path
    // (facts == null); on the facts path the threaded header is NULL
    // and the consult builds its own when its textual gates need one
    // (the the note — the consult's gate is belt-and-
    // braces there, the shape gate already ran). The presence check
    // consumes the
    // ALREADY-COMPUTED implements list (once-and-thread).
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
    // The sequential clause-shape verdicts run in their historical
    // order — a non-null verdict IS the predicate's answer.
    Boolean shapeVerdict = prefixClauseShapeRejects(
        prefixFacts, prefixType, preparedHeader, clause,
        implementsList);
    if (shapeVerdict != null) {
      return shapeVerdict;
    }
    //: the shared declaration-identity set across the extends
    // AND implements halves (keyed (path, declarationStart)); a
    // same-physical-file path alias is caught by the in-loop
    // samePhysicalFile checks within a clause — cross-clause path
    // aliases are a.
    Set<String> resolvedIdentities = new HashSet<>();
    if (!clause.hasExtends()) {
      // No extends clause: the R17-4 fallback applies (no sealed
      // direct supertype can exist — the flag is false).
      return WildcardBindingUniverse.sealedSuperinterfaceAdmits(
          scanner, prefixType, implementsList, inProgress, false,
          resolvedIdentities, preparedHeader);
    }
    if (!clause.parseable()) {
      // The unparseable clause retains (fail-closed), before any
      // implements work.
      return false;
    }
    if (!clause.singleName()) {
      return multiNameExtendsAdmits(scanner, prefixType, clause,
          inProgress, resolvedIdentities);
    }
    // The single-name tail: for an INTERFACE prefix the extends
    // half owns the admission; a CLASS prefix keeps the composition
    // with the sealedSuperclassPresent flag. G7: the single
    // resolution consult is hoisted ONCE and threaded (this
    // predicate sits on the resolveDotted hot path).
    boolean interfacePrefix = "interface".equals(
        WildcardBindingUniverse.typeKind(prefixType));
    WildcardBindingUniverse.TypeResolution superResolution =
        WildcardBindingUniverse.fullUniverseTypeFile(scanner,
            prefixType.file(), prefixType.declaredName(),
            clause.names().get(0), inProgress);
    return directMemberEdgeNameValid(scanner, prefixType,
               clause.names().get(0), superResolution, inProgress,
               resolvedIdentities)
        && (interfacePrefix
              || WildcardBindingUniverse.sealedSuperinterfaceAdmits(
                    scanner, prefixType, implementsList,
                    inProgress,
                    sealedSuperclassPresent(superResolution),
                    resolvedIdentities, preparedHeader));
  }

  /**
   * The PRESENT-but-EMPTY implements reject, both lanes (
   * union): TEXTUAL — a present keyword with an empty parsed list is
   * javac-rejected; FACTS — a present implementsEntries list whose
   * names all vanish (non-extractable or wildcard) parses CLEAN (the
   * rejection is attribution-time — probe: `class C
   * implements I<?>[]` -> "unexpected type" with parseErrorsInHeader
   * == 0), so the parse-error gate does not close the facts path.
   * CLASS-kind only on the facts arm (an interface's
   * implementsEntries ARE its extends list by the kind-paired
   * mapping — present-empty is the interface's normal shape there).
   */
  private static boolean presentButEmptyImplementsEitherLane(
      PermitsAstIndex.TypeFacts prefixFacts,
      WildcardBindingUniverse.ResolvedType prefixType,
      String preparedHeader,
      List<String> implementsList) {
    if (prefixFacts == null) {
      return presentButEmptyImplements(preparedHeader,
          implementsList);
    }
    // RAW presence read (#448 PRESENCE polarity): the raw list is the
    // point here — `class C implements int` parses clean with the
    // entry carrying NO wildcard and NO array flag (probe receipt,
    // pinned 17.0.21.1+2), so it is present-but-invisible to every
    // admissibility filter; routing this read through
    // admissibleEntries would stop THIS gate from firing and clear
    // over the attribution-rejected hierarchy (the fail-open
    // direction). Allowlisted in NeverAdmittedEntryRoutingTest.
    return !"interface".equals(
               WildcardBindingUniverse.typeKind(prefixType))
        && !prefixFacts.implementsEntries().isEmpty()
        && implementsList.isEmpty();
  }

  /**
   * The sequential clause-shape verdicts, in their historical order
   * — the tri-state shape: NULL keeps the walk going; a non-null
   * Boolean IS the predicate's answer (FALSE from a shape reject,
   * the @interface arm's own conjunction otherwise).
   */
  private static Boolean prefixClauseShapeRejects(
      PermitsAstIndex.TypeFacts prefixFacts,
      WildcardBindingUniverse.ResolvedType prefixType,
      String preparedHeader,
      ExtendsClauseParse clause,
      List<String> implementsList) {
    // The kind derivation precedes everything (the @interface
    // "interface" hazard: TypeInfo.kind() reads "interface" for
    // annotation types — isAnnotationType is the separate check).
    boolean annotationPrefix = WildcardBindingUniverse.isAnnotationType(
        prefixType.file(), prefixType.declarationStart());
    boolean recordOrEnumPrefix = !annotationPrefix
        && WildcardBindingUniverse.declaresRecordOrEnum(
            prefixType.file(), prefixType.declarationStart());
    // A never-admitted implements entry (WILDCARD or ARRAY —
    // implementsNeverAdmittedPresent delegates to anyNeverAdmitted
    // and covers both kinds) is present-but-
    // never-admitted — the implements clause reads NON-PARSEABLE
    // (retain), presence preserved. BOTH lanes: the facts arm reads
    // the parsed flags; the TEXTUAL fallback reads the clause SLICE —
    // implementsNames strips the generic arguments (`I<?>` reads the
    // clean "I"), so a `?` in the masked/stripped implements slice is
    // the wildcard's only textual trace (the array's textual twin
    // rides the present-empty gate below).
    if (prefixFacts != null
        ? implementsNeverAdmittedPresent(prefixFacts)
        : WildcardBindingUniverse.textualWildcardInClauses(
            preparedHeader)) {
      return Boolean.FALSE;
    }
    // On the facts path the CLAUSE
    // READS are facts-first — a legal escaped {@code \u0065xtends}
    // spelling reaches the extends gates instead of reading as a
    // clause-less prefix. The illegal shapes produce header parse
    // errors retained by the gate above, so the presence checks and
    // kind-clause rejects below are the FALLBACK path's own.
    // The PRESENT-but-EMPTY implements reject, BOTH lanes: the
    // textual arm reads the keyword + the parsed list; the facts
    // twin closes the attribution-time shape
    // (: `class C implements I<?>[]` parses CLEAN,
    // so the parse-error gate does not close the facts path).
    if (presentButEmptyImplementsEitherLane(prefixFacts, prefixType,
        preparedHeader, implementsList)) {
      return Boolean.FALSE;
    }
    if (annotationPrefix) {
      // An @interface takes NEITHER clause (javac: "'extends' not
      // allowed", JLS 9.6.1 has no implements).
      return implementsList.isEmpty()
          && !clause.hasExtends();
    }
    if (recordOrEnumPrefix && clause.hasExtends()) {
      // A record/enum takes NO extends clause.
      return Boolean.FALSE;
    }
    if (prefixFacts == null
        && plainInterfaceWithImplements(prefixType,
            preparedHeader)) {
      return Boolean.FALSE;
    }
    return null;
  }

  /**
   * The interface MULTI-NAME extends arm: legal ONLY for an
   * interface prefix, NEVER over an empty slice (the R10-8
   * empty-slice retention); the early rejects run BEFORE the
   * implements walk (never resolve on a discarded path).
   */
  private static boolean multiNameExtendsAdmits(
      SourceMetadataScanner scanner,
      WildcardBindingUniverse.ResolvedType prefixType,
      ExtendsClauseParse clause,
      Set<String> inProgress,
      Set<String> resolvedIdentities) {
    if (clause.names().isEmpty()
        || !"interface".equals(
            WildcardBindingUniverse.typeKind(prefixType))) {
      return false;
    }
    //: duplicate extends names resolving to one declaration
    // are javac-rejected too ('repeated interface') — the shared
    // resolved-identity set rejects the repeat.
    // (probed P2): the REPEATED-SPELLING dedup fires BEFORE the
    // resolution and the A6 exemption — `extends Gone, Gone` with
    // no source Gone would otherwise exempt both unresolvable
    // copies and admit.
    Set<String> spellings = new HashSet<>();
    for (String name : clause.names()) {
      if (!spellings.add(name)) {
        return false;
      }
      if (!directMemberEdgeNameValid(scanner, prefixType, name,
          WildcardBindingUniverse.fullUniverseTypeFile(scanner,
              prefixType.file(), prefixType.declaredName(), name,
              inProgress),
          inProgress, resolvedIdentities)) {
        return false;
      }
    }
    // For an INTERFACE prefix the extends half OWNS the whole
    // superinterface admission — the implements half is VACUOUS
    // here (re-adjudication would retain the A6-exempt
    // binary-only name via sawUndecidable, and reject a legal
    // non-sealed interface over an admitted sealed
    // superinterface).
    return true;
  }

  /**
   * The facts arm's extends clause — the clean tree-descended
   * names, with the KIND-PAIRED mapping (an INTERFACE prefix's
   * supertypes ride implementsEntries; reading extendsEntries there
   * silently skipped the extends half for interfaces). Illegal
   * kinds cannot appear here (header parse errors retain above), so
   * parseable is unconditionally true and the presence semantics
   * ride the entry list — EXCEPT the #399 never-admitted shape
   * (anyNeverAdmitted): a wildcard- or array-bearing entry makes the
   * clause NON-PARSEABLE (retain), presence preserved, never a name
   * admitted over the shape javac rejects.
   */
  private static ExtendsClauseParse factsExtendsClause(
      PermitsAstIndex.TypeFacts facts) {
    List<PermitsAstIndex.SupertypeEntry> entries =
        facts.kind() == com.sun.source.tree.Tree.Kind.INTERFACE
            ? facts.implementsEntries()
            : facts.extendsEntries();
    // RAW presence read (the implementsClause flag): a non-extractable
    // CLASSPATH-shaped entry (`class C implements int` parses clean,
    // carries NO wildcard/array flag — probe receipt, pinned
    // 17.0.21.1+2) must still count as PRESENT here; an admissibility
    // view would flip the clause verdicts (the #448 polarity note).
    boolean implementsClause = !facts.implementsEntries().isEmpty()
        && facts.kind() != com.sun.source.tree.Tree.Kind.INTERFACE;
    if (PermitsAstIndex.anyNeverAdmitted(entries)) {
      return new ExtendsClauseParse(true, implementsClause, false,
          List.of());
    }
    List<String> names = new ArrayList<>();
    for (PermitsAstIndex.SupertypeEntry entry : entries) {
      if (entry.extractable()) {
        // spelling(), the same accessor every Universe-side facts
        // reader consumes — ONE accessor across the lanes keeps the
        // textual-fallback parity checkable.
        names.add(entry.spelling());
      }
    }
    // RAW presence read (`!entries.isEmpty()`): same polarity note as
    // the implementsClause flag — presence is not admissibility.
    return new ExtendsClauseParse(!entries.isEmpty(),
        implementsClause, true, names);
  }

  /**
   * The implements list from the parse-only index — the clean
   * tree-descended names (the ADMISSIBLE entries, #448:
   * {@code PermitsAstIndex.admissibleEntries} — never-admitted
   * entries are invisible to naming). The kind-paired mapping: an
   * INTERFACE's implementsEntries ARE its extends list (consumed by
   * the extends half above), and an interface takes NO implements
   * clause — the list is empty for interface prefixes. An @interface
   * or interface with implements entries is a header parse error
   * (retained above); a class's entries feed the sealed admission
   * loop directly, so an escaped {@code \u0069mplements} ENTRY
   * reaches the gates the textual slice could not see. The wildcard
   * conjunct is masked end-to-end: every consumer of this list sits
   * behind {@code prefixClauseShapeRejects}'s implementsNeverAdmittedPresent
   * consult, which fires FIRST — the mixed clause {@code implements
   * I<?>, J} is rejected there and never reaches the admission loops
   * (the r6a-qualified-wildcard cell pins the order).
   */
  private static List<String> factsImplementsNames(
      PermitsAstIndex.TypeFacts facts) {
    if (facts.kind() == com.sun.source.tree.Tree.Kind.INTERFACE) {
      return List.of();
    }
    List<String> names = new ArrayList<>();
    for (PermitsAstIndex.SupertypeEntry entry
        : PermitsAstIndex.admissibleEntries(facts.implementsEntries())) {
      // spelling(), never dottedForm() — the factsExtendsClause
      // accessor discipline.
      names.add(entry.spelling());
    }
    return names;
  }

  /**
   * A WILDCARD- or ARRAY-bearing implements entry is
   * present-but-never-admitted — the implements clause reads
   * NON-PARSEABLE (retain); the same observable the extends half's
   * factsExtendsClause produces. Interface prefixes are exempt (their
   * implementsEntries ARE the extends list, consumed by the extends
   * half). Detection is {@code anyNeverAdmitted} (#448) — both kinds,
   * matching the method name; the extractable conjunct is dropped: the
   * never-admitted flag rides the entry's own shape, and no
   * parse-clean non-extractable entry escapes it.
   */
  private static boolean implementsNeverAdmittedPresent(
      PermitsAstIndex.TypeFacts facts) {
    if (facts.kind() == com.sun.source.tree.Tree.Kind.INTERFACE) {
      return false;
    }
    return PermitsAstIndex.anyNeverAdmitted(facts.implementsEntries());
  }

  /**
   * A PRESENT-but-EMPTY implements clause is javac-rejected — the
   * textual fallback read
   * it as absent and cleared (the facts path is closed by the
   * parse-error gate; this check closes the FALLBACK path,
   * consuming the already-computed implements list). Known
   * fallback blindness: the textual scan is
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
   * JLS 9.1.4: a plain INTERFACE takes NO implements clause —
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
   * A resolved sealed
   * direct SUPERCLASS (the single-name class extends target; a
   * multi-name clause is interface-only and never carries a
   * superclass — the flag stays false there). The scope discipline
   * matches directMemberEdgeNameValid's own resolution (the same
   * consult, one extra read).
   */
  private static boolean sealedSuperclassPresent(
      WildcardBindingUniverse.TypeResolution superResolution) {
    // The caller hoists ONE consult and threads it — this predicate
    // sits on the resolveDotted hot path, so the identical consult
    // must never run twice. fullUniverseTypeFile NEVER returns null
    // (every overload funnels through fullUniverseTypeFileInner,
    // whose miss paths return the abstention as a VALUE) — the
    // former defensive null arm was dead code, removed.
    if (superResolution.abstain()
        || superResolution.resolved() == null) {
      return false;
    }
    return WildcardBindingUniverse.superclassIsSealed(
        superResolution.resolved().file(),
        superResolution.resolved().declarationStart());
  }

  /**
   * The per-name immediate-edge consult: one extends-clause name
   * resolved and gated — the A6 anySource exemption on abstention,
   * the
   * shared inherited-edge gates on a hit — with the
   * declaration-identity set threaded (a name resolving to an
   * already-resolved supertype of this prefix rejects). Shared by
   * the single-name and the interface multi-name paths.
   */
  // Package-private (the CR6 test-hardening pair — visibility only,
  // the declarationPrefixForModifiers precedent): the q17u cell pins
  // the declaration-identity dedup directly with an already-recorded
  // identity and a fresh-identity control.
  static boolean directMemberEdgeNameValid(
      SourceMetadataScanner scanner,
      WildcardBindingUniverse.ResolvedType prefixType,
      String name,
      WildcardBindingUniverse.TypeResolution superResolution,
      Set<String> inProgress,
      Set<String> resolvedIdentities) {
    if (superResolution.abstain() || superResolution.resolved() == null) {
      // A TYPE-VARIABLE supertype is javac-rejected ("unexpected
      // type", probe
      // r24-3) — never the binary-only miss the A6 exemption below
      // exists for; T4's scopedAbstentionTracesTypeParameter
      // predicate preserves the tp abstention (fail-closed).
      if (WildcardBindingUniverse
          .scopedAbstentionTracesTypeParameter(
              prefixType.file(), prefixType.declaredName(), name)) {
        return false;
      }
      // R18-3: the A6 exemption fires ONLY
      // when NO source declaration of the name exists anywhere
      // (the binary-only shape); ANY source declaration means the
      // abstention is ambiguity/error-typed and the supplier
      // RETAINS (the abstention-cause map).
      int lastDot = name.lastIndexOf('.');
      String simple = lastDot < 0 ? name
          : name.substring(lastDot + 1);
      return !anySourceDeclaration(scanner, simple);
    }
    //: the declaration-identity dedup — the key is (path,
    // declarationStart); a repeat (this clause or the cross-clause
    // extends-vs-implements duplicate) is javac-rejected and the
    // edge rejects before the gates.
    String identity = superResolution.resolved().file().path()
        + "::" + superResolution.resolved().declarationStart();
    if (!resolvedIdentities.add(identity)) {
      return false;
    }
    return inheritedEdgeGatesValid(scanner, prefixType,
        superResolution.resolved(), inProgress);
  }

  /**
   * The R18-3 A6 criterion:
   * true when ANY scanned source file declares a type with this
   * simple name (NESTED declarations included; the scan covers the
   * WALKED universe, matching the resolution's own
   * duplicate-abstention scope). The direct-member A6 exemption
   * ("source-UNRESOLVABLE superclass") is exactly this test's
   * negative. O(files x types) per consult.
   */
  // ROUTED ( S2b-1 territory, owner-mapped; S2a the union
  // LOW/perf rows): the O(walkedSources x typeDeclarations) scan runs
  // on EVERY abstention reaching the A6 exemption arm — incl. once
  // per name inside multiNameExtendsAdmits' loop — on the
  // resolveDotted hot path; the memoization/caching redesign is
  //'s, deliberately untouched here (verify-only disposition).
  static boolean anySourceDeclaration(
      SourceMetadataScanner scanner, String simpleName) {
    // The scan covers the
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
   * final, R15-4 kind, plus the R17-2/3/4 cyclic-pair and
   * sealed-permits consults via
   * {@link WildcardBindingUniverse#supplierEdgeValid}): the
   * inherited arm and the direct-member path run the SAME
   * predicate, wired against the PREFIX's package for
   * accessibility (the amendment-1 discipline — never the
   * importer's), the comment-stripped declaration prefix for the
   * modifiers, and the SYMMETRIC kind pairing. Package-private for
   * the B' predicate cells.
   */
  static boolean inheritedEdgeGatesValid(
      SourceMetadataScanner scanner,
      WildcardBindingUniverse.ResolvedType prefixType,
      WildcardBindingUniverse.ResolvedType resolved,
      Set<String> inProgress) {
    // R15-3 (the CR2 declaration-scope fold, probed C1/C2/C6):
    // the superclass's ACCESSIBILITY at the prefix's extends site —
    // DECLARATION-SCOPE first (JLS 6.6.1: a private nested
    // superclass is accessible from ANYWHERE in the same top-level
    // body, sibling branches included; the reused import-scope
    // helper rejected every private type and retained this legal
    // edge — the CR thread r5075303194); every other shape keeps
    // the import-scope walk wired against the PREFIX's package —
    // javac's error is superclass-vs-PREFIX-package at the extends
    // site.
    if (!superclassEdgeAccessible(scanner, prefixType, resolved)) {
      return false;
    }
    // R14-1: the FINAL-superclass gate —
    // a final superclass makes every hierarchy over it error-typed.
    if (WildcardBindingUniverse.superclassIsFinal(
            resolved.file(), resolved.declarationStart())) {
      return false;
    }
    // R15-4: the SYMMETRIC
    // compatibleSuperclassKind pairing — never a one-sided
    // interface test.
    if (!WildcardBindingUniverse.compatibleSuperclassKind(
            WildcardBindingUniverse.typeKind(prefixType),
            WildcardBindingUniverse.typeKind(resolved))) {
      return false;
    }
    // The R17-2/3/4 consult: the direct cyclic pair and
    // the sealed-permits admission (the cross-file directional
    // extension included).
    return WildcardBindingUniverse.supplierEdgeValid(scanner, prefixType,
        resolved, inProgress);
  }

  /**
   * The superclass-edge accessibility (JLS 6.6.1 + the import-site
   * discipline; probed C1-C6, pinned 17.0.21.1+2): a declaration is
   * accessible at the prefix's extends site when the site lies
   * within the SAME TOP-LEVEL BODY enclosing the superclass's
   * declaration (private access included — the whole top-level
   * body, sibling branches too: C2/C6) — every other shape keeps
   * the import-scope walk against the PREFIX's package (the
   * kind-gate helper's own discipline; the prefix-import site and
   * the kind-gate lane keep it, the CR thread's "keep for imported
   * prefixes").
   */
  static boolean superclassEdgeAccessible(
      SourceMetadataScanner scanner,
      WildcardBindingUniverse.ResolvedType prefixType,
      WildcardBindingUniverse.ResolvedType resolved) {
    if (sameTopLevelBody(prefixType, resolved)) {
      return true;
    }
    if (!prefixAccessibleToImporter(resolved.file(),
        resolved.declarationStart(),
        prefixType.file().packageName())
        && accessibleViaProtectedSubclass(scanner, prefixType,
            resolved)) {
      return true;
    }
    return prefixAccessibleToImporter(resolved.file(),
        resolved.declarationStart(),
        prefixType.file().packageName());
  }

  /**
   * The JLS 6.6.2.1 protected-subclass arm (probed P3/P3b/PG4 under
   * the pinned 17.0.21.1+2): a PROTECTED member type is accessible
   * when the prefix's declaration sits inside a class that is a
   * DIRECT SUBCLASS of the protected type's declaring class — the
   * subclass's body, including nested declarations, gains the
   * protected access. DIRECT-subclass only; the transitive chain is
   * the AGENTS one-level residual. The PG3 shape (protected
   * same-package) already admits via the import walk's package
   * handling — this arm fires only after the import walk rejects.
   */
  private static boolean accessibleViaProtectedSubclass(
      SourceMetadataScanner scanner,
      WildcardBindingUniverse.ResolvedType prefixType,
      WildcardBindingUniverse.ResolvedType resolved) {
    if (!resolvedIsProtected(resolved)) {
      return false;
    }
    SourceMetadataScannerState.TypeInfo declaringClass =
        innermostEncloserOfDeclaration(resolved.file(),
            resolved.declarationStart());
    if (declaringClass == null) {
      return false;
    }
    return enclosingChainExtendsDeclaration(scanner, prefixType,
        resolved.file(), declaringClass);
  }

  /**
   * True when the resolved declaration carries the PROTECTED
   * modifier (the comment-stripped declaration prefix; the
   * hasModifier helper's identifier-boundary discipline).
   */
  private static boolean resolvedIsProtected(
      WildcardBindingUniverse.ResolvedType resolved) {
    String prefix = SourceMetadataScanner.stripComments(
        WildcardBindingUniverse.declarationPrefixForModifiers(
            resolved.file(), resolved.declarationStart()));
    return SourceMetadataScannerTextLayer12.hasModifier(prefix,
        "protected");
  }

  /**
   * The innermost declaration ENCLOSING the declaration at the given
   * start (the declaring class of a member type), or NULL at the
   * top level.
   */
  private static SourceMetadataScannerState.TypeInfo
      innermostEncloserOfDeclaration(
          SourceMetadataScannerState.SourceFile file,
          int declarationStart) {
    SourceMetadataScannerState.TypeInfo declaringClass = null;
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (type.start() < declarationStart
          && declarationStart < type.end()
          && (declaringClass == null
              || type.start() > declaringClass.start())) {
        declaringClass = type;
      }
    }
    return declaringClass;
  }

  /**
   * The prefix's enclosing-chain walk: any level whose extends clause
   * resolves to the declaring class (identity comparison) admits.
   */
  private static boolean enclosingChainExtendsDeclaration(
      SourceMetadataScanner scanner,
      WildcardBindingUniverse.ResolvedType prefixType,
      SourceMetadataScannerState.SourceFile declaringFile,
      SourceMetadataScannerState.TypeInfo declaringClass) {
    SourceMetadataScannerState.TypeInfo level = null;
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(prefixType.file())) {
      if (type.start() == prefixType.declarationStart()) {
        level = type;
        break;
      }
    }
    while (level != null) {
      if (levelExtendsDeclaration(scanner, prefixType.file(), level,
          declaringFile, declaringClass)) {
        return true;
      }
      level = innermostEnclosing(prefixType.file(), level);
    }
    return false;
  }

  /**
   * True when the level's EXTENDS clause names the declaring class
   * (a DIRECT subclass relation, one level only — the AGENTS
   * single-level rule). The comparison is by declaration IDENTITY:
   * the resolved name's (file, declarationStart) equals the
   * declaring class's.
   */
  private static boolean levelExtendsDeclaration(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile levelFile,
      SourceMetadataScannerState.TypeInfo level,
      SourceMetadataScannerState.SourceFile declaringFile,
      SourceMetadataScannerState.TypeInfo declaringClass) {
    String header = SourceMetadataScanner.maskStringLiterals(
        SourceMetadataScanner.stripComments(
            WildcardBindingUniverse.headerAtDeclaration(
                levelFile, level.start())));
    int extendsIndex = WildcardBindingUniverse.topLevelKeywordIndex(
        header, "extends", 0);
    if (extendsIndex < 0) {
      return false;
    }
    int end = WildcardBindingUniverse.clauseEnd(header, extendsIndex);
    if (end < 0 || end <= extendsIndex + "extends".length()) {
      return false;
    }
    List<String> names = SourceMetadataScanner.typeNames(
        header.substring(extendsIndex + "extends".length(), end));
    if (names.size() != 1) {
      return false;
    }
    String name = names.get(0);
    WildcardBindingUniverse.TypeResolution resolution =
        WildcardBindingUniverse.fullUniverseTypeFile(scanner,
            levelFile,
            SourceMetadataScanner.typeContaining(levelFile,
                level.start()),
            name, null);
    if (!resolution.abstain() && resolution.resolved() != null) {
      return WildcardBindingUniverse.samePhysicalFile(
          resolution.resolved().file(), declaringFile)
          && resolution.resolved().declarationStart()
              == declaringClass.start();
    }
    // The resolution abstained (the QUALIFIED-spelling boundary, the
    // rung-3/5 same-package rule): the package-aware fallback —
    // the name's simple segment matches the declaring class's name
    // AND the qualification/import context reaches the declaring
    // class's package. Fail-closed: a mismatch retains.
    int lastDot = name.lastIndexOf('.');
    String simple = lastDot < 0 ? name
        : name.substring(lastDot + 1);
    if (!simple.equals(declaringClass.name())) {
      return false;
    }
    String declaringPkg = declaringFile.packageName();
    if (lastDot >= 0) {
      return name.substring(0, lastDot).equals(
          declaringPkg.isBlank() ? "" : declaringPkg);
    }
    if (declaringPkg.equals(levelFile.packageName())) {
      return true;
    }
    return !WildcardBindingResolution.singleTypeImportFqns(levelFile,
        simple).isEmpty();
  }

  /**
   * True when the prefix's declaration sits positionally inside the
   * TOP-LEVEL body enclosing the resolved superclass's declaration
   * (JLS 6.6.1's private-access scope, real-path file identity via
   * {@link WildcardBindingUniverse#samePhysicalFile}). A TOP-LEVEL
   * resolved walks to itself: a nested prefix inside it extending it
   * admits here and retains downstream on the cyclic gate;
   * prefix==resolved at the TOP LEVEL falls to the import walk (the
   * strict positional containment fails) and the cyclic gate retains
   * (a NESTED prefix==resolved admits here and likewise retains
   * downstream). Same-file local/anonymous-enclosed prefixes admit
   * here AND under the import walk (local declarations carry no
   * explicit private modifier) — the pre-existing observable,
   * unchanged.
   */
  private static boolean sameTopLevelBody(
      WildcardBindingUniverse.ResolvedType prefixType,
      WildcardBindingUniverse.ResolvedType resolved) {
    if (!WildcardBindingUniverse.samePhysicalFile(
            prefixType.file(), resolved.file())) {
      return false;
    }
    SourceMetadataScannerState.TypeInfo current = null;
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(resolved.file())) {
      if (type.start() == resolved.declarationStart()) {
        current = type;
        break;
      }
    }
    if (current == null) {
      return false;
    }
    while (true) {
      SourceMetadataScannerState.TypeInfo outer =
          innermostEnclosing(resolved.file(), current);
      if (outer == null) {
        break;
      }
      current = outer;
    }
    return current.start() < prefixType.declarationStart()
        && prefixType.declarationStart() < current.end();
  }

  private WildcardBindingSuppliers() {}
}
