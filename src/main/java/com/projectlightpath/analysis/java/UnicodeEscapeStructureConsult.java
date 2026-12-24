package com.projectlightpath.analysis.java;

import com.sun.source.tree.AnnotationTree;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.TreePathScanner;
import java.io.IOException;
import java.net.URISyntaxException;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;

/**
 * The round-21 B3 consult (thread 5028898969, PR #367 round 21 — the
 * owner's OPTION-A ruling, 2026-12-23): a {@code JavacTask.parse()}
 * annotation-structure consult OWNED by the annotation-surface
 * family, consumed by the two DIRECT escape seams ({@code
 * AnnotationSurfaceWildcard.ladderTrustedArguments} and {@code
 * ladderAmbiguityEvidence}) — the class-prefix caller at {@code
 * FrameworkRouteValues} has no call of its own; its rows flow
 * through the two wildcard seams (FrameworkRouteValues:133/:218/
 * :367/:376), whose whole-file blocks carry the consult's
 * comparison.
 *
 * <p>THE PREDICATE (the spike-2 + preflight consensus):
 * STRUCTURAL-SYMMETRIC — the row declines only when the RAW parse
 * (every javac-ELIGIBLE Unicode escape neutralized, JLS 3.3
 * translation disabled) and the FOLDED parse (javac's own escape
 * translation) disagree in ANY annotation structure — a head
 * appears, nesting changes, a literal breaks — EITHER DIRECTION.
 * Presence alone cannot reproduce the wrapper family's declines
 * (6r/6s: the wrapper is raw-visible but the argument-list open is
 * raw-invisible); the disagreement can.
 *
 * <p>THE R3 FAIL-CLOSED RULE: a parse with ERROR diagnostics keeps
 * the TEXT-LAYER verdict (the decline) — recovered names from an
 * errored parse are never promoted. This is what preserves 6z (the
 * double-backslash lookalike: BOTH views are the same javac-illegal
 * source, both error) and 6q-m (the terminator arm: the folded
 * literal breaks, the folded parse errors) — their declines ride the
 * R3 gate, not the structural comparison.
 *
 * <p>MECHANISM (the spike receipts, honored):
 * <ul>
 * <li>PARSE-ONLY, never {@code task.analyze()} (the AGENTS
 *     parser-selection gate — javac's own parse is the translation
 *     authority; any hand-written layer between raw text and the
 *     post-translation answer is bug surface).</li>
 * <li>the {@code <error>} IDENTIFIER-tree filter: error-carrying
 *     parses produce error sentinels; annotation entries named
 *     {@code <error>} are dropped from the signature (belt and
 *     braces under R3 — never promote a recovered name).</li>
 * <li>the WRAPPER-NAMING discipline (the item-6 phantom lesson): the
 *     in-memory unit is named after the SOURCE FILE the text came
 *     from (never a fixed name — error recovery synthesizes a class
 *     from the file name), and ONE name serves BOTH parses so the
 *     phantom cannot leak asymmetrically.</li>
 * <li>the manual ODD-RUN parity scan in {@code neutralize}: a naive
 *     regex would match even backslash runs and silently invert 6z
 *     (an escaped backslash plus the characters {@code u0040} is
 *     never an escape; doubling its final backslash is what
 *     disables translation while keeping the source length class
 *     legal in the literal/comment positions).</li>
 * <li>{@code TreePathScanner}, never {@code TreePath.getPath} (the
 *     NPE risk on recovered trees).</li>
 * </ul>
 *
 * <p>SCOPE: the consult parses the WHOLE compilation unit (the
 * preflight mechanism that produced the empirical 14-cell table —
 * the fragment wrap of the feasibility spike is unnecessary when the
 * seams already hold the {@code SourceFile}; the block's role is the
 * GATE, the file's the comparison). Offsets therefore need no
 * wrapper-prefix shift. The comparison covers CLASS and METHOD
 * annotations (the preflight's surface); the block-level sentinel
 * ({@code containsUnicodeEscapedAnnotationHead}) stays the GATE, so
 * the consult runs ONLY on escape-carrying blocks — rare by
 * construction, no hot-path concern. {@code
 * inLiteralEscapeInRowValues} is deliberately OUT of scope (the
 * value-vs-structure discriminator, cell 6q-i: values may differ
 * while annotation structure is identical — keep).
 *
 * <p>FAIL-CLOSED: a parse that THROWS (IOException, RuntimeException
 * — javac's recovery can throw on pathological input, the
 * AdvisoryJavacPartitioner containment discipline — StackOverflowError
 * only, the round-21 C1 convention; other Errors escape per the
 * JavacSourceSymbolIndex receipt) declines the row.
 */
final class UnicodeEscapeStructureConsult {

  /**
   * The per-file verdict memo (the recall-run memoization): weakly
   * reachable and VALUE-keyed (SourceFile is a record — WeakHashMap
   * keys it by field equality, not identity). That is SOUND here:
   * the verdict is a pure function of the record's fields (the
   * source text + the file path), so a field-equal key yields the
   * identical verdict whether it is the same walk's object or a
   * rescan's — a hit is always a re-derivation-equivalent. Bounded
   * by the live/reachable file set; never a stale verdict in the
   * only sense that matters (a changed source produces a
   * field-UNEQUAL key and re-derives).
   */
  private static final
  Map<SourceMetadataScannerState.SourceFile, Boolean> CONSULT_MEMO =
      Collections.synchronizedMap(
          new WeakHashMap<SourceMetadataScannerState.SourceFile, Boolean>());

  /**
   * The B3 seam predicate: TRUE when the block's escape sentinel has
   * fired AND the raw-vs-folded structural consult confirms the
   * decline. FALSE un-declines the row (the grammar-neutral escape
   * class: cells 6q-g/6q-j/6q-n — the R15-1 receipt retired for
   * those shapes).
   */
  static boolean declinesAtSeam(
      SourceMetadataScannerState.SourceFile file, String rawBlock) {
    // The GATE stays the block-level sentinel (the B1 lookalike and
    // B2 kind-aware terminator arms unchanged — 6z and 6q-m keep
    // their declines through them, the consult's R3 gate confirming:
    // their folded parses are javac-error shapes by construction).
    if (!SourceMetadataScannerTextLayer09
        .containsUnicodeEscapedAnnotationHead(rawBlock)) {
      return false;
    }
    // The recall-run memoization fold: the consult parses the WHOLE
    // unit, so its verdict is a per-FILE fact — the seams invoke it
    // per annotated row, and an escape-carrying file with N rows
    // would otherwise re-run BOTH parses 2x per row. The value-keyed
    // weak memo (SourceFile is a record) runs the two parses at most
    // once per live SourceFile — a field-equal key re-derives the
    // identical verdict (the verdict is a pure function of the
    // record fields); a changed source yields a field-unequal key
    // and re-parses, never a stale cross-scan verdict.
    // The recall-8 mutex fix (the recall-7 computeIfAbsent's flaw):
    // computeIfAbsent on a synchronizedMap runs the mapping function
    // UNDER THE GLOBAL MUTEX — two full JavacTask parses serializing
    // every consult call across all files. Back to check-compute-put
    // with the claim corrected: at most one parse per key in the
    // absence of contention; under contention a benign duplicate
    // parse may run (the verdict is a pure function of the record
    // fields — identical either way).
    Boolean cached = CONSULT_MEMO.get(file);
    if (cached != null) {
      return cached;
    }
    boolean decline = consultDeclines(file);
    CONSULT_MEMO.put(file, decline);
    return decline;
  }

  private static boolean consultDeclines(
      SourceMetadataScannerState.SourceFile file) {
    String unitName = unitNameOf(file);
    ParseView folded = parse(file.source(), unitName);
    ParseView raw = parse(neutralize(file.source()), unitName);
    // R3 fail-closed: a THREW or ERROR-diagnostic parse keeps the
    // text-layer verdict (the decline); never promote recovered
    // names. The structural comparison only runs over TWO CLEAN
    // parses — the symmetric disagreement (either direction).
    return raw.threw || folded.threw
        || raw.hasErrors || folded.hasErrors
        || !raw.structure.equals(folded.structure);
  }

  // ------------------------------------------------------------------
  // The raw view
  // ------------------------------------------------------------------

  /**
   * whole escape with a benign replacement — the manual ODD-RUN
   * scan, never a regex (a naive escape-matching regex fires on even
   * runs too and silently inverts 6z). Lookalikes (even-length runs)
   * are untouched, so raw == folded there. THE WELL-FORMEDNESS
   * REPLACEMENT (the recall-run fix, revised round 24): the consult
   * compares annotation STRUCTURE only — values are excluded from
   * the signature — so a benign value-substitute is always safe, and
   * it keeps EVERY literal kind well-formed. The default is ONE
   * benign character ('x'); an escape folding to a BACKSLASH (hex
   * 005c) replaces with ONE backslash — the round-24 fix (thread
   * 5048582032): javac folds {@code \u005c} BEFORE escape
   * processing, so a literal {@code '\u005cn'} is the legal
   * {@code '\n'} in the folded view while the one-char replacement
   * read {@code 'xn'} (a two-character literal javac rejects), and
   * R3 then spuriously declined the grammar-neutral class; the
   * single backslash pairs with the source's own next character,
   * making the neutralized view locally identical to the folded
   * view. The replacement keeps the char literal closed, the string
   * balanced, and comments/text blocks intact.
   */
  static String neutralize(String source) {
    // The CPD dedup: the shared odd-run scan (JavaSourceText) with the
    // well-formedness-preserving transform — every eligible escape
    // becomes a benign replacement so every literal KIND stays
    // well-formed (a char literal holds exactly one char —
    // backslash-doubling broke it, the recall-run fix); the consult
    // compares annotation STRUCTURE only, so the changed value never
    // reaches the signature.
    // The round-24 backslash-fold fix (thread 5048582032): an escape
    // folding to a BACKSLASH (hex 005c, case-insensitive) replaces
    // with ONE backslash — javac folds \u005c BEFORE escape
    // processing, so '\u005cn' is the legal '\n' in the folded view;
    // a single backslash lets the SOURCE'S OWN next character pair
    // with it (the neutralized view is locally IDENTICAL to the
    // folded view at that site — never a two-char literal, which
    // both the one-char 'x' ('xn') and a backslash+n pair ('\nn')
    // produced). The illegal folded-backslash shapes ('\u005c'
    // alone, "\u005cu0041") stay declined through the FOLDED view's
    // own parse errors — R3 requires BOTH parses clean (probe
    // r24-5c/d/e).
    return JavaSourceText.transformEligibleUnicodeEscapes(
        source, (text, hexStart) -> text
            .substring(hexStart, hexStart + 4)
            .equalsIgnoreCase("005c") ? "\\" : "x");
  }

  // ------------------------------------------------------------------
  // The parse view
  // ------------------------------------------------------------------

  /** One parse attempt: the annotation-structure signature + health. */
  private static final class ParseView {
    String structure = "";
    boolean threw;
    boolean hasErrors;
  }

  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  private static ParseView parse(String source, String unitName) {
    ParseView out = new ParseView();
    JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
    DiagnosticCollector<JavaFileObject> collector =
        new DiagnosticCollector<>();
    StringBuilder struct = new StringBuilder();
    try {
      JavacTask task = (JavacTask) compiler.getTask(
          null, null, collector,
          List.of("-proc:none", "-encoding", "UTF-8"), null,
          List.of(new MemSource(source, unitName)));
      // PARSE-ONLY — never task.analyze() (the AGENTS gate).
      for (CompilationUnitTree cut : task.parse()) {
        // TreePathScanner, never TreePath.getPath (the NPE risk on
        // recovered trees — the spike receipt).
        new TreePathScanner<Void, Void>() {
          @Override
          public Void visitClass(ClassTree node, Void unused) {
            struct.append("class ").append(node.getSimpleName()).append('[');
            render(node.getModifiers().getAnnotations(), struct);
            struct.append(']');
            Void result = super.visitClass(node, unused);
            // The recall-11 injectivity fix: the closing sentinel
            // encodes NESTING — without it, a nested chain (A's
            // children after A's ']') and a sequential top-level
            // chain rendered identically, so an escape-driven
            // disagreement that only changed nesting depth
            // un-declined ("nesting changes" is a decline class per
            // the class javadoc).
            struct.append('}');
            return result;
          }

          @Override
          public Void visitMethod(MethodTree node, Void unused) {
            struct.append("method ").append(node.getName()).append('[');
            render(node.getModifiers().getAnnotations(), struct);
            // The recall-12 parameter fix: parameter annotations are
            // annotation structure too — an escape-driven
            // disagreement confined to them must decline (the class
            // javadoc's "ANY annotation structure" claim now holds).
            for (com.sun.source.tree.VariableTree param
                : node.getParameters()) {
              struct.append("param ").append(param.getName())
                  .append('[');
              render(param.getModifiers().getAnnotations(), struct);
              struct.append(']');
            }
            struct.append(']');
            Void result = super.visitMethod(node, unused);
            struct.append('}');
            return result;
          }

          @Override
          public Void visitVariable(
              com.sun.source.tree.VariableTree node, Void unused) {
            // The validation-run-2 fix: FIELD, enum-constant, and
            // record-component annotations are annotation structure
            // too — an escape-driven disagreement confined to them
            // must decline (the class javadoc's "ANY annotation
            // structure" claim now holds across every declaration
            // kind the scanner visits).
            struct.append("var ").append(node.getName()).append('[');
            render(node.getModifiers().getAnnotations(), struct);
            struct.append(']');
            Void result = super.visitVariable(node, unused);
            struct.append('}');
            return result;
          }

        }.scan(cut, null);
      }
    } catch (IOException
        | URISyntaxException
        | RuntimeException
        | StackOverflowError parseFailure) {
      // Fail-closed: a throwing parse declines the row (the
      // PermitsAstIndex.parse containment discipline; the round-21
      // C1 fold scopes the Error catch to StackOverflowError ONLY).
      // URISyntaxException rides here from the MemSource constructor
      // (unreachable — the sanitized identifier name — but checked);
      // the containment discipline is the same either way.
      out.threw = true;
    }
    for (Diagnostic<? extends JavaFileObject> d
        : collector.getDiagnostics()) {
      if (d.getKind() == Diagnostic.Kind.ERROR) {
        out.hasErrors = true;
        break;
      }
    }
    out.structure = struct.toString();
    return out;
  }

  /**
   * Renders one declaration's annotations as
   * {@code @Type(argCount)} pairs — the STRUCTURAL signature: heads
   * and nesting arity, never the VALUES (the value-vs-structure
   * discriminator, cell 6q-i). The {@code <error>} filter: an
   * error-carrying parse produces error-sentinel annotation trees —
   * never promoted into the signature.
   */
  /**
   * The nested-annotation collector (the round-23 tree-grammar
   * receipt): descends AssignmentTree values and NewArrayTree
   * initializers, rendering every AnnotationTree found through the
   * same structural signature — but never the assignment NAME or any
   * non-annotation expression (the 6q-i value-exclusion holds).
   */
  private static void renderNested(
      com.sun.source.tree.ExpressionTree expression, StringBuilder out) {
    if (expression instanceof AnnotationTree nested) {
      render(List.of(nested), out);
    } else if (expression instanceof com.sun.source.tree.AssignmentTree named) {
      renderNested(named.getExpression(), out);
    } else if (expression instanceof com.sun.source.tree.NewArrayTree array) {
      for (com.sun.source.tree.ExpressionTree initializer
          : array.getInitializers()) {
        renderNested(initializer, out);
      }
    }
  }

  private static void render(
      Iterable<? extends AnnotationTree> annotations, StringBuilder out) {
    for (AnnotationTree a : annotations) {
      String type = String.valueOf(a.getAnnotationType());
      if ("<error>".equals(type)) {
        continue;
      }
      out.append('@').append(type).append('(');
      // The recall-8/23 nested-head fix: a nested annotation's TYPE
      // is structure, not value — a raw-vs-folded disagreement
      // confined to a NESTED head produced identical signatures and
      // un-declined a genuine structural disagreement. The round-23
      // probe (the tree-shape receipt) derives the FULL grammar: a
      // nested annotation arrives as AnnotationTree (positional),
      // AssignmentTree.getExpression() (named), or inside
      // NewArrayTree.getInitializers() (bare or named arrays) — the
      // recall-8 form handled only the positional case (it mirrored
      // the review's own suggestion; a suggestion is one case, never
      // the matrix). Values stay excluded (6q-i): only annotation
      // TREES recurse, and the argument NAME never renders.
      for (com.sun.source.tree.ExpressionTree arg : a.getArguments()) {
        renderNested(arg, out);
      }
      out.append(a.getArguments().size()).append(')');
    }
  }

  // ------------------------------------------------------------------
  // The in-memory unit
  // ------------------------------------------------------------------

  /**
   * The unit name — the SOURCE FILE's name, never a fixed name (the
   * item-6 phantom lesson: javac's error recovery synthesizes a class
   * from the file name; one name serves BOTH parses so the phantom
   * stays symmetric). Sanitized to identifier characters; the
   * fallbacks keep the name deterministic when the path is absent.
   */
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  private static String unitNameOf(SourceMetadataScannerState.SourceFile file) {
    String candidate = null;
    try {
      if (file.path() != null
          && file.path().getFileName() != null) {
        candidate = file.path().getFileName().toString();
      }
    } catch (RuntimeException ignored) {
      // The reviewed suppression (the parse() twin's convention): a
      // pathological Path NEVER breaks the consult — fall through to
      // the type-name fallback (deterministic either way; the row
      // declines fail-closed through the same consult either way).
    }
    if (candidate == null || candidate.isEmpty()) {
      candidate = file.simpleTypeName();
    }
    // The recall pass's shared sanitization (JavaSourceText
    // .parseUnitName — the ASCII/URI rule and the 64-char cap now
    // match the PermitsAstIndex channel's; non-ASCII names fall back
    // instead of synthesizing a differently-named phantom than the
    // sibling channel would for the same file).
    return JavaSourceText.parseUnitName(candidate, "SyntheticUnit");
  }

  /** The in-memory source unit (the PermitsAstIndex G3 pattern). */
  private static final class MemSource extends SimpleJavaFileObject {
    private final String source;

    MemSource(String source, String unitName) throws URISyntaxException {
      // The multi-arg URI constructor (the G3 fold): escapes the path
      // segment by construction — file names with spaces or '%' never
      // degrade the parse (URI.create would throw).
      super(new java.net.URI("mem", null, "/" + unitName + ".java",
          null), Kind.SOURCE);
      this.source = source;
    }

    @Override
    public String getCharContent(boolean ignoreEncodingErrors) {
      return source;
    }

    @Override
    public boolean isNameCompatible(String simpleName, Kind kind) {
      return true;
    }
  }

  private UnicodeEscapeStructureConsult() {}
}
