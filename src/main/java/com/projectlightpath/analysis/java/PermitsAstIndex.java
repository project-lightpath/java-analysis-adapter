package com.projectlightpath.analysis.java;

import com.sun.source.tree.AnnotatedTypeTree;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.ModifiersTree;
import com.sun.source.tree.ParameterizedTypeTree;
import com.sun.source.tree.Tree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.TreePath;
import com.sun.source.util.TreePathScanner;
import com.sun.source.util.Trees;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.lang.model.element.Modifier;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;

/**
 * The #368 item-1 parse-only permits AST index (PLAN-368 §4): one
 * {@code JavacTask.parse()} pass derives every permits-family syntax
 * fact — kind, names, modifier flags (sealed / non-sealed
 * structurally), clause spellings/spans, permits entries with
 * malformed flags, per-type parse-error attribution. Contracts:
 * (1) parse-only, never {@code task.analyze()} (owner ruling
 * 2026-12-18); the mint channel stays textual-authoritative.
 * (2) The header window is the clauseEnd span, NOT the tree extent —
 * errors inside it mark the clause reads malformed; unrelated unit
 * errors never poison the read.
 * (3) A permits entry is malformed iff its span or identifier name is
 * empty or recovery yielded a non-identifier entry.
 * (4) Under JDK 17 compact units parse as ERRONEOUS trees and
 * {@link #parse} still returns recovery's output (ruling R1, the
 * java25-lane discipline).
 */
final class PermitsAstIndex {

  enum Nesting { TOP_LEVEL, MEMBER, LOCAL }

  /** A half-open source span {@code [start, end)}. */
  record Span(long start, long end) {}

  /**
   * One permits entry: whether it is a simple identifier or a qualified
   * member select, its rendered spelling and dotted form (identical for
   * source-level names), its source span, and whether recovery marked
   * it malformed.
   */
  record PermitsEntry(
      boolean simple, String spelling, String dottedForm, long start,
      long end, boolean malformed) {}

  /**
   * One extends/implements clause entry (the #368 item-4 shape): the
   * CLEAN NAME — annotations and generic arguments stripped by TREE
   * DESCENT, never string surgery (probe receipts, pinned Temurin
   * 17.0.21.1+2). Non-name recovery shapes ({@code ErroneousTree},
   * empty) are not extractable — the #264 sibling-side residual.
   */
  record SupertypeEntry(
      boolean simple, String spelling, String dottedForm, long start,
      long end, boolean extractable) {}

  /**
   * The parsed facts of one class-like declaration, in document order.
   * {@code modifiersEnd} is the ModifiersTree extent end (NOPOS
   * {@code -1} when the declaration has no modifiers; for
   * {@code @interface} it ends right after the {@code '@'}).
   * {@code treeEnd} is the ClassTree extent end. {@code locallyEnclosed}
   * is true when the declaration or any enclosing class parses as
   * LOCAL nesting (a local class has no canonical name, JLS 6.7).
   */
  record TypeFacts(
      Tree.Kind kind, String simpleName, String binaryName,
      Nesting nesting, java.util.Set<Modifier> flags,
      boolean sealed, boolean nonSealed,
      String extendsClause, List<String> implementsClause,
      List<PermitsEntry> permits, Span headerWindow,
      int parseErrorsInHeader, long modifiersEnd, long treeEnd,
      boolean locallyEnclosed,
      List<SupertypeEntry> extendsEntries,
      List<SupertypeEntry> implementsEntries,
      String dottedName) {}

  /** The parsed facts of one compilation unit. */
  record UnitFacts(List<TypeFacts> types, boolean parseFailed) {}

  private PermitsAstIndex() {}

  /**
   * Parses one source string (a whole compilation unit); never returns
   * null. Fail-closed contract is EMPTINESS (the recall-4 receipt):
   * javac recovers unusable sources to tree-less units with
   * {@code parseFailed == false}, so the index is INERT for the file
   * and the textual R3 fallback owns it; {@code parseFailed} marks
   * only the throwing/failed-parse arm (the file is never silently
   * trusted either way).
   */
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  static UnitFacts parse(String source) {
    // TEST-SEAM-ONLY default: the fixed name is the phantom-wrapper
    // name the item-6 fix removed; production threads the FILE name
    // (SourceMetadataScannerFileExtracts.unitNameOf) and never lands
    // here. Receipt: the recall run's LOW.
    return parse(source, "PermitsAstIndexSyntheticUnit");
  }

  /**
   * Parses one source string with the in-memory unit named after the
   * FILE it came from (the #368 item-6 fix): under a 25+ JVM javac
   * synthesizes the compact-unit implicit class NAMED AFTER THE UNIT,
   * so a fixed name minted phantom {@code class PermitsAstIndex}
   * wrappers; named after the file, the wrapper is identifiable and
   * the members' permits facts survive (probe receipts, pinned
   * Temurin 25.0.5.1+2).
   */
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  static UnitFacts parse(String source, String unitName) {
    try {
      return parseUnit(source, unitName);
    } catch (IOException | RuntimeException | StackOverflowError parseFailure) {
      // Fail-closed: a throwing parse is parseFailed, never silent.
      // RuntimeException included deliberately (AdvisoryJavacPartitioner
      // containment); StackOverflowError ONLY (thread 5028899015 —
      // javac's documented parse-only failure mode on deeply nested
      // source); other Errors (OutOfMemoryError above all) ESCAPE per
      // the repository convention — masking JVM failure as a
      // text-layer fallback hides it from the operator.
      return new UnitFacts(List.of(), true);
    }
  }

  private static UnitFacts parseUnit(String source, String unitName)
      throws IOException {
    JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
    DiagnosticCollector<JavaFileObject> collector =
        new DiagnosticCollector<>();
    JavacTask task = (JavacTask) compiler.getTask(
        null, null, collector,
        List.of("-proc:none", "-encoding", "UTF-8"), null,
        List.of(memSourceOf(source, unitName)));
    Iterable<? extends CompilationUnitTree> parsed = task.parse();
    Trees trees = Trees.instance(task);
    List<TypeFacts> types = new ArrayList<>();
    boolean anyTree = false;
    for (CompilationUnitTree cut : parsed) {
      anyTree = true;
      collect(cut, trees, source, collector, types);
    }
    return new UnitFacts(List.copyOf(types), !anyTree);
  }

  /**
   * Scans the whole unit with a {@code TreePathScanner} (never
   * {@code TreePath.getPath}, which returns null for some recovered
   * trees): every named class-like declaration is recorded with its
   * nesting (top-level / member / local) and its binary name built
   * from the enclosing class chain, in document order.
   */
  private static void collect(
      CompilationUnitTree cut,
      Trees trees,
      String source,
      DiagnosticCollector<JavaFileObject> collector,
      List<TypeFacts> out) {
    List<long[]> errors = errorPositions(collector, cut);
    String pkg = cut.getPackageName() == null
        ? "" : cut.getPackageName().toString();
    // Mask built ONCE per compilation unit (CodeRabbit r1, PR #381).
    // Order mirrors the production chain (r5019256419): comments
    // stripped FIRST (offset-preserving), then literals masked — a
    // comment paren/brace/quote never poisons the window or opens a
    // bogus literal span. Line-terminator unicode escapes inside //
    // comments are folded first (JLS 3.3: translation precedes
    // comment recognition, so the folded terminator REALLY ends the
    // comment) — the fold is LENGTH-PRESERVING, so all offsets stay
    // valid against the raw source (recall-run escape-awareness
    // fold).
    String masked = JavaSourceText.maskStringLiterals(
        JavaSourceText.stripComments(foldLineTerminatorEscapes(source)));
    new TreePathScanner<Void, Void>() {
      @Override
      public Void visitClass(ClassTree node, Void unused) {
        if (!node.getSimpleName().isEmpty()) {
          TreePath path = getCurrentPath();
          out.add(typeFacts(cut, trees, source, masked, path, node, errors, pkg));
        }
        return super.visitClass(node, unused);
      }
    }.scan(cut, null);
  }

  private static TypeFacts typeFacts(
      CompilationUnitTree cut,
      Trees trees,
      String source,
      String masked,
      TreePath path,
      ClassTree clazz,
      List<long[]> errors,
      String pkg) {
    SourcePositionsSpans spans = new SourcePositionsSpans(cut, trees);
    Span header = headerWindow(masked, cut, trees, path);
    String simple = clazz.getSimpleName().toString();
    Nesting nesting = nestingOf(path);
    boolean locallyEnclosed = locallyEnclosed(path);
    String binary = binaryName(path, pkg, simple);
    String dotted = dottedName(path, pkg, simple);
    ModifiersTree mods = clazz.getModifiers();
    boolean sealed = mods.getFlags().contains(Modifier.SEALED);
    boolean nonSealed = mods.getFlags().contains(Modifier.NON_SEALED);
    String extendsClause = clazz.getExtendsClause() == null
        ? null : render(source, spans, clazz.getExtendsClause());
    List<String> implementsClause = new ArrayList<>();
    for (Tree t : clazz.getImplementsClause()) {
      implementsClause.add(render(source, spans, t));
    }
    List<SupertypeEntry> extendsEntries = clazz.getExtendsClause() == null
        ? List.of()
        : List.of(supertypeEntry(spans, clazz.getExtendsClause()));
    List<SupertypeEntry> implementsEntries = new ArrayList<>();
    for (Tree t : clazz.getImplementsClause()) {
      implementsEntries.add(supertypeEntry(spans, t));
    }
    List<PermitsEntry> permits = new ArrayList<>();
    for (Tree t : clazz.getPermitsClause()) {
      permits.add(permitsEntry(source, spans, t));
    }
    int headerErrors = countInside(errors, header);
    return new TypeFacts(clazz.getKind(), simple, binary, nesting,
        java.util.Set.copyOf(mods.getFlags()), sealed, nonSealed,
        extendsClause, List.copyOf(implementsClause), List.copyOf(permits),
        header, headerErrors, spans.end(mods), spans.end(clazz),
        locallyEnclosed, List.copyOf(extendsEntries),
        List.copyOf(implementsEntries), dotted);
  }

  private static Nesting nestingOf(TreePath path) {
    TreePath parent = path.getParentPath();
    if (parent == null || parent.getLeaf() instanceof CompilationUnitTree) {
      return Nesting.TOP_LEVEL;
    }
    return parent.getLeaf() instanceof ClassTree
        ? Nesting.MEMBER : Nesting.LOCAL;
  }

  /**
   * True when the declaration itself or any enclosing class parses as
   * LOCAL nesting (the #368 item-4 fact): a direct local class, a
   * member of one, or any deeper descendant — the parsed counterpart
   * of the textual containment walk through {@code isLocalType}.
   */
  private static boolean locallyEnclosed(TreePath path) {
    for (TreePath p = path; p != null; p = p.getParentPath()) {
      if (p.getLeaf() instanceof ClassTree
          && nestingOf(p) == Nesting.LOCAL) {
        return true;
      }
    }
    return false;
  }

  /**
   * The clean-name entry of one supertype clause expression: tree
   * descent strips annotations/generics (never string surgery), the
   * identifier name is JLS 3.3 folded, and a qualified spelling is
   * rebuilt from the member-select parts. Anything else carries NO
   * extractable name (the classpath shape the sibling gates ignore).
   */
  private static SupertypeEntry supertypeEntry(
      SourcePositionsSpans spans, Tree t) {
    Tree name = cleanNameTree(t);
    if (name instanceof IdentifierTree id && !id.getName().isEmpty()
        // The recall-run fail-closed guard: javac recovery produces
        // IDENTIFIER trees named "<error>" — never validated as a
        // clean supertype naming (the permitsEntry sentinel rule; the
        // recall-6 twin: a legal identifier can never contain the
        // sentinel's angle brackets, so contains is exact).
        && !id.getName().toString().contains("<error>")) {
      String spelling = id.getName().toString();
      return new SupertypeEntry(true, spelling, spelling,
          spans.start(t), spans.end(t), true);
    }
    if (name instanceof MemberSelectTree memberSelect
        // Fail-closed (mirrors permitsEntry's malformed arm): an
        // empty-identifier member select must not mint "p." as a
        // name; a recovered "<error>" sentinel (qualifier or
        // identifier) is never validated.
        && !memberSelect.getIdentifier().isEmpty()
        && !"<error>".contentEquals(memberSelect.getIdentifier())) {
      String qualifier = dottedQualifier(memberSelect.getExpression());
      // The recall-6 sibling sweep: the sentinel can sit in the MIDDLE
      // of a rebuilt chain ("p.<error>.A") — the substring check is
      // exact ('<' and '>' are never identifier parts).
      if (qualifier != null && !qualifier.isEmpty()
          && !qualifier.contains("<error>")) {
        String spelling = qualifier + "." + memberSelect.getIdentifier();
        return new SupertypeEntry(false, spelling, spelling,
            spans.start(t), spans.end(t), true);
      }
    }
    return new SupertypeEntry(false, "", "",
        spans.start(t), spans.end(t), false);
  }

  /** Strips type-use annotations and generic arguments from a type. */
  private static Tree cleanNameTree(Tree t) {
    // Round-24 receipt (5048582042): wildcard arguments in direct supertypes are javac-illegal; this reduction loses the illegality — the follow-up owns the flag (RESOLUTION-367-round23).
    while (true) {
      if (t instanceof AnnotatedTypeTree annotated) {
        t = annotated.getUnderlyingType();
      } else if (t instanceof ParameterizedTypeTree parameterized) {
        t = parameterized.getType();
      } else {
        return t;
      }
    }
  }

  /** The dotted spelling of a qualified name expression, or null. */
  private static String dottedQualifier(Tree t) {
    Tree name = cleanNameTree(t);
    if (name instanceof IdentifierTree id && !id.getName().isEmpty()) {
      return id.getName().toString();
    }
    if (name instanceof MemberSelectTree memberSelect) {
      String qualifier = dottedQualifier(memberSelect.getExpression());
      return qualifier == null
          ? null : qualifier + "." + memberSelect.getIdentifier();
    }
    return null;
  }

  /** The binary name built from the enclosing named-class chain. */
  private static String binaryName(TreePath path, String pkg, String simple) {
    List<String> chain = nameChain(path, simple);
    String joined = String.join("$", chain);
    return pkg.isEmpty() ? joined : pkg + "." + joined;
  }

  /**
   * The DOTTED name of the declaration (the #368 item-5 fact): the
   * package, then the enclosing named-class chain of SIMPLE names
   * verbatim (a literal {@code $} inside one identifier preserved —
   * only the nesting JOINS become dots), joined with dots — the parsed
   * counterpart of the textual dotted form the entry matcher's
   * two-form rule compares.
   */
  private static String dottedName(TreePath path, String pkg, String simple) {
    List<String> chain = nameChain(path, simple);
    String joined = String.join(".", chain);
    return pkg.isEmpty() ? joined : pkg + "." + joined;
  }

  /** The enclosing name chain, outermost first. */
  private static List<String> nameChain(TreePath path, String simple) {
    List<String> chain = new ArrayList<>();
    chain.add(simple);
    for (TreePath p = path.getParentPath(); p != null;
        p = p.getParentPath()) {
      if (p.getLeaf() instanceof ClassTree enclosing
          && !enclosing.getSimpleName().isEmpty()) {
        chain.add(enclosing.getSimpleName().toString());
      }
    }
    java.util.Collections.reverse(chain);
    return chain;
  }

  private static PermitsEntry permitsEntry(
      String source, SourcePositionsSpans spans, Tree t) {
    boolean simple = t instanceof IdentifierTree;
    long start = spans.start(t);
    long end = spans.end(t);
    String spelling = render(source, spans, t);
    // The spelling is the JLS 3.3-FOLDED name from the TREE (the
    // round-21 F1 fold), never the raw source slice — the raw slice
    // carried the backslash spelling and never matched a candidate's
    // name. The dotted form rebuilds from the tree parts.
    String folded = dottedQualifier(t);
    if (folded == null) {
      // Only NON-NAME tree shapes fall back to the raw render (the
      // malformed arm below flags them); name-tree shapes get "" and
      // route into the malformed arm — a member-select bottoming out
      // at a non-name expression must not validate the raw slice
      // (recall-6).
      folded = t instanceof IdentifierTree || t instanceof MemberSelectTree
          ? "" : spelling;
    }
    boolean malformed = !(t instanceof IdentifierTree
        || t instanceof MemberSelectTree)
        || folded.isEmpty()
        // The "<error>" sentinel identifier is never validated (the
        // R3 fail-closed rule).
        || "<error>".contentEquals(folded)
        // Mid-chain sentinel (recall-6): "p.<error>.A" is non-empty
        // and not content-equal to the sentinel, so the substring
        // check is exact ('<' and '>' are never identifier parts).
        || folded.contains("<error>")
        || (t instanceof IdentifierTree id && id.getName().isEmpty())
        // An empty-identifier member select (`permits p.`): the raw
        // spelling "p." would validate clean (recall run's LOW).
        || (t instanceof MemberSelectTree ms
            && ms.getIdentifier().isEmpty());
    return new PermitsEntry(simple, folded, folded, start, end,
        malformed);
  }


  /**
   * The header window (PLAN-368 §4): declaration start through the end
   * of the header — the position of the class body's opening brace when
   * present, else the tree end. This is the {@code clauseEnd}
   * discipline, NOT the {@code SourcePositions} tree extent (the
   * round-3 receipt's boundary case).
   */
  private static Span headerWindow(
      String maskedSource, CompilationUnitTree cut, Trees trees, TreePath path) {
    long start =
        trees.getSourcePositions().getStartPosition(cut, path.getLeaf());
    long end = trees.getSourcePositions().getEndPosition(cut, path.getLeaf());
    // Scans the COMMENT-STRIPPED, literal-masked source and skips
    // braces at paren depth (fresh-eyes M2, r5019256419): annotation
    // argument braces and literal/comment content never terminate the
    // window or poison the paren depth.
    long body = bodyOpening(maskedSource, start);
    if (body >= 0 && (end < 0 || body <= end)) {
      end = body;
    }
    if (end < 0) {
      // Fires only for a truncated/unterminated declaration
      // (recall-4): the unbounded end attributes trailing unit errors
      // to this header — fail-closed (clause reads turn malformed,
      // never fabricated). Wrapper shapes never reach here (NOPOS
      // starts return earlier; countInside guards start < 0).
      end = maskedSource.length();
    }
    return new Span(start, end);
  }

  /**
   * The position of the body's opening brace (or a top-level
   * {@code ;}), PAREN-SHIELDED: braces at paren depth > 0
   * (annotation-array braces) never terminate the header — the
   * unshielded first-brace scan left header recovery errors
   * unattributed (fresh-eyes M2 receipt, the false-DEFINITE
   * direction).
   */
  private static long bodyOpening(String source, long start) {
    // NOPOS start (-1, synthesized/recovered trees): charAt(-1)
    // throws and the blanket catch would degrade the WHOLE unit;
    // fail to no-body-found (round-19 fold).
    if (start < 0) {
      return -1;
    }
    int parenDepth = 0;
    for (int i = (int) start; i < source.length(); i++) {
      char c = source.charAt(i);
      if (c == '(') {
        parenDepth++;
      } else if (c == ')' && parenDepth > 0) {
        parenDepth--;
      } else if (parenDepth == 0 && (c == '{' || c == ';')) {
        return i;
      }
    }
    return -1;
  }

  private static String render(
      String source, SourcePositionsSpans spans, Tree t) {
    long s = spans.start(t);
    long e = spans.end(t);
    if (s < 0 || e < s || e > source.length()) {
      return t.toString();
    }
    return source.substring((int) s, (int) e);
  }

  private static List<long[]> errorPositions(
      DiagnosticCollector<JavaFileObject> collector,
      CompilationUnitTree cut) {
    List<long[]> out = new ArrayList<>();
    for (Diagnostic<? extends JavaFileObject> d
        : collector.getDiagnostics()) {
      if (d.getKind() == Diagnostic.Kind.ERROR && d.getSource() != null
          && d.getSource().toUri().equals(cut.getSourceFile().toUri())) {
        out.add(new long[] {d.getStartPosition(), d.getEndPosition()});
      }
    }
    return out;
  }

  /**
   * Folds every javac-eligible line-terminator escape (backslash,
   * one or more {@code u}s, then 000a/000d, case-insensitive) to a
   * real terminator plus padding spaces — LENGTH-PRESERVING (the
   * multi-u fix), so downstream offsets stay valid. JLS 3.3
   * translates these BEFORE comment recognition, so the comment
   * stripper must see the terminator (recall-run fold).
   */
  static String foldLineTerminatorEscapes(String source) {
    // The CPD dedup: the shared odd-run scan (JavaSourceText) with
    // the terminator-only transform — non-terminator eligible
    // escapes return null and stay verbatim.
    return JavaSourceText.transformEligibleUnicodeEscapes(source,
        (text, hexStart) -> {
          if (!isLineTerminatorHex(text, hexStart)) {
            return null;
          }
          // LENGTH-PRESERVING: the replaced span is 1 backslash +
          // uCount 'u's + 4 hex digits; the replacement pads to
          // exactly that length so offsets stay valid.
          int uCount = 0;
          for (int p = hexStart - 1;
              p >= 0 && text.charAt(p) == 'u'; p--) {
            uCount++;
          }
          char terminator =
              Character.toLowerCase(text.charAt(hexStart + 3)) == 'a'
                  ? '\n' : '\r';
          StringBuilder replacement = new StringBuilder(5 + uCount);
          replacement.append(terminator);
          for (int pad = 0; pad < 4 + uCount; pad++) {
            replacement.append(' ');
          }
          return replacement;
        });
  }

  /**
   * True when the eligible escape's hex digits are exactly the LINE
   * TERMINATOR values 000a/000d (JLS 3.3 hex digits are
   * CASE-INSENSITIVE; the looser per-digit pattern accepted the
   * non-terminator 00da — the recall-pass fix).
   */
  private static boolean isLineTerminatorHex(String source, int hexStart) {
    char third = Character.toLowerCase(source.charAt(hexStart + 2));
    char fourth = Character.toLowerCase(source.charAt(hexStart + 3));
    return source.charAt(hexStart) == '0' && source.charAt(hexStart + 1) == '0'
        && third == '0' && (fourth == 'a' || fourth == 'd');
  }

  /**
   * The errors inside one span, INCLUSIVE of the end position
   * (#368 item-5): a header that cannot terminate cleanly reports
   * its recovery error exactly at the opening brace — an error there
   * is always a header-termination failure, never a body error.
   */
  private static int countInside(List<long[]> errors, Span span) {
    // A NOPOS-start span (synthesized wrappers) counts NOTHING,
    // never every unit error (recall-run neutralization; the G5
    // receipt — mapped() filters the wrappers today, but a future
    // direct reader gets the guarded 0).
    if (span.start() < 0) {
      return 0;
    }
    int count = 0;
    for (long[] e : errors) {
      if (e[0] >= 0 && e[0] >= span.start() && e[0] <= span.end()) {
        count++;
      }
    }
    return count;
  }

  private record SourcePositionsSpans(CompilationUnitTree cut, Trees trees) {
    long start(Tree t) {
      return trees.getSourcePositions().getStartPosition(cut, t);
    }

    long end(Tree t) {
      return trees.getSourcePositions().getEndPosition(cut, t);
    }
  }

  /**
   * The G3 fold's adapter: MemSource's checked URISyntaxException
   * rides the IOException parseUnit already declares (the
   * containment discipline unchanged — an odd-but-legal file name
   * parses, never degrades the unit).
   */
  private static MemSource memSourceOf(
      String source, String unitName) throws IOException {
    try {
      return new MemSource(source, unitName);
    } catch (java.net.URISyntaxException badName) {
      throw new IOException(badName);
    }
  }

  private static final class MemSource extends SimpleJavaFileObject {
    private final String source;

    MemSource(String source, String unitName) throws java.net.URISyntaxException {
      // The round-21 G3 fold: the multi-arg URI constructor escapes
      // the path segment by construction — URI.create threw
      // IllegalArgumentException on file names with spaces/'%' and
      // the blanket catch silently degraded the whole unit. The
      // checked URISyntaxException rides parseUnit's IOException.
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
}
