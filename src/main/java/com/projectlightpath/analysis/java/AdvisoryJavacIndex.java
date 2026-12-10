package com.projectlightpath.analysis.java;

import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.Trees;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.stream.Stream;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;

/**
 * Issue #109: the advisory javac index — a SECOND, separately-cached
 * compilation over ALL declared roots (any scope, any inclusion),
 * serving member-precision advisory answers.
 *
 * <p>It NEVER shares maps, units, or instances with the default
 * promotion-serving {@link JavacSourceSymbolIndex} (whose maps feed
 * DEFINITE promotion; adding excluded units there is the #68
 * contamination class). Non-contamination is structural: a separate
 * {@linkplain #ADVISORY_CACHE cache}, a separate compilation counter
 * ({@link AdvisoryJavacMemberLookup#ADVISORY_COMPILATIONS}), and no
 * code path from the default index to this class.
 *
 * <p>Build design (PLAN-109, spike-verified): the unit set is the #71
 * {@link AdvisoryDeclaredRootWalk}'s walked files (one site truth);
 * {@link AdvisoryJavacPartitioner} splits the units into
 * conflict-free groups (no two files in one group declare the same
 * flat binary name — a one-task compilation POISONS duplicate
 * declarations, the spike-verified javac behavior); groups compile in
 * order with the earlier groups' generated class output chained onto
 * the classpath (so test-code references to production types
 * resolve); duplicates are flagged in a post-merge step so the
 * never-collapse contract holds. The partition is an optimization
 * whose failure mode is the VISIBLE duplicate-class poisoning
 * (errorTypes + javac error codes), never silent corruption.
 *
 * <p>Every failure is advisory-local and fail-visible: nothing is
 * routed to {@code scan.diagnostics()} (the isUnique blast radius).
 */
final class AdvisoryJavacIndex {

  /** Cost cap: at most this many resolved groups, plus one tail group. */
  static final int MAX_GROUPS = 8;

  private static final Map<AnalysisContext, AdvisoryJavacIndex> ADVISORY_CACHE =
      Collections.synchronizedMap(new WeakHashMap<>());

  private final List<JavacSourceSymbolIndex.TypeInfo> declarations;
  private final Map<String, List<JavacSourceSymbolIndex.TypeInfo>> byCanonical;
  private final Map<String, List<JavacSourceSymbolIndex.TypeInfo>> byBinary;
  private final Map<Path, List<String>> errorCodesByFile;
  private final List<JavacSourceSymbolIndex.IndexDiagnostic> diagnostics;
  private final Map<Path, AdvisoryDeclaredRootWalk.WalkedFile> sites;

  /** Package-private constructor: the {@link AdvisoryJavacAssembly} seam. */
  AdvisoryJavacIndex(
      List<JavacSourceSymbolIndex.TypeInfo> declarations,
      Map<String, List<JavacSourceSymbolIndex.TypeInfo>> byCanonical,
      Map<String, List<JavacSourceSymbolIndex.TypeInfo>> byBinary,
      Map<Path, List<String>> errorCodesByFile,
      List<JavacSourceSymbolIndex.IndexDiagnostic> diagnostics,
      Map<Path, AdvisoryDeclaredRootWalk.WalkedFile> sites) {
    this.declarations = declarations;
    this.byCanonical = byCanonical;
    this.byBinary = byBinary;
    this.errorCodesByFile = errorCodesByFile;
    this.diagnostics = diagnostics;
    this.sites = sites;
  }

  /**
   * Returns the per-context advisory index, built at most once per
   * context instance (a failed build is cached like a success,
   * mirroring the default index). Empty when the shared javac seam is
   * opted out — a clean absence, not an integrity failure.
   *
   * <p>Single-flight by design (REVIEW_109_IMPL_1 finding 7): the
   * synchronized {@code computeIfAbsent} holds the cache monitor
   * across the whole build — up to {@code MAX_GROUPS + 1} javac
   * compilations — so concurrent advisory resolves on different
   * contexts serialize behind one build. This mirrors the default
   * index's cache pattern; the advisory build is heavier but the
   * advisory surface is an investigation path, not the scan's hot
   * path. Documented, not changed.
   */
  static Optional<AdvisoryJavacIndex> of(AnalysisContext context) {
    Objects.requireNonNull(context, "analysis context");
    if (!JavacSourceSymbolIndex.enabled()) {
      return Optional.empty();
    }
    return Optional.of(
        ADVISORY_CACHE.computeIfAbsent(context, AdvisoryJavacIndex::build));
  }

  /** Resolves one name spelling to its declarations, in build order. */
  List<JavacSourceSymbolIndex.TypeInfo> resolve(String canonicalOrBinaryName) {
    if (canonicalOrBinaryName == null || canonicalOrBinaryName.isEmpty()) {
      return List.of();
    }
    LinkedHashSet<JavacSourceSymbolIndex.TypeInfo> hits = new LinkedHashSet<>();
    hits.addAll(byCanonical.getOrDefault(canonicalOrBinaryName, List.of()));
    hits.addAll(byBinary.getOrDefault(canonicalOrBinaryName, List.of()));
    // The own-declaration surface is TOP_LEVEL/MEMBER only: LOCAL and
    // ANONYMOUS declarations have no usable qualified name.
    return declarations.stream()
        .filter(hits::contains)
        .filter(entry -> !"LOCAL".equals(entry.nestingKind())
            && !"ANONYMOUS".equals(entry.nestingKind()))
        .toList();
  }

  /** The per-file javac ERROR codes, keyed by the unit's normalized path. */
  List<String> errorCodesFor(Path sourceFile) {
    if (sourceFile == null) {
      return List.of();
    }
    return errorCodesByFile.getOrDefault(
        sourceFile.toAbsolutePath().normalize(), List.of());
  }

  /** The build diagnostics (advisory-local, sanitized). */
  List<JavacSourceSymbolIndex.IndexDiagnostic> diagnostics() {
    return diagnostics;
  }

  /**
   * The codes that mark a FAILED advisory build (the #25 contract,
   * scoped to the advisory path): the build's maps are empty and every
   * empty answer is a BUILD failure. Partial degradations — a group
   * skipped ({@code advisory_group_failed}, including javac's
   * source-less global errors, remapped per group), a required
   * classpath entry missing but the compilation proceeding
   * ({@code missing_classpath}), {@code release_clamped},
   * {@code advisory_preparse_unresolved}, {@code advisory_group_cap},
   * {@code duplicate_binary_name} — do NOT fail the build: the maps
   * may be partial with every gap visible in {@link #diagnostics()}
   * (REVIEW_109_IMPL_1 finding 1: degradation is not failure).
   */
  private static final java.util.Set<String> FAILURE_CODES =
      java.util.Set.of("javac_unavailable", "index_build_error", "missing_source");

  /** Whether the advisory build failed (the scoped #25 contract). */
  boolean buildFailed() {
    return diagnostics.stream().anyMatch(row ->
        FAILURE_CODES.contains(row.code()));
  }

  /**
   * Whether the advisory index compiled at a release below the
   * estate's {@code javaRelease} (the partitioner's
   * {@code release_clamped} degradation): name answers from a clamped
   * compilation are not provable at the estate's language level
   * (newer-syntax units poison sibling name resolution), so the
   * advisory javac-first lookup declines to the textual verdict
   * (issue #211).
   */
  boolean releaseClamped() {
    return diagnostics.stream()
        .anyMatch(row -> "release_clamped".equals(row.code()));
  }

  /** The walked files by real-path identity — the site truth. */
  Map<Path, AdvisoryDeclaredRootWalk.WalkedFile> sites() {
    return sites;
  }

  // ------------------------------------------------------------------
  // build
  // ------------------------------------------------------------------

  private static AdvisoryJavacIndex build(AnalysisContext context) {
    List<JavacSourceSymbolIndex.IndexDiagnostic> diagnostics = new ArrayList<>();
    AdvisoryDeclaredRootWalk walk =
        new AdvisoryDeclaredRootWalk(context, new SourceMetadataScanner(context));
    Map<Path, AdvisoryDeclaredRootWalk.WalkedFile> files = walk.filesByIdentity();
    List<Path> units = files.values().stream()
        .map(file -> file.source().path().toAbsolutePath().normalize())
        .sorted(Comparator.comparing(Path::toString))
        .toList();
    // CodeRabbit CR-E on PR #115: the site mapping is captured AT BUILD
    // TIME, keyed by the declaration file's absolute-normalized path —
    // the exact key the extracted TypeInfo.file carries — so the lookup
    // never recomputes a real-path identity at resolve time (the
    // deletion-between-walk-and-resolve divergence is structurally gone).
    Map<Path, AdvisoryDeclaredRootWalk.WalkedFile> sitesByFile =
        declarationSites(files);
    // CodeRabbit CR-B on PR #115 (and round 3: the rows ride the EMPTY
    // build too): the walk's omissions are advisory-local — a consumer
    // of THIS lookup must not have to consult AdvisoryTypeLookup to
    // learn that a declared root was missing or a declared-root file
    // was unparsable (AGENTS: incomplete scans must be visible at the
    // surface that skips them). The spellings render safely — an
    // ABSOLUTE declared path becomes <external>/<fileName> — and
    // neither code is in FAILURE_CODES: a labeled omission is a
    // degradation, not a failure.
    for (String missing : walk.missingDeclaredRoots()) {
      String spelling = AdvisoryDiagnosticScrubber.safeDeclaredSpelling(missing);
      diagnostics.add(JavacSourceSymbolIndex.IndexRenderer.row(
          "missing_source_root",
          "declared root is unavailable: " + spelling, spelling, 0, 0));
    }
    for (String unparsed : walk.unparsedDeclaredFiles()) {
      String spelling = safeFileSpelling(context, unparsed);
      diagnostics.add(JavacSourceSymbolIndex.IndexRenderer.row(
          "advisory_unparsed_unit",
          "declared-root file the read layer could not parse; it is not an "
              + "advisory-javac unit: " + spelling, spelling, 0, 0));
    }
    for (String descriptor : walk.excludedDescriptorFiles()) {
      String spelling = safeFileSpelling(context, descriptor);
      diagnostics.add(JavacSourceSymbolIndex.IndexRenderer.row(
          "advisory_descriptor_excluded",
          "descriptor file excluded from the advisory-javac unit set: "
              + spelling, spelling, 0, 0));
    }
    if (units.isEmpty()) {
      diagnostics.add(JavacSourceSymbolIndex.IndexRenderer.row("missing_source",
          "no declared-root compilation units were discovered for the advisory index",
          "", 0, 0));
      return empty(diagnostics, sitesByFile);
    }
    AdvisoryJavacPartitioner.diagnoseClasspath(context, diagnostics);
    int release = AdvisoryJavacPartitioner.clampedRelease(context, diagnostics);
    JavaCompiler compiler = JavacSourceSymbolIndex.COMPILER.get().get();
    if (compiler == null) {
      diagnostics.add(JavacSourceSymbolIndex.IndexRenderer.row("javac_unavailable",
          "javac is not available; the advisory source-symbol index cannot be built",
          "", 0, 0));
      return empty(diagnostics, sitesByFile);
    }
    return compileAll(context, compiler, walk, units, release, diagnostics,
        sitesByFile);
  }

  /**
   * A root-relative file spelling safe for diagnostics: relative
   * spellings pass through; absolute spellings (an absolute declared
   * root) render repository-relative or as {@code <external>/<fileName>}
   * (CodeRabbit round 3 on PR #115 — never a host path).
   */
  private static String safeFileSpelling(AnalysisContext context, String spelling) {
    try {
      Path path = Path.of(spelling);
      if (!path.isAbsolute()) {
        return spelling;
      }
      return JavacSourceSymbolIndex.IndexRenderer.repositoryRelative(
          context.repositoryRoot(), path);
    } catch (java.nio.file.InvalidPathException error) {
      return "<external>";
    }
  }

  /** The walked entries keyed by the declaration-file path the extraction carries. */
  private static Map<Path, AdvisoryDeclaredRootWalk.WalkedFile> declarationSites(
      Map<Path, AdvisoryDeclaredRootWalk.WalkedFile> files) {
    Map<Path, AdvisoryDeclaredRootWalk.WalkedFile> sites = new LinkedHashMap<>();
    for (AdvisoryDeclaredRootWalk.WalkedFile file : files.values()) {
      sites.put(file.source().path().toAbsolutePath().normalize(), file);
    }
    return sites;
  }

  private static AdvisoryJavacIndex empty(
      List<JavacSourceSymbolIndex.IndexDiagnostic> diagnostics,
      Map<Path, AdvisoryDeclaredRootWalk.WalkedFile> sitesByFile) {
    return new AdvisoryJavacIndex(List.of(), Map.of(), Map.of(), Map.of(),
        List.copyOf(diagnostics), sitesByFile);
  }

  // The RuntimeException catch below is deliberate and mirrors the
  // default build's inventoried catch: any IOException or
  // RuntimeException around the advisory build routes to a present,
  // fail-visible index with an index_build_error row, cached like a
  // success. Per-group failures are contained earlier (the group
  // compiler); this is the whole-build boundary.
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  private static AdvisoryJavacIndex compileAll(
      AnalysisContext context,
      JavaCompiler compiler,
      AdvisoryDeclaredRootWalk walk,
      List<Path> units,
      int release,
      List<JavacSourceSymbolIndex.IndexDiagnostic> diagnostics,
      Map<Path, AdvisoryDeclaredRootWalk.WalkedFile> sitesByFile) {
    AdvisoryJavacPartitioner.PrePass prePass =
        AdvisoryJavacPartitioner.prePass(compiler, units, diagnostics);
    AdvisoryJavacPartitioner.Partition partition =
        AdvisoryJavacPartitioner.partition(units, prePass, diagnostics);
    List<List<Path>> groups = new ArrayList<>(partition.groups());
    if (!partition.tail().isEmpty()) {
      groups.add(partition.tail());
    }
    Map<Path, List<String>> errorCodesByFile = new LinkedHashMap<>();
    List<JavacSourceSymbolIndex.TypeInfo> extracted;
    Path parent = null;
    try {
      parent = Files.createTempDirectory("flpath-advisory-index");
      extracted = AdvisoryJavacGroupCompiler.compileGroups(
          compiler, context, release, groups, diagnostics, errorCodesByFile,
          parent);
    } catch (IOException | RuntimeException error) {
      diagnostics.add(JavacSourceSymbolIndex.IndexRenderer.row("index_build_error",
          AdvisoryDiagnosticScrubber.scrub("the advisory source-symbol index could not be built: "
              + error.getClass().getSimpleName()
              + (error.getMessage() == null ? "" : ": " + error.getMessage()),
              context),
          "", 0, 0));
      return empty(diagnostics, sitesByFile);
    } catch (StackOverflowError error) {
      diagnostics.add(JavacSourceSymbolIndex.IndexRenderer.row("index_build_error",
          AdvisoryDiagnosticScrubber.scrub("javac exhausted its parser stack while building the advisory index",
              context),
          "", 0, 0));
      return empty(diagnostics, sitesByFile);
    } finally {
      if (parent != null) {
        deleteTree(parent);
      }
    }
    if (extracted.isEmpty()) {
      diagnostics.add(JavacSourceSymbolIndex.IndexRenderer.row("index_build_error",
          "no declarations could be extracted from the declared roots", "", 0, 0));
      return empty(diagnostics, sitesByFile);
    }
    return AdvisoryJavacAssembly.assemble(
        extracted, diagnostics, errorCodesByFile, sitesByFile,
        context.repositoryRoot());
  }

  /**
   * Best-effort recursive delete of the advisory build's temp tree
   * (the per-group classpath): returns whether the whole tree was
   * removed; the default build's temp dirs follow the same policy.
   */
  private static boolean deleteTree(Path directory) {
    try (Stream<Path> paths = Files.walk(directory)) {
      for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
        Files.deleteIfExists(path);
      }
      return true;
    } catch (IOException error) {
      return false;
    }
  }
}
