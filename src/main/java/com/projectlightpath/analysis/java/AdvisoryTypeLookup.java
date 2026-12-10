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
   * The healthy advisory index for this context, or empty when the
   * shared javac seam is opted out, the build failed, or the
   * compilation was release-clamped (the scoped #25 contract — a
   * failed build's empty maps are not answers, and a clamped
   * compilation's name answers are not provable at the estate's
   * language level).
   */
  private Optional<AdvisoryJavacIndex> advisoryIndex() {
    return AdvisoryJavacIndex.of(context)
        .filter(index -> !index.buildFailed())
        .filter(index -> !index.releaseClamped());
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
    // (the decision ladder lives in AdvisoryJavacNameAnswers, the
    // #94 extraction precedent). Empty means javac has no provable
    // opinion and the textual verdict stands.
    AdvisoryJavacNameAnswers javac = new AdvisoryJavacNameAnswers(walk, context);
    Optional<AdvisoryJavacIndex> index = advisoryIndex();
    if (index.isPresent()) {
      Optional<AdvisoryTypeAnswer> answered = javac.answer(
          index.orElseThrow(), query, shape.topLevel(), shape.nested(), sites);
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
        javac.orderedSites(sites)));
  }



  /**
   * Whether one declaring file declares the nested chain as DIRECT
   * members of the resolved top-level type (CodeRabbit CR-1 + follow-up
   * on PR #106): the enclosing top-level declaration is confirmed by
   * the walk; the nested segment is the query's spelling and must be
   * verified against the file's declaration tree — ownership included,
   * not just name presence — or the answer carries the abstention flag
   * instead of a fabricated confirmation. Package-private: the §16 T5
   * degraded branch (AdvisoryJavacNameAnswers) computes the chain
   * verdict from the merged walked sites through this ONE check
   * (visibility-only change).
   */
  static boolean declaresNestedChain(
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
