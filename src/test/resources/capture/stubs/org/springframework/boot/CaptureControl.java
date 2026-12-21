package org.springframework.boot;

/** Test-injection hook: the context the stub {@link SpringApplication}
 *  returns, and the instance-run failure probe. */
public final class CaptureControl {

  public static Object CONTEXT;

  /**
   * When non-null, the stub's INSTANCE {@code run(String[])} throws this
   * wrapped in a runtime exception — the caller's reflection sees it as
   * the cause of an InvocationTargetException, exactly like a Boot
   * 2.7.18 starting listener propagating a bare ClassNotFoundException
   * AFTER startup effects have happened. The legacy entry point must NOT
   * re-boot.
   */
  public static Throwable INSTANCE_RUN_FAILURE;
}
