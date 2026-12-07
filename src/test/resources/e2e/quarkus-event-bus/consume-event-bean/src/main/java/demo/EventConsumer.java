package demo;

import io.quarkus.vertx.ConsumeEvent;
import jakarta.enterprise.context.ApplicationScoped;

/** E14: @ConsumeEvent on a top-level Arc bean class. */
@ApplicationScoped
public class EventConsumer {
  @ConsumeEvent("orders")
  public void onEvent(String message) { }
}
