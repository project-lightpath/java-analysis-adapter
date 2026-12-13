package com.projectlightpath.analysis.java;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Responsibility layer for the AnalysisContext JSON handoff. */
abstract class AnalysisContextLoaderLayer05 extends AnalysisContextLoaderRows {



  /** Adds one serialized source root to the context builder. */
  static void addRoot(
      AnalysisContext.Builder builder,
      ResolvedRootDocument root,
      boolean generatedCollection,
      Path repositoryRoot) {
    String declaredPath = required(root.declaredPath(), "source root declaredPath");
    Path resolved = normalizedPath(
        root.path(), "source root " + declaredPath, repositoryRoot, false);
    if (!resolved.startsWith(repositoryRoot)) {
      throw new IllegalArgumentException("source root must remain inside repository root: " + declaredPath);
    }
    boolean generated = generatedCollection || root.generated();
    validateOrdinaryRoot(root, generated, declaredPath);
    if (!existsNoFollow(resolved)
        && (!generatedCollection || root.required() || root.included())) {
      throw new IllegalArgumentException("source root is unavailable: " + declaredPath);
    }
    AnalysisContext.Scope scope = parseScope(root.scope());
    if (generated) {
      builder.generatedSourceRoot(
          declaredPath, resolved, scope, root.included(), root.required(), root.fingerprint());
    } else {
      if (root.required() && !root.included()) {
        throw new IllegalArgumentException("required source root must be included: " + declaredPath);
      }
      builder.sourceRoot(declaredPath, resolved, scope, root.required(), root.fingerprint());
    }
  }

  /** Rejects ordinary roots that the builder would include despite an excluded flag. */
  private static void validateOrdinaryRoot(
      ResolvedRootDocument root, boolean generated, String declaredPath) {
    if (!generated && !root.included()) {
      throw new IllegalArgumentException("ordinary source root must be included: " + declaredPath);
    }
  }

  static Path dependencyPath(String value, Path repositoryRoot) {
    Path path = normalizedPath(
        value,
        "dependency classpath entry",
        repositoryRoot,
        true);
    if (!existsNoFollow(path)) {
      throw new IllegalArgumentException("dependency classpath entry is unavailable: " + value);
    }
    return path;
  }

  static void addRoots(
      AnalysisContext.Builder builder,
      List<ResolvedRootDocument> roots,
      boolean generated,
      Path repositoryRoot) {
    for (ResolvedRootDocument root : roots) {
      addRoot(builder, root, generated, repositoryRoot);
    }
  }

  static void addDependencyClasspath(
      AnalysisContext.Builder builder,
      ContextDocument document,
      JsonNode documentNode,
      ContextInputs inputs) {
    if (documentNode.has("dependencyClasspath") && documentNode.get("dependencyClasspath").isNull()) {
      throw new IllegalArgumentException("dependencyClasspath must not be null");
    }
    List<Path> dependencyClasspath = nonNull(document.dependencyClasspath()).stream()
        .map(value -> dependencyPath(value, inputs.repositoryRoot()))
        .toList();
    if (!dependencyClasspath.isEmpty() && !inputs.manifest().present()) {
      throw new IllegalArgumentException(
          "non-empty dependencyClasspath requires dependencyCoordinateManifest:"
              + " re-prepare the context with dependency coordinates");
    }
    if (inputs.dependencyClasspathRequired() && dependencyClasspath.isEmpty()) {
      throw new IllegalArgumentException("required dependency classpath is empty");
    }
    builder.dependencyClasspath(dependencyClasspath);
  }

  static void addRoots(
      AnalysisContext.Builder builder, ContextDocument document, Path repositoryRoot) {
    addRoots(builder, nonNull(document.sourceRoots()), false, repositoryRoot);
    addRoots(builder, nonNull(document.generatedSourceRoots()), true, repositoryRoot);
  }

  /** Applies the explicit input mode and source archives from the handoff. */
  static void addInputMode(
      AnalysisContext.Builder builder, ContextDocument document, Path repositoryRoot) {
    if (document.inputMode() != null) {
      builder.inputMode(parseInputMode(document.inputMode()));
    }
    for (String value : nonNull(document.sourceArchives())) {
      builder.sourceArchive(sourceArchivePath(value, repositoryRoot));
    }
  }

  /** Parses the caller-selected input mode; never guesses from contents. */
  static AnalysisContext.InputMode parseInputMode(String value) {
    try {
      return AnalysisContext.InputMode.valueOf(value);
    } catch (IllegalArgumentException error) {
      throw new IllegalArgumentException("unsupported inputMode: " + value, error);
    }
  }

  /** Resolves one source archive path; wildcards and symlinks are rejected. */
  static Path sourceArchivePath(String value, Path repositoryRoot) {
    Path path = normalizedPath(value, "source archive", repositoryRoot, true);
    if (Files.isSymbolicLink(path)
        || !Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
      throw new IllegalArgumentException("source archive is not a regular file: " + value);
    }
    return path;
  }
}
