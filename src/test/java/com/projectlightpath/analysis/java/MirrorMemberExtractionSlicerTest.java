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
   * at the space; the scan hits the last segment). FIX_24 restored
   * the DOT-ADJACENT spelling `@ demo. make ("tag")` to the same
   * contract (the FIX_09 A2 hunk, bot thread r5045013105): the name
   * loop consumes identifier characters only and the ws-dot-ws join
   * branch owns every dot spelling — compact, dot-adjacent, and
   * spaced. Controls: the compact {@code @make("tag")} spelling was
   * consumed whole pre-fix (keep-behavior), and every mis-sliced
   * member keeps its empty parameter list post-fix.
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
    // FIX_24 (the restored FIX_09 A2 ask, bot thread r5045013105 —
    // reclassified surgical after the revert-and-decline rework's
    // charter had folded it into the decoder path): the name loop
    // consumed the '.' WITH the component, so the ws-dot-ws join
    // never ran and the skip ended before the arguments — the
    // annotation's own `make(` was selected as the declaration site
    // and the ("tag") group sliced into the parameters window (the
    // pre-FIX_24 RED receipt: parameters="tag" for the (int x, int y)
    // member). The dot-adjacent, space-after qualified spelling is a
    // NON-escape shape: no fail-close covers it, so the skip itself
    // must consume it whole.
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
   * M1-F (FIX batch M9, family E1 — bot 5045119987; KEPT through the
   * revert-and-decline rework — the containment fix has no dependency
   * on the reverted escape grammar): an anonymous-class method inside
   * an enclosing method that HAS a mirror row. The mirror skips
   * anonymous members (the nameless owner), so the textual row is
   * their ONLY row — but the pre-fix merge's overlap test DROPPED it
   * through the ENCLOSING member's mirror span (the span covers the
   * anonymous body), violating the merge's own contract ("never loses
   * a row the textual layer had"). Post-fix a row whose start sits
   * inside a NESTED TYPE BODY of the mirror member is not covered by
   * it. Controls (probe-receipted shapes): the {@code new Runnable()
   * {} } statement match and the {@code foo(a, b);} call match — both
   * inside the enclosing member's span but OUTSIDE every nested type
   * body — STAY dropped (covered), and the plain sibling keeps its
   * mirror row.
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
   * M1-D (the DECLINE CORRECTION, owner ruling 2026-12-24 — rewritten
   * from the reverted FIX_09 header-bound fix): the mirror's member
   * name is the JLS 3.3 DECODED spelling, so a declaration token
   * spelled with an escape ({@code g\\u0065t}) never matches it in a
   * RAW-text search and the pre-revert slicer fell through the header
   * into the member BODY, FABRICATING a row from the
   * {@code get("call")} call (the m1d RED class). The reverted
   * escape-grammar layer was ruled a scope violation; the DECLINE is
   * the answer: an escape-bearing file's MIRROR table declines
   * wholesale and the merged table IS the textual degradation table.
   */
  @Test
  void m1dEscapedMemberNameDeclinesTheMirrorTable() throws IOException {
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
    assertEquals(SourceMetadataScanner.methods(file), merged,
        "the DECLINE pin: an escape-bearing file's merged table IS the "
            + "textual degradation table — the mirror table declined "
            + "wholesale (pre-decline the fabricated mirror row carried "
            + "parameters=\"call\" from the body call); merged: "
            + merged);
    assertTrue(!merged.isEmpty(),
        "FIX_29 (R6): the DECLINE keeps a NON-EMPTY degradation table — "
            + "the members stay visible through the textual rows, never a "
            + "silent empty skip (the incomplete-scan visibility rule)");
    assertTrue(merged.stream().noneMatch(
            row -> row.parameters().equals("call")),
        "FIX_29 (R6): no FABRICATED row — the pre-decline mirror table "
            + "carried a parameters=\"call\" row sliced from the body "
            + "call get(\"call\"); merged: " + merged);
  }

  /**
   * M1-E (the DECLINE CORRECTION — rewritten from the reverted FIX_09
   * escape-tolerant skip): {@code @ dem\\u006f.make("tag")} decodes to a
   * legal qualified annotation, but the reverted raw-view skip stops
   * at the backslash and exposes the annotation's argument tokens —
   * the DECLINE is the answer: the mirror table declines wholesale.
   */
  @Test
  void m1eEscapedAnnotationQualifierDeclinesTheMirrorTable()
      throws IOException {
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
    assertEquals(SourceMetadataScanner.methods(file), merged,
        "the DECLINE pin: an escape-bearing file's merged table IS the "
            + "textual degradation table (pre-decline the fabricated "
            + "mirror row carried parameters=\"tag\"); merged: "
            + merged);
    assertTrue(!merged.isEmpty(),
        "FIX_29 (R6): the DECLINE keeps a NON-EMPTY degradation table — "
            + "the members stay visible through the textual rows, never a "
            + "silent empty skip (the incomplete-scan visibility rule)");
    assertTrue(merged.stream().noneMatch(
            row -> row.parameters().equals("tag")),
        "FIX_29 (R6): no FABRICATED row — the pre-decline mirror table "
            + "carried a parameters=\"tag\" row sliced from the "
            + "annotation argument; merged: " + merged);
  }

  /**
   * M1-G (the DECLINE CORRECTION — rewritten from the reverted FIX_15
   * escaped-@ fix): JLS 3.3 permits escaping the @ sign itself
   * ({@code \\u0040make({1, 2})} decodes to a legal annotation); the
   * DECLINE is the answer — the mirror table declines wholesale.
   */
  @Test
  void m1gEscapedAtSignAnnotationDeclinesTheMirrorTable()
      throws IOException {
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
    assertEquals(SourceMetadataScanner.methods(file), merged,
        "the DECLINE pin: an escape-bearing file's merged table IS the "
            + "textual degradation table (pre-decline the fabricated "
            + "mirror row carried parameters=\"{1, 2}\"); merged: "
            + merged);
    assertTrue(!merged.isEmpty(),
        "FIX_29 (R6): the DECLINE keeps a NON-EMPTY degradation table — "
            + "the members stay visible through the textual rows, never a "
            + "silent empty skip (the incomplete-scan visibility rule)");
    assertTrue(merged.stream().noneMatch(
            row -> row.parameters().equals("{1, 2}")),
        "FIX_29 (R6): no FABRICATED row — the pre-decline mirror table "
            + "carried a parameters=\"{1, 2}\" row sliced from the "
            + "annotation argument; merged: " + merged);
  }

  /**
   * M1-G2 (the DECLINE CORRECTION — rewritten from the reverted FIX_17
   * whitespace-spelling fix): the WHITESPACE-separated escaped-@
   * spelling {@code \\u0040 make({1, 2})} — the DECLINE is the answer.
   */
  @Test
  void m1g2EscapedAtSignWithWhitespaceDeclinesTheMirrorTable()
      throws IOException {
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
    assertEquals(SourceMetadataScanner.methods(file), merged,
        "the DECLINE pin: an escape-bearing file's merged table IS the "
            + "textual degradation table (pre-decline the fabricated "
            + "mirror row carried parameters=\"{1, 2}\"); merged: "
            + merged);
    assertTrue(!merged.isEmpty(),
        "FIX_29 (R6): the DECLINE keeps a NON-EMPTY degradation table — "
            + "the members stay visible through the textual rows, never a "
            + "silent empty skip (the incomplete-scan visibility rule)");
    assertTrue(merged.stream().noneMatch(
            row -> row.parameters().equals("{1, 2}")),
        "FIX_29 (R6): no FABRICATED row — the pre-decline mirror table "
            + "carried a parameters=\"{1, 2}\" row sliced from the "
            + "annotation argument; merged: " + merged);
  }

  /**
   * M1-I (the DECLINE CORRECTION — rewritten from the reverted FIX_17
   * encoded-dot fix): the ENCODED-DOT qualified spelling
   * {@code @demo\\u002e make("tag")} decodes to the qualified
   * {@code demo.make} — the DECLINE is the answer.
   */
  @Test
  void m1iEncodedDotQualifiedAnnotationDeclinesTheMirrorTable()
      throws IOException {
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
    assertEquals(SourceMetadataScanner.methods(file), merged,
        "the DECLINE pin: an escape-bearing file's merged table IS the "
            + "textual degradation table (pre-decline the fabricated "
            + "mirror rows carried parameters=\"tag\"); merged: "
            + merged);
    assertTrue(!merged.isEmpty(),
        "FIX_29 (R6): the DECLINE keeps a NON-EMPTY degradation table — "
            + "the members stay visible through the textual rows, never a "
            + "silent empty skip (the incomplete-scan visibility rule)");
    assertTrue(merged.stream().noneMatch(
            row -> row.parameters().equals("tag")),
        "FIX_29 (R6): no FABRICATED row — the pre-decline mirror table "
            + "carried parameters=\"tag\" rows sliced from the annotation "
            + "arguments; merged: " + merged);
  }

  /**
   * M1-J (the DECLINE CORRECTION — rewritten from the reverted FIX_23
   * escaped-brace header bound): {@code void g\\u0065t(int real)
   * \\u007b get("call"); \\u007d} decodes to legal CLEAN-compiling
   * Java whose body brace is invisible to the raw-view header scan —
   * the DECLINE is the answer: the mirror table declines wholesale
   * and the merged table IS the textual degradation table.
   */
  @Test
  void m1jEscapedBodyBraceDeclinesTheMirrorTable() throws IOException {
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
    assertEquals(SourceMetadataScanner.methods(file), merged,
        "the DECLINE pin: an escape-bearing file's merged table IS the "
            + "textual degradation table (pre-decline the escaped "
            + "member's mirror row was FABRICATED from the body call — "
            + "parameters=\"call\"); merged: " + merged);
    assertTrue(!merged.isEmpty(),
        "FIX_29 (R6): the DECLINE keeps a NON-EMPTY degradation table — "
            + "the members stay visible through the textual rows, never a "
            + "silent empty skip (the incomplete-scan visibility rule)");
    assertTrue(merged.stream().noneMatch(
            row -> row.parameters().equals("call")),
        "FIX_29 (R6): no FABRICATED row — the pre-decline mirror table "
            + "carried a parameters=\"call\" row sliced from the body "
            + "call get(\"call\"); merged: " + merged);
  }

  /**
   * M1-J2 (the DECLINE CORRECTION control — the over-decline
   * receipt): a PLAIN-named member whose body braces are escaped also
   * loses its MIRROR row under the whole-file decline — the member is
   * plain and its declaration would slice correctly, but the file
   * carries an eligible escape, so the mirror table declines
   * wholesale and the member keeps only its TEXTUAL row. The
   * over-decline is the receipted S2a residual (a) class (a missed
   * mirror row, never a fabrication); pinned here so the direction
   * change stays visible.
   */
  @Test
  void m1j2PlainNameWithEscapedBodyBraceAlsoDeclines() throws IOException {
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
    assertEquals(SourceMetadataScanner.methods(file), merged,
        "the over-decline receipt: even a plain-named member loses its "
            + "mirror row on an escape-bearing file — the whole file "
            + "declines, the textual degradation table stands; merged: "
            + merged);
    assertTrue(!merged.isEmpty(),
        "FIX_29 (R6): the DECLINE keeps a NON-EMPTY degradation table — "
            + "the members stay visible through the textual rows, never a "
            + "silent empty skip (the incomplete-scan visibility rule)");
    assertTrue(merged.stream().noneMatch(
            row -> row.parameters().equals("{1, 2}")),
        "FIX_29 (R6): no FABRICATED row — the escaped-brace annotation "
            + "argument \\u007b1, 2\\u007d never slices into any "
            + "parameters window; merged: " + merged);
  }

  /**
   * M1-J3 (the DECLINE CORRECTION — rewritten from the reverted
   * FIX_23 sibling-sweep pin): the escaped CLOSE PAREN
   * ({@code public void m(int x\\u0029 \\u007b taken(); \\u007d})
   * decodes to legal Java; under the whole-file decline the mirror
   * table never sees the shape at all.
   */
  @Test
  void m1j3EscapedCloseParenDeclinesTheMirrorTable() throws IOException {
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
            + "(JLS 3.3) — the shape was reachable on a CLEAN file");
    List<SourceMetadataScannerState.MethodInfo> merged =
        MirrorMemberExtraction.methods(scanner, file);
    assertEquals(SourceMetadataScanner.methods(file), merged,
        "the DECLINE pin: an escape-bearing file's merged table IS the "
            + "textual degradation table; merged: " + merged);
    assertTrue(!merged.isEmpty(),
        "FIX_29 (R6): the DECLINE keeps a NON-EMPTY degradation table — "
            + "the members stay visible through the textual rows, never a "
            + "silent empty skip (the incomplete-scan visibility rule)");
    assertTrue(merged.stream().noneMatch(
            row -> row.parameters().equals("x")),
        "FIX_29 (R6): no FABRICATED row — the pre-decline shape sliced "
            + "the body call taken(x) into a parameters=\"x\" window; "
            + "merged: " + merged);
  }

  /**
   * M1-F2 (the rework's OCR pass finding 2 — the E1 over-merge, KEPT
   * and PINNED; owner-delegated decision 2026-12-24): the M9
   * nested-body exemption un-covers EVERY textual row whose start
   * sits inside a nested type body — including STATEMENT-MATCH false
   * positives. A {@code foo(a, b);} call inside an ANONYMOUS body
   * (inside a mirror-rowed enclosing member) merges as an extra foo
   * row carrying the call's argument window — the over-merge. PINNED
   * as decline-acceptable, not narrowed: (a) the surviving row is the
   * TEXTUAL layer's own row — the pre-hybrid textual table carried
   * the same false positive to every consumer, so the merged table is
   * at no worse than pre-hybrid noise parity (the M9 exemption
   * restored nested-body parity; it did not introduce the noise);
   * (b) a narrowing would need a statement-vs-member discriminator
   * the textual regex does not have ({@code run() \{ \}} and
   * {@code foo(a, b);} both match its grammar — the m1f anonymous
   * member's ONLY row is the same textual shape), re-risking the m1f
   * loss class the exemption receipts; (c) the direction is
   * decline-safe: an extra candidate row, never a lost one. The
   * OUTSIDE-nested-body statement match stays covered (the m1f
   * control); only the nested-body spelling merges. PROBE receipts
   * (2026-12-24): the over-merge fires ONLY at the line-start
   * spelling — the mid-line {@code \{ foo(a, b); \}} shape never
   * matched the textual regex (probe v1: the call row was absent
   * from the textual table itself); the line-start spelling inside
   * the anonymous body produced the call row and it MERGED (probe
   * v2: the merged table carries both foo rows).
   */
  @Test
  void m1f2StatementMatchInsideAnonymousBodyMergesOverMergeReceipted()
      throws IOException {
    Path root = temp.resolve("m1f2/src/main/java");
    write(root, "demo/HostM1f2.java", """
        package demo;
        public class HostM1f2 {
          int a = 1;
          int b = 2;
          public void outer() {
            Runnable r = new Runnable() {
              @Override
              public void run() {
                foo(a, b);
              }
            };
            r.run();
          }
          public void foo(int x, int y) { }
        }
        """);
    SourceMetadataScanner scanner = scannerFor(root, "m1f2");
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.HostM1f2").orElseThrow();
    JavacSourceSymbolIndex mirror = JavacSourceSymbolIndex.of(scanner.context)
        .orElseThrow();
    assertTrue(mirror.errorCodesFor(
            file.path().toAbsolutePath().normalize()).isEmpty(),
        "mirror pin: the fixture compiles CLEAN — the over-merge is "
            + "reachable on a CLEAN file");
    List<SourceMetadataScannerState.MethodInfo> textual =
        SourceMetadataScanner.methods(file);
    assertEquals(2, textual.stream()
            .filter(row -> row.name().equals("foo")).count(),
        "PROBE receipt: the textual layer DOES produce the nested-body "
            + "call-match row (foo, parameters=\"a, b\") — but ONLY at the "
            + "line-start spelling; the mid-line `{ foo(a, b); }` shape "
            + "never matched (probe v1). textual: " + textual);
    List<SourceMetadataScannerState.MethodInfo> merged =
        MirrorMemberExtraction.methods(scanner, file);
    assertTrue(merged.stream().anyMatch(row -> row.name().equals("run")),
        "the m1f contract holds: the anonymous member's textual row "
            + "SURVIVES the enclosing mirror row; merged: " + merged);
    // The E1 over-merge, observed and PINNED: the foo(a, b) CALL match
    // inside the anonymous body merges as an extra row.
    List<SourceMetadataScannerState.MethodInfo> foos =
        merged.stream().filter(row -> row.name().equals("foo")).toList();
    assertEquals(2, foos.size(),
        "the over-merge PIN: the REAL foo's mirror row AND the "
            + "nested-body call match's textual row both survive — the "
            + "M9 exemption cannot discriminate them (decline-acceptable "
            + "per the cell javadoc; the pre-hybrid textual table carried "
            + "the same false positive); merged: " + merged);
    assertTrue(foos.stream().anyMatch(row -> row.parameters().equals("int x, int y")),
        "the real foo keeps its mirror row");
    assertTrue(foos.stream().anyMatch(row -> row.parameters().equals("a, b")),
        "the call-match row carries the CALL's argument window (a, b) — "
            + "the textual layer's own row, never a mirror fabrication; "
            + "merged: " + merged);
    assertEquals(1, merged.stream()
            .filter(row -> row.name().equals("outer")).count(),
        "the enclosing member keeps exactly its mirror row");
  }

  /**
   * FIX_39 (the ensemble round-2's T3): the m1f2 cell's javadoc and
   * assertion cite a PROBE RECEIPT — "the mid-line
   * {@code \\{ foo(a, b); \\}} shape never matched the textual regex
   * (probe v1: the call row was absent from the textual table
   * itself)" — that no cell pinned. This control cell pins it: the
   * SAME fixture shape with the call spelled MID-LINE (inside
   * braces on one line) produces NO textual call-match row — the
   * textual table carries exactly the REAL foo, and the merged
   * table likewise (no over-merge to receipt). The line-start
   * spelling (m1f2 above) is the only over-merge carrier.
   */
  @Test
  void m1f2bMidLineStatementMatchNeverMatchesTheTextualRegex()
      throws IOException {
    Path root = temp.resolve("m1f2b/src/main/java");
    write(root, "demo/HostM1f2b.java", """
        package demo;
        public class HostM1f2b {
          int a = 1;
          int b = 2;
          public void outer() {
            Runnable r = new Runnable() {
              @Override
              public void run() { foo(a, b); }
            };
            r.run();
          }
          public void foo(int x, int y) { }
        }
        """);
    SourceMetadataScanner scanner = scannerFor(root, "m1f2b");
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.HostM1f2b").orElseThrow();
    JavacSourceSymbolIndex mirror = JavacSourceSymbolIndex.of(scanner.context)
        .orElseThrow();
    assertTrue(mirror.errorCodesFor(
            file.path().toAbsolutePath().normalize()).isEmpty(),
        "mirror pin: the control fixture compiles CLEAN");
    List<SourceMetadataScannerState.MethodInfo> textual =
        SourceMetadataScanner.methods(file);
    assertEquals(1, textual.stream()
            .filter(row -> row.name().equals("foo")).count(),
        "PROBE v1 PINNED: the mid-line `{ foo(a, b); }` shape never "
            + "matched the textual regex — the call row is absent from "
            + "the textual table itself (only the REAL foo remains); "
            + "textual: " + textual);
    List<SourceMetadataScannerState.MethodInfo> merged =
        MirrorMemberExtraction.methods(scanner, file);
    assertEquals(1, merged.stream()
            .filter(row -> row.name().equals("foo")).count(),
        "no over-merge on the mid-line shape — the merged table "
            + "carries exactly the real foo's row; merged: " + merged);
    assertTrue(merged.stream().anyMatch(row -> row.name().equals("run")),
        "the anonymous member's textual row survives as in m1f");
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
