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
 * PLAN-71 round-3 amendment): the walk follows links
 * ({@code FOLLOW_LINKS}), so a SYMLINKED declared root and files under
 * nested symlinked directories are visible to the advisory path (the
 * default scan's plain walk does not descend them — its own envelope
 * residual, unchanged here); and a root whose walk fails (e.g. a symlink
 * cycle) is recorded in {@link #missingDeclaredRoots()} instead of
 * thrown, keeping one broken root from failing the whole lookup.
 * Every DECLARED root (any scope, any inclusion) is walked,
 * most-specific first, so a file's governing root is the same
 * most-specific declared root {@code includesSourceFile} would select;
 * walked paths keep the declared root's LEXICAL spelling, so label and
 * admission both derive from that one governing root and can never
 * disagree within a site.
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
    String topLevel = query;
    String nested = null;
    if (query.indexOf('$') >= 0) {
      topLevel = query.substring(0, query.indexOf('$'));
      nested = query.substring(query.indexOf('$') + 1);
    } else {
      // Dotted nested spelling: try the whole name as a top-level FQCN
      // first, then progressively strip the last segment as the nested
      // remainder (normalized to the binary $ form).
      List<WalkedFile> exact = walked().get(query);
      if (exact == null) {
        int cut = query.lastIndexOf('.');
        while (cut > 0 && walked().get(query.substring(0, cut)) == null) {
          cut = query.substring(0, cut).lastIndexOf('.');
        }
        if (cut > 0) {
          topLevel = query.substring(0, cut);
          nested = query.substring(cut + 1).replace('.', '$');
        }
      }
    }
    List<WalkedFile> declarations = walked().get(topLevel);
    if (declarations == null || declarations.isEmpty()) {
      return Optional.empty();
    }
    List<AdvisoryTypeAnswer.DeclarationSite> sites = new ArrayList<>();
    for (WalkedFile file : declarations) {
      AnalysisContext.SourceRoot root = file.governingRoot();
      sites.add(new AdvisoryTypeAnswer.DeclarationSite(
          file.source().displayPath(),
          root.declaredPath(),
          root.generated(),
          root.scope().name().toLowerCase(Locale.ROOT)
              + "/" + (root.included() ? "included" : "excluded"),
          root.included() && root.scope() == context.analysisScope()));
    }
    return Optional.of(new AdvisoryTypeAnswer(
        canonicalOrBinaryName, topLevel, nested, List.copyOf(sites)));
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
      SourceMetadataScannerState.SourceFile source) {}

  private Map<String, List<WalkedFile>> walked() {
    if (filesByTypeName != null) {
      return filesByTypeName;
    }
    unparsedDeclaredFiles = new ArrayList<>();
    missingDeclaredRoots = new ArrayList<>();
    Map<Path, AnalysisContext.SourceRoot> discovered = new LinkedHashMap<>();
    for (AnalysisContext.SourceRoot root : context.declaredRootsBySpecificity()) {
      if (!Files.isDirectory(root.path())) {
        missingDeclaredRoots.add(root.declaredPath());
        continue;
      }
      try (Stream<Path> paths =
          Files.walk(root.path(), java.nio.file.FileVisitOption.FOLLOW_LINKS)) {
        paths.filter(Files::isRegularFile)
            .filter(path -> path.toString().endsWith(".java"))
            .filter(path -> !isDescriptorSource(path))
            .sorted()
            .forEach(path -> discovered.putIfAbsent(
                path.toAbsolutePath().normalize(), root));
      } catch (IOException error) {
        // Fail-contained per root (a symlink cycle under FOLLOW_LINKS
        // surfaces here as a cycle-detected FileSystemException): the
        // skip stays VISIBLE through missingDeclaredRoots(); the
        // advisory lookup must not throw on one broken root.
        missingDeclaredRoots.add(root.declaredPath());
      }
    }
    Map<String, List<WalkedFile>> result = new LinkedHashMap<>();
    for (Map.Entry<Path, AnalysisContext.SourceRoot> entry : discovered.entrySet()) {
      SourceMetadataScannerState.SourceFile source = read(entry.getKey(), entry.getValue());
      if (source == null) {
        continue;
      }
      result.computeIfAbsent(source.typeName(), ignored -> new ArrayList<>())
          .add(new WalkedFile(entry.getValue(), source));
    }
    unparsedDeclaredFiles = List.copyOf(unparsedDeclaredFiles);
    missingDeclaredRoots = List.copyOf(missingDeclaredRoots);
    filesByTypeName = result;
    return filesByTypeName;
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
     * construction path exists without it. {@code admittedToDefaultFacts}
     * is true only when the site's governing root is included AND in
     * the analysis scope (the same most-specific-root rule as
     * {@code includesSourceFile}).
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
