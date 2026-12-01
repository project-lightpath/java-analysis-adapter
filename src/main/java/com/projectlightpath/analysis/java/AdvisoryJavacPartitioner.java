package com.projectlightpath.analysis.java;

import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.Tree;
import com.sun.source.util.JavacTask;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaFileObject;
import javax.tools.JavaCompiler;
import javax.tools.StandardJavaFileManager;

/**
 * The #109 advisory pre-pass and conflict-free partition (extracted
 * from {@link AdvisoryJavacIndex} for the GodClass lint boundary;
 * behavior identical).
 *
 * <p>A parse-only javac pass derives every unit's declared FLAT BINARY
 * names ({@code pkg.Top$Nested} — the collision key javac's
 * duplicate-class check uses, spike-verified: a one-task compilation
 * POISONS duplicate declarations). The greedy partition then splits
 * the units into groups where no flat name repeats, capping the group
 * count at {@link AdvisoryJavacIndex#MAX_GROUPS} with a visible
 * degradation, and isolating pre-pass failures into a trailing group.
 */
final class AdvisoryJavacPartitioner {

  private AdvisoryJavacPartitioner() {}

  /** A unit's declared flat names, and the units the pre-pass could not parse. */
  record PrePass(Map<Path, Set<String>> identities, List<Path> unresolved) {}

  /** The conflict-free groups plus the trailing (capped/unresolved) tail. */
  record Partition(List<List<Path>> groups, List<Path> tail) {}

  /**
   * A parse-only pass deriving every unit's declared flat binary
   * names. ANONYMOUS declarations are skipped (no name pre-analysis);
   * LOCAL declarations are included by simple name — an
   * over-approximation that can only add groups, never poison one. A
   * unit whose parse throws, or that yields zero declared names, is
   * isolated into the trailing group and recorded
   * ({@code advisory_preparse_unresolved}): never silently dropped,
   * never allowed to poison a resolved group with unregistered
   * identities. A whole-set parse failure falls back to per-unit
   * parsing so one pathological file does not discard every identity.
   */
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  static PrePass prePass(
      JavaCompiler compiler,
      List<Path> units,
      List<JavacSourceSymbolIndex.IndexDiagnostic> diagnostics) {
    Map<Path, Set<String>> identities = new LinkedHashMap<>();
    List<Path> unresolved = new ArrayList<>();
    try {
      runPrePass(compiler, units, identities);
    } catch (IOException | RuntimeException | StackOverflowError wholeSet) {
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
      if ((names == null || names.isEmpty()) && !unresolved.contains(unit)) {
        unresolved.add(unit);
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

  /**
   * Greedy conflict-free partition (REVIEW_109_1/2/3): each unit (in
   * deterministic sorted-path order) joins the lowest-indexed group
   * where none of its flat names is present; units that would need a
   * group beyond {@link AdvisoryJavacIndex#MAX_GROUPS} are moved into
   * the trailing tail group with a visible
   * {@code advisory_group_cap} degradation — the cost is capped, the
   * overflow stays labeled.
   */
  static Partition partition(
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
      int assigned = lowestFreeGroup(used, names);
      if (assigned < 0 && groups.size() >= AdvisoryJavacIndex.MAX_GROUPS) {
        tail.add(unit);
        capped = true;
        continue;
      }
      if (assigned < 0) {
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
          "duplicate declarations exceeded " + AdvisoryJavacIndex.MAX_GROUPS
              + " conflict-free groups; the overflow was compiled in the "
              + "trailing group and stays labeled",
          "", 0, 0));
    }
    return new Partition(groups, tail);
  }

  private static int lowestFreeGroup(List<Set<String>> used, Set<String> names) {
    for (int index = 0; index < used.size(); index++) {
      if (Collections.disjoint(used.get(index), names)) {
        return index;
      }
    }
    return -1;
  }

  // ------------------------------------------------------------------
  // walk-time input checks (advisory-local mirrors of the default's)
  // ------------------------------------------------------------------

  static void diagnoseClasspath(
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

  static int clampedRelease(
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
}
