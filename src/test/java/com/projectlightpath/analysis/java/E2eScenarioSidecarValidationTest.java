package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Pins the sidecar-carried {@code frameworkBindingMetadata} envelope's
 * fail-loud TEXTUAL type validation (PLAN-271, CodeRabbit PR #271 inline
 * finding 1): required and optional textual fields are type-checked — not
 * merely present — and every element of {@code contracts}/{@code
 * qualifiers}/{@code profiles}/{@code conditions} must be textual. {@code
 * E2eFixtureSupport}'s mapping reads rows with {@code asText()}, which
 * silently coerces JSON numbers, booleans, and nulls, so a mistyped row
 * would flow into the {@code AnalysisContext} binding records invisibly —
 * the same silent-flip class the boolean check already guards. Every
 * reject cell asserts the exception MESSAGE (the {@code must be textual}
 * wording plus the mutated field name), so no cell can pass by tripping an
 * earlier guard; the G cells pin that the new checks did not tighten the
 * existing nullable, boolean, and integer rules.
 */
class E2eScenarioSidecarValidationTest {

  private static final ObjectMapper JSON = new ObjectMapper();

  @TempDir
  Path scenarioDir;

  private ObjectNode baseSidecar;

  @BeforeEach
  void writeBaseSidecar() throws IOException {
    baseSidecar = baseSidecar();
  }

  @Test
  void g1FullyValidEnvelopeLoads() {
    assertDoesNotThrow(() -> load());
  }

  @Test
  void c1RequiredTextualScalarMistypedInCandidatesRow() {
    candidateRow().put("id", 123);
    IllegalStateException error =
        assertThrows(IllegalStateException.class, () -> load());
    assertTrue(error.getMessage().contains("must be textual"), error.getMessage());
    assertTrue(error.getMessage().contains("'id'"), error.getMessage());
  }

  @Test
  void c2RequiredTextualScalarMistypedInResolvedBindingsRow() {
    bindingRow().put("injectionOwner", true);
    IllegalStateException error =
        assertThrows(IllegalStateException.class, () -> load());
    assertTrue(error.getMessage().contains("must be textual"), error.getMessage());
    assertTrue(error.getMessage().contains("'injectionOwner'"), error.getMessage());
  }

  @Test
  void c3OptionalTextualScalarMistypedInCandidatesRow() {
    candidateRow().put("declaringType", 12.5);
    IllegalStateException error =
        assertThrows(IllegalStateException.class, () -> load());
    assertTrue(error.getMessage().contains("must be textual"), error.getMessage());
    assertTrue(error.getMessage().contains("'declaringType'"), error.getMessage());
  }

  @Test
  void c4OptionalTextualScalarMistypedInResolvedBindingsRow() {
    bindingRow().set("selectionReason", JSON.createArrayNode());
    IllegalStateException error =
        assertThrows(IllegalStateException.class, () -> load());
    assertTrue(error.getMessage().contains("must be textual"), error.getMessage());
    assertTrue(error.getMessage().contains("'selectionReason'"), error.getMessage());
  }

  @Test
  void c5ContractsArrayElementMistyped() {
    ArrayNode contracts = JSON.createArrayNode();
    contracts.add("demo.AccountRepository");
    contracts.add(123);
    candidateRow().set("contracts", contracts);
    IllegalStateException error =
        assertThrows(IllegalStateException.class, () -> load());
    assertTrue(error.getMessage().contains("must be textual"), error.getMessage());
    assertTrue(error.getMessage().contains("'contracts'"), error.getMessage());
  }

  @Test
  void c6QualifiersProfilesConditionsElementsMistyped() throws IOException {
    ArrayNode qualifiers = JSON.createArrayNode();
    qualifiers.add(true);
    bindingRow().set("qualifiers", qualifiers);
    IllegalStateException bindingError =
        assertThrows(IllegalStateException.class, () -> load());
    assertTrue(bindingError.getMessage().contains("must be textual"),
        bindingError.getMessage());
    assertTrue(bindingError.getMessage().contains("'qualifiers'"),
        bindingError.getMessage());

    baseSidecar = baseSidecar();
    ArrayNode profiles = JSON.createArrayNode();
    profiles.add(false);
    candidateRow().set("profiles", profiles);
    IllegalStateException candidateError =
        assertThrows(IllegalStateException.class, () -> load());
    assertTrue(candidateError.getMessage().contains("must be textual"),
        candidateError.getMessage());
    assertTrue(candidateError.getMessage().contains("'profiles'"),
        candidateError.getMessage());

    baseSidecar = baseSidecar();
    ArrayNode conditions = JSON.createArrayNode();
    conditions.add(7);
    candidateRow().set("conditions", conditions);
    IllegalStateException conditionsError =
        assertThrows(IllegalStateException.class, () -> load());
    assertTrue(conditionsError.getMessage().contains("must be textual"),
        conditionsError.getMessage());
    assertTrue(conditionsError.getMessage().contains("'conditions'"),
        conditionsError.getMessage());
  }

  @Test
  void c7NullArrayElementRejected() {
    ArrayNode contracts = JSON.createArrayNode();
    contracts.addNull();
    candidateRow().set("contracts", contracts);
    IllegalStateException error =
        assertThrows(IllegalStateException.class, () -> load());
    assertTrue(error.getMessage().contains("must be textual"), error.getMessage());
    assertTrue(error.getMessage().contains("'contracts'"), error.getMessage());
  }

  @Test
  void g2BooleanAndIntegerRulesUntightened() {
    candidateRow().put("active", false);
    bindingRow().put("parameterIndex", 1);
    assertDoesNotThrow(() -> load());

    baseSidecar = baseSidecar();
    bindingRow().putNull("parameterIndex");
    assertDoesNotThrow(() -> load());
  }

  @Test
  void g3RequiredFieldPresentButNullStillRejected() {
    candidateRow().putNull("id");
    IllegalStateException error =
        assertThrows(IllegalStateException.class, () -> load());
    assertTrue(error.getMessage().contains("missing required field"),
        error.getMessage());
    assertTrue(error.getMessage().contains("'id'"), error.getMessage());
  }

  /** Residual cells (PLAN-271-review): the assertion-reader coercion class. */
  @Test
  void f1ExpectedAbsentCalleeMistypedRejected() {
    ObjectNode absent = JSON.createObjectNode();
    absent.put("relationshipType", "spring_bean_injection");
    absent.put("callee", 123);
    baseSidecar.putArray("expectedAbsent").add(absent);
    IllegalStateException error =
        assertThrows(IllegalStateException.class, () -> load());
    assertTrue(error.getMessage().contains("must be textual"), error.getMessage());
    assertTrue(error.getMessage().contains("'callee'"), error.getMessage());
  }

  @Test
  void f2EvidenceAttributeValueMistypedRejected() {
    ObjectNode evidence = JSON.createObjectNode();
    evidence.put("kind", "bean_candidate");
    evidence.putObject("attributes").put("candidateCount", 2);
    factRow().putArray("evidence").add(evidence);
    IllegalStateException error =
        assertThrows(IllegalStateException.class, () -> load());
    assertTrue(error.getMessage().contains("must be textual"), error.getMessage());
    assertTrue(error.getMessage().contains("'candidateCount'"), error.getMessage());
  }

  @Test
  void f3EvidenceAttributesNotObjectRejected() {
    ObjectNode evidence = JSON.createObjectNode();
    evidence.put("kind", "bean_candidate");
    evidence.put("attributes", 123);
    factRow().putArray("evidence").add(evidence);
    IllegalStateException error =
        assertThrows(IllegalStateException.class, () -> load());
    assertTrue(error.getMessage().contains("must be an object"), error.getMessage());
    assertTrue(error.getMessage().contains("'attributes'"), error.getMessage());
  }

  @Test
  void f4ExpectedDiagnosticCodeMistypedRejected() {
    ObjectNode diagnostic = JSON.createObjectNode();
    diagnostic.put("code", 7);
    baseSidecar.putArray("expectedDiagnostics").add(diagnostic);
    IllegalStateException error =
        assertThrows(IllegalStateException.class, () -> load());
    assertTrue(error.getMessage().contains("must be textual"), error.getMessage());
    assertTrue(error.getMessage().contains("'code'"), error.getMessage());
  }

  @Test
  void f5ScenarioIdMistypedRejected() {
    baseSidecar.put("scenarioId", 99);
    IllegalStateException error =
        assertThrows(IllegalStateException.class, () -> load());
    assertTrue(error.getMessage().contains("must be textual"), error.getMessage());
    assertTrue(error.getMessage().contains("'scenarioId'"), error.getMessage());
  }

  @Test
  void c8ObjectArrayElementRejected() {
    ArrayNode contracts = JSON.createArrayNode();
    contracts.add(JSON.createObjectNode());
    candidateRow().set("contracts", contracts);
    IllegalStateException error =
        assertThrows(IllegalStateException.class, () -> load());
    assertTrue(error.getMessage().contains("must be textual"), error.getMessage());
    assertTrue(error.getMessage().contains("'contracts'"), error.getMessage());
  }

  @Test
  void g4EmptyStringFieldsLoadAndRoundTrip() throws IOException {
    factRow().put("callee", "");
    candidateRow().put("id", "");
    Files.writeString(scenarioDir.resolve("expected-facts.json"),
        baseSidecar.toString());
    E2eScenarioSidecar sidecar = E2eScenarioSidecar.load(scenarioDir);
    assertTrue(sidecar.frameworkBindingMetadata() != null,
        "the loaded sidecar carries the envelope");
    assertTrue(sidecar.frameworkBindingMetadata().path("candidates").get(0)
        .path("id").asText().equals(""), "ids round-trip");
  }

  @Test
  void g5RequiredFactFieldPresentButNullStillRejected() {
    factRow().putNull("callee");
    IllegalStateException error =
        assertThrows(IllegalStateException.class, () -> load());
    assertTrue(error.getMessage().contains("missing required field"),
        error.getMessage());
    assertTrue(error.getMessage().contains("'callee'"), error.getMessage());
  }

  @Test
  void g6FactParseOrderPinsBeforeEnvelopeValidation() {
    factRow().put("callee", 123);
    candidateRow().put("id", 123);
    IllegalStateException error =
        assertThrows(IllegalStateException.class, () -> load());
    // load() parses assertions before validating the envelope: the fact
    // error must fire first, deterministically.
    assertTrue(error.getMessage().contains("expectedFact"), error.getMessage());
    assertTrue(error.getMessage().contains("'callee'"), error.getMessage());
  }

  /** Impl-review round 1 cells (PLAN-271-review): sibling cells of the closed class. */
  @Test
  void f6EvidenceNotArrayRejected() {
    ObjectNode evidence = JSON.createObjectNode();
    evidence.put("kind", "bean_candidate");
    factRow().set("evidence", evidence);
    IllegalStateException error =
        assertThrows(IllegalStateException.class, () -> load());
    assertTrue(error.getMessage().contains("must be an array"), error.getMessage());
    assertTrue(error.getMessage().contains("'evidence'"), error.getMessage());
  }

  @Test
  void g7RequiredTextMissingRequiredBranchPinned() {
    ObjectNode absent = JSON.createObjectNode();
    absent.put("callee", "demo.AccountRepositoryImpl");
    baseSidecar.putArray("expectedAbsent").add(absent);
    IllegalStateException error =
        assertThrows(IllegalStateException.class, () -> load());
    // relationshipType has no requireField guard: this is requiredText's
    // own missing-required branch, message-unified in GREEN_271R2.
    assertTrue(error.getMessage().contains("missing required field"),
        error.getMessage());
    assertTrue(error.getMessage().contains("'relationshipType'"), error.getMessage());
  }

  @Test
  void g8AbsentScenarioIdKeepsDirectoryNameDefault() throws IOException {
    baseSidecar.remove("scenarioId");
    Files.writeString(scenarioDir.resolve("expected-facts.json"),
        baseSidecar.toString());
    assertDoesNotThrow(() -> E2eScenarioSidecar.load(scenarioDir));
  }

  private void load() throws IOException {
    Files.writeString(scenarioDir.resolve("expected-facts.json"),
        baseSidecar.toString());
    E2eScenarioSidecar.load(scenarioDir);
  }

  private ObjectNode envelope() {
    return (ObjectNode) baseSidecar.path("analysisContext")
        .path("frameworkBindingMetadata");
  }

  private ObjectNode candidateRow() {
    return (ObjectNode) envelope().path("candidates").get(0);
  }

  private ObjectNode bindingRow() {
    return (ObjectNode) envelope().path("resolvedBindings").get(0);
  }

  private ObjectNode factRow() {
    return (ObjectNode) baseSidecar.path("expectedFacts").get(0);
  }

  /**
   * The proven-valid base every cell mutates: one expected fact, a
   * {@code spring-binding-metadata} analysis context, and a fully-typed
   * binding envelope (all textual scalars textual, optional fields null,
   * arrays non-empty and empty).
   */
  private static ObjectNode baseSidecar() {
    ObjectNode candidate = JSON.createObjectNode();
    candidate.put("id", "accountRepository");
    candidate.put("candidateType", "demo.AccountRepositoryImpl");
    ArrayNode contracts = candidate.putArray("contracts");
    contracts.add("demo.AccountRepository");
    candidate.putArray("qualifiers");
    candidate.put("kind", "bean");
    candidate.putNull("declaringType");
    candidate.putNull("producerMethod");
    candidate.putNull("producerSignature");
    ArrayNode profiles = candidate.putArray("profiles");
    profiles.add("default");
    candidate.putArray("conditions");
    candidate.put("active", true);
    candidate.put("alternative", false);
    candidate.put("primary", false);

    ObjectNode binding = JSON.createObjectNode();
    binding.put("id", "demo.Consumer.Constructor.0");
    binding.put("injectionOwner", "demo.Consumer");
    binding.put("injectionMember", "Consumer");
    binding.put("injectionType", "demo.AccountRepository");
    binding.put("parameterIndex", 0);
    binding.putArray("qualifiers");
    binding.put("candidateId", "accountRepository");
    binding.put("selected", true);
    binding.put("active", true);
    binding.putNull("selectionReason");

    ObjectNode envelope = JSON.createObjectNode();
    envelope.put("schemaVersion", "0.1.0");
    envelope.putArray("candidates").add(candidate);
    envelope.putArray("resolvedBindings").add(binding);

    ObjectNode analysisContext = JSON.createObjectNode();
    analysisContext.put("kind", "spring-binding-metadata");
    analysisContext.set("frameworkBindingMetadata", envelope);

    ObjectNode fact = JSON.createObjectNode();
    fact.put("relationshipType", "spring_bean_injection");
    fact.put("caller", "demo.Consumer");
    fact.put("callee", "demo.AccountRepositoryImpl");
    fact.put("certainty", "POSSIBLE");

    ObjectNode root = JSON.createObjectNode();
    root.put("scenarioId", "validation/base");
    root.set("analysisContext", analysisContext);
    root.putArray("expectedFacts").add(fact);
    return root;
  }
}
