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
 * The #368 item-1 parse-only permits AST index (PLAN-368 §4): ONE
 * {@code JavacTask.parse()} pass over a source string derives every
 * syntax fact the permits-family migration consumes — kind, simple and
 * binary names, modifier flags (sealed / non-sealed structurally, never
 * textually), clause names with spellings and spans, the permits
 * entries with their malformed flags, and the per-type parse-error
 * attribution.
 *
 * <p>PARSE-ONLY DISCIPLINE (the 2026-12-18 owner ruling's HARD
 * requirement): this class invokes {@code task.parse()} and NEVER
 * {@code task.analyze()}. Parse is robust and compile-insensitive — the
 * right mechanism for gates and admission decisions; the mint channel
 * stays textual-authoritative and is untouched by this index.
 *
 * <p>ERROR ATTRIBUTION (PLAN-368 §4, the round-3 receipt): a type's
 * header window runs from the declaration start to the end of its
 * header (the {@code clauseEnd} discipline), NOT the
 * {@code SourcePositions} tree extent — for {@code class U extends B)
 * \{} javac reports the error at position 17, exactly AT the extends
 * extent boundary {@code [16..17]} but inside the window
 * {@code [0..19)}. A parse-error position inside the window makes the
 * type's clause reads malformed; an unrelated error elsewhere in the
 * unit (a broken method body) never poisons the read — the current
 * entry-local semantics, preserved.
 *
 * <p>MALFORMED PERMITS: javac recovery yields permits entries whose
 * source span is EMPTY ({@code permits \{\}} and the {@code A,,B} hole
 * both parse as a zero-width identifier — receipt: spelling empty at
 * span {@code [27..27]}). An entry is malformed iff its span is empty,
 * its identifier name is empty, or recovery produced a non-identifier
 * ({@code ErroneousTree}) entry.
 *
 * <p>COMPACT UNITS (ruling R1): parsing runs under the lane JVM; under
 * JDK 17 a compact unit parses as ERRONEOUS top-level trees and
 * {@link #parse} still returns what recovery produced — compact-unit
 * shapes ride the java25-lane discipline, mirroring the coverage lane's
 * two-invocation design.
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
   * One extends/implements clause entry (the #368 item-4 shape, modeled
   * on {@link PermitsEntry}): the CLEAN NAME — type-use annotations and
   * generic arguments stripped by TREE DESCENT, never by string surgery
   * (probe receipts, pinned Temurin 17.0.21.1+2: an annotated
   * supertype parses as {@code AnnotatedTypeTree} wrapping the
   * identifier, a generic one as {@code ParameterizedTypeTree} carrying
   * it as the type, and an annotation on the QUALIFIER renders into the
   * {@code MemberSelectTree} slice, so the qualified spelling is
   * rebuilt from the tree parts; a unicode-escaped name is the JLS 3.3
   * folded {@code IdentifierTree} name) — plus its source span and
   * whether the name was extractable at all (recovered
   * {@code ErroneousTree}/empty entries are not: they read as the
   * classpath shape the sibling gates already ignore, the #264
   * sibling-side residual).
   */
  record SupertypeEntry(
      boolean simple, String spelling, String dottedForm, long start,
      long end, boolean extractable) {}

  /**
   * The parsed facts of one class-like declaration, in document order.
   * {@code modifiersEnd} is the ModifiersTree extent end (NOPOS {@code -1}
   * exactly when the declaration has no modifiers/annotations; for
   * {@code @interface} it ends right after the {@code '@'} — the
   * item-2 probe receipts), and {@code treeEnd} is the ClassTree extent
   * end (the character before it is the body's closing brace for every
   * complete declaration). {@code locallyEnclosed} (item 4) is true
   * when the declaration itself or any enclosing class parses as LOCAL
   * nesting (a local class has no canonical name, JLS 6.7 — the
   * textual containment-walk counterpart); the entry lists are the
   * clean-name supertype clause entries the sibling machinery matches.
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
   * Parses one source string (a whole compilation unit). Never returns
   * null. THE RECALL-4 PROBE RECEIPT corrects the former claim
   * ("yields {@code parseFailed} rather than silently empty facts"):
   * javac RECOVERS unusable sources to tree-less units with
   * {@code parseFailed == false}, so the actual fail-closed contract
   * is EMPTINESS — a recovered-but-empty parse yields zero named
   * types, the index is INERT for the file, and the textual R3
   * fallback owns it. {@code parseFailed} marks only the throwing /
   * failed-parse arm (the incomplete-scan-visibility rule holds
   * either way: the file is never silently trusted).
   */
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  static UnitFacts parse(String source) {
    // The round-21 F3 fold: the TEST-SEAM-ONLY default — the fixed
    // name "PermitsAstIndex" is the EXACT phantom-wrapper name the
    // item-6 fix removed from the production path (a 25+ JVM
    // synthesizes the compact-unit implicit class named after the
    // unit). A synthetic marker prevents any phantom collision with a
    // real class name; production threads the FILE name
    // (SourceMetadataScannerFileExtracts.unitNameOf) and never lands
    // here. Receipt: the recall run's LOW.
    return parse(source, "PermitsAstIndexSyntheticUnit");
  }

  /**
   * Parses one source string with the in-memory unit named after the
   * FILE it came from (the #368 item-6 phantom-wrapper defect fix):
   * under a 25+ JVM javac synthesizes the compact-unit implicit class
   * NAMED AFTER THE UNIT — with the pre-item-6 fixed name every such
   * wrapper was a phantom {@code class PermitsAstIndex} (the item-2
   * j11e receipt); named after the file, the wrapper is identifiable
   * and the permits facts of the members it carries (probe receipts,
   * pinned Temurin 25.0.5.1+2: wrapper {@code [CLASS, file-named,
   * final, TOP_LEVEL, NOPOS extent]}, members as {@code MEMBER} trees
   * with their own permits entries).
   */
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  static UnitFacts parse(String source, String unitName) {
    try {
      return parseUnit(source, unitName);
    } catch (IOException | RuntimeException | StackOverflowError parseFailure) {
      // Fail-closed: a throwing parse is parseFailed, never silent.
      // RuntimeException included deliberately (the AdvisoryJavacPartitioner
      // containment discipline): javac's recovery can throw on pathological
      // input, and the whole unit must degrade, not the scan.
      // StackOverflowError ONLY (the round-21 fold, thread 5028899015):
      // deeply nested source is javac's documented parse-only failure
      // mode and this class runs from the scanner hot path. Other
      // Errors (OutOfMemoryError above all) ESCAPE per the repository
      // convention (JavacSourceSymbolIndex's receipt): masking JVM
      // failure as a text-layer fallback hides the failure from the
      // operator — the previously-broad Error catch was removed.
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
    // CodeRabbit round 1 (PR #381, the quick win): the mask is built
    // ONCE per compilation unit — the per-declaration call made the
    // masking work O(D*N) in file size (every typeFacts call copied
    // and scanned the whole source). CodeRabbit r5019256419 (the
    // retained second finding): comments are stripped FIRST
    // (offset-preserving), then literals masked — the production
    // chain (SourceMetadataScannerFileExtracts: maskStringLiterals
    // over the comment-stripped structural source), mirrored here. A
    // comment paren never elevates the paren shield and a comment
    // brace never truncates the window (the two r5019256419 RED
    // receipts), and a quote inside a comment never opens a bogus
    // literal span (the ordering probe). Both transforms preserve
    // offsets, so all positions stay valid against the raw source.
    // The recall-run escape-awareness fold: a line-terminator unicode
    // escape (backslash-u-000a / -000d) inside a // comment ends it for JAVAC (JLS 3.3 translates
    // before comment recognition — the text after the fold is REAL
    // code), but the raw-view comment stripper blanks it as comment
    // interior, so the window could run past the real body-opening
    // brace (a body parse error becoming a header error — the same
    // false-attribution direction r5019256419 closed). The fold is
    // LENGTH-PRESERVING (the terminator + padding spaces), applied
    // under the manual odd-run parity scan (a naive regex matches
    // even runs and inverts the lookalikes — the neutralize
    // discipline), so all offsets stay valid.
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
   * The clean-name entry of one supertype clause expression: descends
   * through type-use annotations and generic arguments (never string
   * surgery — the probe receipts), folds the identifier name (JLS 3.3),
   * and rebuilds a qualified spelling from the member-select parts so a
   * qualifier annotation stays out of the comparable form. An
   * expression that recovers to anything else carries NO extractable
   * name (the classpath shape the sibling gates ignore).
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
        // The recall-run fail-closed guards (mirroring permitsEntry's
        // malformed arm): a recovered `extends p.` (an EMPTY-identifier
        // member select) must not mint the raw spelling "p." as an
        // extractable name, and a recovered {@code <error>} sentinel
        // (qualifier or identifier) is never validated as a clean
        // supertype naming — the over-ACCEPT direction the permits
        // side closes.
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
    // Round-24 receipt (thread 5048582042): wildcard arguments in
    // direct supertypes are javac-illegal; this reduction loses the
    // illegality — the follow-up issue owns the flag (RESOLUTION-367-round23).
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
    // The round-21 F1 fold (the recall run's MEDIUM): the spelling is
    // the JLS 3.3-FOLDED name — derived from the TREE like the sibling
    // SupertypeEntry ("a unicode-escaped name is the folded
    // IdentifierTree name"), never the raw source slice. The raw
    // slice carried the backslash spelling (`permits Us\\u0061se`
    // never matched a candidate's name in the entry-matchers) — the
    // exact divergence class this index was built to close. The
    // dotted form rebuilds from the tree parts (the member-select
    // qualifier + identifier, the identifier alone for a simple
    // entry).
    String folded = dottedQualifier(t);
    if (folded == null) {
      // Only the NON-NAME tree shapes fall back to the raw render
      // (the malformed arm below flags them). An IdentifierTree or
      // MemberSelectTree NEVER gets rescued (the recall-6 fix): a
      // member-select whose qualifier chain bottoms out at a non-name
      // expression (a recovered `permits f().A`) returned null here,
      // and the raw slice "f().A" validated as a CLEAN entry — the
      // exact F2-class over-ACCEPT the adjacent comment claims closed.
      // The empty string routes the name-tree shapes into the
      // malformed arm below.
      folded = t instanceof IdentifierTree || t instanceof MemberSelectTree
          ? "" : spelling;
    }
    boolean malformed = !(t instanceof IdentifierTree
        || t instanceof MemberSelectTree)
        || folded.isEmpty()
        // The spike-1 hazard (i), landed here as the F1 companion:
        // javac recovery produces IDENTIFIER trees named "<error>"
        // (the error sentinel) — never validated as a clean entry
        // (the R3 fail-closed rule for error-carrying units).
        || "<error>".contentEquals(folded)
        // The recall-6 mid-chain sentinel: dottedQualifier rebuilds
        // from arbitrarily deep chains without per-segment checks, so
        // a recovered `permits p.<error>.A` folds to "p.<error>.A" —
        // non-empty, not content-equal to the sentinel, validated
        // clean. The sentinel can never appear in a LEGAL identifier
        // ('<' and '>' are not identifier parts), so the substring
        // check is exact.
        || folded.contains("<error>")
        || (t instanceof IdentifierTree id && id.getName().isEmpty())
        // The recall run's LOW (the empty-identifier member-select):
        // javac recovery can produce `permits p.` — a member-select
        // whose identifier is EMPTY; the raw spelling "p." would
        // validate as a clean qualified name (the over-ACCEPT
        // direction the class fail-closes against).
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
    // The fresh-eyes M2 / review F1 receipts plus CodeRabbit
    // r5019256419: the scan runs over the COMMENT-STRIPPED,
    // literal-masked source (both offset-preserving, built once per
    // unit by the caller) and skips braces at paren depth — a header
    // annotation's argument braces (@SuppressWarnings({"x"})) and the
    // braces/semicolons inside its string literals never terminate
    // the window, an unbalanced paren inside an annotation string
    // cannot poison the paren depth (the textual arm's own masking
    // discipline, mirrored here), and a comment is GONE before the
    // scan: its parens never elevate the shield and its braces never
    // terminate the window (the two r5019256419 RED receipts).
    long body = bodyOpening(maskedSource, start);
    if (body >= 0 && (end < 0 || body <= end)) {
      end = body;
    }
    if (end < 0) {
      // The recall-4 RECEIPT: this fallback fires only for a
      // truncated/unterminated declaration (no body brace, no tree
      // end) — a source javac reports as unterminated, where the
      // header genuinely cannot terminate. The unbounded end
      // attributes trailing unit errors to this header, the
      // fail-closed direction (clause reads turn malformed, never
      // fabricated); the wrapper shapes never reach here (NOPOS
      // starts return earlier, and countInside guards start < 0).
      end = maskedSource.length();
    }
    return new Span(start, end);
  }

  /**
   * The position of the body's opening brace (or a top-level
   * {@code ;} for a bodyless declaration), PAREN-SHIELDED (the
   * fresh-eyes M2 receipt): an annotation-array brace
   * ({@code @SuppressWarnings({"x"})}) is always inside the
   * annotation's argument parentheses, so braces at paren depth
   * greater than zero never terminate the header — the unshielded
   * first-brace scan truncated the window at the annotation's
   * {@code {} and left the header's own recovery errors
   * unattributed (probe: the annotated
   * {@code class U extends B) {}} reported headerErrors=0 where the
   * unannotated shape reports 1 — the false-DEFINITE direction).
   */
  private static long bodyOpening(String source, long start) {
    // The round-19 OCR round-2 fold: a NOPOS start (-1, the
    // synthesized/recovered tree shape — SourcePositions returns
    // NOPOS for compact-unit wrappers under a 25+ JVM) must not
    // enter the loop — charAt(-1) throws and the blanket catch in
    // parse degrades the WHOLE unit to the text-layer fallback
    // instead of letting the mapped() start<0 skip handle the one
    // synthesized declaration. Fail to no-body-found (the end<0
    // fallback downstream).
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
   * Folds every javac-ELIGIBLE line-terminator escape (backslash,
   * one or more {@code u}s, then the hex digits 000a/000d — JLS 3.3
   * hex digits are case-insensitive) to a real line terminator plus
   * padding spaces (LENGTH-PRESERVING: the replaced span is
   * 1 backslash + uCount u's + 4 hex digits, and the replacement is
   * the terminator + exactly that many minus one padding spaces, so
   * every downstream offset stays valid against the raw source — the
   * multi-u fix; the former fixed-6-char form shrank multi-u
   * escapes), the manual ODD-RUN parity scan (an even-length
   * backslash run is the lookalike class — never folded; a naive
   * regex inverts it, the neutralize discipline). JLS 3.3 translates
   * these escapes BEFORE comment recognition, so the comment stripper
   * must see the terminator to end the comment where javac ends it —
   * the recall-run escape-awareness fold on the masked-source chain.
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
          // The recall pass's length-preservation fix: the replaced
          // span is 1 backslash + uCount 'u's + 4 hex digits
          // (JLS 3.3 allows the multi-u form); the replacement is the
          // terminator + EXACTLY enough padding spaces to match that
          // span, so every downstream offset stays valid (the fixed
          // 6-char form shrank multi-u escapes and shifted the
          // header window against the raw-source spans).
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
   * CASE-INSENSITIVE — an uppercase A/D spelling is the same escape;
   * the recall pass's two bug fixes: the case-sensitive miss and the
   * {\u00da} false positive — the looser per-digit pattern accepted
   * the non-terminator 00da).
   */
  private static boolean isLineTerminatorHex(String source, int hexStart) {
    char third = Character.toLowerCase(source.charAt(hexStart + 2));
    char fourth = Character.toLowerCase(source.charAt(hexStart + 3));
    return source.charAt(hexStart) == '0' && source.charAt(hexStart + 1) == '0'
        && third == '0' && (fourth == 'a' || fourth == 'd');
  }

  /**
   * The errors inside one span, INCLUSIVE of the end position (the
   * #368 item-5 boundary receipt): the header window ends AT the
   * body-opening brace, and a header that cannot terminate cleanly
   * ({@code class G extends Base< { }) has its recovery error reported
   * exactly THERE — the round-3 boundary fact extended by one
   * position. An error at the opening brace is always a
   * header-termination failure, never a body error (body errors sit
   * strictly after it).
   */
  private static int countInside(List<long[]> errors, Span span) {
    // The recall-run neutralization: a NOPOS-start span (the
    // synthesized-wrapper shape — headerWindow falls back to
    // [-1, length)) must count NOTHING, never every unit error
    // (the e[0] >= 0 conjunct alone did not close it: every VALID
    // position still satisfied the -1 lower bound). The G5 receipt
    // holds — TypeFacts carries the value and mapped() filters the
    // wrappers today, but a future direct reader gets the guarded 0.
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
      // The round-21 G3 fold (the recall run's MEDIUM): the multi-arg
      // URI constructor — URI.create threw IllegalArgumentException on
      // file names with spaces, '%', or other URI-significant
      // characters, and the blanket catch in parse() silently
      // converted it to parseFailed (the WHOLE unit degrading to the
      // text-layer fallback with no diagnostic — defeating the item-6
      // name-threading for exactly those files). The multi-arg form
      // escapes the path segment by construction; its checked
      // URISyntaxException rides parseUnit's IOException (the
      // containment discipline unchanged).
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
