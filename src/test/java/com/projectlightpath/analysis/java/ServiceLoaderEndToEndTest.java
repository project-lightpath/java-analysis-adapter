package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * End-to-end ServiceLoader facts for the javac-backed production seam.
 *
 * <p>The lane asserts the externally visible service_loader facts, so a
 * regression in site discovery, source correlation, or descriptor promotion
 * fails here before it reaches callers. SootUp scene lane: bounded heap and
 * reduced parallelism in its own surefire execution. Fixture machinery is
 * shared with the generalized scenario runner via {@link E2eFixtureSupport}.
 */
@Tag("sootup")
class ServiceLoaderEndToEndTest {
  private static final String EXPECTED_PROVIDER = "demo.DefaultProvider#record";

  @TempDir Path temp;

  @Test
  void emitsTheProviderCallbackForAValidWildcardImport() throws IOException {
    assertServiceFacts("valid-wildcard", Set.of(EXPECTED_PROVIDER));
  }

  @Test
  void resolvesTheOwnerOfAStaticOnDemandImport() throws IOException {
    assertServiceFacts("static-import-owner", Set.of(EXPECTED_PROVIDER));
  }

  @Test
  void defaultResolverModeUsesJavac() throws IOException {
    assertServiceFacts("static-import-owner", Set.of(EXPECTED_PROVIDER));
  }

  @Test
  void doesNotAttributeASamePackageLookalike() throws IOException {
    SemanticCallFacts facts = analyze("shadowed-same-package");
    assertTrue(facts.providerFacts().stream().anyMatch(fact ->
        fact.relationshipType().equals("invokes")
            && fact.caller().equals("demo.App#audit")
            && fact.callee().equals("demo.ServiceLoader#load")), facts.providerFacts().toString());
    assertServiceFacts(facts, Set.of());
  }

  private void assertServiceFacts(String fixture, Set<String> expectedCallees) throws IOException {
    assertServiceFacts(analyze(fixture), expectedCallees);
  }

  private void assertServiceFacts(SemanticCallFacts facts, Set<String> expectedCallees) {
    List<SemanticCallFacts.Fact> serviceFacts = facts.providerFacts().stream()
        .filter(fact -> fact.relationshipType().equals("service_loader"))
        .toList();
    Set<String> callees = serviceFacts.stream()
        .map(SemanticCallFacts.Fact::callee)
        .collect(Collectors.toSet());
    assertEquals(expectedCallees, callees, serviceFacts.toString());
    assertTrue(serviceFacts.stream()
        .allMatch(fact -> fact.certainty() == SemanticCallFacts.Certainty.DEFINITE),
        serviceFacts.toString());
    assertTrue(serviceFacts.stream()
        .allMatch(fact -> fact.status() == SemanticCallFacts.Status.EMITTED),
        serviceFacts.toString());
    assertTrue(serviceFacts.stream().allMatch(fact -> fact.evidence().stream()
        .anyMatch(item -> item.kind().equals("service_loader_descriptor"))), serviceFacts.toString());
    assertTrue(serviceFacts.stream().allMatch(fact -> fact.evidence().stream()
        .anyMatch(item -> item.kind().equals("service_loader_resolution")
            && "demo.Provider".equals(item.attributes().get("serviceType"))
            && "demo.DefaultProvider".equals(item.attributes().get("providerCandidates"))
            && "true".equals(item.attributes().get("callSiteBound")))), serviceFacts.toString());
  }

  private SemanticCallFacts analyze(String fixture) throws IOException {
    Path fixtureRoot = temp.resolve(fixture);
    E2eFixtureSupport.copyFixture("service-loader", fixture, fixtureRoot);
    Path sourceRoot = fixtureRoot.resolve("src/main/java");
    Path classes = fixtureRoot.resolve("target/classes");
    E2eFixtureSupport.compileFixture(sourceRoot, classes);
    return new JavaAnalysisAdapter().analyze(
        E2eFixtureSupport.serviceLoaderContext(fixture, fixtureRoot, classes));
  }
}
