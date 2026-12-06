package demo;

import io.quarkus.vertx.ConsumeEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;

/** E18: one method, both mechanisms — two facts with distinct callers. */
@ApplicationScoped
public class DualMechanism {
  @ConsumeEvent("orders")
  public void onEvent(@Observes String event) { }
}
