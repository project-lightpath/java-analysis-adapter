package demo;

import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;

/**
 * K1 (same-class pairwise): instance @Scheduled on an abstract bean is a
 * Quarkus build error and declines; the static sibling still emits through
 * the raw-index arm — a per-class shortcut must not decline the sibling.
 */
@ApplicationScoped
public abstract class AbstractScheduled {
  @Scheduled(every = "5s")
  public void instanceTick() { }

  @Scheduled(every = "5s")
  public static void staticTick() { }
}
