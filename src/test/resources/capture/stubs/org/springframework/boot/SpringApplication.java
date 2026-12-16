package org.springframework.boot;

/**
 * Test-lane stub at the canonical Spring Boot FQN (no runtime vendored,
 * PLAN-258 R2-3): boots the {@link CaptureControl#CONTEXT} the test
 * configured instead of a real container. The harness's reflection runs
 * against this surface unchanged.
 *
 * <p>CodeRabbit round-22: the instance-constructor path
 * ({@code new SpringApplication(Class)} + {@code setWebApplicationType}
 * + {@code run(String[])}) models the programmatic headless override
 * that outranks every property source — an EnvironmentPostProcessor
 * with {@code addFirst} can outrank the run-argument form but not the
 * programmatic one.
 */
public final class SpringApplication {

  private SpringApplication() {}

  public static Object run(Class<?> primarySource, String[] args) {
    return CaptureControl.CONTEXT;
  }

  /** The instance shape the round-22/23 harness prefers — Boot 2.7's real
   *  varargs signature: SpringApplication(Class<?>... primarySources). */
  public SpringApplication(Class<?>... primarySources) {}

  /** Records the programmatic override; the stub accepts any value. */
  public void setWebApplicationType(WebApplicationType webApplicationType) {}

  /** Boots the configured context (the static run equivalent). */
  public Object run(String[] args) {
    return CaptureControl.CONTEXT;
  }
}
