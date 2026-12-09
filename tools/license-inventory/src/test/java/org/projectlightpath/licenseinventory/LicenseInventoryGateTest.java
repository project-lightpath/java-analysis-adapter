package org.projectlightpath.licenseinventory;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Gate behavior cells, ported from the Python gate's test_validators.py
 * (#86 cells + #148/#162 finding cells + review-round hardening cells).
 * Exit codes: 0 success, 1 fail-closed, 2 usage error.
 */
class LicenseInventoryGateTest {

    /** Far-future expiry for clock-independent test fixtures. */
    private static final String FUTURE = "2099-01-01";

    @TempDir
    Path tempDir;

    private static ObjectNode component(String name, String version, String purl) {
        ObjectNode node = JsonNodeFactory.instance.objectNode();
        node.put("name", name);
        node.put("version", version);
        node.put("purl", purl);
        return node;
    }

    private static ObjectNode licenseId(String id) {
        ObjectNode license = JsonNodeFactory.instance.objectNode();
        license.put("id", id);
        return wrapper("license", license);
    }

    private static ObjectNode licenseName(String name, String url) {
        ObjectNode license = JsonNodeFactory.instance.objectNode();
        if (name != null) {
            license.put("name", name);
        } else {
            license.putNull("name");
        }
        if (url != null) {
            license.put("url", url);
        }
        return wrapper("license", license);
    }

    private static ObjectNode expression(String expression) {
        return wrapper("expression", JsonNodeFactory.instance.textNode(expression));
    }

    private static ObjectNode wrapper(String field, JsonNode value) {
        ObjectNode wrapper = JsonNodeFactory.instance.objectNode();
        wrapper.set(field, value);
        return wrapper;
    }

    private Path writeBom(String filename, List<JsonNode> components) throws Exception {
        ObjectNode bom = JsonNodeFactory.instance.objectNode();
        bom.put("bomFormat", "CycloneDX");
        bom.put("specVersion", "1.6");
        bom.putObject("metadata").put("timestamp", "2026-12-02T13:20:20Z");
        ArrayNode array = bom.putArray("components");
        components.forEach(array::add);
        Path path = tempDir.resolve(filename);
        Files.writeString(path, bom.toString());
        return path;
    }

    private Path writeAnnotations(java.util.Map<String, java.util.Map<String, String>> entries)
            throws Exception {
        ObjectNode root = JsonNodeFactory.instance.objectNode();
        entries.forEach((purl, entry) -> {
            ObjectNode node = root.putObject(purl);
            node.put("license", entry.get("license"));
            node.put("rationale", entry.get("rationale"));
            node.put("expired_at", entry.get("expired_at"));
        });
        Path path = tempDir.resolve("annotations.json");
        Files.writeString(path, root.toString());
        return path;
    }

    private String renderOne(JsonNode component) {
        return InventoryRenderer.renderFromComponents(
                List.of(component), Map.of(), "Components");
    }

    @Test
    void componentRendersWithVersionPurlAndLicense() throws Exception {
        Path bom = writeBom("bom.json", List.of(
                component("guava", "33.8.0-jre", "pkg:maven/com.google.guava/guava@33.8.0-jre?type=jar")
                        .set("licenses", JsonNodeFactory.instance.arrayNode().add(licenseId("Apache-2.0")))));
        assertEquals(0, LicenseInventoryGate.run(new String[] {bom.toString()}));
        String output = InventoryRenderer.renderInventory(List.of(bom), null);
        assertTrue(output.contains("guava"));
        assertTrue(output.contains("33.8.0-jre"));
        assertTrue(output.contains("Apache-2.0"));
        assertTrue(output.contains("pkg:maven/com.google.guava/guava@33.8.0-jre"));
    }

    @Test
    void outputIsPureFunctionOfComponents() throws Exception {
        JsonNode a = component("a", "1", "pkg:maven/a@1")
                .set("licenses", JsonNodeFactory.instance.arrayNode().add(licenseId("MIT")));
        JsonNode b = component("b", "2", "pkg:maven/b@2")
                .set("licenses", JsonNodeFactory.instance.arrayNode().add(licenseId("Apache-2.0")));
        Path one = writeBom("one.json", List.of(a, b));
        Path two = writeBom("two.json", List.of(b, a));
        String first = InventoryRenderer.renderInventory(List.of(one), null);
        // Different metadata.timestamp AND different component order must
        // render byte-identically: rewrite two with a fresh timestamp.
        ObjectNode bomTwo = (ObjectNode) com.fasterxml.jackson.databind.json.JsonMapper
                .builder().build().readTree(Files.readString(two));
        bomTwo.putObject("metadata").put("timestamp", "2027-01-01T00:00:00Z");
        Files.writeString(two, bomTwo.toString());
        String second = InventoryRenderer.renderInventory(List.of(two), null);
        assertEquals(first, second, "metadata.timestamp and component order must not affect output");
    }

    @Test
    void missingLicenseFailsUnlessAnnotated() throws Exception {
        Path bom = writeBom("bom.json", List.of(
                component("mystery", "1", "pkg:maven/mystery@1")));
        assertEquals(1, LicenseInventoryGate.run(new String[] {bom.toString()}));
    }

    @Test
    void annotationResolvesMissingLicense() throws Exception {
        Path bom = writeBom("bom.json", List.of(
                component("mystery", "1", "pkg:maven/mystery@1")));
        Path annotations = writeAnnotations(Map.of(
                "pkg:maven/mystery@1", Map.of(
                        "license", "Apache-2.0",
                        "rationale", "upstream POM omits it",
                        "expired_at", FUTURE)));
        assertEquals(0, LicenseInventoryGate.run(new String[] {
                bom.toString(), "--annotations", annotations.toString()}));
        String output = InventoryRenderer.renderInventory(List.of(bom), annotations);
        assertTrue(output.contains("Apache-2.0"));
        assertTrue(output.contains("upstream POM omits it"));
    }

    @Test
    void expiredAnnotationFails() throws Exception {
        Path bom = writeBom("bom.json", List.of(
                component("mystery", "1", "pkg:maven/mystery@1")));
        Path annotations = writeAnnotations(Map.of(
                "pkg:maven/mystery@1", Map.of(
                        "license", "Apache-2.0",
                        "rationale", "stale",
                        "expired_at", "2020-01-01")));
        assertEquals(1, LicenseInventoryGate.run(new String[] {
                bom.toString(), "--annotations", annotations.toString()}));
    }

    @Test
    void multipleLicenseEntriesRenderWithoutOrClaim() {
        // RED_86_CR2: a CycloneDX licenses list does not state how its
        // entries relate; rendering "OR (dual-licensed)" fabricates a
        // relationship (CodeRabbit on #148, finding 1 — kept neutral).
        ArrayNode licenses = JsonNodeFactory.instance.arrayNode();
        licenses.add(licenseId("LGPL-2.1-only"));
        licenses.add(licenseName("Eclipse Public License (EPL) 2.0",
                "http://www.eclipse.org/legal/epl-v20.html"));
        String output = renderOne(component("jgrapht", "1.5.3", "pkg:maven/jgrapht@1.5.3")
                .set("licenses", licenses));
        assertTrue(output.contains("LGPL-2.1-only"));
        assertTrue(output.contains("Eclipse Public License (EPL) 2.0"));
        assertFalse(output.contains("dual-licensed"));
        assertFalse(output.contains(" OR "));
        assertTrue(output.contains("LGPL-2.1-only;"));
    }

    @Test
    void multilineAnnotationRationaleStaysOnOneRow() {
        String cell = InventoryRenderer.renderCell("Reviewed upstream\nConfirmed declaration");
        assertFalse(cell.contains("\n"));
        assertTrue(cell.contains("\\|") || !cell.contains("|"));
    }

    @Test
    void annotationNonSpdxLicenseIsFlagged() throws Exception {
        Path bom = writeBom("bom.json", List.of(
                component("mystery", "1", "pkg:maven/mystery@1")));
        Path annotations = writeAnnotations(Map.of(
                "pkg:maven/mystery@1", Map.of(
                        "license", "GNU General Public License",
                        "rationale", "upstream POM omits it",
                        "expired_at", FUTURE)));
        String output = InventoryRenderer.renderInventory(List.of(bom), annotations);
        assertTrue(output.contains("GNU General Public License"));
        assertTrue(output.contains("name not SPDX-normalized"));
    }

    @Test
    void annotationSpdxLicenseRendersBare() throws Exception {
        Path bom = writeBom("bom.json", List.of(
                component("mystery", "1", "pkg:maven/mystery@1")));
        Path annotations = writeAnnotations(Map.of(
                "pkg:maven/mystery@1", Map.of(
                        "license", "MIT",
                        "rationale", "upstream POM omits it",
                        "expired_at", FUTURE)));
        String output = InventoryRenderer.renderInventory(List.of(bom), annotations);
        assertTrue(output.contains("MIT"));
        assertFalse(output.contains("MIT (name not SPDX-normalized)"));
    }

    @Test
    void invalidSpdxNameGetsVersionMarker() {
        String output = renderOne(component("graph4j", "1.0.8", "pkg:maven/graph4j@1.0.8")
                .set("licenses", JsonNodeFactory.instance.arrayNode()
                        .add(licenseName("GNU General Public License", "http://www.gnu.org/licenses/"))));
        assertTrue(output.contains("name not SPDX-normalized"));
    }

    @Test
    void spdxLookalikeNameIsFlagged() {
        String output = renderOne(component("x", "1", "pkg:maven/x@1")
                .set("licenses", JsonNodeFactory.instance.arrayNode().add(licenseName("Apache-2.0-like", null))));
        assertTrue(output.contains("name not SPDX-normalized"));
    }

    @Test
    void knownSpdxNameFormRendersBare() {
        String output = renderOne(component("x", "1", "pkg:maven/x@1")
                .set("licenses", JsonNodeFactory.instance.arrayNode().add(licenseName("Apache-2.0", null))));
        assertTrue(output.contains("Apache-2.0"));
        assertFalse(output.contains("not SPDX-normalized"));
    }

    @Test
    void nullLicenseNameFailsClosed() {
        // RED_86_CR3: {"license": {"name": null}} must not render as a
        // "None (...)" row that passes the gate.
        assertThrows(InventoryRenderer.InventoryError.class, () -> InventoryRenderer
                .componentLicenses(component("x", "1", "pkg:maven/x@1")
                        .set("licenses", JsonNodeFactory.instance.arrayNode()
                                .add(licenseName(null, null)))));
    }

    @Test
    void expressionLicenseRenders() {
        String output = renderOne(component("x", "1", "pkg:maven/x@1")
                .set("licenses", JsonNodeFactory.instance.arrayNode().add(expression("MIT OR Apache-2.0"))));
        assertTrue(output.contains("MIT OR Apache-2.0"));
        assertTrue(output.contains("SPDX expression"));
    }

    @Test
    void emptyExpressionFails() {
        assertThrows(InventoryRenderer.InventoryError.class, () -> InventoryRenderer
                .componentLicenses(component("x", "1", "pkg:maven/x@1")
                        .set("licenses", JsonNodeFactory.instance.arrayNode().add(expression("  ")))));
    }

    @Test
    void licenseWithoutUrlRenders() {
        String output = renderOne(component("x", "1", "pkg:maven/x@1")
                .set("licenses", JsonNodeFactory.instance.arrayNode().add(licenseName("Custom License", null))));
        assertTrue(output.contains("Custom License"));
    }

    @Test
    void checkAndWriteAreMutuallyExclusive() {
        assertEquals(2, LicenseInventoryGate.run(new String[] {
                "bom.json", "--check", "a.md", "--write", "b.md"}));
    }

    @Test
    void writeModeProducesTheRenderedContent() throws Exception {
        Path bom = writeBom("bom.json", List.of(
                component("guava", "1", "pkg:maven/g@1")
                        .set("licenses", JsonNodeFactory.instance.arrayNode().add(licenseId("Apache-2.0")))));
        Path target = tempDir.resolve("out.md");
        assertEquals(0, LicenseInventoryGate.run(new String[] {
                bom.toString(), "--write", target.toString()}));
        assertEquals(InventoryRenderer.renderInventory(List.of(bom), null),
                Files.readString(target));
    }

    @Test
    void checkModeDetectsDrift() throws Exception {
        Path bom = writeBom("bom.json", List.of(
                component("guava", "33.8.0-jre", "pkg:maven/com.google.guava/guava@33.8.0-jre?type=jar")
                        .set("licenses", JsonNodeFactory.instance.arrayNode().add(licenseId("Apache-2.0")))));
        String expected = InventoryRenderer.renderInventory(List.of(bom), null);
        Path committed = tempDir.resolve("THIRD-PARTY-NOTICES.md");
        Files.writeString(committed, expected + "\nhand-edited\n");
        assertEquals(1, LicenseInventoryGate.run(new String[] {
                bom.toString(), "--check", committed.toString()}));
        Files.writeString(committed, expected);
        assertEquals(0, LicenseInventoryGate.run(new String[] {
                bom.toString(), "--check", committed.toString()}));
    }

    @Test
    void checkModeWithAbsentFileFails() throws Exception {
        Path bom = writeBom("bom.json", List.of(
                component("guava", "1", "pkg:maven/g@1")
                        .set("licenses", JsonNodeFactory.instance.arrayNode().add(licenseId("MIT")))));
        assertEquals(1, LicenseInventoryGate.run(new String[] {
                bom.toString(), "--check", tempDir.resolve("absent.md").toString()}));
    }

    @Test
    void emptyComponentsBomFails() throws Exception {
        Path bom = writeBom("bom.json", List.of());
        assertEquals(1, LicenseInventoryGate.run(new String[] {bom.toString()}));
    }

    @Test
    void malformedBomFailsCleanly() throws Exception {
        Path bom = tempDir.resolve("bom.json");
        Files.writeString(bom, "{not json");
        assertEquals(1, LicenseInventoryGate.run(new String[] {bom.toString()}));
    }

    @Test
    void bomNullJsonFailsCleanly() throws Exception {
        Path bom = tempDir.resolve("bom.json");
        Files.writeString(bom, "null");
        assertEquals(1, LicenseInventoryGate.run(new String[] {bom.toString()}));
    }

    @Test
    void trailingContentAfterFirstJsonDocumentFails() throws Exception {
        // CodeRabbit CR1 on #204: readTree accepts trailing tokens after
        // the first document; both BOM and annotation loaders must reject
        // them (fail-closed on unparsable input).
        Path bom = tempDir.resolve("bom.json");
        Files.writeString(bom, "{\"components\":[{\"name\":\"g\",\"version\":\"1\","
                + "\"purl\":\"pkg:maven/g@1\",\"licenses\":[{\"license\":{\"id\":\"MIT\"}}]}]}"
                + " {\"second\":\"document\"}");
        assertEquals(1, LicenseInventoryGate.run(new String[] {bom.toString()}));
        Path annotations = tempDir.resolve("annotations.json");
        Files.writeString(annotations, "{} garbage");
        Path clean = writeBom("clean.json", List.of(
                component("g", "1", "pkg:maven/g@1")
                        .set("licenses", JsonNodeFactory.instance.arrayNode().add(licenseId("MIT")))));
        assertEquals(1, LicenseInventoryGate.run(new String[] {
                clean.toString(), "--annotations", annotations.toString()}));
    }

    @Test
    void nonBreakingSpaceOnlyLicenseValuesAreBlank() throws Exception {
        // CodeRabbit re-verification round (4850923009): Java 17 isBlank()
        // excludes U+00A0/U+2007/U+202F, but the removed Python gate's
        // str.strip() rejected them — a migration-parity regression. A
        // value composed only of such characters must fail closed, not
        // render a blank-looking license cell.
        String nbsp = "\u00A0";
        String figureSpace = "\u202F";
        for (String blank : List.of(nbsp, figureSpace, nbsp + " " + figureSpace)) {
            Path bom = tempDir.resolve("bom.json");
            // 1. blank id
            Files.writeString(bom, "{\"components\":[{\"name\":\"x\",\"version\":\"1\","
                    + "\"purl\":\"pkg:maven/x@1\",\"licenses\":[{\"license\":{\"id\":\""
                    + blank + "\"}}]}]}");
            assertEquals(1, LicenseInventoryGate.run(new String[] {bom.toString()}),
                    "blank id: " + escape(blank));
            // 2. blank name
            Files.writeString(bom, "{\"components\":[{\"name\":\"x\",\"version\":\"1\","
                    + "\"purl\":\"pkg:maven/x@1\",\"licenses\":[{\"license\":{\"name\":\""
                    + blank + "\"}}]}]}");
            assertEquals(1, LicenseInventoryGate.run(new String[] {bom.toString()}),
                    "blank name: " + escape(blank));
            // 3. blank expression
            Files.writeString(bom, "{\"components\":[{\"name\":\"x\",\"version\":\"1\","
                    + "\"purl\":\"pkg:maven/x@1\",\"licenses\":[{\"expression\":\""
                    + blank + "\"}]}]}");
            assertEquals(1, LicenseInventoryGate.run(new String[] {bom.toString()}),
                    "blank expression: " + escape(blank));
            // 4. blank annotation field (license) — the key matches the
            // purl, so exit 1 already identifies this rejection; the
            // direct call pins the mechanism (adversarial review).
            Path cleanBom = tempDir.resolve("clean.json");
            Files.writeString(cleanBom, "{\"components\":[{\"name\":\"x\",\"version\":\"1\","
                    + "\"purl\":\"pkg:maven/x@1\"}]}");
            Path annotations = tempDir.resolve("annotations.json");
            Files.writeString(annotations, "{\"pkg:maven/x@1\":{\"license\":\"" + blank
                    + "\",\"rationale\":\"r\",\"expired_at\":\"" + FUTURE + "\"}}");
            InventoryRenderer.InventoryError blankLicense = assertThrows(
                    InventoryRenderer.InventoryError.class,
                    () -> InventoryRenderer.loadAnnotations(annotations),
                    "blank annotation license: " + escape(blank));
            assertTrue(blankLicense.getMessage().contains("missing non-empty string 'license'"),
                    "the rejection must name the missing field: " + blankLicense.getMessage());
            // 5. blank annotation KEY — run()==1 alone is ambiguous with
            // the missing-license failure (CodeRabbit), so the rejection
            // is asserted directly with its message pinned.
            Files.writeString(annotations, "{\"" + blank + "\":{\"license\":\"MIT\","
                    + "\"rationale\":\"r\",\"expired_at\":\"" + FUTURE + "\"}}");
            InventoryRenderer.InventoryError blankKey = assertThrows(
                    InventoryRenderer.InventoryError.class,
                    () -> InventoryRenderer.loadAnnotations(annotations),
                    "blank annotation key: " + escape(blank));
            assertEquals("annotation keys must be non-empty purls", blankKey.getMessage());
        }
        // Counter-cell: real values still pass.
        assertTrue(SpdxExpressions.display("MIT").contains("(SPDX expression)"));
    }

    private static String escape(String text) {
        return text.replace("\u00A0", "\\u00A0").replace("\u202F", "\\u202F");
    }

    @Test
    void annotationRecoversUnusableLicenseEntry() {
        // RED_162 F4: unusable POM license data must not strand a matching
        // unexpired annotation — the annotation check comes before the raise.
        JsonNode component = component("broken", "1", "pkg:maven/broken@1")
                .set("licenses", JsonNodeFactory.instance.arrayNode().add(licenseName(null, null)));
        ObjectNode annotation = JsonNodeFactory.instance.objectNode();
        annotation.put("license", "Apache-2.0");
        annotation.put("rationale", "POM publishes unusable license data");
        annotation.put("expired_at", FUTURE);
        Map<String, JsonNode> annotations = Map.of("pkg:maven/broken@1", annotation);
        assertEquals(List.of(), InventoryRenderer.licensesWithAnnotationFallback(component, annotations));
        // And no annotation -> the failure stands (fail-closed).
        assertThrows(InventoryRenderer.InventoryError.class, () ->
                InventoryRenderer.licensesWithAnnotationFallback(component, Map.of()));
    }

    @Test
    void annotationRecoversUnusableLicenseId() {
        ObjectNode license = JsonNodeFactory.instance.objectNode();
        license.put("id", 7);
        JsonNode component = component("broken", "1", "pkg:maven/broken@1")
                .set("licenses", JsonNodeFactory.instance.arrayNode().add(wrapper("license", license)));
        ObjectNode annotation = JsonNodeFactory.instance.objectNode();
        annotation.put("license", "MIT");
        annotation.put("rationale", "POM publishes unusable license data");
        annotation.put("expired_at", FUTURE);
        assertEquals(List.of(), InventoryRenderer.licensesWithAnnotationFallback(
                component, Map.of("pkg:maven/broken@1", annotation)));
    }

    @Test
    void annotationRecoversUnusableExpressionEntries() {
        // Review round 1 (F4 open cells): expression raise shapes recover
        // the same way unusable license entries do.
        for (JsonNode licenses : List.of(
                expression("  "),
                wrapper("expression", JsonNodeFactory.instance.numberNode(5)),
                wrapper("license", JsonNodeFactory.instance.nullNode()))) {
            JsonNode component = component("broken", "1", "pkg:maven/broken@1")
                    .set("licenses", JsonNodeFactory.instance.arrayNode().add(licenses));
            ObjectNode annotation = JsonNodeFactory.instance.objectNode();
            annotation.put("license", "MIT");
            annotation.put("rationale", "POM publishes unusable data");
            annotation.put("expired_at", FUTURE);
            assertEquals(List.of(), InventoryRenderer.licensesWithAnnotationFallback(
                    component, Map.of("pkg:maven/broken@1", annotation)), "licenses: " + licenses);
        }
    }

    @Test
    void emptyAnnotationKeyFails() throws Exception {
        // Review round 1: an annotation keyed by the empty string would
        // match every purl-less component; reject it at load time.
        Path bom = writeBom("bom.json", List.of(component("mystery", "1", null)));
        Path annotations = writeAnnotations(Map.of(
                "", Map.of("license", "MIT", "rationale", "empty key", "expired_at", FUTURE)));
        assertEquals(1, LicenseInventoryGate.run(new String[] {
                bom.toString(), "--annotations", annotations.toString()}));
    }
}
