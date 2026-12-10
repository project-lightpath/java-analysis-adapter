package demo;

import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;

/**
 * FIXED by #159 Part 2 (item 1R; PLAN-159 P2.2b): a non-static member
 * class is never an Arc bean candidate (findBeans skips NestingType.INNER
 * non-static classes before bean-defining-annotation discovery,
 * arc-processor 3.40.1 javap), so the pre-fix bean-arm emission was a
 * fabrication. The scenario previously pinned the K10 "STILL EMITS"
 * over-approximation so a fix would be a deliberate, visible change; the
 * unified bean-candidate predicate closes it.
 */
public class InnerBeanScheduled {
  @ApplicationScoped
  public class Inner {
    @Scheduled(every = "5s")
    public void innerTick() { }
  }
}
