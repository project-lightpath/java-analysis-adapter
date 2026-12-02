package org.projectlightpath.javalint;

import java.io.File;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;

/** Maven goal that enforces the production PMD/CPD lint contract for a project. */
@Mojo(name = "validate", requiresProject = true, threadSafe = true)
public final class ValidateJavaLintMojo extends AbstractMojo {
  /** Project root containing config/, target/, and src/. */
  @Parameter(defaultValue = "${project.basedir}", readonly = true, required = true)
  private File baseDirectory;

  /** Whether new PMD/CPD findings should fail the goal. */
  @Parameter(property = "javaLint.enforce", defaultValue = "true")
  private boolean enforce;

  /**
   * Maven-injected marker ({@code ${java.version}}), used ONLY to distinguish a
   * real Maven run (always injected, never {@code null}) from direct
   * instantiation in tests ({@code null} → record-only). It is deliberately
   * never the compared value: CLI {@code -D} values (including
   * {@code -Djava.version=…}) propagate into the Maven JVM's system properties,
   * so any property-derived string is spoofable. The version actually compared
   * is derived from {@link Runtime#version()}, which no Maven property can
   * override. Not user-settable: the parameter has no {@code property}
   * attribute.
   */
  @Parameter(defaultValue = "${java.version}")
  private String analysisJavaVersion;

  /** Loads the generated reports and fails when the reviewed lint contract is violated. */
  @Override
  public void execute() throws MojoExecutionException, MojoFailureException {
    try {
      JavaLintValidator.ValidationReport report =
          new JavaLintValidator(baseDirectory.toPath()).validate(
              enforce,
              analysisJavaVersion == null ? null : JavaLintValidator.runtimeJavaVersion());
      report.messages().forEach(message -> getLog().info(message));
      if (!report.passed()) {
        throw new MojoFailureException(report.failureMessage());
      }
    } catch (MojoFailureException error) {
      throw error;
    } catch (Exception error) {
      throw new MojoExecutionException("Java lint report validation failed", error);
    }
  }
}
