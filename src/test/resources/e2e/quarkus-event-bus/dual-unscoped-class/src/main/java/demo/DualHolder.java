package demo;

import io.quarkus.vertx.ConsumeEvent;
import jakarta.enterprise.event.Observes;

/** E38d: interface-nested class (implicitly static), dual shape. */
public interface DualHolder {
  class Inner {
    @ConsumeEvent("orders")
    public void onConsume(String message) { }

    public void onObserve(@Observes String event) { }
  }
}
