package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import javax.lang.model.element.Modifier;
import com.sun.source.tree.Tree;
import org.junit.jupiter.api.Test;

/**
 * The #368 item-1 RED/GREEN cells for the parse-only permits AST index:
 * every fact the permits-family migration re-derives from javac trees
 * (kind, name, modifiers, clause names, permits boundaries, malformed
 * flags, error positions) is pinned here BEFORE any behavior swap, per
 * PLAN-368 §5 item 1 ("index built, shadow-read, asserted"). The index
 * is PARSE-ONLY: {@code task.parse()} is invoked and {@code analyze()}
 * never is (the 2026-12-18 parser-selection ruling's HARD requirement).
 */
class PermitsAstIndexTest {

  @Test
  void deeplyNestedSourceDegradesFailClosedNeverThrows() {
    // THROW-ONLY pin: parseFailed vs recovered depends on the JVM's
    // thread stack at runtime — the cell pins containment (never an
    // escaping throw) and accepts either degraded outcome.
    String deep = "class A {" + "void m(){int x=(".repeat(50_000)
        + "1" + ")".repeat(50_000) + ";}}";
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(deep);
    assertTrue(facts.parseFailed() || facts.types().size() <= 1);
  }

  // ------------------------------------------------------------------
  // import facts
  // ------------------------------------------------------------------

  @Test
  void allFourImportFormsAreExact() {
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "import java.util.List;\n"
            + "import java.util.*;\n"
            + "import static p.Holder.CONST;\n"
            + "import static p.Holder.*;\n"
            + "class C {}");
    List<PermitsAstIndex.ImportFact> imports = facts.imports();
    assertEquals(4, imports.size());
    assertEquals(new PermitsAstIndex.ImportFact(
        false, "java.util.List", false, false, 0, 22), imports.get(0));
    assertEquals(new PermitsAstIndex.ImportFact(
        false, "java.util", true, false, 23, 42), imports.get(1));
    assertEquals(new PermitsAstIndex.ImportFact(
        true, "p.Holder.CONST", false, false, 43, 72), imports.get(2));
    assertEquals(new PermitsAstIndex.ImportFact(
        true, "p.Holder", true, false, 73, 98), imports.get(3));
  }

  @Test
  void whitespaceSpelledImportParsesClean() {
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "import  p . Holder . * ;\nclass C {}");
    assertEquals(1, facts.imports().size());
    assertEquals("p.Holder", facts.imports().get(0).qualifiedName());
    assertTrue(facts.imports().get(0).onDemand());
    assertFalse(facts.parseFailed());
  }

  @Test
  void ignorableCharImportNameIsCanonical() {
    // javac itself drops identifier-ignorable controls during lexing —
    // the tree name is already canonical; no normalization pass needed.
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "import jakart\\u0000a.b.C;\nclass C {}");
    assertEquals(1, facts.imports().size());
    assertEquals("jakarta.b.C", facts.imports().get(0).qualifiedName());
    assertFalse(facts.imports().get(0).errorSentinel());
    assertFalse(facts.parseFailed());
  }

  @Test
  void keywordDotImportYieldsErrorSentinel() {
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "import static.other.*;\nclass C {}");
    assertEquals(1, facts.imports().size());
    assertTrue(facts.imports().get(0).errorSentinel());
  }

  @Test
  void escapedKeywordImportYieldsErrorSentinel() {
    // The regex layer was blind to this shape (JLS 3.3 folds before
    // lexing).
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "import stat\\u0069c.other.*;\nclass C {}");
    assertEquals(1, facts.imports().size());
    assertTrue(facts.imports().get(0).errorSentinel());
  }

  @Test
  void commentResidentImportLookalikeNeverParses() {
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "// import static p.Holder.*;\nclass C {}");
    assertEquals(0, facts.imports().size());
  }

  // --- boundary set: the slice distinguisher ---

  @Test
  void completedImportWithTrailingBoundaryErrorIsNotSentinel() {
    // The illegal-# error starts exactly at the import's exclusive
    // end; the slice ends with ';' (a completed import) — the boundary
    // error is OUTSIDE the import.
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "import p.Holder;#class C {}");
    assertEquals(1, facts.imports().size());
    assertFalse(facts.imports().get(0).errorSentinel(),
        "a completed import's boundary-adjacent error is not its own");
    assertEquals("p.Holder", facts.imports().get(0).qualifiedName());
  }

  @Test
  void singleCharNameWithBoundaryErrorIsNotSentinel() {
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "import p.S;#class C {}");
    assertEquals(1, facts.imports().size());
    assertFalse(facts.imports().get(0).errorSentinel());
  }

  @Test
  void eofMissingSemicolonStaysSentinel() {
    // The error sits AT the boundary on an INCOMPLETE tree — the
    // slice ends without ';' so the boundary error counts (fail-closed).
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "import p.Holder");
    assertEquals(1, facts.imports().size());
    assertTrue(facts.imports().get(0).errorSentinel());
  }

  @Test
  void eofBareNameStaysSentinel() {
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse("import p");
    assertEquals(1, facts.imports().size());
    assertTrue(facts.imports().get(0).errorSentinel());
  }

  @Test
  void eofEmptyBodyStaysSentinel() {
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse("import ");
    assertEquals(1, facts.imports().size());
    assertTrue(facts.imports().get(0).errorSentinel());
  }

  @Test
  void midSpanErrorStaysSentinel() {
    // The error sits INSIDE the span — in-span under any boundary
    // rule (the fail-open check).
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "import p..A;class C {}");
    assertEquals(1, facts.imports().size());
    assertTrue(facts.imports().get(0).errorSentinel());
  }

  @Test
  void missingSemiThenCleanImportSentinelsOnlyTheFirst() {
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "import p.Holder\nimport q.B;\nclass C {}");
    assertEquals(2, facts.imports().size());
    assertTrue(facts.imports().get(0).errorSentinel());
    assertFalse(facts.imports().get(1).errorSentinel(),
        "a clean import after a sentinel sibling stays clean");
  }

  @Test
  void trailingDotFamilyStaysSentinel() {
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "import p.A.;class C {}");
    assertEquals(1, facts.imports().size());
    assertTrue(facts.imports().get(0).errorSentinel());
  }

  @Test
  void commentTrailingCompletedImportStaysClean() {
    // A COMPLETED import's span ends at the ';' and EXCLUDES trailing
    // comments (only incomplete spans swallow them) — the boundary
    // error at 16 sits outside [0,11), so the import stays clean.
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "import p.A; //c\n#class C {}");
    assertEquals(1, facts.imports().size());
    assertFalse(facts.imports().get(0).errorSentinel());
    assertEquals("p.A", facts.imports().get(0).qualifiedName());
  }

  @Test
  void bodyErrorRidesSeparatelyFromImportFacts() {
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "import p.Holder;\nclass C { int x = ; }");
    assertEquals(1, facts.imports().size());
    assertFalse(facts.imports().get(0).errorSentinel());
    assertEquals("p.Holder", facts.imports().get(0).qualifiedName());
  }

  // ------------------------------------------------------------------
  // kind / name / modifiers
  // ------------------------------------------------------------------

  @Test
  void kindAndNameComeFromTheTreeNotTheRegex() {
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "sealed interface I permits A, B {}");
    PermitsAstIndex.TypeFacts iface = facts.types().get(0);
    assertEquals(Tree.Kind.INTERFACE, iface.kind());
    assertEquals("I", iface.simpleName());
    assertTrue(iface.sealed());
    assertFalse(iface.nonSealed());
  }

  @Test
  void modifierFlagsAreStructuralNotTextual() {
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "public sealed abstract class N permits C1 {}");
    PermitsAstIndex.TypeFacts n = facts.types().get(0);
    assertEquals(Tree.Kind.CLASS, n.kind());
    assertTrue(n.sealed());
    assertTrue(n.flags().contains(javax.lang.model.element.Modifier.ABSTRACT));
    assertTrue(n.flags().contains(javax.lang.model.element.Modifier.PUBLIC));
  }

  @Test
  void commentIsNeverASealedModifier() {
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "/* sealed */ class C {}");
    assertFalse(facts.types().get(0).sealed());
    assertEquals(0, facts.types().get(0).parseErrorsInHeader());
  }

  @Test
  void unicodeEscapedSealedKeywordIsSealed() {
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "\u0073ealed interface U1 permits V {}");
    assertTrue(facts.types().get(0).sealed());
  }

  @Test
  void nonSealedIsTheExactTokenOnly() {
    PermitsAstIndex.UnitFacts clean = PermitsAstIndex.parse(
        "sealed interface I {} non-sealed class C3 extends I {}");
    assertTrue(clean.types().get(1).nonSealed());
    PermitsAstIndex.UnitFacts spaced = PermitsAstIndex.parse(
        "sealed interface I {} non - sealed class C1 extends I {}");
    // The spaced form is NOT the non-sealed token (JLS 3.2): the type
    // parses WITHOUT the flag and with its extends fact intact — the
    // principled fact the consumer-side modifier gate declines on. The
    // parse error lands in the ERRONEOUS region BEFORE the declaration,
    // outside this type's header window (the no-poisoning rule).
    PermitsAstIndex.TypeFacts c1 = spaced.types().get(1);
    assertFalse(c1.nonSealed());
    assertEquals("I", c1.extendsClause());
    assertEquals(0, c1.parseErrorsInHeader());
  }

  // ------------------------------------------------------------------
  // clause facts
  // ------------------------------------------------------------------

  @Test
  void interfaceSupertypesLiveInTheImplementsClause() {
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "sealed interface M extends I, J {}");
    PermitsAstIndex.TypeFacts m = facts.types().get(0);
    assertNull(m.extendsClause());
    assertEquals(List.of("I", "J"), m.implementsClause());
  }

  // ------------------------------------------------------------------
  // #368 item 4: clean-name supertype entries + the locallyEnclosed
  // fact (the probe receipts ground every shape)
  // ------------------------------------------------------------------

  @Test
  void annotatedSupertypeEntryCarriesTheCleanName() {
    // Probe receipt: `extends @Deprecated Base` parses as
    // AnnotatedTypeTree wrapping the IDENTIFIER — the clean name is the
    // underlying identifier, never the annotation-prefixed render.
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "class A extends @Deprecated Base {}");
    List<PermitsAstIndex.SupertypeEntry> entries =
        facts.types().get(0).extendsEntries();
    assertEquals(1, entries.size());
    assertTrue(entries.get(0).extractable());
    assertTrue(entries.get(0).simple());
    assertEquals("Base", entries.get(0).spelling());
    assertEquals("Base", entries.get(0).dottedForm());
  }

  @Test
  void arraySupertypeEntryIsNeverExtractable() {
    // #448 premise pin: admissibleEntries
    // excludes ARRAY entries through extractability alone — the filter
    // is `extractable && !wildcardPresent`, so this cell mechanically
    // pins the array⇒!extractable invariant the filter rests on: a
    // parser change that made array entries extractable would
    // silently admit the array's clean spelling at every EXCLUDE
    // consumer, the fail-open direction. Probe receipt: `implements
    // I[], J` parses clean with the array entry spelling=<>,
    // extractable=false, arrayPresent=true; javac attributes
    // "unexpected type / required: class / found: I[]".
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "class C implements I[], J {}");
    List<PermitsAstIndex.SupertypeEntry> entries =
        facts.types().get(0).implementsEntries();
    assertEquals(0, facts.types().get(0).parseErrorsInHeader());
    assertEquals(2, entries.size());
    assertFalse(entries.get(0).extractable());
    assertTrue(entries.get(0).arrayPresent());
    assertFalse(entries.get(0).wildcardPresent());
    assertEquals("", entries.get(0).spelling());
    assertTrue(entries.get(1).extractable());
    assertEquals("J", entries.get(1).spelling());
  }

  @Test
  void wildcardSupertypeEntryIsExtractableWithTheCleanName() {
    // #448 premise pin (the wildcard twin of the array cell): a DIRECT
    // wildcard entry is EXTRACTABLE with the clean base spelling —
    // admissibleEntries' !wildcardPresent conjunct is what excludes
    // it, never extractability. Probe receipt: `class Sib extends G<?>
    // implements SI` parses clean (parseErrorsInHeader == 0) with the
    // extends entry spelling=G, extractable=true, wildcardPresent=true;
    // javac attributes "unexpected type / required: class or interface
    // without bounds / found: ?".
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "class Sib extends G<?> implements SI {}");
    PermitsAstIndex.TypeFacts sib = facts.types().get(0);
    assertEquals(0, sib.parseErrorsInHeader());
    assertTrue(sib.extendsEntries().get(0).extractable());
    assertTrue(sib.extendsEntries().get(0).wildcardPresent());
    assertFalse(sib.extendsEntries().get(0).arrayPresent());
    assertEquals("G", sib.extendsEntries().get(0).spelling());
    assertEquals("SI", sib.implementsEntries().get(0).spelling());
  }

  @Test
  void qualifiedWildcardSupertypeEntryIsNeverAdmitted() {
    // #448 premise pin (the qualifier-wildcard shape): a STATIC
    // member selected from a PARAMETERIZED qualifier is extractable
    // with the clean dotted spelling while javac attribution-rejects
    // the selection ("cannot select a static class from a
    // parameterized type") — the scan descends the entry-level
    // member-select into the qualifier so its type-argument wildcard
    // flags the entry. A NON-STATIC inner class selected WITHIN its
    // enclosing context is legal there yet flagged too — the parse
    // scan is blind to the target's staticness, a registered
    // over-reject (retain, the safe direction). The NESTED argument
    // form with a non-static Inner (Wrap<Outer<?>.Inner>) is legal
    // Java and must NOT flag; its STATIC-member variant is rejected
    // but rides the registered argument-position residual — only
    // direct argument wildcards and entry-level member-selects are
    // scanned.
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "class Sib extends p.Outer<?>.Inner implements SI {}");
    PermitsAstIndex.TypeFacts sib = facts.types().get(0);
    assertEquals(0, sib.parseErrorsInHeader());
    assertTrue(sib.extendsEntries().get(0).extractable());
    assertTrue(sib.extendsEntries().get(0).wildcardPresent());
    assertFalse(sib.extendsEntries().get(0).arrayPresent());
    assertEquals("p.Outer.Inner",
        sib.extendsEntries().get(0).spelling());
    assertEquals("SI", sib.implementsEntries().get(0).spelling());
    // The nested argument form stays UNFLAGGED (legal Java): the
    // argument list scan flags only DIRECT wildcards.
    PermitsAstIndex.UnitFacts nested = PermitsAstIndex.parse(
        "class Sib extends G<p.Outer<?>.Inner> implements SI {}");
    assertFalse(nested.types().get(0).extendsEntries().get(0)
        .wildcardPresent());
    assertEquals("G", nested.types().get(0).extendsEntries().get(0)
        .spelling());
    // The PARAMETERIZED-WRAPPER form of the qualified shape flags too:
    // the wrapper's base is an entry-level member-select whose
    // qualifier carries the wildcard (javac: "cannot select a static
    // class from a parameterized type").
    PermitsAstIndex.UnitFacts wrapped = PermitsAstIndex.parse(
        "class Sib extends p.Outer<?>.Inner<String> implements SI {}");
    assertTrue(wrapped.types().get(0).extendsEntries().get(0)
        .wildcardPresent());
    assertEquals("p.Outer.Inner",
        wrapped.types().get(0).extendsEntries().get(0).spelling());
    // The ENCLOSING-CONTEXT over-reject pin: a NON-STATIC inner
    // class selected within its own enclosing type is LEGAL Java yet
    // flagged (the scan's staticness blindness — retain, the safe
    // direction).
    PermitsAstIndex.UnitFacts enclosing = PermitsAstIndex.parse(
        "class Outer<T> { class Inner {}"
            + " class Inner2 extends Outer<?>.Inner {} }");
    PermitsAstIndex.TypeFacts inner2 =
        enclosing.types().stream()
            .filter(t -> "Inner2".contentEquals(t.simpleName()))
            .findFirst().orElseThrow();
    assertTrue(inner2.extendsEntries().get(0).wildcardPresent());
    assertEquals("Outer.Inner",
        inner2.extendsEntries().get(0).spelling());
    // REGISTERED-RESIDUAL CONTROLS (javac-rejected, NO reachable
    // wildcard): a parameterized qualifier without a first-level
    // wildcard argument stays unflagged — outside the kinds.
    PermitsAstIndex.UnitFacts plainQualifier = PermitsAstIndex.parse(
        "class Sib extends G<String>.H implements SI {}");
    assertFalse(plainQualifier.types().get(0).extendsEntries().get(0)
        .wildcardPresent());
    PermitsAstIndex.UnitFacts nestedQualifier = PermitsAstIndex.parse(
        "class Sib extends G<L<?>>.H implements SI {}");
    assertFalse(nestedQualifier.types().get(0).extendsEntries().get(0)
        .wildcardPresent());
  }

  @Test
  void genericSupertypeEntryCarriesTheBaseName() {
    // Probe receipt: `extends Base<String>` parses as
    // ParameterizedTypeTree carrying the identifier as its type — the
    // clean name excludes the type argument the way the text
    // tokenizer's stripBalancedGenericArguments includes it (parity).
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "class B extends Base<String> implements p.I<java.util.List<String>> {}");
    PermitsAstIndex.TypeFacts b = facts.types().get(0);
    assertEquals("Base", b.extendsEntries().get(0).spelling());
    assertEquals("p.I", b.implementsEntries().get(0).spelling());
    assertFalse(b.implementsEntries().get(0).simple());
  }

  @Test
  void annotatedQualifierIsRebuiltOutOfTheMemberSelectSlice() {
    // Probe receipt: `extends @Deprecated p.Base` parses as
    // MEMBER_SELECT(expr=ANNOTATED_TYPE) whose RENDER includes the
    // annotation — the clean dotted form is rebuilt from the tree
    // parts, never sliced from the render.
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "class H extends @Deprecated p.Base {}");
    List<PermitsAstIndex.SupertypeEntry> entries =
        facts.types().get(0).extendsEntries();
    assertTrue(entries.get(0).extractable());
    assertFalse(entries.get(0).simple());
    assertEquals("p.Base", entries.get(0).spelling());
    assertEquals("p.Base", entries.get(0).dottedForm());
  }

  @Test
  void unicodeEscapedSupertypeNameIsFolded() {
    // JLS 3.3: escape translation precedes tokenization — the
    // IdentifierTree name is the FOLDED spelling.
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "class S extends B\\u0061se {}");
    assertEquals("Base",
        facts.types().get(0).extendsEntries().get(0).spelling());
  }

  @Test
  void recoveredGenericSupertypeEntryKeepsTheCleanName() {
    // Probe receipt: `extends Base<` recovers a ParameterizedTypeTree
    // with a clean type but ERROR arguments — the clean-name descent
    // still yields `Base`; the (ERROR) type arguments are not part of
    // the name. A shape whose name tree is NEITHER an identifier nor a
    // member-select would carry no extractable name — the classpath
    // ignore the sibling gates already apply.
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "class G extends Base< {}");
    List<PermitsAstIndex.SupertypeEntry> entries =
        facts.types().get(0).extendsEntries();
    assertEquals(1, entries.size());
    assertTrue(entries.get(0).extractable());
    assertEquals("Base", entries.get(0).spelling());
  }

  @Test
  void localAndMemberOfLocalDeclarationsAreLocallyEnclosed() {
    // Probe receipts: a direct local parses as LOCAL nesting; a member
    // of a local class as MEMBER with a LOCAL ancestor — the
    // locallyEnclosed fact is the parsed counterpart of the textual
    // containment walk (self or any enclosing class is LOCAL).
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "class Outer { void m() {"
            + " class L extends Base {}"
            + " class M { class Sib extends Base {} }"
            + " class T { class U { class Deep extends Base {} } }"
            + "} } class Base {}");
    assertFalse(facts.types().get(0).locallyEnclosed());
    assertTrue(facts.types().get(1).locallyEnclosed());
    assertTrue(facts.types().get(2).locallyEnclosed());
    assertTrue(facts.types().get(3).locallyEnclosed());
    assertTrue(facts.types().get(4).locallyEnclosed());
    assertTrue(facts.types().get(5).locallyEnclosed());
    assertTrue(facts.types().get(6).locallyEnclosed());
    assertFalse(facts.types().get(7).locallyEnclosed());
  }

  @Test
  void memberOfNonLocalDeclarationIsNotLocallyEnclosed() {
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "class Outer { class Inner { class Deep {} } }");
    for (PermitsAstIndex.TypeFacts type : facts.types()) {
      assertFalse(type.locallyEnclosed());
    }
  }

  @Test
  void anonymousBodyEnclosureIsLocallyEnclosed() {
    // The review F-1 pin (the M1 widening's load-bearing divergence): a
    // class declared inside an ANONYMOUS body parses locallyEnclosed=TRUE
    // (an unnamed ClassTree with LOCAL nesting sits in its parent chain)
    // while the textual named-type containment walk can never see the
    // enclosure — the fact the resolveDotted/permits-identity local gates
    // now read (reverting them fails zero tests without this pin).
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "class O { class Member {} void m() {"
            + " new Object() { class Deep extends Base {} };"
            + "} } class Base {}");
    PermitsAstIndex.TypeFacts deep = facts.types().stream()
        .filter(t -> "Deep".equals(t.simpleName())).findFirst().orElseThrow();
    assertTrue(deep.locallyEnclosed());
    PermitsAstIndex.TypeFacts member = facts.types().stream()
        .filter(t -> "Member".equals(t.simpleName())).findFirst().orElseThrow();
    assertFalse(member.locallyEnclosed());
  }

  @Test
  void annotatedImplementsEntriesCarryCleanNames() {
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "class F implements @Deprecated Base, java.io.Serializable {}");
    List<PermitsAstIndex.SupertypeEntry> entries =
        facts.types().get(0).implementsEntries();
    assertEquals(2, entries.size());
    assertEquals("Base", entries.get(0).spelling());
    assertEquals("java.io.Serializable", entries.get(1).spelling());
    assertFalse(entries.get(1).simple());
  }

  @Test
  void qualifiedPermitsEntriesKeepTheirSpellingAndDottedForm() {
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "sealed interface I permits p.A, q.B, C {}");
    List<PermitsAstIndex.PermitsEntry> permits = facts.types().get(0).permits();
    assertEquals(3, permits.size());
    assertFalse(permits.get(0).simple());
    assertEquals("p.A", permits.get(0).spelling());
    assertEquals("p.A", permits.get(0).dottedForm());
    assertTrue(permits.get(2).simple());
    assertEquals("C", permits.get(2).spelling());
    assertEquals("C", permits.get(2).dottedForm());
    assertTrue(permits.stream().noneMatch(PermitsAstIndex.PermitsEntry::malformed));
  }

  @Test
  void literalDollarPermitsEntriesParseNatively() {
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "sealed interface I permits A$B, C$D$E {}");
    assertEquals(List.of("A$B", "C$D$E"),
        facts.types().get(0).permits().stream()
            .map(PermitsAstIndex.PermitsEntry::spelling).toList());
  }

  @Test
  void commentBetweenPermitsEntriesIsTransparent() {
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "sealed interface I permits A, /* c */ B {}");
    assertEquals(List.of("A", "B"),
        facts.types().get(0).permits().stream()
            .map(PermitsAstIndex.PermitsEntry::spelling).toList());
  }

  // ------------------------------------------------------------------
  // malformed permits (the empty-identifier mapping)
  // ------------------------------------------------------------------

  @Test
  void emptyPermitsClauseIsMalformed() {
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "sealed interface I permits {}");
    List<PermitsAstIndex.PermitsEntry> permits = facts.types().get(0).permits();
    assertEquals(1, permits.size());
    assertTrue(permits.get(0).malformed());
  }

  @Test
  void doubleCommaPermitsIsMalformedAtTheEmptyEntry() {
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "sealed interface I permits A,, B {}");
    List<PermitsAstIndex.PermitsEntry> permits = facts.types().get(0).permits();
    assertEquals(3, permits.size());
    assertFalse(permits.get(0).malformed());
    assertTrue(permits.get(1).malformed());
    assertFalse(permits.get(2).malformed());
  }

  @Test
  void semicolonPermitsIsMalformed() {
    // PLAN-368 §6's named shape, individually pinned (the review F7
    // closure): `permits ;` recovers an empty/malformed entry the
    // malformed gate declines on.
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "sealed interface I permits ; {}");
    List<PermitsAstIndex.PermitsEntry> permits = facts.types().get(0).permits();
    assertTrue(permits.isEmpty() || permits.stream()
        .anyMatch(PermitsAstIndex.PermitsEntry::malformed),
        "the `permits ;` shape must never validate as a clean list: "
            + permits);
  }

  @Test
  void braceTailPermitsIsMalformed() {
    // PLAN-368 §6's named shape, individually pinned (the review F7
    // closure): `permits {` — the recovery must never produce a clean
    // validated list (the textual malformedPermitsIndex's own
    // raison d'être, the R351-6 receipt).
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "sealed interface I permits {");
    List<PermitsAstIndex.PermitsEntry> permits = facts.types().get(0).permits();
    assertTrue(permits.isEmpty() || permits.stream()
        .anyMatch(PermitsAstIndex.PermitsEntry::malformed),
        "the `permits {` shape must never validate as a clean list: "
            + permits);
  }

  @Test
  void stringLiteralBracesNeverTerminateTheHeaderWindow() {
    // The review F1 closure (the fresh-eyes M2 hardening): braces and
    // semicolons inside a header ANNOTATION's string literals — and
    // the unbalanced parens inside them — never terminate or poison
    // the header window; the recovery error of a broken extends
    // clause stays INSIDE the window and the attribution declines
    // (probe receipts: the paren-shield alone covered the
    // annotation-argument braces; the literal mask closes the
    // string-literal shapes).
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "@SuppressWarnings(\"x{\") class U extends B) {}");
    assertTrue(facts.types().get(0).parseErrorsInHeader() > 0,
        "the string-literal brace must not truncate the window — the"
            + " unbalanced-paren error stays attributed");
    PermitsAstIndex.UnitFacts poisoned = PermitsAstIndex.parse(
        "@SuppressWarnings(\"(()\") class V extends B) {}");
    assertTrue(poisoned.types().get(0).parseErrorsInHeader() > 0,
        "an unbalanced paren inside an annotation string cannot poison"
            + " the paren shield");
  }

  @Test
  void commentParenNeverElevatesTheHeaderShield() {
    // CodeRabbit r5019256419 (the retained second finding): for
    // `class Base /* ( */ { void m() { x = ; } }` the comment
    // parenthesis kept parenDepth above zero, the window ran past the
    // body into the method, and the BODY diagnostic became a header
    // error — the permits gate rejected an otherwise unchanged
    // superclass read. Comments are stripped (offset-preserving)
    // BEFORE the literal mask now: the paren never exists, the window
    // ends at the real body brace, and the body error stays outside.
    String src = "class Base /* ( */ { void m() { x = ; } }";
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(src);
    PermitsAstIndex.TypeFacts base = facts.types().get(0);
    assertEquals(0, base.parseErrorsInHeader(),
        "the method-body error must stay OUTSIDE the header window —"
            + " the comment paren never elevates the shield");
    assertEquals(src.indexOf('{'), (int) base.headerWindow().end(),
        "the window ends at the real body brace (offset-preserving"
            + " strip)");
  }

  @Test
  void commentBraceNeverTerminatesTheHeaderWindow() {
    // The r5019256419 mirror direction: a `{` INSIDE a comment at
    // paren depth zero pre-fix TERMINATED the window early (the
    // annotation-style truncation the M2 receipt pinned for string
    // literals, on the comment carrier) — a header recovery error
    // landed OUTSIDE the truncated window and flowed the error-typed
    // CU toward a definite verdict. Post-fix the comment is gone
    // before the scan and the window ends at the real brace.
    String src = "class U /* { */ extends B) { }";
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(src);
    PermitsAstIndex.TypeFacts u = facts.types().get(0);
    assertTrue(u.parseErrorsInHeader() > 0,
        "the unbalanced-paren recovery error stays INSIDE the window —"
            + " the comment brace must not truncate it (pre-fix: the"
            + " comment's '{' at depth 0 ended the window early)");
    assertEquals("B", u.extendsClause());
  }

  @Test
  void commentQuoteNeverOpensABogusLiteralSpan() {
    // The strip-before-mask ORDERING probe: a quote character inside
    // a comment must not open a literal span in the masker (a
    // literal-first order would mask real code after the comment as
    // literal interior and degrade every downstream window); with
    // comments stripped first the quote never reaches the masker and
    // the body error stays outside the window.
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "class A /* \" */ { void m() { x = ; } }");
    assertEquals(0, facts.types().get(0).parseErrorsInHeader(),
        "a quote inside a comment is comment interior — never a"
            + " literal opener; the body error stays outside the"
            + " window");
  }

  @Test
  void adjacentNamesCollapseWithAMalformedMarker() {
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "sealed interface I permits A B {}");
    PermitsAstIndex.TypeFacts t = facts.types().get(0);
    assertTrue(t.permits().size() < 2 || t.permits().stream()
        .anyMatch(PermitsAstIndex.PermitsEntry::malformed));
    assertTrue(t.parseErrorsInHeader() > 0);
  }

  // ------------------------------------------------------------------
  // error attribution: the HEADER WINDOW rule (PLAN-368 §4)
  // ------------------------------------------------------------------

  @Test
  void unbalancedParenErrorFallsInsideTheExtendsHeaderWindow() {
    String src = "class U extends B) {}";
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(src);
    PermitsAstIndex.TypeFacts u = facts.types().get(0);
    assertEquals("B", u.extendsClause());
    assertTrue(u.parseErrorsInHeader() > 0);
    // The header window is declaration start to clause end (the clauseEnd
    // discipline), NOT the extends tree extent: the round-3 receipt pins the
    // error at position 17, exactly AT the extent boundary [16..17] but
    // inside the window [0..19).
    assertTrue(u.headerWindow().start() < 17 && 17 < u.headerWindow().end(),
        "window=" + u.headerWindow());
  }

  @Test
  void unrelatedUnitErrorNeverPoisonsThePermitsRead() {
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "sealed interface I permits A {} class Broken { void m() { x = ; } }");
    PermitsAstIndex.TypeFacts i = facts.types().get(0);
    assertEquals(List.of("A"), i.permits().stream()
        .map(PermitsAstIndex.PermitsEntry::spelling).toList());
    assertEquals(0, i.parseErrorsInHeader());
  }

  @Test
  void noUsableTreesMeansParseFailedNotSilent() {
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse("%%%%%%");
    assertTrue(facts.parseFailed() || facts.types().isEmpty());
  }

  // ------------------------------------------------------------------
  // nesting path (the canonical-name discipline)
  // ------------------------------------------------------------------

  @Test
  void nestingPathSeparatesTopLevelMemberAndLocal() {
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse("""
        class Outer {
          static class Inner {
            sealed interface S permits Outer.Path {}
          }
          class Path {}
          void m() {
            final class Local implements Outer.Path {}
          }
        }""");
    List<PermitsAstIndex.TypeFacts> types = facts.types();
    assertEquals(5, types.size());
    assertEquals("Outer", types.get(0).simpleName());
    assertEquals(PermitsAstIndex.Nesting.TOP_LEVEL, types.get(0).nesting());
    assertEquals(PermitsAstIndex.Nesting.MEMBER, types.get(1).nesting());
    assertEquals("Outer$Inner", types.get(1).binaryName());
    assertEquals(PermitsAstIndex.Nesting.MEMBER, types.get(2).nesting());
    assertEquals("Outer$Inner$S", types.get(2).binaryName());
    assertEquals(PermitsAstIndex.Nesting.MEMBER, types.get(3).nesting());
    assertEquals(PermitsAstIndex.Nesting.LOCAL, types.get(4).nesting());
    assertEquals(List.of("Outer.Path"),
        types.get(2).permits().stream()
            .map(PermitsAstIndex.PermitsEntry::dottedForm).toList());
  }

  @Test
  void kindsBeyondClassAndInterfaceAreRecorded() {
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(
        "enum E { A } record R(int x) {} @interface An {}");
    assertEquals(Tree.Kind.ENUM, facts.types().get(0).kind());
    assertEquals(Tree.Kind.RECORD, facts.types().get(1).kind());
    assertEquals(Tree.Kind.ANNOTATION_TYPE, facts.types().get(2).kind());
  }

  // ------------------------------------------------------------------
  // item 1 shadow-parity: the index covers every type the text layer
  // sees before any behavior swap (no silent loss), and its two
  // documented divergences are pinned in BOTH directions
  // ------------------------------------------------------------------

  private static List<String> textLayerKinds(String source) {
    return SourceMetadataScannerTextLayer08.extractTypeDeclarations(source)
        .stream().map(t -> t.kind() + ":" + t.name()).sorted().toList();
  }

  private static List<String> indexKinds(
      PermitsAstIndex.UnitFacts facts, boolean topOnly) {
    return facts.types().stream()
        .filter(t -> !topOnly
            || t.nesting() == PermitsAstIndex.Nesting.TOP_LEVEL)
        .map(t -> textKindOf(t.kind()) + ":" + t.simpleName()).sorted()
        .toList();
  }

  private static String textKindOf(Tree.Kind kind) {
    return switch (kind) {
      case CLASS -> "class";
      case INTERFACE -> "interface";
      case RECORD -> "record";
      case ENUM -> "enum";
      case ANNOTATION_TYPE -> "@interface";
      default -> kind.toString();
    };
  }

  @Test
  void shadowParityIndexCoversEveryTextLayerTypeOnCleanSources() {
    for (String source : new String[] {
        "class A {} interface B {} enum C { X } record D(int x) {}",
        "sealed interface I permits A {} non-sealed class A implements I {}",
        "class A$B {} class C$D$E {}",
        "class Outer { static class Inner { class Deep {} } void m() {} }",
        "class A<T extends B> extends C implements D {}"}) {
      PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(source);
      List<String> index = indexKinds(facts, false);
      List<String> text = textLayerKinds(source);
      for (String entry : text) {
        assertTrue(index.contains(entry),
            "index lost " + entry + " for source: " + source);
      }
    }
  }

  @Test
  void shadowParityAnnotationTypesAreIndexOnly() {
    // The text layer's TYPE_DECLARATION regex has no @interface arm:
    // the index sees MORE, never less.
    String source = "@interface An {} class A {}";
    assertTrue(textLayerKinds(source).stream()
        .noneMatch(s -> s.startsWith("@interface")));
    assertTrue(indexKinds(PermitsAstIndex.parse(source), false)
        .contains("@interface:An"));
  }

  @Test
  void shadowParityCommentedOutClassIsIndexInvisible() {
    // The text layer matches 'class X {' inside comments (no masking in
    // extractTypeDeclarations); the index never does. Pinned as the
    // deliberate divergence the migration removes.
    String source = "class A {} /* class Ghost { } */";
    assertTrue(textLayerKinds(source).contains("class:Ghost"));
    assertFalse(indexKinds(PermitsAstIndex.parse(source), false)
        .contains("class:Ghost"));
  }

  @Test
  void shadowParityUnicodeEscapedKeywordIsIndexOnly() {
    String source = "\\u0063lass A {}";
    // The text layer's \\bclass\\b cannot match the escaped spelling.
    assertTrue(textLayerKinds(source).isEmpty());
    assertEquals(List.of("class:A"),
        indexKinds(PermitsAstIndex.parse(source), false));
  }
}
