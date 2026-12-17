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
   * The kind of one single-static import's member (the round-4 GROUP B
   * rewrite). The ERROR class is split by probes: TYPE when an
   * importer-accessible, static-eligible member type exists — direct,
   * or single-level inherited into the PREFIX's own hierarchy (never
   * the lexical enclosing walk, R4-3; P2c/P2d: the member type wins
   * in @-position even over a same-named field); UNKNOWN (the
   * ABSTENTION) when the prefix's hierarchy is unenumerable OR a
   * declared member of the name is neither importable (P7/P10:
   * private, cross-package protected — subclass or not) nor
   * static-eligible (P2c-4: the import line errors and the
   * error-recovered binding is unverifiable); FIELD_OR_ERROR (the
   * ladder continues) only when NO member of the name exists at all —
   * the failed import contributes nothing (the CR-…148 discipline,
   * guard-pinned; a same-named accessible static FIELD lands here too:
   * the field imports cleanly and never shadows a type).
   */
  static StaticImportKind singleStaticImportKind(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String prefix,
      String simpleName) {
    // R10-9: the non-resolving form delegates (the guard-less call
    // creates a fresh set — the recursion edge only exists through the
    // resolving variant's threaded set; behavior identical).
    return singleStaticImportKindResolving(scanner, file, prefix, simpleName, null);
  }

  /**
   * The R10-9 resolving variant: the inherited consult threads the
   * resolution guard through prefixHierarchyKind into
   * fullUniverseTypeFile (the recursion edge becomes the abstention).
   */
  static StaticImportKind singleStaticImportKindResolving(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String prefix,
      String simpleName,
      java.util.Set<String> inProgress) {
    Optional<SourceMetadataScannerState.SourceFile> prefixFile =
        WildcardBindingUniverse.resolveQualified(scanner, prefix);
    if (prefixFile.isEmpty()) {
      return StaticImportKind.UNKNOWN;
    }
    String declared = WildcardBindingUniverse.declaredNameOf(
        scanner, prefixFile.get(), prefix);
    if (declared == null) {
      return StaticImportKind.UNKNOWN;
    }
    String importerPackage = file.packageName();
    if (importableStaticMemberType(
        scanner, prefixFile.get(), declared, simpleName, importerPackage)) {
      return StaticImportKind.TYPE;
    }
    if (declaredMemberOfName(scanner, prefixFile.get(), declared, simpleName)) {
      return accessibleStaticFieldOnPrefix(
          scanner, prefixFile.get(), declared, simpleName, importerPackage)
              ? StaticImportKind.FIELD_OR_ERROR : StaticImportKind.UNKNOWN;
    }
    StaticImportKind inherited = prefixHierarchyKindResolving(
        scanner, prefixFile.get(), declared, simpleName, importerPackage, inProgress);
    if (inherited != StaticImportKind.FIELD_OR_ERROR) {
      return inherited;
    }
    return StaticImportKind.FIELD_OR_ERROR;
  }

  /** prefixHierarchyKind with the resolution guard threaded through. */
  private static StaticImportKind prefixHierarchyKindResolving(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile prefixFile,
      String declared,
      String simpleName,
      String importerPackage,
      java.util.Set<String> inProgress) {
    String header = SourceMetadataScanner.maskStringLiterals(
        SourceMetadataScanner.typeHeader(prefixFile, declared));
    int extendsIndex =
        SourceMetadataScanner.topLevelKeywordIndex(header, "extends");
    boolean implementsClause =
        SourceMetadataScanner.keywordIndexAfter(header, "implements", 0) >= 0;
    if (extendsIndex < 0) {
      return implementsClause
          ? StaticImportKind.UNKNOWN : StaticImportKind.FIELD_OR_ERROR;
    }
    // R10-8/R12: the same POSITIONAL, depth-aware permits boundary as
    // clauseEnd — the slice ends at the clause, never includes it.
    int end = header.length();
    int implementsIndex =
        SourceMetadataScanner.topLevelKeywordIndex(header, "implements");
    int permitsIndex = WildcardBindingUniverse
        .positionalPermitsIndexForKindGate(header, extendsIndex);
    if (implementsIndex >= 0
        && (permitsIndex < 0 || implementsIndex < permitsIndex)) {
      end = implementsIndex;
    } else if (permitsIndex >= 0) {
      end = permitsIndex;
    }
    List<String> names = SourceMetadataScanner.typeNames(
        header.substring(extendsIndex + "extends".length(), end));
    if (names.isEmpty()) {
      return StaticImportKind.UNKNOWN;
    }
    if (names.size() > 1 || implementsClause) {
      return StaticImportKind.UNKNOWN;
    }
    WildcardBindingUniverse.TypeResolution superResolution =
        WildcardBindingUniverse.fullUniverseTypeFile(
            scanner, prefixFile, declared, names.get(0), inProgress);
    if (superResolution.abstain() || superResolution.resolved() == null) {
      return StaticImportKind.UNKNOWN;
    }
    WildcardBindingUniverse.ResolvedType resolved = superResolution.resolved();
    StaticImportKind memberKind = inheritedMemberKind(
        scanner, resolved, prefixFile, declared, simpleName, importerPackage);
    if (memberKind != StaticImportKind.FIELD_OR_ERROR) {
      return memberKind;
    }
    // R18-7: a resolved superclass with its OWN extends/implements
    // clause keeps the level-two-and-beyond inherited set
    // UNENUMERABLE — a member type declared there (the Grand shape)
    // still binds through the single-static import, so the kind gate
    // ABSTAINS (UNKNOWN), never the FIELD_OR_ERROR fall-through that
    // ignores a live type import. Mirrors firstNameVerdict's abstention.
    String superHeader = SourceMetadataScanner.maskStringLiterals(
        SourceMetadataScanner.typeHeader(resolved.file(), resolved.declaredName()));
    if (SourceMetadataScanner.topLevelKeywordIndex(superHeader, "extends") >= 0
        || SourceMetadataScanner.keywordIndexAfter(superHeader, "implements", 0) >= 0) {
      return StaticImportKind.UNKNOWN;
    }
    return StaticImportKind.FIELD_OR_ERROR;
  }

  /**
   * True when the prefix declares a MEMBER TYPE of the name that is
   * importable by the importer (public, implicitly-public interface
   * member, or same-package; cross-package protected is NOT —
   * P1/P7/P9) and eligible for static import (explicitly static, an
   * interface/enum/record/@interface member, or interface-enclosed —
   * all implicitly static; P2c).
   */
  private static boolean importableStaticMemberType(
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
      if (importableToImporter(scanner, typeFile, member, importerPackage)
          && staticEligible(typeFile, member)) {
        return true;
      }
    }
    return false;
  }

  /** True when any declared member TYPE of the name exists on the prefix (access-agnostic). */
  private static boolean declaredMemberOfName(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile typeFile,
      String declared,
      String simpleName) {
    return SourceMetadataScanner.typeDeclarations(typeFile).stream()
        .anyMatch(member -> simpleName.equals(member.name())
            && scanner.typeContaining(typeFile, member.start())
                .equals(declared + "$" + simpleName));
  }

  /**
   * The prefix's OWN single-level inherited consult (R4-3: never the
   * lexical enclosing walk — {@code Holder.Child.Query} imports only
   * what Child's hierarchy supplies). TYPE on an importable,
   * static-eligible inherited member type (both directions consulted:
   * inherited into the prefix AND importable by the importer); UNKNOWN
   * when the hierarchy is unenumerable or a declared member of the
   * name exists but fails either discipline; FIELD_OR_ERROR (NONE)
   * when the enumerable hierarchy carries no member of the name.
   */

  /**
   * The resolved superclass's member consult for the kind gate: TYPE on
   * an importable, static-eligible inherited member type (both
   * directions — inherited into the prefix AND importable by the
   * importer); with a declared member that fails either discipline, an
   * accessible static FIELD of the name on the PREFIX itself still
   * imports cleanly (the P7 cell shape) and the ladder continues —
   * otherwise import-line-error territory, the ABSTENTION;
   * FIELD_OR_ERROR (NONE) when no member of the name exists.
   */
  private static StaticImportKind inheritedMemberKind(
      SourceMetadataScanner scanner,
      WildcardBindingUniverse.ResolvedType resolved,
      SourceMetadataScannerState.SourceFile prefixFile,
      String declared,
      String simpleName,
      String importerPackage) {
    boolean anyMember = false;
    for (SourceMetadataScannerState.TypeInfo member
        : SourceMetadataScanner.typeDeclarations(resolved.file())) {
      if (!simpleName.equals(member.name())
          || !scanner.typeContaining(resolved.file(), member.start())
              .equals(resolved.declaredName() + "$" + simpleName)) {
        continue;
      }
      anyMember = true;
      if (WildcardBindingUniverse.isInheritedIntoPackage(
              scanner, resolved.file(), member, prefixFile.packageName())
          && importableToImporter(scanner, resolved.file(), member, importerPackage)
          && staticEligible(resolved.file(), member)) {
        return StaticImportKind.TYPE;
      }
    }
    if (anyMember) {
      return accessibleStaticFieldOnPrefix(
          scanner, prefixFile, declared, simpleName, importerPackage)
              ? StaticImportKind.FIELD_OR_ERROR : StaticImportKind.UNKNOWN;
    }
    return StaticImportKind.FIELD_OR_ERROR;
  }

  /**
   * The import-site accessibility discipline (the GROUP H predicate):
   * private never; public and interface-declared members always;
   * protected and package-private only within their own package
   * (P1/P7/P9: a cross-package protected member type is not
   * importable by ANY importer, subclass or not).
   */
  private static boolean importableToImporter(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile typeFile,
      SourceMetadataScannerState.TypeInfo member,
      String importerPackage) {
    String annotations = scanner.typeAnnotationBlock(typeFile, member.start());
    if (SourceMetadataScanner.hasModifier(annotations, "private")) {
      return false;
    }
    if (SourceMetadataScanner.hasModifier(annotations, "public")) {
      return true;
    }
    if (WildcardBindingUniverse.declaringKind(typeFile, member).equals("interface")) {
      return true;
    }
    return typeFile.packageName().equals(importerPackage);
  }

  /**
   * Static-import eligibility (P2c): an explicitly static member, an
   * interface/enum/record/@interface member, or a member enclosed by
   * an interface — all implicitly static (JLS 8.10/9.5).
   */
  static boolean staticEligible(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo member) {
    String annotations = SourceMetadataScanner.typeAnnotationBlock(file, member.start());
    if (SourceMetadataScanner.hasModifier(annotations, "static")) {
      return true;
    }
    String kind = member.kind();
    if ("interface".equals(kind) || "enum".equals(kind) || "record".equals(kind)) {
      return true;
    }
    return WildcardBindingUniverse.declaringKind(file, member).equals("interface");
  }

  /**
   * True when the prefix declares a DIRECT static field of the name
   * that is importable by the importer (public or same-package; the
   * P2/P7 receipts: the field imports cleanly and never shadows a
   * type). The scan is position-checked through the scanner's own
   * enclosing-type consult — a nested class's field never leaks — and
   * confined to `static` statements ending at a semicolon.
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
    java.util.regex.Matcher statements = java.util.regex.Pattern
        .compile("(?<![\\p{javaJavaIdentifierPart}])static(?![\\p{javaJavaIdentifierPart}])")
        .matcher(masked);
    while (statements.find()) {
      int staticAt = statements.start();
      int statementEnd = masked.indexOf(';', staticAt);
      if (statementEnd < 0) {
        continue;
      }
      // fold-4: the field name with JAVA-IDENTIFIER boundaries (the
      // same lookarounds as the keyword — `x$Path` is one identifier).
      java.util.regex.Matcher fieldName = java.util.regex.Pattern
          .compile("(?<![\\p{javaJavaIdentifierPart}])"
              + java.util.regex.Pattern.quote(simpleName)
              + "(?![\\p{javaJavaIdentifierPart}])")
          .matcher(masked.substring(staticAt, statementEnd));
      if (!fieldName.find()) {
        continue;
      }
      int nameAt = staticAt + fieldName.start();
      if (!isDeclaratorName(masked, nameAt, simpleName.length(), statementEnd)) {
        continue;
      }
      // R10-5 (the per-declarator grammar): the declaration splits at
      // paren-depth-zero, brace-tracked commas — a declarator name's
      // SEGMENT prefix must carry no `=`/`(` (an assignment inside
      // another declarator's initializer is never a declarator), and
      // trailing dimensions precede the terminator (isDeclaratorName).
      int statementStart = Math.max(masked.lastIndexOf(';', staticAt) + 1,
          Math.max(masked.lastIndexOf('{', staticAt) + 1,
              masked.lastIndexOf('}', staticAt) + 1));
      if (!declaratorSegmentPrefixIsClean(masked, statementStart, nameAt)) {
        continue;
      }
      if (!scanner.typeContaining(typeFile, nameAt).equals(declared)) {
        continue;
      }
      // R7-13: the declaration must sit at the TYPE's member level —
      // a method-body local or a static-initializer local never
      // qualifies (the brace depth at the declarator equals the depth
      // just inside the type's body opening, the TextLayer13
      // containment precedent).
      if (!isAtMemberLevel(typeFile, declared, masked, nameAt)) {
        continue;
      }
      // R7-14: the COMPLETE declarator modifier list (annotation-aware
      // through the previous-delimiter window) — `static public String
      // Path` reads the same as `public static String Path`.
      String modifiers = masked.substring(
          Math.max(masked.lastIndexOf(';', staticAt) + 1,
              Math.max(masked.lastIndexOf('{', staticAt) + 1,
                  masked.lastIndexOf('}', staticAt) + 1)),
          nameAt);
      // R21-4: the accessibility modifiers read as TOKENS — a field
      // TYPE named `publicType` is not the `public` modifier (the
      // identifier-part lookarounds), and the inverse holds for
      // identifiers containing `private`.
      if (hasModifierToken(modifiers, "private")) {
        continue;
      }
      if (hasModifierToken(modifiers, "public")
          || typeFile.packageName().equals(importerPackage)) {
        return true;
      }
    }
    return false;
  }

  /**
   * R21-4: one modifier keyword read as a TOKEN — the java-identifier
   * lookarounds keep a longer identifier (`publicType`,
   * `privateThing`) from matching the keyword inside it.
   */
  private static boolean hasModifierToken(String segment, String modifier) {
    return java.util.regex.Pattern
        .compile("(?<![\\p{javaJavaIdentifierPart}])" + modifier
            + "(?![\\p{javaJavaIdentifierPart}])")
        .matcher(segment)
        .find();
  }

  /** True when the position sits at the declared type's own member level. */
  private static boolean isAtMemberLevel(
      SourceMetadataScannerState.SourceFile typeFile,
      String declared,
      String masked,
      int position) {
    // R10-6: the RESOLVED owner — the TypeInfo whose typeContaining
    // equals the declared name — never a simple-name search (two
    // enclosing types can each declare an `Inner`).
    SourceMetadataScannerState.TypeInfo owner = null;
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(typeFile)) {
      String ownerName = SourceMetadataScannerTextLayer16
          .typeContaining(typeFile, type.start());
      if (declared.equals(ownerName)) {
        owner = type;
        break;
      }
    }
    if (owner == null) {
      return false;
    }
    int opening =
        SourceMetadataScannerTextLayer03.typeBodyOpening(masked, owner.start());
    return opening >= 0
        && SourceMetadataScannerTextLayer02.braceDepthAt(masked, position)
            == SourceMetadataScannerTextLayer02.braceDepthAt(masked, opening + 1);
  }

  /**
   * True when the declarator name's SEGMENT prefix (from its
   * comma-separated segment start to the name) carries no `=` or `(` —
   * the segments split at paren-depth-zero, brace-tracked commas, so a
   * later declarator after an initializer (`a = "", Path = ""`) is
   * clean while an assignment INSIDE an initializer
   * (`dummy = (Path = 0)`) is not.
   */
  private static boolean declaratorSegmentPrefixIsClean(
      String masked, int statementStart, int nameAt) {
    int parenDepth = 0;
    int braceDepth = 0;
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
      } else if (current == ',' && parenDepth == 0 && braceDepth == 0) {
        segmentStart = index + 1;
      }
    }
    // R11-3: BALANCED annotation groups in the segment prefix are
    // skipped before the clean check — `@Tag(1) String Path;` is a
    // valid annotated declarator, its `(` never an initializer
    // assignment (the assignment shapes carry `=` before the name
    // OUTSIDE any annotation group).
    String prefix = masked.substring(segmentStart, nameAt);
    // R11-3: the annotation groups are skipped by the shared strip
    // helper; the remaining text decides the clean check.
    String clean = stripAnnotationGroups(prefix);
    return !clean.contains("=") && !clean.contains("(");
  }

  /**
   * The segment prefix with every annotation GROUP (its name and
   * balanced argument list) removed — `@Tag(1) String ` reduces to
   * ` String `, the annotation's `(` never an initializer signal.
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
   * qualified name and, when present, its balanced argument list (the
   * R11-3 declarator-prefix discipline).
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
    return close + 1;
  }

  /**
   * The DECLARATOR discipline (the closing-verification finding): the
   * matched identifier must be the field's own name — immediately
   * followed by {@code =} or {@code ;} (never {@code [}, a type
   * argument, or another identifier) and never preceded by {@code .}
   * (a qualified type usage). {@code static Path lookup;} or
   * {@code @Path ... static String s;} are type positions of the name,
   * not fields OF the name — javac errors the import there (the P10
   * abstention class).
   */
  private static boolean isDeclaratorName(
      String masked, int nameAt, int nameLength, int statementEnd) {
    // The terminator scan runs TO the semicolon, not before it (the round-6
    // boundary fix): an UNINITIALIZED field `public static String Query;`
    // ends exactly at the statement's `;` and is still a declarator.
    int after = nameAt + nameLength;
    while (after < masked.length() && Character.isWhitespace(masked.charAt(after))) {
      after++;
    }
    // R10-5: trailing dimensions (`Path[]`) precede the terminator.
    while (after < masked.length() - 1
        && masked.charAt(after) == '[' && masked.charAt(after + 1) == ']') {
      after += 2;
      while (after < masked.length() && Character.isWhitespace(masked.charAt(after))) {
        after++;
      }
    }
    if (after >= masked.length()
        || (masked.charAt(after) != '=' && masked.charAt(after) != ';')) {
      return false;
    }
    int before = nameAt - 1;
    while (before >= 0 && Character.isWhitespace(masked.charAt(before))) {
      before--;
    }
    return before < 0 || masked.charAt(before) != '.';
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
    // R21-5: an AMBIGUOUS prefix (duplicate declared roots) is
    // distinguished from a missing one — it SUPPLIES (the abstention
    // direction), never falls through to the binary fallback that
    // can fabricate a PROVEN_CANONICAL over an unprovable competitor.
    if (typeFile.isEmpty()
        && WildcardBindingUniverse.qualifiedDeclarationCount(scanner, prefix) > 1) {
      return Branch.SUPPLIES;
    }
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
    // R4-6: a nested prefix's classfile is ALL-$ (`other/Holder$Child.class`)
    // or package-split (`other/Holder/Child.class`) — never only the slash
    // form; every split of the dotted prefix is probed.
    // R10-7: the tri-state — an UNREADABLE entry is an UNENUMERABLE
    // competitor (SUPPLIES, the abstention), never an absence.
    AnalysisContext context = scanner.context;
    for (String prefixClass : prefixClassSpellings(prefix)) {
      if (binaryPrefixLookupState(scanner, context, prefixClass)) {
        return Branch.SUPPLIES;
      }
    }
    return Branch.ABSENT;
  }

  /**
   * The R11-4 prefix lookup across both binary media: FOUND or
   * UNREADABLE ⇒ present (the UNREADABLE failure rides the fact-level
   * slot with the PREFIX path); the caller continues only when every
   * medium is ABSENT.
   */
  private static boolean binaryPrefixLookupState(
      SourceMetadataScanner scanner,
      AnalysisContext context,
      String prefixClass) {
    java.util.List<Path> media = new ArrayList<>();
    if (context.applicationClasses() != null) {
      media.add(context.applicationClasses());
    }
    media.addAll(context.dependencyClasspath());
    for (Path entry : media) {
      WildcardBindingUniverse.BinaryLookup state =
          WildcardBindingUniverse.binaryEntryState(entry, prefixClass);
      if (state == WildcardBindingUniverse.BinaryLookup.FOUND) {
        return true;
      }
      if (state == WildcardBindingUniverse.BinaryLookup.UNREADABLE) {
        scanner.lastBinaryLookupFailure = prefixClass;
        return true;
      }
    }
    return false;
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
  static boolean isPublic(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo type) {
    // R4-8/R4-9: the COMPLETE declaration prefix — an
    // annotation-argument-aware backward boundary (paren depth
    // shields `@Ann({...})` groups; the source is literal-masked, so
    // braces inside literals cannot reach the scan) replaces the
    // 200-character window and its raw-delimiter boundary.
    String masked =
        SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
    int boundary = declarationPrefixBoundary(masked, type.start());
    String modifiers = masked.substring(boundary, type.start());
    // fold-5: the TOKEN check (`R$public`/`publicThing` inside an
    // annotation argument or identifier never matches — the errs are
    // toward SUPPLIES/abstention, but the token keeps the metric honest).
    return hasModifierToken(modifiers, "public");
  }

  /** The previous declaration delimiter at parenthesis depth zero, scanning backwards. */
  private static int declarationPrefixBoundary(String masked, int from) {
    int depth = 0;
    int index = from;
    while (index > 0) {
      char current = masked.charAt(index - 1);
      if (current == ')') {
        depth++;
      } else if (current == '(') {
        depth--;
      } else if (depth == 0 && (current == '{' || current == '}' || current == ';')) {
        break;
      }
      index--;
    }
    return index;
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
    // R4-6: the member spellings enumerate every split of the dotted
    // prefix — package part with slashes, type part joined by `$`, the
    // member joining the type part by `$` — plus the pure-package form
    // (the member as a top-level classfile of a real package prefix).
    AnalysisContext context = scanner.context;
    for (String relative : memberClassSpellings(prefix, simpleName)) {
      // R10-7: the tri-state — an UNREADABLE lookup is an unenumerable
      // supplier (present, the abstention), and the failure rides the
      // fact-level slot.
      if (binaryMemberLookupState(scanner, context, relative)) {
        return true;
      }
    }
    // R4-7: only AVAILABLE inputs count as searched suppliers (the
    // health gate's own predicate) — a MISSING optional JAR is
    // declared-absent (§1a), and an all-missing list behaves as the
    // empty classpath. The applicationClasses entry counts
    // symmetrically (the round-2 finding-10 ruling).
    boolean binaryDeclared =
        context.applicationClasses() != null
            && java.nio.file.Files.exists(context.applicationClasses())
            && WildcardBindingUniverse.binaryEntryEnumerable(
                context.applicationClasses());
    for (Path entry : context.dependencyClasspath()) {
      if (java.nio.file.Files.exists(entry)
          && WildcardBindingUniverse.binaryEntryEnumerable(entry)) {
        binaryDeclared = true;
      }
    }
    return emptyClasspathMeansPresent && !binaryDeclared;
  }

  /** The classfile spellings of a dotted TYPE prefix (every package/type split). */
  private static List<String> prefixClassSpellings(String prefix) {
    List<String> segments = List.of(prefix.split("\\."));
    List<String> spellings = new ArrayList<>();
    for (int split = 1; split < segments.size(); split++) {
      spellings.add(String.join("/", segments.subList(0, split)) + "/"
          + String.join("$", segments.subList(split, segments.size())) + ".class");
    }
    spellings.add(prefix.replace('.', '/') + ".class");
    return spellings;
  }

  /**
   * The R10-7 member lookup across both binary media: FOUND or
   * UNREADABLE ⇒ present (the UNREADABLE failure rides the fact-level
   * slot); the caller continues only when every medium is ABSENT.
   */
  private static boolean binaryMemberLookupState(
      SourceMetadataScanner scanner,
      AnalysisContext context,
      String relative) {
    if (context.applicationClasses() != null) {
      WildcardBindingUniverse.BinaryLookup state =
          WildcardBindingUniverse.binaryEntryState(
              context.applicationClasses(), relative);
      if (state == WildcardBindingUniverse.BinaryLookup.FOUND
          || state == WildcardBindingUniverse.BinaryLookup.UNREADABLE) {
        if (state == WildcardBindingUniverse.BinaryLookup.UNREADABLE) {
          scanner.lastBinaryLookupFailure = relative;
        }
        return true;
      }
    }
    for (Path entry : context.dependencyClasspath()) {
      WildcardBindingUniverse.BinaryLookup state =
          WildcardBindingUniverse.binaryEntryState(entry, relative);
      if (state == WildcardBindingUniverse.BinaryLookup.FOUND
          || state == WildcardBindingUniverse.BinaryLookup.UNREADABLE) {
        if (state == WildcardBindingUniverse.BinaryLookup.UNREADABLE) {
          scanner.lastBinaryLookupFailure = relative;
        }
        return true;
      }
    }
    return false;
  }

  /** The classfile spellings of one member of a dotted prefix (every split, `$`-joined, plus the package form). */
  private static List<String> memberClassSpellings(String prefix, String simpleName) {
    List<String> segments = List.of(prefix.split("\\."));
    List<String> spellings = new ArrayList<>();
    for (int split = 1; split < segments.size(); split++) {
      spellings.add(String.join("/", segments.subList(0, split)) + "/"
          + String.join("$", segments.subList(split, segments.size()))
          + "$" + simpleName + ".class");
    }
    spellings.add(prefix.replace('.', '/') + "/" + simpleName + ".class");
    return spellings;
  }

  /**
   * True when one type's ACCESSIBLE member types include the name:
   * public, implicitly-public (interface members — CR-…6988), or
   * same-package. Cross-package PROTECTED members are NOT suppliers
   * (the round-4 GROUP H fix, the P1/P7/P9 javac receipts: javac binds
   * the canonical with a cross-package protected member present and
   * only errors ambiguous on the public control — JLS 6.6.2); a
   * same-package protected member stays a supplier.
   */
  private static boolean accessibleMemberSupplies(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile typeFile,
      String declared,
      String simpleName,
      String importerPackage) {
    return accessibleMemberSupplies(scanner, typeFile, declared, simpleName,
        importerPackage, false);
  }

  /**
   * The shared member-supplier predicate. {@code requireStaticEligible}
   * filters for the STATIC-import consults only (JLS 7.5.4 imports
   * static members — a non-static member class is not imported, the
   * P2c-4 family); the PLAIN type-on-demand form keeps the R3-1
   * discipline (declared accessible member types, staticness
   * irrelevant).
   */
  private static boolean accessibleMemberSupplies(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile typeFile,
      String declared,
      String simpleName,
      String importerPackage,
      boolean requireStaticEligible) {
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
      // GROUP H (R4-10, the P1/P7/P9 receipts): a cross-package
      // PROTECTED member type is not importable at an import site by
      // ANY importer — it is not a supplier. Same-package protected
      // stays (the P1 public control errors ambiguous, the protected
      // shape binds the canonical).
      boolean protectedAccessible =
          SourceMetadataScanner.hasModifier(annotations, "protected")
              && typeFile.packageName().equals(importerPackage);
      if (SourceMetadataScanner.hasModifier(annotations, "public")
          || protectedAccessible
          || WildcardBindingUniverse.declaringKind(typeFile, member).equals("interface")
          || typeFile.packageName().equals(importerPackage)) {
        if (requireStaticEligible && !staticEligible(typeFile, member)) {
          continue;
        }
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
    // R4-11/fold-6: Java identifier classes in every qualified segment
    // (`import static other.$Holder.*;` is legal and supplies — P5).
    java.util.regex.Matcher staticOnDemand = java.util.regex.Pattern
        .compile("(?m)\\bimport\\s+static\\s+"
            + "([\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*(?:\\s*\\.\\s*[\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*)*)\\s*\\.\\s*\\*\\s*;")
        .matcher(masked);
    while (staticOnDemand.find()) {
      String base = staticOnDemand.group(1).replaceAll("\\s+", "");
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
              simpleName, file.packageName(), true)) {
        return true;
      }
      // R7-12 (the round-8 fold): a DECLARED direct member type of the
      // name on the base HIDES every inherited member (JLS 8.5,
      // access-independent) — the inherited consult never runs; the
      // inaccessible direct member supplies nothing.
      if (declaredMemberOfName(scanner, baseFile.get(), declared, simpleName)) {
        continue;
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
            scanner, baseFile, declared, simpleName, null, true);
    if (intoPrefix == WildcardBindingResolution.Verdict.PROVEN_CANONICAL) {
      // No member is inherited into the prefix at all — nothing to import.
      return false;
    }
    WildcardBindingResolution.Verdict toImporter =
        WildcardBindingUniverse.levelInheritedVerdict(
            scanner, baseFile, declared, simpleName, importerPackage, true);
    if (toImporter == WildcardBindingResolution.Verdict.PROVEN_CANONICAL) {
      // Inherited into the prefix but NOT accessible to this importer.
      return false;
    }
    // SHADOWED in both, or an abstention in either: a competing supplier.
    return true;
  }


  private WildcardBindingSuppliers() {}
}
