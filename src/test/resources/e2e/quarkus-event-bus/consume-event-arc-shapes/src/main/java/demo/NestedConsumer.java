package demo;

import io.quarkus.vertx.ConsumeEvent;

/** E17c: static nested class. */
public class NestedConsumer {
  public static class InnerConsumer {
    @ConsumeEvent("orders")
    public void onEvent(String message) { }
  }
}
