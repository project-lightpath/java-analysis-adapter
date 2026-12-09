package com.projectlightpath.analysis.java;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Issue #71: advisory-driven type visibility over every DECLARED root.
 *
 * <p>Exclusion governs what is PUBLISHED as production facts (#68 stands:
 * the default walkers and the javac index are untouched); explicit
 * selection governs what we can SEE for investigation — and everything
 * seen carries its provenance/scope label. Answers from this lookup are
 * investigation facts: they are never admitted to the default fact set,
 * and the scope label is a required record component so no construction
 * path exists without it (the non-strippable constraint).
 *
 * <p>The walk mirrors {@code SourceMetadataScannerState.files()} minus
 * the scope filter, with two documented divergences (probe-verified,
 * PLAN-71 REVIEW_71 amendments): the walk follows links
 * ({@code FOLLOW_LINKS}), so a SYMLINKED declared root and files under
 * nested symlinked directories are visible to the advisory path (the
 * default scan's plain walk does not descend them — its own envelope
 * residual, unchanged here); and a root whose walk fails is recorded
 * instead of thrown — the advisory
 * lookup must not throw on one broken root: a root whose walk fails
 * (e.g. a symlink cycle under {@code FOLLOW_LINKS}, which surfaces as
 * an {@code UncheckedIOException} during stream consumption) is
 * recorded in {@link #missingDeclaredRoots()} instead of thrown.
 * Every DECLARED root (any scope, any inclusion) is walked,
 * most-specific first, so a file's governing root (the first root to
 * claim it — the label's provenance) follows the same specificity
 * order {@code includesSourceFile} uses; ADMISSION is computed
 * independently as membership in the DEFAULT scan's actual file set
 * (a plain no-follow walk of the included roots with the #68 filter),
 * so it is true exactly when the default scan would publish the file.
 * Label and admission can therefore both be reported for one site when
 * a file is discovered through an out-of-scope alias of an admitted
 * root — each claim is true on its own axis.
 */
public final class AdvisoryTypeLookup {

  private final AnalysisContext context;
  private final AdvisoryDeclaredRootWalk walk;

  private AdvisoryTypeLookup(AnalysisContext context) {
    this.context = Objects.requireNonNull(context, "analysis context");
    this.walk = new AdvisoryDeclaredRootWalk(
        context, new SourceMetadataScanner(context));
  }

  /** Returns an advisory lookup for one analysis context. */
  public static AdvisoryTypeLookup of(AnalysisContext context) {
    return new AdvisoryTypeLookup(context);
  }

  /**
   * Resolves a named type wherever it is declared under ANY declared
   * root (included or excluded, any scope). Both nested spellings map
   * to the enclosing top-level declaration: binary
   * {@code demo.Outer$Inner} and canonical dotted
   * {@code demo.Outer.Inner} resolve to {@code demo.Outer} with
   * {@code nestedTypeName=Inner} (multi-level queries keep the full
   * remainder, {@code demo.A$B$C} → {@code demo.A} + {@code B$C}).
   * Duplicate declarations are never collapsed: every site carries its
   * own label. Empty when no declaration is found.
   */
  public Optional<AdvisoryTypeAnswer> resolve(String canonicalOrBinaryName) {
    if (canonicalOrBinaryName == null || canonicalOrBinaryName.isBlank()) {
      return Optional.empty();
    }
    String query = canonicalOrBinaryName.trim();
    QueryShape shape = deriveQuery(query);
    List<AdvisoryDeclaredRootWalk.WalkedFile> declarations =
        walk.walked().get(shape.topLevel());
    List<AdvisoryDeclaredRootWalk.WalkedFile> sites =
        declarations == null ? List.of() : declarations;
    // Issue #211 (PLAN-211 §3.3 + §13, the CodeRabbit round): the
    // index answers the NAME questions when it is healthy, DERIVED
    // FROM THE HIT'S STRUCTURE — never from the query's spelling
    // (the decision ladder lives in the javacFirstAnswer helper, the
    // #94 extraction precedent). Empty means javac has no provable
    // opinion and the textual verdict stands.
    Optional<AdvisoryJavacIndex> index = advisoryIndex();
    if (index.isPresent()) {
      Optional<AdvisoryTypeAnswer> answered = javacFirstAnswer(
          index.orElseThrow(), query, shape, sites);
      if (answered.isPresent()) {
        return answered;
      }
    }
    if (sites.isEmpty()) {
      return Optional.empty();
    }
    boolean nestedUnverified = shape.nested() != null
        && sites.stream().noneMatch(file ->
            declaresNestedChain(file.source(), shape.topLevel(), shape.nested()));
    return Optional.of(new AdvisoryTypeAnswer(
        query, shape.topLevel(), shape.nested(), nestedUnverified,
        orderedSites(sites)));
  }

  /**
   * The javac-first NAME answer for one query, derived from the index
   * hit's structure (PLAN-211 §3.3 + §13). The whole-spelling verdict
   * requires a MEMBER-nested hit whose binary-name chain equals the
   * query's normalized segments (nesting ownership: a top-level type
   * literally named {@code Outer$Inner} is not Outer's member); the
   * whole-spelling lookup tries the raw AND the normalized spelling;
   * the answer's sites come from the ENCLOSING top-level hits (walk
   * sites when the textual key hit — byte-identity for agreement
   * fixtures; every duplicate retained on the recovery), with the
   * chain verdict computed independently. Empty means the textual
   * verdict stands (a top-level miss, a join miss, or a walk-sites
   * answer where the index has no top-level opinion).
   */
  private Optional<AdvisoryTypeAnswer> javacFirstAnswer(
      AdvisoryJavacIndex index,
      String query,
      QueryShape shape,
      List<AdvisoryDeclaredRootWalk.WalkedFile> sites) {
    List<JavacSourceSymbolIndex.TypeInfo> enclosing =
        topLevelHits(index, shape.topLevel());
    if (enclosing.isEmpty()) {
      return reDerivedAnswer(index, query, sites);
    }
    boolean chainConfirmed = shape.nested() == null
        || !memberChainHits(index, shape, wholeSpellings(shape, query))
            .isEmpty();
    List<AdvisoryDeclaredRootWalk.WalkedFile> siteFiles =
        !sites.isEmpty() ? sites : joinedSites(index, enclosing);
    if (siteFiles.isEmpty()) {
      return Optional.empty();
    }
    return Optional.of(new AdvisoryTypeAnswer(
        query, shape.topLevel(), shape.nested(), !chainConfirmed,
        orderedSites(siteFiles)));
  }

  /**
   * The re-derivation branch: the query's top-level spelling resolves
   * no TOP-LEVEL index type — either the index genuinely misses the
   * top level, or the spelling-derived shape went nowhere reachable
   * (a dotted nested query whose progressive cut had no textual key
   * to stop at — the A10 envelope). A MEMBER whole-spelling hit
   * re-derives the decomposition from the hit's own binary name
   * (top-level = the prefix before the first {@code $}, nested
   * remainder {@code $}-normalized), so both query spellings produce
   * the same answer; otherwise the textual verdict stands. The
   * re-derivation answers only when the TEXTUAL key missed (a textual
   * hit with an index top-level miss is the per-answer fallback, not
   * a re-derivation).
   */
  private Optional<AdvisoryTypeAnswer> reDerivedAnswer(
      AdvisoryJavacIndex index,
      String query,
      List<AdvisoryDeclaredRootWalk.WalkedFile> sites) {
    if (!sites.isEmpty()) {
      return Optional.empty();
    }
    List<JavacSourceSymbolIndex.TypeInfo> memberHit =
        index.resolve(query).stream()
            .filter(type -> "MEMBER".equals(type.nestingKind()))
            .toList();
    if (memberHit.isEmpty()) {
      return Optional.empty();
    }
    JavacSourceSymbolIndex.TypeInfo hit = memberHit.get(0);
    int split = hit.binaryName().indexOf('$');
    String derivedTop = split < 0
        ? hit.binaryName() : hit.binaryName().substring(0, split);
    String derivedNested = split < 0
        ? null : hit.binaryName().substring(split + 1);
    List<AdvisoryDeclaredRootWalk.WalkedFile> derivedSites =
        joinedSites(index, topLevelHits(index, derivedTop));
    if (derivedSites.isEmpty()) {
      return Optional.empty();
    }
    return Optional.of(new AdvisoryTypeAnswer(
        query, derivedTop, derivedNested, false,
        orderedSites(derivedSites)));
  }

  /**
   * The whole spellings one query resolves under: the raw spelling,
   * plus the ${@code QueryShape}-normalized {@code topLevel$nested}
   * spelling when a nested remainder exists (the mixed
   * {@code demo.A$B.C} shape normalizes to {@code demo.A$B$C}).
   */
  private static List<String> wholeSpellings(QueryShape shape, String query) {
    if (shape.nested() == null
        || query.equals(shape.topLevel() + "$" + shape.nested())) {
      return List.of(query);
    }
    return List.of(query, shape.topLevel() + "$" + shape.nested());
  }

  /**
   * The index's TOP-LEVEL hits for one name spelling: the enclosing
   * declarations for the sites — a MEMBER-nested hit (a nested type's
   * canonical spelling is dotted, so a mis-cut query can resolve only
   * the nested type) is not an enclosing declaration.
   */
  private static List<JavacSourceSymbolIndex.TypeInfo> topLevelHits(
      AdvisoryJavacIndex index, String name) {
    return index.resolve(name).stream()
        .filter(type -> "TOP_LEVEL".equals(type.nestingKind()))
        .toList();
  }

  /**
   * The whole-spelling hits that prove the queried nested chain: hits
   * whose INDEX-DECLARED nesting is MEMBER and whose binary-name chain
   * equals the query's normalized segments — ownership proven by the
   * index's own nesting, never by the spelling (a top-level type
   * literally named {@code Outer$Inner} does not confirm Outer's
   * chain). Empty when the query claims no nested remainder — the
   * caller treats that as the trivial confirm.
   */
  private static List<JavacSourceSymbolIndex.TypeInfo> memberChainHits(
      AdvisoryJavacIndex index, QueryShape shape, List<String> spellings) {
    if (shape.nested() == null) {
      return List.of();
    }
    List<JavacSourceSymbolIndex.TypeInfo> answers = spellings.stream()
        .map(spelling -> index.resolve(spelling))
        .flatMap(List::stream)
        .filter(type -> "MEMBER".equals(type.nestingKind()))
        .toList();
    return answers.stream()
        .filter(type -> type.binaryName()
            .equals(shape.topLevel() + "$" + shape.nested()))
        .toList();
  }

  /**
   * The healthy advisory index for this context, or empty when the
   * shared javac seam is opted out or the build failed (the scoped
   * #25 contract — a failed build's empty maps are not answers).
   */
  private Optional<AdvisoryJavacIndex> advisoryIndex() {
    return AdvisoryJavacIndex.of(context)
        .filter(index -> !index.buildFailed())
        .filter(index -> !index.releaseClamped());
  }

  /**
   * The walked files for the index's declarations, joined through the
   * index's real-path site map (captured at build time over the same
   * declared-root walk): an index declaration with no walk site
   * contributes no site — a javac name answer never fabricates a
   * site.
   */
  private static List<AdvisoryDeclaredRootWalk.WalkedFile> joinedSites(
      AdvisoryJavacIndex index,
      List<JavacSourceSymbolIndex.TypeInfo> hits) {
    Map<Path, AdvisoryDeclaredRootWalk.WalkedFile> byFile = index.sites();
    List<AdvisoryDeclaredRootWalk.WalkedFile> joined = new ArrayList<>();
    for (JavacSourceSymbolIndex.TypeInfo hit : hits) {
      AdvisoryDeclaredRootWalk.WalkedFile site = byFile.get(hit.file());
      if (site != null) {
        joined.add(site);
      }
    }
    return joined.stream().distinct().toList();
  }

  /**
   * The declaration sites for one walked-file list, ordered by
   * governing-root specificity, then display path in natural String
   * order (Path.compareTo is segment-wise and can differ from
   * display-path string order) — the plan-pinned order, shared by the
   * walked and the index-joined paths.
   */
  private List<AdvisoryTypeAnswer.DeclarationSite> orderedSites(
      List<AdvisoryDeclaredRootWalk.WalkedFile> files) {
    List<AnalysisContext.SourceRoot> rootOrder =
        context.declaredRootsBySpecificity();
    Map<AnalysisContext.SourceRoot, Integer> rootIndex = new LinkedHashMap<>();
    for (int index = 0; index < rootOrder.size(); index++) {
      rootIndex.put(rootOrder.get(index), index);
    }
    record OrderedSite(
        int rootOrderIndex, AdvisoryTypeAnswer.DeclarationSite site) {}
    List<OrderedSite> sites = new ArrayList<>();
    for (AdvisoryDeclaredRootWalk.WalkedFile file : files) {
      AnalysisContext.SourceRoot root = file.governingRoot();
      sites.add(new OrderedSite(
          rootIndex.getOrDefault(root, Integer.MAX_VALUE),
          new AdvisoryTypeAnswer.DeclarationSite(
              file.source().displayPath(),
              root.declaredPath(),
              root.generated(),
              root.scope().name().toLowerCase(Locale.ROOT)
                  + "/" + (root.included() ? "included" : "excluded"),
              file.admittedToDefaultFacts())));
    }
    sites.sort(java.util.Comparator
        .comparingInt((OrderedSite ordered) -> ordered.rootOrderIndex())
        .thenComparing(ordered -> ordered.site().displayPath()));
    return sites.stream().map(OrderedSite::site).toList();
  }

  /**
   * Whether one declaring file declares the nested chain as DIRECT
   * members of the resolved top-level type (CodeRabbit CR-1 + follow-up
   * on PR #106): the enclosing top-level declaration is confirmed by
   * the walk; the nested segment is the query's spelling and must be
   * verified against the file's declaration tree — ownership included,
   * not just name presence — or the answer carries the abstention flag
   * instead of a fabricated confirmation.
   */
  private static boolean declaresNestedChain(
      SourceMetadataScannerState.SourceFile file,
      String topLevel,
      String nested) {
    String topSimpleName = topLevel.substring(topLevel.lastIndexOf('.') + 1);
    // Limit -1 preserves empty segments (a trailing-separator query
    // like "demo.Outer$$" splits to empty names, which no declaration
    // matches — the chain stays UNVERIFIED, never confirmed).
    return JvmDeclarationChains.declaresDirectChain(
        file, topSimpleName, List.of(nested.split("\\$", -1)));
  }

  private record QueryShape(String topLevel, String nested) {}

  /**
   * Derives the top-level FQCN and nested remainder of one query. The
   * exact name is tried FIRST (a `$` is a legal identifier character, so
   * a top-level {@code class A$B} is keyed whole); only a miss splits
   * binary {@code demo.Outer$Inner} at the first {@code $} or a dotted
   * {@code demo.Outer.Inner} at progressively earlier segments, the
   * remainder normalized to the binary {@code $} form. A trailing
   * separator names no nested type: the remainder is absent, not an
   * empty ghost spelling.
   */
  private QueryShape deriveQuery(String query) {
    if (walk.walked().get(query) != null) {
      return new QueryShape(query, null);
    }
    String topLevel = query;
    String nested = null;
    if (query.indexOf('$') >= 0) {
      topLevel = query.substring(0, query.indexOf('$'));
      nested = query.substring(query.indexOf('$') + 1).replace('.', '$');
    } else {
      int cut = query.lastIndexOf('.');
      while (cut > 0 && walk.walked().get(query.substring(0, cut)) == null) {
        cut = query.substring(0, cut).lastIndexOf('.');
      }
      if (cut > 0) {
        topLevel = query.substring(0, cut);
        nested = query.substring(cut + 1).replace('.', '$');
      }
    }
    if (nested != null && nested.isBlank()) {
      nested = null;
    }
    return new QueryShape(topLevel, nested);
  }

  /**
   * Declared-root {@code .java} files the read layer could not parse (no
   * top-level type, or unreadable). Advisory-local visibility only —
   * never routed to {@code scan.diagnostics()} (that would block
   * DEFINITE promotion scan-globally).
   */
  public List<String> unparsedDeclaredFiles() {
    return walk.unparsedDeclaredFiles();
  }

  /** Declared roots whose directory was unavailable, or whose walk failed. */
  public List<String> missingDeclaredRoots() {
    return walk.missingDeclaredRoots();
  }

  /**
   * The CVE-shaped join (issue #71): whether any emitted fact names the
   * resolved type. The resolved type is NAMED when a fact references it
   * through its caller/callee owner (after generic dialect-prefix strip
   * and owner-before-{@code #} extraction; a no-{@code #} string is its
   * own owner), through a list-valued evidence attribute element
   * (comma- or pipe-split per the known keys, with a trailing
   * {@code .class} suffix stripped), through an exact evidence
   * attribute value, or through an evidence symbol (same owner
   * normalization). NAMED is an over-approximation of reachability; NOT
   * named is the strong claim the CVE consumer relies on.
   */
  public AdvisoryReachability namedByFacts(
      AdvisoryTypeAnswer answer, SemanticCallFacts facts) {
    Objects.requireNonNull(answer, "advisory answer");
    Objects.requireNonNull(facts, "semantic call facts");
    List<String> scopeLabels = new ArrayList<>();
    for (AdvisoryTypeAnswer.DeclarationSite site : answer.sites()) {
      scopeLabels.add(site.scopeLabel());
    }
    List<String> basis = AdvisoryFactMentions.namingFactIds(answer, facts);
    return new AdvisoryReachability(
        !basis.isEmpty(), basis, List.copyOf(scopeLabels));
  }

  // ------------------------------------------------------------------
  // the fact-mention join (AdvisoryFactMentions)
  // ------------------------------------------------------------------

  /**
   * One advisory resolution: the declared top-level type, the nested
   * segment of the query when present, whether that nested segment is
   * UNVERIFIED (no declaring file's type declarations contain every
   * simple name of the nested chain — the enclosing top-level is
   * confirmed, the nested part is the query's spelling, abstention
   * labeled rather than hidden), and EVERY declaration site with its
   * own provenance label (duplicate declarations are never
   * collapsed). Sites are ordered by governing-root specificity, then
   * display path in natural order (deterministic).
   */
  public record AdvisoryTypeAnswer(
      String requestedName,
      String typeName,
      String nestedTypeName,
      boolean nestedTypeUnverified,
      List<DeclarationSite> sites) {
    public AdvisoryTypeAnswer {
      sites = List.copyOf(sites == null ? List.of() : sites);
    }

    /**
     * One declaration site. The scope label is a REQUIRED, non-blank
     * component — the non-strippable provenance constraint: no
     * construction path exists without it. The label reports the
     * governing root of the ADVISORY discovery (the most-specific
     * declared root whose walk first claimed the file); admission is
     * INDEPENDENT and stronger: {@code admittedToDefaultFacts} is true
     * only when the file is a member of the DEFAULT scan's file set
     * (the plain no-follow walk of the included roots with the #68
     * {@code includesSourceFile} filter — the membership
     * {@code SourceMetadataScannerState.files()} computes), so a file
     * reached through a symlinked alias of an included root is admitted
     * exactly when the default walk reaches it.
     */
    public record DeclarationSite(
        String displayPath,
        String sourceRootDeclaredPath,
        boolean sourceRootGenerated,
        String scopeLabel,
        boolean admittedToDefaultFacts) {
      public DeclarationSite {
        if (scopeLabel == null || scopeLabel.isBlank()) {
          throw new IllegalArgumentException("scope label must not be blank");
        }
      }
    }
  }

  /** The fact-mention join outcome, with the answer's scope labels carried. */
  public record AdvisoryReachability(
      boolean namedByFacts,
      List<String> basis,
      List<String> scopeLabels) {
    public AdvisoryReachability {
      basis = List.copyOf(basis == null ? List.of() : basis);
      scopeLabels = List.copyOf(scopeLabels == null ? List.of() : scopeLabels);
    }
  }
}
