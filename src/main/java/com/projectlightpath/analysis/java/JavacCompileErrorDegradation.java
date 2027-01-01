package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The scan-level compile-error degradation sweep: ONE pass over the
 * mirror's per-file error map AFTER the mint pass
 * (never inside the consult or any memo lambda: error files that never
 * reach a wildcard consult must still emit, and the consult runs inside
 * two {@code computeIfAbsent} memo lambdas where side effects are
 * forbidden). The mirror is built-or-fetched through
 * {@code JavacSourceSymbolIndex.of} and gated by the usable gates the
 * consult shares ({@code !buildFailed}, {@code !releaseClamped});
 * a flag-off context yields an EMPTY mirror and no rows
 * ({@code JSSI.of} itself reads the {@code flpath.java.symbolindex}
 * property), and a scanner-free scan skips the sweep at the
 * ADAPTER's call-site gate ({@code sharedScanner == null} in
 * JavaAnalysisAdapter) — the sweep's own lookup is context-keyed,
 * never scanner-keyed. The sweep DELIBERATELY runs
 * under a truncated capture: its rows report exactly what the mirror
 * captured (never less), the belt keeps every lift declined past the
 * bound, and skipping would only REDUCE visibility.
 * NON-BLOCKING: the rows ride their own conditional JSON
 * section ({@code javacCompileErrorDegradedFiles}), never
 * {@code diagnostics()} — the declinedDeclarations discipline, so the
 * ServiceLoader isUnique blast radius stays nil.
 */
final class JavacCompileErrorDegradation {
  private JavacCompileErrorDegradation() {}

  /** The degradation rows for one context: empty when the mirror is unusable. */
  static List<SemanticCallFacts.Diagnostic> files(AnalysisContext context) {
    return JavacSourceSymbolIndex.of(context)
        .filter(mirror -> !mirror.buildFailed() && !mirror.releaseClamped())
        .map(mirror -> rows(context, mirror))
        .orElse(List.of());
  }

  /** One row per mirror error file: scan-relative path + the error codes. */
  private static List<SemanticCallFacts.Diagnostic> rows(
      AnalysisContext context, JavacSourceSymbolIndex mirror) {
    List<SemanticCallFacts.Diagnostic> rows = new ArrayList<>();
    for (Map.Entry<java.nio.file.Path, List<String>> entry
        : mirror.errorCodesByFile().entrySet()) {
      rows.add(new SemanticCallFacts.Diagnostic(
          "javac_compile_error_degraded",
          scanRelativePath(context, entry.getKey()),
          String.join(", ", entry.getValue())));
    }
    // The row list feeds SemanticCallFacts' deterministicRows (sorted
    // and distinct in the constructor) — no pre-sort needed here.
    return rows;
  }

  /**
   * The row's scan-relative path — the mirror's unitDisplayPath
   * discipline: {@code displayPath} when relative, the
   * repository-relative rendering when it degenerates to an absolute
   * spelling (never a host path; the AdvisoryDiagnosticScrubber
   * class). An INVALID path spelling falls through to the
   * repository-relative rendering too — the raw {@code display} would
   * be an absolute spelling, the host-path leak class the scrubber
   * discipline forbids.
   */
  private static String scanRelativePath(AnalysisContext context, java.nio.file.Path file) {
    String display = context.displayPath(file);
    if (rendersRelative(display)) {
      return display;
    }
    return JavacSourceSymbolIndex.IndexRenderer.repositoryRelative(
        context.repositoryRoot(), file);
  }

  /**
   * Whether the display spelling is usable as a relative row path
   * (never a host path). An invalid spelling answers FALSE — the
   * repository-relative rendering governs.
   */
  private static boolean rendersRelative(String display) {
    try {
      return !java.nio.file.Path.of(display).isAbsolute();
    } catch (java.nio.file.InvalidPathException error) {
      return false;
    }
  }
}
