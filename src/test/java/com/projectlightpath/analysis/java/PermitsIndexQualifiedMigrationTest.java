package com.projectlightpath.analysis.java;

import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.write;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The #368 item-5 cells (PLAN-368 §5 item 5): the qualified-identity /
 * render migration of {@code WildcardBindingUniverse}'s permits-entry
 * machinery (permitsEntryIdentity / entryMatchesCandidate /
 * permitsEntryValidatedIdentity / entryMatchedClauseToken /
 * permitsEntryExtendsSealedDeclaration / qualifiedSupertypeIdentity /
 * matchedClauseToken / dottedFormOf / dropPackagePrefix) to the
 * parse-only index facts, with the textual arms retained as the R3
 * fallback.
 *
 * <p>The DISCRIMINATING cells close the over-DECLINE direction the
 * item-4 cells closed the over-ACCEPT direction of: a CANDIDATE whose
 * kind-paired clause names the sealed declaration through a shape the
 * text tokenizer cannot see (a type-use annotation, a unicode-escaped
 * spelling) fails the entry validation textually and the explicit
 * permits list abstains — while javac carries the name natively and
 * the hierarchy is legal. The controls pin the fail-closed disciplines
 * that must survive the swap: the T-4 uniform empty-slice rule (a
 * broken candidate header never validates an entry — the plan §4
 * error-attribution rule generalized to the candidate side), and the
 * T-4 qualified-entry form end-to-end.
 *
 * <p>The 51 pinned cells of
 * {@code WildcardSameCompilationUnitExtendsTest} (including the
 * member-shadow render pair and the qualified-entry identity cells)
 * run UNCHANGED as the zero-flip contract — the §7 member-shadow
 * re-probe.
 */
final class PermitsIndexQualifiedMigrationTest {

  @TempDir
  Path temp;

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

  private static Set<String> registryCanonicals(String simpleName) {
    return AnnotationSurfaceRegistry.canonicalSet(
        AnnotationSurfaceRegistry.row(
            AnnotationSurfaceRegistry.Kind.ROUTE_METHOD_VALUE, simpleName));
  }

  private Path root(String name) {
    return temp.resolve(name + "/src/main/java");
  }

  /**
   * The standard EXPLICIT-permits fixture: the sealed declaration
   * permits the final occurrence by name; the occurrence's own clause
   * (the candidate-side kind-paired read the entry validation walks)
   * is parameterized.
   */
  private String explicitOver(String permitsClause, String usageClause) {
    return "package demo;\n"
        + "import jakarta.ws.rs.Path;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") public final class Usage "
        + usageClause + " {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET"
        + " public String h(String r) { return r; }\n"
        + "}\n"
        + "sealed class Base permits " + permitsClause + " {\n"
        + "  public @interface Path { String value() default \"\"; }\n"
        + "}\n";
  }

  @Test
  void annotatedCandidateClauseValidatesEntry() throws IOException {
    // The candidate-side closure (the over-decline direction): the
    // occurrence EXTENDS the sealed class through a type-use annotation
    // on the extends entry — legal Java, javac carries the clean name —
    // but the textual entry validation slices the extends clause into the
    // unresolvable "@Deprecated Base" token, the entry never validates,
    // and the explicit permits list abstains (UNPROVABLE over a legal
    // hierarchy). The facts-first candidate read sees the naming and
    // the listed direct subtype stays SHADOWED.
    Path root = root("qualified-annotated-candidate");
    write(root, "demo/Usage.java",
        explicitOver("Usage", "extends @Deprecated Base"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("qualified-annotated-candidate", root, "demo.Usage",
            "Path").verdict(),
        "an annotated extends entry NAMES the sealed interface — the"
            + " listed final direct subtype validates and stays SHADOWED"
            + " (the text layer kept the whole @Deprecated slice and"
            + " abstained the entry)");
  }

  @Test
  void unicodeEscapedCandidateClauseValidatesEntry() throws IOException {
    // JLS 3.3 on the candidate side: `implements B\u0061se` IS the
    // `Base` naming — the text tokenizer sees the raw backslash
    // spelling, the entry never validates, and the explicit list
    // abstains; the parsed IdentifierTree carries the folded name.
    Path root = root("qualified-unicode-candidate");
    write(root, "demo/Usage.java",
        explicitOver("Usage", "extends B\\u0061se"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("qualified-unicode-candidate", root, "demo.Usage",
            "Path").verdict(),
        "the unicode-escaped extends spelling NAMES the sealed"
            + " interface — the listed final direct subtype validates"
            + " and stays SHADOWED");
  }

  @Test
  void brokenCandidateHeaderNeverValidatesEntry() throws IOException {
    // The T-4 uniform empty-slice rule, candidate side: a broken
    // candidate header (`extends Base<`) never validates an entry —
    // the plan §4 error-attribution rule generalized to the candidate
    // (a parse error inside the candidate's header window makes its
    // clause reads malformed). javac rejects the CU either way; the
    // verdict is UNPROVABLE before and after the swap.
    Path root = root("qualified-broken-candidate");
    write(root, "demo/Usage.java",
        explicitOver("Usage", "extends Base<"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("qualified-broken-candidate", root, "demo.Usage", "Path")
            .verdict(),
        "a parse error inside the candidate's header window makes the"
            + " entry validation fail closed — never a validated entry"
            + " over an error-typed CU");
  }

  @Test
  void qualifiedPermitsEntryAdmitsEndToEnd() throws IOException {
    // The T-4 qualified-entry form end-to-end (the plan §6
    // qualified-admit cell): `permits demo.Usage` — the qualified
    // spelling matches the candidate's DOTTED FORM (the parsed
    // counterpart of the textual containment chain), the kind-paired
    // candidate clause validates, and the listed direct subtype stays
    // SHADOWED.
    Path root = root("qualified-entry-admits");
    write(root, "demo/Usage.java",
        explicitOver("demo.Usage", "extends Base"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("qualified-entry-admits", root, "demo.Usage", "Path")
            .verdict(),
        "the qualified permits entry resolves by its dotted form — the"
            + " listed final direct subtype stays SHADOWED");
  }

  @Test
  void typeQualifiedPermitsTargetStaysVisibleInDefaultPackage()
      throws IOException {
    // The fresh-eyes MAJOR on the round-6 fix (the sibling cell of
    // r5021599090 in the UNNAMED package): when the candidate file has
    // NO package, dotted == relative, so the valid type-qualified
    // token (`extends Top.Base` inside package-less Top) always took
    // the token.equals(dotted) branch — relativeFormMatch=false — and
    // the guard rejected it: a legal explicit permits list flipped
    // SHADOWED -> UNPROVABLE. In the empty package there IS no package
    // interpretation at all — the single render is the type-qualified
    // one and the allowance must treat it so.
    Path root = root("qualified-type-qualified-default-package");
    write(root, "Top.java",
        "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") class Top {\n"
            + "  public sealed static class Base permits Top.Usage,"
            + " Top.Other {\n"
            + "    public @interface Path"
            + " { String value() default \"\"; }\n"
            + "  }\n"
            + "  public static final class Usage extends Base {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  }\n"
            + "  public static final class Other extends Top.Base { }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("qualified-type-qualified-default-package", root,
            "Top$Usage", "Path").verdict(),
        "in the UNNAMED package the token has no package"
            + " interpretation — the type-qualified target stays"
            + " visible (pre-fix: the dotted-branch match set"
            + " relativeFormMatch=false and the guard rejected)");
  }

  @Test
  void crossFileRelativeFormMatchDeclines() throws IOException {
    // The fresh-eyes MINOR boundary pin (the conservative decline):
    // when the in-file head shadows the package but the unique
    // relative-form match lives in a DIFFERENT file, the allowance
    // does NOT fire — the cross-file shape cannot be the candidate's
    // own enclosing declaration (the head's scope is file-local). The
    // source is javac-rejected either way (duplicate Top across
    // files); the DECLINE is the safe direction. The cell pins the
    // guard's samePhysicalFile conjunct (reverting it fails this
    // cell).
    Path root = root("qualified-cross-file-relative-decline");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public final class Usage"
            + " extends Top.Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base permits Usage {\n"
            + "  public @interface Path"
            + " { String value() default \"\"; }\n"
            + "}\n"
            + "class Top { }\n");
    write(root, "demo/Sibling.java",
        "package demo;\n"
            + "class Top {\n"
            + "  public static class Base { }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("qualified-cross-file-relative-decline", root,
            "demo.Usage", "Path").verdict(),
        "a relative-form match in a DIFFERENT file never rides the"
            + " type-qualified allowance — the shadowed head rejects"
            + " (fail-closed)");
  }

  @Test
  void typeQualifiedPermitsTargetStaysVisible() throws IOException {
    // CodeRabbit round 6 (discussion 5021599090, the regression the
    // round-3 head check introduced): a TYPE-qualified spelling whose
    // head identifies the matched target's ENCLOSING declaration
    // (`extends Top.Base` inside Top, naming the nested Top$Base) is
    // the VALID form — the pre-check two-form lookup resolved it and
    // the legal explicit permits list stayed SHADOWED. The
    // unconditional in-file head check rejected it (the file declares
    // Top) — a valid hierarchy flipped SHADOWED -> UNPROVABLE. The
    // refined guard allows the match when the token equals the
    // matched target's own package-relative dotted form in the same
    // file (the head IS the enclosing declaration); the shadowed
    // PACKAGE interpretation still never matches.
    Path root = root("qualified-type-qualified-target");
    write(root, "demo/Top.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") class Top {\n"
            + "  public sealed static class Base permits Top.Usage,"
            + " Top.Other {\n"
            + "    public @interface Path"
            + " { String value() default \"\"; }\n"
            + "  }\n"
            + "  public static final class Usage extends Base {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  }\n"
            + "  public static final class Other extends Top.Base { }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("qualified-type-qualified-target", root, "demo.Top$Usage",
            "Path").verdict(),
        "the TYPE-qualified permits target (the head identifies the"
            + " matched target's enclosing declaration) stays visible"
            + " — the legal explicit permits list keeps its SHADOWED"
            + " verdict (pre-fix: the unconditional in-file head check"
            + " rejected it — UNPROVABLE, the regression)");
  }

  @Test
  void inFileHeadShadowsPackageQualifiedMatch() throws IOException {
    // The CodeRabbit round-3 finding, OWNER-RULED option A (the
    // conservative in-file head check): a candidate whose clause names
    // the sealed declaration through a QUALIFIED spelling whose FIRST
    // SEGMENT names a type declared in the candidate's OWN FILE
    // (JLS 6.5.2: the lexical scope shadows the package) must NOT
    // match the package-level declaration — the candidate is not a
    // subtype of the sealed superclass and the CU is error-typed, so
    // the permits entry never validates — UNPROVABLE. Both spellings
    // are pinned: the ANNOTATED form (the PR's widening — the parsed
    // clean spelling `demo.Base` strips the mid-qualification
    // annotation) and the PLAIN form (the pre-existing variant, the
    // finding's own concession that the plain spelling already
    // reached the same lookup at the base revision). Full JLS 6.5.2
    // scope resolution (imports, inherited shadowing, cross-file
    // heads) stays T-6 territory per the standing deferral.
    Path annotatedRoot = root("qualified-head-shadow-annotated");
    write(annotatedRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public final class Usage"
            + " extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "class Top {\n"
            + "  class demo { class Base { } }\n"
            + "  final class Other extends demo.@Deprecated Base { }\n"
            + "}\n"
            + "sealed class Base permits Usage, Top.Other {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("qualified-head-shadow-annotated", annotatedRoot,
            "demo.Usage", "Path").verdict(),
        "the in-file member type 'demo' shadows the package head — the"
            + " ANNOTATED qualified spelling must not match the"
            + " package-level sealed Base (pre-fix: SHADOWED over the"
            + " javac-rejected CU, the probe receipt)");

    Path plainRoot = root("qualified-head-shadow-plain");
    write(plainRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public final class Usage"
            + " extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "class Top {\n"
            + "  class demo { class Base { } }\n"
            + "  final class Other extends demo.Base { }\n"
            + "}\n"
            + "sealed class Base permits Usage, Top.Other {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("qualified-head-shadow-plain", plainRoot, "demo.Usage",
            "Path").verdict(),
        "the in-file member type 'demo' shadows the package head — the"
            + " PLAIN qualified spelling (the pre-existing variant)"
            + " must not match the package-level sealed Base either");

    // The no-in-file-head control: nothing named 'demo' is declared in
    // the candidate's file — the package-qualified meaning STANDS and
    // the listed direct subtype stays SHADOWED (the check must not
    // over-decline the legal package-qualified form).
    Path controlRoot = root("qualified-head-shadow-control");
    write(controlRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public final class Usage"
            + " extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "class Top {\n"
            + "  final class Other extends demo.@Deprecated Base { }\n"
            + "}\n"
            + "sealed class Base permits Usage, Top.Other {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("qualified-head-shadow-control", controlRoot, "demo.Usage",
            "Path").verdict(),
        "the no-in-file-head control: without a same-file type named"
            + " 'demo' the package-qualified spelling STANDS — the"
            + " listed direct subtype stays SHADOWED");
  }
}
