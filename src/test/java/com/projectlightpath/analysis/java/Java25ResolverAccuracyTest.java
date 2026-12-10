package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * JDK 25 resolver accuracy lane (issue #187): guards javac 25's symbol
 * resolution — implicit-class modeling, member position spans/offsets,
 * error recovery — against the frozen 25 baseline record
 * ({@code spike/results/javac-symbol-resolver-observation-25.json}),
 * recorded under the digest-pinned Temurin 25.0.5.1+2.
 *
 * <p>#64 discipline: a fresh run under the SAME pin is the only
 * comparison; the 17 record is never consulted here, and a 25 pin
 * advance re-records rather than diffs across pins. The compared view
 * drops the diagnostic message (forensics-only field) and carries
 * schema/javaVersion/runtimeFeature, so a wrong-pin or wrong-record
 * substitution fails loudly.
 *
 * <p>BEHAVIOR lane when run standalone ({@code make java25-e2e}); since
 * #230 its cells join the adapter-coverage denominator when that lane
 * arms this execution under the same pinned JDK. {@code make java-lint}
 * stays pinned to Temurin 17.0.21.1 and PMD numbers are never taken
 * under 25. The lane runs with
 * surefire parallelism 1, so the memoized observation below is safe.
 */
@Tag("java25")
class Java25ResolverAccuracyTest {

  private static final ObjectMapper MAPPER = new ObjectMapper();
  private static final Path COMMITTED_RECORD =
      Path.of("spike/results/javac-symbol-resolver-observation-25.json");

  /** Memoized fresh observation; the lane is serial (parallelism 1). */
  private static JsonNode memo;

  @TempDir Path temp;

  @Test
  void committedObservation25MatchesAFreshRun() throws IOException {
    requireLaneJdk25();
    assertTrue(Files.exists(COMMITTED_RECORD),
        "committed 25 observation is missing (record it under the pinned "
            + "Temurin 25 with Java25ResolverObservationMain)");
    JsonNode committed = MAPPER.readTree(COMMITTED_RECORD.toFile());
    assertEquals(
        Java25ResolverObservationHarness.comparedView(committed),
        Java25ResolverObservationHarness.comparedView(observed()),
        "the committed 25 record drifted from a fresh run under the same "
            + "pin; re-record it under the pinned Temurin 25 (never diff "
            + "across pins)");
  }

  @Test
  void freshRunsAreDeterministicAndPathClean() throws IOException {
    requireLaneJdk25();
    JsonNode first = Java25ResolverObservationHarness.observe(temp.resolve("det-1"));
    JsonNode second = Java25ResolverObservationHarness.observe(temp.resolve("det-2"));
    assertEquals(Java25ResolverObservationHarness.comparedView(first),
        Java25ResolverObservationHarness.comparedView(second));
    assertEquals(Java25ResolverObservationHarness.SCHEMA,
        second.get("schema").asText());
    assertEquals(Java25ResolverObservationCatalog.cells().size(),
        second.get("cells").size());
    for (JsonNode run : List.of(first, second)) {
      List<String> violations = new ArrayList<>();
      Java25ResolverObservationHarness.assertNoAbsolutePaths(run, violations);
      assertTrue(violations.isEmpty(), "absolute path in observation: " + violations);
    }
  }

  @Test
  void implicitClassesAreNativelyModeled() throws IOException {
    requireLaneJdk25();
    // Compact files: exactly one TOP_LEVEL implicit class named after
    // the file base (contextual keywords and single characters
    // included), owning the main, with no duplicate synthesis. A
    // compact file's nested member type is indexed as its own MEMBER
    // entry (ic3 — RED-run evidence), never as a second TOP_LEVEL.
    for (String id : List.of("ic1", "ic2", "ic3", "ic6", "ic7")) {
      JsonNode cell = cell(id);
      String expected = implicitName(id);
      List<JsonNode> topLevel = new ArrayList<>();
      for (JsonNode type : cell.get("types")) {
        if ("TOP_LEVEL".equals(type.get("nestingKind").asText())) {
          topLevel.add(type);
        }
      }
      assertEquals(1, topLevel.size(), id + " types: " + cell.get("types"));
      JsonNode type = topLevel.get(0);
      assertEquals(expected, type.get("canonicalName").asText(), id);
      assertEquals(expected, type.get("binaryName").asText(), id);
      assertFalse(type.get("duplicateBinaryName").asBoolean(), id);
      assertFalse(type.get("errorType").asBoolean(), id);
      assertTrue(hasMember(type, "main"), id + " members: " + type.get("members"));
      assertEquals(0, cell.get("diagnostics").size(),
          id + " must carry no diagnostics: " + cell.get("diagnostics"));
    }
    assertTrue(hasType(cell("ic3"), "Nested.Helper", "MEMBER"),
        "ic3's nested member type is its own MEMBER entry");
    assertFalse(hasType(cell("ic3"), "Nested.Helper", "TOP_LEVEL"),
        "the nested member type must never be a second TOP_LEVEL entry");
    // Contrast cells: ordinary explicit classes keep classic modeling.
    assertEquals("demo.App",
        cell("ic4").get("types").get(0).get("canonicalName").asText());
    assertEquals("demo.InstanceMain",
        cell("ic5").get("types").get(0).get("canonicalName").asText());
    assertTrue(hasMember(cell("ic5").get("types").get(0), "main"));
  }

  @Test
  void memberPositionSpansIncludeAnnotations() throws IOException {
    requireLaneJdk25();
    // Annotated declarations: the span begins at the FIRST annotation,
    // with the offset read from the catalog's own source text (an
    // independent oracle, not the index's arithmetic). ps1 stacks two
    // annotations; ps6 puts two annotated methods on ONE line with the
    // first annotation directly after the class brace (off-by-one
    // canary).
    assertEquals(sourceOffset("ps1", "@Deprecated"),
        member("ps1", "first").get("position").get("startOffset").asLong());
    assertEquals(sourceOffset("ps2", "@Deprecated"),
        member("ps2", "count").get("position").get("startOffset").asLong());
    assertEquals(sourceOffset("ps5", "@Deprecated"),
        member("ps5", "main").get("position").get("startOffset").asLong());
    assertEquals(sourceOffset("ps6", "@Deprecated"),
        member("ps6", "one").get("position").get("startOffset").asLong());
    assertEquals(sourceOffsetAfter("ps6", "@Deprecated", 1),
        member("ps6", "two").get("position").get("startOffset").asLong());

    // Same-line members (unannotated and annotated): distinct,
    // source-ordered, non-overlapping spans.
    assertOrderedNonOverlapping(member("ps3", "alpha"), member("ps3", "beta"));
    assertOrderedNonOverlapping(member("ps6", "one"), member("ps6", "two"));

    // Unannotated control: the span is real (starts at the declaration)
    // and the implicit constructor carries the point-span contract
    // (real start offset, NOPOSITION end rendered as -1).
    JsonNode value = member("ps4", "value");
    assertTrue(value.get("position").get("startOffset").asLong() >= 0);
    JsonNode plain = cell("ps4").get("types").get(0);
    JsonNode constructor = null;
    for (JsonNode candidate : plain.get("members")) {
      if ("Plain".equals(candidate.get("name").asText())
          && "constructor".equals(candidate.get("kind").asText())) {
        constructor = candidate;
      }
    }
    if (constructor != null) {
      assertEquals(-1, constructor.get("position").get("endOffset").asLong(),
          "an implicit constructor's end position is NOPOSITION");
      assertTrue(constructor.get("position").get("startOffset").asLong() >= 0);
    }
  }

  @Test
  void errorRecoveryIsVisible() throws IOException {
    requireLaneJdk25();
    // Broken units: error rows are present with the file's rendered
    // (relative) path, and none of them is an index integrity failure.
    for (String id : List.of("er2b", "er3", "er4")) {
      JsonNode cell = cell(id);
      assertTrue(cell.get("diagnostics").size() > 0, id + " diagnostics");
      for (JsonNode row : cell.get("diagnostics")) {
        assertFalse(row.get("path").asText().isBlank(), id + " row: " + row);
        assertFalse(JavacSourceSymbolIndex.INTEGRITY_CODES
                .contains(row.get("code").asText()),
            id + " must not report an index integrity failure: " + row);
      }
    }
    // Type-less VALID units (JLS 7.6/7.7): clean acceptance — zero
    // types, zero diagnostics, no integrity failure.
    for (String id : List.of("er1", "er2a")) {
      JsonNode cell = cell(id);
      assertEquals(0, cell.get("types").size(), id + " types");
      assertEquals(0, cell.get("diagnostics").size(), id + " diagnostics");
    }
    // The POSITION x ERROR pairwise (er4): the error member stays
    // available, is flagged, and its span still begins at the
    // annotation.
    JsonNode broken = cell("er4").get("types").get(0);
    JsonNode m = member("er4", "m");
    assertTrue(m.get("errorType").asBoolean(), "er4 member m: " + m);
    assertEquals(sourceOffset("er4", "@Deprecated"),
        m.get("position").get("startOffset").asLong(), "er4 member m span");
    assertTrue(hasMember(broken, "m"));
  }

  @Test
  void observedCellsCarryAFaithfulMessageDigest() throws IOException {
    requireLaneJdk25();
    // Issue #192: every observed cell carries the additive
    // messageDigest field, faithful to the harness computation — the
    // re-record-time message-churn signal. Never compared against the
    // committed record by a routine run (comparedView stays blind).
    for (JsonNode cell : observed().get("cells")) {
      String id = cell.get("id").asText();
      assertTrue(cell.has("messageDigest"),
          id + " must carry the additive messageDigest field");
      String digest = cell.get("messageDigest").asText();
      assertEquals(64, digest.length(), id + " digest is SHA-256 hex");
      assertEquals(Java25ResolverObservationHarness.messageDigest(cell),
          digest, id + " digest must be faithful to the messages");
    }
  }

  @Test
  void committedRecordMessageDigestsAreSelfConsistent() throws IOException {
    requireLaneJdk25();
    // Review r1 F3: the stored digest must stay faithful to the
    // COMMITTED messages — a hand-edited or badly merged messageDigest
    // would otherwise emit a false churn signal at the next pin
    // advance with no gate failing. This compares the record with
    // ITSELF (digest vs its own messages), never against a fresh
    // run's message text, so the #187 exclusion contract is untouched.
    assertTrue(Files.exists(COMMITTED_RECORD),
        "committed 25 observation is missing (record it under the pinned "
            + "Temurin 25 with Java25ResolverObservationMain)");
    JsonNode committed = MAPPER.readTree(COMMITTED_RECORD.toFile());
    for (JsonNode cell : committed.get("cells")) {
      String id = cell.get("id").asText();
      assertTrue(cell.has("messageDigest"),
          id + " in the committed record must carry messageDigest");
      assertEquals(
          Java25ResolverObservationHarness.messageDigest(cell),
          cell.get("messageDigest").asText(),
          id + " committed digest is not faithful to the committed "
              + "messages; re-record under the pinned Temurin 25");
    }
  }

  // === helpers ===

  private static synchronized JsonNode observed() throws IOException {
    if (memo == null) {
      Path work = Files.createTempDirectory("java25-resolver-observation-work-");
      try {
        memo = Java25ResolverObservationHarness.observe(work);
      } finally {
        // The observation tree is in memory; the scratch sources are
        // not needed after observe() returns (implementation-review r1
        // finding 3 — no lingering tmpdir roots).
        deleteRecursively(work);
      }
    }
    return memo;
  }

  private static void deleteRecursively(Path root) throws IOException {
    if (Files.isDirectory(root)) {
      try (var paths = Files.list(root)) {
        for (Path path : paths.toList()) {
          deleteRecursively(path);
        }
      }
    }
    Files.deleteIfExists(root);
  }

  private static JsonNode cell(String id) throws IOException {
    for (JsonNode cell : observed().get("cells")) {
      if (cell.get("id").asText().equals(id)) {
        return cell;
      }
    }
    throw new AssertionError("missing observation cell " + id);
  }

  private static JsonNode member(String cellId, String name) throws IOException {
    for (JsonNode type : cell(cellId).get("types")) {
      for (JsonNode candidate : type.get("members")) {
        if (candidate.get("name").asText().equals(name)) {
          return candidate;
        }
      }
    }
    throw new AssertionError(
        "missing member " + name + " in cell " + cellId);
  }

  private static boolean hasMember(JsonNode type, String name) {
    for (JsonNode candidate : type.get("members")) {
      if (candidate.get("name").asText().equals(name)) {
        return true;
      }
    }
    return false;
  }

  private static boolean hasType(JsonNode cell, String canonicalName, String nestingKind) {
    for (JsonNode type : cell.get("types")) {
      if (type.get("canonicalName").asText().equals(canonicalName)
          && type.get("nestingKind").asText().equals(nestingKind)) {
        return true;
      }
    }
    return false;
  }

  private static void assertOrderedNonOverlapping(JsonNode first, JsonNode second) {
    long firstStart = first.get("position").get("startOffset").asLong();
    long firstEnd = first.get("position").get("endOffset").asLong();
    long secondStart = second.get("position").get("startOffset").asLong();
    assertTrue(firstStart >= 0 && secondStart > firstStart,
        "same-line members must have distinct ordered offsets: "
            + first + " / " + second);
    assertTrue(firstEnd == -1 || firstEnd <= secondStart,
        "same-line member spans must not overlap: " + first + " / " + second);
  }

  private static String sourceOf(String cellId) {
    for (Java25ResolverObservationCatalog.Cell cell
        : Java25ResolverObservationCatalog.cells()) {
      if (cell.id().equals(cellId)) {
        return Java25ResolverObservationCatalog.sourceOf(cell);
      }
    }
    throw new AssertionError("missing catalog cell " + cellId);
  }

  private static long sourceOffset(String cellId, String token) {
    String source = sourceOf(cellId);
    int index = source.indexOf(token);
    assertTrue(index >= 0, token + " not in " + cellId + " source");
    return index;
  }

  private static long sourceOffsetAfter(String cellId, String token, int ordinal) {
    String source = sourceOf(cellId);
    int index = -1;
    for (int occurrence = 0; occurrence <= ordinal; occurrence++) {
      index = source.indexOf(token, index + 1);
      assertTrue(index >= 0, token + " occurrence " + occurrence
          + " not in " + cellId + " source");
    }
    return index;
  }

  private static String implicitName(String id) {
    return switch (id) {
      case "ic1" -> "Compact";
      case "ic2" -> "Rich";
      case "ic3" -> "Nested";
      case "ic6" -> "record";
      case "ic7" -> "A";
      default -> throw new AssertionError("not an implicit cell: " + id);
    };
  }

  /**
   * Hard guard, not an assumption: a silently mis-wired run (for
   * example this class executed under the 17 lane JVM) must fail
   * loudly, because the release-25 fixtures below require a 25 javac.
   */
  private static void requireLaneJdk25() {
    assertEquals(25, Runtime.version().feature(),
        "the java25-e2e lane must run under the pinned Temurin 25 "
            + "(make java25-e2e wires it; an IDE run under another JDK is a "
            + "misconfiguration, not a skip condition)");
  }
}
