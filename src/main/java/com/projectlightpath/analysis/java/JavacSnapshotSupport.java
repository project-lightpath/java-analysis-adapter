package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import javax.tools.Diagnostic;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;

/**
 * The compiled-state support machinery extracted from
 * {@link JavacSourceSymbolIndex}: the per-file verdict branch
 * logic, the snapshot-fence digest, and the in-memory compilation
 * unit. The extraction is behavior-identical to the inline forms
 * it replaces (the lint gate's GodClass threshold forced the
 * placement change; the {@code JavacMemberDiagnostics} placement
 * precedent) — EXCEPT the snapshot fence itself (in-memory units,
 * build-time reads, the recorded digest), which is this slice's
 * deliberate behavior change, documented at the compile loop.
 *
 * <p>The per-file verdict: NOT_COMPILED for a path never handed to
 * javac (the {@code compiledUnits} membership set — a CLEAN-but-type-less
 * unit such as package-info.java is EMPTY from both
 * {@code errorCodesFor} and {@code typesIn}, so membership is the ONLY
 * clean-vs-absent discriminator); COMPILED_ERRORS for a compiled unit
 * with recorded error codes; COMPILED_CLEAN for a compiled unit with
 * none.
 *
 * <p>The TOCTOU snapshot fence: the verdict is valid ONLY for the bytes
 * the mirror actually compiled. The mirror reads each unit ONCE at
 * build time (serving javac the in-memory content, digest recorded), so
 * a {@code scanCapturedContent} whose digest differs from the recorded
 * one is NOT the mirror's content — the verdict degrades to
 * NOT_COMPILED (fail-closed toward the textual layer, which IS the
 * scan's view). A null capture cannot be proven identical and degrades
 * the same way.
 *
 * <p>Four GodClass-threshold extractions live here (each placement
 * documented in its commit, behavior-identical): the per-file verdict
 * branch logic, the post-compile aggregation (the error tables, the
 * fence's digest map, the truncation belt's flag), the snapshot-fence
 * digest and in-memory compilation unit, and the build-environment
 * helpers (elapsed time, sampled heap, temp-dir cleanup).
 */
final class JavacSnapshotSupport {
  private JavacSnapshotSupport() {}

  /**
   * The per-file compiled-state verdict with the fence applied: the
   * membership/branch classification first, then the digest
   * comparison. A buildFailed index serves this verdict from EMPTY
   * maps (everything NOT_COMPILED) — consult callers gate on
   * {@code buildFailed()} and {@code releaseClamped()} BEFORE
   * consulting; this accessor never encodes unusability itself.
   */
  static JavacSourceSymbolIndex.CompiledState stateOf(
      Set<Path> compiledUnits,
      Map<Path, List<String>> errorCodesByFile,
      Map<Path, String> contentDigestsByUnit,
      Path sourceFile,
      String scanCapturedContent) {
    JavacSourceSymbolIndex.CompiledState state =
        branchOf(compiledUnits, errorCodesByFile, sourceFile);
    if (state == JavacSourceSymbolIndex.CompiledState.NOT_COMPILED
        || scanCapturedContent == null) {
      return JavacSourceSymbolIndex.CompiledState.NOT_COMPILED;
    }
    String recorded = contentDigestsByUnit.get(
        sourceFile.toAbsolutePath().normalize());
    if (recorded == null || !recorded.equals(contentDigest(scanCapturedContent))) {
      return JavacSourceSymbolIndex.CompiledState.NOT_COMPILED;
    }
    return state;
  }

  /** The membership branch: the units javac saw vs the errors recorded. */
  static JavacSourceSymbolIndex.CompiledState branchOf(
      Set<Path> compiledUnits,
      Map<Path, List<String>> errorCodesByFile,
      Path sourceFile) {
    if (sourceFile == null) {
      return JavacSourceSymbolIndex.CompiledState.NOT_COMPILED;
    }
    Path key = sourceFile.toAbsolutePath().normalize();
    if (!compiledUnits.contains(key)) {
      return JavacSourceSymbolIndex.CompiledState.NOT_COMPILED;
    }
    return errorCodesByFile.getOrDefault(key, List.of()).isEmpty()
        ? JavacSourceSymbolIndex.CompiledState.COMPILED_CLEAN
        : JavacSourceSymbolIndex.CompiledState.COMPILED_ERRORS;
  }

  /** The content digest behind the snapshot fence (SHA-256 over the decoded string's UTF-8 bytes). */
  static String contentDigest(String content) {
    return HexFormat.of().formatHex(
        sha256().digest(content.getBytes(StandardCharsets.UTF_8)));
  }

  private static java.security.MessageDigest sha256() {
    try {
      return java.security.MessageDigest.getInstance("SHA-256");
    } catch (java.security.NoSuchAlgorithmException error) {
      throw new IllegalStateException("SHA-256 unavailable", error);
    }
  }

  /**
   * One in-memory compilation unit: javac consumes EXACTLY the
   * build-time read — never a second disk fetch — so the recorded
   * digest is the digest of what javac compiled, and the diagnostic
   * keying keeps today's path spellings ({@code IndexRenderer
   * .sourcePath} round-trips the real-path URI; {@code getName()} is
   * overridden to the path spelling so rendered diagnostic MESSAGES
   * keep their pre-fence form).
   */
  static JavaFileObject inMemoryUnit(
      Path path, String content, JavaFileObject nameDelegate) {
    return new InMemorySourceFile(path, content, nameDelegate);
  }

  /**
   * The canonical file key for the alias dedup: {@code toRealPath()}
   * when the target is reachable, the normalized walk key otherwise.
   * Resolved ONCE per walk key BEFORE the compile — the single
   * grouping input to every alias association (the error rows, the
   * file-swapped types, and the package annotations). The fallback keys a
   * vanishing target with its own walk spelling: the spellings then
   * parse twice and javac reports the duplicate class — decline-safe,
   * never a false CLEAN. A first-spelling read that fails entirely
   * takes the build's fail-visible path (index_build_error).
   */
  static Path canonicalFileOf(Path key) {
    try {
      return key.toRealPath();
    } catch (IOException error) {
      return key;
    }
  }

  /**
   * The post-compile aggregation (the second GodClass-threshold
   * extraction from {@link JavacSourceSymbolIndex} — a placement
   * change documented in the commit; behavior-identical to the
   * inline forms it replaces, same relative order): the per-file
   * error-code
   * tables ({@code IndexRenderer} recording), the per-unit content
   * digests (the snapshot fence's recorded side), and the truncation
   * belt's flag — the raised reporting bound makes the per-file
   * capture complete up to it; reaching the bound means the tail was
   * cut again.
   */
  static CompileAggregates aggregate(
      List<Diagnostic<? extends JavaFileObject>> captured,
      Map<Path, String> digestsByUnitKey,
      Map<Path, List<Path>> keysByCanonical,
      int maxErrs) {
    Map<Path, List<String>> errorCodesByFile = new LinkedHashMap<>();
    Map<Path, List<JavacSourceSymbolIndex.ErrorCodeRow>> errorLinesByFile =
        new LinkedHashMap<>();
    JavacSourceSymbolIndex.IndexRenderer.recordErrorCodesByFile(
        captured, errorCodesByFile, errorLinesByFile);
    boolean truncated = captured.stream()
        .filter(row -> row.getKind() == Diagnostic.Kind.ERROR)
        .count() >= maxErrs;
    // The ALIAS ERROR ASSOCIATION over the compile loop's OWN
    // grouping (never re-resolved here): javac attributes the unit's
    // diagnostics to the first walk spelling; every other alias
    // inherits those rows so its compiled-state verdict matches the
    // snapshot actually compiled — an alias spelling of an
    // error-bearing file must NEVER read CLEAN (that false clean
    // would bypass every COMPILED_ERRORS safety arm through the
    // alias — the false-DEFINITE class).
    for (List<Path> keys : keysByCanonical.values()) {
      if (keys.size() < 2) {
        continue;
      }
      List<String> codes = errorCodesByFile.get(keys.get(0));
      List<JavacSourceSymbolIndex.ErrorCodeRow> lines =
          errorLinesByFile.get(keys.get(0));
      for (int index = 1; index < keys.size(); index++) {
        if (codes != null) {
          errorCodesByFile.putIfAbsent(keys.get(index), codes);
        }
        if (lines != null) {
          errorLinesByFile.putIfAbsent(keys.get(index), lines);
        }
      }
    }
    return new CompileAggregates(
        errorCodesByFile, errorLinesByFile, digestsByUnitKey,
        truncated, keysByCanonical);
  }

  /**
   * The build-environment helpers (the third GodClass-threshold
   * extraction from {@link JavacSourceSymbolIndex} — a placement
   * change documented in the commit; behavior-identical): elapsed
   * build time, sampled heap, and the temp-directory cleanup.
   * sanitizeMessage stays in the index (a test pins it on the index
   * class itself).
   */
  static long elapsedMillis(long startNano) {
    return (System.nanoTime() - startNano) / 1_000_000;
  }

  static long heapUsed() {
    return java.lang.management.ManagementFactory.getMemoryMXBean()
        .getHeapMemoryUsage().getUsed();
  }

  static boolean deleteRecursively(Path directory) {
    try (Stream<Path> paths = Files.walk(directory)) {
      for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
        Files.deleteIfExists(path);
      }
      return true;
    } catch (IOException error) {
      return false;
    }
  }

  /** The aggregation's outputs: the two error tables, the fence's digest map, the belt's flag, the alias groups. */
  record CompileAggregates(
      Map<Path, List<String>> errorCodesByFile,
      Map<Path, List<JavacSourceSymbolIndex.ErrorCodeRow>> errorLinesByFile,
      Map<Path, String> contentDigestsByUnit,
      boolean diagnosticsTruncated,
      Map<Path, List<Path>> keysByCanonical) {}

  private static final class InMemorySourceFile extends SimpleJavaFileObject {
    private final Path path;
    private final String content;
    private final JavaFileObject nameDelegate;

    InMemorySourceFile(Path path, String content, JavaFileObject nameDelegate) {
      super(path.toUri(), Kind.SOURCE);
      this.path = path;
      this.content = content;
      this.nameDelegate = nameDelegate;
    }

    @Override
    public String getName() {
      return path.toString();
    }

    @Override
    public CharSequence getCharContent(boolean ignoreEncodingErrors) {
      return content;
    }

    /**
     * javac's own filename-compatibility check: the file manager's
     * object — built from the WALK path whose user spelling it
     * compares — accepts what the file manager accepted pre-fence
     * (the macOS NFD/NFC normalization class lives behind javac's own
     * isMacOS gate) and still rejects genuinely mismatched names; the
     * inherited SimpleJavaFileObject spelling comparison is what the
     * fence had narrowed.
     */
    @Override
    public boolean isNameCompatible(String name, Kind kind) {
      return nameDelegate.isNameCompatible(name, kind);
    }
  }
}
