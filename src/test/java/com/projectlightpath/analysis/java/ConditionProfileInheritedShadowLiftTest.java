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
}
