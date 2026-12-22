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
        + "sealed interface Base permits " + permitsClause + " {\n"
        + "  @interface Path { String value() default \"\"; }\n"
        + "}\n";
  }

  @Test
  void annotatedCandidateClauseValidatesEntry() throws IOException {
    // The candidate-side closure (the over-decline direction): the
    // occurrence IMPLEMENTS the sealed interface through a type-use
    // annotation — legal Java, javac carries the clean name — but the
    // textual entry validation slices the implements clause into the
    // unresolvable "@Deprecated Base" token, the entry never validates,
    // and the explicit permits list abstains (UNPROVABLE over a legal
    // hierarchy). The facts-first candidate read sees the naming and
    // the listed direct subtype stays SHADOWED.
    Path root = root("qualified-annotated-candidate");
    write(root, "demo/Usage.java",
        explicitOver("Usage", "implements @Deprecated Base"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("qualified-annotated-candidate", root, "demo.Usage",
            "Path").verdict(),
        "an annotated implements entry NAMES the sealed interface — the"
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
        explicitOver("Usage", "implements B\\u0061se"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("qualified-unicode-candidate", root, "demo.Usage",
            "Path").verdict(),
        "the unicode-escaped implements spelling NAMES the sealed"
            + " interface — the listed final direct subtype validates"
            + " and stays SHADOWED");
  }

  @Test
  void brokenCandidateHeaderNeverValidatesEntry() throws IOException {
    // The T-4 uniform empty-slice rule, candidate side: a broken
    // candidate header (`implements Base<`) never validates an entry —
    // the plan §4 error-attribution rule generalized to the candidate
    // (a parse error inside the candidate's header window makes its
    // clause reads malformed). javac rejects the CU either way; the
    // verdict is UNPROVABLE before and after the swap.
    Path root = root("qualified-broken-candidate");
    write(root, "demo/Usage.java",
        explicitOver("Usage", "implements Base<"));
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
        explicitOver("demo.Usage", "implements Base"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("qualified-entry-admits", root, "demo.Usage", "Path")
            .verdict(),
        "the qualified permits entry resolves by its dotted form — the"
            + " listed final direct subtype stays SHADOWED");
  }
}
