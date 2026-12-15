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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.Isolated;

/**
 * Issue #217: a sentinel-bearing qualifier mirror (javac's
 * {@code <error>} string for an unresolved constant — QUOTED, so
 * {@code renderIsUsable} alone cannot catch it) must never render as a
 * production qualifier family. Every arm of the qualifier seam
 * (bean class-level block, constructor annotations, constructor
 * parameters, field sites, method sites — and both internal render
 * arms: the occurrence-paired {@code mirrorCanReplace} chain and the
 * remaining-mirrors pure-index-correction loop) declines the whole
 * site, fail closed, through the existing
 * {@code qualifier_mirror_unattributed} plumbing — no textual
 * re-guess, no fabricated {@code Qualifier:<error>} /
 * {@code Named:<error>} / {@code Resource:<error>} family, and the
 * conservative boundary (a literal {@code "<error>"} value) abstains
 * too (the CR-1 disposition, pinned on the values seam by PR #216).
 *
 * <p>The decline reuses the #197 slice-1 machinery unchanged, so the
 * fact-level arms (certainty capped at UNRESOLVED, the
 * {@code javacQualifierAbstention} attribute family, the aggregated
 * parameter-index identity) are exercised end to end here for the new
 * trigger.
 *
 * <p>Same-thread and {@link Isolated isolated}: the class writes the
 * {@code flpath.java.symbolindex} flag, which production scan code
 * reads.
 */
@Isolated
@Execution(ExecutionMode.SAME_THREAD)
class JavacQualifierSentinelTest {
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
  // Arm 1: bean class-level block (six-family table, guarded Spring
  // arm). @Qualifier(MISSING) — javac records the unresolved constant
  // as the quoted sentinel String; the seam must decline the site.
  // ------------------------------------------------------------------

  @Test
  void beanSiteSentinelDeclinesFailClosed() throws IOException {
    AnalysisContext context = springContext("sentinel-bean", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Qualifier.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Qualifier { String value() default \"\"; }",
        "demo/SentinelBean.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Qualifier;
            @Component @Qualifier(MISSING) public class SentinelBean { }
            """));
    System.setProperty(FLAG, "true");
    SourceMetadataScannerState.BeanCandidate on = new SourceMetadataScanner(
        context).beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(bean -> bean.candidateId().equals("demo.SentinelBean"))
        .findFirst().orElseThrow();
    // Never the fabricated sentinel family — and never a guessed value:
    // the whole requested set declines (fail closed).
    assertTrue(on.qualifiers().isEmpty(),
        "a sentinel-bearing bean site must decline to an empty requested"
            + " set: " + on.qualifiers());
    assertFalse(on.qualifiers().contains("Qualifier:<error>"),
        "the <error> sentinel must never render as a family: "
            + on.qualifiers());
    // The decline carries the evidence the matching side caps on
    // (PR #215), reusing the slice-1 family verbatim.
    assertTrue(on.qualifierAbstention().present(),
        "the bean-site decline carries evidence: " + on);
    assertEquals("qualifier_mirror_unattributed",
        on.qualifierAbstention().code());
  }

  // ------------------------------------------------------------------
  // Arm 2: constructor-parameter site, plus the end-to-end fact — the
  // fabricated family would today feed Spring matching; the decline
  // must cap the fact at UNRESOLVED with the aggregated identity.
  // ------------------------------------------------------------------

  @Test
  void parameterSiteSentinelDeclinesFailClosed() throws IOException {
    AnalysisContext context = springContext("sentinel-param", Map.of(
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
            public class Greeter { }
            """,
        "demo/SentinelParam.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            import org.springframework.beans.factory.annotation.Qualifier;
            @Component public class SentinelParam {
              @Autowired public SentinelParam(@Qualifier(MISSING) Greeter greeter) { }
            }
            """));
    System.setProperty(FLAG, "true");
    SourceMetadataScanner scanner = new SourceMetadataScanner(context);
    SourceMetadataScannerState.InjectionPoint on = scanner
        .injectionPoints(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(point -> point.ownerType().equals("demo.SentinelParam"))
        .findFirst().orElseThrow();
    assertTrue(on.parameters().get(0).qualifiers().isEmpty(),
        "a sentinel-bearing parameter site must decline to an empty"
            + " requested set: " + on.parameters());
    assertFalse(on.parameters().get(0).qualifiers().contains("Qualifier:<error>"),
        "the <error> sentinel must never render as a family: "
            + on.parameters());
    assertTrue(on.qualifierAbstention().present(),
        "the parameter-site decline carries evidence on the point: " + on);
    assertEquals("qualifier_mirror_unattributed",
        on.qualifierAbstention().code());
    // Issue #209 rider: the aggregated identity carries the declined
    // parameter index.
    assertEquals("demo.SentinelParam#SentinelParam(1)[0]",
        on.qualifierAbstention().member());
    // End to end: no wrong fact built on the silent sentinel family.
    SemanticCallFacts.Fact fact = injectionFact(context, "demo.SentinelParam");
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, fact.certainty(),
        fact.toString());
    assertEquals("qualifier_mirror_unattributed",
        attribute(fact, "javacQualifierAbstention"), fact.evidence().toString());
    assertEquals("demo.SentinelParam#SentinelParam(1)[0]",
        attribute(fact, "javacQualifierAbstentionMember"),
        fact.evidence().toString());
  }

  // ------------------------------------------------------------------
  // Arm 3: constructor-annotations site (the member-level arm).
  // ------------------------------------------------------------------

  @Test
  void constructorSiteSentinelDeclines() throws IOException {
    AnalysisContext context = springContext("sentinel-ctor", Map.of(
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
            public class Greeter { }
            """,
        "demo/SentinelCtor.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            import org.springframework.beans.factory.annotation.Qualifier;
            @Component public class SentinelCtor {
              @Autowired @Qualifier(MISSING)
              public SentinelCtor(Greeter greeter) { }
            }
            """));
    System.setProperty(FLAG, "true");
    SourceMetadataScannerState.InjectionPoint on = new SourceMetadataScanner(
        context).injectionPoints(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(point -> point.ownerType().equals("demo.SentinelCtor"))
        .findFirst().orElseThrow();
    assertTrue(on.qualifiers().isEmpty(),
        "a sentinel-bearing constructor site must decline the member-level"
            + " requested set: " + on.qualifiers());
    assertFalse(on.qualifiers().contains("Qualifier:<error>"),
        "the <error> sentinel must never render as a family: "
            + on.qualifiers());
    assertTrue(on.qualifierAbstention().present(),
        "the constructor-site decline carries evidence: " + on);
    assertEquals("qualifier_mirror_unattributed",
        on.qualifierAbstention().code());
    assertEquals("demo.SentinelCtor#SentinelCtor(1)",
        on.qualifierAbstention().member());
  }

  // ------------------------------------------------------------------
  // Arm 4: field site, Resource family arm (@Resource(name = MISSING)
  // renders Resource:<error> today).
  // ------------------------------------------------------------------

  @Test
  void fieldSiteSentinelDeclines() throws IOException {
    AnalysisContext context = springContext("sentinel-field", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "jakarta/annotation/Resource.java",
        "package jakarta.annotation; public @interface Resource"
            + " { String name() default \"\"; }",
        "demo/SentinelField.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import jakarta.annotation.Resource;
            @Component public class SentinelField {
              @Resource(name = MISSING) private String dep;
            }
            """));
    System.setProperty(FLAG, "true");
    SourceMetadataScannerState.InjectionPoint on = new SourceMetadataScanner(
        context).injectionPoints(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(point -> point.ownerType().equals("demo.SentinelField")
            && point.kind().equals("field"))
        .findFirst().orElseThrow();
    assertTrue(on.parameters().get(0).qualifiers().isEmpty(),
        "a sentinel-bearing field site must decline to an empty requested"
            + " set: " + on.parameters());
    assertFalse(on.parameters().get(0).qualifiers().contains("Resource:<error>"),
        "the Resource render arm must never fabricate the sentinel: "
            + on.parameters());
    assertTrue(on.qualifierAbstention().present(),
        "the field-site decline carries evidence: " + on);
    assertEquals("qualifier_mirror_unattributed",
        on.qualifierAbstention().code());
  }

  // ------------------------------------------------------------------
  // Arm 5: method site, member-level injectionQualifiers arm
  // (@Autowired @Named(MISSING) on the method — the Named render arm).
  // ------------------------------------------------------------------

  @Test
  void methodSiteSentinelDeclines() throws IOException {
    AnalysisContext context = springContext("sentinel-method", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "jakarta/inject/Named.java",
        "package jakarta.inject; public @interface Named"
            + " { String value() default \"\"; }",
        "demo/Greeter.java", """
            package demo;
            public class Greeter { }
            """,
        "demo/SentinelMethod.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            import jakarta.inject.Named;
            @Component public class SentinelMethod {
              @Autowired @Named(MISSING)
              public void inject(Greeter greeter) { }
            }
            """));
    System.setProperty(FLAG, "true");
    SourceMetadataScannerState.InjectionPoint on = new SourceMetadataScanner(
        context).injectionPoints(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(point -> point.ownerType().equals("demo.SentinelMethod")
            && point.kind().equals("method"))
        .findFirst().orElseThrow();
    assertTrue(on.qualifiers().isEmpty(),
        "a sentinel-bearing method site must decline the member-level"
            + " requested set: " + on.qualifiers());
    assertFalse(on.qualifiers().contains("Named:<error>"),
        "the Named render arm must never fabricate the sentinel: "
            + on.qualifiers());
    assertTrue(on.qualifierAbstention().present(),
        "the method-site decline carries evidence: " + on);
    assertEquals("qualifier_mirror_unattributed",
        on.qualifierAbstention().code());
  }

  // ------------------------------------------------------------------
  // The conservative boundary (CR-1 disposition): a LITERAL "<error>"
  // string value fabricates the same family today and abstains too.
  // ------------------------------------------------------------------

  @Test
  void literalErrorBoundaryDeclines() throws IOException {
    AnalysisContext context = springContext("sentinel-literal", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Qualifier.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Qualifier { String value() default \"\"; }",
        "demo/LiteralBean.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Qualifier;
            @Component @Qualifier("<error>") public class LiteralBean { }
            """));
    System.setProperty(FLAG, "true");
    SourceMetadataScannerState.BeanCandidate on = new SourceMetadataScanner(
        context).beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(bean -> bean.candidateId().equals("demo.LiteralBean"))
        .findFirst().orElseThrow();
    // A literal "<error>" is indistinguishable from the sentinel by
    // render — the values-seam CR-1 boundary abstains, and the
    // qualifier seam shares it.
    assertTrue(on.qualifiers().isEmpty(),
        "the literal-<error> boundary must abstain on the seam: "
            + on.qualifiers());
    assertFalse(on.qualifiers().contains("Qualifier:<error>"),
        "the literal boundary must never render as a family: "
            + on.qualifiers());
    assertTrue(on.qualifierAbstention().present(),
        "the boundary decline carries evidence: " + on);
  }

  // ------------------------------------------------------------------
  // Arm 6: producer method site (review round 1, finding 1) — the
  // producer method-level decline is RE-IDENTIFIED on the producer
  // method with its known arity, a consumption behavior no other arm
  // shares.
  // ------------------------------------------------------------------

  @Test
  void producerMethodSentinelDeclinesFailClosed() throws IOException {
    AnalysisContext context = springContext("sentinel-producer", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/context/annotation/Bean.java",
        "package org.springframework.context.annotation;"
            + " public @interface Bean {}",
        "org/springframework/beans/factory/annotation/Qualifier.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Qualifier { String value() default \"\"; }",
        "demo/Config.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.context.annotation.Bean;
            import org.springframework.beans.factory.annotation.Qualifier;
            @Component public class Config {
              @Bean @Qualifier(MISSING) public Greeter greeter() { return null; }
            }
            """,
        "demo/Greeter.java", """
            package demo;
            public class Greeter { }
            """));
    System.setProperty(FLAG, "true");
    SourceMetadataScannerState.BeanCandidate on = new SourceMetadataScanner(
        context).beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(bean -> bean.producer()
            && bean.candidateId().contains("Config"))
        .findFirst().orElseThrow();
    assertTrue(on.qualifiers().isEmpty(),
        "a sentinel-bearing producer method must decline the producer's"
            + " requested set: " + on.qualifiers());
    assertFalse(on.qualifiers().contains("Qualifier:<error>"),
        "the producer arm must never fabricate the sentinel: "
            + on.qualifiers());
    assertTrue(on.qualifierAbstention().present(),
        "the producer decline carries evidence: " + on);
    assertEquals("qualifier_mirror_unattributed",
        on.qualifierAbstention().code());
    // The producer method-level decline is re-identified on the method
    // with its KNOWN arity (the producerQualifiers spelling).
    assertEquals("demo.Config#greeter(0)", on.qualifierAbstention().member());
  }

  // ------------------------------------------------------------------
  // Whole-site pin (review round 1, finding 2): the seam's contract is
  // ONE correlation verdict per block — a sentinel-bearing mirror
  // anywhere in the block declines the whole requested set, clean
  // siblings included (the disclosed over-approximation).
  // ------------------------------------------------------------------

  @Test
  void mixedCleanAndSentinelBlockDeclinesWholeSite() throws IOException {
    AnalysisContext context = springContext("sentinel-mixed", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Qualifier.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Qualifier { String value() default \"\"; }",
        "jakarta/inject/Named.java",
        "package jakarta.inject; public @interface Named"
            + " { String value() default \"\"; }",
        "demo/MixedBean.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Qualifier;
            import jakarta.inject.Named;
            @Component @Qualifier("c") @Named(MISSING) public class MixedBean { }
            """));
    System.setProperty(FLAG, "true");
    SourceMetadataScannerState.BeanCandidate on = new SourceMetadataScanner(
        context).beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(bean -> bean.candidateId().equals("demo.MixedBean"))
        .findFirst().orElseThrow();
    // BOTH families are absent: the clean sibling does not survive the
    // whole-site decline (pinning the single-verdict contract).
    assertTrue(on.qualifiers().isEmpty(),
        "the whole-site decline removes the clean sibling too"
            + " (one verdict per block): " + on.qualifiers());
    assertFalse(on.qualifiers().contains("Qualifier:c"),
        "the clean sibling must not survive next to a sentinel: "
            + on.qualifiers());
    assertFalse(on.qualifiers().contains("Qualifier:<error>"),
        "the sentinel must never render: " + on.qualifiers());
    assertTrue(on.qualifierAbstention().present(),
        "the whole-site decline carries evidence: " + on);
  }

  // ------------------------------------------------------------------
  // Quarkus arm (plan-review round 2, finding 3): the gate is
  // framework-agnostic at the one choke point, but the seam serves two
  // parameterizations (guarded/cdi) — pin the QUARKUS one, and that the
  // Named: enrichment (which lives inside the qualifiers()-succeeded
  // .map) stays unreachable on a declined result.
  // ------------------------------------------------------------------

  @Test
  void quarkusFieldSentinelDeclinesFailClosed() throws IOException {
    AnalysisContext context = context(
        "sentinel-quarkus", AnalysisContext.Framework.QUARKUS, Map.of(
            "jakarta/enterprise/context/ApplicationScoped.java",
            "package jakarta.enterprise.context;"
                + " public @interface ApplicationScoped {}",
            "jakarta/inject/Inject.java",
            "package jakarta.inject; public @interface Inject {}",
            "jakarta/inject/Named.java",
            "package jakarta.inject; public @interface Named"
                + " { String value() default \"\"; }",
            "demo/SentinelQuarkus.java", """
                package demo;
                import jakarta.enterprise.context.ApplicationScoped;
                import jakarta.inject.Inject;
                import jakarta.inject.Named;
                @ApplicationScoped public class SentinelQuarkus {
                  @Inject @Named(MISSING) private Greeter greeter;
                }
                """,
            "demo/Greeter.java", """
                package demo;
                public class Greeter { }
                """),
        List.of());
    System.setProperty(FLAG, "true");
    SourceMetadataScannerState.InjectionPoint on = new SourceMetadataScanner(
        context).injectionPoints(AnalysisContext.Framework.QUARKUS).stream()
        .filter(point -> point.ownerType().equals("demo.SentinelQuarkus")
            && point.kind().equals("field"))
        .findFirst().orElseThrow();
    assertTrue(on.parameters().get(0).qualifiers().isEmpty(),
        "a sentinel-bearing Quarkus field site must decline to an empty"
            + " requested set: " + on.parameters());
    assertFalse(on.parameters().get(0).qualifiers().contains("Named:<error>"),
        "the cdi/Named arm must never fabricate the sentinel: "
            + on.parameters());
    assertFalse(on.qualifiers().contains("Named:greeter"),
        "the Named: enrichment must stay unreachable on the declined"
            + " result: " + on.qualifiers());
    assertTrue(on.qualifierAbstention().present(),
        "the Quarkus field-site decline carries evidence: " + on);
    assertEquals("qualifier_mirror_unattributed",
        on.qualifierAbstention().code());
  }

  // ------------------------------------------------------------------
  // Control cells (green by construction, the RESOLUTION-202
  // findings-2 precedent): the opt-out golden and the no-decline arm.
  // ------------------------------------------------------------------

  @Test
  void sentinelFlagOffKeepsTheTextualGolden() throws IOException {
    AnalysisContext context = springContext("sentinel-bean-off", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Qualifier.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Qualifier { String value() default \"\"; }",
        "demo/SentinelBeanOff.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Qualifier;
            @Component @Qualifier(MISSING) public class SentinelBeanOff { }
            """));
    System.setProperty(FLAG, "false"); // opt-out golden (#66)
    SourceMetadataScannerState.BeanCandidate off = new SourceMetadataScanner(
        context).beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(bean -> bean.candidateId().equals("demo.SentinelBeanOff"))
        .findFirst().orElseThrow();
    // Flag-off: the textual path answers from the source spelling — the
    // documented textual golden; no javac abstention is constructed.
    assertTrue(off.qualifiers().contains("Qualifier:MISSING"),
        "the flag-off golden keeps the textual spelling: "
            + off.qualifiers());
    assertFalse(off.qualifierAbstention().present(),
        "flag-off constructs no abstention evidence: " + off);
  }

  @Test
  void plainQualifierSiteIsUnchangedFlagOn() throws IOException {
    AnalysisContext context = springContext("sentinel-control", Map.of(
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
    // The gate declines nothing it should not: a clean value-bearing
    // mirror answers exactly as before.
    assertEquals(List.of("Qualifier:c"), on.parameters().get(0).qualifiers(),
        "the no-decline control is unchanged: " + on.parameters());
    assertFalse(on.qualifierAbstention().present(),
        "no decline, no evidence: " + on);
    assertNull(attribute(injectionFact(context, "demo.Plain"),
        "javacQualifierAbstention"));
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
    // Owner-exact ANCHORED matching (PLAN-209 §3.4 rider): "demo.Plain"
    // must not match "demo.Plain2".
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
        .fixtureId("javac-qualifier-sentinel-test")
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

  private AnalysisContext springContext(String id, Map<String, String> files)
      throws IOException {
    return context(id, AnalysisContext.Framework.SPRING_BOOT, files, List.of());
  }
}
