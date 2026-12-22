package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.source.tree.Tree;
import java.util.List;
import javax.lang.model.element.Modifier;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * The #368 item-6 COMPACT-UNIT cells (PLAN-368 §5 item 6, §6): the
 * parse-only index under the pinned Temurin 25 lane over compact source
 * files. TAGGED {@code java25} per the #206 lane discipline: un-tagged,
 * the JDK-17 default lane would run these cells against ERRONEOUS trees
 * (the feasibility probe fact 4: a compact unit parses as ERRONEOUS
 * top-level trees under {@code --release 17}; the members ride the
 * implicit class only under 25) and fail {@code make adapter-test}.
 *
 * <p>The PHANTOM-WRAPPER DEFECT closure (the item-2 j11e receipt, the
 * item-6 boundary note): the in-memory parse unit is named after the
 * FILE, so a 25+ JVM's compact-unit implicit class is named after the
 * file too — never the pre-item-6 phantom {@code class
 * PermitsAstIndex}. Probe receipts (pinned Temurin 25.0.5.1+2): the
 * wrapper is {@code [CLASS, file-named, final, TOP_LEVEL, NOPOS
 * extent]}, and the compact file's member declarations ride it as
 * {@code MEMBER} trees carrying their own permits facts.
 *
 * <p>R1 pin: the AUTHORITY rule still routes implicit-class files to
 * the text layer (compact shapes ride this 25 lane; the default scan
 * lane keeps the text extraction for them).
 */
@Tag("java25")
class PermitsIndexCompactUnitTest {

  private static void requireLaneJdk25() {
    assertEquals(25, Runtime.version().feature(),
        "the java25-e2e lane must run under the pinned Temurin 25 "
            + "(make java25-e2e wires it; an IDE run under another JDK is a "
            + "misconfiguration, not a skip condition)");
  }

  @Test
  void compactUnitWrapperIsNamedAfterTheFile() {
    requireLaneJdk25();
    String compact =
        "sealed interface Base permits Usage {}\n"
            + "void main() {\n"
            + "  Base b = null;\n"
            + "}\n";
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(compact,
        "Usage");
    assertFalse(facts.parseFailed());
    assertEquals(2, facts.types().size());
    // The implicit wrapper: named after the FILE (the phantom-wrapper
    // defect closure — pre-item-6 this was 'PermitsAstIndex'), final,
    // top-level, with a NOPOS tree extent.
    PermitsAstIndex.TypeFacts wrapper = facts.types().get(0);
    assertEquals(Tree.Kind.CLASS, wrapper.kind());
    assertEquals("Usage", wrapper.simpleName());
    assertTrue(wrapper.flags().contains(Modifier.FINAL));
    assertEquals(PermitsAstIndex.Nesting.TOP_LEVEL, wrapper.nesting());
    assertTrue(wrapper.treeEnd() < 0);
    // The compact file's member declaration rides the wrapper as a
    // MEMBER tree carrying its own permits facts.
    PermitsAstIndex.TypeFacts base = facts.types().get(1);
    assertEquals(Tree.Kind.INTERFACE, base.kind());
    assertEquals("Base", base.simpleName());
    assertEquals(PermitsAstIndex.Nesting.MEMBER, base.nesting());
    assertTrue(base.sealed());
    assertEquals(1, base.permits().size());
    assertEquals("Usage", base.permits().get(0).spelling());
    assertFalse(base.permits().get(0).malformed());
  }

  @Test
  void compactUnitAuthorityStillRoutesToTheTextLayer() {
    requireLaneJdk25();
    // R1: the fail-closed authority rule serves implicit-class files
    // from the text layer with NO parsed facts — the default scan lane
    // keeps that routing; the file-named unit changes only the parse,
    // never the authority rule.
    String compact = "void main() { class L { } }";
    String masked = JavaSourceText.maskStringLiterals(
        JavaSourceText.stripComments(compact));
    PermitsTypeDeclarations.Authority authority =
        PermitsTypeDeclarations.authority(compact, masked, true,
            "Usage");
    assertFalse(authority.indexUsed());
    assertTrue(authority.factsByStart().isEmpty());
    assertEquals(
        SourceMetadataScannerTextLayer08.extractTypeDeclarations(masked),
        authority.declarations());
  }

  @Test
  void unitNamedAfterTheFileMatchesTheWrapperName() {
    requireLaneJdk25();
    // The unit-name discipline end-to-end: the parse of a compact unit
    // under a DIFFERENT file name synthesizes THAT name's wrapper —
    // the name threading is load-bearing, not incidental.
    String compact = "sealed interface Base permits Helper {}\n"
        + "void main() {}\n";
    PermitsAstIndex.UnitFacts facts = PermitsAstIndex.parse(compact,
        "Helper");
    assertEquals("Helper", facts.types().get(0).simpleName());
    assertEquals(List.of("Helper"),
        facts.types().get(1).permits().stream()
            .map(PermitsAstIndex.PermitsEntry::spelling).toList());
  }
}
