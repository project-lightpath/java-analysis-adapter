package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/**
 * The facts-gated escape-blindness predicate's boundary cells: the
 * requesting-file term of the {@code @Query} admission decline (and
 * any future facts-gated escape consult) turns on WHERE the file's
 * raw JLS 3.3 escapes sit, not on their mere presence — an escape
 * inside an import statement is javac-grounded on the facts lane and
 * never blinds; an escape anywhere else (or a null-facts
 * degradation lane) keeps the blanket blindness. The territory is
 * the ImportFact span, extended forward to the statement's
 * terminating semicolon on the same line ONLY for incomplete
 * recovery spans — a span whose tail already reaches its ';'
 * (javac's end position for a terminated import sits past it) takes
 * no extension; the extension stops at the first line
 * terminator and never past a missing terminator at EOF. Synthetic
 * single-file sources, a null scanner (the memo path's uncached
 * lane — the fileScoped memoization is exercised at the layer seam,
 * where the Spring delegation cells call the guard through the
 * concrete scanner), every spelling written RAW into the fixture
 * (each string literal's {@code \\u} lands as the six-char sequence).
 * The TRUE (blind) cells run the span logic, not the degradation
 * lane: probed — every fixture yields non-null facts (the
 * unterminated shape included), so the assertions pin the territory
 * arithmetic itself.
 */
class MintArbitrationImportGuardsTerritoryTest {

  private static final AtomicInteger SYNTHETIC = new AtomicInteger();

  @Test
  void escapeFreeFileIsNotBlind() {
    assertFalse(blind("import a.B;\nclass Sample { }"),
        "no escapes at all: the predicate is vacuously false");
  }

  @Test
  void emptySourceIsNotBlind() {
    assertFalse(blind(""),
        "the empty source carries no escape: false before any facts consult");
  }

  @Test
  void escapeInsideWellFormedImportIsCovered() {
    assertFalse(blind("import a.B\\u0043;\nclass Sample { }"),
        "the folded segment folds INSIDE the import statement — javac's "
            + "span covers the escape: not blind");
  }

  @Test
  void escapeInClassBodyIsBlind() {
    assertTrue(blind("import a.B;\nclass Sample { @Quer\\u0079 int x; }"),
        "an escape-spelled declaration outside every import territory "
            + "keeps the blanket blindness");
  }

  @Test
  void malformedTailCoveredBySemicolonExtension() {
    assertFalse(blind("import foreign..Q\\u0075ery;\nclass Sample { }"),
        "javac's recovery span stops at the parse error; the same-line "
            + "extension to the terminating semicolon covers the tail — "
            + "the malformed-import sentinel shape is not blind");
  }

  @Test
  void escapePastTheTerminatedLineIsBlind() {
    assertTrue(blind("import foreign..Q\\u0075ery;\n@Quer\\u0079 class Sample { }"),
        "the territory never crosses the line terminator: an escape on "
            + "the NEXT line stays blind");
  }

  @Test
  void escapedBackslashPairIsNotAnEscape() {
    assertFalse(blind("class Sample { String s = \"a\"; }\n// \\\\u0041\n"),
        "an even backslash run is escaped-backslash pairs, never a JLS 3.3 "
            + "escape: not blind");
  }

  @Test
  void multiUEscapeInsideImportIsCovered() {
    assertFalse(blind("import a.B\\uu0043;\nclass Sample { }"),
        "the multi-u escape spelling is eligible and sits inside the "
            + "import statement: not blind");
  }

  @Test
  void unterminatedAtEofStaysBlind() {
    assertTrue(blind("import foreign..Q\\u0075ery"),
        "a missing terminator keeps the span as-is: the forward scan "
            + "finds no terminator, so the malformed tail at EOF stays "
            + "blind (decline-direction)");
  }

  @Test
  void foldedImportKeywordProbed() {
    // The escape IS the keyword's own first char. PROBED: javac folds
    // it before lexing, the import parses, and the reported span
    // starts AT the backslash — the escape sits inside the statement
    // javac itself parsed, so the territory covers it (not blind).
    assertFalse(blind("\\u0069mport a.B;\nclass Sample { }"),
        "the folded keyword's escape sits inside the statement javac "
            + "parsed: not blind");
  }

  @Test
  void terminatedImportDoesNotSwallowSameLineCode() {
    // A terminated span never extends: javac's end position sits past
    // the ';', and a forward scan from there would otherwise reach
    // the NEXT same-line semicolon, covering same-line code as
    // import territory.
    assertTrue(blind("import a.B; class Sample { @Quer\\u0079 int x; }"),
        "the escape beyond the terminated import's span stays blind");
  }

  @Test
  void multiLineWellFormedImportCoversItsFoldedEscape() {
    assertFalse(blind("import a.\nB\\u0043;\nclass Sample { }"),
        "the escape inside the multi-line import's own span is covered");
  }

  @Test
  void crlfTerminatedImportKeepsNextLineEscapesBlind() {
    assertTrue(blind("import a.B;\r\nclass Sample { @Quer\\u0079 int x; }"),
        "a CRLF-terminated import does not extend; the next line's "
            + "escape stays blind");
  }

  @Test
  void foldedSemicolonTerminatorKeepsTheFailOpenCover() {
    // javac folds \u003B to ';' — the import parses CLEANLY, and a
    // clean (non-sentinel) fact means the statement was terminated:
    // the territory is the span itself and the same-line code beyond
    // stays blind (the extension never runs for parsed statements).
    assertTrue(blind("import a.B\\u003B class Sample { @Quer\\u0079 int x; }"),
        "the folded terminator's clean fact ends the territory: "
            + "same-line code beyond stays blind");
  }

  @Test
  void missingSemicolonSameLineDeclarationStopsTheTerritory() {
    // CR 5068448654: the recovery scan STOPS at the following
    // declaration's keyword - the field's semicolon is never the
    // import's terminator, the unestablished boundary keeps the
    // territory at the span, and the body escape stays OUTSIDE
    // (blind, the abstention direction - the pinned fail-open
    // residual closes; the ledger's tracking row retires).
    assertTrue(blind("import a.B class Sample { @Quer\\u0079 int x; }"),
        "the recovery territory stops at the class keyword: the body "
            + "escape is blind");
  }

  @Test
  void recoveryScanDoesNotStopInsideAnIdentifier() {
    // `classx` is ONE token - the keyword prefix inside an identifier
    // never stops the scan, and the malformed tail still extends to
    // the same-line terminator (the malformed-tail cover).
    assertFalse(blind("import a.B classx\\u0043; class Sample { }"),
        "an identifier carrying the keyword as a prefix does not stop "
            + "the recovery scan");
  }

  @Test
  void keywordBeforeTheTerminatorStopsTheRecoveryScan() {
    // `class;` - the keyword token ends at the terminator itself, and
    // the scan stops AT the keyword, never taking that semicolon as
    // the import's (the exact-boundary shape).
    assertTrue(blind("import a.B class; @Quer\\u0079 int x;"),
        "the declaration keyword ends the extension even when the "
            + "terminator immediately follows it");
  }

  @Test
  void braceBeforeTheTerminatorStopsTheRecoveryScan() {
    // An annotation-array `{` on the malformed line is a declaration
    // boundary the keyword arm cannot see - the extension stops at
    // the brace, and the in-brace escape stays outside the territory.
    assertTrue(blind("import a.B @Ann({\\u0031}) class Sample { int x; }"),
        "the opening brace ends the extension before the terminator");
  }

  @Test
  void degenerateImportBodySpanIsTerminatedAndStaysBlind() {
    // PROBED: the `import ;` recovery span includes its semicolon —
    // the terminated rule keeps same-line code outside the territory
    // (the pre-fix forward extension covered it).
    assertTrue(blind("import ; class Sample { @Quer\\u0079 int x; }"),
        "the degenerate body's span is terminated: same-line code "
            + "stays blind");
  }

  private static boolean blind(String source) {
    SourceMetadataScannerState.SourceFile file = territorySource(source);
    return MintArbitrationImportGuards.unicodeEscapeOutsideImports(null, file);
  }

  /** A synthetic single-file source (the extraction-lane test seam's shape). */
  private static SourceMetadataScannerState.SourceFile territorySource(String source) {
    String structural = JavaSourceText.stripComments(source);
    return new SourceMetadataScannerState.SourceFile(
        Path.of("territory" + Math.floorMod(source.hashCode(), Integer.MAX_VALUE)
            + SYNTHETIC.incrementAndGet() + ".java"),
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
}
