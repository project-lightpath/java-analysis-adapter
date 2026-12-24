package com.projectlightpath.analysis.java;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * PLAN-354 §5.1 R8 (S2b Phase B): the scan-level compile-error
 * degradation sweep — extracted from {@code JavaAnalysisAdapter} as a
 * PMD-forced placement change (the GodClass metric crossed its
 * threshold with the sweep's landing; the
 * {@code AdapterScanDiagnostics} precedent — behavior identical,
 * receipted in the commit message per the AGENTS placement rule).
 *
 * <p>ONE pass over the mirror's per-file error map AFTER the mint
 * pass (never inside the consult or any memo lambda: error files that
 * never reach a wildcard consult must still emit, and the consult
 * runs inside two {@code computeIfAbsent} memo lambdas where side
 * effects are forbidden). Gated by the R4 usable gates the consult
 * shares (mirror present, {@code !buildFailed},
 * {@code !releaseClamped}); flag-off / scanner-free shapes produce no
 * rows. NON-BLOCKING: the rows ride their own conditional JSON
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
    // Deterministic order for the writer (the constructor re-sorts;
    // this keeps the row list stable regardless of map iteration).
    rows.sort(java.util.Comparator.comparing(SemanticCallFacts.Diagnostic::path)
        .thenComparing(SemanticCallFacts.Diagnostic::detail));
    return rows;
  }

  /**
   * The row's scan-relative path — the mirror's unitDisplayPath
   * discipline: {@code displayPath} when relative, the
   * repository-relative rendering when it degenerates to an absolute
   * spelling (never a host path; the AdvisoryDiagnosticScrubber
   * class). FIX batch M8: an INVALID path spelling falls through to
   * the repository-relative rendering too — the pre-fix catch
   * returned the raw {@code display} (an absolute spelling, the
   * host-path leak class the scrubber discipline forbids).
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
   * repository-relative rendering governs (the FIX batch M8
   * fall-through).
   */
  private static boolean rendersRelative(String display) {
    try {
      return !java.nio.file.Path.of(display).isAbsolute();
    } catch (java.nio.file.InvalidPathException error) {
      return false;
    }
  }
}
