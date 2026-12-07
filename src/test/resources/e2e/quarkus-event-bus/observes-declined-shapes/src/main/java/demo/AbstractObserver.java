package demo;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;

/** K3: Arc never makes an abstract class a bean class. */
@ApplicationScoped
public abstract class AbstractObserver {
  void onEvent(@Observes String event) { }
}
