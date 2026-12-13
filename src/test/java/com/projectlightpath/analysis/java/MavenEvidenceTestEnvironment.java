package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Shared seeded-repository fixture environment for the #244 tests (port of
 * the recovered harness shape): a temp workspace with a seeded repository
 * holding direct, transitive, classifier, test-only, and provided-only
 * artifacts, plus the project/effective POM pair used by the service cells.
 */
final class MavenEvidenceTestEnvironment {

  private static final class Holder {
    static final MavenEvidenceTestEnvironment INSTANCE = create();
  }

  private final Path root;
  private final Path workspace;
  private final Path seededRepository;
  private final Path projectPom;
  private final Path effectivePom;

  private MavenEvidenceTestEnvironment(
      Path root, Path workspace, Path seededRepository, Path projectPom, Path effectivePom) {
    this.root = root;
    this.workspace = workspace;
    this.seededRepository = seededRepository;
    this.projectPom = projectPom;
    this.effectivePom = effectivePom;
  }

  static MavenEvidenceTestEnvironment instance() {
    return Holder.INSTANCE;
  }

  private static MavenEvidenceTestEnvironment create() {
    return createWithPom(defaultProjectPom());
  }

  private static String defaultEffectivePom(Path workspace, Path seeded) throws IOException {
    // REVIEW_244_3 (D7 exposure): spell the workspace and seeded paths in
    // their REAL filesystem form, as a VPE prepare would - a raw /var
    // spelling silently leaked into the canonical bytes under the old
    // two-segment/no-`>` pattern, and the corrected unstable-path check
    // now (correctly) rejects such mismatches fail-closed.
    String realWorkspace = workspace.toRealPath().toString();
    String realSeeded = seeded.toRealPath().toString();
    return """
        <?xml version="1.0" encoding="utf-8"?>
        <project xmlns="http://maven.apache.org/POM/4.0.0">
          <modelVersion>4.0.0</modelVersion>
          <groupId>com.example</groupId>
          <artifactId>fixture</artifactId>
          <version>1.0.0</version>
          <build>
            <directory>%s/target</directory>
          </build>
          <repositories>
            <repository>
              <id>seeded</id>
              <url>file:%s</url>
            </repository>
          </repositories>
        </project>
        """.formatted(realWorkspace, realSeeded);
  }

  /** Isolated environment with a caller-supplied project POM (S-cells);
   * blank content selects the standard fixture POM. */
  static MavenEvidenceTestEnvironment freshWithPom(String projectPomContent) {
    return createWithPom(
        projectPomContent == null || projectPomContent.isBlank()
            ? defaultProjectPom()
            : projectPomContent);
  }

  /**
   * Isolated environment in a CALLER-NAMED workspace directory (the
   * fixture-escape cell needs a workspace whose spelling contains quote
   * and percent characters - CR12/F6); blank content selects the standard
   * fixture POM.
   */
  static MavenEvidenceTestEnvironment freshIn(
      Path workspaceDirectory, String projectPomContent) {
    return createIn(workspaceDirectory,
        projectPomContent == null || projectPomContent.isBlank()
            ? defaultProjectPom()
            : projectPomContent);
  }

  private static MavenEvidenceTestEnvironment createIn(
      Path workspaceDirectory, String projectPomContent) {
    try {
      if (workspaceDirectory == null || !workspaceDirectory.isAbsolute()) {
        throw new IllegalArgumentException(
            "fixture workspace must be an absolute directory: " + workspaceDirectory);
      }
      Path root = workspaceDirectory.toAbsolutePath().normalize().getParent();
      Path workspace = Files.createDirectories(workspaceDirectory);
      Path seeded = Files.createDirectories(root.resolve("seeded-repo"));
      Path projectPom = workspace.resolve("pom.xml");
      Files.writeString(projectPom, projectPomContent);
      Path effectivePom = workspace.resolve("effective-pom.xml");
      Files.writeString(effectivePom, defaultEffectivePom(workspace, seeded));
      seedStandardArtifacts(seeded);
      return new MavenEvidenceTestEnvironment(root, workspace, seeded, projectPom, effectivePom);
    } catch (IOException error) {
      throw new IllegalStateException("cannot create the maven evidence test environment", error);
    }
  }

  private static MavenEvidenceTestEnvironment createWithPom(String projectPomContent) {
    try {
      Path root = Files.createTempDirectory("maven-evidence-");
      return createIn(root.resolve("workspace"), projectPomContent);
    } catch (IOException error) {
      throw new IllegalStateException("cannot create the maven evidence test environment", error);
    }
  }

  private static void seedStandardArtifacts(Path seeded) {
    try {
      seedArtifact(seeded, "com.example", "transitive", "1.0.0", "", "<dependencies/>");
      seedArtifact(seeded, "com.example", "direct", "1.0.0", "",
          "<dependencies><dependency><groupId>com.example</groupId><artifactId>transitive</artifactId><version>1.0.0</version></dependency></dependencies>");
      seedArtifact(seeded, "com.example", "classifier", "1.0.0", "tests", "<dependencies/>");
      seedArtifact(seeded, "com.example", "test-only", "1.0.0", "", "<dependencies/>");
      seedArtifact(seeded, "com.example", "provided-only", "1.0.0", "", "<dependencies/>");
    } catch (IOException error) {
      throw new IllegalStateException("cannot seed the maven evidence test repository", error);
    }
  }

  /** Seed one jar+POM artifact into a repository (REVIEW_244_3: package
   * visibility for the effective-model cells that seed parents, BOMs,
   * typed artifacts, and exclusion scenarios). */
  static void seedArtifact(
      Path repository, String group, String artifact, String version,
      String classifier, String dependencies) throws IOException {
    Path directory = repository;
    for (String segment : group.split("\\.")) {
      directory = directory.resolve(segment);
    }
    directory = directory.resolve(artifact).resolve(version);
    Files.createDirectories(directory);
    String base = artifact + "-" + version + (classifier.isEmpty() ? "" : "-" + classifier);
    Files.write(directory.resolve(base + ".jar"), new byte[] {0x50, 0x4b, 0x03, 0x04});
    Files.writeString(directory.resolve(artifact + "-" + version + ".pom"), """
        <project xmlns="http://maven.apache.org/POM/4.0.0">
          <modelVersion>4.0.0</modelVersion>
          <groupId>%s</groupId><artifactId>%s</artifactId><version>%s</version>
          %s
        </project>
        """.formatted(group, artifact, version, dependencies));
  }

  /** Seed one POM-only artifact (parents and BOMs carry no jar); the extra
   * body is inserted verbatim before the closing project tag. */
  static void seedPom(
      Path repository, String group, String artifact, String version, String extra)
      throws IOException {
    Path directory = repository;
    for (String segment : group.split("\\.")) {
      directory = directory.resolve(segment);
    }
    directory = directory.resolve(artifact).resolve(version);
    Files.createDirectories(directory);
    Files.writeString(directory.resolve(artifact + "-" + version + ".pom"), """
        <project xmlns="http://maven.apache.org/POM/4.0.0">
          <modelVersion>4.0.0</modelVersion>
          <groupId>%s</groupId><artifactId>%s</artifactId><version>%s</version>
          %s
        </project>
        """.formatted(group, artifact, version, extra));
  }

  private static String defaultProjectPom() {
    return """
        <?xml version="1.0" encoding="UTF-8"?>
        <project xmlns="http://maven.apache.org/POM/4.0.0">
          <modelVersion>4.0.0</modelVersion>
          <groupId>com.example</groupId>
          <artifactId>fixture</artifactId>
          <version>1.0.0</version>
          <dependencies>
            <dependency><groupId>com.example</groupId><artifactId>direct</artifactId><version>1.0.0</version><scope>runtime</scope></dependency>
            <dependency><groupId>com.example</groupId><artifactId>classifier</artifactId><version>1.0.0</version><classifier>tests</classifier><scope>runtime</scope></dependency>
            <dependency><groupId>com.example</groupId><artifactId>test-only</artifactId><version>1.0.0</version><scope>test</scope></dependency>
            <dependency><groupId>com.example</groupId><artifactId>provided-only</artifactId><version>1.0.0</version><scope>provided</scope></dependency>
          </dependencies>
        </project>
        """;
  }

  /** The effective-POM document for the fixture (written by the caller). */
  void writeEffectivePom(String content) throws IOException {
    Files.writeString(effectivePom, content);
  }

  Path root() {
    return root;
  }

  Path workspace() {
    return workspace;
  }

  Path seededRepository() {
    return seededRepository;
  }

  Path projectPom() {
    return projectPom;
  }

  Path effectivePom() {
    return effectivePom;
  }

  Path directJar() {
    return seededRepository()
        .resolve("com/example/direct/1.0.0/direct-1.0.0.jar");
  }

  Path transitiveJar() {
    return seededRepository()
        .resolve("com/example/transitive/1.0.0/transitive-1.0.0.jar");
  }

  Path classifierJar() {
    return seededRepository()
        .resolve("com/example/classifier/1.0.0/classifier-1.0.0-tests.jar");
  }

  /** Canonical filesystem spelling of the temp tree (self-canonical cells). */
  static String canonical(Path path) throws IOException {
    return path.toRealPath().toString();
  }
}
