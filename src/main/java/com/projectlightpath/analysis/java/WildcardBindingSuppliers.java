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
 * Issue #264 (PLAN-264-coderabbit GROUP B): the rung-6 competing-supplier
 * consults and the single-static-import kind gate — split from
 * {@link WildcardBindingUniverse} at the PMD thresholds (the ISR split
 * precedent; behavior identical, placement documented per AGENTS).
 * Never a SHADOW: javac is AMBIGUOUS (SPIKE-3) or the binding is
 * unprovable — every present answer degrades the ladder to UNPROVABLE.
 */
final class WildcardBindingSuppliers {

  /** The kind of one single-static import's member (CR-…148). */
  enum StaticImportKind { TYPE, FIELD_OR_ERROR, UNKNOWN }

  // The single-static-import kind consult (CR-…148).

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
        WildcardBindingUniverse.resolveQualified(scanner, prefix);
    if (prefixFile.isEmpty()) {
      // Binary-only prefix (a classfile entry exists) or nothing at
      // all: the member kind is unenumerable / the import is a
      // compile error — either way the kind cannot be resolved.
      return StaticImportKind.UNKNOWN;
    }
    String declared = WildcardBindingUniverse.declaredNameOf(
        scanner, prefixFile.get(), prefix);
    if (declared == null) {
      return StaticImportKind.UNKNOWN;
    }
    if (hasDirectMember(scanner, prefixFile.get(), declared, simpleName)) {
      return StaticImportKind.TYPE;
    }
    // R2-3: a single-static import also imports INHERITED static member
    // types (JLS 7.5.1 through 8.2) — the prefix's supertype chain is
    // consulted through the rung-4 machinery; an unenumerable chain
    // abstains (UNKNOWN), never a kind-blind continue.
    WildcardBindingResolution.Verdict inherited = WildcardBindingUniverse
        .inheritedMemberAdjudication(scanner, prefixFile.get(), declared,
            simpleName, false);
    if (inherited == WildcardBindingResolution.Verdict.SHADOWED) {
      return StaticImportKind.TYPE;
    }
    if (inherited == WildcardBindingResolution.Verdict.UNPROVABLE) {
      return StaticImportKind.UNKNOWN;
    }
    return StaticImportKind.FIELD_OR_ERROR;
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

  // Rung 6 — the competing on-demand suppliers.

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
    Branch typeBranch = typeBranch(scanner, file, prefix, simpleName);
    Branch packageBranch = packageBranch(scanner, file, prefix, simpleName);
    if (typeBranch == Branch.SUPPLIES || packageBranch == Branch.SUPPLIES) {
      return true;
    }
    if (typeBranch == Branch.NAMES && packageBranch == Branch.NAMES) {
      // Both namespaces resolve: ambiguous at the supplier level —
      // abstention (the CR-…225 both-namespace ruling).
      return true;
    }
    if (typeBranch == Branch.NAMES || packageBranch == Branch.NAMES) {
      // Exactly one namespace resolved in SOURCE and does not supply:
      // the OTHER namespace may still exist in BINARY media the source
      // consult cannot see (MAJOR-3 fold — never an ordering between
      // the branches). A declared binary medium carrying the name
      // supplies; a declared classpath that misses it is enumerable
      // (absent); an EMPTY classpath is DECLARED-ABSENT (§1a): the
      // other namespace is provably absent, NOT unenumerable — the
      // resolved namespace already anchored the prefix's reality.
      return binaryPrefixConsult(scanner, prefix, simpleName, false);
    }
    // Neither namespace resolved anywhere: the prefix itself is
    // unverifiable in source — an EMPTY classpath leaves it
    // unenumerable (the §1a carve-out, present).
    return binaryPrefixConsult(scanner, prefix, simpleName, true);
  }

  /** One namespace's consult: SUPPLIES the name, merely NAMES it (resolvable, no supply), or ABSENT. */
  private enum Branch { SUPPLIES, NAMES, ABSENT }

  /**
   * The TYPE branch (JLS 7.5.2): a full-universe prefix type's
   * ACCESSIBLE member types supply the name; a resolvable source type
   * that does not supply merely NAMES the prefix; a BINARY-ONLY prefix
   * is unenumerable ⇒ SUPPLIES (the abstention).
   */
  private static Branch typeBranch(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String prefix,
      String simpleName) {
    Optional<SourceMetadataScannerState.SourceFile> typeFile =
        WildcardBindingUniverse.resolveQualified(scanner, prefix);
    if (typeFile.isPresent()) {
      String declared = WildcardBindingUniverse.declaredNameOf(
          scanner, typeFile.get(), prefix);
      if (declared != null
          && accessibleMemberSupplies(scanner, typeFile.get(), declared,
              simpleName, file.packageName())) {
        return Branch.SUPPLIES;
      }
      // R3-1: a NON-STATIC type-import-on-demand (JLS 7.5.2) imports only
      // the type's DECLARED accessible member types — javac 17 does NOT
      // bind inherited members through it (the round-3 correction of the
      // round-2 fold; only the STATIC on-demand form imports inherited
      // members, and that path keeps its own consult below).
      return Branch.NAMES;
    }
    String prefixClass = prefix.replace('.', '/') + ".class";
    AnalysisContext context = scanner.context;
    Path classes = context.applicationClasses();
    boolean binaryType = (classes != null
            && WildcardBindingUniverse.binaryEntryDeclares(classes, prefixClass))
        || context.dependencyClasspath().stream()
            .anyMatch(entry -> WildcardBindingUniverse.binaryEntryDeclares(entry,
                prefixClass));
    return binaryType ? Branch.SUPPLIES : Branch.ABSENT;
  }

  /**
   * The PACKAGE branch: TOP-LEVEL declarations only (CR-…246 — nested
   * types never import through a package-on-demand import); a package
   * with files but no supply NAMES the prefix (enumerable, absent).
   */
  private static Branch packageBranch(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile importer,
      String prefix, String simpleName) {
    boolean namesPackage = false;
    for (SourceMetadataScannerState.SourceFile walked
        : WildcardBindingUniverse.walkedSources(scanner)) {
      if (!walked.packageName().equals(prefix)) {
        continue;
      }
      namesPackage = true;
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(walked)) {
        if (simpleName.equals(type.name())
            && !WildcardBindingUniverse.isNested(walked, type)
            // R2-5: a package-private top-level type in ANOTHER package
            // is not importable (JLS 6.6.1) — only public or
            // same-package types supply through a package-on-demand
            // import.
            && (isPublic(walked, type)
                || walked.packageName().equals(importer.packageName()))) {
          return Branch.SUPPLIES;
        }
      }
    }
    return namesPackage ? Branch.NAMES : Branch.ABSENT;
  }

  /**
   * True when the type carries an explicit public modifier (JLS 6.6.1) —
   * read from the masked source window between the previous declaration
   * delimiter and the type's kind keyword.
   */
  private static boolean isPublic(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo type) {
    String masked =
        SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
    int from = Math.max(0, type.start() - 200);
    String window = masked.substring(from, type.start());
    int boundary = Math.max(window.lastIndexOf('{'),
        Math.max(window.lastIndexOf('}'), window.lastIndexOf(';')));
    String modifiers = boundary >= 0
        ? window.substring(boundary + 1) : window;
    return java.util.regex.Pattern
        .compile("\\bpublic\\b").matcher(modifiers).find();
  }

  /**
   * The NEITHER-namespace binary consult: a declared entry carrying the
   * name supplies; a DECLARED classpath that misses it is enumerable
   * (absent); an EMPTY classpath leaves the prefix unenumerable
   * (the §1a carve-out — supplier present).
   */
  private static boolean binaryPrefixConsult(
      SourceMetadataScanner scanner, String prefix, String simpleName,
      boolean emptyClasspathMeansPresent) {
    String relative = prefix.replace('.', '/') + "/" + simpleName + ".class";
    AnalysisContext context = scanner.context;
    if (context.applicationClasses() != null
        && WildcardBindingUniverse.binaryEntryDeclares(
            context.applicationClasses(), relative)) {
      return true;
    }
    boolean binaryDeclared = false;
    for (Path entry : context.dependencyClasspath()) {
      if (WildcardBindingUniverse.binaryEntryDeclares(entry, relative)) {
        return true;
      }
      binaryDeclared = true;
    }
    return emptyClasspathMeansPresent && !binaryDeclared;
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
      // R3-2: an explicit private member is accessible to NO importer —
      // rejected before every accessibility arm, including the
      // same-package fallback (a private member is invisible even within
      // its own package's other compilation units).
      if (SourceMetadataScanner.hasModifier(annotations, "private")) {
        continue;
      }
      if (SourceMetadataScanner.hasModifier(annotations, "public")
          || SourceMetadataScanner.hasModifier(annotations, "protected")
          || WildcardBindingUniverse.declaringKind(typeFile, member).equals("interface")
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
    String masked =
        SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
    java.util.regex.Matcher staticOnDemand = java.util.regex.Pattern
        .compile("(?m)\\bimport\\s+static\\s+([A-Za-z_][\\w.]*)\\.\\*\\s*;")
        .matcher(masked);
    while (staticOnDemand.find()) {
      String base = staticOnDemand.group(1);
      Optional<SourceMetadataScannerState.SourceFile> baseFile =
          WildcardBindingUniverse.resolveQualified(scanner, base);
      if (baseFile.isEmpty()) {
        return true;
      }
      String declared = WildcardBindingUniverse.declaredNameOf(scanner, baseFile.get(), base);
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
    // R3-3 (both directions, per the round-3 follow-up): the member is a
    // supplier only when it is BOTH inherited into the PREFIX (accessible
    // from the prefix's package — a package-private base.Parent.Path is
    // NOT inherited into other.Holder, cross-package) AND accessible to
    // the IMPORTER (JLS 7.5.4 — a package-private other.Parent.Path is
    // not importable by a demo importer). An unenumerable chain in
    // EITHER direction abstains (supplier present).
    WildcardBindingResolution.Verdict intoPrefix =
        WildcardBindingUniverse.levelInheritedVerdict(
            scanner, baseFile, declared, simpleName, null);
    if (intoPrefix == WildcardBindingResolution.Verdict.PROVEN_CANONICAL) {
      // No member is inherited into the prefix at all — nothing to import.
      return false;
    }
    WildcardBindingResolution.Verdict toImporter =
        WildcardBindingUniverse.levelInheritedVerdict(
            scanner, baseFile, declared, simpleName, importerPackage);
    if (toImporter == WildcardBindingResolution.Verdict.PROVEN_CANONICAL) {
      // Inherited into the prefix but NOT accessible to this importer.
      return false;
    }
    // SHADOWED in both, or an abstention in either: a competing supplier.
    return true;
  }


  private WildcardBindingSuppliers() {}
}
