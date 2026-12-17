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
 *     single-static-TYPE import of the name (a static FIELD import
 *     never shadows a type; an unresolvable import kind abstains) ⇒
 *     NOT_WILDCARD_BOUND otherwise;</li>
 * <li>rung 2b — an in-scope TYPE PARAMETER named like the annotation
 *     (the owner chain, or the method's own clause for method-block
 *     occurrences — javac-probed, PROBE-M) ⇒ UNPROVABLE (marker),
 *     never a member shadow. The clause parses through the shared
 *     {@link JavacTypeParameterClause} (declarator-anchored, balanced,
 *     fail-closed) — LAZILY, only after rung 1 confirms the
 *     wildcard-bound shape;</li>
 * <li>rung 2 — same-CU top-level namesake / enclosing-chain member
 *     namesake (the #246-B guard, the {@code headerScoped} scope) ⇒
 *     SHADOWED;</li>
 * <li>rung 3 — a same-package TOP-LEVEL namesake in any file of the
 *     full universe (any declaration position, unique match) ⇒
 *     SHADOWED; duplicates (illegal Java) ⇒ UNPROVABLE; ON AN
 *     UNHEALTHY WALK the unique-match verdict is not provably unique
 *     (a second namesake can hide in a missing root — javac ambiguity)
 *     ⇒ UNPROVABLE (the M-2 widened health gate);</li>
 * <li>rung 4 — the ENCLOSING-CHAIN inherited-member walk (GROUP A):
 *     each level's single-level superclass is resolved over the full
 *     universe and its DIRECT members checked (JLS 8.5/8.2 visibility,
 *     interface members implicitly public). The walk is EXHAUSTIVE —
 *     abstentions are collected and the walk continues; SHADOWED is
 *     returned only on a PROVEN member; a collected abstention with
 *     no proven member ⇒ UNPROVABLE. Scope: at a CLASS-HEADER
 *     occurrence the owner's OWN inherited members are out of scope
 *     (JDK-4901280, the {@code inheritedHeaderScoped} site key); every
 *     enclosing level is in scope at both site forms; METHOD-BLOCK
 *     occurrences see the owner's own inherited members
 *     (the {@code …IncludingSelf} shape);</li>
 * <li>rung 5 — a same-package BINARY shadow on the declared
 *     applicationClasses classpath or a dependency entry ⇒
 *     SHADOWED;</li>
 * <li>rung 6 — a competing on-demand supplier (another on-demand
 *     package — its TYPE prefix's accessible member types consulted
 *     before its package form; a static-import-on-demand — direct and
 *     single-level inherited members, nested base types resolved; or
 *     a second canonical package of the set) — found OR unenumerable
 *     ⇒ UNPROVABLE (javac ambiguity, SPIKE-3; never SHADOWED);</li>
 * <li>rung 6b — an owner chain that cannot be resolved to declared
 *     positions (the anonymous marker, a local-class link) ⇒
 *     UNPROVABLE (defense-in-depth);</li>
 * <li>rung 7 — health gates: a missing declared root, an unparsed
 *     declared file, or an unreadable declared binary input ⇒
 *     UNPROVABLE (gates the proven verdict AND rung 3's
 *     uniqueness-dependent verdict; positive rung-4/5 hits stay
 *     definite — a hit is a hit);</li>
 * <li>rung 8 — PROVEN_CANONICAL.</li>
 * </ol>
 *
 * <p>The full-universe consults (rungs 3-5) live in
 * {@link WildcardBindingUniverse}; rung 6 lives in
 * {@link WildcardBindingSuppliers} (the PMD split). UNPROVABLE is the fail-safe
 * verdict: the caller keeps the pre-#264 behavior. The verdict→behavior
 * mapping is LANE-SPECIFIC at the repository seam (PLAN-264 §2, the
 * round-8 fold): declining a {@code @Query} there MINTS the
 * delegated_implementation fact at DEFINITE, so the lane's abstention
 * is the ADMISSION — SHADOWED declines, PROVEN and UNPROVABLE admit.
 */
final class WildcardBindingResolution {

  /** The ladder's adjudication of one wildcard-bound simple spelling. */
  enum Verdict { PROVEN_CANONICAL, SHADOWED, UNPROVABLE, NOT_WILDCARD_BOUND }

  /**
   * One occurrence site's inputs (the PMD parameter-list fold): the
   * scanner, the file, the owner, the raw block, rung 2's legacy scope
   * (the veto keeps {@code false} per the #243 boundary ruling), rung
   * 4's occurrence-site key (JDK-4901280), and the occurrence's
   * MethodInfo (nullable for class-header sites — the type-parameter
   * clause parses lazily after rung 1 passes).
   */
  record Site(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String owner,
      String rawBlock,
      boolean headerScoped,
      boolean inheritedHeaderScoped,
      SourceMetadataScannerState.MethodInfo method) {}

  /**
   * Adjudicates the wildcard binding of {@code simpleName} at one
   * occurrence site (see {@link Site} for the scope keys).
   */
  static Verdict adjudicate(
      Site site, String simpleName, Set<String> canonical) {
    // R7-9 (the round-7 GROUP N fold): the entry gate's UNKNOWN
    // abstention is COLLECTED and POISONS every definite exit — a
    // SHADOWED or PROVEN over a possibly-error-typed site (the import
    // line errored; the recovered binding is unverifiable, the P15a
    // receipt) degrades to UNPROVABLE. CR-…148's no-false-DEFINITE
    // protection stands; the route lane renders both identically.
    // R7-16 (round-9 fold): the binary-lookup failure slot is
    // per-adjudication — every entry resets it, only a rung-5
    // UNREADABLE consult sets it, and the marker evidence of exactly
    // the affected site reads it (the GROUP D fact-level ruling).
    site.scanner().lastBinaryLookupFailure = null;
    boolean[] entryAbstained = {false};
    Verdict verdict = adjudicateRaw(site, simpleName, canonical, entryAbstained);
    if (entryAbstained[0]
        && (verdict == Verdict.SHADOWED || verdict == Verdict.PROVEN_CANONICAL)) {
      return Verdict.UNPROVABLE;
    }
    return verdict;
  }

  private static Verdict adjudicateRaw(
      Site site, String simpleName, Set<String> canonical, boolean[] entryAbstained) {
    SourceMetadataScanner scanner = site.scanner();
    SourceMetadataScannerState.SourceFile file = site.file();
    String owner = site.owner();
    String rawBlock = site.rawBlock();
    boolean headerScoped = site.headerScoped();
    SourceMetadataScannerState.MethodInfo method = site.method();
    // Rung 1 — the entry gate (tri-state: NOT_WILDCARD_BOUND, the
    // static-import abstention, or null to continue).
    Verdict entry = entryGate(scanner, file, rawBlock, simpleName, canonical, entryAbstained);
    if (entry != null) {
      return entry;
    }
    // Rung 2b — type parameters (before rung 2: a co-presence is
    // error-typed, never a member shadow — javac-probed, P1/P2/P5).
    // The ABSTENTION (an unestablishable clause — e.g. a no-argument
    // method's anchor, CR-…125's own "return null when the header
    // cannot be established") is COLLECTED, not returned: a definite
    // shadow at any later rung still wins (the plan's
    // definite-beats-abstention rule); the flag degrades only the
    // final PROVEN.
    // A NAMESAKE is definite (error-typed — javac-probed P1/P2/P5:
    // the type parameter shadows the member; the site never binds) and
    // returns UNPROVABLE immediately; only the ABSTENTION is collected
    // (a definite shadow at a later rung still wins; the flag degrades
    // only the final PROVEN).
    TypeParameterState typeParameter =
        typeParameterState(scanner, file, owner, simpleName, method);
    if (typeParameter == TypeParameterState.NAMESAKE) {
      return Verdict.UNPROVABLE;
    }
    boolean typeParameterAbstained = typeParameter == TypeParameterState.ABSTAIN;
    // Rung 2 — the in-file namesakes (the #246-B guard, scope-aware).
    if (inFileNamesake(file, owner, rawBlock, simpleName, headerScoped)) {
      return Verdict.SHADOWED;
    }
    // Rung 3 — a cross-file same-package TOP-LEVEL namesake over the
    // full universe (unique ⇒ shadow; duplicates ⇒ abstain; on an
    // unhealthy walk the unique-match verdict degrades — the M-2 gate).
    Verdict samePackage = samePackageAdjudication(scanner, file, simpleName, canonical);
    if (samePackage != Verdict.PROVEN_CANONICAL) {
      return samePackage;
    }
    // Rungs 4/4b — the enclosing-chain inherited-member walk.
    Verdict inherited = WildcardBindingUniverse
        .inheritedMemberAdjudication(scanner, file, owner, simpleName,
            site.inheritedHeaderScoped());
    if (inherited != Verdict.PROVEN_CANONICAL) {
      return inherited;
    }
    // Rung 5 — the same-package BINARY shadow, tri-state (R7-16): a
    // FOUND entry shadows; an UNREADABLE entry (deep-unreadability the
    // root-only health gate cannot see) degrades — never a PROVEN over
    // an unreadable shadow consult. R10-3: the FQN is entry-independent
    // (derived from the occurrence's own package) — a FOUND entry that
    // IS the canonical classfile is not a shadow (the P16 discipline,
    // binary arm); with identity established the canonical cannot hide
    // behind UNREADABLE either (only the canonical FQN can occupy the
    // same-package slot), so the degradation is kept for the
    // non-canonical residue and the fact-level reason.
    WildcardBindingResolution.Verdict binary =
        WildcardBindingUniverse.binaryUniverseVerdict(scanner, file, simpleName);
    if (binary == Verdict.UNPROVABLE) {
      return binary;
    }
    boolean canonicalBinaryShadow = binary == Verdict.SHADOWED;
    if (canonicalBinaryShadow) {
      String binaryFqn = (file.packageName().isBlank()
          ? "" : file.packageName() + ".") + simpleName;
      // R11-2: the canonical's OWN classfile is not a shadow (P16) —
      // but the ladder CONTINUES through the remaining rungs (the
      // competing suppliers, the health gates, the 2b flag); only the
      // shadow answer is suppressed, never the gates.
      canonicalBinaryShadow = !canonical.contains(binaryFqn);
    }
    if (canonicalBinaryShadow) {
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
    // Rung 8 — proven (rung 7's health gates ran inside rungs 3's
    // degradation; a fully clear walk with an unhealthy gate cannot
    // reach PROVEN — the final gate below). The 2b abstention flag
    // degrades the final PROVEN — an unestablishable clause scope
    // can never prove the binding.
    if (!declaredUniverseHealthy(scanner) || typeParameterAbstained) {
      return Verdict.UNPROVABLE;
    }
    return Verdict.PROVEN_CANONICAL;
  }

  /**
   * Rung 1: NULL when the spelling is genuinely wildcard-bound (the
   * ladder continues); NOT_WILDCARD_BOUND when provably not; UNPROVABLE
   * for the static-import ABSTENTION (CR-…148: a single-static-TYPE
   * import of the name shadows the type — NOT wildcard-bound; a static
   * import whose member KIND cannot be resolved — field, nonexistent,
   * or binary-unenumerable — abstains, because the repository lane's
   * decline would MINT a DEFINITE fact).
   */
  private static Verdict entryGate(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String rawBlock,
      String simpleName,
      Set<String> canonical,
      boolean[] entryAbstained) {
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
    // The kind-aware single-static-import consult (CR-…163 masks
    // comments and literals; CR-…148's kind-unknown abstention).
    for (String prefix : singleStaticImportPrefixes(file, simpleName)) {
      WildcardBindingSuppliers.StaticImportKind kind =
          WildcardBindingSuppliers.singleStaticImportKind(scanner, file, prefix,
              simpleName);
      if (kind == WildcardBindingSuppliers.StaticImportKind.TYPE) {
        return Verdict.NOT_WILDCARD_BOUND;
      }
      if (kind == WildcardBindingSuppliers.StaticImportKind.UNKNOWN) {
        // R7-9: the abstention is COLLECTED — the rungs continue for
        // the abstention's precision, the poison wrapper degrades any
        // definite answer (never a mint over an UNKNOWN site).
        entryAbstained[0] = true;
      }
    }
    return null;
  }

  /**
   * The prefixes of the single-static imports naming {@code simpleName}
   * (`import static P.N;` with N == simpleName), read from the
   * COMMENT-STRIPPED, LITERAL-MASKED source (CR-…163 — import-like
   * text inside comments and literals is ignored).
   */
  static List<String> singleStaticImportPrefixes(
      SourceMetadataScannerState.SourceFile file, String simpleName) {
    String masked =
        SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
    List<String> result = new ArrayList<>();
    // R4-11/fold-6: Java identifier classes in every qualified segment
    // (`import static other.$Holder.Query;` is legal — P5).
    // R7-1: whitespace is legal around every dot (JLS 3.5/7.5); the
    // captured prefix is whitespace-stripped.
    Matcher matcher = Pattern
        .compile("(?m)\\bimport\\s+static\\s+"
            + "([\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*(?:\\s*\\.\\s*[\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*)*)\\s*;")
        .matcher(masked);
    while (matcher.find()) {
      String imported = matcher.group(1).replaceAll("\\s+", "");
      int dot = imported.lastIndexOf('.');
      if (dot < 0) {
        // R18-5: a MALFORMED single-static import (`import static
        // Query;` — a one-segment name, non-compilable) carries no
        // prefix: the ABSTENTION marker (never a substring(0,-1)
        // throw, never a silent skip that treats the binding as
        // unshadowed). The empty prefix makes the entry gate's kind
        // consult abstain (the unresolvable-prefix shape).
        result.add("");
        continue;
      }
      if (imported.substring(dot + 1).equals(simpleName)) {
        result.add(imported.substring(0, dot));
      }
    }
    return result;
  }

  // ------------------------------------------------------------------
  // The widened occurrence scan (the FES/veto opt-in, PLAN-264 §2).
  // ------------------------------------------------------------------

  /**
   * The canonical occurrences with the wildcard-bound simple spelling
   * ADMITTED when the ladder proves the binding (PROVEN only —
   * SHADOWED and UNPROVABLE keep the strict decline; the fail-safe
   * direction for the fact-minting lanes).
   */
  /**
   * One widened-occurrence query (the Site parameter-list precedent).
   * {@code containerCanonicalNames} carries the repeatable containers'
   * FQNs beside their simple names (the round-7 GROUP L identity
   * check); {@code parameterMode} selects the parameter-applied rule
   * (GROUP K) over the declaration walk.
   */
  record OccurrenceQuery(
      String owner,
      String block,
      String simpleName,
      Set<String> canonical,
      boolean headerScoped,
      SourceMetadataScannerState.MethodInfo method,
      Set<String> containerNames,
      Set<String> containerCanonicalNames,
      boolean parameterMode) {}

  static List<SourceMetadataScannerState.AnnotationOccurrence>
      canonicalOccurrencesResolved(
          SourceMetadataScanner scanner,
          SourceMetadataScannerState.SourceFile file,
          OccurrenceQuery query) {
    List<SourceMetadataScannerState.AnnotationOccurrence> strict =
        SourceMetadataScanner.canonicalAnnotationOccurrences(
            file, query.owner(), query.block(), query.simpleName(),
            query.canonical(), query.headerScoped());
    boolean canonicalSimple = strict.stream().anyMatch(occurrence ->
        SourceMetadataScanner.annotationType(occurrence.source())
            .equals(query.simpleName()));
    if (canonicalSimple
        || adjudicate(new Site(scanner, file, query.owner(), query.block(),
               query.headerScoped(), query.headerScoped(), query.method()),
               query.simpleName(), query.canonical())
            != Verdict.PROVEN_CANONICAL) {
      return strict;
    }
    return SourceMetadataScanner.annotationOccurrences(
            query.block(), query.simpleName())
        .stream()
        .filter(occurrence -> {
          String type = SourceMetadataScanner.annotationType(occurrence.source());
          if (query.canonical().contains(type)) {
            return true;
          }
          if (!type.equals(query.simpleName())) {
            return false;
          }
          // R4-1 (GROUP A): the APPLIED-POSITION selection — a value
          // nested inside another annotation's arguments is not an
          // application; the repeatable-container carve-out admits
          // the container's contained annotations (@KafkaListeners).
          return appliedForQuery(query, occurrence)
              || qualifiedOrProvenContainer(scanner, file, query, occurrence);
        })
        .toList();
  }

  /** The mode-selected applied-position check: parameter or declaration. */
  private static boolean appliedForQuery(
      OccurrenceQuery query,
      SourceMetadataScannerState.AnnotationOccurrence occurrence) {
    return query.parameterMode()
        ? SourceMetadataScannerTextLayer09.appliedToParameter(
            query.block(), occurrence)
        : SourceMetadataScannerTextLayer09.appliedToEnd(
            query.block(), occurrence);
  }

  /** The IMMEDIATELY enclosing container-set occurrence (greatest start), or null. */
  private static SourceMetadataScannerState.AnnotationOccurrence innermostEnclosingContainer(
      OccurrenceQuery query,
      SourceMetadataScannerState.AnnotationOccurrence occurrence) {
    SourceMetadataScannerState.AnnotationOccurrence innermost = null;
    for (String containerName : query.containerNames()) {
      for (SourceMetadataScannerState.AnnotationOccurrence container
          : SourceMetadataScanner.annotationOccurrences(query.block(), containerName)) {
        if (container.start() < occurrence.start()
            && occurrence.end() <= container.end()
            && (innermost == null || container.start() > innermost.start())) {
          innermost = container;
        }
      }
    }
    return innermost;
  }

  /**
   * R10-4: the STRICT identity — an explicitly imported canonical
   * container qualifies before the wildcard proof; a non-canonical
   * same-simple-name import does NOT (the ladder's SHADOWED handles
   * it). The import must name the canonical FQN exactly.
   */
  private static boolean explicitlyImportedCanonicalContainer(
      OccurrenceQuery query,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.AnnotationOccurrence container) {
    String containerSimple = query.containerNames().iterator().next();
    for (String imported : SourceMetadataScanner.importedTypes(containerSimple, file)) {
      if (query.containerCanonicalNames().contains(imported)
          && container.source().startsWith("@" + imported)) {
        return true;
      }
    }
    return false;
  }

  /**
   * The repeatable-container carve-out with IDENTITY (the round-7
   * GROUP L fix): the IMMEDIATELY enclosing container-set occurrence
   * must itself be applied AND either canonically spelled (its source
   * carries the container FQN) or its own wildcard binding PROVEN by
   * the ladder — a user-defined same-named container qualifies
   * nothing. Bounded: adjudicate never re-enters this filter.
   */
  private static boolean qualifiedOrProvenContainer(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      OccurrenceQuery query,
      SourceMetadataScannerState.AnnotationOccurrence occurrence) {
    if (query.containerNames().isEmpty() || occurrence.start() < 0) {
      return false;
    }
    SourceMetadataScannerState.AnnotationOccurrence innermost =
        innermostEnclosingContainer(query, occurrence);
    if (innermost == null || !appliedForQuery(query, innermost)) {
      return false;
    }
    String source = innermost.source();
    String selectedType = SourceMetadataScanner.annotationType(source);
    // R18-6: the SELECTED container's EXACT identity decides in every
    // branch — (a) the annotation type IS a canonical FQN; (b) the
    // simple name with a single-type import of a canonical FQN of that
    // simple name; (c) the simple name with a PROVEN wildcard binding.
    // Prefix matching and simple-name FQN membership are GONE (a
    // same-package user `@KafkaListeners` or an `@KafkaListenersExtra.
    // KafkaListeners` prefix never qualifies).
    for (String canonicalContainer : query.containerCanonicalNames()) {
      if (selectedType.equals(canonicalContainer)) {
        return true;
      }
    }
    String containerSimple = query.containerNames().iterator().next();
    if (selectedType.equals(containerSimple)) {
      if (explicitlyImportedCanonicalContainer(query, file, innermost)) {
        return true;
      }
      return adjudicate(
          new Site(scanner, file, query.owner(), query.block(),
              query.headerScoped(), query.headerScoped(), query.method()),
          containerSimple, query.containerCanonicalNames())
          == Verdict.PROVEN_CANONICAL;
    }
    return false;
  }

  /**
   * R18-6/(b): the simple-spelled SELECTED container with an explicit
   * import of the exact canonical FQN of that simple name.
   */
  private static boolean explicitlyImportedCanonicalContainer(
      OccurrenceQuery query,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.AnnotationOccurrence container) {
    String containerSimple = query.containerNames().iterator().next();
    if (!SourceMetadataScanner.annotationType(container.source())
        .equals(containerSimple)) {
      return false;
    }
    for (String imported : SourceMetadataScanner.importedTypes(containerSimple, file)) {
      if (query.containerCanonicalNames().contains(imported)) {
        return true;
      }
    }
    return false;
  }

  /**
   * R18-6/(c): unused stub removed — the wildcard proof reads the
   * SELECTED container's type directly in the caller.
   */
  private static boolean unusedContainerStub() {
    return false;
  }

  /** placeholder to keep the old code shape during the splice
    return adjudicate(
        new Site(scanner, file, query.owner(), query.block(),
            query.headerScoped(), query.headerScoped(), query.method()),
        query.containerNames().iterator().next(),
        query.containerCanonicalNames()) == Verdict.PROVEN_CANONICAL;
  }

  // ------------------------------------------------------------------
  // Rung 2b — the type-parameter namesake (the shared clause parser).
  // ------------------------------------------------------------------

  /**
   * TRUE when an in-scope type parameter carries the name, OR the
   * clause scope cannot be established (the ABSTENTION — an
   * unparseable or unanchorable clause can never prove the binding;
   * REVIEW_264 MAJOR-1 + CR-…125). The caller COLLECTS the flag: a
   * definite shadow at a later rung still wins, the flag degrades
   * only the final PROVEN. The METHOD'S own clause parses LAZILY
   * through {@link JavacTypeParameterClause} (declarator-anchored
   * with the method's own name verified — an overload's clause can
   * never apply; balanced; fail-closed). A no-argument method's
   * parameter-content anchor is unestablishable ⇒ the flag. The
   * OWNER CHAIN's class clauses parse through {@code typeClauseNames}.
   */
  private static TypeParameterState typeParameterState(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String owner,
      String simpleName,
      SourceMetadataScannerState.MethodInfo method) {
    // R2-2: abstentions are COLLECTED across the method clause AND every
    // owner level (a definite NAMESAKE at any scope wins immediately —
    // javac error-typed; the collected abstention degrades only when no
    // scope proves the name, never letting a later rung-3 SHADOWED mint
    // the repository lane's DEFINITE fact over an error-typed site).
    boolean abstained = false;
    if (method != null) {
      // A no-argument method's extraction carries EMPTY parameter text —
      // the standard parameter-list anchor is unestablishable, so the
      // parser's DEDICATED no-arg entry locates the declarator through
      // the name-verified "()" token (the fresh-eyes MAJOR-1 fix; the
      // former "(" substitution could never satisfy methodNameStart's
      // preceding-paren check, abstaining every no-arg site). An
      // unestablishable boundary abstains, fail closed.
      String methodMasked =
          SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
      // R7-7: whitespace-only parameter text (`findAll( )`) is the
      // no-argument shape — the dedicated anchor, never the ordinary
      // parser (whose parameter-list anchor would bind inside a
      // leading annotation's qualified name).
      JavacTypeParameterClause clause =
          method.parameters() == null || method.parameters().isBlank()
              ? JavacTypeParameterClause.parseNoArgument(methodMasked, method, method.name())
              : JavacTypeParameterClause.parse(methodMasked, method, method.name());
      if (clause.names().contains(simpleName)) {
        return TypeParameterState.NAMESAKE;
      }
      abstained = clause.abstain();
    }
    if (owner == null || owner.isBlank()) {
      return abstained ? TypeParameterState.ABSTAIN : TypeParameterState.CLEAR;
    }
    return ownerChainState(scanner, file, owner, simpleName, abstained);
  }

  /**
   * The owner-chain arm of rung 2b (extracted for the cognitive
   * threshold — behavior identical): each `$`-level's class clause is
   * parsed through the shared balanced parser; an unparseable level
   * COLLECTS the abstention and the walk continues (an outer level's
   * definite namesake still wins); a namesake at any level returns
   * NAMESAKE immediately.
   */
  private static TypeParameterState ownerChainState(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String owner,
      String simpleName,
      boolean abstained) {
    // GROUP F: the levels come from DECLARATION CONTAINMENT (the
    // round-4 fix — a `$`-name split borrowed a same-CU sibling's
    // clauses for a top-level type literally named `Usage$Nested`).
    // A local-class level COLLECTS the abstention and the walk
    // continues (an outer level's definite namesake still wins).
    List<SourceMetadataScannerState.TypeInfo> chain =
        WildcardBindingUniverse.declarationChain(scanner, file, owner);
    if (chain == null) {
      return TypeParameterState.ABSTAIN;
    }
    String masked =
        SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
    for (SourceMetadataScannerState.TypeInfo levelType : chain) {
      if (SourceMetadataScannerTextLayer13.isLocalType(file, levelType)) {
        abstained = true;
        continue;
      }
      java.util.Set<String> names = classTypeParameterNames(file, masked,
          scanner.typeContaining(file, levelType.start()));
      if (names == null) {
        abstained = true;
      } else if (names.contains(simpleName)) {
        return TypeParameterState.NAMESAKE;
      }
    }
    return abstained ? TypeParameterState.ABSTAIN : TypeParameterState.CLEAR;
  }

  /** The rung-2b tri-state: a definite namesake, a collected abstention, or clear. */
  private enum TypeParameterState { NAMESAKE, ABSTAIN, CLEAR }

  /**
   * The level's class-clause names via the shared balanced parser, or
   * NULL when the clause cannot be parsed (the abstention). A level
   * whose declaration is not found in the file yields an empty set —
   * no namesake, no abstention — the defense-in-depth branch that the
   * containment walks (GROUP F) make unreachable for declared owners
   * (the row-24 disposition, RESOLUTION-264).
   */
  private static java.util.Set<String> classTypeParameterNames(
      SourceMetadataScannerState.SourceFile file,
      String masked,
      String level) {
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (SourceMetadataScanner.typeContaining(file, type.start()).equals(level)) {
        return JavacTypeParameterClause.typeClauseNames(masked, type);
      }
    }
    return java.util.Set.of();
  }

  // ------------------------------------------------------------------
  // Rung 2 helper — the same-CU top-level namesake.
  // ------------------------------------------------------------------

  /**
   * Rung 2: TRUE when an in-file namesake shadows the wildcard — a
   * same-CU TOP-LEVEL type, or an enclosing-chain MEMBER namesake
   * (the #246-B guard, the legacy {@code headerScoped} scope;
   * JDK-4901280 at headers).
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
  // Rung 3 — with the M-2 widened health gate.
  // ------------------------------------------------------------------

  /**
   * Rung 3: SHADOWED on a unique cross-file same-package TOP-LEVEL
   * namesake over the full universe; UNPROVABLE on duplicates (illegal
   * Java) AND on a unique match over an UNHEALTHY walk (the
   * unique-match verdict is not provably unique — a second namesake
   * can hide in a missing root; the M-2 widened gate);
   * PROVEN_CANONICAL when none.
   */
  private static Verdict samePackageAdjudication(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName,
      Set<String> canonical) {
    // R10-3 (the P16 receipt): a same-package top-level namesake that
    // IS the canonical annotation is NOT a shadow — a resource declared
    // IN jakarta.ws.rs binds the canonical @Path (reflection-proven).
    // The comparison carries $/dot tolerance (the declaredNameOf
    // precedent); a different-FQN namesake stays a shadow.
    List<String> namesakes = WildcardBindingUniverse
        .samePackageTopLevelNamesakes(scanner, file, simpleName);
    // R11-2: DUPLICATES are counted BEFORE the identity filter — two
    // declarations of the canonical itself are still illegal Java and
    // abstain, never a proven uniqueness over a filtered set.
    if (namesakes.size() > 1) {
      return Verdict.UNPROVABLE;
    }
    List<String> nonCanonical = new ArrayList<>();
    for (String namesake : namesakes) {
      String dotted = namesake.replace('$', '.');
      if (canonical.stream().noneMatch(fqn -> fqn.equals(dotted))) {
        nonCanonical.add(namesake);
      }
    }
    if (nonCanonical.size() == 1) {
      return declaredUniverseHealthy(scanner)
          ? Verdict.SHADOWED : Verdict.UNPROVABLE;
    }
    return Verdict.PROVEN_CANONICAL;
  }

  // ------------------------------------------------------------------
  // Rung 6b — the unresolvable owner chain.
  // ------------------------------------------------------------------

  /**
   * Rung 6b: the anonymous markers only (GROUP F: the `$digit` name
   * regex is GONE — a `$digit` segment can only be a DECLARED name;
   * the local-class defense is the declaration-based
   * {@code isLocalType} check inside the containment walks).
   */
  private static boolean unresolvableOwner(String owner) {
    return owner != null
        && (SourceMetadataScanner.isAnonymousOwner(owner)
            || owner.contains("$" + SourceMetadataScanner.ANONYMOUS_OWNER));
  }

  // ------------------------------------------------------------------
  // Rung 7 — the health gates.
  // ------------------------------------------------------------------

  /**
   * True when the declared universe is complete enough to prove
   * absence: no missing declared root, no unparsed declared file, and
   * every DECLARED binary input readable and enumerable (an
   * existing-but-unreadable directory or jar fails closed — the
   * CR-…197 fix; an ABSENT input is declared-absent, §1a).
   */
  static boolean declaredUniverseHealthy(SourceMetadataScanner scanner) {
    AdvisoryDeclaredRootWalk walk = scanner.declaredRootWalk();
    if (!walk.missingDeclaredRoots().isEmpty()
        || !walk.unparsedDeclaredFiles().isEmpty()) {
      return false;
    }
    AnalysisContext context = scanner.context;
    if (context.applicationClasses() != null) {
      Path classes = context.applicationClasses();
      if (!WildcardBindingUniverse.binaryEntryEnumerable(classes)) {
        return false;
      }
    }
    for (Path entry : context.dependencyClasspath()) {
      if (Files.exists(entry)
          && !WildcardBindingUniverse.binaryEntryEnumerable(entry)) {
        return false;
      }
    }
    return true;
  }

  private WildcardBindingResolution() {}
}
