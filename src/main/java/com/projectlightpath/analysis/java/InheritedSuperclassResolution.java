package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Issue #172: resolves the extends-clause FIRST superclass name of one
 * declared type, one level, with the JLS 6.4.1 scope precedence for
 * simple spellings ahead of the delegated resolver's import arms.
 *
 * <p>Split from {@code InheritedObserverScanning} for PMD's GodClass
 * threshold (the JvmDeclarationChains precedent); behavior is identical
 * to the inlined form.
 */
final class InheritedSuperclassResolution {

  /**
   * Resolves the extends-clause FIRST superclass name of one declared
   * type through the two-arg {@code resolveReferenceType} (the JLS 6.4.1
   * precedence: single-type import, then the qualified spelling, then
   * same package, then on-demand import; ambiguous at any step ⇒
   * empty). The extends index is depth-aware — a type-parameter bound's
   * {@code extends} precedes the superclass clause — and the clause ends
   * at {@code implements} or {@code permits} (the Quartz arm-B
   * precedent, QuartzJobRegistrationScanning). A SIMPLE spelling binds
   * to an in-scope member type (declared by an enclosing type, or
   * single-level inherited into it), then the compilation unit's own
   * top-level types, then the same package's top-level declarations at
   * any position — all before the import arms (CodeRabbit rounds on
   * #172/#214, K25/K30b/K36/K38/K39/K40). Generics are stripped by
   * {@code typeNames} (K21) but type annotations are not (K34, a
   * documented false-decline residual).
   */
  static Optional<String> extendedSuperclass(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String typeName) {
    String spelling = firstSuperclassSpelling(file, typeName);
    if (spelling == null) {
      return Optional.empty();
    }
    if (spelling.indexOf('.') < 0) {
      // JLS 6.4.1 scope precedence for a simple superclass spelling, all
      // checked BEFORE the import arms of resolveReferenceType:
      // in-scope member types (declared, then single-level inherited into
      // the enclosing type — the AGENTS site-filter precedent), then the
      // same compilation unit's top-level types, then the same package's
      // top-level declarations at any position. CodeRabbit rounds on
      // #172/#214.
      if (SourceMetadataScannerTextLayer12.memberTypeShadowsImportFor(
          file, spelling, typeName)
          || inheritedMemberTypeShadowsImport(
              scanner, file, spelling, typeName)) {
        return Optional.empty();
      }
      Optional<String> sameUnit =
          sameCompilationUnitTypeName(scanner, file, spelling, typeName);
      if (sameUnit.isPresent()) {
        return sameUnit;
      }
      // Same-package top-level declarations at ANY position beat the
      // on-demand import arm (JLS 6.4.1: on-demand is the weakest form),
      // but NOT the single-type import — so this runs only when the file
      // has no single-type import of the spelling (CodeRabbit round on
      // #214, K38; the delegated resolver's samePackage arm sees only
      // each file's FIRST top-level type).
      if (SourceMetadataScanner.importedTypes(spelling, file).isEmpty()) {
        Optional<String> samePackage =
            samePackageTypeName(scanner, file, spelling, typeName);
        if (samePackage.isPresent()) {
          return samePackage;
        }
      }
    }
    return scanner.resolveReferenceType(spelling, file);
  }

  /**
   * The extends-clause FIRST superclass spelling (generic-stripped), or
   * null when the clause is absent or empty — the shared clause-reading
   * preamble (masked header, depth-aware extends index, clause ending at
   * {@code implements}/{@code permits}), consumed by
   * {@link #extendedSuperclass} and the #266 SPI clause reader
   * (SpiClauseResolution; the CPD fold, behavior-identical).
   */
  static String firstSuperclassSpelling(
      SourceMetadataScannerState.SourceFile file, String typeName) {
    String header = SourceMetadataScanner.maskStringLiterals(
        SourceMetadataScanner.typeHeader(file, typeName));
    int extendsIndex =
        SourceMetadataScanner.topLevelKeywordIndex(header, "extends");
    if (extendsIndex < 0) {
      return null;
    }
    int from = extendsIndex + "extends".length();
    int implementsIndex =
        SourceMetadataScanner.keywordIndexAfter(header, "implements", from);
    int permitsIndex =
        SourceMetadataScanner.keywordIndexAfter(header, "permits", from);
    int end = implementsIndex >= 0
        ? implementsIndex
        : permitsIndex >= 0 ? permitsIndex : header.length();
    List<String> superclass =
        SourceMetadataScanner.typeNames(header.substring(from, end));
    return superclass.isEmpty() ? null : superclass.get(0);
  }

  /**
   * A top-level type with the simple name declared at ANY position in a
   * selected file of the same package (the delegated resolver's
   * samePackage arm matches only file-level simpleTypeName — the FIRST
   * top-level type). A unique match wins over the on-demand import arm;
   * ambiguity (illegal Java) abstains as empty, declining.
   */
  private static Optional<String> samePackageTypeName(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName,
      String typeName) {
    List<String> matches = new ArrayList<>();
    for (SourceMetadataScannerState.SourceFile candidate : scanner.files()) {
      if (!candidate.packageName().equals(file.packageName())) {
        continue;
      }
      // CR2-4 (#266): a compact sibling unit's members belong to its
      // implicit class — never package-level types — and cannot bind a
      // simple spelling for a sibling CU (the javac-probed compact
      // mirror precedent; release-25-gated so no pre-25 cell moves).
      if (CompactSourceFileDetection.isCompactUnit(scanner.context, candidate)) {
        continue;
      }
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(candidate)) {
        if (!simpleName.equals(type.name()) || isNestedDeclaration(candidate, type)) {
          continue;
        }
        String name = scanner.typeContaining(candidate, type.start());
        if (!name.equals(typeName)) {
          matches.add(name);
        }
      }
    }
    return matches.size() == 1 ? Optional.of(matches.get(0)) : Optional.empty();
  }

  /**
   * True when a member type with the simple name is inherited into the
   * subclass's immediately enclosing type from THAT type's selected
   * superclass (single level, the AGENTS site-filter rule): inherited
   * member types shadow single-type imports (JLS 6.4.1), so the extends
   * clause does not reach the imported base and the helper abstains
   * (CodeRabbit round on #172, K36). Top-level subclasses have no
   * enclosing type and never match.
   *
   * <p>Only DIRECT member types of the superclass count (JLS 8.5 — a
   * type nested inside a member type is not inherited), and only members
   * that are actually inherited (JLS 8.2: private members never;
   * package-private members only within the same package) — a private
   * or cross-package-inaccessible namesake does not shadow the import
   * and must not cost the root (CodeRabbit round on #214, K39/K40).
   */
  /**
   * True when an INHERITED member type namesakes the spelling and
   * therefore shadows a same-named single-type import. #159 P2.15 F3:
   * the walk covers EVERY lexical enclosing scope (each `$`-segment
   * prefix of {@code typeName} from the FULL name inward, the
   * immediate enclosing prefix first — an EXTEND of the pre-F3
   * single-enclosing walk, so the #172/#226 single-level behavior is
   * unchanged), consulting each enclosing type's SINGLE-LEVEL
   * superclass (the AGENTS site-filter precedent; a multi-level
   * superclass walk stays the documented house residual). Fail
   * direction: an unresolvable prefix contributes no shadow
   * ({@code .orElse(false)} discipline) ⇒ the veto applies ⇒
   * root-loss, never fabrication — the safe direction per AGENTS.
   * Package-private for the veto spelling-shadow guard (CodeRabbit
   * round on #226, CR-2); behavior-identical widening.
   */
  static boolean inheritedMemberTypeShadowsImport(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName,
      String typeName) {
    // Walk each lexical enclosing scope of the chain name, IMMEDIATE
    // enclosure first: demo.A$B$C consults demo.A$B (the pre-F3
    // single-enclosing scope — extend-not-replace), then demo.A. The
    // order is immaterial to the disjunction (any hit returns), but
    // the immediate prefix coming FIRST means the pre-F3 behavior is
    // the first iteration, K80 by construction.
    int cursor = typeName.length();
    while (true) {
      int dollar = typeName.lastIndexOf('$', cursor - 1);
      if (dollar < 0) {
        return false;
      }
      String enclosing = typeName.substring(0, dollar);
      if (levelShadows(scanner, file, simpleName, enclosing)) {
        return true;
      }
      cursor = dollar;
    }
  }

  /**
   * The receiver-arm variant (#159 P2.15 post-implementation round 2,
   * MAJOR): the declaring type's OWN single-level inherited members
   * are in scope inside its method bodies (JLS 6.3/8.2 — unlike the
   * extends-clause and class-annotation sites, where the type's own
   * superclass is being named or not yet in scope), so a
   * method-body use site must consult the zeroth level (the type
   * itself) IN ADDITION to the enclosing chain:
   * {@code inheritedMemberTypeShadowsImportIncludingSelf} for the
   * quartz receiver call sites. Fail direction: unresolvable levels
   * contribute no shadow — decline, never fabrication (safe).
   */
  static boolean inheritedMemberTypeShadowsImportIncludingSelf(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName,
      String typeName) {
    return levelShadows(scanner, file, simpleName, typeName)
        || inheritedMemberTypeShadowsImport(scanner, file, simpleName, typeName);
  }

  /**
   * True when a member named {@code simpleName} is inherited into
   * {@code level} from its SINGLE-LEVEL superclass (the AGENTS
   * site-filter precedent) and is visible in {@code file}'s package.
   */
  private static boolean levelShadows(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName,
      String level) {
    return extendedSuperclass(scanner, file, level)
        .map(superTypeName -> selectedTypeFile(scanner, superTypeName)
            .map(superFile -> SourceMetadataScanner.typeDeclarations(superFile).stream()
                .anyMatch(member -> simpleName.equals(member.name())
                    && scanner.typeContaining(superFile, member.start())
                        .equals(superTypeName + "$" + simpleName)
                    && isInheritedIntoPackage(
                        scanner, superFile, superTypeName, member,
                        file.packageName())))
            .orElse(false))
        .orElse(false);
  }

  /**
   * The selected file declaring the named type, at ANY declaration
   * position: {@code SourceFile.typeName()} carries only the file's
   * FIRST top-level type, so a superclass at a secondary position (or a
   * nested type) is invisible to a file-level lookup — the same
   * first-position bias the same-CU and same-package arms close for
   * direct resolution (plan-review round on the coderabbit dispositions;
   * K41). Duplicated type names across selected files (illegal Java)
   * resolve to the first declaring file; both over- and under-shadow
   * remain possible on that illegal input (the sibling arms abstain on
   * ambiguity; this lookup cannot, and the shapes are outside the
   * compilable-input contract). ROUND 9 (§11.3): made PACKAGE-PRIVATE
   * — InheritedInjectionKeys' static-import namespace resolution
   * reuses it (behavior-identical placement, documented per AGENTS).
   * The ROUND-9 residual (iv) rides its positional sibling: a
   * top-level `Outer$Local` beside a nested `Outer.Local` (both legal)
   * render the SAME `other.Outer$Local` through typeContaining, and
   * the findFirst ordering may run the caller's checks on the member
   * type while javac binds the import to the top-level identifier —
   * contrived, receipted in PLAN-243-CR3 §12.
   */
  static Optional<SourceMetadataScannerState.SourceFile> selectedTypeFile(
      SourceMetadataScanner scanner, String typeName) {
    for (SourceMetadataScannerState.SourceFile candidate : scanner.files()) {
      // CR2-4 (#266): a compact unit's implicit class is not a textual
      // declaration and its members are never the named type's file
      // (release-25-gated; the javac-probed compact mirror precedent).
      if (CompactSourceFileDetection.isCompactUnit(scanner.context, candidate)) {
        continue;
      }
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(candidate)) {
        if (scanner.typeContaining(candidate, type.start()).equals(typeName)) {
          return Optional.of(candidate);
        }
      }
    }
    return Optional.empty();
  }

  /**
   * True when the superclass's member type is inherited into a subclass
   * declared in the given package: private members never are, and
   * package-private members only within the superclass's own package
   * (public and protected members always are). A member type declared
   * in an INTERFACE superclass is implicitly public (JLS 17 §9.5 —
   * protected prohibited, private an illegal combination,
   * probe-verified: javac rejects `private @interface P { }` inside an
   * interface at --release 17 AND 21), so the HOLDER's kind is the
   * accessibility conjunct regardless of the source modifiers — the
   * same misread thread 4923679861 fixes at
   * InheritedInjectionKeys.holderMemberTypeCanBind (the
   * isAccessibleMethod precedent, TextLayer19:80-87).
   */
  private static boolean isInheritedIntoPackage(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile superFile,
      String superTypeName,
      SourceMetadataScannerState.TypeInfo member,
      String subclassPackage) {
    String annotations =
        scanner.typeAnnotationBlock(superFile, member.start());
    if (SourceMetadataScanner.hasModifier(annotations, "private")) {
      return false;
    }
    // IMPL-REVIEW R13 round-1 FIX: the interface conjunct checks the
    // member's ENCLOSING HOLDER (superTypeName), never the member
    // itself — typeContaining(member.start()) returns the MEMBER's
    // own qualified name, and every @interface member type IS kind
    // "interface", so the first draft's conjunct made EVERY
    // annotation-type member read "accessible", over-admitting the
    // cross-package package-private shadow (the K220 cross-package
    // arm caught it).
    boolean accessible = SourceMetadataScanner.hasModifier(annotations, "public")
        || SourceMetadataScanner.hasModifier(annotations, "protected")
        || SourceMetadataScanner.isInterfaceType(superFile, superTypeName);
    return accessible || superFile.packageName().equals(subclassPackage);
  }

  /**
   * The same compilation unit's top-level type with the simple name, when
   * exactly one exists: same-CU declarations bind before single-type
   * imports (JLS 6.4.1) — and a single-type-import whose simple name
   * matches a same-CU top-level declaration is in fact a compile-time
   * error ("already defined in this compilation unit", the scratch javac
   * receipt in RESOLUTION-172), so the delegated resolver's import-first
   * order is inverted for them — and, unlike the samePackage arm, this
   * resolves the type at ANY declaration position, not only the file's
   * first (K30b). Nested declarations are excluded: a member type of a
   * sibling top-level type is not in the subclass's scope (the
   * enclosing-scope member guards handle those). Ambiguous duplicates
   * (illegal Java) abstain as empty.
   */
  private static Optional<String> sameCompilationUnitTypeName(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName,
      String typeName) {
    List<String> matches = new ArrayList<>();
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (!simpleName.equals(type.name())
          || isNestedDeclaration(file, type)) {
        continue;
      }
      String candidate = scanner.typeContaining(file, type.start());
      if (!candidate.equals(typeName)) {
        matches.add(candidate);
      }
    }
    return matches.size() == 1 ? Optional.of(matches.get(0)) : Optional.empty();
  }

  /** True when the declaration sits inside another type's body. */
  static boolean isNestedDeclaration(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo type) {
    return SourceMetadataScanner.typeDeclarations(file).stream()
        .anyMatch(outer ->
            outer.start() < type.start() && type.start() < outer.end());
  }

  /** True when the innermost enclosing declaration is an interface (JLS 9.5). */
  static boolean isImmediatelyEnclosedByInterface(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo type) {
    return SourceMetadataScanner.typeDeclarations(file).stream()
        .filter(outer -> outer.start() < type.start() && type.start() < outer.end())
        .max(java.util.Comparator.comparingInt(
            SourceMetadataScannerState.TypeInfo::start))
        .map(outer -> "interface".equals(outer.kind()))
        .orElse(false);
  }

  private InheritedSuperclassResolution() {}
}
