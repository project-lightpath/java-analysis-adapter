package demo;

import io.quarkus.vertx.ConsumeEvent;

/**
 * E17e: the word "static" inside an annotation argument is not a modifier.
 * The static-nested half emits; the non-static half declines — same fixture.
 */
public class AnnotatedNesting {
  @SuppressWarnings("static access")
  public static class StaticInner {
    @ConsumeEvent("orders")
    public void onEvent(String message) { }
  }

  @SuppressWarnings("static-method")
  public class NonStaticInner {
    @ConsumeEvent("orders")
    public void onEvent(String message) { }
  }
}
