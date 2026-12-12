package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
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

/** Secure POM reading, dependency extraction, and repository policy (#244). */
final class MavenProjectPoms {

  /** One direct dependency declaration of a project or active profile. */
  record MavenDependency(
      String groupId, String artifactId, String version, String classifier, String scope) {}

  private MavenProjectPoms() {}

  /** Read a POM with the hardened parser; a missing/broken POM is coded. */
  static Document readPom(Path pom) {
    if (pom == null || !pom.isAbsolute()) {
      throw new MavenEvidenceFailure("invalid_path",
          "project POM path must be absolute: " + pom);
    }
    if (!Files.isRegularFile(pom, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
      throw new MavenEvidenceFailure("invalid_pom",
          "project POM must be a regular non-symlink file: " + pom);
    }
    try (InputStream input = Files.newInputStream(
        pom, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
      DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
      factory.setNamespaceAware(true);
      factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
      factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
      factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
      factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
      factory.setXIncludeAware(false);
      factory.setExpandEntityReferences(false);
      DocumentBuilder builder = factory.newDocumentBuilder();
      return builder.parse(input);
    } catch (IOException | ParserConfigurationException | SAXException error) {
      throw new MavenEvidenceFailure("invalid_pom",
          "cannot read POM " + pom + ": " + error.getMessage(), error);
    }
  }

  /** Direct + active-profile dependency declarations (scope defaults compile). */
  static List<MavenDependency> directDependencies(
      Document document, List<String> activeProfiles) {
    List<MavenDependency> dependencies = new ArrayList<>();
    Element project = document.getDocumentElement();
    collectDependenciesFromChildren(project, dependencies);
    NodeList profiles = project.getElementsByTagNameNS("*", "profile");
    for (int index = 0; index < profiles.getLength(); index++) {
      Node node = profiles.item(index);
      if (!(node instanceof Element profile)) {
        continue;
      }
      String id = childText(profile, "id");
      if (!activeProfiles.contains(id)) {
        continue;
      }
      collectDependenciesFromChildren(profile, dependencies);
    }
    return List.copyOf(dependencies);
  }

  private static void collectDependenciesFromChildren(
      Element parent, List<MavenDependency> target) {
    for (Node child = parent.getFirstChild(); child != null;
        child = child.getNextSibling()) {
      if (!(child instanceof Element element)
          || !localName(element).equals("dependencies")) {
        continue;
      }
      for (Node dependencyNode = element.getFirstChild(); dependencyNode != null;
          dependencyNode = dependencyNode.getNextSibling()) {
        if (!(dependencyNode instanceof Element dependencyElement)
            || !localName(dependencyElement).equals("dependency")) {
          continue;
        }
        String scope = childText(dependencyElement, "scope");
        if (scope.isEmpty()) {
          scope = "compile";
        }
        String group = childText(dependencyElement, "groupId");
        String artifact = childText(dependencyElement, "artifactId");
        String version = childText(dependencyElement, "version");
        if (!group.isEmpty() && !artifact.isEmpty() && !version.isEmpty()) {
          target.add(new MavenDependency(group, artifact, version,
              childText(dependencyElement, "classifier"), scope));
        }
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

  static String localName(Element element) {
    return element.getLocalName() == null ? element.getNodeName() : element.getLocalName();
  }
}
