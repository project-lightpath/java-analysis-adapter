package demo;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;

/** E25: CDI never makes an interface a managed bean. */
@ApplicationScoped
public interface ObserverContract {
  void onEvent(@Observes String event);
}
