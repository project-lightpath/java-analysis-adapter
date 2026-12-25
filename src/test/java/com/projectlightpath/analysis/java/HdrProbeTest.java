package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class HdrProbeTest {
  @TempDir Path temp;

  private SemanticCallFacts analyze(Path root) {
    return AnnotationSurfaceMatrixSupport.quarkusRoutes(temp, root);
  }

  @Test
  void probe() throws IOException {
    Path jakarta = Path.of(
        "/private/var/folders/r7/gktmmltd1zq7wqhsjjslwsm80000gn/T/opencode/hdr-probe/jakarta/src/main/java");
    Path net = Path.of(
        "/private/var/folders/r7/gktmmltd1zq7wqhsjjslwsm80000gn/T/opencode/hdr-probe/net/src/main/java");
    System.out.println("PROBE-JAKARTA: " + analyze(jakarta).frameworkFacts());
    System.out.println("PROBE-NET: " + analyze(net).frameworkFacts());
    org.junit.jupiter.api.Assumptions.assumeTrue(false, "probe");
  }
}
