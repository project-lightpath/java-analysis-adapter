package com.projectlightpath.analysis.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.RowSpec;
import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.analyze;
import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.assertFactExists;
import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.assertProfiles;
import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.assertWildcardMarker;
import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.conditionRows;
import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.consumerSource;
import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.helperSource;
import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.profileRows;
import static com.projectlightpath.analysis.java.ConditionProfileSurfaceMatrixSupport.write;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The #283-freeze LIFT cells (owner ruling, 2026-12-18): the legacy
 * condition/profile trust probe must consult the CROSS-FILE
 * SUPERCLASS-INHERITED member-type shadow — the same JLS 6.4.1 arm the
 * canonical lookup and the ladder trust loop already apply. The shape:
 * no single-type import (the probe's early return), a canonical
 * ON-DEMAND import (the wildcard binding force), and a cross-file
 * superclass declaring a member annotation of the row's simple name —
 * the occurrence binds the INHERITED member (JLS 6.4.1: inherited
 * members sit above on-demand imports), so the wildcard is NOT the
 * binding force: the probe must return FALSE (no trust, no marker —
 * the "provably wins" arm, mirroring the in-file namesake controls).
 * Pre-lift the probe trusted the shadowed value — the fabrication
 * class the ladder fix closed (PR #335, round-3 thread 4973039330).
 *
 * <p>The GENERATED matrices stay untouched (their cross-file wildcard
 * control is the SAME-PACKAGE namesake, deliberately admitted WITH
 * the marker — JLS-correct binding, axis 10b's re-baseline; no
 * generated cell covers the inherited shape, the matrix-impact check
 * run before this lift). The #264 charter still owns the lanes'
 * ladder migration; this lift closes only the miss.
 */
class ConditionProfileInheritedShadowLiftTest {
  @TempDir
  Path temp;

  /**
   * The condition lane: a superclass-declared member {@code Conditional}
   * wins over the wildcard import at the producer method block — the
   * shadowed value is not trusted, and the binding is PROVEN (no
   * ambiguity marker), exactly like the in-file namesake control.
   */
  @Test
  void inheritedNamesakeWinsOverWildcardTrust() throws IOException {
    RowSpec row = conditionRows().get(1);
    String name = row.simpleName();
    Path root = temp.resolve("lift-condition/src/main/java");
    write(root, "demo/Top.java", "package demo;\n"
        + "public class Top {\n"
        + "  public @interface " + name + " { String value() default \"\"; }\n"
        + "}\n");
    write(root, "demo/Helper.java", helperSource());
    write(root, "demo/Config.java", "package demo;\n"
        + "import org.springframework.boot.autoconfigure.condition.*;\n"
        + "import jakarta.enterprise.context.ApplicationScoped;\n"
        + "import jakarta.enterprise.inject.Produces;\n"
        + "@ApplicationScoped public class Config extends Top {\n"
        + "  @" + name + "(\"shadow\")\n"
        + "  @Produces public Helper make() { return null; }\n"
        + "}\n");
    write(root, "demo/Bean.java", consumerSource());
    SemanticCallFacts.Fact fact = assertFactExists(analyze(temp, root));
    assertEquals(Set.of(),
        ConditionProfileSurfaceMatrixSupport.conditionSet(fact),
        () -> fact.evidence().toString());
    assertWildcardMarker(fact, "javacConditionWildcard", "");
  }

  /**
   * The profile lane twin: the same probe, the {@code Profile} row —
   * the shared {@code canonicalAmbiguity} gate covers both lanes, and
   * the twin pins the profile arm against a lane-specific regression.
   */
  @Test
  void inheritedNamesakeWinsOverWildcardTrustProfileTwin() throws IOException {
    RowSpec row = profileRows().get(1);
    String name = row.simpleName();
    Path root = temp.resolve("lift-profile/src/main/java");
    write(root, "demo/Top.java", "package demo;\n"
        + "public class Top {\n"
        + "  public @interface " + name + " { String value() default \"\"; }\n"
        + "}\n");
    write(root, "demo/Helper.java", helperSource());
    write(root, "demo/Config.java", "package demo;\n"
        + "import org.springframework.context.annotation.*;\n"
        + "import jakarta.enterprise.context.ApplicationScoped;\n"
        + "import jakarta.enterprise.inject.Produces;\n"
        + "@ApplicationScoped public class Config extends Top {\n"
        + "  @" + name + "(\"shadow\")\n"
        + "  @Produces public Helper make() { return null; }\n"
        + "}\n");
    write(root, "demo/Bean.java", consumerSource());
    SemanticCallFacts.Fact fact = assertFactExists(analyze(temp, root));
    assertProfiles(fact, Set.of());
    assertWildcardMarker(fact, "javacProfileWildcard", "");
  }

  /**
   * The HEADER-scope control (CodeRabbit round 1 on PR #336): the fix's
   * class-header arm. At a type's OWN header the own-superclass's
   * inherited member is NOT in scope (the recorded JDK-4901280 ruling;
   * chain-only skips the zeroth level), so the own-superclass namesake
   * produces the SAME outcome as the no-namesake baseline — the
   * probe-verified pair below (the condition CLASS-row pipeline
   * declines the on-demand-only header spelling upstream of the trust
   * fold, so both shapes render empty with no marker).
   *
   * <p>DETECTION SCOPE (CodeRabbit round 2 on PR #336): this control
   * does NOT exercise the inherited-shadow arm — the class-row
   * pipeline declines the on-demand-only header spelling upstream of
   * the trust fold, so both shapes' empty/no-marker outcomes are
   * independent of the arm, and a zeroth-level scope regression is
   * INVISIBLE here. The control documents the boundary only. The
   * DISCRIMINATING pins for the arm live on the OTHER lanes through
   * the SHARED InheritedMemberNames consult: the veto lane's C13 (a
   * bean child extending a namesake-bearing base keeps its veto at
   * its OWN header — the HEADER zeroth-level EXCLUSION reddens if
   * the arm wrongly includes the owner's direct superclass), the
   * injection lane's nested-header cell from #335 (the HEADER chain
   * FIRE), and the observer lane's C15 (a real dollar-chain BODY
   * fire).
   *
   * <p>The bot's requested ENCLOSING-chain sub-cell (a nested owner
   * inside an OUTER that extends the namesake-bearing base) is
   * UNCONSTRUCTIBLE in this lane's fixture harness — three probe runs
   * (the nested-header injection selection, the single-type-import
   * consumer form, and the nested-owner producer form all yield ZERO
   * bean candidates; this lane's candidate registration handles
   * top-level shapes only).
   */
  @Test
  void headerScopeControls() throws IOException {
    RowSpec row = conditionRows().get(0);
    String name = row.simpleName();
    String source = "@" + name + "(\"shadow\")";

    // The own-superclass exclusion: Helper extends Top, the annotation
    // at Helper's OWN class header — chain-only skips the zeroth level,
    // no shadow: the SAME outcome as the no-namesake baseline.
    Path ownRoot = temp.resolve("lift-header-own/src/main/java");
    write(ownRoot, "demo/Top.java", "package demo;\n"
        + "public class Top {\n"
        + "  public @interface " + name + " { String value() default \"\"; }\n"
        + "}\n");
    write(ownRoot, "demo/Helper.java", "package demo;\n"
        + "import org.springframework.boot.autoconfigure.condition.*;\n"
        + "import jakarta.enterprise.context.ApplicationScoped;\n"
        + "@ApplicationScoped\n"
        + source + "\n"
        + "public class Helper extends Top {\n"
        + "}\n");
    write(ownRoot, "demo/Bean.java", consumerSource());
    SemanticCallFacts.Fact ownFact = assertFactExists(analyze(temp, ownRoot));
    assertEquals(Set.of(),
        ConditionProfileSurfaceMatrixSupport.conditionSet(ownFact),
        () -> "the OWN superclass's inherited member is not in scope at "
            + "the type's own header (JDK-4901280, chain-only skips the "
            + "zeroth level) — the outcome matches the no-namesake "
            + "baseline; fact: " + ownFact.evidence());
    assertWildcardMarker(ownFact, "javacConditionWildcard", "");

    // The no-namesake baseline control: the identical shape WITHOUT the
    // superclass namesake — the two outcomes render EQUAL. NOTE: this
    // pair does NOT detect a zeroth-level scope regression (neither
    // outcome depends on the inherited-shadow arm — the class-row
    // pipeline declines upstream of the trust fold; see the javadoc's
    // DETECTION SCOPE paragraph for the discriminating cross-lane
    // pins).
    Path baseRoot = temp.resolve("lift-header-baseline/src/main/java");
    write(baseRoot, "demo/Helper.java", "package demo;\n"
        + "import org.springframework.boot.autoconfigure.condition.*;\n"
        + "import jakarta.enterprise.context.ApplicationScoped;\n"
        + "@ApplicationScoped\n"
        + source + "\n"
        + "public class Helper {\n"
        + "}\n");
    write(baseRoot, "demo/Bean.java", consumerSource());
    SemanticCallFacts.Fact baseFact = assertFactExists(analyze(temp, baseRoot));
    assertEquals(
        ConditionProfileSurfaceMatrixSupport.conditionSet(baseFact),
        ConditionProfileSurfaceMatrixSupport.conditionSet(ownFact),
        () -> "the own-superclass header shape and the no-namesake "
            + "baseline render IDENTICALLY (the exclusion); facts: "
            + baseFact.evidence() + " vs " + ownFact.evidence());
  }
}
