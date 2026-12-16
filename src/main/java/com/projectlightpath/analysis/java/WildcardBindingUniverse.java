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

  /** The kind of one single-static import's member (CR-…148). */
  enum StaticImportKind { TYPE, FIELD_OR_ERROR, UNKNOWN }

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
   * Rung 4 (GROUP A): the ENCLOSING-CHAIN inherited-member walk. At
   * each lexical level of the owner chain (innermost first), the
   * level's single-level superclass is resolved over the full universe
   * and its DIRECT members checked (JLS 8.5/8.2, interface members
   * implicitly public). The walk is EXHAUSTIVE — abstentions are
   * collected and the walk continues; SHADOWED is returned only on a
   * PROVEN member; a collected abstention with no proven member ⇒
   * UNPROVABLE; all levels clear ⇒ PROVEN_CANONICAL. Scope: at a
   * CLASS-HEADER occurrence ({@code occurrenceHeader}) the owner's OWN
   * inherited members are out of scope (JDK-4901280) — the level-0
   * check is skipped; every enclosing level is in scope at both site
   * forms; METHOD-BLOCK occurrences see level 0 too (the
   * {@code …IncludingSelf} shape).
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
    boolean abstained = false;
    int levelIndex = 0;
    int cursor = owner.length();
    while (true) {
      String level = cursor == owner.length()
          ? owner : owner.substring(0, cursor);
      boolean levelInScope = !(occurrenceHeader && levelIndex == 0);
      if (levelInScope) {
        WildcardBindingResolution.Verdict verdict =
            levelInheritedVerdict(scanner, file, level, simpleName);
        if (verdict == WildcardBindingResolution.Verdict.SHADOWED) {
          return verdict;
        }
        if (verdict == WildcardBindingResolution.Verdict.UNPROVABLE) {
          abstained = true;
        }
      }
      int dollar = level.lastIndexOf('$');
      if (dollar <= 0) {
        return abstained
            ? WildcardBindingResolution.Verdict.UNPROVABLE
            : WildcardBindingResolution.Verdict.PROVEN_CANONICAL;
      }
      cursor = dollar;
      levelIndex++;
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
  private static WildcardBindingResolution.Verdict levelInheritedVerdict(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String level,
      String simpleName) {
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
      return WildcardBindingResolution.Verdict.PROVEN_CANONICAL;
    }
    return firstNameVerdict(scanner, file, names, implementsClause, simpleName);
  }

  private static int clauseEnd(String header, int extendsIndex) {
    int permitsIndex =
        SourceMetadataScanner.keywordIndexAfter(header, "permits", extendsIndex);
    return permitsIndex >= 0 ? permitsIndex : header.length();
  }

  private static WildcardBindingResolution.Verdict firstNameVerdict(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      List<String> names,
      boolean implementsClause,
      String simpleName) {
    Optional<SourceMetadataScannerState.SourceFile> superFile =
        fullUniverseTypeFile(scanner, file, names.get(0));
    if (superFile.isEmpty()) {
      return WildcardBindingResolution.Verdict.UNPROVABLE;
    }
    String superTypeName =
        declaredNameOf(scanner, superFile.get(), names.get(0));
    if (superTypeName == null) {
      return WildcardBindingResolution.Verdict.UNPROVABLE;
    }
    if (inheritedMemberHit(scanner, superFile.get(), superTypeName,
            simpleName, file.packageName())) {
      return WildcardBindingResolution.Verdict.SHADOWED;
    }
    if (names.size() > 1 || implementsClause) {
      return WildcardBindingResolution.Verdict.UNPROVABLE;
    }
    String superHeader = SourceMetadataScanner.maskStringLiterals(
        SourceMetadataScanner.typeHeader(superFile.get(), superTypeName));
    if (SourceMetadataScanner.topLevelKeywordIndex(superHeader, "extends") >= 0
        || SourceMetadataScanner.keywordIndexAfter(superHeader, "implements", 0) >= 0) {
      return WildcardBindingResolution.Verdict.UNPROVABLE;
    }
    return WildcardBindingResolution.Verdict.PROVEN_CANONICAL;
  }

  private static boolean inheritedMemberHit(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile superclass,
      String superTypeName,
      String simpleName,
      String subclassPackage) {
    for (SourceMetadataScannerState.TypeInfo member
        : SourceMetadataScanner.typeDeclarations(superclass)) {
      if (!simpleName.equals(member.name())) {
        continue;
      }
      if (!scanner.typeContaining(superclass, member.start())
          .equals(superTypeName + "$" + simpleName)) {
        continue;
      }
      if (isInheritedIntoPackage(scanner, superclass, member, subclassPackage)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Resolves one extends-clause spelling to a full-universe SOURCE file
   * (the walk plus the selected set), JLS 6.4.1 precedence: a qualified
   * spelling resolves directly — counting matches, DUPLICATES abstain
   * (the CR-…6963 fix — walk-order-free); a single-type import resolves
   * against the walk; a simple spelling consults the same package (any
   * position, unique match).
   */
  private static Optional<SourceMetadataScannerState.SourceFile>
      fullUniverseTypeFile(
          SourceMetadataScanner scanner,
          SourceMetadataScannerState.SourceFile file,
          String spelling) {
    if (spelling.indexOf('.') >= 0) {
      return resolveQualified(scanner, spelling);
    }
    if (!SourceMetadataScanner.importedTypes(spelling, file).isEmpty()) {
      return resolveQualified(
          scanner, SourceMetadataScanner.importedTypes(spelling, file).get(0));
    }
    return resolveSamePackageUnique(scanner, file, spelling);
  }

  /**
   * The EXACT qualified match — unique ⇒ present; ZERO or DUPLICATE ⇒
   * empty (the CR-…6963 uniqueness abstention: both a miss and a
   * walk-order ambiguity abstain, never a first-match verdict). Nested
   * declarations match on their exact dotted spelling (the CR-…209
   * widening); the simple-name form stays top-level-only.
   */
  private static Optional<SourceMetadataScannerState.SourceFile>
      resolveQualified(SourceMetadataScanner scanner, String qualified) {
    List<SourceMetadataScannerState.SourceFile> matches = new ArrayList<>();
    for (SourceMetadataScannerState.SourceFile walked : walkedSources(scanner)) {
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(walked)) {
        String declared = scanner.typeContaining(walked, type.start());
        if (declared.equals(qualified)
            || declared.replace('$', '.').equals(qualified)) {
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
  private static String declaredNameOf(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile superclass,
      String spelling) {
    String simple = spelling.substring(spelling.lastIndexOf('.') + 1);
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(superclass)) {
      String declared = scanner.typeContaining(superclass, type.start());
      if (spelling.equals(declared)
          || spelling.equals(declared.replace('$', '.'))
          || (!isNested(superclass, type) && simple.equals(type.name()))) {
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
  private static boolean isInheritedIntoPackage(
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

  /** The kind of the type directly enclosing one member declaration. */
  private static String declaringKind(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo member) {
    for (SourceMetadataScannerState.TypeInfo outer
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (outer.start() < member.start() && member.start() < outer.end()) {
        return outer.kind();
      }
    }
    return "";
  }

  // ------------------------------------------------------------------
  // The single-static-import kind consult (CR-…148).
  // ------------------------------------------------------------------

  /**
   * The kind of one single-static import's member: TYPE when the
   * prefix resolves to a source type declaring a MEMBER TYPE of the
   * name (shadows — JLS 6.4.1/7.5.1); FIELD_OR_ERROR when the prefix
   * resolves but declares no such member type (a field never shadows a
   * type; a nonexistent member is a compile error — either way the
   * ladder continues); UNKNOWN when the prefix is binary-only or
   * unresolvable (unenumerable ⇒ the ABSTENTION, CR-…148).
   */
  static StaticImportKind singleStaticImportKind(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String prefix,
      String simpleName) {
    Optional<SourceMetadataScannerState.SourceFile> prefixFile =
        resolveQualified(scanner, prefix);
    if (prefixFile.isEmpty()) {
      // Binary-only prefix (a classfile entry exists) or nothing at
      // all: the member kind is unenumerable / the import is a
      // compile error — either way the kind cannot be resolved.
      return StaticImportKind.UNKNOWN;
    }
    String declared = declaredNameOf(scanner, prefixFile.get(), prefix);
    if (declared == null) {
      return StaticImportKind.UNKNOWN;
    }
    return hasDirectMember(scanner, prefixFile.get(), declared, simpleName)
        ? StaticImportKind.TYPE
        : StaticImportKind.FIELD_OR_ERROR;
  }

  private static boolean hasDirectMember(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String owner,
      String simpleName) {
    return SourceMetadataScanner.typeDeclarations(file).stream()
        .anyMatch(member -> simpleName.equals(member.name())
            && scanner.typeContaining(file, member.start())
                .equals(owner + "$" + simpleName));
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
  static boolean binaryUniverseDeclares(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName) {
    String relative = (file.packageName().isBlank()
        ? "" : file.packageName().replace('.', '/') + "/")
        + simpleName + ".class";
    AnalysisContext context = scanner.context;
    if (context.applicationClasses() != null
        && binaryEntryDeclares(context.applicationClasses(), relative)) {
      return true;
    }
    for (Path entry : context.dependencyClasspath()) {
      if (binaryEntryDeclares(entry, relative)) {
        return true;
      }
    }
    return false;
  }

  /**
   * True when one declared binary entry contains the relative
   * classfile — the shared {@code dependencyContains} shape (a
   * directory resolves the path, a jar consults the archive; a
   * declared entry that exists but cannot be read fails CLOSED, and
   * {@link #jarReadable} consults the same shape for the health gate).
   */
  static boolean binaryEntryDeclares(Path entry, String relative) {
    return SourceMetadataScannerConfigurationLayer
        .dependencyContains(entry, relative);
  }

  /**
   * True when one declared binary entry is READABLE and enumerable
   * (the CR-…197 fix): an existing directory must be readable; a jar
   * must open. An ABSENT entry is declared-absent (enumerable — §1a).
   */
  static boolean binaryEntryEnumerable(Path entry) {
    if (!Files.exists(entry)) {
      return true;
    }
    if (Files.isDirectory(entry)) {
      return Files.isReadable(entry);
    }
    return jarReadable(entry);
  }

  /** True when the jar opens (the health-gate counterpart of the contains check). */
  static boolean jarReadable(Path entry) {
    try (ZipFile archive = new ZipFile(entry.toFile())) {
      return archive.size() >= 0;
    } catch (IOException error) {
      return false;
    }
  }

  // ------------------------------------------------------------------
  // Rung 6 — the competing on-demand suppliers.
  // ------------------------------------------------------------------

  /**
   * True when a supplier OTHER than the canonical wildcard could bind
   * the name: a second canonical package of the set on-demand-imported
   * (javac ambiguity, SPIKE-3), another on-demand import — consulted
   * as a TYPE first (its accessible member types; JLS 7.5.2: a type
   * prefix imports member types) and as a package second (top-level
   * declarations only — CR-…246; nested types never import), the
   * both-namespace prefix abstaining (JLS 6.5.4) — or a
   * static-import-on-demand whose base type (nested bases resolved —
   * CR-…209) declares the name as a direct or single-level INHERITED
   * member (CR-…259), an unresolvable or unenumerable base abstaining.
   * Never a SHADOW: javac is AMBIGUOUS or the binding is unprovable.
   */
  static boolean competingSupplierPresent(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName,
      Set<String> canonical) {
    Set<String> canonicalPackages = new LinkedHashSet<>();
    for (String fqn : canonical) {
      canonicalPackages.add(fqn.substring(0, fqn.lastIndexOf('.')));
    }
    int canonicalOnDemand = 0;
    for (String pkg : canonicalPackages) {
      if (SourceMetadataScanner.onDemandImportPackages(file).contains(pkg)) {
        canonicalOnDemand++;
      }
    }
    if (canonicalOnDemand > 1) {
      return true;
    }
    for (String pkg : SourceMetadataScanner.onDemandImportPackages(file)) {
      if (!canonicalPackages.contains(pkg)
          && packageOrTypeSuppliesName(scanner, file, pkg, simpleName)) {
        return true;
      }
    }
    return staticOnDemandSupplierPresent(scanner, file, simpleName);
  }

  /**
   * One non-canonical on-demand import's supplier consult (JLS 7.5.2,
   * the CR-…225/…246 split): the prefix names a TYPE (a full-universe
   * declaration or a binary classfile entry) ⇒ its ACCESSIBLE member
   * types are suppliers (unenumerable binary prefix ⇒ present); the
   * prefix names a package ⇒ its TOP-LEVEL declarations only; BOTH
   * namespaces resolving ⇒ present (ambiguous). JDK packages consult
   * the known-types list. A prefix found in NO enumerable medium with
   * a declared classpath ⇒ absent; an EMPTY classpath leaves it
   * unenumerable ⇒ present (the §1a carve-out).
   */
  private static boolean packageOrTypeSuppliesName(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String prefix,
      String simpleName) {
    if (prefix.startsWith("java.")
        && !SourceMetadataScannerTextLayer12
            .onDemandImportedJdkTypes(simpleName, file).isEmpty()) {
      return true;
    }
    boolean namesType = false;
    boolean namesPackage = false;
    Optional<SourceMetadataScannerState.SourceFile> typeFile =
        resolveQualified(scanner, prefix);
    if (typeFile.isPresent()) {
      namesType = true;
      String declared = declaredNameOf(scanner, typeFile.get(), prefix);
      if (declared != null
          && accessibleMemberSupplies(scanner, typeFile.get(), declared,
              simpleName, file.packageName())) {
        return true;
      }
    } else if (binaryEntryDeclares(scanner.context.applicationClasses() != null
            ? scanner.context.applicationClasses() : Path.of("/nonexistent"),
        prefix.replace('.', '/') + ".class")
        || scanner.context.dependencyClasspath().stream()
            .anyMatch(entry -> binaryEntryDeclares(entry,
                prefix.replace('.', '/') + ".class"))) {
      // A binary-only TYPE prefix: its member set is unenumerable.
      return true;
    }
    // The PACKAGE branch: top-level declarations only (CR-…246).
    for (SourceMetadataScannerState.SourceFile walked : walkedSources(scanner)) {
      if (!walked.packageName().equals(prefix)) {
        continue;
      }
      namesPackage = true;
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(walked)) {
        if (simpleName.equals(type.name()) && !isNested(walked, type)) {
          return true;
        }
      }
    }
    if (namesType && namesPackage) {
      return true;
    }
    if (namesType || namesPackage) {
      return false;
    }
    String relative = prefix.replace('.', '/') + "/" + simpleName + ".class";
    AnalysisContext context = scanner.context;
    if (context.applicationClasses() != null
        && binaryEntryDeclares(context.applicationClasses(), relative)) {
      return true;
    }
    boolean binaryDeclared = false;
    for (Path entry : context.dependencyClasspath()) {
      if (binaryEntryDeclares(entry, relative)) {
        return true;
      }
      binaryDeclared = true;
    }
    return !binaryDeclared;
  }

  /**
   * True when one type's ACCESSIBLE member types include the name:
   * public, implicitly-public (interface members — CR-…6988), or
   * same-package package-private. Protected members are admitted too —
   * a DISPOSITIONED over-approximation (JLS 6.6.2: protected members
   * are not importable at an import site; the over-approximation
   * abstains, the safe direction).
   */
  private static boolean accessibleMemberSupplies(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile typeFile,
      String declared,
      String simpleName,
      String importerPackage) {
    for (SourceMetadataScannerState.TypeInfo member
        : SourceMetadataScanner.typeDeclarations(typeFile)) {
      if (!simpleName.equals(member.name())
          || !scanner.typeContaining(typeFile, member.start())
              .equals(declared + "$" + simpleName)) {
        continue;
      }
      String annotations =
          scanner.typeAnnotationBlock(typeFile, member.start());
      if (SourceMetadataScanner.hasModifier(annotations, "public")
          || SourceMetadataScanner.hasModifier(annotations, "protected")
          || declaringKind(typeFile, member).equals("interface")
          || typeFile.packageName().equals(importerPackage)) {
        return true;
      }
    }
    return false;
  }

  /**
   * True when a STATIC-IMPORT-ON-DEMAND base type (nested bases
   * resolved on their exact dotted spelling — CR-…209) declares the
   * name as a DIRECT member, or the base's single-level superclass
   * supplies it as an INHERITED accessible member (CR-…259); an
   * unresolvable or unenumerable base/hierarchy ⇒ present (the
   * abstention). The import text reads the comment-stripped,
   * literal-masked source (CR-…163).
   */
  private static boolean staticOnDemandSupplierPresent(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName) {
    String masked = SourceMetadataScanner.maskStringLiterals(
        SourceMetadataScanner.stripComments(file.source()));
    java.util.regex.Matcher staticOnDemand = java.util.regex.Pattern
        .compile("(?m)\\bimport\\s+static\\s+([A-Za-z_][\\w.]*)\\.\\*\\s*;")
        .matcher(masked);
    while (staticOnDemand.find()) {
      String base = staticOnDemand.group(1);
      Optional<SourceMetadataScannerState.SourceFile> baseFile =
          resolveQualified(scanner, base);
      if (baseFile.isEmpty()) {
        return true;
      }
      String declared = declaredNameOf(scanner, baseFile.get(), base);
      if (declared == null) {
        return true;
      }
      if (accessibleMemberSupplies(scanner, baseFile.get(), declared,
              simpleName, file.packageName())) {
        return true;
      }
      // The base's single-level inherited members (CR-…259): the base's
      // own header must be enumerable; its superclass's members count.
      if (staticOnDemandHierarchySupplies(scanner, baseFile.get(), declared,
              simpleName, file.packageName())) {
        return true;
      }
    }
    return false;
  }

  /**
   * The static-on-demand base's single-level inherited members: the
   * base's extends-clause first name resolves ⇒ its accessible
   * members are suppliers; the base declares ANY further clause
   * (implements, multi-name, a superclass with its own clauses) ⇒ the
   * hierarchy beyond level one is unenumerable ⇒ present (abstain).
   */
  private static boolean staticOnDemandHierarchySupplies(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile baseFile,
      String declared,
      String simpleName,
      String importerPackage) {
    WildcardBindingResolution.Verdict verdict =
        levelInheritedVerdict(scanner, baseFile, declared, simpleName);
    return verdict != WildcardBindingResolution.Verdict.PROVEN_CANONICAL;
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
    return owner == null || owner.isBlank()
        || SourceMetadataScanner.isAnonymousOwner(owner)
        || owner.contains("$" + SourceMetadataScanner.ANONYMOUS_OWNER)
        || owner.matches(".*\\$\\d.*");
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
