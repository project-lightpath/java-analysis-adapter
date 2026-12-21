package com.projectlightpath.analysis.java;

import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.assertRoutePaths;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.routeAbstentionCode;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.routes;
import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.write;

import java.io.IOException;
import java.net.URI;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Issue #317 — the T-2 acceptance cells of the binary universe
 * (PLAN-317 §3): the rung-5 tri-state lookup (FOUND / UNREADABLE /
 * ABSENT) over the declared binary inputs with the single-pass
 * merged verdict; the R10-10/R19-3/R20-1/round-13/14/15 lookup-failure
 * family; the R10-11 .zip parity; the R18-11 merge discipline; and
 * the GROUP D fact-level health-gate visibility (the reasons ride the
 * abstaining marker's {@code javacRouteAbstentionDiagnostics} slot —
 * never a scan-global diagnostic).
 *
 * <p>The fixtures follow the T-1 R18-5 wildcard shape: the qualified
 * canonical class {@code @jakarta.ws.rs.Path("/api")} keeps the route
 * alive while only the wildcard-bound method value varies. The chmod
 * cells carry the PRIVILEGED-USER assumption (the root-skip
 * discipline: {@code assumeTrue} the permission bits are effective);
 * their deterministic twins (the symlink-loop and corrupt-jar shapes,
 * cells 8/9/10/13) fire under any user, carrying the gate-host
 * coverage.
 */
final class WildcardBinaryUniverseTest {

  @TempDir
  Path temp;

  private static final String CALLEE = "demo.Usage#h";

  /** The standard wildcard-route fixture: /api class, /items method. */
  private String usage() {
    return "package demo;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n";
  }

  private Path root(String name) {
    return temp.resolve(name + "/src/main/java");
  }

  /**
   * The route facts for one fixture, with the declared binary inputs.
   * applicationClasses is always declared (the builder path forbids
   * null — PLAN-317 §1 receipt); {@code absentClasses} names a
   * nonexistent directory (declared-absent, §1a — enumerable,
   * healthy).
   */
  private SemanticCallFacts scan(String id, Path sourceRoot,
      Path applicationClasses, List<Path> dependencies,
      Path extraDeclaredRoot) {
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id(id)
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("wildcard-317")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(applicationClasses)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot,
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"));
    if (dependencies != null) {
      builder.dependencyClasspath(dependencies);
    }
    if (extraDeclaredRoot != null) {
      builder.sourceRoot("src/test/java", extraDeclaredRoot,
          AnalysisContext.Scope.TEST, true);
    }
    return new JavaAnalysisAdapter().analyze(builder.build(),
        AnalysisGraph.empty());
  }

  /** The standard run: healthy declared-absent binary inputs. */
  private SemanticCallFacts scan(String id, Path sourceRoot) {
    return scan(id, sourceRoot,
        temp.resolve(id + "/absent-classes"), null, null);
  }

  /**
   * The seam-level adjudication for one fixture with binary inputs —
   * the direct {@code adjudicate} call beside the route observables
   * (the T-1 {@code seamVerdict} pattern).
   */
  private WildcardBindingResolution.Adjudication seam(String id,
      Path sourceRoot, Path applicationClasses, List<Path> dependencies,
      String packageName) {
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id(id + "-seam")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("wildcard-317-seam")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(applicationClasses)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot,
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"));
    if (dependencies != null) {
      builder.dependencyClasspath(dependencies);
    }
    SourceMetadataScanner scanner =
        new SourceMetadataScanner(builder.build());
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile(packageName + ".Usage").orElseThrow();
    AnnotationSurfaceRegistry.AnnotationSurfaceRow row =
        AnnotationSurfaceRegistry.row(
            AnnotationSurfaceRegistry.Kind.ROUTE_METHOD_VALUE, "Path");
    return WildcardBindingResolution.adjudicate(
        new WildcardBindingResolution.Site(
            scanner, file, packageName + ".Usage", file.source(),
            false, false, null),
        "Path", AnnotationSurfaceRegistry.canonicalSet(row));
  }

  /**
   * The javacRouteAbstentionDiagnostics payload on one callee's route
   * facts ("" when absent) — the T-1 reason channel helper.
   */
  private static String routeDiagnostics(SemanticCallFacts facts,
      String callee) {
    return routes(facts, callee).stream()
        .flatMap(item -> item.evidence().stream())
        .filter(evidence ->
            evidence.attributes().containsKey("javacRouteAbstentionDiagnostics"))
        .map(evidence ->
            evidence.attributes().get("javacRouteAbstentionDiagnostics"))
        .findFirst().orElse("");
  }

  private static void assertLookupFailureMarker(SemanticCallFacts facts,
      String diagnostics, String message) {
    Assertions.assertEquals("route_values_wildcard_ambiguous",
        routeAbstentionCode(facts, CALLEE), message);
    Assertions.assertTrue(
        diagnostics.contains("unreadable_binary_lookup:demo/Path.class"),
        "the fact-level unreadable_binary_lookup reason with the EXACT"
            + " relative path rides the affected marker; got ["
            + diagnostics + "]");
  }

  // ------------------------------------------------------------------
  // The classfile shadow (cell 1) and the archive contract (cell 2).
  // ------------------------------------------------------------------

  /** Cell 1: a same-package classfile on applicationClasses SHADOWS. */
  @Test
  void binaryClassfileShadowShadows() throws IOException {
    Path root = root("binary-shadow");
    Path classes = temp.resolve("binary-shadow/classes");
    Files.createDirectories(classes.resolve("demo"));
    Files.writeString(classes.resolve("demo/Path.class"), "stub");
    write(root, "demo/Usage.java", usage());
    SemanticCallFacts facts =
        scan("binary-shadow", root, classes, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    Assertions.assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the binary shadow is definite: no marker");
    Assertions.assertEquals("", routeDiagnostics(facts, CALLEE));
  }

  /** Cell 2 (R10-11): a readable .zip dependency shadows like a .jar. */
  @Test
  void zipDependencyShadowsLikeJar() throws IOException {
    Path root = root("zip-dependency");
    Files.createDirectories(temp.resolve("zip-dependency"));
    Path zip = temp.resolve("zip-dependency/deps.zip");
    URI uri = URI.create("jar:" + zip.toUri());
    try (FileSystem zipfs = FileSystems.newFileSystem(
        uri, Map.of("create", "true"))) {
      Files.createDirectories(zipfs.getPath("demo"));
      Files.writeString(zipfs.getPath("demo/Path.class"), "stub");
    }
    write(root, "demo/Usage.java", usage());
    SemanticCallFacts facts = scan("zip-dependency", root,
        temp.resolve("zip-dependency/absent-classes"), List.of(zip),
        null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    Assertions.assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the archive contract is FORMAT-based: a readable .zip is"
            + " consulted exactly like a .jar — SHADOWED");
    Assertions.assertEquals("", routeDiagnostics(facts, CALLEE));
  }

  /**
   * Cell 2b (fresh-eyes round-1 MAJOR 1): a zip DIRECTORY entry named
   * exactly like the classfile ({@code demo/Path.class/}) is NOT a
   * classfile — the filesystem branch's directory parity, fail-closed
   * (probed: getEntry falls back to the directory entry, which would
   * fabricate a FOUND ⇒ SHADOWED without the isDirectory check).
   */
  @Test
  void zipDirectoryEntryIsNotAClassfile() throws IOException {
    Path root = root("zip-dir-entry");
    Files.createDirectories(temp.resolve("zip-dir-entry"));
    Path zip = temp.resolve("zip-dir-entry/deps.zip");
    URI uri = URI.create("jar:" + zip.toUri());
    try (FileSystem zipfs = FileSystems.newFileSystem(
        uri, Map.of("create", "true"))) {
      Files.createDirectories(zipfs.getPath("demo/Path.class"));
    }
    Assertions.assertEquals(WildcardBinaryLookup.BinaryLookup.UNREADABLE,
        WildcardBinaryLookup.binaryEntryState(zip, "demo/Path.class"),
        "a zip directory entry named like the classfile is the lookup"
            + " FAILURE, never a fabricated FOUND");
    write(root, "demo/Usage.java", usage());
    SemanticCallFacts facts = scan("zip-dir-entry", root,
        temp.resolve("zip-dir-entry/absent-classes"), List.of(zip),
        null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    Assertions.assertEquals("route_values_wildcard_ambiguous",
        routeAbstentionCode(facts, CALLEE),
        "the directory-shaped entry never shadows: the rung abstains");
    Assertions.assertTrue(routeDiagnostics(facts, CALLEE)
            .contains("unreadable_binary_lookup:demo/Path.class"),
        "the failure rides the fact-level reason");
  }

  /**
   * Cell 3 (R18-11): FOUND beats UNREADABLE — the single-pass merged
   * verdict returns SHADOWED when any entry is FOUND, even when an
   * UNREADABLE entry was probed FIRST. The media order forces the
   * merge (impl-review round-1 MEDIUM 1): applicationClasses is the
   * deterministic symlink LOOP (UNREADABLE, probed first), the
   * .zip dependency holds the classfile (FOUND, probed second) — a
   * wrong build that aborts on the FIRST UNREADABLE abstains with
   * the marker and fails this cell.
   */
  @Test
  void foundBeatsUnreadable() throws IOException {
    Path root = root("found-beats-unreadable");
    Files.createDirectories(temp.resolve("found-beats-unreadable"));
    Path loop = temp.resolve("found-beats-unreadable/loop");
    Files.createSymbolicLink(loop,
        temp.resolve("found-beats-unreadable/self"));
    Files.createSymbolicLink(temp.resolve("found-beats-unreadable/self"),
        loop);
    Path zip = temp.resolve("found-beats-unreadable/deps.zip");
    URI uri = URI.create("jar:" + zip.toUri());
    try (FileSystem zipfs = FileSystems.newFileSystem(
            uri, Map.of("create", "true"))) {
      Files.createDirectories(zipfs.getPath("demo"));
      Files.writeString(zipfs.getPath("demo/Path.class"), "stub");
    }
    write(root, "demo/Usage.java", usage());
    SemanticCallFacts facts = scan("found-beats-unreadable", root, loop,
        List.of(zip), null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    Assertions.assertEquals("", routeAbstentionCode(facts, CALLEE),
        "definite beats abstention within the rung: any FOUND entry"
            + " shadows, even after an UNREADABLE entry was probed");
    Assertions.assertEquals("", routeDiagnostics(facts, CALLEE));
  }

  // ------------------------------------------------------------------
  // The lookup-failure family (cells 4-7b): chmod-gated, root-skip.
  // ------------------------------------------------------------------

  /**
   * Cell 4 (R7-16/GROUP O): the package directory itself unreadable —
   * the deep lookup the root-only health gate cannot see.
   */
  @Test
  void unreadableDeepBinaryLookupDegrades() throws IOException {
    Path root = root("unreadable-deep-binary");
    Path classes = temp.resolve("unreadable-deep-binary/classes");
    Path demoDir = classes.resolve("demo");
    Files.createDirectories(demoDir);
    Files.writeString(demoDir.resolve("Path.class"), "stub");
    demoDir.toFile().setReadable(false, false);
    demoDir.toFile().setExecutable(false, false);
    Assumptions.assumeTrue(!Files.isReadable(demoDir),
        "permission bits are ineffective (privileged user) — the"
            + " root-skip discipline");
    write(root, "demo/Usage.java", usage());
    SemanticCallFacts facts = scan("unreadable-deep-binary", root,
        classes, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertLookupFailureMarker(facts, routeDiagnostics(facts, CALLEE),
        "an unreadable package-level lookup never reads as absent:"
            + " rung 5 degrades to UNPROVABLE (never a PROVEN over an"
            + " unreadable shadow consult)");
  }

  /** Cell 5 (R10-10): a readable-but-unsearchable root. */
  @Test
  void unsearchableRootIsLookupFailure() throws IOException {
    Path root = root("unsearchable-root");
    Path classes = temp.resolve("unsearchable-root/classes");
    Files.createDirectories(classes.resolve("demo"));
    Files.writeString(classes.resolve("demo/Path.class"), "stub");
    classes.toFile().setExecutable(false, false);
    Assumptions.assumeTrue(
        Files.isReadable(classes) && !classes.toFile().canExecute(),
        "permission bits are ineffective (privileged user) — the"
            + " root-skip discipline");
    write(root, "demo/Usage.java", usage());
    SemanticCallFacts facts =
        scan("unsearchable-root", root, classes, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertLookupFailureMarker(facts, routeDiagnostics(facts, CALLEE),
        "an unsearchable root cannot confirm absence: the child lookup"
            + " is a FAILURE, never an absence");
  }

  /**
   * Cell 5b (the §4 degenerate probe, pinned — impl-review round-1
   * MEDIUM 2): a DIRECTORY named exactly like the classfile inside
   * an existing classes root — `isRegularFile` false and
   * `notExists` false (it exists!) ⇒ the lookup FAILURE, never a
   * FOUND and never a confirmed absence. Probed by run: UNREADABLE.
   */
  @Test
  void directoryNamedLikeClassfileIsLookupFailure() throws IOException {
    Path root = root("dir-named-classfile");
    Path classes = temp.resolve("dir-named-classfile/classes");
    Files.createDirectories(classes.resolve("demo/Path.class"));
    write(root, "demo/Usage.java", usage());
    Assertions.assertEquals(WildcardBinaryLookup.BinaryLookup.UNREADABLE,
        WildcardBinaryLookup.binaryEntryState(classes,
            "demo/Path.class"),
        "the degenerate directory shape fail-closes (probed)");
    SemanticCallFacts facts = scan("dir-named-classfile", root, classes,
        null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertLookupFailureMarker(facts, routeDiagnostics(facts, CALLEE),
        "a directory named like the classfile is the lookup FAILURE:"
            + " never a fabricated shadow, never a confirmed absence");
  }

  /**
   * Cell 6 (R19-3/R20-1): the declared entry is a symlink INSIDE an
   * unsearchable directory — both entry probes asserted false first
   * (the cell proves undeterminability, then the degradation).
   */
  @Test
  void declaredEntrySymlinkIsLookupFailure() throws IOException {
    Path root = root("declared-entry-symlink");
    Path classes = temp.resolve("declared-entry-symlink/classes");
    Path hidden = temp.resolve("declared-entry-symlink/hidden");
    Path inner = hidden.resolve("inner");
    Files.createDirectories(inner.resolve("demo"));
    Files.writeString(inner.resolve("demo/Path.class"), "stub");
    hidden.toFile().setReadable(false, false);
    hidden.toFile().setExecutable(false, false);
    Files.createSymbolicLink(classes, inner);
    Assumptions.assumeTrue(!Files.isReadable(hidden),
        "permission bits are ineffective (privileged user) — the"
            + " declared-entry symlink discipline");
    Assertions.assertFalse(Files.exists(classes),
        "the entry probe is undeterminable: exists() is false");
    Assertions.assertFalse(Files.notExists(classes),
        "the entry probe is undeterminable: notExists() is false too");
    write(root, "demo/Usage.java", usage());
    SemanticCallFacts facts = scan("declared-entry-symlink", root,
        classes, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertLookupFailureMarker(facts, routeDiagnostics(facts, CALLEE),
        "an undeterminable DECLARED entry is the lookup FAILURE before"
            + " the ancestor walk runs");
  }

  /**
   * Cell 7 (round-15): the package component inside the classes root
   * is a symlink to an inaccessible target.
   */
  @Test
  void inaccessibleSymlinkTargetIsLookupFailure() throws IOException {
    Path root = root("symlink-target");
    Path classes = temp.resolve("symlink-target/classes");
    Path hidden = temp.resolve("symlink-target/hidden");
    Files.createDirectories(classes);
    Files.createDirectories(hidden.resolve("demo"));
    Files.writeString(hidden.resolve("demo/Path.class"), "stub");
    hidden.toFile().setReadable(false, false);
    hidden.toFile().setExecutable(false, false);
    Files.createSymbolicLink(classes.resolve("demo"),
        hidden.resolve("demo"));
    Assumptions.assumeTrue(!Files.isReadable(hidden.resolve("demo")),
        "permission bits are ineffective (privileged user) — the"
            + " symlink-target discipline");
    write(root, "demo/Usage.java", usage());
    SemanticCallFacts facts =
        scan("symlink-target", root, classes, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertLookupFailureMarker(facts, routeDiagnostics(facts, CALLEE),
        "an inaccessible symlink target is the lookup FAILURE, never"
            + " a confirmed absence");
  }

  /**
   * Cell 7b (R13 arm): a MISSING declared entry whose nearest
   * EXISTING ancestor is executable-but-unreadable — the entry is
   * confirmed missing (notExists true — the ancestor keeps its
   * search bit), and the entry-level nearest-existing-ancestor walk
   * answers UNREADABLE.
   */
  @Test
  void unsearchableHigherAncestorIsLookupFailure() throws IOException {
    Path root = root("unsearchable-ancestor");
    Path classes = temp.resolve("unsearchable-ancestor/classes");
    Path top = classes.resolve("top");
    Files.createDirectories(top);
    top.toFile().setReadable(false, false);
    Assumptions.assumeTrue(
        !Files.isReadable(top) && top.toFile().canExecute(),
        "permission bits are ineffective (privileged user) — the"
            + " root-skip discipline");
    Path declaredMissingLeaf = top.resolve("middle/leaf");
    write(root, "demo/Usage.java", usage());
    SemanticCallFacts facts = scan("unsearchable-ancestor", root,
        declaredMissingLeaf, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertLookupFailureMarker(facts, routeDiagnostics(facts, CALLEE),
        "an unsearchable ancestor at any depth makes the missing entry"
            + " unprovable: UNREADABLE, never a confirmed absence");
  }

  // ------------------------------------------------------------------
  // The deterministic twins (cells 8-10, 12, 13): no permission bits,
  // they fire under any user (the gate-host coverage carriers).
  // ------------------------------------------------------------------

  /**
   * Cell 8 (deterministic, the R19-3 entry discrimination): a
   * dependency entry that is a symlink LOOP — exists() and
   * notExists() both false for every user.
   */
  @Test
  void symlinkLoopEntryIsLookupFailure() throws IOException {
    Path root = root("loop-entry");
    Files.createDirectories(temp.resolve("loop-entry"));
    Path loop = temp.resolve("loop-entry/loop");
    Files.createSymbolicLink(loop, temp.resolve("loop-entry/self"));
    Files.createSymbolicLink(temp.resolve("loop-entry/self"), loop);
    Assertions.assertFalse(Files.exists(loop),
        "probe receipt: the loop's exists() is false");
    Assertions.assertFalse(Files.notExists(loop),
        "probe receipt: the loop's notExists() is false too");
    write(root, "demo/Usage.java", usage());
    SemanticCallFacts facts = scan("loop-entry", root,
        temp.resolve("loop-entry/absent-classes"), List.of(loop),
        null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertLookupFailureMarker(facts, routeDiagnostics(facts, CALLEE),
        "the looping entry is undeterminable: the lookup FAILED");
  }

  /**
   * Cell 9 (deterministic): a `demo` symlink loop INSIDE a real
   * classes root — the child ancestor walk's UNREADABLE return (the
   * branch the chmod cells cannot reach under a privileged host).
   */
  @Test
  void symlinkLoopChildIsLookupFailure() throws IOException {
    Path root = root("loop-child");
    Path classes = temp.resolve("loop-child/classes");
    Files.createDirectories(classes);
    Files.createSymbolicLink(classes.resolve("demo"),
        classes.resolve("demo"));
    Assertions.assertFalse(Files.isReadable(classes.resolve("demo")),
        "probe receipt: the loop component is unreadable");
    write(root, "demo/Usage.java", usage());
    SemanticCallFacts facts =
        scan("loop-child", root, classes, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertLookupFailureMarker(facts, routeDiagnostics(facts, CALLEE),
        "the loop component makes the child lookup undeterminable:"
            + " the ancestor walk fails closed");
  }

  /**
   * Cell 10 (deterministic): a corrupt jar dependency — the
   * format-based archive consult fails the ZipFile open for every
   * user.
   */
  @Test
  void corruptDependencyJarDegradesWithReason() throws IOException {
    Path root = root("corrupt-jar");
    Files.createDirectories(temp.resolve("corrupt-jar"));
    Path broken = temp.resolve("corrupt-jar/broken.jar");
    Files.writeString(broken, "not a jar");
    write(root, "demo/Usage.java", usage());
    SemanticCallFacts facts = scan("corrupt-jar", root,
        temp.resolve("corrupt-jar/absent-classes"), List.of(broken),
        null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    assertLookupFailureMarker(facts, routeDiagnostics(facts, CALLEE),
        "a corrupt archive is UNREADABLE at the ZipFile open — the"
            + " lookup FAILED, never a confirmed absence");
  }

  // ------------------------------------------------------------------
  // The health-gate visibility cells (11, 12, 13, 14, 22).
  // ------------------------------------------------------------------

  /**
   * Cell 11 (CR-…954): a MISSING declared root — the health reasons
   * ride the abstaining marker's fact-level diagnostics.
   */
  @Test
  void markerEvidenceCarriesHealthReasons() throws IOException {
    Path root = root("health-reasons");
    write(root, "demo/Usage.java", usage());
    SemanticCallFacts facts = scan("health-reasons", root,
        temp.resolve("health-reasons/absent-classes"), null,
        temp.resolve("health-reasons/src/test/java"));
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    Assertions.assertEquals("route_values_wildcard_ambiguous",
        routeAbstentionCode(facts, CALLEE));
    String reasons = routeDiagnostics(facts, CALLEE);
    Assertions.assertTrue(reasons.contains("missing_declared_root:"),
        "the health-gate reasons ride the marker evidence's"
            + " fact-level diagnostics; got [" + reasons + "]");
  }

  /**
   * Cell 12 (GROUP D): a corrupt jar as a declared binary input fails
   * the health gate — BOTH reasons ride the marker (the rung-5
   * consult itself failed on the same archive), in collection order
   * (the rung reason first, the health reason after).
   */
  @Test
  void unreadableBinaryInputFailsHealth() throws IOException {
    Path root = root("unreadable-binary");
    Files.createDirectories(temp.resolve("unreadable-binary"));
    Path broken = temp.resolve("unreadable-binary/broken.jar");
    Files.writeString(broken, "not a jar");
    write(root, "demo/Usage.java", usage());
    SemanticCallFacts facts = scan("unreadable-binary", root,
        temp.resolve("unreadable-binary/absent-classes"),
        List.of(broken), null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    String reasons = routeDiagnostics(facts, CALLEE);
    int lookup = reasons.indexOf("unreadable_binary_lookup:demo/Path.class");
    int input = reasons.indexOf("unreadable_binary_input:");
    Assertions.assertTrue(lookup >= 0 && input >= 0,
        "the corrupt input carries BOTH the rung-5 lookup-failure"
            + " reason and the health-gate input reason; got ["
            + reasons + "]");
    Assertions.assertTrue(lookup < input,
        "collection order: the rung reason precedes the health"
            + " reason; got [" + reasons + "]");
  }

  /**
   * Cell 12b (fresh-eyes round-1 MAJOR 2, deterministic): an
   * UNDETERMINABLE declared input (a looping symlink dependency) —
   * the health gate must NOT claim a universe it cannot see: BOTH
   * the rung-5 lookup-failure reason and the
   * unreadable_binary_input health reason ride the marker (the
   * collector probes with no exists()-precondition).
   */
  @Test
  void undeterminableInputFailsHealthToo() throws IOException {
    Path root = root("undeterminable-input");
    Files.createDirectories(temp.resolve("undeterminable-input"));
    Path loop = temp.resolve("undeterminable-input/loop");
    Files.createSymbolicLink(loop, temp.resolve("undeterminable-input/self"));
    Files.createSymbolicLink(temp.resolve("undeterminable-input/self"), loop);
    write(root, "demo/Usage.java", usage());
    SemanticCallFacts facts = scan("undeterminable-input", root,
        temp.resolve("undeterminable-input/absent-classes"),
        List.of(loop), null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    String reasons = routeDiagnostics(facts, CALLEE);
    Assertions.assertTrue(
        reasons.contains("unreadable_binary_lookup:demo/Path.class"),
        "the rung-5 consult failed on the looping entry; got ["
            + reasons + "]");
    Assertions.assertTrue(
        reasons.contains("unreadable_binary_input:" + loop),
        "the health gate sees the undeterminable input too — "
            + "declaredUniverseHealthy is false; got [" + reasons + "]");
  }

  /**
   * Cell 13 (deterministic order pin): the rung reason and the health
   * reason co-exist in collection order — rung first, health after.
   */
  @Test
  void reasonCoexistenceInCollectionOrder() throws IOException {
    Path root = root("reason-order");
    Files.createDirectories(temp.resolve("reason-order"));
    Path loop = temp.resolve("reason-order/loop");
    Files.createSymbolicLink(loop, temp.resolve("reason-order/self"));
    Files.createSymbolicLink(temp.resolve("reason-order/self"), loop);
    write(root, "demo/Usage.java", usage());
    SemanticCallFacts facts = scan("reason-order", root,
        temp.resolve("reason-order/absent-classes"), List.of(loop),
        temp.resolve("reason-order/src/test/java"));
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    String reasons = routeDiagnostics(facts, CALLEE);
    int lookup = reasons.indexOf("unreadable_binary_lookup:demo/Path.class");
    int missing = reasons.indexOf("missing_declared_root:");
    Assertions.assertTrue(lookup >= 0 && missing >= 0,
        "both reasons co-exist on one abstaining marker; got ["
            + reasons + "]");
    Assertions.assertTrue(lookup < missing,
        "collection order: the rung reason precedes the health"
            + " reason; got [" + reasons + "]");
  }

  /**
   * Cell 14: the reason rides ONLY the affected callee's fact — the
   * clean callee (qualified spellings only) carries neither marker
   * nor reason.
   */
  @Test
  void calleeScopedHealthReasons() throws IOException {
    Path root = root("callee-scoped");
    Files.createDirectories(temp.resolve("callee-scoped"));
    Path loop = temp.resolve("callee-scoped/loop");
    Files.createSymbolicLink(loop, temp.resolve("callee-scoped/self"));
    Files.createSymbolicLink(temp.resolve("callee-scoped/self"), loop);
    write(root, "demo/Usage.java", usage());
    write(root, "demo/Clean.java",
        "package demo;\n"
        + "@jakarta.ws.rs.Path(\"/clean\") public class Clean {\n"
        + "  @jakarta.ws.rs.GET public String c(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = scan("callee-scoped", root,
        temp.resolve("callee-scoped/absent-classes"), List.of(loop),
        null);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    Assertions.assertTrue(routeDiagnostics(facts, CALLEE)
            .contains("unreadable_binary_lookup:demo/Path.class"),
        "the affected callee carries the reason");
    Assertions.assertEquals("", routeDiagnostics(facts, "demo.Clean#c"),
        "the clean callee carries no diagnostics");
    Assertions.assertEquals("", routeAbstentionCode(facts, "demo.Clean#c"),
        "the clean callee carries no marker");
  }

  /**
   * Cell 22: a TEST-scope declared root containing an unparsable
   * .java file — the advisory walk records it (per-file
   * fail-contained) while the production scan skips TEST-scope
   * files, so the unparsed_declared_file reason rides the
   * abstaining marker (the production-only-checkout shape of the
   * GROUP D rationale).
   */
  @Test
  void unparsedDeclaredFileCarriesReason() throws IOException {
    Path root = root("unparsed-file");
    write(root, "demo/Usage.java", usage());
    Path testRoot = temp.resolve("unparsed-file/src/test/java");
    write(testRoot, "demo/Broken.java",
        "// no top-level type, not java\n");
    SemanticCallFacts facts = scan("unparsed-file", root,
        temp.resolve("unparsed-file/absent-classes"), null, testRoot);
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    String reasons = routeDiagnostics(facts, CALLEE);
    Assertions.assertTrue(reasons.contains("unparsed_declared_file:"),
        "the unparsed declared file rides the health reasons; got ["
            + reasons + "]");
  }

  // ------------------------------------------------------------------
  // The boundary family (cell 15 — AGENTS: probe by run).
  // ------------------------------------------------------------------

  /** Cell 15a: a BLANK package — the relative path is Path.class. */
  @Test
  void blankPackageRelativePathShadow() throws IOException {
    Path root = root("blank-package");
    Path classes = temp.resolve("blank-package/classes");
    Files.createDirectories(classes);
    Files.writeString(classes.resolve("Path.class"), "stub");
    write(root, "Usage.java",
        "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts =
        scan("blank-package", root, classes, null, null);
    assertRoutePaths(facts, "Usage#h", List.of("/api"));
    Assertions.assertEquals("", routeAbstentionCode(facts, "Usage#h"),
        "the blank-package relative path (Path.class) is probed by"
            + " run: the classfile shadows");
  }

  /** Cell 15b: a single-character package. */
  @Test
  void singleCharPackageShadow() throws IOException {
    Path root = root("single-char-package");
    Path classes = temp.resolve("single-char-package/classes");
    Files.createDirectories(classes.resolve("p"));
    Files.writeString(classes.resolve("p/Path.class"), "stub");
    write(root, "p/Usage.java",
        "package p;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = scan("single-char-package", root,
        classes, null, null);
    assertRoutePaths(facts, "p.Usage#h", List.of("/api"));
    Assertions.assertEquals("", routeAbstentionCode(facts, "p.Usage#h"),
        "the single-character package boundary is probed by run");
  }

  /**
   * Cell 15c: a package with a literal $ — the relative spelling
   * keeps the $ (a$b/Path.class, never a/b).
   */
  @Test
  void dollarPackageRelativePathShadow() throws IOException {
    Path root = root("dollar-package");
    Path classes = temp.resolve("dollar-package/classes");
    Files.createDirectories(classes.resolve("a$b"));
    Files.writeString(classes.resolve("a$b/Path.class"), "stub");
    write(root, "a$b/Usage.java",
        "package a$b;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts = scan("dollar-package", root, classes,
        null, null);
    assertRoutePaths(facts, "a$b.Usage#h", List.of("/api"));
    Assertions.assertEquals("", routeAbstentionCode(facts, "a$b.Usage#h"),
        "the literal-$ package spelling is preserved verbatim in the"
            + " relative path");
  }

  // ------------------------------------------------------------------
  // The guards (cells 16-19).
  // ------------------------------------------------------------------

  /**
   * Cell 16 (the T-6 flip, #321 — PLAN-321 §3's audit): all entries
   * ABSENT on an EXISTING classes dir — rung 5 continues to the
   * guard and rung 8's PROVEN baseline trusts the wildcard binding
   * (every rung cleared; the route carries the wildcard-bound value
   * with NO marker — the T-2 interim-pin flip receipted in the
   * GREEN commit; the cell name keeps the T-2 anchor, the §3
   * receipt documents it).
   */
  @Test
  void allAbsentNeverMintsProven() throws IOException {
    Path root = root("all-absent");
    Path classes = temp.resolve("all-absent/classes");
    Files.createDirectories(classes);
    write(root, "demo/Usage.java", usage());
    SemanticCallFacts facts =
        scan("all-absent", root, classes, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    Assertions.assertEquals("", routeAbstentionCode(facts, CALLEE),
        "an all-ABSENT lookup continues to rung 8: the PROVEN"
            + " baseline trusts the wildcard-bound value");
    Assertions.assertEquals("", routeDiagnostics(facts, CALLEE),
        "the PROVEN baseline mints no marker and no diagnostics");
  }

  /**
   * Cell 17 (R10-3/P16 binary arm): a FOUND entry that IS the
   * canonical classfile is not a shadow — the site lives in the
   * canonical package. Route-observable reachability is the RED
   * probe; the seam pin is the fallback (the T-3 withdrawal
   * precedent).
   */
  @Test
  void canonicalBinaryIdentityIsNotAShadow() throws IOException {
    Path root = root("canonical-identity");
    Path classes = temp.resolve("canonical-identity/classes");
    Files.createDirectories(classes.resolve("jakarta/ws/rs"));
    Files.writeString(classes.resolve("jakarta/ws/rs/Path.class"),
        "stub");
    write(root, "jakarta/ws/rs/Usage.java",
        "package jakarta.ws.rs;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    // Seam pin (the primary, the T-6 flip #321 — PLAN-321 §3's
    // sanctioned inventory): the canonical's own classfile never
    // shadows (P16), the identity exclusion keeps the canonical
    // package's binary supplier from reasoning against itself, and
    // rung 8's PROVEN baseline trusts the wildcard binding (a wrong
    // rung 5 mints SHADOWED here; the T-2 interim pin flipped).
    WildcardBindingResolution.Adjudication adjudication = seam(
        "canonical-identity", root, classes, null, "jakarta.ws.rs");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        adjudication.verdict(),
        "the canonical's OWN classfile is not a shadow (P16) and not"
            + " a supplier reason (the identity exclusion): the"
            + " rung-8 PROVEN baseline trusts the wildcard binding");
    // Route-observable reachability receipt: the conditional pins the
    // TRUSTED output when the harness scans the site; an empty route
    // set is the T-3 recorded harness limitation (registered on the
    // parent #264) — the seam pin above is the load-bearing
    // assertion (this arm is the reachability receipt).
    SemanticCallFacts facts = scan("canonical-identity", root,
        classes, null, null);
    if (!routes(facts, "jakarta.ws.rs.Usage#h").isEmpty()) {
      // The round-5 path pin (the bot's thread 4995032527): the
      // route-observable arm also pins the TRUSTED EXTRACTION —
      // the class /api composed with the wildcard-bound method
      // /items (a consumer dropping /items cannot pass; kept
      // separate from the permitted marker alternatives below).
      assertRoutePaths(facts, "jakarta.ws.rs.Usage#h",
          List.of("/api/items"));
      // The T-6 fold (#321): the PROVEN baseline trusts the
      // wildcard-bound value — no marker (the mirror lane's
      // authoritative answer bypasses the ladder entirely; an
      // empty code is the ladder's own).
      String code = routeAbstentionCode(facts, "jakarta.ws.rs.Usage#h");
      Assertions.assertTrue(
          code.equals("") || code.equals("route_values_mirror_unattributed"),
          "route-observable arm: the PROVEN baseline trusts the"
              + " value with no marker (the ladder's), or the mirror"
              + " lane answers authoritatively; got " + code);
    }
  }

  /**
   * Cell 17b (CodeRabbit round 1 on PR #334): a canonical-only
   * classfile must not stop the scan — the pass continues past the
   * canonical FOUND and a later UNREADABLE entry still contributes
   * its unreadable_binary_lookup reason (the incomplete-scan
   * visibility law; the verdict fails closed either way, but the
   * reason identifies the unreadable input). ORDER A: the canonical
   * classfile in applicationClasses (probed FIRST), the corrupt jar
   * dependency after.
   */
  @Test
  void canonicalClassfileDoesNotStopTheScanClassesFirst() throws IOException {
    Path root = root("canonical-scan-a");
    Path classes = temp.resolve("canonical-scan-a/classes");
    Files.createDirectories(temp.resolve("canonical-scan-a"));
    Files.createDirectories(classes.resolve("jakarta/ws/rs"));
    Files.writeString(classes.resolve("jakarta/ws/rs/Path.class"),
        "stub");
    Path broken = temp.resolve("canonical-scan-a/broken.jar");
    Files.writeString(broken, "not a jar");
    write(root, "jakarta/ws/rs/Usage.java",
        "package jakarta.ws.rs;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    WildcardBindingResolution.Adjudication adjudication = seam(
        "canonical-scan-a", root, classes, List.of(broken),
        "jakarta.ws.rs");
    Assertions.assertEquals(WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the canonical's own classfile is not a shadow; the abstention"
            + " guard answers");
    Assertions.assertTrue(adjudication.reasons().stream().anyMatch(reason ->
            reason.equals("unreadable_binary_lookup:jakarta/ws/rs/Path.class")),
        "the scan continues past the canonical FOUND: the unreadable"
            + " entry's reason rides the marker with the EXACT relative"
            + " path; got " + adjudication.reasons());
  }

  /**
   * Cell 17c (CodeRabbit round 1 on PR #334, ORDER B): the symlink
   * LOOP applicationClasses probed FIRST (UNREADABLE), the canonical
   * classfile in a .zip dependency after — the reason survives the
   * canonical FOUND in either media order.
   */
  @Test
  void canonicalClassfileDoesNotStopTheScanLoopFirst() throws IOException {
    Path root = root("canonical-scan-b");
    Files.createDirectories(temp.resolve("canonical-scan-b"));
    Path loop = temp.resolve("canonical-scan-b/loop");
    Files.createSymbolicLink(loop, temp.resolve("canonical-scan-b/self"));
    Files.createSymbolicLink(temp.resolve("canonical-scan-b/self"), loop);
    Path zip = temp.resolve("canonical-scan-b/deps.zip");
    URI uri = URI.create("jar:" + zip.toUri());
    try (FileSystem zipfs = FileSystems.newFileSystem(
            uri, Map.of("create", "true"))) {
      Files.createDirectories(zipfs.getPath("jakarta/ws/rs"));
      Files.writeString(zipfs.getPath("jakarta/ws/rs/Path.class"),
          "stub");
    }
    write(root, "jakarta/ws/rs/Usage.java",
        "package jakarta.ws.rs;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    WildcardBindingResolution.Adjudication adjudication = seam(
        "canonical-scan-b", root, loop, List.of(zip), "jakarta.ws.rs");
    Assertions.assertEquals(WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict());
    Assertions.assertTrue(adjudication.reasons().stream().anyMatch(reason ->
            reason.equals("unreadable_binary_lookup:jakarta/ws/rs/Path.class")),
        "the canonical FOUND after the UNREADABLE entry does not"
            + " suppress the reason; got " + adjudication.reasons());
  }

  /**
   * Cell 18 (GROUP D, "a hit is a hit"): a rung-5 SHADOWED site under
   * an unhealthy universe stays DEFINITE — no marker, no reasons.
   */
  @Test
  void definiteExitsStayUnmarkedUnderUnhealthyUniverse() throws IOException {
    Path root = root("definite-unhealthy");
    Path classes = temp.resolve("definite-unhealthy/classes");
    Files.createDirectories(classes.resolve("demo"));
    Files.writeString(classes.resolve("demo/Path.class"), "stub");
    write(root, "demo/Usage.java", usage());
    SemanticCallFacts facts = scan("definite-unhealthy", root,
        classes, null, temp.resolve("definite-unhealthy/src/test/java"));
    assertRoutePaths(facts, CALLEE, List.of("/api"));
    Assertions.assertEquals("", routeAbstentionCode(facts, CALLEE),
        "POSITIVE rung-5 hits never degrade — a hit is a hit");
    Assertions.assertEquals("", routeDiagnostics(facts, CALLEE));
  }

  /**
   * Cell 19: the single-type-import arm outranks rung 5 — the import
   * binds regardless of a same-package classfile (JLS 6.4.1).
   */
  @Test
  void singleTypeImportArmIgnoresTheBinaryUniverse() throws IOException {
    Path root = root("arm-vs-binary");
    Path classes = temp.resolve("arm-vs-binary/classes");
    Files.createDirectories(classes.resolve("demo"));
    Files.writeString(classes.resolve("demo/Path.class"), "stub");
    write(root, "demo/Usage.java",
        "package demo;\n"
        + "import jakarta.ws.rs.Path;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET public String h(String r)"
        + " { return r; }\n"
        + "}\n");
    SemanticCallFacts facts =
        scan("arm-vs-binary", root, classes, null, null);
    assertRoutePaths(facts, CALLEE, List.of("/api/items"));
    Assertions.assertEquals("", routeAbstentionCode(facts, CALLEE),
        "the arm's PROVEN exit is import-based: the universe cannot"
            + " shadow it");
    Assertions.assertEquals("", routeDiagnostics(facts, CALLEE));
  }

  // ------------------------------------------------------------------
  // The seam-level cells (20, 21).
  // ------------------------------------------------------------------

  /** Cell 20: the tri-state verdicts at the seam. */
  @Test
  void triStateVerdictsAtTheSeam() throws IOException {
    Path root = root("seam-tri-state");
    write(root, "demo/Usage.java", usage());
    // FOUND ⇒ SHADOWED (definite).
    Path shadowClasses = temp.resolve("seam-tri-state/shadow-classes");
    Files.createDirectories(shadowClasses.resolve("demo"));
    Files.writeString(shadowClasses.resolve("demo/Path.class"), "stub");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("seam-tri-state", root, shadowClasses, null, "demo")
            .verdict(),
        "FOUND ⇒ SHADOWED at the seam");
    // UNREADABLE ⇒ UNPROVABLE with the exact-path reason.
    Files.createDirectories(temp.resolve("seam-tri-state"));
    Path loop = temp.resolve("seam-tri-state/loop");
    Files.createSymbolicLink(loop, temp.resolve("seam-tri-state/self"));
    Files.createSymbolicLink(temp.resolve("seam-tri-state/self"), loop);
    WildcardBindingResolution.Adjudication unreadable = seam(
        "seam-tri-state", root,
        temp.resolve("seam-tri-state/absent-classes"), List.of(loop),
        "demo");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        unreadable.verdict(),
        "no FOUND + any UNREADABLE ⇒ UNPROVABLE at the seam");
    Assertions.assertTrue(unreadable.reasons().stream().anyMatch(
            reason -> reason.equals("unreadable_binary_lookup:demo/Path.class")),
        "the rung reason rides the snapshot; got " + unreadable.reasons());
    // ABSENT ⇒ continue to rung 8 — the PROVEN baseline (the T-6
    // flip, #321), EMPTY reasons.
    Path emptyClasses = temp.resolve("seam-tri-state/empty-classes");
    Files.createDirectories(emptyClasses);
    WildcardBindingResolution.Adjudication absent = seam(
        "seam-tri-state", root, emptyClasses, null, "demo");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        absent.verdict(),
        "all ABSENT ⇒ continue to rung 8: the PROVEN baseline"
            + " trusts the wildcard binding (the T-2 interim-pin"
            + " flip)");
    Assertions.assertTrue(absent.reasons().isEmpty(),
        "the PROVEN baseline carries no reasons; got "
            + absent.reasons());
  }

  /**
   * Cell 21: the health-gate API shapes — the reasons, the
   * enumerability probe matching the walk (R10-10), and the tri-state
   * lookup's deterministic arms.
   */
  @Test
  void healthGateApiShapes() throws IOException {
    Path root = root("health-api");
    write(root, "demo/Usage.java", usage());
    // Healthy: an existing readable classes dir, no dependencies.
    Path classes = temp.resolve("health-api/classes");
    Files.createDirectories(classes);
    WildcardBindingResolution.Adjudication healthy = seam(
        "health-api", root, classes, null, "demo");
    Assertions.assertTrue(healthy.reasons().isEmpty(),
        "a healthy universe collects no health reasons");
    // The corrupt jar: the health input fails, the lookup fails, and
    // the enumerability probe matches the walk (R10-10).
    Path broken = temp.resolve("health-api/broken.jar");
    Files.writeString(broken, "not a jar");
    Assertions.assertEquals(WildcardBinaryLookup.BinaryLookup.UNREADABLE,
        WildcardBinaryLookup.binaryEntryState(broken, "demo/Path.class"),
        "the corrupt archive is UNREADABLE at the ZipFile open");
    Assertions.assertFalse(
        WildcardBinaryLookup.binaryEntryEnumerable(broken),
        "the health-gate probe matches the walk: the corrupt archive"
            + " is not enumerable");
    WildcardBindingResolution.Adjudication unhealthy = seam(
        "health-api", root, temp.resolve("health-api/absent-classes"),
        List.of(broken), "demo");
    Assertions.assertTrue(unhealthy.reasons().stream().anyMatch(
            reason -> reason.startsWith("unreadable_binary_input:")),
        "the unreadable input rides the health reasons; got "
            + unhealthy.reasons());
    // The .zip archive contract and the missing entry's confirmed
    // absence.
    Path zip = temp.resolve("health-api/deps.zip");
    URI uri = URI.create("jar:" + zip.toUri());
    try (FileSystem zipfs = FileSystems.newFileSystem(
            uri, Map.of("create", "true"))) {
      Files.createDirectories(zipfs.getPath("demo"));
      Files.writeString(zipfs.getPath("demo/Path.class"), "stub");
    }
    Assertions.assertEquals(WildcardBinaryLookup.BinaryLookup.FOUND,
        WildcardBinaryLookup.binaryEntryState(zip, "demo/Path.class"),
        "a readable .zip is consulted exactly like a .jar");
    Assertions.assertEquals(WildcardBinaryLookup.BinaryLookup.ABSENT,
        WildcardBinaryLookup.binaryEntryState(zip, "demo/Missing.class"),
        "an enumerable archive without the entry is a confirmed ABSENCE");
    Assertions.assertTrue(
        WildcardBinaryLookup.binaryEntryEnumerable(zip),
        "a readable archive is enumerable");
    // A dangling symlink entry: a confirmed absence through the
    // nearest-existing-ancestor walk.
    Path dangling = temp.resolve("health-api/dangling");
    Files.createSymbolicLink(dangling, temp.resolve("health-api/nope"));
    Assertions.assertEquals(WildcardBinaryLookup.BinaryLookup.ABSENT,
        WildcardBinaryLookup.binaryEntryState(dangling, "demo/Path.class"),
        "a dangling entry under a traversable parent is ABSENT");
    Assertions.assertTrue(
        WildcardBinaryLookup.binaryEntryEnumerable(dangling),
        "a missing entry is declared-absent: enumerable (§1a)");
    // A looping entry: the lookup fails AND the gate's probe matches
    // the walk (R10-10 — an undeterminable entry is not enumerable).
    Path loop = temp.resolve("health-api/loop");
    Files.createSymbolicLink(loop, temp.resolve("health-api/self"));
    Files.createSymbolicLink(temp.resolve("health-api/self"), loop);
    Assertions.assertEquals(WildcardBinaryLookup.BinaryLookup.UNREADABLE,
        WildcardBinaryLookup.binaryEntryState(loop, "demo/Path.class"),
        "the looping entry is undeterminable: the lookup FAILED");
    Assertions.assertFalse(
        WildcardBinaryLookup.binaryEntryEnumerable(loop),
        "the health-gate probe matches the walk: an undeterminable"
            + " entry is not enumerable");
  }
}
