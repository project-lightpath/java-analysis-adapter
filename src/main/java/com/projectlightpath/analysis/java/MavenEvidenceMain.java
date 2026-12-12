package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;

/**
 * CLI entry point of the Maven coordinate-evidence helper (#244):
 * {@code --request=<path> --response=<path>}; reads one strict request
 * document and atomically writes the canonical response document.
 */
public final class MavenEvidenceMain {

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
    Path requestPath = requestPath(args);
    Path responsePath = responsePath(args);
    String requestJson = Files.readString(requestPath, StandardCharsets.UTF_8);
    Map<String, Object> response = MavenEvidenceService.resolve(requestJson);
    writeAtomically(responsePath,
        MavenEvidenceJson.stringify(response).getBytes(StandardCharsets.UTF_8));
  }

  private static Path requestPath(String[] args) {
    return Path.of(option(args, "request"));
  }

  private static Path responsePath(String[] args) {
    return Path.of(option(args, "response"));
  }

  private static String option(String[] args, String name) {
    throw new UnsupportedOperationException("RED_244 stub");
  }

  private static void writeAtomically(Path output, byte[] bytes) throws IOException {
    throw new UnsupportedOperationException("RED_244 stub");
  }
}
