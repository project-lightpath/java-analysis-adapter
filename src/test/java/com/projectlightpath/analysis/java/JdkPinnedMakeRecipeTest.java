package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Locks the JDK pin of the {@code adapter-test} and {@code e2e-test} Makefile
 * recipes: both resolve their JDK through
 * {@code spike/scripts/bootstrap-jdk17.sh --verify-home} (honoring the
 * {@code JDK_BOOTSTRAP} override) and export {@code JAVA_HOME}/{@code PATH}
 * in the SAME shell as the mvn invocation. A PATH JDK 21+ runs the suite
 * unclamped and fails the wildcard-admit cells.
 *
 * <p>The chain assertion is the load-bearing part: each recipe line runs in
 * its own shell, so a pin that does not continuation-chain into the mvn
 * invocation loses the export and silently falls back to PATH — the exact
 * defect class this lock exists to kill. Structural lock, same discipline as
 * {@link ManualAnalysisMakeRecipeTest} (running {@code make} from JUnit is
 * not viable: bootstrap downloads).
 */
class JdkPinnedMakeRecipeTest {
    private static final String AND_CHAIN = "&& \\";
    private static final String JDK_VERIFY =
            "spike/scripts/bootstrap-jdk17.sh --verify-home"
                    + " \"$${JDK_BOOTSTRAP:-$$(bash spike/scripts/bootstrap-jdk17.sh)}\"";

    @Test
    void adapterTestRecipeRunsUnderPinnedJdk() {
        assertRecipePinned("adapter-test:");
    }

    @Test
    void e2eTestRecipeRunsUnderPinnedJdk() {
        assertRecipePinned("e2e-test:");
    }

    private static void assertRecipePinned(String targetHeader) {
        List<String> recipe = recipeLines(targetHeader);
        int jdkHomeIndex = jdkHomeLineIndex(recipe, targetHeader);
        int exportIndex = exportLineIndex(recipe, targetHeader);
        int mvnIndex = mvnInvocationIndex(recipe, targetHeader);

        String jdkLine = recipe.get(jdkHomeIndex).strip();
        assertTrue(jdkLine.contains(JDK_VERIFY),
                "the JDK pin must resolve through the digest-verified bootstrap with the"
                        + " JDK_BOOTSTRAP override (issue #515): expected '" + JDK_VERIFY
                        + "' somewhere in '" + jdkLine + "'");
        String exportLine = recipe.get(exportIndex).strip();
        assertTrue(exportLine.contains("export JAVA_HOME=\"$$JDK_HOME\"")
                        && exportLine.contains("PATH=\"$$JDK_HOME/bin:$$PATH\""),
                "the pin must export JAVA_HOME and prepend the pinned bin dir to PATH"
                        + " (issue #515): '" + exportLine + "'");

        assertTrue(jdkHomeIndex < exportIndex && exportIndex < mvnIndex,
                "the JDK pin and its export must precede the mvn invocation"
                        + " (indexes " + jdkHomeIndex + "/" + exportIndex + "/"
                        + mvnIndex + ", issue #515)");
        assertTrue(mvnIndex == recipe.size() - 1,
                "the mvn invocation must be the recipe's last line (found at index "
                        + mvnIndex + " of " + recipe.size() + ") — trailing recipe lines"
                        + " would run outside the pinned chain");
        assertTrue(!recipe.get(mvnIndex).endsWith("\\"),
                "the final mvn line must not end with a dangling continuation: make"
                        + " would silently join the next Makefile line into the command");

        int lastChainIndex = lastChainedLineIndex(recipe, jdkHomeIndex, mvnIndex);
        assertTrue(lastChainIndex >= exportIndex,
                "the export line must itself be &&-chained: a pin whose chain ends at"
                        + " the JDK_HOME line leaves the export in a command continuation"
                        + " (exported vars become command args) or worse — issue #515");
        List<String> violations = new ArrayList<>();
        for (int i = jdkHomeIndex; i <= lastChainIndex; i++) {
            if (!recipe.get(i).endsWith(AND_CHAIN)) {
                violations.add("line '" + recipe.get(i).strip() + "' breaks the"
                        + " fail-fast chain: every line from the JDK pin through the"
                        + " last &&-chained line must end with '" + AND_CHAIN + "'");
            }
            addSeparatorViolation(recipe, i, violations);
        }
        for (int i = lastChainIndex + 1; i < recipe.size(); i++) {
            if (i < recipe.size() - 1 && !recipe.get(i).endsWith("\\")) {
                violations.add("line '" + recipe.get(i).strip() + "' splits the final"
                        + " mvn command out of the pinned shell: after the chain, only"
                        + " line continuations may follow");
            }
            addSeparatorViolation(recipe, i, violations);
            if (recipe.get(i).contains("$$(") && !recipe.get(i).contains("$$((")
                    && !recipe.get(i).contains(" && ")) {
                violations.add("line '" + recipe.get(i).strip() + "' carries a command"
                        + " substitution outside the fail-fast chain: an env-prefix"
                        + " assignment tolerates the substitution's failure (a failed"
                        + " bootstrap silently yields an empty value), so bootstraps"
                        + " must live inside the '&&' chain");
            }
        }
        for (int i = 0; i < jdkHomeIndex; i++) {
            String pre = recipe.get(i).strip();
            if (pre.contains("\"$${MAVEN_BIN}\"") || pre.contains("test -f pom.xml")) {
                violations.add("line '" + pre + "' invokes maven BEFORE the JDK pin —"
                        + " anything before the pin runs under whatever java is on"
                        + " PATH (issue #515)");
            }
        }
        assertTrue(violations.isEmpty(),
                "the JDK pin must be one continuation chain into the mvn invocation"
                        + " (each recipe line is its own shell; a broken chain silently"
                        + " drops the export and falls back to PATH java — issue #515):"
                        + " " + violations);
    }

    /**
     * A ';' or '||' separator anywhere in the pinned window breaks fail-fast:
     * a failed earlier command (e.g. the MAVEN_BIN bootstrap) lets the commands
     * after it run anyway (ManualAnalysisMakeRecipeTest enforces the same
     * invariant on the manual-analysis recipe). Covers the whole window from
     * the JDK pin through the final mvn line — the e2e recipe carries its
     * MAVEN_BIN bootstrap on the mvn line itself.
     */
    private static void addSeparatorViolation(List<String> recipe, int i, List<String> violations) {
        String stripped = recipe.get(i).strip();
        for (String separator : new String[] {";", "||"}) {
            if (stripped.contains(separator)) {
                violations.add("line '" + stripped + "' — a '" + separator
                        + "' separator breaks fail-fast: a failed earlier command"
                        + " lets the commands after it run anyway");
            }
        }
    }

    private static int jdkHomeLineIndex(List<String> recipe, String targetHeader) {
        for (int i = 0; i < recipe.size(); i++) {
            if (recipe.get(i).startsWith("\tJDK_HOME=")) {
                return i;
            }
        }
        return fail("no JDK_HOME resolution line in the " + targetHeader
                + " recipe — the suite runs under whatever java is on PATH"
                + " (issue #515)");
    }

    private static int exportLineIndex(List<String> recipe, String targetHeader) {
        for (int i = 0; i < recipe.size(); i++) {
            if (recipe.get(i).contains("export JAVA_HOME=\"$$JDK_HOME\"")) {
                return i;
            }
        }
        return fail("no 'export JAVA_HOME=\"$$JDK_HOME\"' line in the "
                + targetHeader + " recipe (issue #515)");
    }

    private static int mvnInvocationIndex(List<String> recipe, String targetHeader) {
        for (int i = 0; i < recipe.size(); i++) {
            if (recipe.get(i).contains("\"$${MAVEN_BIN}\"")
                    && recipe.get(i).contains("test -f pom.xml")) {
                return i;
            }
        }
        return fail("mvn invocation not found in the " + targetHeader + " recipe");
    }

    /**
     * The index of the last line ending in the {@code && \} chain marker at or
     * before the mvn invocation: the pin chain must run contiguously from the
     * JDK_HOME line to here, and only the final mvn command may follow.
     */
    private static int lastChainedLineIndex(List<String> recipe, int jdkHomeIndex, int mvnIndex) {
        int last = jdkHomeIndex;
        for (int i = jdkHomeIndex; i < mvnIndex; i++) {
            if (recipe.get(i).endsWith(AND_CHAIN)) {
                last = i;
            }
        }
        return last;
    }

    private static List<String> recipeLines(String targetHeader) {
        Path makefile = Path.of("Makefile");
        if (!Files.isRegularFile(makefile)) {
            fail("Makefile not found at " + makefile.toAbsolutePath()
                    + " — the recipe lock tests require the repo root as the"
                    + " working directory (surefire user.dir)");
        }
        try {
            List<String> all = Files.readAllLines(makefile);
            int target = -1;
            for (int i = 0; i < all.size(); i++) {
                if (all.get(i).startsWith(targetHeader)) {
                    target = i;
                    break;
                }
            }
            if (target < 0) {
                fail(targetHeader + " target header not found in Makefile");
            }
            List<String> recipe = new ArrayList<>();
            for (int i = target + 1; i < all.size(); i++) {
                String line = all.get(i);
                if (!line.startsWith("\t")) {
                    break;
                }
                recipe.add(line);
            }
            return recipe;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
