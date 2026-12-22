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
 * Issue #209 slice 3: the values-seam CONFLICT answers from the
 * covering mirror when the mirror can PROVABLY yield the value
 * (unique, covering, value-bearing, usable render — PLAN-209 §2). The
 * true value the mirror holds (`prod`, the real condition string,
 * `/real`) is recovered; only the fabrication (`inner`) is dropped.
 * The slice-2 fail-close (empty + `values_*` evidence + UNRESOLVED
 * caps) remains the boundary for UNPROVABLE conflicts (an unusable
 * render — cell 3, the guard that must not move).
 *
 * <p>Route side (PLAN-209 §3.2): provable conflicts mirror-answer (the
 * fabricated `/inner` variants disappear); unprovable conflicts keep
 * the textual re-guess MARKED with `route_values_mirror_unattributed`
 * evidence on the affected route facts (the visibility channel).
 *
 * <p>Rider (PLAN-209 §3.4): the aggregated parameter-decline identity
 * carries the declined parameter indexes.
 *
 * <p>Same-thread and {@link Isolated isolated}: the class writes the
 * {@code flpath.java.symbolindex} flag, which production scan code
 * reads.
 */
@Isolated
@Execution(ExecutionMode.SAME_THREAD)
class JavacValuesMirrorAnswerTest {
  /** Opt-out flag: defaults ON since #66; "false" pins the textual path. */
  private static final String FLAG = "flpath.java.symbolindex";

  @TempDir Path temp;

  @AfterEach
  void clearFlag() {
    System.clearProperty(FLAG);
  }

  // ------------------------------------------------------------------
  // Cell 1: the nested same-simple-name conflict recovers the TRUE
  // value — the fabricated "inner" never enters, and with an active
  // binding row the uncertainty the fabrication used to carry is
  // GENUINELY resolved by the true value (the recovered-fact outcome
  // this slice exists for).
  // ------------------------------------------------------------------

  @Tag("sootup")
  @Test
  void nestedProfileConflictAnswersFromTheMirror() throws IOException {
    AnalysisContext context = springContext("nested-mirror-answer", Map.of(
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
    // The conflict mirror HOLDS the true value: the seam answers from
    // it (the same render a clean site uses), so "prod" is recovered
    // and the fabricated "inner" never enters the production answer.
    assertEquals(List.of("prod"), on.profiles(),
        "the provable conflict answers from the covering mirror: "
            + on.profiles());
    assertFalse(on.profileAbstention().present(),
        "a provable conflict constructs no values abstention: " + on);
    // End to end: with an active binding row the profile uncertainty
    // is GENUINELY resolved by the TRUE value (profiles are known and
    // the metadata row confirms activity) — the recovered-fact
    // outcome, never the slice-2 emptied-list DEFINITE.
    SemanticCallFacts.Fact fact = injectionFact(context, "demo.Consumer");
    assertEquals(SemanticCallFacts.Certainty.DEFINITE, fact.certainty(),
        "a mirror-answered true value with an active binding row is the "
            + "recovered fact, not a fabrication: " + fact);
    assertNull(attribute(fact, "javacProfileAbstention"),
        fact.evidence().toString());
  }

  // ------------------------------------------------------------------
  // Cell 2: the escape-spelled profile conflict recovers the TRUE
  // value; the site stays UNRESOLVED via the CO-FIRING qualifier
  // decline (the other seam's cap — the values seam no longer adds
  // its own evidence). Also covers the R1a whitespace family
  // transitively (the same count-0 conflict arm).
  // ------------------------------------------------------------------

  @Tag("sootup")
  @Test
  void escapeProfileConflictAnswersFromTheMirror() throws IOException {
    AnalysisContext context = springContext("escape-mirror-answer", Map.of(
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
    // javac decoded the escape spelling and holds the true value; the
    // textual capture was blind (count 0) — the mirror answers.
    assertEquals(List.of("prod"), on.profiles(),
        "the escape-spelled conflict answers from the mirror: "
            + on.profiles());
    assertFalse(on.profileAbstention().present(),
        "a provable conflict constructs no values abstention: " + on);
    // The co-firing qualifier decline (slice 1) still caps the site —
    // the escape shape trips BOTH seams, and the qualifier cap is the
    // one that remains.
    SemanticCallFacts.Fact fact = injectionFact(context, "demo.EscapedProfile");
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, fact.certainty(),
        "the escape shape stays capped by the qualifier decline: " + fact);
    assertEquals("qualifier_mirror_unattributed",
        attribute(fact, "javacQualifierAbstention"),
        fact.evidence().toString());
    assertNull(attribute(fact, "javacProfileAbstention"),
        fact.evidence().toString());
  }

  // ------------------------------------------------------------------
  // Cell 3 (GREEN-AT-RED guard, disclosed): the UNPROVABLE conflict —
  // a decoded-quote covering mirror (render unusable, the #48/#85-1
  // guard) — keeps the slice-2 fail-close exactly. This cell pins
  // TODAY's behavior as the boundary the mirror-answer must not cross.
  // ------------------------------------------------------------------

  @Tag("sootup")
  @Test
  void unrenderableMirrorConflictStaysFailClosed() throws IOException {
    AnalysisContext context = springContext("unrenderable-conflict", Map.of(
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
        // The covering mirror's value carries a decoded quote: the
        // render is unusable, so javac holds a value we cannot read —
        // the site abstains (the safe direction).
        "demo/QuotedBean.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.context.annotation.Profile;
            @Component @Wrapper(@Profile("inner")) @Profile("a\\"b")
            public class QuotedBean { }
            """,
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "demo/Consumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class Consumer {
              @Autowired public Consumer(QuotedBean bean) { }
            }
            """),
        List.of());
    System.setProperty(FLAG, "true");
    SourceMetadataScannerState.BeanCandidate on = new SourceMetadataScanner(
        context).beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(bean -> bean.candidateId().equals("demo.QuotedBean"))
        .findFirst().orElseThrow();
    assertTrue(on.profiles().isEmpty(),
        "an unprovable conflict (unusable render) keeps the fail-close: "
            + on.profiles());
    assertTrue(on.profileAbstention().present(),
        "the unprovable conflict carries evidence: " + on);
    assertEquals("profile_mirror_unattributed",
        on.profileAbstention().code());
    assertEquals("demo.QuotedBean", on.profileAbstention().member());
    SemanticCallFacts.Fact fact = injectionFact(context, "demo.Consumer");
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, fact.certainty(),
        fact.toString());
  }

  // ------------------------------------------------------------------
  // Cell 3b (CodeRabbit CR-1, MAJOR): an unresolved profile CONSTANT
  // renders as javac's <error> sentinel — the mirror holds no readable
  // value, so the conflict must stay FAIL-CLOSED (never a fabricated
  // "<error>" profile).
  // ------------------------------------------------------------------

  @Test
  void unresolvedConstantMirrorStaysFailClosed() throws IOException {
    AnalysisContext context = springContext("error-constant", Map.of(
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
        // MISSING is deliberately undefined: javac records the element
        // as the <error> sentinel.
        "demo/ErrorBean.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.context.annotation.Profile;
            @Component @Wrapper(@Profile("inner")) @Profile(MISSING)
            public class ErrorBean { }
            """,
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "demo/Consumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class Consumer {
              @Autowired public Consumer(ErrorBean bean) { }
            }
            """),
        List.of());
    System.setProperty(FLAG, "true");
    SourceMetadataScannerState.BeanCandidate on = new SourceMetadataScanner(
        context).beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(bean -> bean.candidateId().equals("demo.ErrorBean"))
        .findFirst().orElseThrow();
    // The <error> sentinel is not a value javac can read — the mirror
    // cannot answer, so the conflict is UNPROVABLE and the site fails
    // closed (never a fabricated "<error>" profile in the answer).
    assertTrue(on.profiles().isEmpty(),
        "an <error>-sentinel mirror stays fail-closed: " + on.profiles());
    assertTrue(on.profileAbstention().present(),
        "the unprovable conflict carries evidence: " + on);
    assertEquals("profile_mirror_unattributed",
        on.profileAbstention().code());
  }

  // ------------------------------------------------------------------
  // Cell 3c (CR-round follow-up F1, MAJOR): the <error> sentinel
  // fabricates on the CLEAN count==1 arm too — a single plainly-spelled
  // @Profile(MISSING) must not answer [<error>] (the ordinary decline
  // fires instead: javac holds an unreadable value, the textual
  // re-guess keeps the site's pre-existing behavior).
  // ------------------------------------------------------------------

  @Test
  void unresolvedConstantOnCleanSiteDeclines() throws IOException {
    AnalysisContext context = springContext("error-constant-clean", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/context/annotation/Profile.java",
        "package org.springframework.context.annotation;"
            + " public @interface Profile { String[] value() default {}; }",
        // No wrapper, no escape: a single plainly-spelled occurrence
        // with an unresolved CONSTANT — the clean count==1 arm.
        "demo/CleanErrorBean.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.context.annotation.Profile;
            @Component @Profile(MISSING)
            public class CleanErrorBean { }
            """),
        List.of());
    System.setProperty(FLAG, "true");
    SourceMetadataScannerState.BeanCandidate on = new SourceMetadataScanner(
        context).beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(bean -> bean.candidateId().equals("demo.CleanErrorBean"))
        .findFirst().orElseThrow();
    // The sentinel is not a value: the mirror cannot answer, the seam
    // declines (no authority claim), and the textual re-guess keeps
    // the site's pre-existing answer — never a fabricated "<error>".
    assertFalse(on.profiles().contains("<error>"),
        "a clean-site <error> sentinel must not become a profile: "
            + on.profiles());
    assertFalse(on.profileAbstention().present(),
        "the sentinel decline is ordinary (no authority claim): " + on);
  }

  // ------------------------------------------------------------------
  // Cell 7f (CR-round follow-up F2, MINOR): when the method's textual
  // media fallback is EMPTY under an unprovable conflict (the
  // contamination drove the class inheritance), the method-block
  // marker must survive — the method's true media values are
  // unreadable and may have overridden.
  // ------------------------------------------------------------------

  @Tag("sootup")
  @Test
  void methodMarkerSurvivesEmptyMediaFallback() throws IOException {
    Map<String, String> files = Map.of(
        "jakarta/ws/rs/Path.java",
        "package jakarta.ws.rs; public @interface Path { String value() default \"\"; }",
        "jakarta/ws/rs/POST.java",
        "package jakarta.ws.rs; public @interface POST {}",
        "jakarta/ws/rs/Produces.java",
        "package jakarta.ws.rs; public @interface Produces"
            + " { String[] value() default {}; }",
        "jakarta/ws/rs/Consumes.java",
        "package jakarta.ws.rs; public @interface Consumes"
            + " { String[] value() default {}; }",
        "demo/ConsumesWrapper.java",
        "package demo; public @interface ConsumesWrapper"
            + " { jakarta.ws.rs.Consumes value(); }",
        // The class produces CLEAN values (inherited); the method's
        // consumes conflict is unprovable and BOTH occurrences carry
        // EMPTY argument lists, so the textual media fallback is EMPTY
        // — the method marker must still mark the route.
        "demo/EmptyFallbackController.java", """
            package demo;
            import jakarta.ws.rs.Path;
            import jakarta.ws.rs.POST;
            import jakarta.ws.rs.Produces;
            import jakarta.ws.rs.Consumes;
            @Path("/real") @Produces("application/json")
            public class EmptyFallbackController {
              @POST @ConsumesWrapper(@Consumes()) @Consumes()
              public String hello() { return ""; }
            }
            """);
    AnalysisContext context = context(
        "route-empty-fallback", AnalysisContext.Framework.QUARKUS, files);
    System.setProperty(FLAG, "true");
    List<SemanticCallFacts.Fact> on = routes(context);
    assertFalse(on.isEmpty(), on.toString());
    boolean marked = false;
    for (SemanticCallFacts.Fact fact : on) {
      if (attribute(fact, "javacRouteAbstention") != null) {
        marked = true;
        assertEquals("demo.EmptyFallbackController#hello(0)",
            attribute(fact, "javacRouteAbstentionMember"),
            "the method-block marker survives the empty fallback: "
                + fact.evidence());
      }
    }
    assertTrue(marked, "the method's unprovable conflict is visible: " + on);
  }

  // ------------------------------------------------------------------
  // Cell 4: the nested condition conflict answers from the mirror —
  // the REAL condition string is recovered, the fabricated "inner"
  // never enters. The flag-off golden arm pins the textual union (the
  // mixed-shape flag-off path — flag-off reaches no conflict state).
  // ------------------------------------------------------------------

  @Test
  void nestedConditionConflictAnswersFromTheMirror() throws IOException {
    Map<String, String> files = Map.of(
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
            """);
    AnalysisContext context = springContext("nested-condition-answer", files,
        List.of());
    System.setProperty(FLAG, "false"); // opt-out golden (#66)
    List<String> off = new SourceMetadataScanner(context)
        .beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(bean -> bean.candidateId().equals("demo.WrappedConditions"))
        .findFirst().orElseThrow().conditions();
    assertEquals(2, off.size(), off.toString());
    System.setProperty(FLAG, "true");
    SourceMetadataScannerState.BeanCandidate on = new SourceMetadataScanner(
        context).beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(bean -> bean.candidateId().equals("demo.WrappedConditions"))
        .findFirst().orElseThrow();
    // The mirror-rendered REAL condition is recovered; the fabricated
    // nested "inner" condition string never enters the answer.
    assertEquals(
        List.of("@org.springframework.boot.autoconfigure.condition"
            + ".ConditionalOnProperty(name=\"real\")"),
        on.conditions(),
        "the provable condition conflict answers from the mirror: "
            + on.conditions());
    assertFalse(on.conditionAbstention().present(),
        "a provable conflict constructs no values abstention: " + on);
  }

  // ------------------------------------------------------------------
  // Cell 5: the producer method-block conflict mirror-answers — the
  // per-block merge keeps both blocks' TRUE values.
  // ------------------------------------------------------------------

  @Tag("sootup")
  @Test
  void producerSiteMirrorAnswerMergesBothBlocks() throws IOException {
    AnalysisContext context = springContext("producer-mirror-answer", Map.of(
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
    // The clean class block's mirror value AND the method block's
    // mirror-answered value both survive the per-block merge; the
    // fabricated "inner" never enters.
    assertEquals(List.of("conf", "prod"), on.profiles(),
        "both blocks' true values survive the merge: " + on);
    assertFalse(on.profileAbstention().present(),
        "a provable conflict constructs no values abstention: " + on);
    // No binding rows in the fixture: the non-empty profile set keeps
    // the ordinary profileSelectionUnknown uncertainty (rows empty) —
    // UNRESOLVED via the metadata arm, not a decline cap.
    SemanticCallFacts.Fact fact = injectionFact(context, "demo.Consumer");
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, fact.certainty(),
        fact.toString());
    assertNull(attribute(fact, "javacProfileAbstention"),
        fact.evidence().toString());
  }

  // ------------------------------------------------------------------
  // Cell 6: route paths — the Quarkus nested class-@Path conflict
  // mirror-answers: flag-on routes carry ONLY the /real-prefixed
  // variant (the fabricated /inner variant is gone); flag-off golden
  // keeps both.
  // ------------------------------------------------------------------

  @Test
  void routePathsConflictAnswersFromTheMirror() throws IOException {
    Map<String, String> files = Map.of(
        "jakarta/ws/rs/Path.java",
        "package jakarta.ws.rs; public @interface Path { String value() default \"\"; }",
        "jakarta/ws/rs/POST.java",
        "package jakarta.ws.rs; public @interface POST {}",
        "demo/PathWrapper.java",
        "package demo; public @interface PathWrapper { jakarta.ws.rs.Path value(); }",
        "demo/WrappedPath.java", """
            package demo;
            import jakarta.ws.rs.Path;
            import jakarta.ws.rs.POST;
            @PathWrapper(@Path("/inner")) @Path("/real")
            public class WrappedPath {
              @POST public String hello() { return ""; }
            }
            """);
    AnalysisContext context = context(
        "route-mirror-answer", AnalysisContext.Framework.QUARKUS, files);
    System.setProperty(FLAG, "false"); // opt-out golden (#66)
    List<String> off = pathsOf(new SourceMetadataScanner(context),
        AnalysisContext.Framework.QUARKUS);
    System.setProperty(FLAG, "true");
    List<String> on = pathsOf(new SourceMetadataScanner(context),
        AnalysisContext.Framework.QUARKUS);
    assertEquals(2, off.size(), off.toString());
    assertTrue(off.contains("/real") && off.contains("/inner"), off.toString());
    // The mirror's true class path replaces the contaminated textual
    // union: only the /real-prefixed route variant survives.
    assertEquals(List.of("/real"), on,
        "the provable route conflict answers from the mirror: " + on);
  }

  // ------------------------------------------------------------------
  // Cell 7: route paths — the UNPROVABLE conflict (decoded-quote
  // covering mirror) keeps the textual re-guess MARKED: the route
  // facts carry route_values_mirror_unattributed evidence (the
  // visibility channel); flag-off constructs no evidence.
  // ------------------------------------------------------------------

  @Tag("sootup")
  @Test
  void routeUnrenderableConflictMarksTheTextualResidual() throws IOException {
    Map<String, String> files = Map.of(
        "jakarta/ws/rs/Path.java",
        "package jakarta.ws.rs; public @interface Path { String value() default \"\"; }",
        "jakarta/ws/rs/POST.java",
        "package jakarta.ws.rs; public @interface POST {}",
        "demo/PathWrapper.java",
        "package demo; public @interface PathWrapper { jakarta.ws.rs.Path value(); }",
        "demo/QuotedPath.java", """
            package demo;
            import jakarta.ws.rs.Path;
            import jakarta.ws.rs.POST;
            @PathWrapper(@Path("/inner")) @Path("a\\"b")
            public class QuotedPath {
              @POST public String hello() { return ""; }
            }
            """);
    AnalysisContext context = context(
        "route-unrenderable", AnalysisContext.Framework.QUARKUS, files);
    System.setProperty(FLAG, "false"); // opt-out golden (#66)
    List<String> off = pathsOf(new SourceMetadataScanner(context),
        AnalysisContext.Framework.QUARKUS);
    assertEquals(2, off.size(), off.toString());
    System.setProperty(FLAG, "true");
    // Implementation review round 1, finding 1: the textual residual
    // is pinned, not just "routes exist" — the surviving variants are
    // exactly the flag-off textual union.
    List<String> on = pathsOf(new SourceMetadataScanner(context),
        AnalysisContext.Framework.QUARKUS);
    assertEquals(off, on,
        "the unprovable conflict keeps the textual union variants: " + on);
    for (SemanticCallFacts.Fact fact : routes(context)) {
      assertEquals("route_values_mirror_unattributed",
          attribute(fact, "javacRouteAbstention"),
          "the unprovable route conflict marks the textual residual: "
              + fact.evidence());
      assertEquals("demo.QuotedPath",
          attribute(fact, "javacRouteAbstentionMember"),
          fact.evidence().toString());
    }
    System.setProperty(FLAG, "false"); // opt-out golden (#66)
    for (SemanticCallFacts.Fact fact : routes(context)) {
      assertNull(attribute(fact, "javacRouteAbstention"),
          "flag-off constructs no route abstention: " + fact.evidence());
    }
  }

  // ------------------------------------------------------------------
  // Cell 7b: the provable mirror-answer whose true value is an
  // EXPLICIT EMPTY ARRAY (value={}) flows into the pre-existing F8
  // drop semantics exactly like the clean site: every method route of
  // the class drops flag-on, while the flag-off textual union keeps
  // the fabricated /inner routes (the discriminating family of
  // PLAN-209 §5-R1a).
  // ------------------------------------------------------------------

  @Tag("sootup")
  @Test
  void routeEmptyMirrorAnswerDropsLikeTheCleanSite() throws IOException {
    Map<String, String> files = Map.of(
        "org/springframework/web/bind/annotation/RestController.java",
        "package org.springframework.web.bind.annotation;"
            + " public @interface RestController {}",
        "org/springframework/web/bind/annotation/RequestMapping.java",
        "package org.springframework.web.bind.annotation;"
            + " public @interface RequestMapping {"
            + " String[] value() default {}; String[] path() default {}; }",
        "org/springframework/web/bind/annotation/GetMapping.java",
        "package org.springframework.web.bind.annotation;"
            + " public @interface GetMapping { String[] value() default {}; }",
        "demo/MappingWrapper.java", """
            package demo;
            import org.springframework.web.bind.annotation.RequestMapping;
            public @interface MappingWrapper { RequestMapping value(); }
            """,
        "demo/EmptyPathController.java", """
            package demo;
            import org.springframework.web.bind.annotation.RestController;
            import org.springframework.web.bind.annotation.RequestMapping;
            import org.springframework.web.bind.annotation.GetMapping;
            @RestController @MappingWrapper(@RequestMapping("/inner"))
            @RequestMapping(value={})
            public class EmptyPathController {
              @GetMapping("/m") public String hello() { return ""; }
            }
            """);
    AnalysisContext context = context(
        "route-empty-answer", AnalysisContext.Framework.SPRING_BOOT, files);
    System.setProperty(FLAG, "false"); // opt-out golden (#66)
    List<String> off = pathsOf(new SourceMetadataScanner(context),
        AnalysisContext.Framework.SPRING_BOOT);
    assertEquals(List.of("/inner/m"), off,
        "the flag-off textual union keeps the fabricated variant: " + off);
    System.setProperty(FLAG, "true");
    List<SemanticCallFacts.Fact> on = routes(context);
    assertTrue(on.isEmpty(),
        "the mirror's true explicit-empty path drops the class routes "
            + "exactly like the clean value={} site (F8 semantics): " + on);
  }

  // ------------------------------------------------------------------
  // Cell 8: a Spring METHOD-level nested mapping conflict
  // mirror-answers (the method block holds both textual occurrences,
  // the mirror holds the true method path).
  // ------------------------------------------------------------------

  @Tag("sootup")
  @Test
  void routeMethodValuesConflictAnswersFromTheMirror() throws IOException {
    Map<String, String> files = Map.of(
        "org/springframework/web/bind/annotation/RestController.java",
        "package org.springframework.web.bind.annotation;"
            + " public @interface RestController {}",
        "org/springframework/web/bind/annotation/RequestMapping.java",
        "package org.springframework.web.bind.annotation;"
            + " public @interface RequestMapping {"
            + " String[] value() default {}; String[] path() default {}; }",
        "demo/MappingWrapper.java", """
            package demo;
            import org.springframework.web.bind.annotation.RequestMapping;
            public @interface MappingWrapper { RequestMapping value(); }
            """,
        "demo/MethodController.java", """
            package demo;
            import org.springframework.web.bind.annotation.RestController;
            import org.springframework.web.bind.annotation.RequestMapping;
            @RestController public class MethodController {
              @MappingWrapper(@RequestMapping("/inner"))
              @RequestMapping(path = "/real")
              public String hello() { return ""; }
            }
            """);
    AnalysisContext context = context(
        "route-method-answer", AnalysisContext.Framework.SPRING_BOOT, files);
    System.setProperty(FLAG, "false"); // opt-out golden (#66)
    List<String> off = pathsOf(new SourceMetadataScanner(context),
        AnalysisContext.Framework.SPRING_BOOT);
    // RequestMapping without a method attribute maps ALL supported
    // http methods (7) — the golden is the DISTINCT path set.
    assertEquals(List.of("/inner", "/real"), off.stream().distinct().toList(),
        off.toString());
    System.setProperty(FLAG, "true");
    List<String> on = pathsOf(new SourceMetadataScanner(context),
        AnalysisContext.Framework.SPRING_BOOT);
    assertEquals(List.of("/real"), on.stream().distinct().toList(),
        "the method-level conflict mirror-answers: " + on);
    for (SemanticCallFacts.Fact fact : routes(context)) {
      assertNull(attribute(fact, "javacRouteAbstention"),
          "a provable route conflict constructs no abstention: "
              + fact.evidence());
    }
  }

  // ------------------------------------------------------------------
  // Cell 9 (rider): the aggregated parameter-decline identity carries
  // EVERY declined parameter index — two declined parameters of one
  // constructor are distinguishable ([0,1]); the single-decline
  // spelling ([0]) is pinned by the edited slice-1 cell.
  // ------------------------------------------------------------------

  @Test
  void aggregatedParameterDeclineIdentityCarriesTheIndex()
      throws IOException {
    AnalysisContext context = springContext("rider-index", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "demo/Greeter.java", "package demo; public interface Greeter { }",
        // BARE escape-spelled annotations (argument parentheses would
        // truncate the unparen-aware parameter slice — PLAN-197 §10
        // probe 2); BOTH parameters decline.
        "demo/EscapedTwo.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class EscapedTwo {
              @Autowired public EscapedTwo(@Fo\\u006f Greeter a, @Ba\\u0072 Greeter b) { }
            }
            """,
        "demo/Foo.java",
        "package demo; public @interface Foo { String value() default \"\"; }",
        "demo/Bar.java",
        "package demo; public @interface Bar { String value() default \"\"; }"),
        List.of());
    System.setProperty(FLAG, "true");
    SourceMetadataScannerState.InjectionPoint on = new SourceMetadataScanner(
        context).injectionPoints(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(point -> point.ownerType().equals("demo.EscapedTwo"))
        .findFirst().orElseThrow();
    assertTrue(on.qualifierAbstention().present(), on.toString());
    assertEquals("qualifier_mirror_unattributed",
        on.qualifierAbstention().code());
    assertEquals("demo.EscapedTwo#EscapedTwo(2)[0,1]",
        on.qualifierAbstention().member(),
        "the aggregated identity names BOTH declined parameters: " + on);
  }

  // ------------------------------------------------------------------
  // Cell 7c (CodeRabbit CR-2, MINOR): the route-candidate dedup must
  // not discard a duplicate's abstention marker — when a clean
  // annotation's variant claims the route key first and a conflicted
  // annotation's textual fallback produces the SAME key, the retained
  // fact carries the marker.
  // ------------------------------------------------------------------

  @Tag("sootup")
  @Test
  void duplicateRouteCandidatesMergeTheMarker() throws IOException {
    Map<String, String> files = Map.of(
        "org/springframework/web/bind/annotation/RestController.java",
        "package org.springframework.web.bind.annotation;"
            + " public @interface RestController {}",
        "org/springframework/web/bind/annotation/RequestMapping.java",
        "package org.springframework.web.bind.annotation;"
            + " public @interface RequestMapping {"
            + " String[] value() default {}; String[] path() default {};"
            + " String name() default \"\";"
            + " org.springframework.web.bind.annotation.RequestMethod[]"
            + " method() default {}; }",
        "org/springframework/web/bind/annotation/RequestMethod.java",
        "package org.springframework.web.bind.annotation;"
            + " public enum RequestMethod { GET, POST, PUT, PATCH, DELETE,"
            + " HEAD, OPTIONS }",
        "org/springframework/web/bind/annotation/GetMapping.java",
        "package org.springframework.web.bind.annotation;"
            + " public @interface GetMapping { String[] value() default {}; }",
        "demo/DedupWrapper.java", """
            package demo;
            import org.springframework.web.bind.annotation.RequestMapping;
            public @interface DedupWrapper { RequestMapping value(); }
            """,
        // The clean direct @GetMapping claims GET /x first; the
        // wrapper-nested + quote-bearing direct @RequestMapping pair
        // conflicts unprovably, and its GET-only textual fallback
        // re-guesses the SAME route key — the dedup must keep the
        // marker.
        "demo/DedupController.java", """
            package demo;
            import org.springframework.web.bind.annotation.RestController;
            import org.springframework.web.bind.annotation.RequestMapping;
            import org.springframework.web.bind.annotation.RequestMethod;
            import org.springframework.web.bind.annotation.GetMapping;
            @RestController public class DedupController {
              @GetMapping("/x")
              @DedupWrapper(@RequestMapping(path = "/x",
                  method = RequestMethod.GET))
              @RequestMapping(path = "/x", method = RequestMethod.GET,
                  name = "a\\"b")
              public String hello() { return ""; }
            }
            """);
    AnalysisContext context = context(
        "route-dedup-merge", AnalysisContext.Framework.SPRING_BOOT, files);
    System.setProperty(FLAG, "true");
    // CR-round follow-up F4: the dedup outcome is pinned exactly — ONE
    // GET /x route, carrying the merged marker with the method
    // identity (not just "some fact is marked").
    List<SourceMetadataScannerState.Route> onRoutes = new SourceMetadataScanner(
        context).routes(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(route -> route.path().equals("/x"))
        .toList();
    assertEquals(1, onRoutes.size(), onRoutes.toString());
    assertTrue(onRoutes.get(0).valuesAbstention().present(),
        "the duplicate's marker survives the dedup (merged into the "
            + "retained candidate): " + onRoutes.get(0));
    assertEquals("demo.DedupController#hello(0)",
        onRoutes.get(0).valuesAbstention().member());
    List<SemanticCallFacts.Fact> on = routes(context);
    assertEquals(1, on.size(), on.toString());
    assertEquals("route_values_mirror_unattributed",
        attribute(on.get(0), "javacRouteAbstention"),
        on.get(0).evidence().toString());
  }

  // ------------------------------------------------------------------
  // Cell 7d (CodeRabbit CR-3, MINOR): the media evidence follows the
  // SELECTED values block — a clean non-empty method @Produces
  // overrides the class values (overrideValues), so the class's
  // unprovable conflict does not mark the route.
  // ------------------------------------------------------------------

  @Tag("sootup")
  @Test
  void mediaEvidenceFollowsTheSelectedValuesBlock() throws IOException {
    Map<String, String> files = Map.of(
        "jakarta/ws/rs/Path.java",
        "package jakarta.ws.rs; public @interface Path { String value() default \"\"; }",
        "jakarta/ws/rs/POST.java",
        "package jakarta.ws.rs; public @interface POST {}",
        "jakarta/ws/rs/Produces.java",
        "package jakarta.ws.rs; public @interface Produces"
            + " { String[] value() default {}; }",
        "demo/ProducesWrapper.java",
        "package demo; public @interface ProducesWrapper"
            + " { jakarta.ws.rs.Produces value(); }",
        "demo/MediaController.java", """
            package demo;
            import jakarta.ws.rs.Path;
            import jakarta.ws.rs.POST;
            import jakarta.ws.rs.Produces;
            @Path("/real") @ProducesWrapper(@Produces("text/plain"))
            @Produces("a\\"b")
            public class MediaController {
              @POST @Produces("application/json")
              public String hello() { return ""; }
            }
            """);
    AnalysisContext context = context(
        "route-media-block", AnalysisContext.Framework.QUARKUS, files);
    System.setProperty(FLAG, "true");
    // CR-round follow-up F4: the selected values are pinned too — the
    // route's produces are the METHOD's clean application/json, not
    // just "no marker".
    List<SourceMetadataScannerState.Route> onRoutes = new SourceMetadataScanner(
        context).routes(AnalysisContext.Framework.QUARKUS);
    assertFalse(onRoutes.isEmpty(), onRoutes.toString());
    assertEquals(List.of("application/json"), onRoutes.get(0).produces(),
        onRoutes.toString());
    List<SemanticCallFacts.Fact> on = routes(context);
    assertFalse(on.isEmpty(), on.toString());
    for (SemanticCallFacts.Fact fact : on) {
      assertNull(attribute(fact, "javacRouteAbstention"),
          "the route uses the METHOD's clean media values (override): "
              + fact.evidence());
    }
  }

  // ------------------------------------------------------------------
  // Cell 7e (CodeRabbit CR-4, MINOR): class-block evidence takes
  // precedence over method-block evidence across value kinds — when
  // the class @Produces conflicts unprovably and the method @Consumes
  // does too, the route's abstention names the TYPE (class block),
  // not the method, whichever kind is merged first.
  // ------------------------------------------------------------------

  @Tag("sootup")
  @Test
  void classBlockEvidencePrecedesMethodBlockAcrossKinds() throws IOException {
    Map<String, String> files = Map.of(
        "jakarta/ws/rs/Path.java",
        "package jakarta.ws.rs; public @interface Path { String value() default \"\"; }",
        "jakarta/ws/rs/POST.java",
        "package jakarta.ws.rs; public @interface POST {}",
        "jakarta/ws/rs/Produces.java",
        "package jakarta.ws.rs; public @interface Produces"
            + " { String[] value() default {}; }",
        "jakarta/ws/rs/Consumes.java",
        "package jakarta.ws.rs; public @interface Consumes"
            + " { String[] value() default {}; }",
        "demo/ProducesWrapper.java",
        "package demo; public @interface ProducesWrapper"
            + " { jakarta.ws.rs.Produces value(); }",
        "demo/ConsumesWrapper.java",
        "package demo; public @interface ConsumesWrapper"
            + " { jakarta.ws.rs.Consumes value(); }",
        "demo/SlotController.java", """
            package demo;
            import jakarta.ws.rs.Path;
            import jakarta.ws.rs.POST;
            import jakarta.ws.rs.Produces;
            import jakarta.ws.rs.Consumes;
            @Path("/real") @ProducesWrapper(@Produces("text/plain"))
            @Produces("a\\"b")
            public class SlotController {
              @POST @ConsumesWrapper(@Consumes("x")) @Consumes("a\\"b")
              public String hello() { return ""; }
            }
            """);
    AnalysisContext context = context(
        "route-slot-precedence", AnalysisContext.Framework.QUARKUS, files);
    System.setProperty(FLAG, "true");
    List<SemanticCallFacts.Fact> on = routes(context);
    assertFalse(on.isEmpty(), on.toString());
    for (SemanticCallFacts.Fact fact : on) {
      assertEquals("demo.SlotController",
          attribute(fact, "javacRouteAbstentionMember"),
          "class-block evidence precedes method-block across kinds: "
              + fact.evidence());
    }
  }

  // ------------------------------------------------------------------
  // Helpers (the slice-2 class's shapes; the fact matcher is
  // owner-exact anchored — PLAN-209 §3.4, plan review round 4).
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
        .filter(item -> item.callee().startsWith(owner + "#")
            || item.caller().contains(":" + owner + "#"))
        .toList();
  }

  private List<SemanticCallFacts.Fact> routes(AnalysisContext context) {
    return new JavaAnalysisAdapter().analyze(context).frameworkFacts()
        .stream()
        .filter(item -> item.relationshipType().equals("framework_entrypoint"))
        .toList();
  }

  private List<String> pathsOf(
      SourceMetadataScanner scanner, AnalysisContext.Framework framework) {
    return scanner.routes(framework).stream()
        .map(SourceMetadataScannerState.Route::path)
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
    return context(id, AnalysisContext.Framework.SPRING_BOOT, files, rows);
  }

  private AnalysisContext context(
      String id,
      AnalysisContext.Framework framework,
      Map<String, String> files) throws IOException {
    return context(id, framework, files, List.of());
  }

  private AnalysisContext context(
      String id,
      AnalysisContext.Framework framework,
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
        .frameworkVersion(framework == AnalysisContext.Framework.SPRING_BOOT
            ? "3.4.0" : "3.40.1")
        .fixtureId("javac-values-mirror-answer-test")
        .javaRelease(17)
        .repositoryRoot(root)
        .applicationClasses(Files.createDirectories(root.resolve("classes")))
        .selectedProfile("test")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot,
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .frameworkBindingMetadata(new AnalysisContext.FrameworkBindingMetadata(
            "0.1.0", rows, List.of(), List.of()))
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "spring-bean-annotations",
            "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED,
            "src/main/java"))
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
  }

  /**
   * #301 CR round 3 (thread 4973039330): the ladder trust loop drops
   * occurrences the INHERITED member-type shadow rejects. A
   * superclass-declared {@code @interface Consumes} namesake makes the
   * method's simple {@code @Consumes("shadow")} bind the member type;
   * the canonical lookup already rejects it, and the trust loop must
   * agree — the shadow value never surfaces as the route's media. The
   * control pins the no-shadow literal: {@code application/json} still
   * produces {@code application/json}.
   */
  @org.junit.jupiter.api.Test
  void ladderDoesNotTrustInheritedNamesakeMediaValues() throws IOException {
    java.util.Map<String, String> shadowFiles = new java.util.LinkedHashMap<>();
    shadowFiles.put("demo/Top301z.java", """
        package demo;
        public class Top301z {
          public @interface Consumes { }
        }
        """);
    shadowFiles.put("demo/Resource301z.java", """
        package demo;
        import jakarta.ws.rs.Consumes;
        import jakarta.ws.rs.GET;
        import jakarta.ws.rs.Path;
        import jakarta.ws.rs.*;
        @Path("/res")
        public class Resource301z extends Top301z {
          @GET
          @Consumes("shadow")
          public String get() { return "x"; }
        }
        """);
    AnalysisContext shadowContext = context(
        "route-media-shadow", AnalysisContext.Framework.QUARKUS, shadowFiles);
    System.setProperty(FLAG, "true");
    List<SourceMetadataScannerState.Route> shadowRoutes =
        new SourceMetadataScanner(shadowContext).routes(AnalysisContext.Framework.QUARKUS);
    assertFalse(shadowRoutes.isEmpty(), shadowRoutes.toString());
    assertTrue(shadowRoutes.get(0).consumes().stream()
            .noneMatch(value -> value.contains("shadow")),
        "the inherited namesake's shadow value never surfaces as the "
            + "route's media (the ladder trust loop drops the shadowed "
            + "simple occurrence); routes: " + shadowRoutes);

    java.util.Map<String, String> cleanFiles = new java.util.LinkedHashMap<>();
    cleanFiles.put("demo/Resource301z.java", """
        package demo;
        import jakarta.ws.rs.Consumes;
        import jakarta.ws.rs.GET;
        import jakarta.ws.rs.Path;
        import jakarta.ws.rs.*;
        @Path("/res")
        public class Resource301z {
          @GET
          @Consumes("application/json")
          public String get() { return "x"; }
        }
        """);
    AnalysisContext cleanContext = context(
        "route-media-clean", AnalysisContext.Framework.QUARKUS, cleanFiles);
    List<SourceMetadataScannerState.Route> cleanRoutes =
        new SourceMetadataScanner(cleanContext).routes(AnalysisContext.Framework.QUARKUS);
    assertFalse(cleanRoutes.isEmpty(), cleanRoutes.toString());
    assertEquals(List.of("application/json"), cleanRoutes.get(0).consumes(),
        "the no-shadow literal still produces application/json (the "
            + "per-occurrence drop never over-drops); routes: " + cleanRoutes);
  }
}

