package org.projectlightpath.licenseinventory;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The license-inventory lane must stay wired (#86 cells, re-anchored to
 * the Java gate in #203): make targets, the shared BOM prerequisite, CI,
 * and the committed generated file.
 */
class LicenseInventoryWiringTest {

    private static final Path REPOSITORY_ROOT = Path.of("..", "..").toAbsolutePath().normalize();

    private static String recipe(String target) throws Exception {
        String makefile = Files.readString(REPOSITORY_ROOT.resolve("Makefile"));
        Map<String, List<String>> recipes = new HashMap<>();
        String current = null;
        for (String line : makefile.split("\n")) {
            if (!line.isEmpty() && !line.startsWith("\t") && !line.startsWith(" ")
                    && line.contains(":") && !line.split(":", 2)[0].contains("=")) {
                current = line.split(":", 2)[0].trim();
            } else if (line.startsWith("\t") && current != null) {
                recipes.computeIfAbsent(current, key -> new ArrayList<>()).add(line);
            }
        }
        return String.join("\n", recipes.getOrDefault(target, List.of()));
    }

    private static String header(String target) throws Exception {
        String makefile = Files.readString(REPOSITORY_ROOT.resolve("Makefile"));
        for (String line : makefile.split("\n")) {
            if (line.startsWith(target + ":")) {
                return line;
            }
        }
        return "";
    }

    @Test
    void checkTargetNeverWritesAndCoversBothBoms() throws Exception {
        String body = recipe("license-inventory");
        assertTrue(body.contains(
                "target/bom.json tools/java-lint-maven-plugin/target/bom.json"),
                "the gate must check both BOMs");
        assertTrue(body.contains("--annotations config/license-annotations.json"));
        assertTrue(body.contains("--check THIRD-PARTY-NOTICES.md"));
        assertFalse(body.contains("--write"), "the drift gate must never write the repo file");
        // The check and write targets share one BOM-generation prerequisite
        // so they can never diverge on how the BOMs are produced.
        assertTrue(header("license-inventory").contains("license-inventory-boms"));
        String shared = recipe("license-inventory-boms");
        assertTrue(shared.contains("bootstrap-jdk17.sh --verify-home"));
        assertEquals(2, shared.split("makeAggregateBom", -1).length - 1, "both poms");
        // #9 / #204 CR1 + re-verification: EVERY BOM command must carry
        // both scope flags AND select its intended pom — recipe-level
        // substrings cannot catch one command missing a flag or selecting
        // the wrong pom (both -f options could sit on one command).
        String[] commands = shared.split("&&");
        int bomCommands = 0;
        int rootPomCommands = 0;
        int lintPomCommands = 0;
        for (String command : commands) {
            if (!command.contains("makeAggregateBom")) {
                continue;
            }
            bomCommands++;
            assertTrue(command.contains("-DincludeProvidedScope=false"),
                    "every BOM command must exclude provided scope: " + command.trim());
            assertTrue(command.contains("-DincludeSystemScope=false"),
                    "every BOM command must exclude system scope: " + command.trim());
            boolean rootPom = command.contains("-f pom.xml ");
            boolean lintPom = command.contains(
                    "-f tools/java-lint-maven-plugin/pom.xml ");
            assertTrue(rootPom ^ lintPom,
                    "every BOM command must select exactly one intended pom: "
                            + command.trim());
            if (rootPom) {
                rootPomCommands++;
            }
            if (lintPom) {
                lintPomCommands++;
            }
        }
        assertEquals(2, bomCommands);
        assertEquals(1, rootPomCommands, "exactly one BOM command for the root pom");
        assertEquals(1, lintPomCommands,
                "exactly one BOM command for the lint-plugin pom");
    }

    @Test
    void writeTargetIsSeparate() throws Exception {
        String body = recipe("license-inventory-write");
        assertTrue(body.contains("--write THIRD-PARTY-NOTICES.md"));
        assertTrue(header("license-inventory-write").contains("license-inventory-boms"));
    }

    @Test
    void gateRunsUnderThePinnedJdkAsAShadedJar() throws Exception {
        for (String target : List.of("license-inventory", "license-inventory-write")) {
            String body = recipe(target);
            assertTrue(body.contains("bootstrap-jdk17.sh --verify-home"),
                    target + " must verify the pinned JDK");
            assertTrue(body.contains("tools/license-inventory/pom.xml"),
                    target + " must build the gate module");
            assertTrue(body.contains("$$JDK_HOME/bin/java\" -jar tools/license-inventory/target/license-inventory-gate.jar"),
                    target + " must invoke the shaded gate jar under the pinned JDK");
            // Ordering: pin -> build -> run.
            assertTrue(body.indexOf("bootstrap-jdk17.sh --verify-home")
                    < body.indexOf("tools/license-inventory/pom.xml"));
            assertTrue(body.indexOf("tools/license-inventory/pom.xml")
                    < body.indexOf("-jar tools/license-inventory"));
        }
    }

    @Test
    void ciChecksDriftAndCommittedFileIsGenerated() throws Exception {
        String workflow = Files.readString(
                REPOSITORY_ROOT.resolve(".github").resolve("workflows").resolve("ci.yml"));
        assertTrue(workflow.contains("make license-inventory"));
        // #204 CR1: the module's JUnit cells run in their own CI lane, so
        // the drift check (which skips tests) is not the only build.
        assertTrue(workflow.contains("make license-inventory-test"));
        Path committed = REPOSITORY_ROOT.resolve("THIRD-PARTY-NOTICES.md");
        assertTrue(Files.isRegularFile(committed), "the inventory must be committed");
        String header = Files.readString(committed).substring(0, 200);
        assertTrue(header.contains("GENERATED by tools/license-inventory"),
                "the committed file must name the Java generator");
    }

    @Test
    void ciScansTheInventoryGateModuleInTheSupplyChainLane() throws Exception {
        // #204 CR1 (CodeRabbit major): the module carries jackson, so its
        // with-tests BOM is generated and scanned like the other gate tool.
        String makefile = Files.readString(REPOSITORY_ROOT.resolve("Makefile"));
        assertTrue(makefile.contains(
                "-f tools/license-inventory/pom.xml -DskipTests \\\n\t  -DincludeTestScope=true -DoutputName=bom-with-tests"));
        assertTrue(makefile.contains(
                "sbom tools/license-inventory/target/bom-with-tests.json"));
        assertTrue(makefile.contains("SCAN_INVENTORY=$$?"));
        // Ported from the (main-deleted) Python wiring tests: the scan
        // commands are ordered, and EVERY scan invocation carries the
        // gate flags — one command cannot silently drop them.
        String body = recipe("supply-chain-scan");
        String[] orderedAnchors = {
                "command -v",
                "$(MAKE) supply-chain-sbom",
                "SBOM_STATUS=$$?",
                "sbom target/bom-with-tests.json",
                "SCAN_ROOT=$$?",
                "sbom tools/java-lint-maven-plugin/target/bom-with-tests.json",
                "SCAN_TOOLS=$$?",
                "sbom tools/license-inventory/target/bom-with-tests.json",
                "SCAN_INVENTORY=$$?",
        };
        int previous = -1;
        for (String anchor : orderedAnchors) {
            int position = body.indexOf(anchor);
            assertTrue(position >= 0, "supply-chain-scan lost wiring: " + anchor);
            assertTrue(position > previous, "supply-chain-scan wiring out of order: " + anchor);
            previous = position;
        }
        for (String flag : List.of(
                "--severity $(TRIVY_SEVERITIES)",
                "--exit-code 1",
                "--ignorefile .trivyignore.yaml --format json")) {
            assertEquals(3, body.split(java.util.regex.Pattern.quote(flag), -1).length - 1,
                    "all three scan invocations must carry " + flag);
        }
    }

    @Test
    void dependabotCoversTheModuleInAnActiveStanza() throws Exception {
        // Ported from the (main-deleted) Python wiring tests, #204 CR1: a
        // directory substring alone can be satisfied by a commented-out
        // stanza; each gate-tool directory must appear in the SAME active
        // (uncommented) maven stanza as the ecosystem key.
        String dependabot = Files.readString(
                REPOSITORY_ROOT.resolve(".github").resolve("dependabot.yml"));
        java.util.List<String[]> entries = new ArrayList<>();
        String[] current = null;
        for (String line : dependabot.split("\n")) {
            String stripped = line.strip();
            if (stripped.startsWith("- package-ecosystem:")) {
                current = new String[] {stripped.split(":", 2)[1].strip(), ""};
                entries.add(current);
            } else if (current != null && !stripped.startsWith("#")) {
                current[1] = current[1] + "\n" + stripped;
            }
        }
        java.util.List<String[]> maven = entries.stream()
                .filter(entry -> entry[0].equals("maven")).toList();
        assertEquals(3, maven.size(), "three maven stanzas (root + 2 gate tools)");
        for (String directory : List.of(
                "/", "/tools/java-lint-maven-plugin", "/tools/license-inventory")) {
            assertTrue(
                    maven.stream().anyMatch(entry ->
                            entry[1].contains("directory: " + directory + "\n")),
                    "no active maven stanza covers " + directory);
        }
        assertTrue(entries.stream().anyMatch(entry -> entry[0].equals("github-actions")),
                "github-actions ecosystem must be covered");
    }
}
