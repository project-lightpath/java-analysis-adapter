package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Tombstone guard for the removed textual-resolver rollback flag (issue
 * #152): that system property was dead configuration surface (no production
 * reader since FLPATH-5142) and is now deleted. The flag name must not
 * reappear anywhere under {@code src/} or in the user guide — a
 * silent reintroduction would recreate an undocumented configuration knob
 * (OWASP ASVS V14.1 build-surface minimization; SOC2 CC6.1 / FedRAMP CM-7
 * least-functionality hygiene).
 *
 * <p>The needle is composed at runtime so this guard's own source is not a
 * self-match. Working directory is the repo root, the same assumption
 * {@code ManualAnalysisMakeRecipeTest} makes when it reads the Makefile.
 * Scanned: {@code src/} recursively, {@code README.md}, {@code AGENTS.md},
 * and the top-level documents under {@code docs/}. Historical records
 * ({@code docs/plans}, {@code docs/resolutions}) keep their mentions and are
 * deliberately not scanned.
 */
class ResolverFlagRemovalTest {
  /** The removed flag's name, split so this file does not contain it. */
  private static final String FLAG_NAME = "flpath.java." + "resolver";

  @Test
  void rollbackFlagNameAppearsNowhereInSourcesOrCurrentBehaviorDocs()
      throws IOException {
    requireRepoRoot();
    List<String> violations = new ArrayList<>();
    scanDirectory(Path.of("src"), violations);
    scanFile(Path.of("README.md"), violations);
    scanFile(Path.of("AGENTS.md"), violations);
    scanDirectoryShallow(Path.of("docs"), violations);
    assertTrue(violations.isEmpty(),
        "the removed textual-resolver rollback flag must stay removed: "
            + violations);
  }

  /**
   * Fails fast with an explanation when the working directory is not the
   * repo root, the same discipline {@code ManualAnalysisMakeRecipeTest}
   * applies — a future CWD change must fail visibly, not scan nothing and
   * pass. (The {@code tools/java-lint-maven-plugin} module runs its tests
   * under a different CWD; this guard lives in the adapter module, which is
   * the repo root.)
   */
  private static void requireRepoRoot() {
    assertTrue(Files.isRegularFile(Path.of("pom.xml"))
            && Files.isDirectory(Path.of("src")),
        "ResolverFlagRemovalTest must run from the adapter repo root "
            + "(user.dir=" + System.getProperty("user.dir")
            + "); surefire's default working directory is the module base "
            + "directory — see ManualAnalysisMakeRecipeTest for the same "
            + "assumption");
  }

  private static void scanDirectory(Path root, List<String> violations)
      throws IOException {
    try (Stream<Path> paths = Files.walk(root)) {
      for (Path path : paths.filter(Files::isRegularFile).sorted().toList()) {
        scanFile(path, violations);
      }
    }
  }

  /**
   * Scans the top-level documents under {@code docs/} only: {@code docs/plans},
   * {@code docs/resolutions}, and {@code docs/evidence} are historical
   * records that legitimately keep the flag's mentions (per the issue), and
   * spike records live under {@code spike/}, outside current-behavior docs
   * entirely.
   */
  private static void scanDirectoryShallow(Path root, List<String> violations)
      throws IOException {
    assertTrue(Files.isDirectory(root), "missing docs root: " + root);
    try (Stream<Path> paths = Files.list(root)) {
      for (Path path : paths.filter(Files::isRegularFile).sorted().toList()) {
        scanFile(path, violations);
      }
    }
  }

  private static void scanFile(Path path, List<String> violations)
      throws IOException {
    assertTrue(Files.exists(path), "missing current-behavior doc: " + path);
    List<String> lines = Files.readAllLines(path);
    for (int index = 0; index < lines.size(); index++) {
      if (lines.get(index).contains(FLAG_NAME)) {
        violations.add(path + ":" + (index + 1));
      }
    }
  }
}
