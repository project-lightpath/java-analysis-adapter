package demo;

import javax.enterprise.context.ApplicationScoped;
import javax.enterprise.event.Observes;

/** Q4: the javax spelling resolves canonically. */
@ApplicationScoped
public class JavaxObservers {
  void onEvent(@Observes Object event) { }
}
