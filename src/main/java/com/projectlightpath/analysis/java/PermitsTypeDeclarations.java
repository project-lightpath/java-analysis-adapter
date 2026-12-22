package com.projectlightpath.analysis.java;

import com.sun.source.tree.Tree;
import java.util.ArrayList;
import java.util.List;

/**
 * The #368 item-2 kind/name authority (PLAN-368 §5 item 2): the
 * type-declaration memo slot's source of {@code TypeInfo} facts becomes
 * the parse-only {@link PermitsAstIndex} — the javac-first ruling's
 * PARSE discipline — with a FAIL-CLOSED authority rule that preserves
 * the text layer exactly wherever the index cannot prove coverage:
 *
 * <p>The index list is authoritative for one file iff (a) the parse
 * produced usable trees (R3: a unit javac cannot parse keeps the current
 * text-layer extraction exactly — no new scan-global diagnostics), (b)
 * the file is NOT an implicitly-declared compact unit (R1: compact
 * shapes ride the java25 lane; under the JDK-17 default lane they parse
 * as ERRONEOUS), and (c) every {@code (kind, name, start, end)} tuple
 * the text layer finds is also in the index list — the swap can only
 * ADD declarations (the sanctioned index-only divergences, e.g.
 * unicode-escaped keywords under JLS 3.3), never silently drop one (the
 * incomplete-scan defect class). Unbalanced sources trigger (c): the
 * regex pairs {@code class A;} with the NEXT declaration's braces while
 * javac trims at the first recovery boundary, so those files keep the
 * text layer whole-file.
 *
 * <p>POSITION CONVENTION (the #368 consumption audit's hard requirement,
 * probe-receipted under pinned Temurin 17.0.21.1+2): {@code start} is
 * the KIND KEYWORD position — {@code headerAtDeclaration},
 * {@code declarationPrefix} and {@code typeAnnotationBlock} index off
 * it — computed as {@code skipWhitespace(masked, modifiersEnd)}: the
 * ModifiersTree extent end is NOPOS {@code -1} exactly when the
 * declaration has no modifiers/annotations, and for
 * {@code @interface} it ends right after the {@code '@'} (the regex's
 * {@code \binterface} match position). {@code end} is the index of the
 * type body's closing {@code '}'}: the character before the ClassTree
 * extent end for every complete declaration; a declaration whose tree
 * does not end at a {@code '}'} has no balanced body and is SKIPPED —
 * the regex's own skip semantics. The kind strings are the regex's
 * spellings ({@code "class"}, {@code "interface"}, {@code "record"},
 * {@code "enum"}), with {@code @interface} mapping to
 * {@code "interface"} — the regex reports annotation types that way
 * (the {@code \binterface} inside {@code @interface} matches), and
 * every {@code type.kind()} consumer branches on those strings.
 */
final class PermitsTypeDeclarations {

  private PermitsTypeDeclarations() {}

  /**
   * The declaration list for one file: the index list when the
   * fail-closed authority rule holds, the text-layer list otherwise.
   */
  static List<SourceMetadataScannerState.TypeInfo> of(
      String rawSource, String maskedSource, boolean implicitClass) {
    return indexOrText(PermitsAstIndex.parse(rawSource), maskedSource,
        implicitClass);
  }

  /**
   * The authority rule, over pre-parsed facts (the test seam: the
   * fallback channels are pinned with fabricated facts rather than
   * relying on javac throwing deterministically).
   */
  static List<SourceMetadataScannerState.TypeInfo> indexOrText(
      PermitsAstIndex.UnitFacts facts, String maskedSource,
      boolean implicitClass) {
    List<SourceMetadataScannerState.TypeInfo> textList =
        SourceMetadataScannerTextLayer08.extractTypeDeclarations(
            maskedSource);
    if (implicitClass || facts.parseFailed()) {
      return textList;
    }
    List<SourceMetadataScannerState.TypeInfo> indexList =
        mapped(facts, maskedSource);
    return covers(indexList, textList) ? indexList : textList;
  }

  private static List<SourceMetadataScannerState.TypeInfo> mapped(
      PermitsAstIndex.UnitFacts facts, String maskedSource) {
    List<SourceMetadataScannerState.TypeInfo> out = new ArrayList<>();
    for (PermitsAstIndex.TypeFacts factsOfType : facts.types()) {
      long modifiersEnd = factsOfType.modifiersEnd();
      int start = modifiersEnd >= 0
          ? SourceMetadataScannerTextLayer03.skipWhitespace(
              maskedSource, (int) modifiersEnd)
          : (int) factsOfType.headerWindow().start();
      long treeEnd = factsOfType.treeEnd();
      if (start < 0 || start >= maskedSource.length() || treeEnd <= start
          || treeEnd > maskedSource.length()
          || maskedSource.charAt((int) treeEnd - 1) != '}') {
        // No balanced body: the regex's own skip semantics.
        continue;
      }
      out.add(new SourceMetadataScannerState.TypeInfo(
          kindOf(factsOfType.kind()), factsOfType.simpleName(), start,
          (int) treeEnd - 1));
    }
    return List.copyOf(out);
  }

  private static String kindOf(Tree.Kind kind) {
    return switch (kind) {
      case CLASS -> "class";
      // The regex reports @interface as "interface" (\binterface inside
      // "@interface"); every type.kind() consumer branches on that.
      case INTERFACE, ANNOTATION_TYPE -> "interface";
      case ENUM -> "enum";
      case RECORD -> "record";
      default -> "";
    };
  }

  /**
   * The containment guard: true iff every text-layer tuple is also an
   * index tuple (multiset-free: starts are unique per declaration).
   */
  private static boolean covers(
      List<SourceMetadataScannerState.TypeInfo> indexList,
      List<SourceMetadataScannerState.TypeInfo> textList) {
    for (SourceMetadataScannerState.TypeInfo type : textList) {
      if (!indexList.contains(type)) {
        return false;
      }
    }
    return true;
  }
}
