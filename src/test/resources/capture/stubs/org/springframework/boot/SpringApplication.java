package org.springframework.boot;

/**
 * Test-lane stub at the canonical Spring Boot FQN (no runtime vendored,
 * PLAN-258 R2-3): boots the {@link CaptureControl#CONTEXT} the test
 * configured instead of a real container. The harness's reflection runs
 * against this surface unchanged.
 */
public final class SpringApplication {

  private SpringApplication() {}

  public static Object run(Class<?> primarySource, String[] args) {
    return CaptureControl.CONTEXT;
  }
}
