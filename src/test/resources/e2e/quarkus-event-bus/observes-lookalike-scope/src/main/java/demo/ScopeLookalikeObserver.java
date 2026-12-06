package demo;

import jakarta.enterprise.event.Observes;

/** Q9: lookalike scope + canonical @Observes still emits (characterized). */
@ApplicationScoped
public class ScopeLookalikeObserver {
  void onEvent(@Observes Object event) { }
}
