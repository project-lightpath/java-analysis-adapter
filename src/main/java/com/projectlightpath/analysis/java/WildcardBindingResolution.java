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
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipFile;

/**
 * Issue #264 (PLAN-264): the JLS 6.4.1 adjudication of a wildcard-bound
 * simple annotation spelling, over the FULL type universe (the declared
 * source roots — the {@link AdvisoryDeclaredRootWalk} superset of the
 * selected fragment — plus the declared binary inputs), replacing the
 * trust-and-mark fold's file-scoped probe.
 *
 * <p>The ladder (each rung returning on a definite answer):
 * <ol>
 * <li>rung 1 — entry gate: a simple occurrence present, a canonical
 *     package on-demand-imported, no single-type import, no
 *     single-static-import of the name ⇒ NOT_WILDCARD_BOUND otherwise
 *     (the caller's strict behavior governs; never marked);</li>
 * <li>rung 2b — an in-file TYPE PARAMETER named like the annotation
 *     (the owner chain, or the method's own for method blocks —
 *     javac-probed: error-typed at both site forms) ⇒ UNPROVABLE
 *     (marker), never a member shadow;</li>
 * <li>rung 2 — same-CU top-level namesake / enclosing-chain member
 *     namesake (the #246-B guard, header/body scoped) ⇒ SHADOWED;</li>
 * <li>rung 3 — a same-package TOP-LEVEL namesake in any file of the
 *     full universe (any declaration position, unique match) ⇒
 *     SHADOWED; duplicates (illegal Java) ⇒ UNPROVABLE;</li>
 * <li>rung 4 — an inherited member namesake from a cross-file
 *     superclass (single level, direct members, JLS 8.5/8.2
 *     visibility), resolved over the full universe ⇒ SHADOWED;</li>
 * <li>rung 4b — the inherited member set is UNENUMERABLE (the owner or
 *     the resolved superclass declares a resolvable extends- or
 *     implements-clause beyond the followed first name, or the
 *     superclass resolves only in the declared binary universe or not
 *     at all) ⇒ UNPROVABLE (marker);</li>
 * <li>rung 5 — a same-package BINARY shadow on the declared
 *     applicationClasses classpath or a dependency entry ⇒
 *     SHADOWED;</li>
 * <li>rung 6 — a competing on-demand supplier (another on-demand
 *     package, a static-import-on-demand, or a second canonical
 *     package of the set) — found OR unenumerable ⇒ UNPROVABLE
 *     (javac ambiguity, SPIKE-3; never SHADOWED);</li>
 * <li>rung 6b — an owner chain that cannot be resolved to declared
 *     positions (the anonymous marker) ⇒ UNPROVABLE (defense-in-depth
 *     — unreachable in the opted-in lanes, which skip such
 *     declarations before any binding question, the cell-24
 *     receipt);</li>
 * <li>rung 7 — health gates: a missing declared root, an unparsed
 *     declared file, or an unreadable declared binary input ⇒
 *     UNPROVABLE (gates ONLY the proven verdict — a shadow found on an
 *     unhealthy walk still vetoes);</li>
 * <li>rung 8 — PROVEN_CANONICAL.</li>
 * </ol>
 *
 * <p>UNPROVABLE is the fail-safe verdict: the caller keeps the
 * pre-#264 behavior. The verdict→behavior mapping is LANE-SPECIFIC at
 * the repository seam (PLAN-264 §2, the round-8 fold): declining a
 * {@code @Query} there MINTS the delegated_implementation fact at
 * DEFINITE, so the lane's abstention is the ADMISSION — SHADOWED
 * declines, PROVEN and UNPROVABLE admit.
 */
final class WildcardBindingResolution {

  /** The ladder's adjudication of one wildcard-bound simple spelling. */
  enum Verdict { PROVEN_CANONICAL, SHADOWED, UNPROVABLE, NOT_WILDCARD_BOUND }

  /** The anonymous-owner marker (the unresolvable-chain rung 6b). */
  private static final String ANONYMOUS =
      SourceMetadataScanner.ANONYMOUS_OWNER;

  /**
   * Adjudicates the wildcard binding of {@code simpleName} at one
   * occurrence site. {@code methodTypeParameters} is the occurrence's
   * METHOD type-parameter list for method-block occurrences (nullable
   * for class-header sites — the method arm is javac-probed in scope,
   * PROBE-M).
   */
  static Verdict adjudicate(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String owner,
      String rawBlock,
      String simpleName,
      Set<String> canonical,
      boolean headerScoped,
      List<String> methodTypeParameters) {
    // Rung 1 — the entry gate.
    boolean simplePresent = SourceMetadataScanner
        .annotationOccurrences(rawBlock, simpleName).stream()
        .anyMatch(occurrence -> SourceMetadataScanner
            .annotationType(occurrence.source()).equals(simpleName));
    if (!simplePresent) {
      return Verdict.NOT_WILDCARD_BOUND;
    }
    boolean canonicalOnDemand = canonical.stream()
        .map(fqn -> fqn.substring(0, fqn.lastIndexOf('.')))
        .anyMatch(SourceMetadataScanner.onDemandImportPackages(file)::contains);
    if (!canonicalOnDemand) {
      return Verdict.NOT_WILDCARD_BOUND;
    }
    if (!SourceMetadataScanner.importedTypes(simpleName, file).isEmpty()) {
      return Verdict.NOT_WILDCARD_BOUND;
    }
    if (singleStaticImportNames(file).contains(simpleName)) {
      return Verdict.NOT_WILDCARD_BOUND;
    }
    // Rung 2b — type parameters (before rung 2: a co-presence is
    // error-typed, never a member shadow — javac-probed, P1/P2/P5).
    if (typeParameterNamesake(
            scanner, file, owner, simpleName, methodTypeParameters)
        != Verdict.NOT_WILDCARD_BOUND) {
      return Verdict.UNPROVABLE;
    }
    // Rung 2 — the in-file namesakes (the #246-B guard, scope-aware).
    if (sameFileTopLevelNamesake(file, simpleName)
        || (headerScoped
                ? SourceMetadataScannerTextLayer12
                    .memberTypeShadowsImportForHeader(file, simpleName, owner)
                : SourceMetadataScannerTextLayer12
                    .memberTypeShadowsImportFor(file, simpleName, owner))) {
      return Verdict.SHADOWED;
    }
    // Rung 3 — a cross-file same-package TOP-LEVEL namesake over the
    // full universe (unique ⇒ shadow; duplicates ⇒ abstain).
    List<String> samePackage = fullUniverseSamePackageTopLevelNamesakes(
        scanner, file, simpleName);
    if (samePackage.size() == 1) {
      return Verdict.SHADOWED;
    }
    if (samePackage.size() > 1) {
      return Verdict.UNPROVABLE;
    }
    // Rung 4/4b — the inherited member namesake and the unenumerable
    // inherited sets, over the full universe.
    Verdict inherited =
        inheritedMemberAdjudication(scanner, file, owner, simpleName);
    if (inherited != Verdict.PROVEN_CANONICAL) {
      return inherited;
    }
    // Rung 5 — the same-package BINARY shadow.
    if (binaryUniverseDeclares(scanner, file, simpleName)) {
      return Verdict.SHADOWED;
    }
    // Rung 6 — the competing on-demand suppliers.
    if (competingSupplierPresent(scanner, file, simpleName, canonical)) {
      return Verdict.UNPROVABLE;
    }
    // Rung 6b — the unresolvable owner chain (defense-in-depth).
    if (owner != null && (owner.equals(ANONYMOUS) || owner.contains("$" + ANONYMOUS))) {
      return Verdict.UNPROVABLE;
    }
    // Rung 7 — the health gates (PROVEN-only: shadows above still veto).
    if (!declaredUniverseHealthy(scanner)) {
      return Verdict.UNPROVABLE;
    }
    // Rung 8 — proven.
    return Verdict.PROVEN_CANONICAL;
  }

  // ------------------------------------------------------------------
  // The widened occurrence scan (the FES/veto opt-in, PLAN-264 §2): the
  // strict result plus the wildcard-PROVEN simple occurrences.
  // ------------------------------------------------------------------

  /**
   * The canonical occurrences with the wildcard-bound simple spelling
   * ADMITTED when the ladder proves the binding (PROVEN only —
   * SHADOWED and UNPROVABLE keep the strict decline; the fail-safe
   * direction for the fact-minting lanes).
   */
  static List<SourceMetadataScannerState.AnnotationOccurrence>
      canonicalOccurrencesResolved(
          SourceMetadataScanner scanner,
          SourceMetadataScannerState.SourceFile file,
          String owner,
          String block,
          String simpleName,
          Set<String> canonical,
          boolean headerScoped,
          List<String> methodTypeParameters) {
    List<SourceMetadataScannerState.AnnotationOccurrence> strict =
        SourceMetadataScanner.canonicalAnnotationOccurrences(
            file, owner, block, simpleName, canonical, headerScoped);
    boolean canonicalSimple = strict.stream().anyMatch(occurrence ->
        SourceMetadataScanner.annotationType(occurrence.source())
            .equals(simpleName));
    if (canonicalSimple) {
      return strict;
    }
    if (adjudicate(scanner, file, owner, block, simpleName, canonical,
            headerScoped, methodTypeParameters)
        != Verdict.PROVEN_CANONICAL) {
      return strict;
    }
    return SourceMetadataScanner.annotationOccurrences(block, simpleName)
        .stream()
        .filter(occurrence -> {
          String type = SourceMetadataScanner.annotationType(occurrence.source());
          return canonical.contains(type) || type.equals(simpleName);
        })
        .toList();
  }

  // ------------------------------------------------------------------
  // Rung 1 helpers.
  // ------------------------------------------------------------------

  /**
   * The simple names imported by SINGLE-STATIC-IMPORT declarations
   * (`import static com.X.Outer.Name;`) — the shared extractor misses
   * static imports entirely (the M3 gap; the ladder carries its own).
   */
  private static Set<String> singleStaticImportNames(
      SourceMetadataScannerState.SourceFile file) {
    Set<String> result = new LinkedHashSet<>();
    Matcher matcher = Pattern
        .compile("(?m)\\bimport\\s+static\\s+([A-Za-z_][\\w.]*)\\s*;")
        .matcher(file.source());
    while (matcher.find()) {
      String imported = matcher.group(1);
      result.add(imported.substring(imported.lastIndexOf('.') + 1));
    }
    return result;
  }

  // ------------------------------------------------------------------
  // Rung 2b — the type-parameter namesake.
  // ------------------------------------------------------------------

  private static final int DECLARATOR_WINDOW = 400;

  /**
   * The METHOD's own type-parameter names for one method-block
   * occurrence (javac-probed: in scope at the method's annotations,
   * PROBE-M — `@Path("/x") <Path> void m()` is error-typed). Extracted
   * from the masked source at the method start, anchored on the
   * method's return type and name; a declarator whose type-parameter
   * list cannot be parsed yields an empty list (the over-abstention
   * residual — an unparseable {@code <} before the declarator is
   * exotic, ledgered).
   */
  static List<String> methodTypeParameters(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.MethodInfo method) {
    String masked = SourceMetadataScanner.maskStringLiterals(file.source());
    int from = Math.max(0, method.start());
    String slice = masked.substring(from,
        Math.min(masked.length(), from + DECLARATOR_WINDOW));
    Matcher matcher = Pattern
        .compile("<([^<>]*)>\\s*[^<>{}()=;]+?\\s+"
            + Pattern.quote(method.name()) + "\\s*\\(")
        .matcher(slice);
    if (!matcher.find()) {
      return List.of();
    }
    List<String> names = new ArrayList<>();
    for (String parameter : matcher.group(1).split(",")) {
      names.add(parameter.trim().split("\\s+")[0].split("<")[0]);
    }
    return names;
  }

  /**
   * NOT_WILDCARD_BOUND when no in-scope type parameter carries the
   * name; any other value means a namesake was found (the caller
   * abstains). The OWNER CHAIN's type parameters cover both site forms
   * (a class type parameter scopes over the entire declaration,
   * including its own header — javac-probed, P1); the METHOD's own type
   * parameters are consulted for method-block occurrences (PROBE-M).
   */
  private static Verdict typeParameterNamesake(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String owner,
      String simpleName,
      List<String> methodTypeParameters) {
    if (methodTypeParameters != null
        && methodTypeParameters.contains(simpleName)) {
      return Verdict.UNPROVABLE;
    }
    if (owner == null || owner.isBlank()) {
      return Verdict.NOT_WILDCARD_BOUND;
    }
    int cursor = owner.length();
    while (true) {
      String level = cursor == owner.length()
          ? owner : owner.substring(0, cursor);
      if (declaresTypeParameterNamed(file, level, simpleName)) {
        return Verdict.UNPROVABLE;
      }
      int dollar = level.lastIndexOf('$');
      if (dollar <= 0) {
        return Verdict.NOT_WILDCARD_BOUND;
      }
      cursor = dollar;
    }
  }

  /**
   * True when the named type's header declares a type parameter with
   * the simple name. A header whose type-parameter list cannot be
   * parsed while containing a {@code <} before the body abstains
   * (over-abstention, the marker direction — safe).
   */
  private static boolean declaresTypeParameterNamed(
      SourceMetadataScannerState.SourceFile file,
      String typeName,
      String simpleName) {
    String header = SourceMetadataScanner.maskStringLiterals(
        SourceMetadataScanner.typeHeader(file, typeName));
    if (header.isBlank()) {
      return false;
    }
    Matcher matcher = Pattern
        .compile("\\b(?:class|interface|record|enum)\\s+"
            + Pattern.quote(simpleSegment(typeName))
            + "\\s*(<[^>]*>)?")
        .matcher(header);
    if (!matcher.find() || matcher.group(1) == null) {
      return false;
    }
    for (String parameter : matcher.group(1).substring(1,
             matcher.group(1).length() - 1).split(",")) {
      String name = parameter.trim().split("\\s+")[0].split("<")[0];
      if (name.equals(simpleName)) {
        return true;
      }
    }
    return false;
  }

  private static String simpleSegment(String typeName) {
    String simple = typeName;
    int dollar = simple.lastIndexOf('$');
    int dot = simple.lastIndexOf('.');
    int cut = Math.max(dollar, dot);
    return cut < 0 ? simple : simple.substring(cut + 1);
  }

  /**
   * A same-compilation-unit TOP-LEVEL type named {@code simpleName} (a
   * declaration not nested inside any other declared type) — in scope
   * for the whole compilation unit, ranking above an on-demand import
   * (JLS 6.4.1). The ASR shape, carried into the ladder.
   */
  private static boolean sameFileTopLevelNamesake(
      SourceMetadataScannerState.SourceFile file, String simpleName) {
    List<SourceMetadataScannerState.TypeInfo> declarations =
        SourceMetadataScanner.typeDeclarations(file);
    for (SourceMetadataScannerState.TypeInfo type : declarations) {
      if (!simpleName.equals(type.name())) {
        continue;
      }
      boolean nested = declarations.stream()
          .anyMatch(other -> other.start() < type.start() && type.start() < other.end());
      if (!nested) {
        return true;
      }
    }
    return false;
  }

  // ------------------------------------------------------------------
  // Rung 3 — the full-universe same-package top-level namesakes.
  // ------------------------------------------------------------------

  /**
   * The TOP-LEVEL types named {@code simpleName} in the same package
   * across the FULL universe (the declared-root walk — a superset of
   * the selected set), at any declaration position, excluding the
   * occurrence's own compilation unit (rung 2 owns same-CU shapes).
   * Nested and method-local declarations are never in scope by simple
   * name from another CU (JLS 6.5) and are filtered out.
   */
  private static List<String> fullUniverseSamePackageTopLevelNamesakes(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName) {
    List<String> matches = new ArrayList<>();
    for (SourceMetadataScannerState.SourceFile candidate
        : walkedSources(scanner)) {
      if (samePhysicalFile(candidate, file)) {
        continue;
      }
      if (!candidate.packageName().equals(file.packageName())) {
        continue;
      }
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(candidate)) {
        if (!simpleName.equals(type.name()) || isNested(candidate, type)) {
          continue;
        }
        matches.add(scanner.typeContaining(candidate, type.start()));
      }
    }
    return matches;
  }

  private static boolean isNested(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo type) {
    return SourceMetadataScanner.typeDeclarations(file).stream()
        .anyMatch(outer ->
            outer.start() < type.start() && type.start() < outer.end());
  }

  private static boolean samePhysicalFile(
      SourceMetadataScannerState.SourceFile first,
      SourceMetadataScannerState.SourceFile second) {
    if (first == second) {
      return true;
    }
    return first.path().toAbsolutePath().normalize()
        .equals(second.path().toAbsolutePath().normalize());
  }

  // ------------------------------------------------------------------
  // Rungs 4/4b — the inherited member adjudication.
  // ------------------------------------------------------------------

  /**
   * SHADOWED when a direct member type named {@code simpleName} is
   * inherited into the owner from its single-level superclass (the
   * FIRST extends name only, the AGENTS site-filter rule) resolved
   * over the full universe; UNPROVABLE when the inherited member set
   * beyond that first name is unenumerable (an implements clause, a
   * multi-name extends clause, an unresolvable superclass, or a
   * resolvable extends/implements clause on the resolved superclass —
   * the P3/P3b/P4 probes); PROVEN_CANONICAL when the enumerable set is
   * shadow-free. The member check runs BEFORE the abstention: a hit on
   * the first name is definite even when the rest of the clause is
   * unenumerable (the plan's 4-before-4b order).
   */
  private static Verdict inheritedMemberAdjudication(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String owner,
      String simpleName) {
    if (owner == null || owner.isBlank()
        || owner.equals(ANONYMOUS) || owner.contains("$" + ANONYMOUS)) {
      // No resolvable owner chain: the inherited set is unenumerable.
      return Verdict.UNPROVABLE;
    }
    String header = SourceMetadataScanner.maskStringLiterals(
        SourceMetadataScanner.typeHeader(file, owner));
    int extendsIndex = SourceMetadataScanner.topLevelKeywordIndex(header, "extends");
    if (extendsIndex < 0) {
      // Implicit Object superclass: enumerable (Object declares no
      // nested types), no inherited namesake. An implements clause
      // still leaves the superinterface set unenumerable (P3).
      return SourceMetadataScanner.keywordIndexAfter(header, "implements", 0) >= 0
          ? Verdict.UNPROVABLE : Verdict.PROVEN_CANONICAL;
    }
    int permitsIndex =
        SourceMetadataScanner.keywordIndexAfter(header, "permits", extendsIndex);
    int end = permitsIndex >= 0 ? permitsIndex : header.length();
    List<String> names = SourceMetadataScanner.typeNames(
        header.substring(extendsIndex + "extends".length(), end));
    if (names.isEmpty()) {
      return Verdict.PROVEN_CANONICAL;
    }
    String spelling = names.get(0);
    Optional<SourceMetadataScannerState.SourceFile> superFile =
        fullUniverseTypeFile(scanner, file, spelling);
    if (superFile.isEmpty()) {
      // Unresolvable in source; a binary-only superclass (or no
      // superclass at all) leaves the member set unenumerable.
      return Verdict.UNPROVABLE;
    }
    SourceMetadataScannerState.SourceFile superclass = superFile.get();
    String superTypeName = fullUniverseTypeNameOf(scanner, superclass, spelling, file);
    if (superTypeName == null) {
      return Verdict.UNPROVABLE;
    }
    // Direct members only (JLS 8.5), with the 8.2 visibility rules —
    // BEFORE any clause abstention (the plan's 4-before-4b order).
    for (SourceMetadataScannerState.TypeInfo member
        : SourceMetadataScanner.typeDeclarations(superclass)) {
      if (!simpleName.equals(member.name())) {
        continue;
      }
      if (!scanner.typeContaining(superclass, member.start())
          .equals(superTypeName + "$" + simpleName)) {
        continue;
      }
      if (isInheritedIntoPackage(scanner, superclass, member,
          file.packageName())) {
        return Verdict.SHADOWED;
      }
    }
    // No hit on the first name: the REST of the clause and the
    // superclass's own resolvable clauses make the set unenumerable.
    if (names.size() > 1
        || SourceMetadataScanner.keywordIndexAfter(header, "implements", 0) >= 0) {
      return Verdict.UNPROVABLE;
    }
    String superHeader = SourceMetadataScanner.maskStringLiterals(
        SourceMetadataScanner.typeHeader(superclass, superTypeName));
    if (SourceMetadataScanner.topLevelKeywordIndex(superHeader, "extends") >= 0
        || SourceMetadataScanner.keywordIndexAfter(superHeader, "implements", 0) >= 0) {
      return Verdict.UNPROVABLE;
    }
    return Verdict.PROVEN_CANONICAL;
  }

  /**
   * Resolves one extends-clause spelling to a full-universe SOURCE
   * file (the walk plus the selected set), JLS 6.4.1 precedence: a
   * qualified spelling resolves directly; a simple spelling consults
   * the same package (any position, unique), then the explicit import.
   */
  private static Optional<SourceMetadataScannerState.SourceFile>
      fullUniverseTypeFile(
          SourceMetadataScanner scanner,
          SourceMetadataScannerState.SourceFile file,
          String spelling) {
    if (spelling.indexOf('.') >= 0) {
      String qualified = file.packageName().isBlank()
          ? spelling : null;
      String candidate = qualified != null
          ? qualified : spelling;
      for (SourceMetadataScannerState.SourceFile walked : walkedSources(scanner)) {
        for (SourceMetadataScannerState.TypeInfo type
            : SourceMetadataScanner.typeDeclarations(walked)) {
          if (scanner.typeContaining(walked, type.start())
              .replace('$', '.').equals(candidate)
              || scanner.typeContaining(walked, type.start()).equals(candidate)) {
            return Optional.of(walked);
          }
        }
      }
      return Optional.empty();
    }
    if (!SourceMetadataScanner.importedTypes(spelling, file).isEmpty()) {
      List<String> imported = SourceMetadataScanner.importedTypes(spelling, file);
      for (String fqn : imported) {
        for (SourceMetadataScannerState.SourceFile walked : walkedSources(scanner)) {
          for (SourceMetadataScannerState.TypeInfo type
              : SourceMetadataScanner.typeDeclarations(walked)) {
            if (scanner.typeContaining(walked, type.start())
                .equals(fqn.replace('$', '.'))) {
              return Optional.of(walked);
            }
          }
        }
      }
      return Optional.empty();
    }
    // Same package, any position, unique match (the walk superset).
    List<String> matches = new ArrayList<>();
    for (SourceMetadataScannerState.SourceFile walked : walkedSources(scanner)) {
      if (!walked.packageName().equals(file.packageName())) {
        continue;
      }
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(walked)) {
        if (spelling.equals(type.name()) && !isNested(walked, type)) {
          matches.add(scanner.typeContaining(walked, type.start()));
        }
      }
    }
    if (matches.size() != 1) {
      return Optional.empty();
    }
    for (SourceMetadataScannerState.SourceFile walked : walkedSources(scanner)) {
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(walked)) {
        if (spelling.equals(type.name())
            && !isNested(walked, type)
            && scanner.typeContaining(walked, type.start())
                .equals(matches.get(0))) {
          return Optional.of(walked);
        }
      }
    }
    return Optional.empty();
  }

  /**
   * The walked file's declared name ($-form) for the resolved
   * superclass spelling — matched with dot/dollar tolerance against
   * the spelling, returning the renderer's {@code typeContaining}
   * form so rung 4's member-owner comparison aligns.
   */
  private static String fullUniverseTypeNameOf(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile superclass,
      String spelling,
      SourceMetadataScannerState.SourceFile file) {
    String dottedSpelling = spelling.indexOf('.') >= 0
        ? spelling : null;
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(superclass)) {
      String declared = scanner.typeContaining(superclass, type.start());
      if (spelling.equals(type.name()) && !isNested(superclass, type)) {
        return declared;
      }
      if (dottedSpelling != null
          && declared.replace('$', '.').equals(dottedSpelling)
          && !isNested(superclass, type)) {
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

  // ------------------------------------------------------------------
  // Rung 5 — the declared binary universe.
  // ------------------------------------------------------------------

  /**
   * True when a same-package classfile for the simple name exists on
   * the DECLARED binary inputs (applicationClasses or a dependency
   * classpath entry — SPIKE-1: a same-package classfile binds over an
   * on-demand import). Undeclared inputs are declared-absent
   * (PLAN-264 §1a).
   */
  private static boolean binaryUniverseDeclares(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName) {
    String relative = (file.packageName().isBlank()
        ? "" : file.packageName().replace('.', '/') + "/")
        + simpleName + ".class";
    AnalysisContext context = scanner.context;
    Path applicationClasses = context.applicationClasses();
    if (applicationClasses != null && binaryEntryDeclares(applicationClasses, relative)) {
      return true;
    }
    for (Path entry : context.dependencyClasspath()) {
      if (binaryEntryDeclares(entry, relative)) {
        return true;
      }
    }
    return false;
  }

  private static boolean binaryEntryDeclares(Path entry, String relative) {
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

  // ------------------------------------------------------------------
  // Rung 6 — the competing on-demand suppliers.
  // ------------------------------------------------------------------

  /**
   * True when a supplier OTHER than the canonical wildcard could bind
   * the name: a second canonical package of the set on-demand-imported,
   * another on-demand package that DECLARES the name (source or
   * declared binary), or another on-demand package whose contents
   * cannot be enumerated (an import statement DECLARES its supplier —
   * health-gated), or a static-import-on-demand of a type with a
   * member named like the annotation (enumerated over the universe;
   * unresolvable ⇒ abstain). Never a SHADOW: javac is AMBIGUOUS
   * (SPIKE-3) or the binding is unprovable.
   */
  private static boolean competingSupplierPresent(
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
      // Both canonical packages on-demand: javac ambiguity (the
      // fixture carries both suppliers; when neither is enumerable the
      // shape is still health-gated — the §1a edge).
      return true;
    }
    for (String pkg : SourceMetadataScanner.onDemandImportPackages(file)) {
      if (canonicalPackages.contains(pkg)) {
        continue;
      }
      if (packageSuppliesName(scanner, file, pkg, simpleName)) {
        return true;
      }
    }
    // Static-import-on-demand suppliers.
    Matcher staticOnDemand = Pattern
        .compile("(?m)\\bimport\\s+static\\s+([A-Za-z_][\\w.]*)\\.\\*\\s*;")
        .matcher(file.source());
    while (staticOnDemand.find()) {
      if (staticOnDemandTypeHasMember(
          scanner, file, staticOnDemand.group(1), simpleName)) {
        return true;
      }
    }
    return false;
  }

  /**
   * True when one non-canonical on-demand package supplies the name:
   * a full-universe source type, or a declared binary classfile — OR
   * the package cannot be enumerated (no source, no declared binary
   * entry, not the JDK known list): an import statement declares its
   * supplier, so unenumerable ⇒ present (the abstention).
   */
  private static boolean packageSuppliesName(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String pkg,
      String simpleName) {
    if (!SourceMetadataScannerTextLayer12
            .onDemandImportedJdkTypes(simpleName, file).isEmpty()
        && pkg.startsWith("java.")) {
      return true;
    }
    for (SourceMetadataScannerState.SourceFile walked : walkedSources(scanner)) {
      if (!walked.packageName().equals(pkg)) {
        continue;
      }
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(walked)) {
        if (simpleName.equals(type.name())) {
          return true;
        }
      }
    }
    String relative = pkg.replace('.', '/') + "/" + simpleName + ".class";
    AnalysisContext context = scanner.context;
    Path applicationClasses = context.applicationClasses();
    if (applicationClasses != null && Files.exists(applicationClasses)
        && binaryEntryDeclares(applicationClasses, relative)) {
      return true;
    }
    boolean binaryDeclared = false;
    for (Path entry : context.dependencyClasspath()) {
      if (binaryEntryDeclares(entry, relative)) {
        return true;
      }
      binaryDeclared = true;
    }
    // No source, no binary hit. A DECLARED classpath (non-empty) was
    // fully consulted: the package is enumerable and absent — the
    // import cannot supply the name. An EMPTY classpath leaves the
    // package unenumerable: the import statement DECLARES its supplier
    // (the §1a carve-out), so the shape abstains.
    return !binaryDeclared;
  }

  /**
   * True when the static-import-on-demand base type declares a member
   * named like the annotation (enumerated over the full universe), or
   * the base type does not resolve (unenumerable ⇒ abstain).
   */
  private static boolean staticOnDemandTypeHasMember(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String baseFqn,
      String simpleName) {
    for (SourceMetadataScannerState.SourceFile walked : walkedSources(scanner)) {
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(walked)) {
        String declared = scanner.typeContaining(walked, type.start());
        String dotted = declared.replace('$', '.');
        if (!dotted.equals(baseFqn)) {
          continue;
        }
        for (SourceMetadataScannerState.TypeInfo member
            : SourceMetadataScanner.typeDeclarations(walked)) {
          if (simpleName.equals(member.name())
              && scanner.typeContaining(walked, member.start())
                  .equals(declared + "$" + simpleName)) {
            return true;
          }
        }
        return false;
      }
    }
    // Unresolvable base type: the member set is unenumerable.
    return true;
  }

  // ------------------------------------------------------------------
  // Rung 7 — the health gates.
  // ------------------------------------------------------------------

  /**
   * True when the declared universe is complete enough to prove
   * absence: no missing declared root, no unparsed declared file, and
   * every DECLARED binary input enumerable (an existing-but-unreadable
   * jar fails closed; an ABSENT input is declared-absent, §1a).
   */
  private static boolean declaredUniverseHealthy(SourceMetadataScanner scanner) {
    AdvisoryDeclaredRootWalk walk = scanner.declaredRootWalk();
    if (!walk.missingDeclaredRoots().isEmpty()
        || !walk.unparsedDeclaredFiles().isEmpty()) {
      return false;
    }
    AnalysisContext context = scanner.context;
    if (context.applicationClasses() != null) {
      Path classes = context.applicationClasses();
      if (Files.exists(classes) && !Files.isDirectory(classes)) {
        return false;
      }
    }
    for (Path entry : context.dependencyClasspath()) {
      if (Files.exists(entry)
          && !Files.isDirectory(entry)
          && entry.toString().toLowerCase(Locale.ROOT).endsWith(".jar")
          && !jarReadable(entry)) {
        return false;
      }
    }
    return true;
  }

  private static boolean jarReadable(Path entry) {
    try (ZipFile archive = new ZipFile(entry.toFile())) {
      return true;
    } catch (IOException error) {
      return false;
    }
  }

  // ------------------------------------------------------------------
  // The walk access (cached on the scanner, one walk per scan).
  // ------------------------------------------------------------------

  /**
   * The walked sources of the full universe (a superset of the
   * selected set), in the walk's deterministic order.
   */
  private static List<SourceMetadataScannerState.SourceFile> walkedSources(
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

  private WildcardBindingResolution() {}
}
