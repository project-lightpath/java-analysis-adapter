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

  /**
   * The per-file AUTHORITY VIEW (item 3): the declaration list actually
   * served, whether the index was made authoritative, and the parsed
   * facts keyed by the declaration start the {@code TypeInfo}s carry —
   * the universe's permits-boundary helpers resolve a declaration's
   * facts without re-slicing text. Fallback channels (parseFailed,
   * implicitClass, containment guard) serve the text list and expose NO
   * facts: the helpers' index reads must fall back to their textual
   * path for those files (the R3 discipline).
   */
  record Authority(
      List<SourceMetadataScannerState.TypeInfo> declarations,
      boolean indexUsed,
      java.util.Map<Integer, PermitsAstIndex.TypeFacts> factsByStart) {}

  private PermitsTypeDeclarations() {}

  /** The authority view for one file (parse + rule in one pass). */
  // RECEIPTED TEST-SEAM HAZARD (the recall-11 twin of the parse(String)
  // warning): this overload's fixed in-memory unit name must NEVER
  // ride the scanner path — javac synthesizes a class from the unit
  // name and the phantom leaks (the item-6 lesson); the production
  // path threads the source-file name. Test-seam only.
  static Authority authority(
      String rawSource, String maskedSource, boolean implicitClass) {
    return authority(rawSource, maskedSource, implicitClass,
        "PermitsAstIndex");
  }

  /**
   * The authority view with the in-memory unit named after the FILE
   * (the #368 item-6 phantom-wrapper defect fix threaded from the
   * scanner's per-file extracts).
   */
  static Authority authority(
      String rawSource, String maskedSource, boolean implicitClass,
      String unitName) {
    return authorityOrText(PermitsAstIndex.parse(rawSource, unitName),
        maskedSource, implicitClass);
  }

  /** The authority rule over pre-parsed facts (the test seam). */
  static Authority authorityOrText(
      PermitsAstIndex.UnitFacts facts, String maskedSource,
      boolean implicitClass) {
    List<SourceMetadataScannerState.TypeInfo> textList =
        SourceMetadataScannerTextLayer08.extractTypeDeclarations(
            maskedSource);
    if (implicitClass || facts.parseFailed()) {
      return new Authority(textList, false, java.util.Map.of());
    }
    java.util.Map<Integer, PermitsAstIndex.TypeFacts> factsByStart =
        new java.util.HashMap<>();
    List<SourceMetadataScannerState.TypeInfo> indexList =
        mapped(facts, maskedSource, factsByStart);
    if (covers(indexList, textList)) {
      return new Authority(indexList, true,
          java.util.Map.copyOf(factsByStart));
    }
    return new Authority(textList, false, java.util.Map.of());
  }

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
    return authorityOrText(facts, maskedSource, implicitClass)
        .declarations();
  }

  private static List<SourceMetadataScannerState.TypeInfo> mapped(
      PermitsAstIndex.UnitFacts facts, String maskedSource,
      java.util.Map<Integer, PermitsAstIndex.TypeFacts> factsByStart) {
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
      if (!kindSpelledAt(maskedSource, start,
          sourceKindSpelling(factsOfType.kind()))) {
        // SYNTHESIZED, not declared: under a 25+ runtime JVM javac wraps
        // a compact-shaped source in an implicit class named after the
        // in-memory unit (probe Item2Probe3: tree [0..77) — a real
        // extent under jvm 27, NOPOS under 25), which would pass the
        // containment guard as a superset and pollute the
        // containing-chain rendering (the j11e lane failure). A real
        // declaration ALWAYS spells its kind keyword at its computed
        // start (unicode-escape-folded, JLS 3.3); a synthesized wrapper
        // never does. The java25-lane compact-unit pass (item 6) must
        // revisit this filter with the file-named unit.
        continue;
      }
      out.add(new SourceMetadataScannerState.TypeInfo(
          kindOf(factsOfType.kind()), factsOfType.simpleName(), start,
          (int) treeEnd - 1));
      factsByStart.put(start, factsOfType);
    }
    return List.copyOf(out);
  }

  /** The kind keyword spelling the source must show at the start. */
  private static String sourceKindSpelling(Tree.Kind kind) {
    return switch (kind) {
      // The computed start points AT the 'i' of "interface" for
      // @interface (the ModifiersTree extent ends after the '@').
      case INTERFACE, ANNOTATION_TYPE -> "interface";
      default -> kindOf(kind);
    };
  }

  /**
   * Whether the kind keyword is spelled at {@code start} in the masked
   * source, folding unicode escapes per JLS 3.3 (escape translation
   * happens before tokenization, so {@code \\u0063lass} IS a class
   * keyword). A bounded lexical fold of a known token — never a syntax
   * parse.
   */
  private static boolean kindSpelledAt(
      String maskedSource, int start, String keyword) {
    if (keyword.isEmpty()) {
      return false;
    }
    int position = start;
    for (int index = 0; index < keyword.length(); index++) {
      if (position >= maskedSource.length()) {
        return false;
      }
      char expected = keyword.charAt(index);
      char actual = maskedSource.charAt(position);
      int consumed = 1;
      if (actual == '\\') {
        int[] folded = foldUnicodeEscape(maskedSource, position);
        if (folded == null) {
          return false;
        }
        actual = (char) folded[0];
        consumed = folded[1];
      }
      if (actual != expected) {
        return false;
      }
      position += consumed;
    }
    return true;
  }

  /**
   * Folds one unicode escape at {@code position}: backslash, one or
   * more LOWERCASE {@code u}s, then exactly four hex digits. RECEIPTED
   * DEVIATION (the recall-9 LOW): this position-based fold does not
   * apply the odd-backslash-run eligibility rule the shared scan
   * (JavaSourceText.transformEligibleUnicodeEscapes) enforces — an
   * escaped-backslash prefix ({@code \\u0063}) folds here where JLS 3.3
   * leaves it literal. Not observable as a false declaration today
   * (a mis-spelled keyword yields no ClassTree, so {@code mapped}
   * never sees it; the wrapper's computed start lands past the run);
   * migrating to the shared scan is registered with the #383
   * sibling sweep. (JLS 3.3
   * — the {@code u} run is UNBOUNDED and lowercase-only; the round-19
   * OCR pass removed the former {@code us < 8} cap, and the round-7
   * pass removed the {@code U} acceptance, which deviated from the
   * spec — javac does not fold {@code \\U0063} spellings). Returns
   * {@code {value, consumed}} or null when malformed.
   */
  private static int[] foldUnicodeEscape(String maskedSource, int position) {
    int cursor = position + 1;
    int us = 0;
    while (cursor < maskedSource.length()
        && maskedSource.charAt(cursor) == 'u') {
      cursor++;
      us++;
    }
    if (us == 0 || cursor + 4 > maskedSource.length()) {
      return null;
    }
    int value = 0;
    for (int digit = 0; digit < 4; digit++) {
      int hex = Character.digit(maskedSource.charAt(cursor + digit), 16);
      if (hex < 0) {
        return null;
      }
      value = (value << 4) | hex;
    }
    return new int[] {value, cursor + 4 - position};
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
