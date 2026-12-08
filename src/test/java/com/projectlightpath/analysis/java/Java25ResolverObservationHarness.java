package com.projectlightpath.analysis.java;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Renders the JDK 25 resolver observation (issue #187): for every
 * catalog cell, the {@link JavacSourceSymbolIndex} view — types with
 * shapes, members with position spans/offsets, and diagnostics — as a
 * canonical, deterministically ordered JSON tree.
 *
 * <p>Frozen-baseline discipline (#64, applied to the 25 pin): the
 * committed record is produced by {@link Java25ResolverObservationMain}
 * under the digest-pinned Temurin 25 and compared only against fresh
 * runs under the SAME pin; a pin advance re-records, never diffs across
 * pins. Diagnostic {@code message} text is stored for forensics but is
 * EXCLUDED from the compared view (plan review r1 F1), which is a
 * projection RULE: drop exactly the message, then re-canonicalize the
 * diagnostics by code|path|line|column. Issue #192 adds the visibility
 * this exclusion cost at re-record time: an additive per-cell
 * {@code messageDigest} (SHA-256 over the sorted message list) stored
 * in the record and printed by the recording Main — never compared by
 * a routine run.
 */
final class Java25ResolverObservationHarness {

  static final String SCHEMA = "javac-25-resolver-observation.v1";
  private static final ObjectMapper MAPPER = new ObjectMapper();

  private Java25ResolverObservationHarness() {}

  /**
   * Runs every catalog cell under fresh {@link AnalysisContext}
   * instances (the index cache is keyed by context identity — a
   * WeakHashMap with no {@code equals} override — so instance
   * freshness, not id uniqueness, guarantees one compilation per cell).
   */
  static JsonNode observe(Path workRoot) throws IOException {
    ObjectNode root = MAPPER.createObjectNode();
    root.put("schema", SCHEMA);
    root.put("javaVersion", Runtime.version().toString());
    root.put("runtimeFeature", Runtime.version().feature());
    ArrayNode cellItems = root.putArray("cells");
    for (Java25ResolverObservationCatalog.Cell cell
        : Java25ResolverObservationCatalog.cells()) {
      ObjectNode item = cellItems.addObject();
      item.put("id", cell.id());
      item.put("family", cell.family().name());
      Path sourceRoot = writeSources(workRoot, cell);
      JavacSourceSymbolIndex index = JavacSourceSymbolIndex
          .of(context(workRoot, cell, sourceRoot)).orElseThrow();
      item.set("types", types(index, cell, sourceRoot));
      item.set("diagnostics", diagnostics(index));
      item.put("messageDigest", messageDigest(item));
    }
    return root;
  }

  /** Writes one observation tree as the committed-record format. */
  static void write(JsonNode observation, Path report) throws IOException {
    ObjectMapper indented = MAPPER.copy().enable(SerializationFeature.INDENT_OUTPUT);
    Path parent = report.toAbsolutePath().getParent();
    if (parent != null) {
      Files.createDirectories(parent);
    }
    Files.writeString(report, indented.writeValueAsString(observation),
        StandardCharsets.UTF_8);
  }

  /**
   * The compared view (plan reviews r1 F4, r2 R2-4): schema, java
   * version, runtime feature, and the cells with the diagnostic
   * {@code message} dropped and the rows re-sorted by
   * code|path|line|column — so the record's message-inclusive sort key
   * cannot shift compared rows, raw-JSON formatting cannot false-red,
   * and a 17 record (or a different 25 pin) substituted at the 25 path
   * fails loudly.
   */
  static String comparedView(JsonNode observation) {
    ObjectNode view = MAPPER.createObjectNode();
    view.put("schema", observation.get("schema").asText());
    view.put("javaVersion", observation.get("javaVersion").asText());
    view.put("runtimeFeature", observation.get("runtimeFeature").asInt());
    ArrayNode cells = view.putArray("cells");
    for (JsonNode cell : observation.get("cells")) {
      ObjectNode item = cells.addObject();
      item.put("id", cell.get("id").asText());
      item.put("family", cell.get("family").asText());
      item.set("types", cell.get("types").deepCopy());
      item.set("diagnostics", projectedDiagnostics(cell.get("diagnostics")));
    }
    return view.toString();
  }

  /** Fails when any string in the tree is an absolute path. */
  static void assertNoAbsolutePaths(JsonNode node, List<String> violations) {
    if (node.isTextual()) {
      if (node.asText().startsWith("/")) {
        violations.add(node.asText());
      }
    } else if (node.isObject()) {
      node.fieldNames().forEachRemaining(
          name -> assertNoAbsolutePaths(node.get(name), violations));
    } else if (node.isArray()) {
      node.forEach(item -> assertNoAbsolutePaths(item, violations));
    }
  }

  /**
   * Issue #192: the per-cell message-churn signal. SHA-256 (lowercase
   * hex) over the diagnostic MESSAGE multiset only — rows sorted by
   * message text (review r1 F1: NOT by the structural key, whose
   * reorder under structural drift would fire a false churn alarm),
   * each message prefixed with its UTF-16 code-unit count so adjacent
   * boundaries cannot collide ({@code "ab","c"} vs {@code "a","bc"}).
   * Structural-only drift (code/path/line/column with unchanged text)
   * leaves the digest unchanged: a digest change always means message
   * churn, never a red herring that {@link #comparedView(JsonNode)}
   * already reports. Stored additively in the record, printed at
   * record time, NEVER compared by a routine run.
   */
  static String messageDigest(JsonNode cell) {
    List<JsonNode> rows = new ArrayList<>();
    cell.get("diagnostics").forEach(rows::add);
    rows.sort(Comparator.comparing(
        row -> row.get("message").asText()));
    StringBuilder canonical = new StringBuilder();
    for (JsonNode row : rows) {
      String message = row.get("message").asText();
      canonical.append(message.length()).append(':')
          .append(message).append('\u0000');
    }
    return sha256Hex(canonical.toString());
  }

  /**
   * Issue #192: one {@code message digest <id> <hex>} line per cell,
   * in record order — the stdout half of the re-record-time signal.
   */
  static List<String> messageDigestReport(JsonNode observation) {
    List<String> lines = new ArrayList<>();
    for (JsonNode cell : observation.get("cells")) {
      lines.add("message digest " + cell.get("id").asText() + " "
          + messageDigest(cell));
    }
    return lines;
  }

  /**
   * Issue #192: a digest over nondeterministic message text would be
   * noise, so the recording entry refuses to record when two same-pin
   * runs disagree on any cell's messages — same spirit as the
   * comparedView determinism guard (r2 R2-3). Bidirectional (review
   * r1 F2): a cell present in only one of the two runs refuses too.
   */
  static void requireDeterministicMessages(JsonNode first, JsonNode second) {
    Map<String, String> firstDigests = messageDigestsById(first);
    Map<String, String> secondDigests = messageDigestsById(second);
    List<String> diverged = new ArrayList<>();
    for (Map.Entry<String, String> entry : firstDigests.entrySet()) {
      if (!entry.getValue().equals(secondDigests.get(entry.getKey()))) {
        diverged.add(entry.getKey());
      }
    }
    for (String id : secondDigests.keySet()) {
      if (!firstDigests.containsKey(id)) {
        diverged.add(id);
      }
    }
    if (!diverged.isEmpty()) {
      throw new IllegalStateException(
          "the 25 observation's diagnostic messages are not "
              + "deterministic for cells " + diverged
              + "; refusing to record");
    }
  }

  private static Map<String, String> messageDigestsById(JsonNode observation) {
    Map<String, String> digests = new LinkedHashMap<>();
    for (JsonNode cell : observation.get("cells")) {
      String id = cell.get("id").asText();
      if (digests.putIfAbsent(id, messageDigest(cell)) != null) {
        // Review r2 F2: a duplicate id is a malformed observation —
        // silently keeping the last digest could pass the guard on a
        // survivor match.
        throw new IllegalStateException(
            "the observation carries a duplicate cell id " + id
                + "; refusing to treat it as deterministic");
      }
    }
    return digests;
  }

  private static String sha256Hex(String input) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
          .digest(input.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 is unavailable", e);
    }
  }

  private static ArrayNode projectedDiagnostics(JsonNode diagnostics) {
    List<JsonNode> rows = new ArrayList<>();
    diagnostics.forEach(rows::add);
    rows.sort(Comparator.comparing(Java25ResolverObservationHarness::diagnosticKey));
    ArrayNode projected = MAPPER.createArrayNode();
    for (JsonNode row : rows) {
      ObjectNode item = projected.addObject();
      item.put("code", row.get("code").asText());
      item.put("path", row.get("path").asText());
      item.put("line", row.get("line").asLong());
      item.put("column", row.get("column").asLong());
    }
    return projected;
  }

  private static String diagnosticKey(JsonNode row) {
    return row.get("code").asText() + "|" + row.get("path").asText()
        + "|" + row.get("line").asLong() + "|" + row.get("column").asLong();
  }

  private static ArrayNode types(JavacSourceSymbolIndex index,
      Java25ResolverObservationCatalog.Cell cell, Path sourceRoot) {
    List<JavacSourceSymbolIndex.TypeInfo> types = new ArrayList<>();
    for (Map.Entry<String, String> entry : cell.sources().entrySet()) {
      types.addAll(index.typesIn(sourceRoot.resolve(entry.getKey())));
    }
    types.sort(Comparator.comparing(
            (JavacSourceSymbolIndex.TypeInfo type) -> type.canonicalName())
        .thenComparing(JavacSourceSymbolIndex.TypeInfo::binaryName));
    ArrayNode items = MAPPER.createArrayNode();
    for (JavacSourceSymbolIndex.TypeInfo type : types) {
      ObjectNode item = items.addObject();
      item.put("canonicalName", type.canonicalName());
      item.put("binaryName", type.binaryName());
      item.put("nestingKind", type.nestingKind());
      item.put("declarationKind", type.shape().declarationKind());
      item.put("errorType", type.shape().errorType());
      item.put("duplicateBinaryName", type.shape().duplicateBinaryName());
      item.put("staticType", type.shape().staticType());
      item.put("publicType", type.shape().publicType());
      item.put("abstractType", type.shape().abstractType());
      ArrayNode supertypes = item.putArray("supertypes");
      type.supertypes().stream().sorted().forEach(supertypes::add);
      item.set("annotations", annotations(type.annotations()));
      item.set("members", members(type.members()));
    }
    return items;
  }

  private static ArrayNode members(List<JavacSourceSymbolIndex.MemberInfo> members) {
    List<JavacSourceSymbolIndex.MemberInfo> ordered = new ArrayList<>(members);
    ordered.sort(Comparator
        .comparing((JavacSourceSymbolIndex.MemberInfo member) -> member.name())
        .thenComparing(JavacSourceSymbolIndex.MemberInfo::kind)
        .thenComparingLong(Java25ResolverObservationHarness::startOffset)
        .thenComparing(member -> String.join(",", member.parameterTypes())));
    ArrayNode items = MAPPER.createArrayNode();
    for (JavacSourceSymbolIndex.MemberInfo member : ordered) {
      ObjectNode item = items.addObject();
      item.put("name", member.name());
      item.put("kind", member.kind());
      item.put("access", member.access());
      item.put("publicMember", member.publicMember());
      item.put("staticMember", member.staticMember());
      item.put("errorType", member.errorType());
      ArrayNode parameters = item.putArray("parameterTypes");
      member.parameterTypes().forEach(parameters::add);
      item.put("returnType", member.returnType());
      ArrayNode binaryParameters = item.putArray("parameterBinaryTypes");
      member.parameterBinaryTypes().forEach(binaryParameters::add);
      item.put("returnBinaryType", member.returnBinaryType());
      item.set("annotations", annotations(member.annotations()));
      ArrayNode parameterAnnotations = item.putArray("parameterAnnotations");
      for (List<JavacSourceSymbolIndex.AnnotationInfo> parameter
          : member.parameterAnnotations()) {
        parameterAnnotations.add(annotations(parameter));
      }
      ObjectNode position = item.putObject("position");
      JavacSourceSymbolIndex.MemberPosition span = member.position();
      position.put("startLine", span == null ? -1 : span.startLine());
      position.put("endLine", span == null ? -1 : span.endLine());
      position.put("startOffset", span == null ? -1 : span.startOffset());
      position.put("endOffset", span == null ? -1 : span.endOffset());
    }
    return items;
  }

  private static long startOffset(JavacSourceSymbolIndex.MemberInfo member) {
    JavacSourceSymbolIndex.MemberPosition span = member.position();
    return span == null ? -1 : span.startOffset();
  }

  private static ArrayNode annotations(
      List<JavacSourceSymbolIndex.AnnotationInfo> annotations) {
    ArrayNode items = MAPPER.createArrayNode();
    List<JavacSourceSymbolIndex.AnnotationInfo> ordered = new ArrayList<>(annotations);
    ordered.sort(Comparator.comparing(
        JavacSourceSymbolIndex.AnnotationInfo::canonicalName));
    for (JavacSourceSymbolIndex.AnnotationInfo annotation : ordered) {
      ObjectNode item = items.addObject();
      item.put("canonicalName", annotation.canonicalName());
      ObjectNode values = item.putObject("values");
      annotation.values().keySet().stream().sorted()
          .forEach(key -> values.put(key, annotation.values().get(key)));
    }
    return items;
  }

  private static ArrayNode diagnostics(JavacSourceSymbolIndex index) {
    List<JavacSourceSymbolIndex.IndexDiagnostic> rows =
        new ArrayList<>(index.diagnostics());
    rows.sort(Comparator
        .comparing((JavacSourceSymbolIndex.IndexDiagnostic row) -> row.code())
        .thenComparing(JavacSourceSymbolIndex.IndexDiagnostic::path)
        .thenComparingLong(JavacSourceSymbolIndex.IndexDiagnostic::line)
        .thenComparingLong(JavacSourceSymbolIndex.IndexDiagnostic::column)
        .thenComparing(JavacSourceSymbolIndex.IndexDiagnostic::message));
    ArrayNode items = MAPPER.createArrayNode();
    for (JavacSourceSymbolIndex.IndexDiagnostic row : rows) {
      ObjectNode item = items.addObject();
      item.put("code", row.code());
      item.put("message", row.message());
      item.put("path", row.path());
      item.put("line", row.line());
      item.put("column", row.column());
    }
    return items;
  }

  private static Path writeSources(Path workRoot,
      Java25ResolverObservationCatalog.Cell cell) throws IOException {
    Path root = workRoot.resolve(cell.id());
    Path sourceRoot = root.resolve("src/main/java");
    for (Map.Entry<String, String> entry : cell.sources().entrySet()) {
      Path file = sourceRoot.resolve(entry.getKey());
      Files.createDirectories(file.getParent());
      Files.writeString(file, entry.getValue(), StandardCharsets.UTF_8);
    }
    return sourceRoot;
  }

  private static AnalysisContext context(Path workRoot,
      Java25ResolverObservationCatalog.Cell cell, Path sourceRoot) {
    Path root = workRoot.resolve(cell.id());
    return AnalysisContext.builder()
        .id("java25-resolver-observation-" + cell.id())
        .framework(AnalysisContext.Framework.SPRING_BOOT)
        .frameworkVersion("2.7.18")
        .fixtureId("java25-resolver-observation")
        .javaRelease(25)
        .repositoryRoot(root)
        .applicationClasses(root.resolve("classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
  }
}
