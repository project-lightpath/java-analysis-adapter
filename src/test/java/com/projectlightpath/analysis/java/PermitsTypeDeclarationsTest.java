package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.source.tree.Tree;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * The #368 item-2 cells (PLAN-368 §5 item 2): the kind/name migration of
 * {@code extractTypeDeclarations}/{@code TYPE_DECLARATION} to the
 * parse-only {@link PermitsAstIndex}. The swap's authority rule is pinned
 * here BEFORE any behavior change:
 *
 * <p>The index-backed declaration list is authoritative for one file iff
 * (a) the parse produced usable trees (R3: a unit javac cannot parse keeps
 * the current text-layer extraction exactly), (b) the file is NOT an
 * implicitly-declared compact unit (R1: compact shapes ride the java25
 * lane, not the JDK-17 default lane), and (c) every
 * {@code (kind, name, start, end)} tuple the text layer finds is also in
 * the index list — a fail-closed guard: the swap can only ADD
 * declarations (the sanctioned index-only divergences: unicode-escaped
 * keywords), never silently drop one (the incomplete-scan defect class).
 * Unbalanced sources are the guard's real trigger: the text layer pairs a
 * declaration with the NEXT declaration's braces
 * ({@code class A; class B \{}}, both reading into {@code B}'s body),
 * while javac trims at the first recovery boundary — those files keep
 * the text layer whole-file.
 *
 * <p>Position convention (the consumption audit's hard requirement):
 * {@code start} is the KIND KEYWORD position — {@code headerAtDeclaration},
 * {@code declarationPrefix}, and {@code typeAnnotationBlock} all index off
 * it — and {@code end} is the index of the type body's closing
 * {@code '}'}. Probe receipts (pinned Temurin 17.0.21.1+2): the keyword
 * position is {@code skipWhitespace(masked, modifiersEnd)} (the
 * ModifiersTree extent is NOPOS {@code -1} exactly when the declaration
 * has no modifiers/annotations, and for {@code @interface} it ends right
 * after the {@code '@'}), and {@code end = treeEnd - 1} (the character
 * before the ClassTree extent end is the body's closing brace for every
 * complete declaration).
 */
class PermitsTypeDeclarationsTest {

  /** The production masking chain: comments stripped, literals masked. */
  private static String masked(String raw) {
    return JavaSourceText.maskStringLiterals(JavaSourceText.stripComments(raw));
  }

  /** The text layer's own answer — the parity oracle and the fallback. */
  private static List<SourceMetadataScannerState.TypeInfo> textLayer(String masked) {
    return SourceMetadataScannerTextLayer08.extractTypeDeclarations(masked);
  }

  private static SourceMetadataScannerState.TypeInfo type(
      String kind, String name, int start, int end) {
    return new SourceMetadataScannerState.TypeInfo(kind, name, start, end);
  }

  // ------------------------------------------------------------------
  // parity: the index list equals the regex list on clean sources
  // ------------------------------------------------------------------

  @Test
  void cleanSourcesMatchTheRegexTupleForTuple() {
    String raw = String.join("\n",
        "class A{}",
        "public sealed interface I permits A, B { }",
        "final class B implements I { }",
        "public @interface Ann { int permits(); }",
        "record R(int x) { }",
        "enum E { A { void m() { } }, B }",
        "class $D { class In { void m() { class L { } } } }",
        "class X{ }");
    String masked = masked(raw);
    assertEquals(textLayer(masked),
        PermitsTypeDeclarations.of(raw, masked, false));
  }

  @Test
  void decoratedHeadersKeepTheKeywordStartPosition() {
    // start must be the kind keyword — headerAtDeclaration,
    // declarationPrefix and typeAnnotationBlock index off it. Every
    // decoration the probe covered: annotations with arguments,
    // modifiers, comments between modifiers and keyword, sealed.
    String raw = "@Ann(permits = 1) public /* c */ sealed class A permits B { }\n"
        + "@Deprecated\n/* c */\n@interface Foo { }\n"
        + "public /* x */ final class C { static class D { } }";
    String masked = masked(raw);
    List<SourceMetadataScannerState.TypeInfo> expected = textLayer(masked);
    assertEquals(expected, PermitsTypeDeclarations.of(raw, masked, false));
    // and pinned explicitly (not just by list equality): the decorated
    // class A starts AT its keyword, not at the annotation.
    assertEquals(expected.get(0),
        type("class", "A", raw.indexOf("class A"), raw.indexOf('}')));
  }

  @Test
  void atInterfaceKeepsTheRegexInterfaceSpelling() {
    // The TYPE_DECLARATION regex reports @interface as kind "interface"
    // (the \binterface inside "@interface" matches at the 'i'); the
    // ANNOTATION_TYPE tree must map to the SAME string and the same
    // start — the consumption audit's isConcreteType /
    // isImmediatelyEnclosedByInterface contract.
    String raw = "public @interface Foo { } @interface Bar { int x(); }";
    String masked = masked(raw);
    assertEquals(List.of(
        type("interface", "Foo", 8, 24),
        type("interface", "Bar", 27, 52)),
        PermitsTypeDeclarations.of(raw, masked, false));
  }

  // ------------------------------------------------------------------
  // sanctioned divergences (index-only, never text-only)
  // ------------------------------------------------------------------

  @Test
  void unicodeEscapedClassKeywordIsIndexOnly() {
    // JLS 3.3 escape translation happens before tokenization: javac sees
    // the class, the \bclass\b regex on the masked source cannot. The
    // index-only direction is the sanctioned fix (the item-1 shadow-parity
    // receipt pinned the divergence pre-swap).
    String raw = "\\u0063lass U { }";
    String masked = masked(raw);
    assertTrue(textLayer(masked).isEmpty());
    assertEquals(List.of(type("class", "U", 0, 15)),
        PermitsTypeDeclarations.of(raw, masked, false));
  }

  @Test
  void unicodeEscapedInteriorKeywordLetterStillFolds() {
    // The fold's interior-escape shape (JLS 3.3): the escape may sit
    // anywhere in the keyword — boundary probe for kindSpelledAt.
    String raw = "cla\\u0073s V { }";
    String masked = masked(raw);
    assertTrue(textLayer(masked).isEmpty());
    assertEquals(List.of(type("class", "V", 0, 15)),
        PermitsTypeDeclarations.of(raw, masked, false));
  }

  @Test
  void uppercaseUEscapeIsRejectedNeverFolded() {
    // JLS 3.3: only lowercase 'u' folds — javac reports \U0063 as an
    // illegal escape (probed) yet synthesizes a recovered ClassTree;
    // the pin holds the end-to-end outcome: the erroneous spelling
    // yields NO declaration on any path (today the body check drops
    // the recovered tree before kindSpelledAt; the fold itself now
    // refuses the uppercase spelling too — guard against a future
    // admission route).
    String raw = "\\U0063lass U { }";
    String masked = masked(raw);
    assertEquals(List.of(), PermitsTypeDeclarations.of(raw, masked, false));
  }

  @Test
  void commentedOutDeclarationIsInvisibleOnBothLayers() {
    // Through the PRODUCTION chain the comment is stripped before the
    // regex runs, so the text layer does not see the ghost either — the
    // item-1 raw-string divergence disappears on the memo-slot path.
    String raw = "class Real { } /* class Ghost { } */";
    String masked = masked(raw);
    assertEquals(textLayer(masked),
        PermitsTypeDeclarations.of(raw, masked, false));
    assertEquals(List.of(type("class", "Real", 0, 13)),
        PermitsTypeDeclarations.of(raw, masked, false));
  }

  // ------------------------------------------------------------------
  // recovery shapes: unbalanced sources keep the text layer (the guard)
  // ------------------------------------------------------------------

  @Test
  void unbalancedSourcesKeepTheTextLayerWholeFile() {
    // The text layer pairs 'class A;' and 'class B {' with later braces
    // (both span into C's body); javac skips A (no body) and B
    // (unterminated) and trims C at the FIRST '}'. The index list lacks
    // the A and B tuples, so the containment guard keeps the text-layer
    // list for the whole file — never a silent loss.
    String raw = String.join("\n",
        "class A; ",
        "class B {",
        "class C { } }",
        "class D { void m() { } }");
    String masked = masked(raw);
    List<SourceMetadataScannerState.TypeInfo> textList = textLayer(masked);
    assertEquals(4, textList.size());
    assertEquals(textList, PermitsTypeDeclarations.of(raw, masked, false));
  }

  @Test
  void indexTrimsRecoveryAtTheFirstBraceBoundary() {
    // The index-level facts behind the guard (pinned so the mapping's
    // skip/trim rules are observable, not just the fallback): the
    // INDEX list carries all four trees — A ends at its ';' (treeEnd
    // past it), B is unterminated (its recovery spans into C's
    // region; the MAPPING skips it: no balanced body), C is trimmed
    // at its FIRST '}' (the mismatched-brace probe), D closes at its
    // own '}'. The (start, window-end, treeEnd) tuples pin the
    // skip/trim EXTENTS themselves (the fresh-eyes Minor 4 fix).
    String raw = String.join("\n",
        "class A; ",
        "class B {",
        "class C { } }",
        "class D { void m() { } }");
    List<PermitsAstIndex.TypeFacts> facts =
        PermitsAstIndex.parse(raw).types();
    assertEquals(4, facts.size());
    assertEquals("A", facts.get(0).simpleName());
    assertEquals(0, (int) facts.get(0).headerWindow().start());
    assertEquals(raw.indexOf(';'), (int) facts.get(0).headerWindow().end());
    assertEquals("B", facts.get(1).simpleName());
    assertEquals(raw.indexOf("class B"),
        (int) facts.get(1).headerWindow().start());
    assertEquals(raw.indexOf('{'), (int) facts.get(1).headerWindow().end());
    assertEquals("C", facts.get(2).simpleName());
    assertEquals(raw.indexOf("class C"),
        (int) facts.get(2).headerWindow().start());
    assertEquals(raw.indexOf('{', raw.indexOf("class C")),
        (int) facts.get(2).headerWindow().end());
    assertEquals(raw.indexOf('}', raw.indexOf("class C")),
        (int) facts.get(2).treeEnd() - 1);
    assertEquals("D", facts.get(3).simpleName());
    assertEquals(raw.lastIndexOf('}'), (int) facts.get(3).treeEnd() - 1);
  }

  // ------------------------------------------------------------------
  // the fail-closed authority rule
  // ------------------------------------------------------------------

  @Test
  void parseFailureFallsBackToTheTextLayer() {
    // R3: a unit javac cannot make usable trees of keeps the current
    // text-layer extraction exactly.
    String masked = masked("class A { }");
    List<SourceMetadataScannerState.TypeInfo> textList = textLayer(masked);
    assertEquals(textList,
        PermitsTypeDeclarations.indexOrText(
            new PermitsAstIndex.UnitFacts(List.of(), true),
            masked, false));
  }

  @Test
  void indexLossOfARegexDeclarationFallsBackToTheTextLayer() {
    // The containment guard: whenever the index list would DROP a tuple
    // the regex found (recovery collapse), the whole file keeps the
    // text-layer list — never a silent loss.
    String masked = masked("class A { } class B { }");
    List<SourceMetadataScannerState.TypeInfo> textList = textLayer(masked);
    PermitsAstIndex.TypeFacts onlyB = new PermitsAstIndex.TypeFacts(
        Tree.Kind.CLASS, "B", "B", PermitsAstIndex.Nesting.TOP_LEVEL,
        Set.of(), false, false, null, List.of(), List.of(),
        new PermitsAstIndex.Span(12, 23), 0, -1, 23,
        false, List.of(), List.of(), "B");
    assertEquals(textList,
        PermitsTypeDeclarations.indexOrText(
            new PermitsAstIndex.UnitFacts(List.of(onlyB), false),
            masked, false));
  }

  @Test
  void synthesizedImplicitWrapperIsNeverADeclaration() {
    // The JDK-27 lane receipt (probe Item2Probe3, jvm 27.0.1.0.3): for a
    // COMPACT-SHAPED source javac synthesizes an implicit top-level class
    // named after the in-memory unit (tree [0..len) — a REAL extent,
    // unlike JDK 25's NOPOS), which would pass the containment guard and
    // pollute the containing-chain rendering ("PermitsAstIndex$Helper",
    // the j11e failure). The mapping's structural filter: a declaration
    // whose computed keyword position does not spell its kind keyword
    // (unicode-escape-folded, JLS 3.3) does not exist in the source —
    // the regex finds no such declaration either, so the guard sees
    // parity without the phantom.
    String raw = "void main() { }\nclass Helper {\n"
        + "  public static void main(String[] args) { }\n}\n";
    String masked = masked(raw);
    int end = 77; // the probe receipt: both trees end at 77, before the trailing \n
    PermitsAstIndex.TypeFacts wrapper = new PermitsAstIndex.TypeFacts(
        Tree.Kind.CLASS, "PermitsAstIndex", "PermitsAstIndex",
        PermitsAstIndex.Nesting.TOP_LEVEL,
        Set.of(javax.lang.model.element.Modifier.FINAL),
        false, false, null, List.of(), List.of(),
        new PermitsAstIndex.Span(0, end), 0, -1, end,
        false, List.of(), List.of(), "PermitsAstIndex");
    PermitsAstIndex.TypeFacts helper = new PermitsAstIndex.TypeFacts(
        Tree.Kind.CLASS, "Helper", "PermitsAstIndex$Helper",
        PermitsAstIndex.Nesting.MEMBER,
        Set.of(), false, false, null, List.of(), List.of(),
        new PermitsAstIndex.Span(16, end), 0, -1, end,
        false, List.of(), List.of(), "PermitsAstIndex.Helper");
    List<SourceMetadataScannerState.TypeInfo> expected = textLayer(masked);
    assertEquals(List.of(type("class", "Helper", 16, 76)), expected);
    assertEquals(expected,
        PermitsTypeDeclarations.indexOrText(
            new PermitsAstIndex.UnitFacts(List.of(wrapper, helper), false),
            masked, false));
  }

  @Test
  void implicitClassRoutingKeepsTheTextLayer() {
    // R1: a compact unit parses as ERRONEOUS under the JDK-17 default
    // lane (the members ride the implicit class only under JDK 25), so
    // the slot routes implicit-class files to the text layer.
    String raw = "void main() { class L { } }";
    String masked = masked(raw);
    assertEquals(textLayer(masked),
        PermitsTypeDeclarations.of(raw, masked, true));
  }

  @Test
  void enumConstantBodiesAreNeverDeclarations() {
    // javac recovery represents an enum-constant body as an UNNAMED
    // enum-shaped tree; the index skips it exactly like the regex (which
    // finds no \benum\s+Name in the body).
    String raw = "enum E { A { void m() { } }, B }";
    String masked = masked(raw);
    assertEquals(textLayer(masked),
        PermitsTypeDeclarations.of(raw, masked, false));
    assertEquals(List.of(type("enum", "E", 0, 31)),
        PermitsTypeDeclarations.of(raw, masked, false));
  }

  // ------------------------------------------------------------------
  // item 3 plumbing: the authority view the universe helpers read
  // ------------------------------------------------------------------

  @Test
  void authorityExposesFactsKeyedByDeclarationStart() {
    // The universe's permits-boundary helpers look a declaration's
    // parsed facts up by the SAME start the TypeInfo list carries, so
    // every helper's (file, type) pair resolves to its TypeFacts without
    // re-slicing text.
    String raw = "sealed interface I permits A, B { }";
    String masked = masked(raw);
    PermitsTypeDeclarations.Authority authority =
        PermitsTypeDeclarations.authority(raw, masked, false);
    assertTrue(authority.indexUsed());
    int start = authority.declarations().get(0).start();
    assertEquals("I", authority.factsByStart().get(start).simpleName());
    assertTrue(authority.factsByStart().get(start).sealed());
    assertEquals(2,
        authority.factsByStart().get(start).permits().size());
  }

  @Test
  void authorityMarksFallbackWithNoFacts() {
    // The fail-closed channels (parseFailed, implicitClass, containment
    // guard) serve the TEXT list and expose NO facts: the universe's
    // index reads must fall back to the textual path for those files,
    // never read facts that were not made authoritative.
    String masked = masked("class A { } class B { }");
    PermitsAstIndex.TypeFacts onlyB = new PermitsAstIndex.TypeFacts(
        Tree.Kind.CLASS, "B", "B", PermitsAstIndex.Nesting.TOP_LEVEL,
        Set.of(), false, false, null, List.of(), List.of(),
        new PermitsAstIndex.Span(12, 23), 0, -1, 23,
        false, List.of(), List.of(), "B");
    PermitsTypeDeclarations.Authority guardFallback =
        PermitsTypeDeclarations.authorityOrText(
            new PermitsAstIndex.UnitFacts(List.of(onlyB), false),
            masked, false);
    assertFalse(guardFallback.indexUsed());
    assertTrue(guardFallback.factsByStart().isEmpty());
    assertEquals(2, guardFallback.declarations().size());
    String compactMasked = masked("void main() { class L { } }");
    PermitsTypeDeclarations.Authority implicit =
        PermitsTypeDeclarations.authority(
            "void main() { class L { } }", compactMasked, true);
    assertFalse(implicit.indexUsed());
    assertTrue(implicit.factsByStart().isEmpty());
  }

  @Test
  void containmentGuardDegradesOnlyJavacRejectedSources() {
    // S1a increment 6 (PLAN-434-S1 §2.4, the WBU fallback
    // retirement's coverage receipt): the guard's REAL-source trigger
    // is the javac-REJECTED semi-body shape — `class A;` parses with
    // trees, but javac trims at the recovery boundary while the regex
    // pairs A with B's braces, so the text tuple set is not covered
    // and the file degrades whole (indexUsed=false, NO facts, the
    // text list served). Every javac-VALID probed shape keeps the
    // index authoritative: comment-resident lookalikes never reach
    // the text list (the authority parses the comment-stripped
    // structural source), unicode-escaped keywords are the sanctioned
    // SUPERSET direction, and unterminated braces or stray brackets
    // stay covered — the WBU modifier consults reach the FACTS arm
    // for every parse-recoverable unit, the regex arms fire only in
    // the degradation lane.
    String semi = "class A;\nclass B { }";
    PermitsTypeDeclarations.Authority rejected =
        PermitsTypeDeclarations.authority(semi, masked(semi), false);
    assertFalse(rejected.indexUsed(), "the semi-body shape degrades");
    assertTrue(rejected.factsByStart().isEmpty());
    assertEquals(textLayer(masked(semi)), rejected.declarations());
    for (String raw : List.of(
        "/* class Fake { } */\nsealed class Base { }",
        "// class Fake { }\nsealed class Base { }",
        "sealed \\u0063lass Esc { }",
        "sealed class A { class B { }",
        "class A { }\n)\nclass B { }",
        "record R(int x) { }\nclass B { }",
        "class A { Object o = new Object() { class Deep { } }; }",
        "class $Base { }")) {
      PermitsTypeDeclarations.Authority valid =
          PermitsTypeDeclarations.authority(raw, masked(raw), false);
      assertTrue(valid.indexUsed(),
          "javac-valid shape must stay index-owned: " + raw);
      for (SourceMetadataScannerState.TypeInfo type
          : valid.declarations()) {
        assertTrue(valid.factsByStart().containsKey(type.start()),
            "served start must carry facts: " + type.name());
      }
    }
  }

  @Test
  void authorityCarriesImportFactsWhenIndexUsed() {
    // S1a (#403): the index-used Authority exposes the unit's import
    // facts (file-keyed — the import readers' lane); the fallback
    // channels expose NONE (the R3 discipline: import reads fall back
    // to the textual arms, never read facts that were not made
    // authoritative).
    PermitsTypeDeclarations.Authority indexed =
        PermitsTypeDeclarations.authority(
            "import p.Holder;\nimport static p.Holder.CONST;\n"
                + "class A { }",
            masked("import p.Holder;\nimport static p.Holder.CONST;\n"
                + "class A { }"), false);
    assertTrue(indexed.indexUsed());
    assertEquals(2, indexed.imports().size());
    assertFalse(indexed.imports().get(0).staticImport());
    assertEquals("p.Holder", indexed.imports().get(0).qualifiedName());
    assertTrue(indexed.imports().get(1).staticImport());
    assertEquals("p.Holder.CONST",
        indexed.imports().get(1).qualifiedName());
    PermitsTypeDeclarations.Authority fallback =
        PermitsTypeDeclarations.authority(
            "%%%%%%", masked("%%%%%%"), false);
    assertTrue(fallback.imports().isEmpty());
  }
}
