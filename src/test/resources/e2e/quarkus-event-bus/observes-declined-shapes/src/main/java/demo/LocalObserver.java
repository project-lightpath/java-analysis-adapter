package demo;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;

/** N4: a method-local class cannot be a CDI bean, so its observer declines. */
@ApplicationScoped
public class LocalObserver {
  void dispatch() {
    @ApplicationScoped
    class Local {
      void onEvent(@Observes Object event) { }
    }
    new Local().onEvent(new Object());
  }
}
