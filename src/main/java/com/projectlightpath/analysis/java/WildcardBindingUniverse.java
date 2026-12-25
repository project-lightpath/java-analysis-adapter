package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Issue #317/#318 — the T-2/T-3 tiers of the #264 from-scratch
 * decomposition (PLAN-317/PLAN-318): the BINARY UNIVERSE — the rung-5
 * same-package binary shadow consult — and, since T-3, the rung-3
 * cross-file same-package SOURCE namesake adjudication, both over the
 * DECLARED universe (applicationClasses plus the declared
 * dependency-classpath entries; a missing entry is declared-absent —
 * enumerable, §1a — and the entries are read AS DECLARED:
 * wildcard-expanded archives are the sootup lane's resolution,
 * registered on the parent #264 residual register). The TRI-STATE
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
 * the ladder (at T-2 that was the abstention guard; since T-6 (#321) the
 * all-ABSENT fall-through is rung 8's PROVEN baseline).
 *
 * <p>The HEALTH GATE (GROUP D / CR-…954 — the M-2 rule every later
 * definite-emitting rung consults): the root-level reasons are
 * FACT-LEVEL, never a scan-global diagnostic (a scan-global entry
 * would block DEFINITE promotion for the WHOLE scan via
 * {@code isUnique}, and a missing out-of-scope root is common in
 * production-only checkouts — the #62 blast-radius rule). The
 * reasons merge into the abstaining marker's diagnostics at the
 * {@link WildcardBindingResolution#adjudicate} wrapper; POSITIVE
 * rung-5 hits never degrade — a hit is a hit.
 *
 * <p>SIBLING DIVERGENCE, receipted (the fresh-eyes round-1 MINOR 3):
 * the legacy {@code SourceMetadataScannerConfigurationLayer.dependencyContains}
 * (the repository lane, T-8's migration surface) answers the same
 * question extension-based (.jar only) and fail-open (missing and
 * unreadable both read as absent) — the two lookups disagree for a
 * .zip dependency and an unreadable jar; the unification is
 * registered on the parent #264 residual register beside the legacy
 * unreadable-as-absent manifestation.
 */
final class WildcardBindingUniverse {

  /**
   * Rung 3 (#318, T-3 of the #264 decomposition): the cross-file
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
      // compare is VERBATIM (CodeRabbit round 1 on PR #337: a literal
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
   * nested declarations, method-local classes (the round-14
   * receipt), and compact-file members of the implicit class (the
   * round-16 receipt) alike. One shared scan for the rung's 7.6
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
   * Positional nesting (the #246 discipline, never a {@code $}-name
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
   */
  private static boolean samePhysicalFile(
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
   * reason (CodeRabbit round 1 on PR #334: the incomplete-scan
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
   * arithmetic probed by run (PLAN-317 §4 / cell 15).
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
   * exists()-precondition (the fresh-eyes round-1 MAJOR 2): the
   * enumerability probe alone excludes declared-absent entries
   * (notExists ⇒ enumerable, §1a) and catches BOTH existing-unreadable
   * and UNDETERMINABLE inputs (a looping declared entry — the gate
   * must never claim a universe it cannot see, matching the lookup's
   * UNREADABLE). The {@code <path>} spelling is the input's absolute
   * normalized toString (the accessor's own shape — the pinned
   * deterministic spelling). The rung-5 lookup failure is NOT
   * collected here: it rides the per-adjudication reason slot (the
   * T-1 snapshot discipline — no live-field read). MEMOIZED per
   * scanner (the fresh-eyes round-1 MINOR 4): a pure function of
   * immutable per-scan state (the declared inputs plus the memoized
   * declared-root walk), computed once — the per-adjudication ZipFile
   * opens were the doubled scan-time hazard; the rung-5 consult's
   * own per-site opens stay with the R7-2 memoization residual on
   * the parent #264.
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
   * UNDETERMINABLE input fails the gate — the fresh-eyes round-1
   * MAJOR 2). The M-2 consultable rule: rung 3's SHADOWED degrade
   * (#318 — its first production
   * consumer) and rung 8's PROVEN baseline gate (T-6, #321)
   * wire against it; the import-based definite exits and the
   * POSITIVE rung-5 hits never consult it (a hit is a hit, GROUP D).
   * Since the round-5 F-cr5-1 fold the QUALIFIED (a) head's
   * same-package-unique mint consults it too (PLAN-321 §21.1) —
   * the one count-based mint that ever reached a definite
   * qualified tail-walk.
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
  // Rung 4 — the per-level inherited-member consult (T-4, #319; the
  // walk entry since #347 lives in WildcardBindingResolution's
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
   * anonymous-owner window is closed upstream since #363 B6 — the
    * walk short-circuits on the marker before consulting this chain;
    * other empty-chain owners remain the registered #264 residual).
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
   * One level's inherited-member verdict — since #347 the per-level
   * consult inside {@link WildcardBindingResolution}'s INTERLEAVED
   * owner-chain walk (the walk entry that formerly wrapped it,
   * {@code inheritedMemberAdjudication}, is DELETED; the local-class
   * guard and the JDK-4901280 header key it carried live in the
   * loop — PLAN-347 §2.1/§2.3):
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
    // The #351 item-20 / B9 POSITIONAL header read: the name-render
    // typeHeader picks the FIRST declaration rendering to the level —
    // a local's $-ordinal render can collide with a literal-$
    // top-level name and the name-based read yields the WRONG
    // declaration's header (clearing or fabricating a deeper
    // hierarchy). The level is located by its UNIQUE render match
    // (declarationChain); ambiguous or missing ⇒ ABSTAIN,
    // fail-closed (the round-4 discipline applied to the walk entry).
    // The existing maskStringLiterals wrapper is preserved
    // (headerAtDeclaration returns a raw substring); the
    // comment-stripping divergence from the D3-T8 sites is receipted
    // on #264 (a `/* extends X */` comment fabricates a clause
    // pre-existing at the name-based sites).
    List<SourceMetadataScannerState.TypeInfo> chain =
        declarationChain(scanner, file, level);
    if (chain == null || chain.isEmpty()) {
      return WildcardBindingResolution.Verdict.UNPROVABLE;
    }
    // The shared extends-clause prologue (the PMD-forced extraction —
    // behavior identical, shared with the walk entry). The
    // #368 item-5 FACTS-FIRST read: the parsed clause entries replace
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
    // The #351 item-15 threading (round-4 recipe): the walk entry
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
    // The CYCLIC-PAIR guard (CodeRabbit round 6 on #349): the
    // resolved superclass's header extending the occurrence level
    // back makes the pair error-typed ("cyclic inheritance", the
    // r6-1 receipt) — checked BEFORE the member hit (the 4-before-4b
    // order receipted by P12 presumes a LEGAL hierarchy; a cyclic CU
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
    // The DUPLICATE-member count (CodeRabbit round 10 on #349): the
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
      return WildcardBindingResolution.Verdict.SHADOWED;
    }
    if (names.size() > 1 || implementsClause) {
      return WildcardBindingResolution.Verdict.UNPROVABLE;
    }
    boolean declaredMember = !directMembersOf(resolved.file(),
        resolved.declaredName(), resolved.declarationStart(), simpleName)
        .isEmpty();
    if (!declaredMember && deeperHierarchyAbstains(resolved)) {
      // The D3-T8 comment-stripping sweep (the round-3 review's
      // finding 1): an `/* extends X */` comment in the superclass
      // header must not fabricate a phantom deeper-hierarchy clause
      // (the reader's own receipt).
      return WildcardBindingResolution.Verdict.UNPROVABLE;
    }
    return null;
  }

  /**
   * The deeper-hierarchy abstention's clause reader (the CodeRabbit
   * round-1 parsed read, the PMD-forced extraction — behavior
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
   * round-9 {@code @Mark(permits = 1)} shape; and {@code permits.Base}
   * is a PACKAGE reference, never the clause keyword — the P17
   * receipt: a real permits clause is preceded by an identifier
   * boundary and followed, after whitespace, by an identifier start,
   * never a {@code .}).
   */
  /**
   * The extends-clause slice END (the first top-level {@code
   * implements} or the first POSITIONAL {@code permits} after the
   * extends keyword, whichever comes first) — package-private for
   * the kind gate's hierarchy consult (T-5, #320; visibility-only,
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
   * and its legacy callers are UNTOUCHED (the #283 byte-identity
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
   * The round-12 depth state for the permits scan: the paren and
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
   * The TYPE-NAME slices of a stripped header (the CodeRabbit
   * round-2 implements-slice exemption, the PMD-forced extraction):
   * a {@code permits.X} occurrence INSIDE the extends slice
   * ([extendsIndex, clauseEnd) — the P17 receipt) or the implements
   * slice ([implementsIndex, the REAL permits clause or the header
   * end)) is a package-qualified TYPE NAME, never our clause
   * keyword — probes19-i1: {@code implements permits.Base2} COMPILES
   * when Base2 is a public interface (the round-1 refutation was a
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
   * {@code .} (the CodeRabbit round-3 discriminator: a boundary-clean
   * {@code permits} inside a slice with any OTHER follower — the
   * {@code implements Flag permits {}} and {@code extends Q permits
   * {}} shapes — is the CLAUSE KEYWORD position, malformed or real,
   * and is NEVER skipped; the probes20 receipts). The D3-T5
   * ENTRY slice: a {@code permits.X} token strictly AFTER the real
   * clause keyword is a QUALIFIED ENTRY NAME (the probes24-t5
   * receipt: `permits permits.Usage` COMPILES when the entry is a
   * real direct subtype), never a keyword — the slice exists ONLY
   * when {@code realPermitsIndex >= 0} (the round-2 review's guard:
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
   * The #351 item-6 malformed-explicit-clause index: a boundary-clean
   * top-level {@code permits} keyword (the same depth-aware
   * paren/angle discipline as {@link #positionalPermitsIndex}) over
   * the COMMENT-STRIPPED, literal-masked header (the round-1
   * finding-11 discipline: {@code permits /* c *&#47;} followed by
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
        // type name (the P17 / round-2 exemptions).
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
   * T-4 subset, #319; the same-CU rung and the nested own-name
   * check, #346), JLS 6.4.1 precedence with the round-4 GROUP E
   * LEXICAL rung above every import consult: for a SIMPLE spelling
   * the in-scope member types of the declaring level's ENCLOSING
   * CHAIN — their declared members, their single-level inherited
   * members (the P4/P6/P8/P11b javap receipts), and, for a NESTED
   * enclosing level, the level's own simple name (P4/P6a/P6b) —
   * resolve FIRST; an in-scope hit wins outright, an UNESTABLISHABLE
   * lexical scope ABSTAINS (never falls back to a package namesake
   * or an imported type); the level's OWN body members are NOT in
   * scope at its own extends clause (P6). A QUALIFIED spelling
   * resolves through the T-6 head qualification (#321,
   * PLAN-321 §2.2): the HEAD as a type in scope (this same
   * ladder, recursively), then the 7.5.2 on-demand candidates
   * with the accessibility gate, then the package reading
   * (`resolveDottedResolution`, duplicates abstaining BEFORE any
   * binary consult, a declared-binary head abstaining
   * present-but-unenumerable), the tail walking DIRECT member
   * types positionally — the `$`-form is STRUCTURAL (the package
   * verbatim, only nesting joins convert; a literal `$` never
   * converts; the P18 receipt), and any abstention TERMINATES
   * (only a provable miss proceeds — the M2 propagation rule). The T-5
   * kind-aware clause (#320): a single-static TYPE import of the
   * spelling resolves the member's actual declaring type over the
   * same-package decoy (P-k5 — R10-9 retired); a NON-type import
   * never blocks the resolution (P-k12); an UNKNOWN kind or any
   * malformed static import ABSTAINS. The SAME-CU rung (#346,
   * after the static-import consult, before the single-type-import
   * consult): the occurrence file's own top-level declarations of
   * the spelling resolve above the imports (the #346 residual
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
    // T-5 (#320): the kind gate's guard-less entry points pass NULL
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
      // T-6 (#321): the QUALIFIED head qualification — JLS 6.5.2
      // (the PLAN-321 §2.2 ladder; the M2 propagation rule: only a
      // provable miss proceeds, any abstention terminates).
      return qualifiedSpellingResolution(
          scanner, file, level, spelling, inProgress);
    }
    // CR-1 (the CodeRabbit round on PR #348, PLAN-347 §8): the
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
    // T-5 (#320): the SINGLE-STATIC TYPE import ranks with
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
    // The SAME-CU rung (#346): the occurrence file's own top-level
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
   * The QUALIFIED-spelling resolution (T-6, #321 — the head
   * qualification, PLAN-321 §2.2): JLS 6.5.2 for a dotted extends
   * spelling, the M2 PROPAGATION RULE as the load-bearing
   * invariant — only a provable miss ({@code noneOf()}) proceeds
   * to the next stage; any abstention TERMINATES the whole
   * resolution (an abstaining head means the site cannot be proven
   * error-free — a later package-reading HIT over it would mint a
   * binding on a javac-error-typed site, the primary bug class).
   *
   * <p>(a) the HEAD resolves as a TYPE in scope by the landed
   * simple-spelling ladder (the recursive
   * {@link #fullUniverseTypeFile} consult — the tp-clause CR-1
   * guard, the lexical rung, the T-5 single-static kind consult,
   * the same-CU rung, the single-type import consult, the
   * same-package unique resolution with its R11-2 count and kind
   * gates — the N8 interface-head divergence is receipted in
   * PLAN-321 §6; the round-5 F-cr5-1 fold: a
   * same-package-unique mint is health-gated here — an unhealthy
   * universe cannot prove the match unique, and the import-based
   * definite exits keep their GROUP D contract). After the (a) SOURCE miss: the R1-5
    * SAME-PACKAGE BINARY head probe (a classfile-only head beats
    * every on-demand candidate at javac; present-or-unreadable
    * abstains present-but-unenumerable), the R1-7 JAVA.LANG
    * consult (an implicit on-demand import, JLS 7.5.5; a matching
    * java.lang type outranks the package reading and the site
    * abstains), and the (b') STATIC-ON-DEMAND head suppliers
    * (a base that supplies, or may supply, the head abstains; the
    * recursion guard threaded verbatim). (b) the TYPE-IMPORT-ON-DEMAND candidates
   * (JLS 7.5.2, the ladder's own {@code onDemandImportedPackages}
   * view): declared candidates via the count-exposing
   * {@link #resolveDottedResolution} — duplicates (within OR
   * across packages) abstain BEFORE any binary consult (R21-5); a
   * unique candidate passes the accessibility gate (the P-k22
   * discipline, per-candidate fail-closed per the R3-7 receipt;
   * since the round-12 R12-1 fold a BLANK-PACKAGE candidate
   * abstains UNCONDITIONALLY — an on-demand import can never
   * legally name an unnamed-package type, the javac oracle
   * "package a does not exist" from any occurrence package); a
   * declared-binary-only head abstains
   * PRESENT-BUT-UNENUMERABLE; an UNREADABLE probe abstains
   * (R10-7 — never prove). (c) the PACKAGE reading (a TYPE head
   * beats it, JLS 6.5.2): the full dotted spelling over
   * {@link #resolveDottedResolution} (the {@code $}-form
   * discipline — the package verbatim, only nesting joins
   * convert); duplicates abstain BEFORE the binary split-point
   * probes (R19-1) — including the round-6 type-bearing
   * PROPER-PREFIX duplicates, the R6-3 fold inside the shared
   * helper); the round-7 R7-2 missing-member gate rides the
   * miss (a prefix resolving as a declared source type makes
   * the leaf "cannot find symbol" — never the proven absence); a
   * BLANK-package match is
   * invisible from a packaged CU (the R1-8 gate); the R1-9
   * accessibility gate on the HIT; duplicates abstain BEFORE the
   * binary split-point probes (R19-1); a FOUND binary type portion abstains
   * present-but-unenumerable; UNREADABLE abstains (R10-7); all
   * ABSENT ⇒ the provable miss under a HEALTHY universe
   * ({@code noneOf()}, the M-2 analog) and the abstention on an
   * unhealthy one. The source-spelling match is the DOTTED FORM
   * ONLY — internal binary-name lookups never route through it
   * (the #321 pitfall; a literal {@code $} in one identifier never
   * converts — a source {@code Outer$Base} never names the nested
   * {@code Outer.Base}, the P18 receipt).
   */
  private static TypeResolution qualifiedSpellingResolution(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String level,
      String spelling,
      Set<String> inProgress) {
    int firstDot = spelling.indexOf('.');
    String head = spelling.substring(0, firstDot);
    String tail = spelling.substring(firstDot + 1);
    // (a) the head as a type in scope — the recursive consult runs
    // the full simple-spelling ladder (the CR-1 tp guard included)
    // under the SAME (file, level) guard set; a cyclic shape
    // self-guards (the head spelling is a fresh key).
    TypeResolution inScope = fullUniverseTypeFile(
        scanner, file, level, head, inProgress);
    if (inScope.abstain()) {
      return TypeResolution.abstainOf();
    }
    if (inScope.resolved() != null) {
      // The CodeRabbit round-5 F-cr5-1 fold (thread 4995032514,
      // PLAN-321 §21.1): a head HIT minted by the ladder's FINAL
      // same-package-unique rung is UNIQUENESS-DEPENDENT (a
      // count-based mint over the declared universe) — an
      // unhealthy universe cannot prove the match unique (a
      // missing declared root can hide the duplicate namesake),
      // and the tail walk over it would mint a definite verdict
      // on an unprovable head. The gate discriminates by
      // PROVENANCE: import-based definite exits (single-type,
      // single-static) and same-CU/lexical mints are preserved;
      // the R1-5 binary head probe below keeps its own
      // universe-independent contract.
      if (!declaredUniverseHealthy(scanner)
          && samePackageUniqueHeadMint(
              scanner, file, head, inScope.resolved(), inProgress)) {
        return TypeResolution.abstainOf();
      }
      // The CodeRabbit round-6 R6-2 fold (thread 4996439510,
      // PLAN-321 §22.2): the head's OWN accessibility from the
      // occurrence package gates the tail walk — the SAME
      // prefixAccessibleToImporter discipline as the (b) candidate
      // stage and the R1-9 package-reading gate. A single-type
      // import of a package-private head is a compile error at
      // the use site (javac ground truth: "Hidden is not public
      // in p; cannot be accessed from outside package") — never a
      // definite tail-walked binding. RESIDUAL (the §22.5
      // receipt): a same-CU PRIVATE nested head (legal Java, JLS
      // 6.6.1) also abstains — the private-first rule matches the
      // tail's own qualifiedMemberAccessible stance (fail-closed,
      // pinned by the Q3k cell).
      if (!WildcardBindingSuppliers.prefixAccessibleToImporter(
                inScope.resolved().file(), inScope.resolved().declarationStart(),
          file.packageName())) {
        return TypeResolution.abstainOf();
      }
      return tailWalk(scanner, inScope.resolved(), tail,
          file.packageName());
    }
    // The CodeRabbit round-1 R1-5 fold: a BINARY same-package head
    // beats every on-demand candidate at javac (6.4.1: the
    // same-package type — even classfile-only — outranks the
    // import; the reviewer's probe: javac binds the binary
    // demo.Outer and errors naming ITS missing Base, ignoring the
    // declared other.Outer). After the (a) SOURCE miss, probe the
    // occurrence package's classfile for the head: present-or-
    // unreadable ⇒ ABSTAIN present-but-unenumerable (never the
    // (b) HIT over the shape; binaryLookupHit semantics, R10-7).
    if (binaryLookupHit(scanner,
            List.of(classfileSpelling(file.packageName(), head)))) {
      return TypeResolution.abstainOf();
    }
    // The CodeRabbit round-1 R1-7 fold: java.lang is an implicit
    // on-demand import (JLS 7.5.5/6.4.1) — a java.lang type of
    // the head's name is IN SCOPE and outranks the package
    // reading (the reviewer's probe: `Thread.Base` with a source
    // package `Thread` errors on java.lang.Thread's missing Base
    // — the source package is UNREACHABLE at javac). Consult the
    // adapter JVM's java.lang WITHOUT initialization
    // (Class.forName(name, false, loader)); CNFE ⇒ absent; ANY
    // other throwable ⇒ ABSTAIN (fail closed). The
    // adapter-JVM-vs-target-JDK divergence is RECEIPTED (the
    // first reflective self-JVM consult in the codebase — flagged
    // to the owner, PLAN-321 §18): java.lang's classic types are
    // stable across the supported majors.
    if (javaLangTypePresent(head)) {
      return TypeResolution.abstainOf();
    }
    // (b') the STATIC-ON-DEMAND head suppliers (the fresh-eyes
    // MAJOR-3 fold): JLS 6.5.5.1 puts static-on-demand member
    // types in scope for the simple head AHEAD of any package
    // reading — javac binds them (the reviewer's probe: exit 0,
    // q.X.Outer$Inner). This tier does not resolve THROUGH the
    // static member (its declaring-type walk is the T-5 kind
    // consult's own surface); a base that supplies — or may
    // supply — the head ABSTAINS (never a package-reading HIT
    // over the static supplier, and never a fabricated HIT on a
    // default-package decoy invisible from a packaged CU). The
    // recursion guard passes through VERBATIM (the CodeRabbit
    // round-1 R1-6 fold: the cyclic shape — p.Holder importing
    // static p.Holder.* and extending other.Base — must ABSTAIN
    // on the guard collision, never StackOverflowError).
    for (String staticPrefix
        : WildcardBindingSuppliers.staticOnDemandPrefixes(file)) {
      if (WildcardBindingSuppliers.onDemandSupplierPresent(
          scanner, file, staticPrefix, head, true, inProgress)) {
        return TypeResolution.abstainOf();
      }
    }
    // (b'') the TYPE-ON-DEMAND INHERITED-member heads (the bot's
    // round-3 inline finding): a DOTTED type-on-demand prefix
    // (`import p.Child.*;`) puts ALL accessible member types —
    // including INHERITED ones — in scope by simple name (JLS
    // 6.5.5.1); the (b) declared-spelling search misses them
    // (`p.Child.Head` has no declaration when Child inherits Head
    // from p.Parent). A prefix that supplies — or may supply — the
    // head ABSTAINS before the package reading can mint a HIT over
    // an unrelated package named like the head.
    // The E2 fold's candidate collector — declared before the loop.
    List<String> inheritedHeadCandidates = new ArrayList<>();
    for (String importedPackage
        : WildcardBindingResolution.onDemandImportedPackages(file)) {
      if (importedPackage.indexOf('.') < 0) {
        // The package form (one segment) has no member types.
        continue;
      }
      // The round-4 MAJOR-1 fold: resolveDottedResolution, never
      // the conflating null wrapper — a DUPLICATE prefix
      // declaration (two files declaring p.Child) must ABSTAIN,
      // never read as a miss and fall through to the (b) stage's
      // candidate HIT over a javac-ambiguous site.
      WildcardBindingUniverse.TypeResolution prefixResolution =
          resolveDottedResolution(scanner, importedPackage);
      if (prefixResolution.abstain()) {
        return TypeResolution.abstainOf();
      }
      if (prefixResolution.resolved() == null) {
        // The round-4 MAJOR-2 fold: a BINARY-ONLY type prefix
        // (a classfile, not a declared source) inheriting the
        // head from its superclass is invisible to the source
        // lookup — probe the binary type spellings of the prefix
        // itself; found or unreadable ⇒ the inherited members are
        // unenumerable ⇒ ABSTAIN.
        if (binaryLookupHit(scanner, WildcardBindingSuppliers
                .typePrefixClassfiles(importedPackage))) {
          return TypeResolution.abstainOf();
        }
        // The round-21 E2 fold, arm 2 (thread 4995385584) — THREE
        // classes of the unresolved prefix:
        // (i) it names a REAL package (equals a walked package or
        // is its ancestor — `a.b` in q4-multi): the GENUINE-MISS
        // continue, the (b) candidate resolves through it;
        // (ii) its FIRST SEGMENT names a walked package but the
        // full spelling resolves NOWHERE (`p.Missing.*` with p
        // existing): javac errors the CU ("package Missing does
        // not exist") — the bot's inconclusive rule: ABSTAIN,
        // never the package-reading binding over the error-typed
        // CU;
        // (iii) its first segment names NO walked package
        // (`jakarta.ws.rs.*` with the classpath off): the
        // framework-package artifact — CONTINUE (the pre-E21
        // receipt; the adapter cannot prove a classpath package
        // missing).
        if (!namesSourcePackage(scanner, importedPackage)
            && firstSegmentNamesSourcePackage(scanner,
                importedPackage)
            // The round-23 arm-2 gate (the validation-run-3 finding):
            // the abstain's javac-error justification requires the
            // package absent from the BINARY inputs too — a split
            // package (the first segment a walked source package,
            // the rest a real classpath package) is legal Java; the
            // genuine-miss continue owns it.
            && !binaryMediaMightHoldPackage(scanner, importedPackage)) {
          return TypeResolution.abstainOf();
        }
        // A genuine miss: the (b) stage and the package consult own
        // it.
        continue;
      }
      // The round-4 MINOR-3 fold: a DIRECT declaration of the
      // head as a member type of the resolved prefix must reach
      // the (b) candidate stage (which handles accessibility,
      // competing imports, and the health gate) — only INHERITED
      // or unenumerable suppliers abstain here.
      WildcardBindingUniverse.TypeResolution directHead =
          resolveDottedResolution(scanner, importedPackage + "." + head);
      if (directHead.resolved() != null) {
        // The round-19 fold (thread 5023297635): the DIRECT head
        // hit still validates the PREFIX's own hierarchy edge —
        // an error-typed supplier (`p.Child extends p.Base` with
        // a FINAL Base) ABSTAINS here, never continues to the
        // (b) candidate stage's HIT over the illegal hierarchy.
        // The edge consult is the ONE predicate (the §35
        // rewrite); a VALID edge preserves the direct-head
        // result unchanged.
        if (!WildcardBindingSuppliers.hierarchyEdgesValid(
                scanner, prefixResolution.resolved(), inProgress)) {
          return TypeResolution.abstainOf();
        }
        // The head is DIRECTLY declared (the declared-spelling
        // search finds it) — the (b) stage resolves it.
        continue;
      }
      // The E2 fold, arm 1's (a)-loop half: the INHERITED head —
      // resolve it BEFORE the supplier abstention; a hit collects
      // the superclass-qualified spelling and skips the abstention
      // (the head IS resolvable through the inherited path; the
      // (b) stage's candidate join resolves).
      // The recall-8 edge-validation fold (the direct-head arm's
      // discipline): the inherited candidate must not mint a HIT over
      // an illegal hierarchy — the prefix's own edge validates BEFORE
      // the spelling is collected (a FINAL Base, a kind-incompatible
      // target, a cyclic edge — the false-DEFINITE the round-19 fold
      // closed for the direct arm, thread 5023297635).
      if (!WildcardBindingSuppliers.hierarchyEdgesValid(
              scanner, prefixResolution.resolved(), inProgress)) {
        return TypeResolution.abstainOf();
      }
      String inheritedHead = inheritedHeadSpelling(scanner,
          prefixResolution.resolved(), head, inProgress);
      if (inheritedHead == INCONCLUSIVE) {
        // The unresolvable-superclass / duplicate-member shapes — the
        // CU is javac-error-typed; the bot's inconclusive rule.
        return TypeResolution.abstainOf();
      }
      if (inheritedHead != null) {
        inheritedHeadCandidates.add(inheritedHead);
        continue;
      }
      if (WildcardBindingSuppliers.onDemandSupplierPresent(
          scanner, file, importedPackage, head, false, inProgress)) {
        return TypeResolution.abstainOf();
      }
    }
    // The round-21 E2 fold (thread 4995385584), arm 1 — the
    // INHERITED-member head: the on-demand import supplies the
    // prefix's inherited member types too (JLS 6.5.5/7.5.2); the
    // declared-spelling search misses `p.Child.Head` when Head is
    // declared on p.Parent. The superclass-qualified spelling joins
    // the (b) candidate set below (single level, the family's
    // residual scope) — the inherited path resolves p.Parent.Head
    // and the tail walk composes p.Parent$Head$Tail, never the
    // unrelated package Head. A DECLARED head wins by construction
    // (the direct spelling resolved above and continued); an
    // inherited head skips the supplier abstention below (the head
    // IS resolvable — the unresolvable-head abstention must not
    // fire).
    // (b) the TYPE-IMPORT-ON-DEMAND candidates: the DECLARED side
    // first — duplicates abstain BEFORE any binary consult (R21-5).
    List<String> importedPackages =
        WildcardBindingResolution.onDemandImportedPackages(file);
    List<ResolvedType> candidates = new ArrayList<>();
    for (String importedPackage : importedPackages) {
      TypeResolution candidate = resolveDottedResolution(
          scanner, importedPackage + "." + head);
      if (candidate.abstain()) {
        return TypeResolution.abstainOf();
      }
      if (candidate.resolved() != null
          && candidates.stream().noneMatch(existing ->
              samePhysicalFile(existing.file(),
                  candidate.resolved().file())
              && existing.declarationStart()
                  == candidate.resolved().declarationStart())) {
        candidates.add(candidate.resolved());
      }
    }
    // The E2 fold, arm 1's candidate join: the inherited-head
    // spellings resolve through the same declared-side discipline
    // (duplicates abstain; a unique hit joins the candidate set —
    // competing with any declared candidate, the ambiguity rule).
    for (String inherited : inheritedHeadCandidates) {
      TypeResolution candidate = resolveDottedResolution(
          scanner, inherited);
      if (candidate.abstain()) {
        return TypeResolution.abstainOf();
      }
      // The recall pass's dedup: the SAME declaration can arrive
      // twice — the (b) declared side already resolved p.Parent.Head
      // via one import while an inherited spelling for another
      // prefix resolves the IDENTICAL declaration (two prefixes
      // inheriting Head from the same parent, or a declared and an
      // inherited import of the same type). JLS 6.5.5.1's ambiguity
      // rule fires only on DIFFERENT types; ResolvedType is not
      // identity-stable across consults, so the key is
      // (file, declarationStart).
      if (candidate.resolved() != null
          && candidates.stream().noneMatch(existing ->
              samePhysicalFile(existing.file(),
                  candidate.resolved().file())
              && existing.declarationStart()
                  == candidate.resolved().declarationStart())) {
        candidates.add(candidate.resolved());
      }
    }
    if (candidates.size() > 1) {
      return TypeResolution.abstainOf();
    }
    if (candidates.size() == 1) {
      // The fresh-eyes MAJOR-2 fold: a DECLARED candidate never
      // bypasses the OTHER packages' binary probes — javac is
      // ambiguous on the mixed declared+binary shape (the
      // reviewer's probe: "reference to Outer is ambiguous — both
      // class b.Outer in b and class a.Outer in a match").
      for (String importedPackage : importedPackages) {
        if (resolveDottedResolution(
                scanner, importedPackage + "." + head).resolved()
            != null) {
          continue;
        }
        // The CodeRabbit round-1 R1-2 sibling sweep: the binary
        // head readings include the TYPE-PREFIX readings (a
        // binary type spelled by a suffix of the dotted prefix
        // supplying the head as a member — `p/Outer$Head.class`
        // beside `import p.Outer.*`); bounded at n+1 probes.
        if (binaryLookupHit(scanner, WildcardBindingSuppliers
            .memberClassfiles(importedPackage, head))) {
          return TypeResolution.abstainOf();
        }
      }
      // The fresh-eyes MAJOR-4 fold: the count-based HIT consults
      // the health gate (the M-2 asymmetry closed): an unhealthy
      // universe cannot prove the match unique — a missing
      // declared root can hide the duplicate that would abstain.
      if (!declaredUniverseHealthy(scanner)) {
        return TypeResolution.abstainOf();
      }
      // The accessibility gate (JLS 6.6.1/7.5.2 — the P-k22
      // discipline; per-candidate fail-closed per the R3-7
      // receipt: one accessible + one package-private candidate
      // abstains where javac binds the accessible one — PLAN-321
      // §6).
      ResolvedType candidate = candidates.get(0);
      // The CodeRabbit round-12 R12-1 fold (thread 5008593755),
      // STRENGTHENED by the §28.5 amendment (the plan-review
      // javac oracle): a candidate declared in the UNNAMED
      // package can NEVER be legally named by an on-demand
      // import — from ANY occurrence package (javac 17.0.21.1+2:
      // "package a does not exist", exit 1, from a default-package
      // CU too); its dotted form (a.Head) masquerades as a
      // package-qualified candidate under `import a.*;` —
      // ABSTAIN UNCONDITIONALLY on the blank-package candidate,
      // never the definite tail-walked HIT (the same oracle as
      // the (c) stage's R1-8 gate; the (c) shape differs — a
      // same-package qualified name there involves NO import
      // line, which is why that gate stays conditional).
      if (candidate.file().packageName().isBlank()) {
        return TypeResolution.abstainOf();
      }
      if (!WildcardBindingSuppliers.prefixAccessibleToImporter(
                candidate.file(), candidate.declarationStart(),
          file.packageName())) {
        return TypeResolution.abstainOf();
      }
      return tailWalk(scanner, candidate, tail, file.packageName());
    }
    // No declared candidate: the BINARY tri-state per on-demand
    // package (a classfile-only head is present-but-unenumerable;
    // R10-7 — UNREADABLE abstains, never proves) — at EVERY
    // member reading (the R1-2 sibling sweep: the type-prefix
    // readings included).
    for (String importedPackage : importedPackages) {
      if (binaryLookupHit(scanner, WildcardBindingSuppliers
          .memberClassfiles(importedPackage, head))) {
        return TypeResolution.abstainOf();
      }
    }
    // (c) the PACKAGE reading: the full dotted spelling over the
    // declared universe — duplicates abstain BEFORE the binary
    // split-point probes (R19-1).
    TypeResolution packageReading =
        resolveDottedResolution(scanner, spelling);
    if (packageReading.abstain()) {
      return TypeResolution.abstainOf();
    }
    // The CodeRabbit round-1 R1-8 fold: a BLANK-package
    // declaration is INVISIBLE from a packaged CU at javac (the
    // P-r1h probe: "package Outer does not exist") — its dotted
    // form matches the spelling textually, but the match is a
    // fabrication; the site is error-typed ⇒ ABSTAIN. A
    // default-package OCCURRENCE keeps the match (the control
    // probe: exit 0).
    if (packageReading.resolved() != null
        && packageReading.resolved().file().packageName().isBlank()
        && !file.packageName().isBlank()) {
      return TypeResolution.abstainOf();
    }
    if (packageReading.resolved() != null) {
      // The CodeRabbit round-1 R1-9 fold: the package-reading HIT
      // consults the accessibility gate (the (b) arm's own
      // `prefixAccessibleToImporter` discipline): a
      // package-private cross-package hit is an error-typed site
      // at javac — ABSTAIN, never a HIT.
      if (!WildcardBindingSuppliers.prefixAccessibleToImporter(
                packageReading.resolved().file(), packageReading.resolved().declarationStart(),
              file.packageName())) {
        return TypeResolution.abstainOf();
      }
      // The fresh-eyes MAJOR-4 fold: the count-based HIT consults
      // the health gate (the M-2 asymmetry closed) — an unhealthy
      // universe cannot prove the match unique.
      if (!declaredUniverseHealthy(scanner)) {
        return TypeResolution.abstainOf();
      }
      return packageReading;
    }
    // The CodeRabbit round-7 R7-2 fold (thread 5001444513,
    // PLAN-321 §23.2, the SCOPED design): a MISS whose proper
    // prefix resolves as a declared SOURCE type is a MISSING
    // MEMBER ("cannot find symbol" at javac, JLS 6.5 — the
    // probed ground truth), never the package miss whose proven
    // absence the M2 callers trust ⇒ ABSTAIN. Scoped to THIS
    // consult deliberately: the (b) candidate loop's noneOf
    // means CONTINUE (the flip shape — `import other.Outer.*`
    // beside `p2.*` with the member absent — is legal Java,
    // probed exit 0, and must keep its definite).
    if (dottedTypePrefixResolves(scanner, spelling)) {
      return TypeResolution.abstainOf();
    }
    // The binary split-point probes: the spelling is ambiguous
    // between package/type/member readings (JLS 6.5.2), so EVERY
    // reading's TOP-LEVEL type classfile is probed — split k means
    // segments[0..k-1] are the package and segments[k] the
    // top-level type (its nested members live in the SAME classfile
    // — binary names join nesting with `$`, so the top-level probe
    // covers them); k=0 is the head-as-default-package-TYPE reading
    // (`Outer.Tail` with binary Outer — the implementation-review
    // MAJOR-3 fold: the head-as-type reading was unprobed and a
    // healthy-universe miss minted a false provable absence). A
    // FOUND at any split means a binary type the tail cannot walk
    // (or the type itself, for a two-segment spelling) ⇒
    // present-but-unenumerable.
    String[] segments = spelling.split("\\.", -1);
    for (int split = 0; split < segments.length; split++) {
      StringBuilder prefix = new StringBuilder();
      for (int index = 0; index <= split; index++) {
        if (index > 0) {
          prefix.append('/');
        }
        prefix.append(segments[index]);
      }
      if (binaryLookupHit(scanner, List.of(prefix + ".class"))) {
        return TypeResolution.abstainOf();
      }
    }
    // All probes a confirmed ABSENCE: the miss is provable only
    // under a healthy declared universe (the M-2 analog — a
    // missing declared root can hide the declaration).
    return declaredUniverseHealthy(scanner)
        ? TypeResolution.noneOf() : TypeResolution.abstainOf();
  }

  /**
   * The TAIL walk (PLAN-321 §2.2(d)): each dotted segment must
   * name a DIRECT member type of the previous level — positionally
   * inside the RESOLVED declaration (the #349 direct-membership
   * discipline: a local class's member rendering string-equal
   * through a {@code $}-ordinal or literal-{@code $} collision
   * never counts), not locally enclosed (JLS 6.7 — no canonical
   * name), and ACCESSIBLE from the occurrence's package — the
   * QUALIFIED-NAME access rule
   * ({@link #qualifiedMemberAccessible}: public, interface-enclosed
   * (JLS 9.5), or the member's own package; a protected member
   * requires same-package per the r10a probe — the
   * {@code isInheritedIntoPackage} discipline stays with the
   * inherited-member callers). A
   * missing, duplicate, inaccessible, or local-enclosed segment
   * ABSTAINS (the CU is error-typed at the extends clause —
   * fail-closed, P-q6).
   */
  private static TypeResolution tailWalk(
      SourceMetadataScanner scanner,
      ResolvedType current, String tailSegments,
      String occurrencePackage) {
    SourceMetadataScannerState.SourceFile file = current.file();
    String declaredName = current.declaredName();
    int declarationStart = current.declarationStart();
    for (String segment : tailSegments.split("\\.", -1)) {
      // The resolved level's span (the #349 direct-membership
      // bound: the member must sit positionally INSIDE the
      // resolved declaration — a literal-`$` top-level in the
      // SAME file renders string-equal to the member's
      // `$`-form and must never count).
      int declarationEnd = declarationEndOf(file, declarationStart);
      if (declarationEnd < 0) {
        // The resolved declaration's span cannot be established —
        // fail closed (never an unbounded positional bound).
        return TypeResolution.abstainOf();
      }
      SourceMetadataScannerState.TypeInfo member = null;
      int matches = 0;
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(file)) {
        if (!segment.equals(type.name())
            || !SourceMetadataScanner.typeContaining(
                    file, type.start())
                .equals(declaredName + "$" + segment)
            || type.start() <= declarationStart
            || type.start() >= declarationEnd
            || SourceMetadataScannerTextLayer13.isLocalType(file, type)
            // The recall-6 M1-consistency fix: the sibling gates
            // (5170/5457/6457/6764) migrated to the facts-first form
            // — the parsed locallyEnclosed fact is BROADER (an
            // anonymous-body enclosure parses locallyEnclosed while
            // the textual containment walk never sees it), so the
            // un-excluded local type could count toward matches == 1
            // and mint a hit over a declaration with no canonical
            // name (JLS 6.7) — the false-DEFINITE direction the M1
            // fix closed at the dotted-form counting.
            || locallyEnclosedOrFact(file, type)) {
          continue;
        }
        matches++;
        member = type;
      }
      if (matches != 1 || member == null
          || !qualifiedMemberAccessible(
              scanner, file, member, occurrencePackage)) {
        return TypeResolution.abstainOf();
      }
      declaredName =
          SourceMetadataScanner.typeContaining(file, member.start());
      declarationStart = member.start();
    }
    return TypeResolution.hitOf(
        new ResolvedType(file, declaredName, declarationStart));
  }

  /**
   * The QUALIFIED-NAME access rule for one tail segment (the
   * CodeRabbit round-1 R1-10 fold, the r10a/r10b probes): a member
   * type named through a qualified spelling is accessible only
   * when PUBLIC, interface-enclosed (JLS 9.5's implicit public),
   * or in the member's OWN package — a PROTECTED member is NOT
   * accessible cross-package even as an extends-clause target
   * (javac: "Base has protected access in Outer" — 6.6.2.1's
   * subclass qualifier must be the SUBCLASS or lower, and
   * {@code p.Outer} is the DECLARING type; the extends declaration
   * grants nothing). The r10f subclass-qualifier shape
   * ({@code class N extends U.Base {}} inside {@code class U
   * extends p.Outer {}}) compiles at javac and is RECEIPTED as a
   * false-ABSTENTION residual (PLAN-321 §18 — safe direction).
   * {@link InheritedSuperclassResolution#isInheritedIntoPackage}
   * is UNTOUCHED (its inherited-member callers keep the widened
   * protected rule — a subclass DOES inherit protected members).
   */
  private static boolean qualifiedMemberAccessible(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile memberFile,
      SourceMetadataScannerState.TypeInfo member,
      String occurrencePackage) {
    String annotations =
        scanner.typeAnnotationBlock(memberFile, member.start());
    if (SourceMetadataScanner.hasModifier(annotations, "private")) {
      return false;
    }
    if (SourceMetadataScanner.hasModifier(annotations, "public")) {
      return true;
    }
    // JLS 9.5 (the round-1 verification review's MAJOR-1 fold, the
    // bot's round-2 correction): a member type declared DIRECTLY
    // in an interface is implicitly public — the INNERMOST
    // enclosing type is the discriminator (a class nested in an
    // interface is itself implicitly public, but ITS members
    // follow the class's own modifiers: the bot's probe shape
    // `interface I { class Outer { protected Base } }` still
    // rejects `Outer.Base` cross-package; only the
    // directly-interface-owned member is implicitly public).
    SourceMetadataScannerState.TypeInfo immediateOwner = null;
    for (SourceMetadataScannerState.TypeInfo enclosing
        : SourceMetadataScanner.typeDeclarations(memberFile)) {
      if (enclosing.start() < member.start()
          && member.start() < enclosing.end()
          && (immediateOwner == null
              || enclosing.start() > immediateOwner.start())) {
        immediateOwner = enclosing;
      }
    }
    if (immediateOwner != null
        && "interface".equals(immediateOwner.kind())) {
      return true;
    }
    return memberFile.packageName().equals(occurrencePackage);
  }

  /**
   * The end offset of the declaration starting at {@code start}, or
   * {@code -1} when the declaration cannot be found — the
   * FAIL-CLOSED sentinel (the implementation-review MINOR-10 fold:
   * a missing declaration must never widen the #349 positional
   * bound to an unbounded span; the tail walk abstains on it).
   */
  private static int declarationEndOf(
      SourceMetadataScannerState.SourceFile file, int start) {
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (type.start() == start) {
        return type.end();
      }
    }
    return -1;
  }

  /**
   * The relative classfile spelling for one package-qualified type
   * name (the supplier-relative derivation, PLAN-321 §2.3): the
   * package's dots as slashes VERBATIM (a literal {@code $} in a
   * package name is preserved — the directory {@code a$b} is the
   * package {@code a$b}, never {@code a.b}); a blank package
   * yields the bare {@code Name.class}.
   */
  private static String classfileSpelling(String packageName,
      String typeName) {
    return (packageName.isBlank()
        ? "" : packageName.replace('.', '/') + "/")
        + typeName + ".class";
  }

  /**
   * True when the ADAPTER JVM's java.lang declares a type of the
   * head's name (the CodeRabbit round-1 R1-7 fold): java.lang is
   * an implicit on-demand import (JLS 7.5.5), so a matching
   * java.lang type is IN SCOPE for the simple head and outranks
   * the package reading — the qualified spelling over it is
   * javac-error-typed (the P-r1g probe: `Thread.Base` with a
   * source package `Thread` errors on java.lang.Thread's missing
   * Base). {@code Class.forName(name, false, loader)} — NO
   * initialization; {@link ClassNotFoundException} ⇒ absent; ANY
   * other throwable ⇒ TRUE (fail closed — the caller abstains).
   * RECEIPT (PLAN-321 §18): the adapter-JVM's java.lang stands in
   * for the target JDK's — the first reflective self-JVM consult
   * in the codebase, flagged to the owner; java.lang's classic
   * types are stable across the supported majors. Head names are
   * Java identifiers, so array/primitive-like spellings simply
   * CNFE (pinned by cell).
   */
  private static boolean javaLangTypePresent(String head) {
    try {
      Class.forName("java.lang." + head, false,
          WildcardBindingUniverse.class.getClassLoader());
      return true;
    } catch (ClassNotFoundException absent) {
      return false;
    } catch (RuntimeException | LinkageError unexpected) {
      // Never prove over an undeterminable consult — abstain.
      return true;
    }
  }

  /**
   * True when any declared binary input READABLY holds one of the
   * qualified name's classfile spellings (the round-20 fold, thread
   * 5025386917): a FOUND binary after a source miss is provably not
   * the occurrence (a walked source) — the cyclic guard's abstain
   * carve-out. Unlike {@link #binaryLookupHit} this is FOUND-ONLY —
   * UNREADABLE keeps the abstention (the fail-closed direction).
   */
  private static boolean binaryBackEdgeReadableFound(
      SourceMetadataScanner scanner, String qualifiedName) {
    AnalysisContext context = scanner.context;
    List<java.nio.file.Path> media = new ArrayList<>();
    media.add(context.applicationClasses());
    media.addAll(context.dependencyClasspath());
    for (String relative
        : WildcardBindingSuppliers.typePrefixClassfiles(qualifiedName)) {
      for (java.nio.file.Path entry : media) {
        if (WildcardBinaryLookup.binaryEntryState(entry, relative)
            == WildcardBinaryLookup.BinaryLookup.FOUND) {
          return true;
        }
      }
    }
    return false;
  }

  /**
   * True when any declared binary input holds (or fails to
   * determine) ANY of the given relative classfile spellings: a
   * FOUND is present-but-unenumerable at this tier; an UNREADABLE
   * probe abstains, never proves (R10-7 — the fail-closed direction
   * for every non-ABSENT state). List-typed since the CodeRabbit
   * round-1 R1-2 sweep (the type-prefix `$`-join readings join the
   * package readings).
   */
  /**
   * True when the binary media MIGHT hold the imported package (the
   * round-23 arm-2 gate): a directory medium with the package
   * directory present, any unreadable medium, or ANY archive medium
   * (an archive's contents cannot be cheaply proven absent of a
   * package). The arm-2 abstain's javac-error justification ("the
   * full spelling resolves NOWHERE") only holds when the package is
   * absent from the binary inputs too — a SPLIT PACKAGE (demo a
   * walked source package, demo.extra a real classpath package) is
   * legal Java the on-demand import legitimately supplies from, and
   * abstaining over it is the false-UNPROVABLE the Q17bv receipts
   * fight. Absence is provable ONLY when every medium is a readable
   * directory provably lacking the package dir (or the media list is
   * empty).
   */
  private static boolean binaryMediaMightHoldPackage(
      SourceMetadataScanner scanner, String importedPackage) {
    AnalysisContext context = scanner.context;
    List<java.nio.file.Path> media = new ArrayList<>();
    media.add(context.applicationClasses());
    media.addAll(context.dependencyClasspath());
    String dir = importedPackage.replace('.', '/');
    for (java.nio.file.Path entry : media) {
      if (!java.nio.file.Files.exists(entry)) {
        if (!java.nio.file.Files.notExists(entry)) {
          return true;
        }
        continue;
      }
      if (java.nio.file.Files.isDirectory(entry)) {
        java.nio.file.Path pkgDir = entry.resolve(dir);
        if (java.nio.file.Files.isDirectory(pkgDir)) {
          return true;
        }
        if (!java.nio.file.Files.notExists(pkgDir)) {
          return true;
        }
        continue;
      }
      // An archive medium: package absence cannot be cheaply proven.
      return true;
    }
    return false;
  }

  private static boolean binaryLookupHit(
      SourceMetadataScanner scanner, List<String> relatives) {
    AnalysisContext context = scanner.context;
    List<java.nio.file.Path> media = new ArrayList<>();
    media.add(context.applicationClasses());
    media.addAll(context.dependencyClasspath());
    for (String relative : relatives) {
      for (java.nio.file.Path entry : media) {
        WildcardBinaryLookup.BinaryLookup state =
            WildcardBinaryLookup.binaryEntryState(entry, relative);
        if (state != WildcardBinaryLookup.BinaryLookup.ABSENT) {
          return true;
        }
      }
    }
    return false;
  }

  /**
   * True when a LOCAL class named the spelling shadows the candidates
   * BELOW the inner level at the occurrence's extends clause (the
   * block-local shadow, CodeRabbit rounds 1+3 on #349): declared
   * positionally before the occurrence (nothing can be declared
   * between a type's start and its extends clause), positioned in the
   * band between the outer and inner chain levels (the scope order
   * javac consults at the transition), and IN SCOPE — its immediately
   * enclosing block (JLS 6.3) still open at the occurrence, the
   * switch-group scope CAPPED at the next {@code case}/{@code default}
   * label for a colon-group local (#351 item 11 / B2,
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
   * The rung-8 BLOCK-LOCAL namesake sensor (T-6, #321 — the M6/N4
   * fold, PLAN-321 §2.4 step 4): true when a LOCAL class of the
   * simple name is IN SCOPE before a simple annotation occurrence in
   * the occurrence's own method — javac binds the local (JLS 6.3/
   * 6.4.1: a local class outranks every import) while NO landed
   * value-lane rung senses it ({@code namesakeDeclarations}'s K90
   * filter excludes locals wholesale; prior tiers never faced this
   * because every fall-through abstained). Runs ONLY at the rung-8
   * gate — definite exits and GROUP D hits never consult it.
   *
   * <p>SCOPE: the local's immediately enclosing block
   * ({@link #innermostEnclosingBlock}) must still be open at a
   * simple occurrence AFTER the local's declaration — a local
   * declared after the occurrence, in a closed block, or in a
   * different method never fires (JLS 6.3). The CONSERVATIVE
   * multi-occurrence rule (the R3-3 fold): the sensor fires when a
   * shadowing local precedes ANY simple occurrence in the block —
   * the adjudication is per-name-per-block while javac binds
   * per-occurrence, so any shadowed occurrence blocks the PROVEN.
   * A CLASS-HEADER site ({@code method == null}, the sentinel rule)
   * NEVER consults the sensor — a local class is never in scope at
   * a class header. An UNESTABLISHABLE method-body scope abstains
   * fail-closed (the sensor's own window: never a PROVEN over a
   * scope it cannot see).
   */
  static boolean blockLocalNamesakeShadows(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.MethodInfo method,
      String simpleName) {
    if (method == null) {
      return false;
    }
    String masked =
        SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
    int opening = SourceMetadataScannerTextLayer02.methodBodyOpening(
        masked, method.start());
    if (opening < 0) {
      // Unestablishable scope — fail closed (never a PROVEN over a
      // scope the sensor cannot see).
      return true;
    }
    int close = SourceMetadataScannerTextLayer05.matchingDelimiter(
        masked, opening, '{', '}');
    int bodyEnd = close >= 0 ? close : method.end();
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (!simpleName.equals(type.name())
          || !SourceMetadataScannerTextLayer13.isLocalType(file, type)
          || type.start() <= opening
          || type.start() >= bodyEnd) {
        continue;
      }
      int[] block = innermostEnclosingBlock(file, type.start());
      if (block == null) {
        return true;
      }
      if (blockLocalInScopeAtOccurrence(
          masked, block[0], block[1], type.start(), simpleName)) {
        return true;
      }
    }
    return false;
  }

  /**
   * True when a simple {@code @<simpleName>} occurrence sits inside
   * the block span AFTER the local's declaration — the javac scope
   * test (JLS 6.3: the local spans declaration-to-block-end). The
   * scan runs on the LITERAL-MASKED source (a string literal's
   * {@code @Path} never matches; the source is not
   * comment-stripped — a comment-resident match is the
   * pre-existing fail-closed class, receipted on #264) and
   * recognizes BOTH the contiguous and the SPACED spellings
   * (the round-11 R11-3 fold: whitespace between the @ and the
   * name is legal, JLS 3; a COMMENT between them stays the
   * registered #264 residual); the identifier boundary reads
   * the char DIRECTLY after the name (a prefix namesake
   * {@code @Pathx} never matches; a bare marker followed by
   * whitespace and a declaration — the round-10 R10-3 fold — IS
   * simple); the whitespace skip runs only for the dot check and
   * a `.` continuation is a QUALIFIED spelling, never a simple
   * occurrence (the round-8 R8-1 fold).
   */
  private static boolean blockLocalInScopeAtOccurrence(
      String masked, int blockStart, int blockEnd,
      int localStart, String simpleName) {
    int occurrence = blockStart;
    while (occurrence < blockEnd) {
      // The round-11 R11-3 fold (thread 5005389872): the @ and
      // the name may be separated by whitespace (JLS 3:
      // `@ Path("/items")` is the same occurrence as
      // `@Path(...)`) — search the @, skip whitespace, match the
      // identifier. The left boundary carries the pre-existing
      // contiguous-search parity (foo@Path matched before too —
      // a fail-closed over-match, unchanged).
      int found = masked.indexOf('@', occurrence);
      if (found < 0 || found >= blockEnd) {
        return false;
      }
      int nameStart = found + 1;
      while (nameStart < masked.length()
          && Character.isWhitespace(masked.charAt(nameStart))) {
        nameStart++;
      }
      if (!masked.startsWith(simpleName, nameStart)) {
        occurrence = found + 1;
        continue;
      }
      int after = nameStart + simpleName.length();
      // The CodeRabbit round-10 R10-3 fold (thread 5004770248):
      // the identifier boundary reads the char DIRECTLY after the
      // token (a prefix namesake @Pathx never skips; a bare marker
      // followed by whitespace and a declaration — @Path + newline
      // + public — IS a simple occurrence); the whitespace skip
      // runs ONLY for the dot check (@Path . Marker stays
      // qualified, JLS 3). The direct read is OOB-guarded
      // (a bare marker at end of source falls to the skip and the
      // after-bound arm below).
      if (after < masked.length()
          && Character.isJavaIdentifierPart(masked.charAt(after))) {
        // A prefix namesake such as @Pathx: never a simple
        // occurrence.
        occurrence = found + 1;
        continue;
      }
      while (after < masked.length()
          && Character.isWhitespace(masked.charAt(after))) {
        after++;
      }
      // The CodeRabbit round-8 R8-1 fold (thread 5002107392,
      // PLAN-321 §24.2): a `.` continuation (@Path.Marker, a
      // QUALIFIED spelling) is NOT a simple occurrence — the
      // complete-type check in the masked scan's own grammar.
      if (found > localStart
          && (after >= masked.length()
              || masked.charAt(after) != '.')) {
        return true;
      }
      // Not in scope (before the local) or a prefix namesake —
      // keep scanning the block.
      occurrence = found + 1;
    }
    return false;
  }

  /**
   * The effective scope END of a block-local class (#351 item 11 /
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
   * DIVERGENCE (registered on #264): the block bounds themselves come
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
   * identity (CodeRabbit round 4 on #349): the name-resolved
   * {@code typeHeader} picks the FIRST declaration rendering to the
   * name — a local type's {@code $}-ordinal render can collide with
   * a literal-{@code $} top-level name and yield the LOCAL's
   * (clause-less) header, fabricating a clear over a superclass that
   * has its own extends clause. Package-private for the kind gate's
   * hierarchy consult (the T-5 clauseEnd visibility precedent, #320;
   * visibility-only, placement documented per AGENTS). RAW text —
   * callers wrap {@code maskStringLiterals} (the D3-T8
   * comment-stripping divergence is receipted on #264).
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
   * A/B/C, the round-5/6 probes — a declared type inside a
   * same-named declared type, any enclosure path), and the FIRST
   * block-local transition (CodeRabbit round 4 on #349 — locals
   * between the occurrence level and its first enclosing level are
   * in scope at the occurrence and INNER to the enclosing level's
   * members, checked before the enclosing consults run).
   */
  private static boolean guardStackAbstains(
      SourceMetadataScannerState.SourceFile file,
      List<SourceMetadataScannerState.TypeInfo> chain,
      String spelling) {
    if (chain.isEmpty()) {
      // The unresolvable-owner window (CodeRabbit round 8 on #349):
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
    // The round-5 fold: only the OWN type-parameter clause checks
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
   * (CodeRabbit round 5 on #349): duplicate same-named members under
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
                chain.get(index + 1).start()),
            chain.get(index + 1).start(), spelling)) {
      return TypeResolution.abstainOf();
    }
    return TypeResolution.hitOf(
        new ResolvedType(file, enclosingDeclared,
            enclosingType.start()));
  }


  /**
   * One transition band (between the inner and outer chain levels):
   * the BLOCK-LOCAL shadows (the round-3 form) plus the TYPE
   * PARAMETERS of any method/constructor in the band whose span
   * contains the occurrence (both are declared between the levels
   * and are INNER to the outer level's members — the round-5 fold).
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
   * (CodeRabbit round 7 on #349: the broken-backspace form — Java's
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
    // CodeRabbit round 11: identifier-part boundaries on BOTH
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
   * round-6 probe family; sibling duplicates have disjoint spans and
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
          declaredMemberType(file, enclosingDeclared,
              enclosingType.start(), spelling);
      if (direct != null) {
        return TypeResolution.hitOf(direct);
      }
      if (declaredMemberAmbiguous(file, enclosingDeclared,
              enclosingType.start(), spelling)) {
        return TypeResolution.abstainOf();
      }
      // CR-1 interleaved (the CodeRabbit round on PR #348): at the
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
      // The enclosing level's OWN SIMPLE NAME (#346, nested levels
      // only — a top-level level's own name flows through the
      // guarded same-CU rung): consulted AFTER the inherited member
      // (P6a/P6b inner-scope-first), with no import guard (P12/P14).
      // The DUPLICATE-encloser discipline (CodeRabbit round 5 on
      // #349) rides inside (the PMD-forced extraction — behavior
      // identical, placement documented per AGENTS).
      TypeResolution ownName =
          ownNameResolution(file, chain, index, enclosingType,
              enclosingDeclared, spelling);
      if (ownName != null) {
        return ownName;
      }
      // The BLOCK-LOCAL SHADOW at the scope TRANSITION (CodeRabbit
      // rounds 1+3 on #349): a local class named the spelling,
      // declared positionally before the occurrence, positioned
      // between this level and the next enclosing one, and IN SCOPE
      // at the occurrence (its immediately enclosing block still
      // open there — JLS 6.3), shadows the next level's members and
      // everything below (the imports and the same-CU rung). The
      // per-transition placement preserves the inner-scope order:
      // this level's members, inherited members, and own name were
      // all consulted FIRST (a nearer member preempts the outer
      // local — the round-3 finding; a closed-block local is out of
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
      int enclosingDeclarationStart,
      String spelling) {
    List<SourceMetadataScannerState.TypeInfo> matches = new ArrayList<>();
    for (SourceMetadataScannerState.TypeInfo member
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (spelling.equals(member.name())
          && SourceMetadataScanner.typeContaining(file, member.start())
              .equals(enclosingDeclared + "$" + spelling)
          // The round-9 R9-2 sibling fold (PLAN-321 §25.5): the
          // render equality PLUS the positional identity — a
          // local class's render collision never satisfies the
          // level's member lookup (the #349 discipline).
          && isDirectMemberOf(file, member, enclosingDeclared,
              enclosingDeclarationStart)) {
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
      int enclosingDeclarationStart,
      String spelling) {
    int count = 0;
    for (SourceMetadataScannerState.TypeInfo member
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (spelling.equals(member.name())
          && SourceMetadataScanner.typeContaining(file, member.start())
              .equals(enclosingDeclared + "$" + spelling)
          && isDirectMemberOf(file, member, enclosingDeclared,
              enclosingDeclarationStart)) {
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
   * (the UNIFORM empty-slice rule, PLAN-319 §2.3 — never a
   * fabricated "no hierarchy" clear); multi-name clauses flow
   * through with every name (the caller's set-beyond-first-name
   * abstention governs).
   */
  private static ExtendsClause extendsClauseOf(String header) {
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
   * The #368 item-5 shared extends-clause reader — the prologue of the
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
   * The #368 item-5 facts-first extends-clause parse — the structural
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
    List<PermitsAstIndex.SupertypeEntry> ext = isInterface
        ? facts.implementsEntries() : facts.extendsEntries();
    List<PermitsAstIndex.SupertypeEntry> impl = isInterface
        ? List.of() : facts.implementsEntries();
    if (ext.isEmpty()) {
      return new ExtendsClause(false, !impl.isEmpty(), List.of());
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
   * The ENCLOSING level's single-level inherited member of the
   * spelling (P8/P11b): the enclosing level's superclass is resolved
   * through the same full-universe consult (recursion-guarded — the
   * same-CU rung and the nested own-name check, #346, apply to it
   * alike) and its DIRECT members of the spelling checked; the
   * deeper-hierarchy abstention applies when the resolved superclass
   * has its own clauses and no declared member of the name; the
   * empty-slice rule is UNIFORM (an extends clause slicing to no
   * name abstains — the deliberate divergence from the reference's
   * noneOf-continue).
   */
  private static TypeResolution enclosingInheritedScopeType(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String enclosingDeclared,
      String spelling,
      Set<String> inProgress) {
    // The #351 item-20 / B9 POSITIONAL header read (mirroring the
    // walk entry): the level is located by its UNIQUE render match;
    // ambiguous or missing ⇒ ABSTAIN, fail-closed — never the
    // name-based first-match header over a literal-$ collision. The
    // maskStringLiterals wrapper is preserved; the comment-stripping
    // divergence is receipted on #264.
    List<SourceMetadataScannerState.TypeInfo> enclosingChain =
        declarationChain(scanner, file, enclosingDeclared);
    if (enclosingChain == null || enclosingChain.isEmpty()) {
      return TypeResolution.abstainOf();
    }
    // The shared extends-clause prologue (the PMD-forced extraction —
    // behavior identical, shared with the walk entry): an ABSENT clause
    // continues when the header is implements-free; the
    // empty/malformed/multi-name and implements-clause shapes all
    // abstain (the UNIFORM empty-slice rule, PLAN-319 §2.3). The
    // #368 item-5 FACTS-FIRST read: the parsed clause entries replace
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
    // The CYCLIC-PAIR guard (#351 item 12 / B3): the resolved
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
    // The ENCLOSING-EDGE kind and sealed-permits gates (CodeRabbit
    // round 8 on #349) plus the #351 item-5 non-sealed gate: the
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
    List<SourceMetadataScannerState.TypeInfo> members =
        directMembersOf(resolved.file(), resolved.declaredName(),
            resolved.declarationStart(), spelling);
    if (members.size() > 1) {
      return TypeResolution.abstainOf();
    }
    if (members.isEmpty()) {
      // The deeper-hierarchy abstention, parsed clause presence first
      // (the CodeRabbit round-2 fix, PR #381): the shared
      // deeperHierarchyAbstains reader — an escaped keyword
      // (JLS 3.3) still declares a further hierarchy and the
      // unenumerable inherited set abstains (the RED receipt: the
      // literal read missed it and the outward rung selected the
      // same-package namesake — the false-DEFINITE direction); the
      // D3-T8 comment-stripping sweep (the round-3 review's finding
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
   * ambiguity) and COLLAPSE when EQUAL (the round-2 fold,
   * P-k28-extends); the surviving TYPE decision runs the
   * co-presence conflict checks (the SENSOR MANDATE: the ladder's
   * whitespace-tolerant {@code singleTypeImportFqns} and
   * {@code sameFileTopLevelNamesake}, never the legacy space-blind
   * scans) — every single-type import of the spelling must resolve
   * to the SAME declaration identity as the decision's member
   * (P-k18/probe G: the LEGAL duplicate, extended at round 2 to
   * the different-qualifier mixed pair, P-k29), else ABSTAIN
   * (P-k2a's class — DIFFERENT types); a same-CU top-level
   * namesake ABSTAINS (P-k3: a top-level namesake can never be the
   * member type); the CARRIED declaration answers the hit (the
   * R11-6 actual-declaring-type semantics, computed once inside
   * the kind consult — the round-1 perf fold deleted the former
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
    // The CodeRabbit round-2 fold (#350, PLAN-320 §9c): TWO TYPE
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
      // staticImportMemberResolution lookup (the round-1 perf
      // finding: the kind decision already resolved the superclass
      // — the extends arm consumes it, never re-resolving).
      return TypeResolution.hitOf(decision.declaration());
    }
    return TypeResolution.noneOf();
  }

  /**
   * CR-1 (the CodeRabbit round on PR #348, PLAN-347 §8): true when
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
      // Merge of #348 + #349: the blanket LOCAL abstain is NARROWED.
      // #349's cells pin javac-correct HITs for local levels whose
      // in-scope type parameters do NOT name the spelling (the
      // different-method control r4c-4: javac binds the top-level;
      // the local own-name shape CR-1a: javac binds the local). The
      // local level's own clause is checked the same as any level's;
      // the METHOD-scope parameters and the enclosing chain are
      // covered by #349's guard stack (ownClauseShadows /
      // bandMethodParamsShadow) and the per-level interleave. The
      // LADDER's local-class guard (PLAN-347 2.1, #348's loop) still
      // collects the walk-level abstention, so #348's local-extends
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
   * The SAME-CU rung (#346): the occurrence file's own TOP-LEVEL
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
   * its own error shape (round-5 probe): a top-level type literally
   * named {@code Top$Usage} renders string-equal to a NESTED
   * {@code Top.Usage}'s {@code $}-form render — javac rejects the
   * pair ("duplicate class", the binary names coincide) — so the
   * rung ABSTAINS when the match FQN equals a NESTED MEMBER
   * declaration's rendered containment; a LOCAL declaration's
   * {@code $}-ordinal render carries no binary-name identity (javac
   * renames the local's binary form, the round-6 probe — the pair is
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
   *     invisible to the guard (the registered #346 residual, the
   *     safe direction). Extractor (CodeRabbit round 1 on #349,
   *     superseding the round-2 legacy-view receipt): the
   *     identifier-aware {@code singleTypeImportFqns} view —
   *     {@code $}-names captured (the legacy extractor was
   *     {@code $}-blind), static/on-demand/one-segment excluded; a
   *     well-formed single-static entry of the spelling is consumed
   *     above this rung by the T-5 kind-aware consult (#320 - the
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
      // CodeRabbit round 11: a LOCAL class is never a top-level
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
   * single-type-import clash view (CodeRabbit round 1 on #349 — the
   * legacy extractor was $-blind), the same-package namesake
   * co-presence (7.6), the literal-$ binary-name collision (locals
   * skipped — javac renames their binary forms), the M-2 health gate
   * on the uniqueness-dependent hit (round 2 — the #318 precedent;
   * the import-based definite exits are untouched per the PLAN-319
   * round-2 ruling), the KIND gate (round 5 — an extends clause
   * names a CLASS from a class level and an INTERFACE from an
   * interface level; every other pairing, and an unresolvable
   * occurrence level, abstains), and the FINAL gate (#351 item 10 —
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
    for (String importedName :
        WildcardBindingResolution.singleTypeImportFqns(file, spelling)) {
      if (!importedName.equals(matchFqn)) {
        return true;
      }
    }
    if (!samePackageTopLevelNamesakes(scanner, file, spelling).isEmpty()) {
      return true;
    }
    // The CROSS-CU binary-name collision (CodeRabbit round 6 on
    // #349, promoting the registered residual): a same-package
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
    // The #351 item-19 / B8 compact-unit block-local shadow: with a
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
    // The #351 item-10 final gate (B1) rides the kind gate's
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
   * the occurrence level (CodeRabbit round 7 on #349): a sealed class
   * whose positional permits clause does not list the occurrence's
   * simple name is error-typed (the r7-2/r7-3 receipts). A sealed
   * superclass OMITTING the clause infers its permitted subclasses
   * and admits only when EVERY same-CU canonical direct subtype is
   * legal (#351 item 1); a MALFORMED clause rejects before either
   * branch (#351 item 6); a non-sealed superclass rejects any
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
    // The #351 item-6 comment-routing fix (round-4 F5): ONE header,
    if (!samePhysicalFile(resolved.file(), file)) {
      return true;
    }
    // The #368 item-3 FACTS-FIRST gate: when the parse-only index owns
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
   * The #368 item-3 index-owned arm of the permits gate: every boundary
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
   * The R3 textual arm of the permits gate — the pre-#368 behavior,
   * unchanged, serving exactly the files the parse-only index does not
   * own (unparseable units, implicit-class compact files,
   * containment-guard fallbacks). The comment-stripped FIRST then
   * literal-masked superHeader (both offset-preserving) feeds every
   * textual read — a REAL comment-separated clause
   * (`permits /* c *&#47; Usage`) routes through the EXPLICIT branch
   * (the round-4 probe).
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
    // The #351 item-6 malformed-explicit-clause gate: a boundary-clean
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
      // CodeRabbit round 16: a permits clause on a NON-sealed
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
      // The round-12 receipt: the sealed MODIFIER lives in the
      // declaration PREFIX (headerAtDeclaration starts at the class
      // keyword and never sees it — the same lesson as the round-10
      // modifier gate), so the prefix is checked (comment-stripped,
      // the fresh-eyes HIGH-2 fix).
      if (!superclassIsSealed(resolved.file(),
          resolved.declarationStart())) {
        return true;
      }
      // CodeRabbit round 13 + the #351 item-1 sweep: the inferred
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
    // Round-23 T3 sibling-sweep receipt (thread 5043574304): this
    // textual read is the R3 FALLBACK arm — the facts-first
    // indexOwnedPermitsOccurrence above owns every parse-indexed
    // file; the escaped-keyword blindness here only touches files
    // the index does not own (the sealedPermitsOccurrence split).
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
    // The SEALED-SUBCLASS MODIFIER requirement (CodeRabbit round 10
    // on #349, javac receipt: "sealed, non-sealed or final modifiers
    // expected"): a permitted edge still requires the extending
    // declaration to carry final, sealed, or non-sealed — a plain
    // class extending a sealed superclass is error-typed even when
    // listed. The extending declaration's header is the occurrence
    // level's own.
    if (!extendingDeclarationHasSealedModifier(file, level)) {
      return false;
    }
    // The #368 fresh-eyes hoist: the entry list is computed ONCE (the
    // duplicated typeNames slice was behavior-identical churn from the
    // item-3 signature change).
    List<String> permitted = SourceMetadataScanner.typeNames(
        superHeader.substring(permitsIndex + "permits".length(), close));
    return permitsListAdmits(scanner, permitted,
        level, file, resolved, inProgress)
        && explicitPermitsCoverSiblings(scanner, file, level, resolved,
            permitted, inProgress);
  }

  /**
   * The round-17 R17-2/3/4 supplier-lane immediate-edge consult
   * (PLAN-321 §33.2-33.4, §33.11 A6): true when the prefix's
   * resolved SUPERCLASS edge is hierarchy-valid — the DIRECT
   * cyclic pair and the sealed-permits admission (including the
   * R17-4 non-sealed modifier rule). The accessibility/final/kind
   * gates stay at the SUPPLIERS side (they predate the fold and
   * are wired per-arm there); this consult covers the gates whose
   * machinery lives here. SOURCE-RESOLVED superclasses only (the
   * A6 scope: binary/classpath superclasses are exempt, the
   * sealed-binary residual receipted on #264).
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
   * The R17-3 sealed-permits admission for the supplier lanes:
   * same-file delegates to {@link #sealedPermitsOccurrence} (the
   * full bidirectional machinery); CROSS-FILE is the supplier
   * lane's DIRECTIONAL extension (thread 5011238093's own fixture
   * is cross-package — the universe's same-file-only scope is the
   * registered kind-gaps residual and never covered it): a sealed
   * superclass OMITTING the permits clause admits only same-CU
   * canonical subtypes (JLS 8.1.6 — a cross-file subclass is
   * never inferred-permitted), an explicit clause must LIST the
   * prefix, and the extending declaration must carry the
   * sealed-hierarchy modifier. A permits clause on a NON-sealed
   * superclass rejects (the r16-3 receipt); a NON-SEALED prefix
   * over a non-sealed superclass rejects (R17-4: non-sealed
   * requires a sealed direct supertype).
   */
  private static boolean supplierSealedEdgeAdmits(
      SourceMetadataScanner scanner,
      ResolvedType prefixType,
      ResolvedType resolved,
      Set<String> inProgress) {
    // The synthesis F1 fold: the @interface guard at the consult's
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
      // The OCR synthesis fold (round 17, the same-file R17-4 gap):
      // the delegation's non-sealed-superclass branch checks only
      // the permits clause — the round-18 R18-2/B.1 fold: the
      // superinterface consult runs for PLAIN prefixes too (the
      // modifier requirement rejects them over a sealed
      // superinterface — javac "sealed, non-sealed or final
      // modifiers expected"); the sealed-superclass shapes stay
      // with the full same-file machinery (the modifier rules
      // ride sealedPermitsOccurrence's own branches).
      if (!superclassIsSealed(resolved.file(),
              resolved.declarationStart())) {
        // The round-21 G2 fold (the recall run's MEDIUM): the
        // FACTS-FIRST arm — a unicode-escaped permits spelling
        // (JLS 3.3 folds before lexing; javac rejects in Attr, so
        // parseErrorsInHeader==0 and no upstream facts gate
        // retains it) is invisible to the textual keyword scan;
        // the parsed permits presence decides when the index owns
        // the file, the textual scan stays the fallback.
        PermitsAstIndex.TypeFacts superFacts = parsedFactsAt(
            resolved.file(), resolved.declarationStart());
        // The recall-run laziness fold: the textual header is read
        // ONLY on the fallback path (the OCR pass-3 LOW discipline —
        // this consult sits on the supplier-lane hot path).
        // The recall-9 uniform gate (the plan-§4 rule every sibling
        // facts arm applies): a parse error inside the header window
        // RETAINS — the permits list can parse back empty over an
        // error-typed header (the F5 empty-slice rule), reading
        // permits-absent where the textual arm would have declined.
        if (superFacts != null) {
          if (superFacts.parseErrorsInHeader() > 0
              || !superFacts.permits().isEmpty()) {
            return false;
          }
        } else {
          // The recall-run once-and-thread fold: the header is read
          // ONCE into a local (the former double preparedHeaderOf
          // call ran the full slice+strip+mask twice on the fallback
          // arm — the consult's own hot-path discipline).
          String fallbackHeader = preparedHeaderOf(resolved);
          if (malformedPermitsIndex(fallbackHeader, 0) >= 0
              || positionalPermitsIndex(fallbackHeader, 0) >= 0) {
            return false;
          }
        }
        List<String> implementsNames = implementsNames(prefixType);
        if (!implementsNames.isEmpty()) {
          return sealedSuperinterfaceAdmits(scanner, prefixType,
              implementsNames, inProgress);
        }
        // No implements clause: the R17-4 rule over the ordinary
        // superclass (non-sealed rejects, plain clears).
        return !declaresNonSealed(prefixType.file(),
            prefixType.declarationStart());
      }
      // The round-19 §35 composition (5023297648): the sealed-
      // SUPERCLASS admission AND the superinterface admission
      // must BOTH pass — the implements names compose with the
      // sealedPermitsOccurrence delegation (the helper's
      // universe-internal callers are untouched; the composition
      // wraps at THIS supplier-lane level only).
      boolean superclassAdmits = sealedPermitsOccurrence(scanner,
          prefixType.file(), prefixType.declaredName(), resolved,
          inProgress);
      // The round-19 §35 composition (5023297648) + the F1 fold:
      // the sealed-SUPERCLASS admission AND the superinterface
      // admission must BOTH pass — the flag form subsumes the
      // former empty-implements guard (a sealed superclass
      // already provides the sealed direct supertype; the R17-4
      // fallback never re-applies).
      return superclassAdmits
          && sealedSuperinterfaceAdmits(scanner, prefixType,
              implementsNames(prefixType), inProgress, true);
    }
    String superHeader = SourceMetadataScanner.maskStringLiterals(
        SourceMetadataScanner.stripComments(
            headerAtDeclaration(resolved.file(),
                resolved.declarationStart())));
    if (malformedPermitsIndex(superHeader, 0) >= 0) {
      return false;
    }
    boolean sealedSuperclass = superclassIsSealed(
        resolved.file(), resolved.declarationStart());
    // The round-21 G2 fold (the facts arm, correctly scoped): the
    // r16-3 permits-on-NON-sealed reject reads the PARSED permits
    // presence when the index owns the file — an escaped
    // \\u0070ermits spelling is invisible to the textual scan
    // (javac rejects in Attr, so parseErrorsInHeader==0 and no
    // upstream facts gate retains it). A SEALED superclass's
    // permits are LEGAL — the presence gate applies only to the
    // non-sealed branch.
    PermitsAstIndex.TypeFacts crossFileFacts = parsedFactsAt(
        resolved.file(), resolved.declarationStart());
    int permitsIndex;
    if (crossFileFacts != null) {
      // The round-23 uniform gate (the validation-run-2 HIGH): the
      // same-file twin (~:3413) retains on parseErrorsInHeader > 0 —
      // a recovered-but-error-typed header can parse permits back
      // EMPTY (the F5 empty-slice rule), reading permits-absent
      // where the textual malformedPermitsIndex would have declined;
      // recovery can also drop the sealed flag, so superclassIsSealed
      // reads false for a genuinely sealed superclass — both the
      // fail-open directions the gate closes.
      if (crossFileFacts.parseErrorsInHeader() > 0) {
        return false;
      }
      permitsIndex = (!sealedSuperclass
          && !crossFileFacts.permits().isEmpty()) ? 0 : -1;
    } else {
      permitsIndex = positionalPermitsIndex(superHeader, 0);
    }
    if (!sealedSuperclass) {
      // r16-3 (permits on non-sealed rejects) unchanged; the round-18
      // R18-2 fold (thread 5021041776): the sealed direct supertype
      // may be a SUPERINTERFACE (JLS 8.1.1.2) — the R17-4 reject
      // fires only when NO sealed direct supertype admits the
      // prefix.
      if (permitsIndex >= 0) {
        return false;
      }
      return sealedSuperinterfaceAdmits(scanner, prefixType,
          implementsNames(prefixType), inProgress);
    }
    // The sealed-hierarchy modifier requirement (the r13-a receipt):
    // final, sealed, or non-sealed on the extending declaration.
    if (!extendingDeclarationHasSealedModifier(prefixType.file(),
        prefixType.declaredName())) {
      return false;
    }
    // The round-18 CPD dedup: the permits admission — the malformed
    // gate, the permits-omitted cross-file rule (JLS 8.1.6 — never
    // inferred-permitted cross-file; the helper's same-file
    // inference is INERT here, same-file shapes having delegated
    // to sealedPermitsOccurrence above), and the A13 name-level
    // entry matching — is the SHARED permitsEntryAdmitsSupertype
    // consult (the superinterface consult runs the same admission).
    // The round-19 §35 composition (5023297648) + the F1 fold: the
    // cross-file sealed-superclass admission AND the superinterface
    // admission must BOTH pass — the flag form subsumes the former
    // empty-implements guard (a sealed superclass already provides
    // the sealed direct supertype; the R17-4 fallback never
    // re-applies).
    return permitsEntryAdmitsSupertype(resolved, prefixType)
        && sealedSuperinterfaceAdmits(scanner, prefixType,
            implementsNames(prefixType), inProgress, true);
  }

  /**
   * The round-18 R18-2 fold (thread 5021041776, PLAN-321 §34):
   * the implements-clause names of one resolved prefix's masked
   * header — the slice parse mirrors {@code parseExtendsClause}'s
   * discipline (the T-4 uniform empty-slice rule; the typeNames
   * generic-argument stripping). Package-private for the supplier
   * lanes' superinterface consult.
   */
  // RECEIPTED PRE-PR RESIDUAL (the recall-10 MEDIUM, the #383 sweep):
  // the feeding read for sealedSuperinterfaceAdmits and the §35
  // composition arms is still TEXTUAL — an escaped \u0069mplements
  // keyword is invisible to topLevelKeywordIndex (parseErrorsInHeader
  // == 0, the Q17bs/Q17bu hazard class). The facts-first kind-paired
  // arm is the #383 follow-up PR's scope.
  static List<String> implementsNames(
      WildcardBindingUniverse.ResolvedType prefixType) {
    return implementsNames(prefixType, preparedHeaderOf(prefixType));
  }

  /** The comment-stripped, literal-masked header — the shared read
   *  (the OCR round-5 perf fold: the predicate builds it once and
   *  threads it; the discipline matches the Suppliers side). */
  static String preparedHeaderOf(
      WildcardBindingUniverse.ResolvedType prefixType) {
    return SourceMetadataScanner.maskStringLiterals(
        SourceMetadataScanner.stripComments(headerAtDeclaration(
            prefixType.file(), prefixType.declarationStart())));
  }

  static List<String> implementsNames(
      WildcardBindingUniverse.ResolvedType prefixType,
      String preparedHeader) {
    // The F4 receipt (the area-review round 1): this read reports
    // the RAW clause list — an @interface prefix's implements
    // clause is javac-rejected, and the REJECT lives in
    // hierarchyEdgesValid's annotationPrefix branch (the
    // implementsNames non-emptiness IS the reject's input). A
    // defensive isAnnotationType guard HERE would return empty
    // and silently disable that reject; any new caller consuming
    // this list for an unkinded prefix must apply its own
    // isAnnotationType check BEFORE treating the entries as
    // live supertypes (the @interface "interface" kind hazard).
    // The review-B B.3 fold: the slice is COMMENT-STRIPPED before
    // masking (the D3-T8 discipline every sibling permits/sealed
    // read carries — a commented name must never feed typeNames
    // and flip a verdict in either direction).
    String header = preparedHeader;
    // The round-19 §35 fold (5023133708): an INTERFACE prefix's
    // supertypes ride the EXTENDS clause — the same slice logic
    // reads both clauses; a class with both reads both lists.
    // The recall-8 fail-closed companion (the OCR's MEDIUM): an
    // interface's (javac-illegal) IMPLEMENTS entries must not
    // silently vanish for the Universe-internal consumers of this
    // list — hierarchyEdgesValid's plainInterfaceWithImplements
    // guard exists only on the Suppliers fallback arm. The
    // interface-with-implements shape now reads BOTH slices: the
    // extends slice for the admission loop AND the (illegal)
    // implements entries appended, so the Universe-side consults
    // (sealedSuperinterfaceAdmits' non-sealed branch, the F1
    // composition arms) retain the reject their inputs carried —
    // the class-kind reject downstream handles the illegal entries
    // (an interface implementing a class is javac-rejected; the
    // admission loop's kind gate sees them).
    int implementsIndex = topLevelKeywordIndex(header, "implements", 0);
    int extendsIndex = topLevelKeywordIndex(header, "extends", 0);
    boolean interfacePrefix = "interface".equals(typeKind(prefixType));
    // The recall-8 both-slices fix (the OCR's MEDIUM): an interface
    // with BOTH clauses is javac-ILLEGAL — the §35 override read only
    // the extends slice and the illegal implements entries silently
    // vanished for the Universe-internal consumers (fail-open over a
    // rejected CU). Both slices now read: the extends names for the
    // admission loop, the implements names APPENDED so the kind gate
    // downstream rejects (an interface implementing a class is
    // javac-rejected — the entries ARE the reject signal).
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
   * True when the declaration is a RECORD or ENUM kind (the
   * review-B B.2 fold): both are implicitly final (JLS 8.10 /
   * 8.9) and legal permitted subtypes without explicit modifiers.
   * Reads the declaration HEADER at the keyword —
   * {@code headerAtDeclaration} starts AT the keyword, so the
   * leading token IS the kind (the round-12 lesson inverted: the
   * prefix sees the modifiers but never the keyword).
   */
  static boolean declaresRecordOrEnum(
      SourceMetadataScannerState.SourceFile file, int declarationStart) {
    // The round-19 §35 kind derivation (5023133803): the
    // TYPE-DECLARATION match at the offset — any whitespace the
    // declaration pattern allows; the startsWith form missed
    // newline-separated headers. The @interface hazard: kind()
    // reads "interface" for annotation types — isAnnotationType
    // is the separate preceding check (§35.5 1(b)).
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
   * the review-B B.4 fold, javac probe: "'extends' not allowed for
   * @interfaces"): an @interface prefix with an extends clause is
   * ALWAYS javac-rejected, and an @interface is never a valid
   * permitted subtype ("subclass must extend sealed class").
   * The type-declaration start positions the KEYWORD (one past the
   * contiguous token's @) — see the body's probe receipt; the
   * primary read is therefore the @ immediately preceding the
   * start, with the bounded backward scan as the second arm.
   */
  static boolean isAnnotationType(
      SourceMetadataScannerState.SourceFile file, int declarationStart) {
    // The OCR round-3 facts-first arm: javac's Tree.Kind is
    // AUTHORITATIVE for annotation types — the textual reads below
    // miss a unicode-escaped {@code \u0040interface} spelling (the
    // exact hazard the extendsClauseOfFacts/backEdgeNames javadocs
    // receipt: real to javac, invisible to the literal read). NULL
    // facts keep the textual arms (the R3 fallback discipline).
    PermitsAstIndex.TypeFacts facts =
        parsedFactsAt(file, declarationStart);
    if (facts != null) {
      return facts.kind()
          == com.sun.source.tree.Tree.Kind.ANNOTATION_TYPE;
    }
    // The round-19 fold (thread 5023133839's strengthened cell): the
    // ORIGINAL startsWith read required the header window to BEGIN
    // at the @ — but the type-declaration start positions the
    // KEYWORD ("interface"), one past the contiguous `@interface`
    // token's @ (probe receipt: `public @interface Holder
    // implements I` → start=19, source[18]='@', the window begins
    // "interface Holder…"), so the @interface rejects (extends,
    // implements) SILENTLY never fired on the kind-gate path —
    // every prior "@interface" pin was pins-nothing. Two reads,
    // either suffices: (1) the @ immediately preceding the
    // keyword start; (2) the UNBOUNDED backward scan over the
    // comment-stripped prefix (the synthesis L3 fold: '@' and
    // 'interface' are SEPARATE TOKENS per JLS 9.6.1 — arbitrarily
    // long whitespace/comment separation is legal, so the former
    // 32-char bound was a fail-open residual; the walk finds the
    // nearest non-whitespace token before the keyword and it can
    // only be the interface's own '@' — an annotation-with-arguments
    // ends in ')' or an identifier char, a literal in its closing
    // quote, never '@'). A prefix that itself starts inside an
    // unterminated comment strips to whitespace and reads false
    // (the remaining fail-open residual, receipted: the facts-first
    // arm above owns the parse-owned files; this arm is the R3
    // fallback's).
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
   * The unbounded backward walk (the synthesis L3 fold, extracted
   * for direct unit pinning): the nearest non-whitespace token of
   * the comment-stripped prefix before the keyword start is the
   * interface's own {@code @} — an annotation-with-arguments ends
   * in ')' or an identifier char, a literal in its closing quote,
   * never '@'. A prefix that itself starts inside an unterminated
   * comment strips to whitespace and reads false (the receipted
   * fail-open residual). Package-private: the cell family pins the
   * walk in isolation (the facts-null fallback path is rare and
   * the facts arm owns every parse-recoverable file — the probe
   * receipt: even an unterminated-comment unit stays parse-owned).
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
   * The round-18 R18-2 fold (thread 5021041776, PLAN-321
   * §34.7-§34.8): the SEALED-SUPERINTERFACE admission — JLS
   * 8.1.1.2 makes a sealed direct SUPERINTERFACE a valid sealed
   * direct supertype, so the R17-4 reject fires only when NO
   * sealed direct supertype admits the prefix. True = clear.
   *
   * <p>Rules: a resolved SEALED superinterface runs the same
   * admission as the superclass path (the modifier requirement
   * via {@code extendingDeclarationHasSealedModifier}; the
   * permits listing against the prefix's simple/render/qualified
   * spellings, same-package for simple entries; same-CU permits
   * omitted infers admission — the sibling-validation
   * simplification receipted with the cross-file entry-matching
   * residual). An unresolvable superinterface is UNDECIDABLE —
   * the consult retains (fail-closed) unless another resolved
   * sealed supertype validates. A plain prefix with ANY resolved
   * sealed supertype rejects (the modifier requirement); a
   * non-sealed prefix with an ADMITTING sealed supertype
   * validates; no sealed supertypes at all falls back to the
   * R17-4 rule (non-sealed rejects, plain clears).
   */
  static boolean sealedSuperinterfaceAdmits(
      SourceMetadataScanner scanner,
      WildcardBindingUniverse.ResolvedType prefixType,
      List<String> implementsNames,
      Set<String> inProgress) {
    return sealedSuperinterfaceAdmits(scanner, prefixType,
        implementsNames, inProgress, false);
  }

  /**
   * The round-19 F1 fold (the area-review's empirically-confirmed
   * HIGH finding): the R17-4 fallback at the tail fires only when
   * NO sealed direct supertype exists AT ALL — a resolved sealed
   * SUPERCLASS means the modifier rule rides the SUPERCLASS
   * admission (the composition arms and the §35 predicate's
   * extends half own it), and the implements consult must not
   * re-apply the non-sealed reject over the legal shape. The
   * sealed-superinterface ADMISSION loop is unchanged: a
   * non-admitting sealed superinterface still retains (the
   * 5023297648 composition).
   */
  static boolean sealedSuperinterfaceAdmits(
      SourceMetadataScanner scanner,
      WildcardBindingUniverse.ResolvedType prefixType,
      List<String> implementsNames,
      Set<String> inProgress,
      boolean sealedSuperclassPresent) {
    boolean prefixHasModifier = extendingDeclarationHasSealedModifier(
        prefixType.file(), prefixType.declaredName())
        // The review-B B.2 fold (the javac probe, exit 0): records
        // and enums are IMPLICITLY FINAL — legal permitted subtypes
        // of a sealed supertype without any explicit modifier; the
        // modifier requirement reads them as present.
        || declaresRecordOrEnum(prefixType.file(),
            prefixType.declarationStart());
    boolean sawUndecidable = false;
    boolean anyAdmitted = false;
    List<ResolvedType> resolvedSupertypes = new ArrayList<>();
    for (String name : implementsNames) {
      // The round-18 R18-2 mechanics: the IMPLEMENTS-CONTEXT variant
      // (the kind gate skipped — an interface target in the extends
      // context abstains at the rung's kind guard, the probe-verified
      // divergence between Base and Iface on the simple-name path).
      TypeResolution resolution = fullUniverseTypeFile(scanner,
          prefixType.file(), prefixType.declaredName(), name,
          inProgress, true);
      if (resolution.abstain() || resolution.resolved() == null) {
        // The recall-run G1 fold (the HIGH finding, session 5410209e):
        // the A6 carve-out, mirroring directMemberEdgeNameValid's own
        // exemption — INTERFACE prefixes only: implementsNames returns
        // their EXTENDS list (the §35 fold), whose names the extends
        // half ALREADY validated — an unresolvable one with NO source
        // declaration anywhere was A6-exempted there (the binary-only
        // shape), and re-adjudicating it here poisons the whole
        // admission via sawUndecidable (the Q17bv receipt, the
        // false-UNPROVABLE). CLASS prefixes keep the undecidable
        // discipline — their implements names had no pre-validation
        // (Q17ae: a dangling implements name beside an admitting
        // sealed one retains, javac "cannot find symbol").
        if (!"interface".equals(typeKind(prefixType))) {
          sawUndecidable = true;
        } else if (scopedAbstentionTracesTypeParameter(
            prefixType.file(), prefixType.declaredName(), name)) {
          // The round-24 sibling gate (thread 5048582052): a
          // type-parameter superinterface is javac-rejected too
          // ("unexpected type", probe r24-3b) — never the A6
          // binary-only miss; retain (fail-closed).
          sawUndecidable = true;
        } else {
          int lastDot = name.lastIndexOf('.');
          String simple = lastDot < 0 ? name
              : name.substring(lastDot + 1);
          if (WildcardBindingSuppliers.anySourceDeclaration(scanner,
                  simple)) {
            sawUndecidable = true;
          }
        }
        continue;
      }
      ResolvedType supertype = resolution.resolved();
      // The round-24 fold (thread 5048582039): javac rejects a
      // repeated direct supertype ("repeated interface", probe
      // r24-2) — `implements I, p.I` resolving to the SAME
      // declaration must not admit twice. ResolvedType is not
      // identity-stable across consults, so the key is (file,
      // declarationStart) — the E2 candidate join's dedup
      // discipline, samePhysicalFile never raw Path.equals.
      if (resolvedSupertypes.stream().anyMatch(seen ->
          samePhysicalFile(seen.file(), supertype.file())
              && seen.declarationStart()
                  == supertype.declarationStart())) {
        return false;
      }
      resolvedSupertypes.add(supertype);
      // The round-19 §35 implements-kind rule (5023133820): every
      // resolved implements target must be INTERFACE-kind — a
      // resolved class target is javac-rejected and rejects the
      // whole hierarchy; ordinary interfaces continue to the
      // sealed admission.
      if (!"interface".equals(typeKind(supertype))) {
        return false;
      }
      // The round-21 REMOVAL receipt (thread 5028899092, the javac
      // probe): an ANNOTATION interface IS a valid supertype — javac's
      // Attr.checkBase only requires the INTERFACE flag, which
      // @interface carries (probe: `interface X extends Anno` compiles
      // clean; a class implements Anno fails only on the unimplemented
      // annotationType() — a supertype-INDEPENDENT error the adapter
      // does not model, receipted). The former target-side isAnnotation
      // reject here and in inheritedEdgeGatesValid cleared nothing and
      // rejected LEGAL edges (the false-UNPROVABLE direction); removed.
      if (!superclassIsSealed(supertype.file(),
              supertype.declarationStart())) {
        continue;
      }
      // A sealed direct supertype exists: the modifier
      // requirement applies regardless of admission.
      if (!prefixHasModifier) {
        return false;
      }
      // The OCR round-18 pass (the any/all discipline, JLS 8.1.1.2 /
      // 9.1.1.3): the prefix must be a permitted subtype of EVERY
      // resolved sealed direct supertype — CONTINUE the loop after
      // an admission; a single non-admitting sealed supertype
      // retains (never a PROVEN over the error-typed hierarchy).
      if (!permitsEntryAdmitsSupertype(supertype, prefixType)) {
        return false;
      }
      anyAdmitted = true;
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
      // The F1 fold: a resolved sealed SUPERCLASS exists — the
      // modifier rule rides the superclass admission (the
      // composition arms / the predicate's extends half); the
      // implements fallback must not re-apply the non-sealed
      // reject over the legal shape.
      return true;
    }
    // No sealed superinterface found: the R17-4 rule.
    return !declaresNonSealed(prefixType.file(),
        prefixType.declarationStart());
  }

  /**
   * The shared cross-file/same-file permits admission for one
   * SEALED resolved supertype against a prefix (the round-18
   * extraction of the superclass arm's entry-matching, shared
   * with the superinterface consult): same-file permits omitted
   * infers admission (JLS 8.1.6, the sibling-validation
   * simplification receipted); an explicit clause must list one
   * of the prefix's admissible spellings (simple/render entries
   * match only SAME-PACKAGE prefixes — the round-17 A13
   * tightening; qualified entries match the qualified spellings
   * exactly).
   */
  // RECEIPTED PRE-PR RESIDUAL (the recall-10 HIGH, the #383 sweep's
  // item 3 — the CLOSE-NOW issue owns the migration): this read is
  // still TEXTUAL (malformedPermitsIndex/positionalPermitsIndex over
  // the masked header). An escaped \u0070ermits keyword parses clean
  // (JLS 3.3) and is invisible to the textual scan — the same-file
  // inference can ADMIT an unlisted prefix (false-DEFINITE) and the
  // cross-file shape can RETAIN over legal Java (false-UNPROVABLE).
  // The facts-first arm (parsedFactsAt + parseErrorsInHeader +
  // facts.permits(), textual R3 fallback — indexOwnedPermitsOccurrence's
  // discipline) is the #383 follow-up PR's first item.
  private static boolean permitsEntryAdmitsSupertype(
      WildcardBindingUniverse.ResolvedType supertype,
      WildcardBindingUniverse.ResolvedType prefixType) {
    String superHeader = SourceMetadataScanner.maskStringLiterals(
        SourceMetadataScanner.stripComments(
            headerAtDeclaration(supertype.file(),
                supertype.declarationStart())));
    if (malformedPermitsIndex(superHeader, 0) >= 0) {
      return false;
    }
    int permitsIndex = positionalPermitsIndex(superHeader, 0);
    if (samePhysicalFile(supertype.file(), prefixType.file())) {
      // Same-CU permits omitted infers admission; an explicit
      // clause still must list the prefix.
      if (permitsIndex < 0) {
        return true;
      }
    }
    if (permitsIndex < 0) {
      return false;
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
      return false;
    }
    List<String> permitted = SourceMetadataScanner.typeNames(
        superHeader.substring(permitsIndex + "permits".length(), close));
    String prefixSimple = prefixType.declaredName()
        .substring(Math.max(prefixType.declaredName().lastIndexOf('$'),
            prefixType.declaredName().lastIndexOf('.')) + 1);
    String render = SourceMetadataScanner.typeContaining(
        prefixType.file(), prefixType.declarationStart());
    String pkg = prefixType.file().packageName();
    String qualifiedRender = pkg.isBlank() ? render : pkg + "." + render;
    String qualifiedSimple = pkg.isBlank() ? prefixSimple
        : pkg + "." + prefixSimple;
    boolean samePackage = pkg.equals(supertype.file().packageName());
    return permitted.stream().anyMatch(entry ->
        (samePackage
                && (entry.equals(prefixSimple) || entry.equals(render)))
            || entry.equals(qualifiedSimple)
            || entry.equals(qualifiedRender));
  }
  /**
   * True when the declaration's comment-stripped prefix carries the
   * {@code non-sealed} modifier (R17-4): the hyphen-aware boundary of
   * {@link #superclassIsSealed} mirrored — a {@code -} before the
   * token never reads as the modifier, and {@code nonsealed} or a
   * {@code non - sealed} space form is javac-rejected source (the
   * same registered #264 residual class).
   */
  private static final java.util.regex.Pattern NON_SEALED_WORD =
      java.util.regex.Pattern.compile(
          "(?<![\\p{javaJavaIdentifierPart}-])non-sealed"
              + "(?![\\p{javaJavaIdentifierPart}])");

  static boolean declaresNonSealed(
      SourceMetadataScannerState.SourceFile file, int declarationStart) {
    // The round-21 fold (thread 5028899056): the FACTS-FIRST arm —
    // javac's ModifiersTree carries the non-sealed flag for
    // unicode-escaped spellings (JLS 3.3 folds before lexing;
    // {@code \u006Eon-sealed} is the same modifier) that the
    // textual NON_SEALED_WORD match cannot see. The sibling
    // extendingDeclarationIsNonSealed already reads the facts; this
    // helper now matches its discipline. NULL facts keep the
    // textual match (the R3 fallback).
    PermitsAstIndex.TypeFacts facts =
        parsedFactsAt(file, declarationStart);
    if (facts != null) {
      return facts.nonSealed();
    }
    String prefix = commentStrippedPrefix(file, declarationStart);
    return NON_SEALED_WORD.matcher(prefix).find();
  }

  /**
   * The #351 item-1 EXPLICIT-branch reverse check: every same-CU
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
   * class/interface pairing javac rejects — CodeRabbit round 5/7 on
   * #349), the SEALED-PERMITS admission (round 7 — a sealed
   * superclass whose permits clause does not list the occurrence
   * level), and the #351 item-5 NON-SEALED gate (an occurrence
   * carrying `non-sealed` over a superclass that is NOT sealed — the
   * R351-5 receipt), with the D3-T1 consult: a kind-gated resolved
   * SEALED implements superinterface satisfies it too (the
   * probes21-t1 receipt). RESIDUALS (registered on #264): an
   * ABSTAINING implements name fails CLOSED (the T-4 qualified
   * family); the superinterface's own permits list is not
   * consulted.
   * <p>The D3-T1 disjunct sentence, restated for the round-7 D5-1
   * whole-clause gate: a sealed direct superinterface satisfies the
   * disjunct only when the occurrence's ENTIRE implements clause
   * validates — every entry resolved to an interface-kind
   * declaration (a class anywhere in the clause is javac "interface
   * expected here", the probes30 R351-R7-1/1b receipts) and no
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
    // The #351 item-10 final gate (B1): a final CLASS superclass is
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
    // consult (the probes21-t1 receipt): an occurrence carrying
    // `non-sealed` is satisfied by a sealed direct supertype of ANY
    // clause — the EXTENDS target OR a kind-gated resolved
    // implements superinterface (the round-2 review's load-bearing
    // disjunct). RESIDUAL (registered on #264, the T-4 qualified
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
   * The D3-T1 implements consult (CodeRabbit thread #4994040685):
   * true when the occurrence's implements clause names a RESOLVED,
   * KIND-COMPATIBLE, SEALED direct superinterface — and, since the
   * round-7 D5-1 gate (#4994754618), EVERY clause entry must
   * validate first: a CLASS anywhere in the clause is javac
   * "interface expected here" (the probes30 R351-R7-1/1b receipts,
   * order-independent) and rejects the whole consult; an abstaining
   * or unresolvable name fails CLOSED even after a sealed interface
   * validated (the R351-R7-3 receipt — javac "cannot find symbol";
   * the classpath-shape over-decline is the registered #264 T-1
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
    // The #368 item-6 M3 sweep (the fresh-eyes finding): the parsed
    // implements ENTRIES replace the masked-header token slice — an
    // annotated implements entry (invisible to the tokenizer as the
    // unresolvable "@Deprecated I" token) is REAL to javac; the
    // sibling-side twin (siblingClauseKindsClean) took the same read
    // at item 4. The kind-pairing preserves PARITY, not emptiness: an
    // interface occurrence's implementsEntries DO carry its extends
    // list in the javac representation, but the TEXTUAL arm reads the
    // source's `implements` keyword — absent on an interface — so the
    // facts arm reads List.of() for interface occurrences to mirror
    // it. Registered #264-family residual (the round-3 review): a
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
      names = "interface".equals(occurrence.kind())
          ? List.of()
          : facts.implementsEntries().stream()
              .filter(PermitsAstIndex.SupertypeEntry::extractable)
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
   * The #351 item-1 INFERRED-PERMITS SWEEP: a permits-omitting sealed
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
   * too) — the safe direction, the registered #264 residual.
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
   * The shared same-CU sibling scan of the #351 item-1 gates (the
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
   * the registered #264 residual).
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
    int lastDelimiter = Math.max(
        resolved.declaredName().lastIndexOf('$'),
        resolved.declaredName().lastIndexOf('.'));
    String superSimpleName =
        resolved.declaredName().substring(lastDelimiter + 1);
    String superDotted = resolved.declaredName().replace('$', '.');
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (type.start() == resolved.declarationStart()
          || SourceMetadataScanner.typeContaining(file, type.start())
              .equals(level)) {
        // The superclass itself; the occurrence (validated by the
        // caller's own gate).
        continue;
      }
      SiblingNaming naming = siblingNamingKind(file, type, superKind,
          superSimpleName, superDotted);
      if (naming == SiblingNaming.NONE) {
        continue;
      }
      // The #368 item-4 facts-first local read: the parsed
      // locallyEnclosed fact (self or an enclosing class parses as
      // LOCAL nesting) replaces the textual containment walk; the
      // anonymous containment keeps its textual reader (javac records
      // anonymous classes as name-empty trees the index skips — no
      // parsed counterpart).
      PermitsAstIndex.TypeFacts siblingFacts =
          parsedFactsAt(file, type.start());
      boolean enclosed = siblingFacts != null
          ? siblingFacts.locallyEnclosed() : locallyEnclosed(file, type);
      if (enclosed
          || SourceMetadataScannerTextLayer15.anonymousTypeContaining(
              file, type.start()) != null
          || naming == SiblingNaming.ILLEGAL) {
        return false;
      }
      if (!siblingResolvesTo(scanner, file, type, resolved,
          inProgress)) {
        // RESOLVED-DIFFERENT or NONEOF: the sibling's supertype is
        // another declaration — excluded from this sealed
        // hierarchy's set.
        continue;
      }
      // The round-7 sibling-side kind gate (the D5-1 class closure,
      // the plan review's finding 1): a sibling whose OWN supertype
      // clause names a RESOLVED class where an interface is
      // required is javac error-typed ("interface expected here",
      // the probes30 P1/P2 receipts) and rejects the sweep; the
      // classpath shape (unresolvable names) stays UNCHECKED — the
      // registered #264 sibling-side residual.
      if (!siblingClauseKindsClean(scanner, file, type, inProgress)) {
        return false;
      }
      if (!admit.test(type)) {
        return false;
      }
    }
    return true;
  }

  /**
   * The round-7 sibling-side clause-kind check: every UNQUALIFIED
   * name in the sibling's kind-paired supertype clause (the
   * implements clause of a class/record/enum sibling; the extends
   * clause of an interface sibling) that RESOLVES in the declared
   * universe must be an INTERFACE — a resolved class is javac
   * "interface expected here" (the probes30 P1/P2 receipts) and
   * errors the whole CU. ABSTAINING or unresolvable names are
   * IGNORED: they may be legal classpath interfaces (the
   * classpath-blindness over-decline guard — an over-broad
   * fail-closed gate would over-decline every {@code implements
   * Serializable} sibling; the registered #264 sibling-side
   * residual). QUALIFIED and `$`-spelled names abstain in the
   * resolver (the T-4 boundary) and are ignored with them.
   */
  private static boolean siblingClauseKindsClean(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo sibling,
      Set<String> inProgress) {
    String clause = "interface".equals(sibling.kind())
        ? "extends" : "implements";
    String siblingLevel = SourceMetadataScanner.typeContaining(file,
        sibling.start());
    // The #368 item-4 FACTS-FIRST read: the clean-name entries replace
    // the masked-header token slice — an annotated implements entry
    // tokenizes as an unresolvable "@Deprecated Usage" and silently
    // rides the classpath-blindness guard, while javac carries the
    // resolvable name (the #264 sibling-side residual widening the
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
        if (entry.extractable()) {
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
    String superSimpleName = resolved.declaredName().substring(
        Math.max(resolved.declaredName().lastIndexOf('$'),
            resolved.declaredName().lastIndexOf('.')) + 1);
    String superDotted = resolved.declaredName().replace('$', '.');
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
   * <p>The #368 item-6 fresh-eyes receipt (Minor 2): the clause
   * selection keeps the PRE-EXISTING textual spelling verbatim —
   * {@code superIsInterface} is computed from the SIBLING's kind (not
   * the superclass's), so a class sibling's clause is always
   * "extends" and an implements naming extracts NULL (fail-closed:
   * the caller keeps flipping). The facts arm mirrors it exactly —
   * parity over quirk; the head-qualification revisit is T-6
   * territory (PR #367).
   */
  private static String matchedClauseToken(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo sibling,
      String superSimpleName, String superDotted) {
    // The #368 item-5 FACTS-FIRST read: the kind-paired clause
    // ENTRIES replace the masked-header token slice (the clause
    // selection mirrored verbatim — the interface representation fact
    // applies: an interface sibling's extends naming rides the
    // implements entries); the textual arm is the R3 fallback.
    PermitsAstIndex.TypeFacts facts = parsedFactsAt(file,
        sibling.start());
    if (facts != null) {
      // The recall pass's uniform-gate fix: every sibling facts arm
      // (namingOfEntries, indexOwnedPermitsOccurrence,
      // occurrenceHasSealedSuperinterface) enforces the plan-§4
      // error-attribution rule — a parse error INSIDE the header
      // window makes its clause reads malformed; this arm was the
      // one without it, adjudicating the D3-T2 gate over an
      // error-typed header. Null is the caller's fail-closed arm.
      if (facts.parseErrorsInHeader() > 0) {
        return null;
      }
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
    // The #368 item-4 FACTS-FIRST read: the clean-name clause entries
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
   * The #368 item-4 facts-first kind dispatch — the structural mirror
   * of the {@link #interfaceSiblingNaming}/{@link #classSiblingNaming}
   * pairing over the parsed clean-name entries (the kind strings are
   * already index-authoritative from item 2, with {@code @interface}
   * mapped to {@code "interface"}). The plan §4 error-attribution
   * rule, generalized to the sibling side (adversarial round 2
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
   * The #368 item-4 facts-first INTERFACE arm — the structural mirror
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
   * The #368 item-4 facts-first CLASS/RECORD/ENUM arm — the structural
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
   * The #368 item-4 facts-first spelling check — the structural mirror
   * of {@link #namesInClauseSpelling}: the entry's clean spelling
   * equals the simple, dotted, or (guarded) package-relative spelling.
   */
  private static boolean entriesName(
      List<PermitsAstIndex.SupertypeEntry> entries, String superSimpleName,
      String superDotted, String packageRelative) {
    for (PermitsAstIndex.SupertypeEntry entry : entries) {
      if (entry.extractable()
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
      if (entry.extractable() && entry.spelling().equals(spelling)) {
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
   * DECLARATION IDENTITY (CodeRabbit round 8 — each entry resolved in
   * the SUPERCLASS's scope: the top-level reading, the members of the
   * superclass itself, and the members of its enclosing declarations)
   * and the list rejects DUPLICATE entries by resolved identity
   * (round 11 — `permits Usage, demo.Usage` is "invalid permits
   * clause") — the ENTRY-level string/identity dedup, DISTINCT
   * from the round-7 D5-2 CANDIDATE-level uniqueness (two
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
    // (CodeRabbit round 2, the probes19-i3 receipt: `permits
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
      // CodeRabbit round 13: every entry must resolve to a DIRECT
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
   * round-10/12 receipt: the modifiers live before the class
   * keyword; headerAtDeclaration never sees them). Offset-preserving
   * on the structural source. The boundary set is the STRUCTURAL
   * delimiters ONLY (`}`, `{`, `;`) — the newline candidate was
   * DROPPED (CodeRabbit round 1 on #365): a legal modifier may span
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
   * The #368 item-3 facts-first seam: the parsed facts for the
   * declaration at {@code declarationStart} when the parse-only index
   * was made authoritative for the file; NULL otherwise — the R3
   * fallback signal (the textual path keeps serving those files:
   * unparseable units, implicit-class compact files, and
   * containment-guard fallbacks). Package-private for the
   * hierarchy predicate's own facts-first arms (the OCR round-3
   * fold — the parse-error gate and the annotation-kind read).
   */
  static PermitsAstIndex.TypeFacts parsedFactsAt(
      SourceMetadataScannerState.SourceFile file, int declarationStart) {
    return SourceMetadataScannerFileExtracts.of(file)
        .typeDeclarationAuthority().factsByStart().get(declarationStart);
  }

  /** True when the header declares a sealed type (the modifier). */
  static boolean superclassIsSealed(
      SourceMetadataScannerState.SourceFile file, int declarationStart) {
    // The #368 item-3 facts-first read: the sealed flag is STRUCTURAL
    // (javac's ModifiersTree — unicode-escaped spellings parse with the
    // flag, the spaced `non - sealed` form parses WITHOUT it), the
    // textual regex remains the R3 fallback for files the index does
    // not own.
    PermitsAstIndex.TypeFacts facts = parsedFactsAt(file,
        declarationStart);
    if (facts != null) {
      return facts.sealed();
    }
    // The #351 item-5 hyphen-aware boundary (the R351-F7b receipt): a
    // `-` before `sealed` blocks the match — the `sealed` inside
    // `non-sealed` never reads as the modifier (a NON-sealed
    // superclass is an ordinary superclass, not a sealed one). The
    // space-separated `non - sealed` shape stays token-locally
    // indistinguishable from a legal `sealed` — the registered #264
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
   * the {@code final} modifier (#351 item 10 / B1): a final CLASS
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
   * (round-3 finding 3): the walk-edge consult also sees
   * implements-ONLY first names (extendsClauseOf folds them into
   * present) — a final target there is javac-rejected source anyway
   * ("no interface expected here" / a final interface is illegal), so
   * the abstention is the safe direction.
   */
  static boolean superclassIsFinal(
      SourceMetadataScannerState.SourceFile file, int declarationStart) {
    // The #368 item-3 facts-first read: the final flag is STRUCTURAL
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
   * 6.7; the CodeRabbit round-13 receipt: both are barred from
   * extending a sealed class). #351 item 20 / B9: the declaration is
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
    // The #368 item-4 facts-first read: the parsed locallyEnclosed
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
   * The UNIQUE declaration rendering to the level (#351 item 20 /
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
   * modifier its KIND requires: classes accept final, sealed, or
   * non-sealed (JLS 8.1.6, the round-10 javac receipt: "sealed,
   * non-sealed or final modifiers expected"); interfaces require
   * sealed or non-sealed — `final` is javac-rejected for the
   * interface kind (JLS 9.1.1.4, the round-27 narrowing); record and
   * enum entries carry implicit final (the R351-3 receipts) and read
   * TRUE unconditionally. The
   * declaration's start is the kind KEYWORD — the modifiers live in
   * the bounded PREFIX before it (the round-10 debug receipt:
   * typeHeader yields "class Usage extends Base" with no "final");
   * the masked source is offset-preserving. #351 item 20 / B9: the
   * declaration is located by its UNIQUE render match — ambiguous or
   * missing reads FALSE (fail-closed: the rejecting value, never a
   * wrong first-match admission over a literal-$ collision).
   */
  private static boolean extendingDeclarationHasSealedModifier(
      SourceMetadataScannerState.SourceFile file, String level) {
    SourceMetadataScannerState.TypeInfo declaration =
        uniqueRenderDeclaration(file, level);
    if (declaration == null) {
      return false;
    }
    // The #368 item-3 facts-first read: the sealed-hierarchy modifier
    // is STRUCTURAL (sealed, non-sealed, or final flags from the
    // ModifiersTree — the spaced `non - sealed` form carries NONE of
    // them, closing the #264 token-local residual as a principled
    // fail-closed on javac-rejected source).
    // The round-27 kind matrix (5052243161 + the range-ensemble
    // completion): final is a sealed-hierarchy modifier for CLASSES
    // only — a direct SUBINTERFACE of a sealed interface requires
    // sealed or non-sealed (JLS 9.1.1.4; `final interface` is
    // javac-rejected — probed); RECORD and ENUM entries carry
    // implicit final (the R351-3 receipts; plain record/enum
    // subtypes need no modifier and explicit final is legal-redundant
    // on records, illegal-rejected on enums — probed) and mirror the
    // sibling permitsEntryCarriesRequiredModifier's per-kind matrix:
    // class → the modifier conjunct; interface → sealed/non-sealed;
    // record/enum → true. kind() spells @interface as "interface";
    // both carry the interface treatment (the sibling's mapping).
    String kind = declaration.kind();
    if (!"class".equals(kind) && !"interface".equals(kind)) {
      return true;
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
    // The #351 item-5 hyphen-aware boundary: a `-` before the
    // modifier blocks the inner-`sealed` match — `xnon-sealed` never
    // satisfies the gate (the whole-token `non-sealed` alternative
    // still matches its own spelling). The `non - sealed` shape is
    // the registered #264 token-local residual.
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
   * modifier specifically (the #351 item-5 gate's occurrence-side
   * probe, hyphen-aware: the whole token matches, the inner `sealed`
   * never does). #351 item 20 / B9: ambiguous or missing renders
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
    // The #368 item-3 facts-first read: the exact non-sealed token is
    // STRUCTURAL — the spaced `non - sealed` form parses WITHOUT the
    // flag (the #264 token-local residual's principled closure).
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
   * CodeRabbit rounds 13-15): a CLASS entry's header checks BOTH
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
   * round-2 rework of the boolean form, the probes19-i3 receipt): a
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
    int lastDelimiter = Math.max(
        resolved.declaredName().lastIndexOf('$'),
        resolved.declaredName().lastIndexOf('.'));
    String superSimpleName =
        resolved.declaredName().substring(lastDelimiter + 1);
    String superDotted = resolved.declaredName().replace('$', '.');
    // The D5-2 candidate discipline (CodeRabbit round 7,
    // #4994754622): a MATCHED candidate that fails validation
    // REJECTS the entry — never skipped in favor of a later match —
    // and a SECOND render-matching candidate rejects too (a
    // duplicate render is javac "duplicate class", the probes30
    // R351-R7-2 receipt). The top-level/member render pair (legal
    // javac — the enclosing member shadows the top-level, JLS
    // 6.4.1) is not scope-resolved: two matches fail CLOSED, the
    // receipted #264 member-shadow residual.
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
          return null;
        }
        String validated = permitsEntryValidatedIdentity(scanner, file,
            resolved, candidate, type, superSimpleName, superDotted,
            inProgress);
        if (validated == null) {
          return null;
        }
        identity = validated;
      }
    }
    return identity;
  }

  /**
   * One permits entry's candidate SPELLING match (the PMD-forced
   * extraction — behavior identical): the qualified two-form rule
   * (the round-4 probe matrix — the candidate's DOTTED FORM or that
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
    return render.equals(topLevelReading)
        || enclosingRenders.stream().anyMatch(
            enclosing -> render.equals(enclosing + "$" + entry));
  }

  /**
   * One MATCHED permits entry's VALIDATED identity (the PMD-forced
   * extraction — behavior identical): the kind-paired supertype
   * read, the modifier gate, the D3-T4 identity resolution, and the
   * D3-T3 accessibility gate; NULL rejects (fail-closed — the
   * round-7 D5-2 candidate discipline now lives in the caller's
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
    // The round-7 D5-3 spelling set: the package-relative form of
    // the dotted name in the CANDIDATE's package, and the declared
    // literal-`$` spelling itself.
    String superPackageRelative = dropPackagePrefix(superDotted,
        candidate.packageName());
    String declaredName = resolved.declaredName();
    // The #368 item-5 FACTS-FIRST read: the candidate's kind-paired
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
      // The OCR pass-9 fold: the matched token is computed ONCE —
      // entriesNameSpellings's validation is itself defined as
      // matchedEntrySpelling(...) != null over the same deterministic
      // inputs, so the second call could only return null the first
      // already rejected (the former null-fallback was dead code and,
      // were it reachable, would silently mask a spelling mismatch).
      String matchedToken = matchedEntrySpelling(entries,
          superSimpleName, superDotted, superPackageRelative,
          declaredName);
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
    // (registered on #264): a sealed declaration NESTED in the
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
   * The #368 item-5 kind-paired clause ENTRIES of one parsed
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
   * The #368 item-5 facts-first spelling gate — the structural mirror
   * of {@link #entrySupertypeNamesHeader}'s namesInClauseAny: any
   * extractable entry equals any spelling.
   */
  private static boolean entriesNameSpellings(
      List<PermitsAstIndex.SupertypeEntry> entries,
      String... spellings) {
    return matchedEntrySpelling(entries, spellings) != null;
  }

  /**
   * The #368 item-5 facts-first matched-token extract — the structural
   * mirror of {@link #entryMatchedClauseToken}: the entry spelling that
   * matched, or NULL (the callers' defensive simple-name fallback
   * preserved).
   */
  private static String matchedEntrySpelling(
      List<PermitsAstIndex.SupertypeEntry> entries,
      String... spellings) {
    for (PermitsAstIndex.SupertypeEntry entry : entries) {
      if (!entry.extractable()) {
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
   * (the round-7 D5-3 carry, #4994754626 — never a synthesized
   * simple name) resolves and the hit must BE the sealed
   * declaration. An UNQUALIFIED token keeps the
   * {@code fullUniverseTypeFile} consult at the CANDIDATE's level
   * (the walk entry's guard set) — the member-binding rejection of
   * `extends Base` is preserved (the probes30 R351-R7-3b receipt); a
   * QUALIFIED token (`extends demo.Base`, the R351-R7-3 receipt)
   * resolves through the two-form render walk
   * ({@link #qualifiedSupertypeIdentity}) — the dotted form or its
   * package-relative form, the literal `$` preserved — over the
   * walked universe; zero or ambiguous matches reject (fail-closed,
   * the r13-b precedent). The registered #264 T-4 qualified-spelling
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
   * The round-7 D5-3 qualified-token identity: the entry matcher's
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
   * <p>The OWNER-RULED conservative IN-FILE HEAD CHECK (CodeRabbit
   * round 3 on PR #381, option A): when the token's first segment
   * names a type declared in the candidate's OWN FILE, the JLS 6.5.2
   * lexical scope shadows the package — the PACKAGE-qualified match
   * must NOT fire (fail-closed abstain; the shadowed package
   * interpretation never resolves). The TYPE-QUALIFIED match is the
   * round-6 refinement below and survives the check. This closes
   * BOTH the annotated spelling (the PR's widening: the
   * parsed clean spelling strips the mid-qualification annotation)
   * and the pre-existing plain spelling for the in-file case. Full
   * JLS 6.5.2 scope resolution (imports, inherited shadowing,
   * cross-file heads) stays T-6 territory per the standing deferral
   * — the registered #264-family residual.
   *
   * <p>The ROUND-6 REFINEMENT (CodeRabbit r5021599090 — the regression
   * the round-3 check introduced): the TYPE-QUALIFIED interpretation
   * is VALID and must survive — when the token equals the matched
   * target's own PACKAGE-RELATIVE dotted form in the candidate's own
   * file, the head IS the matched target's enclosing declaration
   * (JLS 6.5.2 binds the head to the in-file type and the qualified
   * name to its member — exactly what javac resolves for
   * {@code extends Top.Base} inside {@code Top}) — SURVIVING WHEN the
   * head resolves, from the candidate's enclosing scope, to that
   * enclosure (the round-7 {@link #headResolvesToTargetEnclosure}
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
    // form — the round-6 allowance's carrier; with a unique match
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
          // The fresh-eyes MAJOR (round-6 sibling cell): in the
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
      // interpretation must not fire. The round-6 allowance: the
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
   * The round-7 scope-resolution refinement of the round-6 allowance:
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
   * the head must resolve to a same-file TOP-LEVEL declaration named
   * head that positionally encloses the match (the recall-run
   * fail-closed check — the former unconditional fall-through
   * admitted sibling-nested head lookalikes javac errors); for the
   * relative-form match in the same file, that top-level type IS the
   * target's outermost enclosing type. Cross-file matches decline
   * (the round-6 same-file conjunct). Full JLS 6.5.2/6.4.1 scope
   * resolution (imports, inherited shadowing, cross-file heads)
   * stays T-6 territory per the standing deferral — the registered
   * #264-family residual.
   */
  private static boolean headResolvesToTargetEnclosure(
      SourceMetadataScannerState.SourceFile candidateFile,
      SourceMetadataScannerState.TypeInfo candidateType,
      ResolvedType match, String token) {
    if (!samePhysicalFile(match.file(), candidateFile)) {
      // The round-6 same-file conjunct: the cross-file relative-form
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
    // The recall-run FAIL-CLOSED fix: the fall-through formerly
    // granted the allowance whenever no enclosing-level member named
    // as the head existed — without verifying that a TOP-LEVEL
    // declaration named head exists at all. A head-named type nested
    // only inside a SIBLING is NOT in scope at the candidate's
    // header (javac errors the CU), yet the old fall-through admitted
    // the permits entry — the fail-open direction. The allowance now
    // requires the top-level, non-locally-enclosed head that
    // POSITIONALLY ENCLOSES the match (the javadoc's own claim,
    // checked rather than asserted).
    for (SourceMetadataScannerState.TypeInfo top
        : SourceMetadataScanner.typeDeclarations(candidateFile)) {
      if (head.equals(top.name())
          && innermostEnclosingDeclaration(candidateFile, top) == null
          && top.start() < match.declarationStart()
          && match.declarationStart() < top.end()) {
        return true;
      }
    }
    return false;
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
    // The recall pass's scope fix: a locally-enclosed (method-body)
    // or anonymous-body-contained type named like the head is NOT in
    // lexical scope at a class header (JLS 6.4.1/6.5.2) — the same
    // filter the sibling guards (crossCuBinaryCollision,
    // qualifiedSupertypeIdentity) apply before consulting
    // typeDeclarations; a coincidental local name must not trigger
    // the fail-closed abstain over a shape javac binds to the
    // package-qualified interpretation.
    for (SourceMetadataScannerState.TypeInfo declared
        : SourceMetadataScanner.typeDeclarations(candidateFile)) {
      if (head.equals(declared.name())
          && !locallyEnclosedOrFact(candidateFile, declared)
          && SourceMetadataScannerTextLayer15.anonymousTypeContaining(
              candidateFile, declared.start()) == null) {
        return true;
      }
    }
    return false;
  }

  /**
   * The round-7 D5-3 matched-token extract: the clause token that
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
   * (#351 item 2 — JLS 9.1.1.2, the R351-2 receipt: "sealed or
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
    // The #368 item-3 facts-first read: the required modifier is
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
    // The hyphen-aware boundary (the #351 item-5 sibling sweep,
    // round-4 F6): a `-` before the modifier blocks the inner-`sealed`
    // match — `xnon-sealed` never satisfies a gate; the whole-token
    // `non-sealed` alternative still matches its own spelling. The
    // `non - sealed` shape is the registered #264 token-local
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
  static String commentStrippedPrefix(
      SourceMetadataScannerState.SourceFile file, int declarationStart) {
    return declarationPrefix(file, declarationStart);
  }

  /**
   * The release-25 COMPACT-UNIT gate (#351 item 16 / B5): a compact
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
   * The entry-resolution sources (round 15): the occurrence's own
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
   * in a KIND-COMPATIBLE pairing (the round-4 F4 gate, closing a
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
   * The #365 round-6 gate (the bot's #4994445953): a RECORD/ENUM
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
   * <p>The round-7 D5-3 spelling set (#4994754626): the clause token
   * may name the sealed declaration by its SIMPLE name, its DOTTED
   * form, its PACKAGE-RELATIVE form (`Top.Base` over a nested
   * member, the probes30 P4 receipt), or its DECLARED literal-`$`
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
   * (the round-7 D5-3 single source): an INTERFACE entry reads
   * `extends` over an interface superclass; a RECORD/ENUM entry
   * reads `implements` over an interface superclass (a superclass
   * `extends` is parse-illegal, the R351-3ctl receipts); a CLASS
   * entry reads `implements` over an interface superclass and
   * `extends` over a class one. Every other pairing is javac
   * error-typed (the round-4 F4 receipts) and returns NULL.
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
   * every legal class-implements read, the round-15 debug receipt).
   * The #351 item-4 cap: the EXTENDS slice ALSO ends at the top-level
   * `implements` keyword (`final class Other extends Base implements
   * Flag{}` — the extends slice would swallow "Base implements Flag"
   * as one comma-free token and miss `Base`, the R351-A4b
   * over-decline receipt). EXTENDS-ARM-ONLY (the round-1 finding-9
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
   * spellings (the round-7 D5-3 reader: the permits-entry header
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
   * entry (#351 item 14, the round-4 two-form rule) compares the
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
   * The cyclic guard's back-edge name reader (the CodeRabbit round-1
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
    int end = clauseEnd(superHeader, extendsIndex);
    if (end < 0 || end <= extendsIndex + "extends".length()) {
      return List.of();
    }
    return SourceMetadataScanner.typeNames(
        superHeader.substring(extendsIndex + "extends".length(), end));
  }

  /**
   * True when the resolved superclass's header extends the occurrence
   * level back (the DIRECT cyclic pair — CodeRabbit round 6 on #349;
   * javac: "cyclic inheritance", the r6-1 receipt): the occurrence
   * level's simple name is the last {@code $}-segment of its render,
   * and the pair must be same-file (a same-package namesake in
   * another file is a DIFFERENT declaration and never the cycle).
   *
   * <p>The #351 item-15 IDENTITY consult: only a back-edge name that
   * EQUALS the occurrence's simple name triggers resolution (the
   * mass-over-decline trap — every other name cannot be the
   * occurrence declaration and stays not-cyclic, R351-A8); a
   * matching name resolves through the same full-universe consult
   * (recursion-guarded — the walk entry's set, the round-4
   * threading recipe) at the SUPERCLASS's level, and the hit's
   * (file, declarationStart) compares against the occurrence
   * declaration's: a DIFFERENT declaration is javac-correctly
   * not-cyclic (the imported same-named back-edge, R351-A8); an
   * abstaining or unresolvable matching name fails CLOSED — the
   * identity is unestablishable, never a guessed not-cyclic
   * (R351-A8b); an unresolvable occurrence level likewise fails
   * closed. The back edge is checked across EVERY direct name
   * (round 11, the r11-8 receipt); since the round-13 R13-3 fold
    * (thread 5009206418, PLAN-321 §29.3/§29.5) QUALIFIED
    * back-edge spellings resolve through the tri-state identity
    * mapping — abstain cyclic (fail-closed), noneOf not-cyclic
    * (provably not the occurrence, the classpath shape), hit
    * cyclic iff same-file and declarationStart-identical.
   */
  /**
   * The qualified back-edge consult for ONE name (the REFACTOR-pass
   * extraction of the round-16/18/20 folds' inline block — behavior
   * identical): the canonical tri-state, the SUPERCLASS-level scoped
   * consult (5023540997), the binary-FOUND carve-out (5025386917),
   * the kind pairing, the retry-on-original-miss gate (5023541010),
   * and the scoped identity (5025386929). True = cyclic/retain;
   * false = this name is provably not a cycle (continue).
   */
  private static boolean qualifiedBackEdgeCyclic(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String level,
      ResolvedType resolved,
      String name,
      Set<String> inProgress) {
    if (name.indexOf('.') < 0) {
      return false;
    }
    TypeResolution backEdge = resolveDottedResolution(scanner, name);
    if (backEdge.abstain()) {
      return true;
    }
    // The round-20 fold (thread 5023540997): the SUPERCLASS's
    // scope — the back-edge names come from resolved's own
    // clause, resolved in ITS scope; the occurrence's type
    // parameters must not apply to them (`A<Outer> extends B`,
    // `B extends Outer.Face` — the Outer head must not match
    // A's type parameter).
    TypeResolution scopedBackEdge = fullUniverseTypeFile(scanner,
        file, resolved.declaredName(), name, inProgress);
    if (scopedBackEdge.abstain()) {
      // The round-20 fold (thread 5025386917): a FOUND binary
      // after a source miss in a healthy universe is provably
      // NOT the occurrence (a walked source) — not a cycle;
      // continue with no scoped target. UNREADABLE and the other
      // unestablishable states keep the abstention
      // (fail-closed). A MISSING classfile is noneOf (the
      // sibling control cell) and never reaches here.
      // The round-23 T4 fold (5025386917 reply 5028685617): the
      // carve-out is for a RESOLUTION-MISS abstention only — a
      // TYPE-PARAMETER traced abstention (the tp guard's
      // error-typed site) is NOT a miss, and the binary probe
      // says nothing about it: the abstention stands.
      if (scopedAbstentionTracesTypeParameter(file,
          resolved.declaredName(), name)
          || !binaryBackEdgeReadableFound(scanner, name)) {
        return true;
      }
    }
    ResolvedType scopedTarget = scopedBackEdge.resolved();
    ResolvedType kindTarget = scopedTarget != null
        ? scopedTarget
        : backEdge.resolved();
    if (kindTarget != null
        && !compatibleSuperclassKind(typeKind(resolved),
            typeKind(kindTarget))) {
      return true;
    }
    if (scopedTarget == null
        && backEdge.resolved() == null
        && !file.packageName().isBlank()) {
      // The round-20 fold (thread 5023541010): the retry runs ONLY
      // on an original scoped MISS — a single-type import
      // resolving the original keeps its target, and neither the
      // canonical nor the scoped package-relative consult can
      // abstain a resolved original.
      String packageSpelling =
          file.packageName() + "." + name;
      TypeResolution packageRelative =
          resolveDottedResolution(scanner, packageSpelling);
      if (packageRelative.abstain()
          && (scopedAbstentionTracesTypeParameter(file,
              resolved.declaredName(), packageSpelling)
              || !binaryBackEdgeReadableFound(scanner, packageSpelling))) {
        return true;
      }
      TypeResolution scopedRelative = fullUniverseTypeFile(scanner,
          file, resolved.declaredName(), packageSpelling,
          inProgress);
      if (scopedRelative.abstain()
          && (scopedAbstentionTracesTypeParameter(file,
              resolved.declaredName(), packageSpelling)
              || !binaryBackEdgeReadableFound(scanner,
                  packageSpelling))) {
        return true;
      }
      ResolvedType retryKindTarget = scopedRelative.resolved() != null
          ? scopedRelative.resolved()
          : packageRelative.resolved();
      if (retryKindTarget != null
          && !compatibleSuperclassKind(typeKind(resolved),
              typeKind(retryKindTarget))) {
        return true;
      }
      ResolvedType retryIdentity = scopedRelative.resolved() != null
          ? scopedRelative.resolved()
          : packageRelative.resolved();
      if (retryIdentity != null
          && samePhysicalFile(retryIdentity.file(), file)) {
        List<SourceMetadataScannerState.TypeInfo> occurrenceChain =
            declarationChain(scanner, file, level);
        if (occurrenceChain == null || occurrenceChain.isEmpty()) {
          return true;
        }
        if (retryIdentity.declarationStart()
            == occurrenceChain.get(0).start()) {
          return true;
        }
      }
      // The retry noneOf: the classpath-qualified back edge —
      // provably not the occurrence (a walked source); the
      // verdict is unchanged (the mass-over-decline trap
      // avoided).
      return false;
    }
    // The round-20 fold (thread 5025386929, the main identity):
    // the scoped target when it resolves; the canonical only on
    // a genuine scope miss.
    ResolvedType identityTarget = scopedTarget != null
        ? scopedTarget
        : backEdge.resolved();
    if (identityTarget == null
        || !samePhysicalFile(identityTarget.file(), file)) {
      return false;
    }
    List<SourceMetadataScannerState.TypeInfo> occurrenceChain =
        declarationChain(scanner, file, level);
    if (occurrenceChain == null || occurrenceChain.isEmpty()) {
      return true;
    }
    return identityTarget.declarationStart()
        == occurrenceChain.get(0).start();
  }

  /**
   * The round-23 T4 pre-guard (thread 5025386917 reply 5028685617):
   * whether an abstaining back-edge consult's abstention TRACES to
   * the TYPE-PARAMETER guard — the consult's HEAD spelling names
   * the level's own type-parameter clause (probed r23t4-1/2: javac
   * errors "cannot select from a type variable" on the qualified
   * form and "unexpected type" on the simple form, the CR-2
   * discipline the guard at the scoped consult receipts; the same
   * {@link #spellingNamesLevelTypeParameter} predicate the guard
   * uses). The binary-FOUND carve-out's contract is a
   * RESOLUTION-MISS abstention — a source miss followed by a
   * readable binary is provably not the occurrence; a
   * TYPE-PARAMETER abstention is an error-typed site the binary
   * probe says nothing about (the planted some/lib/Real.class
   * beside a {@code class B<some> extends some.lib.Real} never
   * un-errors the site), so the carve-out must not flip it and the
   * abstention stands (fail-closed). The predicate's
   * unestablishable-clause arm (a null clause set) retains
   * likewise — an unprovable clause set is never a provable miss.
   *
   * <p>Fix-shape receipt: the reason-carrying alternative (a
   * reason/cause field on {@code TypeResolution}) would touch all
   * 60 {@code abstainOf()} call sites — a mid-review contract
   * change per the PR-granularity doctrine — so it is receipted
   * as a follow-up issue candidate; this pre-guard narrows the
   * KNOWN hole (the tp guard) by mirroring its predicate at the
   * carve-out sites. RESIDUAL: other scoped abstention reasons
   * (enclosing-level tp interleaves beyond the level's own clause,
   * duplicates, unreadable probes) keep the carve-out's existing
   * binary-FOUND discipline.
   */
  // Package-private since round 24 (thread 5048582052): the A6
  // carve-out sites in WildcardBindingSuppliers share the predicate.
  static boolean scopedAbstentionTracesTypeParameter(
      SourceMetadataScannerState.SourceFile file,
      String level,
      String spelling) {
    int firstDot = spelling.indexOf('.');
    return spellingNamesLevelTypeParameter(file, level,
        firstDot < 0 ? spelling : spelling.substring(0, firstDot));
  }

  private static boolean cyclicPairWithOccurrence(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String level,
      ResolvedType resolved,
      Set<String> inProgress) {
    int lastDelimiter = Math.max(level.lastIndexOf('$'),
        level.lastIndexOf('.'));
    String occurrenceSimpleName =
        level.substring(lastDelimiter + 1);
    if (!samePhysicalFile(resolved.file(), file)) {
      return false;
    }
    // The CodeRabbit round-1 parsed back-edge read (PR #381, the
    // PMD-forced extraction into backEdgeNames — behavior identical):
    // the escaped back-edge spellings are real to javac but invisible
    // to the tokenized literal read (the RED receipt); NULL means the
    // malformed-header ABSTAIN (the guard's own
    // unestablishable-identity polarity).
    List<String> names = backEdgeNames(resolved);
    if (names == null) {
      return true;
    }
    // CodeRabbit round 11: the back edge is checked across EVERY
    // direct name — `interface Base extends Extra, Usage` is cyclic
    // for `interface Usage extends Base` (the r11-8 javac receipt:
    // "cyclic inheritance involving Usage"), the first-name-only
    // form missed it.
    // The CodeRabbit round-16 fold (thread 5009969273, PLAN-321
    // §32) + the #381 merge: the QUALIFIED-EDGE scan runs
    // UNCONDITIONALLY — hoisted BEFORE the simple-name containment
    // check — over the parse-based backEdgeNames list (the #381
    // item-3 migration owns the name extraction; T-6 owns the
    // qualified gates). A MIXED clause (a simple name matching an
    // UNRELATED import beside a qualified cyclic edge) must not
    // bypass the scan. The round-18 fold (thread 5020841265): the
    // kind gate consults the SCOPE-RESOLVED target — the canonical
    // lookup is spelling-package-unfiltered and can bind an
    // unrelated same-named source while the occurrence file's
    // IMPORT binds the true target; an in-scope ABSTAIN retains
    // (fail-closed); a scope MISS falls back to the canonical
    // target (the classpath shape). The R17-5/A2 reject semantics
    // (return true). The R15-2 package-relative retry carries the
    // same discipline.
    for (String name : names) {
      if (qualifiedBackEdgeCyclic(scanner, file, level, resolved,
          name, inProgress)) {
        return true;
      }
    }
    if (!names.contains(occurrenceSimpleName)) {
      // The name-matched pre-check: no back-edge name equals the
      // occurrence's simple name and no qualified edge resolved
      // cyclic ⇒ no resolution, not-cyclic.
      return false;
    }
    List<SourceMetadataScannerState.TypeInfo> occurrenceChain =
        declarationChain(scanner, file, level);
    if (occurrenceChain == null || occurrenceChain.isEmpty()) {
      // The occurrence declaration cannot be located — the identity
      // is unestablishable; fail closed (the pre-fix answer).
      return true;
    }
    int occurrenceStart = occurrenceChain.get(0).start();
    // The fresh-eyes round's finding 2: the kind gate must validate
    // EVERY resolved name on the back-edge clause, not only the
    // occurrence-named one — `interface Base extends Usage, ClassX`
    // is javac "interface expected here" even though the
    // occurrence-named Usage resolves kind-compatibly elsewhere; a
    // kind-incompatible RESOLVED tail name rejects the whole edge.
    // The round-7 #4994754629 gate: the tail resolves through the
    // IMPLEMENTS-CONTEXT consult (the kind gate skipped there) and
    // the kind is checked HERE — a SAME-CU class tail would
    // otherwise abstain at the rung's kind guard, read as the
    // classpath shape, and be skipped (the probes30 P8 receipt).
    // Unresolvable tail names (the classpath shape) stay unchecked
    // — the registered #264 residual.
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
   * True when any walked source file's PACKAGE equals the imported
   * package or is a SUBPACKAGE of it (the E2 arm-2 continue-guard):
   * the import names a REAL source package (or its ancestor,
   * `a.b` in q4-multi) — the genuine-miss classpath shape.
   */
  private static boolean namesSourcePackage(
      SourceMetadataScanner scanner, String importedPackage) {
    for (SourceMetadataScannerState.SourceFile walked
        : walkedSources(scanner)) {
      String walkedPackage = walked.packageName();
      if (walkedPackage.equals(importedPackage)
          || walkedPackage.startsWith(importedPackage + ".")) {
        return true;
      }
    }
    return false;
  }

  /**
   * True when any walked source file's PACKAGE equals the imported
   * package's FIRST SEGMENT or declares a subpackage of it (the E2
   * arm-2 abstain-guard): the first segment names a real source
   * package, so a full spelling that resolves NOWHERE (checked
   * AFTER the continue-guard fails) is javac-error-typed ("package
   * X does not exist") — never the classpath artifact.
   */
  private static boolean firstSegmentNamesSourcePackage(
      SourceMetadataScanner scanner, String importedPackage) {
    int firstDot = importedPackage.indexOf('.');
    String firstSegment = firstDot < 0 ? importedPackage
        : importedPackage.substring(0, firstDot);
    if (firstSegment.isEmpty()) {
      return false;
    }
    for (SourceMetadataScannerState.SourceFile walked
        : walkedSources(scanner)) {
      String walkedPackage = walked.packageName();
      // The recall-run dead-disjunct removal: the third test
      // (firstSegment.startsWith(walkedPackage + ".")) was
      // unreachable — firstSegment contains no dot, the required
      // prefix always ends in one; the first two disjuncts carry
      // the full semantics.
      if (walkedPackage.equals(firstSegment)
          || walkedPackage.startsWith(firstSegment + ".")) {
        return true;
      }
    }
    return false;
  }

  /**
   * The E2 fold's inherited-head spelling (thread 4995385584): the
   * superclass-qualified spelling for a head that the prefix INHERITS
   * — single level (the family's residual scope): the prefix's own
   * extends target resolves, and a member type of the head's name
   * declared on it yields the superclass-declared-name + "." + head
   * spelling. NULL when the prefix has no resolvable superclass, the
   * superclass is unresolvable (the inconclusive shape — the caller
   * treats it per the supplier discipline), or the head is not
   * declared there.
   */
  /** The inherited-head consult's INCONCLUSIVE sentinel (the
   * unresolvable-superclass and duplicate-member shapes — javac
   * error-types the CU; distinct from null, the clean miss). */
  private static final String INCONCLUSIVE =
      "inherited-head-inconclusive";

  private static String inheritedHeadSpelling(
      SourceMetadataScanner scanner,
      ResolvedType prefixType,
      String head,
      Set<String> inProgress) {
    String superName = WildcardBindingSuppliers
        .singleExtendsName(prefixType);
    if (superName == null) {
      return null;
    }
    TypeResolution superResolution = fullUniverseTypeFile(scanner,
        prefixType.file(), prefixType.declaredName(),
        superName, inProgress);
    // The recall-8 inconclusive rule (the bot's E2 arm-2 twin): an
    // UNRESOLVABLE or abstaining superclass makes the CU
    // javac-error-typed ("cannot find symbol") — never a clean miss
    // that falls through to the package reading; the caller ABSTAINS.
    if (superResolution.abstain() || superResolution.resolved() == null) {
      return INCONCLUSIVE;
    }
    ResolvedType superclass = superResolution.resolved();
    // The direct-member consult (the Suppliers helper — the same
    // machinery the kind gate's direct-member arm uses).
    List<SourceMetadataScannerState.TypeInfo> members =
        WildcardBindingSuppliers.memberTypesOfName(
            superclass.file(), superclass.declaredName(),
            superclass.declarationStart(), head);
    if (members.size() == 1) {
      // The recall-10 dotted-spelling fix (the OCR's MEDIUM):
      // declaredName() is the $-joined render ("p.Outer$Parent" for a
      // nested superclass) while resolveDottedResolution parses
      // DOTTED spellings (the typeContainingJoins discipline — a
      // literal $ is not a nesting join); the mixed spelling failed
      // to resolve and silently degraded the inherited-head path to
      // the supplier abstention for the nested-superclass shape.
      // The member's OWN dotted form (via its enclosing type) is the
      // resolvable spelling.
      SourceMetadataScannerState.TypeInfo member = members.get(0);
      String memberDotted = dottedFormOf(superclass.file(), member);
      int lastDot = memberDotted.lastIndexOf('.');
      // The exit-run dead-code receipt: lastDot <= 0 is unreachable —
      // dottedFormOf always renders the member's ENCLOSING chain, so
      // a member of a superclass always carries at least the package
      // delimiter; the ternary's false arm is removed.
      if (lastDot <= 0) {
        return superclass.declaredName() + "." + head;
      }
      return memberDotted.substring(0, lastDot) + "." + head;
    }
    // The recall-8 duplicate-member rule: javac REJECTS a superclass
    // declaring two members of the same name — the inconclusive shape,
    // never a clean miss.
    if (members.size() > 1) {
      return INCONCLUSIVE;
    }
    return null;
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
      // The D3-T8 kind gate (the probes25-t8a receipt): the back
      // edge sits on the SUPERCLASS's header — an incompatible
      // pairing between typeKind(resolved) (the declaration whose
      // extends clause fires the javac error) and typeKind(hit) is
      // error-typed ("interface expected here") and rejects even
      // though the identity differs; the kind-compatible control
      // (probes25-t8b) keeps the javac-correct continue.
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
   * The CROSS-CU binary-name collision (CodeRabbit rounds 6+8 on
   * #349): a same-package declaration in ANOTHER file rendering to
   * the match FQN ("duplicate class", the r6-2 receipt) — never
   * legal, always abstains. The round-8 perf shape: other packages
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
   * error-typed (CodeRabbit round 5 on #349).
   */
  static boolean compatibleSuperclassKind(
      String occurrenceKind, String matchKind) {
    return occurrenceKind.equals(matchKind)
        && ("class".equals(occurrenceKind)
            || "interface".equals(occurrenceKind));
  }

  /**
   * True when a BLOCK-LOCAL class of the spelling is IN SCOPE at the
   * occurrence over a SIZE-ONE declaration chain (#351 item 19 /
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
   * (#346): every own-file shape the rung answers never reaches
   * here, and the exclusion keeps the two consults disjoint.
   *
   * <p>NULL-CHAIN RECEIPT (the implementation round's HIGH-2 sweep,
   * verification note): the chain dereference in the kind gate below
   * is safe by CONSULT ORDER — the lexical rung abstains a null
   * (ambiguous) chain before this resolution runs; a consult
   * reordering must re-establish that or add the null check.
   */
  /**
   * The round-5 F-cr5-1 discriminator (PLAN-321 §21.1, the
   * plan-review amendment 1): whether an (a) head HIT was minted
   * by the same-package-unique rung — a count-based mint whose
   * uniqueness the health gate must be able to trust. IDENTITY,
   * never EXISTENCE: the hit must EQUAL a
   * {@code samePackageTopLevelDeclarations} match (the rung
   * builds its {@code ResolvedType} from that match — the
   * own-file exclusion is the enumeration's own), so a
   * same-CU/lexical/import mint pointing past an unrelated
   * same-package namesake never trips the gate. The import
   * provenances are excluded EXPLICITLY: a single-type import of
   * the head (JLS 6.4.1 — the ladder returns at the import rung
   * BEFORE the same-package rung) and a resolved single-static
   * type import likewise prove the mint import-based (the GROUP D
   * definite-exit contract, the bot's own preserve list).
   */
  private static boolean samePackageUniqueHeadMint(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String head, ResolvedType hit, Set<String> inProgress) {
    boolean identityMatch = false;
    for (DeclarationMatch match
        : samePackageTopLevelDeclarations(scanner, file, head)) {
      // The round-15 OCR fold (#8): the real-path identity
      // discipline — samePhysicalFile, never a raw Path.equals
      // (an aliased/symlinked root walk would miss the match in
      // the fail-open direction).
      if (samePhysicalFile(match.file(), hit.file())
          && match.declarationStart() == hit.declarationStart()) {
        identityMatch = true;
        break;
      }
    }
    if (!identityMatch) {
      return false;
    }
    if (!WildcardBindingResolution.singleTypeImportFqns(
            file, head).isEmpty()) {
      return false;
    }
    return singleStaticTypeImportResolution(
        scanner, file, head, inProgress).resolved() == null;
  }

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
    // The KIND gate (the CodeRabbit round-5 sibling sweep): the same
    // class/interface pairing rule as the same-CU rung — skipped in
    // the D3 implements-context variant (an implements clause
    // legally binds the class↔interface pairing); an unresolvable
    // occurrence level still abstains. The FINAL gate (#351 item 10)
    // shares the skip.
    List<SourceMetadataScannerState.TypeInfo> occurrenceChain =
        declarationChain(scanner, file, level);
    if (occurrenceChain.isEmpty()
        || (!implementsContext
            && (!compatibleSuperclassKind(occurrenceChain.get(0).kind(),
                    typeKind(matches.get(0)))
                // The #351 item-10 final gate (B1), sharing the kind
                // gate's implements-context skip.
                || superclassIsFinal(matches.get(0).file(),
                    matches.get(0).declarationStart())))) {
      return TypeResolution.abstainOf();
    }
    return TypeResolution.hitOf(matches.get(0));
  }

  /** The declared kind of one resolved type's declaration. */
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
    TypeResolution resolution = resolveDottedResolution(scanner, dotted);
    return resolution.abstain() || resolution.resolved() == null
        ? null : resolution.resolved();
  }

  /**
   * The COUNT-EXPOSING tri-state twin of {@link #resolveDotted}
   * (T-6, #321 — the round-2 N1 fold): the conflating {@code null}
   * for BOTH duplicates and misses erased the R19-1 ordering
   * (duplicates must abstain BEFORE any binary consult, never read
   * as a package miss). Duplicates ⇒ the TERMINAL abstention; one
   * match ⇒ the hit; none ⇒ the provable miss ({@code noneOf()}).
   * The round-6 R6-3 fold (PLAN-321 §22.3): duplicates include
   * the TYPE-BEARING PROPER PREFIXES — a duplicate declaration of
   * any prefix (two sources declaring {@code p.Outer}) makes the
   * site javac-error-typed ("duplicate class", the probed ground
   * truth) for every leaf outcome, so the prefix's own
   * abstention PROPAGATES before the leaf is accepted (one
   * recursive consult at n-1 covers every shorter prefix).
   */
  static TypeResolution resolveDottedResolution(
      SourceMetadataScanner scanner, String dotted) {
    // The CodeRabbit round-6 R6-3 fold (thread 4996439511,
    // PLAN-321 §22.3): the TYPE-BEARING PROPER-PREFIX consult —
    // a duplicate declaration of any prefix (two sources
    // declaring p.Outer) makes the site javac-error-typed
    // ("duplicate class", the probed ground truth) for EVERY
    // leaf outcome: a leaf HIT would be a fabricated binding,
    // and a noneOf miss a fabricated PROVEN absence (the M2
    // callers trust it). The round-7 R7-3 fold (thread
    // 5001444528, PLAN-321 §23.3) made the consult ITERATIVE:
    // every proper prefix, shortest to longest, through the
    // non-recursive single-level helper — the SAME abstention
    // set as the round-6 recursion (which checked exactly these
    // prefixes, transitively) with ZERO added stack frames (the
    // SourceMetadataScannerState:95 overflow precedent). The
    // full-spelling duplicate check is unchanged; the on-demand
    // arms' own code is untouched.
    int lastDot = dotted.lastIndexOf('.');
    if (lastDot > 0) {
      for (int split = dotted.indexOf('.');
          split > 0;
          split = dotted.indexOf('.', split + 1)) {
        if (dottedSingleLevelResolution(
            scanner, dotted.substring(0, split)).abstain()) {
          return TypeResolution.abstainOf();
        }
      }
    }
    return dottedSingleLevelResolution(scanner, dotted);
  }

  /**
   * The round-7 R7-2 helper (PLAN-321 §23.2, the SCOPED design):
   * whether any PROPER PREFIX of the dotted spelling resolves as
   * a declared SOURCE type — the (c) package reading's miss
   * gate. BINARY-only prefixes stay with the binary split-point
   * probes (their members are unenumerable — the probes abstain
   * on the prefix's own classfile).
   */
  private static boolean dottedTypePrefixResolves(
      SourceMetadataScanner scanner, String dotted) {
    for (int split = dotted.indexOf('.');
        split > 0;
        split = dotted.indexOf('.', split + 1)) {
      if (dottedSingleLevelResolution(
          scanner, dotted.substring(0, split)).resolved() != null) {
        return true;
      }
    }
    return false;
  }

  /**
   * The single-level dotted resolution (the round-7 R7-3
   * extraction, PLAN-321 §23.3): one walked-sources scan with
   * the locally-enclosed filter — the duplicate/unique/miss
   * tri-state for ONE dotted spelling, no prefix recursion (the
   * public {@link #resolveDottedResolution} owns the prefix
   * iteration).
   */
  private static TypeResolution dottedSingleLevelResolution(
      SourceMetadataScanner scanner, String dotted) {
    List<ResolvedType> matches = new ArrayList<>();
    for (SourceMetadataScannerState.SourceFile walked
        : walkedSources(scanner)) {
      if (isCompactUnit(scanner, walked)) {
        // The #351 item-16 exclusion: a compact unit's members have
        // no canonical name a dotted import could spell (JEP 512) —
        // package-UNFILTERED here (this scan ignores packages).
        continue;
      }
      for (SourceMetadataScannerState.TypeInfo type
          : SourceMetadataScanner.typeDeclarations(walked)) {
        // The CodeRabbit round on #343: a method-local class (and any
        // member nested inside one) renders the same dotted form as a
        // REAL declaration of that name (the containment chain joins
        // them identically) but has no canonical name — JLS 6.7 — so
        // no dotted import can ever name it; counting it would
        // double-match a legal import into a spurious abstention.
        // The #368 item-6 M1 sweep: the parsed locallyEnclosed fact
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
    if (matches.size() > 1) {
      return TypeResolution.abstainOf();
    }
    return matches.size() == 1
        ? TypeResolution.hitOf(matches.get(0)) : TypeResolution.noneOf();
  }

  /**
   * The #368 item-5 facts-first local gate: the parsed locallyEnclosed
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
    // The #368 item-5 facts-first read: the parsed DOTTED name (the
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
   * True when an accessible member type of the name is declared
   * DIRECTLY on the resolved superclass and inherited into the
   * occurrence's package — the accessibility consult REUSES
   * {@code InheritedSuperclassResolution.isInheritedIntoPackage}
   * (WIDENED private → package-private for this reuse:
   * visibility-only, behavior identical, the legacy lane
   * byte-identical; the helper inherits its #301 lane-tested status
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
      // The DIRECT-MEMBERSHIP requirement (CodeRabbit round 2 on
      // #349): a LOCAL class's member can render string-equal to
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
   * identity — the CodeRabbit round-2 sibling sweep on #349).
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
   * match from a sibling local class (CodeRabbit round 2 on #349:
   * a local class's {@code $}-ordinal render can string-equal a
   * literal-{@code $} top-level name; the local's members are not
   * the top-level type's members).
   */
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

  private WildcardBindingUniverse() {}
}
