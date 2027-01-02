package com.projectlightpath.analysis.java;

import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.write;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Issue #346 — the acceptance cells of the same-CU extends lookup
 * (PLAN-346 §3 + the §3-errata RED receipts): two registered
 * residuals of the #264 register closed in one JLS 6.4.1 matrix —
 * (1) a same-CU TOP-LEVEL superclass never resolved (the extends
 * resolution's same-package consult excludes the occurrence's own
 * file), and (2) the enclosing level's own simple name never
 * resolved at a nested extends clause. The fixes: a guarded same-CU
 * rung in {@code WildcardBindingUniverse.fullUniverseTypeFileInner}
 * (between the R10-9 single-static check and the single-type-import
 * consult) and an {@code isNested}-gated own-name check in
 * {@code lexicalScopeType} (after the inherited consult — P6a/P6b:
 * an inherited member of the spelling beats the own name).
 *
 * <p>The javac probe receipts (P1–P17, P19, and the fresh-eyes
 * A–F plus the round-5 transitive/literal-$ probes, pinned
 * 17.0.21.1+2, PLAN-346 §1/§3-errata) ground every ordering and
 * guard: same-CU types rank above
 * single-type imports (JLS 6.4.1); the single-form import
 * co-presences are error-typed (7.5.1/7.5.3 — ABSTAIN, never
 * resolve either side; the P13 self-import exemption excepted);
 * the same-package other-file co-presence is the 7.6 duplicate-class
 * error; static-on-demand never displaces a same-CU type (6.4.1
 * with 7.5.2/7.5.4 — NO guard); the cyclic self-shape abstains.
 *
 * <p>CHANNEL DISCIPLINE (the §3-errata RED receipts): the
 * ladder-level verdict for the own-name family is DOMINATED — a
 * member of the annotation spelling on an in-scope enclosing type
 * answers rung 2 (definite, either world), and a NESTED enclosing
 * level's own name was ALREADY resolved by the existing
 * parent-level member consult (a pre-existing coverage the
 * PLAN-319 §6 register overlooked). The own-name family therefore
 * asserts (a) the MARKER-REMOVAL channel at the ladder (the
 * unresolvable-superclass abstention vs the enumerable clear) and
 * (b) the RESOLUTION IDENTITY at the adapter level (direct
 * {@code fullUniverseTypeFile} assertions, the PLAN-319 cell-7/8
 * harness precedent — the resolution feeds T-6's rung-8 baseline).
 *
 * <p>Every cell is deterministic and fires under any user. Zero
 * edits to existing cells — the PLAN-346 §1 sweep receipts that no
 * pinned observable flips.
 */
final class WildcardSameCompilationUnitExtendsTest {

  @TempDir
  Path temp;

  /**
   * The seam-level adjudication for one site (the WIMR pattern):
   * the direct {@code adjudicate} call — the discriminating channel
   * for every SHADOWED-flip and abstention-flip cell.
   */
  private WildcardBindingResolution.Adjudication seam(String id,
      Path sourceRoot, String owner, String simpleName) {
    return WildcardBindingResolution.adjudicate(
        new WildcardBindingResolution.Site(scanner(id, sourceRoot),
            file(id, sourceRoot, owner), owner,
            file(id, sourceRoot, owner).source(), false, false, null),
        simpleName, registryCanonicals(simpleName));
  }

  private SourceMetadataScanner scanner(String id, Path sourceRoot) {
    return WildcardTestHarness.scanner(id, sourceRoot, temp);
  }

  private SourceMetadataScannerState.SourceFile file(String id,
      Path sourceRoot, String owner) {
    return scanner(id, sourceRoot).sourceFile(owner).orElseThrow();
  }

  /**
   * The ADAPTER-level resolution assertion (the §3-errata channel
   * for the own-name family): the direct
   * {@code fullUniverseTypeFile} call pins the RESOLVED IDENTITY
   * (never the abstention) — the resolution feeds T-6's rung-8
   * PROVEN baseline, where the identity is the observable.
   */
  private static String resolvedDeclaredName(SourceMetadataScanner scanner,
      SourceMetadataScannerState.SourceFile file, String level,
      String spelling) {
    WildcardBindingUniverse.TypeResolution resolution =
        WildcardBindingUniverse.fullUniverseTypeFile(
            scanner, file, level, spelling);
    Assertions.assertFalse(resolution.abstain(),
        "the resolution must be a HIT, never an abstention, for"
            + " level=" + level + " spelling=" + spelling);
    Assertions.assertNotNull(resolution.resolved(),
        "the resolution must be a HIT, never noneOf, for level="
            + level + " spelling=" + spelling);
    return resolution.resolved().declaredName();
  }

  /**
   * The mirror-premise helper: the PREMISE pins consult the mirror
   * ONLY when it can exist — a process-wide opt-out leaves the pin
   * unexecuted (no skip of the cell, no failure) while the cells'
   * own mirror-independent verdicts always run. The mirror is
   * per-context cached, so the helper builds at most one mirror per
   * context instance.
   */
  private static java.util.Optional<JavacSourceSymbolIndex> mirrorPremise(
      AnalysisContext context) {
    if (!JavacSourceSymbolIndex.enabled()) {
      return java.util.Optional.empty();
    }
    return JavacSourceSymbolIndex.of(context);
  }

  /** The registry canonical set for one simple name's method-value row. */
  private static Set<String> registryCanonicals(String simpleName) {
    return AnnotationSurfaceRegistry.canonicalSet(
        AnnotationSurfaceRegistry.row(
            AnnotationSurfaceRegistry.Kind.ROUTE_METHOD_VALUE, simpleName));
  }

  private Path root(String name) {
    return temp.resolve(name + "/src/main/java");
  }

  /** The member-bearing same-CU secondary top-level Base. */
  private static final String BASE_MEMBER_PATH =
      "class Base {\n"
          + "  public @interface Path { String value() default \"\"; }\n"
          + "}\n";

  /**
   * Cell 1 — P1: the same-CU secondary top-level superclass resolves
   * and its member shadows (javac binds demo/Base$Path); RED on main
   * (the miss abstains). Arms: the member-free control (the
   * over-marker closure), the deeper-hierarchy composition, the
   * single-char/prefix-overlap boundary, the static-on-demand
   * co-presence (P15 — no guard), and the type-on-demand
   * co-presence (P11 — never consulted).
   */
  @Test
  void sameCuTopLevelSuperclassShadowsAtTheSeam() throws IOException {
    Path root = root("samecu-shadow");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + BASE_MEMBER_PATH);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("samecu-shadow", root, "demo.Usage", "Path").verdict(),
        "P1: the same-CU secondary top-level Base resolves (JLS 6.4.1:"
            + " same-CU above single-type imports) and its member"
            + " shadows — javac binds demo/Base$Path");

    // (a) the member-FREE control: the resolution clears, the arm's
    // PROVEN stands — the over-marker closure (RED on main).
    Path clearRoot = root("samecu-clear");
    write(clearRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class"
            + " Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "class Base {\n}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("samecu-clear", clearRoot, "demo.Usage", "Path").verdict(),
        "a member-free same-CU superclass is enumerable and clear: the"
            + " arm's PROVEN stands (main abstained — the over-marker"
            + " closure)");

    // (b) the deeper-hierarchy composition: the same-CU Base with
    // its own extends clause keeps level-two-plus UNENUMERABLE — the
    // hit never fabricates a clear (a wrong-clear implementation
    // PROVENs and fails).
    Path deeperRoot = root("samecu-deeper");
    write(deeperRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class"
            + " Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "class Base extends Grand {\n}\n"
            + "class Grand {\n}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("samecu-deeper", deeperRoot, "demo.Usage", "Path").verdict(),
        "the deeper-hierarchy abstention composes over the same-CU"
            + " hit: Base's own extends clause keeps the set"
            + " unenumerable — never a fabricated clear");

    // (c) the boundary arms (by run): a single-char spelling and a
    // prefix-overlap sibling that must not perturb the count.
    Path boundaryRoot = root("samecu-boundary");
    write(boundaryRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends B {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "class B {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "class BaseX {\n}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("samecu-boundary", boundaryRoot, "demo.Usage", "Path").verdict(),
        "the single-char spelling resolves and the prefix-overlap"
            + " sibling BaseX does not perturb the count (the AGENTS"
            + " boundary law)");

    // (d) the P15 arm: the static-ON-DEMAND co-presence is LEGAL
    // (JLS 6.4.1 with 7.5.2/7.5.4) — the same-CU Base still wins.
    Path staticDemandRoot = root("samecu-static-demand");
    // CodeRabbit round 7: the decoy is MEMBER-FREE — a wrong
    // selection (the on-demand import) yields a different verdict
    // and fails the SHADOWED assertion.
    write(staticDemandRoot, "other/Holder.java",
        "package other;\n"
            + "public class Holder {\n"
            + "  public static class Base {\n"
            + "  }\n"
            + "}\n");
    write(staticDemandRoot, "demo/Usage.java",
        "package demo;\n"
            + "import static other.Holder.*;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + BASE_MEMBER_PATH);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("samecu-static-demand", staticDemandRoot, "demo.Usage", "Path")
            .verdict(),
        "P15: the static-on-demand import never displaces a same-CU"
            + " type — no guard, the hit stands (javac binds"
            + " demo/Base$Path)");

    // (e) the P11 arm: the TYPE-on-demand co-presence is never
    // consulted for the extends spelling either.
    Path typeDemandRoot = root("samecu-type-demand");
    // CodeRabbit round 7: member-free decoy likewise.
    write(typeDemandRoot, "other2/Base.java",
        "package other2;\n"
            + "public class Base {\n"
            + "}\n");
    write(typeDemandRoot, "demo/Usage.java",
        "package demo;\n"
            + "import other2.*;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + BASE_MEMBER_PATH);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("samecu-type-demand", typeDemandRoot, "demo.Usage", "Path")
            .verdict(),
        "P11: the type-on-demand import is the weakest rung (JLS"
            + " 6.4.1) — the same-CU Base wins; a guard consulting"
            + " onDemandImportPackages abstains and fails this arm");
  }

  /**
   * Cell 2 — P2: the single-type import co-presence is the 7.5.1
   * clash (error-typed CU) ⇒ ABSTAIN, never resolve either side; RED
   * on main (the import consult resolves other2.Base and PROVENs
   * over the error-typed CU — the false-DEFINITE window). Arms: the
   * P13 self-import exemption (GREEN GUARD — main resolves it
   * through the import consult) and the P8 single-static
   * co-presence (GREEN GUARD — R10-9 fires before the rung on main
   * and under the fix alike).
   */
  @Test
  void sameCuSuperclassWithSingleTypeImportOfTheNameAbstains()
      throws IOException {
    Path root = root("samecu-import-clash");
    write(root, "other2/Base.java",
        "package other2;\npublic class Base {\n}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import other2.Base;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "class Base {\n}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("samecu-import-clash", root, "demo.Usage", "Path").verdict(),
        "P2: a single-type import of the name clashes with the same-CU"
            + " top-level type (JLS 7.5.1 — 'already defined in this"
            + " compilation unit'): the CU is error-typed, the rung"
            + " abstains, never resolves either side");

    // The P13 self-import exemption: `import demo.Base;` names the
    // same-CU type itself — LEGAL, and the hit stands (a guard that
    // abstains on ANY import fails this arm).
    Path selfRoot = root("samecu-self-import");
    write(selfRoot, "demo/Usage.java",
        "package demo;\n"
            + "import demo.Base;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + BASE_MEMBER_PATH);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("samecu-self-import", selfRoot, "demo.Usage", "Path").verdict(),
        "P13: the self-import (`import demo.Base;`) names the same-CU"
            + " match itself — LEGAL, the exemption holds, the hit"
            + " shadows");

    // The P8 single-static co-presence: R10-9 fires before the rung
    // (a rung placed before R10-9 would HIT over the 7.5.3-clashed
    // CU and fail this arm).
    Path staticRoot = root("samecu-single-static");
    write(staticRoot, "other/Holder.java",
        "package other;\n"
            + "public class Holder {\n"
            + "  public static class Base {\n"
            + "    public @interface Path { String value() default \"\"; }\n"
            + "  }\n"
            + "}\n");
    // CodeRabbit round 1, finding 3: NO same-package namesake file —
    // the arm's UNPROVABLE hangs on R10-9 alone, discriminating a
    // rung-placed-before-R10-9 regression (a namesake file would fire
    // the 7.6 guard regardless of the ordering).
    write(staticRoot, "demo/Usage.java",
        "package demo;\n"
            + "import static other.Holder.Base;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "class Base {\n}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("samecu-single-static", staticRoot, "demo.Usage", "Path")
            .verdict(),
        "P8: the well-formed single-static import of the name fires"
            + " R10-9 BEFORE the rung — the TYPE-kind clash (JLS"
            + " 7.5.3) abstains fail-closed; the rung never sees it");
  }

  /**
   * Cell 3 — P3: the same-package other-file namesake co-presence is
   * the 7.6 duplicate-class error (error-typed CU) ⇒ ABSTAIN; RED on
   * main (the same-package consult resolves the other-file Base and
   * PROVENs over the error-typed CU).
   */
  @Test
  void sameCuSuperclassWithSamePackageNamesakeAbstains()
      throws IOException {
    Path root = root("samecu-package-clash");
    write(root, "demo/Base.java",
        "package demo;\npublic class Base {\n}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "class Base {\n}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("samecu-package-clash", root, "demo.Usage", "Path").verdict(),
        "P3: a same-CU top-level Base beside another file's demo.Base"
            + " is the duplicate-class error (JLS 7.6): the rung"
            + " abstains on the co-presence, never resolves either");
  }

  /**
   * Cell 4 — duplicate same-CU top-level declarations (illegal Java;
   * the harness scans textually past them, the cell-20
   * duplicate-member precedent) ⇒ the count abstains; the
   * same-package other-file Base in the fixture keeps the arm
   * discriminating (main resolves it and PROVENs).
   */
  @Test
  void duplicateSameCuTopLevelSuperclassAbstains() throws IOException {
    // CodeRabbit rounds 6+11 on #349: the fixture carries NO
    // same-package other-file Base — with one present the namesake
    // guard would abstain regardless and hide a first-match or
    // noneOf regression. The direct abstains() assertion (through
    // fullUniverseTypeFile) rejects BOTH a first-match walk and a
    // noneOf that happen to render the same seam verdict.
    Path root = root("samecu-duplicate");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "class Base {\n}\n"
            + "class Base {\n}\n");
    Assertions.assertTrue(
        abstains(root, "demo.Usage", "demo.Usage", "Base"),
        "duplicate same-CU top-level declarations make the match set"
            + " ambiguous: the count abstains BEFORE any resolution"
            + " (the R11-2 discipline), never a first-match walk and"
            + " never a noneOf (a first-match or noneOf lookup fails"
            + " this arm)");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("samecu-duplicate", root, "demo.Usage", "Path").verdict(),
        "the seam abstention rides the adapter-level count");
  }

  /**
   * Cell 5 — P7/P17: the cyclic self-shape abstains regardless of
   * imports. The plain arm (born green on main) pins the
   * fail-closed direction; the (a)/(b) arms are RED on main, which
   * resolves the import and walks the error-typed CU.
   */
  @Test
  void cyclicSelfExtendsAbstains() throws IOException {
    Path root = root("cyclic-plain");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage"
            + " extends Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("cyclic-plain", root, "demo.Usage", "Path").verdict(),
        "P7: the cyclic self-extends abstains — the generalized"
            + " cyclic guard fires before any consult (an ungated"
            + " implementation resolving Usage walks into its own"
            + " extends clause and abstains at the deeper hierarchy"
            + " UNLESS it also skips the deeper check, PROVENing over"
            + " the error-typed CU)");

    // (a) + `import other2.Usage;` — the 7.5.1 clash AND the cyclic
    // error: abstain (main resolves other2.Usage and PROVENs).
    Path importRoot = root("cyclic-import");
    write(importRoot, "other2/Usage.java",
        "package other2;\npublic class Usage {\n}\n");
    write(importRoot, "demo/Usage.java",
        "package demo;\n"
            + "import other2.Usage;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage"
            + " extends Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("cyclic-import", importRoot, "demo.Usage", "Path").verdict(),
        "the self+import shape is both 7.5.1-clashed and cyclic: the"
            + " guards abstain before the import consult — main"
            + " resolves other2.Usage and PROVENs (the closed"
            + " false-DEFINITE window)");

    // (b) + `import demo.Usage;` — the LEGAL self-import form (P17):
    // the exemption holds at the guard, the cyclic arm still
    // abstains (main resolves the self-import and PROVENs over the
    // error-typed CU).
    Path selfImportRoot = root("cyclic-self-import");
    write(selfImportRoot, "demo/Usage.java",
        "package demo;\n"
            + "import demo.Usage;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage"
            + " extends Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("cyclic-self-import", selfImportRoot, "demo.Usage", "Path")
            .verdict(),
        "P17: the legal self-import is exempt at the guard, but the"
            + " cyclic arm abstains — main resolves the self-import"
            + " and PROVENs over the error-typed CU");
  }

  /**
   * Cell 6 — a NESTED level's extends resolves the same-CU top-level
   * superclass (the rung fires for every level, not only the
   * top-level occurrence); RED on main (the noneOf miss abstains).
   * The declaration order (Usage FIRST) keeps the harness's
   * file-typeName lookup working.
   */
  @Test
  void nestedLevelResolvesSameCuTopLevelSuperclass() throws IOException {
    Path root = root("samecu-nested");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage {\n"
            + "  public class Inner extends Base {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n"
            + "class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("samecu-nested", root, "demo.Usage$Inner", "Path").verdict(),
        "the same-CU top-level Base is in scope at a NESTED level's"
            + " extends clause (JLS 6.4.1): its member shadows —"
            + " javac binds demo/Base$Path at demo/Usage$Inner");
  }

  /**
   * Cell 7 — the P4 marker-removal channel: `class Usage extends
   * Outer` nested in a member-free, clause-less top-level Outer + the
   * canonical import pair ⇒ the rung resolves Outer, the walk clears,
   * the arm's PROVEN stands (main abstains with the marker — the
   * residual's observable); RED on main. The P6b GUARD arm pins the
   * inherited-member-beats-own-name ordering at the LADDER level.
   */
  @Test
  void enclosingOwnNameMarkerRemovedAtTheSeam() throws IOException {
    Path root = root("ownname-marker");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "class Outer {\n"
            + "  public class Usage extends Outer {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("ownname-marker", root, "demo.Outer$Usage", "Path").verdict(),
        "P4: the top-level enclosing own name resolves through the"
            + " same-CU rung — Outer is enumerable and clause-less,"
            + " the walk clears, the arm's PROVEN stands (main"
            + " abstained with the marker: the residual's"
            + " observable)");

    // The P6b GUARD: the inherited member of the spelling beats the
    // own name (inner scope first) — born green on main.
    Path inheritedRoot = root("ownname-inherited-wins");
    write(inheritedRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "class Top {\n"
            + "  class Base {\n"
            + "    public class Outer {\n"
            + "      public @interface Path"
            + " { String value() default \"\"; }\n"
            + "    }\n"
            + "  }\n"
            + "  final class Outer extends Base {\n"
            + "    class Usage extends Outer {\n"
            + "      @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("ownname-inherited-wins", inheritedRoot,
            "demo.Top$Outer$Usage", "Path").verdict(),
        "P6b: the inherited member Top$Base$Outer beats the enclosing"
            + " level's own name (inner scope first — javac binds"
            + " demo/Top$Base$Outer): Usage's level-0 walk hits"
            + " Top$Base$Outer$Path and shadows; a rung placed"
            + " BEFORE the lexical rung resolves Top$Outer and"
            + " abstains at the deeper hierarchy");
  }

  /**
   * Cell 8 — the ADAPTER-level resolution-identity channel (the
   * §3-errata RED receipts: the ladder-level verdicts of the
   * own-name family are dominated by rung 2 and the parent-level
   * member consult; the RESOLUTION IDENTITY is the observable, and
   * it feeds T-6's rung-8 PROVEN baseline): (a) the LOCAL-enclosing
   * own name — resolvable ONLY by the new lexical check (the
   * parent-level member consult cannot match the $1 ordinal render)
   * — RED on main (noneOf); (b) the nested two-levels shape — born
   * green, pinning the pre-existing parent-member coverage the
   * PLAN-319 §6 register overlooked; (c) the P6b ordering — born
   * green, pinning inherited-before-own-name at the resolution
   * level (an own-name-first wrong order resolves Top$Outer and
   * fails).
   */
  @Test
  void enclosingOwnNameResolvesAtTheAdapterLevel() throws IOException {
    // (a) the LOCAL-enclosing shape (fix 2's only unshared coverage).
    Path localRoot = root("ownname-adapter-local");
    write(localRoot, "demo/Top.java",
        "package demo;\n"
            + "class Top {\n"
            + "  void m() {\n"
            + "    class L {\n"
            + "      class Usage extends L {\n"
            + "        public String h(String r) { return r; }\n"
            + "      }\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    SourceMetadataScanner localScanner =
        scanner("ownname-adapter-local", localRoot);
    Assertions.assertEquals("demo.Top$1L",
        resolvedDeclaredName(localScanner,
            file("ownname-adapter-local", localRoot, "demo.Top"),
            "demo.Top$1L$Usage", "L"),
        "a local class's own name is in scope at a nested extends"
            + " clause (JLS 6.3): the lexical own-name check resolves"
            + " it (main's noneOf — the parent-level member consult"
            + " cannot match the $1 ordinal render)");

    // (b) the nested two-levels shape: the parent-level member
    // consult already resolves it (born green — the pre-existing
    // coverage the register overlooked).
    Path nestedRoot = root("ownname-adapter-nested");
    write(nestedRoot, "demo/Top.java",
        "package demo;\n"
            + "class Top {\n"
            + "  class Outer {\n"
            + "    class Mid {\n"
            + "      class Usage extends Outer {\n"
            + "        public String h(String r) { return r; }\n"
            + "      }\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    SourceMetadataScanner nestedScanner =
        scanner("ownname-adapter-nested", nestedRoot);
    Assertions.assertEquals("demo.Top$Outer",
        resolvedDeclaredName(nestedScanner,
            file("ownname-adapter-nested", nestedRoot, "demo.Top"),
            "demo.Top$Outer$Mid$Usage", "Outer"),
        "a NESTED enclosing level's own name resolves one level later"
            + " through the parent-level member consult — the"
            + " pre-existing coverage (the own-name check shortens"
            + " the walk; the identity is identical)");

    // (c) the P6b ordering at the resolution level: the inherited
    // member wins over the own name.
    Path orderRoot = root("ownname-adapter-order");
    write(orderRoot, "demo/Top.java",
        "package demo;\n"
            + "class Top {\n"
            + "  class Base {\n"
            + "    public class Outer {\n"
            + "      public @interface Marker { }\n"
            + "    }\n"
            + "  }\n"
            + "  final class Outer extends Base {\n"
            + "    class Usage extends Outer {\n"
            + "      public String h(String r) { return r; }\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    SourceMetadataScanner orderScanner =
        scanner("ownname-adapter-order", orderRoot);
    Assertions.assertEquals("demo.Top$Base$Outer",
        resolvedDeclaredName(orderScanner,
            file("ownname-adapter-order", orderRoot, "demo.Top"),
            "demo.Top$Outer$Usage", "Outer"),
        "P6b at the resolution level: the inherited member"
            + " Top$Base$Outer wins over the enclosing level's own"
            + " name (an own-name-first check resolves Top$Outer and"
            + " fails)");
  }

  /**
   * Cell 9 — the guard-BOUNDARY cell (P12's semantics): a NESTED
   * own-name resolution beside a single-type import of the same name
   * is LEGAL Java (no 7.5.1 clash with a nested type — javac binds
   * the nested one), and the rung's import guard must NOT touch the
   * lexical channel: the walk clears and the arm's PROVEN stands
   * (born green on main; a guard applied at the resolution level
   * rather than inside the rung abstains and fails).
   *
   * <p>#363 item 13 (B4, issue-sanctioned edit): the resolved-identity
   * assertion pins the SELECTION — the extends must bind
   * demo.Top\$Outer (the nested own name), never other2.Outer (the
   * import); a wrong selection changes the observable even though the
   * member-free hierarchy would still clear to PROVEN (the verdict
   * alone pins nothing about WHICH Base-family name won).
   */
  @Test
  void nestedOwnNameBypassesTheImportGuard() throws IOException {
    Path root = root("ownname-guard-boundary");
    write(root, "other2/Outer.java",
        "package other2;\npublic class Outer {\n}\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import other2.Outer;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "class Top {\n"
            + "  class Outer {\n"
            + "    class Usage extends Outer {\n"
            + "      @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("ownname-guard-boundary", root, "demo.Top$Outer$Usage", "Path")
            .verdict(),
        "P12: the nested own-name resolution is LEGAL beside the"
            + " single-type import (no 7.5.1 clash with a nested"
            + " type — javac binds demo.Top$Outer): the rung's"
            + " import guard never touches the lexical channel, the"
            + " member-free hierarchy clears, the arm's PROVEN"
            + " stands");
    Assertions.assertEquals("demo.Top$Outer",
        resolvedDeclaredName(scanner("ownname-guard-boundary", root),
            file("ownname-guard-boundary", root, "demo.Top"),
            "demo.Top$Outer$Usage", "Outer"),
        "B4 (item 13): the extends binds the NESTED own name"
            + " demo.Top$Outer — never the imported other2.Outer —"
            + " a wrong selection changes the resolution identity");
  }

  /**
   * Cell 10 — P10: a TOP-LEVEL enclosing own name at a nested
   * extends flows through the same-CU rung (the occurrence level
   * demo.Top$Outer$Usage never equals the match demo.Top); RED on
   * main (the unresolvable-superclass marker). The 7.5.1 error arm:
   * + `import other2.Top;` ⇒ the rung's import guard abstains; RED
   * on main (which resolves the import and PROVENs).
   */
  @Test
  void topLevelEnclosingOwnNameViaTheSameCuRung() throws IOException {
    Path root = root("ownname-toplevel");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "class Top {\n"
            + "  class Outer {\n"
            + "    class Usage extends Top {\n"
            + "      @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("ownname-toplevel", root, "demo.Top$Outer$Usage", "Path")
            .verdict(),
        "P10: the top-level enclosing own name resolves through the"
            + " same-CU rung (level demo.Top$Outer$Usage ≠ match"
            + " demo.Top — the cyclic guard does not fire): the"
            + " member-free hierarchy clears, the arm's PROVEN"
            + " stands (main abstained with the marker)");

    Path clashRoot = root("ownname-toplevel-clash");
    write(clashRoot, "other2/Top.java",
        "package other2;\npublic class Top {\n}\n");
    write(clashRoot, "demo/Usage.java",
        "package demo;\n"
            + "import other2.Top;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "class Top {\n"
            + "  class Outer {\n"
            + "    class Usage extends Top {\n"
            + "      @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("ownname-toplevel-clash", clashRoot,
            "demo.Top$Outer$Usage", "Path").verdict(),
        "the 7.5.1 clash (import other2.Top; beside the same-CU"
            + " top-level Top) makes the CU error-typed: the rung's"
            + " import guard abstains — main resolves the import and"
            + " PROVENs");
  }

  /**
   * Cell 12 — the error-typed-CU guards of the fresh-eyes round
   * (probes A–F, pinned 17.0.21.1+2): the GENERALIZED CYCLIC guard
   * (an extends spelling equal to the occurrence level's own simple
   * name binds ITSELF at its own extends clause for every nesting
   * kind — javac "cyclic inheritance" EVEN when a legal same-CU
   * top-level namesake exists, probes D/E/F) and the 8.1/14.3
   * ADJACENT-CLASH guard (two adjacent chain levels sharing a name
   * make the CU error-typed, probes A/B/C — probe A's member-shape
   * self-hit was a PRE-EXISTING defect of the member consult, closed
   * here as the sibling sweep). The ADAPTER-level channel (the
   * ladder verdicts are rung-2/marker-dominated identically): every
   * shape must ABSTAIN — never a hit, never a noneOf. Main answers
   * HIT (A/E: the pre-existing member consult / the ungated rung
   * would resolve) or noneOf (B/C/D/F) on each arm — the abstain()
   * assertion fails on main either way.
   */
  @Test
  void selfNameAndDeclarationClashShapesAbstain() throws IOException {
    // Probe A: a member type named same as its own enclosing
    // top-level type — the PRE-EXISTING member-consult self-hit.
    Path aRoot = root("clash-member");
    write(aRoot, "demo/A.java",
        "package demo;\n"
            + "class A {\n"
            + "  class A extends A {\n"
            + "    public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n");
    Assertions.assertTrue(
        abstains(aRoot, "demo.A", "demo.A$A", "A"),
        "probe A: a member named same as its enclosing top-level type"
            + " makes the CU error-typed (javac: 'already defined') —"
            + " the resolution abstains; the pre-existing member"
            + " consult resolved the member AS ITS OWN SUPERCLASS"
            + " (the sibling defect, closed)");

    // Probe B: a LOCAL class named same as the top-level type — the
    // rung's shape (a same-CU top-level namesake exists).
    Path bRoot = root("clash-local-top");
    write(bRoot, "demo/Usage.java",
        "package demo;\n"
            + "class Usage {\n"
            + "  void m() {\n"
            + "    class Usage extends Usage {\n"
            + "      public String h(String r) { return r; }\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    Assertions.assertTrue(
        abstains(bRoot, "demo.Usage", "demo.Usage$1Usage", "Usage"),
        "probe B: a local class named same as the top-level type is"
            + " error-typed (javac: 'already defined') — the rung"
            + " abstains, never resolves the top-level namesake");

    // Probe C: a LOCAL class named same as its enclosing MEMBER type
    // — the own-name check's shape.
    Path cRoot = root("clash-local-member");
    write(cRoot, "demo/Top.java",
        "package demo;\n"
            + "class Top {\n"
            + "  class Usage {\n"
            + "    void m() {\n"
            + "      class Usage extends Usage {\n"
            + "        public String h(String r) { return r; }\n"
            + "      }\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    Assertions.assertTrue(
        abstains(cRoot, "demo.Top", "demo.Top$Usage$1Usage", "Usage"),
        "probe C: a local class named same as its enclosing member"
            + " type is error-typed — the clash guard abstains before"
            + " the consults (main answered HIT:demo.Top$Usage through"
            + " the pre-existing member consult, the probe-A defect"
            + " class)");

    // Probe D: a LOCAL class extends ITSELF (no namesake anywhere).
    Path dRoot = root("cyclic-local");
    write(dRoot, "demo/Top.java",
        "package demo;\n"
            + "class Top {\n"
            + "  void m() {\n"
            + "    class L extends L {\n"
            + "      public String h(String r) { return r; }\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    Assertions.assertTrue(
        abstains(dRoot, "demo.Top", "demo.Top$1L", "L"),
        "probe D: the occurrence level's own name at its own extends"
            + " clause binds ITSELF (javac: 'cyclic inheritance') —"
            + " the generalized guard abstains");

    // Probe E: a MEMBER X extending the same-CU TOP-LEVEL X — NO
    // adjacent clash (the immediate encloser Y differs); ONLY the
    // generalized cyclic guard fires (javac: 'cyclic inheritance
    // involving Y.X' — the member's own name wins over the top-level
    // namesake).
    Path eRoot = root("cyclic-member-namesake");
    write(eRoot, "demo/X.java",
        "package demo;\n"
            + "class X {\n}\n"
            + "class Y {\n"
            + "  class X extends X {\n"
            + "    public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n");
    Assertions.assertTrue(
        abstains(eRoot, "demo.X", "demo.Y$X", "X"),
        "probe E: a member extending the same-CU top-level namesake of"
            + " its own name is CYCLIC (javac binds the member itself,"
            + " 'cyclic inheritance involving Y.X') — never the"
            + " top-level namesake; the generalized guard abstains"
            + " (a string-identity cyclic guard does NOT fire here)");

    // Probe F: a LOCAL L extending the same-CU TOP-LEVEL L — the
    // local's own name wins over the legal-looking namesake.
    Path fRoot = root("cyclic-local-namesake");
    write(fRoot, "demo/Top.java",
        "package demo;\n"
            + "class Top {\n"
            + "  void m() {\n"
            + "    class L extends L {\n"
            + "      public String h(String r) { return r; }\n"
            + "    }\n"
            + "  }\n"
            + "}\n"
            + "class L {\n}\n");
    Assertions.assertTrue(
        abstains(fRoot, "demo.Top", "demo.Top$1L", "L"),
        "probe F: a local class extending the same-CU top-level"
            + " namesake of its own name is CYCLIC (javac binds the"
            + " local itself) — the generalized guard abstains");

    // Probe G (round 5): TRANSITIVE same-name nesting —
    // `class A { class B { class A {} } }` is error-typed (javac:
    // "already defined"; NOT merely the immediate-encloser rule).
    // The own-name check would resolve demo.A$B$A over the
    // error-typed CU; the clash guard (any chain duplicate) abstains.
    Path gRoot = root("clash-transitive");
    write(gRoot, "demo/A.java",
        "package demo;\n"
            + "class A {\n"
            + "  class B {\n"
            + "    class A {\n"
            + "      class C extends A {\n"
            + "        public String h(String r) { return r; }\n"
            + "      }\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    Assertions.assertTrue(
        abstains(gRoot, "demo.A", "demo.A$B$A$C", "A"),
        "probe G: a nested type whose name duplicates a TRANSITIVE"
            + " enclosing type's name makes the CU error-typed"
            + " (javac: 'already defined') — the chain-duplicate guard"
            + " abstains; an adjacent-only guard passes the clash and"
            + " fails this arm");

    // Probe H (round 5): the literal-$ BINARY-NAME COLLISION — a
    // top-level type literally named Top$Usage beside a NESTED
    // Top.Usage: javac rejects the pair ("duplicate class"). The
    // rung's match FQN equals the nested render ⇒ abstain; the LEGAL
    // control (no nested Top.Usage) still hits.
    Path hRoot = root("clash-literal-dollar");
    write(hRoot, "demo/Top.java",
        "package demo;\n"
            + "class Top {\n"
            + "  class Usage {\n"
            + "    public String h(String r) { return r; }\n"
            + "  }\n"
            + "  class Inner extends Top$Usage {\n"
            + "    public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n"
            + "class Top$Usage {\n}\n");
    Assertions.assertTrue(
        abstains(hRoot, "demo.Top", "demo.Top$Inner", "Top$Usage"),
        "probe H: a top-level Top$Usage beside a nested Top.Usage"
            + " collides in binary names (javac: 'duplicate class')"
            + " — the rung's collision guard abstains, never resolves"
            + " the error-typed pair");

    Path hControlRoot = root("clash-literal-dollar-control");
    write(hControlRoot, "demo/Top.java",
        "package demo;\n"
            + "class Top {\n"
            + "  class Inner extends Top$Usage {\n"
            + "    public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n"
            + "class Top$Usage {\n}\n");
    Assertions.assertEquals("demo.Top$Usage",
        resolvedDeclaredName(
            scanner("clash-literal-dollar-control", hControlRoot),
            file("clash-literal-dollar-control", hControlRoot, "demo.Top"),
            "demo.Top$Inner", "Top$Usage"),
        "the LEGAL control: with no nested Top.Usage the literal-$"
            + " name is an ordinary same-CU top-level type — the rung"
            + " hits (an over-broad collision guard abstains and"
            + " fails this arm)");

    // Probe I (round 6): the ANONYMOUS-enclosed transitive clash —
    // javac rejects a Top declared inside an anonymous body inside
    // the top-level Top ("already defined"); the containment chain
    // does not model anonymous enclosure, so the FILE-SCOPE
    // positional clash guard owns the shape.
    Path iRoot = root("clash-anonymous");
    write(iRoot, "demo/Top.java",
        "package demo;\n"
            + "class Top {\n"
            + "  void m() {\n"
            + "    new Object() {\n"
            + "      class Top {\n"
            + "        class C extends Top {\n"
            + "          public String h(String r) { return r; }\n"
            + "        }\n"
            + "      }\n"
            + "    };\n"
            + "  }\n"
            + "}\n");
    Assertions.assertTrue(
        abstains(iRoot, "demo.Top", "demo.Top$Top$C", "Top"),
        "probe I: a Top declared inside an ANONYMOUS body inside the"
            + " top-level Top is error-typed (javac: 'already"
            + " defined') — the file-scope positional clash guard"
            + " abstains; a chain-only guard passes the clash and"
            + " fails this arm");

    // Probe J (round 6): the LEGAL local-$1 collision — javac RENAMES
    // the local's binary form (Top$2L), so a top-level Top$1L beside
    // a local L compiles clean; the rung's collision guard skips
    // local/locally-enclosed declarations and HITS.
    Path jRoot = root("clash-legal-local");
    write(jRoot, "demo/Top.java",
        "package demo;\n"
            + "class Top {\n"
            + "  void m() {\n"
            + "    class L {\n"
            + "      public String h(String r) { return r; }\n"
            + "    }\n"
            + "  }\n"
            + "}\n"
            + "class Top$1L {\n}\n"
            + "class X extends Top$1L {\n"
            + "  public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertEquals("demo.Top$1L",
        resolvedDeclaredName(
            scanner("clash-legal-local", jRoot),
            file("clash-legal-local", jRoot, "demo.Top"),
            "demo.X", "Top$1L"),
        "probe J: a LOCAL declaration's $-ordinal render carries no"
            + " binary-name identity (javac renames the local's binary"
            + " form — the pair compiles clean): the collision guard"
            + " skips locals and the legal hit flows (an over-broad"
            + " guard abstains and fails this arm)");

    // Probe K (round 6): the ENUM-member clash kind — javac rejects
    // an enum member named same as its enum ("already defined"); the
    // positional clash guard is kind-blind.
    Path kRoot = root("clash-enum-member");
    write(kRoot, "demo/E.java",
        "package demo;\n"
            + "enum E {\n"
            + "  ;\n"
            + "  class E {\n"
            + "    public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n");
    Assertions.assertTrue(
        abstains(kRoot, "demo.E", "demo.E$E", "E"),
        "probe K: an enum member named same as its enum is"
            + " error-typed (javac: 'already defined') — the"
            + " positional clash guard is kind-blind and abstains");

    // Probe L (round 7): the LEGAL enum-constant control —
    // `enum E { E; }` compiles clean (an enum constant is not a
    // declared type; the scanner excludes enum constants), so an
    // unrelated spelling in the same file still resolves; a future
    // scanner change including enum constants would flip this arm.
    Path lRoot = root("legal-enum-constant");
    write(lRoot, "demo/E.java",
        "package demo;\n"
            + "enum E {\n"
            + "  E;\n"
            + "}\n"
            + "class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "class X extends Base {\n"
            + "  public String h(String r) { return r; }\n"
            + "}\n");
    Assertions.assertEquals("demo.Base",
        resolvedDeclaredName(
            scanner("legal-enum-constant", lRoot),
            file("legal-enum-constant", lRoot, "demo.E"),
            "demo.X", "Base"),
        "probe L: `enum E { E; }` is LEGAL (the enum constant is not"
            + " a declared type — the scanner excludes it): the"
            + " positional clash guard does not fire and the"
            + " same-CU rung hits (a scanner regression including"
            + " enum constants would abstain and fail this arm)");
  }

  /**
   * Cell 13 — the CodeRabbit round-1 cells on PR #349: the BLOCK-LOCAL
   * SHADOW family (a local class named the spelling, declared before
   * the occurrence in a method, constructor, or initializer block
   * whose span contains it, SHADOWS every outer candidate — the
   * CR-1a javap receipt binds demo.Top$1Base; the resolution
   * abstains, never hits the same-CU top-level namesake) and the
   * `$`-NAMED IMPORT clash (the identifier-aware view's CR-2b
   * receipt: `import other2b.A$B;` beside a same-CU `A$B` is the
   * 7.5.1 clash). Every arm is RED on HEAD (the wrong-superclass
   * HIT) except the two legal controls (born-green guards against
   * over-broad guards).
   */
  @Test
  void blockLocalShadowAndDollarImportGuards() throws IOException {
    // CR-1a: the method-local shadow — RED on HEAD (HIT:demo.Base).
    Path aRoot = root("shadow-method-local");
    write(aRoot, "demo/Top.java",
        "package demo;\n"
            + "class Top {\n"
            + "  void m() {\n"
            + "    class Base {\n"
            + "      public String h(String r) { return r; }\n"
            + "    }\n"
            + "    class L {\n"
            + "      class Usage extends Base {\n"
            + "        public String h(String r) { return r; }\n"
            + "      }\n"
            + "    }\n"
            + "  }\n"
            + "}\n"
            + "class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertTrue(
        abstains(aRoot, "demo.Top", "demo.Top$1L$Usage", "Base"),
        "CR-1a: a local Base declared before the occurrence in the"
            + " same method shadows the same-CU top-level Base (javac"
            + " binds demo.Top$1Base) — the resolution abstains,"
            + " never walks the wrong superclass");

    // CR-1b: the sibling-method control — a local Base in a
    // DIFFERENT method does not shadow (javac binds demo.Base); a
    // file-wide guard over-abstains and fails this arm.
    Path bRoot = root("shadow-other-method");
    write(bRoot, "demo/Top.java",
        "package demo;\n"
            + "class Top {\n"
            + "  void m() {\n"
            + "    class Base {\n"
            + "      public String h(String r) { return r; }\n"
            + "    }\n"
            + "  }\n"
            + "  void n() {\n"
            + "    class L {\n"
            + "      class Usage extends Base {\n"
            + "        public String h(String r) { return r; }\n"
            + "      }\n"
            + "    }\n"
            + "  }\n"
            + "}\n"
            + "class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals("demo.Base",
        resolvedDeclaredName(scanner("shadow-other-method", bRoot),
            file("shadow-other-method", bRoot, "demo.Top"),
            "demo.Top$1L$Usage", "Base"),
        "CR-1b: a local Base in a DIFFERENT method does not shadow —"
            + " the same-CU rung hits the top-level Base (a file-wide"
            + " shadow guard abstains and fails this arm)");

    // CR-1c: the CONSTRUCTOR scope — same shadow, same abstention.
    Path cRoot = root("shadow-ctor-local");
    write(cRoot, "demo/Top.java",
        "package demo;\n"
            + "class Top {\n"
            + "  Top() {\n"
            + "    class Base {\n"
            + "      public String h(String r) { return r; }\n"
            + "    }\n"
            + "    class L {\n"
            + "      class Usage extends Base {\n"
            + "        public String h(String r) { return r; }\n"
            + "      }\n"
            + "    }\n"
            + "  }\n"
            + "}\n"
            + "class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertTrue(
        abstains(cRoot, "demo.Top", "demo.Top$1L$Usage", "Base"),
        "CR-1c: a local Base in the CONSTRUCTOR shadows likewise —"
            + " methods() alone cannot see the scope (the"
            + " extractConstructors arm of the guard)");

    // CR-1d: the INITIALIZER-BLOCK scope — same shadow, same
    // abstention.
    Path dRoot = root("shadow-init-local");
    write(dRoot, "demo/Top.java",
        "package demo;\n"
            + "class Top {\n"
            + "  {\n"
            + "    class Base {\n"
            + "      public String h(String r) { return r; }\n"
            + "    }\n"
            + "    class L {\n"
            + "      class Usage extends Base {\n"
            + "        public String h(String r) { return r; }\n"
            + "      }\n"
            + "    }\n"
            + "  }\n"
            + "}\n"
            + "class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertTrue(
        abstains(dRoot, "demo.Top", "demo.Top$1L$Usage", "Base"),
        "CR-1d: a local Base in an INITIALIZER BLOCK shadows likewise"
            + " — the chain-based initializer-block approximation of"
            + " the guard (over-abstains cross-block shapes, the"
            + " registered residual, the safe direction)");

    // CR-2b: the $-named import clash — RED on HEAD (the legacy view
    // never saw the import; the rung HIT the member-bearing same-CU
    // A$B and SHADOWED). Fixture: Usage is the FIRST top-level type
    // (the harness keys on it); other2b deliberately ABSENT (the
    // import is unresolvable, pinning the fall-through).
    Path eRoot = root("dollar-import-clash");
    write(eRoot, "demo/Usage.java",
        "package demo;\n"
            + "import other2b.A$B;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends A$B {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "class A$B {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("dollar-import-clash", eRoot, "demo.Usage", "Path").verdict(),
        "CR-2b: a legal `import other2b.A$B;` beside a same-CU"
            + " top-level `A$B` is the 7.5.1 clash (javac: 'already"
            + " defined in this compilation unit') — the"
            + " identifier-aware guard abstains; the legacy view was"
            + " $-blind and the rung HIT the wrong superclass");

    // CR-2 control: the $-named SELF-import — legal, the P13
    // exemption holds under the identifier-aware view.
    Path fRoot = root("dollar-self-import");
    write(fRoot, "demo/Usage.java",
        "package demo;\n"
            + "import demo.A$B;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends A$B {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "class A$B {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("dollar-self-import", fRoot, "demo.Usage", "Path").verdict(),
        "CR-2 control: the $-named self-import (`import demo.A$B;`)"
            + " names the same-CU match itself — LEGAL, the P13"
            + " exemption holds under the identifier-aware view and"
            + " the hit shadows (an over-broad guard abstains and"
            + " fails this arm)");
  }

  /**
   * Cell 14 — the CodeRabbit round-2 cells on PR #349: the LOCAL-MEMBER
   * RENDER COLLISION (a top-level `Top$1L` beside a local `L` — the
   * local's member renders `demo.Top$1L$Path` string-equal to the
   * top-level's member render, but javac binds the EXTENDS to the
   * top-level type (the local is out of scope there) and the
   * occurrence to the canonical — the walk must not hit the local's
   * member; fixed by the RESOLVED-DECLARATION positional identity
   * threaded through ResolvedType) and the M-2 HEALTH GATE on the
   * rung's HIT (the uniqueness-dependent hit degrades on an unhealthy
   * walk — rung 3's #318 precedent; the import-based definite exits
   * are untouched).
   */
  @Test
  void localMemberRenderCollisionAndHealthGate() throws IOException {
    // CR-r2a: the local-member render collision — RED on HEAD
    // (inheritedMemberHit matched the local L's member by render:
    // SHADOWED).
    Path aRoot = root("local-member-collision");
    write(aRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends Top$1L {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "class Top {\n"
            + "  void m() {\n"
            + "    class L {\n"
            + "      public static class Path { }\n"
            + "    }\n"
            + "  }\n"
            + "}\n"
            + "class Top$1L {\n}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        seam("local-member-collision", aRoot, "demo.Usage", "Path").verdict(),
        "the local L's member renders demo.Top$1L$Path — string-equal"
            + " to the top-level Top$1L's member render — but the"
            + " EXTENDS binds the TOP-LEVEL type (the local is out of"
            + " scope at a top-level extends clause): the walk must"
            + " not hit the local's member; the resolved-declaration"
            + " positional identity rejects it and the arm's PROVEN"
            + " stands (a render-only match SHADOWs and fails this"
            + " arm)");

    // CR-r2b: the M-2 health gate — a same-CU hit on an UNHEALTHY
    // walk (a declared-but-missing source root hides the duplicate
    // namesake class) abstains; RED on HEAD (SHADOWED).
    Path bRoot = root("health-gate-unhealthy");
    write(bRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    AnalysisContext.Builder unhealthy = AnalysisContext.builder()
        .id("health-gate-unhealthy")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("wildcard-346-health")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(
            temp.resolve("health-gate-unhealthy/absent-classes"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", bRoot,
            AnalysisContext.Scope.PRODUCTION, true)
        // A DECLARED root that does not exist on disk: the walk
        // records a missing declared root — the unhealthy universe.
        .sourceRoot("src/declared/java",
            temp.resolve("health-gate-unhealthy/absent-root"),
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"));
    SourceMetadataScanner unhealthyScanner =
        new SourceMetadataScanner(unhealthy.build());
    SourceMetadataScannerState.SourceFile unhealthyFile =
        unhealthyScanner.sourceFile("demo.Usage").orElseThrow();
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        WildcardBindingResolution.adjudicate(
            new WildcardBindingResolution.Site(
                unhealthyScanner, unhealthyFile, "demo.Usage",
                unhealthyFile.source(), false, false, null),
            "Path", registryCanonicals("Path")).verdict(),
        "the rung's uniqueness-dependent HIT degrades on an unhealthy"
            + " walk (a missing declared root can hide the duplicate"
            + " namesake — the 7.6-error-typed CU): rung 3's #318"
            + " M-2 precedent; the import-based definite exits are"
            + " untouched");

    // The control: the same fixture on a HEALTHY walk still hits.
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("health-gate-healthy", bRoot, "demo.Usage", "Path").verdict(),
        "the control: a healthy walk keeps the same-CU hit — the gate"
            + " does not over-fire");
  }

  /**
   * Cell 15 — the CodeRabbit round-3 scope-precision cells: the
   * CLOSED-BLOCK control (a local whose immediately enclosing block
   * closed before the occurrence is OUT OF SCOPE — JLS 6.3 — and the
   * import resolution proceeds) and the NEARER-MEMBER precedence (a
   * member type on the inner enclosing level preempts the outer
   * method-local — JLS 6.4.1 inner-first — the per-transition
   * placement lets the member consult run first) plus the
   * local-beats-member interleaving pin (the method-local is INNER to
   * the outer level's members — the transition abstains before the
   * outer member consult).
   */
  @Test
  void blockLocalShadowScopePrecision() throws IOException {
    // CR-r3a: the closed-block control — the local Base's block
    // closed before L: out of scope at Usage; the import resolves.
    Path aRoot = root("shadow-closed-block");
    write(aRoot, "other/Base.java",
        "package other;\n"
            + "public class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(aRoot, "demo/Top.java",
        "package demo;\n"
            + "import other.Base;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Top {\n"
            + "  void m() {\n"
            + "    {\n"
            + "      class Base {\n"
            + "        public String h(String r) { return r; }\n"
            + "      }\n"
            + "    }\n"
            + "    class L {\n"
            + "      class Usage extends Base {\n"
            + "        @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "      }\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("shadow-closed-block", aRoot, "demo.Top$1L$Usage", "Path")
            .verdict(),
        "the closed-block control: a local Base whose immediately"
            + " enclosing block closed before the occurrence is OUT OF"
            + " SCOPE (JLS 6.3) — the import resolution proceeds (the"
            + " round-1 method-scoped form abstained this legal shape;"
            + " the block-span form does not)");

    // CR-r3b: the NEARER-MEMBER precedence — L's member Base beats
    // the outer method-local Base (JLS 6.4.1 inner-first).
    Path bRoot = root("shadow-nearer-member");
    write(bRoot, "demo/Usage.java",
        "package demo;\n"
            + "class Top {\n"
            + "  void m() {\n"
            + "    class Base {\n"
            + "      public String h(String r) { return r; }\n"
            + "    }\n"
            + "    class L {\n"
            + "      class Base {\n"
            + "        public static class Path { }\n"
            + "      }\n"
            + "      class Usage extends Base {\n"
            + "        public String h(String r) { return r; }\n"
            + "      }\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    Assertions.assertEquals("demo.Top$1L$Base",
        resolvedDeclaredName(scanner("shadow-nearer-member", bRoot),
            file("shadow-nearer-member", bRoot, "demo.Top"),
            "demo.Top$1L$Usage", "Base"),
        "the NEARER member preempts the outer local (JLS 6.4.1"
            + " inner-first): L's member Base resolves before the"
            + " block-local transition abstains — the per-transition"
            + " placement preserves the member consult's precedence");

    // CR-r3c: the local-beats-member interleaving pin — the
    // method-local Base is INNER to Top's member Base; the
    // transition abstains BEFORE the outer member consult.
    Path cRoot = root("shadow-local-beats-member");
    write(cRoot, "demo/Usage.java",
        "package demo;\n"
            + "class Top {\n"
            + "  class Base {\n"
            + "    public @interface Path"
            + " { String value() default \"\"; }\n"
            + "  }\n"
            + "  void m() {\n"
            + "    class Base {\n"
            + "      public String h(String r) { return r; }\n"
            + "    }\n"
            + "    class L {\n"
            + "      class Usage extends Base {\n"
            + "        public String h(String r) { return r; }\n"
            + "      }\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    Assertions.assertTrue(
        abstains(cRoot, "demo.Top", "demo.Top$1L$Usage", "Base"),
        "the interleaving pin: the method-local Base is INNER to"
            + " Top's member Base (JLS 6.4.1 — the local shadows the"
            + " outer member); the transition abstains BEFORE the"
            + " outer member consult — a member-first ordering would"
            + " resolve demo.Top$Base (the WRONG superclass) and"
            + " fail this arm");
  }

  /**
   * Cell 16 — the CodeRabbit round-4 cells: the FIRST-TRANSITION
   * shadow (a local declared between the occurrence level and its
   * first enclosing level is in scope at the occurrence and INNER to
   * the enclosing level's members — checked BEFORE the enclosing
   * consults; javac binds demo.Top\$1Base, the round-4a javap receipt)
   * and the HEADER-READ positional identity (the name-resolved
   * typeHeader picks the FIRST declaration rendering to the name — a
   * local's $-ordinal render can collide with a literal-$ top-level
   * name and yield the LOCAL's clause-less header, fabricating a
   * clear over a superclass that has its own extends clause — the
   * round-4b javap receipt binds the top-level for X).
   */
  @Test
  void firstTransitionShadowAndHeaderIdentity() throws IOException {
    // CR-r4a: the first-transition shadow — RED on HEAD (the rung
    // hit the top-level Base: HIT).
    Path aRoot = root("shadow-first-transition");
    write(aRoot, "demo/Top.java",
        "package demo;\n"
            + "class Top {\n"
            + "  void m() {\n"
            + "    class Base {\n"
            + "      public String h(String r) { return r; }\n"
            + "    }\n"
            + "    class L extends Base {\n"
            + "      public String h(String r) { return r; }\n"
            + "    }\n"
            + "  }\n"
            + "}\n"
            + "class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertTrue(
        abstains(aRoot, "demo.Top", "demo.Top$1L", "Base"),
        "CR-r4a: a local Base declared before the occurrence level L"
            + " is in scope at L's own extends clause (JLS 6.3) and"
            + " INNER to Top's members — the FIRST transition is"
            + " checked before the enclosing consults (javac binds"
            + " demo.Top$1Base; the loop-only form never checked the"
            + " chain[0]-to-chain[1] band and the rung hit the"
            + " top-level namesake)");

    // CR-r4b: the header-read identity — the deeper-hierarchy
    // abstention must read the TOP-LEVEL Top$1L's header (extends
    // Grand), never the render-colliding local's (clause-less).
    Path bRoot = root("header-identity");
    write(bRoot, "demo/X.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class X extends Top$1L {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "class Top {\n"
            + "  void m() {\n"
            + "    class L {\n"
            + "      public String h(String r) { return r; }\n"
            + "    }\n"
            + "  }\n"
            + "}\n"
            + "class Top$1L extends Grand {\n}\n"
            + "class Grand {\n}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("header-identity", bRoot, "demo.X", "Path").verdict(),
        "CR-r4b: the resolved top-level Top$1L has its own extends"
            + " clause (Grand) — the deeper-hierarchy abstention must"
            + " fire; the name-resolved header read picked the"
            + " render-colliding local L's clause-less header and"
            + " PROVEN'd (the false-DEFINITE direction) — the"
            + " positional headerAtDeclaration reads the top-level's"
            + " header (javac binds demo.Top$1L for X, the round-4b"
            + " javap receipt)");
  }

  /**
   * Cell 17 — the CodeRabbit round-4 TYPE-PARAMETER family: a type
   * parameter named the superclass spelling preempts every candidate
   * the extends resolution could bind (JLS 6.4.1; javac receipts
   * r4c-1/2/3: "unexpected type"), and a different method's parameter
   * is out of scope (the r4c-4 control). The rung 2b machinery
   * examines the ANNOTATION spelling, never the superclass spelling —
   * this guard closes that half at the resolution layer. Arms 1-3
   * declare a same-CU top-level Base competitor (#363 item 18 / B7,
   * issue-sanctioned edit): the guard's abstention is pinned AGAINST
   * the same-CU hit — a wrong selection resolves demo.Base and
   * changes the observable (javac still errors "unexpected type": the
   * in-scope type parameter preempts the same-CU type too).
   */
  @Test
  void typeParameterShadowsSuperclassSpelling() throws IOException {
    // (1) the occurrence level's OWN clause.
    Path aRoot = root("typeparam-own");
    write(aRoot, "demo/Top.java",
        "package demo;\n"
            + "class Top {\n"
            + "  class L<Base> extends Base {\n"
            + "    public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n"
            + "class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertTrue(
        abstains(aRoot, "demo.Top", "demo.Top$L", "Base"),
        "(1) the occurrence level's OWN type parameter names the"
            + " superclass spelling (javac: 'unexpected type' — the tp"
            + " preempts the same-CU Base too) — the resolution"
            + " abstains over the same-CU competitor, never a rung"
            + " hit");

    // (2) an enclosing METHOD's type parameter (a local class).
    Path bRoot = root("typeparam-method");
    write(bRoot, "demo/Top.java",
        "package demo;\n"
            + "class Top {\n"
            + "  <Base> void m() {\n"
            + "    class L extends Base {\n"
            + "      public String h(String r) { return r; }\n"
            + "    }\n"
            + "  }\n"
            + "}\n"
            + "class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertTrue(
        abstains(bRoot, "demo.Top", "demo.Top$1L", "Base"),
        "(2) the enclosing METHOD's type parameter is in scope at the"
            + " local class's extends clause (javac: 'unexpected"
            + " type' — the tp preempts the same-CU Base too) — the"
            + " resolution abstains over the same-CU competitor");

    // (3) an enclosing CLASS's type parameter.
    Path cRoot = root("typeparam-class");
    write(cRoot, "demo/Top.java",
        "package demo;\n"
            + "class Top {\n"
            + "  class L extends Base {\n"
            + "    public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n"
            + "class Top2<Base> {\n"
            + "  class M extends Base {\n"
            + "    public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n"
            + "class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertTrue(
        abstains(cRoot, "demo.Top", "demo.Top2$M", "Base"),
        "(3) the enclosing CLASS's type parameter is in scope at the"
            + " nested extends clause (javac: 'unexpected type' — the"
            + " tp preempts the same-CU Base too) — the resolution"
            + " abstains over the same-CU competitor");

    // (4) the control — a type parameter in a DIFFERENT method is
    // out of scope; the rung's top-level hit flows.
    Path dRoot = root("typeparam-other-method");
    write(dRoot, "demo/Top.java",
        "package demo;\n"
            + "class Top {\n"
            + "  <Base> void m() {\n"
            + "  }\n"
            + "  void n() {\n"
            + "    class L extends Base {\n"
            + "      public String h(String r) { return r; }\n"
            + "    }\n"
            + "  }\n"
            + "}\n"
            + "class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals("demo.Base",
        resolvedDeclaredName(scanner("typeparam-other-method", dRoot),
            file("typeparam-other-method", dRoot, "demo.Top"),
            "demo.Top$1L", "Base"),
        "(4) the control: a type parameter in a DIFFERENT method is"
            + " out of scope (javac binds the top-level Base) — the"
            + " rung's hit flows (an over-broad guard abstains and"
            + " fails this arm)");
  }

  /**
   * Cell 18 — the CodeRabbit round-5 cells: the KIND gate (an extends
   * clause names a CLASS from a class level and an INTERFACE from an
   * interface level — the r5-1 receipt: "no interface expected here";
   * the r5-2 receipt: interface-extends-interface is LEGAL), the
   * type-parameter LEXICAL BOUNDARIES (a nearer member preempts the
   * outer type parameter — the r5-3 receipt binds
   * demo.Top\$Near\$Base; the parameter still blocks when the member is
   * absent — the r5-4 receipt), and the DUPLICATE-encloser discipline
   * (the r5-5 receipt: "already defined" — the own-name hit never
   * resolves a duplicate).
   */
  @Test
  void kindGateAndTypeParameterBoundaries() throws IOException {
    // (1) a class extends a same-CU INTERFACE — error-typed.
    Path aRoot = root("kind-class-interface");
    write(aRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "interface Base {\n"
            + "  @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("kind-class-interface", aRoot, "demo.Usage", "Path").verdict(),
        "(1) a class extends a same-CU INTERFACE (javac: 'no interface"
            + " expected here') — the kind gate abstains, never the"
            + " walk's member hit");
    // (1b) the ADAPTER-level channel (#351 item 7): the seam's
    // verdict is dominated by the WALK-level kind gate (the same
    // pairing check at firstNameVerdict) — a rung-gate regression
    // (rungGuardsAbstain returning a hit) would be masked there. The
    // direct fullUniverseTypeFile call pins the RUNG's own abstention.
    Assertions.assertTrue(
        abstains(aRoot, "demo.Usage", "demo.Usage", "Base"),
        "(1b) the RUNG's own kind gate abstains at the adapter level"
            + " — the direct resolution channel a walk-level"
            + " regression cannot mask (a rung hit fails this arm)");

    // (2) the control: an interface extends a same-CU interface —
    // LEGAL; the hit flows.
    Path bRoot = root("kind-interface-interface");
    write(bRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public interface Usage"
            + " extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public default String h(String r) { return r; }\n"
            + "}\n"
            + "interface Base {\n"
            + "  @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("kind-interface-interface", bRoot, "demo.Usage", "Path")
            .verdict(),
        "(2) the control: an interface extends a same-CU interface"
            + " — LEGAL (the r5-2 receipt compiles clean) — the kind"
            + " gate's pairing accepts it and the hit flows (an"
            + " over-broad kind gate abstains and fails this arm)");

    // (3) the nearer member preempts the outer type parameter
    // (the bot's regression shape — RED on the round-4c tree).
    Path cRoot = root("typeparam-nearer-member");
    write(cRoot, "demo/Top.java",
        "package demo;\n"
            + "class Top<Base> {\n"
            + "  class Near {\n"
            + "    class Base {\n"
            + "      public @interface Path"
            + " { String value() default \"\"; }\n"
            + "    }\n"
            + "    class Usage extends Base {\n"
            + "      public String h(String r) { return r; }\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    Assertions.assertEquals("demo.Top$Near$Base",
        resolvedDeclaredName(scanner("typeparam-nearer-member", cRoot),
            file("typeparam-nearer-member", cRoot, "demo.Top"),
            "demo.Top$Near$Usage", "Base"),
        "(3) the NEARER member preempts the outer type parameter"
            + " (javac binds demo.Top$Near$Base, the r5-3 receipt) —"
            + " the round-4c guard abstained this legal shape; the"
            + " lexical-boundary placement lets the member consult"
            + " run first");

    // (4) the parameter still blocks when the member is absent.
    Path dRoot = root("typeparam-blocks-fallback");
    write(dRoot, "demo/Top.java",
        "package demo;\n"
            + "class Top<Base> {\n"
            + "  class Near {\n"
            + "    class Usage extends Base {\n"
            + "      public String h(String r) { return r; }\n"
            + "    }\n"
            + "  }\n"
            + "}\n"
            + "class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertTrue(
        abstains(dRoot, "demo.Top", "demo.Top$Near$Usage", "Base"),
        "(4) with the member absent, the enclosing type parameter"
            + " still blocks the fallback (javac: 'unexpected type',"
            + " the r5-4 receipt) — the boundary check abstains"
            + " after the level's consults find nothing");

    // (5) the duplicate-encloser discipline.
    Path eRoot = root("duplicate-encloser");
    write(eRoot, "demo/Top.java",
        "package demo;\n"
            + "class Top {\n"
            + "  class Outer {\n"
            + "    class Usage extends Outer {\n"
            + "      public String h(String r) { return r; }\n"
            + "    }\n"
            + "  }\n"
            + "  class Outer {\n"
            + "    public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n");
    Assertions.assertTrue(
        abstains(eRoot, "demo.Top", "demo.Top$Outer$Usage", "Outer"),
        "(5) duplicate members named Outer under Top make the CU"
            + " error-typed (javac: 'already defined', the r5-5"
            + " receipt) — the own-name hit never resolves a"
            + " duplicate (the declaredMemberAmbiguous discipline)");
  }

  /**
   * Cell 19 — the CodeRabbit round-6 cells: the CYCLIC PAIR (Usage
   * extends Base, Base extends Usage — javac: "cyclic inheritance",
   * the r6-1 receipt; the member hit must not SHADOW over the
   * error-typed pair) and the CROSS-CU BINARY-NAME COLLISION (a
   * top-level Top\$Base beside another file's nested Top.Base —
   * javac: "duplicate class", the r6-2 receipt; the rung's hit must
   * abstain — promoting the registered residual).
   */
  @Test
  void cyclicPairAndCrossCuBinaryCollision() throws IOException {
    // (1) the cyclic pair — RED on the pre-fix tree (SHADOWED via
    // Base's member).
    Path aRoot = root("cyclic-pair");
    write(aRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "class Base extends Usage {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("cyclic-pair", aRoot, "demo.Usage", "Path").verdict(),
        "(1) the cyclic pair (Usage extends Base, Base extends Usage"
            + " — javac: 'cyclic inheritance', the r6-1 receipt): the"
            + " cyclic-pair guard abstains BEFORE the member hit (the"
            + " P12 4-before-4b order presumes a legal hierarchy; a"
            + " cyclic CU has none)");

    // (2) the cross-CU binary collision — RED on the pre-fix tree.
    Path bRoot = root("cross-cu-collision");
    write(bRoot, "demo/Top.java",
        "package demo;\n"
            + "class Top {\n"
            + "  class Base {\n"
            + "    public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n");
    write(bRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends Top$Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "class Top$Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("cross-cu-collision", bRoot, "demo.Usage", "Path").verdict(),
        "(2) a top-level Top$Base beside another file's nested"
            + " Top.Base collides in binary names (javac: 'duplicate"
            + " class', the r6-2 receipt) — the rung's cross-CU"
            + " collision guard abstains, never the member hit over"
            + " the error-typed pair");
  }

  /**
   * Cell 20 — the CodeRabbit round-7 cells: the WALK-LEVEL KIND gate
   * (an INTERFACE member resolved for a CLASS occurrence's extends —
   * the member/own-name consults carried no kind check), the
   * SEALED-PERMITS gate (a sealed superclass whose permits clause
   * does not list the occurrence — javac: "class is not allowed to
   * extend sealed class ... as it is not listed in its permits
   * clause", the r7-2 receipt; the permitted shape compiles, r7-3),
   * and the R22-fallback word check (the broken-backspace regex — a
   * clause naming the spelling behind an argument-carrying
   * annotation now abstains).
   */
  @Test
  void walkKindGateSealedPermitsAndFallback() throws IOException {
    // (1) an INTERFACE member resolved for a class occurrence.
    Path aRoot = root("walk-kind-interface-member");
    write(aRoot, "demo/Top.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "class Top {\n"
            + "  class Base {\n"
            + "    public interface X {\n"
            + "      @interface Path { String value() default \"\"; }\n"
            + "    }\n"
            + "  }\n"
            + "  final class Outer extends Base {\n"
            + "    class Usage extends X {\n"
            + "      @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("walk-kind-interface-member", aRoot, "demo.Top$Outer$Usage",
            "Path").verdict(),
        "(1) an INTERFACE member (Base.X) resolved for a CLASS"
            + " occurrence's extends clause is error-typed — the"
            + " walk-level kind gate abstains (the inherited-member"
            + " hit SHADOWED on the pre-fix tree)");

    // (2) the sealed-unpermitted shape.
    Path bRoot = root("sealed-unpermitted");
    write(bRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public final class Usage"
            + " extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base permits Allowed {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "final class Allowed extends Base {\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("sealed-unpermitted", bRoot, "demo.Usage", "Path").verdict(),
        "(2) a sealed Base whose permits clause lists only Allowed —"
            + " javac: 'class is not allowed to extend sealed class:"
            + " Base (as it is not listed in its permits clause)', the"
            + " r7-2 receipt — the sealed-permits gate abstains before"
            + " the member hit");

    // (3) the permitted control — compiles, the hit flows.
    Path cRoot = root("sealed-permitted");
    write(cRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public final class Usage"
            + " extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base permits Usage {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("sealed-permitted", cRoot, "demo.Usage", "Path").verdict(),
        "(3) the permitted control: Usage IS in the permits clause"
            + " (the r7-3 receipt compiles clean) — the hit flows (an"
            + " over-broad sealed gate abstains and fails this arm)");

    // (4) the R22-fallback word check: the unparseable clause names
    // the spelling behind an argument-carrying annotation.
    Path dRoot = root("fallback-clause-names");
    write(dRoot, "demo/Mark.java",
        "package demo;\n"
            + "@java.lang.annotation.Target("
            + "java.lang.annotation.ElementType.TYPE_PARAMETER)"
            + " @interface Mark { boolean value() default true; }\n");
    write(dRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class"
            + " Usage<@Mark(value = 1 < 2) Base> extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("fallback-clause-names", dRoot, "demo.Usage", "Path").verdict(),
        "(4) the R22 unparsed clause (<@Mark(value = 1 < 2) Base>)"
            + " NAMES the spelling — the fallback word check abstains"
            + " (the broken-backspace regex never matched and the rung"
            + " HIT the same-CU Base on the pre-fix tree)");
  }

  /**
   * Cell 21 — the CodeRabbit round-8 cells: the EMPTY-CHAIN
   * fall-through (an unresolvable owner never throws from the guard
   * stack), the ENCLOSING-EDGE kind/sealed gates (an enclosing level
   * extending an incompatible-kind or unpermitted same-file
   * superclass abstains before the inherited member), the
   * PERMITS-ENTRY identity (a simple-name suffix never matches a
   * nested declaration; a member-permitted shape still resolves).
   */
  @Test
  void emptyChainEnclosingGatesAndPermitsIdentity() throws IOException {
    // (1) the empty-chain fall-through — an anonymous-body owner
    // reaches the ladder without a throw; the walk abstains.
    Path aRoot = root("empty-chain-owner");
    write(aRoot, "demo/Top.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Top {\n"
            + "  void m() {\n"
            + "    new Object() {\n"
            + "      @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "    };\n"
            + "  }\n"
            + "}\n");
    // The occurrence owner is the anonymous body (an undeclared
    // render); the ladder must not throw — an UNPROVABLE-or-lower
    // verdict is acceptable, a crash is not. The cell asserts the
    // route observable through the harness-independent seam.
    Assertions.assertDoesNotThrow(
        () -> seam("empty-chain-owner", aRoot, "demo.Top$1", "Path"),
        "(1) an unresolvable owner (an anonymous body render) never"
            + " throws from the ladder — the empty chain falls"
            + " through to the lower consults (the pre-change"
            + " behavior)");
    // (1b) the direct-call arm (CodeRabbit round 10, restored after
    // being lost in a later fold — the bot's round-18 verification
    // caught the loss): the seam path can return before the guard;
    // the adapter-level call always reaches the guard stack.
    Assertions.assertDoesNotThrow(() -> WildcardBindingUniverse
        .fullUniverseTypeFile(
            scanner("empty-chain-owner", aRoot),
            file("empty-chain-owner", aRoot, "demo.Top"),
            "demo.Top$1", "Path"),
        "(1b) the direct fullUniverseTypeFile call with the"
            + " unresolvable level never throws from the guard stack"
            + " — a removed empty-chain guard fails this arm");

    // (2) the enclosing-edge sealed gate: Outer (unpermitted)
    // extends a sealed Base declaring the member X.
    Path bRoot = root("enclosing-sealed-unpermitted");
    write(bRoot, "demo/Top.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "class Top {\n"
            + "  sealed class Base permits Allowed {\n"
            + "    public static class X {\n"
            + "      public @interface Path"
            + " { String value() default \"\"; }\n"
            + "    }\n"
            + "  }\n"
            + "  final class Allowed extends Base {\n"
            + "  }\n"
            + "  final class Outer extends Base {\n"
            + "    class Usage extends X {\n"
            + "      @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("enclosing-sealed-unpermitted", bRoot,
            "demo.Top$Outer$Usage", "Path").verdict(),
        "(2) the ENCLOSING edge (Outer extends an unpermitted sealed"
            + " Base) is error-typed — the enclosing-edge permits gate"
            + " abstains before the inherited member X");

    // (3) the enclosing-edge permitted control: Outer IS permitted —
    // the inherited member flows.
    Path cRoot = root("enclosing-sealed-permitted");
    write(cRoot, "demo/Top.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "class Top {\n"
            + "  sealed class Base permits Outer {\n"
            + "    public static class X {\n"
            + "      public @interface Path"
            + " { String value() default \"\"; }\n"
            + "    }\n"
            + "  }\n"
            + "  final class Outer extends Base {\n"
            + "    class Usage extends X {\n"
            + "      @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("enclosing-sealed-permitted", cRoot,
            "demo.Top$Outer$Usage", "Path").verdict(),
        "(3) the permitted control: Outer IS in the permits clause —"
            + " the inherited member flows (an over-broad gate"
            + " abstains and fails this arm)");

    // (4) the permits-entry identity: `permits Usage` admits the
    // top-level Usage only; a nested demo.Outer$Usage is a
    // DIFFERENT declaration.
    Path dRoot = root("permits-identity");
    write(dRoot, "demo/Top.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") class Outer {\n"
            + "  final class Usage extends Base {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n"
            + "sealed class Base permits Usage {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "final class Usage extends Base {\n"
            + "  @interface Marker { }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("permits-identity", dRoot, "demo.Outer$Usage", "Path")
            .verdict(),
        "(4) `permits Usage` names the TOP-LEVEL demo.Usage — the"
            + " nested demo.Outer$Usage is a different declaration"
            + " (javac rejects the edge); the identity compare"
            + " abstains where a simple-name suffix match SHADOWED");

    // (5) the QUALIFIED permits entry (CodeRabbit round 9: the
    // clause permits qualified type names, JLS 8.1.6) —
    // `permits demo.Usage` must not double-prefix.
    Path eRoot = root("permits-qualified");
    write(eRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public final class Usage"
            + " extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base permits demo.Usage {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("permits-qualified", eRoot, "demo.Usage", "Path").verdict(),
        "(5) the QUALIFIED entry `permits demo.Usage` names the"
            + " top-level demo.Usage directly (JLS 8.1.6 permits"
            + " qualified type names) — the qualified reading matches"
            + " and the hit flows (a double-prefixing compare"
            + " abstains the LEGAL edge and fails this arm)");

    // (6) the round-12 pin: a sealed superclass OMITTING permits
    // infers its subclasses from same-file CANONICAL declarations
    // only — the LOCAL L's nested extends abstains (the sealed
    // MODIFIER lives in the declaration prefix, invisible to
    // headerAtDeclaration; a header-only check accepts the local
    // and fails this arm).
    Path fRoot = root("inferred-permits-local");
    write(fRoot, "demo/Top.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "class Top {\n"
            + "  void m() {\n"
            + "    final class L extends Base {\n"
            + "      class Usage extends X {\n"
            + "        @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "      }\n"
            + "    }\n"
            + "  }\n"
            + "}\n"
            + "sealed class Base {\n"
            + "  public static class X {\n"
            + "    public @interface Path"
            + " { String value() default \"\"; }\n"
            + "  }\n"
            + "}\n"
            + "final class Allowed extends Base {\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("inferred-permits-local", fRoot, "demo.Top$1L$Usage", "Path")
            .verdict(),
        "(6) the local class L extending a permits-omitting sealed"
            + " Base is never inferred-permitted (javac: 'local classes"
            + " must not extend sealed classes') — the round-12"
            + " prefix-based sealed detection abstains; a"
            + " headerAtDeclaration-based check misses the modifier"
            + " and fails this arm");

    // (7) the round-13 inferred-permits modifier: a PLAIN class
    // extending a permits-omitting sealed Base — the modifier
    // requirement applies to inferred permits (the r13-a receipt:
    // 'sealed, non-sealed or final modifiers expected').
    Path gRoot = root("inferred-permits-plain");
    write(gRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "final class Allowed extends Base {\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("inferred-permits-plain", gRoot, "demo.Usage", "Path")
            .verdict(),
        "(7) the inferred permits admit only MODIFIED subclasses —"
            + " a plain class extending the permits-omitting sealed"
            + " Base abstains (javac: 'sealed, non-sealed or final"
            + " modifiers expected', the r13-a receipt)");

    // (8) the round-13 unrelated-entry: `permits Usage, Other`
    // where Other does not extend Base — the list rejects.
    Path hRoot = root("permits-unrelated-entry");
    write(hRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public final class Usage"
            + " extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base permits Usage, Other {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "final class Other {\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("permits-unrelated-entry", hRoot, "demo.Usage", "Path")
            .verdict(),
        "(8) a permits entry naming an unrelated class rejects the"
            + " whole list (javac: 'invalid permits clause', the"
            + " r13-b receipt) — every entry must resolve to a"
            + " direct subtype");

    // (9) the round-13 locally-enclosed member: a member of a
    // LOCAL class extending a permits-omitting sealed Base.
    Path iRoot = root("inferred-permits-locally-enclosed");
    write(iRoot, "demo/Top.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "class Top {\n"
            + "  void m() {\n"
            + "    final class L {\n"
            + "      final class Usage extends Base {\n"
            + "        @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "      }\n"
            + "    }\n"
            + "  }\n"
            + "}\n"
            + "sealed class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "final class Allowed extends Base {\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("inferred-permits-locally-enclosed", iRoot,
            "demo.Top$1L$Usage", "Path").verdict(),
        "(9) a member of a LOCAL class has no canonical name (JLS"
            + " 6.7) and is never inferred-permitted (javac: 'local"
            + " classes must not extend sealed classes', the r13-c"
            + " receipt) — the locallyEnclosed form catches what"
            + " isLocalType missed");

    // (10) the round-14 pin: a method-local namesake in an
    // OTHER-package PACKAGED file (Holder.m's local Base — excluded
    // by the package-equality filter BEFORE the local filter ever
    // sees it; NOT a compact-unit shape, which is cell 48's
    // territory under the release-25 context) never blocks a valid
    // same-CU superclass.
    Path jRoot = root("other-file-local-namesake");
    write(jRoot, "other/Holder.java",
        "package other;\n"
            + "public class Holder {\n"
            + "  void m() {\n"
            + "    class Base {\n"
            + "      public String h(String r) { return r; }\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    write(jRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("other-file-local-namesake", jRoot, "demo.Usage", "Path")
            .verdict(),
        "(10) the method-local Base in the OTHER package's file has"
            + " no top-level standing — the same-package namesake"
            + " scan excludes locals (the 7.6 guard abstained this"
            + " valid same-CU hit on the pre-fix tree and fails"
            + " this arm)");

    // (11) the round-15 cross-file explicit entry.
    Path kRoot = root("permits-cross-file");
    write(kRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public final class Usage"
            + " extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base permits Usage, Other {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(kRoot, "demo/Other.java",
        "package demo;\n"
            + "final class Other extends Base {\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("permits-cross-file", kRoot, "demo.Usage", "Path").verdict(),
        "(11) an explicit permits entry may live in ANOTHER same-package"
            + " file (the r15-1 receipt compiles clean) — the entry"
            + " resolves against the declared universe and the valid"
            + " Usage-to-Base edge supplies Base.Path (a same-file-only"
            + " resolution rejects Other and fails this arm)");

    // (12) the round-15 interface-implementor entry.
    Path lRoot = root("permits-interface-implementor");
    write(lRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public non-sealed interface"
            + " Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public default String h(String r) { return r; }\n"
            + "}\n"
            + "sealed interface Base permits Usage, Other {\n"
            + "  @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "final class Other implements Base {\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("permits-interface-implementor", lRoot, "demo.Usage", "Path")
            .verdict(),
        "(12) a sealed INTERFACE's permits list admits class IMPLEMENTORS"
            + " (the r15-2 receipt compiles clean) — the class entry"
            + " Other checks implements, so the valid Usage edge"
            + " supplies Base.Path (an extends-only check rejects the"
            + " list and fails this arm)");

    // (13) the round-15 per-entry modifier: one plain permitted class
    // rejects the whole list.
    Path mRoot = root("permits-plain-entry");
    write(mRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public final class Usage"
            + " extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base permits Usage, Other {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "class Other extends Base {\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("permits-plain-entry", mRoot, "demo.Usage", "Path").verdict(),
        "(13) a permitted CLASS lacking the sealed-hierarchy modifier"
            + " rejects the whole list (javac: 'sealed, non-sealed or"
            + " final modifiers expected', the r15-3 receipt) — the"
            + " per-entry modifier check (an occurrence-only check"
            + " accepts the list and fails this arm)");

    // (14) the round-15 inferred-permits POSITIVE control: arm (7)
    // with `final class Usage` — distinguishes the modifier check
    // from blanket rejection of permits-omitting sealed superclasses.
    Path nRoot = root("inferred-permits-final");
    write(nRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public final class Usage"
            + " extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "final class Allowed extends Base {\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("inferred-permits-final", nRoot, "demo.Usage", "Path")
            .verdict(),
        "(14) the inferred-permits positive control: an otherwise"
            + " eligible final subclass of a permits-omitting sealed"
            + " Base still resolves (a blanket rejection of"
            + " permits-omitting superclasses abstains and fails"
            + " this arm)");
  }


  /**
   * Cell 22 — the CodeRabbit round-16 compact-file pin: a member of
   * the IMPLICIT class in a Java-25 compact compilation unit has no
   * package-level standing (the r16-1 receipt) — the cross-file
   * package lookup excludes it, and a valid Base in the other file
   * resolves. The release-25 context is required (compact units are
   * a Java-25+ feature; the shared harness runs release 21).
   *
   * <p>#363 item 8 (C2): the fixture's former method body
   * ({@code public String h(String r)}) inside {@code main} was not a
   * legal block statement — the fixture becomes {@code void main() {}}
   * plus a depth-0 implicit-class member {@code class Base {}} (the
   * member control: isLocalType no longer excludes it, so the
   * exclusion set narrows to the cross-file guards). The pinned
   * verdict is unchanged. LOAD-BEARING EXCLUSION (mutation-probed,
   * #363): the WBU same-package scans' PACKAGE-EQUALITY filter — the
   * compact sibling is unnamed-package and a packaged observer never
   * sees it; the ISR compact gates (ISR:130/245) in the resolution
   * path are NOT load-bearing here (probed: the cell passes with both
   * disabled). The B5 WBU compact exclusion proper is pinned by cell
   * 48 (the unnamed-package pair).
   */
  @Test
  void compactFileMemberNeverBlocksCrossFileLookup() throws Exception {
    Path root = root("compact-file-member");
    write(root, "Holder.java",
        "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "void main() {}\n"
            + "class Base { }\n");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id("compact-file-member")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("wildcard-346-compact")
        .javaRelease(25)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve("compact-file-member/absent"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", root,
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"));
    SourceMetadataScanner scanner =
        new SourceMetadataScanner(builder.build());
    SourceMetadataScannerState.SourceFile file =
        scanner.sourceFile("demo.Usage").orElseThrow();
    Assertions.assertEquals("demo.Base",
        resolvedDeclaredName(scanner, file, "demo.Usage", "Base"),
        "a compact-file member of the implicit class has no"
            + " package-level standing — the cross-file package"
            + " lookup excludes it and the valid demo.Base resolves"
            + " (a scan without the exclusion counts it and"
            + " abstains)");
  }

  /**
   * The universe rung's sentinel gate: a
   * MULTI-SEGMENT single-type sentinel ({@code import other.int.Base;}
   * — int is a keyword) has an unrecoverable name and abstains the
   * rung fail-closed; the one-segment shape stays cell 11's
   * registered residual (no dot — the gate excludes it).
   */
  @Test
  void multiSegmentSentinelAbstainsTheUniverseImportRung() throws java.io.IOException {
    Path root = root("sentinel-universe-rung");
    write(root, "Usage.java",
        "import other.int.Base;\n"
            + "import com.example.Base;\n"
            + "public class Usage extends Base { }\n");
    write(root, "com/example/Base.java",
        "package com.example;\npublic class Base { }\n");
    Assertions.assertTrue(abstains(root, "Usage", "Usage", "Base"),
        "the sentinel import abstains the rung — never the"
            + " surviving import's hit");
  }

  /**
   * The ADAPTER-level abstention assertion (cell 12's channel): the
   * resolution must be the ABSTENTION — never a hit, never a noneOf.
   */
  private boolean abstains(Path sourceRoot, String fileOwner,
      String level, String spelling) {
    SourceMetadataScanner scanner = WildcardTestHarness.scanner(
        "abstains-" + sourceRoot.getFileName(), sourceRoot, temp);
    return WildcardBindingUniverse.fullUniverseTypeFile(
        scanner, scanner.sourceFile(fileOwner).orElseThrow(),
        level, spelling).abstain();
  }

  /**
   * Cell 11 — the default-package render (round-3 review, finding
   * 2): the bare matchFqn hit (RED on main — the noneOf miss), and
   * the javac-illegal one-segment `import Base;` arm — the rung
   * cannot see the line (the endsWith filter), the resolution
   * identity stands over the error-typed CU, RECEIPTED as the §2.5
   * one-segment blindness residual.
   */
  @Test
  void blankPackageSameCuSuperclassResolves() throws IOException {
    Path root = root("blank-package");
    write(root, "Usage.java",
        "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + BASE_MEMBER_PATH);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("blank-package", root, "Usage", "Path").verdict(),
        "the blank-package render (matchFqn \"Base\", bare): the rung"
            + " hits and the member shadows — the exemption cannot"
            + " fire (every importedTypes entry is dotted)");

    Path oneSegmentRoot = root("blank-package-one-segment");
    write(oneSegmentRoot, "Usage.java",
        "import Base;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + BASE_MEMBER_PATH);
    // The ADAPTER-level channel (the ladder-level verdict is
    // dominated by the entry-gate poison machinery over the
    // javac-illegal line — non-discriminating for the rung; the
    // resolution identity is the receipt): the one-segment line is
    // invisible to the guard, the same-CU hit stands.
    Assertions.assertEquals("Base",
        resolvedDeclaredName(
            scanner("blank-package-one-segment", oneSegmentRoot),
            file("blank-package-one-segment", oneSegmentRoot, "Usage"),
            "Usage", "Base"),
        "P19: the one-segment `import Base;` is javac-illegal"
            + " (\"'.' expected\") and invisible to the guard (the"
            + " endsWith(\".\" + simpleType) filter): the same-CU hit"
            + " stands — the registered one-segment blindness"
            + " residual, the safe direction");
  }

  /**
   * Cell 23 — the #351 item-4 family: the permits-entry supertype
   * read's EXTENDS slice ends at the top-level `implements` keyword
   * (the R351-A4b receipt: `final class Usage extends Base implements
   * Flag{}` is a LEGAL entry — javac compiles it). Pre-fix the slice
   * swallows "Base implements Flag" as one comma-free token (typeNames
   * splits on commas only), the entry's supertype check misses `Base`,
   * and the r13-b direct-subtype rejection abstains a valid hierarchy
   * (the over-decline). The cap is EXTENDS-ARM-ONLY (the round-1
   * finding-9 guard: an unconditional cap makes the implements read
   * self-cap and breaks every class-implements check).
   */
  @Test
  void permitsEntryExtendsSliceEndsAtImplements() throws IOException {
    // (1) the flip: a permitted entry carrying an implements clause —
    // pre-fix UNPROVABLE (the over-decline), post-fix SHADOWED.
    Path root = root("permits-implements-slice");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public final class Usage extends Base implements Flag {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base permits Usage {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "interface Flag {}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("permits-implements-slice", root, "demo.Usage", "Path")
            .verdict(),
        "(1) the entry `Usage extends Base implements Flag` names Base"
            + " in its extends clause — the slice ends at implements"
            + " and the entry resolves (pre-fix: the slice swallows"
            + " \"Base implements Flag\" as one token and the r13-b"
            + " rejection abstains the valid hierarchy)");

    // (2) the plain control: the cap never touches the implements-free
    // entry.
    Path plainRoot = root("permits-implements-plain");
    write(plainRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public final class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base permits Usage {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("permits-implements-plain", plainRoot, "demo.Usage", "Path")
            .verdict(),
        "(2) the plain control: the implements-free entry keeps its"
            + " SHADOWED verdict (an over-broad cap fails this arm)");

    // (3) the malformed-order fail-closed control: `implements` BEFORE
    // `extends` is javac-illegal text — the occurrence walk's own
    // clauseEnd malformed-order guard dominates (UNPROVABLE either
    // way); the arm pins that the capped slice adds a SECOND
    // fail-closed rejection and never admits the malformed entry.
    Path malformedRoot = root("permits-implements-malformed");
    write(malformedRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public final class Usage implements Flag extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base permits Usage {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "interface Flag {}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("permits-implements-malformed", malformedRoot, "demo.Usage",
            "Path").verdict(),
        "(3) the malformed-order control: UNPROVABLE either way — the"
            + " existing clauseEnd malformed-order guard dominates"
            + " (implements-before-extends abstains the occurrence"
            + " walk); the arm pins that the new cap never opens the"
            + " malformed shape through the permits read either (the"
            + " capped slice yields no name past the boundary)");
  }

  /**
   * Cell 24 — the #351 item-2 family: every permitted INTERFACE entry
   * must carry `sealed` or `non-sealed` (JLS 9.1.1.2; the R351-2
   * receipt: a plain subinterface draws "sealed or non-sealed modifiers
   * expected"). Pre-fix the modifier check in `permitsEntryExtends` is
   * CLASS-only — a plain subinterface entry passes and the walk mints
   * SHADOWED over an error-typed CU (the over-acceptance the issue
   * cites). `final` is illegal on interfaces; the interface arm accepts
   * only sealed|non-sealed.
   */
  @Test
  void permitsSubinterfaceEntriesCarryTheModifier() throws IOException {
    // (1) the flip: a PLAIN subinterface entry — pre-fix SHADOWED
    // (over-accepted), post-fix UNPROVABLE.
    Path root = root("permits-plain-subinterface");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public non-sealed interface Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed interface Base permits Usage, Other {\n"
            + "  @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "interface Other extends Base {}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("permits-plain-subinterface", root, "demo.Usage", "Path")
            .verdict(),
        "(1) a PLAIN subinterface entry is error-typed (the R351-2"
            + " receipt: \"sealed or non-sealed modifiers expected\") —"
            + " the entry modifier gate rejects the whole permits list"
            + " (pre-fix: the class-only modifier check passes the"
            + " interface entry and the walk mints SHADOWED over the"
            + " error-typed CU)");

    // (2) the non-sealed control: the modifier-carrying subinterface
    // entry keeps its SHADOWED verdict.
    Path controlRoot = root("permits-non-sealed-subinterface");
    write(controlRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public non-sealed interface Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed interface Base permits Usage, Other {\n"
            + "  @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "non-sealed interface Other extends Base {}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("permits-non-sealed-subinterface", controlRoot,
            "demo.Usage", "Path").verdict(),
        "(2) the non-sealed control: the modifier-carrying subinterface"
            + " entry is legal (R351-2ok receipt) — the inherited member"
            + " flows and the walk stays SHADOWED (an over-broad"
            + " interface gate fails this arm)");
  }

  /**
   * Cell 25 — the #351 item-3 family: RECORD and ENUM entries of a
   * sealed interface's permits list are VALID (implicit final/sealed
   * status; the R351-3 receipts: both compile) — pre-fix the kind-keyed
   * implements check is CLASS-only, the record/enum entry's supertype
   * read finds no clause, and the r13-b direct-subtype rejection
   * abstains the legal hierarchy (the over-decline). The modifier gate
   * does NOT apply to them (implicit final satisfies it; an explicit
   * modifier is javac-illegal on records/enums anyway).
   */
  @Test
  void permitsRecordAndEnumEntriesAreValid() throws IOException {
    // (1) the record-entry flip: pre-fix UNPROVABLE (over-declined),
    // post-fix SHADOWED.
    Path recordRoot = root("permits-record-entry");
    write(recordRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public non-sealed interface Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed interface Base permits Usage, Other {\n"
            + "  @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "public record Other() implements Base {}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("permits-record-entry", recordRoot, "demo.Usage", "Path")
            .verdict(),
        "(1) a record entry implements the sealed interface (the"
            + " R351-3r receipt: legal) — the implements read admits it"
            + " (pre-fix: the class-only implements arm finds no clause"
            + " and the r13-b rejection abstains the legal hierarchy)");

    // (2) the enum-entry flip: same shape, enum kind.
    Path enumRoot = root("permits-enum-entry");
    write(enumRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public non-sealed interface Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed interface Base permits Usage, Other {\n"
            + "  @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "public enum Other implements Base { A }\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("permits-enum-entry", enumRoot, "demo.Usage", "Path")
            .verdict(),
        "(2) an enum entry implements the sealed interface (the"
            + " R351-3e receipt: legal) — same implements read, same"
            + " flip (the implicit-final kinds never draw the modifier"
            + " gate)");
  }

  /**
   * Cell 26 — the #351 item-6 family: a MALFORMED explicit permits
   * clause (`permits {` — an explicit clause requires at least one
   * name; the R351-6 receipt: "&lt;identifier&gt; expected") never
   * routes to the inferred-permits branch, on a SEALED superclass
   * AND on a NON-sealed one (the round-3 finding-6 sibling; the
   * R351-F6 receipt: "invalid permits clause (class must be sealed)"
   * — the non-sealed early return must reject it too). The
   * `.`-follower stays the package-reference form (`permits.Base2`
   * is javac-illegal clause syntax anyway, R351-A6) and a
   * COMMENT-separated follower is a REAL clause (probed: compiles).
   */
  @Test
  void malformedPermitsClauseNeverInfers() throws IOException {
    // (1) the sealed-superclass flip: `permits {` on a sealed Base —
    // pre-fix the boundary routes to inference and the occurrence is
    // admitted; post-fix UNPROVABLE.
    Path root = root("malformed-permits-sealed");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public final class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base permits {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("malformed-permits-sealed", root, "demo.Usage", "Path")
            .verdict(),
        "(1) `permits {` on a sealed Base is a malformed explicit"
            + " clause (the R351-6 receipt) — never inferred permits;"
            + " the gate rejects (pre-fix: permitsClauseFollows returns"
            + " false and the inferred branch admits the occurrence)");

    // (2) the non-sealed sibling (the R351-F6 shape): `permits {` on
    // an ORDINARY Base — javac rejects the clause outright; the
    // adapter's non-sealed early return must reject it too.
    Path plainRoot = root("malformed-permits-plain");
    write(plainRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public final class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "class Base permits {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("malformed-permits-plain", plainRoot, "demo.Usage", "Path")
            .verdict(),
        "(2) `permits {` on a NON-sealed Base is error-typed too (the"
            + " R351-F6 receipt: \"invalid permits clause (class must"
            + " be sealed)\") — the non-sealed early return rejects"
            + " the malformed clause instead of admitting the"
            + " occurrence");

    // (3) the real-clause control: a well-formed explicit clause with
    // an ordinary package-qualified import present — the malformed
    // scan must not reject a legal header (the `permits.Base2`
    // dot-follower rejection and its legal in-slice control are
    // cell 31's arms 4/4b).
    Path packageRefRoot = root("malformed-permits-package-ref");
    write(packageRefRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public final class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base permits Usage {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("malformed-permits-package-ref", packageRefRoot,
            "demo.Usage", "Path").verdict(),
        "(3) the control: a REAL explicit clause keeps its SHADOWED"
            + " verdict (an over-broad malformed scan fails this arm)");

    // (4) the comment-separated control: `permits /* c */ Usage` is a
    // REAL clause (the round-1 finding-11 probe) — the malformed scan
    // strips comments before classifying.
    Path commentRoot = root("malformed-permits-comment");
    write(commentRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public final class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base permits /* c */ Usage {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("malformed-permits-comment", commentRoot, "demo.Usage",
            "Path").verdict(),
        "(4) the comment-separated control: the clause is REAL — the"
            + " comment-stripped header routes it through the EXPLICIT"
            + " branch (positionalPermitsIndex sees the stripped"
            + " follower), never the inferred one; the SHADOWED verdict"
            + " stands (a whitespace-only follower skip fails this"
            + " arm)");
  }

  /**
   * Cell 27 — the #351 item-5 family: `non-sealed` without a sealed
   * direct supertype is error-typed (the R351-5 receipt: "non-sealed
   * modifier not allowed here"). Pre-fix the edge gates never consult
   * the OCCURRENCE's non-sealed modifier against the resolved
   * superclass — the walk mints SHADOWED over the error-typed CU.
   * Siblings swept in: the hyphen-aware sealed boundary (the
   * R351-F7b receipt — a NON-sealed superclass is an ordinary
   * superclass; the leak read it as sealed and abstained a legal
   * PLAIN-subclass shape), and the hyphen-aware presence gates (the
   * `xnon-sealed` lookalike never satisfies a modifier gate).
   * RESIDUAL receipted: `non - sealed` (space-separated) is
   * token-locally indistinguishable from a legal `sealed` modifier —
   * javac rejects the CU at parse; the over-acceptance on
   * javac-rejected source is the issue's accepted class, registered
   * on #264.
   */
  @Test
  void nonSealedWithoutSealedSuperclassRejects() throws IOException {
    // (1) the flip: a non-sealed occurrence over an ORDINARY Base —
    // pre-fix SHADOWED (over-accepted), post-fix UNPROVABLE.
    Path root = root("non-sealed-ordinary");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public non-sealed class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("non-sealed-ordinary", root, "demo.Usage", "Path")
            .verdict(),
        "(1) `non-sealed class Usage extends Base` with an ordinary"
            + " Base is error-typed (the R351-5 receipt) — the edge"
            + " gate rejects (pre-fix: the occurrence's non-sealed"
            + " modifier is never consulted and the walk mints"
            + " SHADOWED)");

    // (2) the sealed control: a non-sealed occurrence over a SEALED,
    // permitted Base keeps its SHADOWED verdict.
    Path controlRoot = root("non-sealed-sealed");
    write(controlRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public non-sealed class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base permits Usage {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("non-sealed-sealed", controlRoot, "demo.Usage", "Path")
            .verdict(),
        "(2) the sealed control: non-sealed over a SEALED permitted"
            + " Base is legal (the R351-5ok receipt) — the gate must"
            + " not over-reject (an over-broad non-sealed gate fails"
            + " this arm)");

    // (3) the hyphen-leak sibling (R351-F7b): a NON-sealed Base (over
    // a sealed Top) is an ORDINARY superclass — a PLAIN subclass is
    // legal; the leak read Base as sealed and abstained.
    Path leakRoot = root("non-sealed-superclass-plain-subclass");
    write(leakRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "non-sealed class Base extends Top {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "sealed class Top permits Base {}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("non-sealed-superclass-plain-subclass", leakRoot,
            "demo.Usage", "Path").verdict(),
        "(3) the hyphen-leak sibling: a non-sealed Base is NOT sealed"
            + " (the R351-F7b receipt compiles) — the superclassIsSealed"
            + " boundary must not match the `sealed` inside"
            + " `non-sealed` (the leak abstains this legal shape and"
            + " fails this arm)");
  }

  /**
   * Cell 28 — the #351 item-1 family: a permits-omitting sealed type
   * infers its permitted subclasses from the same-CU CANONICAL direct
   * subtypes (JLS 8.1.6/9.1.3) — EVERY one must carry the required
   * modifier and the pairing must be kind-legal. Receipts: R351-1
   * (plain class sibling beside a valid final Usage errors on the
   * SIBLING), R351-1b (a plain IMPLEMENTOR of a permits-omitting
   * sealed interface), R351-F2 (a local — or anonymous-body —
   * subclass errors regardless of modifier: "local classes must not
   * extend sealed classes"), R351-F5 (a kind-inadmissible sibling:
   * "interface expected here"), R351-F3 (record/enum siblings are
   * implicit-final and legal with NO modifier), and the round-4 F5
   * divergence (a comment-separated REAL explicit clause never routes
   * to the inferred branch over an unlisted sibling).
   */
  @Test
  void inferredPermitsValidateEverySameCuSubtype() throws IOException {
    // (1) the flip (R351-1): a PLAIN sibling beside a valid final
    // Usage — pre-fix only the occurrence is validated.
    Path root = root("inferred-plain-sibling");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public final class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "class Other extends Base {}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("inferred-plain-sibling", root, "demo.Usage", "Path")
            .verdict(),
        "(1) a plain same-CU sibling of a permits-omitting sealed Base"
            + " is error-typed (the R351-1 receipt errors on OTHER)"
            + " — the inferred-permits sweep validates EVERY canonical"
            + " direct subclass (pre-fix: only the occurrence is"
            + " checked and the walk mints SHADOWED)");

    // (2) the all-modifiers control: the sweep never over-rejects.
    Path controlRoot = root("inferred-all-modifiers");
    write(controlRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public final class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "final class Other extends Base {}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("inferred-all-modifiers", controlRoot, "demo.Usage",
            "Path").verdict(),
        "(2) the all-modifiers control: every subclass carries a"
            + " modifier — the sweep keeps the SHADOWED verdict (an"
            + " over-broad sweep fails this arm)");

    // (3) the sealed-INTERFACE analog (R351-1b): a plain IMPLEMENTOR
    // sibling errors the same way.
    Path ifaceRoot = root("inferred-plain-implementor");
    write(ifaceRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public non-sealed interface Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed interface Base {\n"
            + "  @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "class Other implements Base {}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("inferred-plain-implementor", ifaceRoot, "demo.Usage",
            "Path").verdict(),
        "(3) a plain IMPLEMENTOR of a permits-omitting sealed"
            + " interface is error-typed (the R351-1b receipt) — the"
            + " sweep covers the implements clause for interface"
            + " superclasses");

    // (4) the record-sibling control (R351-F3): implicit final is
    // legal with NO modifier.
    Path recordRoot = root("inferred-record-sibling");
    write(recordRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public non-sealed interface Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed interface Base {\n"
            + "  @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "record Other() implements Base {}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("inferred-record-sibling", recordRoot, "demo.Usage",
            "Path").verdict(),
        "(4) the record-sibling control: implicit final satisfies the"
            + " modifier requirement (the R351-F3 receipt compiles)"
            + " — the sweep exempts record/enum kinds (a"
            + " modifier-requiring sweep fails this arm)");

    // (5) the kind-inadmissible sibling (R351-F5): a non-sealed
    // INTERFACE extending a sealed CLASS errors both ways.
    Path kindRoot = root("inferred-kind-inadmissible");
    write(kindRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public final class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "non-sealed interface Other extends Base {}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("inferred-kind-inadmissible", kindRoot, "demo.Usage",
            "Path").verdict(),
        "(5) a kind-inadmissible sibling (an interface extending a"
            + " sealed CLASS — the R351-F5 receipt: \"interface"
            + " expected here\" + \"invalid permits clause\") errors"
            + " the CU even with the modifier present — the sweep is"
            + " kind-aware in BOTH directions");

    // (6) the local-sibling arm (R351-F2): a LOCAL subclass errors
    // regardless of modifier ("local classes must not extend sealed
    // classes").
    Path localRoot = root("inferred-local-sibling");
    write(localRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public final class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "class Holder {\n"
            + "  void m() {\n"
            + "    final class Other extends Base {}\n"
            + "  }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("inferred-local-sibling", localRoot, "demo.Usage", "Path")
            .verdict(),
        "(6) a LOCAL subclass of a permits-omitting sealed class is"
            + " error-typed regardless of modifier (the R351-F2"
            + " receipt: \"local classes must not extend sealed"
            + " classes\") — the sweep flips on it, never excludes it");

    // (7) the comment-routing divergence (round-4 F5): a REAL
    // comment-separated explicit clause routes through the EXPLICIT
    // branch — an unlisted modifier-carrying sibling rejects.
    Path divergenceRoot = root("inferred-comment-divergence");
    write(divergenceRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public final class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base permits /* c */ Usage {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "final class Other extends Base {}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("inferred-comment-divergence", divergenceRoot,
            "demo.Usage", "Path").verdict(),
        "(7) the comment-separated clause is EXPLICIT — the unlisted"
            + " Other is javac-rejected (\"class is not allowed to"
            + " extend sealed class\") — never inferred-permitted"
            + " (pre-fix: the clause routes to the inferred branch"
            + " and admits the unlisted sibling)");
  }

  /**
   * Cell 29 — the #351 item-14 family: QUALIFIED MEMBER permits
   * entries resolve by declaration identity (the round-4 seven-cell
   * probe matrix). Pre-fix the resolution arm is gated on
   * {@code entry.indexOf('.') < 0} — a qualified member entry
   * (`permits demo.Top.Usage`) resolves NO candidate and the r13-b
   * rejection abstains a LEGAL hierarchy (the over-decline); the
   * admission arm's flat {@code replace('$','.')} reading conflates a
   * literal-{@code $} top-level with a member join. The two-form
   * matcher: for every qualified entry, the candidate matches iff
   * the entry equals the candidate's DOTTED FORM (nesting joins
   * become dots, literal {@code $} preserved) or that form minus its
   * package prefix (the package-relative spelling).
   */
  @Test
  void qualifiedMemberPermitsEntriesResolveByIdentity() throws IOException {
    // (1) the flip (P1): `permits demo.Top.Usage` naming a real
    // member — pre-fix UNPROVABLE (over-declined), post-fix
    // SHADOWED.
    Path root = root("permits-qualified-member");
    write(root, "demo/Top.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") class Top {\n"
            + "  final class Usage extends Base {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n"
            + "sealed class Base permits demo.Top.Usage {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("permits-qualified-member", root, "demo.Top$Usage", "Path")
            .verdict(),
        "(1) the FQN member entry is LEGAL (the round-4 P1 probe"
            + " receipt) — the dotted-form matcher resolves the"
            + " member candidate (pre-fix: the qualified-member arm"
            + " is gated on indexOf('.') and the r13-b rejection"
            + " abstains the legal hierarchy)");

    // (2) the package-relative flip (P2): `permits Top.Usage` —
    // same shape without the package prefix, also legal.
    Path relativeRoot = root("permits-package-relative-member");
    write(relativeRoot, "demo/Top.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") class Top {\n"
            + "  final class Usage extends Base {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n"
            + "sealed class Base permits Top.Usage {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("permits-package-relative-member", relativeRoot,
            "demo.Top$Usage", "Path").verdict(),
        "(2) the package-relative member entry is LEGAL (the"
            + " R351-A7c receipt) — the dotted form minus its package"
            + " prefix matches (a FQN-only matcher fails this arm)");

    // (3) the literal-$ negative (P3): a dotted entry never names a
    // literal-$ top-level — javac rejects the shape. The occurrence
    // is the listed Marker; the literal-$ Top$Usage sibling is the
    // only would-be candidate for the dotted entry. Two-form ⇒
    // UNPROVABLE (born-green on the pre-fix tree too: the qualified
    // arm never fired); a flat replace('\u0024','.') matcher ADMITS
    // the sibling (header and modifier pass) and mints SHADOWED over
    // the error-typed CU — failing this arm.
    Path dollarRoot = root("permits-qualified-literal-dollar");
    write(dollarRoot, "demo/Marker.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public final class Marker extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base permits Marker, demo.Top.Usage {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "final class Top$Usage extends Base {}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("permits-qualified-literal-dollar", dollarRoot,
            "demo.Marker", "Path").verdict(),
        "(3) the dotted entry NEVER names the literal-$ top-level"
            + " (the R351-A7a receipt: javac rejects every shape) —"
            + " the dotted form preserves the literal $ and never"
            + " matches (a flat replace('\u0024','.') matcher ADMITS"
            + " the sibling and fails this arm)");

    // (4) the source-$ negative (P4): a $-spelled entry never names
    // a member — javac: "cannot find symbol".
    Path sourceDollarRoot = root("permits-source-dollar-member");
    write(sourceDollarRoot, "demo/Top.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") class Top {\n"
            + "  final class Usage extends Base {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n"
            + "sealed class Base permits demo.Top$Usage {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("permits-source-dollar-member", sourceDollarRoot,
            "demo.Top$Usage", "Path").verdict(),
        "(4) a $-spelled entry never names a member (the R351-A7b"
            + " receipt: \"cannot find symbol\") — the member's dotted"
            + " form carries no $ and never matches");

    // (5) the duplicate-aliases flip (CodeRabbit round 2, the
    // probes19-i3 receipt): `permits Top.Usage, demo.Top.Usage` both
    // resolve to ONE declaration — javac rejects ("must not contain
    // duplicates"); the identity-keyed dedup rejects, the string-keyed
    // form admitted.
    Path dupRoot = root("permits-duplicate-aliases");
    write(dupRoot, "demo/Top.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") class Top {\n"
            + "  final class Usage extends Base {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n"
            + "sealed class Base permits Top.Usage, demo.Top.Usage {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("permits-duplicate-aliases", dupRoot, "demo.Top$Usage",
            "Path").verdict(),
        "(5) two spellings naming ONE declaration are DUPLICATES (the"
            + " probes19-i3 receipt: \"must not contain duplicates:"
            + " Top.Usage\") — the identity-keyed dedup rejects (the"
            + " string-keyed form admits both spellings and mints"
            + " SHADOWED over the error-typed CU)");
  }

  /**
   * Cell 30 — the #351 item-15 family: the cyclic back-edge compares
   * DECLARATION IDENTITIES, not names. Pre-fix the guard checks the
   * occurrence's SIMPLE NAME against the superclass's extends names
   * — a same-file back-edge naming a DIFFERENT same-named type (an
   * imported one) abstains a LEGAL hierarchy (the over-decline). The
   * identity consult: only a name matching the occurrence's simple
   * name triggers resolution (the mass-over-decline trap — every
   * OTHER back-edge name stays not-cyclic); a matching name resolves
   * through the same full-universe consult, and the hit's
   * declaration identity compares against the occurrence's; an
   * abstaining/unresolvable matching name fails CLOSED (the
   * R351-A8b receipt: javac errors the unresolvable shape).
   */
  @Test
  void cyclicBackEdgeComparesDeclarationIdentities() throws IOException {
    // (1) the flip (R351-A8): Base's back-edge `extends Usage` binds
    // the IMPORTED imp.Usage — legal, non-cyclic; pre-fix the name
    // compare abstains it.
    Path root = root("cyclic-imported-back-edge");
    write(root, "imp/Usage.java",
        "package imp;\n"
            + "public class Usage {}\n");
    write(root, "demo/Top.java",
        "package demo;\n"
            + "import imp.Usage;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") class Top {\n"
            + "  class Outer {\n"
            + "    final class Usage extends Base {\n"
            + "      @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "    }\n"
            + "  }\n"
            + "}\n"
            + "class Base extends Usage {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("cyclic-imported-back-edge", root,
            "demo.Top$Outer$Usage", "Path").verdict(),
        "(1) the back-edge name binds the IMPORTED imp.Usage (the"
            + " R351-A8 receipt: javac compiles — no cycle with the"
            + " nested occurrence) — the identity consult resolves it"
            + " to a DIFFERENT declaration and continues (pre-fix:"
            + " the simple-name compare abstains the legal hierarchy)");

    // (2) the genuine-cycle regression pin (R351-A8c): the back-edge
    // resolves to the occurrence itself — UNPROVABLE both trees.
    Path cycleRoot = root("cyclic-genuine-pair");
    write(cycleRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public final class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "class Base extends Usage {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("cyclic-genuine-pair", cycleRoot, "demo.Usage", "Path")
            .verdict(),
        "(2) the genuine pair (Base extends the same-CU Usage) is"
            + " error-typed (the R351-A8c receipt: \"cyclic"
            + " inheritance involving demo.Usage\") — the identity"
            + " consult resolves the back-edge to the OCCURRENCE"
            + " declaration and abstains (a name-only regression"
            + " fails this arm)");

    // (3) the unresolvable-back-edge fail-closed pin: no import, no
    // same-CU top-level namesake — the matching name cannot resolve
    // and the guard fails CLOSED (never a guessed not-cyclic).
    Path unresolvableRoot = root("cyclic-unresolvable-back-edge");
    write(unresolvableRoot, "demo/Top.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") class Top {\n"
            + "  class Outer {\n"
            + "    final class Usage extends Base {\n"
            + "      @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "    }\n"
            + "  }\n"
            + "}\n"
            + "class Base extends Usage {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("cyclic-unresolvable-back-edge", unresolvableRoot,
            "demo.Top$Outer$Usage", "Path").verdict(),
        "(3) the matching back-edge name that cannot resolve fails"
            + " CLOSED — javac errors the shape (\"cannot find"
            + " symbol\"), and the guard abstains over the"
            + " unestablishable identity (a not-cyclic guess mints a"
            + " false DEFINITE and fails this arm)");
  }

  @Test
  void cyclicBackEdgeNeverAdmittedNonPairedLaneAbstains() throws IOException {
    // The back-edge gate's non-paired lane: the same imported-back-edge
    // shape as (1), with a WILDCARD on Base's IMPLEMENTS clause — the
    // kind-paired lane (extends=[Usage]) is clean, the non-paired lane
    // carries the never-admitted entry, and the whole CU is
    // attribution-rejected. The back-edge identity is UNESTABLISHABLE:
    // the read must take the malformed-header ABSTAIN, never resolve
    // the back-edge to the imported imp.Usage and mint a SHADOWED
    // clear over the error-typed CU.
    Path root = root("cyclic-wildcard-implements-back-edge");
    write(root, "imp/Usage.java",
        "package imp;\n"
            + "public class Usage {}\n");
    write(root, "demo/Top.java",
        "package demo;\n"
            + "import imp.Usage;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") class Top {\n"
            + "  class Outer {\n"
            + "    final class Usage extends Base {\n"
            + "      @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "    }\n"
            + "  }\n"
            + "}\n"
            + "interface I {}\n"
            + "class Base extends Usage implements I<?> {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("cyclic-wildcard-implements-back-edge", root,
            "demo.Top$Outer$Usage", "Path").verdict(),
        "a superclass whose implements clause carries a WILDCARD is"
            + " attribution-rejected source — the back-edge identity is"
            + " unestablishable and the guard abstains, never mints a"
            + " clean not-cyclic (the imported-imp.Usage clear) over"
            + " it");
  }

  /**
   * Cell 31 — the post-implementation review round on PR-1: four
   * HIGH findings. (1) The EXPLICIT-side kind pairing (round-4 F4 —
   * the sibling sweep of A1's kind rule): a class/record entry
   * IMPLEMENTING a sealed CLASS is javac error-typed ("interface
   * expected here" + "invalid permits clause") yet the adapter
   * admitted the list — a FALSE DEFINITE. (2) The render-collision
   * NPE at the shared edge gate: an ambiguous level render made
   * declarationChain return null and edgeKindPermitsAdmit threw.
   * (3) The comment-laden modifier prefix: `class Base /* sealed
   * *&#47;{}` reads as sealed (the comment survives the literal-only
   * mask) and the item-5/inferred gates admit javac-rejected
   * source. (4) The `permits.Base2` dot follower: javac rejects it
   * ("&lt;identifier&gt; expected") but the malformed scan's package
   * reference exemption routed the header to the inferred branch —
   * a FALSE DEFINITE (item-6's own requirement).
   */
  @Test
  void explicitKindPairingCollisionCommentAndDotFollower() throws IOException {
    // (1a) the F4a flip: a CLASS entry implementing a sealed CLASS.
    Path f4aRoot = root("explicit-kind-class-implements");
    write(f4aRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public final class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base permits Usage, Other {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "final class Other implements Base {}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("explicit-kind-class-implements", f4aRoot, "demo.Usage",
            "Path").verdict(),
        "(1a) a class entry IMPLEMENTING a sealed CLASS is error-typed"
            + " (the R351-F4a receipt: \"interface expected here\""
            + " + \"invalid permits clause\") — the explicit-side kind"
            + " pairing rejects (pre-fix: the entry-kind-blind"
            + " implements read admits the list and mints SHADOWED"
            + " over the error-typed CU)");

    // (1b) the F4b flip: the record analog.
    Path f4bRoot = root("explicit-kind-record-implements");
    write(f4bRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public final class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base permits Usage, Other {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "record Other() implements Base {}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("explicit-kind-record-implements", f4bRoot, "demo.Usage",
            "Path").verdict(),
        "(1b) the record analog of (1a) — same rejection (the"
            + " R351-F4b receipt)");

    // (2) the render-collision NPE: a top-level literal-$ class and a
    // nested member render string-equal — the ambiguous chain must
    // ABSTAIN, never throw.
    Path npeRoot = root("edge-gate-ambiguous-render");
    write(npeRoot, "demo/Top.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") class Top {\n"
            + "  final class Usage extends Base {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n"
            + "final class Top$Usage extends Base {}\n"
            + "class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertDoesNotThrow(
        () -> seam("edge-gate-ambiguous-render", npeRoot,
            "demo.Top$Usage", "Path"),
        "(2) the ambiguous render (a literal-$ top-level and a nested"
            + " member render string-equal) makes declarationChain"
            + " return null — the shared edge gate abstains, never"
            + " throws (pre-fix: edgeKindPermitsAdmit NPEs on the"
            + " null chain)");

    // (3) the comment-laden prefix flip: `/* sealed */` in Base's
    // prefix — javac rejects the non-sealed occurrence.
    Path commentRoot = root("comment-laden-sealed-prefix");
    write(commentRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public non-sealed class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "class Base /* sealed */ {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("comment-laden-sealed-prefix", commentRoot, "demo.Usage",
            "Path").verdict(),
        "(3) a `/* sealed */` comment in the superclass prefix is NOT"
            + " the modifier (javac: \"non-sealed modifier not allowed"
            + " here\") — the comment-stripped prefix read rejects"
            + " (pre-fix: the literal-only mask keeps the comment and"
            + " the item-5/inferred gates admit the javac-rejected"
            + " source)");

    // (4) the dot-follower flip: `permits.Base2` is a malformed
    // explicit clause ("<identifier> expected") — never inferred.
    Path dotRoot = root("malformed-permits-dot-follower");
    write(dotRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public final class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base permits.Base2 {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("malformed-permits-dot-follower", dotRoot, "demo.Usage",
            "Path").verdict(),
        "(4) `permits.Base2` is a malformed explicit clause (the"
            + " R351-A6 receipt: \"<identifier> expected\") — never"
            + " inferred permits (pre-fix: the package-reference"
            + " exemption routes the header to the inferred branch"
            + " and mints SHADOWED over the error-typed CU)");

    // (4b) the LEGAL package-reference control: `permits.Base2` as a
    // package-qualified type INSIDE the extends slice is a type name,
    // never a clause keyword — the malformed scan must not reject it.
    Path packageRefRoot = root("malformed-permits-package-ref-legal");
    write(packageRefRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public final class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "class Base extends permits.Base2 {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(packageRefRoot, "permits/Base2.java",
        "package permits;\n"
            + "public class Base2 {}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("malformed-permits-package-ref-legal", packageRefRoot,
            "demo.Usage", "Path").verdict(),
        "(4b) the LEGAL control: `permits.Base2` inside the extends"
            + " slice is a package-qualified type name (P17) — the"
            + " positional discriminator never rejects it (an"
            + " over-broad malformed scan fails this arm)");

    // (4c) the implements-position LEGAL control (CodeRabbit round 2,
    // probes19-i1): `implements permits.Base2` COMPILES when Base2 is
    // a public interface — the implements-slice exemption protects
    // the package-qualified type name. (The class-target shape is
    // javac-rejected through the ENTRY KIND gate — arm 1a's family —
    // not the malformed scan.)
    Path implementsRoot = root("malformed-permits-implements-position");
    write(implementsRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public final class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "class Base extends Q implements permits.Base2 {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "class Q {}\n");
    write(implementsRoot, "permits/Base2.java",
        "package permits;\n"
            + "public interface Base2 {}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("malformed-permits-implements-position", implementsRoot,
            "demo.Usage", "Path").verdict(),
        "(4c) the implements-position LEGAL control: `implements"
            + " permits.Base2` with Base2 a public interface COMPILES"
            + " (the probes19-i1 receipt) — the implements-slice"
            + " exemption protects the package-qualified type name"
            + " (a scan that classifies it malformed abstains the"
            + " legal hierarchy and fails this arm; the round-1"
            + " refutation was a class-target confound)");

    // (5) the anonymous-body sibling pin (the implementation round's
    // MEDIUM-7): an anonymous-body-contained namer flips the sweep
    // (the R351-F2 anonymous receipt) — never excluded.
    Path anonRoot = root("inferred-anonymous-sibling");
    write(anonRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public final class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "class Holder {\n"
            + "  Object o = new Object() {\n"
            + "    final class Other extends Base {}\n"
            + "  };\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("inferred-anonymous-sibling", anonRoot, "demo.Usage",
            "Path").verdict(),
        "(5) an anonymous-body-contained sibling namer flips the"
            + " inferred sweep regardless of modifier (the"
            + " anonymous-body classes have no canonical name —"
            + " never excluded, always flipped; a sweep that skips"
            + " them mints SHADOWED over the error-typed CU and"
            + " fails this arm)");

    // (6) the CodeRabbit round-1 finding: the modifier across a line
    // break (probes18: `final\nclass X` compiles) — the occurrence
    // channel and the sibling channel both read the modifier.
    Path lineBreakRoot = root("modifier-line-break");
    write(lineBreakRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public final\nclass Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "final\nclass Other extends Base {}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("modifier-line-break", lineBreakRoot, "demo.Usage",
            "Path").verdict(),
        "(6a) the occurrence channel: the modifier across a line"
            + " break is legal Java (the probes18 receipt compiles)"
            + " — the structural-boundary prefix reads `final` for"
            + " BOTH the occurrence and the sibling (pre-fix: the"
            + " newline boundary drops the modifier and the"
            + " inferred sweep abstains the legal hierarchy)");

    // (6b) the bleed control: the previous declaration's modifier
    // never attaches across the boundary (probes18: Bar stays plain).
    Path bleedRoot = root("modifier-line-break-bleed");
    write(bleedRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public final class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "final class Foo {}\n"
            + "class Other extends Base {}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("modifier-line-break-bleed", bleedRoot, "demo.Usage",
            "Path").verdict(),
        "(6b) the bleed control: Foo's `final` stays behind Foo's"
            + " closing brace — the plain sibling Other rejects (a"
            + " prefix window that bleeds across the structural"
            + " boundary reads Foo's modifier and admits the"
            + " error-typed CU, failing this arm)");

    // (7) the CodeRabbit round-3 finding: a MALFORMED clause keyword
    // INSIDE a type-name slice — `implements Flag permits {` (the
    // bot's shape) and its pre-existing extends-side twin `extends Q
    // permits {` are javac "<identifier> expected" (the probes20
    // receipts); the slice exemption must protect only the
    // DOT-FOLLOWER type-name reading, never the malformed keyword.
    Path malformedInSliceRoot = root("malformed-permits-in-slice");
    write(malformedInSliceRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public final class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base implements Flag permits {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "interface Flag {}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("malformed-permits-in-slice", malformedInSliceRoot,
            "demo.Usage", "Path").verdict(),
        "(7a) `implements Flag permits {` is a MALFORMED explicit"
            + " clause (the probes20 receipt: \"<identifier"
            + " expected\") — the slice exemption must not protect"
            + " the brace follower (pre-fix: the token sits inside the"
            + " implements slice, is skipped, and the inferred branch"
            + " mints SHADOWED over the error-typed CU)");

    Path malformedInSliceExtendsRoot =
        root("malformed-permits-in-slice-extends");
    write(malformedInSliceExtendsRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public final class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base extends Q permits {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "class Q {}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("malformed-permits-in-slice-extends",
            malformedInSliceExtendsRoot, "demo.Usage", "Path").verdict(),
        "(7b) the extends-side twin `extends Q permits {` — same"
            + " javac rejection (the probes20 receipt), same"
            + " discriminator requirement");
  }

  /**
   * Cell 32 — the D3-T1 family (CodeRabbit thread #4994040685):
   * `non-sealed` satisfied by a sealed direct SUPERINTERFACE. The
   * probes21-t1 receipt: `non-sealed class Usage extends Base
   * implements I{}` + `sealed interface I permits Usage{}` COMPILES
   * — the item-5 gate consulted the extends target only and
   * rejected (an over-decline of legal Java).
   */
  @Test
  void nonSealedSatisfiedBySealedSuperinterface() throws IOException {
    Path root = root("non-sealed-sealed-superinterface");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public non-sealed class Usage extends Base implements I {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "sealed interface I permits Usage {\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("non-sealed-sealed-superinterface", root, "demo.Usage",
            "Path").verdict(),
        "(1) a sealed direct superinterface satisfies `non-sealed`"
            + " (the probes21-t1 receipt COMPILES) — the edge gate's"
            + " implements consult admits (pre-fix: the extends-only"
            + " consultation abstains the legal hierarchy; the prompt's"
            + " Base.Path SHADOWED preservation is this very arm)");

    Path noneRoot = root("non-sealed-no-sealed-super");
    write(noneRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public non-sealed class Usage extends Base implements J {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "non-sealed interface J {\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("non-sealed-no-sealed-super", noneRoot, "demo.Usage",
            "Path").verdict(),
        "(2) NO sealed direct supertype among extends or implements"
            + " — the rejection stands (an over-broad consult fails"
            + " this arm)");
  }

  /**
   * Cell 33 — the D3-T2 family (CodeRabbit thread #4994040687): a
   * sibling whose supertype name resolves to a DIFFERENT same-CU
   * declaration (Holder.Base, not the sealed top-level Base) is
   * EXCLUDED from both sweeps. The probes21-t2 receipt: the Holder
   * shape COMPILES.
   */
  @Test
  void siblingResolvingElsewhereIsExcluded() throws IOException {
    Path root = root("sibling-resolves-elsewhere");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public final class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "class Holder {\n"
            + "  class Base {}\n"
            + "  class Other extends Base {}\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("sibling-resolves-elsewhere", root, "demo.Usage", "Path")
            .verdict(),
        "(1) Holder.Other extends Holder.Base (the probes21-t2"
            + " receipt COMPILES) — the resolution-gated sweep"
            + " EXCLUDES it (pre-fix: the spelling match rejects the"
            + " plain sibling and abstains the legal hierarchy)");

    Path explicitRoot = root("sibling-resolves-elsewhere-explicit");
    write(explicitRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public final class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base permits Usage {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "class Holder {\n"
            + "  class Base {}\n"
            + "  class Other extends Base {}\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("sibling-resolves-elsewhere-explicit", explicitRoot,
            "demo.Usage", "Path").verdict(),
        "(2) the explicit branch: with `permits Usage`, the unlisted"
            + " Holder.Other is EXCLUDED (it extends Holder.Base, not"
            + " the sealed Base) — the list admits (pre-fix: the"
            + " reverse coverage rejects it as unlisted)");

    Path sameRoot = root("sibling-resolves-same");
    write(sameRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public final class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "class Holder {\n"
            + "  class Other extends Base {}\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("sibling-resolves-same", sameRoot, "demo.Usage", "Path")
            .verdict(),
        "(3) the same-declaration control: Holder.Other DOES extend"
            + " the sealed Base (missing modifier) — still rejected"
            + " (a sweep that excludes everything fails this arm)");

    Path qualifiedRoot = root("sibling-qualified-spelling");
    write(qualifiedRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public final class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "class Other extends demo.Base {}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("sibling-qualified-spelling", qualifiedRoot, "demo.Usage",
            "Path").verdict(),
        "(4) the qualified-spelling fact row: `extends demo.Base`"
            + " NAMES the sealed declaration (the probes25-t2q"
            + " receipt: javac rejects the plain sibling) — the"
            + " resolver ABSTAINS on the qualified spelling and the"
            + " sweep keeps flipping (javac-correct; an"
            + " exclude-on-abstain implementation admits the"
            + " error-typed CU and fails this arm)");
  }

  /**
   * Cell 34 — the D3-T3/T4 family (CodeRabbit threads #4994040689
   * and #4994040694): a PRIVATE member entry rejects (probes19-i2:
   * "Top.Usage has private access"), and an entry whose supertype
   * resolves to a DIFFERENT same-CU Base (the nested Top.Base)
   * rejects (the probes21-t4 receipt: "invalid permits clause").
   */
  @Test
  void entryAccessibilityAndSupertypeIdentity() throws IOException {
    // (1) the private-entry flip: javac rejects; the adapter admits.
    Path privateRoot = root("permits-private-member-entry");
    write(privateRoot, "demo/Top.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") class Top {\n"
            + "  private final class Usage extends Base {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n"
            + "sealed class Base permits demo.Top.Usage {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("permits-private-member-entry", privateRoot,
            "demo.Top$Usage", "Path").verdict(),
        "(1) a PRIVATE member entry is inaccessible from the sealed"
            + " declaration (the probes19-i2 receipt: \"Top.Usage has"
            + " private access\") — the accessibility gate rejects"
            + " (pre-fix: the dotted matcher admits and mints"
            + " SHADOWED over the error-typed CU)");

    // (2) the protected-member control (the accessible arm).
    Path protectedRoot = root("permits-protected-member-entry");
    write(protectedRoot, "demo/Top.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") class Top {\n"
            + "  protected final class Usage extends Base {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n"
            + "sealed class Base permits demo.Top.Usage {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("permits-protected-member-entry", protectedRoot,
            "demo.Top$Usage", "Path").verdict(),
        "(2) the protected-member control: accessible — the entry"
            + " admits (an over-broad accessibility gate fails this"
            + " arm)");

    // (3) the T4 flip: the entry's `extends Base` resolves to the
    // nested Top.Base, not the sealed top-level Base.
    Path nestedRoot = root("permits-entry-nested-supertype");
    write(nestedRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public final class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base permits Usage, Top.Other {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "class Top {\n"
            + "  class Base {}\n"
            + "  final class Other extends Base {}\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("permits-entry-nested-supertype", nestedRoot,
            "demo.Usage", "Path").verdict(),
        "(3) the Top.Other entry's `extends Base` resolves to the"
            + " NESTED Top.Base (the probes21-t4 receipt: \"invalid"
            + " permits clause\") — the identity-gated direct-subtype"
            + " check rejects (pre-fix: the spelling match admits and"
            + " mints SHADOWED over the error-typed CU)");
  }

  /**
   * Cell 35 — the D3-T5 family (CodeRabbit thread #4994074082): a
   * package-qualified entry whose FIRST segment is the identifier
   * `permits` (`permits permits.Usage`) is LEGAL (the probes24-t5
   * receipt: COMPILES — the round-2 refutation of this thread was a
   * probe confound, named in PLAN-351 §D3). The keyword-position
   * dot follower (`permits.Base2`) stays malformed.
   */
  @Test
  void packageQualifiedEntryWithPermitsSegmentAdmits() throws IOException {
    Path root = root("permits-permits-qualified-entry");
    write(root, "Base.java",
        "package permits;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " final class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "public sealed class Base permits permits.Usage {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("permits-permits-qualified-entry", root, "permits.Usage",
            "Path").verdict(),
        "(1) the self-package-qualified entry `permits permits.Usage`"
            + " is LEGAL (the probes24-t5 receipt COMPILES — the"
            + " entry-slice exemption protects the qualified entry"
            + " name; pre-fix: the malformed scan classifies the"
            + " second `permits` token as a keyword and abstains the"
            + " legal hierarchy)");

    // (2) the missing-comma boundary (the round-2 review's row):
    // `permits Usage permits.Other` — javac rejects; the exemption
    // must not open it through the entry slice.
    Path commaRoot = root("permits-missing-comma-entry");
    write(commaRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public final class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base permits Usage permits.Other {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "final class Other extends Base {}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("permits-missing-comma-entry", commaRoot, "demo.Usage",
            "Path").verdict(),
        "(2) the missing-comma shape: javac rejects the entry list"
            + " — the adapter stays fail-closed (the entry-slice"
            + " exemption never admits a malformed list; a"
            + " list-level admission fails this arm)");
  }

  /**
   * Cell 36 — the D3-T6/T7 family (CodeRabbit threads #4994074085
   * and #4994342069): annotation ARGUMENTS are excluded from the
   * modifier window (probes22-t6: `@Mark(sealed = 1)` on a plain
   * Base COMPILES — Base is NOT sealed), and an annotation-ARRAY
   * brace never cuts the window (probes25-t6b:
   * `@Mark(sealed = {1})` before a MODIFIED occurrence COMPILES —
   * the round-5a shape `final @SuppressWarnings({"unchecked"})
   * class Other` keeps its `final`).
   */
  @Test
  void annotationArgumentsNeverReadAsModifiers() throws IOException {
    // (1) the T6 flip: the argument names `sealed`, the superclass
    // is plain — the modifier gates must not see it.
    Path argRoot = root("annotation-arg-named-sealed");
    write(argRoot, "demo/Mark.java",
        "package demo;\n"
            + "public @interface Mark { int sealed(); }\n");
    write(argRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public final class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "@Mark(sealed = 1)\n"
            + "class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("annotation-arg-named-sealed", argRoot, "demo.Usage",
            "Path").verdict(),
        "(1) the annotation argument names `sealed` but Base is NOT"
            + " sealed (the probes22-t6 receipt COMPILES) — the"
            + " arg-masked modifier window never reads it (pre-fix:"
            + " superclassIsSealed matches the argument and the"
            + " inferred branch abstains the legal hierarchy)");

    // (2) the T6 array boundary + the T7 flip: a MODIFIED occurrence
    // after an array argument — the modifier must survive.
    Path arrayRoot = root("annotation-array-modifier-survives");
    write(arrayRoot, "demo/Mark.java",
        "package demo;\n"
            + "public @interface Mark { int[] sealed(); }\n");
    write(arrayRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public final class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "final @SuppressWarnings({\"unchecked\"})\n"
            + "class Other extends Base {}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("annotation-array-modifier-survives", arrayRoot,
            "demo.Usage", "Path").verdict(),
        "(2) the array-argument boundary: `final"
            + " @SuppressWarnings({\"unchecked\"}) class Other` keeps"
            + " its `final` (the probes25-t6b receipt COMPILES) —"
            + " the boundaries are computed over the ANNOTATION-MASKED"
            + " source, so the array brace never cuts the window"
            + " (pre-fix: the raw `}` boundary drops the modifier and"
            + " the sweep abstains the legal hierarchy)");
  }

  /**
   * Cell 37 — the D3-T8 family (CodeRabbit thread #4994342075): the
   * resolved back-edge KIND gates the cleared cycle — an interface
   * superclass extending an imported CLASS back edge is javac
   * error-typed (probes25-t8a: "interface expected here" AT BASE'S
   * EXTENDS), while the kind-compatible control (an imported
   * INTERFACE) compiles (probes25-t8b) and keeps SHADOWED.
   */
  @Test
  void backEdgeKindValidatesBeforeCycleClears() throws IOException {
    // (1) the flip: the back edge resolves to an imported CLASS —
    // the kind gate must reject even though the identity differs.
    Path classRoot = root("back-edge-kind-class");
    write(classRoot, "imp/Usage.java",
        "package imp;\n"
            + "public class Usage {}\n");
    write(classRoot, "demo/Top.java",
        "package demo;\n"
            + "import imp.Usage;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") class Top {\n"
            + "  interface Usage extends Base {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n"
            + "interface Base extends Usage {\n"
            + "  @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("back-edge-kind-class", classRoot, "demo.Top$Usage",
            "Path").verdict(),
        "(1) the interface Base's back edge resolves to an imported"
            + " CLASS Usage (the probes25-t8a receipt: \"interface"
            + " expected here\") — the kind gate rejects the"
            + " error-typed edge (pre-fix: the different identity"
            + " clears the cycle and the walk mints SHADOWED)");

    // (2) the kind-compatible control: the imported Usage is an
    // INTERFACE — SHADOWED preserved.
    Path ifaceRoot = root("back-edge-kind-interface");
    write(ifaceRoot, "imp/Usage.java",
        "package imp;\n"
            + "public interface Usage {}\n");
    write(ifaceRoot, "demo/Top.java",
        "package demo;\n"
            + "import imp.Usage;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") class Top {\n"
            + "  interface Usage extends Base {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n"
            + "interface Base extends Usage {\n"
            + "  @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("back-edge-kind-interface", ifaceRoot, "demo.Top$Usage",
            "Path").verdict(),
        "(2) the kind-compatible control: the imported Usage is an"
            + " INTERFACE (the probes25-t8b receipt COMPILES) — the"
            + " different identity clears the cycle and the member"
            + " hit flows (an over-broad kind gate fails this arm)");
  }

  /**
   * Cell 38 — the fresh-eyes round's finding 1: the sibling sweep's
   * spelling matcher missed the PACKAGE-RELATIVE dotted form
   * (`extends Top.Base`) of a NESTED sealed declaration — the plain
   * sibling was invisible to both sweeps and minted a false SHADOWED
   * (javac: "sealed, non-sealed or final modifiers expected"; the
   * probes27 receipt). The third spelling (dropPackagePrefix of the
   * dotted form) closes the asymmetry with the item-14 entry
   * matcher.
   */
  @Test
  void packageRelativeSiblingSpellingIsVisible() throws IOException {
    // (1) the flip: a PLAIN sibling using the package-relative
    // spelling of a NESTED sealed declaration — pre-fix SHADOWED
    // (the false DEFINITE), post-fix UNPROVABLE.
    Path root = root("sibling-package-relative-spelling");
    write(root, "demo/Top.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") class Top {\n"
            + "  public sealed static class Base {\n"
            + "    public @interface Path"
            + " { String value() default \"\"; }\n"
            + "  }\n"
            + "  public static final class Usage extends Base {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n"
            + "class S extends Top.Base {}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("sibling-package-relative-spelling", root,
            "demo.Top$Usage", "Path").verdict(),
        "(1) a plain sibling naming the NESTED sealed Base by its"
            + " package-relative spelling is error-typed (the"
            + " probes27 receipt: \"sealed, non-sealed or final"
            + " modifiers expected\") — the third spelling makes it"
            + " visible to the sweep (pre-fix: neither the simple"
            + " name nor the FQN matches `Top.Base` and the walk"
            + " mints SHADOWED over the error-typed CU)");

    // (2) the modifier-carrying control: the LEGAL sibling keeps
    // its SHADOWED verdict.
    Path controlRoot = root("sibling-package-relative-final");
    write(controlRoot, "demo/Top.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") class Top {\n"
            + "  public sealed static class Base {\n"
            + "    public @interface Path"
            + " { String value() default \"\"; }\n"
            + "  }\n"
            + "  public static final class Usage extends Base {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n"
            + "final class S extends Top.Base {}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("sibling-package-relative-final", controlRoot,
            "demo.Top$Usage", "Path").verdict(),
        "(2) the modifier-carrying control: the LEGAL sibling keeps"
            + " its SHADOWED verdict (an over-broad third spelling"
            + " fails this arm)");
  }

  /**
   * Cell 39 — the fresh-eyes round's finding 2: the back-edge kind
   * gate must validate EVERY resolved name on the superclass's
   * extends clause, not only the occurrence-named one —
   * `interface Base extends Usage, ClassX` (an imported CLASS in the
   * tail) is javac "interface expected here" even though the
   * occurrence-named Usage resolves kind-compatibly elsewhere (the
   * probes28 receipt).
   */
  @Test
  void backEdgeClauseTailKindChecked() throws IOException {
    Path root = root("back-edge-tail-kind");
    write(root, "imp/Usage.java",
        "package imp;\n"
            + "public interface Usage {}\n");
    write(root, "imp/ClassX.java",
        "package imp;\n"
            + "public class ClassX {}\n");
    write(root, "demo/Top.java",
        "package demo;\n"
            + "import imp.Usage;\n"
            + "import imp.ClassX;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") class Top {\n"
            + "  interface Usage extends Base {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n"
            + "interface Base extends Usage, ClassX {\n"
            + "  @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("back-edge-tail-kind", root, "demo.Top$Usage", "Path")
            .verdict(),
        "(1) the CLASS tail name on the interface Base's extends"
            + " clause is error-typed (the probes28 receipt:"
            + " \"interface expected here\") — the clause-tail kind"
            + " check rejects the whole edge (pre-fix: only the"
            + " occurrence-named Usage is kind-checked, the"
            + " identity-different hit clears the cycle, and the"
            + " walk mints SHADOWED over the error-typed CU)");

    // (2) the SAME-CU class tail (the round-7 #4994754629 gate): the
    // tail resolves through the kind-guard-FREE consult and the kind
    // is checked here — pre-fix the rung's kind guard abstained the
    // resolution, backEdgeResolution read the abstention as absence,
    // and the imported interface Usage cleared the cycle over the
    // error-typed CU.
    Path sameCuTailRoot = root("back-edge-tail-kind-same-cu");
    write(sameCuTailRoot, "imp/Usage.java",
        "package imp;\n"
            + "public interface Usage {}\n");
    write(sameCuTailRoot, "demo/Top.java",
        "package demo;\n"
            + "import imp.Usage;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") class Top {\n"
            + "  interface Usage extends Base {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public default String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n"
            + "interface Base extends Usage, ClassX {\n"
            + "  @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "class ClassX {}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("back-edge-tail-kind-same-cu", sameCuTailRoot,
            "demo.Top$Usage", "Path").verdict(),
        "(2) the SAME-CU class tail is error-typed the same way (the"
            + " probes30 P8 receipt: \"interface expected here\" at"
            + " ClassX) — the kind-guard abstention must not read as"
            + " the classpath shape (pre-fix: the abstention became"
            + " null, the tail was skipped, and the imported"
            + " interface Usage cleared the cycle over the"
            + " error-typed CU)");
  }

  /**
   * Cell 40 — the #365 round-6 gate (the bot's #4994445953): a
   * RECORD/ENUM permits entry whose header reads `extends` over a
   * CLASS superclass is javac PARSE-ILLEGAL — a record or enum
   * cannot declare a superclass at all ("'{' expected", the
   * R351-3ctl receipts for BOTH kinds) — so the entry's kind-paired
   * supertype read must reject it. VERIFIED-NO-REPRODUCE receipt on
   * the pre-fix tree: this cell ran GREEN against ec33f473 (the
   * pre-fix entrySupertypeNamesHeader DID fall through to the class
   * `extends` read and admit the header, but the entry's edge check
   * abstained one gate deeper — the rung's extends-specific kind
   * gate, compatibleSuperclassKind("record","class") is false — so
   * the whole list rejected and the verdict stayed UNPROVABLE; no
   * false DEFINITE materializes). The header gate is therefore the
   * kind-paired closure the finding requested, not the sole
   * preventer; this cell PINS the fail-closed behavior across BOTH
   * gates so a regression in either fails here. The cross-file
   * record-IMPLEMENTS control (the legal record shape, R351-3r)
   * keeps its SHADOWED verdict.
   */
  @Test
  void recordOrEnumExtendsHeaderRejectsPermitsEntry() throws IOException {
    // (1) the flip: a cross-file RECORD entry reading `extends` over
    // the sealed CLASS Base — pre-fix SHADOWED (the false DEFINITE),
    // post-fix UNPROVABLE.
    Path recordRoot = root("permits-record-extends");
    write(recordRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public final class Usage"
            + " extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base permits Usage, Other {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(recordRoot, "demo/Other.java",
        "package demo;\n"
            + "record Other() extends Base {\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("permits-record-extends", recordRoot, "demo.Usage", "Path")
            .verdict(),
        "(1) a RECORD permits entry whose header reads `extends` over"
            + " the sealed CLASS Base is parse-illegal (the R351-3ctl"
            + " receipt: \"'{' expected\" — a record cannot declare a"
            + " superclass) — the record arm requires an interface"
            + " superclass read through `implements`, so the"
            + " error-typed entry rejects the list (the pre-fix tree"
            + " also abstained here — one gate deeper, via the rung's"
            + " extends-specific kind gate; this cell pins both)");

    // (2) the sibling KIND: an ENUM entry with the same `extends`
    // header — same parse illegality, same rejection.
    Path enumRoot = root("permits-enum-extends");
    write(enumRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public final class Usage"
            + " extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base permits Usage, Other {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(enumRoot, "demo/Other.java",
        "package demo;\n"
            + "enum Other extends Base {\n"
            + "  A\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("permits-enum-extends", enumRoot, "demo.Usage", "Path")
            .verdict(),
        "(2) the sibling KIND: an ENUM header reading `extends` over"
            + " the sealed CLASS Base is parse-illegal the same way"
            + " (an enum cannot declare a superclass, the R351-3ctl-e"
            + " receipt) — the record and enum kinds share the"
            + " interface-only arm, so the error-typed entry rejects"
            + " the list (same pre-fix rung-kind-gate abstention; this"
            + " cell pins both gates for the enum kind too)");

    // (3) the control: a cross-file VALID record entry (implements
    // the sealed INTERFACE Base) keeps its SHADOWED verdict (the
    // R351-3r receipt: legal) — an over-broad record gate fails this
    // arm.
    Path controlRoot = root("permits-record-implements-cross-file");
    write(controlRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public non-sealed interface Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public default String h(String r) { return r; }\n"
            + "}\n"
            + "sealed interface Base permits Usage, Other {\n"
            + "  @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(controlRoot, "demo/Other.java",
        "package demo;\n"
            + "record Other() implements Base {\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("permits-record-implements-cross-file", controlRoot,
            "demo.Usage", "Path").verdict(),
        "(3) the cross-file VALID record entry implements the sealed"
            + " INTERFACE Base (the R351-3r receipt: legal) — the"
            + " implements read admits it and the member hit flows"
            + " (an over-broad record/enum gate fails this arm)");
  }

  /**
   * Cell 41 — the D5-1 family (CodeRabbit round 7, #4994754618): a
   * NON-SEALED occurrence's implements clause must validate EVERY
   * entry before a sealed superinterface satisfies the edge gate —
   * `implements I, ClassX` (a CLASS in the clause) is javac
   * "interface expected here" (the probes30 R351-R7-1/1b receipts,
   * order-independent) yet the pre-fix consult returned true on the
   * first sealed interface and minted SHADOWED over the error-typed
   * CU. The single-interface control (R351-R7-1c) compiles and keeps
   * SHADOWED; the sealed-first-then-unresolvable order (R351-R7-3)
   * fails CLOSED (javac "cannot find symbol" — the pre-fix early
   * return minted SHADOWED over that error too).
   */
  @Test
  void implementsClauseValidatesEveryEntry() throws IOException {
    // (1) the flip: sealed interface FIRST, class second — pre-fix
    // SHADOWED (the false DEFINITE), post-fix UNPROVABLE.
    Path mixedRoot = root("implements-clause-class-tail");
    write(mixedRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public non-sealed class Usage extends Base"
            + " implements I, ClassX {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "class ClassX {}\n"
            + "sealed interface I permits Usage {\n"
            + "  @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("implements-clause-class-tail", mixedRoot, "demo.Usage",
            "Path").verdict(),
        "(1) a CLASS in the implements clause is error-typed (the"
            + " R351-R7-1 receipt: \"interface expected here\" at"
            + " ClassX) — the whole-clause validation rejects the"
            + " disjunct (pre-fix: the first sealed interface"
            + " returned true before ClassX was consulted)");

    // (2) the order-independence arm: class FIRST — same rejection.
    Path reversedRoot = root("implements-clause-class-head");
    write(reversedRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public non-sealed class Usage extends Base"
            + " implements ClassX, I {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "class ClassX {}\n"
            + "sealed interface I permits Usage {\n"
            + "  @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("implements-clause-class-head", reversedRoot, "demo.Usage",
            "Path").verdict(),
        "(2) the ORDER-INDEPENDENCE arm (the R351-R7-1b receipt:"
            + " \"interface expected here\" at ClassX in the head"
            + " position) — a first-position kind check alone fails"
            + " this arm");

    // (3) the single-interface control: the legal shape keeps its
    // SHADOWED verdict (an over-broad clause gate fails this arm).
    Path controlRoot = root("implements-clause-single");
    write(controlRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public non-sealed class Usage extends Base"
            + " implements I {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "sealed interface I permits Usage {\n"
            + "  @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("implements-clause-single", controlRoot, "demo.Usage",
            "Path").verdict(),
        "(3) the single-interface control COMPILES (the R351-R7-1c"
            + " receipt) — the sealed superinterface satisfies the"
            + " non-sealed occurrence and Base.Path flows (an"
            + " over-broad clause gate fails this arm)");

    // (4) the sealed-first-then-unresolvable order: fails CLOSED.
    Path unresolvableRoot = root("implements-clause-unresolvable-tail");
    write(unresolvableRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public non-sealed class Usage extends Base"
            + " implements I, Missing {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "sealed interface I permits Usage {\n"
            + "  @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("implements-clause-unresolvable-tail", unresolvableRoot,
            "demo.Usage", "Path").verdict(),
        "(4) the sealed-FIRST-then-unresolvable order (the"
            + " R351-R7-3 receipt: javac \"cannot find symbol: class"
            + " Missing\") — an abstaining/unresolvable entry fails"
            + " CLOSED even after a sealed interface validated (the"
            + " pre-fix early return minted SHADOWED over the"
            + " error-typed CU; the classpath-shape over-decline is"
            + " the registered #264 T-1 residual family)");
  }

  /**
   * Cell 42 — the D5-2 family (CodeRabbit round 7, #4994754622): a
   * MATCHED permits-entry candidate that fails validation must
   * REJECT the entry, not fall through to a later match — with a
   * duplicate same-named top-level across files (javac "duplicate
   * class", the probes30 R351-R7-2 receipt) the pre-fix loop skipped
   * the invalid first match and admitted the second, minting
   * SHADOWED over an error-typed compilation. Candidate uniqueness:
   * a SECOND render-matching candidate rejects. The top-level/member
   * pair (the review's finding 2) is the receipted #264
   * member-shadow residual — pinned UNPROVABLE (fail-closed).
   */
  @Test
  void matchedInvalidEntryCandidateRejects() throws IOException {
    // (1) the flip: duplicate Other across files, the invalid one in
    // the occurrence file — pre-fix SHADOWED, post-fix UNPROVABLE.
    Path dupRoot = root("permits-duplicate-entry-candidate");
    write(dupRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public final class Usage"
            + " extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base permits Usage, Other {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "class Other {}\n");
    write(dupRoot, "demo/Other.java",
        "package demo;\n"
            + "final class Other extends Base {\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("permits-duplicate-entry-candidate", dupRoot,
            "demo.Usage", "Path").verdict(),
        "(1) the duplicate top-level Other is javac \"duplicate"
            + " class\" (the R351-R7-2 receipt) — the FIRST matched"
            + " candidate's rejection stands; the loop must not skip"
            + " it in favor of the valid second (pre-fix: the"
            + " occurrence-file invalid Other returned null, the"
            + " loop continued, and the cross-file valid Other"
            + " admitted the list)");

    // (2) the unique-valid control: a lone cross-file entry keeps
    // its SHADOWED verdict (an over-broad uniqueness gate fails
    // this arm).
    Path uniqueRoot = root("permits-unique-cross-file-entry");
    write(uniqueRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public final class Usage"
            + " extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base permits Usage, Other {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(uniqueRoot, "demo/Other.java",
        "package demo;\n"
            + "final class Other extends Base {\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("permits-unique-cross-file-entry", uniqueRoot,
            "demo.Usage", "Path").verdict(),
        "(2) the UNIQUE valid cross-file entry stays eligible — the"
            + " candidate uniqueness must not reject a lone match");

    // (3) the top-level/member pair pin (the #264 member-shadow
    // residual): the entry binds the MEMBER (JLS 6.4.1 — the
    // enclosing member shadows the same-package top-level; the
    // probes30 P7 receipt: COMPILES), but the two render matches are
    // not disambiguated; fail CLOSED.
    Path shadowRoot = root("permits-member-shadow-pair");
    write(shadowRoot, "demo/Top.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") class Top {\n"
            + "  static sealed class Base permits Usage, Other {\n"
            + "    public @interface Path"
            + " { String value() default \"\"; }\n"
            + "  }\n"
            + "  static final class Usage extends Base {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  }\n"
            + "  static final class Other extends Base {\n"
            + "  }\n"
            + "}\n");
    write(shadowRoot, "demo/Other.java",
        "package demo;\n"
            + "class Other {\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("permits-member-shadow-pair", shadowRoot,
            "demo.Top$Usage", "Path").verdict(),
        "(3) the top-level/member render pair is LEGAL javac (the"
            + " probes30 P7 receipt: the entry binds the enclosing"
            + " member Other, which shadows the same-package"
            + " top-level) but the two matches are not scope-resolved"
            + " — fail CLOSED (receipted on #264 as the"
            + " member-shadow residual; pre-fix the occurrence-file"
            + " member validated first and minted SHADOWED)");
  }

  /**
   * Cell 43 — the D5-3 family (CodeRabbit round 7, #4994754626): the
   * permits entry's supertype check resolves the MATCHED CLAUSE
   * TOKEN, never a synthesized simple name — a QUALIFIED token
   * (`extends demo.Base`, the R351-R7-3 receipt: COMPILES) names the
   * sealed top-level declaration even when an unrelated member
   * namesake exists (the pre-fix resolution of the synthesized
   * `Base` found Top.Base and rejected the valid entry). The
   * unqualified control keeps the member-binding rejection
   * (R351-R7-3b); the package-relative member spelling
   * (`extends Top.Base`, probes30 P4b) resolves through the same
   * two-form render walk. The literal-`$` sealed declaration is
   * receipted on #264: the WALK handles `extends Top$Usage`
   * (arm 4, the inferred-permits pin) but an EXPLICIT permits clause
   * over a literal-`$` sealed declaration over-declines the legal
   * list (arm 5, the pre-existing walk-side defect — probes30 P5
   * COMPILES — out of this round's entry-token scope, fail-closed).
   */
  @Test
  void qualifiedEntrySupertypeTokenResolves() throws IOException {
    // (1) the flip: the entry's QUALIFIED extends names the sealed
    // top-level — pre-fix UNPROVABLE (the over-decline), post-fix
    // SHADOWED.
    Path qualifiedRoot = root("permits-qualified-entry-supertype");
    write(qualifiedRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public final class Usage"
            + " extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base permits Usage, Top.Other {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(qualifiedRoot, "demo/Top.java",
        "package demo;\n"
            + "class Top {\n"
            + "  class Base {}\n"
            + "  static final class Other extends demo.Base {}\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("permits-qualified-entry-supertype", qualifiedRoot,
            "demo.Usage", "Path").verdict(),
        "(1) the QUALIFIED token `demo.Base` names the sealed"
            + " top-level declaration (the R351-R7-3 receipt:"
            + " COMPILES despite the unrelated member Top.Base) —"
            + " the two-form render walk resolves it and the"
            + " identity equals the sealed declaration (pre-fix:"
            + " the synthesized `Base` resolved to the NESTED"
            + " Top.Base and rejected the valid entry)");

    // (2) the unqualified control: `extends Base` binds the member —
    // the rejection stands.
    Path unqualifiedRoot = root("permits-unqualified-entry-supertype");
    write(unqualifiedRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public final class Usage"
            + " extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base permits Usage, Top.Other {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(unqualifiedRoot, "demo/Top.java",
        "package demo;\n"
            + "class Top {\n"
            + "  class Base {}\n"
            + "  static final class Other extends Base {}\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("permits-unqualified-entry-supertype", unqualifiedRoot,
            "demo.Usage", "Path").verdict(),
        "(2) the UNQUALIFIED `extends Base` binds the NESTED Top.Base"
            + " (the R351-R7-3b receipt: javac rejects the permits"
            + " clause) — the member-binding rejection is preserved"
            + " (an over-broad qualified path fails this arm)");

    // (3) the package-relative member spelling: the ENTRY's
    // `extends Top.Base` over the NESTED sealed Top.Base (the
    // occurrence stays same-CU unqualified — the walk-edge
    // qualified residual is out of this round's scope) — pre-fix
    // the header check rejected the spelling, post-fix the walk
    // resolves the member (the probes30 P4b receipt: COMPILES).
    Path packageRelativeRoot = root("permits-package-relative-supertype");
    write(packageRelativeRoot, "demo/Top.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") class Top {\n"
            + "  static sealed class Base permits Usage, Other {\n"
            + "    public @interface Path"
            + " { String value() default \"\"; }\n"
            + "  }\n"
            + "  static final class Usage extends Base {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n");
    write(packageRelativeRoot, "demo/Other.java",
        "package demo;\n"
            + "final class Other extends Top.Base {}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("permits-package-relative-supertype", packageRelativeRoot,
            "demo.Top$Usage", "Path").verdict(),
        "(3) the PACKAGE-RELATIVE spelling `Top.Base` names the"
            + " NESTED sealed member in the entry's clause (the"
            + " probes30 P4b receipt: COMPILES) — the third header"
            + " spelling admits it and the render walk resolves the"
            + " member identity (pre-fix: the header check matched"
            + " neither the simple nor the dotted spelling and"
            + " rejected the valid entry)");

    // (4) the INFERRED-permits literal-$ pin (see the assertion
    // message).
    Path dollarRoot = root("permits-dollar-spelling-supertype");
    write(dollarRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public final class Usage"
            + " extends Top$Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Top$Usage {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "final class Other extends Top$Usage {}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("permits-dollar-spelling-supertype", dollarRoot,
            "demo.Usage", "Path").verdict(),
        "(4) the INFERRED-permits literal-`$` pin: the walk resolves"
            + " `Usage extends Top$Usage` and the inferred sweep"
            + " admits the modifier-carrying sibling (the probes30"
            + " P5 receipt: COMPILES) — the walk-side health pin for"
            + " the literal-`$` family (an inferred-sweep regression"
            + " fails this arm)");

    // (5) the explicit-permits literal-$ residual pin (see the
    // assertion message).
    Path dottedRoot = root("permits-dotted-over-dollar-supertype");
    write(dottedRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public final class Usage"
            + " extends Top$Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Top$Usage permits Usage, Other {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    write(dottedRoot, "demo/Other.java",
        "package demo;\n"
            + "final class Other extends demo.Top.Usage {}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("permits-dotted-over-dollar-supertype", dottedRoot,
            "demo.Usage", "Path").verdict(),
        "(5) the EXPLICIT-permits literal-`$` residual pin (the"
            + " #264 register): an explicit `permits` clause over a"
            + " literal-`$` sealed declaration over-declines the"
            + " LEGAL list (the probes30 P5 receipt: COMPILES) —"
            + " the walk-side explicit-permits literal-`$` defect is"
            + " pre-existing and out of this round's entry-token"
            + " scope; the dotted-over-`$` spelling (probes30 P6:"
            + " javac rejects) is fail-closed under the same"
            + " residual");
  }

  /**
   * Cell 44 — the round-7 plan review's finding 1 (the D5-1 sibling
   * sweep, the same defect class at the naming-SIBLING site): a
   * sibling whose OWN supertype clause contains a RESOLVED class
   * where an interface is required is javac error-typed (a class
   * sibling `implements ClassX` and an interface sibling `extends
   * Base, ClassX` both draw "interface expected here", the probes30
   * P1/P2 receipts) — the pre-fix sweep applied only the modifier
   * predicate and minted SHADOWED over the error-typed CU. The
   * classpath shape (an UNRESOLVABLE implements name — legal javac
   * input beyond the declared universe) stays UNCHECKED — the
   * registered #264 sibling-side residual, pinned by arm 3.
   */
  @Test
  void namingSiblingClauseKindValidated() throws IOException {
    // (1) the class-sibling flip: implements names a RESOLVED class.
    Path classSiblingRoot = root("sibling-implements-class");
    write(classSiblingRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public final class Usage"
            + " extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "final class Other extends Base implements ClassX {\n"
            + "}\n"
            + "class ClassX {}\n"
            + "sealed class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("sibling-implements-class", classSiblingRoot,
            "demo.Usage", "Path").verdict(),
        "(1) the naming sibling's implements clause names a RESOLVED"
            + " CLASS (the probes30 P1 receipt: \"interface expected"
            + " here\" at ClassX) — the sibling-side kind check"
            + " rejects the sweep (pre-fix: the modifier gate passed"
            + " and the walk minted SHADOWED over the error-typed"
            + " CU)");

    // (2) the interface-sibling flip: the extends clause TAIL names
    // a RESOLVED class.
    Path ifaceSiblingRoot = root("sibling-extends-class-tail");
    write(ifaceSiblingRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\")"
            + " public non-sealed interface Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public default String h(String r) { return r; }\n"
            + "}\n"
            + "non-sealed interface Other extends Base, ClassX {\n"
            + "}\n"
            + "class ClassX {}\n"
            + "sealed interface Base {\n"
            + "  @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("sibling-extends-class-tail", ifaceSiblingRoot,
            "demo.Usage", "Path").verdict(),
        "(2) the interface sibling's extends TAIL names a RESOLVED"
            + " CLASS (the probes30 P2 receipt: \"interface expected"
            + " here\" at ClassX) — the same kind check rejects"
            + " (pre-fix: SHADOWED over the error-typed CU)");

    // (3) the classpath pin: an UNRESOLVABLE implements name stays
    // UNCHECKED — the sibling keeps its SHADOWED verdict.
    Path classpathRoot = root("sibling-implements-classpath");
    write(classpathRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public final class Usage"
            + " extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "final class Other extends Base implements Missing {\n"
            + "}\n"
            + "sealed class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("sibling-implements-classpath", classpathRoot,
            "demo.Usage", "Path").verdict(),
        "(3) the CLASSPATH pin: an unresolvable implements name may"
            + " be a legal classpath interface (javac input beyond"
            + " the declared universe) — the sibling-side check"
            + " ignores it and the legal-shape verdict stays"
            + " SHADOWED (the registered #264 sibling-side residual;"
            + " an over-broad fail-closed gate would over-decline"
            + " every `implements Serializable` sibling)");
  }

  /**
   * Cell 45 — #351 item 10 / B1: a FINAL class superclass is
   * error-typed (javac: "cannot inherit from final Base", the
   * R351-10 receipt) — the final modifier sits in the resolved
   * superclass's declaration prefix (the declarationPrefix + mask
   * discipline, mirroring superclassIsSealed), and the check applies
   * at every site that admits an occurrence superclass: the shared
   * walk/enclosing edge consult (edgeKindPermitsAdmit), the same-CU
   * rung tail, and the same-package resolution. Arm 1 is the RED flip
   * (pre-fix SHADOWED — the rung hit the final Base and its member
   * shadowed over an error-typed CU); arm 2 the plain control; arms
   * 3-4 the record/enum born-green regression pins (the kind gate
   * already rejects those pairings at every site — a final-check
   * regression would not move them, but the pins keep the kind gate's
   * rejection visible beside the new one).
   */
  @Test
  void finalSuperclassIsErrorTyped() throws IOException {
    // (1) RED: the final same-CU superclass — the extends is
    // error-typed; the pre-fix tree SHADOWEDs over it.
    Path finalRoot = root("final-superclass");
    write(finalRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "final class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("final-superclass", finalRoot, "demo.Usage", "Path").verdict(),
        "B1 (item 10): a final CLASS superclass is error-typed"
            + " (javac: 'cannot inherit from final Base', R351-10) —"
            + " the final modifier in the resolved superclass's"
            + " declaration prefix rejects at the walk edge and the"
            + " rung tail; never a member SHADOWED over the"
            + " error-typed CU");

    // (2) the plain control: the non-final Base keeps its member
    // SHADOWED (a boundary-overreach in the final scan would
    // over-decline this).
    Path plainRoot = root("final-superclass-plain");
    write(plainRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + BASE_MEMBER_PATH);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("final-superclass-plain", plainRoot, "demo.Usage", "Path")
            .verdict(),
        "the plain (non-final) superclass keeps the member SHADOWED —"
            + " the final check must not over-decline legal shapes");

    // (3) born-green record regression: a record superclass is
    // kind-rejected at every site (compatibleSuperclassKind
    // "record"/"class" — R351-3: a record cannot declare a
    // superclass).
    Path recordRoot = root("final-superclass-record");
    write(recordRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "record Base() {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("final-superclass-record", recordRoot, "demo.Usage", "Path")
            .verdict(),
        "a RECORD superclass is kind-rejected (born-green pin — the"
            + " implicit-final record never reaches the final check;"
            + " the kind gate rejects first)");

    // (4) born-green enum regression: an enum superclass is
    // kind-rejected likewise (R351-10: "enum types are not
    // extensible").
    Path enumRoot = root("final-superclass-enum");
    write(enumRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "enum Base {\n"
            + "  ONE;\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("final-superclass-enum", enumRoot, "demo.Usage", "Path")
            .verdict(),
        "an ENUM superclass is kind-rejected (born-green pin — the"
            + " implicit-final enum never reaches the final check;"
            + " the kind gate rejects first)");

    // (5) the comment-strip boundary probe: a `/* final */` comment
    // in the prefix never reads as the modifier (the
    // declarationPrefix chain strips comments — the D3-T8
    // discipline); the plain Base keeps its member SHADOWED.
    Path commentRoot = root("final-superclass-comment");
    write(commentRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "/* final */ class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("final-superclass-comment", commentRoot, "demo.Usage", "Path")
            .verdict(),
        "a `/* final */` comment in the prefix never reads as the"
            + " modifier (comments stripped) — the plain Base keeps"
            + " its member SHADOWED");

    // (6) the annotation-argument mask probe: `final` inside an
    // annotation argument never reads as the modifier.
    Path argRoot = root("final-superclass-arg");
    write(argRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "@SuppressWarnings(\"final\")\nclass Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("final-superclass-arg", argRoot, "demo.Usage", "Path").verdict(),
        "`final` inside an annotation argument is masked — never the"
            + " modifier; the plain Base keeps its member SHADOWED");

    // (7) the lookalike boundary probe: a type named `Final` beside
    // the plain Base — case-sensitivity and the identifier boundary
    // keep the final check off (the prefix window holds only Base's
    // own modifiers).
    Path lookalikeRoot = root("final-superclass-lookalike");
    write(lookalikeRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "class Final {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "class Base extends Final {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("final-superclass-lookalike", lookalikeRoot,
            "demo.Usage", "Path").verdict(),
        "a type named `Final` never trips the case-sensitive final"
            + " check — the plain Base keeps its member SHADOWED"
            + " (and Base's own extends Final composes: the"
            + " deeper-hierarchy arm keeps level-two unenumerable,"
            + " so the SHADOWED rides Base's direct member)");
  }

  /**
   * Cell 46 — #351 item 11 / B2: switch-group block scoping (JLS 6.3;
   * javac receipts R351-11 run under the pinned Temurin 17): a local
   * class declared in a colon-style switch group is in scope only
   * through the remainder of THAT group — its scope ends at the next
   * {@code case}/{@code default} label at the group's brace depth,
   * not at the switch's closing brace. Pre-fix,
   * {@code blockLocalShadowBetween} scoped the local to the whole
   * switch block: a LATER group's occurrence abstained where javac
   * binds the import (the RED arms — the ADAPTER-level resolution
   * channel is B2's observable: pre-fix abstain, post-fix the
   * other.Base hit; the LADDER verdict for a local-in-switch
   * occurrence is UNPROVABLE pre AND post — the local-class guard's
   * blanket degrade, probe-verified with a local-free fixture). The
   * arrow-form control pins that the colon rule must not fire there
   * (the arrow's braces are the innermost block — block semantics,
   * unchanged); the same-group controls pin that the cap must not
   * over-fire (nested-brace depth shielding, string-literal masking,
   * comment stripping).
   */
  @Test
  void switchGroupScopeEndsAtTheNextLabel() throws IOException {
    // (1) RED: the colon-form later group — javac binds the imported
    // other.Base (R351-11: the local is out of scope past `case 2:`).
    Path laterRoot = root("switch-later");
    write(laterRoot, "demo/Usage.java",
        "package demo;\n"
            + "import other.Base;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "public class Usage {\n"
            + "  void m(int k) {\n"
            + "    switch (k) {\n"
            + "      case 1:\n"
            + "        class Base { }\n"
            + "        break;\n"
            + "      case 2:\n"
            + "        class Later extends Base {\n"
            + "          @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "        }\n"
            + "        break;\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    write(laterRoot, "other/Base.java",
        "package other;\n"
            + "public class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals("other.Base",
        resolvedDeclaredName(scanner("switch-later", laterRoot),
            file("switch-later", laterRoot, "demo.Usage"),
            "demo.Usage$1Later", "Base"),
        "B2 (item 11): the case-2 occurrence is OUTSIDE the case-1"
            + " local's scope (JLS 6.3: the group ends at the next"
            + " label) — javac binds the imported other.Base (the"
            + " R351-11 receipt); the pre-fix tree abstained over the"
            + " switch block's whole span. SEAM-CHANNEL RECEIPT"
            + " (probe-verified): the ladder verdict for a"
            + " local-in-switch occurrence is UNPROVABLE pre AND post"
            + " (the local-class guard's blanket degrade, with or"
            + " without the band) — the adapter-level resolution is"
            + " B2's discriminating channel");

    // (2) the in-scope control: a SAME-group occurrence still sees the
    // local (the cap never fires inside the declaring group).
    Path sameRoot = root("switch-same");
    write(sameRoot, "demo/Usage.java",
        "package demo;\n"
            + "import other.Base;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "public class Usage {\n"
            + "  void m(int k) {\n"
            + "    switch (k) {\n"
            + "      case 1:\n"
            + "        class Base { }\n"
            + "        class Same extends Base {\n"
            + "          @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "        }\n"
            + "        break;\n"
            + "      case 2:\n"
            + "        break;\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    write(sameRoot, "other/Base.java",
        "package other;\n"
            + "public class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("switch-same", sameRoot, "demo.Usage$1Same", "Path")
            .verdict(),
        "the same-group occurrence stays IN the local's scope — the"
            + " band abstains (javac binds demo.Usage$1Base, a"
            + " member-free local ⇒ the hierarchy is unenumerable)");
    Assertions.assertTrue(
        abstains(sameRoot, "demo.Usage", "demo.Usage$1Same", "Base"),
        "the in-scope control: the same-group occurrence abstains"
            + " (the local wins, pre and post)");

    // (3) the arrow-form control: the arrow's braces ARE the local's
    // block — a later arrow-group occurrence was never in scope and
    // stays import-bound (the colon rule must not fire).
    Path arrowRoot = root("switch-arrow");
    write(arrowRoot, "demo/Usage.java",
        "package demo;\n"
            + "import other.Base;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "public class Usage {\n"
            + "  void m(int k) {\n"
            + "    switch (k) {\n"
            + "      case 1 -> {\n"
            + "        class Base { }\n"
            + "      }\n"
            + "      case 2 -> {\n"
            + "        class Arrow extends Base {\n"
            + "          @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "        }\n"
            + "      }\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    write(arrowRoot, "other/Base.java",
        "package other;\n"
            + "public class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals("other.Base",
        resolvedDeclaredName(scanner("switch-arrow", arrowRoot),
            file("switch-arrow", arrowRoot, "demo.Usage"),
            "demo.Usage$1Arrow", "Base"),
        "the arrow-form control: the case-2 group's block is its own"
            + " braces — the local was never in scope there and the"
            + " import binds (pre-existing block semantics, unchanged"
            + " by the colon-form cap)");

    // (4) RED: `default:` after the local caps the scope exactly as a
    // case label does.
    Path defaultLaterRoot = root("switch-default-later");
    write(defaultLaterRoot, "demo/Usage.java",
        "package demo;\n"
            + "import other.Base;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "public class Usage {\n"
            + "  void m(int k) {\n"
            + "    switch (k) {\n"
            + "      case 1:\n"
            + "        class Base { }\n"
            + "        break;\n"
            + "      default:\n"
            + "        class DefLater extends Base {\n"
            + "          @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "        }\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    write(defaultLaterRoot, "other/Base.java",
        "package other;\n"
            + "public class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals("other.Base",
        resolvedDeclaredName(scanner("switch-default-later", defaultLaterRoot),
            file("switch-default-later", defaultLaterRoot, "demo.Usage"),
            "demo.Usage$1DefLater", "Base"),
        "`default:` caps the scope exactly as a case label does — the"
            + " default-group occurrence is import-bound");

    // (5) RED: a label ADJACENT to the declaration (no break) still
    // caps.
    Path adjacentRoot = root("switch-adjacent");
    write(adjacentRoot, "demo/Usage.java",
        "package demo;\n"
            + "import other.Base;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "public class Usage {\n"
            + "  void m(int k) {\n"
            + "    switch (k) {\n"
            + "      case 1:\n"
            + "        class Base { }\n"
            + "      case 2:\n"
            + "        class Adj extends Base {\n"
            + "          @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "        }\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    write(adjacentRoot, "other/Base.java",
        "package other;\n"
            + "public class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals("other.Base",
        resolvedDeclaredName(scanner("switch-adjacent", adjacentRoot),
            file("switch-adjacent", adjacentRoot, "demo.Usage"),
            "demo.Usage$1Adj", "Base"),
        "the adjacent `case 2:` label (no break between) caps the"
            + " local's scope — the occurrence is import-bound");

    // (6) the depth-shielding control: an inner switch's `case` token
    // sits at depth 1 inside the group and must NEVER cap.
    Path shieldRoot = root("switch-shield");
    write(shieldRoot, "demo/Usage.java",
        "package demo;\n"
            + "public class Usage {\n"
            + "  void m(int k) {\n"
            + "    switch (k) {\n"
            + "      case 1:\n"
            + "        class Base { }\n"
            + "        {\n"
            + "          switch (k) { case 9: break; }\n"
            + "        }\n"
            + "        class Shielded extends Base { }\n"
            + "        break;\n"
            + "      case 2:\n"
            + "        break;\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    Assertions.assertTrue(
        abstains(shieldRoot, "demo.Usage", "demo.Usage$1Shielded", "Base"),
        "the nested switch's `case 9` is at brace depth 1 — it never"
            + " caps; the same-group occurrence stays in the local's"
            + " scope and abstains");

    // (7) the literal-masking control: a `case`-looking STRING in the
    // group never caps.
    Path literalRoot = root("switch-literal");
    write(literalRoot, "demo/Usage.java",
        "package demo;\n"
            + "public class Usage {\n"
            + "  void m(int k) {\n"
            + "    switch (k) {\n"
            + "      case 1:\n"
            + "        class Base { }\n"
            + "        String s = \"case 9:\";\n"
            + "        class LitLater extends Base { }\n"
            + "        break;\n"
            + "      case 2:\n"
            + "        break;\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    Assertions.assertTrue(
        abstains(literalRoot, "demo.Usage", "demo.Usage$1LitLater", "Base"),
        "a `case` token inside a string literal is masked — never a"
            + " label; the same-group occurrence stays in scope");

    // (8) the comment-stripping control: a `case`-looking COMMENT in
    // the group never caps (the mask chain strips comments).
    Path commentRoot = root("switch-comment");
    write(commentRoot, "demo/Usage.java",
        "package demo;\n"
            + "public class Usage {\n"
            + "  void m(int k) {\n"
            + "    switch (k) {\n"
            + "      case 1:\n"
            + "        class Base { }\n"
            + "        // case 9:\n"
            + "        class ComLater extends Base { }\n"
            + "        break;\n"
            + "      case 2:\n"
            + "        break;\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    Assertions.assertTrue(
        abstains(commentRoot, "demo.Usage", "demo.Usage$1ComLater", "Base"),
        "a `case` token inside a comment is stripped — never a label;"
            + " the same-group occurrence stays in scope");
  }

  /**
   * Cell 47 — #351 item 12 / B3: the cyclic-pair guard before the
   * enclosing member hit. The walk edge already applies
   * {@code cyclicPairWithOccurrence} before its member consult (the
   * 4-before-4b order, the r6-1 receipt); the ENCLOSING edge
   * ({@code enclosingInheritedScopeType}) did not — a Top { Outer
   * extends Usage; Usage extends Outer } cycle is error-typed
   * ("cyclic inheritance involving Top.Outer", the R351-12 receipt),
   * yet the pre-fix enclosing consult resolved the cyclic superclass
   * and FABRICATED the inherited-member hit in the adapter channel
   * (a false DEFINITE binding for a level enclosed by Outer). Post-fix
   * the guard runs after the superclass resolution and BEFORE
   * {@code edgeKindPermitsAdmit} and the member consult (mirroring
   * the walk edge's 539→549 order). Arms 1-2 are the born-green SEAM
   * regression pins (the walk-edge guard already abstains the direct
   * pair there — probe-verified pre-fix); arms 3-4 are the
   * adapter-channel RED flip and its acyclic control.
   */
  @Test
  void enclosingEdgeCyclicGuardPrecedesTheMemberHit() throws IOException {
    // (1) born-green seam pin: the direct cyclic pair — the walk-edge
    // guard already abstains (the interleaved consult's inherited(i)
    // runs levelInheritedVerdict with the guard).
    Path cyclicRoot = root("enclosing-cyclic");
    write(cyclicRoot, "demo/Top.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "class Top {\n"
            + "  class Outer extends Usage {\n"
            + "    class Deep {\n"
            + "      @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "    }\n"
            + "  }\n"
            + "  class Usage extends Outer {\n"
            + "    public @interface Path { String value() default \"\"; }\n"
            + "  }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("enclosing-cyclic", cyclicRoot, "demo.Top$Outer$Deep", "Path")
            .verdict(),
        "the cyclic Top{Outer extends Usage; Usage extends Outer} pair"
            + " is error-typed (R351-12) — the walk-edge guard already"
            + " abstains the direct pair at the seam (born-green pin)");

    // (2) the acyclic control: Usage does NOT extend back — the
    // inherited member through Outer is javac-legal and stays
    // SHADOWED (an over-broad guard would over-decline it).
    Path acyclicRoot = root("enclosing-acyclic");
    write(acyclicRoot, "demo/Top.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "class Top {\n"
            + "  class Outer extends Usage {\n"
            + "    class Deep {\n"
            + "      @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "    }\n"
            + "  }\n"
            + "  class Usage {\n"
            + "    public @interface Path { String value() default \"\"; }\n"
            + "  }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("enclosing-acyclic", acyclicRoot, "demo.Top$Outer$Deep",
            "Path").verdict(),
        "the acyclic control: Usage's member Path is legally inherited"
            + " into Outer's scope — Deep's occurrence stays SHADOWED"
            + " (the guard must not over-decline legal hierarchies)");

    // (3) RED (adapter channel): the enclosing consult for Deep (an
    // enclosing level Outer whose superclass is CYCLIC) resolves
    // Usage over the cycle and fabricates the member hit —
    // demo.Top$Usage$M over "cyclic inheritance involving Top.Outer".
    Path adapterCyclicRoot = root("enclosing-cyclic-adapter");
    write(adapterCyclicRoot, "demo/Top.java",
        "package demo;\n"
            + "class Top {\n"
            + "  class Outer extends Usage {\n"
            + "    class Deep {\n"
            + "    }\n"
            + "  }\n"
            + "  class Usage extends Outer {\n"
            + "    class M {\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    Assertions.assertTrue(
        abstains(adapterCyclicRoot, "demo.Top", "demo.Top$Outer$Deep", "M"),
        "B3 (item 12): the enclosing-edge consult for Deep resolves"
            + " the CYCLIC superclass (Usage extends Outer, R351-12)"
            + " and must ABSTAIN before the member hit — the pre-fix"
            + " tree fabricated the demo.Top$Usage$M binding over the"
            + " error-typed cycle (a false DEFINITE)");

    // (4) the adapter-channel acyclic control: without the
    // back-edge the inherited member resolves — the guard must not
    // over-decline it.
    Path adapterAcyclicRoot = root("enclosing-acyclic-adapter");
    write(adapterAcyclicRoot, "demo/Top.java",
        "package demo;\n"
            + "class Top {\n"
            + "  class Outer extends Usage {\n"
            + "    class Deep {\n"
            + "    }\n"
            + "  }\n"
            + "  class Usage {\n"
            + "    class M {\n"
            + "    }\n"
            + "  }\n"
            + "}\n");
    Assertions.assertEquals("demo.Top$Usage$M",
        resolvedDeclaredName(
            scanner("enclosing-acyclic-adapter", adapterAcyclicRoot),
            file("enclosing-acyclic-adapter", adapterAcyclicRoot,
                "demo.Top"),
            "demo.Top$Outer$Deep", "M"),
        "the acyclic control: the inherited member"
            + " demo.Top$Usage$M resolves through Outer's legal"
            + " superclass into Deep's enclosing scope — the guard"
            + " must not over-decline it");
  }

  /**
   * Cell 48 — the CodeRabbit round-2 finding on PR #381: the
   * enclosing-edge deeper-hierarchy fallback read the resolved
   * parent's header for LITERAL `extends` — an escaped spelling
   * (`\u0065xtends`, JLS 3.3) read as CLEAR, the consult returned
   * noneOf, and the outward rung selected the same-package top-level
   * namesake (the false binding — the walk edge already read the
   * parsed clause presence since round 1). The enclosing edge now
   * reads the same parsed presence ({@code deeperHierarchyAbstains})
   * and the escaped further hierarchy abstains.
   */
  @Test
  void escapedEnclosingDeeperHierarchyAbstains() throws IOException {
    // (1) the discriminator: Usage's further hierarchy is spelled with
    // the escaped keyword — the literal fallback missed it and the
    // resolution fell to the top-level namesake demo.M (a false
    // binding over an unenumerable inherited set); the parsed read
    // abstains.
    Path escapedRoot = root("enclosing-escaped-deeper");
    write(escapedRoot, "demo/Top.java",
        "package demo;\n"
            + "class Top {\n"
            + "  class Outer extends Usage {\n"
            + "    class Deep {\n"
            + "    }\n"
            + "  }\n"
            + "  class Usage \\u0065xtends Far {\n"
            + "  }\n"
            + "}\n"
            + "class Far {\n"
            + "  class M {\n"
            + "  }\n"
            + "}\n"
            + "class M {\n"
            + "}\n");
    Assertions.assertTrue(
        abstains(escapedRoot, "demo.Top", "demo.Top$Outer$Deep", "M"),
        "an escaped extends in the enclosing parent still declares a"
            + " further hierarchy — the unenumerable inherited set"
            + " abstains, never the outward namesake win (pre-fix:"
            + " the literal fallback missed it and demo.M was"
            + " selected)");

    // (2) the plain-spelling control: the literal fallback catches it
    // — abstains pre-fix and post-fix alike (the discriminator is the
    // escape, not the shape).
    Path plainRoot = root("enclosing-plain-deeper");
    write(plainRoot, "demo/Top.java",
        "package demo;\n"
            + "class Top {\n"
            + "  class Outer extends Usage {\n"
            + "    class Deep {\n"
            + "    }\n"
            + "  }\n"
            + "  class Usage extends Far {\n"
            + "  }\n"
            + "}\n"
            + "class Far {\n"
            + "  class M {\n"
            + "  }\n"
            + "}\n"
            + "class M {\n"
            + "}\n");
    Assertions.assertTrue(
        abstains(plainRoot, "demo.Top", "demo.Top$Outer$Deep", "M"),
        "the plain-spelling control: the deeper-hierarchy fallback"
            + " abstains through either reader");
  }

  /**
   * Cell 48 — #351 item 16 / B5: the compact-file depth-zero shape
   * (a PRE-FIX FALSE DEFINITE). An implicit-class member at brace
   * depth 0 passes every top-level filter ({@code isLocalType}
   * returns false there — the depth-&gt;0 gate), so the WBU scans
   * that count top-level declarations across files counted it as a
   * same-package "top-level" Base — but a compact unit's members
   * have NO simple-name standing in sibling compilation units
   * (JEP 512; the i16c receipt: "cannot find symbol"). The sweep
   * wires {@code CompactSourceFileDetection.isCompactUnit} into every
   * WBU cross-file scan: the namesake/same-package family, the
   * binary-collision scan, the dotted resolution, the permits-entry
   * sources, and the qualified-token identity. Arm 1 is the RED flip
   * (pre-fix the same-package consult HIT the compact member and the
   * walk PROVEN'd a fabricated hierarchy over it); arm 2 the same-CU
   * control (the member stays the only same-CU Base — the i16-sameCU
   * javac receipt: the exclusion is CROSS-FILE only). Both arms run
   * under the release-25 context (compact units are a Java-25
   * feature; the cell-22 builder pattern). PROBE CENSUS (the
   * pre-push fresh-eyes round, run with each gate individually
   * disabled via a scratch flag-gate): the SAME-PACKAGE gate is
   * PINNED by arm 1 (reds exactly arm 1 when disabled); the
   * crossCuBinaryCollision, permitsEntrySources,
   * qualifiedSupertypeIdentity, and resolveDotted gates are
   * DEFENSE-IN-DEPTH (51/51 green with each individually disabled;
   * arm 3 abstains through the prefix-UNKNOWN path: the implicit
   * class X has no textual declaration, so the static import's
   * prefix cannot resolve at all).
   */
  @Test
  void compactFileMemberNeverResolvesAcrossFiles() throws Exception {
    // (1) RED: the unnamed-package pair — the compact X.java member
    // beside an unnamed-package Usage.java. javac: "cannot find
    // symbol" (i16c) — no binding exists; the pre-fix tree resolved
    // X$Base and PROVEN'd over it.
    Path pairRoot = root("compact-pair");
    write(pairRoot, "X.java",
        "void main() {}\n"
            + "class Base { }\n");
    write(pairRoot, "Usage.java",
        "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SourceMetadataScanner pairScanner = release25Scanner(
        "compact-pair", pairRoot);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        WildcardBindingResolution.adjudicate(
            new WildcardBindingResolution.Site(pairScanner,
                pairScanner.sourceFile("Usage").orElseThrow(), "Usage",
                pairScanner.sourceFile("Usage").orElseThrow().source(),
                false, false, null),
            "Path", registryCanonicals("Path")).verdict(),
        "B5 (item 16): a compact unit's depth-zero member has no"
            + " package-level standing (JEP 512; i16c: 'cannot find"
            + " symbol') — the same-package consult must NOT resolve"
            + " it; the unresolvable superclass abstains the walk"
            + " (the pre-fix tree hit X$Base and PROVEN'd a"
            + " fabricated hierarchy)");

    // (2) the same-CU control: ONE compact unit holding main, the
    // member Base, and the Usage — the member is the only same-CU
    // Base and STAYS the hit (the i16-sameCU receipt: the exclusion
    // is cross-file only).
    Path sameCuRoot = root("compact-samecu");
    write(sameCuRoot, "X.java",
        "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "void main() {}\n"
            + "class Base { }\n"
            + "@jakarta.ws.rs.Path(\"/api\") class Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n");
    SourceMetadataScanner sameCuScanner = release25Scanner(
        "compact-samecu", sameCuRoot);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.PROVEN_CANONICAL,
        WildcardBindingResolution.adjudicate(
            new WildcardBindingResolution.Site(sameCuScanner,
                sameCuScanner.sourceFile("X").orElseThrow(), "X$Usage",
                sameCuScanner.sourceFile("X").orElseThrow().source(),
                false, false, null),
            "Path", registryCanonicals("Path")).verdict(),
        "the same-CU control: the compact unit's OWN member Base is"
            + " the same-CU superclass (i16-sameCU compiles) — the"
            + " exclusion never fires same-file; the member-free"
            + " hierarchy clears and the arm's PROVEN stands");

    // (3) the PACKAGE-UNFILTERED dotted arm (round-1 F11): a PACKAGED
    // observer static-importing the compact member's dotted render —
    // javac cannot resolve X.Base at all (the compact member has no
    // canonical standing, JEP 512); the consult ABSTAINS through the
    // prefix-UNKNOWN path (the implicit class X has no textual
    // declaration — no prefix to resolve). PROBE CENSUS (run, each
    // gate individually disabled): this arm does NOT pin the
    // resolveDotted compact gate (51/51 with it disabled) — the gate
    // is defense-in-depth; only the SAME-PACKAGE gate is pinned
    // (arm 1 reds when it is disabled).
    Path dottedRoot = root("compact-dotted");
    write(dottedRoot, "X.java",
        "void main() {}\n"
            + "class Base { }\n");
    write(dottedRoot, "demo/Usage.java",
        "package demo;\n"
            + "import static X.Base;\n"
            + "public class Usage extends Base {\n"
            + "}\n");
    SourceMetadataScanner dottedScanner = release25Scanner(
        "compact-dotted", dottedRoot);
    Assertions.assertTrue(
        WildcardBindingUniverse.fullUniverseTypeFile(
            dottedScanner,
            dottedScanner.sourceFile("demo.Usage").orElseThrow(),
            "demo.Usage", "Base").abstain(),
        "the package-unfiltered dotted arm: `import static X.Base;`"
            + " cannot resolve (the compact member has no canonical"
            + " name, JEP 512 — javac: 'cannot find symbol') — the"
            + " static-import consult ABSTAINS through the"
            + " prefix-UNKNOWN path (the implicit class X has no"
            + " textual declaration); the resolveDotted compact gate"
            + " is defense-in-depth (probe census: unpinned)");
  }

  /**
   * Cell 49 — #351 item 17 / B6: the anonymous-body inherited-member
   * shadow (a PRE-FIX FALSE DEFINITE). An occurrence inside an
   * anonymous-class body has the INHERITED members of the anonymous
   * superclass in scope (JLS 6.4.1; the R351-17 receipt: the
   * final-top-level control compiles inside the body and fails
   * outside) — but its owner renders the {@code ANONYMOUS_OWNER}
   * marker. When the body DECLARES a type, the marker-keyed chain
   * matches it and the local-class guard already abstains (the
   * born-green pin, arm 4); when the body declares NOTHING (an
   * annotated method directly in the body — the RED shape), the
   * chain matches nothing, the walk collects no abstention, and the
   * arm PROVENs a fabricated canonical binding (WBR:601-605) where
   * javac binds the inherited Holder.Base member. The fix
   * short-circuits the walk on the marker: collect-abstain, skip —
   * the bit flows through {@code chain.abstained()} into
   * {@code clauseAbstained} and degrades the arm's PROVEN at
   * WBR:393-399, and (round-2 finding 1) never walks UNRELATED
   * anonymous bodies' levels. Arm 2 is the outside-body control;
   * arm 3 the RECEIPTED over-abstention residual (no member holder:
   * javac binds the import — the blanket abstain over-declines it;
   * safe direction, pinned visible).
   */
  @Test
  void anonymousBodyOccurrenceDegradesTheArmProven() throws IOException {
    // (1) RED: the annotation DIRECTLY in the anonymous body (the
    // declaring-free shape — the marker-keyed chain matches nothing)
    // — javac binds the inherited Holder.Base member Path
    // (R351-17); the pre-fix tree PROVEN'd the jakarta canonical.
    Path holderRoot = root("anonymous-holder");
    write(holderRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "class Holder {\n"
            + "  class Base {\n"
            + "    public @interface Path { String value() default \"\"; }\n"
            + "  }\n"
            + "}\n"
            + "public class Usage {\n"
            + "  Object o = new Holder() {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  };\n"
            + "}\n");
    SourceMetadataScanner holderScanner =
        scanner("anonymous-holder", holderRoot);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        WildcardBindingResolution.adjudicate(
            new WildcardBindingResolution.Site(holderScanner,
                holderScanner.sourceFile("demo.Holder").orElseThrow(),
                SourceMetadataScanner.ANONYMOUS_OWNER,
                holderScanner.sourceFile("demo.Holder").orElseThrow()
                    .source(),
                false, false, null),
            "Path", registryCanonicals("Path")).verdict(),
        "B6 (item 17): an occurrence directly in an anonymous-class"
            + " body carries the ANONYMOUS_OWNER marker — the walk"
            + " short-circuits collect-abstain and the arm's PROVEN"
            + " degrades (javac binds the INHERITED Holder.Base member"
            + " — R351-17, the final-top-level control compiles inside"
            + " the body and fails outside — never the jakarta"
            + " canonical; the pre-fix tree PROVEN'd the fabricated"
            + " binding over the empty marker-keyed chain)");

    // (2) the outside-body control: the SAME extends outside the
    // body binds the top-level Base (javac-legal) — the member
    // shadows and the verdict stays SHADOWED (the abstention is not
    // blanket over the file).
    Path outsideRoot = root("anonymous-outside");
    write(outsideRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "class Holder {\n"
            + "  class Base {\n"
            + "    public @interface Path { String value() default \"\"; }\n"
            + "  }\n"
            + "}\n"
            + "class Base {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "public class Usage {\n"
            + "  class U2 extends Base {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n");
    SourceMetadataScanner outsideScanner =
        scanner("anonymous-outside", outsideRoot);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        WildcardBindingResolution.adjudicate(
            new WildcardBindingResolution.Site(outsideScanner,
                outsideScanner.sourceFile("demo.Holder").orElseThrow(),
                "demo.Usage$U2",
                outsideScanner.sourceFile("demo.Holder").orElseThrow()
                    .source(),
                false, false, null),
            "Path", registryCanonicals("Path")).verdict(),
        "the outside-body control: the extends binds the TOP-LEVEL"
            + " demo.Base (javac-legal; the Holder member is out of"
            + " scope outside the body) — the member shadows and the"
            + " verdict stays SHADOWED, pre and post");

    // (3) the RECEIPTED over-abstention residual: a holder declaring
    // NO member Base — the body's inherited scope lacks the member,
    // so javac binds the jakarta import (PROVEN-correct); the
    // blanket marker abstain over-declines it to UNPROVABLE. Safe
    // direction; pinned visible (registered on #264).
    Path noMemberRoot = root("anonymous-no-member");
    write(noMemberRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "class Holder {\n"
            + "}\n"
            + "public class Usage {\n"
            + "  Object o = new Holder() {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  };\n"
            + "}\n");
    SourceMetadataScanner noMemberScanner =
        scanner("anonymous-no-member", noMemberRoot);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        WildcardBindingResolution.adjudicate(
            new WildcardBindingResolution.Site(noMemberScanner,
                noMemberScanner.sourceFile("demo.Holder").orElseThrow(),
                SourceMetadataScanner.ANONYMOUS_OWNER,
                noMemberScanner.sourceFile("demo.Holder").orElseThrow()
                    .source(),
                false, false, null),
            "Path", registryCanonicals("Path")).verdict(),
        "the no-member-holder RESIDUAL (receipted, #264): the body's"
            + " inherited scope lacks a Path member, so javac binds"
            + " the jakarta import (PROVEN-correct) — the blanket"
            + " marker abstain over-declines it to UNPROVABLE; the"
            + " safe direction, pinned visible");

    // (4) the born-green DECLARING pin: the body DECLARES a class —
    // the marker-keyed chain matches it and the local-class guard
    // already abstains (pre and post; the short-circuit only makes
    // the abstention unconditional).
    Path declaringRoot = root("anonymous-declaring");
    write(declaringRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "class Holder {\n"
            + "  class Base {\n"
            + "    public @interface Path { String value() default \"\"; }\n"
            + "  }\n"
            + "}\n"
            + "public class Usage {\n"
            + "  Object o = new Holder() {\n"
            + "    class U extends Base {\n"
            + "      @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "    }\n"
            + "  };\n"
            + "}\n");
    SourceMetadataScanner declaringScanner =
        scanner("anonymous-declaring", declaringRoot);
    // The nested-containment render receipt (the pre-push fresh-eyes
    // round): the annotation inside U (a type DECLARED in the
    // anonymous body) renders the MARKER through the scanner's own
    // computeContainingName — the nested shape cannot bypass the
    // short-circuit under a demo.Usage$1$U-style render.
    SourceMetadataScannerState.SourceFile declaringFile =
        declaringScanner.sourceFile("demo.Holder").orElseThrow();
    int annotationOffset = declaringFile.source().indexOf("@Path");
    Assertions.assertEquals(
        SourceMetadataScanner.ANONYMOUS_OWNER,
        SourceMetadataScannerTextLayer16.computeContainingName(
            declaringFile, annotationOffset).name(),
        "the nested-containment receipt: an occurrence inside a type"
            + " declared in the anonymous body renders the MARKER"
            + " (the anonymous range covers every offset inside it —"
            + " TextLayer16:82-91 fires before the declared-containment"
            + " branch), never a bypassing render");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        WildcardBindingResolution.adjudicate(
            new WildcardBindingResolution.Site(declaringScanner,
                declaringScanner.sourceFile("demo.Holder").orElseThrow(),
                SourceMetadataScanner.ANONYMOUS_OWNER,
                declaringScanner.sourceFile("demo.Holder").orElseThrow()
                    .source(),
                false, false, null),
            "Path", registryCanonicals("Path")).verdict(),
        "the declaring shape: the marker-keyed chain matches the"
            + " body-declared U and the local-class guard abstains"
            + " (born-green pin — the short-circuit makes the"
            + " abstention unconditional, never walking unrelated"
            + " bodies' levels)");
  }

  /**
   * Cell 50 — #351 item 19 / B8: the compact-unit block-local shadow
   * at the same-CU rung. In a compact unit
   * ({@code void main(){ class Base{} class Usage extends Base{} }
   * class Base{}}), the block-local Base is IN SCOPE at the
   * occurrence and shadows the implicit-class member (JLS 6.4.1; the
   * i19b receipt: compiles — the local wins; the no-local control
   * binds the member, i19c: "cannot inherit from final X.Base").
   * The local occurrence's chain is SIZE ONE (the implicit class has
   * no declaration), so the band guards — which need an enclosing
   * level — never run, and the pre-fix same-CU rung counted the
   * depth-zero member as the top-level match (the wrong selection).
   * The fix: before the rung's hit, a block-local of the spelling
   * whose immediately enclosing block still contains the occurrence
   * (the innermostEnclosingBlock discipline, generalized beyond the
   * band form; the B2 switch-group cap composes) ⇒ ABSTAIN. Arm 1 is
   * the RED flip (adapter channel); arm 2 the no-local control (the
   * member hit stands). Java-25 context (the cell-48 builder).
   */
  @Test
  void compactBlockLocalShadowAbstainsTheRungHit() throws Exception {
    // (1) RED: the block-local Base shadows the implicit-class
    // member — the rung must abstain, never bind X$Base.
    Path localRoot = root("compact-block-local");
    write(localRoot, "X.java",
        "void main() {\n"
            + "  class Base { }\n"
            + "  class Usage extends Base {\n"
            + "    public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n"
            + "class Base { }\n");
    SourceMetadataScanner localScanner =
        release25Scanner("compact-block-local", localRoot);
    Assertions.assertTrue(
        WildcardBindingUniverse.fullUniverseTypeFile(
            localScanner,
            localScanner.sourceFile("X").orElseThrow(),
            "X$1Usage", "Base").abstain(),
        "B8 (item 19): the block-local Base is IN SCOPE at the local"
            + " Usage's extends clause (JLS 6.4.1; i19b: compiles — the"
            + " local wins) — the size-one chain never reaches the"
            + " band guards, so the rung itself must abstain over the"
            + " in-scope block-local, never bind the depth-zero"
            + " member X$Base (the pre-fix wrong selection)");

    // (2) the no-local control: without the block-local, the member
    // is the same-CU superclass (i19c analog: javac binds X.Base) —
    // the rung's hit stands.
    Path noLocalRoot = root("compact-no-local");
    write(noLocalRoot, "X.java",
        "void main() {\n"
            + "  class Usage extends Base {\n"
            + "    public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n"
            + "class Base { }\n");
    SourceMetadataScanner noLocalScanner =
        release25Scanner("compact-no-local", noLocalRoot);
    Assertions.assertEquals("X$Base",
        resolvedDeclaredName(noLocalScanner,
            noLocalScanner.sourceFile("X").orElseThrow(),
            "X$1Usage", "Base"),
        "the no-local control: the implicit-class member X$Base is"
            + " the same-CU superclass (javac binds X.Base) — the"
            + " rung's hit stands, pre and post");
  }

  /** The release-25 scanner of the cell-22 builder pattern. */
  private SourceMetadataScanner release25Scanner(String id, Path sourceRoot)
      throws Exception {
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id(id)
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("wildcard-363-" + id)
        .javaRelease(25)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve(id + "/absent"))
        .selectedProfile("production")
        .analysisScope(AnalysisContext.Scope.PRODUCTION)
        .sourceRoot("src/main/java", sourceRoot,
            AnalysisContext.Scope.PRODUCTION, true)
        .dependencyClasspathRequired(false)
        .provenance(AnalysisContext.Provenance.forTesting())
        .frameworkMetadata(new AnalysisContext.FrameworkMetadata(
            "quarkus-rest-annotations", "source_annotations",
            AnalysisContext.MetadataStatus.OBSERVED, "src/main/java"));
    return new SourceMetadataScanner(builder.build());
  }

  /**
   * Cell 51 — #351 item 20 / B9: the literal-$ render collision. The
   * collision class: a local's {@code $}-ordinal render colliding
   * with a literal-{@code $} top-level name
   * ({@code class Top$1L} beside a local {@code L} in Top — the
   * R351-15 family; javac renames the local's binary, so the pair is
   * LEGAL, the round-6 probe). The retargeted readers themselves are
   * DEFENSE-IN-DEPTH (probe-verified behavior-identical on reachable
   * inputs: every caller null-checks the chain first). The seam arm
   * is the RED FLIP of the B9 AMBIGUOUS-bit fallback suppression:
   * the pre-fix post-loop fallback member consult
   * (memberTypeShadowsImportFor) is render-keyed and minted a
   * definite SHADOWED over the top-level Top$1L's member at a site
   * inside the unrelated local L (RED receipt, e698b5bb: expected
   * UNPROVABLE but was SHADOWED); with the AMBIGUOUS bit only the
   * render-keyed member lookup is suppressed (CodeRabbit round 1 on
   * #369: the explicit-import arm stays reachable so its PROVEN
   * degrades before the same-package rungs — the cross-file
   * namesake arm pins that precedence) and the render-independent
   * rungs answer.
   * The adapter arm pins the resolution ladder's own null-chain
   * abstention over the ambiguous occurrence level.
   */
  @Test
  void literalDollarRenderCollisionAbstainsEverywhere() throws IOException {
    Path root = root("render-collision");
    write(root, "demo/Top.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "class Top {\n"
            + "  void m() {\n"
            + "    class L extends Base {\n"
            + "      @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "    }\n"
            + "  }\n"
            + "}\n"
            + "class Top$1L {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "class Base {\n"
            + "}\n");
    // The seam channel: the ambiguous render ("demo.Top$1L" matches
    // BOTH the local L and the literal-$ top-level) collects the
    // abstention through the null-chain edge — pre and post.
    SourceMetadataScanner collisionScanner = scanner("render-collision",
        root);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        WildcardBindingResolution.adjudicate(
            new WildcardBindingResolution.Site(collisionScanner,
                collisionScanner.sourceFile("demo.Top").orElseThrow(),
                "demo.Top$1L",
                collisionScanner.sourceFile("demo.Top").orElseThrow()
                    .source(),
                false, false, null),
            "Path", registryCanonicals("Path")).verdict(),
        "the literal-$ render collision (R351-15 family, LEGAL Java —"
            + " javac renames the local's binary) is AMBIGUOUS: the"
            + " AMBIGUOUS bit suppresses the render-keyed fallback"
            + " member consult (the pre-fix wrong-declaration SHADOWED"
            + " over the unrelated top-level Top$1L's member — the"
            + " e698b5bb RED receipt) and the collected abstention"
            + " degrades the arm's PROVEN — never a definite over the"
            + " collision");
    // The adapter channel: resolving the local's extends spelling
    // also abstains over the ambiguous occurrence level.
    Assertions.assertTrue(
        abstains(root, "demo.Top", "demo.Top$1L", "Base"),
        "the adapter channel: the ambiguous occurrence level"
            + " abstains — never a first-match header's fabricated"
            + " clear over the collision");

    // The CROSS-FILE NAMESAKE regression arm (CodeRabbit round 1 on
    // #369, comment 4996330679): a separate same-package file
    // declaring demo.Path beside the EXPLICIT canonical import. The
    // ambiguous-owner suppression must skip ONLY the render-keyed
    // member lookup — the explicit-import arm still runs and its
    // PROVEN degrades through clauseAbstained to UNPROVABLE BEFORE
    // the same-package rung can mint a definite SHADOWED over the
    // import (JLS 6.4.1: a same-package type ranks BELOW a
    // single-type import — the pre-suppression tree answered
    // UNPROVABLE; the whole-call suppression answered SHADOWED, the
    // fabricated definite this arm pins).
    Path namesakeRoot = root("render-collision-namesake");
    write(namesakeRoot, "demo/Top.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "class Top {\n"
            + "  void m() {\n"
            + "    class L extends Base {\n"
            + "      @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "    }\n"
            + "  }\n"
            + "}\n"
            + "class Top$1L {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "class Base {\n"
            + "}\n");
    write(namesakeRoot, "demo/Path.java",
        "package demo;\n"
            + "public class Path {\n"
            + "}\n");
    SourceMetadataScanner namesakeScanner = scanner(
        "render-collision-namesake", namesakeRoot);
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        WildcardBindingResolution.adjudicate(
            new WildcardBindingResolution.Site(namesakeScanner,
                namesakeScanner.sourceFile("demo.Top").orElseThrow(),
                "demo.Top$1L",
                namesakeScanner.sourceFile("demo.Top").orElseThrow()
                    .source(),
                false, false, null),
            "Path", registryCanonicals("Path")).verdict(),
        "the cross-file namesake arm: the EXPLICIT canonical import's"
            + " tentative PROVEN degrades over the ambiguous owner"
            + " (UNPROVABLE, the pre-suppression answer) — the"
            + " same-package demo.Path namesake must NOT replace it"
            + " with a definite SHADOWED (JLS 6.4.1: same-package"
            + " types rank below single-type imports)");
  }

  /**
   * C4 — WildcardBindingUniverse.everyNamingSiblingAdmits: a sibling
   * that NAMES a {@code $}-named sealed declaration must not escape
   * the sibling sweep. The site derives {@code superSimpleName} from
   * {@code resolved.declaredName()}; a raw
   * {@code Math.max(lastIndexOf('$'), lastIndexOf('.'))} split
   * mis-segments {@code "A$B"} to {@code "B"} (declaredName=A$B,
   * superSimpleName=B, superDotted=A.B), so {@code siblingNamingKind}
   * returns NONE for a TRUE namer, the sibling silently escapes, and
   * {@code everyNamingSiblingAdmits} returns TRUE past a
   * NON-admitting namer. The end-to-end lane cannot discriminate this
   * site — the occurrence's own {@code extends A$B} spelling abstains
   * at the full-universe resolution boundary before the sealed gate
   * fires — so the cell pins the PREDICATE directly (the b8
   * predicate-precedent). The join-aware normalization
   * (JoinAwareSegmentation) makes the naming LEGAL and the sweep
   * REJECT — false. The sweep's ADMIT direction (a plain-named namer
   * that satisfies the predicate admits) is pinned by the permits
   * family's plain-shape cells (namingSiblingClauseKindValidated,
   * siblingResolvingElsewhereIsExcluded); this cell adds only the
   * $-name reject arm.
   */
  @Test
  void c4DollarSealedSiblingSweepRejectsNonAdmittingNamer()
      throws Exception {
    Path sourceRoot = root("c4-dollar-sealed");
    write(sourceRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public final class Usage"
            + " extends A$B {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET\n"
            + "  public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class A$B permits Usage {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "final class Rogue extends A$B { }\n");
    SourceMetadataScanner probeScanner = scanner("c4-dollar-sealed",
        sourceRoot);
    SourceMetadataScannerState.SourceFile file =
        probeScanner.files().stream()
            .filter(f -> f.typeName().equals("demo.Usage"))
            .findFirst().orElseThrow();
    // Premise pin: the CU is javac error-typed (the Rogue-without-permit
    // sealed violation beside the unresolved imports) — the sweep's
    // reject is the naming gate's, never a scan failure's.
    mirrorPremise(probeScanner.context).ifPresent(mirror ->
        Assertions.assertTrue(mirror.errorCodesFor(
                sourceRoot.resolve("demo/Usage.java").toAbsolutePath().normalize())
                .contains("compiler.err.cant.inherit.from.sealed"),
            "premise: javac rejects Rogue extends A$B without a permit;"
                + " codes: " + mirror.errorCodesFor(
                    sourceRoot.resolve("demo/Usage.java").toAbsolutePath()
                        .normalize())));
    SourceMetadataScannerState.TypeInfo dollarSealed =
        SourceMetadataScanner.typeDeclarations(file).stream()
            .filter(t -> t.name().equals("A$B")).findFirst().orElseThrow();
    WildcardBindingUniverse.ResolvedType resolved =
        new WildcardBindingUniverse.ResolvedType(file, "A$B",
            dollarSealed.start());
    java.lang.reflect.Method every =
        WildcardBindingUniverse.class.getDeclaredMethod(
            "everyNamingSiblingAdmits", SourceMetadataScanner.class,
            SourceMetadataScannerState.SourceFile.class, String.class,
            WildcardBindingUniverse.ResolvedType.class, java.util.Set.class,
            java.util.function.Predicate.class);
    every.setAccessible(true);
    Boolean admits = (Boolean) every.invoke(null, probeScanner, file,
        "demo.Usage", resolved, new java.util.HashSet<>(),
        (java.util.function.Predicate<SourceMetadataScannerState.TypeInfo>)
            type -> false);
    Assertions.assertFalse(admits,
        "a sibling naming the $-named sealed declaration is a NAMER —"
            + " the sweep must reject when it fails the admit"
            + " predicate, never let it silently escape (the raw split"
            + " yields superSimpleName=\"B\" and the sweep returns true"
            + " past Rogue extends A$B — the FAIL-OPEN)");
  }

  /**
   * C5 — WildcardBindingUniverse.siblingResolvesTo: the resolution
   * gate's OWN mis-segmentation is fail-CLOSED. With the mis-segmented
   * {@code superSimpleName "B"} the matched-clause-token extract finds
   * no token for a true namer ({@code Rogue extends A$B}) and the site
   * returns TRUE (keep-flipping, fail-closed) — the SAME answer the
   * correct segmentation produces (the token resolves to the sealed
   * declaration, a same-file same-start hit). The site is also
   * unreachable in the sweep loop without the everyNamingSiblingAdmits
   * naming gate (the escape at c4 gates first). Keep-behavior PIN,
   * expected PASS pre- and post-fix; the fail-closed direction is the
   * reason no RED cell exists for this site.
   */
  @Test
  void c5SiblingResolvesToKeepsFlippingOnDollarSealed() throws Exception {
    Path sourceRoot = root("c5-dollar-sealed");
    write(sourceRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public final class Usage"
            + " extends A$B {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET\n"
            + "  public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class A$B permits Usage {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "final class Rogue extends A$B { }\n");
    SourceMetadataScanner probeScanner = scanner("c5-dollar-sealed",
        sourceRoot);
    SourceMetadataScannerState.SourceFile file =
        probeScanner.files().stream()
            .filter(f -> f.typeName().equals("demo.Usage"))
            .findFirst().orElseThrow();
    // Premise pin: the same error-typed premise as the sweep cell —
    // the gate's keep-flipping answer is a verdict, never a crash's.
    mirrorPremise(probeScanner.context).ifPresent(mirror ->
        Assertions.assertTrue(mirror.errorCodesFor(
                sourceRoot.resolve("demo/Usage.java").toAbsolutePath().normalize())
                .contains("compiler.err.cant.inherit.from.sealed"),
            "premise: javac rejects the CU (the sealed violation);"
                + " codes: " + mirror.errorCodesFor(
                    sourceRoot.resolve("demo/Usage.java").toAbsolutePath()
                        .normalize())));
    SourceMetadataScannerState.TypeInfo dollarSealed =
        SourceMetadataScanner.typeDeclarations(file).stream()
            .filter(t -> t.name().equals("A$B")).findFirst().orElseThrow();
    SourceMetadataScannerState.TypeInfo rogue =
        SourceMetadataScanner.typeDeclarations(file).stream()
            .filter(t -> t.name().equals("Rogue")).findFirst().orElseThrow();
    WildcardBindingUniverse.ResolvedType resolved =
        new WildcardBindingUniverse.ResolvedType(file, "A$B",
            dollarSealed.start());
    java.lang.reflect.Method resolves =
        WildcardBindingUniverse.class.getDeclaredMethod(
            "siblingResolvesTo", SourceMetadataScanner.class,
            SourceMetadataScannerState.SourceFile.class,
            SourceMetadataScannerState.TypeInfo.class,
            WildcardBindingUniverse.ResolvedType.class, java.util.Set.class);
    resolves.setAccessible(true);
    Boolean keepsFlipping = (Boolean) resolves.invoke(null, probeScanner,
        file, rogue, resolved, new java.util.HashSet<>());
    Assertions.assertTrue(keepsFlipping,
        "the true namer's resolution gate keeps flipping (fail-closed)"
            + " under BOTH segmentations — pre-fix via the null-token"
            + " arm, post-fix via the resolved sealed-declaration hit");
  }

  /**
   * C6 — WildcardBindingUniverse.permitsEntryIdentity (KEPT RAW, see
   * the site comment): the permits-entry identity's mis-segmented
   * {@code superSimpleName}/{@code superDotted} spellings are DEFENDED
   * by the D5-3 declared-literal-{@code $} carry — the clause-token
   * match ({@code entryMatchedClauseToken}) and the facts-arm
   * validated-identity consult
   * ({@code permitsEntryMatchedTokenOfFacts}) both also receive the
   * RAW {@code declaredName "A$B"}, so the matched token routes to
   * the qualified-identity consult whose in-file head-shadow abstain
   * rejects the top-level target — UNPROVABLE. The permits
   * gate IS reachable for the $-sealed permitted-only shape, and the
   * MIS-SEGMENTED spellings are themselves part of the fail-closed
   * mechanism behind the pinned abstention — either join-aware arm
   * would flip arm (b) to SHADOWED, the plain
   * twin's answer, exactly the silent UNPROVABLE→SHADOWED flip this
   * pin forbids — the mutant receipt: making site 3 join-aware flips
   * this arm). Arm (a) is the non-permitted-Rogue error-typed CU
   * (premise-pinned); arm (b) is the permitted-only twin (no Rogue).
   * The plain-named shape's SHADOWED answer is pinned by the
   * permitted-sibling cells in the permits family, never here.
   */
  @Test
  void c6DollarSealedPermitsShapesAbstain() throws IOException {
    // (a) the non-permitted namer: javac errors the CU (both the
    // missing permit and the unresolved jakarta imports); the walk
    // abstains (UNPROVABLE) — the sealed gate is never reached
    // through the $-spelling resolution boundary.
    Path aRoot = root("c6-dollar-unpermitted");
    write(aRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public final class Usage"
            + " extends A$B {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET\n"
            + "  public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class A$B permits Usage {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "final class Rogue extends A$B { }\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("c6-dollar-unpermitted", aRoot, "demo.Usage", "Path").verdict(),
        "the $-spelled extends clause abstains at the resolution"
            + " boundary — the walk never reaches the permits-entry"
            + " identity site, and the error-typed CU abstains (the"
            + " safe direction)");
    // Premise pin (a): the Rogue-without-permit shape is a sealed
    // violation — the abstain guards a javac-rejected CU, never a
    // silent scan failure.
    mirrorPremise(scanner("c6-dollar-unpermitted", aRoot).context)
        .ifPresent(mirror ->
            Assertions.assertTrue(mirror.errorCodesFor(
                    aRoot.resolve("demo/Usage.java").toAbsolutePath().normalize())
                    .contains("compiler.err.cant.inherit.from.sealed"),
                "(a) premise: javac rejects Rogue extends A$B without a permit"
                    + " (the sealed violation); codes: "
                    + mirror.errorCodesFor(
                        aRoot.resolve("demo/Usage.java").toAbsolutePath()
                            .normalize())));

    // (b) the permitted-only twin (no Rogue): the raw spellings'
    // fail-closed entry rejection keeps the UNPROVABLE; the
    // join-aware arm would flip it to the plain twin's SHADOWED —
    // the mutant-verified discriminating arm.
    Path bRoot = root("c6-dollar-permitted");
    write(bRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public final class Usage"
            + " extends A$B {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET\n"
            + "  public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class A$B permits Usage {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("c6-dollar-permitted", bRoot, "demo.Usage", "Path").verdict(),
        "the permitted-only $-sealed shape abstains where the plain"
            + " twin resolves SHADOWED — the raw spellings' fail-closed"
            + " entry rejection keeps the abstain (over-abstention, the"
            + " safe direction; the join-aware GREEN must not silently"
            + " flip this to a definite — the mutant-verified"
            + " discrimination)");
  }

  /**
   * C7 — WildcardBindingUniverse.cyclicPairWithOccurrence (the
   * END-TO-END FAIL-OPEN arm): the cyclic-pair guard splits the
   * OCCURRENCE LEVEL rendering ({@code level}, not declaredName); for
   * a top-level occurrence named {@code A$B} a raw
   * {@code Math.max(lastIndexOf('$'), lastIndexOf('.'))} split
   * mis-segments {@code demo.A$B} to {@code "B"}, the back-edge name
   * {@code A$B} never equals it, and the guard answers NOT-CYCLIC —
   * the walk then flows to the member hit over the javac error-typed
   * cyclic CU, a FALSE SHADOWED definite. The join-aware level
   * segmentation recovers the cycle, and the back-edge resolution of
   * the {@code $}-spelling then fails CLOSED — UNPROVABLE.
   */
  @Test
  void c7DollarNamedOccurrenceCyclicPairAbstains() throws IOException {
    Path sourceRoot = root("c7-dollar-cyclic");
    write(sourceRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") class A$B"
            + " extends Usage {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET\n"
            + "  public String h(String r) { return r; }\n"
            + "}\n"
            + "class Usage extends A$B {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    SourceMetadataScanner cyclicScanner = scanner("c7-dollar-cyclic",
        sourceRoot);
    SourceMetadataScannerState.SourceFile file =
        cyclicScanner.files().stream()
            .filter(f -> f.typeName().equals("demo.A$B"))
            .findFirst().orElseThrow();
    // Premise pin: the CU is javac error-typed over the CYCLE itself
    // (the occurrence is deliberately NON-final — the final-tail
    // gate must NOT carry this cell's abstention; only the recovered
    // cycle discriminates the chain-read occurrence name).
    mirrorPremise(cyclicScanner.context).ifPresent(mirror ->
        Assertions.assertTrue(mirror.errorCodesFor(
                sourceRoot.resolve("demo/Usage.java").toAbsolutePath().normalize())
                .contains("compiler.err.cyclic.inheritance"),
            "premise: javac rejects the CU with cyclic inheritance (the"
                + " $-named occurrence's direct pair); codes: "
                + mirror.errorCodesFor(
                    sourceRoot.resolve("demo/Usage.java").toAbsolutePath()
                        .normalize())));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        WildcardBindingResolution.adjudicate(
            new WildcardBindingResolution.Site(cyclicScanner, file,
                "demo.A$B", file.source(), false, false, null),
            "Path", registryCanonicals("Path")).verdict(),
        "the $-named occurrence's direct pair is javac-rejected (the"
            + " cyclic-inheritance violation) — the walk must"
            + " abstain BEFORE the member hit, never mint a false"
            + " SHADOWED over it (the raw level split yields"
            + " \"B\", the cycle is missed, and the verdict is"
            + " SHADOWED — the FAIL-OPEN)");
  }

  /**
   * The back-edge KIND check runs BEFORE the occurrence-name early
   * return in {@code cyclicPairWithOccurrence}. The join-aware
   * occurrence name reads the DECLARATION ({@code B$X}), so a
   * back-edge clause spelling {@code extends B} no longer name-matches
   * it — a name gate running first would answer not-cyclic before the
   * kind gate can reject the javac-invalid {@code interface Base
   * extends B} with a CLASS-valued B.
   * Pinned at the GUARD itself: class-valued B ⇒ TRUE (fail-closed);
   * interface-valued B ⇒ FALSE (kind-compatible, the name gate keeps
   * its answer); the PLAIN-NAMED occurrence control (level {@code B},
   * matching the back edge) ⇒ TRUE under BOTH orders. The tail
   * resolves through the SINGLE-TYPE IMPORT arm — the one consult
   * that still resolves on an error-typed CU (a same-CU or
   * same-package B abstains at the rung's error-pairing guards before
   * the kind loop can run; probed both ways).
   */
  @Test
  void c8KindGatePrecedesTheOccurrenceNameEarlyReturn() throws Exception {
    Path sourceRoot = root("c8-kind-before-name-class-b");
    write(sourceRoot, "imp/B.java",
        "package imp;\n"
            + "public class B {}\n");
    write(sourceRoot, "demo/Top.java",
        "package demo;\n"
            + "import imp.B;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") class Top {\n"
            + "  interface B$X extends Base {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " default String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n"
            + "interface Base extends B {\n"
            + "  @interface Path { String value() default \"\"; }\n"
            + "}\n");
    SourceMetadataScanner probeScanner = scanner("c8-kind-before-name-class-b",
        sourceRoot);
    SourceMetadataScannerState.SourceFile file =
        probeScanner.files().stream()
            .filter(f -> f.typeName().equals("demo.Top"))
            .findFirst().orElseThrow();
    SourceMetadataScannerState.TypeInfo base =
        SourceMetadataScanner.typeDeclarations(file).stream()
            .filter(t -> t.name().equals("Base")).findFirst().orElseThrow();
    WildcardBindingUniverse.ResolvedType resolved =
        new WildcardBindingUniverse.ResolvedType(file, "Base", base.start());
    // Premise pin: the CU is javac error-typed (the mirror's recorded
    // codes — the resolution failures beside the clause shapes; the
    // kind rejection's own discrimination is the reorder-back
    // mutant's receipt, never this pin).
    mirrorPremise(probeScanner.context).ifPresent(mirror ->
        Assertions.assertFalse(mirror.errorCodesFor(
                sourceRoot.resolve("demo/Top.java").toAbsolutePath().normalize())
                .isEmpty(),
            "premise: the CU is javac error-typed; codes: "
                + mirror.errorCodesFor(
                    sourceRoot.resolve("demo/Top.java").toAbsolutePath()
                        .normalize())));
    java.lang.reflect.Method guard =
        WildcardBindingUniverse.class.getDeclaredMethod(
            "cyclicPairWithOccurrence", SourceMetadataScanner.class,
            SourceMetadataScannerState.SourceFile.class,
            String.class, WildcardBindingUniverse.ResolvedType.class,
            java.util.Set.class);
    guard.setAccessible(true);
    Assertions.assertEquals(Boolean.TRUE, guard.invoke(null, probeScanner,
        file, "demo.Top$B$X", resolved, new java.util.HashSet<>()),
        "a CLASS-valued B on interface Base's clause is javac-invalid —"
            + " the kind gate rejects the edge BEFORE the occurrence-name"
            + " early return (pre-fix receipt: FALSE)");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("c8-kind-before-name-class-b", sourceRoot,
            "demo.Top$B$X", "Path").verdict(),
        "the WALK abstains over the error-typed edge (pre-fix receipt:"
            + " SHADOWED — the member hit minted over the javac-invalid"
            + " CU)");
  }

  /**
   * The c8 interface-valued twin: kind-compatible, the name gate keeps
   * its answer — the reorder narrows exactly the kind-incompatible
   * shape (the fixture still carries the unresolved jakarta imports;
   * the KIND pairing is the legal axis, not the whole CU).
   */
  @Test
  void c8bInterfaceValuedBackEdgeKeepsNotCyclic() throws Exception {
    Path sourceRoot = root("c8b-kind-before-name-interface-b");
    write(sourceRoot, "imp/B.java",
        "package imp;\n"
            + "public interface B {}\n");
    write(sourceRoot, "demo/Top.java",
        "package demo;\n"
            + "import imp.B;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") class Top {\n"
            + "  interface B$X extends Base {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " default String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n"
            + "interface Base extends B {\n"
            + "  @interface Path { String value() default \"\"; }\n"
            + "}\n");
    SourceMetadataScanner probeScanner =
        scanner("c8b-kind-before-name-interface-b", sourceRoot);
    SourceMetadataScannerState.SourceFile file =
        probeScanner.files().stream()
            .filter(f -> f.typeName().equals("demo.Top"))
            .findFirst().orElseThrow();
    SourceMetadataScannerState.TypeInfo base =
        SourceMetadataScanner.typeDeclarations(file).stream()
            .filter(t -> t.name().equals("Base")).findFirst().orElseThrow();
    WildcardBindingUniverse.ResolvedType resolved =
        new WildcardBindingUniverse.ResolvedType(file, "Base", base.start());
    java.lang.reflect.Method guard =
        WildcardBindingUniverse.class.getDeclaredMethod(
            "cyclicPairWithOccurrence", SourceMetadataScanner.class,
            SourceMetadataScannerState.SourceFile.class,
            String.class, WildcardBindingUniverse.ResolvedType.class,
            java.util.Set.class);
    guard.setAccessible(true);
    Assertions.assertEquals(Boolean.FALSE, guard.invoke(null, probeScanner,
        file, "demo.Top$B$X", resolved, new java.util.HashSet<>()),
        "an INTERFACE-valued B is kind-COMPATIBLE — the kind gate passes"
            + " and the name gate keeps its not-cyclic answer");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("c8b-kind-before-name-interface-b", sourceRoot,
            "demo.Top$B$X", "Path").verdict(),
        "the kind-COMPATIBLE twin keeps its SHADOWED verdict (the inherited"
            + " member hit stands — the reorder narrows exactly the"
            + " kind-incompatible shape)");
  }

  /**
   * The c8 plain-named control: the matching name reaches the identity
   * loop under both orders — the TRUE rides the identity loop's
   * fail-closed (the same-CU B abstains at the rung's error-pairing
   * guards before the kind loop can run), so the reorder changes
   * nothing for the matching-name shape. The fixture is deliberately
   * error-typed (a direct cyclic pair, class-extends-interface — a
   * different kind pairing than c7's class-extends-class).
   */
  @Test
  void c8cPlainNamedOccurrenceControlKeepsTrue() throws Exception {
    Path sourceRoot = root("c8c-kind-before-name-plain-control");
    write(sourceRoot, "demo/Usage.java",
        "package demo;\n"
            + "class B extends Base { }\n"
            + "interface Base extends B {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    SourceMetadataScanner probeScanner =
        scanner("c8c-kind-before-name-plain-control", sourceRoot);
    SourceMetadataScannerState.SourceFile file =
        probeScanner.files().stream()
            .filter(f -> f.typeName().equals("demo.B"))
            .findFirst().orElseThrow();
    SourceMetadataScannerState.TypeInfo base =
        SourceMetadataScanner.typeDeclarations(file).stream()
            .filter(t -> t.name().equals("Base")).findFirst().orElseThrow();
    WildcardBindingUniverse.ResolvedType resolved =
        new WildcardBindingUniverse.ResolvedType(file, "Base", base.start());
    java.lang.reflect.Method guard =
        WildcardBindingUniverse.class.getDeclaredMethod(
            "cyclicPairWithOccurrence", SourceMetadataScanner.class,
            SourceMetadataScannerState.SourceFile.class,
            String.class, WildcardBindingUniverse.ResolvedType.class,
            java.util.Set.class);
    guard.setAccessible(true);
    Assertions.assertEquals(Boolean.TRUE, guard.invoke(null, probeScanner,
        file, "demo.B", resolved, new java.util.HashSet<>()),
        "the PLAIN-named occurrence (level demo.B) matches the back-edge"
            + " name — the TRUE rides the identity loop's fail-closed"
            + " (the same-CU B abstains at the rung's error-pairing"
            + " guards before the kind loop can run), and the reorder"
            + " changes nothing for the matching-name shape");
  }

  /**
   * C8d — the FINAL-tail rejection before the name early return: the
   * kind loop's implements-context consult skips the rung's final
   * gate WITH its kind gate (the consumer owns both checks), and the
   * join-aware occurrence name no longer matches the tail's simple
   * name — so a kind-COMPATIBLE final class tail (a class extends a
   * final class) must be rejected AT THE CONSUMER, never fall
   * through the name gate into a definite SHADOWED over the
   * error-typed CU. Pre-fix receipt: the final rejection rode the
   * raw-split name match ("B" == "B") through the identity consult;
   * the join-aware "A$B" loses that accidental match.
   */
  @Test
  void c8dFinalTailRejectsBeforeTheNameEarlyReturn() throws IOException {
    // The final-tail shape: Base extends a final B — the CU is
    // javac-rejected; the walk must abstain.
    Path sourceRoot = root("c8d-final-tail");
    write(sourceRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") class A$B extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET\n"
            + "  public String h(String r) { return r; }\n"
            + "}\n"
            + "class Base extends B {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "final class B { }\n");
    SourceMetadataScanner probeScanner = scanner("c8d-final-tail",
        sourceRoot);
    SourceMetadataScannerState.SourceFile occurrence =
        probeScanner.files().stream()
            .filter(f -> f.typeName().equals("demo.A$B"))
            .findFirst().orElseThrow();
    // Premise pin: the CU is javac error-typed over the final
    // inheritance (Base cannot extend the final B).
    mirrorPremise(probeScanner.context).ifPresent(mirror ->
        Assertions.assertTrue(mirror.errorCodesFor(
                sourceRoot.resolve("demo/Usage.java").toAbsolutePath().normalize())
                .contains("compiler.err.cant.inherit.from.final"),
            "premise: javac rejects the CU (cannot inherit from final"
                + " B); codes: " + mirror.errorCodesFor(
                    sourceRoot.resolve("demo/Usage.java").toAbsolutePath()
                        .normalize())));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        WildcardBindingResolution.adjudicate(
            new WildcardBindingResolution.Site(probeScanner, occurrence,
                "demo.A$B", occurrence.source(), false, false, null),
            "Path", registryCanonicals("Path")).verdict(),
        "a kind-COMPATIBLE final class tail makes the superclass's"
            + " clause error-typed — the walk abstains BEFORE the"
            + " member hit, never a definite SHADOWED over the"
            + " javac-rejected CU");

    // The non-final control: the same shape with a non-final B keeps
    // the walk's answer (the legal CU's member hit stands).
    Path controlRoot = root("c8d-non-final-control");
    write(controlRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") class A$B extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET\n"
            + "  public String h(String r) { return r; }\n"
            + "}\n"
            + "class Base extends B {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n"
            + "class B { }\n");
    SourceMetadataScanner controlScanner =
        scanner("c8d-non-final-control", controlRoot);
    SourceMetadataScannerState.SourceFile controlOccurrence =
        controlScanner.files().stream()
            .filter(f -> f.typeName().equals("demo.A$B"))
            .findFirst().orElseThrow();
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        WildcardBindingResolution.adjudicate(
            new WildcardBindingResolution.Site(controlScanner,
                controlOccurrence, "demo.A$B", controlOccurrence.source(),
                false, false, null),
            "Path", registryCanonicals("Path")).verdict(),
        "the NON-final kind-compatible control keeps its SHADOWED"
            + " verdict (the inherited member hit stands — the final"
            + " gate narrows exactly the error-typed shape)");
  }

  /**
   * C8e — the TYPE-PARAMETER tail rejection before the name early
   * return: a back-edge name spelling the superclass's OWN type
   * parameter error-types the clause (javac: a type variable is not
   * a superclass — the resolution abstains at the rung's
   * type-parameter gate), and the join-aware occurrence name
   * ("A$B") no longer matches the tail's simple name ("B") — so the
   * abstention must reject AT THE CONSUMER, never fall through the
   * name gate into a definite SHADOWED over the javac-rejected CU.
   * Pre-fix receipt: the rejection rode the raw-split name match
   * ("B" == "B") through the identity consult's abstention. The
   * classpath-shaped control (a tail resolving nowhere) keeps the
   * registered residual's not-cyclic (the fix narrows exactly the
   * type-parameter shape).
   */
  @Test
  void c8eTypeParameterTailRejectsBeforeTheNameEarlyReturn()
      throws IOException {
    Path sourceRoot = root("c8e-type-parameter-tail");
    write(sourceRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") class A$B extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET\n"
            + "  public String h(String r) { return r; }\n"
            + "}\n"
            + "class Base<B> extends B {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    SourceMetadataScanner probeScanner = scanner("c8e-type-parameter-tail",
        sourceRoot);
    SourceMetadataScannerState.SourceFile occurrence =
        probeScanner.files().stream()
            .filter(f -> f.typeName().equals("demo.A$B"))
            .findFirst().orElseThrow();
    // Premise pin: the CU is javac error-typed over the type-variable
    // superclass (a type parameter is not a superclass).
    mirrorPremise(probeScanner.context).ifPresent(mirror ->
        Assertions.assertTrue(!mirror.errorCodesFor(
                sourceRoot.resolve("demo/Usage.java").toAbsolutePath().normalize())
                .isEmpty(),
            "premise: javac rejects the CU (a type variable is not a"
                + " superclass); codes: " + mirror.errorCodesFor(
                    sourceRoot.resolve("demo/Usage.java").toAbsolutePath()
                        .normalize())));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        WildcardBindingResolution.adjudicate(
            new WildcardBindingResolution.Site(probeScanner, occurrence,
                "demo.A$B", occurrence.source(), false, false, null),
            "Path", registryCanonicals("Path")).verdict(),
        "a tail naming the superclass's OWN type parameter error-types"
            + " the clause — the walk abstains BEFORE the member hit,"
            + " never a definite SHADOWED over the javac-rejected CU");

    // The classpath-shaped control: a tail resolving NOWHERE keeps
    // the registered residual's not-cyclic (the walk proceeds; the
    // unestablishable external class is indistinguishable from legal).
    Path controlRoot = root("c8e-classpath-control");
    write(controlRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") class A$B extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET\n"
            + "  public String h(String r) { return r; }\n"
            + "}\n"
            + "class Base extends Nowhere {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    SourceMetadataScanner controlScanner =
        scanner("c8e-classpath-control", controlRoot);
    SourceMetadataScannerState.SourceFile controlOccurrence =
        controlScanner.files().stream()
            .filter(f -> f.typeName().equals("demo.A$B"))
            .findFirst().orElseThrow();
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        WildcardBindingResolution.adjudicate(
            new WildcardBindingResolution.Site(controlScanner,
                controlOccurrence, "demo.A$B", controlOccurrence.source(),
                false, false, null),
            "Path", registryCanonicals("Path")).verdict(),
        "the CLASSPATH-shaped control (a tail resolving nowhere) keeps"
            + " the registered residual's not-cyclic — the walk"
            + " proceeds over the unestablishable external class"
            + " (the fix narrows exactly the type-parameter shape)");
  }

  /**
   * C8f — the ENCLOSING type-parameter tail rejection: a back-edge
   * name spelling a type parameter of any ENCLOSING class level (the
   * JLS 6.3 in-scope set at the superclass's clause — not only its
   * own clause) error-types the clause (javac: a type variable is
   * not a superclass — the rung's per-level walk abstains at the
   * enclosing level's gate), and the join-aware occurrence name
   * ("A$B") no longer matches the tail's simple name ("B") — so the
   * abstention must reject AT THE CONSUMER, never fall through the
   * name gate into a definite SHADOWED over the javac-rejected CU.
   * LEXICAL-PRECEDENCE control: an inner MEMBER type shadowing the
   * enclosing parameter binds the clause (member(k) outranks tp(k)
   * per level) — the walk keeps that legal binding's answer.
   */
  @Test
  void c8fEnclosingTypeParameterTailRejectsBeforeTheNameEarlyReturn()
      throws IOException {
    Path sourceRoot = root("c8f-enclosing-type-parameter-tail");
    write(sourceRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") class Outer<B> {\n"
            + "  class A$B extends Base {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET\n"
            + "    public String h(String r) { return r; }\n"
            + "  }\n"
            + "  class Base extends B {\n"
            + "    public @interface Path { String value() default \"\"; }\n"
            + "  }\n"
            + "}\n");
    SourceMetadataScanner probeScanner =
        scanner("c8f-enclosing-type-parameter-tail", sourceRoot);
    SourceMetadataScannerState.SourceFile occurrence =
        probeScanner.files().stream()
            .filter(f -> f.typeName().equals("demo.Outer"))
            .findFirst().orElseThrow();
    // Premise pin: the CU is javac error-typed over the type-variable
    // superclass (B names Outer's parameter at Base's clause).
    mirrorPremise(probeScanner.context).ifPresent(mirror ->
        Assertions.assertTrue(!mirror.errorCodesFor(
                sourceRoot.resolve("demo/Usage.java").toAbsolutePath().normalize())
                .isEmpty(),
            "premise: javac rejects the CU (a type variable is not a"
                + " superclass); codes: " + mirror.errorCodesFor(
                    sourceRoot.resolve("demo/Usage.java").toAbsolutePath()
                        .normalize())));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        WildcardBindingResolution.adjudicate(
            new WildcardBindingResolution.Site(probeScanner, occurrence,
                "demo.Outer$A$B", occurrence.source(), false, false, null),
            "Path", registryCanonicals("Path")).verdict(),
        "a tail naming an ENCLOSING class's type parameter error-types"
            + " the clause — the walk abstains BEFORE the member hit,"
            + " never a definite SHADOWED over the javac-rejected CU");

    // The lexical-precedence control: an inner MEMBER type B
    // shadowing the enclosing parameter binds the clause (member(k)
    // outranks tp(k) per level — the probed-CR4 interleave); the
    // walk keeps the legal binding's answer.
    Path controlRoot = root("c8f-member-shadows-parameter-control");
    write(controlRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") class Outer<B> {\n"
            + "  class A$B extends Base {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET\n"
            + "    public String h(String r) { return r; }\n"
            + "  }\n"
            + "  class Base extends B {\n"
            + "    public @interface Path { String value() default \"\"; }\n"
            + "  }\n"
            + "  class B { }\n"
            + "}\n");
    SourceMetadataScanner controlScanner =
        scanner("c8f-member-shadows-parameter-control", controlRoot);
    SourceMetadataScannerState.SourceFile controlOccurrence =
        controlScanner.files().stream()
            .filter(f -> f.typeName().equals("demo.Outer"))
            .findFirst().orElseThrow();
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        WildcardBindingResolution.adjudicate(
            new WildcardBindingResolution.Site(controlScanner,
                controlOccurrence, "demo.Outer$A$B",
                controlOccurrence.source(), false, false, null),
            "Path", registryCanonicals("Path")).verdict(),
        "the MEMBER-shadows-parameter control keeps the legal"
            + " binding's answer — the inner member B binds Base's"
            + " clause (member(k) outranks tp(k) per level), the CU"
            + " compiles, and the inherited member hit stands");
  }

  /**
   * The Universe type-resolution ladder's escape windows, pinned as
   * the FACTS-FIRST ladder answers them (the javac-parse import
   * matcher decodes the escapes, so the decoded facts carry the
   * spellings the raw scans are blind to):
   *
   * <p>(1) the MISSED IMPORT: {@code import com.other.\u0050ath;}
   * beside a same-package {@code Path} — javac COMPILES CLEAN and
   * binds {@code com.other.Path} (a single-type import beats the
   * same-package namesake, JLS 6.4.1); the decoded facts arm carries
   * the import and the single-type rung resolves the IMPORTED type —
   * never the same-package namesake's fabricated hit.
   *
   * <p>(3) the ESCAPED IMPORT CLASH: the same escaped import beside a
   * same-CU {@code class Path} — javac errors the CU ("Path is
   * already defined in this compilation unit") while the same-CU
   * rung's clash guard sees the DECODED import through the facts arm;
   * the mismatch against the match FQN abstains — the rung's answer
   * over the error-typed CU is the fail-closed abstain, never the
   * standing same-CU hit the raw-scan ladder minted.
   *
   * <p>Window (2) — the escaped MALFORMED STATIC import — is the
   * static-shaped sentinel gap (the same-package rung fails open
   * over the error-typed CU); its closure is tracked as the
   * static-sentinel follow-up, never asserted here.
   */
  @Test
  void escapedImportResolveAndClashAbstainOnTheFactsFirstLadder()
      throws IOException {
    // (1) the escaped single-type import: javac binds com.other.Path
    // (COMPILED_CLEAN); the decoded facts resolve the IMPORTED type.
    Path escapedRoot = root("universe-escaped-import");
    write(escapedRoot, "com/other/Path.java",
        "package com.other;\npublic class Path { }\n");
    write(escapedRoot, "demo/Path.java",
        "package demo;\npublic class Path { }\n");
    write(escapedRoot, "demo/Usage.java",
        "package demo;\n"
            + "import com.other.\\u0050ath;\n"
            + "public class Usage extends Path { }\n");
    Assertions.assertEquals("com.other.Path",
        resolvedDeclaredName(
            scanner("universe-escaped-import", escapedRoot),
            file("universe-escaped-import", escapedRoot, "demo.Usage"),
            "demo.Usage", "Path"),
        "(1) the escaped single-type import DECODES into the facts arm —"
            + " the single-type rung resolves the IMPORTED type (the"
            + " reference's abstain superseded by the facts-first"
            + " ladder, receipted), never a fabricated same-package"
            + " hit");
    // Premise pin (1): the fixture compiles clean — the resolution is
    // the facts arm's, never a scan failure's. The compiledUnit
    // conjunct rejects a FAILED build (whose error set is empty —
    // emptiness alone cannot prove CLEAN).
    mirrorPremise(scanner("universe-escaped-import", escapedRoot).context)
        .ifPresent(mirror ->
            Assertions.assertTrue(mirror.compiledUnit(
                    escapedRoot.resolve("demo/Usage.java"))
                    && mirror.errorCodesFor(
                        escapedRoot.resolve("demo/Usage.java").toAbsolutePath()
                            .normalize())
                        .isEmpty(),
                "(1) premise: the escaped import DECODES to the legal"
                    + " import com.other.Path (JLS 3.3) — the fixture is"
                    + " COMPILED_CLEAN; codes: " + mirror.errorCodesFor(
                        escapedRoot.resolve("demo/Usage.java")
                            .toAbsolutePath().normalize())));
    // The canonically-spelled control: the same shape with the import
    // spelled canonically resolves the IMPORTED type through the SAME
    // facts arm (the escape never changes the answer, only the raw
    // scans' blindness).
    Path canonicalRoot = root("universe-canonical-import");
    write(canonicalRoot, "com/other/Path.java",
        "package com.other;\npublic class Path { }\n");
    write(canonicalRoot, "demo/Path.java",
        "package demo;\npublic class Path { }\n");
    write(canonicalRoot, "demo/Usage.java",
        "package demo;\n"
            + "import com.other.Path;\n"
            + "public class Usage extends Path { }\n");
    Assertions.assertEquals("com.other.Path",
        resolvedDeclaredName(
            scanner("universe-canonical-import", canonicalRoot),
            file("universe-canonical-import", canonicalRoot, "demo.Usage"),
            "demo.Usage", "Path"),
        "the canonical twin resolves the IMPORTED type through the same"
            + " facts arm — the escape changes nothing but the raw"
            + " scans' blindness");

    // (3) the escaped import clash: javac errors the CU (already
    // defined) while the same-CU rung's clash guard sees the DECODED
    // import; the mismatch ABSTAINS — never the standing same-CU hit.
    Path clashRoot = root("universe-escaped-clash");
    write(clashRoot, "com/other/Path.java",
        "package com.other;\npublic class Path { }\n");
    write(clashRoot, "demo/Usage.java",
        "package demo;\n"
            + "import com.other.\\u0050ath;\n"
            + "public class Usage extends Path { }\n"
            + "class Path { }\n");
    Assertions.assertTrue(
        abstains(clashRoot, "demo.Usage", "demo.Usage", "Path"),
        "(3) the escaped import CLASHES with the same-CU namesake — the"
            + " decoded facts feed the clash guard, and the"
            + " import-versus-match mismatch ABSTAINS over the"
            + " error-typed CU, never the standing same-CU hit the"
            + " raw-scan ladder minted");
    // Premise pin (3): the clash errors the CU — the abstain guards a
    // COMPILED_ERRORS file.
    mirrorPremise(scanner("universe-escaped-clash", clashRoot).context)
        .ifPresent(mirror ->
            Assertions.assertTrue(mirror.errorCodesFor(
                    clashRoot.resolve("demo/Usage.java").toAbsolutePath()
                        .normalize())
                    .contains("compiler.err.already.defined.this.unit"),
                "(3) premise: javac errors the CU (Path is already defined"
                    + " in this compilation unit, the JLS 7.5.1 conflict);"
                    + " codes: " + mirror.errorCodesFor(
                        clashRoot.resolve("demo/Usage.java")
                            .toAbsolutePath().normalize())));
  }
}
