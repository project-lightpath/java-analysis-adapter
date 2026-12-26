package com.projectlightpath.analysis.java;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import com.projectlightpath.analysis.java.SourceMetadataScannerState.AnonymousType;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.MethodInfo;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.SourceFile;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.TypeInfo;

/**
 * Per-file extracts reused across one analysis run.
 *
 * <p>The reflection and framework scans ask the same questions about the same
 * file many times. Recomputing a whole-file literal mask, a brace-depth scan or
 * a field extent per question made extraction quadratic in the number of call
 * sites (issue #11). This holder computes each extract once per file.
 *
 * <p>Freshness: an entry is reused only while the file's raw source is
 * unchanged (exact string equality after an identity fast path). The structural
 * source is a deterministic function of the raw source, so unchanged files
 * reuse their extracts across scanners in one JVM while any edit forces a
 * rebuild.
 *
 * <p>Retention: the value deliberately holds no {@link SourceFile} and no
 * {@link Path}, so it never keeps its own weak key reachable, and the entry
 * becomes collectible together with the scan's {@code SourceFile}s. Besides
 * the raw-source reference used only as a reuse identity, it holds derived
 * data. Callers that need file identity (source text, line numbers, offset
 * lookups) pass their {@code SourceFile} to the accessor.
 *
 * <p>Scope: the map is static, keyed by path, and correct under parallel scans
 * (fill is one synchronized get-validate-put; lazy slots synchronize on the
 * holder). Two scans reading the same path with <em>different</em> content
 * replace each other's entry, so they recompute rather than serve stale data.
 * Construction runs inside the cache lock, so first touch of different files
 * serializes; that keeps fill atomic and is free for the single-threaded
 * scanner.
 *
 * <p>Both the raw and the structural source identity must match for reuse.
 * Extraction copies text and line numbers out of the raw source, so a
 * structural match alone is not enough.
 */
final class SourceMetadataScannerFileExtracts {
  private static final Map<Path, SourceMetadataScannerFileExtracts> CACHE =
      Collections.synchronizedMap(new WeakHashMap<>());

  /** Field declaration captured once per file for visibility lookups. */
  record FieldCandidate(
      int fieldOffset,
      String sharedType,
      String declarators,
      String declaration,
      String fieldOwner) {}

  /** Field declaration captured once per file for initializer attribution. */
  record InitializerField(
      int matchStart, int equalsOffset, int end, int line, String name, String declaration) {}

  private final String rawSource;
  private final boolean implicitClass;
  private final String unitName;
  private final String structuralSource;
  private final String literalMaskedSource;
  private final int[] bracePositions;
  private final int[] braceDepths;
  private final Map<Integer, Integer> fieldInitializerEnds = new HashMap<>();
  private String declarationMaskedSource;
  private List<TypeInfo> typeDeclarations;
  private PermitsTypeDeclarations.Authority typeDeclarationAuthority;
  private List<MethodInfo> methods;
  private List<MethodInfo> constructors;
  private List<AnonymousType> anonymousTypes;
  private List<InitializerField> initializerFields;
  private List<FieldCandidate> fieldCandidates;
  private List<String> importedNames;
  private Set<String> onDemandImportPackages;
  private volatile int[] importTokenPositions;

  /** The coverage verdict's memo (the O(tokens x facts) loop runs once
   *  per facts identity, not per consult — the third re-derivation). */
  private volatile CoverageMemo importCoverageMemo;

  /** The memoized coverage verdict, keyed by the facts list identity. */
  private record CoverageMemo(List<PermitsAstIndex.ImportFact> facts,
      List<PermitsAstIndex.ImportFact> verdict) {}

  private final Map<Integer, SourceMetadataScannerTextLayer16.ContainingName> typeContaining =
      new HashMap<>();
  private final Map<Integer, MethodInfo> methodContaining = new HashMap<>();
  private Map<Integer, Integer> localOrdinals;

  private SourceMetadataScannerFileExtracts(SourceFile file) {
    this.rawSource = file.source();
    this.implicitClass = file.implicitClass();
    this.unitName = unitNameOf(file.path());
    this.structuralSource = file.structuralSource();
    this.literalMaskedSource = JavaSourceText.maskStringLiterals(structuralSource);
    List<Integer> positions = new ArrayList<>();
    List<Integer> depths = new ArrayList<>();
    int depth = 0;
    for (int index = 0; index < literalMaskedSource.length(); index++) {
      char character = literalMaskedSource.charAt(index);
      if (character == '{') {
        depth++;
      } else if (character == '}') {
        depth = Math.max(0, depth - 1);
      } else {
        continue;
      }
      positions.add(index);
      depths.add(depth);
    }
    bracePositions = positions.stream().mapToInt(Integer::intValue).toArray();
    braceDepths = depths.stream().mapToInt(Integer::intValue).toArray();
  }

  /**
   * Returns the extracts for one file, reusing the entry for this run.
   *
   * <p>A second scanner over the same roots (for example the adapter's own
   * scanner after {@code dynamicFeatures}) reads the same files again and would
   * otherwise rebuild every mask and index. Raw text equality is exact and
   * subsumes the derived text components: the structural source is a
   * deterministic function of it, and the remaining fields derive from the
   * same bytes and path. Changed content therefore always misses; unchanged
   * content reuses — EXCEPT the implicit-class routing flag (#191,
   * CodeRabbit PR #198): the same bytes route compact at release 25 and
   * normal below it, and {@code typeContaining} is mode-dependent, so the
   * flag is part of the reuse contract.
   */
  static SourceMetadataScannerFileExtracts of(SourceFile file) {
    synchronized (CACHE) {
      SourceMetadataScannerFileExtracts cached = CACHE.get(file.path());
      if (cached != null
          && cached.implicitClass == file.implicitClass()
          && cached.rawSource.equals(file.source())) {
        return cached;
      }
      SourceMetadataScannerFileExtracts created = new SourceMetadataScannerFileExtracts(file);
      CACHE.put(file.path(), created);
      return created;
    }
  }

  /** Whole-file structural source with string, char and text-block contents blanked. */
  String literalMaskedSource() {
    return literalMaskedSource;
  }

  /** Whole-file source with annotation arguments and literal contents blanked. */
  synchronized String declarationMaskedSource() {
    if (declarationMaskedSource == null) {
      // #246 item F (K131/K136): the literal mask runs BEFORE the
      // argument mask — a literal containing "@c(" could otherwise
      // desync the argument masker's delimiter walk through the rest
      // of the file (up to a later ")" inside a literal) and swallow
      // REAL method and constructor declarations (fabricated absence,
      // the incomplete-scan defect class).
      declarationMaskedSource = SourceMetadataScannerTextLayer07.maskAnnotationArguments(
          JavaSourceText.maskStringLiterals(structuralSource));
    }
    return declarationMaskedSource;
  }

  /** Brace depth over the literal-masked source before {@code index}. */
  int braceDepthAt(int index) {
    int limit = Math.min(index, literalMaskedSource.length());
    int low = 0;
    int high = bracePositions.length - 1;
    int selected = -1;
    while (low <= high) {
      int middle = (low + high) >>> 1;
      if (bracePositions[middle] < limit) {
        selected = middle;
        low = middle + 1;
      } else {
        high = middle - 1;
      }
    }
    return selected < 0 ? 0 : braceDepths[selected];
  }

  /** Memoized extent of the field initializer starting at {@code start}. */
  synchronized int fieldInitializerEnd(int start) {
    Integer cached = fieldInitializerEnds.get(start);
    if (cached != null) {
      return cached;
    }
    int end = SourceMetadataScannerTextLayer03.fieldInitializerEnd(literalMaskedSource, start);
    fieldInitializerEnds.put(start, end);
    return end;
  }

  /**
   * The #368 item-3 authority view: the declaration list actually
   * served (identical to {@link #typeDeclarations()}), whether the
   * parse-only index was made authoritative, and the parsed facts
   * keyed by declaration start. Memoized WITH the list in one pass.
   */
  synchronized PermitsTypeDeclarations.Authority typeDeclarationAuthority() {
    if (typeDeclarationAuthority == null) {
      // #368 item 2: the parse-only index is the kind/name authority,
      // fail-closed to the regex extraction (PermitsTypeDeclarations).
      // #368 item 6: the in-memory parse unit is named after the FILE
      // (the phantom-wrapper defect fix — a 25+ JVM's compact-unit
      // implicit class is named after the unit).
      typeDeclarationAuthority = PermitsTypeDeclarations.authority(
          rawSource, literalMaskedSource, implicitClass, unitName);
    }
    return typeDeclarationAuthority;
  }

  /**
   * The parse unit name of one file path: the file base name when it
   * is a valid ASCII identifier (the implicit wrapper a 25+ JVM
   * synthesizes for compact units is named after it; non-ASCII
   * identifiers would break {@code URI.create} in the in-memory file
   * object — the fresh-eyes Minor 7 receipt — and an empty base, a
   * name over 64 chars, or one starting with a digit likewise fall
   * back to the fixed name and keep the R3 routing), never the
   * retained {@link Path} (the retention contract).
   */
  private static String unitNameOf(Path path) {
    Path fileName = path == null ? null : path.getFileName();
    String name = fileName == null ? "" : fileName.toString();
    int dot = name.lastIndexOf('.');
    String base = dot > 0 ? name.substring(0, dot) : name;
    if (base.isEmpty() || base.length() > 64
        || !isAsciiIdentifier(base)) {
      return "PermitsAstIndex";
    }
    return base;
  }

  private static boolean isAsciiIdentifier(String value) {
    char first = value.charAt(0);
    if (!(Character.isLetter(first) && first < 128) && first != '$'
        && first != '_') {
      return false;
    }
    for (int index = 1; index < value.length(); index++) {
      char c = value.charAt(index);
      boolean part = (Character.isLetterOrDigit(c) && c < 128)
          || c == '$' || c == '_';
      if (!part) {
        return false;
      }
    }
    return true;
  }

  synchronized List<TypeInfo> typeDeclarations() {
    if (typeDeclarations == null) {
      typeDeclarations = typeDeclarationAuthority().declarations();
    }
    return typeDeclarations;
  }

  synchronized List<MethodInfo> methods(SourceFile file) {
    if (methods == null) {
      methods = SourceMetadataScannerTextLayer13.extractMethods(file, declarationMaskedSource());
    }
    return methods;
  }

  synchronized List<MethodInfo> constructors(SourceFile file) {
    if (constructors == null) {
      constructors =
          SourceMetadataScannerTextLayer11.extractConstructors(file, declarationMaskedSource());
    }
    return constructors;
  }

  synchronized List<AnonymousType> anonymousTypes() {
    if (anonymousTypes == null) {
      anonymousTypes = SourceMetadataScannerTextLayer15.extractAnonymousTypes(
          literalMaskedSource, typeDeclarations());
    }
    return anonymousTypes;
  }

  synchronized List<InitializerField> initializerFields(SourceFile file) {
    if (initializerFields == null) {
      initializerFields =
          SourceMetadataScannerTextLayer15.extractInitializerFields(file, literalMaskedSource);
    }
    return initializerFields;
  }

  synchronized List<FieldCandidate> fieldCandidates(SourceFile file) {
    if (fieldCandidates == null) {
      fieldCandidates =
          SourceMetadataScannerReflectionLayer02.extractFieldCandidates(file, literalMaskedSource);
    }
    return fieldCandidates;
  }

  /** Memoized {@code typeContaining} for one offset; the computation is file-local. */
  String typeContaining(SourceFile file, int index) {
    return containingName(file, index).name();
  }

  /**
   * Memoized true nesting-join indexes of the containing type's
   * rendering (CR-2, PLAN-342 §9) — the positions the construction
   * APPENDS a {@code $}; EMPTY for the implicit-class branch (P16).
   */
  Set<Integer> typeContainingJoins(SourceFile file, int index) {
    return containingName(file, index).joinIndexes();
  }

  /** The memoized rendering+joins record for one offset. */
  private SourceMetadataScannerTextLayer16.ContainingName containingName(
      SourceFile file, int index) {
    synchronized (this) {
      SourceMetadataScannerTextLayer16.ContainingName cached = typeContaining.get(index);
      if (cached != null) {
        return cached;
      }
    }
    SourceMetadataScannerTextLayer16.ContainingName value =
        SourceMetadataScannerTextLayer16.computeContainingName(file, index);
    synchronized (this) {
      SourceMetadataScannerTextLayer16.ContainingName previous =
          typeContaining.putIfAbsent(index, value);
      return previous != null ? previous : value;
    }
  }

  /**
   * Memoized local-type ordinal lookup (PLAN-191 §8.1): the table is
   * built ONCE per file in a single declaration-order pass
   * (O(D²) total, one enclosingType scan per declaration), replacing
   * the former per-request rescans; a missing key is 1 (member types
   * and other non-locals).
   */
  synchronized int localTypeOrdinal(SourceFile file, int start) {
    if (localOrdinals == null) {
      localOrdinals = SourceMetadataScannerTextLayer15.buildLocalOrdinals(file);
    }
    return localOrdinals.getOrDefault(start, 1);
  }

  /** Memoized {@code methodContaining} for one offset; the computation is file-local. */
  MethodInfo methodContaining(SourceFile file, int index) {
    synchronized (this) {
      MethodInfo cached = methodContaining.get(index);
      if (cached != null) {
        return cached;
      }
    }
    MethodInfo value = SourceMetadataScannerTextLayer18.computeMethodContaining(file, index);
    synchronized (this) {
      MethodInfo previous = methodContaining.putIfAbsent(index, value);
      return previous != null ? previous : value;
    }
  }

  /**
   * The unit's import facts when the parse index is authoritative AND
   * its import coverage is complete, or null on the degradation lane
   * (the textual-arm signal).
   *
   * <p>Recovery-drop guard: javac's error recovery
   * can swallow an import line WHOLE — no ImportTree, no sentinel (a
   * top-level statement before the imports drops every import of the
   * unit). The facts are authoritative only when they account for
   * every {@code import} keyword of the literal-masked source; a
   * shortfall routes the unit to the textual arms, byte-identical.
   * The count comparison is directional — facts may legitimately
   * EXCEED the token count (a folded keyword spelling is no textual
   * token); the contrived balanced shortfall (one dropped import
   * beside one folded-keyword import) is a known residual (a folded
   * {@code import} keyword parses as a real fact with zero textual
   * tokens, so the masked shortfall serves incomplete facts).
   */
  static List<PermitsAstIndex.ImportFact> importFacts(SourceFile file) {
    return of(file).coveredImportFacts();
  }

  /** The covered-facts arm; null is the degradation signal. */
  private List<PermitsAstIndex.ImportFact> coveredImportFacts() {
    if (!typeDeclarationAuthority().indexUsed()) {
      return null;
    }
    List<PermitsAstIndex.ImportFact> facts = typeDeclarationAuthority().imports();
    // The coverage guard is memoized — the O(file-size) scan runs once
    // per file (the lazy-slot discipline), not per consult. The
    // synchronized block is the guard's own monitor (the holder's
    // lazy-slot convention): coveredImportFacts has TWO entry paths
    // (the synchronized slots AND the static importFacts accessor),
    // so the block — not the callers — owns the check-then-act; the
    // worst race is a redundant recompute of a pure function.
    synchronized (this) {
      if (importTokenPositions == null) {
        importTokenPositions = collectImportTokenPositions(literalMaskedSource);
        importCoverageMemo = null;
      }
    }
    CoverageMemo memo = importCoverageMemo;
    if (memo != null && memo.facts() == facts) {
      return memo.verdict();
    }
    // Coverage is one-directional: every COUNTED import token must be
    // covered by a fact span; a fact without a counted token (the
    // folded keyword) imposes no requirement, so clean folded units
    // never degrade. The masking is length-preserving, so masked
    // positions align with the parse spans. An uncovered token means
    // javac dropped an import the textual arm still sees — the facts
    // are incomplete, never served as authoritative.
    List<PermitsAstIndex.ImportFact> verdict;
    if (facts.size() < importTokenPositions.length) {
      verdict = null;
    } else {
      verdict = facts;
      for (int tokenStart : importTokenPositions) {
        boolean covered = false;
        for (PermitsAstIndex.ImportFact fact : facts) {
          if (fact.start() <= tokenStart && tokenStart < fact.end()) {
            covered = true;
            break;
          }
        }
        if (!covered) {
          verdict = null;
          break;
        }
      }
    }
    importCoverageMemo = new CoverageMemo(facts, verdict);
    return verdict;
  }

  /** import-keyword occurrences at identifier boundaries (the loose
   *  arm's left-boundary discipline), as token start positions. */
  private static int[] collectImportTokenPositions(String masked) {
    java.util.List<Integer> positions = new java.util.ArrayList<>();
    int index = masked.indexOf("import");
    while (index >= 0) {
      int end = index + "import".length();
      boolean leftBounded = index == 0
          || !Character.isJavaIdentifierPart(masked.charAt(index - 1));
      boolean rightBounded = end >= masked.length()
          || !Character.isJavaIdentifierPart(masked.charAt(end));
      if (leftBounded && rightBounded) {
        positions.add(index);
      }
      index = masked.indexOf("import", end);
    }
    int[] out = new int[positions.size()];
    for (int i = 0; i < out.length; i++) {
      out[i] = positions.get(i);
    }
    return out;
  }

  /** True when the unit's covered import facts contain a sentinel
   *  (the union/veto sites' shared gate; false when the facts are
   *  absent — those sites' null-path already serves the textual arm). */
  static boolean importSentinelPresent(SourceFile file) {
    List<PermitsAstIndex.ImportFact> facts = importFacts(file);
    return facts != null
        && facts.stream().anyMatch(PermitsAstIndex.ImportFact::errorSentinel);
  }

  /** True when the unit's covered facts contain a FOLDED sentinel —
   *  the textual retain arms' exclusion (a folded shape is never
   *  textually retained; the facts arm owns it — the plan's row). */
  static boolean foldedSentinelPresent(SourceFile file) {
    List<PermitsAstIndex.ImportFact> facts = importFacts(file);
    return facts != null && facts.stream()
        .anyMatch(fact -> fact.foldedSentinel(file.source()));
  }

  /** The index's raw import facts when the index is used (never null
   *  then; null when unused) — the incomplete-coverage union arm's
   *  input: a coverage-failed unit's facts are incomplete but its
   *  folded admits are real, so the direct admits OR them in beside
   *  the textual retains (the roots' union contract). */
  static List<PermitsAstIndex.ImportFact> uncoveredIndexImports(
      SourceFile file) {
    SourceMetadataScannerFileExtracts extracts = of(file);
    return extracts.typeDeclarationAuthority().indexUsed()
        ? extracts.typeDeclarationAuthority().imports() : null;
  }

  synchronized List<String> importedNames() {
    if (importedNames == null) {
      // Facts-first when the index is authoritative — static imports
      // and sentinels stay out (a sentinel is never a name). The
      // UNION lane fires when the facts are incomplete (coverage
      // failed) or a sentinel is present: the textual arm's
      // malformed retains restore the declines, the facts' folded
      // admits survive — the union never exceeds facts ∪ the
      // receipted pre-S1a baseline.
      List<PermitsAstIndex.ImportFact> facts = coveredImportFacts();
      boolean union = facts == null
          ? typeDeclarationAuthority().indexUsed()
          : facts.stream().anyMatch(PermitsAstIndex.ImportFact::errorSentinel);
      if (facts != null && !union) {
        importedNames = facts.stream()
            .filter(fact -> !fact.staticImport() && !fact.onDemand()
                && !fact.errorSentinel())
            .map(PermitsAstIndex.ImportFact::qualifiedName)
            .toList();
      } else {
        java.util.LinkedHashSet<String> combined =
            new java.util.LinkedHashSet<>(
                SourceMetadataScannerTextLayer06.extractImportedNames(
                    literalMaskedSource));
        if (typeDeclarationAuthority().indexUsed()) {
          typeDeclarationAuthority().imports().stream()
              .filter(fact -> !fact.staticImport() && !fact.onDemand()
                  && !fact.errorSentinel())
              .map(PermitsAstIndex.ImportFact::qualifiedName)
              .forEach(combined::add);
        }
        importedNames = List.copyOf(combined);
      }
    }
    return importedNames;
  }

  synchronized Set<String> onDemandImportPackages() {
    if (onDemandImportPackages == null) {
      // The on-demand twin — static on-demand imports
      // (import static p.C.*) import MEMBERS, never the package's
      // types, so they must not become package facts. The union
      // discipline matches importedNames (incomplete or sentinel
      // present → textual retains ∪ folded admits).
      List<PermitsAstIndex.ImportFact> facts = coveredImportFacts();
      boolean union = facts == null
          ? typeDeclarationAuthority().indexUsed()
          : facts.stream().anyMatch(PermitsAstIndex.ImportFact::errorSentinel);
      if (facts != null && !union) {
        Set<String> packages = new java.util.LinkedHashSet<>();
        for (PermitsAstIndex.ImportFact fact : facts) {
          if (fact.typeOnDemandPackageFact()) {
            packages.add(fact.qualifiedName());
          }
        }
        onDemandImportPackages = Collections.unmodifiableSet(packages);
      } else {
        onDemandImportPackages = unionOnDemandPackages();
      }
    }
    return onDemandImportPackages;
  }

  /** The union lane: the textual retains ∪ the index's folded
   *  admits, deduped, order-preserving. */
  private Set<String> unionOnDemandPackages() {
    java.util.LinkedHashSet<String> combined =
        new java.util.LinkedHashSet<>(
            SourceMetadataScannerTextLayer06.extractOnDemandImportPackages(
                literalMaskedSource));
    if (typeDeclarationAuthority().indexUsed()) {
      for (PermitsAstIndex.ImportFact fact
          : typeDeclarationAuthority().imports()) {
        if (fact.typeOnDemandPackageFact()) {
          combined.add(fact.qualifiedName());
        }
      }
    }
    return Collections.unmodifiableSet(combined);
  }
}
