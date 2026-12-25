package com.projectlightpath.analysis.java;

import com.projectlightpath.analysis.java.SourceMetadataScannerState.MethodInfo;
import com.projectlightpath.analysis.java.SourceMetadataScannerState.SourceFile;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * PLAN-354 §5.2 Phase C (R5): the MIRROR-PRIMARY member table for the
 * three mint-path {@code methods(file)} consumers —
 * {@code InjectionMemberScanning.methodInjectionPoints},
 * {@code FrameworkBeanScanning.addProducerCandidates}, and
 * {@code FrameworkRouteScanning} (the W4 census; every other
 * {@code methods(file)} consumer keeps the textual table, each
 * divergence receipted in the plan's coverage map).
 *
 * <p>The HYBRID (the plan's own design, not a drop-in swap): the
 * mirror supplies the member IDENTITY table — name, owner, start/end
 * positions, {@code $}-names native and join-free — and the textual
 * layer keeps its block/parameter SLICING, keyed by the mirror's
 * positions (probe W2: {@code MemberPosition.startOffset} spans
 * annotations+modifiers — {@code Trees.getSourcePositions
 * ().getStartPosition} — so the block slice is recoverable, and the
 * parameter text is the balanced-paren interior after the name
 * token). Row anchors keep the TEXTUAL convention — the preceding
 * {@code [;{}\\n]} delimiter, never the annotation. DIVERGENCE
 * RECEIPT (FIX batch M1, superseding the earlier "byte-identical
 * rows" claim): the rows are byte-identical in {@code name},
 * {@code annotationBlock}, {@code start}, and {@code line} — every
 * field the three consumers read for identity and slicing — but
 * DIVERGE in {@code end} (the mirror's member endOffset: the body
 * end, vs the textual regex's header end) and {@code parameters}
 * (the balanced-paren interior, vs the textual regex's own
 * truncation on malformed shapes — a correctness improvement: the
 * pre-fix sentinel conflation could slice the member BODY into
 * {@code parameters}; the {@code FallBackToTextual} pins compare
 * start/annotationBlock/parameters/returnType, and every comparison
 * cell pins the exact expected fields). Downstream block-parsing is
 * untouched: the rows are
 * {@link SourceMetadataScannerState.MethodInfo}-shaped.
 *
 * <p>Gates (compiled-state, the Phase-B accessor): the mirror table
 * drives when the mirror is usable AND the file is
 * {@code COMPILED_CLEAN} or {@code COMPILED_ERRORS} — a
 * {@code COMPILED_ERRORS} file's members are still indexed
 * ({@code analyze()} recovers; the P0 receipt) and still matter for
 * REGISTRY-path facts; the wildcard arbiter declines those files
 * wholesale, so mirror-error members never reach a wildcard consult.
 * {@code NOT_COMPILED} (flag-off, mirror-unavailable, buildFailed,
 * releaseClamped — the {@link MintArbitration#mirrorCompiledStateOf}
 * gate) degrades to the textual table, keeping flag-off deployments
 * byte-identical (the DD-001 accepted consequence; the c3 pin).
 * ESCAPE FAIL-CLOSE (the DECLINE CORRECTION, at the head of
 * {@link #methods}): an escape-bearing file ALSO degrades to the
 * textual table — the mirror's positions are faithful (javac
 * DECODES the escape) but the SLICER's locating scans read the raw
 * masked source, so an escape-spelled header boundary or name
 * token could slice the WRONG window (the m1d/m1e/m1g/m1g2/m1i/m1j
 * receipts); the textual table is the decline direction (FIX batch
 * M9 / the DECLINE CORRECTION — the receipted over-decline leaves
 * the escaped members with NO row at all, never a fabricated one).
 *
 * <p>Per-member degradation (probe W2 receipts): synthetic members
 * (enum {@code values}/{@code valueOf}) carry a {@code null} position
 * and implicit constructors carry point spans
 * ({@code endOffset == -1}, anchored at the CLASS keyword — no member
 * block to slice); the textual layer has no row for either shape, so
 * they are skipped here. Members of ANONYMOUS types are skipped (the
 * nameless owner; the position-based anonymous gates at the consumers
 * decline their textual rows anyway). A member whose slicing fails
 * (unlocatable name token, unbalanced parameter list) is dropped —
 * the decline direction; any TEXTUAL row covering the same member
 * survives through the merge below (the overlap test compares the
 * row's OWN span, never its anchor — see mergeWithTextual), so the
 * degradation table never loses a row the textual layer had.
 *
 * <p>THE MERGE: the returned table is the mirror rows PLUS every
 * textual row whose OWN span overlaps no mirror member span — a
 * textual row for a member the mirror also rows always covers the
 * member it matched (its match starts at or before the mirror's
 * startOffset and its header end lies inside the span), so
 * surviving textual rows are exactly the degradation shapes above
 * (slicing-failed members, error-tree members with NOPOSITION ends,
 * initializer-block
 * false positives the consumers already decline positionally). No
 * scan-global diagnostic is added anywhere in this class (the plan's
 * acceptance: degradation visibility rides the Phase-B non-blocking
 * channel; the {@code ServiceLoaderDescriptorScanner.isUnique}
 * blast radius stays nil).
 */
final class MirrorMemberExtraction {

  private MirrorMemberExtraction() {}

  /** The mirror-primary member table for the three mint-path consumers. */
  static List<MethodInfo> methods(SourceMetadataScanner scanner, SourceFile file) {
    if (MintArbitration.mirrorCompiledStateOf(scanner, file)
        == JavacSourceSymbolIndex.CompiledState.NOT_COMPILED) {
      return SourceMetadataScanner.methods(file);
    }
    // DECLINE CORRECTION (owner ruling 2026-12-24, the revert-and-decline
    // rework of the FIX_09/FIX_15/FIX_17/FIX_23 escape-grammar layer): an
    // eligible JLS 3.3 escape ANYWHERE in the requesting file's raw
    // source makes its raw-text member slicing unfaithful — the mirror's
    // member names are the DECODED spellings while the slicer locates
    // them in the RAW text, so an escaped declaration token never
    // matches and the unbounded scans fell through into the member
    // BODY, fabricating parameters/annotationBlock windows from body
    // calls and annotation arguments (the m1d/m1e/m1g/m1g2/m1i/m1j RED
    // receipts — the primary bug class on COMPILED_CLEAN files). The
    // fix layer that taught the slicer the escape grammar was ruled a
    // scope violation; the DECLINE is the answer instead: an
    // escape-bearing file's MIRROR table declines wholesale and the
    // merged table is the textual degradation table (the over-decline
    // is the receipted S2a residual (a) class — a benign escape in a
    // string literal or local variable now costs the file its mirror
    // rows; a missed mirror row is decline-direction, never a
    // fabrication). The textual layer never saw the escaped spellings
    // either, so those members lose their row entirely — the same
    // verdict the reverted fix layer produced, without the grammar.
    if (MintArbitrationImportGuards.unicodeEscapePresent(scanner, file)) {
      return SourceMetadataScanner.methods(file);
    }
    Optional<JavacSourceSymbolIndex> mirror =
        JavacSourceSymbolIndex.of(scanner.context);
    if (mirror.isEmpty()) {
      // Defensive parity with the compiled-state gate (same memoized
      // lookup); unreachable when the state already returned CLEAN/ERRORS.
      return SourceMetadataScanner.methods(file);
    }
    return mergeWithTextual(
        mirrorRows(mirror.get(), file), file, SourceMetadataScanner.methods(file));
  }

  /** Slices one {@link MethodInfo} per usable mirror member, in source order. */
  private static List<MethodInfo> mirrorRows(
      JavacSourceSymbolIndex index, SourceFile file) {
    String raw = file.source();
    // The locating scan runs on the LITERAL-MASKED STRUCTURAL source
    // (comments blanked, literal interiors blanked — both
    // length-preserving, so offsets are shared with the raw source):
    // a comment or string spelling "name(" can never fabricate a
    // declaration site. Text is sliced from the RAW source — the
    // textual layer's own discipline (masked for matching, raw for
    // slicing).
    String masked =
        SourceMetadataScannerFileExtracts.of(file).literalMaskedSource();
    List<MethodInfo> rows = new ArrayList<>();
    for (JavacSourceSymbolIndex.TypeInfo type : index.typesIn(file.path())) {
      if ("ANONYMOUS".equals(type.nestingKind())) {
        continue;
      }
      for (JavacSourceSymbolIndex.MemberInfo member : type.members()) {
        if (!member.kind().equals("method") && !member.kind().equals("constructor")) {
          continue;
        }
        JavacSourceSymbolIndex.MemberPosition position = member.position();
        if (position == null
            || position.startOffset() < 0
            || position.endOffset() < 0
            || position.startOffset() >= position.endOffset()
            || position.endOffset() > raw.length()) {
          continue;
        }
        MethodInfo row =
            sliceRow(file, raw, masked, member, (int) position.startOffset(),
                (int) position.endOffset());
        if (row != null) {
          rows.add(row);
        }
      }
    }
    rows.sort(Comparator.comparingInt(MethodInfo::start));
    return rows;
  }

  /**
   * The TEXTUAL anchor convention for one member start offset: the
   * METHOD regex's match begins at the member's preceding
   * {@code [;{}\\n]} delimiter (the first member inside a body starts
   * AT the opening brace), never at the annotation — so mirror rows
   * keep the textual {@code start} (and the block slice that hangs
   * off it) byte-identical for every member the textual layer also
   * matched (the pins compare start/annotationBlock/parameters/
   * returnType — the {@code end} divergence is receipted on the class
   * javadoc). The rewind
   * runs on the masked source (blanked comments count as whitespace,
   * exactly as the textual regex saw it) and takes the LEFTMOST
   * anchor: the non-whitespace char before the member's whitespace
   * run when it is a delimiter, else the first newline in the run,
   * else the member start itself (the degenerate degradation — a
   * member never follows a non-delimiter token).
   */
  private static int textualAnchor(String masked, int startOffset) {
    int index = startOffset;
    int firstNewline = -1;
    while (index > 0
        && Character.isWhitespace(masked.charAt(index - 1))) {
      if (masked.charAt(index - 1) == '\n') {
        firstNewline = index - 1;
      }
      index--;
    }
    if (index == 0) {
      return 0;
    }
    char previous = masked.charAt(index - 1);
    if (previous == ';' || previous == '{' || previous == '}') {
      return index - 1;
    }
    return firstNewline >= 0 ? firstNewline : startOffset;
  }

  /**
   * Slices the annotation block and parameter text for one mirror
   * member, or returns null when the slicing fails (the decline
   * direction; the merge restores any textual row covering the span).
   * FIX batch M1 (PLAN-354 §5.5): the {@code closeParen} unbalanced
   * sentinel ({@code end}) is NOT a matched position — the pre-fix
   * {@code close = closeParen(...) - 1} conflated it with a genuine
   * {@code )} at the last span position and sliced the member BODY
   * into {@code parameters} (a fabricated-parameter mint window on
   * COMPILED_ERRORS files — the primary bug class), so the guard now
   * ALSO requires {@code masked.charAt(close) == ')'}.
   */
  private static MethodInfo sliceRow(
      SourceFile file,
      String raw,
      String masked,
      JavacSourceSymbolIndex.MemberInfo member,
      int startOffset,
      int endOffset) {
    int start = textualAnchor(masked, startOffset);
    int nameStart = declarationNameStart(masked, startOffset, endOffset, member.name());
    if (nameStart < 0) {
      return null;
    }
    int open = skipWhitespace(masked, nameStart + member.name().length(), endOffset);
    if (open < 0 || open >= endOffset || masked.charAt(open) != '(') {
      return null;
    }
    int close = closeParen(masked, open, endOffset) - 1;
    if (close < open || close >= endOffset || masked.charAt(close) != ')') {
      return null;
    }
    String annotationBlock = raw.substring(start, nameStart);
    String parameters = raw.substring(open + 1, close);
    int annotationOffset = annotationBlock.indexOf('@');
    int lineOffset = annotationOffset < 0 ? nameStart - start : annotationOffset;
    return new MethodInfo(
        member.name(),
        parameters,
        annotationBlock,
        start,
        endOffset,
        file.lineAt(start + lineOffset),
        SourceMetadataScannerTextLayer12.returnType(annotationBlock));
  }

  /**
   * Locates the member's own name token — the whole-token occurrence
   * followed by the parameter-list {@code (} — skipping annotation
   * occurrences (a qualified or argument-carrying annotation is
   * consumed whole, so an argument spelling "name(" never matches).
   */
  private static int declarationNameStart(
      String masked, int start, int end, String name) {
    int index = start;
    while (index < end) {
      char current = masked.charAt(index);
      if (current == '@') {
        index = skipAnnotation(masked, index, end);
      } else if (Character.isJavaIdentifierStart(current)) {
        int tokenEnd = index + 1;
        while (tokenEnd < end
            && Character.isJavaIdentifierPart(masked.charAt(tokenEnd))) {
          tokenEnd++;
        }
        if (tokenEnd - index == name.length()
            && masked.regionMatches(index, name, 0, name.length())) {
          int probe = skipWhitespace(masked, tokenEnd, end);
          // FIX batch M1: skipWhitespace's -1 boundary sentinel is NOT
          // a position — the pre-fix `probe < end` fed -1 to charAt (a
          // StringIndexOutOfBoundsException on a member whose name
          // token ends its span, javac error-recovery shapes).
          if (probe >= 0 && probe < end && masked.charAt(probe) == '(') {
            return index;
          }
        }
        index = tokenEnd;
      } else {
        index++;
      }
    }
    return -1;
  }

  /**
   * Consumes one annotation occurrence: the name, then the balanced
   * argument group. FIX batch M1: the boundary sentinel is {@code end}
   * — a skipped-whitespace run reaching the span boundary returns
   * {@code end} (never -1), so the caller's scan loop can never feed a
   * sentinel to {@code charAt}.
   *
   * <p>FIX_06 (OCR round 4, T2 — the whitespace tolerance): the name
   * grammar is the masker family's (TextLayer07:152-169): whitespace
   * is legal after the {@code @} and around the DOTS of a qualified
   * name (JLS 3.5 token separation — {@code @ make ("tag")} and
   * {@code @ demo . make ("tag")} are legal, CLEAN-compiling
   * spellings), and whitespace INSIDE a simple name is deliberately
   * not consumed ({@code @Fo o} is two tokens, the masker's own
   * receipted boundary). The pre-fix skip accepted only identifier
   * parts and dots immediately after the {@code @}, so a spaced
   * spelling stopped the skip at the space and the caller's name scan
   * matched a token INSIDE the annotation — a fabricated-parameters
   * mirror row (the m1c RED receipt: both spaced spellings sliced
   * the argument interior into the parameters window). This view
   * (literalMaskedSource = maskStringLiterals(stripComments(raw)),
   * SourceMetadataScannerFileExtracts:94) does NOT run the TextLayer07
   * argument masker — the annotation's syntactic shape (the argument
   * group's parens and identifier tokens) survives intact — but STRING
   * LITERAL INTERIORS are blanked by the literal masker
   * (JavaSourceText.LiteralMasker:448-465), so quoted argument content
   * reads as spaces. Either way the skip's own tolerance is
   * load-bearing on CLEAN files, never an
   * error-recovery artifact alone. The dot-join loop needs no {0,64}
   * bound: it is a linear scan (the masker's bound exists to cap
   * java.util.regex recursion, which this loop cannot do).
   */
  private static int skipAnnotation(String masked, int atSign, int end) {
    int index = skipWhitespace(masked, atSign + 1, end);
    if (index < 0) {
      return end;
    }
    while (true) {
      // FIX_24 (the restored FIX_09 A2 hunk, bot thread r5045013105):
      // the name loop consumes IDENTIFIER characters ONLY — never a
      // '.' WITH the component. A dot consumed inside the loop ends
      // the skip before the annotation's arguments on the
      // dot-adjacent spelling (`@ demo. make("tag")`): the join
      // branch below never ran, the caller's name scan matched the
      // ANNOTATION's own `make(` as the declaration site, and the
      // ("tag") group was sliced into the parameters window (the m1c
      // RED receipt). The join branch owns every dot spelling —
      // compact, dot-adjacent, and ws-dot-ws. ESCAPED spellings
      // never reach this loop: the whole-file decline upstream
      // (MirrorMemberExtraction.methods, the DECLINE CORRECTION)
      // returns the textual table for escape-bearing files, so this
      // raw-text skip runs only on escape-free views.
      while (index < end
          && Character.isJavaIdentifierPart(masked.charAt(index))) {
        index++;
      }
      int next = skipWhitespace(masked, index, end);
      if (next < 0 || next >= end || masked.charAt(next) != '.') {
        index = next < 0 ? end : next;
        break;
      }
      // The ws-dot-ws join of a qualified name (the masker's
      // `\s*\.\s*`): whitespace around the dot belongs to the name.
      index = next + 1;
      int afterDot = skipWhitespace(masked, index, end);
      if (afterDot < 0) {
        return end;
      }
      index = afterDot;
    }
    // FIX_24 (R10, the rework's OCR pass finding 1): the pre-FIX_24
    // `index < 0` sentinel here was UNREACHABLE — every assignment to
    // index on the paths reaching this point is skipWhitespace's
    // in-range answer (>= 0), its `end` boundary fallback, or the
    // loop's own in-range advances; removed (the boundary cells
    // m1c/m1e/m1g exercise the span-end shapes green post-removal).
    if (index < end && masked.charAt(index) == '(') {
      return closeParen(masked, index, end);
    }
    return index;
  }

  /** Returns the index after the {@code (} at {@code open} and its matching {@code )}. */
  private static int closeParen(String masked, int open, int end) {
    int depth = 0;
    for (int index = open; index < end; index++) {
      char current = masked.charAt(index);
      if (current == '(') {
        depth++;
      } else if (current == ')') {
        depth--;
        if (depth == 0) {
          return index + 1;
        }
      }
    }
    return end;
  }

  /** Skips whitespace, stopping at {@code end}; returns -1 at the boundary. */
  private static int skipWhitespace(String masked, int index, int end) {
    while (index < end && Character.isWhitespace(masked.charAt(index))) {
      index++;
    }
    return index < end ? index : -1;
  }

  /**
   * The mirror rows plus every textual row overlapping no mirror
   * member span (the per-member degradation carrier), in source
   * order. FIX batch M1 (PLAN-354 §5.5): the overlap test compares
   * the textual row's OWN span — {@code (start, end)}, the member
   * content — never the ANCHOR delimiter at {@code start}. The
   * anchor of a row for a member with NO mirror row (a slicing
   * degradation) is regularly its PREDECESSOR's closing brace, a
   * char INSIDE the predecessor's mirror span; the pre-fix test
   * covered such rows through the anchor and DROPPED them, losing
   * the degradation row the textual layer had (the class's own
   * contract). The anchor is never part of the member it matched:
   * {@code start + 1} is the first possible content position, and a
   * genuine same-member overlap still fires ({@code start + 1 <=}
   * the mirror's startOffset {@code <} its end).
   */
  private static List<MethodInfo> mergeWithTextual(
      List<MethodInfo> mirrorRows, SourceFile file, List<MethodInfo> textualRows) {
    if (textualRows.isEmpty()) {
      return List.copyOf(mirrorRows);
    }
    List<SourceMetadataScannerState.TypeInfo> nestedTypes =
        SourceMetadataScanner.typeDeclarations(file);
    List<SourceMetadataScannerState.AnonymousType> anonymousTypes =
        SourceMetadataScannerFileExtracts.of(file).anonymousTypes();
    List<MethodInfo> result = new ArrayList<>(mirrorRows);
    for (MethodInfo row : textualRows) {
      boolean covered = mirrorRows.stream()
          .anyMatch(mirror -> row.start() + 1 < mirror.end()
              && row.end() > mirror.start()
              // FIX batch M9 (consolidated round, family E1 — bot
              // 5045119987): a mirror member's span covers every
              // NESTED TYPE BODY declared inside it (anonymous bodies,
              // local and member classes) — the mirror rows those
              // bodies' own members SEPARATELY (anonymous members are
              // skipped above; named nested types get their own rows).
              // The pre-fix overlap test DROPPED a nested-type member's
              // TEXTUAL row through the ENCLOSING member's mirror span:
              // an anonymous-class method inside a mirror-rowed
              // enclosing method lost its textual row entirely (the
              // merge's own contract — "never loses a row the textual
              // layer had" — violated; the m1f RED receipt). A row
              // whose start sits inside a nested type body of the
              // mirror member is NOT covered by it: it is either
              // covered by its own mirror row (named nested types) or
              // is itself a degradation row (anonymous members). A
              // STATEMENT match inside the member body outside every
              // nested type stays covered (the m1f control).
              && !insideNestedTypeBody(row.start(), mirror,
                  nestedTypes, anonymousTypes));
      if (!covered) {
        result.add(row);
      }
    }
    result.sort(Comparator.comparingInt(MethodInfo::start));
    return List.copyOf(result);
  }

  /**
   * FIX batch M9 (family E1): whether {@code position} sits inside a
   * type body NESTED WITHIN the mirror member's span — a named
   * declaration (member or local class) from
   * {@code typeDeclarations(file)}, or an anonymous body from
   * {@code anonymousTypes()}. Inclusive start / EXCLUSIVE end: a row
   * anchored at the nested type's own opening brace is inside; a row
   * anchored at the nested type's CLOSING brace (the successor
   * sibling member's anchor) is NOT — that row belongs to the
   * successor, covered by its own mirror row.
   */
  private static boolean insideNestedTypeBody(
      int position, MethodInfo mirror,
      List<SourceMetadataScannerState.TypeInfo> nestedTypes,
      List<SourceMetadataScannerState.AnonymousType> anonymousTypes) {
    for (SourceMetadataScannerState.TypeInfo type : nestedTypes) {
      if (type.start() >= mirror.start() && type.end() <= mirror.end()
          && type.start() <= position && position < type.end()) {
        return true;
      }
    }
    for (SourceMetadataScannerState.AnonymousType anonymous : anonymousTypes) {
      if (anonymous.start() >= mirror.start() && anonymous.end() <= mirror.end()
          && anonymous.start() <= position && position < anonymous.end()) {
        return true;
      }
    }
    return false;
  }
}
