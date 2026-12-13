package com.projectlightpath.analysis.java;

import com.fasterxml.jackson.databind.JsonNode;
import java.nio.file.Path;
import java.util.List;

/**
 * Responsibility layer for coordinate-manifest ROW parsing (#256 forced
 * REFACTOR: the row rules moved out of Layer06 to keep both layered
 * classes under the PMD GodClass threshold; pure static relocation
 * within the chain — Layer05 extends this class, so every caller sees
 * the same package-private statics).
 */
abstract class AnalysisContextLoaderRows extends AnalysisContextLoaderLayer04 {

  static AnalysisContext.DependencyCoordinateEntry manifestEntry(
      JsonNode entryNode, Path repositoryRoot) {
    if (entryNode == null || entryNode.isNull() || !entryNode.isObject()) {
      throw new IllegalArgumentException("manifest entry must be a JSON object");
    }
    rejectUnknownFields(entryNode, ENTRY_FIELDS, "dependency coordinate manifest entry");
    String classpathEntry = requiredText(
        entryNode, "classpathEntry", "dependency coordinate classpathEntry");
    if (!parsePath(classpathEntry, "dependency coordinate classpathEntry").isAbsolute()) {
      throw new IllegalArgumentException(
          "dependency coordinate classpathEntry must be absolute: " + classpathEntry);
    }
    Path normalized = normalizedPath(
        classpathEntry,
        "dependency coordinate classpathEntry",
        repositoryRoot,
        true);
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

  static List<AnalysisContext.DependencyCoordinateEntry> manifestEntries(
      JsonNode entriesNode, Path repositoryRoot) {
    List<AnalysisContext.DependencyCoordinateEntry> entries = new java.util.ArrayList<>();
    for (JsonNode entryNode : entriesNode) {
      entries.add(manifestEntry(entryNode, repositoryRoot));
    }
    return entries;
  }

  /** Decodes the presence-aware dependency-coordinate manifest before model binding can erase it. */
  static AnalysisContext.DependencyCoordinateManifest dependencyCoordinateManifest(
      JsonNode root, Path repositoryRoot) {
    if (!root.has("dependencyCoordinateManifest")) {
      return AnalysisContext.DependencyCoordinateManifest.absent();
    }
    JsonNode node = root.get("dependencyCoordinateManifest");
    if (node == null || node.isNull() || !node.isObject()) {
      throw new IllegalArgumentException("dependencyCoordinateManifest must be a JSON object");
    }
    rejectUnknownFields(node, MANIFEST_FIELDS, "dependencyCoordinateManifest");
    String schemaVersion = requiredText(node, "schemaVersion", "manifest schemaVersion");
    String owner = requiredText(node, "owner", "manifest owner");
    JsonNode entriesNode = node.get("entries");
    if (entriesNode == null || entriesNode.isNull() || !entriesNode.isArray()) {
      throw new IllegalArgumentException("manifest entries must be a non-null array");
    }
    List<AnalysisContext.DependencyCoordinateEntry> entries = manifestEntries(entriesNode, repositoryRoot);
    String fingerprint = manifestFingerprint(node, entries);
    return new AnalysisContext.DependencyCoordinateManifest(
        schemaVersion, owner, fingerprint, entries);
  }
}
