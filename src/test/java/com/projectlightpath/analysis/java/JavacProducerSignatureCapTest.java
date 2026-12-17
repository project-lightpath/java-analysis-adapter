package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.Isolated;

/**
 * Issue #211 D14-2 (PLAN-211 §14, the blocking R1 finding): the
 * S3-constructible wrong-DEFINITE. A producer-signature metadata row
 * rests on the TEXTUAL descriptor of a method whose correlation
 * DECLINED (multi_type_file: the file declares a nested Helper, so
 * the index records two types), while javac's TRUE descriptor of the
 * method disproves the match — `make(String s)` under an inherited
 * (classpath) member type `String` renders textually as
 * `(Ljava/lang/String;)Ldemo/Shared;` (the textual resolver cannot
 * see the superclass), which equals the row's signature describing a
 * DIFFERENT bean; javac renders the method as
 * `(Ldemo/Base$String;)Ldemo/Shared;`. The exact-selection rule on
 * that row grants a javac-disprovable DEFINITE; the cap (#202
 * pattern) deflates it to UNRESOLVE flag-on, keeping the flag-off
 * golden (the opt-out keeps the textual DEFINITE — the #66
 * discipline).
 */
@Isolated
@Execution(ExecutionMode.SAME_THREAD)
class JavacProducerSignatureCapTest {
  private static final String FLAG = "flpath.java.symbolindex";

  @TempDir Path temp;

  /** The saved incoming flag value (K231, 4935586493). */
  private String savedIncomingFlag;

  @BeforeEach
  void saveIncomingFlag() {
    savedIncomingFlag = System.getProperty(FLAG);
  }

  @AfterEach
  void clearFlag() {
    if (savedIncomingFlag == null) {
      System.clearProperty(FLAG);
    } else {
      System.setProperty(FLAG, savedIncomingFlag);
    }
  }

  @Test
  void textualDescriptorExactSelectionCannotBeDefinite() throws IOException {
    Path project = temp.resolve("r1cap");
    Path sourceRoot = project.resolve("src/main/java");
    Path classes = Files.createDirectories(project.resolve("classes"));
    Path external = Files.createDirectories(project.resolve("external-src"));
    write(external, "demo/Base.java",
        "package demo; public class Base { public class String { } }\n");
    write(sourceRoot, "demo/Shared.java",
        "package demo; public class Shared { }\n");
    write(sourceRoot, "demo/Consumer.java", """
        package demo;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired public Consumer(Shared shared) { }
        }
        """);
    write(sourceRoot, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        public class Config extends Base {
          @Bean public Shared make(String s) { return null; }
          public Shared make(java.lang.String s) { return null; }
          class Helper { }
        }
        """);
    write(sourceRoot, "org/springframework/context/annotation/Bean.java",
        "package org.springframework.context.annotation;"
            + " public @interface Bean { }");
    write(sourceRoot, "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component { }");
    write(sourceRoot, "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired { }");
    org.junit.jupiter.api.Assertions.assertEquals(0,
        javax.tools.ToolProvider.getSystemJavaCompiler().run(
            null, null, null, "--release", "17", "-d", classes.toString(),
            external.resolve("demo/Base.java").toString()),
        "classpath dependency compile failed");

    AnalysisContext context = AnalysisContext.builder()
        .id("r1cap")
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("javac-producer-signature-cap-test")
        .javaRelease(17)
        .repositoryRoot(project)
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot,
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspath(List.of(classes))
        .dependencyClasspathRequired(false)
        .frameworkBindingMetadata(new AnalysisContext.FrameworkBindingMetadata(
            "0.1.0",
            // The row's producerSignature describes the (Ljava/lang/String;)
            // overload — NOT the shadowed bean make(String s), whose TRUE
            // descriptor is (Ldemo/Base$String;).
            List.of(new AnalysisContext.BindingCandidateMetadata(
                "makeRow", "demo.Shared", List.of(), List.of(), "producer",
                "demo.Config", "make",
                "(Ljava/lang/String;)Ldemo/Shared;",
                List.of(), List.of(), true, false, false, null, null)),
            List.of(new AnalysisContext.ResolvedBindingMetadata(
                "binding1", "demo.Consumer", "<init>", "Shared", 0,
                List.of(), "makeRow", true, true,
                "exact framework selection", null, null)),
            List.of()))
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "spring-bean-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"))
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();

    System.setProperty(FLAG, "true");
    SemanticCallFacts on = new JavaAnalysisAdapter()
        .analyze(context, AnalysisGraph.empty());
    org.junit.jupiter.api.Assertions.assertEquals(
        SemanticCallFacts.Certainty.UNRESOLVED,
        injectionCertainty(on),
        "an exact selection whose producer-signature row match rested on a "
            + "descriptor the correlation DECLINED (multi_type_file) is not "
            + "provable — the textual rendering javac disproves cannot "
            + "ground a DEFINITE: " + on.frameworkFacts());

    System.setProperty(FLAG, "false");
    SemanticCallFacts off = new JavaAnalysisAdapter()
        .analyze(context, AnalysisGraph.empty());
    org.junit.jupiter.api.Assertions.assertEquals(
        SemanticCallFacts.Certainty.DEFINITE,
        injectionCertainty(off),
        "the flag-off golden keeps the textual (wrong) DEFINITE — the "
            + "documented opt-out: " + off.frameworkFacts());
  }

  /**
   * PLAN-211 §16 cell 27 (CodeRabbit B-69j, the MAJOR): the D14-2 cap
   * bypassed through evidence SILENCE. On the cell-24 fixture plus an
   * additional MISSING included source root, the index is buildFailed
   * with members preserved; withSilencedEvidence strips the
   * multi_type_file abstention while the descriptor still comes from
   * the textual ladder — the gate (which reads the abstention) returns
   * false and exactBindingSelection grants a javac-disprovable
   * DEFINITE. The construction-site signal (§16 T6, R2-F2) closes it:
   * the row match rested on a textual rendering regardless of whether
   * its evidence survived silencing.
   */
  @Test
  void silencedEvidenceCannotBypassTheTextualDescriptorCap()
      throws IOException {
    Path project = temp.resolve("r1silence");
    Path sourceRoot = project.resolve("src/main/java");
    Path classes = Files.createDirectories(project.resolve("classes"));
    Path external = Files.createDirectories(project.resolve("external-src"));
    write(external, "demo/Base.java",
        "package demo; public class Base { public class String { } }\n");
    write(sourceRoot, "demo/Shared.java",
        "package demo; public class Shared { }\n");
    write(sourceRoot, "demo/Consumer.java", """
        package demo;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired public Consumer(Shared shared) { }
        }
        """);
    write(sourceRoot, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        public class Config extends Base {
          @Bean public Shared make(String s) { return null; }
          public Shared make(java.lang.String s) { return null; }
          class Helper { }
        }
        """);
    write(sourceRoot, "org/springframework/context/annotation/Bean.java",
        "package org.springframework.context.annotation;"
            + " public @interface Bean { }");
    write(sourceRoot, "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component { }");
    write(sourceRoot, "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired { }");
    org.junit.jupiter.api.Assertions.assertEquals(0,
        javax.tools.ToolProvider.getSystemJavaCompiler().run(
            null, null, null, "--release", "17", "-d", classes.toString(),
            external.resolve("demo/Base.java").toString()),
        "classpath dependency compile failed");

    AnalysisContext context = AnalysisContext.builder()
        .id("r1silence")
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("javac-producer-signature-cap-test")
        .javaRelease(17)
        .repositoryRoot(project)
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot,
            AnalysisContext.Scope.PRODUCTION, true)
        // The additional MISSING included source root: the index build
        // fails with members preserved; withSilencedEvidence strips the
        // multi_type_file abstention the cap's gate currently reads.
        .sourceRoot("src/extra/java", project.resolve("src/extra/java"),
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspath(List.of(classes))
        .dependencyClasspathRequired(false)
        .frameworkBindingMetadata(new AnalysisContext.FrameworkBindingMetadata(
            "0.1.0",
            List.of(new AnalysisContext.BindingCandidateMetadata(
                "makeRow", "demo.Shared", List.of(), List.of(), "producer",
                "demo.Config", "make",
                "(Ljava/lang/String;)Ldemo/Shared;",
                List.of(), List.of(), true, false, false, null, null)),
            List.of(new AnalysisContext.ResolvedBindingMetadata(
                "binding1", "demo.Consumer", "<init>", "Shared", 0,
                List.of(), "makeRow", true, true,
                "exact framework selection", null, null)),
            List.of()))
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "spring-bean-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"))
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();

    System.setProperty(FLAG, "true");
    SemanticCallFacts on = new JavaAnalysisAdapter()
        .analyze(context, AnalysisGraph.empty());
    org.junit.jupiter.api.Assertions.assertEquals(
        SemanticCallFacts.Certainty.UNRESOLVED,
        injectionCertainty(on),
        "silencing the abstention evidence never silences the FACT it "
            + "records — the row match still rests on a textual "
            + "rendering javac disproves, so no DEFINITE: "
            + on.frameworkFacts());
  }

  /**
   * PLAN-211 §16 cell 28 (R3-F1), as constructed at RED time: the
   * error-parameter render boundary. The intended member-present /
   * render-abstain state is NOT reachable through this construction —
   * the member LOOKUP guards reject the error-typed member, so the
   * correlation declines WITH evidence present and the old gate caps.
   * The R3-F1 fallback applies (the 26b defensive-branch precedent):
   * the state stays covered by the construction-site signal
   * defensively, and this cell pins the reachable boundary — an
   * unresolvable parameter type never yields a DEFINITE on its
   * textual rendering, whatever arm of the ladder renders it.
   * Disclosed green-at-HEAD (the RESOLUTION-202 findings-2
   * precedent).
   */
  @Test
  void renderAbstainTextualDescriptorCannotBeDefinite() throws IOException {
    Path project = temp.resolve("r1render");
    Path sourceRoot = project.resolve("src/main/java");
    Path classes = Files.createDirectories(project.resolve("classes"));
    write(sourceRoot, "demo/Shared.java",
        "package demo; public class Shared { }\n");
    write(sourceRoot, "demo/Consumer.java", """
        package demo;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired public Consumer(Shared shared) { }
        }
        """);
    // make(missing.Type): the member correlates (unique name+arity),
    // but the parameter type does not resolve — the binary render
    // abstains on the blank component, and the TEXTUAL ladder renders
    // (Lmissing/Type;)Ldemo/Shared;.
    write(sourceRoot, "demo/Config.java", """
        package demo;
        import org.springframework.context.annotation.Bean;
        public class Config {
          @Bean public Shared make(missing.Type t) { return null; }
        }
        """);
    write(sourceRoot, "org/springframework/context/annotation/Bean.java",
        "package org.springframework.context.annotation;"
            + " public @interface Bean { }");
    write(sourceRoot, "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component { }");
    write(sourceRoot, "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired { }");

    AnalysisContext context = AnalysisContext.builder()
        .id("r1render")
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("javac-producer-signature-cap-test")
        .javaRelease(17)
        .repositoryRoot(project)
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot,
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .frameworkBindingMetadata(new AnalysisContext.FrameworkBindingMetadata(
            "0.1.0",
            List.of(new AnalysisContext.BindingCandidateMetadata(
                "makeRow", "demo.Shared", List.of(), List.of(), "producer",
                "demo.Config", "make",
                "(Lmissing/Type;)Ldemo/Shared;",
                List.of(), List.of(), true, false, false, null, null)),
            List.of(new AnalysisContext.ResolvedBindingMetadata(
                "binding1", "demo.Consumer", "<init>", "Shared", 0,
                List.of(), "makeRow", true, true,
                "exact framework selection", null, null)),
            List.of()))
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "spring-bean-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"))
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();

    System.setProperty(FLAG, "true");
    SemanticCallFacts on = new JavaAnalysisAdapter()
        .analyze(context, AnalysisGraph.empty());
    org.junit.jupiter.api.Assertions.assertEquals(
        SemanticCallFacts.Certainty.UNRESOLVED,
        injectionCertainty(on),
        "an unresolvable parameter type never grounds a DEFINITE on its "
            + "textual rendering, whatever arm of the ladder rendered "
            + "it: " + on.frameworkFacts());
  }

  private static SemanticCallFacts.Certainty injectionCertainty(
      SemanticCallFacts facts) {
    return facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .findFirst()
        .orElseThrow(() -> new org.opentest4j.AssertionFailedError(
            "no injection fact"))
        .certainty();
  }

  private void write(Path root, String relative, String source)
      throws IOException {
    Path path = root.resolve(relative);
    Files.createDirectories(path.getParent());
    Files.writeString(path, source);
  }
}
