package com.projectlightpath.analysis.java;

import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.RowSpec;
import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.analyze;
import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.assertFactExists;
import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.assertSpecInventory;
import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.assertWildcardMarker;
import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.attribute;
import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.candidateSource;
import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.conditionSet;
import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.consumerSource;
import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.helperSource;
import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.lookalikeSource;
import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.otherSource;
import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.conditionRows;
import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.stubSource;
import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.stubPath;
import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.write;
import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.wrapSource;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
 * #268 generated matrix — the fourteen CONDITION rows (seven names ×
 * class header + producer method block). RED-stage history (PLAN-268
 * §2): axes 1 lookalike, 5 namesake (method rows), 7 mixed, 9
 * wildcard, 10b lookalike-bound stub cell FAILED on the pre-migration
 * tree — the Quarkus condition arm read simple names
 * (JavacFrameworkConditionValues raw consults, pre-2675d744); axes 2
 * canonical, 4 qualified, 6 header-scope, 8 leak, 10a wildcard-bound
 * stub pin passed. GREEN closed the failing axes with the registry
 * rows; every cell kept its name and fixture.
 *
 * <p>Axis 10 (the stub exception, PLAN-268 §2): value-bearing canonical
 * mirrors REQUIRE fixture-root stubs, these cells ONLY — a blanket stub
 * would void axis 9's predictions. The stubs declare
 * {@code String value() default ""} because the cells spell the VALUE
 * form (a name()-only stub cannot compile the cell — round-5 receipt).
 */
final class GeneratedConditionSurfaceMatrixTest {

  @TempDir
  Path temp;

  private List<RowSpec> rows() {
    List<RowSpec> specs = conditionRows();
    assertSpecInventory(specs, 14);
    return specs;
  }

  /**
   * The row-form escape restoration: a QUALIFIED canonical condition
   * occurrence on an escape-bearing file answers the UNATTRIBUTED
   * CONFLICT (the direct abstention), never the re-guess's textual
   * answer over an unattributable occurrence — and never an
   * unconditioned bean. The escape-free control twin carries the
   * condition textually.
   */
  @Test
  void escapeDeclinedQualifiedConditionRowAbstains() throws IOException {
    Path root = temp.resolve("cr-row-escape/src/main/java");
    // The condition annotation is deliberately NOT stubbed: the
    // mirror cannot resolve it, so the textual occurrence is the only
    // source (with a resolving mirror the condition attributes and
    // the defect cannot fire).
    ConditionProfileSurfaceMatrixSupport.write(root,
        ConditionProfileSurfaceMatrixSupport.stubPath(
            "jakarta.enterprise.context.ApplicationScoped"),
        ConditionProfileSurfaceMatrixSupport.stubSource(
            "jakarta.enterprise.context.ApplicationScoped"));
    ConditionProfileSurfaceMatrixSupport.write(root, "demo/Helper.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        @org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name = "flag")
        public class Helper {
          int \\u0061ux = 1;
        }
        """);
    ConditionProfileSurfaceMatrixSupport.write(root, "demo/Bean.java",
        ConditionProfileSurfaceMatrixSupport.consumerSource());
    SemanticCallFacts facts = ConditionProfileSurfaceMatrixSupport.analyze(temp, root);
    assertTrue(
        facts.frameworkFacts().stream()
            .filter(fact -> fact.callee().startsWith("demo.Helper#"))
            .anyMatch(fact ->
                !ConditionProfileSurfaceMatrixSupport.attribute(fact,
                    "javacConditionAbstention").isEmpty()),
        "the escape-declined qualified condition must surface the "
            + "abstention on the Helper candidate, never an "
            + "unconditioned bean; facts: "
            + facts.frameworkFacts());
    // The escape-free control twin: the identical bean (including the
    // folded body member) without the escape carries the condition
    // textually (no abstention) — the abstention above is attributable
    // to the escape decline alone.
    Path controlRoot = temp.resolve("cr-row-escape-control/src/main/java");
    ConditionProfileSurfaceMatrixSupport.write(controlRoot,
        ConditionProfileSurfaceMatrixSupport.stubPath(
            "jakarta.enterprise.context.ApplicationScoped"),
        ConditionProfileSurfaceMatrixSupport.stubSource(
            "jakarta.enterprise.context.ApplicationScoped"));
    ConditionProfileSurfaceMatrixSupport.write(controlRoot, "demo/Helper.java", """
        package demo;
        import jakarta.enterprise.context.ApplicationScoped;
        @ApplicationScoped
        @org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name = "flag")
        public class Helper {
          int aux = 1;
        }
        """);
    ConditionProfileSurfaceMatrixSupport.write(controlRoot, "demo/Bean.java",
        ConditionProfileSurfaceMatrixSupport.consumerSource());
    SemanticCallFacts control = ConditionProfileSurfaceMatrixSupport.analyze(temp, controlRoot);
    assertTrue(
        control.frameworkFacts().stream()
            .filter(fact -> fact.callee().startsWith("demo.Helper#"))
            .anyMatch(fact -> ConditionProfileSurfaceMatrixSupport
                .conditionSet(fact).stream()
                .anyMatch(condition -> condition.contains(
                    "org.springframework.boot.autoconfigure"
                        + ".condition.ConditionalOnProperty"))),
        "the escape-free twin's Helper candidate forms and carries the "
            + "qualified condition textually — the noneMatch below "
            + "cannot pass vacuously; facts: " + control.frameworkFacts());
    assertTrue(
        control.frameworkFacts().stream()
            .filter(fact -> fact.callee().startsWith("demo.Helper#"))
            .noneMatch(fact ->
                !ConditionProfileSurfaceMatrixSupport.attribute(fact,
                    "javacConditionAbstention").isEmpty()),
        "the escape-free twin carries no abstention on the Helper "
            + "candidate — the condition is attributed textually; "
            + "facts: " + control.frameworkFacts());
  }

  @TestFactory
  Collection<DynamicTest> matrix() {
    List<DynamicTest> tests = new ArrayList<>();
    for (RowSpec row : rows()) {
      String name = row.simpleName();
      boolean method = row.methodBlock();
      String prefix = name.toLowerCase() + "/" + row.kind();
      String source = "@" + name + "(\"x\")";

      // Axis 1 lookalike-decline: the lookalike condition never becomes
      // candidate evidence. RED: the raw arm fabricates it.
      tests.add(cell(row, "lookalike-decline", () -> {
        Path root = root(prefix, "lookalike");
        write(root, "demo/" + name + ".java", lookalikeSource(row));
        writeCandidate(root, method, candidateSource(row, source, "", ""));
        write(root, "demo/Bean.java", consumerSource());
        assertConditionSet(assertFactExists(analyze(temp, root)), Set.of());
      }));

      // Axis 2 canonical-admit: today's behavior preserved (positive control).
      tests.add(cell(row, "canonical-admit", () -> {
        Path root = root(prefix, "canonical");
        writeCandidate(root, method,
            candidateSource(row, source, "import " + row.canonicalFqn() + ";\n", ""));
        write(root, "demo/Bean.java", consumerSource());
        assertConditionSet(assertFactExists(analyze(temp, root)), Set.of(source));
      }));

      // Axis 4 qualified-admit: the qualified spelling admits (no import).
      tests.add(cell(row, "qualified-admit", () -> {
        Path root = root(prefix, "qualified");
        String qualified = "@" + row.canonicalFqn() + "(\"x\")";
        writeCandidate(root, method, candidateSource(row, qualified, "", ""));
        write(root, "demo/Bean.java", consumerSource());
        assertConditionSet(assertFactExists(analyze(temp, root)), Set.of(qualified));
      }));

      if (method) {
        // Axis 5 namesake-shadow-decline (method rows): the member
        // namesake shadows the import at the producer method block.
        // RED: the raw arm admits.
        tests.add(cell(row, "namesake-shadow-decline", () -> {
          Path root = root(prefix, "namesake");
          writeCandidate(root, method, candidateSource(
              row, source, "import " + row.canonicalFqn() + ";\n",
              "  public @interface " + name + " { String value() default \"\"; }\n"));
          write(root, "demo/Bean.java", consumerSource());
          assertConditionSet(assertFactExists(analyze(temp, root)), Set.of());
        }));
      } else {
        // Axis 6 header-scope-pin (class rows), per sub-cell: the
        // self-member namesake does NOT shadow at its own header
        // (JDK-4901280); the sibling-member namesake does NOT shadow
        // either (z23c10). Green at BOTH stages.
        tests.add(cell(row, "header-scope-pin/self-member", () -> {
          Path root = root(prefix, "header-scope-self");
          write(root, "demo/Helper.java", candidateSource(
              row, source, "import " + row.canonicalFqn() + ";\n",
              "  public @interface " + name + " { String value() default \"\"; }\n"));
          write(root, "demo/Bean.java", consumerSource());
          assertConditionSet(assertFactExists(analyze(temp, root)), Set.of(source));
        }));
        tests.add(cell(row, "header-scope-pin/sibling-member", () -> {
          Path root = root(prefix, "header-scope-sibling");
          write(root, "demo/Helper.java", candidateSource(
              row, source, "import " + row.canonicalFqn() + ";\n", "")
              + "class Sibling {\n"
              + "  public @interface " + name + " { String value() default \"\"; }\n"
              + "}\n");
          write(root, "demo/Bean.java", consumerSource());
          assertConditionSet(assertFactExists(analyze(temp, root)), Set.of(source));
        }));
      }

      // Axis 7 mixed-occurrence-values: only the canonical occurrence's
      // evidence survives. RED: the raw arm emits both.
      tests.add(cell(row, "mixed-occurrence-values", () -> {
        Path root = root(prefix, "mixed");
        write(root, "demo/" + name + ".java", lookalikeSource(row));
        String qualified = "@" + row.canonicalFqn() + "(\"real\")";
        String spelling = qualified + "\n" + source.replace("\"x\"", "\"look\"");
        writeCandidate(root, method, candidateSource(row, spelling, "", ""));
        write(root, "demo/Bean.java", consumerSource());
        assertConditionSet(assertFactExists(analyze(temp, root)), Set.of(qualified));
      }));

      // Axis 8 leak-pin: the VALUE-nested condition under a canonical
      // import still extracts (ledger entry 10's family). Green at BOTH
      // stages.
      tests.add(cell(row, "leak-pin", () -> {
        Path root = root(prefix, "leak");
        write(root, "demo/Override.java", wrapSource(row));
        String spelling = source + "\n@Override("
            + source.replace("\"x\"", "\"leak\"") + ")";
        writeCandidate(root, method, candidateSource(
            row, spelling, "import " + row.canonicalFqn() + ";\n", ""));
        write(root, "demo/Bean.java", consumerSource());
        assertConditionSet(assertFactExists(analyze(temp, root)),
            Set.of(source, source.replace("\"x\"", "\"leak\"")));
      }));

      // Axis 11 wildcard-plus-qualified parity (impl-review round 2,
      // finding 1): the canonical parity set holds the QUALIFIED
      // occurrence only (size 1 — pre-migration raw parity was 2, a
      // fail-closed count conflict), so the re-guess emits BOTH
      // trusted sources with the visibility marker. The stub variant
      // voids uniqueMirror through the two set-matching mirrors — the
      // same decline path.
      tests.add(cell(row, "wildcard-plus-qualified-parity", () -> {
        Path root = root(prefix, "wildcard-qualified");
        String imports = "import " + row.pkg() + ".*;\n";
        String qualified = "@" + row.canonicalFqn() + "(\"real\")";
        String spelling = qualified + "\n" + source;
        writeCandidate(root, method, candidateSource(row, spelling, imports, ""));
        write(root, "demo/Bean.java", consumerSource());
        SemanticCallFacts.Fact fact = assertFactExists(analyze(temp, root));
        assertConditionSet(fact, Set.of(qualified, source));
        assertWildcardMarker(fact, "javacConditionWildcard",
            "condition_values_wildcard_ambiguous");

        Path stub = root(prefix, "wildcard-qualified-stub");
        write(stub, stubPath(row.canonicalFqn()), stubSource(row.canonicalFqn()));
        writeCandidate(stub, method, candidateSource(row, spelling, imports, ""));
        write(stub, "demo/Bean.java", consumerSource());
        SemanticCallFacts.Fact stubFact = assertFactExists(analyze(temp, stub));
        assertConditionSet(stubFact, Set.of(qualified, source));
        assertWildcardMarker(stubFact, "javacConditionWildcard",
            "condition_values_wildcard_ambiguous");
      }));

      // Axis 9 wildcard-ambiguity-visibility: the trust-and-mark fold.
      // RED: the evidence is present (the raw arm) but the marker is not.
      tests.add(cell(row, "wildcard-ambiguity-visibility", () -> {
        Path root = root(prefix, "wildcard");
        String imports = "import " + row.pkg() + ".*;\n";
        writeCandidate(root, method, candidateSource(row, source, imports, ""));
        write(root, "demo/Bean.java", consumerSource());
        SemanticCallFacts.Fact fact = assertFactExists(analyze(temp, root));
        assertConditionSet(fact, Set.of(source));
        assertWildcardMarker(fact, "javacConditionWildcard",
            "condition_values_wildcard_ambiguous");

        // Control: an EXPLICIT noncanonical import provably wins (JLS
        // 6.4.1) — no evidence, NO marker. RED: raw emits.
        Path explicit = root(prefix, "wildcard-explicit-noncanonical");
        write(explicit, "other/" + name + ".java", otherSource(row));
        writeCandidate(explicit, method, candidateSource(
            row, source, "import other." + name + ";\n" + imports, ""));
        write(explicit, "demo/Bean.java", consumerSource());
        SemanticCallFacts.Fact explicitFact = assertFactExists(analyze(temp, explicit));
        assertConditionSet(explicitFact, Set.of());
        assertWildcardMarker(explicitFact, "javacConditionWildcard", "");

        // Control: the in-file namesake shadows provably win over the
        // wildcard — no evidence, NO marker. RED: raw emits.
        Path namesake = root(prefix, "wildcard-namesake-shadow");
        if (method) {
          writeCandidate(namesake, method, candidateSource(
              row, source, imports,
              "  public @interface " + name + " { String value() default \"\"; }\n"));
        } else {
          write(namesake, "demo/Helper.java", candidateSource(row, source, imports, "")
              + "@interface " + name + " { String value() default \"\"; }\n");
        }
        write(namesake, "demo/Bean.java", consumerSource());
        SemanticCallFacts.Fact namesakeFact = assertFactExists(analyze(temp, namesake));
        assertConditionSet(namesakeFact, Set.of());
        assertWildcardMarker(namesakeFact, "javacConditionWildcard", "");
      }));

      // Axis 10 mixed-set-sibling-answer pin (the stub exception): two
      // sub-cells in one generated body (the PLAN-262 batching fold —
      // still generated, still named per row × axis).
      tests.add(cell(row, "mixed-set-sibling-answer-pin", () -> {
        // The sibling must differ from the probed name (RED receipt:
        // the Conditional row's own-name sibling doubled the occurrence
        // count and voided uniqueMirror) — and its simple name must not
        // be a PREFIX of the probed name either, or the negative
        // demo-lookalike assertion collides.
        String siblingName = "ConditionalOnProperty".equals(name)
            ? "ConditionalOnExpression" : "ConditionalOnProperty";
        String siblingFqn = "org.springframework.boot.autoconfigure.condition." + siblingName;
        // (a) wildcard-bound: the probed name and the stub-resolved
        // canonical sibling BOTH answer from mirrors (the
        // answeredConflict arm) — evidence present, NO marker, NO
        // abstention. Green at BOTH stages (a pin).
        Path wildcardRoot = root(prefix, "stub-wildcard");
        // #268-CR F1 blast radius: the stub paths derive from the FQNs
        // (Conditional lives in the Context package) and the cells
        // carry BOTH wildcard imports so the cross-package sibling
        // resolves beside the probed name.
        write(wildcardRoot, stubPath(row.canonicalFqn()), stubSource(row.canonicalFqn()));
        write(wildcardRoot, stubPath(siblingFqn), stubSource(siblingFqn));
        String spelling = "@" + siblingName + "(\"y\")\n" + source;
        writeCandidate(wildcardRoot, method, candidateSource(
            row, spelling, wildcardImports(row, siblingFqn), ""));
        write(wildcardRoot, "demo/Bean.java", consumerSource());
        SemanticCallFacts.Fact wildcardFact =
            assertFactExists(analyze(temp, wildcardRoot));
        // Impl-review round 1, finding 1: the probed evidence always
        // carries an argument render ("(value=...)"), so the FQN + "("
        // is precise — the bare FQN cannot discriminate for the
        // Conditional row, whose FQN is a substring of the sibling's.
        assertConditionContains(wildcardFact, siblingFqn);
        assertConditionContains(wildcardFact, row.canonicalFqn() + "(");
        assertNotConditionContains(wildcardFact, "demo." + name);
        assertNoAbstention(wildcardFact);
        assertWildcardMarker(wildcardFact, "javacConditionWildcard", "");

        // (b) lookalike-bound, RE-BASELINED at #268-CR (plan round 1,
        // finding 2): the demo namesake is a CROSS-FILE same-package
        // shadow — the #264 fragment shape the probe cannot see and
        // the trust-and-mark fold deliberately ADMITS WITH THE MARKER
        // (JLS 6.4.1: same-package wins over the on-demand import, so
        // the trusted value is the JLS-correct binding; ledger entry
        // 9's family). The lookalike's raw source IS present, the
        // marker FIRES, no abstention. The mirror path still declines
        // the lookalike (no demo.-rendered mirror evidence).
        Path lookalikeRoot = root(prefix, "stub-lookalike");
        write(lookalikeRoot, "demo/" + name + ".java", lookalikeSource(row));
        write(lookalikeRoot, stubPath(siblingFqn), stubSource(siblingFqn));
        writeCandidate(lookalikeRoot, method, candidateSource(
            row, spelling, wildcardImports(row, siblingFqn), ""));
        write(lookalikeRoot, "demo/Bean.java", consumerSource());
        SemanticCallFacts.Fact lookalikeFact =
            assertFactExists(analyze(temp, lookalikeRoot));
        assertConditionContains(lookalikeFact, siblingFqn);
        assertConditionContains(lookalikeFact, source);
        assertNotConditionContains(lookalikeFact, "demo." + name);
        // The assertion split (plan round 2, finding 2): 10b asserts
        // the abstention attributes directly plus the marker PRESENT
        // (the shared helper's marker-empty assert contradicts the
        // re-baselined outcome).
        assertEquals("", attribute(lookalikeFact, "javacProfileAbstention"),
            lookalikeFact.evidence().toString());
        assertEquals("", attribute(lookalikeFact, "javacConditionAbstention"),
            lookalikeFact.evidence().toString());
        assertWildcardMarker(lookalikeFact, "javacConditionWildcard",
            "condition_values_wildcard_ambiguous");
      }));

      // Axis 14 (trusted arm x declined sibling — impl-review round 1
      // pinned the fail-close; RE-BASELINED at pass-2 N2): the trusted
      // sources are ORDINARY evidence (no mirror answered them), so the
      // CR-1 dominance is NOT tripped — the declined sibling flows the
      // normal DECLINED path, the re-guess recovers the trusted
      // evidence, and the marker fires. The abstention stays silent.
      tests.add(cell(row, "trusted-arm-declined-sibling-recovery-pin", () -> {
        String declinedName = "ConditionalOnMissingClass".equals(name)
            ? "ConditionalOnBean" : "ConditionalOnMissingClass";
        String declinedFqn = "org.springframework.boot.autoconfigure.condition."
            + declinedName;
        Path root = root(prefix, "trusted-declined-sibling");
        String spelling = "@" + declinedFqn + "(\"y\")\n" + source;
        writeCandidate(root, method, candidateSource(
            row, spelling, wildcardImports(row, null), ""));
        write(root, "demo/Bean.java", consumerSource());
        SemanticCallFacts.Fact fact = assertFactExists(analyze(temp, root));
        assertConditionContains(fact, source);
        assertEquals("", attribute(fact, "javacConditionAbstention"),
            fact.evidence().toString());
        assertWildcardMarker(fact, "javacConditionWildcard",
            "condition_values_wildcard_ambiguous");
      }));

      // Axis 15 (escape-hybrid fail-close — CodeRabbit pass-3 comment
      // 4934996051, the condition-side conjunct-4 analog): an
      // escape-spelled VALUE-BEARING occurrence
      // (@{Name-last-letter-escape}(MISSING) — the <error> sentinel)
      // beside a VISIBLE value-nested no-arg wildcard occurrence, with
      // the row's stub. Where the escape mirror renders (newer JDKs —
      // the conjunct-4 pin's arm-detection pattern; under the pinned 17
      // the arms are identical fixed/regressed), the block MUST fail
      // closed: javacConditionAbstention present, NO marker, NO
      // trusted evidence. Mutation-discriminating on adopting JVMs.
      tests.add(cell(row, "escape-hybrid-fail-close-pin", () -> {
        // The closure class exists only with the index ARMED: a
        // concurrent flag-writing test (the suite's javac-migration
        // families) can disable it mid-lane — the full-lane receipt
        // (14/14 cells flaked red in the first run, green in
        // isolation; that run was a working-tree artifact — the
        // mutation check's git checkout had wiped the uncommitted
        // arm). With the index off there are NO mirrors and the
        // fixed/mutated trees are identical: the strict asserts skip.
        // NOTE (impl-review pass-3b, finding 1): unlike the profile
        // conjunct-4 pin (whose no-stub fixture is genuinely
        // JVM-sensitive), THIS fixture's stub makes the escape mirror
        // render under the pinned 17 TOO — mutation-verified live on
        // both pinned JDKs (17 and 25): the strict asserts RUN in the
        // gate lane, not vacuously.
        if (!JavacSourceSymbolIndex.enabled()) {
          return;
        }
        String escaped = "@" + name.substring(0, name.length() - 1)
            + "\\u00" + Integer.toHexString(name.charAt(name.length() - 1));
        // Arm detection: the escape-only shape (no visible simple
        // occurrence) — does javac adopt the escape mirror?
        Path probeRoot = root(prefix, "escape-hybrid-probe");
        write(probeRoot, stubPath(row.canonicalFqn()), stubSource(row.canonicalFqn()));
        writeCandidate(probeRoot, method, candidateSource(
            row, escaped + "(MISSING)", "import " + row.pkg() + ".*;\n", ""));
        write(probeRoot, "demo/Bean.java", consumerSource());
        boolean escapeMirrorAdopted = analyze(temp, probeRoot).frameworkFacts().stream()
            .filter(item -> item.relationshipType().equals("dependency_injection"))
            .anyMatch(item -> !attribute(item, "javacConditionAbstention").isEmpty());

        // The hybrid: escape-spelled value-bearing + the value-nested
        // no-arg visible occurrence, under a wildcard import.
        Path root = root(prefix, "escape-hybrid");
        write(root, stubPath(row.canonicalFqn()), stubSource(row.canonicalFqn()));
        write(root, "demo/Override.java",
            "package demo;\n"
                + "import " + row.canonicalFqn() + ";\n"
                + "public @interface Override { " + name + " value(); }\n");
        writeCandidate(root, method, candidateSource(
            row, escaped + "(MISSING)\n@Override(@" + name + ")",
            "import " + row.pkg() + ".*;\n", ""));
        write(root, "demo/Bean.java", consumerSource());
        SemanticCallFacts.Fact fact = assertFactExists(analyze(temp, root));
        if (escapeMirrorAdopted) {
          assertEquals("condition_mirror_unattributed",
              attribute(fact, "javacConditionAbstention"), fact.evidence().toString());
          assertEquals("", attribute(fact, "javacConditionWildcard"),
              fact.evidence().toString());
          assertConditionSet(fact, Set.of());
        } else {
          // The pinned-17 arm: the hermetic invariants (nothing minted
          // from the sentinel; the escape-held value never appears).
          assertNotConditionContains(fact, "MISSING");
        }
      }));

      // Axis 12 (no-arg wildcard, stub root — CodeRabbit F3): a RESOLVED
      // no-arg condition under a wildcard import must NOT fail the
      // block closed. The trusted arm contributes the raw source; the
      // trusted-arm channel is controller-deduped (the single-
      // occurrence shape makes the divergence invisible; the note
      // rides the comment). RED on the unfixed tree (the unanswerable
      // mirror fails the block closed with the abstention).
      tests.add(cell(row, "no-arg-wildcard-stub-pin", () -> {
        Path root = root(prefix, "stub-no-arg");
        write(root, stubPath(row.canonicalFqn()), stubSource(row.canonicalFqn()));
        writeCandidate(root, method, candidateSource(
            row, "@" + name, wildcardImports(row, null), ""));
        write(root, "demo/Bean.java", consumerSource());
        SemanticCallFacts.Fact fact = assertFactExists(analyze(temp, root));
        assertConditionSet(fact, Set.of("@" + name));
        assertEquals("", attribute(fact, "javacConditionAbstention"),
            fact.evidence().toString());
        assertWildcardMarker(fact, "javacConditionWildcard",
            "condition_values_wildcard_ambiguous");
      }));

      // Axis 13 (mixed resolved+unresolved wildcard — CodeRabbit F4): a
      // resolved sibling (mirror-answered) beside the probed name (no
      // stub) — BOTH evidences present, no abstention, the marker
      // fires for the probed row. The assertions are SHAPE-DISTINCT:
      // the probed name's raw SOURCE spelling vs the sibling's
      // mirror-rendered FQN + "(" (the axis-10 pair's shape
      // distinction — the prefix relation is harmless). RED on the
      // unfixed tree (the probed name's evidence dropped).
      tests.add(cell(row, "mixed-wildcard-completeness-pin", () -> {
        String resolvedName = "ConditionalOnMissingClass".equals(name)
            ? "ConditionalOnBean" : "ConditionalOnMissingClass";
        String resolvedFqn = "org.springframework.boot.autoconfigure.condition."
            + resolvedName;
        Path root = root(prefix, "stub-mixed");
        write(root, stubPath(resolvedFqn), stubSource(resolvedFqn));
        String spelling = "@" + resolvedName + "(\"y\")\n" + source;
        writeCandidate(root, method, candidateSource(
            row, spelling, wildcardImports(row, resolvedFqn), ""));
        write(root, "demo/Bean.java", consumerSource());
        SemanticCallFacts.Fact fact = assertFactExists(analyze(temp, root));
        assertConditionContains(fact, resolvedFqn);
        assertConditionContains(fact, source);
        assertEquals("", attribute(fact, "javacConditionAbstention"),
            fact.evidence().toString());
        assertWildcardMarker(fact, "javacConditionWildcard",
            "condition_values_wildcard_ambiguous");
      }));
    }
    return tests;
  }

  // ------------------------------------------------------------------
  // Private helpers (the zero-edit rule: the generators carry their own).
  // ------------------------------------------------------------------

  /**
   * The dual wildcard-import line for the stub cells: the probed row's
   * package plus the sibling's (NULL sibling = the row's alone). The
   * #268-CR F1 blast-radius rule — the cross-package Conditional row's
   * Boot sibling must still resolve.
   */
  private static String wildcardImports(
      ConditionProfileSurfaceMatrixSupport.RowSpec row, String siblingFqn) {
    String own = "import " + row.pkg() + ".*;\n";
    if (siblingFqn == null
        || siblingFqn.substring(0, siblingFqn.lastIndexOf('.')).equals(row.pkg())) {
      return own;
    }
    return own + "import "
        + siblingFqn.substring(0, siblingFqn.lastIndexOf('.')) + ".*;\n";
  }

  private static void writeCandidate(Path root, boolean method, String candidate)
      throws IOException {
    if (method) {
      write(root, "demo/Helper.java", helperSource());
      write(root, "demo/Config.java", candidate);
    } else {
      write(root, "demo/Helper.java", candidate);
    }
  }

  private static void assertConditionSet(SemanticCallFacts.Fact fact, Set<String> expected) {
    assertEquals(expected, conditionSet(fact), () -> fact.evidence().toString());
  }

  private static void assertConditionContains(SemanticCallFacts.Fact fact, String fragment) {
    assertTrue(conditionSet(fact).stream().anyMatch(item -> item.contains(fragment)),
        () -> fragment + " missing from " + fact.evidence());
  }

  private static void assertNotConditionContains(SemanticCallFacts.Fact fact, String fragment) {
    assertFalse(conditionSet(fact).stream().anyMatch(item -> item.contains(fragment)),
        () -> fragment + " must not appear in " + fact.evidence());
  }

  /**
   * No MIRROR abstention of either kind and no wildcard marker: the
   * #202 mirror-unattributed caps must stay silent. Deliberately NOT a
   * certainty check — a profile/condition-bearing candidate legitimately
   * ladder-abstains (profileSelectionUnknown/hasConditions → UNRESOLVED
   * is the correct #202-era answer, untouched by this migration).
   */
  private static void assertNoAbstention(SemanticCallFacts.Fact fact) {
    assertEquals("", attribute(fact, "javacProfileAbstention"), fact.evidence().toString());
    assertEquals("", attribute(fact, "javacConditionAbstention"), fact.evidence().toString());
    assertEquals("", attribute(fact, "javacProfileWildcard"), fact.evidence().toString());
    assertEquals("", attribute(fact, "javacConditionWildcard"), fact.evidence().toString());
  }

  private DynamicTest cell(RowSpec row, String axis, TestBody body) {
    return DynamicTest.dynamicTest(row.simpleName() + "/" + row.kind() + "/" + axis, body::run);
  }

  private Path root(String prefix, String label) {
    return temp.resolve(prefix + "/" + label + "/src/main/java");
  }

  @FunctionalInterface
  private interface TestBody {
    void run() throws IOException;
  }
}
