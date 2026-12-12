package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * Effective-POM canonicalization cells of PLAN-244 (E1-E5). RED_244.
 */
class EffectivePomCanonicalizerTest {

  private static final MavenEvidenceTestEnvironment ENV =
      MavenEvidenceTestEnvironment.instance();

  // E1: SUCCESS - exact canonical bytes and fingerprint for a small
  // effective POM whose workspace and seeded spellings are replaced.
  @Test
  void e1CanonicalBytesPinned() throws IOException {
    Path effective = Files.createTempFile("effective", ".xml");
    String workspace = ENV.workspace().toString();
    String seeded = ENV.seededRepository().toString();
    Files.writeString(effective, """
        <project xmlns="http://maven.apache.org/POM/4.0.0">\r
          <groupId>com.example</groupId>\r
          <build>\r
            <directory>%s/target</directory>\r
          </build>\r
          <repositories>\r
            <repository>\r
              <url>file:%s</url>\r
            </repository>\r
          </repositories>\r
        </project>\r
        """.formatted(workspace, seeded));
    byte[] canonical = EffectivePomCanonicalizer.canonicalBytes(
        effective, workspace + "/pom.xml", seeded);
    String expected = "<project><groupId>com.example</groupId><build><directory>"
        + "${workspace}/target</directory></build><repositories><repository>"
        + "<url>file:${seeded-repository}</url></repository></repositories></project>";
    assertArrayEquals(expected.getBytes(java.nio.charset.StandardCharsets.UTF_8), canonical);
    assertEquals(MavenArtifactDigests.sha256Hex(canonical),
        EffectivePomCanonicalizer.fingerprint(effective, workspace + "/pom.xml", seeded));
  }

  // E2: replacement ORDER (seeded first, then workspace, then the POM
  // spelling) over normalized forward-slash spellings (F18).
  @Test
  void e2ReplacementOrderAndNormalizedSpellings() throws IOException {
    Path root = Files.createTempDirectory("e2-");
    Path effective = Files.createFile(root.resolve("effective.xml"));
    Files.writeString(effective, "<r><p>W/pom.xml</p><s>S</s><w>W</w></r>".replace("S", root + "/s").replace("W", root + "/w"));
    // Deliberately non-canonical request spellings (trailing slash on the
    // seeded path): the replacement still matches the cleaned spelling.
    String canonical = new String(EffectivePomCanonicalizer.canonicalBytes(
        effective, root + "/w/pom.xml", root + "/s/"), java.nio.charset.StandardCharsets.UTF_8);
    assertEquals("<r><p>${workspace}/pom.xml</p><s>${seeded-repository}</s><w>${workspace}</w></r>",
        canonical);
  }

  // E2-occurrence-overlap: a path spelled as BOTH workspace and seeded.
  // The seeded replacement wins (it runs first).
  @Test
  void e2OverlapSeededWins() throws IOException {
    Path root = Files.createTempDirectory("e2o-");
    Path effective = Files.createFile(root.resolve("effective.xml"));
    Files.writeString(effective, "<r><p>ROOT</p></r>".replace("ROOT", root.toString()));
    String canonical = new String(EffectivePomCanonicalizer.canonicalBytes(
        effective, root + "/pom.xml", root.toString()),
        java.nio.charset.StandardCharsets.UTF_8);
    assertEquals("<r><p>${seeded-repository}</p></r>", canonical);
  }

  // E2b: prefix-overlap boundary - a seeded path that is a strict prefix of
  // a longer differing path corrupts via plain substring replacement;
  // reference behavior pinned, not normalized away (F10).
  @Test
  void e2bPrefixOverlapPinned() throws IOException {
    Path root = Files.createTempDirectory("e2b-");
    Path seeded = Files.createDirectories(root.resolve("repo"));
    Path effective = Files.createFile(root.resolve("effective.xml"));
    Files.writeString(effective, "<r><p>PATH/repository</p></r>".replace("PATH", root.toString()));
    String canonical = new String(EffectivePomCanonicalizer.canonicalBytes(
        effective, root + "/pom.xml", seeded.toString()),
        java.nio.charset.StandardCharsets.UTF_8);
    assertEquals("<r><p>${seeded-repository}sitory</p></r>", canonical);
  }

  // E2c: single-character path component cell.
  @Test
  void e2cSingleCharacterComponents() throws IOException {
    Path root = Files.createTempDirectory("e2c-");
    Path seeded = Files.createDirectories(root.resolve("r"));
    Path effective = Files.createFile(root.resolve("effective.xml"));
    Files.writeString(effective, "<r><p>R</p></r>".replace("R", seeded.toString()));
    String canonical = new String(EffectivePomCanonicalizer.canonicalBytes(
        effective, root + "/p", seeded.toString()),
        java.nio.charset.StandardCharsets.UTF_8);
    assertEquals("<r><p>${seeded-repository}</p></r>", canonical);
  }

  // E3: a leftover host absolute path (after the quote of an attribute
  // value, the pattern's leading-context class) is an unstable replay
  // path: coded failure, never a host-specific digest.
  @Test
  void e3UnstableAbsolutePathRejected() throws IOException {
    Path effective = Files.createTempFile("effective", ".xml");
    String workspace = ENV.workspace().toString();
    String seeded = ENV.seededRepository().toString();
    Files.writeString(effective,
        "<project><launcher><jvmArg value=\"/usr/local/lib/jvm/\">x</jvmArg></launcher></project>");
    MavenEvidenceFailure failure = assertThrows(MavenEvidenceFailure.class,
        () -> EffectivePomCanonicalizer.canonicalBytes(
            effective, workspace + "/pom.xml", seeded));
    assertEquals("unstable_effective_pom_path", failure.code());
  }

  // E5: a CRLF-only effective POM digests identically to its LF twin.
  @Test
  void e5CrlfTwinDigestsEqual() throws IOException {
    Path root = Files.createTempDirectory("e4-");
    Path crlf = Files.createFile(root.resolve("crlf.xml"));
    Path lf = Files.createFile(root.resolve("lf.xml"));
    Files.writeString(crlf, "<r>\r\n  <a>1</a>\r\n</r>\r\n");
    Files.writeString(lf, "<r>\n  <a>1</a>\n</r>\n");
    String crlfFp = EffectivePomCanonicalizer.fingerprint(crlf, root + "/pom.xml", root + "/s");
    String lfFp = EffectivePomCanonicalizer.fingerprint(lf, root + "/pom.xml", root + "/s");
    assertEquals(crlfFp, lfFp);
  }
}
