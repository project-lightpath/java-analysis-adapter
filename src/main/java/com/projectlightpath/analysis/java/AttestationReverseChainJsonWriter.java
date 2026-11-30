package com.projectlightpath.analysis.java;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Serializes one {@link AttestationReverseChain} as a deterministic JSON
 * document, mirroring the hand-built-map style of
 * {@code SemanticCallFactsJsonWriter}.
 */
public final class AttestationReverseChainJsonWriter {

  private static final ObjectMapper MAPPER = new ObjectMapper()
      .enable(SerializationFeature.INDENT_OUTPUT)
      .setSerializationInclusion(JsonInclude.Include.NON_NULL);

  private AttestationReverseChainJsonWriter() {}

  /** Writes the chain document to {@code output} (or stdout for "-"). */
  public static void write(AttestationReverseChain chain, Path output) throws IOException {
    String json = toJson(chain) + "\n";
    if ("-".equals(output.toString())) {
      System.out.print(json);
      return;
    }
    writeFile(json, output);
  }

  /** Writes the manifest-level document with every result to {@code output}. */
  public static void write(
      List<AttestationReverseChain> results,
      Path output) throws IOException {
    writeFile(toJson(results) + "\n", output);
  }

  /** Renders the chain document as a string. */
  public static String toJson(AttestationReverseChain chain) {
    try {
      return MAPPER.writeValueAsString(document(chain));
    } catch (IOException error) {
      throw new IllegalStateException("attestation chain serialization failed", error);
    }
  }

  /** Renders one manifest-level document with every result, deterministically ordered. */
  public static String toJson(List<AttestationReverseChain> results) {
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("schemaVersion", "0.1.0");
    result.put("artifact", "AttestationAnalysis");
    result.put("results", results.stream()
        .map(AttestationReverseChainJsonWriter::document)
        .toList());
    try {
      return MAPPER.writeValueAsString(result);
    } catch (IOException error) {
      throw new IllegalStateException("attestation analysis serialization failed", error);
    }
  }

  /** Renders the chain document, creating parent directories as needed. */
  private static void writeFile(String json, Path output) throws IOException {
    Path parent = output.toAbsolutePath().normalize().getParent();
    if (parent != null) {
      Files.createDirectories(parent);
    }
    Files.writeString(output, json);
  }

  private static Map<String, Object> document(AttestationReverseChain chain) {
    Map<String, Object> result = new LinkedHashMap<>();
    Map<String, Object> attestation = new LinkedHashMap<>();
    attestation.put("className", chain.attestation().className());
    attestation.put("methodName", chain.attestation().methodName());
    attestation.put("descriptor", chain.attestation().descriptor());
    attestation.put("displayName", chain.attestation().displayName());
    result.put("schemaVersion", "0.1.0");
    result.put("artifact", "AttestationReverseChain");
    result.put("attestation", attestation);
    result.put("mappingStatus", chain.mappingStatus().id());
    result.put("detail", chain.detail());
    result.put("chains", chain.chains().stream()
        .map(AttestationReverseChainJsonWriter::chain)
        .toList());
    // The ADR-0057 presentation contract (#100): the deduped view is
    // additive — one representative chain per unique entrypoint, the
    // same serialization as the full chain set.
    result.put("entrypoints", chain.entrypoints().stream()
        .map(AttestationReverseChainJsonWriter::chain)
        .toList());
    result.put("unterminated", chain.unterminated().stream()
        .map(AttestationReverseChainJsonWriter::unterminated)
        .toList());
    return result;
  }

  private static Map<String, Object> chain(AttestationReverseChain.Chain chain) {
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("edges", chain.edges().stream()
        .map(AttestationReverseChainJsonWriter::edge)
        .toList());
    result.put("allEdgesDefinite", chain.allEdgesDefinite());
    result.put("definite", chain.definite());
    // Issue #102: additive — present only when the composition holds.
    if (chain.composition() != null) {
      result.put("composition", composition(chain.composition()));
    }
    result.put("root", root(chain.root()));
    return result;
  }

  /** Renders the chain-level composition grade with its per-hop evidence. */
  private static Map<String, Object> composition(
      AttestationReverseChain.Composition composition) {
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("grade", composition.grade().id());
    result.put("hops", composition.hops().stream()
        .map(hop -> {
          Map<String, Object> pinned = new LinkedHashMap<>();
          pinned.put("edgeFactId", hop.edgeFactId());
          pinned.put("wiringFactIds", hop.wiringFactIds());
          pinned.put("delegationFactIds", hop.delegationFactIds());
          return pinned;
        })
        .toList());
    return result;
  }

  private static Map<String, Object> unterminated(AttestationReverseChain.Unterminated branch) {
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("edges", branch.edges().stream()
        .map(AttestationReverseChainJsonWriter::edge)
        .toList());
    result.put("reason", branch.reason());
    result.put("detail", branch.detail());
    return result;
  }

  private static Map<String, Object> edge(AttestationReverseChain.Edge edge) {
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("factId", edge.factId());
    result.put("factSet", edge.factSet());
    result.put("relationshipType", edge.relationshipType());
    result.put("caller", edge.caller());
    result.put("callee", edge.callee());
    result.put("certainty", edge.certainty().id());
    result.put("calleeSignature", edge.calleeSignature());
    result.put("descriptorStatus", edge.descriptorStatus().id());
    return result;
  }

  private static Map<String, Object> root(AttestationReverseChain.Root root) {
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("factId", root.factId());
    result.put("caller", root.caller());
    result.put("certainty", root.certainty().id());
    result.put("relationshipType", root.relationshipType());
    result.put("descriptorStatus", root.descriptorStatus().id());
    return result;
  }
}
