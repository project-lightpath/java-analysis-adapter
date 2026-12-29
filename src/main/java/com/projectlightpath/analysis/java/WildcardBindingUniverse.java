package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * the issue — the T-2/T-3 tiers of the from-scratch
 * decomposition (the plan/the plan): the BINARY UNIVERSE — the rung-5
 * same-package binary shadow consult — and, since T-3, the rung-3
 * cross-file same-package SOURCE namesake adjudication, both over the
 * DECLARED universe (applicationClasses plus the declared
 * dependency-classpath entries; a missing entry is declared-absent —
 * enumerable, §1a — and the entries are read AS DECLARED:
 * wildcard-expanded archives are the sootup lane's resolution,
 * registered on the parent residual register). The TRI-STATE
 * lookup machinery lives in {@link WildcardBinaryLookup} (the PMD
 * GodClass split; behavior identical).
 *
 * <p>The single-pass merged verdict (R18-11 — the double-read race
 * discipline): ONE pass reads every entry's state ONCE; any entry
 * FOUND ⇒ SHADOWED (definite beats abstention — a classfile
 * appearing between two reads can no longer flip the verdict,
 * returning immediately before any later entry is probed); no FOUND
 * and any UNREADABLE ⇒ UNPROVABLE with the
 * {@code unreadable_binary_lookup:<relative>} reason riding the
 * fact-level slot (GROUP O / R7-16 — never a PROVEN over an
 * unreadable shadow consult); all ABSENT ⇒ the lookup continues up
 * the ladder (at T-2 that is the abstention guard; the all-ABSENT
 * PROVEN exit is T-6's rung-8 baseline).
 *
 * <p>The HEALTH GATE (GROUP D / CR-…954 — the M-2 rule every later
 * definite-emitting rung consults): the root-level reasons are
 * FACT-LEVEL, never a scan-global diagnostic (a scan-global entry
 * would block DEFINITE promotion for the WHOLE scan via
 * {@code isUnique}, and a missing out-of-scope root is common in
 * production-only checkouts — the blast-radius rule). The
 * reasons merge into the abstaining marker's diagnostics at the
 * {@link WildcardBindingResolution#adjudicate} wrapper; POSITIVE
 * rung-5 hits never degrade — a hit is a hit.
 *
 * <p>SIBLING DIVERGENCE,
 * the legacy {@code SourceMetadataScannerConfigurationLayer.dependencyContains}
 * (the repository lane, T-8's migration surface) answers the same
 * question extension-based (.jar only) and fail-open (missing and
 * unreadable both read as absent) — the two lookups disagree for a
 * .zip dependency and an unreadable jar; the unification is
 * registered on the parent residual register beside the legacy
 * unreadable-as-absent manifestation.
 */
final class WildcardBindingUniverse {

  /**
   * Rung 3 ( T-3 of the decomposition): the cross-file
   * same-package SOURCE namesake adjudication over the DECLARED
   * universe (the {@link AdvisoryDeclaredRootWalk} superset of the
   * selected fragment — a declared but unselected root's namesake
   * shadows too, the walk being the model of javac's universe).
   * Returns SHADOWED (a unique NON-canonical namesake on a healthy
   * walk — JLS 6.4.1: a same-package type in another compilation
   * unit beats the on-demand import; definite, unmarked), UNPROVABLE
   * (duplicates — the R11-2 count discipline; or the M-2 health
   * degrade), or NULL to continue up the ladder (no namesake, or the
   * unique namesake IS the canonical — the P16 identity rule).
   *
   * <p>The R11-2 order (uniqueness is a COUNT, never a first-match):
   * duplicates are counted FIRST, over ALL namesakes, canonical ones
   * included — two declarations of the CANONICAL itself are illegal
   * Java and abstain before the identity filter can let them reach a
   * definite verdict; the abstention also returns BEFORE rung 5 (no
   * binary consult runs — the site is error-typed). No reason is
   * appended: a shape abstention under a healthy universe is not a
   * gap (the T-1 discipline), and the degrade's health reasons ride
   * the abstaining marker through the T-2 wrapper merge.
   *
   * <p>The P16 identity rule (R10-3, javac-probed): a same-package
   * top-level namesake whose resolved FQN IS a canonical FQN is NOT
   * a shadow — a resource declared in the canonical package binds
   * the canonical annotation; the ladder CONTINUES (only the shadow
   * answer is suppressed, never the gates), so a later POSITIVE
   * binary hit stays definite on an unhealthy walk ("a hit is a
   * hit", GROUP D).
   *
   * <p>The M-2 health consult (GROUP D / CR-…954 — the FIRST
   * production consumer of {@link #declaredUniverseHealthy}): a
   * unique non-canonical namesake's SHADOWED is
   * uniqueness-dependent — a walk that cannot prove uniqueness (a
   * missing declared root can hide a second namesake; javac would be
   * ambiguous, the duplicates-abstain verdict) degrades to
   * UNPROVABLE.
   */
  static WildcardBindingResolution.Verdict samePackageAdjudication(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName,
      Set<String> canonicalFqns) {
    List<String> namesakes =
        samePackageTopLevelNamesakes(scanner, file, simpleName);
    // R11-2: the count FIRST, canonical duplicates included.
    if (namesakes.size() > 1) {
      return WildcardBindingResolution.Verdict.UNPROVABLE;
    }
    if (namesakes.size() == 1) {
      // P16: the canonical's own declaration is not a shadow — the
      // compare is VERBATIM (the earlier review on PR: a literal
      // `$` in the namesake's package or the implicit-class `$`-join
      // residual is never equal to a dotted canonical, and converting
      // it would treat a separate jakarta$ws.rs.Path as the canonical
      // jakarta.ws.rs.Path; the declaredNameOf precedent converts
      // NESTING $-joins, a shape rung 3's isNested filter excludes).
      String resolved = namesakes.get(0);
      if (canonicalFqns.stream().noneMatch(fqn -> fqn.equals(resolved))) {
        // M-2: the uniqueness-dependent shadow consults the gate.
        return declaredUniverseHealthy(scanner)
            ? WildcardBindingResolution.Verdict.SHADOWED
            : WildcardBindingResolution.Verdict.UNPROVABLE;
      }
    }
    return null;
  }

  /**
   * Every TOP-LEVEL type of {@code simpleName} declared in the
   * occurrence's own package across the declared universe, EXCLUDING
   * the occurrence's own compilation unit (real-path identity,
   * matching the walk's own dedup function so an aliasing declared
   * root cannot double-count the site's own CU — defense-in-depth:
   * rung 2 answers a same-CU namesake first). Nested and method-local
   * declarations are never in scope by simple name from another CU
   * (JLS 6.5) and are filtered positionally. Each match renders the
   * resolved FQN ({@code typeContaining} — for a top-level
   * declaration, its package-qualified own name; a SECONDARY
   * top-level type of a compilation unit is visible here, which the
   * walk's by-type-name key alone would miss).
   */
  static List<String> samePackageTopLevelNamesakes(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName) {
    List<String> matches = new ArrayList<>();
    for (DeclarationMatch match
        : samePackageTopLevelDeclarations(scanner, file, simpleName)) {
      matches.add(match.declaredName());
    }
    return matches;
  }

  /**
   * The same-package TOP-LEVEL declarations of {@code simpleName}
   * across the declared universe, EXCLUDING the occurrence's own
   * file (real-path identity — an aliased declared root cannot
   * double-count) and every non-top-level shape: positionally
   * nested declarations, method-local classes (
   * receipt), and compact-file members of the implicit class (the
   * the) alike. One shared scan for the rung's 7.6
   * namesake guard and the same-package resolution (the CPD-forced
   * extraction of the two identical loops).
   */
  static List<DeclarationMatch> samePackageTopLevelDeclarations(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName) {
    List<DeclarationMatch> matches = new ArrayList<>();
    for (SourceMetadataScannerState.SourceFile candidate
        : walkedSources(scanner)) {
      if (samePhysicalFile(candidate, file)
          || !candidate.packageName().equals(file.packageName())
          || isCompactUnit(scanner, candidate)) {
        continue;
      }
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(candidate)) {
        if (simpleName.equals(type.name()) && !isNested(candidate, type)
            && !SourceMetadataScannerTextLayer13.isLocalType(candidate,
                type)) {
          matches.add(new DeclarationMatch(candidate,
              SourceMetadataScanner.typeContaining(candidate,
                  type.start()), type.start()));
        }
      }
    }
    return matches;
  }

  /** One same-package top-level declaration hit. */
  record DeclarationMatch(
      SourceMetadataScannerState.SourceFile file,
      String declaredName,
      int declarationStart) {}

  /**
   * The flattened declared-universe sources (the walk's every
   * declared root of any scope, admitted or not, deduped by real
   * path by the walk itself; memoized with it).
   */
  static List<SourceMetadataScannerState.SourceFile> walkedSources(
      SourceMetadataScanner scanner) {
    List<SourceMetadataScannerState.SourceFile> result = new ArrayList<>();
    for (List<AdvisoryDeclaredRootWalk.WalkedFile> files
        : scanner.declaredRootWalk().walked().values()) {
      for (AdvisoryDeclaredRootWalk.WalkedFile walked : files) {
        result.add(walked.source());
      }
    }
    return result;
  }

  /**
   * Positional nesting (the discipline, never a {@code $}-name
   * prefix): a declaration strictly inside another declared type's
   * span is nested — a member type of a sibling top-level type, and
   * a method-local type inside any top-level type, alike.
   */
  static boolean isNested(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo type) {
    return SourceMetadataScanner.typeDeclarations(file).stream()
        .anyMatch(outer ->
            outer.start() < type.start() && type.start() < outer.end());
  }

  /**
   * Real-path file identity (the walk's own {@code realIdentity}
   * shape): the same physical file under two spellings is one file.
   * Package-private (the CR2 round): the WBS superclass-edge
   * declaration-scope arm reuses it — visibility-only, the
   * :4914-:4918 precedent.
   */
  static boolean samePhysicalFile(
      SourceMetadataScannerState.SourceFile first,
      SourceMetadataScannerState.SourceFile second) {
    return first == second
        || realIdentity(first.path()).equals(realIdentity(second.path()));
  }

  private static java.nio.file.Path realIdentity(java.nio.file.Path path) {
    try {
      return path.toRealPath();
    } catch (java.io.IOException error) {
      return path.toAbsolutePath().normalize();
    }
  }

  /**
   * The rung-5 single-pass merged consult (R18-11): SHADOWED when any
   * declared entry holds the same-package classfile (the relative
   * path is derived from the OCCURRENCE'S OWN package — R10-3, never
   * the entry's shape); UNPROVABLE with the
   * {@code unreadable_binary_lookup:<relative>} reason appended
   * ONCE per pass (deduplicated — the reason set is kind:detail,
   * the T-1 discipline) when no entry is FOUND and any lookup
   * FAILED; NULL when every lookup is a confirmed ABSENCE (the
   * ladder continues — at T-2, to the abstention guard).
   *
   * <p>R10-3 / the P16 binary arm: a FOUND entry that IS the
   * canonical's own classfile (the canonical FQN is the only name
   * that can occupy the same-package slot) is NOT a shadow — it is
   * treated as ABSENT for the scan and the pass CONTINUES, so a
   * canonical classfile never terminates the scan and never
   * suppresses a later entry's {@code unreadable_binary_lookup}
   * reason (the earlier review on PR: the incomplete-scan
   * visibility law — the verdict fails closed either way, but the
   * reason identifying the unreadable input must ride the marker).
   *
   * <p>The reason is NOT appended on a non-canonical FOUND answer —
   * a positive hit is definite and mints no marker (GROUP D: a hit
   * is a hit).
   */
  static WildcardBindingResolution.Verdict binaryShadowVerdict(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String simpleName,
      Set<String> canonicalFqns,
      List<String> reasons) {
    String relative = relativeClassfilePath(file, simpleName);
    String binaryFqn = (file.packageName().isBlank()
        ? "" : file.packageName() + ".") + simpleName;
    boolean canonicalBinary = canonicalFqns.contains(binaryFqn);
    AnalysisContext context = scanner.context;
    List<java.nio.file.Path> media = new ArrayList<>();
    media.add(context.applicationClasses());
    media.addAll(context.dependencyClasspath());
    boolean anyUnreadable = false;
    for (java.nio.file.Path entry : media) {
      WildcardBinaryLookup.BinaryLookup state =
          WildcardBinaryLookup.binaryEntryState(entry, relative);
      if (state == WildcardBinaryLookup.BinaryLookup.FOUND) {
        if (canonicalBinary) {
          // The canonical's OWN classfile: not a shadow — keep
          // probing the remaining entries (the reason channel).
          continue;
        }
        // Definite beats abstention — return IMMEDIATELY, before any
        // later entry's UNREADABLE is even probed (R18-11).
        return WildcardBindingResolution.Verdict.SHADOWED;
      }
      if (state == WildcardBinaryLookup.BinaryLookup.UNREADABLE) {
        anyUnreadable = true;
      }
    }
    if (anyUnreadable) {
      addDeduplicated(reasons, "unreadable_binary_lookup:" + relative);
      return WildcardBindingResolution.Verdict.UNPROVABLE;
    }
    return null;
  }

  /**
   * The relative classfile spelling for one occurrence site: the
   * site's package with dots as slashes (a literal {@code $} in a
   * package name is preserved verbatim — a directory named
   * {@code a$b} is the package {@code a$b}, never {@code a.b}; a
   * BLANK package yields the bare {@code Name.class}). All
   * arithmetic probed by run (the plan §4 / cell 15).
   */
  private static String relativeClassfilePath(
      SourceMetadataScannerState.SourceFile file, String simpleName) {
    return (file.packageName().isBlank()
        ? "" : file.packageName().replace('.', '/') + "/")
        + simpleName + ".class";
  }

  /**
   * The health-gate REASONS for the universe (CR-…954, the fact-level
   * propagation): the missing declared roots, the unparsed declared
   * files, and the unreadable declared binary inputs — EMPTY when
   * the universe is healthy. The binary reasons are collected
   * INDEPENDENTLY per input (the reference MINOR-4 fold): an
   * unreadable dependency entry reports when applicationClasses is
   * healthy, and vice versa. Every input is probed with NO
   * exists()-precondition (the fresh-eyes MAJOR 2): the
   * enumerability probe alone excludes declared-absent entries
   * (notExists ⇒ enumerable, §1a) and catches BOTH existing-unreadable
   * and UNDETERMINABLE inputs (a looping declared entry — the gate
   * must never claim a universe it cannot see, matching the lookup's
   * UNREADABLE). The {@code <path>} spelling is the input's absolute
   * normalized toString (the accessor's own shape — the pinned
   * deterministic spelling). The rung-5 lookup failure is NOT
   * collected here: it rides the per-adjudication reason slot (the
   * T-1 snapshot discipline — no live-field read). MEMOIZED per
   * scanner (the fresh-eyes MINOR 4): a pure function of
   * immutable per-scan state (the declared inputs plus the memoized
   * declared-root walk), computed once — the per-adjudication ZipFile
   * opens were the doubled scan-time hazard; the rung-5 consult's
   * own per-site opens stay with the R7-2 memoization residual on
   * the parent.
   */
  static List<String> universeHealthReasons(SourceMetadataScanner scanner) {
    List<String> memo = scanner.wildcardUniverseHealthReasonsMemo;
    if (memo != null) {
      return memo;
    }
    List<String> reasons = new ArrayList<>();
    AdvisoryDeclaredRootWalk walk = scanner.declaredRootWalk();
    for (String root : walk.missingDeclaredRoots()) {
      addDeduplicated(reasons, "missing_declared_root:" + root);
    }
    for (String declaredFile : walk.unparsedDeclaredFiles()) {
      addDeduplicated(reasons, "unparsed_declared_file:" + declaredFile);
    }
    AnalysisContext context = scanner.context;
    if (!WildcardBinaryLookup.binaryEntryEnumerable(
            context.applicationClasses())) {
      addDeduplicated(reasons,
          "unreadable_binary_input:" + context.applicationClasses());
    }
    for (java.nio.file.Path entry : context.dependencyClasspath()) {
      if (!WildcardBinaryLookup.binaryEntryEnumerable(entry)) {
        addDeduplicated(reasons, "unreadable_binary_input:" + entry);
      }
    }
    memo = List.copyOf(reasons);
    // Benign race: route scanning is single-threaded per scanner, and
    // the value is a pure function of per-scan immutable state.
    scanner.wildcardUniverseHealthReasonsMemo = memo;
    return memo;
  }

  /**
   * True when the declared universe is complete enough to prove
   * absence: no missing declared root, no unparsed declared file,
   * and every EXISTING declared binary input readable and
   * enumerable (an absent input is declared-absent — §1a; an
   * UNDETERMINABLE input fails the gate — the fresh-eyes the earlier
   * MAJOR 2). The M-2 consultable rule: rung 3's SHADOWED degrade
   * (— its first production consumer) and T-6's rung-8 PROVEN
   * block wire against it; the import-based definite exits and the
   * POSITIVE rung-5 hits never consult it (a hit is a hit, GROUP D).
   */
  static boolean declaredUniverseHealthy(SourceMetadataScanner scanner) {
    return universeHealthReasons(scanner).isEmpty();
  }

  /** Adds one reason unless an identical one is already collected. */
  private static void addDeduplicated(List<String> reasons, String reason) {
    if (!reasons.contains(reason)) {
      reasons.add(reason);
    }
  }

  // ------------------------------------------------------------------
  // Rung 4 — the per-level inherited-member consult (T-4,; the
  // walk entry since lives in WildcardBindingResolution's
  // interleaved owner-chain loop).
  // ------------------------------------------------------------------

  /**
   * The DECLARATION-CONTAINMENT chain of one owner string, innermost
   * level first (GROUP F): the TypeInfo whose {@code typeContaining}
   * equals the owner, then each enclosing declaration by range
   * containment (the DEEPEST encloser first — distinct types cannot
   * share a start position). NULL when the owner matches MULTIPLE
   * declarations (ambiguous — the callers abstain; never a
   * {@code $}-name split, which would borrow a sibling's hierarchy
   * for a top-level type literally named {@code Usage$Nested}); the
   * EMPTY list when no declaration matches (the defense-in-depth
   * branch — a declared owner always matches its own chain; the
   * anonymous-owner window is closed upstream since B6 — the
    * walk short-circuits on the marker before consulting this chain;
    * other empty-chain owners remain the registered residual).
   */
  static List<SourceMetadataScannerState.TypeInfo> declarationChain(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String owner) {
    List<SourceMetadataScannerState.TypeInfo> matches = new ArrayList<>();
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (SourceMetadataScanner.typeContaining(file, type.start())
          .equals(owner)) {
        matches.add(type);
      }
    }
    if (matches.size() > 1) {
      return null;
    }
    if (matches.isEmpty()) {
      return List.of();
    }
    List<SourceMetadataScannerState.TypeInfo> chain = new ArrayList<>();
    SourceMetadataScannerState.TypeInfo current = matches.get(0);
    chain.add(current);
    while (true) {
      SourceMetadataScannerState.TypeInfo enclosing = null;
      for (SourceMetadataScannerState.TypeInfo outer
          : SourceMetadataScanner.typeDeclarations(file)) {
        if (outer.start() < current.start()
            && current.start() < outer.end()
            && (enclosing == null || outer.start() > enclosing.start())) {
          enclosing = outer;
        }
      }
      if (enclosing == null) {
        return chain;
      }
      chain.add(enclosing);
      current = enclosing;
    }
  }

  /**
   * One level's inherited-member verdict — since the per-level
   * consult inside {@link WildcardBindingResolution}'s INTERLEAVED
   * owner-chain walk (the walk entry that formerly wrapped it,
   * {@code inheritedMemberAdjudication}, is DELETED; the local-class
   * guard and the JDK-4901280 header key it carried live in the
   * loop — the plan §2.1/§2.3):
   * SHADOWED on a proven direct member of the level's
   * single-level superclass (checked FIRST — definite beats
   * abstention, the 4-before-4b order); UNPROVABLE when the
   * inherited set beyond the first extends name is unenumerable (a
   * multi-name clause, an implements clause, an unresolvable or
   * abstaining superclass resolution, an extends clause slicing to
   * NO name — R10-8 — or a resolvable extends/implements clause on
   * the resolved superclass without a declared direct member of the
   * name); NULL when the enumerable set is shadow-free. A level with
   * no extends clause is clear (implicit Object/Enum/Record declare
   * no nested types) unless it declares an implements clause (the
   * superinterface set — the AGENTS residual).
   */
  static WildcardBindingResolution.Verdict levelInheritedVerdict(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String level,
      String simpleName) {
    // The item-20 / B9 POSITIONAL header read: the name-render
    // typeHeader picks the FIRST declaration rendering to the level —
    // a local's $-ordinal render can collide with a literal-$
    // top-level name and the name-based read yields the WRONG
    // declaration's header (clearing or fabricating a deeper
    // hierarchy). The level is located by its UNIQUE render match
    // (declarationChain); ambiguous or missing ⇒ ABSTAIN,
    // fail-closed.
    // The existing maskStringLiterals wrapper is preserved
    // (headerAtDeclaration returns a raw substring); the
    // comment-stripping divergence from the D3-T8 sites is
    // on (a `/* extends X */` comment fabricates a clause
    // pre-existing at the name-based sites).
    List<SourceMetadataScannerState.TypeInfo> chain =
        declarationChain(scanner, file, level);
    if (chain == null || chain.isEmpty()) {
      return WildcardBindingResolution.Verdict.UNPROVABLE;
    }
    // The shared extends-clause prologue (the PMD-forced extraction —
    // behavior identical, shared with the walk entry). The
    // item-5 FACTS-FIRST read: the parsed clause entries replace
    // the token slice — an annotated or unicode-escaped extends naming
    // resolves at the walk edge; the textual arm is the R3 fallback
    // (the shared reader, extendsClauseOfDeclaration).
    ExtendsClause clause = extendsClauseOfDeclaration(file,
        chain.get(0));
    if (!clause.present()) {
      return clause.implementsClause()
          ? WildcardBindingResolution.Verdict.UNPROVABLE : null;
    }
    if (clause.names().isEmpty()) {
      // R10-8: an extends clause that slices to NO name (the
      // positional permits boundary, a malformed clause) is
      // UNPARSEABLE — never a fabricated "no hierarchy" clear.
      return WildcardBindingResolution.Verdict.UNPROVABLE;
    }
    // The item-15 threading: the walk entry
    // owns the recursion guard set — the cyclic back-edge's identity
    // consult resolves through the SAME set, so re-entrant edges
    // fail closed instead of ping-ponging (PR-2's B3 will thread it
    // to the enclosing-edge consult too).
    return firstNameVerdict(scanner, file, level, clause.names(),
        clause.implementsClause(), simpleName, new HashSet<>());
  }

  /**
   * The first-name arm: the resolved declaration identity flows
   * through (the P4 decoy shape — the lexical {@code Outer.Base}
   * wins, the same-package {@code demo.Base} decoy is never
   * consulted); a member hit ⇒ SHADOWED; a multi-name clause or the
   * implements flag ⇒ UNPROVABLE (the set beyond the first name is
   * unenumerable); the R7-12 hiding check (a DECLARED direct member
   * of the name on the superclass resolves the name — JLS 8.5
   * hiding is access-independent, the P12 javap receipt) waives the
   * deeper-hierarchy abstention, which otherwise fires when the
   * resolved superclass has its own extends/implements clause.
   */
  private static WildcardBindingResolution.Verdict firstNameVerdict(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String level,
      List<String> names,
      boolean implementsClause,
      String simpleName,
      Set<String> inProgress) {
    TypeResolution superResolution =
        fullUniverseTypeFile(scanner, file, level, names.get(0));
    if (superResolution.abstain() || superResolution.resolved() == null) {
      return WildcardBindingResolution.Verdict.UNPROVABLE;
    }
    ResolvedType resolved = superResolution.resolved();
    // The CYCLIC-PAIR guard (the earlier review on): the
    // resolved superclass's header extending the occurrence level
    // back makes the pair error-typed ("cyclic inheritance", the
    // r6-1 receipt) — checked BEFORE the member hit (the 4-before-4b
    // order; a cyclic CU
    // has none). Direct pairs only — the deeper-cycle exposure is
    // the registered residual.
    if (cyclicPairWithOccurrence(scanner, file, level, resolved,
        inProgress)) {
      return WildcardBindingResolution.Verdict.UNPROVABLE;
    }
    // The KIND, SEALED-PERMITS, and NON-SEALED gates at the walk edge
    // (the PMD-forced extraction — behavior identical, shared with
    // the enclosing edge; placement documented per AGENTS). The D3
    // threading: the walk entry's guard set rides through the whole
    // permits family (the implements consult, the sibling sweeps,
    // and the entry resolution all resolve through the SAME set).
    if (!edgeKindPermitsAdmit(scanner, file, level, resolved,
        inProgress)) {
      return WildcardBindingResolution.Verdict.UNPROVABLE;
    }
    // The DUPLICATE-member count (the earlier review on): the
    // positional check proves ownership, not uniqueness — duplicate
    // direct members of the name are an ambiguous declaration
    // (the R11-2 discipline, as enclosingInheritedScopeType already
    // applies) and abstain before the first-match hit.
    List<SourceMetadataScannerState.TypeInfo> directMembers =
        directMembersOf(resolved.file(), resolved.declaredName(),
            resolved.declarationStart(), simpleName);
    if (directMembers.size() > 1) {
      return WildcardBindingResolution.Verdict.UNPROVABLE;
    }
    if (inheritedMemberHit(scanner, resolved.file(), resolved.declaredName(),
            simpleName, file.packageName(),
            resolved.declarationStart())) {
      // The own-edges gate (probed: `Ord extends FinalBase` draws
      // "cannot inherit from final" — the resolved superclass is
      // error-typed and its inherited member cannot mint a DEFINITE
      // over rejected source; the H23/18b class). The gate is the
      // IMMEDIATE-EDGE form: the resolved's own single extends name
      // resolved and gated (final, kind pairing, cyclic, sealed
      // consults); an ABSTAINING resolution keeps the walk's
      // historical discipline (the qualified-head residual — the
      // member hit stands, never the abstention-reject). Runs on
      // the HIT PATH ONLY; the null-guarded copy of the threaded
      // set bounds the arc.
      Set<String> guarded = new HashSet<>(
          inProgress == null ? java.util.Set.of() : inProgress);
      if (resolvedOwnEdgeProvenInvalid(scanner, resolved, guarded)) {
        return WildcardBindingResolution.Verdict.UNPROVABLE;
      }
      return WildcardBindingResolution.Verdict.SHADOWED;
    }
    if (names.size() > 1 || implementsClause) {
      return WildcardBindingResolution.Verdict.UNPROVABLE;
    }
    boolean declaredMember = !directMembersOf(resolved.file(),
        resolved.declaredName(), resolved.declarationStart(), simpleName)
        .isEmpty();
    if (!declaredMember && deeperHierarchyAbstains(resolved)) {
      // The D3-T8 comment-stripping sweep (the the review's
      // finding 1): an `/* extends X */` comment in the superclass
      // header must not fabricate a phantom deeper-hierarchy clause
      // (the reader's own receipt).
      return WildcardBindingResolution.Verdict.UNPROVABLE;
    }
    return null;
  }

  /**
   * The enclosing consult's own-edges gate wrapper: the null-guarded
   * copy of the threaded set (the entry callers pass null — the R1-6
   * receipt) feeding the shared immediate-edge predicate (the PMD-
   * forced extraction, behavior identical).
   */
  private static boolean enclosingOwnEdgeAbstains(
      SourceMetadataScanner scanner,
      WildcardBindingUniverse.ResolvedType resolved,
      Set<String> inProgress) {
    Set<String> guarded = new HashSet<>(
        inProgress == null ? java.util.Set.of() : inProgress);
    return resolvedOwnEdgeProvenInvalid(scanner, resolved, guarded);
  }

  /**
   * The walk lane's immediate own-edges gate (probed: `Ord extends
   * FinalBase` is javac-rejected — the resolved superclass is
   * error-typed and its inherited member cannot mint a DEFINITE).
   * The resolved's own extends clause parsed (facts-first, the
   * shared reader); a parseable SINGLE name resolved and gated
   * through the shared immediate-edge gates. The ABSTAINING
   * resolution splits by the name's shape: a DOTTED head keeps the
   * member hit (the cross-file qualified-head residual, the P17
   * control's pin); a SIMPLE name whose same-package source
   * declaration is FINAL rejects (the resolution layer's own final
   * gate caused the abstention — the javac-rejected edge class).
   * An implements-bearing or multi-name clause keeps the hit (the
   * walk's own 4-before-4b ordering governs those shapes).
   */
  private static boolean resolvedOwnEdgeProvenInvalid(
      SourceMetadataScanner scanner,
      WildcardBindingUniverse.ResolvedType resolved,
      Set<String> guarded) {
    // The parse-error conjunct (the suppliers twin's own discipline,
    // hierarchyEdgesValid's header check): a parse-broken resolved
    // header makes the whole compilation rejected — the gate
    // rejects, keeping the two sibling consults in agreement on
    // identical input. Missing facts proceed textually (a POSITIVE
    // error fact fires).
    PermitsAstIndex.TypeFacts resolvedFacts =
        parsedFactsAt(resolved.file(), resolved.declarationStart());
    if (resolvedFacts != null && resolvedFacts.parseErrorsInHeader() > 0) {
      return true;
    }
    SourceMetadataScannerState.TypeInfo info = null;
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(resolved.file())) {
      if (type.start() == resolved.declarationStart()) {
        info = type;
        break;
      }
    }
    if (info == null) {
      return false;
    }
    ExtendsClause clause =
        extendsClauseOfDeclaration(resolved.file(), info);
    if (!clause.present() || clause.implementsClause()
        || clause.names().size() != 1) {
      return false;
    }
    String superName = clause.names().get(0);
    WildcardBindingUniverse.TypeResolution superResolution =
        fullUniverseTypeFile(scanner, resolved.file(),
            resolved.declaredName(), superName, guarded);
    if (superResolution.abstain()
        || superResolution.resolved() == null) {
      return simpleNameAbstentionIsFinal(scanner, resolved, superName);
    }
    return !WildcardBindingSuppliers.inheritedEdgeGatesValid(
        scanner, resolved, superResolution.resolved(), guarded);
  }

  /**
   * The abstaining-arm discriminator: a DOTTED name keeps the member
   * hit (the cross-file qualified-head residual); a SIMPLE name
   * whose same-package source declaration is FINAL rejects — the
   * resolution layer's final gate is what abstained, and the edge
   * is javac-rejected. OVER-REJECT RESIDUAL: a same-package FINAL
   * namesake the javac resolution does not SELECT (a single-type
   * import shadows it, JLS 6.4.1 — the import target is legal) still
   * rejects; the over-reject direction is false-ABSTAIN (the
   * fail-closed side), never a false DEFINITE.
   */
  private static boolean simpleNameAbstentionIsFinal(
      SourceMetadataScanner scanner,
      WildcardBindingUniverse.ResolvedType resolved, String name) {
    if (name.indexOf('.') >= 0) {
      return false;
    }
    for (SourceMetadataScannerState.SourceFile walked
        : walkedSources(scanner)) {
      if (!walked.packageName().equals(resolved.file().packageName())) {
        continue;
      }
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(walked)) {
        if (name.equals(type.name())
            && superclassIsFinal(walked, type.start())) {
          return true;
        }
      }
    }
    return false;
  }

  /**
   * The deeper-hierarchy abstention's clause reader (the the earlier review
   * the, the PMD-forced extraction — behavior
   * identical): the superclass's further-hierarchy presence. The
   * parsed clause presence first — an ESCAPED keyword
   * ({@code \u0065xtends}, JLS 3.3) is real to javac but invisible to
   * the literal keyword read, and the pre-fix clear minted a definite
   * verdict over an unenumerable inherited set (the false-DEFINITE
   * direction, the RED receipt); the javac representation fact
   * applies (an interface superclass's extends rides the implements
   * entries); a malformed header abstains (the plan-§4 error
   * attribution, fail-closed). The textual keyword read is the R3
   * fallback.
   */
  private static boolean deeperHierarchyAbstains(ResolvedType resolved) {
    PermitsAstIndex.TypeFacts superFacts = parsedFactsAt(resolved.file(),
        resolved.declarationStart());
    if (superFacts != null) {
      return superFacts.parseErrorsInHeader() > 0
          || superFacts.extendsClause() != null
          || !superFacts.implementsEntries().isEmpty();
    }
    String superHeader = SourceMetadataScanner.maskStringLiterals(
        SourceMetadataScanner.stripComments(
            headerAtDeclaration(resolved.file(),
                resolved.declarationStart())));
    return topLevelKeywordIndex(superHeader, "extends", 0) >= 0
        || topLevelKeywordIndex(superHeader, "implements", 0) >= 0;
  }

  /**
   * R7-15/R10-8/P17: the extends slice ends at the first TOP-LEVEL
   * {@code implements} or a POSITIONAL {@code permits} (both
   * depth-aware — an annotation-argument keyword cannot end it, the
   * {@code @Mark(permits = 1)} shape; and {@code permits.Base}
   * is a PACKAGE reference, never the clause keyword — the P17
   * receipt: a real permits clause is preceded by an identifier
   * boundary and followed, after whitespace, by an identifier start,
   * never a {@code .}).
   */
  /**
   * The extends-clause slice END (the first top-level {@code
   * implements} or the first POSITIONAL {@code permits} after the
   * extends keyword, whichever comes first) — package-private for
   * the kind gate's hierarchy consult (T-5,; visibility-only,
   * behavior identical, placement documented per AGENTS).
   */
  static int clauseEnd(String header, int extendsIndex) {
    int implementsIndex = topLevelKeywordIndex(header, "implements", 0);
    int permitsIndex = positionalPermitsIndex(header, extendsIndex);
    if (implementsIndex >= 0 && implementsIndex <= extendsIndex) {
      // The malformed order (`implements` before `extends` —
      // javac-illegal but textually scanned): the slice is
      // UNPARSEABLE, never a negative-width substring (the
      // fresh-eyes round's crash probe).
      return -1;
    }
    int end;
    if (implementsIndex >= 0
        && (permitsIndex < 0 || implementsIndex < permitsIndex)) {
      end = implementsIndex;
    } else {
      end = permitsIndex >= 0 ? permitsIndex : header.length();
    }
    // The body-opening brace caps the slice: a header whose
    // type-parameter clause breaks typeHeader's window computation
    // can INCLUDE the `{` (the DBG4 probe: `class Usage<@Mark(value
    // = 1 < 2) T> extends Base {`), and typeNames would otherwise
    // yield `Base {` as one token — the resolution then abstains
    // over a resolvable superclass. The brace is tracked at the
    // top-level depths only.
    HeaderDepths depths = new HeaderDepths();
    for (int index = extendsIndex; index < header.length(); index++) {
      depths.update(header, index);
      if (depths.paren == 0 && depths.angle == 0
          && header.charAt(index) == '{') {
        return Math.min(end, index);
      }
    }
    return end;
  }

  /**
   * The PAREN-SHIELDED top-level keyword index for the rung-4 header
   * readers (the fresh-eyes round's MAJOR fix): the shared
   * {@code SourceMetadataScanner.topLevelKeywordIndex} tracks the
   * angle depth WITHOUT a paren shield, so a legal type-parameter
   * bound annotation ({@code class Usage<@Mark(value = 1 < 2) T>
   * extends Base}) poisons the depth and the extends lookup misses
   * — a fabricated "no hierarchy" clear over a shadowing superclass
   * (the false-DEFINITE class). This variant reuses the
   * {@link HeaderDepths} discipline (an angle bracket inside an
   * annotation argument never touches the generic depth; a bound's
   * own {@code extends} sits at angle depth ≥ 1 and is skipped) and
   * requires identifier boundaries at both ends. The shared helper
   * and its legacy callers are UNTOUCHED (the byte-identity
   * pins; the divergence is the rung-4 readers' own).
   */
  static int topLevelKeywordIndex(String header, String keyword,
      int from) {
    HeaderDepths depths = new HeaderDepths();
    for (int index = 0; index < header.length(); index++) {
      depths.update(header, index);
      if (depths.paren != 0 || depths.angle != 0 || index < from
          || !header.startsWith(keyword, index)) {
        continue;
      }
      boolean leftBounded = index == 0
          || !Character.isJavaIdentifierPart(header.charAt(index - 1));
      int after = index + keyword.length();
      boolean rightBounded = after >= header.length()
          || !Character.isJavaIdentifierPart(header.charAt(after));
      if (leftBounded && rightBounded) {
        return index;
      }
    }
    return -1;
  }

  /**
   * The depth state for the permits scan: the paren and
   * angle depths walked positionally through the header. R13: an
   * angle bracket inside an annotation argument
   * ({@code @Mark(1 < 2)}) must not touch the generic depth — the
   * comparison never closes with a matching {@code >}.
   */
  private static final class HeaderDepths {
    int paren;
    int angle;

    void update(String header, int index) {
      char current = header.charAt(index);
      if (current == '(') {
        paren++;
      } else if (current == ')') {
        paren--;
      } else if (paren > 0) {
        return;
      } else if (current == '<') {
        angle++;
      } else if (current == '>') {
        angle = Math.max(0, angle - 1);
      }
    }
  }

  /**
   * The POSITIONAL {@code permits} index (the R10-8 fix): a real
   * clause keyword is preceded by an identifier BOUNDARY and tested
   * at EVERY top-level occurrence (R11-5 — the first may be the
   * package name {@code permits.Base}, the second the real clause
   * {@code permits Usage.Child}), depth-aware through the tracked
   * paren/angle state.
   */
  private static int positionalPermitsIndex(String header, int from) {
    HeaderDepths depths = new HeaderDepths();
    for (int index = 0; index < header.length(); index++) {
      depths.update(header, index);
      if (depths.paren != 0 || depths.angle != 0
          || index < from
          || !header.startsWith("permits", index)
          || (index > 0
              && Character.isJavaIdentifierPart(header.charAt(index - 1)))) {
        continue;
      }
      if (permitsClauseFollows(header, index)) {
        return index;
      }
      index += "permits".length() - 1;
    }
    return -1;
  }

  /**
   * True when a real clause follows: the character IMMEDIATELY past
   * the keyword is NOT an identifier part ({@code permitsBase} is
   * one identifier, never the clause — R13), then whitespace, then
   * an identifier start, never a {@code .} (the package form).
   */
  private static boolean permitsClauseFollows(String header, int index) {
    int after = index + "permits".length();
    if (after < header.length()
        && Character.isJavaIdentifierPart(header.charAt(after))) {
      return false;
    }
    while (after < header.length()
        && Character.isWhitespace(header.charAt(after))) {
      after++;
    }
    return after < header.length()
        && Character.isJavaIdentifierStart(header.charAt(after));
  }

  /** The extends and implements clause spans of a stripped header. */
  private record TypeSlices(int extendsEnd, int implementsEnd) {}

  /**
   * The TYPE-NAME slices of a stripped header (the the earlier review
   * the, the PMD-forced extraction):
   * a {@code permits.X} occurrence INSIDE the extends slice
   * ([extendsIndex, clauseEnd) — the P17 receipt) or the implements
   * slice ([implementsIndex, the REAL permits clause or the header
   * end)) is a package-qualified TYPE NAME, never our clause
   * keyword — probes19-i1: {@code implements permits.Base2} COMPILES
   * when Base2 is a public interface (the refutation was a
   * class-target confound). A malformed-order header (clauseEnd -1)
   * collapses the extends slice to the keyword span; a header
   * without the keyword yields -1 (nothing in-slice, fail-closed).
   */
  private static TypeSlices typeSlicesOf(String strippedHeader) {
    int extendsIndex = topLevelKeywordIndex(strippedHeader, "extends",
        0);
    int extendsEnd = extendsIndex < 0
        ? -1
        : Math.max(clauseEnd(strippedHeader, extendsIndex),
            extendsIndex + "extends".length());
    int implementsIndex = topLevelKeywordIndex(strippedHeader,
        "implements", 0);
    int realPermitsIndex = positionalPermitsIndex(strippedHeader, 0);
    int implementsEnd = implementsIndex < 0
        ? -1
        : (realPermitsIndex >= 0 && realPermitsIndex > implementsIndex
            ? realPermitsIndex : strippedHeader.length());
    return new TypeSlices(extendsEnd, implementsEnd);
  }

  /**
   * True when a header offset sits inside one of the type-name
   * slices AND reads as a TYPE NAME: a {@code permits.X} occurrence
   * inside the extends or implements clause is a package-qualified
   * type name ONLY when the token's post-whitespace follower is a
   * {@code .} (The earlier discriminator: a boundary-clean
   * {@code permits} inside a slice with any OTHER follower — the
   * {@code implements Flag permits {}} and {@code extends Q permits
   * {}} shapes — is the CLAUSE KEYWORD position, malformed or real,
   * and is NEVER skipped; the probes20 receipts). The D3-T5
   * ENTRY slice: a {@code permits.X} token strictly AFTER the real
   * clause keyword is a QUALIFIED ENTRY NAME (the probes24-t5
   * receipt: `permits permits.Usage` COMPILES when the entry is a
   * real direct subtype), never a keyword — the slice exists ONLY
   * when {@code realPermitsIndex >= 0} (the the review's guard:
   * without it, every token would be exempted and the
   * keyword-position `permits.Base2` regression returns — cell 31
   * arm 4 / probes24-t5b pin it).
   */
  private static boolean inTypeNameSlice(String strippedHeader,
      int index, TypeSlices slices) {
    int extendsIndex = topLevelKeywordIndex(strippedHeader, "extends",
        0);
    int implementsIndex = topLevelKeywordIndex(strippedHeader,
        "implements", 0);
    int realPermitsIndex = positionalPermitsIndex(strippedHeader, 0);
    boolean inSlice = (extendsIndex >= 0 && index > extendsIndex
            && index < slices.extendsEnd())
        || (implementsIndex >= 0 && index > implementsIndex
            && index < slices.implementsEnd())
        || (realPermitsIndex >= 0 && index > realPermitsIndex);
    if (!inSlice) {
      return false;
    }
    int after = index + "permits".length();
    while (after < strippedHeader.length()
        && Character.isWhitespace(strippedHeader.charAt(after))) {
      after++;
    }
    return after < strippedHeader.length()
        && strippedHeader.charAt(after) == '.';
  }


  /**
   * The item-6 malformed-explicit-clause index: a boundary-clean
   * top-level {@code permits} keyword (the same depth-aware
   * paren/angle discipline as {@link #positionalPermitsIndex}) over
   * the COMMENT-STRIPPED, literal-masked header (
   * finding-11 discipline: {@code permits /* c *&;} followed by
   * {@code Usage} is a REAL clause — the comments go first, then the
   * follower is classified), positioned OUTSIDE the extends slice
   * (the caller-side discriminator: a {@code permits.X} inside the
   * slice is a package-qualified type name, never our keyword),
   * whose follower — after whitespace — is neither an identifier
   * start (a real clause, {@link #permitsClauseFollows}) nor the
   * one-identifier {@code permitsBase} form, is a malformed
   * explicit clause: javac rejects it ("&lt;identifier&gt; expected",
   * the R351-6 receipt) — the gate must never route such a header to
   * the inferred-permits branch, on a sealed superclass OR on a
   * non-sealed one (the R351-F6 receipt: "invalid permits clause
   * (class must be sealed)"). The bare header end is the R10-8
   * empty-slice discipline — malformed, never a fabricated "no
   * clause" clear.
   */
  private static int malformedPermitsIndex(String strippedHeader,
      int from) {
    // The fresh-eyes HIGH-4 positional discriminator: a `permits.X`
    // occurrence INSIDE the extends slice is a package-qualified TYPE
    // NAME (the P17 receipt — legal, skipped); OUTSIDE the slice a
    // boundary-clean `permits` with a `.` follower is the malformed
    // clause keyword ("&lt;identifier&gt; expected", the R351-A6
    // receipt) — javac rejects `sealed class Base permits.Base2{}`,
    // and the gate must never route it to the inferred branch. A
    // malformed-order header (clauseEnd -1) skips everything past
    // the extends keyword — those shapes abstain at the walk's own
    // malformed-order guard.
    TypeSlices slices = typeSlicesOf(strippedHeader);
    HeaderDepths depths = new HeaderDepths();
    for (int index = 0; index < strippedHeader.length(); index++) {
      depths.update(strippedHeader, index);
      if (depths.paren != 0 || depths.angle != 0
          || index < from
          || !strippedHeader.startsWith("permits", index)
          || (index > 0
              && Character.isJavaIdentifierPart(
                  strippedHeader.charAt(index - 1)))) {
        continue;
      }
      if (inTypeNameSlice(strippedHeader, index, slices)) {
        // Inside the extends or implements slice: a package-qualified
        // type name (the P17 / the).
        index += "permits".length() - 1;
        continue;
      }
      if (malformedPermitsFollower(strippedHeader, index)) {
        return index;
      }
      index += "permits".length() - 1;
    }
    return -1;
  }

  /**
   * True when the follower of one boundary-clean {@code permits}
   * keyword makes the explicit clause MALFORMED: after whitespace,
   * neither an identifier start (a real clause) nor the
   * one-identifier {@code permitsBase} form — any OTHER follower (a
   * `{` (the `permits {` shape: the header window ends at the body
   * brace, so the follower IS the brace or the bare keyword when the
   * window truncated mid-clause), a `;`, a `)`, a `.` OUTSIDE the
   * extends slice (the caller's discriminator), or the bare header
   * end) is javac's "&lt;identifier&gt; expected" (the R351-6
   * receipt); the bare-end form is the R10-8 empty-slice discipline
   * — never a fabricated "no clause" clear.
   */
  private static boolean malformedPermitsFollower(String header,
      int index) {
    int after = index + "permits".length();
    if (after < header.length()
        && Character.isJavaIdentifierPart(header.charAt(after))) {
      // One identifier (`permitsBase`) — never the clause keyword.
      return false;
    }
    while (after < header.length()
        && Character.isWhitespace(header.charAt(after))) {
      after++;
    }
    return after >= header.length()
        || !Character.isJavaIdentifierStart(header.charAt(after));
  }

  /**
   * One resolved full-universe type: the file and its
   * {@code $}-form declared name.
   */
  record ResolvedType(
      SourceMetadataScannerState.SourceFile file,
      String declaredName,
      int declarationStart) {

  }

  /**
   * The tri-state superclass resolution: a hit, an abstention, or
   * provably none.
   */
  record TypeResolution(ResolvedType resolved, boolean abstain) {

    static TypeResolution hitOf(ResolvedType resolved) {
      return new TypeResolution(resolved, false);
    }

    static TypeResolution noneOf() {
      return new TypeResolution(null, false);
    }

    static TypeResolution abstainOf() {
      return new TypeResolution(null, true);
    }
  }

  /**
   * Resolves one extends-clause spelling over the full universe (the
   * T-4 subset,; the same-CU rung and the nested own-name
   * check,), JLS 6.4.1 precedence with the GROUP E
   * LEXICAL rung above every import consult: for a SIMPLE spelling
   * the in-scope member types of the declaring level's ENCLOSING
   * CHAIN — their declared members, their single-level inherited
   * members (the P4/P6/P8/P11b javap receipts), and, for a NESTED
   * enclosing level, the level's own simple name (P4/P6a/P6b) —
   * resolve FIRST; an in-scope hit wins outright, an UNESTABLISHABLE
   * lexical scope ABSTAINS (never falls back to a package namesake
   * or an imported type); the level's OWN body members are NOT in
   * scope at its own extends clause (P6). A QUALIFIED spelling (a
   * dot) ABSTAINS at this tier — the head qualification is T-6's
   * (the interim boundary. The T-5
   * kind-aware clause : a single-static TYPE import of the
   * spelling resolves the member's actual declaring type over the
   * same-package decoy (P-k5 — R10-9 retired); a NON-type import
   * never blocks the resolution (P-k12); an UNKNOWN kind or any
   * malformed static import ABSTAINS. The SAME-CU rung (
   * after the static-import consult, before the single-type-import
   * consult): the occurrence file's own top-level declarations of
   * the spelling resolve above the imports (the residual
   * closure; the co-presence guards keep the 7.5.1/7.6 error shapes
   * fail-closed — see
   * {@link #resolveSameCompilationUnitUnique}). The in-progress
   * guard set keyed by (file, level, spelling) turns a revisit into
   * the ABSTENTION (the recursion edge — a crash never reaches a
   * verdict).
   */
  static TypeResolution fullUniverseTypeFile(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String level,
      String spelling) {
    Set<String> guard = new HashSet<>();
    return fullUniverseTypeFile(scanner, file, level, spelling, guard);
  }

  static TypeResolution fullUniverseTypeFile(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String level,
      String spelling,
      Set<String> inProgress) {
    return fullUniverseTypeFile(scanner, file, level, spelling,
        inProgress, false);
  }

  /**
   * The IMPLEMENTS-CONTEXT variant (the D3-T1/T4 consults): the
   * same-CU rung's and same-package resolution's kind gate is
   * EXTENDS-specific (a class occurrence resolving an INTERFACE
   * abstains — the javac "no interface expected here" class), but
   * in an implements clause that pairing is the LEGAL binding. The
   * consults that resolve implements-clause names pass
   * {@code implementsContext=true} to skip ONLY that gate — every
   * other guard (the lexical rung, the cyclic/clash/import guards,
   * uniqueness) runs unchanged.
   */
  static TypeResolution fullUniverseTypeFile(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String level,
      String spelling,
      Set<String> inProgress,
      boolean implementsContext) {
    // T-5 : the kind gate's guard-less entry points pass NULL
    // — a fresh set bounds their recursion (visibility-only,
    // behavior identical, placement documented per AGENTS).
    Set<String> guard = inProgress == null
        ? new HashSet<>() : inProgress;
    // NIT-1 fold: the declaring LEVEL joins the key — the same
    // spelling at two levels of one file is a legal non-cyclic shape
    // (Outer extends Q; Inner extends Q) and must not collide into a
    // spurious abstention.
    String key = file.path() + "::" + level + "::" + spelling;
    if (!guard.add(key)) {
      return TypeResolution.abstainOf();
    }
    try {
      return fullUniverseTypeFileInner(scanner, file, level, spelling,
          guard, implementsContext);
    } finally {
      guard.remove(key);
    }
  }

  private static TypeResolution fullUniverseTypeFileInner(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String level,
      String spelling,
      Set<String> inProgress,
      boolean implementsContext) {
    if (spelling.indexOf('.') >= 0) {
      // The T-4 interim boundary: the QUALIFIED head qualification
      // is T-6's (the plan §2.3(i)); fail closed.
      return TypeResolution.abstainOf();
    }
    // CR-1 (an earlier review round, the plan §8): the
    // level's OWN type-parameter clause is the INNERMOST name set in
    // scope at its extends clause (probed CR2: javac errors
    // "unexpected type" — a type variable is not a superclass, and
    // the tp outranks the single-type import). A spelling naming it
    // error-types the site: resolving it to an imported/
    // same-package class would mint a fabricated binding — ABSTAIN,
    // fail closed (an unestablishable clause set abstains likewise).
    if (spellingNamesLevelTypeParameter(file, level, spelling)) {
      return TypeResolution.abstainOf();
    }
    TypeResolution lexical =
        lexicalScopeType(scanner, file, level, spelling, inProgress);
    if (lexical.abstain() || lexical.resolved() != null) {
      return lexical;
    }
    // T-5 : the SINGLE-STATIC TYPE import ranks with
    // single-type imports (JLS 6.4.1) — `import static
    // other.Holder.Base;` puts the accessible static member TYPE in
    // scope ahead of the same-package decoy (P-k5). A FIELD or
    // names-nothing import never displaces a type (P-k12 — the
    // resolution proceeds); an UNKNOWN kind (inaccessible,
    // static-ineligible, unenumerable) ABSTAINS — never a
    // NON_TYPE fall-through past a live uncertainty (the P2c-4
    // discipline); a malformed static import anywhere in the file
    // leaves the CU error-typed ⇒ ABSTAIN (the R18-5
    // name-independent discipline preserved from the T-4 interim).
    TypeResolution staticImport =
        singleStaticTypeImportResolution(scanner, file, spelling,
            inProgress);
    if (staticImport.abstain() || staticImport.resolved() != null) {
      return staticImport;
    }
    // The SAME-CU rung : the occurrence file's own top-level
    // declarations resolve ABOVE the single-type imports (JLS 6.4.1)
    // — the miss was the registered residual (a same-CU top-level
    // superclass never resolved). The co-presence guards keep the
    // error-typed shapes fail-closed (never resolve either side).
    TypeResolution sameCompilationUnit =
        resolveSameCompilationUnitUnique(scanner, file, level, spelling,
            implementsContext);
    if (sameCompilationUnit.abstain()
        || sameCompilationUnit.resolved() != null) {
      return sameCompilationUnit;
    }
    List<String> importedNames =
        new ArrayList<>(WildcardBindingResolution.singleTypeImportFqns(
            file, spelling));
    // A single-type-shaped sentinel's name is unrecoverable (it may
    // be a duplicate of anything) — a compile-error unit never
    // resolves as a HIT here.
    if (WildcardBindingResolution.singleTypeShapedSentinelPresent(file)) {
      return TypeResolution.abstainOf();
    }
    // R18-fold7: DISTINCT duplicate imports of the SAME type are
    // legal (JLS 7.5.1) and collapse; DISTINCT types are a
    // non-compilable ambiguity — ABSTAIN, never a first-match
    // verdict.
    long distinct = importedNames.stream().distinct().count();
    if (distinct > 1) {
      return TypeResolution.abstainOf();
    }
    if (distinct == 1) {
      String imported = importedNames.get(0);
      ResolvedType resolved = resolveDotted(scanner, imported);
      return resolved == null
          ? TypeResolution.abstainOf() : TypeResolution.hitOf(resolved);
    }
    return resolveSamePackageUnique(scanner, file, level, spelling,
        implementsContext);
  }

  /**
   * True when a LOCAL class named the spelling shadows the candidates
   * BELOW the inner level at the occurrence's extends clause (the
   * block-local shadow, the earlier review rounds 1+3 on): declared
   * positionally before the occurrence (nothing can be declared
   * between a type's start and its extends clause), positioned in the
   * band between the outer and inner chain levels (the scope order
   * javac consults at the transition), and IN SCOPE — its immediately
   * enclosing block (JLS 6.3) still open at the occurrence, the
   * switch-group scope CAPPED at the next {@code case}/{@code default}
   * label for a colon-group local (item 11 / B2,
   * {@link #switchGroupScopeEnd}; an arrow-group local's block is its
   * own braces, unchanged). A local
   * in a different method, a closed block, or below the occurrence
   * never fires; chain levels are excluded (a chain level named the
   * spelling is the own-name candidate, never a sibling shadow — the
   * cell-8a receipt). The block-span form is scope-kind-blind: method,
   * constructor, and initializer-block locals all model through their
   * enclosing braces.
   */
  private static boolean blockLocalShadowBetween(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo outerLevel,
      SourceMetadataScannerState.TypeInfo innerLevel,
      String spelling,
      List<SourceMetadataScannerState.TypeInfo> chain) {
    int occurrence = innerLevel.start();
    Set<Integer> chainStarts = new HashSet<>();
    for (SourceMetadataScannerState.TypeInfo level : chain) {
      chainStarts.add(level.start());
    }
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (!spelling.equals(type.name())
          || chainStarts.contains(type.start())
          || !SourceMetadataScannerTextLayer13.isLocalType(file, type)
          || type.start() >= occurrence
          || !(outerLevel.start() < type.start()
              && type.start() < outerLevel.end())
          || (innerLevel.start() < type.start()
              && type.start() < innerLevel.end())) {
        continue;
      }
      int[] block = innermostEnclosingBlock(file, type.start());
      if (block != null && block[0] < occurrence
          && occurrence < switchGroupScopeEnd(file, type.start(), block)) {
        return true;
      }
    }
    return false;
  }

  /**
   * The effective scope END of a block-local class (item 11 /
   * B2): JLS 6.3 scopes a local declared in a colon-style switch group
   * to the remainder of THAT group — the next {@code case}/{@code
   * default} label at the local's brace depth, not the switch's
   * closing brace (the R351-11 receipt: a later group's extends binds
   * the import; a same-group occurrence still binds the local). The
   * label scan runs over the comment-stripped, literal-masked source
   * (the D3-T8 discipline: a {@code // case} comment or a {@code
   * "case 9:"} string literal never caps); labels inside nested braces
   * sit at depth &gt; 0 and never cap (the local's own body included —
   * its braces raise the depth); the ARROW form needs no special
   * case: an arrow-group local's innermost block IS the arrow's
   * braces, whose interior holds no depth-0 label, so the cap never
   * fires and the pre-existing block semantics stand. MASKING
   * DIVERGENCE (registered on): the block bounds themselves come
   * from {@link #innermostEnclosingBlock}, which masks literals only —
   * a brace inside a comment corrupts the bounds pre-existingly; that
   * masking is NOT changed here (B8 and cells 8/12/13 consume it).
   */
  private static int switchGroupScopeEnd(
      SourceMetadataScannerState.SourceFile file, int localStart,
      int[] block) {
    String masked = SourceMetadataScanner.maskStringLiterals(
        SourceMetadataScanner.stripComments(file.structuralSource()));
    int depth = 0;
    for (int index = localStart; index < block[1]
        && index < masked.length(); index++) {
      char character = masked.charAt(index);
      if (character == '{') {
        depth++;
      } else if (character == '}') {
        if (depth == 0) {
          return block[1];
        }
        depth--;
      } else if (depth == 0 && isSwitchLabelAt(masked, index)) {
        return index;
      }
    }
    return block[1];
  }

  /**
   * True when the masked source has a {@code case} or {@code default}
   * label keyword starting at the offset: identifier boundaries on both
   * sides (a preceding {@code .} also blocks — a qualified name never
   * reads as a label), so {@code caseX}/{@code xcase}/{@code
   * defaultCase} never match.
   */
  private static boolean isSwitchLabelAt(String masked, int index) {
    for (String keyword : new String[] {"case", "default"}) {
      int end = index + keyword.length();
      if (end > masked.length()
          || !masked.regionMatches(index, keyword, 0, keyword.length())) {
        continue;
      }
      if (end < masked.length()
          && Character.isJavaIdentifierPart(masked.charAt(end))) {
        continue;
      }
      if (index > 0) {
        char before = masked.charAt(index - 1);
        if (Character.isJavaIdentifierPart(before) || before == '.') {
          continue;
        }
      }
      return true;
    }
    return false;
  }

  /**
   * The type-parameter clause span of a declaration header (the
   * R22-fallback word-check scope): the first PAREN-SHIELDED
   * top-level {@code <...>} — an angle bracket inside an annotation
   * argument ({@code @Mark(value = 1 < 2)}) never opens or closes
   * the clause, the HeaderDepths discipline.
   */
  private static String typeClauseSpan(String header) {
    HeaderDepths depths = new HeaderDepths();
    int open = -1;
    for (int index = 0; index < header.length(); index++) {
      depths.update(header, index);
      char character = header.charAt(index);
      if (open < 0) {
        if (depths.paren == 0 && character == '<') {
          open = index;
        }
      } else if (depths.paren == 0 && depths.angle == 0
          && character == '>') {
        return header.substring(open, index + 1);
      }
    }
    return "";
  }

  /**
   * The resolved declaration's header text, read at its POSITIONAL
   * identity (the earlier review on): the name-resolved
   * {@code typeHeader} picks the FIRST declaration rendering to the
   * name — a local type's {@code $}-ordinal render can collide with
   * a literal-{@code $} top-level name and yield the LOCAL's
   * (clause-less) header, fabricating a clear over a superclass that
   * has its own extends clause. Package-private for the kind gate's
   * hierarchy consult (the T-5 clauseEnd visibility precedent,;
   * visibility-only, placement documented per AGENTS). RAW text —
   * callers wrap {@code maskStringLiterals} (the D3-T8
   * comment-stripping divergence is.
   */
  static String headerAtDeclaration(
      SourceMetadataScannerState.SourceFile file, int declarationStart) {
    if (declarationStart < 0) {
      return "";
    }
    String source = file.structuralSource();
    int bodyStart = SourceMetadataScannerTextLayer03.typeHeaderBodyStart(
        source, declarationStart);
    return source.substring(declarationStart, bodyStart);
  }

  /**
   * The lexical rung's GUARD STACK (the error-typed-CU and
   * first-transition families; the PMD-forced extraction of the
   * guard block from {@code lexicalScopeType} — behavior identical,
   * placement documented per AGENTS): the generalized cyclic guard
   * (probes D/E/F — the level's own name binds ITSELF at its own
   * extends clause), the 8.1/14.3 positional clash guard (probes
   * A/B/C, the the earlier/6 probes — a declared type inside a
   * same-named declared type, any enclosure path), and the FIRST
   * block-local transition (the earlier review on — locals
   * between the occurrence level and its first enclosing level are
   * in scope at the occurrence and INNER to the enclosing level's
   * members, checked before the enclosing consults run).
   */
  private static boolean guardStackAbstains(
      SourceMetadataScannerState.SourceFile file,
      List<SourceMetadataScannerState.TypeInfo> chain,
      String spelling) {
    if (chain.isEmpty()) {
      // The unresolvable-owner window (the earlier review on):
      // an empty chain (an anonymous body's undeclared owner) falls
      // through to the lower consults — the pre-change loop skipped
      // identically; chain.get(0) below never runs.
      return false;
    }
    if (spelling.equals(chain.get(0).name())) {
      return true;
    }
    if (fileDeclaresEnclosedNameClash(file)) {
      return true;
    }
    // The the fold: only the OWN type-parameter clause checks
    // here (the innermost scope); the enclosing levels' clauses and
    // the band method parameters check at their lexical boundaries
    // (the per-level loop and the transition bands) so a NEARER
    // member preempts them.
    return chain.size() > 1
        && bandShadows(file, chain.get(1), chain.get(0),
            chain.get(0).start(), spelling);
  }


  /**
   * The enclosing level's OWN-SIMPLE-NAME resolution (nested levels
   * only — a top-level level's own name flows through the guarded
   * same-CU rung), with the DUPLICATE-encloser discipline
   * (the earlier review on): duplicate same-named members under
   * the encloser's owner make the CU error-typed ("already defined",
   * the r5-5 receipt) — the own-name hit never resolves a duplicate.
   * NULL ⇒ the spelling is not the level's own name (the loop
   * continues).
   */
  private static TypeResolution ownNameResolution(
      SourceMetadataScannerState.SourceFile file,
      List<SourceMetadataScannerState.TypeInfo> chain,
      int index,
      SourceMetadataScannerState.TypeInfo enclosingType,
      String enclosingDeclared,
      String spelling) {
    if (!isNested(file, enclosingType)
        || !spelling.equals(enclosingType.name())) {
      return null;
    }
    if (index + 1 < chain.size()
        && declaredMemberAmbiguous(file,
            SourceMetadataScanner.typeContaining(file,
                chain.get(index + 1).start()), spelling)) {
      return TypeResolution.abstainOf();
    }
    return TypeResolution.hitOf(
        new ResolvedType(file, enclosingDeclared,
            enclosingType.start()));
  }


  /**
   * One transition band (between the inner and outer chain levels):
   * the BLOCK-LOCAL shadows plus the TYPE
   * PARAMETERS of any method/constructor in the band whose span
   * contains the occurrence (both are declared between the levels
   * and are INNER to the outer level's members).
   */
  private static boolean bandShadows(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo outerLevel,
      SourceMetadataScannerState.TypeInfo innerLevel,
      int occurrence,
      String spelling) {
    if (blockLocalShadowBetween(file, outerLevel, innerLevel, spelling,
        List.of(innerLevel, outerLevel))) {
      return true;
    }
    return bandMethodParamsShadow(file, outerLevel, innerLevel,
        occurrence, spelling);
  }

  /**
   * The TYPE-PARAMETER half of a transition band: any
   * method/constructor positioned in the band whose span contains
   * the occurrence — its parameters are in scope at the occurrence
   * and inner to the outer level's members. An UNPARSEABLE clause
   * abstains only when the spelling appears as a word in the
   * clause's paren-shielded span (the R22 fallback).
   */
  private static boolean bandMethodParamsShadow(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo outerLevel,
      SourceMetadataScannerState.TypeInfo innerLevel,
      int occurrence,
      String spelling) {
    String masked = SourceMetadataScanner.maskStringLiterals(
        file.structuralSource());
    List<SourceMetadataScannerState.MethodInfo> scopes =
        new ArrayList<>(SourceMetadataScanner.methods(file));
    scopes.addAll(SourceMetadataScannerTextLayer11.extractConstructors(
        file, masked));
    for (SourceMetadataScannerState.MethodInfo scope : scopes) {
      if (!SourceMetadataScanner.methodContains(file, scope, occurrence)
          || !(outerLevel.start() < scope.start()
              && scope.start() < outerLevel.end())
          || (innerLevel.start() < scope.start()
              && scope.start() < innerLevel.end())) {
        continue;
      }
      JavacTypeParameterClause clause =
          SourceMetadataScanner.stripComments(scope.parameters()).isBlank()
              ? JavacTypeParameterClause.parseNoArgument(
                  masked, scope, scope.name())
              : JavacTypeParameterClause.parse(
                  masked, scope, scope.name());
      if (clause.names().contains(spelling)) {
        return true;
      }
      if (clause.abstain() && clauseSpanNamesSpelling(
          typeClauseSpan(masked.substring(scope.start(),
              Math.min(scope.end(), masked.length()))), spelling)) {
        return true;
      }
    }
    return false;
  }

  /**
   * The R22-fallback word check over a raw clause span
   * (the earlier review on: the broken-backspace form — Java's
   * backslash-b string escape is a BACKSPACE, never a regex word
   * boundary; the compiled pattern must carry backslash-b twice).
   * IDENTIFIER-PART boundaries: {@code Base} and {@code $Base} match
   * as complete identifiers, {@code BaseX} and a clause containing
   * only {@code T} do not.
   */
  private static boolean clauseSpanNamesSpelling(String span,
      String spelling) {
    if (span.isEmpty()) {
      return false;
    }
    // an earlier review pass established: identifier-part boundaries on BOTH
    // sides — a `$` before the match is an identifier part (the
    // spelling `Base` inside a declared `$Base` is a DIFFERENT
    // identifier and must not match; the spelling `$Base` still
    // matches itself, the char before its `$` being a boundary).
    String boundary = "(?<![\\p{javaJavaIdentifierPart}])"
        + java.util.regex.Pattern.quote(spelling)
        + "(?![\\p{javaJavaIdentifierPart}])";
    return java.util.regex.Pattern.compile(boundary).matcher(span).find();
  }



  /**
   * The immediately enclosing block span of an offset (JLS 6.3 — the
   * local class's scope is the remainder of this block): the
   * innermost unclosed {@code {} opener before the offset, brace
   * matched on the comment-stripped, literal-masked source.
   */
  private static int[] innermostEnclosingBlock(
      SourceMetadataScannerState.SourceFile file, int offset) {
    String source = SourceMetadataScanner.maskStringLiterals(
        file.structuralSource());
    java.util.ArrayDeque<Integer> openers = new java.util.ArrayDeque<>();
    for (int index = 0; index < offset && index < source.length(); index++) {
      char character = source.charAt(index);
      if (character == '{') {
        openers.push(index);
      } else if (character == '}' && !openers.isEmpty()) {
        openers.pop();
      }
    }
    if (openers.isEmpty()) {
      return null;
    }
    int open = openers.peek();
    int close = SourceMetadataScannerTextLayer05.matchingDelimiter(
        source, open, '{', '}');
    if (close < 0) {
      return null;
    }
    return new int[] {open, close};
  }

  /**
   * True when ANY declared type in the file sits positionally inside
   * a SAME-NAMED declared type (the 8.1/14.3 clash — javac: "already
   * defined" — for member, local, transitive, interface-member,
   * enum-member, and ANONYMOUS-BODY-enclosed shapes alike, the
   * the; sibling duplicates have disjoint spans and
   * stay legal). Such a file is wholly error-typed: every
   * extends-spelling resolution through it abstains.
   */
  private static boolean fileDeclaresEnclosedNameClash(
      SourceMetadataScannerState.SourceFile file) {
    List<SourceMetadataScannerState.TypeInfo> declarations =
        SourceMetadataScanner.typeDeclarations(file);
    for (SourceMetadataScannerState.TypeInfo outer : declarations) {
      for (SourceMetadataScannerState.TypeInfo inner : declarations) {
        if (outer != inner && outer.name().equals(inner.name())
            && outer.start() < inner.start() && inner.end() < outer.end()) {
          return true;
        }
      }
    }
    return false;
  }
  private static TypeResolution lexicalScopeType(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String level,
      String spelling,
      Set<String> inProgress) {
    List<SourceMetadataScannerState.TypeInfo> chain =
        declarationChain(scanner, file, level);
    if (chain == null) {
      return TypeResolution.abstainOf();
    }
    if (guardStackAbstains(file, chain, spelling)) {
      return TypeResolution.abstainOf();
    }
    for (int index = 1; index < chain.size(); index++) {
      SourceMetadataScannerState.TypeInfo enclosingType = chain.get(index);
      String enclosingDeclared =
          SourceMetadataScanner.typeContaining(file, enclosingType.start());
      ResolvedType direct =
          declaredMemberType(file, enclosingDeclared, spelling);
      if (direct != null) {
        return TypeResolution.hitOf(direct);
      }
      if (declaredMemberAmbiguous(file, enclosingDeclared, spelling)) {
        return TypeResolution.abstainOf();
      }
      // CR-1 interleaved (an earlier review round): at the
      // extends clause the JLS order per enclosing level is
      // member(k) > tp(k) > inherited(k) — the member consult above
      // still binds when a same-named member shadows the tp (probed
      // CR4: javac binds demo.OuterM$Tp$Path), and the tp blocks
      // every FARTHER consult (the multi-level exotic: a tp at an
      // inner level outranks a same-named member at a farther level)
      // — never falling through to an import or a package namesake
      // over the error-typed site.
      if (spellingNamesLevelTypeParameter(
              file, enclosingDeclared, spelling)) {

        return TypeResolution.abstainOf();
      }
      TypeResolution inherited = enclosingInheritedScopeType(scanner, file,
          enclosingDeclared, spelling, inProgress);
      if (inherited.abstain() || inherited.resolved() != null) {
        return inherited;
      }
      // The enclosing level's OWN SIMPLE NAME ( nested levels
      // only — a top-level level's own name flows through the
      // guarded same-CU rung): consulted AFTER the inherited member
      // (P6a/P6b inner-scope-first), with no import guard (P12/P14).
      // The DUPLICATE-encloser discipline (the earlier review on
      //) rides inside (the PMD-forced extraction — behavior
      // identical, placement documented per AGENTS).
      TypeResolution ownName =
          ownNameResolution(file, chain, index, enclosingType,
              enclosingDeclared, spelling);
      if (ownName != null) {
        return ownName;
      }
      // The BLOCK-LOCAL SHADOW at the scope TRANSITION (the earlier review
      // rounds 1+3 on): a local class named the spelling,
      // declared positionally before the occurrence, positioned
      // between this level and the next enclosing one, and IN SCOPE
      // at the occurrence (its immediately enclosing block still
      // open there — JLS 6.3), shadows the next level's members and
      // everything below (the imports and the same-CU rung). The
      // per-transition placement preserves the inner-scope order:
      // this level's members, inherited members, and own name were
      // all consulted FIRST (a nearer member preempts the outer
      // local; a closed-block local is out of
      // scope and never fires — likewise).
      if (index + 1 < chain.size()
          && bandShadows(file, chain.get(index + 1), enclosingType,
              chain.get(0).start(), spelling)) {
        return TypeResolution.abstainOf();
      }
    }
    return TypeResolution.noneOf();
  }

  /**
   * The unique DECLARED member type of the spelling on one enclosing
   * level, or NULL when none or when duplicates (the ambiguous shape
   * — the caller abstains through
   * {@link #declaredMemberAmbiguous}).
   */
  private static ResolvedType declaredMemberType(
      SourceMetadataScannerState.SourceFile file,
      String enclosingDeclared,
      String spelling) {
    List<SourceMetadataScannerState.TypeInfo> matches = new ArrayList<>();
    for (SourceMetadataScannerState.TypeInfo member
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (spelling.equals(member.name())
          && SourceMetadataScanner.typeContaining(file, member.start())
              .equals(enclosingDeclared + "$" + spelling)) {
        matches.add(member);
      }
    }
    if (matches.size() != 1) {
      return null;
    }
    return new ResolvedType(file, enclosingDeclared + "$" + spelling,
        matches.get(0).start());
  }

  /** True when the enclosing level declares DUPLICATE members of the name. */
  private static boolean declaredMemberAmbiguous(
      SourceMetadataScannerState.SourceFile file,
      String enclosingDeclared,
      String spelling) {
    int count = 0;
    for (SourceMetadataScannerState.TypeInfo member
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (spelling.equals(member.name())
          && SourceMetadataScanner.typeContaining(file, member.start())
              .equals(enclosingDeclared + "$" + spelling)) {
        count++;
      }
    }
    return count > 1;
  }

  /** One extends-clause parse: presence, implements co-clause, names. */
  private record ExtendsClause(
      boolean present, boolean implementsClause, List<String> names) {}

  /**
   * The extends-clause parse shared by the walk entry and the
   * enclosing consult (the PMD-forced extraction — behavior
   * identical): an ABSENT clause (present=false) with the implements
   * flag rides to the caller's continue-or-abstain choice; a
   * MALFORMED order or an empty slice parses present with NO names
   * (the UNIFORM empty-slice rule, the plan §2.3 — never a
   * fabricated "no hierarchy" clear); multi-name clauses flow
   * through with every name (the caller's set-beyond-first-name
   * abstention governs).
   */
  private static ExtendsClause extendsClauseOf(String header) {
    // (probed H23/IMPWLK under the pinned 17.0.21.1+2): a DIRECT
    // type-argument wildcard in EITHER clause slice is javac-rejected
    // in every supertype position ("unexpected type") — present with
    // NO names (the parse-error shape), never the typeNames-stripped
    // clean spelling a SHADOWED definite could mint over rejected
    // source. The header is literal-masked but NOT comment-stripped
    // at this site (the D3-T8 divergence) — a commented "?" abstains
    // too, the fail-safe direction.
    if (textualWildcardInClauses(header)) {
      return new ExtendsClause(true, true, List.of());
    }
    int extendsIndex = topLevelKeywordIndex(header, "extends", 0);
    boolean implementsClause = topLevelKeywordIndex(header, "implements", 0)
        >= 0;
    if (extendsIndex < 0) {
      return new ExtendsClause(false, implementsClause, List.of());
    }
    int end = clauseEnd(header, extendsIndex);
    if (end < 0 || end <= extendsIndex + "extends".length()) {
      return new ExtendsClause(true, implementsClause, List.of());
    }
    return new ExtendsClause(true, implementsClause,
        SourceMetadataScanner.typeNames(
            header.substring(extendsIndex + "extends".length(), end)));
  }

  /**
   * The item-5 shared extends-clause reader — the prologue of the
   * walk entry ({@link #levelInheritedVerdict}) and the enclosing
   * consult ({@link #enclosingInheritedScopeType}): the parsed clause
   * entries when the index owns the declaration, the textual token
   * slice otherwise (the R3 fallback). The PMD-forced extraction of
   * the item-5 facts branch (behavior identical, placement documented
   * per AGENTS).
   */
  private static ExtendsClause extendsClauseOfDeclaration(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo declaration) {
    PermitsAstIndex.TypeFacts facts = parsedFactsAt(file,
        declaration.start());
    if (facts != null) {
      return extendsClauseOfFacts(facts, declaration.kind());
    }
    String header = SourceMetadataScanner.maskStringLiterals(
        headerAtDeclaration(file, declaration.start()));
    return extendsClauseOf(header);
  }

  /**
   * The item-5 facts-first extends-clause parse — the structural
   * mirror of {@link #extendsClauseOf} (the semantics of record, not
   * the text mechanism): the javac representation fact applies (an
   * INTERFACE's extends naming rides the implements entries — its
   * {@code getExtendsClause()} is null — and the illegal interface
   * {@code implements} shape recovers with NO entries and a header
   * error, carried by the malformed arm); the header-window error
   * attribution carries the UNIFORM empty-slice rule (a parse error
   * inside the window parses present with NO names — never a
   * fabricated "no hierarchy" clear). The textual arm is the R3
   * fallback for the files the index does not own.
   */
  private static ExtendsClause extendsClauseOfFacts(
      PermitsAstIndex.TypeFacts facts, String kind) {
    if (facts.parseErrorsInHeader() > 0) {
      // The empty-slice rule: both consumers abstain on present-with-
      // no-names — the error-typed CU never flows a hierarchy clear.
      return new ExtendsClause(true, true, List.of());
    }
    boolean isInterface = "interface".equals(kind);
    // (probed IMPWLK, the 18b row): a WILDCARD- or ARRAY-bearing
    // CLASS-kind implements entry is present-but-never-admitted —
    // the same rejected-CU gate the extends entries carry below.
    // Without it the walk lane's inherited-member SHADOWED fires
    // BEFORE the implements abstention (the 4-before-4b order) over
    // javac-rejected source. Interface prefixes are exempt (their
    // implementsEntries ARE the extends list, consumed below).
    if (!isInterface
        && entriesCarryNeverAdmitted(facts.implementsEntries())) {
      return new ExtendsClause(true, true, List.of());
    }
    List<PermitsAstIndex.SupertypeEntry> ext = isInterface
        ? facts.implementsEntries() : facts.extendsEntries();
    List<PermitsAstIndex.SupertypeEntry> impl = isInterface
        ? List.of() : facts.implementsEntries();
    if (ext.isEmpty()) {
      return new ExtendsClause(false, !impl.isEmpty(), List.of());
    }
    if (entriesCarryNeverAdmitted(ext)) {
      return new ExtendsClause(true, true, List.of());
    }
    List<String> names = new ArrayList<>();
    for (PermitsAstIndex.SupertypeEntry entry : ext) {
      if (entry.extractable()) {
        names.add(entry.spelling());
      }
    }
    return new ExtendsClause(true, !impl.isEmpty(), names);
  }

  /**
   * True when any entry carries the NEVER-ADMITTED shape — a DIRECT
   * type-argument wildcard or an array, javac-rejected in every
   * supertype position at attribution time (probed H23/IMPWLK under
   * the pinned 17.0.21.1+2). Shared by the facts arm's two gates
   * (the extends entries and the class-kind implements entries —
   * the REFACTOR dedup of the CR4 batch-2 twin loops): the clause
   * then reads present with NO names (the parse-error shape), even
   * beside a live sibling — the javac-rejected shape never silently
   * drops behind one, and both consumers abstain so the error-typed
   * CU never flows a hierarchy clear.
   */
  private static boolean entriesCarryNeverAdmitted(
      List<PermitsAstIndex.SupertypeEntry> entries) {
    for (PermitsAstIndex.SupertypeEntry entry : entries) {
      if (entry.wildcardPresent() || entry.arrayPresent()) {
        return true;
      }
    }
    return false;
  }

  /**
   * The ENCLOSING level's single-level inherited member of the
   * spelling (P8/P11b): the enclosing level's superclass is resolved
   * through the same full-universe consult (recursion-guarded — the
   * same-CU rung and the nested own-name check,, apply to it
   * alike) and its DIRECT members of the spelling checked; the
   * deeper-hierarchy abstention applies when the resolved superclass
   * has its own clauses and no declared member of the name; the
   * empty-slice rule is UNIFORM (an extends clause slicing to no
   * name abstains — the deliberate divergence from the reference's
   * noneOf-continue).
   */
  // Package-private (the redo's direct-cell pair — visibility only,
  // the declarationPrefixForModifiers precedent): the enclosing
  // consult's own-edges gate is pinned at the predicate itself.
  static TypeResolution enclosingInheritedScopeType(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String enclosingDeclared,
      String spelling,
      Set<String> inProgress) {
    // The item-20 / B9 POSITIONAL header read (mirroring the
    // walk entry): the level is located by its UNIQUE render match;
    // ambiguous or missing ⇒ ABSTAIN, fail-closed — never the
    // name-based first-match header over a literal-$ collision. The
    // maskStringLiterals wrapper is preserved; the comment-stripping
    // divergence is.
    List<SourceMetadataScannerState.TypeInfo> enclosingChain =
        declarationChain(scanner, file, enclosingDeclared);
    if (enclosingChain == null || enclosingChain.isEmpty()) {
      return TypeResolution.abstainOf();
    }
    // The shared extends-clause prologue (the PMD-forced extraction —
    // behavior identical, shared with the walk entry): an ABSENT clause
    // continues when the header is implements-free; the
    // empty/malformed/multi-name and implements-clause shapes all
    // abstain (the UNIFORM empty-slice rule, the plan §2.3). The
    // item-5 FACTS-FIRST read: the parsed clause entries replace
    // the token slice; the textual arm is the R3 fallback (the shared
    // reader, extendsClauseOfDeclaration).
    ExtendsClause clause = extendsClauseOfDeclaration(file,
        enclosingChain.get(0));
    if (!clause.present()) {
      return clause.implementsClause()
          ? TypeResolution.abstainOf() : TypeResolution.noneOf();
    }
    if (clause.names().isEmpty() || clause.names().size() > 1
        || clause.implementsClause()) {
      return TypeResolution.abstainOf();
    }
    TypeResolution superResolution = fullUniverseTypeFile(scanner, file,
        enclosingDeclared, clause.names().get(0), inProgress);
    if (superResolution.abstain() || superResolution.resolved() == null) {
      return TypeResolution.abstainOf();
    }
    ResolvedType resolved = superResolution.resolved();
    // The CYCLIC-PAIR guard (item 12 / B3): the resolved
    // superclass extending the ENCLOSING level back makes the pair
    // error-typed ("cyclic inheritance involving Top.Outer", the
    // R351-12 receipt) — checked BEFORE the kind/permits gates and
    // the member consult, mirroring the walk edge's 539→549 order
    // (the 4-before-4b discipline presumes a LEGAL hierarchy; a cyclic
    // CU has none). The walk entry's in-progress set rides through
    // (the same recursion guard the walk-edge consult threads).
    if (cyclicPairWithOccurrence(scanner, file, enclosingDeclared,
        resolved, inProgress)) {
      return TypeResolution.abstainOf();
    }
    // The ENCLOSING-EDGE kind and sealed-permits gates (the earlier review
    // on) plus the item-5 non-sealed gate: the
    // enclosing level's superclass edge obeys the same rules as the
    // walk's occurrence edge — an incompatible kind pairing, a sealed
    // superclass whose permits clause does not list the ENCLOSING
    // level, or a non-sealed enclosing level over a non-sealed
    // superclass, makes the enclosing hierarchy error-typed and the
    // inherited member unverifiable (the PMD-forced extraction —
    // behavior identical, shared with the walk edge).
    if (!edgeKindPermitsAdmit(scanner, file, enclosingDeclared,
        resolved, inProgress)) {
      return TypeResolution.abstainOf();
    }
    // The own-edges gate (probed: Mid extends FinalBase — the
    // resolved superclass is error-typed and its member cannot mint
    // a hit over rejected source; the H26 class). The IMMEDIATE-EDGE
    // form, shared with the walk lane's hit-path gate: the
    // resolved's own single extends name resolved and gated; an
    // ABSTAINING resolution keeps the historical discipline (the
    // qualified-head residual — never the abstention-reject). Runs
    // unconditionally before the member read; the null-guarded copy
    // of the threaded set bounds the arc.
    if (enclosingOwnEdgeAbstains(scanner, resolved, inProgress)) {
      return TypeResolution.abstainOf();
    }
    List<SourceMetadataScannerState.TypeInfo> members =
        directMembersOf(resolved.file(), resolved.declaredName(),
            resolved.declarationStart(), spelling);
    if (members.size() > 1) {
      return TypeResolution.abstainOf();
    }
    if (members.isEmpty()) {
      // The deeper-hierarchy abstention, parsed clause presence first
      // (an earlier round's finding): the shared
      // deeperHierarchyAbstains reader — an escaped keyword
      // (JLS 3.3) still declares a further hierarchy and the
      // unenumerable inherited set abstains (the RED receipt: the
      // literal read missed it and the outward rung selected the
      // same-package namesake — the false-DEFINITE direction); the
      // D3-T8 comment-stripping sweep (the the review's finding
      // 1: an `/* extends X */` comment never fabricates a phantom
      // clause) rides in the reader's textual arm.
      if (deeperHierarchyAbstains(resolved)) {
        return TypeResolution.abstainOf();
      }
      return TypeResolution.noneOf();
    }
    if (!InheritedSuperclassResolution.isInheritedIntoPackage(
        scanner, resolved.file(), members.get(0), file.packageName())) {
      return TypeResolution.noneOf();
    }
    return TypeResolution.hitOf(new ResolvedType(resolved.file(),
        resolved.declaredName() + "$" + spelling,
        members.get(0).start()));
  }

  /**
   * The T-5 single-static TYPE import consult for one extends
   * spelling: every name-matched well-formed prefix is
   * kind-consulted (the in-progress guard threaded — the recursion
   * edge becomes the abstention); ANY malformed static import in
   * the file (name-independent, R18-5) or ANY UNKNOWN kind
   * ABSTAINS — order-independent fail-closed, a deliberate
   * divergence from the reference's first-match form (an UNKNOWN
   * sibling makes the CU unverifiable: either it names a member
   * (legal) or its line errors (uncompilable) — the binding cannot
   * be proven over it); TWO TYPE decisions ABSTAIN when their
   * carried DECLARATION identities are DISTINCT (the P-k15
   * ambiguity) and COLLAPSE when EQUAL (the the,
   * P-k28-extends); the surviving TYPE decision runs the
   * co-presence conflict checks (the SENSOR MANDATE: the ladder's
   * whitespace-tolerant {@code singleTypeImportFqns} and
   * {@code sameFileTopLevelNamesake}, never the legacy space-blind
   * scans) — every single-type import of the spelling must resolve
   * to the SAME declaration identity as the decision's member
   * (P-k18/probe G: the LEGAL duplicate, extended at to
   * the different-qualifier mixed pair, P-k29), else ABSTAIN
   * (P-k2a's class — DIFFERENT types); a same-CU top-level
   * namesake ABSTAINS (P-k3: a top-level namesake can never be the
   * member type); the CARRIED declaration answers the hit (the
   * R11-6 actual-declaring-type semantics, computed once inside
   * the kind consult former
   * second lookup); all NON_TYPE ⇒ the fall-through (noneOf).
   */
  private static TypeResolution singleStaticTypeImportResolution(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String spelling,
      Set<String> inProgress) {
    if (!WildcardBindingResolution.malformedStaticImportReasons(file)
        .isEmpty()) {
      return TypeResolution.abstainOf();
    }
    boolean unknown = false;
    List<WildcardBindingSuppliers.KindDecision> typeDecisions =
        new ArrayList<>();
    for (String prefix : WildcardBindingResolution
        .wellFormedSingleStaticPrefixes(file, spelling)) {
      WildcardBindingSuppliers.KindDecision decision =
          WildcardBindingSuppliers.singleStaticImportKindDecisionResolving(
              scanner, file, prefix, spelling, inProgress);
      if (decision.kind() == WildcardBindingSuppliers.StaticImportKind.UNKNOWN) {
        unknown = true;
      } else if (decision.kind()
          == WildcardBindingSuppliers.StaticImportKind.TYPE) {
        typeDecisions.add(decision);
      }
    }
    if (unknown) {
      return TypeResolution.abstainOf();
    }
    // The fold ( the plan §9c): TWO TYPE
    // decisions collapse when they carry the SAME declaration
    // identity (P-k28-extends: `import static p.Parent.Base;` +
    // `import static p.Child.Base;` name the one member); DISTINCT
    // identities abstain (the P-k15 ambiguity).
    long distinctDeclarations = typeDecisions.stream()
        .map(WildcardBindingSuppliers.KindDecision::declaration)
        .distinct().count();
    if (typeDecisions.size() > 1 && distinctDeclarations > 1) {
      return TypeResolution.abstainOf();
    }
    if (typeDecisions.size() >= 1) {
      WildcardBindingSuppliers.KindDecision decision = typeDecisions.get(0);
      // The co-presence conflict check (the SENSOR MANDATE), now
      // identity-based: every scanned single-type import of the
      // spelling must resolve to the SAME declaration as the kind
      // decision's member (P-k29: the mixed pair naming the one
      // inherited member proceeds); a null resolution or a distinct
      // identity abstains fail-closed (P-k2a's class — DIFFERENT
      // types).
      List<String> scanned = WildcardBindingResolution
          .singleTypeImportFqns(file, spelling);
      // A single-type-shaped sentinel's name is unrecoverable — the
      // co-presence conflict check cannot see a duplicate it drops,
      // so the sentinel itself abstains fail-closed.
      if (WildcardBindingResolution.singleTypeShapedSentinelPresent(file)) {
        return TypeResolution.abstainOf();
      }
      for (String fqn : scanned) {
        if (!decision.declaration()
            .equals(resolveDotted(scanner, fqn))) {
          return TypeResolution.abstainOf();
        }
      }
      if (RegistrationCallSiteTextualScanning.sameFileTopLevelNamesake(
          file, spelling)) {
        return TypeResolution.abstainOf();
      }
      // The carried declaration REPLACES the former
      // staticImportMemberResolution lookup (the the perf
      // finding: the kind decision already resolved the superclass
      // — the extends arm consumes it, never re-resolving).
      return TypeResolution.hitOf(decision.declaration());
    }
    return TypeResolution.noneOf();
  }

  /**
   * CR-1 (an earlier review round, the plan §8): true when
   * the extends spelling names a TYPE PARAMETER of the given level —
   * its own clause is in scope at its extends clause (probed CR2;
   * the enclosing levels' clauses are consulted by the per-level
   * interleave in {@link #lexicalScopeType}, probed CR3) — or when
   * the clause set is UNESTABLISHABLE (an unparsable clause, a
   * LOCAL level — its chain cannot be proven, an AMBIGUOUS name
   * match — every matching declaration is checked, fail closed):
   * the resolution must ABSTAIN, never resolving the spelling over
   * the error-typed site. A level whose declaration is not found is
   * behaviorally EMPTY (the third-state precedent — unreachable for
   * declared levels under containment).
   */
  private static boolean spellingNamesLevelTypeParameter(
      SourceMetadataScannerState.SourceFile file,
      String level,
      String spelling) {
    String masked = SourceMetadataScannerFileExtracts.of(file)
        .literalMaskedSource();
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (!SourceMetadataScanner.typeContaining(file, type.start())
          .equals(level)) {
        continue;
      }
      // Merge of +: the blanket LOCAL abstain is NARROWED.
      //'s cells pin javac-correct HITs for local levels whose
      // in-scope type parameters do NOT name the spelling (the
      // different-method control r4c-4: javac binds the top-level;
      // the local own-name shape CR-1a: javac binds the local). The
      // local level's own clause is checked the same as any level's;
      // the METHOD-scope parameters and the enclosing chain are
      // covered by's guard stack (ownClauseShadows /
      // bandMethodParamsShadow) and the per-level interleave. The
      // LADDER's local-class guard (the plan 2.1,'s loop) still
      // collects the walk-level abstention, so's local-extends
      // seam cell is unaffected.
      Set<String> names =
          JavacTypeParameterClause.typeClauseNames(masked, type);
      if (names == null || names.contains(spelling)) {
        return true;

      }
    }
    return false;
  }

  /**
   * The SAME-CU rung : the occurrence file's own TOP-LEVEL
   * declarations of the spelling resolve ABOVE the single-type
   * imports (JLS 6.4.1 — same-CU types and inherited members outrank
   * single-type imports; the P1/P9 javap receipts), closing the
   * registered residual that a same-CU top-level superclass never
   * resolved. Nested declarations never match ({@link #isNested} —
   * the level's own members are P6-out-of-scope at its extends
   * clause; enclosing members are the lexical rung's, which runs
   * FIRST and wins per the P9 inner-scope receipt).
   *
   * <p>Self-matches are structurally UNREACHABLE: the lexical rung's
   * GENERALIZED CYCLIC guard (upstream, probes D/E/F) abstains every
   * spelling equal to the occurrence level's own simple name before
   * this rung runs. The LITERAL-${@code $} BINARY-NAME COLLISION is
   * its own error shape: a top-level type literally
   * named {@code Top$Usage} renders string-equal to a NESTED
   * {@code Top.Usage}'s {@code $}-form render — javac rejects the
   * pair ("duplicate class", the binary names coincide) — so the
   * rung ABSTAINS when the match FQN equals a NESTED MEMBER
   * declaration's rendered containment; a LOCAL declaration's
   * {@code $}-ordinal render carries no binary-name identity (javac
   * renames the local's binary form, the probe — the pair is
   * LEGAL), so local and locally-enclosed declarations are skipped;
   * with no nested namesake the hit is javac-correct and flows.
   *
   * <p>The guard order:
   * <ol>
   * <li>empty ⇒ noneOf (fall through to the import consult);
   * <li>duplicates ⇒ ABSTAIN (illegal Java, the R11-2 count
   *     discipline — every match renders the same package-qualified
   *     FQN, so the comparisons below stay well-defined);
   * <li>a single-type import of the spelling naming a type OTHER
   *     than the match FQN ⇒ ABSTAIN (the JLS 7.5.1 clash makes the
   *     CU error-typed — javac: "already defined in this compilation
   *     unit"; imports EQUAL to the match FQN are the P13 self-import
   *     exemption, legal). A blank-package matchFqn is bare while
   *     every {@code importedTypes} entry is dotted (the
   *     {@code endsWith("." + simpleType)} filter excludes
   *     one-segment captures), so the exemption cannot fire there —
   *     the fail-closed direction holds by construction, and the
   *     javac-illegal one-segment {@code import Base;} line is
   *     invisible to the guard (the registered residual, the
   *     safe direction). Extractor (the earlier review on,
   *     superseding the the): the
   *     identifier-aware {@code singleTypeImportFqns} view —
   *     {@code $}-names captured (the legacy extractor was
   *     {@code $}-blind), static/on-demand/one-segment excluded; a
   *     well-formed single-static entry of the spelling is consumed
   *     above this rung by the T-5 kind-aware consult (- the
   *     R10-9 interim's replacement; a TYPE entry resolves to a hit
   *     there, UNKNOWN/malformed abstain - only an all-NON_TYPE
   *     fall-through reaches this rung beside a same-CU type, the
   *     javac-legal shape);
   * <li>a same-package other-CU top-level namesake ⇒ ABSTAIN (the
   *     JLS 7.6 duplicate-class error; the helper's real-path
   *     own-file exclusion keeps an aliased declared root of the
   *     own file from firing);
   * <li>else HIT.
   * </ol>
   *
   * <p>NO static-on-demand guard (P15): same-CU types are never
   * displaced by an import — the single forms clash error-typed
   * (JLS 7.5.1/7.5.3, TYPE-kind scoped) and the on-demand forms
   * never shadow a same-CU type (JLS 6.4.1 with 7.5.2/7.5.4); the
   * hit is javac-correct for both type-kind and value-kind on-demand
   * holders.
   */
  private static TypeResolution resolveSameCompilationUnitUnique(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String level,
      String spelling,
      boolean implementsContext) {
    List<SourceMetadataScannerState.TypeInfo> matches = new ArrayList<>();
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(file)) {
      // an earlier review pass established: a LOCAL class is never a top-level
      // type — in an implicit-class file a method-local namesake has
      // no enclosing declaration span (isNested false) and would
      // count as the top-level match, abstaining a valid imported
      // superclass (the local is out of scope at any other
      // top-level extends clause).
      if (spelling.equals(type.name()) && !isNested(file, type)
          && !SourceMetadataScannerTextLayer13.isLocalType(file, type)) {
        matches.add(type);
      }
    }
    if (matches.isEmpty()) {
      return TypeResolution.noneOf();
    }
    String matchFqn = SourceMetadataScanner.typeContaining(
        file, matches.get(0).start());
    if (matches.size() > 1) {
      return TypeResolution.abstainOf();
    }
    // The guard tail (the PMD-forced extraction — behavior
    // identical, placement documented per AGENTS).
    if (rungGuardsAbstain(scanner, file, level, spelling, matches,
        matchFqn, implementsContext)) {
      return TypeResolution.abstainOf();
    }
    return TypeResolution.hitOf(new ResolvedType(file, matchFqn,
        matches.get(0).start()));
  }

  /**
   * The rung's post-match guard tail: the identifier-aware
   * single-type-import clash view (the earlier review on — the
   * legacy extractor was $-blind), the same-package namesake
   * co-presence (7.6), the literal-$ binary-name collision (locals
   * skipped — javac renames their binary forms), the M-2 health gate
   * on the uniqueness-dependent hit (— the precedent;
   * the import-based definite exits are untouched per the the plan
   * the), the KIND gate (— an extends clause
   * names a CLASS from a class level and an INTERFACE from an
   * interface level; every other pairing, and an unresolvable
   * occurrence level, abstains), and the FINAL gate (item 10 —
   * the resolved match's prefix carrying {@code final} is error-typed,
   * sharing the kind gate's implements-context skip).
   *
   * <p>NULL-CHAIN RECEIPT (the implementation round's HIGH-2 sweep,
   * verification note): the chain dereference below is safe by
   * CONSULT ORDER — the lexical rung abstains a null (ambiguous)
   * chain before this rung is reached, so a null never flows here;
   * a reordering of the consults must re-establish that or add the
   * null check.
   */
  private static boolean rungGuardsAbstain(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String level,
      String spelling,
      List<SourceMetadataScannerState.TypeInfo> matches,
      String matchFqn,
      boolean implementsContext) {
    // A single-type-shaped sentinel's name is unrecoverable — the
    // clash guard cannot see a competing import it drops, so the
    // sentinel itself abstains fail-closed.
    if (WildcardBindingResolution.singleTypeShapedSentinelPresent(file)) {
      return true;
    }
    for (String importedName :
        WildcardBindingResolution.singleTypeImportFqns(file, spelling)) {
      if (!importedName.equals(matchFqn)) {
        return true;
      }
    }
    if (!samePackageTopLevelNamesakes(scanner, file, spelling).isEmpty()) {
      return true;
    }
    // The CROSS-CU binary-name collision (the earlier review on
    //, promoting the registered residual): a same-package
    // declaration in ANOTHER file rendering to the match FQN
    // collides in binary names ("duplicate class", the r6-2
    // receipt) — never legal, always abstains. The own file's
    // nested collision is the guard below; locals are skipped
    // (javac renames their binary forms).
    if (crossCuBinaryCollision(scanner, file, matchFqn)) {
      return true;
    }
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (isNested(file, type) && !locallyEnclosedOrFact(file, type)
          && matchFqn.equals(SourceMetadataScanner.typeContaining(
              file, type.start()))) {
        return true;
      }
    }
    if (!declaredUniverseHealthy(scanner)) {
      return true;
    }
    List<SourceMetadataScannerState.TypeInfo> occurrenceChain =
        declarationChain(scanner, file, level);
    // The item-19 / B8 compact-unit block-local shadow: with a
    // SIZE-ONE chain (the implicit-class file's local occurrence —
    // the implicit class has no declaration) the band guards never
    // run (they need an enclosing level); a block-local of the
    // spelling IN SCOPE at the occurrence (its immediately enclosing
    // block still open there, the B2 switch-group cap composing)
    // shadows the rung's top-level match in javac (JLS 6.4.1; the
    // i19b receipt: the local wins) — ABSTAIN, never bind the member
    // over it. Multi-level chains stay with the band guards
    // (pre-existing); chain levels named the spelling are the
    // own-name candidates, never sibling shadows (the cell-8a
    // discipline). The chain is computed ONCE here and shared with
    // the kind gate below (the perf fold of the pre-push review).
    if (blockLocalShadowsOccurrence(occurrenceChain, file, spelling)) {
      return true;
    }
    // The D3 implements-context variant: the kind gate is
    // EXTENDS-specific; an implements clause legally binds the
    // class↔interface pairing, so the consult skips ONLY this gate
    // (an unresolvable occurrence level still abstains).
    if (occurrenceChain == null) {
      return true;
    }
    if (implementsContext) {
      return occurrenceChain.isEmpty();
    }
    // The item-10 final gate (B1) rides the kind gate's
    // implements-context skip (a final target of an implements clause
    // is the registered kind-gaps family; javac rejects the CU on the
    // kind pairing first).
    return occurrenceChain.isEmpty()
        || !compatibleSuperclassKind(occurrenceChain.get(0).kind(),
            matches.get(0).kind())
        || superclassIsFinal(file, matches.get(0).start());
  }

  /**
   * True when the resolved superclass's SEALED permits clause admits
   * the occurrence level (the earlier review on): a sealed class
   * whose positional permits clause does not list the occurrence's
   * simple name is error-typed (the r7-2/r7-3 receipts). A sealed
   * superclass OMITTING the clause infers its permitted subclasses
   * and admits only when EVERY same-CU canonical direct subtype is
   * legal (item 1); a MALFORMED clause rejects before either
   * branch (item 6); a non-sealed superclass rejects any
   * explicit clause (the r16-3 receipt) and otherwise flows. Same-file
   * only — a cross-file sealed hierarchy's permits check rides the
   * same-package consult's registered kind-gaps family.
   */
  private static boolean sealedPermitsOccurrence(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String level,
      ResolvedType resolved,
      Set<String> inProgress) {
    // The item-6 comment-routing fix: ONE header,
    if (!samePhysicalFile(resolved.file(), file)) {
      return true;
    }
    // The item-3 FACTS-FIRST gate: when the parse-only index owns
    // the superclass's file, every boundary read is STRUCTURAL; the
    // textual path is the R3 fallback (the PMD-forced split of the two
    // arms — behavior identical, placement documented per AGENTS).
    PermitsAstIndex.TypeFacts facts = parsedFactsAt(resolved.file(),
        resolved.declarationStart());
    if (facts != null) {
      return indexOwnedPermitsOccurrence(scanner, file, level, resolved,
          inProgress, facts);
    }
    return textualPermitsOccurrence(scanner, file, level, resolved,
        inProgress);
  }

  /**
   * The item-3 index-owned arm of the permits gate: every boundary
   * read is STRUCTURAL — the malformed decline rides the
   * empty-identifier/ErroneousTree entry flags AND the header-window
   * parse-error attribution (plan §4: an error inside the declaration's
   * header window makes every clause read malformed — the
   * unbalanced-paren decline; an error elsewhere in the unit never
   * poisons the window); the clause presence is the parsed permits list
   * itself (a {@code permits.Base} in-slice package reference parses as
   * a TYPE and never produces entries); the modifier reads are the
   * ModifiersTree flags; the entry list is the permits spellings.
   */
  private static boolean indexOwnedPermitsOccurrence(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String level,
      ResolvedType resolved,
      Set<String> inProgress,
      PermitsAstIndex.TypeFacts facts) {
    if (facts.parseErrorsInHeader() > 0
        || facts.permits().stream().anyMatch(
            PermitsAstIndex.PermitsEntry::malformed)) {
      return false;
    }
    if (!facts.sealed()) {
      return facts.permits().isEmpty();
    }
    if (facts.permits().isEmpty()) {
      return inferredPermitsAdmit(scanner, file, level, resolved,
          inProgress);
    }
    List<String> permitted = facts.permits().stream()
        .map(PermitsAstIndex.PermitsEntry::spelling).toList();
    if (!extendingDeclarationHasSealedModifier(file, level)) {
      return false;
    }
    return permitsListAdmits(scanner, permitted, level, file,
        resolved, inProgress)
        && explicitPermitsCoverSiblings(scanner, file, level,
            resolved, permitted, inProgress);
  }

  /**
   * The R3 textual arm of the permits gate — the pre- behavior,
   * unchanged, serving exactly the files the parse-only index does not
   * own (unparseable units, implicit-class compact files,
   * containment-guard fallbacks). The comment-stripped FIRST then
   * literal-masked superHeader (both offset-preserving) feeds every
   * textual read — a REAL comment-separated clause
   * (`permits /* c *&; Usage`) routes through the EXPLICIT branch
   *.
   */
  private static boolean textualPermitsOccurrence(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String level,
      ResolvedType resolved,
      Set<String> inProgress) {
    String superHeader = SourceMetadataScanner.maskStringLiterals(
        SourceMetadataScanner.stripComments(
            headerAtDeclaration(resolved.file(),
                resolved.declarationStart())));
    int permitsIndex = positionalPermitsIndex(superHeader, 0);
    // The item-6 malformed-explicit-clause gate: a boundary-clean
    // `permits` whose stripped follower is neither a name, a package
    // reference, nor a real clause (`permits {`) is a MALFORMED
    // explicit clause — javac rejects it on a sealed superclass (the
    // R351-6 receipt: "<identifier> expected") AND on a non-sealed one
    // (the R351-F6 receipt: "invalid permits clause (class must be
    // sealed)") — the gate rejects BEFORE either branch, never
    // inferring permits from it.
    if (malformedPermitsIndex(superHeader, 0) >= 0) {
      return false;
    }
    if (!superclassIsSealed(resolved.file(),
        resolved.declarationStart())) {
      // an earlier review pass established: a permits clause on a NON-sealed
      // superclass is error-typed (the r16-3 receipt: "invalid
      // permits clause") — the explicit branch rejects. The
      // comment-stripped prefix (the fresh-eyes HIGH-2 fix): a
      // `/* sealed */` comment never reads as the modifier.
      return permitsIndex < 0;
    }
    if (permitsIndex < 0) {
      // A sealed superclass OMITTING the permits clause infers its
      // permitted subclasses from the same-file CANONICAL
      // declarations (JLS 8.1.6, the r11-2 javac receipt: "local
      // classes must not extend sealed classes") — a LOCAL class is
      // never a canonical subclass and never inferred-permitted.
      // A NON-sealed header (no permits, no sealed modifier) flows.
      // The the sealed MODIFIER lives in the
      // declaration PREFIX (headerAtDeclaration starts at the class
      // keyword and never sees it — the same lesson as 
      // modifier gate), so the prefix is checked (comment-stripped,
      // the fresh-eyes HIGH-2 fix).
      if (!superclassIsSealed(resolved.file(),
          resolved.declarationStart())) {
        return true;
      }
      // the earlier review + the item-1 sweep: the inferred
      // permits admit only CANONICAL subclasses — the extending
      // declaration must carry the sealed-hierarchy modifier (the
      // r13-a receipt: "sealed, non-sealed or final modifiers
      // expected") and must not be local or LOCALLY ENCLOSED (the
      // r13-c receipt: a member of a local class has no canonical
      // name), and EVERY other same-CU canonical direct subtype is
      // validated the same way (the R351-1 receipt: a plain sibling
      // errors the whole hierarchy).
      return inferredPermitsAdmit(scanner, file, level, resolved,
          inProgress);
    }
    int extendsIndex = topLevelKeywordIndex(superHeader, "extends", 0);
    int end = extendsIndex < 0
        ? superHeader.length()
        : clauseEnd(superHeader, extendsIndex);
    if (end < 0 || end <= permitsIndex) {
      end = superHeader.length();
    }
    int close = Math.min(end, superHeader.length());
    if (permitsIndex >= close) {
      return true;
    }
    // The SEALED-SUBCLASS MODIFIER requirement (an earlier review
    // round's javac receipt: "sealed, non-sealed or final modifiers
    // expected"), decided per-kind through
    // extendingDeclarationHasSealedModifier's matrix (thread
    // 5052243161): classes accept final, sealed, or non-sealed;
    // INTERFACES require sealed or non-sealed (final is
    // javac-rejected there, JLS 9.1.1.4); records and enums carry
    // implicit final and read TRUE unconditionally. The extending
    // declaration's header is the occurrence level's own.
    if (!extendingDeclarationHasSealedModifier(file, level)) {
      return false;
    }
    // The fresh-eyes hoist: the entry list is computed ONCE (the
    // duplicated typeNames slice was behavior-identical churn from the
    // item-3 signature change).
    // parity: a DIRECT type-argument wildcard in
    // a permits entry is javac-rejected (
    // w9); typeNames strips the arguments, so the entry would reduce
    // to a clean name — the same depth-1 gate as
    // permitsEntryAdmitsSupertype's own slice.
    if (permitsSliceWildcardPresent(superHeader,
        permitsIndex + "permits".length(), close)) {
      return false;
    }
    List<String> permitted = SourceMetadataScanner.typeNames(
        superHeader.substring(permitsIndex + "permits".length(), close));
    return permitsListAdmits(scanner, permitted,
        level, file, resolved, inProgress)
        && explicitPermitsCoverSiblings(scanner, file, level, resolved,
            permitted, inProgress);
  }

  /**
   * The item-1 EXPLICIT-branch reverse check: every same-CU
   * canonical direct subtype must be LISTED — JLS 8.1.6 is
   * bidirectional (javac rejects an unlisted extender: "class is not
   * allowed to extend sealed class ... as it is not listed in its
   * permits clause"). The sibling enumeration mirrors the inferred
   * sweep: local/anonymous-contained namers reject regardless of
   * listing (the r11-2/r13-c bars), kind-ILLEGAL namers reject (the
   * R351-F5 pairing), and every LEGAL namer must be admitted by some
   * entry (`permitsEntryMatches`).
   */
  private static boolean explicitPermitsCoverSiblings(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String level,
      ResolvedType resolved,
      List<String> permitted,
      Set<String> inProgress) {
    String pkg = file.packageName();
    String packagePrefix = pkg.isBlank() ? "" : pkg + ".";
    List<String> enclosingRenders = enclosingRendersOf(resolved);
    return everyNamingSiblingAdmits(scanner, file, level, resolved,
        inProgress,
        type -> permitted.stream().anyMatch(
            entry -> permitsEntryMatches(file,
                SourceMetadataScanner.typeContaining(file,
                    type.start()),
                packagePrefix, enclosingRenders, entry)));
  }

  /**
   * The enclosing-declaration renders of one resolved superclass (the
   * member-entry resolution readings; the PMD-forced extraction from
   * {@link #permitsListAdmits} — behavior identical).
   */
  private static List<String> enclosingRendersOf(ResolvedType resolved) {
    List<String> enclosingRenders = new ArrayList<>();
    enclosingRenders.add(SourceMetadataScanner.typeContaining(
        resolved.file(), resolved.declarationStart()));
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(resolved.file())) {
      if (type.start() < resolved.declarationStart()
          && resolved.declarationStart() < type.end()) {
        enclosingRenders.add(
            SourceMetadataScanner.typeContaining(resolved.file(),
                type.start()));
      }
    }
    return enclosingRenders;
  }

  /**
   * The shared edge gates (the PMD-forced extraction from the walk
   * edge's {@code firstNameVerdict} and the enclosing edge's {@code
   * enclosingInheritedScopeType} — behavior identical): the KIND
   * pairing (an unresolvable occurrence level, or a
   * class/interface pairing javac rejects — an earlier review
   * round's javac probes), the SEALED-PERMITS
   * admission (an earlier round — a sealed
   * superclass whose permits clause does not list the occurrence
   * level), and the item-5 NON-SEALED gate (an occurrence
   * carrying `non-sealed` over a superclass that is NOT sealed — the
   * R351-5 receipt), with the D3-T1 consult: a kind-gated resolved
   * SEALED implements superinterface satisfies it too (the
   * probes21-t1 receipt). RESIDUALS (registered on): an
   * ABSTAINING implements name fails CLOSED (the T-4 qualified
   * family); the superinterface's own permits list is not
   * consulted.
   * <p>The D3-T1 disjunct sentence, restated for the D5-1
   * whole-clause gate: a sealed direct superinterface satisfies the
   * disjunct only when the occurrence's ENTIRE implements clause
   * validates — every entry resolved to an interface-kind
   * declaration (a class anywhere in the clause is javac "interface
   * expected here", the probe receipts) and no
   * entry abstained or resolved to nothing (fail-closed).
   */
  private static boolean edgeKindPermitsAdmit(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String level,
      ResolvedType resolved,
      Set<String> inProgress) {
    List<SourceMetadataScannerState.TypeInfo> occurrenceChain =
        declarationChain(scanner, file, level);
    // NULL on an ambiguous render (the literal-$ collision family)
    // fails CLOSED — never a dereference (the implementation round's
    // HIGH-2: the extraction replaced declarationKind's never-null
    // first-match read; the pre-existing same-class sites are swept
    // below).
    if (occurrenceChain == null || occurrenceChain.isEmpty()
        || !compatibleSuperclassKind(occurrenceChain.get(0).kind(),
            typeKind(resolved))) {
      return false;
    }
    // The item-10 final gate (B1): a final CLASS superclass is
    // error-typed ("cannot inherit from final Base", R351-10) — the
    // modifier read from the RESOLVED superclass's declaration prefix
    // (the same comment-stripped, masked window the sealed read uses);
    // covers BOTH edges this consult serves (the walk entry and the
    // enclosing edge — an extends target that is final is error-typed
    // regardless of a co-present implements clause).
    if (superclassIsFinal(resolved.file(),
        resolved.declarationStart())) {
      return false;
    }
    if (!sealedPermitsOccurrence(scanner, file, level, resolved,
        inProgress)) {
      return false;
    }
    // The comment-stripped prefix (the fresh-eyes HIGH-2 fix): a
    // `/* sealed */` comment never reads as the modifier. The D3-T1
    // consult: an occurrence carrying
    // `non-sealed` is satisfied by a sealed direct supertype of ANY
    // clause — the EXTENDS target OR a kind-gated resolved
    // implements superinterface (the the review's load-bearing
    // disjunct). RESIDUAL (registered on, the T-4 qualified
    // family): an ABSTAINING implements name fails CLOSED — the
    // sealed-ness of that supertype is unestablishable; a
    // qualified `implements Top.I` over-declines. The
    // superinterface's own permits list is not consulted.
    return !extendingDeclarationIsNonSealed(file, level)
        || superclassIsSealed(resolved.file(),
            resolved.declarationStart())
        || occurrenceHasSealedSuperinterface(scanner, file, level,
            occurrenceChain.get(0), inProgress);
  }

  /**
   * The D3-T1 implements consult (the earlier review thread #4994040685):
   * true when the occurrence's implements clause names a RESOLVED,
   * KIND-COMPATIBLE, SEALED direct superinterface — and, since the
   * D5-1 gate (#4994754618), EVERY clause entry must
   * validate first: a CLASS anywhere in the clause is javac
   * "interface expected here" (the probe receipts,
   * order-independent) and rejects the whole consult; an abstaining
   * or unresolvable name fails CLOSED even after a sealed interface
   * validated (the R351-R7-3 receipt — javac "cannot find symbol";
   * the classpath-shape over-decline is the registered T-1
   * residual family). The occurrence header is the comment-stripped,
   * literal-masked {@code headerAtDeclaration} read (the
   * siblingNamingKind discipline — an in-comment `implements` never
   * mis-slices); the names resolve via the FIVE-argument consult
   * (the walk entry's guard set — never the 4-arg wrapper); a sealed
   * CLASS named in an implements clause is kind-INCOMPATIBLE with
   * the occurrence and must not satisfy (the pairing rule).
   */
  private static boolean occurrenceHasSealedSuperinterface(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String level,
      SourceMetadataScannerState.TypeInfo occurrence,
      Set<String> inProgress) {
    // The item-6 M3 sweep (the fresh-eyes finding): the parsed
    // implements ENTRIES replace the masked-header token slice — an
    // annotated implements entry (invisible to the tokenizer as the
    // unresolvable "@Deprecated I" token) is REAL to javac; the
    // sibling-side twin (siblingClauseKindsClean) took the same read
    // at item 4. The kind-pairing preserves PARITY, not emptiness: an
    // interface occurrence's implementsEntries DO carry its extends
    // list in the javac representation, but the TEXTUAL arm reads the
    // source's `implements` keyword — absent on an interface — so the
    // facts arm reads List.of() for interface occurrences to mirror
    // it. Registered-family residual: a
    // non-sealed INTERFACE occurrence extending a sealed interface
    // over-declines here (javac admits it) — the safe direction; the
    // plan-§4 error-attribution rule: a parse error inside the
    // occurrence's header window declines (this gate feeds a
    // DISJUNCTION — false is the over-decline). The textual arm is
    // the R3 fallback.
    PermitsAstIndex.TypeFacts facts = parsedFactsAt(file,
        occurrence.start());
    List<String> names;
    if (facts != null) {
      if (facts.parseErrorsInHeader() > 0) {
        return false;
      }
      //: a never-admitted entry (wildcard or array) makes the
      // whole clause javac error-typed — the gate fails CLOSED,
      // never silently drops the entry and validates the live
      // sibling alone (a dropped rejector fabricates a
      // sealed-superinterface fact over rejected source).
      if (!"interface".equals(occurrence.kind())
          && facts.implementsEntries().stream().anyMatch(
              entry -> entry.wildcardPresent() || entry.arrayPresent())) {
        return false;
      }
      names = "interface".equals(occurrence.kind())
          ? List.of()
          : facts.implementsEntries().stream()
              //: non-extractable and wildcard
              // entries never name a live supertype — dropped like
              // the sibling kind-paired gate (the anyMatch pre-gate
              // above has already rejected the never-admitted
              // shapes; this filter only extracts the names).
              .filter(entry -> entry.extractable())
              .map(PermitsAstIndex.SupertypeEntry::spelling).toList();
    } else {
      String header = SourceMetadataScanner.maskStringLiterals(
          SourceMetadataScanner.stripComments(
              headerAtDeclaration(file, occurrence.start())));
      names = implementsNamesOf(header);
    }
    // The D5-1 whole-clause validation: hasSealed is computed but
    // returned only after EVERY entry validated — never an early
    // true.
    boolean hasSealed = false;
    for (String name : names) {
      // The D3 implements-context resolution: the rung's kind gate is
      // extends-specific; the 6-arg variant skips only that gate.
      TypeResolution resolution = fullUniverseTypeFile(scanner, file,
          level, name, inProgress, true);
      if (resolution.abstain() || resolution.resolved() == null) {
        return false;
      }
      ResolvedType hit = resolution.resolved();
      if (!"interface".equals(typeKind(hit))) {
        // A class in an implements clause is a kind-incompatible
        // edge (javac errors the CU); it never satisfies — at ANY
        // position (the order-independence receipts).
        return false;
      }
      if (superclassIsSealed(hit.file(),
          hit.declarationStart())) {
        hasSealed = true;
      }
    }
    return hasSealed;
  }

  /**
   * The top-level implements-clause names of a stripped, masked
   * header (the D3-T1 reader): the clause runs from its keyword to
   * the body brace or the positional permits clause; the
   * paren/angle shielding of {@link HeaderDepths} applies.
   */
  // REGISTERED RESIDUAL (sibling sweep): a non-sealed
  // permits-bearing interface target is javac-rejected upstream (Attr
  // errors the declaring CU) — this pure clause reader never
  // adjudicates sealed/permits, so no permits-without-sealed
  // disposition is needed here.
  private static List<String> implementsNamesOf(String header) {
    int implementsIndex = topLevelKeywordIndex(header, "implements",
        0);
    if (implementsIndex < 0) {
      return List.of();
    }
    int permitsIndex = positionalPermitsIndex(header, implementsIndex);
    int end = header.length();
    HeaderDepths depths = new HeaderDepths();
    for (int index = implementsIndex; index < header.length();
        index++) {
      depths.update(header, index);
      if (depths.paren == 0 && depths.angle == 0
          && header.charAt(index) == '{') {
        end = index;
        break;
      }
    }
    if (permitsIndex >= 0 && permitsIndex < end) {
      end = permitsIndex;
    }
    if (end <= implementsIndex + "implements".length()) {
      return List.of();
    }
    return SourceMetadataScanner.typeNames(
        header.substring(implementsIndex + "implements".length(),
            end));
  }

  /**
   * The item-1 INFERRED-PERMITS SWEEP: a permits-omitting sealed
   * superclass admits the occurrence only when EVERY same-CU
   * canonical direct subtype is legal — the occurrence carries the
   * sealed-hierarchy modifier and is not locally enclosed (the
   * r13-a/r13-c receipts), and every OTHER same-CU declaration whose
   * kind-compatible clause names the superclass (extends for a class
   * superclass, implements for an interface one — the R351-1b
   * receipt) carries its required modifier too (the R351-1 receipt:
   * javac errors on the SIBLING), with the local/anonymous-contained
   * subclasses rejecting regardless of modifier (the R351-F2
   * receipt: "local classes must not extend sealed classes" — they
   * have no canonical name, never excluded, always flipped on), the
   * kind-inadmissible namings rejecting in both directions (the
   * R351-F5 receipt: "interface expected here"), and the
   * record/enum siblings exempt from the modifier (implicit final,
   * the R351-F3 receipts). Name-matching over-approximates the
   * inferred set (an extends of a same-named IMPORTED type counts
   * too) — the safe direction, the registered residual.
   */
  private static boolean inferredPermitsAdmit(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String level,
      ResolvedType resolved,
      Set<String> inProgress) {
    if (!extendingDeclarationHasSealedModifier(file, level)
        || extendingDeclarationIsLocallyEnclosed(file, level)) {
      return false;
    }
    return everyNamingSiblingAdmits(scanner, file, level, resolved,
        inProgress,
        type -> permitsEntryCarriesRequiredModifier(file, type));
  }

  /**
   * The shared same-CU sibling scan of the item-1 gates (the
   * CPD-forced extraction — behavior identical): every same-CU
   * declaration EXCLUDING the superclass and the occurrence whose
   * clause names the superclass must pass the per-branch admission —
   * local/anonymous-contained namers reject regardless (the
   * r11-2/r13-c/F2 bars), kind-ILLEGAL namers reject (the R351-F5
   * pairing), and the LEGAL namers must name THE SEALED DECLARATION
   * ITSELF (the D3-T2 resolution gate, the probes21-t2 receipt): the
   * sibling's matched clause name resolves via the 5-argument consult
   * at the sibling's level and the hit's declaration identity
   * compares with the sealed superclass — RESOLVED-SAME ⇒ apply the
   * admission predicate; RESOLVED-DIFFERENT or NONEOF (the classpath
   * shape — a Base javac binds elsewhere) ⇒ EXCLUDE (the sibling
   * does not extend the sealed declaration); ABSTAIN ⇒ keep flipping
   * (fail-closed — the probes25-t2q fact row: a QUALIFIED spelling
   * names the sealed declaration and our resolver abstains on it, so
   * abstain⇒flip is javac-correct; the general over-approximation is
   * the registered residual).
   */
  private static boolean everyNamingSiblingAdmits(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String level,
      ResolvedType resolved,
      Set<String> inProgress,
      java.util.function.Predicate<
              SourceMetadataScannerState.TypeInfo>
          admit) {
    String superKind = typeKind(resolved);
    // The CR2 identity fold (probes B1-B4c): the sealed supertype's
    // spellings from the POSITIONAL declaration (namingSpellingsOf's
    // javadoc carries the receipt) — the predecessor last-$/. split
    // plus replace mangled a literal-$ name (p.C$X -> "X"/"p.C.X"),
    // so a naming sibling was EXCLUDED from the reverse-coverage
    // sweep and the plain sibling's reject was skipped (a false
    // DEFINITE, the primary bug class).
    DeclaredSpellings superSpellings = namingSpellingsOf(resolved);
    if (superSpellings == null) {
      // Unestablishable identity (lookup failure, a locally-enclosed
      // or compact-file declaration): fail closed — retain.
      return false;
    }
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (siblingSweepVerdict(new SiblingSweepContext(scanner, file,
          level, resolved, superKind, superSpellings, inProgress,
          admit), type) == SiblingVerdict.REJECT) {
        return false;
      }
    }
    return true;
  }

  /**
   * The immutable per-sweep context (the CR2 refactor fold: the
   * PMD-forced extraction's parameter carrier — one record, the
   * per-sibling verdict stays a two-parameter read).
   */
  private record SiblingSweepContext(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String level,
      ResolvedType resolved,
      String superKind,
      DeclaredSpellings superSpellings,
      Set<String> inProgress,
      java.util.function.Predicate<
              SourceMetadataScannerState.TypeInfo>
          admit) {}

  /**
   * The per-sibling sweep verdict (the CR2 PMD-forced extraction —
   * everyNamingSiblingAdmits sat at the cognitive threshold; behavior
   * identical, placement documented per AGENTS): SKIP — the sibling
   * does not join this sealed hierarchy (the occurrence itself, a
   * NON-naming declaration, or a RESOLVED-DIFFERENT supertype; the
   * sweep continues over it); REJECT — the sibling is javac
   * error-typed or fails an admit gate (the sweep fails closed);
   * ADMIT — the sibling names the sealed declaration and every gate
   * passes.
   */
  private enum SiblingVerdict { SKIP, REJECT, ADMIT }

  private static SiblingVerdict siblingSweepVerdict(
      SiblingSweepContext context,
      SourceMetadataScannerState.TypeInfo type) {
    if (type.start() == context.resolved().declarationStart()
        || SourceMetadataScanner.typeContaining(context.file(),
            type.start()).equals(context.level())) {
      // The superclass itself; the occurrence (validated by the
      // caller's own gate).
      return SiblingVerdict.SKIP;
    }
    //: a sibling whose kind-paired clause carries a
    // never-admitted entry (wildcard or array) is javac
    // error-typed — the sweep must REJECT, never silently
    // exclude the sibling (the naming gate below would drop it)
    // and admit over the remaining ones.
    if (siblingClauseNeverAdmitted(context.file(), type)) {
      return SiblingVerdict.REJECT;
    }
    SiblingNaming naming = siblingNamingKind(context.file(), type,
        context.superKind(), context.superSpellings().simple(),
        context.superSpellings().dotted());
    if (naming == SiblingNaming.NONE) {
      return SiblingVerdict.SKIP;
    }
    // The item-4 facts-first local read: the parsed
    // locallyEnclosed fact (self or an enclosing class parses as
    // LOCAL nesting) replaces the textual containment walk; the
    // anonymous containment keeps its textual reader (javac records
    // anonymous classes as name-empty trees the index skips — no
    // parsed counterpart).
    PermitsAstIndex.TypeFacts siblingFacts =
        parsedFactsAt(context.file(), type.start());
    boolean enclosed = siblingFacts != null
        ? siblingFacts.locallyEnclosed()
        : locallyEnclosed(context.file(), type);
    if (enclosed
        || SourceMetadataScannerTextLayer15.anonymousTypeContaining(
            context.file(), type.start()) != null
        || naming == SiblingNaming.ILLEGAL) {
      return SiblingVerdict.REJECT;
    }
    if (!siblingResolvesTo(context.scanner(), context.file(), type,
        context.resolved(), context.inProgress())) {
      // RESOLVED-DIFFERENT or NONEOF: the sibling's supertype is
      // another declaration — excluded from this sealed
      // hierarchy's set.
      return SiblingVerdict.SKIP;
    }
    // The sibling-side kind gate (the D5-1 class closure,
    // the plan review's finding 1): a sibling whose OWN supertype
    // clause names a RESOLVED class where an interface is
    // required is javac error-typed ("interface expected here",
    // the probe receipts) and rejects the sweep; the
    // classpath shape (unresolvable names) stays UNCHECKED — the
    // registered sibling-side residual.
    if (!siblingClauseKindsClean(context.scanner(), context.file(),
        type, context.inProgress())) {
      return SiblingVerdict.REJECT;
    }
    if (!context.admit().test(type)) {
      return SiblingVerdict.REJECT;
    }
    return SiblingVerdict.ADMIT;
  }

  /**
   *: true when the sibling's kind-paired supertype clause
   * (the implements entries — the javac representation fact: an
   * interface's supertypes ride the implements clause) carries a
   * never-admitted entry (wildcard or array). Such a sibling is
   * javac error-typed (attribution-time, parse-clean) and must
   * reject the D02 sweep, never be silently excluded from it. BOTH
   * entry lists are consulted: the naming consult this pre-check
   * guards consumes extendsEntries in both kind arms. The
   * facts==null shape keeps the textual fallback's registered
   * residual class.
   */
  private static boolean siblingClauseNeverAdmitted(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo sibling) {
    PermitsAstIndex.TypeFacts facts = parsedFactsAt(file, sibling.start());
    if (facts == null) {
      return false;
    }
    return anyEntryNeverAdmitted(facts.implementsEntries())
        || anyEntryNeverAdmitted(facts.extendsEntries());
  }

  /** Any entry of the list is present-but-never-admitted. */
  private static boolean anyEntryNeverAdmitted(
      List<PermitsAstIndex.SupertypeEntry> entries) {
    for (PermitsAstIndex.SupertypeEntry entry : entries) {
      if (entry.wildcardPresent() || entry.arrayPresent()) {
        return true;
      }
    }
    return false;
  }

  /**
   * The sibling-side clause-kind check: every UNQUALIFIED
   * name in the sibling's kind-paired supertype clause (the
   * implements clause of a class/record/enum sibling; the extends
   * clause of an interface sibling) that RESOLVES in the declared
   * universe must be an INTERFACE — a resolved class is javac
   * "interface expected here" and
   * errors the whole CU. ABSTAINING or unresolvable names are
   * IGNORED: they may be legal classpath interfaces (the
   * classpath-blindness over-decline guard — an over-broad
   * fail-closed gate would over-decline every {@code implements
   * Serializable} sibling; the registered sibling-side
   * residual). QUALIFIED and `$`-spelled names abstain in the
   * resolver (the T-4 boundary) and are ignored with them.
   */
  // REGISTERED RESIDUAL (sibling sweep): a non-sealed
  // permits-bearing interface target is javac-rejected upstream (the
  // same-CU sibling machinery runs over an error-typed CU) and this
  // kind-only check never reads permits — no
  // permits-without-sealed disposition is needed here.
  private static boolean siblingClauseKindsClean(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo sibling,
      Set<String> inProgress) {
    String clause = "interface".equals(sibling.kind())
        ? "extends" : "implements";
    String siblingLevel = SourceMetadataScanner.typeContaining(file,
        sibling.start());
    // The item-4 FACTS-FIRST read: the clean-name entries replace
    // the masked-header token slice — an annotated implements entry
    // tokenizes as an unresolvable "@Deprecated Usage" and silently
    // rides the classpath-blindness guard, while javac carries the
    // resolvable name (the sibling-side residual widening the
    // structural read closes). The javac representation fact (probe
    // §3.9): an interface's supertypes ride the implements clause, so
    // the kind-paired clause of EVERY kind reads the implements
    // entries. An UNEXTRACTABLE (recovered erroneous) entry keeps the
    // classpath ignore. The textual arm is the R3 fallback for the
    // files the index does not own.
    PermitsAstIndex.TypeFacts facts = parsedFactsAt(file, sibling.start());
    List<String> names;
    if (facts != null) {
      names = new ArrayList<>();
      for (PermitsAstIndex.SupertypeEntry entry
          : facts.implementsEntries()) {
        //: a DIRECT-argument wildcard entry is
        // javac-rejected source — it never names a live supertype.
        if (entry.extractable() && !entry.wildcardPresent()) {
          names.add(entry.spelling());
        }
      }
    } else {
      String header = SourceMetadataScanner.maskStringLiterals(
          SourceMetadataScanner.stripComments(
              headerAtDeclaration(file, sibling.start())));
      names = namesInClauseTokens(header, clause);
    }
    for (String name : names) {
      if (name.indexOf('.') >= 0 || name.indexOf('$') >= 0) {
        continue;
      }
      TypeResolution resolution = fullUniverseTypeFile(scanner, file,
          siblingLevel, name, inProgress, true);
      if (resolution.abstain() || resolution.resolved() == null) {
        continue;
      }
      if (!"interface".equals(typeKind(resolution.resolved()))) {
        return false;
      }
    }
    return true;
  }

  /**
   * The D3-T2 resolution gate: true when the sibling's matched
   * supertype name resolves (through the 5-argument consult at the
   * sibling's level, the walk entry's guard set) to THE SEALED
   * DECLARATION, or ABSTAINS (fail-closed — keep flipping). False
   * when it resolves to a DIFFERENT declaration or confidently to
   * nothing in the declared universe (the classpath shape).
   */
  // REGISTERED RESIDUAL (sibling sweep): a non-sealed
  // permits-bearing interface target is javac-rejected upstream (the
  // same-CU sibling machinery runs over an error-typed CU) and this
  // resolution gate never reads permits — no
  // permits-without-sealed disposition is needed here.
  /**
   * The D3-T2 resolution gate: true when the sibling's MATCHED
   * CLAUSE TOKEN resolves (at the sibling's level, the walk entry's
   * guard set) to THE SEALED DECLARATION, or ABSTAINS (fail-closed —
   * keep flipping). False when it resolves to a DIFFERENT
   * declaration or confidently to nothing in the declared universe
   * (the classpath shape). The token actually matched in the clause
   * is resolved — the simple name OR the qualified spelling: a
   * QUALIFIED token (`extends Top.Base`) abstains in the resolver
   * (the T-4 boundary) and flips, closing the synthesis round's
   * window (a qualified spelling naming the sealed member while a
   * simple-name namesake resolves elsewhere must never be
   * confidently excluded). The resolution context matches the
   * clause the sibling used (the siblingNamingKind pairing): a
   * class/record/enum sibling IMPLEMENTING an interface superclass
   * resolves through the implements-context variant — the
   * extends-specific kind gate must not abstain the LEGAL
   * class↔interface binding.
   */
  private static boolean siblingResolvesTo(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo sibling,
      ResolvedType resolved,
      Set<String> inProgress) {
    String siblingLevel = SourceMetadataScanner.typeContaining(file,
        sibling.start());
    // The CR2 identity fold (namingSpellingsOf's javadoc carries the
    // receipt): a miss here fails closed — keep flipping (the
    // over-abstention direction; the sweep-site twin is the
    // false-DEFINITE one).
    DeclaredSpellings superSpellings = namingSpellingsOf(resolved);
    if (superSpellings == null) {
      return true;
    }
    String superSimpleName = superSpellings.simple();
    String superDotted = superSpellings.dotted();
    String matchedToken = matchedClauseToken(file, sibling,
        superSimpleName, superDotted);
    if (matchedToken == null) {
      // No extractable token (an unparseable clause): fail closed.
      return true;
    }
    boolean implementsContext = "interface".equals(typeKind(resolved))
        && !"interface".equals(sibling.kind());
    TypeResolution resolution = fullUniverseTypeFile(scanner, file,
        siblingLevel, matchedToken, inProgress, implementsContext);
    if (resolution.abstain()) {
      return true;
    }
    if (resolution.resolved() == null) {
      return false;
    }
    ResolvedType hit = resolution.resolved();
    return samePhysicalFile(hit.file(), resolved.file())
        && hit.declarationStart() == resolved.declarationStart();
  }

  /**
   * The clause token that names the sealed superclass in one
   * sibling's header (the D3-T2 matched-spelling extract): the
   * simple or the qualified spelling, whichever appears in the
   * kind-paired clause; NULL when neither is extractable.
   *
   * <p>The item-6 fresh-eyes receipt (Minor 2): the clause
   * selection keeps the PRE-EXISTING textual spelling verbatim —
   * {@code superIsInterface} is computed from the SIBLING's kind (not
   * the superclass's), so a class sibling's clause is always
   * "extends" and an implements naming extracts NULL (fail-closed:
   * the caller keeps flipping). The facts arm mirrors it exactly —
   * parity over quirk; the head-qualification revisit is T-6
   * territory (PR).
   */
  // REGISTERED RESIDUAL (sibling sweep): a non-sealed
  // permits-bearing interface target is javac-rejected upstream (the
  // same-CU sibling machinery runs over an error-typed CU) and this
  // token-extract never reads permits — no
  // permits-without-sealed disposition is needed here.
  private static String matchedClauseToken(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo sibling,
      String superSimpleName, String superDotted) {
    // The item-5 FACTS-FIRST read: the kind-paired clause
    // ENTRIES replace the masked-header token slice (the clause
    // selection mirrored verbatim — the interface representation fact
    // applies: an interface sibling's extends naming rides the
    // implements entries); the textual arm is the R3 fallback.
    PermitsAstIndex.TypeFacts facts = parsedFactsAt(file,
        sibling.start());
    if (facts != null) {
      String kind = typeKindOfDeclaration(file, sibling);
      boolean superIsInterface =
          "interface".equals(typeKindOfDeclaration(file, sibling));
      String clause = "interface".equals(kind)
          ? "extends" : (superIsInterface ? "implements" : "extends");
      List<PermitsAstIndex.SupertypeEntry> entries =
          "extends".equals(clause)
              ? ("interface".equals(kind)
                  ? facts.implementsEntries() : facts.extendsEntries())
              : facts.implementsEntries();
      String packageRelative = dropPackagePrefix(superDotted,
          file.packageName());
      // The namesInClauseSpelling guard of record: the package-relative
      // spelling only matches when distinct from the other two.
      String matched = matchedEntrySpelling(entries, superSimpleName,
          superDotted);
      if (matched == null && !packageRelative.equals(superDotted)
          && !packageRelative.equals(superSimpleName)) {
        matched = matchedEntrySpelling(entries, packageRelative);
      }
      return matched;
    }
    String header = SourceMetadataScanner.maskStringLiterals(
        SourceMetadataScanner.stripComments(
            headerAtDeclaration(file, sibling.start())));
    boolean superIsInterface =
        "interface".equals(typeKindOfDeclaration(file, sibling));
    String clause = "interface".equals(typeKindOfDeclaration(file,
        sibling)) ? "extends" : (superIsInterface
            ? "implements" : "extends");
    String packageRelative = dropPackagePrefix(superDotted,
        file.packageName());
    if (namesInClauseSpelling(header, clause, superSimpleName,
        superDotted, packageRelative)) {
      return namesInClauseTokens(header, clause).stream()
          .filter(token -> token.equals(superSimpleName)
              || token.equals(superDotted)
              || token.equals(packageRelative))
          .findFirst().orElse(superSimpleName);
    }
    return null;
  }

  /** The declared kind of one TypeInfo's own declaration. */
  private static String typeKindOfDeclaration(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo type) {
    return type.kind();
  }

  /**
   * The raw name tokens of one keyword clause (the matched-spelling
   * extract's reader; the SINGLE clause-slicing implementation —
   * {@link #namesInClause} delegates here, the CPD round's dedup).
   */
  private static List<String> namesInClauseTokens(String header,
      String keyword) {
    int keywordIndex = topLevelKeywordIndex(header, keyword, 0);
    if (keywordIndex < 0) {
      return List.of();
    }
    int permitsIndex = positionalPermitsIndex(header, keywordIndex);
    int end = header.length();
    if ("extends".equals(keyword)) {
      int implementsIndex = topLevelKeywordIndex(header, "implements",
          0);
      if (implementsIndex >= 0 && implementsIndex < end) {
        end = implementsIndex;
      }
    }
    HeaderDepths depths = new HeaderDepths();
    for (int index = keywordIndex; index < header.length(); index++) {
      depths.update(header, index);
      if (depths.paren == 0 && depths.angle == 0
          && header.charAt(index) == '{') {
        end = index;
        break;
      }
    }
    if (permitsIndex >= 0 && permitsIndex < end) {
      end = permitsIndex;
    }
    if (end <= keywordIndex + keyword.length()) {
      return List.of();
    }
    return SourceMetadataScanner.typeNames(
        header.substring(keywordIndex + keyword.length(), end));
  }

  /** One sibling's clause naming of the sealed superclass. */
  private enum SiblingNaming { NONE, LEGAL, ILLEGAL }

  private static SiblingNaming siblingNamingKind(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo type,
      String superKind, String superSimpleName, String superDotted) {
    String packageRelative = dropPackagePrefix(superDotted,
        file.packageName());
    // The item-4 FACTS-FIRST read: the clean-name clause entries
    // replace the masked-header slicing — an annotated or
    // unicode-escaped supertype spelling is invisible to the tokenizer
    // (the item-4 probe receipts) but real to javac; the textual arm is
    // the R3 fallback for the files the index does not own.
    PermitsAstIndex.TypeFacts facts = parsedFactsAt(file, type.start());
    if (facts != null) {
      return namingOfEntries(facts, type.kind(), superKind,
          superSimpleName, superDotted, packageRelative);
    }
    String header = SourceMetadataScanner.maskStringLiterals(
        SourceMetadataScanner.stripComments(
            headerAtDeclaration(file, type.start())));
    if ("interface".equals(type.kind())) {
      return interfaceSiblingNaming(header,
          "interface".equals(superKind), superSimpleName, superDotted,
          packageRelative);
    }
    if ("class".equals(type.kind())) {
      return classSiblingNaming(header, "interface".equals(superKind),
          false, superSimpleName, superDotted, packageRelative);
    }
    if ("record".equals(type.kind()) || "enum".equals(type.kind())) {
      return classSiblingNaming(header, "interface".equals(superKind),
          true, superSimpleName, superDotted, packageRelative);
    }
    return SiblingNaming.NONE;
  }

  /**
   * The item-4 facts-first kind dispatch — the structural mirror
   * of the {@link #interfaceSiblingNaming}/{@link #classSiblingNaming}
   * pairing over the parsed clean-name entries (the kind strings are
   * already index-authoritative from item 2, with {@code @interface}
   * mapped to {@code "interface"}). The plan §4 error-attribution
   * rule, generalized to the sibling side (adversarial the earlier
   * generalized it over all header clauses): a parse error INSIDE the
   * sibling's own header window makes its clause reads malformed and
   * the sweep rejects — never a SHADOWED over an error-typed CU; an
   * error elsewhere in the unit never poisons the window.
   */
  private static SiblingNaming namingOfEntries(
      PermitsAstIndex.TypeFacts facts, String kind, String superKind,
      String superSimpleName, String superDotted,
      String packageRelative) {
    if (facts.parseErrorsInHeader() > 0) {
      return SiblingNaming.ILLEGAL;
    }
    boolean superIsInterface = "interface".equals(superKind);
    if ("interface".equals(kind)) {
      return interfaceNamingOfEntries(facts, superIsInterface,
          superSimpleName, superDotted, packageRelative);
    }
    if ("class".equals(kind) || "record".equals(kind)
        || "enum".equals(kind)) {
      return classNamingOfEntries(facts, superIsInterface,
          "record".equals(kind) || "enum".equals(kind), superSimpleName,
          superDotted, packageRelative);
    }
    return SiblingNaming.NONE;
  }

  /**
   * The item-4 facts-first INTERFACE arm — the structural mirror
   * of {@link #interfaceSiblingNaming} (the R351-F5 receipt semantics
   * of record, not the text mechanism). The javac representation fact
   * (the item-3 feasibility probe §3.9, re-probed at item 4): an
   * interface's supertypes ride {@code getImplementsClause()} —
   * {@code getExtendsClause()} is null — so the extends NAMING reads
   * the implements entries (a named entry can only have come from the
   * legal {@code extends} keyword: the illegal interface
   * {@code implements} shape recovers with NO entries and a parse
   * error inside the header window — the NamingProbe receipt — so the
   * ILLEGAL implements naming is carried by the header-error decline
   * in {@link #siblingNamingKind}, javac's own rejection).
   */
  private static SiblingNaming interfaceNamingOfEntries(
      PermitsAstIndex.TypeFacts facts, boolean superIsInterface,
      String superSimpleName, String superDotted,
      String packageRelative) {
    if (entriesName(facts.implementsEntries(), superSimpleName,
        superDotted, packageRelative)) {
      return superIsInterface
          ? SiblingNaming.LEGAL : SiblingNaming.ILLEGAL;
    }
    return SiblingNaming.NONE;
  }

  /**
   * The item-4 facts-first CLASS/RECORD/ENUM arm — the structural
   * mirror of {@link #classSiblingNaming}.
   */
  private static SiblingNaming classNamingOfEntries(
      PermitsAstIndex.TypeFacts facts, boolean superIsInterface,
      boolean implicitFinal, String superSimpleName, String superDotted,
      String packageRelative) {
    if (superIsInterface) {
      if (entriesName(facts.extendsEntries(), superSimpleName,
          superDotted, packageRelative)) {
        return SiblingNaming.ILLEGAL;
      }
      return entriesName(facts.implementsEntries(), superSimpleName,
              superDotted, packageRelative)
          ? SiblingNaming.LEGAL : SiblingNaming.NONE;
    }
    if (entriesName(facts.extendsEntries(), superSimpleName, superDotted,
        packageRelative)) {
      return implicitFinal
          ? SiblingNaming.ILLEGAL : SiblingNaming.LEGAL;
    }
    return entriesName(facts.implementsEntries(), superSimpleName,
            superDotted, packageRelative)
        ? SiblingNaming.ILLEGAL : SiblingNaming.NONE;
  }

  /**
   * The item-4 facts-first spelling check — the structural mirror
   * of {@link #namesInClauseSpelling}: the entry's clean spelling
   * equals the simple, dotted, or (guarded) package-relative spelling.
   */
  private static boolean entriesName(
      List<PermitsAstIndex.SupertypeEntry> entries, String superSimpleName,
      String superDotted, String packageRelative) {
    for (PermitsAstIndex.SupertypeEntry entry : entries) {
      //: a DIRECT-argument wildcard entry is
      // javac-rejected source — its clean spelling never names the
      // sealed declaration.
      if (entry.extractable() && !entry.wildcardPresent()
          && (entry.spelling().equals(superSimpleName)
              || entry.spelling().equals(superDotted))) {
        return true;
      }
    }
    return !packageRelative.equals(superDotted)
        && !packageRelative.equals(superSimpleName)
        && entriesContainSpelling(entries, packageRelative);
  }

  private static boolean entriesContainSpelling(
      List<PermitsAstIndex.SupertypeEntry> entries, String spelling) {
    for (PermitsAstIndex.SupertypeEntry entry : entries) {
      if (entry.extractable() && !entry.wildcardPresent()
          && entry.spelling().equals(spelling)) {
        return true;
      }
    }
    return false;
  }

  /**
   * The INTERFACE sibling arm of the kind pairing: an extends
   * naming is LEGAL over an interface superclass, ILLEGAL over a
   * class one ("interface expected here", the R351-F5 receipt); an
   * implements naming is javac parse-illegal ("'{' expected", the
   * e1 receipt) and flips regardless.
   */
  private static SiblingNaming interfaceSiblingNaming(String header,
      boolean superIsInterface, String superSimpleName,
      String superDotted, String packageRelative) {
    if (namesInClauseSpelling(header, "extends", superSimpleName,
        superDotted, packageRelative)) {
      return superIsInterface
          ? SiblingNaming.LEGAL : SiblingNaming.ILLEGAL;
    }
    if (namesInClauseSpelling(header, "implements", superSimpleName,
        superDotted, packageRelative)) {
      return SiblingNaming.ILLEGAL;
    }
    return SiblingNaming.NONE;
  }

  /**
   * The CLASS/RECORD/ENUM sibling arm of the kind pairing: over an
   * interface superclass the implements naming is LEGAL and the
   * extends naming ILLEGAL ("no interface expected here"); over a
   * class superclass the extends naming is LEGAL (the implicit-final
   * kinds cannot extend a class at all — javac parse error — so
   * theirs is ILLEGAL) and the implements naming ILLEGAL (the
   * R351-F4a/b receipts).
   */
  private static SiblingNaming classSiblingNaming(String header,
      boolean superIsInterface, boolean implicitFinal,
      String superSimpleName, String superDotted,
      String packageRelative) {
    if (superIsInterface) {
      if (namesInClauseSpelling(header, "extends", superSimpleName,
          superDotted, packageRelative)) {
        return SiblingNaming.ILLEGAL;
      }
      return namesInClauseSpelling(header, "implements",
              superSimpleName, superDotted, packageRelative)
          ? SiblingNaming.LEGAL : SiblingNaming.NONE;
    }
    if (namesInClauseSpelling(header, "extends", superSimpleName,
        superDotted, packageRelative)) {
      return implicitFinal
          ? SiblingNaming.ILLEGAL : SiblingNaming.LEGAL;
    }
    return namesInClauseSpelling(header, "implements", superSimpleName,
            superDotted, packageRelative)
        ? SiblingNaming.ILLEGAL : SiblingNaming.NONE;
  }

  /**
   * The SIBLING-sweep spelling check (the fresh-eyes round's finding
   * 1, the PMD-forced extraction over {@link #namesInClause}): the
   * simple name, the FQN, AND the PACKAGE-RELATIVE spelling (the
   * legal `extends Top.Base` form — the third spelling the entry
   * matcher already had via {@code dropPackageArguments}; without it
   * a plain subclass of a NESTED sealed declaration was invisible to
   * both sweeps).
   */
  private static boolean namesInClauseSpelling(String header,
      String keyword, String simpleName, String dottedName,
      String packageRelative) {
    if (namesInClause(header, keyword, simpleName, dottedName)) {
      return true;
    }
    return !packageRelative.equals(dottedName)
        && !packageRelative.equals(simpleName)
        && namesInClause(header, keyword, packageRelative,
            packageRelative);
  }

  /**
   * The EXPLICIT permits clause (the PMD-forced extraction — behavior
   * identical, placement documented per AGENTS): the entries match by
   * DECLARATION IDENTITY (the earlier review — each entry resolved in
   * the SUPERCLASS's scope: the top-level reading, the members of the
   * superclass itself, and the members of its enclosing declarations)
   * and the list rejects DUPLICATE entries by resolved identity
   * (— `permits Usage, demo.Usage` is "invalid permits
   * clause") — the ENTRY-level string/identity dedup, DISTINCT
   * from the D5-2 CANDIDATE-level uniqueness (two
   * declarations rendering one entry inside
   * {@code permitsEntryIdentity}).
   */
  private static boolean permitsListAdmits(SourceMetadataScanner scanner,
      List<String> permitted, String level,
      SourceMetadataScannerState.SourceFile file, ResolvedType resolved,
      Set<String> inProgress) {
    String pkg = file.packageName();
    String packagePrefix = pkg.isBlank() ? "" : pkg + ".";
    List<String> enclosingRenders = enclosingRendersOf(resolved);
    // The r11 duplicate discipline, by DECLARATION IDENTITY
    // (an earlier review round, the probes19-i3 receipt: `permits
    // Top.Usage, demo.Top.Usage` both resolve to ONE declaration and
    // javac rejects — "must not contain duplicates"); the string-keyed
    // form missed the package-relative alias.
    Set<String> resolvedIdentities = new HashSet<>();
    boolean anyMatch = false;
    for (String entry : permitted) {
      if (permitsEntryMatches(file, level, packagePrefix,
          enclosingRenders, entry)) {
        anyMatch = true;
      }
      String topLevel = entry.indexOf('.') >= 0
          ? entry : packagePrefix + entry;
      // an earlier review pass established: every entry must resolve to a DIRECT
      // SUBTYPE of the sealed superclass (the r13-b receipt:
      // "invalid permits clause" — an entry naming an unrelated
      // class rejects the whole list); an unresolvable entry
      // likewise rejects (fail-closed).
      String identity = permitsEntryIdentity(scanner, file, resolved,
          topLevel, enclosingRenders, entry, inProgress);
      if (identity == null || !resolvedIdentities.add(identity)) {
        return false;
      }
    }
    return anyMatch;
  }

  /**
   * The bounded modifier PREFIX before a declaration start (the
   * the earlier/12 receipt: the modifiers live before the class
   * keyword; headerAtDeclaration never sees them). Offset-preserving
   * on the structural source. The boundary set is the STRUCTURAL
   * delimiters ONLY (`}`, `{`, `;`) — the newline candidate was
   * DROPPED (the earlier review on): a legal modifier may span
   * a line break (`final\nclass X` compiles, the probes18 receipt),
   * and the newline boundary dropped it (the inferred sweep
   * abstained the legal hierarchy). The previous declaration's own
   * closing brace bounds its modifiers, so no bleed
   * (`final class Foo{} class Bar{}` reads Bar's window as the
   * blank inter-declaration span, the probes18 control).
   *
   * <p>The D3-T6/T7 fix: the boundaries are computed over the FULLY
   * MASKED source — stripComments, then maskStringLiterals, then
   * maskAnnotationArguments (all offset-preserving; the
   * AutoAddScopeTypesScanning chain order) — so (i) an annotation
   * ARGUMENT naming a contextual keyword (`@Mark(sealed = 1)` before
   * a plain Base, the probes22-t6 receipt) never reads as a
   * modifier, and (ii) an annotation-ARRAY brace
   * (`final @SuppressWarnings({"unchecked"}) class Other`, the
   * probes25-t6b receipt) never cuts the window — the array's
   * interior braces are blanked while a preceding class-body `}`
   * (outside any arg region) survives as a boundary. The returned
   * window is the masked text (the callers' modifier regexes read
   * it directly; the arg names inside are blanked).
   */
  private static String declarationPrefix(
      SourceMetadataScannerState.SourceFile file, int declarationStart) {
    String source = SourceMetadataScannerTextLayer07.maskAnnotationArguments(
        SourceMetadataScanner.maskStringLiterals(
            SourceMetadataScanner.stripComments(
                file.structuralSource())));
    int boundary = Math.max(
        source.lastIndexOf('}', declarationStart),
        Math.max(source.lastIndexOf('{', declarationStart),
            source.lastIndexOf(';', declarationStart)));
    return source.substring(boundary + 1, declarationStart);
  }

  /**
   * The item-3 facts-first seam: the parsed facts for the
   * declaration at {@code declarationStart} when the parse-only index
   * was made authoritative for the file; NULL otherwise — the R3
   * fallback signal (the textual path keeps serving those files:
   * unparseable units, implicit-class compact files, and
   * containment-guard fallbacks).
   */
  // Package-private (S2a): WildcardBindingSuppliers' facts-first
  // clause/edge reads call this cross-class.
  static PermitsAstIndex.TypeFacts parsedFactsAt(
      SourceMetadataScannerState.SourceFile file, int declarationStart) {
    return SourceMetadataScannerFileExtracts.of(file)
        .typeDeclarationAuthority().factsByStart().get(declarationStart);
  }

  /** True when the header declares a sealed type (the modifier). */
  // Package-private (S2a): WildcardBindingSuppliers'
  // sealedSuperclassPresent/inheritedEdgeGatesValid call cross-class.
  static boolean superclassIsSealed(
      SourceMetadataScannerState.SourceFile file, int declarationStart) {
    // The item-3 facts-first read: the sealed flag is STRUCTURAL
    // (javac's ModifiersTree — unicode-escaped spellings parse with the
    // flag, the spaced `non - sealed` form parses WITHOUT it), the
    // textual regex remains the R3 fallback for files the index does
    // not own.
    PermitsAstIndex.TypeFacts facts = parsedFactsAt(file,
        declarationStart);
    if (facts != null) {
      return facts.sealed();
    }
    // The item-5 hyphen-aware boundary (the R351-F7b receipt): a
    // `-` before `sealed` blocks the match — the `sealed` inside
    // `non-sealed` never reads as the modifier (a NON-sealed
    // superclass is an ordinary superclass, not a sealed one). The
    // space-separated `non - sealed` shape stays token-locally
    // indistinguishable from a legal `sealed` — the registered
    // residual (javac rejects the CU at parse; over-acceptance on
    // javac-rejected source).
    java.util.regex.Pattern word =
        java.util.regex.Pattern.compile(
            "(?<![\\p{javaJavaIdentifierPart}-])sealed"
                + "(?![\\p{javaJavaIdentifierPart}])");
    return word.matcher(commentStrippedPrefix(file, declarationStart))
        .find();
  }

  /**
   * True when the resolved superclass's declaration prefix carries
   * the {@code final} modifier (item 10 / B1): a final CLASS
   * superclass makes every extends clause over it error-typed (javac:
   * "cannot inherit from final Base", the R351-10 receipt) — the
   * binding must reject, never a member SHADOWED over the error-typed
   * CU. The same declarationPrefix + mask discipline as
   * {@link #superclassIsSealed}: comments stripped, literals and
   * annotation arguments masked (a {@code /* final *\/} comment or an
   * {@code @Mark("final")} argument never reads as the modifier),
   * identifier boundaries on both sides ({@code finalx} and
   * {@code xfinal} never match; the modifier is case-sensitive — a
   * type named {@code Final} never trips it). RECEIPTED over-accept
   *: the walk-edge consult also sees
   * implements-ONLY first names (extendsClauseOf folds them into
   * present) — a final target there is javac-rejected source anyway
   * ("no interface expected here" / a final interface is illegal), so
   * the abstention is the safe direction.
   */
  // Package-private (S2a): WildcardBindingSuppliers'
  // inheritedEdgeGatesValid calls this cross-class.
  static boolean superclassIsFinal(
      SourceMetadataScannerState.SourceFile file, int declarationStart) {
    // The item-3 facts-first read: the final flag is STRUCTURAL
    // (the declared modifiers; records/enums keep their implicit-final
    // JLS semantics out of this read exactly like the textual regex —
    // both read only the DECLARED modifier set).
    PermitsAstIndex.TypeFacts facts = parsedFactsAt(file,
        declarationStart);
    if (facts != null) {
      return facts.flags()
          .contains(javax.lang.model.element.Modifier.FINAL);
    }
    java.util.regex.Pattern word =
        java.util.regex.Pattern.compile(
            "(?<![\\p{javaJavaIdentifierPart}])final"
                + "(?![\\p{javaJavaIdentifierPart}])");
    return word.matcher(commentStrippedPrefix(file, declarationStart))
        .find();
  }

  /**
   * True when the extending declaration is LOCAL or locally
   * enclosed (a member of a local class — no canonical name, JLS
   * 6.7; The earlier both are barred from
   * extending a sealed class). item 20 / B9: the declaration is
   * located by its UNIQUE render match — ambiguous (a literal-$
   * render collision) or missing reads TRUE (fail-closed: the caller
   * consumes this inside an ADMIT condition, so true rejects — never
   * a wrong first-match admission over the collision).
   */
  private static boolean extendingDeclarationIsLocallyEnclosed(
      SourceMetadataScannerState.SourceFile file, String level) {
    SourceMetadataScannerState.TypeInfo declaration =
        uniqueRenderDeclaration(file, level);
    if (declaration == null) {
      return true;
    }
    // The item-4 facts-first read: the parsed locallyEnclosed
    // fact replaces the textual containment walk; the textual arm is
    // the R3 fallback for the files the index does not own.
    PermitsAstIndex.TypeFacts facts = parsedFactsAt(file,
        declaration.start());
    if (facts != null) {
      return facts.locallyEnclosed();
    }
    return locallyEnclosed(file, declaration);
  }

  /**
   * The UNIQUE declaration rendering to the level (item 20 /
   * B9): the first-render-match readers' positional replacement —
   * NULL on missing or AMBIGUOUS (a local's {@code $}-ordinal render
   * colliding with a literal-{@code $} top-level name); every caller
   * fails closed by its per-reader polarity.
   */
  private static SourceMetadataScannerState.TypeInfo uniqueRenderDeclaration(
      SourceMetadataScannerState.SourceFile file, String level) {
    SourceMetadataScannerState.TypeInfo match = null;
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (SourceMetadataScanner.typeContaining(file, type.start())
          .equals(level)) {
        if (match != null) {
          return null;
        }
        match = type;
      }
    }
    return match;
  }

  /**
   * True when the extending declaration carries the sealed-hierarchy
   * modifier its KIND requires (): classes accept
   * final, sealed, or non-sealed (JLS 8.1.6); interfaces require
   * sealed or non-sealed (`final` is javac-rejected, JLS 9.1.1.4,
   * probed); record and enum entries carry implicit final
   * (R351-3) and read TRUE unconditionally (plain record/enum
   * subtypes need no modifier — explicit final is legal-redundant on
   * records, illegal on enums — probed). The declaration's start is
   * the kind KEYWORD — the modifiers live in the bounded PREFIX
   * before it. B9: UNIQUE render match — ambiguous or missing reads
   * FALSE (fail-closed: the rejecting value, never a wrong
   * first-match admission over a literal-$ collision).
   */
  private static boolean extendingDeclarationHasSealedModifier(
      SourceMetadataScannerState.SourceFile file, String level) {
    SourceMetadataScannerState.TypeInfo declaration =
        uniqueRenderDeclaration(file, level);
    if (declaration == null) {
      return false;
    }
    // The modifier is STRUCTURAL (ModifiersTree flags —
    // the spaced `non - sealed` form carries NONE of them, closing
    // the token-local residual as a principled fail-closed).
    // Kind matrix (): final is a sealed-hierarchy
    // modifier for CLASSES only — a direct SUBINTERFACE of a sealed
    // interface requires sealed or non-sealed (JLS 9.1.1.4, probed:
    // "illegal combination of modifiers: interface and final");
    // RECORD/ENUM carry implicit final (R351-3; plain record/enum
    // subtypes need no modifier) and mirror
    // permitsEntryCarriesRequiredModifier's per-kind matrix; kind()
    // spells @interface as "interface" (the sibling's mapping).
    String kind = declaration.kind();
    if (!"class".equals(kind) && !"interface".equals(kind)) {
      // the union (fail-closed narrowing): the implicit-final
      // TRUE is the RECORD/ENUM matrix arm — an UNKNOWN kind
      // spelling (including the empty string of an unkinded
      // recovered declaration) must NOT admit; the closed set
      // mirrors permitsEntryCarriesRequiredModifier's own.
      return "record".equals(kind) || "enum".equals(kind);
    }
    boolean isInterface = "interface".equals(kind);
    PermitsAstIndex.TypeFacts facts = parsedFactsAt(file,
        declaration.start());
    if (facts != null) {
      return facts.sealed() || facts.nonSealed()
          || (!isInterface
              && facts.flags().contains(
                  javax.lang.model.element.Modifier.FINAL));
    }
    String modifierWindow =
        commentStrippedPrefix(file, declaration.start());
    // The item-5 hyphen-aware boundary: a `-` before the
    // modifier blocks the inner-`sealed` match — `xnon-sealed` never
    // satisfies the gate (the whole-token `non-sealed` alternative
    // still matches its own spelling). The `non - sealed` shape is
    // the registered token-local residual.
    java.util.regex.Pattern word =
        java.util.regex.Pattern.compile(
            "(?<![\\p{javaJavaIdentifierPart}-])("
                + (isInterface ? "sealed|non-sealed"
                    : "final|sealed|non-sealed")
                + ")(?![\\p{javaJavaIdentifierPart}])");
    return word.matcher(modifierWindow).find();
  }

  /**
   * True when the extending declaration carries the `non-sealed`
   * modifier specifically (the item-5 gate's occurrence-side
   * probe, hyphen-aware: the whole token matches, the inner `sealed`
   * never does). item 20 / B9: ambiguous or missing renders
   * read TRUE (fail-closed: the caller's disjunct rejects when the
   * modifier is unestablishable — never a wrong first-match
   * admission over a literal-$ collision).
   */
  private static boolean extendingDeclarationIsNonSealed(
      SourceMetadataScannerState.SourceFile file, String level) {
    SourceMetadataScannerState.TypeInfo declaration =
        uniqueRenderDeclaration(file, level);
    if (declaration == null) {
      return true;
    }
    // The item-3 facts-first read: the exact non-sealed token is
    // STRUCTURAL — the spaced `non - sealed` form parses WITHOUT the
    // flag (the token-local residual's principled closure).
    PermitsAstIndex.TypeFacts facts = parsedFactsAt(file,
        declaration.start());
    if (facts != null) {
      return facts.nonSealed();
    }
    return java.util.regex.Pattern.compile(
        "(?<![\\p{javaJavaIdentifierPart}-])non-sealed"
            + "(?![\\p{javaJavaIdentifierPart}])")
        .matcher(commentStrippedPrefix(file, declaration.start()))
        .find();
  }

  /**
   * True when one permits entry resolves to a declaration whose
   * supertype clause names the sealed superclass (a direct subtype —
   * the earlier review rounds 13-15): a CLASS entry's header checks BOTH
   * extends and implements (a sealed INTERFACE's permits list admits
   * class implementors, the r15-2 receipt); an INTERFACE entry
   * checks extends. The entry resolves against the DECLARED
   * universe — the same file first, then the same-package walked
   * sources (explicit permits are cross-file, the r15-1 receipt;
   * only the inferred form is same-file). Each resolved permitted
   * CLASS must also carry the sealed-hierarchy modifier (the
   * r15-3 receipt). Fail-closed: an unresolvable entry rejects.
   */
  /**
   * The DECLARATION IDENTITY one permits entry resolves to (the
   * the rework of the boolean form, the probes19-i3 receipt): a
   * direct subtype of the sealed superclass — a CLASS entry's header
   * checks BOTH extends and implements (a sealed INTERFACE's permits
   * list admits class implementors, the r15-2 receipt); an INTERFACE
   * entry checks extends, with the KIND PAIRING of the superclass
   * (the R351-F4 receipts). The entry resolves against the DECLARED
   * universe — the same file first, then the same-package walked
   * sources (explicit permits are cross-file, the r15-1 receipt;
   * only the inferred form is same-file). Each resolved permitted
   * CLASS must also carry the sealed-hierarchy modifier (the
   * r15-3 receipt). Returns the matched declaration's identity key
   * (file path + start), or NULL — an unresolvable entry or a
   * rejected direct-subtype check fails closed, and the caller also
   * rejects DUPLICATE identities (one declaration named twice,
   * whatever the spelling).
   */
  private static String permitsEntryIdentity(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      ResolvedType resolved,
      String topLevelReading,
      List<String> enclosingRenders,
      String entry,
      Set<String> inProgress) {
    return permitsEntryResolution(scanner, file, resolved,
        topLevelReading, enclosingRenders, entry, inProgress)
        .identity();
  }

  /**
   * The three-state per-entry resolution the occurrence lane's
   * null-collapse wrapper above and the supplier lane's
   * package-reading fallback BOTH consume (ONE D5-2 loop, no
   * near-duplicate): RESOLVED (the single validated candidate's
   * identity), REJECTED (a matched candidate failed validation —
   * the entry names an INVALID declaration; a second
   * render-matching candidate; or the sealed declaration's own
   * spellings unestablishable — NO fallback may run after a
   * rejection), or MISS (no same-package candidate at all — the
   * JLS 6.5.2 package reading is the supplier lane's next
   * candidate, subject to its in-scope qualifier guard).
   */
  private record PermitsEntryResolution(String identity, boolean matched) {

    static final PermitsEntryResolution MISS =
        new PermitsEntryResolution(null, false);

    static final PermitsEntryResolution REJECTED =
        new PermitsEntryResolution(null, true);

    static PermitsEntryResolution resolved(String identity) {
      return new PermitsEntryResolution(identity, true);
    }
  }

  private static PermitsEntryResolution permitsEntryResolution(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      ResolvedType resolved,
      String topLevelReading,
      List<String> enclosingRenders,
      String entry,
      Set<String> inProgress) {
    DeclaredSpellings superSpellings = namingSpellingsOf(resolved);
    if (superSpellings == null) {
      return PermitsEntryResolution.REJECTED;
    }
    String superSimpleName = superSpellings.simple();
    String superDotted = superSpellings.dotted();
    // The D5-2 candidate discipline (an earlier review round,
    // #4994754622): a MATCHED candidate that fails validation
    // REJECTS the entry — never skipped in favor of a later match —
    // and a SECOND render-matching candidate rejects too (a
    // duplicate render is javac "duplicate class", the probes30
    // R351-R7-2 receipt). The top-level/member render pair (legal
    // javac — the enclosing member shadows the top-level, JLS
    // 6.4.1) is not scope-resolved: two matches fail CLOSED, the
    //.
    String identity = null;
    int matched = 0;
    for (SourceMetadataScannerState.SourceFile candidate
        : permitsEntrySources(scanner, file)) {
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(candidate)) {
        if (!entryMatchesCandidate(entry, topLevelReading,
            enclosingRenders, candidate, type)
            || locallyEnclosedOrFact(candidate, type)) {
          continue;
        }
        matched++;
        if (matched > 1) {
          return PermitsEntryResolution.REJECTED;
        }
        String validated = permitsEntryValidatedIdentity(scanner, file,
            resolved, candidate, type, superSimpleName, superDotted,
            inProgress);
        if (validated == null) {
          return PermitsEntryResolution.REJECTED;
        }
        identity = validated;
      }
    }
    return identity != null
        ? PermitsEntryResolution.resolved(identity)
        : PermitsEntryResolution.MISS;
  }

  /**
   * One permits entry's candidate SPELLING match (the PMD-forced
   * extraction — behavior identical): the qualified two-form rule
   * (the probe matrix — the candidate's DOTTED FORM or that
   * form minus its package prefix; a literal `$` inside one
   * identifier preserved, R351-A7a/b/c) or the unqualified
   * top-level/member-join readings.
   */
  private static boolean entryMatchesCandidate(
      String entry,
      String topLevelReading,
      List<String> enclosingRenders,
      SourceMetadataScannerState.SourceFile candidate,
      SourceMetadataScannerState.TypeInfo type) {
    String render = SourceMetadataScanner.typeContaining(candidate,
        type.start());
    if (entry.indexOf('.') >= 0) {
      String dotted = dottedFormOf(candidate, type);
      return entry.equals(dotted)
          || entry.equals(dropPackagePrefix(dotted,
              candidate.packageName()));
    }
    if (render.equals(topLevelReading)
        || enclosingRenders.stream().anyMatch(
            enclosing -> render.equals(enclosing + "$" + entry))) {
      return true;
    }
    // The compact-file arm (the CR2 fold, probed scu1c/scu2b): a
    // same-CU permits entry names the implicit class's member by its
    // SIMPLE name — the member renders the implicit-class $-join
    // ("X$Usage"), which the top-level and enclosing-render joins
    // above never match. The only compact candidate permitted here
    // is the occurrence's OWN file (permitsEntrySources excludes
    // compact units from the walked additions), so the arm is
    // same-file by construction; the cross-file spelling is
    // unnameable (P16/JEP-512) and never reaches the identity
    // consult through it.
    return candidate.implicitClass()
        && render.equals(candidate.typeName() + "$" + entry);
  }

  /**
   * One MATCHED permits entry's VALIDATED identity (the PMD-forced
   * extraction — behavior identical): the kind-paired supertype
   * read, the modifier gate, the D3-T4 identity resolution, and the
   * D3-T3 accessibility gate; NULL rejects (fail-closed — the
   * D5-2 candidate discipline now lives in the caller's
   * LOOP: a null here rejects the whole entry, never skipped in
   * favor of a later match, and a second render-matching candidate
   * rejects as a duplicate).
   */
  private static String permitsEntryValidatedIdentity(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      ResolvedType resolved,
      SourceMetadataScannerState.SourceFile candidate,
      SourceMetadataScannerState.TypeInfo type,
      String superSimpleName,
      String superDotted,
      Set<String> inProgress) {
    // The D5-3 spelling set: the package-relative form of
    // the dotted name in the CANDIDATE's package, and the declared
    // literal-`$` spelling itself.
    String superPackageRelative = dropPackagePrefix(superDotted,
        candidate.packageName());
    String declaredName = resolved.declaredName();
    // The item-5 FACTS-FIRST read: the candidate's kind-paired
    // clause entries replace the masked-header token slice — an
    // annotated or unicode-escaped candidate naming (invisible to the
    // tokenizer) validates the entry; the plan-§4 error-attribution
    // rule generalizes to the candidate side (a parse error inside the
    // candidate's header window makes its clause reads malformed — the
    // T-4 uniform empty-slice rule, fail-closed). The textual arm is
    // the R3 fallback for the files the index does not own.
    PermitsAstIndex.TypeFacts facts = parsedFactsAt(candidate,
        type.start());
    if (facts != null) {
      if (facts.parseErrorsInHeader() > 0) {
        return null;
      }
      List<PermitsAstIndex.SupertypeEntry> entries =
          kindPairedEntries(facts, type.kind(), typeKind(resolved));
      if (entries == null
          || !entriesNameSpellings(entries, superSimpleName, superDotted,
              superPackageRelative, declaredName)) {
        return null;
      }
      if (!permitsEntryCarriesRequiredModifier(candidate, type)) {
        return null;
      }
      String matchedToken = matchedEntrySpelling(entries,
          superSimpleName, superDotted, superPackageRelative,
          declaredName);
      if (matchedToken == null) {
        matchedToken = superSimpleName;
      }
      if (!permitsEntryExtendsSealedDeclaration(scanner, candidate,
          resolved, type, superSimpleName, matchedToken, inProgress)) {
        return null;
      }
      if (!InheritedSuperclassResolution.isInheritedIntoPackage(
              scanner, candidate, type, file.packageName())) {
        return null;
      }
      return candidate.path() + "#" + type.start();
    }
    String header = SourceMetadataScanner.maskStringLiterals(
        SourceMetadataScanner.stripComments(
            headerAtDeclaration(candidate, type.start())));
    if (!entrySupertypeNamesHeader(header, superSimpleName,
        superDotted, superPackageRelative, declaredName, type.kind(),
        typeKind(resolved))) {
      return null;
    }
    if (!permitsEntryCarriesRequiredModifier(candidate, type)) {
      return null;
    }
    // The D5-3 matched-token carry: resolve the token the clause
    // ACTUALLY used, never a synthesized simple name.
    String matchedToken = entryMatchedClauseToken(header,
        type.kind(), typeKind(resolved), superSimpleName, superDotted,
        superPackageRelative, declaredName);
    if (!permitsEntryExtendsSealedDeclaration(scanner, candidate,
        resolved, type, superSimpleName, matchedToken, inProgress)) {
      return null;
    }
    // The D3-T3 accessibility gate (the probes19-i2 receipt: a
    // PRIVATE member entry draws "Top.Usage has private access"):
    // the entry must be accessible from the sealed declaration's
    // package — the candidate's file is the member side, the
    // sealed declaration's package the subclass side. RESIDUAL
    // (registered on): a sealed declaration NESTED in the
    // same enclosing class as a private member entry is
    // javac-accessible but not modeled by the package-level
    // consult.
    if (!InheritedSuperclassResolution.isInheritedIntoPackage(
            scanner, candidate, type, file.packageName())) {
      return null;
    }
    return candidate.path() + "#" + type.start();
  }

  /**
   * The item-5 kind-paired clause ENTRIES of one parsed
   * candidate: NULL for the javac error-typed pairings (the
   * {@link #supertypeClauseKeyword} semantics of record); the javac
   * representation fact applies — an interface candidate's extends
   * naming rides the implements entries.
   */
  private static List<PermitsAstIndex.SupertypeEntry> kindPairedEntries(
      PermitsAstIndex.TypeFacts facts, String kind, String superKind) {
    String clause = supertypeClauseKeyword(kind, superKind);
    if (clause == null) {
      return null;
    }
    if ("extends".equals(clause)) {
      return "interface".equals(kind)
          ? facts.implementsEntries() : facts.extendsEntries();
    }
    return facts.implementsEntries();
  }

  /**
   * The item-5 facts-first spelling gate — the structural mirror
   * of {@link #entrySupertypeNamesHeader}'s namesInClauseAny: any
   * extractable entry equals any spelling.
   */
  private static boolean entriesNameSpellings(
      List<PermitsAstIndex.SupertypeEntry> entries,
      String... spellings) {
    return matchedEntrySpelling(entries, spellings) != null;
  }

  /**
   * The item-5 facts-first matched-token extract — the structural
   * mirror of {@link #entryMatchedClauseToken}: the entry spelling that
   * matched, or NULL (the callers' defensive simple-name fallback
   * preserved).
   */
  private static String matchedEntrySpelling(
      List<PermitsAstIndex.SupertypeEntry> entries,
      String... spellings) {
    for (PermitsAstIndex.SupertypeEntry entry : entries) {
      if (!entry.extractable() || entry.wildcardPresent()) {
        //: a wildcard-bearing entry is
        // javac-rejected source — never the matched token.
        continue;
      }
      for (String spelling : spellings) {
        if (entry.spelling().equals(spelling)) {
          return entry.spelling();
        }
      }
    }
    return null;
  }

  /**
   * The D3-T4 identity gate (the probes21-t4 receipt; the
   * PMD-forced extraction from {@code permitsEntryIdentity} —
   * behavior identical): the candidate's MATCHED CLAUSE TOKEN
   * (the D5-3 carry, #4994754626 — never a synthesized
   * simple name) resolves and the hit must BE the sealed
   * declaration. An UNQUALIFIED token keeps the
   * {@code fullUniverseTypeFile} consult at the CANDIDATE's level
   * (the walk entry's guard set) — the member-binding rejection of
   * `extends Base` is preserved; a
   * QUALIFIED token (`extends demo.Base`, the R351-R7-3 receipt)
   * resolves through the two-form render walk
   * ({@link #qualifiedSupertypeIdentity}) — the dotted form or its
   * package-relative form, the literal `$` preserved — over the
   * walked universe; zero or ambiguous matches reject (fail-closed,
   * the r13-b precedent). The registered T-4 qualified-spelling
   * family residual narrows to the walk-edge consults: this gate
   * resolves the qualified token itself. The resolution context
   * matches the clause the candidate used: an implements naming (a
   * class/record/enum entry over an interface superclass) resolves
   * through the implements-context variant — the extends-specific
   * kind gate must not abstain the LEGAL class↔interface binding.
   */
  private static boolean permitsEntryExtendsSealedDeclaration(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile candidate,
      ResolvedType resolved,
      SourceMetadataScannerState.TypeInfo type,
      String superSimpleName,
      String matchedToken,
      Set<String> inProgress) {
    boolean entryImplementsContext =
        "interface".equals(typeKind(resolved))
        && !"interface".equals(type.kind());
    ResolvedType target;
    if (matchedToken.equals(superSimpleName)) {
      TypeResolution supertype = fullUniverseTypeFile(scanner,
          candidate,
          SourceMetadataScanner.typeContaining(candidate, type.start()),
          matchedToken, inProgress, entryImplementsContext);
      if (supertype.abstain() || supertype.resolved() == null) {
        return false;
      }
      target = supertype.resolved();
    } else {
      target = qualifiedSupertypeIdentity(scanner, candidate, type,
          matchedToken);
      if (target == null) {
        return false;
      }
    }
    return samePhysicalFile(target.file(), resolved.file())
        && target.declarationStart() == resolved.declarationStart();
  }

  /**
   * The D5-3 qualified-token identity: the entry matcher's
   * own two-form render rule over the WALKED universe — a
   * declaration matches the token iff the token equals its DOTTED
   * FORM (nesting joins become dots, the literal `$` preserved) or
   * that form minus its package prefix; a UNIQUE match resolves
   * (with its (file, declarationStart) identity), zero or two
   * matches reject (fail-closed — two renders of one spelling are
   * javac "duplicate class"). Locally-enclosed and
   * anonymous-body-contained declarations never resolve a
   * qualified token (no package standing).
   *
   * <p>The OWNER-RULED conservative IN-FILE HEAD CHECK (the earlier review
   * on PR, option A): when the token's first segment
   * names a type declared in the candidate's OWN FILE, the JLS 6.5.2
   * lexical scope shadows the package — the PACKAGE-qualified match
   * must NOT fire (fail-closed abstain; the shadowed package
   * interpretation never resolves). The TYPE-QUALIFIED match is the
   * refinement below and survives the check. This closes
   * BOTH the annotated spelling (the PR's widening: the
   * parsed clean spelling strips the mid-qualification annotation)
   * and the pre-existing plain spelling for the in-file case. Full
   * JLS 6.5.2 scope resolution (imports, inherited shadowing,
   * cross-file heads) stays T-6 territory per the standing deferral
   * — the registered-family residual.
   *
   * <p>The ROUND-6 REFINEMENT (the earlier review r5021599090 — the regression
   * the the): the TYPE-QUALIFIED interpretation
   * is VALID and must survive — when the token equals the matched
   * target's own PACKAGE-RELATIVE dotted form in the candidate's own
   * file, the head IS the matched target's enclosing declaration
   * (JLS 6.5.2 binds the head to the in-file type and the qualified
   * name to its member — exactly what javac resolves for
   * {@code extends Top.Base} inside {@code Top}) — SURVIVING WHEN the
   * head resolves, from the candidate's enclosing scope, to that
   * enclosure (the {@link #headResolvesToTargetEnclosure}
   * refinement: a shadowing member at any enclosing level kills the
   * allowance); the shadowed
   * PACKAGE interpretation never satisfies it (its token equals the
   * FULL dotted form with a non-empty package head); in the UNNAMED
   * package dotted == relative — there is no package interpretation
   * at all, and the single render IS the type-qualified one (the
   * fresh-eyes MAJOR sibling cell).
   */
  private static ResolvedType qualifiedSupertypeIdentity(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile candidateFile,
      SourceMetadataScannerState.TypeInfo candidateType,
      String token) {
    List<ResolvedType> matches = new ArrayList<>();
    // Whether the (unique) match's render is the PACKAGE-RELATIVE
    // form's carrier; with a unique match
    // this is exactly that match's render form. In the UNNAMED
    // package the two forms coincide (dotted == relative), so the
    // dotted-branch match carries it too — there is no package
    // interpretation at all there (the CR6b fresh-eyes receipt).
    boolean relativeFormMatch = false;
    for (SourceMetadataScannerState.SourceFile source
        : walkedSources(scanner)) {
      if (isCompactUnit(scanner, source)) {
        continue;
      }
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(source)) {
        if (locallyEnclosedOrFact(source, type)
            || SourceMetadataScannerTextLayer15.anonymousTypeContaining(
                source, type.start()) != null) {
          continue;
        }
        String dotted = dottedFormOf(source, type);
        String relative = dropPackagePrefix(dotted,
            source.packageName());
        if (token.equals(dotted)) {
          matches.add(new ResolvedType(source,
              SourceMetadataScanner.typeContaining(source,
                  type.start()),
              type.start()));
          // The fresh-eyes MAJOR: in the
          // UNNAMED package dotted == relative — there is no package
          // interpretation at all, so the dotted-branch match IS the
          // type-qualified render.
          relativeFormMatch = relative.equals(dotted);
        } else if (token.equals(relative)) {
          matches.add(new ResolvedType(source,
              SourceMetadataScanner.typeContaining(source,
                  type.start()),
              type.start()));
          relativeFormMatch = true;
        }
      }
    }
    if (matches.size() != 1) {
      return null;
    }
    if (inFileHeadShadowsPackage(candidateFile, token)
        && !(relativeFormMatch
            && headResolvesToTargetEnclosure(candidateFile, candidateType,
                matches.get(0), token))) {
      // The in-file head shadows the package: the PACKAGE-qualified
      // interpretation must not fire. The allowance: the
      // TYPE-QUALIFIED interpretation (the token is the unique match's
      // own package-relative dotted form, in the candidate's own
      // file) survives — the head IS the enclosing declaration. The
      // ROUND-7 REFINEMENT (discussion 5022524614): the head must
      // resolve, FROM THE CANDIDATE'S ENCLOSING SCOPE, to the matched
      // target's enclosing type — a member type named as the head at
      // any enclosing level shadows the outer name (JLS 6.4.1) and
      // the spelling names THAT member's nested type, never the
      // matched target.
      return null;
    }
    return matches.get(0);
  }

  /**
   * The the scope-resolution refinement of the allowance:
   * true when the qualified token's head, resolved from the
   * CANDIDATE'S ENCLOSING SCOPE, is the matched target's enclosing
   * type — the TYPE-QUALIFIED interpretation. A member type named as
   * the head at any enclosing level of the candidate shadows the
   * outer name (JLS 6.4.1: the innermost such member is the
   * resolution); the candidate's own members are NOT in scope in its
   * own header (probe receipt: javac compiles
   * {@code class Mid extends head.Base { static class head { } }}
   * cleanly — the extends clause binds the top-level head). The
   * enclosing-level walk is POSITIONAL (spans over the served
   * declaration list — never render-string {@code $}-stripping: a
   * literal {@code $} in a simple name is not a nesting join, the
   * typeContainingJoins discipline). With no enclosing-level shadow,
   * the head resolves to the same-file top-level type — which, for
   * the relative-form match in the same file, IS the target's
   * outermost enclosing type. Cross-file matches decline (the
   * the). Full JLS 6.5.2/6.4.1 scope
   * resolution (imports, inherited shadowing, cross-file heads)
   * stays T-6 territory per the standing deferral — the registered
   *-family residual.
   */
  private static boolean headResolvesToTargetEnclosure(
      SourceMetadataScannerState.SourceFile candidateFile,
      SourceMetadataScannerState.TypeInfo candidateType,
      ResolvedType match, String token) {
    if (!samePhysicalFile(match.file(), candidateFile)) {
      // The same-file conjunct: the cross-file relative-form
      // match never rides the allowance (the target's enclosing type
      // lives in another file; the candidate's own file's head-named
      // type is a DIFFERENT declaration).
      return false;
    }
    int firstDot = token.indexOf('.');
    if (firstDot <= 0) {
      return false;
    }
    String head = token.substring(0, firstDot);
    // The POSITIONAL enclosing-level walk (the fresh-eyes F1 fix):
    // innermost first, spans over the served list. The candidate's
    // own level is never walked (its members are not in scope in its
    // own header — the F2 probe receipt).
    SourceMetadataScannerState.TypeInfo level =
        innermostEnclosingDeclaration(candidateFile, candidateType);
    while (level != null) {
      for (SourceMetadataScannerState.TypeInfo member
          : SourceMetadataScanner.typeDeclarations(candidateFile)) {
        if (head.equals(member.name())) {
          SourceMetadataScannerState.TypeInfo memberEnclosing =
              innermostEnclosingDeclaration(candidateFile, member);
          if (memberEnclosing != null
              && memberEnclosing.start() == level.start()) {
            // The INNERMOST enclosing-level member named as the head
            // is the candidate's scope resolution (JLS 6.4.1) — allow
            // only when it IS the matched target's enclosing type
            // (positional containment, literal-{@code $} safe).
            return member.start() < match.declarationStart()
                && match.declarationStart() < member.end();
          }
        }
      }
      level = innermostEnclosingDeclaration(candidateFile, level);
    }
    return true;
  }

  /**
   * The innermost strictly-enclosing named declaration of one type,
   * by spans over the served list (never render-string arithmetic).
   */
  private static SourceMetadataScannerState.TypeInfo innermostEnclosingDeclaration(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo type) {
    SourceMetadataScannerState.TypeInfo innermost = null;
    for (SourceMetadataScannerState.TypeInfo candidate
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (candidate.start() < type.start() && type.start() < candidate.end()
          && (innermost == null || candidate.start() > innermost.start())) {
        innermost = candidate;
      }
    }
    return innermost;
  }

  private static boolean inFileHeadShadowsPackage(
      SourceMetadataScannerState.SourceFile candidateFile, String token) {
    int firstDot = token.indexOf('.');
    if (firstDot <= 0) {
      return false;
    }
    String head = token.substring(0, firstDot);
    for (SourceMetadataScannerState.TypeInfo declared
        : SourceMetadataScanner.typeDeclarations(candidateFile)) {
      if (head.equals(declared.name())) {
        return true;
      }
    }
    return false;
  }

  /**
   * The D5-3 matched-token extract: the clause token that
   * named the sealed declaration in the kind-paired clause — the
   * simple, dotted, package-relative, or declared literal-`$`
   * spelling, whichever appears; the simple name is the defensive
   * fallback (the header gate already passed, so some spelling
   * matched).
   */
  private static String entryMatchedClauseToken(String header,
      String kind, String superKind, String superSimpleName,
      String superDotted, String superPackageRelative,
      String declaredName) {
    String clause = supertypeClauseKeyword(kind, superKind);
    if (clause == null) {
      return superSimpleName;
    }
    for (String token : namesInClauseTokens(header, clause)) {
      if (token.equals(superSimpleName) || token.equals(superDotted)
          || token.equals(superPackageRelative)
          || token.equals(declaredName)) {
        return token;
      }
    }
    return superSimpleName;
  }

  /**
   * The permits-entry MODIFIER gate (the PMD-forced extraction —
   * behavior identical, placement documented per AGENTS): a CLASS
   * entry must carry final, sealed, or non-sealed (the r15-3
   * receipt); an INTERFACE entry must carry sealed or non-sealed
   * (item 2 — JLS 9.1.1.2, the R351-2 receipt: "sealed or
   * non-sealed modifiers expected"; `final` is illegal on
   * interfaces, so the interface arm's modifier set excludes it).
   * RECORD and ENUM entries carry implicit final (the R351-3
   * receipts) — no prefix modifier is required of them. The
   * hyphen-aware boundary (item 5's sibling sweep) BLOCKS the
   * `sealed` inside `non-sealed` and `xnon-sealed`; the whole-token
   * `non-sealed` alternative matches its own spelling, so both
   * legal spellings satisfy either gate. The prefix is
   * comment-stripped (the fresh-eyes HIGH-2 fix).
   */
  private static boolean permitsEntryCarriesRequiredModifier(
      SourceMetadataScannerState.SourceFile candidate,
      SourceMetadataScannerState.TypeInfo type) {
    // The item-3 facts-first read: the required modifier is
    // STRUCTURAL (sealed, non-sealed, final flags; RECORD and ENUM
    // entries carry implicit final — the R351-3 receipts — and stay
    // modifier-free in BOTH reads).
    PermitsAstIndex.TypeFacts facts = parsedFactsAt(candidate,
        type.start());
    if (facts != null) {
      if ("class".equals(type.kind())) {
        return facts.sealed() || facts.nonSealed()
            || facts.flags().contains(
                javax.lang.model.element.Modifier.FINAL);
      }
      if ("interface".equals(type.kind())) {
        return facts.sealed() || facts.nonSealed();
      }
      return true;
    }
    String prefix = commentStrippedPrefix(candidate, type.start());
    // The hyphen-aware boundary (the item-5 sibling sweep,
    // F6): a `-` before the modifier blocks the inner-`sealed`
    // match — `xnon-sealed` never satisfies a gate; the whole-token
    // `non-sealed` alternative still matches its own spelling. The
    // `non - sealed` shape is the registered token-local
    // residual.
    if ("class".equals(type.kind())) {
      return java.util.regex.Pattern.compile(
          "(?<![\\p{javaJavaIdentifierPart}-])(final|sealed"
              + "|non-sealed)(?![\\p{javaJavaIdentifierPart}])")
          .matcher(prefix).find();
    }
    if ("interface".equals(type.kind())) {
      return java.util.regex.Pattern.compile(
          "(?<![\\p{javaJavaIdentifierPart}-])(sealed"
              + "|non-sealed)(?![\\p{javaJavaIdentifierPart}])")
          .matcher(prefix).find();
    }
    return true;
  }

  /**
   * The comment-stripped, literal-masked, annotation-arg-masked
   * modifier prefix of one declaration (the fresh-eyes HIGH-2 fix
   * and the D3-T6/T7 merge): the raw {@link #declarationPrefix}
   * already applies the full mask chain internally (the boundaries
   * are computed over the masked source), so this is the delegation
   * seam the six modifier reads share.
   */
  private static String commentStrippedPrefix(
      SourceMetadataScannerState.SourceFile file, int declarationStart) {
    return declarationPrefix(file, declarationStart);
  }

  /**
   * Package-private (the CR4 protected-subclass arm's reuse —
   * visibility-only, the :4914-:4918 precedent): the WBS modifier
   * read consumes the same comment-stripped declaration prefix.
   */
  static String declarationPrefixForModifiers(
      SourceMetadataScannerState.SourceFile file, int declarationStart) {
    return commentStrippedPrefix(file, declarationStart);
  }

  /**
   * The release-25 COMPACT-UNIT gate (item 16 / B5): a compact
   * source file's depth-zero members belong to its implicit class and
   * have NO simple-name or canonical standing in sibling compilation
   * units (JEP 512; the i16c receipt: "cannot find symbol") — every
   * WBU cross-file scan that counts top-level declarations excludes
   * them. CROSS-FILE ONLY: a compact unit's OWN members stay admitted
   * at the same-CU rung (the i16-sameCU receipt: the member is the
   * only same-CU Base and javac binds it). The shape only arises in
   * the unnamed package for the package-equality scans (a compact
   * unit IS unnamed-package); the dotted/qualified arms iterate all
   * walked sources UNFILTERED, so their exclusion is
   * package-unfiltered too.
   */
  private static boolean isCompactUnit(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file) {
    return CompactSourceFileDetection.isCompactUnit(scanner.context, file);
  }

  /**
   * The entry-resolution sources: the occurrence's own
   * file first, then the same-package walked sources.
   */
  private static List<SourceMetadataScannerState.SourceFile> permitsEntrySources(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file) {
    List<SourceMetadataScannerState.SourceFile> sources =
        new ArrayList<>();
    sources.add(file);
    for (SourceMetadataScannerState.SourceFile walked
        : walkedSources(scanner)) {
      if (!samePhysicalFile(walked, file)
          && !isCompactUnit(scanner, walked)
          && walked.packageName().equals(file.packageName())) {
        sources.add(walked);
      }
    }
    return sources;
  }

  /**
   * True when a header's supertype clause names the sealed superclass
   * in a KIND-COMPATIBLE pairing (the F4 gate, closing a
   * pre-existing FALSE DEFINITE): a CLASS/RECORD/ENUM entry names it
   * in `implements` over an interface superclass (the R351-3 receipts)
   * and in `extends` over a class one; an INTERFACE entry names it in
   * `extends` over an interface superclass only. Every other pairing
   * is javac error-typed and rejects: a class/record entry
   * IMPLEMENTING a sealed class ("interface expected here" +
   * "invalid permits clause", the R351-F4a/b receipts), an interface
   * entry extending a sealed class ("interface expected here", the
   * R351-F5 receipt), a class entry extending an interface ("no
   * interface expected here"). The header is comment-stripped (the
   * fresh-eyes HIGH-4 fix: an in-comment keyword never slices).
   * The gate (the bot's #4994445953): a RECORD/ENUM
   * header reading `extends` over a CLASS superclass is javac
   * PARSE-ILLEGAL ("'{' expected", the R351-3ctl receipts for both
   * kinds — a record or enum cannot declare a superclass at all),
   * so the extends arm requires kind == class.
   * VERIFIED-NO-REPRODUCE receipt on the pre-fix tree: the admitted
   * header never minted a false DEFINITE because the entry's edge
   * check abstained one gate deeper (the rung's extends-specific
   * kind gate, compatibleSuperclassKind("record","class") is
   * false), so this gate is the kind-paired closure the finding
   * requested, not the sole preventer — cell 40 pins the
   * fail-closed behavior across both gates.
   *
   * <p>The D5-3 spelling set (#4994754626): the clause token
   * may name the sealed declaration by its SIMPLE name, its DOTTED
   * form, its PACKAGE-RELATIVE form (`Top.Base` over a nested
   * member, the probe receipts), or its DECLARED literal-`$`
   * spelling (`demo.Top$Usage` over a literal-`$` top-level, the
   * probes30 P5 receipt) — the matched token is carried into the
   * identity resolution; the clause keyword is the single-source
   * {@link #supertypeClauseKeyword} pairing.
   */
  private static boolean entrySupertypeNamesHeader(String header,
      String superSimpleName, String superDotted,
      String superPackageRelative, String declaredName, String kind,
      String superKind) {
    String clause = supertypeClauseKeyword(kind, superKind);
    if (clause == null) {
      return false;
    }
    return namesInClauseAny(header, clause, superSimpleName,
        superDotted, superPackageRelative, declaredName);
  }

  /**
   * The kind-paired supertype clause keyword of one permits entry
   *: an INTERFACE entry reads
   * `extends` over an interface superclass; a RECORD/ENUM entry
   * reads `implements` over an interface superclass (a superclass
   * `extends` is parse-illegal, the R351-3ctl receipts); a CLASS
   * entry reads `implements` over an interface superclass and
   * `extends` over a class one. Every other pairing is javac
   * error-typed and returns NULL.
   */
  private static String supertypeClauseKeyword(String kind,
      String superKind) {
    if ("interface".equals(kind)) {
      return "interface".equals(superKind) ? "extends" : null;
    }
    if ("record".equals(kind) || "enum".equals(kind)) {
      return "interface".equals(superKind) ? "implements" : null;
    }
    if ("class".equals(kind)) {
      return "interface".equals(superKind) ? "implements" : "extends";
    }
    return null;
  }

  /**
   * True when one keyword clause's names contain either spelling.
   * The clause end is the body brace, a positional permits clause,
   * or the header end — the EXTENDS-only malformed-order logic of
   * {@link #clauseEnd} does not apply to the implements clause (an
   * implements-before-extends check inside clauseEnd would reject
   * every legal class-implements read, the the).
   * The item-4 cap: the EXTENDS slice ALSO ends at the top-level
   * `implements` keyword (`final class Other extends Base implements
   * Flag{}` — the extends slice would swallow "Base implements Flag"
   * as one comma-free token and miss `Base`, the R351-A4b
   * over-decline receipt). EXTENDS-ARM-ONLY (the finding-9
   * guard): the implements read must NOT self-cap — an unconditional
   * cap breaks every class-implements check; and the malformed order
   * (implements before extends) yields an empty capped slice — the
   * entry rejects fail-closed. The slicing lives in
   * {@link #namesInClauseTokens} (the D3 round's extract; this
   * delegator keeps the boolean seam).
   */
  private static boolean namesInClause(String header, String keyword,
      String simpleName, String dottedName) {
    return namesInClauseAny(header, keyword, simpleName, dottedName);
  }

  /**
   * True when one keyword clause's names contain ANY of the given
   * spellings (the D5-3 reader: the permits-entry header
   * gate accepts the simple, dotted, package-relative, and declared
   * literal-`$` spellings of the sealed declaration).
   */
  private static boolean namesInClauseAny(String header, String keyword,
      String... spellings) {
    List<String> names = namesInClauseTokens(header, keyword);
    for (String spelling : spellings) {
      if (names.contains(spelling)) {
        return true;
      }
    }
    return false;
  }

  /**
   * One permits entry's declaration-identity match. A QUALIFIED
   * entry (item 14, the the) compares the
   * occurrence level's DOTTED FORM — located by unique render match
   * in the occurrence file, AMBIGUOUS OR MISSING ⇒ no match
   * (fail-closed) — with and without its package prefix; the
   * UNQUALIFIED arms keep the package-prefixed top-level reading and
   * the member `$`-join readings of the enclosing renders.
   */
  private static boolean permitsEntryMatches(
      SourceMetadataScannerState.SourceFile file,
      String level,
      String packagePrefix,
      List<String> enclosingRenders,
      String entry) {
    if (entry.indexOf('.') >= 0) {
      List<SourceMetadataScannerState.TypeInfo> declarations =
          new ArrayList<>();
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(file)) {
        if (SourceMetadataScanner.typeContaining(file, type.start())
            .equals(level)) {
          declarations.add(type);
        }
      }
      if (declarations.size() != 1) {
        return false;
      }
      String dotted = dottedFormOf(file, declarations.get(0));
      return entry.equals(dotted)
          || entry.equals(dropPackagePrefix(dotted,
              file.packageName()));
    }
    if (level.equals(packagePrefix + entry)) {
      return true;
    }
    for (String enclosingRender : enclosingRenders) {
      if (level.equals(enclosingRender + "$" + entry)) {
        return true;
      }
    }
    if (file.implicitClass()
        && level.equals(file.typeName() + "$" + entry)) {
      // The compact-file arm (the CR2 fold, probed scu1c under the
      // pinned JDK 25): a same-CU permits entry may name the
      // implicit class's member by its SIMPLE name (javac-legal
      // in-file); the level renders the implicit-class $-join
      // ("X$Usage"), which neither the package-prefixed top-level
      // arm nor the enclosing-render joins can match — the consult
      // retained a LEGAL hierarchy. Same-file by construction (both
      // callers sit behind sealedPermitsOccurrence's
      // samePhysicalFile guard); the CROSS-FILE spelling remains
      // unnameable (P16/JEP-512, probed scu2b) and never matches
      // here.
      return true;
    }
    return false;
  }

  /**
   * The dotted form minus its package prefix (the package-relative
   * permits-entry reading, R351-A7c; a blank package or a
   * non-matching prefix returns the form unchanged).
   */
  private static String dropPackagePrefix(String dotted, String pkg) {
    return pkg.isEmpty() || !dotted.startsWith(pkg + ".")
        ? dotted : dotted.substring(pkg.length() + 1);
  }

  /**
   * The cyclic guard's back-edge name reader (an earlier round's
   * parsed read, the PMD-forced extraction — behavior identical): the
   * resolved superclass's direct extends names, FOLDED (an escaped
   * back-edge spelling — {@code \u0065xtends}, {@code Us\u0061ge} — is
   * real to javac but invisible to the tokenized literal read; the
   * pre-fix comparison missed the cycle and the error-typed CU flowed
   * toward a definite verdict, the RED receipt). NULL means the
   * malformed-header ABSTAIN (the guard's own
   * unestablishable-identity polarity, fail-closed). The javac
   * representation fact applies (an interface superclass's extends
   * rides the implements entries). The tokenized read is the R3
   * fallback.
   */
  private static List<String> backEdgeNames(ResolvedType resolved) {
    PermitsAstIndex.TypeFacts superFacts = parsedFactsAt(resolved.file(),
        resolved.declarationStart());
    if (superFacts != null) {
      if (superFacts.parseErrorsInHeader() > 0) {
        return null;
      }
      List<String> names = new ArrayList<>();
      for (PermitsAstIndex.SupertypeEntry entry
          : "interface".equals(typeKind(resolved))
              ? superFacts.implementsEntries()
              : superFacts.extendsEntries()) {
        //: a WILDCARD- or ARRAY-bearing back-edge entry can
        // never be admitted by name (the clean spelling names the
        // RAW type, not the javac-rejected shape) — the back-edge
        // identity is UNESTABLISHABLE, so the read takes the
        // malformed-header ABSTAIN (NULL, fail-closed) rather than
        // a clean not-cyclic.
        if (entry.wildcardPresent() || entry.arrayPresent()) {
          return null;
        }
        if (entry.extractable()) {
          names.add(entry.spelling());
        }
      }
      return names;
    }
    String superHeader = SourceMetadataScanner.maskStringLiterals(
        SourceMetadataScanner.stripComments(
            headerAtDeclaration(resolved.file(),
                resolved.declarationStart())));
    int extendsIndex = topLevelKeywordIndex(superHeader, "extends", 0);
    if (extendsIndex < 0) {
      return List.of();
    }
    //:
    // a DIRECT type-argument wildcard in the extends slice is
    // javac-rejected and typeNames strips it to
    // the clean name — a definitive not-cyclic over error-typed
    // source. The ABSTAIN mirrors the facts arm.
    if (sliceContainsWildcard(superHeader, extendsIndex,
        "extends".length(), true)) {
      return null;
    }
    int end = clauseEnd(superHeader, extendsIndex);
    if (end < 0 || end <= extendsIndex + "extends".length()) {
      return List.of();
    }
    return SourceMetadataScanner.typeNames(
        superHeader.substring(extendsIndex + "extends".length(), end));
  }

  /**
   * True when the resolved superclass's header extends the occurrence
   * level back (the DIRECT cyclic pair — the earlier review on;
   * javac: "cyclic inheritance", the r6-1 receipt): the occurrence
   * level's simple name is the last {@code $}-segment of its render,
   * and the pair must be same-file (a same-package namesake in
   * another file is a DIFFERENT declaration and never the cycle).
   *
   * <p>The item-15 IDENTITY consult: only a back-edge name that
   * EQUALS the occurrence's simple name triggers resolution (the
   * mass-over-decline trap — every other name cannot be the
   * occurrence declaration and stays not-cyclic, R351-A8); a
   * matching name resolves through the same full-universe consult
   * (recursion-guarded — the walk entry's set, 
   * threading recipe) at the SUPERCLASS's level, and the hit's
   * (file, declarationStart) compares against the occurrence
   * declaration's: a DIFFERENT declaration is javac-correctly
   * not-cyclic (the imported same-named back-edge, R351-A8); an
   * abstaining or unresolvable matching name fails CLOSED — the
   * identity is unestablishable, never a guessed not-cyclic
   * (R351-A8b); an unresolvable occurrence level likewise fails
   * closed. The back edge is checked across EVERY direct name
   *; qualified back-edge spellings
   * never equal the simple name and keep the pre-fix not-cyclic
   * answer.
   */
  private static boolean cyclicPairWithOccurrence(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String level,
      ResolvedType resolved,
      Set<String> inProgress) {
    if (!samePhysicalFile(resolved.file(), file)) {
      return false;
    }
    // The earlier parsed back-edge read (PR, the
    // PMD-forced extraction into backEdgeNames — behavior identical):
    // the escaped back-edge spellings are real to javac but invisible
    // to the tokenized literal read (the RED receipt); NULL means the
    // malformed-header ABSTAIN (the guard's own
    // unestablishable-identity polarity).
    List<String> names = backEdgeNames(resolved);
    if (names == null) {
      return true;
    }
    // an earlier review pass established: the back edge is checked across EVERY
    // direct name — `interface Base extends Extra, Usage` is cyclic
    // for `interface Usage extends Base` (the r11-8 javac receipt:
    // "cyclic inheritance involving Usage"), the first-name-only
    // form missed it.
    // The occurrence's simple name from the POSITIONAL chain head —
    // the last-$/. split cannot distinguish a literal $ inside an
    // identifier from a nesting join (C$X read as "X" missed the
    // verbatim C$X back-edge token; Top$1L read as "1L" instead of
    // "L"). The chain walk precedes the name pre-check: the
    // positional identity read governs the match (a per-consult
    // same-file typeDeclarations scan).
    List<SourceMetadataScannerState.TypeInfo> occurrenceChain =
        declarationChain(scanner, file, level);
    if (occurrenceChain == null || occurrenceChain.isEmpty()) {
      // The occurrence declaration cannot be located — the identity
      // is unestablishable; fail closed. The hoist makes this retain
      // UNCONDITIONAL for the null/ambiguous-chain shapes: the
      // predecessor order ran the names pre-check first and could
      // still read not-cyclic there (the mis-split miss); the
      // fail-closed direction now wins regardless of the back-edge
      // names.
      return true;
    }
    String occurrenceSimpleName = occurrenceChain.get(0).name();
    int occurrenceStart = occurrenceChain.get(0).start();
    if (!names.contains(occurrenceSimpleName)) {
      // The name-matched pre-check: no back-edge name equals the
      // occurrence's simple name ⇒ no resolution, not-cyclic.
      return false;
    }
    // The fresh-eyes round's finding 2: the kind gate must validate
    // EVERY resolved name on the back-edge clause, not only the
    // occurrence-named one — `interface Base extends Usage, ClassX`
    // is javac "interface expected here" even though the
    // occurrence-named Usage resolves kind-compatibly elsewhere; a
    // kind-incompatible RESOLVED tail name rejects the whole edge.
    // The #4994754629 gate: the tail resolves through the
    // IMPLEMENTS-CONTEXT consult (the kind gate skipped there) and
    // the kind is checked HERE — a SAME-CU class tail would
    // otherwise abstain at the rung's kind guard, read as the
    // classpath shape, and be skipped.
    // Unresolvable tail names (the classpath shape) stay unchecked
    // — the registered residual.
    for (String name : names) {
      TypeResolution tail = fullUniverseTypeFile(scanner, file,
          resolved.declaredName(), name, inProgress, true);
      if (tail.abstain() || tail.resolved() == null) {
        continue;
      }
      if (!compatibleSuperclassKind(typeKind(resolved),
          typeKind(tail.resolved()))) {
        return true;
      }
    }
    return occurrenceBackEdgeResolvesToOccurrence(scanner, file,
        resolved, names, occurrenceSimpleName, occurrenceStart,
        inProgress);
  }

  /**
   * The back-edge OCCURRENCE-IDENTITY loop (the PMD-forced extraction
   * — behavior identical, placement documented per AGENTS): each name
   * EQUALING the occurrence's simple name resolves through the
   * full-universe consult; a null hit fails CLOSED (R351-A8b), a
   * same-(file, declarationStart) hit is the DIRECT cycle (the r6-1
   * receipt), and a kind-incompatible resolved hit is error-typed (the
   * D3-T8 kind gate, the probes25-t8a receipt) — each returns true
   * (cyclic/reject); a hit resolving to a DIFFERENT declaration is
   * javac-correctly not-cyclic and falls through (R351-A8).
   */
  private static boolean occurrenceBackEdgeResolvesToOccurrence(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      ResolvedType resolved,
      List<String> names,
      String occurrenceSimpleName,
      int occurrenceStart,
      Set<String> inProgress) {
    for (String name : names) {
      if (!name.equals(occurrenceSimpleName)) {
        continue;
      }
      ResolvedType hit = backEdgeResolution(scanner, file, resolved,
          name, inProgress);
      if (hit == null) {
        return true;
      }
      if (samePhysicalFile(hit.file(), file)
          && hit.declarationStart() == occurrenceStart) {
        return true;
      }
      // The D3-T8 kind gate: the back
      // edge sits on the SUPERCLASS's header — an incompatible
      // pairing between typeKind(resolved) (the declaration whose
      // extends clause fires the javac error) and typeKind(hit) is
      // error-typed ("interface expected here") and rejects even
      // though the identity differs; the kind-compatible control
      // keeps the javac-correct continue.
      if (!compatibleSuperclassKind(typeKind(resolved), typeKind(hit))) {
        return true;
      }
    }
    return false;
  }

  /**
   * The D3-T8 back-edge identity consult (the PMD-forced extraction
   * from {@link #cyclicPairWithOccurrence} — behavior identical):
   * resolves ONE matching back-edge name at the superclass's level
   * through the walk entry's guard set and returns the hit, or NULL
   * on abstention (the caller fails closed).
   */
  private static ResolvedType backEdgeResolution(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      ResolvedType resolved,
      String name,
      Set<String> inProgress) {
    TypeResolution backEdge = fullUniverseTypeFile(scanner, file,
        resolved.declaredName(), name, inProgress);
    if (backEdge.abstain() || backEdge.resolved() == null) {
      return null;
    }
    return backEdge.resolved();
  }

  /**
   * The CROSS-CU binary-name collision (the earlier review rounds 6+8 on
   *): a same-package declaration in ANOTHER file rendering to
   * the match FQN ("duplicate class", the r6-2 receipt) — never
   * legal, always abstains. The the perf shape: other packages
   * skip the walk entirely; the render comparison prunes before the
   * O(declarations) locallyEnclosed scan; locals are skipped (javac
   * renames their binary forms).
   */
  private static boolean crossCuBinaryCollision(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String matchFqn) {
    for (SourceMetadataScannerState.SourceFile walked
        : walkedSources(scanner)) {
      if (samePhysicalFile(walked, file)
          || !walked.packageName().equals(file.packageName())
          || isCompactUnit(scanner, walked)) {
        continue;
      }
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(walked)) {
        if (matchFqn.equals(SourceMetadataScanner.typeContaining(
                walked, type.start()))
            && !locallyEnclosedOrFact(walked, type)) {
          return true;
        }
      }
    }
    return false;
  }

  /**
   * The extends-clause kind pairing: class-extends-class and
   * interface-extends-interface are legal; every other pairing is
   * error-typed (the earlier review on).
   */
  // Package-private (S2a): WildcardBindingSuppliers'
  // inheritedEdgeGatesValid calls this cross-class.
  static boolean compatibleSuperclassKind(
      String occurrenceKind, String matchKind) {
    return occurrenceKind.equals(matchKind)
        && ("class".equals(occurrenceKind)
            || "interface".equals(occurrenceKind));
  }

  /**
   * True when a BLOCK-LOCAL class of the spelling is IN SCOPE at the
   * occurrence over a SIZE-ONE declaration chain (item 19 /
   * B8): declared before the occurrence, its immediately enclosing
   * block still open there (the {@code innermostEnclosingBlock}
   * discipline generalized beyond the band form; the B2 switch-group
   * cap composes — a colon-group local out of scope past the next
   * label never shadows). Only size-one chains reach this check —
   * multi-level chains are the band guards' territory (they fire
   * between levels), and a top-level occurrence is never inside a
   * method block, so the containment test alone keeps it inert
   * there. Chain levels are excluded (the own-name candidate is
   * never a sibling shadow). The caller's chain rides in (the perf
   * fold; a NULL chain — unreachable here by consult order, the
   * HIGH-2 receipt — reads as no shadow).
   */
  private static boolean blockLocalShadowsOccurrence(
      List<SourceMetadataScannerState.TypeInfo> chain,
      SourceMetadataScannerState.SourceFile file,
      String spelling) {
    if (chain == null || chain.size() != 1) {
      return false;
    }
    int occurrence = chain.get(0).start();
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (!spelling.equals(type.name())
          || type.start() == occurrence
          || !SourceMetadataScannerTextLayer13.isLocalType(file, type)
          || type.start() >= occurrence) {
        continue;
      }
      int[] block = innermostEnclosingBlock(file, type.start());
      if (block != null && block[0] < occurrence
          && occurrence < switchGroupScopeEnd(file, type.start(),
              block)) {
        return true;
      }
    }
    return false;
  }

  /**
   * The same-package TOP-LEVEL resolution over the DECLARED universe
   * ({@link #walkedSources} — a declared-but-unselected root
   * resolves too, the T-3 cell-8 semantic, pinned by cell 29): any
   * declaration position, unique match (duplicates ABSTAIN — the
   * R11-2 count discipline, never a first-match). The occurrence's
   * own file stays EXCLUDED — the fallback BELOW the same-CU rung
   * : every own-file shape the rung answers never reaches
   * here, and the exclusion keeps the two consults disjoint.
   *
   * <p>NULL-CHAIN RECEIPT (the implementation round's HIGH-2 sweep,
   * verification note): the chain dereference in the kind gate below
   * is safe by CONSULT ORDER — the lexical rung abstains a null
   * (ambiguous) chain before this resolution runs; a consult
   * reordering must re-establish that or add the null check.
   */
  private static TypeResolution resolveSamePackageUnique(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String level,
      String simpleName,
      boolean implementsContext) {
    List<ResolvedType> matches = new ArrayList<>();
    for (DeclarationMatch match
        : samePackageTopLevelDeclarations(scanner, file, simpleName)) {
      matches.add(new ResolvedType(match.file(), match.declaredName(),
          match.declarationStart()));
    }
    if (matches.size() != 1) {
      return matches.isEmpty()
          ? TypeResolution.noneOf() : TypeResolution.abstainOf();
    }
    // The KIND gate (an earlier round's rule): the same
    // class/interface pairing rule as the same-CU rung — skipped in
    // the D3 implements-context variant (an implements clause
    // legally binds the class↔interface pairing); an unresolvable
    // occurrence level still abstains. The FINAL gate (item 10)
    // shares the skip.
    List<SourceMetadataScannerState.TypeInfo> occurrenceChain =
        declarationChain(scanner, file, level);
    if (occurrenceChain.isEmpty()
        || (!implementsContext
            && (!compatibleSuperclassKind(occurrenceChain.get(0).kind(),
                    typeKind(matches.get(0)))
                // The item-10 final gate (B1), sharing the kind
                // gate's implements-context skip.
                || superclassIsFinal(matches.get(0).file(),
                    matches.get(0).declarationStart())))) {
      return TypeResolution.abstainOf();
    }
    return TypeResolution.hitOf(matches.get(0));
  }

  /** The declared kind of one resolved type's declaration. */
  // Package-private (S2a): WildcardBindingSuppliers' edge
  // predicates call this cross-class.
  static String typeKind(ResolvedType resolved) {
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(resolved.file())) {
      if (type.start() == resolved.declarationStart()) {
        return type.kind();
      }
    }
    return "";
  }

  /**
   * One DOTTED spelling resolved against the walk: every walked
   * source's declarations compared by their dotted form (the
   * containment chain, each level's identifier VERBATIM — a literal
   * {@code $} inside one identifier is preserved, only the nesting
   * JOINS become dots); unique match ⇒ the hit; duplicates ⇒
   * abstain (R11-2); none ⇒ null (the caller abstains — an
   * unresolvable import is never trusted).
   */
  static ResolvedType resolveDotted(
      SourceMetadataScanner scanner, String dotted) {
    List<ResolvedType> matches = new ArrayList<>();
    for (SourceMetadataScannerState.SourceFile walked
        : walkedSources(scanner)) {
      if (isCompactUnit(scanner, walked)) {
        // The item-16 exclusion: a compact unit's members have
        // no canonical name a dotted import could spell (JEP 512) —
        // package-UNFILTERED here (this scan ignores packages).
        continue;
      }
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(walked)) {
        // An earlier review round established: a method-local class (and any
        // member nested inside one) renders the same dotted form as a
        // REAL declaration of that name (the containment chain joins
        // them identically) but has no canonical name — JLS 6.7 — so
        // no dotted import can ever name it; counting it would
        // double-match a legal import into a spurious abstention.
        // The item-6 M1 sweep: the parsed locallyEnclosed fact
        // (locallyEnclosedOrFact) is BROADER than the textual chain —
        // a class inside an ANONYMOUS body is JLS-locally-enclosed (no
        // canonical name) while the named-type chain never sees the
        // anonymous enclosure (probe receipt: Deep inside
        // new Object() { class Deep {} } parses localEnclosed=true) —
        // the textual miss let the dotted form count it toward the
        // UNIQUE match, the false-DEFINITE direction.
        if (locallyEnclosedOrFact(walked, type)) {
          continue;
        }
        if (dottedFormOf(walked, type).equals(dotted)) {
          matches.add(new ResolvedType(walked,
              SourceMetadataScanner.typeContaining(walked, type.start()),
              type.start()));
        }
      }
    }
    if (matches.size() != 1) {
      return null;
    }
    return matches.get(0);
  }

  /**
   * The item-5 facts-first local gate: the parsed locallyEnclosed
   * fact when the index owns the file, the textual containment walk
   * otherwise (the R3 fallback).
   */
  private static boolean locallyEnclosedOrFact(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo type) {
    PermitsAstIndex.TypeFacts facts = parsedFactsAt(file, type.start());
    if (facts != null) {
      return facts.locallyEnclosed();
    }
    return locallyEnclosed(file, type);
  }

  /**
   * True when the declaration IS a local type or its containment
   * chain passes through one — the {@link #resolveDotted} exclusion
   * (local classes have no canonical name, JLS 6.7).
   */
  private static boolean locallyEnclosed(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo type) {
    if (SourceMetadataScannerTextLayer13.isLocalType(file, type)) {
      return true;
    }
    SourceMetadataScannerState.TypeInfo current = type;
    while (true) {
      SourceMetadataScannerState.TypeInfo innermost = null;
      for (SourceMetadataScannerState.TypeInfo candidate
          : SourceMetadataScanner.typeDeclarations(file)) {
        if (candidate.start() < current.start()
            && current.start() < candidate.end()
            && (innermost == null || candidate.start() > innermost.start())) {
          innermost = candidate;
        }
      }
      if (innermost == null) {
        return false;
      }
      if (SourceMetadataScannerTextLayer13.isLocalType(file, innermost)) {
        return true;
      }
      current = innermost;
    }
  }

  /**
   * The DOTTED form of one declaration (R19/R20): built from the
   * DECLARATION CONTAINMENT CHAIN — each level's identifier
   * VERBATIM (a literal {@code $} inside one identifier is
   * preserved: a top-level {@code Outer$Base} stays
   * {@code Outer$Base}), only the nesting JOINS become dots. The
   * {@code $}-form is internal — a source {@code Outer$Base} never
   * names the nested {@code Outer.Base} (the P18 javac receipt).
   */
  private static String dottedFormOf(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo type) {
    // The item-5 facts-first read: the parsed DOTTED name (the
    // package, then the enclosing named-class chain of simple names
    // verbatim — only the nesting joins become dots) replaces the
    // textual containment chain; the textual arm is the R3 fallback.
    PermitsAstIndex.TypeFacts facts = parsedFactsAt(file, type.start());
    if (facts != null) {
      return facts.dottedName();
    }
    List<String> chain = new ArrayList<>();
    chain.add(type.name());
    SourceMetadataScannerState.TypeInfo current = type;
    while (true) {
      SourceMetadataScannerState.TypeInfo innermost = null;
      for (SourceMetadataScannerState.TypeInfo candidate
          : SourceMetadataScanner.typeDeclarations(file)) {
        if (candidate.start() < current.start()
            && current.start() < candidate.end()
            && (innermost == null || candidate.start() > innermost.start())) {
          innermost = candidate;
        }
      }
      if (innermost == null) {
        break;
      }
      chain.add(innermost.name());
      current = innermost;
    }
    Collections.reverse(chain);
    String pkg = file.packageName();
    return (pkg.isBlank() ? "" : pkg + ".") + String.join(".", chain);
  }

  /**
   * The declaration-identity spellings of one resolved declaration
   * (D01's literal-$ completion; probes B1-B4c, pinned
   * 17.0.21.1+2): the SIMPLE name is the declaration's own
   * identifier — a literal {@code $} inside it preserved
   * ({@code permits p.C$X} names the top-level C$X; the mangled
   * {@code p.C.X} is javac "not visible") — and the DOTTED form is
   * {@link #dottedFormOf} over the POSITIONAL TypeInfo (only the
   * NESTING JOINS become dots; the package rides exactly once). The
   * predecessor derivation ({@code declaredName()} split at the last
   * {@code $}/{@code .} delimiter, then
   * {@code replace('$', '.')}) mangled literal-$ identifiers AND
   * mis-split a literal-$ top-level name into a nested reading.
   *
   * <p>NULL (the whole pair) when the positional declaration is not
   * found or the declaration is LOCALLY ENCLOSED (JLS 6.7: no
   * permits or supertype-clause entry can ever name it — every
   * caller takes its fail-closed direction, the predecessor
   * matcher's lookup-failure retain receipt generalized to the
   * whole spelling pair). A COMPACT-FILE declaration
   * ({@code file.implicitClass()}) keeps the SIMPLE spelling — a
   * same-CU permits entry CAN name the member by its simple name
   * (probed: the compact-member permits compiles in-file) — and
   * NULLS the DOTTED form ({@code dottedFormOf}'s chain DROPS the
   * implicit-class level — the form would collide with a real
   * top-level name; cross-file spellings are javac "cannot find
   * symbol", the P16/JEP-512 receipt). Dotted-dependent comparisons
   * null-guard; the permits matcher's simple arm for these members
   * is additionally gated same-physical-file.
   */
  private record DeclaredSpellings(String simple, String dotted) {}

  private static DeclaredSpellings declaredSpellingsOf(
      ResolvedType type) {
    for (SourceMetadataScannerState.TypeInfo info
        : SourceMetadataScanner.typeDeclarations(type.file())) {
      if (info.start() == type.declarationStart()) {
        if (locallyEnclosedOrFact(type.file(), info)) {
          return null;
        }
        if (type.file().implicitClass()) {
          return new DeclaredSpellings(info.name(), null);
        }
        return new DeclaredSpellings(info.name(),
            dottedFormOf(type.file(), info));
      }
    }
    return null;
  }

  /**
   * The naming-family form (the sibling sweep / matched-token /
   * entry-identity consults, all SAME-FILE machineries): the
   * compact-member NULL dotted form degrades to the simple name —
   * the implicit-class member has no qualifiable dotted spelling
   * (P16), so the dotted comparisons match simple-equal entries
   * only and a QUALIFIED entry never matches (the javac-rejected
   * direction). NULL passes through NULL (the caller's fail-closed
   * direction).
   */
  private static DeclaredSpellings namingSpellingsOf(
      ResolvedType resolved) {
    DeclaredSpellings spellings = declaredSpellingsOf(resolved);
    if (spellings == null) {
      return null;
    }
    return spellings.dotted() != null ? spellings
        : new DeclaredSpellings(spellings.simple(), spellings.simple());
  }

  /**
   * True when an accessible member type of the name is declared
   * DIRECTLY on the resolved superclass and inherited into the
   * occurrence's package — the accessibility consult REUSES
   * {@code InheritedSuperclassResolution.isInheritedIntoPackage}
   * (WIDENED private → package-private for this reuse:
   * visibility-only, behavior identical, the legacy lane
   * byte-identical; the helper inherits its lane-tested status
   * and the JLS 9.5 interface-enclosed implicit-public receipt):
   * private members never are, and package-private members only
   * within the superclass's own package; public and protected
   * members always are.
   */
  private static boolean inheritedMemberHit(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile superclass,
      String superTypeName,
      String simpleName,
      String subclassPackage,
      int ownerDeclarationStart) {
    for (SourceMetadataScannerState.TypeInfo member
        : SourceMetadataScanner.typeDeclarations(superclass)) {
      if (!simpleName.equals(member.name())) {
        continue;
      }
      if (!SourceMetadataScanner.typeContaining(
              superclass, member.start())
          .equals(superTypeName + "$" + simpleName)) {
        continue;
      }
      // The DIRECT-MEMBERSHIP requirement (the earlier review on
      //): a LOCAL class's member can render string-equal to
      // <superTypeName>$<simpleName> when a literal-$ top-level name
      // collides with the local's $-ordinal render — the member must
      // sit positionally inside the RESOLVED declaration (the local
      // L's member is not a member of the top-level Top$1L; the
      // local-resolved own-name shape keeps its legitimate members —
      // the member's innermost enclosing declaration IS the
      // resolved type).
      if (!isDirectMemberOf(superclass, member, superTypeName,
          ownerDeclarationStart)) {
        continue;
      }
      if (InheritedSuperclassResolution.isInheritedIntoPackage(
          scanner, superclass, member, subclassPackage)) {
        return true;
      }
    }
    return false;
  }

  /**
   * The DIRECT members of the spelling on the resolved declaration
   * (the render equality PLUS the resolved-declaration positional
   * identity — an earlier round's sweep receipt).
   */
  private static List<SourceMetadataScannerState.TypeInfo> directMembersOf(
      SourceMetadataScannerState.SourceFile file,
      String ownerRender,
      int ownerDeclarationStart,
      String spelling) {
    List<SourceMetadataScannerState.TypeInfo> members = new ArrayList<>();
    for (SourceMetadataScannerState.TypeInfo member
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (spelling.equals(member.name())
          && SourceMetadataScanner.typeContaining(
              file, member.start()).equals(ownerRender + "$" + spelling)
          && isDirectMemberOf(file, member, ownerRender,
              ownerDeclarationStart)) {
        members.add(member);
      }
    }
    return members;
  }

  /**
   * True when the member's INNERMOST enclosing declaration is the
   * type rendering {@code ownerRender} — the member is a DIRECT
   * member of the resolved declaration, not a render-collision
   * match from a sibling local class (the earlier review on:
   * a local class's {@code $}-ordinal render can string-equal a
   * literal-{@code $} top-level name; the local's members are not
   * the top-level type's members).
   */
  // Package-private (S2a): WildcardBindingSuppliers'
  // memberTypesOfName and TextLayer12's levelDeclaresMemberType call
  // this cross-class.
  static boolean isDirectMemberOf(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo member,
      String ownerRender,
      int ownerDeclarationStart) {
    SourceMetadataScannerState.TypeInfo innermost = null;
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (type.start() < member.start()
          && member.start() < type.end()
          && (innermost == null || type.start() > innermost.start())) {
        innermost = type;
      }
    }
    return innermost != null
        && innermost.start() == ownerDeclarationStart
        && SourceMetadataScanner.typeContaining(
            file, innermost.start()).equals(ownerRender);
  }

  /**
   * The supplier-lane immediate-edge consult (R17-2/3/4, A6): true when
   * the prefix's resolved SUPERCLASS edge is hierarchy-valid — the
   * DIRECT cyclic pair and the sealed-permits admission (incl. the
   * R17-4 non-sealed modifier rule). Accessibility/final/kind gates
   * stay at the SUPPLIERS side; SOURCE-RESOLVED superclasses only (A6
   * scope — the sealed-binary residual is registered).
   */
  static boolean supplierEdgeValid(SourceMetadataScanner scanner,
      ResolvedType prefixType, ResolvedType resolved,
      Set<String> inProgress) {
    if (cyclicPairWithOccurrence(scanner, prefixType.file(),
        prefixType.declaredName(), resolved, inProgress)) {
      return false;
    }
    return supplierSealedEdgeAdmits(scanner, prefixType, resolved,
        inProgress);
  }

  /**
   * The R17-3 sealed-permits admission for the supplier lanes: same-file
   * delegates to {@link #sealedPermitsOccurrence}; CROSS-FILE is the
   * supplier lane's DIRECTIONAL extension: a sealed superclass's
   * EXPLICIT permits clause must resolve and list THE PREFIX
   * declaration ({@link #permitsEntryAdmitsSupertype} — every entry
   * resolves to a validated direct subtype, uniquely by identity),
   * a sealed
   * superclass OMITTING the permits clause REJECTS
   * ({@link #permitsEntryAdmitsSupertype}'s permits-omitted arm
   * returns false — the same-CU permits-omitted INFERENCE is the
   * same-file arm's own, delegated below, and never fires
   * cross-file), and the extending declaration must carry the
   * sealed-hierarchy modifier. A permits clause on a NON-sealed
   * superclass rejects (r16-3); a NON-SEALED prefix over a non-sealed
   * superclass rejects (R17-4).
   */
  private static boolean supplierSealedEdgeAdmits(
      SourceMetadataScanner scanner,
      ResolvedType prefixType,
      ResolvedType resolved,
      Set<String> inProgress) {
    // The F1 fold: the @interface guard at the consult's
    // entry — implementsNames' own F4 receipt contract ("any new
    // caller consuming this list for an unkinded prefix must apply
    // its own isAnnotationType check BEFORE treating the entries as
    // live supertypes"). An @interface prefix with a textual
    // extends/implements clause is javac-rejected on the facts lane
    // (hierarchyEdgesValid's annotationPrefix branch); reaching the
    // R17-4 tail here would clear over the rejected source — the
    // lane divergence the guard closes. A bare @interface has no
    // resolved superclass and never reaches this consult.
    if (isAnnotationType(prefixType.file(),
            prefixType.declarationStart())) {
      return false;
    }
    if (samePhysicalFile(resolved.file(), prefixType.file())) {
      return sameFileSealedEdgeAdmits(scanner, prefixType, resolved,
          inProgress);
    }
    // D04 : the cross-file arm is FACTS-FIRST — the superHeader
    // build and the malformed-permits gate run ONLY on the
    // crossFileFacts == null fallback branch (mirroring the same-file
    // arm's structure above); the facts arm reads the parsed permits
    // presence. The SHARED consult matches: its textual
    // malformed gate fires only when the caller PASSES a header — on
    // facts-owned files the passed header is null and the parsed
    // presence decides.
    PermitsAstIndex.TypeFacts crossFileFacts = parsedFactsAt(
        resolved.file(), resolved.declarationStart());
    String superHeader = null;
    if (crossFileFacts == null) {
      superHeader = SourceMetadataScanner.maskStringLiterals(
          SourceMetadataScanner.stripComments(
              headerAtDeclaration(resolved.file(),
                  resolved.declarationStart())));
      if (malformedPermitsIndex(superHeader, 0) >= 0) {
        return false;
      }
    } else if (crossFileFacts.parseErrorsInHeader() > 0) {
      // A recovered-but-error-typed header can parse permits back
      // EMPTY or drop the sealed flag — both fail-open directions
      // closed here (the plan-§4 uniform gate, firing for BOTH the
      // sealed and non-sealed branches below).
      return false;
    }
    boolean sealedSuperclass = superclassIsSealed(
        resolved.file(), resolved.declarationStart());
    // The permits-on-NON-sealed reject reads the
    // PARSED permits presence when the index owns the file (an escaped
    // \u0070ermits spelling is invisible to the textual scan); a
    // SEALED superclass's permits are LEGAL — the gate is non-sealed
    // branch only, so the permits index is computed INSIDE the branch
    // (consumed nowhere else, behavior identical).
    if (!sealedSuperclass) {
      // r16-3 unchanged; R18-2: the
      // sealed direct supertype may be a SUPERINTERFACE (JLS 8.1.1.2)
      // — the R17-4 reject fires only when NO sealed direct
      // supertype admits the prefix.
      int permitsIndex = crossFileFacts != null
          ? (!crossFileFacts.permits().isEmpty() ? 0 : -1)
          : positionalPermitsIndex(superHeader, 0);
      if (permitsIndex >= 0) {
        return false;
      }
      // the earlier threading: the header is built ONCE and threaded
      // (implementsNames + the consult's gate share it).
      String prefixHeader = preparedHeaderOf(prefixType);
      return sealedSuperinterfaceAdmits(scanner, prefixType,
          implementsNames(prefixType, prefixHeader), inProgress,
          false, new HashSet<>(), prefixHeader);
    }
    // The sealed-hierarchy modifier requirement (the r13-a receipt):
    // final, sealed, or non-sealed on the extending declaration.
    if (!extendingDeclarationHasSealedModifier(prefixType.file(),
        prefixType.declaredName())) {
      return false;
    }
    // The admission (malformed gate, cross-file
    // permits-omitted reject, A13 entry matching) is the
    // SHARED permitsEntryAdmitsSupertype consult. The cross-file
    // permits-omitted REJECT is javac-grounded by probe
    // (, pinned 17.0.21.1+2: a sealed class
    // omitting permits with a subclass in ANOTHER file of the SAME
    // package — one javac run — is REJECTED, "sealed class must
    // have subclasses"; the JLS module-wide-inference claim
    // does not hold at this shape; the same-CU inference is the
    // permits-omitted arm's own).
    // §35 + F1: the
    // cross-file sealed-superclass and superinterface admissions must
    // BOTH pass; the flag form subsumes the empty-implements guard.
    // The pre-built superHeader is REUSED (the facts==null arm
    // already paid the strip+mask chain; a null header means the
    // facts arm owns the file and the consult builds its own).
    // the earlier threading: the header is built ONCE and threaded.
    String prefixHeader = preparedHeaderOf(prefixType);
    return permitsEntryAdmitsSupertype(scanner, resolved, prefixType,
        inProgress, superHeader)
        && sealedSuperinterfaceAdmits(scanner, prefixType,
            implementsNames(prefixType, prefixHeader),
            inProgress, true, new HashSet<>(), prefixHeader);
  }

  /**
   * The SAME-FILE arm of the supplier sealed-edge admission: the
   * non-sealed-superclass branch checks only the permits clause
   * (facts-first, textual fallback) and dispatches to the
   * superinterface consult or the R17-4 non-sealed clear; a sealed
   * superclass keeps the full same-file machinery — the superclass
   * and superinterface admissions must BOTH pass (§35 + F1).
   */
  private static boolean sameFileSealedEdgeAdmits(
      SourceMetadataScanner scanner,
      ResolvedType prefixType,
      ResolvedType resolved,
      Set<String> inProgress) {
    // The same-file R17-4 gap:
    // the delegation's non-sealed-superclass branch checks only
    // the permits clause — the R18-2/B.1 fold: the
    // superinterface consult runs for PLAIN prefixes too (the
    // modifier requirement rejects them over a sealed
    // superinterface — javac "sealed, non-sealed or final
    // modifiers expected"); the sealed-superclass shapes stay
    // with the full same-file machinery (the modifier rules
    // ride sealedPermitsOccurrence's own branches).
    if (!superclassIsSealed(resolved.file(),
            resolved.declarationStart())) {
      // The G2 fold: the
      // FACTS-FIRST arm — a unicode-escaped permits spelling
      // (JLS 3.3 folds before lexing; javac rejects in Attr, so
      // parseErrorsInHeader==0 and no upstream facts gate
      // retains it) is invisible to the textual keyword scan;
      // the parsed permits presence decides when the index owns
      // the file, the textual scan stays the fallback.
      PermitsAstIndex.TypeFacts superFacts = parsedFactsAt(
          resolved.file(), resolved.declarationStart());
      // The textual header is read ONLY on the fallback path (the
      // supplier-lane hot-path discipline). The plan-§4 uniform
      // gate every sibling facts arm applies: a parse error inside
      // the header window RETAINS — the permits
      // list can parse back empty over an
      // error-typed header (the F5 empty-slice rule), reading
      // permits-absent where the textual arm would have declined.
      if (superFacts != null) {
        if (superFacts.parseErrorsInHeader() > 0
            || !superFacts.permits().isEmpty()) {
          return false;
        }
      } else {
        // The header is read ONCE into a local — the full
        // slice+strip+mask chain is the fallback arm's hot-path
        // cost.
        String fallbackHeader = preparedHeaderOf(resolved);
        if (malformedPermitsIndex(fallbackHeader, 0) >= 0
            || positionalPermitsIndex(fallbackHeader, 0) >= 0) {
          return false;
        }
      }
      String prefixHeader = preparedHeaderOf(prefixType);
      List<String> implementsList = implementsNames(prefixType,
          prefixHeader);
      if (!implementsList.isEmpty()) {
        // REGISTERED RESIDUAL (follow-up, the ~5475 union row):
        // the fresh set means a cross-clause duplicate reaching this
        // consult through the NON-sealed branch (where the superclass
        // half is NOT a sealed adjudication) does not dedup — see the
        // 6-arg sealedSuperinterfaceAdmits javadoc.
        return sealedSuperinterfaceAdmits(scanner, prefixType,
            implementsList, inProgress, false, new HashSet<>(),
            prefixHeader);
      }
      // No implements clause: the R17-4 rule over the ordinary
      // superclass (non-sealed rejects, plain clears).
      return !declaresNonSealed(prefixType.file(),
          prefixType.declarationStart());
    }
    // The sealed-SUPERCLASS and the
    // superinterface admission must BOTH pass.
    boolean superclassAdmits = sealedPermitsOccurrence(scanner,
        prefixType.file(), prefixType.declaredName(), resolved,
        inProgress);
    // §35 + the F1 fold: the flag form subsumes the
    // empty-implements guard (a sealed superclass already provides
    // the sealed direct supertype). the earlier threading: header ONCE.
    String sealedBranchHeader = preparedHeaderOf(prefixType);
    return superclassAdmits
        && sealedSuperinterfaceAdmits(scanner, prefixType,
            implementsNames(prefixType, sealedBranchHeader),
            inProgress, true, new HashSet<>(), sealedBranchHeader);
  }

  /** The comment-stripped, literal-masked header — the shared read
   *  (the predicate builds it once and
   *  threads it; the discipline matches the Suppliers side). */
  static String preparedHeaderOf(
      WildcardBindingUniverse.ResolvedType prefixType) {
    return SourceMetadataScanner.maskStringLiterals(
        SourceMetadataScanner.stripComments(headerAtDeclaration(
            prefixType.file(), prefixType.declarationStart())));
  }

  /**
   * (the TEXTUAL lane): a WILDCARD token inside the extends or
   * implements clause SLICE of the comment-stripped, literal-masked
   * header — the textual counterpart of the facts lane's
   * {@code wildcardPresent} entry flag. The textual readers
   * ({@link #implementsNames}, the Suppliers-side
   * {@code parseExtendsClause} via
   * {@code SourceMetadataScanner.typeNames}) STRIP generic
   * arguments, so a wildcard-carrying {@code I<?>} reads the clean
   * "I" and the entry would sail through as an admitted clean name;
   * only a DIRECT type-argument {@code ?} (angle depth 1) is
   * javac-rejected in EVERY supertype clause position — class
   * implements AND interface/class extends (,
   * pinned 17.0.21.1+2: the "extends wildcards are legal"
   * claim is REFUTED — "unexpected type" in both arms) — nested
   * wildcards are legal Java and never flag
   * (the probes-wildcard-depth receipts);
   * the type-parameter section's own {@code extends} bounds sit at
   * angle depth and never enter the slice — {@code
   * topLevelKeywordIndex} skips them; literals are masked;
   * annotation arguments are paren-shielded).
   */
  static boolean textualWildcardInClauses(String preparedHeader) {
    int extendsIndex = topLevelKeywordIndex(preparedHeader,
        "extends", 0);
    if (extendsIndex >= 0
        && sliceContainsWildcard(preparedHeader, extendsIndex,
            "extends".length(), true)) {
      return true;
    }
    int implementsIndex = topLevelKeywordIndex(preparedHeader,
        "implements", 0);
    return implementsIndex >= 0
        && sliceContainsWildcard(preparedHeader, implementsIndex,
            "implements".length(), false);
  }

  /**
   * The clause slice's wildcard scan — the clauseNames/clauseEnd END
   * discipline (the extends arm's top-level implements cap, the
   * positional permits cap, the top-level brace cap), PAREN-SHIELDED
   * (an annotation argument's ternary {@code ?} never reads as a
   * wildcard; a supertype-position wildcard never sits inside
   * parens). Package-private: the Suppliers-side textual
   * parseExtendsClause reuses it (one slice-wildcard discipline
   * across the lanes).
   */
  static boolean sliceContainsWildcard(
      String header, int clauseIndex, int clauseLength,
      boolean extendsClause) {
    int end = header.length();
    int permitsIndex = positionalPermitsIndex(header, clauseIndex);
    if (permitsIndex >= 0) {
      end = permitsIndex;
    }
    if (extendsClause) {
      int topLevelImplements = topLevelKeywordIndex(header,
          "implements", clauseIndex);
      if (topLevelImplements >= 0) {
        end = Math.min(end, topLevelImplements);
      }
    }
    HeaderDepths braceDepths = new HeaderDepths();
    for (int index = clauseIndex; index < header.length(); index++) {
      braceDepths.update(header, index);
      if (braceDepths.paren == 0 && braceDepths.angle == 0
          && header.charAt(index) == '{') {
        end = Math.min(end, index);
        break;
      }
    }
    if (end <= clauseIndex + clauseLength) {
      return false;
    }
    HeaderDepths depths = new HeaderDepths();
    for (int index = clauseIndex + clauseLength; index < end;
        index++) {
      depths.update(header, index);
      // Javac-exact (probes w1-w8, pinned 17.0.21.1+2): only a
      // DIRECT type-argument wildcard is rejected ("unexpected
      // type"/parse error — G<?>, G<? extends X>, G<?[]>); NESTED
      // wildcards are legal Java (G<L<?>>, G<G<?>[]>) — flag '?' only
      // at the clause's first angle level.
      if (depths.paren == 0 && depths.angle == 1
          && header.charAt(index) == '?') {
        return true;
      }
    }
    return false;
  }

  /**
   * The permits slice's END bound (CC fold, behavior
   * identical): the header length, capped by the top-level extends
   * clause's end when the permits clause follows it.
   */
  private static int permitsSliceEnd(String superHeader,
      int permitsIndex) {
    int extendsIndex = topLevelKeywordIndex(superHeader, "extends", 0);
    int end = extendsIndex < 0
        ? superHeader.length()
        : clauseEnd(superHeader, extendsIndex);
    if (end < 0 || end <= permitsIndex) {
      end = superHeader.length();
    }
    return Math.min(end, superHeader.length());
  }

  /**
   * The permits slice's DIRECT-argument wildcard scan : same
   * javac-exact depth-1 discipline as {@link #sliceContainsWildcard}
   * (probe w9: {@code permits G<?>} is a parse error; nested
   * wildcards are legal), over the closed slice
   * [from, close).
   */
  private static boolean permitsSliceWildcardPresent(
      String superHeader, int from, int close) {
    HeaderDepths depths = new HeaderDepths();
    for (int index = from; index < close && index < superHeader.length();
        index++) {
      depths.update(superHeader, index);
      if (depths.paren == 0 && depths.angle == 1
          && superHeader.charAt(index) == '?') {
        return true;
      }
    }
    return false;
  }

  /**
   * The R18-2 fold: the
   * implements-clause names of one resolved prefix's masked header —
   * the slice parse mirrors {@code parseExtendsClause}'s discipline
   * (T-4 uniform empty-slice rule; typeNames generic-argument
   * stripping). The HEADER-THREADED 2-arg form is the only shape
   * (: the 1-arg convenience overload retired with the
   * threading).
   */
  // REGISTERED RESIDUAL: the feeding read is still TEXTUAL — an
  // escaped \u0069mplements keyword is invisible to
  // topLevelKeywordIndex (Q17bs/Q17bu hazard class). The facts-first
  // kind-paired arm is the follow-up's scope.
  static List<String> implementsNames(
      WildcardBindingUniverse.ResolvedType prefixType,
      String preparedHeader) {
    // F4 receipt: reports the RAW clause list — the
    // @interface reject lives in hierarchyEdgesValid's
    // annotationPrefix branch; a defensive isAnnotationType guard HERE
    // would silently disable that reject. Any new caller for an
    // unkinded prefix must apply its own isAnnotationType check FIRST.
    // B.3: the slice is COMMENT-STRIPPED before masking
    // (D3-T8 — a commented name must never feed typeNames).
    String header = preparedHeader;
    // An
    // INTERFACE prefix's supertypes ride the EXTENDS clause; a CLASS
    // prefix with BOTH clauses reads ONLY the implements slice here
    // (the extends half owns the superclass edge through its own
    // consult — implementsNames never reports it). An interface's
    // (javac-illegal) IMPLEMENTS entries must not silently vanish
    // for the Universe-internal consumers — the interface-with-implements
    // shape reads BOTH slices so the kind gate downstream rejects.
    int implementsIndex = topLevelKeywordIndex(header, "implements", 0);
    int extendsIndex = topLevelKeywordIndex(header, "extends", 0);
    boolean interfacePrefix = "interface".equals(typeKind(prefixType));
    // The both-slices rule: an interface with BOTH
    // clauses is javac-ILLEGAL — both slices read so the entries
    // reach the consult. The REJECT fires upstream, never in this
    // consult's kind gate: on
    // the facts path the shape is a header PARSE error
    // retained by
    // hierarchyEdgesValid's parseErrorsInHeader gate; on the textual
    // fallback plainInterfaceWithImplements rejects. The entries are
    // the reject SIGNAL only in the sense that they mark the shape
    // for those gates.
    if (interfacePrefix && extendsIndex >= 0 && implementsIndex >= 0) {
      List<String> both = new ArrayList<>(
          clauseNames(header, extendsIndex, "extends".length()));
      both.addAll(
          clauseNames(header, implementsIndex, "implements".length()));
      return both;
    }
    int clauseIndex = -1;
    int clauseLength = 0;
    if (implementsIndex >= 0) {
      clauseIndex = implementsIndex;
      clauseLength = "implements".length();
    }
    if (extendsIndex >= 0
        && interfacePrefix) {
      clauseIndex = extendsIndex;
      clauseLength = "extends".length();
    }
    if (clauseIndex < 0) {
      return List.of();
    }
    return clauseNames(header, clauseIndex, clauseLength);
  }

  /**
   * The §35 slice grammar (5023133790): the slice ends at the first
   * top-level '{' OR a permits clause — never swallowing the clause.
   */
  private static List<String> clauseNames(
      String header, int clauseIndex, int clauseLength) {
    HeaderDepths depths = new HeaderDepths();
    int end = header.length();
    int permitsIndex = positionalPermitsIndex(header, clauseIndex);
    if (permitsIndex >= 0) {
      end = permitsIndex;
    }
    // D03 : the EXTENDS slice ALSO ends at the top-level
    // `implements` keyword — `interface I extends A implements B`
    // must not swallow "A implements B" into one comma-free token
    // (the namesInClauseTokens extends-arm cap, mirrored; the
    // implements read never self-caps).
    if (header.regionMatches(clauseIndex, "extends", 0,
            "extends".length())) {
      int topLevelImplements = topLevelKeywordIndex(header,
          "implements", clauseIndex);
      if (topLevelImplements >= 0) {
        end = Math.min(end, topLevelImplements);
      }
    }
    for (int index = clauseIndex; index < header.length(); index++) {
      depths.update(header, index);
      if (depths.paren == 0 && depths.angle == 0
          && header.charAt(index) == '{') {
        end = Math.min(end, index);
        break;
      }
    }
    if (end <= clauseIndex + clauseLength) {
      return List.of();
    }
    return SourceMetadataScanner.typeNames(
        header.substring(clauseIndex + clauseLength, end));
  }

  /**
   * True when the declaration is a RECORD or ENUM kind (B.2):
   * both are implicitly final (JLS 8.10/8.9) and legal
   * permitted subtypes without explicit modifiers. Reads the header
   * AT the keyword — the leading token IS the kind.
   */
  static boolean declaresRecordOrEnum(
      SourceMetadataScannerState.SourceFile file, int declarationStart) {
    // Kind derivation: TYPE-DECLARATION
    // match at the offset (whitespace-tolerant; startsWith missed
    // newline-separated headers). @interface hazard: kind() reads
    // "interface" for annotation types — isAnnotationType is the
    // separate preceding check.
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (type.start() == declarationStart) {
        return "record".equals(type.kind())
            || "enum".equals(type.kind());
      }
    }
    return false;
  }

  /**
   * True when the declaration is an ANNOTATION type (@interface —
   * B.4, javac probe: "'extends' not allowed for
   * @interfaces"): an @interface prefix with an extends clause is
   * ALWAYS javac-rejected and is never a valid permitted subtype.
   * The primary read is the @ immediately preceding the keyword
   * start, with the bounded backward scan as the second arm.
   */
  static boolean isAnnotationType(
      SourceMetadataScannerState.SourceFile file, int declarationStart) {
    // Facts-first arm: javac's Tree.Kind is AUTHORITATIVE —
    // the textual reads below miss a unicode-escaped
    // {@code \u0040interface} spelling. NULL facts keep the textual
    // arms (R3 fallback).
    PermitsAstIndex.TypeFacts facts =
        parsedFactsAt(file, declarationStart);
    if (facts != null) {
      return facts.kind()
          == com.sun.source.tree.Tree.Kind.ANNOTATION_TYPE;
    }
    // The type-declaration start positions the KEYWORD, one past the
    // `@`. Two reads, either suffices: (1) the @ immediately
    // preceding the keyword start; (2) the UNBOUNDED backward scan
    // over the comment-stripped prefix (L3: '@' and
    // 'interface' are SEPARATE TOKENS per JLS 9.6.1). A prefix starting
    // inside an unterminated comment reads false (a registered
    // fail-open residual; the facts-first arm above owns the
    // parse-owned files).
    if (declarationStart < 0) {
      return false;
    }
    String source = file.structuralSource();
    if (declarationStart > 0
        && source.charAt(declarationStart - 1) == '@') {
      return true;
    }
    return nearestPreKeywordTokenIsAt(source, declarationStart);
  }

  /**
   * The unbounded backward walk (L3 fold): the nearest
   * non-whitespace token of the comment-stripped prefix before the
   * keyword start is the interface's own {@code @} — an
   * annotation-with-arguments ends in ')' or an identifier char,
   * never '@'. A prefix starting inside an unterminated comment
   * strips to whitespace and reads false (a registered fail-open
   * residual; the facts arm owns every parse-recoverable file).
   */
  static boolean nearestPreKeywordTokenIsAt(
      String source, int declarationStart) {
    String strippedPrefix = SourceMetadataScanner.stripComments(
        source.substring(0, declarationStart));
    for (int index = strippedPrefix.length() - 1; index >= 0;
        index--) {
      char current = strippedPrefix.charAt(index);
      if (Character.isWhitespace(current)) {
        continue;
      }
      return current == '@';
    }
    return false;
  }

  /**
   * The R18-2 fold: the SEALED-SUPERINTERFACE admission — JLS 8.1.1.2
   * makes a sealed direct SUPERINTERFACE a valid sealed direct
   * supertype, so the R17-4 reject fires only when NO sealed direct
   * supertype admits the prefix. Rules: a resolved SEALED superinterface
   * runs the same admission as the superclass path (modifier
   * requirement; permits listing against the prefix's spellings;
   * same-CU permits omitted infers admission). An unresolvable
   * superinterface RETAINS the consult (sawUndecidable rejects BEFORE
   * the anyAdmitted clear — an admitting sealed supertype beside it
   * does not validate past the undecidable one). A plain prefix with
   * ANY resolved sealed supertype rejects; a non-sealed prefix with an
   * ADMITTING sealed supertype validates; no sealed supertypes at all
   * falls back to R17-4.
   *
   * <p>The F1 fold: the R17-4 fallback at the tail fires only when NO
   * sealed direct supertype exists AT ALL — a resolved sealed
   * SUPERCLASS means the modifier rule rides the SUPERCLASS admission
   * and the implements consult must not re-apply the non-sealed reject
   * over the legal shape. The admission loop is unchanged: a
   * non-admitting sealed superinterface still retains (5023297648).
   *
   * <p>The declaration-identity form: the
   * {@code hierarchyEdgesValid} caller threads the SHARED
   * resolved-identity set across the extends AND implements halves —
   * an implements target resolving to a declaration the extends half
   * already resolved is a repeated supertype ("repeated interface")
   * and rejects. The SUPPLIER-LANE delegations mint FRESH sets: that
   * divergence is a REGISTERED RESIDUAL (the follow-up) —
   * threading the caller's set through the supplier lane would
   * false-retain a legal {@code interface D extends A, B}
   * (implementsNames of an interface prefix IS its extends list, so
   * the shared set self-dedups the very name the caller just
   * resolved), so the cross-lane duplicate stays un-caught there by
   * design until the follow-up separates the two lanes' identity
   * scopes.
   *
   * <p> entry gate: a wildcard token in the prefix's
   * extends/implements clause SLICE retains — the consult consumes
   * the always-textual {@link #implementsNames}, which strips the
   * generic arguments ({@code I<?>} reads "I"); the textual-slice
   * predicate is the facts lane's {@code wildcardPresent}
   * observable, mirrored.
   *
   * <p>The HEADER-THREADED form: {@code preBuiltHeader} is the
   * caller's already-paid preparedHeaderOf chain — null means the
   * consult builds its own (the once-and-thread discipline the
   * Suppliers side established).
   */
  static boolean sealedSuperinterfaceAdmits(
      SourceMetadataScanner scanner,
      WildcardBindingUniverse.ResolvedType prefixType,
      List<String> implementsNames,
      Set<String> inProgress,
      boolean sealedSuperclassPresent,
      Set<String> preResolvedIdentities,
      String preBuiltHeader) {
    // (the TEXTUAL lane's own gate): a wildcard in the prefix's
    // clause slice makes the implements entries
    // present-but-never-admitted — retain, never a clear over the
    // shape javac rejects.
    if (textualWildcardInClauses(preBuiltHeader != null
        ? preBuiltHeader : preparedHeaderOf(prefixType))) {
      return false;
    }
    boolean prefixHasModifier = extendingDeclarationHasSealedModifier(
        prefixType.file(), prefixType.declaredName())
        // Records and enums are IMPLICITLY FINAL — legal permitted
        // subtypes of a sealed supertype without any explicit
        // modifier — AND this disjunct is the fallback when the
        // unique-declaration lookup fails (the matrix method reads
        // declaredName and returns false on null; this reads
        // declarationStart instead), so the two are not redundant.
        || declaresRecordOrEnum(prefixType.file(),
            prefixType.declarationStart());
    boolean sawUndecidable = false;
    boolean anyAdmitted = false;
    List<ResolvedType> resolvedSupertypes = new ArrayList<>();
    for (String name : implementsNames) {
      // The R18-2 mechanics: the IMPLEMENTS-CONTEXT variant
      // (the kind gate skipped — an interface target in the extends
      // context abstains at the rung's kind guard, the probe-verified
      // divergence between Base and Iface on the simple-name path).
      TypeResolution resolution = fullUniverseTypeFile(scanner,
          prefixType.file(), prefixType.declaredName(), name,
          inProgress, true);
      if (resolution.abstain() || resolution.resolved() == null) {
        if (unresolvableImplementsRetains(scanner, prefixType, name)) {
          sawUndecidable = true;
        }
        continue;
      }
      ImplementsTargetVerdict verdict = implementsTargetAdmits(
          scanner, prefixType, prefixHasModifier,
          resolution.resolved(), inProgress, preResolvedIdentities,
          resolvedSupertypes);
      if (verdict == ImplementsTargetVerdict.REJECT) {
        return false;
      }
      if (verdict == ImplementsTargetVerdict.ADMIT) {
        anyAdmitted = true;
      }
    }
    if (sawUndecidable) {
      return false;
    }
    if (anyAdmitted) {
      // Every resolved sealed supertype admitted (the all-match
      // clear — the legal non-sealed/final/sealed prefix shape).
      return true;
    }
    if (sealedSuperclassPresent) {
      // F1 fold: the modifier rule rides the superclass admission;
      // the implements fallback must not re-apply the reject.
      return true;
    }
    // No sealed superinterface found: the R17-4 rule.
    return !declaresNonSealed(prefixType.file(),
        prefixType.declarationStart());
  }

  /** The per-target implements verdict: REJECT fails the whole
   *  admission, SKIP keeps the loop (an ordinary non-sealed target),
   *  ADMIT keeps the loop and marks a sealed supertype admitted. */
  private enum ImplementsTargetVerdict {
    REJECT, SKIP, ADMIT
  }

  /**
   * The unresolvable-implements arm: whether an abstaining/unhit
   * implements name RETAINS (fail-closed) — the A6 carve-out,
   * INTERFACE prefixes only (their implementsNames carry the
   * extends list the extends half already validated), with the
   * type-parameter sibling gate and the any-source-declaration
   * criterion closing the two non-exempt abstention classes.
   */
  private static boolean unresolvableImplementsRetains(
      SourceMetadataScanner scanner,
      WildcardBindingUniverse.ResolvedType prefixType,
      String name) {
    // The G1 fold: the A6
    // carve-out, INTERFACE prefixes only — their implementsNames
    // carry the EXTENDS list the extends half already validated, so
    // re-adjudicating an A6-exempt unresolvable name poisons the
    // admission (Q17bv false-UNPROVABLE). CLASS prefixes keep the
    // undecidable discipline (Q17ae: a dangling implements name
    // beside an admitting sealed one retains).
    if (!"interface".equals(typeKind(prefixType))) {
      return true;
    }
    // The sibling gate: a
    // type-parameter superinterface is javac-rejected too
    // ("unexpected type", probe r24-3b) — never the A6
    // binary-only miss; retain (fail-closed).
    if (scopedAbstentionTracesTypeParameter(
        prefixType.file(), prefixType.declaredName(), name)) {
      return true;
    }
    int lastDot = name.lastIndexOf('.');
    String simple = lastDot < 0 ? name
        : name.substring(lastDot + 1);
    // the WBU->WBS reverse edge is the binding
    // clique's documented mutual shape (the plan-split compile-closure
    // §1) — the A6 criterion lives with its consult.
    return WildcardBindingSuppliers.anySourceDeclaration(scanner,
        simple);
  }

  /**
   * The per-target implements gate for one RESOLVED supertype: the
   * shared-identity reject, the E2 same-file dedup, the
   * permits-without-sealed reject, the interface-kind check, the
   * sealed-modifier requirement, and the permits admission —
   * SKIP for an ordinary non-sealed target, ADMIT for an admitted
   * sealed one, REJECT for any failed gate.
   */
  private static ImplementsTargetVerdict implementsTargetAdmits(
      SourceMetadataScanner scanner,
      WildcardBindingUniverse.ResolvedType prefixType,
      boolean prefixHasModifier,
      ResolvedType supertype,
      Set<String> inProgress,
      Set<String> preResolvedIdentities,
      List<ResolvedType> resolvedSupertypes) {
    //: the SHARED declaration-identity set — an implements
    // target resolving to a declaration the extends half (or an
    // earlier implements name) already resolved is a repeated
    // supertype and rejects, never a double admission.
    String targetIdentity = supertype.file().path()
        + "::" + supertype.declarationStart();
    if (preResolvedIdentities.contains(targetIdentity)) {
      return ImplementsTargetVerdict.REJECT;
    }
    preResolvedIdentities.add(targetIdentity);
    // A repeated direct
    // supertype ("repeated interface", r24-2) must not admit twice
    // — the key is (file, declarationStart), the E2 dedup
    // discipline.
    if (resolvedSupertypes.stream().anyMatch(seen ->
        samePhysicalFile(seen.file(), supertype.file())
            && seen.declarationStart()
                == supertype.declarationStart())) {
      return ImplementsTargetVerdict.REJECT;
    }
    resolvedSupertypes.add(supertype);
    // Hoisted ONCE: superclassIsSealed is a
    // parsedFactsAt-consulting read reused by the gate and the
    // SKIP arm below.
    boolean targetIsSealed = superclassIsSealed(supertype.file(),
        supertype.declarationStart());
    PermitsAstIndex.TypeFacts targetFacts = parsedFactsAt(
        supertype.file(), supertype.declarationStart());
    // The implements-target pre-gates (plan-§4 uniform gate,
    // target-side,): an error-typed header, a never-admitted
    // own-clause entry, or permits without sealed — all
    // javac-rejected source, REJECT before the kind/sealed arms.
    if (implementsTargetPreGateRejects(supertype, targetIsSealed,
        targetFacts)) {
      return ImplementsTargetVerdict.REJECT;
    }
    // Every
    // resolved implements target must be INTERFACE-kind — a class
    // target rejects the whole hierarchy.
    if (!"interface".equals(typeKind(supertype))) {
      return ImplementsTargetVerdict.REJECT;
    }
    // (probed P4/P4b/PG8): the implements target's ACCESSIBILITY from
    // the prefix's declaration scope — a package-private target
    // cross-package ("I is not public in p") RETAINS before SKIP or
    // ADMIT (both are clears); a private target in the same
    // top-level body admits (JLS 6.6.1, probed PG8). The WBS
    // superclass-edge composite is the shared predicate.
    if (!WildcardBindingSuppliers.superclassEdgeAccessible(scanner,
            prefixType, supertype)) {
      return ImplementsTargetVerdict.REJECT;
    }
    // An ANNOTATION
    // interface IS a valid supertype (javac's Attr.checkBase only
    // requires the INTERFACE flag) — never an isAnnotation
    // reject here (the false-UNPROVABLE direction).
    if (!targetIsSealed) {
      return ImplementsTargetVerdict.SKIP;
    }
    // A sealed direct supertype exists: the modifier
    // requirement applies regardless of admission.
    if (!prefixHasModifier) {
      return ImplementsTargetVerdict.REJECT;
    }
    // Any/all discipline (JLS 8.1.1.2/9.1.1.3): the prefix
    // must be a permitted subtype of EVERY resolved sealed direct
    // supertype — a single non-admitting one retains.
    if (!permitsEntryAdmitsSupertype(scanner, supertype, prefixType,
        inProgress)) {
      return ImplementsTargetVerdict.REJECT;
    }
    return ImplementsTargetVerdict.ADMIT;
  }

  /**
   * The implements-target pre-gates (one named predicate, the
   * PMD-forced extraction): a resolved target whose header window
   * carries parse errors (recovered-but-error-typed — the textual
   * permits read over it can misread presence), whose OWN
   * kind-paired supertype clause carries a never-admitted entry
   * (wildcard or array — javac attribution-rejected, parse-clean;
   * the implements lane has no cyclic back-edge consult, so this
   * gate is the lane's own fail-closed), or that carries permits
   * WITHOUT the sealed modifier ("invalid permits clause") — all
   * javac-rejected source: REJECT before the kind/sealed arms,
   * never a clear over the error-typed hierarchy. The textual
   * fallback gates the MALFORMED permits shape FIRST
   * (malformedPermitsIndex reads -1 where positionalPermitsIndex
   * alone would read absent over `permits {`).
   */
  private static boolean implementsTargetPreGateRejects(
      WildcardBindingUniverse.ResolvedType supertype,
      boolean targetIsSealed,
      PermitsAstIndex.TypeFacts targetFacts) {
    if (targetFacts != null && targetFacts.parseErrorsInHeader() > 0) {
      return true;
    }
    if (targetFacts != null) {
      for (PermitsAstIndex.SupertypeEntry entry
          : "interface".equals(typeKind(supertype))
              ? targetFacts.implementsEntries()
              : targetFacts.extendsEntries()) {
        if (entry.wildcardPresent() || entry.arrayPresent()) {
          return true;
        }
      }
    }
    if (!targetIsSealed) {
      boolean permitsWithoutSealed;
      if (targetFacts != null) {
        permitsWithoutSealed = !targetFacts.permits().isEmpty();
      } else {
        String targetHeader = preparedHeaderOf(supertype);
        permitsWithoutSealed = malformedPermitsIndex(targetHeader, 0) >= 0
            || positionalPermitsIndex(targetHeader, 0) >= 0;
      }
      if (permitsWithoutSealed) {
        return true;
      }
    }
    return false;
  }

  /**
   * The shared cross-file/same-file permits admission for one SEALED
   * resolved supertype against a prefix (D01/D02): same-file
    * permits omitted infers admission through the
    * occurrence-and-sibling sweep (the prefix is one of the siblings
    * — a plain sibling makes the whole CU error-typed); an explicit
    * clause admits the prefix only when the prefix is the RESOLVED,
    * VALID, UNIQUELY-LISTED declaration of the clause (probes
    * D1-D3/F1-F2/G1-G2, pinned 17.0.21.1+2): EVERY entry must
    * resolve to a direct subtype of the supertype (an unresolvable,
    * invalid, or duplicate-by-identity entry rejects the whole list —
    * javac's "invalid permits clause") and the resolution is JLS
    * 6.5.2-aware (an in-scope type or type parameter naming an
    * entry's first qualifier redirects it — the probed scope model:
    * single-type imports, top-level types of the same package or an
    * on-demand-imported package, enclosing-chain member types, and
    * the enclosing chain's type parameters; never a spelling match).
    * The CROSS-PACKAGE match admits only when the compilation is in a
    * NAMED module (the unnamed-module reject is javac's own error:
    * "class Base in unnamed module cannot extend a sealed class in a
    * different package"); a package-private cross-package entry
    * retains (the accessibility component, probed F2).
   */
  // REGISTERED RESIDUAL: this read is still TEXTUAL — an escaped
  // \u0070ermits keyword parses clean (JLS 3.3) and is invisible to
  // the textual scan (both false-DEFINITE and false-UNPROVABLE
  // directions). The facts-first arm is the follow-up PR's first item.
  private static boolean permitsEntryAdmitsSupertype(
      SourceMetadataScanner scanner,
      WildcardBindingUniverse.ResolvedType supertype,
      WildcardBindingUniverse.ResolvedType prefixType,
      Set<String> inProgress) {
    return permitsEntryAdmitsSupertype(scanner, supertype, prefixType,
        inProgress, null);
  }

  /**
   * The 5-arg form: a CALLER-PREPARED header (the comment-stripped,
   * literal-masked chain, built ONCE by a caller that already paid
   * it) is reused; NULL builds it here (the same chain — the two
   * spellings are byte-identical, the S2a the union's redundant
   * re-construction fold). The header selection is its own helper —
   * the NPath cost of the fold must not ride the admission body.
   */
  private static String preparedOrBuiltHeader(
      WildcardBindingUniverse.ResolvedType supertype,
      String preparedSuperHeader) {
    if (preparedSuperHeader != null) {
      return preparedSuperHeader;
    }
    return SourceMetadataScanner.maskStringLiterals(
        SourceMetadataScanner.stripComments(
            headerAtDeclaration(supertype.file(),
                supertype.declarationStart())));
  }

  private static boolean permitsEntryAdmitsSupertype(
      SourceMetadataScanner scanner,
      WildcardBindingUniverse.ResolvedType supertype,
      WildcardBindingUniverse.ResolvedType prefixType,
      Set<String> inProgress,
      String preparedSuperHeader) {
    String superHeader =
        preparedOrBuiltHeader(supertype, preparedSuperHeader);
    // D04/G2 boundary: the TEXTUAL malformed-permits gate fires on
    // every supertype the index does NOT own (passed OR built
    // header — the 4-arg callers reach here with facts==null and
    // no upstream parse-error gate); on facts-owned files the
    // malformed gate is skipped (the G2 fold) — a malformed clause
    // there recovers WITH parse errors, retained upstream by the
    // callers' gates; the PERMITS-PRESENCE read below stays textual
    // on both lanes (the facts-first permits-presence arm is the
    // follow-up's scope, the R18-2 residual).
    boolean supertypeFactsOwned =
        parsedFactsAt(supertype.file(), supertype.declarationStart()) != null;
    if (!supertypeFactsOwned
        && malformedPermitsIndex(superHeader, 0) >= 0) {
      return false;
    }
    int permitsIndex = positionalPermitsIndex(superHeader, 0);
    if (samePhysicalFile(supertype.file(), prefixType.file())) {
      // D02: Same-CU permits omitted infers admission through the
      // occurrence-and-sibling sweep (inferredPermitsAdmit — the
      // prefix is one of the siblings; a plain sibling flips the
      // whole CU); an explicit clause still must list the prefix.
      if (permitsIndex < 0) {
        return inferredPermitsAdmit(scanner, prefixType.file(),
            prefixType.declaredName(), supertype, inProgress);
      }
    }
    if (permitsIndex < 0) {
      return false;
    }
    int close = permitsSliceEnd(superHeader, permitsIndex);
    if (permitsIndex >= close) {
      return false;
    }
    //: a DIRECT type-argument wildcard
    // in a permits entry is javac-rejected (parse error — probe
    //); typeNames strips the arguments, so
    // the entry would reduce to a clean name and could false-admit
    // over the error-typed header. The depth-1 discipline matches
    // sliceContainsWildcard (nested wildcards are legal Java).
    if (permitsSliceWildcardPresent(superHeader,
        permitsIndex + "permits".length(), close)) {
      return false;
    }
    List<String> permitted = SourceMetadataScanner.typeNames(
        superHeader.substring(permitsIndex + "permits".length(), close));
    // The CR3 entry-identity fold (probes D1-D3/F1-F2, pinned
    // 17.0.21.1+2): a prefix is admitted only when it is the
    // RESOLVED, VALID, UNIQUELY-LISTED declaration of the sealed
    // supertype's permits clause — never a spelling match. Every
    // entry must resolve to a direct subtype (an unresolvable or
    // invalid entry rejects the whole list — javac's "invalid
    // permits clause", probed D1) and no two entries may resolve to
    // one declaration (probed D3, the r11 identity dedup); some
    // entry must resolve to THE PREFIX declaration — a
    // same-package type or single-type import shadowing the entry's
    // first segment redirects it elsewhere (JLS 6.5.2, probed
    // D2/D2b/F1); the cross-package match admits only under the
    // named-module gate. A locally-enclosed or lookup-failed prefix
    // can never be named (JLS 6.7) — retain before the loop.
    if (declaredSpellingsOf(prefixType) == null) {
      return false;
    }
    boolean samePackage = prefixType.file().packageName()
        .equals(supertype.file().packageName());
    Boolean listed = permitsListResolvesToPrefix(scanner, supertype,
        prefixType, permitted, enclosingRendersOf(supertype),
        inProgress);
    return listed != null && listed
        && (samePackage
            || permitsCrossPackageAdmissible(scanner, supertype,
                prefixType));
  }

  /**
   * One permits entry's SUPPLIER-lane identity (the CR3 entry-identity
   * fold, probed D1-D3/F1-F2 under the pinned 17.0.21.1+2): the entry
   * must resolve to a DIRECT SUBTYPE of the sealed supertype, and the
   * resolution is SHADOWING-AWARE. Stage 1 — the same-package-biased
   * scan (the occurrence lane's permitsEntryResolution core): a
   * MATCHED candidate that fails validation REJECTS the whole list
   * (the entry names THAT declaration — javac's "invalid permits
   * clause", probed D2), and the single validated candidate is the
   * identity. Stage 2 (a stage-1 MISS on a QUALIFIED entry only) —
   * the JLS 6.5.2 PACKAGE reading: the first qualifier resolves
   * against in-scope types first, so a SINGLE-TYPE IMPORT naming the
   * qualifier (probed F1) makes the package reading UNAVAILABLE —
   * retain; otherwise resolveDotted over the walked universe. A hit
   * ON THE PREFIX is valid by context for the subtype edge and the
   * modifier (both production callers establish them before the
   * consult) and runs ONLY the accessibility component
   * (isInheritedIntoPackage against the SUPERTYPE's package —
   * probed F2: "Child is not public in q"); any OTHER hit runs the
   * full direct-subtype validation (fail-closed — the qualified
   * clause resolution's abstention retains, the registered rung-3/5
   * boundary). A SIMPLE entry with a stage-1 miss is
   * same-package-unresolvable — a single-type-import resolution for
   * it is the REGISTERED RESIDUAL (retain direction).
   *
   * <p>Identity keys are raw path#start strings (the occurrence
   * lane's r11 convention); a symlink-aliased declaration reads as a
   * miss — the retain direction.
   */
  private static String supplierPermitsEntryIdentity(
      SourceMetadataScanner scanner,
      ResolvedType supertype,
      ResolvedType prefixType,
      String entry,
      List<String> enclosingRenders,
      Set<String> inProgress) {
    String pkg = supertype.file().packageName();
    String packagePrefix = pkg.isBlank() ? "" : pkg + ".";
    String topLevel = entry.indexOf('.') >= 0
        ? entry : packagePrefix + entry;
    PermitsEntryResolution resolution =
        permitsEntryResolution(scanner, supertype.file(), supertype,
            topLevel, enclosingRenders, entry, inProgress);
    if (resolution.matched()) {
      return resolution.identity();
    }
    if (entry.indexOf('.') < 0) {
      // A SIMPLE entry is same-package-exhaustive at stage 1; the
      // single-type-import reading is the registered residual
      // (retain direction).
      return null;
    }
    String qualifier = entry.substring(0, entry.indexOf('.'));
    if (qualifierShadowedByInScopeType(scanner, supertype.file(),
        supertype.declarationStart(), qualifier)) {
      // JLS 6.5.2 (probed F1/G1/G2/H2b/H7b/Tp/Tp2 under 17.0.21.1+2,
      // C1 under JDK 25): the qualifier
      // resolves against IN-SCOPE types and type parameters before
      // the package — an in-scope namesake makes the package reading
      // UNAVAILABLE (javac: "cannot find symbol"/"invalid permits
      // clause"/"cannot select from a type variable"). Fail closed.
      return null;
    }
    ResolvedType hit = resolveDotted(scanner, entry);
    if (hit == null) {
      return null;
    }
    String hitIdentity = hit.file().path() + "#" + hit.declarationStart();
    String prefixIdentity =
        prefixType.file().path() + "#" + prefixType.declarationStart();
    SourceMetadataScannerState.TypeInfo hitInfo = null;
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(hit.file())) {
      if (type.start() == hit.declarationStart()) {
        hitInfo = type;
        break;
      }
    }
    if (hitInfo == null) {
      return null;
    }
    if (hitIdentity.equals(prefixIdentity)) {
      // Valid by context for the edge and the modifier (the
      // consult's callers established both); the accessibility
      // component still applies (probed F2).
      return InheritedSuperclassResolution.isInheritedIntoPackage(
          scanner, hit.file(), hitInfo,
          supertype.file().packageName())
          ? prefixIdentity : null;
    }
    DeclaredSpellings superSpellings = namingSpellingsOf(supertype);
    if (superSpellings == null) {
      return null;
    }
    return permitsEntryValidatedIdentity(scanner, supertype.file(),
        supertype, hit.file(), hitInfo, superSpellings.simple(),
        superSpellings.dotted(), inProgress);
  }

  /**
   * The CR3 list driver (the PMD-forced split of the identity fold):
   * EVERY entry must resolve, validate as a direct subtype, and be
   * unique by declaration identity (a null return — an unresolvable,
   * invalid, or duplicate entry — retains the whole list, javac's
   * "invalid permits clause", probed D1/D3); the return reports
   * whether some entry resolved to THE PREFIX declaration.
   */
  private static Boolean permitsListResolvesToPrefix(
      SourceMetadataScanner scanner,
      ResolvedType supertype,
      ResolvedType prefixType,
      List<String> permitted,
      List<String> enclosingRenders,
      Set<String> inProgress) {
    String prefixIdentity =
        prefixType.file().path() + "#" + prefixType.declarationStart();
    Set<String> identities = new HashSet<>();
    Set<String> spellings = new HashSet<>();
    boolean prefixListed = false;
    for (String entry : permitted) {
      if (!spellings.add(entry)) {
        // (probed P2): a REPEATED spelling is javac-rejected in
        // every clause position ("repeated interface") — the string
        // dedup fires BEFORE the resolution and the A6 exemption,
        // which would otherwise exempt both unresolvable copies.
        return null;
      }
      String identity = supplierPermitsEntryIdentity(scanner, supertype,
          prefixType, entry, enclosingRenders, inProgress);
      if (identity == null || !identities.add(identity)) {
        return null;
      }
      if (identity.equals(prefixIdentity)) {
        prefixListed = true;
      }
      // (probed P5/P5b/P5c): the locality rule fires PER ENTRY —
      // a CROSS-PACKAGE entry makes the whole list invalid unless
      // the named-module gate admits it (the prefix's own package
      // included). Every RESOLVED entry's declaring package is
      // checked; unresolvable entries retained above.
      String entryPkg = entryPackageOf(scanner, identity);
      if (entryPkg != null
          && !entryPkg.equals(supertype.file().packageName())
          && !permitsCrossPackageAdmissible(scanner, supertype,
              prefixType)) {
        return null;
      }
    }
    return prefixListed;
  }

  /**
   * The declaring file's package from an identity string
   * ({@code path#start}): the file is located among the WALKED
   * sources by real-path identity and its package read. NULL when
   * the file cannot be found (the conservative retain direction —
   * the locality gate skips rather than fabricates).
   */
  private static String entryPackageOf(
      SourceMetadataScanner scanner, String identity) {
    String pathPart = identity.substring(0,
        identity.lastIndexOf('#'));
    for (SourceMetadataScannerState.SourceFile walked
        : walkedSources(scanner)) {
      if (walked.path().toAbsolutePath().normalize().toString()
          .equals(pathPart)) {
        return walked.packageName();
      }
    }
    return null;
  }

  /**
   * True when a permits entry's FIRST QUALIFIER names an IN-SCOPE
   * TYPE or TYPE PARAMETER of the sealed declaration (JLS 6.5.2 —
   * the qualifier resolves against in-scope names before the
   * package; the probed TYPE scope sources at the permits clause,
   * pinned 17.0.21.1+2): a SINGLE-TYPE import naming the qualifier
   * (F1); a STATIC import — single-static of a TYPE member (the
   * kind gate: a FIELD import never affects the classification,
   * JLS 6.5.2; the unknown kind retains), static-on-demand of an
   * accessible static member INCLUDING the one-level inherited set
   * (JLS 7.5.4; the deeper chain retains per the family's
   * unenumerable-set discipline); a TOP-LEVEL type — same-CU (H7b),
   * same-package (G2), or in an on-demand-imported PACKAGE (G1,
   * top-level only — an on-demand import brings in no nested types,
   * probed H6); a TYPE-IMPORT-ON-DEMAND from a TYPE (JLS 7.5.2/6.5.2
   * — the type prefix's accessible member types, DIRECT members
   * only, the 7.5.2-vs-7.5.4 asymmetry); the IMPLICIT java.lang
   * on-demand import (JLS 7.5.1, the JDK-resolution consult); a
   * MEMBER type of the sealed declaration's ENCLOSING CHAIN, same
   * physical file (H2b — including the implicit class of a compact
   * unit, probed C1); or a TYPE PARAMETER of the sealed declaration
   * or any enclosing level (Tp/Tp2 — JLS 6.3 spans a class's type
   * parameters over the whole declaration INCLUDING nested headers,
   * unlike its members, probed H4/H5/Ff). A MALFORMED import
   * (the errorSentinel) retains name-independently on both arms —
   * the CU is error-typed. NOT in scope at the
   * clause: members of unrelated classes (H1), sibling branches
   * (H3b), the sealed type's own members (H4 — the header precedes
   * the body scope, the JDK-4901280 boundary), inherited members
   * (H5), method-local classes (L1), anonymous-body members (L1b),
   * and fields (Ff). The package reading is then unavailable — the
   * supplier lane retains (fail-closed).
   *
   * <p>REGISTERED RESIDUAL: a member of a LOCAL class that is ITSELF
   * a level of the enclosing chain IS javac-in-scope at the clause
   * (probed: "cannot find symbol — location: class Local.q") but the
   * guard's local exclusion drops it — a MISSED shadow that still
   * terminates in retain through two independent fences (a local
   * class cannot extend a sealed class; a local prefix retains
   * early), never a false DEFINITE. An unparseable import block (the
   * parse index does not own the file) and an unparseable
   * type-parameter clause both retain — the fail-closed direction
   * (error-typed source either way). The H/G/L/Tp probes above ran
   * under Temurin 17.0.21.1+2; the C1 compact-unit shape under JDK
   * 25.0.5.1+2.
   */
  // Package-private (the CR4 F2 rework's direct-predicate pair —
  // visibility-only, the declarationPrefixForModifiers precedent):
  // compactSiblingQualifierRetains asserts the guard itself beside
  // its composed retention, so the blank-package rejection can no
  // longer mask a dead guard arm.
  static boolean qualifierShadowedByInScopeType(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      int supertypeDeclarationStart,
      String qualifier) {
    if (!WildcardBindingResolution.singleTypeImportFqns(file, qualifier)
        .isEmpty()) {
      return true;
    }
    if (staticImportNamesQualifier(scanner, file, qualifier)) {
      // JLS 7.5.3/7.5.4 (probed PG1/PG2): single-static and
      // static-on-demand imports of NESTED types bring the member
      // names into scope — the package reading is unavailable.
      return true;
    }
    if (declaresInScopeTypeNamed(scanner, file,
        supertypeDeclarationStart, qualifier)) {
      return true;
    }
    if (inheritedEnclosingMemberNamed(scanner, file,
        supertypeDeclarationStart, qualifier)) {
      // JLS 6.3/6.4.1 (probed P1): an INHERITED member type at an
      // enclosing level is in scope at the permits clause.
      return true;
    }
    if (chainDeclaresTypeParameterNamed(file,
        supertypeDeclarationStart, qualifier)) {
      return true;
    }
    return onDemandImportedQualifierExists(scanner, file, qualifier);
  }

  /**
   * The STATIC-IMPORT scope source of the qualifier guard (probed
   * PG1/PG2 under the pinned 17.0.21.1+2): a SINGLE-STATIC import
   * whose last segment names the qualifier passes the member-KIND
   * gate (a TYPE member binds — a FIELD import puts a variable in
   * scope and never affects the package-or-type classification,
   * JLS 6.5.2; an import naming NO member is error-typed; the
   * UNKNOWN kind — a binary-only prefix, or a method member the
   * field reader cannot see — retains, the finding's own
   * fail-closed directive); a STATIC-ON-DEMAND import consults the
   * prefix's accessible static member types, the one-level
   * inherited set included (JLS 7.5.4). A MALFORMED import (the
   * errorSentinel) retains name-independently — the CU is
   * error-typed. NULL import facts retain only over import-bearing
   * text (the narrowed residual: a source with no import text
   * provably declares no imports).
   */
  private static boolean staticImportNamesQualifier(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file, String qualifier) {
    List<PermitsAstIndex.ImportFact> facts =
        SourceMetadataScannerFileExtracts.importFacts(file);
    if (facts == null) {
      // The TEXTUAL degradation (the singleTypeImportFqns precedent,
      // the F2 rework's narrowing): a source with NO import-bearing
      // text can have no static member names in scope — FALSE; any
      // import token or unicode-escape spelling present without
      // facts RETAINS (the unenumerable residual, fail-closed).
      return importBearingTextPresent(file);
    }
    if (anySentinelImportPresent(facts)) {
      return true;
    }
    for (PermitsAstIndex.ImportFact fact : facts) {
      if (!fact.staticImport() || fact.errorSentinel()) {
        continue;
      }
      String qualified = fact.qualifiedName();
      if (!fact.onDemand()) {
        int lastDot = qualified.lastIndexOf('.');
        String simple = lastDot < 0 ? qualified
            : qualified.substring(lastDot + 1);
        if (qualifier.equals(simple)) {
          return singleStaticImportNamesType(scanner, qualified,
              qualifier, file.packageName());
        }
      } else {
        if (staticOnDemandPrefixDeclaresMember(scanner, qualified,
            qualifier, file.packageName())) {
          return true;
        }
      }
    }
    return false;
  }

  /**
   * True when ANY import fact carries the errorSentinel — a
   * MALFORMED import leaves the imported member names unenumerable,
   * so the arm retains name-independently (the T-5/R18-5 mirror;
   * the CU is error-typed; the sentinel's own form flags are an
   * error state, untrusted — the shape is the
   * escapedKeywordImportYieldsErrorSentinel receipt).
   */
  private static boolean anySentinelImportPresent(
      List<PermitsAstIndex.ImportFact> facts) {
    for (PermitsAstIndex.ImportFact fact : facts) {
      if (fact.errorSentinel()) {
        return true;
      }
    }
    return false;
  }

  /**
   * The single-static-import arm's member-KIND gate (javac-probed
   * clean beside a legal named-module hierarchy): a static import of
   * a TYPE member puts the type name in scope and blocks the package
   * reading; a static FIELD import puts a VARIABLE in scope — fields
   * never affect the package-or-type-name classification (JLS 6.5.2)
   * and the legal package reading must proceed. An import naming NO
   * member makes the CU error-typed (retain); a BINARY-ONLY prefix
   * leaves the member kind unknown (retain — fail-closed). METHOD
   * members ride the same unknown-kind residual (the field reader
   * cannot see them; the over-retain is the safe direction).
   */
  private static boolean singleStaticImportNamesType(
      SourceMetadataScanner scanner, String qualified, String qualifier,
      String importerPackage) {
    int lastDot = qualified.lastIndexOf('.');
    String prefixFqn = lastDot <= 0 ? ""
        : qualified.substring(0, lastDot);
    WildcardBindingUniverse.ResolvedType prefix =
        resolveDotted(scanner, prefixFqn);
    if (prefix == null) {
      return true;
    }
    // The error-typed-prefix conjunct: a prefix whose own header
    // carries parse errors makes the whole compilation rejected —
    // the arm retains. Missing facts proceed with the textual reads
    // (the conjunct fires only on a POSITIVE error fact).
    PermitsAstIndex.TypeFacts prefixFacts =
        parsedFactsAt(prefix.file(), prefix.declarationStart());
    if (prefixFacts != null && prefixFacts.parseErrorsInHeader() > 0) {
      return true;
    }
    if (!directMembersOf(prefix.file(), prefix.declaredName(),
            prefix.declarationStart(), qualifier).isEmpty()) {
      return true;
    }
    return !WildcardBindingSuppliers.accessibleStaticFieldOnPrefix(
        scanner, prefix.file(), prefix.declaredName(), qualifier,
        importerPackage);
  }

  /**
   * True when the static-on-demand prefix type supplies a TYPE
   * member named the qualifier (javac-probed clean beside a legal
   * named-module hierarchy for every REJECT arm): the prefix is
   * resolved by DECLARATION IDENTITY — an unrelated similarly-named
   * declaration never passes a render-substring match (JLS 7.5.4:
   * the import selects members of the NAMED type); the member must
   * be DIRECTLY declared in the prefix, STATIC-IMPORT ELIGIBLE (the
   * P2c predicate — an explicitly static member, an
   * interface/enum/record member, or a member enclosed by an
   * interface; JLS 8.10/9.5), and ACCESSIBLE from the importer
   * (static-on-demand imports include only accessible static
   * members — a private or non-static member class is silently not
   * imported and the legal package reading stays). NO type member:
   * the import silently imports nothing for the name (a field of
   * the name never affects the classification) — FALSE. MULTIPLE
   * type members: an ambiguous declaration — retain. A BINARY-ONLY
   * prefix retains (fail-closed, the existing binary-lane receipt).
   */
  private static boolean staticOnDemandPrefixDeclaresMember(
      SourceMetadataScanner scanner, String prefixQualified,
      String qualifier, String importerPackage) {
    WildcardBindingUniverse.ResolvedType prefix =
        resolveDotted(scanner, prefixQualified);
    if (prefix == null) {
      return true;
    }
    // The error-typed-prefix conjunct: a prefix whose own header
    // carries parse errors makes the whole compilation rejected —
    // the arm retains. Missing facts proceed with the textual reads
    // (the conjunct fires only on a POSITIVE error fact).
    PermitsAstIndex.TypeFacts prefixFacts =
        parsedFactsAt(prefix.file(), prefix.declarationStart());
    if (prefixFacts != null && prefixFacts.parseErrorsInHeader() > 0) {
      return true;
    }
    List<SourceMetadataScannerState.TypeInfo> members =
        directMembersOf(prefix.file(), prefix.declaredName(),
            prefix.declarationStart(), qualifier);
    if (members.size() > 1) {
      return true;
    }
    if (members.size() == 1) {
      return onDemandMemberAdmits(prefix.file(), members.get(0),
          importerPackage, true);
    }
    // NO direct member: the ONE-LEVEL inherited consult (JLS 7.5.4
    // includes inherited members; probed — the prefix's superclass's
    // member of the name binds and javac rejects the entry).
    return inheritedOnDemandMemberBinds(scanner, prefix, qualifier,
        importerPackage);
  }

  /**
   * The ONE-LEVEL inherited consult of the static-on-demand arm: the
   * prefix's own clause must be a parseable SINGLE extends name; the
   * superclass resolved and ITS direct members of the qualifier
   * read through the shared member conjuncts. The miss-path
   * partition (probed): an unresolvable/unparseable superclass
   * retains (the member set is unenumerable); a further hierarchy
   * retains (the transitively inherited member is beyond the
   * one-level rule); a clauseless superclass provably declares no
   * type member of the name — the miss admits. A present-but-
   * unenumerable prefix clause (multi-name, implements, the empty
   * slice) retains; a genuinely clauseless prefix admits.
   */
  private static boolean inheritedOnDemandMemberBinds(
      SourceMetadataScanner scanner,
      WildcardBindingUniverse.ResolvedType prefix, String qualifier,
      String importerPackage) {
    SourceMetadataScannerState.TypeInfo prefixInfo = null;
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(prefix.file())) {
      if (type.start() == prefix.declarationStart()) {
        prefixInfo = type;
        break;
      }
    }
    if (prefixInfo == null) {
      return true;
    }
    ExtendsClause clause =
        extendsClauseOfDeclaration(prefix.file(), prefixInfo);
    if (!clause.present() || clause.implementsClause()
        || clause.names().size() != 1) {
      return clause.present() || clause.implementsClause();
    }
    WildcardBindingUniverse.TypeResolution superResolution =
        fullUniverseTypeFile(scanner, prefix.file(),
            prefix.declaredName(), clause.names().get(0), null);
    if (superResolution.abstain()
        || superResolution.resolved() == null) {
      return true;
    }
    WildcardBindingUniverse.ResolvedType superType =
        superResolution.resolved();
    List<SourceMetadataScannerState.TypeInfo> superMembers =
        directMembersOf(superType.file(), superType.declaredName(),
            superType.declarationStart(), qualifier);
    if (superMembers.isEmpty()) {
      return deeperHierarchyAbstains(superType);
    }
    if (superMembers.size() > 1) {
      return true;
    }
    return onDemandMemberAdmits(superType.file(), superMembers.get(0),
        importerPackage, true);
  }

  /**
   * The on-demand member conjuncts SHARED by the static and the
   * plain type-import forms (the REFACTOR dedup of the GREEN's
   * three-site conjunct shape): the member must pass the
   * member-level importability, the prefix-chain accessibility,
   * and — the STATIC-on-demand form only — the P2c eligibility
   * predicate (JLS 8.10/9.5; a plain type-import-on-demand brings
   * in any accessible member type, static or not, per the
   * 7.5.2-vs-7.5.4 asymmetry receipt — the two import forms
   * GENUINELY differ on the inherited-member axis too: 7.5.4's
   * imported-member set includes the inherited members (probed:
   * the one-level shape rejects), 7.5.2 imports DECLARED nested
   * types only (probed: the same shape through a plain import
   * compiles clean) — a future round must not "fix" the plain
   * form to match the static one).
   */
  private static boolean onDemandMemberAdmits(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo member,
      String importerPackage, boolean requireStaticEligibility) {
    return WildcardBindingSuppliers.importableToImporter(
               file, member, importerPackage)
        && WildcardBindingSuppliers.prefixAccessibleToImporter(
               file, member.start(), importerPackage)
        && (!requireStaticEligibility
            || WildcardBindingSuppliers.staticEligible(file, member));
  }

  /**
   * The INHERITED-MEMBER scope source of the qualifier guard (probed
   * P1 under the pinned 17.0.21.1+2): JLS 6.3 includes nested
   * declarations within an enclosing class's INHERITED-member scope —
   * `Outer extends Parent { Base permits q.Child }` with
   * `Parent.q` puts q in scope at Base's permits clause. The
   * consult walks the supertype's enclosing chain; at each level,
   * the level's single-level SUPERCLASS's member types are checked
   * (the AGENTS one-level rule; the transitive chain is the
   * registered residual). Base's OWN inherited members stay out
   * (probed H5 — the header boundary).
   */
  private static boolean inheritedEnclosingMemberNamed(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      int supertypeDeclarationStart,
      String qualifier) {
    SourceMetadataScannerState.TypeInfo level = null;
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (type.start() == supertypeDeclarationStart) {
        level = type;
        break;
      }
    }
    if (level == null) {
      return false;
    }
    level = innermostEnclosingDeclaration(file, level);
    while (level != null) {
      String levelRender = SourceMetadataScanner.typeContaining(
          file, level.start());
      // includingSelf=TRUE at each ENCLOSING level: the level's OWN
      // single-level superclass's members are in scope throughout
      // the level's body (JLS 6.3), which contains the supertype's
      // permits clause. The supertype's OWN inherited members stay
      // out (H5 — the chain starts at the enclosing level, never the
      // supertype itself).
      if (InheritedMemberNames.inheritedMemberTypeNames(
              scanner, file, levelRender, true)
          .contains(qualifier)) {
        return true;
      }
      level = innermostEnclosingDeclaration(file, level);
    }
    return false;
  }

  /**
   * The same-CU/same-package TYPE scope source of the qualifier
   * guard: a TOP-LEVEL type named like the qualifier counts anywhere
   * in permitsEntrySources (the JLS 6.4.1 package-level scope covers
   * the permits clause, probed H7b/G2); a MEMBER type counts only
   * within the sealed declaration's ENCLOSING CHAIN and only in the
   * same physical file (JLS 6.3 scopes a member type to its
   * enclosing body — probed H2b in; H1/H3b/H4/H5/L1/L1b out).
   */
  private static boolean declaresInScopeTypeNamed(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      int supertypeDeclarationStart,
      String qualifier) {
    String pkg = file.packageName();
    String topLevelRender = pkg.isBlank() ? qualifier : pkg + "." + qualifier;
    for (SourceMetadataScannerState.SourceFile source
        : permitsEntrySources(scanner, file)) {
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(source)) {
        if (!qualifier.equals(type.name())) {
          continue;
        }
        if (SourceMetadataScanner.typeContaining(source, type.start())
            .equals(topLevelRender)) {
          return true;
        }
        if (!samePhysicalFile(source, file)
            || locallyEnclosedOrFact(source, type)
            || SourceMetadataScannerTextLayer15.anonymousTypeContaining(
                source, type.start()) != null) {
          continue;
        }
        if (memberEnclosesDeclaration(file, type,
            supertypeDeclarationStart)) {
          return true;
        }
      }
    }
    return false;
  }

  /**
   * True when the member type's innermost enclosing declaration is a
   * PROPER ANCESTOR of the sealed declaration (positionally contains
   * its start without being it): the member is lexically in scope at
   * the ancestor's nested permits clause (probed H2b), while the
   * sealed type's own members (H4), sibling branches (H3b), and
   * cross-file members (H1/H5) are not. In a COMPACT unit the
   * implicit class has no declaration of its own: a depth-0 member
   * (innermost encloser null) is a member of the implicit class,
   * which contains every declaration in the unit (probed C1).
   */
  private static boolean memberEnclosesDeclaration(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo member,
      int supertypeDeclarationStart) {
    SourceMetadataScannerState.TypeInfo encloser =
        innermostEnclosingDeclaration(file, member);
    if (encloser == null) {
      return file.implicitClass();
    }
    return encloser.start() != supertypeDeclarationStart
        && encloser.start() < supertypeDeclarationStart
        && supertypeDeclarationStart < encloser.end();
  }

  /**
   * The TYPE-PARAMETER scope source of the qualifier guard (probed
   * Tp/Tp2): JLS 6.3 spans a class's type parameters over its whole
   * declaration INCLUDING the header of every nested declaration —
   * the sealed declaration's own clause and every enclosing level's
   * are consulted (javac: "cannot select from a type variable" /
   * "non-static type variable cannot be referenced"). An unparseable
   * clause blocks (fail-closed — error-typed source); a level whose
   * declaration is not found in the file yields NO clause — the
   * walk stops (the defense-in-depth behaviorally-empty third state,
   * unreachable for contained declarations, the sibling
   * classTypeParameterNames precedent).
   */
  private static boolean chainDeclaresTypeParameterNamed(
      SourceMetadataScannerState.SourceFile file,
      int supertypeDeclarationStart,
      String qualifier) {
    String masked = SourceMetadataScannerFileExtracts.of(file)
        .literalMaskedSource();
    SourceMetadataScannerState.TypeInfo level = null;
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (type.start() == supertypeDeclarationStart) {
        level = type;
        break;
      }
    }
    while (level != null) {
      Set<String> names =
          JavacTypeParameterClause.typeClauseNames(masked, level);
      if (names == null || names.contains(qualifier)) {
        return true;
      }
      level = innermostEnclosingDeclaration(file, level);
    }
    return false;
  }

  /**
   * The ON-DEMAND scope source of the qualifier guard: true when an
   * on-demand type import of the file brings a TOP-LEVEL type of the
   * qualifier's name into scope (its package declares one over the
   * walked universe; the render comparison is pinned to the WALKED
   * file's own package — an on-demand import brings in no nested
   * types, probed H6/G1). A null import-facts list (the index does
   * not own the file) retains — the fail-closed direction of the
   * guard's registered residual.
   */
  /**
   * True when the literal-masked source carries ANY import-bearing
   * text: an identifier-bounded {@code import} token, or a
   * unicode-escape spelling (the {@code \u0069mport} family — the
   * CR3 sentinel receipts; a real escape survives the literal mask,
   * which blanks string literals). NULL import facts over
   * import-bearing text retain fail-closed; a source with none of
   * it provably declares no imports at all (the compact-no-imports
   * lane, the F2 rework's Other control).
   */
  private static boolean importBearingTextPresent(
      SourceMetadataScannerState.SourceFile file) {
    String masked = SourceMetadataScannerFileExtracts.of(file)
        .literalMaskedSource();
    return java.util.regex.Pattern
        .compile("(?<![\\p{javaJavaIdentifierPart}])import"
            + "(?![\\p{javaJavaIdentifierPart}])")
        .matcher(masked).find()
        || masked.contains("\\u");
  }

  /**
   * The NON-STATIC on-demand scope source of the qualifier guard:
   * the implicit java.lang consult runs FIRST (JLS 7.5.1 — the
   * binding needs no import statement); a MALFORMED import (the
   * errorSentinel) retains name-independently; then each explicit
   * on-demand name takes the TYPE-PREFIX path when it resolves as a
   * walked type (JLS 7.5.2/6.5.2 — the type name beats the package
   * interpretation, so a resolved type prefix NEVER falls back to a
   * package reading for that name; its DIRECT accessible member
   * types bind, per the 7.5.2-vs-7.5.4 asymmetry — a plain
   * type-import-on-demand imports declared nested types only, no
   * inherited set) and the PACKAGE reading otherwise (the
   * top-level-only rule, probed H6/G1 — an unresolvable prefix
   * keeps the package fallback; the binary-type-holder residual is
   * the guard's inherent walked-universe scope).
   */
  private static boolean onDemandImportedQualifierExists(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String qualifier) {
    // The IMPLICIT java.lang on-demand import (JLS 7.5.1) runs FIRST:
    // the binding needs NO import statement, so neither the facts
    // enumeration nor the null-facts fail-closed can gate it. The
    // type-first classification (JLS 6.5.2) binds the qualifier to a
    // java.lang type before any package interpretation.
    if (javaLangTypeBindsQualifier(qualifier)) {
      return true;
    }
    List<PermitsAstIndex.ImportFact> facts =
        SourceMetadataScannerFileExtracts.importFacts(file);
    if (facts == null) {
      // Fail closed ONLY over import-bearing text (the F2 rework's
      // narrowing, the static-arm twin): the on-demand enumeration
      // is unestablishable when imports exist but the facts are
      // unavailable — a source with no import text provably has no
      // on-demand package.
      return importBearingTextPresent(file);
    }
    if (anySentinelImportPresent(facts)) {
      return true;
    }
    Set<String> onDemandNames = new HashSet<>();
    for (PermitsAstIndex.ImportFact fact : facts) {
      if (!fact.staticImport() && fact.onDemand()
          && !fact.errorSentinel()) {
        onDemandNames.add(fact.qualifiedName());
      }
    }
    if (onDemandNames.isEmpty()) {
      return false;
    }
    for (String onDemandName : onDemandNames) {
      // TYPE-PREFIX first (JLS 7.5.2/6.5.2): a type-import-on-demand
      // from a TYPE brings in its ACCESSIBLE member types — the type
      // name beats the package interpretation, so a resolved type
      // prefix NEVER falls back to a package reading for that name.
      WildcardBindingUniverse.ResolvedType typePrefix =
          resolveDotted(scanner, onDemandName);
      if (typePrefix != null) {
        if (typeOnDemandMemberBinds(typePrefix, qualifier,
            file.packageName())) {
          return true;
        }
        continue;
      }
      // The PACKAGE reading (the top-level-only rule, unchanged).
      if (packageOnDemandBinds(scanner, onDemandName, qualifier)) {
        return true;
      }
    }
    return false;
  }

  /**
   * The type-import-on-demand member consult (JLS 7.5.2/6.5.2): the
   * resolved type prefix's accessible MEMBER TYPES of the qualifier
   * name. No member of the name: this import binds nothing for the
   * qualifier. Multiple members: an ambiguous declaration (retain).
   */
  private static boolean typeOnDemandMemberBinds(
      WildcardBindingUniverse.ResolvedType typePrefix, String qualifier,
      String importerPackage) {
    // The error-typed-prefix conjunct (the type-prefix arm's own
    // form): a prefix whose own header carries parse errors makes
    // the whole compilation rejected — the arm retains, never the
    // package fallback. Missing facts proceed with the textual
    // reads (a POSITIVE error fact fires).
    PermitsAstIndex.TypeFacts prefixFacts =
        parsedFactsAt(typePrefix.file(), typePrefix.declarationStart());
    if (prefixFacts != null && prefixFacts.parseErrorsInHeader() > 0) {
      return true;
    }
    List<SourceMetadataScannerState.TypeInfo> members =
        directMembersOf(typePrefix.file(), typePrefix.declaredName(),
            typePrefix.declarationStart(), qualifier);
    if (members.size() > 1) {
      return true;
    }
    if (members.size() != 1) {
      return false;
    }
    return onDemandMemberAdmits(typePrefix.file(), members.get(0),
        importerPackage, false);
  }

  /**
   * The package-reading consult (the top-level-only rule, unchanged
   * from the pre-CR6 shape): an on-demand import naming a PACKAGE
   * brings in its top-level types only (probed H6/G1 — a nested
   * member renders Owner$name and never matches).
   */
  private static boolean packageOnDemandBinds(
      SourceMetadataScanner scanner, String onDemandName,
      String qualifier) {
    for (SourceMetadataScannerState.SourceFile walked
        : walkedSources(scanner)) {
      if (onDemandName.equals(walked.packageName())
          && declaresTopLevelNamed(walked, qualifier)) {
        return true;
      }
    }
    return false;
  }

  /**
   * The IMPLICIT java.lang on-demand import (JLS 7.5.1) consulted
   * through JDK type resolution (javac-probed: `p.Base permits
   * Thread.Child` with a top-level `Thread.Child` and no explicit
   * imports is "cannot find symbol" — the qualifier binds to
 * java.lang.Thread first, JLS 6.5.2, and the member reading
   * errors before any package interpretation). Shadowing needs no
   * exclusion here: a same-package top-level declaration of the
   * name is IN SCOPE (JLS 6.4.1) and fires the guard's earlier
   * same-file/on-demand arms before this consult runs — the arm
   * only ever sees qualifiers no walked-source declaration binds.
   */
  // Package-private (the redo's unit-probe pair — visibility only,
  // the declarationPrefixForModifiers precedent): the dotted and
  // empty qualifier guards are defense-in-depth, unreachable from
  // the production call path (the qualifier is always a simple
  // identifier), and the cell pins them directly.
  //
  // CATCH POLICY: ClassNotFoundException is the miss case (no such
  // java.lang type); LinkageError is the defensive lane — a failed
  // linkage must not crash the scan, and the type is not resolvable
  // in the runtime either way, so the miss direction is correct.
  //
  // JVM-SURFACE APPROXIMATION: the consult resolves java.lang against
  // the RUNTIME platform classloader (pinned Temurin 17 in the
  // default lane, 25 in the java25 lane) while the analyzed sources'
  // compile target may differ — the approximation is safe in the
  // over-fire direction (an over-fire retains, fail-closed). The
  // under-fire case is a java.lang type ADDED after the adapter's
  // JDK (e.g. ScopedValue, 21+) used as a permits qualifier beside a
  // same-named walked package: the bind is missed and the package
  // reading can admit over target-rejected source — low likelihood
  // (the qualifier must collide with a walked package name), a
  // registered residual of the runtime-JDK consult; no REMOVAL case
  // exists in 17→25.
  static boolean javaLangTypeBindsQualifier(String qualifier) {
    if (qualifier.isEmpty() || qualifier.indexOf('.') >= 0) {
      return false;
    }
    try {
      Class.forName("java.lang." + qualifier, false,
          ClassLoader.getPlatformClassLoader());
    } catch (ClassNotFoundException | LinkageError unavailable) {
      return false;
    }
    return true;
  }

  /**
   * True when the source declares a TOP-LEVEL type of the name — the
   * render comparison pinned to the source's OWN package (a nested
   * member renders Owner$name and never matches; an on-demand import
   * brings in only top-level types, probed H6/G1).
   */
  private static boolean declaresTopLevelNamed(
      SourceMetadataScannerState.SourceFile source,
      String simpleName) {
    String render = source.packageName().isBlank()
        ? simpleName : source.packageName() + "." + simpleName;
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(source)) {
      if (simpleName.equals(type.name())
          && SourceMetadataScanner.typeContaining(source, type.start())
              .equals(render)) {
        return true;
      }
    }
    return false;
  }

  /**
   * The CR2 cross-package named-module gate (probes A1/A2, pinned
   * 17.0.21.1+2): javac admits a cross-package permits entry ONLY in
   * a named module ("class Base in unnamed module cannot extend a
   * sealed class in a different package" otherwise). REGISTERED
   * RESIDUAL (a conservative approximation, not a proof): the
   * in-model signal is that BOTH the sealed supertype and the prefix
   * resolve through the SAME governing walk root (same root means
   * same compilation; every cross-root shape retains — the
   * same-module reading is unprovable) AND that root CARRIES a
   * module-info.java descriptor on disk. Descriptor presence does
   * not prove the analyzed compilation ran in module mode (a
   * classpath-mode compile excluding module-info.java rejects the
   * same source) — the miss direction retains; this is the
   * strongest in-model reading. A BLANK package on either side
   * retains unconditionally (JLS 7.4.2: the unnamed package belongs
   * to no named module).
   */
  private static boolean permitsCrossPackageAdmissible(
      SourceMetadataScanner scanner,
      ResolvedType supertype,
      ResolvedType prefixType) {
    if (supertype.file().packageName().isBlank()
        || prefixType.file().packageName().isBlank()) {
      return false;
    }
    java.nio.file.Path superRoot =
        governingRootOf(scanner, supertype.file());
    if (superRoot == null) {
      return false;
    }
    if (!superRoot.equals(governingRootOf(scanner,
        prefixType.file()))) {
      return false;
    }
    return java.nio.file.Files.isRegularFile(
        superRoot.resolve("module-info.java"));
  }

  /**
   * The governing walk root of one walked source file (the SAME walk
   * truth that resolved it), or NULL when the file is not in the
   * walk (the fail-closed retain direction). The lookup matches the
   * WalkedFile by real-path identity ({@link #samePhysicalFile}),
   * never raw path equality — a symlink-alias miss keeps the safe
   * retain direction without baking it in.
   */
  private static java.nio.file.Path governingRootOf(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file) {
    for (List<AdvisoryDeclaredRootWalk.WalkedFile> files
        : scanner.declaredRootWalk().walked().values()) {
      for (AdvisoryDeclaredRootWalk.WalkedFile walked : files) {
        if (samePhysicalFile(walked.source(), file)) {
          return walked.governingRoot().path();
        }
      }
    }
    return null;
  }

  /**
   * True when the declaration's comment-stripped prefix carries the
   * {@code non-sealed} modifier (R17-4): the hyphen-aware boundary of
   * {@link #superclassIsSealed} mirrored — a {@code -} before the
   * token never reads as the modifier; {@code nonsealed} or a spaced
   * form is javac-rejected source (the registered residual class).
   */
  private static final java.util.regex.Pattern NON_SEALED_WORD =
      java.util.regex.Pattern.compile(
          "(?<![\\p{javaJavaIdentifierPart}-])non-sealed"
              + "(?![\\p{javaJavaIdentifierPart}])");

  static boolean declaresNonSealed(
      SourceMetadataScannerState.SourceFile file, int declarationStart) {
    // FACTS-FIRST — javac's
    // ModifiersTree carries the non-sealed flag for unicode-escaped
    // spellings the textual match cannot see; NULL facts keep the
    // textual match (R3 fallback).
    PermitsAstIndex.TypeFacts facts =
        parsedFactsAt(file, declarationStart);
    if (facts != null) {
      // The plan-§4 uniform gate: a recovered-but-error-typed header
      // must retain (a misread nonSealed=false never clears the
      // R17-4 tail over rejected source).
      return facts.parseErrorsInHeader() > 0 || facts.nonSealed();
    }
    String prefix = commentStrippedPrefix(file, declarationStart);
    return NON_SEALED_WORD.matcher(prefix).find();
  }

  /**
   * The T4 pre-guard: whether an abstaining
   * back-edge consult's abstention TRACES to the TYPE-PARAMETER guard —
   * the head names the level's own type-parameter clause (probed
   * r23t4-1/2; the same
   * {@link #spellingNamesLevelTypeParameter} predicate the guard
   * uses). The binary-FOUND carve-out's contract is a RESOLUTION-MISS
   * abstention; a TYPE-PARAMETER abstention is an error-typed site the
   * binary probe says nothing about — the abstention stands
   * (fail-closed); the unestablishable-clause arm retains likewise.
   * Fix-shape receipt: a reason/cause field on {@code TypeResolution}
   * would touch all 60 {@code abstainOf()} call sites — a contract
   * change deferred as a follow-up; this pre-guard
   * narrows the KNOWN hole. RESIDUAL: other scoped abstention reasons
   * keep the existing binary-FOUND discipline.
   */
  // Package-private: the A6
  // carve-out sites in WildcardBindingSuppliers share the predicate.
  static boolean scopedAbstentionTracesTypeParameter(
      SourceMetadataScannerState.SourceFile file,
      String level,
      String spelling) {
    int firstDot = spelling.indexOf('.');
    return spellingNamesLevelTypeParameter(file, level,
        firstDot < 0 ? spelling : spelling.substring(0, firstDot));
  }

  private WildcardBindingUniverse() {}
}
