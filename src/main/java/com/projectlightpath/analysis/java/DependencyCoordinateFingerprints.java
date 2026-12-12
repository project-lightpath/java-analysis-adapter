package com.projectlightpath.analysis.java;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Pure port of the VPE manifest fingerprint over coordinate rows (#244,
 * PLAN-244 F1 rescoping): FingerprintValues over the base plus, per row,
 * its identity label and coordinate tuple. Called with the context's
 * provenance base and repository root - inputs VPE owns and supplies;
 * no envelope emission, no filesystem I/O.
 */
final class DependencyCoordinateFingerprints {

  private static final Comparator<Label> LABEL_ORDER = Comparator
      .comparing(Label::label, MavenEvidenceJson.byteOrder())
      .thenComparing(label -> label.row().groupId(), MavenEvidenceJson.byteOrder())
      .thenComparing(label -> label.row().artifactId(), MavenEvidenceJson.byteOrder())
      .thenComparing(label -> label.row().version(), MavenEvidenceJson.byteOrder())
      .thenComparing(label -> label.row().classifier(), MavenEvidenceJson.byteOrder())
      .thenComparing(label -> label.row().fingerprint(), MavenEvidenceJson.byteOrder());

  /** One manifest row in wire shape. */
  record ManifestRow(
      String classpathEntry,
      String groupId,
      String artifactId,
      String version,
      String classifier,
      String fingerprint) {}

  private record Label(String label, ManifestRow row) {}

  private DependencyCoordinateFingerprints() {}

  /**
   * The manifest fingerprint: rows labeled repo:/external: and stable-sorted
   * by (label, tuple) byte-wise, then hashed over the base first and, per
   * row, (label, groupId, artifactId, version, classifier, fingerprint),
   * each value NUL-terminated (VPE FingerprintValues).
   */
  static String fingerprint(String base, List<ManifestRow> rows, Path root) {
    List<Label> labeled = new ArrayList<>(rows.size());
    Path absoluteRoot = root.toAbsolutePath().normalize();
    for (ManifestRow row : rows) {
      labeled.add(new Label(identity(absoluteRoot, row), row));
    }
    labeled.sort(LABEL_ORDER);
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      writeValue(digest, base);
      for (Label label : labeled) {
        writeValue(digest, label.label());
        writeValue(digest, label.row().groupId());
        writeValue(digest, label.row().artifactId());
        writeValue(digest, label.row().version());
        writeValue(digest, label.row().classifier());
        writeValue(digest, label.row().fingerprint());
      }
      return MavenArtifactDigests.hex(digest.digest());
    } catch (NoSuchAlgorithmException error) {
      throw new IllegalStateException("SHA-256 is unavailable", error);
    }
  }

  private static String identity(Path root, ManifestRow row) {
    Path entry = Path.of(row.classpathEntry()).toAbsolutePath().normalize();
    if (entry.startsWith(root)) {
      return "repo:" + root.relativize(entry).toString().replace('\\', '/');
    }
    if (row.fingerprint().isEmpty()) {
      throw new MavenEvidenceFailure("external_row_requires_fingerprint",
          "an external coordinate row requires an artifact fingerprint: "
              + row.classpathEntry());
    }
    return "external:" + row.fingerprint();
  }

  private static void writeValue(MessageDigest digest, String value) {
    byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
    digest.update(bytes);
    digest.update((byte) 0);
  }
}
