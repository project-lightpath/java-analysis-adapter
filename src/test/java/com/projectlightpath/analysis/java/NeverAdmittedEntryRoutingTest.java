package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.TreePath;
import com.sun.source.util.TreePathScanner;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Test;

/**
 * The routing invariant, mechanically enforced: any method in
 * {@code src/main/java} OUTSIDE {@code PermitsAstIndex} that reads a
 * supertype entry list RAW ({@code implementsEntries()} /
 * {@code extendsEntries()}) must, in the SAME method body, route through
 * {@code PermitsAstIndex.anyNeverAdmitted} or
 * {@code PermitsAstIndex.admissibleEntries} — or appear on the explicit
 * PRESENCE allowlist below. Detection is centralized in the accessors;
 * each consumer keeps its own fail-closed DECISION local; this cell is
 * what makes an ungated consumer unable to land silently (the
 * enumeration-by-memory root cause this cell closes).
 *
 * <p>Allowlist — the PRESENCE-class reader (the raw list is the point
 * there: {@code class C implements int} parses CLEAN, is
 * attribution-rejected, and its entry carries NO wildcard and NO array
 * flag, so it is present-but-invisible to every admissibility filter —
 * an excluding accessor would stop the present-empty gates from firing,
 * the fail-open direction; probe receipt, pinned 17.0.21.1+2):
 * {@code deeperHierarchyAbstains} (Universe).
 *
 * <p>Granularity limit (by design): co-occurrence is METHOD-granular
 * and NAME-granular — a raw read DIRECTLY inside a LAMBDA body in a
 * rerouted body
 * passes on the strength of the accessor call in the enclosing method
 * (a lambda body is no MethodTree, and a DIRECT read meets no
 * ClassTree on the walk — a local class declared inside the lambda
 * stops at its own boundary like any other); an ANONYMOUS-CLASS method
 * is its
 * own MethodTree, so a raw read there is keyed to it and reported —
 * fail-closed, never silently passed on the enclosing accessor. An
 * accessor invoked on ONE entry list does not vouch for a DIFFERENT
 * list read raw in the same body (each reading site must wrap the
 * list it reads — verified at every current site; the wrong-lane
 * shape is the residual this paragraph names). Detection is
 * invocation-NAME-based (see RAW_ENTRY_READS): the RAW side fails the
 * build loudly on a same-named unrelated method (fail-closed); the
 * ACCESSOR side counts only invocations whose receiver TEXTUALLY
 * renders PermitsAstIndex (a parse-lane identifier check — a
 * same-named unrelated variable, field, or parameter would vouch; no
 * such identifier exists in the scanned tree, the registered
 * residual); a namesake accessor on any other receiver, or a bare-name/
 * static-import spelling, never satisfies the rule (the raw read then
 * flags — fail-closed). A deconstruction of the record itself — an
 * {@code instanceof TypeFacts(...)} record
 * pattern or a switch record pattern binding the components — reads
 * the lists with no invocation the scanner sees (no such shape exists
 * in the scanned tree; the registered residual for the consumer
 * slices that build under this invariant). A raw read in any FIELD or
 * INSTANCE INITIALIZER is a VIOLATION, never out-of-scope — the
 * method lookup stops at the class boundary, so a nested (local or
 * anonymous) class's initializer never inherits the outer method's
 * accessor approval (no such initializer read exists in the scanned
 * tree — the stop guards the shape), while a nested class METHOD is
 * keyed to itself (its own MethodTree precedes the boundary on the
 * innermost-first walk); a
 * {@code TypeFacts::implementsEntries} method reference is a raw read.
 * An allowlist row whose (file, method) resolves to more than one
 * method, or matches no raw-reading method, fails the cell — a stale or
 * overload-riding row must break loudly, not silently exempt.
 *
 * <p>Scope pins ({@code src/main/java} ONLY): tests legitimately invoke
 * the accessors raw on parsed facts ({@code PermitsAstIndexTest}), and
 * parsed {@code TypeFacts} bypass the accessors by construction — both
 * are out of scope. {@code PermitsAstIndex} itself is excluded: it is
 * the accessors' home and builds the entry lists as record components,
 * never as invocations.
 */
class NeverAdmittedEntryRoutingTest {
  /** The raw entry-list record accessors the invariant guards. */
  private static final Set<String> RAW_ENTRY_READS =
      Set.of("implementsEntries", "extendsEntries");

  /** The routing accessors whose same-method invocation satisfies the rule. */
  private static final Set<String> ROUTING_ACCESSORS =
      Set.of("anyNeverAdmitted", "admissibleEntries");

  /** The PRESENCE allowlist, keyed {@code file#method}. */
  private static final Set<String> RAW_PRESENCE_ALLOWLIST = Set.of(
      "WildcardBindingUniverse.java#deeperHierarchyAbstains");

  /** The accessor home — excluded from the scan, but must still exist. */
  private static final String INDEX_FILE = "PermitsAstIndex.java";

  /** The consumer file the scan must reach (scan-visibility guard). */
  private static final Set<String> REQUIRED_CONSUMER_FILES = Set.of(
      "WildcardBindingUniverse.java");

  @Test
  void everyEntryListReadOutsideTheIndexRoutesThroughTheAccessors()
      throws IOException {
    requireRepoRoot();
    List<String> violations = new ArrayList<>();
    scanSources(Path.of("src", "main", "java"), violations);
    assertTrue(violations.isEmpty(),
        "ungated raw entry-list consumer(s) — every read of"
            + " implementsEntries()/extendsEntries() outside"
            + " PermitsAstIndex must route through anyNeverAdmitted or"
            + " admissibleEntries in the same method body, or be an"
            + " allowlisted PRESENCE reader: " + violations);
  }

  /**
   * Fails fast with an explanation when the working directory is not the
   * repo root, the ResolverFlagRemovalTest discipline — a CWD change must
   * fail visibly, not scan nothing and pass.
   */
  private static void requireRepoRoot() {
    assertTrue(Files.isRegularFile(Path.of("pom.xml"))
            && Files.isDirectory(Path.of("src")),
        "NeverAdmittedEntryRoutingTest must run from the adapter repo"
            + " root (user.dir=" + System.getProperty("user.dir")
            + "); surefire's default working directory is the module"
            + " base directory");
  }

  private static void scanSources(Path root, List<String> violations)
      throws IOException {
    List<Path> files = new ArrayList<>();
    int indexFileCount = 0;
    try (Stream<Path> paths = Files.walk(root)) {
      for (Path path
          : paths.filter(Files::isRegularFile).sorted().toList()) {
        if (path.getFileName().toString().equals(INDEX_FILE)) {
          indexFileCount++;
          continue;
        }
        if (path.toString().endsWith(".java")) {
          files.add(path);
        }
      }
    }
    // Scan visibility (the incomplete-scan rule): the walk must have
    // reached the accessor home (so the exclusion is pointed at a real
    // file, not a silent typo) and the consumer file. Uniqueness
    // (fail-closed): the name-keyed exclusion, guards, and allowlist
    // must each point at EXACTLY ONE file — a namesake in another
    // package would ride the row silently.
    assertTrue(indexFileCount == 1,
        "the walk found " + indexFileCount + " files named "
            + INDEX_FILE + " — the exclusion must point at exactly"
            + " one; a namesake cannot ride it silently");
    for (String required : REQUIRED_CONSUMER_FILES) {
      long count = files.stream().filter(
          path -> path.getFileName().toString().equals(required))
          .count();
      assertTrue(count == 1,
          "the scan found " + count + " files named " + required
              + " — the visibility guard must point at exactly one;"
              + " re-point the cell");
    }
    for (String allowlisted : RAW_PRESENCE_ALLOWLIST) {
      int separator = allowlisted.indexOf('#');
      assertTrue(separator >= 0,
          "malformed allowlist row (no file#method separator): "
              + allowlisted);
      String filename = allowlisted.substring(0, separator);
      long count = files.stream().filter(
          path -> path.getFileName().toString().equals(filename))
          .count();
      assertTrue(count == 1,
          "the scan found " + count + " files named " + filename
              + " — the allowlist row " + allowlisted
              + " must exempt exactly one; a namesake in another"
              + " package would ride it silently");
    }
    parseAndScan(files, violations);
  }

  private static void parseAndScan(List<Path> files,
      List<String> violations) throws IOException {
    JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
    assertTrue(compiler != null,
        "a JDK compiler is required for the parse-lane routing cell");
    DiagnosticCollector<JavaFileObject> collector =
        new DiagnosticCollector<>();
    try (StandardJavaFileManager manager = compiler.getStandardFileManager(
        collector, Locale.ROOT, StandardCharsets.UTF_8)) {
      Iterable<? extends JavaFileObject> units =
          manager.getJavaFileObjectsFromPaths(files);
      // Parse-ONLY — never task.analyze() (the AGENTS parser-selection
      // discipline): attribution over an empty classpath would flood
      // error diagnostics and force a weakened guard.
      JavacTask task = (JavacTask) compiler.getTask(
          null, manager, collector, List.of("-proc:none"), null, units);
      Iterable<? extends CompilationUnitTree> parsed = task.parse();
      // A parse failure would silently shrink the scanned method set —
      // the scan's own visibility guard, fail-closed. The diagnostic
      // carries its OWN vocabulary (never the ungated-consumer
      // message): the reported failure is the parse, not the routing.
      List<String> parseErrors = new ArrayList<>();
      for (Diagnostic<? extends JavaFileObject> diagnostic
          : collector.getDiagnostics()) {
        if (diagnostic.getKind() == Diagnostic.Kind.ERROR) {
          parseErrors.add("parse error in the scanned sources: "
              + diagnostic);
        }
      }
      assertTrue(parseErrors.isEmpty(),
          "the scanned sources failed to parse (the routing scan never"
              + " ran — this is a scan-infrastructure failure, not an"
              + " ungated-consumer finding): " + parseErrors);
      RoutingScan scan = new RoutingScan(
          com.sun.source.util.Trees.instance(task));
      for (CompilationUnitTree unit : parsed) {
        scan.scan(unit, null);
      }
      scan.report(violations);
    }
  }

  /** One scanned method's raw/accessor reads. */
  private static final class MethodReads {
    private final String file;
    private final String method;
    private final CompilationUnitTree unit;
    private long rawPosition = -1;
    private boolean rawRead;
    private boolean accessorRead;

    MethodReads(String file, String method,
        CompilationUnitTree unit) {
      this.file = file;
      this.method = method;
      this.unit = unit;
    }

    /** The location reported for a violation: the FIRST RAW read. */
    void recordRaw(long position) {
      if (rawPosition < 0) {
        rawPosition = position;
      }
      rawRead = true;
    }

    private String location() {
      return file + ":"
          + unit.getLineMap().getLineNumber(rawPosition) + " " + method;
    }
  }

  /**
   * The parse-tree scan: per METHOD (TreePath-enclosed), the raw and
   * accessor invocations. Keyed by MethodTree node identity, so two
   * overloads never merge; the (file#method) count feed carries the
   * allowlist's overload guard.
   */
  private static final class RoutingScan
      extends TreePathScanner<Void, Void> {
    private final com.sun.source.util.Trees trees;
    private final Map<MethodTree, MethodReads> reads =
        new IdentityHashMap<>();
    private final Map<String, Integer> methodCounts = new HashMap<>();
    private final List<String> initializerRawReads = new ArrayList<>();

    RoutingScan(com.sun.source.util.Trees trees) {
      this.trees = trees;
    }

    @Override
    public Void visitMethod(MethodTree node, Void unused) {
      methodCounts.merge(methodKey(node), 1, Integer::sum);
      return super.visitMethod(node, unused);
    }

    @Override
    public Void visitMethodInvocation(
        MethodInvocationTree node, Void unused) {
      // The routing accessors count only when invoked ON the index
      // (the receiver renders PermitsAstIndex) — a same-named method
      // on any other receiver never satisfies the rule; a bare-name
      // or static-import spelling does not count either (the raw read
      // then flags — fail-closed both ways).
      record(selectedName(node.getMethodSelect()),
          receiverIsTheIndex(node.getMethodSelect()));
      return super.visitMethodInvocation(node, unused);
    }

    @Override
    public Void visitMemberReference(
        com.sun.source.tree.MemberReferenceTree node, Void unused) {
      // A member reference is a raw read when it names one; accessor
      // member references never count (no such spelling exists and a
      // TypeFacts::implementsEntries reference is a raw read).
      record(node.getName().toString(), false);
      return super.visitMemberReference(node, unused);
    }

    private static boolean receiverIsTheIndex(
        com.sun.source.tree.ExpressionTree select) {
      return select instanceof MemberSelectTree memberSelect
          && memberSelect.getExpression() instanceof IdentifierTree id
          && "PermitsAstIndex".contentEquals(id.getName());
    }

    private String methodKey(MethodTree node) {
      TreePath path = getCurrentPath();
      return fileName(path) + "#" + node.getName().toString();
    }

    private void record(String name, boolean indexReceiver) {
      if (name == null) {
        return;
      }
      boolean raw = RAW_ENTRY_READS.contains(name);
      boolean accessor =
          indexReceiver && ROUTING_ACCESSORS.contains(name);
      if (!raw && !accessor) {
        return;
      }
      TreePath path = getCurrentPath();
      MethodTree method = enclosingMethod(path);
      if (method == null) {
        // A raw read with no enclosing method (field/instance
        // initializer) has no co-occurrence partner — a violation by
        // construction, never out-of-scope.
        if (raw) {
          initializerRawReads.add(fileName(path) + ":"
              + path.getCompilationUnit().getLineMap().getLineNumber(
                  startPosition(path))
              + " (initializer read — no co-occurrence partner; the"
              + " class boundary blocks the outer method's approval) "
              + name);
        }
        return;
      }
      MethodReads methodReads = reads.get(method);
      if (methodReads == null) {
        methodReads = new MethodReads(fileName(path),
            method.getName().toString(),
            path.getCompilationUnit());
        reads.put(method, methodReads);
      }
      if (raw) {
        // The violation's location is the RAW read's line, never the
        // accessor's.
        methodReads.recordRaw(startPosition(path));
      }
      methodReads.accessorRead |= accessor;
    }

    private MethodTree enclosingMethod(TreePath path) {
      for (TreePath current = path; current != null;
          current = current.getParentPath()) {
        // Stop at the class boundary: a raw read in a nested class's
        // field or instance initializer has no co-occurrence partner
        // in the initializer itself and must fall to the initializer
        // rule — never inherit the outer method's accessor approval.
        // A local/anonymous class METHOD hits its own MethodTree
        // before this stop (the walk is innermost-first). A lambda
        // body's DIRECT reads still pass on the enclosing method (no
        // ClassTree between); a local class declared INSIDE a lambda
        // stops at its own boundary like any other. No nested-class
        // initializer read exists in the scanned tree — the stop is
        // the guard for the shape, not a pinned current behavior.
        if (current.getLeaf() instanceof ClassTree) {
          return null;
        }
        if (current.getLeaf() instanceof MethodTree method) {
          return method;
        }
      }
      return null;
    }

    private String fileName(TreePath path) {
      return Path.of(
          path.getCompilationUnit().getSourceFile().toUri())
          .getFileName().toString();
    }

    private long startPosition(TreePath path) {
      return trees.getSourcePositions().getStartPosition(
          path.getCompilationUnit(), path.getLeaf());
    }

    private void report(List<String> violations) {
      Set<String> matchedAllowlist = new HashSet<>();
      for (MethodReads methodReads : reads.values()) {
        if (!methodReads.rawRead) {
          continue;
        }
        String key =
            methodReads.file + "#" + methodReads.method;
        if (RAW_PRESENCE_ALLOWLIST.contains(key)) {
          if (methodCounts.getOrDefault(key, 0) > 1) {
            violations.add("allowlist row is overload-ambiguous ("
                + methodCounts.get(key) + " methods named " + key
                + "): " + methodReads.location());
          }
          matchedAllowlist.add(key);
          continue;
        }
        if (!methodReads.accessorRead) {
          violations.add("raw entry-list read without a same-method"
              + " routing accessor: " + methodReads.location());
        }
      }
      for (String allowlisted : RAW_PRESENCE_ALLOWLIST) {
        if (!matchedAllowlist.contains(allowlisted)) {
          violations.add("stale allowlist row (no raw-reading method"
              + " matched): " + allowlisted);
        }
      }
      violations.addAll(initializerRawReads);
    }
  }

  /** The invoked name — member select or bare identifier, both fail-closed. */
  private static String selectedName(
      com.sun.source.tree.ExpressionTree select) {
    if (select instanceof MemberSelectTree memberSelect) {
      return memberSelect.getIdentifier().toString();
    }
    if (select instanceof IdentifierTree identifier) {
      return identifier.getName().toString();
    }
    return null;
  }
}
