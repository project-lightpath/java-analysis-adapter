package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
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

  // E6 (CR1/D7): element-TEXT absolute paths - `>` opens the delimiter set.
  // The old pattern missed BOTH the `>`-preceded multi-segment arm AND the
  // single-segment arm; each cell below would have passed unchanged before
  // the fix (probed: canonicalBytes returned host-dependent bytes).
  @Test
  void e6ElementTextAbsolutePathsRejected() throws IOException {
    Path root = Files.createTempDirectory("e6-");
    Path effective = Files.createFile(root.resolve("effective.xml"));
    Files.writeString(effective,
        "<project><build><directory>/opt/build</directory></build></project>");
    MavenEvidenceFailure failure = assertThrows(MavenEvidenceFailure.class,
        () -> EffectivePomCanonicalizer.canonicalBytes(
            effective, root + "/pom.xml", root + "/s"));
    assertEquals("unstable_effective_pom_path", failure.code());
  }

  // E6b (CR1/D7): single-segment absolute paths, in text and attribute
  // positions (the >=1-segment loosening extends attribute matches too -
  // round-4 F8).
  @Test
  void e6bSingleSegmentTextAndAttributeRejected() throws IOException {
    Path root = Files.createTempDirectory("e6b-");
    Path effective = Files.createFile(root.resolve("effective.xml"));
    Files.writeString(effective,
        "<project><build><directory>/opt</directory></build></project>");
    assertEquals("unstable_effective_pom_path", assertThrows(MavenEvidenceFailure.class,
        () -> EffectivePomCanonicalizer.canonicalBytes(
            effective, root + "/pom.xml", root + "/s")).code());
    Path attrEffective = Files.createFile(root.resolve("attr.xml"));
    Files.writeString(attrEffective, "<project><a value=\"/opt\"/></project>");
    assertEquals("unstable_effective_pom_path", assertThrows(MavenEvidenceFailure.class,
        () -> EffectivePomCanonicalizer.canonicalBytes(
            attrEffective, root + "/pom.xml", root + "/s")).code());
  }

  // E6c (CR1/D7 negative arms): the delimiter extension must not fire on
  // non-path `>`-followed content: self-closing tags supply no segment
  // characters after the delimiter slash, and plain closing tags are
  // protected because `<` is deliberately NOT a delimiter. REVIEW_244_3
  // R-F4: the LITERAL self-close input is present too - c14n expands it to
  // the open+close pair, and the expansion itself is pinned.
  @Test
  void e6cClosingAndSelfClosingTagsPass() throws IOException {
    Path root = Files.createTempDirectory("e6c-");
    Path expanded = Files.createFile(root.resolve("expanded.xml"));
    Files.writeString(expanded,
        "<project><selfclose></selfclose><a>1</a><b><c>x</c></b></project>");
    Path literal = Files.createFile(root.resolve("literal.xml"));
    Files.writeString(literal,
        "<project><selfclose/><a>1</a><b><c>x</c></b></project>");
    for (Path effective : List.of(expanded, literal)) {
      String canonical = new String(EffectivePomCanonicalizer.canonicalBytes(
          effective, root + "/pom.xml", root + "/s"),
          java.nio.charset.StandardCharsets.UTF_8);
      // c14n11 expands empty elements: <selfclose/> canonicalizes to the
      // open+close pair; the self-close slash leaves no delimiter-led path
      // arm either way.
      assertEquals("<project><selfclose></selfclose><a>1</a><b><c>x</c></b></project>",
          canonical);
    }
  }

  // E6d (CR1/D7 negative arm): an http URL in text never matches - the `//`
  // of the authority is not delimiter-led.
  @Test
  void e6dHttpUrlInTextPasses() throws IOException {
    Path root = Files.createTempDirectory("e6d-");
    Path effective = Files.createFile(root.resolve("effective.xml"));
    Files.writeString(effective,
        "<project><a>see http://example.com/x</a></project>");
    String canonical = new String(EffectivePomCanonicalizer.canonicalBytes(
        effective, root + "/pom.xml", root + "/s"),
        java.nio.charset.StandardCharsets.UTF_8);
    assertEquals("<project><a>see http://example.com/x</a></project>", canonical);
  }

  // E7 (CR2/D8): admission and read must name the SAME file - a
  // non-canonical spelling through a symlinked ancestor is REJECTED, not
  // normalized to a lexical sibling the checks never approved.
  @Test
  void e7NonCanonicalSpellingThroughSymlinkAncestorRejected() throws IOException {
    Path root = Files.createTempDirectory("e7-");
    Path realDirectory = Files.createDirectories(root.resolve("real"));
    Path admitted = Files.createFile(realDirectory.resolve("effective.xml"));
    Files.writeString(admitted, "<r><a>1</a></r>");
    java.nio.file.Files.createSymbolicLink(root.resolve("link"), realDirectory);
    Path nonCanonical = root.resolve("link/../link/../real/effective.xml");
    MavenEvidenceFailure failure = assertThrows(MavenEvidenceFailure.class,
        () -> EffectivePomCanonicalizer.canonicalBytes(
            nonCanonical, root + "/pom.xml", root + "/s"));
    assertEquals("invalid_path", failure.code());
    assertTrue(failure.getMessage().contains("canonical spelling"), failure.getMessage());
  }

  // E7b1 (control, G5): a CANONICAL spelling whose FINAL component is a
  // symlink is rejected by the pre-existing admission contract.
  @Test
  void e7b1FinalComponentSymlinkRejected() throws IOException {
    Path root = Files.createTempDirectory("e7b1-");
    Path target = Files.createFile(root.resolve("real.xml"));
    Files.writeString(target, "<r><a>1</a></r>");
    java.nio.file.Files.createSymbolicLink(root.resolve("effective.xml"), target);
    MavenEvidenceFailure failure = assertThrows(MavenEvidenceFailure.class,
        () -> EffectivePomCanonicalizer.canonicalBytes(
            root.resolve("effective.xml"), root + "/pom.xml", root + "/s"));
    assertEquals("invalid_path", failure.code());
  }

  // E7b2 (control, G5 - the documented residual): a canonical spelling
  // whose ANCESTOR is a symlink is FOLLOWED and accepted - the
  // final-component-only non-symlink contract, enumerated in PLAN-244 G5.
  @Test
  void e7b2AncestorSymlinkFollowedAccepted() throws IOException {
    Path root = Files.createTempDirectory("e7b2-");
    Path realDirectory = Files.createDirectories(root.resolve("real"));
    Path effective = Files.createFile(realDirectory.resolve("effective.xml"));
    Files.writeString(effective, "<r><a>1</a></r>");
    java.nio.file.Files.createSymbolicLink(root.resolve("link"), realDirectory);
    String canonical = new String(EffectivePomCanonicalizer.canonicalBytes(
        root.resolve("link").resolve("effective.xml"), root + "/pom.xml", root + "/s"),
        java.nio.charset.StandardCharsets.UTF_8);
    assertEquals("<r><a>1</a></r>", canonical);
  }
}
