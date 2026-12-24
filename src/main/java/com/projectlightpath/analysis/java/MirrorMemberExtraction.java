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
 * {@code [;{}\\n]} delimiter, never the annotation — so the rows are
 * byte-identical to the textual layer's for every member both layers
 * see (the {@code FallBackToTextual} pins compare full records).
 * Downstream block-parsing is untouched: the rows are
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
 * the decline direction; any TEXTUAL row covering the same span
 * survives through the merge below, so the degradation table never
 * loses a row the textual layer had.
 *
 * <p>THE MERGE: the returned table is the mirror rows PLUS every
 * textual row that overlaps no mirror member span — a textual row
 * always covers the member it matched (its match starts at or before
 * the mirror's startOffset and its header end lies inside the span),
 * so surviving textual rows are exactly the degradation shapes above
 * (error-tree members with NOPOSITION ends, initializer-block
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
    Optional<JavacSourceSymbolIndex> mirror =
        JavacSourceSymbolIndex.of(scanner.context);
    if (mirror.isEmpty()) {
      // Defensive parity with the compiled-state gate (same memoized
      // lookup); unreachable when the state already returned CLEAN/ERRORS.
      return SourceMetadataScanner.methods(file);
    }
    return mergeWithTextual(
        mirrorRows(mirror.get(), file), SourceMetadataScanner.methods(file));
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
   * matched (the migration pins compare full records). The rewind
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
    if (close < open || close >= endOffset) {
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
          if (probe < end && masked.charAt(probe) == '(') {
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

  /** Consumes one annotation occurrence: the name, then the balanced argument group. */
  private static int skipAnnotation(String masked, int atSign, int end) {
    int index = atSign + 1;
    while (index < end && (Character.isJavaIdentifierPart(masked.charAt(index))
        || masked.charAt(index) == '.')) {
      index++;
    }
    index = skipWhitespace(masked, index, end);
    if (index >= 0 && index < end && masked.charAt(index) == '(') {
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
   * order.
   */
  private static List<MethodInfo> mergeWithTextual(
      List<MethodInfo> mirrorRows, List<MethodInfo> textualRows) {
    if (textualRows.isEmpty()) {
      return List.copyOf(mirrorRows);
    }
    List<MethodInfo> result = new ArrayList<>(mirrorRows);
    for (MethodInfo row : textualRows) {
      boolean covered = mirrorRows.stream()
          .anyMatch(mirror -> row.start() < mirror.end()
              && row.end() > mirror.start());
      if (!covered) {
        result.add(row);
      }
    }
    result.sort(Comparator.comparingInt(MethodInfo::start));
    return List.copyOf(result);
  }
}
