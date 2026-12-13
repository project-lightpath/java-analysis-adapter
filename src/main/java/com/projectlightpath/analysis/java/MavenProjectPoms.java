package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

/**
 * Secure POM reading, repository policy, and profile-activation policy
 * (#244). Raw-POM dependency extraction was REPLACED by the effective-model
 * extraction (PLAN-244 D9): dependencyManagement, parent inheritance,
 * property interpolation, exclusions, and typed dependencies only exist on
 * the built model (see {@link SeededEffectiveModel}); the raw POM is read
 * here for repository validation and the D13 pre-scan.
 */
final class MavenProjectPoms {

  /**
   * One direct dependency of the effective model: type/classifier/exclusions
   * carried through so resolution matches real-Maven semantics (CR7/CR8/CR9,
   * PLAN-244 D9).
   */
  record Exclusion(String groupId, String artifactId) {}

  record MavenDependency(
      String groupId, String artifactId, String version, String classifier,
      String type, String scope, List<Exclusion> exclusions) {}

  private MavenProjectPoms() {}

  /** Read a POM with the hardened parser; a missing/broken POM is coded. */
  static Document readPom(Path pom) {
    return readPom(pom, "POM");
  }

  /** Read a POM with the hardened parser under a caller-named label. */
  static Document readPom(Path pom, String label) {
    // REVIEW_244_3 R-F3: ONE physical read - the bytes the hardened reader
    // approves are the bytes the model builder consumes; parse the SAME
    // text rather than re-opening the file.
    return readPomDocument(readPomText(pom, label), label);
  }

  /**
   * Parse POM TEXT with the hardened reader (no doctype, no external
   * entities, namespace-aware) - the single-read parse path for
   * already-admitted text (REVIEW_244_3 R-F3).
   */
  static Document readPomDocument(String text, String label) {
    try {
      DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
      factory.setNamespaceAware(true);
      factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
      factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
      factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
      factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
      factory.setXIncludeAware(false);
      factory.setExpandEntityReferences(false);
      DocumentBuilder builder = factory.newDocumentBuilder();
      return builder.parse(new java.io.ByteArrayInputStream(
          text.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    } catch (ParserConfigurationException | SAXException | IOException error) {
      throw new MavenEvidenceFailure("invalid_pom",
          "cannot read " + label + ": " + error.getMessage(), error);
    }
  }

  /**
   * Raw text of a POM read under the same admission contract as
   * {@link #readPom(Path, String)} (the model builder's own reader is NOT
   * the hardened parser - PLAN-244 K5: the hardened read happens first over
   * the same bytes). The decode is STRICT (REVIEW_244_3 R2-F2): malformed
   * UTF-8 is a coded invalid_pom rejection, never a silently
   * U+FFFD-mutated text whose bytes no longer match what was admitted.
   */
  static String readPomText(Path pom, String label) {
    if (pom == null || !pom.isAbsolute()) {
      throw new MavenEvidenceFailure("invalid_path",
          label + " path must be absolute: " + pom);
    }
    if (!Files.isRegularFile(pom, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
      throw new MavenEvidenceFailure("invalid_pom",
          label + " must be a regular non-symlink file: " + pom);
    }
    byte[] bytes;
    try {
      bytes = Files.readAllBytes(pom);
    } catch (IOException error) {
      throw new MavenEvidenceFailure("invalid_pom",
          "cannot read " + label + " " + pom + ": " + error.getMessage(), error);
    }
    try {
      return java.nio.charset.StandardCharsets.UTF_8.newDecoder()
          .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
          .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
          .decode(java.nio.ByteBuffer.wrap(bytes)).toString();
    } catch (java.nio.charset.CharacterCodingException error) {
      throw new MavenEvidenceFailure("invalid_pom",
          label + " is not valid UTF-8: " + pom, error);
    }
  }

  /**
   * PLAN-244 D13 pre-scan: a profile whose activation carries {@code os} or
   * {@code file} can never be replayed deterministically - the os activator
   * decides from the HOST's constants under the empty-system-properties
   * policy (the Os.OS_NAME fallback), and file activation reads the HOST
   * filesystem - so both are coded rejections BEFORE model building, never
   * silent host-dependent row decisions.
   */
  static void rejectActivatorProfiles(Document document) {
    NodeList profiles = document.getDocumentElement()
        .getElementsByTagNameNS("*", "profile");
    for (int index = 0; index < profiles.getLength(); index++) {
      if (!(profiles.item(index) instanceof Element profile)) {
        continue;
      }
      Element activation = childElement(profile, "activation");
      if (activation == null) {
        continue;
      }
      String id = childText(profile, "id");
      if (childElement(activation, "os") != null) {
        throw new MavenEvidenceFailure("profile_activation_unsupported",
            "profile " + (id.isEmpty() ? "<anonymous>" : id) + " uses an os "
                + "activation the helper cannot replay deterministically");
      }
      if (childElement(activation, "file") != null) {
        throw new MavenEvidenceFailure("profile_activation_unsupported",
            "profile " + (id.isEmpty() ? "<anonymous>" : id) + " uses a file "
                + "activation the helper cannot replay deterministically");
      }
    }
  }

  /**
   * POM-declared repositories must be file: URLs under the seeded
   * repository; a network or escaping repository is rejected before any
   * resolver machinery is constructed.
   */
  static void validateProjectRepositories(Document document, Path seededRepository) {
    NodeList repositories = document.getDocumentElement()
        .getElementsByTagNameNS("*", "repository");
    for (int index = 0; index < repositories.getLength(); index++) {
      Node node = repositories.item(index);
      if (!(node instanceof Element repository)) {
        continue;
      }
      String url = childText(repository, "url");
      if (url.startsWith("http:") || url.startsWith("https:")) {
        throw new MavenEvidenceFailure("remote_repository_forbidden",
            "project POM declares a network repository: " + url);
      }
      if (!url.startsWith("file:")) {
        throw new MavenEvidenceFailure("remote_repository_forbidden",
            "project POM declares a non-file repository: " + url);
      }
      Path path;
      try {
        path = Path.of(URI.create(url)).toAbsolutePath().normalize();
      } catch (IllegalArgumentException error) {
        throw new MavenEvidenceFailure("remote_repository_forbidden",
            "project POM declares an invalid file repository: " + url, error);
      }
      if (!path.startsWith(seededRepository.toAbsolutePath().normalize())) {
        throw new MavenEvidenceFailure("remote_repository_forbidden",
            "project POM file repository escapes the seeded repository: " + url);
      }
    }
  }

  /**
   * Text of the first child element with the name, with ALL whitespace runs
   * DELETED (Go-reference parity: the deleted helper used the same
   * replaceAll("\\s+","") collapse-with-deletion, and internal whitespace is
   * illegal in every consumed value - GAV/scope/URL text; Java's regex \s is
   * the ASCII set, which suffices for those surfaces).
   */
  static String childText(Element parent, String name) {
    for (Node child = parent.getFirstChild(); child != null;
        child = child.getNextSibling()) {
      if (child instanceof Element element && localName(element).equals(name)) {
        return element.getTextContent().replaceAll("\\s+", "").trim();
      }
    }
    return "";
  }

  /** First child element with the given local name, or null. */
  static Element childElement(Element parent, String name) {
    for (Node child = parent.getFirstChild(); child != null;
        child = child.getNextSibling()) {
      if (child instanceof Element element && localName(element).equals(name)) {
        return element;
      }
    }
    return null;
  }

  static String localName(Element element) {
    return element.getLocalName() == null ? element.getNodeName() : element.getLocalName();
  }
}
