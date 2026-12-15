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
import org.junit.jupiter.api.BeforeEach;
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
 * textual answer, so the opt-out golden (#66) stays non-vacuous.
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
