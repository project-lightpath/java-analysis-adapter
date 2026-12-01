package com.projectlightpath.analysis.java;

import com.sun.source.util.JavacTask;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;

/**
 * The #109 clean-unit supplement (extracted from
 * {@link AdvisoryJavacGroupCompiler} for the GodClass lint boundary;
 * behavior identical; unresolved thread PRRT_kwDOVi-Ers698Bk2, premise
 * probe-verified): a group with ANY compile error writes no class
 * files — even for its error-free units — so later groups could not
 * resolve references to the errored group's clean types. The
 * error-free units recompile alone into a supplement directory whose
 * output IS the chainable one.
 *
 * <p>The supplement's own diagnostics are never recorded per-file (an
 * error-free unit's errors here are an artifact of its errored
 * siblings' absence and would misattribute); the failure is one
 * summary row instead — visible, and the group's own (empty)
 * directory stays chained, so references remain labeled errorTypes
 * (the conservative direction).
 */
final class AdvisoryJavacSupplement {

  private AdvisoryJavacSupplement() {}

  /**
   * Whether one group's captured diagnostics contain ANY error (the
   * supplement trigger: javac writes no class files when an error is
   * present — probe-verified).
   */
  static boolean hasErrors(
      List<Diagnostic<? extends JavaFileObject>> captured) {
    for (Diagnostic<? extends JavaFileObject> item : captured) {
      if (item.getKind() == Diagnostic.Kind.ERROR) {
        return true;
      }
    }
    return false;
  }

  /**
   * The clean-unit supplement: returns the supplement directory whose
   * output is chainable, or null when no usable output could be
   * produced (with one summary row recording the limitation).
   */
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  static Path supplement(
      JavaCompiler compiler,
      AdvisoryJavacGroupCompiler.GroupRun run,
      List<Path> group,
      Path supplementDir,
      Collection<Path> chainedDirs) {
    List<Path> clean = cleanUnits(run, group);
    if (clean.isEmpty() || clean.size() == group.size()) {
      run.diagnostics.add(JavacSourceSymbolIndex.IndexRenderer.row(
          "advisory_group_output_limited",
          "group of " + group.size() + " unit(s) starting "
              + group.get(0).getFileName()
              + " has compile errors and no chainable clean-unit subset; "
              + "later groups' references to its types stay labeled",
          "", 0, 0));
      return null;
    }
    DiagnosticCollector<JavaFileObject> collector = new DiagnosticCollector<>();
    try (StandardJavaFileManager manager =
        compiler.getStandardFileManager(collector, Locale.ROOT, StandardCharsets.UTF_8)) {
      JavacTask task = AdvisoryJavacGroupCompiler.newTask(compiler, run,
          chainedDirs, supplementDir, clean, collector, manager);
      task.parse();
      task.analyze();
      if (hasErrors(List.copyOf(collector.getDiagnostics()))) {
        run.diagnostics.add(JavacSourceSymbolIndex.IndexRenderer.row(
            "advisory_group_output_limited",
            "group of " + group.size() + " unit(s) starting "
                + group.get(0).getFileName()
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
          "group of " + group.size() + " unit(s) starting "
              + group.get(0).getFileName()
              + " has compile errors; the clean-unit supplement failed ("
              + error.getClass().getSimpleName() + ") and produced no "
              + "chainable output",
          "", 0, 0));
      return null;
    }
  }

  /** The group's units with no recorded error codes (the clean subset). */
  private static List<Path> cleanUnits(
      AdvisoryJavacGroupCompiler.GroupRun run, List<Path> group) {
    List<Path> clean = new ArrayList<>();
    for (Path unit : group) {
      if (!run.errorCodesByFile.containsKey(unit)) {
        clean.add(unit);
      }
    }
    return clean;
  }
}
