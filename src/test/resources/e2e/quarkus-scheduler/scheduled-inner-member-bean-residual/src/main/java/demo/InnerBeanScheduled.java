package demo;

import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;

/**
 * K10 (tracked residual, #159 sibling): non-static member class +
 * bean-defining annotation + instance @Scheduled STILL EMITS — the kind
 * gate deliberately omits static-member evidence. Pinned as-is so a fix
 * is a deliberate, visible change.
 */
public class InnerBeanScheduled {
  @ApplicationScoped
  public class Inner {
    @Scheduled(every = "5s")
    public void innerTick() { }
  }
}
