package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.projectlightpath.analysis.java.JavacSourceSymbolIndex.AnnotationInfo;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.MethodInfo;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.SourceFile;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * Issue #300 (243-A, fresh build): the parser/annotation-name layer —
 * WHITESPACE-QUALIFIED annotation names are legal Java (JLS 3.5 token
 * separation; JLS 6.5.2 qualified names join across whitespace) and must
 * parse, correlate, and decline-match exactly like the compact spelling
 * across the occurrence matcher, the parameter strippers, and every
 * composed pattern consuming the shared qualified-name fragment. The
 * cells are derived from the PLAN-300 §5 equivalence matrix (R1-R18);
 * each assertion message states the current contract cell it pins.
 */
final class WsQualifiedAnnotationNameTest {

  private static final AtomicInteger SYNTHETIC = new AtomicInteger();

  @org.junit.jupiter.api.io.TempDir Path temp;

  private static SourceFile syntheticSource(String source) {
    String structural = JavaSourceText.stripComments(source);
    return new SourceFile(
        Path.of("ws-qualified-" + Math.abs(source.hashCode())
            + "-" + SYNTHETIC.incrementAndGet() + ".java"),
        "synthetic.java",
        source,
        structural,
        "demo",
        "demo.Synthetic",
        "Synthetic",
        0,
        false,
        false);
  }

  private static String masked(String source) {
    return SourceMetadataScanner.maskAnnotationArguments(
        SourceMetadataScanner.stripComments(source));
  }

  // ------------------------------------------------------------------
  // S1 — the occurrence matcher (TextLayer09.annotationOccurrences)
  // ------------------------------------------------------------------

  /** R1 unit half: a ws-qualified name matches and normalizes like compact. */
  @Test
  void wsQualifiedOccurrenceMatchesAndNormalizes() {
    List<SourceMetadataScannerState.AnnotationOccurrence> spaced =
        SourceMetadataScannerTextLayer09.annotationOccurrences(
            "@jakarta . enterprise . context . ApplicationScoped\nclass C {}",
            "ApplicationScoped");
    assertEquals(1, spaced.size(),
        "the ws-qualified @ApplicationScoped spelling is one occurrence");
    assertEquals("@jakarta.enterprise.context.ApplicationScoped",
        spaced.get(0).source(),
        "the occurrence spelling carries the DOT-NORMALIZED name "
            + "(R1: parse like the compact spelling)");
    List<SourceMetadataScannerState.AnnotationOccurrence> compact =
        SourceMetadataScannerTextLayer09.annotationOccurrences(
            "@jakarta.enterprise.context.ApplicationScoped\nclass C {}",
            "ApplicationScoped");
    assertEquals(compact.get(0).source(), spaced.get(0).source(),
        "spaced and compact spellings are byte-identical after parsing");
    assertEquals("", spaced.get(0).arguments(),
        "the name-only form records no parentheses");
  }

  /** R2: qualified continuations and `$` never inner-match. */
  @Test
  void qualifiedContinuationNeverInnerMatches() {
    assertEquals(List.of(), SourceMetadataScannerTextLayer09.annotationOccurrences(
            "@demo.Vetoed.Other\nclass C {}", "Vetoed"),
        "a tight `.`-continuation is a qualified name, not Vetoed");
    assertEquals(List.of(), SourceMetadataScannerTextLayer09.annotationOccurrences(
            "@ jakarta . x . Vetoed . More\nclass C {}", "Vetoed"),
        "a spaced ` . `-continuation is a qualified name, not Vetoed");
    assertEquals(List.of(), SourceMetadataScannerTextLayer09.annotationOccurrences(
            "@Vetoed$Other\nclass C {}", "Vetoed"),
        "`$` is an identifier part: Vetoed$Other is a different annotation");
    assertEquals(List.of(), SourceMetadataScannerTextLayer09.annotationOccurrences(
            "@Vetoed. other\nclass C {}", "Vetoed"),
        "a trailing tight dot continues the qualified name (R17)");
  }

  /** R17: trailing-dot shapes decline, never mint a garbled occurrence. */
  @Test
  void trailingDotShapesDecline() {
    assertEquals(List.of(), SourceMetadataScannerTextLayer09.annotationOccurrences(
            "@Named .\nclass C {}", "Named"),
        "a name ending in a dangling dot is not a Named occurrence");
    assertEquals(List.of(), SourceMetadataScannerTextLayer09.annotationOccurrences(
            "@Named . More\nclass C {}", "Named"),
        "a spaced continuation after the name never inner-matches");
  }

  /** R3: the argument cursor skips whitespace after `@` and before `(`. */
  @Test
  void argumentCursorSkipsWhitespaceAfterName() {
    List<SourceMetadataScannerState.AnnotationOccurrence> spacedAt =
        SourceMetadataScannerTextLayer09.annotationOccurrences(
            "@ RequestMapping(path = \"/x\")\nvoid m() {}", "RequestMapping");
    assertEquals(1, spacedAt.size(),
        "whitespace between `@` and the name is token separation, not a "
            + "different annotation");
    assertEquals("path = \"/x\"", spacedAt.get(0).arguments());
    List<SourceMetadataScannerState.AnnotationOccurrence> spacedParen =
        SourceMetadataScannerTextLayer09.annotationOccurrences(
            "@RequestMapping (path = \"/x\")\nvoid m() {}", "RequestMapping");
    assertEquals("path = \"/x\"", spacedParen.get(0).arguments(),
        "whitespace before the argument list still extracts arguments");
  }

  /** R18 (contract item 3, comments as identifier-ignorables). */
  @Test
  void commentCursorAfterNameStillExtracts() {
    List<SourceMetadataScannerState.AnnotationOccurrence> commented =
        SourceMetadataScannerTextLayer09.annotationOccurrences(
            "@RequestMapping /* note */ (path = \"/x\")\nvoid m() {}", "RequestMapping");
    assertEquals("path = \"/x\"", commented.get(0).arguments(),
        "a line comment is an identifier-ignorable: the cursor reaches `(` "
            + "(the block is comment-stripped offset-preserving before the "
            + "match, so this pins the cursor chain end to end)");
  }

  /** R14 compact twin: simple compact behavior is unchanged. */
  @Test
  void compactOccurrenceControlTwinUnchanged() {
    assertEquals(1, SourceMetadataScannerTextLayer09.annotationOccurrences(
            "@Vetoed\nclass C {}", "Vetoed").size());
    assertEquals(1, SourceMetadataScannerTextLayer09.annotationOccurrences(
            "@demo.Vetoed\nclass C {}", "Vetoed").size());
    assertEquals(1, SourceMetadataScannerTextLayer09.annotationOccurrences(
            "@jakarta.enterprise.inject.Named(\"a\")\nclass C {}", "Named").size());
    assertTrue(SourceMetadataScannerTextLayer12.hasAnnotation(
        "@Inject @Named(\"x\")", "Inject"));
    assertTrue(SourceMetadataScannerTextLayer12.hasAnnotation(
        "@Carrier(@Inject)", "Inject"),
        "hasAnnotation is the RAW occurrence check — the masked "
            + "VALUE-occurrence declines live in AnnotationMarkerPolicyTest "
            + "(cdiBean/hasInjectionAnnotation) and stay unchanged");
  }

  /** R15: malformed segments mint no fact. */
  @Test
  void malformedSegmentsMintNoFact() {
    assertEquals(List.of(), SourceMetadataScannerTextLayer09.annotationOccurrences(
            "@a..b\nclass C {}", "b"),
        "an empty qualified-name segment is not legal Java and never "
            + "inner-matches b");
    assertEquals(List.of(), SourceMetadataScannerTextLayer09.annotationOccurrences(
            "@a.1b\nclass C {}", "b"),
        "a digit-lead segment is not legal Java and never inner-matches b");
    assertEquals(List.of(), SourceMetadataScannerTextLayer19.qualifierNames(
            null, "@a..b"), "a garbled capture mints no qualifier family");
    assertEquals(List.of(), SourceMetadataScannerTextLayer19.qualifierNames(
            null, "@a.1b"), "a digit-lead capture mints no qualifier family");
  }

  // ------------------------------------------------------------------
  // S2/S3/S4 — the parameter/return strippers
  // ------------------------------------------------------------------

  /** R4: parameterType strips ws-qualified and `$`-suffixed annotations. */
  @Test
  void parameterTypeStripsWsQualifiedAndDollar() {
    assertEquals("String",
        SourceMetadataScannerTextLayer02.parameterType("@demo . Named String x"),
        "a ws-qualified annotation is stripped whole, leaving the type");
    // GREEN-run correction: the strips keep the pre-#300 ASCII identifier
    // classes — the suite pins `$`-truncated strip semantics as
    // load-bearing (JavacResolverAccuracyTest:202 `String@$Ann[]`
    // retention; the javac path is authoritative for `$`-shapes). The
    // `$`-boundary contract item is carried by the OCCURRENCE matcher
    // (full-name matching declines `@Vetoed$Other` as Vetoed); the
    // strips' truncation is the documented PLAN-300 §8 residual.
    assertEquals("$OtherString",
        SourceMetadataScannerTextLayer02.parameterType("@Vetoed$Other String x"),
        "a `$`-suffixed annotation keeps its pre-#300 truncated strip "
            + "(parity; never a fabricated `String`)");
    assertEquals("String",
        SourceMetadataScannerTextLayer02.parameterType("@demo.Named String x"),
        "the compact twin is unchanged");
  }

  /** R4 (S3): parameters() strips a ws-qualified annotation on a parameter. */
  @Test
  void parametersStripWsQualifiedAnnotation() {
    SourceFile file = syntheticSource("class C { void m() {} }");
    List<SourceMetadataScannerState.Parameter> spaced =
        SourceMetadataScannerTextLayer19.parameters(
            file, "@jakarta . inject . Named String service");
    assertEquals(1, spaced.size(),
        "the ws-qualified annotation is stripped, leaving one parameter");
    assertEquals("String", spaced.get(0).type());
    assertEquals("service", spaced.get(0).name());
  }

  /** R5 (control): return-type extraction parity between spellings. */
  @Test
  void returnTypeStripParity() {
    assertEquals(
        SourceMetadataScannerTextLayer12.returnType(
            "@demo.Named public demo.Bean make()"),
        SourceMetadataScannerTextLayer12.returnType(
            "@demo . Named public demo.Bean make()"),
        "spaced and compact spellings extract the same return type (R14 twin)");
  }

  // ------------------------------------------------------------------
  // S5b/S6 — the throws arms (METHOD + constructor extraction)
  // ------------------------------------------------------------------

  /** R6: METHOD's throws arm accepts every whitespace spelling. */
  @Test
  void methodThrowsNewlineStillExtracts() {
    String source = "class C {\n"
        + "  void a() throws\nException { }\n"
        + "  void b() throws\tException { }\n"
        + "  void c() throws\r\nException { }\n"
        + "  void d() throws Exception { }\n"
        + "}\n";
    SourceFile file = syntheticSource(source);
    List<MethodInfo> methods =
        SourceMetadataScannerTextLayer13.extractMethods(file, masked(source));
    assertEquals(
        List.of("a", "b", "c", "d"),
        methods.stream().map(MethodInfo::name).sorted().toList(),
        "every whitespace spelling after `throws` extracts the method");
  }

  /** R7 textual half: constructor extraction accepts every ws spelling. */
  @Test
  void constructorThrowsWhitespaceMatrixExtracts() {
    String source = "class C {\n"
        + "  C() throws\nException { }\n"
        + "  C(int a) throws\tException { }\n"
        + "  C(int a, int b) throws\r\nException { }\n"
        + "  C(String s) throws   Exception { }\n"
        + "}\n";
    SourceFile file = syntheticSource(source);
    List<MethodInfo> constructors =
        SourceMetadataScannerTextLayer11.extractConstructors(file, masked(source));
    assertEquals(4, constructors.size(),
        "every whitespace spelling after `throws` extracts the constructor");
  }

  /** R6b (S8): initializer fields see ws-qualified annotations. */
  @Test
  void initializerFieldWsQualifiedAnnotationFound() {
    String source = "class C {\n  @demo . Named private String f = \"x\";\n}\n";
    SourceFile file = syntheticSource(source);
    List<SourceMetadataScannerFileExtracts.InitializerField> fields =
        SourceMetadataScannerTextLayer15.extractInitializerFields(
            file, masked(source));
    assertEquals(1, fields.size(),
        "a field with a ws-qualified annotation is discoverable for "
            + "initializer attribution");
    assertTrue(fields.get(0).declaration().contains("private String f"),
        "the declaration text carries the stripped member shape");
  }

  // ------------------------------------------------------------------
  // S10 — the import extractors
  // ------------------------------------------------------------------

  /** R9: ws-qualified imports resolve like compact ones. */
  @Test
  void wsQualifiedImportResolves() {
    assertTrue(
        SourceMetadataScannerTextLayer05.importsCdiProducer(
            syntheticSource(
                "import jakarta . enterprise . inject . Produces;\nclass C {}\n")),
        "a ws-qualified CDI producer import is visible to canonical import "
            + "resolution");
    assertTrue(
        SourceMetadataScannerTextLayer06.extractImportedNames(
                "import jakarta . enterprise . inject . Produces;")
            .contains("jakarta.enterprise.inject.Produces"),
        "the explicit-import extractor normalizes ws-qualified names");
    assertTrue(
        SourceMetadataScannerTextLayer06.extractOnDemandImportPackages(
                "import java . util . *;")
            .contains("java.util"),
        "the on-demand extractor normalizes ws-qualified packages");
  }

  // ------------------------------------------------------------------
  // S11/S12 — the qualifier capture, the three-tier rule, mirror identity
  // ------------------------------------------------------------------

  /** R10 tier 2: a canonical ws-qualified capture behaves like its simple form. */
  @Test
  void qualifierNamesWsQualifiedCanonicalBehavesAsSimple() {
    assertEquals(
        List.of("Named:a"),
        SourceMetadataScannerTextLayer19.qualifierNames(
            null, "@jakarta . inject . Named(\"a\")"),
        "tier 2: the canonical qualified spelling mints the same family as "
            + "the simple form");
    assertEquals(
        SourceMetadataScannerTextLayer19.qualifierNames(
            null, "@jakarta.inject.Named(\"a\")"),
        SourceMetadataScannerTextLayer19.qualifierNames(
            null, "@jakarta . inject . Named(\"a\")"),
        "spaced and compact spellings are byte-identical (R14 twin)");
    assertEquals(
        List.of(),
        SourceMetadataScannerTextLayer19.qualifierNames(
            null, "@jakarta . enterprise . context . ApplicationScoped"),
        "tier 1: a qualified NON_QUALIFIER suffix stays a non-qualifier");
    assertEquals(
        SourceMetadataScannerTextLayer19.qualifierNames(
            null, "@jakarta.enterprise.context.ApplicationScoped"),
        SourceMetadataScannerTextLayer19.qualifierNames(
            null, "@jakarta . enterprise . context . ApplicationScoped"),
        "tier 1 parity between spellings");
  }

  /** R10 tier 3: a foreign qualified capture mints its full name, never the suffix. */
  @Test
  void qualifierNamesForeignQualifiedMintsFullNameNotSuffix() {
    assertEquals(
        List.of("missing.Named"),
        SourceMetadataScannerTextLayer19.qualifierNames(
            null, "@missing . Named(\"a\")"),
        "tier 3: a foreign qualified occurrence mints its FULL normalized "
            + "name — the simple-suffix `Named:a` fabrication is forbidden "
            + "(contract item 7)");
    assertEquals(
        List.of("missing.Named"),
        SourceMetadataScannerTextLayer19.qualifierNames(
            null, "@missing.Named(\"a\")"),
        "the compact twin takes the same rule (declared delta (ii))");
    assertEquals(
        List.of("com.acme.Qual"),
        SourceMetadataScannerTextLayer19.qualifierNames(null, "@com.acme.Qual"),
        "a user-defined qualified qualifier keeps its family, spelled fully");
    assertEquals(
        List.of(),
        SourceMetadataScannerTextLayer19.qualifierNames(null, "@Named ."),
        "a dangling trailing dot mints nothing (R17)");
    assertEquals(
        List.of("Vetoed.More"),
        SourceMetadataScannerTextLayer19.qualifierNames(null, "@Vetoed . More"),
        "a qualified continuation captures the FULL name, never the "
            + "inner-matched Vetoed");
  }

  /** R14 control: simple captures keep today's semantics byte-identically. */
  @Test
  void qualifierNamesSimpleCapturesUnchanged() {
    assertEquals(List.of("Named:a"),
        SourceMetadataScannerTextLayer19.qualifierNames(null, "@Named(\"a\")"));
    assertEquals(List.of("Named:"),
        SourceMetadataScannerTextLayer19.qualifierNames(null, "@Named$k"),
        "a `$`-truncated capture keeps today's semantics byte-identically "
            + "(declared delta (iii) cancelled)");
    assertEquals(List.of(),
        SourceMetadataScannerTextLayer19.qualifierNames(
            null, "@ApplicationScoped"),
        "the NON_QUALIFIER check on simple names is unchanged");
    assertEquals(List.of("Vetoed"),
        SourceMetadataScannerTextLayer19.qualifierNames(null, "@Vetoed"),
        "the unknown-annotation simple-name mint is unchanged");
  }

  /** R10 mirror arm: qualified captures pair with mirrors by canonical name only. */
  @Test
  void mirrorMatchesQualifiedCaptureByCanonicalNameOnly() {
    AnnotationInfo namedMirror =
        new AnnotationInfo("jakarta.inject.Named", Map.of("value", "\"a\""));

    Optional<List<String>> canonicalSpaced = JavacFrameworkQualifierFamilies.qualifiers(
        null, "@jakarta . inject . Named(\"a\")", List.of(namedMirror), false);
    assertTrue(canonicalSpaced.isPresent(),
        "the canonical qualified capture consumes its mirror");
    assertTrue(canonicalSpaced.get().contains("Named:a"),
        "the mirror's table families are minted");

    Optional<List<String>> foreignSpaced = JavacFrameworkQualifierFamilies.qualifiers(
        null, "@missing . Named(\"a\")", List.of(namedMirror), false);
    assertFalse(foreignSpaced.isPresent(),
        "a foreign qualified capture never consumes a same-simple-named "
            + "mirror: the unconsumed mirror declines the whole site "
            + "(contract item 7, abstention)");

    Optional<List<String>> foreignTextual = JavacFrameworkQualifierFamilies.qualifiers(
        null, "@missing . Named(\"a\")", List.of(), false);
    assertTrue(foreignTextual.isPresent());
    assertEquals(List.of("missing.Named"), foreignTextual.get(),
        "without a mirror the foreign qualified capture mints only its "
            + "full normalized name");

    Optional<List<String>> compactControl = JavacFrameworkQualifierFamilies.qualifiers(
        null, "@jakarta.inject.Named(\"a\")", List.of(namedMirror), false);
    assertTrue(compactControl.isPresent() && compactControl.get().contains("Named:a"),
        "the compact canonical twin is unchanged");
  }

  // ------------------------------------------------------------------
  // S13 — the repository bare-spelling arm
  // ------------------------------------------------------------------

  /** R11: the bare-spelling gate admits the spaced bare form like the compact one. */
  @Test
  void repositoryBareSpellingAdmitsSpacedBare() {
    assertTrue(
        SourceMetadataScannerRepositoryLayer.bareQuerySpelling("@Query"),
        "the compact bare spelling is a bare spelling");
    assertTrue(
        SourceMetadataScannerRepositoryLayer.bareQuerySpelling("@ Query"),
        "whitespace after `@` is token separation: the spaced bare spelling "
            + "is a bare spelling too");
    assertFalse(
        SourceMetadataScannerRepositoryLayer.bareQuerySpelling("@demo.Query"),
        "a qualified spelling is not bare");
    assertTrue(
        SourceMetadataScannerRepositoryLayer.bareQuerySpelling("@ Query(\"q\")"),
        "an argument-bearing bare spelling is still a bare spelling "
            + "(today's compact twin: @Query(\"q\") matches)");
  }

  // ------------------------------------------------------------------
  // S14 — the type-parameter clause strip
  // ------------------------------------------------------------------

  /** R12: a ws-qualified type-use annotation is stripped from the clause. */
  @Test
  void typeParameterClauseStripsQualifiedTypeUse() {
    assertEquals(
        java.util.Set.of("T"),
        JavacTypeParameterClause.clauseNames("@demo . Foo T"),
        "a ws-qualified type-use annotation is stripped whole, leaving the "
            + "type-variable name");
    assertEquals(
        JavacTypeParameterClause.clauseNames("@demo.Foo T"),
        JavacTypeParameterClause.clauseNames("@demo . Foo T"),
        "spaced and compact spellings parse identically (R14 twin)");
  }

  // ------------------------------------------------------------------
  // S16 — CLASS_LITERAL
  // ------------------------------------------------------------------

  /** R16: the class-literal capture tolerates ws-qualified names. */
  @Test
  void classLiteralSpacedQualifiedMatches() {
    java.util.regex.Matcher spaced =
        SourceMetadataScannerState.CLASS_LITERAL.matcher("jakarta . x . Foo . class");
    assertTrue(spaced.find(),
        "a ws-qualified class literal is visible to the capture");
    assertEquals("jakarta.x.Foo", spaced.group(1).replaceAll("\\s+", ""),
        "the captured name normalizes to the compact spelling");
    java.util.regex.Matcher compact =
        SourceMetadataScannerState.CLASS_LITERAL.matcher("jakarta.x.Foo.class");
    assertTrue(compact.find());
    assertEquals("jakarta.x.Foo", compact.group(1),
        "the compact twin is unchanged");
  }

  // ------------------------------------------------------------------
  // R13 — stack safety and the bound edges
  // ------------------------------------------------------------------

  /** R13: adversarial joins complete the scan with no fact and no SOE. */
  @Test
  @Timeout(30)
  void stackSafetyBoundedJoinsComplete() {
    // ~4000 ws-joins: the bound stops mid-name, the post-match rule
    // declines the truncated occurrence, analyze() never overflows.
    StringBuilder hostile = new StringBuilder("@a");
    for (int index = 0; index < 4000; index++) {
      hostile.append(" . b");
    }
    assertEquals(List.of(), SourceMetadataScannerTextLayer09.annotationOccurrences(
            hostile.toString(), "b"),
        "an above-bound ws-qualified name mints NO fact (no truncated "
            + "fabrication)");
    assertEquals(List.of(), SourceMetadataScannerTextLayer19.qualifierNames(
            null, hostile.toString()),
        "the capture path declines the same shape");

    // Tight-dot no-target hang probe (the round-2 receipt class).
    StringBuilder tightDots = new StringBuilder("@");
    for (int index = 0; index < 2000; index++) {
      tightDots.append("a.");
    }
    assertEquals(List.of(), SourceMetadataScannerTextLayer09.annotationOccurrences(
            tightDots + "zz", "Named"),
        "a tight-dot no-target input completes without hanging");

    // Tight 100-segment control: parses (the bound counts ws-joins only).
    StringBuilder tight = new StringBuilder("@q");
    for (int index = 0; index < 98; index++) {
      tight.append(".s");
    }
    tight.append(".Named");
    assertEquals(1, SourceMetadataScannerTextLayer09.annotationOccurrences(
            tight.toString(), "Named").size(),
        "a tight 100-segment name parses: the bound never counts tight dots");

    // The exact bound edges: 64 ws-joins parse, 65 decline.
    StringBuilder edge64 = new StringBuilder("@a");
    for (int index = 0; index < 63; index++) {
      edge64.append(" . s");
    }
    edge64.append(" . Named");
    assertEquals(1, SourceMetadataScannerTextLayer09.annotationOccurrences(
            edge64.toString(), "Named").size(),
        "64 ws-joins are inside the bound");
    StringBuilder edge65 = new StringBuilder("@a");
    for (int index = 0; index < 64; index++) {
      edge65.append(" . s");
    }
    edge65.append(" . Named");
    assertEquals(List.of(), SourceMetadataScannerTextLayer09.annotationOccurrences(
            edge65.toString(), "Named"),
        "65 ws-joins stop mid-name: the truncated shape declines");
  }

  // ------------------------------------------------------------------
  // E2E — full-scanner cells (the analyze-path equivalents of the unit
  // cells; the scanner is where every widened regex is reachable)
  // ------------------------------------------------------------------

  /** R1 e2e: a ws-qualified carrier correlates end-to-end like compact. */
  @Test
  void wsQualifiedCarrierCorrelatesEndToEnd() throws IOException {
    AnalysisContext context = quarkusContext("ws-qualified-e2e", Map.of(
        "jakarta/inject/Inject.java",
        "package jakarta.inject; public @interface Inject {}",
        "jakarta/enterprise/context/ApplicationScoped.java",
        "package jakarta.enterprise.context;"
            + " public @interface ApplicationScoped {}",
        "demo/WsCarrier.java", """
            package demo;
            @jakarta . enterprise . context . ApplicationScoped
            public class WsCarrier {
              @jakarta . inject . Inject private String field;
            }
            """));
    SourceMetadataScanner scanner = new SourceMetadataScanner(context);
    assertTrue(scanner.beanCandidates(AnalysisContext.Framework.QUARKUS).stream()
            .anyMatch(bean -> bean.candidateId().equals("demo.WsCarrier")),
        "the ws-qualified @ApplicationScoped spelling admits the bean "
            + "candidate exactly like the compact spelling");
    assertTrue(scanner.injectionPoints(AnalysisContext.Framework.QUARKUS).stream()
            .anyMatch(point -> point.member().equals("field")),
        "the ws-qualified @Inject member is discoverable");
  }

  /**
   * R13 e2e: the adversarial ws-join shape must complete the WHOLE scan —
   * a StackOverflowError or hang out of the scanner is the contract's RED
   * (issue #300 stack-safety item) — and mint no fact for the hostile
   * class, while a legal neighbor still correlates.
   */
  @Test
  @Timeout(60)
  void adversarialJoinsCompleteTheWholeScan() throws IOException {
    StringBuilder hostile = new StringBuilder("@a");
    for (int index = 0; index < 4000; index++) {
      hostile.append(" . b");
    }
    AnalysisContext context = quarkusContext("ws-qualified-hostile", Map.of(
        "jakarta/inject/Inject.java",
        "package jakarta.inject; public @interface Inject {}",
        "jakarta/enterprise/context/ApplicationScoped.java",
        "package jakarta.enterprise.context;"
            + " public @interface ApplicationScoped {}",
        "demo/Hostile.java", """
            package demo;
            """ + hostile + """
            public class Hostile {
              @jakarta.inject.Inject private String field;
            }
            """,
        "demo/Neighbor.java", """
            package demo;
            @jakarta.enterprise.context.ApplicationScoped
            public class Neighbor {}
            """));
    SourceMetadataScanner scanner = new SourceMetadataScanner(context);
    assertTrue(scanner.beanCandidates(AnalysisContext.Framework.QUARKUS).stream()
            .noneMatch(bean -> bean.candidateId().equals("demo.Hostile")),
        "the above-bound ws-qualified shape mints no fact");
    assertTrue(scanner.beanCandidates(AnalysisContext.Framework.QUARKUS).stream()
            .anyMatch(bean -> bean.candidateId().equals("demo.Neighbor")),
        "the legal neighbor still correlates");
  }

  private AnalysisContext quarkusContext(String id, Map<String, String> files)
      throws IOException {
    Path root = temp.resolve(id);
    Path sourceRoot = root.resolve("src/main/java");
    for (Map.Entry<String, String> entry : files.entrySet()) {
      Path file = sourceRoot.resolve(entry.getKey());
      Files.createDirectories(file.getParent());
      Files.writeString(file, entry.getValue());
    }
    return AnalysisContext.builder()
        .id(id)
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("ws-qualified-annotation-name-test")
        .javaRelease(17)
        .repositoryRoot(root)
        .applicationClasses(root.resolve("classes"))
        .selectedProfile("test")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot, AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .build();
  }
}
