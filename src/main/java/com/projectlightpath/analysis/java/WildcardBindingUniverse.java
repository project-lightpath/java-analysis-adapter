package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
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
 * GREEN commit message).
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
   * Rungs 4/4b: SHADOWED when a direct member type named
   * {@code simpleName} is inherited into the owner from its
   * single-level superclass (the FIRST extends name only, the AGENTS
   * site-filter rule) resolved over the full universe; UNPROVABLE when
   * the inherited member set beyond that first name is unenumerable (a
   * multi-name extends clause, an implements clause, an unresolvable
   * superclass, or a resolvable extends/implements clause on the
   * resolved superclass — the P3/P3b/P4 probes); PROVEN_CANONICAL when
   * the enumerable set is shadow-free. The member check runs BEFORE
   * the abstention (the plan's 4-before-4b order).
   */
  static WildcardBindingResolution.Verdict inheritedMemberAdjudication(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String owner,
      String simpleName) {
    if (owner == null || owner.isBlank()
        || SourceMetadataScanner.isAnonymousOwner(owner)
        || owner.contains("$" + SourceMetadataScanner.ANONYMOUS_OWNER)) {
      return WildcardBindingResolution.Verdict.UNPROVABLE;
    }
    String header = SourceMetadataScanner.maskStringLiterals(
        SourceMetadataScanner.typeHeader(file, owner));
    int extendsIndex =
        SourceMetadataScanner.topLevelKeywordIndex(header, "extends");
    boolean implementsClause =
        SourceMetadataScanner.keywordIndexAfter(header, "implements", 0) >= 0;
    if (extendsIndex < 0) {
      // Implicit Object superclass: enumerable, no inherited namesake.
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
    return firstNameAdjudication(scanner, file, names, implementsClause, simpleName);
  }

  /**
   * The FIRST extends name's member check (before any clause
   * abstention — the plan's 4-before-4b order), then the unenumerable
   * remainder (a multi-name clause, an implements clause, or a
   * resolvable extends/implements clause on the resolved superclass).
   */
  private static WildcardBindingResolution.Verdict firstNameAdjudication(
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

  private static int clauseEnd(String header, int extendsIndex) {
    int permitsIndex =
        SourceMetadataScanner.keywordIndexAfter(header, "permits", extendsIndex);
    return permitsIndex >= 0 ? permitsIndex : header.length();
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
   * spelling resolves directly; a single-type import resolves against
   * the walk; a simple spelling consults the same package (any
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

  private static Optional<SourceMetadataScannerState.SourceFile>
      resolveQualified(SourceMetadataScanner scanner, String qualified) {
    for (SourceMetadataScannerState.SourceFile walked : walkedSources(scanner)) {
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(walked)) {
        String declared = scanner.typeContaining(walked, type.start());
        if (declared.equals(qualified)
            || declared.replace('$', '.').equals(qualified)) {
          return Optional.of(walked);
        }
      }
    }
    return Optional.empty();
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
   * superclass spelling — matched with dot/dollar tolerance so rung 4's
   * member-owner comparison aligns with the {@code typeContaining}
   * rendering.
   */
  private static String declaredNameOf(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile superclass,
      String spelling) {
    String simple = spelling.substring(spelling.lastIndexOf('.') + 1);
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(superclass)) {
      String declared = scanner.typeContaining(superclass, type.start());
      if (!isNested(superclass, type)
          && (spelling.equals(declared)
              || spelling.equals(declared.replace('$', '.'))
              || simple.equals(type.name()))) {
        return declared;
      }
    }
    return null;
  }

  /**
   * The JLS 8.2 inheritance visibility of one superclass member into
   * the subclass's package (the ISR receipt, carried verbatim).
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
    boolean accessible = SourceMetadataScanner.hasModifier(annotations, "public")
        || SourceMetadataScanner.hasModifier(annotations, "protected");
    return accessible || superFile.packageName().equals(subclassPackage);
  }

  /**
   * Rung 5: true when a same-package classfile for the simple name
   * exists on the DECLARED binary inputs (SPIKE-1: a same-package
   * classfile binds over an on-demand import). Undeclared inputs are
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
   * classfile (the {@code dependencyContains} shape: a directory
   * resolves the path, a jar consults the archive). A declared entry
   * that exists but cannot be read fails CLOSED ({@link #jarReadable}
   * consults the same shape for the health gate).
   */
  static boolean binaryEntryDeclares(Path entry, String relative) {
    if (!Files.exists(entry)) {
      return false;
    }
    if (Files.isDirectory(entry)) {
      return Files.isRegularFile(entry.resolve(relative));
    }
    if (!entry.toString().toLowerCase(Locale.ROOT).endsWith(".jar")) {
      return false;
    }
    try (ZipFile archive = new ZipFile(entry.toFile())) {
      return archive.getEntry(relative) != null;
    } catch (IOException error) {
      return false;
    }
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
   * Rung 6: true when a supplier OTHER than the canonical wildcard
   * could bind the name — a second canonical package of the set
   * on-demand-imported (javac ambiguity, SPIKE-3), another on-demand
   * package that DECLARES the name or cannot be enumerated (an import
   * statement DECLARES its supplier — the §1a carve-out), or a
   * static-import-on-demand with a member named like the annotation
   * (enumerated over the universe; unresolvable ⇒ abstain). Never a
   * SHADOW: javac is AMBIGUOUS or the binding is unprovable.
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
          && packageSuppliesName(scanner, file, pkg, simpleName)) {
        return true;
      }
    }
    return staticOnDemandSupplierPresent(scanner, file, simpleName);
  }

  /**
   * True when one non-canonical on-demand package supplies the name:
   * a full-universe source type, a declared binary classfile, or a JDK
   * known type — OR the package cannot be enumerated (a DECLARED
   * classpath was fully consulted and missed it: absent; an EMPTY
   * classpath leaves it unenumerable — the §1a carve-out).
   */
  private static boolean packageSuppliesName(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String pkg,
      String simpleName) {
    if (pkg.startsWith("java.")
        && !SourceMetadataScannerTextLayer12
            .onDemandImportedJdkTypes(simpleName, file).isEmpty()) {
      return true;
    }
    for (SourceMetadataScannerState.SourceFile walked : walkedSources(scanner)) {
      if (walked.packageName().equals(pkg)
          && declaresName(walked, simpleName)) {
        return true;
      }
    }
    String relative = pkg.replace('.', '/') + "/" + simpleName + ".class";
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

  private static boolean declaresName(
      SourceMetadataScannerState.SourceFile file, String simpleName) {
    return SourceMetadataScanner.typeDeclarations(file).stream()
        .anyMatch(type -> simpleName.equals(type.name()));
  }

  /**
   * True when a STATIC-IMPORT-ON-DEMAND base type declares a member
   * named like the annotation (enumerated over the full universe), or
   * the base type does not resolve (unenumerable ⇒ abstain).
   */
  private static boolean staticOnDemandSupplierPresent(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName) {
    java.util.regex.Matcher staticOnDemand = java.util.regex.Pattern
        .compile("(?m)\\bimport\\s+static\\s+([A-Za-z_][\\w.]*)\\.\\*\\s*;")
        .matcher(file.source());
    while (staticOnDemand.find()) {
      String base = staticOnDemand.group(1);
      Optional<SourceMetadataScannerState.SourceFile> baseFile =
          resolveQualified(scanner, base);
      if (baseFile.isEmpty()) {
        return true;
      }
      String declared = declaredNameOf(scanner, baseFile.get(), base);
      if (declared != null
          && declaresName(baseFile.get(), simpleName)
          && hasDirectMember(scanner, baseFile.get(), declared, simpleName)) {
        return true;
      }
    }
    return false;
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

  private static boolean samePhysicalFile(
      SourceMetadataScannerState.SourceFile first,
      SourceMetadataScannerState.SourceFile second) {
    return first == second
        || first.path().toAbsolutePath().normalize()
            .equals(second.path().toAbsolutePath().normalize());
  }

  private WildcardBindingUniverse() {}
}
