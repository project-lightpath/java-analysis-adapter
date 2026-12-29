package com.projectlightpath.analysis.java;

import com.sun.source.tree.AnnotatedTypeTree;
import com.sun.source.tree.AnnotationTree;
import com.sun.source.tree.ArrayTypeTree;
import com.sun.source.tree.AssignmentTree;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.ErroneousTree;
import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.ImportTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.ModifiersTree;
import com.sun.source.tree.NewArrayTree;
import com.sun.source.tree.ParameterizedTypeTree;
import com.sun.source.tree.PrimitiveTypeTree;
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
 * <p>ERROR ATTRIBUTION (the plan's error-attribution rule): a type's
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
   * see it by name. {@code wildcardPresent}  is set
   * when the entry's OWN (first-level) type arguments contained a
   * wildcard ({@code I<?>} reduces to {@code I}; a DIRECT argument
   * wildcard is javac-rejected in every supertype clause position
   * while NESTED wildcards like {@code I<L<?>>} are legal Java
   * and must not flag): the entry is present-but-never-admitted,
   * the same observable as {@code extractable == false} at the
   * entry-based consumers.
   */
  record SupertypeEntry(
      boolean simple, String spelling, String dottedForm, long start,
      long end, boolean extractable, boolean wildcardPresent,
      boolean arrayPresent, boolean primitivePresent,
      List<String> annotations) {}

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
      List<TypeFacts> types, List<ImportFact> imports, boolean parseFailed,
      List<AnnotationTargetFact> annotationTargets) {
    /** The three-arg shape (the test seams). */
    UnitFacts(List<TypeFacts> types, List<ImportFact> imports,
        boolean parseFailed) {
      this(types, imports, parseFailed, List.of());
    }

    /** The two-arg shape (the test seams). */
    UnitFacts(List<TypeFacts> types, boolean parseFailed) {
      this(types, List.of(), parseFailed);
    }
  }

  /**
   * One {@code @interface} declaration's {@code @Target} provability:
   * the spellings the entry-annotation proof consults.
   * {@code openSimpleTarget} marks a BARE {@code Target}
   * meta-annotation no single-type Target import DECIDES — the
   * scan-wide consult (the same-package any-kind Target set, the
   * on-demand supply check) decides it. {@code
   * importedTargetFqns} carries the unit's single-type Target
   * imports (IDENTICAL re-imports collapse, JLS 7.5.1) — the
   * binding decider for the non-open shapes.
   */
  record AnnotationTargetFact(
      String simpleName, String dottedName, String relativeDotted,
      boolean typeUseTargeted, boolean openSimpleTarget,
      boolean simpleTargetSpelling, List<String> importedTargetFqns) {}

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
    List<AnnotationTargetFact> annotationTargets = new ArrayList<>();
    boolean anyTree = false;
    for (CompilationUnitTree cut : parsed) {
      anyTree = true;
      collect(cut, trees, source, collector, types);
      List<ImportFact> unitImports = new ArrayList<>();
      for (ImportTree imp : cut.getImports()) {
        ImportFact fact =
            importFact(imp, trees, cut, collector, source);
        unitImports.add(fact);
        imports.add(fact);
      }
      annotationTargets.addAll(
          annotationTargetsOf(cut, unitImports));
    }
    return new UnitFacts(List.copyOf(types), List.copyOf(imports),
        !anyTree, List.copyOf(annotationTargets));
  }

  /**
   * The {@code @Target} provability facts of one unit's
   * {@code @interface} declarations.
   */
  private static List<AnnotationTargetFact> annotationTargetsOf(
      CompilationUnitTree cut, List<ImportFact> unitImports) {
    List<AnnotationTargetFact> targets = new ArrayList<>();
    String pkg = cut.getPackageName() == null ? ""
        : cut.getPackageName().toString();
    String prefix = pkg.isBlank() ? "" : pkg + ".";
    boolean unitDeclaresTarget = false;
    for (Tree member : cut.getTypeDecls()) {
      unitDeclaresTarget |= declaresAnnotationTarget(member);
    }
    // The unit's single-type Target imports DECIDE the bare binding
    // (JLS 6.4.1) — read from the unit's ImportFacts so a SENTINEL
    // or ONE-SEGMENT import establishes nothing (fail-closed), never
    // from getImports() raw; IDENTICAL re-imports collapse (JLS
    // 7.5.1), DISTINCT imports stay competing (javac-rejected).
    java.util.Set<String> targetImports = new java.util.LinkedHashSet<>();
    for (ImportFact fact : unitImports) {
      if (!fact.staticImport() && !fact.onDemand()
          && !fact.errorSentinel()
          && fact.qualifiedName().endsWith(".Target")) {
        targetImports.add(fact.qualifiedName());
      }
    }
    List<String> importedTargetFqns = List.copyOf(targetImports);
    boolean unitImportsElementTypeTypeUse =
        unitImportsElementTypeTypeUse(unitImports);
    for (Tree member : cut.getTypeDecls()) {
      collectAnnotationTargets(member, cut, prefix, pkg,
          unitDeclaresTarget, unitImportsElementTypeTypeUse,
          importedTargetFqns, targets);
    }
    return targets;
  }

  /**
   * The bare TYPE_USE binding evidence (JLS 6.4.1/7.5.4): the unit
   * must single-static-import EXACTLY the enum constant — read from
   * the unit's ImportFacts so a FIELD-alias import of the same
   * simple name establishes nothing (javac rejects its use as an
   * annotation value) and NO import (a wildcard static import, an
   * inherited static field, a same-package supply) stays unproven,
   * fail-closed. IDENTICAL re-imports collapse (JLS 7.5.4), DISTINCT
   * same-named imports stay competing (javac-rejected).
   */
  private static boolean unitImportsElementTypeTypeUse(
      List<ImportFact> unitImports) {
    java.util.Set<String> typeUseImports = new java.util.LinkedHashSet<>();
    for (ImportFact fact : unitImports) {
      if (fact.staticImport() && !fact.onDemand()
          && !fact.errorSentinel()
          && fact.qualifiedName().endsWith(".TYPE_USE")) {
        typeUseImports.add(fact.qualifiedName());
      }
    }
    return typeUseImports.size() == 1
        && typeUseImports.contains(
            "java.lang.annotation.ElementType.TYPE_USE");
  }

  /**
   * True when the unit declares its own {@code @interface Target}
   * (any nesting depth — conservative: the simple-Target binding
   * turns unproven for the whole unit).
   */
  private static boolean declaresAnnotationTarget(Tree tree) {
    if (!(tree instanceof ClassTree declaration)) {
      return false;
    }
    if (declaration.getKind() == Tree.Kind.ANNOTATION_TYPE
        && declaration.getSimpleName().contentEquals("Target")) {
      return true;
    }
    for (Tree member : declaration.getMembers()) {
      if (declaresAnnotationTarget(member)) {
        return true;
      }
    }
    return false;
  }

  /**
   * The per-declaration walk: {@code dottedPrefix} is "" or ends in
   * "." — the package + enclosing chain WITHOUT re-prefixing (the
   * member recursion passes the parent's full dotted name + ".", so a
   * nested {@code @interface} renders pkg.Outer.Inner exactly once).
   * The package-RELATIVE form strips the declaring file's package —
   * the qualified-annotation lookup's second key (an in-package use
   * site spells a nested annotation {@code @Outer.NestMark}).
   */
  private static void collectAnnotationTargets(
      Tree tree, CompilationUnitTree cut,
      String dottedPrefix, String pkg, boolean unitDeclaresTarget,
      boolean unitImportsElementTypeTypeUse,
      List<String> importedTargetFqns,
      List<AnnotationTargetFact> targets) {
    if (!(tree instanceof ClassTree declaration)) {
      return;
    }
    String simple = declaration.getSimpleName().toString();
    String dotted = dottedPrefix + simple;
    if (declaration.getKind() == Tree.Kind.ANNOTATION_TYPE) {
      String relative = dotted;
      if (!pkg.isBlank() && dotted.startsWith(pkg + ".")) {
        relative = dotted.substring(pkg.length() + 1);
      }
      boolean[] openSimpleTarget = { false };
      boolean[] simpleSpelling = { false };
      boolean typeUse = targetsTypeUse(declaration,
          unitDeclaresTarget, unitImportsElementTypeTypeUse,
          importedTargetFqns,
          openSimpleTarget, simpleSpelling);
      targets.add(new AnnotationTargetFact(simple, dotted, relative,
          typeUse, openSimpleTarget[0], simpleSpelling[0],
          importedTargetFqns));
    }
    for (Tree member : declaration.getMembers()) {
      collectAnnotationTargets(member, cut, dotted + ".", pkg,
          unitDeclaresTarget, unitImportsElementTypeTypeUse,
          importedTargetFqns, targets);
    }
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
    //: the flag is computed BEFORE the cleanNameTree descent —
    // the ParameterizedTypeTree branch below DISCARDS the type
    // arguments the wildcard scan reads.
    boolean wildcardPresent = containsWildcard(t);
    //: an ARRAY entry is javac-rejected in every
    // supertype position at ATTRIBUTION time (parse-clean) — the
    // entry is never-admitted by its shape alone; a PRIMITIVE is
    // the same rejection class ("unexpected type") and carries its
    // own marker (never the classpath class — a primitive can never
    // resolve binary); the recovery shapes (ErroneousTree, empty)
    // remain the classpath class.
    boolean arrayPresent = topLevelArray(t);
    boolean primitivePresent =
        cleanNameTree(t) instanceof PrimitiveTypeTree;
    List<String> annotations = annotationSpellings(t);
    Tree name = cleanNameTree(t);
    if (name instanceof IdentifierTree id && !id.getName().isEmpty()) {
      String spelling = id.getName().toString();
      return new SupertypeEntry(true, spelling, spelling,
          spans.start(t), spans.end(t), true, wildcardPresent,
          arrayPresent, primitivePresent, annotations);
    }
    if (name instanceof MemberSelectTree memberSelect) {
      String qualifier = dottedQualifier(memberSelect.getExpression());
      if (qualifier != null) {
        String spelling = qualifier + "." + memberSelect.getIdentifier();
        return new SupertypeEntry(false, spelling, spelling,
            spans.start(t), spans.end(t), true, wildcardPresent,
            arrayPresent, primitivePresent, annotations);
      }
    }
    return new SupertypeEntry(false, "", "",
        spans.start(t), spans.end(t), false, wildcardPresent,
        arrayPresent, primitivePresent, annotations);
  }

  /**
   * The annotation spellings of every {@code AnnotatedTypeTree} node
   * in the entry (top-level and qualifier-embedded) — the provability
   * consult consumes them; unprovable annotations retain fail-closed.
   */
  private static List<String> annotationSpellings(Tree t) {
    List<String> spellings = new ArrayList<>();
    collectAnnotationSpellings(t, spellings);
    return spellings;
  }

  private static void collectAnnotationSpellings(Tree t,
      List<String> spellings) {
    if (t instanceof AnnotatedTypeTree annotated) {
      for (AnnotationTree annotation : annotated.getAnnotations()) {
        // An unextractable annotation-type tree carries the EMPTY
        // spelling — added, never skipped: the consult's lookup
        // misses and the entry retains (fail-closed).
        spellings.add(
            annotationTypeSpelling(annotation.getAnnotationType()));
      }
      collectAnnotationSpellings(annotated.getUnderlyingType(), spellings);
    } else if (t instanceof MemberSelectTree memberSelect) {
      collectAnnotationSpellings(memberSelect.getExpression(), spellings);
    } else if (t instanceof ParameterizedTypeTree parameterized) {
      collectAnnotationSpellings(parameterized.getType(), spellings);
      for (Tree argument : parameterized.getTypeArguments()) {
        collectAnnotationSpellings(argument, spellings);
      }
    } else if (t instanceof ArrayTypeTree array) {
      // `@A String[]` parses with the annotation on the ELEMENT
      // inside the array node (the probe receipt) — the component
      // is walked or the spelling is never collected.
      collectAnnotationSpellings(array.getType(), spellings);
    } else if (t instanceof WildcardTree wildcard
        && wildcard.getBound() != null) {
      collectAnnotationSpellings(wildcard.getBound(), spellings);
    }
  }

  /**
   * True when the {@code @interface} declaration's {@code @Target}
   * includes TYPE_USE (the member, assignment, array-member,
   * qualified-chain, and static-import-evidenced identifier shapes
   * all read; every other shape is UNPROVEN — the consult retains).
   * The BARE {@code TYPE_USE} identifier is proven only when the
   * unit's single-static-import facts establish the
   * {@code java.lang.annotation.ElementType.TYPE_USE} binding: a
   * same-named FIELD-alias import is javac-rejected as an
   * annotation value, and a WILDCARD static import of ElementType
   * (a legal supplier of the constant) is REGISTERED RESIDUAL —
   * unproven, fail-closed. The BARE {@code Target} spelling is
   * proven only when the binding is DECIDED at the unit level: a
   * same-CU annotation type outranks every import (JLS 6.4.1) and
   * the fact reads typeUseTargeted=false (the C2 pre-pass), while a
   * single-type Target import decides the binding (the fact carries
   * the imported FQNs; the index consult resolves them). With NO
   * Target import the binding is OPEN ({@code openSimpleTarget}) —
   * a same-package top-level Target of ANY kind in ANOTHER
   * compilation unit outranks every on-demand claimant (JLS 6.5,
   * kind-agnostic), and the scan-wide consult at the index build
   * decides. QUALIFIED spellings are never open — a same-package
   * Target cannot shadow them.
   */
  private static boolean targetsTypeUse(ClassTree declaration,
      boolean unitDeclaresTarget,
      boolean unitImportsElementTypeTypeUse,
      List<String> importedTargetFqns,
      boolean[] openSimpleTarget, boolean[] simpleSpelling) {
    for (AnnotationTree annotation
        : declaration.getModifiers().getAnnotations()) {
      String type = annotationTypeSpelling(annotation.getAnnotationType());
      if (!type.equals("Target")
          && !type.equals("java.lang.annotation.Target")) {
        continue;
      }
      if (type.equals("Target") && unitDeclaresTarget) {
        continue;
      }
      if (type.equals("Target") && importedTargetFqns.isEmpty()) {
        openSimpleTarget[0] = true;
      }
      for (Tree argument : annotation.getArguments()) {
        if (readsTypeUse(argument, unitImportsElementTypeTypeUse)) {
          simpleSpelling[0] = type.equals("Target");
          return true;
        }
      }
    }
    return false;
  }

  /**
   * The TYPE_USE read over one @Target argument tree shape. The
   * BARE identifier is proven only by the unit-level
   * {@code unitImportsElementTypeTypeUse} evidence — the DIRECT
   * single-static import of the enum constant, never a same-named
   * field alias (javac: "an enum annotation value must be an enum
   * constant").
   */
  private static boolean readsTypeUse(Tree argument,
      boolean unitImportsElementTypeTypeUse) {
    if (argument instanceof AssignmentTree assignment) {
      return readsTypeUse(assignment.getExpression(),
          unitImportsElementTypeTypeUse);
    }
    if (argument instanceof NewArrayTree array) {
      // A DIMENSION-ONLY array creation (new ElementType[0]) carries a
      // NULL initializer list — unproven, never a unit-killing NPE.
      if (array.getInitializers() == null) {
        return false;
      }
      for (Tree initializer : array.getInitializers()) {
        if (readsTypeUse(initializer, unitImportsElementTypeTypeUse)) {
          return true;
        }
      }
      return false;
    }
    if (argument instanceof IdentifierTree identifier) {
      return unitImportsElementTypeTypeUse
          && identifier.getName().contentEquals("TYPE_USE");
    }
    if (argument instanceof MemberSelectTree memberSelect
        && memberSelect.getIdentifier().contentEquals("TYPE_USE")) {
      // The qualifier must be an ElementType (the constant-alias
      // shape is javac-rejected: "an enum annotation value must be
      // an enum constant"); the QUALIFIED spelling carries its own
      // qualifier discipline below and never needs the unit's
      // static-import evidence.
      return qualifierIsElementType(memberSelect.getExpression());
    }
    return false;
  }

  /**
   * True when the qualifier is THE ElementType enum: the
   * fully-qualified chain must end in
   * {@code java.lang.annotation.ElementType}; a BARE
   * {@code ElementType} identifier is the single-type-import form
   * (accepted — no weaker than the qualified chain; REGISTERED
   * RESIDUAL: a default-package user type named ElementType
   * collides and reads proven). A user-qualified
   * {@code p.ElementType} chain does NOT match (the constant-alias
   * class is javac-rejected — the p19 receipt).
   */
  private static boolean qualifierIsElementType(Tree qualifier) {
    if (qualifier instanceof IdentifierTree identifier) {
      return identifier.getName().contentEquals("ElementType");
    }
    if (!(qualifier instanceof MemberSelectTree)) {
      return false;
    }
    String dotted = dottedQualifier(qualifier);
    // dottedQualifier returns NULL for any non-clean expression chain
    // (an ErroneousTree recovery shape) — unproven, never an NPE.
    return dotted != null
        && dotted.equals("java.lang.annotation.ElementType");
  }

  private static String annotationTypeSpelling(Tree t) {
    if (t instanceof IdentifierTree identifier) {
      return identifier.getName().toString();
    }
    if (t instanceof MemberSelectTree memberSelect) {
      String qualifier = dottedQualifier(memberSelect.getExpression());
      return qualifier == null ? ""
          : qualifier + "." + memberSelect.getIdentifier();
    }
    return "";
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
   * True when the type expression carries a DIRECT type-argument
   * WILDCARD : javac rejects a first-level argument wildcard in
   * every supertype clause position — a class's implements, an
   * interface's or class's extends, and a permits entry (a parse
   * error). {@code G&lt;?[]&gt;} is likewise a parse error (the
   * header-error gates retain it). NESTED wildcards are legal Java
   * ({@code G&lt;L&lt;?&gt;&gt;}, {@code G&lt;G&lt;?&gt;[]&gt;}) and must not
   * flag. A wildcard under an ARRAY entry ({@code G&lt;?&gt;[]}) is
   * covered by the entry's {@code arrayPresent} shape — arrays are
   * never-admitted regardless of their element. Annotation wrappers
   * unwrap; the entry's OWN argument list is the only level
   * scanned.
   */
  private static boolean containsWildcard(Tree t) {
    Tree unwrapped = t;
    while (unwrapped instanceof AnnotatedTypeTree annotated) {
      unwrapped = annotated.getUnderlyingType();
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
    return false;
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
   * exactly THERE — at one position. An error at
    * the opening brace is always a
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
