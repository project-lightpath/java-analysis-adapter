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
abstract class AnalysisContextLoaderLayer06 extends AnalysisContextLoaderLayer05 {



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

  static ContextInputs contextInputs(ContextDocument document, JsonNode documentNode) {
    validateSchema(document);
    String id = required(document.id(), "context id");
    AnalysisContext.Framework framework = parseFramework(document.framework());
    String fixtureId = firstNonBlank(
        document.fixtureId(), document.fixture() == null ? null : document.fixture().id());
    int javaRelease = javaRelease(document);
    Path repositoryRoot = requiredDirectory(document.repositoryRoot(), "repository root");
    Path applicationClasses = requiredDirectory(document.applicationClasses(), "application classes");
    boolean classpathRequired = dependencyClasspathRequired(documentNode);
    AnalysisContext.DependencyCoordinateManifest manifest = dependencyCoordinateManifest(
        documentNode, repositoryRoot);
    return new ContextInputs(
        id,
        framework,
        fixtureId,
        javaRelease,
        repositoryRoot,
        applicationClasses,
        classpathRequired,
        manifest,
        provenance(document.provenance(), documentNode),
        contextDigest(documentNode));
  }

  /**
   * Parses the VPE context digest off the raw root node (#245, #254):
   * required on the serialized 0.2.0 handoff (mirrors the producer's
   * `context_digest_missing`), an explicit null is rejected, and a
   * present value must be a nonblank lowercase SHA-256. The adapter
   * never derives or re-emits the digest — VPE computes and verifies it
   * against provenance and keys GraphEvidenceReport from it.
   */
  static String contextDigest(JsonNode root) {
    if (!root.has("contextDigest")) {
      throw new IllegalArgumentException("contextDigest is required");
    }
    JsonNode value = root.get("contextDigest");
    if (value == null || value.isNull()) {
      throw new IllegalArgumentException("contextDigest must not be null");
    }
    String digest = requiredText(root, "contextDigest", "contextDigest");
    validateFingerprint(digest, "contextDigest");
    return digest;
  }

  /** Converts the validated JSON handoff document into an immutable context. */
  static AnalysisContext fromDocument(ContextDocument document, JsonNode documentNode) {
    require(document, "analysis context");
    ContextInputs inputs = contextInputs(document, documentNode);
    AnalysisContext.Builder builder = baseBuilder(document, inputs);
    addRoots(builder, document, inputs.repositoryRoot());
    addDependencyClasspath(builder, document, documentNode, inputs);
    addInputMode(builder, document, inputs.repositoryRoot());
    addFrameworkMetadata(builder, document);
    builder.frameworkBindingMetadata(bindingMetadata(document));
    builder.handoff(handoff(document, documentNode, inputs.manifest()));
    return builder.build();
  }
}