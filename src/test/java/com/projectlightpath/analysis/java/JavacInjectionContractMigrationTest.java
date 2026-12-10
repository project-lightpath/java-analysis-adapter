package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.Isolated;

/**
 * javac index shapes for the injection-contract type matching behind the
 * {@code flpath.java.symbolindex} flag, for issue #61.
 *
 * <p>Each repair cell asserts the flag-on index-shape answer and its
 * flag-off textual golden (count-form where fact identity strings are
 * involved); each abstention/parity cell pins that a decline leaves the
 * textual answer byte-identical. The class runs same-thread and
 * {@link Isolated isolated} because it writes the flag.
 */
@Isolated
@Execution(ExecutionMode.SAME_THREAD)
class JavacInjectionContractMigrationTest {
  /** Opt-out flag: defaults ON since #66; "false" pins the textual path. */
  private static final String FLAG = "flpath.java.symbolindex";

  @TempDir Path temp;

  /** The flag value to restore after each test (CodeRabbit 4724438578). */
  private String initialFlag;

  @org.junit.jupiter.api.BeforeEach
  void saveFlag() {
    initialFlag = System.getProperty(FLAG);
  }

  @AfterEach
  void clearFlag() {
    if (initialFlag == null) {
      System.clearProperty(FLAG);
    } else {
      System.setProperty(FLAG, initialFlag);
    }
  }

  // ------------------------------------------------------------------
  // A. Requested-side shapes
  // ------------------------------------------------------------------

  // A1: the acceptance cell — an on-demand JDK import is a textual vacuum
  // (probe P2: resolveReferenceType("List") is empty under java.util.*);
  // the correlated member's parameter shape repairs the raw comparison and
  // the binding row promotes the match to DEFINITE flag-on. Flag-off keeps
  // the textual abstention (UNRESOLVED, no candidate).
  @Tag("sootup")
  @Test
  void onDemandJdkImportConstructorInjectionMatchesProducerDefinitely()
      throws IOException {
    Path sourceRoot = root("a1");
    write(sourceRoot, "demo/Config.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component public class Config {
          @org.springframework.context.annotation.Bean
          public java.util.List<String> listBean() { return null; }
        }
        """);
    write(sourceRoot, "demo/Consumer.java", """
        package demo;
        import java.util.*;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired public Consumer(List list) { }
        }
        """);
    AnalysisContext context = springContext(sourceRoot, List.of(producerRow(
        "listBean", "java.util.List", "demo.Config", "listBean")));
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    assertEquals(1, injections(off, "demo.Consumer").size(),
        "flag-off golden: one injection fact, unresolved");
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED,
        injection(off, "demo.Consumer").certainty(),
        "flag-off golden: the textual vacuum abstains");
    assertEquals(1, injections(on, "demo.Consumer").size(),
        on.toString());
    SemanticCallFacts.Fact fact = injection(on, "demo.Consumer");
    assertTrue(fact.callee().contains("listBean"),
        "flag-on: the repaired raw comparison matches the producer: "
            + fact.callee());
    assertEquals(SemanticCallFacts.Certainty.DEFINITE, fact.certainty(),
        "flag-on: the index-proven match is DEFINITE-eligible");
  }

  // A2: the field-injection shape arm (fields carry type shapes).
  @Tag("sootup")
  @Test
  void fieldInjectionOnDemandJdkImportMatches() throws IOException {
    Path sourceRoot = root("a2");
    write(sourceRoot, "demo/Config.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component public class Config {
          @org.springframework.context.annotation.Bean
          public java.util.List<String> listBean() { return null; }
        }
        """);
    write(sourceRoot, "demo/Consumer.java", """
        package demo;
        import java.util.*;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired private List list;
        }
        """);
    AnalysisContext context = springContext(sourceRoot);
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED,
        injection(off, "demo.Consumer").certainty());
    assertTrue(injection(on, "demo.Consumer").callee().contains("listBean"),
        "flag-on: the field member's shape repairs the match");
  }

  // A3: the method-injection shape arm.
  @Tag("sootup")
  @Test
  void methodInjectionOnDemandJdkImportMatches() throws IOException {
    Path sourceRoot = root("a3");
    write(sourceRoot, "demo/Config.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component public class Config {
          @org.springframework.context.annotation.Bean
          public java.util.List<String> listBean() { return null; }
        }
        """);
    write(sourceRoot, "demo/Consumer.java", """
        package demo;
        import java.util.*;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired public void setList(List list) { }
        }
        """);
    AnalysisContext context = springContext(sourceRoot);
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED,
        injection(off, "demo.Consumer#setList").certainty());
    assertTrue(injection(on, "demo.Consumer#setList").callee()
            .contains("listBean"),
        "flag-on: the correlated method's parameter shape repairs the match");
  }

  // A4: the file-INDEPENDENT identity — the same spelling under an explicit
  // import and under an on-demand import keeps ONE identity: both consumers
  // match the same producer flag-on; flag-off only the explicit one does.
  @Tag("sootup")
  @Test
  void importStyleIndependenceKeepsOneIdentity() throws IOException {
    Path sourceRoot = root("a4");
    write(sourceRoot, "demo/Config.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component public class Config {
          @org.springframework.context.annotation.Bean
          public java.util.List<String> listBean() { return null; }
        }
        """);
    write(sourceRoot, "demo/ExplicitConsumer.java", """
        package demo;
        import java.util.List;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class ExplicitConsumer {
          @Autowired public ExplicitConsumer(List list) { }
        }
        """);
    write(sourceRoot, "demo/OnDemandConsumer.java", """
        package demo;
        import java.util.*;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class OnDemandConsumer {
          @Autowired public OnDemandConsumer(List list) { }
        }
        """);
    AnalysisContext context = springContext(sourceRoot);
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    assertTrue(injection(off, "demo.ExplicitConsumer").callee()
            .contains("listBean"),
        "flag-off golden: the explicit import resolves textually");
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED,
        injection(off, "demo.OnDemandConsumer").certainty(),
        "flag-off golden: the on-demand import is a textual vacuum");
    assertTrue(injection(on, "demo.ExplicitConsumer").callee()
            .contains("listBean"));
    assertTrue(injection(on, "demo.OnDemandConsumer").callee()
            .contains("listBean"),
        "flag-on: both import styles keep ONE type identity");
  }

  // A5: a $-named annotation corrupts the textual parameter spelling
  // (probe P7: "@Mar$k Greeter" extracts type "$k Greeter") AND pollutes
  // the parameter qualifiers — the shape arm repairs the TYPE, but the
  // qualifier ladder must still decline the match: no bypass.
  @Tag("sootup")
  @Test
  void dollarAnnotationCorruptionRepairsShapeWithoutBypassingQualifiers()
      throws IOException {
    Path sourceRoot = root("a5");
    write(sourceRoot, "demo/Greeter.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component public class Greeter { }
        """);
    write(sourceRoot, "demo/Consumer.java", """
        package demo;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired public Consumer(@Mar$k Greeter greeter) { }
        }
        """);
    AnalysisContext context = springContext(sourceRoot);
    System.setProperty(FLAG, "true");
    SourceMetadataScanner scanner = new SourceMetadataScanner(context);
    SourceMetadataScannerState.InjectionPoint point = injectionPoint(
        scanner, "demo.Consumer", "<init>");
    // Seam level: the corrupted spelling is repaired to the index shape.
    assertEquals(Optional.of("demo.Greeter"),
        JavacInjectionTypeShapes.of(scanner).requestedShape(point, 0),
        "the $-corrupted spelling repairs to the member's parameter shape");
    // End to end: the qualifier pollution still declines the match.
    SemanticCallFacts on = analyze(context);
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED,
        injection(on, "demo.Consumer").certainty(),
        "the shape arm must not bypass the qualifier ladder");
  }

  // A6: the candidate-side arm — an unqualified nested producer return
  // spelling is a textual vacuum (uppercase first segment, no same-package
  // top-level match); the producer correlation's canonical return repairs
  // the candidate raw.
  @Tag("sootup")
  @Test
  void producerNestedTypeCandidateShapeRepairs() throws IOException {
    Path sourceRoot = root("a6");
    write(sourceRoot, "demo/Outer.java", """
        package demo;
        public class Outer { public static class Inner { } }
        """);
    write(sourceRoot, "demo/Config.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component public class Config {
          @org.springframework.context.annotation.Bean
          public Outer.Inner innerBean() { return null; }
        }
        """);
    write(sourceRoot, "demo/Consumer.java", """
        package demo;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired public Consumer(demo.Outer.Inner inner) { }
        }
        """);
    AnalysisContext context = springContext(sourceRoot);
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED,
        injection(off, "demo.Consumer").certainty(),
        "flag-off golden: the nested producer spelling is a textual vacuum");
    assertTrue(injection(on, "demo.Consumer").callee().contains("innerBean"),
        "flag-on: the producer correlation's canonical return repairs "
            + "the candidate raw");
  }

  // A7: a same-arity constructor overload pair never repairs — the unique
  // member lookup abstains on ambiguity, fail closed.
  @Tag("sootup")
  @Test
  void sameArityOverloadPairAbstains() throws IOException {
    Path sourceRoot = root("a7");
    write(sourceRoot, "demo/Config.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component public class Config {
          @org.springframework.context.annotation.Bean
          public java.util.List<String> listBean() { return null; }
          @org.springframework.context.annotation.Bean
          public java.util.Set<String> setBean() { return null; }
        }
        """);
    write(sourceRoot, "demo/Consumer.java", """
        package demo;
        import java.util.*;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired public Consumer(List list) { }
          @Autowired public Consumer(Set set) { }
        }
        """);
    AnalysisContext context = springContext(sourceRoot);
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    assertInjectionParity(off, on, "demo.Consumer");
    for (SemanticCallFacts.Fact fact : injections(on, "demo.Consumer")) {
      assertEquals(SemanticCallFacts.Certainty.UNRESOLVED, fact.certainty(),
          "the ambiguous overload keeps the textual abstention: " + fact);
    }
  }

  // A8: an ambiguous owner never repairs — the same FQN declared in two
  // selected roots is a duplicate binary name (flagged unusable), so the
  // unique-owner lookup declines. (A multi-type file whose owner name
  // resolves uniquely repairs LEGITIMATELY — the lookup's owner guard is
  // name-scoped, unlike the correlation seam's file-scoped guard; probe
  // P-RED measured that repair as correct.)
  @Tag("sootup")
  @Test
  void ambiguousOwnerDeclines() throws IOException {
    Path project = temp.resolve("a8");
    Path sourceRoot = Files.createDirectories(
        project.resolve("src/main/java"));
    Path generatedRoot = Files.createDirectories(
        project.resolve("generated-src/main/java"));
    write(sourceRoot, "demo/Config.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component public class Config {
          @org.springframework.context.annotation.Bean
          public java.util.List<String> listBean() { return null; }
        }
        """);
    write(sourceRoot, "demo/Consumer.java", """
        package demo;
        import java.util.*;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired public Consumer(List list) { }
        }
        """);
    write(generatedRoot, "demo/Consumer.java", """
        package demo;
        import java.util.*;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired public Consumer(List list) { }
        }
        """);
    Path classes = Files.createDirectories(project.resolve("classes"));
    AnalysisContext context = AnalysisContext.builder()
        .id("a8")
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("javac-injection-contract-test")
        .javaRelease(17)
        .repositoryRoot(project)
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot,
            AnalysisContext.Scope.PRODUCTION, true)
        .generatedSourceRoot("generated-src/main/java", generatedRoot,
            AnalysisContext.Scope.PRODUCTION, true, true,
            "generated-root-fingerprint")
        .dependencyClasspathRequired(false)
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "spring-bean-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"))
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
    System.setProperty(FLAG, "true");
    SourceMetadataScanner scanner = new SourceMetadataScanner(context);
    SourceMetadataScannerState.InjectionPoint point = injectionPoint(
        scanner, "demo.Consumer", "<init>");
    assertEquals(Optional.empty(),
        JavacInjectionTypeShapes.of(scanner).requestedShape(point, 0),
        "a duplicate binary name is flagged unusable: the unique-owner "
            + "lookup declines");
    SemanticCallFacts on = analyze(context);
    List<SemanticCallFacts.Fact> ambiguous = injections(on, "demo.Consumer");
    assertFalse(ambiguous.isEmpty(),
        "the injection facts must be emitted, not dropped: " + on);
    assertTrue(ambiguous.stream()
            .allMatch(fact -> fact.certainty()
                == SemanticCallFacts.Certainty.UNRESOLVED),
        "the ambiguous owner keeps the textual abstention: " + on);
  }

  // A9: an error-typed member (an unresolvable parameter elsewhere in the
  // signature) blocks the member's shapes entirely.
  @Tag("sootup")
  @Test
  void errorTypedMemberAbstains() throws IOException {
    Path sourceRoot = root("a9");
    write(sourceRoot, "demo/Config.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component public class Config {
          @org.springframework.context.annotation.Bean
          public java.util.List<String> listBean() { return null; }
        }
        """);
    write(sourceRoot, "demo/Consumer.java", """
        package demo;
        import java.util.*;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired public Consumer(List list, missing.Thing thing) { }
        }
        """);
    AnalysisContext context = springContext(sourceRoot);
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    assertInjectionParity(off, on, "demo.Consumer");
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED,
        injection(on, "demo.Consumer").certainty(),
        "an error-typed member abstains: flag-on is byte-identical");
  }

  // A10: the phantom-constructor guard — a void method spelled like the
  // class inflates the textual constructor-site count above the index's;
  // the whole file's constructor shapes decline.
  @Tag("sootup")
  @Test
  void phantomConstructorGuardDeclines() throws IOException {
    Path sourceRoot = root("a10");
    write(sourceRoot, "demo/Config.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component public class Config {
          @org.springframework.context.annotation.Bean
          public java.util.List<String> listBean() { return null; }
        }
        """);
    write(sourceRoot, "demo/Consumer.java", """
        package demo;
        import java.util.*;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired public Consumer(List list) { }
          public void Consumer(Set set) { }
        }
        """);
    AnalysisContext context = springContext(sourceRoot);
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    assertInjectionParity(off, on, "demo.Consumer");
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED,
        injection(on, "demo.Consumer").certainty(),
        "a phantom constructor site declines the whole file: "
            + "flag-on is byte-identical");
  }

  // A11 (probe P5a): a varargs parameter keeps its textual parity — the
  // extractor normalizes "..." to "[]" and both arms render
  // java.lang.String[].
  @Tag("sootup")
  @Test
  void varargsParameterKeepsParity() throws IOException {
    Path sourceRoot = root("a11");
    write(sourceRoot, "demo/Config.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component public class Config {
          @org.springframework.context.annotation.Bean
          public String[] stringBean() { return null; }
        }
        """);
    write(sourceRoot, "demo/Consumer.java", """
        package demo;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired public Consumer(String... args) { }
        }
        """);
    AnalysisContext context = springContext(sourceRoot);
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    assertTrue(injection(off, "demo.Consumer").callee().contains("stringBean"),
        "flag-off golden: the textual varargs resolution matches");
    assertTrue(injection(on, "demo.Consumer").callee().contains("stringBean"),
        "flag-on: the index shape agrees (java.lang.String[] parity)");
  }

  // A12 (probe P5b, pinned by the #23 corpus): a type-variable parameter
  // erases to its bound in the index — the shape repairs the unresolvable
  // "T" spelling.
  @Tag("sootup")
  @Test
  void typeVariableParameterErasesToBound() throws IOException {
    Path sourceRoot = root("a12");
    write(sourceRoot, "demo/Config.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component public class Config {
          @org.springframework.context.annotation.Bean
          public java.lang.Number numberBean() { return null; }
        }
        """);
    write(sourceRoot, "demo/Consumer.java", """
        package demo;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired public <T extends Number> Consumer(T value) { }
        }
        """);
    AnalysisContext context = springContext(sourceRoot);
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED,
        injection(off, "demo.Consumer").certainty(),
        "flag-off golden: the T spelling is a textual vacuum");
    assertTrue(injection(on, "demo.Consumer").callee().contains("numberBean"),
        "flag-on: the erased bound (java.lang.Number) repairs the match");
  }

  // A13: the Quarkus arm — the same repair through @Inject constructor
  // injection.
  @Tag("sootup")
  @Test
  void quarkusConstructorInjectionRepairs() throws IOException {
    Path sourceRoot = root("a13");
    write(sourceRoot, "demo/Config.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped public class Config {
          @jakarta.enterprise.inject.Produces
          public java.util.List<String> listBean() { return null; }
        }
        """);
    write(sourceRoot, "demo/Consumer.java", """
        package demo;
        import java.util.*;
        import jakarta.enterprise.context.ApplicationScoped;
        import jakarta.inject.Inject;
        @ApplicationScoped public class Consumer {
          @Inject public Consumer(List list) { }
        }
        """);
    AnalysisContext context = quarkusContext(sourceRoot);
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED,
        injection(off, "demo.Consumer").certainty(),
        "flag-off golden: the textual vacuum abstains");
    assertTrue(injection(on, "demo.Consumer").callee().contains("listBean"),
        "flag-on: the Quarkus injection repairs through the same seam");
  }

  // ------------------------------------------------------------------
  // B. Contract shapes
  // ------------------------------------------------------------------

  // B1: the contract arm — an implements spelling that is a textual vacuum
  // (a non-generic JDK interface through an on-demand import) matches
  // through the candidate's index supertype shapes.
  @Tag("sootup")
  @Test
  void contractSupertypeIndexShapeMatches() throws IOException {
    Path sourceRoot = root("b1");
    write(sourceRoot, "demo/RecordBean.java", """
        package demo;
        import java.io.*;
        import org.springframework.stereotype.Component;
        @Component public class RecordBean implements Serializable {
        }
        """);
    write(sourceRoot, "demo/Consumer.java", """
        package demo;
        import java.io.Serializable;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired public Consumer(Serializable record) { }
        }
        """);
    AnalysisContext context = springContext(sourceRoot);
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED,
        injection(off, "demo.Consumer").certainty(),
        "flag-off golden: the candidate's implements spelling is a vacuum");
    assertTrue(injection(on, "demo.Consumer").callee()
            .contains("RecordBean"),
        "flag-on: the direct supertype shape matches the requested contract");
  }

  // B2: transitive contracts stay unmatched — the index supertypes are
  // DIRECT, mirroring the declared-contracts semantics.
  @Tag("sootup")
  @Test
  void transitiveContractStaysUnmatched() throws IOException {
    Path sourceRoot = root("b2");
    write(sourceRoot, "demo/Roles.java", """
        package demo;
        public interface Roles { }
        """);
    write(sourceRoot, "demo/AdminRoles.java", """
        package demo;
        public interface AdminRoles extends Roles { }
        """);
    write(sourceRoot, "demo/RoleBean.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component public class RoleBean implements AdminRoles { }
        """);
    write(sourceRoot, "demo/Consumer.java", """
        package demo;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired public Consumer(Roles roles) { }
        }
        """);
    AnalysisContext context = springContext(sourceRoot);
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED,
        injection(off, "demo.Consumer").certainty());
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED,
        injection(on, "demo.Consumer").certainty(),
        "a transitive contract does not match: the supertypes are direct");
  }

  // B3: an error-shaped candidate type keeps the textual ladder — no
  // contract shapes are published for an unresolvable supertype chain;
  // the textual contract ladder still answers (the declared extends
  // spelling resolves textually), so both flags agree (parity, probe
  // P-RED: the textual contract match is the pre-existing answer).
  @Tag("sootup")
  @Test
  void errorSupertypeKeepsTextualLadder() throws IOException {
    Path sourceRoot = root("b3");
    write(sourceRoot, "demo/BrokenBean.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component public class BrokenBean extends missing.Base { }
        """);
    write(sourceRoot, "demo/Consumer.java", """
        package demo;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired public Consumer(missing.Base base) { }
        }
        """);
    AnalysisContext context = springContext(sourceRoot);
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    assertTrue(injection(off, "demo.Consumer").callee()
            .contains("BrokenBean"),
        "flag-off golden: the textual contract ladder answers");
    assertEquals(injection(off, "demo.Consumer").certainty(),
        injection(on, "demo.Consumer").certainty(),
        "an error-shaped type publishes no contract shapes: "
            + "flag-on is byte-identical");
  }

  // B4: the generics gate (C4) — a generic requested type with the same
  // ERASED contract but a different type argument must NOT match through
  // the index disjunct. Red under a gate-removal mutation.
  @Tag("sootup")
  @Test
  void genericRequestedTypeDoesNotMatchSameErasedContract() throws IOException {
    Path sourceRoot = root("b4");
    write(sourceRoot, "demo/Repo.java", """
        package demo;
        public interface Repo<T> { }
        """);
    write(sourceRoot, "demo/OrderRepo.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component public class OrderRepo implements Repo<demo.Order> { }
        """);
    write(sourceRoot, "demo/Order.java", """
        package demo;
        public class Order { }
        """);
    write(sourceRoot, "demo/User.java", """
        package demo;
        public class User { }
        """);
    write(sourceRoot, "demo/Consumer.java", """
        package demo;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired public Consumer(Repo<User> repo) { }
        }
        """);
    AnalysisContext context = springContext(sourceRoot);
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED,
        injection(off, "demo.Consumer").certainty(),
        "flag-off golden: the textual generic comparison refuses the "
            + "same-erased candidate");
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED,
        injection(on, "demo.Consumer").certainty(),
        "the erased index disjunct is gated on generic requested types: "
            + "Repo<User> must not match a Repo<Order> candidate");
  }

  // B5: the generics gate (C5) — a metadata-only row with the bare erased
  // type must not match a generic requested type through the disjunct
  // (with a producer match present, the row would otherwise enter the
  // eligible set and downgrade the DEFINITE). Red under a gate-removal
  // mutation.
  @Tag("sootup")
  @Test
  void genericRequestedTypeDoesNotMatchErasedMetadataRow() throws IOException {
    Path sourceRoot = root("b5");
    write(sourceRoot, "demo/Repo.java", """
        package demo;
        public interface Repo<T> { }
        """);
    write(sourceRoot, "demo/User.java", "package demo; public class User { }\n");
    write(sourceRoot, "demo/Config.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component public class Config {
          @org.springframework.context.annotation.Bean
          public Repo<User> repoBean() { return null; }
        }
        """);
    write(sourceRoot, "demo/Consumer.java", """
        package demo;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired public Consumer(Repo<User> repo) { }
        }
        """);
    AnalysisContext context = springContext(sourceRoot, List.of(
        producerRow("repoBean", "demo.Repo", "demo.Config", "repoBean"),
        row("erased-row", "Repo", "demo.Outside")));
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    assertEquals(SemanticCallFacts.Certainty.DEFINITE,
        injection(off, "demo.Consumer").certainty(),
        "flag-off golden: the producer matches textually and the erased "
            + "row does not");
    assertEquals(SemanticCallFacts.Certainty.DEFINITE,
        injection(on, "demo.Consumer").certainty(),
        "the metadata-row disjunct is gated on generic requested types: "
            + "the erased Repo row must not enter the eligible set");
  }

  // ------------------------------------------------------------------
  // C. Certainty / blast radius
  // ------------------------------------------------------------------

  // C2: no fabricated match — the shape is a canonical identity, never a
  // simple-name match: an unimported java.lang.String requested type does
  // not match a source demo.String candidate.
  @Tag("sootup")
  @Test
  void shadowedSimpleNameDoesNotFabricateAMatch() throws IOException {
    Path sourceRoot = root("c2");
    write(sourceRoot, "demo/String.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component public class String { }
        """);
    write(sourceRoot, "app/Consumer.java", """
        package app;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired public Consumer(String text) { }
        }
        """);
    AnalysisContext context = springContext(sourceRoot);
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED,
        injection(off, "app.Consumer").certainty(),
        "flag-off golden: the java.lang rung resolves and does not match "
            + "the source candidate");
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED,
        injection(on, "app.Consumer").certainty(),
        "the index shape is a canonical identity, not a simple-name match");
  }

  // C3: the blast-radius pin — an abstaining injection fixture AND a
  // ServiceLoader DEFINITE site in one scan: promotion untouched,
  // diagnostics empty (the seam carries no evidence channel). The
  // ServiceLoader harness replicates the #62 D1 pattern (compiled
  // fixture + services descriptor in a dependency jar).
  @Tag("sootup")
  @Test
  void abstainingInjectionDoesNotBlockServiceLoaderDefinitePromotion()
      throws IOException {
    Path project = temp.resolve("c3");
    Path source = Files.createDirectories(
        project.resolve("src/main/java"));
    Path classes = Files.createDirectories(project.resolve("classes"));
    Path dependencies = Files.createDirectories(project.resolve("deps"));
    write(source, "demo/Handler.java",
        "package demo; public interface Handler { void record(); }\n");
    write(source, "demo/HandlerImpl.java",
        "package demo; public class HandlerImpl implements Handler "
            + "{ public void record() {} }\n");
    write(source, "demo/App.java", """
        package demo;
        import java.util.ServiceLoader;
        class App {
          void call() { ServiceLoader.load(Handler.class).forEach(
              h -> h.record()); }
        }
        """);
    write(source, "demo/Consumer.java", """
        package demo;
        import java.util.*;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired public Consumer(List list) { }
        }
        """);
    // Self-contained stub Spring annotations so the WHOLE fixture compiles
    // (a source-only consumer would report javac_source_error and block
    // the ServiceLoader scan's DEFINITE promotion — the opposite of this
    // cell's intent).
    Path stubs = Files.createDirectories(project.resolve("stubs"));
    write(stubs, "org/springframework/stereotype/Component.java", """
        package org.springframework.stereotype;
        import java.lang.annotation.ElementType;
        import java.lang.annotation.Retention;
        import java.lang.annotation.RetentionPolicy;
        import java.lang.annotation.Target;
        @Retention(RetentionPolicy.RUNTIME) @Target(ElementType.TYPE)
        public @interface Component { }
        """);
    write(stubs, "org/springframework/beans/factory/annotation/Autowired.java", """
        package org.springframework.beans.factory.annotation;
        import java.lang.annotation.ElementType;
        import java.lang.annotation.Retention;
        import java.lang.annotation.RetentionPolicy;
        import java.lang.annotation.Target;
        @Retention(RetentionPolicy.RUNTIME)
        @Target({ElementType.CONSTRUCTOR, ElementType.METHOD, ElementType.FIELD})
        public @interface Autowired { }
        """);
    assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, null, null,
        "--release", "17", "-g", "-d", classes.toString(),
        stubs.resolve("org/springframework/stereotype/Component.java").toString(),
        stubs.resolve("org/springframework/beans/factory/annotation/Autowired.java").toString()));
    assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, null, null,
        "--release", "17", "-g", "-cp", classes.toString(),
        "-d", classes.toString(),
        source.resolve("demo/Handler.java").toString(),
        source.resolve("demo/HandlerImpl.java").toString(),
        source.resolve("demo/App.java").toString(),
        source.resolve("demo/Consumer.java").toString()));
    Path unique = dependencies.resolve("unique.jar");
    try (java.util.zip.ZipOutputStream output = new java.util.zip.ZipOutputStream(
        Files.newOutputStream(unique))) {
      output.putNextEntry(
          new java.util.zip.ZipEntry("META-INF/services/demo.Handler"));
      output.write("demo.HandlerImpl\n".getBytes(java.nio.charset.StandardCharsets.UTF_8));
      output.closeEntry();
    }
    AnalysisContext context = AnalysisContext.builder()
        .id("c3")
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("javac-injection-contract-test")
        .javaRelease(17)
        .repositoryRoot(project)
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", source,
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspath(List.of(unique))
        .dependencyClasspathRequired(false)
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "spring-bean-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"))
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    assertTrue(on.providerFacts().stream()
            .filter(item -> item.relationshipType().equals("service_loader"))
            .anyMatch(item -> item.certainty()
                == SemanticCallFacts.Certainty.DEFINITE),
        "an abstaining injection fixture must not block ServiceLoader "
            + "DEFINITE promotion: " + on.providerFacts());
    assertTrue(on.diagnostics().isEmpty(),
        "the seam carries no evidence channel: " + on.diagnostics());
    List<SemanticCallFacts.Fact> coexisting =
        injections(on, "demo.Consumer");
    assertFalse(coexisting.isEmpty(),
        "the injection fact coexists with the ServiceLoader site: "
            + on.frameworkFacts());
    assertTrue(coexisting.stream()
            .allMatch(fact -> fact.certainty()
                == SemanticCallFacts.Certainty.UNRESOLVED),
        "the abstaining injection stays UNRESOLVED: " + coexisting);
  }

  // ------------------------------------------------------------------
  // D. JLS 6.5/6.4.1 name-resolution matrix (seam-level identity cells;
  //    the repair answers apply where the 2-arg textual resolver fails)
  // ------------------------------------------------------------------

  // D6b: a same-compilation-unit nested type with no matching import — the
  // textual resolver has no same-CU rung (a vacuum); javac resolves the
  // CU's own nested type.
  @Test
  void sameCompilationUnitNestedTypeShape() throws IOException {
    Path sourceRoot = root("d6b");
    write(sourceRoot, "demo/Consumer.java", """
        package demo;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          public class Item { }
          @Autowired public Consumer(Item item) { }
        }
        """);
    System.setProperty(FLAG, "true");
    SourceMetadataScanner scanner =
        new SourceMetadataScanner(springContext(sourceRoot));
    SourceMetadataScannerState.InjectionPoint point = injectionPoint(
        scanner, "demo.Consumer", "<init>");
    assertEquals(Optional.of("demo.Consumer.Item"),
        JavacInjectionTypeShapes.of(scanner).requestedShape(point, 0),
        "javac resolves the CU's own nested type where the textual "
            + "resolver has no rung");
    System.setProperty(FLAG, "false");
    SourceMetadataScanner textual =
        new SourceMetadataScanner(springContext(sourceRoot));
    assertEquals(Optional.empty(),
        JavacInjectionTypeShapes.of(textual).requestedShape(
            injectionPoint(textual, "demo.Consumer", "<init>"), 0),
        "flag-off: the seam is empty");
  }

  // D8: same-package x same-CU, repair form — a REAL external
  // same-package demo.Item is compiled onto the fixture classpath
  // (CodeRabbit 4724438605: the rung must be genuinely populated): the
  // textual same-package rung scans files() only and cannot see it, while
  // javac can — and still resolves the CU's own nested type (JLS 6.5.5:
  // the same-CU member type wins over the same-package binary type).
  @Test
  void samePackageExternalRungFallsToNestedShape() throws IOException {
    Path sourceRoot = root("d8");
    // Three parent calls, matching the context() helper's project
    // derivation (CodeRabbit 4724553338: with two, the external Item
    // compiled into temp/d8/src/classes while javac's classpath is
    // temp/d8/classes — the rung was NOT populated and the cell
    // degenerated to D6b).
    Path project = sourceRoot.getParent().getParent().getParent();
    Path classes = java.nio.file.Files.createDirectories(
        project.resolve("classes"));
    Path external = java.nio.file.Files.createDirectories(
        project.resolve("external-src"));
    write(external, "demo/Item.java",
        "package demo; public class Item { }\n");
    write(sourceRoot, "demo/Consumer.java", """
        package demo;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          public class Item { }
          @Autowired public Consumer(Item item) { }
        }
        """);
    assertEquals(0, javax.tools.ToolProvider.getSystemJavaCompiler().run(
        null, null, null, "--release", "17", "-d", classes.toString(),
        external.resolve("demo/Item.java").toString()));
    System.setProperty(FLAG, "true");
    SourceMetadataScanner scanner =
        new SourceMetadataScanner(springContext(sourceRoot));
    SourceMetadataScannerState.InjectionPoint point = injectionPoint(
        scanner, "demo.Consumer", "<init>");
    assertEquals(Optional.of("demo.Consumer.Item"),
        JavacInjectionTypeShapes.of(scanner).requestedShape(point, 0),
        "an external same-package type is invisible to the textual rung "
            + "(files() only); javac sees it on the classpath and still "
            + "resolves the CU's own nested type");
    System.setProperty(FLAG, "false");
    SourceMetadataScanner textual =
        new SourceMetadataScanner(springContext(sourceRoot));
    assertEquals(Optional.empty(),
        JavacInjectionTypeShapes.of(textual).requestedShape(
            injectionPoint(textual, "demo.Consumer", "<init>"), 0),
        "flag-off: the seam is empty");
  }

  // D8 populated twin: the same-package rung ANSWERS (a selected file
  // declares the simple name) — issue #210 slice 4: the javac shape is
  // PRIMARY for erased raw identity, so the JLS-wrong textual answer no
  // longer wins flag-on (the consumer injects its own nested
  // demo.Consumer.Item; nothing provides it — no-match, with the
  // divergence evidence). Flag-off keeps the textual golden.
  @Tag("sootup")
  @Test
  void samePackagePopulatedRungYieldsToNestedShape() throws IOException {
    Path sourceRoot = root("d8p");
    write(sourceRoot, "demo/Item.java",
        "package demo; public class Item { }\n");
    write(sourceRoot, "demo/Config.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component public class Config {
          @org.springframework.context.annotation.Bean
          public demo.Item itemBean() { return null; }
        }
        """);
    write(sourceRoot, "demo/Consumer.java", """
        package demo;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          public class Item { }
          @Autowired public Consumer(Item item) { }
        }
        """);
    AnalysisContext context = springContext(sourceRoot);
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    assertTrue(injection(off, "demo.Consumer").callee().contains("itemBean"),
        "flag-off golden: the same-package rung answers textually");
    assertFalse(injection(on, "demo.Consumer").callee().contains("itemBean"),
        "flag-on: the JLS-wrong textual answer is retired — the injection "
            + "is the CU's own nested demo.Consumer.Item, which no bean "
            + "provides");
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED,
        injection(on, "demo.Consumer").certainty(),
        "flag-on: the javac-proven identity yields a no-match fact");
    assertTrue(injection(on, "demo.Consumer").evidence().stream()
        .anyMatch(item -> "true".equals(
            item.attributes().get("javacTypeShapeDivergence"))),
        "flag-on: the divergence evidence carries the javac-proven shape");
  }

  // D9: on-demand x same-CU, repair form — the on-demand import names a
  // package absent from the selected file set (legal Java), so the textual
  // rung is empty and javac resolves the CU's own nested type.
  @Test
  void onDemandExternalRungFallsToNestedShape() throws IOException {
    Path sourceRoot = root("d9");
    write(sourceRoot, "demo/Consumer.java", """
        package demo;
        import java.util.*;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          public class List { }
          @Autowired public Consumer(List list) { }
        }
        """);
    System.setProperty(FLAG, "true");
    SourceMetadataScanner scanner =
        new SourceMetadataScanner(springContext(sourceRoot));
    SourceMetadataScannerState.InjectionPoint point = injectionPoint(
        scanner, "demo.Consumer", "<init>");
    assertEquals(Optional.of("demo.Consumer.List"),
        JavacInjectionTypeShapes.of(scanner).requestedShape(point, 0),
        "a POPULATED on-demand import (java.util.*) cannot displace the "
            + "CU's own nested type (JLS 6.5.5): javac resolves the nested "
            + "List; the textual on-demand rung scans files() only and "
            + "stays empty");
    System.setProperty(FLAG, "false");
    SourceMetadataScanner offScanner =
        new SourceMetadataScanner(springContext(sourceRoot));
    assertEquals(Optional.empty(),
        JavacInjectionTypeShapes.of(offScanner).requestedShape(
            injectionPoint(offScanner, "demo.Consumer", "<init>"), 0),
        "flag-off: the seam is empty");
  }

  // D10: java.lang x same-CU — issue #210 slice 4: the javac shape is
  // PRIMARY, so the JLS-wrong java.lang answer no longer wins flag-on
  // (the consumer injects its own nested String; no bean provides it).
  // Flag-off keeps the textual golden.
  @Tag("sootup")
  @Test
  void javaLangRungYieldsToNestedShadow() throws IOException {
    Path sourceRoot = root("d10");
    write(sourceRoot, "demo/Config.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component public class Config {
          @org.springframework.context.annotation.Bean
          public String stringBean() { return null; }
        }
        """);
    write(sourceRoot, "demo/Consumer.java", """
        package demo;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          public class String { }
          @Autowired public Consumer(String text) { }
        }
        """);
    AnalysisContext context = springContext(sourceRoot);
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    assertTrue(injection(off, "demo.Consumer").callee().contains("stringBean"),
        "flag-off golden: the java.lang rung answers textually");
    assertFalse(injection(on, "demo.Consumer").callee().contains("stringBean"),
        "flag-on: the nested String is the javac-proven identity — "
            + "stringBean is never the callee");
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED,
        injection(on, "demo.Consumer").certainty(),
        "flag-on: the javac-proven identity yields a no-match fact");
  }

  // D11: an inherited member type (cross-file, single level — the AGENTS
  // scope): the unqualified spelling of a superclass's nested type has no
  // textual rung; javac resolves it.
  @Tag("sootup")
  @Test
  void inheritedMemberTypeShape() throws IOException {
    Path sourceRoot = root("d11");
    write(sourceRoot, "demo/Base.java", """
        package demo;
        public class Base { public static class Item { } }
        """);
    write(sourceRoot, "demo/Consumer.java", """
        package demo;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer extends Base {
          @Autowired public Consumer(Item item) { }
        }
        """);
    System.setProperty(FLAG, "true");
    SourceMetadataScanner scanner =
        new SourceMetadataScanner(springContext(sourceRoot));
    SourceMetadataScannerState.InjectionPoint point = injectionPoint(
        scanner, "demo.Consumer", "<init>");
    assertEquals(Optional.of("demo.Base.Item"),
        JavacInjectionTypeShapes.of(scanner).requestedShape(point, 0),
        "javac resolves the inherited member type where the textual "
            + "resolver has no rung");
    System.setProperty(FLAG, "false");
    SourceMetadataScanner textual =
        new SourceMetadataScanner(springContext(sourceRoot));
    assertEquals(Optional.empty(),
        JavacInjectionTypeShapes.of(textual).requestedShape(
            injectionPoint(textual, "demo.Consumer", "<init>"), 0),
        "flag-off: the seam is empty");
  }

  // D1-D5, D7: resolver-rung ORDER parity — the textual rungs are
  // JLS-ordered (single-type import > same-package > on-demand >
  // java.lang), so each populated rung answers identically flag-on and
  // flag-off; the repair never overrides a non-null textual answer.
  @Tag("sootup")
  @Test
  void resolverRungOrderKeepsParity() throws IOException {
    Path sourceRoot = root("d-rungs");
    write(sourceRoot, "demo/Greeter.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component public class Greeter { }
        """);
    write(sourceRoot, "other/Greeter.java", """
        package other;
        import org.springframework.stereotype.Component;
        @Component public class Greeter { }
        """);
    // D1: on-demand x same-package — the same-package rung wins.
    write(sourceRoot, "demo/SamePackageConsumer.java", """
        package demo;
        import other.*;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class SamePackageConsumer {
          @Autowired public SamePackageConsumer(Greeter greeter) { }
        }
        """);
    // D2: on-demand x single-type import — the import of a DISTINCT
    // type wins over the same-package/on-demand competition.
    write(sourceRoot, "demo/ImportWinsConsumer.java", """
        package demo;
        import other.Greeter;
        import demo.*;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class ImportWinsConsumer {
          @Autowired public ImportWinsConsumer(Greeter greeter) { }
        }
        """);
    // D7: a single-type import of a same-package type resolves.
    write(sourceRoot, "demo/ExplicitSamePackageConsumer.java", """
        package demo;
        import demo.Greeter;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class ExplicitSamePackageConsumer {
          @Autowired public ExplicitSamePackageConsumer(Greeter greeter) { }
        }
        """);
    AnalysisContext context = springContext(sourceRoot);
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    for (String owner : List.of("demo.SamePackageConsumer",
        "demo.ExplicitSamePackageConsumer")) {
      assertTrue(injection(off, owner).callee().contains("demo.Greeter#"),
          "flag-off golden (" + owner + "): the textual rung order answers");
      assertTrue(injection(on, owner).callee().contains("demo.Greeter#"),
          "flag-on (" + owner + "): a non-null textual answer is never "
              + "overridden");
    }
    // D2: the DISTINCT single-type import (other.Greeter) wins over the
    // same-package and on-demand competition — a different bean than D1.
    assertTrue(injection(off, "demo.ImportWinsConsumer").callee()
            .contains("other.Greeter#"),
        "flag-off golden (D2): the single-type import of a distinct type "
            + "wins");
    assertTrue(injection(on, "demo.ImportWinsConsumer").callee()
            .contains("other.Greeter#"),
        "flag-on (D2): a non-null textual answer is never overridden");
  }

  // C5-positive: the metadata-row disjunct's observable — a metadata-only
  // row whose type matches only through the requested shape is HONESTLY
  // counted in the eligible set, downgrading an otherwise-DEFINITE match
  // to POSSIBLE (flag-off: the row does not match, DEFINITE).
  @Tag("sootup")
  @Test
  void metadataOnlyRowIsCountedThroughTheRequestedShape() throws IOException {
    Path sourceRoot = root("c5");
    write(sourceRoot, "demo/Config.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component public class Config {
          @org.springframework.context.annotation.Bean
          public java.util.List<String> listBean() { return null; }
        }
        """);
    write(sourceRoot, "demo/Consumer.java", """
        package demo;
        import java.util.*;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired public Consumer(List list) { }
        }
        """);
    AnalysisContext context = springContext(sourceRoot, List.of(
        producerRow("listBean", "java.util.List", "demo.Config", "listBean"),
        row("other-list", "java.util.List", "demo.OtherConfig")));
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED,
        injection(off, "demo.Consumer").certainty(),
        "flag-off golden: the requested type is a textual vacuum, so no "
            + "match and no metadata-only row");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        injection(on, "demo.Consumer").certainty(),
        "flag-on: the shape-proven metadata-only row is honestly counted "
            + "in the eligible set (a downgrade, never a fabrication) — "
            + "without the C5 disjunct this would be DEFINITE");
  }

  // B6 (review round 2, finding 1): the implicit-supertype omission is
  // pinned — a type-annotated `extends @Marker Object` must NOT publish
  // java.lang.Object as a direct supertype (the canonical comparison, not
  // a raw toString check, decides), and an annotation type's implicit
  // java.lang.annotation.Annotation is omitted (explicit-or-implicit,
  // conservative — the omission direction can only lose matches, never
  // fabricate one).
  @Tag("sootup")
  @Test
  void implicitSupertypesAreOmitted() throws IOException {
    Path sourceRoot = root("b6");
    write(sourceRoot, "demo/Marker.java", """
        package demo;
        import java.lang.annotation.ElementType;
        import java.lang.annotation.Target;
        @Target(ElementType.TYPE_USE) public @interface Marker { }
        """);
    write(sourceRoot, "demo/ObjectBean.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component public class ObjectBean extends @Marker Object { }
        """);
    write(sourceRoot, "demo/Consumer.java", """
        package demo;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired public Consumer(Object any) { }
        }
        """);
    AnalysisContext context = springContext(sourceRoot);
    System.setProperty(FLAG, "true");
    SourceMetadataScanner scanner = new SourceMetadataScanner(context);
    SourceMetadataScannerState.BeanCandidate candidate = scanner
        .beanCandidates(AnalysisContext.Framework.SPRING_BOOT).stream()
        .filter(item -> item.candidateType().equals("demo.ObjectBean"))
        .findFirst().orElseThrow();
    assertTrue(JavacInjectionTypeShapes.of(scanner)
            .contractShapes(candidate).orElse(List.of()).isEmpty(),
        "an @Marker-annotated Object superclass is omitted from the "
            + "direct supertypes");
    JavacSourceSymbolIndex.of(context).ifPresent(index ->
        assertTrue(index.type("demo.Marker").get(0).supertypes().stream()
                .noneMatch(name -> name.contains("Annotation")),
            "an annotation type's implicit Annotation interface is omitted"));
    // End to end: without the omission the Object supertype would match
    // an Object-requested injection through the C4 disjunct.
    SemanticCallFacts on = analyze(context);
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED,
        injection(on, "demo.Consumer").certainty(),
        "java.lang.Object must not become a match source");
  }

  // B7 (review round 3): the C5 leak pin — a RAW requested type must not
  // match a GENERIC metadata row through erasure, in EITHER flag state
  // (the disjunct requires the requested side to be a textual vacuum
  // filled by the shape; the textual ladder compares full canonicals).
  @Tag("sootup")
  @Test
  void rawRequestedTypeDoesNotMatchGenericRow() throws IOException {
    Path sourceRoot = root("b7");
    write(sourceRoot, "demo/Repo.java", """
        package demo;
        public interface Repo<T> { }
        """);
    write(sourceRoot, "demo/User.java", "package demo; public class User { }\n");
    write(sourceRoot, "demo/Consumer.java", """
        package demo;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired public Consumer(Repo repo) { }
        }
        """);
    AnalysisContext context = springContext(sourceRoot, List.of(row(
        "generic-row", "Repo<demo.User>", "demo.Outside")));
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED,
        injection(off, "demo.Consumer").certainty(),
        "flag-off golden: the textual ladder compares full canonicals — "
            + "a raw requested type does not match a generic row");
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED,
        injection(on, "demo.Consumer").certainty(),
        "the C5 disjunct requires a textual vacuum: the raw requested type "
            + "resolved textually, so no index participation");
  }

  // CR-1 (CodeRabbit 4724039678): a metadata-only row matching only
  // through its CONTRACTS must be honestly counted when the shape proves
  // the requested type — otherwise an active competitor is invisible in
  // the vacuum case and an unopposed DEFINITE is emitted (the textual
  // ladder counts the same row when the requested type resolves).
  @Tag("sootup")
  @Test
  void metadataOnlyRowContractsAreCountedThroughTheRequestedShape()
      throws IOException {
    Path sourceRoot = root("cr1");
    write(sourceRoot, "demo/Config.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component public class Config {
          @org.springframework.context.annotation.Bean
          public java.util.List<String> listBean() { return null; }
        }
        """);
    write(sourceRoot, "demo/Consumer.java", """
        package demo;
        import java.util.*;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired public Consumer(List list) { }
        }
        """);
    AnalysisContext context = springContext(sourceRoot, List.of(
        producerRow("listBean", "java.util.List", "demo.Config", "listBean"),
        contractRow("array-list", "java.util.ArrayList", "demo.Outside",
            "java.util.List")));
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED,
        injection(off, "demo.Consumer").certainty(),
        "flag-off golden: the textual vacuum hides the row");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        injection(on, "demo.Consumer").certainty(),
        "flag-on: the shape-proven contract row is honestly counted in "
            + "the eligible set (a downgrade, never a fabrication) — "
            + "without the contract arm this would be DEFINITE");
  }

  // CR-2 (CodeRabbit 4724039692): a nested-type shadow over an imported
  // name makes the textual identity diverge from javac's shape (JLS:
  // the same-CU member type wins over the single-type import; the 2-arg
  // textual resolver has no nested rung). The index contract disjunct
  // must not build a match on the divergent textual identity.
  @Tag("sootup")
  @Test
  void nestedShadowContractDoesNotMatchThroughTheIndex() throws IOException {
    Path sourceRoot = root("cr2");
    write(sourceRoot, "demo/Consumer.java", """
        package demo;
        import java.io.Serializable;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          public interface Serializable { }
          @Autowired public Consumer(Serializable record) { }
        }
        """);
    write(sourceRoot, "demo/RecordBean.java", """
        package demo;
        import java.io.*;
        import org.springframework.stereotype.Component;
        @Component public class RecordBean implements Serializable {
        }
        """);
    AnalysisContext context = springContext(sourceRoot);
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED,
        injection(off, "demo.Consumer").certainty(),
        "flag-off golden: the candidate's implements spelling is a "
            + "textual vacuum");
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED,
        injection(on, "demo.Consumer").certainty(),
        "the index disjunct declines when the requested shape "
            + "(demo.Consumer.Serializable) diverges from the textual "
            + "identity (java.io.Serializable)");
  }

  // CR-3 (CodeRabbit 4724039702): an explicit receiver parameter inflates
  // the textual arity and misaligns the shape lookup — a same-arity
  // sibling overload would attribute the WRONG formal type. The seam
  // abstains for receiver-parameter injections.
  @Tag("sootup")
  @Test
  void receiverParameterAbstains() throws IOException {
    Path sourceRoot = root("cr3");
    write(sourceRoot, "demo/Consumer.java", """
        package demo;
        import java.util.*;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired public void wire(Consumer this, List list) { }
          public void wire(java.util.Map map, java.util.Set set) { }
        }
        """);
    AnalysisContext context = springContext(sourceRoot);
    System.setProperty(FLAG, "true");
    SourceMetadataScanner scanner = new SourceMetadataScanner(context);
    SourceMetadataScannerState.InjectionPoint point = injectionPoint(
        scanner, "demo.Consumer", "wire");
    assertEquals(Optional.empty(),
        JavacInjectionTypeShapes.of(scanner).requestedShape(point, 1),
        "a receiver-parameter injection abstains: the inflated arity must "
            + "not attribute the sibling overload's formal type");
  }

  // CR-4 (CodeRabbit 4724039721): a PARAMETERIZED metadata row must be
  // rejected identically under both import forms — the wildcard form's
  // shape must not erase the row's type arguments into an admission the
  // explicit form refuses (the ONE-identity acceptance).
  @Tag("sootup")
  @Test
  void wildcardImportRejectsParameterizedMetadataRow() throws IOException {
    Path sourceRoot = root("cr4");
    write(sourceRoot, "demo/Config.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component public class Config {
          @org.springframework.context.annotation.Bean
          public java.util.List<String> listBean() { return null; }
        }
        """);
    write(sourceRoot, "demo/Consumer.java", """
        package demo;
        import java.util.*;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired public Consumer(List list) { }
        }
        """);
    AnalysisContext context = springContext(sourceRoot, List.of(
        producerRow("listBean", "java.util.List", "demo.Config", "listBean"),
        row("parameterized-row", "java.util.List<java.lang.String>",
            "demo.Outside")));
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    assertEquals(SemanticCallFacts.Certainty.DEFINITE,
        injection(on, "demo.Consumer").certainty(),
        "the wildcard form rejects the parameterized row exactly like "
            + "the explicit-import form — one identity across import "
            + "styles");
  }

  // CR2-8566 (CodeRabbit 4724438566): the mirror of the divergence guard —
  // when the shape lookup DECLINES (here: a same-arity constructor
  // overload pair makes the unique-member lookup ambiguous), the
  // requested identity is UNVERIFIED and the index contract arm must
  // abstain rather than admit the unverified textual identity.
  @Tag("sootup")
  @Test
  void absentShapeDoesNotAdmitAnUnverifiedIdentity() throws IOException {
    Path sourceRoot = root("cr2b");
    write(sourceRoot, "demo/Consumer.java", """
        package demo;
        import java.io.Serializable;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          public interface Serializable { }
          @Autowired public Consumer(Serializable record) { }
          @Autowired public Consumer(java.util.List list) { }
        }
        """);
    write(sourceRoot, "demo/RecordBean.java", """
        package demo;
        import java.io.*;
        import org.springframework.stereotype.Component;
        @Component public class RecordBean implements Serializable {
        }
        """);
    AnalysisContext context = springContext(sourceRoot);
    System.setProperty(FLAG, "true");
    SourceMetadataScanner scanner = new SourceMetadataScanner(context);
    SourceMetadataScannerState.InjectionPoint point = injectionPoint(
        scanner, "demo.Consumer", "<init>");
    assertEquals(Optional.empty(),
        JavacInjectionTypeShapes.of(scanner).requestedShape(point, 0),
        "the same-arity constructor overloads make the lookup ambiguous");
    SemanticCallFacts on = analyze(context);
    List<SemanticCallFacts.Fact> serializableInjections =
        injections(on, "demo.Consumer#<init>(Serializable");
    assertFalse(serializableInjections.isEmpty(),
        "the Serializable constructor's injection fact exists: "
            + on.frameworkFacts());
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED,
        serializableInjections.get(0).certainty(),
        "an absent requested shape abstains: the unverified textual "
            + "identity (java.io.Serializable) must not match the "
            + "candidate's supertype shapes");
  }

  // CR2-8554 (CodeRabbit 4724438554): an UNQUALIFIED row contract that the
  // consumer file cannot resolve (wildcard import) must keep the row's
  // eligibility — import-style independence for the contract arm.
  @Tag("sootup")
  @Test
  void unqualifiedRowContractKeepsEligibility() throws IOException {
    Path sourceRoot = root("cr4b");
    write(sourceRoot, "demo/Config.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component public class Config {
          @org.springframework.context.annotation.Bean
          public java.util.List<String> listBean() { return null; }
        }
        """);
    write(sourceRoot, "demo/Consumer.java", """
        package demo;
        import java.util.*;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired public Consumer(List list) { }
        }
        """);
    AnalysisContext context = springContext(sourceRoot, List.of(
        producerRow("listBean", "java.util.List", "demo.Config", "listBean"),
        contractRow("array-list", "java.util.ArrayList", "demo.Outside",
            "List")));
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        injection(on, "demo.Consumer").certainty(),
        "an unqualified row contract resolves against the shape "
            + "(C6-style simple-name semantics) exactly like the "
            + "qualified spelling under an explicit import — one "
            + "eligibility answer across import styles");
  }

  // CR2-8561 (CodeRabbit 4724438561): the vacuum path must count a
  // SCANNED producer whose ASSOCIATED row declares the requested
  // contract — the textual path counts it, so the vacuum repair must not
  // hide a competitor and leave an unopposed DEFINITE.
  @Tag("sootup")
  @Test
  void vacuumPathCountsProducersWithMatchingContractRows()
      throws IOException {
    Path sourceRoot = root("cr5");
    write(sourceRoot, "demo/Config.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component public class Config {
          @org.springframework.context.annotation.Bean
          public java.util.List<String> listBean() { return null; }
        }
        """);
    write(sourceRoot, "demo/ArrayListConfig.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component public class ArrayListConfig {
          @org.springframework.context.annotation.Bean
          public java.util.ArrayList<String> arrayBean() { return null; }
        }
        """);
    write(sourceRoot, "demo/Consumer.java", """
        package demo;
        import java.util.*;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired public Consumer(List list) { }
        }
        """);
    AnalysisContext context = springContext(sourceRoot, List.of(
        producerRow("listBean", "java.util.List", "demo.Config", "listBean"),
        producerContractRow("arrayBean", "java.util.ArrayList",
            "demo.ArrayListConfig", "arrayBean", "java.util.List")));
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        injection(on, "demo.Consumer").certainty(),
        "the ArrayList producer's contract row keeps it in the eligible "
            + "set in the vacuum case, exactly as the textual path counts "
            + "it — no unopposed DEFINITE");
  }

  // CR2-8597 (CodeRabbit 4724438597): a focused C5 generic-guard pin at
  // the seam — the erased spelling does NOT resolve textually (wildcard
  // JDK import), so the vacuum guard cannot block; ONLY the generics
  // guard holds the row admission back. (An end-to-end certainty cell is
  // unconstructible here: a generic requested type with a vacuum base
  // cannot match any scanned candidate — the generic tail needs the full
  // canonical, which needs the base resolved — a pre-existing
  // limitation, so the row's admission is pinned directly.)
  @Tag("sootup")
  @Test
  void genericGuardAloneHoldsTheVacuumRow() throws IOException {
    Path sourceRoot = root("cr6");
    write(sourceRoot, "demo/Config.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component public class Config {
          @org.springframework.context.annotation.Bean
          public java.util.Comparator<String> comparatorBean() {
            return null;
          }
        }
        """);
    write(sourceRoot, "demo/Consumer.java", """
        package demo;
        import java.util.*;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired public Consumer(Comparator<String> comparator) { }
        }
        """);
    AnalysisContext context = springContext(sourceRoot, List.of(row(
        "erased-row", "java.util.Comparator", "demo.Outside")));
    System.setProperty(FLAG, "true");
    SourceMetadataScanner scanner = new SourceMetadataScanner(context);
    SourceMetadataScannerState.SourceFile consumer =
        file(scanner, sourceRoot, "demo/Consumer.java");
    // The vacuum premise: the erased spelling does not resolve textually.
    assertEquals(Optional.empty(),
        scanner.resolveReferenceType("Comparator", consumer));
    SourceMetadataScannerState.InjectionPoint point = injectionPoint(
        scanner, "demo.Consumer", "<init>");
    Optional<String> shape =
        JavacInjectionTypeShapes.of(scanner).requestedShape(point, 0);
    assertEquals(Optional.of("java.util.Comparator"), shape);
    // Only the generics guard holds this row back — red under exactly a
    // gate-removal mutation.
    assertFalse(BoundedFrameworkModelMetadataState
        .metadataCandidateTypeMatches(scanner, consumer,
            "Comparator<String>",
            row("erased-row", "java.util.Comparator", "demo.Outside"),
            shape),
        "the generic requested type keeps the erased row out even though "
            + "its erased spelling is a textual vacuum and the shape is "
            + "present");
  }

  // CR3-8554 (CodeRabbit 4724558598): the ambiguity case — with TWO
  // selected source types sharing the simple name (a.List, b.List), the
  // unresolvable simple-name contract is genuinely ambiguous, and the
  // ambiguity must resolve toward COUNTING the row (uncertainty
  // preserved): excluding it would risk an unopposed DEFINITE, the
  // repo's primary bug class. Red at HEAD (the C6 count guard rejects
  // the row -> DEFINITE).
  @Tag("sootup")
  @Test
  void ambiguousSimpleNameRowContractPreservesUncertainty()
      throws IOException {
    Path sourceRoot = root("cr7");
    write(sourceRoot, "a/List.java", "package a; public class List { }\n");
    write(sourceRoot, "b/List.java", "package b; public class List { }\n");
    write(sourceRoot, "demo/Config.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component public class Config {
          @org.springframework.context.annotation.Bean
          public java.util.List<String> listBean() { return null; }
        }
        """);
    write(sourceRoot, "demo/Consumer.java", """
        package demo;
        import java.util.*;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired public Consumer(List list) { }
        }
        """);
    AnalysisContext context = springContext(sourceRoot, List.of(
        producerRow("listBean", "java.util.List", "demo.Config", "listBean"),
        contractRow("ambiguous-row", "java.util.ArrayList", "demo.Outside",
            "List")));
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        injection(on, "demo.Consumer").certainty(),
        "an ambiguous simple-name row contract is a POTENTIAL competitor "
            + "(a.List, b.List, or the shape's java.util.List — the row "
            + "cannot be proven not to compete): the row is counted and "
            + "the certainty stays POSSIBLE, never an unopposed DEFINITE");
  }

  // CR4-8554 (CodeRabbit 4724642492): the certainty distinction — an
  // unresolved simple-name contract may keep a scanned producer in the
  // eligibility set (the fallback is retained for competitor counting),
  // but it must NEVER establish certainty: a java.awt.List producer with
  // an ambiguous "List" contract row must not become a DEFINITE match
  // for a java.util.List injection. Red at HEAD (the fallback feeds
  // typeMatchCertain -> DEFINITE).
  @Tag("sootup")
  @Test
  void unresolvedContractCannotEstablishCertainty() throws IOException {
    Path sourceRoot = root("cr8");
    write(sourceRoot, "demo/AwtConfig.java", """
        package demo;
        import java.awt.*;
        import org.springframework.stereotype.Component;
        @Component public class AwtConfig {
          @org.springframework.context.annotation.Bean
          public List awtListBean() { return null; }
        }
        """);
    write(sourceRoot, "demo/Consumer.java", """
        package demo;
        import java.util.*;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired public Consumer(List list) { }
        }
        """);
    AnalysisContext context = springContext(sourceRoot, List.of(
        producerContractRow("awtListBean", "java.awt.List", "demo.AwtConfig",
            "awtListBean", "List")));
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED,
        injection(off, "demo.Consumer").certainty(),
        "flag-off golden: the textual vacuum abstains");
    assertTrue(injection(on, "demo.Consumer").callee()
            .contains("awtListBean"),
        "flag-on: the ambiguous-contract producer stays in the match set "
            + "for competitor eligibility");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        injection(on, "demo.Consumer").certainty(),
        "an unresolved contract cannot establish certainty — the "
            + "java.awt.List producer is retained as a potential match "
            + "but the certainty stays POSSIBLE, never DEFINITE");
  }

  // CR5-8561 (CodeRabbit 4724720338): a GENERIC-SPELLED associated row
  // contract must stay an eligible competitor for a RAW request — the
  // textual arm it mirrors (contractMatchesType) ERASES the contract for
  // non-generic requests, so dropping it in the vacuum case hides a
  // competitor and yields an unopposed DEFINITE. Red at HEAD (the
  // generics gate on the row spelling rejects it -> DEFINITE).
  @Tag("sootup")
  @Test
  void genericSpelledRowContractStaysEligibleForRawRequests()
      throws IOException {
    Path sourceRoot = root("cr9");
    write(sourceRoot, "demo/Config.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component public class Config {
          @org.springframework.context.annotation.Bean
          public java.util.List<String> listBean() { return null; }
        }
        """);
    write(sourceRoot, "demo/ArrayListConfig.java", """
        package demo;
        import org.springframework.stereotype.Component;
        @Component public class ArrayListConfig {
          @org.springframework.context.annotation.Bean
          public java.util.ArrayList<String> arrayBean() { return null; }
        }
        """);
    write(sourceRoot, "demo/Consumer.java", """
        package demo;
        import java.util.*;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired public Consumer(List list) { }
        }
        """);
    AnalysisContext context = springContext(sourceRoot, List.of(
        producerRow("listBean", "java.util.List", "demo.Config", "listBean"),
        producerContractRow("arrayBean", "java.util.ArrayList",
            "demo.ArrayListConfig", "arrayBean",
            "java.util.List<java.lang.String>")));
    System.setProperty(FLAG, "false");
    SemanticCallFacts off = analyze(context);
    System.setProperty(FLAG, "true");
    SemanticCallFacts on = analyze(context);
    assertEquals(SemanticCallFacts.Certainty.UNRESOLVED,
        injection(off, "demo.Consumer").certainty(),
        "flag-off golden: the textual vacuum abstains");
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE,
        injection(on, "demo.Consumer").certainty(),
        "a generic-spelled row contract is ERASED for a raw request "
            + "(mirroring contractMatchesType) and stays an eligible "
            + "competitor — no unopposed DEFINITE");
  }

  // ------------------------------------------------------------------
  // Helpers
  // ------------------------------------------------------------------

  private SemanticCallFacts analyze(AnalysisContext context) {
    return new JavaAnalysisAdapter().analyze(context);
  }

  private static List<SemanticCallFacts.Fact> injections(
      SemanticCallFacts facts, String owner) {
    return facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .filter(item -> item.caller().contains(owner))
        .toList();
  }

  private SemanticCallFacts.Fact injection(
      SemanticCallFacts facts, String owner) {
    List<SemanticCallFacts.Fact> matches = injections(facts, owner);
    assertFalse(matches.isEmpty(), "no injection fact for " + owner + ": "
        + facts.frameworkFacts());
    return matches.get(0);
  }

  private SourceMetadataScannerState.InjectionPoint injectionPoint(
      SourceMetadataScanner scanner, String owner, String member) {
    return scanner.injectionPoints(AnalysisContext.Framework.SPRING_BOOT)
        .stream()
        .filter(point -> point.ownerType().equals(owner))
        .filter(point -> point.member().equals(member))
        .findFirst()
        .orElseThrow();
  }

  /**
   * Asserts byte-identical injection-fact parity between the flag states:
   * a NONEMPTY snapshot of the COMPLETE facts (the record's toString —
   * id, caller, callee, certainty, status, modelRule, evidence,
   * limitation; sorted) must be equal, so a dropped fact, a changed
   * identity, or any other field drift fails (CodeRabbit 4724438585 /
   * 4724552001). Both runs analyze the SAME context, so temp paths and
   * digests are identical and no normalization is needed.
   */
  private static void assertInjectionParity(
      SemanticCallFacts off, SemanticCallFacts on, String owner) {
    List<String> offSnapshot = injectionSnapshot(off, owner);
    assertFalse(offSnapshot.isEmpty(),
        "the flag-off facts must exist for a parity pin: " + owner);
    assertEquals(offSnapshot, injectionSnapshot(on, owner),
        "byte-identical parity: " + owner);
  }

  private static List<String> injectionSnapshot(
      SemanticCallFacts facts, String owner) {
    return injections(facts, owner).stream()
        .map(SemanticCallFacts.Fact::toString)
        .sorted()
        .toList();
  }

  private SourceMetadataScannerState.SourceFile file(
      SourceMetadataScanner scanner, Path sourceRoot, String relative) {
    Path root = sourceRoot.resolve(relative);
    return scanner.files().stream()
        .filter(item -> item.path().equals(root))
        .findFirst().orElseThrow();
  }

  private Path root(String id) throws IOException {
    return Files.createDirectories(
        temp.resolve(id).resolve("src/main/java"));
  }

  private AnalysisContext springContext(Path sourceRoot)
      throws IOException {
    return springContext(sourceRoot, List.of());
  }

  private AnalysisContext springContext(
      Path sourceRoot, List<AnalysisContext.BindingCandidateMetadata> rows)
      throws IOException {
    return context(AnalysisContext.Framework.SPRING_BOOT, sourceRoot,
        "2.7.18", 17, rows);
  }

  private AnalysisContext quarkusContext(Path sourceRoot) throws IOException {
    return context(AnalysisContext.Framework.QUARKUS, sourceRoot,
        "3.40.1", 21, List.of());
  }

  private AnalysisContext context(
      AnalysisContext.Framework framework, Path sourceRoot,
      String frameworkVersion, int release,
      List<AnalysisContext.BindingCandidateMetadata> rows) throws IOException {
    Path project = sourceRoot.getParent().getParent().getParent();
    Path classes = Files.createDirectories(project.resolve("classes"));
    return AnalysisContext.builder()
        .id(project.getFileName().toString())
        .framework(framework)
        .frameworkVersion(frameworkVersion)
        .fixtureId("javac-injection-contract-test")
        .javaRelease(release)
        .repositoryRoot(project)
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot,
            AnalysisContext.Scope.PRODUCTION, true)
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

  private static AnalysisContext.BindingCandidateMetadata row(
      String id, String candidateType, String declaringType) {
    return new AnalysisContext.BindingCandidateMetadata(
        id, candidateType, List.of(), List.of(), "bean", declaringType,
        null, null, List.of(), List.of(), true, false, false, null, null);
  }

  private static AnalysisContext.BindingCandidateMetadata producerRow(
      String id, String candidateType, String declaringType,
      String producerMethod) {
    return new AnalysisContext.BindingCandidateMetadata(
        id, candidateType, List.of(), List.of(), "producer", declaringType,
        producerMethod, null, List.of(), List.of(), true, false, false,
        null, null);
  }

  private static AnalysisContext.BindingCandidateMetadata contractRow(
      String id, String candidateType, String declaringType,
      String contract) {
    return new AnalysisContext.BindingCandidateMetadata(
        id, candidateType, List.of(contract), List.of(), "bean",
        declaringType, null, null, List.of(), List.of(), true, false,
        false, null, null);
  }

  private static AnalysisContext.BindingCandidateMetadata producerContractRow(
      String id, String candidateType, String declaringType,
      String producerMethod, String contract) {
    return new AnalysisContext.BindingCandidateMetadata(
        id, candidateType, List.of(contract), List.of(), "producer",
        declaringType, producerMethod, null, List.of(), List.of(), true,
        false, false, null, null);
  }

  private static void write(Path root, String relative, String source)
      throws IOException {
    Path path = root.resolve(relative);
    Files.createDirectories(path.getParent());
    Files.writeString(path, source);
  }
}
