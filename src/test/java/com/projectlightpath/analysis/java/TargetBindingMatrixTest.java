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
 * The {@code @Target} binding-resolution truth table: the named
 * discriminating cells (the disagree census plus the review-round
 * regression cells) plus the agreeing lane — one parameterized row per
 * battery cell and spelling. Fixtures are mechanical copies of the
 * battery's Decl/Use/aux sources under
 * {@code src/test/resources/target-matrix/<id>/}, resolved from the
 * source tree per the repo's fixture convention.
 *
 * <p>Every asserted binding also has a row in {@link #CONTRACT}: the
 * identity it must carry and the deciding-rung phrase its evidence
 * must contain, so a wrong claimant or an empty reason cannot pass on
 * outcome and real alone.
 */
final class TargetBindingMatrixTest {

  @TempDir
  Path temp;

  /**
   * The identity-and-reason contract, one row per asserted binding:
   * {@code id|spelling|identity|evidence} — identity {@code -} means
   * none (non-RESOLVED); evidence is the deciding rung's phrase the
   * binding's evidence chain must contain. A binding without a row
   * fails: a wrong claimant or an empty reason cannot pass on
   * outcome and real alone.
   */
  private static final String CONTRACT = """
      cr1|Target|-|no claimant in any rung
      cr2|BOGUS|-|no claimant in the expression lane and no type fallback for the member name
      cr3|TYPE_USE|-|distinct static-on-demand claimants: [p1.OuterA.TYPE_USE, p1.OuterB.TYPE_USE]
      cr4|Target|-|the unit's parse or scope collection degraded — the @Target use is unestablishable, never decided-absent
      cr5|TYPE_USE|-|no claimant in the expression lane and no type fallback for the member name
      cr6|Target|p.Base.Target|the single-level inherited member type
      cr7|Target|p.Secondary.Target|the single-level inherited member type
      cr8|TYPE_USE|-|no claimant in the expression lane and no type fallback for the member name
      cr9|TYPE_USE|-|a single-static import's holder is unestablishable (unwalked, poisoned, or degraded)
      cr10|TYPE_USE|field p1.Base.TYPE_USE|the single-level inherited field
      cr11|MODULE|java.lang.annotation.ElementType.MODULE|the static-on-demand import supplies
      cr12|Target|-|an error-sentinel import (erased name) could supply the name — the import supply is unestablishable
      cr13|TYPE_USE|-|the qualifier external.Constants is not walked — its member supply is unestablishable
      cr14|TYPE_USE|-|a single-static import's holder is unestablishable (unwalked, poisoned, or degraded)
      cr15|Target|-|a single-static import's holder is unestablishable (unwalked, poisoned, or degraded)
      cr16|Target|java.lang.annotation.Target|the on-demand import supplies
      cr17|Target|-|no claimant in any rung
      cr18|TYPE_USE|p1.Aliases.TYPE_USE|the static-on-demand import supplies
      cr19|Target|p.Outer.Inner.Target|the same-CU member type
      cr20|Target|bases.Base.Target|the single-level inherited member type
      cr21|Target|p1.Base.Target|the single-level inherited member type
      cr22|Target|-|an error-sentinel import (erased name) could supply the name — the import supply is unestablishable
      cr23|Target|-|an error-sentinel import (erased name) could supply the name — the import supply is unestablishable
      cr24|Target|p2.Target|the single-type/single-static import supplies
      cr25|TYPE_USE|-|the qualifier java.lang.annotation.Target declares no member binding for TYPE_USE
      cr25|Target|java.lang.annotation.Target|the on-demand import supplies
      cr26|Target|-|a single-static import's holder is unestablishable (unwalked, poisoned, or degraded)
      cr27|Target|p2.Holder.Target|the single-type/single-static import supplies
      cr28|Target|-|distinct on-demand claimants: [java.lang.annotation.Target, p2.Holder.Target]
      cr29|Target|p.Outer.Target|the same-CU member type
      cr30|Target|-|the unit's parse or scope collection degraded — the @Target use is unestablishable, never decided-absent
      cr31|Target|-|the unit's parse or scope collection degraded — the @Target use is unestablishable, never decided-absent
      cr32|Target|-|the unit's parse or scope collection degraded — the @Target use is unestablishable, never decided-absent
      cr33|Target|-|the unit's parse or scope collection degraded — the @Target use is unestablishable, never decided-absent
      cr34|Target|-|the unit's parse or scope collection degraded — the @Target use is unestablishable, never decided-absent
      cr35|Target|java.lang.annotation.Target|the on-demand import supplies
      cr36|Target|-|an on-demand package's supply is unestablishable (unwalked)
      cr37|Target|-|a single-static import's holder is unestablishable (unwalked, poisoned, or degraded)
      cr38|TYPE_USE|-|a single-static import's holder is unestablishable (unwalked, poisoned, or degraded)
      cr39|Target|Target|the same-CU top-level type Target claims
      cr42|Target|p.Base.Target|the single-level inherited member type
      cr43|TYPE_USE|-|the owner p.Child has an unestablishable superclass supply — the inherited fields are undecidable
      cr44|Target|-|the owner p.Decl has an unestablishable superclass supply — the inherited member types are undecidable
      cr45|TYPE_USE|-|the owner p.Child has an unestablishable superclass supply — the inherited fields are undecidable
      cr47|TYPE_USE|-|the qualifier field p2.Aliases.f is a variable or type parameter, not an enum constant reference
      cr48|TYPE_USE|-|the qualifier field p2.Aliases.f is a variable or type parameter, not an enum constant reference
      cr49|Target|java.lang.annotation.Target|the on-demand import supplies
      cr50|Target|-|an on-demand package's supply is unestablishable (unwalked)
      cr51|Target|p.Target|the same-package top-level declaration claims
      cr52|Target|-|declared in more than one file (poisoned)
      cr53|Target|-|the owner p.Decl has an unestablishable superclass supply — the inherited member types are undecidable
      cr54|Target|bases.Base.Target|the single-level inherited member type
      cr55|Target|p.Outer.Base.Target|the single-level inherited member type
      cr56|Target|p.Base.Target|the single-level inherited member type
      cr57|Target|java.lang.annotation.Target|the on-demand import supplies
      cr58|Target|java.lang.annotation.Target|the on-demand import supplies
      cr59|Target|p.Base.Target|the single-level inherited member type
      cr60|ElementType|java.lang.annotation.ElementType|the on-demand import supplies
      cr61|Target|-|the owner p.Decl has an unestablishable superclass supply — the inherited member types are undecidable
      cr62|Target|-|an unestablishable superclass supply
      cr63|Target|-|the owner p.Decl has an unestablishable superclass supply — the inherited member types are undecidable
      cr64|TYPE_USE|-|distinct static-on-demand claimants: [java.lang.annotation.ElementType.TYPE_USE, p.Holder.TYPE_USE]
      cr65|Target|p.Holder.Target|the single-type/single-static import supplies
      cr66|TYPE_USE|java.lang.annotation.ElementType.TYPE_USE|the static-on-demand import supplies
      cr67|Target|-|the owner p.Decl has an unestablishable superclass supply — the inherited member types are undecidable
      cr68|Target|-|the owner p.Decl has an unestablishable superclass supply — the inherited member types are undecidable
      cr69|Target|p2.Base.Target|the single-level inherited member type
      cr70|TYPE_USE|field p2.Base.TYPE_USE|the single-level inherited field
      cr71|TYPE_USE|java.lang.annotation.ElementType.TYPE_USE|the static-on-demand import supplies
      cr72|Target|Base.Target|the single-level inherited member type
      cr73|Target|bases.Base.Target|the single-level inherited member type
      cr74|Target|java.lang.annotation.Target|the on-demand import supplies
      cr75|Target|java.lang.annotation.Target|the on-demand import supplies
      cr76|Target|Base.Target|the single-level inherited member type
      cr77|Target|-|a single-static import's holder is unestablishable
      cr78|TYPE_USE|-|a single-static import's holder is unestablishable
      cr79|Target|-|an on-demand package's supply is unestablishable
      cr80|TYPE_USE|-|a static-on-demand supplier's supply is unestablishable
      cr81|Target|p2.Sub.Target|the on-demand import supplies
      cr82|Target|-|the owner p.MarkHolder has an unfollowed supertype clause
      cr83|Target|p.Target|the same-package top-level declaration claims
      cr84|Target|p.Target|the same-package top-level declaration claims
      cr85|Target|p.Base.Target|the single-level inherited member type
      cr86|Target|p1.Base.Target|the single-level inherited member type
      cr87|Target|-|has an unestablishable superclass supply
      cr88|Target|java.lang.annotation.Target|the on-demand import supplies
      cr89|Target|-|an on-demand package's supply is unestablishable
      cr90|Target|-|a sibling unit that may declare p.Target does not parse cleanly
      cr91|Target|-|distinct on-demand claimants: [java.lang.annotation.Target, p.Holder.Target]
      cr92|Target|java.lang.annotation.Target|the on-demand import supplies
      cr93|TYPE_USE|p.Holder.TYPE_USE|the single-static import supplies
      cr94|Target|java.lang.annotation.Target|the on-demand import supplies
      cr95|Target|p2.Holder.Target|the single-type/single-static import supplies
      cr96|Target|p2.Holder.Target|the single-type/single-static import supplies
      cr97|Target|Target|the same-package top-level declaration claims
      cr98|Target|-|has an unestablishable superclass supply
      cr99|Target|-|has an unestablishable superclass supply
      cr100|Target|-|has an unestablishable superclass supply
      cr101|Target|other.Base.Target|the single-level inherited member type
      cr102|TYPE_USE|field p.Base.TYPE_USE|the single-level inherited field
      cr103|TYPE_USE|field p2.Iface.TYPE_USE|the single-level inherited field
      cr104|Target|p2.Iface.Target|the single-level inherited member type
      cr105|Target|-|the same-package supply is unestablishable: a sibling unit that may declare p.Target does not parse cleanly
      cr106|Target|-|the same-package supply is unestablishable: a sibling unit that may declare p.Target does not parse cleanly
      cr107|Target|-|has an unestablishable superclass supply
      cr108|Target|-|has an unestablishable superclass supply
      cr109|Target|-|has an unestablishable superclass supply
      cr110|Target|bases.AnnotationFormatError.Target|the single-level inherited member type
      cr111|TYPE_USE|java.lang.annotation.ElementType.TYPE_USE|the single-static import supplies
      cr112|Target|p2.Holder.Target|the on-demand import supplies
      cr113|Target|-|distinct on-demand claimants: [p2.Holder.Target, java.lang.annotation.Target]
      cr114|Target|-|an on-demand package's supply is unestablishable
      cr115|Target|java.lang.annotation.Target|the on-demand import supplies
      cr116|Target|java.lang.annotation.Target|the on-demand import supplies
      cr117|Target|-|distinct on-demand claimants: [p2.Holder.Target, java.lang.annotation.Target]
      cr118|Target|p.Target|the same-package top-level declaration claims
      cr119|Target|java.lang.annotation.Target|the on-demand import supplies
      cr120|Target|-|the same-package supply is unestablishable: a sibling unit that may declare p.Target does not parse cleanly
      cr121|Target|-|an on-demand package's supply is unestablishable (unwalked)
      cr122|TYPE_USE|java.lang.annotation.ElementType.TYPE_USE|the static-on-demand import supplies
      cr123|Target|java.lang.annotation.Target|the on-demand import supplies
      cr124|Target|java.lang.annotation.Target|the on-demand import supplies
      cr125|TYPE_USE|java.lang.annotation.ElementType.TYPE_USE|the static-on-demand import supplies
      cr126|Target|java.lang.annotation.Target|the on-demand import supplies
      cr150|Target|-|a single-static import's holder is unestablishable
      cr133|Target|p2.Outer.Inner.Target|the single-level inherited member type
      cr134|Target|p.q.Base.Target|the single-level inherited member type
      cr135|Target|p2.Outer.Inner.Target|the single-level inherited member type
      cr136|Target|p.Decl.q.Base.Target|the single-level inherited member type
      cr137|Target|p3.Outer.Inner.Target|the single-level inherited member type
      cr138|Target|p2.Outer.Inner.Target|the single-level inherited member type
      cr139|Target|p.Outer.Mid.Inner.Target|the single-level inherited member type
      cr140|Target|-|has an unestablishable superclass supply
      cr141|Target|-|has an unestablishable superclass supply
      cr142|Target|-|has an unestablishable superclass supply
      cr143|Target|-|has an unfollowed supertype clause
      cr144|Target|-|has an unfollowed supertype clause
      cr145|Target|-|has an unestablishable superclass supply
      cr146|Target|-|has an unestablishable superclass supply
      cr147|Target|-|has an unfollowed supertype clause
      cr127|Target|p2.Outer.Inner.Target|the on-demand import supplies
      cr128|TYPE_USE|java.lang.annotation.ElementType.TYPE_USE|the static-on-demand import supplies
      cr129|Target|p2.Outer.Inner.Target|the single-type/single-static import supplies
      cr130|Target|-|an on-demand package's supply is unestablishable
      cr132|Target|-|an on-demand package's supply is unestablishable
      cr148|Target|-|an on-demand package's supply is unestablishable
      cr149|Target|p2.Outer.Mid.Inner.Target|the on-demand import supplies
      cr151|Target|-|an unfollowed supertype clause
      cr152|Target|-|an unfollowed supertype clause
      cr153|Target|-|an unfollowed supertype clause
      cr154|Target|-|an unfollowed supertype clause
      cr155|Target|-|an unfollowed supertype clause
      cr156|Target|-|an unfollowed supertype clause
      cr157|Target|p2.Mid.Target|the single-level inherited member type
      cr158|Target|-|an unfollowed supertype clause
      cr159|Target|java.lang.annotation.Target|the on-demand import supplies
      cr160|Target|-|an unfollowed supertype clause
      cr161|TYPE_USE|-|an unfollowed supertype clause
      cr162|TYPE_USE|-|an unfollowed supertype clause
      cr163|Target|-|an unfollowed supertype clause
      cr164|Target|java.lang.annotation.Target|the on-demand import supplies
      cr165|Target|p2.Base.Target|the single-level inherited member type
      cr166|Target|-|an unfollowed supertype clause
      cr167|Target|-|an unfollowed supertype clause
      cr168|Target|p.Outer.Target|the same-CU member type
      cr169|Target|-|an unfollowed supertype clause
      cr170|Target|-|an unfollowed supertype clause
      cr171|Target|-|an unfollowed supertype clause
      cr172|Target|-|an unfollowed supertype clause
      cr173|Target|-|an unfollowed supertype clause
      cr174|Target|-|an unfollowed supertype clause
      cr175|Target|-|an unfollowed supertype clause
      cr176|Target|-|an unestablishable superclass supply
      cr177|Target|-|an unestablishable superclass supply
      cr178|Target|-|an unestablishable superclass supply
      cr179|Target|p2.Outer.Mid.Target|the single-level inherited member type
      cr180|Target|java.lang.annotation.Target|the on-demand import supplies
      cr181|Target|-|an unfollowed supertype clause
      cr182|Target|-|an unestablishable superclass supply
      cr183|Target|-|an unfollowed supertype clause
      cr184|Target|-|an unestablishable superclass supply
      cr185|Target|-|an unestablishable superclass supply
      cr186|Target|-|an unestablishable superclass supply
      cr187|Target|-|an unfollowed supertype clause
      cr188|Target|-|an unestablishable superclass supply
      cr189|Target|-|an unestablishable superclass supply
      cr190|Target|-|an unfollowed supertype clause
      cr191|Target|-|an unfollowed supertype clause
      cr192|TYPE_USE|-|an unfollowed supertype clause
      cr193|Target|java.lang.annotation.Target|the on-demand import supplies
      e14|TYPE_USE|-|is a variable or type parameter, not an enum constant reference
      t32|TYPE_USE|-|no @Target use in the unit spells TYPE_USE
      e02|ElementType|p2.ElementType|the single-type/single-static import supplies
      e02b|ElementType|p2.ElementType|the single-type/single-static import supplies
      e03|ElementType|p.ElementType|the same-CU member type
      e04|ElementType|p.ElementType|the same-package top-level declaration claims
      e06|java.lang.annotation.ElementType|java.lang.annotation.ElementType|qualified spelling decides its own binding (the bypass)
      e07|ElementType|-|no claimant in any rung
      e08|ElementType|p2.Base.ElementType|the single-level inherited member type
      e09|ElementType|p2.ElementType|the on-demand import supplies
      e09b|ElementType|-|distinct on-demand claimants: [java.lang.annotation.ElementType, p2.ElementType]
      e10|ElementType|p.Holder.ElementType|the same-CU member type
      e11|ElementType|field p.Holder.ElementType|the in-scope field
      e12|ElementType|field p2.Base.ElementType|the single-level inherited field
      e13|ElementType|p2.Outer.ElementType|the single-type/single-static import supplies
      e14|ElementType|type-parameter ElementType of p.MarkHolder|the type parameter of p.MarkHolder shadows the name (JLS 6.4.1)
      e17|ElementType|java.lang.annotation.ElementType|the single-type/single-static import supplies
      e18|p2.ElementType|p2.ElementType|qualified spelling decides its own binding (the bypass)
      m01|TYPE_USE|java.lang.annotation.ElementType.TYPE_USE|the single-static import supplies
      m02|TYPE_USE|p2.Aliases.TYPE_USE|the single-static import supplies
      m03|TYPE_USE|java.lang.annotation.ElementType.TYPE_USE|the static-on-demand import supplies
      m04|TYPE_USE|field p.Outer.TYPE_USE|the in-scope field
      m05|TYPE_USE|-|no claimant in the expression lane and no type fallback for the member name
      m06|TYPE_USE|-|distinct single-static claimants: [java.lang.annotation.ElementType.TYPE_USE, p2.Aliases.TYPE_USE]
      m07|TYPE_USE|java.lang.annotation.ElementType.TYPE_USE|the single-static import supplies
      m08|TYPE_USE|field p.Outer.TYPE_USE|the in-scope field
      m09|TYPE_USE|field p2.Base.TYPE_USE|the single-level inherited field
      m10|TYPE_USE|java.lang.annotation.ElementType.TYPE_USE|the single-static import supplies
      m11|TYPE_USE|java.lang.annotation.ElementType.TYPE_USE|the single-static import supplies
      m12|TYPE_USE|java.lang.annotation.ElementType.TYPE_USE|the single-static import supplies
      m13|TYPE_USE|java.lang.annotation.ElementType.TYPE_USE|the single-static import supplies
      m14|TYPE_USE|p2.UserEnum.TYPE_USE|the static-on-demand import supplies
      m15|TYPE_USE|field p.Holder.TYPE_USE|the in-scope field
      m16|TYPE_USE|java.lang.annotation.ElementType.TYPE_USE|the single-static import supplies
      m17|TYPE_USE|java.lang.annotation.ElementType.TYPE_USE|the qualified member binds through its real qualifier
      m18|TYPE_USE|p2.ElementType.TYPE_USE|the qualified member binds through its not-real qualifier
      m20|BOGUS|-|the qualifier java.lang.annotation.ElementType declares no member binding for BOGUS
      m21|TYPE_USE|java.lang.annotation.ElementType.TYPE_USE|the single-static import supplies
      m22|TYPE_USE|-|a static-on-demand supplier's supply is unestablishable (unwalked, poisoned, or degraded)
      m23|TYPE_USE|-|the qualifier field p.Holder.f is a variable or type parameter, not an enum constant reference
      t01|Target|p.Target|the same-CU member type
      t02|Target|p.Target|the same-CU member type
      t03|TYPE_USE|java.lang.annotation.ElementType.TYPE_USE|the qualified member binds through its real qualifier
      t03|Target|java.lang.annotation.Target|the single-type/single-static import supplies
      t04|Target|p2.Target|the single-type/single-static import supplies
      t05|Target|p2.Target|the single-type/single-static import supplies
      t06a|Target|p.Target|the same-package top-level declaration claims
      t06b|Target|p.Target|the same-package top-level declaration claims
      t07|Target|java.lang.annotation.Target|the on-demand import supplies
      t08a|Target|p2.Target|the on-demand import supplies
      t08b|Target|-|distinct on-demand claimants: [java.lang.annotation.Target, p2.Target]
      t09|Target|-|an on-demand package's supply is unestablishable (unwalked)
      t10|Target|-|no claimant in any rung
      t11|TYPE_USE|java.lang.annotation.ElementType.TYPE_USE|the qualified member binds through its real qualifier
      t11|java.lang.annotation.Target|java.lang.annotation.Target|qualified spelling decides its own binding (the bypass)
      t12|java.lang.annotation.Target|java.lang.annotation.Target|qualified spelling decides its own binding (the bypass)
      t13|Target|java.lang.annotation.Target|the single-type/single-static import supplies
      t14|Target|java.lang.annotation.Target|the single-type/single-static import supplies
      t15|Target|-|distinct import claimants: [java.lang.annotation.Target, p2.Target]
      t16|Target|java.lang.annotation.Target|the on-demand import supplies
      t17|Target|p.Holder.Target|the same-CU member type
      t18|Target|p.Holder.Target|the same-CU member type
      t19|Target|java.lang.annotation.Target|the on-demand import supplies
      t20|Target|p.Target|the same-package top-level declaration claims
      t21|Target|p.Target|the same-CU member type
      t22|Target|p.Holder.Target|the same-CU member type
      t23|Target|p2.Base.Target|the single-level inherited member type
      t24|Target|java.lang.annotation.Target|the single-type/single-static import supplies
      t25|Target|java.lang.annotation.Target|the single-type/single-static import supplies
      t26|Target|type-parameter Target of p.MarkHolder|the type parameter of p.MarkHolder shadows the name (JLS 6.4.1)
      t27|Target|p2.Outer.Target|the single-type/single-static import supplies
      t28|Target|p.Outer.Target|the same-CU member type
      t29|Target|p.Holder.Target|the same-CU member type
      t30|Target|-|an on-demand package's supply is unestablishable (unwalked)
      t31|Target|java.lang.annotation.Target|the single-type/single-static import supplies
      t32|Target|-|no @Target use in the unit spells Target
      t33|Target|java.lang.annotation.Target|the single-type/single-static import supplies
      t34|Target|java.lang.annotation.Target|the single-type/single-static import supplies
      t35|Target|java.lang.annotation.Target|the single-type/single-static import supplies
      t36|TYPE_USE|-|the qualifier java.lang.annotation.Target declares no member binding for TYPE_USE
      t37|TYPE_USE|-|the qualifier java.lang.annotation.Target declares no member binding for TYPE_USE
      """;

  private static String[] contractOf(String id, String spelling) {
    String prefix = id + "|" + spelling + "|";
    return CONTRACT.lines().filter(row -> row.startsWith(prefix))
        .map(row -> row.substring(prefix.length()).split("\\|", 2))
        .findFirst().orElse(null);
  }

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
    String[] contract = contractOf(id, spelling);
    Assertions.assertNotNull(contract,
        id + " (" + spelling + "): no contract row");
    Assertions.assertEquals("-".equals(contract[0]) ? null : contract[0],
        binding.identity(),
        id + " (" + spelling + "): expected identity " + contract[0]);
    Assertions.assertTrue(
        binding.evidence() != null
            && binding.evidence().contains(contract[1]),
        id + " (" + spelling + "): evidence must contain \""
            + contract[1] + "\" but was " + binding.evidence());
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

  /** Re-synthesis (t37): the target-spelling collision with an obscuring field — the qualifier shares the target's spelling, so the seam's target-first priority resolves it through the type lane (java.lang.annotation.Target declares no member binding); javac instead classifies the qualifier as the field (JLS 6.4.2 obscuring) and rejects the enum value. Both reject: UNRESOLVED. */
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

  /** C1: a degraded scope collection is UNPROVEN with honest evidence — never decided-absent (the degrade-the-scope-facts rule). */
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
            + " innermost-first, and within one scope a declared"
            + " member type beats the type parameter (cr29)");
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

  /** CR27: a member type of an INTERFACE is implicitly public static (JLS 9.5) — a single-static import of it claims `Target`, beating the on-demand real annotation. */
  @Test
  void cr27SingleStaticInterfaceMemberTypeClaims() throws IOException {
    assertBinding("cr27", "Target", RESOLVED, false,
        probe("cr27", "Target"));
  }

  /** CR28: the static-on-demand twin — the interface's member type competes with the on-demand real annotation: javac AMBIGUOUS. */
  @Test
  void cr28StaticOnDemandInterfaceMemberTypeIsAmbiguous()
      throws IOException {
    assertBinding("cr28", "Target", AMBIGUOUS, false,
        probe("cr28", "Target"));
  }

  /** CR29: within ONE scope a declared member type shadows the type parameter (javac's findType: the immediate member type beats the type variable) — identity-asserted; the only compilable shape. */
  @Test
  void cr29MemberTypeBeatsSameScopeTypeParameter() throws IOException {
    TargetBindingResolver.Binding binding = probe("cr29", "Target");
    assertBinding("cr29", "Target", RESOLVED, false, binding);
    Assertions.assertEquals("p.Outer.Target", binding.identity(),
        "the declared member type wins over the type parameter");
  }

  /** CR30: a statement before the imports makes javac's recovery DROP the later imports — the unit does not compile, so it withholds (never the on-demand real). */
  @Test
  void cr30StatementBeforeImportsWithholds() throws IOException {
    assertBinding("cr30", "Target", UNPROVEN, false,
        probe("cr30", "Target"));
  }

  /** CR31: an import after a type declaration is dropped by javac's recovery — the unit withholds. */
  @Test
  void cr31ImportAfterTypeWithholds() throws IOException {
    assertBinding("cr31", "Target", UNPROVEN, false,
        probe("cr31", "Target"));
  }

  /** CR32: an erroneous package clause mints no same-package claimant — the unit withholds (never the on-demand real). */
  @Test
  void cr32ErroneousPackageClauseWithholds() throws IOException {
    assertBinding("cr32", "Target", UNPROVEN, false,
        probe("cr32", "Target"));
  }

  /** CR33: a byte-order mark is an illegal character to javac — the unit withholds. */
  @Test
  void cr33ByteOrderMarkWithholds() throws IOException {
    assertBinding("cr33", "Target", UNPROVEN, false,
        probe("cr33", "Target"));
  }

  /** CR34: a syntax error ANYWHERE in the unit withholds — javac's recovery may reshape any part of the tree. */
  @Test
  void cr34BodySyntaxErrorWithholds() throws IOException {
    assertBinding("cr34", "Target", UNPROVEN, false,
        probe("cr34", "Target"));
  }

  /** CR35: a LOCAL class inside an interface's default method is no member type — the static-on-demand import supplies no `Target`, so the on-demand real annotation binds. */
  @Test
  void cr35LocalClassInInterfaceIsNoStaticMemberType()
      throws IOException {
    assertBinding("cr35", "Target", RESOLVED, true,
        probe("cr35", "Target"));
  }

  /** CR36: a static-on-demand holder whose unit has a syntax error is a degraded supplier — its member-type supply withholds (arm parity with the field and single-static arms). */
  @Test
  void cr36DegradedStaticOnDemandTypeSupplierWithholds()
      throws IOException {
    assertBinding("cr36", "Target", UNPROVEN, false,
        probe("cr36", "Target"));
  }

  /** CR37: a single-static import whose holder unit has a syntax error withholds — never the holder's member as a decided claim. */
  @Test
  void cr37DegradedSingleStaticTypeHolderWithholds()
      throws IOException {
    assertBinding("cr37", "Target", UNPROVEN, false,
        probe("cr37", "Target"));
  }

  /** CR38: the expression-lane twin — a single-static FIELD import from a holder unit with a syntax error withholds. */
  @Test
  void cr38DegradedSingleStaticFieldHolderWithholds()
      throws IOException {
    assertBinding("cr38", "TYPE_USE", UNPROVEN, false,
        probe("cr38", "TYPE_USE"));
  }

  /** CR39: a DEFAULT-package same-CU top-level `@interface Target` claims over the on-demand real annotation (the cuTopLevel rung; every other fixture declares a package). */
  @Test
  void cr39DefaultPackageSameCuTypeClaims() throws IOException {
    TargetBindingResolver.Binding binding = probe("cr39", "Target");
    assertBinding("cr39", "Target", RESOLVED, false, binding);
    Assertions.assertEquals("Target", binding.identity(),
        "the same-CU top-level type, never java.lang.annotation.Target");
  }

  /** CR40: a type-parameter qualifier's member never binds — the variable-or-type qualifier is not an enum constant reference (the e14 qualifier, TYPE_USE spelling). */
  @Test
  void cr40TypeParameterQualifierMemberIsUnresolved()
      throws IOException {
    assertBinding("e14", "TYPE_USE", UNRESOLVED, false,
        probe("e14", "TYPE_USE"));
  }

  /** CR41: a @MyTarget-only unit mints no use — the MEMBER spelling resolves nothing either (a suffix-filter mutant would mint a use and resolve TYPE_USE through it). */
  @Test
  void cr41SuffixAnnotationMintsNoMemberUse() throws IOException {
    assertBinding("t32", "TYPE_USE", UNRESOLVED, false,
        probe("t32", "TYPE_USE"));
  }

  /** CR42: an INHERITED member type beats the owner's own type parameter (javac binds p.Base.Target — the annotation mirror confirms; a type-variable win is always a compile error) — identity-asserted. */
  @Test
  void cr42InheritedMemberTypeBeatsTypeParameter() throws IOException {
    TargetBindingResolver.Binding binding = probe("cr42", "Target");
    assertBinding("cr42", "Target", RESOLVED, false, binding);
    Assertions.assertEquals("p.Base.Target", binding.identity(),
        "the inherited member type wins over the type parameter");
  }

  /** CR43: a superclass unit with a syntax error is a degraded supplier — its inherited FIELDS withhold (the scope walk is no longer trusted; the field would silently vanish into the static import's real binding). */
  @Test
  void cr43DegradedSuperclassFieldSupplyWithholds() throws IOException {
    assertBinding("cr43", "TYPE_USE", UNPROVEN, false,
        probe("cr43", "TYPE_USE"));
  }

  /** CR44: the member-type twin — a degraded superclass withholds its inherited member types too (arm parity). */
  @Test
  void cr44DegradedSuperclassMemberTypeSupplyWithholds()
      throws IOException {
    assertBinding("cr44", "Target", UNPROVEN, false,
        probe("cr44", "Target"));
  }

  /** CR45: the on-demand superclass arm withholds on a degraded superclass unit too (`import p2.*; extends Base` — the second superclass construction site, which cr43/cr44's qualified `extends p2.Base` never reaches). */
  @Test
  void cr45DegradedOnDemandSuperclassSupplyWithholds()
      throws IOException {
    assertBinding("cr45", "TYPE_USE", UNPROVEN, false,
        probe("cr45", "TYPE_USE"));
  }

  /** CR46: the untrusted-unit predicate is parse-failed OR degraded scope — the single pin of both halves (a failed parse is reachable only through a javac stack overflow, which no per-arm fixture can pin deterministically). */
  @Test
  void cr46UntrustedUnitIsParseFailedOrDegraded() {
    java.util.List<PermitsAstIndex.TypeFacts> none = java.util.List.of();
    java.util.List<PermitsAstIndex.ImportFact> noImports =
        java.util.List.of();
    Assertions.assertFalse(TargetBindingSources.untrusted(
        new PermitsAstIndex.UnitFacts(none, noImports, false)),
        "a clean parse with an absent scope is trusted");
    Assertions.assertTrue(TargetBindingSources.untrusted(
        new PermitsAstIndex.UnitFacts(none, noImports, true)),
        "a failed parse is untrusted");
    Assertions.assertTrue(TargetBindingSources.untrusted(
        new PermitsAstIndex.UnitFacts(none, noImports, false,
            TargetScopeCollector.TargetScopeFacts.DEGRADED)),
        "a degraded scope is untrusted");
  }

  /** CR47: a single-static import of a FIELD named like the qualifier is a variable, never a user TYPE — `f.TYPE_USE` is no enum constant reference (javac: "an enum annotation value must be an enum constant"), so the member is UNRESOLVED, not UNPROVEN-through-an-unwalked-type. */
  @Test
  void cr47SingleStaticFieldQualifierMemberIsUnresolved()
      throws IOException {
    assertBinding("cr47", "TYPE_USE", UNRESOLVED, false,
        probe("cr47", "TYPE_USE"));
  }

  /** CR48: the static-on-demand twin of CR47 — a field supplied by `import static p2.Aliases.*` is a variable qualifier. */
  @Test
  void cr48StaticOnDemandFieldQualifierMemberIsUnresolved()
      throws IOException {
    assertBinding("cr48", "TYPE_USE", UNRESOLVED, false,
        probe("cr48", "TYPE_USE"));
  }

  /** CR49: a PACKAGE-PRIVATE top-level `Target` of another package is no on-demand claimant (JLS 7.5.2 imports only accessible types) — the real annotation binds, never a false AMBIGUOUS. */
  @Test
  void cr49PackagePrivateOnDemandTypeIsNoClaimant() throws IOException {
    assertBinding("cr49", "Target", RESOLVED, true,
        probe("cr49", "Target"));
  }

  /** CR50: a sibling that textually declares `Target` but does not parse is an unestablishable on-demand supply — withhold, never the other claimant alone. */
  @Test
  void cr50UnparsableSiblingDeclaringTargetWithholds()
      throws IOException {
    assertBinding("cr50", "Target", UNPROVEN, false,
        probe("cr50", "Target"));
  }

  /** CR51: a same-package sibling declaring a unicode-escaped spelling of `Target` (JLS 3.3 — javac folds the escape before lexing) claims the name over the on-demand real annotation. */
  @Test
  void cr51UnicodeEscapedSiblingDeclarationClaims() throws IOException {
    assertBinding("cr51", "Target", RESOLVED, false,
        probe("cr51", "Target"));
  }

  /** CR52: two same-package files declaring the same top-level `Target` poison the name — withhold, never a single claimant. */
  @Test
  void cr52DuplicateSamePackageDeclarationWithholds()
      throws IOException {
    assertBinding("cr52", "Target", UNPROVEN, false,
        probe("cr52", "Target"));
  }

  /** CR53: two single-type imports naming different `Base` types leave the superclass unestablishable (javac rejects the pair) — withhold, never the first import's members. */
  @Test
  void cr53ConflictingSuperclassImportsWithhold() throws IOException {
    assertBinding("cr53", "Target", UNPROVEN, false,
        probe("cr53", "Target"));
  }

  /** CR54: a repeated `import bases.*;` is one supplier (JLS 7.5.2 permits the redundancy) — the inherited member type still binds. */
  @Test
  void cr54RepeatedWildcardImportsCollapseToOneSupplier()
      throws IOException {
    assertBinding("cr54", "Target", RESOLVED, false,
        probe("cr54", "Target"));
  }

  /** CR55: a superclass that is a member type of an ENCLOSING class resolves lexically (JLS 6.3/6.4.1) — its member type binds over the on-demand real annotation. */
  @Test
  void cr55LexicalSuperclassNameResolves() throws IOException {
    assertBinding("cr55", "Target", RESOLVED, false,
        probe("cr55", "Target"));
  }

  /** CR56: an interface owner follows its FIRST direct superinterface (javac stores interface `extends` in the implements clause) — the inherited member type binds. */
  @Test
  void cr56InterfaceOwnerFollowsFirstSuperinterface()
      throws IOException {
    assertBinding("cr56", "Target", RESOLVED, false,
        probe("cr56", "Target"));
  }

  /** CR57: a package-private member type of a superclass in ANOTHER package is not inherited (JLS 8.2) — the on-demand real annotation binds. */
  @Test
  void cr57PackagePrivateMemberTypeAcrossPackagesIsNotInherited()
      throws IOException {
    assertBinding("cr57", "Target", RESOLVED, true,
        probe("cr57", "Target"));
  }

  /** CR58: a PRIVATE member type is never inherited — the on-demand real annotation binds. */
  @Test
  void cr58PrivateMemberTypeIsNotInherited() throws IOException {
    assertBinding("cr58", "Target", RESOLVED, true,
        probe("cr58", "Target"));
  }

  /** CR59 (control): a package-private member type of a SAME-package superclass IS inherited. */
  @Test
  void cr59PackagePrivateMemberTypeInSamePackageIsInherited()
      throws IOException {
    assertBinding("cr59", "Target", RESOLVED, false,
        probe("cr59", "Target"));
  }

  /** CR60: a package-private FIELD of a superclass in another package is not inherited — it never captures the `ElementType` qualifier. */
  @Test
  void cr60PackagePrivateFieldAcrossPackagesDoesNotCapture()
      throws IOException {
    assertBinding("cr60", "ElementType", RESOLVED, true,
        probe("cr60", "ElementType"));
  }

  /** CR61: an UNWALKED superclass named by a single-type import could declare `Target` as a member (javac binds the inherited member over the import) — withhold, never fall through to the import. */
  @Test
  void cr61UnwalkedExplicitSuperclassWithholds() throws IOException {
    assertBinding("cr61", "Target", UNPROVEN, false,
        probe("cr61", "Target"));
  }

  /** CR62: a java.lang superclass name the scan cannot decide — a same-package `Thread` the scan never saw would bind first (JLS 6.4.1) and its inherited member could claim — the clause withholds, never the import fall-through. */
  @Test
  void cr62JavaLangSuperclassWithholds() throws IOException {
    assertBinding("cr62", "Target", UNPROVEN, false,
        probe("cr62", "Target"));
  }

  /** CR63: a superclass FQN declared in two files is poisoned — no established superclass, so the inherited rungs withhold. */
  @Test
  void cr63PoisonedSuperclassWithholds() throws IOException {
    assertBinding("cr63", "Target", UNPROVEN, false,
        probe("cr63", "Target"));
  }

  /** CR67: a single-static import can supply the superclass name (a static member type) — the supply is not followed, so the inherited rungs withhold. */
  @Test
  void cr67SingleStaticSuperclassSupplierWithholds() throws IOException {
    assertBinding("cr67", "Target", UNPROVEN, false,
        probe("cr67", "Target"));
  }

  /** CR68: the static-on-demand twin of CR67. */
  @Test
  void cr68StaticOnDemandSuperclassSupplierWithholds()
      throws IOException {
    assertBinding("cr68", "Target", UNPROVEN, false,
        probe("cr68", "Target"));
  }

  /** CR64: a package-private static field of a SAME-package holder is accessible to the static-on-demand import (JLS 7.5.4/6.6.1) — it competes with the real enum's constant: javac AMBIGUOUS. */
  @Test
  void cr64SamePackagePackagePrivateStaticFieldSupplies()
      throws IOException {
    assertBinding("cr64", "TYPE_USE", AMBIGUOUS, false,
        probe("cr64", "TYPE_USE"));
  }

  /** CR65: a package-private static member type of a SAME-package holder supplies a single-static import — it shadows the on-demand real annotation. */
  @Test
  void cr65SamePackagePackagePrivateStaticMemberTypeSupplies()
      throws IOException {
    assertBinding("cr65", "Target", RESOLVED, false,
        probe("cr65", "Target"));
  }

  /** CR66 (control): a package-private static field of ANOTHER package's holder is inaccessible — it supplies nothing, the real constant binds. */
  @Test
  void cr66PackagePrivateStaticFieldAcrossPackagesSuppliesNothing()
      throws IOException {
    assertBinding("cr66", "TYPE_USE", RESOLVED, true,
        probe("cr66", "TYPE_USE"));
  }

  /** CR69 (control): a PROTECTED member type of a superclass in another package IS inherited (JLS 8.2) — it claims over the on-demand real annotation. */
  @Test
  void cr69ProtectedMemberTypeAcrossPackagesIsInherited()
      throws IOException {
    assertBinding("cr69", "Target", RESOLVED, false,
        probe("cr69", "Target"));
  }

  /** CR70 (control): a PROTECTED field of a superclass in another package IS inherited — it captures the member name over the static import (javac: an int cannot be an ElementType). */
  @Test
  void cr70ProtectedFieldAcrossPackagesIsInherited() throws IOException {
    assertBinding("cr70", "TYPE_USE", RESOLVED, false,
        probe("cr70", "TYPE_USE"));
  }

  /** CR71 (control): a PRIVATE static field of a same-package holder is inaccessible — it supplies nothing, the real constant binds. */
  @Test
  void cr71PrivateStaticFieldInSamePackageSuppliesNothing()
      throws IOException {
    assertBinding("cr71", "TYPE_USE", RESOLVED, true,
        probe("cr71", "TYPE_USE"));
  }

  /** CR72: a DEFAULT-package same-CU top-level superclass resolves lexically — its member type binds over the on-demand real annotation. */
  @Test
  void cr72DefaultPackageLexicalSuperclassResolves() throws IOException {
    assertBinding("cr72", "Target", RESOLVED, false,
        probe("cr72", "Target"));
  }

  /** CR73: a repeated single-type import of one superclass is one supplier. */
  @Test
  void cr73RepeatedSingleTypeImportsCollapseToOneSupplier()
      throws IOException {
    assertBinding("cr73", "Target", RESOLVED, false,
        probe("cr73", "Target"));
  }

  /** CR74 (control): a package-qualified JDK superclass in java.lang declares no member the spellings name — the on-demand real annotation binds. */
  @Test
  void cr74QualifiedJavaLangSuperclassSuppliesNothing()
      throws IOException {
    assertBinding("cr74", "Target", RESOLVED, true,
        probe("cr74", "Target"));
  }

  /** CR75 (control): a single-type-imported java.lang superclass supplies nothing — the on-demand real annotation binds. */
  @Test
  void cr75ImportedJavaLangSuperclassSuppliesNothing()
      throws IOException {
    assertBinding("cr75", "Target", RESOLVED, true,
        probe("cr75", "Target"));
  }

  /** CR76: a unicode-escaped same-CU secondary top-level superclass (javac folds the escape) resolves lexically — its member type binds over the on-demand real annotation. */
  @Test
  void cr76FoldedSameCompilationUnitSuperclassResolves()
      throws IOException {
    assertBinding("cr76", "Target", RESOLVED, false,
        probe("cr76", "Target"));
  }

  /** CR77: a single-static import through a SUBTYPE holder also imports the member types the holder inherits (JLS 7.5.3) — javac binds the superclass's Target over the on-demand real annotation; the supply does not follow the holder's supertype, so it withholds. */
  @Test
  void cr77SubtypeHolderSingleStaticTypeWithholds() throws IOException {
    assertBinding("cr77", "Target", UNPROVEN, false,
        probe("cr77", "Target"));
  }

  /** CR78: the single-static FIELD twin — a field the subtype holder inherits is imported too. */
  @Test
  void cr78SubtypeHolderSingleStaticFieldWithholds() throws IOException {
    assertBinding("cr78", "TYPE_USE", UNPROVEN, false,
        probe("cr78", "TYPE_USE"));
  }

  /** CR79: the static-on-demand twin at the type lane — javac binds the superclass's Target, no other claimant exists. */
  @Test
  void cr79SubtypeHolderStaticOnDemandTypeWithholds()
      throws IOException {
    assertBinding("cr79", "Target", UNPROVEN, false,
        probe("cr79", "Target"));
  }

  /** CR80: the static-on-demand field twin — the inherited constant competes with the real enum's (javac AMBIGUOUS). */
  @Test
  void cr80SubtypeHolderStaticOnDemandFieldWithholds()
      throws IOException {
    assertBinding("cr80", "TYPE_USE", UNPROVEN, false,
        probe("cr80", "TYPE_USE"));
  }

  /** CR81 (control): a subtype holder that DECLARES the name itself supplies it — the declared member hides the inherited one, so no withhold. */
  @Test
  void cr81SubtypeHolderDeclaringTheNameStillSupplies()
      throws IOException {
    assertBinding("cr81", "Target", RESOLVED, false,
        probe("cr81", "Target"));
  }

  /** CR82: a type parameter named like the spelling is no decided claim when the owner has a supertype the model does not follow — javac binds the member type inherited through the implements clause (binding p2.Iface.Target), never the type variable. */
  @Test
  void cr82TypeParameterWithUnfollowedSupertypeWithholds()
      throws IOException {
    assertBinding("cr82", "Target", UNPROVEN, false,
        probe("cr82", "Target"));
  }

  /** CR83: a same-package sibling whose package clause is unicode-escaped (`package \u0070;`, JLS 3.3) is in package p — the scanner's textual package misses it, so its `Target` must still claim over the on-demand real annotation. */
  @Test
  void cr83EscapedPackageClauseSiblingClaims() throws IOException {
    assertBinding("cr83", "Target", RESOLVED, false,
        probe("cr83", "Target"));
  }

  /** CR84: the escaped-keyword twin (`pac\u006bage p;`) — the scanner sees no package clause at all. */
  @Test
  void cr84EscapedPackageKeywordSiblingClaims() throws IOException {
    assertBinding("cr84", "Target", RESOLVED, false,
        probe("cr84", "Target"));
  }

  /** CR85: a same-package superclass declared with a unicode-escaped name (`class B\u0061se`) is found by the javac-folded name — its member type binds over the on-demand real annotation. */
  @Test
  void cr85EscapedNameSamePackageSuperclassResolves()
      throws IOException {
    assertBinding("cr85", "Target", RESOLVED, false,
        probe("cr85", "Target"));
  }

  /** CR86: a same-package superclass file whose package clause is unicode-escaped (`package p\u0031;`) is in the unit's package. */
  @Test
  void cr86EscapedPackageSuperclassFileResolves() throws IOException {
    assertBinding("cr86", "Target", RESOLVED, false,
        probe("cr86", "Target"));
  }

  /** CR87: an enclosing class's INHERITED member type supplies the owner's superclass name (JLS 8.5) — javac binds P.Base.Target; the lexical arm reads declared members only, so a supertype-bearing enclosing class that does not declare the name withholds. */
  @Test
  void cr87EnclosingClassInheritedSuperclassNameWithholds()
      throws IOException {
    assertBinding("cr87", "Target", UNPROVEN, false,
        probe("cr87", "Target"));
  }

  /** CR88: a single-type import of a java.lang superclass shadows a same-package type of that name — the JDK's superclass supplies nothing, never the package's lookalike. */
  @Test
  void cr88JavaLangImportShadowsSamePackageLookalike()
      throws IOException {
    assertBinding("cr88", "Target", RESOLVED, true,
        probe("cr88", "Target"));
  }

  /** CR89: a sibling in an on-demand package that does not parse (unterminated body) is an unreadable supply — withhold, with no dependence on the scanner's textual type list. */
  @Test
  void cr89UnterminatedOnDemandSiblingWithholds() throws IOException {
    assertBinding("cr89", "Target", UNPROVEN, false,
        probe("cr89", "Target"));
  }

  /** CR90: an unreadable same-package sibling that may declare the name withholds (the broken body defeats the parse) — never the on-demand real annotation alone. */
  @Test
  void cr90UnreadableSamePackageSiblingWithholds() throws IOException {
    assertBinding("cr90", "Target", UNPROVEN, false,
        probe("cr90", "Target"));
  }

  /** CR91: a package-private static member type of a SAME-package holder supplies a static-on-demand import (JLS 7.5.4/6.6.1) — it competes with the on-demand real annotation (javac: reference is ambiguous). */
  @Test
  void cr91SamePackageStaticOnDemandTypeCompetes() throws IOException {
    assertBinding("cr91", "Target", AMBIGUOUS, false,
        probe("cr91", "Target"));
  }

  /** CR92: a package-private static member type of ANOTHER package's holder is inaccessible — the static-on-demand import supplies nothing, the on-demand real annotation binds. */
  @Test
  void cr92CrossPackagePrivateStaticOnDemandTypeSuppliesNothing() throws IOException {
    assertBinding("cr92", "Target", RESOLVED, true,
        probe("cr92", "Target"));
  }

  /** CR93: a package-private static field of a SAME-package holder is accessible to the single-static import (javac rejects the non-enum value; the binding is the field). */
  @Test
  void cr93SamePackageSingleStaticFieldAccessible() throws IOException {
    assertBinding("cr93", "TYPE_USE", RESOLVED, false,
        probe("cr93", "TYPE_USE"));
  }

  /** CR94: a PRIVATE static member type of a same-package holder is inaccessible — the static-on-demand import supplies nothing, the on-demand real annotation binds. */
  @Test
  void cr94PrivateStaticOnDemandTypeSuppliesNothing() throws IOException {
    assertBinding("cr94", "Target", RESOLVED, true,
        probe("cr94", "Target"));
  }

  /** CR95: a member RECORD of the single-static import's holder is a static member type. */
  @Test
  void cr95SingleStaticRecordMemberTypeSupplies() throws IOException {
    assertBinding("cr95", "Target", RESOLVED, false,
        probe("cr95", "Target"));
  }

  /** CR96: a member INTERFACE of the single-static import's holder is a static member type. */
  @Test
  void cr96SingleStaticInterfaceMemberTypeSupplies() throws IOException {
    assertBinding("cr96", "Target", RESOLVED, false,
        probe("cr96", "Target"));
  }

  /** CR97: a DEFAULT-package same-package sibling top-level type claims over the on-demand real annotation. */
  @Test
  void cr97DefaultPackageSiblingClaims() throws IOException {
    assertBinding("cr97", "Target", RESOLVED, false,
        probe("cr97", "Target"));
  }

  /** CR98: an unwalked on-demand package could supply the superclass name (the JDK package is not walked) — the superclass is unestablishable, so the inherited rungs withhold. */
  @Test
  void cr98UnwalkedOnDemandSuperclassPackageWithholds() throws IOException {
    assertBinding("cr98", "Target", UNPROVEN, false,
        probe("cr98", "Target"));
  }

  /** CR99: an unwalked package-qualified superclass could declare the member (javac binds its inherited ext.Base.Target) — withhold. */
  @Test
  void cr99UnwalkedQualifiedSuperclassWithholds() throws IOException {
    assertBinding("cr99", "Target", UNPROVEN, false,
        probe("cr99", "Target"));
  }

  /** CR100: two walked on-demand packages both supplying the superclass name are javac-ambiguous — the superclass is unestablishable, so the inherited rungs withhold. */
  @Test
  void cr100TwoOnDemandSuperclassSuppliersWithhold() throws IOException {
    assertBinding("cr100", "Target", UNPROVEN, false,
        probe("cr100", "Target"));
  }

  /** CR101: a package-private top-level type of one on-demand package is no supplier of the superclass name — the other package's public Base is, and its member type binds. */
  @Test
  void cr101PackagePrivateOnDemandSuperclassIsNoSupplier() throws IOException {
    assertBinding("cr101", "Target", RESOLVED, false,
        probe("cr101", "Target"));
  }

  /** CR102: a package-private field of a SAME-package superclass IS inherited (javac rejects the non-enum value; the binding is the field). */
  @Test
  void cr102SamePackagePackagePrivateFieldIsInherited() throws IOException {
    assertBinding("cr102", "TYPE_USE", RESOLVED, false,
        probe("cr102", "TYPE_USE"));
  }

  /** CR103: an interface owner inherits its superinterface's constant across packages (implicitly public; javac rejects the non-enum value). */
  @Test
  void cr103InterfaceConstantInheritedAcrossPackages() throws IOException {
    assertBinding("cr103", "TYPE_USE", RESOLVED, false,
        probe("cr103", "TYPE_USE"));
  }

  /** CR104: an interface owner inherits its superinterface's member type across packages (implicitly public). */
  @Test
  void cr104InterfaceMemberTypeInheritedAcrossPackages() throws IOException {
    assertBinding("cr104", "Target", RESOLVED, false,
        probe("cr104", "Target"));
  }

  /** CR105: a sibling that does not parse and spells its package name with a unicode escape (JLS 3.3) may be in the unit's package — the same-package supply withholds, never the on-demand real annotation. */
  @Test
  void cr105UnparseableEscapedPackageSiblingWithholds() throws IOException {
    assertBinding("cr105", "Target", UNPROVEN, false,
        probe("cr105", "Target"));
  }

  /** CR106: the escaped-keyword twin (the `package` keyword itself spelled with an escape) — the scanner sees no package clause at all. */
  @Test
  void cr106UnparseableEscapedKeywordSiblingWithholds() throws IOException {
    assertBinding("cr106", "Target", UNPROVEN, false,
        probe("cr106", "Target"));
  }

  /** CR107: a walked on-demand superclass competes with the implicit java.lang import (javac: "reference to Thread is ambiguous") — the superclass is undecidable, never the walked type's member. */
  @Test
  void cr107OnDemandSuperclassCompetesWithJavaLang() throws IOException {
    assertBinding("cr107", "Target", UNPROVEN, false,
        probe("cr107", "Target"));
  }

  /** CR108: the java.lang.annotation twin — an explicit on-demand java.lang.annotation import supplies AnnotationFormatError beside the walked package's. */
  @Test
  void cr108OnDemandSuperclassCompetesWithJavaLangAnnotation()
      throws IOException {
    assertBinding("cr108", "Target", UNPROVEN, false,
        probe("cr108", "Target"));
  }

  /** CR109: the java.lang competitor is the JDK's public java.lang supply, not a short list — Error is javac-ambiguous beside the walked package's Error. */
  @Test
  void cr109OnDemandSuperclassCompetesWithAnyJavaLangType()
      throws IOException {
    assertBinding("cr109", "Target", UNPROVEN, false,
        probe("cr109", "Target"));
  }

  /** CR110: java.lang.annotation competes only when imported — without it the walked AnnotationFormatError is the sole supplier and its member type binds. */
  @Test
  void cr110JavaLangAnnotationNotImportedIsNoCompetitor()
      throws IOException {
    TargetBindingResolver.Binding binding = probe("cr110", "Target");
    assertBinding("cr110", "Target", RESOLVED, false, binding);
    Assertions.assertEquals("bases.AnnotationFormatError.Target",
        binding.identity(),
        "the sole on-demand supplier's member type claims");
  }

  /** CR111: a PRIVATE field of a SAME-package superclass is never inherited (JLS 8.2) — the single-static import's real constant binds (cr5 pins the private exclusion only across packages, where non-public fields are not inherited anyway). */
  @Test
  void cr111SamePackagePrivateFieldIsNotInherited() throws IOException {
    assertBinding("cr111", "TYPE_USE", RESOLVED, true,
        probe("cr111", "TYPE_USE"));
  }

  /** CR112: a non-static on-demand import may name a TYPE (JLS 7.5.2) — its accessible member types supply the name, never an unwalked-package withhold. */
  @Test
  void cr112OnDemandImportOfAWalkedTypeSuppliesItsMemberType()
      throws IOException {
    TargetBindingResolver.Binding binding = probe("cr112", "Target");
    assertBinding("cr112", "Target", RESOLVED, false, binding);
    Assertions.assertEquals("p2.Holder.Target", binding.identity(),
        "the imported type's member type claims — never the real"
            + " java.lang.annotation.Target");
  }

  /** CR113: the type-on-demand member competes with the real annotation's on-demand supply (javac: reference is ambiguous). */
  @Test
  void cr113OnDemandTypeImportCompetesWithJavaLangAnnotation()
      throws IOException {
    assertBinding("cr113", "Target", AMBIGUOUS, false,
        probe("cr113", "Target"));
  }

  /** CR114: a type-on-demand holder that names a supertype and does not declare the name withholds — the supply of inherited member types is not followed. */
  @Test
  void cr114OnDemandTypeImportOfASubtypeHolderWithholds()
      throws IOException {
    assertBinding("cr114", "Target", UNPROVEN, false,
        probe("cr114", "Target"));
  }

  /** CR115: a package-private member type of another package's holder is inaccessible — the type-on-demand import supplies nothing, the real annotation binds. */
  @Test
  void cr115OnDemandTypeImportOfAnInaccessibleMemberSuppliesNothing()
      throws IOException {
    assertBinding("cr115", "Target", RESOLVED, true,
        probe("cr115", "Target"));
  }

  /** CR116: the real enum is a known type-on-demand holder that declares no member types — its supply is decisively empty, never unestablishable. */
  @Test
  void cr116OnDemandImportOfTheRealEnumSuppliesNothing()
      throws IOException {
    assertBinding("cr116", "Target", RESOLVED, true,
        probe("cr116", "Target"));
  }

  /** CR117: a NON-static member class of the type-on-demand holder is a claimant too (JLS 7.5.2 imports every accessible member type) — javac: reference is ambiguous. */
  @Test
  void cr117NonStaticMemberClassOfTheHolderStillCompetes()
      throws IOException {
    assertBinding("cr117", "Target", AMBIGUOUS, false,
        probe("cr117", "Target"));
  }

  /** CR118: a sibling whose comment opener is spelled with a unicode escape (JLS 3.3) leaves a decoy package clause as code for the scanner — javac folds the escape, so the sibling is in package p and its Target claims over the on-demand real annotation. */
  @Test
  void cr118EscapedCommentOpenerDecoyPackageSiblingClaims()
      throws IOException {
    assertBinding("cr118", "Target", RESOLVED, false,
        probe("cr118", "Target"));
  }

  /** CR119: the reverse shape — an escaped comment opener hides p's package clause from javac but not from the scanner, so the sibling is in package q and its Target is NOT p's claimant (the real annotation binds). */
  @Test
  void cr119EscapedCommentHidesPackageClauseSiblingIsNotInPackage()
      throws IOException {
    assertBinding("cr119", "Target", RESOLVED, true,
        probe("cr119", "Target"));
  }

  /** CR120: an unparseable sibling whose scanner package is a plain decoy but whose escaped comment opener may fold it into package p cannot be placed — the same-package supply withholds, never the on-demand real annotation. */
  @Test
  void cr120UnparseableEscapedDecoySiblingWithholds() throws IOException {
    assertBinding("cr120", "Target", UNPROVEN, false,
        probe("cr120", "Target"));
  }

  /** CR121: the only walked file the scanner captures as package p is javac's package q (an escaped comment hides its clause) — p is not walked, so an on-demand import of p is an unwalked import and withholds, never an empty walked supply beside the real annotation. */
  @Test
  void cr121EscapedCommentSiblingDoesNotWalkTheCapturedPackage()
      throws IOException {
    assertBinding("cr121", "Target", UNPROVEN, false,
        probe("cr121", "Target"));
  }

  /** CR122: a holder that declares the constant name hides every inherited one (JLS 8.3) even when its own declaration is not importable — the real constant is then the only claimant. */
  @Test
  void cr122PrivateHolderFieldHidesTheInheritedConstant()
      throws IOException {
    assertBinding("cr122", "TYPE_USE", RESOLVED, true,
        probe("cr122", "TYPE_USE"));
  }

  /** CR123: a static-on-demand holder that declares the type name (not importable) hides the inherited member type (JLS 8.5). */
  @Test
  void cr123PrivateHolderTypeHidesTheInheritedMemberType()
      throws IOException {
    assertBinding("cr123", "Target", RESOLVED, true,
        probe("cr123", "Target"));
  }

  /** CR124: a single-static holder that declares the type name as a non-static member (not importable) hides the inherited member type. */
  @Test
  void cr124NonStaticHolderTypeHidesTheInheritedMemberTypeAtTheSingleStatic()
      throws IOException {
    assertBinding("cr124", "Target", RESOLVED, true,
        probe("cr124", "Target"));
  }

  /** CR125: the hiding field need not be static. */
  @Test
  void cr125NonStaticHolderFieldHidesTheInheritedConstant()
      throws IOException {
    assertBinding("cr125", "TYPE_USE", RESOLVED, true,
        probe("cr125", "TYPE_USE"));
  }

  /** CR126: the plain on-demand type holder that declares the name hides the inherited member type. */
  @Test
  void cr126PlainOnDemandHolderTypeHidesTheInheritedMemberType()
      throws IOException {
    assertBinding("cr126", "Target", RESOLVED, true,
        probe("cr126", "Target"));
  }

  /** CR150 (pin): hiding is per namespace — a holder FIELD named like the type does not hide the inherited member TYPE. */
  @Test
  void cr150HolderFieldDoesNotHideTheInheritedMemberType()
      throws IOException {
    assertBinding("cr150", "Target", UNPROVEN, false,
        probe("cr150", "Target"));
  }

  /** CR133: a package-qualified superclass naming a NESTED type resolves; its declared member type binds. */
  @Test
  void cr133PackageQualifiedNestedSuperclassResolves() throws IOException {
    assertBinding("cr133", "Target", RESOLVED, false,
        probe("cr133", "Target"));
  }

  /** CR134: a type in scope obscures a same-named package in a qualified name (JLS 6.4.2/6.5.2) — {@code q.Base} is the member of the same-package class q, not the package q. */
  @Test
  void cr134SamePackageTypeObscuresTheQualifierPackage() throws IOException {
    assertBinding("cr134", "Target", RESOLVED, false,
        probe("cr134", "Target"));
  }

  /** CR135: a single-type import of a nested type supplies the superclass. */
  @Test
  void cr135SingleTypeImportOfANestedSuperclassResolves()
      throws IOException {
    assertBinding("cr135", "Target", RESOLVED, false,
        probe("cr135", "Target"));
  }

  /** CR136: a member type of an enclosing class obscures the qualifier package. */
  @Test
  void cr136LexicalTypeObscuresTheQualifierPackage() throws IOException {
    assertBinding("cr136", "Target", RESOLVED, false,
        probe("cr136", "Target"));
  }

  /** CR137: a type supplied by an on-demand import is the qualifier's leading type. */
  @Test
  void cr137OnDemandTypeIsTheQualifierLead() throws IOException {
    assertBinding("cr137", "Target", RESOLVED, false,
        probe("cr137", "Target"));
  }

  /** CR138: a single-type-imported type is the qualifier's leading type. */
  @Test
  void cr138SingleTypeImportIsTheQualifierLead() throws IOException {
    assertBinding("cr138", "Target", RESOLVED, false,
        probe("cr138", "Target"));
  }

  /** CR139: every further segment of a type-qualified name is a declared member type. */
  @Test
  void cr139TwoSegmentTypeQualifiedSuperclassResolves() throws IOException {
    assertBinding("cr139", "Target", RESOLVED, false,
        probe("cr139", "Target"));
  }

  /** CR140: a JDK type in scope obscures a same-named walked package — the supply cannot be read from that package. */
  @Test
  void cr140JdkTypeObscuresTheQualifierPackage() throws IOException {
    assertBinding("cr140", "Target", UNPROVEN, false,
        probe("cr140", "Target"));
  }

  /** CR141: the same, the JDK type imported explicitly. */
  @Test
  void cr141ExplicitJdkImportObscuresTheQualifierPackage()
      throws IOException {
    assertBinding("cr141", "Target", UNPROVEN, false,
        probe("cr141", "Target"));
  }

  /** CR142: a member type the enclosing class INHERITS (not declares) obscures the qualifier package — unfollowed, so it withholds. */
  @Test
  void cr142InheritedLexicalTypeObscuringTheQualifierWithholds()
      throws IOException {
    assertBinding("cr142", "Target", UNPROVEN, false,
        probe("cr142", "Target"));
  }

  /** CR143 (pin): a resolved NESTED superclass that itself names a supertype withholds (the inherited member types are not followed) — never the weaker rung's claim. */
  @Test
  void cr143NestedPackageQualifiedSuperclassNamingASupertypeWithholds()
      throws IOException {
    assertBinding("cr143", "Target", UNPROVEN, false,
        probe("cr143", "Target"));
  }

  /** CR144 (pin): the same through a type-qualified path. */
  @Test
  void cr144NestedTypeQualifiedSuperclassNamingASupertypeWithholds()
      throws IOException {
    assertBinding("cr144", "Target", UNPROVEN, false,
        probe("cr144", "Target"));
  }

  /** CR145 (pin): a segment the walked type only INHERITS is no declared member. */
  @Test
  void cr145InheritedSegmentOfAQualifiedSuperclassWithholds()
      throws IOException {
    assertBinding("cr145", "Target", UNPROVEN, false,
        probe("cr145", "Target"));
  }

  /** CR146 (pin): the same through a package-qualified path. */
  @Test
  void cr146InheritedSegmentOfAPackageQualifiedSuperclassWithholds()
      throws IOException {
    assertBinding("cr146", "Target", UNPROVEN, false,
        probe("cr146", "Target"));
  }

  /** CR147 (pin): a nested INTERFACE naming a superinterface withholds like a class naming a superclass. */
  @Test
  void cr147NestedInterfaceNamingASuperinterfaceWithholds()
      throws IOException {
    assertBinding("cr147", "Target", UNPROVEN, false,
        probe("cr147", "Target"));
  }

  /** CR127: an on-demand import of a walked NESTED type resolves to the declaring file — the nested holder's member type supplies, never an unwalked withhold. */
  @Test
  void cr127OnDemandImportOfAWalkedNestedTypeSuppliesItsMemberType()
      throws IOException {
    assertBinding("cr127", "Target", RESOLVED, false,
        probe("cr127", "Target"));
  }

  /** CR128: a static-on-demand import of a walked nested type that declares no such constant leaves the real constant the only claimant. */
  @Test
  void cr128StaticOnDemandOfAWalkedNestedTypeWithoutTheNameYieldsTheReal()
      throws IOException {
    assertBinding("cr128", "TYPE_USE", RESOLVED, true,
        probe("cr128", "TYPE_USE"));
  }

  /** CR129: a single-static import of a member type of a walked nested type resolves through the nested holder. */
  @Test
  void cr129SingleStaticImportOfANestedHolderMemberTypeResolves()
      throws IOException {
    assertBinding("cr129", "Target", RESOLVED, false,
        probe("cr129", "Target"));
  }

  /** CR130 (pin): a nested holder whose declaring file does not parse cleanly stays unwalked — the lookup never trusts a degraded unit. */
  @Test
  void cr130DegradedNestedHolderFileStaysUnwalked() throws IOException {
    assertBinding("cr130", "Target", UNPROVEN, false,
        probe("cr130", "Target"));
  }

  /** CR132: a walked file whose textual package key says p2 but whose javac package is q is no holder of p2.H — the import is unwalked, never an empty supply beside a real p2.H. */
  @Test
  void cr132SkewedTopLevelKeyIsNoHolder() throws IOException {
    assertBinding("cr132", "Target", UNPROVEN, false,
        probe("cr132", "Target"));
  }

  /** CR148 (pin): a nested holder whose containing top-level name is declared by two files is a duplicate — unwalked, never first-file-wins. */
  @Test
  void cr148DuplicatedContainingTypeStaysUnwalked() throws IOException {
    assertBinding("cr148", "Target", UNPROVEN, false,
        probe("cr148", "Target"));
  }

  /** CR149: the containing-file lookup walks every nesting level, not one parent step. */
  @Test
  void cr149TwoLevelNestedHolderResolves() throws IOException {
    assertBinding("cr149", "Target", RESOLVED, false,
        probe("cr149", "Target"));
  }

  /** CR151: a multi-level chain (`Decl extends Mid`, `Mid extends Base2`, `Target` in `Base2`) is unfollowed past the first level — javac binds Base2.Target, so the import rung must never claim. */
  @Test
  void cr151MultiLevelChainWithholds() throws IOException {
    assertBinding("cr151", "Target", UNPROVEN, false,
        probe("cr151", "Target"));
  }

  /** CR152: a class owner's `implements` clause beside its `extends` is unfollowed — javac binds the interface's member type. */
  @Test
  void cr152ClassImplementsClauseWithholds() throws IOException {
    assertBinding("cr152", "Target", UNPROVEN, false,
        probe("cr152", "Target"));
  }

  /** CR153: an interface owner's superinterfaces after the first are unfollowed — javac binds the third superinterface's member type. */
  @Test
  void cr153LaterSuperinterfaceWithholds() throws IOException {
    assertBinding("cr153", "Target", UNPROVEN, false,
        probe("cr153", "Target"));
  }

  /** CR154: a class owner with only an `implements` clause (no `extends`) has an unfollowed clause. */
  @Test
  void cr154ImplementsOnlyClassWithholds() throws IOException {
    assertBinding("cr154", "Target", UNPROVEN, false,
        probe("cr154", "Target"));
  }

  /** CR155: an enum owner's `implements` clause is unfollowed. */
  @Test
  void cr155EnumImplementsClauseWithholds() throws IOException {
    assertBinding("cr155", "Target", UNPROVEN, false,
        probe("cr155", "Target"));
  }

  /** CR156: a record owner's `implements` clause is unfollowed. */
  @Test
  void cr156RecordImplementsClauseWithholds() throws IOException {
    assertBinding("cr156", "Target", UNPROVEN, false,
        probe("cr156", "Target"));
  }

  /** CR160: a clause naming a JDK type outside java.lang and java.lang.annotation is unestablishable — withhold, never the on-demand real annotation. */
  @Test
  void cr160NonLangJdkClauseWithholds() throws IOException {
    assertBinding("cr160", "Target", UNPROVEN, false,
        probe("cr160", "Target"));
  }

  /** CR161: (pin, javac-invalid by nature) the field-lane twin of cr151 — an inherited field two levels up withholds. */
  @Test
  void cr161MultiLevelChainFieldWithholds() throws IOException {
    assertBinding("cr161", "TYPE_USE", UNPROVEN, false,
        probe("cr161", "TYPE_USE"));
  }

  /** CR162: (pin, javac-invalid by nature) the field-lane twin of cr152 — an interface constant through an `implements` clause withholds. */
  @Test
  void cr162ImplementsClauseFieldWithholds() throws IOException {
    assertBinding("cr162", "TYPE_USE", UNPROVEN, false,
        probe("cr162", "TYPE_USE"));
  }

  /** CR163: hiding is per namespace — a first-level FIELD named Target does not hide the second level's member TYPE (javac binds Base2.Target). */
  @Test
  void cr163FirstLevelFieldDoesNotHideTheMemberType() throws IOException {
    assertBinding("cr163", "Target", UNPROVEN, false,
        probe("cr163", "Target"));
  }

  /** CR166: a first-level PRIVATE Target hides the chain, but a sibling interface's Target is still unfollowed (javac binds I.Target). */
  @Test
  void cr166PrivateFirstLevelDoesNotHideTheSibling() throws IOException {
    assertBinding("cr166", "Target", UNPROVEN, false,
        probe("cr166", "Target"));
  }

  /** CR167: the owner's unfollowed `implements` clause beats the enclosing class's declared Target (javac binds I.Target). */
  @Test
  void cr167OwnerClauseBeatsTheEnclosingDeclaration() throws IOException {
    assertBinding("cr167", "Target", UNPROVEN, false,
        probe("cr167", "Target"));
  }

  /** CR169: a generic owner's `implements` clause is unfollowed (the type parameter is unrelated to the spelling). */
  @Test
  void cr169GenericOwnerImplementsClauseWithholds() throws IOException {
    assertBinding("cr169", "Target", UNPROVEN, false,
        probe("cr169", "Target"));
  }

  /** CR170: a first-level supertype that names its own supertype is unfollowed even when that supertype is a JDK interface. */
  @Test
  void cr170FirstLevelSupertypeNamingASupertypeWithholds() throws IOException {
    assertBinding("cr170", "Target", UNPROVEN, false,
        probe("cr170", "Target"));
  }

  /** CR171: every `implements` entry is checked, not only the first (javac binds B.Target). */
  @Test
  void cr171SecondImplementsEntryWithholds() throws IOException {
    assertBinding("cr171", "Target", UNPROVEN, false,
        probe("cr171", "Target"));
  }

  /** CR172 (pin, javac-invalid by nature): a wildcard-carrying `implements` entry is never admitted — the sibling clauses withhold, never read it by erasure as a decided-empty supplier. */
  @Test
  void cr172NeverAdmittedImplementsEntryWithholds() throws IOException {
    assertBinding("cr172", "Target", UNPROVEN, false,
        probe("cr172", "Target"));
  }

  /** CR173: a class owner's walked `implements` entry that declares nothing but names a supertype is unfollowed (javac binds J.Target). */
  @Test
  void cr173ClassSiblingNamingASupertypeWithholds() throws IOException {
    assertBinding("cr173", "Target", UNPROVEN, false,
        probe("cr173", "Target"));
  }

  /** CR174: an interface owner's later superinterface that declares nothing but names a supertype is unfollowed (javac binds J.Target). */
  @Test
  void cr174InterfaceSiblingNamingASupertypeWithholds() throws IOException {
    assertBinding("cr174", "Target", UNPROVEN, false,
        probe("cr174", "Target"));
  }

  /** CR175: an unscanned same-package interface in an `implements` clause could declare Target — never read as no supply (javac binds I.Target). */
  @Test
  void cr175UnscannedSamePackageImplementsClauseWithholds() throws IOException {
    assertBinding("cr175", "Target", UNPROVEN, false,
        probe("cr175", "Target"));
  }

  /** CR176: an unscanned same-package superclass could declare Target — the first level withholds (javac binds I.Target). */
  @Test
  void cr176UnscannedSamePackageSuperclassWithholds() throws IOException {
    assertBinding("cr176", "Target", UNPROVEN, false,
        probe("cr176", "Target"));
  }

  /** CR177: an interface owner's first superinterface that no scanned file declares withholds (javac binds I.Target). */
  @Test
  void cr177UnscannedSamePackageFirstSuperinterfaceWithholds() throws IOException {
    assertBinding("cr177", "Target", UNPROVEN, false,
        probe("cr177", "Target"));
  }

  /** CR178: an interface owner whose first superinterface names a JDK-supplied type abstains at the first level (a same-package `Runnable` the scan never saw would bind first, JLS 6.4.1) — the abstention preempts the sibling-clause evidence. */
  @Test
  void cr178JdkSuppliedFirstSuperinterfaceAbstainsPreemptingSiblingClause() throws IOException {
    assertBinding("cr178", "Target", UNPROVEN, false,
        probe("cr178", "Target"));
  }

  /** CR183: a type parameter beside a JDK-supplied `implements` name (a same-package `Runnable` the scan never saw would bind its member before the type parameter, the cr42 pin) — the inherited rung abstains first, never the type parameter. */
  @Test
  void cr183TypeParameterBesideUnscannedShadowingClauseWithholds() throws IOException {
    assertBinding("cr183", "Target", UNPROVEN, false,
        probe("cr183", "Target"));
  }

  /** CR186: an unscanned same-package supertype whose name is the binary spelling of a JDK nested type (javac binds p.Thread$State — its binary-name fallback loses to the same-package supplier) withholds — never the import fall-through. */
  @Test
  void cr186UnscannedSamePackageBinaryNamedSuperclassWithholds() throws IOException {
    assertBinding("cr186", "Target", UNPROVEN, false,
        probe("cr186", "Target"));
  }

  /** CR187: a sibling clause naming a JDK nested type by its binary spelling withholds (an accepted recall loss; javac binds the JDK type, which declares no Target). */
  @Test
  void cr187JdkNestedBinaryNamedSiblingClauseWithholds() throws IOException {
    assertBinding("cr187", "Target", UNPROVEN, false,
        probe("cr187", "Target"));
  }

  /** CR188: an interface's first superinterface naming a JDK nested type by its binary spelling withholds (an accepted recall loss, the first-level route). */
  @Test
  void cr188JdkNestedBinaryNamedFirstSuperinterfaceWithholds() throws IOException {
    assertBinding("cr188", "Target", UNPROVEN, false,
        probe("cr188", "Target"));
  }

  /** CR189: an unwalked on-demand package beside a JDK nested binary name withholds (javac-ambiguous when the package supplies it; the cr172 precedent). */
  @Test
  void cr189UnwalkedPackageBesideJdkNestedBinaryNameWithholds() throws IOException {
    assertBinding("cr189", "Target", UNPROVEN, false,
        probe("cr189", "Target"));
  }

  /** CR190: a JDK-supplied simple sibling-clause name (`implements Runnable`) — a same-package shadow the scan never saw would bind its inherited member first (JLS 6.4.1), so the clause withholds, never the import fall-through. */
  @Test
  void cr190JdkSuppliedSiblingClauseWithUnscannedShadowWithholds()
      throws IOException {
    assertBinding("cr190", "Target", UNPROVEN, false,
        probe("cr190", "Target"));
  }

  /** CR191: the java.lang.annotation twin — `implements Retention` beside an explicit on-demand java.lang.annotation import; a same-package `Retention` the scan never saw would bind first, so the clause withholds. */
  @Test
  void cr191JdkSuppliedAnnotationNamedClauseWithholds() throws IOException {
    assertBinding("cr191", "Target", UNPROVEN, false,
        probe("cr191", "Target"));
  }

  /** CR192: the field-lane pin of cr190 — a JDK-supplied `implements` name withholds the inherited FIELDS too (an unscanned shadow could declare the constant), never the static-import fall-through. */
  @Test
  void cr192JdkSuppliedSiblingClauseFieldLaneWithholds() throws IOException {
    assertBinding("cr192", "TYPE_USE", UNPROVEN, false,
        probe("cr192", "TYPE_USE"));
  }

  /** CR193 (control): a WALKED same-package `Runnable` declaring nothing and naming no supertype — the same-package rung resolves it, so the real annotation still binds (no over-abstention). */
  @Test
  void cr193WalkedSamePackageJdkNamedClaimantResolves() throws IOException {
    assertBinding("cr193", "Target", RESOLVED, true,
        probe("cr193", "Target"));
  }

  // ------------------------------------------------------------------
  // The agreeing lane (the parameterized pins), one row per battery
  // cell and spelling.
  // ------------------------------------------------------------------

  /** The agreeing pins: one parameterized row per battery cell — (id, spelling, outcome, real). */
  @ParameterizedTest(name = "{0} ({1})")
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
        Arguments.of("cr157", "Target", RESOLVED, false),
        Arguments.of("cr158", "Target", UNPROVEN, false),
        Arguments.of("cr159", "Target", RESOLVED, true),
        Arguments.of("cr164", "Target", RESOLVED, true),
        Arguments.of("cr165", "Target", RESOLVED, false),
        Arguments.of("cr168", "Target", RESOLVED, false),
        Arguments.of("cr179", "Target", RESOLVED, false),
        Arguments.of("cr180", "Target", RESOLVED, true),
        Arguments.of("cr181", "Target", UNPROVEN, false),
        Arguments.of("cr182", "Target", UNPROVEN, false),
        Arguments.of("cr184", "Target", UNPROVEN, false),
        Arguments.of("cr185", "Target", UNPROVEN, false),
        Arguments.of("t03", "TYPE_USE", RESOLVED, true),
        Arguments.of("t11", "TYPE_USE", RESOLVED, true));
  }
}
