package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * FIX batch M1 (PLAN-354 §5.5, the MirrorMemberExtraction slicer
 * defects): the {@code closeParen} unbalanced-sentinel conflation and
 * the merge anchor-overlap drop, pinned at the
 * {@code MirrorMemberExtraction.methods} seam (the W4 mint-path table;
 * package-private — the c-cell harness precedent). Cells are RED-first
 * per the standing loop (pre-fix receipts in the FIX_01 commit
 * message).
 *
 * <p>Boundary probes receipted alongside (scratch, deleted): the
 * {@code charAt(-1)} sentinel shapes — a member whose name token ends
 * its span — are UNREACHABLE through javac-provided positions (both
 * EOF-truncation variants probed: javac assigns the recovered member
 * a {@code null} position, caught by the existing null guard); the
 * one-char boundary guards in {@code declarationNameStart} /
 * {@code skipAnnotation} are defensive hardening, not a
 * reachable-crash fix.
 *
 * <p>FIX_05 (OCR round 3, S5 — the residual-sentinel-conflation
 * claim, REFUTED by the extended probe): eight unbalanced shapes
 * probed (the m1a body-recovery shape; an unbalanced annotation
 * argument inside the parameter list; a generics header with a stray
 * paren; a stray {@code )} at the recovery resync point; a nested
 * call at the span end; an annotation-argument paren spilling onto
 * the method header; a header-only malformed member; an interface
 * malformed member). In EVERY shape javac's recovered member span
 * ends at a {@code '}' (full-body recovery) or at the stray
 * {@code '(' (truncation-at-error) — never at an unbalanced
 * {@code ')'} — so the sentinel {@code close = endOffset - 1} fails
 * {@code charAt(close) == ')'} and the guard DROPS the row; the
 * EOF variants carry null/-1 positions caught upstream. The garbage
 * {@code parameters} windows that DO appear in merged tables on
 * these fixtures are the TEXTUAL rows' own pre-existing regex
 * truncation — out of scope per the m1a receipt, unchanged by this
 * PR. The merge path cannot mint the conflation either: covering a
 * textual row requires a garbage MIRROR row first, and no probed
 * shape produces one.
 *
 * <p>Lane wiring (M7): the fixtures are plain Java and run at
 * javaRelease 17 so the mirror drives in EVERY lane (the pinned JDK
 * 17 coverage lane included — no release clamp).
 */
final class MirrorMemberExtractionSlicerTest {
  @TempDir
  Path temp;

  private static void write(Path root, String relative, String source)
      throws IOException {
    Path path = root.resolve(relative);
    Files.createDirectories(path.getParent());
    Files.writeString(path, source);
  }

  private SourceMetadataScanner scannerFor(Path root, String fixtureId) {
    return new SourceMetadataScanner(AnalysisContext.builder()
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .id("quarkus-production")
        .fixtureId(fixtureId)
        .javaRelease(17)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", root,
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-cdi-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"))
        .provenance(AnalysisContext.Provenance.forTesting())
        .build());
  }

  /**
   * M1-A (the closeParen sentinel): a COMPILED_ERRORS member with an
   * UNBALANCED parameter list must produce NO mirror-sliced row —
   * never a {@code parameters} string sliced out of the member BODY.
   * Pre-fix (RED receipt): the unbalanced sentinel ({@code end})
   * minus one landed INSIDE the body, the one-char guard was absent,
   * and the merged table carried the garbage mirror row
   * ({@code parameters=[int x { foo(a, b]}, {@code end} =
   * the mirror endOffset). Post-fix the mirror row is DROPPED
   * (decline direction) and the textual degradation row for the
   * member survives the merge — the merged row IS the textual row
   * (parameters included, whatever the textual regex itself
   * produces: the pre-existing textual truncation is out of scope
   * here, only the mirror's own slicing is). The member is the FIRST
   * in its class so its textual anchor is the class-body brace — the
   * merge is NOT load-bearing and the cell isolates the sentinel
   * guard (probe-verified shape: the body's {@code foo(a, b);} call
   * gives the textual regex a closing paren so its row exists
   * without swallowing the successor).
   */
  @Test
  void m1aUnbalancedParameterListProducesNoMirrorSlicedRow()
      throws IOException {
    Path root = temp.resolve("m1a/src/main/java");
    write(root, "demo/HostM1a.java", """
        package demo;
        public class HostM1a {
          public void broken(int x {
            foo(a, b);
          }
          public void genuine(int ok) { }
        }
        """);
    SourceMetadataScanner scanner = scannerFor(root, "m1a");
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.HostM1a").orElseThrow();
    JavacSourceSymbolIndex mirror = JavacSourceSymbolIndex.of(scanner.context)
        .orElseThrow();
    assertTrue(!mirror.errorCodesFor(
            file.path().toAbsolutePath().normalize()).isEmpty(),
        "mirror pin: the unbalanced parameter list is a compile error "
            + "(the member is recovered with a position — the P0 "
            + "analyze()-recovers receipt)");
    List<SourceMetadataScannerState.MethodInfo> merged =
        MirrorMemberExtraction.methods(scanner, file);
    List<SourceMetadataScannerState.MethodInfo> textual =
        SourceMetadataScannerTextLayer13.methods(file);
    // broken is the FIRST member: its textual anchor is the class
    // body's opening brace (never inside a mirror member span), so
    // this cell isolates the closeParen sentinel — the merge is not
    // load-bearing here.
    SourceMetadataScannerState.MethodInfo expected =
        textual.stream().filter(row -> row.name().equals("broken"))
            .findFirst().orElseThrow();
    SourceMetadataScannerState.MethodInfo actual =
        merged.stream().filter(row -> row.name().equals("broken"))
            .findFirst().orElseThrow(() -> new AssertionError(
                "the degraded member's TEXTUAL row must survive; "
                    + "merged: " + merged));
    assertEquals(expected.parameters(), actual.parameters(),
        "the surviving row is the TEXTUAL degradation row, never a "
            + "mirror body-sliced parameters string (pre-fix RED "
            + "receipt: parameters=[int x { foo(a, b] at the mirror "
            + "endOffset — the member body sliced into the parameter "
            + "window)");
    assertEquals(expected.start(), actual.start(),
        "the surviving row keeps the textual anchor semantics");
    assertEquals(expected.end(), actual.end(),
        "the surviving row ends at the textual regex's header end "
            + "(the mirror endOffset divergence is receipted on the "
            + "class javadoc)");
  }

  /**
   * M1-B (the merge anchor overlap): a member that mirror-degrades
   * (slicing failure — no mirror row) while a SIBLING has a mirror
   * row must keep its TEXTUAL row. The degraded member's textual
   * anchor is its PREDECESSOR's closing brace — a char INSIDE the
   * predecessor's mirror span; the pre-fix overlap test compared the
   * row's ANCHOR and dropped the row (the degradation table lost a
   * row the textual layer had — RED receipt: with only the closeParen
   * fix staged the merged table held NO row for {@code broken} at
   * all, the cell failing at the survival assert). The fix compares
   * the row's OWN span ({@code start + 1}), never the anchor.
   * Controls: both siblings keep their MIRROR rows (their textual
   * rows are the ones the merge correctly covers). Probe-verified
   * shape: the body's {@code foo(a, b);} call gives the textual
   * regex a closing paren INSIDE the degraded member's own body, so
   * the textual row neither swallows the successor nor overlaps any
   * mirror span — the anchor overlap with {@code named} is the ONLY
   * coverage (the pre-fix drop, the post-fix survival, both probed).
   */
  @Test
  void m1bDegradedMembersTextualRowSurvivesTheAnchorOverlap()
      throws IOException {
    Path root = temp.resolve("m1b/src/main/java");
    write(root, "demo/HostM1b.java", """
        package demo;
        public class HostM1b {
          public void named(int ok) { }
          public void broken(int x {
            foo(a, b);
          }
          public void genuine(int ok) { }
        }
        """);
    SourceMetadataScanner scanner = scannerFor(root, "m1b");
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.HostM1b").orElseThrow();
    JavacSourceSymbolIndex mirror = JavacSourceSymbolIndex.of(scanner.context)
        .orElseThrow();
    assertTrue(!mirror.errorCodesFor(
            file.path().toAbsolutePath().normalize()).isEmpty(),
        "mirror pin: the unbalanced parameter list is a compile error");
    List<SourceMetadataScannerState.MethodInfo> merged =
        MirrorMemberExtraction.methods(scanner, file);
    List<SourceMetadataScannerState.MethodInfo> textual =
        SourceMetadataScannerTextLayer13.methods(file);
    // broken sits AFTER a mirror-rowed sibling: its textual anchor is
    // named's closing brace — a char INSIDE named's mirror span. This
    // is the load-bearing anchor-overlap shape (the pre-fix test
    // compared the row's anchor and dropped the row once the
    // closeParen fix removes broken's own mirror row).
    SourceMetadataScannerState.MethodInfo expectedBroken =
        textual.stream().filter(row -> row.name().equals("broken"))
            .findFirst().orElseThrow();
    SourceMetadataScannerState.MethodInfo actualBroken =
        merged.stream().filter(row -> row.name().equals("broken"))
            .findFirst().orElseThrow(() -> new AssertionError(
                "the degraded member's TEXTUAL row must SURVIVE the "
                    + "merge (the anchor is the predecessor's closing "
                    + "brace, inside the predecessor's mirror span — "
                    + "the row's own span is not); merged: " + merged));
    assertEquals(expectedBroken.parameters(), actualBroken.parameters(),
        "the surviving degraded row is the textual degradation row");
    assertEquals(3, merged.size(),
        "named (mirror) + broken (textual degradation) + genuine "
            + "(mirror, its own textual row correctly covered); "
            + "merged: " + merged);
  }

  /**
   * M1-C (FIX_06, OCR round 4 T2 — the whitespace-intolerant
   * annotation skip): a SPACED annotation whose own NAME equals the
   * member's name is LEGAL Java (JLS 3.5 token separation — the
   * masker family's TextLayer07:152-169 receipts the same tolerance
   * for `@ <ws> Qualified . Name` spellings), and the slicer's
   * {@code declarationNameStart} runs over the LITERAL-masked source
   * (comments and literals blanked — the annotation-argument masker
   * is NOT in this view), so the raw annotation spellings reach
   * {@code skipAnnotation} on COMPILED_CLEAN files. The pre-fix skip
   * accepted only identifier parts and dots IMMEDIATELY after the
   * '@', so `@ make ("tag")` stopped the skip at the space and the
   * name scan below matched the ANNOTATION's {@code make(} token as
   * the member's declaration site — a fabricated
   * {@code parameters="tag"} mirror row (the M1 defect class: a
   * fabricated-parameter mint window). The spaced QUALIFIED spelling
   * `@ demo . make ("tag")` mis-slices the same way (the skip stops
   * at the space; the scan hits the last segment). Controls: the
   * compact {@code @make("tag")} spelling was consumed whole pre-fix
   * (keep-behavior), and every mis-sliced member keeps its empty
   * parameter list post-fix.
   */
  @Test
  void m1cSpacedAnnotationsNamedLikeTheMemberAreConsumedWhole()
      throws IOException {
    Path root = temp.resolve("m1c/src/main/java");
    write(root, "demo/make.java", """
        package demo;
        public @interface make { String value() default ""; }
        """);
    write(root, "demo/HostM1c.java", """
        package demo;
        public class HostM1c {
          @ make ("tag")
          public int make() { return 0; }
          @make("tag")
          public int compact(int ok) { return ok; }
          @ demo . make ("tag")
          public int make(int x) { return x; }
          @ demo. make ("tag")
          public int make(int x, int y) { return x + y; }
        }
        """);
    SourceMetadataScanner scanner = scannerFor(root, "m1c");
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.HostM1c").orElseThrow();
    JavacSourceSymbolIndex mirror = JavacSourceSymbolIndex.of(scanner.context)
        .orElseThrow();
    assertTrue(mirror.errorCodesFor(
            file.path().toAbsolutePath().normalize()).isEmpty(),
        "mirror pin: the spaced same-name annotation shapes COMPILE — "
            + "the mis-slice is reachable on a CLEAN file, never only "
            + "an error-recovery artifact");
    List<SourceMetadataScannerState.MethodInfo> merged =
        MirrorMemberExtraction.methods(scanner, file);
    // One row per overload: the annotation arguments must NEVER be
    // sliced into the parameters window (pre-fix RED receipt: BOTH
    // spaced rows carried parameters="tag" — the annotation's
    // argument group sliced into the parameter window).
    for (SourceMetadataScannerState.MethodInfo row : merged) {
      assertFalse(row.parameters().contains("tag"),
          "member " + row.name() + " [" + row.parameters() + "]: the "
              + "annotation's (\"tag\") group must be consumed whole by "
              + "the annotation skip, never sliced into the parameters "
              + "window; merged: " + merged);
    }
    assertEquals("", parametersOf(merged, "make", 0));
    assertEquals("int ok", parametersOf(merged, "compact", 0));
    assertEquals("int x", parametersOf(merged, "make", 1));
    // FIX batch M9 (family A2, the bot's `@ demo. make("tag")` ask):
    // the dot consumed WITH the component ended the skip before the
    // arguments pre-fix — the annotation's own `make(` was selected
    // and the ("tag") group sliced into the parameters window.
    assertEquals("int x, int y", parametersOf(merged, "make", 2),
        "the dot-adjacent, space-after qualified spelling is consumed "
            + "whole by the annotation skip (the ws-dot-ws join)");
    assertEquals(4, merged.size(),
        "make() + compact(int) + make(int) + make(int,int) — one row "
            + "each; merged: " + merged);
    // The spaced rows must ALSO keep the annotation in the annotation
    // BLOCK (the pre-fix mis-slice moved the name site INTO the
    // annotation, leaving the block a prefix fragment).
    SourceMetadataScannerState.MethodInfo spaced = merged.stream()
        .filter(row -> row.name().equals("make")
            && row.parameters().isEmpty())
        .filter(row -> row.annotationBlock().contains("@ make"))
        .findFirst().orElseThrow(() -> new AssertionError(
            "the spaced annotation survives in the annotation block; "
                + "merged: " + merged));
    assertTrue(spaced.annotationBlock().contains("\"tag\""),
        "the annotation's ARGUMENT lives in the annotation block, not "
            + "the parameters window");
  }

  /**
   * M1-D (FIX batch M9, family A1 — the escaped member NAME): the
   * mirror's member name is the JLS 3.3 DECODED spelling, so a
   * declaration token spelled with an escape ({@code g\u0065t}) never
   * matches the decoded name in a RAW-text name search. Pre-fix, the
   * unbounded scan fell through the header into the member BODY and
   * matched the {@code get("call")} CALL — a fabricated mirror row
   * whose parameters window held the call's (literal-blanked)
   * argument list and whose annotation block swallowed the header
   * (the M1 defect class on a CLEAN file). Post-fix the name search
   * is bounded to the member HEADER: the escaped member's row is
   * DROPPED (decline direction — the textual table has no row for the
   * escaped spelling either, so the merged table is byte-identical to
   * the pre-Phase-C textual table for this member) and the PLAIN
   * {@code get(String)} overload keeps its correct mirror row.
   */
  @Test
  void m1dEscapedMemberNameNeverSlicesTheBodyCall() throws IOException {
    Path root = temp.resolve("m1d/src/main/java");
    write(root, "demo/HostM1d.java", """
        package demo;
        public class HostM1d {
          public void g\\u0065t(int real) { get("call"); }
          public void taken(int ok) { }
          public void get(String s) { }
        }
        """);
    SourceMetadataScanner scanner = scannerFor(root, "m1d");
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.HostM1d").orElseThrow();
    JavacSourceSymbolIndex mirror = JavacSourceSymbolIndex.of(scanner.context)
        .orElseThrow();
    assertTrue(mirror.errorCodesFor(
            file.path().toAbsolutePath().normalize()).isEmpty(),
        "mirror pin: the escaped declaration decodes to legal Java "
            + "(JLS 3.3) — the fabricated row was reachable on a CLEAN "
            + "file");
    List<SourceMetadataScannerState.MethodInfo> merged =
        MirrorMemberExtraction.methods(scanner, file);
    List<SourceMetadataScannerState.MethodInfo> gets =
        merged.stream().filter(row -> row.name().equals("get")).toList();
    assertEquals(1, gets.size(),
        "only the PLAIN get(String) overload is rowed — the escaped "
            + "g\\u0065t member's row is dropped (its header never "
            + "matches the decoded name), never fabricated from the "
            + "body call; merged: " + merged);
    assertEquals("String s", gets.get(0).parameters(),
        "the surviving get row is the plain overload's own mirror row");
    assertEquals(1, merged.stream()
            .filter(row -> row.name().equals("taken")).count(),
        "the untouched sibling keeps its row");
  }

  /**
   * M1-E (FIX batch M9, family A1 — the escaped annotation QUALIFIER):
   * {@code @ dem\u006f.make("tag")} decodes to the legal
   * {@code @ demo.make("tag")}, but the pre-fix annotation skip
   * stopped at the backslash, left the qualifier's tail and argument
   * tokens exposed to the name scan, and the annotation's own
   * {@code make(} was selected as the member's declaration site — the
   * ("tag") group sliced into the parameters window. Post-fix the
   * skip consumes escape groups as name characters and the annotation
   * is consumed whole.
   */
  @Test
  void m1eEscapedAnnotationQualifierIsConsumedWhole() throws IOException {
    Path root = temp.resolve("m1e/src/main/java");
    write(root, "demo/make.java", """
        package demo;
        public @interface make { String value() default ""; }
        """);
    write(root, "demo/HostM1e.java", """
        package demo;
        public class HostM1e {
          @ dem\\u006f.make("tag")
          public int make(int x) { return x; }
        }
        """);
    SourceMetadataScanner scanner = scannerFor(root, "m1e");
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.HostM1e").orElseThrow();
    JavacSourceSymbolIndex mirror = JavacSourceSymbolIndex.of(scanner.context)
        .orElseThrow();
    assertTrue(mirror.errorCodesFor(
            file.path().toAbsolutePath().normalize()).isEmpty(),
        "mirror pin: the escaped qualifier decodes to the legal "
            + "@demo.make(\"tag\") — the mis-slice was reachable on a "
            + "CLEAN file");
    List<SourceMetadataScannerState.MethodInfo> merged =
        MirrorMemberExtraction.methods(scanner, file);
    assertEquals(1, merged.size(),
        "exactly the member's own row; merged: " + merged);
    assertEquals("int x", merged.get(0).parameters(),
        "the annotation's (\"tag\") group is consumed whole by the "
            + "escape-tolerant annotation skip, never sliced into the "
            + "parameters window (pre-fix RED receipt: "
            + "parameters=\"tag\")");
    assertTrue(merged.get(0).annotationBlock().contains("tag"),
        "the annotation's argument lives in the annotation block");
  }

  /**
   * M1-F (FIX batch M9, family E1 — bot 5045119987): an anonymous-class
   * method inside an enclosing method that HAS a mirror row. The
   * mirror skips anonymous members (the nameless owner), so the
   * textual row is their ONLY row — but the pre-fix merge's overlap
   * test DROPPED it through the ENCLOSING member's mirror span (the
   * span covers the anonymous body), violating the merge's own
   * contract ("never loses a row the textual layer had"). Post-fix a
   * row whose start sits inside a NESTED TYPE BODY of the mirror
   * member is not covered by it. Controls (probe-receipted shapes):
   * the {@code new Runnable() {} } statement match and the
   * {@code foo(a, b);} call match — both inside the enclosing
   * member's span but OUTSIDE every nested type body — STAY dropped
   * (covered), and the plain sibling keeps its mirror row.
   */
  @Test
  void m1fAnonymousMethodTextualRowSurvivesTheEnclosingMirrorRow()
      throws IOException {
    Path root = temp.resolve("m1f/src/main/java");
    write(root, "demo/HostM1f.java", """
        package demo;
        public class HostM1f {
          int a = 1;
          int b = 2;
          public Runnable supplier() {
            return new Runnable() {
              @Override
              public void run() { }
            };
          }
          public void statementHost() {
            foo(a, b);
          }
          public void foo(int x, int y) { }
          public int plain(int ok) { return ok; }
        }
        """);
    SourceMetadataScanner scanner = scannerFor(root, "m1f");
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.HostM1f").orElseThrow();
    JavacSourceSymbolIndex mirror = JavacSourceSymbolIndex.of(scanner.context)
        .orElseThrow();
    assertTrue(mirror.errorCodesFor(
            file.path().toAbsolutePath().normalize()).isEmpty(),
        "mirror pin: the fixture compiles CLEAN — the dropped row was a "
            + "merge defect, never an error-recovery artifact");
    List<SourceMetadataScannerState.MethodInfo> merged =
        MirrorMemberExtraction.methods(scanner, file);
    SourceMetadataScannerState.MethodInfo run =
        merged.stream().filter(row -> row.name().equals("run"))
            .findFirst().orElseThrow(() -> new AssertionError(
                "the anonymous method's TEXTUAL row must SURVIVE the "
                    + "merge (its only row — the mirror skips anonymous "
                    + "members); merged: " + merged));
    assertEquals("", run.parameters(),
        "the surviving run row is the textual degradation row");
    assertTrue(merged.stream().noneMatch(row -> row.name().equals("Runnable")),
        "the new-Runnable statement match stays COVERED (dropped) by the "
            + "enclosing member's mirror row — statement matches never "
            + "resurface; merged: " + merged);
    List<SourceMetadataScannerState.MethodInfo> foos =
        merged.stream().filter(row -> row.name().equals("foo")).toList();
    assertEquals(1, foos.size(),
        "exactly the REAL foo's mirror row survives — the foo(a, b) call "
            + "match stays COVERED (dropped), the statement-match control; "
            + "merged: " + merged);
    assertEquals("int x, int y", foos.get(0).parameters(),
        "the surviving foo row is the declaration's, never the call's "
            + "(a, b) window; merged: " + merged);
    assertEquals(5, merged.size(),
        "supplier + run + statementHost + foo + plain — one row each; "
            + "merged: " + merged);
    assertEquals(1, merged.stream()
            .filter(row -> row.name().equals("plain")).count(),
        "the plain sibling keeps its mirror row");
  }

  /**
   * M1-G (FIX_15, the OCR pass's escaped-@ finding — family A1's own
   * premise completed): JLS 3.3 also permits escaping the @ SIGN
   * itself ({@code \u0040make({1, 2})} decodes to a legal annotation
   * on a CLEAN file). The pre-fix '@' branches in
   * declarationNameStart/headerEnd recognized only the LITERAL sign,
   * so the annotation's argument tokens were exposed to the name
   * scan — the member named {@code make} matched the ANNOTATION's own
   * {@code make(} and the array initializer {1, 2} was sliced into
   * the parameters window (the A1 fabrication class; RED receipt:
   * parameters="{1, 2}").
   */
  @Test
  void m1gEscapedAtSignAnnotationIsConsumedWhole() throws IOException {
    Path root = temp.resolve("m1g/src/main/java");
    write(root, "demo/make.java", """
        package demo;
        public @interface make { int[] value() default {}; }
        """);
    write(root, "demo/HostM1g.java", """
        package demo;
        public class HostM1g {
          \\u0040make({1, 2})
          public int make(int x) { return x; }
        }
        """);
    SourceMetadataScanner scanner = scannerFor(root, "m1g");
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.HostM1g").orElseThrow();
    JavacSourceSymbolIndex mirror = JavacSourceSymbolIndex.of(scanner.context)
        .orElseThrow();
    assertTrue(mirror.errorCodesFor(
            file.path().toAbsolutePath().normalize()).isEmpty(),
        "mirror pin: the escaped @ sign DECODES (JLS 3.3) — the "
            + "annotation is legal and the mis-slice was reachable on "
            + "a CLEAN file");
    List<SourceMetadataScannerState.MethodInfo> merged =
        MirrorMemberExtraction.methods(scanner, file);
    assertEquals(1, merged.size(), "exactly the member's row; merged: " + merged);
    assertEquals("int x", merged.get(0).parameters(),
        "the annotation's array initializer is consumed whole by the "
            + "escaped-@ annotation skip, never sliced into the "
            + "parameters window (pre-fix RED receipt: "
            + "parameters=\"{1, 2}\")");
    assertTrue(merged.get(0).annotationBlock().contains("1, 2"),
        "the annotation's array argument lives in the annotation block");
  }

  /**
   * M1-G2 (FIX_17 — bot 5048660480): the WHITESPACE-separated escaped-@
   * spelling. Pre-fix {@code skipAnnotation} advanced from
   * {@code atSign + 1} — INSIDE the escape group — so the name loop
   * consumed {@code u0040} as name characters and stopped at the space
   * before the annotation's own {@code make}; the caller's name scan
   * then matched the ANNOTATION'S {@code make(} and sliced
   * {@code ("tag")} into the parameters window (the M1 defect class on
   * a CLEAN file — the mirror pins the escape decodes). Post-fix the
   * skip advances past the COMPLETE escape group before skipping
   * whitespace; a literal {@code @} keeps its one-character advance.
   */
  @Test
  void m1g2EscapedAtSignWithWhitespaceIsConsumedWhole() throws IOException {
    Path root = temp.resolve("m1g2/src/main/java");
    write(root, "demo/make.java", """
        package demo;
        public @interface make { int[] value() default {}; }
        """);
    write(root, "demo/HostM1g2.java", """
        package demo;
        public class HostM1g2 {
          \\u0040 make({1, 2})
          public int make(int x) { return x; }
        }
        """);
    SourceMetadataScanner scanner = scannerFor(root, "m1g2");
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.HostM1g2").orElseThrow();
    JavacSourceSymbolIndex mirror = JavacSourceSymbolIndex.of(scanner.context)
        .orElseThrow();
    assertTrue(mirror.errorCodesFor(
            file.path().toAbsolutePath().normalize()).isEmpty(),
        "mirror pin: the whitespace-separated escaped @ decodes to the "
            + "legal @ make({1, 2}) — the mis-slice was reachable on a "
            + "CLEAN file");
    List<SourceMetadataScannerState.MethodInfo> merged =
        MirrorMemberExtraction.methods(scanner, file);
    assertEquals(1, merged.size(), "exactly the member's row; merged: " + merged);
    assertEquals("int x", merged.get(0).parameters(),
        "the annotation's array initializer is consumed whole (pre-fix "
            + "RED receipt: parameters=\"{1, 2}\")");
    assertTrue(merged.get(0).annotationBlock().contains("1, 2"),
        "the annotation's array argument lives in the annotation block");
  }

  /**
   * M1-I (FIX_17 — bot 5048660487): the ENCODED-DOT qualified spelling.
   * Pre-fix the name loop consumed {@code \u002e} as name characters
   * (the simplified escape-group adjacency), so the ws-dot-ws join
   * branch never fired for it: the skip ended before the annotation's
   * arguments and the caller's name scan matched the ANNOTATION'S
   * {@code make(}, slicing {@code ("tag")} into the parameters window.
   * Post-fix an escape group decoding to {@code .} IS the separator:
   * the name loop stops before it and the join branch consumes the
   * group (exactly four hex digits — {@code \u002ee} decodes to dot +
   * the ordinary {@code e}, which stays a name character). The literal
   * dot keeps its own path.
   */
  @Test
  void m1iEncodedDotQualifiedAnnotationIsConsumedWhole() throws IOException {
    Path root = temp.resolve("m1i/src/main/java");
    write(root, "demo/make.java", """
        package demo;
        public @interface make { String value() default ""; }
        """);
    write(root, "demo/HostM1i.java", """
        package demo;
        public class HostM1i {
          @demo\\u002e make("tag")
          public int make(int x) { return x; }
          @ demo\\u002e make ("tag")
          public int spaced(int ok) { return ok; }
        }
        """);
    SourceMetadataScanner scanner = scannerFor(root, "m1i");
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.HostM1i").orElseThrow();
    JavacSourceSymbolIndex mirror = JavacSourceSymbolIndex.of(scanner.context)
        .orElseThrow();
    assertTrue(mirror.errorCodesFor(
            file.path().toAbsolutePath().normalize()).isEmpty(),
        "mirror pin: the encoded dot decodes to the legal "
            + "@demo. make(\"tag\") — the mis-slice was reachable on a "
            + "CLEAN file");
    List<SourceMetadataScannerState.MethodInfo> merged =
        MirrorMemberExtraction.methods(scanner, file);
    assertEquals(2, merged.size(), "one row per member; merged: " + merged);
    assertEquals("int x", parametersOf(merged, "make", 0),
        "the dot-adjacent encoded spelling is consumed whole (pre-fix "
            + "RED receipt: parameters=\"tag\")");
    assertEquals("int ok", parametersOf(merged, "spaced", 0),
        "the ws-dot-ws encoded spelling is consumed whole");
    for (SourceMetadataScannerState.MethodInfo row : merged) {
      assertFalse(row.parameters().contains("tag"),
          "member " + row.name() + " [" + row.parameters() + "]: the "
              + "annotation's (\"tag\") group must never be sliced into "
              + "the parameters window; merged: " + merged);
    }
  }

  /**
   * M1-J (FIX_23, round 2 residual — bot 5048797255 on thread
   * r5045013102): the ESCAPED BODY BRACE defeats the M9 header bound.
   * JLS 3.3 decodes {@code \\u007b} to the body-opening {@code {} BEFORE
   * tokenization, so {@code void g\\u0065t(int real) \\u007b get("call"); \\u007d}
   * is a CLEAN-compiling member whose body brace is INVISIBLE to the
   * pre-fix {@code headerEnd} scan (the bound is computed on the
   * RAW/masked view, where the escape does not look like a brace):
   * the scan found NO literal {@code {} in the span and returned the
   * member END, so the header-bounded name search's window SPILLED
   * into the body — re-opening the m1d fabrication class the M9 bound
   * closed. Pre-fix RED receipt: the escaped member's mirror row was
   * FABRICATED from the body call — {@code parameters="call"} (the
   * call's argument list sliced into the parameters window) and the
   * annotation block swallowing the header and body prefix — and
   * {@code gets.size()} was 2. Post-fix the bound lands AT the escape
   * group (an escape group is atomic: skipped whole, decode-if-brace
   * for the bound decision), the escaped name never matches the
   * decoded spelling inside the header, the row is DROPPED (decline
   * direction), and only the PLAIN {@code get(String)} overload is
   * rowed — the m1d post-fix shape. The {@code taken} successor's
   * row start is pinned against the TEXTUAL row: {@code taken}
   * follows the escaped {@code \\u007d} close (not a {@code [;{}\\n]}
   * delimiter on the raw view), so both layers take the NEWLINE
   * anchor — the textualAnchor parity receipt (the rewind runs on the
   * same masked view as the textual regex, which is equally
   * escape-blind — parity holds by construction).
   */
  @Test
  void m1jEscapedBodyBraceNeverDefeatsTheHeaderBound() throws IOException {
    Path root = temp.resolve("m1j/src/main/java");
    write(root, "demo/HostM1j.java", """
        package demo;
        public class HostM1j {
          public void g\\u0065t(int real) \\u007b get("call"); \\u007d
          public void taken(int ok) { }
          public void get(String s) { }
        }
        """);
    SourceMetadataScanner scanner = scannerFor(root, "m1j");
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.HostM1j").orElseThrow();
    JavacSourceSymbolIndex mirror = JavacSourceSymbolIndex.of(scanner.context)
        .orElseThrow();
    assertTrue(mirror.errorCodesFor(
            file.path().toAbsolutePath().normalize()).isEmpty(),
        "mirror pin: the escaped name AND braces decode to legal Java "
            + "(JLS 3.3) — the fabricated row was reachable on a CLEAN "
            + "file");
    List<SourceMetadataScannerState.MethodInfo> merged =
        MirrorMemberExtraction.methods(scanner, file);
    List<SourceMetadataScannerState.MethodInfo> gets =
        merged.stream().filter(row -> row.name().equals("get")).toList();
    assertEquals(1, gets.size(),
        "only the PLAIN get(String) overload is rowed — the escaped "
            + "g\\u0065t member's header is bounded at the escaped "
            + "\\u007b, its row is dropped (never fabricated from the "
            + "body call); merged: " + merged);
    assertEquals("String s", gets.get(0).parameters(),
        "the surviving get row is the plain overload's own mirror row "
            + "(pre-fix RED receipt: the fabricated row carried "
            + "parameters=\"call\" — the body call's argument list)");
    SourceMetadataScannerState.MethodInfo taken =
        merged.stream().filter(row -> row.name().equals("taken"))
            .findFirst().orElseThrow(() -> new AssertionError(
                "the untouched sibling keeps its row; merged: " + merged));
    SourceMetadataScannerState.MethodInfo textualTaken =
        SourceMetadataScannerTextLayer13.methods(file).stream()
            .filter(row -> row.name().equals("taken"))
            .findFirst().orElseThrow();
    assertEquals(textualTaken.start(), taken.start(),
        "the successor of an escaped-close member keeps the textual "
            + "anchor semantics (both layers take the NEWLINE anchor — "
            + "the escaped \\u007d is not a [;{}\\n] delimiter on either "
            + "view; the textualAnchor parity receipt)");
  }

  /**
   * M1-J2 (FIX_23 control — no over-decline): a PLAIN-named member
   * whose body braces are escaped slices CORRECTLY — the declaration
   * name and parameter list live entirely in the header, so the
   * bound landing at the escaped {@code \\u007b} (post-fix) or at the
   * member end (pre-fix) both find the declaration site first. The
   * fix must not drop rows it cannot fabricate. The second member
   * pins the sibling direction: escaped braces INSIDE an annotation
   * argument group ({@code \\u0040make(\\u007b1, 2\\u007d)} decodes to
   * {@code @make({1, 2})}) are consumed by the ANNOTATION SKIP's
   * balanced-paren scan — the encoded-brace bound never fires inside
   * a skipped group (closeParen counts parens, not braces).
   */
  @Test
  void m1j2PlainNameWithEscapedBodyBraceKeepsItsRow() throws IOException {
    Path root = temp.resolve("m1j2/src/main/java");
    write(root, "demo/make.java", """
        package demo;
        public @interface make { int[] value() default {}; }
        """);
    write(root, "demo/HostM1j2.java", """
        package demo;
        public class HostM1j2 {
          public int plain(int ok) \\u007b helper(); return ok; \\u007d
          \\u0040make(\\u007b1, 2\\u007d)
          public int annotated(int x) { return x; }
          public void helper() { }
        }
        """);
    SourceMetadataScanner scanner = scannerFor(root, "m1j2");
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.HostM1j2").orElseThrow();
    JavacSourceSymbolIndex mirror = JavacSourceSymbolIndex.of(scanner.context)
        .orElseThrow();
    assertTrue(mirror.errorCodesFor(
            file.path().toAbsolutePath().normalize()).isEmpty(),
        "mirror pin: the escaped-brace body and the escaped-brace "
            + "annotation argument both decode to legal Java (JLS 3.3)");
    List<SourceMetadataScannerState.MethodInfo> merged =
        MirrorMemberExtraction.methods(scanner, file);
    assertEquals("int ok", parametersOf(merged, "plain", 0),
        "the plain-named escaped-body member keeps its correctly sliced "
            + "mirror row (the decline direction is for members whose "
            + "header never matches, never for plain ones); merged: "
            + merged);
    assertEquals("int x", parametersOf(merged, "annotated", 0),
        "the escaped-brace annotation argument is consumed whole by the "
            + "annotation skip (its 1, 2 never reaches the parameters "
            + "window); merged: " + merged);
    assertFalse(parametersOf(merged, "annotated", 0).contains("1, 2"),
        "the array initializer stays in the annotation block");
    assertEquals(1, merged.stream()
            .filter(row -> row.name().equals("helper")).count(),
        "the literal-brace sibling keeps its row");
  }

  /**
   * M1-J3 (FIX_23 sibling sweep — the escaped CLOSE PAREN): the
   * sibling scanner {@code closeParen} counts only LITERAL parens, so
   * {@code public void m(int x\\u0029 \\u007b taken(); \\u007d} — which
   * DECODES to the legal {@code m(int x) { taken(); }} — never balances:
   * the scan runs to the member end, the {@code closeParen} sentinel
   * ({@code end}) lands the close guard on the span's last char
   * ({@code \\u007d}'s {@code d}), the {@code charAt(close) == ')'}
   * guard FAILS, and the row is DROPPED — the decline direction, the
   * SAME verdict the m1a/FIX_05 unbalanced-shape probes receipted for
   * literal shapes. The escaped-paren blindness can therefore never
   * fabricate a parameters window (the sweep's disposition, pinned
   * here so a future refactor of the guard cannot silently flip it);
   * the textual degradation row survives the merge.
   */
  @Test
  void m1j3EscapedCloseParenDeclinesNeverFabricates() throws IOException {
    Path root = temp.resolve("m1j3/src/main/java");
    write(root, "demo/HostM1j3.java", """
        package demo;
        public class HostM1j3 {
          public void m(int x\\u0029 \\u007b taken(x); \\u007d
          public void taken(int ok) { }
        }
        """);
    SourceMetadataScanner scanner = scannerFor(root, "m1j3");
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.HostM1j3").orElseThrow();
    JavacSourceSymbolIndex mirror = JavacSourceSymbolIndex.of(scanner.context)
        .orElseThrow();
    assertTrue(mirror.errorCodesFor(
            file.path().toAbsolutePath().normalize()).isEmpty(),
        "mirror pin: the escaped close paren decodes to legal Java "
            + "(JLS 3.3) — the decline was reachable on a CLEAN file");
    List<SourceMetadataScannerState.MethodInfo> merged =
        MirrorMemberExtraction.methods(scanner, file);
    List<SourceMetadataScannerState.MethodInfo> ms =
        merged.stream().filter(row -> row.name().equals("m")).toList();
    SourceMetadataScannerState.MethodInfo expected =
        SourceMetadataScannerTextLayer13.methods(file).stream()
            .filter(row -> row.name().equals("m"))
            .findFirst().orElseThrow();
    assertTrue(ms.size() <= 1,
        "at most one row for m (the mirror row declines; only the "
            + "textual degradation row may survive); merged: " + merged);
    if (!ms.isEmpty()) {
      assertEquals(expected.parameters(), ms.get(0).parameters(),
          "the surviving m row is the TEXTUAL degradation row, never a "
              + "mirror body-sliced parameters window; merged: " + merged);
    }
    assertEquals(1, merged.stream()
            .filter(row -> row.name().equals("taken")).count(),
        "the untouched sibling keeps its row; merged: " + merged);
  }

  /**
   * The parameters of the nth overload-named row (the m1c overloaded
   * members: two rows named {@code make}).
   */
  private static String parametersOf(
      List<SourceMetadataScannerState.MethodInfo> rows,
      String name, int ordinal) {
    return rows.stream().filter(row -> row.name().equals(name))
        .skip(ordinal).findFirst()
        .orElseThrow(() -> new AssertionError(
            "no row " + name + "[" + ordinal + "]; rows: " + rows))
        .parameters();
  }
}
