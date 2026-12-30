package com.projectlightpath.analysis.java;

import static com.projectlightpath.analysis.java.AnnotationSurfaceMatrixSupport.write;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The #368 item-4 cells (PLAN-368 §5 item 4): the sibling-machinery
 * migration of {@code WildcardBindingUniverse} (siblingNamingKind /
 * classSiblingNaming / interfaceSiblingNaming /
 * siblingClauseKindsClean / inferredPermitsAdmit /
 * everyNamingSiblingAdmits) to the parse-only index facts, with the
 * textual arms retained as the R3 fallback. Every DISCRIMINATING cell
 * pins a verdict the TEXT layer gets wrong — the divergence class the
 * javac-first ruling names — and that the facts-first read closes:
 *
 * <ul>
 * <li>a TYPE-USE ANNOTATION on a supertype clause entry makes the name
 * textually invisible ({@code typeNames} keeps the whole
 * {@code "@Deprecated Base"} slice — the splitArguments/
 * stripBalancedGenericArguments receipts — so the sibling sweep never
 * sees the naming and mints a false SHADOWED over the error-typed CU);
 * javac's tree carries the clean name (probe receipts: ANNOTATED_TYPE
 * wraps the identifier; PARAMETERIZED_TYPE carries it as the type; an
 * annotation on the QUALIFIER renders into the MemberSelect slice, so
 * the dotted form is rebuilt from the tree parts);</li>
 * <li>a UNICODE-ESCAPED supertype name ({@code B\u0061se}) is the
 * spelled {@code Base} after JLS 3.3 escape translation — the text
 * tokenizer sees the raw backslash spelling and never matches;</li>
 * <li>the clause-kind gate over an ANNOTATED implements entry: javac
 * errors the CU ("interface expected here") through a name the text
 * arm cannot resolve and silently ignores (the #264 sibling-side
 * residual widening — the annotated shape must not ride the
 * classpath-blindness guard).</li>
 * </ul>
 *
 * <p>The no-flip CONTROLS pin the parity the swap must preserve
 * (generic bounds in the sibling clause, the local / member-of-local
 * sibling rejections, the modifier-carrying LEGAL sibling) and the 51
 * pinned cells of {@code WildcardSameCompilationUnitExtendsTest} run
 * UNCHANGED as the zero-flip contract.
 */
final class PermitsIndexSiblingMigrationTest {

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
   * The standard occurrence fixture: a final {@code Usage} extending
   * the given {@code Base} declaration, plus appended sibling
   * declarations. The sealed {@code Base} omits the permits clause, so
   * the occurrence rides the INFERRED arm — the sweep whose sibling
   * machinery item 4 migrates.
   */
  private String inferredOver(String baseDeclaration,
      String... siblings) {
    StringBuilder source = new StringBuilder(
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public final class Usage"
            + " extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + baseDeclaration + " {\n"
            + "  public @interface Path"
            + " { String value() default \"\"; }\n"
            + "}\n");
    for (String sibling : siblings) {
      source.append(sibling).append('\n');
    }
    return source.toString();
  }

  @Test
  void annotatedExtendsClauseNamesSibling() throws IOException {
    // The type-use-annotation closure: `extends @Deprecated Base` is
    // REAL Java — javac's tree carries the clean supertype name — but
    // the text tokenizer keeps the whole "@Deprecated Base" slice, so
    // the sibling is INVISIBLE to the sweep (naming NONE ⇒ skipped) and
    // the missing required modifier mints a false SHADOWED over the
    // javac-errored CU ("sealed, non-sealed or final modifiers
    // expected"). The facts-first naming sees the entry and the sweep
    // rejects — UNPROVABLE.
    Path root = root("sibling-annotated-extends");
    write(root, "demo/Usage.java",
        inferredOver("sealed class Base",
            "class Sib extends @Deprecated Base {}"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("sibling-annotated-extends", root, "demo.Usage", "Path")
            .verdict(),
        "an annotated extends entry NAMES the sealed superclass — the"
            + " unmodified sibling rejects the inferred sweep (the text"
            + " layer kept the whole @Deprecated slice and never saw"
            + " the naming)");
  }

  @Test
  void annotatedQualifiedExtendsClauseNamesSibling() throws IOException {
    // The ANNOTATION x QUALIFIED pairwise cell (PLAN-368 §6): the
    // package-relative spelling `Top.Base` under a type-use annotation
    // — the probe receipt: the annotation renders INTO the
    // MemberSelect slice, so the clean dotted form must be rebuilt
    // from the tree parts. Pre-swap the sibling is invisible and the
    // sweep mints SHADOWED.
    Path root = root("sibling-annotated-qualified");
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
            + "class S extends @Deprecated Top.Base {}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("sibling-annotated-qualified", root, "demo.Top$Usage",
            "Path").verdict(),
        "the annotated package-relative naming is REAL — the unmodified"
            + " sibling rejects the inferred sweep");

    // The modifier-carrying control: the LEGAL sibling keeps its
    // SHADOWED verdict — the facts-first naming must not over-reject.
    Path controlRoot = root("sibling-annotated-qualified-final");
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
            + "final class S extends @Deprecated Top.Base {}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("sibling-annotated-qualified-final", controlRoot,
            "demo.Top$Usage", "Path").verdict(),
        "the modifier-carrying sibling stays SHADOWED — visibility"
            + " without over-rejection");
  }

  @Test
  void annotatedImplementsClauseKindViolationRejects() throws IOException {
    // The clause-kind gate closure: `implements @Deprecated Usage`
    // names a CLASS where an interface is required — javac errors the
    // CU ("interface expected here"). The text arm cannot resolve the
    // "@Deprecated Usage" token and IGNORES it (the classpath-blindness
    // guard), so the sweep admits; the facts-first entry carries the
    // clean name, the resolution consult sees the class and the sweep
    // rejects — UNPROVABLE.
    Path root = root("sibling-annotated-kind-gate");
    write(root, "demo/Usage.java",
        inferredOver("sealed class Base",
            "final class Sib extends Base"
                + " implements @Deprecated Usage {}"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("sibling-annotated-kind-gate", root, "demo.Usage", "Path")
            .verdict(),
        "the annotated implements entry is a RESOLVABLE CLASS — the"
            + " clause-kind gate rejects (the text arm silently ignored"
            + " the unresolvable annotation-prefixed token)");
  }

  @Test
  void annotatedInterfaceExtendsClassRejects() throws IOException {
    // The interface-arm closure: `interface SibI extends @Deprecated
    // Base` extends a CLASS superclass — javac "interface expected
    // here" (the R351-F5 receipt shape). The text layer never sees the
    // naming (NONE ⇒ skipped) and mints SHADOWED; the facts-first
    // interface arm reads the ILLEGAL pairing and the sweep rejects.
    Path root = root("sibling-annotated-interface");
    write(root, "demo/Usage.java",
        inferredOver("sealed class Base",
            "interface SibI extends @Deprecated Base {}"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("sibling-annotated-interface", root, "demo.Usage", "Path")
            .verdict(),
        "an interface extending a class through an annotated entry is"
            + " error-typed — the ILLEGAL naming rejects the sweep");
  }

  @Test
  void unicodeEscapedSupertypeNameNamesSibling() throws IOException {
    // JLS 3.3 NEW COVERAGE on the sibling clause: `B\u0061se` IS the
    // `Base` supertype name (escape translation precedes
    // tokenization) — javac's IdentifierTree carries the folded name;
    // the text tokenizer sees the raw backslash spelling and never
    // matches. The unmodified sibling becomes visible to the sweep and
    // rejects — UNPROVABLE.
    Path root = root("sibling-unicode-escaped-name");
    write(root, "demo/Usage.java",
        inferredOver("sealed class Base",
            "class Sib extends B\\u0061se {}"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("sibling-unicode-escaped-name", root, "demo.Usage", "Path")
            .verdict(),
        "the unicode-escaped supertype spelling IS the sealed"
            + " superclass — the unmodified sibling rejects the inferred"
            + " sweep (the text layer saw the raw backslash spelling)");
  }

  @Test
  void genericBoundSiblingClauseKeepsParity() throws IOException {
    // The no-flip GENERIC-BOUNDS control (PLAN-368 §6, the javac-first
    // ruling's named failure mode): `extends Base<String>` renders the
    // WHOLE expression in the index, so the clean-name entry must equal
    // the text tokenizer's stripped `Base` token — the sweep sees the
    // sibling identically before and after the swap.
    Path root = root("sibling-generic-bounds");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public final class Usage"
            + " extends Base<String> {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base<T> {\n"
            + "  public @interface Path"
            + " { String value() default \"\"; }\n"
            + "}\n"
            + "class Sib extends Base<String> {}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("sibling-generic-bounds", root, "demo.Usage", "Path")
            .verdict(),
        "the generic-bounded unmodified sibling is visible to BOTH"
            + " layers — the sweep rejects before and after the swap");

    // The modifier-carrying control: the LEGAL generic sibling keeps
    // its SHADOWED verdict.
    Path controlRoot = root("sibling-generic-bounds-final");
    write(controlRoot, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public final class Usage"
            + " extends Base<String> {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "sealed class Base<T> {\n"
            + "  public @interface Path"
            + " { String value() default \"\"; }\n"
            + "}\n"
            + "final class Sib extends Base<String> {}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("sibling-generic-bounds-final", controlRoot, "demo.Usage",
            "Path").verdict(),
        "the modifier-carrying generic sibling stays SHADOWED");
  }

  @Test
  void localSiblingRejectsStructurally() throws IOException {
    // The DIRECT-LOCAL control (CodeRabbit round 1 nitpick: the
    // enclosure coverage is split so each shape is pinned
    // independently — the member-of-local ancestor-propagation shape
    // rides its own cell below): a sibling that IS a local class is
    // barred from extending a sealed class (JLS 8.1.1.2 / the r11-2
    // receipt: "local classes must not extend sealed classes" — no
    // canonical name). The textual locallyEnclosed walk and the parsed
    // locallyEnclosed fact reject identically.
    Path root = root("sibling-local-parity");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public final class Usage"
            + " extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  void m() {\n"
            + "    class Sib extends Base {}\n"
            + "  }\n"
            + "}\n"
            + "sealed class Base {\n"
            + "  public @interface Path"
            + " { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("sibling-local-parity", root, "demo.Usage", "Path")
            .verdict(),
        "a local sibling rejects the inferred sweep — the parsed"
            + " locallyEnclosed fact and the textual containment walk"
            + " agree");
  }

  @Test
  void memberOfLocalSiblingRejectsStructurally() throws IOException {
    // The MEMBER-OF-LOCAL control (CodeRabbit round 1 nitpick, the
    // split's second arm): a sibling nested INSIDE a local class is
    // barred from extending a sealed class through ANCESTOR
    // PROPAGATION (the containment chain passes through the local;
    // the parsed fact: an enclosing ClassTree parses as LOCAL
    // nesting) — exercised independently of the direct-local shape.
    Path root = root("sibling-member-of-local-parity");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public final class Usage"
            + " extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  void m() {\n"
            + "    class L { final class Sib2 extends Base {} }\n"
            + "  }\n"
            + "}\n"
            + "sealed class Base {\n"
            + "  public @interface Path"
            + " { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("sibling-member-of-local-parity", root, "demo.Usage",
            "Path").verdict(),
        "a member-of-local sibling rejects the inferred sweep through"
            + " ancestor propagation — independently of the"
            + " direct-local shape");
  }

  @Test
  void anonymousEnclosedEntryNeverResolves() throws IOException {
    // The review F-1 end-to-end pin (the M1 widening's false-DEFINITE
    // closure): a permits entry whose only render-match is a class
    // inside an ANONYMOUS body — javac rejects the whole hierarchy (a
    // no-canonical-name class cannot be permitted, JLS 6.7), so the
    // verdict must be UNPROVABLE. Pre-fix, the textual local gate
    // never saw the anonymous enclosure, the dotted form matched the
    // entry, and the walk minted SHADOWED over the rejected CU (the
    // probe receipt: Deep inside 'new Object() { ... }' parses
    // locallyEnclosed=true; reverting the local gates to the textual
    // walk fails this cell).
    Path root = root("sibling-anonymous-enclosed-entry");
    write(root, "demo/Top.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") class Top {\n"
            + "  public static final class Usage extends Base {\n"
            + "    @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "  }\n"
            + "  void m() {\n"
            + "    new Object() { final class Deep extends Base {} };\n"
            + "  }\n"
            + "}\n"
            + "sealed class Base permits Top.Usage, Top.Deep {\n"
            + "  public @interface Path { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("sibling-anonymous-enclosed-entry", root, "demo.Top$Usage",
            "Path").verdict(),
        "the anonymous-enclosed entry has no canonical name — the"
            + " permits list never resolves it and the walk abstains"
            + " (pre-fix: the textual local gate missed the enclosure"
            + " and minted SHADOWED over the javac-rejected CU)");
  }

  @Test
  void annotatedSealedSuperinterfaceSatisfiesNonSealed() throws IOException {
    // The fresh-eyes M3 closure (the occurrence-side twin of the
    // item-4 sibling kind gate): a NON-SEALED occurrence IMPLEMENTING
    // a sealed interface through a type-use annotation — legal Java,
    // javac carries the clean name — was textually INVISIBLE (the
    // implements token sliced to the unresolvable "@Deprecated Base")
    // and the non-sealed edge gate over-declined a legal hierarchy.
    // The parsed implements entries carry the name and the gate
    // passes — SHADOWED.
    Path root = root("sibling-annotated-sealed-superinterface");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public non-sealed class"
            + " Usage extends Base implements @Deprecated I {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "class Base {\n"
            + "  public @interface Path"
            + " { String value() default \"\"; }\n"
            + "}\n"
            + "sealed interface I permits Usage {\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("sibling-annotated-sealed-superinterface", root,
            "demo.Usage", "Path").verdict(),
        "the annotated implements entry NAMES the sealed interface —"
            + " the non-sealed modifier is satisfied and the inherited"
            + " member flows (the text layer kept the whole @Deprecated"
            + " slice and over-declined)");
  }

  @Test
  void extendsArraySiblingRejectsTheInferredSweep() throws IOException {
    // Probe P6 (pinned 17.0.21.1+2): `class Sib extends Base[]
    // implements SI` parses CLEAN and javac attribution-rejects the CU
    // ("unexpected type / found: p.Base[]") — the never-admitted extends
    // entry beside a clean implements. Today the array entry is
    // non-extractable, the naming consult reads NONE and the sibling is
    // silently SKIPPED — the sweep admits over the error-typed CU
    // (SHADOWED). The sibling pre-check must REJECT, never silently
    // exclude: UNPROVABLE.
    Path root = root("sibling-extends-array");
    write(root, "demo/Usage.java",
        inferredOver("sealed class Base",
            "interface SI {}",
            "class Sib extends Base[] implements SI {}"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("sibling-extends-array", root, "demo.Usage", "Path")
            .verdict(),
        "a sibling whose extends clause carries an ARRAY is"
            + " attribution-rejected source — the sweep must reject,"
            + " never silently skip the rejector");
  }

  @Test
  void wildcardImplementsSiblingRejectsTheInferredSweep() throws IOException {
    // The wildcard lane of the same pre-check: `class Sib implements
    // I<?>` is attribution-rejected (P3 — the entry is extractable, so
    // today the naming consult SEES `I`, reads NONE and skips; after the
    // EXCLUDE reroute it would be INVISIBLE, still skipped). Either way
    // a silently skipped rejector admits the sweep over error-typed
    // source — the pre-check must REJECT: UNPROVABLE.
    Path root = root("sibling-wildcard-implements");
    write(root, "demo/Usage.java",
        inferredOver("sealed class Base",
            "interface I {}",
            "class Sib implements I<?> {}"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("sibling-wildcard-implements", root, "demo.Usage", "Path")
            .verdict(),
        "a sibling whose implements clause carries a WILDCARD is"
            + " attribution-rejected source — the sweep must reject,"
            + " never silently skip the rejector");
  }

  @Test
  void wildcardImplementsNamingAClassKeepsRejecting() throws IOException {
    // The EXCLUDE-reroute regression control: `implements Base<?>` names
    // the sealed CLASS where an interface is required. The clause-kind
    // gate never sees the entry (admissibleEntries drops it) — the
    // rejector is the never-admitted PRE-CHECK; an EXCLUDE reroute
    // without it would read the sibling kind-clean and admit over
    // error-typed source. UNPROVABLE throughout.
    Path root = root("sibling-wildcard-kind-gate");
    write(root, "demo/Usage.java",
        inferredOver("sealed class Base",
            "final class Sib extends Base implements Base<?> {}"));
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("sibling-wildcard-kind-gate", root, "demo.Usage", "Path")
            .verdict(),
        "the wildcard entry naming a CLASS keeps the rejection — the"
            + " never-admitted pre-check fires before the naming"
            + " consult can see the entry (the EXCLUDE reroute alone"
            + " would make it invisible and read kind-clean — the"
            + " fail-open this control pins)");
  }

  @Test
  void neverAdmittedPermitsCandidateDoesNotValidateMembership()
      throws IOException {
    // The permits-lane pin: a permitted member whose NON-PAIRED clause
    // carries a NEVER-ADMITTED entry (`final class Other extends Base
    // implements I<?>` — parse-clean, attribution-rejected whole-CU)
    // never validates as a member of the sealed hierarchy: the entry
    // reads UNRESOLVABLE and the reverse coverage breaks (UNPROVABLE;
    // the clean twin mints SHADOWED). The abstention flows through the
    // entry-validation consult's gated clause prologue
    // (extendsClauseOfFacts' class-kind implements gate) plus the
    // candidate's own never-admitted pre-check — the permits lane must
    // stay fail-closed like its four sibling lanes.
    Path root = root("permits-candidate-never-admitted");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public final class"
            + " Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "final class Other extends Base implements I<?> {}\n"
            + "interface I {}\n"
            + "sealed class Base permits Usage, Other {\n"
            + "  public @interface Path"
            + " { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.UNPROVABLE,
        seam("permits-candidate-never-admitted", root, "demo.Usage",
            "Path").verdict(),
        "a permitted member whose non-paired clause carries a"
            + " never-admitted entry is attribution-rejected source —"
            + " its membership identity is unestablishable, the permits"
            + " entry never resolves, and the reverse coverage breaks"
            + " (never a membership fact over an error-typed CU)");
  }

  @Test
  void cleanPermitsCandidateStillValidatesMembership() throws IOException {
    // The over-rejection control for the never-admitted pre-check: the
    // CLEAN twin of neverAdmittedPermitsCandidateDoesNotValidateMembership
    // — a permitted member whose clauses carry NO never-admitted entry
    // still validates, completing the reverse coverage: SHADOWED. The
    // pre-check must reject only the never-admitted shape, never the
    // legal hierarchy.
    Path root = root("permits-candidate-clean");
    write(root, "demo/Usage.java",
        "package demo;\n"
            + "import jakarta.ws.rs.Path;\n"
            + "import jakarta.ws.rs.*;\n"
            + "@jakarta.ws.rs.Path(\"/api\") public final class"
            + " Usage extends Base {\n"
            + "  @Path(\"/items\") @jakarta.ws.rs.GET"
            + " public String h(String r) { return r; }\n"
            + "}\n"
            + "final class Other extends Base implements I {}\n"
            + "interface I {}\n"
            + "sealed class Base permits Usage, Other {\n"
            + "  public @interface Path"
            + " { String value() default \"\"; }\n"
            + "}\n");
    Assertions.assertEquals(
        WildcardBindingResolution.Verdict.SHADOWED,
        seam("permits-candidate-clean", root, "demo.Usage", "Path")
            .verdict(),
        "the clean permitted member validates — the never-admitted"
            + " pre-check must not over-reject the legal hierarchy");
  }
}
