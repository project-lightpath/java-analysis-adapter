package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** Manual command-line entry point for the VPE-to-Java adapter handoff. */
public final class ManualAnalysisMain {
  private ManualAnalysisMain() {}

  public static void main(String[] args) {
    try {
      Map<String, String> options = options(args);
      String contextPath = required(options, "context");
      String outputPath = required(options, "output");
      AnalysisContext context = AnalysisContextLoader.load(Path.of(contextPath));
      SemanticCallFacts facts = new JavaAnalysisAdapter().analyze(context);
      SemanticCallFactsJsonWriter.write(facts, Path.of(outputPath));
      System.err.printf(
          "manual Java analysis passed: context=%s providerFacts=%d frameworkFacts=%d output=%s%n",
          facts.contextId(),
          facts.providerFacts().size(),
          facts.frameworkFacts().size(),
          outputPath);
      String attestationPath = options.get("attestation");
      if (attestationPath != null && !attestationPath.isBlank()) {
        // The manifest triggers the attestation analysis over the same scan.
        String attestationOutput = required(options, "attestation-output");
        AttestationManifest manifest = AttestationManifest.load(Path.of(attestationPath));
        AttestationReverseChainJsonWriter.write(
            AttestationManifestAnalysis.analyze(facts, manifest),
            Path.of(attestationOutput));
        System.err.printf(
            "attestation analysis passed: symbols=%d output=%s%n",
            manifest.symbols().size(),
            attestationOutput);
      }
    } catch (IOException | IllegalArgumentException error) {
      System.err.println("manual Java analysis failed: " + error.getMessage());
      System.exit(1);
    }
  }

  /**
   * Parses {@code --name=value} arguments; rejects unknown names with
   * the valid list (#97) — a typo'd or version-mismatched flag must
   * fail loudly, never look like success — and rejects an orphaned
   * {@code --attestation-output} without its {@code --attestation}
   * companion (review finding 1: the companion alone was silently
   * dropped, the same defect class).
   */
  static Map<String, String> options(String[] args) {
    Set<String> known = Set.of(
        "context", "output", "attestation", "attestation-output");
    Map<String, String> result = new HashMap<>();
    for (String argument : args) {
      if (!argument.startsWith("--") || !argument.contains("=")) {
        throw new IllegalArgumentException("arguments must use --name=value form: " + argument);
      }
      int separator = argument.indexOf('=');
      String name = argument.substring(2, separator).trim();
      String value = argument.substring(separator + 1).trim();
      if (name.isEmpty() || value.isEmpty()) {
        throw new IllegalArgumentException("argument name and value must not be empty");
      }
      if (!known.contains(name)) {
        throw new IllegalArgumentException("unknown argument " + argument
            + " (valid arguments: " + String.join(", ",
                known.stream().sorted().map(opt -> "--" + opt).toList()) + ")");
      }
      result.put(name, value);
    }
    if (result.containsKey("attestation-output") && !result.containsKey("attestation")) {
      throw new IllegalArgumentException(
          "--attestation-output requires --attestation (it names the output"
              + " for the attestation analysis)");
    }
    return result;
  }

  private static String required(Map<String, String> options, String name) {
    String value = options.get(name);
    if (value == null || value.isBlank()) {
      throw new IllegalArgumentException("--" + name + " is required");
    }
    return value;
  }
}
