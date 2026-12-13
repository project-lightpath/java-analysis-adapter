package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The helper orchestration (#244): decode -> request-remote validation ->
 * invocation-fingerprint verify -> effective-POM verify -> POM repository
 * validation -> offline runtime resolution -> rows and digests -> the
 * 10-field response. Every failure is coded fail-closed; nothing is skipped
 * silently (AGENTS: incomplete scan visibility - the helper fails the whole
 * invocation instead of emitting partial evidence).
 */
final class MavenEvidenceService {

  private MavenEvidenceService() {}

  /** Resolve one validated request into the 10-field response map. */
  static Map<String, Object> resolve(MavenEvidenceRequest request) {
    validateRemoteRepositories(request);
    MavenInvocationFingerprint.verify(request);
    verifyEffectivePomFingerprint(request);
    Path seededRepository = requestPath(
            request.seededRepositoryPath(), "seededRepositoryPath")
        .toAbsolutePath().normalize();
    // K5 chain: the raw POM read, repository policy, D13 pre-scan, and the
    // effective-model build all happen INSIDE extractDependencies, in that
    // order; resolution consumes typed/excluded effective-model deps.
    List<MavenProjectPoms.MavenDependency> dependencies =
        SeededEffectiveModel.extractDependencies(
            requestPath(request.projectPom(), "projectPom"),
            seededRepository, request.activeProfiles(), request.properties());
    List<SeededRuntimeResolver.ResolvedArtifact> coordinates =
        SeededRuntimeResolver.resolveRuntimeArtifacts(dependencies, seededRepository);
    MavenEvidenceRows.Result rows = MavenEvidenceRows.build(request, coordinates);
    return response(request, rows);
  }

  /**
   * Path of a request field spelling; an undecodable spelling (e.g. an
   * embedded NUL) is the coded invalid_path failure, never an uncoded
   * InvalidPathException at the API boundary (SWEEP_244 F2).
   */
  private static Path requestPath(String spelling, String field) {
    try {
      return Path.of(spelling);
    } catch (java.nio.file.InvalidPathException error) {
      throw new MavenEvidenceFailure("invalid_path",
          field + " is not a valid path: " + spelling, error);
    }
  }

  /** Parse and resolve a request JSON document. */
  static Map<String, Object> resolve(String requestJson) {
    return resolve(MavenEvidenceRequest.parse(requestJson));
  }

  private static void validateRemoteRepositories(MavenEvidenceRequest request) {
    Path seeded = requestPath(
            request.seededRepositoryPath(), "seededRepositoryPath")
        .toAbsolutePath().normalize();
    for (String remote : request.remoteRepositories()) {
      if (remote.isBlank()) {
        throw new MavenEvidenceFailure("remote_repository_forbidden",
            "remote repository is blank");
      }
      if (remote.startsWith("http:") || remote.startsWith("https:")) {
        throw new MavenEvidenceFailure("remote_repository_forbidden",
            "HTTP and HTTPS repositories are forbidden: " + remote);
      }
      if (!remote.startsWith("file:")) {
        throw new MavenEvidenceFailure("remote_repository_forbidden",
            "only file repositories are permitted: " + remote);
      }
      Path repository;
      try {
        repository = Path.of(URI.create(remote)).toAbsolutePath().normalize();
      } catch (IllegalArgumentException error) {
        throw new MavenEvidenceFailure("remote_repository_forbidden",
            "invalid file repository: " + remote, error);
      }
      if (!repository.startsWith(seeded)) {
        throw new MavenEvidenceFailure("remote_repository_forbidden",
            "file repository escapes the seeded repository: " + remote);
      }
    }
  }

  private static void verifyEffectivePomFingerprint(MavenEvidenceRequest request) {
    String expected = request.effectivePomFingerprint();
    String actual = EffectivePomCanonicalizer.fingerprint(
        requestPath(request.effectivePomPath(), "effectivePomPath"),
        request.projectPom(),
        request.seededRepositoryPath());
    if (!actual.equals(expected)) {
      throw new MavenEvidenceFailure("effective_pom_fingerprint_mismatch",
          "effective POM fingerprint " + expected
              + " does not match the canonical bytes " + actual);
    }
  }

  private static Map<String, Object> response(
      MavenEvidenceRequest request, MavenEvidenceRows.Result rows) {
    Map<String, Object> activation = new LinkedHashMap<>();
    for (String profile : request.activeProfiles()) {
      activation.put(profile, MavenEvidenceWire.ACTIVATION_EXPLICIT);
    }
    Map<String, Object> response = new LinkedHashMap<>();
    response.put("schemaVersion", MavenEvidenceWire.SCHEMA_VERSION);
    response.put("helperVersion", MavenEvidenceWire.HELPER_VERSION);
    response.put("helperJarFingerprint", helperJarFingerprint());
    response.put("resolverVersion", MavenEvidenceWire.RESOLVER_VERSION);
    response.put("effectivePomFingerprint", request.effectivePomFingerprint());
    response.put("mavenInvocationFingerprint", request.invocationFingerprint());
    response.put("activeMavenProfiles", List.copyOf(request.activeProfiles()));
    response.put("mavenProfileActivationSources", activation);
    List<Object> occurrences = new java.util.ArrayList<>();
    for (MavenEvidenceRows.Occurrence occurrence : rows.occurrences()) {
      occurrences.add(MavenEvidenceRows.occurrenceWire(occurrence));
    }
    response.put("classpathOccurrences", occurrences);
    List<Object> rowList = new java.util.ArrayList<>();
    for (MavenEvidenceRows.Row row : rows.rows()) {
      rowList.add(MavenEvidenceRows.rowWire(row));
    }
    response.put("rows", rowList);
    return response;
  }

  /** The computed helper JAR fingerprint, with the classes-dir fallback. */
  static String helperJarFingerprint() {
    try {
      java.security.ProtectionDomain domain =
          MavenEvidenceService.class.getProtectionDomain();
      if (domain != null && domain.getCodeSource() != null
          && domain.getCodeSource().getLocation() != null) {
        Path location = Path.of(domain.getCodeSource().getLocation().toURI());
        if (Files.isRegularFile(location, LinkOption.NOFOLLOW_LINKS)) {
          return MavenArtifactDigests.sha256File(location);
        }
      }
    } catch (IllegalArgumentException | java.net.URISyntaxException error) {
      return fallback();
    }
    return fallback();
  }

  private static String fallback() {
    return MavenArtifactDigests.sha256Hex(
        MavenEvidenceWire.HELPER_FALLBACK_IDENTITY.getBytes(StandardCharsets.UTF_8));
  }
}
