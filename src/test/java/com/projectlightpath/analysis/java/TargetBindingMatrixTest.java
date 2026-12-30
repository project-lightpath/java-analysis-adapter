package com.projectlightpath.analysis.java;

import static com.projectlightpath.analysis.java.TargetBindingResolver.Outcome.AMBIGUOUS;
import static com.projectlightpath.analysis.java.TargetBindingResolver.Outcome.RESOLVED;
import static com.projectlightpath.analysis.java.TargetBindingResolver.Outcome.UNPROVEN;
import static com.projectlightpath.analysis.java.TargetBindingResolver.Outcome.UNRESOLVED;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.stream.Stream;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * The {@code @Target} binding-resolution truth table: the 22
 * named discriminating cells plus the 39-row agreeing lane — one row
 * per battery cell, fixtures transcribed VERBATIM (mechanical copies
 * of the battery's Decl/Use/aux sources under
 * {@code src/test/resources/target-matrix/<id>/}, resolved from the
 * source tree per the repo's fixture convention).
 *
 * <p>RED discipline: {@link TargetBindingResolver}'s stub resolves
 * every name to the real binding — the closed loop's false-DEFINITE
 * mirror — so every cell asserting a not-real / ambiguous / unproven
 * / absent outcome FAILS at RED, and the real-binding controls pass.
 */
final class TargetBindingMatrixTest {

  @TempDir
  Path temp;

  private static Path resource(String id) {
    return Path.of("src/test/resources/target-matrix").resolve(id);
  }

  private SourceMetadataScanner scanner(String id, Path sourceRoot) {
    AnalysisContext.Builder builder = AnalysisContext.builder()
        .id(id + "-binding")
        .framework(AnalysisContext.Framework.QUARKUS)
        .frameworkVersion("3.40.1")
        .fixtureId("wildcard-428-binding")
        .javaRelease(21)
        .repositoryRoot(temp)
        .applicationClasses(temp.resolve(id + "-binding/absent-classes"))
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

  private TargetBindingResolver.Binding probe(String id, String spelling)
      throws IOException {
    Path sourceRoot = temp.resolve(id + "-binding/src/main/java");
    try (Stream<Path> walk = Files.walk(resource(id))) {
      walk.filter(f -> f.toString().endsWith(".java")).forEach(f -> {
        try {
          Path dest = sourceRoot.resolve(resource(id).relativize(f));
          Files.createDirectories(dest.getParent());
          Files.copy(f, dest, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
          throw new UncheckedIOException(e);
        }
      });
    }
    SourceMetadataScanner scan = scanner(id, sourceRoot);
    String decl = Files.readString(resource(id).resolve("Decl.java"));
    return TargetBindingResolver.resolve(scan,
        PermitsAstIndex.parse(decl), spelling);
  }

  private static void assertBinding(String id, String spelling,
      TargetBindingResolver.Outcome outcome, boolean real,
      TargetBindingResolver.Binding binding) {
    Assertions.assertEquals(outcome, binding.outcome(),
        id + " (" + spelling + "): expected outcome " + outcome);
    Assertions.assertEquals(real, binding.real(),
        id + " (" + spelling + "): expected real=" + real);
    // Identity spot-check: a RESOLVED binding must carry a non-null
    // identity (the evidence chain names the claimant); a
    // non-RESOLVED binding must carry null.
    if (outcome == TargetBindingResolver.Outcome.RESOLVED) {
      Assertions.assertNotNull(binding.identity(),
          id + " (" + spelling + "): RESOLVED must carry identity");
    } else {
      Assertions.assertNull(binding.identity(),
          id + " (" + spelling + "): non-RESOLVED must not carry"
              + " identity");
    }
    // Evidence spot-check: every binding carries an evidence chain.
    Assertions.assertNotNull(binding.evidence(),
        id + " (" + spelling + "): the evidence chain is present");
  }

  // ------------------------------------------------------------------
  // The 22 discriminating cells (the disagree census — every
  // current-side classification probe-confirmed at 2b3992c3).
  // ------------------------------------------------------------------

  /** N1 (e02): a single-type import of a user-enum ElementType resolves NOT-real — the qualifier is binding-blind no longer. */
  @Test
  void n1UserEnumElementTypeImportResolvesNotReal() throws IOException {
    assertBinding("e02", "ElementType", RESOLVED, false,
        probe("e02", "ElementType"));
  }

  /** N2 (e02b): a user-class ElementType with a field alias resolves NOT-real. */
  @Test
  void n2UserClassElementTypeAliasResolvesNotReal() throws IOException {
    assertBinding("e02b", "ElementType", RESOLVED, false,
        probe("e02b", "ElementType"));
  }

  /** N3 (e03): a same-CU user enum ElementType resolves NOT-real. */
  @Test
  void n3SameCuUserEnumElementTypeResolvesNotReal() throws IOException {
    assertBinding("e03", "ElementType", RESOLVED, false,
        probe("e03", "ElementType"));
  }

  /** N4 (e04): a same-package user enum ElementType (another CU) resolves NOT-real. */
  @Test
  void n4SamePackageUserEnumElementTypeResolvesNotReal()
      throws IOException {
    assertBinding("e04", "ElementType", RESOLVED, false,
        probe("e04", "ElementType"));
  }

  /** N5 (e07): an absent ElementType binding is UNRESOLVED — never a vacuous real. */
  @Test
  void n5ElementTypeAbsentResolvesUnresolved() throws IOException {
    assertBinding("e07", "ElementType", UNRESOLVED, false,
        probe("e07", "ElementType"));
  }

  /** N11 (t17): a same-CU member class Target beats the on-demand supply — resolves NOT-real. */
  @Test
  void n11SameCuMemberTargetBeatsOnDemand() throws IOException {
    assertBinding("t17", "Target", RESOLVED, false,
        probe("t17", "Target"));
  }

  /** N12 (m08): an enclosing-class field TYPE_USE shadows the single-static import — resolves NOT-real. */
  @Test
  void n12EnclosingFieldTypeUseShadowsStaticImport() throws IOException {
    assertBinding("m08", "TYPE_USE", RESOLVED, false,
        probe("m08", "TYPE_USE"));
  }

  /** N13 (m03): the wildcard static import of the real enum supplies the real constant — the false retain closes. */
  @Test
  void n13WildcardStaticImportSuppliesReal() throws IOException {
    assertBinding("m03", "TYPE_USE", RESOLVED, true,
        probe("m03", "TYPE_USE"));
  }

  /** Extension (t21): a same-CU top-level Target beats the single-type import — resolves NOT-real. */
  @Test
  void t21SameCuTopLevelTargetBeatsImport() throws IOException {
    assertBinding("t21", "Target", RESOLVED, false,
        probe("t21", "Target"));
  }

  /** Extension (t22): a same-CU member Target beats the single-type import — resolves NOT-real. */
  @Test
  void t22SameCuMemberTargetBeatsImport() throws IOException {
    assertBinding("t22", "Target", RESOLVED, false,
        probe("t22", "Target"));
  }

  /** Extension (t23): a single-level inherited member Target beats the single-type import — resolves NOT-real. */
  @Test
  void t23InheritedMemberTargetBeatsImport() throws IOException {
    assertBinding("t23", "Target", RESOLVED, false,
        probe("t23", "Target"));
  }

  /** Extension (t26): a type parameter named Target shadows the single-type import — resolves NOT-real. */
  @Test
  void t26TypeParameterTargetShadowsImport() throws IOException {
    assertBinding("t26", "Target", RESOLVED, false,
        probe("t26", "Target"));
  }

  /** Extension (t28): the scope-chain middle link — an enclosing class's member Target beats the import — resolves NOT-real. */
  @Test
  void t28EnclosingMemberTargetBeatsImport() throws IOException {
    assertBinding("t28", "Target", RESOLVED, false,
        probe("t28", "Target"));
  }

  /** Extension (e08): a single-level inherited member ElementType beats the real import — resolves NOT-real. */
  @Test
  void e08InheritedMemberElementTypeBeatsImport() throws IOException {
    assertBinding("e08", "ElementType", RESOLVED, false,
        probe("e08", "ElementType"));
  }

  /** Extension (e09): an on-demand USER package supplying the qualifier resolves NOT-real. */
  @Test
  void e09OnDemandUserPackageElementTypeNotReal() throws IOException {
    assertBinding("e09", "ElementType", RESOLVED, false,
        probe("e09", "ElementType"));
  }

  /** Extension (e09b): both on-demands supplying the qualifier is AMBIGUOUS. */
  @Test
  void e09bBothOnDemandsElementTypeAmbiguous() throws IOException {
    assertBinding("e09b", "ElementType", AMBIGUOUS, false,
        probe("e09b", "ElementType"));
  }

  /** Extension (e10): a same-CU member ElementType beats the on-demand supply — resolves NOT-real. */
  @Test
  void e10SameCuMemberElementTypeBeatsOnDemand() throws IOException {
    assertBinding("e10", "ElementType", RESOLVED, false,
        probe("e10", "ElementType"));
  }

  /** Extension (e11): an in-scope field named ElementType captures the qualifier's expression position — resolves NOT-real. */
  @Test
  void e11InScopeFieldElementTypeCapturesQualifier() throws IOException {
    assertBinding("e11", "ElementType", RESOLVED, false,
        probe("e11", "ElementType"));
  }

  /** Extension (e12): an inherited field named ElementType captures the qualifier — resolves NOT-real. */
  @Test
  void e12InheritedFieldElementTypeCapturesQualifier()
      throws IOException {
    assertBinding("e12", "ElementType", RESOLVED, false,
        probe("e12", "ElementType"));
  }

  /** Extension (e13): the crossed arm — a single-STATIC member-type ElementType import resolves NOT-real (the 7.5.3 collapse). */
  @Test
  void e13SingleStaticMemberTypeElementTypeNotReal() throws IOException {
    assertBinding("e13", "ElementType", RESOLVED, false,
        probe("e13", "ElementType"));
  }

  /** Extension (e14): a type parameter named ElementType captures the qualifier's type-fallback — resolves NOT-real. */
  @Test
  void e14TypeParameterElementTypeCapturesFallback() throws IOException {
    assertBinding("e14", "ElementType", RESOLVED, false,
        probe("e14", "ElementType"));
  }

  /** Extension (m09): a single-level inherited field TYPE_USE shadows the single-static import — resolves NOT-real. */
  @Test
  void m09InheritedFieldTypeUseShadowsStaticImport() throws IOException {
    assertBinding("m09", "TYPE_USE", RESOLVED, false,
        probe("m09", "TYPE_USE"));
  }

  // ------------------------------------------------------------------
  // The synthesis fix-batch cells.
  // ------------------------------------------------------------------

  /** A1 (t30): an unwalked on-demand competitor makes the supply UNPROVEN — never a walked-claimant real. */
  @Test
  void t30UnwalkedOnDemandCompetitorUnproven() throws IOException {
    assertBinding("t30", "Target", UNPROVEN, false,
        probe("t30", "Target"));
  }

  /** A7 (t31): a suffix annotation (@MyTarget) never mints a use — the real @Target resolves. */
  @Test
  void t31SuffixAnnotationNeverMintsUse() throws IOException {
    assertBinding("t31", "Target", RESOLVED, true,
        probe("t31", "Target"));
  }

  /** A7 (t32): a @MyTarget-only unit spells no Target use — UNRESOLVED, never a fabricated claimant. */
  @Test
  void t32MyTargetOnlyUnitResolvesUnresolved() throws IOException {
    assertBinding("t32", "Target", UNRESOLVED, false,
        probe("t32", "Target"));
  }

  /** B1 (t33): the declaring @interface's OWN member Target never claims at its header (JLS 6.3). */
  @Test
  void t33OwnMemberTargetNeverClaims() throws IOException {
    assertBinding("t33", "Target", RESOLVED, true,
        probe("t33", "Target"));
  }

  /** B2 (t34): a LOCAL class Target in the enclosing chain's method never claims (block scope). */
  @Test
  void t34LocalClassTargetNeverClaims() throws IOException {
    assertBinding("t34", "Target", RESOLVED, true,
        probe("t34", "Target"));
  }

  /** B2 (t35): an ANONYMOUS-member Target never claims. */
  @Test
  void t35AnonymousMemberTargetNeverClaims() throws IOException {
    assertBinding("t35", "Target", RESOLVED, true,
        probe("t35", "Target"));
  }

  /** B1 (e17): the declaring @interface's OWN member enum ElementType never claims at its header. */
  @Test
  void e17OwnMemberElementTypeNeverClaims() throws IOException {
    assertBinding("e17", "ElementType", RESOLVED, true,
        probe("e17", "ElementType"));
  }

  /** C2 pin (e18): a FULLY-QUALIFIED USER qualifier resolves NOT-real — the bypass never returns real unconditionally. */
  @Test
  void e18QualifiedUserQualifierResolvesNotReal() throws IOException {
    assertBinding("e18", "p2.ElementType", RESOLVED, false,
        probe("e18", "p2.ElementType"));
  }

  /** A6 (m17): the QUALIFIED member binds through its real qualifier — the alias single-static import is irrelevant. */
  @Test
  void m17QualifiedMemberBindsThroughRealQualifier() throws IOException {
    assertBinding("m17", "TYPE_USE", RESOLVED, true,
        probe("m17", "TYPE_USE"));
  }

  /** A6 (m18): the QUALIFIED member binds through its USER qualifier — the real single-static import never supplies. */
  @Test
  void m18QualifiedMemberBindsThroughUserQualifier()
      throws IOException {
    assertBinding("m18", "TYPE_USE", RESOLVED, false,
        probe("m18", "TYPE_USE"));
  }

  /** A6 (m20): a real qualifier with a BOGUS member — no known real constant, UNRESOLVED. */
  @Test
  void m20BogusMemberResolvesUnresolved() throws IOException {
    assertBinding("m20", "BOGUS", UNRESOLVED, false,
        probe("m20", "BOGUS"));
  }

  /** B1 (m21): the declaring @interface's OWN constant field never claims at its header — the static import supplies. */
  @Test
  void m21OwnConstantFieldNeverClaims() throws IOException {
    assertBinding("m21", "TYPE_USE", RESOLVED, true,
        probe("m21", "TYPE_USE"));
  }

  /** Re-synthesis HIGH (t36): the qualifier spelled as the annotation name (@Target(Target.TYPE_USE)) — no member binding exists, UNRESOLVED never a fabricated real. */
  @Test
  void t36TargetQualifierMemberResolvesUnresolved() throws IOException {
    assertBinding("t36", "TYPE_USE", UNRESOLVED, false,
        probe("t36", "TYPE_USE"));
  }

  /** Re-synthesis (t37): the target-spelling collision with an obscuring field — the qualifier resolves through the type lane (fields never capture a type position) and declares no member binding, UNRESOLVED. */
  @Test
  void t37FieldQualifierMemberResolvesUnresolved() throws IOException {
    assertBinding("t37", "TYPE_USE", UNRESOLVED, false,
        probe("t37", "TYPE_USE"));
  }

  /** Re-synthesis MEDIUM (m22): THREE walked files sharing the supplier FQN — the poisoned key abstains, UNPROVEN never binds the third. */
  @Test
  void m22TripleDuplicateSupplierAbstains() throws IOException {
    assertBinding("m22", "TYPE_USE", UNPROVEN, false,
        probe("m22", "TYPE_USE"));
  }

  /** Confirming-pass pin (m23): a FIELD qualifier has no member namespace — the member resolves UNRESOLVED, never a fabricated identity. */
  @Test
  void m23FieldQualifierMemberResolvesUnresolved() throws IOException {
    assertBinding("m23", "TYPE_USE", UNRESOLVED, false,
        probe("m23", "TYPE_USE"));
  }

  /** C1: a degraded scope collection is UNPROVEN with honest evidence — never decided-absent (the degrade-the-fact rule). */
  @Test
  void degradedScopeCollectionIsUnproven() {
    PermitsAstIndex.UnitFacts degraded = new PermitsAstIndex.UnitFacts(
        java.util.List.of(), java.util.List.of(), false,
        TargetScopeCollector.TargetScopeFacts.DEGRADED);
    TargetBindingResolver.Binding binding =
        TargetBindingResolver.resolve(null, degraded, "Target");
    Assertions.assertEquals(TargetBindingResolver.Outcome.UNPROVEN,
        binding.outcome(),
        "the degraded fact is unproven, never decided-absent");
    Assertions.assertTrue(binding.evidence().contains("degraded"),
        "the evidence names the degradation, never fabricating"
            + " a no-use claim");
  }

  // ------------------------------------------------------------------
  // The import-supply and superclass-resolution cells (every
  // supplier-consult fix pinned; see the commit history).
  // ------------------------------------------------------------------

  /** CR1: a single-static import of a FIELD never claims a type position (JLS 6.4.1 namespaces). */
  @Test
  void cr1StaticFieldImportNeverClaimsTypePosition() throws IOException {
    assertBinding("cr1", "Target", UNRESOLVED, false,
        probe("cr1", "Target"));
  }

  /** CR2: the real enum's static-on-demand supplies only its declared constants — BOGUS is UNRESOLVED. */
  @Test
  void cr2BogusMemberNeverSuppliedByRealEnum() throws IOException {
    assertBinding("cr2", "BOGUS", UNRESOLVED, false,
        probe("cr2", "BOGUS"));
  }

  /** CR3: two walked static-on-demand suppliers both declaring the member is AMBIGUOUS — never first-wins. */
  @Test
  void cr3TwoStaticOnDemandSuppliersAreAmbiguous() throws IOException {
    assertBinding("cr3", "TYPE_USE", AMBIGUOUS, false,
        probe("cr3", "TYPE_USE"));
  }

  /** CR4: a parse-failed unit is UNPROVEN — never decided-absent. */
  @Test
  void cr4ParseFailedUnitIsUnproven() throws IOException {
    assertBinding("cr4", "Target", UNPROVEN, false,
        probe("cr4", "Target"));
  }

  /** CR5: a private superclass field is never inherited — the inherited rung filters it. */
  @Test
  void cr5PrivateSuperclassFieldNotInherited() throws IOException {
    assertBinding("cr5", "TYPE_USE", UNRESOLVED, false,
        probe("cr5", "TYPE_USE"));
  }

  /** CR6: a parameterized extends clause still resolves the superclass — its member type claims. */
  @Test
  void cr6ParameterizedExtendsResolvesSuperclass() throws IOException {
    assertBinding("cr6", "Target", RESOLVED, false,
        probe("cr6", "Target"));
  }

  /** CR7: a secondary top-level superclass keys by its OWN FQN — the member type claims. */
  @Test
  void cr7SecondaryTopLevelSuperclassKeysByFqn() throws IOException {
    assertBinding("cr7", "Target", RESOLVED, false,
        probe("cr7", "Target"));
  }

  /** CR8: a single-static import of a NON-STATIC public field never supplies (JLS 7.5.4). */
  @Test
  void cr8NonStaticFieldNeverSuppliedByStaticImport()
      throws IOException {
    assertBinding("cr8", "TYPE_USE", UNRESOLVED, false,
        probe("cr8", "TYPE_USE"));
  }

  /** CR9: a single-static import from an UNWALKED holder withholds — UNPROVEN, never a decided claim. */
  @Test
  void cr9UnwalkedSingleStaticHolderWithholds() throws IOException {
    assertBinding("cr9", "TYPE_USE", UNPROVEN, false,
        probe("cr9", "TYPE_USE"));
  }

  /** CR10: the inner owner's INHERITED field beats the outer owner's DECLARED one — asserted on identity. */
  @Test
  void cr10InnerInheritedFieldBeatsOuterDeclared() throws IOException {
    TargetBindingResolver.Binding binding = probe("cr10", "TYPE_USE");
    assertBinding("cr10", "TYPE_USE", RESOLVED, false, binding);
    Assertions.assertEquals("field p1.Base.TYPE_USE", binding.identity(),
        "the inner owner's INHERITED field wins — javac walks scopes"
            + " innermost-first, declared-after-inherited only within"
            + " one scope");
  }

  /** CR11: a bare real-enum member other than TYPE_USE (MODULE) is real — the real FQN follows the spelling. */
  @Test
  void cr11BareRealEnumModuleIsReal() throws IOException {
    assertBinding("cr11", "MODULE", RESOLVED, true,
        probe("cr11", "MODULE"));
  }

  /** CR12: an escape-folded sentinel import withholds — UNPROVEN, never a decided claim. */
  @Test
  void cr12FoldedSentinelImportWithholds() throws IOException {
    assertBinding("cr12", "Target", UNPROVEN, false,
        probe("cr12", "Target"));
  }

  /** CR13: a member through an UNWALKED external qualifier withholds — UNPROVEN, never a decided not-real. */
  @Test
  void cr13UnwalkedExternalQualifierWithholds() throws IOException {
    assertBinding("cr13", "TYPE_USE", UNPROVEN, false,
        probe("cr13", "TYPE_USE"));
  }

  /** CR14: a resolved single-static claimant beside an UNWALKED competitor withholds (the t30 poison rule). */
  @Test
  void cr14UnwalkedSingleStaticCompetitorPoisons()
      throws IOException {
    assertBinding("cr14", "TYPE_USE", UNPROVEN, false,
        probe("cr14", "TYPE_USE"));
  }

  /** CR15: an unwalked single-static TYPE import withholds — never a fall-through to the weaker on-demand supply. */
  @Test
  void cr15UnwalkedSingleStaticTypeImportWithholds()
      throws IOException {
    assertBinding("cr15", "Target", UNPROVEN, false,
        probe("cr15", "Target"));
  }

  /** CR16: the real enum's static-on-demand supplies NO member types — the java.lang.annotation package supply decides. */
  @Test
  void cr16RealEnumMemberTypeSupplyIsEmpty() throws IOException {
    assertBinding("cr16", "Target", RESOLVED, true,
        probe("cr16", "Target"));
  }

  /** CR17: a non-static (inner) nested type is never supplied by a static-on-demand import. */
  @Test
  void cr17InnerNestedTypeNeverSupplied() throws IOException {
    assertBinding("cr17", "Target", UNRESOLVED, false,
        probe("cr17", "Target"));
  }

  /** CR18: an interface field is implicitly public static final — a legal static-import supply. */
  @Test
  void cr18InterfaceFieldIsImplicitlyPublicStatic()
      throws IOException {
    assertBinding("cr18", "TYPE_USE", RESOLVED, false,
        probe("cr18", "TYPE_USE"));
  }

  /** CR19: the inner owner's MEMBER TYPE beats the outer owner's TYPE PARAMETER — identity-asserted. */
  @Test
  void cr19InnerMemberTypeBeatsOuterTypeParameter()
      throws IOException {
    TargetBindingResolver.Binding binding = probe("cr19", "Target");
    assertBinding("cr19", "Target", RESOLVED, false, binding);
    Assertions.assertEquals("p.Outer.Inner.Target",
        binding.identity(),
        "the inner owner's member type wins — javac walks scopes"
            + " innermost-first, type-parameter-first only within"
            + " one scope");
  }

  /** CR20: a WALKED on-demand package's superclass supply resolves — its member type claims, never a false real. */
  @Test
  void cr20OnDemandSuperclassSupplyResolves() throws IOException {
    TargetBindingResolver.Binding binding = probe("cr20", "Target");
    assertBinding("cr20", "Target", RESOLVED, false, binding);
    Assertions.assertEquals("bases.Base.Target", binding.identity(),
        "the on-demand-supplied superclass's member type claims —"
            + " never the real java.lang.annotation.Target");
  }

  /** CR21: a wildcard-carrying extends still establishes the superclass binding — the member type claims. */
  @Test
  void cr21WildcardSuperclassStillBinds() throws IOException {
    assertBinding("cr21", "Target", RESOLVED, false,
        probe("cr21", "Target"));
  }

  /** CR22: a missing-semicolon single-type import is an erased-name sentinel that could name Target — UNPROVEN, never the on-demand real. */
  @Test
  void cr22MissingSemicolonSingleTypeImportWithholds()
      throws IOException {
    assertBinding("cr22", "Target", UNPROVEN, false,
        probe("cr22", "Target"));
  }

  /** CR23: the static single-import twin of cr22 withholds the same way. */
  @Test
  void cr23MissingSemicolonStaticImportWithholds() throws IOException {
    assertBinding("cr23", "Target", UNPROVEN, false,
        probe("cr23", "Target"));
  }

  /** CR24: an explicit single-type p2.Target beats the on-demand real supply (JLS 6.4.1) — identity-asserted. */
  @Test
  void cr24SingleTypeImportBeatsOnDemandReal() throws IOException {
    TargetBindingResolver.Binding binding = probe("cr24", "Target");
    assertBinding("cr24", "Target", RESOLVED, false, binding);
    Assertions.assertEquals("p2.Target", binding.identity(),
        "the single-type import shadows the on-demand supply");
  }

  /** CR25: the on-demand supply selects the identity from the SPELLING — qualifier `Target` is the annotation type, never ElementType, so its TYPE_USE member does not bind. */
  @Test
  void cr25OnDemandQualifierTargetIsTheAnnotationType() throws IOException {
    TargetBindingResolver.Binding qualifier = probe("cr25", "Target");
    assertBinding("cr25", "Target", RESOLVED, false, qualifier);
    Assertions.assertEquals("java.lang.annotation.Target",
        qualifier.identity(), "Target names the annotation type");
    assertBinding("cr25", "TYPE_USE", UNRESOLVED, false,
        probe("cr25", "TYPE_USE"));
  }

  /** CR26: a real single-type import beside a single-static import from an unwalked holder withholds — the holder's member kind is unknown. */
  @Test
  void cr26RealImportBesideUnwalkedStaticImportWithholds()
      throws IOException {
    assertBinding("cr26", "Target", UNPROVEN, false,
        probe("cr26", "Target"));
  }

  // ------------------------------------------------------------------
  // The 39-row agreeing lane (the parameterized pins).
  // ------------------------------------------------------------------

  /** The agreeing pins: one parameterized row per battery cell — (id, spelling, outcome, real). */
  @ParameterizedTest(name = "{0}")
  @MethodSource("agreeingRows")
  void agreeingPin(String id, String spelling,
      TargetBindingResolver.Outcome outcome, boolean real)
      throws IOException {
    assertBinding(id, spelling, outcome, real, probe(id, spelling));
  }

  static Stream<Arguments> agreeingRows() {
    return Stream.of(
        Arguments.of("t01", "Target", RESOLVED, false),
        Arguments.of("t02", "Target", RESOLVED, false),
        Arguments.of("t03", "Target", RESOLVED, true),
        Arguments.of("t04", "Target", RESOLVED, false),
        Arguments.of("t05", "Target", RESOLVED, false),
        Arguments.of("t06a", "Target", RESOLVED, false),
        Arguments.of("t06b", "Target", RESOLVED, false),
        Arguments.of("t07", "Target", RESOLVED, true),
        Arguments.of("t08a", "Target", RESOLVED, false),
        Arguments.of("t08b", "Target", AMBIGUOUS, false),
        Arguments.of("t09", "Target", UNPROVEN, false),
        Arguments.of("t10", "Target", UNRESOLVED, false),
        Arguments.of("t11", "java.lang.annotation.Target", RESOLVED, true),
        Arguments.of("t12", "java.lang.annotation.Target", RESOLVED, true),
        Arguments.of("t13", "Target", RESOLVED, true),
        Arguments.of("t14", "Target", RESOLVED, true),
        Arguments.of("t15", "Target", AMBIGUOUS, false),
        Arguments.of("t16", "Target", RESOLVED, true),
        Arguments.of("t18", "Target", RESOLVED, false),
        Arguments.of("t19", "Target", RESOLVED, true),
        Arguments.of("t20", "Target", RESOLVED, false),
        Arguments.of("t24", "Target", RESOLVED, true),
        Arguments.of("t25", "Target", RESOLVED, true),
        Arguments.of("t27", "Target", RESOLVED, false),
        Arguments.of("t29", "Target", RESOLVED, false),
        Arguments.of("e06", "java.lang.annotation.ElementType", RESOLVED, true),
        Arguments.of("m01", "TYPE_USE", RESOLVED, true),
        Arguments.of("m02", "TYPE_USE", RESOLVED, false),
        Arguments.of("m04", "TYPE_USE", RESOLVED, false),
        Arguments.of("m05", "TYPE_USE", UNRESOLVED, false),
        Arguments.of("m06", "TYPE_USE", AMBIGUOUS, false),
        Arguments.of("m07", "TYPE_USE", RESOLVED, true),
        Arguments.of("m10", "TYPE_USE", RESOLVED, true),
        Arguments.of("m11", "TYPE_USE", RESOLVED, true),
        Arguments.of("m12", "TYPE_USE", RESOLVED, true),
        Arguments.of("m13", "TYPE_USE", RESOLVED, true),
        Arguments.of("m14", "TYPE_USE", RESOLVED, false),
        Arguments.of("m15", "TYPE_USE", RESOLVED, false),
        Arguments.of("m16", "TYPE_USE", RESOLVED, true),
        Arguments.of("t03", "TYPE_USE", RESOLVED, true),
        Arguments.of("t11", "TYPE_USE", RESOLVED, true));
  }
}
