package com.projectlightpath.analysis.java;

import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.write;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** TEMPORARY debug probe (deleted before commit). */
final class TmpDebug264Test {

  @TempDir
  Path temp;

  @Test
  void probeRung4And5() throws IOException {
    // Rung 4 shape: interface extends demo.BaseRepository, JpaRepository.
    Path root = temp.resolve("main/src/main/java");
    Path testRoot = temp.resolve("main/src/test/java");
    write(root, "demo/Account.java", "package demo; public class Account {}\n");
    write(root, "demo/AccountRepository.java",
        "package demo;\n"
        + "import org.springframework.data.jpa.repository.*;\n"
        + "public interface AccountRepository extends demo.BaseRepository,\n"
        + "    org.springframework.data.jpa.repository.JpaRepository<Account, Long> {\n"
        + "  @Query(\"select a from Account a\")\n"
        + "  java.util.List<Account> findAll();\n"
        + "}\n");
    write(testRoot, "demo/BaseRepository.java",
        "package demo;\npublic interface BaseRepository {\n"
        + "  @interface Query { String value(); }\n"
        + "}\n");
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id("debug-264")
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("debug")
        .javaRelease(17)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("main/classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", root, AnalysisContext.Scope.PRODUCTION, true)
        .sourceRoot("src/test/java", testRoot, AnalysisContext.Scope.TEST, false)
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
    SourceMetadataScannerState.SourceFile file = scanner.files().stream()
        .filter(f -> f.typeName().equals("demo.AccountRepository"))
        .findFirst().orElseThrow();
    String header = SourceMetadataScanner.maskStringLiterals(
        SourceMetadataScanner.typeHeader(file, "demo.AccountRepository"));
    System.out.println("DBG header=[" + header + "]");
    int extendsIndex = SourceMetadataScanner.topLevelKeywordIndex(header, "extends");
    System.out.println("DBG extendsIndex=" + extendsIndex);
    int permits = SourceMetadataScanner.keywordIndexAfter(header, "permits", extendsIndex);
    int end = permits >= 0 ? permits : header.length();
    List<String> names = SourceMetadataScanner.typeNames(
        header.substring(extendsIndex + "extends".length(), end));
    System.out.println("DBG names=" + names);
    System.out.println("DBG implements="
        + SourceMetadataScanner.keywordIndexAfter(header, "implements", 0));
    // The walk
    AdvisoryDeclaredRootWalk walk = scanner.declaredRootWalk();
    System.out.println("DBG walkMissing=" + walk.missingDeclaredRoots()
        + " unparsed=" + walk.unparsedDeclaredFiles());
    for (var entry : walk.walked().entrySet()) {
      System.out.println("DBG walked key=" + entry.getKey()
          + " files=" + entry.getValue().size());
    }
    // Rung 4 verdict via reflection-free path
    Object verdict;
    try {
      var method = WildcardBindingResolution.class.getDeclaredMethod("adjudicate",
          SourceMetadataScanner.class, SourceMetadataScannerState.SourceFile.class,
          String.class, String.class, String.class, Set.class, boolean.class, List.class);
      method.setAccessible(true);
      verdict = method.invoke(null, scanner, file, "demo.AccountRepository",
          "  @Query(\"select a from Account a\")", "Query",
          Set.of("org.springframework.data.jpa.repository.Query"), false, null);
    } catch (ReflectiveOperationException error) {
      throw new IllegalStateException(error);
    }
    System.out.println("DBG verdict=" + verdict);

    // Rung 5 shape
    Path root2 = temp.resolve("main2/src/main/java");
    Path classes2 = temp.resolve("main2/classes");
    write(root2, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    Path sourceFile = temp.resolve("compile-src/demo/Type.java");
    Files.createDirectories(sourceFile.getParent());
    Files.writeString(sourceFile,
        "package demo;\npublic @interface Path { String value() default \"\"; }\n");
    Files.createDirectories(classes2);
    int code = javax.tools.ToolProvider.getSystemJavaCompiler().run(null, null, null,
        "-d", classes2.toString(), sourceFile.toString());
    System.out.println("DBG javac=" + code + " classfile="
        + Files.exists(classes2.resolve("demo/Path.class")));
    AnalysisContext.Builder b2 = AnalysisContext.builder()
        .id("debug-264b")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("debug")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(classes2)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", root2, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"));
    SourceMetadataScanner scanner2 = new SourceMetadataScanner(b2.build());
    scanner2.files();
    SourceMetadataScannerState.SourceFile usage = scanner2.files().get(0);
    System.out.println("DBG appClasses=" + scanner2.context.applicationClasses()
        + " exists=" + Files.exists(scanner2.context.applicationClasses()));
    try {
      var method = WildcardBindingResolution.class.getDeclaredMethod("adjudicate",
          SourceMetadataScanner.class, SourceMetadataScannerState.SourceFile.class,
          String.class, String.class, String.class, Set.class, boolean.class, List.class);
      method.setAccessible(true);
      Object v2 = method.invoke(null, scanner2, usage, "demo.Usage",
          "  @Path(\"/items\")", "Path",
          Set.of("jakarta.ws.rs.Path"), false, null);
      System.out.println("DBG verdict2=" + v2);
    } catch (ReflectiveOperationException error) {
      throw new IllegalStateException(error);
    }
  }
}
