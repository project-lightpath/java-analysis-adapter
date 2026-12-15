package com.projectlightpath.analysis.java;

import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.RowSpec;
import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.analyze;
import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.assertFactExists;
import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.assertProfiles;
import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.assertSpecInventory;
import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.assertWildcardMarker;
import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.candidateSource;
import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.consumerSource;
import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.stubSource;
import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.helperSource;
import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.lookalikeSource;
import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.otherSource;
import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.profileRows;
import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.wrapSource;
import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.write;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.io.TempDir;

/**
 * #268 generated matrix — the two PROFILE rows (class header + producer
 * method block). RED-stage history (PLAN-268 §2): axes 1 lookalike, 5
 * namesake (method row), 7 mixed, 9 wildcard FAILED on the
 * pre-migration tree — the Quarkus @Profile arm read simple names
 * (FrameworkBeanScanning beanValues + the raw re-guess, pre-2675d744);
 * axes 2 canonical, 4 qualified,
 * 6 header-scope, 8 leak PASS. GREEN closes the failing axes with the
 * registry rows; every cell keeps the same name and fixture.
 *
 * <p>Plus the bespoke #202-cap survival PIN (the ladder is untouched):
 * an escape-spelled {@code @Profil\\u0065} conflict stays fail-closed
 * with {@code javacProfileAbstention} evidence under the QUARKUS lane —
 * green before AND after (a documented-behavior cell, RED-exempt).
 */
final class GeneratedProfileSurfaceMatrixTest {

  @TempDir
  Path temp;

  private List<RowSpec> rows() {
    List<RowSpec> specs = profileRows();
    assertSpecInventory(specs, 2);
    return specs;
  }

  @TestFactory
  Collection<DynamicTest> matrix() {
    List<DynamicTest> tests = new ArrayList<>();
    for (RowSpec row : rows()) {
      String name = row.simpleName();
      boolean method = row.methodBlock();
      String prefix = name.toLowerCase() + "/" + row.kind();

      // Axis 1 lookalike-decline: the lookalike @Profile value never
      // becomes candidate evidence. RED: the raw arm fabricates it.
      tests.add(cell(row, "lookalike-decline", () -> {
        Path root = root(prefix, "lookalike");
        write(root, "demo/" + name + ".java", lookalikeSource(row));
        write(root, "demo/Helper.java" , method
            ? helperSource()
            : candidateSource(row, "@" + name + "(\"look\")", "", ""));
        if (method) {
          write(root, "demo/Config.java",
              candidateSource(row, "@" + name + "(\"look\")", "", ""));
        }
        write(root, "demo/Bean.java", consumerSource());
        assertProfiles(assertFactExists(analyze(temp, root)), Set.of());
      }));

      // Axis 2 canonical-admit: today's behavior preserved (positive control).
      tests.add(cell(row, "canonical-admit", () -> {
        Path root = root(prefix, "canonical");
        String imports = "import " + row.canonicalFqn() + ";\n";
        if (method) {
          write(root, "demo/Helper.java", helperSource());
          write(root, "demo/Config.java",
              candidateSource(row, "@" + name + "(\"real\")", imports, ""));
        } else {
          write(root, "demo/Helper.java",
              candidateSource(row, "@" + name + "(\"real\")", imports, ""));
        }
        write(root, "demo/Bean.java", consumerSource());
        assertProfiles(assertFactExists(analyze(temp, root)), Set.of("real"));
      }));

      // Axis 4 qualified-admit: the qualified spelling admits (no import).
      tests.add(cell(row, "qualified-admit", () -> {
        Path root = root(prefix, "qualified");
        String spelling = "@" + row.canonicalFqn() + "(\"real\")";
        if (method) {
          write(root, "demo/Helper.java", helperSource());
          write(root, "demo/Config.java", candidateSource(row, spelling, "", ""));
        } else {
          write(root, "demo/Helper.java", candidateSource(row, spelling, "", ""));
        }
        write(root, "demo/Bean.java", consumerSource());
        assertProfiles(assertFactExists(analyze(temp, root)), Set.of("real"));
      }));

      if (method) {
        // Axis 5 namesake-shadow-decline (method rows): the member
        // namesake shadows the import at the producer method block.
        // RED: the raw arm admits.
        tests.add(cell(row, "namesake-shadow-decline", () -> {
          Path root = root(prefix, "namesake");
          write(root, "demo/Helper.java", helperSource());
          write(root, "demo/Config.java", candidateSource(
              row, "@" + name + "(\"x\")",
              "import " + row.canonicalFqn() + ";\n",
              "  public @interface " + name + " { String value() default \"\"; }\n"));
          write(root, "demo/Bean.java", consumerSource());
          assertProfiles(assertFactExists(analyze(temp, root)), Set.of());
        }));
      } else {
        // Axis 6 header-scope-pin (class rows), per sub-cell: the
        // self-member namesake does NOT shadow at its own header
        // (JDK-4901280); the sibling-member namesake does NOT shadow
        // either (z23c10). Green at BOTH stages — pins that the
        // guarded Quarkus form does not over-decline.
        tests.add(cell(row, "header-scope-pin/self-member", () -> {
          Path root = root(prefix, "header-scope-self");
          write(root, "demo/Helper.java", candidateSource(
              row, "@" + name + "(\"x\")",
              "import " + row.canonicalFqn() + ";\n",
              "  public @interface " + name + " { String value() default \"\"; }\n"));
          write(root, "demo/Bean.java", consumerSource());
          assertProfiles(assertFactExists(analyze(temp, root)), Set.of("x"));
        }));
        tests.add(cell(row, "header-scope-pin/sibling-member", () -> {
          Path root = root(prefix, "header-scope-sibling");
          write(root, "demo/Helper.java", candidateSource(
              row, "@" + name + "(\"x\")",
              "import " + row.canonicalFqn() + ";\n",
              "")
              + "class Sibling {\n"
              + "  public @interface " + name + " { String value() default \"\"; }\n"
              + "}\n");
          write(root, "demo/Bean.java", consumerSource());
          assertProfiles(assertFactExists(analyze(temp, root)), Set.of("x"));
        }));
      }

      // Axis 7 mixed-occurrence-values: only the canonical occurrence's
      // value survives. RED: the raw arm emits both.
      tests.add(cell(row, "mixed-occurrence-values", () -> {
        Path root = root(prefix, "mixed");
        write(root, "demo/" + name + ".java", lookalikeSource(row));
        String spelling = "@" + row.canonicalFqn() + "(\"real\")\n"
            + "@" + name + "(\"look\")";
        if (method) {
          write(root, "demo/Helper.java", helperSource());
          write(root, "demo/Config.java", candidateSource(row, spelling, "", ""));
        } else {
          write(root, "demo/Helper.java", candidateSource(row, spelling, "", ""));
        }
        write(root, "demo/Bean.java", consumerSource());
        assertProfiles(assertFactExists(analyze(temp, root)), Set.of("real"));
      }));

      // Axis 8 leak-pin: the VALUE-nested @Profile under a canonical
      // import still extracts (ledger entry 10's family; the arms need
      // RAW arguments). Green at BOTH stages.
      tests.add(cell(row, "leak-pin", () -> {
        Path root = root(prefix, "leak");
        write(root, "demo/Override.java", wrapSource(row));
        String imports = "import " + row.canonicalFqn() + ";\n";
        String spelling = "@" + name + "(\"real\")\n"
            + "@Override(@" + name + "(\"leak\"))";
        if (method) {
          write(root, "demo/Helper.java", helperSource());
          write(root, "demo/Config.java", candidateSource(row, spelling, imports, ""));
        } else {
          write(root, "demo/Helper.java", candidateSource(row, spelling, imports, ""));
        }
        write(root, "demo/Bean.java", consumerSource());
        assertProfiles(assertFactExists(analyze(temp, root)), Set.of("leak", "real"));
      }));

      // Axis 11 wildcard-plus-qualified parity (impl-review round 2,
      // finding 1): a qualified canonical occurrence BESIDE a
      // wildcard-bound simple one — the parity set is the CANONICAL
      // [qualified] only (size 1 — the pre-migration raw parity was 2,
      // a fail-closed count conflict), so the re-guess emits BOTH
      // trusted values with the visibility marker. With a canonical
      // stub the TWO mirrors void uniqueMirror (not unique) — the same
      // decline path. PINS the parity-set identity change beyond
      // lookalike exclusion (the route-lane fold precedent).
      tests.add(cell(row, "wildcard-plus-qualified-parity", () -> {
        Path root = root(prefix, "wildcard-qualified");
        String imports = "import " + row.pkg() + ".*;\n";
        String spelling = "@" + row.canonicalFqn() + "(\"real\")\n@"
            + name + "(\"w\")";
        if (method) {
          write(root, "demo/Helper.java", helperSource());
          write(root, "demo/Config.java", candidateSource(row, spelling, imports, ""));
        } else {
          write(root, "demo/Helper.java", candidateSource(row, spelling, imports, ""));
        }
        write(root, "demo/Bean.java", consumerSource());
        SemanticCallFacts.Fact fact = assertFactExists(analyze(temp, root));
        assertProfiles(fact, Set.of("real", "w"));
        assertWildcardMarker(fact, "javacProfileWildcard",
            "profile_values_wildcard_ambiguous");

        // The stub variant: two set-matching mirrors void uniqueMirror —
        // the decline path answers through the SAME trust-and-mark fold.
        Path stub = root(prefix, "wildcard-qualified-stub");
        write(stub, "org/springframework/context/annotation/Profile.java",
            stubSource(row.canonicalFqn()));
        if (method) {
          write(stub, "demo/Helper.java", helperSource());
          write(stub, "demo/Config.java", candidateSource(row, spelling, imports, ""));
        } else {
          write(stub, "demo/Helper.java", candidateSource(row, spelling, imports, ""));
        }
        write(stub, "demo/Bean.java", consumerSource());
        SemanticCallFacts.Fact stubFact = assertFactExists(analyze(temp, stub));
        assertProfiles(stubFact, Set.of("real", "w"));
        assertWildcardMarker(stubFact, "javacProfileWildcard",
            "profile_values_wildcard_ambiguous");
      }));

      // Axis 9 wildcard-ambiguity-visibility: the trust-and-mark fold.
      // RED: the value is present (the raw arm) but the marker is not.
      tests.add(cell(row, "wildcard-ambiguity-visibility", () -> {
        Path root = root(prefix, "wildcard");
        String imports = "import " + row.pkg() + ".*;\n";
        if (method) {
          write(root, "demo/Helper.java", helperSource());
          write(root, "demo/Config.java", candidateSource(row, "@" + name + "(\"w\")", imports, ""));
        } else {
          write(root, "demo/Helper.java", candidateSource(row, "@" + name + "(\"w\")", imports, ""));
        }
        write(root, "demo/Bean.java", consumerSource());
        SemanticCallFacts.Fact fact = assertFactExists(analyze(temp, root));
        assertProfiles(fact, Set.of("w"));
        assertWildcardMarker(fact, "javacProfileWildcard",
            "profile_values_wildcard_ambiguous");

        // Control: an EXPLICIT noncanonical import provably wins the
        // binding (JLS 6.4.1) — no value, NO marker. RED: raw emits.
        Path explicit = root(prefix, "wildcard-explicit-noncanonical");
        write(explicit, "other/" + name + ".java", otherSource(row));
        if (method) {
          write(explicit, "demo/Helper.java", helperSource());
          write(explicit, "demo/Config.java", candidateSource(
              row, "@" + name + "(\"w\")",
              "import other." + name + ";\nimport " + row.pkg() + ".*;\n", ""));
        } else {
          write(explicit, "demo/Helper.java", candidateSource(
              row, "@" + name + "(\"w\")",
              "import other." + name + ";\nimport " + row.pkg() + ".*;\n", ""));
        }
        write(explicit, "demo/Bean.java", consumerSource());
        SemanticCallFacts.Fact explicitFact = assertFactExists(analyze(temp, explicit));
        assertProfiles(explicitFact, Set.of());
        assertWildcardMarker(explicitFact, "javacProfileWildcard", "");

        // Control: the in-file namesake shadows provably win over the
        // wildcard — no value, NO marker. RED: raw emits.
        Path namesake = root(prefix, "wildcard-namesake-shadow");
        if (method) {
          write(namesake, "demo/Helper.java", helperSource());
          write(namesake, "demo/Config.java", candidateSource(
              row, "@" + name + "(\"w\")", imports,
              "  public @interface " + name + " { String value() default \"\"; }\n"));
        } else {
          write(namesake, "demo/Helper.java", candidateSource(
              row, "@" + name + "(\"w\")", imports, "")
              + "@interface " + name + " { String value() default \"\"; }\n");
        }
        write(namesake, "demo/Bean.java", consumerSource());
        SemanticCallFacts.Fact namesakeFact = assertFactExists(analyze(temp, namesake));
        assertProfiles(namesakeFact, Set.of());
        assertWildcardMarker(namesakeFact, "javacProfileWildcard", "");
      }));
    }
    return tests;
  }

  // ------------------------------------------------------------------
  // The bespoke #202-cap survival PIN (PLAN-268 §2) — the HERMETIC
  // form (coverage-lane receipt): the escape-spelled @Profil\u0065 never
  // fabricates the profile value, and a values abstention, WHEN
  // present, caps the ladder at UNRESOLVED. The conflict's EXACT
  // manifestation is JVM-major-sensitive (the #64 lesson, values
  // edition): under the newer JDKs javac renders the unresolved
  // import's mirror with the written FQN, so the mirror is adopted,
  // value-less → the UNPROVABLE conflict → javacProfileAbstention +
  // the #202 UNRESOLVED cap; under the pinned 17 the mirror is not
  // adopted and the decline path governs (the escape spelling stays
  // invisible to the raw occurrence regex; the qualifier seam's
  // textual read mismatches the injection point → the unresolved-bean
  // arm). BOTH directions are fail-closed — "prod" never mints — and
  // the pin asserts exactly that, plus the cap where it can fire.
  // ------------------------------------------------------------------

  @Test
  void escapeSpelledProfileConflictStaysFailClosedUnderQuarkus() throws IOException {
    Path root = temp.resolve("cap-survival/src/main/java");
    write(root, "demo/Helper.java", "package demo;\n"
        + "import jakarta.enterprise.context.ApplicationScoped;\n"
        + "import org.springframework.context.annotation.Profile;\n"
        + "@ApplicationScoped @Profil\\u0065(\"prod\") public class Helper { }\n");
    write(root, "demo/Bean.java", consumerSource());
    List<SemanticCallFacts.Fact> facts = analyze(temp, root).frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertFalse(facts.isEmpty(), "the escape fixture must mint its injection fact");
    for (SemanticCallFacts.Fact fact : facts) {
      // Never fabricated: no bean_candidate evidence carries the
      // escape-spelled value.
      String profiles = ConditionProfileSurfaceMatrixSupport.attribute(fact, "profiles");
      assertFalse(profiles.contains("prod"),
          "the escape-spelled profile must never mint: " + fact.evidence());
      // Where the conflict fired, the ladder is capped EXACTLY (the
      // #202 receipt, #268-CR F6: the cap at BoundedFrameworkModel
      // certainty:469-473 returns UNRESOLVED — POSSIBLE is also wrong).
      if (!ConditionProfileSurfaceMatrixSupport.attribute(fact, "javacProfileAbstention")
          .isEmpty()) {
        assertEquals(
            SemanticCallFacts.Certainty.UNRESOLVED, fact.certainty(), fact.toString());
      }
    }
  }

  private DynamicTest cell(RowSpec row, String axis, TestBody body) {
    return DynamicTest.dynamicTest(row.simpleName() + "/" + row.kind() + "/" + axis, body::run);
  }

  private Path root(String prefix, String label) {
    return temp.resolve(prefix + "/" + label + "/src/main/java");
  }

  // ------------------------------------------------------------------
  // The #268-CR 1.3b pin (CodeRabbit F3's profile analog): a RESOLVED
  // no-arg @Profile under a wildcard import must NOT fail the block
  // closed. Boundary receipt: a bare occurrence's arguments() is the
  // empty string (TextLayer09:32-40), so the trusted-arguments
  // fallback yields the EMPTY value; the pin is no-fail-close + empty
  // value + marker present. RED on the unfixed tree (the unfixed arm
  // mints javacProfileAbstention + the UNRESOLVED cap).
  // ------------------------------------------------------------------

  @Test
  void resolvedNoArgWildcardProfileDoesNotFailClosed() throws IOException {
    Path root = temp.resolve("no-arg-wildcard-profile/src/main/java");
    write(root, "org/springframework/context/annotation/Profile.java",
        "package org.springframework.context.annotation;\n"
            + "public @interface Profile { String value() default \"\"; }\n");
    write(root, "demo/Helper.java", "package demo;\n"
        + "import jakarta.enterprise.context.ApplicationScoped;\n"
        + "import org.springframework.context.annotation.*;\n"
        + "@ApplicationScoped @Profile public class Helper { }\n");
    write(root, "demo/Bean.java", consumerSource());
    SemanticCallFacts.Fact fact = assertFactExists(analyze(temp, root));
    // No fail-close: the abstention never fires, the ladder keeps its
    // clean answer for an empty profile list.
    assertEquals("", ConditionProfileSurfaceMatrixSupport.attribute(
        fact, "javacProfileAbstention"), fact.evidence().toString());
    assertProfiles(fact, Set.of());
    // The trust-and-mark marker makes the wildcard binding loud (#264).
    assertWildcardMarker(fact, "javacProfileWildcard",
        "profile_values_wildcard_ambiguous");
  }

  // ------------------------------------------------------------------
  // The #268-CR 4.1 pin (CodeRabbit pass-2 N1): an UNREADABLE
  // VALUE-BEARING mirror keeps the fail-close. @Profile(MISSING) — a
  // resolved type with an unresolved CONSTANT (the <error> sentinel,
  // the #216 family) — beside @Override(@Profile("production")) under
  // a wildcard import: the gate's conjuncts 3 and 4 both fail, the
  // block fails closed, and "production" is NEVER minted. RED on the
  // unfixed tree (the two-conjunct gate recovers it). The cell carries
  // the demo.Override carrier AND the Profile stub (MISSING must be an
  // unresolved constant, not an unresolved type — the constructibility
  // receipt).
  // ------------------------------------------------------------------

  @Test
  void unreadableValueBearingWildcardProfileConflictStaysFailClosed() throws IOException {
    Path root = temp.resolve("unreadable-wildcard-profile/src/main/java");
    write(root, "org/springframework/context/annotation/Profile.java",
        "package org.springframework.context.annotation;\n"
            + "public @interface Profile { String value() default \"\"; }\n");
    write(root, "demo/Override.java",
        "package demo;\n"
            + "import org.springframework.context.annotation.Profile;\n"
            + "public @interface Override { Profile value(); }\n");
    write(root, "demo/Helper.java", "package demo;\n"
        + "import jakarta.enterprise.context.ApplicationScoped;\n"
        + "import org.springframework.context.annotation.*;\n"
            + "@ApplicationScoped @Profile(MISSING)\n"
            + "@Override(@Profile(\"production\"))\n"
            + "public class Helper { }\n");
    write(root, "demo/Bean.java", consumerSource());
    List<SemanticCallFacts.Fact> facts = analyze(temp, root).frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertFalse(facts.isEmpty(), "the fixture must mint its injection fact");
    for (SemanticCallFacts.Fact fact : facts) {
      String profiles = ConditionProfileSurfaceMatrixSupport.attribute(fact, "profiles");
      assertFalse(profiles.contains("production"),
          "the unreadable value must never mint: " + fact.evidence());
      if (!ConditionProfileSurfaceMatrixSupport.attribute(fact, "javacProfileAbstention")
          .isEmpty()) {
        assertEquals(
            SemanticCallFacts.Certainty.UNRESOLVED, fact.certainty(), fact.toString());
      }
    }
  }

  // ------------------------------------------------------------------
  // The conjunct-4 pin (#268-CR pass-3 review, finding 2): the
  // escape-spelled VALUE-BEARING occurrence beside a value-nested
  // NO-ARG wildcard occurrence — the hybrid only conjunct 4 closes
  // (conjuncts 1-3 all pass: the probe fires on the bare nested
  // occurrence, the canonical set is empty, the only raw-visible
  // simple occurrence is blank). The closure class is INTRINSICALLY
  // JVM-conditional (the escape mirror renders the written FQN only
  // under newer JDKs — the #64 sensitivity, values edition; under the
  // pinned 17 the mirror is not adopted and the arms are identical
  // fixed/regressed), so the pin DETECTS the arm first: where the
  // escape mirror is adopted, the hybrid MUST fail closed — a
  // conjunct-4 regression demotes it, loses the abstention, and
  // mints the wildcard marker instead (the discrimination).
  // ------------------------------------------------------------------

  @Test
  void conjunctFourHybridFailsClosedWhereTheEscapeMirrorRenders() throws IOException {
    // Arm detection: the escape-only shape (no bare simple occurrence,
    // no wildcard import needed) — does javac adopt the escape mirror?
    Path probeRoot = temp.resolve("conjunct4-arm-probe/src/main/java");
    write(probeRoot, "org/springframework/context/annotation/Profile.java",
        "package org.springframework.context.annotation;\n"
            + "public @interface Profile { String value() default \"\"; }\n");
    write(probeRoot, "demo/Helper.java", "package demo;\n"
        + "import jakarta.enterprise.context.ApplicationScoped;\n"
        + "import org.springframework.context.annotation.Profile;\n"
        + "@ApplicationScoped @Profil\\u0065(MISSING) public class Helper { }\n");
    write(probeRoot, "demo/Bean.java", consumerSource());
    boolean escapeMirrorAdopted = analyze(temp, probeRoot).frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .anyMatch(item -> !ConditionProfileSurfaceMatrixSupport.attribute(
            item, "javacProfileAbstention").isEmpty());

    // The hybrid: escape-spelled value-bearing + value-nested no-arg
    // simple occurrence, under a wildcard import.
    Path root = temp.resolve("conjunct4-hybrid/src/main/java");
    write(root, "org/springframework/context/annotation/Profile.java",
        "package org.springframework.context.annotation;\n"
            + "public @interface Profile { String value() default \"\"; }\n");
    write(root, "demo/Override.java",
        "package demo;\n"
            + "import org.springframework.context.annotation.Profile;\n"
            + "public @interface Override { Profile value(); }\n");
    write(root, "demo/Helper.java", "package demo;\n"
        + "import jakarta.enterprise.context.ApplicationScoped;\n"
        + "import org.springframework.context.annotation.*;\n"
            + "@ApplicationScoped @Profil\\u0065(MISSING)\n"
            + "@Override(@Profile)\n"
            + "public class Helper { }\n");
    write(root, "demo/Bean.java", consumerSource());
    List<SemanticCallFacts.Fact> facts = analyze(temp, root).frameworkFacts().stream()
        .filter(item -> item.relationshipType().equals("dependency_injection"))
        .toList();
    assertFalse(facts.isEmpty(), "the hybrid fixture must mint its injection fact");
    for (SemanticCallFacts.Fact fact : facts) {
      String profiles = ConditionProfileSurfaceMatrixSupport.attribute(fact, "profiles");
      assertTrue(profiles.isBlank(),
          "no value may mint from the unreadable sentinel shape: " + fact.evidence());
      if (escapeMirrorAdopted) {
        // Conjunct 4 is LIVE on this JVM: the hybrid fails closed.
        assertFalse(ConditionProfileSurfaceMatrixSupport.attribute(
            fact, "javacProfileAbstention").isEmpty(),
            "the value-bearing escape mirror must fail the block closed: "
                + fact.evidence());
        assertEquals(SemanticCallFacts.Certainty.UNRESOLVED,
            fact.certainty(), fact.toString());
        assertEquals("", ConditionProfileSurfaceMatrixSupport.attribute(
            fact, "javacProfileWildcard"), fact.evidence().toString());
      }
    }
  }

  @FunctionalInterface
  private interface TestBody {
    void run() throws IOException;
  }
}
