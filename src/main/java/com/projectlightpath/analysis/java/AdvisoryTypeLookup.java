package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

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
  private final SourceMetadataScanner reader;

  private List<String> unparsedDeclaredFiles;
  private List<String> missingDeclaredRoots;
  private Map<String, List<WalkedFile>> filesByTypeName;

  private AdvisoryTypeLookup(AnalysisContext context) {
    this.context = Objects.requireNonNull(context, "analysis context");
    this.reader = new SourceMetadataScanner(context);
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
    List<WalkedFile> declarations = walked().get(shape.topLevel());
    if (declarations == null || declarations.isEmpty()) {
      return Optional.empty();
    }
    List<AnalysisContext.SourceRoot> rootOrder =
        context.declaredRootsBySpecificity();
    Map<AnalysisContext.SourceRoot, Integer> rootIndex = new LinkedHashMap<>();
    for (int index = 0; index < rootOrder.size(); index++) {
      rootIndex.put(rootOrder.get(index), index);
    }
    record OrderedSite(
        int rootOrderIndex, AdvisoryTypeAnswer.DeclarationSite site) {}
    List<OrderedSite> sites = new ArrayList<>();
    for (WalkedFile file : declarations) {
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
    // Plan-pinned order: governing-root specificity, then display path
    // in natural String order (Path.compareTo is segment-wise and can
    // differ from display-path string order).
    sites.sort(java.util.Comparator
        .comparingInt((OrderedSite ordered) -> ordered.rootOrderIndex())
        .thenComparing(ordered -> ordered.site().displayPath()));
    return Optional.of(new AdvisoryTypeAnswer(
        query, shape.topLevel(), shape.nested(),
        sites.stream().map(OrderedSite::site).toList()));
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
    if (walked().get(query) != null) {
      return new QueryShape(query, null);
    }
    String topLevel = query;
    String nested = null;
    if (query.indexOf('$') >= 0) {
      topLevel = query.substring(0, query.indexOf('$'));
      nested = query.substring(query.indexOf('$') + 1).replace('.', '$');
    } else {
      int cut = query.lastIndexOf('.');
      while (cut > 0 && walked().get(query.substring(0, cut)) == null) {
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
    walk();
    return unparsedDeclaredFiles;
  }

  /** Declared roots whose directory was unavailable at walk time. */
  public List<String> missingDeclaredRoots() {
    walk();
    return missingDeclaredRoots;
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
  // the declared-root walk
  // ------------------------------------------------------------------

  private record WalkedFile(
      AnalysisContext.SourceRoot governingRoot,
      SourceMetadataScannerState.SourceFile source,
      boolean admittedToDefaultFacts) {}

  private Map<String, List<WalkedFile>> walked() {
    if (filesByTypeName != null) {
      return filesByTypeName;
    }
    unparsedDeclaredFiles = new ArrayList<>();
    java.util.Set<String> missingRoots = new java.util.LinkedHashSet<>();
    // Dedup on the REAL path: the same physical file reachable under
    // two lexical spellings (aliasing declared roots, a symlinked
    // subdirectory inside a root) is ONE declaration — a spurious
    // second site would fabricate a "declared in test too" CVE answer.
    // The LEXICAL walked spelling is kept for display and governing-
    // root selection. Lexical fallback when the file cannot be resolved.
    Map<Path, WalkedEntry> discovered = new LinkedHashMap<>();
    for (AnalysisContext.SourceRoot root : context.declaredRootsBySpecificity()) {
      if (!Files.isDirectory(root.path())) {
        missingRoots.add(root.declaredPath());
        continue;
      }
      try {
        collectJavaSources(root.path(), true,
            path -> claim(discovered, realIdentity(path),
                new WalkedEntry(path, root)));
      } catch (IOException | UncheckedIOException error) {
        // Fail-contained per root: a symlink cycle under FOLLOW_LINKS
        // surfaces as an UncheckedIOException wrapping a
        // cycle-detected FileSystemLoopException DURING stream
        // consumption (probe-verified), not as the stream-open
        // IOException — both are caught, the skip stays VISIBLE
        // through missingDeclaredRoots(), and the advisory lookup must
        // not throw on one broken root.
        missingRoots.add(root.declaredPath());
      }
    }
    Map<String, List<WalkedFile>> result = new LinkedHashMap<>();
    java.util.Set<Path> defaultMembership = defaultScanMembership();
    for (WalkedEntry entry : discovered.values()) {
      SourceMetadataScannerState.SourceFile source =
          read(entry.lexicalPath(), entry.root());
      if (source == null) {
        continue;
      }
      result.computeIfAbsent(source.typeName(), ignored -> new ArrayList<>())
          .add(new WalkedFile(
              entry.root(), source,
              defaultMembership.contains(realIdentity(entry.lexicalPath()))));
    }
    unparsedDeclaredFiles = List.copyOf(unparsedDeclaredFiles);
    missingDeclaredRoots = List.copyOf(missingRoots);
    filesByTypeName = result;
    return filesByTypeName;
  }

  /**
   * The REAL-path identities of the files the DEFAULT scan would admit:
   * a plain (no-follow) walk of the included roots with the #68
   * {@code includesSourceFile} filter — the same membership
   * {@code SourceMetadataScannerState.files()} computes. ADMISSION is
   * defined by this set (not by the advisory walk's governing root), so
   * a file reachable through a symlinked alias of an included root is
   * admitted exactly when the default plain walk reaches it, and a file
   * reachable only through a nested symlink is not.
   */
  private java.util.Set<Path> defaultScanMembership() {
    java.util.Set<Path> membership = new java.util.LinkedHashSet<>();
    List<AnalysisContext.SourceRoot> declared =
        context.declaredRootsBySpecificity();
    for (AnalysisContext.SourceRoot root :
        AnalysisContext.rootsBySpecificity(context.includedSourceRoots())) {
      if (!Files.isDirectory(root.path())) {
        continue;
      }
      try {
        collectJavaSources(root.path(), false,
            path -> {
              if (context.includesSourceFile(path, declared)) {
                membership.add(realIdentity(path));
              }
            });
      } catch (IOException | UncheckedIOException error) {
        // Fail-contained per root, conservative in the admission
        // direction: an unreadable included root is omitted from the
        // membership set (its files read as not admitted), and a
        // traversal-time failure surfaces as an UncheckedIOException
        // during stream consumption (the round-4 probe) — both caught.
        continue;
      }
    }
    return membership;
  }

  /**
   * Walks one directory's Java compilation-unit candidates, following
   * links or not, handing each to the sink IN WALK ORDER. No eager
   * sort: {@code sorted()} would buffer the whole stream before
   * emitting, so a mid-walk failure would discard every file already
   * seen — site determinism comes from {@code resolve()}'s own sort
   * instead. The filter chain is deliberately expressed once,
   * differently from {@code SourceMetadataScannerState.files()}'s own
   * walk (CPD).
   */
  private static void collectJavaSources(
      Path directory,
      boolean followLinks,
      java.util.function.Consumer<Path> sink) throws IOException {
    Stream<Path> paths = followLinks
        ? Files.walk(directory, java.nio.file.FileVisitOption.FOLLOW_LINKS)
        : Files.walk(directory);
    try (paths) {
      paths.filter(Files::isRegularFile)
          .filter(path -> !isDescriptorSource(path))
          .filter(path -> path.getFileName().toString().endsWith(".java"))
          .forEach(sink);
    }
  }

  private record WalkedEntry(Path lexicalPath, AnalysisContext.SourceRoot root) {}

  /**
   * Claims one real file identity for the first (most-specific) root,
   * keeping the lexicographically smallest lexical spelling on a
   * same-root collision: the walk emits in unspecified directory
   * order, and the smallest spelling keeps the display path
   * deterministic without buffering the stream.
   */
  private static void claim(
      Map<Path, WalkedEntry> discovered, Path identity, WalkedEntry entry) {
    WalkedEntry existing = discovered.putIfAbsent(identity, entry);
    if (existing != null
        && existing.root().equals(entry.root())
        && entry.lexicalPath().compareTo(existing.lexicalPath()) < 0) {
      discovered.put(identity, entry);
    }
  }

  /** The real-path identity of one walked file; lexical on failure. */
  private static Path realIdentity(Path path) {
    try {
      return path.toRealPath();
    } catch (IOException error) {
      return path.toAbsolutePath().normalize();
    }
  }

  private void walk() {
    walked();
  }

  /**
   * Reads one walked file through the shared textual read layer. A file
   * with no top-level type (or one that cannot be read) is recorded,
   * never thrown: the advisory walk must stay per-file fail-contained,
   * with the skip VISIBLE through {@link #unparsedDeclaredFiles()}.
   */
  private SourceMetadataScannerState.SourceFile read(
      Path path, AnalysisContext.SourceRoot root) {
    try {
      return reader.read(path, root);
    } catch (IllegalStateException | UncheckedIOException error) {
      unparsedDeclaredFiles.add(context.displayPath(path));
      return null;
    }
  }

  private static boolean isDescriptorSource(Path path) {
    String name = path.getFileName().toString();
    return name.equals("package-info.java") || name.equals("module-info.java");
  }

  // ------------------------------------------------------------------
  // the fact-mention join (AdvisoryFactMentions)
  // ------------------------------------------------------------------

  /**
   * One advisory resolution: the declared top-level type, the nested
   * segment of the query when present, and EVERY declaration site with
   * its own provenance label (duplicate declarations are never
   * collapsed). Sites are ordered by governing-root specificity, then
   * display path in natural order (deterministic).
   */
  public record AdvisoryTypeAnswer(
      String requestedName,
      String typeName,
      String nestedTypeName,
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
