package com.projectlightpath.analysis.java;

import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.write;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Issue #321 — T-6's acceptance cells for the QUALIFIED-spelling
 * head qualification (PLAN-321 §3 Q1-Q8/Q17/Q18): the
 * {@code indexOf('.') >= 0} interim abstain in
 * {@code WildcardBindingUniverse.fullUniverseTypeFileInner} is
 * replaced by the JLS 6.5.2 ladder — the head resolves as a type
 * in scope (the landed simple-spelling rungs, the M2 propagation
 * rule: only {@code noneOf()} proceeds, any abstention
 * terminates), then the TYPE-IMPORT-ON-DEMAND candidates with the
 * accessibility gate (7.5.2, the whole dotted package captured by
 * the tier's own {@code onDemandImportedPackages} view), then the
 * package reading (the {@code resolveDottedResolution} tri-state:
 * duplicates abstain BEFORE any binary consult, R19-1/R21-5; a
 * declared-binary head abstains present-but-unenumerable); the
 * tail walks DIRECT member types positionally. The dotted form is
 * STRUCTURAL: the package verbatim, only nesting joins convert, a
 * literal {@code $} in one identifier never converts (the P18
 * receipt), and the R20-2 reverse collision discriminates
 * positionally — the source-spelling match is the DOTTED FORM
 * ONLY; internal binary-name lookups never route through it.
 *
 * <p>CHANNEL DISCIPLINE: every cell asserts at the
 * {@code fullUniverseTypeFile} SEAM (the {@code TypeResolution}
 * tri-state — hit identity, abstain, or provable none; the seam
 * has NO reason channel, the PLAN-321 §10 R3-1 receipt). The
 * javac ground truth is probed separately (P-q1..P-q12, the
 * pinned 17.0.21.1+2) — never dispositioned by inspection.
 *
 * <p>Every cell is deterministic and fires under any user. Zero
 * edits to existing cells; the PLAN-321 §3 sanctioned inventory
 * is receipted in the GREEN commits.
 */
final class WildcardQualifiedNameResolutionTest {

  @TempDir
  Path temp;

  // ------------------------------------------------------------------
  // The seam harness (the PLAN-346 cell-7/8 pattern).
  // ------------------------------------------------------------------

  private SourceMetadataScanner scanner(String id, Path sourceRoot) {
    return WildcardTestHarness.scanner(id, sourceRoot, temp);
  }

  // ------------------------------------------------------------------
  // Q17bz — the inherited-member head binding (thread 4995385584).
  // ------------------------------------------------------------------

  /**
   * Q17bz (RED): `import p.Child.*` makes the INHERITED Head
   * (declared on p.Parent, which p.Child extends) accessible by
   * simple name. The resolver searched only the declared spelling
   * p.Child.Head, missed, and fell through to the PACKAGE reading —
   * binding Head.Tail to the UNRELATED package Head. The expected
   * resolution: p.Parent.Head.Tail (the inherited path).
   */
  @Test
  void inheritedHeadFromOnDemandImportBindsParent()
      throws IOException {
    Path root = root("q17bz-inherited-head-binding");
    write(root, "p/Parent.java",
        "package p;\n"
            + "public class Parent {\n"
            + "  public static class Head {\n"
            + "    public static class Tail {\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public class Child extends Parent {\n"
            + "}\n");
    write(root, "Head/Tail.java",
        "package Head;\n"
            + "public class Tail {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import p.Child.*;\n"
            + "public class Usage extends Head.Tail {\n"
            + "}\n");
    SourceMetadataScanner scanner =
        scanner("q17bz-inherited-head-binding", root);
    assertEquals("p.Parent$Head$Tail",
        hit(scanner, file(scanner, "demo.Usage"), "demo.Usage",
            "Head.Tail"),
        "the on-demand import supplies the INHERITED Head — the"
            + " resolution binds p.Parent.Head.Tail, never the"
            + " unrelated package Head");
  }

  /**
   * Q17bz-b (control): a DECLARED p.Child.Head wins — the inherited
   * path never hijacks a direct declaration.
   */
  @Test
  void declaredHeadWinsOverInheritedPath() throws IOException {
    Path root = root("q17bz-direct-head-control");
    write(root, "p/Parent.java",
        "package p;\n"
            + "public class Parent {\n"
            + "  public static class Head {\n"
            + "    public static class Tail {\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public class Child extends Parent {\n"
            + "  public static class Head {\n"
            + "    public static class Tail {\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import p.Child.*;\n"
            + "public class Usage extends Head.Tail {\n"
            + "}\n");
    SourceMetadataScanner scanner =
        scanner("q17bz-direct-head-control", root);
    assertEquals("p.Child$Head$Tail",
        hit(scanner, file(scanner, "demo.Usage"), "demo.Usage",
            "Head.Tail"),
        "the DECLARED Head on p.Child wins — the inherited path"
            + " never hijacks a direct declaration");
  }

  /**
   * The recall pass's DEDUP cell (the third recall's HIGH): TWO
   * on-demand imports supplying the SAME inherited member type —
   * `import p.Parent.*;` (the declared side) and `import p.Child.*;`
   * (Child inherits Head from Parent) — resolve the IDENTICAL
   * declaration p.Parent.Head. JLS 6.5.5.1's ambiguity rule fires
   * only on DIFFERENT types; the former candidate join double-counted
   * the same declaration and abstained a legal, unambiguous binding.
   * Must HIT.
   */
  @Test
  void duplicateInheritedCandidateDeduplicatesToHit() throws IOException {
    Path root = root("q17bz-dedup");
    write(root, "p/Parent.java",
        "package p;\n"
            + "public class Parent {\n"
            + "  public static class Head {\n"
            + "    public static class Tail {\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public class Child extends Parent {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import p.Parent.*;\n"
            + "import p.Child.*;\n"
            + "public class Usage extends Head.Tail {\n"
            + "}\n");
    SourceMetadataScanner scanner = scanner("q17bz-dedup", root);
    Assertions.assertEquals("p.Parent$Head$Tail",
        hit(scanner, file(scanner, "demo.Usage"), "demo.Usage",
            "Head.Tail"),
        "both imports supply the SAME declaration — the join dedups"
            + " by (file, declarationStart) and the unique binding"
            + " HITS (pre-fix: the double-count abstained)");
  }

  /**
   * Q17ca (RED, thread 5052243161): a `final interface` direct
   * subinterface of a sealed interface is javac-illegal ("illegal
   * combination of modifiers: interface and final" — probed); the
   * sealed-hierarchy modifier gate accepted Child's final flag and
   * the dotted resolution minted p.Child$Head$Tail over the invalid
   * hierarchy. The gate must be declaration-kind-aware: an interface
   * requires sealed or non-sealed; final stays valid for classes.
   */
  @Test
  void finalInterfaceSubinterfaceAbstains() throws IOException {
    Path root = root("q17ca-final-interface");
    write(root, "p/I.java",
        "package p;\n"
            + "public sealed interface I permits Child {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public final interface Child extends I {\n"
            + "  class Head {\n"
            + "    public static class Tail {\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import p.Child.*;\n"
            + "public class Usage extends Head.Tail {\n"
            + "}\n");
    SourceMetadataScanner scanner =
        scanner("q17ca-final-interface", root);
    abstains(scanner, file(scanner, "demo.Usage"), "demo.Usage",
        "Head.Tail");
  }

  /**
   * Q17ca-b (control, the range-ensemble fold): a legal `final
   * class` subtype of a sealed interface keeps its dotted
   * resolution — the interface-kind narrowing must never reject the
   * CLASS kind's required modifier (a wrong all-kind exclusion would
   * abstain this legal shape).
   */
  @Test
  void finalClassSubinterfaceControlResolves() throws IOException {
    Path root = root("q17ca-final-class-control");
    write(root, "p/I.java",
        "package p;\n"
            + "public sealed interface I permits Child {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public final class Child implements I {\n"
            + "  public static class Head {\n"
            + "    public static class Tail {\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import p.Child.*;\n"
            + "public class Usage extends Head.Tail {\n"
            + "}\n");
    SourceMetadataScanner scanner =
        scanner("q17ca-final-class-control", root);
    assertEquals("p.Child$Head$Tail",
        hit(scanner, file(scanner, "demo.Usage"), "demo.Usage",
            "Head.Tail"),
        "the final CLASS kind keeps its required modifier — the"
            + " narrowing is interface-scoped, never all-kind");
  }

  /**
   * Q17ca-c (the range-ensemble kind-matrix completion): a RECORD
   * prefix implementing a sealed interface — implicitly final (the
   * R351-3 receipts; javac-probed: plain and explicit-final records
   * are legal subtypes) — resolves through the same dotted
   * resolution; the matrix returns TRUE for the record kind instead
   * of requiring an explicit modifier on the class arm.
   */
  @Test
  void recordPrefixImplementsSealedResolves() throws IOException {
    Path root = root("q17ca-record-prefix");
    write(root, "p/I.java",
        "package p;\n"
            + "public sealed interface I permits Rec {\n"
            + "}\n");
    write(root, "p/Rec.java",
        "package p;\n"
            + "public record Rec() implements I {\n"
            + "  public static class Head {\n"
            + "    public static class Tail {\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import p.Rec.*;\n"
            + "public class Usage extends Head.Tail {\n"
            + "}\n");
    SourceMetadataScanner scanner =
        scanner("q17ca-record-prefix", root);
    assertEquals("p.Rec$Head$Tail",
        hit(scanner, file(scanner, "demo.Usage"), "demo.Usage",
            "Head.Tail"),
        "the record kind carries implicit final — the modifier"
            + " requirement is satisfied without an explicit flag");
  }

  /**
   * The recall pass's SIXTH-reader cell (the third recall's MEDIUM):
   * an ESCAPED extends spelling on the prefix — `Child extends
   * \u0046ather` — folds before lexing (parseErrorsInHeader == 0)
   * and read as a clause-less prefix by the textual reader; the
   * inherited-head consult fell to the package reading, which minted
   * the unrelated-package FALSE HIT. The facts-first arm reads the
   * folded clause name; the binding resolves through Father's member
   * — never the package Head.
   */
  @Test
  void escapedExtendsOnPrefixBindsInheritedHead() throws IOException {
    Path root = root("q17bz-escaped-extends");
    write(root, "p/Father.java",
        "package p;\n"
            + "public class Father {\n"
            + "  public static class Head {\n"
            + "    public static class Tail {\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public class Child extends \\u0046ather {\n"
            + "}\n");
    // The unrelated package the package reading would bind.
    write(root, "Head/Tail.java",
        "package Head;\n"
            + "public class Tail {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import p.Child.*;\n"
            + "public class Usage extends Head.Tail {\n"
            + "}\n");
    SourceMetadataScanner scanner = scanner("q17bz-escaped-extends", root);
    Assertions.assertEquals("p.Father$Head$Tail",
        hit(scanner, file(scanner, "demo.Usage"), "demo.Usage",
            "Head.Tail"),
        "the escaped extends spelling folds to Father — the inherited"
            + " head resolves through the facts arm, never the"
            + " unrelated package Head (pre-fix: the textual reader"
            + " saw no clause and the package reading minted"
            + " Head.Tail)");
  }

  /**
   * The round-23 arm-2 gate cell (the validation-run-3 finding): a
   * SPLIT PACKAGE — {@code demo} a walked source package,
   * {@code demo.extra} a real package on the binary media — is legal
   * Java; the arm-2 abstain's javac-error justification ("the
   * spelling resolves nowhere") required the package absent from the
   * BINARY inputs too. The prefix is a GENUINE MISS (continue), so
   * the OTHER import's head still resolves — the old arm-2 abstain
   * terminated the WHOLE resolution (the M2 propagation rule) over a
   * CU javac compiles cleanly. Must HIT via p.Head.Tail.
   */
  @Test
  void splitPackageOnBinaryMediaIsGenuineMiss() throws IOException {
    Path root = root("q17bz-split-package");
    write(root, "p/Head.java",
        "package p;\n"
            + "public class Head {\n"
            + "  public static class Tail {\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import p.*;\n"
            + "import demo.extra.*;\n"
            + "public class Usage extends Head.Tail {\n"
            + "}\n");
    Path media = temp.resolve("q17bz-split-media");
    plantMediaClass(media, "demo.extra", "Marker");
    SourceMetadataScanner scanner =
        binaryScanner("q17bz-split-package", root, media, null);
    assertEquals("p.Head$Tail",
        hit(scanner, file(scanner, "demo.Usage"), "demo.Usage",
            "Head.Tail"),
        "the split-package import is a GENUINE MISS — the p.* head"
            + " still resolves; the old arm-2 abstain terminated the"
            + " whole resolution over legal Java");
  }

  /**
   * The round-24 premise cell (thread 5048582060): the split-package
   * fixture's media package must be JAVAC-REAL — javac marks a
   * package as existing only when its directory holds a class or
   * source file (probe r24-1 against the pinned 17.0.21.1: an EMPTY
   * demo/extra directory javac-errors "package demo.extra does not
   * exist" at exit 1; a planted Marker.class compiles at exit 0; a
   * STUB classfile also satisfies existence, which is why the
   * q4-binary/q5-binary-found sibling fixtures — every one plants a
   * file — never shared this defect). The split-package cell's
   * premise ("a CU javac compiles cleanly") is FALSE against an
   * empty directory; this cell re-establishes it by compiling the
   * fixture's import shape against the fixture's own media.
   */
  @Test
  void splitPackageMediaHoldsJavacRealPackage() throws IOException {
    Path media = temp.resolve("q17bz-split-media");
    plantMediaClass(media, "demo.extra", "Marker");
    Path probe = temp.resolve("q17bz-split-premise");
    java.nio.file.Files.createDirectories(probe.resolve("demo"));
    java.nio.file.Files.writeString(probe.resolve("demo/Premise.java"),
        "package demo;\n"
            + "import demo.extra.*;\n"
            + "class Premise {}\n");
    java.nio.file.Files.createDirectories(probe.resolve("out"));
    int exit = javax.tools.ToolProvider.getSystemJavaCompiler()
        .run(null, null, null,
            "-cp", media.toString(),
            "-d", probe.resolve("out").toString(),
            probe.resolve("demo/Premise.java").toString());
    assertEquals(0, exit,
        "the split-package media must make `import demo.extra.*`"
            + " javac-legal (probe r24-1: an EMPTY directory errors"
            + " 'package demo.extra does not exist')");
  }

  /**
   * The round-24 control premise pin (thread 5048582060): the media
   * control's justification ("the media cannot hold the full
   * spelling — the javac-error premise holds") is pinned against the
   * UNAMBIGUOUS planted form — p/Real.class compiled into the media,
   * so p/ is a javac-real package, and javac STILL errors
   * "package p.Missing does not exist" over `import p.Missing.*`
   * (probe r24-1d: exit 1 in both the empty and planted forms; the
   * planted form removes the empty-dir ambiguity entirely).
   */
  @Test
  void mediaControlPlantedPackageStillJavacErrors() throws IOException {
    Path media = temp.resolve("q17bz-media-control-media");
    plantMediaClass(media, "p", "Real");
    Path probe = temp.resolve("q17bz-media-control-premise");
    java.nio.file.Files.createDirectories(probe.resolve("demo"));
    java.nio.file.Files.writeString(probe.resolve("demo/Premise.java"),
        "package demo;\n"
            + "import p.Missing.*;\n"
            + "class Premise {}\n");
    java.nio.file.Files.createDirectories(probe.resolve("out"));
    int exit = javax.tools.ToolProvider.getSystemJavaCompiler()
        .run(null, null, null,
            "-cp", media.toString(),
            "-d", probe.resolve("out").toString(),
            probe.resolve("demo/Premise.java").toString());
    org.junit.jupiter.api.Assertions.assertNotEquals(0, exit,
        "the planted p/Real.class media still cannot supply"
            + " p.Missing — javac errors the CU");
  }

  /**
   * The Q17bz-c control with the media: the p.Missing shape where p
   * exists in source AND p/ exists on the media (a JAVAC-REAL
   * package since round 24 — p/Real.class planted per thread
   * 5048582060) — but p/Missing/ does NOT. The media cannot hold the
   * full spelling, so the javac-error justification holds and the
   * arm-2 abstain STILL fires.
   */
  @Test
  void unresolvablePrefixWithMediaStillAbstains() throws IOException {
    Path root = root("q17bz-media-control");
    write(root, "p/Real.java",
        "package p;\n"
            + "public class Real {\n"
            + "}\n");
    write(root, "Head/Tail.java",
        "package Head;\n"
            + "public class Tail {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import p.Missing.*;\n"
            + "public class Usage extends Head.Tail {\n"
            + "}\n");
    Path media = temp.resolve("q17bz-media-control-media");
    plantMediaClass(media, "p", "Real");
    SourceMetadataScanner scanner =
        binaryScanner("q17bz-media-control", root, media, null);
    abstains(scanner, file(scanner, "demo.Usage"), "demo.Usage",
        "Head.Tail");
  }

  /**
   * Q17bz-c (control): an UNRESOLVABLE on-demand prefix ABSTAINS —
   * never the package binding over the missing type (javac errors
   * "package Missing does not exist" when the first segment names a
   * real package — the bot's inconclusive rule).
   */
  @Test
  void unresolvableOnDemandPrefixAbstains() throws IOException {
    Path root = root("q17bz-inconclusive-control");
    // The p package EXISTS (the bot's fixture shape) — the import
    // `p.Missing.*` names a real package's missing member: javac
    // errors the CU ("package Missing does not exist"), the
    // error-typed shape — ABSTAIN, never the package binding.
    write(root, "p/Real.java",
        "package p;\n"
            + "public class Real {\n"
            + "}\n");
    write(root, "Head/Tail.java",
        "package Head;\n"
            + "public class Tail {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import p.Missing.*;\n"
            + "public class Usage extends Head.Tail {\n"
            + "}\n");
    SourceMetadataScanner scanner =
        scanner("q17bz-inconclusive-control", root);
    abstains(scanner, file(scanner, "demo.Usage"), "demo.Usage",
        "Head.Tail");
  }

  /** The scanner with planted binary inputs (the T-2 seam pattern). */
  private SourceMetadataScanner binaryScanner(
      String id, Path sourceRoot, Path applicationClasses,
      List<Path> dependencies) {
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id(id + "-seam")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("wildcard-321-seam")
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
    return new SourceMetadataScanner(builder.build());
  }

  private SourceMetadataScannerState.SourceFile file(
      SourceMetadataScanner scanner, String owner) {
    return scanner.sourceFile(owner).orElseThrow();
  }

  private Path root(String name) {
    return temp.resolve(name + "/src/main/java");
  }

  /**
   * Plants a JAVAC-REAL classfile into {@code media}: javac compiles
   * a one-line class with {@code -d} pointing into the media, so the
   * package directory holds a compiled class and an on-demand import
   * of it is legal Java (probe r24-1 — javac marks a package as
   * existing only when its directory holds a class or source file; an
   * empty directory does not establish the import's legality).
   */
  private void plantMediaClass(Path media, String packageName,
      String className) throws IOException {
    Path src = temp.resolve(
        "plant-" + packageName.replace('.', '-') + "-" + className);
    Path dir = src.resolve(packageName.replace('.', '/'));
    Files.createDirectories(dir);
    Files.writeString(dir.resolve(className + ".java"),
        "package " + packageName + ";\n"
            + "class " + className + " {}\n");
    int exit = javax.tools.ToolProvider.getSystemJavaCompiler()
        .run(null, null, null,
            "-d", media.toString(),
            dir.resolve(className + ".java").toString());
    assertEquals(0, exit, "the planted media class must compile");
  }

  /** The HIT assertion: the resolution's declared identity. */
  private static String hit(SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file, String level,
      String spelling) {
    WildcardBindingUniverse.TypeResolution resolution =
        WildcardBindingUniverse.fullUniverseTypeFile(
            scanner, file, level, spelling);
    Assertions.assertFalse(resolution.abstain(),
        "expected a HIT, got the abstention, for level=" + level
            + " spelling=" + spelling);
    Assertions.assertNotNull(resolution.resolved(),
        "expected a HIT, got noneOf, for level=" + level
            + " spelling=" + spelling);
    return resolution.resolved().declaredName();
  }

  /** The ABSTAIN assertion (fail-closed, never a fabricated binding). */
  private static void abstains(SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file, String level,
      String spelling) {
    WildcardBindingUniverse.TypeResolution resolution =
        WildcardBindingUniverse.fullUniverseTypeFile(
            scanner, file, level, spelling);
    Assertions.assertTrue(resolution.abstain(),
        "expected the ABSTENTION, got " + (resolution.resolved() != null
            ? "the hit " + resolution.resolved().declaredName()
                : "noneOf")
            + ", for level=" + level + " spelling=" + spelling);
  }

  /** The provable-MISS assertion (healthy universe, the R3-1 seam pin). */
  private static void none(SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file, String level,
      String spelling) {
    WildcardBindingUniverse.TypeResolution resolution =
        WildcardBindingUniverse.fullUniverseTypeFile(
            scanner, file, level, spelling);
    Assertions.assertFalse(resolution.abstain(),
        "expected the provable miss, got the abstention, for level="
            + level + " spelling=" + spelling);
    Assertions.assertNull(resolution.resolved(),
        "expected the provable miss, got a hit, for level="
            + level + " spelling=" + spelling);
  }

  // ------------------------------------------------------------------
  // Q1 — the imported-qualifier pair.
  // ------------------------------------------------------------------

  /**
   * Q1a (RED on main): the head via a single-type import, the tail a
   * direct member — the HIT pins the tail's `$`-form identity
   * (javac binds other/Outer$Base, P-q1).
   */
  @Test
  void importedQualifierPairHeadResolves() throws IOException {
    Path root = root("q1-single-type");
    write(root, "other/Outer.java",
        "package other;\n"
            + "public class Outer {\n"
            + "  public static class Base {\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import other.Outer;\n"
            + "public class Usage extends Outer.Base {\n"
            + "}\n");
    SourceMetadataScanner scanner = scanner("q1-single-type", root);
    Assertions.assertEquals("other.Outer$Base",
        hit(scanner, file(scanner, "demo.Usage"), "demo.Usage",
            "Outer.Base"),
        "the single-type-import head resolves and the tail walks the"
            + " direct member — the `$`-form identity (P-q1)");
  }

  /**
   * Q1b (RED on main): the head via a single-STATIC TYPE import (the
   * T-5 kind consult feeding the head, P-k5's family).
   */
  @Test
  void singleStaticTypeImportHead() throws IOException {
    Path root = root("q1-static-type");
    write(root, "other/Holder.java",
        "package other;\n"
            + "public class Holder {\n"
            + "  public static class Outer {\n"
            + "    public static class Base {\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import static other.Holder.Outer;\n"
            + "public class Usage extends Outer.Base {\n"
            + "}\n");
    SourceMetadataScanner scanner = scanner("q1-static-type", root);
    Assertions.assertEquals("other.Holder$Outer$Base",
        hit(scanner, file(scanner, "demo.Usage"), "demo.Usage",
            "Outer.Base"),
        "the single-static TYPE import head resolves above the"
            + " same-package decoy (P-k5) and the tail walks");
  }

  // ------------------------------------------------------------------
  // Q2 — the lexical/same-CU head family.
  // ------------------------------------------------------------------

  /** Q2a (RED on main): the head as an enclosing-level member type. */
  @Test
  void lexicalHeadMemberResolves() throws IOException {
    Path root = root("q2-lexical");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "public class Usage {\n"
            + "  public static class Outer {\n"
            + "    public static class Base {\n"
            + "    }\n"
            + "  }\n"
            + "  public class In extends Outer.Base {\n"
            + "  }\n"
            + "}\n");
    SourceMetadataScanner scanner = scanner("q2-lexical", root);
    Assertions.assertEquals("demo.Usage$Outer$Base",
        hit(scanner, file(scanner, "demo.Usage$In"), "demo.Usage$In",
            "Outer.Base"),
        "the enclosing level's member type head resolves through the"
            + " lexical rung and the tail walks");
  }

  /** Q2b (RED on main): the head as a same-CU top-level type (#346). */
  @Test
  void sameCompilationUnitHeadResolves() throws IOException {
    Path root = root("q2-samecu");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "public class Usage extends Outer.Base {\n"
            + "}\n"
            + "class Outer {\n"
            + "  public static class Base {\n"
            + "  }\n"
            + "}\n");
    SourceMetadataScanner scanner = scanner("q2-samecu", root);
    Assertions.assertEquals("demo.Outer$Base",
        hit(scanner, file(scanner, "demo.Usage"), "demo.Usage",
            "Outer.Base"),
        "the same-CU top-level head resolves (#346 rung) and the"
            + " tail walks");
  }

  /**
   * Q2c (pin): a BLOCK-LOCAL head shadows the candidates below the
   * inner level — the lexical abstention carries into the qualified
   * path (never a package-reading fallback over the shadow). The
   * occurrence level is the LOCAL-class render (the #349 CR-r3
   * shape).
   */
  @Test
  void blockLocalHeadAbstains() throws IOException {
    Path root = root("q2-block-local");
    write(root, "other/Outer.java",
        "package other;\n"
            + "public class Outer {\n"
            + "  public static class Base {\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import other.Outer;\n"
            + "public class Usage {\n"
            + "  void m() {\n"
            + "    class Outer {\n"
            + "    }\n"
            + "    class L {\n"
            + "      class In extends Outer.Base {\n"
            + "      }\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    SourceMetadataScanner scanner = scanner("q2-block-local", root);
    abstains(scanner, file(scanner, "demo.Usage"), "demo.Usage$1L$In",
        "Outer.Base");
  }

  /**
   * Q2d (RED on main): the head as an INHERITED member of an
   * enclosing level (the m9 interaction cell — the lexical rung's
   * single-level inherited consult feeding the qualification).
   */
  @Test
  void inheritedHeadResolves() throws IOException {
    Path root = root("q2-inherited");
    write(root, "demo/Sup.java",
        "package demo;\n"
            + "public class Sup {\n"
            + "  public static class Outer {\n"
            + "    public static class Base {\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "public class Usage extends Sup {\n"
            + "  public class In extends Outer.Base {\n"
            + "  }\n"
            + "}\n");
    SourceMetadataScanner scanner = scanner("q2-inherited", root);
    Assertions.assertEquals("demo.Sup$Outer$Base",
        hit(scanner, file(scanner, "demo.Usage$In"), "demo.Usage$In",
            "Outer.Base"),
        "the enclosing level's INHERITED member head resolves"
            + " (single-level walk) and the tail walks");
  }

  // ------------------------------------------------------------------
  // Q3 — the same-package head family.
  // ------------------------------------------------------------------

  /** Q3a (RED on main): the unique same-package head. */
  @Test
  void samePackageHeadUnique() throws IOException {
    Path root = root("q3-unique");
    write(root, "demo/Outer.java",
        "package demo;\n"
            + "public class Outer {\n"
            + "  public static class Base {\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "public class Usage extends Outer.Base {\n"
            + "}\n");
    SourceMetadataScanner scanner = scanner("q3-unique", root);
    Assertions.assertEquals("demo.Outer$Base",
        hit(scanner, file(scanner, "demo.Usage"), "demo.Usage",
            "Outer.Base"),
        "the unique same-package head resolves (R11-2 count) and the"
            + " tail walks");
  }

  /**
   * Q3b (pin): TWO same-package heads in different files — the javac
   * ambiguity abstains BEFORE the tail walk (the R11-2 count
   * discipline carried into the qualified path).
   */
  @Test
  void samePackageHeadAmbiguityAbstains() throws IOException {
    Path root = root("q3-ambiguity");
    write(root, "demo/Outer.java",
        "package demo;\n"
            + "public class Outer {\n"
            + "  public static class Base {\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Second.java",
        "package demo;\n"
            + "public class Outer {\n"
            + "  public static class Base {\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "public class Usage extends Outer.Base {\n"
            + "}\n");
    SourceMetadataScanner scanner = scanner("q3-ambiguity", root);
    abstains(scanner, file(scanner, "demo.Usage"), "demo.Usage",
        "Outer.Base");
  }

  // ------------------------------------------------------------------
  // Q3-cr5 — the round-5 health-gate family (the bot's thread
  // 4995032514): the (a) head consult's same-package-unique mint is
  // UNIQUENESS-DEPENDENT — under an unhealthy declared universe (a
  // declared-but-missing source root can hide the duplicate
  // namesake) the qualified spelling ABSTAINS, never a definite
  // tail-walked HIT; the import-based definite exits, the same-CU
  // mint, and the healthy universe keep the HIT (PLAN-321 §21.1).
  // ------------------------------------------------------------------

  /**
   * The scanner over a DECLARED-BUT-MISSING source root (the
   * SameCU-test r2b fixture pattern): the walk records a missing
   * declared root — the unhealthy universe.
   */
  private SourceMetadataScanner unhealthyScanner(
      String id, Path sourceRoot) {
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id(id + "-seam")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("wildcard-321-seam")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve(id + "/absent-classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot,
            AnalysisContext.Scope.PRODUCTION, true)
        .sourceRoot("src/declared/java",
            temp.resolve(id + "/absent-root"),
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"));
    return new SourceMetadataScanner(builder.build());
  }

  /**
   * Q3e (RED, the bot's exact trigger): the unique same-package
   * qualified head under the unhealthy universe — the missing
   * declared root can hide a duplicate namesake, so the
   * count-based mint is unprovable ⇒ ABSTAIN, never the definite
   * tail-walked HIT (the M-2 propagation rule carried into the
   * (a) head stage).
   */
  @Test
  void qualifiedSamePackageHeadUnhealthyAbstains() throws IOException {
    Path root = root("q3-unhealthy");
    write(root, "demo/Outer.java",
        "package demo;\n"
            + "public class Outer {\n"
            + "  public static class Base {\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "public class Usage extends Outer.Base {\n"
            + "}\n");
    SourceMetadataScanner scanner = unhealthyScanner("q3-unhealthy", root);
    abstains(scanner, file(scanner, "demo.Usage"), "demo.Usage",
        "Outer.Base");
  }

  /**
   * Q3f (control, the bot's "a healthy, unique demo.Outer must
   * still resolve"): the same fixture under the HEALTHY universe —
   * the same builder shape minus the missing declared root.
   */
  @Test
  void qualifiedSamePackageHeadHealthyControl() throws IOException {
    Path root = root("q3-healthy-control");
    write(root, "demo/Outer.java",
        "package demo;\n"
            + "public class Outer {\n"
            + "  public static class Base {\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "public class Usage extends Outer.Base {\n"
            + "}\n");
    SourceMetadataScanner scanner = scanner("q3-healthy-control", root);
    Assertions.assertEquals("demo.Outer$Base",
        hit(scanner, file(scanner, "demo.Usage"), "demo.Usage",
            "Outer.Base"),
        "the healthy, unique same-package head still resolves");
  }

  /**
   * Q3g (control, the bot's "preserve import-based definite
   * exits"): the single-type import of the head keeps the HIT under
   * the unhealthy universe — the import rung mints it (JLS 6.4.1,
   * ahead of the same-package rung), the uniqueness gate never
   * fires.
   */
  @Test
  void qualifiedImportHeadUnhealthyStaysDefinite() throws IOException {
    Path root = root("q3-import-unhealthy");
    write(root, "demo/Outer.java",
        "package demo;\n"
            + "public class Outer {\n"
            + "  public static class Base {\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import demo.Outer;\n"
            + "public class Usage extends Outer.Base {\n"
            + "}\n");
    SourceMetadataScanner scanner = unhealthyScanner("q3-import-unhealthy", root);
    Assertions.assertEquals("demo.Outer$Base",
        hit(scanner, file(scanner, "demo.Usage"), "demo.Usage",
            "Outer.Base"),
        "the import-based definite exit is preserved under the"
            + " unhealthy universe (GROUP D)");
  }

  /**
   * Q3h was the plan-review amendment-2 co-existence control; the
   * RED run showed the shape is UNREACHABLE as a HIT at this seam —
   * the #346 same-CU rung's own co-presence guard abstains a
   * same-CU top-level head beside a same-package namesake
   * (fail-closed, more conservative than javac's 6.4.1 same-CU
   * wins). Receipted in PLAN-321 §21.6: the identity
   * discriminator's same-CU protection is therefore vacuously
   * satisfied; its load-bearing halves are pinned by Q3e (the
   * gate), Q3f (the healthy control), and Q3g (the import-based
   * exclusion).
   */

  /**
   * Q4-cr7 (pin, the §23.6 scoping receipt): the (b) candidate
   * loop's noneOf means CONTINUE — `import other.Outer.*;` (a
   * declared type lacking the member) beside `import p2.*;` with
   * `p2.Head` declared is LEGAL Java (the javac probe, exit 0 —
   * p2.Head binds); the site keeps its DEFINITE resolution (the
   * round-7 missing-member gate is scoped to the (c) package
   * reading, where noneOf is trusted as proven absence).
   */
  @Test
  void memberlessTypeOnDemandCandidateKeepsDefinite() throws IOException {
    Path root = root("q4-cr7-scoping");
    write(root, "other/Outer.java",
        "package other;\n"
            + "public class Outer {\n"
            + "}\n");
    write(root, "p2/Head.java",
        "package p2;\n"
            + "public class Head {\n"
            + "  public static class Tail {\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import other.Outer.*;\n"
            + "import p2.*;\n"
            + "public class Usage extends Head.Tail {\n"
            + "}\n");
    SourceMetadataScanner scanner = scanner("q4-cr7-scoping", root);
    Assertions.assertEquals("p2.Head$Tail",
        hit(scanner, file(scanner, "demo.Usage"), "demo.Usage",
            "Head.Tail"),
        "the memberless type-on-demand candidate CONTINUES past the"
            + " noneOf — the missing-member gate never reaches the (b)"
            + " loop (the §23.6 scoping receipt)");
  }

  /**
   * Q3-cr11 (RED, the round-11 thread 5005389859): the PRIVATE
   * head under the render collision — the local L renders
   * `p.Holder$1L` (the first local's ordinal) with a public
   * member X; the top-level `Holder$1L` declares its own PRIVATE
   * X with the nested Base. `import p.Holder$1L.X;` resolves the
   * PRIVATE X (the local is locally-enclosed-excluded), and the
   * accessibility gate must check THAT declaration — the first
   * render match (the public local) is the WRONG one. javac
   * errors the import; the adapter must abstain.
   */
  @Test
  void privateHeadUnderRenderCollisionAbstains() throws IOException {
    Path root = root("q3-private-collision");
    write(root, "p/Holder.java",
        "package p;\n"
            + "public class Holder {\n"
            + "  void m() {\n"
            + "    class L {\n"
            + "      public class X { }\n"
            + "    }\n"
            + "  }\n"
            + "}\n"
            + "class Holder$1L {\n"
            + "  private static class X {\n"
            + "    public static class Base {\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    write(root, "p/Usage.java",
        "package p;\n"
            + "import p.Holder$1L.X;\n"
            + "public class Usage extends X.Base {\n"
            + "}\n");
    SourceMetadataScanner scanner = scanner("q3-private-collision", root);
    abstains(scanner, file(scanner, "p.Usage"), "p.Usage",
        "X.Base");
  }

  // ------------------------------------------------------------------
  // Q3-cr6 — the round-6 (a) head accessibility family (the bot's
  // thread 4996439510): a single-type import of an INACCESSIBLE
  // head is a compile error at the use site (javac ground truth
  // probed: "Hidden is not public in p; cannot be accessed from
  // outside package" — ON THE IMPORT LINE); the (a) head gate
  // applies the same prefixAccessibleToImporter discipline as the
  // (b)/(c) stages before the tail walk (PLAN-321 §22.2).
  // ------------------------------------------------------------------

  /**
   * Q3i (RED): the imported package-private head — javac errors the
   * site; the adapter must ABSTAIN, never tail-walk a definite
   * binding over an inaccessible qualifier.
   */
  @Test
  void importedInaccessibleHeadAbstains() throws IOException {
    Path root = root("q3-import-access");
    write(root, "p/Hidden.java",
        "package p;\n"
            + "class Hidden {\n"
            + "  public static class Base {\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import p.Hidden;\n"
            + "public class Usage extends Hidden.Base {\n"
            + "}\n");
    SourceMetadataScanner scanner = scanner("q3-import-access", root);
    abstains(scanner, file(scanner, "demo.Usage"), "demo.Usage",
        "Hidden.Base");
  }

  /**
   * Q3j (control): the PUBLIC imported head — the javac control's
   * mirror (exit 0) — keeps the definite resolution.
   */
  @Test
  void importedPublicHeadResolves() throws IOException {
    Path root = root("q3-import-public");
    write(root, "p/Hidden.java",
        "package p;\n"
            + "public class Hidden {\n"
            + "  public static class Base {\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import p.Hidden;\n"
            + "public class Usage extends Hidden.Base {\n"
            + "}\n");
    SourceMetadataScanner scanner = scanner("q3-import-public", root);
    Assertions.assertEquals("p.Hidden$Base",
        hit(scanner, file(scanner, "demo.Usage"), "demo.Usage",
            "Hidden.Base"),
        "the accessible imported head resolves (the javac control's"
            + " mirror)");
  }

  /**
   * Q3k was the §22.5 amendment-1 pin cell (the self-nested
   * private head); WITHDRAWN at the GREEN run — the shape never
   * reaches the head gate: the class header is outside its own
   * members' scope (JLS 6.3), the (a) consult returns noneOf, and
   * javac's own reading is "package Hidden does not exist" (the
   * probed ground truth). Receipted in PLAN-321 §22.5.
   */

  // ------------------------------------------------------------------
  // Q4 — the on-demand head family.
  // ------------------------------------------------------------------

  /** Q4a (RED on main): the multi-segment on-demand head. */
  @Test
  void onDemandHeadMultiSegment() throws IOException {
    Path root = root("q4-multi");
    write(root, "a/b/Head.java",
        "package a.b;\n"
            + "public class Head {\n"
            + "  public static class Tail {\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import a.b.*;\n"
            + "public class Usage extends Head.Tail {\n"
            + "}\n");
    SourceMetadataScanner scanner = scanner("q4-multi", root);
    Assertions.assertEquals("a.b.Head$Tail",
        hit(scanner, file(scanner, "demo.Usage"), "demo.Usage",
            "Head.Tail"),
        "the on-demand-imported head (the whole dotted package"
            + " captured) resolves and the tail walks (P-q5)");
  }

  /**
   * Q4b (pin): the PACKAGE-PRIVATE head cross-package — the
   * accessibility gate abstains (javac errors the use, P-q3).
   */
  @Test
  void onDemandHeadPackagePrivateAbstains() throws IOException {
    Path root = root("q4-private");
    write(root, "a/b/Head.java",
        "package a.b;\n"
            + "class Head {\n"
            + "  public static class Tail {\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import a.b.*;\n"
            + "public class Usage extends Head.Tail {\n"
            + "}\n");
    SourceMetadataScanner scanner = scanner("q4-private", root);
    abstains(scanner, file(scanner, "demo.Usage"), "demo.Usage",
        "Head.Tail");
  }

  /**
   * Q4c (pin): the DECLARED-BINARY head — the package resolves, the
   * type exists only as a classfile ⇒ present-but-unenumerable
   * (the tail cannot be walked).
   */
  @Test
  void onDemandHeadBinaryAbstains() throws IOException {
    Path root = root("q4-binary");
    Path classes = temp.resolve("q4-binary/classes");
    Files.createDirectories(classes.resolve("a/b"));
    Files.writeString(classes.resolve("a/b/Head.class"), "stub");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import a.b.*;\n"
            + "public class Usage extends Head.Tail {\n"
            + "}\n");
    SourceMetadataScanner scanner =
        binaryScanner("q4-binary", root, classes, null);
    abstains(scanner, file(scanner, "demo.Usage"), "demo.Usage",
        "Head.Tail");
  }

  /**
   * Q4d (pin): TWO on-demand packages supplying DISTINCT heads —
   * the javac ambiguity abstains (R21-5, before any binary
   * consult).
   */
  @Test
  void onDemandHeadAmbiguousAbstains() throws IOException {
    Path root = root("q4-ambiguous");
    write(root, "a/b/Head.java",
        "package a.b;\n"
            + "public class Head {\n"
            + "  public static class Tail {\n"
            + "  }\n"
            + "}\n");
    write(root, "c/d/Head.java",
        "package c.d;\n"
            + "public class Head {\n"
            + "  public static class Tail {\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import a.b.*;\n"
            + "import c.d.*;\n"
            + "public class Usage extends Head.Tail {\n"
            + "}\n");
    SourceMetadataScanner scanner = scanner("q4-ambiguous", root);
    abstains(scanner, file(scanner, "demo.Usage"), "demo.Usage",
        "Head.Tail");
  }

  /**
   * Q4e (RED, thread 5023297635 — the round-19 direct-head edge
   * validation): the prefix DIRECTLY declares the head, but its own
   * hierarchy edge is INVALID — `p.Child extends p.Base` with a
   * FINAL Base is javac-rejected ("cannot inherit from final
   * Base"); the direct-head hit must ABSTAIN before the (b)
   * candidate stage, never a HIT over the error-typed supplier
   * hierarchy. Was: a clean `p.Child$Head$Tail` hit.
   */
  @Test
  void onDemandHeadDirectOverInvalidEdgeAbstains() throws IOException {
    Path root = root("q4-invalid-edge");
    write(root, "p/Base.java",
        "package p;\n"
            + "public final class Base {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public class Child extends Base {\n"
            + "  public static class Head {\n"
            + "    public static class Tail {\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import p.Child.*;\n"
            + "public class Usage extends Head.Tail {\n"
            + "}\n");
    SourceMetadataScanner scanner = scanner("q4-invalid-edge", root);
    abstains(scanner, file(scanner, "demo.Usage"), "demo.Usage",
        "Head.Tail");
  }

  /**
   * Q18a (pin): the DUPLICATE-ACROSS-FILES head — two files
   * textually declaring the same dotted head inside one on-demand
   * package: the count-exposing consult abstains, never reads the
   * shape as a package miss (the N1 fold).
   */
  @Test
  void onDemandHeadDuplicateAcrossFilesAbstains() throws IOException {
    Path root = root("q4-duplicate");
    write(root, "a/b/Head.java",
        "package a.b;\n"
            + "public class Head {\n"
            + "  public static class Tail {\n"
            + "  }\n"
            + "}\n");
    write(root, "a/b/Second.java",
        "package a.b;\n"
            + "public class Head {\n"
            + "  public static class Tail {\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import a.b.*;\n"
            + "public class Usage extends Head.Tail {\n"
            + "}\n");
    SourceMetadataScanner scanner = scanner("q4-duplicate", root);
    abstains(scanner, file(scanner, "demo.Usage"), "demo.Usage",
        "Head.Tail");
  }

  /**
   * Q18b (pin): the INTERFACE head — the receipted N8 divergence:
   * `resolveSamePackageUnique`'s `compatibleSuperclassKind` pairs
   * the HEAD against the occurrence level, so a legal interface
   * head of a class extends clause ABSTAINS where javac resolves
   * (P-q12 grounds the divergence; the safe direction).
   */
  @Test
  void interfaceHeadKindGateDivergenceAbstains() throws IOException {
    Path root = root("q4-interface");
    write(root, "demo/Head.java",
        "package demo;\n"
            + "public interface Head {\n"
            + "  public class Base {\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "public class Usage extends Head.Base {\n"
            + "}\n");
    SourceMetadataScanner scanner = scanner("q4-interface", root);
    abstains(scanner, file(scanner, "demo.Usage"), "demo.Usage",
        "Head.Base");
  }

  // ------------------------------------------------------------------
  // Q5 — the package reading.
  // ------------------------------------------------------------------

  /** Q5a (RED on main): the package-qualified full spelling. */
  @Test
  void packageReadingResolves() throws IOException {
    Path root = root("q5-package");
    write(root, "other/Outer.java",
        "package other;\n"
            + "public class Outer {\n"
            + "  public static class Base {\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "public class Usage extends other.Outer.Base {\n"
            + "}\n");
    SourceMetadataScanner scanner = scanner("q5-package", root);
    Assertions.assertEquals("other.Outer$Base",
        hit(scanner, file(scanner, "demo.Usage"), "demo.Usage",
            "other.Outer.Base"),
        "the package reading resolves the full dotted spelling"
            + " (`resolveDottedResolution`, the `$`-form discipline)");
  }

  /**
   * Q5d (RED, the round-7 thread 5001444511's sibling thread
   * 5001444513): a MISSING MEMBER of a RESOLVED type prefix —
   * `other.Outer` is a declared type, `other.Outer.Missing` has
   * no declaration; javac ground truth (probed): "cannot find
   * symbol" at the extends site (a member-miss, JLS 6.5 — never
   * a package miss, whose oracle is "package ... does not
   * exist"). The adapter must ABSTAIN, never mint the noneOf
   * provable absence the M2 callers trust (PLAN-321 §23.2).
   */
  @Test
  void missingMemberOfResolvedPrefixAbstains() throws IOException {
    Path root = root("q5-missing-member");
    write(root, "other/Outer.java",
        "package other;\n"
            + "public class Outer {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "public class Usage extends other.Outer.Missing {\n"
            + "}\n");
    SourceMetadataScanner scanner = scanner("q5-missing-member", root);
    abstains(scanner, file(scanner, "demo.Usage"), "demo.Usage",
        "other.Outer.Missing");
  }

  /**
   * R12-cr12 (RED, the round-12 thread 5008593755): the
   * blank-package gate at the (b) ON-DEMAND candidate stage —
   * the unnamed-package `a` renders the dotted form `a.Head`,
   * masquerading as a package-qualified candidate under
   * `import a.*;`; javac errors the import line ("package a does
   * not exist" — the R1-8 oracle) and the adapter must abstain,
   * never mint the definite tail-walked HIT. The sibling of
   * {@link #blankPackageMatchInvisibleFromPackagedCu} (the (c)
   * shape).
   */
  @Test
  void blankPackageOnDemandCandidateAbstains() throws IOException {
    Path root = root("r12-blank-on-demand");
    write(root, "a.java",
        "public class a {\n"
            + "  public static class Head {\n"
            + "    public static class Tail {\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import a.*;\n"
            + "public class Usage extends Head.Tail {\n"
            + "}\n");
    SourceMetadataScanner scanner = scanner("r12-blank-on-demand", root);
    abstains(scanner, file(scanner, "demo.Usage"), "demo.Usage",
        "Head.Tail");
  }

  /**
   * R12.5a (RED, the §28.5 strengthening): the BLANK-OCCURRENCE
   * mirror — `import a.*;` is illegal from ANY occurrence package
   * (javac 17.0.21.1+2: "package a does not exist", exit 1, from a
   * default-package CU too — an on-demand import can never legally
   * name an unnamed-package type); the strengthened (b) gate
   * abstains UNCONDITIONALLY on a blank-package candidate.
   */
  @Test
  void blankPackageOnDemandFromDefaultOccurrenceAbstains()
      throws IOException {
    Path root = root("r125-blank-default-occurrence");
    write(root, "a.java",
        "public class a {\n"
            + "  public static class Head {\n"
            + "    public static class Tail {\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    write(root, "Usage.java",
        "import a.*;\n"
            + "public class Usage extends Head.Tail {\n"
            + "}\n");
    SourceMetadataScanner scanner =
        scanner("r125-blank-default-occurrence", root);
    abstains(scanner, file(scanner, "Usage"), "Usage",
        "Head.Tail");
  }

  /**
   * R12.5b (pin, the bot's dotted-prefix shape): `import
   * Outer.Inner.*;` naming an unnamed-package type — the prefix
   * resolution finds the member, the (b) candidate consult reaches
   * the blank-package candidate, and the strengthened gate
   * abstains (the same javac oracle: the import line errors).
   */
  @Test
  void blankPackageDottedPrefixOnDemandAbstains() throws IOException {
    Path root = root("r125-blank-dotted-prefix");
    write(root, "Outer.java",
        "public class Outer {\n"
            + "  public static class Inner {\n"
            + "    public static class Head {\n"
            + "      public static class Tail {\n"
            + "      }\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import Outer.Inner.*;\n"
            + "public class Usage extends Head.Tail {\n"
            + "}\n");
    SourceMetadataScanner scanner =
        scanner("r125-blank-dotted-prefix", root);
    abstains(scanner, file(scanner, "demo.Usage"), "demo.Usage",
        "Head.Tail");
  }

  /**
   * Q5c (RED, the round-6 thread 4996439511): the DUPLICATE
   * INTERMEDIATE QUALIFIER — two sources declaring `other.Outer`,
   * one carrying the nested `Base`; the full-spelling match is
   * unique (only one renders `other.Outer.Base`) but the site is
   * javac-error-typed ("duplicate class: p.Outer" — the probed
   * ground truth); the type-bearing-prefix consult abstains before
   * the leaf is accepted (PLAN-321 §22.3). Q5a is the unique-prefix
   * control.
   */
  @Test
  void duplicatePrefixPackageReadingAbstains() throws IOException {
    Path root = root("q5-duplicate-prefix");
    write(root, "other/Outer.java",
        "package other;\n"
            + "public class Outer {\n"
            + "  public static class Base {\n"
            + "  }\n"
            + "}\n");
    write(root, "other/Second.java",
        "package other;\n"
            + "class Outer {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "public class Usage extends other.Outer.Base {\n"
            + "}\n");
    SourceMetadataScanner scanner = scanner("q5-duplicate-prefix", root);
    abstains(scanner, file(scanner, "demo.Usage"), "demo.Usage",
        "other.Outer.Base");
  }

  /**
   * Q5b (pin): the duplicate FULL spelling — two declarations
   * rendering the same dotted form abstain (R19-1) BEFORE any
   * binary consult.
   */
  @Test
  void duplicateFullSpellingAbstains() throws IOException {
    Path root = root("q5-duplicate");
    write(root, "other/Outer.java",
        "package other;\n"
            + "public class Outer {\n"
            + "  public static class Base {\n"
            + "  }\n"
            + "}\n");
    write(root, "other/Second.java",
        "package other;\n"
            + "public class Outer {\n"
            + "  public static class Base {\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "public class Usage extends other.Outer.Base {\n"
            + "}\n");
    SourceMetadataScanner scanner = scanner("q5-duplicate", root);
    abstains(scanner, file(scanner, "demo.Usage"), "demo.Usage",
        "other.Outer.Base");
  }

  /**
   * Q18c (pin): the R3-1 SEAM ordering pin — the duplicate full
   * spelling under a HEALTHY universe with the binary provably
   * ABSENT answers the ABSTENTION where the conflating
   * implementation (duplicates ⇒ miss ⇒ binary ABSENT ⇒
   * {@code noneOf()}) would answer the provable miss: the
   * abstain-vs-none discrimination that exists at the seam.
   */
  @Test
  void duplicateFullSpellingAbstainsBeforeBinaryLookup() throws IOException {
    Path root = root("q5-ordering");
    Path classes = temp.resolve("q5-ordering/absent-classes");
    write(root, "other/Outer.java",
        "package other;\n"
            + "public class Outer {\n"
            + "  public static class Base {\n"
            + "  }\n"
            + "}\n");
    write(root, "other/Second.java",
        "package other;\n"
            + "public class Outer {\n"
            + "  public static class Base {\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "public class Usage extends other.Outer.Base {\n"
            + "}\n");
    SourceMetadataScanner scanner =
        binaryScanner("q5-ordering", root, classes, null);
    WildcardBindingUniverse.TypeResolution resolution =
        WildcardBindingUniverse.fullUniverseTypeFile(
            scanner, file(scanner, "demo.Usage"), "demo.Usage",
            "other.Outer.Base");
    Assertions.assertTrue(resolution.abstain(),
        "the duplicate abstains BEFORE the binary consult — the"
            + " conflating implementation answers noneOf here"
            + " (the R3-1 seam pin)");
    Assertions.assertNull(resolution.resolved());
  }

  /**
   * Q5c (pin): the BINARY-FOUND full spelling — a top-level
   * classfile matching the package reading's type portion abstains
   * present-but-unenumerable.
   */
  @Test
  void packageReadingBinaryFoundAbstains() throws IOException {
    Path root = root("q5-binary-found");
    Path classes = temp.resolve("q5-binary-found/classes");
    Files.createDirectories(classes.resolve("other"));
    Files.writeString(classes.resolve("other/Remote.class"), "stub");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "public class Usage extends other.Remote {\n"
            + "}\n");
    SourceMetadataScanner scanner =
        binaryScanner("q5-binary-found", root, classes, null);
    abstains(scanner, file(scanner, "demo.Usage"), "demo.Usage",
        "other.Remote");
  }

  /**
   * Q5d (pin): the UNREADABLE binary probe — a broken declared
   * archive abstains (R10-7 — never prove over an unreadable
   * lookup).
   */
  @Test
  void packageReadingBinaryUnreadableAbstains() throws IOException {
    Path root = root("q5-unreadable");
    Files.createDirectories(temp.resolve("q5-unreadable"));
    Path broken = temp.resolve("q5-unreadable/broken.jar");
    Files.writeString(broken, "not a jar");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "public class Usage extends other.Remote {\n"
            + "}\n");
    SourceMetadataScanner scanner =
        binaryScanner("q5-unreadable", root,
            temp.resolve("q5-unreadable/absent-classes"),
            List.of(broken));
    abstains(scanner, file(scanner, "demo.Usage"), "demo.Usage",
        "other.Remote");
  }

  /**
   * Q5e (RED on main): the provable MISS — a healthy universe, the
   * binary confirmed ABSENT: the miss is provable ({@code noneOf()},
   * the M-2 analog; asserted at the SEAM per the i13 fold).
   */
  @Test
  void packageReadingAbsentHealthyNone() throws IOException {
    Path root = root("q5-absent");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "public class Usage extends other.Remote {\n"
            + "}\n");
    SourceMetadataScanner scanner = scanner("q5-absent", root);
    none(scanner, file(scanner, "demo.Usage"), "demo.Usage",
        "other.Remote");
  }

  /**
   * Q5f (pin): the miss on an UNHEALTHY universe — a missing
   * declared root can hide a declaration, so the miss is not
   * provable and the resolution abstains (the M-2 discipline's
   * package-reading arm).
   */
  @Test
  void packageReadingAbsentUnhealthyAbstains() throws IOException {
    Path root = root("q5-unhealthy");
    Files.createDirectories(temp.resolve("q5-unhealthy"));
    Path broken = temp.resolve("q5-unhealthy/broken.jar");
    Files.writeString(broken, "not a jar");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "public class Usage extends other.Remote {\n"
            + "}\n");
    SourceMetadataScanner scanner =
        binaryScanner("q5-unhealthy", root,
            temp.resolve("q5-unhealthy/absent-classes"),
            List.of(broken));
    abstains(scanner, file(scanner, "demo.Usage"), "demo.Usage",
        "other.Remote");
  }

  /**
   * Q5g (pin, the M2 propagation rule): a HEAD whose (a) consult
   * ABSTAINS (the N8 interface-head divergence) while the package
   * reading WOULD hit — the whole resolution ABSTAINS, never a
   * package-reading HIT over an abstaining head.
   */
  @Test
  void headAbstainShortCircuitsPackageReading() throws IOException {
    Path root = root("q5-shortcircuit");
    write(root, "demo/Head.java",
        "package demo;\n"
            + "public interface Head {\n"
            + "  public class Base {\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "public class Usage extends Head.Base {\n"
            + "}\n");
    SourceMetadataScanner scanner = scanner("q5-shortcircuit", root);
    abstains(scanner, file(scanner, "demo.Usage"), "demo.Usage",
        "Head.Base");
  }

  /**
   * Q5h (pin, the implementation-review MAJOR-3 fold): the
   * HEAD-AS-TYPE binary reading — a default-package binary
   * `Outer.class` with the spelling `Outer.Tail` (no declared
   * Outer anywhere, no on-demand import): the k=0 split probe
   * finds the classfile and the resolution ABSTAINS
   * present-but-unenumerable (the pre-fix probe set started at
   * k=1 and minted a false provable miss — the cell pins the
   * closed channel).
   */
  @Test
  void packageReadingBinaryNestedHeadAbstains() throws IOException {
    Path root = root("q5-nested-binary");
    Path classes = temp.resolve("q5-nested-binary/classes");
    Files.createDirectories(classes);
    Files.writeString(classes.resolve("Outer.class"), "stub");
    write(root, "Usage.java",
        "class Usage extends Outer.Tail {\n"
            + "}\n");
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id("q5-nested-binary-seam")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("wildcard-321-seam")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", root,
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"));
    SourceMetadataScanner scanner = new SourceMetadataScanner(
        builder.build());
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("Usage").orElseThrow();
    WildcardBindingUniverse.TypeResolution resolution =
        WildcardBindingUniverse.fullUniverseTypeFile(
            scanner, file, "Usage", "Outer.Tail");
    Assertions.assertTrue(resolution.abstain(),
        "the head-as-type binary reading abstains"
            + " present-but-unenumerable — never a provable miss"
            + " over a classfile the tail cannot walk");
    Assertions.assertNull(resolution.resolved());
  }

  /**
   * Q19a (RED, the fresh-eyes MAJOR-2 fold): a DECLARED on-demand
   * head beside a BINARY on-demand head in another package — javac
   * is ambiguous ("reference to Outer is ambiguous — both class
   * b.Outer in b and class a.Outer in a match", the reviewer's
   * pinned-JDK probe) ⇒ the adapter must ABSTAIN, never tail-walk
   * the declared side into a HIT on an error-typed site.
   */
  @Test
  void onDemandBinaryHeadAmbiguityAbstains() throws IOException {
    Path root = root("q19-binary-ambiguity");
    write(root, "a/Outer.java",
        "package a;\n"
            + "public class Outer {\n"
            + "  public static class Inner {\n"
            + "  }\n"
            + "}\n");
    Path classes = temp.resolve("q19-binary-ambiguity/classes");
    Files.createDirectories(classes.resolve("b"));
    Files.writeString(classes.resolve("b/Outer.class"), "stub");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import a.*;\n"
            + "import b.*;\n"
            + "public class Usage extends Outer.Inner {\n"
            + "}\n");
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id("q19-binary-ambiguity-seam")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("wildcard-321-seam")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", root,
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"));
    SourceMetadataScanner scanner = new SourceMetadataScanner(
        builder.build());
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Usage").orElseThrow();
    WildcardBindingUniverse.TypeResolution resolution =
        WildcardBindingUniverse.fullUniverseTypeFile(
            scanner, file, "demo.Usage", "Outer.Inner");
    Assertions.assertTrue(resolution.abstain(),
        "a declared candidate never bypasses the OTHER packages'"
            + " binary probes — javac is ambiguous on the mixed"
            + " shape, the adapter abstains");
    Assertions.assertNull(resolution.resolved());
  }

  /**
   * Q19b (RED, the fresh-eyes MAJOR-3 fold): a STATIC-ON-DEMAND
   * base supplying the head (`import static q.X.*;` with X
   * declaring `Outer.Inner`) — javac binds the static member type
   * (the reviewer's probe: exit 0, `q.X.Outer$Inner`); the adapter
   * ABSTAINS at this tier (the over-abstention receipted in §6 —
   * never a package-reading HIT over the static supplier).
   */
  @Test
  void staticOnDemandHeadSupplierAbstains() throws IOException {
    Path root = root("q19-static-head");
    write(root, "q/X.java",
        "package q;\n"
            + "public class X {\n"
            + "  public static class Outer {\n"
            + "    public static class Inner {\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    // The decoy: a default-package Outer.Inner the package reading
    // would fabricate a HIT on (javac: default-package types are
    // invisible from a packaged CU — the reviewer's probe).
    write(root, "Decoy.java",
        "public class Outer {\n"
            + "  public static class Inner {\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import static q.X.*;\n"
            + "public class Usage extends Outer.Inner {\n"
            + "}\n");
    SourceMetadataScanner scanner = WildcardTestHarness.scanner(
        "q19-static-head", root, temp);
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Usage").orElseThrow();
    WildcardBindingUniverse.TypeResolution resolution =
        WildcardBindingUniverse.fullUniverseTypeFile(
            scanner, file, "demo.Usage", "Outer.Inner");
    Assertions.assertTrue(resolution.abstain(),
        "a static-on-demand base supplying the head blocks the"
            + " package reading — javac binds the static member"
            + " type; the adapter abstains (never the decoy HIT)");
    Assertions.assertNull(resolution.resolved());
  }

  /**
   * Q19c (RED, the fresh-eyes MAJOR-4 fold): the count-based HIT
   * arms consult the health gate (the M-2 asymmetry closed): a
   * package-reading HIT under an UNHEALTHY declared universe (a
   * missing declared root can hide the duplicate that would
   * abstain) degrades to the abstention.
   */
  @Test
  void qualifiedHitHealthGateAbstains() throws IOException {
    Path root = root("q19-health-gate");
    write(root, "other/Outer.java",
        "package other;\n"
            + "public class Outer {\n"
            + "  public static class Base {\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "public class Usage extends other.Outer.Base {\n"
            + "}\n");
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id("q19-health-gate-seam")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("wildcard-321-seam")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("q19-health-gate/absent-classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", root,
            AnalysisContext.Scope.PRODUCTION, true)
        .sourceRoot("src/test/java",
            temp.resolve("q19-health-gate/absent-declared-root"),
            AnalysisContext.Scope.TEST, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"));
    SourceMetadataScanner scanner = new SourceMetadataScanner(
        builder.build());
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Usage").orElseThrow();
    WildcardBindingUniverse.TypeResolution resolution =
        WildcardBindingUniverse.fullUniverseTypeFile(
            scanner, file, "demo.Usage", "other.Outer.Base");
    Assertions.assertTrue(resolution.abstain(),
        "the count-based package-reading HIT consults the health"
            + " gate (M-2): an unhealthy universe cannot prove the"
            + " match unique — the abstention");
    Assertions.assertNull(resolution.resolved());
  }

  // ------------------------------------------------------------------
  // The CodeRabbit round-1 cells (PLAN-321 §17/§18) — one per fold,
  // each RED against the pre-fold tree.
  // ------------------------------------------------------------------

  /**
   * R1-5: a BINARY same-package head beats the on-demand declared
   * candidate at javac — the (a) miss probes the occurrence
   * package's classfile; present ⇒ ABSTAIN
   * present-but-unenumerable, never the (b) HIT over the wrong
   * hierarchy.
   */
  @Test
  void samePackageBinaryHeadAbstains() throws IOException {
    Path root = root("r1-same-package-binary");
    Path classes = temp.resolve("r1-same-package-binary/classes");
    Files.createDirectories(classes.resolve("demo"));
    Files.writeString(classes.resolve("demo/Outer.class"), "stub");
    write(root, "other/Outer.java",
        "package other;\n"
            + "public class Outer {\n"
            + "  public static class Base {\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import other.*;\n"
            + "public class Usage extends Outer.Base {\n"
            + "}\n");
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id("r1-same-package-binary-seam")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("wildcard-321-seam")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", root,
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"));
    SourceMetadataScanner scanner = new SourceMetadataScanner(
        builder.build());
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Usage").orElseThrow();
    WildcardBindingUniverse.TypeResolution resolution =
        WildcardBindingUniverse.fullUniverseTypeFile(
            scanner, file, "demo.Usage", "Outer.Base");
    Assertions.assertTrue(resolution.abstain(),
        "the binary same-package head outranks the on-demand"
            + " declared candidate at javac — present-but-"
            + "unenumerable, never the wrong-hierarchy HIT");
    Assertions.assertNull(resolution.resolved());
  }

  /**
   * R1-6: the cyclic shape — `p.Holder` importing
   * `static p.Holder.*` and extending `other.Base` — must ABSTAIN
   * on the guard collision, never StackOverflowError (the bot's
   * exact shape; the fresh guard per recursion was the crash).
   */
  @Test
  void staticOnDemandSelfImportCycleAbstains() throws IOException {
    Path root = root("r1-cycle");
    write(root, "other/Base.java",
        "package other;\npublic class Base { }\n");
    write(root, "p/Holder.java",
        "package p;\n"
            + "import static p.Holder.*;\n"
            + "public class Holder extends other.Base {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "public class Usage extends p.Holder {\n"
            + "}\n");
    SourceMetadataScanner scanner = WildcardTestHarness.scanner(
        "r1-cycle", root, temp);
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("p.Holder").orElseThrow();
    WildcardBindingUniverse.TypeResolution resolution =
        WildcardBindingUniverse.fullUniverseTypeFile(
            scanner, file, "p.Holder", "other.Base");
    Assertions.assertTrue(resolution.abstain(),
        "the cyclic static-on-demand shape abstains on the guard"
            + " collision — never the StackOverflowError");
    Assertions.assertNull(resolution.resolved());
  }

  /**
   * R1-7: a source package named like a java.lang type —
   * `Thread.Base` with declared package Thread — javac binds
   * java.lang.Thread (P-r1g: the source package is UNREACHABLE);
   * the adapter ABSTAINS at the java.lang consult.
   */
  @Test
  void javaLangHeadAbstains() throws IOException {
    Path root = root("r1-java-lang");
    write(root, "Thread/Base.java",
        "package Thread;\npublic class Base { }\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "public class Usage extends Thread.Base {\n"
            + "}\n");
    SourceMetadataScanner scanner = WildcardTestHarness.scanner(
        "r1-java-lang", root, temp);
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Usage").orElseThrow();
    WildcardBindingUniverse.TypeResolution resolution =
        WildcardBindingUniverse.fullUniverseTypeFile(
            scanner, file, "demo.Usage", "Thread.Base");
    Assertions.assertTrue(resolution.abstain(),
        "java.lang is an implicit on-demand import — a matching"
            + " java.lang type outranks the package reading (the"
            + " P-r1g probe); the site is javac-error-typed and"
            + " the adapter abstains");
    Assertions.assertNull(resolution.resolved());
  }

  /**
   * R1-8: a BLANK-package declaration is invisible from a packaged
   * CU (P-r1h: "package Outer does not exist") — the textual
   * dotted-form match is a fabrication; the site abstains.
   */
  @Test
  void blankPackageMatchInvisibleFromPackagedCu() throws IOException {
    Path root = root("r1-blank-package");
    write(root, "Outer.java",
        "public class Outer {\n"
            + "  public static class Base {\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "public class Usage extends Outer.Base {\n"
            + "}\n");
    SourceMetadataScanner scanner = WildcardTestHarness.scanner(
        "r1-blank-package", root, temp);
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Usage").orElseThrow();
    WildcardBindingUniverse.TypeResolution resolution =
        WildcardBindingUniverse.fullUniverseTypeFile(
            scanner, file, "demo.Usage", "Outer.Base");
    Assertions.assertTrue(resolution.abstain(),
        "a default-package type is invisible from a packaged CU —"
            + " the P-r1h probe; the site is javac-error-typed and"
            + " the adapter abstains");
    Assertions.assertNull(resolution.resolved());
  }

  /**
   * R1-9: the package-reading HIT consults the accessibility gate
   * — a package-private cross-package hit is an error-typed site
   * at javac; ABSTAIN, never a HIT.
   */
  @Test
  void packageReadingInaccessibleHitAbstains() throws IOException {
    Path root = root("r1-inaccessible-hit");
    write(root, "other/Base.java",
        "package other;\nclass Base { }\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "public class Usage extends other.Base {\n"
            + "}\n");
    SourceMetadataScanner scanner = WildcardTestHarness.scanner(
        "r1-inaccessible-hit", root, temp);
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Usage").orElseThrow();
    WildcardBindingUniverse.TypeResolution resolution =
        WildcardBindingUniverse.fullUniverseTypeFile(
            scanner, file, "demo.Usage", "other.Base");
    Assertions.assertTrue(resolution.abstain(),
        "a package-private cross-package hit is javac-error-typed"
            + " — the accessibility gate abstains");
    Assertions.assertNull(resolution.resolved());
  }

  /**
   * R1-10: a PROTECTED member type cross-package is NOT accessible
   * through a qualified spelling — even as an extends-clause
   * target (the r10a probe: "Base has protected access in Outer";
   * 6.6.2.1's subclass qualifier must be the SUBCLASS or lower);
   * ABSTAIN. The same-package control keeps the HIT.
   */
  @Test
  void tailProtectedCrossPackageAbstains() throws IOException {
    Path root = root("r1-protected");
    write(root, "p/Outer.java",
        "package p;\n"
            + "public class Outer {\n"
            + "  protected static class Base {\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import p.Outer;\n"
            + "public class Usage extends Outer.Base {\n"
            + "}\n");
    SourceMetadataScanner scanner = WildcardTestHarness.scanner(
        "r1-protected", root, temp);
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Usage").orElseThrow();
    WildcardBindingUniverse.TypeResolution resolution =
        WildcardBindingUniverse.fullUniverseTypeFile(
            scanner, file, "demo.Usage", "Outer.Base");
    Assertions.assertTrue(resolution.abstain(),
        "a protected member type is not accessible through a"
            + " qualified name cross-package (the r10a probe) —"
            + " abstain, never a HIT over an error-typed site");
    Assertions.assertNull(resolution.resolved());

    // The same-package control: protected within the member's own
    // package resolves.
    Path sameRoot = root("r1-protected-same");
    write(sameRoot, "p/Outer.java",
        "package p;\n"
            + "public class Outer {\n"
            + "  protected static class Base {\n"
            + "  }\n"
            + "}\n");
    write(sameRoot, "p/Usage.java",
        "package p;\n"
            + "public class Usage extends Outer.Base {\n"
            + "}\n");
    SourceMetadataScanner sameScanner = WildcardTestHarness.scanner(
        "r1-protected-same", sameRoot, temp);
    SourceMetadataScannerState.SourceFile sameFile =
        sameScanner.sourceFile("p.Usage").orElseThrow();
    WildcardBindingUniverse.TypeResolution sameResolution =
        WildcardBindingUniverse.fullUniverseTypeFile(
            sameScanner, sameFile, "p.Usage", "Outer.Base");
    Assertions.assertEquals("p.Outer$Base",
        sameResolution.resolved() == null ? null
            : sameResolution.resolved().declaredName(),
        "protected within the member's own package is accessible");
    Assertions.assertFalse(sameResolution.abstain());
  }

  /**
   * R1-10 round-2 (the bot's probe shape): a protected member of a
   * CLASS NESTED IN AN INTERFACE is NOT implicitly public — only
   * members declared DIRECTLY in the interface are (JLS 9.5); the
   * class's own modifiers govern its members, so the cross-package
   * extends still errors at javac and the adapter abstains.
   */
  @Test
  void tailProtectedInInterfaceNestedClassAbstains() throws IOException {
    Path root = root("r2-interface-nested");
    write(root, "p/I.java",
        "package p;\n"
            + "public interface I {\n"
            + "  class Outer {\n"
            + "    protected static class Base {\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import p.I.Outer;\n"
            + "public class Usage extends Outer.Base {\n"
            + "}\n");
    SourceMetadataScanner scanner = WildcardTestHarness.scanner(
        "r2-interface-nested", root, temp);
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Usage").orElseThrow();
    WildcardBindingUniverse.TypeResolution resolution =
        WildcardBindingUniverse.fullUniverseTypeFile(
            scanner, file, "demo.Usage", "Outer.Base");
    Assertions.assertTrue(resolution.abstain(),
        "a protected member of a class nested in an interface is"
            + " NOT implicitly public (only directly-interface-"
            + " owned members are, JLS 9.5) — the innermost"
            + " enclosing type is the discriminator; abstain");
    Assertions.assertNull(resolution.resolved());
  }

  /**
   * R1-10 round-2 CONTROL: a member declared DIRECTLY in an
   * interface IS implicitly public (JLS 9.5) — the cross-package
   * extends resolves.
   */
  @Test
  void tailInterfaceOwnedMemberResolves() throws IOException {
    Path root = root("r2-interface-owned");
    write(root, "p/I.java",
        "package p;\n"
            + "public interface I {\n"
            + "  class Base {\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import p.I;\n"
            + "public class Usage extends I.Base {\n"
            + "}\n");
    SourceMetadataScanner scanner = WildcardTestHarness.scanner(
        "r2-interface-owned", root, temp);
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Usage").orElseThrow();
    WildcardBindingUniverse.TypeResolution resolution =
        WildcardBindingUniverse.fullUniverseTypeFile(
            scanner, file, "demo.Usage", "I.Base");
    Assertions.assertFalse(resolution.abstain(),
        "a member declared directly in an interface is implicitly"
            + " public (JLS 9.5) — resolves cross-package");
    Assertions.assertEquals("p.I$Base",
        resolution.resolved() == null ? null
            : resolution.resolved().declaredName());
  }

  /**
   * Round-3 finding 1 (the bot's inline), SUPERSEDED at the round-21
   * E2 fold (thread 4995385584): an INHERITED member head through a
   * type-on-demand import (`import p.Child.*;` with Child inheriting
   * Head from Parent) — javac binds the inherited `p.Parent.Head`.
   * The pre-E2 receipt abstained (the safe direction over the
   * package-reading false HIT); the E2 fold resolves the inherited
   * path — the binding is p.Parent.Head.Tail, never the unrelated
   * package Head. The over-decline receipt RETIRED.
   */
  @Test
  void inheritedHeadThroughTypeOnDemandBindsParent() throws IOException {
    Path root = root("r3-inherited-head");
    write(root, "p/Parent.java",
        "package p;\n"
            + "public class Parent {\n"
            + "  public static class Head {\n"
            + "    public static class Tail {\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public class Child extends Parent {\n"
            + "}\n");
    // The unrelated package the package reading would bind.
    write(root, "Head/Tail.java",
        "package Head;\n"
            + "public class Tail {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import p.Child.*;\n"
            + "public class Usage extends Head.Tail {\n"
            + "}\n");
    SourceMetadataScanner scanner = WildcardTestHarness.scanner(
        "r3-inherited-head", root, temp);
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Usage").orElseThrow();
    WildcardBindingUniverse.TypeResolution resolution =
        WildcardBindingUniverse.fullUniverseTypeFile(
            scanner, file, "demo.Usage", "Head.Tail");
    Assertions.assertFalse(resolution.abstain(),
        "the inherited-member head RESOLVES through the inherited"
            + " path — the pre-E2 abstention receipt retired");
    Assertions.assertNotNull(resolution.resolved(),
        "the inherited binding is a HIT, never noneOf");
    Assertions.assertEquals("p.Parent$Head$Tail",
        resolution.resolved().declaredName(),
        "javac binds the inherited p.Parent.Head — the superclass"
            + " is p.Parent.Head.Tail, never the unrelated package"
            + " Head");
  }

  /**
   * Round-4 MAJOR-1: a DUPLICATE type-on-demand prefix (two files
   * declaring `p.Child`) must ABSTAIN — the conflating null of
   * the two-valued wrapper let the (b'') stage skip the consult
   * and the (b) stage HIT over a javac-ambiguous site.
   */
  @Test
  void typeOnDemandDuplicatePrefixHeadAbstains() throws IOException {
    Path root = root("r4-duplicate-prefix");
    write(root, "p/Child.java",
        "package p;\npublic class Child extends Parent {\n"
            + "}\n"
            + "class Parent {\n"
            + "  public static class Head {\n"
            + "    public static class Tail {\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    write(root, "p/Second.java",
        "package p;\npublic class Child {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import p.Child.*;\n"
            + "public class Usage extends Head.Tail {\n"
            + "}\n");
    SourceMetadataScanner scanner = WildcardTestHarness.scanner(
        "r4-duplicate-prefix", root, temp);
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Usage").orElseThrow();
    WildcardBindingUniverse.TypeResolution resolution =
        WildcardBindingUniverse.fullUniverseTypeFile(
            scanner, file, "demo.Usage", "Head.Tail");
    Assertions.assertTrue(resolution.abstain(),
        "a duplicate type-on-demand prefix abstains — never a HIT"
            + " over a javac-ambiguous site");
    Assertions.assertNull(resolution.resolved());
  }

  /**
   * Round-4 MAJOR-2: a BINARY-ONLY type prefix inheriting the
   * head — `p/Child.class` (a classfile, not a declared source)
   * inheriting `Head` from `p.Parent` — the binary type spellings
   * of the prefix are probed; found ⇒ ABSTAIN
   * present-but-unenumerable (the inherited members cannot be
   * walked from the classfile at this tier).
   */
  @Test
  void binaryTypePrefixInheritedHeadAbstains() throws IOException {
    Path root = root("r4-binary-prefix");
    Path classes = temp.resolve("r4-binary-prefix/classes");
    Files.createDirectories(classes.resolve("p"));
    Files.writeString(classes.resolve("p/Child.class"), "stub");
    write(root, "p/Parent.java",
        "package p;\n"
            + "public class Parent {\n"
            + "  public static class Head {\n"
            + "    public static class Tail {\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import p.Child.*;\n"
            + "public class Usage extends Head.Tail {\n"
            + "}\n");
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id("r4-binary-prefix-seam")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("wildcard-321-seam")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(classes)
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", root,
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"));
    SourceMetadataScanner scanner = new SourceMetadataScanner(
        builder.build());
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Usage").orElseThrow();
    WildcardBindingUniverse.TypeResolution resolution =
        WildcardBindingUniverse.fullUniverseTypeFile(
            scanner, file, "demo.Usage", "Head.Tail");
    Assertions.assertTrue(resolution.abstain(),
        "a binary-only type prefix inheriting the head abstains"
            + " present-but-unenumerable — never a package-reading"
            + " HIT over the shape");
    Assertions.assertNull(resolution.resolved());
  }

  /**
   * Round-4 MINOR-3: a DIRECT declaration of the head as a member
   * type of the type-on-demand prefix must reach the (b)
   * candidate stage and RESOLVE — only inherited or unenumerable
   * suppliers abstain at the (b'') stage.
   */
  @Test
  void directHeadThroughTypeOnDemandResolves() throws IOException {
    Path root = root("r4-direct-head");
    write(root, "p/Holder.java",
        "package p;\n"
            + "public class Holder {\n"
            + "  public static class Head {\n"
            + "    public static class Tail {\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import p.Holder.*;\n"
            + "public class Usage extends Head.Tail {\n"
            + "}\n");
    SourceMetadataScanner scanner = WildcardTestHarness.scanner(
        "r4-direct-head", root, temp);
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Usage").orElseThrow();
    WildcardBindingUniverse.TypeResolution resolution =
        WildcardBindingUniverse.fullUniverseTypeFile(
            scanner, file, "demo.Usage", "Head.Tail");
    Assertions.assertEquals("p.Holder$Head$Tail",
        resolution.resolved() == null ? null
            : resolution.resolved().declaredName(),
        "a directly-declared member head through the"
            + " type-on-demand import RESOLVES through the (b)"
            + " candidate stage (only inherited or unenumerable"
            + " suppliers abstain)");
    Assertions.assertFalse(resolution.abstain());
  }

  // ------------------------------------------------------------------
  // Q6 — the tail discipline.
  // ------------------------------------------------------------------
  /**
   * Q6a (pin): the MISSING tail segment — the head resolves, the
   * tail does not: the CU is error-typed at the extends clause
   * (javac "cannot find symbol", P-q6) — ABSTAIN, never a miss.
   */
  @Test
  void tailMissingAbstains() throws IOException {
    Path root = root("q6-missing");
    write(root, "other/Outer.java",
        "package other;\n"
            + "public class Outer {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import other.Outer;\n"
            + "public class Usage extends Outer.Base {\n"
            + "}\n");
    SourceMetadataScanner scanner = scanner("q6-missing", root);
    abstains(scanner, file(scanner, "demo.Usage"), "demo.Usage",
        "Outer.Base");
  }

  /**
   * Q6b (pin): the tail through a LOCAL class — a member declared
   * inside a method-local class of the head has NO canonical name
   * (JLS 6.7) and the dotted spelling can never name it — ABSTAIN.
   */
  @Test
  void tailThroughLocalAbstains() throws IOException {
    Path root = root("q6-local");
    write(root, "other/Outer.java",
        "package other;\n"
            + "public class Outer {\n"
            + "  void m() {\n"
            + "    class L {\n"
            + "      public class Base {\n"
            + "      }\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import other.Outer;\n"
            + "public class Usage extends Outer.Base {\n"
            + "}\n");
    SourceMetadataScanner scanner = scanner("q6-local", root);
    abstains(scanner, file(scanner, "demo.Usage"), "demo.Usage",
        "Outer.Base");
  }

  /** Q6c (RED on main): the multi-level tail walk. */
  @Test
  void tailMultiLevelResolves() throws IOException {
    Path root = root("q6-multi");
    write(root, "other/Outer.java",
        "package other;\n"
            + "public class Outer {\n"
            + "  public static class Mid {\n"
            + "    public static class Leaf {\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import other.Outer;\n"
            + "public class Usage extends Outer.Mid.Leaf {\n"
            + "}\n");
    SourceMetadataScanner scanner = scanner("q6-multi", root);
    Assertions.assertEquals("other.Outer$Mid$Leaf",
        hit(scanner, file(scanner, "demo.Usage"), "demo.Usage",
            "Outer.Mid.Leaf"),
        "each tail segment walks the DIRECT member of the previous"
            + " level positionally");
  }

  /**
   * Q6d (pin): the DIRECT-MEMBERSHIP collision — a method-local
   * namesake inside the head never counts as the member (the #349
   * positional discipline carried into the tail walk); the REAL
   * member resolves.
   */
  @Test
  void tailDirectMembershipCollision() throws IOException {
    Path root = root("q6-collision");
    write(root, "other/Outer.java",
        "package other;\n"
            + "public class Outer {\n"
            + "  public static class Base {\n"
            + "  }\n"
            + "  void m() {\n"
            + "    class Base {\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import other.Outer;\n"
            + "public class Usage extends Outer.Base {\n"
            + "}\n");
    SourceMetadataScanner scanner = scanner("q6-collision", root);
    Assertions.assertEquals("other.Outer$Base",
        hit(scanner, file(scanner, "demo.Usage"), "demo.Usage",
            "Outer.Base"),
        "the local's `$`-ordinal render never collides with the"
            + " real member — the DIRECT-membership walk");
  }

  // ------------------------------------------------------------------
  // Q7 — the literal-`$` family.
  // ------------------------------------------------------------------

  /**
   * Q7a (RED on main): the literal-`$` PACKAGE — the directory
   * `a$b` is the package `a$b`, preserved verbatim end-to-end
   * (never `a.b`).
   */
  @Test
  void literalDollarPackagePreserved() throws IOException {
    Path root = root("q7-dollar-package");
    write(root, "a$b/Head.java",
        "package a$b;\n"
            + "public class Head {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "public class Usage extends a$b.Head {\n"
            + "}\n");
    SourceMetadataScanner scanner = scanner("q7-dollar-package", root);
    Assertions.assertEquals("a$b.Head",
        hit(scanner, file(scanner, "demo.Usage"), "demo.Usage",
            "a$b.Head"),
        "the literal-`$` package is preserved verbatim — only the"
            + " NESTING joins convert");
  }

  /**
   * Q7b (RED on main): the literal-`$` SIMPLE spelling — a
   * top-level `Outer$Base` is ONE identifier; the simple spelling
   * resolves it through the same-package rung.
   */
  @Test
  void literalDollarSimpleOnly() throws IOException {
    Path root = root("q7-dollar-simple");
    write(root, "demo/OuterBase.java",
        "package demo;\n"
            + "public class Outer$Base {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "public class Usage extends Outer$Base {\n"
            + "}\n");
    SourceMetadataScanner scanner = scanner("q7-dollar-simple", root);
    Assertions.assertEquals("demo.Outer$Base",
        hit(scanner, file(scanner, "demo.Usage"), "demo.Usage",
            "Outer$Base"),
        "the literal-`$` top-level name is one identifier — the"
            + " simple spelling resolves it");
  }

  /**
   * Q7c (pin, the P18 receipt): the DOTTED spelling NEVER names the
   * literal-`$` top-level — `Outer.Base` misses where
   * `Outer$Base` is declared (javac "cannot find symbol Outer";
   * the `$`-form is internal, never a source-spelling match).
   */
  @Test
  void p18DottedNeverNamesLiteralDollar() throws IOException {
    Path root = root("q7-p18");
    write(root, "demo/OuterBase.java",
        "package demo;\n"
            + "public class Outer$Base {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "public class Usage extends Outer.Base {\n"
            + "}\n");
    SourceMetadataScanner scanner = scanner("q7-p18", root);
    none(scanner, file(scanner, "demo.Usage"), "demo.Usage",
        "Outer.Base");
  }

  /**
   * Q7d (pin, the R20-2 reverse collision): a REAL nested
   * `Outer.Base` beside a literal-`$` top-level `Outer$Base` —
   * both render the `$`-form `demo.Outer$Base`, so the identity is
   * POSITIONAL: the dotted spelling binds the NESTED declaration.
   */
  @Test
  void r20ReverseCollisionBindsPositionally() throws IOException {
    Path root = root("q7-r20");
    write(root, "demo/Outer.java",
        "package demo;\n"
            + "public class Outer {\n"
            + "  public static class Base {\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Literal.java",
        "package demo;\n"
            + "public class Outer$Base {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "public class Usage extends Outer.Base {\n"
            + "}\n");
    SourceMetadataScanner scanner = scanner("q7-r20", root);
    SourceMetadataScannerState.SourceFile usage =
        file(scanner, "demo.Usage");
    WildcardBindingUniverse.TypeResolution resolution =
        WildcardBindingUniverse.fullUniverseTypeFile(
            scanner, usage, "demo.Usage", "Outer.Base");
    Assertions.assertFalse(resolution.abstain());
    Assertions.assertNotNull(resolution.resolved());
    // The NESTED Base sits positionally inside Outer's span; the
    // literal-$ top-level sits in a DIFFERENT file — the resolved
    // declaration's file is the discriminator.
    Assertions.assertTrue(
        resolution.resolved().file().path().toString()
            .endsWith("demo/Outer.java"),
        "the R20-2 reverse collision binds the NESTED declaration"
            + " positionally — never the literal-`$` top-level");
  }

  // ------------------------------------------------------------------
  // Q8 — the type-parameter head guard.
  // ------------------------------------------------------------------

  /**
   * Q8 (pin): the head naming the level's OWN type parameter —
   * `class U<T> extends T.Member` error-types the site (a type
   * variable is not a qualifier, the CR-1 discipline carried into
   * the qualified path) — ABSTAIN, never a package-reading HIT.
   */
  @Test
  void typeParameterHeadAbstains() throws IOException {
    Path root = root("q8-tp");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "public class Usage<T> extends T.Member {\n"
            + "}\n");
    SourceMetadataScanner scanner = scanner("q8-tp", root);
    abstains(scanner, file(scanner, "demo.Usage"), "demo.Usage",
        "T.Member");
  }

  // ------------------------------------------------------------------
  // Q17 — the interaction matrix (m9).
  // ------------------------------------------------------------------

  /**
   * Q17a (RED on main): the single-type-import head BEATS the
   * on-demand head (JLS 6.4.1 — the (a)-beats-(b) precedence).
   */
  @Test
  void singleTypeImportHeadBeatsOnDemandHead() throws IOException {
    Path root = root("q17a-precedence");
    write(root, "other/Head.java",
        "package other;\n"
            + "public class Head {\n"
            + "  public static class Base {\n"
            + "  }\n"
            + "}\n");
    write(root, "a/b/Head.java",
        "package a.b;\n"
            + "public class Head {\n"
            + "  public static class Base {\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import other.Head;\n"
            + "import a.b.*;\n"
            + "public class Usage extends Head.Base {\n"
            + "}\n");
    SourceMetadataScanner scanner = scanner("q17a-precedence", root);
    Assertions.assertEquals("other.Head$Base",
        hit(scanner, file(scanner, "demo.Usage"), "demo.Usage",
            "Head.Base"),
        "the single-type import outranks the on-demand candidate"
            + " (JLS 6.4.1)");
  }

  /**
   * Q17b (pin): the head naming a TYPE AND a PACKAGE
   * simultaneously — JLS 6.5.2's type-beats-package rule: the
   * same-package type reading wins.
   */
  @Test
  void headNamingTypeAndPackageBindsType() throws IOException {
    Path root = root("q17b-type-beats-package");
    write(root, "demo/Other.java",
        "package demo;\n"
            + "public class other {\n"
            + "  public static class Head {\n"
            + "  }\n"
            + "}\n");
    write(root, "other/Head.java",
        "package other;\n"
            + "public class Head {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "public class Usage extends other.Head {\n"
            + "}\n");
    SourceMetadataScanner scanner =
        scanner("q17b-type-beats-package", root);
    Assertions.assertEquals("demo.other$Head",
        hit(scanner, file(scanner, "demo.Usage"), "demo.Usage",
            "other.Head"),
        "JLS 6.5.2: a TYPE head beats the package reading — the"
            + " same-package class `other` binds, not the package");
  }

  /**
   * Q17c (pin): the OWN package on-demand-imported beside a
   * same-package head — the (a) same-package rung resolves the
   * head (sound only under the M2 propagation rule: the on-demand
   * consult never runs).
   */
  @Test
  void ownPackageOnDemandWithSamePackageHead() throws IOException {
    Path root = root("q17c-own-package");
    write(root, "demo/Outer.java",
        "package demo;\n"
            + "public class Outer {\n"
            + "  public static class Base {\n"
            + "  }\n"
            + "}\n");
    write(root, "a/b/Outer.java",
        "package a.b;\n"
            + "public class Outer {\n"
            + "  public static class Base {\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import demo.*;\n"
            + "import a.b.*;\n"
            + "public class Usage extends Outer.Base {\n"
            + "}\n");
    SourceMetadataScanner scanner = scanner("q17c-own-package", root);
    Assertions.assertEquals("demo.Outer$Base",
        hit(scanner, file(scanner, "demo.Usage"), "demo.Usage",
            "Outer.Base"),
        "the same-package head resolves at (a) — the on-demand"
            + " candidates never run (M2)");
  }

  /**
   * Q17n (RED, thread 5011238098's resolution-lane manifestation,
   * PLAN-321 §33.4): a `non-sealed` class whose direct supertype is
   * ORDINARY (invalid Java) consulted as a STATIC-ON-DEMAND head
   * supplier — `import static p.Child.*` beside `import p2.*` with
   * `Usage extends Head.Tail`. Today the member-free Base clears
   * the supplier and the package reading selects the unrelated
   * p2.Head$Tail (whose Tail.Path can then mint SHADOWED
   * end-to-end); the retained supplier must ABSTAIN the qualified
   * reading over the error-typed prefix CU. The plain-extends
   * control (Q17o) keeps the hit.
   */
  @Test
  void nonSealedStaticSupplierAbstainsQualifiedHead() throws IOException {
    Path root = root("q17-static-supplier-non-sealed");
    write(root, "p/Base.java",
        "package p;\n"
            + "public class Base {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public non-sealed class Child extends Base {\n"
            + "}\n");
    write(root, "p2/Head.java",
        "package p2;\n"
            + "public class Head {\n"
            + "  public static class Tail {\n"
            + "    public @interface Path { String value() default \"\"; }\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import static p.Child.*;\n"
            + "import p2.*;\n"
            + "public class Usage extends Head.Tail {\n"
            + "}\n");
    SourceMetadataScanner scanner =
        scanner("q17-static-supplier-non-sealed", root);
    abstains(scanner, file(scanner, "demo.Usage"), "demo.Usage",
        "Head.Tail");
  }

  /**
   * Q17o (control, the plain Child-extends-Base shape at the SAME
   * seam): no modifiers, ordinary base — the static supplier
   * legitimately clears and the package reading keeps its
   * DEFINITE hit. Green before and after the fix.
   */
  @Test
  void plainChildStaticSupplierKeepsQualifiedHead() throws IOException {
    Path root = root("q17-static-supplier-plain");
    write(root, "p/Base.java",
        "package p;\n"
            + "public class Base {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public class Child extends Base {\n"
            + "}\n");
    write(root, "p2/Head.java",
        "package p2;\n"
            + "public class Head {\n"
            + "  public static class Tail {\n"
            + "    public @interface Path { String value() default \"\"; }\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import static p.Child.*;\n"
            + "import p2.*;\n"
            + "public class Usage extends Head.Tail {\n"
            + "}\n");
    SourceMetadataScanner scanner =
        scanner("q17-static-supplier-plain", root);
    Assertions.assertEquals("p2.Head$Tail",
        hit(scanner, file(scanner, "demo.Usage"), "demo.Usage",
            "Head.Tail"),
        "R17-4 control: a plain Child extends Base keeps the"
            + " qualified head's DEFINITE resolution — the supplier"
            + " legitimately clears");
  }
}
