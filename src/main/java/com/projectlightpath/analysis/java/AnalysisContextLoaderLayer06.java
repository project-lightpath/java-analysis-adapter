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
    ContextInputs inputs = new ContextInputs(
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
    sourceRevision(document, documentNode);
    return inputs;
  }

  /**
   * #256: the top-level sourceRevision is a producer cross-check
   * (mirrors VPE validateContextIdentity): required non-blank, and it
   * must equal provenance.sourceRevision. Validation mirror only — the
   * value is never bound into the model or re-emitted.
   */
  static void sourceRevision(ContextDocument document, JsonNode root) {
    JsonNode value = root.get("sourceRevision");
    if (value == null || value.isNull() || !value.isTextual()
        || value.textValue().isBlank()) {
      throw new IllegalArgumentException("analysis context sourceRevision is required");
    }
    String revision = value.textValue();
    if (!revision.equals(document.provenance() == null
        ? null
        : document.provenance().sourceRevision())) {
      throw new IllegalArgumentException(
          "analysis context sourceRevision must match provenance.sourceRevision");
    }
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