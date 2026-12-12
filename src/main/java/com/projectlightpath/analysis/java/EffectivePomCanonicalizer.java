package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.regex.Pattern;

/**
 * Effective-POM canonicalization and fingerprint (#244): normalized-spelling
 * replacement of the seeded-repository, workspace, and project-POM spellings
 * in the GO order (seeded, then workspace, then the POM spelling - F18),
 * c14n11-v1 canonicalization, unstable-absolute-path rejection, then SHA-256.
 */
final class EffectivePomCanonicalizer {

  /** Host-absolute paths a disposable container would rewrite underneath us. */
  private static final Pattern UNSTABLE_PATH = Pattern.compile(
      "(?:^|[\\x20\\t\\r\\n=\"'(])/[A-Za-z0-9._-]+(?:/[A-Za-z0-9._-]+)+");

  private EffectivePomCanonicalizer() {}

  /** The canonical bytes the fingerprint is taken over (auditable preimage). */
  static byte[] canonicalBytes(Path effectivePom, String projectPom, String seededRepository) {
    Path effective = admit(effectivePom, "effective POM");
    String text = read(effective);
    text = text.replace("\r\n", "\n").replace('\r', '\n');
    Path project = Path.of(projectPom).toAbsolutePath().normalize();
    Path workspace = project.getParent();
    Path seeded = Path.of(seededRepository).toAbsolutePath().normalize();
    text = text.replace(seeded.toString(), "${seeded-repository}");
    if (workspace != null) {
      text = text.replace(workspace.toString(), "${workspace}");
    }
    text = text.replace(project.toString(), "${workspace}/pom.xml");
    byte[] canonical = XmlC14n.canonicalize(text);
    if (UNSTABLE_PATH.matcher(new String(canonical, StandardCharsets.UTF_8)).find()) {
      throw new MavenEvidenceFailure("unstable_effective_pom_path",
          "the canonical effective POM contains a host-absolute path that would "
              + "not survive a disposable container remount: " + effectivePom);
    }
    return canonical;
  }

  /** SHA-256 of the canonical effective POM; every rejection is coded. */
  static String fingerprint(Path effectivePom, String projectPom, String seededRepository) {
    return MavenArtifactDigests.sha256Hex(
        canonicalBytes(effectivePom, projectPom, seededRepository));
  }

  private static Path admit(Path path, String label) {
    if (path == null || !path.isAbsolute()) {
      throw new MavenEvidenceFailure("invalid_path",
          label + " path must be absolute: " + path);
    }
    if (Files.isSymbolicLink(path)) {
      throw new MavenEvidenceFailure("invalid_path",
          label + " path must not be a symlink: " + path);
    }
    if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
      throw new MavenEvidenceFailure("invalid_path",
          label + " must be a regular non-symlink file: " + path);
    }
    return path.normalize();
  }

  private static String read(Path path) {
    try {
      return Files.readString(path, StandardCharsets.UTF_8);
    } catch (IOException error) {
      throw new MavenEvidenceFailure("effective_pom_unavailable",
          "cannot read effective POM " + path + ": " + error.getMessage(), error);
    }
  }
}
