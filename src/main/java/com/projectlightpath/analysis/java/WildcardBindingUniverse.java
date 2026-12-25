package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Issue #317/#318 — #264's T-2/T-3 tiers: rung-5 same-package binary
 * shadow consult and rung-3 cross-file source namesake adjudication over
 * the DECLARED universe (tri-state machinery: {@link WildcardBinaryLookup}).
 * Contracts: single-pass verdict — FOUND ⇒ SHADOWED, UNREADABLE ⇒
 * UNPROVABLE (never PROVEN over unreadable), all ABSENT continues the
 * ladder; health-gate reasons are FACT-LEVEL, never scan-global (#62
 * blast radius); a positive rung-5 hit never degrades. The #264
 * token-local residual register and ladder history: PLAN-321.
 */
final class WildcardBindingUniverse {

  /**
   * Rung 3 (#318): cross-file same-package SOURCE namesake adjudication
   * over the declared universe. Returns SHADOWED (unique NON-canonical
   * namesake on a healthy walk — JLS 6.4.1 same-package beats on-demand
   * import), UNPROVABLE (duplicates — counted FIRST over ALL namesakes,
   * R11-2; or M-2 health degrade), or NULL to continue up the ladder (no
   * namesake, or the unique namesake IS the canonical — P16). Rungs and
   * round history: PLAN-321.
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
      // P16: the canonical's own declaration is not a shadow; the
      // compare is VERBATIM — a $-joined name never equals a dotted
      // canonical (CodeRabbit r1, PR #337).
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
   * Same-package TOP-LEVEL declarations of {@code simpleName} across the
   * declared universe, EXCLUDING the occurrence's own file (real-path
   * identity), nested declarations, method-local classes (round-14
   * receipt), and implicit-class members (round-16 receipt). One shared
   * scan (CPD-forced extraction).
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
   * declared entry holds the same-package classfile (relative path from
   * the OCCURRENCE'S OWN package, R10-3); UNPROVABLE with
   * {@code unreadable_binary_lookup:<relative>} appended once per pass
   * when any lookup FAILED; NULL when every lookup is ABSENT (ladder
   * continues). P16 binary arm: a FOUND entry that IS the canonical's
   * own classfile is treated as ABSENT and the pass CONTINUES (a hit
   * never suppresses a later entry's unreadable reason — CodeRabbit r1,
   * PR #334). A non-canonical FOUND mints no marker (GROUP D).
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
   * Relative classfile spelling for one occurrence site: the site's
   * package with dots as slashes (a literal {@code $} is preserved
   * verbatim; a BLANK package yields the bare {@code Name.class}).
   * Arithmetic probed: PLAN-317 §4 / cell 15.
   */
  private static String relativeClassfilePath(
      SourceMetadataScannerState.SourceFile file, String simpleName) {
    return (file.packageName().isBlank()
        ? "" : file.packageName().replace('.', '/') + "/")
        + simpleName + ".class";
  }

  /**
   * The health-gate REASONS for the universe (CR-…954, fact-level):
   * missing declared roots, unparsed declared files, unreadable
   * declared binary inputs — EMPTY when healthy. Binary reasons are
   * collected INDEPENDENTLY per input; every input is probed with NO
   * exists()-precondition (fresh-eyes r1 MAJOR 2: the enumerability
   * probe alone catches existing-unreadable and UNDETERMINABLE
   * inputs — the gate must never claim a universe it cannot see).
   * The {@code <path>} spelling is the input's absolute normalized
   * toString. The rung-5 lookup failure is NOT collected here (it
   * rides the per-adjudication reason slot, T-1). MEMOIZED per
   * scanner (fresh-eyes r1 MINOR 4 — the per-adjudication ZipFile
   * opens were the doubled scan-time hazard).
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
   * True when the declared universe can prove absence: no missing
   * declared root, no unparsed declared file, every EXISTING declared
   * binary input enumerable (absent ⇒ declared-absent, §1a;
   * UNDETERMINABLE fails the gate — fresh-eyes r1 MAJOR 2). Consulted
   * by rung 3's SHADOWED degrade (#318), rung 8's PROVEN baseline
   * (T-6, #321), and the QUALIFIED (a) head's same-package-unique mint
   * (F-cr5-1, PLAN-321 §21.1); import-based definites and POSITIVE
   * rung-5 hits never consult it (GROUP D).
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
   * DECLARATION-CONTAINMENT chain of one owner string, innermost first
   * (GROUP F): the matching TypeInfo, then each enclosing declaration by
   * range containment. NULL when the owner matches MULTIPLE declarations
   * (ambiguous — callers abstain; never a {@code $}-name split). EMPTY
   * when no declaration matches (anonymous-owner window closed upstream
   * #363 B6; other empty-chain owners are the #264 residual).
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
   * One level's inherited-member verdict — the per-level consult inside
   * {@link WildcardBindingResolution}'s interleaved owner-chain walk
   * (#347; PLAN-347 §2.1/§2.3): SHADOWED on a proven direct member of
   * the level's single-level superclass (checked FIRST — definite beats
   * abstention); UNPROVABLE when the inherited set beyond the first
   * extends name is unenumerable (multi-name clause, implements clause,
   * unresolvable/abstaining superclass, R10-8 no-name clause, or a
   * resolvable clause with no declared member of the name); NULL when
   * the enumerable set is shadow-free. No extends clause is clear unless
   * an implements clause is present (the AGENTS residual).
   */
  static WildcardBindingResolution.Verdict levelInheritedVerdict(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String level,
      String simpleName) {
    // #351 item-20/B9 POSITIONAL header read: typeHeader picks the FIRST
    // declaration rendering to the level; ambiguous or missing ⇒ ABSTAIN,
    // fail-closed. maskStringLiterals is preserved; the comment-stripping
    // divergence from D3-T8 is receipted on #264.
    List<SourceMetadataScannerState.TypeInfo> chain =
        declarationChain(scanner, file, level);
    if (chain == null || chain.isEmpty()) {
      return WildcardBindingResolution.Verdict.UNPROVABLE;
    }
    // Shared extends-clause prologue (PMD-forced extraction). #368 item-5
    // FACTS-FIRST read: parsed clause entries replace the token slice;
    // the textual arm is the R3 fallback.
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
    // #351 item-15: the walk entry owns the recursion guard set —
    // re-entrant edges fail closed.
    return firstNameVerdict(scanner, file, level, clause.names(),
        clause.implementsClause(), simpleName, new HashSet<>());
  }

  /**
   * First-name arm: resolved declaration identity flows through (P4 —
   * the lexical decoy is never consulted); member hit ⇒ SHADOWED;
   * multi-name clause or implements flag ⇒ UNPROVABLE. R7-12: a DECLARED
   * direct member on the superclass resolves the name (JLS 8.5 hiding is
   * access-independent, P12 javap receipt) and waives the deeper-hierarchy
   * abstention.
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
    // CYCLIC-PAIR guard (CodeRabbit r6 #349): checked BEFORE the member
    // hit — direct pairs only; deeper cycles are the registered residual.
    if (cyclicPairWithOccurrence(scanner, file, level, resolved,
        inProgress)) {
      return WildcardBindingResolution.Verdict.UNPROVABLE;
    }
    // KIND/SEALED-PERMITS/NON-SEALED gates at the walk edge (PMD-forced
    // extraction; the walk entry's guard set threads the whole family).
    if (!edgeKindPermitsAdmit(scanner, file, level, resolved,
        inProgress)) {
      return WildcardBindingResolution.Verdict.UNPROVABLE;
    }
    // DUPLICATE-member count (CodeRabbit r10 #349): duplicate direct
    // members abstain (R11-2) before the first-match hit.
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
   * The deeper-hierarchy abstention's clause reader (PMD-forced
   * extraction): the superclass's further-hierarchy presence. Parsed
   * clause presence first — an ESCAPED keyword ({@code \u0065xtends},
   * JLS 3.3) is real to javac but invisible to the literal read (the
   * pre-fix clear was a false DEFINITE); a malformed header abstains
   * (fail-closed). Textual keyword read is the R3 fallback.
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
   * The extends-clause slice END (R7-15/R10-8/P17): the first TOP-LEVEL
   * {@code implements} or POSITIONAL {@code permits}, whichever comes
   * first — depth-aware (an annotation-argument keyword cannot end it,
   * round-9 {@code @Mark(permits = 1)}; {@code permits.Base} is a
   * PACKAGE reference — a real clause is identifier-bounded on both
   * sides, never followed by {@code .}). Package-private for the kind
   * gate's hierarchy consult (T-5, #320).
   */
  static int clauseEnd(String header, int extendsIndex) {
    int implementsIndex = topLevelKeywordIndex(header, "implements", 0);
    int permitsIndex = positionalPermitsIndex(header, extendsIndex);
    if (implementsIndex >= 0 && implementsIndex <= extendsIndex) {
      // Malformed order (`implements` before `extends`): the slice is
      // UNPARSEABLE, never a negative-width substring (fresh-eyes crash probe).
      return -1;
    }
    int end;
    if (implementsIndex >= 0
        && (permitsIndex < 0 || implementsIndex < permitsIndex)) {
      end = implementsIndex;
    } else {
      end = permitsIndex >= 0 ? permitsIndex : header.length();
    }
    // The body-opening brace caps the slice (the DBG4 probe: a broken
    // typeHeader window would yield `Base {` as one token) at top-level
    // depths only.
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
   * PAREN-SHIELDED top-level keyword index (fresh-eyes MAJOR fix): the
   * shared helper tracks angle depth WITHOUT a paren shield, so a legal
   * bound annotation ({@code class Usage<@Mark(value = 1 < 2) T> extends
   * Base}) poisons the depth and mints a false "no hierarchy" clear.
   * This variant reuses the {@link HeaderDepths} discipline and requires
   * identifier boundaries at both ends; the shared helper and its legacy
   * callers are UNTOUCHED (#283 byte-identity pins).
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
   * The POSITIONAL {@code permits} index (R10-8): a real clause keyword
   * is preceded by an identifier BOUNDARY and tested at EVERY top-level
   * occurrence (R11-5 — the first may be the package name, the second
   * the real clause), depth-aware through the paren/angle state.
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
   * The TYPE-NAME slices of a stripped header (CodeRabbit r2
   * implements-slice exemption, PMD-forced extraction): a
   * {@code permits.X} INSIDE the extends slice or the implements slice
   * is a package-qualified TYPE NAME, never our clause keyword
   * (probes19-i1). Malformed-order headers collapse the extends slice
   * to the keyword span; a header without the keyword yields -1
   * (fail-closed).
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
   * True when a header offset sits inside a type-name slice AND reads as
   * a TYPE NAME: only when the token's post-whitespace follower is a
   * {@code .} (CodeRabbit r3 discriminator — any other follower is the
   * CLAUSE KEYWORD position and is never skipped; probes20). D3-T5 ENTRY
   * slice: a {@code permits.X} strictly AFTER the real clause keyword is
   * a QUALIFIED ENTRY NAME (probes24-t5); the slice exists ONLY when
   * {@code realPermitsIndex >= 0} (cell 31 arm 4 / probes24-t5b).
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
   * top-level {@code permits} over the COMMENT-STRIPPED, literal-masked
   * header, positioned OUTSIDE the type-name slices, whose follower is
   * neither an identifier start (a real clause) nor the one-identifier
   * {@code permitsBase} form. javac rejects it ("<identifier> expected",
   * R351-6) — the gate never routes such a header to the inferred-permits
   * branch, sealed or non-sealed (R351-F6). Bare header end is the R10-8
   * empty-slice discipline (malformed, never a fabricated clear).
   */
  private static int malformedPermitsIndex(String strippedHeader,
      int from) {
    // fresh-eyes HIGH-4: inside the type-name slices a `permits.X` is a
    // package-qualified TYPE NAME (skipped); OUTSIDE, a boundary-clean
    // `permits` with a `.` follower is the malformed clause keyword
    // (R351-A6). Malformed-order headers abstain at the walk's own guard.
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
   * True when the follower of one boundary-clean {@code permits} makes
   * the explicit clause MALFORMED: after whitespace, neither an
   * identifier start (a real clause) nor the one-identifier
   * {@code permitsBase} form — any other follower is javac's
   * "<identifier> expected" (R351-6); the bare-end form is R10-8
   * (never a fabricated "no clause" clear).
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
   * Resolves one extends-clause spelling over the full universe, JLS
   * 6.4.1 precedence (ladder detail and receipts: PLAN-321 §2.2). SIMPLE
   * spelling: enclosing-chain lexical scope FIRST (an in-scope hit wins;
   * an unestablishable scope ABSTAINS — never falls back to a package or
   * import reading; the level's own body members are NOT in scope at its
   * own extends clause, P6); then single-static TYPE import (T-5 #320:
   * unknown kind or malformed static import ABSTAINS), same-CU rung
   * (#346), single-type import, same-package resolution. QUALIFIED
   * spelling: the T-6 head qualification (#321) — head as a type in
   * scope, on-demand candidates with the accessibility gate, then the
   * package reading; the tail walks DIRECT member types positionally;
   * the {@code $}-form is STRUCTURAL (P18); any abstention TERMINATES
   * (M2 propagation rule). The in-progress guard set turns a revisit
   * into the ABSTENTION.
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
   * IMPLEMENTS-CONTEXT variant (D3-T1/T4): the kind gate is
   * EXTENDS-specific (a class occurrence resolving an INTERFACE abstains)
   * but is legal in an implements clause — those consults pass
   * {@code implementsContext=true} to skip ONLY that gate; every other
   * guard runs unchanged.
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
    // CR-1 (CodeRabbit PR #348, PLAN-347 §8): a spelling naming the
    // level's own type parameter error-types the site — ABSTAIN, never
    // a fabricated binding over an imported/same-package class.
    if (spellingNamesLevelTypeParameter(file, level, spelling)) {
      return TypeResolution.abstainOf();
    }
    TypeResolution lexical =
        lexicalScopeType(scanner, file, level, spelling, inProgress);
    if (lexical.abstain() || lexical.resolved() != null) {
      return lexical;
    }
    // T-5 (#320): single-static TYPE import ranks with single-type
    // imports (JLS 6.4.1, P-k5); a FIELD/names-nothing import never
    // displaces a type (P-k12); UNKNOWN kind or malformed static import
    // ABSTAINS (P2c-4, R18-5).
    TypeResolution staticImport =
        singleStaticTypeImportResolution(scanner, file, spelling,
            inProgress);
    if (staticImport.abstain() || staticImport.resolved() != null) {
      return staticImport;
    }
    // SAME-CU rung (#346): own top-level declarations resolve ABOVE the
    // single-type imports (JLS 6.4.1); co-presence guards keep the
    // error-typed shapes fail-closed.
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
   * The QUALIFIED-spelling resolution (T-6, #321; full ladder and
   * receipts: PLAN-321 §2.2). JLS 6.5.2 with the M2 PROPAGATION RULE as
   * the invariant: only a provable miss proceeds; any abstention
   * TERMINATES (a hit over an abstaining head would mint a binding on a
   * javac-error-typed site). (a) HEAD as a type in scope via the
   * recursive simple-spelling ladder; after a source miss: the R1-5
   * same-package BINARY head probe, the R1-7 java.lang consult, and the
   * (b') static-on-demand head suppliers. (b) TYPE-IMPORT-ON-DEMAND
   * candidates (duplicates abstain BEFORE any binary consult, R21-5;
   * accessibility gate per candidate; BLANK-PACKAGE candidates abstain
   * unconditionally, R12-1). (c) the PACKAGE reading (a TYPE head beats
   * it): duplicates abstain before the binary split-point probes (R19-1,
   * incl. R6-3 proper-prefix duplicates and the R7-2 missing-member
   * gate); all ABSENT ⇒ provable miss under a HEALTHY universe (M-2
   * analog). Source-spelling match is the DOTTED FORM ONLY (P18: a
   * literal {@code $} never converts).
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
      // F-cr5-1 (CodeRabbit r5, thread 4995032514, PLAN-321 §21.1): a
      // same-package-unique head mint is UNIQUENESS-DEPENDENT — an
      // unhealthy universe cannot prove the match unique, so the tail
      // walk abstains; import-based definite exits are preserved.
      if (!declaredUniverseHealthy(scanner)
          && samePackageUniqueHeadMint(
              scanner, file, head, inScope.resolved(), inProgress)) {
        return TypeResolution.abstainOf();
      }
      // R6-2 (CodeRabbit r6, thread 4996439510, PLAN-321 §22.2): the
      // head's OWN accessibility gates the tail walk — a
      // package-private head imported cross-package is a compile error,
      // never a definite tail-walked binding. Residual (§22.5): a
      // same-CU PRIVATE nested head also abstains (fail-closed, Q3k).
      if (!WildcardBindingSuppliers.prefixAccessibleToImporter(
                inScope.resolved().file(), inScope.resolved().declarationStart(),
          file.packageName())) {
        return TypeResolution.abstainOf();
      }
      return tailWalk(scanner, inScope.resolved(), tail,
          file.packageName());
    }
    // R1-5 (CodeRabbit r1): a BINARY same-package head beats every
    // on-demand candidate (6.4.1); present-or-unreadable ⇒ ABSTAIN
    // present-but-unenumerable (R10-7), never a (b) HIT over the shape.
    if (binaryLookupHit(scanner,
            List.of(classfileSpelling(file.packageName(), head)))) {
      return TypeResolution.abstainOf();
    }
    // R1-7 (CodeRabbit r1): java.lang is an implicit on-demand import
    // (JLS 7.5.5) and outranks the package reading — a matching type
    // ABSTAINS. Consulted WITHOUT initialization; CNFE ⇒ absent, any
    // other throwable ⇒ ABSTAIN. Adapter-JVM-vs-target-JDK divergence
    // receipted (PLAN-321 §18).
    if (javaLangTypePresent(head)) {
      return TypeResolution.abstainOf();
    }
    // (b') STATIC-ON-DEMAND head suppliers (fresh-eyes MAJOR-3): JLS
    // 6.5.5.1 puts them in scope AHEAD of any package reading; a base
    // that supplies — or may supply — the head ABSTAINS. The recursion
    // guard passes through VERBATIM (R1-6: cyclic shapes ABSTAIN, never
    // StackOverflowError).
    for (String staticPrefix
        : WildcardBindingSuppliers.staticOnDemandPrefixes(file)) {
      if (WildcardBindingSuppliers.onDemandSupplierPresent(
          scanner, file, staticPrefix, head, true, inProgress)) {
        return TypeResolution.abstainOf();
      }
    }
    // (b'') TYPE-ON-DEMAND INHERITED-member heads (CodeRabbit r3): a
    // dotted type-on-demand prefix puts ALL accessible member types —
    // inherited included — in scope by simple name (JLS 6.5.5.1); a
    // prefix that supplies — or may supply — the head ABSTAINS.
    // The E2 fold's candidate collector — declared before the loop.
    List<String> inheritedHeadCandidates = new ArrayList<>();
    for (String importedPackage
        : WildcardBindingResolution.onDemandImportedPackages(file)) {
      if (importedPackage.indexOf('.') < 0) {
        // The package form (one segment) has no member types.
        continue;
      }
      // round-4 MAJOR-1: resolveDottedResolution, never the conflating
      // null wrapper — duplicate prefix declarations ABSTAIN (R11-2).
      WildcardBindingUniverse.TypeResolution prefixResolution =
          resolveDottedResolution(scanner, importedPackage);
      if (prefixResolution.abstain()) {
        return TypeResolution.abstainOf();
      }
      if (prefixResolution.resolved() == null) {
        // round-4 MAJOR-2: a BINARY-ONLY type prefix inheriting the
        // head is invisible to the source lookup — probe its binary
        // spellings; found or unreadable ⇒ ABSTAIN.
        if (binaryLookupHit(scanner, WildcardBindingSuppliers
                .typePrefixClassfiles(importedPackage))) {
          return TypeResolution.abstainOf();
        }
        // round-21 E2 arm 2 (thread 4995385584): (i) prefix names a
        // REAL package ⇒ genuine-miss continue; (ii) first segment a
        // walked package but the spelling resolves NOWHERE ⇒ javac
        // errors the CU ⇒ ABSTAIN; (iii) first segment names no walked
        // package ⇒ the framework-package artifact ⇒ CONTINUE.
        if (!namesSourcePackage(scanner, importedPackage)
            && firstSegmentNamesSourcePackage(scanner,
                importedPackage)
            // round-23 arm-2 gate: the abstain requires the package
            // absent from the BINARY inputs too — a SPLIT PACKAGE is
            // legal Java and keeps the genuine-miss continue.
            && !binaryMediaMightHoldPackage(scanner, importedPackage)) {
          return TypeResolution.abstainOf();
        }
        // A genuine miss: the (b) stage and the package consult own
        // it.
        continue;
      }
      // round-4 MINOR-3: a DIRECT head declaration reaches the (b)
      // candidate stage; only INHERITED or unenumerable suppliers
      // abstain here.
      WildcardBindingUniverse.TypeResolution directHead =
          resolveDottedResolution(scanner, importedPackage + "." + head);
      if (directHead.resolved() != null) {
        // round-19 (thread 5023297635): the direct head hit validates
        // the PREFIX's own hierarchy edge — an error-typed supplier
        // ABSTAINS, never a (b) HIT over the illegal hierarchy.
        if (!WildcardBindingSuppliers.hierarchyEdgesValid(
                scanner, prefixResolution.resolved(), inProgress)) {
          return TypeResolution.abstainOf();
        }
        // The head is DIRECTLY declared (the declared-spelling
        // search finds it) — the (b) stage resolves it.
        continue;
      }
      // E2 arm 1's (a)-loop half: resolve the INHERITED head BEFORE the
      // supplier abstention; a hit collects the superclass-qualified
      // spelling. recall-8: the prefix's own edge validates BEFORE the
      // spelling is collected (round-19's false-DEFINITE closure).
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
    // round-21 E2 arm 1 (thread 4995385584): the on-demand import
    // supplies the prefix's INHERITED member types too (JLS 6.5.5/
    // 7.5.2); the superclass-qualified spelling joins the (b)
    // candidate set below. A DECLARED head wins by construction; an
    // inherited head skips the supplier abstention below.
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
    // E2 arm 1's candidate join: inherited-head spellings resolve
    // through the same declared-side discipline (duplicates abstain;
    // a unique hit competes with any declared candidate).
    for (String inherited : inheritedHeadCandidates) {
      TypeResolution candidate = resolveDottedResolution(
          scanner, inherited);
      if (candidate.abstain()) {
        return TypeResolution.abstainOf();
      }
      // Recall-pass dedup: the SAME declaration can arrive twice
      // (declared and inherited spellings of one type); JLS 6.5.5.1's
      // ambiguity rule fires only on DIFFERENT types — the key is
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
      // fresh-eyes MAJOR-2: a DECLARED candidate never bypasses the
      // OTHER packages' binary probes — javac is ambiguous on the mixed
      // declared+binary shape.
      for (String importedPackage : importedPackages) {
        if (resolveDottedResolution(
                scanner, importedPackage + "." + head).resolved()
            != null) {
          continue;
        }
        // R1-2 sibling sweep: the binary head readings include the
        // TYPE-PREFIX readings (`p/Outer$Head.class` beside
        // `import p.Outer.*`); bounded at n+1 probes.
        if (binaryLookupHit(scanner, WildcardBindingSuppliers
            .memberClassfiles(importedPackage, head))) {
          return TypeResolution.abstainOf();
        }
      }
      // fresh-eyes MAJOR-4: the count-based HIT consults the health
      // gate — an unhealthy universe cannot prove the match unique.
      if (!declaredUniverseHealthy(scanner)) {
        return TypeResolution.abstainOf();
      }
      // Accessibility gate (JLS 6.6.1/7.5.2, P-k22; per-candidate
      // fail-closed per R3-7, PLAN-321 §6).
      ResolvedType candidate = candidates.get(0);
      // R12-1 (CodeRabbit r12, thread 5008593755; §28.5 amendment):
      // a candidate declared in the UNNAMED package can NEVER be
      // legally named by an on-demand import — ABSTAIN
      // UNCONDITIONALLY (javac: "package a does not exist"). The (c)
      // stage's R1-8 gate stays conditional — a same-package
      // qualified name there involves NO import line.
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
    // package at EVERY member reading (R1-2 sweep; R10-7 — UNREADABLE
    // abstains, never proves).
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
    // R1-8 (CodeRabbit r1): a BLANK-package declaration is INVISIBLE
    // from a packaged CU ("package Outer does not exist") — the textual
    // match is a fabrication ⇒ ABSTAIN; a default-package OCCURRENCE
    // keeps the match.
    if (packageReading.resolved() != null
        && packageReading.resolved().file().packageName().isBlank()
        && !file.packageName().isBlank()) {
      return TypeResolution.abstainOf();
    }
    if (packageReading.resolved() != null) {
      // R1-9 (CodeRabbit r1): the package-reading HIT consults the
      // accessibility gate — a package-private cross-package hit is
      // an error-typed site ⇒ ABSTAIN.
      if (!WildcardBindingSuppliers.prefixAccessibleToImporter(
                packageReading.resolved().file(), packageReading.resolved().declarationStart(),
              file.packageName())) {
        return TypeResolution.abstainOf();
      }
      // fresh-eyes MAJOR-4: the count-based HIT consults the health
      // gate (M-2 asymmetry closed) — an unhealthy universe cannot
      // prove the match unique.
      if (!declaredUniverseHealthy(scanner)) {
        return TypeResolution.abstainOf();
      }
      return packageReading;
    }
    // R7-2 (CodeRabbit r7, thread 5001444513, PLAN-321 §23.2): a MISS
    // whose proper prefix resolves as a declared SOURCE type is a
    // MISSING MEMBER ("cannot find symbol") ⇒ ABSTAIN. Scoped to THIS
    // consult deliberately: the (b) loop's noneOf means CONTINUE (the
    // flip shape is legal Java, probed exit 0).
    if (dottedTypePrefixResolves(scanner, spelling)) {
      return TypeResolution.abstainOf();
    }
    // Binary split-point probes (JLS 6.5.2): every reading's TOP-LEVEL
    // type classfile is probed — split k means segments[0..k-1] the
    // package, segments[k] the top-level type (nested members live in
    // the SAME classfile, joined by `$`); k=0 is the head-as-type
    // reading (implementation-review MAJOR-3). A FOUND at any split is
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
   * The TAIL walk (PLAN-321 §2.2(d)): each dotted segment must name a
   * DIRECT member type of the previous level — positionally inside the
   * RESOLVED declaration (#349 direct-membership: a {@code $}-collision
   * render never counts), not locally enclosed (JLS 6.7), and
   * ACCESSIBLE from the occurrence's package
   * ({@link #qualifiedMemberAccessible}: public, interface-enclosed
   * (JLS 9.5), or same-package; protected requires same-package, r10a).
   * A missing, duplicate, inaccessible, or local-enclosed segment
   * ABSTAINS (fail-closed, P-q6).
   */
  private static TypeResolution tailWalk(
      SourceMetadataScanner scanner,
      ResolvedType current, String tailSegments,
      String occurrencePackage) {
    SourceMetadataScannerState.SourceFile file = current.file();
    String declaredName = current.declaredName();
    int declarationStart = current.declarationStart();
    for (String segment : tailSegments.split("\\.", -1)) {
      // #349 direct-membership bound: the member must sit positionally
      // INSIDE the resolved declaration (literal-`$` collisions never count).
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
            // recall-6 M1-consistency: the parsed locallyEnclosed fact
            // is BROADER than the textual walk — the un-excluded local
            // type could mint a hit over a declaration with no
            // canonical name (JLS 6.7), the false-DEFINITE M1 closed.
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
   * QUALIFIED-NAME access rule for one tail segment (R1-10, r10a/r10b
   * probes): accessible only when PUBLIC, interface-enclosed (JLS 9.5),
   * or in the member's OWN package — a PROTECTED member is NOT
   * accessible cross-package as an extends-clause target (6.6.2.1:
   * {@code p.Outer} is the DECLARING type). The r10f subclass-qualifier
   * shape is RECEIPTED as a false-ABSTENTION residual (PLAN-321 §18).
   * {@link InheritedSuperclassResolution#isInheritedIntoPackage} is
   * UNTOUCHED (inherited-member callers keep the widened rule).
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
    // JLS 9.5 (r1 verification MAJOR-1): a member type declared
    // DIRECTLY in an interface is implicitly public — the INNERMOST
    // enclosing type is the discriminator (a class nested in an
    // interface keeps its own modifiers).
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
   * {@code -1} when unestablishable — the FAIL-CLOSED sentinel
   * (implementation-review MINOR-10: never widen the #349 positional
   * bound to an unbounded span).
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
   * The relative classfile spelling for one package-qualified type name
   * (PLAN-321 §2.3): the package's dots as slashes VERBATIM (a literal
   * {@code $} preserved); a blank package yields the bare
   * {@code Name.class}.
   */
  private static String classfileSpelling(String packageName,
      String typeName) {
    return (packageName.isBlank()
        ? "" : packageName.replace('.', '/') + "/")
        + typeName + ".class";
  }

  /**
   * True when the ADAPTER JVM's java.lang declares a type of the head's
   * name (R1-7): java.lang is an implicit on-demand import (JLS 7.5.5)
   * and outranks the package reading — the qualified spelling over it
   * is javac-error-typed (P-r1g probe). Consulted WITHOUT
   * initialization; CNFE ⇒ absent; ANY other throwable ⇒ TRUE
   * (fail closed). Adapter-JVM-vs-target-JDK divergence RECEIPTED
   * (PLAN-321 §18). Array/primitive-like spellings simply CNFE
   * (pinned by cell).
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
   * qualified name's classfile spellings (round-20, thread 5025386917):
   * a FOUND binary after a source miss is provably not the occurrence
   * (the cyclic guard's abstain carve-out). FOUND-ONLY — UNREADABLE
   * keeps the abstention (fail-closed).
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
   * True when any declared binary input holds (or fails to determine)
   * ANY of the given relative classfile spellings: FOUND is
   * present-but-unenumerable at this tier; UNREADABLE abstains, never
   * proves (R10-7). List-typed since the R1-2 sweep (the type-prefix
   * `$`-join readings join the package readings).
   */
  /**
   * True when the binary media MIGHT hold the imported package (the
   * round-23 arm-2 gate): a directory medium with the package dir
   * present, any unreadable medium, or ANY archive medium. The arm-2
   * abstain's javac-error justification only holds when the package is
   * absent from the binary inputs too — a SPLIT PACKAGE is legal Java
   * (Q17bv receipts). Absence is provable ONLY when every medium is a
   * readable directory provably lacking the package dir.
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
   * block-local shadow, CodeRabbit r1+r3 on #349): declared
   * positionally before the occurrence, in the band between the outer
   * and inner chain levels, and IN SCOPE — its immediately enclosing
   * block (JLS 6.3) still open at the occurrence, the switch-group
   * scope CAPPED at the next {@code case}/{@code default} label
   * (#351 item 11 / B2). Chain levels are excluded (the cell-8a
   * receipt). Block-span form is scope-kind-blind.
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
   * The rung-8 BLOCK-LOCAL namesake sensor (T-6, #321 — M6/N4,
   * PLAN-321 §2.4 step 4): true when a LOCAL class of the simple name
   * is IN SCOPE before a simple annotation occurrence in the
   * occurrence's own method — javac binds the local (JLS 6.3/6.4.1)
   * while no landed rung senses it. Runs ONLY at the rung-8 gate.
   * CONSERVATIVE multi-occurrence rule (R3-3): fires when a shadowing
   * local precedes ANY simple occurrence in the block. A CLASS-HEADER
   * site ({@code method == null}) NEVER consults it; an
   * UNESTABLISHABLE method-body scope abstains fail-closed.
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
   * True when a simple {@code @<simpleName>} occurrence sits inside the
   * block span AFTER the local's declaration (JLS 6.3). Runs on the
   * LITERAL-MASKED source (a comment-resident match is the
   * pre-existing fail-closed class, receipted on #264) and recognizes
   * BOTH the contiguous and SPACED spellings (R11-3: whitespace between
   * the @ and the name is legal, JLS 3; a comment between them is the
   * #264 residual). The identifier boundary reads the char DIRECTLY
   * after the name (R10-3); a `.` continuation is a QUALIFIED spelling,
   * never simple (R8-1).
   */
  private static boolean blockLocalInScopeAtOccurrence(
      String masked, int blockStart, int blockEnd,
      int localStart, String simpleName) {
    int occurrence = blockStart;
    while (occurrence < blockEnd) {
      // R11-3 (thread 5005389872): the @ and the name may be
      // separated by whitespace (JLS 3); the left boundary keeps the
      // pre-existing contiguous-search parity (fail-closed
      // over-match, unchanged).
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
      // R10-3 (CodeRabbit r10, thread 5004770248): the boundary reads
      // the char DIRECTLY after the token (OOB-guarded; a bare marker
      // at end of source falls to the skip and the after-bound arm).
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
      // R8-1 (CodeRabbit r8, thread 5002107392, PLAN-321 §24.2): a
      // `.` continuation is a QUALIFIED spelling — not a simple
      // occurrence.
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
   * The effective scope END of a block-local class (#351 item 11 / B2):
   * JLS 6.3 scopes a colon-group local to the remainder of THAT group —
   * the next {@code case}/{@code default} label at depth 0 (R351-11).
   * The label scan runs comment-stripped and literal-masked (D3-T8);
   * the ARROW form needs no special case (its innermost block holds no
   * depth-0 label). MASKING DIVERGENCE (registered on #264): the block
   * bounds mask literals only — unchanged here (B8, cells 8/12/13).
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
   * identity (CodeRabbit r4 on #349): the name-resolved
   * {@code typeHeader} picks the FIRST declaration rendering to the
   * name — a {@code $}-ordinal render collision would yield the LOCAL's
   * header and fabricate a clear. RAW text — callers wrap
   * {@code maskStringLiterals} (the D3-T8 comment-stripping divergence
   * is receipted on #264).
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
   * The lexical rung's GUARD STACK (PMD-forced extraction from
   * {@code lexicalScopeType}): the generalized cyclic guard (probes
   * D/E/F — the level's own name binds ITSELF at its extends clause),
   * the 8.1/14.3 positional clash guard (probes A/B/C), and the FIRST
   * block-local transition (CodeRabbit r4 on #349 — locals between the
   * occurrence level and its first enclosing level are in scope and
   * INNER to the enclosing level's members, checked before the
   * enclosing consults run).
   */
  private static boolean guardStackAbstains(
      SourceMetadataScannerState.SourceFile file,
      List<SourceMetadataScannerState.TypeInfo> chain,
      String spelling) {
    if (chain.isEmpty()) {
      // Unresolvable-owner window (CodeRabbit r8 on #349): an empty
      // chain falls through as before — chain.get(0) below never runs.
      return false;
    }
    if (spelling.equals(chain.get(0).name())) {
      return true;
    }
    if (fileDeclaresEnclosedNameClash(file)) {
      return true;
    }
    // round-5: only the OWN type-parameter clause checks here; the
    // enclosing levels' clauses and band parameters check at their own
    // lexical boundaries so a NEARER member preempts them.
    return chain.size() > 1
        && bandShadows(file, chain.get(1), chain.get(0),
            chain.get(0).start(), spelling);
  }


  /**
   * The enclosing level's OWN-SIMPLE-NAME resolution (nested levels
   * only), with the DUPLICATE-encloser discipline (CodeRabbit r5 on
   * #349): duplicate same-named members under the encloser's owner make
   * the CU error-typed ("already defined") — the own-name hit never
   * resolves a duplicate. NULL ⇒ not the level's own name.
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
   * One transition band (between the inner and outer chain levels): the
   * BLOCK-LOCAL shadows plus the TYPE PARAMETERS of any
   * method/constructor in the band containing the occurrence (round-5:
   * both are declared between the levels and INNER to the outer
   * level's members).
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
   * method/constructor in the band whose span contains the occurrence
   * — its parameters are in scope and inner to the outer level's
   * members. An UNPARSEABLE clause abstains only when the spelling
   * appears as a word in the paren-shielded span (the R22 fallback).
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
   * The R22-fallback word check over a raw clause span (CodeRabbit r7
   * on #349: Java's backslash-b string escape is a BACKSPACE — the
   * compiled pattern carries it twice). IDENTIFIER-PART boundaries:
   * {@code Base} and {@code $Base} match, {@code BaseX} does not.
   */
  private static boolean clauseSpanNamesSpelling(String span,
      String spelling) {
    if (span.isEmpty()) {
      return false;
    }
    // CodeRabbit r11: identifier-part boundaries on BOTH sides — a
    // declared `$Base` is a DIFFERENT identifier from `Base`.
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
   * True when ANY declared type sits positionally inside a SAME-NAMED
   * declared type (the 8.1/14.3 clash — "already defined"; sibling
   * duplicates have disjoint spans and stay legal). Such a file is
   * wholly error-typed: every extends-spelling resolution through it
   * abstains.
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
      // CR-1 interleaved (PR #348): per enclosing level the JLS order
      // is member(k) > tp(k) > inherited(k) (probed CR4) — the tp
      // blocks every FARTHER consult, never falling through to an
      // import or package namesake over the error-typed site.
      if (spellingNamesLevelTypeParameter(
              file, enclosingDeclared, spelling)) {

        return TypeResolution.abstainOf();
      }
      TypeResolution inherited = enclosingInheritedScopeType(scanner, file,
          enclosingDeclared, spelling, inProgress);
      if (inherited.abstain() || inherited.resolved() != null) {
        return inherited;
      }
      // The enclosing level's OWN SIMPLE NAME (#346, nested only;
      // AFTER the inherited member, P6a/P6b, no import guard P12/P14;
      // duplicate-encloser discipline inside, CodeRabbit r5 on #349).
      TypeResolution ownName =
          ownNameResolution(file, chain, index, enclosingType,
              enclosingDeclared, spelling);
      if (ownName != null) {
        return ownName;
      }
      // BLOCK-LOCAL SHADOW at the scope TRANSITION (CodeRabbit r1+r3
      // on #349): a local in the band, in scope at the occurrence
      // (JLS 6.3), shadows the next level's members and everything
      // below. Per-transition placement preserves the inner-scope
      // order — this level's members were consulted FIRST (a nearer
      // member preempts the outer local).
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
          // R9-2 sibling fold (PLAN-321 §25.5): render equality PLUS
          // positional identity (#349 discipline).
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
   * The extends-clause parse shared by the walk entry and the enclosing
   * consult (PMD-forced extraction): an ABSENT clause rides the
   * implements flag to the caller; a MALFORMED order or empty slice
   * parses present with NO names (the UNIFORM empty-slice rule,
   * PLAN-319 §2.3 — never a fabricated "no hierarchy" clear);
   * multi-name clauses flow through with every name.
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
   * The #368 item-5 shared extends-clause reader (PMD-forced
   * extraction): parsed clause entries when the index owns the
   * declaration, the textual token slice otherwise (the R3 fallback).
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
   * mirror of {@link #extendsClauseOf}: an INTERFACE's extends naming
   * rides the implements entries (its {@code getExtendsClause()} is
   * null); the illegal interface {@code implements} shape recovers
   * with NO entries and a header error (malformed arm). A parse error
   * inside the window parses present with NO names (the UNIFORM
   * empty-slice rule — never a fabricated "no hierarchy" clear).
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
   * The ENCLOSING level's single-level inherited member of the spelling
   * (P8/P11b): the enclosing level's superclass resolves through the
   * same full-universe consult (recursion-guarded) and its DIRECT
   * members of the spelling are checked; the deeper-hierarchy
   * abstention applies when the resolved superclass has its own
   * clauses and no declared member of the name; the empty-slice rule
   * is UNIFORM (an extends clause slicing to no name abstains).
   */
  private static TypeResolution enclosingInheritedScopeType(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String enclosingDeclared,
      String spelling,
      Set<String> inProgress) {
    // #351 item-20/B9 POSITIONAL header read (mirroring the walk
    // entry): unique render match; ambiguous or missing ⇒ ABSTAIN.
    // #264 token-local residual applies (comment-stripping divergence).
    List<SourceMetadataScannerState.TypeInfo> enclosingChain =
        declarationChain(scanner, file, enclosingDeclared);
    if (enclosingChain == null || enclosingChain.isEmpty()) {
      return TypeResolution.abstainOf();
    }
    // Shared extends-clause prologue (PMD-forced extraction). #368 item-5
    // FACTS-FIRST read: parsed clause entries replace the token slice;
    // the textual arm is the R3 fallback.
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
    // CYCLIC-PAIR guard (#351 item 12 / B3): the resolved superclass
    // extending the ENCLOSING level back is error-typed ("cyclic
    // inheritance", R351-12) — checked BEFORE the kind/permits gates
    // (4-before-4b presumes a LEGAL hierarchy); the walk entry's
    // in-progress set rides through.
    if (cyclicPairWithOccurrence(scanner, file, enclosingDeclared,
        resolved, inProgress)) {
      return TypeResolution.abstainOf();
    }
    // ENCLOSING-EDGE kind/permits/non-sealed gates (CodeRabbit r8 on
    // #349, #351 item 5; PMD-forced extraction, shared with the walk
    // edge): an incompatible edge makes the enclosing hierarchy
    // error-typed and the inherited member unverifiable.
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
      // Deeper-hierarchy abstention, parsed clause presence first
      // (CodeRabbit r2, PR #381): an escaped keyword (JLS 3.3) still
      // declares a further hierarchy — the unenumerable set abstains
      // (the false-DEFINITE RED receipt); the D3-T8 comment-stripping
      // sweep rides in the reader's textual arm.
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
   * The T-5 single-static TYPE import consult for one extends spelling.
   * Contracts: ANY malformed static import (name-independent, R18-5) or
   * ANY UNKNOWN kind ABSTAINS — order-independent fail-closed (an
   * UNKNOWN sibling makes the CU unverifiable). TWO TYPE decisions
   * ABSTAIN on DISTINCT carried declaration identities (P-k15) and
   * COLLAPSE when EQUAL (round-2, P-k28-extends). The surviving TYPE
   * decision runs the co-presence conflict checks (the SENSOR MANDATE:
   * {@code singleTypeImportFqns} and {@code sameFileTopLevelNamesake}):
   * every single-type import of the spelling must resolve to the SAME
   * declaration identity (P-k18/probe G, P-k29), else ABSTAIN (P-k2a);
   * a same-CU top-level namesake ABSTAINS (P-k3). The CARRIED
   * declaration answers the hit (R11-6). All NON_TYPE ⇒ noneOf.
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
    // CodeRabbit r2 fold (#350, PLAN-320 §9c): TWO TYPE decisions
    // collapse on the SAME declaration identity (P-k28-extends);
    // DISTINCT identities abstain (P-k15).
    long distinctDeclarations = typeDecisions.stream()
        .map(WildcardBindingSuppliers.KindDecision::declaration)
        .distinct().count();
    if (typeDecisions.size() > 1 && distinctDeclarations > 1) {
      return TypeResolution.abstainOf();
    }
    if (typeDecisions.size() >= 1) {
      WildcardBindingSuppliers.KindDecision decision = typeDecisions.get(0);
      // Co-presence conflict check (SENSOR MANDATE), identity-based:
      // every single-type import must resolve to the SAME declaration
      // as the kind decision's member (P-k29); null or distinct
      // abstains fail-closed (P-k2a).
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
      // The carried declaration replaces the former second lookup
      // (round-1 perf fold: the kind decision already resolved it).
      return TypeResolution.hitOf(decision.declaration());
    }
    return TypeResolution.noneOf();
  }

  /**
   * CR-1 (CodeRabbit round on PR #348, PLAN-347 §8): true when the
   * extends spelling names a TYPE PARAMETER of the given level (its
   * own clause is in scope at its extends clause, probed CR2; the
   * enclosing levels' clauses are consulted by the per-level
   * interleave, probed CR3) or when the clause set is UNESTABLISHABLE
   * (unparsable clause, LOCAL level, AMBIGUOUS name match — fail
   * closed): ABSTAIN, never resolve over the error-typed site. A
   * level whose declaration is not found is behaviorally EMPTY.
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
      // Merge of #348 + #349: the blanket LOCAL abstain is NARROWED —
      // the local level's own clause is checked like any level's
      // (#349's cells pin javac-correct HITs when the in-scope tps do
      // NOT name the spelling; method-scope parameters and the
      // enclosing chain are covered by #349's guard stack). The
      // ladder's local-class guard still collects the walk-level
      // abstention (#348's local-extends seam cell unaffected).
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
   * declarations of the spelling resolve ABOVE the single-type imports
   * (JLS 6.4.1; P1/P9 javap receipts). Nested declarations never match
   * ({@link #isNested} — the level's own members are P6-out-of-scope;
   * enclosing members are the lexical rung's, which runs FIRST). Guard
   * order: (1) empty ⇒ noneOf; (2) duplicates ⇒ ABSTAIN (R11-2);
   * (3) a single-type import of the spelling naming a type OTHER than
   * the match FQN ⇒ ABSTAIN (JLS 7.5.1 clash; imports EQUAL to the
   * match are the P13 self-import exemption — a blank-package matchFqn
   * cannot fire it by construction, the #346 residual, safe
   * direction); (4) a same-package other-CU namesake ⇒ ABSTAIN
   * (JLS 7.6). Extractor: the identifier-aware
   * {@code singleTypeImportFqns} view (CodeRabbit r1 on #349); a
   * well-formed single-static entry is consumed by the T-5 consult
   * above. NO static-on-demand guard (P15 — same-CU types are never
   * displaced by an import). The LITERAL-${@code $} BINARY-NAME
   * COLLISION (round-5/6 probes) abstains in the guard tail: a
   * top-level {@code Top$Usage} vs a nested {@code Top.Usage} render
   * is "duplicate class"; LOCAL renders carry no binary-name identity
   * (javac renames them) and are skipped.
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
      // CodeRabbit r11: a LOCAL class is never a top-level type — an
      // implicit-class file's method-local namesake must not count
      // (out of scope at any other top-level extends clause).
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
   * The rung's post-match guard tail (PMD-forced extraction): the
   * identifier-aware single-type-import clash view (CodeRabbit r1 on
   * #349 — the legacy extractor was $-blind), the same-package
   * namesake co-presence (7.6), the literal-$ binary-name collision
   * (locals skipped), the M-2 health gate on the uniqueness-dependent
   * hit (round 2, #318 precedent; import-based definite exits
   * untouched per the PLAN-319 round-2 ruling), the KIND gate
   * (round 5 — an extends clause names a CLASS from a class level and
   * an INTERFACE from an interface level), and the FINAL gate
   * (#351 item 10, sharing the kind gate's implements-context skip).
   * NULL-CHAIN RECEIPT (implementation round HIGH-2): the chain
   * dereference is safe by CONSULT ORDER — the lexical rung abstains a
   * null chain before this rung; a reordering must re-establish that.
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
    // CROSS-CU binary-name collision (CodeRabbit r6 on #349): a
    // same-package declaration in ANOTHER file rendering to the match
    // FQN collides in binary names ("duplicate class", r6-2) — always
    // abstains; locals are skipped (javac renames their binary forms).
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
    // #351 item-19/B8 compact-unit block-local shadow: with a SIZE-ONE
    // chain (implicit-class file) the band guards never run; a
    // block-local of the spelling IN SCOPE at the occurrence shadows
    // the rung's top-level match (JLS 6.4.1, i19b) ⇒ ABSTAIN. The
    // chain is computed ONCE here and shared with the kind gate below.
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
   * the occurrence level (CodeRabbit r7 on #349, r7-2/r7-3 receipts):
   * a sealed class whose positional permits clause does not list the
   * occurrence's simple name is error-typed. A sealed superclass
   * OMITTING the clause infers its permitted subclasses and admits
   * only when EVERY same-CU canonical direct subtype is legal
   * (#351 item 1); a MALFORMED clause rejects before either branch
   * (#351 item 6); a non-sealed superclass rejects any explicit clause
   * (r16-3) and otherwise flows. Same-file only — cross-file rides the
   * kind-gaps family.
   */
  private static boolean sealedPermitsOccurrence(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String level,
      ResolvedType resolved,
      Set<String> inProgress) {
    // #351 item-6 comment-routing fix (round-4 F5): one header read.
    if (!samePhysicalFile(resolved.file(), file)) {
      return true;
    }
    // #368 item-3 FACTS-FIRST gate: parse-indexed files read
    // STRUCTURAL; the textual path is the R3 fallback (PMD-forced
    // split).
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
   * parse-error attribution (plan §4: an error inside the header window
   * makes every clause read malformed; an error elsewhere in the unit
   * never poisons the window); clause presence is the parsed permits
   * list itself (an in-slice {@code permits.Base} package reference
   * parses as a TYPE, never entries); modifier reads are the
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
   * own. The comment-stripped FIRST then literal-masked superHeader
   * (both offset-preserving) feeds every textual read — a REAL
   * comment-separated clause routes through the EXPLICIT branch
   * (round-4 probe).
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
    // #351 item-6 malformed-explicit-clause gate: a boundary-clean
    // `permits` with a malformed follower rejects BEFORE either branch
    // — sealed (R351-6: "<identifier> expected") or non-sealed
    // (R351-F6: "invalid permits clause") — never inferred from.
    if (malformedPermitsIndex(superHeader, 0) >= 0) {
      return false;
    }
    if (!superclassIsSealed(resolved.file(),
        resolved.declarationStart())) {
      // CodeRabbit r16: a permits clause on a NON-sealed superclass
      // is error-typed (r16-3); the comment-stripped prefix means a
      // `/* sealed */` comment never reads as the modifier (HIGH-2).
      return permitsIndex < 0;
    }
    if (permitsIndex < 0) {
      // A sealed superclass OMITTING the permits clause infers its
      // permitted subclasses from the same-file CANONICAL declarations
      // (JLS 8.1.6, r11-2: locals are never inferred-permitted). A
      // NON-sealed header flows. round-12: the sealed MODIFIER lives
      // in the declaration PREFIX (comment-stripped, HIGH-2 fix).
      if (!superclassIsSealed(resolved.file(),
          resolved.declarationStart())) {
        return true;
      }
      // CodeRabbit r13 + #351 item-1: inferred permits admit only
      // CANONICAL subclasses — the extending declaration must carry
      // the sealed-hierarchy modifier (r13-a), must not be local or
      // LOCALLY ENCLOSED (r13-c), and EVERY other same-CU canonical
      // direct subtype is validated the same way (R351-1).
      return inferredPermitsAdmit(scanner, file, level, resolved,
          inProgress);
    }
    int extendsIndex = topLevelKeywordIndex(superHeader, "extends", 0);
    // round-23 T3 (thread 5043574304): this textual read is the R3
    // FALLBACK arm — the facts-first index owns every parse-indexed
    // file; the escaped-keyword blindness here only touches the rest.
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
    // SEALED-SUBCLASS MODIFIER requirement (CodeRabbit r10 on #349:
    // "sealed, non-sealed or final modifiers expected") — a permitted
    // edge still requires the extending declaration to carry the
    // modifier.
    if (!extendingDeclarationHasSealedModifier(file, level)) {
      return false;
    }
    // #368 fresh-eyes hoist: the entry list is computed ONCE.
    List<String> permitted = SourceMetadataScanner.typeNames(
        superHeader.substring(permitsIndex + "permits".length(), close));
    return permitsListAdmits(scanner, permitted,
        level, file, resolved, inProgress)
        && explicitPermitsCoverSiblings(scanner, file, level, resolved,
            permitted, inProgress);
  }

  /**
   * The round-17 R17-2/3/4 supplier-lane immediate-edge consult
   * (PLAN-321 §33.2-33.4, §33.11 A6): true when the prefix's resolved
   * SUPERCLASS edge is hierarchy-valid — the DIRECT cyclic pair and the
   * sealed-permits admission (incl. the R17-4 non-sealed modifier
   * rule). Accessibility/final/kind gates stay at the SUPPLIERS side;
   * SOURCE-RESOLVED superclasses only (A6 scope — the sealed-binary
   * residual is receipted on #264).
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
   * supplier lane's DIRECTIONAL extension (thread 5011238093): a sealed
   * superclass OMITTING the permits clause admits only same-CU
   * canonical subtypes (JLS 8.1.6), an explicit clause must LIST the
   * prefix, and the extending declaration must carry the
   * sealed-hierarchy modifier. A permits clause on a NON-sealed
   * superclass rejects (r16-3); a NON-SEALED prefix over a non-sealed
   * superclass rejects (R17-4).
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
      // round-19 §35 (5023297648): the sealed-SUPERCLASS and the
      // superinterface admission must BOTH pass.
      boolean superclassAdmits = sealedPermitsOccurrence(scanner,
          prefixType.file(), prefixType.declaredName(), resolved,
          inProgress);
      // §35 + the F1 fold: the flag form subsumes the former
      // empty-implements guard (a sealed superclass already provides
      // the sealed direct supertype).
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
    // round-21 G2: the r16-3 permits-on-NON-sealed reject reads the
    // PARSED permits presence when the index owns the file (an escaped
    // \u0070ermits spelling is invisible to the textual scan); a
    // SEALED superclass's permits are LEGAL — the gate is non-sealed
    // branch only.
    PermitsAstIndex.TypeFacts crossFileFacts = parsedFactsAt(
        resolved.file(), resolved.declarationStart());
    int permitsIndex;
    if (crossFileFacts != null) {
      // round-23 uniform gate (validation-run-2 HIGH): a
      // recovered-but-error-typed header can parse permits back EMPTY
      // or drop the sealed flag — both fail-open directions closed
      // here.
      if (crossFileFacts.parseErrorsInHeader() > 0) {
        return false;
      }
      permitsIndex = (!sealedSuperclass
          && !crossFileFacts.permits().isEmpty()) ? 0 : -1;
    } else {
      permitsIndex = positionalPermitsIndex(superHeader, 0);
    }
    if (!sealedSuperclass) {
      // r16-3 unchanged; round-18 R18-2 (thread 5021041776): the
      // sealed direct supertype may be a SUPERINTERFACE (JLS 8.1.1.2)
      // — the R17-4 reject fires only when NO sealed direct
      // supertype admits the prefix.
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
    // round-18 CPD dedup: the admission (malformed gate, cross-file
    // permits-omitted rule JLS 8.1.6, A13 entry matching) is the
    // SHARED permitsEntryAdmitsSupertype consult. §35 + F1: the
    // cross-file sealed-superclass and superinterface admissions must
    // BOTH pass; the flag form subsumes the empty-implements guard.
    return permitsEntryAdmitsSupertype(resolved, prefixType)
        && sealedSuperinterfaceAdmits(scanner, prefixType,
            implementsNames(prefixType), inProgress, true);
  }

  /**
   * The round-18 R18-2 fold (thread 5021041776, PLAN-321 §34): the
   * implements-clause names of one resolved prefix's masked header —
   * the slice parse mirrors {@code parseExtendsClause}'s discipline
   * (T-4 uniform empty-slice rule; typeNames generic-argument
   * stripping). Package-private for the supplier lanes.
   */
  // RECEIPTED PRE-PR RESIDUAL (recall-10 MEDIUM, #383 sweep): the
  // feeding read is still TEXTUAL — an escaped \u0069mplements keyword
  // is invisible to topLevelKeywordIndex (Q17bs/Q17bu hazard class).
  // The facts-first kind-paired arm is the #383 follow-up's scope.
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
    // F4 receipt (area-review r1): reports the RAW clause list — the
    // @interface reject lives in hierarchyEdgesValid's
    // annotationPrefix branch; a defensive isAnnotationType guard HERE
    // would silently disable that reject. Any new caller for an
    // unkinded prefix must apply its own isAnnotationType check FIRST.
    // Review-B B.3: the slice is COMMENT-STRIPPED before masking
    // (D3-T8 — a commented name must never feed typeNames).
    String header = preparedHeader;
    // round-19 §35 (5023133708) + recall-8 fail-closed companion: an
    // INTERFACE prefix's supertypes ride the EXTENDS clause; a class
    // with both reads both lists. An interface's (javac-illegal)
    // IMPLEMENTS entries must not silently vanish for the
    // Universe-internal consumers — the interface-with-implements
    // shape reads BOTH slices so the kind gate downstream rejects.
    int implementsIndex = topLevelKeywordIndex(header, "implements", 0);
    int extendsIndex = topLevelKeywordIndex(header, "extends", 0);
    boolean interfacePrefix = "interface".equals(typeKind(prefixType));
    // recall-8 both-slices fix (OCR MEDIUM): an interface with BOTH
    // clauses is javac-ILLEGAL — both slices read; the illegal
    // implements entries ARE the reject signal for the kind gate.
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
   * True when the declaration is a RECORD or ENUM kind (review-B
   * B.2): both are implicitly final (JLS 8.10/8.9) and legal
   * permitted subtypes without explicit modifiers. Reads the header
   * AT the keyword — the leading token IS the kind (the round-12
   * lesson inverted).
   */
  static boolean declaresRecordOrEnum(
      SourceMetadataScannerState.SourceFile file, int declarationStart) {
    // round-19 §35 kind derivation (5023133803): TYPE-DECLARATION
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
   * review-B B.4, javac probe: "'extends' not allowed for
   * @interfaces"): an @interface prefix with an extends clause is
   * ALWAYS javac-rejected and is never a valid permitted subtype.
   * The primary read is the @ immediately preceding the keyword
   * start, with the bounded backward scan as the second arm.
   */
  static boolean isAnnotationType(
      SourceMetadataScannerState.SourceFile file, int declarationStart) {
    // OCR r3 facts-first arm: javac's Tree.Kind is AUTHORITATIVE —
    // the textual reads below miss a unicode-escaped
    // {@code \u0040interface} spelling. NULL facts keep the textual
    // arms (R3 fallback).
    PermitsAstIndex.TypeFacts facts =
        parsedFactsAt(file, declarationStart);
    if (facts != null) {
      return facts.kind()
          == com.sun.source.tree.Tree.Kind.ANNOTATION_TYPE;
    }
    // round-19 fold (thread 5023133839): the ORIGINAL startsWith read
    // never fired — the type-declaration start positions the KEYWORD,
    // one past the `@`, so every prior "@interface" pin was
    // pins-nothing. Two reads, either suffices: (1) the @ immediately
    // preceding the keyword start; (2) the UNBOUNDED backward scan
    // over the comment-stripped prefix (synthesis L3: '@' and
    // 'interface' are SEPARATE TOKENS per JLS 9.6.1 — the former
    // 32-char bound was a fail-open residual). A prefix starting
    // inside an unterminated comment reads false (receipted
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
   * The unbounded backward walk (synthesis L3 fold): the nearest
   * non-whitespace token of the comment-stripped prefix before the
   * keyword start is the interface's own {@code @} — an
   * annotation-with-arguments ends in ')' or an identifier char,
   * never '@'. A prefix starting inside an unterminated comment
   * strips to whitespace and reads false (receipted fail-open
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
   * The round-18 R18-2 fold (thread 5021041776, PLAN-321 §34.7-34.8):
   * the SEALED-SUPERINTERFACE admission — JLS 8.1.1.2 makes a sealed
   * direct SUPERINTERFACE a valid sealed direct supertype, so the
   * R17-4 reject fires only when NO sealed direct supertype admits
   * the prefix. Rules: a resolved SEALED superinterface runs the same
   * admission as the superclass path (modifier requirement; permits
   * listing against the prefix's spellings; same-CU permits omitted
   * infers admission). An unresolvable superinterface is UNDECIDABLE
   * (fail-closed) unless another resolved sealed supertype validates.
   * A plain prefix with ANY resolved sealed supertype rejects; a
   * non-sealed prefix with an ADMITTING sealed supertype validates; no
   * sealed supertypes at all falls back to R17-4.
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
   * The round-19 F1 fold (area-review HIGH): the R17-4 fallback at the
   * tail fires only when NO sealed direct supertype exists AT ALL — a
   * resolved sealed SUPERCLASS means the modifier rule rides the
   * SUPERCLASS admission and the implements consult must not re-apply
   * the non-sealed reject over the legal shape. The admission loop is
   * unchanged: a non-admitting sealed superinterface still retains
   * (5023297648).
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
        // recall-run G1 fold (HIGH, session 5410209e): the A6
      // carve-out, INTERFACE prefixes only — their implementsNames
      // carry the EXTENDS list the extends half already validated, so
      // re-adjudicating an A6-exempt unresolvable name poisons the
      // admission (Q17bv false-UNPROVABLE). CLASS prefixes keep the
      // undecidable discipline (Q17ae: a dangling implements name
      // beside an admitting sealed one retains).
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
      // round-24 fold (thread 5048582039): a repeated direct
      // supertype ("repeated interface", r24-2) must not admit twice
      // — the key is (file, declarationStart), the E2 dedup
      // discipline.
      if (resolvedSupertypes.stream().anyMatch(seen ->
          samePhysicalFile(seen.file(), supertype.file())
              && seen.declarationStart()
                  == supertype.declarationStart())) {
        return false;
      }
      resolvedSupertypes.add(supertype);
      // round-19 §35 implements-kind rule (5023133820): every
      // resolved implements target must be INTERFACE-kind — a class
      // target rejects the whole hierarchy.
      if (!"interface".equals(typeKind(supertype))) {
        return false;
      }
      // round-21 REMOVAL receipt (thread 5028899092): an ANNOTATION
      // interface IS a valid supertype (javac's Attr.checkBase only
      // requires the INTERFACE flag) — the former target-side
      // isAnnotation reject rejected LEGAL edges (false-UNPROVABLE);
      // removed.
      if (!superclassIsSealed(supertype.file(),
              supertype.declarationStart())) {
        continue;
      }
      // A sealed direct supertype exists: the modifier
      // requirement applies regardless of admission.
      if (!prefixHasModifier) {
        return false;
      }
      // OCR r18 any/all discipline (JLS 8.1.1.2/9.1.1.3): the prefix
      // must be a permitted subtype of EVERY resolved sealed direct
      // supertype — a single non-admitting one retains.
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
      // F1 fold: the modifier rule rides the superclass admission;
      // the implements fallback must not re-apply the reject.
      return true;
    }
    // No sealed superinterface found: the R17-4 rule.
    return !declaresNonSealed(prefixType.file(),
        prefixType.declarationStart());
  }

  /**
   * The shared cross-file/same-file permits admission for one SEALED
   * resolved supertype against a prefix (round-18 extraction): same-file
   * permits omitted infers admission (JLS 8.1.6); an explicit clause
   * must list one of the prefix's admissible spellings (simple/render
   * entries match only SAME-PACKAGE prefixes — the round-17 A13
   * tightening; qualified entries match the qualified spellings
   * exactly).
   */
  // RECEIPTED PRE-PR RESIDUAL (recall-10 HIGH, #383 item 3): this
  // read is still TEXTUAL — an escaped \u0070ermits keyword parses
  // clean (JLS 3.3) and is invisible to the textual scan (both
  // false-DEFINITE and false-UNPROVABLE directions). The facts-first
  // arm is the #383 follow-up PR's first item.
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
   * token never reads as the modifier; {@code nonsealed} or a spaced
   * form is javac-rejected source (the #264 residual class).
   */
  private static final java.util.regex.Pattern NON_SEALED_WORD =
      java.util.regex.Pattern.compile(
          "(?<![\\p{javaJavaIdentifierPart}-])non-sealed"
              + "(?![\\p{javaJavaIdentifierPart}])");

  static boolean declaresNonSealed(
      SourceMetadataScannerState.SourceFile file, int declarationStart) {
    // round-21 fold (thread 5028899056): FACTS-FIRST — javac's
    // ModifiersTree carries the non-sealed flag for unicode-escaped
    // spellings the textual match cannot see; NULL facts keep the
    // textual match (R3 fallback).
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
   * bidirectional (javac: "not allowed to extend sealed class ... as
   * it is not listed in its permits clause"). The sibling enumeration
   * mirrors the inferred sweep: local/anonymous-contained namers
   * reject regardless of listing (r11-2/r13-c), kind-ILLEGAL namers
   * reject (R351-F5), and every LEGAL namer must be admitted by some
   * entry.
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
   * The shared edge gates (PMD-forced extraction from the walk edge's
   * {@code firstNameVerdict} and the enclosing edge's
   * {@code enclosingInheritedScopeType}): the KIND pairing (a
   * class/interface pairing javac rejects — CodeRabbit r5/r7 on
   * #349), the SEALED-PERMITS admission (round 7), and the #351
   * item-5 NON-SEALED gate (an occurrence carrying {@code non-sealed}
   * over a NOT-sealed superclass, R351-5). D3-T1: a kind-gated
   * resolved SEALED implements superinterface satisfies it too
   * (probes21-t1). D5-1: a sealed direct superinterface satisfies the
   * disjunct only when the occurrence's ENTIRE implements clause
   * validates (probes30 R351-R7-1/1b) — no abstaining entries.
   * RESIDUALS (registered on #264): an ABSTAINING implements name
   * fails CLOSED (the T-4 qualified family); the superinterface's own
   * permits list is not consulted.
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
    // fails CLOSED — never a dereference (implementation round HIGH-2).
    if (occurrenceChain == null || occurrenceChain.isEmpty()
        || !compatibleSuperclassKind(occurrenceChain.get(0).kind(),
            typeKind(resolved))) {
      return false;
    }
    // #351 item-10 final gate (B1): a final CLASS superclass is
    // error-typed ("cannot inherit from final Base", R351-10),
    // covering BOTH edges this consult serves.
    if (superclassIsFinal(resolved.file(),
        resolved.declarationStart())) {
      return false;
    }
    if (!sealedPermitsOccurrence(scanner, file, level, resolved,
        inProgress)) {
      return false;
    }
    // Comment-stripped prefix (fresh-eyes HIGH-2: a `/* sealed */`
    // comment never reads as the modifier). D3-T1 (probes21-t1): a
    // `non-sealed` occurrence is satisfied by a sealed direct
    // supertype of ANY clause — extends target OR a kind-gated
    // resolved implements superinterface. RESIDUAL (#264, T-4
    // qualified family): an ABSTAINING implements name fails CLOSED;
    // the superinterface's own permits list is not consulted.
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
   * round-7 D5-1 gate (#4994754618), EVERY clause entry must validate
   * first: a CLASS anywhere in the clause is javac "interface
   * expected here" (probes30 R351-R7-1/1b) and rejects the whole
   * consult; an abstaining or unresolvable name fails CLOSED
   * (R351-R7-3; the classpath-shape over-decline is the #264 T-1
   * residual family). Names resolve via the FIVE-argument consult
   * (the walk entry's guard set); a sealed CLASS named in an
   * implements clause is kind-INCOMPATIBLE and must not satisfy.
   */
  private static boolean occurrenceHasSealedSuperinterface(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String level,
      SourceMetadataScannerState.TypeInfo occurrence,
      Set<String> inProgress) {
    // #368 item-6 M3 sweep: the parsed implements ENTRIES replace the
    // masked-header token slice (an annotated entry is REAL to javac);
    // the facts arm reads List.of() for interface occurrences to
    // mirror the textual arm's keyword read (PARITY, not emptiness).
    // Residuals (#264 family, round-3 review): a non-sealed INTERFACE
    // occurrence extending a sealed interface over-declines here (the
    // safe direction); a parse error in the occurrence's header window
    // declines. The textual arm is the R3 fallback.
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
      // #368 item-4: the parsed locallyEnclosed fact replaces the
      // textual walk (anonymous containment keeps its textual reader).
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
      // round-7 sibling-side kind gate (D5-1 closure, plan-review
      // finding 1): a resolved class where an interface is required
      // rejects the sweep; the unresolvable classpath shape stays
      // UNCHECKED (the #264 sibling-side residual).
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
   * The round-7 sibling-side clause-kind check: every UNQUALIFIED name
   * in the sibling's kind-paired supertype clause that RESOLVES in the
   * declared universe must be an INTERFACE — a resolved class is javac
   * "interface expected here" (probes30 P1/P2) and errors the whole CU.
   * ABSTAINING or unresolvable names are IGNORED (they may be legal
   * classpath interfaces — the over-decline guard; the #264
   * sibling-side residual). QUALIFIED and `$`-spelled names abstain in
   * the resolver (T-4 boundary) and are ignored with them.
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
    // #368 item-4 FACTS-FIRST: clean-name entries replace the token
    // slice (an annotated entry would ride the classpath guard while
    // javac carries the resolvable name); the kind-paired clause of
    // EVERY kind reads the implements entries (probe §3.9). UNEXTRACTABLE
    // entries keep the classpath ignore; textual arm is the R3 fallback.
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
   * The D3-T2 resolution gate: true when the sibling's MATCHED CLAUSE
   * TOKEN resolves (at the sibling's level, the walk entry's guard set)
   * to THE SEALED DECLARATION, or ABSTAINS (fail-closed — keep
   * flipping); false when it resolves to a DIFFERENT declaration or
   * confidently to nothing (the classpath shape). The token actually
   * matched in the clause is resolved — simple OR qualified (a
   * QUALIFIED token abstains in the resolver, T-4 boundary, and flips,
   * closing the synthesis round's window). The resolution context
   * matches the clause the sibling used (siblingNamingKind pairing):
   * a class sibling IMPLEMENTING an interface superclass resolves
   * through the implements-context variant — the kind gate must not
   * abstain the LEGAL class↔interface binding.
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
   * The clause token that names the sealed superclass in one sibling's
   * header (the D3-T2 matched-spelling extract): the simple or the
   * qualified spelling, whichever appears in the kind-paired clause;
   * NULL when neither is extractable. #368 item-6 receipt (Minor 2):
   * {@code superIsInterface} is computed from the SIBLING's kind, so a
   * class sibling's clause is always "extends" and an implements
   * naming extracts NULL (fail-closed). The facts arm mirrors it
   * exactly — parity over quirk; the head-qualification revisit is
   * T-6 territory (PR #367).
   */
  private static String matchedClauseToken(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo sibling,
      String superSimpleName, String superDotted) {
    // #368 item-5 FACTS-FIRST: kind-paired clause ENTRIES replace the
    // token slice (the interface representation fact applies);
    // textual arm is the R3 fallback.
    PermitsAstIndex.TypeFacts facts = parsedFactsAt(file,
        sibling.start());
    if (facts != null) {
      // recall pass's uniform-gate fix: a parse error INSIDE the
      // header window makes its clause reads malformed (plan §4) —
      // this arm was the one without it. Null is the fail-closed arm.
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
   * The SIBLING-sweep spelling check (fresh-eyes finding 1, PMD-forced
   * extraction over {@link #namesInClause}): the simple name, the FQN,
   * AND the PACKAGE-RELATIVE spelling (the legal `extends Top.Base`
   * form — without it a plain subclass of a NESTED sealed declaration
   * was invisible to both sweeps).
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
   * The EXPLICIT permits clause (PMD-forced extraction): the entries
   * match by DECLARATION IDENTITY (CodeRabbit r8 — each entry resolved
   * in the SUPERCLASS's scope) and the list rejects DUPLICATE entries
   * by resolved identity (round 11: `permits Usage, demo.Usage` is
   * "invalid permits clause") — ENTRY-level dedup, DISTINCT from the
   * round-7 D5-2 CANDIDATE-level uniqueness.
   */
  private static boolean permitsListAdmits(SourceMetadataScanner scanner,
      List<String> permitted, String level,
      SourceMetadataScannerState.SourceFile file, ResolvedType resolved,
      Set<String> inProgress) {
    String pkg = file.packageName();
    String packagePrefix = pkg.isBlank() ? "" : pkg + ".";
    List<String> enclosingRenders = enclosingRendersOf(resolved);
    // r11 duplicate discipline by DECLARATION IDENTITY (CodeRabbit
    // r2, probes19-i3: `permits Top.Usage, demo.Top.Usage` resolve to
    // ONE declaration and javac rejects — "must not contain
    // duplicates"); the string-keyed form missed the alias.
    Set<String> resolvedIdentities = new HashSet<>();
    boolean anyMatch = false;
    for (String entry : permitted) {
      if (permitsEntryMatches(file, level, packagePrefix,
          enclosingRenders, entry)) {
        anyMatch = true;
      }
      String topLevel = entry.indexOf('.') >= 0
          ? entry : packagePrefix + entry;
      // CodeRabbit r13: every entry must resolve to a DIRECT SUBTYPE
      // (r13-b: "invalid permits clause" on an unrelated or
      // unresolvable entry — fail-closed).
      String identity = permitsEntryIdentity(scanner, file, resolved,
          topLevel, enclosingRenders, entry, inProgress);
      if (identity == null || !resolvedIdentities.add(identity)) {
        return false;
      }
    }
    return anyMatch;
  }

  /**
   * The bounded modifier PREFIX before a declaration start (round-10/12
   * receipt: the modifiers live before the class keyword;
   * headerAtDeclaration never sees them). Offset-preserving on the
   * structural source. The boundary set is the STRUCTURAL delimiters
   * ONLY (`}`, `{`, `;`) — the newline candidate was DROPPED
   * (CodeRabbit r1 on #365: `final\nclass X` compiles, probes18); the
   * previous declaration's closing brace bounds its modifiers (no
   * bleed, probes18 control). The boundaries are computed over the
   * FULLY MASKED source (stripComments → maskStringLiterals →
   * maskAnnotationArguments, all offset-preserving) so an annotation
   * ARGUMENT naming a contextual keyword (`@Mark(sealed = 1)`,
   * probes22-t6) never reads as a modifier and an annotation-ARRAY
   * brace (probes25-t6b) never cuts the window. The returned window is
   * the masked text.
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
   * fallback signal (the textual path keeps serving unparseable
   * units, implicit-class compact files, and containment-guard
   * fallbacks). Package-private for the hierarchy predicate's
   * facts-first arms (OCR r3 fold).
   */
  static PermitsAstIndex.TypeFacts parsedFactsAt(
      SourceMetadataScannerState.SourceFile file, int declarationStart) {
    return SourceMetadataScannerFileExtracts.of(file)
        .typeDeclarationAuthority().factsByStart().get(declarationStart);
  }

  /** True when the header declares a sealed type (the modifier). */
  static boolean superclassIsSealed(
      SourceMetadataScannerState.SourceFile file, int declarationStart) {
    // #368 item-3: the sealed flag is STRUCTURAL (ModifiersTree —
    // unicode-escaped spellings parse with the flag; the spaced
    // `non - sealed` form parses WITHOUT it); textual regex is the
    // R3 fallback.
    PermitsAstIndex.TypeFacts facts = parsedFactsAt(file,
        declarationStart);
    if (facts != null) {
      return facts.sealed();
    }
    // #351 item-5 hyphen-aware boundary (R351-F7b): a `-` before
    // `sealed` blocks the match — the `sealed` inside `non-sealed`
    // never reads as the modifier. The spaced `non - sealed` shape
    // stays token-locally indistinguishable — the registered #264
    // residual (over-acceptance on javac-rejected source).
    java.util.regex.Pattern word =
        java.util.regex.Pattern.compile(
            "(?<![\\p{javaJavaIdentifierPart}-])sealed"
                + "(?![\\p{javaJavaIdentifierPart}])");
    return word.matcher(commentStrippedPrefix(file, declarationStart))
        .find();
  }

  /**
   * True when the resolved superclass's declaration prefix carries the
   * {@code final} modifier (#351 item 10 / B1): a final CLASS
   * superclass makes every extends clause over it error-typed (javac:
   * "cannot inherit from final Base", R351-10) — reject, never a
   * SHADOWED over the error-typed CU. Same declarationPrefix + mask
   * discipline as {@link #superclassIsSealed} (comments, literals, and
   * annotation arguments masked; identifier boundaries; case-
   * sensitive). RECEIPTED over-accept (round-3 finding 3): the
   * walk-edge consult also sees implements-ONLY first names — a final
   * target there is javac-rejected source anyway, so the abstention
   * is the safe direction.
   */
  static boolean superclassIsFinal(
      SourceMetadataScannerState.SourceFile file, int declarationStart) {
    // #368 item-3: the final flag is STRUCTURAL (the declared
    // modifiers; implicit-final semantics stay out of this read in
    // both arms).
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
   * True when the extending declaration is LOCAL or locally enclosed
   * (no canonical name, JLS 6.7; CodeRabbit r13 receipt: both are
   * barred from extending a sealed class). #351 item 20 / B9: the
   * declaration is located by its UNIQUE render match — ambiguous (a
   * literal-$ render collision) or missing reads TRUE (fail-closed:
   * the caller consumes this inside an ADMIT condition, so true
   * rejects — never a wrong first-match admission).
   */
  private static boolean extendingDeclarationIsLocallyEnclosed(
      SourceMetadataScannerState.SourceFile file, String level) {
    SourceMetadataScannerState.TypeInfo declaration =
        uniqueRenderDeclaration(file, level);
    if (declaration == null) {
      return true;
    }
    // #368 item-4: the parsed locallyEnclosed fact replaces the
    // textual walk; textual arm is the R3 fallback.
    PermitsAstIndex.TypeFacts facts = parsedFactsAt(file,
        declaration.start());
    if (facts != null) {
      return facts.locallyEnclosed();
    }
    return locallyEnclosed(file, declaration);
  }

  /**
   * The UNIQUE declaration rendering to the level (#351 item 20 / B9):
   * the first-render-match readers' positional replacement — NULL on
   * missing or AMBIGUOUS (a local's {@code $}-ordinal render colliding
   * with a literal-{@code $} top-level name); every caller fails closed
   * by its per-reader polarity.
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
   * non-sealed (JLS 8.1.6, round-10 receipt); interfaces require
   * sealed or non-sealed (`final` is javac-rejected, JLS 9.1.1.4,
   * round-27 narrowing); record and enum entries carry implicit final
   * (R351-3) and read TRUE unconditionally. The declaration's start
   * is the kind KEYWORD — the modifiers live in the bounded PREFIX
   * before it (round-10 debug receipt). #351 item 20 / B9: UNIQUE
   * render match — ambiguous or missing reads FALSE (fail-closed).
   */
  private static boolean extendingDeclarationHasSealedModifier(
      SourceMetadataScannerState.SourceFile file, String level) {
    SourceMetadataScannerState.TypeInfo declaration =
        uniqueRenderDeclaration(file, level);
    if (declaration == null) {
      return false;
    }
    // #368 item-3: the modifier is STRUCTURAL (ModifiersTree flags —
    // the spaced `non - sealed` form carries NONE of them, closing
    // the #264 token-local residual as a principled fail-closed).
    // round-27 kind matrix (5052243161): final is a sealed-hierarchy
    // modifier for CLASSES only — a direct SUBINTERFACE of a sealed
    // interface requires sealed or non-sealed (JLS 9.1.1.4, probed);
    // RECORD/ENUM carry implicit final (R351-3; plain record/enum
    // subtypes need no modifier — explicit final is legal-redundant
    // on records, illegal on enums — probed) and mirror
    // permitsEntryCarriesRequiredModifier's per-kind matrix; kind()
    // spells @interface as "interface" (the sibling's mapping).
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
   * The DECLARATION IDENTITY one permits entry resolves to (round-2
   * rework of the boolean form, probes19-i3): a direct subtype of the
   * sealed superclass — a CLASS entry's header checks BOTH extends and
   * implements (a sealed INTERFACE's permits list admits class
   * implementors, r15-2); an INTERFACE entry checks extends, with the
   * KIND PAIRING of the superclass (R351-F4). The entry resolves against
   * the DECLARED universe — the same file first, then the same-package
   * walked sources (explicit permits are cross-file, r15-1). Each
   * resolved permitted CLASS must carry the sealed-hierarchy modifier
   * (r15-3). Returns the matched declaration's identity key
   * (file path + start), or NULL — an unresolvable entry or a rejected
   * direct-subtype check fails closed, and the caller rejects DUPLICATE
   * identities.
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
    // D5-2 candidate discipline (CodeRabbit r7, #4994754622): a
    // MATCHED candidate that fails validation REJECTS the entry —
    // never skipped in favor of a later match — and a SECOND
    // render-matching candidate rejects too ("duplicate class",
    // probes30 R351-R7-2). The top-level/member render pair is not
    // scope-resolved: two matches fail CLOSED (the #264
    // member-shadow residual).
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
   * One permits entry's candidate SPELLING match (PMD-forced
   * extraction): the qualified two-form rule (round-4 probe matrix —
   * the candidate's DOTTED FORM or that form minus its package
   * prefix; a literal `$` preserved, R351-A7a/b/c) or the unqualified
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
   * One MATCHED permits entry's VALIDATED identity (PMD-forced
   * extraction): the kind-paired supertype read, the modifier gate,
   * the D3-T4 identity resolution, and the D3-T3 accessibility gate;
   * NULL rejects (fail-closed — the D5-2 candidate discipline lives
   * in the caller's LOOP).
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
    // #368 item-5 FACTS-FIRST: the candidate's kind-paired clause
    // entries replace the token slice (an annotated/escaped naming
    // validates the entry); a parse error inside the candidate's
    // header window makes its clause reads malformed (plan §4,
    // fail-closed). Textual arm is the R3 fallback.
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
      // OCR pass-9 fold: the matched token is computed ONCE — the
      // second call could only return null the first already
      // rejected (the former null-fallback was dead code).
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
    // D3-T3 accessibility gate (probes19-i2: a PRIVATE member entry
    // draws "Top.Usage has private access"): the entry must be
    // accessible from the sealed declaration's package. RESIDUAL
    // (#264): a sealed declaration NESTED in the same enclosing class
    // as a private member entry is javac-accessible but unmodeled.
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
   * The D3-T4 identity gate (probes21-t4; PMD-forced extraction): the
   * candidate's MATCHED CLAUSE TOKEN (round-7 D5-3 carry, #4994754626 —
   * never a synthesized simple name) resolves and the hit must BE the
   * sealed declaration. UNQUALIFIED tokens keep the
   * {@code fullUniverseTypeFile} consult at the CANDIDATE's level
   * (probes30 R351-R7-3b); QUALIFIED tokens resolve through the
   * two-form render walk ({@link #qualifiedSupertypeIdentity}) — zero
   * or ambiguous matches reject (r13-b precedent). The #264 T-4
   * qualified-spelling family residual narrows to the walk-edge
   * consults. The resolution context matches the clause used: an
   * implements naming resolves through the implements-context variant.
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
   * two-form render rule over the WALKED universe — a declaration
   * matches iff the token equals its DOTTED FORM (nesting joins become
   * dots, the literal `$` preserved) or that form minus its package
   * prefix; a UNIQUE match resolves, zero or two reject (fail-closed —
   * two renders of one spelling are javac "duplicate class").
   * Locally-enclosed and anonymous-body declarations never resolve a
   * qualified token. OWNER-RULED IN-FILE HEAD CHECK (CodeRabbit r3 on
   * PR #381): when the token's first segment names a type declared in
   * the candidate's OWN FILE, the JLS 6.5.2 lexical scope shadows the
   * package — the PACKAGE-qualified match must NOT fire; the
   * TYPE-QUALIFIED interpretation survives (round-6 refinement,
   * r5021599090: the token equal to the target's PACKAGE-RELATIVE
   * dotted form in the candidate's own file binds the head to the
   * in-file type — SURVIVING when the head resolves, from the
   * candidate's enclosing scope, to that enclosure (round-7
   * {@link #headResolvesToTargetEnclosure}); in the UNNAMED package
   * dotted == relative, the single render IS the type-qualified one).
   * Full JLS 6.5.2 scope resolution stays T-6 territory (the #264
   * residual).
   */
  private static ResolvedType qualifiedSupertypeIdentity(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile candidateFile,
      SourceMetadataScannerState.TypeInfo candidateType,
      String token) {
    List<ResolvedType> matches = new ArrayList<>();
    // Whether the (unique) match's render is the PACKAGE-RELATIVE form
    // — the round-6 allowance's carrier. In the UNNAMED package the
    // two forms coincide (dotted == relative), so the dotted-branch
    // match carries it too (CR6b fresh-eyes receipt).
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
          // fresh-eyes MAJOR (round-6 sibling cell): in the UNNAMED
          // package the dotted-branch match IS the type-qualified
          // render.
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
      // In-file head shadows the package: the PACKAGE-qualified
      // interpretation must not fire; the TYPE-QUALIFIED one survives
      // (round-6 allowance + round-7 refinement, 5022524614: the head
      // must resolve, FROM THE CANDIDATE'S ENCLOSING SCOPE, to the
      // matched target's enclosing type — a shadowing member named as
      // the head at any enclosing level kills the allowance).
      return null;
    }
    return matches.get(0);
  }

  /**
   * The round-7 scope-resolution refinement of the round-6 allowance:
   * true when the qualified token's head, resolved from the CANDIDATE'S
   * ENCLOSING SCOPE, is the matched target's enclosing type — the
   * TYPE-QUALIFIED interpretation. A member type named as the head at
   * any enclosing level shadows the outer name (JLS 6.4.1); the
   * candidate's own members are NOT in scope in its own header (F2
   * probe). The enclosing-level walk is POSITIONAL (never render-
   * string {@code $}-stripping). With no enclosing-level shadow, the
   * head must resolve to a same-file TOP-LEVEL declaration named head
   * that positionally encloses the match (recall-run fail-closed
   * check). Cross-file matches decline (the round-6 same-file
   * conjunct). Full JLS 6.5.2/6.4.1 resolution stays T-6 territory
   * (the #264-family residual).
   */
  private static boolean headResolvesToTargetEnclosure(
      SourceMetadataScannerState.SourceFile candidateFile,
      SourceMetadataScannerState.TypeInfo candidateType,
      ResolvedType match, String token) {
    if (!samePhysicalFile(match.file(), candidateFile)) {
      // round-6 same-file conjunct: the cross-file relative-form match
      // never rides the allowance.
      return false;
    }
    int firstDot = token.indexOf('.');
    if (firstDot <= 0) {
      return false;
    }
    String head = token.substring(0, firstDot);
    // POSITIONAL enclosing-level walk (fresh-eyes F1): innermost
    // first; the candidate's own level is never walked (its members
    // are not in scope in its own header — F2 probe).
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
    // recall-run FAIL-CLOSED fix: the former fall-through granted the
    // allowance without verifying a TOP-LEVEL head exists at all — a
    // head-named type nested only inside a SIBLING is NOT in scope
    // (the fail-open direction). The allowance now requires the
    // top-level, non-locally-enclosed head that POSITIONALLY ENCLOSES
    // the match.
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
    // recall pass's scope fix: a locally-enclosed or
    // anonymous-body-contained type named like the head is NOT in
    // lexical scope at a class header (JLS 6.4.1/6.5.2) — a
    // coincidental local name must not trigger the fail-closed
    // abstain over a shape javac binds to the package interpretation.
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
   * simple, dotted, package-relative, or declared literal-`$` spelling;
   * the simple name is the defensive fallback (the header gate already
   * passed).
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
   * The permits-entry MODIFIER gate (PMD-forced extraction): a CLASS
   * entry must carry final, sealed, or non-sealed (r15-3); an
   * INTERFACE entry must carry sealed or non-sealed (#351 item 2,
   * JLS 9.1.1.2, R351-2 — `final` is illegal on interfaces);
   * RECORD/ENUM entries carry implicit final (R351-3) and need no
   * prefix modifier. The hyphen-aware boundary (item 5's sibling
   * sweep) BLOCKS the `sealed` inside `non-sealed`/`xnon-sealed`;
   * the whole-token `non-sealed` alternative matches itself. The
   * prefix is comment-stripped (fresh-eyes HIGH-2).
   */
  private static boolean permitsEntryCarriesRequiredModifier(
      SourceMetadataScannerState.SourceFile candidate,
      SourceMetadataScannerState.TypeInfo type) {
    // #368 item-3: the required modifier is STRUCTURAL (sealed,
    // non-sealed, final flags; RECORD/ENUM carry implicit final,
    // R351-3, and stay modifier-free in BOTH reads).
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
    // Hyphen-aware boundary (#351 item-5 sibling sweep, round-4 F6):
    // a `-` before the modifier blocks the inner-`sealed` match;
    // `non - sealed` is the #264 token-local residual.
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
   * modifier prefix of one declaration (fresh-eyes HIGH-2 +
   * D3-T6/T7 merge): {@link #declarationPrefix} already applies the
   * full mask chain internally — this is the delegation seam the six
   * modifier reads share.
   */
  static String commentStrippedPrefix(
      SourceMetadataScannerState.SourceFile file, int declarationStart) {
    return declarationPrefix(file, declarationStart);
  }

  /**
   * The release-25 COMPACT-UNIT gate (#351 item 16 / B5): a compact
   * source file's depth-zero members belong to its implicit class and
   * have NO simple-name or canonical standing in sibling compilation
   * units (JEP 512; i16c receipt: "cannot find symbol") — every WBU
   * cross-file scan that counts top-level declarations excludes them.
   * CROSS-FILE ONLY: a compact unit's OWN members stay admitted at the
   * same-CU rung (i16-sameCU receipt). The shape only arises in the
   * unnamed package for the package-equality scans; the
   * dotted/qualified arms iterate all walked sources UNFILTERED.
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
   * in a KIND-COMPATIBLE pairing (round-4 F4 gate, closing a
   * pre-existing FALSE DEFINITE): CLASS/RECORD/ENUM entries name it in
   * `implements` over an interface superclass (R351-3) and `extends`
   * over a class one; INTERFACE entries in `extends` over an interface
   * superclass only. Every other pairing is javac error-typed and
   * rejects (R351-F4a/b, R351-F5). The header is comment-stripped
   * (fresh-eyes HIGH-4). The #365 round-6 gate (#4994445953): a
   * RECORD/ENUM header reading `extends` over a CLASS superclass is
   * PARSE-ILLEGAL (R351-3ctl) — the extends arm requires kind ==
   * class (VERIFIED-NO-REPRODUCE: the rung's own kind gate abstained
   * one gate deeper; cell 40 pins both). Round-7 D5-3 spelling set
   * (#4994754626): the token may name the declaration by SIMPLE,
   * DOTTED, PACKAGE-RELATIVE (probes30 P4), or DECLARED literal-`$`
   * spelling (probes30 P5); the matched token carries into the
   * identity resolution via {@link #supertypeClauseKeyword}.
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
   * (round-7 D5-3 single source): INTERFACE entry reads `extends` over
   * an interface superclass; RECORD/ENUM reads `implements` over an
   * interface superclass (a superclass `extends` is parse-illegal,
   * R351-3ctl); CLASS reads `implements` over an interface and
   * `extends` over a class. Every other pairing is javac error-typed
   * (round-4 F4) and returns NULL.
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
   * True when one keyword clause's names contain either spelling. The
   * clause end is the body brace, a positional permits clause, or the
   * header end — the EXTENDS-only malformed-order logic of
   * {@link #clauseEnd} does not apply to implements (round-15 debug
   * receipt). #351 item-4 cap: the EXTENDS slice ALSO ends at the
   * top-level `implements` keyword (else it would swallow "Base
   * implements Flag" as one token, R351-A4b over-decline). EXTENDS-ARM-
   * ONLY (round-1 finding-9): the implements read must NOT self-cap;
   * a malformed order yields an empty capped slice — the entry rejects
   * fail-closed. The slicing lives in {@link #namesInClauseTokens}.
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
   * The cyclic guard's back-edge name reader (CodeRabbit r1 parsed read,
   * PMD-forced extraction): the resolved superclass's direct extends
   * names, FOLDED (an escaped spelling — {@code \u0065xtends},
   * {@code Us\u0061ge} — is real to javac but invisible to the tokenized
   * read; the RED receipt). NULL means the malformed-header ABSTAIN
   * (fail-closed). The javac representation fact applies (an interface
   * superclass's extends rides the implements entries). The tokenized
   * read is the R3 fallback.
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
   * level back (the DIRECT cyclic pair — CodeRabbit r6 on #349; javac
   * "cyclic inheritance", r6-1): the pair must be same-file. #351
   * item-15 IDENTITY consult: only a back-edge name EQUALING the
   * occurrence's simple name triggers resolution (R351-A8
   * mass-over-decline trap); a matching name resolves through the
   * full-universe consult at the SUPERCLASS's level and the hit's
   * (file, declarationStart) compares against the occurrence's; an
   * abstaining or unresolvable matching name fails CLOSED (R351-A8b).
   * Checked across EVERY direct name (round 11, r11-8); since R13-3
   * (thread 5009206418, PLAN-321 §29.3/§29.5) QUALIFIED back-edge
   * spellings resolve through the tri-state mapping — abstain cyclic,
   * noneOf not-cyclic, hit cyclic iff same-file and
   * declarationStart-identical.
   */
  /**
   * The qualified back-edge consult for ONE name (REFACTOR-pass
   * extraction of the round-16/18/20 folds): the canonical tri-state,
   * the SUPERCLASS-level scoped consult (5023540997), the binary-FOUND
   * carve-out (5025386917), the kind pairing, the retry-on-miss gate
   * (5023541010), and the scoped identity (5025386929). True =
   * cyclic/retain; false = provably not a cycle (continue).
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
    // round-20 (thread 5023540997): the SUPERCLASS's scope — the
    // back-edge names resolve in ITS scope; the occurrence's type
    // parameters must not apply to them.
    TypeResolution scopedBackEdge = fullUniverseTypeFile(scanner,
        file, resolved.declaredName(), name, inProgress);
    if (scopedBackEdge.abstain()) {
      // round-20 (thread 5025386917): a FOUND binary after a source
      // miss in a healthy universe is provably NOT the occurrence —
      // not a cycle; UNREADABLE keeps the abstention (fail-closed).
      // round-23 T4 (5028685617): the carve-out is a RESOLUTION-MISS
      // abstention only — a TYPE-PARAMETER traced abstention is an
      // error-typed site and stands.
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
      // round-20 (thread 5023541010): the retry runs ONLY on an
      // original scoped MISS — a resolved original keeps its target.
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
      // Retry noneOf: the classpath-qualified back edge — provably
      // not the occurrence; the verdict is unchanged.
      return false;
    }
    // round-20 (thread 5025386929, the main identity):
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
   * The round-23 T4 pre-guard (5028685617): whether an abstaining
   * back-edge consult's abstention TRACES to the TYPE-PARAMETER guard —
   * the head names the level's own type-parameter clause (probed
   * r23t4-1/2; the same
   * {@link #spellingNamesLevelTypeParameter} predicate the guard
   * uses). The binary-FOUND carve-out's contract is a RESOLUTION-MISS
   * abstention; a TYPE-PARAMETER abstention is an error-typed site the
   * binary probe says nothing about — the abstention stands
   * (fail-closed); the unestablishable-clause arm retains likewise.
   * Fix-shape receipt: a reason/cause field on {@code TypeResolution}
   * would touch all 60 {@code abstainOf()} call sites (mid-review
   * contract change) — receipted as a follow-up; this pre-guard
   * narrows the KNOWN hole. RESIDUAL: other scoped abstention reasons
   * keep the existing binary-FOUND discipline.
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
    // CodeRabbit r1 parsed back-edge read (PR #381, extracted into
    // backEdgeNames): escaped spellings are real to javac but
    // invisible to the tokenized read (RED receipt); NULL means the
    // malformed-header ABSTAIN.
    List<String> names = backEdgeNames(resolved);
    if (names == null) {
      return true;
    }
    // CodeRabbit r11: the back edge is checked across EVERY direct
    // name (r11-8). round-16 fold (5009969273, PLAN-321 §32) + #381
    // merge: the QUALIFIED-EDGE scan runs UNCONDITIONALLY, hoisted
    // before the simple-name check — a MIXED clause must not bypass
    // it. round-18 (5020841265): the kind gate consults the
    // SCOPE-RESOLVED target; an in-scope ABSTAIN retains
    // (fail-closed), a scope MISS falls back to the canonical target.
    // R17-5/A2 reject semantics (return true); the R15-2
    // package-relative retry carries the same discipline.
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
    // fresh-eyes finding 2: the kind gate validates EVERY resolved
    // name on the back-edge clause, not only the occurrence-named one.
    // round-7 #4994754629: the tail resolves through the
    // IMPLEMENTS-CONTEXT consult (kind gate skipped there) and the
    // kind is checked HERE (probes30 P8). Unresolvable tails stay
    // unchecked — the #264 residual.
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
   * arm-2 abstain-guard): a full spelling that resolves NOWHERE over
   * a real first segment is javac-error-typed ("package X does not
   * exist") — never the classpath artifact.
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
      // recall-run dead-disjunct removal: the third test was
      // unreachable (firstSegment contains no dot); the first two
      // disjuncts carry the full semantics.
      if (walkedPackage.equals(firstSegment)
          || walkedPackage.startsWith(firstSegment + ".")) {
        return true;
      }
    }
    return false;
  }

  /**
   * The E2 fold's inherited-head spelling (thread 4995385584): the
   * superclass-qualified spelling for a head the prefix INHERITS —
   * single level: the prefix's extends target resolves, and a member
   * type of the head's name declared on it yields the
   * superclass-declared-name + "." + head spelling. NULL when the
   * prefix has no resolvable superclass, the superclass is
   * unresolvable (the inconclusive shape), or the head is not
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
    // recall-8 inconclusive rule (the E2 arm-2 twin): an UNRESOLVABLE
    // or abstaining superclass makes the CU error-typed — never a
    // clean miss; the caller ABSTAINS.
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
      // recall-10 dotted-spelling fix (OCR MEDIUM): declaredName() is
      // the $-joined render while resolveDottedResolution parses
      // DOTTED spellings (typeContainingJoins discipline); the
      // member's OWN dotted form is the resolvable spelling.
      SourceMetadataScannerState.TypeInfo member = members.get(0);
      String memberDotted = dottedFormOf(superclass.file(), member);
      int lastDot = memberDotted.lastIndexOf('.');
      // exit-run dead-code receipt: lastDot <= 0 is unreachable —
      // dottedFormOf always renders the member's ENCLOSING chain.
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
   * The back-edge OCCURRENCE-IDENTITY loop (PMD-forced extraction):
   * each name EQUALING the occurrence's simple name resolves through
   * the full-universe consult; a null hit fails CLOSED (R351-A8b), a
   * same-(file, declarationStart) hit is the DIRECT cycle (r6-1), and
   * a kind-incompatible resolved hit is error-typed (D3-T8 kind gate,
   * probes25-t8a) — each returns true; a hit resolving to a DIFFERENT
   * declaration is javac-correctly not-cyclic (R351-A8).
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
      // D3-T8 kind gate (probes25-t8a): an incompatible pairing on
      // the back edge is error-typed and rejects even though the
      // identity differs (kind-compatible control: probes25-t8b).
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
   * The CROSS-CU binary-name collision (CodeRabbit r6+r8 on #349): a
   * same-package declaration in ANOTHER file rendering to the match
   * FQN ("duplicate class", r6-2) — always abstains. Round-8 perf:
   * other packages skip the walk; the render comparison prunes before
   * the locallyEnclosed scan; locals are skipped (javac renames their
   * binary forms).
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
   * occurrence over a SIZE-ONE declaration chain (#351 item 19 / B8):
   * declared before the occurrence, its immediately enclosing block
   * still open there (the B2 switch-group cap composes). Only size-one
   * chains reach this check — multi-level chains are the band guards'
   * territory. Chain levels are excluded (the own-name candidate is
   * never a sibling shadow). A NULL chain — unreachable here by
   * consult order (HIGH-2 receipt) — reads as no shadow.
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
   * ({@link #walkedSources} — a declared-but-unselected root resolves
   * too, cell-8 semantic pinned by cell 29): any declaration position,
   * unique match (duplicates ABSTAIN, R11-2). The occurrence's own
   * file stays EXCLUDED — the fallback BELOW the same-CU rung (#346).
   * NULL-CHAIN RECEIPT (implementation round HIGH-2): the chain
   * dereference in the kind gate is safe by CONSULT ORDER — the
   * lexical rung abstains a null chain first; a reordering must
   * re-establish that.
   */
  /**
   * The round-5 F-cr5-1 discriminator (PLAN-321 §21.1): whether an (a)
   * head HIT was minted by the same-package-unique rung — a
   * count-based mint whose uniqueness the health gate must trust.
   * IDENTITY, never EXISTENCE: the hit must EQUAL a
   * {@code samePackageTopLevelDeclarations} match. The import
   * provenances are excluded EXPLICITLY: a single-type import of the
   * head (JLS 6.4.1 — the ladder returns at the import rung BEFORE
   * the same-package rung) and a resolved single-static type import
   * likewise prove the mint import-based (GROUP D contract).
   */
  private static boolean samePackageUniqueHeadMint(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file,
      String head, ResolvedType hit, Set<String> inProgress) {
    boolean identityMatch = false;
    for (DeclarationMatch match
        : samePackageTopLevelDeclarations(scanner, file, head)) {
      // round-15 OCR fold (#8): real-path identity — samePhysicalFile,
      // never a raw Path.equals (an aliased root would miss the match
      // in the fail-open direction).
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
    // KIND gate (CodeRabbit r5 sibling sweep): the same-CU rung's
    // pairing rule — skipped in the D3 implements-context variant; an
    // unresolvable occurrence level still abstains. The FINAL gate
    // (#351 item 10) shares the skip.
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
   * The COUNT-EXPOSING tri-state twin of {@link #resolveDotted} (T-6,
   * #321 — round-2 N1 fold): the conflating {@code null} for BOTH
   * duplicates and misses erased the R19-1 ordering (duplicates must
   * abstain BEFORE any binary consult). Duplicates ⇒ the TERMINAL
   * abstention; one match ⇒ the hit; none ⇒ the provable miss. R6-3
   * fold (PLAN-321 §22.3): duplicates include the TYPE-BEARING
   * PROPER PREFIXES — a duplicate declaration of any prefix is
   * javac-error-typed for every leaf outcome, so the prefix's
   * abstention PROPAGATES before the leaf is accepted.
   */
  static TypeResolution resolveDottedResolution(
      SourceMetadataScanner scanner, String dotted) {
    // R6-3 fold (thread 4996439511, PLAN-321 §22.3): the TYPE-BEARING
    // PROPER-PREFIX consult — a duplicate prefix declaration makes the
    // site javac-error-typed for EVERY leaf outcome (a leaf HIT would
    // be a fabricated binding; a noneOf a fabricated PROVEN absence).
    // R7-3 (thread 5001444528) made it ITERATIVE: every proper
    // prefix, shortest to longest, through the non-recursive
    // single-level helper — the SAME abstention set with ZERO added
    // stack frames (the :95 overflow precedent). The full-spelling
    // duplicate check is unchanged.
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
   * DECLARATION CONTAINMENT CHAIN — each level's identifier VERBATIM
   * (a literal {@code $} preserved), only the nesting JOINS become
   * dots. The {@code $}-form is internal — a source
   * {@code Outer$Base} never names the nested {@code Outer.Base}
   * (P18 javac receipt).
   */
  private static String dottedFormOf(
      SourceMetadataScannerState.SourceFile file,
      SourceMetadataScannerState.TypeInfo type) {
    // #368 item-5: the parsed DOTTED name replaces the textual
    // containment chain; textual arm is the R3 fallback.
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
