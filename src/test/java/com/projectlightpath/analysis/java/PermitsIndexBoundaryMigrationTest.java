package com.projectlightpath.analysis.java;

import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.write;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The #368 item-3 cells (PLAN-368 §5 item 3): the sealed-modifier and
 * permits-boundary migration of {@code WildcardBindingUniverse}'s gate
 * family to the parse-only index facts. Every cell here is
 * DISCRIMINATING — it pins a verdict the TEXT layer gets wrong (the
 * registered residual or the structural closure) and that the
 * facts-first read closes; the probe receipts (Item3Probe, pinned
 * Temurin 17.0.21.1+2) ground each shape:
 *
 * <ul>
 * <li>the {@code permits Usage,,} comma hole parses as a ZERO-WIDTH
 * malformed entry (probe: {@code MALFORMED:@33..33}) — javac rejects
 * ("&lt;identifier&gt; expected"), the text slice silently drops the
 * empty token and admits;
 * <li>the spaced {@code non - sealed} form parses WITHOUT the flag and
 * with the error BEFORE the declaration (probe: no flags, start at the
 * keyword, headerErrors 0) — the #264 token-local residual: the text
 * over-accepts the inner {@code sealed} against javac-rejected source,
 * the structural read declines (the principled fail-closed);
 * <li>unicode-escaped {@code \u0073ealed}/{@code \u0066inal} parse
 * WITH the flags (probe: {@code sealed=true}, {@code flags=[final]}) —
 * JLS 3.3 coverage the text layer structurally cannot see;
 * <li>the unbalanced-paren header carries a parse error INSIDE the
 * header window (probe: headerErrors=1, permits dropped) — the
 * error-attribution decline (plan §4/§7), never an inferred clear.
 * </ul>
 *
 * <p>The 51 pinned cells of
 * {@code WildcardSameCompilationUnitExtendsTest} run UNCHANGED as the
 * no-flip contract; this class pins the sanctioned flips with their
 * receipts (each closes a #264 residual named in the cell).
 */
final class PermitsIndexBoundaryMigrationTest {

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

  /** The standard final-Usage fixture over one Base declaration. */
  private String usageOver(String usageModifiers, String baseDeclaration) {
    return "package demo;\n"
        + "import jakarta.ws.rs.Path;\n"
        + "import jakarta.ws.rs.*;\n"
        + "@jakarta.ws.rs.Path(\"/api\") " + usageModifiers
        + " class Usage extends Base {\n"
        + "  @Path(\"/items\") @jakarta.ws.rs.GET"
        + " public String h(String r) { return r; }\n"
        + "}\n"
        + baseDeclaration + " {\n"
        + "  public @interface Path { String value() default \"\"; }\n"
        + "}\n";
  }

  @Test
  void permitsCommaHoleDeclines() throws IOException {
    // The `permits Usage,` trailing hole: javac's zero-width malformed
    // entry (probe receipt) rejects the clause; the text slice drops
    // the empty token and admits — the malformed-semantics closure
    // (PLAN-368 §6 "malformed permits shapes: A,,B").
    Path root = root("permits-index-comma-hole");
    write(root, "demo/Usage.java",
        usageOver("public final",
            "sealed class Base permits Usage,"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("permits-index-comma-hole", root, "demo.Usage", "Path")
            .verdict(),
        "the trailing comma hole is javac-rejected (a zero-width"
            + " permits entry) — never admitted as [Usage]");
  }

  @Test
  void spacedNonSealedModifierDeclines() throws IOException {
    // The #264 token-local residual CLOSED: `non - sealed` is not the
    // non-sealed token (JLS 3.2); javac rejects the CU and the tree
    // carries NO modifier flag (probe receipt: the error sits before
    // the declaration, outside its header window). The text layer
    // over-accepted the inner `sealed` against javac-rejected source;
    // the structural extending-declaration modifier gate declines.
    Path root = root("permits-index-spaced-non-sealed");
    write(root, "demo/Usage.java",
        usageOver("public non - sealed",
            "sealed class Base permits Usage"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("permits-index-spaced-non-sealed", root, "demo.Usage",
            "Path").verdict(),
        "the spaced `non - sealed` form carries NO modifier flag — the"
            + " extending-declaration gate rejects (the text layer"
            + " over-accepted the inner `sealed`)");
  }

  @Test
  void unicodeEscapedSealedSuperclassAdmits() throws IOException {
    // JLS 3.3 NEW COVERAGE: `\u0073ealed` IS the sealed modifier
    // (escape translation precedes tokenization; probe: sealed=true).
    // The text layer cannot see it and rejected the real explicit
    // clause; the structural read admits the listed direct subtype.
    Path root = root("permits-index-unicode-sealed");
    write(root, "demo/Usage.java",
        usageOver("public final",
            "\\u0073ealed class Base permits Usage"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("permits-index-unicode-sealed", root, "demo.Usage", "Path")
            .verdict(),
        "the unicode-escaped sealed superclass's explicit clause is"
            + " REAL (javac parses \\u0073ealed as the modifier) — the"
            + " listed final direct subtype stays SHADOWED");
  }

  @Test
  void unbalancedParenHeaderDeclines() throws IOException {
    // The unbalanced-paren header (probe: headerErrors=1 INSIDE the
    // header window, the permits clause dropped by recovery): the
    // error-attribution decline (plan §4/§7) — the gate rejects on the
    // parse-error flag, never an inferred clear over the broken header.
    Path root = root("permits-index-unbalanced-paren");
    write(root, "demo/Usage.java",
        usageOver("public final",
            "sealed class Base extends Q) permits Usage"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("permits-index-unbalanced-paren", root, "demo.Usage",
            "Path").verdict(),
        "a parse error inside the header window makes every clause"
            + " read malformed — the gate rejects, never infers");
  }

  @Test
  void annotatedUnbalancedParenHeaderDeclines() throws IOException {
    // The fresh-eyes M2 closure: an annotation-ARRAY brace must not
    // truncate the header window (probe: the pre-fix window ended at
    // the annotation's '{' and the recovery error at the unbalanced
    // ')' went unattributed — headerErrors=0 where the unannotated
    // shape reports 1 — the false-DEFINITE direction). The
    // paren-shielded bodyOpening keeps the error inside the window
    // and the gate declines.
    Path root = root("permits-index-annotated-unbalanced-paren");
    write(root, "demo/Usage.java",
        usageOver("public final",
            "@SuppressWarnings({\"x\"}) sealed class Base extends Q)"
                + " permits Usage"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("permits-index-annotated-unbalanced-paren", root,
            "demo.Usage", "Path").verdict(),
        "the annotation-array brace is paren-shielded — the recovery"
            + " error at the unbalanced ')' stays inside the header"
            + " window and the gate declines");
  }

  @Test
  void unicodeEscapedFinalSiblingAdmitsInferred() throws IOException {
    // JLS 3.3 NEW COVERAGE on the INFERRED arm: `\u0066inal` IS the
    // final modifier (probe: flags=[final]) — the inferred-permits
    // modifier gate admits the direct subtype the text layer
    // structurally could not see.
    Path root = root("permits-index-unicode-final");
    write(root, "demo/Usage.java",
        usageOver("\\u0066inal", "\\u0073ealed class Base"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("permits-index-unicode-final", root, "demo.Usage", "Path")
            .verdict(),
        "the unicode-escaped final direct subtype satisfies the"
            + " inferred-permits modifier gate — the sealed superclass"
            + " without an explicit clause infers it");
  }
}
