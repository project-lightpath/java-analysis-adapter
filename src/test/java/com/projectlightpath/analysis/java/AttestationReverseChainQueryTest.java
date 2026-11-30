package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.io.TempDir;

/**
 * Attestation-manifest to start-node join (issue #83, signed public-symbol attestation RFE): the join
 * ladder (S-cells), walk semantics (W-cells), and boundary cells (B-cells)
 * from PLAN-83, over hand-built facts and source-scan fixtures.
 */
@ResourceLock("javac-adapter-analysis")
class AttestationReverseChainQueryTest {  @TempDir Path temp;

  private static final String DESC_SAVE = "(Ljava/lang/Object;)Ljava/lang/Object;";

  // ------------------------------------------------------------------
  // Helpers
  // ------------------------------------------------------------------

  private AnalysisContext context() {
    return AnalysisContext.builder()
        .id("attestation-join-test")
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("fsi-spring-boot")
        .javaRelease(17)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", temp.resolve("src/main/java"),
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
  }

  private SemanticCallFacts facts(
      List<SemanticCallFacts.Fact> providers,
      List<SemanticCallFacts.Fact> frameworks) {
    return new SemanticCallFacts(context(), providers, frameworks, List.of());
  }

  /** Provider call fact; null signature arguments omit the evidence attribute. */
  private SemanticCallFacts.Fact provider(
      String id,
      String caller,
      String callee,
      String relationshipType,
      SemanticCallFacts.Certainty certainty,
      String calleeSignature,
      String callerSignature) {
    Map<String, String> attributes = new LinkedHashMap<>();
    if (calleeSignature != null) {
      attributes.put("calleeSignature", calleeSignature);
    }
    if (callerSignature != null) {
      attributes.put("callerSignature", callerSignature);
    }
    return SemanticCallFacts.Fact.provider(
        id,
        context(),
        caller,
        callee,
        relationshipType,
        certainty,
        List.of(new SemanticCallFacts.Evidence(
            "sootup_call",
            "src/main/java/demo/Probe.java",
            List.of(),
            1,
            attributes)),
        null);
  }

  /** Framework fact with free-form evidence attributes. */
  private SemanticCallFacts.Fact framework(
      String id,
      String caller,
      String callee,
      String relationshipType,
      SemanticCallFacts.Certainty certainty,
      Map<String, String> attributes) {
    return SemanticCallFacts.Fact.framework(
        id,
        context(),
        new SemanticCallFacts.Fact.FrameworkInput(
            caller,
            callee,
            relationshipType,
            certainty,
            "test-rule",
            List.of(new SemanticCallFacts.Evidence(
                "test_evidence",
                "src/main/java/demo/Probe.java",
                List.of(),
                1,
                attributes)),
            null));
  }

  private AttestationReverseChain query(
      SemanticCallFacts facts,
      String className,
      String method,
      String descriptor) {
    return AttestationReverseChainQuery.query(
        facts, new AttestationSymbol(className, method, descriptor));
  }

  private static AttestationReverseChain.Chain singleChain(
      AttestationReverseChain result) {
    assertEquals(1, result.chains().size(), result.toString());
    return result.chains().get(0);
  }

  // ------------------------------------------------------------------
  // S-cells: start-edge resolution
  // ------------------------------------------------------------------

  /** S2: every name-match is descriptor-contradicted and nothing else matches. */
  @Test
  void descriptorContradictedWithNoOtherMatchIsNoMatch() {
    SemanticCallFacts facts = facts(
        List.of(provider("p1", "demo.Caller#m", "demo.X#save", "invokes",
            SemanticCallFacts.Certainty.DEFINITE, "(I)V", null)),
        List.of());

    AttestationReverseChain result = query(facts, "demo.X", "save", DESC_SAVE);
    assertEquals(AttestationReverseChain.MappingStatus.NO_MATCH, result.mappingStatus());
    assertTrue(result.detail().contains("(I)V"), result.detail());
    assertTrue(result.chains().isEmpty());
    assertTrue(result.unterminated().isEmpty());
  }

  /** S2b: a contradicting edge rides along visibly when another edge admits. */
  @Test
  void contradictionWithAdmittedEdgeStaysMatchedAndListsContradiction() {
    SemanticCallFacts facts = facts(
        List.of(
            provider("p1", "demo.Caller#m", "demo.X#save", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(I)V", null),
            provider("p2", "demo.Other#m", "demo.X#save", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, DESC_SAVE, "()V")),
        List.of());

    AttestationReverseChain result = query(facts, "demo.X", "save", DESC_SAVE);
    assertEquals(AttestationReverseChain.MappingStatus.MATCHED, result.mappingStatus());
    assertTrue(result.detail().contains("(I)V"), result.detail());
    assertEquals(1, result.unterminated().size(), result.toString());
    assertTrue(result.unterminated().stream()
        .flatMap(branch -> branch.edges().stream())
        .anyMatch(edge -> edge.factId().equals("p2")));
  }

  /** S3: no name-match at all. */
  @Test
  void noNameMatchIsNoMatch() {
    SemanticCallFacts facts = facts(List.of(), List.of());

    AttestationReverseChain result = query(facts, "demo.X", "save", DESC_SAVE);
    assertEquals(AttestationReverseChain.MappingStatus.NO_MATCH, result.mappingStatus());
    assertTrue(result.detail().contains("demo.X#save"), result.detail());
    assertTrue(result.chains().isEmpty());
    assertTrue(result.unterminated().isEmpty());
  }

  /** S4: descriptor-absent attestation with one identity joins unconfirmed. */
  @Test
  void absentDescriptorWithUniqueIdentityJoinsUnconfirmed() {
    SemanticCallFacts facts = facts(
        List.of(provider("p1", "demo.Caller#m", "demo.X#save", "invokes",
            SemanticCallFacts.Certainty.DEFINITE, "(I)V", null)),
        List.of());

    AttestationReverseChain result = query(facts, "demo.X", "save", null);
    assertEquals(AttestationReverseChain.MappingStatus.MATCHED, result.mappingStatus());
    AttestationReverseChain.Edge start = result.unterminated().get(0).edges().get(0);
    assertEquals(AttestationReverseChain.DescriptorStatus.UNCONFIRMED,
        start.descriptorStatus());
  }

  /** S5: descriptor-absent attestation with two identities abstains. */
  @Test
  void absentDescriptorWithTwoIdentitiesIsAmbiguous() {
    SemanticCallFacts facts = facts(
        List.of(
            provider("p1", "demo.A#m", "demo.X#save", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(I)V", null),
            provider("p2", "demo.B#m", "demo.X#save", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(J)V", null)),
        List.of());

    AttestationReverseChain result = query(facts, "demo.X", "save", null);
    assertEquals(AttestationReverseChain.MappingStatus.AMBIGUOUS, result.mappingStatus());
    assertTrue(result.detail().contains("(I)V") && result.detail().contains("(J)V"),
        result.detail());
    assertTrue(result.chains().isEmpty());
    assertTrue(result.unterminated().isEmpty());
  }

  /** S5b: ambiguous dominates matched — an unconfirmed candidate cannot rescue it. */
  @Test
  void ambiguousDominatesMatched() {
    SemanticCallFacts facts = facts(
        List.of(
            provider("p1", "demo.A#m", "demo.X#save", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(I)V", null),
            provider("p2", "demo.B#m", "demo.X#save", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(J)V", null)),
        List.of(framework("f1", "demo.X#save", "demo.X#save",
            "delegated_implementation", SemanticCallFacts.Certainty.DEFINITE, Map.of())));

    AttestationReverseChain result = query(facts, "demo.X", "save", null);
    assertEquals(AttestationReverseChain.MappingStatus.AMBIGUOUS, result.mappingStatus());
  }

  /** S6: abstained name-matches are not start edges and are listed. */
  @Test
  void abstainedNameMatchIsExcludedAndListed() {
    SemanticCallFacts facts = facts(
        List.of(provider("p1", "demo.A#m", "demo.X#save", "invokes",
            SemanticCallFacts.Certainty.UNRESOLVED, "(I)V", null)),
        List.of());

    AttestationReverseChain result = query(facts, "demo.X", "save", "(I)V");
    assertEquals(AttestationReverseChain.MappingStatus.NO_MATCH, result.mappingStatus());
    assertTrue(result.detail().contains("p1"), result.detail());
    assertTrue(result.detail().contains("abstained"), result.detail());
  }

  /** S6b: an abstained name-match rides along when an admitted edge exists. */
  @Test
  void abstainedNameMatchWithAdmittedEdgeStaysMatchedAndListed() {
    SemanticCallFacts facts = facts(
        List.of(
            provider("p1", "demo.A#m", "demo.X#save", "invokes",
                SemanticCallFacts.Certainty.UNRESOLVED, "(I)V", null),
            provider("p2", "demo.B#m", "demo.X#save", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(I)V", null)),
        List.of());

    AttestationReverseChain result = query(facts, "demo.X", "save", "(I)V");
    assertEquals(AttestationReverseChain.MappingStatus.MATCHED, result.mappingStatus());
    assertTrue(result.detail().contains("p1"), result.detail());
  }

  /** S8: targetDescriptor-carrying framework start edges confirm or contradict. */
  @Test
  void targetDescriptorFrameworkStartConfirmsAndContradicts() {
    SemanticCallFacts confirmed = facts(
        List.of(),
        List.of(framework("f1", "demo.A#m", "demo.X#save", "generated_implementation",
            SemanticCallFacts.Certainty.POSSIBLE, Map.of("targetDescriptor", DESC_SAVE))));
    AttestationReverseChain result = query(confirmed, "demo.X", "save", DESC_SAVE);
    assertEquals(AttestationReverseChain.MappingStatus.MATCHED, result.mappingStatus());
    assertEquals(AttestationReverseChain.DescriptorStatus.CONFIRMED,
        result.unterminated().get(0).edges().get(0).descriptorStatus());

    SemanticCallFacts contradicted = facts(
        List.of(),
        List.of(framework("f1", "demo.A#m", "demo.X#save", "generated_implementation",
            SemanticCallFacts.Certainty.POSSIBLE, Map.of("targetDescriptor", "(I)V"))));
    AttestationReverseChain other = query(contradicted, "demo.X", "save", DESC_SAVE);
    assertEquals(AttestationReverseChain.MappingStatus.NO_MATCH, other.mappingStatus());
    assertTrue(other.detail().contains("(I)V"), other.detail());
  }

  /** S9: signature-absent provider evidence is a defensive unconfirmed start. */
  @Test
  void signatureAbsentProviderEvidenceJoinsUnconfirmed() {
    SemanticCallFacts facts = facts(
        List.of(provider("p1", "demo.A#m", "demo.X#save", "invokes",
            SemanticCallFacts.Certainty.DEFINITE, null, null)),
        List.of());

    AttestationReverseChain result = query(facts, "demo.X", "save", DESC_SAVE);
    assertEquals(AttestationReverseChain.MappingStatus.MATCHED, result.mappingStatus());
    assertEquals(AttestationReverseChain.DescriptorStatus.UNCONFIRMED,
        result.unterminated().get(0).edges().get(0).descriptorStatus());
  }

  /** S10: input validation — blanks and '#' rejected, blank descriptor absent. */
  @Test
  void symbolValidationRejectsBlankAndHash() {
    assertThrows(IllegalArgumentException.class,
        () -> new AttestationSymbol("", "save", null));
    assertThrows(IllegalArgumentException.class,
        () -> new AttestationSymbol("demo.X", " ", null));
    assertThrows(IllegalArgumentException.class,
        () -> new AttestationSymbol("demo#X", "save", null));
    assertThrows(IllegalArgumentException.class,
        () -> new AttestationSymbol("demo.X", "sa#ve", null));
    assertFalse(new AttestationSymbol("demo.X", "save", "").hasDescriptor());
    assertFalse(new AttestationSymbol("demo.X", "save", null).hasDescriptor());
    assertTrue(new AttestationSymbol("demo.X", "save", "(I)V").hasDescriptor());
  }

  /** S11: excluded-by-policy families produce no start edge and are listed. */
  @Test
  void excludedFamiliesAreListedNotJoined() {
    SemanticCallFacts facts = facts(
        List.of(provider("p1", "demo.A#m", "demo.X#save", "reflection",
            SemanticCallFacts.Certainty.DEFINITE, DESC_SAVE, null)),
        List.of());

    AttestationReverseChain result = query(facts, "demo.X", "save", DESC_SAVE);
    assertEquals(AttestationReverseChain.MappingStatus.NO_MATCH, result.mappingStatus());
    assertTrue(result.detail().contains("p1") && result.detail().contains("reflection"),
        result.detail());
  }

  /** S11b: an excluded name-match rides along when an admitted edge exists. */
  @Test
  void excludedNameMatchWithAdmittedEdgeStaysMatchedAndListed() {
    SemanticCallFacts facts = facts(
        List.of(
            provider("p1", "demo.A#m", "demo.X#save", "reflection",
                SemanticCallFacts.Certainty.DEFINITE, DESC_SAVE, null),
            provider("p2", "demo.B#m", "demo.X#save", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, DESC_SAVE, null)),
        List.of());

    AttestationReverseChain result = query(facts, "demo.X", "save", DESC_SAVE);
    assertEquals(AttestationReverseChain.MappingStatus.MATCHED, result.mappingStatus());
    assertTrue(result.detail().contains("p1"), result.detail());
  }

  /** S12: zero-hop entrypoint attestation with a descriptor. */
  @Test
  void zeroHopEntrypointAttestationMatchesWithRootOnlyChain() {
    SemanticCallFacts facts = facts(
        List.of(),
        List.of(framework("route1", "external HTTP GET /accounts", "demo.Handler#create",
            "framework_entrypoint", SemanticCallFacts.Certainty.POSSIBLE, Map.of())));

    AttestationReverseChain result = query(facts, "demo.Handler", "create", "(Ljava/lang/String;)Ljava/lang/String;");
    assertEquals(AttestationReverseChain.MappingStatus.MATCHED, result.mappingStatus());
    AttestationReverseChain.Chain chain = singleChain(result);
    assertTrue(chain.edges().isEmpty());
    assertTrue(chain.allEdgesDefinite());
    assertFalse(chain.definite());
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, chain.root().certainty());
    assertEquals(AttestationReverseChain.DescriptorStatus.UNCONFIRMED,
        chain.root().descriptorStatus());
    assertEquals("external HTTP GET /accounts", chain.root().caller());
  }

  /** S12b: zero-hop composes with sibling in-edges — nothing short-circuited. */
  @Test
  void zeroHopEntrypointComposesWithSiblingInEdges() {
    SemanticCallFacts facts = facts(
        List.of(provider("p1", "demo.Caller#m", "demo.Handler#create", "invokes",
            SemanticCallFacts.Certainty.DEFINITE, "(Ljava/lang/String;)Ljava/lang/String;", null)),
        List.of(framework("route1", "external HTTP GET /accounts", "demo.Handler#create",
            "framework_entrypoint", SemanticCallFacts.Certainty.POSSIBLE, Map.of())));

    AttestationReverseChain result = query(facts, "demo.Handler", "create",
        "(Ljava/lang/String;)Ljava/lang/String;");
    assertEquals(1, result.chains().size(), result.toString());
    assertTrue(result.chains().get(0).edges().isEmpty());
    assertEquals(1, result.unterminated().size(), result.toString());
    assertEquals("p1", result.unterminated().get(0).edges().get(0).factId());
  }

  /** S12c: zero-hop without a descriptor — the vacuous confirmed root. */
  @Test
  void zeroHopWithoutDescriptorHasConfirmedRoot() {
    SemanticCallFacts facts = facts(
        List.of(),
        List.of(framework("route1", "external HTTP GET /accounts", "demo.Handler#create",
            "framework_entrypoint", SemanticCallFacts.Certainty.POSSIBLE, Map.of())));

    AttestationReverseChain result = query(facts, "demo.Handler", "create", null);
    assertEquals(AttestationReverseChain.MappingStatus.MATCHED, result.mappingStatus());
    assertEquals(AttestationReverseChain.DescriptorStatus.CONFIRMED,
        singleChain(result).root().descriptorStatus());
  }

  /** S12d: zero-hop on a lifecycle_callback callee. */
  @Test
  void zeroHopLifecycleCallbackMatches() {
    SemanticCallFacts facts = facts(
        List.of(),
        List.of(framework("life1", "Spring Boot application lifecycle", "demo.Runner#run",
            "lifecycle_callback", SemanticCallFacts.Certainty.POSSIBLE, Map.of())));

    AttestationReverseChain result = query(facts, "demo.Runner", "run", "([Ljava/lang/String;)V");
    assertEquals(AttestationReverseChain.MappingStatus.MATCHED, result.mappingStatus());
    AttestationReverseChain.Chain chain = singleChain(result);
    assertTrue(chain.edges().isEmpty());
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, chain.root().certainty());
    assertEquals("Spring Boot application lifecycle", chain.root().caller());
    assertEquals(AttestationReverseChain.DescriptorStatus.UNCONFIRMED,
        chain.root().descriptorStatus());
  }

  /** S13: hand-built definite chain — allEdgesDefinite and definite both true. */
  @Test
  void handBuiltDefiniteChainIsDefinite() {
    SemanticCallFacts facts = facts(
        List.of(provider("p1", "demo.H#m", "demo.Target#save", "invokes",
            SemanticCallFacts.Certainty.DEFINITE, DESC_SAVE, "(V)V")),
        List.of(framework("root1", "external HTTP GET /accounts", "demo.H#m",
            "framework_entrypoint", SemanticCallFacts.Certainty.DEFINITE, Map.of())));

    AttestationReverseChain result = query(facts, "demo.Target", "save", DESC_SAVE);
    AttestationReverseChain.Chain chain = singleChain(result);
    assertEquals(1, chain.edges().size());
    assertTrue(chain.allEdgesDefinite());
    assertTrue(chain.definite());
    assertEquals(SemanticCallFacts.Certainty.DEFINITE, chain.root().certainty());
  }

  /** S14: walked root with an arrived descriptor and no attestation descriptor. */
  @Test
  void walkedRootWithArrivedDescriptorIsUnconfirmed() {
    SemanticCallFacts facts = facts(
        List.of(provider("p1", "demo.H#m", "demo.X#save", "invokes",
            SemanticCallFacts.Certainty.DEFINITE, "(I)V", "(V)V")),
        List.of(framework("root1", "external HTTP GET /accounts", "demo.H#m",
            "framework_entrypoint", SemanticCallFacts.Certainty.POSSIBLE, Map.of())));

    AttestationReverseChain result = query(facts, "demo.X", "save", null);
    AttestationReverseChain.Chain chain = singleChain(result);
    assertEquals(1, chain.edges().size());
    assertEquals(AttestationReverseChain.DescriptorStatus.UNCONFIRMED,
        chain.root().descriptorStatus());
  }

  /** S15: hand-built root confirmed by matching targetDescriptor evidence. */
  @Test
  void rootConfirmedByMatchingSignatureEvidence() {
    SemanticCallFacts facts = facts(
        List.of(provider("p1", "demo.H#m", "demo.X#save", "invokes",
            SemanticCallFacts.Certainty.DEFINITE, DESC_SAVE, "(V)V")),
        List.of(framework("root1", "external HTTP GET /accounts", "demo.H#m",
            "framework_entrypoint", SemanticCallFacts.Certainty.POSSIBLE,
            Map.of("targetDescriptor", "(V)V"))));

    AttestationReverseChain result = query(facts, "demo.X", "save", null);
    assertEquals(AttestationReverseChain.DescriptorStatus.CONFIRMED,
        singleChain(result).root().descriptorStatus());
  }

  /** S15b: root signature mismatch — unconfirmed, termination not withdrawn. */
  @Test
  void rootSignatureMismatchStaysUnconfirmedAndTerminates() {
    SemanticCallFacts facts = facts(
        List.of(provider("p1", "demo.H#m", "demo.X#save", "invokes",
            SemanticCallFacts.Certainty.DEFINITE, DESC_SAVE, "(V)V")),
        List.of(framework("root1", "external HTTP GET /accounts", "demo.H#m",
            "framework_entrypoint", SemanticCallFacts.Certainty.POSSIBLE,
            Map.of("targetDescriptor", "(ZZ)V"))));

    AttestationReverseChain result = query(facts, "demo.X", "save", null);
    AttestationReverseChain.Chain chain = singleChain(result);
    assertEquals(AttestationReverseChain.DescriptorStatus.UNCONFIRMED,
        chain.root().descriptorStatus());
    assertEquals("root1", chain.root().factId());
  }

  // ------------------------------------------------------------------
  // W-cells: walk semantics
  // ------------------------------------------------------------------

  /** W1: a known node descriptor filters out the overload edge. */
  @Test
  void hopDescriptorFilteringSkipsOverloadEdges() {
    SemanticCallFacts facts = facts(
        List.of(
            provider("s1", "demo.M#mid", "demo.X#save", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, DESC_SAVE, "(I)V"),
            provider("e1", "demo.R1#m", "demo.M#mid", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(I)V", null),
            provider("e2", "demo.R2#m", "demo.M#mid", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(J)V", null)),
        List.of(framework("root1", "external HTTP GET /accounts", "demo.R1#m",
            "framework_entrypoint", SemanticCallFacts.Certainty.POSSIBLE, Map.of())));

    AttestationReverseChain result = query(facts, "demo.X", "save", DESC_SAVE);
    assertEquals(1, result.chains().size(), result.toString());
    assertEquals(0, result.unterminated().size(), result.toString());
    assertTrue(result.chains().stream()
        .flatMap(chain -> chain.edges().stream())
        .noneMatch(edge -> edge.caller().equals("demo.R2#m")),
        result.toString());
    assertEquals(2, result.chains().get(0).edges().size());
  }

  /** W2: unknown node descriptor with two distinct signatures abstains the hop. */
  @Test
  void hopUniquenessGateAbstainsOnTwoSignatures() {
    SemanticCallFacts facts = facts(
        List.of(
            provider("e1", "demo.R1#m", "demo.M#mid", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(I)V", null),
            provider("e2", "demo.R2#m", "demo.M#mid", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(J)V", null)),
        List.of(
            framework("s1", "demo.M#mid", "demo.X#save", "delegated_implementation",
                SemanticCallFacts.Certainty.DEFINITE, Map.of()),
            framework("e3", "demo.R3#m", "demo.M#mid", "generated_implementation",
                SemanticCallFacts.Certainty.POSSIBLE,
                Map.of("targetDescriptor", "(ZZ)V"))));

    AttestationReverseChain result = query(facts, "demo.X", "save", DESC_SAVE);
    assertTrue(result.chains().isEmpty(), result.toString());
    assertEquals(1, result.unterminated().size(), result.toString());
    assertEquals("ambiguous_hop", result.unterminated().get(0).reason());
    assertTrue(result.unterminated().get(0).detail().contains("(I)V")
        && result.unterminated().get(0).detail().contains("(J)V"),
        result.unterminated().get(0).detail());
    // A targetDescriptor-only in-edge is signature-less at hops: it must
    // not appear in the hop's signature listing (the W11 doctrine).
    assertFalse(result.unterminated().get(0).detail().contains("(ZZ)V"),
        result.unterminated().get(0).detail());
    // Signature-less candidates at the ambiguous node are listed by fact
    // id (CodeRabbit withdrawal note): no fact-set inspection required.
    assertTrue(result.unterminated().get(0).detail().contains("e3"),
        result.unterminated().get(0).detail());
  }

  /** W2 (pass arm): unknown node descriptor with one signature follows every edge. */
  @Test
  void hopUniquenessGateFollowsFanInOnOneSignature() {
    SemanticCallFacts facts = facts(
        List.of(
            provider("e1", "demo.R1#m", "demo.M#mid", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(I)V", null),
            provider("e2", "demo.R2#m", "demo.M#mid", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(I)V", null)),
        List.of(framework("s1", "demo.M#mid", "demo.X#save", "delegated_implementation",
            SemanticCallFacts.Certainty.DEFINITE, Map.of())));

    AttestationReverseChain result = query(facts, "demo.X", "save", DESC_SAVE);
    assertEquals(2, result.unterminated().size(), result.toString());
    assertTrue(result.unterminated().stream().allMatch(
        branch -> branch.reason().equals("no_entrypoint_reached")));
  }

  /** W4: the signature-less generated branch dead-ends visibly. */
  @Test
  void signatureLessGeneratedBranchIsVisibleUnterminated() {
    SemanticCallFacts facts = facts(
        List.of(),
        List.of(framework("g1", "spring-data-proxy:demo.X", "demo.X#save",
            "generated_implementation", SemanticCallFacts.Certainty.POSSIBLE, Map.of())));

    AttestationReverseChain result = query(facts, "demo.X", "save", DESC_SAVE);
    assertEquals(AttestationReverseChain.MappingStatus.MATCHED, result.mappingStatus());
    assertTrue(result.chains().isEmpty());
    assertEquals(1, result.unterminated().size(), result.toString());
    assertEquals("no_entrypoint_reached", result.unterminated().get(0).reason());
    assertEquals("spring-data-proxy:demo.X",
        result.unterminated().get(0).edges().get(0).caller());
  }

  /** W5: a cycle stops the branch and is reported. */
  @Test
  void cycleStopsTheBranchAndIsReported() {
    SemanticCallFacts facts = facts(
        List.of(
            provider("s1", "demo.A#m", "demo.X#save", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, DESC_SAVE, "(I)V"),
            provider("e1", "demo.B#m", "demo.A#m", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(I)V", "(J)V"),
            provider("e2", "demo.A#m", "demo.B#m", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(J)V", "(I)V")),
        List.of());

    AttestationReverseChain result = query(facts, "demo.X", "save", DESC_SAVE);
    assertTrue(result.chains().isEmpty(), result.toString());
    assertEquals(1, result.unterminated().size(), result.toString());
    assertEquals("cycle", result.unterminated().get(0).reason());
  }

  /** W6: definite edges to a possible root are not a definite chain. */
  @Test
  void definiteEdgesToPossibleRootAreNotDefinite() {
    SemanticCallFacts facts = facts(
        List.of(provider("p1", "demo.H#m", "demo.X#save", "invokes",
            SemanticCallFacts.Certainty.DEFINITE, DESC_SAVE, "(V)V")),
        List.of(framework("root1", "external HTTP GET /accounts", "demo.H#m",
            "framework_entrypoint", SemanticCallFacts.Certainty.POSSIBLE, Map.of())));

    AttestationReverseChain result = query(facts, "demo.X", "save", DESC_SAVE);
    AttestationReverseChain.Chain chain = singleChain(result);
    assertTrue(chain.allEdgesDefinite());
    assertFalse(chain.definite());

    SemanticCallFacts possibleEdge = facts(
        List.of(provider("p1", "demo.H#m", "demo.X#save", "invokes",
            SemanticCallFacts.Certainty.POSSIBLE, DESC_SAVE, "(V)V")),
        List.of(framework("root1", "external HTTP GET /accounts", "demo.H#m",
            "framework_entrypoint", SemanticCallFacts.Certainty.POSSIBLE, Map.of())));
    AttestationReverseChain.Chain other = singleChain(
        query(possibleEdge, "demo.X", "save", DESC_SAVE));
    assertFalse(other.allEdgesDefinite());
    assertFalse(other.definite());
  }

  /** W7: signature-trust isolation — the same triple answers identically. */
  @Test
  void sameTripleAnswersIdentically() {
    SemanticCallFacts facts = facts(
        List.of(provider("p1", "demo.H#m", "demo.X#save", "invokes",
            SemanticCallFacts.Certainty.DEFINITE, DESC_SAVE, "(V)V")),
        List.of(framework("root1", "external HTTP GET /accounts", "demo.H#m",
            "framework_entrypoint", SemanticCallFacts.Certainty.POSSIBLE, Map.of())));

    AttestationReverseChain first = query(facts, "demo.X", "save", DESC_SAVE);
    AttestationReverseChain second = query(facts, "demo.X", "save", DESC_SAVE);
    assertEquals(first, second);
  }

  /** W8: the JSON document is byte-deterministic. */
  @Test
  void jsonDocumentIsDeterministic() throws IOException {
    SemanticCallFacts facts = facts(
        List.of(
            provider("p1", "demo.H#m", "demo.X#save", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, DESC_SAVE, "(V)V"),
            provider("p2", "demo.Other#m", "demo.X#save", "invokes",
                SemanticCallFacts.Certainty.POSSIBLE, DESC_SAVE, null)),
        List.of(framework("root1", "external HTTP GET /accounts", "demo.H#m",
            "framework_entrypoint", SemanticCallFacts.Certainty.POSSIBLE, Map.of())));

    AttestationReverseChain result = query(facts, "demo.X", "save", DESC_SAVE);
    Path first = temp.resolve("first.json");
    Path second = temp.resolve("second.json");
    AttestationReverseChainJsonWriter.write(result, first);
    AttestationReverseChainJsonWriter.write(result, second);
    assertEquals(Files.readString(first), Files.readString(second));
    String json = Files.readString(first);
    assertTrue(json.contains("mappingStatus"), json);
    assertNotNull(AttestationReverseChainJsonWriter.toJson(result));
  }

  /** W10: an abstained root is recorded at the node, independently of followability. */
  @Test
  void abstainedRootIsRecordedIndependentlyOfFollowability() {
    // Dead-end node: the abstained root is the branch's terminal outcome.
    SemanticCallFacts deadEnd = facts(
        List.of(provider("p1", "demo.H#m", "demo.X#save", "invokes",
            SemanticCallFacts.Certainty.DEFINITE, DESC_SAVE, "(V)V")),
        List.of(framework("root1", "external HTTP GET /accounts", "demo.H#m",
            "framework_entrypoint", SemanticCallFacts.Certainty.UNRESOLVED, Map.of())));

    AttestationReverseChain result = query(deadEnd, "demo.X", "save", DESC_SAVE);
    assertTrue(result.chains().isEmpty(), result.toString());
    assertEquals(1, result.unterminated().size(), result.toString());
    assertEquals("abstained_root", result.unterminated().get(0).reason());
    assertTrue(result.unterminated().get(0).detail().contains("root1"),
        result.unterminated().get(0).detail());

    // Node WITH a followable application in-edge: the abstained root is
    // still recorded (CodeRabbit round 1) — it is never silently dropped.
    SemanticCallFacts withSibling = facts(
        List.of(
            provider("p1", "demo.H#m", "demo.X#save", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, DESC_SAVE, "(V)V"),
            provider("e1", "demo.R#top", "demo.H#m", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(V)V", null)),
        List.of(framework("root1", "external HTTP GET /accounts", "demo.H#m",
            "framework_entrypoint", SemanticCallFacts.Certainty.UNRESOLVED, Map.of())));

    AttestationReverseChain sibling = query(withSibling, "demo.X", "save", DESC_SAVE);
    assertTrue(sibling.chains().isEmpty(), sibling.toString());
    assertTrue(sibling.unterminated().stream()
            .anyMatch(branch -> branch.reason().equals("abstained_root")
                && branch.detail().contains("root1")),
        sibling.unterminated().toString());
    assertTrue(sibling.unterminated().stream()
            .anyMatch(branch -> branch.reason().equals("no_entrypoint_reached")
                && !branch.edges().isEmpty()
                && branch.edges().get(branch.edges().size() - 1).caller().equals("demo.R#top")),
        sibling.unterminated().toString());
  }

  // ------------------------------------------------------------------
  // B-cells: boundary discipline
  // ------------------------------------------------------------------

  /** B1: nested '$' spellings are not reconciled across families. */
  @Test
  void nestedOwnerSpellingsAreNotReconciled() {
    SemanticCallFacts facts = facts(
        List.of(provider("p1", "demo.Caller#m", "demo.Outer$Inner#go", "invokes",
            SemanticCallFacts.Certainty.DEFINITE, "()V", null)),
        List.of(framework("route1", "external HTTP GET /accounts", "demo.Outer#go",
            "framework_entrypoint", SemanticCallFacts.Certainty.POSSIBLE, Map.of())));

    AttestationReverseChain nested = query(facts, "demo.Outer$Inner", "go", "()V");
    assertEquals(AttestationReverseChain.MappingStatus.MATCHED, nested.mappingStatus());
    assertTrue(nested.chains().isEmpty());
    assertEquals(1, nested.unterminated().size());

    AttestationReverseChain outer = query(facts, "demo.Outer", "go", null);
    assertEquals(AttestationReverseChain.MappingStatus.MATCHED, outer.mappingStatus());
    assertEquals(1, outer.chains().size());
    assertTrue(outer.chains().get(0).edges().isEmpty());
  }

  /** B2/B3: descriptors are exact string identities — empty and array/primitive forms. */
  @Test
  void descriptorStringsAreExactIdentities() {
    SemanticCallFacts empty = facts(
        List.of(provider("p1", "demo.Caller#m", "demo.X#tick", "invokes",
            SemanticCallFacts.Certainty.DEFINITE, "()V", null)),
        List.of());
    assertEquals(AttestationReverseChain.DescriptorStatus.CONFIRMED,
        query(empty, "demo.X", "tick", "()V").unterminated().get(0).edges().get(0)
            .descriptorStatus());

    SemanticCallFacts arrays = facts(
        List.of(provider("p1", "demo.Caller#m", "demo.X#wide", "invokes",
            SemanticCallFacts.Certainty.DEFINITE, "([Ljava/lang/String;IJ)V", null)),
        List.of());
    assertEquals(AttestationReverseChain.DescriptorStatus.CONFIRMED,
        query(arrays, "demo.X", "wide", "([Ljava/lang/String;IJ)V")
            .unterminated().get(0).edges().get(0).descriptorStatus());
  }

  /** B4: '<init>' and lambda$ callers are ordinary walkable nodes (callback family). */
  @Test
  void initAndLambdaCallersAreOrdinaryNodes() {
    SemanticCallFacts facts = facts(
        List.of(
            provider("l1", "demo.Bridge#lambda$audit$0", "demo.X#save", "callback",
                SemanticCallFacts.Certainty.POSSIBLE, DESC_SAVE, "()V"),
            provider("i1", "demo.Bridge#<init>", "demo.Bridge#lambda$audit$0", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "()V", "()V")),
        List.of());

    AttestationReverseChain result = query(facts, "demo.X", "save", DESC_SAVE);
    assertEquals(1, result.unterminated().size(), result.toString());
    List<AttestationReverseChain.Edge> edges = result.unterminated().get(0).edges();
    assertEquals("callback", edges.get(0).relationshipType());
    assertEquals("demo.Bridge#lambda$audit$0", edges.get(0).caller());
    assertEquals("demo.Bridge#<init>", edges.get(1).caller());
  }

  /** B5: single-character components and exact displayName boundaries. */
  @Test
  void singleCharacterComponentsRoundTrip() {
    AttestationSymbol symbol = new AttestationSymbol("a", "b", null);
    assertEquals("a#b", symbol.displayName());
    SemanticCallFacts facts = facts(
        List.of(provider("p1", "c#d", "a#b", "invokes",
            SemanticCallFacts.Certainty.DEFINITE, null, null)),
        List.of());
    assertEquals(AttestationReverseChain.MappingStatus.MATCHED,
        query(facts, "a", "b", null).mappingStatus());
  }

  // ------------------------------------------------------------------
  // E-cells: entrypoint dedup (issue #100, ADR-0057 conformance)
  // ------------------------------------------------------------------

  /**
   * E1: two chains to one root, 3 vs 4 edges — the shortest is the
   * representative; the full chain set stays.
   */
  @Test
  void shortestChainPerEntrypointIsTheRepresentative() {
    SemanticCallFacts facts = facts(
        List.of(
            provider("s1", "demo.M#mid", "demo.X#save", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, DESC_SAVE, "(I)V"),
            provider("eA", "demo.A#a", "demo.M#mid", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(I)V", "(J)V"),
            provider("eB", "demo.B#b", "demo.M#mid", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(I)V", "(L)V"),
            provider("eC", "demo.C#c", "demo.A#a", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(J)V", "(K)V"),
            provider("eBr", "demo.R#r", "demo.B#b", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(L)V", null),
            provider("eCr", "demo.R#r", "demo.C#c", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(K)V", null)),
        List.of(framework("root1", "external HTTP POST /t", "demo.R#r",
            "framework_entrypoint", SemanticCallFacts.Certainty.POSSIBLE, Map.of())));

    AttestationReverseChain result = query(facts, "demo.X", "save", DESC_SAVE);
    assertEquals(2, result.chains().size(), result.toString());
    assertEquals(1, result.entrypoints().size(), result.toString());
    AttestationReverseChain.Chain representative = result.entrypoints().get(0);
    assertEquals(3, representative.edges().size(), representative.toString());
    assertEquals("eBr", representative.edges().get(representative.edges().size() - 1).factId());
    assertEquals("root1", representative.root().factId());
  }

  /**
   * E1b: precedence — shortest beats certainty: a 3-edge chain with a
   * possible edge wins over a 4-edge all-definite chain to the same
   * root (the ADR says shortest path; certainty is passthrough, not a
   * selection dimension ahead of length).
   */
  @Test
  void shortestPossibleChainBeatsLongerDefiniteChain() {
    SemanticCallFacts facts = facts(
        List.of(
            provider("s1", "demo.M#mid", "demo.X#save", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, DESC_SAVE, "(I)V"),
            provider("eA", "demo.A#a", "demo.M#mid", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(I)V", "(J)V"),
            provider("eB", "demo.B#b", "demo.M#mid", "invokes",
                SemanticCallFacts.Certainty.POSSIBLE, "(I)V", "(L)V"),
            provider("eC", "demo.C#c", "demo.A#a", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(J)V", "(K)V"),
            provider("eBr", "demo.R#r", "demo.B#b", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(L)V", null),
            provider("eCr", "demo.R#r", "demo.C#c", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(K)V", null)),
        List.of(framework("root1", "external HTTP POST /t", "demo.R#r",
            "framework_entrypoint", SemanticCallFacts.Certainty.POSSIBLE, Map.of())));

    AttestationReverseChain result = query(facts, "demo.X", "save", DESC_SAVE);
    assertEquals(2, result.chains().size(), result.toString());
    assertEquals(1, result.entrypoints().size(), result.toString());
    AttestationReverseChain.Chain representative = result.entrypoints().get(0);
    assertEquals(3, representative.edges().size(), representative.toString());
    // The 3-edge chain contains the possible eB edge — carried verbatim.
    assertFalse(representative.allEdgesDefinite(), representative.toString());
    assertTrue(representative.edges().stream()
        .anyMatch(edge -> edge.factId().equals("eB")),
        representative.toString());
  }

  /**
   * E2: tie at equal edge count — the all-definite chain is preferred.
   * The possible chain ("eA...") sorts FIRST in the emission order, so
   * this cell also detects deletion of the tie-break (a tie-break-less
   * first-wins selector would keep the possible chain).
   */
  @Test
  void equalLengthTiePrefersAllEdgesDefinite() {
    SemanticCallFacts facts = facts(
        List.of(
            provider("s1", "demo.M#mid", "demo.X#save", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, DESC_SAVE, "(I)V"),
            provider("eA", "demo.A#a", "demo.M#mid", "invokes",
                SemanticCallFacts.Certainty.POSSIBLE, "(I)V", "(J)V"),
            provider("eB", "demo.B#b", "demo.M#mid", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(I)V", "(L)V"),
            provider("eAr", "demo.R#r", "demo.A#a", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(J)V", null),
            provider("eBr", "demo.R#r", "demo.B#b", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(L)V", null)),
        List.of(framework("root1", "external HTTP POST /t", "demo.R#r",
            "framework_entrypoint", SemanticCallFacts.Certainty.POSSIBLE, Map.of())));

    AttestationReverseChain result = query(facts, "demo.X", "save", DESC_SAVE);
    assertEquals(2, result.chains().size(), result.toString());
    assertEquals(1, result.entrypoints().size(), result.toString());
    AttestationReverseChain.Chain representative = result.entrypoints().get(0);
    assertTrue(representative.allEdgesDefinite(), representative.toString());
    assertTrue(representative.edges().stream()
        .anyMatch(edge -> edge.factId().equals("eB")),
        representative.toString());
    assertTrue(representative.edges().stream()
        .noneMatch(edge -> edge.factId().equals("eA")),
        representative.toString());
  }

  /**
   * E3: tie with every chain containing a possible edge — the first in
   * the deterministic chains() order wins, verbatim (never upgraded).
   * #103: the comparator keys the edge-TUPLE order, so the "s1" chain
   * ("s1\0e1" < "s10\0e1") is first — the bare-concatenation order that
   * put "s10" first compared across factId boundaries. On this fixture
   * sorted order equals construction order; the sorted-vs-construction
   * distinction is pinned by E12.
   */
  @Test
  void fullTieKeepsEmissionOrderVerbatim() {
    SemanticCallFacts facts = facts(
        List.of(
            provider("s1", "demo.M#mid", "demo.X#save", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, DESC_SAVE, "(I)V"),
            provider("s10", "demo.M#mid", "demo.X#save", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, DESC_SAVE, "(I)V"),
            provider("e1", "demo.R#r", "demo.M#mid", "invokes",
                SemanticCallFacts.Certainty.POSSIBLE, "(I)V", null)),
        List.of(framework("root1", "external HTTP POST /t", "demo.R#r",
            "framework_entrypoint", SemanticCallFacts.Certainty.POSSIBLE, Map.of())));

    AttestationReverseChain result = query(facts, "demo.X", "save", DESC_SAVE);
    assertEquals(2, result.chains().size(), result.toString());
    assertEquals(2, result.chains().stream()
        .filter(chain -> !chain.allEdgesDefinite()).count(), result.toString());
    assertEquals(1, result.entrypoints().size(), result.toString());
    // The tuple order puts the "s1" chain first ("s1\0e1" < "s10\0e1").
    assertEquals(result.chains().get(0), result.entrypoints().get(0));
    assertEquals("s1", result.entrypoints().get(0).edges().get(0).factId());
    assertFalse(result.entrypoints().get(0).allEdgesDefinite());
  }

  /**
   * E4: distinct roots keep one representative each, ordered by root
   * factId; zero-hop chains are the shortest possible and never
   * collapse against each other.
   */
  @Test
  void distinctRootsKeepOneRepresentativeEachOrderedByFactId() {
    SemanticCallFacts facts = facts(
        List.of(
            provider("s1", "demo.M#mid", "demo.X#save", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, DESC_SAVE, "(I)V"),
            provider("e1", "demo.R#r3", "demo.M#mid", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(I)V", null)),
        List.of(
            framework("route1", "external HTTP GET /a", "demo.X#save",
                "framework_entrypoint", SemanticCallFacts.Certainty.POSSIBLE, Map.of()),
            framework("route2", "external HTTP GET /b", "demo.X#save",
                "framework_entrypoint", SemanticCallFacts.Certainty.POSSIBLE, Map.of()),
            framework("route3", "external HTTP GET /c", "demo.R#r3",
                "framework_entrypoint", SemanticCallFacts.Certainty.POSSIBLE, Map.of())));

    AttestationReverseChain result = query(facts, "demo.X", "save", DESC_SAVE);
    assertEquals(3, result.chains().size(), result.toString());
    assertEquals(3, result.entrypoints().size(), result.toString());
    assertEquals("route1", result.entrypoints().get(0).root().factId());
    assertEquals(0, result.entrypoints().get(0).edges().size());
    assertEquals("route2", result.entrypoints().get(1).root().factId());
    assertEquals(0, result.entrypoints().get(1).edges().size());
    assertEquals("route3", result.entrypoints().get(2).root().factId());
    assertEquals(2, result.entrypoints().get(2).edges().size());
  }

  /**
   * E5: distinct root facts sharing one caller string stay two
   * representatives (keyed by root factId, not caller); the zero-hop
   * representative is present with zero edges.
   */
  @Test
  void distinctRootFactsSharingACallerStaySeparate() {
    SemanticCallFacts facts = facts(
        List.of(
            provider("s1", "demo.M#mid", "demo.X#save", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, DESC_SAVE, "(I)V"),
            provider("e1", "demo.R#r", "demo.M#mid", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(I)V", null)),
        List.of(
            framework("routeA", "external HTTP POST /t", "demo.X#save",
                "framework_entrypoint", SemanticCallFacts.Certainty.POSSIBLE, Map.of()),
            framework("routeB", "external HTTP POST /t", "demo.R#r",
                "framework_entrypoint", SemanticCallFacts.Certainty.POSSIBLE, Map.of())));

    AttestationReverseChain result = query(facts, "demo.X", "save", DESC_SAVE);
    assertEquals(2, result.chains().size(), result.toString());
    assertEquals(2, result.entrypoints().size(), result.toString());
    assertEquals(0, result.entrypoints().get(0).edges().size());
    assertEquals("routeA", result.entrypoints().get(0).root().factId());
    assertEquals(2, result.entrypoints().get(1).edges().size());
    assertEquals("routeB", result.entrypoints().get(1).root().factId());
  }

  /**
   * E6: two WALKED chains terminating at distinct root facts that share
   * one caller string stay two representatives (factId keying on walked
   * chains too, not only zero-hop ones).
   */
  @Test
  void walkedRootFactsSharingACallerStaySeparate() {
    SemanticCallFacts facts = facts(
        List.of(
            provider("s1", "demo.M#mid", "demo.X#save", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, DESC_SAVE, "(I)V"),
            provider("e1", "demo.R#r1", "demo.M#mid", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(I)V", null),
            provider("e2", "demo.R#r2", "demo.M#mid", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(I)V", null)),
        List.of(
            framework("factA", "external HTTP POST /t", "demo.R#r1",
                "framework_entrypoint", SemanticCallFacts.Certainty.POSSIBLE, Map.of()),
            framework("factB", "external HTTP POST /t", "demo.R#r2",
                "framework_entrypoint", SemanticCallFacts.Certainty.POSSIBLE, Map.of())));

    AttestationReverseChain result = query(facts, "demo.X", "save", DESC_SAVE);
    assertEquals(2, result.chains().size(), result.toString());
    assertEquals(2, result.entrypoints().size(), result.toString());
    assertEquals("factA", result.entrypoints().get(0).root().factId());
    assertEquals("factB", result.entrypoints().get(1).root().factId());
    assertEquals(2, result.entrypoints().get(0).edges().size());
    assertEquals(2, result.entrypoints().get(1).edges().size());
  }

  /**
   * E11 (#103): the comparator keys the edge-TUPLE order, not the bare
   * concatenation. Edge sets ["a","!q"] and ["a#z","c2"] concatenate to
   * "a!q"/"a#zc2" (deciding at '!' 0x21 < '#' 0x23 — the same winner as
   * the tuple order only by accident); the tuple order decides at the
   * first id ("a" < "a#z"). A '-' separator would decide at
   * '-' 0x2D > '#' 0x23 and misorder — the receipt-(b) mutation.
   */
  @Test
  void comparatorKeysEdgeTuplesNotBareConcatenation() {
    SemanticCallFacts facts = facts(
        List.of(
            provider("a", "demo.A#a", "demo.X#save", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, DESC_SAVE, "(I)V"),
            provider("a#z", "demo.B#b", "demo.X#save", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, DESC_SAVE, "(J)V"),
            provider("!q", "demo.R#r", "demo.A#a", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(I)V", null),
            provider("c2", "demo.R#r", "demo.B#b", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(J)V", null)),
        List.of(framework("root1", "external HTTP POST /t", "demo.R#r",
            "framework_entrypoint", SemanticCallFacts.Certainty.POSSIBLE, Map.of())));

    AttestationReverseChain result = query(facts, "demo.X", "save", DESC_SAVE);
    assertEquals(2, result.chains().size(), result.toString());
    assertEquals(1, result.entrypoints().size(), result.toString());
    assertEquals("a", result.chains().get(0).edges().get(0).factId(),
        result.toString());
    assertEquals("a", result.entrypoints().get(0).edges().get(0).factId(),
        result.toString());
    assertEquals("!q",
        result.entrypoints().get(0).edges().get(1).factId(),
        result.toString());
  }

  /**
   * E12 (#103): the chains() SORT, not the walk construction order, is
   * the contract. follow() walks the descriptor-matching hop "z" before
   * the signature-less hop "a" regardless of factId, so construction
   * emits [s1,z] first — the sorted tuple order ("s1\0a" < "s1\0z")
   * must win. Both hops DEFINITE (signature-less is a descriptor
   * qualification, not a certainty): a full selection tie.
   */
  @Test
  void sortedTupleOrderBeatsConstructionOrder() {
    SemanticCallFacts facts = facts(
        List.of(
            provider("s1", "demo.M#mid", "demo.X#save", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, DESC_SAVE, "(I)V"),
            provider("z", "demo.R#r", "demo.M#mid", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(I)V", null),
            provider("a", "demo.R#r", "demo.M#mid", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, null, null)),
        List.of(framework("root1", "external HTTP POST /t", "demo.R#r",
            "framework_entrypoint", SemanticCallFacts.Certainty.POSSIBLE, Map.of())));

    AttestationReverseChain result = query(facts, "demo.X", "save", DESC_SAVE);
    assertEquals(2, result.chains().size(), result.toString());
    assertEquals(1, result.entrypoints().size(), result.toString());
    assertEquals("a", result.chains().get(0).edges().get(1).factId(),
        result.toString());
    // The construction order (follow() walks the descriptor-matching
    // "z" before the signature-less "a") is the SECOND chain — the
    // sorted tuple order must win over it.
    assertEquals("z", result.chains().get(1).edges().get(1).factId(),
        result.toString());
    assertEquals("a", result.entrypoints().get(0).edges().get(1).factId(),
        result.toString());
  }

  /**
   * E13 (#103, CodeRabbit round 1): a TRUE concatenation alias — both
   * chains concatenate to "s1abX" (["s1","a","bX"] and ["s1","ab","X"]),
   * so the bare-concat comparator ties and falls to stable construction
   * order, which here is the WRONG order: follow() walks the
   * descriptor-matching "ab" before the signature-less "a", so
   * construction emits ["s1","ab","X"] first. The separator-joined tuple
   * order decides at the second id ("a" < "ab") and must win.
   */
  @Test
  void trueConcatenationAliasResolvesToTupleOrder() {
    SemanticCallFacts facts = facts(
        List.of(
            provider("s1", "demo.M#mid", "demo.X#save", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, DESC_SAVE, "(I)V"),
            provider("ab", "demo.N2#n", "demo.M#mid", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(I)V", "(J)V"),
            provider("a", "demo.N1#n", "demo.M#mid", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, null, null),
            provider("X", "demo.R#r", "demo.N2#n", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(J)V", null),
            provider("bX", "demo.R#r", "demo.N1#n", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, null, null)),
        List.of(framework("root1", "external HTTP POST /t", "demo.R#r",
            "framework_entrypoint", SemanticCallFacts.Certainty.POSSIBLE, Map.of())));

    AttestationReverseChain result = query(facts, "demo.X", "save", DESC_SAVE);
    assertEquals(2, result.chains().size(), result.toString());
    assertEquals(1, result.entrypoints().size(), result.toString());
    // Tuple order: ["s1","a","bX"] first ("a" < "ab" at the second id).
    assertEquals("a", result.chains().get(0).edges().get(1).factId(),
        result.toString());
    assertEquals("bX", result.chains().get(0).edges().get(2).factId(),
        result.toString());
    // Construction order (follow() walks the descriptor-matching "ab"
    // before the signature-less "a") is the SECOND chain — under the
    // bare-concat comparator both keys are "s1abX" and this order won.
    assertEquals("ab", result.chains().get(1).edges().get(1).factId(),
        result.toString());
    assertEquals("a", result.entrypoints().get(0).edges().get(1).factId(),
        result.toString());
  }

  /** E7: unterminated branches are diagnostics — never deduped, never dropped. */
  @Test
  void unterminatedBranchesDoNotAffectEntrypoints() {
    SemanticCallFacts facts = facts(
        List.of(
            provider("s1", "demo.M#mid", "demo.X#save", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, DESC_SAVE, "(I)V"),
            provider("e1", "demo.R#r", "demo.M#mid", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(I)V", null),
            provider("eZ", "demo.Z#z", "demo.M#mid", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(I)V", null)),
        List.of(framework("root1", "external HTTP POST /t", "demo.R#r",
            "framework_entrypoint", SemanticCallFacts.Certainty.POSSIBLE, Map.of())));

    AttestationReverseChain result = query(facts, "demo.X", "save", DESC_SAVE);
    assertEquals(1, result.chains().size(), result.toString());
    assertEquals(1, result.unterminated().size(), result.toString());
    assertEquals("no_entrypoint_reached", result.unterminated().get(0).reason());
    assertEquals("demo.Z#z",
        result.unterminated().get(0).edges()
            .get(result.unterminated().get(0).edges().size() - 1).caller());
    assertEquals(1, result.entrypoints().size(), result.toString());
    assertEquals("root1", result.entrypoints().get(0).root().factId());
  }

  /** E8: abstention answers carry no entrypoints. */
  @Test
  void noMatchAndAmbiguousCarryNoEntrypoints() {
    AttestationReverseChain noMatch = query(
        facts(List.of(), List.of()), "demo.X", "save", DESC_SAVE);
    assertEquals(AttestationReverseChain.MappingStatus.NO_MATCH, noMatch.mappingStatus());
    assertTrue(noMatch.entrypoints().isEmpty(), noMatch.toString());

    SemanticCallFacts ambiguousFacts = facts(
        List.of(
            provider("p1", "demo.A#m", "demo.X#save", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(I)V", null),
            provider("p2", "demo.B#m", "demo.X#save", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(J)V", null)),
        List.of());
    AttestationReverseChain ambiguous = query(ambiguousFacts, "demo.X", "save", null);
    assertEquals(AttestationReverseChain.MappingStatus.AMBIGUOUS, ambiguous.mappingStatus());
    assertTrue(ambiguous.entrypoints().isEmpty(), ambiguous.toString());
  }

  /** E10: MATCHED with unterminated-only outcome — the selector's empty-input boundary. */
  @Test
  void matchedWithNoChainsCarriesNoEntrypoints() {
    SemanticCallFacts facts = facts(
        List.of(),
        List.of(framework("g1", "spring-data-proxy:demo.X", "demo.X#save",
            "generated_implementation", SemanticCallFacts.Certainty.POSSIBLE, Map.of())));

    AttestationReverseChain result = query(facts, "demo.X", "save", DESC_SAVE);
    assertEquals(AttestationReverseChain.MappingStatus.MATCHED, result.mappingStatus());
    assertTrue(result.chains().isEmpty(), result.toString());
    assertEquals(1, result.unterminated().size(), result.toString());
    assertTrue(result.entrypoints().isEmpty(), result.toString());
  }

  /**
   * E9: the JSON document carries the deduped view additively —
   * `entrypoints` after `chains`, the same chain serialization, one
   * entry per root.
   */
  @Test
  void jsonCarriesEntrypointsAdditively() throws IOException {
    SemanticCallFacts facts = facts(
        List.of(
            provider("s1", "demo.M#mid", "demo.X#save", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, DESC_SAVE, "(I)V"),
            provider("eA", "demo.A#a", "demo.M#mid", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(I)V", "(J)V"),
            provider("eB", "demo.B#b", "demo.M#mid", "invokes",
                SemanticCallFacts.Certainty.POSSIBLE, "(I)V", "(L)V"),
            provider("eAr", "demo.R#r", "demo.A#a", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(J)V", null),
            provider("eBr", "demo.R#r", "demo.B#b", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(L)V", null)),
        List.of(framework("root1", "external HTTP POST /t", "demo.R#r",
            "framework_entrypoint", SemanticCallFacts.Certainty.POSSIBLE, Map.of())));

    AttestationReverseChain result = query(facts, "demo.X", "save", DESC_SAVE);
    String json = AttestationReverseChainJsonWriter.toJson(result);
    Map<String, Object> document =
        new com.fasterxml.jackson.databind.ObjectMapper().readValue(json, Map.class);
    List<String> keys = new ArrayList<>(document.keySet());
    assertTrue(keys.indexOf("chains") < keys.indexOf("entrypoints"), keys.toString());
    assertTrue(keys.indexOf("entrypoints") < keys.indexOf("unterminated"), keys.toString());
    @SuppressWarnings("unchecked")
    List<Map<String, Object>> entrypoints = (List<Map<String, Object>>) document.get("entrypoints");
    assertEquals(1, entrypoints.size());
    @SuppressWarnings("unchecked")
    List<Map<String, Object>> chains = (List<Map<String, Object>>) document.get("chains");
    assertEquals(2, chains.size());
    assertEquals(chains.stream()
        .filter(chain -> Boolean.TRUE.equals(chain.get("allEdgesDefinite")))
        .findFirst().orElseThrow(),
        entrypoints.get(0));
  }

  // ------------------------------------------------------------------
  // Scan-based cells (source fixtures)
  // ------------------------------------------------------------------

  /** W3: real entrypoint roots terminate the walk (route, listener, main). */
  @Test
  void realEntrypointRootsTerminateTheWalk() throws IOException {
    Path root = temp.resolve("roots/src/main/java");
    write(root, "demo/App.java", """
        package demo;
        import org.springframework.web.bind.annotation.GetMapping;
        import org.springframework.web.bind.annotation.RestController;
        @RestController
        public class App {
          @GetMapping("/accounts") public String create() { return "ok"; }
          public static void main(String[] args) { }
        }
        """);
    write(root, "demo/Listen.java", """
        package demo;
        import org.springframework.stereotype.Component;
        import org.springframework.kafka.annotation.KafkaListener;
        @Component
        public class Listen {
          @KafkaListener(topics = "t") public void onMessage(String body) { }
        }
        """);

    SemanticCallFacts facts = analyze(root, List.of(
        metadata("spring-web-annotations"),
        metadata("spring-bean-annotations"),
        metadata("spring-listener-annotations")));

    assertEquals(AttestationReverseChain.MappingStatus.MATCHED,
        query(facts, "demo.App", "create", null).mappingStatus());
    AttestationReverseChain route = query(facts, "demo.App", "create", null);
    assertEquals(1, route.chains().size(), route.toString());
    assertEquals("external HTTP GET /accounts", route.chains().get(0).root().caller());

    AttestationReverseChain main = query(facts, "demo.App", "main", null);
    assertEquals(1, main.chains().size(), main.toString());
    assertEquals("external JVM launcher", main.chains().get(0).root().caller());

    AttestationReverseChain listener = query(facts, "demo.Listen", "onMessage", null);
    assertEquals(1, listener.chains().size(), listener.toString());
    assertEquals("external Kafka listener", listener.chains().get(0).root().caller());
  }

  /** W3b: lifecycle roots terminate; the UNRESOLVED variant abstains visibly. */
  @Test
  void lifecycleRootTerminatesAndUnresolvedVariantAbstains() throws IOException {
    Path root = temp.resolve("lifecycle/src/main/java");
    write(root, "demo/Runner.java", """
        package demo;
        import org.springframework.boot.CommandLineRunner;
        import org.springframework.stereotype.Component;
        @Component
        public class Runner implements CommandLineRunner {
          public void run(String... args) { }
        }
        """);

    SemanticCallFacts observed = analyze(root, List.of(metadata("spring-bean-annotations")));
    AttestationReverseChain result = query(observed, "demo.Runner", "run", null);
    assertEquals(AttestationReverseChain.MappingStatus.MATCHED, result.mappingStatus());
    AttestationReverseChain.Chain chain = singleChain(result);
    assertTrue(chain.edges().isEmpty());
    assertEquals("Spring Boot application lifecycle", chain.root().caller());
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, chain.root().certainty());

    SemanticCallFacts unobserved = analyze(root, List.of());
    AttestationReverseChain abstained = query(unobserved, "demo.Runner", "run", null);
    assertEquals(AttestationReverseChain.MappingStatus.NO_MATCH, abstained.mappingStatus());
    assertTrue(abstained.detail().contains("abstained"), abstained.detail());
  }

  /** W9: termination ends ONE branch — the root chain AND sibling branches. */
  @Test
  void terminationEndsOneBranchAndSiblingsContinue() {
    SemanticCallFacts facts = facts(
        List.of(
            provider("p1", "demo.M#mid", "demo.X#save", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, DESC_SAVE, "(I)V"),
            provider("e1", "demo.R#top", "demo.M#mid", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(I)V", null)),
        List.of(framework("root1", "external HTTP GET /accounts", "demo.M#mid",
            "framework_entrypoint", SemanticCallFacts.Certainty.POSSIBLE, Map.of())));

    AttestationReverseChain result = query(facts, "demo.X", "save", DESC_SAVE);
    assertEquals(1, result.chains().size(), result.toString());
    assertEquals(1, result.chains().get(0).edges().size());
    assertEquals(1, result.unterminated().size(), result.toString());
    assertEquals("e1", result.unterminated().get(0).edges().get(1).factId());
    assertEquals("demo.R#top", result.unterminated().get(0).edges().get(1).caller());
  }

  /** W11: a targetDescriptor-only hop in-edge is signature-less at hops. */
  @Test
  void targetDescriptorOnlyHopEdgeIsFollowedUnqualified() {
    SemanticCallFacts facts = facts(
        List.of(provider("p1", "demo.M#mid", "demo.X#save", "invokes",
            SemanticCallFacts.Certainty.DEFINITE, DESC_SAVE, "(I)V")),
        List.of(framework("e1", "demo.R#odd", "demo.M#mid", "generated_implementation",
            SemanticCallFacts.Certainty.POSSIBLE, Map.of("targetDescriptor", "(ZZ)V"))));

    AttestationReverseChain result = query(facts, "demo.X", "save", DESC_SAVE);
    assertEquals(1, result.unterminated().size(), result.toString());
    AttestationReverseChain.Edge edge = result.unterminated().get(0).edges().get(1);
    assertEquals("e1", edge.factId());
    assertEquals("demo.R#odd", edge.caller());
    assertEquals(AttestationReverseChain.DescriptorStatus.UNCONFIRMED,
        edge.descriptorStatus());
    // A targetDescriptor-only fact carries no calleeSignature evidence;
    // the edge's calleeSignature field must stay null (W11 doctrine).
    assertEquals(null, edge.calleeSignature());
  }

  /** S16: root confirmation must match every in-play descriptor, not one. */
  @Test
  void rootConfirmationRequiresEveryInPlayDescriptorToMatch() {
    SemanticCallFacts facts = facts(
        List.of(provider("p1", "demo.H#m", "demo.X#save", "invokes",
            SemanticCallFacts.Certainty.DEFINITE, "(V)V", "(J)V")),
        List.of(framework("root1", "external HTTP GET /accounts", "demo.H#m",
            "framework_entrypoint", SemanticCallFacts.Certainty.POSSIBLE,
            Map.of("targetDescriptor", "(V)V"))));

    AttestationReverseChain result = query(facts, "demo.X", "save", "(V)V");
    AttestationReverseChain.Chain chain = singleChain(result);
    assertEquals(AttestationReverseChain.DescriptorStatus.UNCONFIRMED,
        chain.root().descriptorStatus());
  }

  // ------------------------------------------------------------------
  // Scan helpers
  // ------------------------------------------------------------------

  private AnalysisContext.FrameworkMetadata metadata(String id) {
    return new AnalysisContext.FrameworkMetadata(
        id, "source_annotations", AnalysisContext.MetadataStatus.OBSERVED, "src/main/java");
  }

  private SemanticCallFacts analyze(Path sourceRoot, List<AnalysisContext.FrameworkMetadata> metadata) {
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id("attestation-join-scan")
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("fsi-spring-boot")
        .javaRelease(17)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting());
    for (AnalysisContext.FrameworkMetadata item : metadata) {
      builder.frameworkMetadata(item);
    }
    return new JavaAnalysisAdapter().analyze(builder.build(), AnalysisGraph.empty());
  }

  private static void write(Path root, String relative, String content) throws IOException {
    Path target = root.resolve(relative);
    Files.createDirectories(target.getParent());
    Files.writeString(target, content);
  }
}
