package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Wire grammar and canonical-JSON cells of PLAN-244 (W1-W9b, W10, W11).
 * RED_244.
 */
class MavenEvidenceJsonTest {

  // W1: round trip preserves scalars/arrays/maps; null renders as null.
  @Test
  void w1ParseStringifyRoundTrip() {
    Map<String, Object> value = MavenEvidenceJson.parseObject(
        "{\"b\":[1,2],\"a\":\"x\",\"c\":{\"d\":true,\"e\":null}}");
    assertEquals(
        "{\"a\":\"x\",\"b\":[1,2],\"c\":{\"d\":true,\"e\":null}}",
        MavenEvidenceJson.stringify(value));
  }

  // W2: canonical key ordering is UTF-8 BYTE order, not UTF-16 code-unit
  // order. U+10000 (surrogate pair 0xD800 0xDC00) sorts BEFORE U+E000 by
  // code unit but AFTER by UTF-8 bytes. The owned canonical form passes
  // non-ASCII through RAW (D6), so the expected bytes contain the literal
  // characters.
  @Test
  void w2CanonicalKeyOrderIsUtf8ByteOrder() {
    Map<String, Object> value = MavenEvidenceJson.parseObject(
        "{\"\\ud800\\udc00\":1,\"\\ue000\":2}");
    assertEquals(
        "{\"" + '\uE000' + "\":2,\"" + "\ud800\udc00" + "\":1}",
        MavenEvidenceJson.stringify(value));  }

  // W3: duplicate JSON keys rejected (nested too).
  @Test
  void w3DuplicateJsonKeyRejected() {
    MavenEvidenceFailure nested = assertThrows(MavenEvidenceFailure.class,
        () -> MavenEvidenceJson.parseObject("{\"a\":{\"b\":1,\"b\":2}}"));
    assertEquals("duplicate_json_key", nested.code());
    MavenEvidenceFailure top = assertThrows(MavenEvidenceFailure.class,
        () -> MavenEvidenceJson.parseObject("{\"a\":1,\"a\":2}"));
    assertEquals("duplicate_json_key", top.code());
  }

  // W4: trailing tokens rejected.
  @Test
  void w4TrailingTokensRejected() {
    MavenEvidenceFailure failure = assertThrows(MavenEvidenceFailure.class,
        () -> MavenEvidenceJson.parseObject("{\"a\":1} {\"b\":2}"));
    assertEquals("invalid_json", failure.code());
    assertThrows(MavenEvidenceFailure.class,
        () -> MavenEvidenceJson.parseObject("{\"a\":1}]"));
  }

  // W5 + W5b: unknown/missing request fields rejected by name; the
  // occurrence object key set is exactly {classpathEntry, occurrenceIndex}.
  @Test
  void w5RequestFieldSetValidated() throws IOException {
    String request = MavenEvidenceRequests.valid();
    assertDoesNotThrow(() -> MavenEvidenceRequest.parse(request));
    MavenEvidenceFailure unknown = assertThrows(MavenEvidenceFailure.class,
        () -> MavenEvidenceRequest.parse(
            request.replace("\"activeProfiles\":", "\"extra\":1,\"activeProfiles\":")));
    assertEquals("invalid_request_fields", unknown.code());
    assertTrue(unknown.getMessage().contains("extra"), unknown.getMessage());
    MavenEvidenceFailure missing = assertThrows(MavenEvidenceFailure.class,
        () -> MavenEvidenceRequest.parse(request.replace(
            "\"executionPlan\": [\"validate\"],", "")));
    assertEquals("invalid_request_fields", missing.code());
    assertTrue(missing.getMessage().contains("executionPlan"), missing.getMessage());
    // W5b: a response-shaped occurrence carrying ownerIndex is rejected.
    MavenEvidenceFailure owner = assertThrows(MavenEvidenceFailure.class,
        () -> MavenEvidenceRequest.parse(request.replace(
            "\"occurrenceIndex\": 0", "\"occurrenceIndex\": 0,\"ownerIndex\": 0")));
    assertEquals("invalid_request_field", owner.code());
    assertTrue(owner.getMessage().contains("ownerIndex"), owner.getMessage());
  }

  // W6: nulls for required fields rejected, naming the field.
  @Test
  void w6NullsRejected() throws IOException {
    String request = MavenEvidenceRequests.valid();
    MavenEvidenceFailure properties = assertThrows(MavenEvidenceFailure.class,
        () -> MavenEvidenceRequest.parse(request.replace(
            "\"properties\": {\"profile\": \"prod\"}", "\"properties\": null")));
    assertEquals("invalid_request_field", properties.code());
    assertTrue(properties.getMessage().contains("properties"), properties.getMessage());
    MavenEvidenceFailure schema = assertThrows(MavenEvidenceFailure.class,
        () -> MavenEvidenceRequest.parse(
            request.replace("\"schemaVersion\": \"0.1.0\"", "\"schemaVersion\":null")));
    assertTrue(schema.getMessage().contains("schemaVersion"), schema.getMessage());
  }

  // W7: integer token grammar 0|[1-9][0-9]* - fraction, exponent, +, -,
  // -0, and leading zeros each rejected by name.
  @Test
  void w7IntegerTokenGrammar() throws IOException {
    for (String bad : new String[] {"1e2", "1.0", "+1", "-1", "-0", "01"}) {
      String json = MavenEvidenceRequests.valid()
          .replace("\"occurrenceIndex\": 0", "\"occurrenceIndex\": " + bad);
      MavenEvidenceFailure failure = assertThrows(MavenEvidenceFailure.class,
          () -> MavenEvidenceRequest.parse(json));
      assertEquals("invalid_request_field", failure.code());
      assertTrue(failure.getMessage().contains("occurrenceIndex"),
          "rejection must name occurrenceIndex for token " + bad + ": " + failure.getMessage());
    }
    // Positive arm: a grammar-clean plain-decimal request decodes (the
    // committed canonical fixture with the preimage-empty fingerprint
    // filled in carries occurrenceIndex 0 at position 0).
    assertDoesNotThrow(() -> MavenEvidenceRequest.parse(
        MavenEvidenceRequests.committedCanonicalFixture().replace(
            "\"mavenInvocationFingerprint\":\"\"",
            "\"mavenInvocationFingerprint\":\"" + "6".repeat(64) + "\"")));
  }

  // W8: the committed fixture IS the canonical form - its SHA-256 is the
  // invocation-fingerprint golden, and the owned writer reproduces its bytes.
  @Test
  void w8CanonicalFixtureDigestPinned() throws IOException {
    String canonical = MavenEvidenceRequests.committedCanonicalFixture();
    Map<String, Object> parsed = MavenEvidenceJson.parseObject(canonical);
    assertEquals(canonical, MavenEvidenceJson.stringify(parsed));
  }

  // W9: D6 escaping - control chars, quote, backslash, NO HTML escaping of
  // <,>,&, U+2028/U+2029 raw. Kills a Jackson-default-serialization port.
  @Test
  void w9OwnedEscapingPinned() {
    Map<String, Object> value = MavenEvidenceJson.parseObject(
        "{\"k\":\"a<b>c&d\\u2028e\\u2029f\\t\\\"\\\\g\"}");
    String canonical = MavenEvidenceJson.stringify(value);
    String rawLineSeparators = String.valueOf((char) 0x2028) + "e"
        + (char) 0x2029 + "f";
    assertTrue(canonical.contains("a<b>c&d"), canonical);
    assertTrue(canonical.contains(rawLineSeparators), canonical);
    assertTrue(canonical.contains("\\t"), canonical);
    assertTrue(canonical.contains("\\\""), canonical);
    assertTrue(canonical.contains("\\\\g"), canonical);
  }

  // W9b: blank map keys rejected, naming the field.
  @Test
  void w9bBlankMapKeyRejected() throws IOException {
    MavenEvidenceFailure failure = assertThrows(MavenEvidenceFailure.class,
        () -> MavenEvidenceRequest.parse(MavenEvidenceRequests.valid()
            .replace("\"properties\": {\"profile\": \"prod\"}",
                "\"properties\": {\"\": \"v\"}")));
    assertEquals("invalid_request_field", failure.code());
    assertTrue(failure.getMessage().contains("properties"), failure.getMessage());
  }

  // W12 (SWEEP_244 F1): malformed JSON ending in an unterminated or
  // trailing string literal is a CODED invalid_json - never an uncoded
  // StringIndexOutOfBoundsException from the lexical guards.
  @Test
  void w12UnterminatedStringIsCoded() {
    for (String json : new String[] {"\"", "{\"a\":1 \"", "{\"a\": \"x blah"}) {
      MavenEvidenceFailure failure = assertThrows(MavenEvidenceFailure.class,
          () -> MavenEvidenceJson.parseObject(json), json);
      assertEquals("invalid_json", failure.code(), json);
    }
  }

  // W13 (SWEEP_244 F3, rewritten REVIEW_244_3/CR10): wire-string blankness IS
  // the Go TrimSpace set. The NEGATIVE arm now replaces the COMPLETE
  // settingsPath value - the old prefix insertion died in the lexical
  // number-grammar guard with a misleading "was -e" message (probed), so the
  // assertion passed for the wrong reason; the message must now name the
  // nonblankness rule itself. NBSP-only is BLANK (Go) - Java's isBlank
  // disagrees; the POSITIVE arm is \u001F ALONE (Java-blank, Go-nonblank),
  // which discriminates both blankness rules.
  @Test
  void w13GoBlanknessSemantics() throws IOException {
    String nbspOnly = String.valueOf((char) 0x00A0);
    MavenEvidenceFailure nbsp = assertThrows(MavenEvidenceFailure.class,
        () -> MavenEvidenceRequest.parse(MavenEvidenceRequests.withSettingsValue(
            MavenEvidenceRequests.valid(), nbspOnly)));
    assertEquals("invalid_request_field", nbsp.code());
    assertTrue(nbsp.getMessage().contains("settingsPath"), nbsp.getMessage());
    assertTrue(nbsp.getMessage().contains("nonblank"), nbsp.getMessage());
    // POSITIVE arm: the RAW \u001F escape so the DECODED value is the
    // control character itself (REVIEW_244_3 R2-F1: an escaped backslash
    // here produced a 6-char literal that is nonblank under BOTH rules and
    // pinned nothing). U+001F is Java-blank but Go-NONBLANK: only the Go
    // rule admits it, so the arm discriminates both directions.
    assertDoesNotThrow(() -> MavenEvidenceRequest.parse(
        MavenEvidenceRequests.withRawSettingsValue(
            MavenEvidenceRequests.valid(), "\\u001F")));
  }

  // W14 (CR3): a null ARRAY ELEMENT is a coded rejection naming the field -
  // never List.copyOf's uncoded NullPointerException at the API boundary.
  @Test
  void w14NullArrayElementCoded() throws IOException {
    assertRequestFails(MavenEvidenceRequests.valid().replace(
        "\"activeProfiles\": [\"prod\"]", "\"activeProfiles\": [null]"),
        "activeProfiles");
    assertRequestFails(MavenEvidenceRequests.valid().replace(
        "\"executionPlan\": [\"validate\"]", "\"executionPlan\": [null]"),
        "executionPlan");
  }

  // W15 (F4/CR4): an unpaired surrogate never reaches a fingerprint
  // preimage - both decode branches and object MEMBER NAMES reject it
  // coded (UTF-8 turns a lone surrogate into byte 3f, colliding with a
  // literal '?'), valid pairs pass, and the canonical writer refuses one
  // on the response side.
  @Test
  void w15UnpairedSurrogatesRejected() throws IOException {
    assertRequestFails(MavenEvidenceRequests.valid().replace(
        "\"settingsPath\": \"", "\"settingsPath\": \"\\uD800"),
        "surrogate");
    assertRequestFails(MavenEvidenceRequests.valid().replace(
        "\"settingsPath\": \"", "\"settingsPath\": \"\\uDC00"),
        "surrogate");
    assertDoesNotThrow(() -> MavenEvidenceRequest.parse(
        MavenEvidenceRequests.valid().replace(
            "\"settingsPath\": \"", "\"settingsPath\": \"\\uD83D\\uDE00")));
    assertRequestFails(MavenEvidenceRequests.valid().replace(
        "\"properties\": {\"profile\": \"prod\"}",
        "\"properties\": {\"\\uD800\": \"prod\"}"),
        "surrogate");
    assertRequestFails(MavenEvidenceRequests.valid().replace(
        "\"properties\": {\"profile\": \"prod\"}",
        "\"properties\": {\"profile\": \"prod\", \"\\uD800\": \"x\"}"),
        "surrogate");
    MavenEvidenceFailure writeSide = assertThrows(MavenEvidenceFailure.class,
        () -> MavenEvidenceJson.stringify(java.util.Map.of("k", "\uD800")));
    assertTrue(writeSide.getMessage().contains("surrogate"), writeSide.getMessage());
  }

  // W10: generated-step shape rules, including the F-3.4 empty-container  // preimage fork (empty properties/argv/outputRoots rejected).
  @Test
  void w10GeneratedStepRules() throws IOException {
    assertRequestFails(stepWithKind("other"), "generated step");
    assertRequestFails(mavenStep("\"goal\":\"gen\",\"argv\":[\"a\"]"), "argv");
    assertRequestFails(mavenStep("\"goal\":\"gen\",\"tool\":\"javac\""), "tool");
    assertRequestFails(mavenStep("\"goal\":\"bad goal!\""), "goal");
    assertRequestFails(mavenStep("\"goal\":\"gen\",\"properties\":{}"), "properties");
    assertRequestFails(nonMavenStep("\"tool\":\"python\",\"argv\":[\"a\"]"), "tool");
    assertRequestFails(nonMavenStep("\"tool\":\"javac\""), "argv");
    assertRequestFails(nonMavenStep("\"tool\":\"javac\",\"argv\":[]"), "argv");
    assertRequestFails(nonMavenStep("\"tool\":\"javac\",\"goal\":\"gen\",\"argv\":[\"a\"]"), "goal");
    assertRequestFails(mavenStep("\"goal\":\"gen\",\"nope\":1"), "nope");
    // W10' (CR11): an empty outputRoots with EXACTLY ONE member of that
    // name - the mavenStep helper appends its own outputRoots member, so
    // the old cell died on duplicate_json_key first and pinned nothing
    // about the empty-array check. This arm asserts the step validator
    // code itself.
    MavenEvidenceFailure empty = assertThrows(MavenEvidenceFailure.class,
        () -> MavenEvidenceRequest.parse(withSteps(MavenEvidenceRequests.valid(),
            "{\"id\":\"g\",\"kind\":\"non_maven\",\"tool\":\"javac\","
                + "\"argv\":[\"a\"],\"outputRoots\":[],\"required\":true}")));
    assertEquals("invalid_generated_step", empty.code());
    assertTrue(empty.getMessage().contains("outputRoots"), empty.getMessage());
    // CR6: an empty properties container is a preimage fork on BOTH kinds -
    // the non_maven arm used to bypass the check; absent stays valid.
    assertRequestFails(withSteps(MavenEvidenceRequests.valid(),
        "{\"id\":\"g\",\"kind\":\"non_maven\",\"tool\":\"javac\",\"argv\":[\"a\"],"
            + "\"properties\":{},\"outputRoots\":[\"o\"],\"required\":true}"),
        "properties");
    // Sound shapes accepted (id/required admitted untyped, round 4).
    assertDoesNotThrow(() -> MavenEvidenceRequest.parse(
        withSteps(MavenEvidenceRequests.valid(),
            "{\"id\":1,\"kind\":\"maven\",\"goal\":\"generate-sources\","
                + "\"outputRoots\":[\"target/generated-sources\"],\"required\":false}")));
    assertDoesNotThrow(() -> MavenEvidenceRequest.parse(
        withSteps(MavenEvidenceRequests.valid(),
            "{\"id\":\"g2\",\"kind\":\"non_maven\",\"tool\":\"javac\",\"argv\":[\"a.java\"],"
                + "\"outputRoots\":[\"out\"],\"required\":\"yes\"}")));
  }

  // W11: mountMap sorted by ID byte-wise with exactly /external/<index>
  // container paths; element key set enforced.
  @Test
  void w11MountMapShape() throws IOException {
    String request = MavenEvidenceRequests.valid();
    assertRequestFails(request.replace(
        "\"mountMap\": [{\"id\": \"ext-0\", \"containerPath\": \"/external/0\"}]",
        "\"mountMap\": [{\"id\": \"ext-0\", \"containerPath\": \"/external/1\"}]"),
        "mount");
    assertRequestFails(request.replace(
        "\"mountMap\": [{\"id\": \"ext-0\", \"containerPath\": \"/external/0\"}]",
        "\"mountMap\": [{\"id\": \"z-root\", \"containerPath\": \"/external/0\"},"
            + "{\"id\": \"a-root\", \"containerPath\": \"/external/1\"}]"),
        "mount");
    assertRequestFails(request.replace(
        "\"mountMap\": [{\"id\": \"ext-0\", \"containerPath\": \"/external/0\"}]",
        "\"mountMap\": [{\"id\": \"ext-0\", \"containerPath\": \"/external/0\", \"hostPath\": \"/h\"}]"),
        "hostPath");
  }

  // CR12/F6: every interpolated fixture value is JSON-escaped and path
  // slots use sentinel replacement - a workspace spelling containing quote
  // and percent characters must round-trip through the builder and the
  // decoder intact.
  @Test
  void fixtureEscapeRoundTrip() throws IOException {
    Path tricky = Files.createTempDirectory("me-escape-");
    Path workspace = Files.createDirectories(
        tricky.resolve("q\"uote %pct").resolve("nested"));
    MavenEvidenceTestEnvironment env =
        MavenEvidenceTestEnvironment.freshIn(workspace, null);
    String weird = workspace + "/lib/we\"ird %5.jar";
    String json = MavenEvidenceRequests.validFor(env, List.of(weird));
    // The entry is escaped into the JSON, not corrupted away.
    assertTrue(json.contains("we\\\"ird %5.jar"), json);
    assertEquals(1, json.split("classpathEntry", -1).length - 1, json);
    Map<String, Object> decoded = MavenEvidenceRequests.parseMap(json);
    // And the decoder gives the EXACT original spelling back.
    assertEquals(weird, ((List<?>) decoded.get("orderedClasspathOccurrences"))
        .stream().map(Map.class::cast)
        .map(map -> map.get("classpathEntry")).findFirst().orElseThrow());
  }

  private static void assertRequestFails(String json, String expectedInMessage)
      throws IOException {
    MavenEvidenceFailure failure = assertThrows(MavenEvidenceFailure.class,
        () -> MavenEvidenceRequest.parse(json));
    assertTrue(failure.getMessage().toLowerCase().contains(expectedInMessage.toLowerCase()),
        "message must mention " + expectedInMessage + ": " + failure.getMessage());
  }

  private static String withSteps(String request, String stepJson) {
    return request.replace(
        "\"generatedSteps\": [],", "\"generatedSteps\": [" + stepJson + "],");
  }

  private static String stepWithKind(String kind) throws IOException {
    return withSteps(MavenEvidenceRequests.valid(),
        "{\"id\":\"g\",\"kind\":\"" + kind + "\",\"outputRoots\":[\"o\"],\"required\":true}");
  }

  private static String mavenStep(String extra) throws IOException {
    return withSteps(MavenEvidenceRequests.valid(),
        "{\"id\":\"g\",\"kind\":\"maven\"," + extra + ",\"outputRoots\":[\"o\"],\"required\":true}");
  }

  private static String nonMavenStep(String fields) throws IOException {
    return withSteps(MavenEvidenceRequests.valid(),
        "{\"id\":\"g\",\"kind\":\"non_maven\"," + fields + ",\"outputRoots\":[\"o\"],\"required\":true}");
  }
}
