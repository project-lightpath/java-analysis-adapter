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
 * A {@code JavacTask.parse()} annotation-structure consult (round-21
 * B3, thread 5028898969) consumed by the two DIRECT escape seams,
 * {@code AnnotationSurfaceWildcard.ladderTrustedArguments} and
 * {@code ladderAmbiguityEvidence}; the class-prefix caller's rows
 * flow through them. PREDICATE: decline only when the RAW and
 * FOLDED (javac-translated) parses disagree in ANY annotation
 * structure, either direction. R3 FAIL-CLOSED: a throwing or
 * ERROR-diagnostic parse keeps the text-layer decline — recovered
 * names are never promoted. PARSE-ONLY, never
 * {@code task.analyze()}. Receipts: PLAN-321 (round-21 B3).
 */
final class UnicodeEscapeStructureConsult {

  /**
   * The per-file verdict memo: weakly reachable and VALUE-keyed
   * (SourceFile is a record). SOUND: the verdict is a pure function
   * of the record's fields — a field-equal key re-derives the
   * identical verdict; a changed source is field-UNEQUAL and
   * re-derives, never a stale verdict.
   */
  private static final
  Map<SourceMetadataScannerState.SourceFile, Boolean> CONSULT_MEMO =
      Collections.synchronizedMap(
          new WeakHashMap<SourceMetadataScannerState.SourceFile, Boolean>());

  /**
   * The B3 seam predicate: TRUE when the block's escape sentinel
   * has fired AND the raw-vs-folded consult confirms the decline;
   * FALSE un-declines the grammar-neutral escape class.
   */
  static boolean declinesAtSeam(
      SourceMetadataScannerState.SourceFile file, String rawBlock) {
    // The GATE stays the block-level sentinel; 6z and 6q-m keep
    // their declines through it (their folded parses are
    // javac-error shapes, confirmed by the R3 gate).
    if (!SourceMetadataScannerTextLayer09
        .containsUnicodeEscapedAnnotationHead(rawBlock)) {
      return false;
    }
    // Recall-run memoization: the verdict is a per-FILE fact (the
    // consult parses the WHOLE unit) — the weak value-keyed memo
    // runs both parses at most once per live SourceFile. Recall-8
    // mutex fix: never computeIfAbsent on a synchronizedMap (the
    // mapping function runs UNDER THE GLOBAL MUTEX) —
    // check-compute-put; under contention a benign duplicate parse
    // may run (the verdict is a pure function of the fields).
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
   * Neutralizes every eligible escape with a benign replacement —
   * the manual ODD-RUN scan, never a regex (a naive regex fires on
   * even runs too and silently inverts 6z); lookalikes are
   * untouched. The replacement keeps EVERY literal kind
   * well-formed: ONE benign character by default, or ONE backslash
   * when the escape folds to a backslash (hex 005c, thread
   * 5048582032 — the backslash pairs with the source's own next
   * character, making the neutralized view locally identical to
   * the folded view).
   */
  static String neutralize(String source) {
    // The CPD dedup: the shared odd-run scan with the
    // well-formedness-preserving transform; the changed value never
    // reaches the structure-only signature. Round-24 (thread
    // 5048582032): the backslash replacement keeps the neutralized
    // view well-formed; the illegal folded-backslash shapes stay
    // declined through the FOLDED view's own parse errors — R3
    // requires BOTH parses clean (probes r24-5c/d/e).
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
            // Recall-11 injectivity fix: the closing sentinel
            // encodes NESTING — without it a nesting-only
            // disagreement un-declined.
            struct.append('}');
            return result;
          }

          @Override
          public Void visitMethod(MethodTree node, Void unused) {
            struct.append("method ").append(node.getName()).append('[');
            render(node.getModifiers().getAnnotations(), struct);
            // Recall-12: parameter annotations are annotation
            // structure too.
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
            // Validation-run-2: FIELD, enum-constant, and
            // record-component annotations are structure too.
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
      // Fail-closed: a throwing parse declines the row
      // (StackOverflowError only, the round-21 C1 convention).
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
   * and nesting arity, never the VALUES (cell 6q-i). The
   * {@code <error>} filter never promotes error-sentinel trees.
   * The nested-annotation collector (round-23 tree-grammar
   * receipt) descends AssignmentTree values and NewArrayTree
   * initializers — never the assignment NAME or any non-annotation
   * expression.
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
      // Recall-8/23 nested-head fix: a nested annotation's TYPE is
      // structure, not value. The round-23 tree-grammar receipt
      // derives the FULL grammar (positional AnnotationTree,
      // AssignmentTree.getExpression(), NewArrayTree
      // initializers); values stay excluded (6q-i).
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
   * The unit name — the SOURCE FILE's name, never a fixed name
   * (the item-6 phantom lesson: ONE name serves BOTH parses so the
   * phantom stays symmetric); sanitized to identifier characters.
   */
  private static String unitNameOf(SourceMetadataScannerState.SourceFile file) {
    String candidate = file.path() != null && file.path().getFileName() != null
        ? file.path().getFileName().toString()
        : null;
    if (candidate == null || candidate.isEmpty()) {
      candidate = file.simpleTypeName();
    }
    // The shared sanitization (JavaSourceText.parseUnitName) — the
    // ASCII/URI rule and 64-char cap match the PermitsAstIndex
    // channel's.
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
