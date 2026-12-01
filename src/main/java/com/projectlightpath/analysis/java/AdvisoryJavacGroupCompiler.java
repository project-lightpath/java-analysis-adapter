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
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;

/**
 * The #109 advisory group-compile loop (extracted from
 * {@link AdvisoryJavacIndex} for the GodClass lint boundary; behavior
 * identical): compiles the conflict-free groups in order with the
 * earlier groups' generated class output chained onto the classpath,
 * then runs ONE bounded recompilation round for groups with
 * unresolved references (CodeRabbit round 2 on PR #115: a group's
 * reference to a type declared only in a LATER group — a
 * non-duplicated secondary type trapped in a collision-displaced
 * file — resolves backwards with every group's output on the
 * classpath; one extra round only, multi-hop chains stay labeled).
 *
 * <p>Per-group failure containment mirrors the default build's exact
 * catch set ({@code StackOverflowError} included): a failed group
 * degrades itself only, with an attributed, scrubbed
 * {@code advisory_group_failed} row; previously extracted groups keep
 * their maps.
 */
final class AdvisoryJavacGroupCompiler {

  private AdvisoryJavacGroupCompiler() {}

  /** The mutable state the group loop accumulates into. */
  private static final class GroupRun {
    private final AnalysisContext context;
    private final int release;
    private final Path sourcepathDir;
    private final List<JavacSourceSymbolIndex.IndexDiagnostic> diagnostics;
    private final Map<Path, List<String>> errorCodesByFile;

    private GroupRun(
        AnalysisContext context,
        int release,
        Path sourcepathDir,
        List<JavacSourceSymbolIndex.IndexDiagnostic> diagnostics,
        Map<Path, List<String>> errorCodesByFile) {
      this.context = context;
      this.release = release;
      this.sourcepathDir = sourcepathDir;
      this.diagnostics = diagnostics;
      this.errorCodesByFile = errorCodesByFile;
    }
  }

  /**
   * Compiles every group (the partition's resolved groups, then the
   * trailing tail), returning the extracted declarations in group
   * order. Every group generates its class output into its own
   * per-group directory (the skip-last optimization would leave the
   * recompilation round nothing to chain against).
   */
  static List<JavacSourceSymbolIndex.TypeInfo> compileGroups(
      JavaCompiler compiler,
      AnalysisContext context,
      int release,
      List<List<Path>> groups,
      List<JavacSourceSymbolIndex.IndexDiagnostic> diagnostics,
      Map<Path, List<String>> errorCodesByFile,
      Path parent) throws IOException {
    GroupRun run = new GroupRun(context, release,
        Files.createDirectories(parent.resolve("empty-sourcepath")),
        diagnostics, errorCodesByFile);
    Map<Integer, Path> groupDirs = new LinkedHashMap<>();
    Map<Integer, List<JavacSourceSymbolIndex.TypeInfo>> byGroup =
        new LinkedHashMap<>();
    Map<Integer, List<JavacSourceSymbolIndex.IndexDiagnostic>> firstPassRows =
        new LinkedHashMap<>();
    Set<Integer> unresolvedGroups = new LinkedHashSet<>();
    for (int index = 0; index < groups.size(); index++) {
      List<Path> group = groups.get(index);
      if (group.isEmpty()) {
        continue;
      }
      Path groupDir = Files.createDirectories(parent.resolve("group-" + index));
      List<JavacSourceSymbolIndex.TypeInfo> extraction = new ArrayList<>();
      byGroup.put(index, extraction);
      GroupAttempt attempt = compileGroup(compiler, run, group, groupDir,
          true, extraction, groupDirs.values());
      // A FAILED group's output directory is NOT chained (CodeRabbit
      // round 3 on PR #115): its class files are unavailable, and
      // chaining an empty directory would be indistinguishable from
      // chaining a real one — later groups' references to its types
      // stay labeled errorTypes instead (the conservative direction).
      if (attempt.captured().isPresent()) {
        // A group that SUCCEEDED but with errors also writes no class
        // files (probe-verified: javac skips generation when any error
        // is present) — its error-free units get a clean-unit
        // supplement so later groups can chain against them
        // (unresolved thread PRRT_kwDOVi-Ers698Bk2).
        Path chainDir = groupDir;
        if (hasErrors(attempt.captured().orElseThrow())) {
          chainDir = supplementCleanOutput(compiler, run, group,
              Files.createDirectories(parent.resolve("clean-" + index)),
              groupDirs.values());
        }
        groupDirs.put(index, chainDir == null ? groupDir : chainDir);
        firstPassRows.put(index, attempt.rows());
        if (hasUnresolvedReferences(attempt.captured().orElseThrow())) {
          unresolvedGroups.add(index);
        }
      }
    }
    recompileUnresolved(compiler, run, groups, byGroup, groupDirs,
        unresolvedGroups, firstPassRows);
    List<JavacSourceSymbolIndex.TypeInfo> extracted = new ArrayList<>();
    for (List<JavacSourceSymbolIndex.TypeInfo> extraction : byGroup.values()) {
      extracted.addAll(extraction);
    }
    return extracted;
  }

  /**
   * The bounded recompilation round (CodeRabbit round 2/3 on PR #115):
   * groups with unresolved references recompile with every group's
   * output on the classpath. A FAILED recompilation must not lose the
   * first-pass declarations — they are retained and the removed error
   * codes restored; the failure row keeps the degradation visible
   * either way.
   */
  private static void recompileUnresolved(
      JavaCompiler compiler,
      GroupRun run,
      List<List<Path>> groups,
      Map<Integer, List<JavacSourceSymbolIndex.TypeInfo>> byGroup,
      Map<Integer, Path> groupDirs,
      Set<Integer> unresolvedGroups,
      Map<Integer, List<JavacSourceSymbolIndex.IndexDiagnostic>> firstPassRows) {
    if (unresolvedGroups.isEmpty() || unresolvedGroups.size() >= groups.size()) {
      return;
    }
    for (int index : unresolvedGroups) {
      List<Path> group = groups.get(index);
      List<JavacSourceSymbolIndex.TypeInfo> firstPass = byGroup.get(index);
      Map<Path, List<String>> removedCodes = removeErrorCodes(run, group);
      List<JavacSourceSymbolIndex.TypeInfo> recompiled = new ArrayList<>();
      byGroup.put(index, recompiled);
      GroupAttempt attempt = compileGroup(compiler, run, group,
          groupDirs.get(index), false, recompiled, groupDirs.values());
      if (attempt.captured().isEmpty()) {
        byGroup.put(index, firstPass);
        run.errorCodesByFile.putAll(removedCodes);
      } else {
        // A SUCCESSFUL recompilation SUPERSEDES the first attempt's
        // rows (CodeRabbit round 4 on PR #115): the resolved state is
        // the reported state — no stale "cannot find symbol" rows
        // against declarations that now resolve.
        run.diagnostics.removeAll(firstPassRows.get(index));
      }
    }
  }

  private static Map<Path, List<String>> removeErrorCodes(
      GroupRun run, List<Path> group) {
    Map<Path, List<String>> removed = new LinkedHashMap<>();
    for (Path unit : group) {
      List<String> codes = run.errorCodesByFile.remove(unit);
      if (codes != null) {
        removed.put(unit, codes);
      }
    }
    return removed;
  }

  /**
   * Whether one group's captured diagnostics contain ANY error (the
   * clean-unit supplement trigger: javac writes no class files when an
   * error is present — probe-verified, PRRT_kwDOVi-Ers698Bk2).
   */
  private static boolean hasErrors(
      List<Diagnostic<? extends JavaFileObject>> captured) {
    for (Diagnostic<? extends JavaFileObject> item : captured) {
      if (item.getKind() == Diagnostic.Kind.ERROR) {
        return true;
      }
    }
    return false;
  }

  /** The group's units with no recorded error codes (the clean subset). */
  private static List<Path> cleanUnits(GroupRun run, List<Path> group) {
    List<Path> clean = new ArrayList<>();
    for (Path unit : group) {
      if (!run.errorCodesByFile.containsKey(unit)) {
        clean.add(unit);
      }
    }
    return clean;
  }

  /**
   * The clean-unit supplement (unresolved thread PRRT_kwDOVi-Ers698Bk2,
   * premise probe-verified): a group with ANY compile error writes no
   * class files — even for its error-free units — so later groups
   * could not resolve references to the errored group's clean types.
   * The error-free units recompile alone into a supplement directory
   * whose output IS the chainable one. The supplement's own
   * diagnostics are never recorded per-file (an error-free unit's
   * errors here are an artifact of its errored siblings' absence and
   * would misattribute); the failure is one summary row instead —
   * visible, and the group's own (empty) directory stays chained, so
   * references remain labeled errorTypes (the conservative
   * direction). Returns the supplement directory, or null when no
   * usable output could be produced.
   */
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  private static Path supplementCleanOutput(
      JavaCompiler compiler,
      GroupRun run,
      List<Path> group,
      Path supplementDir,
      Collection<Path> chainedDirs) {
    List<Path> clean = cleanUnits(run, group);
    if (clean.isEmpty() || clean.size() == group.size()) {
      // Nothing to salvage (every unit errored) or nothing partial
      // (the errors are file-less/global) — the summary row keeps the
      // limitation visible either way.
      run.diagnostics.add(JavacSourceSymbolIndex.IndexRenderer.row(
          "advisory_group_output_limited",
          "group of " + group.size() + " unit(s) starting " + firstName(group)
              + " has compile errors and no chainable clean-unit subset; "
              + "later groups' references to its types stay labeled",
          "", 0, 0));
      return null;
    }
    DiagnosticCollector<JavaFileObject> collector = new DiagnosticCollector<>();
    try (StandardJavaFileManager manager =
        compiler.getStandardFileManager(collector, Locale.ROOT, StandardCharsets.UTF_8)) {
      JavacTask task = newTask(compiler, run, chainedDirs, supplementDir,
          clean, collector, manager);
      task.parse();
      task.analyze();
      if (hasErrors(List.copyOf(collector.getDiagnostics()))) {
        run.diagnostics.add(JavacSourceSymbolIndex.IndexRenderer.row(
            "advisory_group_output_limited",
            "group of " + group.size() + " unit(s) starting " + firstName(group)
                + " has compile errors; its error-free units reference errored "
                + "units and produced no chainable output; later groups' "
                + "references to its types stay labeled",
            "", 0, 0));
        return null;
      }
      task.generate();
      AdvisoryJavacMemberLookup.ADVISORY_COMPILATIONS.incrementAndGet();
      return supplementDir;
    } catch (IOException | RuntimeException | StackOverflowError error) {
      run.diagnostics.add(JavacSourceSymbolIndex.IndexRenderer.row(
          "advisory_group_output_limited",
          "group of " + group.size() + " unit(s) starting " + firstName(group)
              + " has compile errors; the clean-unit supplement failed ("
              + error.getClass().getSimpleName() + ") and produced no "
              + "chainable output",
          "", 0, 0));
      return null;
    }
  }

  /**
   * One group's compilation: parse, analyze, extract (the shared
   * {@link JavacSourceSymbolIndex.Extractor} seam, RAW — no duplicate
   * flagging), record diagnostics and per-file error codes, then
   * {@code generate()}. Returns the captured pre-generation
   * diagnostics (empty on a contained failure) for the
   * recompilation-round trigger.
   */
  /** One compilation attempt's outcome: the captured diagnostics and the rows it added. */
  private record GroupAttempt(
      Optional<List<Diagnostic<? extends JavaFileObject>>> captured,
      List<JavacSourceSymbolIndex.IndexDiagnostic> rows) {

    static final GroupAttempt FAILURE =
        new GroupAttempt(Optional.empty(), List.of());
  }

  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  private static GroupAttempt compileGroup(
      JavaCompiler compiler,
      GroupRun run,
      List<Path> group,
      Path groupDir,
      boolean generate,
      List<JavacSourceSymbolIndex.TypeInfo> extraction,
      Collection<Path> chainedDirs) {
    DiagnosticCollector<JavaFileObject> collector = new DiagnosticCollector<>();
    List<JavacSourceSymbolIndex.IndexDiagnostic> rows = new ArrayList<>();
    try (StandardJavaFileManager manager =
        compiler.getStandardFileManager(collector, Locale.ROOT, StandardCharsets.UTF_8)) {
      JavacTask task = newTask(compiler, run, chainedDirs, groupDir, group,
          collector, manager);
      Iterable<? extends CompilationUnitTree> parsed = task.parse();
      task.analyze();
      List<Diagnostic<? extends JavaFileObject>> captured =
          List.copyOf(collector.getDiagnostics());
      if (JavacSourceSymbolIndex.IndexRenderer.hasUnmappableSource(captured)) {
        run.diagnostics.add(JavacSourceSymbolIndex.IndexRenderer.row(
            "advisory_group_failed",
            AdvisoryDiagnosticScrubber.scrub("group of " + group.size()
                + " unit(s) starting " + firstName(group) + " was skipped: "
                + "javac reported an error in a classpath entry the index "
                + "cannot attribute: "
                + JavacSourceSymbolIndex.IndexRenderer.firstUnmappableName(captured),
                run.context),
            "", 0, 0));
        return GroupAttempt.FAILURE;
      }
      rows.addAll(recordGroupDiagnostics(run, group, captured));
      JavacSourceSymbolIndex.IndexRenderer.recordErrorCodesByFile(
          captured, run.errorCodesByFile, new LinkedHashMap<>());
      JavacSourceSymbolIndex.Extractor extractor =
          new JavacSourceSymbolIndex.Extractor(
              Trees.instance(task), task.getElements(), task.getTypes());
      for (CompilationUnitTree unit : parsed) {
        extractor.scan(unit, null);
      }
      extraction.addAll(
          extractor.rawTypesByFile().values().stream().flatMap(List::stream).toList());
      AdvisoryJavacMemberLookup.ADVISORY_COMPILATIONS.incrementAndGet();
      if (generate) {
        // CodeRabbit CR-C on PR #115: generation can emit its own
        // errors (class-file writing) AFTER the pre-generation
        // snapshot; only the NEWLY emitted rows are recorded.
        task.generate();
        List<Diagnostic<? extends JavaFileObject>> all =
            List.copyOf(collector.getDiagnostics());
        if (all.size() > captured.size()) {
          List<Diagnostic<? extends JavaFileObject>> emitted =
              all.subList(captured.size(), all.size());
          rows.addAll(recordGroupDiagnostics(run, group, emitted));
          JavacSourceSymbolIndex.IndexRenderer.recordErrorCodesByFile(
              emitted, run.errorCodesByFile, new LinkedHashMap<>());
        }
      }
      return new GroupAttempt(Optional.of(captured), rows);
    } catch (IOException | RuntimeException error) {
      run.diagnostics.add(JavacSourceSymbolIndex.IndexRenderer.row(
          "advisory_group_failed",
          AdvisoryDiagnosticScrubber.scrub("group of " + group.size()
              + " unit(s) starting " + firstName(group)
              + " failed and was skipped: " + error.getClass().getSimpleName()
              + (error.getMessage() == null ? "" : ": " + error.getMessage()),
              run.context),
          "", 0, 0));
      return new GroupAttempt(Optional.empty(), rows);
    } catch (StackOverflowError error) {
      run.diagnostics.add(JavacSourceSymbolIndex.IndexRenderer.row(
          "advisory_group_failed",
          AdvisoryDiagnosticScrubber.scrub("group of " + group.size()
              + " unit(s) starting " + firstName(group)
              + " was skipped: javac exhausted its parser stack",
              run.context),
          "", 0, 0));
    }
    return new GroupAttempt(Optional.empty(), rows);
  }

  /**
   * Records one group's compiler rows through the scrubbing sink and
   * returns EXACTLY the rows added, so a successful recompilation can
   * supersede the first attempt's rows (CodeRabbit round 4 on PR #115:
   * no stale error diagnostics reported against resolved declarations).
   */
  private static List<JavacSourceSymbolIndex.IndexDiagnostic> recordGroupDiagnostics(
      GroupRun run, List<Path> group,
      List<Diagnostic<? extends JavaFileObject>> captured) {
    List<JavacSourceSymbolIndex.IndexDiagnostic> scrubbed =
        new AdvisoryDiagnosticScrubber.ScrubbingList(run.context);
    JavacSourceSymbolIndex.IndexRenderer.addCompilerDiagnostics(
        run.context, run.context.declaredRootsBySpecificity(),
        Set.copyOf(group), captured, scrubbed);
    run.diagnostics.addAll(scrubbed);
    return scrubbed;
  }

  /**
   * Whether one group's captured diagnostics contain an unresolved-
   * reference error (the recompilation-round trigger): javac's
   * {@code compiler.err.cant.resolve*} family.
   */
  private static boolean hasUnresolvedReferences(
      List<Diagnostic<? extends JavaFileObject>> captured) {
    for (Diagnostic<? extends JavaFileObject> item : captured) {
      if (item.getKind() == Diagnostic.Kind.ERROR
          && item.getCode() != null
          && item.getCode().startsWith("compiler.err.cant.resolve")) {
        return true;
      }
    }
    return false;
  }

  /** The group's first file name — attribution without absolute paths. */
  private static String firstName(List<Path> group) {
    return group.get(0).getFileName().toString();
  }

  /**
   * Constructs one group compilation task: the shared options shape
   * (empty temp sourcepath, chained classpath, per-group output
   * directory) used by both the group compilation and the clean-unit
   * supplement — one construction, no drift.
   */
  private static JavacTask newTask(
      JavaCompiler compiler,
      GroupRun run,
      Collection<Path> chainedDirs,
      Path outputDir,
      List<Path> units,
      DiagnosticCollector<JavaFileObject> collector,
      StandardJavaFileManager manager) {
    List<String> classpath = new ArrayList<>();
    for (Path entry : run.context.dependencyClasspath()) {
      classpath.add(entry.toString());
    }
    classpath.add(run.context.applicationClasses().toString());
    for (Path dir : chainedDirs) {
      classpath.add(dir.toString());
    }
    return (JavacTask) compiler.getTask(
        null, manager, collector,
        List.of(
            "-proc:none",
            "-encoding", "UTF-8",
            "--release", Integer.toString(run.release),
            "-classpath", String.join(File.pathSeparator, classpath),
            "-sourcepath", run.sourcepathDir.toString(),
            "-d", outputDir.toString()),
        null, manager.getJavaFileObjectsFromPaths(units));
  }
}
