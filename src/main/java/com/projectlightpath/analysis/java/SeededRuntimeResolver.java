package com.projectlightpath.analysis.java;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.apache.maven.repository.internal.MavenRepositorySystemUtils;
import org.eclipse.aether.DefaultRepositorySystemSession;
import org.eclipse.aether.RepositorySystem;
import org.eclipse.aether.artifact.Artifact;
import org.eclipse.aether.artifact.DefaultArtifact;
import org.eclipse.aether.collection.CollectRequest;
import org.eclipse.aether.graph.Dependency;
import org.eclipse.aether.graph.DependencyFilter;
import org.eclipse.aether.impl.DefaultServiceLocator;
import org.eclipse.aether.repository.LocalRepository;
import org.eclipse.aether.repository.RepositoryPolicy;
import org.eclipse.aether.resolution.ArtifactResult;
import org.eclipse.aether.resolution.DependencyRequest;
import org.eclipse.aether.resolution.DependencyResolutionException;
import org.eclipse.aether.resolution.DependencyResult;
import org.eclipse.aether.spi.connector.RepositoryConnectorFactory;
import org.eclipse.aether.spi.connector.transport.TransporterFactory;
import org.eclipse.aether.transport.file.FileTransporterFactory;
import org.eclipse.aether.util.artifact.JavaScopes;
import org.eclipse.aether.util.filter.DependencyFilterUtils;
import org.eclipse.aether.connector.basic.BasicRepositoryConnectorFactory;
import org.w3c.dom.Document;

/**
 * Offline Maven Resolver runtime-classpath resolution over the seeded
 * repository (#244): offline session, empty remote list, file transport
 * only, checksums FAIL - a missing artifact is a coded failure, never a
 * partial row set. The remote list is intentionally EMPTY so even a
 * malformed descriptor cannot redirect resolution to a network endpoint;
 * file-transport is the only registered transport (the recovered helper
 * also registered HTTP with an always-empty remote list - dropping it is
 * behavior-safe and shrinks the dependency surface).
 */
final class SeededRuntimeResolver {

  /**
   * A resolved runtime coordinate. The compact constructor enforces the
   * defensive GAV guards (F10): nonblank fields and a groupId whose
   * dot-separated path components are all nonblank - a leading-dot groupId
   * can never silently resolve to a {@code //}-joined artifact path.
   */
  record Coordinate(String groupId, String artifactId, String version, String classifier) {
    Coordinate {
      if (groupId == null || MavenEvidenceGrammar.isGoBlank(groupId)
          || artifactId == null || MavenEvidenceGrammar.isGoBlank(artifactId)
          || version == null || MavenEvidenceGrammar.isGoBlank(version)
          || classifier == null) {
        throw new MavenEvidenceFailure("invalid_coordinate",
            "groupId, artifactId, and version must be nonblank (Go TrimSpace "
                + "blankness: the live VPE consumer blank-checks rows the "
                + "same way - SWEEP_244 F3) and classifier must be present "
                + "(empty for none)");
      }
      for (String component : groupId.split("\\.", -1)) {
        if (component.isBlank()) {
          throw new MavenEvidenceFailure("invalid_coordinate",
              "groupId must not contain an empty path component: " + groupId);
        }
      }
    }
  }

  /**
   * A resolved runtime artifact: the coordinate plus the artifact file path
   * AS THE RESOLVER RETURNED IT (spelling-consistent with the seeded
   * repository the request named - never re-derived from a differing
   * spelling, the /var-symlink trap).
   */
  record ResolvedArtifact(Coordinate coordinate, java.nio.file.Path artifactFile) {}

  private SeededRuntimeResolver() {}

  /** Resolve the runtime classpath artifacts for the project POM. */
  static List<ResolvedArtifact> resolveRuntimeArtifacts(
      Document projectPom, Path repository, List<String> activeProfiles) {
    List<MavenProjectPoms.MavenDependency> dependencies =
        MavenProjectPoms.directDependencies(projectPom, activeProfiles);
    if (dependencies.isEmpty()) {
      return List.of();
    }
    RepositorySystem system = repositorySystem();
    DefaultRepositorySystemSession session = session(system, repository);
    List<Dependency> roots = new ArrayList<>();
    for (MavenProjectPoms.MavenDependency dependency : dependencies) {
      Artifact artifact = new DefaultArtifact(
          dependency.groupId(), dependency.artifactId(),
          dependency.classifier(), "jar", dependency.version());
      roots.add(new Dependency(artifact, dependency.scope()));
    }
    CollectRequest collect = new CollectRequest(roots, List.of(), List.of());
    DependencyRequest request = new DependencyRequest(collect,
        DependencyFilterUtils.classpathFilter(JavaScopes.RUNTIME));
    DependencyResult resolved;
    try {
      resolved = system.resolveDependencies(session, request);
    } catch (DependencyResolutionException error) {
      throw new MavenEvidenceFailure("missing_seeded_artifact",
          "offline Maven Resolver failed: " + error.getMessage(), error);
    }
    // Validation runs OUTSIDE the resolution try: an unresolved artifact is
    // reported after the fact, never thrown from inside a guarded block
    // (PMD ExceptionAsFlowControl).
    Map<String, ResolvedArtifact> byArtifactPath = new HashMap<>();
    for (ArtifactResult result : resolved.getArtifactResults()) {
      Artifact artifact = result.getArtifact();
      if (!result.isResolved() || artifact == null || artifact.getFile() == null) {
        throw new MavenEvidenceFailure("missing_seeded_artifact",
            "offline Maven Resolver returned an unresolved artifact "
                + (artifact == null
                    ? "(no artifact)"
                    : artifact.getGroupId() + ":" + artifact.getArtifactId()));
      }
      String path = artifact.getFile().toPath().toAbsolutePath().normalize().toString();
      byArtifactPath.putIfAbsent(path, new ResolvedArtifact(
          new Coordinate(artifact.getGroupId(), artifact.getArtifactId(),
              artifact.getVersion(),
              artifact.getClassifier() == null ? "" : artifact.getClassifier()),
          artifact.getFile().toPath().toAbsolutePath().normalize()));
    }
    return List.copyOf(byArtifactPath.values());
  }

  /** The seeded-repository layout path of a coordinate's artifact. */
  static Path artifactPath(Path repository, Coordinate coordinate) {
    Path path = repository.toAbsolutePath().normalize();
    for (String component : coordinate.groupId().split("\\.")) {
      path = path.resolve(component);
    }
    path = path.resolve(coordinate.artifactId()).resolve(coordinate.version());
    String filename = coordinate.artifactId() + "-" + coordinate.version();
    if (!coordinate.classifier().isEmpty()) {
      filename += "-" + coordinate.classifier();
    }
    return path.resolve(filename + ".jar").normalize();
  }

  private static RepositorySystem repositorySystem() {
    DefaultServiceLocator locator = MavenRepositorySystemUtils.newServiceLocator();
    locator.addService(RepositoryConnectorFactory.class, BasicRepositoryConnectorFactory.class);
    locator.addService(TransporterFactory.class, FileTransporterFactory.class);
    // Deliberately NO error handler: the recovered helper's handler threw
    // from inside the resolver call graph, which the resolver machinery may
    // surface as a generic resolution failure; the null check below keeps
    // service-creation failures coded and fail-closed without that coupling.
    RepositorySystem system = locator.getService(RepositorySystem.class);
    if (system == null) {
      throw new MavenEvidenceFailure("resolver_failed",
          "Maven Resolver RepositorySystem is unavailable");
    }
    return system;
  }

  private static DefaultRepositorySystemSession session(
      RepositorySystem system, Path repository) {
    DefaultRepositorySystemSession session = MavenRepositorySystemUtils.newSession();
    session.setOffline(true);
    session.setIgnoreArtifactDescriptorRepositories(true);
    session.setUpdatePolicy(RepositoryPolicy.UPDATE_POLICY_NEVER);
    session.setChecksumPolicy(RepositoryPolicy.CHECKSUM_POLICY_FAIL);
    session.setLocalRepositoryManager(
        system.newLocalRepositoryManager(session, new LocalRepository(repository.toFile())));
    return session;
  }
}
