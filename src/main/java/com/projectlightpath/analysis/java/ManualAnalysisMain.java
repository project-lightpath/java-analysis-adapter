package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Manual command-line entry point for the VPE-to-Java adapter handoff. */
public final class ManualAnalysisMain {
  private ManualAnalysisMain() {}

  public static void main(String[] args) {
    try {
      run(args);
    } catch (IOException | IllegalArgumentException error) {
      System.err.println("manual Java analysis failed: " + error.getMessage());
      System.exit(1);
    }
  }

  /**
   * RED-stage extraction for #108: the main body without the
   * process-level catch, so the CLI path is testable in-JVM
   * ({@code main} would {@code System.exit} the parallel test lane).
   * Behavior-identical to the previous inline body.
   */
  static void run(String[] args) throws IOException {
    Map<String, String> options = options(args);
    String contextPath = required(options, "context");
    String outputPath = required(options, "output");
    // #108: advisory names validate BEFORE any scan runs or output is
    // written — a bad --advisory value must not leave a success-looking
    // section-less artifact on disk.
    List<String> advisoryNames = options.containsKey("advisory")
        ? advisoryNames(options.get("advisory"))
        : List.of();
    AnalysisContext context = AnalysisContextLoader.load(Path.of(contextPath));
    SemanticCallFacts facts = new JavaAnalysisAdapter().analyze(context);
    Map<String, Object> advisorySection = advisoryNames.isEmpty()
        ? null
        : AdvisoryJsonSection.section(
            AdvisoryTypeLookup.of(context), advisoryNames, facts);
    SemanticCallFactsJsonWriter.write(facts, advisorySection, Path.of(outputPath));
    System.err.printf(
        "manual Java analysis passed: context=%s providerFacts=%d frameworkFacts=%d output=%s%n",
        facts.contextId(),
        facts.providerFacts().size(),
        facts.frameworkFacts().size(),
        outputPath);
    if (advisorySection != null) {
      System.err.printf(
          "advisory analysis passed: queries=%d resolved=%d output=%s%n",
          advisoryNames.size(),
          AdvisoryJsonSection.resolvedCount(advisorySection),
          outputPath);
    }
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
  }

  /**
   * Splits the {@code --advisory} value (#108): comma-joined FQCNs,
   * each trimmed, in input order with duplicates preserved. A blank
   * entry (trailing comma, whitespace-only segment) is rejected
   * loudly naming the raw value — a silently skipped query is the
   * #97 "dropped input" defect class.
   */
  static List<String> advisoryNames(String raw) {
    if (raw == null || raw.isBlank()) {
      throw new IllegalArgumentException("--advisory value must not be empty");
    }
    List<String> names = new ArrayList<>();
    for (String entry : raw.split(",", -1)) {
      String name = entry.trim();
      if (name.isEmpty()) {
        throw new IllegalArgumentException(
            "--advisory entries must not be empty: " + raw);
      }
      names.add(name);
    }
    return List.copyOf(names);
  }

  /**
   * Parses {@code --name=value} arguments; rejects unknown names with
   * the valid list (#97) and repeated names (#108 review) — a typo'd,
   * version-mismatched, or duplicated flag must fail loudly, never
   * look like success. #118: an orphan {@code --attestation-output}
   * (without {@code --attestation}) is rejected here too — the flag
   * validation chokepoint — so the orphan never reaches a scan that
   * would silently drop the requested chain document.
   */
  static Map<String, String> options(String[] args) {
    Set<String> known = Set.of(
        "context", "output", "advisory", "attestation", "attestation-output");
    Map<String, String> result = new HashMap<>();
    for (String argument : args) {
      parseArgument(argument, known, result);
    }
    // #118: --attestation-output is only read by run() when
    // --attestation is present, so an orphan value would be silently
    // dropped while the run looks successful — reject it here, at the
    // same fail-closed validation point as the unknown/duplicate
    // rejections, before any scan runs. The reverse direction
    // (--attestation without --attestation-output) stays run()'s
    // required() concern.
    if (result.containsKey("attestation-output") && !result.containsKey("attestation")) {
      throw new IllegalArgumentException(
          "argument --attestation-output requires --attestation");
    }
    return result;
  }

  /**
   * Validates and records one {@code --name=value} argument. Extracted
   * from {@link #options(String[])} unchanged (PMD forced the helper
   * placement; behavior is identical and covered by the green
   * {@code ManualAnalysisMainTest} cells).
   */
  private static void parseArgument(String argument, Set<String> known,
      Map<String, String> result) {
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
    if (result.containsKey(name)) {
      // #108 review: a repeated flag silently overwriting the earlier
      // value is the #97 dropped-input defect class — fail loudly.
      throw new IllegalArgumentException("duplicate argument --" + name);
    }
    result.put(name, value);
  }

  private static String required(Map<String, String> options, String name) {
    String value = options.get(name);
    if (value == null || value.isBlank()) {
      throw new IllegalArgumentException("--" + name + " is required");
    }
    return value;
  }
}
