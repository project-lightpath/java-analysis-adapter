package demo;

import io.quarkus.vertx.ConsumeEvent;
import jakarta.enterprise.event.Observes;

/** E38b: Arc rejects abstract classes; the auto-add evidence is shape-gated. */
public abstract class DualAbstract {
  @ConsumeEvent("orders")
  public void onConsume(String message) { }

  public void onObserve(@Observes String event) { }
}
