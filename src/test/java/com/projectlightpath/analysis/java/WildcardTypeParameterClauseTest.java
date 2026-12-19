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
   * Cell 6 (R22): the valid TYPE_PARAMETER {@code @Mark} fixtures —
   * the bare {@code <@Mark Path>} strips and parses (NAMESAKE ⇒
   * marker); the argument-carrying {@code <@Mark(1 < 2) Path>}
   * survives the strip and abstains (the flag degrades the arm's
   * PROVEN ⇒ the marker; the adapter-level abstention discrimination
   * is pinned by the clause-parser's own suite).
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
    // <@Mark(1 < 2) T> survives the strip ⇒ unparsable ⇒ the flag
    // degrades the otherwise-proven result (the R22 discipline's
    // compilable shapes).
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

    Path abstainRoot = root("annotated-tparam-abstain");
    write(abstainRoot, "demo/Usage.java",
        usageWithImport(
            "@Path(\"/items\") @jakarta.ws.rs.GET"
                + " public <@Mark(1 < 2) T> String h(String r)"
                + " { return r; }\n"
                + markDeclaration));
    WildcardBindingResolution.Adjudication abstained =
        seamWithMethod("annotated-tparam-abstain", abstainRoot,
            "demo.Usage", "h", "String", "Path");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        abstained.verdict(),
        "the argument-carrying annotation survives the strip ⇒ the"
            + " clause is unparsable ⇒ the abstention degrades the"
            + " arm's PROVEN — a parser that accepts <@Mark(1 < 2) T>"
            + " fails this cell");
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
   * Cell 11c (the co-presence boundary — RED): the class's own
   * body-declared member type shadows its own type parameter
   * (P-co-presence: javac binds {@code demo.Usage$Path}), but the
   * 2b-before-rung-2 order answers the type parameter first ⇒ the
   * DELIBERATE reference-faithful over-marker. Main answers the
   * member namesake UNMARKED — the marker is the discriminating
   * observable.
   */
  @Test
  void memberShadowsOwnClassTypeParameterOverMarkers() throws IOException {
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
    SemanticCallFacts facts = scan("co-presence", root);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    Assertions.assertEquals("route_values_wildcard_ambiguous",
        routeAbstentionCode(facts, CALLEE),
        "the 2b owner-chain NAMESAKE fires before the rung-2 member"
            + " namesake: the over-marker is the deliberate"
            + " reference-faithful shape (the per-level interleaving"
            + " is registered on parent #264)");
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
