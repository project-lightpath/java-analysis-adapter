package com.projectlightpath.analysis.java;

import com.sun.source.tree.AnnotatedTypeTree;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.Tree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.TreePath;
import com.sun.source.util.TreePathScanner;
import com.sun.source.util.Trees;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeKind;
import javax.lang.model.util.Elements;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;

/**
 * The S2b Phase-D javac SCOPE consult (PLAN-354 §5.3, R6): answers, at
 * a HOLDER POSITION inside one requesting compilation unit, what a
 * DOTTED superinterface spelling binds to (JLS 6.3/6.4.1) — the query
 * {@link MintArbitrationSameUnit#sameCompilationUnitNestedName} answers
 * textually as the DEGRADATION layer. FIX batch M8 (precedence
 * prose): the consult runs THIRD at its consult site
 * ({@code MintArbitrationInterfaces}) — the two earlier textual arms
 * (enclosing-member, same-CU top-level) are exact-by-receipt
 * same-CU-precedence arms javac agrees with, and this consult
 * supersedes ONLY the dotted walk; an empty consult answer falls
 * through to the walk, preserving flag-off and mirror-unavailable
 * deployments byte-identically (the DD-001 accepted consequence;
 * GREEN_04: wired at {@code MintArbitrationInterfaces}). FIX batch M9
 * (family G — composed-package D-2): the incoming spelling is
 * NORMALIZED — interior whitespace collapsed — before the clause-tree
 * lookup, so the LEGAL spaced spelling
 * ({@code implements Outer . Markers}) answers like the compact one
 * instead of silently degrading to the walk (the former
 * decline-direction residual; the cell d7 pin).
 *
 * <p>GREEN receipts (D1 probes, scratch, deleted; RED_05 commit
 * 7152b53e): the consult builds its OWN javac pass — parse-then-analyze
 * per the AGENTS gate ruling (the {@link JavacSourceSymbolIndex} build /
 * {@link AdvisoryJavacGroupCompiler} options shape) over the ONE
 * requesting unit, with the SCAN ROOTS on the sourcepath so sibling
 * sources and fixture stubs resolve — because the mirror closes over
 * its JavacTask and retains only immutable maps, its retained state
 * cannot answer a holder-position query. The ATTRIBUTED implements
 * clause answers the binding: {@code Trees.getElement} on the
 * (annotation-unwrapped) clause expression, rendered via
 * {@code Elements.getBinaryName}. Probed answers: the compact-unit
 * dotted shape yields {@code Compact$Outer$Markers} (the implicit
 * class owns its members natively — the P16 residual closes), the
 * k412/k422/k427/k428 battery shapes yield the walk's exact
 * renderings.
 *
 * <p>GATE ORDER (load-bearing): (1) the Phase-B compiled-state verdict
 * FIRST — {@link MintArbitration#mirrorCompiledStateOf} (the R4 usable
 * gate reused: flag-off, mirror-unavailable, buildFailed,
 * releaseClamped, and COMPILED_ERRORS all answer EMPTY, degrading to
 * the walk); only a COMPILED_CLEAN verdict lets the pass's answer be
 * trusted as the consult-site answer (M8: it supersedes only the
 * dotted walk — the two earlier textual arms at the site never see
 * it). (2) D1b: on an unresolvable spelling javac
 * attributes an ERROR ELEMENT carrying a FABRICATED binary name
 * ({@code demo.Container$Host$Outer$Markers} for the k429 shape) —
 * error-kind elements are treated as UNRESOLVED (empty), never
 * consumed; a consumed rendering would mint a false DEFINITE. (3) The
 * binding must be declared IN THE REQUESTING UNIT (the walk's
 * charter): a classpath or out-of-scan binding answers empty so the
 * walk-then-{@code resolveReferenceType} path — with its fail-closed
 * unknown-interface and duplicate-declaring-file policies — keeps
 * governing those spellings unchanged. (4) A non-dotted spelling or an
 * unmatched holder position answers empty (the walk's own arms for
 * those shapes are exact).
 *
 * <p>TYPE_USE annotations on the clause ({@code implements @Tag
 * Outer.Markers}) are UNWRAPPED STRUCTURALLY (the k420 spaced-
 * annotation receipt: the underlying tree's source span includes the
 * annotation, so span-text matching would miss — the match is on the
 * tree structure, never on source text). Cost (D3): ~8-50 ms warm per
 * unit; the pass is MEMOIZED per (scanner, file) — the consult sits
 * behind the wildcard-admit memo, but degradation consumers on the
 * same file never recompile.
 */
final class JavacScopeConsult {

  private JavacScopeConsult() {}

  /**
   * The per (scanner, file) analysis memo (D3): the javac pass runs at
   * most once per requesting file per scanner — the scanner-keyed
   * WeakHashMap precedent ({@code MintArbitrationImportGuards.FILE_
   * SCOPED_MEMO}); a FAILED analysis memoizes empty so degradation
   * consumers do not recompile a broken unit. The memo value is a pure
   * immutable function of the file's source (positions and binary
   * renderings); no scan state is mutated inside the memo lambda.
   */
  private static final Map<SourceMetadataScanner,
      Map<Path, Optional<UnitBindings>>> ANALYSIS_MEMO =
          java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

  /**
   * The mirror-backed nested-name binding at one holder position: the
   * RESOLVED rendering ({@code demo.Outer$Markers}-shaped identity,
   * {@code Elements.getBinaryName} form) the dotted spelling binds to
   * at the holder, or empty when the consult cannot answer — non-dotted
   * spelling, unmatched holder position, mirror verdict other than
   * COMPILED_CLEAN (flag-off, mirror-unavailable, buildFailed,
   * releaseClamped, COMPILED_ERRORS), pass failure, error-kind element
   * (D1b), or a binding declared outside the requesting unit. Empty
   * always degrades to the walk at the consult site.
   *
   * @param scanner the owning scan (context: release, classpath, roots)
   * @param holderFile the requesting compilation unit
   * @param holderPosition the holder declaration's start offset
   * @param spelling the stripped dotted superinterface spelling
   */
  static Optional<String> mirrorNestedNameBindingAt(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile holderFile,
      long holderPosition,
      String spelling) {
    if (spelling == null || spelling.indexOf('.') < 0 || holderPosition < 0) {
      return Optional.empty();
    }
    // FIX batch M9 (consolidated round, family G — composed-package D-2,
    // LOW): the spelling arrives in SOURCE form — interior whitespace
    // around the dots is legal Java (JLS 3.5 token separation,
    // `implements Outer . Markers`) — while javac's clause trees key
    // the CANONICAL dotted form. The pre-fix comparison silently
    // degraded every interior-whitespace spelling to empty (empty →
    // walk → fail-closed veto — the decline direction), leaving the
    // consult's coverage narrower than the walk's own grammar.
    // Whitespace is collapsed BEFORE the lookup (FIX_15, the OCR
    // pass's correction of the safety note): interior-segment
    // whitespace is not legal Java, and the guard against a collapsed
    // key coincidentally FABRICATING a match is the COMPILED_CLEAN
    // gate above — a file whose implements clause carries such a
    // malformed spelling does not compile, so the consult never
    // trusts the analysis pass over it (D1b); the collapse itself
    // merely normalizes the legal JLS 3.5 shapes.
    spelling = spelling.replaceAll("\\s+", "");
    // D1b, gate order: the compiled-state verdict gates whether the
    // pass's answer is TRUSTED — anything but COMPILED_CLEAN degrades
    // (the walk) before a javac element is ever consumed.
    if (MintArbitration.mirrorCompiledStateOf(scanner, holderFile)
        != JavacSourceSymbolIndex.CompiledState.COMPILED_CLEAN) {
      return Optional.empty();
    }
    UnitBindings bindings = analyzedBindings(scanner, holderFile);
    return bindings == null
        ? Optional.empty() : bindings.bindingAt(holderPosition, spelling);
  }

  /**
   * The holder declaration's start offset for the walk's {@code $}
   * RENDERING ({@code typeContaining} form), or -1 when no declaration
   * renders it — the position key the walk's caller derives (the
   * RED_05 {@code holderStart} test helper's production twin; duplicate
   * renderings are the duplicate-policy illegal-input class — the
   * FIRST declaration wins, same as the walk's {@code dottedByLevel}
   * first-write).
   */
  static long declarationStartOf(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile holderFile, String holder) {
    for (SourceMetadataScannerState.TypeInfo type
        : SourceMetadataScanner.typeDeclarations(holderFile)) {
      if (holder.equals(scanner.typeContaining(holderFile, type.start()))) {
        return type.start();
      }
    }
    return -1L;
  }

  /** The memoized per-file analysis: the pass runs once per (scanner, file). */
  private static UnitBindings analyzedBindings(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile holderFile) {
    Map<Path, Optional<UnitBindings>> byFile = ANALYSIS_MEMO.computeIfAbsent(
        scanner, ignored -> new java.util.concurrent.ConcurrentHashMap<>());
    return byFile.computeIfAbsent(
        holderFile.path().toAbsolutePath().normalize(),
        ignored -> analyzeUnit(scanner, holderFile)).orElse(null);
  }

  // The RuntimeException catch below is deliberate and mirrors the
  // JavacSourceSymbolIndex.build contract: any pass failure (input,
  // supplier, task, or scan) degrades this consult to empty — the walk
  // governs — with NO diagnostic (the scan-global blast radius stays
  // nil; degradation visibility rides the consult's empty answer). The
  // StackOverflowError arm is likewise deliberate (the JSSI.build
  // precedent): javac can exhaust its parser stack on deeply nested
  // units, and that failure degrades this consult to empty exactly
  // like a RuntimeException. Other Errors (OutOfMemoryError and kin)
  // escape by design.
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  private static Optional<UnitBindings> analyzeUnit(
      SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile holderFile) {
    JavaCompiler compiler = JavacSourceSymbolIndex.COMPILER.get().get();
    if (compiler == null) {
      return Optional.empty();
    }
    DiagnosticCollector<JavaFileObject> collector = new DiagnosticCollector<>();
    Path classesDir = null;
    try (StandardJavaFileManager manager =
        compiler.getStandardFileManager(collector, Locale.ROOT, StandardCharsets.UTF_8)) {
      classesDir = Files.createTempDirectory("flpath-scope-classes");
      JavacTask task = (JavacTask) compiler.getTask(
          null, manager, collector, taskOptions(scanner.context, classesDir), null,
          manager.getJavaFileObjects(holderFile.path()));
      Iterable<? extends CompilationUnitTree> parsed = task.parse();
      task.analyze();
      CompilationUnitTree unit = parsed.iterator().next();
      HolderScan scan = new HolderScan(Trees.instance(task), task.getElements());
      scan.scan(unit, null);
      return Optional.of(new UnitBindings(List.copyOf(scan.holders)));
    } catch (IOException | RuntimeException | StackOverflowError error) {
      return Optional.empty();
    } finally {
      if (classesDir != null) {
        // FIX batch M8 receipt: the ignored deleteRecursively result is
        // DELIBERATE (the JavacSourceSymbolIndex.build finally
        // precedent): an undeleted pass directory is a leaked scratch
        // dir (the OS temp cleaner's class), never a degradation of
        // the consult's answer and never a diagnostic.
        deleteRecursively(classesDir);
      }
    }
  }

  /**
   * The pass's task options — the {@link JavacSourceSymbolIndex}
   * options shape, except the SCAN ROOTS ride the sourcepath (D1: the
   * requesting unit resolves sibling sources and fixture stubs) and the
   * release is the estate's own (the compiled-state gate already
   * declined clamped mirrors, so the pass never compiles above the
   * runtime feature). The roots are non-empty by construction: a
   * mirror that reached COMPILED_CLEAN discovered the requesting file
   * under an included root.
   */
  private static List<String> taskOptions(
      AnalysisContext context, Path classesDir) {
    List<Path> classpath = new ArrayList<>(context.dependencyClasspath());
    classpath.add(context.applicationClasses());
    String sourcepath = context.includedSourceRoots().stream()
        .map(root -> root.path().toString())
        .collect(Collectors.joining(File.pathSeparator));
    return List.of(
        "-proc:none",
        "-encoding", "UTF-8",
        "--release", Integer.toString(context.javaRelease()),
        "-classpath", String.join(File.pathSeparator,
            classpath.stream().map(Path::toString).toList()),
        "-sourcepath", sourcepath,
        "-d", classesDir.toString());
  }

  /** Deletes the pass's temp output directory; a failure never degrades the answer. */
  private static boolean deleteRecursively(Path directory) {
    try (Stream<Path> paths = Files.walk(directory)) {
      for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
        Files.deleteIfExists(path);
      }
      return true;
    } catch (IOException error) {
      return false;
    }
  }

  /**
   * One analyzed unit's holder table: every class-like declaration's
   * javac source span with its implements-clause bindings (dotted
   * spelling → binary rendering), restricted to bindings declared IN
   * the requesting unit.
   */
  private record UnitBindings(List<HolderBindings> holders) {

    /**
     * The binding for one spelling at one position: the INNERMOST
     * span-containing holder's clause bindings (JLS 6.3/6.4.1 — the
     * holder's own implements clause; enclosing declarations may also
     * contain the position but their clauses are consulted through
     * their own positions, the owner-chain walk's shape). A position
     * outside every holder, or a spelling the innermost holder's
     * clause does not name, answers empty (degradation).
     */
    Optional<String> bindingAt(long position, String spelling) {
      HolderBindings innermost = null;
      for (HolderBindings holder : holders) {
        if (holder.start() <= position && position < holder.end()
            && (innermost == null || holder.start() > innermost.start())) {
          innermost = holder;
        }
      }
      return innermost == null
          ? Optional.empty()
          : Optional.ofNullable(innermost.bindings().get(spelling));
    }
  }

  /** One holder declaration's span and same-unit clause bindings. */
  private record HolderBindings(long start, long end, Map<String, String> bindings) {}

  /**
   * The unit traversal (the span-containment mechanism of the D1
   * receipt — {@code Trees.getPath(CompilationUnitTree, long)} does
   * not exist, probed): records every class-like tree's source span
   * and the binary renderings its implements-clause expressions bind
   * to. The interface {@code extends} clause arrives through the same
   * {@link ClassTree#getImplementsClause()} accessor (the walk's
   * interface-holder fallback, by construction); a CLASS holder's
   * {@code extends} clause (its superclass, the round-11 receipt) is
   * never consulted.
   */
  private static final class HolderScan extends TreePathScanner<Void, Void> {
    private final Trees trees;
    private final Elements elements;
    private final List<HolderBindings> holders = new ArrayList<>();

    HolderScan(Trees trees, Elements elements) {
      this.trees = trees;
      this.elements = elements;
    }

    @Override
    public Void visitClass(ClassTree node, Void unused) {
      CompilationUnitTree unit = getCurrentPath().getCompilationUnit();
      long start = trees.getSourcePositions().getStartPosition(unit, node);
      long end = trees.getSourcePositions().getEndPosition(unit, node);
      Map<String, String> bindings = new HashMap<>();
      for (Tree clause : node.getImplementsClause()) {
        recordClauseBinding(clause, bindings);
      }
      holders.add(new HolderBindings(start, end, Map.copyOf(bindings)));
      return super.visitClass(node, unused);
    }

    /**
     * One clause expression's binding: TYPE_USE annotations are
     * unwrapped STRUCTURALLY (the k420 spaced-annotation receipt —
     * never a source-text match), the expression's dotted form is
     * compared against the walk's spelling exactly, and only a
     * non-error element declared in THIS unit is recorded (D1b: an
     * error-kind element carries a FABRICATED binary name and is
     * treated as unresolved; an out-of-unit element — classpath or
     * sourcepath sibling — stays on the walk's resolution policies).
     */
    private void recordClauseBinding(Tree clause, Map<String, String> bindings) {
      Tree expression = clause;
      while (expression instanceof AnnotatedTypeTree annotated) {
        expression = annotated.getUnderlyingType();
      }
      String dotted = dottedNameOf(expression);
      if (dotted == null || bindings.containsKey(dotted)) {
        return;
      }
      Element element = trees.getElement(clausePath(clause, expression));
      if (element == null || element.asType().getKind() == TypeKind.ERROR
          || !(element instanceof TypeElement)) {
        return;
      }
      TreePath elementPath = trees.getPath(element);
      if (elementPath == null
          || elementPath.getCompilationUnit() != getCurrentPath().getCompilationUnit()) {
        return;
      }
      bindings.put(dotted,
          elements.getBinaryName((TypeElement) element).toString());
    }

    /**
     * The expression's TreePath through the clause node (an accurate
     * ancestor chain for the annotated-unwrapped case; the unwrapped
     * expression is the AnnotatedTypeTree's child, never the clause
     * node itself).
     */
    private TreePath clausePath(Tree clause, Tree expression) {
      if (expression == clause) {
        return new TreePath(getCurrentPath(), clause);
      }
      return new TreePath(new TreePath(getCurrentPath(), clause), expression);
    }

    /**
     * The expression's dotted structural form (an identifier or a
     * member-select chain), or null for any other shape (generics,
     * arrays — degradation to the walk). FIX_07 (PLAN-354 pre-push
     * area-chartered fixture pass): TYPE_USE annotations may wrap ANY
     * subtree of the qualified name — javac models
     * {@code implements @Tag Outer.Markers} as MEMBER_SELECT whose
     * QUALIFIER is the AnnotatedTypeTree ({@code (@Tag Outer).Markers}),
     * not as a top-level AnnotatedTypeTree clause — so the unwrap is
     * QUALIFIER-RECURSIVE here (the clause-level loop in
     * {@link #recordClauseBinding} covers the whole-clause-annotated
     * shape and stays; this one covers the qualifier-annotated shape
     * the d6 RED receipt showed answering a wrong UNPROVABLE). The
     * annotation itself is dropped — only the underlying type's
     * dotted form is the walk's spelling.
     */
    private static String dottedNameOf(Tree tree) {
      while (tree instanceof AnnotatedTypeTree annotated) {
        tree = annotated.getUnderlyingType();
      }
      if (tree instanceof IdentifierTree identifier) {
        return identifier.getName().toString();
      }
      if (tree instanceof MemberSelectTree select) {
        String qualifier = dottedNameOf(select.getExpression());
        return qualifier == null
            ? null : qualifier + "." + select.getIdentifier().toString();
      }
      return null;
    }
  }
}
