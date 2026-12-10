package demo;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;

/**
 * K16 restored (#172): ArC registers the inherited observer for the
 * concrete subclass bean; the root is emitted base-attributed.
 */
@ApplicationScoped
public abstract class AbstractBase {
  void onBaseEvent(@Observes String event) { }
}
