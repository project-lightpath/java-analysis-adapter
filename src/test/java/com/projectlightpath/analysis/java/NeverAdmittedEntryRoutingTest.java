package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.TreePath;
import com.sun.source.util.TreePathScanner;
import com.sun.source.util.Trees;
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
 * each consumer's fail-closed DECISION stays local; this cell is what
 * makes an ungated consumer unable to land silently AT METHOD
 * GRANULARITY — the limits below name the residual bypasses
 * (a lambda-body read riding an accessor call in the enclosing
 * method, bare-name matching against a same-named helper), so the
 * guarantee and the limits cannot be read as contradictory; the
 * enumeration-by-memory root cause closes at the method
 * granularity the issue speced.
 * DETECTION-KIND BOUNDARY (the registered residual): the
 * enforced kinds are the two ENTRY-LEVEL shapes the never-admitted sweep
 * covers (wildcard, array); an illegal TYPE ARGUMENT inside an
 * extractable generic entry (class Sib extends G<int>: parse-clean,
 * entry extractable with NEITHER flag, javac "unexpected type /
 * required: reference / found: int")
 * is a registered fail-open residual of the sweep's scoping, not a
 * kind this cell or the accessors claim to cover.
 * The allowlist exemption is also method-granular: an allowlisted
 * PRESENCE method that gains a NEW
 * naming read of the raw list rides the whole-method exemption — the
 * cell exempts the presence reads, not the added read; any
 * change to the three allowlisted methods re-opens this cell's review
 * by hand.
 *
 * <p>Allowlist — the three PRESENCE-class readers (the raw list is the
 * point there: {@code class C implements int} parses CLEAN, is
 * attribution-rejected, and its entry carries NO wildcard and NO array
 * flag, so it is present-but-invisible to every admissibility filter —
 * an excluding accessor would stop the present-empty gates from firing,
 * the fail-open direction; probe receipt, pinned 17.0.21.1+2):
 * {@code inheritedChainSupplies} (Suppliers), {@code
 * presentButEmptyImplementsEitherLane} (Suppliers), {@code
 * deeperHierarchyAbstains} (Universe).
 *
 * <p>Granularity limits (the registered design, parse-only matching):
 * co-occurrence is METHOD-granular — a raw read inside a LAMBDA of a
 * rerouted body passes on the strength of the accessor call in the
 * enclosing method (the lambda has no MethodTree of its own), while a
 * raw read inside an ANONYMOUS-CLASS method is attributed to that
 * method and flagged unless it carries its own accessor call. The rule
 * is also PER-METHOD, not per-list: a method may gate one entry list
 * through an accessor while reading the other raw (the PRESENCE-class
 * presence reads in {@code extendsClauseOfFacts} are the named
 * instance) — the cell cannot tell a presence-only raw read from an
 * ungated naming read of the second list. Matching is by bare method
 * NAME (the issue's parse-only matching rule), and the weakness cuts
 * BOTH ways: a same-named private helper would satisfy the rule
 * without being the index accessor, and a same-named method on a
 * non-TypeFacts receiver fires the rule spuriously (a violation,
 * never a silent pass) — while on the ACCESSOR side a raw read
 * beside an unrelated same-named admissibleEntries/anyNeverAdmitted
 * call on a non-index receiver is silently exempted (the
 * silent-pass direction of the same weakness). The allowlist is keyed by
 * simple FILE name, unique today.
 * The simple-name keys are uniqueness-ASSERTED by the scan (a second
 * same-named file under src/main/java fails the cell loudly instead of
 * silently riding the exclusion or the allowlist). A raw read with NO enclosing method
 * (field or instance initializer) is a VIOLATION, never out-of-scope;
 * a {@code TypeFacts::implementsEntries} method reference is a raw
 * read. An allowlist row whose (file, method) resolves to more than
 * one method, or matches no raw-reading method, fails the cell — a
 * stale or overload-riding row must break loudly, not silently exempt.
 *
 * <p>Scope pins ({@code src/main/java} ONLY): tests legitimately invoke
 * the accessors raw on hand-built facts ({@code PermitsAstIndexTest}),
 * and hand-built {@code TypeFacts} bypass the accessors by construction
 * — both are out of scope. {@code PermitsAstIndex} itself is excluded:
 * it is the accessors' home and builds the entry lists as record
 * components, never as invocations.
 */
class NeverAdmittedEntryRoutingTest {
  @org.junit.jupiter.api.io.TempDir
  Path temp;

  /** The raw entry-list record accessors the invariant guards. */
  private static final Set<String> RAW_ENTRY_READS =
      Set.of("implementsEntries", "extendsEntries");

  /** The routing accessors whose same-method invocation satisfies the rule. */
  private static final Set<String> ROUTING_ACCESSORS =
      Set.of("anyNeverAdmitted", "admissibleEntries");

  /** The PRESENCE allowlist, keyed {@code file#method}. */
  private static final Set<String> RAW_PRESENCE_ALLOWLIST = Set.of(
      "WildcardBindingSuppliers.java#inheritedChainSupplies",
      "WildcardBindingSuppliers.java#presentButEmptyImplementsEitherLane",
      "WildcardBindingUniverse.java#deeperHierarchyAbstains");

  /** The accessor home — excluded from the scan, but must still exist. */
  private static final String INDEX_FILE = "PermitsAstIndex.java";

  /** The two consumer files the scan must reach (scan-visibility guard). */
  private static final Set<String> REQUIRED_CONSUMER_FILES = Set.of(
      "WildcardBindingUniverse.java", "WildcardBindingSuppliers.java");

  @Test
  void everyEntryListReadOutsideTheIndexRoutesThroughTheAccessors()
      throws IOException {
    requireRepoRoot();
    List<String> violations = new ArrayList<>();
    scanSources(Path.of("src", "main", "java"), violations);
    assertTrue(violations.isEmpty(),
        "the routing invariant is violated — every read of"
            + " implementsEntries()/extendsEntries() outside"
            + " PermitsAstIndex must route through anyNeverAdmitted or"
            + " admissibleEntries in the same method body, or be an"
            + " allowlisted PRESENCE reader; each violation below"
            + " carries its own class: " + violations);
  }

  /**
   * The scratch-tree guard files: the index, the two consumer files,
   * and the three allowlisted PRESENCE methods (raw reads without
   * accessors — every allowlist row matches). Each arm cell below
   * tweaks one file to fire one guard.
   */
  private static void writeGuardFiles(Path pkg) throws IOException {
    Files.writeString(pkg.resolve("PermitsAstIndex.java"), """
        package com.projectlightpath.analysis.java;
        """);
    Files.writeString(pkg.resolve("WildcardBindingSuppliers.java"), """
        package com.projectlightpath.analysis.java;

        final class WildcardBindingSuppliers {
          static boolean inheritedChainSupplies(
              PermitsAstIndex.TypeFacts f) {
            return !f.implementsEntries().isEmpty();
          }

          static boolean presentButEmptyImplementsEitherLane(
              PermitsAstIndex.TypeFacts f) {
            return !f.implementsEntries().isEmpty();
          }
        }
        """);
    Files.writeString(pkg.resolve("WildcardBindingUniverse.java"), """
        package com.projectlightpath.analysis.java;

        final class WildcardBindingUniverse {
          static boolean deeperHierarchyAbstains(
              PermitsAstIndex.TypeFacts f) {
            return !f.implementsEntries().isEmpty();
          }
        }
        """);
  }

  private Path scratchTree(String name) throws IOException {
    Path root = temp.resolve(name);
    Path pkg = root.resolve("com/projectlightpath/analysis/java");
    Files.createDirectories(pkg);
    return pkg;
  }

  private List<String> scanScratch(Path pkg)
      throws IOException {
    List<String> violations = new ArrayList<>();
    scanSources(pkg.getParent().getParent(), violations);
    return violations;
  }

  /**
   * Arm 1 — the ungated raw consumer is NAMED by the scan: the
   * violation must be a ROUTING violation (its class prefix), never
   * a parse-error diagnostic that happens to carry the same
   * substrings — a scratch file that fails to parse must not satisfy
   * this cell.
   */
  @Test
  void scratchTreeUngatedConsumerIsNamedByTheScan()
      throws IOException {
    Path pkg = scratchTree("scratch-ungated");
    writeGuardFiles(pkg);
    Files.writeString(pkg.resolve("ScratchProbe.java"), """
        package com.projectlightpath.analysis.java;

        final class ScratchProbe {
          static boolean probe(PermitsAstIndex.TypeFacts facts) {
            return !facts.implementsEntries().isEmpty();
          }
        }
        """);
    List<String> violations = scanScratch(pkg);
    assertTrue(violations.size() == 1
            && violations.get(0).startsWith(
                "raw entry-list read without a same-method"
                    + " routing accessor")
            && violations.get(0).contains("ScratchProbe.java")
            && violations.get(0).contains("probe"),
        "the scratch ungated consumer must be named as a ROUTING"
            + " violation: " + violations);
  }

  /**
   * Arm 2 — the stale-allowlist row: a tree whose Universe carries
   * NO deeperHierarchyAbstains method fires the stale-row guard
   * naming the unmatched row (the allowlist file EXISTS, so the
   * uniqueness guard passes; only the row match is missing).
   */
  @Test
  void scratchTreeStaleAllowlistRowIsNamed() throws IOException {
    Path pkg = scratchTree("scratch-stale-row");
    writeGuardFiles(pkg);
    Files.writeString(pkg.resolve("WildcardBindingUniverse.java"), """
        package com.projectlightpath.analysis.java;

        final class WildcardBindingUniverse {
        }
        """);
    List<String> violations = scanScratch(pkg);
    assertTrue(violations.size() == 1
            && violations.get(0).startsWith("stale allowlist row")
            && violations.get(0).contains("deeperHierarchyAbstains"),
        "the missing allowlisted method must fire the stale-row"
            + " guard: " + violations);
  }

  /**
   * Arm 3 — the overload-ambiguity guard: a tree whose Universe
   * declares TWO same-named allowlisted methods (overloads, both
   * raw-reading) fires the ambiguity guard — the file#method key
   * must not silently exempt both.
   */
  @Test
  void scratchTreeOverloadedAllowlistIsAmbiguous() throws IOException {
    Path pkg = scratchTree("scratch-overload");
    writeGuardFiles(pkg);
    Files.writeString(pkg.resolve("WildcardBindingUniverse.java"), """
        package com.projectlightpath.analysis.java;

        final class WildcardBindingUniverse {
          static boolean deeperHierarchyAbstains(
              PermitsAstIndex.TypeFacts f) {
            return !f.implementsEntries().isEmpty();
          }

          static boolean deeperHierarchyAbstains(
              PermitsAstIndex.TypeFacts f, boolean extra) {
            return extra && !f.extendsEntries().isEmpty();
          }
        }
        """);
    List<String> violations = scanScratch(pkg);
    assertTrue(violations.size() == 2
            && violations.stream().allMatch(v -> v.startsWith(
                "allowlist row is overload-ambiguous")),
        "the overloaded allowlisted name must fire the ambiguity"
            + " guard once per overload: " + violations);
  }

  /**
   * Arm 4 — the initializer lane: a raw read in a FIELD initializer
   * (no enclosing method) is a violation, never out-of-scope.
   */
  @Test
  void scratchTreeFieldInitializerRawReadIsNamed()
      throws IOException {
    Path pkg = scratchTree("scratch-field-init");
    writeGuardFiles(pkg);
    Files.writeString(pkg.resolve("ScratchProbe.java"), """
        package com.projectlightpath.analysis.java;

        final class ScratchProbe {
          static final PermitsAstIndex.TypeFacts FACTS = null;
          static final boolean FIELD =
              FACTS.implementsEntries().isEmpty();
        }
        """);
    List<String> violations = scanScratch(pkg);
    assertTrue(violations.size() == 1
            && violations.get(0).contains("(no enclosing method)")
            && violations.get(0).contains("ScratchProbe.java"),
        "the field-initializer raw read must be named by the scan:"
            + " " + violations);
  }

  /**
   * Fails fast with an explanation when the working directory is not the
   * repo root, the ResolverFlagRemovalTest discipline — a CWD change must
   * fail visibly, not scan nothing and pass.
   */
  private static void requireRepoRoot() {
    assertTrue(Files.isRegularFile(Path.of("pom.xml"))
            && Files.isDirectory(Path.of("src", "main", "java")),
        "NeverAdmittedEntryRoutingTest must run from the adapter repo"
            + " root (user.dir=" + System.getProperty("user.dir")
            + "); surefire's default working directory is the module"
            + " base directory, and the scan walks src/main/java");
  }

  static void scanSources(Path root, List<String> violations)
      throws IOException {
    List<Path> files = new ArrayList<>();
    List<String> indexFileNames = new ArrayList<>();
    // Simple-name census (the OCR-ensemble uniqueness guard): every
    // name the cell keys on — the excluded index file and the three
    // allowlisted PRESENCE files — must appear EXACTLY ONCE under
    // src/main/java; a second same-named file anywhere would silently
    // ride the exclusion or the allowlist, the fail-open direction.
    Map<String, Integer> simpleNameCounts = new HashMap<>();
    try (Stream<Path> paths = Files.walk(root)) {
      for (Path path
          : paths.filter(Files::isRegularFile).sorted().toList()) {
        if (!path.toString().endsWith(".java")) {
          continue;
        }
        String simpleName = path.getFileName().toString();
        simpleNameCounts.merge(simpleName, 1, Integer::sum);
        if (simpleName.equals(INDEX_FILE)) {
          indexFileNames.add(root.relativize(path).toString());
          continue;
        }
        files.add(path);
      }
    }
    // Scan visibility (the incomplete-scan rule): the walk must have
    // reached the accessor home EXACTLY ONCE (a second same-named file
    // anywhere under the root would silently ride the exclusion) and
    // the two consumer files.
    assertTrue(indexFileNames.size() == 1,
        "the scan found " + indexFileNames.size()
            + " files named " + INDEX_FILE + " (" + indexFileNames
            + ") — the exclusion must exempt exactly the accessors'"
            + " home; re-point the cell");
    for (String required : REQUIRED_CONSUMER_FILES) {
      assertTrue(
          files.stream().anyMatch(
              path -> path.getFileName().toString().equals(required)),
          "the scan did not find " + required + " — the consumer set"
              + " moved; re-point the cell");
    }
    for (String keyed : RAW_PRESENCE_ALLOWLIST) {
      String simpleName = keyed.substring(0, keyed.indexOf('#'));
      int count = simpleNameCounts.getOrDefault(simpleName, 0);
      assertTrue(count == 1,
          "the allowlist key " + simpleName + " matches " + count
              + " files under src/main/java — the file#method key is"
              + " ambiguous; re-key the allowlist by package path");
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
      // the scan's own visibility guard, fail-closed.
      for (Diagnostic<? extends JavaFileObject> diagnostic
          : collector.getDiagnostics()) {
        if (diagnostic.getKind() == Diagnostic.Kind.ERROR) {
          violations.add("parse error in the scanned sources: "
              + diagnostic);
          return;
        }
      }
      RoutingScan scan = new RoutingScan(
          Trees.instance(task));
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
    private long firstRawPosition;
    private boolean rawRead;
    private boolean accessorRead;

    MethodReads(String file, String method,
        CompilationUnitTree unit) {
      this.file = file;
      this.method = method;
      this.unit = unit;
      this.firstRawPosition = -1;
    }

    private String location() {
      // Every reported instance has rawRead true, and record() sets
      // firstRawPosition on the first raw read — the violation anchor
      // is always the first RAW read's line.
      return file + ":"
          + unit.getLineMap().getLineNumber(firstRawPosition)
          + " " + method;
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
    private final Trees trees;
    private final Map<MethodTree, MethodReads> reads =
        new IdentityHashMap<>();
    private final Map<String, Integer> methodCounts = new HashMap<>();
    private final List<String> initializerRawReads = new ArrayList<>();

    RoutingScan(Trees trees) {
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
      record(selectedName(node.getMethodSelect()));
      return super.visitMethodInvocation(node, unused);
    }

    @Override
    public Void visitMemberReference(
        com.sun.source.tree.MemberReferenceTree node, Void unused) {
      record(node.getName().toString());
      return super.visitMemberReference(node, unused);
    }

    private String methodKey(MethodTree node) {
      TreePath path = getCurrentPath();
      return fileName(path) + "#" + node.getName().toString();
    }

    private void record(String name) {
      if (name == null) {
        return;
      }
      boolean raw = RAW_ENTRY_READS.contains(name);
      boolean accessor = ROUTING_ACCESSORS.contains(name);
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
              + " (no enclosing method) " + name);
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
      // The reported position tracks the FIRST RAW read (never an
      // accessor call that happens to precede it — the violation
      // message must point at the ungated read itself).
      if (raw && methodReads.firstRawPosition < 0) {
        methodReads.firstRawPosition = startPosition(path);
      }
      methodReads.rawRead |= raw;
      methodReads.accessorRead |= accessor;
    }

    private MethodTree enclosingMethod(TreePath path) {
      for (TreePath current = path; current != null;
          current = current.getParentPath()) {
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
