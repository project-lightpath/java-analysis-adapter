package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Issue #71: advisory-driven visibility cells (PLAN-71 test matrix).
 *
 * <p>Exclusion governs what is PUBLISHED as production facts; explicit
 * selection governs what we can SEE for investigation — and everything
 * seen carries its provenance/scope label. These cells pin the advisory
 * lookup (resolve named types wherever they live, labeled), the
 * non-collapse of duplicate declarations, and the CVE-shaped fact-mention
 * join.
 */
class AdvisoryTypeLookupTest {

  @TempDir Path temp;

  // ------------------------------------------------------------------
  // A-cells: resolution and labeling
  // ------------------------------------------------------------------

  /** A1: the CVE shape — type declared only in an out-of-scope TEST root. */
  @Test
  void testOnlyTypeResolvesWithTestScopeLabel() throws IOException {
    Path root = temp.resolve("a1");
    Path sourceRoot = root.resolve("src/main/java");
    Path testRoot = root.resolve("src/test/java");
    write(sourceRoot, "demo/App.java", "package demo; public class App {}");
    write(testRoot, "demo/VulnerableClient.java",
        "package demo; public class VulnerableClient {}");
    AnalysisContext context = baseBuilder("a1", root, sourceRoot)
        .sourceRoot("src/test/java", testRoot, AnalysisContext.Scope.TEST, true)
        .build();

    Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> answer =
        AdvisoryTypeLookup.of(context).resolve("demo.VulnerableClient");

    assertTrue(answer.isPresent());
    assertEquals("demo.VulnerableClient", answer.get().typeName());
    assertEquals(1, answer.get().sites().size());
    AdvisoryTypeLookup.AdvisoryTypeAnswer.DeclarationSite site =
        answer.get().sites().get(0);
    assertTrue(site.displayPath().endsWith("VulnerableClient.java"),
        site.displayPath());
    assertEquals("test/included", site.scopeLabel());
    assertFalse(site.admittedToDefaultFacts());
  }

  /** A2: nested EXCLUDED generated root under an included production root. */
  @Test
  void nestedExcludedRootResolvesWithExcludedLabel() throws IOException {
    Path root = temp.resolve("a2");
    Path sourceRoot = root.resolve("src/main/java");
    Path generatedRoot = root.resolve("generated-src/main/java");
    Path excludedNested = generatedRoot.resolve("excluded");
    write(sourceRoot, "demo/App.java", "package demo; public class App {}");
    write(excludedNested, "demo/generated/ExcludedMapper.java",
        "package demo.generated; public class ExcludedMapper {}");
    AnalysisContext context = baseBuilder("a2", root, sourceRoot)
        .generatedSourceRoot("generated-src/main/java", generatedRoot,
            AnalysisContext.Scope.PRODUCTION, true, true, null)
        .generatedSourceRoot("generated-src/excluded", excludedNested,
            AnalysisContext.Scope.PRODUCTION, false, false, null)
        .build();

    Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> answer =
        AdvisoryTypeLookup.of(context).resolve("demo.generated.ExcludedMapper");

    assertTrue(answer.isPresent());
    assertEquals(1, answer.get().sites().size());
    AdvisoryTypeLookup.AdvisoryTypeAnswer.DeclarationSite site =
        answer.get().sites().get(0);
    assertEquals("production/excluded", site.scopeLabel());
    assertTrue(site.sourceRootGenerated());
    assertFalse(site.admittedToDefaultFacts());
  }

  /** A3: nested included TEST root under an included production root. */
  @Test
  void nestedTestRootGovernsItsOwnFiles() throws IOException {
    Path root = temp.resolve("a3");
    Path sourceRoot = root.resolve("src/main/java");
    Path testNested = sourceRoot.resolve("test-java");
    write(sourceRoot, "demo/App.java", "package demo; public class App {}");
    write(testNested, "demo/Extra.java", "package demo; public class Extra {}");
    AnalysisContext context = baseBuilder("a3", root, sourceRoot)
        .sourceRoot("src/main/java/test-java", testNested,
            AnalysisContext.Scope.TEST, true)
        .build();

    Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> answer =
        AdvisoryTypeLookup.of(context).resolve("demo.Extra");

    assertTrue(answer.isPresent());
    assertEquals(1, answer.get().sites().size());
    assertEquals("test/included", answer.get().sites().get(0).scopeLabel());
    assertFalse(answer.get().sites().get(0).admittedToDefaultFacts());
  }

  /** A4: included production root — admitted, consistent with the default scan. */
  @Test
  void productionTypeIsAdmittedAndConsistentWithDefaultScan() throws IOException {
    Path root = temp.resolve("a4");
    Path sourceRoot = root.resolve("src/main/java");
    write(sourceRoot, "demo/App.java", "package demo; public class App {}");
    AnalysisContext context = baseBuilder("a4", root, sourceRoot).build();

    Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> answer =
        AdvisoryTypeLookup.of(context).resolve("demo.App");

    assertTrue(answer.isPresent());
    assertEquals(1, answer.get().sites().size());
    AdvisoryTypeLookup.AdvisoryTypeAnswer.DeclarationSite site =
        answer.get().sites().get(0);
    assertEquals("production/included", site.scopeLabel());
    assertTrue(site.admittedToDefaultFacts());
    // The default scanner's file set contains the admitted site's file.
    List<String> defaultFiles = new SourceMetadataScanner(context).files()
        .stream().map(file -> file.displayPath()).toList();
    assertTrue(defaultFiles.contains(site.displayPath()),
        defaultFiles + " vs " + site.displayPath());
  }

  /** A5: a query that matches nothing is empty. */
  @Test
  void missingQueryIsEmpty() throws IOException {
    Path root = temp.resolve("a5");
    Path sourceRoot = root.resolve("src/main/java");
    write(sourceRoot, "demo/App.java", "package demo; public class App {}");
    AnalysisContext context = baseBuilder("a5", root, sourceRoot).build();

    assertEquals(Optional.empty(),
        AdvisoryTypeLookup.of(context).resolve("demo.Nowhere"));
  }

  /**
   * A6: nested spellings — binary, dotted, single- and multi-level — all
   * resolve to the enclosing top-level with the full nested remainder.
   */
  @Test
  void nestedSpellingsResolveToEnclosingTopLevel() throws IOException {
    Path root = temp.resolve("a6");
    Path sourceRoot = root.resolve("src/main/java");
    write(sourceRoot, "demo/Outer.java", """
        package demo;
        public class Outer {
          public class Inner {}
        }
        """);
    write(sourceRoot, "demo/A.java", """
        package demo;
        public class A {
          public class B {
            public class C {}
          }
        }
        """);
    AnalysisContext context = baseBuilder("a6", root, sourceRoot).build();
    AdvisoryTypeLookup lookup = AdvisoryTypeLookup.of(context);

    for (String spelling : List.of("demo.Outer$Inner", "demo.Outer.Inner")) {
      Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> answer =
          lookup.resolve(spelling);
      assertTrue(answer.isPresent(), spelling);
      assertEquals("demo.Outer", answer.get().typeName());
      assertEquals("Inner", answer.get().nestedTypeName());
      assertFalse(answer.get().nestedTypeUnverified(), spelling);
    }
    for (String spelling : List.of("demo.A$B$C", "demo.A.B.C")) {
      Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> answer =
          lookup.resolve(spelling);
      assertTrue(answer.isPresent(), spelling);
      assertEquals("demo.A", answer.get().typeName());
      assertEquals("B$C", answer.get().nestedTypeName());
      assertFalse(answer.get().nestedTypeUnverified(), spelling);
    }
  }

  /**
   * A7: the SAME FQCN declared in a production root AND a test root —
   * one answer, two sites in order, never collapsed.
   */
  @Test
  void duplicateDeclarationsAreNeverCollapsed() throws IOException {
    Path root = temp.resolve("a7");
    Path sourceRoot = root.resolve("src/main/java");
    Path testRoot = root.resolve("src/test/java");
    write(sourceRoot, "demo/Util.java", "package demo; public class Util {}");
    write(testRoot, "demo/Util.java", "package demo; public class Util {}");
    AnalysisContext context = baseBuilder("a7", root, sourceRoot)
        .sourceRoot("src/test/java", testRoot, AnalysisContext.Scope.TEST, true)
        .build();

    Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> answer =
        AdvisoryTypeLookup.of(context).resolve("demo.Util");

    assertTrue(answer.isPresent());
    assertEquals(2, answer.get().sites().size(), answer.get().toString());
    // Ordered: governing-root specificity, then display path — the
    // production root ("src/main/java") sorts before the test root.
    assertEquals("production/included", answer.get().sites().get(0).scopeLabel());
    assertTrue(answer.get().sites().get(0).admittedToDefaultFacts());
    assertEquals("test/included", answer.get().sites().get(1).scopeLabel());
    assertFalse(answer.get().sites().get(1).admittedToDefaultFacts());
  }

  /** A8: an unparsable declared .java file is recorded, never thrown. */
  @Test
  void unparsableDeclaredFileIsRecordedNotThrown() throws IOException {
    Path root = temp.resolve("a8");
    Path sourceRoot = root.resolve("src/main/java");
    write(sourceRoot, "demo/Good.java", "package demo; public class Good {}");
    write(sourceRoot, "demo/Broken.java", "package demo;\n// no top-level type\n");
    AnalysisContext context = baseBuilder("a8", root, sourceRoot).build();
    AdvisoryTypeLookup lookup = AdvisoryTypeLookup.of(context);

    assertTrue(lookup.resolve("demo.Good").isPresent());
    assertEquals(1, lookup.unparsedDeclaredFiles().size());
    assertTrue(lookup.unparsedDeclaredFiles().get(0).endsWith("Broken.java"),
        lookup.unparsedDeclaredFiles().toString());
  }

  /**
   * A10: secondary top-level types in one file — the walk's
   * first-type-only envelope key cannot see them, but the advisory
   * javac index can (issue #211: the advisory lane's NAME answers are
   * javac-first when the index is healthy; the site is the walked
   * file). The pre-#211 envelope pin expected empty; the recovery is
   * the umbrella-AC direction for the investigation-only lane.
   */
  @Test
  void secondaryTopLevelTypeIsInvisible() throws IOException {
    Path root = temp.resolve("a10");
    Path sourceRoot = root.resolve("src/main/java");
    write(sourceRoot, "demo/First.java",
        "package demo; public class First {} class Second {}");
    AnalysisContext context = baseBuilder("a10", root, sourceRoot).build();

    assertTrue(AdvisoryTypeLookup.of(context).resolve("demo.First").isPresent());
    Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> second =
        AdvisoryTypeLookup.of(context).resolve("demo.Second");
    assertTrue(second.isPresent(),
        "the index recovers the secondary top-level type the walk's "
            + "first-type envelope key cannot see");
    assertEquals("demo.Second", second.get().typeName());
    assertEquals(1, second.get().sites().size());
    assertTrue(second.get().sites().get(0).displayPath().endsWith("First.java"),
        second.get().sites().toString());
  }

  /** A11: a declared root whose directory is missing is recorded, not silent. */
  @Test
  void missingDeclaredRootIsRecorded() throws IOException {
    Path root = temp.resolve("a11");
    Path sourceRoot = root.resolve("src/main/java");
    write(sourceRoot, "demo/App.java", "package demo; public class App {}");
    AnalysisContext context = baseBuilder("a11", root, sourceRoot)
        .sourceRoot("src/test/java", root.resolve("src/test/java"),
            AnalysisContext.Scope.TEST, false)
        .build();
    AdvisoryTypeLookup lookup = AdvisoryTypeLookup.of(context);

    assertTrue(lookup.resolve("demo.App").isPresent());
    assertEquals(List.of("src/test/java"), lookup.missingDeclaredRoots());
  }

  /** A12: the label encoder agrees with #69's rootScopeLabel on shared shapes. */
  @Test
  void labelEncoderAgreesWithResourceLaneRootScopeLabel() throws IOException {
    Path root = temp.resolve("a12");
    Path sourceRoot = root.resolve("src/main/java");
    Path testRoot = root.resolve("src/test/java");
    Path generatedRoot = root.resolve("generated-src/main/java");
    Path excludedNested = generatedRoot.resolve("excluded");
    write(sourceRoot, "demo/App.java", "package demo; public class App {}");
    write(testRoot, "demo/Client.java", "package demo; public class Client {}");
    write(generatedRoot, "demo/generated/Kept.java",
        "package demo.generated; public class Kept {}");
    write(excludedNested, "demo/generated/Dropped.java",
        "package demo.generated; public class Dropped {}");
    AnalysisContext context = baseBuilder("a12", root, sourceRoot)
        .sourceRoot("src/test/java", testRoot, AnalysisContext.Scope.TEST, true)
        .generatedSourceRoot("generated-src/main/java", generatedRoot,
            AnalysisContext.Scope.PRODUCTION, true, true, null)
        .generatedSourceRoot("generated-src/excluded", excludedNested,
            AnalysisContext.Scope.PRODUCTION, false, false, null)
        .build();
    AdvisoryTypeLookup lookup = AdvisoryTypeLookup.of(context);

    Map<String, Path> declarations = new LinkedHashMap<>();
    declarations.put("demo.App", sourceRoot.resolve("demo/App.java"));
    declarations.put("demo.Client", testRoot.resolve("demo/Client.java"));
    declarations.put("demo.generated.Kept", generatedRoot.resolve("demo/generated/Kept.java"));
    declarations.put("demo.generated.Dropped", excludedNested.resolve("demo/generated/Dropped.java"));
    for (Map.Entry<String, Path> declaration : declarations.entrySet()) {
      AdvisoryTypeLookup.AdvisoryTypeAnswer answer =
          lookup.resolve(declaration.getKey())
              .orElseThrow(() -> new AssertionError(declaration.getKey()));
      assertEquals(1, answer.sites().size(), declaration.getKey());
      assertEquals(
          ServiceLoaderDescriptorProvenance.rootScopeLabel(
              context, declaration.getValue()),
          answer.sites().get(0).scopeLabel(),
          declaration.getKey());
    }
  }

  /**
   * A13: a symlinked declared root — the site's label and admission both
   * derive from the same LEXICAL governing root (internal consistency;
   * the documented divergence from #69's real-path labeling).
   */
  @Test
  void symlinkedRootStaysInternallyConsistent() throws IOException {
    Path root = temp.resolve("a13");
    Path sourceRoot = root.resolve("src/main/java");
    Path realTest = root.resolve("real-test");
    Path alias = root.resolve("alias-test");
    write(sourceRoot, "demo/App.java", "package demo; public class App {}");
    write(realTest, "demo/Sym.java", "package demo; public class Sym {}");
    Files.createSymbolicLink(alias, realTest);
    AnalysisContext context = baseBuilder("a13", root, sourceRoot)
        .sourceRoot("alias-test", alias, AnalysisContext.Scope.TEST, true)
        .build();

    Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> answer =
        AdvisoryTypeLookup.of(context).resolve("demo.Sym");

    assertTrue(answer.isPresent());
    assertEquals(1, answer.get().sites().size());
    AdvisoryTypeLookup.AdvisoryTypeAnswer.DeclarationSite site =
        answer.get().sites().get(0);
    assertEquals("test/included", site.scopeLabel());
    assertFalse(site.admittedToDefaultFacts());
  }

  /**
   * PLAN-211 §16 cell 25 (CodeRabbit B-69Q, main-path half): a cached
   * index member hit from a DELETED source file must not confirm a
   * nested chain the current walk does not declare. The walk keys
   * FIRST types only, so after deleting the test duplicate that
   * declared Inner, the surviving production Outer carries no such
   * declaration — the stale member hit keeps the chain UNVERIFIED.
   */
  @Test
  void staleMemberHitCannotConfirmAChain() throws IOException {
    Path root = temp.resolve("c25");
    Path sourceRoot = root.resolve("src/main/java");
    Path testRoot = root.resolve("src/test/java");
    write(sourceRoot, "demo/Outer.java",
        "package demo; public class Outer {}");
    write(testRoot, "demo/Duplicate.java", """
        package demo;
        class Outer {
          class Inner {}
        }
        """);
    AnalysisContext context = baseBuilder("c25", root, sourceRoot)
        .sourceRoot("src/test/java", testRoot,
            AnalysisContext.Scope.TEST, true)
        .build();
    // Warm the advisory index cache with both declarations.
    AdvisoryTypeLookup before = AdvisoryTypeLookup.of(context);
    assertTrue(before.resolve("demo.Outer$Inner").isPresent());
    assertTrue(before.resolve("demo.Outer$Inner")
        .filter(answer -> !answer.nestedTypeUnverified()).isPresent());

    // Delete the file whose member proved the chain; a NEW lookup on
    // the SAME context walks the current roots but reuses the cached
    // index: the stale member hit must not confirm the chain.
    Files.delete(testRoot.resolve("demo/Duplicate.java"));
    AdvisoryTypeLookup after = AdvisoryTypeLookup.of(context);
    Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> stale =
        after.resolve("demo.Outer$Inner");
    assertTrue(stale.isPresent(), "the surviving enclosing declaration "
        + "still answers");
    assertTrue(stale.get().nestedTypeUnverified(),
        "the chain is confirmed only by a hit in a file the current "
            + "walk does not contain — unverified, never a confirmed "
            + "declaration fact: " + stale.get());
  }

  /**
   * PLAN-211 §16 cell 25, second half (F1 + R2-F4 — the
   * re-derivation arm). The arm's home territory is a {@code $}-NAMED
   * owner: deriveQuery splits "demo.A$B$C" at the FIRST {@code $}, so
   * topLevel "demo.A" resolves no record and reDerivedAnswer runs. A
   * duplicate {@code A$B} SURVIVES in a current file while the
   * member-declaring file is deleted: without the T4 guard the cached
   * member hit would re-derive the chain through the surviving
   * owner's sites (confirming a chain the current walk does not
   * declare, unverified=false); with it, ownership is unproven —
   * empty, the textual verdict stands (abstention is the safe
   * direction).
   */
  @Test
  void staleMemberHitCannotReDeriveAChain() throws IOException {
    Path root = temp.resolve("c25b");
    Path sourceRoot = root.resolve("src/main/java");
    Path testRoot = root.resolve("src/test/java");
    // A$B is SECONDARY in the surviving file; the walk keys First.
    write(sourceRoot, "demo/First.java",
        "package demo; public class First {} class A$B {}");
    // The duplicate A$B that declares the member C — deleted below.
    write(testRoot, "demo/Duplicate.java",
        "package demo; class A$B { class C {} }");
    AnalysisContext context = baseBuilder("c25b", root, sourceRoot)
        .sourceRoot("src/test/java", testRoot,
            AnalysisContext.Scope.TEST, true)
        .build();
    // Warm the cache: the re-derivation arm answers through the
    // member hit (the current walk owns the declaring file).
    AdvisoryTypeLookup before = AdvisoryTypeLookup.of(context);
    Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> warm =
        before.resolve("demo.A$B$C");
    assertTrue(warm.isPresent() && !warm.get().nestedTypeUnverified(),
        "with the declaring file present the re-derivation arm "
            + "confirms the chain: " + warm);

    // Delete the member-declaring file; the duplicate owner SURVIVES.
    // The cached member hit proves nothing about the current walk —
    // the arm must not re-derive the chain from it.
    Files.delete(testRoot.resolve("demo/Duplicate.java"));
    AdvisoryTypeLookup after = AdvisoryTypeLookup.of(context);
    assertTrue(after.resolve("demo.A$B$C").isEmpty(),
        "a stale member hit whose file the current walk does not "
            + "contain never re-derives a chain — the textual verdict "
            + "stands: " + after.resolve("demo.A$B$C"));
  }

  /**
   * PLAN-211 §17 cell 29 (B-CCrLT — filter-then-select): BOTH
   * duplicate A$B declarations declare C; the file whose cached hit
   * resolves FIRST (the MAIN duplicate: the build order is
   * absolute-path-lexicographic) is deleted while the TEST duplicate
   * survives declaring the chain. The get(0)-then-guard rejects the
   * answer despite the surviving current declaration; the fix selects
   * the first CURRENT hit and returns empty only when none remain.
   */
  @Test
  void currentMemberHitIsSelectedBeforeRejection() throws IOException {
    Path root = temp.resolve("c29");
    Path sourceRoot = root.resolve("src/main/java");
    Path testRoot = root.resolve("src/test/java");
    // C declared in BOTH duplicates: the main file's cached hit is
    // get(0) (absolute-path sort); the SURVIVOR must still answer.
    write(sourceRoot, "demo/First.java",
        "package demo; public class First {} class A$B { class C {} }");
    write(testRoot, "demo/Duplicate.java",
        "package demo; class A$B { class C {} }");
    AnalysisContext context = baseBuilder("c29", root, sourceRoot)
        .sourceRoot("src/test/java", testRoot,
            AnalysisContext.Scope.TEST, true)
        .build();
    // Warm the cache with both duplicates present.
    AdvisoryTypeLookup before = AdvisoryTypeLookup.of(context);
    assertTrue(before.resolve("demo.A$B$C")
        .filter(answer -> !answer.nestedTypeUnverified()).isPresent());

    // Delete the MAIN duplicate (the get(0) cached hit's file); the
    // TEST duplicate survives and declares the chain.
    Files.delete(sourceRoot.resolve("demo/First.java"));
    AdvisoryTypeLookup after = AdvisoryTypeLookup.of(context);
    Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> survivor =
        after.resolve("demo.A$B$C");
    assertTrue(survivor.isPresent(),
        "the surviving current declaration must still answer — "
            + "rejection applies only when NO usable candidate "
            + "remains: " + survivor);
    assertTrue(!survivor.get().nestedTypeUnverified(),
        "the surviving declaration declares the chain: " + survivor);
    assertTrue(survivor.get().sites().stream()
            .anyMatch(site -> site.displayPath().contains("Duplicate")),
        "the site is the SURVIVING declaration's: " + survivor.get());
  }

  /**
   * PLAN-211 §17 cell 30 (B-CCrLd — content-staleness, committed
   * c25b geometry): the C-declaring TEST duplicate is REWRITTEN to an
   * empty A\$B — the file still exists, but NO current site declares
   * the chain. The cached member hit confirms through the hardcoded
   * false; the T8 grounding degrades it to UNVERIFIED with the sites
   * retained — never a fabricated confirmation.
   */
  @Test
  void contentStaleHitDegradesToUnverified() throws IOException {
    Path root = temp.resolve("c30");
    Path sourceRoot = root.resolve("src/main/java");
    Path testRoot = root.resolve("src/test/java");
    write(sourceRoot, "demo/First.java",
        "package demo; public class First {} class A$B {}");
    write(testRoot, "demo/Duplicate.java",
        "package demo; class A$B { class C {} }");
    AnalysisContext context = baseBuilder("c30", root, sourceRoot)
        .sourceRoot("src/test/java", testRoot,
            AnalysisContext.Scope.TEST, true)
        .build();
    AdvisoryTypeLookup before = AdvisoryTypeLookup.of(context);
    assertTrue(before.resolve("demo.A$B$C")
        .filter(answer -> !answer.nestedTypeUnverified()).isPresent());

    // REWRITE the test duplicate to an EMPTY A\$B — the file stays on
    // disk, the content no longer declares C.
    Files.writeString(testRoot.resolve("demo/Duplicate.java"),
        "package demo; class A$B {}\n");
    AdvisoryTypeLookup after = AdvisoryTypeLookup.of(context);
    Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> answer =
        after.resolve("demo.A$B$C");
    assertTrue(answer.isPresent(),
        "the enclosing owner is still current — the answer keeps the "
            + "sites with the chain degraded to UNVERIFIED: " + answer);
    assertTrue(answer.get().nestedTypeUnverified(),
        "the cached hit confirms a chain no current source declares — "
            + "degraded to unverified, never a confirmed chain: "
            + answer.get());
  }

  /**
   * PLAN-211 §16 cell 26 (CodeRabbit B-69a): a coverage-degraded
   * index cannot REFUTE a chain, but it still owns the
   * enclosing-declaration sites it saw — the degraded branch retains
   * the enclosing sites with the chain unverified instead of
   * collapsing to resolved=false while the control top-level query
   * answers with both sites.
   */
  @Test
  void degradedIndexKeepsEnclosingSitesForNestedQueries() throws IOException {
    Path root = temp.resolve("c26");
    Path sourceRoot = root.resolve("src/main/java");
    write(sourceRoot, "demo/First.java",
        "package demo; public class First {} class Second {}");
    // Second is SECONDARY in both files: the walk's first-type key has
    // no demo.Second entry — only the javac index sees the enclosing
    // declarations (the CodeRabbit 69a shape).
    write(sourceRoot, "demo/Second.java",
        "package demo; public class Holder {} class Second {}");
    AnalysisContext context = baseBuilder("c26", root, sourceRoot).build();
    AdvisoryTypeLookup lookup = AdvisoryTypeLookup.of(context);

    // Control: the top-level duplicate answers with both sites.
    Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> control =
        lookup.resolve("demo.Second");
    assertTrue(control.isPresent());
    assertEquals(2, control.get().sites().size(),
        control.get().toString());

    // The nested query: the index is duplicate_binary_name-degraded
    // (never refutes the chain) — but the two enclosing declarations
    // still carry the answer's sites where the walk's first-type key
    // cannot.
    Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> nested =
        lookup.resolve("demo.Second$Missing");
    assertTrue(nested.isPresent(),
        "the degraded index retains the enclosing sites — the walk "
            + "keys First-type names only, so falling to the textual "
            + "verdict would lose them");
    assertEquals("demo.Second", nested.get().typeName());
    assertTrue(nested.get().nestedTypeUnverified(),
        "the poisoned duplicate group never refutes or confirms the "
            + "chain: " + nested.get());
  }

  /** A14: a top-level type whose name contains `$` resolves exactly. */
  @Test
  void dollarNamedTopLevelTypeResolvesExactly() throws IOException {
    Path root = temp.resolve("a14");
    Path sourceRoot = root.resolve("src/main/java");
    write(sourceRoot, "demo/A$B.java",
        "package demo; public class A$B {}");
    AnalysisContext context = baseBuilder("a14", root, sourceRoot).build();
    AdvisoryTypeLookup lookup = AdvisoryTypeLookup.of(context);

    Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> answer =
        lookup.resolve("demo.A$B");
    assertTrue(answer.isPresent());
    assertEquals("demo.A$B", answer.get().typeName());
    assertEquals(null, answer.get().nestedTypeName());
    // The enclosing-spelling miss must not fabricate a demo.A answer.
    assertEquals(Optional.empty(), lookup.resolve("demo.A"));
  }

  /**
   * A15: when a top-level FQCN and an enclosing type coexist, the exact
   * dotted match wins over the nested split.
   */
  @Test
  void exactDottedTopLevelWinsOverNestedSplit() throws IOException {
    Path root = temp.resolve("a15");
    Path sourceRoot = root.resolve("src/main/java");
    write(sourceRoot, "demo/Outer.java", "package demo; public class Outer {}");
    write(sourceRoot, "demo/Outer/Inner.java",
        "package demo.Outer; public class Inner {}");
    AnalysisContext context = baseBuilder("a15", root, sourceRoot).build();

    Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> answer =
        AdvisoryTypeLookup.of(context).resolve("demo.Outer.Inner");
    assertTrue(answer.isPresent());
    assertEquals("demo.Outer.Inner", answer.get().typeName());
    assertEquals(null, answer.get().nestedTypeName());
  }

  /** A16: two declared roots aliasing one directory yield ONE site. */
  @Test
  void aliasingDeclaredRootsYieldOneSite() throws IOException {
    Path root = temp.resolve("a16");
    Path sourceRoot = root.resolve("src/main/java");
    Path shared = root.resolve("shared");
    Path alias = root.resolve("alias-to-shared");
    write(sourceRoot, "demo/App.java", "package demo; public class App {}");
    write(shared, "demo/Sym.java", "package demo; public class Sym {}");
    Files.createSymbolicLink(alias, shared);
    AnalysisContext context = baseBuilder("a16", root, sourceRoot)
        .sourceRoot("alias-to-shared", alias, AnalysisContext.Scope.TEST, true)
        .sourceRoot("shared", shared, AnalysisContext.Scope.PRODUCTION, true)
        .build();

    Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> answer =
        AdvisoryTypeLookup.of(context).resolve("demo.Sym");
    assertTrue(answer.isPresent());
    assertEquals(1, answer.get().sites().size(), answer.get().toString());
    // The label reports the first discovery (the test-scoped alias root,
    // which sorts first by declared path); ADMISSION mirrors the default
    // scan's actual file membership — the plain walk of the included
    // production root reaches the file, so it IS a production fact.
    assertEquals("test/included", answer.get().sites().get(0).scopeLabel());
    assertTrue(answer.get().sites().get(0).admittedToDefaultFacts());
  }

  /**
   * A17: symlinked directories — one root, one site (real-path dedup),
   * and a file reachable ONLY through a nested symlink is NOT admitted
   * (the default plain walk does not follow it).
   */
  @Test
  void symlinkedSubdirectoryInsideRootYieldsOneSite() throws IOException {
    Path root = temp.resolve("a17");
    Path sourceRoot = root.resolve("src/main/java");
    Path outside = root.resolve("outside");
    write(sourceRoot, "demo/App.java", "package demo; public class App {}");
    write(sourceRoot, "demo/real/F.java", "package demo.real; public class F {}");
    write(outside, "demo/Linked.java", "package demo; public class Linked {}");
    // Inside the root: F.java is reachable plainly (demo/real) AND
    // through the symlink (demo/nested-sym) — ONE site, admitted.
    Files.createSymbolicLink(
        sourceRoot.resolve("demo/nested-sym"), sourceRoot.resolve("demo/real"));
    // Outside the root: Linked.java is reachable ONLY through the
    // symlink — visible to the advisory walk, NOT admitted.
    Files.createSymbolicLink(sourceRoot.resolve("demo/outside-sym"), outside);
    AnalysisContext context = baseBuilder("a17", root, sourceRoot).build();
    AdvisoryTypeLookup lookup = AdvisoryTypeLookup.of(context);

    Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> doubled =
        lookup.resolve("demo.real.F");
    assertTrue(doubled.isPresent());
    assertEquals(1, doubled.get().sites().size(), doubled.get().toString());
    assertTrue(doubled.get().sites().get(0).admittedToDefaultFacts());

    Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> linked =
        lookup.resolve("demo.Linked");
    assertTrue(linked.isPresent());
    assertEquals(1, linked.get().sites().size());
    assertFalse(linked.get().sites().get(0).admittedToDefaultFacts());
  }

  /** A19: a mixed binary-then-dotted query normalizes to the binary form. */
  @Test
  void mixedBinaryDottedQueryNormalizes() throws IOException {
    Path root = temp.resolve("a19");
    Path sourceRoot = root.resolve("src/main/java");
    write(sourceRoot, "demo/A.java", """
        package demo;
        public class A {
          public class B {
            public class C {}
          }
        }
        """);
    AnalysisContext context = baseBuilder("a19", root, sourceRoot).build();

    Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> answer =
        AdvisoryTypeLookup.of(context).resolve("demo.A$B.C");
    assertTrue(answer.isPresent());
    assertEquals("demo.A", answer.get().typeName());
    assertEquals("B$C", answer.get().nestedTypeName());
  }

  /**
   * A18: trailing separators and padding normalize — a blank nested
   * remainder is absent, and the requested name is recorded trimmed.
   */
  @Test
  void trailingSeparatorAndPaddingNormalize() throws IOException {
    Path root = temp.resolve("a18");
    Path sourceRoot = root.resolve("src/main/java");
    write(sourceRoot, "demo/Outer.java", "package demo; public class Outer {}");
    AnalysisContext context = baseBuilder("a18", root, sourceRoot).build();
    AdvisoryTypeLookup lookup = AdvisoryTypeLookup.of(context);

    Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> trailing =
        lookup.resolve("demo.Outer$");
    assertTrue(trailing.isPresent());
    assertEquals("demo.Outer", trailing.get().typeName());
    assertEquals(null, trailing.get().nestedTypeName());

    Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> padded =
        lookup.resolve("  demo.Outer  ");
    assertTrue(padded.isPresent());
    assertEquals("demo.Outer", padded.get().requestedName());
  }

  /**
   * A20: a declared root whose walk fails (a symlink-to-ancestor cycle
   * under FOLLOW_LINKS) is recorded, never thrown — one broken root
   * must not fail the whole lookup.
   */
  @Test
  void cycleRootIsRecordedNotThrown() throws IOException {
    Path root = temp.resolve("a20");
    Path sourceRoot = root.resolve("src/main/java");
    Path cycleRoot = root.resolve("cycle");
    write(sourceRoot, "demo/App.java", "package demo; public class App {}");
    write(cycleRoot, "demo/Loop.java", "package demo; public class Loop {}");
    Files.createSymbolicLink(cycleRoot.resolve("up"), cycleRoot);
    AnalysisContext context = baseBuilder("a20", root, sourceRoot)
        .sourceRoot("cycle", cycleRoot, AnalysisContext.Scope.TEST, true)
        .build();
    AdvisoryTypeLookup lookup = AdvisoryTypeLookup.of(context);

    assertTrue(lookup.resolve("demo.App").isPresent());
    assertTrue(lookup.missingDeclaredRoots().contains("cycle"),
        lookup.missingDeclaredRoots().toString());
  }

  /**
   * A21: a traversal-time failure in one INCLUDED root (an unreadable
   * subdirectory — AccessDeniedException surfaces as an
   * UncheckedIOException during stream consumption) must not throw out
   * of the lookup: the broken root is recorded, and a type in the
   * OTHER included root still resolves and stays admitted.
   */
  @Test
  void unreadableIncludedSubdirectoryDoesNotThrow() throws IOException {
    java.nio.file.attribute.PosixFileAttributeView posix =
        java.nio.file.Files.getFileAttributeView(
            temp, java.nio.file.attribute.PosixFileAttributeView.class);
    org.junit.jupiter.api.Assumptions.assumeTrue(posix != null,
        "POSIX file permissions required");
    Path root = temp.resolve("a21");
    Path sourceRoot = root.resolve("src/main/java");
    Path lockedRoot = root.resolve("locked");
    Path secret = lockedRoot.resolve("demo/secret");
    write(sourceRoot, "demo/Visible.java", "package demo; public class Visible {}");
    write(secret, "demo/Hidden.java", "package demo.secret; public class Hidden {}");
    java.nio.file.Files.setPosixFilePermissions(secret,
        java.nio.file.attribute.PosixFilePermissions.fromString("---------"));
    AnalysisContext context = baseBuilder("a21", root, sourceRoot)
        .sourceRoot("locked", lockedRoot, AnalysisContext.Scope.PRODUCTION, true)
        .build();
    try {
      // A process that ignores permission bits (for example, root in a
      // container) cannot exercise this cell — skip, not fail.
      org.junit.jupiter.api.Assumptions.assumeFalse(
          java.nio.file.Files.isReadable(secret),
          "permission bits are not enforced (for example, running as root)");
      AdvisoryTypeLookup lookup = AdvisoryTypeLookup.of(context);

      Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> visible =
          lookup.resolve("demo.Visible");
      assertTrue(visible.isPresent());
      assertTrue(visible.get().sites().get(0).admittedToDefaultFacts());
      assertTrue(lookup.missingDeclaredRoots().contains("locked"),
          lookup.missingDeclaredRoots().toString());
    } finally {
      java.nio.file.Files.setPosixFilePermissions(secret,
          java.nio.file.attribute.PosixFilePermissions.fromString("rwxr-xr-x"));
    }
  }

  /** A22: an unverified nested segment is reported, but labeled unverified. */
  @Test
  void unverifiedNestedSegmentIsLabeled() throws IOException {
    Path root = temp.resolve("a22");
    Path sourceRoot = root.resolve("src/main/java");
    write(sourceRoot, "demo/Outer.java", "package demo; public class Outer {}");
    write(sourceRoot, "demo/Holder.java", """
        package demo;
        public class Holder {
          public class Inner {}
        }
        """);
    write(sourceRoot, "demo/Deep.java", """
        package demo;
        public class Deep {
          public class Other {
            public class Inner {}
          }
        }
        """);
    AnalysisContext context = baseBuilder("a22", root, sourceRoot).build();
    AdvisoryTypeLookup lookup = AdvisoryTypeLookup.of(context);

    // A declared nested type is verified.
    AdvisoryTypeLookup.AdvisoryTypeAnswer verified =
        lookup.resolve("demo.Holder$Inner").orElseThrow();
    assertFalse(verified.nestedTypeUnverified());

    // A nested segment no source file declares is still reported (the
    // enclosing top-level declaration exists) but carries the
    // abstention flag — never a confirmed declaration fact.
    AdvisoryTypeLookup.AdvisoryTypeAnswer missing =
        lookup.resolve("demo.Outer.Missing").orElseThrow();
    assertEquals("demo.Outer", missing.typeName());
    assertEquals("Missing", missing.nestedTypeName());
    assertTrue(missing.nestedTypeUnverified());

    // Ownership matters, not just name presence: Inner exists in the
    // file but belongs to Other, so demo.Deep.Inner is UNVERIFIED
    // while demo.Deep.Other.Inner is verified.
    AdvisoryTypeLookup.AdvisoryTypeAnswer misplaced =
        lookup.resolve("demo.Deep.Inner").orElseThrow();
    assertTrue(misplaced.nestedTypeUnverified(),
        misplaced.toString());
    AdvisoryTypeLookup.AdvisoryTypeAnswer owned =
        lookup.resolve("demo.Deep.Other.Inner").orElseThrow();
    assertFalse(owned.nestedTypeUnverified(), owned.toString());

    // A trailing-separator or empty nested segment is undeclared —
    // unverified, never a confirmed chain.
    AdvisoryTypeLookup.AdvisoryTypeAnswer empty =
        lookup.resolve("demo.Outer$$").orElseThrow();
    assertTrue(empty.nestedTypeUnverified(), empty.toString());
  }

  /** A24: a dangling .java symlink is recorded, never silently dropped. */
  @Test
  void danglingJavaSymlinkIsRecorded() throws IOException {
    Path root = temp.resolve("a24");
    Path sourceRoot = root.resolve("src/main/java");
    write(sourceRoot, "demo/Real.java", "package demo; public class Real {}");
    Files.createSymbolicLink(
        sourceRoot.resolve("demo/Dangling.java"),
        sourceRoot.resolve("demo/Nowhere.java"));
    AnalysisContext context = baseBuilder("a24", root, sourceRoot).build();
    AdvisoryTypeLookup lookup = AdvisoryTypeLookup.of(context);

    assertTrue(lookup.resolve("demo.Real").isPresent());
    assertEquals(List.of("src/main/java/demo/Dangling.java"),
        lookup.unparsedDeclaredFiles(), lookup.unparsedDeclaredFiles().toString());
  }

  /** A23: unparsed files under an out-of-scope root keep the root's spelling. */
  @Test
  void unparsedFileUnderTestRootUsesRootSpelling() throws IOException {
    Path root = temp.resolve("a23");
    Path sourceRoot = root.resolve("src/main/java");
    Path testRoot = root.resolve("src/test/java");
    write(sourceRoot, "demo/App.java", "package demo; public class App {}");
    write(testRoot, "demo/Broken.java", "package demo;\n// no top-level type\n");
    AnalysisContext context = baseBuilder("a23", root, sourceRoot)
        .sourceRoot("src/test/java", testRoot, AnalysisContext.Scope.TEST, true)
        .build();
    AdvisoryTypeLookup lookup = AdvisoryTypeLookup.of(context);

    assertTrue(lookup.resolve("demo.App").isPresent());
    assertEquals(1, lookup.unparsedDeclaredFiles().size());
    assertEquals("src/test/java/demo/Broken.java",
        lookup.unparsedDeclaredFiles().get(0),
        lookup.unparsedDeclaredFiles().toString());
  }

  // ------------------------------------------------------------------
  // E-cells: the CVE-shaped join
  // ------------------------------------------------------------------

  /**
   * E1: the CVE scenario end to end — advisory names a test-only class;
   * the answer reports test scope and no production reachability; the
   * default scan output never mentions it and is untouched by the
   * advisory lookup.
   */
  @Test
  void cveShapedEndToEndReportsTestScopeAndNoReachability() throws IOException {
    Path root = temp.resolve("e1");
    Path sourceRoot = root.resolve("src/main/java");
    Path testRoot = root.resolve("src/test/java");
    write(sourceRoot, "demo/App.java", """
        package demo;
        public class App {
          public static void main(String[] args) {
            Helper helper = new Helper();
            helper.run();
          }
        }
        """);
    write(sourceRoot, "demo/Helper.java",
        "package demo; public class Helper { public void run() {} }");
    write(testRoot, "demo/VulnerableClient.java", """
        package demo;
        public class VulnerableClient {
          public void useVulnerableLibrary() {}
        }
        """);
    AnalysisContext context = baseBuilder("e1", root, sourceRoot)
        .sourceRoot("src/test/java", testRoot, AnalysisContext.Scope.TEST, true)
        .build();

    // (iv) control first: a scan with no prior advisory lookup.
    SemanticCallFacts before = new JavaAnalysisAdapter()
        .analyze(context, AnalysisGraph.empty());
    assertTrue(before.frameworkFacts().stream().anyMatch(fact ->
        fact.relationshipType().equals("framework_entrypoint")
            && fact.callee().startsWith("demo.App#main")),
        before.frameworkFacts().toString());

    AdvisoryTypeLookup lookup = AdvisoryTypeLookup.of(context);
    Optional<AdvisoryTypeLookup.AdvisoryTypeAnswer> answer =
        lookup.resolve("demo.VulnerableClient");

    // (i) found, test-scope, not admitted.
    assertTrue(answer.isPresent());
    assertEquals("test/included", answer.get().sites().get(0).scopeLabel());
    assertFalse(answer.get().sites().get(0).admittedToDefaultFacts());

    // (ii) no production reachability: no captured fact names the type.
    AdvisoryTypeLookup.AdvisoryReachability reachability =
        lookup.namedByFacts(answer.get(), before);
    assertFalse(reachability.namedByFacts());
    assertEquals(List.of(), reachability.basis());
    assertEquals(List.of("test/included"), reachability.scopeLabels());

    // (iii) no fact (identity, attribute value, or symbol) mentions it.
    for (SemanticCallFacts.Fact fact : allFacts(before)) {
      assertFalse(fact.caller().contains("VulnerableClient"), fact.toString());
      assertFalse(fact.callee().contains("VulnerableClient"), fact.toString());
      for (SemanticCallFacts.Evidence evidence : fact.evidence()) {
        assertFalse(evidence.symbols().stream()
            .anyMatch(symbol -> symbol.contains("VulnerableClient")),
            fact.toString());
        assertFalse(evidence.attributes().values().stream()
            .anyMatch(value -> value.contains("VulnerableClient")),
            fact.toString());
      }
    }

    // (iv) the default scan output is identical after the advisory lookup.
    SemanticCallFacts after = new JavaAnalysisAdapter()
        .analyze(context, AnalysisGraph.empty());
    assertEquals(before.providerFacts(), after.providerFacts());
    assertEquals(before.frameworkFacts(), after.frameworkFacts());
    assertEquals(before.diagnostics(), after.diagnostics());
  }

  /** E2: dialect-prefixed and $-nested fact identities are named. */
  @Test
  void dialectPrefixedAndNestedSpellingsAreNamed() throws IOException {
    AnalysisContext context = context("e2");
    AdvisoryTypeLookup lookup = AdvisoryTypeLookup.of(context);

    // $-nested callee owner.
    AdvisoryTypeLookup.AdvisoryReachability nested = lookup.namedByFacts(
        answer("demo.Outer$Inner"),
        facts(context, List.of(provider("p1", context, "demo.Caller#m",
            "demo.Outer$Inner#handle")), List.of()));
    assertTrue(nested.namedByFacts());
    assertEquals(List.of("p1"), nested.basis());

    // quarkus:injection: caller prefix with owner#member.
    AdvisoryTypeLookup.AdvisoryReachability injection = lookup.namedByFacts(
        answer("demo.Client"),
        facts(context, List.of(), List.of(framework("f1", context,
            "quarkus:injection:demo.Client#field", "demo.Bean#method",
            Map.of()))));
    assertTrue(injection.namedByFacts());
    assertEquals(List.of("f1"), injection.basis());

    // spring:dynamic-proxy: caller prefix with a bare no-# owner.
    AdvisoryTypeLookup.AdvisoryReachability proxy = lookup.namedByFacts(
        answer("demo.ProxyTarget"),
        facts(context, List.of(), List.of(framework("f2", context,
            "spring:dynamic-proxy:demo.ProxyTarget", "demo.Other#m",
            Map.of()))));
    assertTrue(proxy.namedByFacts());
    assertEquals(List.of("f2"), proxy.basis());

    // quarkus:generated-source: callee prefix with a bare no-# owner.
    AdvisoryTypeLookup.AdvisoryReachability generated = lookup.namedByFacts(
        answer("demo.GenType"),
        facts(context, List.of(), List.of(framework("f3", context,
            "demo.Owner#m", "quarkus:generated-source:demo.GenType",
            Map.of()))));
    assertTrue(generated.namedByFacts());
    assertEquals(List.of("f3"), generated.basis());
  }

  /** E3: comma-joined attributes, bare no-# callees, and evidence symbols. */
  @Test
  void commaListNoHashAndSymbolMentionsAreNamed() throws IOException {
    AnalysisContext context = context("e3");
    AdvisoryTypeLookup lookup = AdvisoryTypeLookup.of(context);

    // A provider inside a comma-joined providerCandidates attribute.
    AdvisoryTypeLookup.AdvisoryReachability inList = lookup.namedByFacts(
        answer("demo.Provider"),
        facts(context, List.of(), List.of(framework("f1", context,
            "demo.App#audit", "demo.ServiceLoader#load",
            Map.of("providerCandidates", "com.other.X,demo.Provider")))));
    assertTrue(inList.namedByFacts());
    assertEquals(List.of("f1"), inList.basis());

    // A bare no-# reflection callee.
    assertTrue(lookup.namedByFacts(
        answer("demo.Present"),
        facts(context, List.of(provider("p2", context, "demo.Probe#audit",
            "demo.Present")), List.of())).namedByFacts());

    // An evidence symbol.
    assertTrue(lookup.namedByFacts(
        answer("demo.Provider"),
        facts(context, List.of(), List.of(framework("f2", context,
            "demo.App#audit", "demo.Provider#record", Map.of(),
            List.of("demo.Provider#record"))))).namedByFacts());
  }

  /** E4: condition-class mentions, including the .class suffix shape. */
  @Test
  void conditionClassMentionsAreNamed() throws IOException {
    AnalysisContext context = context("e4");
    AdvisoryTypeLookup lookup = AdvisoryTypeLookup.of(context);
    Map<String, String> attributes =
        Map.of("conditions", "demo.Foo,demo.Bar.class");

    AdvisoryTypeLookup.AdvisoryReachability foo = lookup.namedByFacts(
        answer("demo.Foo"),
        facts(context, List.of(), List.of(framework("f1", context,
            "demo.Config#init", "demo.Bean#method", attributes))));
    assertTrue(foo.namedByFacts());
    assertEquals(List.of("f1"), foo.basis());

    AdvisoryTypeLookup.AdvisoryReachability bar = lookup.namedByFacts(
        answer("demo.Bar"),
        facts(context, List.of(), List.of(framework("f1", context,
            "demo.Config#init", "demo.Bean#method", attributes))));
    assertTrue(bar.namedByFacts());
    assertEquals(List.of("f1"), bar.basis());
  }

  /** E5: the pipe-joined attribute arm (malformedProviderEntries). */
  @Test
  void pipeJoinedAttributeMentionsAreNamed() throws IOException {
    AnalysisContext context = context("e5");
    AdvisoryTypeLookup lookup = AdvisoryTypeLookup.of(context);

    AdvisoryTypeLookup.AdvisoryReachability piped = lookup.namedByFacts(
        answer("demo.Provider"),
        facts(context, List.of(), List.of(framework("f1", context,
            "demo.App#audit", "demo.ServiceLoader#load",
            Map.of("malformedProviderEntries", "demo.Provider|other.X")))));
    assertTrue(piped.namedByFacts());
    assertEquals(List.of("f1"), piped.basis());
  }

  // ------------------------------------------------------------------
  // #110 D-cells: JVM-descriptor-form mentions (L<name>; tokens)
  // ------------------------------------------------------------------

  /** D1 (issue #110 acceptance): a bare class descriptor in
   * targetDescriptor is the fact's ONLY mention of the type. */
  @Test
  void descriptorFormTargetDescriptorIsNamed() throws IOException {
    AnalysisContext context = context("d1");
    AdvisoryTypeLookup lookup = AdvisoryTypeLookup.of(context);

    AdvisoryTypeLookup.AdvisoryReachability named = lookup.namedByFacts(
        answer("demo.Type"),
        facts(context, List.of(), List.of(framework("f1", context,
            "demo.App#run", "demo.Other#m",
            Map.of("targetDescriptor", "Ldemo/Type;")))));
    assertTrue(named.namedByFacts());
    assertEquals(List.of("f1"), named.basis());
  }

  /** D2/D3: method-descriptor parameter and return positions. */
  @Test
  void descriptorFormMethodDescriptorPositionsAreNamed() throws IOException {
    AnalysisContext context = context("d2");
    AdvisoryTypeLookup lookup = AdvisoryTypeLookup.of(context);

    AdvisoryTypeLookup.AdvisoryReachability parameter = lookup.namedByFacts(
        answer("demo.Type"),
        facts(context, List.of(), List.of(framework("f1", context,
            "demo.App#run", "demo.Other#m",
            Map.of("targetDescriptor", "(Ldemo/Type;)V")))));
    assertTrue(parameter.namedByFacts());
    assertEquals(List.of("f1"), parameter.basis());

    AdvisoryTypeLookup.AdvisoryReachability returned = lookup.namedByFacts(
        answer("demo.Type"),
        facts(context, List.of(), List.of(framework("f2", context,
            "demo.App#run", "demo.Other#m",
            Map.of("targetDescriptor", "()Ldemo/Type;")))));
    assertTrue(returned.namedByFacts());
    assertEquals(List.of("f2"), returned.basis());
  }

  /** D4/D13: array components, single and multi-dimensional. */
  @Test
  void descriptorFormArrayComponentsAreNamed() throws IOException {
    AnalysisContext context = context("d4");
    AdvisoryTypeLookup lookup = AdvisoryTypeLookup.of(context);

    AdvisoryTypeLookup.AdvisoryReachability single = lookup.namedByFacts(
        answer("demo.Type"),
        facts(context, List.of(), List.of(framework("f1", context,
            "demo.App#run", "demo.Other#m",
            Map.of("targetDescriptor", "[Ldemo/Type;")))));
    assertTrue(single.namedByFacts());

    AdvisoryTypeLookup.AdvisoryReachability multi = lookup.namedByFacts(
        answer("demo.Type"),
        facts(context, List.of(), List.of(framework("f2", context,
            "demo.App#run", "demo.Other#m",
            Map.of("targetDescriptor", "[[Ldemo/Type;")))));
    assertTrue(multi.namedByFacts());
  }

  /** D5/D14/D15: nested binary spellings in descriptor form, in class,
   * return, and array positions. */
  @Test
  void descriptorFormNestedSpellingsAreNamed() throws IOException {
    AnalysisContext context = context("d5");
    AdvisoryTypeLookup lookup = AdvisoryTypeLookup.of(context);

    assertTrue(lookup.namedByFacts(
        answer("demo.Outer$Inner"),
        facts(context, List.of(), List.of(framework("f1", context,
            "demo.App#run", "demo.Other#m",
            Map.of("targetDescriptor", "Ldemo/Outer$Inner;")))))
        .namedByFacts());
    assertTrue(lookup.namedByFacts(
        answer("demo.Outer$Inner"),
        facts(context, List.of(), List.of(framework("f2", context,
            "demo.App#run", "demo.Other#m",
            Map.of("targetDescriptor", "()Ldemo/Outer$Inner;")))))
        .namedByFacts());
    assertTrue(lookup.namedByFacts(
        answer("demo.Outer$Inner"),
        facts(context, List.of(), List.of(framework("f3", context,
            "demo.App#run", "demo.Other#m",
            Map.of("targetDescriptor", "[Ldemo/Outer$Inner;")))))
        .namedByFacts());
  }

  /** D6/D7/D16/D17: negatives — other types, prefix overlap, suffix
   * ($-nested) overlap, and a nested descriptor vs the OUTER answer. */
  @Test
  void descriptorFormOverlapsAndOtherTypesAreNotNamed() throws IOException {
    AnalysisContext context = context("d6");
    AdvisoryTypeLookup lookup = AdvisoryTypeLookup.of(context);

    assertFalse(lookup.namedByFacts(
        answer("demo.Type"),
        facts(context, List.of(), List.of(framework("f1", context,
            "demo.App#run", "demo.Other#m",
            Map.of("targetDescriptor", "Lother/Type;")))))
        .namedByFacts());
    assertFalse(lookup.namedByFacts(
        answer("demo.Type"),
        facts(context, List.of(), List.of(framework("f2", context,
            "demo.App#run", "demo.Other#m",
            Map.of("targetDescriptor", "Ldemo/Typex;")))))
        .namedByFacts());
    assertFalse(lookup.namedByFacts(
        answer("demo.Type"),
        facts(context, List.of(), List.of(framework("f3", context,
            "demo.App#run", "demo.Other#m",
            Map.of("targetDescriptor", "Ldemo/Type$Inner;")))))
        .namedByFacts());
    assertFalse(lookup.namedByFacts(
        answer("demo.Outer"),
        facts(context, List.of(), List.of(framework("f4", context,
            "demo.App#run", "demo.Other#m",
            Map.of("targetDescriptor", "Ldemo/Outer$Inner;")))))
        .namedByFacts());
  }

  /** D8: an empty descriptor component names nothing and throws nothing. */
  @Test
  void descriptorFormEmptyComponentIsNotNamed() throws IOException {
    AnalysisContext context = context("d8");
    AdvisoryTypeLookup lookup = AdvisoryTypeLookup.of(context);

    assertFalse(lookup.namedByFacts(
        answer("demo.Type"),
        facts(context, List.of(), List.of(framework("f1", context,
            "demo.App#run", "demo.Other#m",
            Map.of("targetDescriptor", "L;")))))
        .namedByFacts());
  }

  /** D9/D19: the arm is content-based — an unlisted key and a provider
   * fact's calleeSignature channel join the same as targetDescriptor. */
  @Test
  void descriptorFormIsKeyIndependent() throws IOException {
    AnalysisContext context = context("d9");
    AdvisoryTypeLookup lookup = AdvisoryTypeLookup.of(context);

    assertTrue(lookup.namedByFacts(
        answer("demo.Type"),
        facts(context, List.of(), List.of(framework("f1", context,
            "demo.App#run", "demo.Other#m",
            Map.of("someFutureKey", "(Ldemo/Type;)V")))))
        .namedByFacts());
    assertTrue(lookup.namedByFacts(
        answer("demo.Type"),
        facts(context, List.of(SemanticCallFacts.Fact.provider(
            "p1", context, "demo.Probe#run", "demo.Other#m",
            "invokes", SemanticCallFacts.Certainty.DEFINITE,
            List.of(new SemanticCallFacts.Evidence(
                "sootup_call", "src/main/java/demo/Probe.java",
                List.of(), 1,
                Map.of("calleeSignature", "(Ldemo/Type;)V"))),
            null)), List.of()))
        .namedByFacts());
  }

  /** D10/D18: descriptors inside comma-joined list values — as a bare
   * token element and as a whole method-descriptor element. */
  @Test
  void descriptorFormInsideCommaListsIsNamed() throws IOException {
    AnalysisContext context = context("d10");
    AdvisoryTypeLookup lookup = AdvisoryTypeLookup.of(context);

    assertTrue(lookup.namedByFacts(
        answer("demo.Type"),
        facts(context, List.of(), List.of(framework("f1", context,
            "demo.App#run", "demo.ServiceLoader#load",
            Map.of("providerCandidates", "Ldemo/Type;,other.X")))))
        .namedByFacts());
    assertTrue(lookup.namedByFacts(
        answer("demo.Type"),
        facts(context, List.of(), List.of(framework("f2", context,
            "demo.App#run", "demo.Other#m",
            Map.of("parameterTypes", "(Ldemo/Type;)V,java.lang.String")))))
        .namedByFacts());
  }

  /** D11: a multi-token method descriptor names each mentioned type;
   * a descriptor of other types alone names nothing. */
  @Test
  void descriptorFormMultipleTokens() throws IOException {
    AnalysisContext context = context("d11");
    AdvisoryTypeLookup lookup = AdvisoryTypeLookup.of(context);

    assertTrue(lookup.namedByFacts(
        answer("demo.Type"),
        facts(context, List.of(), List.of(framework("f1", context,
            "demo.App#run", "demo.Other#m",
            Map.of("targetDescriptor", "(Ljava/lang/String;Ldemo/Type;)V")))))
        .namedByFacts());
    assertFalse(lookup.namedByFacts(
        answer("demo.Type"),
        facts(context, List.of(), List.of(framework("f2", context,
            "demo.App#run", "demo.Other#m",
            Map.of("targetDescriptor", "(Ljava/lang/String;)V")))))
        .namedByFacts());
  }

  /** D12: a default-package binary renders as LToken; (no slashes). */
  @Test
  void descriptorFormUnnamedPackageIsNamed() throws IOException {
    AnalysisContext context = context("d12");
    AdvisoryTypeLookup lookup = AdvisoryTypeLookup.of(context);

    assertTrue(lookup.namedByFacts(
        answer("Token"),
        facts(context, List.of(), List.of(framework("f1", context,
            "demo.App#run", "demo.Other#m",
            Map.of("targetDescriptor", "()LToken;")))))
        .namedByFacts());
  }

  /** D20: the descriptor token arm is uniform over evidence symbols. */
  @Test
  void descriptorFormInEvidenceSymbolIsNamed() throws IOException {
    AnalysisContext context = context("d20");
    AdvisoryTypeLookup lookup = AdvisoryTypeLookup.of(context);

    assertTrue(lookup.namedByFacts(
        answer("demo.Type"),
        facts(context, List.of(), List.of(framework("f1", context,
            "demo.App#run", "demo.Other#m", Map.of(),
            List.of("(Ldemo/Type;)V")))))
        .namedByFacts());
  }

  // ------------------------------------------------------------------
  // #110 B-cells: owner-#-shaped attribute values (producer seam)
  // ------------------------------------------------------------------

  /** B1 (REVIEW_110 finding 1): an injection fact whose ONLY mention of
   * the producer type is the javacAbstentionMember owner. */
  @Test
  void ownerShapedAbstentionMemberIsNamed() throws IOException {
    AnalysisContext context = context("b1");
    AdvisoryTypeLookup lookup = AdvisoryTypeLookup.of(context);

    AdvisoryTypeLookup.AdvisoryReachability producer = lookup.namedByFacts(
        answer("demo.ProducerConfig"),
        facts(context, List.of(), List.of(framework("f1", context,
            "quarkus:injection:demo.Consumer#field", "demo.Thing",
            Map.of("javacAbstentionMember", "demo.ProducerConfig#build(1)")))));
    assertTrue(producer.namedByFacts());
    assertEquals(List.of("f1"), producer.basis());
  }

  /** B2: a candidateId-shaped value with a textual paren tail. */
  @Test
  void ownerShapedCandidateIdIsNamed() throws IOException {
    AnalysisContext context = context("b2");
    AdvisoryTypeLookup lookup = AdvisoryTypeLookup.of(context);

    assertTrue(lookup.namedByFacts(
        answer("demo.ProducerConfig"),
        facts(context, List.of(), List.of(framework("f1", context,
            "quarkus:injection:demo.Consumer#field", "demo.Thing",
            Map.of("candidateId", "demo.ProducerConfig#build(java.lang.String value)")))))
        .namedByFacts());
  }

  /** B3: an owner-#-shaped value of another type names nothing. */
  @Test
  void ownerShapedOtherOwnerIsNotNamed() throws IOException {
    AnalysisContext context = context("b3");
    AdvisoryTypeLookup lookup = AdvisoryTypeLookup.of(context);

    assertFalse(lookup.namedByFacts(
        answer("demo.ProducerConfig"),
        facts(context, List.of(), List.of(framework("f1", context,
            "quarkus:injection:demo.Consumer#field", "demo.Thing",
            Map.of("javacAbstentionMember", "other.Owner#build(1)")))))
        .namedByFacts());
  }

  /**
   * F1 (#110 wontfix pin, characterization): free-text mentions in a
   * fact's limitation and claim do NOT join. PLAN-110 decision 2: prose
   * has no mention structure; the structured channels carry every
   * current emitter's mentions. This cell pins the decision — it passes
   * today and must keep passing until the decision is revisited.
   */
  @Test
  void freeTextLimitationAndClaimMentionsAreNotJoined() throws IOException {
    AnalysisContext context = context("f1");
    AdvisoryTypeLookup lookup = AdvisoryTypeLookup.of(context);

    SemanticCallFacts.Fact prose = SemanticCallFacts.Fact.framework(
        "f1", context,
        new SemanticCallFacts.Fact.FrameworkInput(
            "demo.App#run", "demo.Other#m", "relationship",
            SemanticCallFacts.Certainty.POSSIBLE, "test-rule",
            List.of(new SemanticCallFacts.Evidence(
                "test_evidence", "src/main/java/demo/Probe.java",
                List.of(), 1, Map.of())),
            "The fallback path delegates to demo.Type when absent."));
    SemanticCallFacts.Fact withClaim = prose.withFrameworkDetails(
        "demo.Type is the fallback handler", null, null, null, null);

    assertFalse(lookup.namedByFacts(
        answer("demo.Type"), facts(context, List.of(), List.of(prose)))
        .namedByFacts());
    assertFalse(lookup.namedByFacts(
        answer("demo.Type"), facts(context, List.of(), List.of(withClaim)))
        .namedByFacts());
  }

  // ------------------------------------------------------------------
  // helpers
  // ------------------------------------------------------------------

  private AnalysisContext.Builder baseBuilder(
      String id, Path root, Path sourceRoot) {
    return AnalysisContext.builder()
        .id("advisory-lookup-" + id)
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("advisory-lookup-test")
        .javaRelease(17)
        .repositoryRoot(root)
        .applicationClasses(root.resolve("classes"))
        .selectedProfile("test")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot,
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting());
  }

  /** A minimal context for the join-only cells (no fixture files needed). */
  private AnalysisContext context(String id) throws IOException {
    Path root = temp.resolve(id);
    Path sourceRoot = root.resolve("src/main/java");
    write(sourceRoot, "demo/App.java", "package demo; public class App {}");
    return baseBuilder(id, root, sourceRoot).build();
  }

  /** A directly-constructed answer for join-only cells. */
  private AdvisoryTypeLookup.AdvisoryTypeAnswer answer(String requestedName) {
    String topLevel = requestedName.contains("$")
        ? requestedName.substring(0, requestedName.indexOf('$'))
        : requestedName;
    String nested = requestedName.equals(topLevel)
        ? null : requestedName.substring(topLevel.length() + 1);
    return new AdvisoryTypeLookup.AdvisoryTypeAnswer(
        requestedName, topLevel, nested, false,
        List.of(new AdvisoryTypeLookup.AdvisoryTypeAnswer.DeclarationSite(
            "src/test/java/" + topLevel.replace('.', '/') + ".java",
            "src/test/java", false, "test/included", false)));
  }

  private SemanticCallFacts facts(
      AnalysisContext context,
      List<SemanticCallFacts.Fact> providers,
      List<SemanticCallFacts.Fact> frameworks) {
    return new SemanticCallFacts(context, providers, frameworks, List.of());
  }

  private SemanticCallFacts.Fact provider(
      String id, AnalysisContext context, String caller, String callee) {
    return SemanticCallFacts.Fact.provider(
        id, context, caller, callee, "invokes",
        SemanticCallFacts.Certainty.DEFINITE,
        List.of(new SemanticCallFacts.Evidence(
            "sootup_call", "src/main/java/demo/Probe.java",
            List.of(), 1, Map.of())),
        null);
  }

  private SemanticCallFacts.Fact framework(
      String id,
      AnalysisContext context,
      String caller,
      String callee,
      Map<String, String> attributes) {
    return framework(id, context, caller, callee, attributes, List.of());
  }

  private SemanticCallFacts.Fact framework(
      String id,
      AnalysisContext context,
      String caller,
      String callee,
      Map<String, String> attributes,
      List<String> symbols) {
    return SemanticCallFacts.Fact.framework(
        id, context,
        new SemanticCallFacts.Fact.FrameworkInput(
            caller, callee, "relationship", SemanticCallFacts.Certainty.POSSIBLE,
            "test-rule",
            List.of(new SemanticCallFacts.Evidence(
                "test_evidence", "src/main/java/demo/Probe.java",
                symbols, 1, attributes)),
            null));
  }

  private static List<SemanticCallFacts.Fact> allFacts(SemanticCallFacts facts) {
    List<SemanticCallFacts.Fact> result =
        new java.util.ArrayList<>(facts.providerFacts());
    result.addAll(facts.frameworkFacts());
    return result;
  }

  private static void write(Path root, String relative, String content)
      throws IOException {
    Path file = root.resolve(relative);
    Files.createDirectories(file.getParent());
    Files.writeString(file, content);
  }
}
