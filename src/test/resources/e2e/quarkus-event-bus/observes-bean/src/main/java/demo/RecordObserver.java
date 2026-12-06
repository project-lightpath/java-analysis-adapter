package demo;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;

/** K11: record kind passes the bean arm. */
@ApplicationScoped
public record RecordObserver(String name) {
  void onEvent(@Observes String event) { }
}
