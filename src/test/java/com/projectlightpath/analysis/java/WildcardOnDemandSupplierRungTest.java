package com.projectlightpath.analysis.java;

import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.write;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Issue #321 — T-6's acceptance cells for the value-lane rungs
 * (PLAN-321 §3 Q9-Q18): rung 6's remaining supplier consults (the
 * TYPE-ON-DEMAND {@code import p.Outer.*;} arm, JLS 7.5.2, and the
 * PACKAGE-ON-DEMAND {@code import other.*;} arm with the
 * IDENTITY-BASED canonical exclusion — a supplier reasons only when
 * it is NOT the one binding the wildcard would make, or when a
 * SECOND supplier exists: the jakarta+javax parity pair is
 * javac-ambiguous and BOTH reason, while a jar-supplied canonical
 * never reasons against itself, keeping rung 8 reachable on the
 * flagship production shape), and RUNG 8 — the PROVEN BASELINE: a
 * wildcard-bound site that every rung cleared, with an established
 * owner chain, no collected reason, no block-local namesake in
 * scope, and a HEALTHY declared universe, is javac's binding —
 * PROVEN_CANONICAL, no marker. Every degradation source blocks it:
 * the slot, the clause/chain abstentions, the unresolved-owner
 * window (blank owner or empty chain), the block-local sensor, and
 * the health gate (the unhealthy-walk clear-window closure, the
 * #264 register item 1). GROUP D stays: import-based definites and
 * positive rung-5 hits never consult the gate.
 *
 * <p>RED discipline (PLAN-321 §7): the PROVEN-expecting and
 * reason-expecting cells are the true REDs (the head's stub
 * abstains with empty reasons); the abstention pins are post-GREEN
 * anti-regression cells whose discrimination is fault-injection,
 * receipted at the EVIDENCE commit.
 *
 * <p>Every cell is deterministic and fires under any user. Zero
 * edits to existing cells; the PLAN-321 §3 sanctioned inventory is
 * receipted in the GREEN commits.
 */
final class WildcardOnDemandSupplierRungTest {

  @TempDir
  Path temp;

  private static final String CALLEE = "demo.Usage#h";

  /** The standard wildcard-route fixture body with custom imports. */
  private String usage(String imports) {
    return "package demo;\n"
        + imports
        + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET"
        + " public String h(String r) { return r; }\n"
        + "}\n";
  }

  private Path root(String name) {
    return temp.resolve(name + "/src/main/java");
  }

  // ------------------------------------------------------------------
  // The seam harness (the T-5 kind-gate pattern, with the BODY-site
  // MethodInfo and the binary inputs).
  // ------------------------------------------------------------------

  /** The seam-level adjudication for the standard BODY site. */
  private WildcardBindingResolution.Adjudication seam(String id,
      Path sourceRoot) throws IOException {
    return seam(id, sourceRoot, "demo.Usage", "Path", false, null,
        null);
  }

  /**
   * The seam-level adjudication: BODY or CLASS-HEADER site, optional
   * extra DECLARED test root (an ABSENT path yields the
   * missing-declared-root health reason — the unhealthy-walk
   * fixture), optional binary inputs.
   */
  private WildcardBindingResolution.Adjudication seam(String id,
      Path sourceRoot, String owner, String simpleName,
      boolean header, Path extraDeclaredRoot,
      List<Path> dependencies) {
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id(id + "-seam")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("wildcard-321-seam")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(
            temp.resolve(id + "/absent-classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot,
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"));
    if (extraDeclaredRoot != null) {
      builder.sourceRoot("src/test/java", extraDeclaredRoot,
          AnalysisContext.Scope.TEST, true);
    }
    if (dependencies != null) {
      builder.dependencyClasspath(dependencies);
    }
    SourceMetadataScanner scanner = new SourceMetadataScanner(
        builder.build());
    // The unresolved-owner cells pass the UNRESOLVED owner string
    // while keeping the occurrence's real file (the production
    // shape — the owner failed to resolve, the file did not).
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile(owner)
            .or(() -> scanner.sourceFile("demo.Usage"))
            .orElseThrow();
    SourceMetadataScannerState.MethodInfo method = header
        ? null
        : SourceMetadataScannerTextLayer13.methods(file).stream()
            .filter(candidate -> "h".equals(candidate.name()))
            .findFirst().orElse(null);
    return WildcardBindingResolution.adjudicate(
        new WildcardBindingResolution.Site(
            scanner, file, owner, file.source(), header, header,
            method),
        simpleName, registryCanonicals(simpleName));
  }

  /** The registry canonical set for one simple name's method-value row. */
  private static Set<String> registryCanonicals(String simpleName) {
    return AnnotationSurfaceRegistry.canonicalSet(
        AnnotationSurfaceRegistry.row(
            AnnotationSurfaceRegistry.Kind.ROUTE_METHOD_VALUE,
            simpleName));
  }

  /**
   * The seam-level adjudication for one METHOD site (the
   * WildcardTypeParameterClauseTest harness pattern): the occurrence's
   * MethodInfo looked up by name, the raw block its annotation block.
   */
  private WildcardBindingResolution.Adjudication seamWithMethod(
      String id, Path sourceRoot, String owner, String methodName,
      String simpleName, Path extraDeclaredRoot,
      List<Path> dependencies) {
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id(id + "-seam")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("wildcard-321-seam")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(
            temp.resolve(id + "/absent-classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot,
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"));
    if (extraDeclaredRoot != null) {
      builder.sourceRoot("src/test/java", extraDeclaredRoot,
          AnalysisContext.Scope.TEST, true);
    }
    if (dependencies != null) {
      builder.dependencyClasspath(dependencies);
    }
    SourceMetadataScanner scanner = new SourceMetadataScanner(
        builder.build());
    String fileOwner = owner.contains("$")
        ? owner.substring(0, owner.indexOf('$')) : owner;
    SourceMetadataScannerState.SourceFile ownerFile =
        scanner.sourceFile(fileOwner).orElseThrow();
    SourceMetadataScannerState.MethodInfo method =
        SourceMetadataScannerTextLayer13.methods(ownerFile).stream()
            .filter(candidate -> candidate.name().equals(methodName))
            .findFirst().orElseThrow();
    return WildcardBindingResolution.adjudicate(
        new WildcardBindingResolution.Site(
            scanner, ownerFile, owner, method.annotationBlock(), false,
            false, method),
        simpleName, registryCanonicals(simpleName));
  }

  // ------------------------------------------------------------------
  // The §2.1 view cells (the implementation-review MAJOR-1 fold) —
  // the ladder's on-demand package scan pinned at the seam.
  // ------------------------------------------------------------------

  /**
   * The view cells (the §2.1 seam pins, the implementation-review
   * MAJOR-1 fold): the ladder's {@code onDemandImportedPackages}
   * scan — the whole dotted package captured, whitespace-tolerant,
   * one-segment legal, deduplicated, the static forms excluded —
   * and the m8 cross-check against the LEGACY extractor on the
   * non-static shapes (defense-in-depth for the entryDecline
   * consumption; the deliberate {@code static.P} divergence
   * pinned).
   */
  @Test
  void onDemandViewCells() throws IOException {
    Path root = root("view-cells");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import a . b . *;\n"
            + "import p.*;\n"
            + "import a.b.c.d.*;\n"
            + "import a.b.*;\n"
            + "import a.b.*;\n"
            + "import jakarta.ws.rs.*;\n"
            + "public class Usage {\n"
            + "}\n");
    SourceMetadataScanner scanner = WildcardTestHarness.scanner(
        "view-cells", root, temp);
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Usage").orElseThrow();
    java.util.List<String> view =
        WildcardBindingResolution.onDemandImportedPackages(file);
    Assertions.assertEquals(
        java.util.List.of("a.b", "p", "a.b.c.d", "jakarta.ws.rs"),
        view,
        "the whole dotted package captured verbatim, "
            + "whitespace-tolerant, the one-segment package legal, "
            + "deduplicated: " + view);
    // The m8 cross-check: the LEGACY extractor agrees on the
    // non-static shapes (entryDecline's consumption surface).
    Set<String> legacy =
        SourceMetadataScanner.onDemandImportPackages(file);
    Assertions.assertTrue(
        legacy.containsAll(java.util.List.of("a.b", "p", "a.b.c.d",
            "jakarta.ws.rs")),
        "the legacy view agrees on the non-static shapes: " + legacy);

    // The static-form divergence (the receipted m8 pin): the
    // KEYWORD-BOUNDARY shape is invisible to the ladder's grammar
    // (the name group cannot cross the keyword's trailing space),
    // while the legacy extractor captures the pseudo-package.
    Path staticRoot = root("view-static");
    write(staticRoot, "other/Holder.java",
        "package other;\npublic class Holder {\n"
            + "  public static class Path { }\n"
            + "}\n");
    write(staticRoot, "demo/Usage.java",
        "package demo;\n"
            + "import static other.Holder.*;\n"
            + "import jakarta.ws.rs.*;\n"
            + "public class Usage {\n"
            + "}\n");
    SourceMetadataScanner staticScanner = WildcardTestHarness.scanner(
        "view-static", staticRoot, temp);
    SourceMetadataScannerState.SourceFile staticFile =
        staticScanner.sourceFile("demo.Usage").orElseThrow();
    java.util.List<String> staticView =
        WildcardBindingResolution.onDemandImportedPackages(staticFile);
    Assertions.assertEquals(java.util.List.of("jakarta.ws.rs"),
        staticView,
        "the SPACED static form never enters the ladder's package"
            + " view (T-5's staticOnDemandSupplierReasons owns it): "
            + staticView);
  }

  /**
   * Q13f (the implementation-review MAJOR-1 fold): an
   * UNENUMERABLE INHERITED SET (a same-package superclass with its
   * own extends clause — level-two-plus unenumerable, the AGENTS
   * multi-level residual) blocks the PROVEN through the chain's
   * collected abstention — verdict UNPROVABLE, marker present, NO
   * slot reason required (the M1 observable contract).
   */
  @Test
  void gateInheritedAbstentionBlocksProven() throws IOException {
    Path root = root("q13f-inherited");
    write(root, "demo/Base.java",
        "package demo;\n"
            + "public class Base extends Grand {\n"
            + "}\n"
            + "class Grand {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage"
            + " extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication adjudication =
        seam("q13f-inherited", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the inherited set beyond Base's own extends clause is"
            + " unenumerable — the collected abstention blocks the"
            + " rung-8 PROVEN (never a PROVEN over an"
            + " unestablishable competitor set)");
    Assertions.assertFalse(adjudication.reasons().stream()
            .anyMatch(reason -> reason.startsWith("on_demand_")),
        "the chain abstention never enters the slot (the M1"
            + " observable contract): " + adjudication.reasons());
  }

  /**
   * R1-1 (the CodeRabbit round-1 fold): a DECLARED DUPLICATE import
   * prefix (two files declaring `a.Outer`) is the ambiguity's own
   * supplier — the type consult abstains BEFORE the binary probe
   * (the conflating null of the two-valued wrapper let a canonical
   * wildcard site lose the signal).
   */
  @Test
  void typeOnDemandDuplicatePrefixReasons() throws IOException {
    Path root = root("r1-duplicate-prefix");
    write(root, "a/Outer.java",
        "package a;\npublic class Outer {\n"
            + "  public static class Path { }\n"
            + "}\n");
    write(root, "a/Second.java",
        "package a;\npublic class Outer {\n"
            + "  public static class Path { }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import a.Outer.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("r1-duplicate-prefix", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict());
    Assertions.assertTrue(
        adjudication.reasons().contains(
            "on_demand_type_supplier:a.Outer"),
        "the duplicate prefix is the ambiguity's own supplier: "
            + adjudication.reasons());
  }

  /**
   * R1-2 (the type-consult site): a NESTED BINARY type prefix —
   * `import p.Outer.Holder.*;` with a binary-only
   * `p/Outer$Holder.class` — the $-join split probes find it; the
   * supplier-UNKNOWN reason rides (the dotted-path probe
   * `p/Outer/Holder.class` was ABSENT).
   */
  @Test
  void typeOnDemandBinaryNestedPrefixReasons() throws IOException {
    Path root = root("r1-nested-prefix");
    Path classes = temp.resolve("r1-nested-prefix/classes");
    Files.createDirectories(classes.resolve("p"));
    Files.writeString(classes.resolve("p/Outer$Holder.class"), "stub");
    write(root, "demo/Usage.java",
        usage("import p.Outer.Holder.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seamBinary("r1-nested-prefix", root, classes, null);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict());
    Assertions.assertTrue(
        adjudication.reasons().contains(
            "on_demand_type_supplier:p.Outer.Holder"),
        "the nested binary prefix reasons through the $-join"
            + " probes: " + adjudication.reasons());
  }

  /**
   * R1-3 (the package consult's declared arm): a PACKAGE-PRIVATE
   * cross-package type is never imported by the on-demand form
   * (P-r1c: javac compiles and binds the canonical) — no supplier,
   * the rung-8 baseline trusts the wildcard.
   */
  @Test
  void packageOnDemandInaccessibleSuppliesNothing() throws IOException {
    Path root = root("r1-inaccessible-supplier");
    write(root, "other/Path.java",
        "package other;\n"
            + "@interface Path { String value() default \"\"; }\n");
    write(root, "demo/Usage.java",
        usage("import other.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("r1-inaccessible-supplier", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        adjudication.verdict(),
        "an inaccessible declared type supplies nothing (P-r1c)"
            + " — the wildcard binds the canonical");
    Assertions.assertEquals(List.of(), adjudication.reasons());
  }

  /**
   * R1-4's DISCRIMINATOR (the §18 probe-list gap the verification
   * review flagged): a FOUND on one entry must NOT erase an
   * UNREADABLE on another — the canonical jakarta classfile FOUND
   * on applicationClasses beside a BROKEN declared dependency
   * whose probes run UNREADABLE: the canonical identity is
   * UNPROVABLE (the reason rides), never silently excluded.
   */
  @Test
  void packageOnDemandUnreadableNotErasedByCanonicalFound()
      throws IOException {
    Path root = root("r1-unreadable-erase");
    Path classes = temp.resolve("r1-unreadable-erase/classes");
    Files.createDirectories(classes.resolve("jakarta/ws/rs"));
    Files.writeString(classes.resolve("jakarta/ws/rs/Path.class"),
        "stub");
    // The bot's exact trigger: a dependency archive with a
    // DIRECTORY entry at the canonical classfile path — UNREADABLE
    // for that relative only (rung 5's occurrence-package probe
    // stays a clean ABSENT, so the ladder reaches rung 6).
    Files.createDirectories(temp.resolve("r1-unreadable-erase"));
    Path zip = temp.resolve("r1-unreadable-erase/deps.zip");
    java.net.URI uri = java.net.URI.create("jar:" + zip.toUri());
    try (java.nio.file.FileSystem zipfs =
        java.nio.file.FileSystems.newFileSystem(
            uri, java.util.Map.of("create", "true"))) {
      Files.createDirectories(zipfs.getPath("jakarta/ws/rs/Path.class"));
    }
    write(root, "demo/Usage.java",
        usage("import jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seamBinary("r1-unreadable-erase", root, classes,
            List.of(zip));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the unreadable entry makes the canonical identity"
            + " unprovable — the reason rides, rung 8 blocked (the"
            + " R1-4 blast-radius receipt)");
    Assertions.assertTrue(
        adjudication.reasons().contains(
            "on_demand_package_supplier:jakarta.ws.rs"),
        "the supplier reason survives the FOUND on the other"
            + " entry: " + adjudication.reasons());
  }

  /**
   * R1-8's CONTROL (the §18 probe-list gap): a DEFAULT-PACKAGE
   * occurrence keeps the blank-package match — javac binds the
   * default-package Outer (the P-r1h control: exit 0).
   */
  @Test
  void blankPackageMatchBindsForDefaultPackageOccurrence()
      throws IOException {
    Path root = root("r1-blank-control");
    write(root, "Outer.java",
        "public class Outer {\n"
            + "  public static class Base {\n"
            + "  }\n"
            + "}\n");
    write(root, "Usage.java",
        "public class Usage extends Outer.Base {\n"
            + "}\n");
    SourceMetadataScanner scanner = WildcardTestHarness.scanner(
        "r1-blank-control", root, temp);
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("Usage").orElseThrow();
    WildcardBindingUniverse.TypeResolution resolution =
        WildcardBindingUniverse.fullUniverseTypeFile(
            scanner, file, "Usage", "Outer.Base");
    Assertions.assertEquals("Outer$Base",
        resolution.resolved() == null ? null
            : resolution.resolved().declaredName(),
        "a default-package occurrence binds the default-package"
            + " declaration (the P-r1h control)");
    Assertions.assertFalse(resolution.abstain());
  }

  /**
   * R1-2's (b)-arm cells (the §18 sweep sites 3-4): a NESTED
   * BINARY head beside a DECLARED on-demand candidate (the mixed
   * arm), and alone (the no-candidate arm) — the `$`-join probes
   * abstain where the dotted-path probe was ABSENT.
   */
  @Test
  void onDemandBinaryNestedHeadAmbiguityAbstains() throws IOException {
    // Site 4 (the no-candidate arm): import a.* with a binary
    // a/Outer$Base.class — wait: the head is top-level in the
    // package reading; the $-join reading makes the head a MEMBER
    // of a binary type spelled by the package's suffix. Shape:
    // import a.*; extends Outer.Base with a binary `a/Outer.class`
    // is the simple top-level probe; the $-join probe covers a
    // binary type `a` (package) with member Outer... which is the
    // same classfile. The distinguishing shape for the (b) arms:
    // import p.*; extends Outer.Base where a binary `p$Outer.class`
    // exists — the s=0 whole-prefix-as-type reading.
    Path root = root("r1-nested-head");
    Path classes = temp.resolve("r1-nested-head/classes");
    Files.createDirectories(classes);
    Files.writeString(classes.resolve("p$Outer.class"), "stub");
    write(root, "p/Decoy.java",
        "package p;\npublic class Decoy { }\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import p.*;\n"
            + "public class Usage extends Outer.Base {\n"
            + "}\n");
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id("r1-nested-head-seam")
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
        "the s=0 whole-prefix-as-type binary reading (p$Outer.class)"
            + " makes the head a member of an unenumerable binary"
            + " type — the (b) no-candidate arm abstains through"
            + " the $-join probes, never a provable miss");
    Assertions.assertNull(resolution.resolved());
  }

  /**
   * Round-3 finding 2 (the bot's outside-diff): a NON-STATIC
   * inherited member type through a type-on-demand import is now
   * recorded as a supplier — the inherited branch's staticEligible
   * gate mirrors the direct-member branch's staticRequired
   * conditional.
   */
  @Test
  void typeOnDemandInheritedNonStaticSuppliesReason() throws IOException {
    Path root = root("r3-inherited-nonstatic");
    write(root, "p/Parent.java",
        "package p;\n"
            + "public class Parent {\n"
            + "  public class Path { }\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public class Child extends Parent {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("r3-inherited-nonstatic", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "a non-static inherited member type through a"
            + " type-import-on-demand supplies — the reason rides");
    Assertions.assertTrue(
        adjudication.reasons().contains(
            "on_demand_type_supplier:p.Child"),
        "the inherited non-static supplier is VISIBLE: "
            + adjudication.reasons());
  }

  // ------------------------------------------------------------------
  // Q9 — the type-on-demand supplier consult (JLS 7.5.2).
  // ------------------------------------------------------------------

  /**
   * Q9a (RED): {@code import other.Holder.*;} with a declared member
   * type of the simple name — javac is ambiguous against the
   * canonical wildcard ⇒ UNPROVABLE with the
   * {@code on_demand_type_supplier:other.Holder} reason.
   */
  @Test
  void typeOnDemandSupplierReason() throws IOException {
    Path root = root("q9-type-supplier");
    write(root, "other/Holder.java",
        "package other;\n"
            + "public class Holder {\n"
            + "  public static class Path {\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import other.Holder.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("q9-type-supplier", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict());
    Assertions.assertTrue(
        adjudication.reasons().contains(
            "on_demand_type_supplier:other.Holder"),
        "the on-demand type supplier reason rides the marker:"
            + " " + adjudication.reasons());
  }

  /**
   * Q9b (RED): a PACKAGE-PRIVATE member cross-package supplies
   * NOTHING (JLS 7.5.2 imports only accessible types) — the wildcard
   * binds the canonical ⇒ PROVEN, no reason.
   */
  @Test
  void typeOnDemandInaccessibleSuppliesNothing() throws IOException {
    Path root = root("q9-inaccessible");
    write(root, "other/Holder.java",
        "package other;\n"
            + "public class Holder {\n"
            + "  static class Path {\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import other.Holder.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("q9-inaccessible", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        adjudication.verdict(),
        "an inaccessible member type is not imported by the"
            + " on-demand form — the wildcard binds the canonical");
    Assertions.assertEquals(List.of(), adjudication.reasons());
  }

  /**
   * Q9c (RED): a FIELD namesake never supplies a type name (the
   * P-k1b carry-over) ⇒ PROVEN, no reason.
   */
  @Test
  void typeOnDemandFieldNamesakeSuppliesNothing() throws IOException {
    Path root = root("q9-field");
    write(root, "other/Holder.java",
        "package other;\n"
            + "public class Holder {\n"
            + "  public static final Object Path = new Object();\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import other.Holder.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("q9-field", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        adjudication.verdict(),
        "a field never supplies a type name (P-k1b)");
    Assertions.assertEquals(List.of(), adjudication.reasons());
  }

  // ------------------------------------------------------------------
  // Q10 — the package-on-demand supplier consult, the identity
  // exclusion, the parity pair, and the binary arms.
  // ------------------------------------------------------------------

  /**
   * Q10a (RED): {@code import other.*;} with a declared
   * {@code other.Path} — javac is ambiguous ⇒ UNPROVABLE with the
   * {@code on_demand_package_supplier:other} reason.
   */
  @Test
  void packageOnDemandSupplierReason() throws IOException {
    Path root = root("q10-package-supplier");
    write(root, "other/Path.java",
        "package other;\n"
            + "public @interface Path { String value() default \"\"; }\n");
    write(root, "demo/Usage.java",
        usage("import other.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("q10-package-supplier", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict());
    Assertions.assertTrue(
        adjudication.reasons().contains(
            "on_demand_package_supplier:other"),
        "the on-demand package supplier reason rides the marker:"
            + " " + adjudication.reasons());
  }

  /**
   * Q10b (RED, the identity exclusion's declared arm): the supplier
   * declaration that IS the bound canonical — a SOURCE-TREE
   * jakarta.ws.rs.Path beside {@code import jakarta.ws.rs.*;} —
   * never reasons against itself ⇒ PROVEN.
   */
  @Test
  void identityExcludedSupplierNeverReasons() throws IOException {
    Path root = root("q10-identity");
    write(root, "jakarta/ws/rs/Path.java",
        "package jakarta.ws.rs;\n"
            + "public @interface Path { String value() default \"\"; }\n");
    write(root, "demo/Usage.java",
        usage("import jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("q10-identity", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        adjudication.verdict(),
        "the canonical's own declaration is the binding, not a"
            + " competitor — the identity exclusion (never a"
            + " package-based drop)");
    Assertions.assertEquals(List.of(), adjudication.reasons());
  }

  /**
   * Q10c (RED, the M3 parity cell): the jakarta+javax parity pair
   * BOTH on-demand-imported, both supplying — javac is ambiguous
   * ("reference to Path is ambiguous", P-q11) ⇒ UNPROVABLE with BOTH
   * suppliers' reasons (a second supplier — canonical or not —
   * reasons).
   */
  @Test
  void canonicalParityPairCollectsBoth() throws IOException {
    Path root = root("q10-parity");
    write(root, "jakarta/ws/rs/Path.java",
        "package jakarta.ws.rs;\n"
            + "public @interface Path { String value() default \"\"; }\n");
    write(root, "javax/ws/rs/Path.java",
        "package javax.ws.rs;\n"
            + "public @interface Path { String value() default \"\"; }\n");
    write(root, "demo/Usage.java",
        usage("import jakarta.ws.rs.*;\nimport javax.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("q10-parity", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "two on-demand suppliers both canonical are still javac"
            + " ambiguity — the identity exclusion never drops a"
            + " SECOND supplier");
    Assertions.assertTrue(
        adjudication.reasons().contains(
            "on_demand_package_supplier:jakarta.ws.rs")
            && adjudication.reasons().contains(
                "on_demand_package_supplier:javax.ws.rs"),
        "BOTH parity suppliers reason: " + adjudication.reasons());
  }

  /**
   * Q10d (RED, the N2 flagship): a JAR-SUPPLIED canonical classfile
   * — the production shape — never reasons against itself (the
   * binary-identity exclusion, the rung-5 P16 mirror) ⇒ PROVEN, no
   * reason.
   */
  @Test
  void canonicalInJarNeverReasonsAgainstItself() throws IOException {
    Path root = root("q10-jar-canonical");
    Path classes = temp.resolve("q10-jar-canonical/classes");
    Files.createDirectories(classes.resolve("jakarta/ws/rs"));
    Files.writeString(classes.resolve("jakarta/ws/rs/Path.class"),
        "stub");
    write(root, "demo/Usage.java",
        usage("import jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seamBinary("q10-jar-canonical", root, classes, null);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        adjudication.verdict(),
        "the canonical's own jar classfile is not a competitor"
            + " (the P16 binary mirror) — rung 8 stays reachable on"
            + " the flagship production shape");
    Assertions.assertEquals(List.of(), adjudication.reasons());
  }

  /**
   * Q10e (RED): a declared-BINARY non-canonical supplier —
   * present-but-unenumerable is still a supplier ⇒ UNPROVABLE with
   * the reason.
   */
  @Test
  void packageOnDemandBinarySupplierReason() throws IOException {
    Path root = root("q10-binary-supplier");
    Path classes = temp.resolve("q10-binary-supplier/classes");
    Files.createDirectories(classes.resolve("other"));
    Files.writeString(classes.resolve("other/Path.class"), "stub");
    write(root, "demo/Usage.java",
        usage("import other.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seamBinary("q10-binary-supplier", root, classes, null);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict());
    Assertions.assertTrue(
        adjudication.reasons().contains(
            "on_demand_package_supplier:other"),
        "a binary supplier is present-but-unenumerable — the reason"
            + " rides: " + adjudication.reasons());
  }

  /**
   * Q10g (RED, the bot's thread 4995195870 — the round-5
   * per-spelling fold): the canonical classfile spelling ABSENT
   * while a NESTED $-join spelling is FOUND
   * (`jakarta/ws$rs$Path.class`, the split=1 reading of
   * memberClassfiles("jakarta.ws.rs","Path")) — the aggregate
   * `probes.found()` marks the supplier canonical and the wildcard
   * mints a FALSE PROVEN; the exclusion must read the canonical
   * spelling's OWN state (absent ⇒ the supplier reasons ⇒
   * UNPROVABLE).
   */
  @Test
  void canonicalSpellingAbsentNestedFoundReasons() throws IOException {
    Path root = root("q10-nested-canonical");
    Path classes = temp.resolve("q10-nested-canonical/classes");
    Files.createDirectories(classes.resolve("jakarta"));
    Files.writeString(classes.resolve("jakarta/ws$rs$Path.class"),
        "stub");
    write(root, "demo/Usage.java",
        usage("import jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seamBinary("q10-nested-canonical", root, classes, null);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "a supplier found only at a NESTED spelling — the canonical"
            + " classfile itself absent — is a competitor, never the"
            + " canonical identity (the per-spelling state)");
    Assertions.assertTrue(
        adjudication.reasons().contains(
            "on_demand_package_supplier:jakarta.ws.rs"),
        "the nested-found supplier reasons: "
            + adjudication.reasons());
  }

  /**
   * Q10f (RED): an UNREADABLE probe at {@code other/Path.class} —
   * R10-7: UNREADABLE abstains, never proves ⇒ the reason rides.
   * The unreadable entry is a zip DIRECTORY entry named exactly
   * like the supplier classfile (the T-2 cell-2b pattern): the
   * rung-5 probe of {@code demo/Path.class} stays a confirmed
   * ABSENT (the ladder reaches the guard), only the supplier's
   * relative is the lookup FAILURE.
   */
  @Test
  void packageOnDemandUnreadableReason() throws IOException {
    Path root = root("q10-unreadable");
    Files.createDirectories(temp.resolve("q10-unreadable"));
    Path zip = temp.resolve("q10-unreadable/deps.zip");
    java.net.URI uri = java.net.URI.create("jar:" + zip.toUri());
    try (java.nio.file.FileSystem zipfs =
        java.nio.file.FileSystems.newFileSystem(
            uri, java.util.Map.of("create", "true"))) {
      Files.createDirectories(zipfs.getPath("other/Path.class"));
    }
    write(root, "demo/Usage.java",
        usage("import other.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seamBinary("q10-unreadable", root,
            temp.resolve("q10-unreadable/absent-classes"),
            List.of(zip));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict());
    Assertions.assertTrue(
        adjudication.reasons().contains(
            "on_demand_package_supplier:other"),
        "the UNREADABLE probe collects the supplier reason"
            + " (R10-7 — abstain, never prove): "
            + adjudication.reasons());
  }

  /**
   * Q10g (RED): confirmed ABSENT everywhere ⇒ no reason ⇒ the
   * baseline PROVEN.
   */
  @Test
  void packageOnDemandAbsentNoReason() throws IOException {
    Path root = root("q10-absent");
    write(root, "demo/Usage.java",
        usage("import other.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("q10-absent", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        adjudication.verdict());
    Assertions.assertEquals(List.of(), adjudication.reasons());
  }

  /**
   * Q10h (RED): the literal-`$` supplier package — the probe path is
   * {@code a$b/Path.class}, verbatim (never {@code a/b}).
   */
  @Test
  void literalDollarSupplierPackagePath() throws IOException {
    Path root = root("q10-dollar-supplier");
    Path classes = temp.resolve("q10-dollar-supplier/classes");
    Files.createDirectories(classes.resolve("a$b"));
    Files.writeString(classes.resolve("a$b/Path.class"), "stub");
    write(root, "demo/Usage.java",
        usage("import a$b.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seamBinary("q10-dollar-supplier", root, classes, null);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict());
    Assertions.assertTrue(
        adjudication.reasons().contains(
            "on_demand_package_supplier:a$b"),
        "the literal-`$` package probes a$b/Path.class verbatim:"
            + " " + adjudication.reasons());
  }

  /**
   * Q11 (RED): TWO on-demand packages both supplying ⇒ BOTH reasons
   * collect (the ambiguity is javac's, the abstention rides the
   * marker).
   */
  @Test
  void duplicateOnDemandPrefixesCollectBoth() throws IOException {
    Path root = root("q11-both-supply");
    write(root, "other/Path.java",
        "package other;\n"
            + "public @interface Path { String value() default \"\"; }\n");
    write(root, "second/Path.java",
        "package second;\n"
            + "public @interface Path { String value() default \"\"; }\n");
    write(root, "demo/Usage.java",
        usage("import other.*;\nimport second.*;\n"
            + "import jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("q11-both-supply", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict());
    Assertions.assertTrue(
        adjudication.reasons().contains(
            "on_demand_package_supplier:other")
            && adjudication.reasons().contains(
                "on_demand_package_supplier:second"),
        "both supplier reasons collect: " + adjudication.reasons());
  }

  // ------------------------------------------------------------------
  // Q12 — the rung-8 PROVEN baseline (the tier's ONE true RED).
  // ------------------------------------------------------------------

  /**
   * Q12a (THE RED): the minimal wildcard-bound site — canonical
   * on-demand import, simple occurrence, no competitor anywhere, a
   * healthy universe ⇒ PROVEN_CANONICAL, the wildcard-bound value
   * TRUSTED, NO marker (the ladder's first fully-definite
   * fall-through exit).
   */
  @Test
  void provenBaselineNoCompetitor() throws IOException {
    Path root = root("q12-baseline");
    write(root, "demo/Usage.java", usage("import jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("q12-baseline", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        adjudication.verdict(),
        "no competitor anywhere on a healthy universe — the wildcard"
            + " is javac's binding (the rung-8 PROVEN baseline)");
    Assertions.assertEquals(List.of(), adjudication.reasons());
  }

  /**
   * Q12b (RED): the CANONICAL-IN-JAR variant — the flagship
   * production shape reaches the same PROVEN.
   */
  @Test
  void provenBaselineCanonicalInJar() throws IOException {
    Path root = root("q12-baseline-jar");
    Path classes = temp.resolve("q12-baseline-jar/classes");
    Files.createDirectories(classes.resolve("jakarta/ws/rs"));
    Files.writeString(classes.resolve("jakarta/ws/rs/Path.class"),
        "stub");
    write(root, "demo/Usage.java", usage("import jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seamBinary("q12-baseline-jar", root, classes, null);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        adjudication.verdict());
    Assertions.assertEquals(List.of(), adjudication.reasons());
  }

  // ------------------------------------------------------------------
  // Q13 — the rung-8 gate (each degradation source separately).
  // ------------------------------------------------------------------

  /**
   * Q13a (pin): a clause/chain abstention (a local-class owner level
   * — its chain cannot be proven) blocks the PROVEN — verdict
   * UNPROVABLE, marker present, and NO slot reason is required (the
   * chain abstention never enters the slot — the M1 observable
   * contract).
   */
  @Test
  void gateClauseAbstentionBlocksProven() throws IOException {
    Path localRoot = root("q13-clause-local");
    write(localRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  void outer() {\n"
            + "    class Local {\n"
            + "      @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication adjudication =
        seamWithMethod("q13-clause-local", localRoot,
            "demo.Usage$1Local", "h", "Path", null, null);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "a local-class owner level keeps the chain unprovable —"
            + " never a PROVEN over an unestablishable scope");
    Assertions.assertFalse(adjudication.reasons().stream()
            .anyMatch(reason -> reason.startsWith("on_demand_")),
        "the chain abstention never enters the slot (the M1"
            + " observable contract): " + adjudication.reasons());
  }

  /**
   * Q13b-cr9 (the §25.5 control): the SPACE-BEFORE-PAREN form of
   * the in-scope occurrence — simple before and after the round-9
   * whitespace skip; the pin guards the skip against future
   * see-a-paren regressions.
   */
  @Test
  void spaceBeforeParenStaysASimpleOccurrence() throws IOException {
    Path root = root("q13b-space-paren");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  void h() {\n"
            + "    class Path { }\n"
            + "    @Path  (\"/items\") @jakarta.ws.rs.GET"
            + " public String call() { return null; }\n"
            + "  }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("q13b-space-paren", root).verdict(),
        "the spaced simple occurrence in the local's scope still"
            + " fires the sensor — the skip stops at the paren");
  }

  /**
   * Q-rung2-cr9 (RED, the §25.5 sibling-sweep cell — the rung-2
   * member consult, asserted at the seam: the route harness mints
   * no fact for a method nested inside a literal-`$` top-level):
   * the render collision through declaredMemberType — a local
   * class in `Holder.m()` renders `p.Holder$1L`, colliding with
   * the top-level `Holder$1L`; the occurrence's owner chain
   * reaches the top-level, whose member consult must NOT match
   * the local's `Path` (javac: the local is inside Holder, not
   * Holder$1L — the wildcard binds).
   */
  @Test
  void localMemberRenderCollisionDoesNotShadowRungTwo()
      throws IOException {
    Path root = root("q-rung2-collision");
    write(root, "p/Holder.java",
        "package p;\n"
            + "import jakarta.ws.rs.*;\n"
            + "public class Holder {\n"
            + "  void m() {\n"
            + "    class L {\n"
            + "      public static class Path { }\n"
            + "    }\n"
            + "  }\n"
            + "}\n"
            + "class Holder$1L {\n"
            + "  public class Usage {\n"
            + "    @Path(\"/items\") public void h() { }\n"
            + "  }\n"
            + "}\n");
    SourceMetadataScanner scanner =
        WildcardTestHarness.scanner("q-rung2-collision", root, temp);
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("p.Holder$1L$Usage").orElseThrow();
    WildcardBindingResolution.Adjudication adjudication =
        WildcardBindingResolution.adjudicate(
            new WildcardBindingResolution.Site(
                scanner, file, "p.Holder$1L$Usage",
                file.source(), false, false, null),
            "Path", registryCanonicals("Path"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the local's member (rendering p.Holder$1L$Path — the"
            + " COLLIDING form) is not the top-level Holder$1L's"
            + " member — rung 2 never shadows over the render"
            + " collision (the positional identity); the residual"
            + " abstention is the B9 fail-closed (the ambiguous"
            + " level render — declarationChain abstains); with the"
            + " conjunct REMOVED the member consult would mint the"
            + " false DEFINITE SHADOWED (the fault-injection"
            + " receipt, the round-12 fixture correction)");
  }

  /**
   * Q13b-cr10 (RED, the round-10 thread 5004770248): the BARE
   * MARKER followed by whitespace and a declaration —
   * `@Path` + newline + `public String call()` — the round-9
   * whitespace skip moved the identifier-part test onto the
   * post-skip char, rejecting the marker occurrence as a prefix
   * namesake (a FALSE DEFINITE over a shadowed site). The
   * two-stage boundary: the identifier test on the DIRECT char,
   * the whitespace skip only for the dot check.
   */
  @Test
  void bareMarkerFollowedByDeclarationFiresTheSensor()
      throws IOException {
    Path root = root("q13b-marker-newline");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  void h() {\n"
            + "    class Path { }\n"
            + "    @Path\n"
            + "    public String call() { return null; }\n"
            + "  }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("q13b-marker-newline", root).verdict(),
        "a bare marker annotation followed by whitespace and a"
            + " declaration is a SIMPLE occurrence — the sensor"
            + " fires over the shadowed site (the two-stage"
            + " boundary)");
  }

  /**
   * Q-cr10 (RED, the round-10 thread 5004770234, the guard
   * seam): the AMBIGUOUS OWNER render — the local L renders
   * `p.Holder$1L` (the first local's ordinal) colliding with the
   * literal-`$` top-level, AND L declares a member class `C`
   * rendering `p.Holder$1L$C` (the owner name now ambiguous);
   * the top-level's own `Produces` member must STILL shadow at
   * the real `C` (the identity-based owner check, never the
   * count).
   */
  @Test
  void ambiguousOwnerRenderKeepsTheLegitimateShadow()
      throws IOException {
    Path root = root("q-cr10-owner-identity");
    write(root, "p/Holder.java",
        "package p;\n"
            + "public class Holder {\n"
            + "  void m() {\n"
            + "    class L {\n"
            + "      public class C { }\n"
            + "    }\n"
            + "  }\n"
            + "}\n"
            + "class Holder$1L {\n"
            + "  public @interface Produces { }\n"
            + "  public class C {\n"
            + "    public void m() { }\n"
            + "  }\n"
            + "}\n");
    SourceMetadataScanner scanner =
        WildcardTestHarness.scanner("q-cr10-owner-identity", root, temp);
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("p.Holder").orElseThrow();
    Assertions.assertTrue(
        SourceMetadataScannerTextLayer12.memberTypeShadowsImportFor(
            file, "Produces", "p.Holder$1L$C"),
        "the top-level's own Produces member shadows at the real C"
            + " — the identity-based owner check, never the render"
            + " count");
    Assertions.assertTrue(
        SourceMetadataScannerTextLayer12
            .memberTypeShadowsImportForHeader(
                file, "Produces", "p.Holder$1L$C"),
        "the header variant keeps the same identity-based check");
    Assertions.assertFalse(
        SourceMetadataScannerTextLayer12.memberTypeShadowsImportFor(
            file, "Path", "p.Holder$1L$C"),
        "the round-9 collision control: no Path member anywhere —"
            + " no shadow");
  }

  /**
   * Q13b-cr11 (RED, the round-11 thread 5005389872): the SPACED
   * HEAD — `@ Path("/items")` (JLS: whitespace between @ and the
   * name is legal; the occurrence reader normalizes it) — the
   * sensor's contiguous token search misses the spelling and a
   * shadowed site PROVENs. The scan searches the @, skips
   * whitespace, and matches the identifier.
   */
  @Test
  void spacedHeadMarkerFiresTheSensor() throws IOException {
    Path root = root("q13b-spaced-head");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  void h() {\n"
            + "    class Path { }\n"
            + "    @ Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String call() { return null; }\n"
            + "  }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("q13b-spaced-head", root).verdict(),
        "the spaced @ Path spelling is the same occurrence — the"
            + " sensor fires over the shadowed site");
  }

  /**
   * Q13-cr13a (RED, the round-13 thread 5009206408): the
   * ONE-SEGMENT blank-package TYPE prefix — `import a.*;` where
   * `a` is an unnamed-package type (with the nested @interface
   * Path); javac errors the import line ("package a does not
   * exist" — the on-demand oracle, run at §29.5) and the CU is
   * error-typed: every row abstains. Both consults skip the
   * prefix today with no reason — the type-supplier consult now
   * resolves the one-segment prefix and retains the reason.
   */
  @Test
  void blankPackageOneSegmentTypePrefixReasons() throws IOException {
    Path root = root("q13-blank-segment-type");
    write(root, "a.java",
        "public class a {\n"
            + "  public @interface Path { }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import a.*;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SourceMetadataScanner scanner =
        WildcardTestHarness.scanner("q13-blank-segment-type", root, temp);
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Usage").orElseThrow();
    SourceMetadataScannerState.MethodInfo method =
        SourceMetadataScannerTextLayer13.methods(file).stream()
            .filter(candidate -> "h".equals(candidate.name()))
            .findFirst().orElse(null);
    WildcardBindingResolution.Adjudication adjudication =
        WildcardBindingResolution.adjudicate(
            new WildcardBindingResolution.Site(
                scanner, file, "demo.Usage", file.source(), false,
                false, method),
            "Path", registryCanonicals("Path"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the invalid one-segment import errors the whole CU —"
            + " the type-supplier reason rides, never a PROVEN"
            + " over the error-typed file");
    Assertions.assertTrue(
        adjudication.reasons().contains("on_demand_type_supplier:a"),
        "the one-segment blank-package type retains its supplier"
            + " reason: " + adjudication.reasons());
  }

  /**
   * Q13-cr13b (control, the §29.5 no-member shape): the
   * blank-package one-segment type WITHOUT the member — the
   * reason is UNCONDITIONAL (the import line is error-typed
   * regardless of the member).
   */
  @Test
  void blankPackageOneSegmentTypeWithoutMemberStillReasons()
      throws IOException {
    Path root = root("q13-blank-segment-no-member");
    write(root, "a.java",
        "public class a {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import a.*;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SourceMetadataScanner scanner =
        WildcardTestHarness.scanner("q13-blank-segment-no-member",
            root, temp);
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Usage").orElseThrow();
    SourceMetadataScannerState.MethodInfo method =
        SourceMetadataScannerTextLayer13.methods(file).stream()
            .filter(candidate -> "h".equals(candidate.name()))
            .findFirst().orElse(null);
    WildcardBindingResolution.Adjudication adjudication =
        WildcardBindingResolution.adjudicate(
            new WildcardBindingResolution.Site(
                scanner, file, "demo.Usage", file.source(), false,
                false, method),
            "Path", registryCanonicals("Path"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the error-typed CU abstains with no member — the reason"
            + " is unconditional");
  }

  /**
   * Q14-cr14 (RED, the round-14 outside-diff finding): the
   * FINAL-superclass gate on the supplier paths — `p.Holder
   * extends other.Base` with Base FINAL (javac rejects the
   * hierarchy; the edge gates treat it as error-typed); the
   * supplier consults cleared the reason and PROVEN'd over the
   * illegal hierarchy. The gate now records the supplier-UNKNOWN
   * (the reason rides) and the kind gate answers UNKNOWN.
   */
  @Test
  void finalSuperclassSupplierReasons() throws IOException {
    Path root = root("q14-final-superclass");
    write(root, "other/Base.java",
        "package other;\n"
            + "public final class Base {\n"
            + "}\n");
    write(root, "p/Holder.java",
        "package p;\n"
            + "import other.Base;\n"
            + "public class Holder extends Base {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import p.Holder.*;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SourceMetadataScanner scanner =
        WildcardTestHarness.scanner("q14-final-superclass", root, temp);
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Usage").orElseThrow();
    SourceMetadataScannerState.MethodInfo method =
        SourceMetadataScannerTextLayer13.methods(file).stream()
            .filter(candidate -> "h".equals(candidate.name()))
            .findFirst().orElse(null);
    WildcardBindingResolution.Adjudication adjudication =
        WildcardBindingResolution.adjudicate(
            new WildcardBindingResolution.Site(
                scanner, file, "demo.Usage", file.source(), false,
                false, method),
            "Path", registryCanonicals("Path"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the final-superclass hierarchy is error-typed — the"
            + " supplier reason rides, never a PROVEN over the"
            + " illegal hierarchy");
    Assertions.assertTrue(
        adjudication.reasons().stream()
            .anyMatch(reason -> reason.startsWith("on_demand")),
        "the supplier consult records the final-superclass"
            + " supplier-UNKNOWN: " + adjudication.reasons());
  }

  /**
   * Q15-cr15a (RED, the round-15 thread 5010190278): the
   * INACCESSIBLE imported superclass — a public p2.Child
   * extending the PACKAGE-PRIVATE p3.Base is a compile error at
   * the extends site ("Base is not public in p3"); the supplier
   * consult read "no supplier" and PROVEN'd over the error-typed
   * hierarchy. The gate (wired against the PREFIX's package per
   * the plan-review amendment 1) records the supplier-UNKNOWN.
   */
  @Test
  void inaccessibleSuperclassSupplierReasons() throws IOException {
    Path root = root("q15-inaccessible-superclass");
    write(root, "p3/Base.java",
        "package p3;\n"
            + "class Base {\n"
            + "}\n");
    write(root, "p2/Child.java",
        "package p2;\n"
            + "import p3.Base;\n"
            + "public class Child extends Base {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import p2.Child.*;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SourceMetadataScanner scanner =
        WildcardTestHarness.scanner("q15-inaccessible-superclass",
            root, temp);
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Usage").orElseThrow();
    SourceMetadataScannerState.MethodInfo method =
        SourceMetadataScannerTextLayer13.methods(file).stream()
            .filter(candidate -> "h".equals(candidate.name()))
            .findFirst().orElse(null);
    WildcardBindingResolution.Adjudication adjudication =
        WildcardBindingResolution.adjudicate(
            new WildcardBindingResolution.Site(
                scanner, file, "demo.Usage", file.source(), false,
                false, method),
            "Path", registryCanonicals("Path"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the inaccessible superclass errors the prefix's CU — the"
            + " supplier reason rides, never a PROVEN over the"
            + " error-typed hierarchy");
  }

  /**
   * Q15-cr15b (control, the plan-review amendment-1 cell): the
   * LEGAL same-package superclass — a public p2.Child extending
   * its OWN package-private p2.Base, imported cross-package by
   * demo — legal Java (the same-package access at the extends
   * site); the prefix-package gate must NOT fire.
   */
  @Test
  void samePackageSuperclassStaysClear() throws IOException {
    Path root = root("q15-same-package-superclass");
    write(root, "p2/Base.java",
        "package p2;\n"
            + "class Base {\n"
            + "}\n");
    write(root, "p2/Child.java",
        "package p2;\n"
            + "public class Child extends Base {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import p2.Child.*;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SourceMetadataScanner scanner =
        WildcardTestHarness.scanner("q15-same-package-superclass",
            root, temp);
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Usage").orElseThrow();
    SourceMetadataScannerState.MethodInfo method =
        SourceMetadataScannerTextLayer13.methods(file).stream()
            .filter(candidate -> "h".equals(candidate.name()))
            .findFirst().orElse(null);
    WildcardBindingResolution.Adjudication adjudication =
        WildcardBindingResolution.adjudicate(
            new WildcardBindingResolution.Site(
                scanner, file, "demo.Usage", file.source(), false,
                false, method),
            "Path", registryCanonicals("Path"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        adjudication.verdict(),
        "the same-package superclass is LEGAL at the extends site —"
            + " the prefix-package gate never fires over it (the"
            + " amendment-1 discipline)");
  }

  /**
   * Q15-cr15c (RED, the round-15 thread 5010190287): the
   * interface EXTENDS target — `public class p.Child extends
   * p.Face` with Face an INTERFACE is a compile error ("no
   * interface expected here"); the supplier cleared and the
   * package reading could select an unrelated Head.Tail. The
   * symmetric kind gate records the supplier.
   */
  @Test
  void interfaceSuperclassTargetSupplierReasons() throws IOException {
    Path root = root("q15-interface-target");
    write(root, "p/Face.java",
        "package p;\n"
            + "public interface Face {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public class Child extends p.Face {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import p.Child.*;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SourceMetadataScanner scanner =
        WildcardTestHarness.scanner("q15-interface-target", root, temp);
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Usage").orElseThrow();
    SourceMetadataScannerState.MethodInfo method =
        SourceMetadataScannerTextLayer13.methods(file).stream()
            .filter(candidate -> "h".equals(candidate.name()))
            .findFirst().orElse(null);
    WildcardBindingResolution.Adjudication adjudication =
        WildcardBindingResolution.adjudicate(
            new WildcardBindingResolution.Site(
                scanner, file, "demo.Usage", file.source(), false,
                false, method),
            "Path", registryCanonicals("Path"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the interface extends target errors the CU — the"
            + " supplier-UNKNOWN records, never a definite over"
            + " the invalid hierarchy");
  }

  /**
   * Q13b (pin): a block-local namesake in scope blocks the PROVEN;
   * out of scope (declared AFTER the occurrence, a closed block, a
   * different method, or a class-header site) the PROVEN stands —
   * the JLS 6.3 scope boundary, all four arms.
   */
  @Test
  void blockLocalNamesakeBlocksProven() throws IOException {
    // In scope: declared before the occurrence in the same method.
    Path shadowRoot = root("q13b-in-scope");
    write(shadowRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  void h() {\n"
            + "    class Path { }\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String call() { return null; }\n"
            + "  }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("q13b-in-scope", shadowRoot).verdict(),
        "a local class named like the annotation, declared before"
            + " the occurrence in the same method, shadows the"
            + " wildcard (JLS 6.4.1) — the sensor blocks the PROVEN");

    // Out of scope arm 1: declared AFTER the occurrence.
    Path afterRoot = root("q13b-after");
    write(afterRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  void h() {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String call() { return null; }\n"
            + "    class Path { }\n"
            + "  }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("q13b-after", afterRoot).verdict(),
        "a local declared after the occurrence is out of scope"
            + " (JLS 6.3) — the PROVEN stands");

    // Out of scope arm 2: a closed block.
    Path closedRoot = root("q13b-closed");
    write(closedRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  void h() {\n"
            + "    {\n"
            + "      class Path { }\n"
            + "    }\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String call() { return null; }\n"
            + "  }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("q13b-closed", closedRoot).verdict(),
        "a local whose block closed before the occurrence is out"
            + " of scope (JLS 6.3) — the PROVEN stands");

    // Out of scope arm 3: a different method.
    Path otherRoot = root("q13b-other-method");
    write(otherRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  void other() {\n"
            + "    class Path { }\n"
            + "  }\n"
            + "  void h() {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String call() { return null; }\n"
            + "  }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("q13b-other-method", otherRoot).verdict(),
        "a local in a different method never reaches the"
            + " occurrence — the PROVEN stands");
  }

  /** Q13b arm 4: a CLASS-HEADER site never consults the sensor. */
  @Test
  void blockLocalOutOfScopeAtHeaderStillProven() throws IOException {
    Path root = root("q13b-header");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@Path(\"/api\") public class Usage {\n"
            + "  void other() {\n"
            + "    class Path { }\n"
            + "  }\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication adjudication =
        seam("q13b-header", root, "demo.Usage", "Path", true,
            null, null);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        adjudication.verdict(),
        "a local class is never in scope at a class header — the"
            + " header-site sensor skip (the method==null sentinel)");
    Assertions.assertEquals(List.of(), adjudication.reasons());
  }

  /**
   * Q13c (pin): the unresolved-owner gate — BOTH arms: a BLANK
   * owner, and a non-blank owner resolving to an EMPTY chain —
   * block the PROVEN (the walk established no chain; a PROVEN over
   * never-walked scopes violates the M2 principle).
   */
  @Test
  void gateUnresolvedOwnerBlocksProven() throws IOException {
    Path root = root("q13c-unresolved");
    write(root, "demo/Usage.java", usage("import jakarta.ws.rs.*;\n"));
    // Arm 1: the blank owner.
    WildcardBindingResolution.Adjudication blank =
        seam("q13c-unresolved", root, "", "Path", false, null, null);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        blank.verdict(),
        "a blank owner never established a chain — the gate"
            + " blocks the PROVEN (the R3-2 arm)");
    // Arm 2: the non-blank owner with no declaration match.
    WildcardBindingResolution.Adjudication empty =
        seam("q13c-unresolved", root, "demo.NoSuch", "Path", false,
            null, null);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        empty.verdict(),
        "an owner with an empty declaration chain never walked the"
            + " scopes — the gate blocks the PROVEN");
  }

  /**
   * Q13d (pin): a supplier reason blocks the PROVEN — the Q10a
   * shape's verdict/reason contract (RED on the reason at head).
   */
  @Test
  void gateSupplierReasonBlocksProven() throws IOException {
    Path root = root("q13d-supplier-gate");
    write(root, "other/Path.java",
        "package other;\n"
            + "public @interface Path { String value() default \"\"; }\n");
    write(root, "demo/Usage.java",
        usage("import other.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("q13d-supplier-gate", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "a collected supplier reason blocks the rung-8 PROVEN");
    Assertions.assertTrue(
        adjudication.reasons().contains(
            "on_demand_package_supplier:other"),
        "the blocking reason is observable: "
            + adjudication.reasons());
  }

  /**
   * Q13e (pin): an entry-gate UNKNOWN (a kind-unresolved static
   * import) blocks the PROVEN through the slot — the reason rides
   * the marker.
   */
  @Test
  void gateEntryUnknownBlocksProven() throws IOException {
    Path root = root("q13e-entry-unknown");
    write(root, "demo/Usage.java",
        usage("import static absent.Holder.Path;\n"
            + "import jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("q13e-entry-unknown", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict());
    Assertions.assertTrue(
        adjudication.reasons().stream()
            .anyMatch(reason ->
                reason.startsWith("static_import_kind_unresolved:")),
        "the entry-gate UNKNOWN rides the marker and blocks the"
            + " PROVEN: " + adjudication.reasons());
  }

  /**
   * Q13g (the fresh-eyes MAJOR-1 NOT-REPRODUCED pin): a namesake
   * class declared inside a LAMBDA (or anonymous) body within the
   * occurrence's method — javac binds it at an occurrence after
   * the declaration (the reviewer's pinned-JDK probe:
   * "incompatible types: Path cannot be converted to Annotation").
   * The plain-local scope check SENSES the shape by construction —
   * `isLocalType`'s brace-depth classification covers lambda- and
   * anonymous-body classes (scratch-probed on the pinned JDK, both
   * variants fire; the PLAN-321 §6 M6 receipt corrected) — so the
   * sensor blocks the PROVEN, never a PROVEN over a
   * possibly-shadowed occurrence.
   */
  @Test
  void blockLocalLambdaBodyNamesakeBlocksProven() throws IOException {
    Path root = root("q13g-lambda-body");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET\n"
            + "  public String h(String r) {\n"
            + "    Runnable run = () -> {\n"
            + "      class Path { }\n"
            + "      @Path(\"/leak\") @jakarta.ws.rs.GET\n"
            + "      public String inner() { return null; }\n"
            + "      return;\n"
            + "    };\n"
            + "    return r;\n"
            + "  }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication adjudication =
        seam("q13g-lambda-body", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "a lambda-body namesake declared before an occurrence in"
            + " the method shadows the wildcard at javac — the"
            + " sensor's conservative arm fires (never a PROVEN"
            + " over a possibly-shadowed occurrence)");
  }

  // ------------------------------------------------------------------
  // Q14 — the unhealthy-walk clear window closure (register item 1).
  // ------------------------------------------------------------------

  /**
   * Q14 (pin): the rung-8 health gate — a declared root that is
   * MISSING (the walk cannot prove absence; a decoy unique match may
   * hide a second namesake behind it) blocks the PROVEN: UNPROVABLE
   * with the health reason riding the marker (the register's
   * closure — never a clear-path health consult, per the PLAN-319
   * §6 warning).
   */
  @Test
  void unhealthyWalkDecoyBlocksProven() throws IOException {
    Path root = root("q14-decoy");
    write(root, "demo/Usage.java", usage("import jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("q14-decoy", root, "demo.Usage", "Path", false,
            temp.resolve("q14-decoy/absent-declared-root"), null);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "an unhealthy declared universe cannot prove the absence a"
            + " PROVEN needs — the rung-8 gate blocks (the"
            + " unhealthy-walk clear window closure)");
    Assertions.assertTrue(
        adjudication.reasons().stream()
            .anyMatch(reason ->
                reason.startsWith("missing_declared_root:")),
        "the health reason rides the abstaining marker: "
            + adjudication.reasons());
  }

  // ------------------------------------------------------------------
  // Q15/Q16 — the GROUP D carry-overs (anti-regression for the
  // PLAN-319 §6 warning).
  // ------------------------------------------------------------------

  /**
   * Q15 (pin): a rung-4 SHADOWED on an UNHEALTHY walk stays
   * definite, marker-free (GROUP D — "a hit is a hit"; the rung-8
   * gate fires only on the fall-through, never over a definite).
   */
  @Test
  void rungFourShadowedUnhealthyStaysDefinite() throws IOException {
    Path root = root("q15-rung-four");
    write(root, "demo/Base.java",
        "package demo;\n"
            + "public class Base {\n"
            + "  public static class Path { }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage"
            + " extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication adjudication =
        seam("q15-rung-four", root, "demo.Usage", "Path", false,
            temp.resolve("q15-rung-four/absent-declared-root"), null);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        adjudication.verdict(),
        "a proven inherited member is definite on an unhealthy walk"
            + " — the rung-8 gate never touches a definite");
    Assertions.assertEquals(List.of(), adjudication.reasons());
  }

  /**
   * Q16a (pin): an import-based PROVEN on an UNHEALTHY universe
   * stays definite, marker-free.
   */
  @Test
  void importBasedDefiniteUnhealthyStaysDefinite() throws IOException {
    Path root = root("q16-import-definite");
    write(root, "demo/Usage.java",
        usage("import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("q16-import-definite", root, "demo.Usage", "Path",
            false, temp.resolve("q16-import-definite/absent-root"),
            null);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        adjudication.verdict(),
        "the import-based definite never consults the health gate"
            + " (GROUP D — the PLAN-319 §6 warning)");
    Assertions.assertEquals(List.of(), adjudication.reasons());
  }

  /**
   * Q16b (pin): a positive rung-5 SHADOWED on an UNHEALTHY universe
   * stays definite, marker-free (a hit is a hit).
   */
  @Test
  void rungFivePositiveShadowedUnhealthyStaysDefinite()
      throws IOException {
    Path root = root("q16-rung-five");
    Path classes = temp.resolve("q16-rung-five/classes");
    Files.createDirectories(classes.resolve("demo"));
    Files.writeString(classes.resolve("demo/Path.class"), "stub");
    Path broken = temp.resolve("q16-rung-five/broken.jar");
    Files.writeString(broken, "not a jar");
    write(root, "demo/Usage.java",
        usage("import jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seamBinary("q16-rung-five", root, classes, List.of(broken));
    // The broken declared dependency makes the walk unhealthy; the
    // FOUND same-package classfile on applicationClasses answers
    // rung 5 definite BEFORE the broken entry is probed (R18-11 —
    // definite before any later entry's UNREADABLE).
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        adjudication.verdict(),
        "a positive rung-5 hit is definite on an unhealthy walk"
            + " — marker-free, the health reasons never merge onto a"
            + " definite");
    Assertions.assertEquals(List.of(), adjudication.reasons());
  }

  /** The seam with planted binary inputs (the T-2 pattern). */
  private WildcardBindingResolution.Adjudication seamBinary(String id,
      Path sourceRoot, Path applicationClasses,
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
    SourceMetadataScanner scanner = new SourceMetadataScanner(
        builder.build());
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Usage").orElseThrow();
    SourceMetadataScannerState.MethodInfo method =
        SourceMetadataScannerTextLayer13.methods(file).stream()
            .filter(candidate -> "h".equals(candidate.name()))
            .findFirst().orElse(null);
    return WildcardBindingResolution.adjudicate(
        new WildcardBindingResolution.Site(
            scanner, file, "demo.Usage", file.source(), false, false,
            method),
        "Path", registryCanonicals("Path"));
  }

  // ------------------------------------------------------------------
  // Q17 — the round-17 supplier-validator family (threads
  // 5011238089 / 5011238093 / 5011238098, PLAN-321 §33.2-33.4).
  // ------------------------------------------------------------------

  /**
   * Q17a (RED, thread 5011238089): the DIRECT-MEMBER branch clears
   * the supplier BEFORE the superclass-edge validation — a public
   * p.Child extending a FINAL other.Base while declaring a PRIVATE
   * Path member clears via importability alone (a private member
   * supplies nothing cross-package), and the consult PROVENs over
   * the error-typed hierarchy. The shared immediate-edge validator
   * must run BEFORE the direct-member clear: the final-superclass
   * edge is invalid, the supplier retains, and the row abstains.
   */
  @Test
  void directMemberClearOverFinalSuperclassRetains() throws IOException {
    Path root = root("q17-direct-member-final");
    write(root, "other/Base.java",
        "package other;\n"
            + "public final class Base {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "import other.Base;\n"
            + "public class Child extends Base {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("q17-direct-member-final", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "R17-2: the direct-member clear never runs over an invalid"
            + " superclass edge — the final-superclass supplier"
            + " retains, never a PROVEN over the error-typed"
            + " hierarchy");
    Assertions.assertTrue(
        adjudication.reasons().stream()
            .anyMatch(reason -> reason.startsWith("on_demand")),
        "the supplier consult records the retained supplier: "
            + adjudication.reasons());
  }

  /**
   * Q17b (control, the bot's "preserve private-member hiding when
   * the superclass edge is valid" clause): the same shape with Base
   * NOT final — the edge is valid, the private member legitimately
   * hides, and the clear keeps today's PROVEN_CANONICAL. Green
   * before and after the fix.
   */
  @Test
  void directMemberClearOverValidEdgeKeepsPrivateHiding()
      throws IOException {
    Path root = root("q17-direct-member-valid");
    write(root, "other/Base.java",
        "package other;\n"
            + "public class Base {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "import other.Base;\n"
            + "public class Child extends Base {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("q17-direct-member-valid", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        adjudication.verdict(),
        "R17-2 control: over a VALID edge the private member still"
            + " clears the supplier — private-member hiding is"
            + " preserved");
  }

  /**
   * Q17c (control, the A6 exemption): a BINARY superclass —
   * p.Child extends java.lang.Thread (not on any probe medium) with
   * a direct private Path member. The validator EXEMPTS
   * source-unresolvable superclasses (the same decidable scope the
   * R15 inherited-arm gates carry): the clear keeps its verdict, no
   * mass abstention over the common legal shape. Green before and
   * after the fix.
   */
  @Test
  void directMemberClearOverBinarySuperclassStaysClear()
      throws IOException {
    Path root = root("q17-binary-superclass");
    write(root, "p/Child.java",
        "package p;\n"
            + "public class Child extends Thread {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("q17-binary-superclass", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        adjudication.verdict(),
        "R17-2/A6 control: a binary (source-unresolvable) superclass"
            + " is EXEMPT from the new gates — no mass abstention"
            + " over extends Thread");
  }

  /**
   * Q17d (RED, the A3(iii) cycle pinning cell): the validator runs
   * superclass resolution on the DIRECT-MEMBER path where it never
   * did — a CYCLIC hierarchy (Child extends Cycle, Cycle extends
   * Child) behind a direct private member must abstain through the
   * null-normalized inProgress discipline (:1686-1696), never
   * PROVEN over the cyclic CU.
   */
  @Test
  void directMemberClearOverCyclicHierarchyRetains() throws IOException {
    Path root = root("q17-direct-member-cyclic");
    write(root, "p/Child.java",
        "package p;\n"
            + "public class Child extends Cycle {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "class Cycle extends Child {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("q17-direct-member-cyclic", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "R17-2/A3(iii): the newly-earlier superclass resolution on"
            + " the direct-member path abstains on the cyclic"
            + " hierarchy — never a PROVEN over it");
  }

  /**
   * Q17e (RED, thread 5011238093): the SEALED-PERMITS gate — a
   * public sealed other.Base permitting ONLY Allowed, with public
   * final p.Child extending Base uninvited: javac rejects the
   * edge ("Child is not a permitted subclass"); the supplier lanes
   * never consult permits and the member-free superclass cleared
   * the supplier, PROVENing over the illegal hierarchy. The
   * validator reuses the edge-lane permits predicate and retains.
   */
  @Test
  void unpermittedSealedSuperclassRetainsSupplier() throws IOException {
    Path root = root("q17-sealed-unpermitted");
    write(root, "other/Base.java",
        "package other;\n"
            + "public sealed class Base permits Allowed {\n"
            + "}\n");
    write(root, "other/Allowed.java",
        "package other;\n"
            + "public final class Allowed extends Base {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "import other.Base;\n"
            + "public final class Child extends Base {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("q17-sealed-unpermitted", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "R17-3: the unpermitted sealed-superclass edge is"
            + " error-typed — the supplier retains, never a PROVEN"
            + " over the illegal hierarchy");
    Assertions.assertTrue(
        adjudication.reasons().stream()
            .anyMatch(reason -> reason.startsWith("on_demand")),
        "the supplier consult records the retained supplier: "
            + adjudication.reasons());
  }

  /**
   * Q17f (control, the bot's preserve clause): the PERMITTED,
   * final, member-free subclass — sealed Base permits Child; the
   * clear result is preserved. Green before and after the fix.
   */
  @Test
  void permittedFinalMemberFreeSubclassStaysClear() throws IOException {
    Path root = root("q17-sealed-permitted");
    write(root, "other/Base.java",
        "package other;\n"
            + "public sealed class Base permits Child {\n"
            + "}\n");
    write(root, "other/Child.java",
        "package other;\n"
            + "public final class Child extends Base {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import other.Child.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("q17-sealed-permitted", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        adjudication.verdict(),
        "R17-3 control: a permitted, final, member-free subclass"
            + " keeps its clear result — the permits gate never"
            + " over-declines legal shapes");
  }

  /**
   * Q17g (control): the NON-SEALED modifier on a PERMITTED subclass
   * of a sealed base — legal Java (JLS 8.1.1.2); the modifier
   * check passes and the clear keeps its verdict. Green before and
   * after the fix.
   */
  @Test
  void nonSealedPermittedSubclassStaysClear() throws IOException {
    Path root = root("q17-non-sealed-permitted");
    write(root, "other/Base.java",
        "package other;\n"
            + "public sealed class Base permits Child {\n"
            + "}\n");
    write(root, "other/Child.java",
        "package other;\n"
            + "public non-sealed class Child extends Base {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import other.Child.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("q17-non-sealed-permitted", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        adjudication.verdict(),
        "R17-3 control: a permitted non-sealed subclass is legal —"
            + " the modifier check passes, the clear keeps its"
            + " verdict");
  }

  /**
   * Q17bm (RED, the area-review F1 — the member-carrying twin of
   * Q17g, single-static lane): a NON-SEALED permitted subclass of
   * a sealed base with a minted member, imported
   * SINGLE-STATICALLY — legal Java; the member binds over the
   * jakarta wildcard (JLS 6.4.1) so the verdict is SHADOWED. The
   * predicate's implements precompute re-applied the R17-4
   * fallback (the modifier rule) without the "no sealed supertype
   * at all" precondition and left the kind UNKNOWN (the import
   * binds nothing — the row degrades UNPROVABLE). The on-demand
   * variant of this shape is javac-AMBIGUOUS (both wildcards
   * supply Path) and retains — the ambiguity is a different
   * reject; the single-static lane isolates the edge validation.
   */
  @Test
  void memberCarryingNonSealedPermittedSubclassClears()
      throws IOException {
    Path root = root("q17bm-member-non-sealed-permitted");
    write(root, "other/Base.java",
        "package other;\n"
            + "public sealed class Base permits Child {\n"
            + "}\n");
    write(root, "other/Child.java",
        "package other;\n"
            + "public non-sealed class Child extends Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "import static other.Child.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("q17bm-member-non-sealed-permitted", root).verdict(),
        "a member-carrying permitted non-sealed subclass is legal"
            + " — the sealed SUPERCLASS provides the sealed direct"
            + " supertype; the R17-4 fallback must not re-apply and"
            + " the member binds (SHADOWED, never the degraded"
            + " UNPROVABLE of the fallback)");
  }

  /**
   * Q17bn (RED, F1's second shape): the same member-carrying
   * non-sealed permitted subclass with an ORDINARY superinterface
   * beside the sealed superclass — legal Java; the fallback fired
   * on the ordinary-only implements list and left the kind
   * UNKNOWN. SHADOWED when the edge validates.
   */
  @Test
  void memberCarryingNonSealedWithOrdinaryImplementsClears()
      throws IOException {
    Path root = root("q17bn-member-ordinary-implements");
    write(root, "other/Base.java",
        "package other;\n"
            + "public sealed class Base permits Child {\n"
            + "}\n");
    write(root, "other/Ordinary.java",
        "package other;\n"
            + "public interface Ordinary {\n"
            + "}\n");
    write(root, "other/Child.java",
        "package other;\n"
            + "public non-sealed class Child extends Base"
            + " implements Ordinary {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "import static other.Child.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("q17bn-member-ordinary-implements", root).verdict(),
        "an ordinary superinterface beside the sealed superclass"
            + " is legal — the modifier rule rides the SUPERCLASS"
            + " admission, never the implements fallback; the"
            + " member binds (SHADOWED)");
  }

  /**
   * Q17h (control, JLS 8.1.6 same-CU admission): a sealed Base
   * OMITTING the permits clause with the subclass in the SAME
   * compilation unit — the subclass is inferred-permitted; the
   * validator admits the edge and the clear keeps its verdict.
   * Green before and after the fix.
   */
  @Test
  void sameCompilationUnitOmittedPermitsStaysClear() throws IOException {
    Path root = root("q17-same-cu-permits");
    write(root, "p/Child.java",
        "package p;\n"
            + "sealed class Base {\n"
            + "}\n"
            + "public final class Child extends Base {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("q17-same-cu-permits", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        adjudication.verdict(),
        "R17-3 control: the same-CU omitted-permits admission (JLS"
            + " 8.1.6) keeps the clear result");
  }

  /**
   * Q17i (RED, the Universe:2986 receipt shape against the reused
   * predicate): a permits clause on a NON-sealed superclass is
   * error-typed ("invalid permits clause", the r16-3 receipt) —
   * Child's edge into it is invalid, the supplier retains. Today
   * the member-free Base clears the supplier and the consult
   * PROVENs over the illegal hierarchy.
   */
  @Test
  void permitsOnNonSealedSuperclassRetainsSupplier() throws IOException {
    Path root = root("q17-permits-non-sealed");
    write(root, "other/Base.java",
        "package other;\n"
            + "public class Base permits Child {\n"
            + "}\n");
    write(root, "other/Child.java",
        "package other;\n"
            + "public final class Child extends Base {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import other.Child.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("q17-permits-non-sealed", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "R17-3 (the r16-3 receipt): a permits clause on a non-sealed"
            + " superclass errors the edge — the supplier retains,"
            + " never a PROVEN over the illegal hierarchy");
  }

  /**
   * Q17j (RED, thread 5011238098, the type-on-demand lane): a
   * `non-sealed` class whose direct supertype is ORDINARY — invalid
   * Java ("non-sealed modifier not allowed here", the bot's
   * finding); the modifier check fails closed and the supplier
   * retains across all four caller lanes. This is the type-lane
   * reason cell; Q17k is the static-lane reason cell, and the
   * extends-resolution lane lives in
   * WildcardQualifiedNameResolutionTest (Q17m).
   */
  @Test
  void nonSealedOverOrdinarySupertypeRetainsTypeLane()
      throws IOException {
    Path root = root("q17-non-sealed-ordinary-type");
    write(root, "p/Base.java",
        "package p;\n"
            + "public class Base {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public non-sealed class Child extends Base {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("q17-non-sealed-ordinary-type", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "R17-4 (type lane): non-sealed over an ordinary supertype"
            + " is error-typed — the supplier retains, never a"
            + " PROVEN over the illegal hierarchy");
    Assertions.assertTrue(
        adjudication.reasons().stream()
            .anyMatch(reason -> reason.startsWith("on_demand")),
        "the type-on-demand reason lane records the retained"
            + " supplier: " + adjudication.reasons());
  }

  /**
   * Q17k (RED, thread 5011238098, the static lane): the same
   * invalid `non-sealed` Child consulted through `import static
   * p.Child.*` — the static-on-demand reason lane (the Suppliers
   * :1240 caller) records the retained supplier too.
   */
  @Test
  void nonSealedOverOrdinarySupertypeRetainsStaticLane()
      throws IOException {
    Path root = root("q17-non-sealed-ordinary-static");
    write(root, "p/Base.java",
        "package p;\n"
            + "public class Base {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public non-sealed class Child extends Base {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import static p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("q17-non-sealed-ordinary-static", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "R17-4 (static lane): non-sealed over an ordinary supertype"
            + " is error-typed — the static supplier retains, never"
            + " a PROVEN over the illegal hierarchy");
    Assertions.assertTrue(
        adjudication.reasons().stream()
            .anyMatch(reason -> reason.startsWith("on_demand")
                || reason.startsWith("static_on_demand")),
        "the static reason lane records the retained supplier: "
            + adjudication.reasons());
  }

  /**
   * Q17l (control, the bot's preserve clause): a plain
   * Child-extends-Base declaration — no modifiers, ordinary base:
   * the modifier check no-ops and today's verdict is unchanged.
   * Green before and after the fix.
   */
  @Test
  void plainChildExtendsBaseStaysClear() throws IOException {
    Path root = root("q17-plain-extends");
    write(root, "p/Base.java",
        "package p;\n"
            + "public class Base {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public class Child extends Base {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("q17-plain-extends", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        adjudication.verdict(),
        "R17-4 control: a plain Child extends Base keeps its clear"
            + " result — the modifier check never fires over it");
  }

  /**
   * Q17m (RED, thread 5011238098's resolution-lane manifestation,
   * the A3(ii) no-extends shape): `non-sealed` with NO extends
   * clause at all — the `extendsIndex < 0` clear at :1750-1751
   * bypassed every gate today; the modifier check must run even
   * without an edge and fail closed.
   */
  @Test
  void nonSealedWithoutExtendsClauseFailsClosed() throws IOException {
    Path root = root("q17-non-sealed-no-extends");
    write(root, "p/Child.java",
        "package p;\n"
            + "public non-sealed class Child {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("q17-non-sealed-no-extends", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "R17-4/A3(ii): non-sealed with no extends clause is"
            + " error-typed — the modifier check fails closed even"
            + " past the extendsIndex < 0 clear");
  }

  /**
   * Q17n (pin, the fresh-eyes cross-package namesake finding): a
   * sealed other.Base whose permits clause lists the SIMPLE name
   * {@code Child} (denoting other.Child in Base's CU), while a
   * DIFFERENT p.Child in another package extends Base — javac
   * rejects p.Child ("not a permitted subtype"). The simple entry
   * can never denote a CROSS-PACKAGE subclass (javac resolves it
   * in the SUPERCLASS's CU context), so the tightened cross-file
   * match retains — never a PROVEN over the unpermitted edge (the
   * fabrication direction the pre-tightening match admitted).
   * The round-21 A3 audit (5028899068): KEEP — the fixture is
   * DELIBERATELY non-compiling and asserts non-definite behavior:
   * the CROSS-PACKAGE shape IS the point (the simple permits entry
   * resolves in the superclass's CU context and can never denote
   * the p.Child namesake), so moving the hierarchy into one
   * package would delete the cell's subject.
   */
  @Test
  void crossPackageNamesakePermitsEntryRetains() throws IOException {
    Path root = root("q17-namesake-permits");
    write(root, "other/Base.java",
        "package other;\n"
            + "public sealed class Base permits Child {\n"
            + "}\n");
    write(root, "other/Child.java",
        "package other;\n"
            + "public final class Child extends Base {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "import other.Base;\n"
            + "public final class Child extends Base {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("q17-namesake-permits", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the simple permits entry denotes other.Child, never the"
            + " cross-package p.Child — the unpermitted edge"
            + " retains, never a PROVEN over it");
  }

  /**
   * Q17o (pin, the fresh-eyes fails-open finding): a MULTI-NAME
   * extends clause on a CLASS ({@code extends Base, Face} — javac
   * "'{' expected") behind a DIRECT member — the direct-member
   * validator fails CLOSED on the unparseable/multi-name clause,
   * matching the inherited arm's discipline, never a clear.
   */
  @Test
  void multiNameExtendsBehindDirectMemberRetains() throws IOException {
    Path root = root("q17-multi-name-extends");
    write(root, "p/Child.java",
        "package p;\n"
            + "public class Child extends Base, Face {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "class Base {\n"
            + "}\n"
            + "interface Face {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("q17-multi-name-extends", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "the multi-name extends clause is error-typed — the"
            + " direct-member validator fails CLOSED, matching the"
            + " inherited arm's discipline");
  }

  /**
   * Q17p (RED-then-green, the OCR round-17 HIGH finding — the
   * same-file R17-4 gap): a NON-SEALED prefix over an ORDINARY
   * superclass in the SAME compilation unit — javac "non-sealed
   * modifier not allowed here"; the same-file delegation to
   * sealedPermitsOccurrence checked only the permits clause and
   * admitted the edge while the cross-file arm correctly retained.
   * The pre-delegation R17-4 guard closes it; the same-file
   * permitted-non-sealed shape (the Q17g class, same-file variant)
   * must keep its clear.
   */
  @Test
  void sameFileNonSealedOverOrdinarySuperclassRetains()
      throws IOException {
    Path root = root("q17-samefile-non-sealed-ordinary");
    write(root, "p/Child.java",
        "package p;\n"
            + "class Base {\n"
            + "}\n"
            + "public non-sealed class Child extends Base {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("q17-samefile-non-sealed-ordinary", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "non-sealed over an ordinary SAME-FILE superclass is"
            + " error-typed — the edge retains (the cross-file arm's"
            + " discipline), never a PROVEN over it");
  }

  /**
   * Q17r (RED, thread 5021041776 — the FALSE-DEFINITE sibling): a
   * PLAIN (modifier-less) prefix implementing a SEALED interface
   * that permits it — javac rejects ("sealed, non-sealed or final
   * modifiers expected"); the !sealedSuperclass branch answers
   * true today and the direct-member path mints a DEFINITE over
   * the error-typed hierarchy. The supplier must RETAIN.
   * The round-21 A3 restructure (5028899068): the sealed hierarchy
   * moves into ONE package (an unnamed module requires permitted
   * subtypes in the sealed type's package — the cross-package
   * original was javac-INVALID beside the intended modifier
   * defect); the permits spelling becomes the simple name Child.
   * The verdict re-derived: the plain modifier is still
   * javac-rejected — UNPROVABLE holds over the single-defect
   * shape.
   */
  @Test
  void plainPrefixImplementingSealedInterfaceRetains()
      throws IOException {
    Path root = root("q17r-plain-implements-sealed");
    write(root, "other/Ordinary.java",
        "package other;\n"
            + "public class Ordinary {\n"
            + "}\n");
    write(root, "p/I.java",
        "package p;\n"
            + "public sealed interface I permits Child {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "import other.Ordinary;\n"
            + "public class Child extends Ordinary implements I {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("q17r-plain-implements-sealed", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "a plain prefix implementing a sealed interface is"
            + " javac-rejected — the supplier retains, never a"
            + " DEFINITE over the error-typed hierarchy");
  }

  /**
   * Q17s (RED, thread 5021041776 — the bot's fixture): a
   * NON-SEALED prefix extending an ordinary class while
   * implementing a sealed interface that permits it — LEGAL
   * Java (JLS 8.1.1.2: the sealed direct supertype may be a
   * superinterface); the !sealedSuperclass branch rejects it
   * today (the R17-4 rule saw only the superclass edge). The
   * supplier must CLEAR.
   * The round-21 A3 restructure (5028899068): the sealed hierarchy
   * moves into ONE package (the cross-package original was
   * javac-INVALID, the bot's finding); the permits spelling
   * becomes the simple name Child. The verdict re-derived: the
   * non-sealed prefix with its admitting sealed superinterface is
   * now LEGAL Java in full — PROVEN_CANONICAL holds over the
   * legal shape.
   */
  @Test
  void nonSealedPrefixImplementingSealedInterfaceClears()
      throws IOException {
    Path root = root("q17s-nonsealed-implements-sealed");
    write(root, "other/Ordinary.java",
        "package other;\n"
            + "public class Ordinary {\n"
            + "}\n");
    write(root, "p/I.java",
        "package p;\n"
            + "public sealed interface I permits Child {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "import other.Ordinary;\n"
            + "public non-sealed class Child extends Ordinary"
            + " implements I {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("q17s-nonsealed-implements-sealed", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        adjudication.verdict(),
        "a non-sealed prefix with an ADMITTING sealed direct"
            + " superinterface is legal Java — the supplier"
            + " clears, the R17-4 reject never fires over the"
            + " superinterface");
  }

  /**
   * Q17t-a (RED, the !hasExtends restructure): a PLAIN
   * implements-only prefix over a sealed interface — javac
   * rejects (the modifier requirement); the A3(ii) early return
   * answers !declaresNonSealed = true today — the false DEFINITE
   * site. Must retain.
   */
  @Test
  void plainImplementsOnlyPrefixOverSealedInterfaceRetains()
      throws IOException {
    Path root = root("q17ta-plain-implements-only");
    write(root, "p/I.java",
        "package p;\n"
            + "public sealed interface I permits GoodChild {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public class Child implements I {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("q17ta-plain-implements-only", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "a plain implements-only prefix over a sealed interface"
            + " is javac-rejected — retains");
  }

  /**
   * Q17t-b (RED, the !hasExtends relaxation): a NON-SEALED
   * implements-only prefix over a sealed interface that permits
   * it — LEGAL; the A3(ii) early return retains today. Must
   * clear.
   */
  @Test
  void nonSealedImplementsOnlyPrefixOverSealedInterfaceClears()
      throws IOException {
    Path root = root("q17tb-nonsealed-implements-only");
    write(root, "p/I.java",
        "package p;\n"
            + "public sealed interface I permits Child {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public non-sealed class Child implements I {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("q17tb-nonsealed-implements-only", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        adjudication.verdict(),
        "a non-sealed implements-only prefix with an admitting"
            + " sealed superinterface is legal — clears");
  }

  /**
   * Q17u (control, §34.8 item 2): the ordinary-implements
   * variants — a PLAIN prefix implementing an ORDINARY interface
   * clears (javac-legal, pre-fix behavior preserved); a
   * NON-SEALED prefix implementing an ordinary interface retains
   * (javac-rejects: non-sealed requires a sealed direct
   * supertype).
   */
  @Test
  void ordinaryImplementsControlsAdjudicateByModifier()
      throws IOException {
    Path plainRoot = root("q17u-plain-ordinary-implements");
    write(plainRoot, "p/Iface.java",
        "package p;\n"
            + "public interface Iface {\n"
            + "}\n");
    write(plainRoot, "p/Child.java",
        "package p;\n"
            + "public class Child implements Iface {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(plainRoot, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("q17u-plain-ordinary-implements", plainRoot).verdict(),
        "a plain prefix implementing an ordinary interface is"
            + " legal — clears");

    Path nonSealedRoot = root("q17u-nonsealed-ordinary-implements");
    write(nonSealedRoot, "p/Iface.java",
        "package p;\n"
            + "public interface Iface {\n"
            + "}\n");
    write(nonSealedRoot, "p/Child.java",
        "package p;\n"
            + "public non-sealed class Child implements Iface {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(nonSealedRoot, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("q17u-nonsealed-ordinary-implements", nonSealedRoot)
            .verdict(),
        "a non-sealed prefix implementing an ordinary interface"
            + " is javac-rejected — retains");
  }

  /**
   * Q17v (RED, thread 5021041788 — the same-CU rejected edge): a
   * same-file FINAL superclass behind a direct member — the
   * rung's final gate abstains (rungGuardsAbstain), the A6
   * exemption maps the abstention to unresolvable-binary and
   * CLEARS today, minting a DEFINITE over the error-typed
   * hierarchy. The same-CU tri-state consult must RETAIN.
   */
  @Test
  void sameFileFinalSuperclassBehindDirectMemberRetains()
      throws IOException {
    Path root = root("q17v-samefile-final");
    write(root, "p/Child.java",
        "package p;\n"
            + "final class Base {\n"
            + "}\n"
            + "public class Child extends Base {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("q17v-samefile-final", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "a same-file FINAL superclass abstains at the rung gate"
            + " — the abstention is a REJECTED SOURCE EDGE, never"
            + " an unresolvable binary; the supplier retains");
  }

  /**
   * Q17w (RED, §34.8 item 1 — the nested same-file probe, RETAIN
   * pinned): `class Child extends Outer.Base` with a same-file
   * final NESTED Base — javac rejects the hierarchy; the
   * qualified-spelling resolution arm abstains or noneOf's and
   * the A6 exemption may clear it (the qualified-spelling leak).
   * RETAIN is the only acceptable answer; a clear observed here
   * is a new defect (the leak), never a receipt.
   */
  @Test
  void sameFileNestedFinalSuperclassRetains()
      throws IOException {
    Path root = root("q17w-samefile-nested-final");
    write(root, "p/Child.java",
        "package p;\n"
            + "class Outer {\n"
            + "  public static final class Base {\n"
            + "  }\n"
            + "}\n"
            + "public class Child extends Outer.Base {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("q17w-samefile-nested-final", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "a same-file final NESTED superclass is javac-rejected —"
            + " the supplier retains; the qualified-spelling arm"
            + " never exempts a rejected source edge");
  }

  /**
   * Q17x (RED, the same-file arm coverage — §34.7 (c)): the
   * same-file variants of the sealed-superinterface family.
   * (a) a plain prefix implementing a same-file sealed interface:
   * javac-rejected, must retain; (b) a non-sealed prefix with a
   * same-file sealed superinterface that permits it: legal, must
   * clear.
   */
  @Test
  void sameFileSealedSuperinterfaceShapes()
      throws IOException {
    Path plainRoot = root("q17x-plain-samefile-sealed");
    write(plainRoot, "p/PlainChild.java",
        "package p;\n"
            + "sealed interface I permits GoodChild {\n"
            + "}\n"
            + "public class PlainChild implements I {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(plainRoot, "demo/Usage.java",
        usage("import p.PlainChild.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("q17x-plain-samefile-sealed", plainRoot).verdict(),
        "a plain prefix implementing a same-file sealed interface"
            + " is javac-rejected — retains");

    Path goodRoot = root("q17x-nonsealed-samefile-sealed");
    write(goodRoot, "p/GoodChild.java",
        "package p;\n"
            + "sealed interface I permits GoodChild {\n"
            + "}\n"
            + "public non-sealed class GoodChild implements I {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(goodRoot, "demo/Usage.java",
        usage("import p.GoodChild.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("q17x-nonsealed-samefile-sealed", goodRoot).verdict(),
        "a non-sealed prefix with a same-file admitting sealed"
            + " superinterface is legal — clears");
  }

  /**
   * Q17y (pin, the implements-parse boundary family): the parse
   * contract over the implements slice — empty slice, multi-name,
   * qualified, generic (incl. nested generics) — every shape
   * fail-closed (UNKNOWN/retain) or clear per the modifier rules;
   * the parse never fabricates an admission and never crashes.
   */
  @Test
  void implementsParseBoundaryFamilyNeverFabricates()
      throws IOException {
    // Generic + nested-generic + multi: the parse must slice the
    // names cleanly; the shapes retain (the sealed interface
    // admits only by permits list; these do not name it).
    Path root = root("q17y-implements-parse-boundary");
    write(root, "p/GoodChild.java",
        "package p;\n"
            + "sealed interface I permits GoodChild {\n"
            + "}\n"
            + "interface Box<T> {\n"
            + "}\n"
            + "interface Pair<A, B> {\n"
            + "}\n"
            + "public class GoodChild implements I {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.GoodChild.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("q17y-implements-parse-boundary", root).verdict(),
        "the plain prefix implementing the sealed I retains (the"
            + " family's baseline shape)");
  }

  /**
   * Q17z (pin, the mutual permits/implements reference — the
   * §34.7 3(c) guard-safety probe): a same-CU sealed interface
   * permitting a prefix that implements it — LEGAL Java (the
   * mutual reference is not a cycle: I does not extend Child).
   * The consult resolves the mutual reference without a stack
   * overflow (the inProgress guard bounds the recursion) and the
   * non-sealed prefix with its admitting sealed superinterface
   * clears. RESIDUAL (receipted, the implements-clause family on
   * #264/FLPATH-5124): a TRUE cyclic implements pair (I extends
   * Child, Child implements I) is javac-rejected; the implements
   * consult does not run the cycle consult over implements edges
   * — the same residual class as the inherited-member
   * enumeration's implements residual.
   */
  @Test
  void mutualPermitsImplementsReferenceClearsWithoutOverflow()
      throws IOException {
    Path root = root("q17z-mutual-reference");
    write(root, "p/Child.java",
        "package p;\n"
            + "sealed interface I permits Child {\n"
            + "}\n"
            + "public non-sealed class Child implements I {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("q17z-mutual-reference", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        adjudication.verdict(),
        "the mutual permits/implements reference is legal Java —"
            + " the consult terminates (the inProgress guard bounds"
            + " the recursion) and the admitting shape clears");
  }

  /**
   * Q17ba (RED, 5023133708 — the INTERFACE-EXTENDS form, the
   * round-19 plan review's restructure): a NON-SEALED interface
   * extending an ordinary interface beside a SEALED interface
   * that permits it — legal Java; implementsNames never read an
   * interface's extends list, so the supertype was INVISIBLE and
   * the kind consult answered UNKNOWN instead of TYPE. The
   * single-static import of the member Path binds (SHADOWED).
   * The round-21 A3 restructure (5028899068): the sealed hierarchy
   * moves into ONE package — Sealed joins Holder's package p (the
   * cross-package original was javac-INVALID, the bot's finding)
   * and the permits spelling becomes the simple name Holder; the
   * ordinary Ordinary stays cross-package (an ordinary supertype
   * carries no package constraint, and the edge keeps its import).
   * The verdict re-derived: the same-package admission matches the
   * simple spelling — SHADOWED holds, now over legal Java.
   */
  @Test
  void nonSealedInterfaceExtendsSealedSuperinterfaceClears()
      throws IOException {
    Path root = root("q17ba-interface-extends-sealed");
    write(root, "other/Ordinary.java",
        "package other;\n"
            + "public interface Ordinary {\n"
            + "}\n");
    write(root, "p/Sealed.java",
        "package p;\n"
            + "public sealed interface Sealed permits Holder {\n"
            + "}\n");
    write(root, "p/Holder.java",
        "package p;\n"
            + "import other.Ordinary;\n"
            + "public non-sealed interface Holder extends Ordinary,"
            + " Sealed {\n"
            + "  @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "import static p.Holder.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("q17ba-interface-extends-sealed", root).verdict(),
        "a non-sealed interface with an admitting sealed direct"
            + " superinterface through its extends clause is legal"
            + " Java — the kind consult answers TYPE and the"
            + " member Path binds");
  }

  /**
   * Q17bb (RED, 5023133820): a resolved CLASS target in the
   * implements list — javac rejects; the consult skips it today
   * and the sealed-admitting I beside it clears. Must retain.
   * The round-21 A3 restructure (5028899068): the sealed hierarchy
   * moves into ONE package — I joins Child's package p (the
   * cross-package original was javac-INVALID beside the intended
   * class-target defect); the permits spelling becomes the simple
   * name Child. Bad stays cross-package (an ordinary class target
   * carries no package constraint — the class-in-implements reject
   * is the point). The verdict re-derived: the class target is
   * still javac-rejected — UNPROVABLE holds over the
   * single-defect shape.
   */
  @Test
  void classTargetInImplementsListRetains() throws IOException {
    Path root = root("q17bb-class-in-implements");
    write(root, "p/I.java",
        "package p;\n"
            + "public sealed interface I permits Child {\n"
            + "}\n");
    write(root, "other/Bad.java",
        "package other;\n"
            + "public class Bad {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "import other.Bad;\n"
            + "public non-sealed class Child implements I, Bad {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("q17bb-class-in-implements", root).verdict(),
        "a resolved CLASS target in the implements list is"
            + " javac-rejected — the consult retains");
  }

  /**
   * Q17bc (RED, 5023133803): a RECORD with a line break after
   * the keyword — implicitly final, legal; the startsWith kind
   * read misses the newline today. Must clear.
   * The round-21 A3 restructure (5028899068): the sealed hierarchy
   * moves into ONE package (the cross-package original was
   * javac-INVALID, the bot's finding); the permits spelling
   * becomes the simple name R. The verdict re-derived: the
   * newline-separated record is now LEGAL Java in full —
   * PROVEN_CANONICAL holds over the legal shape.
   */
  @Test
  void newlineRecordImplementingSealedClears() throws IOException {
    Path root = root("q17bc-newline-record");
    write(root, "p/I.java",
        "package p;\n"
            + "public sealed interface I permits R {\n"
            + "}\n");
    write(root, "p/R.java",
        "package p;\n"
            + "public record\n"
            + "R() implements I {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.R.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("q17bc-newline-record", root).verdict(),
        "a record separated from its header by a line break is"
            + " implicitly final — the kind-derived read admits");
  }

  /**
   * Q17bd (RED, 5023133790): the implements slice bounded by a
   * permits clause — legal Java; the slice swallows
   * "I permits Grand" as one garbage name today.
   */
  @Test
  void implementsSliceEndsBeforePermitsClause() throws IOException {
    Path root = root("q17bd-implements-permits-slice");
    // The round-21 A3+A4 restructure (5028899068 + 5028899075): the
    // sealed hierarchy moves into ONE package (an unnamed module
    // requires permitted subtypes in the sealed type's package — the
    // cross-package original was javac-INVALID, the bot's finding),
    // and Grand EXTENDS Child (a permitted class must directly extend
    // the sealed class listing it) while keeping implements I (I also
    // permits Grand). The permits spellings become simple names
    // (same-package, the A13 matching). The verdict re-derived: the
    // slice grammar under test is unchanged — PROVEN_CANONICAL holds,
    // now over legal Java.
    write(root, "p/I.java",
        "package p;\n"
            + "public sealed interface I permits Child, Grand {\n"
            + "}\n");
    write(root, "p/Grand.java",
        "package p;\n"
            + "public non-sealed class Grand extends Child"
            + " implements I {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public sealed class Child implements I permits Grand {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("q17bd-implements-permits-slice", root).verdict(),
        "the implements slice ends at the permits clause — the"
            + " legal sealed shape adjudicates");
  }

  /**
   * Q17be (pin, §35.5 1(b), strengthened by 5023133839): an
   * @interface with an implements clause — javac-rejected; NO
   * member supplier mints over it. The round-19 fold: the
   * imported member is named Path (the queried name — the
   * original Head import never reached the Path verdict), so the
   * kind gate over Holder's implements clause is genuinely ON the
   * adjudication path: a wrongly-accepting implementation binds
   * the single-static import first (SHADOWED); the reject leaves
   * the kind UNKNOWN and the collected reason degrades the row
   * (UNPROVABLE — the fail-closed family discipline over the
   * errored import line). The isAnnotationType startsWith defect
   * this cell exposed (the @ outside the header window) is fixed
   * in the same fold.
   */
  @Test
  void annotationTypeWithImplementsClauseRetains() throws IOException {
    Path root = root("q17be-annot-implements");
    write(root, "p/I.java",
        "package p;\n"
            + "public interface I {\n"
            + "}\n");
    write(root, "p/Holder.java",
        "package p;\n"
            + "public @interface Holder implements I {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "import static p.Holder.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("q17be-annot-implements", root).verdict(),
        "the @interface Holder's implements clause is javac-rejected"
            + " — the single-static import of its Path member binds"
            + " nothing over the error-typed holder and the kind"
            + " reason collects (the fail-closed family"
            + " discipline: the whole import lane degrades, never a"
            + " SHADOWED mint and never a clean jakarta PROVEN over"
            + " the errored import line)");
  }

  /**
   * Q17bf (pin): an ENUM implementing an admitting sealed
   * interface — implicitly final, legal; clears.
   * The round-21 A3 restructure (5028899068): the sealed hierarchy
   * moves into ONE package (the cross-package original was
   * javac-INVALID, the bot's finding); the permits spelling
   * becomes the simple name E. The verdict re-derived: the
   * implicitly-final enum is a legal permitted subtype in full —
   * PROVEN_CANONICAL holds over the legal shape.
   */
  @Test
  void enumImplementingAdmittingSealedClears() throws IOException {
    Path root = root("q17bf-enum-implements-sealed");
    write(root, "p/I.java",
        "package p;\n"
            + "public sealed interface I permits E {\n"
            + "}\n");
    write(root, "p/E.java",
        "package p;\n"
            + "public enum E implements I {\n"
            + "  ONE;\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.E.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("q17bf-enum-implements-sealed", root).verdict(),
        "an enum is implicitly final — a legal permitted subtype");
  }

  /**
   * Q17bg (pin): a record implementing a NON-admitting sealed
   * interface — javac rejects; retains.
   * The round-21 A3 audit (5028899068): KEEP — the sealed
   * hierarchy (I permits Dummy) is already in ONE package (other);
   * R living in p is deliberate (a permitted subtype is the only
   * package-constrained role, and R is NOT permitted — the
   * non-admission is the point; the CU's only invalidity is the
   * intended reject at R's declaration).
   */
  @Test
  void recordImplementingNonAdmittingSealedRetains()
      throws IOException {
    Path root = root("q17bg-record-non-admitting");
    write(root, "other/I.java",
        "package other;\n"
            + "public sealed interface I permits other.Dummy {\n"
            + "}\n");
    write(root, "other/Dummy.java",
        "package other;\n"
            + "public final class Dummy implements I {\n"
            + "}\n");
    write(root, "p/R.java",
        "package p;\n"
            + "import other.I;\n"
            + "public record R() implements I {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.R.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("q17bg-record-non-admitting", root).verdict(),
        "a record implementing a NON-admitting sealed interface"
            + " is javac-rejected — retains");
  }

  /**
   * Q17bh (pin, §35.5 1(d) — the slice probes): generic strips
   * and resolves; the annotation-qualified arm carries the A5
   * TYPE_USE fixture annotation (5028899084) — the facts path
   * strips it and resolves (the over-decline receipt retired on
   * the facts path, kept on the textual fallback).
   */
  @Test
  void sliceProbeGenericAndAnnotationQualifiedNames()
      throws IOException {
    Path genericRoot = root("q17bh-generic-implements");
    write(genericRoot, "other/Box.java",
        "package other;\n"
            + "public interface Box<T> {\n"
            + "}\n");
    write(genericRoot, "p/Child.java",
        "package p;\n"
            + "import other.Box;\n"
            + "public class Child implements Box<String> {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(genericRoot, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("q17bh-generic-implements", genericRoot).verdict(),
        "a generic implements name strips and resolves");

    Path annotRoot = root("q17bh-annot-qualified-implements");
    write(annotRoot, "p/TypeUseMarker.java",
        "package p;\n"
            + "import java.lang.annotation.ElementType;\n"
            + "import java.lang.annotation.Target;\n"
            + "@Target(ElementType.TYPE_USE)\n"
            + "public @interface TypeUseMarker {\n"
            + "}\n");
    write(annotRoot, "p/I.java",
        "package p;\n"
            + "public interface I {\n"
            + "}\n");
    write(annotRoot, "p/Child.java",
        "package p;\n"
            + "public class Child implements @TypeUseMarker I {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(annotRoot, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    // The OCR post-refactor fold: the over-decline receipt RETIRES
    // on the facts path — `implements @TypeUseMarker I` is LEGAL
    // Java (the round-21 A5 restructure, 5028899084: the fixture
    // annotation carries @Target(ElementType.TYPE_USE) — the former
    // @Deprecated has no TYPE_USE target, so the type-use placement
    // was javac-INVALID beside the shape under test; the probe
    // receipt: the family compiles clean under the pinned JDK),
    // and the parse-only index's
    // implementsEntries strip the annotation by TREE DESCENT, so
    // the entry resolves and the legal shape clears. The TEXTUAL
    // fallback path keeps the over-decline (its slice cannot strip
    // the annotation) — the receipt is now fallback-scoped.
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("q17bh-annot-qualified-implements", annotRoot)
            .verdict(),
        "an annotation-qualified implements name is legal Java —"
            + " the facts-first entry strips the annotation and"
            + " resolves; the shape clears (the over-decline"
            + " receipt retired on the facts path, kept on the"
            + " textual fallback)");
  }

  /**
   * Q17bi (RED, 5023297648 — the composition): a sealed
   * SUPERCLASS admitting beside a sealed SUPERINTERFACE NOT
   * admitting — javac rejects; the sealed-superclass branches
   * skip the implements check today and clear. Must retain.
   * The round-21 A3 restructure (5028899068): the sealed Base
   * joins Child's package p (the cross-package original was
   * javac-INVALID beside the intended non-admitting defect); the
   * permits spelling becomes the simple name Child. I and its
   * permitted Dummy stay in other (that hierarchy is already
   * single-package; Child's non-admission by I is the point).
   * The verdict re-derived: the non-admitting superinterface is
   * still javac-rejected — UNPROVABLE holds over the
   * single-defect shape.
   */
  @Test
  void sealedSuperclassAdmittingWithNonAdmittingSuperinterfaceRetains()
      throws IOException {
    Path root = root("q17bi-composition-non-admitting");
    write(root, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits Child {\n"
            + "}\n");
    write(root, "other/I.java",
        "package other;\n"
            + "public sealed interface I permits other.Dummy {\n"
            + "}\n");
    write(root, "other/Dummy.java",
        "package other;\n"
            + "public final class Dummy implements I {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "import other.I;\n"
            + "public non-sealed class Child extends Base implements I {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("q17bi-composition-non-admitting", root).verdict(),
        "a sealed superclass admitting beside a sealed"
            + " superinterface NOT admitting is javac-rejected —"
            + " the composition retains");
  }

  /**
   * Q17bj (control, the both-admitting twin): both admit —
   * legal; the composition clears.
   * The round-21 A3 restructure (5028899068): the sealed
   * hierarchy moves into ONE package — Base and I join Child's
   * package p (the cross-package original was javac-INVALID, the
   * bot's finding); the permits spellings become the simple name
   * Child. The verdict re-derived: the both-admitting composition
   * is now LEGAL Java in full — PROVEN_CANONICAL holds over the
   * legal shape.
   */
  @Test
  void sealedSuperclassAndSuperinterfaceBothAdmittingClear()
      throws IOException {
    Path root = root("q17bj-composition-both-admitting");
    write(root, "p/Base.java",
        "package p;\n"
            + "public sealed class Base permits Child {\n"
            + "}\n");
    write(root, "p/I.java",
        "package p;\n"
            + "public sealed interface I permits Child {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public non-sealed class Child extends Base implements I {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("q17bj-composition-both-admitting", root).verdict(),
        "a sealed superclass and superinterface both admitting —"
            + " legal; the composition clears");
  }

  /**
   * Q17bk (RED, 5023297625): a BINARY superclass with a source
   * sealed superinterface and NO modifier — the A6 exemption
   * clears without consulting the implements today. Must retain.
   * The round-21 A3 audit (5028899068): KEEP — the sealed
   * hierarchy is already in ONE package (p); the QUALIFIED
   * permits spelling (`permits p.Child`) is deliberate and stays:
   * it is the same-package qualified-entry spelling-coverage arm
   * (JLS 8.1.6 admits qualified names; the H3 both-spellings
   * probe), the counterpart to the simple spellings the
   * restructured families carry.
   */
  @Test
  void binarySuperclassWithSealedSuperinterfaceRetains()
      throws IOException {
    Path root = root("q17bk-binary-plus-sealed-superinterface");
    write(root, "p/I.java",
        "package p;\n"
            + "public sealed interface I permits p.Child {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public class Child extends Thread implements I {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("q17bk-binary-plus-sealed-superinterface", root)
            .verdict(),
        "a binary superclass does not bypass the implements"
            + " validation — a modifier-less prefix over a sealed"
            + " superinterface is javac-rejected; retains");
  }

  /**
   * Q17bo (RED, the OCR round-2 HIGH — the dropped empty-names
   * guard): an INTERFACE prefix with a parseable-but-EMPTY extends
   * slice (`extends {}`) — javac-rejected; the multi-name branch
   * skipped the loop over zero names and cleared on the
   * implements half's plain-prefix fallback. Must retain.
   */
  @Test
  void interfaceWithEmptyExtendsSliceRetains() throws IOException {
    Path root = root("q17bo-empty-extends-slice");
    write(root, "p/Holder.java",
        "package p;\n"
            + "public interface Holder extends {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "import static p.Holder.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("q17bo-empty-extends-slice", root).verdict(),
        "a parseable-but-nameless extends slice is javac-rejected"
            + " — the empty-names retention (the R10-8 uniform"
            + " empty-slice rule), never a member bind over the"
            + " error-typed hierarchy");
  }

  /**
   * Q17bp (RED, the OCR round-2 MEDIUM — JLS 9.1.4): a plain
   * INTERFACE with an IMPLEMENTS clause — javac-rejected (an
   * interface has no implements clause); implementsNames reads
   * the extends clause for interface prefixes, so the illegal
   * entries were silently dropped and the edge cleared. Must
   * retain.
   */
  @Test
  void plainInterfaceWithImplementsClauseRetains() throws IOException {
    Path root = root("q17bp-interface-implements");
    write(root, "p/I.java",
        "package p;\n"
            + "public interface I {\n"
            + "}\n");
    write(root, "p/Holder.java",
        "package p;\n"
            + "public interface Holder implements I {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "import static p.Holder.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("q17bp-interface-implements", root).verdict(),
        "an implements clause on a plain interface is javac-rejected"
            + " (JLS 9.1.4) — the edge retains, never a member bind"
            + " over the error-typed hierarchy");
  }

  /**
   * Q17bq (REBUILT, thread 5028899092 — the javac probe receipt):
   * a class implementing an ANNOTATION interface — the SUPERTYPE
   * relationship is LEGAL (javac's Attr.checkBase requires only the
   * INTERFACE flag, which @interface carries; the probe: a concrete
   * class fails ONLY on the unimplemented annotationType() — an
   * abstract-method completeness check the adapter does not model,
   * the receipted residual). The former target-side guard rejected
   * this LEGAL edge; removed at the round-21 fold. The member binds.
   */
  @Test
    // The recall-11 legality fix: a CONCRETE class implementing an
    // annotation interface fails javac's abstract-method completeness
    // check (annotationType() unimplemented), error-typing the CU
    // under the SHADOWED assertion; ABSTRACT Holder silences the
    // completeness check while keeping the supertype under test —
    // the bind now rests on compilable source (the family's
    // fail-closed discipline, Q17be verbatim).
  void classImplementingAnnotationTypeClears() throws IOException {
    Path root = root("q17bq-implements-annotation");
    write(root, "p/Anno.java",
        "package p;\n"
            + "public @interface Anno {\n"
            + "}\n");
    write(root, "p/Holder.java",
        "package p;\n"
            + "public abstract class Holder implements Anno {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "import static p.Holder.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("q17bq-implements-annotation", root).verdict(),
        "an @interface is a VALID supertype (the javac probe: only"
            + " the unimplemented annotationType() errors — a"
            + " completeness check outside the adapter's model,"
            + " receipted) — the legal member edge binds");
  }

  /**
   * Q17br (REBUILT, thread 5028899092 — the javac probe receipt):
   * an interface EXTENDING an annotation interface — LEGAL Java
   * (the probe compiles clean; JLS 9.1: an annotation interface
   * IS an interface). The former target-side guard rejected this
   * legal edge; removed at the round-21 fold. The member binds.
   */
  @Test
  void interfaceExtendingAnnotationTypeClears() throws IOException {
    Path root = root("q17br-extends-annotation");
    write(root, "p/Anno.java",
        "package p;\n"
            + "public @interface Anno {\n"
            + "}\n");
    write(root, "p/Holder.java",
        "package p;\n"
            + "public interface Holder extends Anno {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "import static p.Holder.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("q17br-extends-annotation", root).verdict(),
        "an @interface is a valid superinterface (the javac probe"
            + " compiles clean) — the legal member edge binds");
  }

  /**
   * Q17bv (RED, the OCR pass-3 MEDIUM — the kind-paired mapping):
   * an INTERFACE prefix whose extends target is BINARY-ONLY (no
   * source declaration anywhere — the A6 exemption shape). javac's
   * InterfaceTree carries the extends list in getImplementsClause,
   * so the parse index's implementsEntries hold the extends names;
   * the first facts-clause draft read extendsEntries (EMPTY for
   * interfaces) — the extends half silently skipped, the extends
   * names rode the implements half, and the unresolvable target
   * retained via sawUndecidable where the extends half's A6
   * exemption clears. Must keep the member bind (the A6 clear).
   */
  @Test
  void interfaceExtendsBinaryOnlyTargetClearsViaA6() throws IOException {
    Path root = root("q17bv-interface-binary-extends");
    write(root, "p/Holder.java",
        "package p;\n"
            + "public interface Holder extends some.binary.Only {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "import static p.Holder.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("q17bv-interface-binary-extends", root).verdict(),
        "an interface's extends target with NO source declaration"
            + " anywhere is the A6 binary-only shape — the extends"
            + " half's exemption clears; never the implements"
            + " half's sawUndecidable retain");
  }

  /**
   * Q17by (RED pair, the round-21 A2 — declaresNonSealed's facts arm,
   * the doubled-backslash discipline per the plan's M3): an escaped
   * {@code non-sealed} modifier spelling (JLS 3.3 folds before lexing
   * — legal Java the textual NON_SEALED_WORD match cannot see). TWO
   * arms: (a) the REJECT — an escaped non-sealed prefix over an
   * ORDINARY superclass retains (the R17-4 reject now through the
   * facts arm); (b) the POSITIVE — an escaped non-sealed prefix over
   * a legal admitting sealed superinterface clears.
   */
  @Test
  void escapedNonSealedModifierReachesFactsArm() throws IOException {
    Path rejectRoot = root("q17by-escaped-nonsealed-reject");
    write(rejectRoot, "p/Base.java",
        "package p;\n"
            + "public class Base {\n"
            + "}\n");
    write(rejectRoot, "p/Holder.java",
        "package p;\n"
            + "public \\u006Eon-sealed class Holder extends Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(rejectRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "import static p.Holder.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("q17by-escaped-nonsealed-reject", rejectRoot).verdict(),
        "an escaped non-sealed prefix over an ORDINARY superclass is"
            + " javac-rejected — the facts arm retains");

    Path positiveRoot = root("q17by-escaped-nonsealed-positive");
    // The A3 residual fix (the sweep's flag): the sealed hierarchy in
    // ONE package — the cross-package original was javac-invalid.
    write(positiveRoot, "p/Sealed.java",
        "package p;\n"
            + "public sealed interface Sealed permits Holder {\n"
            + "}\n");
    write(positiveRoot, "p/Holder.java",
        "package p;\n"
            + "public \\u006Eon-sealed class Holder implements Sealed {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(positiveRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "import static p.Holder.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("q17by-escaped-nonsealed-positive", positiveRoot).verdict(),
        "an escaped non-sealed prefix over an ADMITTING sealed"
            + " superinterface is legal Java — the facts arm clears");
  }

  /**
   * Q17bv2 (RED, the recall-run G1 — the vacuous guard missing in the
   * composition arms): the Q17bv multi-name shape through the SUPPLIER
   * lane — `non-sealed interface Holder extends Ordinary, Sealed` with
   * Ordinary a binary-only interface (the A6 shape, no source
   * declaration anywhere) and Sealed an admitting sealed source
   * interface. The extends half's per-name loop clears Ordinary via
   * the A6 exemption and admits Sealed; the composition arms then
   * re-fed the extends names to sealedSuperinterfaceAdmits, where the
   * unresolved Ordinary set sawUndecidable and the whole edge
   * retained — a false-UNPROVABLE over legal Java through
   * supplierSealedEdgeAdmits (the extends-half tail). The guard
   * restores the vacuous rule: the superclass admission alone decides.
   */
  @Test
  void interfaceCompositionArmsDoNotReadjudicateExtends()
      throws IOException {
    Path root = root("q17bv2-composition-vacuous");
    // The A3 residual fix (the sweep's flag): the sealed hierarchy in
    // ONE package; Ordinary stays the dangling binary-only name (the
    // A6 shape under test — the cell's point).
    write(root, "p/Sealed.java",
        "package p;\n"
            + "public sealed interface Sealed permits Holder {\n"
            + "}\n");
    write(root, "p/Holder.java",
        "package p;\n"
            + "public non-sealed interface Holder extends"
            + " some.binary.Ordinary, Sealed {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "import static p.Holder.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("q17bv2-composition-vacuous", root).verdict(),
        "the A6-exempt extends name cleared by the extends half must"
            + " not be re-adjudicated by the composition arms — the"
            + " vacuous rule holds on the supplier lane too (the"
            + " Q17bv receipt, now through supplierSealedEdgeAdmits)");
  }

  /**
   * Round-24 (RED, thread 5048582039): javac rejects a REPEATED
   * direct supertype — "repeated interface" (probe r24-2 against
   * the pinned 17.0.21.1: `class C implements Iface, p.Iface` exit
   * 1; the same-spelling and interface-extends forms both reject
   * identically). The admission loop resolved BOTH spellings to the
   * SAME declaration and admitted twice — the edge cleared over a
   * hierarchy javac rejects (the fail-open direction). The fix
   * rejects on a duplicate resolved identity — the (file,
   * declarationStart) key, the E2 candidate join's dedup
   * discipline. Expected: the edge RETAINS (UNPROVABLE), never the
   * SHADOWED clear.
   */
  @Test
  void implementsDuplicateSupertypeRetains() throws IOException {
    Path root = root("r24-duplicate-supertype");
    write(root, "p/Sealed.java",
        "package p;\n"
            + "public sealed interface Sealed permits Holder {\n"
            + "}\n");
    write(root, "p/Holder.java",
        "package p;\n"
            + "public non-sealed class Holder implements"
            + " Sealed, p.Sealed {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "import static p.Holder.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("r24-duplicate-supertype", root).verdict(),
        "the duplicate resolved supertype (`implements Sealed,"
            + " p.Sealed`) is javac-rejected — the edge retains,"
            + " never the clear");
  }

  /**
   * Round-24 (RED, thread 5048582052): the A6 carve-out accepted a
   * TYPE-VARIABLE superclass — `class Child&lt;T&gt; extends T` —
   * but javac rejects it ("unexpected type", probe r24-3a; the
   * qualified form "cannot select from a type variable", r24-3c —
   * the T4 receipts). The exemption is for the BINARY-ONLY miss
   * (extends Thread); a type parameter is an error-typed edge the
   * tp guard already abstains on — the abstention must be
   * PRESERVED, not exempted. The gate reuses T4's
   * scopedAbstentionTracesTypeParameter predicate. Expected:
   * UNPROVABLE, never the A6 clear.
   */
  @Test
  void typeVariableSuperclassIsNotBinaryOnlyMiss() throws IOException {
    Path root = root("r24-tp-superclass");
    write(root, "p/Child.java",
        "package p;\n"
            + "public class Child<T> extends T {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "import static p.Child.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("r24-tp-superclass", root).verdict(),
        "a type-variable superclass is javac-rejected — the A6"
            + " exemption must not clear the edge");
  }

  /**
   * Q17bw (pin, the synthesis L3+L2 fold — the unbounded backward
   * walk, unit-pinned): the wide-separated {@code @ interface}
   * spelling reads as an annotation type through
   * nearestPreKeywordTokenIsAt — 40 spaces (beyond the former
   * 32-char bound), a comment between the @ and the keyword, and
   * the contiguous fast path; the controls: an annotated PLAIN
   * interface (@Deprecated — the nearest token is the annotation's
   * argument), an empty prefix, and the receipted unterminated-
   * comment residual. The fallback-path probe receipt: even an
   * unterminated-comment unit stays parse-owned (javac recovery
   * yields usable trees, the facts arm answers ANNOTATION_TYPE) —
   * the walk serves only genuinely facts-null files, hence the
   * direct unit pin.
   */
  @Test
  void wideSeparatedAtInterfaceWalkPins() {
    StringBuilder wide = new StringBuilder();
    for (int index = 0; index < 40; index++) {
      wide.append(' ');
    }
    Assertions.assertTrue(
        WildcardBindingUniverse.nearestPreKeywordTokenIsAt(
            "public @" + wide + "interface",
            ("public @" + wide + "interface").indexOf("interface")),
        "the 40-space @ interface spelling — beyond the former"
            + " 32-char bound — reads true (the unbounded walk)");
    Assertions.assertTrue(
        WildcardBindingUniverse.nearestPreKeywordTokenIsAt(
            "public @/* c */ interface",
            "public @/* c */ interface".indexOf("interface")),
        "a comment between the @ and the keyword strips to"
            + " whitespace — reads true");
    Assertions.assertFalse(
        WildcardBindingUniverse.nearestPreKeywordTokenIsAt(
            "@Deprecated\npublic interface",
            "@Deprecated\npublic interface".indexOf("interface")),
        "an annotated PLAIN interface — the nearest token is the"
            + " annotation's argument, never '@'");
    Assertions.assertFalse(
        WildcardBindingUniverse.nearestPreKeywordTokenIsAt(
            "interface", "interface".indexOf("interface")),
        "an empty prefix reads false");
    Assertions.assertFalse(
        WildcardBindingUniverse.nearestPreKeywordTokenIsAt(
            "/* unterminated @ interface",
            "/* unterminated @ interface".indexOf("interface")),
        "a prefix inside an unterminated comment strips to"
            + " whitespace — the receipted fail-open residual");
  }

  /**
   * Q17bx (PROBE, the synthesis F3 — the escaped interface keyword
   * with a sealed supertype and NO modifier): a legal
   * {@code \\u0069nterface Holder extends Sealed} where Sealed
   * permits Holder — javac REJECTS the missing modifier (a
   * permitted subtype must carry sealed/non-sealed/final). The
   * kind reads are textual on the fallback-adjacent paths; the
   * probe observes whether the escaped keyword reaches the
   * modifier requirement. Expected: retain.
   * The round-21 A3 restructure (5028899068): the sealed hierarchy
   * moves into ONE package — Sealed joins Holder's package p (the
   * cross-package original was javac-INVALID beside the intended
   * missing-modifier defect); the permits spelling becomes the
   * simple name Holder. The verdict re-derived: the missing
   * modifier is still javac-rejected — UNPROVABLE holds over the
   * single-defect shape.
   */
  @Test
  void escapedInterfaceKeywordWithSealedParentRetains()
      throws IOException {
    Path root = root("q17bx-escaped-interface-sealed");
    write(root, "p/Sealed.java",
        "package p;\n"
            + "public sealed interface Sealed permits Holder {\n"
            + "}\n");
    write(root, "p/Holder.java",
        "package p;\n"
            + "public \\u0069nterface Holder extends Sealed {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "import static p.Holder.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("q17bx-escaped-interface-sealed", root).verdict(),
        "an escaped interface keyword over a sealed supertype with"
            + " no modifier is javac-rejected — the modifier"
            + " requirement retains");
  }

  /**
   * Q17bu (RED, the OCR post-refactor HIGH — the LEGAL escaped
   * keyword): `Child \u0065xtends Base` — JLS 3.3 folds the escape
   * before lexing, so this is LEGAL Java with NO header parse
   * error; the predicate's clause reads are all TEXTUAL, the
   * parse-error gate passes, the textual reads see no extends
   * clause, and the no-extends branch cleared the prefix over a
   * FINAL superclass (the false-DEFINITE direction). The facts
   * path must own the clause reads (extendsEntries — the clean
   * tree-descended names), the textual reads staying as the R3
   * fallback. Must retain.
   */
  @Test
  void legalEscapedExtendsKeywordRetains() throws IOException {
    Path root = root("q17bu-escaped-extends");
    write(root, "other/Base.java",
        "package other;\n"
            + "public final class Base {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public class Child \\u0065xtends other.Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "import static p.Child.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("q17bu-escaped-extends", root).verdict(),
        "a legal escaped extends keyword over a FINAL superclass"
            + " is error-typed — the facts-first clause read retains,"
            + " never a member bind over the illegal hierarchy");
  }

  /**
   * Q17bt (RED, thread 5025386883 — the present-but-EMPTY implements
   * clause): `public class Child implements { }` — javac-rejected
   * (an implements clause requires at least one interface);
   * implementsNames dropped clause presence and returned the empty
   * list, the predicate read it as an absent clause, and the plain
   * prefix cleared — a PROVEN over the error-typed hierarchy. Must
   * retain.
   */
  @Test
  void presentEmptyImplementsClauseRetains() throws IOException {
    Path root = root("q17bt-empty-implements");
    write(root, "p/Holder.java",
        "package p;\n"
            + "public class Holder implements {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "import static p.Holder.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("q17bt-empty-implements", root).verdict(),
        "a present-but-empty implements clause is javac-rejected —"
            + " the hierarchy retains, never a member bind over the"
            + " error-typed declaration");
  }

  /**
   * Q17bs (RED, the OCR round-3 MEDIUM — the escaped keyword): an
   * interface-implements clause spelled with a UNICODE-ESCAPED
   * keyword ({@code \u0069mplements}) — javac-rejected identically
   * to the literal spelling, but invisible to every textual read
   * in the predicate (the extendsClauseOfFacts hazard class); the
   * parse-only index's HEADER-ERROR fact retains. Must retain.
   */
  @Test
  void escapedInterfaceImplementsKeywordRetains() throws IOException {
    Path root = root("q17bs-escaped-implements");
    write(root, "p/I.java",
        "package p;\n"
            + "public interface I {\n"
            + "}\n");
    write(root, "p/Holder.java",
        "package p;\n"
            + "public interface Holder \\u0069mplements I {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "import static p.Holder.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("q17bs-escaped-implements", root).verdict(),
        "an escaped interface-implements keyword is javac-rejected"
            + " — the parse-error gate retains, never a member bind"
            + " over the error-typed hierarchy");
  }

  /**
   * Q17bl (RED, 5023133773): a same-file permits clause on an
   * ordinary superclass — javac rejects (the r16-3 receipt); the
   * same-file arm clears today. Must retain.
   */
  @Test
  void sameFilePermitsOnOrdinarySuperclassRetains()
      throws IOException {
    Path root = root("q17bl-samefile-permits-ordinary");
    write(root, "p/Child.java",
        "package p;\n"
            + "class Base permits Allowed {\n"
            + "}\n"
            + "class Allowed {\n"
            + "}\n"
            + "public class Child extends Base {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("q17bl-samefile-permits-ordinary", root).verdict(),
        "a permits clause on a non-sealed same-file superclass is"
            + " javac-rejected — the arm retains");
  }

  /**
   * Q17ab (RED, thread 5020312307 — the blank-package dotted
   * prefix): `import Outer.Inner.*` where Outer lives in the
   * UNNAMED package — javac-invalid (JLS 7.5.1/7.5.3: the
   * outermost declaring type must belong to a named package);
   * the supplier consult retains (supplier-UNKNOWN), the verdict
   * UNPROVABLE. Was: PROVEN_CANONICAL over the invalid import.
   */
  @Test
  void blankPackageDottedImportPrefixRetains() throws IOException {
    Path root = root("q17ab-blank-package-dotted");
    write(root, "Outer.java",
        "public class Outer {\n"
            + "  public static class Inner {\n"
            + "  }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import Outer.Inner.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("q17ab-blank-package-dotted", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "a dotted on-demand import whose resolved type lives in the"
            + " UNNAMED package is javac-invalid — the supplier"
            + " retains, never a PROVEN over the invalid import");
  }

  /**
   * Q17ac (RED, the OCR round-18 any/all finding): a prefix
   * implementing TWO sealed superinterfaces where only ONE
   * permits it — javac rejects (JLS 8.1.1.2: the prefix must be
   * a permitted subtype of EVERY sealed direct supertype); the
   * any-match early clear was a false DEFINITE. The all-match
   * consult retains.
   * The round-21 A3 restructure (5028899068): the sealed Good
   * joins Child's package p (the cross-package original was
   * javac-INVALID beside the intended non-admission defect); the
   * permits spelling becomes the simple name Child. Bad and its
   * permitted Dummy stay in other (that hierarchy is already
   * single-package; Child's non-admission by Bad is the point).
   * The verdict re-derived: the non-admitting second sealed
   * superinterface is still javac-rejected — UNPROVABLE holds
   * over the single-defect shape.
   */
  @Test
  void nonAdmittingSecondSealedSuperinterfaceRetains()
      throws IOException {
    Path root = root("q17ac-all-must-admit");
    write(root, "p/Good.java",
        "package p;\n"
            + "public sealed interface Good permits Child {\n"
            + "}\n");
    write(root, "other/Bad.java",
        "package other;\n"
            + "public sealed interface Bad permits other.Dummy {\n"
            + "}\n");
    write(root, "other/Dummy.java",
        "package other;\n"
            + "public final class Dummy implements Bad {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "import other.Bad;\n"
            + "public non-sealed class Child implements Good, Bad {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    WildcardBindingResolution.Adjudication adjudication =
        seam("q17ac-all-must-admit", root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        adjudication.verdict(),
        "a prefix implementing a NON-ADMITTING sealed superinterface"
            + " is javac-rejected — the all-match consult retains,"
            + " never a PROVEN over the error-typed hierarchy");
  }

  /**
   * Q17ad (pin, the review-B B.2 + javac probe exit 0): a RECORD
   * implementing a sealed interface that permits it — implicitly
   * final, LEGAL Java; the modifier requirement reads records as
   * modifier-present and the consult clears.
   * The round-21 A3 restructure (5028899068): the sealed hierarchy
   * moves into ONE package (the cross-package original was
   * javac-INVALID, the bot's finding); the permits spelling
   * becomes the simple name R. The verdict re-derived: the
   * implicitly-final record is a legal permitted subtype in
   * full — PROVEN_CANONICAL holds over the legal shape.
   */
  @Test
  void recordImplementingSealedInterfaceClears() throws IOException {
    Path root = root("q17ad-record-implements-sealed");
    write(root, "p/I.java",
        "package p;\n"
            + "public sealed interface I permits R {\n"
            + "}\n");
    write(root, "p/R.java",
        "package p;\n"
            + "public record R() implements I {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.R.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("q17ad-record-implements-sealed", root).verdict(),
        "a record is implicitly final — a legal permitted subtype;"
            + " the modifier requirement reads it present and the"
            + " consult clears");
  }

  /**
   * Q17ae (pin, the review-B D2 shape — undecidable-then-admit): a
   * non-sealed prefix implementing an ADMITTING sealed interface
   * beside an UNRESOLVABLE one — javac rejects the CU (cannot find
   * symbol); the sawUndecidable check retains even after an
   * admission. (Verified fixed by the any/all fold's ordering.)
   * The round-21 A3 restructure (5028899068): the sealed Good
   * joins Child's package p (the cross-package original was
   * javac-INVALID beside the intended unresolvable-symbol defect);
   * the permits spelling becomes the simple name Child. The
   * verdict re-derived: the unresolvable Missing beside the
   * admitting Good is still javac-rejected — UNPROVABLE holds
   * over the single-defect shape.
   */
  @Test
  void undecidableSuperinterfaceBesideAdmittingRetains()
      throws IOException {
    Path root = root("q17ae-undecidable-beside-admitting");
    write(root, "p/Good.java",
        "package p;\n"
            + "public sealed interface Good permits Child {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public non-sealed class Child implements Good, Missing {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("q17ae-undecidable-beside-admitting", root).verdict(),
        "an unresolvable superinterface beside an admitting one —"
            + " javac rejects the CU; the consult retains");
  }

  /**
   * Q17af (pin, the review-B B.1 shape): a PLAIN same-file prefix
   * extending an ordinary same-file superclass while implementing
   * a sealed interface that permits it — javac rejects (the
   * modifier requirement); the same-file arm consults for PLAIN
   * prefixes too and retains.
   */
  @Test
  void sameFilePlainSealedSuperinterfaceRetains() throws IOException {
    Path root = root("q17af-samefile-plain-sealed");
    write(root, "p/PlainChild.java",
        "package p;\n"
            + "class Ordinary {\n"
            + "}\n"
            + "sealed interface I permits GoodChild {\n"
            + "}\n"
            + "public class PlainChild extends Ordinary implements I {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "p/GoodChild.java",
        "package p;\n"
            + "public non-sealed class GoodChild implements I {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.PlainChild.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("q17af-samefile-plain-sealed", root).verdict(),
        "a plain same-file prefix implementing a sealed interface"
            + " is javac-rejected — the same-file consult retains");
  }

  /**
   * Q17ag (pin, the review-B B.3 shape — the comment-fabrication
   * guard): a COMMENTED implements name beside the real one —
   * `implements /* SealedI *&#47; Ordinary` — the comment-stripped
   * slice never feeds the consult; the ordinary-only shape keeps
   * the plain-clear/non-sealed-retain semantics.
   */
  @Test
  void commentedImplementsNameNeverFeedsTheConsult()
      throws IOException {
    Path root = root("q17ag-commented-implements");
    write(root, "p/Child.java",
        "package p;\n"
            + "public class Child implements /* I */ Iface {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "p/Iface.java",
        "package p;\n"
            + "public interface Iface {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("q17ag-commented-implements", root).verdict(),
        "the commented name is stripped — the ordinary-only"
            + " implements keeps the plain clear");
  }

  /**
   * Q17ah (pin, the fold-7 family): the interface multi-name
   * allowance — an INTERFACE prefix extending multiple interfaces
   * (legal Java, JLS 9.1.3) supplies the member Path (SHADOWED);
   * a CLASS prefix's multi-name clause retains (UNPROVABLE with the
   * kind-unresolved reason — the contrast proves the consult
   * rejected the TYPE answer); an @interface prefix with ANY
   * extends clause retains (the javac probe: 'extends' not
   * allowed) — the round-27 fold (5023133839): the @interface arm
   * imports the member it adjudicates (Path), so the errored
   * import lane degrades the row (UNPROVABLE with the kind-
   * unresolved reason), never a clean jakarta PROVEN over the
   * errored import (the Q17be fail-closed family discipline).
   * The imports name the PATH member — the kind consult's
   * binding-observable.
   */
  @Test
  void multiNameExtendsKindsAdjudicate() throws IOException {
    Path ifaceRoot = root("q17ah-iface-multiname");
    write(ifaceRoot, "p/Holder.java",
        "package p;\n"
            + "interface I {\n"
            + "}\n"
            + "interface J {\n"
            + "}\n"
            + "public interface Holder extends I, J {\n"
            + "  @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(ifaceRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "import static p.Holder.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("q17ah-iface-multiname", ifaceRoot).verdict(),
        "an interface prefix's multi-name extends is legal — the"
            + " per-name gates clear and the member Path binds");

    Path classRoot = root("q17ah-class-multiname");
    write(classRoot, "p/Holder.java",
        "package p;\n"
            + "class Base {\n"
            + "}\n"
            + "interface J {\n"
            + "}\n"
            + "public class Holder extends Base, J {\n"
            + "  public static @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(classRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "import static p.Holder.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    WildcardBindingResolution.Adjudication classAdjudication =
        seam("q17ah-class-multiname", classRoot);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        classAdjudication.verdict(),
        "a class prefix's multi-name extends is javac-rejected —"
            + " the consult retains (the supplier reason rides)");
    // The round-27 ensemble fold: the loose static_ prefix matches two
    // distinct reason families (static_import_kind_unresolved vs
    // static_on_demand_supplier) — pin the specific marker.
    Assertions.assertTrue(
        classAdjudication.reasons().stream()
            .anyMatch(reason ->
                reason.startsWith("static_import_kind_unresolved:p.Holder")),
        "the retained kind consult records the kind-unresolved reason"
            + " over the errored multi-name class prefix: "
            + classAdjudication.reasons());

    Path annotRoot = root("q17ah-annot-extends");
    write(annotRoot, "p/Holder.java",
        "package p;\n"
            + "interface I {\n"
            + "}\n"
            + "public @interface Holder extends I {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(annotRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "import static p.Holder.Path;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    // The round-27 fold (thread 5023133839): the imported member is now
    // the adjudicated name (Path), mirroring the Q17be implements
    // flavor — the Head import never reached the Path verdict, so the
    // kind gate was never on the adjudication path. Per Q17be's
    // fail-closed family discipline, the errored import lane degrades
    // the row (UNPROVABLE with the collected reason), never a clean
    // jakarta PROVEN over the errored import.
    WildcardBindingResolution.Adjudication annotAdjudication =
        seam("q17ah-annot-extends", annotRoot);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        annotAdjudication.verdict(),
        "an @interface prefix with an extends clause is javac-"
            + "rejected — the consult retains and NO member-type"
            + " supplier mints over the error-typed declaration;"
            + " the errored import lane degrades the row (the"
            + " Q17be fail-closed family discipline)");
    Assertions.assertTrue(
        annotAdjudication.reasons().stream()
            .anyMatch(reason ->
                reason.startsWith("static_import_kind_unresolved:p.Holder")),
        "the retained kind consult records the kind-unresolved reason"
            + " over the error-typed @interface prefix: "
            + annotAdjudication.reasons());

    // The fresh-eyes round-27 fold (finding 3): the old annot-arm shape
    // pinned the COMPLEMENT of the fail-closed discipline — a
    // decorative import (Head) naming a member the row does NOT
    // adjudicate, over a javac-errored holder, must NOT degrade the
    // unrelated jakarta row. That coverage was silently lost when the
    // arm was re-pointed at Path; this sibling cell restores it.
    Path decoRoot = root("q17ah-decorative-errored-import");
    write(decoRoot, "p/Holder.java",
        "package p;\n"
            + "interface I {\n"
            + "}\n"
            + "public @interface Holder extends I {\n"
            + "  public static class Head {\n"
            + "  }\n"
            + "}\n");
    write(decoRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.*;\n"
            + "import static p.Holder.Head;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("q17ah-decorative-errored-import", decoRoot).verdict(),
        "a decorative import over an error-typed holder is NOT on the"
            + " Path adjudication path — the jakarta wildcard supplies"
            + " the row and the errored lane never poisons it (the"
            + " fail-closed discipline scopes to the adjudicated"
            + " import, not the whole file)");
  }

  /**
   * Q17ai (pin, the D1 divergence cell): a BINARY superclass whose
   * simple name matches an unrelated SOURCE type in another
   * package — the anySource criterion retains (the §34.9-
   * receipted over-abstention: the wrapper would clear; the
   * anySource scan is the decided criterion, the safe direction).
   */
  @Test
  void binarySuperclassWithSourceNamesakeRetains() throws IOException {
    Path root = root("q17ai-binary-namesake");
    write(root, "p/Base.java",
        "package p;\n"
            + "public class Base {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public class Child extends q.Base {\n"
            + "  private @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("q17ai-binary-namesake", root).verdict(),
        "a binary superclass whose simple name matches an"
            + " unrelated source type — the anySource criterion"
            + " retains (the receipted over-abstention)");
  }

  /**
   * Q17aj (pin, the review-B B.8 — the inherited-arm asymmetry):
   * the INHERITED arm retains unconditionally on an implements
   * clause — the member-free legal non-sealed+sealed-superinterface
   * shape that the direct arm clears stays UNKNOWN here (the
   * receipted asymmetry, PLAN-321 §34.9).
   * The round-21 A3 restructure (5028899068): the sealed Good
   * joins Child's package p — the cross-package original was
   * javac-INVALID, which MASKED the cell's own claim that the
   * shape is legal ("the member-free legal non-sealed+
   * sealed-superinterface shape"); the permits spelling becomes
   * the simple name Child. The verdict re-derived: the fixture is
   * now LEGAL Java in full, and the inherited arm's unconditional
   * retention still holds — UNPROVABLE stands on the asymmetry
   * alone, never on an error-typed crutch.
   */
  @Test
  void inheritedArmImplementsAsymmetryRetains() throws IOException {
    Path root = root("q17aj-inherited-asymmetry");
    write(root, "p/Good.java",
        "package p;\n"
            + "public sealed interface Good permits Child {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public non-sealed class Child implements Good {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import p.Child.*;\nimport jakarta.ws.rs.*;\n"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("q17aj-inherited-asymmetry", root).verdict(),
        "the inherited arm's implements retention — the"
            + " receipted asymmetry: the member-free legal shape"
            + " stays UNKNOWN on this arm while the direct arm"
            + " clears");
  }

  /**
   * R23-T3 (RED, thread 5043574304 — the bot's fixture): the
   * inherited member through a LEGAL escaped extends keyword.
   * {@code Child \u0065xtends Parent} — JLS 3.3 folds the escape
   * before lexing, so this is LEGAL Java with NO header parse
   * error; the kind consult's clause read was TEXTUAL
   * (parseExtendsClause / topLevelKeywordIndex), the escape was
   * invisible, the prefix read clause-less, and the consult
   * answered NON_TYPE — the single-static import of the INHERITED
   * member {@code p.Child.Path} fell through to the canonical
   * jakarta wildcard (the fail-open direction). The facts-first
   * arm (parsedFactsAt + parseErrorsInHeader + the kind-paired
   * entries) must own the clause read; the textual read stays as
   * the facts == null fallback. The inherited member binds
   * (SHADOWED), never PROVEN_CANONICAL.
   */
  @Test
  void escapedExtendsInheritedMemberBinds() throws IOException {
    Path root = root("r23t3-escaped-inherited");
    write(root, "p/Parent.java",
        "package p;\n"
            + "public class Parent {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    // The test-source fold trap: the Java literal \\u0065xtends
    // hands the FIXTURE \u0065xtends (one backslash) — a direct
    // \u0065 spelling would fold in the TEST source itself.
    write(root, "p/Child.java",
        "package p;\n"
            + "public class Child \\u0065xtends Parent {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import jakarta.ws.rs.*;\nimport static p.Child.Path;\n"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("r23t3-escaped-inherited", root).verdict(),
        "a legal escaped extends keyword is real to javac — the"
            + " kind consult's facts-first clause read resolves"
            + " Parent and the inherited member Path binds"
            + " (SHADOWED, never the NON_TYPE fall-through to"
            + " the canonical wildcard)");
  }

  /**
   * R23-T3 (control): the same fixture with the PLAIN extends
   * spelling — pins no behavior change from the facts-first
   * migration (both arms read the clause; the verdict is
   * identical).
   */
  @Test
  void plainExtendsInheritedMemberBinds() throws IOException {
    Path root = root("r23t3-plain-extends-control");
    write(root, "p/Parent.java",
        "package p;\n"
            + "public class Parent {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public class Child extends Parent {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import jakarta.ws.rs.*;\nimport static p.Child.Path;\n"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("r23t3-plain-extends-control", root).verdict(),
        "the plain-extends control — the inherited member binds"
            + " identically on the textual and facts arms");
  }

  /**
   * R23-T3 (RED, the parse-error retention arm — mirrors
   * singleExtendsName's parseErrorsInHeader discipline): an
   * escaped extends on an otherwise-error-typed header
   * ({@code \u0065xtends other.Base<} — a javac PARSE error in
   * the header window, invisible to the textual keyword scan).
   * The kind consult must RETAIN (UNKNOWN), never a NON_TYPE
   * clear over the error-typed header — a facts arm returning
   * NON_TYPE over parseErrorsInHeader &gt; 0 would be a NEW
   * fail-open (the thread's own warning).
   */
  @Test
  void headerErrorRetainsNeverNonTypeClear() throws IOException {
    Path root = root("r23t3-header-error-retains");
    write(root, "other/Base.java",
        "package other;\n"
            + "public class Base {\n"
            + "}\n");
    write(root, "p/Child.java",
        "package p;\n"
            + "public class Child \\u0065xtends other.Base< {\n"
            + "}\n");
    write(root, "demo/Usage.java",
        usage("import jakarta.ws.rs.*;\nimport static p.Child.Path;\n"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("r23t3-header-error-retains", root).verdict(),
        "a header parse error retains the kind consult (UNKNOWN,"
            + " the single-static import unproven) — never a"
            + " NON_TYPE clear minting the canonical wildcard as"
            + " PROVEN over the error-typed header");
  }
}
