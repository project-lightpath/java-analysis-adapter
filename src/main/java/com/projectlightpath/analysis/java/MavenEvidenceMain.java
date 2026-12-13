package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * CLI entry point of the Maven coordinate-evidence helper (#244):
 * {@code --request=<path> --response=<path>}; reads one strict request
 * document and atomically writes the canonical response document. A refused
 * input leaves the response file untouched (no success-looking leftovers).
 */
public final class MavenEvidenceMain {

  private static final Set<String> KNOWN_OPTIONS = Set.of("request", "response");

  private MavenEvidenceMain() {}

  public static void main(String[] args) {
    try {
      run(args);
    } catch (IOException | IllegalArgumentException | MavenEvidenceFailure error) {
      String code = error instanceof MavenEvidenceFailure failure
          ? failure.code()
          : "resolver_failed";
      System.err.println(code + ": " + error.getMessage());
      System.exit(1);
    }
  }

  /** Testable body without the process-level exit (house run() pattern). */
  static void run(String[] args) throws IOException {
    Map<String, String> options = options(args);
    String requestJson = Files.readString(
        Path.of(options.get("request")), StandardCharsets.UTF_8);
    Map<String, Object> response = MavenEvidenceService.resolve(requestJson);
    writeAtomically(Path.of(options.get("response")),
        MavenEvidenceJson.stringify(response).getBytes(StandardCharsets.UTF_8));
  }

  /**
   * Parses {@code --name=value} arguments; unknown and repeated names are
   * rejected loudly (#97/#108 house pattern) - a typo'd or duplicated flag
   * must never look like success.
   */
  static Map<String, String> options(String[] args) {
    Map<String, String> result = new HashMap<>();
    for (String argument : args) {
      parseArgument(argument, result);
    }
    for (String required : KNOWN_OPTIONS) {
      if (!result.containsKey(required)) {
        throw new IllegalArgumentException("--" + required + " is required");
      }
    }
    return result;
  }

  private static void parseArgument(String argument, Map<String, String> result) {
    if (!argument.startsWith("--") || !argument.contains("=")) {
      throw new IllegalArgumentException(
          "arguments must use --name=value form: " + argument);
    }
    int separator = argument.indexOf('=');
    String name = argument.substring(2, separator).trim();
    String value = argument.substring(separator + 1).trim();
    if (name.isEmpty() || value.isEmpty()) {
      throw new IllegalArgumentException(
          "argument name and value must not be empty: " + argument);
    }
    if (!KNOWN_OPTIONS.contains(name)) {
      throw new IllegalArgumentException("unknown argument " + argument
          + " (valid arguments: --request, --response)");
    }
    if (result.containsKey(name)) {
      throw new IllegalArgumentException("duplicate argument --" + name);
    }
    result.put(name, value);
  }

  private static void writeAtomically(Path output, byte[] bytes) throws IOException {
    if (output.getParent() != null) {
      Files.createDirectories(output.getParent());
    }
    Path temporary = output.resolveSibling(
        output.getFileName() + ".tmp-" + ProcessHandle.current().pid());
    try {
      Files.write(temporary, bytes, StandardOpenOption.CREATE,
          StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
      try {
        Files.move(temporary, output, StandardCopyOption.ATOMIC_MOVE,
            StandardCopyOption.REPLACE_EXISTING);
      } catch (AtomicMoveNotSupportedException unsupported) {
        Files.move(temporary, output, StandardCopyOption.REPLACE_EXISTING);
      }
    } finally {
      // CR5: a failed publication leaves no tmp sibling behind - the bytes
      // may be a full or partial response, either looks publishable on disk.
      Files.deleteIfExists(temporary);
    }
  }
}
