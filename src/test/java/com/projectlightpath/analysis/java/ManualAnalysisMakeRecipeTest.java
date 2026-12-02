package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
 * Locks the structural contract of the {@code manual-analysis} Makefile
 * recipe (issue #112): the argument-validation guard lines precede the
 * build steps, the ATTESTATION pairing guards keep the #119 standalone
 * brace-group form, and the build chain is fail-fast — every depth-0
 * separator from the {@code MAVEN_BIN} line through the java invocation
 * is {@code &&}, so a failed build step cannot let the {@code if}/java
 * tail run against stale {@code target/classes}.
 *
 * <p>The recipe is text, not executed behavior: running {@code make}
 * from JUnit is not viable in this suite (bootstrap-maven, network).
 * The cells below assert structure; behavior evidence lives in the
 * probe receipts of {@code docs/resolutions/RESOLUTION-112.md}.
 */
class ManualAnalysisMakeRecipeTest {
    private static final String AND_CHAIN = "&& \\";
    private static final String PAIRING_MESSAGE =
            "ATTESTATION and ATTESTATION_OUTPUT must be passed together";
    private static final String MAIN_CLASS =
            "com.projectlightpath.analysis.java.ManualAnalysisMain";

    @Test
    void argumentGuardsPrecedeBuildSteps() {
        List<String> recipe = recipeLines();
        int buildStart = buildStartLine(recipe);
        for (String guard : allGuardLines(recipe)) {
            int guardIndex = recipe.indexOf(guard);
            assertTrue(guardIndex < buildStart,
                    "argument validation must run before the build: guard line '"
                            + guard.strip() + "' (recipe index " + guardIndex
                            + ") must precede the MAVEN_BIN build line (index "
                            + buildStart + ") — issue #112 / #119 fail-fast ordering");
        }
    }

    @Test
    void pairingGuardsKeep119Form() {
        for (String guard : pairingGuardLines(recipeLines())) {
            String stripped = guard.strip();
            assertTrue(stripped.startsWith("@test"),
                    "pairing guard must be its own @test recipe line: '" + stripped + "'");
            assertTrue(stripped.contains("|| { echo"),
                    "pairing guard must use the #119 brace-group form '|| { echo …; exit 2; }': '"
                            + stripped + "'");
            assertTrue(stripped.contains("exit 2; }"),
                    "pairing guard must abort its recipe line with 'exit 2; }': '" + stripped + "'");
        }
    }

    @Test
    void buildChainIsFailFastThroughToJava() {
        List<String> recipe = recipeLines();
        int buildStart = buildStartLine(recipe);
        int javaLine = javaInvocationLine(recipe);
        List<String> violations = new ArrayList<>();
        int depth = 0;
        for (int i = buildStart; i <= javaLine; i++) {
            String raw = recipe.get(i);
            if (isComment(raw)) {
                violations.add("line " + (i + 1) + ": '" + raw.strip()
                        + "' — comment lines are not allowed inside the build chain"
                        + " (a recipe comment splits the logical line and can break"
                        + " fail-fast; place comments in the pre-build block)");
                continue;
            }
            String firstToken = firstToken(raw);
            if ("if".equals(firstToken)) {
                depth++;
                continue;
            }
            if ("fi".equals(firstToken)) {
                depth--;
            }
            if (depth == 0 && i != javaLine && !raw.endsWith(AND_CHAIN)) {
                violations.add("line " + (i + 1) + ": '" + raw.strip()
                        + "' must end with '" + AND_CHAIN + "'");
            }
            if (depth == 0 && i != javaLine && raw.contains(";")) {
                violations.add("line " + (i + 1) + ": '" + raw.strip()
                        + "' — within-line ';' separators are not allowed in"
                        + " depth-0 chain lines: the ';' ends the chain so a"
                        + " failed earlier step still lets the commands after"
                        + " it run (CodeRabbit PR #124 round 1)");
            }
        }
        assertTrue(violations.isEmpty(),
                "manual-analysis build chain must be fail-fast through to the java"
                        + " invocation (issue #112): every depth-0 recipe line between"
                        + " MAVEN_BIN and the " + MAIN_CLASS + " call must chain with"
                        + " '&&' — violations: " + violations);
        assertEquals(0, depth, "unbalanced if/fi in the manual-analysis recipe");
    }

    private static List<String> recipeLines() {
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
                if (all.get(i).startsWith("manual-analysis:")) {
                    target = i;
                    break;
                }
            }
            if (target < 0) {
                fail("manual-analysis target header not found in Makefile");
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

    private static int buildStartLine(List<String> recipe) {
        for (int i = 0; i < recipe.size(); i++) {
            if (recipe.get(i).startsWith("\tMAVEN_BIN=")) {
                return i;
            }
        }
        return fail("MAVEN_BIN build line not found in the manual-analysis recipe");
    }

    private static int javaInvocationLine(List<String> recipe) {
        int last = -1;
        for (int i = 0; i < recipe.size(); i++) {
            if (recipe.get(i).contains(MAIN_CLASS)) {
                last = i;
            }
        }
        if (last < 0) {
            return fail(MAIN_CLASS + " invocation not found in the manual-analysis recipe");
        }
        assertTrue(last == recipe.size() - 1,
                "the " + MAIN_CLASS + " invocation must be the recipe's last line"
                        + " (found at recipe index " + last + " of " + recipe.size() + ")");
        return last;
    }

    private static List<String> allGuardLines(List<String> recipe) {
        List<String> guards = new ArrayList<>();
        String contextGuard = singleGuardContaining(recipe, "CONTEXT is required");
        String outputGuard = singleGuardContaining(recipe, "OUTPUT is required");
        guards.add(contextGuard);
        guards.add(outputGuard);
        guards.addAll(pairingGuardLines(recipe));
        return guards;
    }

    private static List<String> pairingGuardLines(List<String> recipe) {
        List<String> pairs = new ArrayList<>();
        for (String line : recipe) {
            if (line.contains(PAIRING_MESSAGE)) {
                pairs.add(line);
            }
        }
        if (pairs.size() != 2) {
            fail("expected exactly two ATTESTATION pairing guard lines containing '"
                    + PAIRING_MESSAGE + "', found " + pairs.size());
        }
        return pairs;
    }

    private static String singleGuardContaining(List<String> recipe, String snippet) {
        for (String line : recipe) {
            if (line.strip().startsWith("@test") && line.contains(snippet)) {
                return line;
            }
        }
        return fail("required-argument guard line containing '" + snippet
                + "' not found in the manual-analysis recipe");
    }

    private static boolean isComment(String rawLine) {
        String stripped = rawLine.strip();
        if (stripped.startsWith("@")) {
            stripped = stripped.substring(1);
        }
        return stripped.startsWith("#");
    }

    private static String firstToken(String rawLine) {
        String stripped = rawLine.strip();
        int end = 0;
        while (end < stripped.length() && !Character.isWhitespace(stripped.charAt(end))) {
            end++;
        }
        String token = stripped.substring(0, end);
        return token.replaceAll("[;\\\\]+$", "");
    }
}
