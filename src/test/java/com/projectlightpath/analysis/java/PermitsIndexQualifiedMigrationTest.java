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
 * <p>The 52 pinned cells of
 * {@code WildcardSameCompilationUnitExtendsTest} (the contract grew
 * 51 -> 52 with this PR's cell-48 round-2 addition; including the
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
    // The fresh-eyes MINOR boundary pin (the conservative decline),
    // REBUILT per CodeRabbit round 7 (discussion 5022524632): the
    // earlier fixture used a QUALIFIED occurrence edge
    // (`Usage extends Top.Base`) that abstained at the walk-edge
    // boundary BEFORE the permits validation ran — removing the
    // samePhysicalFile conjunct left the assertion unchanged
    // (pins-nothing). This rebuild carries the bot's prescribed
    // shape: an UNQUALIFIED occurrence edge in the sealed
    // declaration's own file, and the disputed qualified spelling on
    // ANOTHER explicitly permitted candidate in a DIFFERENT file —
    // the cell reaches the guard's conjunct directly (the
    // revert-trace receipt: removing the conjunct flips this cell).
    Path root = root("qualified-cross-file-relative-decline");
    write(root, "demo/Top.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "class Top {\n"
            + "  public sealed static class Base permits Top.Usage,"
            + " demo.Other {\n"
            + "    public @interface Path"
            + " { String value() default \"\"; }\n"
            + "  }\n"
            + "  @jakarta.ws.rs.Path(\"/api\") public static final class"
            + " Usage extends Base {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n");
    // The decoy file declares its OWN top-level Top (the duplicate the
    // javac run rejects either way) and NO enclosing-level member — so
    // the samePhysicalFile conjunct alone carries the decline (with
    // the round-7 refinement, an enclosing-level member shape would be
    // subsumed and the conjunct would not discriminate).
    write(root, "demo/Zed.java",
        "package demo;\n"
            + "class Top {\n"
            + "}\n"
            + "public final class Other extends"
            + " Top.@Deprecated Base { }\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("qualified-cross-file-relative-decline", root,
            "demo.Top$Usage", "Path").verdict(),
        "a relative-form match in a DIFFERENT file never rides the"
            + " type-qualified allowance — the decoy file's own"
            + " top-level Top shadows the head, the spelling can never"
            + " name the sealed Top.Base, and the entry must decline"
            + " (fail-closed; the revert-trace receipt: removing the"
            + " samePhysicalFile conjunct flips this cell to"
            + " SHADOWED)");
  }

  /**
   * The recall-run FAIL-CLOSED pin (the OCR recall's MEDIUM): the
   * walk's former unconditional fall-through granted the
   * type-qualified allowance whenever no enclosing-level member named
   * as the head existed — WITHOUT verifying a top-level head-named
   * declaration encloses the match (the fail-open direction the fix
   * closes). THE REACHABILITY RECEIPT: today this shape declines on
   * BOTH sides of the fix — the matcher's dotted render carries the
   * wrapper chain ({@code Wrapper.Top.Usage}), so the relative-form
   * token {@code Top.Usage} never matches a sibling-nested head and
   * the fall-through is unreachable for it. The cell pins the
   * DECLINE so a future matcher change that drops the wrapper chain
   * (making the shape reachable) must STILL decline — the
   * fail-closed conjunct is what holds it then. Verified by the
   * revert trace: with the fall-through restored AND the wrapper
   * chain dropped from the render, the shape would ride the
   * allowance; javac errors the permits entry ("cannot find symbol:
   * Top") either way.
   */
  @Test
  void siblingNestedHeadLookalikeDeclines() throws IOException {
    Path root = root("qualified-sibling-nested-head");
    write(root, "demo/All.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "class Wrapper {\n"
            + "  public static class Top {\n"
            + "    @jakarta.ws.rs.Path(\"/api\") public static final class"
            + " Usage extends Base {\n"
            + "      @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "    }\n"
            + "  }\n"
            + "}\n"
            + "sealed class Base permits Top.Usage {\n"
            + "  public @interface Path"
            + " { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("qualified-sibling-nested-head", root,
            "demo.Wrapper$Top$Usage", "Path").verdict(),
        "a head nested only inside a SIBLING is not in scope at the"
            + " candidate's header — the shape declines under the"
            + " matcher's full-chain render today, and the fail-closed"
            + " walk holds the decline if a future render ever makes it"
            + " reachable");
  }

  @Test
  void literalDollarEnclosingLevelNeverPhantoms() throws IOException {
    // The round-7 fan-out F1 fix (the fresh-eyes HIGH): the render-
    // string $-stripping level walk treated a LITERAL $ inside a
    // simple name as a nesting join — a candidate inside `class A$B`
    // walked the PHANTOM level `demo.A` and its member check decided
    // the entry from an out-of-scope type (the typeContainingJoins
    // discipline, PLAN-342 §9). The positional walk (spans over the
    // served list) never phantoms: A$B is the only enclosing level,
    // it declares no member named Top, the head resolves to the
    // top-level Top, and the LEGAL type-qualified binding survives —
    // SHADOWED (pre-fix: the phantom-level member A$Top declined a
    // legal hierarchy — the over-decline direction).
    Path root = root("qualified-literal-dollar-level");
    write(root, "demo/Top.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "class Top {\n"
            + "  public sealed static class Base permits Top.Usage,"
            + " demo.A$B.Other {\n"
            + "    public @interface Path"
            + " { String value() default \"\"; }\n"
            + "  }\n"
            + "  @jakarta.ws.rs.Path(\"/api\") public static final class"
            + " Usage extends Base {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n"
            + "class A {\n"
            + "  public static class Top {\n"
            + "  }\n"
            + "}\n"
            + "class A$B {\n"
            + "  public final class Other extends"
            + " Top.@Deprecated Base { }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("qualified-literal-dollar-level", root, "demo.Top$Usage",
            "Path").verdict(),
        "a literal $ in the enclosing name is NOT a nesting join — the"
            + " positional walk sees only A$B, the unshadowed head"
            + " resolves to the top-level Top, and the legal"
            + " type-qualified binding survives (pre-fix: the phantom"
            + " level demo.A declined it)");
  }

  @Test
  void ownMembersNeverShadowTheHeaderClause() throws IOException {
    // The round-7 fan-out F2 pin (the javac probe receipt: javac
    // compiles `class Mid extends head.Base { static class head { } }`
    // CLEANLY — the extends clause binds the top-level head, the
    // candidate's own members are not in scope in its own header,
    // JLS 6.5.1): a candidate declaring its OWN member named as the
    // head still names the top-level head's nested sealed type — the
    // binding is legal and stays SHADOWED. Pins the exclusion against
    // a future fix that wrongly walks the candidate's own level.
    Path root = root("qualified-own-member-header");
    write(root, "demo/Top.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "class Top {\n"
            + "  public sealed static class Base permits Top.Usage,"
            + " Mid.Other {\n"
            + "    public @interface Path"
            + " { String value() default \"\"; }\n"
            + "  }\n"
            + "  @jakarta.ws.rs.Path(\"/api\") public static final class"
            + " Usage extends Base {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n"
            + "class Mid {\n"
            + "  public static final class Other extends"
            + " Top.@Deprecated Base {\n"
            +    " class Top { }\n"
            + "  }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("qualified-own-member-header", root, "demo.Top$Usage",
            "Path").verdict(),
        "the candidate's own member named as the head never shadows"
            + " its extends clause (the javac probe receipt) — the"
            + " legal type-qualified binding survives");
  }

  @Test
  void enclosingScopeHeadShadowDeclines() throws IOException {
    // CodeRabbit round 7 (discussion 5022524614): the round-6
    // allowance accepted ANY same-file relative-form match when the
    // head shadows — but the candidate's ENCLOSING SCOPE may resolve
    // the head to a DIFFERENT declaration (JLS 6.4.1: a member type
    // of an enclosing level shadows the top-level name). Inside
    // Host, the simple name Top denotes Host.Top — `Top.@Deprecated
    // Base` names Host.Top.Base, never the sealed Top.Base — the
    // CU is error-typed and the entry must decline. Pre-fix the
    // allowance returned the sealed declaration — SHADOWED over the
    // javac-rejected CU (the false DEFINITE).
    Path root = root("qualified-enclosing-scope-shadow");
    write(root, "demo/Top.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "class Top {\n"
            + "  public sealed static class Base permits Top.Usage,"
            + " demo.Host.Other {\n"
            + "    public @interface Path"
            + " { String value() default \"\"; }\n"
            + "  }\n"
            + "  @jakarta.ws.rs.Path(\"/api\") public static final class"
            + " Usage extends Base {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  }\n"
            + "}\n"
            + "class Host {\n"
            + "  public static class Top {\n"
            + "  }\n"
            + "  public static final class Other extends"
            + " Top.@Deprecated Base { }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("qualified-enclosing-scope-shadow", root, "demo.Top$Usage",
            "Path").verdict(),
        "the candidate's enclosing scope resolves the head to"
            + " Host.Top (JLS 6.4.1) — the spelling names"
            + " Host.Top.Base, never the sealed Top.Base, and the"
            + " entry must decline (pre-fix: the round-6 allowance"
            + " minted SHADOWED over the javac-rejected CU)");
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
