package com.projectlightpath.analysis.java;

import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.write;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Scratch debug 3: empty-slice registration candidates — deleted after. */
final class ScratchDebug3Test {

  @TempDir
  Path temp;

  private void probe(String id, String usageSource) throws Exception {
    Path root = temp.resolve(id + "/src/main/java");
    write(root, "demo/Usage.java", usageSource);
    try {
      SourceMetadataScanner scanner =
          WildcardTestHarness.scanner(id, root, temp);
      SourceMetadataScannerState.SourceFile file =
          scanner.sourceFile("demo.Usage").orElseThrow();
      String header = SourceMetadataScanner.maskStringLiterals(
          SourceMetadataScanner.typeHeader(file, "demo.Usage"));
      System.out.println("DBG3 " + id + ": REGISTERED typeName="
          + file.typeName() + " header=[" + header + "]");
    } catch (Exception error) {
      System.out.println("DBG3 " + id + ": FAILED " + error);
    }
  }

  @Test
  void emptySliceCandidates() throws Exception {
    probe("cand-a",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public class Usage extends implements Flag {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    probe("cand-b",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public class Usage extends {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
  }
}
