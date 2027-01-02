package com.projectlightpath.analysis.java;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.stream.Stream;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static com.projectlightpath.analysis.java.TargetUseValidator.VerdictClass.PROVEN;
import static com.projectlightpath.analysis.java.TargetUseValidator.VerdictClass.REJECTED_BINDING;
import static com.projectlightpath.analysis.java.TargetUseValidator.VerdictClass.REJECTED_SHAPE;
import static com.projectlightpath.analysis.java.TargetUseValidator.VerdictClass.REJECTED_VALUE_SET;
import static com.projectlightpath.analysis.java.TargetUseValidator.VerdictClass.UNPROVEN_BINDING;

/**
 * The whole-argument-list validator's verdict truth table: the named
 * discriminating cells (the g-receipts, the interaction cells, and
 * the unit-withhold/region reuses) assert the five-class verdict
 * with its reason phrase — a wrong class or an empty reason cannot
 * pass on class alone. Fixtures live under
 * {@code src/test/resources/target-matrix/<id>/} (the battery
 * convention); every cell's javac receipt rides the RECEIPTS_463
 * commit, never this file.
 */
final class TargetVerdictMatrixTest {

  @TempDir
  Path temp;

  private static Path resource(String id) {
    return Path.of("src/test/resources/target-matrix").resolve(id);
  }

  private SourceMetadataScanner scanner(String id, Path sourceRoot) {
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id(id + "-verdict")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("wildcard-428-verdict")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve(id + "-verdict/absent-classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot,
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"));
    return new SourceMetadataScanner(builder.build());
  }

  private TargetUseValidator.Verdict verdict(String id, String declaring)
      throws IOException {
    String decl = Files.readString(resource(id).resolve("Decl.java"));
    return TargetUseValidator.verdict(scanOf(id, "verdict"),
        PermitsAstIndex.parse(decl), declaring);
  }

  /**
   * Copies the fixture's sources into a per-lane scratch root and
   * builds the scanner — the shared harness of both lanes (the
   * binding test's probe() shape).
   */
  private SourceMetadataScanner scanOf(String id, String lane)
      throws IOException {
    Path sourceRoot = temp.resolve(id + "-" + lane + "/src/main/java");
    try (Stream<Path> walk = Files.walk(resource(id))) {
      walk.filter(f -> f.toString().endsWith(".java")).forEach(f -> {
        try {
          Path dest = sourceRoot.resolve(resource(id).relativize(f));
          Files.createDirectories(dest.getParent());
          Files.copy(f, dest, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
          throw new UncheckedIOException(e);
        }
      });
    }
    return scanner(id, sourceRoot);
  }

  private static void assertVerdict(String id,
      TargetUseValidator.VerdictClass expected, String phrase,
      TargetUseValidator.Verdict verdict) {
    Assertions.assertEquals(expected, verdict.clazz(),
        id + ": expected verdict " + expected);
    Assertions.assertTrue(
        verdict.reason() != null && verdict.reason().contains(phrase),
        id + ": reason must contain \"" + phrase + "\" but was "
            + verdict.reason());
  }

  // ------------------------------------------------------------------
  // The 14 named cells (PLAN-463 §3; the g-receipts, the
  // interaction cells, and the unit-withhold/region reuses).
  // ------------------------------------------------------------------

  /** N6 (g05): a mixed-type argument list is ill-formed — REJECTED-SHAPE, never a value-set claim. */
  @Test
  void g05MixedTypeListIsRejectedShape() throws IOException {
    assertVerdict("g05",
        TargetUseValidator.VerdictClass.REJECTED_SHAPE, "mixed-type",
        verdict("g05", "p.Mark"));
  }

  /** N7 (g06): a nested array element is ill-formed — REJECTED-SHAPE. */
  @Test
  void g06NestedArrayIsRejectedShape() throws IOException {
    assertVerdict("g06",
        TargetUseValidator.VerdictClass.REJECTED_SHAPE, "nested array",
        verdict("g06", "p.Mark"));
  }

  /** N8 (g09): an element name other than `value` is ill-formed — REJECTED-SHAPE. */
  @Test
  void g09UnknownElementNameIsRejectedShape() throws IOException {
    assertVerdict("g09",
        TargetUseValidator.VerdictClass.REJECTED_SHAPE,
        "unknown element name", verdict("g09", "p.Mark"));
  }

  /** N9 (g14): a `new` expression in the annotation value — REJECTED-SHAPE (JLS 9.7.1, never the crash). */
  @Test
  void g14NewExpressionIsRejectedShape() throws IOException {
    assertVerdict("g14",
        TargetUseValidator.VerdictClass.REJECTED_SHAPE, "'new'",
        verdict("g14", "p.Mark"));
  }

  /** N10 (g18): a duplicate @Target is ill-formed — REJECTED-SHAPE. */
  @Test
  void g18DuplicateTargetIsRejectedShape() throws IOException {
    assertVerdict("g18",
        TargetUseValidator.VerdictClass.REJECTED_SHAPE,
        "duplicate @Target", verdict("g18", "p.Mark"));
  }

  /** g20: duplicate resolved elements — REJECTED-SHAPE (`repeated annotation target`). */
  @Test
  void g20DuplicateElementsAreRejectedShape() throws IOException {
    assertVerdict("g20",
        TargetUseValidator.VerdictClass.REJECTED_SHAPE,
        "repeated annotation target", verdict("g20", "p.Mark"));
  }

  /** N14 (g15): a parenthesized element is transparent — PROVEN, never a false retain. */
  @Test
  void g15ParenthesizedElementIsProven() throws IOException {
    assertVerdict("g15", TargetUseValidator.VerdictClass.PROVEN,
        "TYPE_USE-proven", verdict("g15", "p.Mark"));
  }

  /** g21: a repeated element NAME (`value = TYPE_USE, value = FIELD`) — REJECTED-SHAPE. */
  @Test
  void g21RepeatedElementNameIsRejectedShape() throws IOException {
    assertVerdict("g21",
        TargetUseValidator.VerdictClass.REJECTED_SHAPE,
        "a repeated element name", verdict("g21", "p.Mark"));
  }

  /** vr1: a bare-later element captured by an enclosing field — REJECTED-BINDING (decided not-real), never a false PROVEN. */
  @Test
  void vr1BareLaterElementFieldAliasIsRejectedBinding()
      throws IOException {
    assertVerdict("vr1",
        TargetUseValidator.VerdictClass.REJECTED_BINDING,
        "decided not-real", verdict("vr1", "p.Holder.Mark"));
  }

  /** vr2: a qualified non-first element resolves through its own qualifier — PROVEN, never a false reject. */
  @Test
  void vr2QualifiedNonFirstElementIsProven() throws IOException {
    assertVerdict("vr2", TargetUseValidator.VerdictClass.PROVEN,
        "TYPE_USE-proven", verdict("vr2", "p.Mark"));
  }

  /** vr3: a positional-×-named mix (implicit `value` twice) — REJECTED-SHAPE. */
  @Test
  void vr3PositionalNamedMixIsRejectedShape() throws IOException {
    assertVerdict("vr3",
        TargetUseValidator.VerdictClass.REJECTED_SHAPE,
        "a repeated element name", verdict("vr3", "p.Mark"));
  }

  /**
   * vr4: a real {@code @Target} beside a WALKED namesake decoy
   * ({@code @p2.Target}, decided not-real) — legal Java (javac exit 0;
   * applicability is the real Target's alone), so the verdict is the
   * real use's PROVEN, never a false g18 duplicate reject. Pins the
   * binding-keyed duplicate count (the false-DEFINITE fix, OCR round 5).
   */
  @Test
  void vr4RealTargetBesideWalkedNamesakeIsProven() throws IOException {
    assertVerdict("vr4", TargetUseValidator.VerdictClass.PROVEN,
        "TYPE_USE-proven", verdict("vr4", "p.Mark"));
  }

  /**
   * vr5: a real {@code @Target} beside an UNQUALIFIED namesake decoy
   * resolved through an unwalked on-demand import ({@code import p3.*;}
   * — the t09 family): the decoy's supply is unestablishable, so the
   * fact's uniqueness withholds — UNPROVEN-BINDING, the abstain
   * discipline (javac exit 0 with p3 on the classpath: the decoy is
   * p3.Target, never a second real Target — the scan-vs-javac
   * divergence class).
   */
  @Test
  void vr5RealTargetBesideUnwalkedNamesakeWithholds() throws IOException {
    assertVerdict("vr5",
        TargetUseValidator.VerdictClass.UNPROVEN_BINDING,
        "unestablishable", verdict("vr5", "p.Mark"));
  }

  /** cr11: the real qualified Target + the real MODULE member, no TYPE_USE — REJECTED-VALUE-SET. */
  @Test
  void cr11RealNonTypeUseConstantIsRejectedValueSet()
      throws IOException {
    assertVerdict("cr11",
        TargetUseValidator.VerdictClass.REJECTED_VALUE_SET,
        "no TYPE_USE", verdict("cr11", "p.Mark"));
  }

  /** cr12: an error-sentinel import withholds the whole fact — UNPROVEN-BINDING, never decided. */
  @Test
  void cr12SentinelImportIsUnprovenBinding() throws IOException {
    assertVerdict("cr12",
        TargetUseValidator.VerdictClass.UNPROVEN_BINDING,
        "error-sentinel", verdict("cr12", "p.Mark"));
  }

  /** cr30: a degraded parse withholds the whole fact — UNPROVEN-BINDING, never decided-absent. */
  @Test
  void cr30DegradedParseIsUnprovenBinding() throws IOException {
    assertVerdict("cr30",
        TargetUseValidator.VerdictClass.UNPROVEN_BINDING, "degraded",
        verdict("cr30", "p.Mark"));
  }

  /**
   * The per-scanner memoization (the DD's retain rule's "memoized
   * per scanner"), pinned in BOTH directions: a repeat call with the
   * SAME (scanner, unit, declaringInterface) returns the MEMOIZED
   * verdict — identity-equal, never a re-adjudication — while a
   * different declaringInterface over the SAME unit (a04's two uses:
   * p.Mark and the decoy p.Target) and a different scanner over the
   * same key each yield an INDEPENDENTLY adjudicated verdict, never a
   * cross-key or cross-scanner collision (the memo key discriminates —
   * OCR round 4, the one-directional-pin finding).
   */
  @Test
  void verdictIsMemoizedPerScanner() throws IOException {
    SourceMetadataScanner scan = scanOf("t03", "memo");
    PermitsAstIndex.UnitFacts unit = PermitsAstIndex.parse(
        Files.readString(resource("t03").resolve("Decl.java")));
    TargetUseValidator.Verdict first =
        TargetUseValidator.verdict(scan, unit, "p.Mark");
    Assertions.assertSame(first,
        TargetUseValidator.verdict(scan, unit, "p.Mark"),
        "the second call returns the memoized verdict");

    PermitsAstIndex.UnitFacts twoKeyUnit = PermitsAstIndex.parse(
        Files.readString(resource("a04").resolve("Decl.java")));
    SourceMetadataScanner twoKeyScan = scanOf("a04", "memo-key");
    TargetUseValidator.Verdict mark =
        TargetUseValidator.verdict(twoKeyScan, twoKeyUnit, "p.Mark");
    TargetUseValidator.Verdict decoyTarget =
        TargetUseValidator.verdict(twoKeyScan, twoKeyUnit, "p.Target");
    Assertions.assertNotSame(mark, decoyTarget,
        "a different declaringInterface adjudicates independently");
    Assertions.assertEquals(
        TargetUseValidator.VerdictClass.REJECTED_BINDING, mark.clazz());
    Assertions.assertEquals(
        TargetUseValidator.VerdictClass.PROVEN, decoyTarget.clazz());

    SourceMetadataScanner otherScan = scanOf("t03", "memo-other");
    Assertions.assertNotSame(first,
        TargetUseValidator.verdict(otherScan, unit, "p.Mark"),
        "a different scanner adjudicates independently");
  }

  // ------------------------------------------------------------------
  // The 21 agreeing rows (the g/a remainder, PLAN-463 §3).
  // ------------------------------------------------------------------

  /**
   * One agreeing row: {@code id|class|reason} — the expected-verdict
   * table, its provenance the ruled §2.2b/§2.4 rows (a javac receipt
   * per row rides RECEIPTS_463; a02/a05's Use.java receipts are
   * declaration-position compile successes, out-of-entry-lane — the
   * Decl-side verdict is asserted, the receipt does not witness it).
   */
  @ParameterizedTest(name = "{0}")
  @MethodSource("agreeingRows")
  void agreeingPin(String id, TargetUseValidator.VerdictClass expected,
      String phrase) throws IOException {
    assertVerdict(id, expected, phrase, verdict(id, "p.Mark"));
  }

  static Stream<Arguments> agreeingRows() {
    return Stream.of(
        Arguments.of("g02", PROVEN, "TYPE_USE-proven"),
        Arguments.of("g03", PROVEN, "TYPE_USE-proven"),
        Arguments.of("g04", REJECTED_VALUE_SET, "no TYPE_USE"),
        Arguments.of("g07", REJECTED_VALUE_SET, "no TYPE_USE"),
        Arguments.of("g08", PROVEN, "TYPE_USE-proven"),
        Arguments.of("g10", REJECTED_SHAPE, "a literal element"),
        Arguments.of("g11", REJECTED_SHAPE, "a literal element"),
        Arguments.of("g12", REJECTED_SHAPE, "a class-literal element"),
        Arguments.of("g13", REJECTED_SHAPE, "'new'"),
        Arguments.of("g17", REJECTED_SHAPE,
            "a conditional expression element"),
        Arguments.of("g19", PROVEN, "TYPE_USE-proven"),
        Arguments.of("a01", PROVEN, "TYPE_USE-proven"),
        Arguments.of("a02", PROVEN, "TYPE_USE-proven"),
        Arguments.of("a03a", PROVEN, "TYPE_USE-proven"),
        Arguments.of("a03b", PROVEN, "TYPE_USE-proven"),
        Arguments.of("a04", REJECTED_BINDING, "decided not-real"),
        Arguments.of("a05", REJECTED_VALUE_SET, "no TYPE_USE"),
        Arguments.of("a06", REJECTED_VALUE_SET, "no TYPE_USE"),
        Arguments.of("a07", REJECTED_BINDING, "no @Target fact"),
        Arguments.of("a08", REJECTED_BINDING, "no @Target fact"),
        Arguments.of("a09", PROVEN, "TYPE_USE-proven"));
  }

  // ------------------------------------------------------------------
  // The derived-verdict lane over the binding fixtures (the on-disk
  // census, PLAN-463 §0.4/§3): one verdict line per t/e/m cell. The
  // expected-verdict table is DERIVED per cell from the pinned
  // binding outcomes (TargetBindingMatrixTest's CONTRACT) plus the
  // fixture source — provenance on the non-obvious cells only, per
  // the owner's SLIM ruling; every displaced receipt rides the
  // RED/GREEN_463_2b commit message.
  // ------------------------------------------------------------------

  /**
   * One census row: {@code id|class|reason phrase}. t09 asserts
   * UNPROVEN-BINDING — the sole scan-vs-javac divergence cell (its
   * javac receipt: with the classpath-only p3.Target, `import p3.*;`
   * makes javac reject at the use site, but the external on-demand
   * package's contents are unestablishable from the source scan).
   */
  @ParameterizedTest(name = "{0}")
  @MethodSource("derivedRows")
  void derivedVerdictPin(String id, String declaring,
      TargetUseValidator.VerdictClass expected, String phrase)
      throws IOException {
    PermitsAstIndex.UnitFacts unit = PermitsAstIndex.parse(
        Files.readString(resource(id).resolve("Decl.java")));
    SourceMetadataScanner scan = scanOf(id, "derived");
    String declaringName = declaring;
    if (declaringName == null) {
      Assertions.assertEquals(1, unit.scope().targetUses().size(),
          id + ": the census lane adjudicates the single-use"
              + " fixtures");
      declaringName =
          unit.scope().targetUses().get(0).declaringInterface();
    }
    assertVerdict(id, expected, phrase,
        TargetUseValidator.verdict(scan, unit, declaringName));
  }

  static Stream<Arguments> derivedRows() {
    return Stream.of(
        // PROVEN — every binding real with a TYPE_USE element.
        Arguments.of("t03", null, PROVEN, "TYPE_USE-proven"),
        Arguments.of("t07", null, PROVEN, "TYPE_USE-proven"),
        Arguments.of("t11", null, PROVEN, "TYPE_USE-proven"),
        Arguments.of("t12", null, PROVEN, "TYPE_USE-proven"),
        Arguments.of("t13", null, PROVEN, "TYPE_USE-proven"),
        Arguments.of("t14", null, PROVEN, "TYPE_USE-proven"),
        Arguments.of("t16", null, PROVEN, "TYPE_USE-proven"),
        Arguments.of("t19", null, PROVEN, "TYPE_USE-proven"),
        Arguments.of("t24", null, PROVEN, "TYPE_USE-proven"),
        Arguments.of("t25", null, PROVEN, "TYPE_USE-proven"),
        Arguments.of("t31", null, PROVEN, "TYPE_USE-proven"),
        Arguments.of("t33", null, PROVEN, "TYPE_USE-proven"),
        Arguments.of("t34", null, PROVEN, "TYPE_USE-proven"),
        Arguments.of("t35", null, PROVEN, "TYPE_USE-proven"),
        Arguments.of("m01", null, PROVEN, "TYPE_USE-proven"),
        Arguments.of("m03", null, PROVEN, "TYPE_USE-proven"),
        Arguments.of("m07", null, PROVEN, "TYPE_USE-proven"),
        Arguments.of("m10", null, PROVEN, "TYPE_USE-proven"),
        Arguments.of("m11", null, PROVEN, "TYPE_USE-proven"),
        Arguments.of("m12", null, PROVEN, "TYPE_USE-proven"),
        Arguments.of("m13", null, PROVEN, "TYPE_USE-proven"),
        Arguments.of("m16", null, PROVEN, "TYPE_USE-proven"),
        Arguments.of("m17", null, PROVEN, "TYPE_USE-proven"),
        Arguments.of("m21", null, PROVEN, "TYPE_USE-proven"),
        Arguments.of("e06", null, PROVEN, "TYPE_USE-proven"),
        Arguments.of("e17", null, PROVEN, "TYPE_USE-proven"),
        // UNPROVEN-BINDING — the unestablishable-supply lane.
        Arguments.of("t09", null, UNPROVEN_BINDING, "unestablishable"),
        Arguments.of("t30", null, UNPROVEN_BINDING, "unestablishable"),
        Arguments.of("m22", null, UNPROVEN_BINDING, "unestablishable"),
        // REJECTED-BINDING — the Target/member decided not-real.
        Arguments.of("e02", null, REJECTED_BINDING, "decided not-real"),
        Arguments.of("e02b", null, REJECTED_BINDING, "decided not-real"),
        Arguments.of("e03", null, REJECTED_BINDING, "decided not-real"),
        Arguments.of("e04", null, REJECTED_BINDING, "decided not-real"),
        Arguments.of("e08", null, REJECTED_BINDING, "decided not-real"),
        Arguments.of("e09", null, REJECTED_BINDING, "decided not-real"),
        Arguments.of("e10", null, REJECTED_BINDING, "decided not-real"),
        Arguments.of("e13", null, REJECTED_BINDING, "decided not-real"),
        Arguments.of("e18", null, REJECTED_BINDING, "decided not-real"),
        Arguments.of("m02", null, REJECTED_BINDING, "decided not-real"),
        Arguments.of("m04", null, REJECTED_BINDING, "decided not-real"),
        Arguments.of("m08", null, REJECTED_BINDING, "decided not-real"),
        Arguments.of("m09", null, REJECTED_BINDING, "decided not-real"),
        Arguments.of("m14", null, REJECTED_BINDING, "decided not-real"),
        Arguments.of("m15", null, REJECTED_BINDING, "decided not-real"),
        Arguments.of("m18", null, REJECTED_BINDING, "decided not-real"),
        Arguments.of("t01", null, REJECTED_BINDING, "decided not-real"),
        Arguments.of("t02", null, REJECTED_BINDING, "decided not-real"),
        Arguments.of("t04", null, REJECTED_BINDING, "decided not-real"),
        Arguments.of("t05", null, REJECTED_BINDING, "decided not-real"),
        Arguments.of("t06a", null, REJECTED_BINDING, "decided not-real"),
        Arguments.of("t06b", null, REJECTED_BINDING, "decided not-real"),
        Arguments.of("t08a", null, REJECTED_BINDING, "decided not-real"),
        Arguments.of("t17", null, REJECTED_BINDING, "decided not-real"),
        Arguments.of("t18", null, REJECTED_BINDING, "decided not-real"),
        Arguments.of("t20", null, REJECTED_BINDING, "decided not-real"),
        Arguments.of("t21", null, REJECTED_BINDING, "decided not-real"),
        Arguments.of("t22", null, REJECTED_BINDING, "decided not-real"),
        Arguments.of("t23", null, REJECTED_BINDING, "decided not-real"),
        Arguments.of("t26", null, REJECTED_BINDING, "decided not-real"),
        Arguments.of("t27", null, REJECTED_BINDING, "decided not-real"),
        Arguments.of("t28", null, REJECTED_BINDING, "decided not-real"),
        Arguments.of("t29", null, REJECTED_BINDING, "decided not-real"),
        // REJECTED-BINDING — decided-absent (no claimant anywhere, or
        // a qualifier/member namespace that declares no binding).
        Arguments.of("e07", null, REJECTED_BINDING, "decided-absent"),
        Arguments.of("e11", null, REJECTED_BINDING, "decided-absent"),
        Arguments.of("e12", null, REJECTED_BINDING, "decided-absent"),
        Arguments.of("e14", null, REJECTED_BINDING, "decided-absent"),
        Arguments.of("m05", null, REJECTED_BINDING, "decided-absent"),
        Arguments.of("m20", null, REJECTED_BINDING, "decided-absent"),
        Arguments.of("m23", null, REJECTED_BINDING, "decided-absent"),
        Arguments.of("t10", null, REJECTED_BINDING, "decided-absent"),
        Arguments.of("t36", null, REJECTED_BINDING, "decided-absent"),
        Arguments.of("t37", null, REJECTED_BINDING, "decided-absent"),
        // REJECTED-BINDING — scan-decidable ambiguity.
        Arguments.of("t08b", null, REJECTED_BINDING,
            "scan-decidably ambiguous"),
        Arguments.of("t15", null, REJECTED_BINDING,
            "scan-decidably ambiguous"),
        Arguments.of("e09b", null, REJECTED_BINDING,
            "scan-decidably ambiguous"),
        Arguments.of("m06", null, REJECTED_BINDING,
            "scan-decidably ambiguous"),
        // REJECTED-BINDING — the no-fact shape (a @MyTarget-only
        // unit mints no use).
        // t32's row names p.Mark explicitly: a @MyTarget-only unit
        // mints ZERO uses, and that emptiness IS the pin.
        Arguments.of("t32", "p.Mark", REJECTED_BINDING,
            "no @Target fact"));
  }
}
