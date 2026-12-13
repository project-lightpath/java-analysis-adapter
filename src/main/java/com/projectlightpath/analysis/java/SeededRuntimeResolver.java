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
import org.eclipse.aether.artifact.ArtifactType;
import org.eclipse.aether.artifact.ArtifactTypeRegistry;
import org.eclipse.aether.artifact.DefaultArtifact;
import org.eclipse.aether.collection.CollectRequest;
import org.eclipse.aether.graph.Dependency;
import org.eclipse.aether.graph.Exclusion;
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

  /** Resolve the runtime classpath artifacts for the effective-model
   * dependency list (PLAN-244 D9/CR9/F5). */
  static List<ResolvedArtifact> resolveRuntimeArtifacts(
      List<MavenProjectPoms.MavenDependency> dependencies, Path repository) {
    if (dependencies.isEmpty()) {
      return List.of();
    }
    RepositorySystem system = repositorySystem();
    DefaultRepositorySystemSession session = session(system, repository);
    ArtifactTypeRegistry registry = session.getArtifactTypeRegistry();
    List<Dependency> roots = new ArrayList<>();
    List<Exclusion> rootExclusions = new ArrayList<>();
    for (MavenProjectPoms.MavenDependency dependency : dependencies) {
      ArtifactType type = artifactType(registry, dependency);
      // Dependency is an immutable with-style class (final; every setter
      // returns a NEW instance) - the returned object is the one that
      // carries the exclusions.
      List<Exclusion> exclusions = exclusionsOf(dependency);
      Dependency root = new Dependency(
          artifactOf(dependency, type), dependency.scope()).setExclusions(exclusions);
      roots.add(root);
      rootExclusions.addAll(exclusions);
    }
    // CR7 (probed): root Dependency exclusions are NOT honored by the
    // 1.9.25 collect path; a session-level ExclusionDependencySelector IS.
    // REVIEW_244_3 R-F2 (probed): replacing the session's DEFAULT selector
    // silently reverts scope/optional pruning and then RESOLVES optional
    // transitives the recorded classpath never contained - so the new
    // selector COMPOSES with the default chain's exact members
    // (ScopeDependencySelector("test","provided") + OptionalDependencySelector
    // are what MavenRepositorySystemUtils.newSession() installs) plus the
    // root-exclusion filter. The union across roots overapplies exclusions
    // ACROSS sibling roots - a bounded, loud direction (a wrongly-excluded
    // artifact surfaces as missing_seeded_artifact, never a silent
    // wrong-include), recorded in the D5 ledger.
    if (!rootExclusions.isEmpty()) {
      session.setDependencySelector(
          new org.eclipse.aether.util.graph.selector.AndDependencySelector(
              new org.eclipse.aether.util.graph.selector.ScopeDependencySelector(
                  "test", "provided"),
              new org.eclipse.aether.util.graph.selector.OptionalDependencySelector(),
              new org.eclipse.aether.util.graph.selector.ExclusionDependencySelector(
                  rootExclusions)));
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

  /** The resolver session's artifact type for the dependency - unknown
   * types are a coded rejection, never silent degradation (F5/CR9). */
  private static ArtifactType artifactType(
      ArtifactTypeRegistry registry, MavenProjectPoms.MavenDependency dependency) {
    ArtifactType type = registry.get(dependency.type());
    if (type == null) {
      throw new MavenEvidenceFailure("invalid_project_dependency",
          "dependency type is not an allowed artifact type: "
              + dependency.groupId() + ":" + dependency.artifactId() + ":"
              + dependency.type());
    }
    return type;
  }

  /** The resolver artifact for one effective-model dependency: the explicit
   * classifier overrides the type's default; the extension rides the type
   * (CR9). */
  private static Artifact artifactOf(
      MavenProjectPoms.MavenDependency dependency, ArtifactType type) {
    String classifier = !dependency.classifier().isEmpty()
        ? dependency.classifier()
        : (type.getClassifier() == null ? "" : type.getClassifier());
    return new DefaultArtifact(
        dependency.groupId(), dependency.artifactId(), classifier,
        type.getExtension(), dependency.version(), null, type);
  }

  /** Resolver exclusions for one effective-model dependency (wildcards for
   * extension/classifier; CR7). */
  private static List<Exclusion> exclusionsOf(
      MavenProjectPoms.MavenDependency dependency) {
    List<Exclusion> exclusions = new ArrayList<>();
    for (MavenProjectPoms.Exclusion exclusion : dependency.exclusions()) {
      exclusions.add(new Exclusion(
          exclusion.groupId(), exclusion.artifactId(), "*", "*"));
    }
    return exclusions;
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
