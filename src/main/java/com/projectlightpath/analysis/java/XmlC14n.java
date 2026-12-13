package com.projectlightpath.analysis.java;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.xml.sax.SAXException;

/**
 * The owned c14n11-v1 XML canonicalizer (#244, PLAN-244 D1): the byte rules
 * of the deleted Go reference, ported over a secure DOM parse, plus the
 * fail-closed raw-lexical guard for the constructs a conforming DOM cannot
 * represent faithfully: literal TAB/CR/LF inside attribute values ({@code
 * unstable_xml_lexeme}, F6/F13), duplicate rendered attribute names (F16),
 * a leading BOM and non-UTF-8 encoding declarations ({@code
 * invalid_xml_encoding}, F17/F-3.2).
 */
final class XmlC14n {

  private static final String XSI_NAMESPACE = "http://www.w3.org/2001/XMLSchema-instance";
  private static final Pattern ENCODING_PATTERN = Pattern.compile(
      "encoding\\s*=\\s*[\"']([^\"']*)[\"']");

  private XmlC14n() {}

  /** Canonicalize well-formed XML text; every rejection is coded. */
  static byte[] canonicalize(String xml) {
    String normalized = xml.replace("\r\n", "\n").replace('\r', '\n');
    new XmlRawLexicalGuard(normalized).check();
    Document document = parse(normalized);
    Element root = document.getDocumentElement();
    StringBuilder output = new StringBuilder();
    writeElement(root, output);
    return output.toString().getBytes(StandardCharsets.UTF_8);
  }

  private static Document parse(String xml) {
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
      return builder.parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
    } catch (ParserConfigurationException | SAXException | java.io.IOException error) {
      throw new MavenEvidenceFailure("invalid_xml",
          "cannot parse XML: " + error.getMessage(), error);
    }
  }

  private static void writeElement(Element element, StringBuilder output) {
    output.append('<').append(element.getLocalName());
    List<String[]> attributes = renderAttributes(element);
    checkDuplicateRenderedNames(attributes);
    for (String[] attribute : attributes) {
      output.append(' ').append(attribute[0]).append("=\"")
          .append(escape(attribute[1])).append('"');
    }
    output.append('>');
    for (Node child = element.getFirstChild(); child != null;
        child = child.getNextSibling()) {
      if (child instanceof Element childElement) {
        writeElement(childElement, output);
      } else if (child.getNodeType() == Node.TEXT_NODE
          || child.getNodeType() == Node.CDATA_SECTION_NODE) {
        String text = child.getNodeValue().replace("\r\n", "\n").replace('\r', '\n');
        // The Go oracle drops whitespace-ONLY text nodes by Go
        // strings.TrimSpace (UNICODE whitespace: NBSP, U+3000, etc. -
        // REVIEW_244 finding 1, pinned by golden c14n-ws); non-whitespace
        // nodes are appended VERBATIM, never trimmed.
        if (!isGoWhitespace(text)) {
          output.append(escape(text));
        }
      }
    }
    output.append("</").append(element.getLocalName()).append('>');
  }

  /** True when every character is in Go's strings.TrimSpace set. */
  private static boolean isGoWhitespace(String text) {
    if (text.isEmpty()) {
      return true;
    }
    for (int index = 0; index < text.length(); index++) {
      if (!MavenEvidenceGrammar.isGoWhitespace(text.charAt(index))) {
        return false;
      }
    }
    return true;
  }

  private static List<String[]> renderAttributes(Element element) {
    NamedNodeMap nodes = element.getAttributes();
    List<String[]> attributes = new ArrayList<>(nodes.getLength());
    for (int index = 0; index < nodes.getLength(); index++) {
      Node node = nodes.item(index);
      if (isNamespaceDeclaration(node)) {
        continue;
      }
      String renderedName;
      if (XSI_NAMESPACE.equals(node.getNamespaceURI())) {
        renderedName = "xsi:" + node.getLocalName();
      } else {
        renderedName = node.getLocalName();
      }
      attributes.add(new String[] {
          renderedName, node.getNodeValue().replace("\r\n", "\n").replace('\r', '\n')});
    }
    attributes.sort((left, right) -> MavenEvidenceJson.compareBytes(
        left[0].getBytes(StandardCharsets.UTF_8), right[0].getBytes(StandardCharsets.UTF_8)));
    return attributes;
  }

  private static void checkDuplicateRenderedNames(List<String[]> attributes) {
    for (int index = 1; index < attributes.size(); index++) {
      if (attributes.get(index)[0].equals(attributes.get(index - 1)[0])) {
        throw new MavenEvidenceFailure("unstable_xml_lexeme",
            "duplicate rendered attribute name " + attributes.get(index)[0]
                + "; the canonical form would be ambiguous");
      }
    }
  }

  private static boolean isNamespaceDeclaration(Node node) {
    String nodeName = node.getNodeName();
    return nodeName.equals("xmlns") || nodeName.startsWith("xmlns:");
  }

  private static String escape(String value) {
    return value.replace("&", "&amp;").replace("<", "&lt;")
        .replace(">", "&gt;").replace("\"", "&quot;");
  }

  /**
   * The raw-lexical guard (PLAN-244 F6/F13/F17): a state machine over the
   * source text - CONTENT / COMMENT / PI / CDATA / TAG with independent
   * single- and double-quote substates; {@code >}, {@code @}, and quotes
   * inside attributed states are lexed exactly. It runs on the string handed
   * to the parser (after CRLF normalization, so literal CR has already
   * become LF and is still caught) and fails closed on any construct the DOM
   * byte port cannot represent faithfully.
   */
  private static final class XmlRawLexicalGuard {
    private final String xml;

    XmlRawLexicalGuard(String xml) {
      this.xml = xml;
    }

    void check() {
      checkBom();
      int position = 0;
      int length = xml.length();
      while (position < length) {
        char current = xml.charAt(position);
        if (current == '<') {
          position = scanMarkup(position);
        } else {
          position++;
        }
      }
    }

    private void checkBom() {
      char first = xml.isEmpty() ? ' ' : xml.charAt(0);
      if (first == '\uFEFF') {
        throw new MavenEvidenceFailure("invalid_xml_encoding",            "a leading byte-order mark is rejected: the Go reference digests "
                + "it as non-whitespace text outside the document element");
      }
    }

    /** Scan one markup construct starting at {@code '<'}; return the next
     * CONTENT position. */
    private int scanMarkup(int start) {
      if (xml.startsWith("<!--", start)) {
        return skipUntil(start + 4, "-->", "an unterminated comment");
      }
      if (xml.startsWith("<![CDATA[", start)) {
        return skipUntil(start + 9, "]]>", "an unterminated CDATA section");
      }
      if (xml.startsWith("<?", start)) {
        // REVIEW_244 finding 2: the encoding check is scoped to a document-
        // LEADING <?xml DECLARATION only - the Go oracle skips all other
        // processing-instruction content entirely. SWEEP_244 F4: "declaration"
        // means the W3C boundary form <?xml followed by whitespace; the legal
        // xml-stylesheet PI (or any <?xmlfoo PI) stays opaque.
        if (start == 0 && xml.startsWith("<?xml", start)
            && isDeclarationBoundary(xml, start)) {
          checkEncodingDeclaration(start);
        }
        return skipUntil(start + 2, "?>", "an unterminated processing instruction");
      }
      return scanTag(start);
    }

    /** Tag region: quotes tracked independently; literal TAB/LF inside a
     * quoted attribute value is the F6/F13 rejection; {@code >} ends the tag
     * only outside quotes. */
    private int scanTag(int start) {
      int position = start + 1;
      int length = xml.length();
      char quote = 0;
      while (position < length) {
        char current = xml.charAt(position);
        if (quote != 0) {
          if (current == quote) {
            quote = 0;
          } else if (current == '\t' || current == '\n') {
            throw new MavenEvidenceFailure("unstable_xml_lexeme",
                "attribute value contains a literal TAB or line break; XML "
                    + "1.0 3.3.3 normalization makes a DOM port unfaithful here");
          }
        } else if (current == '"' || current == '\'') {
          quote = current;
        } else if (current == '>') {
          return position + 1;
        }
        position++;
      }
      throw new MavenEvidenceFailure("invalid_xml",
          "an unterminated tag or attribute-quote region");
    }

    private int skipUntil(int start, String end, String error) {
      int found = xml.indexOf(end, start);
      if (found < 0) {
        throw new MavenEvidenceFailure("invalid_xml", error);
      }
      return found + end.length();
    }

    /**
     * F17/F-3.2: the encoding declaration must be the case-insensitive token
     * {@code utf-8} with no padding, in either quote style. Xerces would
     * accept aliases (utf8), the Go reference rejects them - the lexical
     * guard is load-bearing in both directions.
     */
    private void checkEncodingDeclaration(int start) {
      int close = xml.indexOf("?>", start);
      if (close < 0) {
        throw new MavenEvidenceFailure("invalid_xml", "an unterminated XML declaration");
      }
      String declaration = xml.substring(start, close);
      Matcher matcher = ENCODING_PATTERN.matcher(declaration);
      if (!matcher.find()) {
        return;
      }
      String encoding = matcher.group(1);
      if (!"utf-8".equalsIgnoreCase(encoding)) {
        throw new MavenEvidenceFailure("invalid_xml_encoding",
            "encoding must be the utf-8 token, was " + encoding);
      }
    }

    /** True when {@code <?xml} at start is followed by the whitespace or
     * {@code ?} that separates a DECLARATION from a prefixed PI name. */
    private static boolean isDeclarationBoundary(String xml, int start) {
      int next = start + 5;
      return next >= xml.length()
          || xml.charAt(next) == '?'
          || Character.isWhitespace(xml.charAt(next));
    }
  }
}
