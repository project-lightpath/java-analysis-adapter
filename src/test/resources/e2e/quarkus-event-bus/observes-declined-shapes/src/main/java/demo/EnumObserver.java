package demo;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;

/** K4: Arc excludes enums from bean candidates. */
@ApplicationScoped
public enum EnumObserver {
  ;

  void onEvent(@Observes String event) { }
}
