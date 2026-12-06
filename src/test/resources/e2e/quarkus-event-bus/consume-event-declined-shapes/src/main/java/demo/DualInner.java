package demo;

import io.quarkus.vertx.ConsumeEvent;
import jakarta.enterprise.event.Observes;

/** E17d/E38c: non-static member classes are Arc-rejected as bean classes. */
public class DualInner {
  public class Inner {
    @ConsumeEvent("orders")
    public void onConsume(String message) { }

    public void onObserve(@Observes String event) { }
  }
}
