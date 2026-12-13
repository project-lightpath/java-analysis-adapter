package com.projectlightpath.analysis.java;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Classpath occurrence and coordinate-row construction (#244): position-stable
 * occurrences with first-ownership, one row per DISTINCT self-canonically
 * spelled classpath entry, artifact digests over resolved coordinates,
 * VERBATIM response spellings (F-3.1: the response echoes the request
 * spelling, so VPE's string-equality occurrence validation holds).
 */
final class MavenEvidenceRows {

  /** One response occurrence; classpathEntry echoes the request spelling. */
  record Occurrence(String classpathEntry, int occurrenceIndex, int ownerIndex) {}

  /** One response row; classpathEntry echoes the request spelling. */
  record Row(
      String classpathEntry,
      int firstOccurrenceIndex,
      String groupId,
      String artifactId,
      String version,
      String classifier,
      String fingerprint) {}

  /** Occurrences in classpath order plus rows byte-sorted by path. */
  record Result(List<Occurrence> occurrences, List<Row> rows) {}

  private MavenEvidenceRows() {}

  /** Build occurrences and rows for the request over the resolved artifacts. */
  static Result build(
      MavenEvidenceRequest request,
      List<SeededRuntimeResolver.ResolvedArtifact> artifacts) {
    Map<String, SeededRuntimeResolver.Coordinate> byArtifactPath = new HashMap<>();
    for (SeededRuntimeResolver.ResolvedArtifact artifact : artifacts) {
      byArtifactPath.putIfAbsent(artifact.artifactFile().toString(), artifact.coordinate());
    }
    List<Occurrence> occurrences = new ArrayList<>();
    Map<String, Integer> firstOwner = new LinkedHashMap<>();
    Map<String, Row> rowsByPath = new LinkedHashMap<>();
    List<MavenEvidenceRequest.Occurrence> supplied = request.occurrences();
    for (int index = 0; index < supplied.size(); index++) {
      String entry = supplied.get(index).classpathEntry();
      String normalized = Path.of(entry).toAbsolutePath().normalize().toString();
      SeededRuntimeResolver.Coordinate coordinate = byArtifactPath.get(normalized);
      if (coordinate == null) {
        throw new MavenEvidenceFailure("classpath_coordinate_mismatch",
            "classpath entry is not a resolved runtime artifact: " + entry);
      }
      Integer existingOwner = firstOwner.get(entry);
      int owner = existingOwner == null ? index : existingOwner;
      firstOwner.putIfAbsent(entry, owner);
      if (!rowsByPath.containsKey(entry)) {
        rowsByPath.put(entry, new Row(entry, owner, coordinate.groupId(),
            coordinate.artifactId(), coordinate.version(), coordinate.classifier(),
            MavenArtifactDigests.sha256File(Path.of(entry))));
      }
      occurrences.add(new Occurrence(entry, index, owner));
    }
    List<Row> rows = new ArrayList<>(rowsByPath.values());
    rows.sort((left, right) -> MavenEvidenceJson.compareBytes(
        left.classpathEntry().getBytes(StandardCharsets.UTF_8),
        right.classpathEntry().getBytes(StandardCharsets.UTF_8)));
    return new Result(List.copyOf(occurrences), List.copyOf(rows));
  }

  /** The response wire shape of one occurrence (ordered map for clarity;
   * the canonical writer sorts keys anyway). */
  static Map<String, Object> occurrenceWire(Occurrence occurrence) {
    Map<String, Object> wire = new LinkedHashMap<>();
    wire.put("classpathEntry", occurrence.classpathEntry());
    wire.put("occurrenceIndex", occurrence.occurrenceIndex());
    wire.put("ownerIndex", occurrence.ownerIndex());
    return wire;
  }

  /** The response wire shape of one row (empty classifier omitted). */
  static Map<String, Object> rowWire(Row row) {
    Map<String, Object> wire = new LinkedHashMap<>();
    wire.put("classpathEntry", row.classpathEntry());
    wire.put("firstOccurrenceIndex", row.firstOccurrenceIndex());
    wire.put("groupId", row.groupId());
    wire.put("artifactId", row.artifactId());
    wire.put("version", row.version());
    if (!row.classifier().isEmpty()) {
      wire.put("classifier", row.classifier());
    }
    wire.put("fingerprint", row.fingerprint());
    return wire;
  }
}
