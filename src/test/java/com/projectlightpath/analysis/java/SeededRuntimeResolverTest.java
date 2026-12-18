package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Offline seeded-repository resolution cells of PLAN-244 (S1-S5) and the
 * occurrence/row cells exercised through the pipeline (R1-R3, R5-R9).
 * RED_244.
 */
class SeededRuntimeResolverTest {

  private static final MavenEvidenceTestEnvironment ENV =
      MavenEvidenceTestEnvironment.instance();

  private static List<SeededRuntimeResolver.ResolvedArtifact> defaultArtifacts()
      throws IOException {
    Path seeded = Path.of(MavenEvidenceTestEnvironment.canonical(ENV.seededRepository()));
    // REVIEW_244_3 (D9): resolution consumes the effective-model dependency
    // list; the raw extractor is gone.
    return SeededRuntimeResolver.resolveRuntimeArtifacts(
        SeededEffectiveModel.extractDependencies(
            ENV.projectPom(), seeded, List.of(), java.util.Map.of()),
        seeded);
  }


  // S1/R1: runtime-scope transitives included; test/provided/system
  // excluded; classifier preserved.
  @Test
  void s1RuntimeScopeFilter() throws IOException {
    List<String> keys = defaultArtifacts().stream()
        .map(artifact -> key(artifact.coordinate())).toList();
    assertTrue(keys.contains("com.example:direct:1.0.0:"), keys.toString());
    assertTrue(keys.contains("com.example:transitive:1.0.0:"), keys.toString());
    assertTrue(keys.contains("com.example:classifier:1.0.0:tests"), keys.toString());
    assertEquals(3, keys.size(), keys.toString());
  }

  // RED_328_00 (characterization, PLAN-328 F5a): an OPTIONAL transitive of
  // a seeded dependency is pruned from the resolved set — the open cell
  // next to s1 (scope) and the exclusion cells; must stay true across the
  // Resolver 1.9.25 → 2.0.27 migration (the selector chain's
  // OptionalDependencySelector member is load-bearing).
  @Test
  void s1bOptionalTransitivePruned() throws IOException {
    MavenEvidenceTestEnvironment isolated = MavenEvidenceTestEnvironment.freshWithPom("""
        <?xml version="1.0" encoding="UTF-8"?>
        <project xmlns="http://maven.apache.org/POM/4.0.0">
          <dependencies>
            <dependency><groupId>com.example</groupId><artifactId>direct-opt</artifactId><version>1.0.0</version><scope>runtime</scope></dependency>
          </dependencies>
        </project>
        """);
    MavenEvidenceTestEnvironment.seedArtifact(
        isolated.seededRepository(), "com.example", "direct-opt", "1.0.0", "",
        "<dependencies><dependency><groupId>com.example</groupId>"
            + "<artifactId>transitive</artifactId><version>1.0.0</version>"
            + "<optional>true</optional></dependency></dependencies>");
    List<String> keys = SeededRuntimeResolver.resolveRuntimeArtifacts(
        List.of(new MavenProjectPoms.MavenDependency(
            "com.example", "direct-opt", "1.0.0", "", "jar", "runtime", List.of())),
        Path.of(MavenEvidenceTestEnvironment.canonical(isolated.seededRepository())))
        .stream().map(artifact -> key(artifact.coordinate())).toList();
    assertEquals(List.of("com.example:direct-opt:1.0.0:"), keys, keys.toString());
  }

  // RED_328_00 (characterization, PLAN-328 F5b): a DEPENDENCY-DESCRIPTOR
  // repository (a seeded artifact's POM declaring a remote <repositories>
  // entry) is ignored — resolution stays purely offline/local and still
  // succeeds; pins session.setIgnoreArtifactDescriptorRepositories across
  // the migration. The bogus URL would fail loudly if ever consulted.
  @Test
  void s1cDescriptorRepositoryIgnored() throws IOException {
    MavenEvidenceTestEnvironment isolated = MavenEvidenceTestEnvironment.freshWithPom("""
        <?xml version="1.0" encoding="UTF-8"?>
        <project xmlns="http://maven.apache.org/POM/4.0.0">
          <dependencies>
            <dependency><groupId>com.example</groupId><artifactId>direct-remote</artifactId><version>1.0.0</version><scope>runtime</scope></dependency>
          </dependencies>
        </project>
        """);
    MavenEvidenceTestEnvironment.seedArtifact(
        isolated.seededRepository(), "com.example", "direct-remote", "1.0.0", "",
        "<repositories><repository><id>bogus</id>"
            + "<url>https://198.51.100.7:9/unreachable</url></repository></repositories>"
            + "<dependencies><dependency><groupId>com.example</groupId>"
            + "<artifactId>transitive</artifactId><version>1.0.0</version>"
            + "</dependency></dependencies>");
    List<String> keys = SeededRuntimeResolver.resolveRuntimeArtifacts(
        List.of(new MavenProjectPoms.MavenDependency(
            "com.example", "direct-remote", "1.0.0", "", "jar", "runtime", List.of())),
        Path.of(MavenEvidenceTestEnvironment.canonical(isolated.seededRepository())))
        .stream().map(artifact -> key(artifact.coordinate())).sorted().toList();
    assertEquals(
        List.of("com.example:direct-remote:1.0.0:", "com.example:transitive:1.0.0:"),
        keys, keys.toString());
  }

  // S2: a POM-declared https repository is rejected before any resolver
  // machinery is constructed (its position in the chain is pinned by the
  // X-cell ordering test).
  @Test
  void s2NetworkRepositoryRejected() {
    MavenEvidenceTestEnvironment isolated = MavenEvidenceTestEnvironment.freshWithPom("""
        <?xml version="1.0" encoding="UTF-8"?>
        <project xmlns="http://maven.apache.org/POM/4.0.0">
          <repositories>
            <repository><id>remote</id><url>https://198.51.100.7:9/repository</url></repository>
          </repositories>
        </project>
        """);
    MavenEvidenceFailure failure = assertThrows(MavenEvidenceFailure.class,
        () -> MavenProjectPoms.validateProjectRepositories(
            MavenProjectPoms.readPom(isolated.projectPom()), isolated.seededRepository()));
    assertEquals("remote_repository_forbidden", failure.code());
  }

  // S3: a file: repository outside the seeded repository rejected.
  @Test
  void s3EscapingFileRepositoryRejected() {
    MavenEvidenceTestEnvironment isolated = MavenEvidenceTestEnvironment.freshWithPom("""
        <?xml version="1.0" encoding="UTF-8"?>
        <project xmlns="http://maven.apache.org/POM/4.0.0">
          <repositories>
            <repository><id>outside</id><url>file:%s</url></repository>
          </repositories>
        </project>
        """.formatted(ENV.root().resolve("elsewhere")));
    MavenEvidenceFailure failure = assertThrows(MavenEvidenceFailure.class,
        () -> MavenProjectPoms.validateProjectRepositories(
            MavenProjectPoms.readPom(isolated.projectPom()), isolated.seededRepository()));
    assertEquals("remote_repository_forbidden", failure.code());
  }

  // S4/R4: a missing seeded artifact is a coded failure - never a partial
  // row set.
  @Test
  void s4MissingSeededArtifact() {
    MavenEvidenceTestEnvironment broken = MavenEvidenceTestEnvironment.freshWithPom("""
        <?xml version="1.0" encoding="UTF-8"?>
        <project xmlns="http://maven.apache.org/POM/4.0.0">
          <dependencies>
            <dependency><groupId>com.example</groupId><artifactId>absent</artifactId><version>1.0.0</version><scope>runtime</scope></dependency>
          </dependencies>
        </project>
        """);
    MavenEvidenceFailure failure = assertThrows(MavenEvidenceFailure.class,
        () -> SeededRuntimeResolver.resolveRuntimeArtifacts(
            List.of(new MavenProjectPoms.MavenDependency(
                "com.example", "absent", "1.0.0", "", "jar", "runtime", List.of())),
            Path.of(MavenEvidenceTestEnvironment.canonical(broken.seededRepository()))));
    assertEquals("missing_seeded_artifact", failure.code());
  }

  // R2: rows cover every DISTINCT classpath entry with the correct
  // coordinates, 64-hex digests, and firstOccurrenceIndex.
  @Test
  void r2RowContent() throws IOException {
    MavenEvidenceRows.Result result = fullResult(0, 1, 2);
    assertEquals(3, result.rows().size());
    for (MavenEvidenceRows.Row row : result.rows()) {
      assertTrue(row.fingerprint().matches("[0-9a-f]{64}"),
          row.fingerprint());
      assertTrue(row.classpathEntry().startsWith(
          MavenEvidenceTestEnvironment.canonical(ENV.seededRepository())),
          row.classpathEntry());
    }
    MavenEvidenceRows.Row direct = result.rows().stream()
        .filter(row -> row.artifactId().equals("direct")).findFirst().orElseThrow();
    assertEquals("com.example", direct.groupId());
    assertEquals("1.0.0", direct.version());
    assertEquals("", direct.classifier());
    assertEquals(0, direct.firstOccurrenceIndex());
    MavenEvidenceRows.Row classifier = result.rows().stream()
        .filter(row -> row.artifactId().equals("classifier")).findFirst().orElseThrow();
    assertEquals("tests", classifier.classifier());
    assertEquals(2, classifier.firstOccurrenceIndex());
  }

  // R3: duplicate classpath occurrences preserved with ownerIndex = first
  // occurrence; one row per distinct entry; occurrence list stays in
  // classpath order; rows byte-sorted by path.
  @Test
  void r3DuplicateOccurrencesOwnedByFirst() throws IOException {
    MavenEvidenceRows.Result result = fullResult(0, 1, 0, 2);
    List<MavenEvidenceRows.Occurrence> occurrences = result.occurrences();
    assertEquals(4, occurrences.size());
    String directPath = MavenEvidenceTestEnvironment.canonical(ENV.directJar());
    assertEquals(directPath, occurrences.get(0).classpathEntry());
    assertEquals(0, occurrences.get(0).ownerIndex());
    assertEquals(1, occurrences.get(1).ownerIndex());
    assertEquals(0, occurrences.get(2).ownerIndex());
    assertEquals(3, occurrences.get(3).ownerIndex());
    assertEquals(3, result.rows().size());
    assertEquals(0, result.rows().stream()
        .filter(row -> row.artifactId().equals("direct")).findFirst().orElseThrow()
        .firstOccurrenceIndex());
    List<String> sorted = result.rows().stream()
        .map(MavenEvidenceRows.Row::classpathEntry).toList();
    assertEquals(sorted.stream().sorted().toList(), sorted);
  }

  // R5: a classpath entry that is not a resolved artifact is a coded
  // classpath_coordinate_mismatch.
  @Test
  void r5UnresolvedEntryRejected() throws IOException {
    String stray = MavenEvidenceTestEnvironment.canonical(
        Files.createFile(ENV.root().resolve("stray.jar")));
    MavenEvidenceRequest parsed = MavenEvidenceRequest.parse(
        MavenEvidenceRequests.valid(List.of(stray)));
    MavenEvidenceFailure failure = assertThrows(MavenEvidenceFailure.class,
        () -> MavenEvidenceRows.build(parsed, defaultArtifacts()));
    assertEquals("classpath_coordinate_mismatch", failure.code());
  }

  // R6: wildcard entry rejected at decode.
  @Test
  void r6WildcardEntryRejected() throws IOException {
    assertDecodeRejected(
        MavenEvidenceRequests.valid(List.of(
            MavenEvidenceTestEnvironment.canonical(ENV.seededRepository()) + "/*.jar")),
        "wildcard");
  }

  // R7/R7b: relative and non-self-canonical spellings rejected by name
  // (F-3.1); a POSIX backslash entry is rejected, not silently rewritten.
  @Test
  void r7SpellingAdmission() throws IOException {
    assertDecodeRejected(MavenEvidenceRequests.valid(
        List.of("relative/x.jar")), "relative");
    assertDecodeRejected(MavenEvidenceRequests.valid(List.of(
        MavenEvidenceTestEnvironment.canonical(ENV.seededRepository())
            + "/com/./x.jar")), "self-canonical");
    assertDecodeRejected(MavenEvidenceRequests.valid(List.of(
        MavenEvidenceTestEnvironment.canonical(ENV.seededRepository())
            + "/com/../x.jar")), "self-canonical");
    assertDecodeRejected(MavenEvidenceRequests.valid(List.of(
        MavenEvidenceTestEnvironment.canonical(ENV.seededRepository())
            + "/com/")), "self-canonical");
    assertDecodeRejected(MavenEvidenceRequests.valid(List.of(
        MavenEvidenceTestEnvironment.canonical(ENV.seededRepository())
            + "/a\\\\b.jar")), "self-canonical");
  }

  // R8: occurrence index not position-stable rejected.
  @Test
  void r8UnstableOccurrenceIndexRejected() throws IOException {
    assertDecodeRejected(MavenEvidenceRequests.valid()
        .replace("\"occurrenceIndex\": 0", "\"occurrenceIndex\": 1"),
        "occurrenceIndex");
  }

  // R9: a coordinate with an empty groupId path component (leading-dot
  // groupId) is rejected fail-closed by the defensive GAV guard.
  @Test
  void r9EmptyGroupIdComponentRejected() {
    MavenEvidenceFailure failure = assertThrows(MavenEvidenceFailure.class,
        () -> SeededRuntimeResolver.artifactPath(ENV.seededRepository(),
            new SeededRuntimeResolver.Coordinate(".broken", "a", "1.0.0", "")));
    assertEquals("invalid_coordinate", failure.code());
  }

  private static void assertDecodeRejected(String json, String expectedInMessage) {
    MavenEvidenceFailure failure = assertThrows(MavenEvidenceFailure.class,
        () -> MavenEvidenceRequest.parse(json));
    assertTrue(failure.getMessage().toLowerCase().contains(expectedInMessage.toLowerCase()),
        failure.getMessage());
  }

  /**
   * Rows built for occurrence lists selected by artifact selector: 0 =
   * direct, 1 = transitive, 2 = classifier; repetition preserves duplicates.
   */
  private static MavenEvidenceRows.Result fullResult(int... selectors) throws IOException {
    String direct = MavenEvidenceTestEnvironment.canonical(ENV.directJar());
    String transitive = MavenEvidenceTestEnvironment.canonical(ENV.transitiveJar());
    String classifier = MavenEvidenceTestEnvironment.canonical(ENV.classifierJar());
    java.util.ArrayList<String> entries = new java.util.ArrayList<>();
    for (int selector : selectors) {
      entries.add(switch (selector) {
        case 0 -> direct;
        case 1 -> transitive;
        case 2 -> classifier;
        default -> throw new IllegalArgumentException();
      });
    }
    MavenEvidenceRequest parsed = MavenEvidenceRequest.parse(
        MavenEvidenceRequests.valid(entries));
    return MavenEvidenceRows.build(parsed, defaultArtifacts());
  }

  private static String key(SeededRuntimeResolver.Coordinate coordinate) {
    return coordinate.groupId() + ":" + coordinate.artifactId() + ":"
        + coordinate.version() + ":" + coordinate.classifier();
  }
}
