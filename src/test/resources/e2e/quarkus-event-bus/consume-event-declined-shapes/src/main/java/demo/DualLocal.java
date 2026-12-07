package demo;

import io.quarkus.vertx.ConsumeEvent;
import jakarta.enterprise.event.Observes;

/** E17b/E38c: local classes are never discoverable bean classes. */
public class DualLocal {
  public void run() {
    class Local {
      @ConsumeEvent("orders")
      public void onConsume(String message) { }

      public void onObserve(@Observes String event) { }
    }
  }
}
