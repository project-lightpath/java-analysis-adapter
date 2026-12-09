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
    // The decline is authoritative: no textual re-guess. Both the
    // mirror answer and the textual answer would differ from a
    // fabricated value; the observable delta of the flip is the
    // evidence channel itself.
    assertTrue(on.profiles().isEmpty(),
        "the profile decline must not be re-guessed textually: "
            + on.profiles());
    assertTrue(on.profileAbstention().present(),
        "the profile decline carries evidence: " + on);
    assertEquals("profile_mirror_unattributed",
        on.profileAbstention().code());
    assertEquals("demo.EscapedProfile", on.profileAbstention().member());
    assertFalse(on.conditionAbstention().present(), on.toString());
    // End to end: the candidate evidence carries the decline under its
    // own keys, and the certainty ladder abstains.
    SemanticCallFacts.Fact fact = injectionFact(context, "demo.EscapedProfile");
    assertEquals("profile_mirror_unattributed",
        attribute(fact, "javacProfileAbstention"), fact.evidence().toString());
    assertEquals("demo.EscapedProfile",
        attribute(fact, "javacProfileAbstentionMember"),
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

  @Test
  void nestedProfileDeclineCannotFabricateDefinite() throws IOException {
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
    // The decline is authoritative: the fabricated "inner" (and the
    // correlated "prod") never enter the production answer.
    assertTrue(on.profiles().isEmpty(),
        "the nested profile decline must not be re-guessed textually: "
            + on.profiles());
    assertTrue(on.profileAbstention().present(),
        "the nested profile decline carries evidence: " + on);
    assertEquals("profile_mirror_unattributed",
        on.profileAbstention().code());
    assertEquals("demo.WrappedBean", on.profileAbstention().member());
    // End to end: never a DEFINITE built on the emptied profile set —
    // the uncertainty the fabrication used to carry is now carried by
    // the abstention cap.
    SemanticCallFacts.Fact fact = injectionFact(context, "demo.Consumer");
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, fact.certainty(),
        "a bean whose profile set is unknown (javac decline) must not "
            + "reach DEFINITE through the emptied list: " + fact);
    assertEquals("profile_mirror_unattributed",
        attribute(fact, "javacProfileAbstention"), fact.evidence().toString());
    // Implementation review round 1, finding 1: the certainty drop is
    // explainable, not silent — the limitation must name the javac
    // values decline, not the generic incomplete-metadata string
    // (metadata here is complete; the decline is the reason).
    assertTrue(fact.limitation().contains("values decline"),
        "the limitation must name the javac values decline: "
            + fact.limitation());
  }

  // ------------------------------------------------------------------
  // Cell 4: escape-spelled condition name — the presence gate consults
  // the mirror (today the name is silently skipped; javac knows the
  // condition exists).
  // ------------------------------------------------------------------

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
    // The mirror knows the condition annotation is present; the
    // textual presence gate is blind. The decline is authoritative and
    // carries its own evidence instead of the silent skip.
    assertTrue(on.conditions().isEmpty(),
        "the condition decline must not be re-guessed textually: "
            + on.conditions());
    assertTrue(on.conditionAbstention().present(),
        "the condition decline carries evidence: " + on);
    assertEquals("condition_mirror_unattributed",
        on.conditionAbstention().code());
    assertEquals("demo.EscapedCond", on.conditionAbstention().member());
    assertFalse(on.profileAbstention().present(), on.toString());
    // End to end: visible with evidence, never DEFINITE.
    SemanticCallFacts.Fact fact = injectionFact(context, "demo.EscapedCond");
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, fact.certainty(),
        fact.toString());
    assertEquals("condition_mirror_unattributed",
        attribute(fact, "javacConditionAbstention"),
        fact.evidence().toString());
  }

  // ------------------------------------------------------------------
  // Cell 5: the nested same-simple-name condition decline at business
  // level (the migration-suite pin edits carry the parity arms; this
  // cell pins the cap and evidence channel).
  // ------------------------------------------------------------------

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
    // The decline is authoritative: the fabricated inner condition
    // string never enters the production answer.
    assertTrue(on.conditions().isEmpty(),
        "the nested condition decline must not be re-guessed textually: "
            + on.conditions());
    assertTrue(on.conditionAbstention().present(),
        "the nested condition decline carries evidence: " + on);
    assertEquals("condition_mirror_unattributed",
        on.conditionAbstention().code());
    assertEquals("demo.WrappedConditions",
        on.conditionAbstention().member());
    SemanticCallFacts.Fact fact = injectionFact(context, "demo.Consumer");
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, fact.certainty(),
        fact.toString());
  }

  // ------------------------------------------------------------------
  // Cell 6: producer-site decline — the fail-close is per BLOCK: the
  // clean class block's mirror value survives the merge, the
  // method-block conflict carries the producer-method identity, and
  // the cap protects the whole candidate.
  // ------------------------------------------------------------------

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
    // The clean class block's mirror answer survives the per-block
    // merge; the method block's conflict contributes no value.
    assertEquals(List.of("conf"), on.profiles(),
        "the clean sibling block's mirror value survives the merge: " + on);
    assertTrue(on.profileAbstention().present(),
        "the method-block conflict carries evidence: " + on);
    assertEquals("profile_mirror_unattributed",
        on.profileAbstention().code());
    assertEquals("demo.Config#made(0)", on.profileAbstention().member());
    // End to end: the surviving value never carries DEFINITE — the cap
    // protects the whole candidate.
    SemanticCallFacts.Fact fact = injectionFact(context, "demo.Consumer");
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, fact.certainty(),
        "the merged producer value must stay under the decline cap: "
            + fact);
    assertEquals("demo.Config#made(0)",
        attribute(fact, "javacProfileAbstentionMember"),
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
    assertFalse(proxies.isEmpty(), "no proxy fact for demo.ProxiedBean#work");
    SemanticCallFacts.Fact proxy = proxies.get(0);
    // Today the fabricated textual union holds this fact UNRESOLVED via
    // profileSelectionUnknown; the flip must not trade that for a
    // DEFINITE built on the emptied profile set — the proxy-lane cap
    // keeps UNRESOLVED and the decline is explainable on the fact.
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, proxy.certainty(),
        "a proxy target whose bean owner's profile set is unknown (javac "
            + "decline) must not reach DEFINITE through the emptied "
            + "list: " + proxy);
    assertEquals("profile_mirror_unattributed",
        attribute(proxy, "javacProfileAbstention"),
        proxy.evidence().toString());
    assertEquals("demo.ProxiedBean",
        attribute(proxy, "javacProfileAbstentionMember"),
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
    // The clean method block's mirror answer survives the per-block
    // merge; the class block's conflict contributes no value and keeps
    // the TYPE identity (not the producer-method re-identification —
    // that spelling is reserved for method-block conflicts).
    assertEquals(List.of("prod"), on.profiles(),
        "the clean method block's mirror value survives the merge: " + on);
    assertTrue(on.profileAbstention().present(),
        "the class-block conflict carries evidence: " + on);
    assertEquals("profile_mirror_unattributed",
        on.profileAbstention().code());
    assertEquals("demo.Config", on.profileAbstention().member());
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
    return new JavaAnalysisAdapter().analyze(context).frameworkFacts()
        .stream()
        .filter(item -> item.relationshipType().equals(relationship))
        .filter(item -> item.caller().contains(owner)
            || item.callee().contains(owner))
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
