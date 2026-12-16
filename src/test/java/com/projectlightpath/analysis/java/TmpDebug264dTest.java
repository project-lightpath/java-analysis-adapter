package com.projectlightpath.analysis.java;

import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.write;

import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** TEMPORARY debug probe (deleted before commit). */
final class TmpDebug264dTest {

  @TempDir
  Path temp;

  @Test
  void probeDepthTwo() throws Exception {
    Path root = temp.resolve("main/src/main/java");
    write(root, "demo/Account.java", "package demo; public class Account {}\n");
    write(root, "other/Super.java",
        "package other;\npublic class Super {\n"
        + "  public interface Holder {\n"
        + "    @interface Query { String value(); }\n"
        + "  }\n"
        + "}\n");
    write(root, "demo/AccountRepository.java",
        "package demo;\n"
        + "import org.springframework.data.jpa.repository.*;\n"
        + "public interface AccountRepository extends other.Super.Holder,\n"
        + "    org.springframework.data.jpa.repository.JpaRepository<Account, Long> {\n"
        + "  @Query(\"select a from Account a\")\n"
        + "  java.util.List<Account> findAll();\n"
        + "}\n");
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id("dbg-d2")
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("dbg")
        .javaRelease(17)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("main/classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", root, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "spring-bean-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"))
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "spring-data-repository-contract", "source_interface_metadata",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"));
    SourceMetadataScanner scanner = new SourceMetadataScanner(builder.build());
    scanner.files();
    var repoFile = scanner.files().stream()
        .filter(f -> f.simpleTypeName().equals("AccountRepository")).findFirst().orElseThrow();
    var method = SourceMetadataScanner.methods(repoFile).stream()
        .filter(m -> m.name().equals("findAll")).findFirst().orElseThrow();
    var m = WildcardBindingResolution.class.getDeclaredMethod("adjudicate",
        WildcardBindingResolution.Site.class, String.class, Set.class);
    m.setAccessible(true);
    Object v = m.invoke(null,
        new WildcardBindingResolution.Site(scanner, repoFile, "demo.AccountRepository",
            method.annotationBlock(), false, false, method),
        "Query", Set.of("org.springframework.data.jpa.repository.Query"));
    System.out.println("DBG verdict=" + v);
    var im = WildcardBindingUniverse.class.getDeclaredMethod("inheritedMemberAdjudication",
        SourceMetadataScanner.class, SourceMetadataScannerState.SourceFile.class,
        String.class, String.class, boolean.class);
    im.setAccessible(true);
    System.out.println("DBG rung4=" + im.invoke(null, scanner, repoFile,
        "demo.AccountRepository", "Query", false));
    var rq = WildcardBindingUniverse.class.getDeclaredMethod("resolveQualified",
        SourceMetadataScanner.class, String.class);
    rq.setAccessible(true);
    System.out.println("DBG resolveQualified=" + rq.invoke(null, scanner, "other.Super.Holder"));
    var dn = WildcardBindingUniverse.class.getDeclaredMethod("declaredNameOf",
        SourceMetadataScanner.class, SourceMetadataScannerState.SourceFile.class, String.class);
    dn.setAccessible(true);
    var superFile = scanner.files().stream()
        .filter(f -> f.simpleTypeName().equals("Super")).findFirst().orElseThrow();
    System.out.println("DBG declaredNameOf=" + dn.invoke(null, scanner, superFile, "other.Super.Holder"));
    System.out.println("DBG walkedKeys=" + scanner.declaredRootWalk().walked().keySet());
  }
}
