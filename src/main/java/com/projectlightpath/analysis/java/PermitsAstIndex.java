package com.projectlightpath.analysis.java;

import com.sun.source.tree.AnnotatedTypeTree;
import com.sun.source.tree.ArrayTypeTree;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.ErroneousTree;
import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.ImportTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.ModifiersTree;
import com.sun.source.tree.ParameterizedTypeTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.WildcardTree;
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
 * The item-1 parse-only permits AST index (the plan §4): ONE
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
 * <p>ERROR ATTRIBUTION (the plan §4, the the): a type's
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
   * One extends/implements clause entry (the item-4 shape, modeled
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
   * classpath shape the sibling gates already ignore, the
   * sibling-side residual — an ARRAY entry is NOT that class, and
   * it is NOT extractable either: `I[]` takes the fallback branch
   * with an EMPTY spelling, because arrays are javac-rejected in
   * every supertype position at attribution time (parse-clean) —
   * {@code arrayPresent}  is the ONLY never-admitted marker
   * an array entry carries; the extractable-keyed filters never
   * see it by name. {@code wildcardPresent} is set when the entry
   * carries a WILDCARD javac rejects in a supertype position: in the
   * entry's OWN (first-level) type arguments ({@code I<?>} reduces
   * to {@code I}; a DIRECT argument wildcard is javac-rejected in
   * every supertype clause position while NESTED wildcards like
   * {@code I<L<?>>} are legal Java and must not flag), or in the
   * QUALIFIER CHAIN of an entry-level member-select
   * ({@code p.Outer<?>.Inner} and its parameterized-wrapper /
   * annotation-wrapped variants — a STATIC member's selection from a
   * parameterized qualifier is javac-rejected; the inner-class
   * variant rides the registered over-reject). Either way the entry
   * is present-but-never-admitted, the same observable as
   * {@code extractable == false} at the entry-based consumers.
   */
  record SupertypeEntry(
      boolean simple, String spelling, String dottedForm, long start,
      long end, boolean extractable, boolean wildcardPresent,
      boolean arrayPresent) {}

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
  record UnitFacts(
      List<TypeFacts> types, List<ImportFact> imports, boolean parseFailed) {
    /** The two-arg shape (the test seams). */
    UnitFacts(List<TypeFacts> types, boolean parseFailed) {
      this(types, List.of(), parseFailed);
    }
  }

  /**
   * One import declaration, tree-extracted: staticImport from
   * ImportTree.isStatic(), onDemand structural (the member-select IS
   * the star, never a string endsWith), errorSentinel for the <error>
   * shapes (keyword-dot, escaped keyword) — fail-closed, both probes.
   */
  record ImportFact(
      boolean staticImport, String qualifiedName, boolean onDemand,
      boolean errorSentinel, long start, long end) {

    /**
     * A type-on-demand package import: on-demand, non-static (a static
     * on-demand imports MEMBERS, JLS 7.5.4 — never the package's
     * types), non-sentinel. Single owner of the facts lanes' package
     * filter — a copy cannot drift.
     */
    boolean typeOnDemandPackageFact() {
      return onDemand && !staticImport && !errorSentinel;
    }

    /**
     * True for a sentinel whose source slice carries a unicode escape —
     * the folded spellings every textual lane is blind to (JLS 3.3
     * folds before lexing; the raw slice keeps the escape text; only
     * the LOWERCASE-u form folds). The bounds guards (start>=0,
     * end<=length) defend the PUBLIC constructor surface: tests build
     * facts by hand, the parser never produces malformed spans.
     */
    boolean foldedSentinel(String source) {
      return errorSentinel && start >= 0 && end > start
          && end <= source.length()
          && source.substring((int) start, (int) end).indexOf("\\u") >= 0;
    }

    /**
     * A sentinel that supplies (the supplier sites' shared retain):
     * folded (any escape — the over-abstain direction) or an
     * unterminated star (the missing-semi shape; the
     * semicolon-terminated slice stays excluded).
     */
    boolean sentinelSupplies(String source) {
      if (!errorSentinel) {
        return false;
      }
      if (staticImport && foldedSentinel(source)) {
        return true;
      }
      if (!staticImport || start < 0 || end <= start
          || end > source.length()) {
        return false;
      }
      String stripped = source.substring((int) start, (int) end)
          .replaceAll("\\s+", "").replaceAll("/\\*.*?\\*/", "");
      return stripped.contains(".*") && !stripped.endsWith(";");
    }

    /**
     * A sentinel whose source slice is on-demand-shaped (ends
     * {@code .*;} after whitespace strip) — never a single-shaped
     * shadow (JLS 6.4.1); a NON-star sentinel is single-shaped.
     * A zero-length slice is single-shaped (conservative: it vetoes).
     */
    boolean onDemandShapedSentinel(String source) {
      if (!errorSentinel || start < 0 || end <= start
          || end > source.length()) {
        return false;
      }
      // Boundary-robust: the missing-semi tail (an unterminated star
      // at EOF or before the next token) counts — the star shape is
      // the semantics, the semicolon is not.
      String stripped = source.substring((int) start, (int) end)
          .replaceAll("\\s+", "").replaceAll("/\\*.*?\\*/", "");
      return stripped.endsWith(".*;") || stripped.endsWith(".*");
    }
  }

  private PermitsAstIndex() {}

  /**
   * Parses one source string (a whole compilation unit). Never returns
   * null; parseFailed ONLY when javac yields NO tree at all. Partial
   * recovery stays visible through the error sentinels and
   * header-error counts — never silently dropped.
   */
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  static UnitFacts parse(String source) {
    return parse(source, "PermitsAstIndex");
  }

  /**
   * Parses one source string with the in-memory unit named after the
   * FILE it came from (the item-6 phantom-wrapper defect fix):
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
      // RuntimeException AND StackOverflowError included: javac's
      // recursive-descent parser overflows on deeply nested input —
      // the whole unit must degrade, not the scan.
      return new UnitFacts(List.of(), List.of(), true);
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
        List.of(new MemSource(source, unitName)));
    Iterable<? extends CompilationUnitTree> parsed = task.parse();
    Trees trees = Trees.instance(task);
    List<TypeFacts> types = new ArrayList<>();
    List<ImportFact> imports = new ArrayList<>();
    boolean anyTree = false;
    for (CompilationUnitTree cut : parsed) {
      anyTree = true;
      collect(cut, trees, source, collector, types);
      for (ImportTree imp : cut.getImports()) {
        imports.add(importFact(imp, trees, cut, collector, source));
      }
    }
    return new UnitFacts(List.copyOf(types), List.copyOf(imports), !anyTree);
  }

  /**
   * One import's tree facts: the qualified name is rebuilt by tree
   * descent, never from the rendered source; on-demand is structural;
   * the <error> sentinel is detected BOTH structurally (ErroneousTree)
   * and by an error diagnostic overlapping the span — javac's
   * recovery shape varies, both probes fire fail-closed.
   */
  private static ImportFact importFact(
      ImportTree imp, Trees trees, CompilationUnitTree cut,
      DiagnosticCollector<JavaFileObject> collector, String source) {
    boolean[] sentinel = { false };
    String name = qualifiedName(imp.getQualifiedIdentifier(), sentinel);
    boolean errorInSpan = false;
    com.sun.source.util.SourcePositions positions =
        trees.getSourcePositions();
    long start = positions.getStartPosition(cut, imp);
    long end = positions.getEndPosition(cut, imp);
    // Every recovery shape yields a VALID span (start>=0, end>=start;
    // the end==NOPOS corner is unreachable; the clean-render
    // recovery-drop shape is the separation working as designed).
    // Boundary rule: an error INSIDE [start,end) always counts; an
    // error exactly AT end counts IFF the slice does not end with ';'
    // — a completed import's boundary error is not its own, while the
    // missing-semicolon/EOF errors sit AT the boundary of an
    // incomplete tree and stay fail-closed (probed under the pinned
    // JDK).
    if (start >= 0 && end >= start) {
      for (Diagnostic<? extends JavaFileObject> diagnostic
          : collector.getDiagnostics()) {
        if (diagnostic.getKind() == Diagnostic.Kind.ERROR
            && diagnostic.getPosition() >= start
            && (diagnostic.getPosition() < end
                || (diagnostic.getPosition() == end
                    && !sliceEndsWithSemicolon(source, start, end)))) {
          errorInSpan = true;
          break;
        }
      }
    }
    boolean errorSentinel = errorInSpan || sentinel[0] || name.isEmpty()
        // Javac recovery can render an erroneous SEGMENT as the literal
        // error name (`foreign.<error>`) with neither an ErroneousTree
        // nor an in-span diagnostic — no legal identifier contains
        // '<', so a rendered error fragment fails closed here.
        || name.indexOf('<') >= 0;
    return new ImportFact(imp.isStatic(), errorSentinel ? "" : name,
        !errorSentinel && imp.getQualifiedIdentifier() != null
            && imp.getQualifiedIdentifier().getKind()
                == Tree.Kind.MEMBER_SELECT
            && ((MemberSelectTree) imp.getQualifiedIdentifier())
                .getIdentifier().contentEquals("*"),
        errorSentinel, start, end);
  }

  /** True when the source slice [start,end) terminates a completed
   *  import: the last non-whitespace character is ';'. */
  static boolean sliceEndsWithSemicolon(
      String source, long start, long end) {
    if (end > source.length()) {
      return false;
    }
    for (int i = (int) end - 1; i >= (int) start; i--) {
      char c = source.charAt(i);
      if (!Character.isWhitespace(c)) {
        return c == ';';
      }
    }
    return false;
  }

  /** Renders the qualified identifier by tree descent; the sentinel
   * flag is set when the descent hits an erroneous node. */
  private static String qualifiedName(Tree tree, boolean[] sentinel) {
    if (tree == null) {
      sentinel[0] = true;
      return "";
    }
    if (tree instanceof ErroneousTree) {
      sentinel[0] = true;
      return "";
    }
    if (tree instanceof IdentifierTree identifier) {
      return identifier.getName().toString();
    }
    if (tree instanceof MemberSelectTree select) {
      String qualifier = qualifiedName(select.getExpression(), sentinel);
      String identifier = select.getIdentifier().toString();
      if (identifier.contentEquals("*")) {
        return qualifier;
      }
      return qualifier.isEmpty() ? identifier : qualifier + "." + identifier;
    }
    sentinel[0] = true;
    return "";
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
    // an earlier review: the mask is built
    // ONCE per compilation unit — the per-declaration call made the
    // masking work O(D*N) in file size (every typeFacts call copied
    // and scanned the whole source). the earlier review r5019256419 (the
    // retained second finding): comments are stripped FIRST
    // (offset-preserving), then literals masked — the production
    // chain (SourceMetadataScannerFileExtracts: maskStringLiterals
    // over the comment-stripped structural source), mirrored here. A
    // comment paren never elevates the paren shield and a comment
    // brace never truncates the window (the two r5019256419 RED
    // receipts), and a quote inside a comment never opens a bogus
    // literal span (the ordering probe). Both transforms preserve
    // offsets, so all positions stay valid against the raw source.
    String masked =
        JavaSourceText.maskStringLiterals(JavaSourceText.stripComments(source));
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
   * LOCAL nesting (the item-4 fact): a direct local class, a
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
    //: the flag reads the ORIGINAL tree — cleanNameTree is a
    // pure function (it loops on a local variable and returns a new
    // Tree, never mutating the argument), so no ordering dependency
    // exists between the two reads; the flag simply reads the
    // type arguments cleanNameTree's own descent does not carry.
    boolean wildcardPresent = containsWildcard(t);
    //: an ARRAY entry is javac-rejected in every
    // supertype position at ATTRIBUTION time (parse-clean) — the
    // entry is never-admitted by its shape alone; the recovery
    // shapes (ErroneousTree, primitives) remain the classpath class.
    boolean arrayPresent = topLevelArray(t);
    Tree name = cleanNameTree(t);
    if (name instanceof IdentifierTree id && !id.getName().isEmpty()) {
      String spelling = id.getName().toString();
      return new SupertypeEntry(true, spelling, spelling,
          spans.start(t), spans.end(t), true, wildcardPresent,
          arrayPresent);
    }
    if (name instanceof MemberSelectTree memberSelect) {
      String qualifier = dottedQualifier(memberSelect.getExpression());
      if (qualifier != null) {
        String spelling = qualifier + "." + memberSelect.getIdentifier();
        return new SupertypeEntry(false, spelling, spelling,
            spans.start(t), spans.end(t), true, wildcardPresent,
            arrayPresent);
      }
    }
    return new SupertypeEntry(false, "", "",
        spans.start(t), spans.end(t), false, wildcardPresent,
        arrayPresent);
  }

  /** True when the entry's own type is an array (annotations unwrapped). */
  private static boolean topLevelArray(Tree t) {
    Tree probe = t;
    while (probe instanceof AnnotatedTypeTree annotated) {
      probe = annotated.getUnderlyingType();
    }
    return probe instanceof ArrayTypeTree;
  }

  /**
   * True when the type expression carries a WILDCARD javac rejects
   * in a supertype position — the entry's own DIRECT type-argument
   * list (a class's implements, an interface's or class's extends),
   * or the QUALIFIER CHAIN of an entry-level member-select
   * (p.Outer<?>.Inner and its parameterized-wrapper and
   * annotation-wrapped variants): javac rejects a first-level
   * argument wildcard in every supertype clause position at
   * ATTRIBUTION time (parse-clean — the JLS grammar's ClassType
   * TypeArguments accept wildcards; the rejection is the "unexpected
   * type" attribution error). PERMITS entries never reach this scan
   * (they flow through {@code permitsEntry}, which marks only the
   * non-identifier/empty-render shapes malformed; a qualified
   * wildcard permits entry lands as a well-formed entry carrying
   * the wildcard verbatim in its spelling — the permits-lane gates
   * read it there, never this flag). {@code G&lt;?[]&gt;} is likewise
   * javac-rejected (the header-error gates retain it). NESTED
   * wildcards are legal Java
   * ({@code G&lt;L&lt;?&gt;&gt;}, {@code G&lt;G&lt;?&gt;[]&gt;}) and must not
   * flag. A wildcard under an ARRAY entry ({@code G&lt;?&gt;[]}) is
   * covered by the entry's {@code arrayPresent} shape — arrays are
   * never-admitted regardless of their element. Annotation wrappers
   * unwrap. TWO levels are scanned: the entry's OWN first-level
   * argument list, and the QUALIFIER CHAIN of an entry-level
   * member-select ({@code p.Outer<?>.Inner}, including under a
   * parameterized wrapper {@code p.Outer<?>.Inner<String>}). The
   * "cannot select a static class from a parameterized type"
   * rejection holds for STATIC members; a NON-STATIC inner class
   * selected within its enclosing context is LEGAL there — the
   * parse-level scan cannot see the target's staticness, so it
   * flags the shape unconditionally: a receipted OVER-REJECT
   * (retain, the safe direction) on the legal inner-class shape,
   * never a false DEFINITE over the rejected static shape.
   * REGISTERED RESIDUALS (javac-rejected, no wildcard the scan
   * reaches): a parameterized qualifier without a first-level
   * wildcard argument ({@code G<String>.H}, {@code G<L<?>>.H}) and
   * the argument-position parameterized selection
   * ({@code Wrap<p.Outer<?>.Inner>} with a STATIC Inner) — both
   * outside the wildcard|array kinds.
   */
  private static boolean containsWildcard(Tree t) {
    Tree unwrapped = t;
    while (unwrapped instanceof AnnotatedTypeTree annotated) {
      unwrapped = annotated.getUnderlyingType();
    }
    if (unwrapped instanceof MemberSelectTree memberSelect) {
      // A QUALIFIER's type arguments (p.Outer<?>.Inner) make a STATIC
      // member's entry javac attribution-rejected ("cannot select a
      // static class from a parameterized type"); an inner-class
      // selection within its enclosing context is legal there, and
      // the parse-level scan cannot see the target's staticness —
      // the flag is unconditional, over-rejecting that legal shape
      // (retain, the safe direction; the registered receipt). The
      // entry-level member-select unwraps to its qualifier so the
      // parameterized scan sees the wildcard. A NESTED argument
      // qualifier (Wrap<Outer<?>.Inner>) never reaches this branch —
      // only the argument scan below applies there, and it flags
      // DIRECT wildcards only (the static-member variant rides the
      // registered residual).
      return containsWildcard(memberSelect.getExpression());
    }
    if (!(unwrapped instanceof ParameterizedTypeTree parameterized)) {
      return false;
    }
    for (Tree argument : parameterized.getTypeArguments()) {
      Tree arg = argument;
      while (arg instanceof AnnotatedTypeTree ann) {
        arg = ann.getUnderlyingType();
      }
      if (arg instanceof WildcardTree) {
        return true;
      }
    }
    // The parameterized wrapper's BASE may itself be an entry-level
    // member-select (p.Outer<?>.Inner<String>), possibly
    // annotation-wrapped (p.Outer<?>.@A Inner<String>) — the
    // wrapper's own arguments are scanned above, the base below;
    // containsWildcard unwraps annotations at every level. A legal
    // generic entry's base is an identifier or an unparameterized
    // member-select, so this cannot flag legal nested-argument
    // wildcards.
    return containsWildcard(parameterized.getType());
  }

  /**
   * #448: true when ANY entry is never-admitted (wildcard- or
   * array-bearing — javac attribution-rejects both in every supertype
   * position, parse-clean). The MARK-class consumers' single detection
   * point; each consumer keeps its own fail-closed DECISION local
   * (clause-non-parseable, abstain, sweep-reject, verdict-REJECT — the
   * directions differ by design, and a shared verdict here would
   * flatten them). Never-admitted detection lives HERE, never in
   * per-site scans — scoped to the two ENTRY-LEVEL kinds the #399
   * sweep covers (wildcard, array). REGISTERED RESIDUALS: (a)
   * OUTSIDE the kinds, each javac attribution-rejected yet carrying
   * NEITHER flag, parse-clean and admissible by name — an ILLEGAL
   * TYPE ARGUMENT inside an extractable generic entry ({@code class
   * Sib extends G<int>: "unexpected type / required: reference /
   * found: int"}), a parameterized qualifier without a first-level
   * wildcard argument ({@code G<String>.H}, {@code G<L<?>>.H}), and
   * the argument-position parameterized selection
   * ({@code Wrap<p.Outer<?>.Inner>} with a STATIC Inner) — the last
   * two "cannot select a static class from a parameterized type";
   * the class is GENERIC — any depth of parameterized-qualifier or
   * argument-position selection beyond a first-level wildcard (the
   * deeper chains {@code p.G<p.Outer<?>.Inner>.Inner} included)
   * rides it; (b) OVER-REJECTS INSIDE the wildcard kind — a
   * NON-STATIC inner class selected within its enclosing context
   * ({@code class Outer<T> { class Inner {} class Inner2 extends
   * Outer<?>.Inner {} }}) is LEGAL Java yet flagged, the parse-level
   * scan blind to the target's staticness; and the ANNOTATED
   * member-segment variant under a parameterized qualifier
   * ({@code p.Outer<?>.@A Inner<String>}) reads javac-ACCEPTED
   * under 17.0.21.1+2 where its plain form rejects — the flag
   * covers both, retain, the safe direction, never a false DEFINITE.
   */
  static boolean anyNeverAdmitted(List<SupertypeEntry> entries) {
    for (SupertypeEntry entry : entries) {
      if (entry.wildcardPresent() || entry.arrayPresent()) {
        return true;
      }
    }
    return false;
  }

  /**
   * #448: the EXCLUDE-class consumers' entry view — the
   * name-admissible entries only: extractable and non-wildcard
   * (arrays are never extractable, so extractability alone excludes
   * them; the wildcard conjunct is load-bearing — a wildcard entry
   * IS extractable, unlike an array). The two
   * ENTRY-LEVEL kinds' never-admitted entries are INVISIBLE to
   * naming/matching by construction; the REGISTERED RESIDUALS at
   * {@code anyNeverAdmitted} (the argument-level and
   * parameterized-qualifier shapes) are javac-rejected yet still
   * admitted here — the kinds' boundary, registered above.
   * PRESENCE-class consumers must keep reading the RAW list: {@code
   * class C implements int} parses CLEAN and its entry carries NO
   * wildcard and NO array flag — an excluding view here would stop
   * the present-empty gates from firing, the fail-open direction.
   */
  static List<SupertypeEntry> admissibleEntries(
      List<SupertypeEntry> entries) {
    List<SupertypeEntry> admissible = new ArrayList<>();
    for (SupertypeEntry entry : entries) {
      if (entry.extractable() && !entry.wildcardPresent()) {
        admissible.add(entry);
      }
    }
    return admissible;
  }

  /** Strips type-use annotations and generic arguments from a type. */
  private static Tree cleanNameTree(Tree t) {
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
   * The DOTTED name of the declaration (the item-5 fact): the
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
    boolean malformed = !(t instanceof IdentifierTree
        || t instanceof MemberSelectTree)
        || spelling.isEmpty()
        || (t instanceof IdentifierTree id && id.getName().isEmpty());
    return new PermitsEntry(simple, spelling, spelling, start, end,
        malformed);
  }

  /**
   * The header window (the plan §4): declaration start through the end
   * of the header — the position of the class body's opening brace when
   * present, else the tree end. This is the {@code clauseEnd}
   * discipline, NOT the {@code SourcePositions} tree extent (the
   * the receipt's boundary case).
   */
  private static Span headerWindow(
      String maskedSource, CompilationUnitTree cut, Trees trees, TreePath path) {
    long start =
        trees.getSourcePositions().getStartPosition(cut, path.getLeaf());
    long end = trees.getSourcePositions().getEndPosition(cut, path.getLeaf());
    // The fresh-eyes M2 / review F1 receipts plus the earlier review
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
   * The errors inside one span, INCLUSIVE of the end position (the
   * item-5 boundary receipt): the header window ends AT the
   * body-opening brace, and a header that cannot terminate cleanly
   * (`class G extends Base< {`) has its recovery error reported
   * exactly THERE one
   * position. An error at the opening brace is always a
   * header-termination failure, never a body error (body errors sit
   * strictly after it).
   */
  private static int countInside(List<long[]> errors, Span span) {
    int count = 0;
    for (long[] e : errors) {
      if (e[0] >= span.start() && e[0] <= span.end()) {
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

  private static final class MemSource extends SimpleJavaFileObject {
    private final String source;

    MemSource(String source, String unitName) {
      super(URI.create("mem:///" + unitName + ".java"), Kind.SOURCE);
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
