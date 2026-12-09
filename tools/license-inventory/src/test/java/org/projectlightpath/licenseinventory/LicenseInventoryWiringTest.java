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
        // #9 / #204 CR1: EVERY BOM command must carry both scope flags —
        // a recipe-level substring cannot catch one command missing them —
        // and each command must select its intended pom.
        String[] commands = shared.split("&&");
        int bomCommands = 0;
        for (String command : commands) {
            if (!command.contains("makeAggregateBom")) {
                continue;
            }
            bomCommands++;
            assertTrue(command.contains("-DincludeProvidedScope=false"),
                    "every BOM command must exclude provided scope: " + command.trim());
            assertTrue(command.contains("-DincludeSystemScope=false"),
                    "every BOM command must exclude system scope: " + command.trim());
        }
        assertEquals(2, bomCommands);
        assertTrue(shared.contains("-f pom.xml"));
        assertTrue(shared.contains("-f tools/java-lint-maven-plugin/pom.xml"));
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
    }
}
