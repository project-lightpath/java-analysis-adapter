package com.projectlightpath.analysis.java;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
 * <p>The full-universe consults (rungs 3-6) live in
 * {@link WildcardBindingUniverse} — the PMD GodClass split (the ISR
 * precedent; behavior identical). UNPROVABLE is the fail-safe verdict:
 * the caller keeps the pre-#264 behavior. The verdict→behavior mapping
 * is LANE-SPECIFIC at the repository seam (PLAN-264 §2, the round-8
 * fold): declining a {@code @Query} there MINTS the
 * delegated_implementation fact at DEFINITE, so the lane's abstention
 * is the ADMISSION — SHADOWED declines, PROVEN and UNPROVABLE admit.
 */
final class WildcardBindingResolution {

  /** The ladder's adjudication of one wildcard-bound simple spelling. */
  enum Verdict { PROVEN_CANONICAL, SHADOWED, UNPROVABLE, NOT_WILDCARD_BOUND }

  /**
   * Adjudicates the wildcard binding of {@code simpleName} at one
   * occurrence site. {@code methodTypeParameters} is the occurrence's
   * METHOD type-parameter list for method-block occurrences: NULL
   * means the declarator's list could not be parsed — the ABSTENTION
   * (REVIEW_264 MAJOR-1; the ladder returns UNPROVABLE, never falls
   * through toward PROVEN); {@code List.of()} is the class-header-site
   * spelling (no enclosing method).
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
    if (!wildcardBound(file, rawBlock, simpleName, canonical)) {
      return Verdict.NOT_WILDCARD_BOUND;
    }
    // Rung 2b — type parameters (before rung 2: a co-presence is
    // error-typed, never a member shadow — javac-probed, P1/P2/P5).
    if (typeParameterNamesake(file, owner, simpleName, methodTypeParameters)) {
      return Verdict.UNPROVABLE;
    }
    // Rung 2 — the in-file namesakes (the #246-B guard, scope-aware).
    if (inFileNamesake(file, owner, rawBlock, simpleName, headerScoped)) {
      return Verdict.SHADOWED;
    }
    // Rung 3 — a cross-file same-package TOP-LEVEL namesake over the
    // full universe (unique ⇒ shadow; duplicates ⇒ abstain).
    Verdict samePackage = samePackageAdjudication(scanner, file, simpleName);
    if (samePackage != Verdict.PROVEN_CANONICAL) {
      return samePackage;
    }
    // Rungs 4/4b — the inherited member namesake and the unenumerable
    // inherited sets, over the full universe.
    Verdict inherited = WildcardBindingUniverse
        .inheritedMemberAdjudication(scanner, file, owner, simpleName);
    if (inherited != Verdict.PROVEN_CANONICAL) {
      return inherited;
    }
    // Rung 5 — the same-package BINARY shadow.
    if (WildcardBindingUniverse.binaryUniverseDeclares(scanner, file, simpleName)) {
      return Verdict.SHADOWED;
    }
    // Rung 6 — the competing on-demand suppliers.
    if (WildcardBindingUniverse
        .competingSupplierPresent(scanner, file, simpleName, canonical)) {
      return Verdict.UNPROVABLE;
    }
    // Rung 6b — the unresolvable owner chain (defense-in-depth).
    if (unresolvableOwner(owner)) {
      return Verdict.UNPROVABLE;
    }
    // Rung 7 — the health gates (PROVEN-only: shadows above still veto).
    if (!declaredUniverseHealthy(scanner)) {
      return Verdict.UNPROVABLE;
    }
    // Rung 8 — proven.
    return Verdict.PROVEN_CANONICAL;
  }

  /**
   * Rung 2: TRUE when an in-file namesake shadows the wildcard — a
   * same-CU TOP-LEVEL type, or an enclosing-chain MEMBER namesake
   * (the #246-B guard, header/body scoped; JDK-4901280 at headers).
   */
  private static boolean inFileNamesake(
      SourceMetadataScannerState.SourceFile file,
      String owner,
      String rawBlock,
      String simpleName,
      boolean headerScoped) {
    if (sameFileTopLevelNamesake(file, simpleName)) {
      return true;
    }
    if (SourceMetadataScanner.annotationOccurrences(rawBlock, simpleName).isEmpty()) {
      return false;
    }
    return headerScoped
        ? SourceMetadataScannerTextLayer12
            .memberTypeShadowsImportForHeader(file, simpleName, owner)
        : SourceMetadataScannerTextLayer12
            .memberTypeShadowsImportFor(file, simpleName, owner);
  }

  /**
   * Rung 3: SHADOWED on a unique cross-file same-package TOP-LEVEL
   * namesake over the full universe; UNPROVABLE on duplicates (illegal
   * Java); PROVEN_CANONICAL when none.
   */
  private static Verdict samePackageAdjudication(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName) {
    int count = WildcardBindingUniverse
        .samePackageTopLevelNamesakes(scanner, file, simpleName).size();
    if (count == 1) {
      return Verdict.SHADOWED;
    }
    return count > 1 ? Verdict.UNPROVABLE : Verdict.PROVEN_CANONICAL;
  }

  /**
   * Rung 6b: the anonymous marker or a local-class link (a {@code $}
   * digit segment — the binary-ish rendering of a method-local class)
   * anywhere in the owner chain. Unreachable in the opted-in lanes
   * (FV11 skips such declarations before any binding question, the
   * cell-24 receipt); defense-in-depth.
   */
  private static boolean unresolvableOwner(String owner) {
    return owner != null
        && (SourceMetadataScanner.isAnonymousOwner(owner)
            || owner.contains("$" + SourceMetadataScanner.ANONYMOUS_OWNER)
            || owner.matches(".*\\$\\d.*"));
  }

  /**
   * Rung 1: TRUE when the simple spelling is genuinely wildcard-bound —
   * a simple occurrence present in the raw block, a canonical package
   * on-demand-imported, no single-type import, and no
   * single-static-import of the name (each miss ⇒ NOT_WILDCARD_BOUND).
   */
  private static boolean wildcardBound(
      SourceMetadataScannerState.SourceFile file,
      String rawBlock,
      String simpleName,
      Set<String> canonical) {
    boolean simplePresent = SourceMetadataScanner
        .annotationOccurrences(rawBlock, simpleName).stream()
        .anyMatch(occurrence -> SourceMetadataScanner
            .annotationType(occurrence.source()).equals(simpleName));
    if (!simplePresent) {
      return false;
    }
    boolean canonicalOnDemand = canonical.stream()
        .map(fqn -> fqn.substring(0, fqn.lastIndexOf('.')))
        .anyMatch(SourceMetadataScanner.onDemandImportPackages(file)::contains);
    if (!canonicalOnDemand) {
      return false;
    }
    if (!SourceMetadataScanner.importedTypes(simpleName, file).isEmpty()) {
      return false;
    }
    return !singleStaticImportNames(file).contains(simpleName);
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
    if (canonicalSimple
        || adjudicate(scanner, file, owner, block, simpleName, canonical,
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
  // Rung 1 helper — the single-static-import extractor.
  // ------------------------------------------------------------------

  /**
   * The simple names imported by SINGLE-STATIC-IMPORT declarations
   * (`import static com.X.Outer.Name;`) — the shared extractor misses
   * static imports entirely (the M3 gap; the ladder carries its own).
   */
  private static Set<String> singleStaticImportNames(
      SourceMetadataScannerState.SourceFile file) {
    Set<String> result = new java.util.LinkedHashSet<>();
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
   * PROBE-M — `@Path("/x") <Path> void m()` is error-typed). NULL when
   * the declarator carries a type-parameter list the extractor cannot
   * parse — the ABSTENTION: an unresolvable list must never fall
   * through toward PROVEN (REVIEW_264 MAJOR-1; the caller abstains on
   * null). Annotations are stripped off type-parameter names
   * (`<@Deprecated Path>` ⇒ Path), and generic return types are
   * spanned. Class-header sites pass {@code List.of()} (no enclosing
   * method), never null.
   */
  static List<String> methodTypeParameters(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.MethodInfo method) {
    String masked = SourceMetadataScanner.maskStringLiterals(file.source());
    int from = Math.max(0, method.start());
    String slice = masked.substring(from,
        Math.min(masked.length(), from + DECLARATOR_WINDOW));
    Matcher matcher = Pattern
        .compile("<([^<>]*)>\\s*[^{}()=;]*?\\s+"
            + Pattern.quote(method.name()) + "\\s*\\(")
        .matcher(slice);
    if (!matcher.find()) {
      // A '<' before the declarator that the anchored pattern cannot
      // resolve: unparseable ⇒ abstain (null), never fall through.
      int nameAt = slice.indexOf(method.name() + "(");
      int unresolved = nameAt >= 0 ? slice.lastIndexOf('<', nameAt) : slice.indexOf('<');
      return unresolved >= 0 ? null : List.of();
    }
    List<String> names = new ArrayList<>();
    for (String parameter : matcher.group(1).split(",")) {
      String name = parameter.trim()
          .replaceFirst("^(@\\w+\\s+)+", "")
          .split("\\s+")[0].split("<")[0];
      if (!name.matches("[A-Za-z_$][\\w$]*")) {
        return null;
      }
      names.add(name);
    }
    return names;
  }

  /**
   * TRUE when an in-scope type parameter carries the name, OR the
   * owner header's type-parameter list cannot be parsed (the
   * ABSTENTION — the caller abstains, never falls through toward
   * PROVEN; REVIEW_264 MAJOR-1). The OWNER CHAIN's type parameters
   * cover both site forms (a class type parameter scopes over the
   * entire declaration, including its own header — javac-probed, P1);
   * the METHOD'S own type parameters are consulted for method-block
   * occurrences (PROBE-M).
   */
  private static boolean typeParameterNamesake(
      SourceMetadataScannerState.SourceFile file,
      String owner,
      String simpleName,
      List<String> methodTypeParameters) {
    if (methodTypeParameters == null
        || methodTypeParameters.contains(simpleName)) {
      return true;
    }
    if (owner == null || owner.isBlank()) {
      return false;
    }
    int cursor = owner.length();
    while (true) {
      String level = cursor == owner.length()
          ? owner : owner.substring(0, cursor);
      if (declaresTypeParameterNamed(file, level, simpleName)) {
        return true;
      }
      int dollar = level.lastIndexOf('$');
      if (dollar <= 0) {
        return false;
      }
      cursor = dollar;
    }
  }

  /**
   * True when the named type's header declares a type parameter with
   * the simple name, or its type-parameter list cannot be parsed
   * (either way the caller abstains). Annotations are stripped off the
   * parameter names (`class Usage<@Deprecated Path>` ⇒ Path,
   * REVIEW_264 MAJOR-1).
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
    if (!matcher.find()) {
      return false;
    }
    if (matcher.group(1) == null) {
      // No list matched the anchored pattern. A '<' IMMEDIATELY after
      // the type name (the only place a type-parameter list can sit)
      // means the list is unparseable ⇒ abstain; a '<' elsewhere in the
      // header (e.g. generic superinterface arguments) is NOT a
      // type-parameter list (the REVIEW_264 regression fold).
      return matcher.end() < header.length() && header.charAt(matcher.end()) == '<';
    }
    for (String parameter : matcher.group(1).substring(1,
             matcher.group(1).length() - 1).split(",")) {
      String name = parameter.trim()
          .replaceFirst("^(@\\w+\\s+)+", "")
          .split("\\s+")[0].split("<")[0];
      if (!name.matches("[A-Za-z_$][\\w$]*")) {
        return true;
      }
      if (name.equals(simpleName)) {
        return true;
      }
    }
    return false;
  }

  private static String simpleSegment(String typeName) {
    String simple = typeName;
    int cut = Math.max(simple.lastIndexOf('$'), simple.lastIndexOf('.'));
    return cut < 0 ? simple : simple.substring(cut + 1);
  }

  // ------------------------------------------------------------------
  // Rung 2 helper — the same-CU top-level namesake.
  // ------------------------------------------------------------------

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
          && !WildcardBindingUniverse.jarReadable(entry)) {
        return false;
      }
    }
    return true;
  }

  private WildcardBindingResolution() {}
}
