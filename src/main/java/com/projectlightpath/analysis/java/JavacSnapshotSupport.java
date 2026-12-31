package com.projectlightpath.analysis.java;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;

/**
 * The compiled-state support machinery extracted from
 * {@link JavacSourceSymbolIndex} (the lint gate's GodClass threshold
 * forced the placement change; the EXTRACTION is behavior-identical to
 * the inline forms it replaces — the {@code JavacMemberDiagnostics}
 * placement precedent. The snapshot fence itself — in-memory units,
 * build-time reads, the recorded digest — is this slice's deliberate
 * behavior change, documented at the compile loop): the per-file
 * verdict branch logic, the snapshot-fence
 * digest, and the in-memory compilation unit.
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
  static JavaFileObject inMemoryUnit(Path path, String content) {
    return new InMemorySourceFile(path, content);
  }

  private static final class InMemorySourceFile extends SimpleJavaFileObject {
    private final Path path;
    private final String content;

    InMemorySourceFile(Path path, String content) {
      super(path.toUri(), Kind.SOURCE);
      this.path = path;
      this.content = content;
    }

    @Override
    public String getName() {
      return path.toString();
    }

    @Override
    public CharSequence getCharContent(boolean ignoreEncodingErrors) {
      return content;
    }
  }
}
