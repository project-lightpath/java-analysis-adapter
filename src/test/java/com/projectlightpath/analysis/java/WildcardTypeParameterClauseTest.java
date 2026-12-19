package com.projectlightpath.analysis.java;

import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.assertRoutePaths;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.routeAbstentionCode;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.routes;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.write;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Issue #319 — the T-4 acceptance cells of rung 2b (PLAN-319 §3): the
 * TYPE-PARAMETER clause machinery. An in-scope TYPE PARAMETER named
 * like the annotation makes the site javac-error-typed (a type
 * variable is not an annotation type — the P-tp probe receipt) ⇒
 * UNPROVABLE with the marker, never a member shadow and never the
 * single-type arm's PROVEN; a clause that cannot be parsed COMPLETELY
 * collects an abstention that degrades only the PROVEN exits (the
 * M-1 sentinel mapping: no clause ⇒ empty; failed parse ⇒ abstain —
 * the two never conflate). The method arm anchors through the shared
 * {@link JavacTypeParameterClause} (the no-arg anchor for the blank
 * parameter text, the leading-annotation skip, the same-name overload
 * discipline); the owner-chain arm parses each containment level's
 * class clause and is scope-blind at class headers (unlike rung 4's
 * JDK-4901280 skip — the P-2b-scope receipt).
 *
 * <p>Every cell is deterministic and fires under any user.
 */
final class WildcardTypeParameterClauseTest {

  @TempDir
  Path temp;

  private static final String CALLEE = "demo.Usage#h";

  /** The standard wildcard-route fixture: /api class, /items method. */
  private String usage(String methodDeclaration) {
    return "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  " + methodDeclaration + "\n"
        + "}\n";
  }

  /** The standard fixture with the canonical single-type import added. */
  private String usageWithImport(String methodDeclaration) {
    return "package demo;\n"
        + "import jakarta.ws.rs.Path;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  " + methodDeclaration + "\n"
        + "}\n";
  }

  private static final String STANDARD_METHOD =
      "@Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
          + " { return r; }";

  private Path root(String name) {
    return temp.resolve(name + "/src/main/java");
  }

  private SemanticCallFacts scan(String id, Path sourceRoot) {
    return WildcardTestHarness.scan(id, sourceRoot, temp);
  }

  // ------------------------------------------------------------------
  // Cells 1-4: the method arm (the occurrence's own clause).
  // ------------------------------------------------------------------

  /**
   * Cell 1: a method type parameter named like the annotation ⇒ the
   * site is javac-error-typed ⇒ UNPROVABLE with the marker. The
   * SEAM is the discriminating channel: the route-level observable
   * is dominated by the javac mirror lane's error-recovered binding
   * (the registered parent-#264 residual, PLAN-319 §6 — the P10
   * class), identical on main and T-4.
   */
  @Test
  void methodClauseTypeParameterNamesakeAbstainsWithMarker()
      throws IOException {
    Path root = root("method-clause");
    write(root, "demo/Usage.java",
        usageWithImport(
            "@Path(\"/items\") @jakarta.ws.rs.GET"
                + " public <Path> String h(String r) { return r; }"));
    WildcardBindingResolution.Adjudication adjudication =
        seamWithMethod("method-clause", root, "demo.Usage", "h",
            "String", "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "a type-parameter namesake makes the site error-typed (P-tp):"
            + " the marker rides, the trusted value never surfaces");
    Assertions.assertTrue(adjudication.reasons().isEmpty(),
        "a shape abstention under a healthy universe is not a gap");
  }

  /**
   * Cell 2 (R2-1): the no-arg anchor — a clause-bearing method with
   * EMPTY parameter text locates its declarator through the
   * name-verified {@code "()" } token; the body call {@code h()}
   * never wins the anchor; {@code h ()} whitespace is tolerated.
   */
  @Test
  void noArgMethodClauseNamesakeAnchors() throws IOException {
    Path root = root("no-arg-anchor");
    write(root, "demo/Usage.java",
        usageWithImport(
            "@Path(\"/items\") @jakarta.ws.rs.GET"
                + " public <Path> String h () { return h(); }"));
    WildcardBindingResolution.Adjudication adjudication =
        seamWithMethod("no-arg-anchor", root, "demo.Usage", "h",
            "", "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the no-arg anchor binds the DECLARATOR's clause (the body"
            + " call never wins); the namesake abstains with the marker");
    // The ADAPTER-level pins (the CodeRabbit round 2): the ladder
    // verdict alone cannot detect an anchor-missing parser (its
    // unparsed() abstains identically).
    SourceMetadataScanner scanner = WildcardTestHarness.scanner(
        "no-arg-anchor", root, temp);
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Usage").orElseThrow();
    SourceMetadataScannerState.MethodInfo method =
        SourceMetadataScannerTextLayer13.methods(file).stream()
            .filter(candidate -> candidate.name().equals("h"))
            .findFirst().orElseThrow();
    JavacTypeParameterClause clause = JavacTypeParameterClause
        .parseNoArgument(
            SourceMetadataScannerFileExtracts.of(file).literalMaskedSource(),
            method, method.name());
    Assertions.assertFalse(clause.abstain(),
        "the no-arg anchor PARSES the declarator's clause");
    Assertions.assertEquals(Set.of("Path"), clause.names(),
        "the parsed clause is the declarator's own <Path>");
  }

  /**
   * Cell 3 (R2-8): the same-name overload pair — the clause binds the
   * FIRST overload's site only (the parameter-list anchor verifies
   * the method's own name; a window scan would misanchor). The
   * clause-bearing overload's site abstains with the marker; the
   * clause-less overload keeps the arm's PROVEN (the GUARD half).
   */
  @Test
  void sameNameOverloadPairAnchorsItsOwnClause() throws IOException {
    Path root = root("overload-pair");
    write(root, "demo/Usage.java",
        usageWithImport(
            "@Path(\"/items\") @jakarta.ws.rs.GET"
                + " public <Path> String h(String r) { return r; }\n"
                + "  @Path(\"/other\") @jakarta.ws.rs.GET"
                + " public String h(int r) { return null; }"));
    WildcardBindingResolution.Adjudication clauseBearing =
        seamWithMethod("overload-pair", root, "demo.Usage", "h",
            "String", "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        clauseBearing.verdict(),
        "the clause-bearing overload's site abstains with the marker"
            + " (RED on main: the arm's PROVEN trusts it)");
    WildcardBindingResolution.Adjudication clauseless =
        seamWithMethod("overload-pair", root, "demo.Usage", "h",
            "int", "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        clauseless.verdict(),
        "the clause-less overload is namesake-free: the arm's PROVEN"
            + " stands (the anchor binds each overload's own"
            + " declarator)");
  }

  /**
   * Cell 4 (R4-16/B′ + R7-7): the no-arg anchor must not bind INSIDE
   * a leading annotation — {@code @meta.findAll()} before the
   * declarator — and the blank parameter text ({@code findAll( )})
   * dispatches to the dedicated anchor.
   */
  @Test
  void leadingAnnotationDoesNotWinTheNoArgAnchor() throws IOException {
    Path root = root("leading-annotation");
    write(root, "demo/Usage.java",
        usageWithImport(
            "@Path(\"/items\") @meta.findAll() @jakarta.ws.rs.GET"
                + " public <Path> String findAll( ) { return \"x\"; }"));
    WildcardBindingResolution.Adjudication adjudication =
        seamWithMethod("leading-annotation", root, "demo.Usage",
            "findAll", "", "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the anchor skips the annotation's findAll() and binds the"
            + " declarator: the clause namesake abstains with the marker");
    // The ADAPTER-level pins (the CodeRabbit round on #343): the
    // ladder verdict alone cannot detect an annotation-anchor parser
    // (its unparseable prefix abstains identically) — assert the
    // parser bound the DECLARATOR's clause, and pin the R7-7
    // whitespace-only parameter dispatch.
    SourceMetadataScanner scanner = WildcardTestHarness.scanner(
        "leading-annotation", root, temp);
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Usage").orElseThrow();
    SourceMetadataScannerState.MethodInfo method =
        SourceMetadataScannerTextLayer13.methods(file).stream()
            .filter(candidate -> candidate.name().equals("findAll"))
            .findFirst().orElseThrow();
    Assertions.assertTrue(method.parameters().isBlank(),
        "the whitespace-only parameter text is the no-argument shape"
            + " (the R7-7 dispatch)");
    JavacTypeParameterClause clause = JavacTypeParameterClause
        .parseNoArgument(
            SourceMetadataScannerFileExtracts.of(file).literalMaskedSource(),
            method, method.name());
    Assertions.assertFalse(clause.abstain(),
        "the anchor binds the declarator, never the annotation: the"
            + " clause PARSES");
    Assertions.assertTrue(clause.names().contains("Path"),
        "the parsed clause is the declarator's own <Path>");
  }

  // ------------------------------------------------------------------
  // Cells 5-6: the owner-chain arm and the R22 fixtures.
  // ------------------------------------------------------------------

  /**
   * Cell 5: a CLASS type parameter named like the annotation ⇒ the
   * owner-chain arm answers NAMESAKE ⇒ the marker (RED on main: the
   * arm's PROVEN trusts the value).
   */
  @Test
  void classClauseTypeParameterNamesake() throws IOException {
    Path root = root("class-clause");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public class Usage<T, Path> {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication adjudication =
        seamWithMethod("class-clause", root, "demo.Usage", "h",
            "String", "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the owner chain's class clause is in scope at the body"
            + " occurrence (P-2b-scope): the namesake abstains with"
            + " the marker");
  }

  /**
   * Cell 6 (R22 + #347): the valid TYPE_PARAMETER {@code @Mark}
   * fixtures — the bare {@code <@Mark Path>} strips and parses
   * (NAMESAKE ⇒ marker); the nonmatching {@code <@Mark T>} parses
   * CLEAR (the arm's PROVEN stands); the argument-carrying
   * {@code <@Mark(1 < 2) T>} strips through the BALANCED-argument
   * scan (#347's sanctioned flip of the former abstention arm) ⇒
   * CLEAR ⇒ the arm's PROVEN stands (javac accepts the shape — the
   * P-tp receipt; the adapter-level abstention discrimination and
   * the fail-closed unbalanced family are pinned by
   * {@link #annotatedClauseStripBoundaryFamily}).
   */
  @Test
  void annotatedTypeParameterParses() throws IOException {
    String markDeclaration =
        "  @java.lang.annotation.Target("
            + "java.lang.annotation.ElementType.TYPE_PARAMETER)"
            + " @interface Mark { boolean value() default true; }\n";
    // The NAMESAKE arm (the CodeRabbit round on #343's split): the
    // matching <@Mark Path> hits the 2b NAMESAKE early return —
    // asserted AS the namesake verdict, never as abstention evidence.
    Path parseRoot = root("annotated-tparam");
    write(parseRoot, "demo/Usage.java",
        usageWithImport(
            "@Path(\"/items\") @jakarta.ws.rs.GET"
                + " public <@Mark Path> String h(String r) { return r; }\n"
                + markDeclaration));
    WildcardBindingResolution.Adjudication parsed =
        seamWithMethod("annotated-tparam", parseRoot, "demo.Usage", "h",
            "String", "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        parsed.verdict(),
        "the annotated type parameter's clause parses (the strip):"
            + " NAMESAKE ⇒ marker");

    // The NONMATCHING T arms (the round's fix): the abstention is
    // discriminated only when the namesake cannot mask it —
    // <@Mark T> parses ⇒ CLEAR ⇒ the arm's PROVEN stands;
    // <@Mark(1 < 2) T> parses through the BALANCED-argument strip
    // (#347's sanctioned flip of the former abstention arm) ⇒ CLEAR
    // ⇒ the arm's PROVEN stands — a parser that still abstains on
    // the argument-carrying shape fails this cell (the fail-closed
    // boundary is pinned by the unbalanced family in
    // annotatedClauseStripBoundaryFamily).
    Path clearRoot = root("annotated-tparam-clear");
    write(clearRoot, "demo/Usage.java",
        usageWithImport(
            "@Path(\"/items\") @jakarta.ws.rs.GET"
                + " public <@Mark T> String h(String r) { return r; }\n"
                + markDeclaration));
    WildcardBindingResolution.Adjudication clear =
        seamWithMethod("annotated-tparam-clear", clearRoot,
            "demo.Usage", "h", "String", "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        clear.verdict(),
        "the bare annotated type parameter strips and parses: the"
            + " clause is CLEAR (no namesake) and the arm's PROVEN"
            + " stands — a parser that abstains on <@Mark T> fails"
            + " this cell");

    Path argumentRoot = root("annotated-tparam-argument");
    write(argumentRoot, "demo/Usage.java",
        usageWithImport(
            "@Path(\"/items\") @jakarta.ws.rs.GET"
                + " public <@Mark(1 < 2) T> String h(String r)"
                + " { return r; }\n"
                + markDeclaration));
    WildcardBindingResolution.Adjudication argumentCarrying =
        seamWithMethod("annotated-tparam-argument", argumentRoot,
            "demo.Usage", "h", "String", "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        argumentCarrying.verdict(),
        "the argument-carrying annotation strips through the"
            + " BALANCED-argument scan (#347): the clause parses"
            + " CLEAR and the arm's PROVEN stands — javac accepts the"
            + " shape (the P-tp receipt), so a parser that abstains"
            + " on <@Mark(1 < 2) T> over-declines and fails this"
            + " cell");
  }

  /**
   * Cell 6b (the CodeRabbit round on #343): a literal- or
   * comment-bearing parameter list must still anchor the clause
   * header against the MASKED source — the raw fragment never
   * matches, the header is null, and a clause-LESS method collects a
   * spurious 2b abstention (an unnecessary marker over a
   * canonical-bound site). All three boundary shapes: the literal at
   * the fragment START edge, a comment inside the fragment, and the
   * literal at the END edge.
   */
  @Test
  void literalBearingParameterListAnchorsTheClauseHeader()
      throws IOException {
    // The literal at the fragment START edge (the bot's own shape).
    Path literalRoot = root("literal-parameters");
    write(literalRoot, "demo/Usage.java",
        usageWithImport(
            "@Path(\"/items\") @jakarta.ws.rs.GET"
                + " public String h(@jakarta.ws.rs.QueryParam(\"q\") String q)"
                + " { return q; }"));
    WildcardBindingResolution.Adjudication literal =
        seamWithMethod("literal-parameters", literalRoot, "demo.Usage",
            "h", "String q", "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        literal.verdict(),
        "the literal-bearing parameter list anchors the header: the"
            + " clause-less method is CLEAR and the arm's PROVEN"
            + " stands — a raw-fragment anchor would abstain"
            + " spuriously");

    // A comment inside the fragment (the plan-review fold: the
    // literal masker alone does not remove it).
    Path commentRoot = root("comment-parameters");
    write(commentRoot, "demo/Usage.java",
        usageWithImport(
            "@Path(\"/items\") @jakarta.ws.rs.GET"
                + " public String h(/* q */ String x) { return x; }"));
    WildcardBindingResolution.Adjudication comment =
        seamWithMethod("comment-parameters", commentRoot, "demo.Usage",
            "h", "String x", "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        comment.verdict(),
        "the comment-bearing parameter list anchors the header (the"
            + " fragment's own stripComments+literalMask pipeline)");

    // The literal at the fragment END edge.
    Path endLiteralRoot = root("end-literal-parameters");
    write(endLiteralRoot, "demo/Usage.java",
        usageWithImport(
            "@Path(\"/items\") @jakarta.ws.rs.GET"
                + " public String h(String q,"
                + " @jakarta.ws.rs.DefaultValue(\"x\") String y)"
                + " { return q + y; }"));
    WildcardBindingResolution.Adjudication endLiteral =
        seamWithMethod("end-literal-parameters", endLiteralRoot,
            "demo.Usage", "h", "String q", "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        endLiteral.verdict(),
        "the trailing literal-bearing parameter anchors the header");
  }

  /**
   * Cell 6c (the CodeRabbit round 2): a COMMENT-ONLY parameter list
   * is the no-argument shape — the raw fragment keeps the comment
   * (nonblank), so the dispatch must test blankness AFTER
   * comment-stripping. The adapter-level pins discriminate both
   * wrong directions (a misdispatch to the ordinary parser, and an
   * abstaining no-arg anchor).
   */
  @Test
  void commentOnlyParameterListIsTheNoArgumentShape()
      throws IOException {
    Path root = root("comment-only-parameters");
    write(root, "demo/Usage.java",
        usageWithImport(
            "@Path(\"/items\") @jakarta.ws.rs.GET"
                + " public <Path> String h(/* no parameters */)"
                + " { return \"x\"; }"));
    SourceMetadataScanner scanner = WildcardTestHarness.scanner(
        "comment-only-parameters", root, temp);
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Usage").orElseThrow();
    SourceMetadataScannerState.MethodInfo method =
        SourceMetadataScannerTextLayer13.methods(file).stream()
            .filter(candidate -> candidate.name().equals("h"))
            .findFirst().orElseThrow();
    Assertions.assertFalse(method.parameters().isBlank(),
        "the raw fragment keeps the comment (nonblank — the dispatch"
            + " split is the comment-stripped blankness, not the raw)");
    JavacTypeParameterClause clause = JavacTypeParameterClause
        .parseNoArgument(
            SourceMetadataScannerFileExtracts.of(file).literalMaskedSource(),
            method, method.name());
    Assertions.assertFalse(clause.abstain(),
        "the comment-only shape dispatches to the no-arg anchor and"
            + " PARSES (an anchor-missing parser abstains and fails)");
    Assertions.assertEquals(Set.of("Path"), clause.names(),
        "the parsed clause is the declarator's own <Path>");
    WildcardBindingResolution.Adjudication adjudication =
        seamWithMethod("comment-only-parameters", root, "demo.Usage",
            "h", "", "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the comment-only-parameter namesake abstains with the"
            + " marker");
  }

  /**
   * Cell 4b (the CodeRabbit round 2): the interleaved
   * annotation/modifier shape — {@code @Path("/items") public
   * @meta.h() <Path> String h()} — the annotation's {@code h()}
   * must not win the anchor; the covering scan consumes the method
   * MODIFIER between the annotations. The boundary probes: a
   * modifier at the scan window's start, the merging identifier
   * {@code publicX} (never consumed), a modifier inside a nested
   * annotation argument (wholesale consumption).
   */
  @Test
  void interleavedAnnotationAndModifierAnchorBoundaries()
      throws IOException {
    // The main shape: annotation, MODIFIER, annotation, clause.
    Path root = root("interleaved-modifier");
    write(root, "demo/meta.java",
        "package demo;\ninterface meta { @interface h { } }\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") public @meta.h() <Path>"
            + " String h() { return \"x\"; }\n"
            + "}\n");
    SourceMetadataScanner scanner = WildcardTestHarness.scanner(
        "interleaved-modifier", root, temp);
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Usage").orElseThrow();
    SourceMetadataScannerState.MethodInfo method =
        SourceMetadataScannerTextLayer13.methods(file).stream()
            .filter(candidate -> candidate.name().equals("h"))
            .findFirst().orElseThrow();
    JavacTypeParameterClause clause = JavacTypeParameterClause
        .parseNoArgument(
            SourceMetadataScannerFileExtracts.of(file).literalMaskedSource(),
            method, method.name());
    Assertions.assertFalse(clause.abstain(),
        "the covering scan consumes the modifier between the"
            + " annotations: the DECLARATOR's match is reached and the"
            + " clause parses (an annotation-anchor parser abstains)");
    Assertions.assertEquals(Set.of("Path"), clause.names(),
        "the parsed clause is the declarator's own <Path>");

    // Boundary: a modifier at the scan window's START.
    Path startRoot = root("modifier-window-start");
    write(startRoot, "demo/meta.java",
        "package demo;\ninterface meta { @interface h { } }\n");
    write(startRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  public @meta.h() <Path> String h() { return \"x\"; }\n"
            + "}\n");
    SourceMetadataScanner startScanner = WildcardTestHarness.scanner(
        "modifier-window-start", startRoot, temp);
    SourceMetadataScannerState.MethodInfo startMethod =
        SourceMetadataScannerTextLayer13.methods(
                startScanner.sourceFile("demo.Usage").orElseThrow())
            .stream()
            .filter(candidate -> candidate.name().equals("h"))
            .findFirst().orElseThrow();
    JavacTypeParameterClause startClause = JavacTypeParameterClause
        .parseNoArgument(
            SourceMetadataScannerFileExtracts.of(
                startScanner.sourceFile("demo.Usage").orElseThrow())
                .literalMaskedSource(),
            startMethod, startMethod.name());
    Assertions.assertFalse(startClause.abstain(),
        "a modifier at the scan window's start is consumed; the"
            + " annotation's h() is skipped and the declarator parses");

    // The FAIL-CLOSED boundary arms are structurally unreachable
    // through the method extraction and are receipted in PLAN-319
    // §9b as defense-in-depth: a non-modifier, non-annotation token
    // in the covering window (`publicX`, or a type-parameter clause
    // like `public <Q> @meta.h() ...`) produces NO MethodInfo at all
    // (the extraction regex accepts only annotations and modifiers
    // in the prefix), so the covering scan's fail-closed return and
    // the whole-token modifierEnd rejection have no reachable
    // observable — the same disposition as the header-START permits
    // boundary.
  }

  // ------------------------------------------------------------------
  // Cells 7-8: the adapter-level GREEN guards (R10-2 / CR-…179).
  // ------------------------------------------------------------------

  /**
   * Cell 7 (R10-2, the CLAUSE side — the ADAPTER-level GREEN guard):
   * {@code <T extends A & B, Path>} — the type-parameter clause
   * tolerates {@code &}; both names parse. The ladder-level NAMESAKE
   * observable rides cell 5.
   */
  @Test
  void intersectionBoundClassClauseParses() throws IOException {
    Path root = root("intersection-clause");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "public class Usage<T extends A & B, Path> {\n"
            + "  interface A { }\n  interface B { }\n"
            + "}\n");
    SourceMetadataScannerState.SourceFile file =
        scannerFile("intersection-clause", root, "demo.Usage");
    Set<String> names = classClauseNames(file, "demo.Usage");
    Assertions.assertEquals(Set.of("T", "Path"), names,
        "the type-parameter clause tolerates the intersection bound:"
            + " both names parse (the R10-2 CLAUSE side; the"
            + " applied-walk side is T-7's)");
  }

  /**
   * Cell 8 (CR-…179 — the ADAPTER-level GREEN guard): the nested
   * bound {@code <T extends Comparable<T>, Path>} parses BALANCED —
   * the clause does not stop at the inner {@code >}. The
   * ladder-level observable rides cell 5.
   */
  @Test
  void nestedBoundClassClauseParses() throws IOException {
    Path root = root("nested-bound");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "public class Usage<T extends Comparable<T>, Path> {\n"
            + "}\n");
    SourceMetadataScannerState.SourceFile file =
        scannerFile("nested-bound", root, "demo.Usage");
    Set<String> names = classClauseNames(file, "demo.Usage");
    Assertions.assertEquals(Set.of("T", "Path"), names,
        "the balanced clauseEnd sees past the nested bound: Path"
            + " parses (a first-'>' parser would miss it — the"
            + " CR-…179 regression)");
  }

  // ------------------------------------------------------------------
  // Cells 9-10: the containment walk and the local-class level.
  // ------------------------------------------------------------------

  /**
   * Cell 9 (GROUP F — GREEN guard): a top-level type literally named
   * {@code Usage$Nested} never borrows the SIBLING {@code Usage}'s
   * clause — the owner-chain levels come from DECLARATION
   * CONTAINMENT, never a {@code $}-name split. The site stays
   * PROVEN (trusted, unmarked).
   */
  @Test
  void declaredDollarNameIsNotAChainLevel() throws IOException {
    Path root = root("dollar-name");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "public class Usage<T, Path> {\n"
            + "}\n");
    write(root, "demo/Usage$Nested.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage$Nested {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts facts = scan("dollar-name", root);
    assertRoutePaths(facts, "demo.Usage$Nested#h", List.of("/api/items"));
    Assertions.assertEquals("", routeAbstentionCode(facts, "demo.Usage$Nested#h"),
        "the sibling Usage's clause is never a chain level of the"
            + " declared Usage$Nested (the containment/sibling half;"
            + " the third-state branch is defense-in-depth with no"
            + " reachable observable, per PLAN-319 §0/§2.2)");
  }

  /**
   * Cell 10: a LOCAL-class level in the owner chain COLLECTS the
   * abstention and the walk continues — no outer level proves the
   * name here, so the collected flag degrades the arm's PROVEN ⇒
   * the marker (RED on main: the arm's PROVEN trusts the value).
   */
  @Test
  void localClassLevelCollectsAbstention() throws IOException {
    Path root = root("local-class");
    write(root, "demo/Usage.java",
        usageWithImport(
            "public <Path> void outer() {\n"
                + "    class Local {\n"
                + "      @Path(\"/items\") @jakarta.ws.rs.GET"
                + " public String h(String r) { return r; }\n"
                + "    }\n"
                + "  }"));
    WildcardBindingResolution.Adjudication adjudication =
        seamWithMethod("local-class", root, "demo.Usage$1Local", "h",
            "String", "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the local-class level abstains (its chain cannot be proven):"
            + " the collected flag degrades the arm's PROVEN");
  }

  // ------------------------------------------------------------------
  // Cells 11-11c: the lazy gate, the header sentinel, the
  // co-presence boundary.
  // ------------------------------------------------------------------

  /**
   * Cell 11 (GROUP E — GREEN guard): the clause parse never runs
   * before the entry gate confirms the wildcard-bound shape — a
   * site with NO canonical on-demand import answers
   * NOT_WILDCARD_BOUND, no marker, even with a clause present.
   */
  @Test
  void clauselessSiteNeverParsesAClause() throws IOException {
    Path root = root("no-wildcard");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public <Path> String h(String r) { return r; }\n"
            + "}\n");
    SemanticCallFacts facts = scan("no-wildcard", root);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    Assertions.assertEquals("", routeAbstentionCode(facts, CALLEE),
        "no canonical on-demand import ⇒ NOT_WILDCARD_BOUND before"
            + " rung 2b ever runs: the explicit import binds the"
            + " canonical, the value trusted, no marker");
  }

  /**
   * Cell 11b (the sentinel rule — GREEN guard): a CLASS-HEADER
   * occurrence never consults the METHOD arm — the class value is
   * trusted while the method value abstains (RED on the combined
   * observable: main trusts both).
   */
  @Test
  void classHeaderArmPassesNoMethodInfo() throws IOException {
    Path root = root("header-sentinel");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public <Path> String h(String r) { return r; }\n"
            + "}\n");
    // The header-shaped site passes method=null (the sentinel rule):
    // the method's clause is never in scope at a class header — the
    // owner chain is clean ⇒ PROVEN. (The route-level class value is
    // dominated by the mirror lane on compilable header sites — the
    // registered residual; the SEAM pair pins the mechanism.)
    // The header-shaped site is emulated through the plain seam
    // (method = NULL — no MethodInfo).
    SourceMetadataScanner scanner = WildcardTestHarness.scanner(
        "header-sentinel", root, temp);
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Usage").orElseThrow();
    WildcardBindingResolution.Adjudication headerSite =
        WildcardBindingResolution.adjudicate(
            new WildcardBindingResolution.Site(
                scanner, file, "demo.Usage", file.source(), true,
                true, null),
            "Path", registryCanonicals("Path"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        headerSite.verdict(),
        "the header-shaped site passes method=null: the method's"
            + " clause is never consulted (JLS 6.3) and the clean"
            + " owner chain lets the arm's PROVEN stand");
    // The body-shaped site with the occurrence's MethodInfo abstains.
    WildcardBindingResolution.Adjudication body =
        seamWithMethod("header-sentinel", root, "demo.Usage", "h",
            "String", "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        body.verdict(),
        "the body-shaped site consults the method's clause: the"
            + " namesake abstains with the marker");
  }

  /**
   * Cell 11c — FLIPPED by #347 (the sanctioned edit): the class's
   * own body-declared member type shadows its own type parameter
   * (P-co-presence: javac binds {@code demo.Usage$Path}), and the
   * interleaved loop consults member(i) BEFORE tp(i) — the ladder
   * answers the member's UNMARKED SHADOWED (the deliberate
   * reference-faithful over-marker the T-4 order carried is closed;
   * the per-level interleaving was the registered #264 residual this
   * issue owns). RED on main: the 2b owner-chain NAMESAKE fired the
   * marker first.
   */
  @Test
  void memberShadowsOwnClassTypeParameter() throws IOException {
    Path root = root("co-presence");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage<Path> {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication adjudication =
        seamWithMethod("co-presence", root, "demo.Usage", "h",
            "String", "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        adjudication.verdict(),
        "the member shadows its own class type parameter"
            + " (P-co-presence: javac binds demo.Usage$Path): the"
            + " interleaved loop answers member(i) before tp(i) —"
            + " UNMARKED, never the 2b marker");
    Assertions.assertTrue(adjudication.reasons().isEmpty(),
        "a definite shadow mints no marker");
    SemanticCallFacts facts = scan("co-presence", root);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    Assertions.assertEquals("", routeAbstentionCode(facts, CALLEE),
        "integration: the member shadow declines the wildcard"
            + " occurrence with NO abstention code (main marked it —"
            + " the marker was the over-marker this issue closes)");
  }

  // ------------------------------------------------------------------
  // Cells 12-19 (#347): the interleaved per-level walk and the
  // balanced-argument strip.
  // ------------------------------------------------------------------

  /**
   * Cell 12 (P1, RED): the OUTER-level co-presence — the enclosing
   * class's member shadows ITS OWN type parameter at a nested
   * occurrence; the loop consults member(i) before tp(i) at every
   * level. Main answers the tp NAMESAKE marker first.
   */
  @Test
  void memberAtEnclosingLevelShadowsItsOwnTypeParameter()
      throws IOException {
    Path root = root("outer-co-presence");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "public class Outer<Path> {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "  class Usage {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication adjudication =
        seamWithMethod("outer-co-presence", root, "demo.Outer$Usage",
            "h", "String", "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        adjudication.verdict(),
        "the enclosing level's member shadows its own type parameter"
            + " (P1: javac binds demo.Outer$Path): member(i) before"
            + " tp(i) at the OUTER level — UNMARKED");
    Assertions.assertTrue(adjudication.reasons().isEmpty(),
        "a definite shadow mints no marker");
  }

  /**
   * Cell 13 (P5 + the P2 control): the INNER level's member beats
   * the ENCLOSING level's type parameter (P5: javac binds
   * {@code demo.Outer$Usage$Path}); without the inner member the
   * enclosing type parameter wins (P2: javac errors — the
   * type-variable receipt), and the marker is the correct answer.
   */
  @Test
  void innerMemberShadowsEnclosingTypeParameter() throws IOException {
    Path memberRoot = root("inner-member");
    write(memberRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "public class Outer<Path> {\n"
            + "  class Usage {\n"
            + "    public @interface Path { String value() default \"\"; }\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication member =
        seamWithMethod("inner-member", memberRoot, "demo.Outer$Usage",
            "h", "String", "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        member.verdict(),
        "the inner member is the innermost scope (P5: javac binds"
            + " demo.Outer$Usage$Path over the enclosing tp): the"
            + " loop's member(0) fires before tp(1) — UNMARKED");

    Path controlRoot = root("inner-member-control");
    write(controlRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "public class Outer<Path> {\n"
            + "  class Usage {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication control =
        seamWithMethod("inner-member-control", controlRoot,
            "demo.Outer$Usage", "h", "String", "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        control.verdict(),
        "the P2 control: with no inner member the enclosing type"
            + " parameter wins (javac errors — the site is"
            + " error-typed): tp(1) answers the marker");
  }

  /**
   * Cell 14 (P3 + the P4 composition arm, both RED on main): the
   * INNER level's INHERITED member beats the enclosing level's type
   * parameter (P3) and, in the composition arm, the enclosing
   * member too (P4) — javac binds {@code demo.Base$Path} in both.
   * Main's 2b owner-chain NAMESAKE early-returns the marker before
   * rung 4 ever runs.
   */
  @Test
  void innerInheritedShadowsEnclosingScopes() throws IOException {
    Path inheritedRoot = root("inner-inherited");
    write(inheritedRoot, "demo/Base.java",
        "package demo;\n"
            + "public class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(inheritedRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "public class Outer<Path> {\n"
            + "  class Usage extends Base {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication inherited =
        seamWithMethod("inner-inherited", inheritedRoot,
            "demo.Outer$Usage", "h", "String", "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        inherited.verdict(),
        "the inner level's inherited member beats the enclosing type"
            + " parameter (P3: javac binds demo.Base$Path): the loop"
            + " consults inherited(0) before tp(1) — UNMARKED");
    Assertions.assertTrue(inherited.reasons().isEmpty(),
        "a definite shadow mints no marker");

    Path compositionRoot = root("inner-inherited-composition");
    write(compositionRoot, "demo/Base.java",
        "package demo;\n"
            + "public class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(compositionRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "public class Outer<Path> {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "  class Usage extends Base {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication composition =
        seamWithMethod("inner-inherited-composition", compositionRoot,
            "demo.Outer$Usage", "h", "String", "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        composition.verdict(),
        "the P4 composition arm: inherited(Usage) beats BOTH the"
            + " enclosing type parameter and the enclosing member"
            + " (javac binds demo.Base$Path)");
  }

  /**
   * Cell 15 (GREEN guard + RED body control): at a CLASS-HEADER
   * occurrence the owner's own member is NOT in scope
   * (JDK-4901280) — the tp NAMESAKE answers the marker (the header
   * half is green on main; a loop that consults member(0) at a
   * header PROVENs and fails it); the BODY control flips with the
   * interleave (RED on main).
   */
  @Test
  void headerOccurrenceKeepsTheMemberOutOfScopeInTheInterleave()
      throws IOException {
    Path root = root("co-presence-header");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@Path(\"/api\") public class Usage<Path> {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SourceMetadataScanner scanner = WildcardTestHarness.scanner(
        "co-presence-header", root, temp);
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Usage").orElseThrow();
    WildcardBindingResolution.Adjudication headerSite =
        WildcardBindingResolution.adjudicate(
            new WildcardBindingResolution.Site(
                scanner, file, "demo.Usage", file.source(), true,
                true, null),
            "Path", registryCanonicals("Path"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        headerSite.verdict(),
        "the header half (green on main): the owner's own members"
            + " are out of scope at its own header (JDK-4901280) —"
            + " the tp NAMESAKE answers the marker; a loop that"
            + " consults member(0) at a header site PROVENs and"
            + " fails this cell");
    WildcardBindingResolution.Adjudication body =
        seamWithMethod("co-presence-header", root, "demo.Usage", "h",
            "String", "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        body.verdict(),
        "the body control: the member shadows the tp at the body"
            + " occurrence — UNMARKED (RED on main's marker)");
  }

  /**
   * Cell 16 (#347 Gap 2, adapter level — the boundary family,
   * asserted by run): the BALANCED-argument strip and its
   * fail-closed edges. The strip reuses annotationEnd (whitespace
   * after the {@code @}, around the qualified name's dots, and the
   * BALANCED closingParen); the unbalanced/malformed/empty tails
   * abstain.
   */
  @Test
  void annotatedClauseStripBoundaryFamily() throws IOException {
    // The parsing family (null on main — the over-decline this
    // issue closes).
    Assertions.assertEquals(Set.of("T"),
        JavacTypeParameterClause.clauseNames("@Mark(1 < 2) T"),
        "the balanced argument list strips");
    Assertions.assertEquals(Set.of("T"),
        JavacTypeParameterClause.clauseNames("@Mark() T"),
        "the EMPTY argument list strips");
    Assertions.assertEquals(Set.of("T"),
        JavacTypeParameterClause.clauseNames("@Mark(1<2)T"),
        "no whitespace after the argument list");
    Assertions.assertEquals(Set.of("T"),
        JavacTypeParameterClause.clauseNames("@ meta . Mark (1 < 2) T"),
        "whitespace around the qualified name's dots is legal Java");
    Assertions.assertEquals(Set.of("T"),
        JavacTypeParameterClause.clauseNames("@A @B T"),
        "stacked annotations strip");
    Assertions.assertEquals(Set.of("T"),
        JavacTypeParameterClause.clauseNames("@A@B T"),
        "the UNSPACED stack strips (annotationEnd skips whitespace"
            + " after the name — the old regex demanded \\s+)");
    Assertions.assertEquals(Set.of("T"),
        JavacTypeParameterClause.clauseNames("@M\u00e4rk T"),
        "a Unicode annotation name strips (identifierEnd is"
            + " Character-based; the old ASCII class abstained — the"
            + " widening pinned)");
    Assertions.assertEquals(Set.of("T"),
        JavacTypeParameterClause.clauseNames(
            "T extends @Mark Comparable<T>"),
        "the mid-segment annotation never affected the FIRST token"
            + " (unchanged tail)");
    Assertions.assertEquals(Set.of("Path"),
        JavacTypeParameterClause.clauseNames("@Mark(1 < 2) Path"),
        "the argument-carrying NAMESAKE parses (the annotated"
            + " namesake never conflates with the abstention)");
    // The fail-closed family (null on both main and the fix).
    Assertions.assertNull(
        JavacTypeParameterClause.clauseNames("@Mark(1 T"),
        "the UNBALANCED argument abstains (fail closed preserved)");
    Assertions.assertNull(
        JavacTypeParameterClause.clauseNames("@Mark("),
        "the argument-less paren abstains");
    Assertions.assertNull(
        JavacTypeParameterClause.clauseNames("@Mark"),
        "the strip-to-empty tail abstains (an annotation is not a"
            + " type parameter)");
    Assertions.assertNull(
        JavacTypeParameterClause.clauseNames("@"),
        "the bare @ abstains");
    Assertions.assertNull(
        JavacTypeParameterClause.clauseNames("@Mark(1 < 2)"),
        "the EMPTY tail after balanced args abstains (the same null"
            + " class through the post-argument arm)");
    // The CLASS-ARM sibling pin (the plan's cell-7 promise — the
    // round-1 reviews' fold): the widened strip reaches typeClauseNames
    // identically; the two-name clause with the argument-carrying
    // annotation parses BOTH names.
    Path classArmRoot = root("strip-class-arm");
    write(classArmRoot, "demo/Usage.java",
        "package demo;\n"
            + "public class Usage<@Mark(1 < 2) T, Path> {\n"
            + "  @java.lang.annotation.Target("
            + "java.lang.annotation.ElementType.TYPE_PARAMETER)"
            + " @interface Mark { boolean value() default true; }\n"
            + "}\n");
    SourceMetadataScannerState.SourceFile classArmFile =
        scannerFile("strip-class-arm", classArmRoot, "demo.Usage");
    Assertions.assertEquals(Set.of("T", "Path"),
        classClauseNames(classArmFile, "demo.Usage"),
        "the class arm's two-name clause with the argument-carrying"
            + " annotation parses both names (the strip is shared by"
            + " both clause arms)");
  }

  /**
   * Cell 17 (REMOVED at RED — the reachability receipt, PLAN-347 §3
   * cell 8): NO ladder-reachable unbalanced-argument shape exists.
   * The method arm never extracts a MethodInfo for an unclosed
   * clause (`<@Mark(1 < 2) T String h(...)`, `<@Mark T String
   * h(...)` — the extraction regex rejects the declarator), and the
   * unbalanced-PAREN method shape (`<@Mark(1 T> String h(...)`)
   * corrupts {@code declarationBoundary}'s back-scan (the unmatched
   * {@code (} drives the depth negative, the window balloons to the
   * file start, and the clause reads as ABSENT — a spurious
   * no-clause CLEAR ⇒ the arm's PROVEN over an error-typed site) —
   * a PRE-EXISTING false-DEFINITE window on main, REGISTERED on
   * parent #264, never pinned as expected behavior here. The
   * strip's own fail-closed on unbalanced shapes is pinned at the
   * ADAPTER level by {@link #annotatedClauseStripBoundaryFamily}.
   */

  /**
   * Cell 18 (GREEN guard on both — the local-level guard): a
   * LOCAL-class level that EXTENDS a member-bearing Base collects
   * the flag and NEVER mints its inherited SHADOWED — the loop's
   * local guard covers the inherited consult (not just tp), because
   * a local class's chain cannot be proven. Main's walk skips the
   * local level identically.
   */
  @Test
  void localLevelNeverConsultsItsOwnScopes() throws IOException {
    Path root = root("local-extends");
    write(root, "demo/Base.java",
        "package demo;\n"
            + "public class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "public class Usage {\n"
            + "  public void outer() {\n"
            + "    class Local extends Base {\n"
            + "      @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication adjudication =
        seamWithMethod("local-extends", root, "demo.Usage$1Local", "h",
            "String", "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the local level's own extends is NEVER consulted (its chain"
            + " is unprovable): the collected flag degrades the"
            + " arm's PROVEN — a loop that consults inherited at a"
            + " local level mints the Base member's SHADOWED and"
            + " fails this cell");
  }

  /**
   * Cell 19 (RECEIPTED NON-DISCRIMINATING integration guard): a
   * chain-level member namesake beside a same-CU TOP-LEVEL namesake
   * — the loop's member(i) precedes the arm's topLevelNamesake
   * consult, and a member-skipping loop reaches the same verdict
   * through the retained fallback (both reason-free SHADOWED; the
   * rung flags are local booleans, never reason-slot entries). The
   * cell pins the ORDER does not regress the top-level arm; the
   * discriminating ORDER pins live in cells 12-14. Receipted per
   * the AGENTS pins-nothing discipline (PLAN-347 §3 cell 10).
   */
  @Test
  void memberOutranksSameFileTopLevelNamesake() throws IOException {
    Path root = root("member-vs-toplevel");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  class Inner {\n"
            + "    public @interface Path { String value() default \"\"; }\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n"
            + "@interface Path { String value() default \"\"; }\n");
    WildcardBindingResolution.Adjudication adjudication =
        seamWithMethod("member-vs-toplevel", root, "demo.Usage$Inner",
            "h", "String", "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        adjudication.verdict(),
        "the member(i) hit and the fallback's top-level-namesake"
            + " path agree: SHADOWED");
    Assertions.assertTrue(adjudication.reasons().isEmpty(),
        "a definite shadow mints no marker on either path");
  }

  /**
   * Cell 20 (#347 Gap 2's binding-lane guard — RED): the widened
   * strip reaches {@code JavacTypeParameterBinding.binds} — over a
   * parsed {@code <@Mark(1 < 2) T>} clause a NON-type-variable
   * reference is provably unbound (main answers TRUE through the
   * abstain's fail-closed decline); the matching reference stays
   * declined on both (the guard arm).
   */
  @Test
  void argumentCarryingAnnotationWidensTheBindingLane()
      throws IOException {
    Path root = root("binding-lane");
    write(root, "demo/Usage.java",
        usageWithImport(
            "@Path(\"/items\") @jakarta.ws.rs.GET"
                + " public <@Mark(1 < 2) T> String h(String r)"
                + " { return r; }\n"
                + "  @java.lang.annotation.Target("
                + "java.lang.annotation.ElementType.TYPE_PARAMETER)"
                + " @interface Mark { boolean value() default true; }\n"));
    SourceMetadataScannerState.SourceFile file =
        scannerFile("binding-lane", root, "demo.Usage");
    SourceMetadataScannerState.MethodInfo method =
        SourceMetadataScannerTextLayer13.methods(file).stream()
            .filter(candidate -> candidate.name().equals("h"))
            .findFirst().orElseThrow();
    Assertions.assertFalse(
        JavacTypeParameterBinding.binds("X", file, method.start()),
        "the parsed clause proves X is not a type variable: the"
            + " binding lane answers FALSE — main's abstain"
            + " fail-closed decline answered TRUE (the widening"
            + " pinned)");
    Assertions.assertTrue(
        JavacTypeParameterBinding.binds("T", file, method.start()),
        "the matching reference stays declined on both arms (the"
            + " guard)");
  }

  // ------------------------------------------------------------------
  // Harness helpers.
  // ------------------------------------------------------------------

  /**
   * The seam-level adjudication for one METHOD site: the occurrence's
   * MethodInfo looked up by name and a parameter-text fragment, the
   * raw block its annotation block (the production method arm's
   * shape).
   */
  private WildcardBindingResolution.Adjudication seamWithMethod(String id,
      Path sourceRoot, String owner, String methodName,
      String parameterFragment, String simpleName) {
    SourceMetadataScanner scanner = WildcardTestHarness.scanner(id,
        sourceRoot, temp);
    // The owner's compilation unit: a nested/local owner lives in
    // the outer file — resolve through the first $-segment.
    String fileOwner = owner.contains("$")
        ? owner.substring(0, owner.indexOf('$')) : owner;
    SourceMetadataScannerState.SourceFile ownerFile =
        scanner.sourceFile(fileOwner).orElseThrow();
    SourceMetadataScannerState.MethodInfo method =
        SourceMetadataScannerTextLayer13.methods(ownerFile).stream()
            .filter(candidate -> candidate.name().equals(methodName)
                && candidate.parameters().contains(parameterFragment))
            .findFirst().orElseThrow();
    return WildcardBindingResolution.adjudicate(
        new WildcardBindingResolution.Site(
            scanner, ownerFile, owner, method.annotationBlock(), false,
            false, method),
        simpleName, registryCanonicals(simpleName));
  }

  private static Set<String> registryCanonicals(String simpleName) {
    return AnnotationSurfaceRegistry.canonicalSet(
        AnnotationSurfaceRegistry.row(
            AnnotationSurfaceRegistry.Kind.ROUTE_METHOD_VALUE, simpleName));
  }

  private SourceMetadataScannerState.SourceFile scannerFile(String id,
      Path sourceRoot, String typeName) {
    SourceMetadataScanner scanner = WildcardTestHarness.scanner(id,
        sourceRoot, temp);
    return scanner.sourceFile(typeName).orElseThrow();
  }

  private Set<String> classClauseNames(
      SourceMetadataScannerState.SourceFile file, String typeName) {
    String masked =
        SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(file)) {
      if (SourceMetadataScanner.typeContaining(file, type.start())
          .equals(typeName)) {
        return JavacTypeParameterClause.typeClauseNames(masked, type);
      }
    }
    return Set.of();
  }
}
