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
   * True when an INHERITED member type namesakes the spelling and
   * therefore shadows a same-named single-type import. #159 P2.15 F3:
   * the walk covers EVERY lexical enclosing scope (each `$`-segment
   * prefix of {@code typeName}, the immediate enclosing prefix first —
   * an EXTEND of the pre-F3 single-enclosing walk, so the #172/#226
   * single-level behavior is unchanged), consulting each enclosing
   * type's SINGLE-LEVEL superclass (the AGENTS site-filter precedent; a
   * multi-level superclass walk stays the documented house residual).
   * #301 (PLAN-301 D5): both variants delegate to the MEMOIZED
   * {@link #inheritedMemberTypeNames} — one computation per
   * (file, chain type, scope arm) shared by the quartz receiver sites,
   * the veto site, and the annotation-admit decision. Fail direction:
   * an unresolvable level contributes no shadow ⇒ root-loss, never
   * fabrication — the safe direction per AGENTS.
   */
  static boolean inheritedMemberTypeShadowsImport(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName,
      String typeName) {
    return inheritedMemberTypeNames(scanner, file, typeName, false)
        .contains(simpleName);
  }

  /**
   * The MEMBER TYPE NAMES inherited into the chain of {@code typeName}'s
   * lexical enclosing scopes from EACH level's single-level superclass
   * (#301, PLAN-301 D5 — the shared admit decision's memoized inherited
   * arm). One memoized computation per (scanner, file, typeName,
   * includingSelf) serves every annotation name: the per-name match is a
   * live set-membership test, so one annotation's answer can never
   * contaminate another's (the round-3 memo-key ruling). With
   * {@code includingSelf} the ZEROTH level (the type itself) is consulted
   * — the JLS 6.3 body-scope rule (inherited member types are in scope
   * throughout the class body, including method headers); without it only
   * the {@code $}-enclosing chain is consulted (the header-scope rule,
   * JDK-4901280). Fail direction: an unresolvable level contributes NO
   * names — decline, never fabrication (the {@code .orElse(false)}
   * discipline preserved). The memo is keyed by the scanner instance and
   * dies with it (the {@code JavacMemberGroupIndex} WeakHashMap pattern;
   * JUnit parallel scheduling).
   */
  static java.util.Set<String> inheritedMemberTypeNames(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String typeName,
      boolean includingSelf) {
    MemoKey key = new MemoKey(
        file.path().toAbsolutePath().normalize(), typeName, includingSelf);
    java.util.Map<MemoKey, java.util.Set<String>> byFile =
        INHERITED_MEMBER_NAMES.computeIfAbsent(
            scanner, ignored -> new java.util.concurrent.ConcurrentHashMap<>());
    // NO computeIfAbsent on the inner map: the computation legitimately
    // RE-ENTERS the memo for OTHER keys of the same map (resolving an
    // enclosing prefix's superclass consults the chain computation for
    // that prefix — SpiClauseResolution:152 → extendedSuperclass:53),
    // and ConcurrentHashMap's bin locks turn that into
    // "Recursive update". The get / compute / putIfAbsent flow allows
    // benign duplicate computation instead (the LazySupplier precedent;
    // SINGLE-THREADED per scan, JUnit parallelism only races across
    // scanners, and a duplicate computation is verdict-identical).
    java.util.Set<String> cached = byFile.get(key);
    if (cached != null) {
      return cached;
    }
    java.util.Set<String> names = new java.util.HashSet<>();
    if (includingSelf) {
      addLevelMemberNames(scanner, file, typeName, names);
    }
    int cursor = typeName.length();
    while (true) {
      int dollar = typeName.lastIndexOf('$', cursor - 1);
      if (dollar < 0) {
        break;
      }
      addLevelMemberNames(scanner, file, typeName.substring(0, dollar), names);
      cursor = dollar;
    }
    java.util.Set<String> frozen = java.util.Set.copyOf(names);
    java.util.Set<String> winner = byFile.putIfAbsent(key, frozen);
    return winner != null ? winner : frozen;
  }

  /** One level's inherited member-type names, fail-open on unresolvable. */
  private static void addLevelMemberNames(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String level,
      java.util.Set<String> names) {
    extendedSuperclass(scanner, file, level).ifPresent(superTypeName ->
        selectedTypeFile(scanner, superTypeName).ifPresent(superFile -> {
          for (SourceMetadataScannerState.TypeInfo member
              : SourceMetadataScanner.typeDeclarations(superFile)) {
            String memberOwner =
                scanner.typeContaining(superFile, member.start());
            if (memberOwner.equals(superTypeName + "$" + member.name())
                && isInheritedIntoPackage(
                    scanner, superFile, member, file.packageName())) {
              names.add(member.name());
            }
          }
        }));
  }

  /** The memo key: the file identity, the chain type, and the scope arm. */
  private record MemoKey(
      java.nio.file.Path fileIdentity, String typeName, boolean includingSelf) {}

  /** The per-scanner inherited-member-names memo (dies with the scanner). */
  private static final java.util.Map<SourceMetadataScanner,
      java.util.Map<MemoKey, java.util.Set<String>>> INHERITED_MEMBER_NAMES =
      java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

  /**
   * The receiver-arm variant (#159 P2.15 post-implementation round 2,
   * MAJOR): the declaring type's OWN single-level inherited members
   * are in scope inside its method bodies (JLS 6.3/8.2 — unlike the
   * extends-clause and class-annotation sites, where the type's own
   * superclass is being named or not yet in scope), so a
   * method-body use site must consult the zeroth level (the type
   * itself) IN ADDITION to the enclosing chain. #301 (PLAN-301 D5):
   * the quartz receiver call sites AND the annotation-admit
   * decision's BODY-scope occurrences (method parameter lists and
   * method annotation blocks — JLS 6.3: inherited member types are in
   * scope throughout the entire class body, including method headers)
   * consult this variant through the memoized
   * {@link #inheritedMemberTypeNames}. Fail direction: unresolvable
   * levels contribute no shadow — decline, never fabrication (safe).
   */
  static boolean inheritedMemberTypeShadowsImportIncludingSelf(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName,
      String typeName) {
    return inheritedMemberTypeNames(scanner, file, typeName, true)
        .contains(simpleName);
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
   * compilable-input contract).
   */
  private static Optional<SourceMetadataScannerState.SourceFile> selectedTypeFile(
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
   * (public and protected members always are).
   */
  private static boolean isInheritedIntoPackage(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile superFile,
      SourceMetadataScannerState.TypeInfo member,
      String subclassPackage) {
    String annotations =
        scanner.typeAnnotationBlock(superFile, member.start());
    if (SourceMetadataScanner.hasModifier(annotations, "private")) {
      return false;
    }
    boolean accessible = SourceMetadataScanner.hasModifier(annotations, "public")
        || SourceMetadataScanner.hasModifier(annotations, "protected");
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
