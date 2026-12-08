package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Message-digest signal for the 25 record (issue #192): diagnostic
 * {@code message} text is excluded from every routine comparison
 * (#187 review r1 F1 — preflight-proven invisible: a mutated message in
 * the committed record keeps the lane green), so message churn at
 * re-record time was silent. The digest is the visibility contract:
 *
 * <ul>
 *   <li>a per-cell SHA-256 over the sorted diagnostic MESSAGE list —
 *       structural-only drift leaves it unchanged, so a digest change
 *       always means message churn (signal purity: the operator reading
 *       "message digest changed for er2b" is never looking at a
 *       structural red herring that comparedView already reports);
 *   <li>stored additively in the record and printed at record time,
 *       NEVER compared by a routine run (the #187 stability contract
 *       stays pinned);
 *   <li>refusing to record when two same-pin runs disagree on message
 *       text — a digest over nondeterministic input would be noise.
 * </ul>
 *
 * <p>Default-lane unit tests on synthetic trees (the pyramid base): no
 * JDK 25 and no javac run is needed to verify the digest contract. The
 * java25 lane pins the observe()-side emission
 * ({@code Java25ResolverAccuracyTest}).
 */
class Java25ResolverObservationMessageDigestTest {

  private static final ObjectMapper MAPPER = new ObjectMapper();

  @Test
  void digestIsStableForIdenticalDiagnosticSets() {
    // Two independently built, identical cells (fresh ObjectNodes, not
    // deep copies) must agree — the digest is a function of content.
    assertEquals(
        Java25ResolverObservationHarness.messageDigest(er2bLikeCell()),
        Java25ResolverObservationHarness.messageDigest(er2bLikeCell()));
  }

  @Test
  void digestSignalsMessageTextChurn() {
    JsonNode original = er2bLikeCell();
    JsonNode churned = er2bLikeCell();
    ((ObjectNode) churned.get("diagnostics").get(0)).put("message",
        "cannot find symbol\n  symbol:   class StillMissing\n  location: class demo.Broken");
    assertNotEquals(
        Java25ResolverObservationHarness.messageDigest(original),
        Java25ResolverObservationHarness.messageDigest(churned),
        "message churn must change the digest — that is the whole signal");
  }

  @Test
  void digestIsImmuneToStructuralDrift() {
    // Signal purity: code/path/line/column churn with unchanged
    // message text must NOT move the digest — comparedView already
    // reddens structure; a digest firing there would be a red herring.
    JsonNode structural = er2bLikeCell();
    ObjectNode row = (ObjectNode) structural.get("diagnostics").get(0);
    row.put("code", "compiler.err.other");
    row.put("path", "other/Broken.java");
    row.put("line", 99);
    row.put("column", 9);
    assertEquals(
        Java25ResolverObservationHarness.messageDigest(er2bLikeCell()),
        Java25ResolverObservationHarness.messageDigest(structural));
    // Review r1 F1: structural drift that reassigns the rows' keys (the
    // same message multiset attached to exchanged code/path/line/
    // column — routine drift when a pin advance shifts two positions)
    // must not reorder the canonical input. Sorting by structural key
    // made the digest a function of keys x messages and fired a false
    // message-churn alarm; the canonical order is the message text.
    JsonNode swapped = cell("er2b",
        row("compiler.err.expected",
            "reached end of file while parsing", "Broken.java", 3, 1),
        row("compiler.err.premature.eof", "<identifier> expected",
            "Broken.java", 2, 3));
    assertEquals(
        Java25ResolverObservationHarness.messageDigest(er2bLikeCell()),
        Java25ResolverObservationHarness.messageDigest(swapped),
        "structural key swaps must not change the message digest");
  }

  @Test
  void digestIgnoresDiagnosticRowOrder() {
    // The record stores rows sorted, but the digest must canonicalize
    // on its own: a reordered array (as raw-JSON re-serialization could
    // produce) is the same message set.
    JsonNode reordered = er2bLikeCell();
    ArrayNode diagnostics = (ArrayNode) reordered.get("diagnostics");
    JsonNode first = diagnostics.get(0);
    JsonNode second = diagnostics.get(1);
    diagnostics.removeAll();
    diagnostics.add(second.deepCopy());
    diagnostics.add(first.deepCopy());
    assertEquals(
        Java25ResolverObservationHarness.messageDigest(er2bLikeCell()),
        Java25ResolverObservationHarness.messageDigest(reordered));
  }

  @Test
  void digestSeparatesAdjacentMessageBoundaries() {
    // Boundary probe (AGENTS): the length-prefixed encoding must keep
    // "ab","c" distinct from "a","bc" — plain concatenation would
    // collide them and silently merge two different message sets.
    JsonNode ab = cell("b1",
        row("compiler.err.x", "ab", "B1.java", 1, 1),
        row("compiler.err.y", "c", "B1.java", 2, 1));
    JsonNode abc = cell("b2",
        row("compiler.err.x", "a", "B2.java", 1, 1),
        row("compiler.err.y", "bc", "B2.java", 2, 1));
    assertNotEquals(
        Java25ResolverObservationHarness.messageDigest(ab),
        Java25ResolverObservationHarness.messageDigest(abc),
        "adjacent message boundaries must not collide");
    // And the empty set is its own signal: a cell with no diagnostics
    // digests differently from a cell with one empty-message row.
    assertNotEquals(
        Java25ResolverObservationHarness.messageDigest(cell("empty")),
        Java25ResolverObservationHarness.messageDigest(cell("one",
            row("compiler.err.x", "", "E.java", 1, 1))));
  }

  @Test
  void comparedViewIsBlindToMessageTextAndDigest() {
    // The #187 r1 F1 contract, now pinned against BOTH churn channels:
    // neither message text nor the additive messageDigest field may
    // affect a routine comparison — routine stability is untouched.
    JsonNode plain = observation(er2bLikeCell());
    JsonNode churned = observation(er2bLikeCell());
    ((ObjectNode) churned.get("cells").get(0).get("diagnostics").get(1))
        .put("message", "mutated wording (probe)");
    ((ObjectNode) churned.get("cells").get(0))
        .put("messageDigest", "mutated-digest");
    assertEquals(
        Java25ResolverObservationHarness.comparedView(plain),
        Java25ResolverObservationHarness.comparedView(churned));
  }

  @Test
  void messageDigestReportListsCellsInRecordOrder() {
    JsonNode observation = observation(
        cell("aa", row("compiler.err.x", "m1", "A.java", 1, 1)),
        er2bLikeCell());
    List<String> lines =
        Java25ResolverObservationHarness.messageDigestReport(observation);
    assertEquals(List.of(
        "message digest aa "
            + Java25ResolverObservationHarness.messageDigest(
                observation.get("cells").get(0)),
        "message digest er2b "
            + Java25ResolverObservationHarness.messageDigest(
                observation.get("cells").get(1))),
        lines);
  }

  @Test
  void requireDeterministicMessagesAcceptsIdenticalRuns() {
    assertDoesNotThrow(() -> Java25ResolverObservationHarness
        .requireDeterministicMessages(
            observation(er2bLikeCell()), observation(er2bLikeCell())));
  }

  @Test
  void requireDeterministicMessagesRefusesDivergentCellsByName() {
    JsonNode first = observation(
        cell("er3", row("compiler.err.x", "m", "E.java", 1, 1)),
        cell("er4", row("compiler.err.x", "stable", "F.java", 1, 1)));
    JsonNode second = observation(
        cell("er3", row("compiler.err.x", "MUTATED", "E.java", 1, 1)),
        cell("er4", row("compiler.err.x", "stable", "F.java", 1, 1)));
    IllegalStateException refused = assertThrows(
        IllegalStateException.class,
        () -> Java25ResolverObservationHarness
            .requireDeterministicMessages(first, second));
    assertTrue(refused.getMessage().contains("er3"),
        "the refusing message must name the diverging cell: "
            + refused.getMessage());
    assertFalse(refused.getMessage().contains("er4"),
        "converging cells must not be named: " + refused.getMessage());
  }

  @Test
  void requireDeterministicMessagesRefusesCellsOnlyInTheSecondRun() {
    // Review r1 F2: the guard is a standalone, unit-tested contract —
    // a cell the FIRST run lacks must refuse too, not just a cell the
    // second run lacks (one-directional iteration silently accepted
    // run-2-only cells).
    JsonNode first = observation(
        cell("er3", row("compiler.err.x", "m", "E.java", 1, 1)));
    JsonNode second = observation(
        cell("er3", row("compiler.err.x", "m", "E.java", 1, 1)),
        cell("er4", row("compiler.err.x", "m", "F.java", 1, 1)));
    IllegalStateException refused = assertThrows(
        IllegalStateException.class,
        () -> Java25ResolverObservationHarness
            .requireDeterministicMessages(first, second));
    assertTrue(refused.getMessage().contains("er4"),
        "a second-run-only cell must be named: " + refused.getMessage());
  }

  @Test
  void requireDeterministicMessagesRefusesDuplicateCellIdsWithinARun() {
    // Review r2 F2: an observation with a duplicate cell id is
    // internally inconsistent (LinkedHashMap.put would silently keep
    // the last cell's digest and could pass the guard on a survivor
    // match) — the guard must refuse the run itself.
    JsonNode duplicated = observation(
        cell("er3", row("compiler.err.x", "m", "E.java", 1, 1)),
        cell("er3", row("compiler.err.x", "OTHER", "E.java", 2, 1)));
    IllegalStateException refused = assertThrows(
        IllegalStateException.class,
        () -> Java25ResolverObservationHarness
            .requireDeterministicMessages(duplicated, duplicated));
    assertTrue(refused.getMessage().contains("er3"),
        "the duplicate id must be named: " + refused.getMessage());
  }

  // === synthetic-tree builders (no JDK 25, no javac — pyramid base) ===

  private static JsonNode observation(JsonNode... cells) {
    ObjectNode root = MAPPER.createObjectNode();
    root.put("schema", Java25ResolverObservationHarness.SCHEMA);
    root.put("javaVersion", "25.0.5.1+2-LTS");
    root.put("runtimeFeature", 25);
    ArrayNode items = root.putArray("cells");
    for (JsonNode cell : cells) {
      items.add(cell.deepCopy());
    }
    return root;
  }

  private static JsonNode cell(String id, JsonNode... rows) {
    ObjectNode cell = MAPPER.createObjectNode();
    cell.put("id", id);
    cell.put("family", "ERROR_RECOVERY");
    cell.set("types", MAPPER.createArrayNode());
    ArrayNode diagnostics = cell.putArray("diagnostics");
    for (JsonNode row : rows) {
      diagnostics.add(row.deepCopy());
    }
    return cell;
  }

  private static JsonNode row(String code, String message, String path,
      long line, long column) {
    ObjectNode row = MAPPER.createObjectNode();
    row.put("code", code);
    row.put("message", message);
    row.put("path", path);
    row.put("line", line);
    row.put("column", column);
    return row;
  }

  private static JsonNode er2bLikeCell() {
    return cell("er2b",
        row("compiler.err.expected", "<identifier> expected",
            "Broken.java", 2, 3),
        row("compiler.err.premature.eof",
            "reached end of file while parsing", "Broken.java", 3, 1));
  }
}
