package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.Isolated;
import org.junit.jupiter.api.parallel.ResourceLock;

/**
 * Issue #62: the per-member javac abstention evidence channel. Flag-on,
 * every javac consumer that declines (correlation guard, parameter
 * repair, framework-annotation mirror) attaches a {@code javacAbstention}
 * evidence attribute to the affected fact — the blast-radius-safe
 * visibility the scan-global diagnostics surface cannot provide
 * ({@code ServiceLoaderDescriptorScanner.isUnique} blocks DEFINITE
 * promotion for the WHOLE scan when {@code scan.diagnostics()} is
 * non-empty).
 *
 * <p>The class runs same-thread and {@link Isolated isolated} from all
 * other classes because it writes the flag, which production scan code
 * reads.
 */
@Isolated
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("javac-adapter-analysis")
class JavacAbstentionEvidenceTest {
  /** Opt-out flag: defaults ON since #66; "false" pins the textual path. */
  private static final String FLAG = "flpath.java.symbolindex";

  @TempDir Path temp;

  @AfterEach
  void clearFlag() {
    System.clearProperty(FLAG);
  }

  // C1: a proxy target whose owner file declares a nested type makes the
  // owner unprovable for name+arity correlation — the descriptor keeps
  // the textual dialect, and the proxy fact's evidence must say WHY.
  @Test
  void proxyTargetDescriptorAbstentionIsVisiblePerFact() throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        import org.springframework.scheduling.annotation.Async;
        import org.springframework.stereotype.Service;
        @Async @Service public class ProxyService {
          class Nested { }
          public String visible() { return ""; }
        }
        """));
    SemanticCallFacts.Fact proxy = frameworkFact(facts, "proxy_dispatch",
        "demo.ProxyService#visible");
    assertEquals("multi_type_file", attribute(proxy, "javacAbstention"),
        proxy.evidence().toString());
    assertEquals("demo.ProxyService#visible(0)",
        attribute(proxy, "javacAbstentionMember"), proxy.evidence().toString());
    assertTrue(proxy.certainty() == SemanticCallFacts.Certainty.POSSIBLE,
        "the abstention is visibility-only; the certainty is the pre-#62 "
            + "value: " + proxy.certainty());
    assertTrue(facts.diagnostics().isEmpty(),
        "the per-member channel never enters scan.diagnostics(): "
            + facts.diagnostics());
  }

  // C2: an unresolved classpath type in the signature makes the member
  // error-typed; the underlying javac error code must ride the fact.
  @Test
  void errorTypedMemberCarriesTheIndexDiagnostics() throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        import org.springframework.scheduling.annotation.Async;
        import org.springframework.stereotype.Service;
        @Async @Service public class ErrorService {
          public missing.Thing broken() { return null; }
        }
        """));
    SemanticCallFacts.Fact proxy = frameworkFact(facts, "proxy_dispatch",
        "demo.ErrorService#broken");
    assertEquals("error_type_member", attribute(proxy, "javacAbstention"),
        proxy.evidence().toString());
    String diagnostics = attribute(proxy, "javacAbstentionDiagnostics");
    assertTrue(diagnostics != null && diagnostics.startsWith("compiler.err."),
        "the javac error code recorded by the index must be visible: "
            + proxy.evidence());
    assertTrue(facts.diagnostics().isEmpty(), facts.diagnostics().toString());
  }

  // E1 (#76): the diagnostics join is MEMBER-level — two error-typed
  // members in one file, each carrying a DISTINCT javac code kind (a
  // missing package prefix vs. an unresolvable simple name in a
  // resolvable package; probe-verified literals: doesnotexist vs.
  // cannot.find.symbol). Each member's abstention carries ONLY its own
  // code; the file-level join carried both to each.
  @Test
  void errorDiagnosticsAreMemberScoped() throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        import org.springframework.scheduling.annotation.Async;
        import org.springframework.stereotype.Service;
        @Async @Service public class ErrorPair {
          public missing.Thing first() { return null; }
          public void second(java.util.NoSuch arg) { }
        }
        """));
    SemanticCallFacts.Fact first = frameworkFact(facts, "proxy_dispatch",
        "demo.ErrorPair#first");
    assertEquals("error_type_member", attribute(first, "javacAbstention"),
        first.evidence().toString());
    assertEquals("compiler.err.doesnt.exist",
        attribute(first, "javacAbstentionDiagnostics"),
        "first()'s abstention carries ONLY its own missing-package code: "
            + first.evidence());
    SemanticCallFacts.Fact second = frameworkFact(facts, "proxy_dispatch",
        "demo.ErrorPair#second");
    assertEquals("error_type_member", attribute(second, "javacAbstention"),
        second.evidence().toString());
    // The javac CODE for an unresolvable simple name in a resolvable
    // package is cant.resolve.location (the message reads "cannot find
    // symbol"; the CODE differs — probed at RED, as the plan requires).
    assertEquals("compiler.err.cant.resolve.location",
        attribute(second, "javacAbstentionDiagnostics"),
        "second()'s abstention carries ONLY its own unresolvable-symbol code: "
            + second.evidence());
  }

  // E2 (#76): a BODY error (an unresolvable variable inside a method
  // body — that method is NOT error-typed, its signature is clean) is
  // excluded from the error-typed sibling's member-scoped diagnostics;
  // the file-level join carried both codes to the abstaining member.
  @Test
  void bodyErrorsAreExcludedFromSiblingDiagnostics() throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        import org.springframework.scheduling.annotation.Async;
        import org.springframework.stereotype.Service;
        @Async @Service public class BodyError {
          public missing.Thing broken() { return null; }
          public void clean() { int y = zzz; }
        }
        """));
    SemanticCallFacts.Fact broken = frameworkFact(facts, "proxy_dispatch",
        "demo.BodyError#broken");
    assertEquals("error_type_member", attribute(broken, "javacAbstention"),
        broken.evidence().toString());
    assertEquals("compiler.err.doesnt.exist",
        attribute(broken, "javacAbstentionDiagnostics"),
        "broken()'s abstention excludes clean()'s body error: "
            + broken.evidence());
    assertNull(attribute(frameworkFact(facts, "proxy_dispatch",
            "demo.BodyError#clean"), "javacAbstention"),
        "a body error does not error-type the member's signature");
  }

  // E3 (#76 review round 1, finding 1): the error-codes union is
  // NAME-filtered — two same-arity, different-name error members (the
  // distinct-code-kind discipline) must not leak each other's codes
  // through the (owner, name, arity) identity.
  @Test
  void errorDiagnosticsUnionIsNameFiltered() throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        import org.springframework.scheduling.annotation.Async;
        import org.springframework.stereotype.Service;
        @Async @Service public class ErrorNames {
          public void alpha(missing.Thing arg) { }
          public void beta(java.util.NoSuch arg) { }
        }
        """));
    SemanticCallFacts.Fact alpha = frameworkFact(facts, "proxy_dispatch",
        "demo.ErrorNames#alpha");
    assertEquals("compiler.err.doesnt.exist",
        attribute(alpha, "javacAbstentionDiagnostics"),
        "alpha()'s abstention must not carry beta()'s code (same arity, "
            + "different name): " + alpha.evidence());
    SemanticCallFacts.Fact beta = frameworkFact(facts, "proxy_dispatch",
        "demo.ErrorNames#beta");
    assertEquals("compiler.err.cant.resolve.location",
        attribute(beta, "javacAbstentionDiagnostics"),
        "beta()'s abstention must not carry alpha()'s code (same arity, "
            + "different name): " + beta.evidence());
  }

  // C3: mirrored overloads whose textual vectors hit a type parameter
  // (the unresolved-bounds class) abstain with their own code.
  @Test
  void typeParameterOverloadGroupHasItsOwnCode() throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        public class Thing { }
        """, """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.stereotype.Service;
        @Service public class BeanFactory<T> {
          @Bean public Thing make(T value) { return null; }
          public Thing make(java.lang.String value) { return null; }
        }
        """, """
        package demo;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired public Consumer(Thing thing) { }
        }
        """));
    SemanticCallFacts.Fact binding = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .filter(item -> item.evidence().stream().anyMatch(evidence ->
            evidence.attributes().getOrDefault("candidateId", "")
                .startsWith("demo.BeanFactory#make")))
        .findFirst()
        .orElseThrow(() -> new AssertionError(facts.frameworkFacts().toString()));
    assertEquals("type_parameter_overload_group",
        attribute(binding, "javacAbstention"), binding.evidence().toString());
    assertEquals("demo.BeanFactory#make(1)",
        attribute(binding, "javacAbstentionMember"), binding.evidence().toString());
  }

  // C4 + C5: a producer in a multi-type file — the descriptor and the
  // producer type both keep the textual dialect, the bean_candidate
  // evidence carries the code, and the candidate type is unchanged
  // (visibility-only).
  @Test
  void producerAbstentionIsVisibleOnTheCandidateEvidence() throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        public class Thing { }
        """, """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.stereotype.Service;
        @Service public class ProducerConfig {
          class Helper { }
          @Bean public Thing build(java.lang.String value) {
            return null;
          }
        }
        """, """
        package demo;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired public Consumer(Thing thing) { }
        }
        """));
    SemanticCallFacts.Fact binding = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .filter(item -> item.evidence().stream().anyMatch(evidence ->
            "demo.ProducerConfig#build(java.lang.String value)".equals(
                evidence.attributes().get("candidateId"))))
        .findFirst()
        .orElseThrow(() -> new AssertionError(facts.frameworkFacts().toString()));
    assertEquals("multi_type_file", attribute(binding, "javacAbstention"),
        binding.evidence().toString());
    // Both the descriptor seam and the producer-TYPE seam derive the
    // owner through the declarationStart normalization (#77), so the
    // two identities agree on the owner — they remain distinct key
    // families because they describe different lookups that can both
    // decline for one candidate (review round 1, finding 2).
    assertEquals("demo.ProducerConfig#build(1)",
        attribute(binding, "javacAbstentionMember"), binding.evidence().toString());
    assertEquals("multi_type_file",
        attribute(binding, "javacProducerTypeAbstention"),
        binding.evidence().toString());
    assertEquals("demo.ProducerConfig#build(1)",
        attribute(binding, "javacProducerTypeAbstentionMember"),
        binding.evidence().toString());
    boolean textualCandidateType = binding.evidence().stream()
        .anyMatch(evidence -> "demo.Thing".equals(
            evidence.attributes().get("candidateType")));
    assertTrue(textualCandidateType,
        "the producer type keeps its textual spelling (visibility-only): "
            + binding.evidence());
  }

  // N1 (#77): the producer-type seam's owner anchor is normalized — a
  // Quarkus producer method declared after a nested type carries the
  // TOP-LEVEL owner in its abstention identity, not the nested type
  // the raw extraction start anchored on. The code stays
  // multi_type_file (divergence requires a second same-file type, so
  // the correlation is blocked regardless) and the producer type
  // keeps its textual spelling.
  @Test
  void quarkusProducerAbstentionNamesTheNormalizedOwner() throws IOException {
    SemanticCallFacts facts = analyzeQuarkus(quarkusDivergenceSources());
    SemanticCallFacts.Fact binding = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .filter(item -> item.evidence().stream().anyMatch(evidence ->
            "demo.ProducerConfig#build(java.lang.String value)".equals(
                evidence.attributes().get("candidateId"))))
        .findFirst()
        .orElseThrow(() -> new AssertionError(facts.frameworkFacts().toString()));
    assertEquals("multi_type_file",
        attribute(binding, "javacProducerTypeAbstention"),
        binding.evidence().toString());
    assertEquals("demo.ProducerConfig#build(1)",
        attribute(binding, "javacProducerTypeAbstentionMember"),
        binding.evidence().toString());
    boolean textualCandidateType = binding.evidence().stream()
        .anyMatch(evidence -> "demo.Thing".equals(
            evidence.attributes().get("candidateType")));
    assertTrue(textualCandidateType,
        "divergence blocks the correlation, so the producer type keeps "
            + "its textual spelling: " + binding.evidence());
  }

  // N1 flag-off twin (expected-green on both trees): the opt-out arm
  // emits NO javac*Abstention* evidence anywhere on the binding fact
  // (the assertNoAbstentionAttributes sweep) and the producer type
  // stays textual.
  @Test
  void quarkusProducerAbstentionIsFlagGated() throws IOException {
    System.setProperty(FLAG, "false");
    SemanticCallFacts optedOut = analyzeQuarkus(quarkusDivergenceSources());
    SemanticCallFacts.Fact binding = optedOut.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .filter(item -> item.evidence().stream().anyMatch(evidence ->
            "demo.ProducerConfig#build(java.lang.String value)".equals(
                evidence.attributes().get("candidateId"))))
        .findFirst()
        .orElseThrow(() -> new AssertionError(optedOut.frameworkFacts().toString()));
    assertNoAbstentionAttributes(binding, "flag-off producer seam");
    boolean textualCandidateType = binding.evidence().stream()
        .anyMatch(evidence -> "demo.Thing".equals(
            evidence.attributes().get("candidateType")));
    assertTrue(textualCandidateType,
        "the producer type keeps its textual spelling: " + binding.evidence());
  }

  // M1 (#90): the producer mirror lookup's owner is normalized — a
  // producer method declared after a nested type looks up its mirrors
  // against the TRUE owner, so a same-arity overload group declines
  // mirror_member_ambiguous with the NORMALIZED identity instead of
  // naming the nested type the raw extraction start anchored on.
  @Test
  void producerMirrorAbstentionNamesTheNormalizedOwner() throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        public class Thing { }
        """, """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.stereotype.Service;
        @Service public class AmbiguousAfterNested {
          class Helper { }
          @Bean public Thing make(java.lang.String value) { return null; }
          public Thing make(java.lang.Integer count) { return null; }
        }
        """, """
        package demo;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired public Consumer(Thing thing) { }
        }
        """));
    SemanticCallFacts.Fact binding = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .filter(item -> item.evidence().stream().anyMatch(evidence ->
            evidence.attributes().getOrDefault("candidateId", "")
                .startsWith("demo.AmbiguousAfterNested#make")))
        .findFirst()
        .orElseThrow(() -> new AssertionError(facts.frameworkFacts().toString()));
    assertEquals("mirror_member_ambiguous",
        attribute(binding, "javacMirrorAbstention"), binding.evidence().toString());
    assertEquals("demo.AmbiguousAfterNested#make(1)",
        attribute(binding, "javacMirrorAbstentionMember"), binding.evidence().toString());
  }

  // M1b (#90): the succeeds-shape control — a SINGLE producer method
  // declared after a nested type correlates its mirrors against the
  // true owner (the lookup succeeds, so the mirror decline and its
  // nested-owner identity are gone), while the sibling seams on the
  // same fact still abstain (non-vacuity: the flag is on and the
  // descriptor/producer-type declines survive).
  @Test
  void producerMirrorLookupSucceedsAgainstTheNormalizedOwner() throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        public class Thing { }
        """, """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.stereotype.Service;
        @Service public class SingleAfterNested {
          class Helper { }
          @Bean public Thing build(java.lang.String value) { return null; }
        }
        """, """
        package demo;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired public Consumer(Thing thing) { }
        }
        """));
    SemanticCallFacts.Fact binding = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .filter(item -> item.evidence().stream().anyMatch(evidence ->
            evidence.attributes().getOrDefault("candidateId", "")
                .startsWith("demo.SingleAfterNested#build")))
        .findFirst()
        .orElseThrow(() -> new AssertionError(facts.frameworkFacts().toString()));
    assertNull(attribute(binding, "javacMirrorAbstention"),
        "the mirror lookup runs against the true owner and succeeds: "
            + binding.evidence());
    assertNull(attribute(binding, "javacMirrorAbstentionMember"),
        "no nested-owner mirror identity may remain: " + binding.evidence());
    assertEquals("multi_type_file", attribute(binding, "javacAbstention"),
        "the sibling seams still abstain (non-vacuity): "
            + binding.evidence());
    assertEquals("demo.SingleAfterNested#build(1)",
        attribute(binding, "javacProducerTypeAbstentionMember"),
        binding.evidence().toString());
  }

  // M2 (#90): the injection-point seam's owner is normalized — a
  // setter declared after a nested type in a component names the
  // TOP-LEVEL owner in the fact identity, and the binding row naming
  // the true owner can select it (today the misattributed nested
  // owner blocks the row match, leaving the injection unresolved).
  @Test
  void injectionPointAfterANestedTypeNamesTheTrueOwnerAndSelectsItsRow()
      throws IOException {
    Path sourceRoot = temp.resolve("abstention-m2/src/main/java");
    write(sourceRoot.resolve("demo/Thing.java"), """
        package demo;
        import org.springframework.stereotype.Component;
        @Component public class Thing { }
        """);
    writeSources(sourceRoot, List.of("""
        package demo;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          class Helper { }
          @Autowired void setThing(Thing thing) { }
        }
        """));
    AnalysisContext context = AnalysisContext.builder()
        .id("spring-boot-production")
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("fsi-spring-boot")
        .javaRelease(17)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("abstention-m2/classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspath(List.of())
        .dependencyClasspathRequired(false)
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "spring-bean-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"))
        .frameworkBindingMetadata(new AnalysisContext.FrameworkBindingMetadata(
            "0.1.0",
            List.of(new AnalysisContext.BindingCandidateMetadata(
                "thing-bean", "demo.Thing", List.of(), List.of(), "bean",
                true, false, false)),
            List.of(new AnalysisContext.ResolvedBindingMetadata(
                "thing-binding",
                "demo.Consumer",
                "setThing",
                "Thing",
                null,
                List.of(),
                "thing-bean",
                true,
                true,
                "selected binding naming the true owner",
                null,
                null)),
            List.of()))
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
    SemanticCallFacts facts = new JavaAnalysisAdapter().analyze(
        context, AnalysisGraph.empty());
    SemanticCallFacts.Fact injection = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .filter(item -> item.evidence().stream().anyMatch(evidence ->
            evidence.attributes().getOrDefault("injectionKind", "")
                .equals("method")))
        .findFirst()
        .orElseThrow(() -> new AssertionError(facts.frameworkFacts().toString()));
    assertEquals("spring:injection:demo.Consumer#setThing(Thing)",
        injection.caller(), injection.evidence().toString());
    assertTrue(injection.evidence().stream()
            .anyMatch(evidence -> evidence.symbols()
                .contains("demo.Consumer#setThing(Thing)")),
        "the evidence symbol names the true owner: " + injection.evidence());
    assertEquals("demo.Thing#<init>", injection.callee(),
        "the binding row naming the true owner selects the candidate: "
            + injection.evidence());
  }

  // M4 (#90, kills RESOLUTION-77 mutation 3's equivalent mutant): a
  // producer declared INSIDE a nested type — the producer-type seam's
  // ownerTypeFor names the nested type because that IS the true owner
  // (file.typeName() would name the top-level type; the mutant is red
  // under this cell). Expected-green control on both trees.
  @Test
  void producerInsideANestedTypeNamesTheNestedOwner() throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        public class Thing { }
        """, """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.stereotype.Service;
        @Service public class Config {
          class Helper {
            @Bean public Thing make(java.lang.String value) { return null; }
          }
        }
        """, """
        package demo;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired public Consumer(Thing thing) { }
        }
        """));
    SemanticCallFacts.Fact binding = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .filter(item -> item.evidence().stream().anyMatch(evidence ->
            evidence.attributes().getOrDefault("candidateId", "")
                .startsWith("demo.Config#make")))
        .findFirst()
        .orElseThrow(() -> new AssertionError(facts.frameworkFacts().toString()));
    assertEquals("multi_type_file",
        attribute(binding, "javacProducerTypeAbstention"),
        binding.evidence().toString());
    assertEquals("demo.Config$Helper#make(1)",
        attribute(binding, "javacProducerTypeAbstentionMember"),
        "the nested type is the TRUE owner of a member declared inside "
            + "it (ownerTypeFor, not file.typeName()): "
            + binding.evidence());
  }

  /** The N1 divergence fixture, shared by the cell and its flag-off
   * twin so the twin cannot drift from the cell it gates. */
  private static List<String> quarkusDivergenceSources() {
    return List.of("""
        package demo;
        public class Thing { }
        """, """
        package demo;
        import jakarta.inject.Inject;
        @jakarta.enterprise.context.ApplicationScoped public class ProducerConfig {
          class Helper { }
          @jakarta.enterprise.inject.Produces public Thing build(java.lang.String value) {
            return null;
          }
        }
        """, """
        package demo;
        import jakarta.inject.Inject;
        @jakarta.enterprise.context.ApplicationScoped public class Consumer {
          @Inject Thing thing;
        }
        """);
  }

  // N2 (#77, producer-arm D3 analog; expected-green on both trees):
  // a single-type-file producer whose correlation succeeds gets the
  // CANONICAL correlated return type as its candidate type — asserted
  // at the beanCandidates() level, because the injection binding
  // match consults the raw producerSignature, not the normalized
  // candidateType. The on-demand-import return spelling makes the
  // textual fallback blank, so a silently failing correlation (or a
  // mis-resolved owner) fails this cell instead of passing vacuously.
  @Test
  void correlatingProducerCarriesTheCanonicalReturnType() throws IOException {
    Path sourceRoot = temp.resolve("abstention-n2/src/main/java");
    writeSources(sourceRoot, List.of("""
        package demo;
        import org.springframework.context.annotation.Bean;
        import java.util.*;
        public class OptionalProducer {
          @Bean public Optional make() { return null; }
        }
        """));
    AnalysisContext scanContext =
        context(sourceRoot, temp.resolve("abstention-n2/classes"), List.of());
    SourceMetadataScannerState.BeanCandidate producer =
        new SourceMetadataScanner(scanContext)
            .beanCandidates(AnalysisContext.Framework.SPRING_BOOT)
            .stream()
            .filter(candidate -> candidate.producerMethod().equals("make"))
            .findFirst()
            .orElseThrow();
    assertEquals("java.util.Optional", producer.candidateType(),
        "the correlated member's canonical return type is the producer "
            + "bean type (the textual on-demand spelling resolves empty): "
            + producer);
    assertEquals(JavacAbstentionEvidence.NONE, producer.producerTypeAbstention(),
        "a correlating producer carries no abstention: " + producer);
  }

  // C6: the interface-method descriptor of a JDK dynamic proxy feature
  // abstains when the interface file declares a nested type.
  @Test
  void interfaceProxyDescriptorAbstentionIsVisible() throws IOException {
    SemanticCallFacts facts = analyzeDynamic(List.of("""
        package demo;
        public interface Api {
          class Inner { }
          void run(java.lang.String value);
        }
        """, """
        package demo;
        import java.lang.reflect.Proxy;
        public class ApiProxyFactory {
          public Api wrap() {
            return (Api) Proxy.newProxyInstance(Api.class.getClassLoader(),
                new Class<?>[]{Api.class}, (proxy, method, args) -> null);
          }
        }
        """));
    SemanticCallFacts.Fact proxy = facts.providerFacts().stream()
        .filter(item -> item.relationshipType().equals("proxy_dispatch"))
        .filter(item -> item.callee().equals("demo.Api#run"))
        .findFirst()
        .orElseThrow(() -> new AssertionError(facts.providerFacts().toString()));
    assertEquals("multi_type_file", attribute(proxy, "javacAbstention"),
        proxy.evidence().toString());
  }

  // C7: the interface-method descriptor's two lookups decline for
  // different reasons on one fixture: the correlation's bijection fails
  // on the sibling-count mismatch (a comment-corrupted overload is
  // excluded from the sibling set, seam A) while the per-parameter
  // repair's unique member lookup sees the same-arity overload pair
  // (seam B, annotation_member_ambiguous) — both declines visible under
  // their own keys. (A same-ERASED-signature overload pair is illegal
  // Java — javac collapses it to one index member — so the bijection's
  // collision arm is not constructible; RED-calibration finding.)
  @Test
  void repairDeclineCarriesItsOwnKey() throws IOException {
    SemanticCallFacts facts = analyzeDynamic(List.of("""
        package demo;
        public interface Overloaded {
          void run(@Mar$k java.lang.String first);
          void run(/* odd */ java.lang.Integer count);
        }
        """, """
        package demo;
        import java.lang.reflect.Proxy;
        public class OverloadedProxyFactory {
          public Overloaded wrap() {
            return (Overloaded) Proxy.newProxyInstance(
                Overloaded.class.getClassLoader(),
                new Class<?>[]{Overloaded.class}, (proxy, method, args) -> null);
          }
        }
        """));
    SemanticCallFacts.Fact proxy = facts.providerFacts().stream()
        .filter(item -> item.relationshipType().equals("proxy_dispatch"))
        .filter(item -> item.callee().equals("demo.Overloaded#run"))
        .findFirst()
        .orElseThrow(() -> new AssertionError(facts.providerFacts().toString()));
    assertEquals("overload_group_mismatch", attribute(proxy, "javacAbstention"),
        proxy.evidence().toString());
    assertEquals("annotation_member_ambiguous",
        attribute(proxy, "javacRepairAbstention"), proxy.evidence().toString());
  }

  // C8: an ambiguous same-arity producer overload group correlates
  // through the bijection (seam A succeeds, no javacAbstention) but
  // defeats the unique member lookup behind the framework-annotation
  // mirror (seam C) — the mirror decline is visible under its own key.
  @Test
  void mirrorDeclineIsVisibleAlongsideTheCorrelationAbstention() throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        public class Thing { }
        """, """
        package demo;
        import org.springframework.context.annotation.Bean;
        import org.springframework.stereotype.Service;
        @Service public class AmbiguousProducer {
          @Bean public Thing make(java.lang.String value) { return null; }
          public Thing make(java.lang.Integer count) { return null; }
        }
        """, """
        package demo;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.stereotype.Component;
        @Component public class Consumer {
          @Autowired public Consumer(Thing thing) { }
        }
        """));
    SemanticCallFacts.Fact binding = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .filter(item -> item.evidence().stream().anyMatch(evidence ->
            evidence.attributes().getOrDefault("candidateId", "")
                .startsWith("demo.AmbiguousProducer#make")))
        .findFirst()
        .orElseThrow(() -> new AssertionError(facts.frameworkFacts().toString()));
    assertNull(attribute(binding, "javacAbstention"),
        "the bijection correlates the group; only the mirror declines: "
            + binding.evidence());
    assertEquals("mirror_member_ambiguous",
        attribute(binding, "javacMirrorAbstention"), binding.evidence().toString());
  }

  // C9: the repository guaranteed-contract check consults the correlated
  // first parameter; when that correlation abstains, the declared
  // method's delegation fact carries the code.
  @Test
  void repositorySignatureAbstentionIsVisibleOnTheDelegationFact() throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        public interface AccountRepository
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          class Inner { }
          Account findById(java.lang.String bogus);
        }
        """));
    SemanticCallFacts.Fact findById = facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("delegated_implementation"))
        .filter(item -> item.caller().equals("demo.AccountRepository#findById"))
        .filter(item -> item.evidence().stream().anyMatch(evidence ->
            "findById(java.lang.String)".equals(
                evidence.attributes().get("repositoryMethod"))))
        .findFirst()
        .orElseThrow(() -> new AssertionError(facts.frameworkFacts().toString()));
    assertEquals("multi_type_file", attribute(findById, "javacAbstention"),
        findById.evidence().toString());
    assertEquals("demo.AccountRepository#findById(1)",
        attribute(findById, "javacAbstentionMember"), findById.evidence().toString());
  }

  // C10: a reflection site whose receiver is a caller PARAMETER, inside
  // a member whose correlation abstains — the reflection fact carries
  // the CALLER member's code, distinct from the #25 target evidence; a
  // field-receiver twin carries no caller attribute (causality), and the
  // addJdkOwnerSites arm (Constructor parameter receiver) is covered.
  @Test
  void reflectionCallerAbstentionIsVisibleAndCausal() throws IOException {
    SemanticCallFacts parameter = analyzeDynamic(List.of("""
        package demo;
        public class Sites {
          void call(Class<?> loader) {
            loader.getMethod("run");
          }
          class Nested { }
        }
        """));
    SemanticCallFacts.Fact site = parameter.providerFacts().stream()
        .filter(item -> item.relationshipType().equals("reflection"))
        .filter(item -> item.caller().startsWith("demo.Sites#"))
        .findFirst()
        .orElseThrow(() -> new AssertionError(parameter.providerFacts().toString()));
    assertEquals("multi_type_file", attribute(site, "javacCallerAbstention"),
        site.evidence().toString());
    assertEquals("demo.Sites#call(1)",
        attribute(site, "javacCallerAbstentionMember"), site.evidence().toString());

    SemanticCallFacts field = analyzeDynamic(List.of("""
        package demo;
        public class FieldSites {
          Class<?> loader;
          void call() {
            loader.getMethod("run");
          }
          class Nested { }
        }
        """));
    SemanticCallFacts.Fact fieldSite = field.providerFacts().stream()
        .filter(item -> item.relationshipType().equals("reflection"))
        .filter(item -> item.caller().startsWith("demo.FieldSites#"))
        .findFirst()
        .orElseThrow(() -> new AssertionError(field.providerFacts().toString()));
    assertNull(attribute(fieldSite, "javacCallerAbstention"),
        "a field receiver never consulted the correlation arm: "
            + fieldSite.evidence());

    SemanticCallFacts constructor = analyzeDynamic(List.of("""
        package demo;
        public class CtorSites {
          void call(java.lang.reflect.Constructor<?> ctor) {
            ctor.newInstance();
          }
          class Nested { }
        }
        """));
    SemanticCallFacts.Fact ctorSite = constructor.providerFacts().stream()
        .filter(item -> item.relationshipType().equals("reflection"))
        .filter(item -> item.caller().startsWith("demo.CtorSites#"))
        .findFirst()
        .orElseThrow(() -> new AssertionError(constructor.providerFacts().toString()));
    assertEquals("multi_type_file",
        attribute(ctorSite, "javacCallerAbstention"),
        "the isJdkApiOwner arm reaches isDeclaredVariableBefore too: "
            + ctorSite.evidence());
  }

  // D1: the blast-radius pin — an abstaining fixture AND a ServiceLoader
  // DEFINITE site in one scan: promotion is untouched, diagnostics stay
  // empty, the abstention is on the fact.
  @Tag("sootup")
  @Test
  void abstentionsDoNotBlockServiceLoaderDefinitePromotion() throws IOException {
    Path source = Files.createDirectories(temp.resolve("blast/src/main/java"));
    Path classes = Files.createDirectories(temp.resolve("blast/classes"));
    Path dependencies = Files.createDirectories(temp.resolve("blast/deps"));
    Path provider = source.resolve("demo/Handler.java");
    Path implementation = source.resolve("demo/HandlerImpl.java");
    Path app = source.resolve("demo/App.java");
    write(provider, "package demo; public interface Handler { void record(); }\n");
    write(implementation,
        "package demo; public class HandlerImpl implements Handler { public void record() {} }\n");
    write(app, """
        package demo;
        import java.util.ServiceLoader;
        class App {
          void call() { ServiceLoader.load(Handler.class).forEach(h -> h.record()); }
          void reflect(Class<?> loader) throws Exception { loader.getMethod("record"); }
          class Nested { }
        }
        """);
    assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, null, null,
        "--release", "17", "-g", "-d", classes.toString(), provider.toString(),
        implementation.toString(), app.toString()));
    Path unique = dependencies.resolve("unique.jar");
    jar(unique, "demo.HandlerImpl");

    AnalysisContext context = context(source, classes, List.of(unique));
    SemanticCallFacts facts = new JavaAnalysisAdapter().analyze(context);
    List<SemanticCallFacts.Fact> serviceLoaderFacts = facts.providerFacts().stream()
        .filter(item -> item.relationshipType().equals("service_loader"))
        .toList();
    assertFalse(serviceLoaderFacts.isEmpty(),
        "the ServiceLoader site must produce facts: " + facts.providerFacts());
    assertTrue(serviceLoaderFacts.stream()
        .allMatch(item -> item.certainty() == SemanticCallFacts.Certainty.DEFINITE),
        "an unrelated abstention must not block DEFINITE promotion: "
            + serviceLoaderFacts);
    assertTrue(facts.diagnostics().isEmpty(),
        "the channel must never enter scan.diagnostics(): " + facts.diagnostics());
    assertTrue(facts.providerFacts().stream()
        .filter(item -> item.relationshipType().equals("reflection"))
        .anyMatch(item -> item.evidence().stream()
            .anyMatch(evidence -> "multi_type_file".equals(
                evidence.attributes().get("javacCallerAbstention")))),
        "the abstention rides the reflection fact: " + facts.providerFacts());
  }

  // D2: the opt-out twin — flag "false" produces no abstention attributes
  // anywhere (the ungated paths included).
  @Test
  void optOutScanCarriesNoAbstentionAttributes() throws IOException {
    System.setProperty(FLAG, "false");
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        import org.springframework.scheduling.annotation.Async;
        import org.springframework.stereotype.Service;
        @Async @Service public class ProxyService {
          class Nested { }
          public String visible() { return ""; }
        }
        """, """
        package demo;
        public interface AccountRepository
            extends org.springframework.data.jpa.repository.JpaRepository<Account, Long> {
          class Inner { }
          Account findById(java.lang.String bogus);
        }
        """));
    boolean anyAbstentionAttribute = facts.frameworkFacts().stream()
        .anyMatch(item -> item.evidence().stream()
            .anyMatch(evidence -> evidence.attributes().keySet().stream()
                .anyMatch(key -> key.startsWith("javac") && key.contains("Abstention"))));
    assertFalse(anyAbstentionAttribute,
        "the opt-out path is byte-identical to main: " + facts.frameworkFacts());
    boolean anyProviderAbstention = facts.providerFacts().stream()
        .anyMatch(item -> item.evidence().stream()
            .anyMatch(evidence -> evidence.attributes().keySet().stream()
                .anyMatch(key -> key.startsWith("javac") && key.contains("Abstention"))));
    assertFalse(anyProviderAbstention,
        "the opt-out provider path is byte-identical to main: "
            + facts.providerFacts());
  }

  // D3: the control — a correlating member carries NO attribute.
  @Test
  void correlatingMembersCarryNoAbstention() throws IOException {
    SemanticCallFacts facts = analyze(List.of("""
        package demo;
        import org.springframework.scheduling.annotation.Async;
        import org.springframework.stereotype.Service;
        @Async @Service public class ProxyService {
          public String visible() { return ""; }
        }
        """));
    SemanticCallFacts.Fact proxy = frameworkFact(facts, "proxy_dispatch",
        "demo.ProxyService#visible");
    assertNull(attribute(proxy, "javacAbstention"),
        "a correlated member has nothing to abstain about: "
            + proxy.evidence());
  }

  // D4: cache-ordering pin — the same context analyzed twice carries
  // identical attributes, and a flag-off scan of the same fixture (warm
  // JVM, fresh context) carries none: attributes follow the flag, never
  // the cache order.
  @Test
  void abstentionAttributesAreCacheOrderIndependent() throws IOException {
    Path sourceRoot = temp.resolve("cache-order/src/main/java");
    write(sourceRoot.resolve("demo/Sites.java"), """
        package demo;
        public class Sites {
          void call(Class<?> loader) {
            loader.getMethod("run");
          }
          class Nested { }
        }
        """);
    AnalysisContext context = context(sourceRoot, temp.resolve("cache-order/classes"),
        List.of());
    SemanticCallFacts first = dynamicScan(context);
    SemanticCallFacts second = dynamicScan(context);
    assertEquals(
        first.providerFacts().stream()
            .filter(item -> item.relationshipType().equals("reflection"))
            .findFirst().orElseThrow().evidence().toString(),
        second.providerFacts().stream()
            .filter(item -> item.relationshipType().equals("reflection"))
            .findFirst().orElseThrow().evidence().toString(),
        "repeated scans of one context are identical");
    assertTrue(second.providerFacts().stream()
            .filter(item -> item.relationshipType().equals("reflection"))
            .allMatch(item -> item.evidence().stream().anyMatch(evidence ->
                "multi_type_file".equals(
                    evidence.attributes().get("javacCallerAbstention")))),
        "the warm second scan keeps the attribute: "
            + second.providerFacts());
    System.setProperty(FLAG, "false");
    Path optOutRoot = temp.resolve("cache-order-optout/src/main/java");
    write(optOutRoot.resolve("demo/Sites.java"), """
        package demo;
        public class Sites {
          void call(Class<?> loader) {
            loader.getMethod("run");
          }
          class Nested { }
        }
        """);
    write(optOutRoot.resolve("demo/Overloaded.java"), """
        package demo;
        public interface Overloaded {
          void run(@Mar$k java.lang.String first);
          void run(/* odd */ java.lang.Integer count);
        }
        """);
    write(optOutRoot.resolve("demo/ProxySites.java"), """
        package demo;
        import java.lang.reflect.Proxy;
        public class ProxySites {
          void wrap(java.lang.reflect.Proxy Proxy) {
            Proxy.newProxyInstance(null, null, null);
          }
          class Nested { }
        }
        """);
    write(optOutRoot.resolve("demo/OverloadedProxyFactory.java"), """
        package demo;
        import java.lang.reflect.Proxy;
        public class OverloadedProxyFactory {
          public Overloaded wrap() {
            return (Overloaded) Proxy.newProxyInstance(
                Overloaded.class.getClassLoader(),
                new Class<?>[]{Overloaded.class}, (proxy, method, args) -> null);
          }
        }
        """);
    SemanticCallFacts optedOut = dynamicScan(
        context(optOutRoot, temp.resolve("cache-order-optout/classes"), List.of()));
    // CR-1, finding 4709913135 + CR-2 (thread 4710214825): the flag-off
    // twins for the UNGATED paths, each requiring the fact to exist and
    // sweeping EVERY javac*Abstention* key on it.
    SemanticCallFacts.Fact reflectionSite = optedOut.providerFacts().stream()
        .filter(item -> item.relationshipType().equals("reflection"))
        .filter(item -> item.caller().startsWith("demo.Sites#"))
        .findFirst()
        .orElseThrow(() -> new AssertionError(optedOut.providerFacts().toString()));
    assertNoAbstentionAttributes(reflectionSite, "flag-off reflection re-query");
    SemanticCallFacts.Fact repairSite = optedOut.providerFacts().stream()
        .filter(item -> item.relationshipType().equals("proxy_dispatch"))
        .filter(item -> item.callee().equals("demo.Overloaded#run"))
        .findFirst()
        .orElseThrow(() -> new AssertionError(optedOut.providerFacts().toString()));
    assertNoAbstentionAttributes(repairSite, "flag-off descriptor/repair decline");
    SemanticCallFacts.Fact proxySite = optedOut.providerFacts().stream()
        .filter(item -> item.relationshipType().equals("proxy_dispatch"))
        .filter(item -> item.caller().startsWith("demo.ProxySites#"))
        .findFirst()
        .orElseThrow(() -> new AssertionError(optedOut.providerFacts().toString()));
    assertNoAbstentionAttributes(proxySite, "flag-off proxy caller gate");
  }

  /** Requires that NO javac*Abstention* key appears on the fact. */
  private static void assertNoAbstentionAttributes(
      SemanticCallFacts.Fact fact, String context) {
    assertTrue(fact.evidence().stream()
            .noneMatch(evidence -> evidence.attributes().keySet().stream()
                .anyMatch(key -> key.startsWith("javac") && key.contains("Abstention"))),
        context + " carries no abstention attribute: " + fact.evidence());
  }

  // D5 (review round 2, finding 1): a FAILED index build is a scan-global
  // integrity failure, not a per-member abstention — the channel stays
  // silent rather than labeling every decline multi_type_file.
  @Test
  void failedIndexBuildIsNotAMemberAbstention() throws IOException {
    JavacSourceSymbolIndex.COMPILER.set(() -> null);
    try {
      SemanticCallFacts facts = analyze(List.of("""
          package demo;
          import org.springframework.scheduling.annotation.Async;
          import org.springframework.stereotype.Service;
          @Async @Service public class ProxyService {
            class Nested { }
            public String visible() { return ""; }
          }
          """));
      SemanticCallFacts.Fact proxy = frameworkFact(facts, "proxy_dispatch",
          "demo.ProxyService#visible");
      assertNull(attribute(proxy, "javacAbstention"),
          "a failed index build must not be mislabeled a per-member cause: "
              + proxy.evidence());
      assertTrue(facts.diagnostics().isEmpty(),
          "the integrity failure stays on the index diagnostics surface: "
              + facts.diagnostics());
    } finally {
      JavacSourceSymbolIndex.COMPILER.set(ToolProvider::getSystemJavaCompiler);
    }
  }

  // D6 (review round 2, finding 3): the PROXY path's caller-abstention
  // gate, in the affirmative — a bare-receiver proxy construction inside
  // a member whose correlation abstains.
  @Test
  void proxyCallerAbstentionIsVisible() throws IOException {
    SemanticCallFacts facts = analyzeDynamic(List.of("""
        package demo;
        import java.lang.reflect.Proxy;
        public class ProxySites {
          void wrap(java.lang.reflect.Proxy Proxy) {
            Proxy.newProxyInstance(null, null, null);
          }
          class Nested { }
        }
        """));
    SemanticCallFacts.Fact proxy = facts.providerFacts().stream()
        .filter(item -> item.relationshipType().equals("proxy_dispatch"))
        .filter(item -> item.caller().startsWith("demo.ProxySites#"))
        .findFirst()
        .orElseThrow(() -> new AssertionError(facts.providerFacts().toString()));
    assertEquals("multi_type_file",
        attribute(proxy, "javacCallerAbstention"), proxy.evidence().toString());
    assertEquals("demo.ProxySites#wrap(1)",
        attribute(proxy, "javacCallerAbstentionMember"), proxy.evidence().toString());
  }

  // S1a (#403, PLAN-434-S1 §1.1): the Class.forName/Proxy static-import
  // lanes are facts-first — JLS 3.3 folds the escape before lexing, so
  // the folded spelling arms both lanes through the Authority's
  // ImportFacts while the textual regex sees no import at all (its
  // blind shape; the missed dynamic site is the incomplete-scan class).
  @Test
  void staticImportLanesFoldTheEscapedSpelling() throws IOException {
    SemanticCallFacts facts = analyzeDynamic(List.of("""
        package demo;
        import static java.lang.Class.forNam\\u0065;
        import static java.lang.reflect.Proxy.newProxyInstanc\\u0065;
        public class EscapedStaticImports {
          Object load(String name) { return forName(name); }
          Object wrap() { return newProxyInstance(null, null, null); }
        }
        """));
    reflectionFactBySymbol(
        facts, "demo.EscapedStaticImports#load", "Class.forName");
    facts.providerFacts().stream()
        .filter(item -> item.relationshipType().equals("proxy_dispatch"))
        .filter(item -> item.caller().startsWith("demo.EscapedStaticImports#wrap"))
        .findFirst()
        .orElseThrow(() -> new AssertionError(facts.providerFacts().toString()));
  }

  // D7 (CodeRabbit CR-1, finding 4709913078): a PARTIAL index — one
  // missing source root, another root indexed — carries an integrity
  // code but still holds usable members. The lookups must keep their
  // results (the index dialect descriptor), and only the per-member
  // evidence is silenced.
  @Test
  void partialIndexKeepsLookupResultsAndSilencesEvidence() throws IOException {
    Path sourceRoot = temp.resolve("partial/src/main/java");
    write(sourceRoot.resolve("demo/Api.java"), """
        package demo;
        public interface Api {
          void run(String value);
        }
        """);
    write(sourceRoot.resolve("demo/ApiProxyFactory.java"), """
        package demo;
        import java.lang.reflect.Proxy;
        public class ApiProxyFactory {
          public Api wrap() {
            return (Api) Proxy.newProxyInstance(Api.class.getClassLoader(),
                new Class<?>[]{Api.class}, (proxy, method, args) -> null);
          }
        }
        """);
    AnalysisContext context = AnalysisContext.builder()
        .id("spring-boot-production")
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("fsi-spring-boot")
        .javaRelease(17)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("partial/classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .sourceRoot("other/src/main/java",
            temp.resolve("partial-missing/src/main/java"),
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspath(List.of())
        .dependencyClasspathRequired(false)
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "spring-bean-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"))
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
    SemanticCallFacts facts = dynamicScan(context);
    SemanticCallFacts.Fact proxy = facts.providerFacts().stream()
        .filter(item -> item.relationshipType().equals("proxy_dispatch"))
        .filter(item -> item.callee().equals("demo.Api#run"))
        .findFirst()
        .orElseThrow(() -> new AssertionError(facts.providerFacts().toString()));
    assertEquals("(java.lang.String)",
        attribute(proxy, "targetDescriptor"),
        "a partial index keeps its lookup results — the index dialect, "
            + "not the textual fallback: " + proxy.evidence());
    assertNull(attribute(proxy, "javacAbstention"),
        "the integrity code silences the per-member evidence, not the "
            + "lookup: " + proxy.evidence());
  }

  // D8 (CodeRabbit CR-1, finding 4709913104): a type parameter at array
  // rank 2 must still abstain the overload group; a non-generic rank-2
  // control still correlates.
  @Test
  void rankTwoTypeParameterArraysAbstainAndNonGenericArraysCorrelate() throws IOException {
    SemanticCallFacts facts = analyzeDynamic(List.of("""
        package demo;
        public interface Rank<T> {
          void run(T[][] grid);
          void run(String[] single);
          void grid(String[][] wide);
          void grid(int[] narrow);
        }
        """, """
        package demo;
        import java.lang.reflect.Proxy;
        public class RankProxyFactory {
          public Rank wrap() {
            return (Rank) Proxy.newProxyInstance(Rank.class.getClassLoader(),
                new Class<?>[]{Rank.class}, (proxy, method, args) -> null);
          }
        }
        """));
    SemanticCallFacts.Fact run = facts.providerFacts().stream()
        .filter(item -> item.relationshipType().equals("proxy_dispatch"))
        .filter(item -> item.callee().equals("demo.Rank#run"))
        .findFirst()
        .orElseThrow(() -> new AssertionError(facts.providerFacts().toString()));
    assertEquals("type_parameter_overload_group",
        attribute(run, "javacAbstention"),
        "T[][] must be recognized as a type parameter at rank 2: "
            + run.evidence());
    SemanticCallFacts.Fact grid = facts.providerFacts().stream()
        .filter(item -> item.relationshipType().equals("proxy_dispatch"))
        .filter(item -> item.callee().equals("demo.Rank#grid"))
        .findFirst()
        .orElseThrow(() -> new AssertionError(facts.providerFacts().toString()));
    assertNull(attribute(grid, "javacAbstention"),
        "non-generic rank-2 and rank-1 array overloads still correlate: "
            + grid.evidence());
  }

  // D9 (CodeRabbit CR-1 finding 4709913104 + CR-2/CR-3 follow-ups): the
  // MIRRORED rank-2 case with CROSSED vectors — class type parameters
  // NAMED after the imported types they shadow, with crossed bounds
  // (the JavacTypeShapeMigrationTest shadowing model at rank 2) — and
  // the non-generic control with TWO rank-2 overloads, verifying each
  // declaration's correlated member both by its fact's descriptor and
  // DIRECTLY through the correlation's parameterTypes().
  @Test
  void mirroredRankTwoOverloadsAbstainAndControlsSelectTheirMembers() throws IOException {
    SemanticCallFacts mirrored = analyzeDynamic(List.of("""
        package demo;
        import java.util.List;
        import java.util.Set;
        public interface Mirror<List extends java.util.Set, Set extends java.util.List> {
          void pick(List[][] first);
          void pick(Set[][] second);
        }
        """, """
        package demo;
        import java.lang.reflect.Proxy;
        public class MirrorProxyFactory {
          public Mirror wrap() {
            return (Mirror) Proxy.newProxyInstance(Mirror.class.getClassLoader(),
                new Class<?>[]{Mirror.class}, (proxy, method, args) -> null);
          }
        }
        """));
    List<SemanticCallFacts.Fact> mirroredPicks = mirrored.providerFacts().stream()
        .filter(item -> item.relationshipType().equals("proxy_dispatch"))
        .filter(item -> item.callee().equals("demo.Mirror#pick"))
        .toList();
    assertEquals(2, mirroredPicks.size(),
        "both mirrored rank-2 overloads must produce facts: "
            + mirrored.providerFacts());
    assertTrue(mirroredPicks.stream()
            .allMatch(item -> "type_parameter_overload_group".equals(
                attribute(item, "javacAbstention"))),
        "both crossed rank-2 type-parameter overloads must abstain: "
            + mirroredPicks);

    Path controlRoot = temp.resolve("grid-control/src/main/java");
    write(controlRoot.resolve("demo/Grid.java"), """
        package demo;
        public interface Grid {
          void pick(String[][] wide);
          void pick(int[][] narrow);
        }
        """);
    write(controlRoot.resolve("demo/GridProxyFactory.java"), """
        package demo;
        import java.lang.reflect.Proxy;
        public class GridProxyFactory {
          public Grid wrap() {
            return (Grid) Proxy.newProxyInstance(Grid.class.getClassLoader(),
                new Class<?>[]{Grid.class}, (proxy, method, args) -> null);
          }
        }
        """);
    AnalysisContext controlContext = context(
        controlRoot, temp.resolve("grid-control/classes"), List.of());
    SemanticCallFacts controls = dynamicScan(controlContext);
    List<SemanticCallFacts.Fact> picks = controls.providerFacts().stream()
        .filter(item -> item.relationshipType().equals("proxy_dispatch"))
        .filter(item -> item.callee().equals("demo.Grid#pick"))
        .toList();
    assertEquals(2, picks.size(), controls.providerFacts().toString());
    // Each declaration's correlated member is verified by ITS fact's
    // descriptor: exactly one fact per overload shape, abstention-free.
    for (String expected : List.of("(java.lang.String[][])", "(int[][])")) {
      List<SemanticCallFacts.Fact> own = picks.stream()
          .filter(pick -> expected.equals(attribute(pick, "targetDescriptor")))
          .toList();
      assertEquals(1, own.size(),
          "the " + expected + " overload selects its own member: " + picks);
      assertNull(attribute(own.get(0), "javacAbstention"),
          "each non-generic rank-2 overload correlates: " + own.get(0).evidence());
    }
    // And DIRECTLY: each textual declaration correlates to the member
    // whose parameterTypes() are that declaration's own erased vector.
    SourceMetadataScanner scanner = new SourceMetadataScanner(controlContext);
    SourceMetadataScannerState.SourceFile gridFile = scanner.files().stream()
        .filter(file -> file.typeName().equals("demo.Grid"))
        .findFirst()
        .orElseThrow(() -> new AssertionError(scanner.files().toString()));
    List<List<String>> correlatedVectors = SourceMetadataScanner.methods(gridFile)
        .stream()
        .filter(method -> method.name().equals("pick"))
        .map(method -> JavacMemberCorrelation.of(scanner)
            .correlatedMethod(gridFile, "demo.Grid", method)
            .memberOptional().orElseThrow().parameterTypes())
        .toList();
    assertEquals(List.of(
        List.of("java.lang.String[][]"),
        List.of("int[][]")), correlatedVectors,
        "each Grid declaration selects its OWN member's vector");
  }

  // E1 (#78): a reflection site whose receiver type was transitively
  // INFERRED from a parameter-initialized local (var method =
  // loader.getMethod(...); method.invoke(...)) — the INVOKE fact carries
  // the caller abstention; a field-initialized twin stays clean (the
  // transitive chain consulted a field arm, not the parameter arm). The
  // invoke fact is selected by its site symbol: the getMethod fact sorts
  // first and already carries the attribute (the direct arm), so a
  // caller-filter findFirst() would assert the wrong fact.
  @Test
  void transitiveInvokeCallerAbstentionIsVisibleAndCausal() throws IOException {
    SemanticCallFacts parameter = analyzeDynamic(List.of("""
        package demo;
        public class Sites {
          void call(Class<?> loader) throws Exception {
            var method = loader.getMethod("run");
            method.invoke(this);
          }
          class Nested { }
        }
        """));
    SemanticCallFacts.Fact invoke = invokeFact(parameter, "demo.Sites#");
    assertEquals("multi_type_file", attribute(invoke, "javacCallerAbstention"),
        invoke.evidence().toString());
    assertEquals("demo.Sites#call(1)",
        attribute(invoke, "javacCallerAbstentionMember"), invoke.evidence().toString());
    assertTrue(parameter.diagnostics().isEmpty(),
        "the transitive abstention never enters scan.diagnostics(): "
            + parameter.diagnostics());

    SemanticCallFacts field = analyzeDynamic(List.of("""
        package demo;
        public class FieldSites {
          Class<?> loader;
          void call() throws Exception {
            var method = loader.getMethod("run");
            method.invoke(this);
          }
          class Nested { }
        }
        """));
    SemanticCallFacts.Fact fieldInvoke = invokeFact(field, "demo.FieldSites#");
    assertNull(attribute(fieldInvoke, "javacCallerAbstention"),
        "a field-initialized transitive chain never consulted the parameter "
            + "arm: " + fieldInvoke.evidence());
    SemanticCallFacts.Fact fieldLookup = lookupFact(field, "demo.FieldSites#");
    assertNull(attribute(fieldLookup, "javacCallerAbstention"),
        "the field twin's direct site stays clean too: " + fieldLookup.evidence());
  }

  // E2 (#78): the ClassLoader chain (var cl = klass.getClassLoader();
  // cl.loadClass(...)) — the loadClass fact carries the caller abstention,
  // and the choke-point capture holds ONLY the site offset: the dead
  // initializer-internal entry from the inference caller is gone.
  @Test
  void transitiveClassLoaderChainCapturesOnlyTheSiteOffset() throws IOException {
    Path sourceRoot = temp.resolve("transitive-loader/src/main/java");
    write(sourceRoot.resolve("demo/Account.java"),
        "package demo; public class Account {}\n");
    write(sourceRoot.resolve("demo/LoaderSites.java"), """
        package demo;
        public class LoaderSites {
          void call(Class<?> klass) {
            var cl = klass.getClassLoader();
            cl.loadClass("X");
          }
          class Nested { }
        }
        """);
    AnalysisContext scanContext =
        context(sourceRoot, temp.resolve("transitive-loader/classes"), List.of());
    SourceMetadataScanner scanner = new SourceMetadataScanner(scanContext);
    SemanticCallFacts facts = dynamicScanWith(scanner, scanContext);
    // CodeRabbit (PR #80 review): snapshot the capture set BEFORE
    // reflectionSites re-runs extraction — the re-run can extend the live
    // set, so a post-run read could pass vacuously.
    SourceMetadataScannerState.SourceFile loaderFile = scanner.files().stream()
        .filter(candidate -> candidate.typeName().equals("demo.LoaderSites"))
        .findFirst()
        .orElseThrow(() -> new AssertionError(scanner.files().toString()));
    java.util.Set<Integer> captured =
        java.util.Set.copyOf(scanner.parameterReceiverOffsets(loaderFile));
    SemanticCallFacts.Fact load = facts.providerFacts().stream()
        .filter(item -> item.relationshipType().equals("reflection"))
        .filter(item -> item.caller().startsWith("demo.LoaderSites#"))
        .findFirst()
        .orElseThrow(() -> new AssertionError(facts.providerFacts().toString()));
    assertEquals("multi_type_file", attribute(load, "javacCallerAbstention"),
        load.evidence().toString());
    assertEquals("demo.LoaderSites#call(1)",
        attribute(load, "javacCallerAbstentionMember"), load.evidence().toString());
    int siteOffset = scanner.reflectionSites(loaderFile).stream()
        .filter(site -> site.symbol().equals("ClassLoader.loadClass"))
        .findFirst()
        .orElseThrow(() -> new AssertionError(scanner.reflectionSites(loaderFile).toString()))
        .offset();
    assertEquals(java.util.Set.of(siteOffset), captured,
        "the capture holds only the loadClass site offset — the "
            + "initializer-internal dead entry is gone: " + captured);
  }

  // E3 (#78): two inference hops (var c = klass.forName(...);
  // var m = c.getMethod(...); m.invoke(...)) — the capture threads through
  // a nested var arm to the invoke site. The exact-set pin (implementation
  // review round 1) holds all THREE site offsets — it crosses
  // isRecognizedClassLookup and isJdkClassForNameExpression's owner check,
  // so reverting either switched inference caller to the setting entry
  // loses the invoke offset (and its fact's attribute) while dead
  // initializer-internal entries return.
  @Test
  void twoHopTransitiveChainCarriesCallerAbstention() throws IOException {
    Path sourceRoot = temp.resolve("transitive-chain/src/main/java");
    write(sourceRoot.resolve("demo/Account.java"),
        "package demo; public class Account {}\n");
    write(sourceRoot.resolve("demo/ChainSites.java"), """
        package demo;
        public class ChainSites {
          void call(Class<?> klass) throws Exception {
            var c = klass.forName("X");
            var m = c.getMethod("run");
            m.invoke(this);
          }
          class Nested { }
        }
        """);
    AnalysisContext scanContext =
        context(sourceRoot, temp.resolve("transitive-chain/classes"), List.of());
    SourceMetadataScanner scanner = new SourceMetadataScanner(scanContext);
    SemanticCallFacts facts = dynamicScanWith(scanner, scanContext);
    // CodeRabbit (PR #80 review): snapshot before reflectionSites re-runs
    // extraction (see E2).
    SourceMetadataScannerState.SourceFile chainFile = scanner.files().stream()
        .filter(candidate -> candidate.typeName().equals("demo.ChainSites"))
        .findFirst()
        .orElseThrow(() -> new AssertionError(scanner.files().toString()));
    java.util.Set<Integer> captured =
        java.util.Set.copyOf(scanner.parameterReceiverOffsets(chainFile));
    SemanticCallFacts.Fact invoke = facts.providerFacts().stream()
        .filter(item -> item.relationshipType().equals("reflection"))
        .filter(item -> item.caller().startsWith("demo.ChainSites#"))
        .filter(item -> item.evidence().stream()
            .anyMatch(evidence -> evidence.symbols().contains("Method.invoke")))
        .findFirst()
        .orElseThrow(() -> new AssertionError(facts.providerFacts().toString()));
    assertEquals("multi_type_file", attribute(invoke, "javacCallerAbstention"),
        invoke.evidence().toString());
    assertEquals("demo.ChainSites#call(1)",
        attribute(invoke, "javacCallerAbstentionMember"), invoke.evidence().toString());
    java.util.Set<Integer> siteOffsets = scanner.reflectionSites(chainFile).stream()
        .map(SourceMetadataScannerState.DynamicSite::offset)
        .collect(java.util.stream.Collectors.toCollection(java.util.LinkedHashSet::new));
    assertEquals(siteOffsets, captured,
        "the capture holds exactly the three site offsets (forName, getMethod, "
            + "invoke) — no initializer-internal dead entry: " + captured);
  }

  // E6 (#78, implementation review round 1): the loadClass-initializer
  // path crosses isRecognizedClassLoaderLookup's classify arm — the
  // loadClass fact carries the abstention directly, the getMethod and
  // invoke facts through the var-inferred chain, and the capture set
  // holds exactly the three real site offsets.
  @Test
  void loadClassInitializerChainCapturesOnlySiteOffsets() throws IOException {
    Path sourceRoot = temp.resolve("transitive-load/src/main/java");
    write(sourceRoot.resolve("demo/Account.java"),
        "package demo; public class Account {}\n");
    write(sourceRoot.resolve("demo/LoadSites.java"), """
        package demo;
        public class LoadSites {
          void call(ClassLoader loader) throws Exception {
            var c = loader.loadClass("X");
            var m = c.getMethod("run");
            m.invoke(this);
          }
          class Nested { }
        }
        """);
    AnalysisContext scanContext =
        context(sourceRoot, temp.resolve("transitive-load/classes"), List.of());
    SourceMetadataScanner scanner = new SourceMetadataScanner(scanContext);
    SemanticCallFacts facts = dynamicScanWith(scanner, scanContext);
    // CodeRabbit (PR #80 review): snapshot before reflectionSites re-runs
    // extraction (see E2).
    SourceMetadataScannerState.SourceFile loadFile = scanner.files().stream()
        .filter(candidate -> candidate.typeName().equals("demo.LoadSites"))
        .findFirst()
        .orElseThrow(() -> new AssertionError(scanner.files().toString()));
    java.util.Set<Integer> captured =
        java.util.Set.copyOf(scanner.parameterReceiverOffsets(loadFile));
    List<SemanticCallFacts.Fact> sites = facts.providerFacts().stream()
        .filter(item -> item.relationshipType().equals("reflection"))
        .filter(item -> item.caller().startsWith("demo.LoadSites#"))
        .toList();
    assertEquals(3, sites.size(), facts.providerFacts().toString());
    assertTrue(sites.stream()
            .allMatch(item -> "multi_type_file".equals(
                attribute(item, "javacCallerAbstention"))),
        "the direct loadClass site and both var-inferred sites carry the "
            + "caller abstention: " + sites);
    java.util.Set<Integer> siteOffsets = scanner.reflectionSites(loadFile).stream()
        .map(SourceMetadataScannerState.DynamicSite::offset)
        .collect(java.util.stream.Collectors.toCollection(java.util.LinkedHashSet::new));
    assertEquals(siteOffsets, captured,
        "the capture holds exactly the three real site offsets (loadClass, "
            + "getMethod, invoke) — no initializer-internal dead entry: " + captured);
  }

  // E4 (#78): the flag-off twin of E1 — no javac*Abstention* key on any
  // fact of the transitive fixture.
  @Test
  void transitiveCallerAbstentionIsFlagGated() throws IOException {
    System.setProperty(FLAG, "false");
    SemanticCallFacts facts = analyzeDynamic(List.of("""
        package demo;
        public class OptOutSites {
          void call(Class<?> loader) throws Exception {
            var method = loader.getMethod("run");
            method.invoke(this);
          }
          class Nested { }
        }
        """));
    for (SemanticCallFacts.Fact fact : facts.providerFacts()) {
      assertNoAbstentionAttributes(fact, "flag-off transitive re-query");
    }
  }

  // E5 (#78): the blast-radius twin — the transitive abstention AND a
  // ServiceLoader DEFINITE site in one scan: promotion untouched,
  // diagnostics empty, the abstention rides the INVOKE fact.
  @Tag("sootup")
  @Test
  void transitiveAbstentionDoesNotBlockServiceLoaderDefinitePromotion() throws IOException {
    Path source = Files.createDirectories(temp.resolve("blast78/src/main/java"));
    Path classes = Files.createDirectories(temp.resolve("blast78/classes"));
    Path dependencies = Files.createDirectories(temp.resolve("blast78/deps"));
    Path provider = source.resolve("demo/Handler.java");
    Path implementation = source.resolve("demo/HandlerImpl.java");
    Path app = source.resolve("demo/App.java");
    write(provider, "package demo; public interface Handler { void record(); }\n");
    write(implementation,
        "package demo; public class HandlerImpl implements Handler { public void record() {} }\n");
    write(app, """
        package demo;
        import java.util.ServiceLoader;
        class App {
          void call() { ServiceLoader.load(Handler.class).forEach(h -> h.record()); }
          void reflect(Class<?> loader) throws Exception {
            var method = loader.getMethod("record");
            method.invoke(this);
          }
          class Nested { }
        }
        """);
    assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, null, null,
        "--release", "17", "-g", "-d", classes.toString(), provider.toString(),
        implementation.toString(), app.toString()));
    Path unique = dependencies.resolve("unique.jar");
    jar(unique, "demo.HandlerImpl");
    AnalysisContext context = context(source, classes, List.of(unique));
    SemanticCallFacts facts = new JavaAnalysisAdapter().analyze(context);
    List<SemanticCallFacts.Fact> serviceLoaderFacts = facts.providerFacts().stream()
        .filter(item -> item.relationshipType().equals("service_loader"))
        .toList();
    assertFalse(serviceLoaderFacts.isEmpty(),
        "the ServiceLoader site must produce facts: " + facts.providerFacts());
    assertTrue(serviceLoaderFacts.stream()
            .allMatch(item -> item.certainty() == SemanticCallFacts.Certainty.DEFINITE),
        "the transitive abstention must not block DEFINITE promotion: "
            + serviceLoaderFacts);
    assertTrue(facts.diagnostics().isEmpty(),
        "the channel must never enter scan.diagnostics(): " + facts.diagnostics());
    SemanticCallFacts.Fact invoke = facts.providerFacts().stream()
        .filter(item -> item.relationshipType().equals("reflection"))
        .filter(item -> item.caller().startsWith("demo.App#reflect"))
        .filter(item -> item.evidence().stream()
            .anyMatch(evidence -> evidence.symbols().contains("Method.invoke")))
        .findFirst()
        .orElseThrow(() -> new AssertionError(facts.providerFacts().toString()));
    assertEquals("multi_type_file", attribute(invoke, "javacCallerAbstention"),
        "the transitive abstention rides the invoke fact: " + invoke.evidence());
  }

  /** The Method.invoke reflection fact of one caller (E1/E3/E5 pin). */
  private SemanticCallFacts.Fact invokeFact(SemanticCallFacts facts, String callerPrefix) {
    return reflectionFactBySymbol(facts, callerPrefix, "Method.invoke");
  }

  /** The method-lookup reflection fact of one caller (the E1 field twin). */
  private SemanticCallFacts.Fact lookupFact(SemanticCallFacts facts, String callerPrefix) {
    return reflectionFactBySymbol(facts, callerPrefix, "getMethod");
  }

  private static SemanticCallFacts.Fact reflectionFactBySymbol(
      SemanticCallFacts facts, String callerPrefix, String symbol) {
    return facts.providerFacts().stream()
        .filter(item -> item.relationshipType().equals("reflection"))
        .filter(item -> item.caller().startsWith(callerPrefix))
        .filter(item -> item.evidence().stream()
            .anyMatch(evidence -> evidence.symbols().contains(symbol)))
        .findFirst()
        .orElseThrow(() -> new AssertionError(facts.providerFacts().toString()));
  }

  /** dynamicScan over one shared scanner, so capture state is observable. */
  private SemanticCallFacts dynamicScanWith(
      SourceMetadataScanner scanner, AnalysisContext scanContext) {
    return new JavaAnalysisAdapter().analyze(scanContext, new AnalysisGraph(
        List.of(), scanner.dynamicFeatures(), java.util.Set.of(), "SootUp", "3.0.1", 0, 0));
  }

  private SemanticCallFacts.Fact frameworkFact(
      SemanticCallFacts facts, String relationship, String callee) {
    return facts.frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals(relationship))
        .filter(item -> item.callee().equals(callee))
        .findFirst()
        .orElseThrow(() -> new AssertionError(facts.frameworkFacts().toString()));
  }

  private static String attribute(SemanticCallFacts.Fact fact, String key) {
    return fact.evidence().stream()
        .map(evidence -> evidence.attributes().get(key))
        .filter(Objects::nonNull)
        .findFirst()
        .orElse(null);
  }

  private SemanticCallFacts analyze(List<String> sources) throws IOException {
    Path sourceRoot = temp.resolve("abstention/src/main/java");
    write(sourceRoot.resolve("demo/Account.java"),
        "package demo; public class Account {}\n");
    writeSources(sourceRoot, sources);
    return new JavaAnalysisAdapter().analyze(
        context(sourceRoot, temp.resolve("abstention/classes"), List.of()),
        AnalysisGraph.empty());
  }

  /** The N1 cells bind CDI producers, which need the Quarkus arm's
   * CDI-annotation metadata (the JavaAnalysisAdapterTest CDI precedent). */
  private SemanticCallFacts analyzeQuarkus(List<String> sources) throws IOException {
    Path sourceRoot = temp.resolve("abstention-quarkus/src/main/java");
    writeSources(sourceRoot, sources);
    return new JavaAnalysisAdapter().analyze(
        AnalysisContext.builder()
            .id("quarkus-production")
            .framework(AnalysisContext.Framework.QUARKUS)
            .frameworkVersion("3.8.4")
            .fixtureId("fsi-quarkus")
            .javaRelease(17)
            .repositoryRoot(temp)
            .applicationClasses(temp.resolve("abstention-quarkus/classes"))
            .selectedProfile("production")
            .analysisScope(AnalysisContext.Scope.PRODUCTION)
            .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
            .dependencyClasspath(List.of())
            .dependencyClasspathRequired(false)
            .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
                "quarkus-cdi-annotations", "source_annotations",
                AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"))
            .provenance(AnalysisContext.Provenance.forTesting())
            .build(),
        AnalysisGraph.empty());
  }

  /** The dynamic-feature cells need the graph the production path builds. */
  private SemanticCallFacts dynamicScan(AnalysisContext scanContext) {
    return new JavaAnalysisAdapter().analyze(scanContext, new AnalysisGraph(
        List.of(), new SourceMetadataScanner(scanContext).dynamicFeatures(),
        java.util.Set.of(), "SootUp", "3.0.1", 0, 0));
  }

  private SemanticCallFacts analyzeDynamic(List<String> sources) throws IOException {
    Path sourceRoot = temp.resolve("abstention-dynamic/src/main/java");
    write(sourceRoot.resolve("demo/Account.java"),
        "package demo; public class Account {}\n");
    writeSources(sourceRoot, sources);
    AnalysisContext scanContext =
        context(sourceRoot, temp.resolve("abstention-dynamic/classes"), List.of());
    return dynamicScan(scanContext);
  }

  /** Files are named after their declared type: the scanner's reflection
   * extraction anchors on the file/type name, so Source0.java fixtures
   * would silently produce no sites. */
  private static void writeSources(Path sourceRoot, List<String> sources)
      throws IOException {
    for (int index = 0; index < sources.size(); index++) {
      java.util.regex.Matcher type = java.util.regex.Pattern
          .compile("(?:public\\s+)?(?:final\\s+)?(?:abstract\\s+)?"
              + "(?:class|interface|enum|record)\\s+([A-Za-z_$][\\w$]*)")
          .matcher(sources.get(index));
      String name = type.find() ? type.group(1) : "Source" + index;
      write(sourceRoot.resolve("demo/" + name + ".java"), sources.get(index));
    }
  }

  private AnalysisContext context(
      Path source, Path classes, List<Path> dependencies) {
    return AnalysisContext.builder()
        .id("spring-boot-production")
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("fsi-spring-boot")
        .javaRelease(17)
        .repositoryRoot(temp)
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", source, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspath(dependencies)
        .dependencyClasspathRequired(false)
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "spring-bean-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"))
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "spring-aop-advisor-metadata", "runtime_or_build_metadata",
            AnalysisContext.MetadataStatus.OBSERVED, "target/aop.json"))
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "spring-data-repository-contract", "source_interface_metadata",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"))
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
  }

  private static void jar(Path file, String provider) throws IOException {
    try (ZipOutputStream output = new ZipOutputStream(Files.newOutputStream(file))) {
      output.putNextEntry(new ZipEntry("META-INF/services/demo.Handler"));
      output.write((provider + "\n").getBytes(StandardCharsets.UTF_8));
      output.closeEntry();
    }
  }

  private static void write(Path file, String contents) throws IOException {
    Files.createDirectories(file.getParent());
    Files.writeString(file, contents);
  }
}
