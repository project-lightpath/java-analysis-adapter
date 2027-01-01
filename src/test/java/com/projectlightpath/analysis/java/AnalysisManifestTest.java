package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The adapter-owned analysis manifest dialect (issue #83 scope
 * extension): RFE-shaped R1 symbol records, ingested from a
 * file, mapped onto the join's AttestationSymbol triple. The dialect is
 * ours until the RFE is approved; the alignment surface is this loader
 * alone.
 */
class AnalysisManifestTest {
  @TempDir Path temp;

  private static final String DESC_SAVE = "(Ljava/lang/Object;)Ljava/lang/Object;";

  // ------------------------------------------------------------------
  // Loader and dialect validation
  // ------------------------------------------------------------------

  /** M1: a full R1-shaped record loads and maps onto the join triple. */
  @Test
  void r1RecordLoadsAndMapsOntoTheJoinTriple() throws IOException {
    AnalysisManifest manifest = AnalysisManifest.load(write("""
        {
          "schemaVersion": "0.1.0",
          "symbols": [
            {
              "kind": "method",
              "className": "org.springframework.data.jpa.repository.support.SimpleJpaRepository",
              "methodName": "save",
              "descriptor": "(Ljava/lang/Object;)Ljava/lang/Object;",
              "language": "java",
              "relationship": "directly_affected_public_api"
            }
          ]
        }
        """));

    assertEquals(1, manifest.symbols().size());
    AnalysisManifest.Symbol symbol = manifest.symbols().get(0);
    assertEquals("method", symbol.kind());
    assertEquals("directly_affected_public_api", symbol.relationship());
    AttestationSymbol triple = symbol.toAttestationSymbol();
    assertEquals(
        "org.springframework.data.jpa.repository.support.SimpleJpaRepository#save",
        triple.displayName());
    assertEquals(DESC_SAVE, triple.descriptor());
  }

  /** M2: language and descriptor are optional (Java-profile-inferable / conditional). */
  @Test
  void languageAndDescriptorAreOptional() throws IOException {
    AnalysisManifest manifest = AnalysisManifest.load(write("""
        {
          "symbols": [
            {
              "kind": "method",
              "className": "demo.Handler",
              "methodName": "create",
              "relationship": "public_entry_point"
            }
          ]
        }
        """));

    AttestationSymbol triple = manifest.symbols().get(0).toAttestationSymbol();
    assertEquals("demo.Handler#create", triple.displayName());
    assertEquals(null, triple.descriptor());
  }

  /** M3: both R1 relationships are accepted; anything else — including absent — is rejected. */
  @Test
  void bothR1RelationshipsAreAcceptedOthersRejected() throws IOException {
    AnalysisManifest.load(write("""
        {
          "symbols": [
            { "kind": "method", "className": "demo.A", "methodName": "m",
              "relationship": "directly_affected_public_api" },
            { "kind": "method", "className": "demo.B", "methodName": "m",
              "relationship": "public_entry_point" }
          ]
        }
        """));

    assertThrows(IllegalArgumentException.class, () -> AnalysisManifest.load(write("""
        {
          "symbols": [
            { "kind": "method", "className": "demo.A", "methodName": "m",
              "relationship": "unaffected" }
          ]
        }
        """)));
    // A missing or explicit-null relationship must produce the validation
    // error, never an NPE from the Set.of lookup (CodeRabbit round 2).
    assertThrows(IllegalArgumentException.class, () -> AnalysisManifest.load(write("""
        {
          "symbols": [
            { "kind": "method", "className": "demo.A", "methodName": "m" }
          ]
        }
        """)));
    assertThrows(IllegalArgumentException.class, () -> AnalysisManifest.load(write("""
        {
          "symbols": [
            { "kind": "method", "className": "demo.A", "methodName": "m",
              "relationship": null }
          ]
        }
        """)));
  }

  /** M4: kind must be a method — class-level symbols are not a join target. */
  @Test
  void nonMethodKindsAreRejected() throws IOException {
    IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
        () -> AnalysisManifest.load(write("""
            {
              "symbols": [
                { "kind": "class", "className": "demo.A", "methodName": "m",
                  "relationship": "directly_affected_public_api" }
              ]
            }
            """)));
    assertTrue(error.getMessage().contains("kind"), error.getMessage());
  }

  /** M5: only Java is analyzed; other languages are rejected, not silently joined. */
  @Test
  void nonJavaLanguagesAreRejected() throws IOException {
    IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
        () -> AnalysisManifest.load(write("""
            {
              "symbols": [
                { "kind": "method", "className": "demo.A", "methodName": "m",
                  "language": "python", "relationship": "directly_affected_public_api" }
              ]
            }
            """)));
    assertTrue(error.getMessage().contains("language"), error.getMessage());
  }

  /** M6: an empty symbol set is rejected — never read as "nothing affected". */
  @Test
  void emptySymbolSetsAreRejected() throws IOException {
    IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
        () -> AnalysisManifest.load(write("{ \"symbols\": [] }")));
    assertTrue(
        error.getMessage().contains("analysis manifest must carry at least one symbol"),
        error.getMessage());
  }

  /** M7: symbol identity validation mirrors AttestationSymbol's grammar guards. */
  @Test
  void symbolIdentityValidationIsShared() throws IOException {
    assertThrows(IllegalArgumentException.class, () -> AnalysisManifest.load(write("""
        {
          "symbols": [
            { "kind": "method", "className": "demo#A", "methodName": "m",
              "relationship": "directly_affected_public_api" }
          ]
        }
        """)));
  }

  /** M8: the manifest-level analysis is deterministic across equal facts. */
  @Test
  void manifestAnalysisIsDeterministic() throws IOException {
    AnalysisManifest manifest = AnalysisManifest.load(write("""
        {
          "symbols": [
            { "kind": "method", "className": "demo.X", "methodName": "save",
              "descriptor": "(I)V", "relationship": "directly_affected_public_api" },
            { "kind": "method", "className": "demo.X", "methodName": "save",
              "relationship": "public_entry_point" }
          ]
        }
        """));
    SemanticCallFacts facts = new SemanticCallFacts(
        context(),
        List.of(provider("p1", "demo.Caller#m", "demo.X#save", "invokes",
            SemanticCallFacts.Certainty.DEFINITE, "(I)V", null)),
        List.<SemanticCallFacts.Fact>of(),
        List.of());

    String first = AttestationReverseChainJsonWriter.toJson(
        AnalysisManifestAnalysis.analyze(facts, manifest));
    String second = AttestationReverseChainJsonWriter.toJson(
        AnalysisManifestAnalysis.analyze(facts, manifest));
    assertEquals(first, second);
    assertTrue(first.contains("results"), first);
  }

  /** M9: a constructor symbol with an explicit java language loads (issue #295). */
  @Test
  void constructorKindIsAcceptedForJava() throws IOException {
    AnalysisManifest manifest = AnalysisManifest.load(write("""
        {
          "symbols": [
            { "kind": "constructor", "className": "org.yaml.snakeyaml.Yaml",
              "methodName": "<init>", "descriptor": "()V",
              "language": "java", "relationship": "public_entry_point" }
          ]
        }
        """));

    assertEquals(1, manifest.symbols().size());
    assertEquals("constructor", manifest.symbols().get(0).kind());
    AttestationSymbol triple = manifest.symbols().get(0).toAttestationSymbol();
    assertEquals("org.yaml.snakeyaml.Yaml#<init>", triple.displayName());
    assertEquals("()V", triple.descriptor());
  }

  /** M10: the constructor kind also loads under the defaulted language (no language field). */
  @Test
  void constructorKindIsAcceptedWithDefaultedLanguage() throws IOException {
    AnalysisManifest manifest = AnalysisManifest.load(write("""
        {
          "symbols": [
            { "kind": "constructor", "className": "org.yaml.snakeyaml.Yaml",
              "methodName": "<init>", "descriptor": "()V",
              "relationship": "public_entry_point" }
          ]
        }
        """));

    assertEquals("constructor", manifest.symbols().get(0).kind());
  }

  /**
   * M11: a kind outside the effective language profile is rejected with an
   * error naming the profile, its vocabulary, and the offending value.
   */
  @Test
  void foreignKindIsRejectedNamingTheProfileAndVocabulary() {
    IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
        () -> AnalysisManifest.load(write("""
            {
              "symbols": [
                { "kind": "function", "className": "demo.A", "methodName": "m",
                  "language": "java", "relationship": "directly_affected_public_api" }
              ]
            }
            """)));
    assertTrue(error.getMessage().contains("java"), error.getMessage());
    assertTrue(error.getMessage().contains("method"), error.getMessage());
    assertTrue(error.getMessage().contains("constructor"), error.getMessage());
    assertTrue(error.getMessage().contains("function"), error.getMessage());
  }

  /** M12: a class-level kind stays rejected under the same profile-scoped error. */
  @Test
  void classKindStaysRejectedUnderTheProfileVocabulary() {
    IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
        () -> AnalysisManifest.load(write("""
            {
              "symbols": [
                { "kind": "class", "className": "demo.A", "methodName": "m",
                  "language": "java", "relationship": "directly_affected_public_api" }
              ]
            }
            """)));
    assertTrue(error.getMessage().contains("java"), error.getMessage());
    assertTrue(error.getMessage().contains("method"), error.getMessage());
    assertTrue(error.getMessage().contains("constructor"), error.getMessage());
    assertTrue(error.getMessage().contains("class"), error.getMessage());
  }

  /**
   * M13: with an invalid language AND a foreign kind, the LANGUAGE check
   * fires first — the error text is the language guard's distinctive
   * message, not the kind vocabulary's. Doubly-invalid input is what pins
   * the ordering: a single-invalid input would reject under either order.
   */
  @Test
  void languageCheckFiresBeforeTheKindVocabulary() {
    IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
        () -> AnalysisManifest.load(write("""
            {
              "symbols": [
                { "kind": "function", "className": "demo.A", "methodName": "m",
                  "language": "python", "relationship": "directly_affected_public_api" }
              ]
            }
            """)));
    assertTrue(
        error.getMessage().contains("attestation symbol language must be 'java'"),
        error.getMessage());
  }

  /** M14: a null kind is a validation error, never an NPE from the vocabulary lookup. */
  @Test
  void nullKindIsAValidationErrorNotAnNpe() {
    IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
        () -> AnalysisManifest.load(write("""
            {
              "symbols": [
                { "kind": null, "className": "demo.A", "methodName": "m",
                  "relationship": "directly_affected_public_api" }
              ]
            }
            """)));
    assertTrue(error.getMessage().contains("kind"), error.getMessage());
  }

  /**
   * M15: a python-only kind is rejected under the DEFAULTED language too —
   * the vocabulary is profile-scoped, not global (acceptance bullet 4).
   */
  @Test
  void foreignKindIsRejectedUnderTheDefaultedLanguage() {
    IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
        () -> AnalysisManifest.load(write("""
            {
              "symbols": [
                { "kind": "function", "className": "demo.A", "methodName": "m",
                  "relationship": "directly_affected_public_api" }
              ]
            }
            """)));
    assertTrue(error.getMessage().contains("java"), error.getMessage());
    assertTrue(error.getMessage().contains("function"), error.getMessage());
  }

  /** M16: boundary kind values — empty and case variants — are vocabulary misses. */
  @Test
  void boundaryKindValuesAreRejected() {
    for (String kind : new String[] {"", "Method", "CONSTRUCTOR"}) {
      IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
          () -> AnalysisManifest.load(write("""
              {
                "symbols": [
                  { "kind": "%s", "className": "demo.A", "methodName": "m",
                    "language": "java",
                    "relationship": "directly_affected_public_api" }
                ]
              }
              """.formatted(kind))));
      assertTrue(error.getMessage().contains("kind"), error.getMessage());
    }
  }

  // ------------------------------------------------------------------
  // Helpers
  // ------------------------------------------------------------------

  private AnalysisContext context() {
    return AnalysisContext.builder()
        .id("attestation-manifest-test")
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

  private SemanticCallFacts.Fact provider(
      String id,
      String caller,
      String callee,
      String relationshipType,
      SemanticCallFacts.Certainty certainty,
      String calleeSignature,
      String callerSignature) {
    java.util.Map<String, String> attributes = new java.util.LinkedHashMap<>();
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

  private Path write(String content) throws IOException {
    // Unique name without the clock (#491): createTempFile guarantees
    // uniqueness where the former nanoTime scheme could collide on
    // coarse clocks (write() runs four times in one cell).
    Path target = Files.createTempFile(temp, "manifest-", ".json");
    Files.writeString(target, content);
    return target;
  }
}
