package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.ResourceLock;

/**
 * The chain-level certainty composition (issue #102): the C-cells from
 * PLAN-102 — the pin rule (unique DI wiring + guaranteed delegation),
 * the two grades, every degradation the issue binds, and the boundary
 * cells of the join grammar — over hand-built facts shaped like the
 * Lightwell demo output.
 */
@ResourceLock("javac-adapter-analysis")
class AttestationReverseChainCompositionTest {
  @TempDir Path temp;

  private static final String DESC_SAVE = "(Ljava/lang/Object;)Ljava/lang/Object;";
  private static final String SIMPLE =
      "org.springframework.data.jpa.repository.support.SimpleJpaRepository#save";
  private static final String REPO = "com.demo.AccountRepository";
  private static final String SVC = "com.demo.AccountService";
  private static final String CTL = "com.demo.AccountController";

  // ------------------------------------------------------------------
  // Helpers (grammar mirrors AttestationReverseChainQueryTest)
  // ------------------------------------------------------------------

  private AnalysisContext context() {
    return AnalysisContext.builder()
        .id("attestation-composition-test")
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

  private SemanticCallFacts.Fact provider(
      String id,
      String caller,
      String callee,
      String relationshipType,
      SemanticCallFacts.Certainty certainty,
      String calleeSignature,
      String callerSignature) {
    return provider(id, caller, callee, relationshipType, certainty,
        calleeSignature, callerSignature, Map.of());
  }

  private SemanticCallFacts.Fact provider(
      String id,
      String caller,
      String callee,
      String relationshipType,
      SemanticCallFacts.Certainty certainty,
      String calleeSignature,
      String callerSignature,
      Map<String, String> attributes) {
    java.util.LinkedHashMap<String, String> merged =
        new java.util.LinkedHashMap<>(attributes);
    if (calleeSignature != null) {
      merged.put("calleeSignature", calleeSignature);
    }
    if (callerSignature != null) {
      merged.put("callerSignature", callerSignature);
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
            merged)),
        null);
  }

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

  /** A dependency_injection fact with demo-shaped two-part evidence. */
  private SemanticCallFacts.Fact di(
      String id,
      String caller,
      String parameter,
      String candidateType,
      String candidateCount,
      SemanticCallFacts.Certainty certainty,
      String producer) {
    return SemanticCallFacts.Fact.framework(
        id,
        context(),
        new SemanticCallFacts.Fact.FrameworkInput(
            caller,
            REPO + "#<init>",
            "dependency_injection",
            certainty,
            "spring-unique-component-bean",
            List.of(
                new SemanticCallFacts.Evidence(
                    "constructor_injection",
                    "src/main/java/demo/AccountService.java",
                    List.of(),
                    1,
                    Map.of(
                        "parameter", parameter,
                        "injectionKind", "constructor",
                        "parameterIndex", "0",
                        "qualifiers", "")),
                new SemanticCallFacts.Evidence(
                    "bean_candidate",
                    "src/main/java/demo/AccountRepository.java",
                    List.of(),
                    null,
                    Map.of(
                        "candidateCount", candidateCount,
                        "candidateType", candidateType,
                        "producer", producer))),
            null));
  }

  /** The demo-shaped unique possible wiring for the base fixture. */
  private SemanticCallFacts.Fact uniquePossibleWiring(String id, String caller) {
    return di(id, caller, "AccountRepository", REPO, "1",
        SemanticCallFacts.Certainty.POSSIBLE, "false");
  }

  /** The C1 base fixture: definite delegation + unique possible wiring. */
  private SemanticCallFacts baseFacts() {
    return facts(
        List.of(
            provider("p-inv", CTL + "#create", SVC + "#create", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(Ldemo/Account;)V",
                "(Ldemo/Account;)V"),
            provider("p-dec", SVC + "#create", REPO + "#save", "declared_invokes",
                SemanticCallFacts.Certainty.POSSIBLE, DESC_SAVE, "(Ldemo/Account;)V")),
        List.of(
            framework("f-del", REPO + "#save", SIMPLE, "delegated_implementation",
                SemanticCallFacts.Certainty.DEFINITE, Map.of()),
            uniquePossibleWiring("f-di",
                "spring:injection:" + SVC + "#<init>(AccountRepository)"),
            framework("f-root", "external HTTP POST /api/accounts", CTL + "#create",
                "framework_entrypoint", SemanticCallFacts.Certainty.DEFINITE, Map.of())));
  }

  private AttestationReverseChain query(SemanticCallFacts facts) {
    return AttestationReverseChainQuery.query(
        facts,
        new AttestationSymbol(
            "org.springframework.data.jpa.repository.support.SimpleJpaRepository",
            "save",
            DESC_SAVE));
  }

  private static AttestationReverseChain.Chain singleChain(
      AttestationReverseChain result) {
    assertEquals(1, result.chains().size(), result.toString());
    return result.chains().get(0);
  }

  private static AttestationReverseChain.Composition compositionOf(
      AttestationReverseChain result) {
    return singleChain(result).composition();
  }

  private static void assertPinned(
      AttestationReverseChain.Composition composition,
      AttestationReverseChain.Composition.Grade grade,
      String edgeFactId,
      List<String> wiringFactIds,
      List<String> delegationFactIds) {
    assertNotNull(composition, "expected a composition");
    assertEquals(grade, composition.grade());
    assertEquals(1, composition.hops().size());
    AttestationReverseChain.Composition.PinnedHop hop = composition.hops().get(0);
    assertEquals(edgeFactId, hop.edgeFactId());
    assertEquals(wiringFactIds, hop.wiringFactIds());
    assertEquals(delegationFactIds, hop.delegationFactIds());
  }

  // ------------------------------------------------------------------
  // C1: the demo shape composes at the unique-candidate tier
  // ------------------------------------------------------------------

  @Test
  void c1DemoShapeComposesUniqueCandidateWiring() {
    AttestationReverseChain result = query(baseFacts());
    AttestationReverseChain.Chain chain = singleChain(result);
    assertFalse(chain.allEdgesDefinite());
    assertFalse(chain.definite());
    assertEquals(SemanticCallFacts.Certainty.POSSIBLE, chain.edges().get(1).certainty());
    assertPinned(
        chain.composition(),
        AttestationReverseChain.Composition.Grade.UNIQUE_CANDIDATE_WIRING,
        "p-dec",
        List.of("f-di"),
        List.of("f-del"));
  }

  /** C1b: definite wiring upgrades the tier, not the edges. */
  @Test
  void c2DefiniteWiringIsProvenByComposition() {
    SemanticCallFacts facts = facts(
        List.of(
            provider("p-inv", CTL + "#create", SVC + "#create", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(Ldemo/Account;)V",
                "(Ldemo/Account;)V"),
            provider("p-dec", SVC + "#create", REPO + "#save", "declared_invokes",
                SemanticCallFacts.Certainty.POSSIBLE, DESC_SAVE, "(Ldemo/Account;)V")),
        List.of(
            framework("f-del", REPO + "#save", SIMPLE, "delegated_implementation",
                SemanticCallFacts.Certainty.DEFINITE, Map.of()),
            di("f-di", "spring:injection:" + SVC + "#<init>(AccountRepository)",
                "AccountRepository", REPO, "1",
                SemanticCallFacts.Certainty.DEFINITE, "false"),
            framework("f-root", "external HTTP POST /api/accounts", CTL + "#create",
                "framework_entrypoint", SemanticCallFacts.Certainty.DEFINITE, Map.of())));
    AttestationReverseChain.Chain chain = singleChain(query(facts));
    assertFalse(chain.allEdgesDefinite());
    assertPinned(
        chain.composition(),
        AttestationReverseChain.Composition.Grade.PROVEN_BY_COMPOSITION,
        "p-dec",
        List.of("f-di"),
        List.of("f-del"));
  }

  // ------------------------------------------------------------------
  // C3-C8: every bound degradation blocks the composition
  // ------------------------------------------------------------------

  private void assertNoComposition(SemanticCallFacts facts) {
    assertNull(compositionOf(query(facts)), resultOf(facts).toString());
  }

  private AttestationReverseChain resultOf(SemanticCallFacts facts) {
    return query(facts);
  }

  /**
   * A degraded ladder arm replaces the definite delegation: the chain to
   * the degraded backing still walks (controller → service → repo →
   * backing) and must carry no composition — its delegation edge is
   * itself possible.
   */
  private SemanticCallFacts degradedLadderFacts(
      SemanticCallFacts.Certainty certainty, String backing) {
    return facts(
        List.of(
            provider("p-inv", CTL + "#create", SVC + "#create", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(Ldemo/Account;)V",
                "(Ldemo/Account;)V"),
            provider("p-dec", SVC + "#create", REPO + "#save", "declared_invokes",
                SemanticCallFacts.Certainty.POSSIBLE, DESC_SAVE, "(Ldemo/Account;)V")),
        List.of(
            framework("f-del", REPO + "#save", backing, "delegated_implementation",
                certainty, Map.of()),
            uniquePossibleWiring("f-di",
                "spring:injection:" + SVC + "#<init>(AccountRepository)"),
            framework("f-root", "external HTTP POST /api/accounts", CTL + "#create",
                "framework_entrypoint", SemanticCallFacts.Certainty.DEFINITE, Map.of())));
  }

  /** Queries the degraded backing symbol instead of SimpleJpaRepository. */
  private AttestationReverseChain queryBacking(
      SemanticCallFacts facts, String backing) {
    int hash = backing.indexOf('#');
    return AttestationReverseChainQuery.query(
        facts,
        new AttestationSymbol(
            backing.substring(0, hash), backing.substring(hash + 1), DESC_SAVE));
  }

  /** C3: in-scope repositoryBaseClass override downgrades delegation. */
  @Test
  void c3InScopeBaseClassOverrideBlocksComposition() {
    AttestationReverseChain result = queryBacking(
        degradedLadderFacts(
            SemanticCallFacts.Certainty.POSSIBLE, "com.demo.BaseRepo#save"),
        "com.demo.BaseRepo#save");
    assertNull(singleChain(result).composition(), result.toString());
  }

  /** C4: an abstained (out-of-scope/unresolved) sibling arm blocks the pin. */
  @Test
  void c4UnresolvedSiblingDelegationBlocksComposition() {
    SemanticCallFacts facts = facts(
        List.of(
            provider("p-inv", CTL + "#create", SVC + "#create", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(Ldemo/Account;)V",
                "(Ldemo/Account;)V"),
            provider("p-dec", SVC + "#create", REPO + "#save", "declared_invokes",
                SemanticCallFacts.Certainty.POSSIBLE, DESC_SAVE, "(Ldemo/Account;)V")),
        List.of(
            framework("f-del", REPO + "#save", SIMPLE, "delegated_implementation",
                SemanticCallFacts.Certainty.DEFINITE, Map.of()),
            framework("f-del-unresolved", REPO + "#save", "com.external.BaseRepo#save",
                "delegated_implementation", SemanticCallFacts.Certainty.UNRESOLVED,
                Map.of()),
            uniquePossibleWiring("f-di",
                "spring:injection:" + SVC + "#<init>(AccountRepository)"),
            framework("f-root", "external HTTP POST /api/accounts", CTL + "#create",
                "framework_entrypoint", SemanticCallFacts.Certainty.DEFINITE, Map.of())));
    assertNull(compositionOf(query(facts)));
  }

  /** C5: @Query reroute retargets and downgrades. */
  @Test
  void c5QueryRerouteBlocksComposition() {
    String backing = "org.springframework.data.jpa.repository.query"
        + ".AbstractStringBasedJpaQuery#execute";
    AttestationReverseChain result = queryBacking(
        degradedLadderFacts(SemanticCallFacts.Certainty.POSSIBLE, backing), backing);
    assertNull(singleChain(result).composition(), result.toString());
  }

  /** C6: fragment override downgrades. */
  @Test
  void c6FragmentOverrideBlocksComposition() {
    AttestationReverseChain result = queryBacking(
        degradedLadderFacts(
            SemanticCallFacts.Certainty.POSSIBLE, "com.demo.CustomFragmentImpl#refresh"),
        "com.demo.CustomFragmentImpl#refresh");
    assertNull(singleChain(result).composition(), result.toString());
  }

  /** C7: a reactive abstention sibling blocks the pin. */
  @Test
  void c7ReactiveSiblingBlocksComposition() {
    SemanticCallFacts facts = facts(
        List.of(
            provider("p-inv", CTL + "#create", SVC + "#create", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(Ldemo/Account;)V",
                "(Ldemo/Account;)V"),
            provider("p-dec", SVC + "#create", REPO + "#save", "declared_invokes",
                SemanticCallFacts.Certainty.POSSIBLE, DESC_SAVE, "(Ldemo/Account;)V")),
        List.of(
            framework("f-del", REPO + "#save", SIMPLE, "delegated_implementation",
                SemanticCallFacts.Certainty.DEFINITE, Map.of()),
            framework("f-del-reactive", REPO + "#save",
                "spring-data-proxy:" + REPO + "#save", "delegated_implementation",
                SemanticCallFacts.Certainty.UNRESOLVED, Map.of()),
            uniquePossibleWiring("f-di",
                "spring:injection:" + SVC + "#<init>(AccountRepository)"),
            framework("f-root", "external HTTP POST /api/accounts", CTL + "#create",
                "framework_entrypoint", SemanticCallFacts.Certainty.DEFINITE, Map.of())));
    assertNull(compositionOf(query(facts)));
  }

  /** C8: derived query stays possible. */
  @Test
  void c8DerivedQueryBlocksComposition() {
    String backing = "org.springframework.data.jpa.repository.query"
        + ".PartTreeJpaQuery#execute";
    AttestationReverseChain result = queryBacking(
        degradedLadderFacts(SemanticCallFacts.Certainty.POSSIBLE, backing), backing);
    assertNull(singleChain(result).composition(), result.toString());
  }

  // ------------------------------------------------------------------
  // C9-C12: wiring preconditions
  // ------------------------------------------------------------------

  /** C9: ambiguous wiring (two candidates). */
  @Test
  void c9AmbiguousWiringBlocksComposition() {
    SemanticCallFacts facts = facts(
        List.of(
            provider("p-inv", CTL + "#create", SVC + "#create", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(Ldemo/Account;)V",
                "(Ldemo/Account;)V"),
            provider("p-dec", SVC + "#create", REPO + "#save", "declared_invokes",
                SemanticCallFacts.Certainty.POSSIBLE, DESC_SAVE, "(Ldemo/Account;)V")),
        List.of(
            framework("f-del", REPO + "#save", SIMPLE, "delegated_implementation",
                SemanticCallFacts.Certainty.DEFINITE, Map.of()),
            di("f-di", "spring:injection:" + SVC + "#<init>(AccountRepository)",
                "AccountRepository", REPO, "2",
                SemanticCallFacts.Certainty.POSSIBLE, "false"),
            framework("f-root", "external HTTP POST /api/accounts", CTL + "#create",
                "framework_entrypoint", SemanticCallFacts.Certainty.DEFINITE, Map.of())));
    assertNoComposition(facts);
  }

  /** C10: conditional/profile unknown abstains the wiring fact. */
  @Test
  void c10UnresolvedWiringBlocksComposition() {
    SemanticCallFacts facts = facts(
        List.of(
            provider("p-inv", CTL + "#create", SVC + "#create", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(Ldemo/Account;)V",
                "(Ldemo/Account;)V"),
            provider("p-dec", SVC + "#create", REPO + "#save", "declared_invokes",
                SemanticCallFacts.Certainty.POSSIBLE, DESC_SAVE, "(Ldemo/Account;)V")),
        List.of(
            framework("f-del", REPO + "#save", SIMPLE, "delegated_implementation",
                SemanticCallFacts.Certainty.DEFINITE, Map.of()),
            di("f-di", "spring:injection:" + SVC + "#<init>(AccountRepository)",
                "AccountRepository", REPO, "1",
                SemanticCallFacts.Certainty.UNRESOLVED, "false"),
            framework("f-root", "external HTTP POST /api/accounts", CTL + "#create",
                "framework_entrypoint", SemanticCallFacts.Certainty.DEFINITE, Map.of())));
    assertNoComposition(facts);
  }

  /** C11: no wiring fact for the owner/type. */
  @Test
  void c11NoWiringFactBlocksComposition() {
    SemanticCallFacts facts = facts(
        List.of(
            provider("p-inv", CTL + "#create", SVC + "#create", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(Ldemo/Account;)V",
                "(Ldemo/Account;)V"),
            provider("p-dec", SVC + "#create", REPO + "#save", "declared_invokes",
                SemanticCallFacts.Certainty.POSSIBLE, DESC_SAVE, "(Ldemo/Account;)V")),
        List.of(
            framework("f-del", REPO + "#save", SIMPLE, "delegated_implementation",
                SemanticCallFacts.Certainty.DEFINITE, Map.of()),
            framework("f-root", "external HTTP POST /api/accounts", CTL + "#create",
                "framework_entrypoint", SemanticCallFacts.Certainty.DEFINITE, Map.of())));
    assertNoComposition(facts);
  }

  /** C12: unique candidate is an app implementation, not the interface. */
  @Test
  void c12AppImplementationCandidateBlocksComposition() {
    SemanticCallFacts facts = facts(
        List.of(
            provider("p-inv", CTL + "#create", SVC + "#create", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(Ldemo/Account;)V",
                "(Ldemo/Account;)V"),
            provider("p-dec", SVC + "#create", REPO + "#save", "declared_invokes",
                SemanticCallFacts.Certainty.POSSIBLE, DESC_SAVE, "(Ldemo/Account;)V")),
        List.of(
            framework("f-del", REPO + "#save", SIMPLE, "delegated_implementation",
                SemanticCallFacts.Certainty.DEFINITE, Map.of()),
            di("f-di", "spring:injection:" + SVC + "#<init>(AccountRepository)",
                "AccountRepository", "com.demo.AccountRepositoryImpl", "1",
                SemanticCallFacts.Certainty.POSSIBLE, "false"),
            framework("f-root", "external HTTP POST /api/accounts", CTL + "#create",
                "framework_entrypoint", SemanticCallFacts.Certainty.DEFINITE, Map.of())));
    assertNoComposition(facts);
  }

  /** C12b: the join succeeds (FQCN parameter) and the app-implementation candidate blocks. */
  @Test
  void c12bJoinedAppImplementationCandidateBlocksComposition() {
    SemanticCallFacts facts = facts(
        List.of(
            provider("p-inv", CTL + "#create", SVC + "#create", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(Ldemo/Account;)V",
                "(Ldemo/Account;)V"),
            provider("p-dec", SVC + "#create", REPO + "#save", "declared_invokes",
                SemanticCallFacts.Certainty.POSSIBLE, DESC_SAVE, "(Ldemo/Account;)V")),
        List.of(
            framework("f-del", REPO + "#save", SIMPLE, "delegated_implementation",
                SemanticCallFacts.Certainty.DEFINITE, Map.of()),
            di("f-di", "spring:injection:" + SVC + "#<init>(" + REPO + ")",
                REPO, "com.demo.AccountRepositoryImpl", "1",
                SemanticCallFacts.Certainty.POSSIBLE, "false"),
            framework("f-root", "external HTTP POST /api/accounts", CTL + "#create",
                "framework_entrypoint", SemanticCallFacts.Certainty.DEFINITE, Map.of())));
    assertNoComposition(facts);
  }

  // ------------------------------------------------------------------
  // C13-C15: chain-shape preconditions
  // ------------------------------------------------------------------

  /** C13: a possible non-declared_invokes hop in the chain. */
  @Test
  void c13PossibleNonDeclaredHopBlocksComposition() {
    SemanticCallFacts facts = facts(
        List.of(
            provider("p-inv", CTL + "#create", SVC + "#create", "invokes",
                SemanticCallFacts.Certainty.POSSIBLE, "(Ldemo/Account;)V",
                "(Ldemo/Account;)V"),
            provider("p-dec", SVC + "#create", REPO + "#save", "declared_invokes",
                SemanticCallFacts.Certainty.POSSIBLE, DESC_SAVE, "(Ldemo/Account;)V")),
        List.of(
            framework("f-del", REPO + "#save", SIMPLE, "delegated_implementation",
                SemanticCallFacts.Certainty.DEFINITE, Map.of()),
            uniquePossibleWiring("f-di",
                "spring:injection:" + SVC + "#<init>(AccountRepository)"),
            framework("f-root", "external HTTP POST /api/accounts", CTL + "#create",
                "framework_entrypoint", SemanticCallFacts.Certainty.DEFINITE, Map.of())));
    assertNoComposition(facts);
  }

  /** C14: an all-definite chain carries no composition. */
  @Test
  void c14AllDefiniteChainHasNoComposition() {
    SemanticCallFacts facts = facts(
        List.of(provider("p-inv", CTL + "#create", SVC + "#create", "invokes",
            SemanticCallFacts.Certainty.DEFINITE, "(Ldemo/Account;)V",
            "(Ldemo/Account;)V")),
        List.of(framework("f-root", "external HTTP POST /api/accounts", CTL + "#create",
            "framework_entrypoint", SemanticCallFacts.Certainty.DEFINITE, Map.of())));
    AttestationReverseChain result =
        AttestationReverseChainQuery.query(facts, new AttestationSymbol(
            "com.demo.AccountService", "create", "(Ldemo/Account;)V"));
    AttestationReverseChain.Chain chain = singleChain(result);
    assertTrue(chain.allEdgesDefinite());
    assertNull(chain.composition());
  }

  /** C15: an UNRESOLVED edge in a chain blocks composition (rule unit). */
  @Test
  void c15UnresolvedEdgeBlocksComposition() {
    AttestationReverseChain.Edge unresolved = new AttestationReverseChain.Edge(
        "p-unres", "provider", "declared_invokes", SVC + "#create", REPO + "#save",
        SemanticCallFacts.Certainty.UNRESOLVED, null,
        AttestationReverseChain.DescriptorStatus.UNCONFIRMED);
    AttestationReverseChain.Chain chain = new AttestationReverseChain.Chain(
        List.of(unresolved),
        false,
        false,
        new AttestationReverseChain.Root(
            "f-root", "external HTTP POST /api/accounts",
            SemanticCallFacts.Certainty.DEFINITE, "framework_entrypoint",
            AttestationReverseChain.DescriptorStatus.CONFIRMED));
    List<SemanticCallFacts.Fact> all = new ArrayList<>(baseFacts().providerFacts());
    all.addAll(baseFacts().frameworkFacts());
    assertNull(AttestationReverseChainComposition.composition(chain, all));
  }

  // ------------------------------------------------------------------
  // C16-C17: the alternative-dispatch guard
  // ------------------------------------------------------------------

  /** C16: an application-origin dispatch alternative blocks (with wiring present). */
  @Test
  void c16ApplicationOriginAlternativeBlocksComposition() {
    SemanticCallFacts facts = facts(
        List.of(
            provider("p-inv", CTL + "#create", SVC + "#create", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(Ldemo/Account;)V",
                "(Ldemo/Account;)V"),
            provider("p-dec", SVC + "#create", REPO + "#save", "declared_invokes",
                SemanticCallFacts.Certainty.POSSIBLE, DESC_SAVE, "(Ldemo/Account;)V"),
            provider("p-alt", SVC + "#create", "com.demo.OtherImpl#save",
                "interface_dispatch", SemanticCallFacts.Certainty.POSSIBLE,
                DESC_SAVE, null)),
        List.of(
            framework("f-del", REPO + "#save", SIMPLE, "delegated_implementation",
                SemanticCallFacts.Certainty.DEFINITE, Map.of()),
            uniquePossibleWiring("f-di",
                "spring:injection:" + SVC + "#<init>(AccountRepository)"),
            framework("f-root", "external HTTP POST /api/accounts", CTL + "#create",
                "framework_entrypoint", SemanticCallFacts.Certainty.DEFINITE, Map.of())));
    assertNoComposition(facts);
  }

  /** C17: dependency-origin alternatives and different-site invokes do not block. */
  @Test
  void c17DependencyOriginAndInvokesAlternativesDoNotBlock() {
    SemanticCallFacts facts = facts(
        List.of(
            provider("p-inv", CTL + "#create", SVC + "#create", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(Ldemo/Account;)V",
                "(Ldemo/Account;)V"),
            provider("p-dec", SVC + "#create", REPO + "#save", "declared_invokes",
                SemanticCallFacts.Certainty.POSSIBLE, DESC_SAVE, "(Ldemo/Account;)V"),
            provider("p-dep", SVC + "#create", "com.demo.DependencyImpl#save",
                "interface_dispatch", SemanticCallFacts.Certainty.POSSIBLE,
                DESC_SAVE, null, Map.of("targetOrigin", "dependency")),
            provider("p-other", SVC + "#create", "com.demo.Other#save",
                "invokes", SemanticCallFacts.Certainty.DEFINITE, null, null)),
        List.of(
            framework("f-del", REPO + "#save", SIMPLE, "delegated_implementation",
                SemanticCallFacts.Certainty.DEFINITE, Map.of()),
            uniquePossibleWiring("f-di",
                "spring:injection:" + SVC + "#<init>(AccountRepository)"),
            framework("f-root", "external HTTP POST /api/accounts", CTL + "#create",
                "framework_entrypoint", SemanticCallFacts.Certainty.DEFINITE, Map.of())));
    assertPinned(
        compositionOf(query(facts)),
        AttestationReverseChain.Composition.Grade.UNIQUE_CANDIDATE_WIRING,
        "p-dec",
        List.of("f-di"),
        List.of("f-del"));
  }

  // ------------------------------------------------------------------
  // C18-C23: grades, JSON, entrypoints
  // ------------------------------------------------------------------

  /**
   * C18: two pinnable declared hops in one chain (repo-interface default
   * method between them); mixed wiring tiers take the weakest grade.
   */
  @Test
  void c18MixedWiringTiersAcrossHopsTakeWeakestGrade() {
    String repo2 = "com.demo.OtherRepository";
    String svc2 = "com.demo.StatementService";
    SemanticCallFacts facts = facts(
        List.of(
            provider("p-e1", SVC + "#create", REPO + "#save", "declared_invokes",
                SemanticCallFacts.Certainty.POSSIBLE, null, null),
            provider("p-e2", repo2 + "#m", SVC + "#create", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, null, null),
            provider("p-e3", svc2 + "#n", repo2 + "#m", "declared_invokes",
                SemanticCallFacts.Certainty.POSSIBLE, null, null)),
        List.of(
            framework("f-d1", REPO + "#save", SIMPLE, "delegated_implementation",
                SemanticCallFacts.Certainty.DEFINITE, Map.of()),
            framework("f-d2", repo2 + "#m", "com.demo.Simple2#m",
                "delegated_implementation", SemanticCallFacts.Certainty.DEFINITE,
                Map.of()),
            di("f-di1", "spring:injection:" + SVC + "#<init>(AccountRepository)",
                "AccountRepository", REPO, "1",
                SemanticCallFacts.Certainty.DEFINITE, "false"),
            di("f-di2", "spring:injection:" + svc2 + "#<init>(OtherRepository)",
                "OtherRepository", repo2, "1",
                SemanticCallFacts.Certainty.POSSIBLE, "false"),
            framework("f-root", "external HTTP POST /api/statements", svc2 + "#n",
                "framework_entrypoint", SemanticCallFacts.Certainty.DEFINITE, Map.of())));
    AttestationReverseChain.Composition composition = compositionOf(query(facts));
    assertNotNull(composition);
    assertEquals(
        AttestationReverseChain.Composition.Grade.UNIQUE_CANDIDATE_WIRING,
        composition.grade());
    assertEquals(2, composition.hops().size());
  }

  /** C19: the JSON document carries composition only when present. */
  @Test
  void c19JsonCarriesCompositionAdditively() throws Exception {
    com.fasterxml.jackson.databind.ObjectMapper mapper =
        new com.fasterxml.jackson.databind.ObjectMapper();
    com.fasterxml.jackson.databind.JsonNode composed = mapper.readTree(
        AttestationReverseChainJsonWriter.toJson(query(baseFacts())));
    com.fasterxml.jackson.databind.JsonNode composition =
        composed.path("chains").get(0).path("composition");
    assertFalse(composition.isMissingNode(), composed.toString());
    assertEquals("unique_candidate_wiring", composition.path("grade").asText());
    assertEquals("p-dec", composition.path("hops").get(0).path("edgeFactId").asText());

    SemanticCallFacts uncomposedFacts = facts(
        List.of(
            provider("p-inv", CTL + "#create", SVC + "#create", "invokes",
                SemanticCallFacts.Certainty.POSSIBLE, "(Ldemo/Account;)V",
                "(Ldemo/Account;)V"),
            provider("p-dec", SVC + "#create", REPO + "#save", "declared_invokes",
                SemanticCallFacts.Certainty.POSSIBLE, DESC_SAVE, "(Ldemo/Account;)V")),
        List.of(
            framework("f-del", REPO + "#save", SIMPLE, "delegated_implementation",
                SemanticCallFacts.Certainty.DEFINITE, Map.of()),
            uniquePossibleWiring("f-di",
                "spring:injection:" + SVC + "#<init>(AccountRepository)"),
            framework("f-root", "external HTTP POST /api/accounts", CTL + "#create",
                "framework_entrypoint", SemanticCallFacts.Certainty.DEFINITE, Map.of())));
    com.fasterxml.jackson.databind.JsonNode uncomposed = mapper.readTree(
        AttestationReverseChainJsonWriter.toJson(query(uncomposedFacts)));
    com.fasterxml.jackson.databind.JsonNode absent =
        uncomposed.path("chains").get(0).path("composition");
    assertTrue(absent.isMissingNode() || absent.isNull(), uncomposed.toString());
  }

  /** C20: a possible overload sibling blocks; C20b: target disagreement blocks. */
  @Test
  void c20OverloadSiblingsBlockComposition() {
    // Overload siblings share the bare caller identity and (for CRUD
    // overloads) the same backing, so both are start edges: two chains,
    // each of which must carry no composition.
    SemanticCallFacts possible = facts(
        List.of(
            provider("p-inv", CTL + "#create", SVC + "#create", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(Ldemo/Account;)V",
                "(Ldemo/Account;)V"),
            provider("p-dec", SVC + "#create", REPO + "#save", "declared_invokes",
                SemanticCallFacts.Certainty.POSSIBLE, DESC_SAVE, "(Ldemo/Account;)V")),
        List.of(
            framework("f-del", REPO + "#save", SIMPLE, "delegated_implementation",
                SemanticCallFacts.Certainty.DEFINITE, Map.of()),
            framework("f-del2", REPO + "#save", SIMPLE, "delegated_implementation",
                SemanticCallFacts.Certainty.POSSIBLE, Map.of()),
            uniquePossibleWiring("f-di",
                "spring:injection:" + SVC + "#<init>(AccountRepository)"),
            framework("f-root", "external HTTP POST /api/accounts", CTL + "#create",
                "framework_entrypoint", SemanticCallFacts.Certainty.DEFINITE, Map.of())));
    AttestationReverseChain result = query(possible);
    assertEquals(2, result.chains().size(), result.toString());
    for (AttestationReverseChain.Chain chain : result.chains()) {
      assertNull(chain.composition(), chain.toString());
    }

    SemanticCallFacts disagreeing = facts(
        List.of(
            provider("p-inv", CTL + "#create", SVC + "#create", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(Ldemo/Account;)V",
                "(Ldemo/Account;)V"),
            provider("p-dec", SVC + "#create", REPO + "#save", "declared_invokes",
                SemanticCallFacts.Certainty.POSSIBLE, DESC_SAVE, "(Ldemo/Account;)V")),
        List.of(
            framework("f-del", REPO + "#save", SIMPLE, "delegated_implementation",
                SemanticCallFacts.Certainty.DEFINITE, Map.of()),
            framework("f-del2", REPO + "#save", "com.demo.Simple3#save",
                "delegated_implementation", SemanticCallFacts.Certainty.DEFINITE,
                Map.of()),
            uniquePossibleWiring("f-di",
                "spring:injection:" + SVC + "#<init>(AccountRepository)"),
            framework("f-root", "external HTTP POST /api/accounts", CTL + "#create",
                "framework_entrypoint", SemanticCallFacts.Certainty.DEFINITE, Map.of())));
    AttestationReverseChain disagreeingResult = query(disagreeing);
    // The disagreeing sibling targets a different backing, so only the
    // SIMPLE chain is a start match — but its pin must still be blocked.
    assertEquals(1, disagreeingResult.chains().size(), disagreeingResult.toString());
    for (AttestationReverseChain.Chain chain : disagreeingResult.chains()) {
      assertNull(chain.composition(), chain.toString());
    }
  }

  /** C21: the spring:injection: caller prefix is required to join. */
  @Test
  void c21CallerPrefixIsRequiredToJoin() {
    SemanticCallFacts quarkus = facts(
        List.of(
            provider("p-inv", CTL + "#create", SVC + "#create", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(Ldemo/Account;)V",
                "(Ldemo/Account;)V"),
            provider("p-dec", SVC + "#create", REPO + "#save", "declared_invokes",
                SemanticCallFacts.Certainty.POSSIBLE, DESC_SAVE, "(Ldemo/Account;)V")),
        List.of(
            framework("f-del", REPO + "#save", SIMPLE, "delegated_implementation",
                SemanticCallFacts.Certainty.DEFINITE, Map.of()),
            di("f-di", "quarkus:injection:" + SVC + "#<init>(AccountRepository)",
                "AccountRepository", REPO, "1",
                SemanticCallFacts.Certainty.POSSIBLE, "false"),
            framework("f-root", "external HTTP POST /api/accounts", CTL + "#create",
                "framework_entrypoint", SemanticCallFacts.Certainty.DEFINITE, Map.of())));
    assertNoComposition(quarkus);

    SemanticCallFacts unprefixed = facts(
        List.of(
            provider("p-inv", CTL + "#create", SVC + "#create", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(Ldemo/Account;)V",
                "(Ldemo/Account;)V"),
            provider("p-dec", SVC + "#create", REPO + "#save", "declared_invokes",
                SemanticCallFacts.Certainty.POSSIBLE, DESC_SAVE, "(Ldemo/Account;)V")),
        List.of(
            framework("f-del", REPO + "#save", SIMPLE, "delegated_implementation",
                SemanticCallFacts.Certainty.DEFINITE, Map.of()),
            di("f-di", SVC + "#<init>(AccountRepository)",
                "AccountRepository", REPO, "1",
                SemanticCallFacts.Certainty.POSSIBLE, "false"),
            framework("f-root", "external HTTP POST /api/accounts", CTL + "#create",
                "framework_entrypoint", SemanticCallFacts.Certainty.DEFINITE, Map.of())));
    assertNoComposition(unprefixed);
  }

  /** C21b: FQCN parameter and no-dot (default-package) type names join. */
  @Test
  void c21bFqcnAndNoDotParameterJoin() {
    SemanticCallFacts fqcn = facts(
        List.of(
            provider("p-inv", CTL + "#create", SVC + "#create", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(Ldemo/Account;)V",
                "(Ldemo/Account;)V"),
            provider("p-dec", SVC + "#create", REPO + "#save", "declared_invokes",
                SemanticCallFacts.Certainty.POSSIBLE, DESC_SAVE, "(Ldemo/Account;)V")),
        List.of(
            framework("f-del", REPO + "#save", SIMPLE, "delegated_implementation",
                SemanticCallFacts.Certainty.DEFINITE, Map.of()),
            di("f-di", "spring:injection:" + SVC + "#<init>(" + REPO + ")",
                REPO, REPO, "1",
                SemanticCallFacts.Certainty.POSSIBLE, "false"),
            framework("f-root", "external HTTP POST /api/accounts", CTL + "#create",
                "framework_entrypoint", SemanticCallFacts.Certainty.DEFINITE, Map.of())));
    assertPinned(
        compositionOf(query(fqcn)),
        AttestationReverseChain.Composition.Grade.UNIQUE_CANDIDATE_WIRING,
        "p-dec",
        List.of("f-di"),
        List.of("f-del"));

    String repo = "AccountRepository";
    String simple = "org.springframework.data.jpa.repository.support"
        + ".SimpleJpaRepository#save";
    SemanticCallFacts noDot = facts(
        List.of(
            provider("p-inv", "AccountController#create", SVC + "#create", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(Ldemo/Account;)V",
                "(Ldemo/Account;)V"),
            provider("p-dec", SVC + "#create", repo + "#save", "declared_invokes",
                SemanticCallFacts.Certainty.POSSIBLE, DESC_SAVE, "(Ldemo/Account;)V")),
        List.of(
            framework("f-del", repo + "#save", simple, "delegated_implementation",
                SemanticCallFacts.Certainty.DEFINITE, Map.of()),
            di("f-di", "spring:injection:" + SVC + "#<init>(" + repo + ")",
                repo, repo, "1",
                SemanticCallFacts.Certainty.POSSIBLE, "false"),
            framework("f-root", "external HTTP POST /api/accounts",
                "AccountController#create",
                "framework_entrypoint", SemanticCallFacts.Certainty.DEFINITE, Map.of())));
    AttestationReverseChain result = AttestationReverseChainQuery.query(
        noDot,
        new AttestationSymbol(
            "org.springframework.data.jpa.repository.support.SimpleJpaRepository",
            "save",
            DESC_SAVE));
    assertNotNull(compositionOf(result));
  }

  /** C22: multiple wiring facts for the same owner+type still compose. */
  @Test
  void c22MultipleWiringFactsStillCompose() {
    SemanticCallFacts facts = facts(
        List.of(
            provider("p-inv", CTL + "#create", SVC + "#create", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(Ldemo/Account;)V",
                "(Ldemo/Account;)V"),
            provider("p-dec", SVC + "#create", REPO + "#save", "declared_invokes",
                SemanticCallFacts.Certainty.POSSIBLE, DESC_SAVE, "(Ldemo/Account;)V")),
        List.of(
            framework("f-del", REPO + "#save", SIMPLE, "delegated_implementation",
                SemanticCallFacts.Certainty.DEFINITE, Map.of()),
            uniquePossibleWiring("f-di",
                "spring:injection:" + SVC + "#<init>(AccountRepository)"),
            uniquePossibleWiring("f-di2",
                "spring:injection:" + SVC + "#setRepository(AccountRepository)"),
            framework("f-root", "external HTTP POST /api/accounts", CTL + "#create",
                "framework_entrypoint", SemanticCallFacts.Certainty.DEFINITE, Map.of())));
    assertPinned(
        compositionOf(query(facts)),
        AttestationReverseChain.Composition.Grade.UNIQUE_CANDIDATE_WIRING,
        "p-dec",
        List.of("f-di", "f-di2"),
        List.of("f-del"));
  }

  /** C23: the entrypoints representative carries the composition verbatim. */
  @Test
  void c23EntrypointsCarryCompositionVerbatim() {
    AttestationReverseChain result = query(baseFacts());
    assertEquals(1, result.entrypoints().size());
    assertEquals(
        singleChain(result).composition(),
        result.entrypoints().get(0).composition());
  }

  // ------------------------------------------------------------------
  // C24-C28: join-grammar boundary and residual cells
  // ------------------------------------------------------------------

  /** C24: a cross-package same-simple-name pair defeats the simple-name join. */
  @Test
  void c24CrossPackageSameSimpleNameBlocksJoin() {
    SemanticCallFacts facts = facts(
        List.of(
            provider("p-inv", CTL + "#create", SVC + "#create", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(Ldemo/Account;)V",
                "(Ldemo/Account;)V"),
            provider("p-dec", SVC + "#create", REPO + "#save", "declared_invokes",
                SemanticCallFacts.Certainty.POSSIBLE, DESC_SAVE, "(Ldemo/Account;)V")),
        List.of(
            framework("f-del", REPO + "#save", SIMPLE, "delegated_implementation",
                SemanticCallFacts.Certainty.DEFINITE, Map.of()),
            uniquePossibleWiring("f-di",
                "spring:injection:" + SVC + "#<init>(AccountRepository)"),
            di("f-di-other",
                "spring:injection:com.demo.OtherService#<init>(AccountRepository)",
                "AccountRepository", "com.other.AccountRepository", "1",
                SemanticCallFacts.Certainty.POSSIBLE, "false"),
            framework("f-root", "external HTTP POST /api/accounts", CTL + "#create",
                "framework_entrypoint", SemanticCallFacts.Certainty.DEFINITE, Map.of())));
    assertNoComposition(facts);
  }

  /** C25: nested-owner spellings ($ vs .) normalize and join. */
  @Test
  void c25NestedOwnerSpellingsNormalize() {
    String sootOwner = "com.demo.Outer$Service";
    String sourceOwner = "com.demo.Outer.Service";
    SemanticCallFacts facts = facts(
        List.of(
            provider("p-inv", CTL + "#create", sootOwner + "#create", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(Ldemo/Account;)V",
                "(Ldemo/Account;)V"),
            provider("p-dec", sootOwner + "#create", REPO + "#save", "declared_invokes",
                SemanticCallFacts.Certainty.POSSIBLE, DESC_SAVE, "(Ldemo/Account;)V")),
        List.of(
            framework("f-del", REPO + "#save", SIMPLE, "delegated_implementation",
                SemanticCallFacts.Certainty.DEFINITE, Map.of()),
            uniquePossibleWiring("f-di",
                "spring:injection:" + sourceOwner + "#<init>(AccountRepository)"),
            framework("f-root", "external HTTP POST /api/accounts", CTL + "#create",
                "framework_entrypoint", SemanticCallFacts.Certainty.DEFINITE, Map.of())));
    assertNotNull(compositionOf(query(facts)));
  }

  /** C26: generic parameters erase; arrays and annotations do not match. */
  @Test
  void c26ParameterGrammar() {
    SemanticCallFacts generic = facts(
        List.of(
            provider("p-inv", CTL + "#create", SVC + "#create", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(Ldemo/Account;)V",
                "(Ldemo/Account;)V"),
            provider("p-dec", SVC + "#create", REPO + "#save", "declared_invokes",
                SemanticCallFacts.Certainty.POSSIBLE, DESC_SAVE, "(Ldemo/Account;)V")),
        List.of(
            framework("f-del", REPO + "#save", SIMPLE, "delegated_implementation",
                SemanticCallFacts.Certainty.DEFINITE, Map.of()),
            di("f-di", "spring:injection:" + SVC + "#<init>(AccountRepository)",
                "AccountRepository<Account,Long>", REPO, "1",
                SemanticCallFacts.Certainty.POSSIBLE, "false"),
            framework("f-root", "external HTTP POST /api/accounts", CTL + "#create",
                "framework_entrypoint", SemanticCallFacts.Certainty.DEFINITE, Map.of())));
    assertNotNull(compositionOf(query(generic)));

    SemanticCallFacts array = facts(
        List.of(
            provider("p-inv", CTL + "#create", SVC + "#create", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(Ldemo/Account;)V",
                "(Ldemo/Account;)V"),
            provider("p-dec", SVC + "#create", REPO + "#save", "declared_invokes",
                SemanticCallFacts.Certainty.POSSIBLE, DESC_SAVE, "(Ldemo/Account;)V")),
        List.of(
            framework("f-del", REPO + "#save", SIMPLE, "delegated_implementation",
                SemanticCallFacts.Certainty.DEFINITE, Map.of()),
            di("f-di", "spring:injection:" + SVC + "#<init>(AccountRepository)",
                "AccountRepository[]", REPO, "1",
                SemanticCallFacts.Certainty.POSSIBLE, "false"),
            framework("f-root", "external HTTP POST /api/accounts", CTL + "#create",
                "framework_entrypoint", SemanticCallFacts.Certainty.DEFINITE, Map.of())));
    assertNoComposition(array);

    SemanticCallFacts annotated = facts(
        List.of(
            provider("p-inv", CTL + "#create", SVC + "#create", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(Ldemo/Account;)V",
                "(Ldemo/Account;)V"),
            provider("p-dec", SVC + "#create", REPO + "#save", "declared_invokes",
                SemanticCallFacts.Certainty.POSSIBLE, DESC_SAVE, "(Ldemo/Account;)V")),
        List.of(
            framework("f-del", REPO + "#save", SIMPLE, "delegated_implementation",
                SemanticCallFacts.Certainty.DEFINITE, Map.of()),
            di("f-di", "spring:injection:" + SVC + "#<init>(AccountRepository)",
                "@Audit AccountRepository", REPO, "1",
                SemanticCallFacts.Certainty.POSSIBLE, "false"),
            framework("f-root", "external HTTP POST /api/accounts", CTL + "#create",
                "framework_entrypoint", SemanticCallFacts.Certainty.DEFINITE, Map.of())));
    assertNoComposition(annotated);
  }

  /** C27: a possible root keeps definite false while the composition holds. */
  @Test
  void c27PossibleRootKeepsDefiniteFalseWithComposition() {
    SemanticCallFacts facts = facts(
        List.of(
            provider("p-inv", CTL + "#create", SVC + "#create", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(Ldemo/Account;)V",
                "(Ldemo/Account;)V"),
            provider("p-dec", SVC + "#create", REPO + "#save", "declared_invokes",
                SemanticCallFacts.Certainty.POSSIBLE, DESC_SAVE, "(Ldemo/Account;)V")),
        List.of(
            framework("f-del", REPO + "#save", SIMPLE, "delegated_implementation",
                SemanticCallFacts.Certainty.DEFINITE, Map.of()),
            uniquePossibleWiring("f-di",
                "spring:injection:" + SVC + "#<init>(AccountRepository)"),
            framework("f-root", "external HTTP POST /api/accounts", CTL + "#create",
                "framework_entrypoint", SemanticCallFacts.Certainty.POSSIBLE, Map.of())));
    AttestationReverseChain.Chain chain = singleChain(query(facts));
    assertNotNull(chain.composition());
    assertFalse(chain.definite());
  }

  /** C28: a producer candidate with a blank candidateType does not pin. */
  @Test
  void c28BlankProducerCandidateTypeBlocksComposition() {
    SemanticCallFacts facts = facts(
        List.of(
            provider("p-inv", CTL + "#create", SVC + "#create", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(Ldemo/Account;)V",
                "(Ldemo/Account;)V"),
            provider("p-dec", SVC + "#create", REPO + "#save", "declared_invokes",
                SemanticCallFacts.Certainty.POSSIBLE, DESC_SAVE, "(Ldemo/Account;)V")),
        List.of(
            framework("f-del", REPO + "#save", SIMPLE, "delegated_implementation",
                SemanticCallFacts.Certainty.DEFINITE, Map.of()),
            di("f-di", "spring:injection:" + SVC + "#<init>(AccountRepository)",
                "AccountRepository", "", "1",
                SemanticCallFacts.Certainty.POSSIBLE, "true"),
            framework("f-root", "external HTTP POST /api/accounts", CTL + "#create",
                "framework_entrypoint", SemanticCallFacts.Certainty.DEFINITE, Map.of())));
    assertNoComposition(facts);
  }

  /** C29: a qualified parameter naming a different FQCN never joins by simple name. */
  @Test
  void c29QualifiedForeignPackageParameterDoesNotJoin() {
    // CodeRabbit PR #105 round 1: the parameter is qualified and names a
    // different FQCN (com.other.AccountRepository) while the surface has
    // exactly one candidateType with that simple name — the simple-name
    // fallback must not apply to qualified text.
    SemanticCallFacts facts = facts(
        List.of(
            provider("p-inv", CTL + "#create", SVC + "#create", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(Ldemo/Account;)V",
                "(Ldemo/Account;)V"),
            provider("p-dec", SVC + "#create", REPO + "#save", "declared_invokes",
                SemanticCallFacts.Certainty.POSSIBLE, DESC_SAVE, "(Ldemo/Account;)V")),
        List.of(
            framework("f-del", REPO + "#save", SIMPLE, "delegated_implementation",
                SemanticCallFacts.Certainty.DEFINITE, Map.of()),
            di("f-di", "spring:injection:" + SVC + "#<init>(com.other.AccountRepository)",
                "com.other.AccountRepository", REPO, "1",
                SemanticCallFacts.Certainty.POSSIBLE, "false"),
            framework("f-root", "external HTTP POST /api/accounts", CTL + "#create",
                "framework_entrypoint", SemanticCallFacts.Certainty.DEFINITE, Map.of())));
    assertNoComposition(facts);
  }

  /** C28b: the join succeeds (FQCN parameter) and the blank candidate blocks. */
  @Test
  void c28bJoinedBlankProducerCandidateTypeBlocksComposition() {
    SemanticCallFacts facts = facts(
        List.of(
            provider("p-inv", CTL + "#create", SVC + "#create", "invokes",
                SemanticCallFacts.Certainty.DEFINITE, "(Ldemo/Account;)V",
                "(Ldemo/Account;)V"),
            provider("p-dec", SVC + "#create", REPO + "#save", "declared_invokes",
                SemanticCallFacts.Certainty.POSSIBLE, DESC_SAVE, "(Ldemo/Account;)V")),
        List.of(
            framework("f-del", REPO + "#save", SIMPLE, "delegated_implementation",
                SemanticCallFacts.Certainty.DEFINITE, Map.of()),
            di("f-di", "spring:injection:" + SVC + "#<init>(" + REPO + ")",
                REPO, "", "1",
                SemanticCallFacts.Certainty.POSSIBLE, "true"),
            framework("f-root", "external HTTP POST /api/accounts", CTL + "#create",
                "framework_entrypoint", SemanticCallFacts.Certainty.DEFINITE, Map.of())));
    assertNoComposition(facts);
  }
}
