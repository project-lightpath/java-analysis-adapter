package demo;

import io.quarkus.vertx.ConsumeEvent;

/** E31: interface-nested class (JLS 9.5 implicitly static). */
public interface HolderConsumer {
  class Inner {
    @ConsumeEvent("orders")
    public void onEvent(String message) { }
  }
}
