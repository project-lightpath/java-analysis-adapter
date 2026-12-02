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
   * {@code java.version} of the JVM that produced the PMD measurement. Injected
   * by Maven on every real run, so toolchain enforcement always fires;
   * {@code null} under direct instantiation (tests) skips enforcement.
   * Deliberately NOT user-settable from the command line: without
   * {@code property =}, {@code -DjavaLint.analysisJavaVersion=…} cannot spoof
   * or blank the pin (review finding 1, PR #123 round 1).
   */
  @Parameter(defaultValue = "${java.version}")
  private String analysisJavaVersion;

  /** Loads the generated reports and fails when the reviewed lint contract is violated. */
  @Override
  public void execute() throws MojoExecutionException, MojoFailureException {
    try {
      JavaLintValidator.ValidationReport report =
          new JavaLintValidator(baseDirectory.toPath()).validate(enforce, analysisJavaVersion);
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
