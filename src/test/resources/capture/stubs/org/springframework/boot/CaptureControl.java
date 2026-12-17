package org.springframework.boot;

/** Test-injection hook: the context the stub {@link SpringApplication} returns. */
public final class CaptureControl {

  private CaptureControl() {}

  public static Object CONTEXT;
}
