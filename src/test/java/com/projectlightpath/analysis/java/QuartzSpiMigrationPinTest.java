package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * #266 REFACTOR: the quartz LEGACY-consult migration pins — the two
 * preserved gate gaps assert TODAY's behavior with boundary comments +
 * issue links, so closing either later fails loudly (the
 * pin-the-miss discipline, PLAN-266 §2.1 axis 11). Green BEFORE and
 * AFTER the migration by design: the migration is behavior-identical,
 * and these cells prove it.
 *
 * <p>Each pin builds a registrar seam (the {@code @Bean}
 * JobBuilder.newJob(X.class) shape, the e2e quartz-registrar fixture
 * precedent) because {@code quartzJobEntrypoints} early-returns when
 * registrar sites are empty. Default (non-sootup) lane.
 */
final class QuartzSpiMigrationPinTest {

  @TempDir
  Path temp;

  /**
   * Pin (a), the arm-A ADMIT-direction gap: a member namesake
   * {@code Job} in an enclosing type binds the implements clause under
   * javac (JLS 6.4.1: the enclosing chain's members are in scope at
   * the clause), but {@code implementsNamedInterface} has NO shadow
   * guards and admits org.quartz.Job — the gate-level match is
   * fabricated (fact-level fabrication still bounded by the
   * registrar seam). PRESERVED behavior-identically by the #266
   * LEGACY consult; closing the gap is a follow-up behavior change,
   * the owner's call (#266 §1.6).
   */
  @Test
  void armAShadowGapStillAdmits() throws IOException {
    Path sourceRoot = root("arm-a-gap");
    writeQuartzStubs(sourceRoot);
    write(sourceRoot, "demo/Config.java", """
        package demo;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        @Configuration
        public class Config {
          @Bean
          public JobDetail namesakeJobDetail() {
            return JobBuilder.newJob(Outer.NamesakeJob.class).build();
          }
        }
        """);
    write(sourceRoot, "demo/Outer.java", """
        package demo;
        import org.quartz.Job;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        public class Outer {
          public interface Job extends org.quartz.Job { }
          public static class NamesakeJob implements Job {
            public void execute(JobExecutionContext context) throws JobExecutionException { }
          }
        }
        """);
    SemanticCallFacts facts = analyze(sourceRoot);
    assertEquals(1, quartzFacts(facts, "demo.Outer$NamesakeJob#execute").size(),
        "the arm-A NO-guard gap is TODAY's pinned behavior: the gate admits"
            + " org.quartz.Job while javac binds the enclosing member namesake"
            + " (ledger entry 7, #266 §1.6)");
  }

  /**
   * Pin (b), the arm-B FALSE-SILENCE over-decline: a self-member
   * namesake {@code QuartzJobBean} does NOT shadow the import at the
   * type's own header (JDK-4901280 — javac binds the import, so this
   * IS a real QuartzJobBean subclass at runtime), but the body-scoped
   * guard fires on self-members and arm-B declines — a real registered
   * job the adapter never declares. PRESERVED behavior-identically by
   * the #266 LEGACY consult; closing the over-decline is a follow-up
   * behavior change, the owner's call (#266 §1.6).
   */
  @Test
  void armBSelfMemberOverDeclineStillDeclines() throws IOException {
    Path sourceRoot = root("arm-b-overdecline");
    writeQuartzStubs(sourceRoot);
    write(sourceRoot, "org/springframework/scheduling/quartz/QuartzJobBean.java",
        "package org.springframework.scheduling.quartz;\n"
            + "public abstract class QuartzJobBean { }\n");
    write(sourceRoot, "demo/Config.java", """
        package demo;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        @Configuration
        public class Config {
          @Bean
          public JobDetail beanJobDetail() {
            return JobBuilder.newJob(BeanJob.class).build();
          }
        }
        """);
    write(sourceRoot, "demo/BeanJob.java", """
        package demo;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        import org.springframework.scheduling.quartz.QuartzJobBean;
        public class BeanJob extends QuartzJobBean {
          public static class QuartzJobBean { }
          protected void executeInternal(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    SemanticCallFacts facts = analyze(sourceRoot);
    assertEquals(0, quartzFacts(facts, "demo.BeanJob#executeInternal").size(),
        "the arm-B self-member over-decline is TODAY's pinned behavior: javac"
            + " binds the import at the header (JDK-4901280) but the body-scoped"
            + " guard declines (ledger entry 7, #266 §1.6)");
    // The positive control: without the namesake the same shape mints —
    // the pin is a real split, not vacuous.
    Path controlRoot = root("arm-b-control");
    writeQuartzStubs(controlRoot);
    write(controlRoot, "org/springframework/scheduling/quartz/QuartzJobBean.java",
        "package org.springframework.scheduling.quartz;\n"
            + "public abstract class QuartzJobBean { }\n");
    write(controlRoot, "demo/Config.java", """
        package demo;
        import org.quartz.JobBuilder;
        import org.quartz.JobDetail;
        import org.springframework.context.annotation.Bean;
        import org.springframework.context.annotation.Configuration;
        @Configuration
        public class Config {
          @Bean
          public JobDetail beanJobDetail() {
            return JobBuilder.newJob(BeanJob.class).build();
          }
        }
        """);
    write(controlRoot, "demo/BeanJob.java", """
        package demo;
        import org.quartz.JobExecutionContext;
        import org.quartz.JobExecutionException;
        import org.springframework.scheduling.quartz.QuartzJobBean;
        public class BeanJob extends QuartzJobBean {
          protected void executeInternal(JobExecutionContext context) throws JobExecutionException { }
        }
        """);
    assertEquals(1,
        quartzFacts(analyze(controlRoot), "demo.BeanJob#executeInternal").size(),
        "the positive control: the same shape without the namesake mints");
  }

  /** The quartz framework_entrypoint facts for one callee. */
  private static List<SemanticCallFacts.Fact> quartzFacts(
      SemanticCallFacts facts, String callee) {
    return facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("framework_entrypoint"))
        .filter(item -> item.callee().equals(callee))
        .toList();
  }

  private SemanticCallFacts analyze(Path sourceRoot) {
    AnalysisContext context = AnalysisContext.builder()
        .id("k266-quartz-spi-pins")
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("k266-quartz-spi-migration-pin")
        .javaRelease(17)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "spring-quartz-job-registrations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"))
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
    return new JavaAnalysisAdapter().analyze(context, AnalysisGraph.empty());
  }

  /** Writes the org.quartz + registrar-annotation stub tree (the e2e fixture shape). */
  private static void writeQuartzStubs(Path root) throws IOException {
    write(root, "org/quartz/Job.java",
        "package org.quartz;\npublic interface Job { }\n");
    write(root, "org/quartz/JobExecutionContext.java",
        "package org.quartz;\npublic class JobExecutionContext { }\n");
    write(root, "org/quartz/JobExecutionException.java",
        "package org.quartz;\npublic class JobExecutionException extends Exception { }\n");
    write(root, "org/quartz/JobDetail.java",
        "package org.quartz;\npublic class JobDetail { }\n");
    write(root, "org/quartz/JobBuilder.java", """
        package org.quartz;
        public class JobBuilder {
          public static JobBuilder newJob(Class<? extends Job> type) { return new JobBuilder(); }
          public JobDetail build() { return new JobDetail(); }
        }
        """);
    write(root, "org/springframework/context/annotation/Bean.java",
        "package org.springframework.context.annotation;\n"
            + "public @interface Bean { }\n");
    write(root, "org/springframework/context/annotation/Configuration.java",
        "package org.springframework.context.annotation;\n"
            + "public @interface Configuration { }\n");
  }

  private Path root(String label) {
    return temp.resolve(label + "/src/main/java");
  }

  /** Writes one fixture source file. */
  private static void write(Path root, String relative, String source) throws IOException {
    Path path = root.resolve(relative);
    Files.createDirectories(path.getParent());
    Files.writeString(path, source);
  }
}
