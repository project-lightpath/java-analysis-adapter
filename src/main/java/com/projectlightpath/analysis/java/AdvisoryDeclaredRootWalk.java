package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * The #71 declared-root walk (extracted from {@link AdvisoryTypeLookup}
 * for the GodClass lint boundary; behavior identical).
 *
 * <p>Walks EVERY declared root (any scope, any inclusion), most-specific
 * first, following links ({@code FOLLOW_LINKS} — a plain
 * {@code Files.walk} does not descend a symlinked START, probe-verified),
 * dedups on the REAL path (aliasing roots and symlinked subdirectories
 * yield ONE declaration) while keeping the LEXICAL walked spelling
 * (deterministically the smallest on a same-root collision) for display
 * and governing-root selection. Per-root and per-file failure
 * containment: a root whose walk fails (e.g. a symlink cycle, which
 * surfaces as an {@code UncheckedIOException} DURING stream consumption)
 * and a file the read layer cannot parse are recorded, never thrown.
 *
 * <p>Admission is computed independently as membership in the DEFAULT
 * scan's actual file set (a plain no-follow walk of the included roots
 * with the #68 {@code includesSourceFile} filter), so it is true exactly
 * when the default scan would publish the file.
 */
final class AdvisoryDeclaredRootWalk {

  private final AnalysisContext context;
  private final SourceMetadataScanner reader;

  private List<String> unparsedDeclaredFiles;
  private List<String> missingDeclaredRoots;
  private List<String> excludedDescriptorFiles;
  private Map<String, List<WalkedFile>> filesByTypeName;
  private Map<Path, WalkedFile> filesByIdentity;

  /** One walked declaration: its governing root, parsed source, admission. */
  record WalkedFile(
      AnalysisContext.SourceRoot governingRoot,
      SourceMetadataScannerState.SourceFile source,
      boolean admittedToDefaultFacts) {}

  AdvisoryDeclaredRootWalk(AnalysisContext context, SourceMetadataScanner reader) {
    this.context = context;
    this.reader = reader;
  }

  /** Declared-root {@code .java} files, by top-level type name. */
  Map<String, List<WalkedFile>> walked() {
    if (filesByTypeName != null) {
      return filesByTypeName;
    }
    unparsedDeclaredFiles = new ArrayList<>();
    excludedDescriptorFiles = new ArrayList<>();
    Set<String> missingRoots = new java.util.LinkedHashSet<>();
    // Descriptor exclusions dedup by REAL-path identity (CodeRabbit
    // round 3 on PR #115): aliasing declared roots walk one physical
    // package-info.java twice — one exclusion entry per physical file,
    // the FIRST spelling (most-specific root) retained, mirroring the
    // declaration-site dedup.
    Map<Path, String> descriptorSpellings = new LinkedHashMap<>();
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
                new WalkedEntry(path, root)),
            path -> unparsedDeclaredFiles.add(rootSpelling(path, root)),
            path -> descriptorSpellings.putIfAbsent(
                realIdentity(path), rootSpelling(path, root)));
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
    Map<Path, WalkedFile> identities = new LinkedHashMap<>();
    Set<Path> defaultMembership = defaultScanMembership(missingRoots);
    for (WalkedEntry entry : discovered.values()) {
      SourceMetadataScannerState.SourceFile source =
          read(entry.lexicalPath(), entry.root());
      if (source == null) {
        continue;
      }
      WalkedFile file = new WalkedFile(
          entry.root(), source,
          defaultMembership.contains(realIdentity(entry.lexicalPath())));
      result.computeIfAbsent(source.typeName(), ignored -> new ArrayList<>())
          .add(file);
      identities.put(realIdentity(entry.lexicalPath()), file);
    }
    unparsedDeclaredFiles = List.copyOf(unparsedDeclaredFiles);
    missingDeclaredRoots = List.copyOf(missingRoots);
    excludedDescriptorFiles = List.copyOf(descriptorSpellings.values());
    filesByTypeName = result;
    filesByIdentity = identities;
    return filesByTypeName;
  }

  /**
   * Every walked file keyed by REAL-path identity (issue #109: the
   * advisory javac index resolves each declaration's site through the
   * SAME walk truth — governing root, display path, admission — so the
   * two advisory surfaces cannot drift). The identity function is
   * {@link #realIdentity} including its lexical fallback, so a file
   * deleted between the walk and the lookup still matches by its
   * walked spelling.
   */
  Map<Path, WalkedFile> filesByIdentity() {
    walked();
    return filesByIdentity;
  }

  /**
   * Declared-root {@code .java} files the read layer could not parse (no
   * top-level type, or unreadable). Advisory-local visibility only —
   * never routed to {@code scan.diagnostics()} (that would block
   * DEFINITE promotion scan-globally).
   */
  List<String> unparsedDeclaredFiles() {
    walked();
    return unparsedDeclaredFiles;
  }

  /** Declared roots whose directory was unavailable, or whose walk failed. */
  List<String> missingDeclaredRoots() {
    walked();
    return missingDeclaredRoots;
  }

  /**
   * Descriptor files ({@code package-info.java}/{@code module-info.java})
   * excluded by the walk, as root-relative spellings (CodeRabbit round 2
   * on PR #115: the exclusion is visible, never silent).
   */
  List<String> excludedDescriptorFiles() {
    walked();
    return excludedDescriptorFiles;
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
  private Set<Path> defaultScanMembership(Set<String> missingRoots) {
    Set<Path> membership = new java.util.LinkedHashSet<>();
    List<AnalysisContext.SourceRoot> declared =
        context.declaredRootsBySpecificity();
    for (AnalysisContext.SourceRoot root :
        AnalysisContext.rootsBySpecificity(context.includedSourceRoots())) {
      if (!Files.isDirectory(root.path())) {
        // A root available during the declared-root walk but gone by
        // the membership walk (TOCTOU) is still a SKIPPED input —
        // record it, never skip silently (CodeRabbit CR-2 follow-up).
        missingRoots.add(root.declaredPath());
        continue;
      }
      // All-or-nothing per root (CodeRabbit CR-2 on PR #106): a partial
      // walk must not leave half a root's files admitted while the rest
      // silently reads as not admitted — the local set merges only
      // after the walk succeeds, and the failure is recorded.
      Set<Path> rootMembership = new java.util.LinkedHashSet<>();
      try {
        collectJavaSources(root.path(), false,
            path -> {
              if (context.includesSourceFile(path, declared)) {
                rootMembership.add(realIdentity(path));
              }
            },
            path -> { },
            path -> { });
        membership.addAll(rootMembership);
      } catch (IOException | UncheckedIOException error) {
        // Fail-contained per root, conservative in the admission
        // direction: the broken included root is omitted from the
        // membership set (its files read as not admitted) and RECORDED
        // (a traversal-time failure surfaces as an UncheckedIOException
        // during stream consumption — the round-4 probe).
        missingRoots.add(root.declaredPath());
      }
    }
    return membership;
  }

  /**
   * Walks one directory's Java compilation-unit candidates, following
   * links or not, handing each REGULAR candidate to the sink IN WALK
   * ORDER and each UNRESOLVABLE Java-named candidate (a dangling
   * {@code .java} symlink — probe-verified: FOLLOW_LINKS yields it as
   * a non-regular, non-existing entry) to the recorder, so the input is
   * never silently skipped. No eager sort: {@code sorted()} would
   * buffer the whole stream before emitting, so a mid-walk failure
   * would discard every file already seen — site determinism comes
   * from the caller's own sort instead. The filter chain is deliberately
   * expressed once, differently from
   * {@code SourceMetadataScannerState.files()}'s own walk (CPD).
   */
  private static void collectJavaSources(
      Path directory,
      boolean followLinks,
      java.util.function.Consumer<Path> sink,
      java.util.function.Consumer<Path> unresolvable,
      java.util.function.Consumer<Path> descriptor) throws IOException {
    Stream<Path> paths = followLinks
        ? Files.walk(directory, java.nio.file.FileVisitOption.FOLLOW_LINKS)
        : Files.walk(directory);
    try (paths) {
      // The descriptor exclusion is RECORDED, never silent (CodeRabbit
      // round 2 on PR #115: an input a walker skips must be visible to
      // the surface that skips it).
      paths.filter(path -> {
            if (isDescriptorSource(path)) {
              descriptor.accept(path);
              return false;
            }
            return true;
          })
          .filter(path -> path.getFileName().toString().endsWith(".java"))
          .forEach(path -> {
            if (Files.isRegularFile(path)) {
              sink.accept(path);
            } else if (!Files.exists(path)) {
              unresolvable.accept(path);
            }
          });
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
      // The recorded spelling is relative to the GOVERNING root's
      // declared path (CodeRabbit CR-3 on PR #106):
      // context.displayPath searches only included roots, so a file
      // under an out-of-scope root would leak an absolute host path.
      unparsedDeclaredFiles.add(rootSpelling(path, root));
      return null;
    }
  }

  /** The root-relative declared spelling of one walked file. */
  private static String rootSpelling(Path path, AnalysisContext.SourceRoot root) {
    Path normalized = path.toAbsolutePath().normalize();
    return root.declaredPath() + "/"
        + root.path().relativize(normalized).toString().replace('\\', '/');
  }

  private static boolean isDescriptorSource(Path path) {
    String name = path.getFileName().toString();
    return name.equals("package-info.java") || name.equals("module-info.java");
  }
}
