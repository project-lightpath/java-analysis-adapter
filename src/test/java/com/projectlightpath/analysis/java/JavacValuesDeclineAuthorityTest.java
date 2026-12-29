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
 * Issue #202 slice 2: the values seam's DECLINE is authoritative. When
 * {@link JavacFrameworkAnnotationValues} declines a bean-candidate
 * values question while holding a unique, value-bearing mirror that the
 * textual occurrence set cannot denote (the CONFLICT: a JLS 3.3
 * unicode-escape-spelled name, or a nested same-simple-name occurrence
 * that the textual union over-includes), the callers must not erase the
 * decline with a textual re-guess — the site fails closed with
 * {@code profile_mirror_unattributed} /
 * {@code condition_mirror_unattributed} evidence (the {@code values_*}
 * family, the {@code qualifier_*} precedent from PR #200), and the
 * certainty ladder caps at UNRESOLVED on BOTH the injection lane and
 * the proxy lane: emptied values would otherwise DISPEL the
 * profile/condition uncertainty and fabricate a DEFINITE.
 *
 * <p>Non-conflict declines (no mirror — the flag-off path, index
 * misses; value-less mirrors over unresolved types; unusable renders)
 * keep the textual re-guess and are pinned green by the migration
 * suite; the conflict-conditioning is what keeps flag-off
 * byte-identical (PLAN-202 §2/§9).
 * The WHOLESALE-decline trigger RUNS on both lanes (the degradation
 * lane's own mechanism — with the index off the mirror reads silent,
 * so the per-row decline fires MORE easily, never less; the flag-off
 * golden cells pin the lane).
 *
 * <p>Same-thread and {@link Isolated isolated}: the class writes the
 * {@code flpath.java.symbolindex} flag, which production scan code
 * reads.
 */
@Isolated
@Execution(ExecutionMode.SAME_THREAD)
class JavacValuesDeclineAuthorityTest {
  /** Opt-out flag: defaults ON since #66; "false" pins the textual path. */
  private static final String FLAG = "flpath.java.symbolindex";

  @TempDir Path temp;

  @AfterEach
  void clearFlag() {
    System.clearProperty(FLAG);
  }

  // ------------------------------------------------------------------
  // Cell 1: escape-spelled @Profile at the bean class level — the
  // decline carries its own evidence (today the same shape is
  // qualifier-capped by slice 1; the values seam stays silent).
  // ------------------------------------------------------------------

  @Tag("sootup")
  @Test
  void profileEscapeDeclineIsFailClosedWithAbstentionEvidence()
      throws IOException {
    AnalysisContext context = springContext("escape-profile", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/context/annotation/Profile.java",
        "package org.springframework.context.annotation;"
            + " public @interface Profile { String[] value() default {}; }",
        "demo/EscapedProfile.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.context.annotation.Profile;
            @Component @Profil\\u0065("prod") public class EscapedProfile { }
            """,
        // The consumer makes the candidate-side decline observable at
        // the fact level: the injection fact's candidate evidence
        // carries the abstention under its own keys (the slice-1
        // bean-cell precedent).
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "demo/Consumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class Consumer {
              @Autowired public Consumer(EscapedProfile bean) { }
            }
            """),
        List.of());
    System.setProperty(FLAG, "true");
    SourceMetadataScannerState.BeanCandidate on = new SourceMetadataScanner(
        context).beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(bean -> bean.candidateId().equals("demo.EscapedProfile"))
        .findFirst().orElseThrow();
    // Issue #209 slice 3: the conflict mirror HOLDS the true value, so
    // the seam answers from it — the escape spelling is recovered from
    // the mirror and no values abstention is constructed. The
    // observable delta of the flip is the recovered value itself.
    assertEquals(List.of("prod"), on.profiles(),
        "the escape-spelled conflict answers from the mirror: "
            + on.profiles());
    assertFalse(on.profileAbstention().present(),
        "a provable conflict constructs no values abstention: " + on);
    assertFalse(on.conditionAbstention().present(), on.toString());
    // End to end: the escape shape stays capped by the CO-FIRING
    // qualifier decline (slice 1) — the values seam no longer adds its
    // own evidence on top.
    SemanticCallFacts.Fact fact = injectionFact(context, "demo.EscapedProfile");
    assertEquals("qualifier_mirror_unattributed",
        attribute(fact, "javacQualifierAbstention"), fact.evidence().toString());
    assertNull(attribute(fact, "javacProfileAbstention"),
        fact.evidence().toString());
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, fact.certainty(),
        fact.toString());
  }

  // ------------------------------------------------------------------
  // Cell 2: the flag-off opt-out golden — the textual pipeline is
  // escape-blind, so profiles stay empty, but no evidence is ever
  // constructed with the flag off.
  // ------------------------------------------------------------------

  @Test
  void profileEscapeDeclineFlagOffKeepsTheTextualGolden() throws IOException {
    AnalysisContext context = springContext("escape-profile-off", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/context/annotation/Profile.java",
        "package org.springframework.context.annotation;"
            + " public @interface Profile { String[] value() default {}; }",
        "demo/EscapedProfileOff.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.context.annotation.Profile;
            @Component @Profil\\u0065("prod") public class EscapedProfileOff { }
            """),
        List.of());
    System.setProperty(FLAG, "false"); // opt-out golden (#66)
    SourceMetadataScannerState.BeanCandidate off = new SourceMetadataScanner(
        context).beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(bean -> bean.candidateId().equals("demo.EscapedProfileOff"))
        .findFirst().orElseThrow();
    // Flag-off: the textual capture is blind to the escape spelling, so
    // the (missed) golden is the empty profile list; no javac
    // abstention is constructed with the flag off.
    assertTrue(off.profiles().isEmpty(),
        "the flag-off golden keeps the textual answer: " + off.profiles());
    assertFalse(off.profileAbstention().present(),
        "flag-off constructs no abstention evidence: " + off);
  }

  // ------------------------------------------------------------------
  // Cell 3: the nested same-simple-name fabrication — the wrong-value
  // channel this slice retires. With an active binding row the
  // ladder's profile uncertainty is dispelled and today's fact can be
  // DEFINITE with the FABRICATED "inner" value in its evidence; the
  // flip drops the fabrication and caps at UNRESOLVED.
  // ------------------------------------------------------------------

  @Tag("sootup")
  @Test
  void nestedProfileConflictRecoversTheTrueValue() throws IOException {
    AnalysisContext context = springContext("nested-definite", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/context/annotation/Profile.java",
        "package org.springframework.context.annotation;"
            + " public @interface Profile { String[] value() default {}; }",
        "demo/Greeter.java", "package demo; public interface Greeter { }",
        "demo/Wrapper.java", """
            package demo;
            import org.springframework.context.annotation.Profile;
            public @interface Wrapper { Profile value(); }
            """,
        // The nested @Profile("inner") is an ARGUMENT of @Wrapper, not
        // an annotation on the bean; the textual union fabricates it.
        "demo/WrappedBean.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.context.annotation.Profile;
            @Component @Wrapper(@Profile("inner")) @Profile("prod")
            public class WrappedBean implements Greeter { }
            """,
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "demo/Consumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class Consumer {
              @Autowired public Consumer(WrappedBean bean) { }
            }
            """),
        List.of(new AnalysisContext.BindingCandidateMetadata(
            "wrappedBean", "demo.WrappedBean", List.of(), List.of(), "bean",
            "demo.WrappedBean", null, null, List.of(), List.of(),
            true, false, false, null, null)));
    System.setProperty(FLAG, "true");
    SourceMetadataScannerState.BeanCandidate on = new SourceMetadataScanner(
        context).beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(bean -> bean.candidateId().equals("demo.WrappedBean"))
        .findFirst().orElseThrow();
    // Issue #209 slice 3: the conflict mirror HOLDS the true value —
    // "prod" is recovered, the fabricated "inner" never enters the
    // production answer, and no values abstention is constructed.
    assertEquals(List.of("prod"), on.profiles(),
        "the provable conflict answers from the covering mirror: "
            + on.profiles());
    assertFalse(on.profileAbstention().present(),
        "a provable conflict constructs no values abstention: " + on);
    // End to end: with an active binding row the profile uncertainty
    // is GENUINELY resolved by the TRUE value (profiles known,
    // metadata confirms activity) — the recovered-fact outcome
    // (DEFINITE on the true value), never the slice-2 emptied-list
    // DEFINITE this cell used to guard against.
    SemanticCallFacts.Fact fact = injectionFact(context, "demo.Consumer");
    assertEquals(SemanticCallFacts.Certainty.DEFINITE, fact.certainty(),
        "a mirror-answered true value with an active binding row is the "
            + "recovered fact, not a fabrication: " + fact);
    assertNull(attribute(fact, "javacProfileAbstention"),
        fact.evidence().toString());
  }

  // ------------------------------------------------------------------
  // Cell 4: escape-spelled condition name — the presence gate consults
  // the mirror (today the name is silently skipped; javac knows the
  // condition exists).
  // ------------------------------------------------------------------

  @Tag("sootup")
  @Test
  void conditionEscapeDeclineCarriesAbstentionEvidence() throws IOException {
    AnalysisContext context = springContext("escape-condition", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/boot/autoconfigure/condition/ConditionalOnProperty.java",
        "package org.springframework.boot.autoconfigure.condition;"
            + " public @interface ConditionalOnProperty { String name() default \"\"; }",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "demo/EscapedCond.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
            @Component @ConditionalOnPropert\\u0079(name = "x")
            public class EscapedCond { }
            """,
        "demo/CondConsumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class CondConsumer {
              @Autowired public CondConsumer(EscapedCond bean) { }
            }
            """),
        List.of());
    System.setProperty(FLAG, "true");
    SourceMetadataScannerState.BeanCandidate on = new SourceMetadataScanner(
        context).beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(bean -> bean.candidateId().equals("demo.EscapedCond"))
        .findFirst().orElseThrow();
    // Issue #209 slice 3: the mirror knows the condition annotation is
    // present and holds its values, so the conflict answers from it —
    // the real condition string is recovered and no values abstention
    // is constructed (slice 2 failed this shape closed).
    assertEquals(
        List.of("@org.springframework.boot.autoconfigure.condition"
            + ".ConditionalOnProperty(name=\"x\")"),
        on.conditions(),
        "the escape-spelled condition conflict answers from the mirror: "
            + on.conditions());
    assertFalse(on.conditionAbstention().present(),
        "a provable conflict constructs no values abstention: " + on);
    assertFalse(on.profileAbstention().present(), on.toString());
    // End to end: the escape shape stays capped by the co-firing
    // qualifier decline (the other seam's cap).
    SemanticCallFacts.Fact fact = injectionFact(context, "demo.EscapedCond");
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, fact.certainty(),
        fact.toString());
    assertNull(attribute(fact, "javacConditionAbstention"),
        fact.evidence().toString());
  }

  // ------------------------------------------------------------------
  // Cell 5: the nested same-simple-name condition decline at business
  // level (the migration-suite pin edits carry the parity arms; this
  // cell pins the cap and evidence channel).
  // ------------------------------------------------------------------

  @Tag("sootup")
  @Test
  void nestedConditionDeclineIsFailClosed() throws IOException {
    AnalysisContext context = springContext("nested-condition", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/boot/autoconfigure/condition/ConditionalOnProperty.java",
        "package org.springframework.boot.autoconfigure.condition;"
            + " public @interface ConditionalOnProperty { String name() default \"\"; }",
        "demo/ConditionWrapper.java", """
            package demo;
            import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
            public @interface ConditionWrapper { ConditionalOnProperty value(); }
            """,
        "demo/WrappedConditions.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
            @Component @ConditionWrapper(@ConditionalOnProperty(name = "inner"))
            @ConditionalOnProperty(name = "real")
            public class WrappedConditions { }
            """,
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "demo/Consumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class Consumer {
              @Autowired public Consumer(WrappedConditions bean) { }
            }
            """),
        List.of());
    System.setProperty(FLAG, "true");
    SourceMetadataScannerState.BeanCandidate on = new SourceMetadataScanner(
        context).beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(bean -> bean.candidateId().equals("demo.WrappedConditions"))
        .findFirst().orElseThrow();
    // Issue #209 slice 3: the conflict mirror HOLDS the real condition
    // — the REAL condition string is recovered, the fabricated nested
    // "inner" condition never enters the answer, and no values
    // abstention is constructed.
    assertEquals(
        List.of("@org.springframework.boot.autoconfigure.condition"
            + ".ConditionalOnProperty(name=\"real\")"),
        on.conditions(),
        "the provable condition conflict answers from the mirror: "
            + on.conditions());
    assertFalse(on.conditionAbstention().present(),
        "a provable conflict constructs no values abstention: " + on);
    SemanticCallFacts.Fact fact = injectionFact(context, "demo.Consumer");
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, fact.certainty(),
        "no binding rows: the non-empty true condition set keeps the "
            + "ordinary hasConditions uncertainty: " + fact);
  }

  // ------------------------------------------------------------------
  // Cell 6: producer-site decline — the fail-close is per BLOCK: the
  // clean class block's mirror value survives the merge, the
  // method-block conflict carries the producer-method identity, and
  // the cap protects the whole candidate.
  // ------------------------------------------------------------------

  @Tag("sootup")
  @Test
  void producerSiteValuesDeclineKeepsCleanSiblingBlockUnderCap()
      throws IOException {
    AnalysisContext context = springContext("producer-decline", Map.of(
        "org/springframework/context/annotation/Configuration.java",
        "package org.springframework.context.annotation;"
            + " public @interface Configuration {}",
        "org/springframework/context/annotation/Bean.java",
        "package org.springframework.context.annotation;"
            + " public @interface Bean {}",
        "org/springframework/context/annotation/Profile.java",
        "package org.springframework.context.annotation;"
            + " public @interface Profile { String[] value() default {}; }",
        "demo/Greeter.java", "package demo; public interface Greeter { }",
        "demo/Wrapper.java", """
            package demo;
            import org.springframework.context.annotation.Profile;
            public @interface Wrapper { Profile value(); }
            """,
        "demo/Config.java", """
            package demo;
            import org.springframework.context.annotation.Configuration;
            import org.springframework.context.annotation.Bean;
            import org.springframework.context.annotation.Profile;
            @Configuration @Profile("conf") public class Config {
              @Bean @Wrapper(@Profile("inner")) @Profile("prod")
              public Greeter made() { return null; }
            }
            """,
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "demo/Consumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class Consumer {
              @Autowired public Consumer(Greeter bean) { }
            }
            """),
        List.of());
    System.setProperty(FLAG, "true");
    SourceMetadataScannerState.BeanCandidate on = new SourceMetadataScanner(
        context).beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(bean -> "made".equals(bean.producerMethod()))
        .findFirst().orElseThrow();
    // Issue #209 slice 3: the clean class block's mirror value AND the
    // method block's mirror-answered value both survive the per-block
    // merge; the fabricated "inner" never enters, and no values
    // abstention is constructed.
    assertEquals(List.of("conf", "prod"), on.profiles(),
        "both blocks' true values survive the merge: " + on);
    assertFalse(on.profileAbstention().present(),
        "a provable conflict constructs no values abstention: " + on);
    // End to end: no binding rows in the fixture — the non-empty true
    // profile set keeps the ordinary profileSelectionUnknown
    // uncertainty (rows empty): UNRESOLVED via the metadata arm, not a
    // decline cap.
    SemanticCallFacts.Fact fact = injectionFact(context, "demo.Consumer");
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, fact.certainty(),
        fact.toString());
    assertNull(attribute(fact, "javacProfileAbstention"),
        fact.evidence().toString());
  }

  // ------------------------------------------------------------------
  // Cell 7: no-decline control — a plain spelling answers from the
  // mirror exactly as before; no evidence, no cap path.
  // ------------------------------------------------------------------

  @Test
  void plainValuesSiteIsUnchangedFlagOn() throws IOException {
    AnalysisContext context = springContext("plain-values", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/context/annotation/Profile.java",
        "package org.springframework.context.annotation;"
            + " public @interface Profile { String[] value() default {}; }",
        "demo/PlainProfile.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.context.annotation.Profile;
            @Component @Profile("prod") public class PlainProfile { }
            """),
        List.of());
    System.setProperty(FLAG, "true");
    SourceMetadataScannerState.BeanCandidate on = new SourceMetadataScanner(
        context).beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(bean -> bean.candidateId().equals("demo.PlainProfile"))
        .findFirst().orElseThrow();
    assertEquals(List.of("prod"), on.profiles(),
        "the no-decline control is unchanged: " + on);
    assertFalse(on.profileAbstention().present(),
        "no decline, no evidence: " + on);
    assertFalse(on.conditionAbstention().present(),
        "no decline, no evidence: " + on);
  }

  // ------------------------------------------------------------------
  // Cell 8 (plan review round 1, finding 1 — BLOCKER): the PROXY lane.
  // proxyFact computes certainty from profileSelectionUnknown
  // independently of the injection ladder; emptied profiles would
  // dispel the uncertainty and grant a fabricated DEFINITE
  // proxy_dispatch on the nested shape — the one shape where the
  // qualifier seam does not decline.
  // ------------------------------------------------------------------

  @Tag("sootup")
  @Test
  void proxyLaneValuesDeclineCannotFabricateDefinite() throws IOException {
    AnalysisContext context = context("proxy-lane", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/context/annotation/Profile.java",
        "package org.springframework.context.annotation;"
            + " public @interface Profile { String[] value() default {}; }",
        "demo/Wrapper.java", """
            package demo;
            import org.springframework.context.annotation.Profile;
            public @interface Wrapper { Profile value(); }
            """,
        "demo/ProxiedBean.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.context.annotation.Profile;
            import org.springframework.scheduling.annotation.Async;
            @Component @Wrapper(@Profile("inner")) @Profile("prod")
            public class ProxiedBean {
              @Async public String work() { return ""; }
            }
            """),
        List.of(),
        List.of(new AnalysisContext.ProxyTargetMetadata(
            "proxied-work", "demo.ProxiedBean", "work",
            "spring-aop-advisor", true, true)));
    System.setProperty(FLAG, "true");
    List<SemanticCallFacts.Fact> proxies = new JavaAnalysisAdapter()
        .analyze(context).frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("proxy_dispatch"))
        .filter(item -> item.callee().equals("demo.ProxiedBean#work"))
        .toList();
    // Issue #209 slice 3: the conflict mirror answers, so the bean
    // owner's profile set holds the TRUE value and no values
    // abstention exists. This fact's UNRESOLVED is the ORDINARY
    // profile uncertainty (PLAN-209 §5-R5, mechanism named):
    // profileSelectionUnknown's non-empty-profiles arm returns TRUE on
    // rows.isEmpty() — the fixture has proxy rows but NO binding
    // candidate rows. Correct-by-symmetry with a clean @Profile("prod")
    // bean under the same metadata shape; no decline cap is involved.
    assertFalse(proxies.isEmpty(), "no proxy fact for demo.ProxiedBean#work");
    SemanticCallFacts.Fact proxy = proxies.get(0);
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, proxy.certainty(),
        "a proxy target whose bean owner's non-empty true profile set has "
            + "no binding rows keeps the ordinary profile uncertainty: "
            + proxy);
    assertNull(attribute(proxy, "javacProfileAbstention"),
        proxy.evidence().toString());
  }

  // ------------------------------------------------------------------
  // Cell 9: producer CLASS-block conflict — the identity keeps the
  // TYPE spelling (the producerQualifiers precedent) and the clean
  // method block's values survive the merge under the cap.
  // ------------------------------------------------------------------

  @Test
  void producerClassBlockValuesConflictKeepsTypeIdentity()
      throws IOException {
    AnalysisContext context = springContext("producer-class-decline", Map.of(
        "org/springframework/context/annotation/Configuration.java",
        "package org.springframework.context.annotation;"
            + " public @interface Configuration {}",
        "org/springframework/context/annotation/Bean.java",
        "package org.springframework.context.annotation;"
            + " public @interface Bean {}",
        "org/springframework/context/annotation/Profile.java",
        "package org.springframework.context.annotation;"
            + " public @interface Profile { String[] value() default {}; }",
        "demo/Greeter.java", "package demo; public interface Greeter { }",
        "demo/Wrapper.java", """
            package demo;
            import org.springframework.context.annotation.Profile;
            public @interface Wrapper { Profile value(); }
            """,
        "demo/Config.java", """
            package demo;
            import org.springframework.context.annotation.Configuration;
            import org.springframework.context.annotation.Bean;
            import org.springframework.context.annotation.Profile;
            @Configuration @Wrapper(@Profile("inner")) @Profile("conf")
            public class Config {
              @Bean @Profile("prod") public Greeter made() { return null; }
            }
            """,
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "demo/Consumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class Consumer {
              @Autowired public Consumer(Greeter bean) { }
            }
            """),
        List.of());
    System.setProperty(FLAG, "true");
    SourceMetadataScannerState.BeanCandidate on = new SourceMetadataScanner(
        context).beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(bean -> "made".equals(bean.producerMethod()))
        .findFirst().orElseThrow();
    // Issue #209 slice 3: the class block's conflict mirror-answers its
    // true value, so BOTH blocks' values survive the per-block merge;
    // no values abstention is constructed.
    assertEquals(List.of("conf", "prod"), on.profiles(),
        "both blocks' true values survive the merge: " + on);
    assertFalse(on.profileAbstention().present(),
        "a provable conflict constructs no values abstention: " + on);
  }

  // ------------------------------------------------------------------
  // Cell 10: the D3 residual boundary — a value-less mirror (unresolved
  // annotation type) over non-blank textual args is a NON-conflict
  // decline: the textual answer survives and NO evidence is
  // constructed. Pins that the conflict cannot over-fire on sites
  // where javac has no values to assert.
  // ------------------------------------------------------------------

  @Test
  void conditionUnresolvedTypeDeclineKeepsTheTextualAnswer()
      throws IOException {
    // The ConditionalOnProperty stub is deliberately ABSENT: javac
    // cannot resolve the annotation type, so the mirror is value-less
    // and the seam declines WITHOUT an authority claim.
    AnalysisContext context = springContext("condition-d3", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "demo/UnresolvedCond.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
            @Component @ConditionalOnProperty(name = "x")
            public class UnresolvedCond { }
            """,
        "demo/Consumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class Consumer {
              @Autowired public Consumer(UnresolvedCond bean) { }
            }
            """),
        List.of());
    System.setProperty(FLAG, "true");
    SourceMetadataScannerState.BeanCandidate on = new SourceMetadataScanner(
        context).beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(bean -> bean.candidateId().equals("demo.UnresolvedCond"))
        .findFirst().orElseThrow();
    // javac has no values to assert (the annotation type is
    // unresolved): the textual answer survives the decline and no
    // values abstention is constructed — the residual boundary of
    // PLAN-202 §5-R1.
    assertEquals(1, on.conditions().size(),
        "the textual condition answer survives the non-conflict decline: "
            + on.conditions());
    assertTrue(on.conditions().get(0).contains("ConditionalOnProperty"),
        on.conditions().toString());
    assertFalse(on.conditionAbstention().present(),
        "a value-less mirror constructs no values abstention: " + on);
  }

  // ------------------------------------------------------------------
  // Cell 11 (CodeRabbit CR-1, MAJOR): an ORDINARY decline on one
  // condition name (here an earlier-listed D4 render-unusable
  // @ConditionalOnBean with a decoded-quote value) must not MASK the
  // CONFLICT on a later name (the nested ConditionalOnProperty
  // occurrence pair) — the conflict is authoritative for the whole
  // set, so the fabricated textual union cannot come back through the
  // early ordinary-decline return.
  // ------------------------------------------------------------------

  @Tag("sootup")
  @Test
  void earlierOrdinaryDeclineMustNotMaskALaterNameConflict()
      throws IOException {
    AnalysisContext context = springContext("masked-conflict", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/boot/autoconfigure/condition/ConditionalOnBean.java",
        "package org.springframework.boot.autoconfigure.condition;"
            + " public @interface ConditionalOnBean { String name() default \"\"; }",
        "org/springframework/boot/autoconfigure/condition/ConditionalOnProperty.java",
        "package org.springframework.boot.autoconfigure.condition;"
            + " public @interface ConditionalOnProperty { String name() default \"\"; }",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "demo/ConditionWrapper.java", """
            package demo;
            import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
            public @interface ConditionWrapper { ConditionalOnProperty value(); }
            """,
        // The decoded-quote value makes the ConditionalOnBean mirror's
        // render unusable (the D4 decline, the #48/#85-1 guard);
        // ConditionalOnBean sorts BEFORE ConditionalOnProperty in the
        // condition-name list, so the ordinary decline is observed
        // first.
        "demo/MaskedConflict.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
            import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
            @Component @ConditionalOnBean(name = "a\\"b")
            @ConditionWrapper(@ConditionalOnProperty(name = "inner"))
            @ConditionalOnProperty(name = "real")
            public class MaskedConflict { }
            """,
        "demo/Consumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class Consumer {
              @Autowired public Consumer(MaskedConflict bean) { }
            }
            """),
        List.of());
    System.setProperty(FLAG, "true");
    SourceMetadataScannerState.BeanCandidate on = new SourceMetadataScanner(
        context).beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(bean -> bean.candidateId().equals("demo.MaskedConflict"))
        .findFirst().orElseThrow();
    // The later name's conflict is authoritative for the whole set —
    // the earlier ordinary decline must not restore the textual union
    // (with its fabricated "inner") without evidence.
    assertTrue(on.conditions().isEmpty(),
        "the masked later-name conflict must still fail closed: "
            + on.conditions());
    assertTrue(on.conditionAbstention().present(),
        "the masked later-name conflict carries evidence: " + on);
    assertEquals("condition_mirror_unattributed",
        on.conditionAbstention().code());
    assertEquals("demo.MaskedConflict", on.conditionAbstention().member());
    SemanticCallFacts.Fact fact = injectionFact(context, "demo.Consumer");
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, fact.certainty(),
        fact.toString());
    assertTrue(fact.limitation().contains("values decline"),
        fact.limitation());
  }

  // ------------------------------------------------------------------
  // An escape-declined QUALIFIED condition must record the decline
  // (the abstention channel), never degrade into an unconditioned
  // bean — the canonical occurrence gate drops the qualified spelling
  // on escape files, so the Spring boolean arm's presence check sees
  // nothing; the raw fallback restores presence-but-unattributed.
  // ------------------------------------------------------------------

  @Test
  void escapeDeclinedQualifiedProfileAbstainsNeverUnprofiled()
      throws IOException {
    // The Profile annotation is deliberately NOT stubbed (the sibling
    // condition cell's convention): with a resolving mirror the
    // profile attributes and the abstention would not fire — the
    // un-mirrored shape is the decline this cell pins.
    AnalysisContext context = springContext("escape-qualified-profile", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "demo/ProfiledCond.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component
            @org.springframework.context.annotation.Profile("prod")
            public class ProfiledCond {
              int \\u0061ux = 1;
            }
            """,
        "demo/Consumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class Consumer {
              @Autowired public Consumer(ProfiledCond bean) { }
            }
            """),
        List.of());
    System.setProperty(FLAG, "true");
    SourceMetadataScannerState.BeanCandidate bean = new SourceMetadataScanner(
        context).beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(candidate -> candidate.candidateId().equals("demo.ProfiledCond"))
        .findFirst().orElseThrow();
    assertTrue(bean.profileAbstention().present(),
        "the escape-declined qualified profile must carry the abstention "
            + "evidence, never an unprofiled bean: " + bean);
    assertEquals("profile_mirror_unattributed", bean.profileAbstention().code());
    // The escape-free control twin: the identical bean (including the
    // folded body member) carries the profile textually — the
    // abstention above is attributable to the escape decline alone.
    AnalysisContext control = springContext("escape-qualified-profile-control", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "demo/ProfiledCond.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component
            @org.springframework.context.annotation.Profile("prod")
            public class ProfiledCond {
              int aux = 1;
            }
            """,
        "demo/Consumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class Consumer {
              @Autowired public Consumer(ProfiledCond bean) { }
            }
            """),
        List.of());
    System.setProperty(FLAG, "true");
    SourceMetadataScannerState.BeanCandidate controlBean =
        new SourceMetadataScanner(control)
            .beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
            .filter(candidate -> candidate.candidateId().equals("demo.ProfiledCond"))
            .findFirst().orElseThrow();
    assertFalse(controlBean.profileAbstention().present(),
        "the escape-free twin carries the profile textually (no "
            + "abstention) — the abstention above is the escape "
            + "decline's: " + controlBean);
    assertTrue(controlBean.profiles().stream().anyMatch(p -> p.contains("prod")),
        "the control's profile is textually attributed: "
            + controlBean.profiles());
  }

  @Test
  void escapeDeclinedProfileMirrorAnswerAttributesNeverAbstains()
      throws IOException {
    // The mirror-answer parity (the media seam's rule, applied
    // symmetrically): the javac mirror folds escapes before parsing,
    // so a RESOLVED profile is attributable regardless of what the
    // textual consult dropped — the escape decline never abstains
    // beside an authoritative mirror answer. The Profile annotation
    // IS stubbed here (the mirror resolves), unlike the un-mirrored
    // cell above.
    AnalysisContext context = springContext("escape-qualified-profile-mirrored", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "org/springframework/context/annotation/Profile.java",
        "package org.springframework.context.annotation;"
            + " public @interface Profile { String[] value() default {}; }",
        "demo/ProfiledMirror.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component
            @org.springframework.context.annotation.Profile("prod")
            public class ProfiledMirror {
              int \\u0061ux = 1;
            }
            """,
        "demo/Consumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class Consumer {
              @Autowired public Consumer(ProfiledMirror bean) { }
            }
            """),
        List.of());
    System.setProperty(FLAG, "true");
    SourceMetadataScannerState.BeanCandidate bean = new SourceMetadataScanner(
        context).beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(candidate -> candidate.candidateId().equals("demo.ProfiledMirror"))
        .findFirst().orElseThrow();
    assertFalse(bean.profileAbstention().present(),
        "the mirror-answered shape attributes — no abstention beside "
            + "an authoritative mirror answer: " + bean);
    assertTrue(bean.profiles().stream().anyMatch(p -> p.contains("prod")),
        "the mirror's resolved profile is attributed: " + bean.profiles());
  }

  @Test
  void escapeDeclinedMixedConditionRowsAbstainPerRow()
      throws IOException {
    // The PER-ROW mirror rule (the area-review mixed-block shape):
    // row A (simple ConditionalOnProperty, STUBBED - the mirror
    // answers) must never mask row B (qualified canonical
    // ConditionalOnClass, NOT stubbed - dropped, unmirrored). The
    // whole block abstains: one answered row does not attribute
    // another row's lost condition.
    AnalysisContext context = springContext("escape-mixed-condition-rows", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "org/springframework/boot/autoconfigure/condition/ConditionalOnProperty.java",
        "package org.springframework.boot.autoconfigure.condition;"
            + " public @interface ConditionalOnProperty { String name() default \"\"; }",
        "demo/MixedRows.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
            @Component
            @ConditionalOnProperty(name = "flag")
            @org.springframework.boot.autoconfigure.condition.ConditionalOnClass(Object.class)
            public class MixedRows {
              int \\u0061ux = 1;
            }
            """,
        "demo/Consumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class Consumer {
              @Autowired public Consumer(MixedRows bean) { }
            }
            """),
        List.of());
    System.setProperty(FLAG, "true");
    SourceMetadataScannerState.BeanCandidate bean = new SourceMetadataScanner(
        context).beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(candidate -> candidate.candidateId().equals("demo.MixedRows"))
        .findFirst().orElseThrow();
    assertTrue(bean.conditionAbstention().present(),
        "row A's answered mirror must not mask row B's unmirrored "
            + "drop - the mixed block abstains: " + bean);
    assertEquals("condition_mirror_unattributed", bean.conditionAbstention().code());
    // The complementary twin: row B ALSO stubbed (its mirror answers)
    // -> no abstention anywhere - the abstention above is row B's
    // unmirrored drop's alone.
    AnalysisContext twinContext = springContext("escape-mixed-condition-rows-answered", Map.of(
            "org/springframework/stereotype/Component.java",
            "package org.springframework.stereotype; public @interface Component {}",
            "org/springframework/beans/factory/annotation/Autowired.java",
            "package org.springframework.beans.factory.annotation;"
                + " public @interface Autowired {}",
            "org/springframework/boot/autoconfigure/condition/ConditionalOnProperty.java",
            "package org.springframework.boot.autoconfigure.condition;"
                + " public @interface ConditionalOnProperty { String name() default \"\"; }",
            "org/springframework/boot/autoconfigure/condition/ConditionalOnClass.java",
            "package org.springframework.boot.autoconfigure.condition;"
                + " public @interface ConditionalOnClass { Class<?>[] value() default {}; }",
            "demo/MixedRows.java", """
                package demo;
                import org.springframework.stereotype.Component;
                import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
                import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
                @Component
                @ConditionalOnProperty(name = "flag")
                @org.springframework.boot.autoconfigure.condition.ConditionalOnClass(Object.class)
                public class MixedRows {
                  int \\u0061ux = 1;
                }
                """,
            "demo/Consumer.java", """
                package demo;
                import org.springframework.stereotype.Component;
                import org.springframework.beans.factory.annotation.Autowired;
                @Component public class Consumer {
                  @Autowired public Consumer(MixedRows bean) { }
                }
                """),
        List.of());
    System.setProperty(FLAG, "true");
    SourceMetadataScannerState.BeanCandidate twin = new SourceMetadataScanner(
        twinContext).beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(candidate -> candidate.candidateId().equals("demo.MixedRows"))
        .findFirst().orElseThrow();
    assertFalse(twin.conditionAbstention().present(),
        "both rows answered -> no abstention (the mirror-present rule "
            + "holds per-row): " + twin);
  }

  @Test
  void escapeDeclinedQualifiedConditionAbstainsNeverUnconditions()
      throws IOException {
    AnalysisContext context = springContext("cr3069-escape-qualified-condition", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        // The condition annotation is deliberately NOT stubbed: the
        // mirror cannot resolve it, so the textual occurrence is the
        // only source (with a resolving mirror the condition
        // attributes and the defect cannot fire).
        "demo/QualifiedCond.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component
            @org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name = "flag")
            public class QualifiedCond {
              int \\u0061ux = 1;
            }
            """,
        "demo/Consumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class Consumer {
              @Autowired public Consumer(QualifiedCond bean) { }
            }
            """),
        List.of());
    System.setProperty(FLAG, "true");
    SourceMetadataScannerState.BeanCandidate bean = new SourceMetadataScanner(
        context).beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(candidate -> candidate.candidateId().equals("demo.QualifiedCond"))
        .findFirst().orElseThrow();
    assertTrue(bean.conditionAbstention().present(),
        "the escape-declined qualified condition must carry the "
            + "abstention evidence, never an unconditioned bean: " + bean);
    assertEquals("condition_mirror_unattributed",
        bean.conditionAbstention().code());
    // The escape-free control twin: the identical bean without the
    // escape carries the qualified condition textually — the
    // abstention above is attributable to the escape decline.
    AnalysisContext control = springContext("cr3069-control", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "demo/QualifiedCond.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component
            @org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name = "flag")
            public class QualifiedCond {
              int aux = 1;
            }
            """,
        "demo/Consumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class Consumer {
              @Autowired public Consumer(QualifiedCond bean) { }
            }
            """),
        List.of());
    SourceMetadataScannerState.BeanCandidate controlBean =
        new SourceMetadataScanner(control)
            .beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
            .filter(candidate -> candidate.candidateId().equals("demo.QualifiedCond"))
            .findFirst().orElseThrow();
    assertFalse(controlBean.conditionAbstention().present(),
        "the escape-free twin carries the condition textually (no "
            + "abstention) — the abstention above is the escape "
            + "decline's: " + controlBean);
    assertFalse(controlBean.conditions().isEmpty(),
        "the control's conditions are textually attributed: "
            + controlBean.conditions());
    assertTrue(controlBean.conditions().stream()
            .anyMatch(condition -> condition.contains("ConditionalOnProperty")),
        "the textually attributed condition is the QUALIFIED one (the "
            + "motivating spelling): " + controlBean.conditions());
  }

  @Test
  void unresolvedStaticRootConditionAbstainsOnTheFlagOffLane()
      throws IOException {
    // The flag-off golden for the unresolved-root arm: the
    // WHOLESALE-decline family is mirror-independent BY DESIGN (the
    // pre-existing escape arm abstains the same way with the index
    // off), unlike the CONFLICT lane's flag-off contract (which keeps
    // the textual re-guess). The unresolved binding is unprovable
    // regardless of the mirror's availability - the abstention is the
    // safe direction on both lanes.
    AnalysisContext context = springContext("unresolved-static-condition-flagoff", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "demo/QualifiedCond.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import static lib.Constants.org;
            @Component
            @org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name = "flag")
            public class QualifiedCond {
            }
            """,
        "demo/Consumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class Consumer {
              @Autowired public Consumer(QualifiedCond bean) { }
            }
            """),
        List.of());
    System.setProperty(FLAG, "false");
    SourceMetadataScannerState.BeanCandidate bean = new SourceMetadataScanner(
        context).beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(candidate -> candidate.candidateId().equals("demo.QualifiedCond"))
        .findFirst().orElseThrow();
    assertTrue(bean.conditionAbstention().present(),
        "the flag-off lane abstains on the unresolved root - the "
            + "wholesale-decline family is mirror-independent by design: "
            + bean);
    assertEquals("condition_mirror_unattributed",
        bean.conditionAbstention().code());
    assertFalse(bean.conditions().stream()
            .anyMatch(condition -> condition.contains("ConditionalOnProperty")),
        "the negative side on the flag-off lane (matching the profile "
            + "twin): " + bean);
    // The ESCAPE-ARM twin on the same lane, pinning the javadoc claim
    // the pre-existing flag-off golden never covered (Cell 2's shape
    // escapes INSIDE the annotation name - invisible to the trigger's
    // probe, so it never exercised the wholesale arm): a VISIBLE
    // qualified @Profile on an escape-bearing file abstains with the
    // index off - the trigger is flag-independent by construction.
    AnalysisContext escapeContext = springContext("escape-visible-profile-off", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "demo/EscapedVisibleOff.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component
            @org.springframework.context.annotation.Profile("prod")
            public class EscapedVisibleOff {
              int \\u0061ux = 1;
            }
            """,
        "demo/Consumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class Consumer {
              @Autowired public Consumer(EscapedVisibleOff bean) { }
            }
            """),
        List.of());
    SourceMetadataScannerState.BeanCandidate escapeBean =
        new SourceMetadataScanner(escapeContext)
            .beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
            .filter(candidate -> candidate.candidateId().equals("demo.EscapedVisibleOff"))
            .findFirst().orElseThrow();
    assertTrue(escapeBean.profileAbstention().present(),
        "the pre-existing escape arm abstains with the index off - the "
            + "wholesale family's flag-independence, now pinned: "
            + escapeBean);
    assertEquals("profile_mirror_unattributed",
        escapeBean.profileAbstention().code());
    assertFalse(escapeBean.profiles().stream()
            .anyMatch(profile -> profile.contains("prod")),
        "the negative side on the escape arm's flag-off lane: "
            + escapeBean);
    // The PROFILE twin on the same lane: the family's second abstention
    // code is flag-independent too, completing the javadoc receipt.
    AnalysisContext profileContext = springContext("unresolved-static-profile-flagoff", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "demo/ProfiledCond.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import static lib.Constants.org;
            @Component
            @org.springframework.context.annotation.Profile("prod")
            public class ProfiledCond {
            }
            """,
        "demo/Consumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class Consumer {
              @Autowired public Consumer(ProfiledCond bean) { }
            }
            """),
        List.of());
    SourceMetadataScannerState.BeanCandidate profileBean =
        new SourceMetadataScanner(profileContext)
            .beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
            .filter(candidate -> candidate.candidateId().equals("demo.ProfiledCond"))
            .findFirst().orElseThrow();
    assertTrue(profileBean.profileAbstention().present(),
        "the flag-off lane abstains on the unresolved root - the "
            + "profile twin: " + profileBean);
    assertEquals("profile_mirror_unattributed",
        profileBean.profileAbstention().code());
    assertFalse(profileBean.profiles().stream()
            .anyMatch(profile -> profile.contains("prod")),
        "the negative side on the flag-off lane: " + profileBean);
  }

  @Test
  void unresolvedStaticRootConditionAbstainsOnTheQuarkusLane()
      throws IOException {
    // The QUARKUS twin: the wholesale trigger is supply-independent
    // and sits BEFORE the framework dispatch - the scanner-backed
    // Quarkus supply would mint the UNCONDITIONED bean; the abstention
    // wins on both frameworks (the plan's both-frameworks LIVE
    // receipt). The jakarta stereotype forms the bean candidate; the
    // Spring-named condition annotation is deliberately UNSTUBBED (the
    // mirror-independence convention).
    Path sourceRoot =
        temp.resolve("unresolved-static-condition-quarkus/src/main/java");
    java.nio.file.Files.createDirectories(sourceRoot.resolve("demo"));
    java.nio.file.Files.createDirectories(
        sourceRoot.resolve("jakarta/enterprise/context"));
    java.nio.file.Files.createDirectories(temp.resolve(
        "unresolved-static-condition-quarkus/classes"));
    java.nio.file.Files.writeString(
        sourceRoot.resolve("jakarta/enterprise/context/ApplicationScoped.java"), """
            package jakarta.enterprise.context;
            public @interface ApplicationScoped { }
            """);
    java.nio.file.Files.writeString(sourceRoot.resolve("demo/QualifiedCond.java"), """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        import static lib.Constants.org;
        @ApplicationScoped
        @org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name = "flag")
        public class QualifiedCond {
        }
        """);
    AnalysisContext context = AnalysisContext.builder()
        .id("quarkus-production")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("unresolved-static-condition-quarkus")
        .javaRelease(17)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve(
            "unresolved-static-condition-quarkus/classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot,
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-cdi-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"))
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
    System.setProperty(FLAG, "true");
    SourceMetadataScannerState.BeanCandidate bean = new SourceMetadataScanner(
        context).beanCandidates(AnalysisContext.Framework.QUARKUS).stream()
        .filter(candidate -> candidate.candidateId().equals("demo.QualifiedCond"))
        .findFirst().orElseThrow();
    assertTrue(bean.conditionAbstention().present(),
        "the Quarkus lane abstains on the unresolved root - the "
            + "trigger is supply-independent: " + bean);
    assertEquals("condition_mirror_unattributed",
        bean.conditionAbstention().code());
    assertFalse(bean.conditions().stream()
            .anyMatch(condition -> condition.contains("ConditionalOnProperty")),
        "the negative side on the Quarkus lane: " + bean);
  }

  @Test
  void unresolvedStaticRootQualifiedConditionAbstainsNeverUnconditions()
      throws IOException {
    // The unresolved single-static root (the dependency-gap class):
    // the holder is out of scan, so a member TYPE named like
    // the qualified condition's root is textually indistinguishable
    // from the field form — the qualified condition's presence is
    // unattributable and the abstention fires, never a conditioned
    // DEFINITE minted over the unprovable binding. The condition
    // annotation is deliberately NOT stubbed (the sibling escape
    // cell's convention: the un-mirrored shape is the decline this
    // cell pins).
    AnalysisContext context = springContext("unresolved-static-condition", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "demo/QualifiedCond.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import static lib.Constants.org;
            @Component
            @org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name = "flag")
            public class QualifiedCond {
            }
            """,
        "demo/Consumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class Consumer {
              @Autowired public Consumer(QualifiedCond bean) { }
            }
            """),
        List.of());
    System.setProperty(FLAG, "true");
    SourceMetadataScannerState.BeanCandidate bean = new SourceMetadataScanner(
        context).beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(candidate -> candidate.candidateId().equals("demo.QualifiedCond"))
        .findFirst().orElseThrow();
    assertTrue(bean.conditionAbstention().present(),
        "the unresolved static root leaves the qualified condition "
            + "unattributable — the abstention fires, never a "
            + "conditioned DEFINITE: " + bean);
    assertEquals("condition_mirror_unattributed",
        bean.conditionAbstention().code());
    assertFalse(bean.conditions().stream()
            .anyMatch(condition -> condition.contains("ConditionalOnProperty")),
        "the negative side of the contract: the abstention is not "
            + "accompanied by a minted condition (a decline-plus-mint "
            + "would violate the never-conditioned contract): " + bean);
    // The PROVEN control: the in-scan holder declares the member
    // type, so the term stays silent (no abstention) while the
    // wrapper-admitted supply carries the condition — the
    // missed-shadow residual on the PROVEN shape (the null-scanner
    // chain cannot see the static-root shadow), pinned below.
    AnalysisContext proven = springContext("unresolved-static-condition-proven", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "lib/Constants.java",
        "package lib; public class Constants {"
            + " public static class org { } }",
        "demo/QualifiedCond.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import static lib.Constants.org;
            @Component
            @org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name = "flag")
            public class QualifiedCond {
            }
            """,
        "demo/Consumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class Consumer {
              @Autowired public Consumer(QualifiedCond bean) { }
            }
            """),
        List.of());
    System.setProperty(FLAG, "true");
    SourceMetadataScannerState.BeanCandidate provenBean =
        new SourceMetadataScanner(proven)
            .beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
            .filter(candidate -> candidate.candidateId().equals("demo.QualifiedCond"))
            .findFirst().orElseThrow();
    assertFalse(provenBean.conditionAbstention().present(),
        "the PROVEN control keeps the term silent — no abstention over "
            + "the resolved member type: " + provenBean);
    // The supply is WRAPPER-ADMITTED (the null-scanner chain cannot see
    // the static-root shadow): the condition carries textually — the
    // missed-shadow residual on the PROVEN shape, never this slice's
    // term (whose business is the UNRESOLVED blindness above).
    assertTrue(provenBean.conditions().stream()
            .anyMatch(condition -> condition.contains("ConditionalOnProperty")),
        "the PROVEN control's condition carries through the "
            + "wrapper-admitted supply: " + provenBean);
  }

  @Test
  void unresolvedStaticRootQualifiedProfileAbstainsNeverUnprofiled()
      throws IOException {
    // The profile twin of the condition cell above: the unresolved
    // single-static root leaves the qualified @Profile's presence
    // unattributable — the abstention fires, never a profiled DEFINITE
    // minted over the unprovable binding. The Profile annotation is
    // deliberately NOT stubbed (the escape cell's convention).
    AnalysisContext context = springContext("unresolved-static-profile", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "demo/ProfiledCond.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import static lib.Constants.org;
            @Component
            @org.springframework.context.annotation.Profile("prod")
            public class ProfiledCond {
            }
            """,
        "demo/Consumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class Consumer {
              @Autowired public Consumer(ProfiledCond bean) { }
            }
            """),
        List.of());
    System.setProperty(FLAG, "true");
    SourceMetadataScannerState.BeanCandidate bean = new SourceMetadataScanner(
        context).beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(candidate -> candidate.candidateId().equals("demo.ProfiledCond"))
        .findFirst().orElseThrow();
    assertTrue(bean.profileAbstention().present(),
        "the unresolved static root leaves the qualified profile "
            + "unattributable — the abstention fires, never a profiled "
            + "DEFINITE: " + bean);
    assertEquals("profile_mirror_unattributed",
        bean.profileAbstention().code());
    assertFalse(bean.profiles().stream()
            .anyMatch(profile -> profile.contains("prod")),
        "the negative side of the contract: the abstention is not "
            + "accompanied by a minted profile: " + bean);
    // The PROVEN control: the term stays silent (no abstention) while
    // the wrapper-admitted supply carries the profile — the
    // missed-shadow residual, twin of the condition control above.
    AnalysisContext proven = springContext("unresolved-static-profile-proven", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "lib/Constants.java",
        "package lib; public class Constants {"
            + " public static class org { } }",
        "demo/ProfiledCond.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import static lib.Constants.org;
            @Component
            @org.springframework.context.annotation.Profile("prod")
            public class ProfiledCond {
            }
            """,
        "demo/Consumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class Consumer {
              @Autowired public Consumer(ProfiledCond bean) { }
            }
            """),
        List.of());
    System.setProperty(FLAG, "true");
    SourceMetadataScannerState.BeanCandidate provenBean =
        new SourceMetadataScanner(proven)
            .beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
            .filter(candidate -> candidate.candidateId().equals("demo.ProfiledCond"))
            .findFirst().orElseThrow();
    assertFalse(provenBean.profileAbstention().present(),
        "the PROVEN control keeps the term silent — no abstention over "
            + "the resolved member type: " + provenBean);
    // The supply is WRAPPER-ADMITTED (the missed-shadow residual on
    // the PROVEN shape, twin of the condition control above).
    assertTrue(provenBean.profiles().stream()
            .anyMatch(profile -> profile.contains("prod")),
        "the PROVEN control's profile carries through the "
            + "wrapper-admitted supply: " + provenBean);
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

  private AnalysisContext springContext(
      String id,
      Map<String, String> files,
      List<AnalysisContext.BindingCandidateMetadata> rows)
      throws IOException {
    return context(id, files, rows, List.of());
  }

  private AnalysisContext context(
      String id,
      Map<String, String> files,
      List<AnalysisContext.BindingCandidateMetadata> rows,
      List<AnalysisContext.ProxyTargetMetadata> proxyRows)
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
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("3.4.0")
        .fixtureId("javac-values-decline-authority-test")
        .javaRelease(17)
        .repositoryRoot(root)
        .applicationClasses(Files.createDirectories(root.resolve("classes")))
        .selectedProfile("test")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .frameworkBindingMetadata(new AnalysisContext.FrameworkBindingMetadata(
            "0.1.0", rows, List.of(), proxyRows))
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "spring-bean-annotations",
            "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED,
            "src/main/java"))
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "spring-aop-advisor-metadata",
            "runtime_or_build_metadata",
            AnalysisContext.MetadataStatus.OBSERVED,
            "target/aop.json"))
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
  }
}
