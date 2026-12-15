package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.Map;

/**
 * Expected-facts sidecar for an e2e scenario (PLAN-153 step 2).
 *
 * <p>Assertions pin certainty, relationship, caller/callee, status, and
 * evidence entries (kind and attribute values) for expected facts — never a
 * full-output snapshot, never incidental ordering. Negative expectations
 * ({@code expectedAbsent}) match relationshipType and callee, plus an
 * OPTIONAL caller (matched when present, so "no fact with caller X for
 * callee Y" is pinnable when another mechanism legitimately emits for the
 * same callee): an entry
 * WITHOUT certainty requires that no matching fact exists at any certainty
 * (full absence); an entry WITH certainty must use DEFINITE only — it
 * asserts "not promoted to DEFINITE" — and a matching fact emitted at
 * DEFINITE fails the entry while a weaker certainty passes.
 *
 * <p>The capability-matrix {@code expectedRelationship} is recorded as
 * provenance metadata only; the pinned certainties are what the adapter
 * actually emits (empirical rule, PLAN-153).
 */
final class E2eScenarioSidecar {

  private static final ObjectMapper JSON = new ObjectMapper();

  /** Context kinds the runner's switch can build; must stay in sync with it. */
  private static final Set<String> KNOWN_CONTEXT_KINDS =
      Set.of("plain", "service-loader", "cdi", "quarkus-rest", "spring", "generated", "scoped",
          "quarkus-consume-event", "quarkus-observer", "quarkus-scheduler", "quarkus-event-bus",
          "spring-listener", "spring-quartz", "spring-binding-metadata", "scope-mismatch",
          "spring-webfn");

  private final String scenarioId;
  private final String contextKind;
  private final boolean includeGeneratedRoot;
  private final String contextScope;
  private final JsonNode frameworkBindingMetadata;
  private final JsonNode provenance;
  private final List<ExpectedFact> expectedFacts;
  private final List<ExpectedAbsent> expectedAbsent;
  private final List<ExpectedDiagnostic> expectedDiagnostics;

  private E2eScenarioSidecar(String scenarioId, String contextKind, boolean includeGeneratedRoot,
      String contextScope, JsonNode frameworkBindingMetadata, JsonNode provenance,
      List<ExpectedFact> expectedFacts,
      List<ExpectedAbsent> expectedAbsent, List<ExpectedDiagnostic> expectedDiagnostics) {
    this.scenarioId = scenarioId;
    this.contextKind = contextKind;
    this.includeGeneratedRoot = includeGeneratedRoot;
    this.contextScope = contextScope;
    this.frameworkBindingMetadata = frameworkBindingMetadata;
    this.provenance = provenance;
    this.expectedFacts = expectedFacts;
    this.expectedAbsent = expectedAbsent;
    this.expectedDiagnostics = expectedDiagnostics;
  }

  static E2eScenarioSidecar load(Path scenarioDirectory) throws IOException {
    Path sidecar = scenarioDirectory.resolve("expected-facts.json");
    JsonNode root = JSON.readTree(Files.readString(sidecar));
    List<ExpectedFact> facts = new ArrayList<>();
    for (Iterator<JsonNode> it = root.path("expectedFacts").elements(); it.hasNext();) {
      facts.add(ExpectedFact.parse(it.next(), scenarioDirectory));
    }
    List<ExpectedAbsent> absent = new ArrayList<>();
    for (Iterator<JsonNode> it = root.path("expectedAbsent").elements(); it.hasNext();) {
      absent.add(ExpectedAbsent.parse(it.next(), scenarioDirectory));
    }
    List<ExpectedDiagnostic> diagnostics = new ArrayList<>();
    for (Iterator<JsonNode> it = root.path("expectedDiagnostics").elements(); it.hasNext();) {
      diagnostics.add(ExpectedDiagnostic.parse(it.next(), scenarioDirectory));
    }
    rejectUnknownFields(root, scenarioDirectory, "sidecar",
        Set.of("scenarioId", "analysisContext", "matrixProvenance", "expectedFacts",
            "expectedAbsent", "expectedDiagnostics"));
    JsonNode analysis = root.path("analysisContext");
    if (!analysis.isMissingNode() && !analysis.isObject()) {
      throw new IllegalStateException("invalid sidecar " + scenarioDirectory
          + ": analysisContext must be an object, got " + analysis.getNodeType());
    }
    for (String listField : new String[] {"expectedFacts", "expectedAbsent",
        "expectedDiagnostics"}) {
      JsonNode list = root.path(listField);
      if (!list.isMissingNode() && !list.isArray()) {
        throw new IllegalStateException("invalid sidecar " + scenarioDirectory
            + ": " + listField + " must be an array, got " + list.getNodeType());
      }
    }
    if (analysis.isObject()) {
      rejectUnknownFields(analysis, scenarioDirectory, "analysisContext",
          Set.of("kind", "scope", "includeGeneratedRoot", "frameworkBindingMetadata", "note"));
    }
    String kind = analysis.path("kind").asText("plain");
    if (!KNOWN_CONTEXT_KINDS.contains(kind)) {
      throw new IllegalStateException("invalid sidecar " + scenarioDirectory
          + ": unknown analysisContext kind '" + kind + "' (known: " + KNOWN_CONTEXT_KINDS + ")");
    }
    if (!"scoped".equals(kind) && analysis.hasNonNull("scope")) {
      throw new IllegalStateException("invalid sidecar " + scenarioDirectory
          + ": 'scope' applies only to kind 'scoped', not '" + kind + "'");
    }
    if (!"generated".equals(kind) && analysis.hasNonNull("includeGeneratedRoot")) {
      throw new IllegalStateException("invalid sidecar " + scenarioDirectory
          + ": 'includeGeneratedRoot' applies only to kind 'generated', not '" + kind + "'");
    }
    if (!"spring-binding-metadata".equals(kind)
        && analysis.hasNonNull("frameworkBindingMetadata")) {
      throw new IllegalStateException("invalid sidecar " + scenarioDirectory
          + ": 'frameworkBindingMetadata' applies only to kind"
          + " 'spring-binding-metadata', not '" + kind + "'");
    }
    JsonNode bindingMetadata = analysis.path("frameworkBindingMetadata");
    if (!bindingMetadata.isMissingNode()) {
      validateBindingMetadataEnvelope(bindingMetadata, scenarioDirectory);
    }
    JsonNode generatedFlag = analysis.path("includeGeneratedRoot");
    if (!generatedFlag.isMissingNode() && !generatedFlag.isBoolean()) {
      throw new IllegalStateException("invalid sidecar " + scenarioDirectory
          + ": includeGeneratedRoot must be a boolean, got " + generatedFlag.getNodeType());
    }
    JsonNode scope = analysis.path("scope");
    if (!scope.isMissingNode()
        && !Set.of("PRODUCTION", "TEST").contains(scope.asText())) {
      throw new IllegalStateException("invalid sidecar " + scenarioDirectory
          + ": scope must be PRODUCTION or TEST, got '" + scope.asText() + "'");
    }
    if (facts.isEmpty() && absent.isEmpty() && diagnostics.isEmpty()) {
      throw new IllegalStateException("sidecar asserts nothing (expectedFacts,"
          + " expectedAbsent, and expectedDiagnostics are all empty — a mistyped"
          + " key would otherwise pass green): " + scenarioDirectory);
    }
    // Textual discipline (PLAN-271-review): a numeric scenarioId would
    // silently coerce via asText and mislabel the scenario in assertion
    // failure messages (the run id itself comes from the directory
    // names in E2eScenarioSuiteTest).
    JsonNode scenarioIdNode = root.path("scenarioId");
    if (!scenarioIdNode.isMissingNode() && !scenarioIdNode.isNull()
        && !scenarioIdNode.isTextual()) {
      throw new IllegalStateException("invalid sidecar " + scenarioDirectory
          + ": sidecar field 'scenarioId' must be textual, got "
          + scenarioIdNode.getNodeType());
    }
    return new E2eScenarioSidecar(
        root.path("scenarioId").asText(scenarioDirectory.getFileName().toString()),
        root.path("analysisContext").path("kind").asText("plain"),
        root.path("analysisContext").path("includeGeneratedRoot").asBoolean(false),
        root.path("analysisContext").path("scope").asText("PRODUCTION"),
        bindingMetadata.isMissingNode() ? null : bindingMetadata,
        root.path("matrixProvenance"), facts, absent, diagnostics);
  }

  /**
   * Fail-loud validation of the sidecar-carried binding metadata envelope
   * (PLAN-258, review R3-6): only the bare envelope is accepted
   * ({@code candidates}/{@code resolvedBindings} arrays with primary key
   * spellings), every row is field-checked, and nothing else parses.
   */
  private static void validateBindingMetadataEnvelope(
      JsonNode envelope, Path scenarioDirectory) {
    if (!envelope.isObject()) {
      throw new IllegalStateException("invalid sidecar " + scenarioDirectory
          + ": frameworkBindingMetadata must be an object, got " + envelope.getNodeType());
    }
    rejectUnknownFields(envelope, scenarioDirectory, "frameworkBindingMetadata",
        Set.of("schemaVersion", "candidates", "resolvedBindings"));
    JsonNode schemaVersion = envelope.path("schemaVersion");
    if (!schemaVersion.isMissingNode() && !"0.1.0".equals(schemaVersion.asText())) {
      throw new IllegalStateException("invalid sidecar " + scenarioDirectory
          + ": frameworkBindingMetadata.schemaVersion must be \"0.1.0\", got '"
          + schemaVersion.asText() + "'");
    }
    for (String listField : new String[] {"candidates", "resolvedBindings"}) {
      JsonNode list = envelope.path(listField);
      if (!list.isMissingNode() && !list.isArray()) {
        throw new IllegalStateException("invalid sidecar " + scenarioDirectory
            + ": frameworkBindingMetadata." + listField + " must be an array, got "
            + list.getNodeType());
      }
    }
    Set<String> candidateFields = Set.of(
        "id", "candidateType", "contracts", "qualifiers", "kind", "declaringType",
        "producerMethod", "producerSignature", "profiles", "conditions", "active",
        "alternative", "primary");
    Set<String> candidateTextualFields = Set.of(
        "id", "candidateType", "kind", "declaringType",
        "producerMethod", "producerSignature");
    Set<String> bindingFields = Set.of(
        "id", "injectionOwner", "injectionMember", "injectionType", "parameterIndex",
        "qualifiers", "candidateId", "selected", "active", "selectionReason");
    Set<String> bindingTextualFields = Set.of(
        "id", "injectionOwner", "injectionType", "candidateId",
        "injectionMember", "selectionReason");
    for (Iterator<JsonNode> it = envelope.path("candidates").elements(); it.hasNext();) {
      validateBindingRow(it.next(), scenarioDirectory, "candidates", candidateFields,
          Set.of("id", "candidateType", "kind"), candidateTextualFields);
    }
    for (Iterator<JsonNode> it = envelope.path("resolvedBindings").elements(); it.hasNext();) {
      validateBindingRow(it.next(), scenarioDirectory, "resolvedBindings", bindingFields,
          Set.of("id", "injectionOwner", "injectionType", "candidateId"),
          bindingTextualFields);
    }
  }

  /** Fail-loud row check: unknown fields, missing required fields, and wrong field TYPES all throw. */
  private static void validateBindingRow(JsonNode row, Path scenarioDirectory,
      String listField, Set<String> allowedFields, Set<String> requiredFields,
      Set<String> textualFields) {
    rejectUnknownFields(row, scenarioDirectory,
        "frameworkBindingMetadata." + listField + " row", allowedFields);
    for (String required : requiredFields) {
      requireField(row, scenarioDirectory,
          "frameworkBindingMetadata." + listField + " row", required);
    }
    // Type discipline (review finding 5): a mistyped boolean silently
    // becomes false via asBoolean, flipping a G-cell's arm invisibly.
    String rowLabel = "frameworkBindingMetadata." + listField + " row";
    for (String booleanField : new String[] {"active", "selected",
        "alternative", "primary"}) {
      JsonNode value = row.path(booleanField);
      if (!value.isMissingNode() && !value.isNull() && !value.isBoolean()) {
        throw new IllegalStateException("invalid sidecar " + scenarioDirectory
            + ": " + rowLabel + " field '" + booleanField + "' must be a boolean, got "
            + value.getNodeType());
      }
    }
    // Textual discipline (CodeRabbit PR #271, PLAN-271): asText() silently
    // coerces a JSON number/boolean/null into its string form, so a mistyped
    // field would flow into the AnalysisContext binding records invisibly.
    for (String textualField : textualFields) {
      JsonNode value = row.path(textualField);
      if (!value.isMissingNode() && !value.isNull() && !value.isTextual()) {
        throw new IllegalStateException("invalid sidecar " + scenarioDirectory
            + ": " + rowLabel + " field '" + textualField + "' must be textual, got "
            + value.getNodeType());
      }
    }
    for (String listField2 : new String[] {"contracts", "qualifiers",
        "profiles", "conditions"}) {
      JsonNode value = row.path(listField2);
      if (!value.isMissingNode() && !value.isArray()) {
        throw new IllegalStateException("invalid sidecar " + scenarioDirectory
            + ": " + rowLabel + " field '" + listField2 + "' must be an array, got "
            + value.getNodeType());
      }
      // On resolvedBindings rows this element check only ever sees
      // 'qualifiers' in practice: contracts/profiles/conditions are absent
      // from the resolvedBindings allowlist, so rejectUnknownFields fires
      // first. The loop stays uniform over the four fields for shape.
      if (value.isArray()) {
        for (int i = 0; i < value.size(); i++) {
          JsonNode element = value.get(i);
          if (!element.isTextual()) {
            throw new IllegalStateException("invalid sidecar " + scenarioDirectory
                + ": " + rowLabel + " field '" + listField2 + "' element [" + i
                + "] must be textual, got " + element.getNodeType());
          }
        }
      }
    }
    JsonNode parameterIndex = row.path("parameterIndex");
    if (!parameterIndex.isMissingNode() && !parameterIndex.isNull()
        && !parameterIndex.isInt()) {
      throw new IllegalStateException("invalid sidecar " + scenarioDirectory
          + ": " + rowLabel + " field 'parameterIndex' must be an integer, got "
          + parameterIndex.getNodeType());
    }
  }

  /**
   * The context kind this scenario's {@link AnalysisContext} is built from:
   * {@code service-loader} adds the services framework metadata; {@code
   * plain} (the default) builds the minimal production-scope context;
   * {@code generated} adds (or omits) the generated source root per
   * {@link #includeGeneratedRoot}; {@code scoped} selects the analysis
   * scope per {@link #contextScope}.
   */
  String contextKind() {
    return contextKind;
  }

  /**
   * Whether the {@code generated} context kind declares the generated
   * source root (the included leg) or omits it (the excluded leg).
   */
  boolean includeGeneratedRoot() {
    return includeGeneratedRoot;
  }

  /**
   * The {@code scoped} context kind's analysis scope ({@code PRODUCTION} or
   * {@code TEST}); the paired legs filter the declared source roots by
   * strict scope equality.
   */
  AnalysisContext.Scope contextScope() {
    return AnalysisContext.Scope.valueOf(contextScope);
  }

  /**
   * The sidecar-carried bare binding metadata envelope for the
   * {@code spring-binding-metadata} context kind ({@code null} when the
   * scenario declares none — the control leg).
   */
  JsonNode frameworkBindingMetadata() {
    return frameworkBindingMetadata;
  }

  /** Asserts the emitted facts satisfy every pinned expectation. */
  void assertMatches(SemanticCallFacts facts) {
    List<SemanticCallFacts.Fact> emitted = new ArrayList<>(facts.providerFacts());
    emitted.addAll(facts.frameworkFacts());
    for (ExpectedFact expected : expectedFacts) {
      List<SemanticCallFacts.Fact> candidates = emitted.stream()
          .filter(expected::matchesFact)
          .toList();
      assertFalse(candidates.isEmpty(), () -> scenarioId + ": no emitted fact matches "
          + expected + " — emitted: " + emitted);
      assertTrue(candidates.stream().allMatch(expected::matchesEvidence), () ->
          scenarioId + ": fact matching " + expected
              + " lacks the pinned evidence — emitted: " + emitted);
    }
    for (ExpectedAbsent absent : expectedAbsent) {
      List<SemanticCallFacts.Fact> violations = emitted.stream()
          .filter(absent::violates)
          .toList();
      assertTrue(violations.isEmpty(), () -> scenarioId + ": expected-absent fact is emitted: "
          + violations);
    }
    for (ExpectedDiagnostic expected : expectedDiagnostics) {
      assertTrue(facts.diagnostics().stream().anyMatch(expected::matches), () ->
          scenarioId + ": no emitted diagnostic matches " + expected
          + " — emitted: " + facts.diagnostics());
    }
  }

  JsonNode provenance() {
    return provenance;
  }

  private static final class ExpectedFact {
    private final String relationshipType;
    private final String caller;
    private final String callee;
    private final SemanticCallFacts.Certainty certainty;
    private final SemanticCallFacts.Status status;
    private final List<ExpectedEvidence> evidence;

    private ExpectedFact(String relationshipType, String caller, String callee,
        SemanticCallFacts.Certainty certainty, SemanticCallFacts.Status status,
        List<ExpectedEvidence> evidence) {
      this.relationshipType = relationshipType;
      this.caller = caller;
      this.callee = callee;
      this.certainty = certainty;
      this.status = status;
      this.evidence = evidence;
    }

    static ExpectedFact parse(JsonNode node, Path scenarioDirectory) {
      rejectUnknownFields(node, scenarioDirectory, "expectedFact",
          Set.of("relationshipType", "caller", "callee", "certainty", "status", "evidence"));
      requireField(node, scenarioDirectory, "expectedFact", "callee");
      requireField(node, scenarioDirectory, "expectedFact", "certainty");
      JsonNode evidenceRows = node.path("evidence");
      if (!evidenceRows.isMissingNode() && !evidenceRows.isNull()
          && !evidenceRows.isArray()) {
        throw new IllegalStateException("invalid sidecar " + scenarioDirectory
            + ": expectedFact field 'evidence' must be an array, got "
            + evidenceRows.getNodeType());
      }
      List<ExpectedEvidence> evidence = new ArrayList<>();
      for (Iterator<JsonNode> it = evidenceRows.elements(); it.hasNext();) {
        evidence.add(ExpectedEvidence.parse(it.next(), scenarioDirectory));
      }
      return new ExpectedFact(
          requiredText(node, "relationshipType", scenarioDirectory, "expectedFact"),
          optionalText(node, "caller", scenarioDirectory, "expectedFact"),
          optionalText(node, "callee", scenarioDirectory, "expectedFact"),
          node.hasNonNull("certainty")
              ? SemanticCallFacts.Certainty.valueOf(node.path("certainty").asText()) : null,
          node.hasNonNull("status")
              ? SemanticCallFacts.Status.valueOf(node.path("status").asText()) : null,
          evidence);
    }

    boolean matchesFact(SemanticCallFacts.Fact fact) {
      return fact.relationshipType().equals(relationshipType)
          && (caller == null || caller.equals(fact.caller()))
          && (callee == null || callee.equals(fact.callee()))
          && (certainty == null || certainty == fact.certainty())
          && (status == null || status == fact.status());
    }

    boolean matchesEvidence(SemanticCallFacts.Fact fact) {
      for (ExpectedEvidence expected : evidence) {
        if (!fact.evidence().stream().anyMatch(expected::matches)) {
          return false;
        }
      }
      return true;
    }

    @Override
    public String toString() {
      return "expectedFact{" + relationshipType + " " + caller + " -> " + callee
          + (certainty == null ? "" : " " + certainty)
          + (status == null ? "" : "/" + status) + "}";
    }
  }

  private static final class ExpectedEvidence {
    private final String kind;
    private final String path;
    private final Map<String, String> attributes;

    private ExpectedEvidence(String kind, String path, Map<String, String> attributes) {
      this.kind = kind;
      this.path = path;
      this.attributes = attributes;
    }

    static ExpectedEvidence parse(JsonNode node, Path scenarioDirectory) {
      rejectUnknownFields(node, scenarioDirectory, "evidence",
          Set.of("kind", "path", "attributes"));
      requireField(node, scenarioDirectory, "evidence", "kind");
      Map<String, String> attributes = new java.util.LinkedHashMap<>();
      JsonNode attributeRows = node.path("attributes");
      if (!attributeRows.isMissingNode() && !attributeRows.isNull()
          && !attributeRows.isObject()) {
        throw new IllegalStateException("invalid sidecar " + scenarioDirectory
            + ": evidence field 'attributes' must be an object, got "
            + attributeRows.getNodeType());
      }
      // Textual discipline (PLAN-271-review): a coerced attribute value
      // ("2" from 2) can false-match a "2" attribute on the fact side;
      // keys are strings by JSON construction (a typo'd key fails loud
      // in matches()).
      attributeRows.fields().forEachRemaining(entry -> {
        JsonNode value = entry.getValue();
        if (!value.isTextual()) {
          throw new IllegalStateException("invalid sidecar " + scenarioDirectory
              + ": evidence field '" + entry.getKey() + "' must be textual, got "
              + value.getNodeType());
        }
        attributes.put(entry.getKey(), value.asText());
      });
      return new ExpectedEvidence(
          requiredText(node, "kind", scenarioDirectory, "evidence"),
          optionalText(node, "path", scenarioDirectory, "evidence"), attributes);
    }

    boolean matches(SemanticCallFacts.Evidence item) {
      if (!item.kind().equals(kind)) {
        return false;
      }
      if (path != null && !path.equals(item.path())) {
        return false;
      }
      for (Map.Entry<String, String> pinned : attributes.entrySet()) {
        if (!pinned.getValue().equals(item.attributes().get(pinned.getKey()))) {
          return false;
        }
      }
      return true;
    }
  }

  /**
   * One absence expectation. Without {@code caller}: the shape is
   * relationshipType + callee (either may pin) and ANY matching fact
   * violates (full absence). With {@code caller}: additionally no fact
   * with that caller identity may exist for the pinned callee — the
   * no-fabrication pin when another mechanism legitimately emits a fact
   * for the SAME callee (e.g. TransactionalEventListener vs the
   * suffix-overlapping EventListener). {@code certainty}, when present,
   * must be DEFINITE and only a DEFINITE fact violates — see
   * {@link #violates(SemanticCallFacts.Fact)}.
   */
  private static final class ExpectedAbsent {
    private final String relationshipType;
    private final String callee;
    private final String caller;
    private final SemanticCallFacts.Certainty certaintyOrNull;

    private ExpectedAbsent(String relationshipType, String callee, String caller,
        SemanticCallFacts.Certainty certaintyOrNull) {
      this.relationshipType = relationshipType;
      this.callee = callee;
      this.caller = caller;
      this.certaintyOrNull = certaintyOrNull;
    }

    static ExpectedAbsent parse(JsonNode node, Path scenarioDirectory) {
      rejectUnknownFields(node, scenarioDirectory, "expectedAbsent",
          Set.of("relationshipType", "callee", "certainty", "caller"));
      SemanticCallFacts.Certainty certainty = null;
      if (node.hasNonNull("certainty")) {
        certainty = SemanticCallFacts.Certainty.valueOf(node.path("certainty").asText());
        if (certainty != SemanticCallFacts.Certainty.DEFINITE) {
          throw new IllegalStateException("invalid sidecar " + scenarioDirectory
              + ": expectedAbsent certainty must be DEFINITE only (the false-DEFINITE guard);"
              + " omit certainty for full absence — got " + certainty);
        }
      }
      return new ExpectedAbsent(
          requiredText(node, "relationshipType", scenarioDirectory, "expectedAbsent"),
          optionalText(node, "callee", scenarioDirectory, "expectedAbsent"),
          optionalText(node, "caller", scenarioDirectory, "expectedAbsent"),
          certainty);
    }

    /** True when the emitted fact violates the absence expectation. */
    boolean violates(SemanticCallFacts.Fact fact) {
      boolean matchesShape = fact.relationshipType().equals(relationshipType)
          && (callee == null || callee.equals(fact.callee()))
          && (caller == null || caller.equals(fact.caller()));
      if (!matchesShape) {
        return false;
      }
      // Without certainty: full absence — any matching fact violates.
      // With DEFINITE: only a DEFINITE fact violates (weaker certainty passes).
      return certaintyOrNull == null || fact.certainty() == certaintyOrNull;
    }

    @Override
    public String toString() {
      return "expectedAbsent{" + relationshipType + " " + callee
          + (caller == null ? "" : " caller=" + caller) + "}";
    }
  }


  /**
   * One expected scan-global diagnostic (issue #154): {@code code} is
   * required; {@code path} and {@code detail} are optional exact matches
   * against the emitted {@link SemanticCallFacts#diagnostics()} entries.
   */
  private static final class ExpectedDiagnostic {
    private final String code;
    private final String path;
    private final String detail;

    private ExpectedDiagnostic(String code, String path, String detail) {
      this.code = code;
      this.path = path;
      this.detail = detail;
    }

    static ExpectedDiagnostic parse(JsonNode node, Path scenarioDirectory) {
      rejectUnknownFields(node, scenarioDirectory, "expectedDiagnostic",
          Set.of("code", "path", "detail"));
      requireField(node, scenarioDirectory, "expectedDiagnostic", "code");
      return new ExpectedDiagnostic(
          requiredText(node, "code", scenarioDirectory, "expectedDiagnostic"),
          optionalText(node, "path", scenarioDirectory, "expectedDiagnostic"),
          optionalText(node, "detail", scenarioDirectory, "expectedDiagnostic"));
    }

    boolean matches(SemanticCallFacts.Diagnostic diagnostic) {
      return diagnostic.code().equals(code)
          && (path == null || path.equals(diagnostic.path()))
          && (detail == null || detail.equals(diagnostic.detail()));
    }

    @Override
    public String toString() {
      return "expectedDiagnostic{" + code
          + (path == null ? "" : " " + path)
          + (detail == null ? "" : " " + detail) + "}";
    }
  }

  /** Rejects fields outside the allowlist — a mistyped key must fail loudly. */
  private static void rejectUnknownFields(JsonNode node, Path scenarioDirectory,
      String entryKind, Set<String> allowed) {
    node.fieldNames().forEachRemaining(field -> {
      if (!allowed.contains(field)) {
        throw new IllegalStateException("invalid sidecar " + scenarioDirectory
            + ": unknown " + entryKind + " field '" + field + "' (allowed: " + allowed + ")");
      }
    });
  }

  /** Requires a field — an entry missing it must fail loudly, not match loosely. */
  private static void requireField(JsonNode node, Path scenarioDirectory,
      String entryKind, String field) {
    if (!node.hasNonNull(field)) {
      throw new IllegalStateException("invalid sidecar " + scenarioDirectory
          + ": " + entryKind + " entry is missing required field '" + field + "'");
    }
  }

  private static String requiredText(JsonNode node, String field, Path scenarioDirectory,
      String entryKind) {
    if (!node.hasNonNull(field)) {
      throw new IllegalStateException("invalid sidecar " + scenarioDirectory
          + ": " + entryKind + " entry is missing required field '" + field + "'");
    }
    return textualOrNull(node, field, scenarioDirectory, entryKind);
  }

  private static String optionalText(JsonNode node, String field, Path scenarioDirectory,
      String entryKind) {
    return textualOrNull(node, field, scenarioDirectory, entryKind);
  }

  /**
   * Textual discipline for the assertion-entry readers (PLAN-271-review,
   * the CodeRabbit PR #271 finding's class): {@code asText()} silently
   * coerces a JSON number/boolean/object into its string form, so a
   * mistyped field would flow into the entry (or, worse, match nothing
   * and pass vacuously). Missing and JSON-null stay null — the nullable
   * rules are preserved.
   */
  private static String textualOrNull(JsonNode node, String field, Path scenarioDirectory,
      String entryKind) {
    JsonNode value = node.path(field);
    if (value.isMissingNode() || value.isNull()) {
      return null;
    }
    if (!value.isTextual()) {
      throw new IllegalStateException("invalid sidecar " + scenarioDirectory
          + ": " + entryKind + " field '" + field + "' must be textual, got "
          + value.getNodeType());
    }
    return value.asText();
  }
}
