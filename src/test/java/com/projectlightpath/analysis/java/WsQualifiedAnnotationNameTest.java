package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.projectlightpath.analysis.java.JavacSourceSymbolIndex.AnnotationInfo;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.MethodInfo;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.SourceFile;
import java.io.IOException;
import org.junit.jupiter.api.Assumptions;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;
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
        Path.of("ws-qualified-" + Long.toString(source.hashCode() & 0xFFFFFFFFL)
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

  /**
   * The tier-2 qualified-canonical capture: a same-CU TOP-LEVEL type
   * named {@code jakarta} binds the qualified
   * {@code @jakarta.enterprise.inject.Vetoed} through itself (JLS
   * 6.5.2/6.5.5.1) — javac binds the LOOKALIKE member annotation,
   * never the canonical one, so the capture must
   * take tier 3's identity-preserving FULL-NAME family, never the
   * simple-key {@code Vetoed} family. The control block with no
   * namesake keeps the simple-key family (the canonical path).
   */
  @Test
  void qualifiedCanonicalRootShadowsTheTierTwoQualifierCapture() {
    SourceFile shadowed = syntheticSource("""
        package demo;
        class jakarta {
          static class enterprise {
            static class inject {
              public @interface Vetoed { }
            }
          }
        }
        class Synthetic { void m() {} }
        """);
    List<String> shadowedFamilies = SourceMetadataScannerTextLayer18
        .qualifierNames(shadowed, "@jakarta.enterprise.inject.Vetoed void m();");
    assertEquals(List.of("jakarta.enterprise.inject.Vetoed"), shadowedFamilies,
        "the same-CU jakarta namesake binds the qualified root through "
            + "itself — tier 3's full-name identity family, never the "
            + "simple-key Vetoed family; families: " + shadowedFamilies);
    SourceFile control = syntheticSource("""
        package demo;
        class Synthetic { void m() {} }
        """);
    List<String> controlFamilies = SourceMetadataScannerTextLayer18
        .qualifierNames(control, "@jakarta.enterprise.inject.Vetoed void m();");
    assertEquals(List.of("Vetoed"), controlFamilies,
        "the canonical path keeps the simple-key family; families: "
            + controlFamilies);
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

  /** R5 (control): the return-type strip pins the SHARED FRAGMENT directly. */
  @Test
  void returnTypeStripParity() {
    // CodeRabbit PR-#325 round-3: the old last-token parity assertion was
    // insensitive (returnType's last token is "make()" with or without the
    // residue) — the discriminating pin is the strip itself: the shared
    // fragment must consume the spaced spelling whole, leaving exactly the
    // compact twin's stripped text.
    String declaration = "@demo . Named public String make()";
    String compact = "@demo.Named public String make()";
    assertEquals(
        declaration.replaceAll(SourceMetadataScannerState.STRIP_ANNOTATION_NAME, ""),
        compact.replaceAll(SourceMetadataScannerState.STRIP_ANNOTATION_NAME, ""),
        "the spaced and compact spellings strip to identical text (a "
            + "compact-only regression leaves ` . Named ` residue and "
            + "fails this)");
    assertEquals(
        " public String make()",
        declaration.replaceAll(SourceMetadataScannerState.STRIP_ANNOTATION_NAME, ""),
        "the strip consumes the spaced annotation whole");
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
  // TL05's ONE CDI parse is facts-first — the Authority's ImportFacts
  // replace the tolerant textual capture (the textual arms stay the
  // degradation lane; both TL05 and TL06 read the same facts).
  // ------------------------------------------------------------------

  /**
   * The folded-spelling admit: JLS 3.3 folds the
   * escape before lexing, so the import IS the canonical producer
   * import — the strict textual capture cannot span the backslash;
   * the facts lane admits.
   */
  @Test
  void foldedCanonicalCdiProducerImportAdmits() {
    assertTrue(
        SourceMetadataScannerTextLayer05.importsCdiProducer(
            syntheticSource("""
                import jakarta.enterprise.inject.Prod\\u0075ces;
                class C {}
                """)),
        "the folded canonical Produces import admits (a compiling file's"
            + " binding is the canonical one)");
  }

  /**
   * A single-static {@code .Produces} import always
   * refuses the canonical admit: a MEMBER-type Produces captures the
   * bare {@code @Produces} (JLS 6.4.1 — the binding goes to the
   * foreign annotation), and a TOP-LEVEL annotation spelling is an
   * impossible program — no binding exists to admit.
   */
  @Test
  void staticProducesImportsAlwaysRefuseTheCanonicalAdmit() {
    assertFalse(
        SourceMetadataScannerTextLayer05.importsCdiProducer(
            syntheticSource("""
                import static com.example.Produces;
                import jakarta.enterprise.inject.*;
                class C { @Produces Object p; }
                """)),
        "the static foreign Produces captures the bare @Produces"
            + " — the admit is refused");
    assertFalse(
        SourceMetadataScannerTextLayer05.importsCdiProducer(
            syntheticSource("""
                import static jakarta.enterprise.inject.Produces;
                import jakarta.enterprise.inject.*;
                class C { @Produces Object p; }
                """)),
        "the top-level static spelling is an impossible program"
            + " — no binding exists, the admit is refused");
  }

  /**
   * The sentinel refusal pin: a javac-rejected
   * static line types the whole compilation unit — the producer admit
   * must refuse (the facts lane closes the textual arm's static-line
   * blindness, decline-direction).
   */
  @Test
  void malformedStaticSentinelRefusesTheProducerAdmit() {
    assertFalse(
        SourceMetadataScannerTextLayer05.importsCdiProducer(
            syntheticSource("""
                import static.other.*;
                import jakarta.enterprise.inject.*;
                class C {}
                """)),
        "a non-compiling file's producer bindings are unprovable");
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
        "a ws-qualified class literal is visible to the maximal match");
    assertEquals("jakarta.x.Foo",
        SourceMetadataScannerState.classLiteralName(spaced.group()),
        "the post-check names the literal's type, dot-normalized");
    java.util.regex.Matcher compact =
        SourceMetadataScannerState.CLASS_LITERAL.matcher("jakarta.x.Foo.class");
    assertTrue(compact.find());
    assertEquals("jakarta.x.Foo",
        SourceMetadataScannerState.classLiteralName(compact.group()),
        "the compact twin is unchanged");
    assertTrue(spaced.find() == false || spaced.group().isEmpty());
    assertNull(SourceMetadataScannerState.classLiteralName("Foo"),
        "a plain identifier match carries no class literal and declines");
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

    // CI-fold regression pin: the collapsing-tail design admits arbitrarily
    // many TIGHT segments, so the validity check must be stack-free — the
    // regex form recursed ~6 frames per segment and StackOverflowError'd
    // CI's 1MB worker stacks (probe: 4000 segments SOE at -Xss1m; the
    // iterative walker completes).
    StringBuilder deep = new StringBuilder("a");
    for (int index = 0; index < 4000; index++) {
      deep.append(".b");
    }
    assertTrue(SourceMetadataScannerState.isValidQualifiedName(deep.toString()),
        "a 4000-segment tight name validates stack-free (the bound counts "
            + "ws-joins only; tight segments are legal Java)");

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

  /**
   * REVIEW_300_01 (impl-review finding 1): the tight-dot failure-input
   * hang class against every pattern the change widened — the four
   * non-possessive sites the reviewer probe-killed at 20s are now
   * possessive/maximal; each must complete linearly and mint nothing.
   */
  @Test
  @Timeout(20)
  void tightDotHangClassCompletesOnEveryWidenedPattern() {
    StringBuilder hostileImport = new StringBuilder("import a");
    for (int index = 0; index < 2000; index++) {
      hostileImport.append(".a");
    }
    assertEquals(List.of(),
        SourceMetadataScannerTextLayer06.extractImportedNames(hostileImport.toString()),
        "explicit extractor: no-terminator tight-dot input completes, mints nothing");
    assertTrue(
        SourceMetadataScannerTextLayer06.extractOnDemandImportPackages(
                hostileImport + ".*;")
            .stream().anyMatch(packageName -> packageName.startsWith("a.a")),
        "on-demand extractor: the same input completes with the maximal "
            + "legal package (never a hang)");
    assertFalse(
        SourceMetadataScannerTextLayer05.importsCdiProducer(
            syntheticSource(hostileImport.toString())),
        "CDI producer extractor: the hostile import completes with no CDI "
            + "match (and no hang)");
    StringBuilder hostileLiteral = new StringBuilder("a");
    for (int index = 0; index < 2000; index++) {
      hostileLiteral.append(".a");
    }
    java.util.regex.Matcher literal =
        SourceMetadataScannerState.CLASS_LITERAL.matcher(hostileLiteral.toString());
    assertTrue(!literal.find() || SourceMetadataScannerState.classLiteralName(
            literal.group()) == null,
        "class literal: no-terminator tight-dot input completes, mints nothing");
    // #340 CR3 (thread 4981861849): the SPACED hostile twins — the
    // forward token scan must stay linear when the failing match
    // carries inter-segment whitespace (plan-sanctioned additions to
    // this cell: same hang class, new spellings).
    StringBuilder hostileSpaced = new StringBuilder("import a");
    for (int index = 0; index < 2000; index++) {
      hostileSpaced.append(" . b");
    }
    assertEquals(List.of(),
        SourceMetadataScannerTextLayer06.extractImportedNames(hostileSpaced.toString()),
        "explicit extractor: 2000 spaced segments, no terminator — "
            + "completes, mints nothing");
    StringBuilder hostileDangling = new StringBuilder("import a");
    for (int index = 0; index < 2000; index++) {
      hostileDangling.append(" . ");
    }
    assertEquals(List.of(),
        SourceMetadataScannerTextLayer06.extractImportedNames(hostileDangling.toString()),
        "explicit extractor: 2000 dangling spaced dots — completes, "
            + "mints nothing");
    assertTrue(
        SourceMetadataScannerTextLayer06.extractOnDemandImportPackages(
                hostileSpaced + ".*;")
            .stream().anyMatch(packageName -> packageName.startsWith("a.b")),
        "on-demand extractor: the spaced hostile input completes with "
            + "the maximal legal package (never a hang)");
    assertFalse(
        SourceMetadataScannerTextLayer05.importsCdiProducer(
            syntheticSource(hostileSpaced.toString())),
        "CDI producer extractor: the spaced hostile import completes "
            + "with no CDI match (and no hang)");
  }

  /**
   * PR #366 CR1 (thread 4994833894): MALFORMED explicit import lines
   * stay VISIBLE and fail closed. Main's dot-in-class capture saw
   * {@code import foreign..Produces;} whole (explicitOther → producer
   * decline); the forward token scan drops the line entirely, so a CDI
   * wildcard could false-admit a producer on a non-compiling file (the
   * RED: demo.Host#make formed). The malformed arm (TL05) restores
   * main's visibility as raw entries — \s-stripped ONLY, ignorables
   * RETAINED — so a malformed body structurally can never equal a
   * well-formed FQN (empty segment or illegal segment-start survives
   * the strip), and the producer path REFUSES on malformed presence
   * (never explicitCdi, never cdiWildcard).
   */
  @Test
  @Timeout(30)
  void malformedImportLinesFailClosedAndStayVisible() {
    // 1-2: the malformed explicit shapes become raw entries (RED: the
    // forward scan dropped them; main's dot-class captured them).
    assertEquals(List.of("foreign..Produces"),
        SourceMetadataScannerTextLayer06.extractImportedNames(
            "import foreign..Produces;"),
        "the double-dot explicit line is VISIBLE as a raw entry");
    assertEquals(List.of("jakarta.enterprise.inject..Produces"),
        SourceMetadataScannerTextLayer06.extractImportedNames(
            "import jakarta.enterprise.inject..Produces;"),
        "the malformed CANONICAL spelling is visible (never explicitCdi "
            + "\u2014 see the TL05 refusal below)");
    // 3: segment-leading \u200C is MALFORMED (PLAN-302's #357 round-2
    // receipt) — the entry RETAINS the ignorable and never collapses
    // to the canonical FQN (the finding-2 no-collapse control).
    List<String> segmentLed = SourceMetadataScannerTextLayer06.extractImportedNames(
        "import jakarta.enterprise.inject.\u200CProduces;");
    assertEquals(1, segmentLed.size(),
        "the segment-leading-ignorable line is exactly one entry");
    assertTrue(segmentLed.get(0).endsWith("\u200CProduces"),
        "the entry RETAINS the ignorable (\s-only stripping)");
    assertFalse(segmentLed.contains("jakarta.enterprise.inject.Produces"),
        "the malformed entry never collapses to the canonical FQN");
    // 17: the same no-collapse control against a java.lang type that
    // ADMIT-side consumers resolve by exact equality.
    assertEquals(List.of("java.lang.\u200CString"),
        SourceMetadataScannerTextLayer06.extractImportedNames(
            "import java.lang.\u200CString;"),
        "the \u200C-led entry EXISTS and retains the ignorable — never "
            + "the java.lang.String FQN the main-method detector admits "
            + "on (round-4: the exact entry, never a vacuous pass)");
    // 4: the LEGAL trailing-ignorable spelling is unchanged (regression).
    assertEquals(List.of("other.Produces"),
        SourceMetadataScannerTextLayer06.extractImportedNames(
            "import other.Produces\u200C;"),
        "the legal trailing-ignorable import still normalizes (k197)");
    // 5, 10, 14: legal lines gain no malformed extras.
    assertEquals(List.of("a.b"),
        SourceMetadataScannerTextLayer06.extractImportedNames("import a.b;"));
    assertEquals(List.of(),
        SourceMetadataScannerTextLayer06.extractImportedNames(
            "import java.util.*;"),
        "on-demand lines stay explicit-invisible");
    assertEquals(List.of("a.A", "b.B"),
        SourceMetadataScannerTextLayer06.extractImportedNames(
            "import a.A; import b.B;"),
        "two same-line imports both parse; zero malformed extras");
    // 6: a spaced legal multi-dot line parses (not malformed).
    assertEquals(List.of("a.b.Inject"),
        SourceMetadataScannerTextLayer06.extractImportedNames(
            "import a . b . Inject;"));
    // 7: static lines stay invisible (T-5/#350 kind gate owns them)
    // — at EVERY spacing: the possessive \s++ cannot backtrack past
    // the static gate (a multi-space spelling is excluded too; a
    // MALFORMED static line is main-parity-blind here, receipted
    // S2b/T-5 territory).
    assertEquals(List.of(),
        SourceMetadataScannerTextLayer06.extractImportedNames(
            "import static x..y;"));
    assertEquals(List.of(),
        SourceMetadataScannerTextLayer06.extractImportedNames(
            "import   static a..b;"),
        "the multi-space static spelling is excluded like the compact "
            + "one (no `static a..b` entry)");
    // 8: `import ;` and `import;` are noise — skipped, main-parity.
    assertEquals(List.of(),
        SourceMetadataScannerTextLayer06.extractImportedNames("import ;"));
    assertEquals(List.of(),
        SourceMetadataScannerTextLayer06.extractImportedNames("import;"));
    // 9: `import a.;` — dot-only body; the entry is recorded (the
    // \s-stripped `a.` never suffix-matches any simple type), and the
    // PRESENCE arm refuses the producer path (fail-closed superset
    // over main, PLAN-302 :513-521 direction).
    assertEquals(List.of("a."),
        SourceMetadataScannerTextLayer06.extractImportedNames("import a.;"));
    // 11, 19: a line-bounded body never spans into following code.
    assertEquals(List.of(),
        SourceMetadataScannerTextLayer06.extractImportedNames(
            "import a.b\nclass C { int x; }"),
        "a missing-semicolon import followed by code mints NO garbage "
            + "entry (line-bounded capture; the missing-; shape itself is "
            + "INVISIBLE here \u2014 receipted residual, S2b arbiter "
            + "territory)");
    assertEquals(List.of(),
        SourceMetadataScannerTextLayer06.extractImportedNames(
            "import a.b\nq = foo.Bar;"));
    // 12: the semicolon on the NEXT line is LEGAL Java — parsed, no
    // malformed extras.
    assertEquals(List.of("a.b"),
        SourceMetadataScannerTextLayer06.extractImportedNames("import a.b\n;"));
    // 13: a missing semicolon between two same-line imports is
    // malformed — no legal entries, and the embedded second import
    // cannot legitimize the region (anchored well-formedness).
    List<String> missingSemi = SourceMetadataScannerTextLayer06.extractImportedNames(
        "import a.A import b.B;");
    assertTrue(missingSemi.stream().noneMatch(name -> name.equals("a.A")),
        "the FIRST import is never legitimized by the embedded second "
            + "(anchored well-formedness); entries: " + missingSemi);
    assertTrue(missingSemi.contains("b.B"),
        "the embedded second import stays visible exactly as on MAIN "
            + "(the pre-existing second-import parse, unchanged): "
            + missingSemi);
    assertTrue(missingSemi.contains("a.A import b.B"),
        "the malformed raw entry is recorded (decline-direction "
            + "inflation only, superset over main — receipted): "
            + missingSemi);
    // 15: the escaped-KEYWORD residual stays the S2b arbiter's
    // territory (receipt, pinned as-is).
    assertEquals(List.of(),
        SourceMetadataScannerTextLayer06.extractImportedNames(
            "import\u200Cstatic x.y;"),
        "the \\u200C-led keyword shape stays invisible here (S2b "
            + "unparsedImportMentions owns it)");
    // 18: `*x` tails never enter the explicit set.
    assertEquals(List.of(),
        SourceMetadataScannerTextLayer06.extractImportedNames(
            "import java.util.*x;"));
    // 16: linearity — the hostile malformed body completes.
    StringBuilder hostile = new StringBuilder("import a");
    for (int index = 0; index < 2000; index++) {
      hostile.append("..b");
    }
    hostile.append(".Produces;");
    assertEquals(List.of(hostile.substring("import ".length(), hostile.length() - 1)),
        SourceMetadataScannerTextLayer06.extractImportedNames(
            hostile.toString()),
        "the 2000-double-dot hostile line completes linearly and mints "
            + "its raw entry");
    // Space-merge counterexamples (verify-round finding (a)): a stray
    // INTRA-SEGMENT space is a compile error and must NEVER collapse
    // into the legal FQN an admit-side consumer compares by equality.
    assertEquals(List.of("jakart a.annotation.Resource"),
        SourceMetadataScannerTextLayer06.extractImportedNames(
            "import jakart a.annotation.Resource;"),
        "the intra-segment space RETAINS in the exact entry — never the "
            + "TL16 Resource admit FQN (round-4: exact, never vacuous)");
    assertEquals(List.of("java.l ang.String"),
        SourceMetadataScannerTextLayer06.extractImportedNames(
            "import java.l ang.String;"),
        "never the FMM String main-method admit FQN (round-4: exact)");
    assertEquals(List.of("a b.c"),
        SourceMetadataScannerTextLayer06.extractImportedNames("import a b.c;"),
        "the intra-segment space is retained (never \"ab.c\")");
    // Spaced-malformed parity (main recorded x..y for spaced double
    // dots): dot-ADJACENT whitespace collapses, the defect stays.
    assertEquals(List.of("foreign..Produces"),
        SourceMetadataScannerTextLayer06.extractImportedNames(
            "import foreign . .Produces;"),
        "dot-adjacent spaces collapse; the double dot survives "
            + "(main-parity)");
    // The `*`-tailed shape is WELL-FORMED for the on-demand scan and
    // never enters the explicit set (main recorded a.*b; consumer-
    // neutral — it can never suffix-match a simple type).
    assertEquals(List.of(),
        SourceMetadataScannerTextLayer06.extractImportedNames("import a.*b;"));

    // Round-2 finding (4995031241): the \b before `import` treats `$`
    // as a non-word char, so a LEGAL field `int $import = 1;` matched
    // the loose detector at the suffix — the presence arm falsely
    // refused an otherwise-valid producer file. The left boundary must
    // exclude Java identifier parts (a lookbehind).
    assertEquals(List.of(),
        SourceMetadataScannerTextLayer06.extractImportedNames("int $import = 1;"),
        "a $import FIELD mints no entry");
    assertTrue(
        SourceMetadataScannerTextLayer05.importsCdiProducer(
            syntheticSource("""
                int $import = 1;
                import jakarta.enterprise.inject.*;
                class C {}
                """)),
        "a $import field NEVER refuses the wildcard producer admit "
            + "(the legal file keeps its admit)");
    // Round-2 finding (4995031244): String.strip() removes Unicode
    // whitespace (U+2003, U+001C) that the regex \s does not, so a
    // malformed body could collapse into a canonical FQN. The trim is
    // trailing-ASCII-only now; the Unicode-whitespace defect RETAINS.
    assertEquals(List.of(),
        SourceMetadataScannerTextLayer06.extractImportedNames(
            "import java.lang.String\u2003;"),
        "a trailing U+2003 never collapses into the canonical FQN — "
            + "the charset REJECTS it (no entry at all)");
    assertEquals(List.of(),
        SourceMetadataScannerTextLayer06.extractImportedNames(
            "import \u001Cjava.lang.String;"),
        "a leading U+001C never collapses either — charset-rejected");
    // The overlap cell (Unicode then trailing ASCII space): the ASCII
    // trim removes the space, the \u2003 RETAINS, the charset rejects.
    assertEquals(List.of(),
        SourceMetadataScannerTextLayer06.extractImportedNames(
            "import a.b\u2003 ;"),
        "the mixed trailing shape mints nothing (same mechanism)");
    // Sibling-sweep companion (the blank-skip must be ASCII-only): a
    // Unicode-whitespace-only body still fires the presence refusal
    // (the line cannot compile — fail-closed).
    assertFalse(
        SourceMetadataScannerTextLayer05.importsCdiProducer(
            syntheticSource("""
                import \u2003;
                import jakarta.enterprise.inject.*;
                class C {}
                """)),
        "a Unicode-whitespace-only body still refuses (ASCII-only "
            + "blank skip, fail-closed)");

    // Round-3 (thread 4995333739) + its sibling sweep: LINEARITY. The
    // \s+$ trim and the \s*\.\s* collapse are both quadratic on a
    // long ASCII-space run (the regex starts a match at every run
    // position and backs off through the rest); both are manual
    // linear scans now. 100k-scale probes under @Timeout.
    StringBuilder hugeSpaces = new StringBuilder("import a");
    for (int index = 0; index < 100_000; index++) {
      hugeSpaces.append(' ');
    }
    hugeSpaces.append("@;");
    long trimStart = System.nanoTime();
    assertEquals(List.of(),
        SourceMetadataScannerTextLayer06.extractImportedNames(hugeSpaces.toString()),
        "the 100k-space trim-then-charset-reject path completes linearly");
    long trimDuration = System.nanoTime() - trimStart;
    StringBuilder spacedNoDot = new StringBuilder("import a");
    for (int index = 0; index < 100_000; index++) {
      spacedNoDot.append(' ');
    }
    spacedNoDot.append("z;");
    long collapseStart = System.nanoTime();
    List<String> collapseEntries = SourceMetadataScannerTextLayer06.extractImportedNames(
        spacedNoDot.toString());
    long collapseDuration = System.nanoTime() - collapseStart;
    assertEquals(
        List.of(spacedNoDot.substring("import ".length(), spacedNoDot.length() - 1)),
        collapseEntries,
        "the 100k-space no-dot entry is RETAINED WHOLE (all 100,000 "
            + "spaces; thread 4995468982 — exact-entry comparison, "
            + "never a vacuous allMatch on an empty list)");
    assertTrue(trimDuration + collapseDuration < 5_000_000_000L,
        "both 100k probes together stay under 5s (each measured ONCE, "
            + "fixture construction excluded — thread 4995510830)");
    // The walk's two loops at 100k scale (finding-2 fold): run→dot
    // and dot→run both complete linearly.
    StringBuilder runToDot = new StringBuilder("import a");
    for (int index = 0; index < 100_000; index++) {
      runToDot.append(' ');
    }
    runToDot.append(".b;");
    assertEquals(List.of("a.b"),
        SourceMetadataScannerTextLayer06.extractImportedNames(runToDot.toString()),
        "a 100k-space run ending at a dot collapses in one linear pass");
    StringBuilder dotToRun = new StringBuilder("import a.");
    for (int index = 0; index < 100_000; index++) {
      dotToRun.append(' ');
    }
    dotToRun.append("b;");
    assertEquals(List.of("a.b"),
        SourceMetadataScannerTextLayer06.extractImportedNames(dotToRun.toString()),
        "a dot followed by a 100k-space run collapses in one linear pass");
    // The \u0085 corner (fold 1): the space before a non-\s
    // line-terminator-class char RETAINS (the regex's $-quirk is gone).
    assertEquals(List.of("a.b \u0085"),
        SourceMetadataScannerTextLayer06.extractImportedNames("import a.b \u0085;"),
        "the space before U+0085 retains as the defect marker");
    // Equivalence receipts: the manual walk matches the former regex.
    assertEquals(List.of("x..y"),
        SourceMetadataScannerTextLayer06.extractImportedNames("import x . .y;"),
        "consecutive spaced dots collapse exactly as before");
    assertEquals(List.of("a b.c"),
        SourceMetadataScannerTextLayer06.extractImportedNames("import a b.c;"),
        "intra-segment space retains exactly as before");

    // TL05 refusal pins (the finding's ask, at parser level):
    // the malformed foreign import + wildcard must NOT admit.
    assertFalse(
        SourceMetadataScannerTextLayer05.importsCdiProducer(
            syntheticSource("""
                import foreign..Produces;
                import jakarta.enterprise.inject.*;
                class C {}
                """)),
        "the malformed foreign import BLOCKS the wildcard producer "
            + "admit (main-parity; the RED fix)");
    // presence-vs-entries asymmetry pin: charset-REJECTED garbage
    // (`a@b`) mints NO entry but still fires the presence refusal.
    assertEquals(List.of(),
        SourceMetadataScannerTextLayer06.extractImportedNames("import a@b;"));
    assertFalse(
        SourceMetadataScannerTextLayer05.importsCdiProducer(
            syntheticSource("""
                import a@b;
                import jakarta.enterprise.inject.*;
                class C {}
                """)),
        "the charset-rejected body still refuses the producer admit "
            + "(presence is unfiltered — receipted fail-closed)");
    // the missing-semicolon line is MALFORMED and refuses the
    // producer path (presence arm; the embedded second import cannot
    // legitimize it).
    assertFalse(
        SourceMetadataScannerTextLayer05.importsCdiProducer(
            syntheticSource("""
                import a.A import b.B;
                import jakarta.enterprise.inject.*;
                class C {}
                """)),
        "the missing-semicolon import line refuses the wildcard admit");
    // the segment-leading-ignorable CANONICAL spelling must never
    // classify explicitCdi (refusal-only: presence → decline).
    assertFalse(
        SourceMetadataScannerTextLayer05.importsCdiProducer(
            syntheticSource("""
                import jakarta.enterprise.inject.\u200CProduces;
                class C {}
                """)),
        "the malformed canonical spelling REFUSES (never explicitCdi)");
    // the wildcard-only file with no malformed lines still admits.
    assertTrue(
        SourceMetadataScannerTextLayer05.importsCdiProducer(
            syntheticSource("""
                import jakarta.enterprise.inject.*;
                class C {}
                """)),
        "no over-decline: a clean wildcard file keeps its admit");
    // the legal canonical import still admits (no over-decline).
    assertTrue(
        SourceMetadataScannerTextLayer05.importsCdiProducer(
            syntheticSource("""
                import jakarta.enterprise.inject.Produces;
                class C {}
                """)),
        "the legal canonical import still admits");
  }

  /**
   * #340 CR3 (thread 4981861849): Java's identifier classes + the one
   * forward token scan. U+203F (connector punctuation) is a legal
   * identifier PART and U+2163 (letter number) a legal identifier
   * START — Character.isJavaIdentifierStart/Part semantics, replacing
   * the former hand-rolled classes that missed them. Qualified imports
   * are recognized REGARDLESS of dot count or where whitespace sits
   * (only the first dot spaced; compact; fully spaced), `.*` stays
   * on-demand-only, and a substantive mark (U+0301) stays ACCEPTED in
   * captures while never COLLAPSING with the precomposed spelling
   * (the k198 distinctness control).
   */
  @Test
  void javaIdentifierClassesAndForwardTokenScan() {
    assertTrue(
        SourceMetadataScannerTextLayer06.extractImportedNames(
                "import a\u203Fb.Widget;")
            .contains("a\u203Fb.Widget"),
        "connector punctuation (U+203F) is a legal identifier part");
    assertTrue(
        SourceMetadataScannerTextLayer06.extractOnDemandImportPackages(
                "import \u2163bc.*;")
            .contains("\u2163bc"),
        "letter numbers (U+2163) are legal identifier starts");
    StringBuilder firstDotSpaced = new StringBuilder("import a .b");
    for (int index = 0; index < 64; index++) {
      firstDotSpaced.append(".b");
    }
    firstDotSpaced.append(".Inject;");
    assertTrue(
        SourceMetadataScannerTextLayer06.extractImportedNames(
                firstDotSpaced.toString())
            .stream().anyMatch(name -> name.startsWith("a.b")
                && name.endsWith(".Inject")),
        "65 dots with only the FIRST dot spaced parse whole (one "
            + "forward token scan, no per-dot repetition bound)");
    StringBuilder compact65 = new StringBuilder("import a");
    for (int index = 0; index < 65; index++) {
      compact65.append(".b");
    }
    compact65.append(".Inject;");
    assertTrue(
        SourceMetadataScannerTextLayer06.extractImportedNames(compact65.toString())
            .stream().anyMatch(name -> name.startsWith("a.b")
                && name.endsWith(".Inject")),
        "the compact 65-dot twin parses whole");
    StringBuilder spaced65 = new StringBuilder("import a");
    for (int index = 0; index < 65; index++) {
      spaced65.append(" . b");
    }
    spaced65.append(".*;");
    assertTrue(
        SourceMetadataScannerTextLayer06.extractOnDemandImportPackages(
                spaced65.toString())
            .stream().anyMatch(name -> name.startsWith("a.b")),
        "the on-demand extractor parses the fully spaced 65-dot twin");
    assertTrue(
        SourceMetadataScannerTextLayer05.importsCdiProducer(
            syntheticSource(
                "import jakarta . enterprise . inject . Produces;\nclass C {}\n")),
        "the CDI producer parser keeps the fully spaced canonical "
            + "spelling (S10's twin under the forward scan)");
    assertEquals(
        List.of(),
        SourceMetadataScannerTextLayer06.extractImportedNames("import java.util.*;"),
        "`.*` is classified ONLY as on-demand — never an explicit name");
    assertEquals(
        List.of(),
        SourceMetadataScannerTextLayer06.extractImportedNames(
            "import static x.Outer.Inject;"),
        "static imports stay invisible to the explicit extractor (the "
            + "SINGLE_STATIC_IMPORT receipt)");
    assertEquals(
        List.of("cafe\u0301.Inject", "café.Inject"),
        SourceMetadataScannerTextLayer06.extractImportedNames(
            "import cafe\u0301.Inject;\nimport café.Inject;"),
        "a substantive combining mark (U+0301) is ACCEPTED in a "
            + "capture and stays DISTINCT from the precomposed "
            + "spelling (the k198 control: never collapsed, never "
            + "dropped)");
  }

  /**
   * REVIEW_300_01 (impl-review finding 3): the capture family admits
   * whitespace after `@` — `@ Named("a")` mints the same family as
   * `@Named("a")`, and the spaced qualified spelling pairs its mirror.
   */
  @Test
  void captureAdmitsPostAtWhitespace() {
    assertEquals(
        List.of("Named:a"),
        SourceMetadataScannerTextLayer19.qualifierNames(null, "@ Named(\"a\")"),
        "whitespace after `@` is token separation (JLS 3.5): the capture "
            + "family must not silently mint nothing");
    assertEquals(
        SourceMetadataScannerTextLayer19.qualifierNames(null, "@Named(\"a\")"),
        SourceMetadataScannerTextLayer19.qualifierNames(null, "@ Named(\"a\")"),
        "the compact twin is byte-identical (R14)");
    AnnotationInfo namedMirror =
        new AnnotationInfo("jakarta.inject.Named", Map.of("value", "\"a\""));
    assertTrue(JavacFrameworkQualifierFamilies.qualifiers(
            null, "@ jakarta . inject . Named(\"a\")", List.of(namedMirror), false)
            .orElseThrow()
            .contains("Named:a"),
        "the spaced post-`@` qualified spelling still pairs its mirror by "
            + "canonical name");
  }

  /**
   * REVIEW_300_01 (impl-review finding 2): the foreign-qualified
   * Resource/bean-name value arms DECLINE (a declared delta of the (ii)
   * class: on main the simple-suffix key minted `Resource:x` /
   * bean-name families for `@demo.Resource(\"x\")`-shaped captures; the
   * tier-1 NON_QUALIFIER suffix rule now suppresses them — fabrication
   * removal, the contract-item-7 direction). Canonical spellings keep
   * main's arms exactly.
   */
  @Test
  void foreignQualifiedResourceAndBeanNameArmsDecline() {
    assertEquals(List.of(),
        SourceMetadataScannerTextLayer19.qualifierNames(null, "@demo.Resource(\"x\")"),
        "a foreign qualified Resource never mints from its simple suffix");
    assertEquals(List.of(),
        SourceMetadataScannerTextLayer19.qualifierNames(null, "@com.acme.Bean(\"x\")"),
        "a foreign qualified Bean never mints a bean-name family");
    assertEquals(
        List.of("Resource:x"),
        SourceMetadataScannerTextLayer19.qualifierNames(
            null, "@jakarta.annotation.Resource(name = \"x\")"),
        "the CANONICAL qualified spelling keeps main's Resource arm "
            + "exactly (tier 2 fall-through)");
  }

  /**
   * REVIEW_300_01 (impl-review finding 7): the javac parameter-repair
   * seam's post-GREEN state — a ws-qualified annotation on a parameter
   * is consumed by the widened strip, so repair does NOT fire
   * (pre-GREEN the strip residue triggered it; outcome-equivalent
   * fact-source switch), while the suite-pinned `$`/Unicode repair
   * triggers stay armed.
   */
  @Test
  void repairSeamPostGreenState() throws IOException {
    AnalysisContext context = quarkusContext("ws-qualified-repair", Map.of(
        "jakarta/inject/Inject.java",
        "package jakarta.inject; public @interface Inject {}",
        "demo/Repair.java", """
            package demo;
            public class Repair {
              public void configure(@jakarta . inject . Inject String service) {}
            }
            """));
    JavacAnnotationAccess access =
        JavacAnnotationAccess.of(new SourceMetadataScanner(context));
    assertFalse(access.repairTriggered("@jakarta . inject . Inject String service"),
        "the widened strip consumes the ws-qualified annotation: no "
            + "repair (the javac-authoritative type stands)");
    assertTrue(access.repairTriggered("String@$Ann[] x"),
        "the `$`-shape repair trigger stays armed (suite-pinned direction)");
    assertTrue(access.repairTriggered("@Ω String x"),
        "the Unicode-name repair trigger stays armed");
  }

  /**
   * CodeRabbit PR #325 round-2 fold — CORRECTED by a javac receipt: JLS
   * identifiers are EQUAL after removing identifier-ignorable control
   * characters (probed: {@code int a\u0000} and {@code int a} collide as
   * one variable — "variable a is already defined"). The round-1
   * disposition (decline as a lookalike) was wrong. The normalization
   * {@code normalizeAnnotationText} strips ignorable controls, so
   * {@code @RequestMapping\u0000(args)} IS a RequestMapping occurrence
   * whose arguments extract; the form-feed (JLS 3.6 whitespace) control
   * is pinned alongside.
   */
  @Test
  void ignorableControlCharactersNormalizeIntoTheName() {
    List<SourceMetadataScannerState.AnnotationOccurrence> nul =
        SourceMetadataScannerTextLayer09.annotationOccurrences(
            "@RequestMapping\u0000(path = \"/x\")\nvoid m() {}", "RequestMapping");
    assertEquals(1, nul.size(),
        "U+0000 is an identifier-ignorable: the name IS RequestMapping "
            + "(javac receipt: identifiers equal after removing ignorables)");
    assertEquals("path = \"/x\"", nul.get(0).arguments(),
        "the cursor reaches the argument list through the consumed ignorable");
    List<SourceMetadataScannerState.AnnotationOccurrence> formFeed =
        SourceMetadataScannerTextLayer09.annotationOccurrences(
            "@RequestMapping\f(path = \"/x\")\nvoid m() {}", "RequestMapping");
    assertEquals(1, formFeed.size(),
        "form feed is JLS 3.6 whitespace: the cursor reaches the "
            + "argument list");
    assertEquals("path = \"/x\"", formFeed.get(0).arguments());
    assertEquals(
        List.of("Named:a"),
        SourceMetadataScannerTextLayer19.qualifierNames(null, "@Named\u0000(\"a\")"),
        "the capture path strips ignorables identically (javac-equal names "
            + "mint the same family)");
  }

  /**
   * CodeRabbit PR #325 round-2 (major): a dot immediately before
   * whitespace still joins the qualified name — the possessive tail
   * consumes the dot, and the lookbehind join alternative
   * ({@code (?<=\.)\s*segment}) recovers the following segment.
   */
  @Test
  void dotBeforeWhitespaceStillJoinsTheName() {
    assertEquals(
        List.of("a.b.Named"),
        SourceMetadataScannerTextLayer19.qualifierNames(null, "@a.b. Named(\"a\")"),
        "`@a.b. Named` is the qualified name a.b.Named (JLS 3.5/6.5.2): "
            + "foreign-qualified tier 3 mints the FULL name, never the "
            + "simple-suffix fabrication");
    assertEquals(
        List.of("a.b.Named"),
        SourceMetadataScannerTextLayer19.qualifierNames(null, "@a. b. Named"),
        "the token-side-of-dot variant joins identically");
    List<SourceMetadataScannerState.AnnotationOccurrence> spacedDot =
        SourceMetadataScannerTextLayer09.annotationOccurrences(
            "@jakarta. enterprise. context. ApplicationScoped\nclass C {}",
            "ApplicationScoped");
    assertEquals(1, spacedDot.size(),
        "the occurrence matcher admits dot-before-whitespace spellings");
    assertEquals("@jakarta.enterprise.context.ApplicationScoped",
        spacedDot.get(0).source());
    assertTrue(
        SourceMetadataScannerTextLayer06.extractImportedNames(
                "import java. util.List;")
            .contains("java.util.List"),
        "`import java. util.List;` extracts (the bot's exact case)");
    assertEquals(
        List.of("jakarta.x.Foo"),
        java.util.stream.Stream.of(
                SourceMetadataScannerState.classLiteralName(
                    SourceMetadataScannerState.CLASS_LITERAL
                        .matcher("jakarta. x. Foo . class")
                        .results().findFirst().orElseThrow().group()))
            .toList(),
        "the class literal joins dot-before-whitespace spellings");
  }

  /**
   * CodeRabbit PR #325 round-2 (minor): a dangling dot AFTER the bound
   * still continues the name — the truncation-decline fires on
   * {@code \s*\.} even when no identifier follows the dot.
   */
  @Test
  void danglingDotAfterTheBoundContinuesTheName() {
    // The bot's EXACT shape: the target sits INSIDE the bound (join 64)
    // and only a dangling dot follows — the pre-CR-4 continuation check
    // (which required an identifier behind the dot) would have ADMITTED
    // the truncated `a.s…s.Named` as a Named occurrence; `\s*\.`
    // declines it. A complete 64-join name stays valid (pinned in
    // stackSafetyBoundedJoinsComplete).
    StringBuilder botShape = new StringBuilder("@a");
    for (int index = 0; index < 63; index++) {
      botShape.append(" . s");
    }
    botShape.append(" . Named .");
    assertEquals(List.of(), SourceMetadataScannerTextLayer09.annotationOccurrences(
            botShape.toString(), "Named"),
        "the remaining dangling dot continues the name past the bound: "
            + "the truncated shape declines even with no identifier after "
            + "the dot");
  }

  /**
   * CodeRabbit PR #325 round-2 (minor): a suffix of an over-bound name
   * never mints as an independent class literal — pinned THROUGH the
   * production proxy-interfaces extractor (the consumer the finding
   * targeted), on the bot's exact 64-join shape.
   */
  @Test
  void classLiteralOverBoundSuffixNeverMintsIndependently() {
    StringBuilder overBound = new StringBuilder("a");
    for (int index = 0; index < 64; index++) {
      overBound.append(" . s");
    }
    overBound.append(" . Foo.class");
    String source = "Object p = java.lang.reflect.Proxy.newProxyInstance(l,\n"
        + "    new Class<?>[]{ " + overBound + " }, h);";
    List<String> names = SourceMetadataScanner.proxyInterfaceNames(
        source, source.indexOf("newProxyInstance"));
    assertTrue(names.stream().noneMatch(name -> name.equals("Foo")),
        "the over-bound name's suffix never mints independently: " + names);
    assertTrue(names.stream().noneMatch(name -> name.startsWith("a.s")),
        "the over-bound prefix itself never mints either: " + names);
    String control = "Object p = java.lang.reflect.Proxy.newProxyInstance(l,\n"
        + "    new Class<?>[]{ demo. Foo . class }, h);";
    List<String> controlNames = SourceMetadataScanner.proxyInterfaceNames(
        control, control.indexOf("newProxyInstance"));
    assertFalse(controlNames.isEmpty(),
        "the control reachability check: " + controlNames);
    assertTrue(controlNames.contains("demo.Foo"),
        "the under-bound ws-qualified literal still resolves: " + controlNames);
  }

  /**
   * CodeRabbit PR #325 round-2 (minor) disposition: the {0,31}
   * annotation-prefix caps on the anchored discovery arms (METHOD, TL11
   * constructor, TL15 initializer field) are fail-closed above the cap —
   * a >31-annotation prefix on ONE anchored header makes the member
   * undiscoverable (decline-direction, beyond any real-world Java; the
   * INJECT_FIELD lead keeps the k167 restart re-anchoring, which the
   * anchored arms lack). Pinned: 31 annotations extract, 32 do not.
   */
  @Test
  void annotationPrefixCapIsFailClosedAboveThirtyOne() throws IOException {
    // Newline-separated annotations RESTART like k167 (each line is an
    // anchor) — the fail-closed residual is the SAME-LINE shape only,
    // exactly the bot's case (`@A0 @A1 ... @A31 C(String s) {}`).
    StringBuilder newlined = new StringBuilder();
    for (int index = 0; index < 40; index++) {
      newlined.append("@jakarta. enterprise. inject. Inject\n");
    }
    String restartable = "class C {\n" + newlined + "  C() throws Exception { }\n}\n";
    SourceFile restartableFile = syntheticSource(restartable);
    assertEquals(1, SourceMetadataScannerTextLayer11.extractConstructors(
            restartableFile, masked(restartable)).size(),
        "newline-separated >31 annotations restart on the tail 31-window "
            + "(the k167 mechanism, anchor-generic)");

    StringBuilder sameLine = new StringBuilder();
    StringBuilder sameLineAtCap = new StringBuilder();
    for (int index = 0; index < 31; index++) {
      sameLineAtCap.append("@jakarta. enterprise. inject. Inject ");
    }
    for (int index = 0; index < 32; index++) {
      sameLine.append("@jakarta. enterprise. inject. Inject ");
    }
    String atCap = "class C {\n  " + sameLineAtCap + " C() throws Exception { }\n}\n";
    String aboveCap = "class C {\n  " + sameLine + " C() throws Exception { }\n}\n";
    SourceFile atCapFile = syntheticSource(atCap);
    SourceFile aboveCapFile = syntheticSource(aboveCap);
    assertEquals(1, SourceMetadataScannerTextLayer11.extractConstructors(
            atCapFile, masked(atCap)).size(),
        "31 same-line ws-qualified annotations are inside the prefix cap");
    assertEquals(0, SourceMetadataScannerTextLayer11.extractConstructors(
            aboveCapFile, masked(aboveCap)).size(),
        "32 on ONE line are above the cap: the constructor is "
            + "undiscoverable (fail-closed, documented residual — "
            + "decline-direction, beyond any real-world Java; the "
            + "anchored prefix cannot restart inside a header line)");
  }

  /**
   * CodeRabbit PR #325 (major) fold + round-5 (CR-18): a foreign qualified
   * `@demo.Resource("x")` no longer mints `Resource:x` (the tier rule),
   * so the default-name enrichment must not compensate with
   * `ResourceDefault:` — the enrichment admits only canonical Resource
   * occurrences, and a SIMPLE spelling counts only when its single-type
   * import binds it to jakarta/javax.annotation.Resource (unbound and
   * lookalike-bound spellings decline — the declared compact delta).
   */
  @Test
  void foreignQualifiedResourceDoesNotMintDefaultFamily() {
    List<String> foreign = SourceMetadataScannerTextLayer19.injectionQualifiers(
        null, "@demo.Resource(\"x\")", "service", false, false);
    assertTrue(foreign.stream().noneMatch(value -> value.startsWith("ResourceDefault")),
        "a foreign qualified Resource never produces a default family: "
            + foreign);
    assertTrue(foreign.stream().noneMatch(value -> value.startsWith("Resource:")),
        "and never the value family either (the tier rule): " + foreign);
    // CodeRabbit PR-#325 round-5 (CR-18): the SIMPLE spelling counts only
    // when its single-type import binds it to a canonical Resource (the
    // finding's own rule) — unbound and lookalike-bound spellings decline.
    SourceFile canonicalImport = syntheticSource(
        "import jakarta.annotation.Resource;\nclass C {}\n");
    List<String> bound = SourceMetadataScannerTextLayer19.injectionQualifiers(
        canonicalImport, "@Resource", "service", false, false);
    assertTrue(bound.contains("ResourceDefault:service"),
        "the import-bound simple spelling keeps the base default family: "
            + bound);
    SourceFile lookalikeImport = syntheticSource(
        "import demo.Resource;\nclass C {}\n");
    List<String> lookalike = SourceMetadataScannerTextLayer19.injectionQualifiers(
        lookalikeImport, "@Resource", "service", false, false);
    assertTrue(lookalike.stream().noneMatch(value -> value.startsWith("ResourceDefault")),
        "a lookalike-bound simple spelling never produces a default family: "
            + lookalike);
    List<String> unbound = SourceMetadataScannerTextLayer19.injectionQualifiers(
        syntheticSource("class C {}\n"), "@Resource", "service", false, false);
    assertTrue(unbound.stream().noneMatch(value -> value.startsWith("ResourceDefault")),
        "an unbound simple spelling is a lookalike and declines: " + unbound);
    List<String> canonicalQualified = SourceMetadataScannerTextLayer19.injectionQualifiers(
        null, "@jakarta.annotation.Resource(name = \"x\")", "service", false, false);
    assertTrue(canonicalQualified.contains("Resource:x")
            && canonicalQualified.stream().noneMatch(value -> value.startsWith("ResourceDefault")),
        "the canonical qualified spelling with an explicit name keeps the "
            + "base semantics: the value family, never the default: "
            + canonicalQualified);
    List<String> canonicalNoValue = SourceMetadataScannerTextLayer19.injectionQualifiers(
        null, "@jakarta . annotation . Resource", "service", false, false);
    assertTrue(canonicalNoValue.contains("ResourceDefault:service"),
        "the canonical qualified spelling with no value keeps the base "
            + "default family (tier-2 fall-through): " + canonicalNoValue);
  }

  /**
   * CodeRabbit PR #325 (major) fold: many ws-qualified annotations on one
   * declaration cannot accumulate matcher stack — the discovery arms pair
   * the {0,7} ws-join bound with {0,31}/{1,31} annotation caps (worst 217
   * joins, 5.5x below the ~1200-join SOE onset the bot probed at 1MB
   * stacks; 20 annotations x 60 joins SOE'd pre-fix). Above-cap shapes
   * fail closed (undiscoverable); the bound edges are pinned.
   */
  @Test
  @Timeout(30)
  void manyWsQualifiedAnnotationsCompleteWithoutOverflow() {
    // 128 annotations x 60 joins: pre-fix StackOverflowError at CI's 1MB
    // worker stacks; post-fix the declaration is above-cap and
    // undiscoverable — the scan completes, nothing mints.
    StringBuilder pile = new StringBuilder("package demo;\npublic class C {\n  ");
    for (int annotation = 0; annotation < 128; annotation++) {
      pile.append("@jakarta");
      for (int join = 0; join < 60; join++) {
        pile.append(" . x");
      }
      pile.append('\n');
    }
    pile.append("  private String f;\n}\n");
    String masked = SourceMetadataScanner.maskAnnotationArguments(
        SourceMetadataScanner.stripComments(pile.toString()));
    assertFalse(SourceMetadataScannerState.INJECT_FIELD.matcher(masked).find(),
        "the above-cap pile matches nothing (fail-closed)");
    // The bound edges: 7 ws-joins are discoverable, 8 are above-cap.
    String sevenJoins = SourceMetadataScanner.maskAnnotationArguments(
        SourceMetadataScanner.stripComments(
            "package demo;\npublic class C {\n  @a . b . c . d . e . f . g . Inject\n  private String f;\n}\n"));
    assertTrue(SourceMetadataScannerState.INJECT_FIELD.matcher(sevenJoins).find(),
        "a 7-join ws-qualified annotation is inside the discovery bound");
    String eightJoins = SourceMetadataScanner.maskAnnotationArguments(
        SourceMetadataScanner.stripComments(
            "package demo;\npublic class C {\n  @a . b . c . d . e . f . g . h . Inject\n  private String f;\n}\n"));
    assertFalse(SourceMetadataScannerState.INJECT_FIELD.matcher(eightJoins).find(),
        "an 8-join ws-qualified annotation is above the discovery bound "
            + "(fail-closed; single-shot sites keep {0,64})");
  }

  /**
   * CodeRabbit PR #325 round-2 (minor) fresh-eyes pins — the four
   * previously-unpinned folds: CR-2 (the JFQF site-decline with NO
   * mirror present), CR-5 (the spaced wildcard import arms AND disarms
   * the top-level-Produces shadow term), CR-1's strip consumers, and
   * CR-7's METHOD sibling.
   */
  @Test
  void jfqfRejectedCaptureDeclinesTheSiteWithoutMirrors() {
    assertTrue(JavacFrameworkQualifierFamilies.qualifiers(
            null, "@Named(\"a\") @a..b", List.of(), false)
        .isEmpty(),
        "a malformed capture with NO mirrors declines the whole site "
            + "(abstention, not an empty family list)");
    assertTrue(JavacFrameworkQualifierFamilies.qualifiers(
            null, "@Named(\"a\")", List.of(), false).isPresent(),
        "the clean control still answers");
  }

  @Test
  void spacedWildcardImportArmsAndDisarmsTheProducesShadow() throws IOException {
    // cdiProducerAnnotation consults the scanner (the inherited
    // namesake and cross-file conjuncts); both arms build one through
    // the quarkusContext helper. The synthetic fixtures declare no
    // superclass and no same-package namesake, so the consults
    // contribute nothing and the unit arms pin exactly the
    // import/shadow parsing.
    SourceMetadataScanner scanner = new SourceMetadataScanner(
        quarkusContext("ws-produces-shadow", Map.of(
            "demo/Nothing.java", "package demo;\nclass Nothing {}\n")));
    // No top-level Produces namesake: the spaced wildcard import arms.
    assertTrue(SourceMetadataScannerTextLayer12.cdiProducerAnnotation(
        scanner,
        syntheticSource("import jakarta . enterprise . inject . *;\n"
            + "class C {}\n"),
        "demo.C", null, "@Produces"),
        "the spaced wildcard import arms the CDI producer check");
    // A top-level Produces namesake SHADOWS the on-demand import — the
    // spaced spelling must arm the shadow term exactly like the compact
    // one (the bot's regression: pre-fix the spaced import never armed
    // the guard, misclassifying a lookalike as a CDI producer).
    assertFalse(SourceMetadataScannerTextLayer12.cdiProducerAnnotation(
        scanner,
        syntheticSource("import jakarta . enterprise . inject . *;\n"
            + "@interface Produces {}\nclass C {}\n"),
        "demo.C", null, "@Produces"),
        "a top-level Produces type disarms the spaced wildcard importer "
            + "(the shadow term is ws-tolerant)");
  }

  @Test
  void stripConsumersJoinDotBeforeWhitespace() {
    assertEquals("String",
        SourceMetadataScannerTextLayer02.parameterType("@a.b. Named String x"),
        "the parameter strip consumes the dot-before-whitespace name whole");
    SourceFile file = syntheticSource("class C { void m() {} }");
    List<SourceMetadataScannerState.Parameter> spaced =
        SourceMetadataScannerTextLayer19.parameters(
            file, "@jakarta. enterprise. inject. Named String service");
    assertEquals(1, spaced.size(),
        "the parameters strip consumes the joined name");
    assertEquals("String", spaced.get(0).type());
    assertEquals("service", spaced.get(0).name());
  }

  @Test
  void methodPrefixCapIsFailClosedAboveThirtyOneSameLine() throws IOException {
    StringBuilder sameLineAtCap = new StringBuilder();
    StringBuilder sameLineAboveCap = new StringBuilder();
    for (int index = 0; index < 31; index++) {
      sameLineAtCap.append("@jakarta. enterprise. inject. Inject ");
    }
    for (int index = 0; index < 32; index++) {
      sameLineAboveCap.append("@jakarta. enterprise. inject. Inject ");
    }
    String atCap = "class C {\n  " + sameLineAtCap
        + "  void m() throws Exception { }\n}\n";
    String aboveCap = "class C {\n  " + sameLineAboveCap
        + "  void m() throws Exception { }\n}\n";
    assertEquals(1, SourceMetadataScannerTextLayer13.extractMethods(
            syntheticSource(atCap), masked(atCap)).size(),
        "31 same-line ws-qualified annotations are inside METHOD's cap");
    assertEquals(0, SourceMetadataScannerTextLayer13.extractMethods(
            syntheticSource(aboveCap), masked(aboveCap)).size(),
        "32 on one line are above METHOD's cap: fail-closed (the same "
            + "anchored-prefix residual as TL11's, pinned as a sibling)");
  }

  /**
   * CodeRabbit PR #325 round-3 pins: the qualified-$ mirror theft declines;
   * the class literal consumes complete `$` identifiers and skips the
   * consumed-dot continuation while keeping later array elements
   * discoverable; `@.Broken` never disturbs the walk.
   */
  @Test
  void qualifiedDollarCaptureNeverStealsTheMirror() {
    AnnotationInfo namedMirror =
        new AnnotationInfo("jakarta.inject.Named", Map.of("value", "\"a\""));
    assertTrue(JavacFrameworkQualifierFamilies.qualifiers(
            null, "@jakarta . inject . Named$Other(\"a\")", List.of(namedMirror), false)
        .isEmpty(),
        "a qualified capture truncated at `$` never pairs with the prefix's "
            + "mirror: the site declines (the mirror is not stolen from any "
            + "later genuine occurrence)");
    assertTrue(JavacFrameworkQualifierFamilies.qualifiers(
            null, "@jakarta . inject . Named(\"a\")", List.of(namedMirror), false)
        .orElseThrow()
        .contains("Named:a"),
        "the complete-spelling control still pairs");
    // CodeRabbit PR-#325 round-4, the three boundary cases:
    assertTrue(JavacFrameworkQualifierFamilies.qualifiers(
            null, "@jakarta . inject . Named\u0000(\"a\")", List.of(namedMirror), false)
        .orElseThrow()
        .contains("Named:a"),
        "an identifier-ignorable before the arguments normalizes into the "
            + "name (CR-6 preserved: the site does NOT decline)");
    assertTrue(JavacFrameworkQualifierFamilies.qualifiers(
            null, "@jakarta . inject . Named\u0000Other(\"a\")", List.of(namedMirror), false)
        .isEmpty(),
        "an ignorable followed by a non-ignorable identifier part still "
            + "declines: the complete source name is NamedOther, a "
            + "different annotation");
  }

  @Test
  void classLiteralConsumesCompleteIdentifiersAndSkipsConsumedDots() {
    // $-identifier: the literal consumes Foo$Bar whole (no restart at Bar)
    String dollar = "Object p = java.lang.reflect.Proxy.newProxyInstance(l,\n"
        + "    new Class<?>[]{ demo . Foo$Bar . class }, h);";
    List<String> dollarNames = SourceMetadataScanner.proxyInterfaceNames(
        dollar, dollar.indexOf("newProxyInstance"));
    assertTrue(dollarNames.contains("demo.Foo$Bar"),
        "the complete $-qualified literal resolves: " + dollarNames);
    // Tight continuation dot consumed by a join tail after the bound: the
    // suffix never mints, but a LATER comma-separated element stays
    // discoverable (the skip stops at the comma).
    StringBuilder tightSuffix = new StringBuilder("a");
    for (int index = 0; index < 64; index++) {
      tightSuffix.append(" . s");
    }
    tightSuffix.append(". Foo.class, Bar.class");
    String overBound = "Object p = java.lang.reflect.Proxy.newProxyInstance(l,\n"
        + "    new Class<?>[]{ " + tightSuffix + " }, h);";
    List<String> names = SourceMetadataScanner.proxyInterfaceNames(
        overBound, overBound.indexOf("newProxyInstance"));
    assertTrue(names.stream().noneMatch(name -> name.equals("Foo")),
        "the consumed-dot continuation is skipped whole — no Foo: " + names);
    assertTrue(names.stream().noneMatch(name -> name.startsWith("a.s")),
        "the over-bound prefix never mints either: " + names);
    assertTrue(names.contains("Bar"),
        "the separate later array element stays discoverable: " + names);
    // CodeRabbit PR-#325 round-4: the continuation skip is NOT gated on
    // the name being null — an ACCEPTED literal ending `.class` mid-name
    // (the over-bound match happened to close on a `.class` join) skips
    // its suffix whole too.
    StringBuilder acceptedTruncated = new StringBuilder("a");
    for (int index = 0; index < 63; index++) {
      acceptedTruncated.append(" . s");
    }
    acceptedTruncated.append(" . class . More . class, Bar.class");
    String accepted = "Object p = java.lang.reflect.Proxy.newProxyInstance(l,\n"
        + "    new Class<?>[]{ " + acceptedTruncated + " }, h);";
    List<String> acceptedNames = SourceMetadataScanner.proxyInterfaceNames(
        accepted, accepted.indexOf("newProxyInstance"));
    assertTrue(acceptedNames.stream().noneMatch(name -> name.startsWith("a.s")),
        "the accepted-but-truncated prefix never mints: " + acceptedNames);
    assertTrue(acceptedNames.stream().noneMatch(name -> name.equals("More")),
        "the skipped suffix never mints: " + acceptedNames);
    assertTrue(acceptedNames.contains("Bar"),
        "the later comma-separated element stays discoverable: " + acceptedNames);
  }

  /**
   * CodeRabbit PR #325 round-5 (CR-17): CLASS_LITERAL and the rejected-name
   * skip consume COMPLETE Java identifiers — Unicode identifier parts
   * included. `demo . FooéBar . class` resolves whole (the ASCII `\w`
   * classes restarted INSIDE the identifier and emitted `Bar` — the bot's
   * probed gap), and the OVER-BOUND variants of both `FooéBar.class` and
   * `Foo$Bar.class` never emit their suffixes.
   */
  @Test
  void classLiteralConsumesUnicodeIdentifiersWhole() {
    // Under-bound: the Unicode identifier resolves complete.
    String unicode = "Object p = java.lang.reflect.Proxy.newProxyInstance(l,\n"
        + "    new Class<?>[]{ demo . Foo\u00e9Bar . class }, h);";
    List<String> unicodeNames = SourceMetadataScanner.proxyInterfaceNames(
        unicode, unicode.indexOf("newProxyInstance"));
    assertTrue(unicodeNames.contains("demo.Foo\u00e9Bar"),
        "the Unicode identifier resolves complete: " + unicodeNames);
    assertTrue(unicodeNames.stream().noneMatch(name -> name.equals("Bar")),
        "never a restart inside the identifier: " + unicodeNames);
    // Over-bound Unicode: the suffix never mints (the bot's requested case).
    StringBuilder overBoundUnicode = new StringBuilder("a");
    for (int index = 0; index < 64; index++) {
      overBoundUnicode.append(" . s");
    }
    overBoundUnicode.append(" . Foo\u00e9Bar.class");
    String overUnicode = "Object p = java.lang.reflect.Proxy.newProxyInstance(l,\n"
        + "    new Class<?>[]{ " + overBoundUnicode + " }, h);";
    List<String> overUnicodeNames = SourceMetadataScanner.proxyInterfaceNames(
        overUnicode, overUnicode.indexOf("newProxyInstance"));
    assertTrue(overUnicodeNames.stream().noneMatch(name -> name.equals("Bar"))
            && overUnicodeNames.stream().noneMatch(name -> name.equals("Foo\u00e9Bar"))
            && overUnicodeNames.stream().noneMatch(name -> name.startsWith("a.s")),
        "the over-bound Unicode name's suffix never mints independently: "
            + overUnicodeNames);
    // Over-bound $: the same guarantee for the dollar identifier.
    StringBuilder overBoundDollar = new StringBuilder("a");
    for (int index = 0; index < 64; index++) {
      overBoundDollar.append(" . s");
    }
    overBoundDollar.append(" . Foo$Bar.class");
    String overDollar = "Object p = java.lang.reflect.Proxy.newProxyInstance(l,\n"
        + "    new Class<?>[]{ " + overBoundDollar + " }, h);";
    List<String> overDollarNames = SourceMetadataScanner.proxyInterfaceNames(
        overDollar, overDollar.indexOf("newProxyInstance"));
    assertTrue(overDollarNames.stream().noneMatch(name -> name.equals("Bar"))
            && overDollarNames.stream().noneMatch(name -> name.equals("Foo$Bar"))
            && overDollarNames.stream().noneMatch(name -> name.startsWith("a.s")),
        "the over-bound $ name's suffix never mints independently: "
            + overDollarNames);
  }

  /**
   * CodeRabbit PR #325 round-6 (CR-19): the qualified-capture boundary
   * check reads whole CODE POINTS — a supplementary character (surrogate
   * pair) at the truncation boundary is an identifier part, so the
   * truncated qualified capture declines the whole site (the `char`
   * overloads read only the high surrogate and let
   * `@missing.Named\uD801\uDC00` mint a present `missing.Named` family).
   */
  @Test
  void supplementaryCharacterAtTheCaptureBoundaryDeclines() {
    AnnotationInfo namedMirror =
        new AnnotationInfo("jakarta.inject.Named", Map.of("value", "\"a\""));
    assertTrue(JavacFrameworkQualifierFamilies.qualifiers(
            null, "@missing.Named\uD801\uDC00", List.of(), false)
        .isEmpty(),
        "a supplementary identifier part continues the qualified name: "
            + "the truncated capture declines the site (never a present "
            + "missing.Named family)");
    assertTrue(JavacFrameworkQualifierFamilies.qualifiers(
            null, "@jakarta . inject . Named\uD801\uDC00(\"a\")",
            List.of(namedMirror), false)
        .isEmpty(),
        "the mirror-present variant declines too (the mirror is never "
            + "stolen from a later genuine occurrence)");
    assertTrue(JavacFrameworkQualifierFamilies.qualifiers(
            null, "@jakarta . inject . Named(\"a\")", List.of(namedMirror), false)
        .orElseThrow()
        .contains("Named:a"),
        "the complete-spelling control still pairs");
  }

  /**
   * CodeRabbit PR #325 round-6 (CR-20): a compact dot does not count
   * against the ws-join limit — the occurrence matcher's lead tail
   * collapses it (the ASCII and class-literal variants already did), so
   * `@a.b` + 64 ws-joins parses exactly like the all-ws spelling and the
   * CAPTURE variant's answer for the same name.
   */
  @Test
  void compactDotDoesNotCountAgainstTheWsJoinLimit() {
    StringBuilder shape = new StringBuilder("@a.b");
    for (int index = 0; index < 63; index++) {
      shape.append(" . s");
    }
    shape.append(" . Named");
    assertEquals(1, SourceMetadataScannerTextLayer09.annotationOccurrences(
            shape.toString(), "Named").size(),
        "the compact `.b` collapses into the lead tail: all 64 ws-joins "
            + "stay inside the bound (the capture variant accepts the "
            + "same name)");
    StringBuilder oneTooMany = new StringBuilder("@a.b");
    for (int index = 0; index < 64; index++) {
      oneTooMany.append(" . s");
    }
    oneTooMany.append(" . Named");
    assertEquals(List.of(), SourceMetadataScannerTextLayer09.annotationOccurrences(
            oneTooMany.toString(), "Named"),
        "65 ws-joins still decline: the budget counts ws-joins only, "
            + "compact dots are free");
  }

  @Test
  void malformedAtTokenNeverDisturbsTheWalk() {
    AnnotationInfo namedMirror =
        new AnnotationInfo("jakarta.inject.Named", Map.of("value", "\"a\""));
    // `@.Broken` alone: no textual occurrence can pair — the mirror stays
    // unconsumed and the site declines (fail-closed).
    assertTrue(JavacFrameworkQualifierFamilies.qualifiers(
            null, "@.Broken", List.of(namedMirror), false)
        .isEmpty(),
        "an `@` followed by a non-name character declines the site when a "
            + "mirror is present");
    // `@.Broken` beside a genuine occurrence: the genuine occurrence pairs
    // and the malformed token is inert (decline-safe, pre-#300 parity).
    assertTrue(JavacFrameworkQualifierFamilies.qualifiers(
            null, "@.Broken\n@Named(\"a\")", List.of(namedMirror), false)
        .orElseThrow()
        .contains("Named:a"),
        "the malformed token never disturbs a genuine pairing");
  }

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
   * class, while a legal neighbor still correlates. SIZING: 200 ws-joins
   * — 3x above the {0,64} bound, so the truncation-decline runs through
   * the full scan path. The contract's ~4000-segment probe is pinned at
   * the PATTERN level (stackSafetyBoundedJoinsComplete, 3ms): at 4000
   * the file's ADVISORY JAVAC compile needs ~4-6GB (probed: green at
   * -Xmx6g in 15s, OOM at the parallel lane's 1.5GB slot budget) — a
   * javac-lane-budget property, not a property of the regex layer under
   * test.
   */
  @Test
  @Timeout(60)
  void adversarialJoinsCompleteTheWholeScan() throws IOException {
    // CodeRabbit PR #325 fold: the fixture is DISCRIMINATING — the target
    // sits exactly at join 64 (the bound) with more joins behind it.
    // Without the post-match truncation-decline the bounded match would
    // stop at `... . ApplicationScoped`, suffix-match the scope, and mint
    // the hostile class; with the decline it mints nothing. The earlier
    // fixture (a flat run of ` . b` joins glued to `public`) pinned only
    // scan-completion.
    StringBuilder hostile = new StringBuilder("@a");
    for (int index = 0; index < 63; index++) {
      hostile.append(" . s");
    }
    hostile.append(" . ApplicationScoped"); // join 64: the truncation point
    for (int index = 0; index < 136; index++) {
      hostile.append(" . b");
    }
    hostile.append('\n');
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

  /**
   * The qualified-canonical consult's NULL-SCANNER lane declines
   * escape-bearing requesting files (fail closed, identity-preserving
   * abstention — the scanner-bearing lane resolves through the
   * consult): at
   * the predicate surface the file reads root-SHADOWED, and the
   * qualified capture takes tier 3's FULL-NAME family — never the
   * simple-key mint a false DEFINITE would ride. The escape sits
   * outside import territory (a local-variable spelling), so the
   * facts-gated view fires exactly like the blanket one; the
   * escape-free control keeps the canonical path byte-identical.
   */
  @Test
  void qualifiedCanonicalConsultDeclinesEscapeBearingFiles() {
    SourceFile escaped = syntheticSource("""
        package demo;
        class Synthetic {
          int \\u0061ux = 1;
          void m() {}
        }
        """);
    assertEquals(
        QualifiedCanonicalResolution.Verdict.UNRESOLVED,
        QualifiedCanonicalResolution
            .qualifiedCanonicalRootShadowVerdict(
                null, escaped, null, false, "jakarta.enterprise.inject.Vetoed"),
        "the DECLINE pin at the predicate surface: an escape-bearing "
            + "requesting file is treated as root-shadowed (the NULL-scanner "
            + "lane — mirror-unavailable by construction; the scanner-bearing "
            + "twin carries the consult's resolution)");
    List<String> escapedFamilies = SourceMetadataScannerTextLayer18
        .qualifierNames(escaped, "@jakarta.enterprise.inject.Vetoed void m();");
    assertEquals(List.of("jakarta.enterprise.inject.Vetoed"), escapedFamilies,
        "the escape-bearing file's qualified capture takes tier 3's "
            + "identity-preserving FULL-NAME family, never the simple-key "
            + "mint; families: " + escapedFamilies);
    SourceFile control = syntheticSource("""
        package demo;
        class Synthetic { void m() {} }
        """);
    List<String> controlFamilies = SourceMetadataScannerTextLayer18
        .qualifierNames(control, "@jakarta.enterprise.inject.Vetoed void m();");
    assertEquals(List.of("Vetoed"), controlFamilies,
        "the escape-free control keeps the simple-key family (the "
            + "canonical path byte-identical); families: " + controlFamilies);
  }

  /**
   * The RESOLUTION twin of {@code qualifiedCanonicalConsultDeclinesEscapeBearingFiles}: the same benign-escape
   * file on a SCANNER-BEARING surface — the consult lifts the
   * facts-gated decline on a mirror-clean file and the qualified
   * canonical RESOLVES (the NONE verdict), never the fail-closed
   * UNRESOLVED decline. The NULL-scanner lane keeps the decline
   * (mirror-unavailable by construction — the parent cell's pin,
   * the residual-class control).
   */
  @Test
  void qualifiedCanonicalConsultResolvesEscapeBearingFilesUnderTheMirror()
      throws IOException {
    Assumptions.assumeTrue(JavacSourceSymbolIndex.enabled());
    AnalysisContext context = quarkusContext(
        "wsqant-escape-resolves",
        java.util.Map.of("demo/Synthetic.java", """
            package demo;
            class Synthetic {
              int \\u0061ux = 1;
              void m() {}
            }
            """));
    SourceMetadataScanner scanner = new SourceMetadataScanner(context);
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Synthetic").orElseThrow();
    JavacSourceSymbolIndex mirror = JavacSourceSymbolIndex.of(context)
        .orElseThrow();
    assertTrue(mirror.compiledUnit(file.path())
            && mirror.errorCodesFor(
                file.path().toAbsolutePath().normalize()).isEmpty(),
        "compile-health premise: the mirror COMPILED the unit and it "
            + "is CLEAN — the benign escape DECODES (JLS 3.3)");
    assertEquals(
        QualifiedCanonicalResolution.Verdict.NONE,
        QualifiedCanonicalResolution.qualifiedCanonicalRootShadowVerdict(
            scanner, file, null, false, "jakarta.enterprise.inject.Vetoed"),
        "post-#409: the consult lifts the facts-gated decline on a "
            + "mirror-clean file — the qualified canonical resolves "
            + "(the NONE verdict, not shadowed)");
    assertEquals(
        QualifiedCanonicalResolution.Verdict.UNRESOLVED,
        QualifiedCanonicalResolution.qualifiedCanonicalRootShadowVerdict(
            null, file, null, false, "jakarta.enterprise.inject.Vetoed"),
        "the NULL-scanner lane never lifts — mirror-unavailable by "
            + "construction, the residual-class control");
  }

  /**
   * The tri-state verdict battery at the consult surface: the
   * PROVEN type-form member, the UNRESOLVED open-world holder, the
   * field form, and the escape decline (the identical inversion) each
   * map their own verdict — the distinction the single-boolean consult
   * could not carry. The scanner-gated shapes need a REAL scanner (a
   * null-scanner consult keeps the pre-round answer for a single-static
   * root); the fixtures ride the sibling quarkusContext builder -
   * never a parallel harness.
   */
  @Test
  void qualifiedCanonicalRootShadowVerdictBattery() throws IOException {
    String host = """
        package demo;
        import static lib.Constants.jakarta;
        class Host { }
        """;
    assertEquals(
        QualifiedCanonicalResolution.Verdict.UNRESOLVED,
        rootShadowVerdict("verdict-battery-unresolved",
            Map.of("demo/Host.java", host)),
        "the unresolved holder (the dependency-gap class) is the "
            + "open-world blindness, never a proven shadow");
    String inScanHolder = """
        package lib;
        public class Constants { public static class jakarta { } }
        """;
    assertEquals(
        QualifiedCanonicalResolution.Verdict.PROVEN_SHADOW,
        rootShadowVerdict("verdict-battery-proven", Map.of(
            "lib/Constants.java", inScanHolder,
            "demo/Host.java", host)),
        "the in-scan member type is the javac-truth shadow");
    String fieldHolder = """
        package lib;
        public class Constants { public static String jakarta = ""; }
        """;
    assertEquals(
        QualifiedCanonicalResolution.Verdict.NONE,
        rootShadowVerdict("verdict-battery-field", Map.of(
            "lib/Constants.java", fieldHolder,
            "demo/Host.java", host)),
        "the field form never binds the type context — no shadow");
    assertEquals(
        QualifiedCanonicalResolution.Verdict.NONE,
        rootShadowVerdict("verdict-battery-no-import",
            Map.of("demo/Host.java", "package demo;\nclass Host { }\n")),
        "no arm fires — the qualified spelling is canonical");
    SourceFile escaped = syntheticSource("""
        package demo;
        class Synthetic {
          int \\u0061ux = 1;
          void m() {}
        }
        """);
    // The same shape qualifiedCanonicalConsultDeclinesEscapeBearingFiles
    // pins above (the four-shape matrix keeps it for self-containment;
    // the sibling cell is the tier-3-flow pin, this the verdict pin).
    assertEquals(
        QualifiedCanonicalResolution.Verdict.UNRESOLVED,
        QualifiedCanonicalResolution.qualifiedCanonicalRootShadowVerdict(
            null, escaped, null, false, "jakarta.enterprise.inject.Vetoed"),
        "the escape decline rides the same UNRESOLVED verdict");
  }

  /**
   * The root-shadow verdict for the fixture's Host.java over a real
   * scanner, reusing the sibling quarkusContext builder verbatim.
   */
  private QualifiedCanonicalResolution.Verdict rootShadowVerdict(
      String fixtureId, Map<String, String> files) throws IOException {
    SourceMetadataScanner scanner =
        new SourceMetadataScanner(quarkusContext(fixtureId, files));
    SourceMetadataScannerState.SourceFile host = scanner.files().stream()
        .filter(file -> file.path().getFileName().toString().equals("Host.java"))
        .findFirst().orElseThrow();
    return QualifiedCanonicalResolution.qualifiedCanonicalRootShadowVerdict(
        scanner, host, null, false, "jakarta.enterprise.inject.Vetoed");
  }
}
