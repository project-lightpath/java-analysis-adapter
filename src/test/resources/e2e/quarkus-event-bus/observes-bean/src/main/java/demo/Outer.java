package demo;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;

/** N3: @Observes in a nested @ApplicationScoped type. */
public class Outer {
  @ApplicationScoped
  public static class Nested {
    void onEvent(@Observes Object event) { }
  }
}
