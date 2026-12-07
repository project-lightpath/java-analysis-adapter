package demo;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;

/**
 * K16 (#172 open): ArC registers the inherited observer for the subclass
 * bean, but attributing it requires inheritance following — the kind gate
 * declines (abstention is the safe direction). Decline pinned until #172.
 */
@ApplicationScoped
public abstract class AbstractBase {
  void onBaseEvent(@Observes String event) { }
}
