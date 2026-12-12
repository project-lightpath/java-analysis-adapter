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
abstract class AnalysisContextLoaderLayer05 extends AnalysisContextLoaderLayer04 {



  /** Adds one serialized source root to the context builder. */
  static void addRoot(
      AnalysisContext.Builder builder,
      ResolvedRootDocument root,
      boolean generatedCollection,
      Path repositoryRoot) {
    String declaredPath = required(root.declaredPath(), "source root declaredPath");
    Path resolved = normalizedPath(
        root.path(), "source root " + declaredPath, repositoryRoot, false, false);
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

  static AnalysisContext.DependencyCoordinateEntry manifestEntry(
      JsonNode entryNode, Path repositoryRoot) {
    if (entryNode == null || entryNode.isNull() || !entryNode.isObject()) {
      throw new IllegalArgumentException("manifest entry must be a JSON object");
    }
    rejectUnknownFields(entryNode, ENTRY_FIELDS, "dependency coordinate manifest entry");
    String classpathEntry = requiredText(
        entryNode, "classpathEntry", "dependency coordinate classpathEntry");
    if (parsePath(classpathEntry, "dependency coordinate classpathEntry").isAbsolute() == false) {
      throw new IllegalArgumentException(
          "dependency coordinate classpathEntry must be absolute: " + classpathEntry);
    }
    Path normalized = normalizedPath(
        classpathEntry,
        "dependency coordinate classpathEntry",
        repositoryRoot,
        true,
        false);
    if (!existsNoFollow(normalized)) {
      throw new IllegalArgumentException(
          "dependency coordinate classpathEntry is unavailable: " + classpathEntry);
    }
    String rowFingerprint =
        optionalText(entryNode, "fingerprint", "dependency coordinate entry fingerprint");
    if (!normalized.startsWith(repositoryRoot) && rowFingerprint == null) {
      throw new IllegalArgumentException(
          "dependency coordinate classpathEntry outside the repository root requires a row "
              + "fingerprint: " + classpathEntry);
    }
    return new AnalysisContext.DependencyCoordinateEntry(
        normalized,
        rowFingerprint,
        requiredText(entryNode, "groupId", "dependency coordinate groupId"),
        requiredText(entryNode, "artifactId", "dependency coordinate artifactId"),
        requiredText(entryNode, "version", "dependency coordinate version"),
        optionalClassifier(entryNode, "classifier"));
  }

  /**
   * Reads the optional row classifier blank-tolerantly (VPE 0.2.0 accepts
   * "" at decode; blank normalizes to absence). Classifier-specific: the
   * entry fingerprint keeps the strict {@code optionalText} blank
   * rejection.
   */
  static String optionalClassifier(JsonNode entryNode, String field) {
    if (!entryNode.has(field)) {
      return null;
    }
    JsonNode value = entryNode.get(field);
    if (value == null || value.isNull() || !value.isTextual()) {
      throw new IllegalArgumentException(
          "dependency coordinate " + field + " must be a nonnull string");
    }
    String text = value.textValue();
    return text.isBlank() ? null : text;
  }

  static Path dependencyPath(
      String value, Path repositoryRoot, boolean manifestPresent) {
    Path path = normalizedPath(
        value,
        "dependency classpath entry",
        repositoryRoot,
        true,
        !manifestPresent);
    if (isWildcard(path)) {
      return path;
    }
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
        .map(value -> dependencyPath(value, inputs.repositoryRoot(), inputs.manifest().present()))
        .toList();
    if (inputs.dependencyClasspathRequired() && dependencyClasspath.isEmpty()) {
      throw new IllegalArgumentException("required dependency classpath is empty");
    }
    builder.dependencyClasspath(dependencyClasspath);
  }

  static List<AnalysisContext.DependencyCoordinateEntry> manifestEntries(
      JsonNode entriesNode, Path repositoryRoot) {
    List<AnalysisContext.DependencyCoordinateEntry> entries = new java.util.ArrayList<>();
    for (JsonNode entryNode : entriesNode) {
      entries.add(manifestEntry(entryNode, repositoryRoot));
    }
    return entries;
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
    Path path = normalizedPath(value, "source archive", repositoryRoot, true, false);
    if (Files.isSymbolicLink(path)
        || !Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
      throw new IllegalArgumentException("source archive is not a regular file: " + value);
    }
    return path;
  }
}
