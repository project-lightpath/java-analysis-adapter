package demo;

import io.quarkus.vertx.ConsumeEvent;

/** E28: second top-level class in one file. */
public class Primary { }

class Secondary {
  @ConsumeEvent("orders")
  public void onEvent(String message) { }
}
