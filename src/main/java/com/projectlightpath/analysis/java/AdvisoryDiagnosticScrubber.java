package com.projectlightpath.analysis.java;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * The #109 advisory diagnostics scrubber (extracted from
 * {@link AdvisoryJavacIndex} for the GodClass lint boundary; behavior
 * identical).
 *
 * <p>Scrubs absolute host paths out of advisory diagnostic messages
 * (CodeRabbit CR-D on PR #115): the repository root rewrites to
 * {@code <repo>}; every configured classpath entry and the
 * application-classes directory rewrite to {@code <classpath-entry>}
 * (preserving any file-name suffix the message carries); every
 * declared source root rewrites to its RELATIVE declared spelling.
 * The temp-dir rule is inherited from {@code sanitizeMessage}.
 * Replacements run longest-path-first so a specific entry never
 * collapses into a shorter prefix.
 */
final class AdvisoryDiagnosticScrubber {

  private AdvisoryDiagnosticScrubber() {}

  static String scrub(String message, AnalysisContext context) {
    if (message == null) {
      return "";
    }
    List<String[]> replacements = new ArrayList<>();
    replacements.add(new String[] {
        context.repositoryRoot().toAbsolutePath().normalize().toString(), "<repo>"});
    for (Path entry : context.dependencyClasspath()) {
      replacements.add(new String[] {
          entry.toAbsolutePath().normalize().toString(), "<classpath-entry>"});
    }
    replacements.add(new String[] {
        context.applicationClasses().toAbsolutePath().normalize().toString(),
        "<classpath-entry>"});
    for (AnalysisContext.SourceRoot root : context.declaredRootsBySpecificity()) {
      // A declaredPath may itself be ABSOLUTE (a context may declare
      // roots outside the repository): rendering it verbatim would
      // leak a host path, so absolute spellings render as the
      // <external>/<fileName> form IndexRenderer.declaredRootPath uses
      // (CodeRabbit round 3 on PR #115).
      replacements.add(new String[] {
          root.path().toAbsolutePath().normalize().toString(),
          safeDeclaredSpelling(root.declaredPath())});
    }
    replacements.sort((left, right) -> right[0].length() - left[0].length());
    String scrubbed = message;
    for (String[] replacement : replacements) {
      if (!replacement[0].isEmpty()) {
        scrubbed = scrubbed.replace(replacement[0], replacement[1]);
      }
    }
    return scrubbed;
  }

  /**
   * A declared-path spelling safe for diagnostics: relative spellings
   * pass through; absolute spellings render as
   * {@code <external>/<fileName>} (never a host path).
   */
  static String safeDeclaredSpelling(String declaredPath) {
    try {
      if (!Path.of(declaredPath).isAbsolute()) {
        return declaredPath;
      }
    } catch (java.nio.file.InvalidPathException error) {
      return "<external>";
    }
    Path fileName = Path.of(declaredPath).getFileName();
    return fileName == null ? "<external>" : "<external>/" + fileName;
  }

  /**
   * Diagnostic sink that scrubs every row's message and remaps javac's
   * source-less global errors to the advisory per-group degradation
   * code: a group-scoped compiler error is a DEGRADATION of that
   * group, not a whole-build failure (REVIEW_109_IMPL_1 finding 1).
   * The remapped rows keep a stable, greppable origin tag. Bulk adds
   * route through {@link #add} so the scrub and the remap cannot be
   * bypassed by a future caller (REVIEW_109_IMPL_2 finding 4).
   */
  static final class ScrubbingList
      extends ArrayList<JavacSourceSymbolIndex.IndexDiagnostic> {
    private final AnalysisContext context;

    ScrubbingList(AnalysisContext context) {
      this.context = context;
    }

    @Override
    public boolean add(JavacSourceSymbolIndex.IndexDiagnostic row) {
      boolean globalError = "javac_global_error".equals(row.code());
      String code = globalError ? "advisory_group_failed" : row.code();
      String message = (globalError ? "[javac global error] " : "")
          + scrub(row.message(), context);
      return super.add(new JavacSourceSymbolIndex.IndexDiagnostic(
          code, message, row.path(), row.line(), row.column()));
    }

    @Override
    public boolean addAll(
        java.util.Collection<? extends JavacSourceSymbolIndex.IndexDiagnostic> rows) {
      boolean changed = false;
      for (JavacSourceSymbolIndex.IndexDiagnostic row : rows) {
        changed |= add(row);
      }
      return changed;
    }
  }
}

