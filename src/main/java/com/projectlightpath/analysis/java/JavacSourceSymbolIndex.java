package com.projectlightpath.analysis.java;

import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.TreePath;
import com.sun.source.util.TreePathScanner;
import com.sun.source.util.Trees;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystemNotFoundException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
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
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.PackageElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.ArrayType;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

/**
 * javac-backed source-symbol index for one analysis context.
 *
 * <p>One javac parse per {@link AnalysisContext}, cached by context identity,
 * exposing annotations, member type shapes, canonical and binary names, and
 * error-type state as immutable records. The seam is gated by the
 * {@code flpath.java.symbolindex} system property (default on since issue
 * #66): {@code -Dflpath.java.symbolindex=false} is the explicit opt-out
 * that keeps the textual path for field bisection.
 *
 * <p>The index never retains the context: every diagnostic path is rendered
 * at build time, and no accessor stores compiler or context objects.
 */
final class JavacSourceSymbolIndex {
  /** Test seam: number of fully successful index builds that ran javac. */
  static final AtomicLong COMPILATIONS = new AtomicLong();

  /** Test seam: compiler supplier, injectable to simulate unavailability. */
  static final AtomicReference<Supplier<JavaCompiler>> COMPILER =
      new AtomicReference<>(ToolProvider::getSystemJavaCompiler);

  private static final Map<AnalysisContext, JavacSourceSymbolIndex> CACHE =
      Collections.synchronizedMap(new WeakHashMap<>());

  private final Map<Path, List<TypeInfo>> typesByFile;
  private final Map<String, List<TypeInfo>> typesByCanonical;
  private final Map<String, List<TypeInfo>> typesByBinary;
  private final Map<Path, List<AnnotationInfo>> packageAnnotationsByFile;
  private final List<IndexDiagnostic> diagnostics;
  private final Map<Path, List<String>> errorCodesByFile;
  private final Map<Path, List<ErrorCodeRow>> errorLinesByFile;
  private final Map<Path, String> contentDigestsByUnit;
  private final long wallMillis;
  private final long peakHeapBytes;

  /** The compiled-unit paths, absolute-normalized (retained from the
   *  build's unit list; empty on a failed build — the belt beside
   *  the buildFailed() conjunct of the consult's gate, and the
   *  membership discriminator behind {@link #compiledStateOf}). */
  private final java.util.Set<Path> compiledUnits;

  /**
   * TRUE when the compile's captured
   * ERROR count reached the raised reporting bound — past it the
   * per-file error capture is incomplete again (the default-limit
   * defect the bound exists to close), so the consult keeps every
   * decline for that compile. Never fires on any scan the source
   * roots realistically admit; the belt exists so the defect cannot
   * silently re-manifest past the bound.
   */
  private final boolean diagnosticsTruncated;

  private JavacSourceSymbolIndex(
      Map<Path, List<TypeInfo>> typesByFile,
      Map<String, List<TypeInfo>> typesByCanonical,
      Map<String, List<TypeInfo>> typesByBinary,
      Map<Path, List<AnnotationInfo>> packageAnnotationsByFile,
      List<IndexDiagnostic> diagnostics,
      Map<Path, List<String>> errorCodesByFile,
      Map<Path, List<ErrorCodeRow>> errorLinesByFile,
      java.util.Set<Path> compiledUnits,
      Map<Path, String> contentDigestsByUnit,
      boolean diagnosticsTruncated,
      long wallMillis,
      long peakHeapBytes) {
    this.typesByFile = typesByFile;
    this.typesByCanonical = typesByCanonical;
    this.typesByBinary = typesByBinary;
    this.packageAnnotationsByFile = packageAnnotationsByFile;
    this.diagnostics = diagnostics;
    this.errorCodesByFile = Map.copyOf(errorCodesByFile);
    this.errorLinesByFile = errorLinesByFile;
    this.compiledUnits = java.util.Set.copyOf(compiledUnits);
    this.contentDigestsByUnit = Map.copyOf(contentDigestsByUnit);
    this.diagnosticsTruncated = diagnosticsTruncated;
    this.wallMillis = wallMillis;
    this.peakHeapBytes = peakHeapBytes;
  }

  /**
   * Reports whether the index seam is enabled. Default ON (issue #66);
   * an explicit {@code "false"} (case-insensitive) opts out. Any other
   * value — absent, {@code "true"}, or unrecognized — keeps the default:
   * the opt-out must be deliberate.
   */
  static boolean enabled() {
    return !"false".equalsIgnoreCase(
        System.getProperty("flpath.java.symbolindex"));
  }

  /** Returns the per-context index, parsed at most once per context instance. */
  static Optional<JavacSourceSymbolIndex> of(AnalysisContext context) {
    Objects.requireNonNull(context, "analysis context");
    if (!enabled()) {
      return Optional.empty();
    }
    return Optional.of(CACHE.computeIfAbsent(context, JavacSourceSymbolIndex::build));
  }

  /** Returns every indexed type sharing a canonical or binary name, deduped. */
  List<TypeInfo> type(String canonicalOrBinaryName) {
    if (canonicalOrBinaryName == null || canonicalOrBinaryName.isEmpty()) {
      return List.of();
    }
    LinkedHashSet<TypeInfo> result = new LinkedHashSet<>();
    result.addAll(typesByCanonical.getOrDefault(canonicalOrBinaryName, List.of()));
    result.addAll(typesByBinary.getOrDefault(canonicalOrBinaryName, List.of()));
    return List.copyOf(result);
  }

  /** Returns the types declared in one source file, by absolute normalized path. */
  List<TypeInfo> typesIn(Path sourceFile) {
    if (sourceFile == null) {
      return List.of();
    }
    return typesByFile.getOrDefault(
        sourceFile.toAbsolutePath().normalize(), List.of());
  }

  /**
   * TRUE when the path was one of the index's compiled units — the
   * POSITIVE membership conjunct of the consult's gate
   * (errorCodesFor-emptiness alone cannot distinguish a CLEAN file
   * from an UNSEEN one; a failed build retains the empty set).
   */
  boolean compiledUnit(Path sourceFile) {
    if (sourceFile == null) {
      return false;
    }
    return compiledUnits.contains(
        sourceFile.toAbsolutePath().normalize());
  }

  /**
   * TRUE when the captured ERROR
   * count reached the raised reporting bound — the compile's
   * diagnostics are then incomplete and per-file
   * {@link #errorCodesFor} emptiness no longer establishes a clean
   * unit. Consulted by the escape-resolution lift gate as the
   * truncation belt.
   */
  boolean diagnosticsTruncated() {
    return diagnosticsTruncated;
  }

  /** Returns the annotations declared in one package-info.java unit. */
  List<AnnotationInfo> packageAnnotations(Path packageInfoFile) {
    if (packageInfoFile == null) {
      return List.of();
    }
    return packageAnnotationsByFile.getOrDefault(
        packageInfoFile.toAbsolutePath().normalize(), List.of());
  }

  /** Returns every member with the given name on all entries sharing the type name. */
  List<MemberInfo> members(String typeName, String memberName) {
    List<MemberInfo> result = new ArrayList<>();
    for (TypeInfo entry : type(typeName)) {
      for (MemberInfo member : entry.members()) {
        if (member.name().equals(memberName)) {
          result.add(member);
        }
      }
    }
    return List.copyOf(result);
  }

  /** Returns the index-level and compiler diagnostics recorded at build time. */
  List<IndexDiagnostic> diagnostics() {
    return diagnostics;
  }

  /**
   * The integrity codes that mark a failed index build (#25's
   * fail-visible contract). Package-visible: {@code JavacReflectionTargets}
   * and {@code buildFailed()} share ONE set so the two fail-close
   * channels cannot drift (review round 3).
   */
  static final java.util.Set<String> INTEGRITY_CODES = java.util.Set.of(
      "index_build_error", "javac_unavailable", "missing_source",
      "missing_classpath", "missing_source_root", "javac_global_error");

  /**
   * Whether the index build failed (the #25 integrity codes): such an
   * index is served fail-visible with empty maps, and every decline it
   * causes is a BUILD failure, not a per-member abstention — the #62
   * channel must stay silent rather than mislabel it.
   */
  boolean buildFailed() {
    return diagnostics.stream().anyMatch(row -> INTEGRITY_CODES.contains(row.code()));
  }

  /**
   * Whether the index compiled at a release below the estate's
   * {@code javaRelease} (the {@code release_clamped} walk-time
   * diagnostic): such a compilation's member shapes are not provable
   * at the estate's language level — newer-syntax units become parse
   * errors that poison sibling name resolution — so shape-authority
   * consumers decline to their textual ladders (issue #211: a
   * degraded index degrades to today's behavior, never to fact
   * loss).
   */
  boolean releaseClamped() {
    return diagnostics.stream()
        .anyMatch(row -> "release_clamped".equals(row.code()));
  }

  /**
   * Returns the deduped compiler ERROR codes recorded for one source
   * file (by absolute normalized path), in recording order — the #62
   * per-member evidence join. Rendering stays display-only: the join is
   * by {@link Path}, never by the rendered diagnostic row path.
   */
  List<String> errorCodesFor(Path sourceFile) {
    if (sourceFile == null) {
      return List.of();
    }
    return errorCodesByFile.getOrDefault(
        sourceFile.toAbsolutePath().normalize(), List.of());
  }

  /**
   * The per-file compiled-state verdict (NOT_COMPILED /
   * COMPILED_ERRORS / COMPILED_CLEAN) with the snapshot fence
   * applied — the branch logic and digest live in
   * {@link JavacSnapshotSupport} (the placement-forced extraction).
   * The DECLINE consults gate on {@link #buildFailed()} and
   * {@link #releaseClamped()} BEFORE consulting; the
   * import-resolution LIFT consult is CLAMP-TOLERANT by its own
   * design (its decoded views are release-independent — the
   * consult's javadoc enumerates the lanes). This accessor never
   * encodes unusability itself.
   */
  CompiledState compiledStateOf(Path sourceFile, String scanCapturedContent) {
    return JavacSnapshotSupport.stateOf(
        compiledUnits, errorCodesByFile, contentDigestsByUnit,
        sourceFile, scanCapturedContent);
  }

  /**
   * The per-file compiler ERROR codes keyed by normalized absolute
   * path: the scan-level degradation sweep's input. The map is the
   * build-time immutable copy — no live aliases escape.
   */
  Map<Path, List<String>> errorCodesByFile() {
    return errorCodesByFile;
  }

  /** The per-file compiled-state verdict: the units javac saw vs the errors recorded. */
  enum CompiledState { NOT_COMPILED, COMPILED_ERRORS, COMPILED_CLEAN }

  /**
   * The member-scoped javac error codes (#76): the codes of the rows
   * whose line lies within the member's inclusive span, deduped by
   * code at join time (the record-time rows keep every (line, code)
   * pair). A row with a NON-POSITIVE line (NOPOSITION) joins every
   * member-level lookup for the file — never silently dropped. An
   * UNKNOWN member position (null, or a non-positive line) falls back
   * to the file-level set: the conservative #62 behavior.
   */
  List<String> errorCodesForMember(Path sourceFile, MemberInfo member) {
    return JavacMemberDiagnostics.memberCodes(
        errorLinesByFile, errorCodesByFile, sourceFile, member);
  }

  /** Wall time of the index build in milliseconds. */
  long wallMillis() {
    return wallMillis;
  }

  /** Peak sampled heap during the index build in bytes. */
  long peakHeapBytes() {
    return peakHeapBytes;
  }

  /** Strips the process temp-directory prefix so messages never leak host paths. */
  static String sanitizeMessage(String message) {
    if (message == null) {
      return "";
    }
    String prefix = System.getProperty("java.io.tmpdir");
    if (prefix == null || prefix.isEmpty()) {
      return message;
    }
    return message.replace(prefix, "<tmp>");
  }

  // The RuntimeException catch below is deliberate and inventoried for manual
  // review: the fail-visible contract routes any IOException or
  // RuntimeException — input scan, supplier, task, or extraction pass — and a
  // parser StackOverflowError into a present index with an index_build_error
  // row, cached like a success. Other Errors (OutOfMemoryError and kin) escape
  // of() by design: catching them would mask JVM-level failure.
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  private static JavacSourceSymbolIndex build(AnalysisContext context) {
    long startNano = System.nanoTime();
    long heapBefore = JavacSnapshotSupport.heapUsed();
    List<IndexDiagnostic> diagnostics = new ArrayList<>();
    try {
      Inputs inputs = new Inputs(context, diagnostics);
      List<Path> units = inputs.units();
      if (units.isEmpty()) {
        return failed(diagnostics, startNano, heapBefore);
      }
      JavaCompiler compiler = COMPILER.get().get();
      if (compiler == null) {
        diagnostics.add(IndexRenderer.row("javac_unavailable",
            "javac is not available; the source-symbol index cannot be built", "", 0, 0));
        return failed(diagnostics, startNano, heapBefore);
      }
      return compile(context, compiler, inputs, units, diagnostics, startNano, heapBefore);
    } catch (IOException | RuntimeException error) {
      diagnostics.add(IndexRenderer.row("index_build_error",
          "the source-symbol index could not be built: " + error.getMessage(), "", 0, 0));
      return failed(diagnostics, startNano, heapBefore);
    } catch (StackOverflowError error) {
      diagnostics.add(IndexRenderer.row("index_build_error",
          "javac exhausted its parser stack while building the index", "", 0, 0));
      return failed(diagnostics, startNano, heapBefore);
    }
  }

  private static JavacSourceSymbolIndex compile(
      AnalysisContext context,
      JavaCompiler compiler,
      Inputs inputs,
      List<Path> unitFiles,
      List<IndexDiagnostic> diagnostics,
      long startNano,
      long heapBefore)
      throws IOException {
    Path sourcepathDir = Files.createTempDirectory("flpath-index-sourcepath");
    Path classesDir = Files.createTempDirectory("flpath-index-classes");
    DiagnosticCollector<JavaFileObject> collector = new DiagnosticCollector<>();
    try (StandardJavaFileManager manager =
        compiler.getStandardFileManager(collector, Locale.ROOT, StandardCharsets.UTF_8)) {
      // The snapshot fence: each unit is read ONCE here — the
      // scanner's own read discipline (one decode contract, drift-free
      // by construction) — and served to javac as in-memory content,
      // so the recorded digest is exactly the digest of what javac
      // compiled and no later disk read can diverge the verdict. An
      // unreadable unit fails the build (index_build_error, the
      // existing RuntimeException path).
      Map<Path, String> digestsByUnitKey = new LinkedHashMap<>();
      Map<Path, String> digestsByCanonicalFile = new LinkedHashMap<>();
      Map<Path, List<Path>> keysByCanonical = new LinkedHashMap<>();
      List<JavaFileObject> unitObjects = new ArrayList<>();
      Map<Path, JavaFileObject> unitByCanonicalFile = new LinkedHashMap<>();
      for (Path unitFile : unitFiles) {
        Path key = unitFile.toAbsolutePath().normalize();
        // ONE canonical resolution per walk key, BEFORE the compile:
        // the alias grouping threaded into the aggregation is provably
        // the grouping javac compiled under — a mid-compile symlink
        // race can no longer regroup it after the fact.
        Path canonicalFile = JavacSnapshotSupport.canonicalFileOf(key);
        List<Path> group = keysByCanonical.computeIfAbsent(
            canonicalFile, ignored -> new ArrayList<>());
        JavaFileObject unit = unitByCanonicalFile.get(canonicalFile);
        if (unit == null) {
          // The FIRST walk spelling's read IS the compiled snapshot:
          // the unit's content and the group's digest both derive from
          // this ONE read (an alias's own second read — and any
          // mid-scan-edit divergence it could carry — no longer
          // exists; the name-compatibility delegate is javac's own
          // object built from the walk path, and the JDK's own
          // FSInfo fallback closes the construction window on a
          // just-deleted path).
          String content = SourceMetadataScannerTextLayer02.readSource(unitFile);
          unit = JavacSnapshotSupport.inMemoryUnit(
              unitFile, content,
              manager.getJavaFileObjects(unitFile).iterator().next());
          unitByCanonicalFile.put(canonicalFile, unit);
          unitObjects.add(unit);
          digestsByCanonicalFile.put(
              canonicalFile, JavacSnapshotSupport.contentDigest(content));
        }
        group.add(key);
        // Every alias's fence basis is the COMPILED SNAPSHOT's digest
        // — a divergent capture through any spelling degrades to
        // NOT_COMPILED (fail-closed), and the alias's membership is
        // its walk key in digestsByUnitKey.
        digestsByUnitKey.put(key, digestsByCanonicalFile.get(canonicalFile));
      }
      Iterable<? extends JavaFileObject> units = unitObjects;
      JavacTask task = (JavacTask) compiler.getTask(
          null, manager, collector,
          options(context, inputs.release(), sourcepathDir, classesDir), null, units);
      Iterable<? extends CompilationUnitTree> parsed = task.parse();
      task.analyze();
      List<Diagnostic<? extends JavaFileObject>> captured =
          List.copyOf(collector.getDiagnostics());
      if (IndexRenderer.hasUnmappableSource(captured)) {
        diagnostics.add(IndexRenderer.row("index_build_error",
            "javac reported an error in a classpath entry the index cannot attribute: "
                + IndexRenderer.firstUnmappableName(captured), "", 0, 0));
        return failed(diagnostics, startNano, heapBefore);
      }
      IndexRenderer.addCompilerDiagnostics(
          context, inputs.roots(), java.util.Set.copyOf(unitFiles), captured, diagnostics);
      // The post-compile aggregation lives in JavacSnapshotSupport
      // (the second GodClass-threshold extraction — a placement
      // change, behavior-identical): the per-file
      // error tables, the snapshot fence's digest map, and the
      // truncation belt's flag.
      JavacSnapshotSupport.CompileAggregates aggregates =
          JavacSnapshotSupport.aggregate(
              captured, digestsByUnitKey, keysByCanonical, MAXERRS);
      Extractor extractor = new Extractor(
          Trees.instance(task), task.getElements(), task.getTypes());
      for (CompilationUnitTree unit : parsed) {
        extractor.scan(unit, null);
      }
      JavacSourceSymbolIndex index =
          extractor.finish(diagnostics, aggregates,
              java.util.Set.copyOf(digestsByUnitKey.keySet()),
              startNano,
              Math.max(heapBefore, JavacSnapshotSupport.heapUsed()));
      COMPILATIONS.incrementAndGet();
      return index;
    } finally {
      JavacSnapshotSupport.deleteRecursively(sourcepathDir);
      JavacSnapshotSupport.deleteRecursively(classesDir);
    }
  }

  private static List<String> options(
      AnalysisContext context, int release, Path sourcepathDir, Path classesDir) {
    List<Path> classpath = new ArrayList<>(context.dependencyClasspath());
    classpath.add(context.applicationClasses());
    return List.of(
        "-proc:none",
        // collect EVERY error (the
        // default 100-error reporting limit silently read post-limit
        // units as clean) and force flow for every unit despite
        // errors (the default stop skips flow once any attribution
        // error exists, hiding OTHER units' flow errors). Probed
        // under BOTH pinned JDKs (17.0.21.1, 25.0.5.1) through the
        // index's own call shape. An option a future JDK rejects
        // throws at task.parse() inside build()'s RuntimeException
        // catch — index_build_error — the fail-visible degradation
        // the AGENTS visibility rule requires (probed: invalid
        // -XDshould-stop values throw IllegalArgumentException from
        // CompileState.valueOf).
        "-Xmaxerrs", Integer.toString(MAXERRS),
        "-XDshould-stop.ifError=FLOW",
        "-encoding", "UTF-8",
        "--release", Integer.toString(release),
        "-classpath", String.join(File.pathSeparator,
            classpath.stream().map(Path::toString).toList()),
        "-sourcepath", sourcepathDir.toString(),
        "-d", classesDir.toString());
  }

  /** The raised reporting bound: javac's default 100
   *  truncated silently; the belt {@link #diagnosticsTruncated()}
   *  guards the tail past this bound. 10,000 bounds the retained
   *  diagnostic rows (the renderer keeps every captured error) at a
   *  few MB in the 1.5 GB-per-slot lane while exceeding any
   *  legitimate scan's error count by two orders of magnitude; a
   *  compile past it keeps every decline (the belt), never a silent
   *  truncation. */
  private static final int MAXERRS = 10_000;

  private static JavacSourceSymbolIndex failed(
      List<IndexDiagnostic> diagnostics, long startNano, long heapBefore) {
    return new JavacSourceSymbolIndex(
        Map.of(), Map.of(), Map.of(), Map.of(), List.copyOf(diagnostics), Map.of(),
        Map.of(), java.util.Set.of(), Map.of(), true,
        JavacSnapshotSupport.elapsedMillis(startNano),
        Math.max(heapBefore, JavacSnapshotSupport.heapUsed()));
  }

  /** Walk-time input checks: units, classpath, and release clamp diagnostics. */
  private static final class Inputs {
    private final AnalysisContext context;
    private final List<IndexDiagnostic> diagnostics;

    Inputs(AnalysisContext context, List<IndexDiagnostic> diagnostics) {
      this.context = context;
      this.diagnostics = diagnostics;
    }

    List<AnalysisContext.SourceRoot> roots() {
      return context.includedSourceRoots();
    }

    int release() {
      return clampedRelease();
    }

    List<Path> units() {
      diagnoseClasspath();
      if (roots().isEmpty()) {
        diagnostics.add(IndexRenderer.row("missing_source",
            "no source roots are included in the analysis scope", "", 0, 0));
        return List.of();
      }
      Map<Path, AnalysisContext.SourceRoot> discovered = new LinkedHashMap<>();
      // Raw (pre-scope-filter) discovery count: distinguishes "no units
      // exist" (missing_source) from "units exist but are scope-excluded"
      // (issue #68: not missing — a legal declared context state). The
      // all-excluded state intentionally yields a CLEAN empty index (no
      // integrity row): its safety rests on walker symmetry for
      // COMPLETENESS — zero scanner files means zero sites that could
      // consult the index — while correctness against fabrication is
      // guarded independently (a scanner file the index never saw
      // abstains: JavacReflectionTargets' absent-owner path returns the
      // no-evidence sentinel). Sequential walk: the counter is
      // deliberately non-atomic.
      long[] rawUnits = {0};
      List<AnalysisContext.SourceRoot> declared =
          context.declaredRootsBySpecificity();
      for (AnalysisContext.SourceRoot root : AnalysisContext.rootsBySpecificity(roots())) {
        collectRoot(root, discovered, declared, rawUnits);
      }
      if (discovered.isEmpty() && rawUnits[0] == 0) {
        diagnostics.add(IndexRenderer.row("missing_source",
            "no compilation units were discovered under the included source roots",
            "", 0, 0));
      }
      return discovered.keySet().stream()
          .sorted(Comparator.comparing(Path::toString))
          .toList();
    }

    private void collectRoot(
        AnalysisContext.SourceRoot root,
        Map<Path, AnalysisContext.SourceRoot> discovered,
        List<AnalysisContext.SourceRoot> declared,
        long[] rawUnits) {
      if (!Files.isDirectory(root.path())) {
        diagnostics.add(IndexRenderer.row("missing_source_root",
            "source root is unavailable: " + IndexRenderer.declaredRootPath(root),
            IndexRenderer.declaredRootPath(root), 0, 0));
        return;
      }
      try (Stream<Path> paths = Files.walk(root.path())) {
        paths.filter(Files::isRegularFile)
            .filter(path -> path.toString().endsWith(".java"))
            .filter(path -> !path.getFileName().toString().equals("module-info.java"))
            .forEach(path -> {
              rawUnits[0]++;
              // Issue #68: a nested excluded or out-of-scope declared root
              // never contributes units to the parent's compilation (the
              // most-specific declared root governs) — the mirror of
              // SourceMetadataScannerState.files().
              if (context.includesSourceFile(path, declared)) {
                discovered.putIfAbsent(
                    path.toAbsolutePath().normalize(), root);
              }
            });
      } catch (IOException error) {
        throw new IllegalStateException(
            "cannot scan source root " + IndexRenderer.declaredRootPath(root), error);
      }
    }

    private void diagnoseClasspath() {
      if (!context.dependencyClasspathRequired()) {
        return;
      }
      if (context.dependencyClasspath().isEmpty()) {
        diagnostics.add(IndexRenderer.row("missing_classpath",
            "the dependency classpath is required but empty", "", 0, 0));
        return;
      }
      for (Path entry : context.dependencyClasspath()) {
        if (!Files.exists(entry)) {
          diagnostics.add(IndexRenderer.row("missing_classpath",
              "required dependency classpath entry is unavailable: " + entry.getFileName(),
              IndexRenderer.repositoryRelative(context.repositoryRoot(), entry), 0, 0));
        }
      }
    }

    private int clampedRelease() {
      int feature = Runtime.version().feature();
      if (context.javaRelease() > feature) {
        diagnostics.add(IndexRenderer.row("release_clamped",
            "java release " + context.javaRelease() + " is above the runtime feature "
                + feature + "; compiling with --release " + feature,
            "", 0, 0));
        return feature;
      }
      return context.javaRelease();
    }
  }

  /** Diagnostic-path rendering: never absolute, per-family rules. */
  static final class IndexRenderer {
    private IndexRenderer() {}

    static IndexDiagnostic row(
        String code, String message, String path, long line, long column) {
      return new IndexDiagnostic(code, sanitizeMessage(message), path, line, column);
    }

    static boolean hasUnmappableSource(List<Diagnostic<? extends JavaFileObject>> captured) {
      return captured.stream().anyMatch(item ->
          item.getKind() == Diagnostic.Kind.ERROR
              && item.getSource() != null
              && sourcePath(item.getSource()) == null);
    }

    static String firstUnmappableName(List<Diagnostic<? extends JavaFileObject>> captured) {
      return captured.stream()
          .filter(item -> item.getKind() == Diagnostic.Kind.ERROR)
          .filter(item -> item.getSource() != null && sourcePath(item.getSource()) == null)
          .map(item -> sourceName(item.getSource()))
          .filter(Objects::nonNull)
          .findFirst()
          .orElse("");
    }

    static void addCompilerDiagnostics(
        AnalysisContext context,
        List<AnalysisContext.SourceRoot> roots,
        java.util.Set<Path> unitFiles,
        List<Diagnostic<? extends JavaFileObject>> captured,
        List<IndexDiagnostic> diagnostics) {
      for (Diagnostic<? extends JavaFileObject> item : captured) {
        if (item.getKind() != Diagnostic.Kind.ERROR) {
          continue;
        }
        JavaFileObject source = item.getSource();
        if (source == null) {
          diagnostics.add(row("javac_global_error",
              item.getMessage(Locale.ROOT), "", item.getLineNumber(),
              item.getColumnNumber()));
          continue;
        }
        Path path = sourcePath(source);
        String rendered = path == null
            ? sourceName(source)
            : unitFiles.contains(path)
                ? unitDisplayPath(context, roots, path)
                : repositoryRelative(context.repositoryRoot(), path);
        diagnostics.add(row(item.getCode(), item.getMessage(Locale.ROOT),
            rendered, item.getLineNumber(), item.getColumnNumber()));
      }
    }

    /**
     * Records the per-file compiler ERROR codes for the #62 per-member
     * evidence join, keyed by the normalized absolute path held at
     * render time (never the rendered row path). The #76 line-keyed
     * companion keeps EVERY (line, code) row — no record-time dedup —
     * for the member-scoped join.
     */
    static void recordErrorCodesByFile(
        List<Diagnostic<? extends JavaFileObject>> captured,
        Map<Path, List<String>> errorCodesByFile,
        Map<Path, List<ErrorCodeRow>> errorLinesByFile) {
      for (Diagnostic<? extends JavaFileObject> item : captured) {
        if (item.getKind() != Diagnostic.Kind.ERROR || item.getSource() == null) {
          continue;
        }
        Path path = sourcePath(item.getSource());
        if (path == null || item.getCode() == null) {
          continue;
        }
        List<String> codes = errorCodesByFile.computeIfAbsent(
            path, ignored -> new ArrayList<>());
        if (!codes.contains(item.getCode())) {
          codes.add(item.getCode());
        }
        errorLinesByFile.computeIfAbsent(path, ignored -> new ArrayList<>())
            .add(new ErrorCodeRow(item.getLineNumber(), item.getCode()));
      }
    }

    static Path sourcePath(JavaFileObject source) {
      try {
        return Path.of(source.toUri()).toAbsolutePath().normalize();
      } catch (IllegalArgumentException | FileSystemNotFoundException error) {
        return null;
      }
    }

    private static String sourceName(JavaFileObject source) {
      if (source == null) {
        return null;
      }
      try {
        Path fileName = Path.of(source.getName()).getFileName();
        return fileName == null ? "<external>" : "<external>/" + fileName;
      } catch (InvalidPathException error) {
        return "<external>";
      }
    }

    private static String unitDisplayPath(
        AnalysisContext context, List<AnalysisContext.SourceRoot> roots, Path file) {
      String display = context.displayPath(file);
      if (!Path.of(display).isAbsolute()) {
        return display;
      }
      return repositoryRelative(context.repositoryRoot(), file);
    }

    static String declaredRootPath(AnalysisContext.SourceRoot root) {
      String declared = root.declaredPath();
      try {
        if (!Path.of(declared).isAbsolute()) {
          return declared;
        }
      } catch (InvalidPathException error) {
        return "<external>";
      }
      Path fileName = root.path().getFileName();
      return fileName == null ? "<external>" : "<external>/" + fileName;
    }

    static String repositoryRelative(Path repositoryRoot, Path path) {
      Path root = repositoryRoot.toAbsolutePath().normalize();
      Path normalized = path.toAbsolutePath().normalize();
      if (normalized.startsWith(root)) {
        return root.relativize(normalized).toString();
      }
      Path fileName = normalized.getFileName();
      return fileName == null ? "<external>" : "<external>/" + fileName;
    }
  }

  /** One-time extraction pass turning the analyzed trees into immutable records. */
  static final class Extractor extends TreePathScanner<Void, Void> {
    private final Trees trees;
    private final ElementReader reader;
    private final Map<Path, List<TypeInfo>> typesByFile = new LinkedHashMap<>();
    private final Map<Path, List<AnnotationInfo>> packageAnnotationsByFile =
        new LinkedHashMap<>();

    Extractor(Trees trees, Elements elements, Types types) {
      this.trees = trees;
      this.reader = new ElementReader(trees, elements, types);
    }

    @Override
    public Void visitClass(ClassTree node, Void unused) {
      TreePath path = getCurrentPath();
      if (trees.getElement(path) instanceof TypeElement element) {
        Path file = IndexRenderer.sourcePath(path.getCompilationUnit().getSourceFile());
        if (file != null) {
          typesByFile.computeIfAbsent(file, ignored -> new ArrayList<>())
              .add(reader.typeInfo(element, file, path.getCompilationUnit()));
        }
      }
      return super.visitClass(node, unused);
    }

    @Override
    public Void visitCompilationUnit(CompilationUnitTree node, Void unused) {
      if (isPackageInfo(node)) {
        collectPackageAnnotations(node);
      }
      return super.visitCompilationUnit(node, unused);
    }

    private static boolean isPackageInfo(CompilationUnitTree node) {
      return node.getSourceFile() != null
          && node.getSourceFile().getName().endsWith("package-info.java");
    }

    private void collectPackageAnnotations(CompilationUnitTree node) {
      Path file = IndexRenderer.sourcePath(node.getSourceFile());
      String packageName = node.getPackageName() == null
          ? "" : node.getPackageName().toString();
      PackageElement pkg = reader.packageElement(packageName);
      if (file != null && pkg != null && !pkg.getAnnotationMirrors().isEmpty()) {
        packageAnnotationsByFile.put(file, pkg.getAnnotationMirrors().stream()
            .map(AnnotationRenderer::info).toList());
      }
    }

    /**
     * The RAW per-file declarations, unflagged (issue #109's advisory
     * seam): the advisory index consumes the extraction WITHOUT the
     * default build's per-group duplicate flagging — its post-merge
     * step flags duplicates across groups instead. The default
     * {@link #finish} path is unchanged.
     */
    Map<Path, List<TypeInfo>> rawTypesByFile() {
      return typesByFile;
    }

    JavacSourceSymbolIndex finish(
        List<IndexDiagnostic> diagnostics,
        JavacSnapshotSupport.CompileAggregates aggregates,
        java.util.Set<Path> compiledUnits,
        long startNano, long peakHeap) {
      Map<Path, List<String>> errorCodesByFile = aggregates.errorCodesByFile();
      Map<Path, List<ErrorCodeRow>> errorLinesByFile = aggregates.errorLinesByFile();
      Map<Path, List<Path>> keysByCanonical = aggregates.keysByCanonical();
      List<TypeInfo> all = typesByFile.values().stream()
          .flatMap(List::stream)
          .toList();      Map<String, List<TypeInfo>> flaggedByBinary = flagDuplicates(all, diagnostics);
      List<TypeInfo> flagged = flaggedByBinary.values().stream()
          .flatMap(List::stream)
          .toList();
      Map<Path, List<TypeInfo>> typesByPath = groupedByPath(flagged);
      // The ALIAS TYPE ASSOCIATION: path-keyed ONLY, after the
      // name-keyed maps (the canonical/binary lookups are
      // spelling-independent, and the copies must never re-enter the
      // duplicate detection). Every alias of a real file receives
      // file-swapped copies of the declared types the ONE parsed unit
      // produced, so the ghost-shadow consults cannot admit through
      // an alias spelling the first spelling would decline.
      for (List<Path> keys : keysByCanonical.values()) {
        if (keys.size() < 2) {
          continue;
        }
        List<TypeInfo> unitTypes = typesByPath.get(keys.get(0));
        if (unitTypes != null) {
          for (int index = 1; index < keys.size(); index++) {
            typesByPath.put(keys.get(index), withFileOf(unitTypes, keys.get(index)));
          }
        }
        // The ALIAS PACKAGE-ANNOTATION ASSOCIATION: a same-basename
        // symlinked package-info spelling returns the SAME
        // annotations as the compiled path — one result per
        // package-info unit, every SAME-BASENAME spelling (a
        // differently-named alias of a package-info is a known
        // corner, documented in the design doc's residuals: the unit
        // compiles under the non-package-info spelling and
        // collection never fires — no production consumer exists
        // today).
        List<AnnotationInfo> unitAnnotations =
            packageAnnotationsByFile.get(keys.get(0));
        if (unitAnnotations != null) {
          for (int index = 1; index < keys.size(); index++) {
            packageAnnotationsByFile.putIfAbsent(keys.get(index), unitAnnotations);
          }
        }
      }
      return new JavacSourceSymbolIndex(
          copyOfLists(typesByPath),
          copyOfLists(groupedByCanonical(flagged)),
          copyOfLists(flaggedByBinary),
          copyOfLists(packageAnnotationsByFile), List.copyOf(diagnostics),
          copyOfCodeLists(errorCodesByFile),
          JavacMemberDiagnostics.copyOfRows(errorLinesByFile),
          java.util.Set.copyOf(compiledUnits),
          Map.copyOf(aggregates.contentDigestsByUnit()),
          aggregates.diagnosticsTruncated(),
          JavacSnapshotSupport.elapsedMillis(startNano), peakHeap);
    }

    /** Deep-copies the per-file error-code lists (no live aliases escape). */
    private static Map<Path, List<String>> copyOfCodeLists(
        Map<Path, List<String>> codes) {
      Map<Path, List<String>> result = new LinkedHashMap<>();
      for (Map.Entry<Path, List<String>> entry : codes.entrySet()) {
        result.put(entry.getKey(), List.copyOf(entry.getValue()));
      }
      return Map.copyOf(result);
    }

    private static Map<String, List<TypeInfo>> flagDuplicates(
        List<TypeInfo> all, List<IndexDiagnostic> diagnostics) {
      Map<String, List<TypeInfo>> byBinary = groupedByBinary(all);
      Map<String, List<TypeInfo>> flagged = new LinkedHashMap<>();
      for (Map.Entry<String, List<TypeInfo>> group : byBinary.entrySet()) {
        boolean duplicate = group.getValue().size() > 1;
        if (duplicate) {
          diagnostics.add(IndexRenderer.row("duplicate_binary_name",
              "binary name " + group.getKey() + " is declared in "
                  + group.getValue().size() + " files: "
                  + group.getValue().stream()
                      .map(entry -> entry.file().getFileName().toString())
                      .collect(java.util.stream.Collectors.joining(", ")),
              group.getValue().get(0).file().getFileName().toString(), 0, 0));
        }
        for (TypeInfo entry : group.getValue()) {
          flagged.computeIfAbsent(group.getKey(), ignored -> new ArrayList<>())
              .add(duplicate ? flaggedCopy(entry) : entry);
        }
      }
      return flagged;
    }

    private static TypeInfo flaggedCopy(TypeInfo entry) {
      return new TypeInfo(entry.canonicalName(), entry.binaryName(), entry.nestingKind(),
          entry.file(), entry.annotations(), entry.members(),
          new TypeShape(entry.shape().declarationKind(), entry.shape().errorType(), true,
              entry.shape().staticType(), entry.shape().publicType(),
              entry.shape().abstractType()),
          entry.supertypes());
    }

    /**
     * File-swapped copies of one unit's declared types for the alias
     * spellings: the records are immutable, the members are shared
     * (their positions are content-relative — the alias's capture is
     * the same content), and only the {@code file} key changes so
     * same-file comparisons through an alias spelling hold.
     */
    private static List<TypeInfo> withFileOf(List<TypeInfo> entries, Path file) {
      List<TypeInfo> result = new ArrayList<>(entries.size());
      for (TypeInfo entry : entries) {
        result.add(new TypeInfo(entry.canonicalName(), entry.binaryName(),
            entry.nestingKind(), file, entry.annotations(), entry.members(),
            entry.shape(), entry.supertypes()));
      }
      return result;
    }

    private static Map<String, List<TypeInfo>> groupedByBinary(List<TypeInfo> entries) {
      Map<String, List<TypeInfo>> result = new LinkedHashMap<>();
      for (TypeInfo entry : entries) {
        result.computeIfAbsent(entry.binaryName(), ignored -> new ArrayList<>())
            .add(entry);
      }
      return result;
    }

    private static Map<String, List<TypeInfo>> groupedByCanonical(List<TypeInfo> entries) {
      Map<String, List<TypeInfo>> result = new LinkedHashMap<>();
      for (TypeInfo entry : entries) {
        if (isLocalOrAnonymous(entry) || entry.canonicalName().isEmpty()) {
          continue;
        }
        result.computeIfAbsent(entry.canonicalName(), ignored -> new ArrayList<>())
            .add(entry);
      }
      return result;
    }

    private static Map<Path, List<TypeInfo>> groupedByPath(List<TypeInfo> entries) {
      Map<Path, List<TypeInfo>> result = new LinkedHashMap<>();
      for (TypeInfo entry : entries) {
        result.computeIfAbsent(entry.file(), ignored -> new ArrayList<>()).add(entry);
      }
      return result;
    }

    private static boolean isLocalOrAnonymous(TypeInfo entry) {
      return entry.nestingKind().equals("LOCAL") || entry.nestingKind().equals("ANONYMOUS");
    }

    private static <K, V> Map<K, List<V>> copyOfLists(Map<K, List<V>> source) {
      Map<K, List<V>> result = new LinkedHashMap<>();
      source.forEach((key, value) -> result.put(key, List.copyOf(value)));
      return Collections.unmodifiableMap(result);
    }
  }

  /** Element-to-record conversion: names, kinds, types, and annotation values. */
  private static final class ElementReader {
    private final Trees trees;
    private final Elements elements;
    private final Types types;
    private final MemberTypeShapes shapes;

    ElementReader(Trees trees, Elements elements, Types types) {
      this.trees = trees;
      this.elements = elements;
      this.types = types;
      this.shapes = new MemberTypeShapes(elements, types);
    }

    PackageElement packageElement(String name) {
      return elements.getPackageElement(name);
    }

    TypeInfo typeInfo(TypeElement element, Path file, CompilationUnitTree unit) {
      return new TypeInfo(
          element.getQualifiedName().toString(),
          elements.getBinaryName(element).toString(),
          element.getNestingKind().toString(),
          file,
          element.getAnnotationMirrors().stream()
              .map(AnnotationRenderer::info).toList(),
          element.getEnclosedElements().stream()
              .filter(ElementReader::isMember)
              .map(member -> memberInfo(member, unit))
              .toList(),
          new TypeShape(declarationKind(element), isError(element.asType()), false,
              // Reflection sees a synthetic enclosing-instance parameter on
              // non-static nested constructors; the static flag lets the
              // reflection-target ladder compare in the reflection domain.
              element.getModifiers().contains(javax.lang.model.element.Modifier.STATIC),
              // Issue #87: class-level accessibility and abstraction feed the
              // ServiceLoader provider-eligibility model.
              element.getModifiers().contains(javax.lang.model.element.Modifier.PUBLIC),
              element.getModifiers().contains(javax.lang.model.element.Modifier.ABSTRACT)),
          supertypes(element));
    }

    /**
     * The DIRECT supertypes of one indexed type (issue #61): the superclass
     * (omitting {@code java.lang.Object}) then the directly implemented
     * interfaces, canonical and erased. An ERROR-kind supertype entry is
     * OMITTED (an unresolvable supertype chain must not publish a wrong
     * canonical spelling; the textual contract ladder still covers the
     * declared spelling) — omission is the conservative direction for an
     * additional match source. The omission set is UNCONDITIONAL — an
     * explicit `implements Annotation` is dropped alongside the implicit
     * one (conservative: omission can only lose matches, never fabricate;
     * the textual contract ladder still covers the declared spelling) —
     * and the comparison is on the erased mirror's CANONICAL rendering, so
     * a type-annotated superclass ({@code extends @Marker Object}) cannot
     * slip past a raw toString check (review rounds 1 and 2).
     *
     * <p>#210 CR-2 interaction: the unconditional omission makes a
     * published list INCOMPLETE whenever a candidate mixes an omitted
     * and a published supertype — the matching ladder's veto arm
     * therefore skips the shape comparison for the implicitly-omitted
     * names ({@link #isImplicitSupertype}), preserving this method's
     * "omission can only lose matches" invariant under the veto.
     */
    private List<String> supertypes(TypeElement element) {
      List<String> result = new ArrayList<>();
      TypeMirror superclass = element.getSuperclass();
      if (superclass != null
          && superclass.getKind() == javax.lang.model.type.TypeKind.DECLARED) {
        addSupertype(result, superclass);
      }
      for (TypeMirror mirror : element.getInterfaces()) {
        addSupertype(result, mirror);
      }
      return List.copyOf(result);
    }

    private void addSupertype(List<String> result, TypeMirror mirror) {
      if (isError(mirror)) {
        return;
      }
      String canonical = shapes.canonicalType(mirror);
      if (!IMPLICIT_SUPERTYPES.contains(canonical)) {
        result.add(canonical);
      }
    }

    private MemberInfo memberInfo(Element element, CompilationUnitTree unit) {
      boolean executable = element.getKind() == ElementKind.METHOD
          || element.getKind() == ElementKind.CONSTRUCTOR;
      List<? extends VariableElement> parameters =
          executable ? ((ExecutableElement) element).getParameters() : List.of();
      return new MemberInfo(
          memberName(element),
          memberKind(element),
          element.getAnnotationMirrors().stream()
              .map(AnnotationRenderer::info).toList(),
          new MemberTypes(
              parameters.stream()
                  .map(variable -> shapes.canonicalType(variable.asType()))
                  .toList(),
              memberReturnType(element),
              parameters.stream()
                  .map(variable -> shapes.binaryType(variable.asType()))
                  .toList(),
              memberBinaryReturnType(element)),
          parameters.stream()
              .map(variable -> variable.getAnnotationMirrors().stream()
                  .map(AnnotationRenderer::info).toList())
              .toList(),
          memberHasErrorType(element, executable),
          // getMethod/getConstructor return public members only, so the
          // reflection-target ladder (issue #25) needs the visibility.
          element.getModifiers().contains(javax.lang.model.element.Modifier.PUBLIC),
          // Issue #165: the JEP 512 launch protocol distinguishes static
          // from instance mains in its evidence spelling (TypeShape's
          // staticType is the type-level precedent).
          element.getModifiers().contains(javax.lang.model.element.Modifier.STATIC),
          memberPosition(element, unit),
          // Issue #87: the JLS access level of the member for the
          // provider-eligibility constructor test.
          memberAccess(element));
    }

    /**
     * The member's source line span (#76), delegated to
     * {@link JavacMemberDiagnostics} (the PMD-forced extraction).
     */
    private MemberPosition memberPosition(Element element, CompilationUnitTree unit) {
      return JavacMemberDiagnostics.position(trees, element, unit);
    }

    private static boolean isMember(Element element) {
      return switch (element.getKind()) {
        case METHOD, CONSTRUCTOR, FIELD, ENUM_CONSTANT -> true;
        default -> false;
      };
    }

    /** Constructors carry the enclosing type's simple name, not javac's {@code <init>}. */
    private static String memberName(Element element) {
      if (element.getKind() == ElementKind.CONSTRUCTOR
          && element.getEnclosingElement() instanceof TypeElement owner) {
        return owner.getSimpleName().toString();
      }
      return element.getSimpleName().toString();
    }

    /**
     * The member's JLS access level (issue #87): public, protected, package,
     * or private. Deliberately branch-free so the reader's weight stays at
     * its baselined level.
     */
    private static final java.util.List<javax.lang.model.element.Modifier> ACCESS_MODIFIERS =
        java.util.List.of(
            javax.lang.model.element.Modifier.PUBLIC,
            javax.lang.model.element.Modifier.PROTECTED,
            javax.lang.model.element.Modifier.PRIVATE);
    private static final java.util.List<String> ACCESS_LEVELS =
        java.util.List.of("public", "protected", "private");

    private static String memberAccess(Element element) {
      return java.util.stream.IntStream.range(0, ACCESS_MODIFIERS.size())
          .filter(index -> element.getModifiers().contains(ACCESS_MODIFIERS.get(index)))
          .mapToObj(ACCESS_LEVELS::get)
          .findFirst()
          .orElse("package");
    }

    private static String memberKind(Element element) {
      return switch (element.getKind()) {
        case METHOD -> "method";
        case CONSTRUCTOR -> "constructor";
        case ENUM_CONSTANT -> "enum_constant";
        default -> "field";
      };
    }

    private String memberReturnType(Element element) {
      if (element.getKind() == ElementKind.CONSTRUCTOR) {
        return "void";
      }
      if (element.getKind() == ElementKind.METHOD) {
        return shapes.canonicalType(((ExecutableElement) element).getReturnType());
      }
      // Fields and enum constants carry their declared type (issue #61:
      // field injection shape matching); the empty string only remains
      // for member kinds with no type at all.
      return shapes.canonicalType(element.asType());
    }

    private String memberBinaryReturnType(Element element) {
      if (element.getKind() == ElementKind.CONSTRUCTOR) {
        return "void";
      }
      if (element.getKind() == ElementKind.METHOD) {
        return shapes.binaryType(((ExecutableElement) element).getReturnType());
      }
      return shapes.binaryType(element.asType());
    }

    private boolean memberHasErrorType(Element element, boolean executable) {
      if (isError(element.asType())) {
        return true;
      }
      if (executable) {
        // The return type is part of the member's shape: an unresolved
        // return must not surface as an unqualified "canonical" spelling,
        // so it blocks the member like an unresolved parameter. The
        // residual unresolved shapes are SCOPING failures (JLS 6.5.5.1 —
        // e.g. an unqualified sibling nested type) or genuinely missing
        // classpath types, never joint-compilation gaps: the index compiles
        // the full selected source set in one task, so cross-file
        // references among selected files resolve.
        // The ERASED return is checked too: a type variable with an
        // unresolved bound (e.g. <T extends missing.Thing>) has a non-error
        // declared mirror but erases to an error type, whose rendered
        // spelling would otherwise be published as a canonical answer.
        // Valid bounds (<T extends Number>) stay eligible.
        if (element.getKind() == ElementKind.METHOD) {
          TypeMirror returnType = ((ExecutableElement) element).getReturnType();
          if (isError(returnType) || isError(types.erasure(returnType))) {
            return true;
          }
        }
        return ((ExecutableElement) element).getParameters().stream()
            .anyMatch(variable -> isError(variable.asType())
                || isError(types.erasure(variable.asType())));
      }
      // Fields erasure check (CodeRabbit on PR #115): a type-variable
      // field mirror is not ERROR-kind, but its ERASURE is the erasure
      // of the leftmost bound (JLS 4.6) — an unresolved bound would
      // otherwise render its spelling as a verified canonical shape.
      // The advisory javac path surfaces excluded-root fields, making
      // this reachable; the check mirrors the executable branch.
      return isError(types.erasure(element.asType()));
    }

    private static String declarationKind(TypeElement element) {
      return switch (element.getKind()) {
        case INTERFACE -> "interface";
        case ENUM -> "enum";
        case RECORD -> "record";
        case ANNOTATION_TYPE -> "annotation_type";
        default -> "class";
      };
    }

    private static boolean isError(TypeMirror mirror) {
      if (mirror.getKind() == TypeKind.ERROR) {
        return true;
      }
      // An array of an unresolved component (Missing[]) is ARRAY-kinded, not
      // ERROR-kinded; the component must be checked recursively.
      return mirror.getKind() == TypeKind.ARRAY
          && isError(((ArrayType) mirror).getComponentType());
    }
  }

  /**
   * Canonical and binary type-spelling rendering for member shapes. Split
   * from {@code ElementReader} for PMD's GodClass threshold; behavior is
   * identical to the inlined form.
   */
  private static final class MemberTypeShapes {
    private final Elements elements;
    private final Types types;

    MemberTypeShapes(Elements elements, Types types) {
      this.elements = elements;
      this.types = types;
    }

    String canonicalType(TypeMirror mirror) {
      TypeMirror erased = types.erasure(mirror);
      return switch (erased.getKind()) {
        case ARRAY -> canonicalType(((ArrayType) erased).getComponentType()) + "[]";
        case DECLARED, ERROR -> declaredName(erased);
        default -> erased.toString();
      };
    }

    private static String declaredName(TypeMirror erased) {
      if (erased instanceof DeclaredType declared
          && declared.asElement() instanceof TypeElement named) {
        String qualified = named.getQualifiedName().toString();
        return qualified.isEmpty() ? named.getSimpleName().toString() : qualified;
      }
      return erased.toString();
    }

    /**
     * The binary spelling of one mirror ({@code Elements.getBinaryName}),
     * mirroring {@link #canonicalType}: erasure first, arrays append
     * {@code []}, primitives keep their spelling. An ERROR mirror renders
     * blank — unreachable in practice because {@code memberHasErrorType}
     * blocks the member, kept for defensive parity with the canonical
     * blank rule.
     */
    String binaryType(TypeMirror mirror) {
      TypeMirror erased = types.erasure(mirror);
      return switch (erased.getKind()) {
        case ARRAY -> binaryType(((ArrayType) erased).getComponentType()) + "[]";
        case DECLARED -> declaredBinaryName(erased);
        case ERROR -> "";
        default -> erased.toString();
      };
    }

    private String declaredBinaryName(TypeMirror erased) {
      if (erased instanceof DeclaredType declared
          && declared.asElement() instanceof TypeElement named) {
        return elements.getBinaryName(named).toString();
      }
      return "";
    }
  }
  /** Annotation mirrors rendered to canonical names and stable value strings. */
  private static final class AnnotationRenderer {
    private AnnotationRenderer() {}

    static AnnotationInfo info(AnnotationMirror mirror) {
      String canonical = mirror.getAnnotationType().asElement() instanceof TypeElement named
          ? named.getQualifiedName().toString()
          : mirror.getAnnotationType().toString();
      Map<String, String> values = new LinkedHashMap<>();
      mirror.getElementValues().forEach((key, value) ->
          values.put(key.getSimpleName().toString(), render(value)));
      return new AnnotationInfo(canonical, Collections.unmodifiableMap(values));
    }

    private static String render(AnnotationValue value) {
      Object unwrapped = value.getValue();
      if (unwrapped instanceof String text) {
        return "\"" + escaped(text) + "\"";
      }
      if (unwrapped instanceof Character character) {
        // #48: a char member renders through the same escape helper,
        // quote-wrapped, so renderer output never carries a bare
        // backslash or quote outside an escaped string context (the
        // renderIsUsable skip-rule precondition).
        return "\"" + escaped(character.toString()) + "\"";
      }
      if (unwrapped instanceof VariableElement enumConstant) {
        return enumConstant.getEnclosingElement() instanceof TypeElement owner
            ? owner.getQualifiedName() + "." + enumConstant.getSimpleName()
            : enumConstant.getSimpleName().toString();
      }
      if (unwrapped instanceof TypeMirror classLiteral) {
        return classLiteral instanceof DeclaredType declared
            && declared.asElement() instanceof TypeElement named
                ? named.getQualifiedName().toString()
                : classLiteral.toString();
      }
      if (unwrapped instanceof List<?> array) {
        return array.stream()
            .map(item -> render((AnnotationValue) item))
            .collect(Collectors.joining(", ", "{", "}"));
      }
      if (unwrapped instanceof AnnotationMirror nested) {
        return renderNested(nested);
      }
      return String.valueOf(unwrapped);
    }

    /**
     * Escapes one string or char value into its Java string-literal
     * interior (#48): {@code \} and {@code "} per the literal rules, the
     * JLS letter escapes for the control characters b t n f r, a
     * backslash-u hex spelling for any remaining control character,
     * and the raw character otherwise (non-ASCII included). The
     * rendered values are fed to the UNCHANGED textual leaf functions,
     * which read the source spelling — emitting the literal spelling
     * keeps the mirror extraction identical to the textual one. A source
     * that spells the same value through backslash-u hex or octal
     * escapes is a documented residual (PLAN-85 section 3).
     *
     * <p>Every backslash in renderer output comes from this helper, so
     * each is followed by its escaped character — the precondition
     * {@code renderIsUsable}'s skip rule rests on. New render arms must
     * route backslash- or quote-bearing values through here (or quote-
     * wrap them escaped) to keep that invariant.
     */
    private static String escaped(String text) {
      StringBuilder rendered = new StringBuilder(text.length() * 2 + 2);
      for (int index = 0; index < text.length(); index++) {
        char character = text.charAt(index);
        switch (character) {
          case '\\' -> rendered.append("\\\\");
          case '"' -> rendered.append("\\\"");
          case '\b' -> rendered.append("\\b");
          case '\t' -> rendered.append("\\t");
          case '\n' -> rendered.append("\\n");
          case '\f' -> rendered.append("\\f");
          case '\r' -> rendered.append("\\r");
          default -> {
            if (character < 0x20 || character == 0x7F) {
              rendered.append(String.format("\\u%04x", (int) character));
            } else {
              rendered.append(character);
            }
          }
        }
      }
      return rendered.toString();
    }

    private static String renderNested(AnnotationMirror nested) {
      String canonical =
          nested.getAnnotationType().asElement() instanceof TypeElement named
              ? named.getQualifiedName().toString()
              : nested.getAnnotationType().toString();
      if (nested.getElementValues().isEmpty()) {
        return "@" + canonical;
      }
      String joined = nested.getElementValues().entrySet().stream()
          .map(entry -> entry.getKey().getSimpleName() + "=" + render(entry.getValue()))
          .collect(Collectors.joining(", "));
      return "@" + canonical + "(" + joined + ")";
    }
  }

  /** Declaration kind plus the error, duplicate-binary-name, access and abstraction flags of one type. */
  record TypeShape(String declarationKind, boolean errorType, boolean duplicateBinaryName,
      boolean staticType, boolean publicType, boolean abstractType) {}

  /** Supertypes omitted from {@link TypeInfo#supertypes()}, implicit or explicit. */
  private static final java.util.Set<String> IMPLICIT_SUPERTYPES =
      java.util.Set.of("java.lang.Object", "java.lang.annotation.Annotation");

  /**
   * Reports whether one canonical name is an implicitly-omitted
   * supertype ({@code Object}, {@code Annotation}). Package-private:
   * the #210 CR-2 veto arm skips the shape comparison for these —
   * the omission is unconditional (a candidate mixing an omitted and a
   * published supertype publishes an incomplete list), so a veto here
   * would selectively hide the candidates whose TRUE supertype is the
   * omitted one.
   */
  static boolean isImplicitSupertype(String canonicalName) {
    return IMPLICIT_SUPERTYPES.contains(canonicalName);
  }

  /** One indexed type declaration. */
  record TypeInfo(
      String canonicalName,
      String binaryName,
      String nestingKind,
      Path file,
      List<AnnotationInfo> annotations,
      List<MemberInfo> members,
      TypeShape shape,
      List<String> supertypes) {}

  /** One indexed member declaration. */
  record MemberInfo(
      String name,
      String kind,
      List<AnnotationInfo> annotations,
      MemberTypes types,
      List<List<AnnotationInfo>> parameterAnnotations,
      boolean errorType,
      boolean publicMember,
      boolean staticMember,
      MemberPosition position,
      String access) {

    /** Canonical erased parameter spellings ({@code java.lang.String[]}). */
    List<String> parameterTypes() {
      return types.parameterTypes();
    }

    /** Canonical erased return spelling; {@code void} for constructors. */
    String returnType() {
      return types.returnType();
    }

    /** Binary parameter spellings ({@code java.lang.String[]}). */
    List<String> parameterBinaryTypes() {
      return types.parameterBinaryTypes();
    }

    /** Binary return spelling; {@code void} for constructors. */
    String returnBinaryType() {
      return types.returnBinaryType();
    }
  }

  /** Canonical and binary type shapes of one member, kept in one fold. */
  record MemberTypes(
      List<String> parameterTypes,
      String returnType,
      List<String> parameterBinaryTypes,
      String returnBinaryType) {}

  /** One annotation with its rendered element values. */
  record AnnotationInfo(String canonicalName, Map<String, String> values) {}

  /**
   * The source line span of one indexed member (issue #76): inclusive
   * 1-based lines for the per-member javac diagnostics join, plus the
   * source char offsets (issue #165 appendix B: the same-line member
   * discriminator). Null (or a non-positive line) means UNKNOWN position —
   * synthetic members have no tree, and an implicit constructor's end
   * position is NOPOSITION (a point span at its start, carrying the REAL
   * start offset; -1 is reserved for wholly-unknown offsets).
   */
  record MemberPosition(
      long startLine, long endLine, long startOffset, long endOffset) {

    /** The point-span form for members whose end position is NOPOSITION. */
    static MemberPosition point(long line, long startOffset) {
      return new MemberPosition(line, line, startOffset, -1);
    }
  }

  /** One recorded javac error row for the per-member join (#76). */
  record ErrorCodeRow(long line, String code) {}

  /** One diagnostic row; path is never absolute. */
  record IndexDiagnostic(String code, String message, String path, long line, long column) {}
}
