package demo;

import io.quarkus.vertx.ConsumeEvent;
import jakarta.enterprise.event.Observes;

/** E38c: Arc excludes enums from bean candidates. */
public enum DualEnum {
  SINGLETON;

  @ConsumeEvent("orders")
  public void onConsume(String message) { }

  public void onObserve(@Observes String event) { }
}
