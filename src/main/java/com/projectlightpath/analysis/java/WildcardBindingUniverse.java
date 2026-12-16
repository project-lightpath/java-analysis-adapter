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
  static WildcardBindingResolution.Verdict levelInheritedVerdict(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String level,
      String simpleName) {
    return levelInheritedVerdict(scanner, file, level, simpleName, null);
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
    return firstNameVerdict(scanner, file, names, implementsClause, simpleName,
        accessibilityPackage);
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
      String simpleName,
      String accessibilityPackage) {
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
            simpleName,
            accessibilityPackage != null ? accessibilityPackage
                : file.packageName())) {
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
  static Optional<SourceMetadataScannerState.SourceFile>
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
      if (spelling.equals(declared)
          || spelling.equals(declared.replace('$', '.'))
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
  static BinaryLookup binaryEntryState(Path entry, String relative) {
    if (!Files.exists(entry)) {
      return BinaryLookup.ABSENT;
    }
    if (Files.isDirectory(entry)) {
      Path child = entry.resolve(relative);
      // R2-9: an unreadable link in the child's ANCESTOR chain (or an
      // unreadable child itself) means the lookup FAILED — never a
      // confirmed absence. Files.isRegularFile reads inaccessible
      // children as plain false; the explicit readability walk makes
      // the failure visible.
      Path ancestor = child;
      while (ancestor != null && !ancestor.equals(entry)) {
        if (!Files.isReadable(ancestor)) {
          return BinaryLookup.UNREADABLE;
        }
        ancestor = ancestor.getParent();
      }
      try {
        return Files.isRegularFile(child)
            ? BinaryLookup.FOUND : BinaryLookup.ABSENT;
      } catch (java.security.AccessControlException
          | UnsupportedOperationException error) {
        return BinaryLookup.UNREADABLE;
      }
    }
    if (!entry.toString().toLowerCase(java.util.Locale.ROOT).endsWith(".jar")) {
      return BinaryLookup.ABSENT;
    }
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
   */
  static boolean binaryEntryEnumerable(Path entry) {
    if (!Files.exists(entry)) {
      return true;
    }
    if (Files.isDirectory(entry)) {
      // CR-…197: a readable root with an UNLOOKABLE child directory
      // (access denied below the root) is not enumerable — probe a
      // stat of the root itself; deeper unreadability is caught by
      // the tri-state consults feeding the reason channel.
      try {
        return Files.isReadable(entry)
            && entry.resolve("probe").getParent() != null;
      } catch (java.security.AccessControlException
          | UnsupportedOperationException error) {
        return false;
      }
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
