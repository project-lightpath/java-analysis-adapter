package demo;

import io.quarkus.vertx.ConsumeEvent;

/** E17: no bean-defining annotation — auto-add-scope promotes the class. */
public class PlainConsumer {
  @ConsumeEvent("orders")
  public void onEvent(String message) { }
}
