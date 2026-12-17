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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
      // CR5-5 (CodeRabbit round 5, plan-review-corrected premise): the
      // return type resolves through the EXPLICIT JobDetail import (the
      // on-demand fallback resolving the scanned stub was the
      // probed pre-edit behavior too), so the WILDCARD-RECEIVER
      // decline is the sole load-bearing gate — a behavior-neutral
      // clarity edit; the finding was a non-defect.
      Path root = root("on-demand");
      write(root, "demo/Config.java", """
          package demo;
          import org.quartz.JobDetail;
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
      // Axis 8b (the whole-body superset decline, follow-up #277): a
      // lambda parameter named JobBuilder anywhere in THIS method's body
      // declines the whole-body simple arm — a deliberate SUPERSET of
      // the JLS 6.3 lambda-body scope (the local-class guard precedent).
      // The 13-lambda-out-of-scope control pins the per-method boundary.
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
      // CR-m1 (CodeRabbit round 1): the canonical import is PRESENT so the
      // simple-receiver boundary check actually runs — the pre-fix fixture
      // had no import, so the cell passed via the missing-import decline
      // and the identifier-boundary check was never exercised.
      Path root = root("tail-lookalike");
      write(root, "demo/MyJobBuilder.java", """
          package demo;
          public class MyJobBuilder {
            public static MyJobBuilder newJob(Class<?> type) { return new MyJobBuilder(); }
            public org.quartz.JobDetail build() { return null; }
          }
          """);
      // CR2-6 (CodeRabbit round 2): the STATIC spelling with the file
      // named πJobBuilder.java — `new πJobBuilder().newJob(...)` put ()
      // between the name and .newJob so the receiver pattern could not
      // match even without the boundary check; the static form forces
      // the (?<![\p{javaJavaIdentifierPart}.]) left guard to reject π.
      write(root, "demo/πJobBuilder.java", """
          package demo;
          public class πJobBuilder {
            public static org.quartz.JobDetail newJob(Class<?> type) { return null; }
          }
          """);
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
              return MyJobBuilder.newJob(MyJob.class).build();
            }
            @Bean
            public JobDetail piJobDetail() {
              return πJobBuilder.newJob(MyJob.class);
            }
          }
          """);
      assertNoEntrypoint(quartzFacts(temp, root), JOB_CALLEE);
    }));
    tests.add(cell(row, "11-method-parameter-namesake-decline", () -> {
      // CR-m2 (CodeRabbit round 1): the scope boundary, not only namesake
      // presence — a method parameter named JobBuilder shadows the import
      // for the whole method body (JLS 6.3/6.5) and the composite scope
      // walk sees it (the hasVisibleValueNamed parameter coverage).
      Path root = root("method-param");
      write(root, "demo/Config.java", """
          package demo;
          import org.quartz.JobBuilder;
          import org.quartz.JobDetail;
          import org.springframework.context.annotation.Bean;
          import org.springframework.context.annotation.Configuration;
          @Configuration
          public class Config {
            @Bean
            public JobDetail myJobDetail(org.quartz.JobBuilder JobBuilder) {
              return JobBuilder.newJob(MyJob.class).build();
            }
          }
          """);
      assertNoEntrypoint(quartzFacts(temp, root), JOB_CALLEE);
    }));
    tests.add(cell(row, "12-field-namesake-decline", () -> {
      // CR-m2: a field named JobBuilder is in scope throughout the type
      // body (JLS 6.3) and seen by the composite scope walk.
      Path root = root("field-namesake");
      write(root, "demo/Config.java", """
          package demo;
          import org.quartz.JobBuilder;
          import org.quartz.JobDetail;
          import org.springframework.context.annotation.Bean;
          import org.springframework.context.annotation.Configuration;
          @Configuration
          public class Config {
            private Object JobBuilder = null;
            @Bean
            public JobDetail myJobDetail() {
              if (JobBuilder != null) { return null; }
              return JobBuilder.newJob(MyJob.class).build();
            }
          }
          """);
      assertNoEntrypoint(quartzFacts(temp, root), JOB_CALLEE);
    }));
    tests.add(cell(row, "13-lambda-namesake-out-of-scope-control", () -> {
      // CR-m2 + CR2-5(a) (CodeRabbit round 2): the OUT-OF-SCOPE control —
      // a lambda parameter named JobBuilder in a DIFFERENT method does
      // not decline this method's registrar (the guard is whole-BODY,
      // per-method). The registrar call uses the SIMPLE receiver (the
      // canonical import is present) — the pre-fix cell used the
      // QUALIFIED form, which bypasses the simple-arm lambda guard and
      // proved nothing about the per-method boundary.
      Path root = root("lambda-out-of-scope");
      write(root, "demo/Config.java", """
          package demo;
          import java.util.function.Function;
          import org.quartz.JobBuilder;
          import org.quartz.JobDetail;
          import org.springframework.context.annotation.Bean;
          import org.springframework.context.annotation.Configuration;
          @Configuration
          public class Config {
            private void unrelated() {
              Function<RuntimeException, Object> f = (JobBuilder) -> null;
            }
            @Bean
            public JobDetail myJobDetail() {
              return JobBuilder.newJob(MyJob.class).build();
            }
          }
          """);
      assertEntrypoint(quartzFacts(temp, root), JOB_CALLEE,
          SemanticCallFacts.Certainty.POSSIBLE, ADMIT_EVIDENCE_KINDS);
    }));
    tests.add(cell(row, "8b2-nested-argument-lambda-namesake-decline", () -> {
      // The fold implementation review's MAJOR-1 probe: a lambda whose
      // parameter shadows the receiver INSIDE a call argument — the
      // first scan revision anchored at the outer paren and missed the
      // lambda's own list. The whole-body superset must still decline.
      Path root = root("nested-arg-lambda");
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
              Function<Object, JobDetail> f = register((JobBuilder) -> null);
              return JobBuilder.newJob(MyJob.class).build();
            }
            private static <T, R> Function<T, R> register(Function<T, R> f) { return f; }
          }
          """);
      assertNoEntrypoint(quartzFacts(temp, root), JOB_CALLEE);
    }));
    tests.add(cell(row, "8e-overlong-ordinary-call-does-not-decline", () -> {
      // The fold implementation review's MAJOR-2 probe (the CodeRabbit
      // 5000-arg shape): an ordinary call whose argument list exceeds
      // the token window must NOT decline the simple arm — only a
      // genuine )-> shape may hit the fail-closed cap.
      StringBuilder args = new StringBuilder();
      for (int index = 0; index < 5000; index++) {
        if (index > 0) {
          args.append(", ");
        }
        args.append("a").append(index);
      }
      write(root("overlong-ordinary"), "demo/Config.java", """
          package demo;
          import org.quartz.JobBuilder;
          import org.quartz.JobDetail;
          import org.springframework.context.annotation.Bean;
          import org.springframework.context.annotation.Configuration;
          @Configuration
          public class Config {
            @SuppressWarnings("unused")
            private void sink(Object... args) { }
            @Bean
            public JobDetail myJobDetail() {
              sink(%s);
              return JobBuilder.newJob(MyJob.class).build();
            }
          }
          """.formatted(args));
      assertEntrypoint(quartzFacts(temp, root("overlong-ordinary")), JOB_CALLEE,
          SemanticCallFacts.Certainty.POSSIBLE, ADMIT_EVIDENCE_KINDS);
    }));
    tests.add(cell(row, "8f-switch-arrow-record-token-does-not-decline", () -> {
      // The strict-token probe (PLAN §10.1): a record-deconstruction
      // arrow's token is `JobBuilder b`, NOT `JobBuilder` — the switch
      // arrow shape must not trigger the lambda-parameter decline.
      // NOTE (fold impl review round 2): record patterns are Java-21
      // syntax but the analyzer runs javaRelease(17) — the cell relies
      // on the textual lane's error tolerance by design (an ADMIT
      // assertion, so a fail-closed regression fails the cell); a
      // future release bump may make the fixture compilable, which
      // must not be confused with a behavior change.
      // CR5-6 (CodeRabbit round 5): the switch now sits INSIDE the
      // registrar @Bean body — the pre-fold placement in unannotated
      // dispatch was outside the guard's scanned span (the pins-nothing
      // defect: a misclassification would still have passed the cell).
      Path root = root("switch-arrow");
      write(root, "demo/Config.java", """
          package demo;
          import org.quartz.JobBuilder;
          import org.quartz.JobDetail;
          import org.springframework.context.annotation.Bean;
          import org.springframework.context.annotation.Configuration;
          @Configuration
          public class Config {
            record Box(Object value) { }
            @Bean
            public JobDetail myJobDetail(Object box) {
              Object ignored = switch (box) {
                case Box(JobBuilder b) -> b;
                default -> null;
              };
              return JobBuilder.newJob(MyJob.class).build();
            }
          }
          """);
      assertEntrypoint(quartzFacts(temp, root), JOB_CALLEE,
          SemanticCallFacts.Certainty.POSSIBLE, ADMIT_EVIDENCE_KINDS);
    }));
    tests.add(cell(row, "8g-switch-and-lambda-namesake-both-decline", () -> {
      // CR5-6 arm 2 (the pairwise cell): the SAME switch-in-registrar
      // shape PLUS a GENUINE parenthesized lambda namesake in the same
      // scanned body — the lambda decline must fire; the switch must
      // not un-decline it. Passes at RED (cell 8b's mechanism).
      Path root = root("switch-plus-lambda");
      write(root, "demo/Config.java", """
          package demo;
          import java.util.function.Function;
          import org.quartz.JobBuilder;
          import org.quartz.JobDetail;
          import org.springframework.context.annotation.Bean;
          import org.springframework.context.annotation.Configuration;
          @Configuration
          public class Config {
            record Box(Object value) { }
            @Bean
            public JobDetail myJobDetail(Object box) {
              Function<RuntimeException, JobDetail> f =
                  (JobBuilder) -> JobBuilder.newJob(MyJob.class).build();
              Object ignored = switch (box) {
                case Box(JobBuilder b) -> b;
                default -> null;
              };
              return f.apply(null);
            }
          }
          """);
      assertNoEntrypoint(quartzFacts(temp, root), JOB_CALLEE);
    }));
    tests.add(cell(row, "8h-bare-lambda-namesake-decline", () -> {
      // CR5-3 (CodeRabbit round 5, PLAN §13): the BARE single-parameter
      // lambda `JobBuilder -> ...` — the pre-fold helper started only
      // at '(', so the shadowing lambda was invisible and the simple
      // arm fabricated a registration the source never makes. The cell
      // asserts the DECLINE the GREEN fold delivers (RED probe).
      Path root = root("bare-lambda");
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
                  JobBuilder -> JobBuilder.newJob(MyJob.class).build();
              return f.apply(null);
            }
          }
          """);
      assertNoEntrypoint(quartzFacts(temp, root), JOB_CALLEE);
    }));
    tests.add(cell(row, "8i-switch-constant-label-admits", () -> {
      // CR5-4 (PLAN §13): a Java-17-legal enum-constant switch label
      // `case JobBuilder ->` in the registrar body must NOT trigger the
      // lambda decline — the GREEN backward-run exclusion stops at the
      // `case` keyword. Passes at RED (today's helper never sees the
      // arrow); pins that the bare-identifier recognition does not
      // regress it.
      Path root = root("switch-constant-label");
      write(root, "demo/Config.java", """
          package demo;
          import org.quartz.JobBuilder;
          import org.quartz.JobDetail;
          import org.springframework.context.annotation.Bean;
          import org.springframework.context.annotation.Configuration;
          @Configuration
          public class Config {
            enum Mode { JobBuilder, Other }
            @Bean
            public JobDetail myJobDetail() {
              Mode mode = Mode.Other;
              int ignored = switch (mode) {
                case JobBuilder -> 1;
                default -> 0;
              };
              return JobBuilder.newJob(MyJob.class).build();
            }
          }
          """);
      assertEntrypoint(quartzFacts(temp, root), JOB_CALLEE,
          SemanticCallFacts.Certainty.POSSIBLE, ADMIT_EVIDENCE_KINDS);
    }));
    tests.add(cell(row, "8j-switch-multi-label-admits", () -> {
      // CR5-4: the multi-label `case Other, JobBuilder ->` — the comma
      // joins the backward run; the `case` keyword still terminates it.
      // Passes at RED (pin).
      Path root = root("switch-multi-label");
      write(root, "demo/Config.java", """
          package demo;
          import org.quartz.JobBuilder;
          import org.quartz.JobDetail;
          import org.springframework.context.annotation.Bean;
          import org.springframework.context.annotation.Configuration;
          @Configuration
          public class Config {
            enum Mode { JobBuilder, Other }
            @Bean
            public JobDetail myJobDetail() {
              Mode mode = Mode.Other;
              int ignored = switch (mode) {
                case Other, JobBuilder -> 1;
                default -> 0;
              };
              return JobBuilder.newJob(MyJob.class).build();
            }
          }
          """);
      assertEntrypoint(quartzFacts(temp, root), JOB_CALLEE,
          SemanticCallFacts.Certainty.POSSIBLE, ADMIT_EVIDENCE_KINDS);
    }));
    tests.add(cell(row, "8k-switch-parenthesized-label-admits", () -> {
      // CR5-4: the parenthesized label `case (JobBuilder) ->` — the
      // pre-fold helper matched the strict token inside the parens and
      // false-declined the whole body (the finding's exact shape).
      // Java-21+ syntax at javaRelease(17): the 8f error-tolerance
      // discipline applies (an ADMIT assertion). RED probe.
      Path root = root("switch-paren-label");
      write(root, "demo/Config.java", """
          package demo;
          import org.quartz.JobBuilder;
          import org.quartz.JobDetail;
          import org.springframework.context.annotation.Bean;
          import org.springframework.context.annotation.Configuration;
          @Configuration
          public class Config {
            @Bean
            public JobDetail myJobDetail(Object box) {
              Object ignored = switch (box) {
                case (JobBuilder) -> box;
                default -> null;
              };
              return JobBuilder.newJob(MyJob.class).build();
            }
          }
          """);
      assertEntrypoint(quartzFacts(temp, root), JOB_CALLEE,
          SemanticCallFacts.Certainty.POSSIBLE, ADMIT_EVIDENCE_KINDS);
    }));
    tests.add(cell(row, "8l-switch-qualified-constant-labels-admit", () -> {
      // CR5-4 (plan-review round-1 MAJOR): the qualified-constant label
      // `case Const.JobBuilder ->` (Java-21+ syntax, 8f tolerance) — the
      // backward run admits DOTS so the label is excluded, and the
      // whitespace-tolerant spelling `case Const . JobBuilder ->` too.
      // Passes at RED (pin).
      Path root = root("switch-qualified-label");
      write(root, "demo/Config.java", """
          package demo;
          import org.quartz.JobBuilder;
          import org.quartz.JobDetail;
          import org.springframework.context.annotation.Bean;
          import org.springframework.context.annotation.Configuration;
          @Configuration
          public class Config {
            enum Const { JobBuilder }
            @Bean
            public JobDetail myJobDetail() {
              Object ignored = switch (1) {
                case Const.JobBuilder -> box1();
                case Const . JobBuilder -> box1();
                default -> null;
              };
              return JobBuilder.newJob(MyJob.class).build();
            }
            Object box1() { return null; }
          }
          """);
      assertEntrypoint(quartzFacts(temp, root), JOB_CALLEE,
          SemanticCallFacts.Certainty.POSSIBLE, ADMIT_EVIDENCE_KINDS);
    }));
    tests.add(cell(row, "8m-bare-lambda-in-case-body-declines", () -> {
      // CR5-4 (the lambda x switch-body pairwise cell): a REAL bare
      // shadowing lambda inside a braced case body must still DECLINE —
      // today's helper misses the bare form (RED probe); the GREEN
      // recognition must not let the enclosing `case` swallow it.
      Path root = root("case-body-bare-lambda");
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
            public JobDetail myJobDetail(int mode) {
              Function<RuntimeException, JobDetail> f = null;
              int ignored = switch (mode) {
                case 1 -> {
                  f = JobBuilder -> JobBuilder.newJob(MyJob.class).build();
                  yield 1;
                }
                default -> 0;
              };
              if (f != null) {
                return f.apply(null);
              }
              return JobBuilder.newJob(MyJob.class).build();
            }
          }
          """);
      assertNoEntrypoint(quartzFacts(temp, root), JOB_CALLEE);
    }));
    tests.add(cell(row, "8n-stop-set-unbraced-case-body-lambda-declines", () -> {
      // CR5-4 (plan-review round-2 MAJOR, STOP-SET cell 1): a bare
      // shadowing lambda as an UNBRACED case body — the backward run
      // stops at the switch arrow, so the candidate is NOT swallowed
      // into the label. Uncompilable shape (a lambda has no target type
      // there): 8f error-tolerance, a DECLINE assertion. RED probe.
      Path root = root("stop-set-unbraced");
      write(root, "demo/Config.java", """
          package demo;
          import org.quartz.JobBuilder;
          import org.quartz.JobDetail;
          import org.springframework.context.annotation.Bean;
          import org.springframework.context.annotation.Configuration;
          @Configuration
          public class Config {
            @Bean
            public JobDetail myJobDetail(int mode) {
              Object ignored = switch (mode) {
                case 1 -> JobBuilder -> JobBuilder.newJob(MyJob.class);
                default -> null;
              };
              return JobBuilder.newJob(MyJob.class).build();
            }
          }
          """);
      assertNoEntrypoint(quartzFacts(temp, root), JOB_CALLEE);
    }));
    tests.add(cell(row, "8o-stop-set-case-body-invocation-lambda-declines", () -> {
      // CR5-4 (STOP-SET cell 2): a parenthesized shadowing lambda inside
      // a case-body invocation — the paren candidate's backward run
      // stops at the invocation's '(' (never reaching `case`), so the
      // existing paren-path decline fires. Passes at RED (pin).
      Path root = root("stop-set-invocation");
      write(root, "demo/Config.java", """
          package demo;
          import java.util.function.Function;
          import org.quartz.JobBuilder;
          import org.quartz.JobDetail;
          import org.springframework.context.annotation.Bean;
          import org.springframework.context.annotation.Configuration;
          @Configuration
          public class Config {
            @SuppressWarnings("unused")
            private Object sink(Function<RuntimeException, JobDetail> f) { return null; }
            @Bean
            public JobDetail myJobDetail(int mode) {
              int ignored = switch (mode) {
                case 1 -> sink((JobBuilder) -> JobBuilder.newJob(MyJob.class).build());
                default -> 0;
              };
              return JobBuilder.newJob(MyJob.class).build();
            }
          }
          """);
      assertNoEntrypoint(quartzFacts(temp, root), JOB_CALLEE);
    }));
    tests.add(cell(row, "13b-out-of-scope-variable-controls-admit", () -> {
      // CR2-5(b) (CodeRabbit round 2) + the impl-review round-1 fold:
      // the paired OUT-OF-SCOPE controls — a local, a catch parameter,
      // a for-each variable, and a resource named JobBuilder, each in
      // its OWN method (the suffix workaround of the first draft
      // (JobBuilder2/3/4) made three of the four arms unmatchable by
      // ANY token-strict guard — vacuous; separate methods allow the
      // real name). The registrar method is untouched: the composite
      // scope walk is scope-aware and the guards per-method.
      Path root = root("out-of-scope-variables");
      write(root, "demo/Config.java", """
          package demo;
          import java.io.ObjectInputStream;
          import java.util.List;
          import org.quartz.JobBuilder;
          import org.quartz.JobDetail;
          import org.springframework.context.annotation.Bean;
          import org.springframework.context.annotation.Configuration;
          @Configuration
          public class Config {
            @SuppressWarnings("unused")
            private void localInAnotherMethod() {
              Object JobBuilder = null;
            }
            @SuppressWarnings("unused")
            private void catchInAnotherMethod() {
              try {
                Object stream = null;
              } catch (RuntimeException JobBuilder) {
              }
            }
            @SuppressWarnings("unused")
            private void forEachInAnotherMethod() {
              for (Object JobBuilder : List.of()) { }
            }
            @SuppressWarnings("unused")
            private void resourceInAnotherMethod() throws Exception {
              try (ObjectInputStream JobBuilder = null) { }
            }
            @Bean
            public JobDetail myJobDetail() {
              return JobBuilder.newJob(MyJob.class).build();
            }
          }
          """);
      assertEntrypoint(quartzFacts(temp, root), JOB_CALLEE,
          SemanticCallFacts.Certainty.POSSIBLE, ADMIT_EVIDENCE_KINDS);
    }));
    tests.add(cell(row, "8b3-trailing-lambda-long-call-admits", () -> {
      // CR2-2 (CodeRabbit round 2): a long ordinary call with a TRAILING
      // LAMBDA ARGUMENT — the pre-fix scan paired the call's open with
      // the lambda's close and the >4096 span cap declined a legitimate
      // registration. The matching-close fix admits.
      StringBuilder args = new StringBuilder();
      for (int index = 0; index < 1000; index++) {
        if (index > 0) {
          args.append(", ");
        }
        args.append("null");
      }
      Path root = root("trailing-lambda");
      write(root, "demo/Config.java", """
          package demo;
          import java.util.function.Function;
          import org.quartz.JobBuilder;
          import org.quartz.JobDetail;
          import org.springframework.context.annotation.Bean;
          import org.springframework.context.annotation.Configuration;
          @Configuration
          public class Config {
            @SuppressWarnings("unused")
            private Object sink(Object[] args, Function<Object, Object> last) { return null; }
            @Bean
            public JobDetail myJobDetail() {
              sink(new Object[] {%s}, (x) -> x);
              return JobBuilder.newJob(MyJob.class).build();
            }
          }
          """.formatted(args));
      assertEntrypoint(quartzFacts(temp, root), JOB_CALLEE,
          SemanticCallFacts.Certainty.POSSIBLE, ADMIT_EVIDENCE_KINDS);
    }));
    tests.add(cell(row, "15-in-method-out-of-scope-variable-controls-admit", () -> {
      // CR3-2 (CodeRabbit round 3, PLAN §12.1): the IN-METHOD
      // out-of-scope controls — local, catch, for-each, and resource
      // named JobBuilder, each declared in the REGISTRAR method but
      // OUT OF SCOPE at the call (JLS 6.3: a local declared after
      // the call, a catch/for-each/resource in a sibling block).
      // The composite walk is POSITIONAL and block-scope-aware
      // (simpleLocalDeclaration's region cap + declarationIsActive's
      // block checks) — all four ADMIT. The LAMBDA guard alone is
      // the whole-method superset (the 8b pin + the #277 residual);
      // FIELDS have no in-method out-of-scope shape by design.
      Path root = root("in-method-out-of-scope");
      write(root, "demo/Config.java", """
          package demo;
          import java.io.ObjectInputStream;
          import java.util.List;
          import org.quartz.JobBuilder;
          import org.quartz.JobDetail;
          import org.springframework.context.annotation.Bean;
          import org.springframework.context.annotation.Configuration;
          @Configuration
          public class Config {
            @Bean
            public JobDetail myJobDetail() {
              JobDetail first = JobBuilder.newJob(MyJob.class).build();
              try {
                ObjectInputStream stream = null;
              } catch (RuntimeException JobBuilder) {
              }
              for (Object JobBuilder : List.of()) { }
              try (ObjectInputStream JobBuilder = null) { } catch (Exception e) { }
              Object JobBuilder = null;
              return first;
            }
          }
          """);
      assertEntrypoint(quartzFacts(temp, root), JOB_CALLEE,
          SemanticCallFacts.Certainty.POSSIBLE, ADMIT_EVIDENCE_KINDS);
    }));
    tests.add(cell(row, "14-unbalanced-paren-declines-fail-closed", () -> {
      // §11.1 (the impl-review round-1 fold): an UNBALANCED open (no
      // close at all) DECLINES fail-closed — a direct unit cell of the
      // shared helper (an e2e fixture cannot carry the uncompilable
      // shape). The Quarkus.run sibling shares the helper, so the
      // change is pinned at the helper level for both callers.
      assertTrue(RegistrationCallSiteTextualScanning
              .lambdaParameterNamesake("(unclosed JobBuilder", "JobBuilder"),
          "an unbalanced paren run declines fail-closed (the §10.2 rule)");
      assertFalse(RegistrationCallSiteTextualScanning
              .lambdaParameterNamesake("(ordinary) call;", "JobBuilder"),
          "an ordinary closed run does not decline on its own");
      assertTrue(RegistrationCallSiteTextualScanning
              .lambdaParameterNamesake("(a, JobBuilder) -> x", "JobBuilder"),
          "the in-scope lambda parameter still matches");
      // CR5-3/CR5-4 (PLAN §13): the shared helper's full arrow-label
      // matrix at unit level — the bare-identifier recognition, the
      // switch-label backward-run exclusion, and the STOP-SET rule.
      // DECLINES (the shadow is real):
      assertTrue(RegistrationCallSiteTextualScanning
              .lambdaParameterNamesake("f = JobBuilder -> JobBuilder.newJob(x);", "JobBuilder"),
          "the bare single-parameter lambda declines (CR5-3)");
      assertTrue(RegistrationCallSiteTextualScanning
              .lambdaParameterNamesake("f = JobBuilder -> x;", "JobBuilder"),
          "the bare lambda body need not use the parameter");
      assertTrue(RegistrationCallSiteTextualScanning
              .lambdaParameterNamesake(
                  "int y = switch (m) { case 1 -> { f = JobBuilder -> x; } default -> 0; };",
                  "JobBuilder"),
          "a bare lambda inside a braced case body declines (the pairwise cell)");
      assertTrue(RegistrationCallSiteTextualScanning
              .lambdaParameterNamesake(
                  "int y = switch (m) { case 1 -> sink((JobBuilder) -> x); default -> 0; };",
                  "JobBuilder"),
          "a paren lambda inside a case-body invocation declines (STOP-SET cell 2)");
      assertTrue(RegistrationCallSiteTextualScanning
              .lambdaParameterNamesake(
                  "int y = switch (m) { case 1 -> JobBuilder -> x; default -> 0; };",
                  "JobBuilder"),
          "an unbraced-case-body bare lambda declines (STOP-SET cell 1)");
      assertTrue(RegistrationCallSiteTextualScanning
              .lambdaParameterNamesake("foo(x, JobBuilder -> x);", "JobBuilder"),
          "a bare lambda in an argument list declines");
      // ADMITS (switch labels, never lambdas):
      assertFalse(RegistrationCallSiteTextualScanning
              .lambdaParameterNamesake(
                  "int y = switch (m) { case JobBuilder -> 1; default -> 0; };"
                      + " JobBuilder.newJob(x);",
                  "JobBuilder"),
          "an unqualified constant label admits (17-legal)");
      assertFalse(RegistrationCallSiteTextualScanning
              .lambdaParameterNamesake(
                  "int y = switch (m) { case Other, JobBuilder -> 1; default -> 0; };"
                      + " JobBuilder.newJob(x);",
                  "JobBuilder"),
          "a multi-label admits");
      assertFalse(RegistrationCallSiteTextualScanning
              .lambdaParameterNamesake(
                  "int y = switch (m) { case Const.JobBuilder -> 1; default -> 0; };"
                      + " JobBuilder.newJob(x);",
                  "JobBuilder"),
          "a qualified-constant label admits (the dot-extended run)");
      assertFalse(RegistrationCallSiteTextualScanning
              .lambdaParameterNamesake(
                  "int y = switch (m) { case Const . JobBuilder -> 1; default -> 0; };"
                      + " JobBuilder.newJob(x);",
                  "JobBuilder"),
          "a whitespace-dotted qualified label admits");
      assertFalse(RegistrationCallSiteTextualScanning
              .lambdaParameterNamesake(
                  "int y = switch (m) { case (JobBuilder) -> 1; default -> 0; };"
                      + " JobBuilder.newJob(x);",
                  "JobBuilder"),
          "a parenthesized label admits (CR5-4's finding shape)");
      assertFalse(RegistrationCallSiteTextualScanning
              .lambdaParameterNamesake(
                  "int y = switch (m) { case Box(JobBuilder b) -> 1; default -> 0; };"
                      + " JobBuilder.newJob(x);",
                  "JobBuilder"),
          "a record-deconstruction label admits (the strict token inequality)");
      assertFalse(RegistrationCallSiteTextualScanning
              .lambdaParameterNamesake(
                  "int y = switch (m) { default -> 0; }; JobBuilder.newJob(x);",
                  "JobBuilder"),
          "the default label admits");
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
