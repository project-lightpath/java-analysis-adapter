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
 * <p>FIX batch M9 (the consolidated round, family A): the name
 * search is HEADER-BOUNDED (never the member body — a body call
 * spelling the decoded mirror name can no longer be selected as the
 * declaration site), and the annotation skip is ESCAPE-TOLERANT (a
 * backslash-u-hex qualifier spelling is consumed as name characters,
 * so an escaped annotation never exposes its argument tokens to the
 * name scan). An ESCAPED declaration token never matches the decoded
 * name in the header: such members lose their mirror row (the
 * decline direction — the textual table has no row for the escaped
 * spelling either, so the merged table keeps the pre-Phase-C textual
 * answer for them; the m1d/m1e RED receipts). FIX_23 (round 2
 * residual, bot 5048797255): the header bound itself is
 * ESCAPE-TOLERANT — a body-opening brace spelled {@code \u007b}
 * (decoding per JLS 3.3 before tokens) IS the bound, so the window
 * cannot spill past an escaped brace into the member body (the m1j
 * RED receipt: the pre-fix bound landed at the member end and the
 * escaped-name member's row was fabricated from the body call).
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
    // search is bounded to the member HEADER — the span up to the
    // first body `{` (annotation argument groups skipped whole) — so
    // a BODY call spelling the mirror name can never be selected as
    // the declaration site. The mirror's member name is the JLS 3.3
    // DECODED spelling; an ESCAPED declaration token (`g\u0065t`)
    // never matches the decoded name in the header (the escape-tolerant
    // skip below keeps an escaped ANNOTATION from exposing its
    // argument tokens), so such members fail the header search, the
    // row is dropped, and the merge restores any textual row — the
    // decline direction. Pre-fix, the unbounded scan fell through to
    // the body and sliced a CALL's argument list into the parameters
    // window (a fabricated-parameter mint window on CLEAN files — the
    // primary bug class; the m1d RED receipt).
    int headerEnd = headerEnd(masked, startOffset, endOffset);
    int nameStart =
        declarationNameStart(masked, startOffset, headerEnd, member.name());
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
   * FIX batch M9 (family A1): the search window ends at the member
   * HEADER's end (the caller-computed {@code end}), never the member
   * span — see {@link #headerEnd}.
   */
  private static int declarationNameStart(
      String masked, int start, int end, String name) {
    int index = start;
    while (index < end) {
      char current = masked.charAt(index);
      if (current == '@' || escapedAtSignAt(masked, index, end)) {
        // FIX_15 (OCR finding 8): an escape group decoding to '@'
        // (backslash-u-run-0040) is a REAL annotation start on a
        // CLEAN file (JLS 3.3 decodes before tokens) — the '@' branch
        // must fire for it or the annotation's argument tokens are
        // exposed to the name scan below (the A1 fabrication class;
        // the m1g RED receipt). skipAnnotation tolerates the
        // backslash position as its start and advances past the
        // WHOLE group before its whitespace skip (FIX_17 — the
        // m1g2 whitespace-spelling receipt); its name loop consumes
        // escape groups as name characters (the m1e fix) except the
        // group-decodes-to-dot separator (the m1i fix).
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
   *
   * <p>FIX batch M9 (family A2): the name loop consumes ONLY
   * identifier characters — never the dot. The pre-fix loop consumed
   * the dot WITH the component, so the ws-dot-ws join below never ran
   * for the {@code demo. make} spelling (dot adjacent, space after):
   * the loop stopped at the space, the join branch saw {@code m} and
   * not {@code .}, and the skip ended BEFORE the arguments — the
   * caller's name scan then matched the annotation's own
   * {@code make(} token (the m1c {@code @ demo. make} RED receipt).
   * Every dot is now handled by the join branch alone (ws-dot-ws
   * tolerant by construction). FIX_17 (bot 5048660487) extends the
   * same rule to the ENCODED dot: an escape group decoding to
   * {@code .} is a separator, never a name character — the decoded
   * spelling {@code @demo\u002e make("tag")} is the qualified
   * {@code demo.make}, and the pre-fix name-loop consumption of the
   * group ended the skip before the arguments (the m1i RED receipt).
   *
   * <p>FIX batch M9 (family A1): the name loop also consumes JLS 3.3
   * escape GROUPS ({@code \u0049}-shaped backslash-u-hex runs) as name
   * characters — the mirror's decoded member names make escaped
   * QUALIFIER spellings ({@code @ dem\u006f.make("tag")}) real on
   * CLEAN files, and the pre-fix skip stopped at the backslash, left
   * the annotation's argument tokens exposed, and the caller's name
   * scan matched the annotation's {@code make(} (the m1e RED
   * receipt). The simplified group test (backslash + u-run + hex-run,
   * no adjacent-backslash parity) OVER-joins only for the
   * even-backslash spelling — an {@code a\\u0062} name is two tokens
   * to javac — and over-joining keeps the SKIP going, which is
   * decline-safe: the skip's job is to reach the annotation's
   * argument group, and an over-joined name cannot skip past a paren
   * that is not there. The GROUP-DECODES-TO-DOT exclusion (FIX_17)
   * keeps that over-join for every non-dot group.
   */
  private static int skipAnnotation(String masked, int atSign, int end) {
    // FIX_17 (bot 5048660480): the skip starts AFTER the COMPLETE
    // escape group when the at-sign is escaped — the pre-fix
    // atSign + 1 landed INSIDE `u0040`, the name loop consumed it as
    // name characters, and the WHITESPACE-separated spelling
    // (`\u0040 make("tag")`) stopped the skip before the annotation's
    // own `make`, exposing its argument tokens to the caller's name
    // scan (the m1g2 RED receipt). escapeGroupLength returns 1 for a
    // literal `@` (the unchanged one-character advance).
    int index = skipWhitespace(masked, atSign + escapeGroupLength(masked, atSign, end), end);
    if (index < 0) {
      return end;
    }
    // FIX_16b (the lint-gate refactor, behavior identical): the
    // qualified-name scan lives in its own helper — the inline form
    // crossed the PMD complexity thresholds when FIX_17 added the
    // encoded-dot branches (cc 17, cognitive 21; the placement is
    // receipted in the commit message).
    index = annotationNameEnd(masked, index, end);
    if (index < end && masked.charAt(index) == '(') {
      return closeParen(masked, index, end);
    }
    return index;
  }

  /**
   * The index just past one annotation's QUALIFIED NAME — the
   * components and the ws-dot-ws joins consumed whole (FIX_16b: the
   * skipAnnotation extraction; the boundary sentinel is {@code end}).
   */
  private static int annotationNameEnd(String masked, int index, int end) {
    while (true) {
      while (index < end && (Character.isJavaIdentifierPart(masked.charAt(index))
          || (isEscapeGroupAt(masked, index, end) && !encodedDotAt(masked, index, end)))) {
        index += escapeGroupLength(masked, index, end);
      }
      int next = skipWhitespace(masked, index, end);
      if (next < 0 || next >= end
          || (masked.charAt(next) != '.' && !encodedDotAt(masked, next, end))) {
        return next < 0 ? end : next;
      }
      // The ws-dot-ws join of a qualified name (the masker's
      // `\s*\.\s*`): whitespace around the dot belongs to the name.
      // FIX_17 (bot 5048660487): the dot may itself be an ENCODED
      // group — `@demo\u002e make("tag")` decodes to the qualified
      // `demo.make` (JLS 3.3), so the group takes the literal dot's
      // separator path (the pre-fix name loop consumed the group as
      // name characters and the join branch never fired — the m1i
      // RED receipt).
      index = next + (masked.charAt(next) == '.'
          ? 1 : encodedDotGroupLength(masked, next, end));
      int afterDot = skipWhitespace(masked, index, end);
      if (afterDot < 0) {
        return end;
      }
      index = afterDot;
    }
  }

  /**
   * FIX batch M9 (family A1): whether an eligible JLS 3.3 escape
   * group starts at {@code index} — a backslash followed by one or
   * more {@code u} characters (any trailing hex run, including empty,
   * keeps the group eligible — the MintArbitrationImportGuards
   * detector's own boundary receipt). The simplified adjacency test
   * is receipted on the skip's javadoc: it over-joins only the
   * even-backslash spelling, which is decline-safe for a SKIP.
   */
  private static boolean isEscapeGroupAt(String masked, int index, int end) {
    if (index >= end - 1 || masked.charAt(index) != '\\'
        || masked.charAt(index + 1) != 'u') {
      return false;
    }
    return true;
  }

  /**
   * FIX_17 (bot 5048660487): whether an escape group starting at
   * {@code index} decodes to the qualified-name SEPARATOR — a
   * backslash, a u-run, then exactly the hex digits {@code 002e}
   * (case-insensitive, JLS 3.3 hex). Such a group is a DOT for
   * annotation-name purposes: javac translates it before tokenizing,
   * so {@code @demo\u002e make} is the qualified {@code demo.make}
   * with whitespace after the dot. The translated-backslash spellings
   * ({@code \u005c\u002e}) stay NAME characters — the simplified
   * adjacency over-join is the receipted skip-safe direction, and the
   * dot check reads only the group's own four hex digits.
   */
  private static boolean encodedDotAt(String masked, int index, int end) {
    if (!isEscapeGroupAt(masked, index, end)) {
      return false;
    }
    int hex = index + 1;
    while (hex < end && masked.charAt(hex) == 'u') {
      hex++;
    }
    return hex + 3 < end
        && masked.charAt(hex) == '0'
        && masked.charAt(hex + 1) == '0'
        && masked.charAt(hex + 2) == '2'
        && (masked.charAt(hex + 3) == 'e' || masked.charAt(hex + 3) == 'E');
  }

  /**
   * The length of the encoded-dot group at {@code index} — backslash +
   * u-run + EXACTLY four hex digits (JLS 3.3 consumes four; a longer
   * hex run leaves the tail as ordinary NAME characters, which the
   * caller's loop consumes after the join). Only valid when
   * {@link #encodedDotAt} is true.
   */
  private static int encodedDotGroupLength(String masked, int index, int end) {
    int after = index + 1;
    while (after < end && masked.charAt(after) == 'u') {
      after++;
    }
    return after - index + 4;
  }

  /**
   * The length of the escape group at {@code index} (1 for a plain
   * identifier char — the caller's loop step — or the whole
   * backslash-u-run-hex-run group); 1 by default so the caller's
   * {@code index +=} never stalls.
   */
  private static int escapeGroupLength(String masked, int index, int end) {
    if (!isEscapeGroupAt(masked, index, end)) {
      return 1;
    }
    int after = index + 1;
    while (after < end && masked.charAt(after) == 'u') {
      after++;
    }
    while (after < end && isHexDigit(masked.charAt(after))) {
      after++;
    }
    return after - index;
  }

  private static boolean isHexDigit(char value) {
    return (value >= '0' && value <= '9')
        || (value >= 'a' && value <= 'f')
        || (value >= 'A' && value <= 'F');
  }

  /**
   * FIX_15 (OCR finding 8): whether an eligible escape group at
   * {@code index} DECODES to the {@code @} sign (hex 0040) — a real
   * annotation start on a CLEAN file (JLS 3.3 translation precedes
   * tokens, so backslash-u-run-0040 IS an {@code @} to javac).
   */
  private static boolean escapedAtSignAt(String masked, int index, int end) {
    if (!isEscapeGroupAt(masked, index, end)) {
      return false;
    }
    int hex = index + 1;
    while (hex < end && masked.charAt(hex) == 'u') {
      hex++;
    }
    return hex + 3 < end
        && masked.charAt(hex) == '0' && masked.charAt(hex + 1) == '0'
        && masked.charAt(hex + 2) == '4' && masked.charAt(hex + 3) == '0';
  }

  /**
   * FIX batch M9 (family A1): the member HEADER's end — the offset of
   * the first body {@code {} at or after the member's own start
   * offset (NEVER the textual anchor: the anchor is the predecessor's
   * delimiter — a first-in-class member's anchor IS the class body's
   * opening brace — and the scan from the anchor would return that
   * brace, emptying the window; the member's startOffset spans
   * annotations+modifiers, so every header token is at or after it),
   * with annotation occurrences skipped whole (an annotation argument
   * group may carry braces: {@code @A({1, 2})}), or the member span's
   * end when the header never opens a body (abstract/interface
   * members, javac error-recovery shapes). The name search below is
   * bounded here so a body call can never be selected as the
   * declaration site.
   *
   * <p>FIX_23 (round 2 residual, bot 5048797255 on thread
   * r5045013102): the body {@code {} may itself be ESCAPED — JLS 3.3
   * decodes {@code \u007b} to the brace BEFORE tokenization, so
   * {@code void m() \u007b} is a CLEAN-compiling body opener the
   * pre-fix literal-{@code{} scan never saw: the bound landed at the
   * member END (or a later body brace), the name search's window
   * spilled into the body, and an escaped-name member's row was
   * fabricated from a BODY CALL (the m1d defect class reopened on a
   * CLEAN file; the m1j RED receipt). An escape group is now atomic:
   * the scan skips it whole, and a group decoding to {@code {} (007b,
   * case-insensitive hex — the encodedDotAt spelling discipline) IS
   * the bound, returned at the group's own start offset. The other
   * branches' group handling is unchanged: an escaped {@code @} still
   * enters the annotation skip (FIX_15), and any other group's
   * backslash/u-run/hex chars can never spell {@code {}, {@code @},
   * or a paren — the atomic skip is the invariant that keeps it that
   * way, not a behavior change (the m1j2 control). The simplified
   * group adjacency (no even-backslash parity) over-joins only the
   * {@code \\u007b} literal-backslash spelling, ending the header
   * EARLY — the decline direction (a smaller window can never
   * fabricate), the same receipt as the skip family's over-join.
   */
  private static int headerEnd(String masked, int start, int end) {
    int index = start;
    while (index < end) {
      char current = masked.charAt(index);
      if (current == '@' || escapedAtSignAt(masked, index, end)) {
        // FIX_15 (OCR finding 8): escaped-@ annotations are real on
        // CLEAN files — the skip must fire or the annotation's array
        // initializer braces end the header early.
        index = skipAnnotation(masked, index, end);
      } else if (current == '{' || encodedOpenBraceAt(masked, index, end)) {
        // FIX_23: a literal OR ESCAPED body brace is the header's end.
        return index;
      } else if (isEscapeGroupAt(masked, index, end)) {
        // FIX_23: an escape group is atomic — consumed whole so its
        // u-run and hex digits are never examined one char at a time.
        index += escapeGroupLength(masked, index, end);
      } else {
        index++;
      }
    }
    return end;
  }

  /**
   * FIX_23 (bot 5048797255): whether an eligible escape group at
   * {@code index} DECODES to the body-opening {@code {} — hex
   * {@code 007b}, compared CASE-INSENSITIVELY (javac's own hex parse;
   * the {@code \u007B} spelling is the same brace). The spelling
   * discipline mirrors {@link #escapedAtSignAt} and
   * {@link #encodedDotAt}: backslash, u-run, then exactly four hex
   * digits. The hex-run matcher itself lives in
   * {@link Jls33UnicodeEscapes#escapeGroupDecodesTo} — the PMD
   * class-CC budget forced the placement (the FIX_16b receipt family:
   * behavior identical, placement receipted in the commit).
   */
  private static boolean encodedOpenBraceAt(String masked, int index, int end) {
    return Jls33UnicodeEscapes.escapeGroupDecodesTo(masked, index, end, "007b");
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
