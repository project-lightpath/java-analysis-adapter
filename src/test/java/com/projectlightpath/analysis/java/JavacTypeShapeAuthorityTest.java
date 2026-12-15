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
 * Issue #210 (slice 4 of the #197 umbrella): javac's resolved type shape
 * is PRIMARY for erased raw type identity in the bounded-model matching
 * ladder; the textual resolver fills vacuums only. The divergence shape
 * is a nested-type shadow over a single-type import (JLS 6.4.1): a
 * consumer extending {@code Outer} inherits the nested {@code Inner},
 * which shadows {@code import other.Inner} — javac resolves
 * {@code demo.Outer.Inner} while the textual 2-arg rung answers
 * {@code other.Inner}. Pre-flip, the wrong textual identity won the
 * ladder and emitted a DEFINITE fact on the WRONG callee (the
 * wrong-canonical-value and wrong-DEFINITE defect classes); post-flip
 * the shape answers, the true bean is recovered, and generic or
 * row-ambiguous divergences abstain instead of fabricating certainty.
 *
 * <p>The flag-off arm keeps the textual answer (the #66 opt-out golden,
 * the slice-1 "Fo" precedent), and vacuum sites (escape-spelled types)
 * keep the repair channel untouched — a vacuum is not a divergence.
 *
 * <p>Same-thread and {@link Isolated isolated}: the class writes the
 * {@code flpath.java.symbolindex} flag, which production scan code reads.
 */
@Isolated
@Execution(ExecutionMode.SAME_THREAD)
class JavacTypeShapeAuthorityTest {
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
  // Cell 1: the wrong-DEFINITE retire. Divergent site, only the WRONG
  // bean exists, with an active binding row vouching for it — pre-flip
  // the ladder grants DEFINITE on the wrong callee.
  // ------------------------------------------------------------------

  @Tag("sootup")
  @Test
  void nestedShadowWrongBeanCannotFabricateDefinite() throws IOException {
    AnalysisContext context = context("cell1", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "demo/Outer.java", """
            package demo;
            public class Outer { public static class Inner { } }
            """,
        "other/Inner.java", """
            package other;
            import org.springframework.stereotype.Component;
            @Component public class Inner { }
            """,
        "demo/Consumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            import other.Inner;
            @Component public class Consumer extends Outer {
              @Autowired public Consumer(Inner inner) { }
            }
            """),
        List.of(new AnalysisContext.BindingCandidateMetadata(
            "wrongBean", "other.Inner", List.of(), List.of(), "bean",
            "other.Inner", null, null, List.of(), List.of(),
            true, false, false, null, null)));
    System.setProperty(FLAG, "true");
    SemanticCallFacts.Fact fact = injectionFact(context, "demo.Consumer");
    // The shape (demo.Outer.Inner) answers the identity; the wrong bean
    // (other.Inner) is never the callee and never a DEFINITE.
    assertFalse(fact.callee().contains("other.Inner"), fact.toString());
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, fact.certainty(),
        fact.toString());
    // The override is explainable, not silent: the divergence evidence
    // carries the javac-proven identity (plan §3.4).
    assertEquals("true", attribute(fact, "javacTypeShapeDivergence"),
        fact.evidence().toString());
    assertEquals("demo.Outer.Inner", attribute(fact, "javacTypeShape"),
        fact.evidence().toString());
    assertTrue(fact.limitation().contains("demo.Outer.Inner"),
        "the no-match limitation names the javac-proven identity: "
            + fact.limitation());
  }

  // ------------------------------------------------------------------
  // Cell 2: flag-off golden — the textual wrong answer is the
  // documented opt-out golden (green at HEAD, regression guard).
  // ------------------------------------------------------------------

  @Tag("sootup")
  @Test
  void nestedShadowFlagOffKeepsTheTextualGolden() throws IOException {
    AnalysisContext context = context("cell2", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "demo/Outer.java", """
            package demo;
            public class Outer { public static class Inner { } }
            """,
        "other/Inner.java", """
            package other;
            import org.springframework.stereotype.Component;
            @Component public class Inner { }
            """,
        "demo/ConsumerOff.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            import other.Inner;
            @Component public class ConsumerOff extends Outer {
              @Autowired public ConsumerOff(Inner inner) { }
            }
            """),
        List.of(new AnalysisContext.BindingCandidateMetadata(
            "wrongBean", "other.Inner", List.of(), List.of(), "bean",
            "other.Inner", null, null, List.of(), List.of(),
            true, false, false, null, null)));
    System.setProperty(FLAG, "false"); // opt-out golden (#66)
    SemanticCallFacts.Fact fact = injectionFact(context, "demo.ConsumerOff");
    assertTrue(fact.callee().contains("other.Inner"),
        "the flag-off golden keeps the textual (wrong) answer: " + fact);
    assertEquals(SemanticCallFacts.Certainty.DEFINITE, fact.certainty(),
        "the flag-off wrong-but-golden textual DEFINITE: " + fact);
    assertNull(attribute(fact, "javacTypeShapeDivergence"),
        "flag-off constructs no divergence evidence: " + fact.evidence());
  }

  // ------------------------------------------------------------------
  // Cell 3: the true-bean recovery. Divergent site, the true bean
  // exists as a producer — pre-flip it is invisible (lost fact) and the
  // wrong bean carries the DEFINITE; post-flip the true bean matches.
  // ------------------------------------------------------------------

  @Tag("sootup")
  @Test
  void trueBeanRecoveredUnderDivergentIdentity() throws IOException {
    AnalysisContext context = context("cell3", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "org/springframework/context/annotation/Bean.java",
        "package org.springframework.context.annotation;"
            + " public @interface Bean {}",
        "demo/Outer.java", """
            package demo;
            public class Outer { public static class Inner { } }
            """,
        "other/Inner.java", """
            package other;
            import org.springframework.stereotype.Component;
            @Component public class Inner { }
            """,
        "demo/Config.java", """
            package demo;
            import org.springframework.context.annotation.Bean;
            public class Config {
              @Bean public Outer.Inner trueBean() { return new Outer.Inner(); }
            }
            """,
        "demo/Consumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            import other.Inner;
            @Component public class Consumer extends Outer {
              @Autowired public Consumer(Inner inner) { }
            }
            """), List.of());
    System.setProperty(FLAG, "true");
    SemanticCallFacts.Fact fact = injectionFact(context, "demo.Consumer");
    assertTrue(fact.callee().contains("trueBean"),
        "the true bean (demo.Outer.Inner) is the recovered callee: " + fact);
    assertFalse(fact.callee().contains("other.Inner"),
        "the wrong bean is not in the match set: " + fact);
  }

  // ------------------------------------------------------------------
  // Cell 4: the hidden-competitor lesson (PR #200 CR-1) on the type
  // ladder: a metadata-only row for the TRUE identity must be COUNTED
  // as an eligible competitor — never an unopposed DEFINITE.
  // ------------------------------------------------------------------

  @Tag("sootup")
  @Test
  void competitorRowCountedUnderShapeIdentity() throws IOException {
    AnalysisContext context = context("cell4", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "org/springframework/context/annotation/Bean.java",
        "package org.springframework.context.annotation;"
            + " public @interface Bean {}",
        "demo/Outer.java", """
            package demo;
            public class Outer { public static class Inner { } }
            """,
        "other/Inner.java", """
            package other;
            import org.springframework.stereotype.Component;
            @Component public class Inner { }
            """,
        "demo/Config.java", """
            package demo;
            import org.springframework.context.annotation.Bean;
            public class Config {
              @Bean public Outer.Inner trueBean() { return new Outer.Inner(); }
            }
            """,
        "demo/Consumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            import other.Inner;
            @Component public class Consumer extends Outer {
              @Autowired public Consumer(Inner inner) { }
            }
            """),
        // A bean-kind row for the TRUE identity: never represented by the
        // scanned PRODUCER (the producer-kind guard), so it stays a
        // metadata-only competitor under the shape-proven identity.
        List.of(new AnalysisContext.BindingCandidateMetadata(
            "rowOnlyBean", "demo.Outer.Inner", List.of(), List.of(), "bean",
            "demo.Outer.Inner", null, null, List.of(), List.of(),
            true, false, false, null, null)));
    System.setProperty(FLAG, "true");
    SemanticCallFacts.Fact fact = injectionFact(context, "demo.Consumer");
    assertTrue(fact.callee().contains("trueBean"), fact.toString());
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty(),
        "the counted row-only competitor deflates the ladder to POSSIBLE — "
            + "never an unopposed DEFINITE: " + fact);
  }

  // ------------------------------------------------------------------
  // Cell 5: the CANDIDATE side of the ladder. A producer whose return
  // spelling diverges (declared in a class extending Outer with the
  // shadow import, returning the inherited Inner) — the candidate's raw
  // identity is the shape, so it matches a demo.Outer.Inner injection.
  // ------------------------------------------------------------------

  @Tag("sootup")
  @Test
  void candidateSideDivergenceYieldsToShape() throws IOException {
    AnalysisContext context = context("cell5", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "org/springframework/context/annotation/Bean.java",
        "package org.springframework.context.annotation;"
            + " public @interface Bean {}",
        "demo/Outer.java", """
            package demo;
            public class Outer { public static class Inner { } }
            """,
        "other/Inner.java", """
            package other;
            public class Inner { }
            """,
        "demo/Config.java", """
            package demo;
            import org.springframework.context.annotation.Bean;
            import other.Inner;
            public class Config extends Outer {
              @Bean public Inner trueBean() { return new Inner(); }
            }
            """,
        "demo/Consumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class Consumer {
              @Autowired public Consumer(Outer.Inner inner) { }
            }
            """), List.of());
    System.setProperty(FLAG, "true");
    SemanticCallFacts.Fact fact = injectionFact(context, "demo.Consumer");
    assertTrue(fact.callee().contains("trueBean"),
        "the candidate's shape (demo.Outer.Inner, javac-resolved) answers "
            + "its raw identity — the producer matches the true-type "
            + "injection: " + fact);
  }

  // ------------------------------------------------------------------
  // Cell 6: no-decline control — a plain site is byte-identical, both
  // flags, no divergence evidence (green at HEAD, regression guard).
  // ------------------------------------------------------------------

  @Tag("sootup")
  @Test
  void plainSiteIsUnchangedFlagOn() throws IOException {
    AnalysisContext context = context("cell6", Map.of(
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
        "demo/PlainConsumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class PlainConsumer {
              @Autowired public PlainConsumer(Greeter greeter) { }
            }
            """), List.of());
    System.setProperty(FLAG, "true");
    SemanticCallFacts.Fact on = injectionFact(context, "demo.PlainConsumer");
    assertTrue(on.callee().contains("Greeter"), on.toString());
    assertNull(attribute(on, "javacTypeShapeDivergence"),
        "an agreeing site constructs no divergence evidence: " + on);
    System.setProperty(FLAG, "false");
    SemanticCallFacts.Fact off = injectionFact(context, "demo.PlainConsumer");
    assertEquals(off.callee(), on.callee(),
        "the plain site is flag-invariant: " + on + " vs " + off);
    assertEquals(off.certainty(), on.certainty(),
        "the plain site is flag-invariant: " + on + " vs " + off);
  }

  // ------------------------------------------------------------------
  // Cell 7: the vacuum-repair control. An escape-spelled parameter TYPE
  // is a textual VACUUM the shape fills (the #61 repair) — NOT a
  // divergence: javac disproved nothing (green at HEAD, regression
  // guard pinning the plan-review-5 finding-1 empty-case policy).
  // ------------------------------------------------------------------

  @Tag("sootup")
  @Test
  void vacuumRepairStillWorks() throws IOException {
    AnalysisContext context = context("cell7", Map.of(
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
        "demo/EscapedTypeConsumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class EscapedTypeConsumer {
              @Autowired public EscapedTypeConsumer(Gr\\u0065eter greeter) { }
            }
            """), List.of());
    System.setProperty(FLAG, "true");
    SemanticCallFacts.Fact on = injectionFact(
        context, "demo.EscapedTypeConsumer");
    assertTrue(on.callee().contains("demo.Greeter"),
        "the vacuum repair keeps answering from the shape: " + on);
    assertNull(attribute(on, "javacTypeShapeDivergence"),
        "a vacuum is not a divergence — no evidence is fabricated: "
            + on.evidence());
    System.setProperty(FLAG, "false");
    SemanticCallFacts.Fact off = injectionFact(
        context, "demo.EscapedTypeConsumer");
    assertFalse(off.callee().contains("demo.Greeter"),
        "the flag-off textual blindness is the golden: " + off);
  }

  // ------------------------------------------------------------------
  // Cell 8: the generic-identity cap. A generic request at a divergent
  // site keeps its WRONG textual canonical identity (the erased shape
  // cannot answer the type arguments) — the comparison is unproven, so
  // certainty abstains (plan §3.4, plan-review round 1 finding 2).
  // ------------------------------------------------------------------

  @Tag("sootup")
  @Test
  void genericRequestKeepsTextualIdentity() throws IOException {
    AnalysisContext context = context("cell8", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "demo/Outer.java", """
            package demo;
            public class Outer { public static class Inner<T> { } }
            """,
        "other/Inner.java", """
            package other;
            public class Inner<T> { }
            """,
        "demo/WrongBean.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component public class WrongBean implements other.Inner<String> { }
            """,
        "demo/Consumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            import other.Inner;
            @Component public class Consumer extends Outer {
              @Autowired public Consumer(Inner<String> inner) { }
            }
            """),
        List.of(new AnalysisContext.BindingCandidateMetadata(
            "wrongBean", "demo.WrongBean", List.of(), List.of(), "bean",
            "demo.WrongBean", null, null, List.of(), List.of(),
            true, false, false, null, null)));
    System.setProperty(FLAG, "true");
    SemanticCallFacts.Fact fact = injectionFact(context, "demo.Consumer");
    // Pre-flip: the wrong bean's contract matches the WRONG textual
    // identity and the ladder grants DEFINITE. Post-flip: the generic
    // identity is javac-disproven at the raw level — UNRESOLVED, never
    // a DEFINITE built on the unproven comparison.
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, fact.certainty(),
        fact.toString());
    assertEquals("true", attribute(fact, "javacTypeShapeDivergence"),
        fact.evidence().toString());
  }

  // ------------------------------------------------------------------
  // Cell 9: sole-authority row competitors. (a) At a divergent site the
  // row for the TRUE identity is counted (POSSIBLE, never unopposed
  // DEFINITE); (b) at an AGREEING site an unresolvable simple-spelling
  // row is counted as a competitor (the §3.3a deflation — the match set
  // itself is unchanged), while flag-off keeps it uncounted.
  // ------------------------------------------------------------------

  @Tag("sootup")
  @Test
  void soleAuthorityRowCompetitorsAreCounted() throws IOException {
    // (a) divergent site: the true bean matched, the row-only TRUE-type
    // competitor counted.
    AnalysisContext divergent = context("cell9a", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "org/springframework/context/annotation/Bean.java",
        "package org.springframework.context.annotation;"
            + " public @interface Bean {}",
        "demo/Outer.java", """
            package demo;
            public class Outer { public static class Inner { } }
            """,
        "other/Inner.java", """
            package other;
            import org.springframework.stereotype.Component;
            @Component public class Inner { }
            """,
        "demo/Config.java", """
            package demo;
            import org.springframework.context.annotation.Bean;
            public class Config {
              @Bean public Outer.Inner trueBean() { return new Outer.Inner(); }
            }
            """,
        "demo/Consumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            import other.Inner;
            @Component public class Consumer extends Outer {
              @Autowired public Consumer(Inner inner) { }
            }
            """),
        List.of(new AnalysisContext.BindingCandidateMetadata(
            "rowOnlyBean", "demo.Outer.Inner", List.of(), List.of(), "bean",
            "demo.Outer.Inner", null, null, List.of(), List.of(),
            true, false, false, null, null)));
    System.setProperty(FLAG, "true");
    SemanticCallFacts.Fact fact = injectionFact(divergent, "demo.Consumer");
    assertTrue(fact.callee().contains("trueBean"), fact.toString());
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty(),
        "the divergent half: the counted row-only competitor deflates to "
            + "POSSIBLE: " + fact);

    // (b) agreeing site: an unresolvable simple-spelling row ("greeter")
    // is counted as a metadata-only competitor under the shape-present
    // gate — flag-on POSSIBLE with the match set unchanged, flag-off
    // keeps the row uncounted (DEFINITE golden).
    AnalysisContext agreeing = context("cell9b", Map.of(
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
        "demo/RowConsumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class RowConsumer {
              @Autowired public RowConsumer(Greeter greeter) { }
            }
            """),
        List.of(
            new AnalysisContext.BindingCandidateMetadata(
                "greeterBean", "demo.Greeter", List.of(), List.of(), "bean",
                "demo.Greeter", null, null, List.of(), List.of(),
                true, false, false, null, null),
            new AnalysisContext.BindingCandidateMetadata(
                "ghostBean", "greeter", List.of(), List.of(), "bean",
                "greeter", null, null, List.of(), List.of(),
                true, false, false, null, null)));
    System.setProperty(FLAG, "true");
    SemanticCallFacts.Fact on = injectionFact(agreeing, "demo.RowConsumer");
    assertTrue(on.callee().contains("Greeter"),
        "the agreeing-site match set is unchanged: " + on);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, on.certainty(),
        "the agreeing half: the unresolvable simple-spelling row is "
            + "counted as a competitor under the shape-present gate "
            + "(the sanctioned §3.3a deflation): " + on);
    System.setProperty(FLAG, "false");
    SemanticCallFacts.Fact off = injectionFact(agreeing, "demo.RowConsumer");
    assertEquals(SemanticCallFacts.Certainty.DEFINITE, off.certainty(),
        "flag-off keeps the row uncounted (the textual vacuum gate): "
            + off);
  }

  // ------------------------------------------------------------------
  // Cell 10: the type-ambiguous binding row (plan §3.4a). At a
  // divergent site, a DESELECTING row whose injectionType spelling
  // passed the pre-flip textual filter but fails the shape-first one
  // must not let the flip fabricate a fact the row's deselection should
  // have suppressed — the row's selection state is unknown, so the
  // certainty abstains with evidence.
  // ------------------------------------------------------------------

  @Tag("sootup")
  @Test
  void deselectedRowWithTypeAmbiguousSpellingCannotFabricateAFact()
      throws IOException {
    AnalysisContext context = context("cell10", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "org/springframework/context/annotation/Bean.java",
        "package org.springframework.context.annotation;"
            + " public @interface Bean {}",
        "demo/Outer.java", """
            package demo;
            public class Outer { public static class Inner { } }
            """,
        "other/Inner.java", """
            package other;
            public class Inner { }
            """,
        "demo/Config.java", """
            package demo;
            import org.springframework.context.annotation.Bean;
            public class Config {
              @Bean public Outer.Inner trueBean() { return new Outer.Inner(); }
            }
            """,
        "demo/Consumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            import other.Inner;
            @Component public class Consumer extends Outer {
              @Autowired public Consumer(Inner inner) { }
            }
            """),
        List.of(new AnalysisContext.ResolvedBindingMetadata(
            // The candidateId follows the producer-id spelling
            // (typeName#method(params)) — the scanned candidate renders
            // "demo.Config#trueBean()" (empty producer parameters).
            "binding-1", "demo.Consumer", "<init>", "other.Inner", 0,
            List.of(), "demo.Config#trueBean()",
            false, true, "observed deselection", null, null)));
    System.setProperty(FLAG, "true");
    SemanticCallFacts.Fact fact = injectionFact(context, "demo.Consumer");
    // Pre-flip: the row passes the textual type filter and its
    // deselection suppresses the match (no-match fact). Post-flip the
    // row is newly dropped and the true bean matches — the §3.4a cap
    // keeps the fact UNRESOLVED with the ambiguity evidence, never a
    // DEFINITE against the observed deselection.
    assertTrue(fact.callee().contains("trueBean"), fact.toString());
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, fact.certainty(),
        "the deselected row's selection state is unknown — no fabricated "
            + "DEFINITE: " + fact);
    assertEquals("true", attribute(fact, "javacBindingRowTypeAmbiguous"),
        fact.evidence().toString());
    assertTrue(fact.limitation().contains("unresolved type spelling"),
        fact.limitation());
  }

  // ------------------------------------------------------------------
  // Cell 11 (implementation review round 1, finding 1): a binding row
  // at a VACUUM site that failed HEAD's type filter too is NOT newly
  // dropped — the flip changed nothing there, so no ambiguity evidence
  // and no cap may fire. Guards the §3.4a predicate's pre-flip replica
  // against dropping the shape arm (the AGENTS boundary rule).
  // ------------------------------------------------------------------

  @Tag("sootup")
  @Test
  void vacuumRowTypeSpellingDoesNotFabricateAmbiguity() throws IOException {
    AnalysisContext context = context("cell11", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "org/springframework/context/annotation/Bean.java",
        "package org.springframework.context.annotation;"
            + " public @interface Bean {}",
        "demo/Outer.java", """
            package demo;
            public class Outer { public static class Inner { } }
            """,
        "other/Inner.java", """
            package other;
            public class Inner { }
            """,
        "demo/Config.java", """
            package demo;
            import org.springframework.context.annotation.Bean;
            public class Config {
              @Bean public Outer.Inner trueBean() { return new Outer.Inner(); }
            }
            """,
        // The request is a textual VACUUM (the qualified nested spelling
        // "Outer.Inner" does not resolve textually); the shape fills it.
        "demo/Consumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            import other.Inner;
            @Component public class Consumer {
              @Autowired public Consumer(Outer.Inner inner) { }
            }
            """),
        // The row's "Inner" spelling resolved to the import
        // (other.Inner) differs from the shape — it failed HEAD's type
        // filter (HEAD's source side was the shape: the #61 vacuum
        // repair) and fails the shape-first one identically. NOT newly
        // dropped.
        List.of(new AnalysisContext.ResolvedBindingMetadata(
            "binding-1", "demo.Consumer", "<init>", "Inner", 0,
            List.of(), "demo.Config#trueBean()",
            false, true, "observed deselection", null, null)));
    System.setProperty(FLAG, "true");
    SemanticCallFacts.Fact fact = injectionFact(context, "demo.Consumer");
    assertNull(attribute(fact, "javacBindingRowTypeAmbiguous"),
        "a row that failed the type filter at HEAD too is not newly "
            + "dropped — no fabricated ambiguity: " + fact.evidence());
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, fact.certainty(),
        "the vacuum site carries no §3.4a cap: " + fact);
  }

  // ------------------------------------------------------------------
  // Cell 12 (CodeRabbit CR-1, PR #215): a GENERIC request whose raw is
  // javac-proven equal to a candidate's shape, where the candidate's
  // TEXTUAL raw is disproven (a shadow-spelled producer signature).
  // The generic tail must not compare the disproven textual full
  // identities into a definite FALSE — the comparison is UNKNOWN, so
  // eligibility falls to the contract arm and the competitor stays
  // visible: never an unopposed DEFINITE for the clean producer.
  // ------------------------------------------------------------------

  @Tag("sootup")
  @Test
  void genericCompetitorWithDisprovenCandidateRawStaysVisible()
      throws IOException {
    AnalysisContext context = context("cell12", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "demo/Outer.java", """
            package demo;
            public class Outer { public static class Inner<T> { } }
            """,
        "other/Inner.java", """
            package other;
            public class Inner<T> { }
            """,
        // The shadow producer: its return spelling resolves textually
        // to the WRONG raw (the import), while javac proves
        // demo.Outer.Inner — its active row declares the TRUE contract.
        "demo/ShadowConfig.java", """
            package demo;
            import other.Inner;
            public class ShadowConfig extends Outer {
              @org.springframework.context.annotation.Bean
              public Inner<String> shadowBean() { return new Inner<String>(); }
            }
            """,
        "demo/CleanConfig.java", """
            package demo;
            public class CleanConfig {
              @org.springframework.context.annotation.Bean
              public demo.Outer.Inner<String> cleanBean() {
                return new demo.Outer.Inner<String>();
              }
            }
            """,
        // The request is fully qualified: its textual raw AGREES with
        // the shape, so the requested-side divergence cap does not
        // apply (the CodeRabbit CR-1 shape exactly).
        "demo/Consumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class Consumer {
              @Autowired public Consumer(demo.Outer.Inner<String> inner) { }
            }
            """),
        List.of(
            new AnalysisContext.BindingCandidateMetadata(
                "shadowBean", "demo.Outer.Inner",
                List.of("demo.Outer.Inner<java.lang.String>"), List.of(),
                "producer", "demo.ShadowConfig", "shadowBean", null,
                List.of(), List.of(), true, false, false, null, null),
            new AnalysisContext.BindingCandidateMetadata(
                "cleanBean", "demo.Outer.Inner", List.of(), List.of(),
                "producer", "demo.CleanConfig", "cleanBean", null,
                List.of(), List.of(), true, false, false, null, null)));
    System.setProperty(FLAG, "true");
    List<SemanticCallFacts.Fact> facts =
        facts(context, "demo.Consumer", "dependency_injection");
    assertEquals(2, facts.size(),
        "both producers stay in the match set — the shadow competitor "
            + "is retained through its contract: " + facts);
    assertTrue(facts.stream().anyMatch(
            fact -> fact.callee().contains("shadowBean")),
        "the shadow producer is visible: " + facts);
    assertTrue(facts.stream().noneMatch(
            fact -> fact.certainty() == SemanticCallFacts.Certainty.DEFINITE),
        "a generic comparison on a javac-disproven candidate raw is "
            + "UNKNOWN — never an unopposed DEFINITE for the clean "
            + "producer: " + facts);
  }

  // ------------------------------------------------------------------
  // Cell 13 (CodeRabbit CR-2, PR #215): the candidate's SOURCE contract
  // spellings resolve textually (static-import-blind) while the
  // requested identity is shape-primary. A wrong textual contract
  // binding must not carry a DEFINITE for an incompatible candidate —
  // when the candidate's supertype shapes are available, they decide
  // the source-contract identity.
  // ------------------------------------------------------------------

  @Tag("sootup")
  @Test
  void staticImportContractCannotMatchAShapeProvenRequest() throws IOException {
    AnalysisContext context = context("cell13", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "demo/Inner.java", """
            package demo;
            public interface Inner { }
            """,
        "other/T.java", """
            package other;
            public interface T { }
            """,
        "alt/Base.java", """
            package alt;
            public class Base { public interface Inner { } }
            """,
        // The type parameter T (bound demo.Inner) shadows the import
        // other.T: javac's shape of the injected parameter IS
        // demo.Inner; the textual resolver answers other.T.
        "demo/Consumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            import other.T;
            @Component public class Consumer<T extends demo.Inner> {
              @Autowired public Consumer(T inner) { }
            }
            """,
        // The contract spelling binds to the STATIC import
        // (alt.Base.Inner per javac); the textual scanner ignores
        // static imports and records the same-package demo.Inner.
        "demo/WrongBean.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import static alt.Base.Inner;
            @Component public class WrongBean implements Inner { }
            """),
        List.of(new AnalysisContext.BindingCandidateMetadata(
            "wrongBean", "demo.WrongBean", List.of(), List.of(), "bean",
            "demo.WrongBean", null, null, List.of(), List.of(),
            true, false, false, null, null)));
    System.setProperty(FLAG, "true");
    SemanticCallFacts.Fact fact = injectionFact(context, "demo.Consumer");
    // The requested identity is the shape (demo.Inner, the erased type
    // parameter bound); WrongBean's true contract is alt.Base.Inner —
    // the textual contract binding (demo.Inner) is javac-disproven and
    // must not carry a DEFINITE for the incompatible candidate.
    assertFalse(fact.callee().contains("WrongBean"),
        "a static-import-bound contract cannot match a shape-proven "
            + "request through its textual mis-resolution: " + fact);
    assertTrue(fact.certainty() != SemanticCallFacts.Certainty.DEFINITE,
        "never a DEFINITE on the incompatible candidate: " + fact);
  }

  // ------------------------------------------------------------------
  // Cell 14 (CR-2 follow-up review, finding 2): IMPLICIT_SUPERTYPES
  // omission must not selectively hide competitors under the veto arm.
  // B (extends Foo, Annotation) publishes non-empty [Foo] — the veto
  // would suppress its true textual Annotation match — while Y (extends
  // only Annotation) publishes the EMPTY list and keeps its textual
  // match through the empty-list guard: Y could become the unopposed
  // sole match for an Annotation-typed injection.
  // ------------------------------------------------------------------

  @Tag("sootup")
  @Test
  void implicitSupertypeOmissionDoesNotHideCompetitors() throws IOException {
    AnalysisContext context = context("cell14", Map.of(
        "org/springframework/stereotype/Component.java",
        "package org.springframework.stereotype; public @interface Component {}",
        "org/springframework/beans/factory/annotation/Autowired.java",
        "package org.springframework.beans.factory.annotation;"
            + " public @interface Autowired {}",
        "demo/Foo.java", """
            package demo;
            public interface Foo { }
            """,
        // Y's supertype list is EMPTY (Annotation is implicitly
        // omitted): the empty-list guard keeps its textual match.
        "demo/Y.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component public interface Y extends java.lang.annotation.Annotation { }
            """,
        // B's supertype list is NON-EMPTY [demo.Foo] (its Annotation is
        // omitted alongside): without the implicit-supertype guard the
        // veto would suppress B's equally-true textual Annotation match.
        "demo/B.java", """
            package demo;
            import org.springframework.stereotype.Component;
            @Component public interface B extends Foo, java.lang.annotation.Annotation { }
            """,
        "demo/Consumer.java", """
            package demo;
            import org.springframework.stereotype.Component;
            import org.springframework.beans.factory.annotation.Autowired;
            @Component public class Consumer {
              @Autowired public Consumer(java.lang.annotation.Annotation a) { }
            }
            """),
        List.of(new AnalysisContext.BindingCandidateMetadata(
            "demo.Y", "demo.Y", List.of(), List.of(), "bean",
            "demo.Y", null, null, List.of(), List.of(),
            true, false, false, null, null)));
    System.setProperty(FLAG, "true");
    List<SemanticCallFacts.Fact> facts =
        facts(context, "demo.Consumer", "dependency_injection");
    assertTrue(facts.size() == 2,
        "both the empty-list candidate (Y) and the mixed-omission "
            + "candidate (B) stay in the match set: " + facts);
    assertTrue(facts.stream().anyMatch(fact -> fact.callee().contains("demo.B")),
        "B's true Annotation contract is not hidden by the Foo-only "
            + "shape list: " + facts);
    assertTrue(facts.stream().noneMatch(
            fact -> fact.certainty() == SemanticCallFacts.Certainty.DEFINITE),
        "an implicitly-omitted supertype must not fabricate competitor "
            + "uniqueness: " + facts);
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

  private AnalysisContext context(
      String id, Map<String, String> files,
      List<?> rows) throws IOException {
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
        .fixtureId("javac-type-shape-authority-test")
        .javaRelease(17)
        .repositoryRoot(root)
        .applicationClasses(Files.createDirectories(root.resolve("classes")))
        .selectedProfile("test")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .frameworkBindingMetadata(bindingMetadata(rows))
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "spring-bean-annotations",
            "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED,
            "src/main/java"))
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
  }

  private static AnalysisContext.FrameworkBindingMetadata bindingMetadata(
      List<?> rows) {
    List<AnalysisContext.BindingCandidateMetadata> candidates = rows.stream()
        .filter(row -> row instanceof AnalysisContext.BindingCandidateMetadata)
        .map(row -> (AnalysisContext.BindingCandidateMetadata) row)
        .toList();
    List<AnalysisContext.ResolvedBindingMetadata> resolved = rows.stream()
        .filter(row -> row instanceof AnalysisContext.ResolvedBindingMetadata)
        .map(row -> (AnalysisContext.ResolvedBindingMetadata) row)
        .toList();
    return new AnalysisContext.FrameworkBindingMetadata(
        "0.1.0", candidates, resolved, List.of());
  }
}
