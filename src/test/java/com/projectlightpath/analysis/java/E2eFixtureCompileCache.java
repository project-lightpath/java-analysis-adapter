package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Stream;

/**
 * Content-addressed compile cache for e2e fixtures (issue #153 step 1).
 *
 * <p>The cache key is hash(compiled source-set contents + compiler options),
 * NOT fixture-directory content: paired legs that select different
 * source-root configurations (generated-source included vs excluded) compile
 * different source sets and therefore never share an entry, while step-8
 * scope legs that compile the same source set may legitimately share one —
 * harmless for a content-addressed cache.
 *
 * <p>Concurrency: entries are compiled into a per-key staging directory and
 * published with an atomic move. A publish that finds the target already
 * present is a cache hit: the losing thread discards its staging directory
 * and uses the published entry. Readers never see partial output.
 */
final class E2eFixtureCompileCache {

  private final Path root;

  E2eFixtureCompileCache(Path root) throws IOException {
    this.root = root;
    Files.createDirectories(root);
  }

  /**
   * Returns the compiled classes for {@code sourceRoot}, compiling and
   * publishing on a miss. The returned directory is shared cache state:
   * callers must treat it as read-only.
   */
  Path compiledClasses(Path sourceRoot, List<String> compilerOptions) throws IOException {
    String key = cacheKey(sourceRoot, compilerOptions);
    Path target = root.resolve(key);
    Path hit = publishedTarget(target);
    if (hit != null) {
      return hit;
    }
    Path staging = Files.createTempDirectory(root, "staging-" + key + "-");
    try {
      E2eFixtureSupport.compileFixture(sourceRoot, staging);
      return publish(staging, target);
    } catch (IOException | RuntimeException error) {
      deleteRecursively(staging);
      throw error;
    }
  }

  /**
   * Publishes {@code staging} at {@code target} with an atomic move. When the
   * target is already present (a concurrent publisher won the race), the
   * staging directory is discarded and the published entry is returned — the
   * loser of the race takes a cache hit, never an error. The only code that
   * ever creates {@code target} is this publish, so "move failed AND target
   * exists" can only mean a concurrent winner (macOS reports that race as
   * FileSystemException "Directory not empty"; Linux as
   * FileAlreadyExistsException — both are handled).
   */
  Path publish(Path staging, Path target) throws IOException {
    try {
      Files.move(staging, target, StandardCopyOption.ATOMIC_MOVE);
      return target;
    } catch (IOException raceOrFailure) {
      Path winner = publishedTarget(target);
      if (winner == null) {
        throw new IOException("cache publish failed and no published entry is visible: "
            + target, raceOrFailure);
      }
      deleteRecursively(staging);
      return winner;
    }
  }

  /** The published entry at {@code target}, or null on a miss. */
  Path publishedTarget(Path target) {
    if (Files.isDirectory(target)) {
      return target;
    }
    return null;
  }

  /**
   * Cache key: SHA-256 over the compiler options and every source file's
   * relative path and content, so any change to the compiled source set or
   * the compilation options produces a different key.
   */
  private static String cacheKey(Path sourceRoot, List<String> compilerOptions)
      throws IOException {
    MessageDigest digest = newDigest();
    digest.update(String.join("\u0000", compilerOptions).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    try (Stream<Path> paths = Files.walk(sourceRoot)) {
      for (Path source : paths.filter(path -> path.toString().endsWith(".java"))
          .sorted().toList()) {
        digest.update(sourceRoot.relativize(source).toString()
            .getBytes(java.nio.charset.StandardCharsets.UTF_8));
        try {
          digest.update(Files.readAllBytes(source));
        } catch (IOException error) {
          throw new IOException("cannot read fixture source for cache key: " + source, error);
        }
      }
    }
    return HexFormat.of().formatHex(digest.digest());
  }

  private static MessageDigest newDigest() {
    try {
      return MessageDigest.getInstance("SHA-256");
    } catch (NoSuchAlgorithmException error) {
      throw new IllegalStateException("SHA-256 unavailable", error);
    }
  }

  private static void deleteRecursively(Path directory) {
    try (Stream<Path> paths = Files.walk(directory)) {
      paths.sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
        try {
          Files.deleteIfExists(path);
        } catch (IOException suppressed) {
          // best-effort cleanup of a discarded staging directory
        }
      });
    } catch (IOException suppressed) {
      // best-effort cleanup of a discarded staging directory
    }
  }
}
