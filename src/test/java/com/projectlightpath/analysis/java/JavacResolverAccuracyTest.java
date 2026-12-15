package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Red/green gate for the javac resolver spike. */
class JavacResolverAccuracyTest {
  private static final ObjectMapper MAPPER = new ObjectMapper();
  private static final Set<String> BASELINE_WRONG =
      Set.of("N22", "N23", "N34", "N36", "A9", "A10", "A11", "A13", "A14", "A15",
          "A16b", "A17", "A20", "I1", "I2", "I3", "I5");
  private static final Set<String> BASELINE_LOST =
      Set.of("N28", "N32", "A1", "A4", "A7", "D1", "D3", "D4", "D6", "D7", "D8", "D9");
  private static final Set<String> BASELINE_ADDED =
      Set.of("N34", "N36", "A10", "A13", "A14", "A16b", "A17", "A20");
  private static final Set<String> BASELINE_ABSTENTION =
      Set.of("A2", "A5", "A8", "I1", "I2", "I3", "I5");
  private static final Set<JavacResolverCell.Family> SERVICE_LOADER_FAMILIES =
      Set.of(JavacResolverCell.Family.PRECEDENCE, JavacResolverCell.Family.STATIC_OWNER,
          JavacResolverCell.Family.DOLLAR_OWNER, JavacResolverCell.Family.INCOMPLETE);
  private static final Set<String> NEW_FAMILIES_ALL_ZERO = Set.of(
      "AN1", "AN2", "AN3", "AN4", "AN5", "AN6", "AN7", "AA1", "AA2", "AA3", "AA4",
      "TU1", "TU2", "TU3", "TU4", "TS1", "TS2", "TS3", "TS4", "TS5", "TS6", "TS7",
      "TS8", "TS9", "R1", "R2", "R3", "R4", "R5", "R6", "R7", "R8");

  private static boolean isNewFamily(JavacResolverCell.Family family) {
    return !SERVICE_LOADER_FAMILIES.contains(family);
  }

  @TempDir Path temp;

  @Test
  void javacPathMeetsGoThresholdsAndTextualBaselineStaysVisible() throws IOException {
    JavacResolverAccuracyHarness.Report report =
        JavacResolverAccuracyHarness.run(temp.resolve("work"), JavacResolverFixtureCatalog.cells());
    Path observation = temp.resolve("observation.json");
    report.write(observation);

    JavacResolverMetrics javac = report.javacTotals();
    assertEquals(0, javac.wrongDefinite());
    assertEquals(0, javac.wrongServiceType());
    assertEquals(0, javac.lost());
    assertEquals(0, javac.downgraded());
    assertEquals(0, javac.added());
    assertEquals(0, javac.unexpectedFact());
    assertEquals(0, javac.abstentionMismatch());

    JavacResolverMetrics baseline = serviceLoaderBaselineTotals(report);
    Set<String> blocked = new TreeSet<>();
    for (JavacResolverAccuracyHarness.CellReport item : report.cells()) {
      if (item.blocked()) {
        blocked.add(item.cell().id());
      }
    }
    assertEquals(expectedCount(BASELINE_WRONG, blocked), baseline.wrongDefinite());
    assertEquals(expectedCount(BASELINE_LOST, blocked), baseline.lost());
    assertEquals(expectedCount(BASELINE_ADDED, blocked), baseline.added());
    assertEquals(expectedCount(BASELINE_ABSTENTION, blocked), baseline.abstentionMismatch());
    assertEquals(expectedCells(BASELINE_WRONG, blocked),
        cellsWith(report, "wrongDefinite", true, SERVICE_LOADER_FAMILIES));
    assertEquals(expectedCells(BASELINE_LOST, blocked),
        cellsWith(report, "lost", true, SERVICE_LOADER_FAMILIES));
    assertEquals(0, report.cells().stream()
        .filter(JavacResolverAccuracyHarness.CellReport::blocked)
        .filter(item -> !List.of("N22", "N23").contains(item.cell().id()))
        .count());
    assertTrue(report.cells().stream()
        .filter(item -> !item.blocked())
        .allMatch(item -> item.cell().release() <= Runtime.version().feature()));
  }

  @Test
  void everyJavacFactCarriesSymbolEvidenceAndIncompleteInputsArePossible() throws IOException {
    JavacResolverAccuracyHarness.Report report =
        JavacResolverAccuracyHarness.run(temp.resolve("evidence-work"), JavacResolverFixtureCatalog.cells());
    for (JavacResolverAccuracyHarness.CellReport cell : report.cells()) {
      if (!SERVICE_LOADER_FAMILIES.contains(cell.cell().family())) {
        continue;
      }
      for (JavacResolverFact fact : cell.javac().facts()) {
        assertEquals("java.util.ServiceLoader", fact.owner());
        assertEquals("load", fact.member());
        assertEquals("PUBLIC_STATIC", fact.accessibility());
        assertFalse(fact.serviceType().isBlank());
      }
    }
    for (String id : List.of("I1", "I2", "I3", "I4", "I5")) {
      JavacResolverAccuracyHarness.CellReport cell = cell(report, id);
      assertTrue(cell.javac().facts().stream().noneMatch(fact -> fact.certainty().equals("DEFINITE")),
          id + " must not emit DEFINITE: " + cell.javac().facts());
      boolean diagnostic = cell.javac().facts().stream()
          .anyMatch(fact -> !fact.diagnostics().isEmpty())
          || cell.javac().abstentions().stream().anyMatch(item -> !item.diagnostics().isEmpty());
      assertTrue(diagnostic, id + " must carry a diagnostic");
    }
  }

  @Test
  void freshRunsProduceIdenticalFacts() throws IOException {
    Path first = temp.resolve("run-1.json");
    Path second = temp.resolve("run-2.json");
    runHarness(temp.resolve("work-1"), first);
    runHarness(temp.resolve("work-2"), second);
    JsonNode firstReport = MAPPER.readTree(first.toFile());
    JsonNode secondReport = MAPPER.readTree(second.toFile());
    assertTrue(firstReport.get("deterministic").asBoolean());
    assertTrue(secondReport.get("deterministic").asBoolean());
    assertEquals(canonicalSites(firstReport), canonicalSites(secondReport));
    assertEquals("javac-symbol-resolver-observation.v1", secondReport.get("schema").asText());
    assertEquals(JavacResolverFixtureCatalog.cells().size(), secondReport.get("cells").size());
    assertNoAbsolutePaths(secondReport);
  }

  @Test
  void committedObservationMatchesAFreshRun() throws IOException {
    Path committed = Path.of("spike/results/javac-symbol-resolver-observation.json");
    assertTrue(Files.exists(committed), "committed observation is missing");
    Path fresh = temp.resolve("fresh-observation.json");
    runHarness(temp.resolve("fresh-work"), fresh);
    JsonNode freshTree = MAPPER.readTree(fresh.toFile());
    Set<String> blocked = new java.util.TreeSet<>();
    for (JsonNode cell : freshTree.get("cells")) {
      if (cell.get("blocked").asBoolean()) {
        blocked.add(cell.get("id").asText());
      }
    }
    assertEquals(
        evidenceView(MAPPER.readTree(committed.toFile()), blocked),
        evidenceView(freshTree, blocked));
  }

  @Test
  void baselineSelectionEvidenceIsExplicit() throws IOException {
    JavacResolverAccuracyHarness.Report report =
        JavacResolverAccuracyHarness.run(temp.resolve("selection-work"),
            JavacResolverFixtureCatalog.cells());
    assertEquals("demo/Cash.java", cell(report, "D1").baseline().selectedPath());
    assertEquals("demo/Outer.java", cell(report, "D2").baseline().selectedPath());
    assertEquals("demo/Outer.java", cell(report, "D3").baseline().selectedPath());
    assertEquals("a.java", cell(report, "D4").baseline().selectedPath());
    assertEquals("", cell(report, "D6").baseline().selectedPath());
    assertEquals("demo/Cash.java", cell(report, "D7").baseline().selectedPath());
    assertEquals("", cell(report, "D8").baseline().selectedPath());
    assertEquals("a.java", cell(report, "D9").baseline().selectedPath());
  }

  @Test
  void tooNewReleaseIsBlockedInsteadOfFailingTheGate() throws IOException {
    JavacResolverCell blocked = new JavacResolverCell(
        "BLOCKED", JavacResolverCell.Family.PRECEDENCE, "demo/Bridge.java", "demo.Bridge",
        "audit", 99,
        Map.of("demo/Bridge.java", """
            package demo;
            import java.util.*;
            class Bridge { void audit() { ServiceLoader.load(Object.class); } }
            """),
        List.of(), JavacResolverCell.BaselineMode.NONE,
        List.of(new JavacResolverCell.ExpectedSite(
            JavacResolverCell.Expectation.DEFINITE, "java.lang.Object")));
    JavacResolverAccuracyHarness.Report report =
        JavacResolverAccuracyHarness.run(temp.resolve("blocked-work"), List.of(blocked));
    assertTrue(report.cells().get(0).blocked());
    assertEquals(0, report.javacTotals().wrongDefinite());
    assertEquals(0, report.javacTotals().lost());
  }

  @Test
  void annotationAndVarargsParameterTypesUseJavacNotTextualHeuristics() throws IOException {
    String source = """
        package demo;
        import java.lang.annotation.*;
        class Probe {
          void varargs(String @$Ann... args) { }
          void annotated(@Ann(value = 1) String value) { }
        }
        @Target(ElementType.TYPE_USE) @interface $Ann { }
        @Target(ElementType.TYPE_USE) @interface Ann { int value(); }
        """;
    assertEquals("java.lang.String[]",
        JavacSourceSymbolResolver.parameterType(source, "demo.Probe", "varargs", 0, temp));
    assertEquals("java.lang.String",
        JavacSourceSymbolResolver.parameterType(source, "demo.Probe", "annotated", 0, temp));
    assertEquals("String@$Ann[]", SourceMetadataScanner.parameterType("String @$Ann... args"));
    assertEquals("(value=1)String", SourceMetadataScanner.parameterType("@Ann(value = 1) String value"));
  }

  /**
   * K208's unit pin (#243 round-10 §14.2, 4917185133): the textual
   * parameter-type extractor must split type from name on ANY Java
   * whitespace — an ASCII-space-only split parses `String\tx` as one
   * token (rendering `Stringx`) and leaves a tab-separated `final`
   * unstripped (`finalString`). The two parser arms of the class:
   * the TextLayer19 separator (via the K208 cell) and TextLayer02's
   * parameterType + its `final\s+` modifier strip (here). Mutation
   * M34 reds this cell together with K208.
   */
  @Test
  void tabSeparatedParameterNamesSplit() {
    assertEquals("String", SourceMetadataScanner.parameterType("String\tx"));
    assertEquals("String", SourceMetadataScanner.parameterType("final\tString\tx"));
    assertEquals("String", SourceMetadataScanner.parameterType("final String x"));
    assertEquals("Helper", SourceMetadataScanner.parameterType("Helper\th"));
    // K211 (#274 item 1, 4918885360): post-name array dimension ranks
    // belong to the TYPE — `Helper\th[]` reported Helper (the ranks
    // stayed on the NAME), corrupting the emitted parameter evidence
    // and the javac-descriptor repair paths. RED by run pre-fix.
    assertEquals("Helper[]", SourceMetadataScanner.parameterType("Helper\th[]"));
    assertEquals("Helper[][]", SourceMetadataScanner.parameterType("Helper\th[][]"));
    assertEquals("Helper[]", SourceMetadataScanner.parameterType("Helper h[]"));
    assertEquals("int[]", SourceMetadataScanner.parameterType("final\tint\tx[]"));
    // the prefix/suffix-overlap cell: brackets on BOTH sides (legal
    // Java meaning Helper[][] h) — only the name's ranks move.
    assertEquals("Helper[][]", SourceMetadataScanner.parameterType("Helper[]\th[]"));
    // the Unicode NAME cell: the relocation runs on the name token, so
    // a \w class (which cannot match é) would leave the name
    // unchanged — kill-attributed to M38.
    assertEquals("Helper[]", SourceMetadataScanner.parameterType("Helper\thé[]"));
    // unchanged controls: type-side ranks, scalar tab-separated,
    // varargs.
    assertEquals("Helper[]", SourceMetadataScanner.parameterType("Helper[]\th"));
    assertEquals("int", SourceMetadataScanner.parameterType("int\tx"));
    assertEquals("Helper[]", SourceMetadataScanner.parameterType("Helper...\th"));
  }

  /**
   * K211/K212 (#274 items 1+2, 4918885360/4918885381 — the
   * TextLayer19 parameters arm): the post-name `[]` ranks must move
   * from the NAME into the TYPE (tab- and space-separated forms, one
   * and several ranks, the both-sides overlap, a Unicode name), the
   * receiver and scalar shapes stay unchanged, and the ORDINARY
   * tab-separated parameter is pinned directly (`int\tx` → int/x —
   * the round-10 companion test checked parameterType, never
   * parameters; a normalize-only-when-a-space-is-present regression
   * would pass K208 and skip this).
   */
  @Test
  void tabSeparatedArrayDimensionRanksRelocate() {
    SourceMetadataScannerState.SourceFile file =
        new SourceMetadataScannerState.SourceFile(
            java.nio.file.Path.of("demo/C.java"), "demo/C.java",
            "package demo; class C { void m(int x) { } }",
            "package demo; class C { void m(int x) { } }",
            "demo", "demo.C", "C", 0, false, false);
    List<SourceMetadataScannerState.Parameter> one =
        SourceMetadataScanner.parameters(file, "Helper\th[]");
    assertEquals(1, one.size());
    assertEquals("Helper[]", one.get(0).type());
    assertEquals("h", one.get(0).name());
    List<SourceMetadataScannerState.Parameter> two =
        SourceMetadataScanner.parameters(file, "Helper\th[][]");
    assertEquals(1, two.size());
    assertEquals("Helper[][]", two.get(0).type());
    assertEquals("h", two.get(0).name());
    List<SourceMetadataScannerState.Parameter> spaced =
        SourceMetadataScanner.parameters(file, "Helper h[]");
    assertEquals(1, spaced.size());
    assertEquals("Helper[]", spaced.get(0).type());
    assertEquals("h", spaced.get(0).name());
    List<SourceMetadataScannerState.Parameter> typeSide =
        SourceMetadataScanner.parameters(file, "Helper[]\th");
    assertEquals(1, typeSide.size());
    assertEquals("Helper[]", typeSide.get(0).type());
    assertEquals("h", typeSide.get(0).name());
    List<SourceMetadataScannerState.Parameter> overlap =
        SourceMetadataScanner.parameters(file, "Helper[]\th[]");
    assertEquals(1, overlap.size());
    assertEquals("Helper[][]", overlap.get(0).type());
    assertEquals("h", overlap.get(0).name());
    List<SourceMetadataScannerState.Parameter> unicode =
        SourceMetadataScanner.parameters(file, "Helper\thé[]");
    assertEquals(1, unicode.size());
    assertEquals("Helper[]", unicode.get(0).type());
    assertEquals("hé", unicode.get(0).name());
    // K212 (#274 item 2, 4918885381): the ordinary tab-separated
    // parameter pinned directly.
    List<SourceMetadataScannerState.Parameter> scalar =
        SourceMetadataScanner.parameters(file, "int\tx");
    assertEquals(1, scalar.size());
    assertEquals("int", scalar.get(0).type());
    assertEquals("x", scalar.get(0).name());
    // the receiver control: name `this`, no bracket relocation.
    List<SourceMetadataScannerState.Parameter> receiver =
        SourceMetadataScanner.parameters(file, "Child< T >\tthis");
    assertEquals(1, receiver.size());
    assertEquals("Child< T >", receiver.get(0).type());
    assertEquals("this", receiver.get(0).name());
    // the empty-component control: no phantom parameter.
    assertTrue(SourceMetadataScanner.parameters(file, "").isEmpty());
    // the trailing-comma path through splitArguments: the empty tail
    // emits no PHANTOM parameter — the one real parameter parses
    // (Helper[]/h) and the count stays one (impl-review round-1 probe
    // receipt, re-probed by run).
    List<SourceMetadataScannerState.Parameter> trailingComma =
        SourceMetadataScanner.parameters(file, "Helper h[],");
    assertEquals(1, trailingComma.size());
    assertEquals("Helper[]", trailingComma.get(0).type());
    assertEquals("h", trailingComma.get(0).name());
  }

  @Test
  void newFamilyCellsMeetGoThresholds() throws IOException {
    JavacResolverAccuracyHarness.Report report =
        JavacResolverAccuracyHarness.run(temp.resolve("shape-work"), JavacResolverFixtureCatalog.cells());
    List<JavacResolverAccuracyHarness.CellReport> newCells = report.cells().stream()
        .filter(item -> isNewFamily(item.cell().family()))
        .toList();
    assertEquals(NEW_FAMILIES_ALL_ZERO,
        newCells.stream().map(item -> item.cell().id())
            .collect(java.util.stream.Collectors.toCollection(TreeSet::new)),
        "the new-family cell set must match the plan matrix");
    for (JavacResolverAccuracyHarness.CellReport cell : newCells) {
      JavacResolverMetrics metrics = cell.javacMetrics();
      assertEquals(0, metrics.wrongDefinite(), cell.cell().id() + " wrongDefinite");
      assertEquals(0, metrics.wrongServiceType(), cell.cell().id() + " wrongServiceType");
      assertEquals(0, metrics.lost(), cell.cell().id() + " lost");
      assertEquals(0, metrics.downgraded(), cell.cell().id() + " downgraded");
      assertEquals(0, metrics.added(), cell.cell().id() + " added");
      assertEquals(0, metrics.unexpectedFact(), cell.cell().id() + " unexpectedFact");
      assertEquals(0, metrics.abstentionMismatch(), cell.cell().id() + " abstentionMismatch");
    }
    for (JavacResolverFact fact : newCells.stream()
        .flatMap(cell -> cell.javac().facts().stream())
        .toList()) {
      assertFalse(fact.serviceType().isBlank(), "canonical value must be non-blank");
      assertFalse("textual".equals(fact.owner()),
          "javac facts must not carry textual-baseline markers");
    }
  }

  @Test
  void reflectionCellsAbstainFromUnprovenTargets() throws IOException {
    JavacResolverAccuracyHarness.Report report =
        JavacResolverAccuracyHarness.run(temp.resolve("reflection-work"), JavacResolverFixtureCatalog.cells());
    JavacResolverAccuracyHarness.CellReport source = cell(report, "R1");
    assertTrue(source.javac().facts().stream()
        .anyMatch(fact -> "DEFINITE".equals(fact.certainty())
            && "demo.Present".equals(fact.serviceType())),
        "R1 must bind the source-present target DEFINITE");
    for (String id : List.of("R2", "R4")) {
      JavacResolverAccuracyHarness.CellReport runtimeOnly = cell(report, id);
      assertTrue(runtimeOnly.javac().facts().stream()
          .noneMatch(fact -> "DEFINITE".equals(fact.certainty())),
          id + " must abstain from DEFINITE on a runtime-only target");
    }
    JavacResolverAccuracyHarness.CellReport missing = cell(report, "R3");
    assertTrue(missing.javac().facts().stream()
        .noneMatch(fact -> "DEFINITE".equals(fact.certainty())),
        "R3 must not emit DEFINITE under a task error");
    assertTrue(missing.javac().facts().stream()
            .anyMatch(fact -> !fact.diagnostics().isEmpty())
        || missing.javac().abstentions().stream()
            .anyMatch(item -> !item.diagnostics().isEmpty()),
        "R3 must carry a diagnostic");
    JavacResolverAccuracyHarness.CellReport nonLiteral = cell(report, "R5");
    assertTrue(nonLiteral.javac().facts().isEmpty(), "R5 must not emit a fact");
    assertTrue(nonLiteral.javac().abstentions().stream()
        .anyMatch(item -> "NON_LITERAL_FORNAME".equals(item.reason())),
        "R5 must abstain visibly on the non-literal forName shape");
    JavacResolverAccuracyHarness.CellReport unattributed = cell(report, "R6");
    assertTrue(unattributed.javac().facts().isEmpty(), "R6 must not emit a fact");
    assertTrue(unattributed.javac().abstentions().stream()
        .anyMatch(item -> "UNRESOLVED_FORNAME".equals(item.reason())),
        "R6 must abstain visibly when forName attribution fails");
    JavacResolverAccuracyHarness.CellReport canonical = cell(report, "R7");
    assertTrue(canonical.javac().facts().stream()
        .noneMatch(fact -> "DEFINITE".equals(fact.certainty())),
        "R7 must not emit DEFINITE for a canonical-spelled nested target");
    assertTrue(canonical.javac().facts().stream()
        .anyMatch(fact -> "binary-name-mismatch".equals(fact.promotion())),
        "R7 must record the binary-name mismatch");
    JavacResolverAccuracyHarness.CellReport binary = cell(report, "R8");
    assertTrue(binary.javac().facts().stream()
        .anyMatch(fact -> "DEFINITE".equals(fact.certainty())
            && "demo.Outer$Inner".equals(fact.serviceType())
            && "source-bound".equals(fact.promotion())),
        "R8 must bind the binary-spelled nested target DEFINITE");
  }

  private static JavacResolverMetrics serviceLoaderBaselineTotals(
      JavacResolverAccuracyHarness.Report report) {
    return JavacResolverMetrics.sum(report.cells().stream()
        .filter(item -> SERVICE_LOADER_FAMILIES.contains(item.cell().family()))
        .map(JavacResolverAccuracyHarness.CellReport::baselineMetrics)
        .toList());
  }

  private static void runHarness(Path work, Path report) throws IOException {
    String classpath = System.getProperty(
        "surefire.test.class.path", System.getProperty("java.class.path"));
    Path java = Path.of(System.getProperty("java.home"), "bin", "java");
    List<String> command = new ArrayList<>();
    command.add(java.toString());
    command.add("-Xmx256m");
    command.add("-cp");
    command.add(classpath);
    command.add(JavacResolverHarnessMain.class.getName());
    command.add("--work");
    command.add(work.toString());
    command.add("--report");
    command.add(report.toString());
    Path outputFile = report.resolveSibling(report.getFileName() + ".log");
    Process process = new ProcessBuilder(command)
        .redirectErrorStream(true)
        .redirectOutput(outputFile.toFile())
        .start();
    int exit;
    try {
      if (!process.waitFor(5, TimeUnit.MINUTES)) {
        process.destroyForcibly();
        throw new IOException("javac harness exceeded its 5-minute deadline");
      }
      exit = process.exitValue();
    } catch (InterruptedException error) {
      process.destroyForcibly();
      Thread.currentThread().interrupt();
      throw new IOException("interrupted while running the harness", error);
    }
    String output = Files.exists(outputFile)
        ? Files.readString(outputFile, StandardCharsets.UTF_8) : "";
    assertEquals(0, exit, output);
  }

  private static long expectedCount(Set<String> cells, Set<String> blocked) {
    return cells.stream().filter(id -> !blocked.contains(id)).count();
  }

  private static Set<String> expectedCells(Set<String> cells, Set<String> blocked) {
    Set<String> result = new TreeSet<>(cells);
    result.removeAll(blocked);
    return result;
  }

  private static Set<String> cellsWith(
      JavacResolverAccuracyHarness.Report report, String metric, boolean baseline,
      Set<JavacResolverCell.Family> families) {
    Set<String> ids = new TreeSet<>();
    for (JavacResolverAccuracyHarness.CellReport cell : report.cells()) {
      if (!families.contains(cell.cell().family())) {
        continue;
      }
      JavacResolverMetrics metrics = baseline ? cell.baselineMetrics() : cell.javacMetrics();
      int value = switch (metric) {
        case "wrongDefinite" -> metrics.wrongDefinite();
        case "lost" -> metrics.lost();
        default -> throw new IllegalArgumentException(metric);
      };
      if (value > 0) {
        ids.add(cell.cell().id());
      }
    }
    return ids;
  }

  private static JavacResolverAccuracyHarness.CellReport cell(
      JavacResolverAccuracyHarness.Report report, String id) {
    return report.cells().stream()
        .filter(item -> item.cell().id().equals(id))
        .findFirst()
        .orElseThrow();
  }

  private static List<String> canonicalSites(JsonNode report) {
    List<String> sites = new ArrayList<>();
    for (JsonNode cell : report.get("cells")) {
      for (JsonNode fact : cell.get("javac").get("facts")) {
        sites.add(cell.get("id").asText() + "|fact|" + canonical(fact));
      }
      for (JsonNode abstention : cell.get("javac").get("abstentions")) {
        sites.add(cell.get("id").asText() + "|abstention|" + canonical(abstention));
      }
    }
    sites.sort(Comparator.naturalOrder());
    return sites;
  }

  private static String canonical(JsonNode node) {
    List<String> fields = new ArrayList<>();
    node.fieldNames().forEachRemaining(fields::add);
    fields.sort(Comparator.naturalOrder());
    StringBuilder value = new StringBuilder();
    for (String field : fields) {
      value.append(field).append('=').append(node.get(field)).append(';');
    }
    return value.toString();
  }

  /**
   * The compared view of the frozen record (issue #152): the JAVAC path for
   * every cell, plus the FROZEN textual baseline for the ServiceLoader
   * families only. The annotation/type-shape families' textual baseline was
   * the removed LIVE_TEXTUAL arm, so the frozen record's textual facts for
   * those cells have no fresh counterpart; the ServiceLoader families'
   * baseline still reads the frozen capture deterministically and stays
   * compared at fact level.
   */
  private static String evidenceView(JsonNode report, Set<String> excludedCells) {
    ObjectNode view = MAPPER.createObjectNode();
    view.put("schema", report.get("schema").asText());
    ArrayNode cells = view.putArray("cells");
    for (JsonNode cell : report.get("cells")) {
      if (excludedCells.contains(cell.get("id").asText())) {
        continue;
      }
      ObjectNode item = cells.addObject();
      item.put("id", cell.get("id").asText());
      item.put("family", cell.get("family").asText());
      item.put("release", cell.get("release").asInt());
      item.set("expected", cell.get("expected"));
      item.set("javacMetrics", cell.get("javac").get("metrics"));
      item.set("javacFacts", stableSites(cell.get("javac").get("facts"), true));
      item.set("javacAbstentions", stableSites(cell.get("javac").get("abstentions"), false));
      if (SERVICE_LOADER_FAMILIES.contains(familyOf(cell))) {
        item.set("baselineMetrics", cell.get("baseline").get("metrics"));
        item.set("baselineFacts", stableSites(cell.get("baseline").get("facts"), true));
        item.set("baselineAbstentions",
            stableSites(cell.get("baseline").get("abstentions"), false));
      }
    }
    view.set("baselineTotals",
        sumMetrics(report, "baseline", excludedCells, SERVICE_LOADER_FAMILIES));
    view.set("javacTotals", sumMetrics(report, "javac", excludedCells, null));
    return view.toString();
  }

  private static JavacResolverCell.Family familyOf(JsonNode cell) {
    return JavacResolverCell.Family.valueOf(cell.get("family").asText());
  }

  private static ObjectNode sumMetrics(
      JsonNode report, String path, Set<String> excludedCells,
      Set<JavacResolverCell.Family> families) {
    ObjectNode totals = MAPPER.createObjectNode();
    java.util.Map<String, Integer> values = new java.util.LinkedHashMap<>();
    for (JsonNode cell : report.get("cells")) {
      if (excludedCells.contains(cell.get("id").asText())) {
        continue;
      }
      if (families != null && !families.contains(familyOf(cell))) {
        continue;
      }
      JsonNode metrics = cell.get(path).get("metrics");
      metrics.fieldNames().forEachRemaining(name ->
          values.merge(name, metrics.get(name).asInt(), Integer::sum));
    }
    values.forEach(totals::put);
    return totals;
  }

  private static ArrayNode stableSites(JsonNode sites, boolean fact) {
    List<JsonNode> sorted = new ArrayList<>();
    sites.forEach(sorted::add);
    sorted.sort(java.util.Comparator.comparingInt(item -> item.get("offset").asInt()));
    ArrayNode result = MAPPER.createArrayNode();
    for (JsonNode site : sorted) {
      ObjectNode item = result.addObject();
      item.put("path", site.get("path").asText());
      item.put("line", site.get("line").asInt());
      item.put("column", site.get("column").asInt());
      item.put("offset", site.get("offset").asInt());
      if (fact) {
        item.put("topLevel", site.get("topLevel").asText());
        item.put("serviceType", site.get("serviceType").asText());
        item.put("owner", site.get("owner").asText());
        item.put("member", site.get("member").asText());
        item.put("accessibility", site.get("accessibility").asText());
        item.put("certainty", site.get("certainty").asText());
        item.put("promotion", site.get("promotion").asText());
        item.put("annotationName", site.get("annotationName").asText());
        item.put("annotationValue", site.get("annotationValue").asText());
      } else {
        item.put("reason", site.get("reason").asText());
      }
      List<String> diagnostics = new ArrayList<>();
      site.get("diagnostics").forEach(diagnostic -> diagnostics.add(
          diagnostic.get("code").asText()
              + "|" + diagnostic.get("path").asText()
              + "|" + diagnostic.get("line").asLong()
              + "|" + diagnostic.get("column").asLong()));
      diagnostics.sort(java.util.Comparator.naturalOrder());
      ArrayNode diagnosticNodes = item.putArray("diagnostics");
      diagnostics.forEach(diagnosticNodes::add);
    }
    return result;
  }

  private static void assertNoAbsolutePaths(JsonNode node) {
    if (node.isTextual()) {
      assertFalse(node.asText().startsWith("/"), "absolute path in report: " + node.asText());
    } else if (node.isObject()) {
      node.fieldNames().forEachRemaining(name -> assertNoAbsolutePaths(node.get(name)));
    } else if (node.isArray()) {
      node.forEach(JavacResolverAccuracyTest::assertNoAbsolutePaths);
    }
  }
}
