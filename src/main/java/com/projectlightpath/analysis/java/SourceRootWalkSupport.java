package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.nio.file.FileVisitOption;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * The one shared source-walk seam (issue #237 item A): the lazy
 * stream-open policy every source walk follows, and the
 * descriptor-source predicate — previously a textual triplication of
 * the same walk + filter chain across
 * {@code SourceMetadataScannerState.selectEntries} and
 * {@code AdvisoryDeclaredRootWalk.collectJavaSources} (itself shared
 * by that class's declared walk and membership walk).
 *
 * <p>Only the STRUCTURE and the PREDICATE are shared. Each caller keeps
 * its own filter evaluation order, keying/dedup policy, and recording
 * policy — the two sites deliberately evaluate the chain in different
 * orders (descriptor first on the advisory side, symlink/regularity
 * first in the default scan's selection), and one canonical order would
 * silently re-categorize mixed entries such as a dangling
 * {@code package-info.java} symlink (advisory: descriptor recording;
 * default scan: the #232 link recording). The {@code .java} name check
 * stays UNSHARED on purpose too: the two sites spell it differently
 * ({@code path.toString().endsWith} vs
 * {@code path.getFileName().toString().endsWith}) and either
 * unification would be an unpinned behavior delta for one site.
 */
final class SourceRootWalkSupport {

  private SourceRootWalkSupport() {}

  /**
   * Walks one directory tree lazily, handing every YIELDED entry (the
   * start entry included) to the consumer in walk order. No
   * {@code sorted()}: buffering the stream would discard every entry
   * already seen when a mid-walk failure strikes, and (pre-#232 review
   * round 1) a sort of the FULL entry stream would buffer every
   * directory entry where the old chain buffered only selected files.
   * Site determinism comes from each caller's own ordering policy.
   *
   * <p>Throws the stream-open {@link IOException} to the caller; an
   * {@code UncheckedIOException} raised during consumption (a symlink
   * cycle under {@code FOLLOW_LINKS}, probe-verified) also propagates —
   * each caller's per-root containment policy decides what it means.
   */
  static void walkTree(Path directory, boolean followLinks, Consumer<Path> entry)
      throws IOException {
    Stream<Path> paths = followLinks
        ? Files.walk(directory, FileVisitOption.FOLLOW_LINKS)
        : Files.walk(directory);
    try (paths) {
      paths.forEach(entry);
    }
  }

  /** Excludes Java compilation descriptors that do not declare a top-level type. */
  static boolean isDescriptorSource(Path path) {
    String name = path.getFileName().toString();
    return name.equals("package-info.java") || name.equals("module-info.java");
  }
}
