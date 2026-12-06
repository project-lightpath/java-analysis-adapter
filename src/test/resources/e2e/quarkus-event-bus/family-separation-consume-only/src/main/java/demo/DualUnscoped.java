package demo;

import io.quarkus.vertx.ConsumeEvent;
import jakarta.enterprise.event.Observes;

/** E38: auto-add-scope promotes the whole class — the observer is a real root. */
public class DualUnscoped {
  @ConsumeEvent("orders")
  public void onConsume(String message) { }

  public void onObserve(@Observes String event) { }
}
