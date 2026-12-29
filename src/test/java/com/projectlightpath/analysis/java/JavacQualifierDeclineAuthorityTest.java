package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.Isolated;

/**
 * Issue #197 slice 1: the qualifier seam's correlation DECLINE is
 * authoritative. When {@link JavacFrameworkQualifierFamilies} declines a
 * site (an ASCII-named index mirror no textual occurrence can denote),
 * the callers must not erase the decline with a textual re-guess — the
 * site fails closed with {@code qualifier_mirror_unattributed} abstention
 * evidence, and the certainty ladder caps at UNRESOLVED (an empty
 * requested-qualifier list alone would RELAX Spring matching).
 *
 * <p>The decline trigger is a JLS 3.3 unicode-escape-spelled annotation
 * name: javac decodes the escape and mirrors {@code Foo}; the textual
 * capture stops at the backslash and reads {@code Fo}, so the pairing
 * rules cannot denote the mirror. The pre-flip behavior re-guessed
 * textually from the same blind capture and emitted the WRONG canonical
 * family {@code Fo} — the frozen record's wrong-canonical-value defect
 * class (AN cells, {@code $}/non-ASCII name family). The reachable sites
 * (probe-measured, PLAN-197 §10): the bean class-level block and the
 * constructor-parameter site with a BARE escape-spelled annotation
 * (argument parentheses would truncate the unparen-aware parameter
 * slice); the field and method discovery layers are escape-blind, so
 * their call-site flips are protective-only. The flag-off arm keeps the
 * textual answer for the ESCAPE-SPELLED-NAME shapes (the opt-out golden
 * stays non-vacuous), while the escape-declined qualified canonical and
 * truncated-lookalike classes are voiced on every uncorrelated SPRING
 * lane — the QUARKUS parameter lane keeps the recorded unguarded
 * null-file mint for the ESCAPE-conjunct class (guarded=false, the
 * conjunct cannot arm); the guard-independent capture declines voice
 * on every lane, aligned (per-parameter) or misaligned (site level).
 * The fallback cells below pin each arm.
 *
 * <p>Same-thread and {@link Isolated isolated}: the class writes the
 * {@code flpath.java.symbolindex} flag, which production scan code reads.
 */
@Isolated
@Execution(ExecutionMode.SAME_THREAD)
class JavacQualifierDeclineAuthorityTest {
  /** Opt-out flag: defaults ON since #66; "false" pins the textual path. */
  private static final String FLAG = "flpath.java.symbolindex";

  @TempDir Path temp;

  @AfterEach
  void clearFlag() {
    System.clearProperty(FLAG);
  }

  // ------------------------------------------------------------------
  // Requested side: constructor-parameter site (the reachable injection
  // site; the decline aggregates onto the enclosing point, review
  // round 1 finding 1).
  // ------------------------------------------------------------------

  @Tag("sootup")
  @Test
  void parameterSiteDeclineIsFailClosedWithAbstentionEvidence()
      throws IOException {
    AnalysisContext context = springContext("escape-param", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "demo/Greeter.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component public class Greeter { }
            """,
        // The escape spelling is DOUBLED (\\u006f) so the fixture file
        // receives the raw backslash-u sequence; javac decodes it, the
        // textual capture does not. BARE annotation: argument
        // parentheses would truncate the unparen-aware parameter slice
        // and lose the site (PLAN-197 §10 probe 2).
        "demo/EscapedParam.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class EscapedParam {
              @Autowired public EscapedParam(@Fo\\u006f Greeter greeter) { }
            }
            """,
        "demo/Foo.java", """
            package demo;
            public @interface Foo { String value() default ""; }
            """));
    System.setProperty(FLAG, "true");
    SourceMetadataScanner scanner = new SourceMetadataScanner(context);
    SourceMetadataScannerState.InjectionPoint on = scanner
        .injectionPoints(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(point -> point.ownerType().equals("demo.EscapedParam"))
        .findFirst().orElseThrow();
    // The decline is authoritative: no textual re-guess, so the wrong
    // truncated family "Fo" never enters the production answer.
    assertFalse(on.parameters().get(0).qualifiers().contains("Fo"),
        "the parameter-site decline must not be re-guessed textually: "
            + on.parameters());
    assertTrue(on.qualifierAbstention().present(),
        "the parameter-site decline carries evidence on the point: " + on);
    assertEquals("qualifier_mirror_unattributed",
        on.qualifierAbstention().code());
    // Issue #209 rider: the aggregated identity carries the declined
    // parameter index ([0] — the single declined parameter).
    assertEquals("demo.EscapedParam#EscapedParam(1)[0]",
        on.qualifierAbstention().member());
    // End to end: the fact is UNRESOLVED with the abstention attribute —
    // never a wrong DEFINITE built on the blind textual family (an empty
    // requested set alone would relax Spring matching).
    SemanticCallFacts.Fact fact = injectionFact(context, "demo.EscapedParam");
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, fact.certainty(),
        fact.toString());
    assertEquals("qualifier_mirror_unattributed",
        attribute(fact, "javacQualifierAbstention"), fact.evidence().toString());
    assertEquals("demo.EscapedParam#EscapedParam(1)[0]",
        attribute(fact, "javacQualifierAbstentionMember"),
        fact.evidence().toString());
  }

  @Test
  void parameterSiteDeclineFlagOffKeepsTheTextualGolden() throws IOException {
    AnalysisContext context = springContext("escape-param-off", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "demo/Greeter.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component public class Greeter { }
            """,
        "demo/EscapedParamOff.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class EscapedParamOff {
              @Autowired public EscapedParamOff(@Fo\\u006f Greeter greeter) { }
            }
            """,
        "demo/Foo.java", """
            package demo;
            public @interface Foo { String value() default ""; }
            """));
    System.setProperty(FLAG, "false"); // opt-out golden (#66)
    SourceMetadataScannerState.InjectionPoint off = new SourceMetadataScanner(
        context).injectionPoints(AnalysisContext.Framework.SPRING_BOOT)
        .stream()
        .filter(point -> point.ownerType().equals("demo.EscapedParamOff"))
        .findFirst().orElseThrow();
    // Flag-off: the textual path answers from the truncated capture —
    // the (wrong) family "Fo" survives as the documented golden; no
    // javac abstention is constructed with the flag off.
    assertTrue(off.parameters().get(0).qualifiers().contains("Fo"),
        "the flag-off golden keeps the textual family: "
            + off.parameters());
    assertFalse(off.qualifierAbstention().present(),
        "flag-off constructs no abstention evidence: " + off);
  }

  // ------------------------------------------------------------------
  // Candidate side: bean class-level site
  // ------------------------------------------------------------------

  @Tag("sootup")
  @Test
  void beanSiteDeclineIsFailClosedWithAbstentionEvidence() throws IOException {
    AnalysisContext context = springContext("escape-bean", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "demo/EscapedBean.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component @Fo\\u006f("x") public class EscapedBean { }
            """,
        // The consumer makes the candidate-side decline observable at
        // the fact level: its injection fact's candidate evidence
        // carries the abstention under its own keys.
        "demo/Consumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class Consumer {
              @Autowired public Consumer(EscapedBean bean) { }
            }
            """,
        "demo/Foo.java", """
            package demo;
            public @interface Foo { String value() default ""; }
            """));
    System.setProperty(FLAG, "true");
    SourceMetadataScannerState.BeanCandidate on = new SourceMetadataScanner(
        context).beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(bean -> bean.candidateId().equals("demo.EscapedBean"))
        .findFirst().orElseThrow();
    assertFalse(on.qualifiers().contains("Fo"),
        "the bean-side decline must not be re-guessed textually: "
            + on.qualifiers());
    assertTrue(on.qualifierAbstention().present(),
        "the bean-side decline carries evidence: " + on);
    assertEquals("qualifier_mirror_unattributed",
        on.qualifierAbstention().code());
    assertEquals("qualifier_mirror_unattributed",
        attribute(injectionFact(context, "demo.Consumer"),
            "javacQualifierAbstention"),
        "the candidate evidence carries the decline under its own key");
  }

  @Test
  void beanSiteDeclineFlagOffKeepsTheTextualGolden() throws IOException {
    AnalysisContext context = springContext("escape-bean-off", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "demo/EscapedBeanOff.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component @Fo\\u006f("x") public class EscapedBeanOff { }
            """,
        "demo/Foo.java", """
            package demo;
            public @interface Foo { String value() default ""; }
            """));
    System.setProperty(FLAG, "false"); // opt-out golden (#66)
    SourceMetadataScannerState.BeanCandidate off = new SourceMetadataScanner(
        context).beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(bean -> bean.candidateId().equals("demo.EscapedBeanOff"))
        .findFirst().orElseThrow();
    assertTrue(off.qualifiers().contains("Fo"),
        "the flag-off golden keeps the textual family: " + off.qualifiers());
    assertFalse(off.qualifierAbstention().present(),
        "flag-off constructs no abstention evidence: " + off);
  }

  // ------------------------------------------------------------------
  // No-decline control: the flip changes nothing where javac does not
  // decline (byte-identical authority answers).
  // ------------------------------------------------------------------

  @Tag("sootup")
  @Test
  void plainQualifierSiteIsUnchangedFlagOn() throws IOException {
    AnalysisContext context = springContext("plain-control", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "org/springframework/beans/factory/annotation/Qualifier.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Qualifier { String value() default \"\"; }",
        "demo/Plain.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            import org.springframework.beans.factory.annotation.Qualifier;
            @Component public class Plain {
              @Autowired public Plain(@Qualifier("c") String value) { }
            }
            """));
    System.setProperty(FLAG, "true");
    SourceMetadataScanner scanner = new SourceMetadataScanner(context);
    SourceMetadataScannerState.InjectionPoint on = scanner
        .injectionPoints(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(point -> point.ownerType().equals("demo.Plain"))
        .findFirst().orElseThrow();
    assertEquals(List.of("Qualifier:c"), on.parameters().get(0).qualifiers(),
        "the no-decline control is unchanged: " + on.parameters());
    assertFalse(on.qualifierAbstention().present(),
        "no decline, no evidence: " + on);
    assertNull(attribute(injectionFact(context, "demo.Plain"),
        "javacQualifierAbstention"));
  }

  // ------------------------------------------------------------------
  // Round-2 review finding 1: the candidate-side decline must not
  // fabricate a DEFINITE at an unqualified QUARKUS injection point
  // (the empty-request arm filters candidates by explicit qualifiers,
  // so emptying a declined candidate's list newly admits it).
  // ------------------------------------------------------------------

  @Tag("sootup")
  @Test
  void quarkusCandidateDeclineCannotFabricateDefinite() throws IOException {
    AnalysisContext context = context(
        "escape-quarkus", AnalysisContext.Framework.QUARKUS, Map.of(
            "jakarta/enterprise/context/ApplicationScoped.java",
            "package jakarta.enterprise.context;"
                + " public @interface ApplicationScoped {}",
            "jakarta/inject/Inject.java",
            "package jakarta.inject; public @interface Inject {}",
            "demo/EscapedBean.java", """
                package demo;
                import jakarta.enterprise.context.ApplicationScoped;
                @ApplicationScoped @Fo\\u006f("x") public class EscapedBean { }
                """,
            "demo/Consumer.java", """
                package demo;
                import jakarta.enterprise.context.ApplicationScoped;
                import jakarta.inject.Inject;
                @ApplicationScoped public class Consumer {
                  @Inject public Consumer(EscapedBean bean) { }
                }
                """,
            "demo/Foo.java", """
                package demo;
                public @interface Foo { String value() default ""; }
                """),
        List.of(new AnalysisContext.BindingCandidateMetadata(
            "escapedBean", "demo.EscapedBean", List.of(), List.of(), "bean",
            "demo.EscapedBean", null, null, List.of(), List.of(),
            true, false, false, null, null)));
    System.setProperty(FLAG, "true");
    SemanticCallFacts.Fact fact = injectionFact(context, "demo.Consumer");
    // The declined candidate stays VISIBLE (eligibility unchanged) but
    // the certainty ladder must abstain: a bean whose true qualifier
    // set is unknown-but-nonempty is not provably eligible for an
    // unqualified CDI injection point — no fabricated DEFINITE.
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, fact.certainty(),
        fact.toString());
    assertEquals("qualifier_mirror_unattributed",
        attribute(fact, "javacQualifierAbstention"),
        "the declined candidate's evidence rides the fact: "
            + fact.evidence());
  }

  // ------------------------------------------------------------------
  // CodeRabbit PR-review finding CR-1 (MAJOR): a declined competitor
  // removed by the requested-qualifier filter must still prevent an
  // unopposed DEFINITE — its true qualifier set is unknown and might
  // have matched the request.
  // ------------------------------------------------------------------

  @Tag("sootup")
  @Test
  void hiddenDeclinedCompetitorPreventsDefinite() throws IOException {
    AnalysisContext context = context(
        "hidden-declined", AnalysisContext.Framework.SPRING_BOOT, Map.of(
            "org/springframework/stereotype/Component.java",
            "package org.springframework.stereotype; public @interface Component {}",
            "org/springframework/beans/factory/annotation/Autowired.java",
            "package org.springframework.beans.factory.annotation;"
                + " public @interface Autowired {}",
            "org/springframework/beans/factory/annotation/Qualifier.java",
            "package org.springframework.beans.factory.annotation;"
                + " public @interface Qualifier { String value() default \"\"; }",
            "demo/Greeter.java", """
                package demo;
                public interface Greeter { }
                """,
            "demo/CleanBean.java", """
                package demo;
                import org.springframework.stereotype.Component;
                import org.springframework.beans.factory.annotation.Qualifier;
                @Component @Qualifier("c") public class CleanBean implements Greeter { }
                """,
            // The declined competitor: same contract, class-level
            // escape-spelled annotation — its true qualifier set is
            // unknown (the mirror says Foo, the value is lost to the
            // blind textual capture).
            "demo/ShadowedBean.java", """
                package demo;
                import org.springframework.stereotype.Component;
                @Component @Fo\\u006f("x") public class ShadowedBean implements Greeter { }
                """,
            "demo/Consumer.java", """
                package demo;
                import org.springframework.stereotype.Component;
                import org.springframework.beans.factory.annotation.Autowired;
                import org.springframework.beans.factory.annotation.Qualifier;
                @Component public class Consumer {
                  @Autowired public Consumer(@Qualifier("c") Greeter greeter) { }
                }
                """,
            "demo/Foo.java", """
                package demo;
                public @interface Foo { String value() default ""; }
                """),
        List.of(new AnalysisContext.BindingCandidateMetadata(
            "cleanBean", "demo.CleanBean", List.of(), List.of(), "bean",
            "demo.CleanBean", null, null, List.of(), List.of(),
            true, false, false, null, null)));
    System.setProperty(FLAG, "true");
    SemanticCallFacts.Fact fact = injectionFact(context, "demo.Consumer");
    // The clean bean stays the matched callee, but the hidden declined
    // competitor's unknown qualifier set means uniqueness is unproven:
    // never DEFINITE — POSSIBLE, the matched candidate's own answer is
    // clean, only the competitor's eligibility is unknown.
    assertTrue(fact.callee().contains("CleanBean"), fact.toString());
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty(),
        "a competitor rejected after its qualifiers became unknown must "
            + "still prevent a DEFINITE result: " + fact);
    // The certainty drop is explainable, not silent: the site evidence
    // carries the hidden-competitor flag and the limitation names the
    // unknown qualifier set (implementation review round, finding 2).
    assertEquals("true",
        attribute(fact, "javacCompetitorQualifierDeclined"),
        fact.evidence().toString());
    assertTrue(fact.limitation().contains("qualifier set is unknown"),
        fact.limitation());
  }

  @Tag("sootup")
  @Test
  void noMatchWithDeclinedCandidateReportsUnknownQualifiers() throws IOException {
    // CodeRabbit follow-up round 2: when the ONLY same-type candidate
    // is declined and filtered out, the no-match fact must report the
    // unknown qualifier set (and carry the site flag) instead of
    // silently masking a potential competitor.
    AnalysisContext context = springContext("declined-only", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "org/springframework/beans/factory/annotation/Qualifier.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Qualifier { String value() default \"\"; }",
        "demo/Greeter.java", """
            package demo;
            public interface Greeter { }
            """,
        "demo/OnlyShadow.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component @Fo\\u006f("x") public class OnlyShadow implements Greeter { }
            """,
        "demo/Consumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            import org.springframework.beans.factory.annotation.Qualifier;
            @Component public class Consumer {
              @Autowired public Consumer(@Qualifier("z") Greeter greeter) { }
            }
            """,
        "demo/Foo.java", """
            package demo;
            public @interface Foo { String value() default ""; }
            """));
    System.setProperty(FLAG, "true");
    SemanticCallFacts.Fact fact = injectionFact(context, "demo.Consumer");
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, fact.certainty(),
        fact.toString());
    assertEquals("true",
        attribute(fact, "javacCompetitorQualifierDeclined"),
        "the declined sole candidate stays visible on the no-match fact: "
            + fact.evidence());
    assertTrue(fact.limitation().contains("qualifier set is unknown"),
        fact.limitation());
  }

  // ------------------------------------------------------------------
  // CR-R11 (5064147775): an escape-declined QUALIFIED bean-name
  // qualifier must record the decline through the existing
  // qualifier_mirror_unattributed channel, never a successful empty
  // that defaults the name. The index is OFF (the bot's trigger): a
  // paired usable mirror answers authoritatively and no decline may
  // fire (the mirror-present rule) — the defect is confined to the
  // textual-fallback arm. The value-bearing stereotype rides the same
  // bean-name branch (TL16:314-316).
  // ------------------------------------------------------------------

  @Test
  void escapeDeclinedQualifiedBeanNameAbstainsNeverDefaults()
      throws IOException {
    AnalysisContext context = springContext("escape-qualified-named", Map.of(
        // The stubs are INERT under FLAG=false (no mirror is built);
        // the deliberate-non-stub convention applies to the FLAG=true
        // cells — here they only keep the fixtures self-contained.
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/stereotype/Service.java",
        "package org.springframework.stereotype;"
            + " public @interface Service { String value() default \"\"; }",
        "jakarta/inject/Named.java",
        "package jakarta.inject; public @interface Named { String value() default \"\"; }",
        "demo/NamedBean.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component
            @jakarta.inject.Named("special")
            public class NamedBean {
              int \\u0061ux = 1;
            }
            """,
        "demo/ServiceBean.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component
            @org.springframework.stereotype.Service("svc")
            public class ServiceBean {
              int \\u0061ux = 1;
            }
            """,
        "demo/Consumer.java", """
            package demo;
            import org.springframework.beans.factory.annotation.Autowired;
            public class Consumer {
              @Autowired public Consumer(NamedBean named, ServiceBean service) { }
            }
            """));
    System.setProperty(FLAG, "false");
    SourceMetadataScanner scanner = new SourceMetadataScanner(context);
    SourceMetadataScannerState.BeanCandidate named = scanner
        .beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(bean -> bean.candidateId().equals("demo.NamedBean"))
        .findFirst().orElseThrow();
    assertTrue(named.qualifierAbstention().present(),
        "the escape-dropped qualified Named must decline the site, "
            + "never a successful empty: " + named);
    assertEquals("qualifier_mirror_unattributed",
        named.qualifierAbstention().code());
    SourceMetadataScannerState.BeanCandidate service = scanner
        .beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(bean -> bean.candidateId().equals("demo.ServiceBean"))
        .findFirst().orElseThrow();
    assertTrue(service.qualifierAbstention().present(),
        "the value-bearing stereotype shape takes the same bean-name "
            + "branch and must decline identically: " + service);
    assertEquals("qualifier_mirror_unattributed",
        service.qualifierAbstention().code());
    // No end-to-end rider: the injection facts need the metadata
    // channel this class's helpers do not carry (the 4-arg context
    // takes BindingCandidateMetadata rows) — the certainty cap is
    // pinned at the model layer (BoundedFrameworkModel's abstention
    // caps), and the abstention assertions above are the cell's
    // discriminating core. The vacuous for-loop the area review
    // flagged is REMOVED, not guarded.
  }

  @Test
  void escapeDeclinedQualifiedProducerNameAbstainsNeverDefaults()
      throws IOException {
    AnalysisContext context = springContext("escape-qualified-producer", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/context/annotation/Bean.java",
        "package org.springframework.context.annotation;"
            + " public @interface Bean {}",
        "jakarta/inject/Named.java",
        "package jakarta.inject; public @interface Named { String value() default \"\"; }",
        "demo/Greeter.java", """
            package demo;
            public class Greeter { }
            """,
        "demo/Config.java", """
            package demo;
            import org.springframework.context.annotation.Bean;
            public class Config {
              int \\u0061ux = 1;
              @Bean
              @jakarta.inject.Named("special")
              public Greeter specialGreeter() { return new Greeter(); }
            }
            """,
        "demo/Consumer.java", """
            package demo;
            import org.springframework.beans.factory.annotation.Autowired;
            public class Consumer {
              @Autowired public Consumer(Greeter greeter) { }
            }
            """));
    System.setProperty(FLAG, "false");
    SourceMetadataScannerState.BeanCandidate producer = new SourceMetadataScanner(
        context).beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(bean -> bean.producerMethod() != null
            && bean.producerMethod().equals("specialGreeter"))
        .findFirst().orElseThrow();
    assertTrue(producer.qualifierAbstention().present(),
        "the producer-method block declines identically (the census "
            + "covers all three qualifierOutcome sites): " + producer);
    assertEquals("qualifier_mirror_unattributed",
        producer.qualifierAbstention().code());
  }

  // ------------------------------------------------------------------
  // CR-R11 sibling pin: the UNGUARDED arms (Quarkus, injection) keep
  // the null-file tier-2 mint — the qualified canonical name SURVIVES
  // there (the standing null-file fail-open, TL16:398-414). The pin
  // must stay GREEN through the guarded-only conjunct.
  // ------------------------------------------------------------------

  @Test
  void quarkusArmKeepsTheQualifiedNamedMintOnEscapeFiles()
      throws IOException {
    AnalysisContext context = context("escape-qualified-named-quarkus",
        AnalysisContext.Framework.QUARKUS, Map.of(
            "jakarta/inject/Named.java",
            "package jakarta.inject; public @interface Named { String value() default \"\"; }",
            "jakarta/enterprise/context/ApplicationScoped.java",
            "package jakarta.enterprise.context;"
                + " public @interface ApplicationScoped {}",
            "demo/NamedBean.java", """
                package demo;
                import jakarta.enterprise.context.ApplicationScoped;
                @ApplicationScoped
                @jakarta.inject.Named("special")
                public class NamedBean {
                  int \\u0061ux = 1;
                }
                """), List.of());
    System.setProperty(FLAG, "false");
    SourceMetadataScannerState.BeanCandidate bean = new SourceMetadataScanner(
        context).beanCandidates(AnalysisContext.Framework.QUARKUS).stream()
        .filter(candidate -> candidate.candidateId().equals("demo.NamedBean"))
        .findFirst().orElseThrow();
    assertTrue(bean.qualifiers().contains("Named:special"),
        "the unguarded arm mints the qualified name even on escape "
            + "files (the receipted null-file fail-open): " + bean);
    assertFalse(bean.qualifierAbstention().present(),
        "no decline fires on the unguarded arm: " + bean);
  }

  // ------------------------------------------------------------------
  // The qualifier seam's mirror-present rule (probe-confirmed by the
  // area-review fixture probe, now pinned): the mirror pairs by full
  // canonical name and answers BEFORE the escape-decline fallback -
  // a stubbed mirror attributes the qualified spelling, no
  // abstention.
  // ------------------------------------------------------------------

  @Test
  void escapeDeclinedQualifierMirrorAnswerAttributesNeverAbstains()
      throws IOException {
    AnalysisContext context = context("escape-qualified-qualifier-mirrored",
        AnalysisContext.Framework.SPRING_BOOT, Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "org/springframework/beans/factory/annotation/Qualifier.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Qualifier { String value() default \"\"; }",
        "jakarta/inject/Named.java",
        "package jakarta.inject; public @interface Named { String value() default \"\"; }",
        "demo/QualBean.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component
            @org.springframework.beans.factory.annotation.Qualifier("q")
            public class QualBean {
              int \\u0061ux = 1;
            }
            """,
        "demo/NamedMirrored.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component
            @jakarta.inject.Named("special")
            public class NamedMirrored {
              int \\u0061ux = 1;
            }
            """,
        "demo/Consumer.java", """
            package demo;
            import org.springframework.beans.factory.annotation.Autowired;
            public class Consumer {
              @Autowired public Consumer(QualBean qual, NamedMirrored named) { }
            }
            """),
        List.of());
    System.setProperty(FLAG, "true");
    SourceMetadataScanner scanner = new SourceMetadataScanner(context);
    SourceMetadataScannerState.BeanCandidate qual = scanner
        .beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(bean -> bean.candidateId().equals("demo.QualBean"))
        .findFirst().orElseThrow();
    assertTrue(qual.qualifiers().stream().anyMatch(q -> q.contains(":q")),
        "the mirror-answered qualifier attributes: " + qual);
    assertFalse(qual.qualifierAbstention().present(),
        "no abstention beside an authoritative mirror answer: " + qual);
    SourceMetadataScannerState.BeanCandidate named = scanner
        .beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(bean -> bean.candidateId().equals("demo.NamedMirrored"))
        .findFirst().orElseThrow();
    assertTrue(named.qualifiers().stream().anyMatch(q -> q.contains("special")),
        "the bean-name arm's mirror-present rule holds identically: "
            + named);
    assertFalse(named.qualifierAbstention().present(),
        "no abstention beside an authoritative mirror answer: " + named);
  }

  // ------------------------------------------------------------------
  // CR-R11 sibling pin: the PARAMETER textual path
  // (qualifierNames -> parameters) shared the defective guard with NO
  // abstention channel (TL19:195-198 returns List<Parameter>) — the
  // uncorrelated exits route through the correlated lane's JFQF
  // consult, so the drop is VOICED (fail-closed families +
  // qualifier_mirror_unattributed evidence) instead of silent.
  // ------------------------------------------------------------------

  @Test
  void parameterPathPinsTheSilentQualifiedDrop()
      throws IOException {
    AnalysisContext context = springContext("escape-qualified-param", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "jakarta/inject/Named.java",
        "package jakarta.inject; public @interface Named { String value() default \"\"; }",
        "demo/Greeter.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component public class Greeter { }
            """,
        "demo/NamedConsumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class NamedConsumer {
              int \\u0061ux = 1;
              @Autowired public NamedConsumer(
                  @jakarta.inject.Named("special") Greeter greeter) { }
            }
            """));
    System.setProperty(FLAG, "false");
    SourceMetadataScannerState.InjectionPoint point = new SourceMetadataScanner(
        context).injectionPoints(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(p -> p.ownerType().equals("demo.NamedConsumer"))
        .findFirst().orElseThrow();
    // Fail-closed families: the qualified canonical Named never re-guesses
    // textually — the escape-dropped spelling mints no family (the
    // pre-fix silent drop, now the JFQF decline's designed answer).
    assertFalse(point.parameters().get(0).qualifiers()
            .stream().anyMatch(q -> q.startsWith("Named")),
        "the parameter path's qualified drop mints no family: "
            + point.parameters());
    // The drop is VOICED: the uncorrelated exit's synthesized-mirror
    // consult declines with the correlated lane's own aggregated
    // evidence (member identity owner#member(arity)[index]).
    assertTrue(point.qualifierAbstention().present(),
        "the parameter-site decline carries evidence on the point: " + point);
    assertEquals("qualifier_mirror_unattributed",
        point.qualifierAbstention().code());
    assertEquals("demo.NamedConsumer#NamedConsumer(1)[0]",
        point.qualifierAbstention().member());
    // The escape-free counterfactual twin: the identical parameter
    // MINTS the qualified Named family (no escape -> no drop) — the
    // drop above is the escape decline's alone, never a widened
    // escape-free regression.
    AnalysisContext control = springContext("escape-qualified-param-control", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "jakarta/inject/Named.java",
        "package jakarta.inject; public @interface Named { String value() default \"\"; }",
        "demo/Greeter.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component public class Greeter { }
            """,
        "demo/NamedConsumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class NamedConsumer {
              @Autowired public NamedConsumer(
                  @jakarta.inject.Named("special") Greeter greeter) { }
            }
            """));
    System.setProperty(FLAG, "false");
    SourceMetadataScannerState.InjectionPoint controlPoint =
        new SourceMetadataScanner(control)
            .injectionPoints(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(p -> p.ownerType().equals("demo.NamedConsumer"))
        .findFirst().orElseThrow();
    assertTrue(controlPoint.parameters().get(0).qualifiers()
            .stream().anyMatch(q -> q.startsWith("Named")),
        "the escape-free twin mints the qualified Named family: "
            + controlPoint.parameters());
  }

  // ------------------------------------------------------------------
  // The fallback-lane cells: the decline matrix (the fact-level cap,
  // the mixed-supply whole-parameter verdict, the argument-less
  // qualified canonical, the method arm, the flag-on member-ambiguous
  // habitat, the truncated-capture lookalike) and its controls — the
  // control cells pin pre-fix behavior and ride the fix atomically
  // per the TDD rule.
  // ------------------------------------------------------------------

  @Tag("sootup")
  @Test
  void parameterPathDeclineCapsTheFallbackLaneFact() throws IOException {
    AnalysisContext context = springContext("escape-qualified-param-fact", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "jakarta/inject/Named.java",
        "package jakarta.inject; public @interface Named { String value() default \"\"; }",
        "demo/Greeter.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component public class Greeter { }
            """,
        "demo/NamedConsumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class NamedConsumer {
              int \\u0061ux = 1;
              @Autowired public NamedConsumer(
                  @jakarta.inject.Named("special") Greeter greeter) { }
            }
            """));
    System.setProperty(FLAG, "false");
    // End to end: the pre-fix empty-relaxation fact (POSSIBLE, matched
    // on the emptied request) caps at UNRESOLVED with the abstention
    // attribute — the dropped qualifier never binds silently.
    SemanticCallFacts.Fact fact = injectionFact(context, "demo.NamedConsumer");
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, fact.certainty(),
        fact.toString());
    assertEquals("qualifier_mirror_unattributed",
        attribute(fact, "javacQualifierAbstention"), fact.evidence().toString());
    assertEquals("demo.NamedConsumer#NamedConsumer(1)[0]",
        attribute(fact, "javacQualifierAbstentionMember"),
        fact.evidence().toString());
    // The escape-free twin's fact carries no qualifier abstention (its
    // UNRESOLVED comes from the unmatched Named:special request, a
    // different mechanism).
    AnalysisContext control = springContext("escape-qualified-param-fact-ctl", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "jakarta/inject/Named.java",
        "package jakarta.inject; public @interface Named { String value() default \"\"; }",
        "demo/Greeter.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component public class Greeter { }
            """,
        "demo/NamedConsumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class NamedConsumer {
              @Autowired public NamedConsumer(
                  @jakarta.inject.Named("special") Greeter greeter) { }
            }
            """));
    SemanticCallFacts.Fact controlFact = injectionFact(control, "demo.NamedConsumer");
    // The comment's claimed mechanism, verified positively: the twin's
    // fact is UNRESOLVED through the UNMATCHED-request arm (the
    // unresolved-bean placeholder callee), never through the qualifier
    // abstention.
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED,
        controlFact.certainty(), controlFact.toString());
    assertTrue(controlFact.callee().endsWith("#<unresolved-bean>"),
        "the twin's UNRESOLVED comes from the unmatched request: "
            + controlFact.callee());
    assertNull(attribute(controlFact, "javacQualifierAbstention"),
        "the escape-free twin carries no qualifier abstention: "
            + controlFact.evidence());
  }

  @Test
  void mixedSupplyParameterDeclinesTheWholeParameter() throws IOException {
    AnalysisContext context = springContext("escape-mixed-supply-param", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "org/springframework/beans/factory/annotation/Qualifier.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Qualifier { String value() default \"\"; }",
        "jakarta/inject/Named.java",
        "package jakarta.inject; public @interface Named { String value() default \"\"; }",
        "demo/Greeter.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component public class Greeter { }
            """,
        "demo/MixedConsumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            import org.springframework.beans.factory.annotation.Qualifier;
            @Component public class MixedConsumer {
              int \\u0061ux = 1;
              @Autowired public MixedConsumer(
                  @jakarta.inject.Named("special") @Qualifier("q") Greeter one,
                  @Qualifier("other") Greeter two) { }
            }
            """));
    System.setProperty(FLAG, "false");
    SourceMetadataScannerState.InjectionPoint point = new SourceMetadataScanner(
        context).injectionPoints(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(p -> p.ownerType().equals("demo.MixedConsumer"))
        .findFirst().orElseThrow();
    // One verdict per RAW (the JFQF block contract): the declined
    // qualified canonical occurrence empties the WHOLE parameter — a
    // surviving simple family beside it must not mask the drop.
    assertTrue(point.qualifierAbstention().present(),
        "the mixed-supply decline carries evidence: " + point);
    assertEquals("qualifier_mirror_unattributed",
        point.qualifierAbstention().code());
    assertEquals("demo.MixedConsumer#MixedConsumer(2)[0]",
        point.qualifierAbstention().member());
    assertTrue(point.parameters().get(0).qualifiers().isEmpty(),
        "the whole parameter declines: " + point.parameters());
    assertEquals(List.of("Qualifier:other"),
        point.parameters().get(1).qualifiers(),
        "the clean neighbor parameter keeps its consult families: "
            + point.parameters());
    // The counterfactual twin (the finding of record's own rule): the
    // same mixed-supply shape on a CLEAN file — the qualified canonical
    // ADMITS beside the simple qualifier; no decline, no abstention. An
    // implementation that unconditionally empties a parameter carrying
    // a qualified canonical fails this twin. KEEPER (pre-change passing).
    AnalysisContext twinContext = springContext("mixed-supply-param-clean", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "org/springframework/beans/factory/annotation/Qualifier.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Qualifier { String value() default \"\"; }",
        "jakarta/inject/Named.java",
        "package jakarta.inject; public @interface Named { String value() default \"\"; }",
        "demo/Greeter.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component public class Greeter { }
            """,
        "demo/MixedConsumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            import org.springframework.beans.factory.annotation.Qualifier;
            @Component public class MixedConsumer {
              @Autowired public MixedConsumer(
                  @jakarta.inject.Named("special") @Qualifier("q") Greeter one,
                  @Qualifier("other") Greeter two) { }
            }
            """));
    System.setProperty(FLAG, "false");
    SourceMetadataScannerState.InjectionPoint twinPoint =
        new SourceMetadataScanner(twinContext)
            .injectionPoints(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(p -> p.ownerType().equals("demo.MixedConsumer"))
        .findFirst().orElseThrow();
    assertTrue(twinPoint.parameters().get(0).qualifiers()
            .stream().anyMatch(q -> q.equals("Named:special")),
        "the clean twin mints the qualified canonical: "
            + twinPoint.parameters());
    assertTrue(twinPoint.parameters().get(0).qualifiers()
            .stream().anyMatch(q -> q.equals("Qualifier:q")),
        "the clean twin keeps the simple qualifier beside it: "
            + twinPoint.parameters());
    assertFalse(twinPoint.qualifierAbstention().present(),
        "the clean twin attaches no abstention: " + twinPoint);
  }

  @Test
  void argumentLessQualifiedCanonicalDeclines() throws IOException {
    // The ARGUMENT-LESS qualified canonical (bare @jakarta.inject.Named):
    // its ADMITTING answer is non-empty ("Named:", the null-file
    // consult's simple-key arm) — the class the JFQF conjunct requires;
    // distinct from the javadoc's "value-less" admitting-empty class
    // (JFQF:210-214).
    AnalysisContext context = springContext("escape-bare-qualified-param", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "jakarta/inject/Named.java",
        "package jakarta.inject; public @interface Named { String value() default \"\"; }",
        "demo/Greeter.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component public class Greeter { }
            """,
        "demo/BareConsumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class BareConsumer {
              int \\u0061ux = 1;
              @Autowired public BareConsumer(
                  @jakarta.inject.Named Greeter greeter) { }
            }
            """));
    System.setProperty(FLAG, "false");
    SourceMetadataScannerState.InjectionPoint point = new SourceMetadataScanner(
        context).injectionPoints(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(p -> p.ownerType().equals("demo.BareConsumer"))
        .findFirst().orElseThrow();
    assertTrue(point.qualifierAbstention().present(),
        "the argument-less qualified canonical declines: " + point);
    assertEquals("qualifier_mirror_unattributed",
        point.qualifierAbstention().code());
    assertEquals("demo.BareConsumer#BareConsumer(1)[0]",
        point.qualifierAbstention().member());
    assertTrue(point.parameters().get(0).qualifiers().isEmpty(),
        "the declined parameter mints no family: " + point.parameters());
    // The counterfactual twin: the same argument-less qualified
    // canonical on a CLEAN file mints the empty-valued family — the
    // decline is the escape's alone. KEEPER.
    AnalysisContext twinContext = springContext("bare-qualified-param-clean", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "jakarta/inject/Named.java",
        "package jakarta.inject; public @interface Named { String value() default \"\"; }",
        "demo/Greeter.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component public class Greeter { }
            """,
        "demo/BareConsumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class BareConsumer {
              @Autowired public BareConsumer(
                  @jakarta.inject.Named Greeter greeter) { }
            }
            """));
    System.setProperty(FLAG, "false");
    SourceMetadataScannerState.InjectionPoint twinPoint =
        new SourceMetadataScanner(twinContext)
            .injectionPoints(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(p -> p.ownerType().equals("demo.BareConsumer"))
        .findFirst().orElseThrow();
    assertTrue(twinPoint.parameters().get(0).qualifiers().contains("Named:"),
        "the clean twin mints the empty-valued family: "
            + twinPoint.parameters());
    assertFalse(twinPoint.qualifierAbstention().present(),
        "the clean twin attaches no abstention: " + twinPoint);
  }

  @Test
  void foreignQualifiedParameterKeepsTheLookalikeSuppression() throws IOException {
    // KEEPER (pre-fix passing): the FOREIGN qualified spelling empties
    // through the guarded Spring-bean check (the lookalike guard), not
    // the escape conjunct — no abstention; the decline is reserved for
    // canonical spellings whose escape-free answer is non-empty.
    AnalysisContext context = springContext("escape-foreign-qualified-param", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "jakarta/inject/Named.java",
        "package jakarta.inject; public @interface Named { String value() default \"\"; }",
        // The foreign package is DECLARED so the fixture is legal Java
        // (the positive-control discipline): `missing.Named` resolves,
        // and the suppression under test is the LOOKALIKE guard's — a
        // resolved but non-canonical spelling.
        "missing/Named.java",
        "package missing; public @interface Named { String value() default \"\"; }",
        "demo/Greeter.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component public class Greeter { }
            """,
        "demo/ForeignConsumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class ForeignConsumer {
              int \\u0061ux = 1;
              @Autowired public ForeignConsumer(
                  @missing.Named("a") Greeter greeter) { }
            }
            """));
    System.setProperty(FLAG, "false");
    SourceMetadataScannerState.InjectionPoint point = new SourceMetadataScanner(
        context).injectionPoints(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(p -> p.ownerType().equals("demo.ForeignConsumer"))
        .findFirst().orElseThrow();
    assertTrue(point.parameters().get(0).qualifiers().isEmpty(),
        "the foreign qualified spelling keeps the lookalike suppression: "
            + point.parameters());
    assertFalse(point.qualifierAbstention().present(),
        "no abstention for the foreign spelling: " + point);
  }

  @Test
  void flagOnMirrorRepairKeepsTheQualifiedFamilyWithoutAbstention() throws IOException {
    // KEEPER (pre-fix passing): with the flag ON the index correlates
    // and repairs — the synthesis never runs beside an authoritative
    // mirror answer.
    AnalysisContext context = springContext("escape-qualified-param-on", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "jakarta/inject/Named.java",
        "package jakarta.inject; public @interface Named { String value() default \"\"; }",
        "demo/Greeter.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component public class Greeter { }
            """,
        "demo/NamedConsumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class NamedConsumer {
              int \\u0061ux = 1;
              @Autowired public NamedConsumer(
                  @jakarta.inject.Named("special") Greeter greeter) { }
            }
            """));
    System.setProperty(FLAG, "true");
    SourceMetadataScannerState.InjectionPoint point = new SourceMetadataScanner(
        context).injectionPoints(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(p -> p.ownerType().equals("demo.NamedConsumer"))
        .findFirst().orElseThrow();
    assertTrue(point.parameters().get(0).qualifiers()
            .stream().anyMatch(q -> q.equals("Named:special")),
        "the flag-on mirror repair keeps the family: " + point.parameters());
    assertFalse(point.qualifierAbstention().present(),
        "no abstention beside the authoritative mirror answer: " + point);
  }

  @Test
  void misalignedParameterTextVoicesTheDegradationLane() throws IOException {
    // The misalignment boundary's DEGRADATION-LANE pin (amended from the
    // silent-drop cell): the trailing
    // annotation-only raw is a parse-shape NEGATIVE control (illegal
    // Java — the illegal blank-parse family's P2 exemplar), so the
    // javac build fails and the scan completes through the degradation
    // lane on BOTH flags. The site voice fires there: the escape
    // conjunct is file-based (unicodeEscapePresent(null, file) needs
    // no index) and the fixture carries the body escape beside the
    // qualified-canonical raw. The textual families stand (the guarded
    // consult empties the canonical on the escape file) and the fact
    // caps — never a silent drop.
    for (String flag : new String[] {"false", "true"}) {
      // A FRESH context per arm: the scanner's memos and the index
      // build must not carry the first arm's state into the second —
      // the flag-on arm must exercise its OWN degradation path (the
      // javac build of the illegal fixture fails; the scan completes).
      System.setProperty(FLAG, flag);
      AnalysisContext context =
          springContext("escape-misaligned-param-" + flag, Map.of(
              "org/springframework/stereotype/Component.java",
              "package org.springframework.stereotype;"
                  + " public @interface Component {}",
              "org/springframework/beans/factory/annotation/Autowired.java",
              "package org.springframework.beans.factory.annotation;"
                  + " public @interface Autowired {}",
              "jakarta/inject/Named.java",
              "package jakarta.inject;"
                  + " public @interface Named { String value() default \"\"; }",
              "demo/Greeter.java", """
                  package demo;
                  import org.springframework.stereotype.Component;
                  @Component public class Greeter { }
                  """,
              "demo/MisalignedConsumer.java", """
                  package demo;
                  import org.springframework.stereotype.Component;
                  import org.springframework.beans.factory.annotation.Autowired;
                  @Component public class MisalignedConsumer {
                    int \\u0061ux = 1;
                    @Autowired public MisalignedConsumer(
                        @jakarta.inject.Named("special") Greeter greeter,
                        @Deprecated) { }
                  }
                  """));
      SourceMetadataScannerState.InjectionPoint point =
          new SourceMetadataScanner(context)
              .injectionPoints(AnalysisContext.Framework.SPRING_BOOT).stream()
          .filter(p -> p.ownerType().equals("demo.MisalignedConsumer"))
          .findFirst().orElseThrow();
      assertEquals(1, point.parameters().size(),
          "flag=" + flag + ": the annotation-only raw parses to zero parameters: "
              + point.parameters());
      assertTrue(point.parameters().get(0).qualifiers().isEmpty(),
          "flag=" + flag + ": the misaligned exit keeps the textual families "
              + "(the guarded consult's quiet drop), never a re-guess: "
              + point.parameters());
      assertTrue(point.qualifierAbstention().present(),
          "flag=" + flag + " (the illegal fixture's javac build fails and "
              + "the degradation lane completes the scan): the declining "
              + "raw voices the SITE-level abstention: " + point);
      assertEquals("qualifier_split_misaligned",
          point.qualifierAbstention().code(), "flag=" + flag);
      assertEquals("demo.MisalignedConsumer#MisalignedConsumer(1)",
          point.qualifierAbstention().member(),
          "flag=" + flag + ": the plain member spelling — the aggregation "
              + "identity requires index alignment, so no [i] suffix: "
              + point.qualifierAbstention());
    }
    System.clearProperty(FLAG);
  }

  @Tag("sootup")
  @Test
  void misalignedParameterTextVoicesTheSiteDecline() throws IOException {
    // The LEGAL discriminator shape (the P1 primary): a comma inside a
    // comment BETWEEN two parameters is legal Java — javac sees two
    // parameters and the arity -1 wildcard lookup SUCCEEDS (flag on) —
    // while the comment-blind splitter mis-splits into three raws, one
    // blank-parsing. The misaligned exit fires BESIDE the present
    // lookup and voices the site-level decline; the corrupted second
    // parameter (the orphan close-comment prefix) is the pre-existing
    // comment-blind parse family.
    for (String flag : new String[] {"true", "false"}) {
      // A FRESH context per arm: the scanner's memos and the index
      // build must not carry the first arm's state into the second.
      System.setProperty(FLAG, flag);
      AnalysisContext context =
          springContext("escape-legal-comment-split-" + flag, Map.of(
              "org/springframework/stereotype/Component.java",
              "package org.springframework.stereotype;"
                  + " public @interface Component {}",
              "org/springframework/beans/factory/annotation/Autowired.java",
              "package org.springframework.beans.factory.annotation;"
                  + " public @interface Autowired {}",
              "jakarta/inject/Named.java",
              "package jakarta.inject;"
                  + " public @interface Named { String value() default \"\"; }",
              "demo/Greeter.java", """
                  package demo;
                  import org.springframework.stereotype.Component;
                  @Component public class Greeter { }
                  """,
              "demo/LegalCommentSplitConsumer.java", """
                  package demo;
                  import org.springframework.stereotype.Component;
                  import org.springframework.beans.factory.annotation.Autowired;
                  @Component public class LegalCommentSplitConsumer {
                    int \\u0061ux = 1;
                    @Autowired public LegalCommentSplitConsumer(
                        @jakarta.inject.Named("special") Greeter greeter, /* , */ Greeter other) { }
                  }
                  """));
      SourceMetadataScanner scanner = new SourceMetadataScanner(context);
      SourceMetadataScannerState.InjectionPoint point = scanner
          .injectionPoints(AnalysisContext.Framework.SPRING_BOOT).stream()
          .filter(p -> p.ownerType().equals("demo.LegalCommentSplitConsumer"))
          .findFirst().orElseThrow();
      assertEquals(2, point.parameters().size(),
          "flag=" + flag + ": the comment-only raw blank-parses (the "
              + "pre-existing comment-blind split family): "
              + point.parameters());
      if (flag.equals("true")) {
        // The PRESENT-LOOKUP pin: the fixture compiles and the arity -1
        // wildcard lookup succeeds — the misaligned exit fires beside a
        // present lookup (the mirrors are deliberately bypassed, the
        // designed information loss of the site-level form).
        assertTrue(JavacFrameworkAnnotations.of(scanner).parameterAnnotations(
                "demo.LegalCommentSplitConsumer", "LegalCommentSplitConsumer",
                "constructor", -1, 2).isPresent(),
            "flag=" + flag + ": the wildcard lookup succeeds beside the "
                + "misaligned split");
      }
      assertTrue(point.qualifierAbstention().present(),
          "flag=" + flag + ": the misaligned exit voices the site-level "
              + "decline beside the present lookup: " + point);
      assertEquals("qualifier_split_misaligned",
          point.qualifierAbstention().code(), "flag=" + flag);
      assertEquals("demo.LegalCommentSplitConsumer#LegalCommentSplitConsumer(2)",
          point.qualifierAbstention().member(),
          "flag=" + flag + ": the parsed count equals the true parameter "
              + "count here (the arity -1 wildcard matched): "
              + point.qualifierAbstention());
      assertTrue(point.parameters().get(0).qualifiers().isEmpty(),
          "flag=" + flag + ": the guarded consult empties the qualified "
              + "canonical on the escape file — the textual family stands "
              + "as parsed: " + point.parameters());
    }
    // The FACT-LEVEL closure (the C2 pattern): the misaligned fact caps
    // at UNRESOLVED with the split code's evidence attributes.
    System.setProperty(FLAG, "false");
    AnalysisContext factContext =
        springContext("escape-legal-comment-split-fact", Map.of(
            "org/springframework/stereotype/Component.java",
            "package org.springframework.stereotype; public @interface Component {}",
            "org/springframework/beans/factory/annotation/Autowired.java",
            "package org.springframework.beans.factory.annotation;"
                + " public @interface Autowired {}",
            "jakarta/inject/Named.java",
            "package jakarta.inject; public @interface Named { String value() default \"\"; }",
            "demo/Greeter.java", """
                package demo;
                import org.springframework.stereotype.Component;
                @Component public class Greeter { }
                """,
            "demo/LegalCommentSplitConsumer.java", """
                package demo;
                import org.springframework.stereotype.Component;
                import org.springframework.beans.factory.annotation.Autowired;
                @Component public class LegalCommentSplitConsumer {
                  int \\u0061ux = 1;
                  @Autowired public LegalCommentSplitConsumer(
                      @jakarta.inject.Named("special") Greeter greeter, /* , */ Greeter other) { }
                }
                """));
    SemanticCallFacts.Fact fact = injectionFact(factContext, "demo.LegalCommentSplitConsumer");
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, fact.certainty(),
        fact.toString());
    assertEquals("qualifier_split_misaligned",
        attribute(fact, "javacQualifierAbstention"), fact.evidence().toString());
    assertEquals("demo.LegalCommentSplitConsumer#LegalCommentSplitConsumer(2)",
        attribute(fact, "javacQualifierAbstentionMember"),
        fact.evidence().toString());
    System.clearProperty(FLAG);
  }

  @Test
  void misalignedEscapeFreeTwinMintsTheFamily() throws IOException {
    // KEEPER (pre-change passing): the counterfactual twin — the SAME
    // legal comment-comma shape on a CLEAN file. No escape -> the
    // conjunct cannot arm; no declining raw -> R9's no-decline
    // remainder: the family mints and no abstention attaches. An
    // implementation that over-declines every misaligned site fails
    // this twin.
    AnalysisContext context = springContext("legal-comment-split-clean", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "jakarta/inject/Named.java",
        "package jakarta.inject; public @interface Named { String value() default \"\"; }",
        "demo/Greeter.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component public class Greeter { }
            """,
        "demo/LegalCommentSplitConsumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class LegalCommentSplitConsumer {
              @Autowired public LegalCommentSplitConsumer(
                  @jakarta.inject.Named("special") Greeter greeter, /* , */ Greeter other) { }
            }
            """));
    System.setProperty(FLAG, "false");
    SourceMetadataScannerState.InjectionPoint point = new SourceMetadataScanner(
        context).injectionPoints(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(p -> p.ownerType().equals("demo.LegalCommentSplitConsumer"))
        .findFirst().orElseThrow();
    assertEquals(2, point.parameters().size(), point.parameters().toString());
    assertTrue(point.parameters().get(0).qualifiers()
            .stream().anyMatch(q -> q.equals("Named:special")),
        "the escape-free twin mints the qualified canonical family: "
            + point.parameters());
    assertFalse(point.qualifierAbstention().present(),
        "the no-decline remainder attaches no abstention: " + point);
  }

  @Test
  void misalignedCompositionVoicesOneCoarseSiteSignal() throws IOException {
    // The composition: TWO declining raws on the Spring misaligned
    // lane — parameter 0's qualified canonical beside the body escape
    // (the conjunct) and the mis-split parameter 1's truncated
    // Named$Other capture (guard-independent). The site voice is ONE
    // coarse signal: the FIRST declining raw attaches it and the loop
    // stops — the plain (2) member, never a [0,1] list (the per-index
    // suffixes are unattributable without alignment). The truncated
    // leg on the Spring MISALIGNED lane is covered by composition
    // (C11 pins it aligned; the consult is lane-uniform; the Quarkus
    // cell pins it misaligned). Both flags: the declared Named$Other
    // makes the fixture compilable, so the flag-on arm exercises the
    // present lookup beside the split (the arity -1 wildcard).
    for (String flag : new String[] {"false", "true"}) {
      // A FRESH context per arm: the scanner's memos and the index
      // build must not carry the first arm's state into the second.
      System.setProperty(FLAG, flag);
      AnalysisContext context =
          springContext("escape-composition-split-" + flag, Map.of(
              "org/springframework/stereotype/Component.java",
              "package org.springframework.stereotype;"
                  + " public @interface Component {}",
              "org/springframework/beans/factory/annotation/Autowired.java",
              "package org.springframework.beans.factory.annotation;"
                  + " public @interface Autowired {}",
              "jakarta/inject/Named.java",
              "package jakarta.inject;"
                  + " public @interface Named { String value() default \"\"; }",
              "jakarta/inject/Named$Other.java",
              "package jakarta.inject; public @interface Named$Other { }",
              "demo/Greeter.java", """
                  package demo;
                  import org.springframework.stereotype.Component;
                  @Component public class Greeter { }
                  """,
              "demo/CompositionConsumer.java", """
                  package demo;
                  import org.springframework.stereotype.Component;
                  import org.springframework.beans.factory.annotation.Autowired;
                  @Component public class CompositionConsumer {
                    int \\u0061ux = 1;
                    @Autowired public CompositionConsumer(
                        @jakarta.inject.Named("special") Greeter greeter, /* , */
                        @jakarta.inject.Named$Other Greeter other) { }
                  }
                  """));
      SourceMetadataScanner scanner = new SourceMetadataScanner(context);
      SourceMetadataScannerState.InjectionPoint point = scanner
          .injectionPoints(AnalysisContext.Framework.SPRING_BOOT).stream()
          .filter(p -> p.ownerType().equals("demo.CompositionConsumer"))
          .findFirst().orElseThrow();
      assertEquals(2, point.parameters().size(),
          "flag=" + flag + ": " + point.parameters());
      if (flag.equals("true")) {
        assertTrue(JavacFrameworkAnnotations.of(scanner).parameterAnnotations(
                "demo.CompositionConsumer", "CompositionConsumer",
                "constructor", -1, 2).isPresent(),
            "flag=" + flag + ": the wildcard lookup succeeds beside the "
                + "misaligned split");
      }
      assertTrue(point.qualifierAbstention().present(),
          "flag=" + flag + ": the first declining raw voices the "
              + "site-level abstention: " + point);
      assertEquals("qualifier_split_misaligned",
          point.qualifierAbstention().code(), "flag=" + flag);
      assertEquals("demo.CompositionConsumer#CompositionConsumer(2)",
          point.qualifierAbstention().member(),
          "flag=" + flag + ": ONE coarse site signal — the plain member "
              + "spelling, never an indexed list: "
              + point.qualifierAbstention());
      assertTrue(point.parameters().get(0).qualifiers().isEmpty(),
          "flag=" + flag + ": the guarded consult empties raw 0's "
              + "textual family (the canonical spelling on the escape "
              + "file): " + point.parameters());
      assertTrue(point.parameters().get(1).qualifiers().isEmpty(),
          "flag=" + flag + ": raw 1's textual family is empty — the "
              + "guarded consult drops the truncated capture's canonical "
              + "spelling and the corrupted parse carries no other "
              + "annotation: " + point.parameters());
    }
    System.clearProperty(FLAG);
  }

  @Test
  void methodArmMisalignedVoicesTheSiteDecline() throws IOException {
    // The METHOD arm's misaligned lane: the voice must flow the arm's
    // own merge (InjectionMemberScanning:318-319, member-first) — the
    // C8 precedent's reason: the arm's guard and precedence differ.
    // The member identity pins the arm: the plain setGreeter(2)
    // spelling, arity textual.size(), no [i] suffix.
    AnalysisContext context = springContext("escape-method-misaligned", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "jakarta/inject/Named.java",
        "package jakarta.inject; public @interface Named { String value() default \"\"; }",
        "demo/Greeter.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component public class Greeter { }
            """,
        "demo/MethodArmConsumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class MethodArmConsumer {
              int \\u0061ux = 1;
              @Autowired public void setGreeter(
                  @jakarta.inject.Named("special") Greeter greeter, /* , */ Greeter other) { }
            }
            """));
    System.setProperty(FLAG, "false");
    SourceMetadataScannerState.InjectionPoint point = new SourceMetadataScanner(
        context).injectionPoints(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(p -> p.member().equals("setGreeter"))
        .findFirst().orElseThrow();
    assertEquals(2, point.parameters().size(), point.parameters().toString());
    assertTrue(point.qualifierAbstention().present(),
        "the method arm's misaligned exit voices the site-level "
            + "abstention: " + point);
    assertEquals("qualifier_split_misaligned",
        point.qualifierAbstention().code());
    assertEquals("demo.MethodArmConsumer#setGreeter(2)",
        point.qualifierAbstention().member(),
        "the METHOD arm's own merge flows the voice (the plain "
            + "setGreeter(2) spelling): " + point.qualifierAbstention());
  }

  @Test
  void methodArmDeclinesTheEscapeDroppedQualifiedParameter() throws IOException {
    // The METHOD arm hardcodes allowIndex=true
    // (InjectionMemberScanning:279-280), so the flag-off setter rides
    // the parameterAnnotations-empty synthesis exit (the index is
    // disabled at flag off — the absent-index lookup returns empty;
    // the method arm's member consult is deliberately unguarded,
    // JFQF:292-294), so the parameter decline wins the member-first
    // precedence.
    AnalysisContext context = springContext("escape-qualified-setter", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "jakarta/inject/Named.java",
        "package jakarta.inject; public @interface Named { String value() default \"\"; }",
        "demo/Greeter.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component public class Greeter { }
            """,
        "demo/SetterConsumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class SetterConsumer {
              int \\u0061ux = 1;
              @Autowired public void setGreeter(
                  @jakarta.inject.Named("special") Greeter greeter) { }
            }
            """));
    System.setProperty(FLAG, "false");
    SourceMetadataScannerState.InjectionPoint point = new SourceMetadataScanner(
        context).injectionPoints(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(p -> p.member().equals("setGreeter"))
        .findFirst().orElseThrow();
    assertTrue(point.qualifierAbstention().present(),
        "the method arm's parameter decline carries evidence: " + point);
    assertEquals("qualifier_mirror_unattributed",
        point.qualifierAbstention().code());
    assertEquals("demo.SetterConsumer#setGreeter(1)[0]",
        point.qualifierAbstention().member());
    assertTrue(point.parameters().get(0).qualifiers().isEmpty(),
        "the declined setter parameter mints no family: " + point.parameters());
    // The counterfactual twin: the same setter on a CLEAN file mints
    // the family — the decline is the escape's alone. KEEPER.
    AnalysisContext twinContext = springContext("qualified-setter-clean", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "jakarta/inject/Named.java",
        "package jakarta.inject; public @interface Named { String value() default \"\"; }",
        "demo/Greeter.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component public class Greeter { }
            """,
        "demo/SetterConsumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class SetterConsumer {
              @Autowired public void setGreeter(
                  @jakarta.inject.Named("special") Greeter greeter) { }
            }
            """));
    System.setProperty(FLAG, "false");
    SourceMetadataScannerState.InjectionPoint twinPoint =
        new SourceMetadataScanner(twinContext)
            .injectionPoints(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(p -> p.member().equals("setGreeter"))
        .findFirst().orElseThrow();
    assertTrue(twinPoint.parameters().get(0).qualifiers()
            .stream().anyMatch(q -> q.equals("Named:special")),
        "the clean twin mints the family: " + twinPoint.parameters());
    assertFalse(twinPoint.qualifierAbstention().present(),
        "the clean twin attaches no abstention: " + twinPoint);
  }

  @Test
  void quarkusParameterLaneKeepsTheQualifiedNamedMintOnEscapeFiles() throws IOException {
    // KEEPER (pre-fix passing): the QUARKUS parameter lane's unguarded
    // null-file mint (guarded=false — the conjunct cannot arm); the
    // existing quarkusArmKeepsTheQualifiedNamedMintOnEscapeFiles pins
    // the BEAN pipeline, this pins the parameter seam.
    AnalysisContext context = context("quarkus-qualified-param",
        AnalysisContext.Framework.QUARKUS, Map.of(
            "jakarta/enterprise/context/ApplicationScoped.java",
            "package jakarta.enterprise.context;"
                + " public @interface ApplicationScoped {}",
            "jakarta/inject/Inject.java",
            "package jakarta.inject; public @interface Inject {}",
            "jakarta/inject/Named.java",
            "package jakarta.inject;"
                + " public @interface Named { String value() default \"\"; }",
            "demo/Greeter.java", """
                package demo;
                import jakarta.enterprise.context.ApplicationScoped;
                @ApplicationScoped public class Greeter { }
                """,
            "demo/QuarkusConsumer.java", """
                package demo;
                import jakarta.enterprise.context.ApplicationScoped;
                import jakarta.inject.Inject;
                @ApplicationScoped public class QuarkusConsumer {
                  int \\u0061ux = 1;
                  @Inject public QuarkusConsumer(
                      @jakarta.inject.Named("special") Greeter greeter) { }
                }
                """), List.of());
    System.setProperty(FLAG, "false");
    SourceMetadataScannerState.InjectionPoint point = new SourceMetadataScanner(
        context).injectionPoints(AnalysisContext.Framework.QUARKUS).stream()
        .filter(p -> p.ownerType().equals("demo.QuarkusConsumer"))
        .findFirst().orElseThrow();
    assertTrue(point.parameters().get(0).qualifiers()
            .stream().anyMatch(q -> q.equals("Named:special")),
        "the Quarkus parameter lane keeps the null-file mint: "
            + point.parameters());
    assertFalse(point.qualifierAbstention().present(),
        "no abstention on the unguarded Quarkus arm: " + point);
  }

  @Test
  void quarkusMisalignedLaneVoicesTheGuardIndependentDecline() throws IOException {
    // The QUARKUS MISALIGNED lane (the legal P1 shape): the escape
    // conjunct cannot arm (guarded=false), but the GUARD-INDEPENDENT
    // truncated capture declines fire on every lane — the misaligned
    // Quarkus site voices the site-level split abstention where the
    // pre-change code was silent. Lane-consistent with the aligned
    // Quarkus lane (which declines the same capture per-parameter).
    // The textual families stand — the wrong Named: mint persists on
    // that lane, recorded — and the fact caps.
    AnalysisContext context = context("quarkus-misaligned-param",
        AnalysisContext.Framework.QUARKUS, Map.of(
            "jakarta/enterprise/context/ApplicationScoped.java",
            "package jakarta.enterprise.context;"
                + " public @interface ApplicationScoped {}",
            "jakarta/inject/Inject.java",
            "package jakarta.inject; public @interface Inject {}",
            "jakarta/inject/Named.java",
            "package jakarta.inject;"
                + " public @interface Named { String value() default \"\"; }",
            "jakarta/inject/Named$Other.java",
            "package jakarta.inject; public @interface Named$Other { }",
            "demo/Greeter.java", """
                package demo;
                import jakarta.enterprise.context.ApplicationScoped;
                @ApplicationScoped public class Greeter { }
                """,
            "demo/QuarkusMisalignedConsumer.java", """
                package demo;
                import jakarta.enterprise.context.ApplicationScoped;
                import jakarta.inject.Inject;
                @ApplicationScoped public class QuarkusMisalignedConsumer {
                  int \\u0061ux = 1;
                  @Inject public QuarkusMisalignedConsumer(
                      @jakarta.inject.Named$Other Greeter greeter, /* , */ Greeter other) { }
                }
                """), List.of());
    System.setProperty(FLAG, "false");
    SourceMetadataScannerState.InjectionPoint point = new SourceMetadataScanner(
        context).injectionPoints(AnalysisContext.Framework.QUARKUS).stream()
        .filter(p -> p.ownerType().equals("demo.QuarkusMisalignedConsumer"))
        .findFirst().orElseThrow();
    assertEquals(2, point.parameters().size(),
        "the comment-only raw blank-parses: " + point.parameters());
    assertTrue(point.parameters().get(0).qualifiers().contains("Named:"),
        "the misaligned lane keeps its textual families (the wrong mint "
            + "stands, recorded — no re-guess): " + point.parameters());
    assertTrue(point.qualifierAbstention().present(),
        "the guard-independent capture decline voices the site-level "
            + "abstention on the Quarkus misaligned lane: " + point);
    assertEquals("qualifier_split_misaligned",
        point.qualifierAbstention().code());
    assertEquals("demo.QuarkusMisalignedConsumer#QuarkusMisalignedConsumer(2)",
        point.qualifierAbstention().member());
  }

  @Test
  void quarkusMisalignedWellFormedTwinMintsTheFamily() throws IOException {
    // KEEPER (pre-change passing): the Quarkus misaligned cell's
    // counterfactual twin — the same legal shape with the WELL-FORMED
    // qualified canonical spelling (no $-continuation). No decline
    // fires (the conjunct cannot arm at guarded=false; the capture is
    // well-formed) — the family mints, no abstention attaches.
    AnalysisContext context = context("quarkus-misaligned-param-clean",
        AnalysisContext.Framework.QUARKUS, Map.of(
            "jakarta/enterprise/context/ApplicationScoped.java",
            "package jakarta.enterprise.context;"
                + " public @interface ApplicationScoped {}",
            "jakarta/inject/Inject.java",
            "package jakarta.inject; public @interface Inject {}",
            "jakarta/inject/Named.java",
            "package jakarta.inject;"
                + " public @interface Named { String value() default \"\"; }",
            "demo/Greeter.java", """
                package demo;
                import jakarta.enterprise.context.ApplicationScoped;
                @ApplicationScoped public class Greeter { }
                """,
            "demo/QuarkusMisalignedConsumer.java", """
                package demo;
                import jakarta.enterprise.context.ApplicationScoped;
                import jakarta.inject.Inject;
                @ApplicationScoped public class QuarkusMisalignedConsumer {
                  @Inject public QuarkusMisalignedConsumer(
                      @jakarta.inject.Named("special") Greeter greeter, /* , */ Greeter other) { }
                }
                """), List.of());
    System.setProperty(FLAG, "false");
    SourceMetadataScannerState.InjectionPoint point = new SourceMetadataScanner(
        context).injectionPoints(AnalysisContext.Framework.QUARKUS).stream()
        .filter(p -> p.ownerType().equals("demo.QuarkusMisalignedConsumer"))
        .findFirst().orElseThrow();
    assertEquals(2, point.parameters().size(), point.parameters().toString());
    assertTrue(point.parameters().get(0).qualifiers()
            .stream().anyMatch(q -> q.equals("Named:special")),
        "the well-formed twin mints the family: " + point.parameters());
    assertFalse(point.qualifierAbstention().present(),
        "no decline on the well-formed misaligned twin: " + point);
  }

  @Test
  void quarkusMisalignedEscapeControlStaysSilent() throws IOException {
    // KEEPER (pre-change passing): the escape-class control — an
    // ESCAPE-BEARING P1 shape with the WELL-FORMED spelling on Quarkus.
    // The conjunct requires guarded and cannot arm on the unguarded
    // lane: no decline, the mint stands. A miswired guard (guarded=true
    // reaching this lane) fails this control.
    AnalysisContext context = context("quarkus-misaligned-param-escape",
        AnalysisContext.Framework.QUARKUS, Map.of(
            "jakarta/enterprise/context/ApplicationScoped.java",
            "package jakarta.enterprise.context;"
                + " public @interface ApplicationScoped {}",
            "jakarta/inject/Inject.java",
            "package jakarta.inject; public @interface Inject {}",
            "jakarta/inject/Named.java",
            "package jakarta.inject;"
                + " public @interface Named { String value() default \"\"; }",
            "demo/Greeter.java", """
                package demo;
                import jakarta.enterprise.context.ApplicationScoped;
                @ApplicationScoped public class Greeter { }
                """,
            "demo/QuarkusMisalignedConsumer.java", """
                package demo;
                import jakarta.enterprise.context.ApplicationScoped;
                import jakarta.inject.Inject;
                @ApplicationScoped public class QuarkusMisalignedConsumer {
                  int \\u0061ux = 1;
                  @Inject public QuarkusMisalignedConsumer(
                      @jakarta.inject.Named("special") Greeter greeter, /* , */ Greeter other) { }
                }
                """), List.of());
    System.setProperty(FLAG, "false");
    SourceMetadataScannerState.InjectionPoint point = new SourceMetadataScanner(
        context).injectionPoints(AnalysisContext.Framework.QUARKUS).stream()
        .filter(p -> p.ownerType().equals("demo.QuarkusMisalignedConsumer"))
        .findFirst().orElseThrow();
    assertEquals(2, point.parameters().size(), point.parameters().toString());
    assertTrue(point.parameters().get(0).qualifiers()
            .stream().anyMatch(q -> q.equals("Named:special")),
        "the escape-class control keeps the unguarded mint: "
            + point.parameters());
    assertFalse(point.qualifierAbstention().present(),
        "the conjunct cannot arm at guarded=false — no abstention: " + point);
  }

  @Test
  void flagOnMemberAmbiguousParameterDeclines() throws IOException {
    // The flag-on UNCORRELATABLE habitat: two same-arity constructors
    // make the member lookup ambiguous (matches.size() > 1 -> empty,
    // JavacFrameworkMemberLookup:96-100) while countsMatch holds —
    // parameterAnnotations empties and the synthesis fires. (A
    // comment-corrupted arity is NOT this trigger: the lookup bypasses
    // the arity filter for -1, JavacFrameworkMemberLookup:88-89, and
    // the mirror repairs — probed.)
    AnalysisContext context = springContext("escape-overload-param", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "jakarta/inject/Named.java",
        "package jakarta.inject; public @interface Named { String value() default \"\"; }",
        "demo/Greeter.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component public class Greeter { }
            """,
        "demo/OverloadConsumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class OverloadConsumer {
              int \\u0061ux = 1;
              public OverloadConsumer(int count) { }
              @Autowired public OverloadConsumer(
                  @jakarta.inject.Named("special") Greeter greeter) { }
            }
            """));
    System.setProperty(FLAG, "true");
    SourceMetadataScannerState.InjectionPoint point = new SourceMetadataScanner(
        context).injectionPoints(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(p -> !p.parameters().isEmpty()
            && p.parameters().get(0).type().equals("Greeter"))
        .findFirst().orElseThrow();
    assertTrue(point.qualifierAbstention().present(),
        "the member-ambiguous parameter decline carries evidence: " + point);
    assertEquals("qualifier_mirror_unattributed",
        point.qualifierAbstention().code());
    assertEquals("demo.OverloadConsumer#OverloadConsumer(1)[0]",
        point.qualifierAbstention().member());
    assertTrue(point.parameters().get(0).qualifiers().isEmpty(),
        "the declined parameter mints no family: " + point.parameters());
    // The counterfactual twin: the same overload pair on a CLEAN file
    // (flag on) — the ambiguous lookup still empties parameterAnnotations
    // and the synthesis runs, but the conjunct cannot arm without the
    // escape: the family mints, no abstention. KEEPER.
    AnalysisContext twinContext = springContext("overload-param-clean", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "jakarta/inject/Named.java",
        "package jakarta.inject; public @interface Named { String value() default \"\"; }",
        "demo/Greeter.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component public class Greeter { }
            """,
        "demo/OverloadConsumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class OverloadConsumer {
              public OverloadConsumer(int count) { }
              @Autowired public OverloadConsumer(
                  @jakarta.inject.Named("special") Greeter greeter) { }
            }
            """));
    System.setProperty(FLAG, "true");
    SourceMetadataScannerState.InjectionPoint twinPoint =
        new SourceMetadataScanner(twinContext)
            .injectionPoints(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(p -> !p.parameters().isEmpty()
            && p.parameters().get(0).type().equals("Greeter"))
        .findFirst().orElseThrow();
    assertTrue(twinPoint.parameters().get(0).qualifiers()
            .stream().anyMatch(q -> q.equals("Named:special")),
        "the clean twin mints the family beside the ambiguous lookup: "
            + twinPoint.parameters());
    assertFalse(twinPoint.qualifierAbstention().present(),
        "the clean twin attaches no abstention: " + twinPoint);
  }

  @Test
  void commentCorruptedArityKeepsTheMirrorRepair() throws IOException {
    // Control for the member-ambiguous cell's claim: a comment-corrupted
    // arity (parameterArity -1) does NOT uncorrelate a UNIQUE member —
    // the lookup bypasses the arity filter for -1
    // (JavacFrameworkMemberLookup:88-89) and the mirror repairs the
    // family; the synthesis never fires.
    AnalysisContext context = springContext("escape-commented-param", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "jakarta/inject/Named.java",
        "package jakarta.inject; public @interface Named { String value() default \"\"; }",
        "demo/Greeter.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component public class Greeter { }
            """,
        "demo/CommentedConsumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class CommentedConsumer {
              int \\u0061ux = 1;
              @Autowired public CommentedConsumer(
                  /* c */ @jakarta.inject.Named("special") Greeter greeter) { }
            }
            """));
    System.setProperty(FLAG, "true");
    SourceMetadataScannerState.InjectionPoint point = new SourceMetadataScanner(
        context).injectionPoints(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(p -> p.ownerType().equals("demo.CommentedConsumer"))
        .findFirst().orElseThrow();
    assertTrue(point.parameters().get(0).qualifiers()
            .stream().anyMatch(q -> q.equals("Named:special")),
        "the unique member correlates despite the corrupted arity and "
            + "the mirror repairs: " + point.parameters());
    assertFalse(point.qualifierAbstention().present(),
        "no abstention beside the repaired answer: " + point);
  }

  @Test
  void truncatedQualifiedCaptureLookalikeDeclinesOnTheFallbackLane() throws IOException {
    // The truncated-capture class (no escape needed): today the textual
    // walk mints the WRONG family "Named:" from
    // @jakarta.inject.Named$Other (the capture truncates at $, the
    // canonical tier-2 check passes, the simple-key arm mints the empty
    // value); the fix's JFQF qualifiedCaptureContinues decline empties
    // it with the abstention attached — a fabricated family removed.
    AnalysisContext context = springContext("dollar-continuation-param", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "jakarta/inject/Named.java",
        "package jakarta.inject; public @interface Named { String value() default \"\"; }",
        // The $-spelled top-level type makes the fixture LEGAL Java (the
        // positive-control discipline): `jakarta.inject.Named$Other` in
        // source names THIS type, never the nested member form — the
        // truncated-capture decline is exercised against a resolvable,
        // genuinely distinct annotation.
        "jakarta/inject/Named$Other.java",
        "package jakarta.inject; public @interface Named$Other { }",
        "demo/Greeter.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component public class Greeter { }
            """,
        "demo/DollarConsumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class DollarConsumer {
              @Autowired public DollarConsumer(
                  @jakarta.inject.Named$Other Greeter greeter) { }
            }
            """));
    System.setProperty(FLAG, "false");
    SourceMetadataScannerState.InjectionPoint point = new SourceMetadataScanner(
        context).injectionPoints(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(p -> p.ownerType().equals("demo.DollarConsumer"))
        .findFirst().orElseThrow();
    assertFalse(point.parameters().get(0).qualifiers().contains("Named:"),
        "the truncated lookalike must not mint the Named family: "
            + point.parameters());
    assertTrue(point.qualifierAbstention().present(),
        "the truncated-capture decline carries evidence: " + point);
    assertEquals("qualifier_mirror_unattributed",
        point.qualifierAbstention().code());
    assertEquals("demo.DollarConsumer#DollarConsumer(1)[0]",
        point.qualifierAbstention().member());
    // The counterfactual twin (the finding of record's own rule): the
    // SAME clean file with the WELL-FORMED qualified canonical spelling
    // (no $-continuation) mints the family — the decline above is the
    // truncation's alone. KEEPER (pre-change passing).
    AnalysisContext control = springContext("dollar-continuation-param-control", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "jakarta/inject/Named.java",
        "package jakarta.inject; public @interface Named { String value() default \"\"; }",
        "demo/Greeter.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component public class Greeter { }
            """,
        "demo/DollarConsumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class DollarConsumer {
              @Autowired public DollarConsumer(
                  @jakarta.inject.Named("special") Greeter greeter) { }
            }
            """));
    SourceMetadataScannerState.InjectionPoint controlPoint =
        new SourceMetadataScanner(control)
            .injectionPoints(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(p -> p.ownerType().equals("demo.DollarConsumer"))
        .findFirst().orElseThrow();
    assertTrue(controlPoint.parameters().get(0).qualifiers()
            .stream().anyMatch(q -> q.equals("Named:special")),
        "the well-formed twin mints the family: "
            + controlPoint.parameters());
    assertFalse(controlPoint.qualifierAbstention().present(),
        "the well-formed twin carries no abstention: " + controlPoint);
  }

  @Test
  void escapeFreeQualifiedBeanNameMintsNoAbstention()
      throws IOException {
    // The escape-free twin of the bean/producer decline cells: the
    // identical qualified spellings MINT on a clean file — the
    // abstention in those cells is the escape decline's alone.
    AnalysisContext context = springContext("escape-free-qualified-named", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/stereotype/Service.java",
        "package org.springframework.stereotype;"
            + " public @interface Service { String value() default \"\"; }",
        "jakarta/inject/Named.java",
        "package jakarta.inject; public @interface Named { String value() default \"\"; }",
        "demo/NamedBean.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component
            @jakarta.inject.Named("special")
            public class NamedBean { }
            """,
        "demo/ServiceBean.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component
            @org.springframework.stereotype.Service("svc")
            public class ServiceBean { }
            """));
    System.setProperty(FLAG, "false");
    SourceMetadataScanner scanner = new SourceMetadataScanner(context);
    SourceMetadataScannerState.BeanCandidate named = scanner
        .beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(bean -> bean.candidateId().equals("demo.NamedBean"))
        .findFirst().orElseThrow();
    assertTrue(named.qualifiers().stream().anyMatch(q -> q.contains("special")),
        "the escape-free qualified Named mints: " + named);
    assertFalse(named.qualifierAbstention().present(),
        "no abstention on the clean file: " + named);
    SourceMetadataScannerState.BeanCandidate service = scanner
        .beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(bean -> bean.candidateId().equals("demo.ServiceBean"))
        .findFirst().orElseThrow();
    assertTrue(service.qualifiers().stream().anyMatch(q -> q.contains("svc")),
        "the escape-free value-bearing Service mints: " + service);
    assertFalse(service.qualifierAbstention().present(),
        "no abstention on the clean file: " + service);
  }

  // ------------------------------------------------------------------
  // beanKind (the escape-filtered consult) - the qualified-only
  // Service shape. The kind-decline channel below voices the
  // escape-dropped spelling on the candidate and caps the matched
  // fact; this cell pins the consult's own filtered answer.
  // ------------------------------------------------------------------

  @Test
  void beanKindPinsTheEscapeFilteredConsult()
      throws IOException {
    AnalysisContext context = springContext("escape-qualified-kind", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/stereotype/Service.java",
        "package org.springframework.stereotype;"
            + " public @interface Service { String value() default \"\"; }",
        "demo/ServiceOnly.java", """
            package demo;
            @org.springframework.stereotype.Service
            public class ServiceOnly {
              int \\u0061ux = 1;
            }
            """,
        "demo/BothKinds.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component
            @org.springframework.stereotype.Service
            public class BothKinds {
              int \\u0061ux = 1;
            }
            """));
    System.setProperty(FLAG, "false");
    List<SourceMetadataScannerState.BeanCandidate> beans =
        new SourceMetadataScanner(context)
            .beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(bean -> bean.candidateType().startsWith("demo."))
        .toList();
    // CURRENT (pinned, probed): the qualified-only Service shape forms
    // NO candidate (miss-direction, safe); the both-annotations shape
    // admits through the simple @Component and the kind consult's
    // escape-filtered precedence loop reads "Component" — the
    // qualified @Service was escape-dropped. The "repository_interface"
    // wrong-kind shape is unreachable: the candidate gate and the kind
    // consult share the filtered view.
    assertEquals(1, beans.size(),
        "the qualified-only Service forms no candidate: " + beans);
    SourceMetadataScannerState.BeanCandidate both = beans.get(0);
    assertEquals("Component", both.kind(),
        "the fallback kind stands - the decline never changes the kind value: "
            + beans);
    // The escape-dropped qualified canonical spelling is VOICED: the
    // candidate carries kind-decline evidence (the bare shape's
    // null-file qualifier answer is empty, so the qualifier family
    // stays silent - the two families decline independently).
    assertTrue(both.kindAbstention().present(),
        "the escape-dropped qualified Service is voiced on the candidate: "
            + both);
    assertEquals("kind_mirror_unattributed", both.kindAbstention().code());
    assertEquals("demo.BothKinds", both.kindAbstention().member());
    assertFalse(both.qualifierAbstention().present(),
        "the bare value-less shape keeps the qualifier suppression: " + both);
  }

  // ------------------------------------------------------------------
  // The beanKind kind-decline channel. The kind consult's escape
  // blindness is fail-closed on the candidate: the wrong-kind
  // candidate keeps its fallback kind, carries
  // kind_mirror_unattributed evidence, and the matched fact caps at
  // UNRESOLVED. Every decline cell carries its counterfactual twin.
  // ------------------------------------------------------------------

  @Tag("sootup")
  @Test
  void kindDeclineCapsTheMatchedFact()
      throws IOException {
    // The end-to-end cell: the wrong-kind candidate stays VISIBLE (the
    // callee unchanged) but the kind-blind label cannot ground a
    // DEFINITE wiring fact - the symmetric candidate-side cap.
    AnalysisContext context = springContext("escape-kind-fact", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/stereotype/Service.java",
        "package org.springframework.stereotype;"
            + " public @interface Service { String value() default \"\"; }",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "demo/BothKinds.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component
            @org.springframework.stereotype.Service
            public class BothKinds {
              int \\u0061ux = 1;
            }
            """,
        "demo/Consumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class Consumer {
              @Autowired public Consumer(BothKinds bean) { }
            }
            """));
    System.setProperty(FLAG, "false");
    SemanticCallFacts.Fact fact = injectionFact(context, "demo.Consumer");
    assertTrue(fact.callee().contains("BothKinds"),
        "the wrong-kind candidate stays the matched callee: " + fact);
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, fact.certainty(),
        "the kind-blind candidate caps the fact: " + fact);
    assertEquals("kind_mirror_unattributed",
        attribute(fact, "javacKindAbstention"), fact.evidence().toString());
    assertEquals("demo.BothKinds",
        attribute(fact, "javacKindAbstentionMember"), fact.evidence().toString());
    assertNull(attribute(fact, "javacQualifierAbstention"),
        "the bare value-less shape keeps the qualifier suppression: "
            + fact.evidence());

    // The counterfactual twin: the IDENTICAL spellings on a clean file
    // admit - kind Service (the precedence restored), no evidence, and
    // the fact is not capped by the kind channel.
    AnalysisContext twin = springContext("escape-kind-fact-twin", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/stereotype/Service.java",
        "package org.springframework.stereotype;"
            + " public @interface Service { String value() default \"\"; }",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "demo/BothKinds.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component
            @org.springframework.stereotype.Service
            public class BothKinds { }
            """,
        "demo/Consumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class Consumer {
              @Autowired public Consumer(BothKinds bean) { }
            }
            """));
    SourceMetadataScannerState.BeanCandidate twinBean =
        new SourceMetadataScanner(twin)
            .beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(bean -> bean.candidateId().equals("demo.BothKinds"))
        .findFirst().orElseThrow();
    assertEquals("Service", twinBean.kind(),
        "the clean twin restores the Service-first precedence: " + twinBean);
    assertFalse(twinBean.kindAbstention().present(),
        "no kind evidence on the clean file: " + twinBean);
    SemanticCallFacts.Fact twinFact = injectionFact(twin, "demo.Consumer");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, twinFact.certainty(),
        "the twin's ladder answer without binding-metadata rows - the "
            + "escape arm's UNRESOLVED is the kind cap's alone: "
            + twinFact);
    assertNull(attribute(twinFact, "javacKindAbstention"),
        "the twin's fact carries no kind evidence");
  }

  @Test
  void kindDeclineVoicesOnBothFlags()
      throws IOException {
    // The kind consult is the TEXTUAL canonical consult - no javac
    // mirror correlation repairs it, so the abstention voices on BOTH
    // flags (unlike the qualifier lane's flag-on mirror repair). Fresh
    // context per arm.
    for (String flag : List.of("true", "false")) {
      AnalysisContext context = springContext("escape-kind-flags-" + flag, Map.of(
          "org/springframework/stereotype/Component.java",
          "package org.springframework.stereotype; public @interface Component {}",
          "org/springframework/stereotype/Service.java",
          "package org.springframework.stereotype;"
              + " public @interface Service { String value() default \"\"; }",
          "demo/BothKinds.java", """
              package demo;
              import org.springframework.stereotype.Component;
              @Component
              @org.springframework.stereotype.Service
              public class BothKinds {
                int \\u0061ux = 1;
              }
              """));
      System.setProperty(FLAG, flag);
      SourceMetadataScannerState.BeanCandidate bean =
          new SourceMetadataScanner(context)
              .beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
          .filter(candidate -> candidate.candidateId().equals("demo.BothKinds"))
          .findFirst().orElseThrow();
      assertTrue(bean.kindAbstention().present(),
          "flag=" + flag + " - the kind decline voices: " + bean);
      assertEquals("kind_mirror_unattributed", bean.kindAbstention().code());

      // The clean-file negative on the SAME flag: the detection is
      // flag-independent in BOTH directions - no escape, no voice.
      AnalysisContext clean = springContext("escape-kind-flags-clean-" + flag, Map.of(
          "org/springframework/stereotype/Component.java",
          "package org.springframework.stereotype; public @interface Component {}",
          "org/springframework/stereotype/Service.java",
          "package org.springframework.stereotype;"
              + " public @interface Service { String value() default \"\"; }",
          "demo/BothKinds.java", """
              package demo;
              import org.springframework.stereotype.Component;
              @Component
              @org.springframework.stereotype.Service
              public class BothKinds { }
              """));
      SourceMetadataScannerState.BeanCandidate cleanBean =
          new SourceMetadataScanner(clean)
              .beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
          .filter(candidate -> candidate.candidateId().equals("demo.BothKinds"))
          .findFirst().orElseThrow();
      assertFalse(cleanBean.kindAbstention().present(),
          "flag=" + flag + " - the clean file stays silent: " + cleanBean);
    }
  }

  @Test
  void valuedKindDeclineKeepsBothFamilies()
      throws IOException {
    // The valued shape fires BOTH families: the name-bearing qualified
    // canonical with a value has a non-empty null-file qualifier answer
    // (the JFQF class-level decline), while the kind consult's drop is
    // the kind family's own - the family-separation pin.
    AnalysisContext context = springContext("escape-kind-valued", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/stereotype/Service.java",
        "package org.springframework.stereotype;"
            + " public @interface Service { String value() default \"\"; }",
        "demo/ValuedKind.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component
            @org.springframework.stereotype.Service("svc")
            public class ValuedKind {
              int \\u0061ux = 1;
            }
            """));
    System.setProperty(FLAG, "false");
    SourceMetadataScannerState.BeanCandidate bean =
        new SourceMetadataScanner(context)
            .beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(candidate -> candidate.candidateId().equals("demo.ValuedKind"))
        .findFirst().orElseThrow();
    assertEquals("Component", bean.kind(),
        "the fallback kind stands: " + bean);
    assertTrue(bean.kindAbstention().present(),
        "the valued shape's kind decline carries evidence: " + bean);
    assertTrue(bean.qualifierAbstention().present(),
        "the valued shape's qualifier decline carries evidence too: " + bean);

    // The clean-valued twin: kind Service, no kind evidence.
    AnalysisContext twin = springContext("escape-kind-valued-twin", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/stereotype/Service.java",
        "package org.springframework.stereotype;"
            + " public @interface Service { String value() default \"\"; }",
        "demo/ValuedKind.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component
            @org.springframework.stereotype.Service("svc")
            public class ValuedKind { }
            """));
    SourceMetadataScannerState.BeanCandidate twinBean =
        new SourceMetadataScanner(twin)
            .beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(candidate -> candidate.candidateId().equals("demo.ValuedKind"))
        .findFirst().orElseThrow();
    assertEquals("Service", twinBean.kind(),
        "the clean-valued twin restores the precedence: " + twinBean);
    assertFalse(twinBean.kindAbstention().present(),
        "no kind evidence on the clean file: " + twinBean);
  }

  @Test
  void foreignQualifiedKindLookalikeStaysSilent()
      throws IOException {
    // KEEPER: a FOREIGN qualified spelling passes the occurrence name
    // filter but fails the canonical set - the consult never admitted
    // it, so nothing it would answer was dropped; the decline is
    // reserved for canonical spellings.
    AnalysisContext context = springContext("escape-kind-foreign", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "missing/Service.java",
        "package missing; public @interface Service { String value() default \"\"; }",
        "demo/ForeignKind.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component
            @missing.Service
            public class ForeignKind {
              int \\u0061ux = 1;
            }
            """));
    System.setProperty(FLAG, "false");
    SourceMetadataScannerState.BeanCandidate bean =
        new SourceMetadataScanner(context)
            .beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(candidate -> candidate.candidateId().equals("demo.ForeignKind"))
        .findFirst().orElseThrow();
    assertEquals("Component", bean.kind(), "the lookalike is not a kind name: " + bean);
    assertFalse(bean.kindAbstention().present(),
        "the foreign lookalike keeps the suppression: " + bean);
  }

  @Test
  void dollarContinuationKindLookalikeStaysSilent()
      throws IOException {
    // KEEPER: the $-continuation fails the occurrence NAME FILTER
    // (endsWith("." + name) - $ sits in the identifier class), so the
    // kind consult itself never saw it; nothing it would admit was
    // dropped. The $-spelled top-level type keeps the fixture LEGAL
    // Java (the C11 pattern).
    AnalysisContext context = springContext("escape-kind-dollar", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/stereotype/Service$Other.java",
        "package org.springframework.stereotype;"
            + " public @interface Service$Other { }",
        "demo/DollarKind.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component
            @org.springframework.stereotype.Service$Other
            public class DollarKind {
              int \\u0061ux = 1;
            }
            """));
    System.setProperty(FLAG, "false");
    SourceMetadataScannerState.BeanCandidate bean =
        new SourceMetadataScanner(context)
            .beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(candidate -> candidate.candidateId().equals("demo.DollarKind"))
        .findFirst().orElseThrow();
    assertEquals("Component", bean.kind(), "the continuation is not a kind name: " + bean);
    assertFalse(bean.kindAbstention().present(),
        "the $-continuation keeps the suppression: " + bean);
  }

  @Test
  void repositoryOverrideSkipsTheKindConsult()
      throws IOException {
    // KEEPER: the repository override answers the kind directly - the
    // beanKind precedence loop never runs, so the escape-dropped
    // qualified Service in the same block voices NOTHING.
    AnalysisContext context = springContext("escape-kind-repository", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/stereotype/Service.java",
        "package org.springframework.stereotype;"
            + " public @interface Service { String value() default \"\"; }",
        "org/springframework/data/repository/Repository.java",
        "package org.springframework.data.repository;"
            + " public interface Repository { }",
        "demo/RepoBean.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component
            @org.springframework.stereotype.Service
            public interface RepoBean
                extends org.springframework.data.repository.Repository {
              int \\u0061ux = 1;
            }
            """));
    System.setProperty(FLAG, "false");
    SourceMetadataScannerState.BeanCandidate bean =
        new SourceMetadataScanner(context)
            .beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(candidate -> candidate.candidateId().equals("demo.RepoBean"))
        .findFirst().orElseThrow();
    assertEquals("repository_interface", bean.kind(),
        "the override answers the kind: " + bean);
    assertFalse(bean.kindAbstention().present(),
        "the kind consult never ran - no voice: " + bean);
  }

  @Tag("sootup")
  @Test
  void importPositionEscapeOverDeclinesTheKind()
      throws IOException {
    // The blanket detector fires on the import-position escape too -
    // an INHERITED over-decline, deliberately not re-derived: the
    // escape sits ONLY inside an import - the
    // facts-gated consult ADMITS the qualified Service (kind Service,
    // the correct answer) - yet the blanket detector fires and the
    // candidate abstains, capping the matched fact. Pinned as
    // designed, candidate AND fact level.
    AnalysisContext context = springContext("escape-kind-import-position", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/stereotype/Service.java",
        "package org.springframework.stereotype;"
            + " public @interface Service { String value() default \"\"; }",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "demo/ImportEscapeKind.java", """
            package demo;
            import ja\\u0076a.util.List;
            import org.springframework.stereotype.Component;
            @Component
            @org.springframework.stereotype.Service
            public class ImportEscapeKind {
              List<String> items;
            }
            """,
        "demo/Consumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class Consumer {
              @Autowired public Consumer(ImportEscapeKind bean) { }
            }
            """));
    System.setProperty(FLAG, "false");
    SourceMetadataScannerState.BeanCandidate bean =
        new SourceMetadataScanner(context)
            .beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(candidate -> candidate.candidateId().equals("demo.ImportEscapeKind"))
        .findFirst().orElseThrow();
    assertEquals("Service", bean.kind(),
        "the facts-gated consult admits the import-position escape: " + bean);
    assertTrue(bean.kindAbstention().present(),
        "the blanket detector still fires - the inherited over-decline: "
            + bean);
    SemanticCallFacts.Fact fact = injectionFact(context, "demo.Consumer");
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, fact.certainty(),
        "the over-declined candidate still caps the fact: " + fact);
    assertEquals("kind_mirror_unattributed",
        attribute(fact, "javacKindAbstention"), fact.evidence().toString());
  }

  @Test
  void precedenceCertainKindStillAbstains()
      throws IOException {
    // The probe is DELIBERATELY COARSER than a would-the-answer-differ
    // predicate, pinned on the no-lost-information shape: the dropped
    // spelling ranks BELOW the answering name, so the kind answer is
    // certain - yet the consult was blind and the candidate abstains,
    // never re-deriving precedence from the same blind view it is
    // declining. (The same-name shape - a simple and a qualified
    // spelling of ONE annotation type - is illegal Java: duplicate
    // annotations are compile errors under any spelling; the shape is
    // unconstructible, receipted in the plan.)
    AnalysisContext context = springContext("escape-kind-precedence-certain", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/stereotype/Repository.java",
        "package org.springframework.stereotype;"
            + " public @interface Repository { String value() default \"\"; }",
        "demo/LowerRank.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component
            @org.springframework.stereotype.Repository
            public class LowerRank {
              int \\u0061ux = 1;
            }
            """));
    System.setProperty(FLAG, "false");
    SourceMetadataScannerState.BeanCandidate lowerRank =
        new SourceMetadataScanner(context)
            .beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(bean -> bean.candidateId().equals("demo.LowerRank"))
        .findFirst().orElseThrow();
    assertEquals("Component", lowerRank.kind(),
        "the answering name outranks the dropped one - the kind is certain: "
            + lowerRank);
    assertTrue(lowerRank.kindAbstention().present(),
        "the blind consult abstains anyway - no lost information: " + lowerRank);
  }

  @Test
  void quarkusKindAnswerSkipsTheSpringLoop()
      throws IOException {
    // KEEPER: the Quarkus list answered the kind - the Spring
    // precedence loop never ran, so the escape-dropped qualified
    // Service in the same block voices NOTHING.
    AnalysisContext context = context(
        "escape-kind-quarkus", AnalysisContext.Framework.QUARKUS, Map.of(
            "jakarta/enterprise/context/ApplicationScoped.java",
            "package jakarta.enterprise.context;"
                + " public @interface ApplicationScoped {}",
            "org/springframework/stereotype/Service.java",
            "package org.springframework.stereotype;"
                + " public @interface Service { String value() default \"\"; }",
            "demo/QuarkusKind.java", """
                package demo;
                import jakarta.enterprise.context.ApplicationScoped;
                @ApplicationScoped
                @org.springframework.stereotype.Service
                public class QuarkusKind {
                  int \\u0061ux = 1;
                }
                """),
        List.of());
    System.setProperty(FLAG, "false");
    SourceMetadataScannerState.BeanCandidate bean =
        new SourceMetadataScanner(context)
            .beanCandidates(AnalysisContext.Framework.QUARKUS).stream()
        .filter(candidate -> candidate.candidateId().equals("demo.QuarkusKind"))
        .findFirst().orElseThrow();
    assertEquals("ApplicationScoped", bean.kind(),
        "the Quarkus list answered the kind: " + bean);
    assertFalse(bean.kindAbstention().present(),
        "the Spring loop never ran - no voice: " + bean);
  }

  /**
   * F3 (CR 5068339293): an escape-declined qualified @Primary must
   * keep its candidate in the primary set - the primary decision
   * never silently omits a candidate the source declares primary.
   * The injection names BOTH candidates (non-DEFINITE, the
   * multi-primary selection), never B alone; the escape-free control
   * keeps both; the PROVEN-shadow control (a same-CU type named org
   * binding the qualified root, escape-free) still declines A - the
   * probe never keeps a proven-shadowed primary.
   */
  @Tag("sootup")
  @Test
  void escapeDeclinedQualifiedPrimaryKeepsBothCandidates()
      throws IOException {
    java.util.Map<String, String> files = new java.util.LinkedHashMap<>();
    files.put("org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}");
    files.put("org/springframework/context/annotation/Primary.java",
        "package org.springframework.context.annotation; public @interface Primary {}");
    files.put("org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation; public @interface Autowired {}");
    files.put("demo/Widget.java", "package demo; public class Widget { }");
    files.put("demo/A.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component
        @org.springframework.context.annotation.Primary
        public class A extends Widget {
          int \\u0061ux = 1;
        }
        """);
    files.put("demo/B.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.context.annotation.Primary;
        @Component @Primary
        public class B extends Widget { }
        """);
    files.put("demo/Consumer.java", """
        package demo;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired Widget widget;
          public void run() { widget.toString(); }
        }
        """);
    SemanticCallFacts facts =
        new JavaAnalysisAdapter().analyze(springContext("r14-primary-escape", files));
    List<SemanticCallFacts.Fact> primaryFacts = facts.frameworkFacts().stream()
        .filter(f -> f.relationshipType().equals("dependency_injection"))
        .filter(f -> f.caller().contains("widget"))
        .toList();
    assertTrue(primaryFacts.stream().noneMatch(
            f -> f.certainty() == SemanticCallFacts.Certainty.DEFINITE),
        "the multi-primary selection is non-DEFINITE: " + primaryFacts);
    List<String> named = primaryFacts.stream()
        .map(f -> f.callee())
        .sorted()
        .toList();
    assertTrue(named.stream().anyMatch(c -> c.startsWith("demo.A"))
            && named.stream().anyMatch(c -> c.startsWith("demo.B")),
        "BOTH primary candidates are named - never B alone: " + named);

    java.util.Map<String, String> controlFiles = new java.util.LinkedHashMap<>(files);
    controlFiles.put("demo/A.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component
        @org.springframework.context.annotation.Primary
        public class A extends Widget { }
        """);
    SemanticCallFacts control = new JavaAnalysisAdapter()
        .analyze(springContext("r14-primary-control", controlFiles));
    List<String> controlNamed = control.frameworkFacts().stream()
        .filter(f -> f.relationshipType().equals("dependency_injection"))
        .filter(f -> f.caller().contains("widget"))
        .map(f -> f.callee())
        .sorted()
        .toList();
    assertTrue(controlNamed.stream().anyMatch(c -> c.startsWith("demo.A"))
            && controlNamed.stream().anyMatch(c -> c.startsWith("demo.B")),
        "the escape-free control keeps both: " + controlNamed);

    java.util.Map<String, String> provenFiles = new java.util.LinkedHashMap<>();
    provenFiles.put("org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}");
    provenFiles.put("org/springframework/context/annotation/Primary.java",
        "package org.springframework.context.annotation; public @interface Primary {}");
    provenFiles.put("org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation; public @interface Autowired {}");
    provenFiles.put("demo/Widget.java", "package demo; public class Widget { }");
    provenFiles.put("demo/A.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component
        @org.springframework.context.annotation.Primary
        public class A extends Widget { }
        class org { }
        """);
    provenFiles.put("demo/B.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.context.annotation.Primary;
        @Component @Primary
        public class B extends Widget { }
        """);
    provenFiles.put("demo/Consumer.java", """
        package demo;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired Widget widget;
          public void run() { widget.toString(); }
        }
        """);
    SemanticCallFacts proven = new JavaAnalysisAdapter()
        .analyze(springContext("r14-primary-proven", provenFiles));
    List<String> provenNamed = proven.frameworkFacts().stream()
        .filter(f -> f.relationshipType().equals("dependency_injection"))
        .filter(f -> f.caller().contains("widget"))
        .map(f -> f.callee())
        .sorted()
        .toList();
    assertTrue(provenNamed.stream().noneMatch(c -> c.startsWith("demo.A")),
        "the PROVEN shadow (a same-CU type named org binding the qualified "
            + "root) still declines A - the probe never keeps a "
            + "proven-shadowed primary: " + provenNamed);
    assertTrue(proven.frameworkFacts().stream()
            .flatMap(item -> item.evidence().stream())
            .anyMatch(evidence -> "2".equals(
                String.valueOf(evidence.attributes().get("candidateCount")))),
        "A REMAINS a candidate (candidateCount=2 - only its primary "
            + "status is declined, the shadow never drops the bean): "
            + proven.frameworkFacts());
  }

  // ------------------------------------------------------------------
  // Helpers
  // ------------------------------------------------------------------

  private SemanticCallFacts.Fact injectionFact(
      AnalysisContext context, String owner) {
    List<SemanticCallFacts.Fact> matches = facts(context, owner,
        "dependency_injection");
    assertFalse(matches.isEmpty(), "no injection fact for " + owner);
    return matches.get(0);
  }

  private List<SemanticCallFacts.Fact> facts(
      AnalysisContext context, String owner, String relationship) {
    // Issue #209 rider (PLAN-209 §3.4): owner-exact ANCHORED matching —
    // the injection caller is "prefix:injection:owner#member(type)"
    // and the callee "owner#<init>"/"owner#method", so the anchors
    // (":" before, "#" after) match the owner exactly where plain
    // contains() also matched demo.Owner2.
    return new JavaAnalysisAdapter().analyze(context).frameworkFacts()
        .stream()
        .filter(item -> item.relationshipType().equals(relationship))
        .filter(item -> item.callee().startsWith(owner + "#")
            || item.caller().contains(":" + owner + "#"))
        .toList();
  }

  private static String attribute(SemanticCallFacts.Fact fact, String key) {
    if (fact == null) {
      return null;
    }
    return fact.evidence().stream()
        .filter(item -> item.attributes().containsKey(key))
        .map(item -> item.attributes().get(key))
        .findFirst().orElse(null);
  }

  private AnalysisContext springContext(String id, Map<String, String> files)
      throws IOException {
    return context(id, AnalysisContext.Framework.SPRING_BOOT, files, List.of());
  }

  private AnalysisContext context(
      String id, AnalysisContext.Framework framework,
      Map<String, String> files,
      List<AnalysisContext.BindingCandidateMetadata> rows)
      throws IOException {
    Path root = temp.resolve(id);
    Path sourceRoot = root.resolve("src/main/java");
    for (Map.Entry<String, String> entry : files.entrySet()) {
      Path file = sourceRoot.resolve(entry.getKey());
      Files.createDirectories(file.getParent());
      Files.writeString(file, entry.getValue());
    }
    return AnalysisContext.builder()
        .id(id)
        .framework(framework)
        .frameworkVersion(
            framework == AnalysisContext.Framework.SPRING_BOOT ? "3.4.0" : "3.40.1")
        .fixtureId("javac-qualifier-decline-authority-test")
        .javaRelease(framework == AnalysisContext.Framework.SPRING_BOOT ? 17 : 21)
        .repositoryRoot(root)
        .applicationClasses(Files.createDirectories(root.resolve("classes")))
        .selectedProfile("test")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .frameworkBindingMetadata(new AnalysisContext.FrameworkBindingMetadata(
            "0.1.0", rows, List.of(), List.of()))
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            framework == AnalysisContext.Framework.QUARKUS
                ? "quarkus-cdi-annotations" : "spring-bean-annotations",
            "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED,
            "src/main/java"))
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
  }
}
