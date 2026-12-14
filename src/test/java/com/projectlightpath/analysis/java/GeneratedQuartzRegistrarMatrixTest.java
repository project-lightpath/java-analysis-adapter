package com.projectlightpath.analysis.java;

import static com.projectlightpath.analysis.java.RegistrationCallSiteMatrixSupport.ArgumentShape;
import static com.projectlightpath.analysis.java.RegistrationCallSiteMatrixSupport.Mechanism;
import static com.projectlightpath.analysis.java.RegistrationCallSiteMatrixSupport.SiteGate;
import static com.projectlightpath.analysis.java.RegistrationCallSiteMatrixSupport.assertEntrypoint;
import static com.projectlightpath.analysis.java.RegistrationCallSiteMatrixSupport.assertNoEntrypoint;
import static com.projectlightpath.analysis.java.RegistrationCallSiteMatrixSupport.quartzFacts;
import static com.projectlightpath.analysis.java.RegistrationCallSiteMatrixSupport.quartzJob;
import static com.projectlightpath.analysis.java.RegistrationCallSiteMatrixSupport.quartzStubs;
import static com.projectlightpath.analysis.java.RegistrationCallSiteMatrixSupport.rows;
import static com.projectlightpath.analysis.java.RegistrationCallSiteMatrixSupport.write;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.io.TempDir;

/**
 * #267 generated matrix — the Quartz registrar row
 * (TEXTUAL_RECEIVER / FIRST_ARG_CLASS_LITERAL /
 * QUARTZ_REGISTRAR_BEAN). The receiver-name-resolution matrix per
 * PLAN-267 §5, derived from JLS 6.4.1/6.5 — every axis below is a
 * distinct precedence/scope cell, generated from the row so no cell
 * can be skipped.
 *
 * <p>RED stage: the behavior-identity axes (1 qualified, 2 canonical
 * import, 3 no-import, 4 non-canonical import, 4b same-package
 * other-CU, 5 on-demand import, 7 shadow family, 9 whitespace tail,
 * 10 receiver-tail lookalike) pass on the unchanged seam; the
 * ADMIT-direction fabrication probes (6 same-CU top-level namesake,
 * 8 the JLS 6.5 variable family: catch/lambda/for-each/resource)
 * FAIL at RED per the plan's probe discipline — the GREEN fold
 * extends the guard and they go red→green (a residual decision
 * instead flips the expectation, receipted).
 */
final class GeneratedQuartzRegistrarMatrixTest {

  @TempDir
  Path temp;

  private static final String JOB_CALLEE = "demo.MyJob#execute";
  private static final List<String> ADMIT_EVIDENCE_KINDS =
      List.of("job_entry_method", "registrar_call_site");

  @TestFactory
  Collection<DynamicTest> matrix() {
    var row = rows().stream()
        .filter(item -> item.mechanism() == Mechanism.TEXTUAL_RECEIVER
            && item.argument() == ArgumentShape.FIRST_ARG_CLASS_LITERAL
            && item.siteGate() == SiteGate.QUARTZ_REGISTRAR_BEAN)
        .findFirst()
        .orElseThrow();
    List<DynamicTest> tests = new ArrayList<>();
    tests.add(cell(row, "1-qualified-receiver-admit", () -> {
      Path root = root("qualified");
      write(root, "demo/Config.java", """
          package demo;
          import org.quartz.JobDetail;
          import org.springframework.context.annotation.Bean;
          import org.springframework.context.annotation.Configuration;
          @Configuration
          public class Config {
            @Bean
            public JobDetail myJobDetail() {
              return org.quartz.JobBuilder.newJob(MyJob.class).build();
            }
          }
          """);
      assertEntrypoint(quartzFacts(temp, root), JOB_CALLEE,
          SemanticCallFacts.Certainty.POSSIBLE, ADMIT_EVIDENCE_KINDS);
    }));
    tests.add(cell(row, "2-canonical-import-admit", () -> {
      Path root = root("canonical");
      write(root, "demo/Config.java", """
          package demo;
          import org.quartz.JobBuilder;
          import org.quartz.JobDetail;
          import org.springframework.context.annotation.Bean;
          import org.springframework.context.annotation.Configuration;
          @Configuration
          public class Config {
            @Bean
            public JobDetail myJobDetail() {
              return JobBuilder.newJob(MyJob.class).build();
            }
          }
          """);
      assertEntrypoint(quartzFacts(temp, root), JOB_CALLEE,
          SemanticCallFacts.Certainty.POSSIBLE, ADMIT_EVIDENCE_KINDS);
    }));
    tests.add(cell(row, "3-no-import-decline", () -> {
      Path root = root("no-import");
      write(root, "demo/Config.java", """
          package demo;
          import org.quartz.JobDetail;
          import org.springframework.context.annotation.Bean;
          import org.springframework.context.annotation.Configuration;
          @Configuration
          public class Config {
            @Bean
            public JobDetail myJobDetail() {
              return JobBuilder.newJob(MyJob.class).build();
            }
          }
          """);
      assertNoEntrypoint(quartzFacts(temp, root), JOB_CALLEE);
    }));
    tests.add(cell(row, "4-non-canonical-import-decline", () -> {
      Path root = root("non-canonical-import");
      write(root, "demo/JobBuilder.java", """
          package demo;
          public class JobBuilder {
            public static JobBuilder newJob(Class<?> type) { return new JobBuilder(); }
            public org.quartz.JobDetail build() { return null; }
          }
          """);
      write(root, "demo/Config.java", """
          package demo;
          import demo.JobBuilder;
          import org.quartz.JobDetail;
          import org.springframework.context.annotation.Bean;
          import org.springframework.context.annotation.Configuration;
          @Configuration
          public class Config {
            @Bean
            public JobDetail myJobDetail() {
              return JobBuilder.newJob(MyJob.class).build();
            }
          }
          """);
      assertNoEntrypoint(quartzFacts(temp, root), JOB_CALLEE);
    }));
    tests.add(cell(row, "4b-same-package-other-cu-decline", () -> {
      // JLS 6.4.1: a same-package type in another compilation unit ranks
      // above an on-demand import and below a single-type import — with NO
      // import at all the simple name binds demo.JobBuilder, never the
      // canonical receiver.
      Path root = root("same-package-cu");
      write(root, "demo/JobBuilder.java", """
          package demo;
          public class JobBuilder {
            public static JobBuilder newJob(Class<?> type) { return new JobBuilder(); }
            public org.quartz.JobDetail build() { return null; }
          }
          """);
      write(root, "demo/Config.java", """
          package demo;
          import org.quartz.JobDetail;
          import org.springframework.context.annotation.Bean;
          import org.springframework.context.annotation.Configuration;
          @Configuration
          public class Config {
            @Bean
            public JobDetail myJobDetail() {
              return JobBuilder.newJob(MyJob.class).build();
            }
          }
          """);
      assertNoEntrypoint(quartzFacts(temp, root), JOB_CALLEE);
    }));
    tests.add(cell(row, "5-on-demand-import-decline", () -> {
      Path root = root("on-demand");
      write(root, "demo/Config.java", """
          package demo;
          import org.quartz.*;
          import org.springframework.context.annotation.Bean;
          import org.springframework.context.annotation.Configuration;
          @Configuration
          public class Config {
            @Bean
            public JobDetail myJobDetail() {
              return JobBuilder.newJob(MyJob.class).build();
            }
          }
          """);
      assertNoEntrypoint(quartzFacts(temp, root), JOB_CALLEE);
    }));
    tests.add(cell(row, "6-same-cu-top-level-namesake-decline", () -> {
      // Axis 6 (PLAN-267 §5): a JLS 7.5.1 compile-time conflict —
      // the CU imports org.quartz.JobBuilder AND declares a top-level
      // JobBuilder. Uncompilable source; the GREEN fold's
      // sameFileTopLevelNamesake guard declines the simple arm (the
      // RED-stage probe receipt showed the pre-fold seam admitting).
      Path root = root("top-level-namesake");
      write(root, "demo/Config.java", """
          package demo;
          import org.quartz.JobBuilder;
          import org.quartz.JobDetail;
          import org.springframework.context.annotation.Bean;
          import org.springframework.context.annotation.Configuration;
          @Configuration
          public class Config {
            @Bean
            public JobDetail myJobDetail() {
              return JobBuilder.newJob(MyJob.class).build();
            }
          }
          class JobBuilder {
            public static JobBuilder newJob(Class<?> type) { return new JobBuilder(); }
            public org.quartz.JobDetail build() { return null; }
          }
          """);
      assertNoEntrypoint(quartzFacts(temp, root), JOB_CALLEE);
    }));
    tests.add(cell(row, "7a-member-namesake-decline", () -> {
      Path root = root("member-namesake");
      write(root, "demo/Config.java", """
          package demo;
          import org.quartz.JobBuilder;
          import org.quartz.JobDetail;
          import org.springframework.context.annotation.Bean;
          import org.springframework.context.annotation.Configuration;
          @Configuration
          public class Config {
            public static class JobBuilder {
              public static JobBuilder newJob(Class<?> type) { return new JobBuilder(); }
              public org.quartz.JobDetail build() { return null; }
            }
            @Bean
            public JobDetail myJobDetail() {
              return JobBuilder.newJob(MyJob.class).build();
            }
          }
          """);
      assertNoEntrypoint(quartzFacts(temp, root), JOB_CALLEE);
    }));
    tests.add(cell(row, "7b-local-namesake-decline", () -> {
      Path root = root("local-namesake");
      write(root, "demo/Config.java", """
          package demo;
          import org.quartz.JobBuilder;
          import org.quartz.JobDetail;
          import org.springframework.context.annotation.Bean;
          import org.springframework.context.annotation.Configuration;
          @Configuration
          public class Config {
            @Bean
            public JobDetail myJobDetail() {
              class JobBuilder {
                public JobBuilder newJob(Class<?> type) { return this; }
                public org.quartz.JobDetail build() { return null; }
              }
              return JobBuilder.newJob(MyJob.class).build();
            }
          }
          """);
      assertNoEntrypoint(quartzFacts(temp, root), JOB_CALLEE);
    }));
    tests.add(cell(row, "7c-inherited-namesake-decline", () -> {
      Path root = root("inherited-namesake");
      write(root, "demo/Base.java", """
          package demo;
          public class Base {
            public static class JobBuilder {
              public static JobBuilder newJob(Class<?> type) { return new JobBuilder(); }
              public org.quartz.JobDetail build() { return null; }
            }
          }
          """);
      write(root, "demo/Config.java", """
          package demo;
          import org.quartz.JobBuilder;
          import org.quartz.JobDetail;
          import org.springframework.context.annotation.Bean;
          import org.springframework.context.annotation.Configuration;
          @Configuration
          public class Config extends Base {
            @Bean
            public JobDetail myJobDetail() {
              return JobBuilder.newJob(MyJob.class).build();
            }
          }
          """);
      assertNoEntrypoint(quartzFacts(temp, root), JOB_CALLEE);
    }));
    tests.add(cell(row, "7d-local-variable-namesake-decline", () -> {
      Path root = root("variable-namesake");
      write(root, "demo/Config.java", """
          package demo;
          import org.quartz.JobBuilder;
          import org.quartz.JobDetail;
          import org.springframework.context.annotation.Bean;
          import org.springframework.context.annotation.Configuration;
          @Configuration
          public class Config {
            @Bean
            public JobDetail myJobDetail() {
              Object JobBuilder = null;
              if (JobBuilder == null) {
                return JobBuilder.newJob(MyJob.class).build();
              }
              return null;
            }
          }
          """);
      assertNoEntrypoint(quartzFacts(temp, root), JOB_CALLEE);
    }));
    tests.add(cell(row, "8a-catch-parameter-namesake-decline", () -> {
      // RED probe (§5 axis 8, the JLS 6.5 variable family): a catch
      // parameter named JobBuilder shadows the import inside the catch
      // block (JLS 6.3); hasVisibleValueNamed covers parameter/local/
      // field only, so the simple arm admits today — the cell asserts
      // the DECLINE the GREEN fold delivers.
      Path root = root("catch-param");
      write(root, "demo/Config.java", """
          package demo;
          import org.quartz.JobBuilder;
          import org.quartz.JobDetail;
          import org.springframework.context.annotation.Bean;
          import org.springframework.context.annotation.Configuration;
          @Configuration
          public class Config {
            @Bean
            public JobDetail myJobDetail() {
              try {
                return null;
              } catch (RuntimeException JobBuilder) {
                return JobBuilder.newJob(MyJob.class).build();
              }
            }
          }
          """);
      assertNoEntrypoint(quartzFacts(temp, root), JOB_CALLEE);
    }));
    tests.add(cell(row, "8b-lambda-parameter-namesake-decline", () -> {
      Path root = root("lambda-param");
      write(root, "demo/Config.java", """
          package demo;
          import java.util.function.Function;
          import org.quartz.JobBuilder;
          import org.quartz.JobDetail;
          import org.springframework.context.annotation.Bean;
          import org.springframework.context.annotation.Configuration;
          @Configuration
          public class Config {
            @Bean
            public JobDetail myJobDetail() {
              Function<RuntimeException, JobDetail> f =
                  (JobBuilder) -> JobBuilder.newJob(MyJob.class).build();
              return f.apply(null);
            }
          }
          """);
      assertNoEntrypoint(quartzFacts(temp, root), JOB_CALLEE);
    }));
    tests.add(cell(row, "8c-for-each-variable-namesake-decline", () -> {
      Path root = root("for-each");
      write(root, "demo/Config.java", """
          package demo;
          import java.util.List;
          import org.quartz.JobBuilder;
          import org.quartz.JobDetail;
          import org.springframework.context.annotation.Bean;
          import org.springframework.context.annotation.Configuration;
          @Configuration
          public class Config {
            @Bean
            public JobDetail myJobDetail() {
              for (Object JobBuilder : List.of()) {
                return JobBuilder.newJob(MyJob.class).build();
              }
              return null;
            }
          }
          """);
      assertNoEntrypoint(quartzFacts(temp, root), JOB_CALLEE);
    }));
    tests.add(cell(row, "8d-resource-variable-namesake-decline", () -> {
      Path root = root("resource");
      write(root, "demo/Config.java", """
          package demo;
          import java.io.ObjectInputStream;
          import org.quartz.JobBuilder;
          import org.quartz.JobDetail;
          import org.springframework.context.annotation.Bean;
          import org.springframework.context.annotation.Configuration;
          @Configuration
          public class Config {
            @Bean
            public JobDetail myJobDetail() {
              try (ObjectInputStream JobBuilder = null) {
                return JobBuilder.newJob(MyJob.class).build();
              } catch (Exception e) {
                return null;
              }
            }
          }
          """);
      assertNoEntrypoint(quartzFacts(temp, root), JOB_CALLEE);
    }));
    tests.add(cell(row, "9-whitespace-qualified-tail-decline", () -> {
      Path root = root("whitespace-tail");
      write(root, "demo/Config.java", """
          package demo;
          import org.quartz.JobBuilder;
          import org.quartz.JobDetail;
          import org.springframework.context.annotation.Bean;
          import org.springframework.context.annotation.Configuration;
          @Configuration
          public class Config {
            @Bean
            public JobDetail myJobDetail() {
              return demo . JobBuilder . newJob(MyJob.class).build();
            }
          }
          """);
      assertNoEntrypoint(quartzFacts(temp, root), JOB_CALLEE);
    }));
    tests.add(cell(row, "10-receiver-tail-lookalike-decline", () -> {
      Path root = root("tail-lookalike");
      write(root, "demo/MyJobBuilder.java", """
          package demo;
          public class MyJobBuilder {
            public static MyJobBuilder newJob(Class<?> type) { return new MyJobBuilder(); }
            public org.quartz.JobDetail build() { return null; }
          }
          """);
      write(root, "demo/Config.java", """
          package demo;
          import org.quartz.JobDetail;
          import org.springframework.context.annotation.Bean;
          import org.springframework.context.annotation.Configuration;
          @Configuration
          public class Config {
            @Bean
            public JobDetail myJobDetail() {
              return MyJobBuilder.newJob(MyJob.class).build();
            }
          }
          """);
      assertNoEntrypoint(quartzFacts(temp, root), JOB_CALLEE);
    }));
    return tests;
  }

  private Path root(String axis) throws IOException {
    Path root = temp.resolve(axis).resolve("src/main/java");
    quartzStubs(root);
    quartzJob(root);
    return root;
  }

  private static DynamicTest cell(
      com.projectlightpath.analysis.java.RegistrationCallSiteMatrixSupport.RowSpec row,
      String axis, ThrowingCell body) {
    return DynamicTest.dynamicTest(
        row.receiverFqn() + "/" + row.method() + "/" + axis,
        () -> body.run());
  }

  @FunctionalInterface
  private interface ThrowingCell {
    void run() throws Exception;
  }
}
