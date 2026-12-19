package org.springframework.boot;

/**
 * Test-lane stub at the canonical Spring Boot FQN (no runtime vendored,
 * PLAN-258 R2-3): boots the {@link CaptureControl#CONTEXT} the test
 * configured instead of a real container. The harness's reflection runs
 * against this surface unchanged.
 *
 * <p>PR-315 review (boot-precedence correction): Boot binds
 * {@code spring.main.*} properties onto the application instance during
 * {@code run}, AFTER the programmatic {@code setWebApplicationType} call
 * — a property source supplying {@code spring.main.web-application-type}
 * REPLACES the setter value. The stub models the hostile case
 * unconditionally: the effective type starts as {@code SERVLET} (as if
 * the application's own properties supplied it) and only a
 * higher-precedence run argument ({@code --spring.main.web-application-type=none})
 * restores {@code NONE} — so a cell asserting {@code EFFECTIVE == NONE}
 * proves the harness rides the run argument, not the setter. A hostile
 * {@code EnvironmentPostProcessor} with {@code addFirst} can still
 * outrank the run argument — the documented residual (the real Boot
 * surface has no programmatic override that survives environment
 * binding).
 */
public final class SpringApplication {

  /** The LAST programmatic setter value (or null when never set). */
  public static WebApplicationType LAST_SET_WEB_APPLICATION_TYPE;

  /** The EFFECTIVE type after run()'s modeled environment binding. */
  public static WebApplicationType EFFECTIVE_WEB_APPLICATION_TYPE;

  /** How many times the LEGACY static run(Class, String[]) booted. */
  public static int STATIC_RUN_COUNT;

  private SpringApplication() {}

  public static Object run(Class<?> primarySource, String[] args) {
    STATIC_RUN_COUNT = STATIC_RUN_COUNT + 1;
    applyModeledEnvironmentBinding(args);
    return CaptureControl.CONTEXT;
  }

  /** Boot 2.7's real varargs signature: SpringApplication(Class<?>...). */
  public SpringApplication(Class<?>... primarySources) {}

  /** Records the programmatic override; run()'s binding may replace it. */
  public void setWebApplicationType(WebApplicationType webApplicationType) {
    LAST_SET_WEB_APPLICATION_TYPE = webApplicationType;
  }

  /** Boots the configured context (the static run equivalent). */
  public Object run(String[] args) throws Throwable {
    if (CaptureControl.INSTANCE_RUN_FAILURE != null) {
      throw CaptureControl.INSTANCE_RUN_FAILURE;
    }
    applyModeledEnvironmentBinding(args);
    return CaptureControl.CONTEXT;
  }

  /**
   * The modeled {@code bindToSpringApplication}: an application property
   * supplying {@code spring.main.web-application-type} outranks the
   * setter (modeled as the SERVLET default); a command-line run argument
   * is a higher-precedence property source and wins over it.
   */
  private static void applyModeledEnvironmentBinding(String[] args) {
    EFFECTIVE_WEB_APPLICATION_TYPE = WebApplicationType.SERVLET;
    if (args != null) {
      for (String arg : args) {
        if ("--spring.main.web-application-type=none".equals(arg)) {
          EFFECTIVE_WEB_APPLICATION_TYPE = WebApplicationType.NONE;
        }
      }
    }
  }
}
