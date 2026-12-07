package demo;

import jakarta.enterprise.context.ApplicationScoped;

/** Q3: the lookalike must not emit. */
@ApplicationScoped
public class LookalikeObserver {
  void onEvent(@Observes Object event) { }
}
