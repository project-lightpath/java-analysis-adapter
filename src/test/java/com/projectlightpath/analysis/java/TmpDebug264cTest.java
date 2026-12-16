package com.projectlightpath.analysis.java;

import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.write;

import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** TEMPORARY debug probe (deleted before commit). */
final class TmpDebug264cTest {

  @TempDir
  Path temp;

  @Test
  void probeRepositoryVerdict() throws Exception {
    Path sourceRoot = temp.resolve("ladder/src/main/java");
    write(sourceRoot, "demo/Account.java", "package demo; public class Account {}\n");
    write(sourceRoot, "demo/Source0.java", """
        package demo;
        public @interface Query {
          String value();
        }
        """);
    write(sourceRoot, "demo/Source1.java", """
        package demo;
        import org.springframework.data.jpa.repository.*;
        public interface AccountRepository
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          @Query("select a from Account a")
          java.util.List<Account> findAll();
        }
        """);
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id("dbg-repo")
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("dbg")
        .javaRelease(17)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("ladder/classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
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
    System.out.println("DBG params=[" + method.parameters() + "] start=" + method.start());
    var m = WildcardBindingResolution.class.getDeclaredMethod("adjudicate",
        SourceMetadataScanner.class, SourceMetadataScannerState.SourceFile.class,
        String.class, String.class, String.class, Set.class, boolean.class,
        boolean.class, SourceMetadataScannerState.MethodInfo.class);
    m.setAccessible(true);
    Object v = m.invoke(null, scanner, repoFile, "demo.AccountRepository",
        method.annotationBlock(), "Query",
        Set.of("org.springframework.data.jpa.repository.Query"), false, false, method);
    System.out.println("DBG verdict=" + v);
    System.out.println("DBG clause=" + JavacTypeParameterClause.parse(repoFile, method, "findAll"));
    String masked = SourceMetadataScanner.maskStringLiterals(
        SourceMetadataScanner.stripComments(repoFile.source()));
    for (var t : SourceMetadataScanner.typeDeclarations(repoFile)) {
      System.out.println("DBG type=" + t.name() + " kind=" + t.kind()
          + " containing=" + scanner.typeContaining(repoFile, t.start())
          + " clauseNames=" + JavacTypeParameterClause.typeClauseNames(masked, t));
    }
    System.out.println("DBG walkMissing=" + scanner.declaredRootWalk().missingDeclaredRoots()
        + " unparsed=" + scanner.declaredRootWalk().unparsedDeclaredFiles());
    System.out.println("DBG healthy="
        + WildcardBindingResolution.declaredUniverseHealthy(scanner));
    var sp = WildcardBindingUniverse.class.getDeclaredMethod("samePackageTopLevelNamesakes",
        SourceMetadataScanner.class, SourceMetadataScannerState.SourceFile.class, String.class);
    sp.setAccessible(true);
    System.out.println("DBG samePackage=" + sp.invoke(null, scanner, repoFile, "Query"));
    var eg = WildcardBindingResolution.class.getDeclaredMethod("entryGate",
        SourceMetadataScanner.class, SourceMetadataScannerState.SourceFile.class,
        String.class, String.class, Set.class);
    eg.setAccessible(true);
    System.out.println("DBG entryGate=" + eg.invoke(null, scanner, repoFile,
        method.annotationBlock(), "Query",
        Set.of("org.springframework.data.jpa.repository.Query")));
    var tp = WildcardBindingResolution.class.getDeclaredMethod("typeParameterNamesake",
        SourceMetadataScannerState.SourceFile.class, String.class, String.class,
        SourceMetadataScannerState.MethodInfo.class);
    tp.setAccessible(true);
    System.out.println("DBG rung2b=" + tp.invoke(null, repoFile, "demo.AccountRepository",
        "Query", method));
    var synthetic = new SourceMetadataScannerState.MethodInfo(
        method.name(), "()", method.annotationBlock(),
        method.start(), method.end(), method.line(), method.returnType());
    System.out.println("DBG syntheticParse=" + JavacTypeParameterClause.parse(repoFile, synthetic, "findAll"));
    String masked2 = SourceMetadataScanner.maskStringLiterals(
        SourceMetadataScanner.stripComments(repoFile.source()));
    System.out.println("DBG maskedAt180=[" + masked2.substring(170, 240) + "]");
    var inf = WildcardBindingResolution.class.getDeclaredMethod("inFileNamesake",
        SourceMetadataScannerState.SourceFile.class, String.class, String.class,
        boolean.class);
    inf.setAccessible(true);
    System.out.println("DBG rung2=" + inf.invoke(null, repoFile, "demo.AccountRepository",
        method.annotationBlock(), "Query", false));
    var spa = WildcardBindingResolution.class.getDeclaredMethod("samePackageAdjudication",
        SourceMetadataScanner.class, SourceMetadataScannerState.SourceFile.class, String.class);
    spa.setAccessible(true);
    System.out.println("DBG rung3=" + spa.invoke(null, scanner, repoFile, "Query"));
    var ima = WildcardBindingUniverse.class.getDeclaredMethod("inheritedMemberAdjudication",
        SourceMetadataScanner.class, SourceMetadataScannerState.SourceFile.class,
        String.class, String.class, boolean.class);
    ima.setAccessible(true);
    System.out.println("DBG rung4=" + ima.invoke(null, scanner, repoFile,
        "demo.AccountRepository", "Query", false));
  }
}
