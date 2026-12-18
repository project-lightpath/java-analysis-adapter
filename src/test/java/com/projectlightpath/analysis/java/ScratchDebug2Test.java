package com.projectlightpath.analysis.java;

import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.write;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Scratch debug for the GREEN failures — deleted after the run. */
final class ScratchDebug2Test {

  @TempDir
  Path temp;

  private WildcardBindingResolution.Adjudication seam(String id, Path root,
      String owner, String simpleName) {
    SourceMetadataScanner scanner = WildcardTestHarness.scanner(id, root, temp);
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile(owner).orElseThrow();
    return WildcardBindingResolution.adjudicate(
        new WildcardBindingResolution.Site(
            scanner, file, owner, file.source(), false, false, null),
        simpleName, AnnotationSurfaceRegistry.canonicalSet(
            AnnotationSurfaceRegistry.row(
                AnnotationSurfaceRegistry.Kind.ROUTE_METHOD_VALUE, simpleName)));
  }

  @Test
  void debugDuplicateSuperclass() throws Exception {
    Path root = temp.resolve("dbg24/src/main/java");
    write(root, "demo/Base.java", "package demo;\npublic class Base {\n}\n");
    write(root, "demo/Other.java",
        "package demo;\nclass Other {}\npublic class Base {\n}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication a =
        seam("dbg24", root, "demo.Usage", "Path");
    System.out.println("DBG24 verdict=" + a.verdict() + " reasons=" + a.reasons());
    List<SourceMetadataScannerState.TypeInfo> types =
        SourceMetadataScanner.typeDeclarations(
            WildcardTestHarness.scanner("dbg24", root, temp)
                .sourceFile("demo.Other").orElseThrow());
    for (SourceMetadataScannerState.TypeInfo type : types) {
      System.out.println("DBG24 Other declares: " + type.name());
    }
    List<SourceMetadataScannerState.SourceFile> walked =
        WildcardBindingUniverse.walkedSources(
            WildcardTestHarness.scanner("dbg24", root, temp));
    System.out.println("DBG24 walked files: " + walked.size());
    for (SourceMetadataScannerState.SourceFile f : walked) {
      System.out.println("DBG24 walked: " + f.path().getFileName()
          + " pkg=" + f.packageName());
    }
  }

  @Test
  void debugLocalClass() throws Exception {
    Path root = temp.resolve("dbg28/src/main/java");
    write(root, "demo/Base.java",
        "package demo;\n"
            + "public class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends Base {\n"
            + "  public void outer() {\n"
            + "    class Local {\n"
            + "      @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    SourceMetadataScanner scanner =
        WildcardTestHarness.scanner("dbg28", root, temp);
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Usage").orElseThrow();
    System.out.println("DBG28 file typeName=" + file.typeName());
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(file)) {
      System.out.println("DBG28 declares: " + type.name()
          + " start=" + type.start() + " end=" + type.end()
          + " containing=" + scanner.typeContaining(file, type.start())
          + " local=" + SourceMetadataScannerTextLayer13.isLocalType(file, type));
    }
    WildcardBindingResolution.Adjudication a =
        seam("dbg28", root, "demo.Usage$Local", "Path");
    System.out.println("DBG28 verdict=" + a.verdict() + " reasons=" + a.reasons());
  }
}
