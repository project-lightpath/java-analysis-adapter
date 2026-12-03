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
   * Production marker: Maven injects the literal goal name {@code "validate"}
   * via the {@code ${mojoExecution.goal}} object-graph expression, which no
   * {@code -D} user property can supply, override, or blank — unlike
   * {@code ${java.version}}, which {@code mvn -Djava.version=…} (including an
   * unresolved expression that resolves to null) can manipulate. When the
   * marker equals the goal name, the compared value is derived from
   * {@link Runtime#version()}, which no Maven property can override. Any other
   * value (including a version-looking string) means direct instantiation in
   * tests: record-only. The field value is never the compared version.
   */
  @Parameter(defaultValue = "${mojoExecution.goal}", readonly = true)
  private String analysisJavaVersion;

  /** Loads the generated reports and fails when the reviewed lint contract is violated. */
  @Override
  public void execute() throws MojoExecutionException, MojoFailureException {
    try {
      String analysisJvm;
      if (analysisJavaVersion == null) {
        // Direct instantiation in tests — record-only (unchanged behavior).
        analysisJvm = null;
      } else if (!"validate".equals(analysisJavaVersion)) {
        // Maven 3 does not enforce readonly parameters (MNG-5001): a POM
        // <configuration> block can override the marker. Any non-"validate"
        // value is tampering — refuse to run without toolchain enforcement
        // rather than silently falling to the record-only path.
        throw new MojoFailureException(
            "java lint gate: production marker parameter was tampered with "
            + "(POM configuration can override readonly parameters in Maven 3, "
            + "MNG-5001); refusing to run without toolchain enforcement");
      } else {
        analysisJvm = JavaLintValidator.runtimeJavaVersion();
      }
      JavaLintValidator.ValidationReport report =
          new JavaLintValidator(baseDirectory.toPath()).validate(enforce, analysisJvm);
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
