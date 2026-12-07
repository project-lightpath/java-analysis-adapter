package demo;

import jakarta.enterprise.context.ApplicationScoped;

/** E16: the lookalike must not emit. */
@ApplicationScoped
public class LookalikeConsumer {
  @demo.ConsumeEvent("orders")
  public void onEvent(String message) { }
}
