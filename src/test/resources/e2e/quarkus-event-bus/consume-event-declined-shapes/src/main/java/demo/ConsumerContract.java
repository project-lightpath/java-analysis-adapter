package demo;

import io.quarkus.vertx.ConsumeEvent;

/** E23: interfaces are never Arc bean classes. */
public interface ConsumerContract {
  @ConsumeEvent("orders")
  void onEvent(String message);
}
