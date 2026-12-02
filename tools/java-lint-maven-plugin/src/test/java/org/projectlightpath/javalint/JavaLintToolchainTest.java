package org.projectlightpath.javalint;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import org.apache.maven.plugin.MojoFailureException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Regression tests for the #64 analysis-JVM toolchain enforcement: the lint gate
 * must only trust PMD measurements produced under the pinned Temurin JDK, because
 * the GodClass measurement empirically diverges across JVM majors (issue #64).
 */
class JavaLintToolchainTest {
  private static final String RULESET = """
      <ruleset>
        CognitiveComplexity CyclomaticComplexity NPathComplexity NcssCount
        ExcessiveParameterList AvoidCatchingGenericException PreserveStackTrace
        UnusedPrivateMethod CommentRequired
      </ruleset>
      """;

  @TempDir Path temp;

  /** A run under the pinned analysis JVM passes with a recorded toolchain line. */
  @Test
  void pinnedAnalysisJvmPassesEnforcement() throws Exception {
    writeProject(temp);

    JavaLintValidator.ValidationReport report =
        new JavaLintValidator(temp).validate(true, "17.0.21.1");

    assertTrue(report.passed());
    assertEquals(0, report.configurationErrorCount());
    assertTrue(report.messages().stream().anyMatch(message ->
        message.contains("analysis JVM: 17.0.21.1")));
  }

  /** A measurement taken on another JVM fails the enforced gate. */
  @Test
  void wrongAnalysisJvmFailsEnforcement() throws Exception {
    writeProject(temp);

    JavaLintValidator.ValidationReport report =
        new JavaLintValidator(temp).validate(true, "27.0.1");

    assertTrue(!report.passed());
    assertEquals(1, report.configurationErrorCount());
    assertTrue(report.messages().stream().anyMatch(message ->
        message.contains("analysis JVM") && message.contains("17.0.21.1")));
  }

  /** Report-only mode also refuses a wrong-JVM measurement (it feeds baselines). */
  @Test
  void wrongAnalysisJvmFailsReportOnlyMode() throws Exception {
    writeProject(temp);

    JavaLintValidator.ValidationReport report =
        new JavaLintValidator(temp).validate(false, "27.0.1");

    assertTrue(!report.passed());
    assertEquals(1, report.configurationErrorCount());
  }

  /** The legacy overload (no injected JVM) records but never fails: test-only path. */
  @Test
  void legacyValidateNeverFailsWithoutInjectedJvm() throws Exception {
    writeProject(temp);

    JavaLintValidator.ValidationReport report = new JavaLintValidator(temp).validate(true);

    assertTrue(report.passed());
    assertEquals(0, report.configurationErrorCount());
  }

  /** A blank injected version cannot spoof the "not injected" test-only path. */
  @Test
  void blankAnalysisJvmIsRejected() throws Exception {
    writeProject(temp);

    JavaLintValidator.ValidationReport report =
        new JavaLintValidator(temp).validate(true, " ");

    assertTrue(!report.passed());
    assertEquals(1, report.configurationErrorCount());
    assertTrue(report.messages().stream().anyMatch(message ->
        message.contains("analysis JVM version is blank")));
  }

  /**
   * The Maven goal compares the RUNNING JVM (Runtime.version-derived, not
   * spoofable via -D) whenever Maven injected the marker parameter. On a host
   * that is not the pinned JDK this must fail; on the pinned JDK it must pass.
   * Both branches assert the same property: injection switches the goal from
   * record-only to enforcing the running JVM.
   */
  @Test
  void mojoEnforcesTheRunningJvmWhenMavenInjects() throws Exception {
    writeProject(temp);

    boolean hostIsPinned =
        JavaLintValidator.ENFORCED_JAVA_VERSION.equals(JavaLintValidator.runtimeJavaVersion());
    if (hostIsPinned) {
      assertDoesNotThrow(() -> configure(temp, true, "injected-by-maven").execute());
    } else {
      MojoFailureException failure = assertThrows(
          MojoFailureException.class,
          () -> configure(temp, true, "injected-by-maven").execute());
      assertTrue(failure.getMessage().contains("report/configuration error"));
    }
  }

  /**
   * A spoofed {@code -Djava.version} cannot change the compared value: the
   * marker is injected (non-null) but the comparison still uses the running
   * JVM, so a non-pinned host fails even with the pinned string "injected".
   */
  @Test
  void mojoIgnoresInjectedVersionStrings() throws Exception {
    writeProject(temp);

    boolean hostIsPinned =
        JavaLintValidator.ENFORCED_JAVA_VERSION.equals(JavaLintValidator.runtimeJavaVersion());
    if (hostIsPinned) {
      assertDoesNotThrow(() -> configure(temp, true, "17.0.21.1").execute());
    } else {
      assertThrows(
          MojoFailureException.class,
          () -> configure(temp, true, "17.0.21.1").execute());
    }
  }

  /** The runtime-version derivation strips the build suffix and optional patch. */
  @Test
  void runtimeJavaVersionMatchesJavaVersionForm() {
    assertEquals(
        System.getProperty("java.version").split("\\+")[0],
        JavaLintValidator.runtimeJavaVersion(),
        "Runtime.version()-derived form must equal the java.version form on an "
            + "unspoofed JVM (host: " + System.getProperty("java.version") + ")");
  }

  private static ValidateJavaLintMojo configure(
      Path root, boolean enforce, String analysisJavaVersion) throws Exception {
    ValidateJavaLintMojo mojo = new ValidateJavaLintMojo();
    setField(mojo, "baseDirectory", root.toFile());
    setField(mojo, "enforce", enforce);
    setField(mojo, "analysisJavaVersion", analysisJavaVersion);
    return mojo;
  }

  private static void setField(Object target, String name, Object value) throws Exception {
    Field field = target.getClass().getDeclaredField(name);
    field.setAccessible(true);
    field.set(target, value);
  }

  private static void writeProject(Path root) throws Exception {
    Files.createDirectories(root.resolve("config"));
    Files.createDirectories(root.resolve("target"));
    Files.createDirectories(root.resolve("src/main/java"));
    Files.writeString(root.resolve("config/pmd-production.xml"), RULESET);
    Files.writeString(root.resolve("config/java-lint-baseline.json"), baseline());
    Files.writeString(root.resolve("target/pmd.xml"), "<pmd version=\"7.17.0\"/>");
    Files.writeString(root.resolve("target/cpd.xml"), "<pmd-cpd pmdVersion=\"7.17.0\"/>");
    Files.writeString(root.resolve("target/java-lint-effective-pom.xml"), effectivePom());
    Files.writeString(root.resolve("src/main/java/Fixture.java"), "class Fixture {}\n");
  }

  private static String baseline() throws Exception {
    return """
        {
          "schemaVersion": 1,
          "pmd": {
            "findings": [],
            "includeTests": false,
            "minimumPriority": 3,
            "pmdVersion": "7.17.0",
            "rulesetSha256": "%s",
            "rulesets": ["config/pmd-production.xml"],
            "sourceScope": ["src/main/java"]
          },
          "cpd": {"findings": [], "minimumTokens": 100, "pmdVersion": "7.17.0"}
        }
        """.formatted(sha256(RULESET));
  }

  private static String effectivePom() {
    return """
        <project xmlns="http://maven.apache.org/POM/4.0.0">
          <build>
            <sourceDirectory>src/main/java</sourceDirectory>
            <plugins><plugin>
              <groupId>org.apache.maven.plugins</groupId>
              <artifactId>maven-pmd-plugin</artifactId>
              <configuration>
                <rulesets><ruleset>config/pmd-production.xml</ruleset></rulesets>
                <includeTests>false</includeTests>
                <minimumPriority>3</minimumPriority>
                <minimumTokens>100</minimumTokens>
              </configuration>
            </plugin></plugins>
          </build>
        </project>
        """;
  }

  private static String sha256(String value) throws Exception {
    return HexFormat.of().formatHex(
        MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
  }
}
