package demo;

import io.quarkus.scheduler.Scheduled;
import jakarta.annotation.security.RolesAllowed;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;

/**
 * K14: the token "abstract" inside an annotation argument and a javadoc
 * comment must not trip the abstract filter (modifiers only). The fixture
 * carries both mechanisms so the scheduler and observer arms are exercised
 * by separate scenarios over the same source.
 */
@RolesAllowed("abstract")
@ApplicationScoped
public class TokenBoundary {
  /** Scheduling of the abstract kind. */
  @Scheduled(every = "5s")
  public void tick() { }

  void onEvent(@Observes String event) { }
}
