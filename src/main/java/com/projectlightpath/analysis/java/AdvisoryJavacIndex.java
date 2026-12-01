package com.projectlightpath.analysis.java;

import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.Tree;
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
 * a parse-only pre-pass derives every unit's declared FLAT BINARY
 * names; a greedy partition splits the units into conflict-free
 * groups (no two files in one group declare the same flat name — a
 * one-task compilation POISONS duplicate declarations, the
 * spike-verified javac behavior); groups compile in order with the
 * earlier groups' generated class output chained onto the classpath
 * (so test-code references to production types resolve); duplicates
 * are flagged in a post-merge step so the never-collapse contract
 * holds. The partition is an optimization whose failure mode is the
 * VISIBLE duplicate-class poisoning (errorTypes + javac error codes),
 * never silent corruption.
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

  private AdvisoryJavacIndex(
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

  /** Whether the advisory build failed (the #25 integrity codes). */
  boolean buildFailed() {
    return diagnostics.stream().anyMatch(row ->
        JavacSourceSymbolIndex.INTEGRITY_CODES.contains(row.code()));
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
    if (units.isEmpty()) {
      diagnostics.add(JavacSourceSymbolIndex.IndexRenderer.row("missing_source",
          "no declared-root compilation units were discovered for the advisory index",
          "", 0, 0));
      return empty(diagnostics, walk);
    }
    diagnoseClasspath(context, diagnostics);
    int release = clampedRelease(context, diagnostics);
    JavaCompiler compiler = JavacSourceSymbolIndex.COMPILER.get().get();
    if (compiler == null) {
      diagnostics.add(JavacSourceSymbolIndex.IndexRenderer.row("javac_unavailable",
          "javac is not available; the advisory source-symbol index cannot be built",
          "", 0, 0));
      return empty(diagnostics, walk);
    }
    try {
      return compileAll(context, compiler, walk, units, release, diagnostics);
    } catch (IOException | RuntimeException error) {
      diagnostics.add(JavacSourceSymbolIndex.IndexRenderer.row("index_build_error",
          "the advisory source-symbol index could not be built: " + error.getMessage(),
          "", 0, 0));
      return empty(diagnostics, walk);
    } catch (StackOverflowError error) {
      diagnostics.add(JavacSourceSymbolIndex.IndexRenderer.row("index_build_error",
          "javac exhausted its parser stack while building the advisory index",
          "", 0, 0));
      return empty(diagnostics, walk);
    }
  }

  private static AdvisoryJavacIndex empty(
      List<JavacSourceSymbolIndex.IndexDiagnostic> diagnostics,
      AdvisoryDeclaredRootWalk walk) {
    return new AdvisoryJavacIndex(List.of(), Map.of(), Map.of(), Map.of(),
        List.copyOf(diagnostics), walk.filesByIdentity());
  }

  private static AdvisoryJavacIndex compileAll(
      AnalysisContext context,
      JavaCompiler compiler,
      AdvisoryDeclaredRootWalk walk,
      List<Path> units,
      int release,
      List<JavacSourceSymbolIndex.IndexDiagnostic> diagnostics)
      throws IOException {
    PrePass prePass = prePass(compiler, units, diagnostics);
    Partition partition =
        partition(units, prePass, diagnostics);
    List<JavacSourceSymbolIndex.TypeInfo> extracted = new ArrayList<>();
    Map<Path, List<String>> errorCodesByFile = new LinkedHashMap<>();
    List<List<Path>> groups = partition.groups();
    if (!partition.tail().isEmpty()) {
      groups.add(partition.tail());
    }
    Path parent = Files.createTempDirectory("flpath-advisory-index");
    try {
      Path sourcepathDir = Files.createDirectories(parent.resolve("empty-sourcepath"));
      List<Path> chained = new ArrayList<>();
      for (int index = 0; index < groups.size(); index++) {
        List<Path> group = groups.get(index);
        if (group.isEmpty()) {
          continue;
        }
        Path groupDir = Files.createDirectories(parent.resolve("group-" + index));
        compileGroup(context, compiler, group, groupDir, chained,
            sourcepathDir, release, diagnostics, errorCodesByFile, extracted,
            index < groups.size() - 1);
        chained.add(groupDir);
      }
    } finally {
      deleteTree(parent);
    }
    if (extracted.isEmpty()) {
      diagnostics.add(JavacSourceSymbolIndex.IndexRenderer.row("index_build_error",
          "no declarations could be extracted from the declared roots", "", 0, 0));
      return new AdvisoryJavacIndex(List.of(), Map.of(), Map.of(), Map.of(),
          List.copyOf(diagnostics), walk.filesByIdentity());
    }
    return assemble(extracted, diagnostics, errorCodesByFile, walk);
  }

  /**
   * One group's compilation: parse, analyze, extract (the shared
   * {@link JavacSourceSymbolIndex.Extractor} seam, RAW — no duplicate
   * flagging), record diagnostics and per-file error codes, then
   * {@code generate()} so LATER groups can resolve this group's types
   * through the chained classpath. Failures degrade THIS group only
   * (REVIEW_109_2/3: the catch set mirrors the default build's exact
   * set, {@code StackOverflowError} included — the tail group holding
   * pre-parse-failure files is the most likely thrower).
   */
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  private static void compileGroup(
      AnalysisContext context,
      JavaCompiler compiler,
      List<Path> group,
      Path groupDir,
      List<Path> chained,
      Path sourcepathDir,
      int release,
      List<JavacSourceSymbolIndex.IndexDiagnostic> diagnostics,
      Map<Path, List<String>> errorCodesByFile,
      List<JavacSourceSymbolIndex.TypeInfo> extracted,
      boolean generate) {
    DiagnosticCollector<JavaFileObject> collector = new DiagnosticCollector<>();
    try (StandardJavaFileManager manager =
        compiler.getStandardFileManager(collector, Locale.ROOT, StandardCharsets.UTF_8)) {
      List<String> classpath = new ArrayList<>();
      for (Path entry : context.dependencyClasspath()) {
        classpath.add(entry.toString());
      }
      classpath.add(context.applicationClasses().toString());
      for (Path dir : chained) {
        classpath.add(dir.toString());
      }
      JavacTask task = (JavacTask) compiler.getTask(
          null, manager, collector,
          List.of(
              "-proc:none",
              "-encoding", "UTF-8",
              "--release", Integer.toString(release),
              "-classpath", String.join(File.pathSeparator, classpath),
              "-sourcepath", sourcepathDir.toString(),
              "-d", groupDir.toString()),
          null, manager.getJavaFileObjectsFromPaths(group));
      Iterable<? extends CompilationUnitTree> parsed = task.parse();
      task.analyze();
      List<Diagnostic<? extends JavaFileObject>> captured =
          List.copyOf(collector.getDiagnostics());
      if (JavacSourceSymbolIndex.IndexRenderer.hasUnmappableSource(captured)) {
        diagnostics.add(JavacSourceSymbolIndex.IndexRenderer.row(
            "advisory_group_failed",
            "a group compilation was skipped: javac reported an error in a "
                + "classpath entry the index cannot attribute: "
                + JavacSourceSymbolIndex.IndexRenderer.firstUnmappableName(captured),
            "", 0, 0));
        return;
      }
      List<JavacSourceSymbolIndex.IndexDiagnostic> scrubbed =
          new ScrubbingDiagnostics(context.repositoryRoot());
      JavacSourceSymbolIndex.IndexRenderer.addCompilerDiagnostics(
          context, context.declaredRootsBySpecificity(), Set.copyOf(group),
          captured, scrubbed);
      diagnostics.addAll(scrubbed);
      JavacSourceSymbolIndex.IndexRenderer.recordErrorCodesByFile(
          captured, errorCodesByFile, new LinkedHashMap<>());
      JavacSourceSymbolIndex.Extractor extractor =
          new JavacSourceSymbolIndex.Extractor(
              Trees.instance(task), task.getElements(), task.getTypes());
      for (CompilationUnitTree unit : parsed) {
        extractor.scan(unit, null);
      }
      extracted.addAll(
          extractor.rawTypesByFile().values().stream().flatMap(List::stream).toList());
      AdvisoryJavacMemberLookup.ADVISORY_COMPILATIONS.incrementAndGet();
      if (generate) {
        task.generate();
      }
    } catch (IOException | RuntimeException error) {
      diagnostics.add(JavacSourceSymbolIndex.IndexRenderer.row(
          "advisory_group_failed",
          "a group compilation failed and was skipped: " + error.getMessage(),
          "", 0, 0));
    } catch (StackOverflowError error) {
      diagnostics.add(JavacSourceSymbolIndex.IndexRenderer.row(
          "advisory_group_failed",
          "javac exhausted its parser stack in one group; that group was skipped",
          "", 0, 0));
    }
  }

  // ------------------------------------------------------------------
  // the pre-pass: flat binary names per unit
  // ------------------------------------------------------------------

  private record PrePass(Map<Path, Set<String>> identities, List<Path> unresolved) {}

  /**
   * A parse-only pass deriving every unit's declared flat binary names
   * ({@code pkg.Top$Nested} — the collision key javac's duplicate-class
   * check uses). ANONYMOUS declarations are skipped (no name
   * pre-analysis); LOCAL declarations are included by simple name — an
   * over-approximation that can only add groups, never poison one. A
   * unit whose parse throws, or that yields zero declared names, is
   * isolated into the trailing group and recorded
   * ({@code advisory_preparse_unresolved}): never silently dropped,
   * never allowed to poison a resolved group with unregistered
   * identities. A whole-set parse failure falls back to per-unit
   * parsing so one pathological file does not discard every identity.
   */
  private static PrePass prePass(
      JavaCompiler compiler,
      List<Path> units,
      List<JavacSourceSymbolIndex.IndexDiagnostic> diagnostics) {
    Map<Path, Set<String>> identities = new LinkedHashMap<>();
    List<Path> unresolved = new ArrayList<>();
    try {
      runPrePass(compiler, units, identities);
    } catch (IOException | RuntimeException | StackOverflowError error) {
      identities.clear();
      for (Path unit : units) {
        try {
          runPrePass(compiler, List.of(unit), identities);
        } catch (IOException | RuntimeException | StackOverflowError solo) {
          unresolved.add(unit);
        }
      }
    }
    for (Path unit : units) {
      Set<String> names = identities.get(unit);
      if (names == null || names.isEmpty()) {
        if (!unresolved.contains(unit)) {
          unresolved.add(unit);
        }
      }
    }
    if (!unresolved.isEmpty()) {
      diagnostics.add(JavacSourceSymbolIndex.IndexRenderer.row(
          "advisory_preparse_unresolved",
          unresolved.size() + " declared-root unit(s) could not be parsed for "
              + "partition identities and were isolated into the trailing group",
          "", 0, 0));
    }
    return new PrePass(identities, unresolved);
  }

  private static void runPrePass(
      JavaCompiler compiler,
      List<Path> units,
      Map<Path, Set<String>> identities) throws IOException {
    DiagnosticCollector<JavaFileObject> collector = new DiagnosticCollector<>();
    try (StandardJavaFileManager manager =
        compiler.getStandardFileManager(collector, Locale.ROOT, StandardCharsets.UTF_8)) {
      JavacTask task = (JavacTask) compiler.getTask(
          null, manager, collector,
          List.of("-proc:none", "-encoding", "UTF-8"),
          null, manager.getJavaFileObjectsFromPaths(units));
      for (CompilationUnitTree unit : task.parse()) {
        Path path =
            JavacSourceSymbolIndex.IndexRenderer.sourcePath(unit.getSourceFile());
        Set<String> names = new LinkedHashSet<>();
        if (path != null) {
          String pkg = unit.getPackageName() == null
              ? "" : unit.getPackageName().toString();
          for (Tree decl : unit.getTypeDecls()) {
            if (decl instanceof ClassTree clazz) {
              collectFlatNames(clazz, pkg, names);
            }
          }
        }
        identities.put(path, names);
      }
    }
  }

  /**
   * Derives the flat binary names of one top-level declaration and
   * every NAMED declaration nested anywhere inside it (member nesting
   * and locals in bodies — the TreeScanner descends through method
   * bodies; a local's name lacks javac's counter, an over-approximation
   * in the safe direction).
   */
  private static void collectFlatNames(
      ClassTree clazz, String pkg, Set<String> out) {
    String simple = clazz.getSimpleName().toString();
    if (simple.isEmpty()) {
      return;
    }
    String flat = pkg.isEmpty() ? simple : pkg + "." + simple;
    out.add(flat);
    com.sun.source.util.TreeScanner<Void, String> scanner =
        new com.sun.source.util.TreeScanner<>() {
          @Override
          public Void visitClass(ClassTree node, String enclosing) {
            String name = node.getSimpleName().toString();
            if (name.isEmpty()) {
              return super.visitClass(node, enclosing);
            }
            String nested = enclosing + "$" + name;
            out.add(nested);
            return super.visitClass(node, nested);
          }
        };
    for (Tree member : clazz.getMembers()) {
      member.accept(scanner, flat);
    }
  }

  // ------------------------------------------------------------------
  // the partition
  // ------------------------------------------------------------------

  private record Partition(List<List<Path>> groups, List<Path> tail) {}

  /**
   * Greedy conflict-free partition (REVIEW_109_1/2/3): each unit (in
   * deterministic sorted-path order) joins the lowest-indexed group
   * where none of its flat names is present; units that would need a
   * group beyond {@link #MAX_GROUPS} are moved into the trailing tail
   * group with a visible {@code advisory_group_cap} degradation — the
   * cost is capped, the overflow stays labeled.
   */
  private static Partition partition(
      List<Path> units,
      PrePass prePass,
      List<JavacSourceSymbolIndex.IndexDiagnostic> diagnostics) {
    List<List<Path>> groups = new ArrayList<>();
    List<Set<String>> used = new ArrayList<>();
    List<Path> tail = new ArrayList<>();
    boolean capped = false;
    for (Path unit : units) {
      Set<String> names = prePass.identities().get(unit);
      if (names == null || prePass.unresolved().contains(unit)) {
        tail.add(unit);
        continue;
      }
      int assigned = -1;
      for (int index = 0; index < groups.size(); index++) {
        if (Collections.disjoint(used.get(index), names)) {
          assigned = index;
          break;
        }
      }
      if (assigned < 0) {
        if (groups.size() >= MAX_GROUPS) {
          tail.add(unit);
          capped = true;
          continue;
        }
        assigned = groups.size();
        groups.add(new ArrayList<>());
        used.add(new LinkedHashSet<>());
      }
      groups.get(assigned).add(unit);
      used.get(assigned).addAll(names);
    }
    if (capped) {
      diagnostics.add(JavacSourceSymbolIndex.IndexRenderer.row(
          "advisory_group_cap",
          "duplicate declarations exceeded " + MAX_GROUPS
              + " conflict-free groups; the overflow was compiled in the "
              + "trailing group and stays labeled",
          "", 0, 0));
    }
    return new Partition(groups, tail);
  }

  // ------------------------------------------------------------------
  // assemble: post-merge duplicate flagging and lookup maps
  // ------------------------------------------------------------------

  private static AdvisoryJavacIndex assemble(
      List<JavacSourceSymbolIndex.TypeInfo> extracted,
      List<JavacSourceSymbolIndex.IndexDiagnostic> diagnostics,
      Map<Path, List<String>> errorCodesByFile,
      AdvisoryDeclaredRootWalk walk) {
    // Post-merge duplicate flagging (REVIEW_109_1 finding 1): the
    // binary-name grouping is a FLAGGING LOOKUP ONLY — entries are
    // flagged IN PLACE (stable order), never re-flattened; the answer
    // order is the extraction order (group index, then per-file order).
    Map<String, List<JavacSourceSymbolIndex.TypeInfo>> byBinary = new LinkedHashMap<>();
    for (JavacSourceSymbolIndex.TypeInfo entry : extracted) {
      byBinary.computeIfAbsent(entry.binaryName(), ignored -> new ArrayList<>())
          .add(entry);
    }
    List<JavacSourceSymbolIndex.TypeInfo> declarations = new ArrayList<>();
    for (JavacSourceSymbolIndex.TypeInfo entry : extracted) {
      boolean duplicate = byBinary.get(entry.binaryName()).size() > 1;
      declarations.add(duplicate ? flaggedCopy(entry) : entry);
    }
    for (Map.Entry<String, List<JavacSourceSymbolIndex.TypeInfo>> group
        : byBinary.entrySet()) {
      if (group.getValue().size() > 1) {
        diagnostics.add(JavacSourceSymbolIndex.IndexRenderer.row(
            "duplicate_binary_name",
            "binary name " + group.getKey() + " is declared in "
                + group.getValue().size() + " files: "
                + group.getValue().stream()
                    .map(entry -> entry.file().getFileName().toString())
                    .collect(java.util.stream.Collectors.joining(", ")),
            group.getValue().get(0).file().getFileName().toString(), 0, 0));
      }
    }
    // The lookup maps key the SAME instances the declarations list
    // holds (the flagged copies): records compare by value, and a
    // flagged copy is not equal to its unflagged original — keying
    // the maps by the originals would silently drop binary-spelling
    // hits for duplicate declarations.
    Map<String, List<JavacSourceSymbolIndex.TypeInfo>> byCanonical = new LinkedHashMap<>();
    Map<String, List<JavacSourceSymbolIndex.TypeInfo>> byBinaryFlagged = new LinkedHashMap<>();
    for (JavacSourceSymbolIndex.TypeInfo entry : declarations) {
      if (!"LOCAL".equals(entry.nestingKind())
          && !"ANONYMOUS".equals(entry.nestingKind())
          && !entry.canonicalName().isEmpty()) {
        byCanonical.computeIfAbsent(entry.canonicalName(), ignored -> new ArrayList<>())
            .add(entry);
      }
      byBinaryFlagged.computeIfAbsent(entry.binaryName(), ignored -> new ArrayList<>())
          .add(entry);
    }
    return new AdvisoryJavacIndex(List.copyOf(declarations),
        copyOfLists(byCanonical), copyOfLists(byBinaryFlagged),
        copyOfCodeLists(errorCodesByFile), List.copyOf(diagnostics),
        walk.filesByIdentity());
  }

  private static JavacSourceSymbolIndex.TypeInfo flaggedCopy(
      JavacSourceSymbolIndex.TypeInfo entry) {
    return new JavacSourceSymbolIndex.TypeInfo(
        entry.canonicalName(), entry.binaryName(), entry.nestingKind(),
        entry.file(), entry.annotations(), entry.members(),
        new JavacSourceSymbolIndex.TypeShape(
            entry.shape().declarationKind(), entry.shape().errorType(), true,
            entry.shape().staticType(), entry.shape().publicType(),
            entry.shape().abstractType()),
        entry.supertypes());
  }

  private static <K, V> Map<K, List<V>> copyOfLists(Map<K, List<V>> source) {
    Map<K, List<V>> result = new LinkedHashMap<>();
    source.forEach((key, value) -> result.put(key, List.copyOf(value)));
    return Collections.unmodifiableMap(result);
  }

  private static Map<Path, List<String>> copyOfCodeLists(
      Map<Path, List<String>> codes) {
    Map<Path, List<String>> result = new LinkedHashMap<>();
    for (Map.Entry<Path, List<String>> entry : codes.entrySet()) {
      result.put(entry.getKey(), List.copyOf(entry.getValue()));
    }
    return Collections.unmodifiableMap(result);
  }

  // ------------------------------------------------------------------
  // walk-time input checks (advisory-local mirrors of the default's)
  // ------------------------------------------------------------------

  private static void diagnoseClasspath(
      AnalysisContext context,
      List<JavacSourceSymbolIndex.IndexDiagnostic> diagnostics) {
    if (!context.dependencyClasspathRequired()) {
      return;
    }
    if (context.dependencyClasspath().isEmpty()) {
      diagnostics.add(JavacSourceSymbolIndex.IndexRenderer.row("missing_classpath",
          "the dependency classpath is required but empty", "", 0, 0));
      return;
    }
    for (Path entry : context.dependencyClasspath()) {
      if (!Files.exists(entry)) {
        diagnostics.add(JavacSourceSymbolIndex.IndexRenderer.row(
            "missing_classpath",
            "required dependency classpath entry is unavailable: "
                + entry.getFileName(),
            JavacSourceSymbolIndex.IndexRenderer.repositoryRelative(
                context.repositoryRoot(), entry), 0, 0));
      }
    }
  }

  private static int clampedRelease(
      AnalysisContext context,
      List<JavacSourceSymbolIndex.IndexDiagnostic> diagnostics) {
    int feature = Runtime.version().feature();
    if (context.javaRelease() > feature) {
      diagnostics.add(JavacSourceSymbolIndex.IndexRenderer.row("release_clamped",
          "java release " + context.javaRelease() + " is above the runtime feature "
              + feature + "; compiling with --release " + feature,
          "", 0, 0));
      return feature;
    }
    return context.javaRelease();
  }

  // ------------------------------------------------------------------
  // helpers
  // ------------------------------------------------------------------

  /**
   * Diagnostic sink that scrubs the REPOSITORY ROOT out of javac
   * message strings before a row is recorded (issue #109: advisory
   * messages about classpath entries embed absolute host paths; the
   * temp-dir scrub is inherited from {@code sanitizeMessage}, this
   * covers a repository outside the temp tree).
   */
  private static final class ScrubbingDiagnostics
      extends ArrayList<JavacSourceSymbolIndex.IndexDiagnostic> {
    private final String repositoryRoot;

    ScrubbingDiagnostics(Path repositoryRoot) {
      this.repositoryRoot = repositoryRoot == null ? ""
          : repositoryRoot.toAbsolutePath().normalize().toString();
    }

    @Override
    public boolean add(JavacSourceSymbolIndex.IndexDiagnostic row) {
      return super.add(new JavacSourceSymbolIndex.IndexDiagnostic(
          row.code(), scrub(row.message()), row.path(),
          row.line(), row.column()));
    }

    private String scrub(String message) {
      if (repositoryRoot.isEmpty() || message == null) {
        return message;
      }
      return message.replace(repositoryRoot, "<repo>");
    }
  }

  private static void deleteTree(Path directory) {
    try (Stream<Path> paths = Files.walk(directory)) {
      for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
        Files.deleteIfExists(path);
      }
    } catch (IOException error) {
      // The temp tree is best-effort deleted, like the default build's.
    }
  }
}
